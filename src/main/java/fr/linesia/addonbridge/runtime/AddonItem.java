package fr.linesia.addonbridge.runtime;

import fr.linesia.addonbridge.script.ScriptRuntime;
import fr.linesia.addonbridge.spec.ItemSpec;
import org.powernukkitx.Player;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.customitem.CustomItem;
import org.powernukkitx.item.customitem.CustomItemDefinition;
import org.powernukkitx.math.Vector3;
import org.jetbrains.annotations.NotNull;

public class AddonItem extends Item implements CustomItem {

    public AddonItem(@NotNull String identifier) {
        super(identifier);
    }

    @Override
    public CustomItemDefinition getDefinition() {
        return AddonRegistry.itemDefinition(this);
    }

    @Override
    public boolean onClickAir(Player player, Vector3 directionVector) {
        return dispatchUse(player) || super.onClickAir(player, directionVector);
    }

    @Override
    public boolean onUse(Player player, int ticksUsed) {
        return dispatchUse(player) || super.onUse(player, ticksUsed);
    }

    private boolean dispatchUse(Player player) {
        ItemSpec spec = fr.linesia.addonbridge.runtime.AddonRegistry.item(getId());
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
