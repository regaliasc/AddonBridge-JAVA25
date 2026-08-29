package fr.linesia.addonbridge.script;

import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.script.api.JsBlockPermutation;
import fr.linesia.addonbridge.script.api.JsItemStack;
import fr.linesia.addonbridge.script.api.JsPlayer;
import fr.linesia.addonbridge.script.api.JsSystem;
import fr.linesia.addonbridge.script.api.JsWorld;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Value;
import org.graalvm.polyglot.proxy.ProxyInstantiable;
import org.graalvm.polyglot.proxy.ProxyObject;
import org.powernukkitx.Player;
import org.powernukkitx.block.Block;
import org.powernukkitx.form.window.CustomForm;
import org.powernukkitx.form.window.ModalForm;
import org.powernukkitx.form.window.SimpleForm;
import org.powernukkitx.item.Item;

import java.util.ArrayList;
import java.util.List;

public final class ScriptBridge extends JsObject {

    private static final String HELPERS = """
            ({
              resolved: (value) => Promise.resolve(value),
              deferred: () => {
                let resolve;
                const promise = new Promise((accept) => { resolve = accept; });
                return { promise, resolve };
              }
            })
            """;

    private final Value helpers;
    private final ScriptScheduler scheduler;
    private final Log log;

    ScriptBridge(Context context, ScriptScheduler scheduler, ScriptEvents events, Log log) {
        this.scheduler = scheduler;
        this.log = log;
        this.helpers = context.eval("js", HELPERS);

        read("world", () -> new JsWorld(events));
        read("system", () -> new JsSystem(scheduler, events));
        read("ItemStack", ItemStackClass::new);
        read("BlockPermutation", BlockPermutationClass::new);
        read("BlockVolume", BlockVolumeClass::new);
        read("ItemComponentTypes", () -> constants("cooldown", "durability", "enchantable", "food"));
        read("EntityComponentTypes", () -> constants("equippable", "health", "inventory",
                "movement", "is_baby", "type_family", "projectile", "rideable", "tameable"));
        read("BlockComponentTypes", () -> constants("inventory", "piston", "record_player", "sign"));

        call("showActionForm", arguments -> showActionForm(arguments));
        call("showMessageForm", arguments -> showMessageForm(arguments));
        call("showModalForm", arguments -> showModalForm(arguments));
    }

    Value resolvePromise(Object value) {
        return helpers.getMember("resolved").execute(value);
    }

    Value waitTicks(int ticks) {
        Value deferred = helpers.getMember("deferred").execute();
        Value resolve = deferred.getMember("resolve");
        scheduler.runTimeout(resolve, Math.max(1, ticks));
        return deferred.getMember("promise");
    }

    private static ProxyObject constants(String... names) {
        JsObject object = new JsObject() {
        };
        for (String name : names) {
            String qualified = "minecraft:" + name;
            object.putMember(camel(name), Value.asValue(qualified));
        }
        return object;
    }

    private static String camel(String snake) {
        StringBuilder builder = new StringBuilder();
        boolean upper = false;
        for (char c : snake.toCharArray()) {
            if (c == '_') {
                upper = true;
                continue;
            }
            builder.append(upper ? Character.toUpperCase(c) : c);
            upper = false;
        }
        return builder.toString();
    }

    private Object showActionForm(Value[] arguments) {
        Player player = playerOf(Js.arg(arguments, 0));
        Value deferred = helpers.getMember("deferred").execute();
        Value resolve = deferred.getMember("resolve");
        if (player == null) {
            resolve.execute(cancelled("PlayerQuit"));
            return deferred.getMember("promise");
        }
        String title = Js.string(Js.arg(arguments, 1), "");
        String body = Js.string(Js.arg(arguments, 2), "");
        Value buttons = Js.arg(arguments, 3);

        SimpleForm form = new SimpleForm(title, body);
        int count = 0;
        if (Js.present(buttons) && buttons.hasArrayElements()) {
            for (long i = 0; i < buttons.getArraySize(); i++) {
                Value button = buttons.getArrayElement(i);
                Value text = button.getMember("text");
                form.addButton(text == null ? "" : text.toString());
                count++;
            }
        }
        int total = count;
        form.onSubmit((responder, response) -> {
            int selection = response.buttonId();
            resolve.execute(selected(selection >= 0 && selection < total ? selection : 0));
        });
        form.onClose(responder -> resolve.execute(cancelled("UserClosed")));
        form.send(player);
        return deferred.getMember("promise");
    }

    private Object showMessageForm(Value[] arguments) {
        Player player = playerOf(Js.arg(arguments, 0));
        Value deferred = helpers.getMember("deferred").execute();
        Value resolve = deferred.getMember("resolve");
        if (player == null) {
            resolve.execute(cancelled("PlayerQuit"));
            return deferred.getMember("promise");
        }
        ModalForm form = new ModalForm(Js.string(Js.arg(arguments, 1), ""), Js.string(Js.arg(arguments, 2), ""));
        form.text(Js.string(Js.arg(arguments, 3), "OK"), Js.string(Js.arg(arguments, 4), "Cancel"));
        form.onYes(responder -> resolve.execute(selected(0)));
        form.onNo(responder -> resolve.execute(selected(1)));
        form.onClose(responder -> resolve.execute(cancelled("UserClosed")));
        form.send(player);
        return deferred.getMember("promise");
    }

    private Object showModalForm(Value[] arguments) {
        Player player = playerOf(Js.arg(arguments, 0));
        Value deferred = helpers.getMember("deferred").execute();
        Value resolve = deferred.getMember("resolve");
        if (player == null) {
            resolve.execute(cancelled("PlayerQuit"));
            return deferred.getMember("promise");
        }
        CustomForm form = new CustomForm(Js.string(Js.arg(arguments, 1), ""));
        Value controls = Js.arg(arguments, 2);
        List<String> kinds = new ArrayList<>();
        if (Js.present(controls) && controls.hasArrayElements()) {
            for (long i = 0; i < controls.getArraySize(); i++) {
                Value control = controls.getArrayElement(i);
                String kind = member(control, "kind", "label");
                String label = member(control, "label", "");
                kinds.add(kind);
                switch (kind) {
                    case "input" -> form.addInput(label, member(control, "placeholder", ""),
                            member(control, "value", ""));
                    case "dropdown" -> {
                        List<String> options = new ArrayList<>();
                        Value raw = control.getMember("options");
                        if (raw != null && raw.hasArrayElements()) {
                            for (long j = 0; j < raw.getArraySize(); j++) {
                                options.add(raw.getArrayElement(j).toString());
                            }
                        }
                        form.addDropdown(label, options, numberMember(control, "value", 0).intValue());
                    }
                    case "slider" -> form.addSlider(label,
                            numberMember(control, "min", 0).floatValue(),
                            numberMember(control, "max", 10).floatValue(),
                            numberMember(control, "step", 1).intValue(),
                            numberMember(control, "value", 0).floatValue());
                    case "toggle" -> form.addToggle(label, booleanMember(control, "value"));
                    default -> form.addLabel(label);
                }
            }
        }
        form.onSubmit((responder, response) -> {
            List<Object> values = new ArrayList<>();
            for (int i = 0; i < kinds.size(); i++) {
                switch (kinds.get(i)) {
                    case "input" -> values.add(response.getInputResponse(i));
                    case "dropdown" -> values.add(response.getDropdownResponse(i) == null
                            ? 0 : response.getDropdownResponse(i).elementId());
                    case "slider" -> values.add((double) response.getSliderResponse(i));
                    case "toggle" -> values.add(response.getToggleResponse(i));
                    default -> values.add(null);
                }
            }
            resolve.execute(formValues(values));
        });
        form.onClose(responder -> resolve.execute(cancelled("UserClosed")));
        form.send(player);
        return deferred.getMember("promise");
    }

    private static String member(Value object, String name, String fallback) {
        Value value = object == null ? null : object.getMember(name);
        return value == null || value.isNull() ? fallback : value.toString();
    }

    private static Double numberMember(Value object, String name, double fallback) {
        Value value = object == null ? null : object.getMember(name);
        return value != null && value.isNumber() ? value.asDouble() : fallback;
    }

    private static boolean booleanMember(Value object, String name) {
        Value value = object == null ? null : object.getMember(name);
        return value != null && value.isBoolean() && value.asBoolean();
    }

    private static Player playerOf(Value value) {
        if (!Js.present(value) || !value.isProxyObject()) {
            return null;
        }
        Object proxy = value.asProxyObject();
        return proxy instanceof JsPlayer wrapped ? wrapped.player() : null;
    }

    private static JsObject cancelled(String reason) {
        return new JsObject() {
            {
                read("canceled", () -> Boolean.TRUE);
                read("cancelationReason", () -> reason);
                read("selection", () -> null);
                read("formValues", () -> null);
            }
        };
    }

    private static JsObject selected(int selection) {
        return new JsObject() {
            {
                read("canceled", () -> Boolean.FALSE);
                read("cancelationReason", () -> null);
                read("selection", () -> selection);
                read("formValues", () -> null);
            }
        };
    }

    private static JsObject formValues(List<Object> values) {
        return new JsObject() {
            {
                read("canceled", () -> Boolean.FALSE);
                read("cancelationReason", () -> null);
                read("selection", () -> null);
                read("formValues", () -> JsArray.of(values));
            }
        };
    }

    private static final class ItemStackClass extends JsObject implements ProxyInstantiable {
        @Override
        public Object newInstance(Value... arguments) {
            String typeId = Js.string(Js.arg(arguments, 0), "minecraft:air");
            int amount = Js.integer(Js.arg(arguments, 1), 1);
            Item item = Item.get(typeId, 0, Math.max(1, amount));
            return new JsItemStack(item == null ? Item.AIR : item);
        }
    }

    private static final class BlockPermutationClass extends JsObject implements ProxyInstantiable {
        private BlockPermutationClass() {
            call("resolve", arguments -> {
                String typeId = Js.string(Js.arg(arguments, 0), null);
                if (typeId == null) {
                    return null;
                }
                Block block = Block.get(typeId);
                if (block == null) {
                    return null;
                }
                Value states = Js.arg(arguments, 1);
                JsBlockPermutation permutation = new JsBlockPermutation(block);
                if (Js.present(states) && states.hasMembers()) {
                    Value withState = Value.asValue(permutation).getMember("withState");
                    Object current = permutation;
                    for (String key : states.getMemberKeys()) {
                        Value applied = Value.asValue(current).getMember("withState")
                                .execute(key, states.getMember(key));
                        current = applied.asProxyObject();
                    }
                    return current;
                }
                return permutation;
            });
        }

        @Override
        public Object newInstance(Value... arguments) {
            throw new UnsupportedOperationException("BlockPermutation is not constructible");
        }
    }

    private static final class BlockVolumeClass extends JsObject implements ProxyInstantiable {
        @Override
        public Object newInstance(Value... arguments) {
            Value from = Js.arg(arguments, 0);
            Value to = Js.arg(arguments, 1);
            return new JsObject() {
                {
                    read("from", () -> from);
                    read("to", () -> to);
                }
            };
        }
    }
}
