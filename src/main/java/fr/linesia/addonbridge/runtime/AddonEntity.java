package fr.linesia.addonbridge.runtime;

import fr.linesia.addonbridge.loot.LootContext;
import fr.linesia.addonbridge.loot.LootRegistry;
import fr.linesia.addonbridge.spec.EntitySpec;
import org.powernukkitx.Player;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.custom.CustomEntity;
import org.powernukkitx.entity.mob.EntityMob;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.item.Item;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public abstract class AddonEntity extends EntityMob implements CustomEntity {

    public AddonEntity(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    protected EntitySpec spec() {
        return AddonRegistry.entity(getIdentifier());
    }

    @Override
    public Item[] getDrops(@NotNull Item weapon) {
        EntitySpec spec = spec();
        String table = spec == null ? null : spec.lootTable();
        if (table == null || !LootRegistry.has(table)) {
            return super.getDrops(weapon);
        }
        Player killer = getLastDamageCause() instanceof EntityDamageByEntityEvent event
                && event.getDamager() instanceof Player player ? player : null;
        List<Item> drops = LootRegistry.roll(table, new LootContext(weapon, killer));
        return drops.toArray(Item.EMPTY_ARRAY);
    }

    @Override
    public IBehaviorGroup requireBehaviorGroup() {
        EntitySpec spec = spec();
        IBehaviorGroup group = spec == null ? null : spec.behaviorGroup(this);
        return group != null ? group : super.requireBehaviorGroup();
    }
}
