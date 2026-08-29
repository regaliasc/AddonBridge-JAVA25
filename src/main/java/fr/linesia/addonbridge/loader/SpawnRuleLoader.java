package fr.linesia.addonbridge.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.pack.AddonPack;
import fr.linesia.addonbridge.runtime.AddonRegistry;
import fr.linesia.addonbridge.spawn.AddonSpawnRule;
import org.powernukkitx.level.entity.condition.Condition;
import org.powernukkitx.level.entity.condition.ConditionBiomeFilter;
import org.powernukkitx.level.entity.condition.ConditionBrightnessFilter;
import org.powernukkitx.level.entity.condition.ConditionDifficultyFilter;
import org.powernukkitx.level.entity.condition.ConditionHeightFilter;
import org.powernukkitx.level.entity.condition.ConditionInAir;
import org.powernukkitx.level.entity.condition.ConditionPopulationControl;
import org.powernukkitx.level.entity.condition.ConditionSpawnOnBlockFilter;
import org.powernukkitx.level.entity.condition.ConditionSpawnOnGround;
import org.powernukkitx.level.entity.condition.ConditionSpawnOnSurface;
import org.powernukkitx.level.entity.condition.ConditionSpawnUnderground;
import org.powernukkitx.level.entity.condition.ConditionSpawnUnderwater;
import org.powernukkitx.registry.Registries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

public final class SpawnRuleLoader {

    private final Log log;
    private final LoadReport report;

    public SpawnRuleLoader(Log log, LoadReport report) {
        this.log = log;
        this.report = report;
    }

    public void load(AddonPack pack) {
        Path root = pack.root().resolve("spawn_rules");
        if (!Files.isDirectory(root)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(root)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .forEach(this::register);
        } catch (IOException e) {
            log.warn("Unreadable spawn rule folder: " + root, e);
        }
    }

    private void register(Path file) {
        JsonObject root;
        try {
            root = Json.readObject(file);
        } catch (IOException | RuntimeException e) {
            report.addFailure();
            log.warn("Unreadable spawn rule: " + file.getFileName(), e);
            return;
        }
        JsonObject rules = Json.obj(root, "minecraft:spawn_rules");
        JsonObject description = Json.obj(rules, "description");
        String identifier = Json.string(description, "identifier", null);
        if (identifier == null) {
            return;
        }
        if (!AddonRegistry.hasEntity(identifier)) {
            log.detail("Spawn rule without a registered entity, skipped: " + identifier);
            return;
        }

        List<Condition> conditions = new ArrayList<>();
        conditions.add(new ConditionInAir());
        int herdMin = 1;
        int herdMax = 1;
        int weight = 1;

        String population = Json.string(description, "population_control", null);
        ConditionPopulationControl.Category category = category(population);
        if (category != null) {
            conditions.add(new ConditionPopulationControl(category));
        }

        JsonArray groups = Json.array(rules, "conditions");
        if (groups != null) {
            for (JsonElement element : groups) {
                if (!element.isJsonObject()) {
                    continue;
                }
                for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                    JsonObject value = entry.getValue().isJsonObject()
                            ? entry.getValue().getAsJsonObject() : new JsonObject();
                    switch (strip(entry.getKey())) {
                        case "spawns_on_surface" -> conditions.add(new ConditionSpawnOnSurface());
                        case "spawns_underground" -> conditions.add(new ConditionSpawnUnderground());
                        case "spawns_underwater" -> conditions.add(new ConditionSpawnUnderwater());
                        case "spawns_on_block_filter" -> {
                            List<String> blocks = Json.strings(entry.getValue());
                            if (!blocks.isEmpty()) {
                                conditions.add(new ConditionSpawnOnBlockFilter(blocks.toArray(new String[0])));
                            }
                            conditions.add(new ConditionSpawnOnGround());
                        }
                        case "brightness_filter" -> {
                            Integer min = Json.integer(value, "min");
                            Integer max = Json.integer(value, "max");
                            conditions.add(new ConditionBrightnessFilter(
                                    min == null ? 0 : min, max == null ? 15 : max));
                        }
                        case "height_filter" -> {
                            Integer min = Json.integer(value, "min");
                            Integer max = Json.integer(value, "max");
                            conditions.add(new ConditionHeightFilter(
                                    min == null ? -64 : min, max == null ? 320 : max));
                        }
                        case "difficulty_filter" -> conditions.add(new ConditionDifficultyFilter());
                        case "biome_filter" -> {
                            List<String> tags = biomeTags(entry.getValue());
                            if (!tags.isEmpty()) {
                                conditions.add(new ConditionBiomeFilter(tags.toArray(new String[0])));
                            }
                        }
                        case "herd" -> {
                            Integer min = Json.integer(value, "min_size");
                            Integer max = Json.integer(value, "max_size");
                            herdMin = min == null ? herdMin : Math.max(1, min);
                            herdMax = max == null ? Math.max(herdMin, herdMax) : Math.max(herdMin, max);
                        }
                        case "weight" -> {
                            Integer defaultWeight = Json.integer(value, "default");
                            weight = defaultWeight == null ? weight : Math.max(1, defaultWeight);
                        }
                        default -> {
                        }
                    }
                }
            }
        }

        try {
            Registries.ENTITY.registerSpawner(new AddonSpawnRule(identifier, herdMin, herdMax, weight,
                    conditions.toArray(new Condition[0])));
            report.addSpawnRule();
        } catch (RuntimeException e) {
            report.addFailure();
            log.warn("Spawn rule not registered: " + identifier, e);
        }
    }

    private static List<String> biomeTags(JsonElement element) {
        List<String> tags = new ArrayList<>(Json.strings(element));
        if (element != null && element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            tags.addAll(Json.strings(object.get("test")));
            tags.addAll(Json.strings(object.get("value")));
            JsonArray any = Json.array(object, "any_of");
            JsonArray all = Json.array(object, "all_of");
            for (JsonArray group : new JsonArray[]{any, all}) {
                if (group == null) {
                    continue;
                }
                for (JsonElement nested : group) {
                    if (nested.isJsonObject()) {
                        String value = Json.string(nested.getAsJsonObject(), "value", null);
                        if (value != null) {
                            tags.add(value);
                        }
                    }
                }
            }
        }
        tags.removeIf(tag -> tag == null || tag.isBlank() || "has_biome_tag".equals(tag));
        return tags;
    }

    private static ConditionPopulationControl.Category category(String name) {
        if (name == null) {
            return null;
        }
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "animal" -> ConditionPopulationControl.Category.ANIMAL;
            case "monster" -> ConditionPopulationControl.Category.MONSTER;
            case "water_animal" -> ConditionPopulationControl.Category.WATER_ANIMAL;
            case "ambient" -> ConditionPopulationControl.Category.AMBIENT;
            default -> null;
        };
    }

    private static String strip(String key) {
        return key.startsWith("minecraft:") ? key.substring("minecraft:".length()) : key;
    }
}
