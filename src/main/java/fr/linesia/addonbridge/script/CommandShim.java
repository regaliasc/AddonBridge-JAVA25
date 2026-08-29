package fr.linesia.addonbridge.script;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class CommandShim {

    private CommandShim() {
    }

    public static Boolean tryExecute(CommandSender sender, String command) {
        String trimmed = command.trim();
        if (!trimmed.regionMatches(true, 0, "titleraw ", 0, "titleraw ".length())) {
            return null;
        }
        String rest = trimmed.substring("titleraw ".length()).trim();
        int firstSpace = rest.indexOf(' ');
        if (firstSpace < 0) {
            return Boolean.FALSE;
        }
        String target = rest.substring(0, firstSpace);
        String tail = rest.substring(firstSpace + 1).trim();

        int secondSpace = tail.indexOf(' ');
        String location = secondSpace < 0 ? tail : tail.substring(0, secondSpace);
        String payload = secondSpace < 0 ? "" : tail.substring(secondSpace + 1).trim();

        List<Player> players = resolve(sender, target);
        if (players.isEmpty()) {
            return Boolean.FALSE;
        }

        switch (location.toLowerCase(Locale.ROOT)) {
            case "clear" -> {
                players.forEach(Player::clearTitle);
                return Boolean.TRUE;
            }
            case "reset" -> {
                players.forEach(Player::resetTitleSettings);
                return Boolean.TRUE;
            }
            case "title", "subtitle", "actionbar" -> {
                String text = flatten(payload);
                if (text == null) {
                    return Boolean.FALSE;
                }
                for (Player player : players) {
                    switch (location.toLowerCase(Locale.ROOT)) {
                        case "title" -> player.sendTitle(text);
                        case "subtitle" -> player.setSubtitle(text);
                        default -> player.sendActionBar(text);
                    }
                }
                return Boolean.TRUE;
            }
            default -> {
                return Boolean.FALSE;
            }
        }
    }

    private static List<Player> resolve(CommandSender sender, String target) {
        List<Player> players = new ArrayList<>();
        Player self = sender instanceof Player player ? player : null;
        switch (target.toLowerCase(Locale.ROOT)) {
            case "@s", "@p" -> {
                if (self != null) {
                    players.add(self);
                }
            }
            case "@a", "@e" -> players.addAll(Server.getInstance().getOnlinePlayers().values());
            case "@r" -> {
                List<Player> online = new ArrayList<>(Server.getInstance().getOnlinePlayers().values());
                if (!online.isEmpty()) {
                    players.add(online.get((int) (Math.random() * online.size())));
                }
            }
            default -> {
                Player named = Server.getInstance().getPlayerExact(target);
                if (named != null) {
                    players.add(named);
                }
            }
        }
        return players;
    }

    private static String flatten(String payload) {
        int brace = payload.indexOf('{');
        if (brace < 0) {
            return payload.isEmpty() ? null : payload;
        }
        try {
            JsonElement parsed = com.google.gson.JsonParser.parseString(payload.substring(brace));
            if (!parsed.isJsonObject()) {
                return null;
            }
            JsonArray parts = Json.array(parsed.getAsJsonObject(), "rawtext");
            if (parts == null) {
                return null;
            }
            StringBuilder builder = new StringBuilder();
            for (JsonElement part : parts) {
                if (!part.isJsonObject()) {
                    continue;
                }
                JsonObject entry = part.getAsJsonObject();
                String text = Json.string(entry, "text", null);
                if (text != null) {
                    builder.append(text);
                    continue;
                }
                String translate = Json.string(entry, "translate", null);
                if (translate != null) {
                    builder.append(translate);
                }
            }
            return builder.toString();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
