package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsObject;
import fr.linesia.addonbridge.script.ScriptRuntime;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.level.Sound;

import java.util.Locale;

public final class JsPlayer extends JsEntity {

    public JsPlayer(Player player) {
        super(player);

        read("name", player::getName);
        read("isOp", player::isOp);
        read("isEmoting", () -> Boolean.FALSE);
        read("isFlying", player::isFlying);
        read("isGliding", () -> Boolean.FALSE);
        read("isJumping", () -> Boolean.FALSE);
        read("level", player::getExperienceLevel);
        read("totalXpNeededForNextLevel", () -> 100);
        read("xpEarnedAtCurrentLevel", player::getExperience);
        write("selectedSlotIndex",
                () -> player.getInventory().getHeldItemIndex(),
                value -> player.getInventory().setHeldItemIndex(Js.integer(value, 0)));

        action("sendMessage", arguments -> player.sendMessage(text(Js.arg(arguments, 0))));
        call("getGameMode", arguments -> gameModeName(player.getGamemode()));
        action("setGameMode", arguments -> {
            Integer mode = gameModeId(Js.string(Js.arg(arguments, 0), null));
            if (mode != null) {
                player.setGamemode(mode);
            }
        });
        action("playSound", arguments -> {
            String id = Js.string(Js.arg(arguments, 0), null);
            if (id == null) {
                return;
            }
            try {
                player.getLevel().addSound(player.getPosition(),
                        Sound.valueOf(id.replace('.', '_').toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                ScriptRuntime.dispatch(player, "playsound " + id + " @s");
            }
        });
        action("addExperience", arguments -> player.addExperience(Js.integer(Js.arg(arguments, 0), 0)));
        action("addLevels", arguments -> player.setExperience(player.getExperience(),
                player.getExperienceLevel() + Js.integer(Js.arg(arguments, 0), 0)));
        action("resetLevel", arguments -> player.setExperience(0, 0));
        action("kick", arguments -> player.kick(Js.string(Js.arg(arguments, 0), "")));
        call("getSpawnPoint", arguments -> Js.location(player.getSpawn().left()));

        read("onScreenDisplay", () -> new JsObject() {
            {
                action("setActionBar", arguments -> player.sendActionBar(text(Js.arg(arguments, 0))));
                action("setTitle", arguments -> {
                    Value options = Js.arg(arguments, 1);
                    String subtitle = null;
                    if (Js.present(options)) {
                        Value sub = options.getMember("subtitle");
                        subtitle = sub == null || sub.isNull() ? null : sub.toString();
                    }
                    player.sendTitle(text(Js.arg(arguments, 0)), subtitle == null ? "" : subtitle);
                });
                action("updateSubtitle", arguments -> player.setSubtitle(text(Js.arg(arguments, 0))));
                call("isForcedHidden", arguments -> Boolean.FALSE);
            }
        });

        read("camera", () -> new JsObject() {
            {
                action("fade", arguments -> {
                });
                action("setCamera", arguments -> {
                });
                action("clear", arguments -> {
                });
            }
        });
    }

    public Player player() {
        return (Player) entity;
    }

    @Override
    protected String dynamicKey() {
        return "player:" + ((Player) entity).getUniqueId();
    }

    static String text(Value value) {
        if (!Js.present(value)) {
            return "";
        }
        if (value.hasMembers() && value.hasMember("rawtext")) {
            Value raw = value.getMember("rawtext");
            StringBuilder builder = new StringBuilder();
            if (raw != null && raw.hasArrayElements()) {
                for (long i = 0; i < raw.getArraySize(); i++) {
                    Value part = raw.getArrayElement(i);
                    Value textPart = part.getMember("text");
                    if (textPart != null && !textPart.isNull()) {
                        builder.append(textPart.toString());
                    }
                }
            }
            return builder.toString();
        }
        if (value.hasArrayElements()) {
            StringBuilder builder = new StringBuilder();
            for (long i = 0; i < value.getArraySize(); i++) {
                builder.append(value.getArrayElement(i).toString());
            }
            return builder.toString();
        }
        return value.toString();
    }

    private static String gameModeName(int gamemode) {
        return switch (gamemode) {
            case Player.SURVIVAL -> "survival";
            case Player.CREATIVE -> "creative";
            case Player.ADVENTURE -> "adventure";
            case Player.SPECTATOR -> "spectator";
            default -> "survival";
        };
    }

    private static Integer gameModeId(String name) {
        if (name == null) {
            return null;
        }
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "survival", "s", "0" -> Player.SURVIVAL;
            case "creative", "c", "1" -> Player.CREATIVE;
            case "adventure", "a", "2" -> Player.ADVENTURE;
            case "spectator", "spc", "3" -> Player.SPECTATOR;
            default -> null;
        };
    }
}
