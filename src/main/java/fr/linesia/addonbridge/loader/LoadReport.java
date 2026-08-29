package fr.linesia.addonbridge.loader;

import java.util.ArrayList;
import java.util.List;

public final class LoadReport {

    private static final int MAX_WARNINGS = 200;

    private int items;
    private int blocks;
    private int entities;
    private int recipes;
    private int groups;
    private int lootTables;
    private int spawnRules;
    private int scriptModules;
    private int scriptComponents;
    private int resourcePacks;
    private int failures;
    private int suppressedWarnings;
    private final List<String> warnings = new ArrayList<>();

    public void addItem() {
        items++;
    }

    public void addBlock() {
        blocks++;
    }

    public void addEntity() {
        entities++;
    }

    public void addRecipe() {
        recipes++;
    }

    public void addGroup() {
        groups++;
    }

    public void addLootTable() {
        lootTables++;
    }

    public int lootTables() {
        return lootTables;
    }

    public void addSpawnRule() {
        spawnRules++;
    }

    public int spawnRules() {
        return spawnRules;
    }

    public void setScripts(int modules, int components) {
        scriptModules = modules;
        scriptComponents = components;
    }

    public int scriptModules() {
        return scriptModules;
    }

    public int scriptComponents() {
        return scriptComponents;
    }

    public void setResourcePacks(int count) {
        resourcePacks = count;
    }

    public void addFailure() {
        failures++;
    }

    public void warn(String message) {
        if (warnings.size() < MAX_WARNINGS) {
            warnings.add(message);
        } else {
            suppressedWarnings++;
        }
    }

    public void warnAll(List<String> messages) {
        messages.forEach(this::warn);
    }

    public int suppressedWarnings() {
        return suppressedWarnings;
    }

    public int items() {
        return items;
    }

    public int blocks() {
        return blocks;
    }

    public int entities() {
        return entities;
    }

    public int recipes() {
        return recipes;
    }

    public int groups() {
        return groups;
    }

    public int resourcePacks() {
        return resourcePacks;
    }

    public int failures() {
        return failures;
    }

    public List<String> warnings() {
        return warnings;
    }

    public String summary() {
        return items + " items, " + blocks + " blocks, " + entities + " entities, "
                + recipes + " recipes, " + lootTables + " loot tables, "
                + spawnRules + " spawn rules, " + groups + " creative groups, "
                + resourcePacks + " resource packs"
                + (scriptModules > 0 ? ", " + scriptModules + " scripts ("
                        + scriptComponents + " components)" : "");
    }
}
