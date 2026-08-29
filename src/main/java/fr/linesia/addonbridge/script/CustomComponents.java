package fr.linesia.addonbridge.script;

import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.script.api.JsBlock;
import fr.linesia.addonbridge.script.api.JsEntity;
import fr.linesia.addonbridge.script.api.JsItemStack;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.block.Block;
import org.powernukkitx.item.Item;

import java.util.LinkedHashMap;
import java.util.Map;

public final class CustomComponents {

    private final Map<String, Value> blockComponents = new LinkedHashMap<>();
    private final Map<String, Value> itemComponents = new LinkedHashMap<>();
    private final Log log;
    private boolean frozen;

    public CustomComponents(Log log) {
        this.log = log;
    }

    public JsObject blockRegistry() {
        return new JsObject() {
            {
                action("registerCustomComponent", arguments -> register(blockComponents, arguments));
            }
        };
    }

    public JsObject itemRegistry() {
        return new JsObject() {
            {
                action("registerCustomComponent", arguments -> register(itemComponents, arguments));
            }
        };
    }

    private void register(Map<String, Value> target, Value[] arguments) {
        String name = Js.string(Js.arg(arguments, 0), null);
        Value handler = Js.arg(arguments, 1);
        if (name == null || !Js.present(handler)) {
            return;
        }
        if (frozen) {
            log.warn("Custom component declared too late, skipped: " + name);
            return;
        }
        target.put(name, handler);
        log.detail("  custom component: " + name);
    }

    public void freeze() {
        frozen = true;
    }

    public int blockCount() {
        return blockComponents.size();
    }

    public int itemCount() {
        return itemComponents.size();
    }

    public boolean hasBlockComponents() {
        return !blockComponents.isEmpty();
    }

    public boolean onPlayerInteract(String component, Block block, Player player) {
        return invokeBlock(component, "onPlayerInteract", block, player);
    }

    public boolean onPlace(String component, Block block, Player player) {
        return invokeBlock(component, "onPlace", block, player);
    }

    public boolean onPlayerDestroy(String component, Block block, Player player) {
        return invokeBlock(component, "onPlayerDestroy", block, player);
    }

    public boolean onStepOn(String component, Block block, Player player) {
        return invokeBlock(component, "onStepOn", block, player);
    }

    private boolean invokeBlock(String component, String hook, Block block, Player player) {
        Value handler = blockComponents.get(component);
        if (handler == null) {
            return false;
        }
        Value callback = handler.getMember(hook);
        if (callback == null || !callback.canExecute()) {
            return false;
        }
        JsObject event = new JsObject() {
            {
                read("block", () -> new JsBlock(block));
                read("player", () -> JsEntity.of(player));
                read("dimension", () -> block.getLevel() == null
                        ? null : new fr.linesia.addonbridge.script.api.JsDimension(block.getLevel()));
                read("permutationBeingPlaced", () ->
                        new fr.linesia.addonbridge.script.api.JsBlockPermutation(block));
                read("face", () -> "Up");
            }
        };
        try {
            callback.executeVoid(event);
            return true;
        } catch (Throwable e) {
            log.warn("Component " + component + "." + hook + " failed", e);
            return false;
        }
    }

    public boolean onUse(String component, Item item, Player player) {
        Value handler = itemComponents.get(component);
        if (handler == null) {
            return false;
        }
        Value callback = handler.getMember("onUse");
        if (callback == null || !callback.canExecute()) {
            return false;
        }
        JsObject event = new JsObject() {
            {
                read("source", () -> JsEntity.of(player));
                read("itemStack", () -> new JsItemStack(item));
            }
        };
        try {
            callback.executeVoid(event);
            return true;
        } catch (Throwable e) {
            log.warn("Component " + component + ".onUse en erreur", e);
            return false;
        }
    }
}
