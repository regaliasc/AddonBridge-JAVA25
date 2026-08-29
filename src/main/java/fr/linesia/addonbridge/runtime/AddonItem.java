package fr.linesia.addonbridge.runtime;

import fr.linesia.addonbridge.script.ScriptRuntime;
import fr.linesia.addonbridge.spec.ItemSpec;
import org.powernukkitx.Player;
import org.powernukkitx.block.Block;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.customitem.CustomItem;
import org.powernukkitx.item.customitem.CustomItemDefinition;
import org.powernukkitx.math.Vector3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class AddonItem extends Item implements CustomItem {

    public AddonItem(@NotNull String identifier) {
        super(identifier);
    }

    @Override
    public CustomItemDefinition getDefinition() {
        return AddonRegistry.itemDefinition(this);
    }

    @Override
    public Integer getDiggerSpeed(@Nullable Block block) {
        DiggerRules rules = AddonRegistry.digger(getId());
        if (rules != null) {
            return rules.speedFor(block);
        }
        try {
            return super.getDiggerSpeed(block);
        } catch (Throwable e) {
            return null;
        }
    }

    @Override
    public int getTier() {
        DiggerRules rules = AddonRegistry.digger(getId());
        return rules == null ? super.getTier() : rules.tier();
    }

    @Override
    public boolean onClickAir(Player player, Vector3 directionVector) {
        boolean base = super.onClickAir(player, directionVector);
        return dispatchUse(player) || base;
    }

    @Override
    public boolean onUse(Player player, int ticksUsed) {
        boolean base = super.onUse(player, ticksUsed);
        return dispatchUse(player) || base;
    }

    @Override
    public boolean useOn(Block block) {
        boolean handled = dispatchBlockComponents(block);
        return super.useOn(block) || handled;
    }

    @Override
    public boolean useOn(Entity entity) {
        boolean handled = dispatchEntityComponents(entity);
        return super.useOn(entity) || handled;
    }

    private boolean dispatchBlockComponents(Block block) {
        ItemSpec spec = AddonRegistry.item(getId());
        ScriptRuntime runtime = ScriptRuntime.active();
        if (spec == null || runtime == null || block == null) {
            return false;
        }
        boolean handled = false;
        for (String component : spec.customComponents()) {
            handled |= runtime.components().onMineBlock(component, this, block);
        }
        return handled;
    }

    private boolean dispatchEntityComponents(Entity target) {
        ItemSpec spec = AddonRegistry.item(getId());
        ScriptRuntime runtime = ScriptRuntime.active();
        if (spec == null || runtime == null || target == null) {
            return false;
        }
        boolean handled = false;
        for (String component : spec.customComponents()) {
            handled |= runtime.components().onHitEntity(component, this, target);
        }
        return handled;
    }

    private boolean dispatchUse(Player player) {
        ItemSpec spec = AddonRegistry.item(getId());
        if (spec == null || player == null) {
            return false;
        }
        boolean handled = shoot(spec, player);
        ScriptRuntime runtime = ScriptRuntime.active();
        if (runtime != null) {
            for (String component : spec.customComponents()) {
                handled |= runtime.components().onUse(component, this, player);
            }
        }
        return handled;
    }

    private boolean shoot(ItemSpec spec, Player player) {
        String projectile = spec.projectileEntity();
        if (projectile == null || player.getLevel() == null) {
            return false;
        }
        return Projectiles.launch(player, projectile, spec.projectilePower());
    }

    @Override
    public AddonItem clone() {
        return (AddonItem) super.clone();
    }
}
