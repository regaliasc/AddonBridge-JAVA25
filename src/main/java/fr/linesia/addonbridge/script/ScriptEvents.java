package fr.linesia.addonbridge.script;

import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.script.api.JsBlock;
import fr.linesia.addonbridge.script.api.JsBlockPermutation;
import fr.linesia.addonbridge.script.api.JsDimension;
import fr.linesia.addonbridge.script.api.JsEntity;
import fr.linesia.addonbridge.script.api.JsItemStack;
import org.powernukkitx.event.EventHandler;
import org.powernukkitx.event.EventPriority;
import org.powernukkitx.event.Listener;
import org.powernukkitx.event.block.BlockBreakEvent;
import org.powernukkitx.event.block.BlockPlaceEvent;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.event.entity.EntityDamageEvent;
import org.powernukkitx.event.entity.EntityDeathEvent;
import org.powernukkitx.event.player.PlayerChatEvent;
import org.powernukkitx.event.player.PlayerInteractEntityEvent;
import org.powernukkitx.event.player.PlayerInteractEvent;
import org.powernukkitx.event.player.PlayerJoinEvent;
import org.powernukkitx.event.player.PlayerQuitEvent;

public final class ScriptEvents implements Listener {

    private final JsEventBus worldBefore;
    private final JsEventBus worldAfter;
    private final JsEventBus systemBefore;
    private final JsEventBus systemAfter;
    private final ScriptScheduler scheduler;
    private final Log log;
    private boolean warnedOffThread;

    public ScriptEvents(Log log, ScriptScheduler scheduler) {
        this.log = log;
        this.scheduler = scheduler;
        this.worldBefore = new JsEventBus(log);
        this.worldAfter = new JsEventBus(log);
        this.systemBefore = new JsEventBus(log);
        this.systemAfter = new JsEventBus(log);
    }

    private void after(String name, Object payload) {
        if (org.powernukkitx.Server.getInstance().isPrimaryThread()) {
            worldAfter.emit(name, payload);
        } else {
            scheduler.submit(() -> worldAfter.emit(name, payload));
        }
    }

    private boolean canCancelHere(String name) {
        if (org.powernukkitx.Server.getInstance().isPrimaryThread()) {
            return true;
        }
        if (!warnedOffThread) {
            warnedOffThread = true;
            log.detail("Cancellable event " + name + " fired off the main thread, "
                    + "scripts cannot cancel it");
        }
        return false;
    }

    public JsEventBus beforeEvents() {
        return worldBefore;
    }

    public JsEventBus afterEvents() {
        return worldAfter;
    }

    public JsEventBus systemBeforeEvents() {
        return systemBefore;
    }

    public JsEventBus systemAfterEvents() {
        return systemAfter;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onJoin(PlayerJoinEvent event) {
        JsObject payload = new JsObject() {
            {
                read("player", () -> JsEntity.of(event.getPlayer()));
                read("initialSpawn", () -> Boolean.FALSE);
            }
        };
        after("playerSpawn", payload);
        after("playerJoin", new JsObject() {
            {
                read("playerId", () -> String.valueOf(event.getPlayer().getId()));
                read("playerName", () -> event.getPlayer().getName());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        fr.linesia.addonbridge.script.api.JsPlayer.forget(event.getPlayer());
        after("playerLeave", new JsObject() {
            {
                read("playerId", () -> String.valueOf(event.getPlayer().getId()));
                read("playerName", () -> event.getPlayer().getName());
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakBefore(BlockBreakEvent event) {
        if (!worldBefore.listening("playerBreakBlock") || !canCancelHere("playerBreakBlock")) {
            return;
        }
        Cancellable payload = new Cancellable() {
            {
                read("player", () -> JsEntity.of(event.getPlayer()));
                read("block", () -> new JsBlock(event.getBlock()));
                read("dimension", () -> new JsDimension(event.getBlock().getLevel()));
                read("itemStack", () -> event.getItem() == null ? null : new JsItemStack(event.getItem()));
            }
        };
        worldBefore.emit("playerBreakBlock", payload);
        if (payload.cancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakAfter(BlockBreakEvent event) {
        after("playerBreakBlock", new JsObject() {
            {
                read("player", () -> JsEntity.of(event.getPlayer()));
                read("block", () -> new JsBlock(event.getBlock()));
                read("dimension", () -> new JsDimension(event.getBlock().getLevel()));
                read("brokenBlockPermutation", () -> new JsBlockPermutation(event.getBlock()));
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlaceBefore(BlockPlaceEvent event) {
        if (!worldBefore.listening("playerPlaceBlock") || !canCancelHere("playerPlaceBlock")) {
            return;
        }
        Cancellable payload = new Cancellable() {
            {
                read("player", () -> JsEntity.of(event.getPlayer()));
                read("block", () -> new JsBlock(event.getBlock()));
                read("dimension", () -> new JsDimension(event.getBlock().getLevel()));
                read("permutationBeingPlaced", () -> new JsBlockPermutation(event.getBlock()));
            }
        };
        worldBefore.emit("playerPlaceBlock", payload);
        if (payload.cancelled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaceAfter(BlockPlaceEvent event) {
        after("playerPlaceBlock", new JsObject() {
            {
                read("player", () -> JsEntity.of(event.getPlayer()));
                read("block", () -> new JsBlock(event.getBlock()));
                read("dimension", () -> new JsDimension(event.getBlock().getLevel()));
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK && event.getBlock() != null) {
            after("playerInteractWithBlock", new JsObject() {
                {
                    read("player", () -> JsEntity.of(event.getPlayer()));
                    read("block", () -> new JsBlock(event.getBlock()));
                    read("itemStack", () -> event.getItem() == null ? null : new JsItemStack(event.getItem()));
                    read("blockFace", () -> event.getFace() == null ? "Up" : event.getFace().name());
                    read("isFirstEvent", () -> Boolean.TRUE);
                }
            });
        }
        if (event.getAction() == PlayerInteractEvent.Action.RIGHT_CLICK_AIR && event.getItem() != null) {
            after("itemUse", new JsObject() {
                {
                    read("source", () -> JsEntity.of(event.getPlayer()));
                    read("itemStack", () -> new JsItemStack(event.getItem()));
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        after("playerInteractWithEntity", new JsObject() {
            {
                read("player", () -> JsEntity.of(event.getPlayer()));
                read("target", () -> JsEntity.of(event.getEntity()));
                read("itemStack", () -> event.getItem() == null ? null : new JsItemStack(event.getItem()));
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        after("entityHurt", new JsObject() {
            {
                read("hurtEntity", () -> JsEntity.of(event.getEntity()));
                read("damage", () -> (double) event.getFinalDamage());
                read("damageSource", () -> new JsObject() {
                    {
                        read("cause", () -> event.getCause().name().toLowerCase(java.util.Locale.ROOT));
                        read("damagingEntity", () -> event instanceof EntityDamageByEntityEvent byEntity
                                ? JsEntity.of(byEntity.getDamager()) : null);
                    }
                });
            }
        });
        if (event instanceof EntityDamageByEntityEvent byEntity) {
            after("entityHitEntity", new JsObject() {
                {
                    read("damagingEntity", () -> JsEntity.of(byEntity.getDamager()));
                    read("hitEntity", () -> JsEntity.of(byEntity.getEntity()));
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onProjectileHit(org.powernukkitx.event.entity.ProjectileHitEvent event) {
        org.powernukkitx.level.MovingObjectPosition hit = event.getMovingObjectPosition();
        org.powernukkitx.entity.Entity projectile = event.getEntity();
        if (hit != null && hit.typeOfHit == 1 && hit.entityHit != null) {
            after("projectileHitEntity", new JsObject() {
                {
                    read("projectile", () -> JsEntity.of(projectile));
                    read("source", () -> projectile instanceof org.powernukkitx.entity.projectile.EntityProjectile shot
                            ? JsEntity.of(shot.shootingEntity) : null);
                    read("dimension", () -> new JsDimension(projectile.getLevel()));
                    read("location", () -> fr.linesia.addonbridge.script.Js.location(projectile.getPosition()));
                    read("hitVector", () -> fr.linesia.addonbridge.script.Js.location(projectile.getMotion()));
                    call("getEntityHit", arguments -> new JsObject() {
                        {
                            read("entity", () -> JsEntity.of(hit.entityHit));
                        }
                    });
                }
            });
            return;
        }
        if (hit != null && projectile.getLevel() != null) {
            after("projectileHitBlock", new JsObject() {
                {
                    read("projectile", () -> JsEntity.of(projectile));
                    read("source", () -> projectile instanceof org.powernukkitx.entity.projectile.EntityProjectile shot
                            ? JsEntity.of(shot.shootingEntity) : null);
                    read("dimension", () -> new JsDimension(projectile.getLevel()));
                    read("location", () -> fr.linesia.addonbridge.script.Js.location(projectile.getPosition()));
                    read("hitVector", () -> fr.linesia.addonbridge.script.Js.location(projectile.getMotion()));
                    call("getBlockHit", arguments -> new JsObject() {
                        {
                            read("block", () -> new JsBlock(projectile.getLevel().getBlock(
                                    new org.powernukkitx.math.Vector3(
                                            hit.blockX, hit.blockY, hit.blockZ))));
                            read("face", () -> hit.getFaceHit() == null
                                    ? "Up" : hit.getFaceHit().name());
                        }
                    });
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(org.powernukkitx.event.entity.EntitySpawnEvent event) {
        entitySpawn(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        after("entityDie", new JsObject() {
            {
                read("deadEntity", () -> JsEntity.of(event.getEntity()));
                read("damageSource", () -> new JsObject() {
                    {
                        read("cause", () -> "entityAttack");
                    }
                });
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(PlayerChatEvent event) {
        if (!worldBefore.listening("chatSend") || !canCancelHere("chatSend")) {
            return;
        }
        Cancellable payload = new Cancellable() {
            {
                read("sender", () -> JsEntity.of(event.getPlayer()));
                read("message", event::getMessage);
            }
        };
        worldBefore.emit("chatSend", payload);
        if (payload.cancelled()) {
            event.setCancelled(true);
        }
    }

    public void projectileHitEntity(org.powernukkitx.entity.Entity projectile,
                                    org.powernukkitx.entity.Entity hit) {
        after("projectileHitEntity", new JsObject() {
            {
                read("projectile", () -> JsEntity.of(projectile));
                read("source", () -> null);
                read("dimension", () -> projectile.getLevel() == null
                        ? null : new JsDimension(projectile.getLevel()));
                read("location", () -> Js.location(projectile.getPosition()));
                read("hitVector", () -> Js.location(projectile.getDirectionVector()));
                call("getEntityHit", arguments -> new JsObject() {
                    {
                        read("entity", () -> JsEntity.of(hit));
                    }
                });
            }
        });
    }

    public void projectileHitBlock(org.powernukkitx.entity.Entity projectile,
                                   org.powernukkitx.block.Block block) {
        after("projectileHitBlock", new JsObject() {
            {
                read("projectile", () -> JsEntity.of(projectile));
                read("source", () -> null);
                read("dimension", () -> projectile.getLevel() == null
                        ? null : new JsDimension(projectile.getLevel()));
                read("location", () -> Js.location(projectile.getPosition()));
                read("hitVector", () -> Js.location(projectile.getDirectionVector()));
                call("getBlockHit", arguments -> new JsObject() {
                    {
                        read("block", () -> new JsBlock(block));
                        read("face", () -> "Up");
                    }
                });
            }
        });
    }

    public void entitySpawn(org.powernukkitx.entity.Entity entity) {
        after("entitySpawn", new JsObject() {
            {
                read("entity", () -> JsEntity.of(entity));
                read("cause", () -> "Spawned");
            }
        });
    }

    public void scriptEvent(String id, String message, org.powernukkitx.entity.Entity source) {
        JsObject payload = new JsObject() {
            {
                read("id", () -> id);
                read("message", () -> message);
                read("sourceType", () -> source == null ? "Server" : "Entity");
                read("sourceEntity", () -> JsEntity.of(source));
            }
        };
        if (org.powernukkitx.Server.getInstance().isPrimaryThread()) {
            systemAfter.emit("scriptEventReceive", payload);
        } else {
            scheduler.submit(() -> systemAfter.emit("scriptEventReceive", payload));
        }
    }

    public abstract static class Cancellable extends JsObject {

        private boolean cancelled;

        protected Cancellable() {
            write("cancel", () -> cancelled, value -> cancelled = Js.bool(value, false));
        }

        public boolean cancelled() {
            return cancelled;
        }
    }
}
