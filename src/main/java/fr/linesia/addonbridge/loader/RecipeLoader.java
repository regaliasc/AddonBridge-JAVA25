package fr.linesia.addonbridge.loader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.Log;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.pack.AddonPack;
import org.powernukkitx.item.Item;
import org.powernukkitx.recipe.FurnaceRecipe;
import org.powernukkitx.recipe.ShapedRecipe;
import org.powernukkitx.recipe.ShapelessRecipe;
import org.powernukkitx.recipe.descriptor.DefaultDescriptor;
import org.powernukkitx.recipe.descriptor.ItemDescriptor;
import org.powernukkitx.recipe.descriptor.ItemTagDescriptor;
import org.powernukkitx.registry.Registries;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class RecipeLoader {

    private static final String AIR = "minecraft:air";

    private final Log log;
    private final LoadReport report;
    private int netId;

    public RecipeLoader(Log log, LoadReport report) {
        this.log = log;
        this.report = report;
        this.netId = nextFreeNetId();
    }

    private static int nextFreeNetId() {
        int max = 0;
        for (int id : Registries.RECIPE.getNetworkIdRecipeMap().keySet()) {
            max = Math.max(max, id);
        }
        return max + 1;
    }

    public void load(AddonPack pack) {
        Path root = pack.root().resolve("recipes");
        if (!Files.isDirectory(root)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(root)) {
            List<Path> files = new ArrayList<>();
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .forEach(files::add);
            for (Path file : files) {
                register(file);
            }
        } catch (IOException e) {
            log.warn("Unreadable recipe folder: " + root, e);
        }
    }

    private void register(Path file) {
        JsonObject root;
        try {
            root = Json.readObject(file);
        } catch (IOException | RuntimeException e) {
            report.addFailure();
            log.warn("Unreadable recipe: " + file.getFileName(), e);
            return;
        }
        try {
            if (root.has("minecraft:recipe_shaped")) {
                shaped(root.getAsJsonObject("minecraft:recipe_shaped"));
            } else if (root.has("minecraft:recipe_shapeless")) {
                shapeless(root.getAsJsonObject("minecraft:recipe_shapeless"));
            } else if (root.has("minecraft:recipe_furnace")) {
                furnace(root.getAsJsonObject("minecraft:recipe_furnace"));
            }
        } catch (Throwable e) {
            report.addFailure();
            log.warn("Recipe not registered: " + file.getFileName(), e);
        }
    }

    private void shaped(JsonObject recipe) {
        if (!isCraftingTable(recipe)) {
            return;
        }
        List<String> pattern = Json.strings(recipe.get("pattern"));
        if (pattern.isEmpty() || pattern.size() > 3) {
            return;
        }
        int width = pattern.stream().mapToInt(String::length).max().orElse(0);
        if (width == 0 || width > 3) {
            return;
        }
        String[] shape = new String[pattern.size()];
        for (int i = 0; i < pattern.size(); i++) {
            shape[i] = pattern.get(i) + " ".repeat(width - pattern.get(i).length());
        }

        Set<Character> used = new HashSet<>();
        for (String row : shape) {
            for (char symbol : row.toCharArray()) {
                if (symbol != ' ') {
                    used.add(symbol);
                }
            }
        }

        Map<Character, ItemDescriptor> ingredients = new LinkedHashMap<>();
        JsonObject keys = Json.obj(recipe, "key");
        for (Map.Entry<String, JsonElement> entry : Json.entries(keys)) {
            if (entry.getKey().isEmpty() || !used.contains(entry.getKey().charAt(0))) {
                continue;
            }
            ItemDescriptor descriptor = descriptor(entry.getValue());
            if (descriptor == null) {
                return;
            }
            ingredients.put(entry.getKey().charAt(0), descriptor);
        }
        if (ingredients.isEmpty() || !ingredients.keySet().containsAll(used)) {
            return;
        }

        Item result = result(recipe.get("result"));
        if (result == null) {
            return;
        }
        String id = identifier(recipe, result);
        Registries.RECIPE.register(new ShapedRecipe(id, netId++, 0, result, shape, ingredients, List.of()));
        report.addRecipe();
    }

    private void shapeless(JsonObject recipe) {
        if (!isCraftingTable(recipe)) {
            return;
        }
        JsonArray raw = Json.array(recipe, "ingredients");
        if (raw == null || raw.isEmpty()) {
            return;
        }
        List<ItemDescriptor> ingredients = new ArrayList<>();
        for (JsonElement element : raw) {
            ItemDescriptor descriptor = descriptor(element);
            if (descriptor == null) {
                return;
            }
            ingredients.add(descriptor);
        }
        Item result = result(recipe.get("result"));
        if (result == null) {
            return;
        }
        String id = identifier(recipe, result);
        Registries.RECIPE.register(new ShapelessRecipe(id, netId++, 0, result, ingredients));
        report.addRecipe();
    }

    private void furnace(JsonObject recipe) {
        Item input = item(recipe.get("input"));
        Item output = result(recipe.get("output"));
        if (input == null || output == null) {
            return;
        }
        Registries.RECIPE.register(new FurnaceRecipe(identifier(recipe, output), output, input));
        report.addRecipe();
    }

    private static boolean isCraftingTable(JsonObject recipe) {
        List<String> tags = Json.strings(recipe.get("tags"));
        return tags.isEmpty() || tags.contains("crafting_table");
    }

    private static String identifier(JsonObject recipe, Item result) {
        JsonObject description = Json.obj(recipe, "description");
        String id = Json.string(description, "identifier", null);
        if (id == null || id.isBlank()) {
            return null;
        }
        return id.contains(":") ? id : result.getId().split(":")[0] + ":" + id;
    }

    private ItemDescriptor descriptor(JsonElement element) {
        if (element != null && element.isJsonObject()) {
            String tag = Json.string(element.getAsJsonObject(), "tag", null);
            if (tag != null) {
                Integer count = Json.integer(element.getAsJsonObject(), "count");
                return new ItemTagDescriptor(tag, count == null ? 1 : count);
            }
        }
        Item item = item(element);
        return item == null ? null : new DefaultDescriptor(item);
    }

    private Item result(JsonElement element) {
        if (element != null && element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            return array.isEmpty() ? null : item(array.get(0));
        }
        return item(element);
    }

    private Item item(JsonElement element) {
        String id;
        int data = 0;
        int count = 1;
        if (element != null && element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            id = Json.string(object, "item", null);
            if (id == null) {
                id = Json.string(object, "name", null);
            }
            Integer rawData = Json.integer(object, "data");
            Integer rawCount = Json.integer(object, "count");
            data = rawData == null ? 0 : rawData;
            count = rawCount == null ? 1 : rawCount;
        } else {
            id = Json.isPrimitive(element) ? element.getAsString() : null;
        }
        if (id == null || id.isBlank()) {
            return null;
        }
        Item item = Item.get(id, data, count);
        return item == null || AIR.equals(item.getId()) ? null : item;
    }
}
