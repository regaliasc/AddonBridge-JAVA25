package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsObject;
import fr.linesia.addonbridge.script.ScriptEvents;
import fr.linesia.addonbridge.script.ScriptRuntime;
import fr.linesia.addonbridge.script.ScriptScheduler;
import org.graalvm.polyglot.Value;

public final class JsSystem extends JsObject {

    public JsSystem(ScriptScheduler scheduler, ScriptEvents events) {
        read("currentTick", scheduler::currentTick);
        read("beforeEvents", events::systemBeforeEvents);
        read("afterEvents", events::systemAfterEvents);

        call("run", arguments -> {
            Value callback = Js.arg(arguments, 0);
            return callback != null && callback.canExecute() ? scheduler.run(callback) : 0;
        });
        call("runTimeout", arguments -> {
            Value callback = Js.arg(arguments, 0);
            int delay = Js.integer(Js.arg(arguments, 1), 1);
            return callback != null && callback.canExecute() ? scheduler.runTimeout(callback, delay) : 0;
        });
        call("runInterval", arguments -> {
            Value callback = Js.arg(arguments, 0);
            int period = Js.integer(Js.arg(arguments, 1), 1);
            return callback != null && callback.canExecute() ? scheduler.runInterval(callback, period) : 0;
        });
        call("runJob", arguments -> {
            Value generator = Js.arg(arguments, 0);
            return Js.present(generator) ? scheduler.runJob(generator) : 0;
        });
        action("clearRun", arguments -> scheduler.clear(Js.integer(Js.arg(arguments, 0), -1)));
        action("clearJob", arguments -> scheduler.clear(Js.integer(Js.arg(arguments, 0), -1)));
        call("waitTicks", arguments -> ScriptRuntime.waitTicks(Js.integer(Js.arg(arguments, 0), 1)));
        call("scriptEvent", arguments -> null);
    }
}
