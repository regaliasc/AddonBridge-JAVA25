package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsArray;
import fr.linesia.addonbridge.script.JsObject;
import fr.linesia.addonbridge.script.ScriptEvents;
import fr.linesia.addonbridge.script.ScriptRuntime;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.level.Level;

import java.util.ArrayList;
import java.util.List;

public final class JsWorld extends JsObject {

    public JsWorld(ScriptEvents events) {
        read("beforeEvents", events::beforeEvents);
        read("afterEvents", events::afterEvents);

        call("getDimension", arguments -> {
            Level level = JsDimension.levelOf(Js.string(Js.arg(arguments, 0), "overworld"));
            return level == null ? null : new JsDimension(level);
        });
        call("getAllPlayers", arguments -> JsArray.of(
                JsEntity.wrapAll(new ArrayList<>(Server.getInstance().getOnlinePlayers().values()))));
        call("getPlayers", arguments -> JsArray.of(
                JsEntity.wrapAll(new ArrayList<>(Server.getInstance().getOnlinePlayers().values()))));
        call("getEntity", arguments -> {
            String id = Js.string(Js.arg(arguments, 0), null);
            if (id == null) {
                return null;
            }
            try {
                long entityId = Long.parseLong(id);
                for (Level level : Server.getInstance().getLevels().values()) {
                    org.powernukkitx.entity.Entity found = level.getEntity(entityId);
                    if (found != null) {
                        return JsEntity.of(found);
                    }
                }
                return null;
            } catch (NumberFormatException e) {
                return null;
            }
        });
        action("sendMessage", arguments -> Server.getInstance().broadcastMessage(
                JsPlayer.text(Js.arg(arguments, 0))));

        call("getAbsoluteTime", arguments -> (int) defaultTime());
        action("setAbsoluteTime", arguments -> {
        });
        call("getTimeOfDay", arguments -> (int) (defaultTime() % 24000));
        action("setTimeOfDay", arguments -> {
            Level level = Server.getInstance().getDefaultLevel();
            if (level != null) {
                level.setTime(Js.integer(Js.arg(arguments, 0), 0));
            }
        });
        call("getDay", arguments -> (int) (defaultTime() / 24000));
        call("getMoonPhase", arguments -> 0);
        call("getDefaultSpawnLocation", arguments -> {
            Level level = Server.getInstance().getDefaultLevel();
            return level == null ? null : Js.location(level.getSpawnLocation());
        });
        action("setDefaultSpawnLocation", arguments -> {
        });
        action("playSound", arguments -> {
            Vector3 position = Js.vector(Js.arg(arguments, 1));
            String id = Js.string(Js.arg(arguments, 0), null);
            Value options = Js.arg(arguments, 2);
            if (position != null) {
                JsSound.play(Server.getInstance().getDefaultLevel(), position, id, options);
                return;
            }
            for (Player player : Server.getInstance().getOnlinePlayers().values()) {
                JsSound.playTo(player, player.getPosition(), id, options);
            }
        });
        action("playMusic", arguments -> {
            String track = Js.string(Js.arg(arguments, 0), null);
            Level level = Server.getInstance().getDefaultLevel();
            if (track != null && level != null) {
                level.playMusic(track);
            }
        });
        action("stopMusic", arguments -> {
            Level level = Server.getInstance().getDefaultLevel();
            if (level != null) {
                level.stopMusic();
            }
        });

        call("getDynamicProperty", arguments ->
                ScriptRuntime.dynamicProperty("world", Js.string(Js.arg(arguments, 0), "")));
        action("setDynamicProperty", arguments -> ScriptRuntime.setDynamicProperty(
                "world", Js.string(Js.arg(arguments, 0), ""), Js.arg(arguments, 1)));
        call("getDynamicPropertyIds", arguments ->
                JsArray.of(ScriptRuntime.dynamicPropertyIds("world")));
        action("clearDynamicProperties", arguments -> ScriptRuntime.clearDynamicProperties("world"));
        call("getDynamicPropertyTotalByteCount", arguments -> 0);

        read("scoreboard", () -> new JsObject() {
            {
                call("getObjectives", arguments -> JsArray.empty());
                call("getObjective", arguments -> null);
                call("addObjective", arguments -> null);
                call("removeObjective", arguments -> Boolean.FALSE);
                call("getParticipants", arguments -> JsArray.empty());
            }
        });

        read("gameRules", () -> new JsObject() {
        });

        call("structureManager", arguments -> null);
    }

    private static long defaultTime() {
        Level level = Server.getInstance().getDefaultLevel();
        return level == null ? 0L : level.getTime();
    }

    public static List<Object> onlinePlayers() {
        return JsEntity.wrapAll(new ArrayList<>(Server.getInstance().getOnlinePlayers().values()));
    }
}
