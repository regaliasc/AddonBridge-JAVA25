package fr.linesia.addonbridge.spec;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.item.customitem.data.CreativeCategory;

import java.util.Locale;

public final class Components {

    private Components() {
    }

    public static JsonElement unwrap(JsonElement element) {
        if (element != null && element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.size() == 1 && object.has("value")) {
                return object.get("value");
            }
        }
        return element;
    }

    public static Float asFloat(JsonElement element) {
        JsonElement value = unwrap(element);
        return Json.isNumber(value) ? value.getAsFloat() : null;
    }

    public static Integer asInt(JsonElement element) {
        JsonElement value = unwrap(element);
        return Json.isNumber(value) ? value.getAsInt() : null;
    }

    public static Boolean asBool(JsonElement element) {
        JsonElement value = unwrap(element);
        if (value == null || !value.isJsonPrimitive()) {
            return null;
        }
        if (value.getAsJsonPrimitive().isBoolean()) {
            return value.getAsBoolean();
        }
        if (value.getAsJsonPrimitive().isNumber()) {
            return value.getAsInt() != 0;
        }
        return null;
    }

    public static String asString(JsonElement element) {
        JsonElement value = unwrap(element);
        return Json.isPrimitive(value) ? value.getAsString() : null;
    }

    public static String texture(JsonElement element) {
        String direct = asString(element);
        if (direct != null) {
            return direct;
        }
        if (element == null || !element.isJsonObject()) {
            return null;
        }
        JsonObject object = element.getAsJsonObject();
        String texture = Json.string(object, "texture", null);
        if (texture != null) {
            return texture;
        }
        JsonObject textures = Json.obj(object, "textures");
        return textures == null ? null : Json.string(textures, "default", null);
    }

    public static CreativeCategory category(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "construction" -> CreativeCategory.CONSTRUCTION;
            case "nature" -> CreativeCategory.NATURE;
            case "equipment" -> CreativeCategory.EQUIPMENT;
            case "items" -> CreativeCategory.ITEMS;
            case "none", "commands" -> CreativeCategory.NONE;
            default -> null;
        };
    }

    public static float saturation(JsonElement element) {
        Float numeric = asFloat(element);
        if (numeric != null) {
            return numeric;
        }
        String named = asString(element);
        if (named == null) {
            return 0.6f;
        }
        return switch (named.trim().toLowerCase(Locale.ROOT)) {
            case "poor" -> 0.1f;
            case "low" -> 0.3f;
            case "normal" -> 0.6f;
            case "good" -> 0.8f;
            case "max" -> 1.0f;
            case "supernatural" -> 1.2f;
            default -> 0.6f;
        };
    }
}
