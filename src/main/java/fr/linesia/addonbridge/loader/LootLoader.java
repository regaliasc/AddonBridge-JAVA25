package fr.linesia.addonbridge.loader;

import com.google.gson.JsonObject;
import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.loot.LootRegistry;
import fr.linesia.addonbridge.loot.LootTable;
import fr.linesia.addonbridge.pack.AddonPack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

public final class LootLoader {

    private final Log log;
    private final LoadReport report;

    public LootLoader(Log log, LoadReport report) {
        this.log = log;
        this.report = report;
    }

    public void load(AddonPack pack) {
        Path root = pack.root().resolve("loot_tables");
        if (!Files.isDirectory(root)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(root)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .forEach(file -> read(root, file));
        } catch (IOException e) {
            log.warn("Unreadable loot table folder: " + root, e);
        }
    }

    private void read(Path root, Path file) {
        try {
            JsonObject json = Json.readObject(file);
            String path = root.relativize(file).toString().replace('\\', '/');
            LootRegistry.put(path, LootTable.parse(path, json));
            report.addLootTable();
        } catch (IOException | RuntimeException e) {
            report.addFailure();
            log.warn("Unreadable loot table: " + file.getFileName(), e);
        }
    }
}
