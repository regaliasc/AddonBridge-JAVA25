package fr.linesia.addonbridge.spec;

public record LoadOptions(boolean passthroughComponents,
                          boolean applyPlacementTraits,
                          boolean creativeMenu,
                          int creativeMenuLimit,
                          boolean lootTables,
                          boolean entityAi,
                          boolean creativeGroupPerAddon) {
    public LoadOptions withoutCreativeMenu() {
        return new LoadOptions(passthroughComponents, applyPlacementTraits, false,
                creativeMenuLimit, lootTables, entityAi, creativeGroupPerAddon);
    }
}
