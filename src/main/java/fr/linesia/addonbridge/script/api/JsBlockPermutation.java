package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsObject;
import org.graalvm.polyglot.Value;
import org.powernukkitx.block.Block;
import org.powernukkitx.block.property.type.BlockPropertyType;

import java.util.LinkedHashMap;
import java.util.Map;

public final class JsBlockPermutation extends JsObject {

    private final Block block;

    public JsBlockPermutation(Block block) {
        this.block = block;
        read("type", () -> new JsObject() {
            {
                read("id", block::getId);
            }
        });
        call("getState", arguments -> {
            String name = Js.string(Js.arg(arguments, 0), null);
            return name == null ? null : stateValue(block, name);
        });
        call("getAllStates", arguments -> {
            JsObject states = new JsObject() {
            };
            Map<String, Object> values = allStates(block);
            for (Map.Entry<String, Object> entry : values.entrySet()) {
                states.putMember(entry.getKey(), Value.asValue(entry.getValue()));
            }
            return states;
        });
        call("withState", arguments -> {
            String name = Js.string(Js.arg(arguments, 0), null);
            Value value = Js.arg(arguments, 1);
            Block copy = block.clone();
            if (name != null && Js.present(value)) {
                applyState(copy, name, value);
            }
            return new JsBlockPermutation(copy);
        });
        call("matches", arguments -> {
            String typeId = Js.string(Js.arg(arguments, 0), null);
            return typeId != null && typeId.equals(block.getId());
        });
        call("clone", arguments -> new JsBlockPermutation(block.clone()));
        call("getItemStack", arguments -> {
            org.powernukkitx.item.Item item = block.toItem();
            int count = Js.integer(Js.arg(arguments, 0), 1);
            item.setCount(Math.max(1, count));
            return new JsItemStack(item);
        });
        call("getTags", arguments -> fr.linesia.addonbridge.script.JsArray.empty());
        call("hasTag", arguments -> Boolean.FALSE);
    }

    public Block block() {
        return block;
    }

    public static JsBlockPermutation unwrap(Value value) {
        if (Js.present(value) && value.isProxyObject()
                && value.asProxyObject() instanceof JsBlockPermutation permutation) {
            return permutation;
        }
        return null;
    }

    private static Object stateValue(Block block, String name) {
        try {
            Object value = block.getPropertyValue(name);
            return normalize(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Map<String, Object> allStates(Block block) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (BlockPropertyType.BlockPropertyValue<?, ?, ?> value : block.getPropertyValues()) {
            values.put(value.getPropertyType().getName(), normalize(value.getSerializedValue()));
        }
        return values;
    }

    private static Object normalize(Object value) {
        if (value instanceof Enum<?> constant) {
            return constant.name().toLowerCase(java.util.Locale.ENGLISH);
        }
        return value;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void applyState(Block block, String name, Value value) {
        for (BlockPropertyType<?> type : block.getProperties().getPropertyTypeSet()) {
            if (!type.getName().equals(name)) {
                continue;
            }
            Object raw;
            if (value.isBoolean()) {
                raw = value.asBoolean();
            } else if (value.isNumber()) {
                raw = value.asInt();
            } else {
                raw = value.asString();
            }
            try {
                block.setPropertyValue(((BlockPropertyType) type).tryCreateValue(raw));
            } catch (RuntimeException ignored) {
            }
            return;
        }
    }
}
