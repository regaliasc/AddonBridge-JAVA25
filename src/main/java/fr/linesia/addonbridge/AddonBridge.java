package fr.linesia.addonbridge;

import fr.linesia.addonbridge.command.AddonsCommand;
import fr.linesia.addonbridge.loader.BehaviorLoader;
import fr.linesia.addonbridge.loader.CatalogLoader;
import fr.linesia.addonbridge.loader.LoadReport;
import fr.linesia.addonbridge.loader.LootLoader;
import fr.linesia.addonbridge.loader.RecipeLoader;
import fr.linesia.addonbridge.loader.SpawnRuleLoader;
import fr.linesia.addonbridge.pack.AddonPack;
import fr.linesia.addonbridge.pack.AddonScanner;
import fr.linesia.addonbridge.pack.ResourcePackPublisher;
import fr.linesia.addonbridge.runtime.ClassFactory;
import fr.linesia.addonbridge.script.ScriptRuntime;
import fr.linesia.addonbridge.spec.LoadOptions;
import org.powernukkitx.command.Command;
import org.powernukkitx.command.CommandSender;
import org.powernukkitx.plugin.PluginBase;
import org.powernukkitx.utils.Config;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AddonBridge extends PluginBase {

    private final LoadReport report = new LoadReport();
    private List<AddonPack> packs = List.of();
    private ScriptRuntime scripts;
    private Log log;

    @Override
    public void onLoad() {
        saveDefaultConfig();
        Config config = getConfig();
        log = new Log(getLogger(), Log.Level.parse(config.getString("log-level", "normal")));

        if (!config.getBoolean("enabled", true)) {
            log.info("Disabled by configuration.");
            return;
        }

        Path dataFolder = getDataFolder().toPath();
        Path addonsDir = dataFolder.resolve(config.getString("addons-folder", "addons"));
        Path cacheDir = dataFolder.resolve("cache");

        try {
            Set<String> disabled = new HashSet<>(config.getStringList("disabled"));
            packs = new AddonScanner(addonsDir, cacheDir.resolve("extracted"), disabled,
                    config.getBoolean("force-reextract", false), log).scan();
        } catch (Exception e) {
            log.error("Could not scan addons", e);
            return;
        }

        if (packs.isEmpty()) {
            log.info("No addon in " + addonsDir + ": drop your .mcaddon or .mcpack files here.");
            return;
        }

        long behaviorPacks = packs.stream().filter(AddonPack::isBehaviorPack).count();
        long resourcePacks = packs.size() - behaviorPacks;
        log.info("Addons detected: " + packs.size() + " packs (" + behaviorPacks + " BP, " + resourcePacks + " RP).");

        long started = System.currentTimeMillis();
        registerContent(config);
        publishResourcePacks(config, cacheDir.resolve("resourcepacks"));

        log.info("Load finished in " + ((System.currentTimeMillis() - started) / 1000) + " s: "
                + report.summary()
                + (report.failures() > 0 ? " (" + report.failures() + " failures)" : "") + ".");
        if (config.getBoolean("creative-menu", true) && report.items() + report.blocks() > 3000) {
            log.info("Hint: " + (report.items() + report.blocks())
                    + " registered entries. PowerNukkitX rescans the whole creative menu on "
                    + "every addition, so startup stays slow even with the cap. Set "
                    + "creative-menu: false for a fast startup, content stays obtainable "
                    + "with /give and craftable.");
        }
        for (String warning : report.warnings()) {
            log.detail("  " + warning);
        }
        if (report.suppressedWarnings() > 0) {
            log.detail("  ... et " + report.suppressedWarnings() + " more warnings.");
        }
    }

    @Override
    public void onEnable() {
        if (packs.isEmpty() || !getConfig().getBoolean("enabled", true)) {
            return;
        }
        startScripts(getConfig());
        if (scripts == null) {
            return;
        }
        getServer().getPluginManager().registerEvents(scripts.events(), this);
        getServer().getScheduler().scheduleRepeatingTask(this, scripts::tick, 1);
        log.info("Scripts active: " + report.scriptModules() + " modules, "
                + report.scriptComponents() + " custom components.");
    }

    @Override
    public void onDisable() {
        if (scripts != null) {
            scripts.persist(scriptStateFile());
            scripts.close();
            scripts = null;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return AddonsCommand.handle(this, sender, args);
    }

    private Path scriptStateFile() {
        return getDataFolder().toPath().resolve("script-properties.json");
    }

    private void registerContent(Config config) {
        boolean creativeMenu = config.getBoolean("creative-menu", true);
        LoadOptions options = new LoadOptions(
                config.getBoolean("passthrough-unknown-components", true),
                config.getBoolean("apply-placement-traits", true),
                creativeMenu,
                config.getInt("creative-menu-limit", 0),
                config.getBoolean("register-loot-tables", true),
                config.getBoolean("register-entity-ai", true),
                config.getBoolean("creative-group-per-addon", false));
        ClassFactory classes = new ClassFactory();
        BehaviorLoader behaviors = new BehaviorLoader(this, classes, log, report, options);
        RecipeLoader recipes = new RecipeLoader(log, report);
        CatalogLoader catalog = new CatalogLoader(log, report);
        LootLoader loot = new LootLoader(log, report);
        SpawnRuleLoader spawnRules = new SpawnRuleLoader(log, report);

        boolean withItems = config.getBoolean("register-items", true);
        boolean withBlocks = config.getBoolean("register-blocks", true);
        boolean withEntities = config.getBoolean("register-entities", true);
        boolean withRecipes = config.getBoolean("register-recipes", true);
        boolean withGroups = creativeMenu && config.getBoolean("register-creative-groups", true);

        for (AddonPack pack : packs) {
            if (!pack.isBehaviorPack()) {
                continue;
            }
            if (options.lootTables()) {
                loot.load(pack);
            }
        }

        for (AddonPack pack : packs) {
            if (pack.isBehaviorPack()) {
                log.detail("Behavior pack: " + pack.name());
                if (withBlocks) {
                    behaviors.collectBlocks(pack);
                }
            }
        }
        for (AddonPack pack : packs) {
            if (!pack.isBehaviorPack()) {
                continue;
            }
            if (withItems) {
                behaviors.collectItems(pack);
            }
            if (withEntities) {
                behaviors.loadEntities(pack);
            }
        }
        behaviors.commit();
        for (AddonPack pack : packs) {
            if (!pack.isBehaviorPack()) {
                continue;
            }
            if (withRecipes) {
                recipes.load(pack);
            }
            if (withGroups) {
                catalog.load(pack);
            }
            if (withEntities) {
                spawnRules.load(pack);
            }
        }
        if (creativeMenu) {
            behaviors.injectCreativeGroups();
        }
        if (behaviors.definedCreativeGroups() || catalog.defined()) {
            try {
                org.powernukkitx.registry.CreativeGroupsRegistry.register();
            } catch (RuntimeException e) {
                log.warn("Creative group injection failed", e);
            }
        }
        if (behaviors.creativeSkipped() > 0) {
            log.warn("Creative menu capped at " + config.getInt("creative-menu-limit", 0)
                    + " addon entries, " + behaviors.creativeSkipped() + " more were left out. "
                    + "A Bedrock client can crash on join when the creative content packet gets "
                    + "too large. Raise or disable the cap with creative-menu-limit if you know "
                    + "your clients cope. Skipped content stays placeable, craftable and "
                    + "obtainable with /give.");
        }
    }

    private void publishResourcePacks(Config config, Path outputDir) {
        if (!config.getBoolean("serve-resource-packs", true)) {
            return;
        }
        try {
            report.setResourcePacks(new ResourcePackPublisher(outputDir, log,
                    config.getBoolean("server-packs-win-conflicts", true)).publish(packs));
        } catch (Exception e) {
            log.error("Could not publish resource packs", e);
        }
    }

    private void startScripts(Config config) {
        List<AddonPack> scripted = packs.stream().filter(AddonPack::usesScript).toList();
        if (scripted.isEmpty()) {
            return;
        }
        if (!config.getBoolean("run-scripts", true)) {
            log.info("Scripts disabled by configuration ("
                    + scripted.size() + " packs affected).");
            return;
        }
        ScriptRuntime runtime = new ScriptRuntime(this, log);
        runtime.restore(scriptStateFile());
        try {
            if (runtime.start(packs)) {
                scripts = runtime;
                report.setScripts(runtime.loadedModules(),
                        runtime.components().blockCount() + runtime.components().itemCount());
                return;
            }
            log.warn("No script could be loaded.");
        } catch (Throwable e) {
            log.error("Script engine did not start, the rest of the addon still works", e);
        }
        runtime.close();
    }

    public List<AddonPack> packs() {
        return packs;
    }

    public LoadReport report() {
        return report;
    }
}
