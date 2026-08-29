package fr.linesia.addonbridge.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;

import java.util.ArrayList;
import java.util.List;

@FunctionalInterface
public interface LootCondition {

    boolean test(LootContext context);

    static List<LootCondition> parseAll(JsonArray array) {
        List<LootCondition> conditions = new ArrayList<>();
        if (array == null) {
            return conditions;
        }
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }
            LootCondition condition = parse(element.getAsJsonObject());
            if (condition != null) {
                conditions.add(condition);
            }
        }
        return conditions;
    }

    static LootCondition parse(JsonObject json) {
        String type = Json.string(json, "condition", null);
        if (type == null) {
            return null;
        }
        return switch (strip(type)) {
            case "killed_by_player", "killed_by_player_or_pets" -> LootContext::killedByPlayer;
            case "random_chance" -> {
                float chance = value(json, "chance", 1.0f);
                yield context -> context.random().nextFloat() < chance;
            }
            case "random_chance_with_looting" -> {
                float chance = value(json, "chance", 1.0f);
                float multiplier = value(json, "looting_multiplier", 0.0f);
                yield context -> context.random().nextFloat() < chance + context.looting() * multiplier;
            }
            case "match_tool" -> {
                String item = Json.string(json, "item", null);
                yield context -> item == null
                        || (context.tool() != null && item.equals(context.tool().getId()));
            }
            case "has_mark_variant", "entity_properties", "has_variant" -> context -> true;
            default -> context -> true;
        };
    }

    private static float value(JsonObject json, String key, float fallback) {
        Float found = Json.decimal(json, key);
        return found == null ? fallback : found;
    }

    private static String strip(String type) {
        return type.startsWith("minecraft:") ? type.substring("minecraft:".length()) : type;
    }
}
