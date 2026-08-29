package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsObject;
import org.graalvm.polyglot.Value;
import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.item.Item;

public final class JsContainer extends JsObject {

    public JsContainer(Inventory inventory) {
        read("size", inventory::getSize);
        read("emptySlotsCount", () -> {
            int empty = 0;
            for (int slot = 0; slot < inventory.getSize(); slot++) {
                Item item = inventory.getItem(slot);
                if (item == null || item.isNull()) {
                    empty++;
                }
            }
            return empty;
        });
        read("isValid", () -> Boolean.TRUE);

        call("getItem", arguments -> {
            int slot = Js.integer(Js.arg(arguments, 0), -1);
            if (slot < 0 || slot >= inventory.getSize()) {
                return null;
            }
            Item item = inventory.getItem(slot);
            return item == null || item.isNull() ? null : new JsItemStack(item);
        });
        call("setItem", arguments -> {
            int slot = Js.integer(Js.arg(arguments, 0), -1);
            if (slot < 0 || slot >= inventory.getSize()) {
                return Boolean.FALSE;
            }
            Item item = JsItemStack.itemOf(Js.arg(arguments, 1));
            return inventory.setItem(slot, item == null ? Item.AIR : item);
        });
        call("addItem", arguments -> {
            Item item = JsItemStack.itemOf(Js.arg(arguments, 0));
            if (item == null) {
                return null;
            }
            Item[] leftover = inventory.addItem(item);
            return leftover.length == 0 ? null : new JsItemStack(leftover[0]);
        });
        call("getSlot", arguments -> {
            int slot = Js.integer(Js.arg(arguments, 0), -1);
            return slot < 0 || slot >= inventory.getSize() ? null : new JsContainerSlot(inventory, slot);
        });
        action("clearAll", arguments -> inventory.clearAll());
        call("swapItems", arguments -> {
            int from = Js.integer(Js.arg(arguments, 0), -1);
            Value target = Js.arg(arguments, 1);
            int to = Js.integer(target, -1);
            if (from < 0 || to < 0 || from >= inventory.getSize() || to >= inventory.getSize()) {
                return Boolean.FALSE;
            }
            Item a = inventory.getItem(from);
            Item b = inventory.getItem(to);
            inventory.setItem(from, b);
            inventory.setItem(to, a);
            return Boolean.TRUE;
        });
        call("moveItem", arguments -> {
            int from = Js.integer(Js.arg(arguments, 0), -1);
            int to = Js.integer(Js.arg(arguments, 1), -1);
            if (from < 0 || to < 0 || from >= inventory.getSize() || to >= inventory.getSize()) {
                return Boolean.FALSE;
            }
            Item moved = inventory.getItem(from);
            inventory.setItem(to, moved);
            inventory.setItem(from, Item.AIR);
            return Boolean.TRUE;
        });
        call("transferItem", arguments -> null);
    }

    private static final class JsContainerSlot extends JsObject {
        private JsContainerSlot(Inventory inventory, int slot) {
            read("typeId", () -> {
                Item item = inventory.getItem(slot);
                return item == null || item.isNull() ? null : item.getId();
            });
            write("amount",
                    () -> {
                        Item item = inventory.getItem(slot);
                        return item == null ? 0 : item.getCount();
                    },
                    value -> {
                        Item item = inventory.getItem(slot);
                        if (item != null && !item.isNull()) {
                            item.setCount(Js.integer(value, item.getCount()));
                            inventory.setItem(slot, item);
                        }
                    });
            read("hasItem", () -> {
                Item item = inventory.getItem(slot);
                return item != null && !item.isNull();
            });
            call("getItem", arguments -> {
                Item item = inventory.getItem(slot);
                return item == null || item.isNull() ? null : new JsItemStack(item);
            });
            action("setItem", arguments -> {
                Item item = JsItemStack.itemOf(Js.arg(arguments, 0));
                inventory.setItem(slot, item == null ? Item.AIR : item);
            });
        }
    }
}
