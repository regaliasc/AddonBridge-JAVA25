package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsArray;
import fr.linesia.addonbridge.script.JsObject;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLiving;
import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.entity.components.RideableComponent;
import org.powernukkitx.item.Item;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorDataTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class JsComponents {

    private JsComponents() {
    }

    private static String normalize(String id) {
        String name = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        return name.startsWith("minecraft:") ? name.substring("minecraft:".length()) : name;
    }

    private static final List<String> ENTITY_COMPONENTS = List.of(
            "minecraft:health", "minecraft:inventory", "minecraft:equippable",
            "minecraft:movement", "minecraft:rideable", "minecraft:type_family",
            "minecraft:variant", "minecraft:mark_variant", "minecraft:scale",
            "minecraft:is_baby", "minecraft:onfire", "minecraft:tameable",
            "minecraft:leashable", "minecraft:projectile", "minecraft:can_fly");

    public static Object entity(Entity entity, String id) {
        return switch (normalize(id)) {
            case "health" -> entity instanceof EntityLiving living ? health(living) : null;
            case "inventory" -> inventory(entity);
            case "equippable" -> equippable(entity);
            case "rideable" -> rideable(entity);
            case "movement" -> new JsObject() {
                {
                    read("currentValue", () -> (double) entity.getMovementSpeed());
                    read("defaultValue", () -> (double) entity.getMovementSpeedDefault());
                }
            };
            case "is_baby" -> entity.isBaby() ? new JsObject() {
            } : null;
            case "onfire" -> entity.isOnFire() ? new JsObject() {
                {
                    read("onFireTicksRemaining", () -> entity.fireTicks);
                }
            } : null;
            case "scale" -> new JsObject() {
                {
                    write("value", () -> (double) entity.getScale(),
                            value -> entity.setScale((float) Js.number(value, entity.getScale())));
                }
            };
            case "variant" -> new JsObject() {
                {
                    read("value", () -> dataInt(entity, ActorDataTypes.VARIANT));
                }
            };
            case "mark_variant" -> new JsObject() {
                {
                    read("value", () -> dataInt(entity, ActorDataTypes.MARK_VARIANT));
                }
            };
            case "leashable" -> new JsObject() {
                {
                    read("isLeashed", () -> Boolean.FALSE);
                    call("leash", arguments -> Boolean.FALSE);
                    action("unleash", arguments -> {
                    });
                }
            };
            case "tameable" -> new JsObject() {
                {
                    read("isTamed", entity::isTamed);
                    call("tame", arguments -> {
                        entity.setTamed(true);
                        return Boolean.TRUE;
                    });
                }
            };
            case "type_family" -> new JsObject() {
                {
                    call("hasTypeFamily", arguments -> {
                        String family = Js.string(Js.arg(arguments, 0), null);
                        Set<String> families = entity.typeFamily();
                        return family != null && families != null && families.contains(family);
                    });
                    call("getTypeFamilies", arguments -> {
                        Set<String> families = entity.typeFamily();
                        return JsArray.of(families == null ? List.of() : List.copyOf(families));
                    });
                }
            };
            default -> null;
        };
    }

    public static List<String> entityComponentIds(Entity entity) {
        List<String> present = new ArrayList<>();
        for (String id : ENTITY_COMPONENTS) {
            if (entity(entity, id) != null) {
                present.add(id);
            }
        }
        return present;
    }

    private static int dataInt(Entity entity,
                               org.cloudburstmc.protocol.bedrock.data.actor.ActorDataType<Integer> type) {
        Integer value = entity.getDataProperty(type);
        return value == null ? 0 : value;
    }

    private static JsObject rideable(Entity entity) {
        RideableComponent component = entity.getComponentRideable();
        if (component == null) {
            return null;
        }
        return new JsObject() {
            {
                read("seatCount", component::seatCount);
                read("controllingSeat", component::controllingSeat);
                read("crouchingSkipInteract", component::crouchingSkipInteract);
                read("interactText", component::interactText);
                read("pullInEntities", component::pullInEntities);
                read("riderCanInteract", component::riderCanInteract);
                read("familyTypes", () -> JsArray.of(List.copyOf(component.familyTypes())));
                read("seats", () -> {
                    List<Object> seats = new ArrayList<>();
                    for (RideableComponent.Seat seat : component.seats()) {
                        seats.add(new JsObject() {
                            {
                                read("minRiderCount", seat::minRiderCount);
                                read("maxRiderCount", seat::maxRiderCount);
                                read("position", () -> Js.location(new org.powernukkitx.math.Vector3(
                                        seat.position().x, seat.position().y, seat.position().z)));
                            }
                        });
                    }
                    return JsArray.of(seats);
                });
                call("getRiders", arguments -> JsArray.of(JsEntity.wrapAll(entity.getPassengers())));
                call("addRider", arguments -> {
                    Entity rider = JsEntity.unwrap(Js.arg(arguments, 0));
                    return rider != null && entity.mountEntity(rider, false);
                });
                call("ejectRider", arguments -> {
                    Entity rider = JsEntity.unwrap(Js.arg(arguments, 0));
                    return rider != null && entity.dismountEntity(rider);
                });
                action("ejectRiders", arguments -> {
                    for (Entity rider : List.copyOf(entity.getPassengers())) {
                        entity.dismountEntity(rider);
                    }
                });
            }
        };
    }

    private static JsObject health(EntityLiving living) {
        return new JsObject() {
            {
                read("currentValue", () -> (double) living.getHealthCurrent());
                read("effectiveMax", () -> (double) living.getHealthMax());
                read("effectiveMin", () -> 0.0);
                read("defaultValue", () -> (double) living.getHealthMax());
                action("setCurrentValue", arguments ->
                        living.setHealthCurrent((float) Js.number(Js.arg(arguments, 0), living.getHealthCurrent())));
                action("resetToMaxValue", arguments -> living.setHealthCurrent(living.getHealthMax()));
                action("resetToMinValue", arguments -> living.setHealthCurrent(0));
            }
        };
    }

    private static JsObject inventory(Entity entity) {
        Inventory inventory = inventoryOf(entity);
        if (inventory == null) {
            return null;
        }
        return new JsObject() {
            {
                read("container", () -> new JsContainer(inventory));
                read("inventorySize", inventory::getSize);
                read("canBeSiphonedFrom", () -> Boolean.FALSE);
                read("private", () -> Boolean.FALSE);
                read("restrictToOwner", () -> Boolean.FALSE);
            }
        };
    }

    private static Inventory inventoryOf(Entity entity) {
        if (entity instanceof Player player) {
            return player.getInventory();
        }
        if (entity instanceof org.powernukkitx.inventory.EntityInventoryHolder holder) {
            return holder.getEquipmentInventory();
        }
        return null;
    }

    private static JsObject equippable(Entity entity) {
        if (!(entity instanceof Player player)) {
            return null;
        }
        return new JsObject() {
            {
                call("getEquipment", arguments -> {
                    Item item = equipmentOf(player, Js.string(Js.arg(arguments, 0), "Mainhand"));
                    return item == null || item.isNull() ? null : new JsItemStack(item);
                });
                call("getEquipmentSlot", arguments -> {
                    Item item = equipmentOf(player, Js.string(Js.arg(arguments, 0), "Mainhand"));
                    return item == null || item.isNull() ? null : new JsItemStack(item);
                });
                call("setEquipment", arguments -> {
                    String slot = Js.string(Js.arg(arguments, 0), "Mainhand");
                    Item item = JsItemStack.itemOf(Js.arg(arguments, 1));
                    return setEquipment(player, slot, item == null ? Item.AIR : item);
                });
            }
        };
    }

    private static Item equipmentOf(Player player, String slot) {
        return switch (slot.toLowerCase(Locale.ROOT)) {
            case "mainhand" -> player.getInventory().getItemInMainHand();
            case "offhand" -> player.getInventory().getItemInOffhand();
            case "head" -> player.getInventory().getHelmet();
            case "chest" -> player.getInventory().getChestplate();
            case "legs" -> player.getInventory().getLeggings();
            case "feet" -> player.getInventory().getBoots();
            default -> null;
        };
    }

    private static boolean setEquipment(Player player, String slot, Item item) {
        return switch (slot.toLowerCase(Locale.ROOT)) {
            case "mainhand" -> player.getInventory().setItemInMainHand(item);
            case "offhand" -> player.getOffhandInventory().setItem(0, item);
            case "head" -> player.getInventory().setHelmet(item);
            case "chest" -> player.getInventory().setChestplate(item);
            case "legs" -> player.getInventory().setLeggings(item);
            case "feet" -> player.getInventory().setBoots(item);
            default -> false;
        };
    }

    public static Object item(Item item, String id) {
        return switch (normalize(id)) {
            case "durability" -> item.getMaxDurability() <= 0 ? null : new JsObject() {
                {
                    write("damage", item::getDamage,
                            value -> item.setDamage(Js.integer(value, item.getDamage())));
                    read("maxDurability", item::getMaxDurability);
                    call("getDamageChance", arguments -> 100);
                }
            };
            case "food" -> item.isEdible() ? new JsObject() {
            } : null;
            case "enchantable" -> new JsObject() {
                {
                    call("getEnchantments", arguments -> fr.linesia.addonbridge.script.JsArray.empty());
                    call("hasEnchantment", arguments -> Boolean.FALSE);
                }
            };
            default -> null;
        };
    }
}
