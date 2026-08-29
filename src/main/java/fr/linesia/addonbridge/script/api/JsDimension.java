package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsArray;
import fr.linesia.addonbridge.script.JsObject;
import fr.linesia.addonbridge.script.ScriptRuntime;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.block.Block;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.item.Item;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Position;
import org.powernukkitx.level.Sound;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.SimpleAxisAlignedBB;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.registry.Registries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class JsDimension extends JsObject {

    private final Level level;

    public JsDimension(Level level) {
        this.level = level;

        read("id", () -> dimensionId(level));
        read("heightRange", () -> new JsObject() {
            {
                read("min", () -> level.getMinHeight());
                read("max", () -> level.getMaxHeight());
            }
        });

        call("getBlock", arguments -> {
            Vector3 position = Js.vector(Js.arg(arguments, 0));
            if (position == null) {
                return null;
            }
            Block block = level.getBlock(position.floor());
            return block == null ? null : new JsBlock(block);
        });
        call("getTopmostBlock", arguments -> {
            Vector3 position = Js.vector(Js.arg(arguments, 0));
            if (position == null) {
                return null;
            }
            int y = level.getHighestBlockAt((int) position.x, (int) position.z);
            return new JsBlock(level.getBlock(new Vector3((int) position.x, y, (int) position.z)));
        });
        action("setBlockType", arguments -> {
            Vector3 position = Js.vector(Js.arg(arguments, 0));
            String typeId = Js.string(Js.arg(arguments, 1), null);
            if (position != null && typeId != null) {
                Block block = Block.get(typeId);
                if (block != null) {
                    level.setBlock(position.floor(), block, true, true);
                }
            }
        });
        action("setBlockPermutation", arguments -> {
            Vector3 position = Js.vector(Js.arg(arguments, 0));
            JsBlockPermutation permutation = JsBlockPermutation.unwrap(Js.arg(arguments, 1));
            if (position != null && permutation != null) {
                level.setBlock(position.floor(), permutation.block(), true, true);
            }
        });

        call("spawnEntity", arguments -> {
            String typeId = Js.string(Js.arg(arguments, 0), null);
            Vector3 position = Js.vector(Js.arg(arguments, 1));
            if (typeId == null || position == null) {
                return null;
            }
            Entity spawned = Registries.ENTITY.provideEntity(typeId,
                    level.getChunk(position.getChunkX(), position.getChunkZ()),
                    Entity.getDefaultNBT(position));
            if (spawned == null) {
                return null;
            }
            spawned.spawnToAll();
            return JsEntity.of(spawned);
        });
        call("spawnItem", arguments -> {
            Item item = JsItemStack.itemOf(Js.arg(arguments, 0));
            Vector3 position = Js.vector(Js.arg(arguments, 1));
            if (item == null || position == null) {
                return null;
            }
            org.powernukkitx.entity.item.EntityItem[] dropped =
                    level.dropItemAndGetEntities(position, item);
            return dropped == null || dropped.length == 0 ? null : JsEntity.of(dropped[0]);
        });

        call("getEntities", arguments -> JsArray.of(
                JsEntity.wrapAll(filter(List.of(level.getEntities()), Js.arg(arguments, 0)))));
        call("getPlayers", arguments -> JsArray.of(
                JsEntity.wrapAll(filter(new ArrayList<>(level.getPlayers().values()), Js.arg(arguments, 0)))));
        call("getEntitiesAtBlockLocation", arguments -> {
            Vector3 position = Js.vector(Js.arg(arguments, 0));
            if (position == null) {
                return JsArray.empty();
            }
            AxisAlignedBB box = new SimpleAxisAlignedBB(
                    position.getFloorX(), position.getFloorY(), position.getFloorZ(),
                    position.getFloorX() + 1, position.getFloorY() + 1, position.getFloorZ() + 1);
            return JsArray.of(JsEntity.wrapAll(List.of(level.getCollidingEntities(box))));
        });

        call("runCommand", arguments -> {
            String command = Js.string(Js.arg(arguments, 0), null);
            boolean ok = command != null && ScriptRuntime.dispatchConsole(command);
            return new JsObject() {
                {
                    read("successCount", () -> ok ? 1 : 0);
                }
            };
        });
        call("runCommandAsync", arguments -> {
            String command = Js.string(Js.arg(arguments, 0), null);
            boolean ok = command != null && ScriptRuntime.dispatchConsole(command);
            return ScriptRuntime.resolved(new JsObject() {
                {
                    read("successCount", () -> ok ? 1 : 0);
                }
            });
        });

        action("createExplosion", arguments -> {
            Vector3 position = Js.vector(Js.arg(arguments, 0));
            double radius = Js.number(Js.arg(arguments, 1), 3);
            if (position != null) {
                new org.powernukkitx.level.Explosion(
                        Position.fromObject(position, level), radius, (Entity) null).explodeB();
            }
        });
        action("playSound", arguments -> {
            String id = Js.string(Js.arg(arguments, 0), null);
            Vector3 position = Js.vector(Js.arg(arguments, 1));
            if (id == null || position == null) {
                return;
            }
            try {
                level.addSound(position, Sound.valueOf(id.replace('.', '_').toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                ScriptRuntime.dispatchConsole("playsound " + id + " @a "
                        + position.x + " " + position.y + " " + position.z);
            }
        });
        action("fillBlocks", arguments -> {
        });
        action("spawnParticle", arguments -> {
            String effect = Js.string(Js.arg(arguments, 0), null);
            Vector3 position = Js.vector(Js.arg(arguments, 1));
            if (effect != null && position != null) {
                level.addParticleEffect(position, effect);
            }
        });
    }

    public Level level() {
        return level;
    }

    private List<? extends Entity> filter(List<? extends Entity> source, Value options) {
        if (!Js.present(options) || !options.hasMembers()) {
            return source;
        }
        List<Entity> matched = new ArrayList<>();
        Value typeValue = options.getMember("type");
        Value nameValue = options.getMember("name");
        Value tagsValue = options.getMember("tags");
        Value locationValue = options.getMember("location");
        Value maxDistanceValue = options.getMember("maxDistance");
        String type = typeValue == null || typeValue.isNull() ? null : typeValue.asString();
        String name = nameValue == null || nameValue.isNull() ? null : nameValue.asString();
        Vector3 origin = locationValue == null ? null : Js.vector(locationValue);
        double maxDistance = maxDistanceValue != null && maxDistanceValue.isNumber()
                ? maxDistanceValue.asDouble() : -1;

        for (Entity entity : source) {
            if (type != null && !type.equals(entity.getIdentifier())) {
                continue;
            }
            if (name != null && !name.equals(entity.getNameTag())) {
                continue;
            }
            if (origin != null && maxDistance > 0 && entity.distance(origin) > maxDistance) {
                continue;
            }
            if (tagsValue != null && tagsValue.hasArrayElements()) {
                boolean all = true;
                for (long i = 0; i < tagsValue.getArraySize(); i++) {
                    if (!entity.containTag(tagsValue.getArrayElement(i).asString())) {
                        all = false;
                        break;
                    }
                }
                if (!all) {
                    continue;
                }
            }
            matched.add(entity);
        }
        return matched;
    }

    public static String dimensionId(Level level) {
        if (level == null) {
            return "minecraft:overworld";
        }
        return switch (level.getDimension()) {
            case Level.DIMENSION_NETHER -> "minecraft:nether";
            case Level.DIMENSION_THE_END -> "minecraft:the_end";
            default -> "minecraft:overworld";
        };
    }

    public static Level levelOf(String id) {
        String name = id == null ? "" : id.toLowerCase(Locale.ROOT);
        int dimension = switch (name.replace("minecraft:", "")) {
            case "nether" -> Level.DIMENSION_NETHER;
            case "the_end", "end" -> Level.DIMENSION_THE_END;
            default -> Level.DIMENSION_OVERWORLD;
        };
        for (Level level : org.powernukkitx.Server.getInstance().getLevels().values()) {
            if (level.getDimension() == dimension) {
                return level;
            }
        }
        return org.powernukkitx.Server.getInstance().getDefaultLevel();
    }

    public static Position position(Level level, Vector3 vector) {
        return Position.fromObject(vector, level);
    }

    public static Player playerOf(Entity entity) {
        return entity instanceof Player player ? player : null;
    }
}
