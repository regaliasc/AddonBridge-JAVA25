package fr.linesia.addonbridge.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.behavior.Behavior;
import org.powernukkitx.entity.ai.behavior.IBehavior;
import org.powernukkitx.entity.ai.behaviorgroup.BehaviorGroup;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.ai.controller.IController;
import org.powernukkitx.entity.ai.controller.LookController;
import org.powernukkitx.entity.ai.controller.SpaceMoveController;
import org.powernukkitx.entity.ai.controller.WalkController;
import org.powernukkitx.entity.ai.controller.FluctuateController;
import org.powernukkitx.entity.ai.controller.LiftController;
import org.powernukkitx.entity.ai.controller.DiveController;
import org.powernukkitx.entity.ai.evaluator.AllMatchEvaluator;
import org.powernukkitx.entity.ai.evaluator.EntityCheckEvaluator;
import org.powernukkitx.entity.ai.evaluator.IBehaviorEvaluator;
import org.powernukkitx.entity.ai.evaluator.MemoryCheckNotEmptyEvaluator;
import org.powernukkitx.entity.ai.evaluator.PassByTimeEvaluator;
import org.powernukkitx.entity.ai.evaluator.ProbabilityEvaluator;
import org.powernukkitx.entity.ai.executor.DoNothingExecutor;
import org.powernukkitx.entity.ai.executor.EatGrassExecutor;
import org.powernukkitx.entity.ai.executor.FlatRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.FleeFromTargetExecutor;
import org.powernukkitx.entity.ai.executor.HoverRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.LookAtTargetExecutor;
import org.powernukkitx.entity.ai.executor.MeleeAttackExecutor;
import org.powernukkitx.entity.ai.executor.MoveToTargetExecutor;
import org.powernukkitx.entity.ai.executor.NearbyFlatRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.SpaceRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.TemptExecutor;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.ai.memory.MemoryType;
import org.powernukkitx.entity.ai.route.finder.IRouteFinder;
import org.powernukkitx.entity.ai.route.finder.impl.SimpleFlatAStarRouteFinder;
import org.powernukkitx.entity.ai.route.finder.impl.SimpleSpaceAStarRouteFinder;
import org.powernukkitx.entity.ai.route.posevaluator.FlyingPosEvaluator;
import org.powernukkitx.entity.ai.route.posevaluator.SwimmingPosEvaluator;
import org.powernukkitx.entity.ai.route.posevaluator.WalkingPosEvaluator;
import org.powernukkitx.entity.ai.sensor.AttackSensor;
import org.powernukkitx.entity.ai.sensor.ISensor;
import org.powernukkitx.entity.ai.sensor.NearestFeedingPlayerSensor;
import org.powernukkitx.entity.ai.sensor.NearestPlayerSensor;
import org.powernukkitx.entity.ai.sensor.NearestTargetEntitySensor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class BehaviorMapper {

    private static final String PREFIX = "minecraft:behavior.";
    private static final float DEFAULT_SPEED = 0.3f;

    private BehaviorMapper() {
    }

    public static boolean declaresBehaviors(JsonObject components) {
        for (String key : components.keySet()) {
            if (key.startsWith(PREFIX)) {
                return true;
            }
        }
        return false;
    }

    public static IBehaviorGroup build(EntityIntelligent entity, JsonObject components) {
        Movement movement = Movement.of(components);
        List<IBehavior> behaviors = new ArrayList<>();
        Sensors sensors = new Sensors();

        for (Map.Entry<String, JsonElement> entry : components.entrySet()) {
            if (!entry.getKey().startsWith(PREFIX) || !entry.getValue().isJsonObject()) {
                continue;
            }
            String name = entry.getKey().substring(PREFIX.length()).toLowerCase(Locale.ROOT);
            JsonObject options = entry.getValue().getAsJsonObject();
            int priority = invertPriority(Json.integer(options, "priority"));
            float speed = speedOf(options, movement.speed);
            map(name, options, priority, speed, movement, behaviors, sensors, components);
        }

        if (behaviors.isEmpty()) {
            return null;
        }
        return BehaviorGroup.builder(entity)
                .behaviors(behaviors)
                .sensors(sensors.build(components))
                .controllers(movement.controllers())
                .routeFinder(movement.routeFinder(entity))
                .build();
    }

    private static void map(String name, JsonObject options, int priority, float speed,
                            Movement movement, List<IBehavior> behaviors, Sensors sensors,
                            JsonObject components) {
        switch (name) {
            case "melee_attack", "delayed_attack", "melee_box_attack", "guardian_attack",
                 "wither_random_attack_pos_goal", "warden_melee_attack" -> {
                int cooldown = ticks(Json.decimal(options, "attack_interval"), 30);
                Float reach = Json.decimal(options, "reach_multiplier");
                behaviors.add(attack(CoreMemoryTypes.ATTACK_TARGET, speed, cooldown, reach, priority));
                behaviors.add(attack(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET, speed, cooldown,
                        reach, Math.max(1, priority - 1)));
                sensors.attack = true;
                sensors.target = true;
            }
            case "ranged_attack", "charge_attack", "dragonstrafeplayer", "dragonchargeplayer",
                 "squid_dive", "shulker_attack", "snowgolem_shoot", "blaze_shoot",
                 "sonic_boom", "wither_target_highest_damage" -> {
                Float maxRange = Json.decimal(options, "attack_radius");
                behaviors.add(new Behavior(
                        new MoveToTargetExecutor(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET,
                                speed, true, maxRange == null ? 16f : maxRange + 8f,
                                maxRange == null ? 4f : maxRange),
                        new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET),
                        priority, 1));
                sensors.target = true;
            }
            case "hurt_by_target", "owner_hurt_by_target", "owner_hurt_target",
                 "defend_village_target", "defend_trusted_target", "hurt_by_target_and_retaliate" -> {
                behaviors.add(attack(CoreMemoryTypes.ATTACK_TARGET, speed, 30, null, priority));
                sensors.attack = true;
            }
            case "nearest_attackable_target", "nearest_prioritized_attackable_target",
                 "target_when_pushed" -> {
                sensors.target = true;
                sensors.targetFamilies.addAll(targetFamilies(options));
                Float range = Json.decimal(options, "within_radius");
                if (range != null) {
                    sensors.targetRange = Math.max(sensors.targetRange, range);
                }
            }
            case "random_stroll", "random_ground_stroll", "stroll_towards_village",
                 "move_towards_dwelling_restriction", "move_indoors", "move_to_village",
                 "move_towards_home_restriction" -> {
                Integer range = Json.integer(options, "xz_dist");
                Integer interval = Json.integer(options, "interval");
                behaviors.add(new Behavior(
                        roam(movement, speed, range == null ? 12 : Math.max(4, range),
                                interval == null ? 100 : Math.max(20, interval)),
                        entity -> true, priority, 1));
            }
            case "move_towards_restriction", "move_to_land", "move_to_water", "move_to_lava",
                 "move_to_block", "go_home", "restrict_sun" -> {
                Integer range = Json.integer(options, "search_range");
                behaviors.add(new Behavior(
                        roam(movement, speed, range == null ? 10 : Math.max(4, range), 120),
                        entity -> true, priority, 1));
            }
            case "random_swim", "random_fly", "random_hover", "circle_around_anchor",
                 "dragonholdingpattern", "dragonscanning", "random_breach" -> {
                Integer xz = Json.integer(options, "xz_dist");
                Integer y = Json.integer(options, "y_dist");
                Integer interval = Json.integer(options, "interval");
                if (movement.hovers) {
                    behaviors.add(new Behavior(
                            new HoverRandomRoamExecutor(speed,
                                    xz == null ? 10 : Math.max(4, xz),
                                    y == null ? 7 : Math.max(2, y),
                                    0.0, 2.0, 6.0,
                                    interval == null ? 100 : Math.max(20, interval)),
                            entity -> true, priority, 1));
                } else {
                    behaviors.add(new Behavior(
                            new SpaceRandomRoamExecutor(speed,
                                    xz == null ? 10 : Math.max(4, xz),
                                    y == null ? 7 : Math.max(2, y),
                                    interval == null ? 100 : Math.max(20, interval)),
                            entity -> true, priority, 1));
                }
            }
            case "float", "float_wander", "swim_wander", "dragontakeoff", "dragonlanding" ->
                    behaviors.add(new Behavior(
                            movement.flies || movement.swims
                                    ? new SpaceRandomRoamExecutor(speed, 8, 4, 100)
                                    : roam(movement, speed, 8, 100),
                            entity -> true, Math.max(1, priority - 2), 1));
            case "eat_block", "eat_carried_item", "eat_mob", "nap", "graze" -> behaviors.add(new Behavior(
                    new EatGrassExecutor(40), new ProbabilityEvaluator(1, 200), priority, 1));
            case "stay_while_sitting", "sit", "do_nothing", "hide", "sleep", "lay_egg",
                 "lay_down", "play_dead", "sniff", "emerge", "dig", "roar", "knockback_roar",
                 "dragondeath", "dragonflaming", "investigate_suspicious_location",
                 "timer_flag_1", "timer_flag_2", "timer_flag_3" -> behaviors.add(new Behavior(
                    new DoNothingExecutor(), new ProbabilityEvaluator(1, 400), priority, 1));
            case "avoid_mob_type", "avoid_block", "flee_sun", "run_around_like_crazy" -> {
                Float distance = Json.decimal(options, "max_dist");
                behaviors.add(new Behavior(
                        new FleeFromTargetExecutor(CoreMemoryTypes.NEAREST_PLAYER, speed, true,
                                distance == null ? 8f : distance),
                        new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_PLAYER), priority, 1));
                sensors.player = true;
            }
            case "panic" -> {
                behaviors.add(new Behavior(
                        new FleeFromTargetExecutor(CoreMemoryTypes.NEAREST_PLAYER, speed, true, 10f),
                        new AllMatchEvaluator(
                                new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_PLAYER),
                                new PassByTimeEvaluator(CoreMemoryTypes.LAST_BE_ATTACKED_TIME, 0, 100)),
                        priority, 1));
                sensors.player = true;
            }
            case "tempt" -> {
                Set<String> items = new LinkedHashSet<>(Json.strings(options.get("items")));
                if (!items.isEmpty()) {
                    behaviors.add(new Behavior(new TemptExecutor(speed, items),
                            new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_FEEDING_PLAYER),
                            priority, 1));
                    sensors.feeding = true;
                }
            }
            case "follow_parent", "follow_owner", "follow_caravan", "follow_mob",
                 "move_towards_target", "mount_pathing", "player_ride_tamed",
                 "follow_trusted_player", "stay_near_noteblock" -> {
                Float distance = Json.decimal(options, "target_dist");
                behaviors.add(new Behavior(
                        new MoveToTargetExecutor(CoreMemoryTypes.NEAREST_PLAYER, speed, true,
                                16f, distance == null ? 2f : distance),
                        new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_PLAYER), priority, 1));
                sensors.player = true;
            }
            case "breed" -> {
                behaviors.add(new Behavior(
                        new MoveToTargetExecutor(CoreMemoryTypes.NEAREST_PLAYER, speed, true),
                        new AllMatchEvaluator(
                                new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_PLAYER),
                                entity -> entity.getMemoryStorage().get(CoreMemoryTypes.IS_IN_LOVE)),
                        priority, 1));
                sensors.player = true;
            }
            case "look_at_player", "look_at_entity", "look_at_target", "look_at_trading_player",
                 "stare_task", "look_at_villager" -> {
                behaviors.add(new Behavior(
                        new LookAtTargetExecutor(CoreMemoryTypes.NEAREST_PLAYER, 100),
                        new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_PLAYER), priority, 1));
                sensors.player = true;
            }
            case "random_look_around", "random_look_around_and_sit" -> behaviors.add(new Behavior(
                    new LookAtTargetExecutor(CoreMemoryTypes.LOOK_TARGET, 100),
                    new ProbabilityEvaluator(4, 10), priority, 1));
            case "open_door", "restrict_open_door", "break_door" -> {
            }
            case "trade_with_player", "trade_interest" -> {
            }
            default -> {
            }
        }
    }

    private static Behavior attack(MemoryType<Entity> memory, float speed, int cooldown,
                                   Float reach, int priority) {
        MeleeAttackExecutor executor = reach == null
                ? new MeleeAttackExecutor(memory, speed, 40, true, cooldown)
                : new MeleeAttackExecutor(memory, speed, 40, true, cooldown, reach);
        return new Behavior(executor, new EntityCheckEvaluator(memory), priority, 1);
    }

    private static org.powernukkitx.entity.ai.executor.IBehaviorExecutor roam(
            Movement movement, float speed, int range, int interval) {
        if (movement.flies || movement.swims) {
            return new SpaceRandomRoamExecutor(speed, range, Math.max(2, range / 2), interval);
        }
        return new FlatRandomRoamExecutor(speed, range, interval, false, -1, !movement.amphibious, 10);
    }

    private static List<String> targetFamilies(JsonObject options) {
        List<String> families = new ArrayList<>();
        JsonArray entityTypes = Json.array(options, "entity_types");
        if (entityTypes == null) {
            JsonObject single = Json.obj(options, "entity_types");
            if (single != null) {
                families.addAll(filterFamilies(Json.obj(single, "filters")));
            }
            return families;
        }
        for (JsonElement element : entityTypes) {
            if (element.isJsonObject()) {
                families.addAll(filterFamilies(Json.obj(element.getAsJsonObject(), "filters")));
            }
        }
        return families;
    }

    private static List<String> filterFamilies(JsonObject filters) {
        List<String> families = new ArrayList<>();
        if (filters == null) {
            return families;
        }
        String test = Json.string(filters, "test", null);
        if ("is_family".equals(test)) {
            String value = Json.string(filters, "value", null);
            if (value != null) {
                families.add(value);
            }
        }
        for (String key : List.of("any_of", "all_of", "none_of")) {
            JsonArray nested = Json.array(filters, key);
            if (nested == null) {
                continue;
            }
            for (JsonElement element : nested) {
                if (element.isJsonObject()) {
                    families.addAll(filterFamilies(element.getAsJsonObject()));
                }
            }
        }
        return families;
    }

    private static float speedOf(JsonObject options, float fallback) {
        Float multiplier = Json.decimal(options, "speed_multiplier");
        return multiplier == null ? fallback : Math.max(0.1f, fallback * multiplier);
    }

    private static int ticks(Float seconds, int fallback) {
        return seconds == null ? fallback : Math.max(4, Math.round(seconds * 20f));
    }

    private static int invertPriority(Integer declared) {
        int value = declared == null ? 5 : declared;
        return Math.max(1, 20 - value);
    }

    private static final class Movement {

        private boolean flies;
        private boolean swims;
        private boolean hovers;
        private boolean amphibious;
        private boolean climbs;
        private float speed = DEFAULT_SPEED;

        static Movement of(JsonObject components) {
            Movement movement = new Movement();
            JsonObject basic = Json.obj(components, "minecraft:movement");
            Float value = basic == null ? null : Json.decimal(basic, "value");
            movement.speed = value == null || value <= 0
                    ? DEFAULT_SPEED : Math.max(0.15f, value * 1.4f);

            movement.climbs = components.has("minecraft:can_climb")
                    || components.has("minecraft:block_climber");
            movement.amphibious = components.has("minecraft:movement.amphibious")
                    || components.has("minecraft:underwater_movement")
                    || components.has("minecraft:navigation.swim");

            for (String key : components.keySet()) {
                switch (key) {
                    case "minecraft:navigation.fly", "minecraft:navigation.hover",
                         "minecraft:movement.fly", "minecraft:movement.glide",
                         "minecraft:can_fly", "minecraft:flying_speed" -> movement.flies = true;
                    case "minecraft:navigation.swim", "minecraft:navigation.float",
                         "minecraft:movement.sway", "minecraft:water_movement" -> movement.swims = true;
                    default -> {
                    }
                }
            }
            movement.hovers = components.has("minecraft:navigation.hover");
            JsonObject generic = Json.obj(components, "minecraft:navigation.generic");
            if (generic != null) {
                Boolean canFly = Json.bool(generic, "can_fly");
                Boolean canSwim = Json.bool(generic, "can_swim");
                Boolean canPath = Json.bool(generic, "can_path_over_water");
                movement.flies |= canFly != null && canFly;
                movement.swims |= (canSwim != null && canSwim) || (canPath != null && canPath);
            }
            return movement;
        }

        IRouteFinder routeFinder(EntityIntelligent entity) {
            if (flies) {
                return new SimpleSpaceAStarRouteFinder(new FlyingPosEvaluator(), entity);
            }
            if (swims && !amphibious) {
                return new SimpleSpaceAStarRouteFinder(new SwimmingPosEvaluator(), entity);
            }
            return new SimpleFlatAStarRouteFinder(new WalkingPosEvaluator(), entity);
        }

        List<IController> controllers() {
            List<IController> controllers = new ArrayList<>();
            if (flies || (swims && !amphibious)) {
                controllers.add(new SpaceMoveController());
            } else {
                controllers.add(new WalkController());
            }
            if (swims) {
                controllers.add(new FluctuateController());
            }
            if (hovers) {
                controllers.add(new LiftController());
                controllers.add(new DiveController());
            }
            controllers.add(new LookController(true, true));
            return controllers;
        }
    }

    private static final class Sensors {

        private boolean attack;
        private boolean player;
        private boolean target;
        private boolean feeding;
        private final Set<String> targetFamilies = new LinkedHashSet<>();
        private float targetRange = 16f;

        @SuppressWarnings("removal")
        List<ISensor> build(JsonObject components) {
            List<ISensor> sensors = new ArrayList<>();
            if (attack) {
                sensors.add(new AttackSensor());
            }
            if (player || target || feeding) {
                double range = Math.max(20f, targetRange * 2);
                sensors.add(new NearestPlayerSensor(range, 0, 0));
            }
            if (feeding) {
                sensors.add(new NearestFeedingPlayerSensor(16, 0));
            }
            if (target) {
                Set<String> families = Set.copyOf(targetFamilies);
                sensors.add(new NearestTargetEntitySensor<>(0, targetRange, 20,
                        List.of(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET),
                        entity -> matches(entity, families)));
            }
            return sensors;
        }

        private static boolean matches(Entity entity, Set<String> families) {
            if (entity == null || !entity.isAlive()) {
                return false;
            }
            if (families.isEmpty()) {
                return entity instanceof org.powernukkitx.Player;
            }
            for (String family : families) {
                if ("player".equals(family) && entity instanceof org.powernukkitx.Player) {
                    return true;
                }
                Set<String> own = entity.typeFamily();
                if (own != null && own.contains(family)) {
                    return true;
                }
            }
            return false;
        }
    }
}
