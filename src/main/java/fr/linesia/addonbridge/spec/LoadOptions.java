package fr.linesia.addonbridge.spec;

public record LoadOptions(boolean passthroughComponents,
                          boolean applyPlacementTraits,
                          boolean creativeMenu,
                          boolean lootTables,
                          boolean entityAi) {
}
