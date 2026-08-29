package fr.linesia.addonbridge.loader;

import com.google.gson.JsonObject;
import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.pack.AddonPack;
import fr.linesia.addonbridge.runtime.AddonRegistry;
import fr.linesia.addonbridge.runtime.ClassFactory;
import fr.linesia.addonbridge.runtime.EnumStates;
import fr.linesia.addonbridge.spec.BlockSpec;
import fr.linesia.addonbridge.spec.EntitySpec;
import fr.linesia.addonbridge.spec.ItemSpec;
import fr.linesia.addonbridge.spec.Components;
import fr.linesia.addonbridge.spec.LoadOptions;
import org.powernukkitx.block.Block;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.item.Item;
import org.powernukkitx.plugin.Plugin;
import org.cloudburstmc.protocol.bedrock.data.payload.creative.CreativeGroupInfoPayload;
import org.cloudburstmc.protocol.bedrock.data.payload.creative.CreativeItemEntryPayload;
import org.cloudburstmc.protocol.bedrock.data.payload.creative.CreativeItemCategory;
import org.powernukkitx.item.customitem.data.CreativeCategory;
import org.powernukkitx.registry.CreativeItemRegistry;
import org.powernukkitx.registry.Registries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.stream.Stream;

public final class BehaviorLoader {

    private static final List<String> CATEGORY_ORDER =
            List.of("construction", "nature", "equipment", "items", "none", "commands");

    private final Plugin plugin;
    private final ClassFactory classes;
    private final Log log;
    private final LoadReport report;
    private final LoadOptions options;
    private final EnumStates enums;
    private final List<BlockSpec> blocks = new ArrayList<>();
    private final List<ItemSpec> items = new ArrayList<>();
    private final Map<String, PendingGroup> pendingGroups = new LinkedHashMap<>();
    private final Map<String, String> groupByIdentifier = new LinkedHashMap<>();
    private int creativeBudget;
    private int creativeSkipped;
    private boolean definedGroups;

    public BehaviorLoader(Plugin plugin, ClassFactory classes, Log log, LoadReport report, LoadOptions options) {
        this.plugin = plugin;
        this.classes = classes;
        this.log = log;
        this.report = report;
        this.options = options;
        this.enums = new EnumStates(classes);
        this.creativeBudget = options.creativeMenuLimit() <= 0
                ? Integer.MAX_VALUE : options.creativeMenuLimit();
    }

    public int creativeSkipped() {
        return creativeSkipped;
    }

    private LoadOptions creativeAware() {
        if (!options.creativeMenu()) {
            return options;
        }
        if (creativeBudget > 0) {
            creativeBudget--;
            return options;
        }
        creativeSkipped++;
        return options.withoutCreativeMenu();
    }

    public void collectBlocks(AddonPack pack) {
        for (Path file : jsonFiles(pack.root().resolve("blocks"))) {
            JsonObject root = read(file);
            if (root == null) {
                continue;
            }
            BlockSpec spec = BlockSpec.parse(pack.source(), root, options, enums);
            if (spec == null) {
                continue;
            }
            if (AddonRegistry.hasBlock(spec.identifier())) {
                log.detail("Block already defined, skipped: " + spec.identifier());
                continue;
            }
            AddonRegistry.putBlock(spec);
            blocks.add(spec);
        }
    }

    public void collectItems(AddonPack pack) {
        for (Path file : jsonFiles(pack.root().resolve("items"))) {
            JsonObject root = read(file);
            if (root == null) {
                continue;
            }
            ItemSpec spec = ItemSpec.parse(pack.source(), root, options);
            if (spec == null) {
                continue;
            }
            if (AddonRegistry.hasItem(spec.identifier())) {
                log.detail("Item already defined, skipped: " + spec.identifier());
                continue;
            }
            if (AddonRegistry.hasBlock(spec.identifier())) {
                log.detail("Item backed by a block of the same identifier, skipped: "
                        + spec.identifier());
                continue;
            }
            AddonRegistry.putItem(spec);
            items.add(spec);
        }
    }

    public void commit() {
        blocks.sort(creativeOrder(BlockSpec::creativeCategory, BlockSpec::creativeGroup));
        for (BlockSpec spec : blocks) {
            spec.applyCreativeGroup(ownGroup(spec.source(), spec.creativeCategory(),
                    spec.creativeGroup(), spec.identifier()));
            registerBlock(spec);
        }
        items.sort(creativeOrder(ItemSpec::creativeCategory, ItemSpec::creativeGroup));
        for (ItemSpec spec : items) {
            spec.applyCreativeGroup(ownGroup(spec.source(), spec.creativeCategory(),
                    spec.creativeGroup(), spec.identifier()));
            registerItem(spec);
        }
        blocks.clear();
        items.clear();
    }

    private static final String VANILLA_GROUP = "itemGroup.name.";

    private String ownGroup(String source, String category, String group, String identifier) {
        int marker = group.indexOf(VANILLA_GROUP);
        if (!options.creativeGroupPerAddon() || !options.creativeMenu() || marker < 0) {
            return null;
        }
        String suffix = group.substring(marker + VANILLA_GROUP.length());
        String name = readable(source) + " " + readable(suffix);
        pendingGroups.computeIfAbsent(name,
                key -> new PendingGroup(Components.category(category), key, identifier));
        groupByIdentifier.put(identifier, name);
        return name;
    }

    private static String readable(String raw) {
        String spaced = raw.replace('_', ' ').replaceAll("(?<=[a-z])(?=[A-Z])", " ").trim();
        if (spaced.isEmpty()) {
            return spaced;
        }
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    public void injectCreativeGroups() {
        if (pendingGroups.isEmpty()) {
            return;
        }
        Map<String, Integer> assigned = new LinkedHashMap<>();
        var groups = Registries.CREATIVE.getGroupList();
        int index = groups.size();
        for (PendingGroup group : pendingGroups.values()) {
            CreativeCategory category = group.category == null
                    ? CreativeCategory.ITEMS : group.category;
            try {
                CreativeGroupInfoPayload payload = new CreativeGroupInfoPayload();
                payload.setCreativeCategory(CreativeItemCategory.valueOf(category.name()));
                payload.setName(group.name);
                payload.setGroupIconItem(Item.get(group.icon).toNetwork());
                groups.add(payload);
                assigned.put(group.name, index);
                index++;
                definedGroups = true;
                report.addGroup();
            } catch (RuntimeException e) {
                log.warn("Creative group skipped: " + group.name, e);
            }
        }
        pendingGroups.clear();
        if (assigned.isEmpty()) {
            return;
        }
        int moved = 0;
        for (CreativeItemEntryPayload entry : CreativeItemRegistry.ITEM_DATA) {
            String id = entry.getItemInstance().getDefinition().getIdentifier();
            String group = groupByIdentifier.get(id);
            Integer target = group == null ? null : assigned.get(group);
            if (target != null && entry.getGroupIndex() != target) {
                entry.setGroupIndex(target);
                moved++;
            }
        }
        groupByIdentifier.clear();
        log.info("Creative menu: " + assigned.size() + " addon groups appended, "
                + moved + " entries moved out of the vanilla groups.");
    }

    public boolean definedCreativeGroups() {
        return definedGroups;
    }

    private record PendingGroup(CreativeCategory category, String name, String icon) {
    }

    private static <T> Comparator<T> creativeOrder(
            java.util.function.Function<T, String> category,
            java.util.function.Function<T, String> group) {
        return Comparator
                .<T>comparingInt(spec -> categoryRank(category.apply(spec)))
                .thenComparing(spec -> group.apply(spec).toLowerCase(Locale.ROOT));
    }

    private static int categoryRank(String category) {
        int index = CATEGORY_ORDER.indexOf(category == null ? "items" : category.toLowerCase(Locale.ROOT));
        return index < 0 ? CATEGORY_ORDER.size() : index;
    }

    private void registerBlock(BlockSpec spec) {
        try {
            spec.applyOptions(creativeAware());
            Class<? extends Block> generated = classes.blockClass(spec.identifier());
            Registries.BLOCK.registerCustomBlock(plugin, generated);
            report.addBlock();
            report.warnAll(spec.warnings());
        } catch (Throwable e) {
            report.addFailure();
            log.warn("Block not registered: " + spec.identifier(), e);
        }
    }

    private void registerItem(ItemSpec spec) {
        try {
            spec.applyOptions(creativeAware());
            Class<? extends Item> generated = classes.itemClass(spec.identifier());
            Registries.ITEM.registerCustomItem(plugin, generated);
            report.addItem();
            report.warnAll(spec.warnings());
        } catch (Throwable e) {
            report.addFailure();
            log.warn("Item not registered: " + spec.identifier(), e);
        }
    }

    public void loadEntities(AddonPack pack) {
        for (Path file : jsonFiles(pack.root().resolve("entities"))) {
            JsonObject root = read(file);
            if (root == null) {
                continue;
            }
            EntitySpec spec = EntitySpec.parse(pack.source(), root, options);
            if (spec == null) {
                continue;
            }
            if (spec.identifier().startsWith("minecraft:")) {
                log.detail("Vanilla entity override skipped: " + spec.identifier());
                continue;
            }
            if (AddonRegistry.hasEntity(spec.identifier())) {
                log.detail("Entity already defined, skipped: " + spec.identifier());
                continue;
            }
            try {
                AddonRegistry.putEntity(spec);
                Class<? extends Entity> generated = classes.entityClass(spec.identifier(), spec.isProjectile());
                Registries.ENTITY.registerCustomEntity(plugin, generated);
                report.addEntity();
                report.warnAll(spec.warnings());
            } catch (Throwable e) {
                report.addFailure();
                log.warn("Entity not registered: " + spec.identifier(), e);
            }
        }
    }

    private JsonObject read(Path file) {
        try {
            return Json.readObject(file);
        } catch (IOException | RuntimeException e) {
            report.addFailure();
            log.warn("Unreadable JSON: " + file.getFileName(), e);
            return null;
        }
    }

    private List<Path> jsonFiles(Path root) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.walk(root)) {
            List<Path> files = new ArrayList<>();
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .forEach(files::add);
            return files;
        } catch (IOException e) {
            log.warn("Unreadable folder: " + root, e);
            return List.of();
        }
    }
}
