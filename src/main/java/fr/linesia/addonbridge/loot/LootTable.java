package fr.linesia.addonbridge.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.item.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public final class LootTable {

    private final String path;
    private final List<Pool> pools;

    private LootTable(String path, List<Pool> pools) {
        this.path = path;
        this.pools = pools;
    }

    public static LootTable parse(String path, JsonObject root) {
        List<Pool> pools = new ArrayList<>();
        JsonArray rawPools = Json.array(root, "pools");
        if (rawPools != null) {
            for (JsonElement element : rawPools) {
                if (element.isJsonObject()) {
                    pools.add(Pool.parse(element.getAsJsonObject()));
                }
            }
        }
        return new LootTable(path, pools);
    }

    public String path() {
        return path;
    }

    public List<Item> roll(LootContext context, Function<String, LootTable> resolver) {
        List<Item> drops = new ArrayList<>();
        for (Pool pool : pools) {
            pool.roll(context, resolver, drops, 0);
        }
        return drops;
    }

    private record Pool(NumberRange rolls, List<LootCondition> conditions, List<Entry> entries) {

        static Pool parse(JsonObject json) {
            List<Entry> entries = new ArrayList<>();
            JsonArray rawEntries = Json.array(json, "entries");
            if (rawEntries != null) {
                for (JsonElement element : rawEntries) {
                    if (element.isJsonObject()) {
                        entries.add(Entry.parse(element.getAsJsonObject()));
                    }
                }
            }
            return new Pool(NumberRange.parse(json.get("rolls"), 1),
                    LootCondition.parseAll(Json.array(json, "conditions")),
                    entries);
        }

        void roll(LootContext context, Function<String, LootTable> resolver, List<Item> drops, int depth) {
            for (LootCondition condition : conditions) {
                if (!condition.test(context)) {
                    return;
                }
            }
            int times = rolls.pick(context);
            for (int i = 0; i < times; i++) {
                Entry entry = pick(context);
                if (entry != null) {
                    entry.emit(context, resolver, drops, depth);
                }
            }
        }

        private Entry pick(LootContext context) {
            List<Entry> eligible = new ArrayList<>();
            int total = 0;
            for (Entry entry : entries) {
                if (entry.allowed(context)) {
                    eligible.add(entry);
                    total += Math.max(1, entry.weight());
                }
            }
            if (eligible.isEmpty()) {
                return null;
            }
            int target = context.random().nextInt(total);
            for (Entry entry : eligible) {
                target -= Math.max(1, entry.weight());
                if (target < 0) {
                    return entry;
                }
            }
            return eligible.get(eligible.size() - 1);
        }
    }

    private record Entry(String type, String name, int weight,
                         List<LootCondition> conditions, List<LootFunction> functions) {

        private static final int MAX_DEPTH = 8;

        static Entry parse(JsonObject json) {
            return new Entry(
                    Json.string(json, "type", "item"),
                    Json.string(json, "name", null),
                    Json.integer(json, "weight") == null ? 1 : Json.integer(json, "weight"),
                    LootCondition.parseAll(Json.array(json, "conditions")),
                    LootFunction.parseAll(Json.array(json, "functions")));
        }

        boolean allowed(LootContext context) {
            for (LootCondition condition : conditions) {
                if (!condition.test(context)) {
                    return false;
                }
            }
            return true;
        }

        void emit(LootContext context, Function<String, LootTable> resolver, List<Item> drops, int depth) {
            if ("empty".equals(type) || name == null) {
                return;
            }
            if ("loot_table".equals(type)) {
                if (depth >= MAX_DEPTH) {
                    return;
                }
                LootTable nested = resolver.apply(name);
                if (nested != null) {
                    for (Pool pool : nested.pools) {
                        pool.roll(context, resolver, drops, depth + 1);
                    }
                }
                return;
            }
            Item item = Item.get(name, 0, 1);
            if (item == null || item.isNull()) {
                return;
            }
            for (LootFunction function : functions) {
                item = function.apply(item, context);
                if (item == null) {
                    return;
                }
            }
            if (item.getCount() > 0) {
                drops.add(item);
            }
        }
    }
}
