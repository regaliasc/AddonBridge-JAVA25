package fr.linesia.addonbridge.script;

import fr.linesia.addonbridge.Log;
import org.graalvm.polyglot.proxy.ProxyObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JsEventBus implements ProxyObject {

    private final Map<String, JsEventSignal> signals = new LinkedHashMap<>();
    private final Log log;

    public JsEventBus(Log log) {
        this.log = log;
    }

    public JsEventSignal signal(String name) {
        return signals.computeIfAbsent(name, key -> new JsEventSignal(key, log));
    }

    public void emit(String name, Object event) {
        JsEventSignal signal = signals.get(name);
        if (signal != null) {
            signal.emit(event);
        }
    }

    public boolean listening(String name) {
        JsEventSignal signal = signals.get(name);
        return signal != null && signal.hasListeners();
    }

    @Override
    public Object getMember(String key) {
        return signal(key);
    }

    @Override
    public Object getMemberKeys() {
        return JsArray.of(new ArrayList<>(signals.keySet()));
    }

    @Override
    public boolean hasMember(String key) {
        return true;
    }

    @Override
    public void putMember(String key, org.graalvm.polyglot.Value value) {
    }

    public List<String> names() {
        return new ArrayList<>(signals.keySet());
    }
}
