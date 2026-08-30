package fr.linesia.addonbridge.runtime;

import fr.linesia.addonbridge.loot.LootContext;
import fr.linesia.addonbridge.loot.LootRegistry;
import fr.linesia.addonbridge.script.ScriptRuntime;
import fr.linesia.addonbridge.spec.BlockSpec;
import org.powernukkitx.Player;
import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.block.customblock.CustomBlock;
import org.powernukkitx.block.customblock.CustomBlockDefinition;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.block.property.enums.MinecraftCardinalDirection;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.components.RideableComponent;
import org.powernukkitx.item.Item;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.SimpleAxisAlignedBB;
import org.powernukkitx.math.BlockFace;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class AddonBlock extends Block implements CustomBlock {

    public AddonBlock(@Nullable BlockState blockState) {
        super(blockState);
    }

    protected BlockSpec spec() {
        return AddonRegistry.block(getId());
    }

    @Override
    public CustomBlockDefinition getDefinition() {
        return AddonRegistry.blockDefinition(this);
    }

    @Override
    public String getName() {
        BlockSpec spec = spec();
        String name = spec == null ? null : spec.displayName();
        return name != null ? name : super.getName();
    }

    @Override
    public double getHardness() {
        BlockSpec spec = spec();
        return spec == null ? 1.0 : spec.hardness();
    }

    @Override
    public boolean canBeActivated() {
        BlockSpec spec = spec();
        return spec != null && !spec.customComponents().isEmpty();
    }

    @Override
    public boolean onActivate(@NotNull Item item, @Nullable Player player, BlockFace blockFace,
                              float fx, float fy, float fz) {
        BlockSpec spec = spec();
        ScriptRuntime runtime = ScriptRuntime.active();
        if (spec == null || runtime == null || player == null) {
            Diagnostics.count("block.activate-skipped " + getId());
            return super.onActivate(item, player, blockFace, fx, fy, fz);
        }
        Diagnostics.count("block.activate " + getId());
        boolean handled = false;
        for (String component : spec.customComponents()) {
            handled |= runtime.components().onPlayerInteract(component, this, player, blockFace);
        }
        if (!handled && seatPlayer(player)) {
            return true;
        }
        return handled || super.onActivate(item, player, blockFace, fx, fy, fz);
    }

    private boolean seatPlayer(Player player) {
        Diagnostics.count("seat.scan " + getId());
        if (getLevel() == null) {
            Diagnostics.count("seat.refused no-level");
            return false;
        }
        if (player.isSneaking()) {
            Diagnostics.count("seat.refused sneaking");
            return false;
        }
        if (player.riding != null) {
            Diagnostics.count("seat.refused already-riding");
            return false;
        }
        AxisAlignedBB box = new SimpleAxisAlignedBB(x - 0.5, y - 0.5, z - 0.5, x + 1.5, y + 2, z + 1.5);
        Entity[] nearby = getLevel().getCollidingEntities(box);
        Diagnostics.count("seat.nearby " + nearby.length);
        for (Entity candidate : nearby) {
            if (candidate == player) {
                continue;
            }
            Diagnostics.count("seat.candidate " + candidate.getIdentifier());
            if (!candidate.isRideable()) {
                Diagnostics.count("seat.refused not-rideable " + candidate.getIdentifier());
                continue;
            }
            RideableComponent rideable = candidate.getComponentRideable();
            if (rideable == null) {
                Diagnostics.count("seat.refused no-component");
                continue;
            }
            if (candidate.getPassengers().size() >= Math.max(1, rideable.seatCount())) {
                Diagnostics.count("seat.refused full");
                continue;
            }
            if (!candidate.isAllowedRider(player)) {
                Diagnostics.count("seat.refused rider-not-allowed");
                continue;
            }
            if (candidate.mountEntity(player, true)) {
                AddonEntity.countMount(candidate.getIdentifier());
                Diagnostics.count("seat.mounted " + candidate.getIdentifier());
                return true;
            }
            Diagnostics.count("seat.refused mount-returned-false");
        }
        return false;
    }

    @Override
    public void onEntityCollide(Entity entity) {
        super.onEntityCollide(entity);
        dispatch(component -> ScriptRuntime.active().components().onStepOn(component, this, entity));
    }

    @Override
    public void onEntityFallOn(Entity entity, float fallDistance) {
        super.onEntityFallOn(entity, fallDistance);
        dispatch(component -> ScriptRuntime.active().components().onEntityFallOn(component, this, entity));
    }

    private void dispatch(java.util.function.Predicate<String> hook) {
        BlockSpec spec = spec();
        if (spec == null || ScriptRuntime.active() == null) {
            return;
        }
        for (String component : spec.customComponents()) {
            hook.test(component);
        }
    }

    @Override
    public Item[] getDrops(Item item) {
        BlockSpec spec = spec();
        String table = spec == null ? null : spec.lootTable();
        if (table == null || !LootRegistry.has(table)) {
            return super.getDrops(item);
        }
        List<Item> drops = LootRegistry.roll(table, new LootContext(item, null));
        return drops.toArray(Item.EMPTY_ARRAY);
    }

    @Override
    public int getToolType() {
        BlockSpec spec = spec();
        return spec == null ? super.getToolType() : spec.toolType();
    }

    @Override
    public boolean place(@NotNull Item item, @NotNull Block block, @NotNull Block target,
                         @NotNull BlockFace face, double fx, double fy, double fz, @Nullable Player player) {
        BlockSpec spec = spec();
        if (spec != null && spec.facesPlacer() && player != null
                && getProperties().getPropertyTypeSet().contains(CommonBlockProperties.MINECRAFT_CARDINAL_DIRECTION)) {
            setPropertyValue(CommonBlockProperties.MINECRAFT_CARDINAL_DIRECTION,
                    MinecraftCardinalDirection.fromBlockFace(player.getHorizontalFacing().getOpposite()));
        }
        boolean placed = super.place(item, block, target, face, fx, fy, fz, player);
        if (placed) {
            ScriptRuntime runtime = ScriptRuntime.active();
            if (runtime != null && spec != null) {
                Block placedBlock = getLevel() == null ? this : getLevel().getBlock(this);
                for (String component : spec.customComponents()) {
                    runtime.components().onPlace(component, placedBlock, player);
                }
            }
        }
        return placed;
    }

    @Override
    public boolean onBreak(Item item) {
        BlockSpec spec = spec();
        ScriptRuntime runtime = ScriptRuntime.active();
        if (spec != null && runtime != null) {
            for (String component : spec.customComponents()) {
                runtime.components().onPlayerDestroy(component, this, null);
            }
        }
        return super.onBreak(item);
    }
}
