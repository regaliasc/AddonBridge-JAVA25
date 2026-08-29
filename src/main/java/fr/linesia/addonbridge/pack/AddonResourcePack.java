package fr.linesia.addonbridge.pack;

import org.powernukkitx.resourcepacks.ZippedResourcePack;

import java.io.File;

public final class AddonResourcePack extends ZippedResourcePack {

    private final boolean addonPack;
    private final boolean script;

    public AddonResourcePack(File file, boolean addonPack, boolean script) {
        super(file);
        this.addonPack = addonPack;
        this.script = script;
    }

    @Override
    public boolean isAddonPack() {
        return addonPack;
    }

    @Override
    public boolean usesScript() {
        return script;
    }
}
