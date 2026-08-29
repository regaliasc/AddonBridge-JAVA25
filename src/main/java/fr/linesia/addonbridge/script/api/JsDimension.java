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
        action("playSound", arguments -> JsSound.play(level, Js.vector(Js.arg(arguments, 1)),
                Js.string(Js.arg(arguments, 0), null), Js.arg(arguments, 2)));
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
        String type = member(options, "type");
        String name = member(options, "name");
        Vector3 origin = Js.vector(options.getMember("location"));
        double maxDistance = numberMember(options, "maxDistance", -1);
        double minDistance = numberMember(options, "minDistance", -1);
        List<String> tags = strings(options, "tags");
        List<String> excludeTags = strings(options, "excludeTags");
        List<String> types = strings(options, "excludeTypes");
        List<String> families = strings(options, "families");
        List<String> excludeFamilies = strings(options, "excludeFamilies");
        int closest = (int) numberMember(options, "closest", -1);
        int farthest = (int) numberMember(options, "farthest", -1);

        List<Entity> matched = new ArrayList<>();
        for (Entity entity : source) {
            if (type != null && !type.equals(entity.getIdentifier())) {
                continue;
            }
            if (!types.isEmpty() && types.contains(entity.getIdentifier())) {
                continue;
            }
            if (name != null && !name.equals(entity.getNameTag())) {
                continue;
            }
            if (origin != null && maxDistance > 0 && entity.distance(origin) > maxDistance) {
                continue;
            }
            if (origin != null && minDistance > 0 && entity.distance(origin) < minDistance) {
                continue;
            }
            if (!hasAllTags(entity, tags) || hasAnyTag(entity, excludeTags)) {
                continue;
            }
            if (!families.isEmpty() && !hasAnyFamily(entity, families)) {
                continue;
            }
            if (!excludeFamilies.isEmpty() && hasAnyFamily(entity, excludeFamilies)) {
                continue;
            }
            matched.add(entity);
        }
        if ((closest > 0 || farthest > 0) && origin != null) {
            matched.sort(java.util.Comparator.comparingDouble(entity -> entity.distance(origin)));
            if (farthest > 0) {
                java.util.Collections.reverse(matched);
                return matched.subList(0, Math.min(farthest, matched.size()));
            }
            return matched.subList(0, Math.min(closest, matched.size()));
        }
        return matched;
    }

    private static boolean hasAllTags(Entity entity, List<String> tags) {
        for (String tag : tags) {
            if (!entity.containTag(tag)) {
                return false;
            }
        }
        return true;
    }

    private static boolean hasAnyTag(Entity entity, List<String> tags) {
        for (String tag : tags) {
            if (entity.containTag(tag)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAnyFamily(Entity entity, List<String> families) {
        java.util.Set<String> own = entity.typeFamily();
        for (String family : families) {
            if ("player".equals(family) && entity instanceof Player) {
                return true;
            }
            if (own != null && own.contains(family)) {
                return true;
            }
        }
        return false;
    }

    private static String member(Value options, String key) {
        Value value = options.getMember(key);
        return value == null || value.isNull() ? null : value.asString();
    }

    private static double numberMember(Value options, String key, double fallback) {
        Value value = options.getMember(key);
        return value != null && value.isNumber() ? value.asDouble() : fallback;
    }

    private static List<String> strings(Value options, String key) {
        Value value = options.getMember(key);
        List<String> values = new ArrayList<>();
        if (value != null && value.hasArrayElements()) {
            for (long i = 0; i < value.getArraySize(); i++) {
                Value element = value.getArrayElement(i);
                if (element != null && !element.isNull()) {
                    values.add(element.asString());
                }
            }
        }
        return values;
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
