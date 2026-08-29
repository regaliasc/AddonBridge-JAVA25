package fr.linesia.addonbridge.pack;

import org.powernukkitx.resourcepacks.ResourcePack;
import org.powernukkitx.resourcepacks.loader.ResourcePackLoader;

import java.util.ArrayList;
import java.util.List;

public final class AddonPackLoader implements ResourcePackLoader {

    private final List<ResourcePack> packs = new ArrayList<>();

    public void add(ResourcePack pack) {
        packs.add(pack);
    }

    public boolean isEmpty() {
        return packs.isEmpty();
    }

    public int size() {
        return packs.size();
    }

    @Override
    public List<ResourcePack> loadPacks() {
        return new ArrayList<>(packs);
    }
}
