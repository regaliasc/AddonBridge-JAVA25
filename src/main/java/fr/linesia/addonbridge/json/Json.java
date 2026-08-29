package fr.linesia.addonbridge.json;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class Json {

    private Json() {
    }

    public static JsonObject readObject(Path file) throws IOException {
        String raw = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        JsonElement parsed = JsonParser.parseString(sanitize(raw));
        if (!parsed.isJsonObject()) {
            throw new IOException("JSON root is not an object");
        }
        return parsed.getAsJsonObject();
    }

    public static String sanitize(String raw) {
        StringBuilder out = new StringBuilder(raw.length());
        boolean inString = false;
        boolean escaped = false;
        int i = 0;
        if (raw.startsWith("﻿")) {
            i = 1;
        }
        for (; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (inString) {
                out.append(c);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
                continue;
            }
            if (c == '"') {
                inString = true;
                out.append(c);
                continue;
            }
            if (c == '/' && i + 1 < raw.length()) {
                char next = raw.charAt(i + 1);
                if (next == '/') {
                    while (i < raw.length() && raw.charAt(i) != '\n') {
                        i++;
                    }
                    out.append('\n');
                    continue;
                }
                if (next == '*') {
                    i += 2;
                    while (i + 1 < raw.length() && !(raw.charAt(i) == '*' && raw.charAt(i + 1) == '/')) {
                        i++;
                    }
                    i++;
                    continue;
                }
            }
            if (c == ',') {
                int j = i + 1;
                while (j < raw.length() && Character.isWhitespace(raw.charAt(j))) {
                    j++;
                }
                if (j < raw.length() && (raw.charAt(j) == '}' || raw.charAt(j) == ']')) {
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    public static JsonObject obj(JsonObject parent, String key) {
        if (parent == null) {
            return null;
        }
        JsonElement e = parent.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    public static JsonArray array(JsonObject parent, String key) {
        if (parent == null) {
            return null;
        }
        JsonElement e = parent.get(key);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : null;
    }

    public static String string(JsonObject parent, String key, String fallback) {
        JsonElement e = parent == null ? null : parent.get(key);
        return isPrimitive(e) ? e.getAsString() : fallback;
    }

    public static Integer integer(JsonObject parent, String key) {
        JsonElement e = parent == null ? null : parent.get(key);
        return isNumber(e) ? e.getAsInt() : null;
    }

    public static Float decimal(JsonObject parent, String key) {
        JsonElement e = parent == null ? null : parent.get(key);
        return isNumber(e) ? e.getAsFloat() : null;
    }

    public static Boolean bool(JsonObject parent, String key) {
        JsonElement e = parent == null ? null : parent.get(key);
        if (e == null || !e.isJsonPrimitive()) {
            return null;
        }
        JsonPrimitive p = e.getAsJsonPrimitive();
        if (p.isBoolean()) {
            return p.getAsBoolean();
        }
        if (p.isNumber()) {
            return p.getAsInt() != 0;
        }
        return null;
    }

    public static List<String> strings(JsonElement element) {
        if (element == null) {
            return Collections.emptyList();
        }
        if (isPrimitive(element)) {
            return List.of(element.getAsString());
        }
        if (!element.isJsonArray()) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<>();
        for (JsonElement e : element.getAsJsonArray()) {
            if (isPrimitive(e)) {
                out.add(e.getAsString());
            }
        }
        return out;
    }

    public static float[] floats(JsonElement element, int size) {
        if (element == null || !element.isJsonArray()) {
            return null;
        }
        JsonArray arr = element.getAsJsonArray();
        if (arr.size() != size) {
            return null;
        }
        float[] out = new float[size];
        for (int i = 0; i < size; i++) {
            if (!isNumber(arr.get(i))) {
                return null;
            }
            out[i] = arr.get(i).getAsFloat();
        }
        return out;
    }

    public static String versionString(JsonArray version) {
        if (version == null || version.size() < 3) {
            return "1.0.0";
        }
        return version.get(0).getAsInt() + "." + version.get(1).getAsInt() + "." + version.get(2).getAsInt();
    }

    public static Iterable<Map.Entry<String, JsonElement>> entries(JsonObject object) {
        return object == null ? Collections.emptyList() : object.entrySet();
    }

    public static boolean isNumber(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber();
    }

    public static boolean isPrimitive(JsonElement e) {
        return e != null && e.isJsonPrimitive();
    }
}
