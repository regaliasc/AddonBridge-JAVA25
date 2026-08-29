package fr.linesia.addonbridge.json;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.powernukkitx.nbt.tag.ByteTag;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.FloatTag;
import org.powernukkitx.nbt.tag.IntTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.nbt.tag.StringTag;
import org.powernukkitx.nbt.tag.Tag;

import java.util.LinkedHashMap;
import java.util.Map;

public final class NbtJson {

    private NbtJson() {
    }

    public static Tag toTag(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (element.isJsonObject()) {
            return toCompound(element.getAsJsonObject());
        }
        if (element.isJsonArray()) {
            return toList(element.getAsJsonArray());
        }
        JsonPrimitive p = element.getAsJsonPrimitive();
        if (p.isBoolean()) {
            return new ByteTag((byte) (p.getAsBoolean() ? 1 : 0));
        }
        if (p.isNumber()) {
            return isIntegral(p) ? new IntTag(p.getAsInt()) : new FloatTag(p.getAsFloat());
        }
        return new StringTag(p.getAsString());
    }

    public static CompoundTag toCompound(JsonObject object) {
        CompoundTag tag = new CompoundTag(new LinkedHashMap<>());
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            Tag value = toTag(entry.getValue());
            if (value != null) {
                tag.put(entry.getKey(), value);
            }
        }
        return tag;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static ListTag toList(JsonArray array) {
        ListTag list = new ListTag();
        if (array.isEmpty()) {
            return list;
        }
        boolean allNumbers = true;
        boolean anyFractional = false;
        for (JsonElement e : array) {
            if (!Json.isNumber(e)) {
                allNumbers = false;
                break;
            }
            if (!isIntegral(e.getAsJsonPrimitive())) {
                anyFractional = true;
            }
        }
        if (allNumbers && anyFractional) {
            for (JsonElement e : array) {
                list.add(new FloatTag(e.getAsFloat()));
            }
            return list;
        }
        for (JsonElement e : array) {
            Tag value = toTag(e);
            if (value != null) {
                list.add(value);
            }
        }
        return list;
    }

    private static boolean isIntegral(JsonPrimitive primitive) {
        String raw = primitive.getAsString();
        return raw.indexOf('.') < 0 && raw.indexOf('e') < 0 && raw.indexOf('E') < 0;
    }
}
