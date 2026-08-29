package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsObject;
import org.graalvm.polyglot.Value;
import org.powernukkitx.block.Block;
import org.powernukkitx.blockentity.BlockEntity;
import org.powernukkitx.level.Level;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.Vector3;

public final class JsBlock extends JsObject {

    private final Block block;

    public JsBlock(Block block) {
        this.block = block;
        Level level = block.getLevel();

        read("typeId", block::getId);
        read("type", () -> new JsObject() {
            {
                read("id", block::getId);
            }
        });
        read("x", block::getFloorX);
        read("y", block::getFloorY);
        read("z", block::getFloorZ);
        read("location", () -> Js.location(new Vector3(block.getFloorX(), block.getFloorY(), block.getFloorZ())));
        read("center", () -> Js.location(new Vector3(
                block.getFloorX() + 0.5, block.getFloorY() + 0.5, block.getFloorZ() + 0.5)));
        read("dimension", () -> level == null ? null : new JsDimension(level));
        read("permutation", () -> new JsBlockPermutation(block));
        read("isAir", () -> block.getId().equals(Block.AIR));
        read("isLiquid", () -> block instanceof org.powernukkitx.block.BlockLiquid);
        read("isSolid", block::isSolid);
        read("isValid", () -> level != null);
        read("isWaterlogged", () -> Boolean.FALSE);

        call("above", arguments -> relative(BlockFace.UP, arguments));
        call("below", arguments -> relative(BlockFace.DOWN, arguments));
        call("north", arguments -> relative(BlockFace.NORTH, arguments));
        call("south", arguments -> relative(BlockFace.SOUTH, arguments));
        call("east", arguments -> relative(BlockFace.EAST, arguments));
        call("west", arguments -> relative(BlockFace.WEST, arguments));
        call("offset", arguments -> {
            Vector3 offset = Js.vector(Js.arg(arguments, 0));
            if (offset == null || level == null) {
                return null;
            }
            return new JsBlock(level.getBlock(block.add(offset.x, offset.y, offset.z)));
        });

        action("setType", arguments -> {
            String typeId = Js.string(Js.arg(arguments, 0), null);
            if (typeId != null && level != null) {
                Block target = Block.get(typeId);
                if (target != null) {
                    level.setBlock(block, target, true, true);
                }
            }
        });
        action("setPermutation", arguments -> {
            JsBlockPermutation permutation = JsBlockPermutation.unwrap(Js.arg(arguments, 0));
            if (permutation != null && level != null) {
                level.setBlock(block, permutation.block(), true, true);
            }
        });
        call("getComponent", arguments -> {
            String id = Js.string(Js.arg(arguments, 0), "");
            if (!id.endsWith("inventory") || level == null) {
                return null;
            }
            BlockEntity entity = level.getBlockEntity(block);
            if (entity instanceof org.powernukkitx.inventory.InventoryHolder holder) {
                return new JsObject() {
                    {
                        read("container", () -> new JsContainer(holder.getInventory()));
                    }
                };
            }
            return null;
        });
        call("getTags", arguments -> fr.linesia.addonbridge.script.JsArray.of(
                java.util.List.of(block.getTags() == null ? new String[0] : block.getTags())));
        call("hasTag", arguments -> {
            String tag = Js.string(Js.arg(arguments, 0), null);
            return tag != null && block.hasTag(tag);
        });
        call("getItemStack", arguments -> {
            org.powernukkitx.item.Item item = block.toItem();
            item.setCount(Math.max(1, Js.integer(Js.arg(arguments, 0), 1)));
            return new JsItemStack(item);
        });
    }

    public Block block() {
        return block;
    }

    private Object relative(BlockFace face, Value[] arguments) {
        Level level = block.getLevel();
        if (level == null) {
            return null;
        }
        int steps = Math.max(1, Js.integer(Js.arg(arguments, 0), 1));
        return new JsBlock(level.getBlock(block.getSide(face, steps)));
    }
}
