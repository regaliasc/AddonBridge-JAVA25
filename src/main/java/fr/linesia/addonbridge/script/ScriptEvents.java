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

    public ScriptEvents(Log log) {
        this.worldBefore = new JsEventBus(log);
        this.worldAfter = new JsEventBus(log);
        this.systemBefore = new JsEventBus(log);
        this.systemAfter = new JsEventBus(log);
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
        worldAfter.emit("playerSpawn", payload);
        worldAfter.emit("playerJoin", new JsObject() {
            {
                read("playerId", () -> String.valueOf(event.getPlayer().getId()));
                read("playerName", () -> event.getPlayer().getName());
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        worldAfter.emit("playerLeave", new JsObject() {
            {
                read("playerId", () -> String.valueOf(event.getPlayer().getId()));
                read("playerName", () -> event.getPlayer().getName());
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakBefore(BlockBreakEvent event) {
        if (!worldBefore.listening("playerBreakBlock")) {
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
        worldAfter.emit("playerBreakBlock", new JsObject() {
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
        if (!worldBefore.listening("playerPlaceBlock")) {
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
        worldAfter.emit("playerPlaceBlock", new JsObject() {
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
            worldAfter.emit("playerInteractWithBlock", new JsObject() {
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
            worldAfter.emit("itemUse", new JsObject() {
                {
                    read("source", () -> JsEntity.of(event.getPlayer()));
                    read("itemStack", () -> new JsItemStack(event.getItem()));
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        worldAfter.emit("playerInteractWithEntity", new JsObject() {
            {
                read("player", () -> JsEntity.of(event.getPlayer()));
                read("target", () -> JsEntity.of(event.getEntity()));
                read("itemStack", () -> event.getItem() == null ? null : new JsItemStack(event.getItem()));
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        worldAfter.emit("entityHurt", new JsObject() {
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
            worldAfter.emit("entityHitEntity", new JsObject() {
                {
                    read("damagingEntity", () -> JsEntity.of(byEntity.getDamager()));
                    read("hitEntity", () -> JsEntity.of(byEntity.getEntity()));
                }
            });
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(EntityDeathEvent event) {
        worldAfter.emit("entityDie", new JsObject() {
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
        if (!worldBefore.listening("chatSend")) {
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
