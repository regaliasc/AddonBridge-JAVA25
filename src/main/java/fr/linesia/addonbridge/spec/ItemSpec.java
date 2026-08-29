package fr.linesia.addonbridge.spec;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.json.NbtJson;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.customitem.CustomItem;
import org.powernukkitx.item.customitem.CustomItemDefinition;
import org.powernukkitx.item.customitem.data.CreativeCategory;
import org.powernukkitx.item.customitem.data.Offset;
import org.powernukkitx.item.customitem.data.RenderOffsets;
import org.powernukkitx.item.utils.RepairEntry;
import org.powernukkitx.item.utils.ShooterAmmo;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class ItemSpec {

    private static final Set<String> BUILDER_HANDLED = Set.of(
            "minecraft:icon",
            "minecraft:display_name",
            "minecraft:max_stack_size",
            "minecraft:damage",
            "minecraft:durability",
            "minecraft:enchantable",
            "minecraft:wearable",
            "minecraft:hand_equipped",
            "minecraft:allow_off_hand",
            "minecraft:foil",
            "minecraft:glint",
            "minecraft:should_despawn",
            "minecraft:stacked_by_data",
            "minecraft:can_destroy_in_creative",
            "minecraft:liquid_clipped",
            "minecraft:tags",
            "minecraft:repairable",
            "minecraft:food",
            "minecraft:use_animation",
            "minecraft:use_modifiers",
            "minecraft:cooldown",
            "minecraft:fuel",
            "minecraft:block_placer",
            "minecraft:shooter",
            "minecraft:throwable",
            "minecraft:armor",
            "minecraft:render_offsets",
            "minecraft:mining_speed",
            "minecraft:creative_category");

    private final String source;
    private final String identifier;
    private final JsonObject description;
    private final JsonObject components;
    private LoadOptions options;
    private String creativeGroupOverride;
    private final List<String> warnings = new ArrayList<>();

    private ItemSpec(String source, String identifier, JsonObject description, JsonObject components,
                     LoadOptions options) {
        this.source = source;
        this.identifier = identifier;
        this.description = description;
        this.components = components;
        this.options = options;
    }

    public static ItemSpec parse(String source, JsonObject root, LoadOptions options) {
        JsonObject item = Json.obj(root, "minecraft:item");
        if (item == null) {
            return null;
        }
        JsonObject description = Json.obj(item, "description");
        String identifier = Json.string(description, "identifier", null);
        if (identifier == null || !identifier.contains(":")) {
            return null;
        }
        JsonObject components = Json.obj(item, "components");
        return new ItemSpec(source, identifier, description,
                components == null ? new JsonObject() : components, options);
    }

    public void applyCreativeGroup(String group) {
        this.creativeGroupOverride = group;
    }

    public void applyOptions(LoadOptions options) {
        this.options = options;
    }

    public String identifier() {
        return identifier;
    }

    public String source() {
        return source;
    }

    public List<String> warnings() {
        return warnings;
    }

    public String projectileEntity() {
        JsonObject projectile = Json.obj(components, "minecraft:projectile");
        return projectile == null ? null : Json.string(projectile, "projectile_entity", null);
    }

    public float projectilePower() {
        JsonObject projectile = Json.obj(components, "minecraft:projectile");
        Float power = projectile == null ? null : Json.decimal(projectile, "power");
        return power == null ? 2.5f : power;
    }

    public List<String> customComponents() {
        List<String> names = new ArrayList<>(Json.strings(components.get("minecraft:custom_components")));
        for (var entry : components.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("minecraft:") && key.contains(":") && !names.contains(key)) {
                names.add(key);
            }
        }
        return names;
    }

    public String displayName() {
        return Components.asString(components.get("minecraft:display_name"));
    }

    public String creativeCategory() {
        JsonObject menu = Json.obj(description, "menu_category");
        String category = Json.string(menu, "category", null);
        if (category == null) {
            JsonObject legacy = Json.obj(components, "minecraft:creative_category");
            category = legacy == null ? null : Json.string(legacy, "category", null);
        }
        return category == null ? "items" : category;
    }

    public String creativeGroup() {
        JsonObject menu = Json.obj(description, "menu_category");
        String group = Json.string(menu, "group", null);
        if (group == null) {
            JsonObject legacy = Json.obj(components, "minecraft:creative_category");
            group = legacy == null ? null : Json.string(legacy, "group", null);
        }
        return group == null ? "" : group;
    }

    public String icon() {
        return Components.texture(components.get("minecraft:icon"));
    }

    public String wearableSlot() {
        JsonObject wearable = Json.obj(components, "minecraft:wearable");
        String slot = wearable == null ? null : Json.string(wearable, "slot", null);
        return slot != null ? slot : armorSlotFromEnchantable();
    }

    public JsonObject digger() {
        return Json.obj(components, "minecraft:digger");
    }

    public <T extends Item & CustomItem> CustomItemDefinition build(T item) {
        CustomItemDefinition.SimpleBuilder builder = CustomItemDefinition.simpleBuilder(item);
        applyMenuCategory(builder);
        applyComponents(builder);
        return builder.customBuild(nbt -> applyRawComponents(nbt.getCompound("components")));
    }

    private void applyMenuCategory(CustomItemDefinition.SimpleBuilder builder) {
        if (!options.creativeMenu()) {
            safe("menu_category", () -> builder.creativeCategory(CreativeCategory.NONE));
            return;
        }
        JsonObject menu = Json.obj(description, "menu_category");
        CreativeCategory category = Components.category(creativeCategory());
        safe("menu_category", () -> builder.creativeCategory(category == null ? CreativeCategory.ITEMS : category));
        String group = creativeGroupOverride != null ? creativeGroupOverride : creativeGroup();
        if (!group.isBlank()) {
            safe("menu_category.group", () -> builder.creativeGroup(group));
        }
        Boolean hidden = Json.bool(menu, "is_hidden_in_commands");
        if (hidden != null) {
            safe("is_hidden_in_commands", () -> builder.isHiddenInCommands(hidden));
        }
    }

    private void applyComponents(CustomItemDefinition.SimpleBuilder builder) {
        String texture = Components.texture(components.get("minecraft:icon"));
        if (texture != null && !texture.isBlank()) {
            safe("icon", () -> builder.texture(texture));
        }

        String name = Components.asString(components.get("minecraft:display_name"));
        if (name != null && !name.isBlank()) {
            safe("display_name", () -> builder.name(name));
        }

        Integer stackSize = Components.asInt(components.get("minecraft:max_stack_size"));
        if (stackSize != null && stackSize > 0) {
            safe("max_stack_size", () -> builder.maxStackSize(Math.min(64, stackSize)));
        }

        Integer damage = Components.asInt(components.get("minecraft:damage"));
        if (damage != null) {
            safe("damage", () -> builder.damage(Math.max(0, damage)));
        }

        applyDurability(builder);
        applyEnchantable(builder);
        applyWearable(builder);
        applyFlags(builder);
        applyTags(builder);
        applyRepairable(builder);
        applyFood(builder);
        applyUsage(builder);
        applyFuel(builder);
        applyBlockPlacer(builder);
        applyShooter(builder);
        applyThrowable(builder);
        applyRenderOffsets(builder);
        applyMiningSpeed(builder);
    }

    private void applyDurability(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject durability = Json.obj(components, "minecraft:durability");
        if (durability == null) {
            return;
        }
        Integer max = Json.integer(durability, "max_durability");
        if (max == null || max <= 0) {
            return;
        }
        JsonObject chance = Json.obj(durability, "damage_chance");
        Integer min = chance == null ? null : Json.integer(chance, "min");
        Integer maxChance = chance == null ? null : Json.integer(chance, "max");
        if (min != null && maxChance != null) {
            safe("durability", () -> builder.durability(max, min, maxChance));
        } else {
            safe("durability", () -> builder.durability(max));
        }
    }

    private void applyEnchantable(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject enchantable = Json.obj(components, "minecraft:enchantable");
        if (enchantable == null) {
            return;
        }
        String slot = Json.string(enchantable, "slot", null);
        Integer value = Json.integer(enchantable, "value");
        if (slot != null) {
            safe("enchantable", () -> builder.enchantable(slot, value == null ? 0 : value));
        }
    }

    private void applyWearable(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject wearable = Json.obj(components, "minecraft:wearable");
        JsonObject armor = Json.obj(components, "minecraft:armor");
        if (wearable == null && armor == null) {
            return;
        }
        String slot = wearable == null ? null : Json.string(wearable, "slot", null);
        if (slot == null) {
            slot = armorSlotFromEnchantable();
        }
        if (slot == null) {
            return;
        }
        Integer protection = wearable == null ? null : Json.integer(wearable, "protection");
        if (protection == null && armor != null) {
            protection = Json.integer(armor, "protection");
        }
        Boolean hides = wearable == null ? null : Json.bool(wearable, "hides_player_location");
        String resolved = slot;
        int points = protection == null ? 0 : protection;
        safe("wearable", () -> builder.wearable(resolved, points, hides != null && hides));
    }

    private String armorSlotFromEnchantable() {
        JsonObject enchantable = Json.obj(components, "minecraft:enchantable");
        String slot = enchantable == null ? null : Json.string(enchantable, "slot", null);
        if (slot == null) {
            return null;
        }
        return switch (slot.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "armor_head", "cosmetic_head", "head", "helmet" -> "slot.armor.head";
            case "armor_torso", "chestplate", "torso" -> "slot.armor.chest";
            case "armor_legs", "leggings" -> "slot.armor.legs";
            case "armor_feet", "boots" -> "slot.armor.feet";
            default -> null;
        };
    }

    private void applyRenderOffsets(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject offsets = Json.obj(components, "minecraft:render_offsets");
        if (offsets == null) {
            return;
        }
        JsonObject main = Json.obj(offsets, "main_hand");
        JsonObject off = Json.obj(offsets, "off_hand");
        Offset mainFirst = offsetOf(main, "first_person");
        Offset mainThird = offsetOf(main, "third_person");
        Offset offFirst = offsetOf(off, "first_person");
        Offset offThird = offsetOf(off, "third_person");
        if (mainFirst == null && mainThird == null && offFirst == null && offThird == null) {
            return;
        }
        safe("render_offsets", () -> builder.renderOffsets(
                new RenderOffsets(mainFirst, mainThird, offFirst, offThird)));
    }

    private static Offset offsetOf(JsonObject hand, String view) {
        JsonObject source = hand == null ? null : Json.obj(hand, view);
        if (source == null) {
            return null;
        }
        Offset offset = Offset.builder();
        float[] position = Json.floats(source.get("position"), 3);
        float[] rotation = Json.floats(source.get("rotation"), 3);
        float[] scale = Json.floats(source.get("scale"), 3);
        if (position != null) {
            offset.position(position[0], position[1], position[2]);
        }
        if (rotation != null) {
            offset.rotation(rotation[0], rotation[1], rotation[2]);
        }
        if (scale != null) {
            offset.scale(scale[0], scale[1], scale[2]);
        }
        return position == null && rotation == null && scale == null ? null : offset;
    }

    private void applyMiningSpeed(CustomItemDefinition.SimpleBuilder builder) {
        Float speed = Components.asFloat(components.get("minecraft:mining_speed"));
        if (speed != null && speed > 0) {
            safe("mining_speed", () -> builder.miningSpeed(speed));
        }
    }

    private void applyFlags(CustomItemDefinition.SimpleBuilder builder) {
        flag("minecraft:hand_equipped", builder::handEquipped);
        flag("minecraft:allow_off_hand", builder::allowOffHand);
        flag("minecraft:foil", builder::glint);
        flag("minecraft:glint", builder::glint);
        flag("minecraft:should_despawn", builder::shouldDespawn);
        flag("minecraft:stacked_by_data", builder::stackedByData);
        flag("minecraft:can_destroy_in_creative", builder::canDestroyInCreative);
    }

    private void flag(String key, java.util.function.Consumer<Boolean> setter) {
        Boolean value = Components.asBool(components.get(key));
        if (value != null) {
            safe(key, () -> setter.accept(value));
        }
    }

    private void applyTags(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject tags = Json.obj(components, "minecraft:tags");
        List<String> values = Json.strings(tags == null ? components.get("minecraft:tags") : tags.get("tags"));
        if (!values.isEmpty()) {
            safe("tags", () -> builder.tag(values.toArray(new String[0])));
        }
    }

    private void applyRepairable(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject repairable = Json.obj(components, "minecraft:repairable");
        JsonArray entries = repairable == null ? null : Json.array(repairable, "repair_items");
        if (entries == null) {
            return;
        }
        List<RepairEntry> repairs = new ArrayList<>();
        for (JsonElement element : entries) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject entry = element.getAsJsonObject();
            List<String> ids = new ArrayList<>();
            for (String id : Json.strings(entry.get("items"))) {
                ids.add(id);
            }
            JsonArray objects = Json.array(entry, "items");
            if (objects != null) {
                for (JsonElement candidate : objects) {
                    if (candidate.isJsonObject()) {
                        String id = Json.string(candidate.getAsJsonObject(), "name", null);
                        if (id != null) {
                            ids.add(id);
                        }
                    }
                }
            }
            if (ids.isEmpty()) {
                continue;
            }
            RepairEntry repair = RepairEntry.set(ids.toArray(new String[0]));
            JsonElement amount = entry.get("repair_amount");
            Float numeric = Components.asFloat(amount);
            if (numeric != null) {
                repair.amount(numeric);
            } else {
                String expression = Components.asString(amount);
                if (expression != null) {
                    repair.amountExpr(expression);
                }
            }
            repairs.add(repair);
        }
        if (!repairs.isEmpty()) {
            safe("repairable", () -> builder.repairable(repairs.toArray(new RepairEntry[0])));
        }
    }

    private void applyFood(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject food = Json.obj(components, "minecraft:food");
        if (food == null) {
            return;
        }
        Boolean alwaysEat = Json.bool(food, "can_always_eat");
        Integer nutrition = Json.integer(food, "nutrition");
        float saturation = Components.saturation(food.get("saturation_modifier"));
        String converts = Json.string(food, "using_converts_to", null);
        safe("food", () -> builder.food(alwaysEat != null && alwaysEat,
                nutrition == null ? 0 : nutrition, saturation, converts == null ? "" : converts));
    }

    private void applyUsage(CustomItemDefinition.SimpleBuilder builder) {
        String animation = Components.asString(components.get("minecraft:use_animation"));
        if (animation != null && !animation.isBlank()) {
            safe("use_animation", () -> builder.useAnimation(animation));
        }
        JsonObject modifiers = Json.obj(components, "minecraft:use_modifiers");
        if (modifiers != null) {
            Float movement = Json.decimal(modifiers, "movement_modifier");
            Float duration = Json.decimal(modifiers, "use_duration");
            safe("use_modifiers", () -> builder.useModifiers(
                    movement == null ? 1.0f : movement,
                    duration == null ? 0.0f : duration));
        }
        JsonObject cooldown = Json.obj(components, "minecraft:cooldown");
        if (cooldown != null) {
            String category = Json.string(cooldown, "category", null);
            Float duration = Json.decimal(cooldown, "duration");
            if (category != null && duration != null) {
                safe("cooldown", () -> builder.cooldown(category, duration));
            }
        }
    }

    private void applyFuel(CustomItemDefinition.SimpleBuilder builder) {
        JsonElement fuel = components.get("minecraft:fuel");
        Float duration = fuel != null && fuel.isJsonObject()
                ? Json.decimal(fuel.getAsJsonObject(), "duration")
                : Components.asFloat(fuel);
        if (duration != null && duration > 0) {
            safe("fuel", () -> builder.fuel(duration));
        }
    }

    private void applyBlockPlacer(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject placer = Json.obj(components, "minecraft:block_placer");
        if (placer == null) {
            return;
        }
        String block = Json.string(placer, "block", null);
        if (block == null) {
            JsonObject nested = Json.obj(placer, "block");
            block = nested == null ? null : Json.string(nested, "name", null);
        }
        if (block == null) {
            return;
        }
        List<String> useOn = new ArrayList<>(Json.strings(placer.get("use_on")));
        JsonArray raw = Json.array(placer, "use_on");
        if (raw != null) {
            for (JsonElement element : raw) {
                if (element.isJsonObject()) {
                    String name = Json.string(element.getAsJsonObject(), "name", null);
                    if (name != null) {
                        useOn.add(name);
                    }
                }
            }
        }
        String target = block;
        safe("block_placer", () -> builder.blockPlacer(target, useOn.toArray(new String[0])));
    }

    private void applyShooter(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject shooter = Json.obj(components, "minecraft:shooter");
        if (shooter == null) {
            return;
        }
        Float maxDraw = Json.decimal(shooter, "max_draw_duration");
        Boolean scale = Json.bool(shooter, "scale_power_by_draw_duration");
        Boolean chargeOnDraw = Json.bool(shooter, "charge_on_draw");
        List<ShooterAmmo> ammo = new ArrayList<>();
        JsonArray ammunition = Json.array(shooter, "ammunition");
        if (ammunition != null) {
            for (JsonElement element : ammunition) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject entry = element.getAsJsonObject();
                String id = Json.string(entry, "item", null);
                if (id == null) {
                    JsonObject nested = Json.obj(entry, "item");
                    id = nested == null ? null : Json.string(nested, "name", null);
                }
                if (id == null) {
                    continue;
                }
                ShooterAmmo entryAmmo = ShooterAmmo.set(id);
                Boolean offhand = Json.bool(entry, "use_offhand");
                Boolean search = Json.bool(entry, "search_inventory");
                Boolean creative = Json.bool(entry, "use_in_creative");
                if (offhand != null) {
                    entryAmmo.useOffhand(offhand);
                }
                if (search != null) {
                    entryAmmo.searchInventory(search);
                }
                if (creative != null) {
                    entryAmmo.useInCreative(creative);
                }
                ammo.add(entryAmmo);
            }
        }
        safe("shooter", () -> builder.shooter(maxDraw == null ? 0f : maxDraw,
                scale == null || scale, chargeOnDraw != null && chargeOnDraw,
                ammo.toArray(new ShooterAmmo[0])));
    }

    private void applyThrowable(CustomItemDefinition.SimpleBuilder builder) {
        JsonObject throwable = Json.obj(components, "minecraft:throwable");
        if (throwable == null) {
            return;
        }
        Boolean swing = Json.bool(throwable, "do_swing_animation");
        Float launchScale = Json.decimal(throwable, "launch_power_scale");
        Float maxDraw = Json.decimal(throwable, "max_draw_duration");
        Float maxLaunch = Json.decimal(throwable, "max_launch_power");
        Float minDraw = Json.decimal(throwable, "min_draw_duration");
        Boolean scale = Json.bool(throwable, "scale_power_by_draw_duration");
        safe("throwable", () -> builder.throwable(swing != null && swing,
                launchScale == null ? 1f : Math.max(0f, launchScale),
                maxDraw == null ? 0f : Math.max(0f, maxDraw),
                maxLaunch == null ? 1f : Math.max(0f, maxLaunch),
                minDraw == null ? 0f : Math.max(0f, minDraw),
                scale != null && scale));
    }

    private void applyRawComponents(CompoundTag target) {
        if (target == null) {
            return;
        }
        JsonObject digger = Json.obj(components, "minecraft:digger");
        if (digger != null) {
            safe("digger", () -> target.put("minecraft:digger",
                    NbtJson.toCompound(normalizedDigger(digger))));
        }
        if (!options.passthroughComponents()) {
            return;
        }
        for (var entry : components.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("minecraft:") || "minecraft:custom_components".equals(key)) {
                continue;
            }
            if (BUILDER_HANDLED.contains(key) || "minecraft:digger".equals(key) || target.contains(key)) {
                continue;
            }
            safe(key, () -> {
                Tag tag = NbtJson.toTag(entry.getValue());
                if (tag != null) {
                    target.put(key, tag);
                }
            });
        }
    }

    private static JsonObject normalizedDigger(JsonObject digger) {
        JsonArray speeds = Json.array(digger, "destroy_speeds");
        if (speeds == null) {
            return digger;
        }
        JsonObject copy = new JsonObject();
        for (var entry : digger.entrySet()) {
            copy.add(entry.getKey(), entry.getValue());
        }
        JsonArray normalized = new JsonArray();
        for (JsonElement element : speeds) {
            if (!element.isJsonObject()) {
                normalized.add(element);
                continue;
            }
            JsonObject rule = element.getAsJsonObject();
            String name = Components.asString(rule.get("block"));
            if (name == null) {
                normalized.add(rule);
                continue;
            }
            JsonObject rewritten = new JsonObject();
            for (var entry : rule.entrySet()) {
                rewritten.add(entry.getKey(), entry.getValue());
            }
            JsonObject block = new JsonObject();
            block.addProperty("name", name);
            rewritten.add("block", block);
            normalized.add(rewritten);
        }
        copy.add("destroy_speeds", normalized);
        return copy;
    }

    private void safe(String component, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            warnings.add(identifier + " -> " + component + " skipped (" + e.getMessage() + ")");
        }
    }
}
