package fr.linesia.addonbridge.script;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.pack.AddonPack;
import fr.linesia.addonbridge.script.api.JsSystem;
import fr.linesia.addonbridge.script.api.JsWorld;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.Source;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.io.IOAccess;
import org.powernukkitx.Server;
import org.powernukkitx.command.CommandSender;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.plugin.Plugin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScriptRuntime implements AutoCloseable {

    private static ScriptRuntime active;

    private final Plugin plugin;
    private final Log log;
    private final ScriptScheduler scheduler;
    private final ScriptEvents events;
    private final CustomComponents components;
    private final Map<String, Map<String, Object>> dynamicProperties = new LinkedHashMap<>();
    private final ByteArrayOutputStream consoleBuffer = new ByteArrayOutputStream();

    private Engine engine;
    private Context context;
    private ScriptBridge bridge;
    private int loadedModules;

    public ScriptRuntime(Plugin plugin, Log log) {
        this.plugin = plugin;
        this.log = log;
        this.scheduler = new ScriptScheduler(log);
        this.events = new ScriptEvents(log, this.scheduler);
        this.components = new CustomComponents(log);
    }

    public static ScriptRuntime active() {
        return active;
    }

    public ScriptEvents events() {
        return events;
    }

    public CustomComponents components() {
        return components;
    }

    public ScriptScheduler scheduler() {
        return scheduler;
    }

    public int loadedModules() {
        return loadedModules;
    }

    public boolean start(List<AddonPack> packs) {
        List<Entry> entries = collect(packs);
        if (entries.isEmpty()) {
            return false;
        }
        try {
            engine = Engine.newBuilder("js")
                    .option("engine.WarnInterpreterOnly", "false")
                    .out(consoleBuffer)
                    .err(consoleBuffer)
                    .build();
            context = Context.newBuilder("js")
                    .engine(engine)
                    .allowIO(IOAccess.newBuilder().fileSystem(new ModuleFileSystem()).build())
                    .allowHostAccess(org.graalvm.polyglot.HostAccess.ALL)
                    .allowExperimentalOptions(true)
                    .option("js.esm-eval-returns-exports", "true")
                    .option("js.ecmascript-version", "2023")
                    .build();
        } catch (Throwable e) {
            log.error("Moteur JavaScript indisponible", e);
            return false;
        }

        try {
            active = this;
            bridge = new ScriptBridge(context, scheduler, events, log);
            context.getBindings("js").putMember("__addonBridge", bridge);
        } catch (Throwable e) {
            log.error("JavaScript bridge failed to initialise", e);
            close();
            return false;
        }

        for (Entry entry : entries) {
            evaluate(entry);
        }
        fireStartup();
        flushConsole();
        components.freeze();
        reportMissing();
        return loadedModules > 0;
    }

    public void reportMissing() {
        List<String> missing = JsObject.missingMembers();
        if (missing.isEmpty()) {
            return;
        }
        JsObject.clearMissingMembers();
        log.warn("Unimplemented @minecraft/server API reached by scripts: "
                + String.join(", ", missing.subList(0, Math.min(25, missing.size())))
                + (missing.size() > 25 ? " (+" + (missing.size() - 25) + ")" : ""));
    }

    private void fireStartup() {
        JsObject startup = new JsObject() {
            {
                read("blockComponentRegistry", components::blockRegistry);
                read("itemComponentRegistry", components::itemRegistry);
            }
        };
        try {
            events.systemBeforeEvents().emit("startup", startup);
            events.beforeEvents().emit("worldInitialize", startup);
            events.afterEvents().emit("worldLoad", new JsObject() {
            });
            events.afterEvents().emit("worldInitialize", new JsObject() {
            });
        } catch (Throwable e) {
            log.warn("Script startup event failed", e);
        }
    }

    private void evaluate(Entry entry) {
        try {
            Source source = Source.newBuilder("js", entry.file.toFile())
                    .mimeType("application/javascript+module")
                    .build();
            context.eval(source);
            loadedModules++;
            log.detail("  script loaded: " + entry.pack + " -> " + entry.file.getFileName());
        } catch (Throwable e) {
            log.warn("Script not loaded: " + entry.pack + " -> " + entry.file.getFileName(), e);
        }
    }

    private List<Entry> collect(List<AddonPack> packs) {
        List<Entry> entries = new ArrayList<>();
        for (AddonPack pack : packs) {
            if (!pack.isBehaviorPack()) {
                continue;
            }
            String relative = scriptEntry(pack);
            if (relative == null) {
                continue;
            }
            Path file = pack.root().resolve(relative);
            if (Files.isRegularFile(file)) {
                entries.add(new Entry(pack.name(), file));
            } else {
                log.warn("Script entry declared but missing from pack " + pack.name() + ": " + relative);
            }
        }
        return entries;
    }

    private static String scriptEntry(AddonPack pack) {
        JsonArray modules = Json.array(pack.manifest(), "modules");
        if (modules == null) {
            return null;
        }
        for (JsonElement element : modules) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject module = element.getAsJsonObject();
            String type = Json.string(module, "type", "");
            if ("script".equals(type) || "javascript".equals(type)) {
                return Json.string(module, "entry", null);
            }
        }
        return null;
    }

    public void tick() {
        if (context == null) {
            return;
        }
        try {
            scheduler.tick();
        } catch (ScriptAbort abort) {
            log.warn("Scripts stopped: " + abort.getMessage());
            close();
            return;
        } catch (Throwable e) {
            log.warn("Script tick error", e);
        }
        flushConsole();
        if (scheduler.currentTick() % 1200 == 0) {
            reportMissing();
        }
    }

    private void flushConsole() {
        if (consoleBuffer.size() == 0) {
            return;
        }
        String output = consoleBuffer.toString(StandardCharsets.UTF_8);
        consoleBuffer.reset();
        for (String line : output.split("\\R")) {
            if (!line.isBlank()) {
                log.info("[script] " + line.trim());
            }
        }
    }

    @Override
    public void close() {
        scheduler.cancelAll();
        if (context != null) {
            try {
                context.close(true);
            } catch (Throwable ignored) {
            }
            context = null;
        }
        if (engine != null) {
            try {
                engine.close(true);
            } catch (Throwable ignored) {
            }
            engine = null;
        }
        if (active == this) {
            active = null;
        }
    }

    public static boolean dispatch(Entity entity, String command) {
        CommandSender sender = entity instanceof CommandSender commandSender
                ? commandSender : Server.getInstance().getConsoleSender();
        return runCommand(sender, command);
    }

    public static boolean dispatchConsole(String command) {
        return runCommand(Server.getInstance().getConsoleSender(), command);
    }

    private static boolean runCommand(CommandSender sender, String command) {
        String line = stripSlash(command);
        try {
            Boolean shimmed = CommandShim.tryExecute(sender, line);
            if (shimmed != null) {
                return shimmed;
            }
            return Server.getInstance().executeCommand(sender, line) > 0;
        } catch (Throwable e) {
            return false;
        }
    }

    private static String stripSlash(String command) {
        return command.startsWith("/") ? command.substring(1) : command;
    }

    public static Object resolved(Object value) {
        ScriptRuntime runtime = active;
        if (runtime == null || runtime.context == null) {
            return value;
        }
        return runtime.bridge.resolvePromise(value);
    }

    public static Object waitTicks(int ticks) {
        ScriptRuntime runtime = active;
        return runtime == null ? null : runtime.bridge.waitTicks(ticks);
    }

    public static Object dynamicProperty(String scope, String id) {
        ScriptRuntime runtime = active;
        if (runtime == null) {
            return null;
        }
        Map<String, Object> values = runtime.dynamicProperties.get(scope);
        return values == null ? null : values.get(id);
    }

    public static void setDynamicProperty(String scope, String id, Value value) {
        ScriptRuntime runtime = active;
        if (runtime == null || id == null || id.isEmpty()) {
            return;
        }
        Map<String, Object> values = runtime.dynamicProperties
                .computeIfAbsent(scope, key -> new LinkedHashMap<>());
        if (value == null || value.isNull()) {
            values.remove(id);
        } else if (value.isBoolean()) {
            values.put(id, value.asBoolean());
        } else if (value.isNumber()) {
            values.put(id, value.asDouble());
        } else {
            values.put(id, value.toString());
        }
    }

    public static List<String> dynamicPropertyIds(String scope) {
        ScriptRuntime runtime = active;
        if (runtime == null) {
            return List.of();
        }
        Map<String, Object> values = runtime.dynamicProperties.get(scope);
        return values == null ? List.of() : new ArrayList<>(values.keySet());
    }

    public static void clearDynamicProperties(String scope) {
        ScriptRuntime runtime = active;
        if (runtime != null) {
            runtime.dynamicProperties.remove(scope);
        }
    }

    public void persist(Path file) {
        try {
            JsonObject root = new JsonObject();
            dynamicProperties.forEach((scope, values) -> {
                JsonObject entry = new JsonObject();
                values.forEach((key, value) -> {
                    if (value instanceof Boolean flag) {
                        entry.addProperty(key, flag);
                    } else if (value instanceof Number number) {
                        entry.addProperty(key, number);
                    } else {
                        entry.addProperty(key, String.valueOf(value));
                    }
                });
                root.add(scope, entry);
            });
            Files.writeString(file, root.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.warn("Dynamic properties not saved", e);
        }
    }

    public void restore(Path file) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            JsonObject root = Json.readObject(file);
            for (Map.Entry<String, JsonElement> scope : root.entrySet()) {
                if (!scope.getValue().isJsonObject()) {
                    continue;
                }
                Map<String, Object> values = dynamicProperties
                        .computeIfAbsent(scope.getKey(), key -> new LinkedHashMap<>());
                for (Map.Entry<String, JsonElement> entry : scope.getValue().getAsJsonObject().entrySet()) {
                    JsonElement value = entry.getValue();
                    if (!value.isJsonPrimitive()) {
                        continue;
                    }
                    if (value.getAsJsonPrimitive().isBoolean()) {
                        values.put(entry.getKey(), value.getAsBoolean());
                    } else if (value.getAsJsonPrimitive().isNumber()) {
                        values.put(entry.getKey(), value.getAsDouble());
                    } else {
                        values.put(entry.getKey(), value.getAsString());
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            log.warn("Dynamic properties not restored", e);
        }
    }

    private record Entry(String pack, Path file) {
    }
}
