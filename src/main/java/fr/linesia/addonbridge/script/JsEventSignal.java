package fr.linesia.addonbridge.script;

import fr.linesia.addonbridge.Log;
import org.graalvm.polyglot.Value;

import java.util.ArrayList;
import java.util.List;

public final class JsEventSignal extends JsObject {

    private final String name;
    private final List<Value> listeners = new ArrayList<>();
    private final Log log;

    public JsEventSignal(String name, Log log) {
        this.name = name;
        this.log = log;
        call("subscribe", arguments -> {
            Value callback = Js.arg(arguments, 0);
            if (callback != null && callback.canExecute()) {
                listeners.add(callback);
            }
            return callback;
        });
        action("unsubscribe", arguments -> {
            Value callback = Js.arg(arguments, 0);
            if (callback != null) {
                listeners.removeIf(listener -> listener.equals(callback));
            }
        });
    }

    public boolean hasListeners() {
        return !listeners.isEmpty();
    }

    public void emit(Object event) {
        if (listeners.isEmpty()) {
            return;
        }
        for (Value listener : new ArrayList<>(listeners)) {
            try {
                listener.executeVoid(event);
            } catch (ScriptAbort abort) {
                throw abort;
            } catch (Throwable e) {
                log.warn("Error in a listener for event " + name, e);
            }
        }
    }
}
