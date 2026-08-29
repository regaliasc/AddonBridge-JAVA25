package fr.linesia.addonbridge.runtime;

import fr.linesia.addonbridge.spec.BlockSpec;
import fr.linesia.addonbridge.spec.EntitySpec;
import fr.linesia.addonbridge.spec.ItemSpec;
import org.powernukkitx.block.BlockProperties;
import org.powernukkitx.block.customblock.CustomBlock;
import org.powernukkitx.block.customblock.CustomBlockDefinition;
import org.powernukkitx.entity.custom.CustomEntityDefinition;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.customitem.CustomItem;
import org.powernukkitx.item.customitem.CustomItemDefinition;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AddonRegistry {

    private static final Map<String, ItemSpec> ITEMS = new ConcurrentHashMap<>();
    private static final Map<String, BlockSpec> BLOCKS = new ConcurrentHashMap<>();
    private static final Map<String, EntitySpec> ENTITIES = new ConcurrentHashMap<>();
    private static final Map<String, CustomItemDefinition> ITEM_DEFINITIONS = new ConcurrentHashMap<>();
    private static final Map<String, CustomBlockDefinition> BLOCK_DEFINITIONS = new ConcurrentHashMap<>();
    private static final Map<String, Object> DIGGERS = new ConcurrentHashMap<>();
    private static final Object NO_DIGGER = new Object();

    private AddonRegistry() {
    }

    public static void putItem(ItemSpec spec) {
        ITEMS.put(spec.identifier(), spec);
    }

    public static void putBlock(BlockSpec spec) {
        BLOCKS.put(spec.identifier(), spec);
    }

    public static void putEntity(EntitySpec spec) {
        ENTITIES.put(spec.identifier(), spec);
    }

    public static boolean hasItem(String identifier) {
        return ITEMS.containsKey(identifier);
    }

    public static boolean hasBlock(String identifier) {
        return BLOCKS.containsKey(identifier);
    }

    public static boolean hasEntity(String identifier) {
        return ENTITIES.containsKey(identifier);
    }

    public static BlockSpec block(String identifier) {
        return BLOCKS.get(identifier);
    }

    public static ItemSpec item(String identifier) {
        return ITEMS.get(identifier);
    }

    public static DiggerRules digger(String identifier) {
        Object cached = DIGGERS.computeIfAbsent(identifier, id -> {
            ItemSpec spec = ITEMS.get(id);
            DiggerRules rules = spec == null ? null : DiggerRules.parse(spec.digger());
            return rules == null ? NO_DIGGER : rules;
        });
        return cached == NO_DIGGER ? null : (DiggerRules) cached;
    }

    public static Collection<ItemSpec> items() {
        return ITEMS.values();
    }

    public static Collection<BlockSpec> blocks() {
        return BLOCKS.values();
    }

    public static EntitySpec entity(String identifier) {
        return ENTITIES.get(identifier);
    }

    public static Collection<EntitySpec> entities() {
        return ENTITIES.values();
    }

    public static BlockProperties blockProperties(String identifier) {
        BlockSpec spec = BLOCKS.get(identifier);
        if (spec == null) {
            throw new IllegalStateException("Unknown addon block: " + identifier);
        }
        return spec.properties();
    }

    public static CustomEntityDefinition entityDefinition(String identifier) {
        EntitySpec spec = ENTITIES.get(identifier);
        if (spec == null) {
            throw new IllegalStateException("Unknown addon entity: " + identifier);
        }
        return spec.definition();
    }

    public static <T extends Item & CustomItem> CustomItemDefinition itemDefinition(T item) {
        String id = item.getId();
        CustomItemDefinition cached = ITEM_DEFINITIONS.get(id);
        if (cached != null) {
            return cached;
        }
        ItemSpec spec = ITEMS.get(id);
        if (spec == null) {
            throw new IllegalStateException("Unknown addon item: " + id);
        }
        CustomItemDefinition definition = spec.build(item);
        ITEM_DEFINITIONS.put(id, definition);
        return definition;
    }

    public static CustomBlockDefinition blockDefinition(CustomBlock block) {
        return BLOCK_DEFINITIONS.computeIfAbsent(block.getId(), id -> {
            BlockSpec spec = BLOCKS.get(id);
            if (spec == null) {
                throw new IllegalStateException("Unknown addon block: " + id);
            }
            return spec.build(block);
        });
    }

    public static void clear() {
        ITEMS.clear();
        BLOCKS.clear();
        ENTITIES.clear();
        ITEM_DEFINITIONS.clear();
        BLOCK_DEFINITIONS.clear();
        DIGGERS.clear();
    }
}
