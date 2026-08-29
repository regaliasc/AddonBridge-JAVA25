package fr.linesia.addonbridge.loot;

import org.powernukkitx.item.Item;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class LootRegistry {

    private static final Map<String, LootTable> TABLES = new ConcurrentHashMap<>();

    private LootRegistry() {
    }

    public static void put(String path, LootTable table) {
        TABLES.put(normalize(path), table);
    }

    public static LootTable get(String path) {
        if (path == null) {
            return null;
        }
        return TABLES.get(normalize(path));
    }

    public static boolean has(String path) {
        return get(path) != null;
    }

    public static int size() {
        return TABLES.size();
    }

    public static List<Item> roll(String path, LootContext context) {
        LootTable table = get(path);
        return table == null ? List.of() : table.roll(context, LootRegistry::get);
    }

    public static void clear() {
        TABLES.clear();
    }

    private static String normalize(String path) {
        String cleaned = path.replace('\\', '/').toLowerCase(Locale.ROOT);
        while (cleaned.startsWith("/")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.endsWith(".json")) {
            cleaned = cleaned.substring(0, cleaned.length() - ".json".length());
        }
        if (cleaned.startsWith("loot_tables/")) {
            cleaned = cleaned.substring("loot_tables/".length());
        }
        return cleaned;
    }
}
