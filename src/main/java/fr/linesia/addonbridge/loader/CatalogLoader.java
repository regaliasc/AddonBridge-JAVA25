package fr.linesia.addonbridge.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.pack.AddonPack;
import fr.linesia.addonbridge.spec.Components;
import org.powernukkitx.item.customitem.data.CreativeCategory;
import org.powernukkitx.network.protocol.types.inventory.creative.CreativeCustomGroups;
import org.powernukkitx.registry.CreativeItemRegistry;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public final class CatalogLoader {

    private final Log log;
    private final LoadReport report;
    private boolean defined;

    public CatalogLoader(Log log, LoadReport report) {
        this.log = log;
        this.report = report;
    }

    public void load(AddonPack pack) {
        Path root = pack.root().resolve("item_catalog");
        if (!Files.isDirectory(root)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(root)) {
            List<Path> files = new ArrayList<>();
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .forEach(files::add);
            for (Path file : files) {
                read(file);
            }
        } catch (IOException e) {
            log.warn("Creative catalog unreadable: " + root, e);
        }
    }

    private void read(Path file) {
        JsonObject root;
        try {
            root = Json.readObject(file);
        } catch (IOException | RuntimeException e) {
            report.addFailure();
            log.warn("Unreadable catalog: " + file.getFileName(), e);
            return;
        }
        JsonObject catalog = Json.obj(root, "minecraft:crafting_items_catalog");
        JsonArray categories = catalog == null ? null : Json.array(catalog, "categories");
        if (categories == null) {
            return;
        }
        for (JsonElement categoryElement : categories) {
            if (!categoryElement.isJsonObject()) {
                continue;
            }
            JsonObject categoryObject = categoryElement.getAsJsonObject();
            CreativeCategory category = Components.category(Json.string(categoryObject, "category_name", null));
            if (category == null || category == CreativeCategory.NONE) {
                continue;
            }
            JsonArray groups = Json.array(categoryObject, "groups");
            if (groups == null) {
                continue;
            }
            for (JsonElement groupElement : groups) {
                if (groupElement.isJsonObject()) {
                    define(category, groupElement.getAsJsonObject());
                }
            }
        }
    }

    private void define(CreativeCategory category, JsonObject group) {
        JsonObject identifier = Json.obj(group, "group_identifier");
        String name = Json.string(identifier, "name", null);
        String icon = Json.string(identifier, "icon", null);
        if (name == null || name.isBlank()) {
            return;
        }
        List<String> items = Json.strings(group.get("items"));
        if (icon == null || icon.isBlank()) {
            icon = items.isEmpty() ? "minecraft:stone" : items.get(0);
        }
        try {
            CreativeCustomGroups.define(category.getItemCategory(), name, icon);
            for (String item : items) {
                CreativeItemRegistry.ITEM_GROUP_MAP.put(item, name);
            }
            defined = true;
            report.addGroup();
        } catch (RuntimeException e) {
            report.addFailure();
            log.warn("Creative group skipped: " + name, e);
        }
    }

    public boolean defined() {
        return defined;
    }

    public void commit() {
        if (!defined) {
            return;
        }
        try {
            org.powernukkitx.registry.CreativeGroupsRegistry.register();
        } catch (RuntimeException e) {
            log.warn("Creative group injection failed", e);
        }
    }
}
