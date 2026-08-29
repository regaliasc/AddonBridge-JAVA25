package fr.linesia.addonbridge.script.api;

import fr.linesia.addonbridge.script.Js;
import fr.linesia.addonbridge.script.JsObject;
import org.graalvm.polyglot.Value;
import org.powernukkitx.Player;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityLiving;
import org.powernukkitx.inventory.Inventory;
import org.powernukkitx.item.Item;

import java.util.Locale;

public final class JsComponents {

    private JsComponents() {
    }

    private static String normalize(String id) {
        String name = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
        return name.startsWith("minecraft:") ? name.substring("minecraft:".length()) : name;
    }

    public static Object entity(Entity entity, String id) {
        return switch (normalize(id)) {
            case "health" -> entity instanceof EntityLiving living ? health(living) : null;
            case "inventory" -> inventory(entity);
            case "equippable" -> entity instanceof Player player ? equippable(player) : null;
            case "movement" -> new JsObject() {
                {
                    read("currentValue", () -> (double) entity.getMovementSpeed());
                    read("defaultValue", () -> (double) entity.getMovementSpeed());
                }
            };
            case "is_baby" -> entity.isBaby() ? new JsObject() {
            } : null;
            case "type_family" -> new JsObject() {
                {
                    call("hasTypeFamily", arguments -> Boolean.FALSE);
                    call("getTypeFamilies", arguments -> fr.linesia.addonbridge.script.JsArray.empty());
                }
            };
            default -> null;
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

    private static JsObject equippable(Player player) {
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
