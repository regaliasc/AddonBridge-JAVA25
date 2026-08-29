package fr.linesia.addonbridge.command;

import fr.linesia.addonbridge.AddonBridge;
import fr.linesia.addonbridge.pack.AddonPack;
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
