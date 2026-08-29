package fr.linesia.addonbridge.runtime;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.spec.EntitySpec;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLiving;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class EntityEvents {

    private static final int MAX_DEPTH = 6;

    private EntityEvents() {
    }

    public static boolean trigger(Entity entity, String eventName) {
        EntitySpec spec = AddonRegistry.entity(entity.getIdentifier());
        if (spec == null || eventName == null) {
            return false;
        }
        JsonObject event = Json.obj(spec.events(), eventName);
        if (event == null) {
            return false;
        }
        List<String> added = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        collect(event, added, removed, 0);
        apply(entity, spec, added, removed);
        return true;
    }

    private static void collect(JsonObject event, List<String> added, List<String> removed, int depth) {
        if (event == null || depth > MAX_DEPTH) {
            return;
        }
        JsonObject add = Json.obj(event, "add");
        if (add != null) {
            added.addAll(Json.strings(add.get("component_groups")));
        }
        JsonObject remove = Json.obj(event, "remove");
        if (remove != null) {
            removed.addAll(Json.strings(remove.get("component_groups")));
        }
        JsonArray sequence = Json.array(event, "sequence");
        if (sequence != null) {
            for (JsonElement step : sequence) {
                if (step.isJsonObject()) {
                    collect(step.getAsJsonObject(), added, removed, depth + 1);
                }
            }
        }
        JsonArray randomize = Json.array(event, "randomize");
        if (randomize != null && !randomize.isEmpty()) {
            JsonElement pick = randomize.get((int) (Math.random() * randomize.size()));
            if (pick.isJsonObject()) {
                collect(pick.getAsJsonObject(), added, removed, depth + 1);
            }
        }
    }

    private static void apply(Entity entity, EntitySpec spec, List<String> added, List<String> removed) {
        for (String group : added) {
            JsonObject components = Json.obj(spec.componentGroups(), group);
            if (components != null) {
                applyComponents(entity, components);
            }
        }
        if (!removed.isEmpty() && entity instanceof EntityLiving living && living.isAlive()) {
            for (String group : removed) {
                JsonObject components = Json.obj(spec.componentGroups(), group);
                if (components != null && components.has("minecraft:is_baby")) {
                    entity.setBaby(false);
                }
            }
        }
    }

    private static void applyComponents(Entity entity, JsonObject components) {
        for (var entry : components.entrySet()) {
            String key = entry.getKey().toLowerCase(Locale.ROOT);
            JsonObject value = entry.getValue().isJsonObject() ? entry.getValue().getAsJsonObject() : null;
            switch (key) {
                case "minecraft:health" -> {
                    Integer max = value == null ? null : Json.integer(value, "max");
                    Integer current = value == null ? null : Json.integer(value, "value");
                    if (max != null) {
                        entity.setHealthMax(max);
                    }
                    if (current != null) {
                        entity.setHealthCurrent(current);
                    }
                }
                case "minecraft:scale" -> {
                    Float scale = value == null ? null : Json.decimal(value, "value");
                    if (scale != null) {
                        entity.setScale(scale);
                    }
                }
                case "minecraft:is_baby" -> entity.setBaby(true);
                case "minecraft:instant_despawn", "minecraft:despawn" -> entity.close();
                case "minecraft:collision_box" -> {
                    Float width = value == null ? null : Json.decimal(value, "width");
                    Float height = value == null ? null : Json.decimal(value, "height");
                    if (width != null || height != null) {
                        entity.recalculateBoundingBox(true);
                    }
                }
                case "minecraft:rideable" -> {
                }
                case "minecraft:movement" -> {
                }
                case "minecraft:fire_immune" -> entity.setOnFire(0);
                case "minecraft:nameable" -> {
                }
                default -> {
                }
            }
        }
    }
}
