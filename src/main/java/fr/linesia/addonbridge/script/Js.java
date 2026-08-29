package fr.linesia.addonbridge.script;

import org.graalvm.polyglot.Value;
import org.powernukkitx.math.Vector3;

public final class Js {

    private Js() {
    }

    public static Value arg(Value[] arguments, int index) {
        return arguments != null && index < arguments.length ? arguments[index] : null;
    }

    public static boolean present(Value value) {
        return value != null && !value.isNull();
    }

    public static String string(Value value, String fallback) {
        return present(value) ? value.toString() : fallback;
    }

    public static int integer(Value value, int fallback) {
        return present(value) && value.isNumber() ? value.asInt() : fallback;
    }

    public static double number(Value value, double fallback) {
        return present(value) && value.isNumber() ? value.asDouble() : fallback;
    }

    public static boolean bool(Value value, boolean fallback) {
        return present(value) && value.isBoolean() ? value.asBoolean() : fallback;
    }

    public static Vector3 vector(Value value) {
        if (!present(value) || !value.hasMembers()) {
            return null;
        }
        return new Vector3(
                member(value, "x"),
                member(value, "y"),
                member(value, "z"));
    }

    private static double member(Value value, String name) {
        Value member = value.getMember(name);
        return member != null && member.isNumber() ? member.asDouble() : 0;
    }

    public static JsObject location(Vector3 position) {
        return new JsObject() {
            {
                read("x", position::getX);
                read("y", position::getY);
                read("z", position::getZ);
            }
        };
    }
}
