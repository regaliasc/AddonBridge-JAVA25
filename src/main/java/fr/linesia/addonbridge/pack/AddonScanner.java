package fr.linesia.addonbridge.pack;

import com.google.gson.JsonObject;
import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.json.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

public final class AddonScanner {

    private static final int MAX_NESTING = 4;
    private static final String STAMP = ".addonbridge-hash";

    private final Path addonsDir;
    private final Path cacheDir;
    private final Set<String> disabled;
    private final boolean forceReextract;
    private final Log log;

    public AddonScanner(Path addonsDir, Path cacheDir, Set<String> disabled, boolean forceReextract, Log log) {
        this.addonsDir = addonsDir;
        this.cacheDir = cacheDir;
        this.disabled = disabled;
        this.forceReextract = forceReextract;
        this.log = log;
    }

    public List<AddonPack> scan() throws IOException {
        Files.createDirectories(addonsDir);
        Files.createDirectories(cacheDir);
        List<AddonPack> packs = new ArrayList<>();
        for (Path entry : sortedChildren(addonsDir)) {
            String name = Archives.baseName(entry);
            if (isIgnored(entry)) {
                continue;
            }
            if (disabled.contains(name) || disabled.contains(entry.getFileName().toString())) {
                log.info("Addon skipped by config: " + name);
                continue;
            }
            try {
                collect(name, entry, packs, 0);
            } catch (IOException e) {
                log.error("Could not read addon " + name, e);
            }
        }
        packs.sort(Comparator.comparing(AddonPack::source).thenComparing(AddonPack::name));
        return packs;
    }

    private void collect(String source, Path entry, Collection<AddonPack> packs, int depth) throws IOException {
        if (depth > MAX_NESTING) {
            return;
        }
        if (Archives.isArchive(entry)) {
            Path extracted = extract(source, entry);
            if (extracted != null) {
                collect(source, extracted, packs, depth + 1);
            }
            return;
        }
        if (!Files.isDirectory(entry)) {
            return;
        }
        Path manifest = entry.resolve("manifest.json");
        if (Files.isRegularFile(manifest)) {
            try {
                JsonObject json = Json.readObject(manifest);
                AddonPack pack = AddonPack.of(source, entry, json);
                packs.add(pack);
                log.detail("  pack " + pack.name() + " (" + kindOf(pack) + ") -> " + entry);
            } catch (IOException e) {
                log.warn("Unreadable manifest.json in " + entry, e);
            }
            return;
        }
        for (Path child : sortedChildren(entry)) {
            if (isIgnored(child)) {
                continue;
            }
            collect(source, child, packs, depth + 1);
        }
    }

    private Path extract(String source, Path archive) throws IOException {
        String hash = Archives.digest(archive);
        Path target = cacheDir.resolve(Archives.slug(source) + "-" + Archives.slug(Archives.baseName(archive)));
        Path stamp = target.resolve(STAMP);
        if (!forceReextract && Files.isRegularFile(stamp)
                && hash.equals(Files.readString(stamp, StandardCharsets.UTF_8).trim())) {
            log.detail("  cache up to date: " + archive.getFileName());
            return target;
        }
        log.detail("  extracting: " + archive.getFileName());
        Archives.extract(archive, target);
        Files.writeString(stamp, hash, StandardCharsets.UTF_8);
        return target;
    }

    private static String kindOf(AddonPack pack) {
        if (pack.isBehaviorPack() && pack.isResourcePack()) {
            return "BP+RP";
        }
        return pack.isBehaviorPack() ? "BP" : "RP";
    }

    private static boolean isIgnored(Path path) {
        String name = path.getFileName().toString();
        if (name.startsWith(".") || name.startsWith("__MACOSX")) {
            return true;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".key") || lower.endsWith(".md") || lower.endsWith(".txt");
    }

    private static List<Path> sortedChildren(Path dir) throws IOException {
        try (Stream<Path> stream = Files.list(dir)) {
            return stream.sorted().toList();
        }
    }
}
