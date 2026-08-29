package fr.linesia.addonbridge.spec;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.ai.BehaviorMapper;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.custom.CustomEntityDefinition;

import java.util.ArrayList;
import java.util.List;

public final class EntitySpec {

    private final String source;
    private final String identifier;
    private final JsonObject description;
    private final JsonObject components;
    private final LoadOptions options;
    private final List<String> warnings = new ArrayList<>();
    private CustomEntityDefinition definition;

    private EntitySpec(String source, String identifier, JsonObject description, JsonObject components,
                       LoadOptions options) {
        this.source = source;
        this.identifier = identifier;
        this.description = description;
        this.components = components;
        this.options = options;
    }

    public static EntitySpec parse(String source, JsonObject root, LoadOptions options) {
        JsonObject entity = Json.obj(root, "minecraft:entity");
        if (entity == null) {
            return null;
        }
        JsonObject description = Json.obj(entity, "description");
        String identifier = Json.string(description, "identifier", null);
        if (identifier == null || !identifier.contains(":")) {
            return null;
        }
        JsonObject components = Json.obj(entity, "components");
        return new EntitySpec(source, identifier, description,
                components == null ? new JsonObject() : components, options);
    }

    public String identifier() {
        return identifier;
    }

    public String source() {
        return source;
    }

    public List<String> warnings() {
        return warnings;
    }

    public IBehaviorGroup behaviorGroup(EntityIntelligent entity) {
        if (!options.entityAi() || !BehaviorMapper.declaresBehaviors(components)) {
            return null;
        }
        JsonObject movement = Json.obj(components, "minecraft:movement");
        Float speed = movement == null ? null : Json.decimal(movement, "value");
        try {
            return BehaviorMapper.build(entity, components, speed == null ? 0f : speed);
        } catch (RuntimeException e) {
            warnings.add(identifier + " -> AI skipped (" + e.getMessage() + ")");
            return null;
        }
    }

    public String lootTable() {
        JsonElement loot = components.get("minecraft:loot");
        String direct = Components.asString(loot);
        if (direct != null) {
            return direct;
        }
        return loot != null && loot.isJsonObject()
                ? Json.string(loot.getAsJsonObject(), "table", null)
                : null;
    }

    public synchronized CustomEntityDefinition definition() {
        if (definition == null) {
            definition = build();
        }
        return definition;
    }

    private CustomEntityDefinition build() {
        CustomEntityDefinition.SimpleBuilder builder = CustomEntityDefinition.simpleBuilder(identifier);
        Boolean spawnable = Json.bool(description, "is_spawnable");
        Boolean summonable = Json.bool(description, "is_summonable");
        safe("is_spawnable", () -> builder.hasSpawnEgg(spawnable == null || spawnable));
        safe("is_summonable", () -> builder.isSummonable(summonable == null || summonable));
        safe("name", () -> builder.originalName(readableName()));

        applyCollisionBox(builder);
        applyHealth(builder);
        applyMovement(builder);
        applyAttack(builder);
        applyFamilies(builder);
        applyFlags(builder);

        return builder.build();
    }

    private void applyCollisionBox(CustomEntityDefinition.SimpleBuilder builder) {
        JsonObject box = Json.obj(components, "minecraft:collision_box");
        if (box == null) {
            return;
        }
        Float width = Json.decimal(box, "width");
        Float height = Json.decimal(box, "height");
        safe("collision_box", () -> builder.collisionBox(
                width == null ? 0.6f : width,
                height == null ? 1.8f : height));
    }

    private void applyHealth(CustomEntityDefinition.SimpleBuilder builder) {
        JsonObject health = Json.obj(components, "minecraft:health");
        if (health == null) {
            return;
        }
        Integer value = Json.integer(health, "value");
        Integer max = Json.integer(health, "max");
        if (value == null && max == null) {
            return;
        }
        int resolved = value != null ? value : max;
        safe("health", () -> builder.health(Math.max(1, resolved)));
    }

    private void applyMovement(CustomEntityDefinition.SimpleBuilder builder) {
        JsonObject movement = Json.obj(components, "minecraft:movement");
        Float speed = movement == null ? null : Json.decimal(movement, "value");
        if (speed != null) {
            safe("movement", () -> builder.movement(speed));
        }
        JsonObject follow = Json.obj(components, "minecraft:follow_range");
        if (follow != null) {
            Integer value = Json.integer(follow, "value");
            Integer max = Json.integer(follow, "max");
            if (value != null) {
                safe("follow_range", () -> builder.followRange(value, max == null ? value : max));
            }
        }
        JsonObject knockback = Json.obj(components, "minecraft:knockback_resistance");
        Float resistance = knockback == null ? null : Json.decimal(knockback, "value");
        if (resistance != null) {
            safe("knockback_resistance", () -> builder.knockbackResistance(resistance));
        }
    }

    private void applyAttack(CustomEntityDefinition.SimpleBuilder builder) {
        JsonObject attack = Json.obj(components, "minecraft:attack");
        if (attack == null) {
            return;
        }
        JsonElement damage = attack.get("damage");
        float[] range = Json.floats(damage, 2);
        if (range != null) {
            safe("attack", () -> builder.attack((int) range[0], (int) range[1]));
            return;
        }
        Integer value = Components.asInt(damage);
        if (value != null) {
            safe("attack", () -> builder.attack(value));
        }
    }

    private void applyFamilies(CustomEntityDefinition.SimpleBuilder builder) {
        JsonObject family = Json.obj(components, "minecraft:type_family");
        JsonArray raw = family == null ? null : Json.array(family, "family");
        List<String> families = Json.strings(raw);
        if (!families.isEmpty()) {
            safe("type_family", () -> builder.typeFamily(families.toArray(new String[0])));
        }
    }

    private void applyFlags(CustomEntityDefinition.SimpleBuilder builder) {
        JsonObject physics = Json.obj(components, "minecraft:physics");
        if (physics != null) {
            Boolean collision = Json.bool(physics, "has_collision");
            Boolean gravity = Json.bool(physics, "has_gravity");
            Boolean push = Json.bool(physics, "push_towards_closest_space");
            safe("physics", () -> builder.physics(collision == null || collision,
                    gravity == null || gravity, push != null && push));
        }
        JsonObject pushable = Json.obj(components, "minecraft:pushable");
        if (pushable != null) {
            Boolean byEntity = Json.bool(pushable, "is_pushable");
            Boolean byPiston = Json.bool(pushable, "is_pushable_by_piston");
            safe("pushable", () -> builder.pushable(byEntity == null || byEntity,
                    byPiston == null || byPiston));
        }
        if (components.has("minecraft:persistent")) {
            safe("persistent", () -> builder.isPersistent(true));
        }
        if (components.has("minecraft:fire_immune")) {
            safe("fire_immune", () -> builder.isFireImmune(true));
        }
        if (components.has("minecraft:nameable")) {
            safe("nameable", builder::nameable);
        }
    }

    private String readableName() {
        String path = identifier.substring(identifier.indexOf(':') + 1);
        StringBuilder result = new StringBuilder();
        for (String part : path.split("_")) {
            if (part.isEmpty()) {
                continue;
            }
            result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(' ');
        }
        return result.toString().trim();
    }

    private void safe(String component, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            warnings.add(identifier + " -> " + component + " skipped (" + e.getMessage() + ")");
        }
    }
}
