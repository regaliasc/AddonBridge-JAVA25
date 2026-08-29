package fr.linesia.addonbridge.script;

import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.script.api.JsBlock;
import fr.linesia.addonbridge.script.api.JsDimension;
import fr.linesia.addonbridge.script.api.JsEntity;
import fr.linesia.addonbridge.script.api.JsItemStack;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.block.Block;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.item.Item;
import org.powernukkitx.math.BlockFace;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CustomComponents {

    private final Map<String, Value> blockComponents = new LinkedHashMap<>();
    private final Map<String, Value> itemComponents = new LinkedHashMap<>();
    private final Map<String, Integer> invocations = new LinkedHashMap<>();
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

    public boolean hasBlockHook(String component, String hook) {
        Value handler = blockComponents.get(component);
        if (handler == null) {
            return false;
        }
        Value callback = handler.getMember(hook);
        return callback != null && callback.canExecute();
    }

    public boolean onPlayerInteract(String component, Block block, Player player, BlockFace face) {
        return invokeBlock(component, "onPlayerInteract", block, player, face);
    }

    public boolean onPlace(String component, Block block, Player player) {
        return invokeBlock(component, "onPlace", block, player, null);
    }

    public boolean onPlayerDestroy(String component, Block block, Player player) {
        boolean handled = invokeBlock(component, "onPlayerDestroy", block, player, null);
        return invokeBlock(component, "onBreak", block, player, null) || handled;
    }

    public boolean onStepOn(String component, Block block, Entity entity) {
        return invokeBlockEntity(component, "onStepOn", block, entity);
    }

    public boolean onStepOff(String component, Block block, Entity entity) {
        return invokeBlockEntity(component, "onStepOff", block, entity);
    }

    public boolean onEntityFallOn(String component, Block block, Entity entity) {
        return invokeBlockEntity(component, "onEntityFallOn", block, entity);
    }

    public boolean onTick(String component, Block block) {
        return invokeBlock(component, "onTick", block, null, null);
    }

    public boolean onRandomTick(String component, Block block) {
        return invokeBlock(component, "onRandomTick", block, null, null);
    }

    private boolean invokeBlock(String component, String hook, Block block, Player player, BlockFace face) {
        Value callback = hookOf(blockComponents, component, hook);
        if (callback == null) {
            return false;
        }
        JsObject event = new JsObject() {
            {
                read("block", () -> new JsBlock(block));
                read("player", () -> JsEntity.of(player));
                read("source", () -> JsEntity.of(player));
                read("dimension", () -> block.getLevel() == null ? null : new JsDimension(block.getLevel()));
                read("permutationBeingPlaced", () -> new fr.linesia.addonbridge.script.api.JsBlockPermutation(block));
                read("previousPermutation", () -> new fr.linesia.addonbridge.script.api.JsBlockPermutation(block));
                read("destroyedBlockPermutation", () ->
                        new fr.linesia.addonbridge.script.api.JsBlockPermutation(block));
                read("face", () -> faceName(face));
                read("blockFace", () -> faceName(face));
            }
        };
        return invoke(component, hook, callback, event);
    }

    private boolean invokeBlockEntity(String component, String hook, Block block, Entity entity) {
        Value callback = hookOf(blockComponents, component, hook);
        if (callback == null) {
            return false;
        }
        JsObject event = new JsObject() {
            {
                read("block", () -> new JsBlock(block));
                read("entity", () -> JsEntity.of(entity));
                read("dimension", () -> block.getLevel() == null ? null : new JsDimension(block.getLevel()));
                read("entityFallDistance", () -> entity == null ? 0.0 : (double) entity.fallDistance);
            }
        };
        return invoke(component, hook, callback, event);
    }

    public boolean onUse(String component, Item item, Player player) {
        Value callback = hookOf(itemComponents, component, "onUse");
        if (callback == null) {
            return false;
        }
        JsObject event = new JsObject() {
            {
                read("source", () -> JsEntity.of(player));
                read("itemStack", () -> new JsItemStack(item));
            }
        };
        return invoke(component, "onUse", callback, event);
    }

    public boolean onMineBlock(String component, Item item, Block block) {
        Value callback = hookOf(itemComponents, component, "onMineBlock");
        if (callback == null) {
            return false;
        }
        JsObject event = new JsObject() {
            {
                read("itemStack", () -> new JsItemStack(item));
                read("block", () -> new JsBlock(block));
                read("minedBlockPermutation", () ->
                        new fr.linesia.addonbridge.script.api.JsBlockPermutation(block));
                read("source", () -> null);
                read("dimension", () -> block.getLevel() == null ? null : new JsDimension(block.getLevel()));
            }
        };
        return invoke(component, "onMineBlock", callback, event);
    }

    public boolean onHitEntity(String component, Item item, Entity target) {
        Value callback = hookOf(itemComponents, component, "onHitEntity");
        if (callback == null) {
            return false;
        }
        JsObject event = new JsObject() {
            {
                read("itemStack", () -> new JsItemStack(item));
                read("hitEntity", () -> JsEntity.of(target));
                read("attackingEntity", () -> null);
                read("hadEffect", () -> Boolean.TRUE);
            }
        };
        return invoke(component, "onHitEntity", callback, event);
    }

    public boolean onUseOn(String component, Item item, Player player, Block block) {
        Value callback = hookOf(itemComponents, component, "onUseOn");
        if (callback == null) {
            return false;
        }
        JsObject event = new JsObject() {
            {
                read("itemStack", () -> new JsItemStack(item));
                read("source", () -> JsEntity.of(player));
                read("block", () -> new JsBlock(block));
                read("usedOnBlockPermutation", () ->
                        new fr.linesia.addonbridge.script.api.JsBlockPermutation(block));
            }
        };
        return invoke(component, "onUseOn", callback, event);
    }

    private Value hookOf(Map<String, Value> registry, String component, String hook) {
        Value handler = registry.get(component);
        if (handler == null) {
            return null;
        }
        Value callback = handler.getMember(hook);
        return callback != null && callback.canExecute() ? callback : null;
    }

    private boolean invoke(String component, String hook, Value callback, JsObject event) {
        try {
            callback.executeVoid(event, JsObject.empty());
            count(component + "." + hook);
            return true;
        } catch (Throwable e) {
            count(component + "." + hook + " FAILED");
            log.warn("Component " + component + "." + hook + " failed", e);
            return false;
        }
    }

    private void count(String key) {
        invocations.merge(key, 1, Integer::sum);
    }

    public Map<String, Integer> invocations() {
        return invocations;
    }

    public List<String> registeredComponents() {
        List<String> names = new ArrayList<>(blockComponents.keySet());
        names.addAll(itemComponents.keySet());
        return names;
    }

    private static String faceName(BlockFace face) {
        if (face == null) {
            return "Up";
        }
        return switch (face) {
            case DOWN -> "Down";
            case UP -> "Up";
            case NORTH -> "North";
            case SOUTH -> "South";
            case WEST -> "West";
            case EAST -> "East";
        };
    }
}
