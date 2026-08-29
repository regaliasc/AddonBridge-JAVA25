package fr.linesia.addonbridge.spawn;

import org.powernukkitx.level.entity.condition.Condition;
import org.powernukkitx.level.entity.spawners.SpawnRule;

public final class AddonSpawnRule extends SpawnRule {

    public AddonSpawnRule(String entityId, int herdMin, int herdMax, int weight, Condition... conditions) {
        super(entityId, herdMin, herdMax, weight, conditions);
    }
}
