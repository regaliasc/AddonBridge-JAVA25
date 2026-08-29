package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsArray;
import fr.linesia.addonbridge.script.JsObject;
import fr.linesia.addonbridge.script.ScriptRuntime;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLiving;
import org.powernukkitx.entity.effect.Effect;
import org.powernukkitx.entity.effect.EffectType;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.math.Vector3;

import java.util.ArrayList;
import java.util.List;

public class JsEntity extends JsObject {

    protected final Entity entity;

    public JsEntity(Entity entity) {
        this.entity = entity;

        read("id", () -> String.valueOf(entity.getId()));
        read("typeId", entity::getIdentifier);
        read("isValid", () -> !entity.isClosed());
        read("isSneaking", entity::isSneaking);
        read("isOnGround", () -> entity.isOnGround());
        read("isInWater", entity::isSwimming);
        read("isSprinting", entity::isSprinting);
        read("isClimbing", () -> Boolean.FALSE);
        read("isFalling", () -> entity.getMotion().getY() < -0.1);
        read("isSwimming", entity::isSwimming);
        read("location", () -> Js.location(entity.getPosition()));
        read("dimension", () -> entity.getLevel() == null ? null : new JsDimension(entity.getLevel()));
        read("target", () -> null);
        write("nameTag",
                entity::getNameTag,
                value -> entity.setNameTag(Js.string(value, "")));

        call("getHeadLocation", arguments -> Js.location(
                new Vector3(entity.getX(), entity.getY() + entity.getEyeHeight(), entity.getZ())));
        call("getViewDirection", arguments -> Js.location(entity.getDirectionVector()));
        call("getRotation", arguments -> new JsObject() {
            {
                read("x", entity::getPitch);
                read("y", entity::getYaw);
            }
        });
        action("setRotation", arguments -> {
            Value rotation = Js.arg(arguments, 0);
            if (Js.present(rotation)) {
                Value x = rotation.getMember("x");
                Value y = rotation.getMember("y");
                entity.setRotation(
                        y != null && y.isNumber() ? y.asDouble() : entity.getYaw(),
                        x != null && x.isNumber() ? x.asDouble() : entity.getPitch());
            }
        });
        call("getVelocity", arguments -> Js.location(entity.getMotion()));
        action("clearVelocity", arguments -> entity.setMotion(new Vector3(0, 0, 0)));
        action("applyImpulse", arguments -> {
            Vector3 impulse = Js.vector(Js.arg(arguments, 0));
            if (impulse != null) {
                entity.setMotion(entity.getMotion().add(impulse.x, impulse.y, impulse.z));
            }
        });
        action("applyKnockback", arguments -> {
            Vector3 direction = Js.vector(Js.arg(arguments, 0));
            double vertical = Js.number(Js.arg(arguments, 1), 0.4);
            if (direction != null) {
                entity.setMotion(new Vector3(direction.x, vertical, direction.z));
            }
        });

        call("teleport", arguments -> {
            Vector3 target = Js.vector(Js.arg(arguments, 0));
            if (target == null) {
                return Boolean.FALSE;
            }
            return entity.teleport(new org.powernukkitx.level.Location(
                    target.x, target.y, target.z, entity.getYaw(), entity.getPitch(),
                    entity.getLevel()));
        });
        call("tryTeleport", arguments -> {
            Vector3 target = Js.vector(Js.arg(arguments, 0));
            return target != null && entity.teleport(new org.powernukkitx.level.Location(
                    target.x, target.y, target.z, entity.getYaw(), entity.getPitch(), entity.getLevel()));
        });

        call("runCommand", arguments -> {
            String command = Js.string(Js.arg(arguments, 0), null);
            boolean ok = command != null && ScriptRuntime.dispatch(entity, command);
            return new JsObject() {
                {
                    read("successCount", () -> ok ? 1 : 0);
                }
            };
        });
        call("runCommandAsync", arguments -> {
            String command = Js.string(Js.arg(arguments, 0), null);
            boolean ok = command != null && ScriptRuntime.dispatch(entity, command);
            return ScriptRuntime.resolved(new JsObject() {
                {
                    read("successCount", () -> ok ? 1 : 0);
                }
            });
        });

        call("triggerEvent", arguments -> {
            String name = Js.string(Js.arg(arguments, 0), null);
            return fr.linesia.addonbridge.runtime.EntityEvents.trigger(entity, name);
        });
        call("getComponent", arguments -> JsComponents.entity(entity, Js.string(Js.arg(arguments, 0), "")));
        call("hasComponent", arguments ->
                JsComponents.entity(entity, Js.string(Js.arg(arguments, 0), "")) != null);
        call("getComponents", arguments -> {
            List<Object> found = new ArrayList<>();
            for (String id : JsComponents.entityComponentIds(entity)) {
                Object component = JsComponents.entity(entity, id);
                if (component != null) {
                    found.add(component);
                }
            }
            return JsArray.of(found);
        });
        call("getComponentIds", arguments -> JsArray.of(JsComponents.entityComponentIds(entity)));

        action("applyDamage", arguments -> {
            double amount = Js.number(Js.arg(arguments, 0), 0);
            if (amount > 0) {
                entity.attack(new EntityDamageEvent(entity,
                        EntityDamageEvent.DamageCause.CUSTOM, (float) amount));
            }
        });
        action("kill", arguments -> {
            if (entity instanceof EntityLiving living) {
                living.setHealthCurrent(0);
            } else {
                entity.close();
            }
        });
        action("remove", arguments -> entity.close());

        call("addTag", arguments -> {
            String tag = Js.string(Js.arg(arguments, 0), null);
            if (tag == null) {
                return Boolean.FALSE;
            }
            entity.addTag(tag);
            return Boolean.TRUE;
        });
        call("removeTag", arguments -> {
            String tag = Js.string(Js.arg(arguments, 0), null);
            if (tag == null) {
                return Boolean.FALSE;
            }
            entity.removeTag(tag);
            return Boolean.TRUE;
        });
        call("hasTag", arguments -> {
            String tag = Js.string(Js.arg(arguments, 0), null);
            return tag != null && entity.containTag(tag);
        });
        call("getTags", arguments -> {
            List<String> tags = new ArrayList<>();
            for (org.powernukkitx.nbt.tag.StringTag tag : entity.getAllTags()) {
                tags.add(tag.data);
            }
            return JsArray.of(tags);
        });

        action("addEffect", arguments -> {
            EffectType type = effectType(Js.string(Js.arg(arguments, 0), null));
            if (type == null) {
                return;
            }
            int duration = Js.integer(Js.arg(arguments, 1), 400);
            Value options = Js.arg(arguments, 2);
            int amplifier = 0;
            boolean particles = true;
            if (Js.present(options)) {
                Value amp = options.getMember("amplifier");
                Value vis = options.getMember("showParticles");
                amplifier = amp != null && amp.isNumber() ? amp.asInt() : 0;
                particles = vis == null || !vis.isBoolean() || vis.asBoolean();
            }
            Effect effect = Effect.get(type)
                    .setDuration(duration)
                    .setAmplifier(amplifier)
                    .setVisible(particles);
            entity.addEffect(effect);
        });
        call("removeEffect", arguments -> {
            EffectType type = effectType(Js.string(Js.arg(arguments, 0), null));
            if (type == null) {
                return Boolean.FALSE;
            }
            entity.removeEffect(type);
            return Boolean.TRUE;
        });
        call("getEffect", arguments -> {
            EffectType type = effectType(Js.string(Js.arg(arguments, 0), null));
            Effect effect = type == null ? null : entity.getEffect(type);
            return effect == null ? null : new JsObject() {
                {
                    read("duration", effect::getDuration);
                    read("amplifier", effect::getAmplifier);
                    read("typeId", () -> effect.getType().stringId());
                }
            };
        });

        call("getDynamicProperty", arguments ->
                ScriptRuntime.dynamicProperty(dynamicKey(), Js.string(Js.arg(arguments, 0), "")));
        action("setDynamicProperty", arguments -> ScriptRuntime.setDynamicProperty(
                dynamicKey(), Js.string(Js.arg(arguments, 0), ""), Js.arg(arguments, 1)));
        call("getDynamicPropertyIds", arguments ->
                JsArray.of(ScriptRuntime.dynamicPropertyIds(dynamicKey())));

        call("getBlockFromViewDirection", arguments -> {
            org.powernukkitx.block.Block hit = raycastBlock(16);
            return hit == null ? null : new JsObject() {
                {
                    read("block", () -> new JsBlock(hit));
                    read("face", () -> "Up");
                }
            };
        });
        call("getEntitiesFromViewDirection", arguments -> JsArray.empty());
    }

    private org.powernukkitx.block.Block raycastBlock(int maxDistance) {
        if (entity.getLevel() == null) {
            return null;
        }
        Vector3 direction = entity.getDirectionVector();
        Vector3 cursor = new Vector3(entity.getX(), entity.getY() + entity.getEyeHeight(), entity.getZ());
        for (int step = 0; step < maxDistance * 4; step++) {
            cursor = cursor.add(direction.x * 0.25, direction.y * 0.25, direction.z * 0.25);
            org.powernukkitx.block.Block block = entity.getLevel().getBlock(cursor);
            if (block != null && !block.getId().equals(org.powernukkitx.block.Block.AIR)) {
                return block;
            }
        }
        return null;
    }

    protected String dynamicKey() {
        return "entity:" + entity.getId();
    }

    public Entity entity() {
        return entity;
    }

    public static Entity unwrap(Value value) {
        if (!Js.present(value)) {
            return null;
        }
        try {
            Object host = value.isHostObject() ? value.asHostObject()
                    : value.isProxyObject() ? value.asProxyObject() : null;
            return host instanceof JsEntity wrapped ? wrapped.entity() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static JsEntity of(Entity entity) {
        if (entity == null) {
            return null;
        }
        return entity instanceof Player player ? new JsPlayer(player) : new JsEntity(entity);
    }

    public static List<Object> wrapAll(List<? extends Entity> entities) {
        List<Object> wrapped = new ArrayList<>();
        for (Entity entity : entities) {
            wrapped.add(of(entity));
        }
        return wrapped;
    }

    private static EffectType effectType(String id) {
        if (id == null) {
            return null;
        }
        String name = id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
        try {
            return EffectType.get(name);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
