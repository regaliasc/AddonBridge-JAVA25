package fr.linesia.addonbridge.script;

import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyExecutable;
import org.graalvm.polyglot.proxy.ProxyObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public abstract class JsObject implements ProxyObject {

    private static final java.util.Set<String> MISSING =
            java.util.Collections.synchronizedSet(new java.util.LinkedHashSet<>());

    private final Map<String, Supplier<Object>> getters = new LinkedHashMap<>();
    private final Map<String, Consumer<Value>> setters = new LinkedHashMap<>();
    private final Map<String, Object> extras = new LinkedHashMap<>();

    public static JsObject empty() {
        return new JsObject() {
        };
    }

    protected void read(String name, Supplier<Object> getter) {
        getters.put(name, getter);
    }

    protected void write(String name, Supplier<Object> getter, Consumer<Value> setter) {
        getters.put(name, getter);
        setters.put(name, setter);
    }

    protected void call(String name, Function<Value[], Object> body) {
        getters.put(name, () -> (ProxyExecutable) arguments -> {
            try {
                return body.apply(arguments);
            } catch (ScriptAbort abort) {
                throw abort;
            } catch (RuntimeException e) {
                throw new IllegalStateException(name + ": " + e.getMessage(), e);
            }
        });
    }

    protected void action(String name, Consumer<Value[]> body) {
        call(name, arguments -> {
            body.accept(arguments);
            return null;
        });
    }

    @Override
    public Object getMember(String key) {
        Supplier<Object> getter = getters.get(key);
        if (getter != null) {
            return getter.get();
        }
        Object extra = extras.get(key);
        if (extra == null && !extras.containsKey(key) && !isInternal(key)) {
            MISSING.add(getClass().getSimpleName() + "." + key);
        }
        return extra;
    }

    private static boolean isInternal(String key) {
        return key.startsWith("__") || key.startsWith("Symbol")
                || "then".equals(key) || "constructor".equals(key)
                || "toJSON".equals(key) || "valueOf".equals(key) || "toString".equals(key);
    }

    public static java.util.List<String> missingMembers() {
        synchronized (MISSING) {
            return new java.util.ArrayList<>(MISSING);
        }
    }

    public static void clearMissingMembers() {
        MISSING.clear();
    }

    @Override
    public Object getMemberKeys() {
        List<String> keys = new ArrayList<>(getters.keySet());
        keys.addAll(extras.keySet());
        return JsArray.of(keys);
    }

    @Override
    public boolean hasMember(String key) {
        return getters.containsKey(key) || extras.containsKey(key);
    }

    @Override
    public void putMember(String key, Value value) {
        Consumer<Value> setter = setters.get(key);
        if (setter != null) {
            setter.accept(value);
            return;
        }
        if (getters.containsKey(key)) {
            return;
        }
        extras.put(key, value.isHostObject() ? value.asHostObject() : value);
    }

    @Override
    public boolean removeMember(String key) {
        return extras.remove(key) != null;
    }
}
