package fr.linesia.addonbridge.ai;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.ai.behavior.Behavior;
import org.powernukkitx.entity.ai.behavior.IBehavior;
import org.powernukkitx.entity.ai.behaviorgroup.BehaviorGroup;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.ai.controller.IController;
import org.powernukkitx.entity.ai.controller.LookController;
import org.powernukkitx.entity.ai.controller.WalkController;
import org.powernukkitx.entity.ai.evaluator.EntityCheckEvaluator;
import org.powernukkitx.entity.ai.evaluator.IBehaviorEvaluator;
import org.powernukkitx.entity.ai.evaluator.MemoryCheckNotEmptyEvaluator;
import org.powernukkitx.entity.ai.evaluator.ProbabilityEvaluator;
import org.powernukkitx.entity.ai.executor.FleeFromTargetExecutor;
import org.powernukkitx.entity.ai.executor.FlatRandomRoamExecutor;
import org.powernukkitx.entity.ai.executor.LookAtTargetExecutor;
import org.powernukkitx.entity.ai.executor.MeleeAttackExecutor;
import org.powernukkitx.entity.ai.executor.MoveToTargetExecutor;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.ai.route.finder.impl.SimpleFlatAStarRouteFinder;
import org.powernukkitx.entity.ai.route.posevaluator.WalkingPosEvaluator;
import org.powernukkitx.entity.ai.sensor.AttackSensor;
import org.powernukkitx.entity.ai.sensor.ISensor;
import org.powernukkitx.entity.ai.sensor.NearestPlayerSensor;
import org.powernukkitx.entity.ai.sensor.NearestTargetEntitySensor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

    public static IBehaviorGroup build(EntityIntelligent entity, JsonObject components, float movementSpeed) {
        List<IBehavior> behaviors = new ArrayList<>();
        List<ISensor> sensors = new ArrayList<>();
        boolean needsAttackSensor = false;
        boolean needsPlayerSensor = false;
        boolean needsTargetSensor = false;
        float speed = movementSpeed > 0 ? Math.max(0.15f, movementSpeed * 1.4f) : DEFAULT_SPEED;

        for (Map.Entry<String, JsonElement> entry : components.entrySet()) {
            if (!entry.getKey().startsWith(PREFIX) || !entry.getValue().isJsonObject()) {
                continue;
            }
            String name = entry.getKey().substring(PREFIX.length());
            JsonObject options = entry.getValue().getAsJsonObject();
            int priority = invertPriority(Json.integer(options, "priority"));
            float localSpeed = speedOf(options, speed);

            switch (name) {
                case "melee_attack", "delayed_attack" -> {
                    behaviors.add(new Behavior(
                            new MeleeAttackExecutor(CoreMemoryTypes.ATTACK_TARGET, localSpeed, 40, true, 30),
                            new EntityCheckEvaluator(CoreMemoryTypes.ATTACK_TARGET), priority, 1));
                    behaviors.add(new Behavior(
                            new MeleeAttackExecutor(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET, localSpeed, 40, true, 30),
                            new EntityCheckEvaluator(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET), priority - 1, 1));
                    needsAttackSensor = true;
                    needsTargetSensor = true;
                }
                case "hurt_by_target" -> needsAttackSensor = true;
                case "nearest_attackable_target" -> needsTargetSensor = true;
                case "random_stroll", "random_swim", "move_to_land", "move_to_water", "run_around_like_crazy" -> {
                    Integer range = Json.integer(options, "xz_dist");
                    Integer interval = Json.integer(options, "interval");
                    behaviors.add(new Behavior(
                            new FlatRandomRoamExecutor(localSpeed, range == null ? 12 : Math.max(4, range),
                                    interval == null ? 100 : Math.max(20, interval), false, -1, true, 10),
                            entityRef -> true, priority, 1));
                }
                case "panic" -> {
                    behaviors.add(new Behavior(
                            new FleeFromTargetExecutor(CoreMemoryTypes.NEAREST_PLAYER, localSpeed),
                            new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_PLAYER), priority, 1));
                    needsPlayerSensor = true;
                }
                case "follow_parent", "tempt" -> {
                    behaviors.add(new Behavior(
                            new MoveToTargetExecutor(CoreMemoryTypes.NEAREST_PLAYER, localSpeed, true),
                            new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_PLAYER), priority, 1));
                    needsPlayerSensor = true;
                }
                case "look_at_player", "look_at_entity", "look_at_target" -> {
                    behaviors.add(new Behavior(
                            new LookAtTargetExecutor(CoreMemoryTypes.NEAREST_PLAYER, 100),
                            new MemoryCheckNotEmptyEvaluator(CoreMemoryTypes.NEAREST_PLAYER), priority, 1));
                    needsPlayerSensor = true;
                }
                case "random_look_around", "random_look_around_and_sit" -> behaviors.add(new Behavior(
                        new LookAtTargetExecutor(CoreMemoryTypes.LOOK_TARGET, 100),
                        new ProbabilityEvaluator(4, 10), priority, 1));
                default -> {
                }
            }
        }

        if (behaviors.isEmpty()) {
            return null;
        }
        if (needsAttackSensor) {
            sensors.add(new AttackSensor());
        }
        if (needsPlayerSensor || needsTargetSensor) {
            sensors.add(new NearestPlayerSensor(40, 0, 0));
        }
        if (needsTargetSensor) {
            sensors.add(new NearestTargetEntitySensor<>(0, 16, 20,
                    List.of(CoreMemoryTypes.NEAREST_SUITABLE_ATTACK_TARGET)));
        }

        List<IController> controllers = new ArrayList<>();
        controllers.add(new WalkController());
        controllers.add(new LookController(true, true));

        return BehaviorGroup.builder(entity)
                .behaviors(behaviors)
                .sensors(sensors)
                .controllers(controllers)
                .routeFinder(new SimpleFlatAStarRouteFinder(new WalkingPosEvaluator(), entity))
                .build();
    }

    private static float speedOf(JsonObject options, float fallback) {
        Float multiplier = Json.decimal(options, "speed_multiplier");
        return multiplier == null ? fallback : Math.max(0.1f, fallback * multiplier);
    }

    private static int invertPriority(Integer declared) {
        int value = declared == null ? 5 : declared;
        return Math.max(1, 20 - value);
    }
}
