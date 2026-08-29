package fr.linesia.addonbridge.runtime;

import org.powernukkitx.item.Item;
import org.powernukkitx.item.customitem.CustomItem;
import org.powernukkitx.item.customitem.CustomItemDefinition;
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
    public AddonItem clone() {
        return (AddonItem) super.clone();
    }
}
