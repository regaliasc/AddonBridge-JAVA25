package fr.linesia.addonbridge.command;

import fr.linesia.addonbridge.AddonBridge;
import fr.linesia.addonbridge.pack.AddonPack;
import fr.linesia.addonbridge.pack.PackIndex;
import fr.linesia.addonbridge.runtime.AddonRegistry;
import fr.linesia.addonbridge.spec.BlockSpec;
import fr.linesia.addonbridge.spec.EntitySpec;
import fr.linesia.addonbridge.spec.ItemSpec;
import org.powernukkitx.command.CommandSender;
import org.powernukkitx.utils.TextFormat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AddonsCommand {

    private AddonsCommand() {
    }

    public static boolean handle(AddonBridge plugin, CommandSender sender, String[] args) {
        String action = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
        return switch (action) {
            case "list" -> list(plugin, sender);
            case "status" -> status(plugin, sender);
            case "scripts" -> scripts(plugin, sender);
            case "info" -> args.length < 2 ? false : info(plugin, sender, args[1]);
            case "check" -> check(plugin, sender, args.length > 1 && "all".equalsIgnoreCase(args[1]));
            case "entities" -> entities(sender, args.length > 1 ? args[1] : null);
            case "creative" -> creative(sender);
            default -> false;
        };
    }

    private static boolean list(AddonBridge plugin, CommandSender sender) {
        Map<String, List<AddonPack>> bySource = new LinkedHashMap<>();
        for (AddonPack pack : plugin.packs()) {
            bySource.computeIfAbsent(pack.source(), key -> new java.util.ArrayList<>()).add(pack);
        }
        if (bySource.isEmpty()) {
            sender.sendMessage(TextFormat.GRAY + "No addon loaded.");
            return true;
        }
        sender.sendMessage(TextFormat.AQUA + "Loaded addons (" + bySource.size() + ") :");
        bySource.forEach((source, packs) -> {
            StringBuilder kinds = new StringBuilder();
            for (AddonPack pack : packs) {
                kinds.append(pack.isBehaviorPack() ? "BP" : "RP").append(' ');
            }
            sender.sendMessage(TextFormat.GRAY + " - " + TextFormat.WHITE + source
                    + TextFormat.DARK_GRAY + " [" + kinds.toString().trim() + "]");
        });
        return true;
    }

    private static boolean status(AddonBridge plugin, CommandSender sender) {
        sender.sendMessage(TextFormat.AQUA + "AddonBridge: " + plugin.report().summary());
        if (plugin.report().failures() > 0) {
            sender.sendMessage(TextFormat.YELLOW + "Failures: " + plugin.report().failures()
                    + " (voir la console en log-level: verbose)");
        }
        return true;
    }

    private static boolean scripts(AddonBridge plugin, CommandSender sender) {
        if (plugin.report().scriptModules() == 0) {
            sender.sendMessage(TextFormat.GRAY + "No script loaded.");
            return true;
        }
        sender.sendMessage(TextFormat.AQUA + "Scripts: " + plugin.report().scriptModules()
                + " modules, " + plugin.report().scriptComponents() + " custom components.");
        fr.linesia.addonbridge.script.ScriptRuntime runtime =
                fr.linesia.addonbridge.script.ScriptRuntime.active();
        if (runtime != null) {
            List<String> names = runtime.components().registeredComponents();
            sender.sendMessage(TextFormat.GRAY + "Registered components: "
                    + (names.isEmpty() ? "none" : String.join(", ", names)));
            Map<String, Integer> fired = runtime.components().invocations();
            if (fired.isEmpty()) {
                sender.sendMessage(TextFormat.YELLOW
                        + "No custom component hook has fired since startup.");
            } else {
                sender.sendMessage(TextFormat.AQUA + "Component hooks fired:");
                fired.forEach((key, count) -> sender.sendMessage(
                        TextFormat.GRAY + "  " + key + " x" + count));
            }
        }
        List<String> missing = fr.linesia.addonbridge.script.JsObject.missingMembers();
        if (missing.isEmpty()) {
            sender.sendMessage(TextFormat.GREEN + "No missing @minecraft/server API reached.");
        } else {
            sender.sendMessage(TextFormat.YELLOW + "Unimplemented API reached (" + missing.size() + ") :");
            for (String entry : missing.subList(0, Math.min(15, missing.size()))) {
                sender.sendMessage(TextFormat.GRAY + "  - " + entry);
            }
        }
        return true;
    }

    private static boolean check(AddonBridge plugin, CommandSender sender, boolean everything) {
        PackIndex index = PackIndex.of(plugin.packs());
        sender.sendMessage(TextFormat.AQUA + "Resource packs: " + index.itemTextureCount()
                + " item textures, " + index.geometryCount() + " geometries, "
                + index.attachableCount() + " attachables, " + index.clientEntityCount()
                + " client entities, " + index.soundCount() + " sounds.");

        List<String> missingIcons = new java.util.ArrayList<>();
        List<String> missingAttachables = new java.util.ArrayList<>();
        for (ItemSpec spec : AddonRegistry.items()) {
            String icon = spec.icon();
            if (icon != null && !index.hasItemTexture(icon) && !index.hasTerrainTexture(icon)) {
                missingIcons.add(spec.identifier() + " -> " + icon);
            }
            if (spec.wearableSlot() != null && !index.hasAttachable(spec.identifier())) {
                missingAttachables.add(spec.identifier());
            }
        }
        List<String> missingGeometry = new java.util.ArrayList<>();
        List<String> missingBlockTextures = new java.util.ArrayList<>();
        for (BlockSpec spec : AddonRegistry.blocks()) {
            String geometry = spec.geometry();
            if (geometry != null && !geometry.equals("minecraft:geometry.full_block")
                    && !index.hasGeometry(geometry)) {
                missingGeometry.add(spec.identifier() + " -> " + geometry);
            }
            for (String texture : spec.materialTextures()) {
                if (!index.hasTerrainTexture(texture) && !index.hasItemTexture(texture)) {
                    missingBlockTextures.add(spec.identifier() + " -> " + texture);
                }
            }
        }
        List<String> invisibleEntities = new java.util.ArrayList<>();
        for (EntitySpec spec : AddonRegistry.entities()) {
            if (!index.hasClientEntity(spec.identifier())) {
                invisibleEntities.add(spec.identifier());
            }
        }

        report(sender, "item icons with no texture in any resource pack", missingIcons);
        report(sender, "wearable items with no attachable (they equip but render nothing)",
                missingAttachables);
        report(sender, "blocks with an unknown geometry", missingGeometry);
        report(sender, "textures declared but whose file is absent",
                new java.util.ArrayList<>(index.missingTextureFiles()));
        report(sender, "entities with no client definition, invisible in game "
                + "(normal for a seat or another helper entity)", invisibleEntities);
        if (everything) {
            report(sender, "block textures resolved by the client rather than by an addon pack "
                    + "(a vanilla texture name is expected here)", missingBlockTextures);
        } else if (!missingBlockTextures.isEmpty()) {
            sender.sendMessage(TextFormat.DARK_GRAY + String.valueOf(missingBlockTextures.size())
                    + " block textures come from outside the addon packs, mostly vanilla names. "
                    + "Use /addons check all to list them.");
        }

        if (missingIcons.isEmpty() && missingAttachables.isEmpty() && missingGeometry.isEmpty()
                && index.missingTextureFiles().isEmpty()) {
            sender.sendMessage(TextFormat.GREEN
                    + "Every icon, geometry and attachable the behaviour packs reference exists.");
        }
        return true;
    }

    private static boolean creative(CommandSender sender) {
        var groups = new java.util.ArrayList<>(
                org.powernukkitx.registry.Registries.CREATIVE.getGroupList());
        sender.sendMessage(TextFormat.AQUA + "Creative groups: " + groups.size());

        Map<Integer, Integer> addonPerGroup = new java.util.TreeMap<>();
        Map<Integer, Integer> vanillaPerGroup = new java.util.TreeMap<>();
        int outOfRange = 0;
        for (var entry : org.powernukkitx.registry.CreativeItemRegistry.ITEM_DATA) {
            String id = entry.getItemInstance().getDefinition().getIdentifier();
            int index = entry.getGroupIndex();
            if (index < 0 || index >= groups.size()) {
                outOfRange++;
                continue;
            }
            if (AddonRegistry.hasItem(id) || AddonRegistry.hasBlock(id)) {
                addonPerGroup.merge(index, 1, Integer::sum);
            } else {
                vanillaPerGroup.merge(index, 1, Integer::sum);
            }
        }
        if (outOfRange > 0) {
            sender.sendMessage(TextFormat.RED + String.valueOf(outOfRange)
                    + " creative entries point at a group index that does not exist.");
        }
        int shared = 0;
        for (Integer index : addonPerGroup.keySet()) {
            if (vanillaPerGroup.containsKey(index)) {
                shared++;
            }
        }
        sender.sendMessage(TextFormat.GRAY + "Groups holding addon content: " + addonPerGroup.size()
                + ", of which " + shared + " also hold vanilla items.");
        int shown = 0;
        for (var line : addonPerGroup.entrySet()) {
            if (shown++ >= 14) {
                break;
            }
            int index = line.getKey();
            int vanilla = vanillaPerGroup.getOrDefault(index, 0);
            String name = groups.get(index).getName();
            sender.sendMessage(TextFormat.GRAY + "  [" + index + "] "
                    + (name == null || name.isBlank() ? "(unnamed)" : name)
                    + " addon=" + line.getValue() + " vanilla=" + vanilla
                    + " " + groups.get(index).getCreativeCategory());
        }
        if (addonPerGroup.size() > 14) {
            sender.sendMessage(TextFormat.DARK_GRAY + "  ... and "
                    + (addonPerGroup.size() - 14) + " more groups.");
        }
        return true;
    }

    private static boolean entities(CommandSender sender, String filter) {
        Map<String, Integer> counts = new java.util.TreeMap<>();
        for (org.powernukkitx.level.Level level : org.powernukkitx.Server.getInstance().getLevels().values()) {
            for (org.powernukkitx.entity.Entity entity : level.getEntities()) {
                String id = entity.getIdentifier();
                if (id == null || (filter != null && !id.contains(filter))) {
                    continue;
                }
                if (filter == null && !AddonRegistry.hasEntity(id)) {
                    continue;
                }
                counts.merge(id, 1, Integer::sum);
            }
        }
        if (counts.isEmpty()) {
            sender.sendMessage(TextFormat.GRAY + "No matching entity is loaded right now.");
        } else {
            sender.sendMessage(TextFormat.AQUA + "Loaded entities:");
            counts.forEach((id, count) -> sender.sendMessage(
                    TextFormat.GRAY + "  " + id + " x" + count));
        }
        Map<String, Integer> counters = fr.linesia.addonbridge.runtime.Diagnostics.counters();
        if (!counters.isEmpty()) {
            sender.sendMessage(TextFormat.AQUA + "Interaction counters:");
            new java.util.TreeMap<>(counters).forEach((key, count) -> sender.sendMessage(
                    TextFormat.GRAY + "  " + key + " x" + count));
        }
        Map<String, Integer> mounts = fr.linesia.addonbridge.runtime.AddonEntity.mounts();
        if (mounts.isEmpty()) {
            sender.sendMessage(TextFormat.YELLOW + "No rider has been seated since startup.");
        } else {
            sender.sendMessage(TextFormat.AQUA + "Riders seated:");
            mounts.forEach((id, count) -> sender.sendMessage(
                    TextFormat.GRAY + "  " + id + " x" + count));
        }
        return true;
    }

    private static void report(CommandSender sender, String label, List<String> entries) {
        if (entries.isEmpty()) {
            return;
        }
        sender.sendMessage(TextFormat.YELLOW + String.valueOf(entries.size()) + " " + label + ":");
        for (String entry : entries.subList(0, Math.min(12, entries.size()))) {
            sender.sendMessage(TextFormat.GRAY + "  - " + entry);
        }
        if (entries.size() > 12) {
            sender.sendMessage(TextFormat.DARK_GRAY + "  ... and " + (entries.size() - 12) + " more.");
        }
    }

    private static boolean info(AddonBridge plugin, CommandSender sender, String name) {
        List<AddonPack> matches = plugin.packs().stream()
                .filter(pack -> pack.source().equalsIgnoreCase(name) || pack.name().equalsIgnoreCase(name))
                .toList();
        if (matches.isEmpty()) {
            sender.sendMessage(TextFormat.RED + "Addon not found: " + name);
            return true;
        }
        for (AddonPack pack : matches) {
            sender.sendMessage(TextFormat.AQUA + pack.name() + TextFormat.GRAY + " v" + pack.version());
            sender.sendMessage(TextFormat.GRAY + "  type: " + (pack.isBehaviorPack() ? "behavior pack" : "resource pack"));
            sender.sendMessage(TextFormat.GRAY + "  uuid: " + pack.uuid());
            sender.sendMessage(TextFormat.GRAY + "  scripts: " + (pack.usesScript() ? "yes" : "no"));
        }
        return true;
    }
}
