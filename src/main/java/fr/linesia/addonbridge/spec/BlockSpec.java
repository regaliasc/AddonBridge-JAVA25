package fr.linesia.addonbridge.spec;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import org.powernukkitx.block.BlockProperties;
import org.powernukkitx.block.customblock.CustomBlock;
import org.powernukkitx.block.customblock.CustomBlockDefinition;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.block.property.type.BlockPropertyType;
import org.powernukkitx.block.property.type.BooleanPropertyType;
import org.powernukkitx.block.property.type.IntPropertyType;
import org.powernukkitx.item.ItemTool;
import org.powernukkitx.item.customitem.data.CreativeCategory;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.nbt.tag.StringTag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BlockSpec {

    private static final String TAG_PREFIX = "tag:";
    private static final double UNBREAKABLE_HARDNESS = 1_000_000.0;

    private static final Set<String> CLIENT_FACING = Set.of(
            "minecraft:geometry",
            "minecraft:material_instances",
            "minecraft:collision_box",
            "minecraft:selection_box",
            "minecraft:transformation",
            "minecraft:unit_cube",
            "minecraft:display_name",
            "minecraft:friction",
            "minecraft:light_emission",
            "minecraft:light_dampening",
            "minecraft:map_color",
            "minecraft:destructible_by_mining",
            "minecraft:destructible_by_explosion",
            "minecraft:crafting_table");

    private static final Set<String> BUILDER_HANDLED = Set.of(
            "minecraft:display_name",
            "minecraft:friction",
            "minecraft:light_emission",
            "minecraft:light_dampening",
            "minecraft:destructible_by_mining",
            "minecraft:destructible_by_explosion",
            "minecraft:map_color",
            "minecraft:collision_box",
            "minecraft:selection_box",
            "minecraft:geometry");

    private final String source;
    private final String identifier;
    private final JsonObject description;
    private final JsonObject components;
    private final JsonArray permutations;
    private LoadOptions options;
    private String creativeGroupOverride;
    private final boolean facesPlacer;
    private final BlockProperties properties;
    private final List<String> blockTags;
    private final List<String> warnings = new ArrayList<>();

    private BlockSpec(String source, String identifier, JsonObject description, JsonObject components,
                      JsonArray permutations, LoadOptions options, boolean facesPlacer,
                      BlockProperties properties, List<String> blockTags) {
        this.source = source;
        this.identifier = identifier;
        this.description = description;
        this.components = components;
        this.permutations = permutations;
        this.options = options;
        this.facesPlacer = facesPlacer;
        this.properties = properties;
        this.blockTags = blockTags;
    }

    public static BlockSpec parse(String source, JsonObject root, LoadOptions options, EnumStateFactory enums) {
        JsonObject block = Json.obj(root, "minecraft:block");
        if (block == null) {
            return null;
        }
        JsonObject description = Json.obj(block, "description");
        String identifier = Json.string(description, "identifier", null);
        if (identifier == null || !identifier.contains(":")) {
            return null;
        }
        JsonObject components = Json.obj(block, "components");
        if (components == null) {
            components = new JsonObject();
        }

        List<String> warnings = new ArrayList<>();
        Set<BlockPropertyType<?>> types = new LinkedHashSet<>();
        readStates(description, types, warnings, identifier, enums);
        boolean facesPlacer = options.applyPlacementTraits() && readTraits(description, types);

        BlockProperties properties = new BlockProperties(identifier, types.toArray(new BlockPropertyType<?>[0]));

        List<String> tags = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : components.entrySet()) {
            if (entry.getKey().startsWith(TAG_PREFIX)) {
                tags.add(entry.getKey().substring(TAG_PREFIX.length()));
            }
        }

        BlockSpec spec = new BlockSpec(source, identifier, description, components,
                Json.array(block, "permutations"), options, facesPlacer, properties, tags);
        spec.warnings.addAll(warnings);
        return spec;
    }

    private static void readStates(JsonObject description, Set<BlockPropertyType<?>> types,
                                   List<String> warnings, String identifier, EnumStateFactory enums) {
        JsonObject states = Json.obj(description, "states");
        for (Map.Entry<String, JsonElement> entry : Json.entries(states)) {
            String name = entry.getKey();
            JsonElement raw = entry.getValue();
            if (raw.isJsonObject()) {
                JsonObject range = Json.obj(raw.getAsJsonObject(), "values");
                Integer min = range == null ? null : Json.integer(range, "min");
                Integer max = range == null ? null : Json.integer(range, "max");
                if (min != null && max != null && max >= min) {
                    types.add(IntPropertyType.of(name, min, max, min));
                } else {
                    warnings.add(identifier + " -> state " + name + " unsupported");
                }
                continue;
            }
            if (!raw.isJsonArray() || raw.getAsJsonArray().isEmpty()) {
                warnings.add(identifier + " -> state " + name + " vide");
                continue;
            }
            JsonArray values = raw.getAsJsonArray();
            JsonElement first = values.get(0);
            if (first.isJsonPrimitive() && first.getAsJsonPrimitive().isBoolean()) {
                types.add(BooleanPropertyType.of(name, false));
                continue;
            }
            if (Json.isNumber(first)) {
                int min = Integer.MAX_VALUE;
                int max = Integer.MIN_VALUE;
                for (JsonElement value : values) {
                    if (!Json.isNumber(value)) {
                        continue;
                    }
                    min = Math.min(min, value.getAsInt());
                    max = Math.max(max, value.getAsInt());
                }
                if (min <= max) {
                    types.add(IntPropertyType.of(name, min, max, min));
                }
                continue;
            }
            BlockPropertyType<?> enumType = enums.create(name, Json.strings(values));
            if (enumType != null) {
                types.add(enumType);
            } else {
                warnings.add(identifier + " -> string state " + name + " cannot be converted to an enum");
            }
        }
    }

    private static boolean readTraits(JsonObject description, Set<BlockPropertyType<?>> types) {
        JsonObject traits = Json.obj(description, "traits");
        boolean facesPlacer = false;
        for (Map.Entry<String, JsonElement> entry : Json.entries(traits)) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            List<String> enabled = Json.strings(entry.getValue().getAsJsonObject().get("enabled_states"));
            for (String state : enabled) {
                switch (state) {
                    case "minecraft:cardinal_direction" -> {
                        types.add(CommonBlockProperties.MINECRAFT_CARDINAL_DIRECTION);
                        facesPlacer = true;
                    }
                    case "minecraft:facing_direction" -> types.add(CommonBlockProperties.MINECRAFT_FACING_DIRECTION);
                    case "minecraft:block_face" -> types.add(CommonBlockProperties.MINECRAFT_BLOCK_FACE);
                    case "minecraft:vertical_half" -> types.add(CommonBlockProperties.MINECRAFT_VERTICAL_HALF);
                    default -> {
                    }
                }
            }
        }
        return facesPlacer;
    }

    public void applyCreativeGroup(String group) {
        this.creativeGroupOverride = group;
    }

    public void applyOptions(LoadOptions options) {
        this.options = options;
    }

    public String creativeCategory() {
        String category = Json.string(Json.obj(description, "menu_category"), "category", null);
        return category == null ? "construction" : category;
    }

    public String creativeGroup() {
        String group = Json.string(Json.obj(description, "menu_category"), "group", null);
        return group == null ? "" : group;
    }

    public String identifier() {
        return identifier;
    }

    public String source() {
        return source;
    }

    public BlockProperties properties() {
        return properties;
    }

    public boolean facesPlacer() {
        return facesPlacer;
    }

    public List<String> warnings() {
        return warnings;
    }

    public String displayName() {
        return Components.asString(components.get("minecraft:display_name"));
    }

    public List<String> customComponents() {
        List<String> names = new ArrayList<>();
        for (String name : Json.strings(components.get("minecraft:custom_components"))) {
            names.add(name);
        }
        for (Map.Entry<String, JsonElement> entry : components.entrySet()) {
            String key = entry.getKey();
            if (!key.startsWith("minecraft:") && !key.startsWith(TAG_PREFIX)
                    && key.contains(":") && !names.contains(key)) {
                names.add(key);
            }
        }
        return names;
    }

    public String geometry() {
        JsonElement value = components.get("minecraft:geometry");
        String direct = Components.asString(value);
        if (direct != null) {
            return direct;
        }
        return value != null && value.isJsonObject()
                ? Json.string(value.getAsJsonObject(), "identifier", null) : null;
    }

    public List<String> materialTextures() {
        List<String> textures = new ArrayList<>();
        JsonObject materials = Json.obj(components, "minecraft:material_instances");
        for (Map.Entry<String, JsonElement> entry : Json.entries(materials)) {
            if (!entry.getValue().isJsonObject()) {
                continue;
            }
            String texture = Json.string(entry.getValue().getAsJsonObject(), "texture", null);
            if (texture != null && !textures.contains(texture)) {
                textures.add(texture);
            }
        }
        return textures;
    }

    public String lootTable() {
        if (!options.lootTables()) {
            return null;
        }
        JsonElement loot = components.get("minecraft:loot");
        String direct = Components.asString(loot);
        if (direct != null) {
            return direct;
        }
        return loot != null && loot.isJsonObject()
                ? Json.string(loot.getAsJsonObject(), "table", null)
                : null;
    }

    public double hardness() {
        float seconds = BlockComponents.miningSeconds(components.get("minecraft:destructible_by_mining"));
        if (seconds < 0) {
            return UNBREAKABLE_HARDNESS;
        }
        return seconds <= 0 ? 0.05 : seconds / 1.5;
    }

    public int toolType() {
        for (String tag : blockTags) {
            String suffix = tag.contains(":") ? tag.substring(tag.indexOf(':') + 1) : tag;
            switch (suffix) {
                case "is_pickaxe_item_destructible" -> {
                    return ItemTool.TYPE_PICKAXE;
                }
                case "is_axe_item_destructible" -> {
                    return ItemTool.TYPE_AXE;
                }
                case "is_shovel_item_destructible" -> {
                    return ItemTool.TYPE_SHOVEL;
                }
                case "is_hoe_item_destructible" -> {
                    return ItemTool.TYPE_HOE;
                }
                case "is_shears_item_destructible" -> {
                    return ItemTool.TYPE_SHEARS;
                }
                case "is_sword_item_destructible" -> {
                    return ItemTool.TYPE_SWORD;
                }
                default -> {
                }
            }
        }
        return ItemTool.TYPE_NONE;
    }

    public CustomBlockDefinition build(CustomBlock block) {
        CustomBlockDefinition.Builder builder = CustomBlockDefinition.builder(block);
        applyMenuCategory(builder);
        applyBuilderComponents(builder);
        if (!blockTags.isEmpty()) {
            safe("blockTags", () -> builder.blockTags(blockTags.toArray(new String[0])));
        }
        return builder.customBuild(nbt -> {
            applyExtraComponents(nbt.getCompound("components"));
            applyPermutations(nbt);
        });
    }

    private void applyMenuCategory(CustomBlockDefinition.Builder builder) {
        if (!options.creativeMenu()) {
            safe("menu_category", () -> builder.creativeCategory(CreativeCategory.NONE));
            return;
        }
        JsonObject menu = Json.obj(description, "menu_category");
        CreativeCategory category = Components.category(Json.string(menu, "category", null));
        safe("menu_category", () -> builder.creativeCategory(
                category == null ? CreativeCategory.CONSTRUCTION : category));
        String group = creativeGroupOverride != null ? creativeGroupOverride : creativeGroup();
        if (!group.isBlank()) {
            safe("menu_category.group", () -> builder.creativeGroup(group));
        }
        Boolean hidden = Json.bool(menu, "is_hidden_in_commands");
        if (hidden != null) {
            safe("is_hidden_in_commands", () -> builder.isHiddenInCommands(hidden));
        }
    }

    private void applyBuilderComponents(CustomBlockDefinition.Builder builder) {
        String name = Components.asString(components.get("minecraft:display_name"));
        if (name != null && !name.isBlank()) {
            safe("display_name", () -> builder.name(name));
        }
        Float friction = Components.asFloat(components.get("minecraft:friction"));
        if (friction != null) {
            safe("friction", () -> builder.friction(friction));
        }
        Integer emission = Components.asInt(components.get("minecraft:light_emission"));
        if (emission != null) {
            safe("light_emission", () -> builder.lightEmission(Math.max(0, Math.min(15, emission))));
        }
        Integer dampening = Components.asInt(components.get("minecraft:light_dampening"));
        if (dampening != null) {
            safe("light_dampening", () -> builder.lightDampening(Math.max(0, Math.min(15, dampening))));
        }
        if (components.has("minecraft:destructible_by_mining")) {
            float seconds = BlockComponents.miningSeconds(components.get("minecraft:destructible_by_mining"));
            safe("destructible_by_mining", () -> builder.destructibleByMining(seconds));
        }
        if (components.has("minecraft:destructible_by_explosion")) {
            int resistance = BlockComponents.explosionResistance(components.get("minecraft:destructible_by_explosion"));
            safe("destructible_by_explosion", () -> builder.destructibleByExplosion(resistance));
        }
        String color = BlockComponents.mapColor(components.get("minecraft:map_color"));
        if (color != null && color.startsWith("#")) {
            safe("map_color", () -> builder.mapColor(color));
        }
    }

    private void applyExtraComponents(CompoundTag target) {
        if (target == null) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : components.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith(TAG_PREFIX) || BUILDER_HANDLED.contains(key)) {
                continue;
            }
            if (!CLIENT_FACING.contains(key)) {
                continue;
            }
            safe(key, () -> BlockComponents.write(key, entry.getValue(), target));
        }
        if (components.has("minecraft:geometry")) {
            safe("geometry", () -> target.putCompound("minecraft:geometry",
                    BlockComponents.geometry(components.get("minecraft:geometry"))));
        }
        if (components.has("minecraft:collision_box")) {
            safe("collision_box", () -> target.putCompound("minecraft:collision_box",
                    BlockComponents.collisionBox(components.get("minecraft:collision_box"))));
        }
        if (components.has("minecraft:selection_box")) {
            safe("selection_box", () -> target.putCompound("minecraft:selection_box",
                    BlockComponents.selectionBox(components.get("minecraft:selection_box"))));
        }
    }

    private void applyPermutations(CompoundTag nbt) {
        if (permutations == null || permutations.isEmpty()) {
            return;
        }
        ListTag<CompoundTag> list = new ListTag<>();
        for (JsonElement element : permutations) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject permutation = element.getAsJsonObject();
            String condition = Json.string(permutation, "condition", "");
            JsonObject permutationComponents = Json.obj(permutation, "components");
            CompoundTag target = new CompoundTag(new LinkedHashMap<>());
            List<String> tags = new ArrayList<>();
            for (Map.Entry<String, JsonElement> entry : Json.entries(permutationComponents)) {
                String key = entry.getKey();
                if (key.startsWith(TAG_PREFIX)) {
                    tags.add(key.substring(TAG_PREFIX.length()));
                    continue;
                }
                if (!CLIENT_FACING.contains(key)) {
                    continue;
                }
                safe("permutation:" + key, () -> BlockComponents.write(key, entry.getValue(), target));
            }
            CompoundTag entry = new CompoundTag()
                    .putCompound("components", target)
                    .putString("condition", condition);
            if (!tags.isEmpty()) {
                ListTag<StringTag> tagList = new ListTag<>();
                for (String tag : tags) {
                    tagList.add(new StringTag(tag));
                }
                entry.putList("blockTags", tagList);
            }
            list.add(entry);
        }
        if (list.size() > 0) {
            nbt.putList("permutations", list);
        }
    }

    private void safe(String component, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            warnings.add(identifier + " -> " + component + " skipped (" + e.getMessage() + ")");
        }
    }
}
