package fr.linesia.addonbridge.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class PackIndex {

    private static final List<String> TEXTURE_EXTENSIONS = List.of(".png", ".tga", ".jpg", ".jpeg");

    private final Set<String> itemTextures = new HashSet<>();
    private final Set<String> terrainTextures = new HashSet<>();
    private final Set<String> geometries = new HashSet<>();
    private final Set<String> attachables = new HashSet<>();
    private final Set<String> clientEntities = new HashSet<>();
    private final Set<String> sounds = new HashSet<>();
    private final Map<String, String> textureFiles = new HashMap<>();
    private final Set<String> missingTextureFiles = new HashSet<>();

    public static PackIndex of(List<AddonPack> packs) {
        PackIndex index = new PackIndex();
        for (AddonPack pack : packs) {
            if (pack.isResourcePack()) {
                index.scan(pack.root());
            }
        }
        return index;
    }

    private void scan(Path root) {
        readTextureAtlas(root, root.resolve("textures/item_texture.json"), itemTextures);
        readTextureAtlas(root, root.resolve("textures/terrain_texture.json"), terrainTextures);
        readTextureAtlas(root, root.resolve("textures/flipbook_textures.json"), terrainTextures);
        readSounds(root.resolve("sounds/sound_definitions.json"));
        readIdentifiers(root.resolve("models"), "minecraft:geometry", geometries);
        readIdentifiers(root.resolve("attachables"), "minecraft:attachable", attachables);
        readIdentifiers(root.resolve("entity"), "minecraft:client_entity", clientEntities);
    }

    private void readTextureAtlas(Path root, Path file, Set<String> target) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        JsonObject data = read(file);
        JsonObject textures = data == null ? null : Json.obj(data, "texture_data");
        if (textures == null) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : textures.entrySet()) {
            target.add(entry.getKey());
            for (String path : texturePaths(entry.getValue())) {
                textureFiles.put(entry.getKey(), path);
                if (!textureExists(root, path)) {
                    missingTextureFiles.add(entry.getKey() + " -> " + path);
                }
            }
        }
    }

    private static List<String> texturePaths(JsonElement value) {
        if (value == null) {
            return List.of();
        }
        if (value.isJsonPrimitive()) {
            return List.of(value.getAsString());
        }
        if (!value.isJsonObject()) {
            return List.of();
        }
        JsonElement textures = value.getAsJsonObject().get("textures");
        if (textures == null) {
            return List.of();
        }
        if (textures.isJsonPrimitive()) {
            return List.of(textures.getAsString());
        }
        if (textures.isJsonArray()) {
            return Json.strings(textures);
        }
        if (textures.isJsonObject()) {
            String path = Json.string(textures.getAsJsonObject(), "path", null);
            return path == null ? List.of() : List.of(path);
        }
        return List.of();
    }

    private static boolean textureExists(Path root, String relative) {
        for (String extension : TEXTURE_EXTENSIONS) {
            if (Files.isRegularFile(root.resolve(relative + extension))) {
                return true;
            }
        }
        return Files.isRegularFile(root.resolve(relative));
    }

    private void readSounds(Path file) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        JsonObject data = read(file);
        JsonObject definitions = data == null ? null : Json.obj(data, "sound_definitions");
        if (definitions == null) {
            definitions = data;
        }
        if (definitions == null) {
            return;
        }
        for (String name : definitions.keySet()) {
            if (!name.startsWith("format_version")) {
                sounds.add(name);
            }
        }
    }

    private void readIdentifiers(Path directory, String rootKey, Set<String> target) {
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(directory)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .forEach(path -> collectIdentifiers(path, rootKey, target));
        } catch (IOException ignored) {
        }
    }

    private void collectIdentifiers(Path file, String rootKey, Set<String> target) {
        JsonObject data = read(file);
        if (data == null) {
            return;
        }
        JsonObject root = Json.obj(data, rootKey);
        if (root != null) {
            String identifier = Json.string(Json.obj(root, "description"), "identifier", null);
            if (identifier != null) {
                target.add(identifier);
            }
            return;
        }

        if ("minecraft:geometry".equals(rootKey)) {
            for (JsonElement element : Json.array(data, "minecraft:geometry") == null
                    ? new com.google.gson.JsonArray() : Json.array(data, "minecraft:geometry")) {
                if (element.isJsonObject()) {
                    String identifier = Json.string(
                            Json.obj(element.getAsJsonObject(), "description"), "identifier", null);
                    if (identifier != null) {
                        target.add(identifier);
                    }
                }
            }
            for (String key : data.keySet()) {
                if (key.startsWith("geometry.")) {
                    target.add(key);
                }
            }
        }
    }

    private static JsonObject read(Path file) {
        try {
            return Json.readObject(file);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public boolean hasItemTexture(String key) {
        return itemTextures.contains(key);
    }

    public boolean hasTerrainTexture(String key) {
        return terrainTextures.contains(key);
    }

    public boolean hasGeometry(String identifier) {
        return geometries.contains(identifier);
    }

    public boolean hasAttachable(String identifier) {
        return attachables.contains(identifier);
    }

    public boolean hasClientEntity(String identifier) {
        return clientEntities.contains(identifier);
    }

    public boolean hasSound(String name) {
        return sounds.contains(name);
    }

    public int itemTextureCount() {
        return itemTextures.size();
    }

    public int attachableCount() {
        return attachables.size();
    }

    public int geometryCount() {
        return geometries.size();
    }

    public int clientEntityCount() {
        return clientEntities.size();
    }

    public int soundCount() {
        return sounds.size();
    }

    public Set<String> missingTextureFiles() {
        return missingTextureFiles;
    }
}
