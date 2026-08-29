package fr.linesia.addonbridge.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.List;

@FunctionalInterface
public interface LootFunction {

    Item apply(Item item, LootContext context);

    static List<LootFunction> parseAll(JsonArray array) {
        List<LootFunction> functions = new ArrayList<>();
        if (array == null) {
            return functions;
        }
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                continue;
            }
            LootFunction function = parse(element.getAsJsonObject());
            if (function != null) {
                functions.add(function);
            }
        }
        return functions;
    }

    static LootFunction parse(JsonObject json) {
        String type = Json.string(json, "function", null);
        if (type == null) {
            return null;
        }
        return switch (strip(type)) {
            case "set_count" -> {
                NumberRange count = NumberRange.parse(json.get("count"), 1);
                yield (item, context) -> {
                    item.setCount(Math.max(0, count.pick(context)));
                    return item;
                };
            }
            case "set_damage" -> {
                NumberRange damage = NumberRange.parse(json.get("damage"), 0);
                yield (item, context) -> {
                    int max = item.getMaxDurability();
                    if (max > 0) {
                        float fraction = Math.max(0f, Math.min(1f, damage.pickFloat(context)));
                        item.setDamage(Math.round(max * fraction));
                    }
                    return item;
                };
            }
            case "set_data" -> {
                NumberRange data = NumberRange.parse(json.get("data"), 0);
                yield (item, context) -> {
                    item.setDamage(data.pick(context));
                    return item;
                };
            }
            case "set_name" -> {
                String name = Json.string(json, "name", null);
                yield (item, context) -> {
                    if (name != null) {
                        item.setCustomName(name);
                    }
                    return item;
                };
            }
            case "set_lore" -> {
                List<String> lore = Json.strings(json.get("lore"));
                yield (item, context) -> {
                    if (!lore.isEmpty()) {
                        item.setLore(lore.toArray(new String[0]));
                    }
                    return item;
                };
            }
            case "looting_enchant" -> {
                NumberRange bonus = NumberRange.parse(json.get("count"), 1);
                yield (item, context) -> {
                    int looting = context.looting();
                    if (looting > 0) {
                        item.setCount(item.getCount() + Math.max(0, bonus.pick(context)) * looting);
                    }
                    return item;
                };
            }
            case "enchant_randomly" -> {
                yield (item, context) -> {
                    Enchantment[] all = Enchantment.getEnchantments();
                    List<Enchantment> usable = new ArrayList<>();
                    for (Enchantment enchantment : all) {
                        if (enchantment != null && enchantment.canEnchant(item)) {
                            usable.add(enchantment);
                        }
                    }
                    if (!usable.isEmpty()) {
                        Enchantment chosen = usable.get(context.random().nextInt(usable.size()));
                        int level = 1 + context.random().nextInt(Math.max(1, chosen.getMaxLevel()));
                        item.addEnchantment(Enchantment.getEnchantment(chosen.getId()).setLevel(level, true));
                    }
                    return item;
                };
            }
            case "enchant_with_levels" -> {
                NumberRange levels = NumberRange.parse(json.get("levels"), 1);
                yield (item, context) -> {
                    Enchantment[] all = Enchantment.getEnchantments();
                    List<Enchantment> usable = new ArrayList<>();
                    for (Enchantment enchantment : all) {
                        if (enchantment != null && enchantment.canEnchant(item)) {
                            usable.add(enchantment);
                        }
                    }
                    if (!usable.isEmpty()) {
                        Enchantment chosen = usable.get(context.random().nextInt(usable.size()));
                        int level = Math.max(1, Math.min(chosen.getMaxLevel(), levels.pick(context) / 10 + 1));
                        item.addEnchantment(Enchantment.getEnchantment(chosen.getId()).setLevel(level, true));
                    }
                    return item;
                };
            }
            case "specific_enchants" -> {
                List<Specific> specifics = specifics(json.get("enchants"));
                yield (item, context) -> {
                    for (Specific specific : specifics) {
                        try {
                            Enchantment enchantment = Enchantment.getEnchantment(specific.id());
                            if (enchantment != null) {
                                item.addEnchantment(enchantment.setLevel(specific.level(), true));
                            }
                        } catch (RuntimeException ignored) {
                        }
                    }
                    return item;
                };
            }
            default -> null;
        };
    }

    private static List<Specific> specifics(JsonElement element) {
        List<Specific> specifics = new ArrayList<>();
        if (element == null || !element.isJsonArray()) {
            return specifics;
        }
        for (JsonElement entry : element.getAsJsonArray()) {
            if (Json.isPrimitive(entry)) {
                specifics.add(new Specific(entry.getAsString(), 1));
            } else if (entry.isJsonObject()) {
                JsonObject object = entry.getAsJsonObject();
                String id = Json.string(object, "id", null);
                Integer level = Json.integer(object, "level");
                if (id != null) {
                    specifics.add(new Specific(id, level == null ? 1 : level));
                }
            }
        }
        return specifics;
    }

    private static String strip(String type) {
        return type.startsWith("minecraft:") ? type.substring("minecraft:".length()) : type;
    }

    record Specific(String id, int level) {
    }
}
