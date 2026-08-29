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
import fr.linesia.addonbridge.spec.LoadOptions;
import org.powernukkitx.block.Block;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.item.Item;
import org.powernukkitx.plugin.Plugin;
import org.powernukkitx.registry.Registries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class BehaviorLoader {

    private final Plugin plugin;
    private final ClassFactory classes;
    private final Log log;
    private final LoadReport report;
    private final LoadOptions options;
    private final EnumStates enums;
    private int creativeBudget;
    private int creativeSkipped;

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

    public void loadItems(AddonPack pack) {
        for (Path file : jsonFiles(pack.root().resolve("items"))) {
            JsonObject root = read(file);
            if (root == null) {
                continue;
            }
            ItemSpec spec = ItemSpec.parse(pack.source(), root, creativeAware());
            if (spec == null) {
                continue;
            }
            if (AddonRegistry.hasBlock(spec.identifier())) {
                log.detail("Item backed by a block of the same identifier, skipped: " + spec.identifier());
                continue;
            }
            if (AddonRegistry.hasItem(spec.identifier())) {
                log.detail("Item already defined, skipped: " + spec.identifier());
                continue;
            }
            try {
                AddonRegistry.putItem(spec);
                Class<? extends Item> generated = classes.itemClass(spec.identifier());
                Registries.ITEM.registerCustomItem(plugin, generated);
                report.addItem();
                report.warnAll(spec.warnings());
            } catch (Throwable e) {
                report.addFailure();
                log.warn("Item not registered: " + spec.identifier(), e);
            }
        }
    }

    public void loadBlocks(AddonPack pack) {
        for (Path file : jsonFiles(pack.root().resolve("blocks"))) {
            JsonObject root = read(file);
            if (root == null) {
                continue;
            }
            BlockSpec spec = BlockSpec.parse(pack.source(), root, creativeAware(), enums);
            if (spec == null) {
                continue;
            }
            if (AddonRegistry.hasBlock(spec.identifier())) {
                log.detail("Block already defined, skipped: " + spec.identifier());
                continue;
            }
            try {
                AddonRegistry.putBlock(spec);
                Class<? extends Block> generated = classes.blockClass(spec.identifier());
                Registries.BLOCK.registerCustomBlock(plugin, generated);
                report.addBlock();
                report.warnAll(spec.warnings());
            } catch (Throwable e) {
                report.addFailure();
                log.warn("Block not registered: " + spec.identifier(), e);
            }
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
