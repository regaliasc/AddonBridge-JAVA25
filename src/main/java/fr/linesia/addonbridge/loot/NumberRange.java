package fr.linesia.addonbridge.loot;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;

public record NumberRange(float min, float max) {

    public static NumberRange parse(JsonElement element, float fallback) {
        if (element == null || element.isJsonNull()) {
            return new NumberRange(fallback, fallback);
        }
        if (Json.isNumber(element)) {
            float value = element.getAsFloat();
            return new NumberRange(value, value);
        }
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            Float min = Json.decimal(object, "min");
            Float max = Json.decimal(object, "max");
            if (min == null && max == null) {
                return new NumberRange(fallback, fallback);
            }
            float low = min == null ? fallback : min;
            float high = max == null ? low : max;
            return new NumberRange(Math.min(low, high), Math.max(low, high));
        }
        return new NumberRange(fallback, fallback);
    }

    public int pick(LootContext context) {
        return Math.round(pickFloat(context));
    }

    public float pickFloat(LootContext context) {
        if (max <= min) {
            return min;
        }
        return min + context.random().nextFloat() * (max - min);
    }
}
