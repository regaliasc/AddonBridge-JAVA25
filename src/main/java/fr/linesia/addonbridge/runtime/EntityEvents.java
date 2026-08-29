package fr.linesia.addonbridge.runtime;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.script.ScriptRuntime;
import fr.linesia.addonbridge.spec.Components;
import fr.linesia.addonbridge.spec.EntitySpec;
import org.powernukkitx.entity.Entity;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

public final class EntityEvents {

    private static final int MAX_DEPTH = 8;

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
        Outcome outcome = new Outcome();
        collect(spec, entity, event, outcome, 0);
        for (String command : outcome.commands) {
            ScriptRuntime.dispatch(entity, command);
        }
        if (entity instanceof AddonEntity addon) {
            addon.applyGroups(outcome.added, outcome.removed);
        }
        return true;
    }

    private static void collect(EntitySpec spec, Entity entity, JsonObject event,
                                Outcome outcome, int depth) {
        if (event == null || depth > MAX_DEPTH) {
            return;
        }
        if (!Filters.matches(Json.obj(event, "filters"), entity)) {
            return;
        }
        JsonObject add = Json.obj(event, "add");
        if (add != null) {
            outcome.added.addAll(Json.strings(add.get("component_groups")));
        }
        JsonObject remove = Json.obj(event, "remove");
        if (remove != null) {
            outcome.removed.addAll(Json.strings(remove.get("component_groups")));
        }
        String trigger = triggerName(event.get("trigger"));
        if (trigger != null) {
            collect(spec, entity, Json.obj(spec.events(), trigger), outcome, depth + 1);
        }
        for (String command : Json.strings(event.get("run_command"))) {
            outcome.commands.add(command);
        }
        JsonObject run = Json.obj(event, "run_command");
        if (run != null) {
            outcome.commands.addAll(Json.strings(run.get("command")));
        }
        JsonArray sequence = Json.array(event, "sequence");
        if (sequence != null) {
            for (JsonElement step : sequence) {
                if (step.isJsonObject()) {
                    collect(spec, entity, step.getAsJsonObject(), outcome, depth + 1);
                }
            }
        }
        JsonArray randomize = Json.array(event, "randomize");
        if (randomize != null && !randomize.isEmpty()) {
            JsonObject pick = weighted(randomize);
            if (pick != null) {
                collect(spec, entity, pick, outcome, depth + 1);
            }
        }
    }

    private static String triggerName(JsonElement element) {
        String direct = Components.asString(element);
        if (direct != null) {
            return direct;
        }
        return element != null && element.isJsonObject()
                ? Json.string(element.getAsJsonObject(), "event", null) : null;
    }

    private static JsonObject weighted(JsonArray options) {
        double total = 0;
        for (JsonElement element : options) {
            if (element.isJsonObject()) {
                Float weight = Json.decimal(element.getAsJsonObject(), "weight");
                total += weight == null ? 1 : Math.max(0, weight);
            }
        }
        if (total <= 0) {
            return null;
        }
        double roll = ThreadLocalRandom.current().nextDouble(total);
        for (JsonElement element : options) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject option = element.getAsJsonObject();
            Float weight = Json.decimal(option, "weight");
            roll -= weight == null ? 1 : Math.max(0, weight);
            if (roll <= 0) {
                return option;
            }
        }
        return null;
    }

    private static final class Outcome {

        private final Set<String> added = new LinkedHashSet<>();
        private final Set<String> removed = new LinkedHashSet<>();
        private final List<String> commands = new ArrayList<>();
    }

    static final class Filters {

        private Filters() {
        }

        static boolean matches(JsonObject filters, Entity entity) {
            if (filters == null) {
                return true;
            }
            JsonArray allOf = Json.array(filters, "all_of");
            if (allOf != null) {
                for (JsonElement element : allOf) {
                    if (element.isJsonObject() && !matches(element.getAsJsonObject(), entity)) {
                        return false;
                    }
                }
                return true;
            }
            JsonArray anyOf = Json.array(filters, "any_of");
            if (anyOf != null) {
                for (JsonElement element : anyOf) {
                    if (element.isJsonObject() && matches(element.getAsJsonObject(), entity)) {
                        return true;
                    }
                }
                return anyOf.isEmpty();
            }
            JsonArray noneOf = Json.array(filters, "none_of");
            if (noneOf != null) {
                for (JsonElement element : noneOf) {
                    if (element.isJsonObject() && matches(element.getAsJsonObject(), entity)) {
                        return false;
                    }
                }
                return true;
            }
            return test(filters, entity);
        }

        private static boolean test(JsonObject filter, Entity entity) {
            String test = Json.string(filter, "test", null);
            if (test == null) {
                return true;
            }
            String operator = Json.string(filter, "operator", "==");
            JsonElement value = filter.get("value");
            return switch (test.toLowerCase(Locale.ROOT)) {
                case "is_family" -> compare(operator,
                        entity.typeFamily() != null
                                && entity.typeFamily().contains(Components.asString(value)));
                case "is_baby" -> compare(operator, entity.isBaby() == boolValue(value, true));
                case "has_tag" -> compare(operator, entity.containTag(Components.asString(value)));
                case "random_chance" -> {
                    Integer chance = Components.asInt(value);
                    yield chance == null || chance <= 1
                            || ThreadLocalRandom.current().nextInt(chance) == 0;
                }
                case "is_riding" -> compare(operator, entity.isRiding() == boolValue(value, true));
                case "has_component" -> {
                    String component = Components.asString(value);
                    yield compare(operator, entity instanceof AddonEntity addon
                            && component != null && addon.components().has(component));
                }
                default -> true;
            };
        }

        private static boolean boolValue(JsonElement value, boolean fallback) {
            Boolean parsed = Components.asBool(value);
            return parsed == null ? fallback : parsed;
        }

        private static boolean compare(String operator, boolean result) {
            return switch (operator) {
                case "!=", "not", "<>" -> !result;
                default -> result;
            };
        }
    }
}
