package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsObject;
import fr.linesia.addonbridge.script.ScriptRuntime;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.cloudburstmc.protocol.bedrock.packet.SetTitlePacket;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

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
            Value options = Js.arg(arguments, 1);
            JsSound.playTo(player, JsSound.location(options, player.getPosition()),
                    Js.string(Js.arg(arguments, 0), null), options);
        });
        action("playMusic", arguments -> {
            String track = Js.string(Js.arg(arguments, 0), null);
            if (track != null) {
                player.getLevel().playMusic(track);
            }
        });
        action("stopMusic", arguments -> player.getLevel().stopMusic());
        action("queueMusic", arguments -> {
            String track = Js.string(Js.arg(arguments, 0), null);
            if (track != null) {
                player.getLevel().playMusic(track);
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
                    int fadeIn = STEADY_FADE_IN;
                    int stay = STEADY_STAY;
                    int fadeOut = STEADY_FADE_OUT;
                    if (Js.present(options)) {
                        Value sub = options.getMember("subtitle");
                        if (sub != null && !sub.isNull()) {
                            subtitle = text(sub);
                        }
                        fadeIn = ticks(options, "fadeInDuration", fadeIn);
                        stay = ticks(options, "stayDuration", stay);
                        fadeOut = ticks(options, "fadeOutDuration", fadeOut);
                    }
                    applyTitleTimes(player, fadeIn, stay, fadeOut);
                    if (subtitle != null && !subtitle.isEmpty()) {
                        player.setSubtitle(subtitle);
                    }
                    sendTitleText(player, text(Js.arg(arguments, 0)));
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

    private static final int STEADY_FADE_IN = 0;
    private static final int STEADY_STAY = 60;
    private static final int STEADY_FADE_OUT = 0;
    private static final long TIMES_REASSERT_MILLIS = 2000L;
    private static final Map<UUID, int[]> TITLE_TIMES = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> TITLE_TIMES_SENT = new ConcurrentHashMap<>();

    private static void applyTitleTimes(Player player, int fadeIn, int stay, int fadeOut) {
        int[] wanted = {fadeIn, stay, fadeOut};
        UUID id = player.getUniqueId();
        int[] current = TITLE_TIMES.get(id);
        Long sentAt = TITLE_TIMES_SENT.get(id);
        long now = System.currentTimeMillis();
        boolean stale = sentAt == null || now - sentAt > TIMES_REASSERT_MILLIS;
        if (!stale && current != null && Arrays.equals(current, wanted)) {
            return;
        }
        TITLE_TIMES.put(id, wanted);
        TITLE_TIMES_SENT.put(id, now);
        player.setTitleAnimationTimes(fadeIn, stay, fadeOut);
    }

    private static void sendTitleText(Player player, String title) {
        SetTitlePacket packet = new SetTitlePacket();
        packet.setTitleType(SetTitlePacket.TitleType.TITLE);
        packet.setTitleText(title == null || title.isEmpty() ? " " : title);
        packet.setFadeInTime(-1);
        packet.setStayTime(-1);
        packet.setFadeOutTime(-1);
        packet.setXuid("");
        packet.setPlatformOnlineId("");
        packet.setFilteredTitleMessage("");
        player.sendPacket(packet);
    }

    public static void forget(Player player) {
        TITLE_TIMES.remove(player.getUniqueId());
        TITLE_TIMES_SENT.remove(player.getUniqueId());
    }

    private static int ticks(Value options, String name, int fallback) {
        Value member = options.getMember(name);
        if (member == null || !member.isNumber()) {
            return fallback;
        }
        return Math.max(0, member.asInt());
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
