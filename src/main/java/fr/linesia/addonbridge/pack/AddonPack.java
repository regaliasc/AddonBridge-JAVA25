package fr.linesia.addonbridge.pack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;

import java.nio.file.Path;
import java.util.UUID;

public final class AddonPack {

    private final String source;
    private final Path root;
    private final JsonObject manifest;
    private final boolean data;
    private final boolean resources;
    private final boolean script;

    private AddonPack(String source, Path root, JsonObject manifest, boolean data, boolean resources, boolean script) {
        this.source = source;
        this.root = root;
        this.manifest = manifest;
        this.data = data;
        this.resources = resources;
        this.script = script;
    }

    public static AddonPack of(String source, Path root, JsonObject manifest) {
        boolean data = false;
        boolean resources = false;
        boolean script = false;
        JsonArray modules = Json.array(manifest, "modules");
        if (modules != null) {
            for (JsonElement module : modules) {
                if (!module.isJsonObject()) {
                    continue;
                }
                String type = Json.string(module.getAsJsonObject(), "type", "");
                switch (type) {
                    case "data" -> data = true;
                    case "resources" -> resources = true;
                    case "script", "javascript", "client_data" -> script = true;
                    case "world_template" -> data = true;
                    default -> {
                    }
                }
            }
        }
        if (!data && !resources) {
            data = root.resolve("blocks").toFile().isDirectory()
                    || root.resolve("items").toFile().isDirectory()
                    || root.resolve("entities").toFile().isDirectory();
            resources = !data;
        }
        return new AddonPack(source, root, manifest, data, resources, script);
    }

    public String source() {
        return source;
    }

    public Path root() {
        return root;
    }

    public JsonObject manifest() {
        return manifest;
    }

    public boolean isBehaviorPack() {
        return data;
    }

    public boolean isResourcePack() {
        return resources;
    }

    public boolean usesScript() {
        return script;
    }

    public String name() {
        return Json.string(Json.obj(manifest, "header"), "name", root.getFileName().toString());
    }

    public String version() {
        return Json.versionString(Json.array(Json.obj(manifest, "header"), "version"));
    }

    public UUID uuid() {
        String raw = Json.string(Json.obj(manifest, "header"), "uuid", null);
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
