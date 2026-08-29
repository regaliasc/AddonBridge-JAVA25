package fr.linesia.addonbridge.spec;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.json.NbtJson;
import org.powernukkitx.block.customblock.data.CollisionBox;
import org.powernukkitx.block.customblock.data.Geometry;
import org.powernukkitx.block.customblock.data.SelectionBox;
import org.powernukkitx.block.customblock.data.Transformation;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.Tag;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class BlockComponents {

    private BlockComponents() {
    }

    public static void write(String key, JsonElement value, CompoundTag target) {
        switch (key) {
            case "minecraft:geometry" -> target.putCompound(key, geometry(value));
            case "minecraft:material_instances" -> target.putCompound(key, materialInstances(value));
            case "minecraft:collision_box" -> target.putCompound(key, collisionBox(value));
            case "minecraft:selection_box" -> target.putCompound(key, selectionBox(value));
            case "minecraft:transformation" -> target.putCompound(key, transformation(value));
            case "minecraft:display_name" -> {
                String name = Components.asString(value);
                if (name != null) {
                    target.putCompound(key, new CompoundTag().putString("value", name));
                }
            }
            case "minecraft:friction" -> {
                Float friction = Components.asFloat(value);
                if (friction != null) {
                    target.putCompound(key, new CompoundTag().putFloat("value", friction));
                }
            }
            case "minecraft:light_emission" -> {
                Integer emission = Components.asInt(value);
                if (emission != null) {
                    target.putCompound(key, new CompoundTag().putByte("emission", clampLight(emission)));
                }
            }
            case "minecraft:light_dampening" -> {
                Integer dampening = Components.asInt(value);
                if (dampening != null) {
                    target.putCompound(key, new CompoundTag().putByte("lightLevel", clampLight(dampening)));
                }
            }
            case "minecraft:destructible_by_mining" ->
                    target.putCompound(key, new CompoundTag().putFloat("value", miningSeconds(value)));
            case "minecraft:destructible_by_explosion" ->
                    target.putCompound(key, new CompoundTag().putInt("explosion_resistance", explosionResistance(value)));
            case "minecraft:map_color" -> {
                String color = mapColor(value);
                if (color != null) {
                    target.putString(key, color);
                }
            }
            case "minecraft:unit_cube" -> target.putCompound(key, new CompoundTag());
            default -> {
                Tag tag = NbtJson.toTag(value);
                if (tag != null) {
                    target.put(key, tag);
                }
            }
        }
    }

    public static CompoundTag geometry(JsonElement value) {
        String identifier = Components.asString(value);
        JsonObject object = value != null && value.isJsonObject() ? value.getAsJsonObject() : null;
        if (identifier == null && object != null) {
            identifier = Json.string(object, "identifier", null);
        }
        Geometry geometry = new Geometry(identifier == null ? "geometry.full_block" : identifier);
        if (object != null) {
            JsonObject visibility = Json.obj(object, "bone_visibility");
            for (Map.Entry<String, JsonElement> entry : Json.entries(visibility)) {
                Boolean flag = Components.asBool(entry.getValue());
                if (flag != null) {
                    geometry.boneVisibility(entry.getKey(), flag);
                } else {
                    String condition = Components.asString(entry.getValue());
                    if (condition != null) {
                        geometry.boneVisibility(entry.getKey(), condition);
                    }
                }
            }
            String culling = Json.string(object, "culling", null);
            if (culling != null) {
                geometry.culling(culling);
            }
        }
        return geometry.toCompoundTag();
    }

    public static CompoundTag materialInstances(JsonElement value) {
        CompoundTag materials = new CompoundTag(new LinkedHashMap<>());
        CompoundTag mappings = new CompoundTag(new LinkedHashMap<>());
        if (value != null && value.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
                if (!entry.getValue().isJsonObject()) {
                    String alias = Components.asString(entry.getValue());
                    if (alias != null) {
                        mappings.putString(entry.getKey(), alias);
                    }
                    continue;
                }
                materials.putCompound(entry.getKey(), materialInstance(entry.getValue().getAsJsonObject()));
            }
        }
        if (materials.isEmpty()) {
            materials.putCompound("*", materialInstance(new JsonObject()));
        }
        return new CompoundTag(new LinkedHashMap<>())
                .putCompound("mappings", mappings)
                .putCompound("materials", materials);
    }

    private static CompoundTag materialInstance(JsonObject source) {
        Boolean ambientOcclusion = Json.bool(source, "ambient_occlusion");
        Boolean faceDimming = Json.bool(source, "face_dimming");
        Boolean isotropic = Json.bool(source, "isotropic");
        int packed = 0;
        if (faceDimming == null || faceDimming) {
            packed |= 0x1;
        }
        String render = Json.string(source, "render_method", "opaque");
        String tint = Json.string(source, "tint_method", "none");
        String texture = Json.string(source, "texture", "missing_texture");
        return new CompoundTag(new LinkedHashMap<>())
                .putFloat("ambient_occlusion", ambientOcclusion == null || ambientOcclusion ? 1.0f : 0.0f)
                .putByte("packed_bools", (byte) packed)
                .putByte("isotropic", (byte) (isotropic != null && isotropic ? 1 : 0))
                .putString("render_method", render.toLowerCase(Locale.ROOT))
                .putString("texture", texture)
                .putString("tint_method", tint.toLowerCase(Locale.ROOT));
    }

    public static CompoundTag collisionBox(JsonElement value) {
        Boolean enabled = Components.asBool(value);
        if (enabled != null) {
            return enabled
                    ? new CollisionBox(-8, 0, -8, 16, 16, 16).toCompoundTag()
                    : new CompoundTag().putBoolean("enabled", false);
        }
        float[] box = boundingBox(value);
        if (box == null) {
            return new CollisionBox(-8, 0, -8, 16, 16, 16).toCompoundTag();
        }
        return new CollisionBox(box[0], box[1], box[2], box[3], box[4], box[5]).toCompoundTag();
    }

    public static CompoundTag selectionBox(JsonElement value) {
        Boolean enabled = Components.asBool(value);
        if (enabled != null) {
            return enabled
                    ? new SelectionBox(-8, 0, -8, 16, 16, 16).toCompoundTag()
                    : new CompoundTag().putBoolean("enabled", false);
        }
        float[] box = boundingBox(value);
        if (box == null) {
            return new SelectionBox(-8, 0, -8, 16, 16, 16).toCompoundTag();
        }
        return new SelectionBox(box[0], box[1], box[2], box[3], box[4], box[5]).toCompoundTag();
    }

    public static float[] boundingBox(JsonElement value) {
        if (value != null && value.isJsonArray()) {
            float minX = Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float minZ = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            float maxZ = -Float.MAX_VALUE;
            boolean found = false;
            for (JsonElement element : value.getAsJsonArray()) {
                float[] single = boundingBox(element);
                if (single == null) {
                    continue;
                }
                found = true;
                minX = Math.min(minX, single[0]);
                minY = Math.min(minY, single[1]);
                minZ = Math.min(minZ, single[2]);
                maxX = Math.max(maxX, single[0] + single[3]);
                maxY = Math.max(maxY, single[1] + single[4]);
                maxZ = Math.max(maxZ, single[2] + single[5]);
            }
            return found ? new float[]{minX, minY, minZ, maxX - minX, maxY - minY, maxZ - minZ} : null;
        }
        float[] origin = origin(value);
        float[] size = size(value);
        if (origin == null || size == null) {
            return null;
        }
        return new float[]{origin[0], origin[1], origin[2], size[0], size[1], size[2]};
    }

    public static CompoundTag transformation(JsonElement value) {
        JsonObject object = value != null && value.isJsonObject() ? value.getAsJsonObject() : new JsonObject();
        float[] translation = Json.floats(object.get("translation"), 3);
        float[] scale = Json.floats(object.get("scale"), 3);
        float[] rotation = Json.floats(object.get("rotation"), 3);
        return new Transformation(
                vector(translation, 0),
                vector(scale, 1),
                vector(rotation, 0)).toCompoundTag();
    }

    public static float miningSeconds(JsonElement value) {
        Boolean enabled = Components.asBool(value);
        if (enabled != null) {
            return enabled ? 0.0f : -1.0f;
        }
        Float direct = Components.asFloat(value);
        if (direct != null) {
            return direct;
        }
        if (value != null && value.isJsonObject()) {
            Float seconds = Json.decimal(value.getAsJsonObject(), "seconds_to_destroy");
            if (seconds != null) {
                return seconds;
            }
        }
        return 0.0f;
    }

    public static int explosionResistance(JsonElement value) {
        Boolean enabled = Components.asBool(value);
        if (enabled != null) {
            return enabled ? 0 : -1;
        }
        Integer direct = Components.asInt(value);
        if (direct != null) {
            return direct;
        }
        if (value != null && value.isJsonObject()) {
            Integer resistance = Json.integer(value.getAsJsonObject(), "explosion_resistance");
            if (resistance != null) {
                return resistance;
            }
        }
        return 0;
    }

    public static String mapColor(JsonElement value) {
        String direct = Components.asString(value);
        if (direct != null) {
            return direct;
        }
        float[] rgb = Json.floats(value, 3);
        if (rgb != null) {
            return String.format("#%02X%02X%02X", (int) rgb[0], (int) rgb[1], (int) rgb[2]);
        }
        if (value != null && value.isJsonObject()) {
            return Json.string(value.getAsJsonObject(), "color", null);
        }
        return null;
    }

    private static float[] origin(JsonElement value) {
        return value != null && value.isJsonObject() ? Json.floats(value.getAsJsonObject().get("origin"), 3) : null;
    }

    private static float[] size(JsonElement value) {
        return value != null && value.isJsonObject() ? Json.floats(value.getAsJsonObject().get("size"), 3) : null;
    }

    private static Vector3 vector(float[] values, double fallback) {
        if (values == null) {
            return new Vector3(fallback, fallback, fallback);
        }
        return new Vector3(values[0], values[1], values[2]);
    }

    private static byte clampLight(int value) {
        return (byte) Math.max(0, Math.min(15, value));
    }
}
