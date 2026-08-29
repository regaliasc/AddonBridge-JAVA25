package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.level.Level;
import org.powernukkitx.math.Vector3;

public final class JsSound {

    private JsSound() {
    }

    public static void play(Level level, Vector3 position, String id, Value options) {
        if (level == null || position == null || id == null || id.isBlank()) {
            return;
        }
        level.addSound(position, id, volume(options), pitch(options));
    }

    public static void playTo(Player player, Vector3 position, String id, Value options) {
        if (player == null || player.getLevel() == null || id == null || id.isBlank()) {
            return;
        }
        Vector3 target = position != null ? position : player.getPosition();
        player.getLevel().addSound(target, id, volume(options), pitch(options), player);
    }

    public static Vector3 location(Value options, Vector3 fallback) {
        if (!Js.present(options)) {
            return fallback;
        }
        Vector3 location = Js.vector(options.getMember("location"));
        return location != null ? location : fallback;
    }

    private static float volume(Value options) {
        return clamp(number(options, "volume", 1.0), 0f, 1f);
    }

    private static float pitch(Value options) {
        return clamp(number(options, "pitch", 1.0), 0f, 4f);
    }

    private static double number(Value options, String name, double fallback) {
        if (!Js.present(options)) {
            return fallback;
        }
        Value member = options.getMember(name);
        return member != null && member.isNumber() ? member.asDouble() : fallback;
    }

    private static float clamp(double value, float min, float max) {
        return (float) Math.max(min, Math.min(max, value));
    }
}
