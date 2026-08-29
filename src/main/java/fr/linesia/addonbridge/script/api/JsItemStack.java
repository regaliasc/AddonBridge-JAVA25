package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsArray;
import fr.linesia.addonbridge.script.JsObject;
import org.graalvm.polyglot.Value;
import org.powernukkitx.item.Item;

import java.util.ArrayList;
import java.util.List;

public final class JsItemStack extends JsObject {

    private final Item item;

    public JsItemStack(Item item) {
        this.item = item;
        read("typeId", item::getId);
        read("type", () -> new JsObject() {
            {
                read("id", item::getId);
            }
        });
        write("amount", item::getCount, value -> item.setCount(Js.integer(value, item.getCount())));
        write("nameTag",
                () -> item.hasCustomName() ? item.getCustomName() : null,
                value -> {
                    if (Js.present(value)) {
                        item.setCustomName(value.asString());
                    } else {
                        item.clearCustomName();
                    }
                });
        read("maxAmount", item::getMaxStackSize);
        read("isStackable", () -> item.getMaxStackSize() > 1);
        write("keepOnDeath", () -> Boolean.FALSE, value -> {
        });
        write("lockMode", () -> "none", value -> {
        });

        call("getLore", arguments -> JsArray.of(List.of(item.getLore())));
        action("setLore", arguments -> {
            Value lore = Js.arg(arguments, 0);
            List<String> lines = new ArrayList<>();
            if (Js.present(lore) && lore.hasArrayElements()) {
                for (long i = 0; i < lore.getArraySize(); i++) {
                    lines.add(lore.getArrayElement(i).toString());
                }
            }
            item.setLore(lines.toArray(new String[0]));
        });
        call("clone", arguments -> new JsItemStack(item.clone()));
        call("isStackableWith", arguments -> {
            JsItemStack other = unwrap(Js.arg(arguments, 0));
            return other != null && item.equals(other.item, true, false);
        });
        call("getTags", arguments -> JsArray.of(List.of()));
        call("hasTag", arguments -> Boolean.FALSE);
        call("getComponent", arguments -> JsComponents.item(item, Js.string(Js.arg(arguments, 0), "")));
        call("hasComponent", arguments -> JsComponents.item(item, Js.string(Js.arg(arguments, 0), "")) != null);
        call("getComponents", arguments -> JsArray.of(List.of()));
        call("getDynamicProperty", arguments -> null);
        action("setDynamicProperty", arguments -> {
        });
        call("getCanDestroy", arguments -> JsArray.empty());
        call("getCanPlaceOn", arguments -> JsArray.empty());
    }

    public Item item() {
        return item;
    }

    public static JsItemStack unwrap(Value value) {
        if (!Js.present(value)) {
            return null;
        }
        if (value.isProxyObject()) {
            Object proxy = value.asProxyObject();
            if (proxy instanceof JsItemStack stack) {
                return stack;
            }
        }
        return null;
    }

    public static Item itemOf(Value value) {
        JsItemStack stack = unwrap(value);
        return stack == null ? null : stack.item;
    }
}
