package fr.linesia.addonbridge.script;

import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyArray;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class JsArray implements ProxyArray {

    private final List<Object> values;

    private JsArray(List<Object> values) {
        this.values = values;
    }

    public static JsArray of(Collection<?> source) {
        return new JsArray(new ArrayList<>(source));
    }

    public static JsArray empty() {
        return new JsArray(new ArrayList<>());
    }

    @Override
    public Object get(long index) {
        return index < 0 || index >= values.size() ? null : values.get((int) index);
    }

    @Override
    public void set(long index, Value value) {
        while (values.size() <= index) {
            values.add(null);
        }
        values.set((int) index, value);
    }

    @Override
    public long getSize() {
        return values.size();
    }
}
