package fr.linesia.addonbridge.pack;

import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.Server;
import org.powernukkitx.resourcepacks.ResourcePack;
import org.powernukkitx.resourcepacks.ResourcePackManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ResourcePackPublisher {

    private final Path outputDir;
    private final Log log;
    private final boolean serverPacksWin;

    public ResourcePackPublisher(Path outputDir, Log log, boolean serverPacksWin) {
        this.outputDir = outputDir;
        this.log = log;
        this.serverPacksWin = serverPacksWin;
    }

    public int publish(List<AddonPack> packs) throws IOException {
        Files.createDirectories(outputDir);
        Set<String> sourcesWithBehavior = new HashSet<>();
        for (AddonPack pack : packs) {
            if (pack.isBehaviorPack()) {
                sourcesWithBehavior.add(pack.source());
            }
        }

        AddonPackLoader loader = new AddonPackLoader();
        Set<UUID> seen = new HashSet<>();
        Set<String> produced = new HashSet<>();

        for (AddonPack pack : packs) {
            if (!pack.isResourcePack()) {
                continue;
            }
            UUID id = pack.uuid();
            if (id != null && !seen.add(id)) {
                log.warn("Duplicate resource pack skipped: " + pack.name() + " (" + id + ")");
                continue;
            }
            try {
                Path archive = zipOf(pack);
                produced.add(archive.getFileName().toString());
                boolean addon = sourcesWithBehavior.contains(pack.source()) || declaresAddon(pack);
                loader.add(new AddonResourcePack(archive.toFile(), addon, pack.usesScript()));
                log.detail("  resource pack ready: " + archive.getFileName());
            } catch (IOException | IllegalArgumentException e) {
                log.warn("Resource pack not published: " + pack.name(), e);
            }
        }

        pruneStaleArchives(produced);

        if (loader.isEmpty()) {
            return 0;
        }
        ResourcePackManager manager = Server.getInstance().getResourcePackManager();
        manager.registerPackLoader(loader);
        manager.reloadPacks();
        order(manager, loader);
        return loader.size();
    }

    @SuppressWarnings("unchecked")
    private void order(ResourcePackManager manager, AddonPackLoader loader) {
        try {
            java.lang.reflect.Field field = ResourcePackManager.class.getDeclaredField("resourcePacks");
            field.setAccessible(true);
            Set<ResourcePack> current = (Set<ResourcePack>) field.get(manager);
            Set<ResourcePack> mine = new LinkedHashSet<>(loader.loadPacks());
            List<ResourcePack> others = new ArrayList<>();
            for (ResourcePack pack : current) {
                if (!mine.contains(pack)) {
                    others.add(pack);
                }
            }
            Set<ResourcePack> ordered = new LinkedHashSet<>();
            if (serverPacksWin) {
                ordered.addAll(mine);
                ordered.addAll(others);
            } else {
                ordered.addAll(others);
                ordered.addAll(mine);
            }
            current.clear();
            current.addAll(ordered);
            log.detail("  resource pack order: " + (serverPacksWin
                    ? "addons first, your own packs win conflicts"
                    : "addons last, addon packs win conflicts"));
        } catch (ReflectiveOperationException | RuntimeException e) {
            log.detail("Resource pack order left untouched: " + e.getClass().getSimpleName());
        }
    }

    private Path zipOf(AddonPack pack) throws IOException {
        UUID id = pack.uuid();
        String base = Archives.slug(pack.source()) + "-" + Archives.slug(pack.name());
        if (id != null) {
            base = base + "-" + id.toString().substring(0, 8);
        }
        Path archive = outputDir.resolve(base + ".mcpack");
        Path stamp = outputDir.resolve(base + ".stamp");
        String fingerprint = Long.toHexString(Archives.fingerprint(pack.root()));
        if (Files.isRegularFile(archive) && Files.isRegularFile(stamp)
                && fingerprint.equals(Files.readString(stamp, StandardCharsets.UTF_8).trim())) {
            return archive;
        }
        Archives.zip(pack.root(), archive);
        Files.writeString(stamp, fingerprint, StandardCharsets.UTF_8);
        return archive;
    }

    private void pruneStaleArchives(Set<String> produced) throws IOException {
        try (var stream = Files.list(outputDir)) {
            for (Path path : stream.toList()) {
                String name = path.getFileName().toString();
                if (name.endsWith(".mcpack") && !produced.contains(name)) {
                    Files.deleteIfExists(path);
                    Files.deleteIfExists(outputDir.resolve(name.replace(".mcpack", ".stamp")));
                }
            }
        }
    }

    private static boolean declaresAddon(AddonPack pack) {
        return "addon".equals(Json.string(Json.obj(pack.manifest(), "metadata"), "product_type", ""));
    }
}
