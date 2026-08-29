package fr.linesia.addonbridge.spec;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.ai.BehaviorMapper;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.components.AgeableComponent;
import org.powernukkitx.entity.components.BoostableComponent;
import org.powernukkitx.entity.components.BreedableComponent;
import org.powernukkitx.entity.components.HealableComponent;
import org.powernukkitx.entity.components.HomeComponent;
import org.powernukkitx.entity.components.InventoryComponent;
import org.powernukkitx.entity.components.RideableComponent;
import org.powernukkitx.entity.custom.CustomEntityDefinition;
import org.powernukkitx.math.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class EntitySpec {

    private final String source;
    private final String identifier;
    private final JsonObject description;
    private final JsonObject components;
    private final JsonObject componentGroups;
    private final JsonObject events;
    private final LoadOptions options;
    private final List<String> warnings = new ArrayList<>();
    private CustomEntityDefinition definition;
    private JsonObject effective;
    private List<String> spawnGroups;

    private EntitySpec(String source, String identifier, JsonObject description, JsonObject components,
                       JsonObject componentGroups, JsonObject events, LoadOptions options) {
        this.source = source;
        this.identifier = identifier;
        this.description = description;
        this.components = components;
        this.componentGroups = componentGroups;
        this.events = events;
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
        JsonObject groups = Json.obj(entity, "component_groups");
        JsonObject events = Json.obj(entity, "events");
        return new EntitySpec(source, identifier, description,
                components == null ? new JsonObject() : components,
                groups == null ? new JsonObject() : groups,
                events == null ? new JsonObject() : events,
                options);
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

    public JsonObject componentGroups() {
        return componentGroups;
    }

    public JsonObject events() {
        return events;
    }

    public JsonObject baseComponents() {
        return components;
    }

    public JsonObject description() {
        return description;
    }

    public List<String> spawnGroups() {
        if (spawnGroups != null) {
            return spawnGroups;
        }
        List<String> groups = new ArrayList<>();
        JsonObject spawned = Json.obj(events, "minecraft:entity_spawned");
        JsonObject add = spawned == null ? null : Json.obj(spawned, "add");
        if (add != null) {
            groups.addAll(Json.strings(add.get("component_groups")));
        }
        spawnGroups = groups;
        return groups;
    }

    public JsonObject mergedComponents(Collection<String> groups) {
        JsonObject merged = new JsonObject();
        for (Map.Entry<String, JsonElement> entry : components.entrySet()) {
            merged.add(entry.getKey(), entry.getValue());
        }
        for (String group : groups) {
            JsonObject groupComponents = Json.obj(componentGroups, group);
            for (Map.Entry<String, JsonElement> entry : Json.entries(groupComponents)) {
                merged.add(entry.getKey(), entry.getValue());
            }
        }
        return merged;
    }

    public JsonObject effectiveComponents() {
        if (effective == null) {
            effective = mergedComponents(spawnGroups());
        }
        return effective;
    }

    public IBehaviorGroup behaviorGroup(EntityIntelligent entity, JsonObject active) {
        JsonObject source = active == null ? effectiveComponents() : active;
        if (!options.entityAi() || !BehaviorMapper.declaresBehaviors(source)) {
            return null;
        }
        try {
            return BehaviorMapper.build(entity, source);
        } catch (RuntimeException e) {
            warnings.add(identifier + " -> AI skipped (" + e.getMessage() + ")");
            return null;
        }
    }

    public boolean isProjectile() {
        return components.has("minecraft:projectile");
    }

    public float projectileDamage() {
        JsonObject projectile = Json.obj(components, "minecraft:projectile");
        if (projectile == null) {
            return 4f;
        }
        Float power = Json.decimal(projectile, "on_hit_damage");
        if (power != null) {
            return power;
        }
        JsonObject onHit = Json.obj(projectile, "on_hit");
        JsonObject impact = onHit == null ? null : Json.obj(onHit, "impact_damage");
        Float damage = impact == null ? null : Json.decimal(impact, "damage");
        return damage == null ? 4f : damage;
    }

    public String lootTable() {
        return lootTable(effectiveComponents());
    }

    public static String lootTable(JsonObject active) {
        JsonElement loot = active.get("minecraft:loot");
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

    public static RideableComponent rideable(JsonObject active) {
        JsonObject rideable = Json.obj(active, "minecraft:rideable");
        if (rideable == null) {
            return null;
        }
        Set<String> families = new LinkedHashSet<>(Json.strings(rideable.get("family_types")));
        if (families.isEmpty()) {
            families.add("player");
        }
        Integer seatCount = Json.integer(rideable, "seat_count");
        Integer controlling = Json.integer(rideable, "controlling_seat");
        Boolean crouchSkip = Json.bool(rideable, "crouching_skip_interact");
        Boolean pullIn = Json.bool(rideable, "pull_in_entities");
        Boolean riderInteract = Json.bool(rideable, "rider_can_interact");
        Float maxWidth = Json.decimal(rideable, "passenger_max_width");
        String interactText = Json.string(rideable, "interact_text", "");
        String dismount = Json.string(rideable, "dismount_mode", null);

        List<RideableComponent.Seat> seats = new ArrayList<>();
        JsonArray rawSeats = Json.array(rideable, "seats");
        JsonObject singleSeat = Json.obj(rideable, "seats");
        if (rawSeats != null) {
            for (JsonElement element : rawSeats) {
                if (element.isJsonObject()) {
                    seats.add(seat(element.getAsJsonObject()));
                }
            }
        } else if (singleSeat != null) {
            seats.add(seat(singleSeat));
        }
        if (seats.isEmpty()) {
            seats.add(new RideableComponent.Seat(0, 1, new Vector3f(0f, 0.5f, 0f),
                    null, null, null, null));
        }
        return new RideableComponent(
                controlling == null ? 0 : controlling,
                crouchSkip == null || crouchSkip,
                RideableComponent.DismountMode.fromString(dismount),
                families,
                interactText,
                maxWidth == null ? 0f : maxWidth,
                pullIn != null && pullIn,
                riderInteract != null && riderInteract,
                seatCount == null ? seats.size() : seatCount,
                seats);
    }

    private static RideableComponent.Seat seat(JsonObject source) {
        float[] position = Json.floats(source.get("position"), 3);
        Float lock = Json.decimal(source, "lock_rider_rotation");
        Float rotate = Json.decimal(source, "rotate_rider_by");
        Float radius = Json.decimal(source, "third_person_camera_radius");
        Float smoothing = Json.decimal(source, "camera_relax_distance_smoothing");
        Integer min = Json.integer(source, "min_rider_count");
        Integer max = Json.integer(source, "max_rider_count");
        return new RideableComponent.Seat(
                min == null ? 0 : min,
                max == null ? 1 : max,
                position == null ? new Vector3f(0f, 0.5f, 0f)
                        : new Vector3f(position[0], position[1], position[2]),
                lock, rotate, radius, smoothing);
    }

    private JsonObject withEveryGroup() {
        List<String> all = new ArrayList<>(spawnGroups());
        for (String group : componentGroups.keySet()) {
            if (!all.contains(group)) {
                all.add(group);
            }
        }
        return mergedComponents(all);
    }

    private CustomEntityDefinition build() {
        JsonObject active = effectiveComponents();
        JsonObject anyGroup = withEveryGroup();
        CustomEntityDefinition.SimpleBuilder builder = CustomEntityDefinition.simpleBuilder(identifier);

        Boolean spawnable = Json.bool(description, "is_spawnable");
        Boolean summonable = Json.bool(description, "is_summonable");
        safe("is_spawnable", () -> builder.hasSpawnEgg(spawnable == null || spawnable));
        safe("is_summonable", () -> builder.isSummonable(summonable == null || summonable));
        safe("name", () -> builder.originalName(readableName()));

        applyCollisionBox(builder, active);
        applyHealth(builder, active);
        applyMovement(builder, active);
        applyAttack(builder, active);
        applyFamilies(builder, active);
        applyFlags(builder, active);
        applyRideable(builder, anyGroup);
        applyRiding(builder, anyGroup);
        applyInteractions(builder, anyGroup);
        return builder.build();
    }

    private void applyRideable(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        RideableComponent component = rideable(active);
        if (component != null) {
            safe("rideable", () -> builder.rideable(component));
        }
    }

    private void applyRiding(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        if (active.has("minecraft:is_saddled") || active.has("minecraft:tamemount")
                || active.has("minecraft:equippable")) {
            safe("can_be_saddled", () -> builder.canBeSaddled(true));
        }
        JsonObject ground = Json.obj(active, "minecraft:input_ground_controlled");
        if (ground != null || active.has("minecraft:input_ground_controlled")) {
            safe("input_ground_controlled", () -> builder.inputGroundControlledEnabled(true));
        }
        JsonObject air = Json.obj(active, "minecraft:input_air_controlled");
        if (air != null) {
            Float strafe = Json.decimal(air, "strafe_speed_modifier");
            Float backwards = Json.decimal(air, "backwards_movement_modifier");
            safe("input_air_controlled", () -> builder.inputAirControlled(
                    strafe == null ? 1f : strafe, backwards == null ? 1f : backwards));
        }
        JsonObject jump = Json.obj(active, "minecraft:horse.jump_strength");
        if (jump != null) {
            Float value = Json.decimal(jump, "value");
            float[] range = Json.floats(jump.get("value"), 2);
            if (range != null) {
                safe("horse.jump_strength", () -> builder.horseJumpStrength(range[0], range[1]));
            } else if (value != null) {
                safe("horse.jump_strength", () -> builder.horseJumpStrength(value));
            }
        }
        JsonObject controllable = Json.obj(active, "minecraft:item_controllable");
        if (controllable != null) {
            List<String> items = Json.strings(controllable.get("control_items"));
            String control = items.isEmpty()
                    ? Json.string(controllable, "control_items", null) : items.get(0);
            if (control != null) {
                safe("item_controllable", () -> builder.itemControllable(control));
            }
        }
        JsonObject boostable = Json.obj(active, "minecraft:boostable");
        if (boostable != null) {
            Float multiplier = Json.decimal(boostable, "speed_multiplier");
            Float duration = Json.decimal(boostable, "duration");
            List<BoostableComponent.BoostItem> items = new ArrayList<>();
            JsonArray rawItems = Json.array(boostable, "boost_items");
            if (rawItems != null) {
                for (JsonElement element : rawItems) {
                    if (!element.isJsonObject()) {
                        continue;
                    }
                    JsonObject entry = element.getAsJsonObject();
                    String item = Json.string(entry, "item", null);
                    if (item == null) {
                        continue;
                    }
                    items.add(new BoostableComponent.BoostItem(item,
                            Json.integer(entry, "damage"),
                            Json.string(entry, "replace_item", null)));
                }
            }
            safe("boostable", () -> builder.boostable(multiplier, duration, items));
        }
        JsonObject inventory = Json.obj(active, "minecraft:inventory");
        if (inventory != null) {
            Integer size = Json.integer(inventory, "inventory_size");
            InventoryComponent.Type type = InventoryComponent.Type
                    .fromString(Json.string(inventory, "container_type", null));
            safe("inventory", () -> builder.inventory(
                    type == null ? InventoryComponent.Type.CONTAINER : type,
                    size == null ? 0 : size));
        }
    }

    private void applyInteractions(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        JsonObject tameable = Json.obj(active, "minecraft:tameable");
        JsonObject tamemount = Json.obj(active, "minecraft:tamemount");
        JsonObject taming = tameable != null ? tameable : tamemount;
        if (taming != null) {
            Float probability = Json.decimal(taming, "probability");
            Set<String> items = new LinkedHashSet<>(Json.strings(taming.get("tame_items")));
            items.addAll(Json.strings(taming.get("feed_items")));
            safe("tameable", () -> builder.tameable(probability, items));
        }
        JsonObject ageable = Json.obj(active, "minecraft:ageable");
        if (ageable != null) {
            Float duration = Json.decimal(ageable, "duration");
            List<AgeableComponent.FeedItem> feed = new ArrayList<>();
            for (String item : itemIdentifiers(ageable.get("feed_items"))) {
                feed.add(new AgeableComponent.FeedItem(item));
            }
            safe("ageable", () -> builder.ageable(duration == null ? 1200f : duration, feed));
        }
        JsonObject healable = Json.obj(active, "minecraft:healable");
        if (healable != null) {
            List<HealableComponent.Item> items = new ArrayList<>();
            JsonArray entries = Json.array(healable, "items");
            if (entries != null) {
                for (JsonElement element : entries) {
                    if (!element.isJsonObject()) {
                        continue;
                    }
                    JsonObject entry = element.getAsJsonObject();
                    String item = Json.string(entry, "item", null);
                    if (item != null) {
                        items.add(new HealableComponent.Item(item, Json.integer(entry, "heal_amount")));
                    }
                }
            }
            if (!items.isEmpty()) {
                safe("healable", () -> builder.healable(items));
            }
        }
        JsonObject breedable = Json.obj(active, "minecraft:breedable");
        if (breedable != null) {
            Boolean requireTame = Json.bool(breedable, "require_tame");
            Set<String> breedItems = new LinkedHashSet<>(itemIdentifiers(breedable.get("breed_items")));
            List<BreedableComponent.BreedsWith> mates = new ArrayList<>();
            JsonArray with = Json.array(breedable, "breeds_with");
            if (with != null) {
                for (JsonElement element : with) {
                    if (!element.isJsonObject()) {
                        continue;
                    }
                    String mate = Json.string(element.getAsJsonObject(), "mate_type", null);
                    if (mate != null) {
                        mates.add(new BreedableComponent.BreedsWith(mate, null));
                    }
                }
            }
            safe("breedable", () -> builder.breedable(requireTame, mates, breedItems));
        }
        JsonObject home = Json.obj(active, "minecraft:home");
        if (home != null) {
            Set<String> blocks = new LinkedHashSet<>(Json.strings(home.get("home_block_list")));
            Integer radius = Json.integer(home, "restriction_radius");
            safe("home", () -> builder.home(blocks, radius, HomeComponent.RestrictionType.NONE));
        }
        if (active.has("minecraft:equippable")) {
            safe("equippable", () -> builder.equippable(true));
        }
    }

    private static List<String> itemIdentifiers(JsonElement element) {
        List<String> items = new ArrayList<>(Json.strings(element));
        if (element != null && element.isJsonArray()) {
            for (JsonElement entry : element.getAsJsonArray()) {
                if (entry.isJsonObject()) {
                    String item = Json.string(entry.getAsJsonObject(), "item", null);
                    if (item != null) {
                        items.add(item);
                    }
                }
            }
        }
        if (element != null && element.isJsonObject()) {
            String item = Json.string(element.getAsJsonObject(), "item", null);
            if (item != null) {
                items.add(item);
            }
        }
        return items;
    }

    private void applyCollisionBox(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        JsonObject box = Json.obj(active, "minecraft:collision_box");
        if (box == null) {
            return;
        }
        Float width = Json.decimal(box, "width");
        Float height = Json.decimal(box, "height");
        safe("collision_box", () -> builder.collisionBox(
                width == null ? 0.6f : width,
                height == null ? 1.8f : height));
    }

    private void applyHealth(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        JsonObject health = Json.obj(active, "minecraft:health");
        if (health == null) {
            return;
        }
        Integer value = Json.integer(health, "value");
        Integer max = Json.integer(health, "max");
        if (value == null && max == null) {
            return;
        }
        int resolved = value != null ? value : max;
        safe("health", () -> builder.health(Math.max(1, max != null ? max : resolved)));
    }

    private void applyMovement(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        JsonObject movement = Json.obj(active, "minecraft:movement");
        Float speed = movement == null ? null : Json.decimal(movement, "value");
        if (speed != null) {
            safe("movement", () -> builder.movement(speed));
        }
        JsonObject follow = Json.obj(active, "minecraft:follow_range");
        if (follow != null) {
            Integer value = Json.integer(follow, "value");
            Integer max = Json.integer(follow, "max");
            if (value != null) {
                safe("follow_range", () -> builder.followRange(value, max == null ? value : max));
            }
        }
        JsonObject knockback = Json.obj(active, "minecraft:knockback_resistance");
        Float resistance = knockback == null ? null : Json.decimal(knockback, "value");
        if (resistance != null) {
            safe("knockback_resistance", () -> builder.knockbackResistance(resistance));
        }
        JsonObject sprint = Json.obj(active, "minecraft:sprint_multiplier");
        Float multiplier = sprint == null ? null : Json.decimal(sprint, "value");
        if (multiplier != null) {
            safe("sprint_multiplier", () -> builder.sprintMultiplier(multiplier));
        }
    }

    private void applyAttack(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        JsonObject attack = Json.obj(active, "minecraft:attack");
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

    private void applyFamilies(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        JsonObject family = Json.obj(active, "minecraft:type_family");
        JsonArray raw = family == null ? null : Json.array(family, "family");
        List<String> families = Json.strings(raw);
        if (!families.isEmpty()) {
            safe("type_family", () -> builder.typeFamily(families.toArray(new String[0])));
        }
    }

    private void applyFlags(CustomEntityDefinition.SimpleBuilder builder, JsonObject active) {
        JsonObject physics = Json.obj(active, "minecraft:physics");
        if (physics != null) {
            Boolean collision = Json.bool(physics, "has_collision");
            Boolean gravity = Json.bool(physics, "has_gravity");
            Boolean push = Json.bool(physics, "push_towards_closest_space");
            safe("physics", () -> builder.physics(collision == null || collision,
                    gravity == null || gravity, push != null && push));
        }
        JsonObject pushable = Json.obj(active, "minecraft:pushable");
        if (pushable != null) {
            Boolean byEntity = Json.bool(pushable, "is_pushable");
            Boolean byPiston = Json.bool(pushable, "is_pushable_by_piston");
            safe("pushable", () -> builder.pushable(byEntity == null || byEntity,
                    byPiston == null || byPiston));
        }
        if (active.has("minecraft:persistent")) {
            safe("persistent", () -> builder.isPersistent(true));
        }
        if (active.has("minecraft:fire_immune")) {
            safe("fire_immune", () -> builder.isFireImmune(true));
        }
        if (active.has("minecraft:nameable")) {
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
            result.append(Character.toUpperCase(part.charAt(0)))
                    .append(part.substring(1).toLowerCase(Locale.ROOT)).append(' ');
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
