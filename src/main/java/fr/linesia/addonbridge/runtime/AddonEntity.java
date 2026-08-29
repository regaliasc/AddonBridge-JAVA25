package fr.linesia.addonbridge.runtime;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.linesia.addonbridge.json.Json;
import fr.linesia.addonbridge.loot.LootContext;
import fr.linesia.addonbridge.loot.LootRegistry;
import fr.linesia.addonbridge.spec.EntitySpec;
import org.powernukkitx.Player;
import org.powernukkitx.entity.ai.behaviorgroup.IBehaviorGroup;
import org.powernukkitx.entity.components.RideableComponent;
import org.powernukkitx.entity.custom.CustomEntity;
import org.powernukkitx.entity.mob.EntityMob;
import org.powernukkitx.event.entity.EntityDamageByEntityEvent;
import org.powernukkitx.item.Item;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.math.Vector3;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorDataTypes;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.nbt.tag.StringTag;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public abstract class AddonEntity extends EntityMob implements CustomEntity {

    private static final String GROUPS_TAG = "AddonBridgeGroups";
    private static final java.util.Map<String, Integer> MOUNTS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void countMount(String identifier) {
        MOUNTS.merge(identifier, 1, Integer::sum);
    }

    public static java.util.Map<String, Integer> mounts() {
        return MOUNTS;
    }

    private Set<String> activeGroups;
    private JsonObject merged;
    private int timerDeadline;
    private int spawnDeadline;

    public AddonEntity(IChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    protected EntitySpec spec() {
        return AddonRegistry.entity(getIdentifier());
    }

    public synchronized Set<String> activeGroups() {
        if (activeGroups == null) {
            activeGroups = new LinkedHashSet<>();
            EntitySpec spec = spec();
            CompoundTag nbt = getNbt();
            ListTag<StringTag> saved = nbt == null ? null : nbt.getList(GROUPS_TAG, StringTag.class);
            if (saved != null && saved.size() > 0) {
                for (StringTag tag : saved.getAll()) {
                    activeGroups.add(tag.data);
                }
            } else if (spec != null) {
                activeGroups.addAll(spec.spawnGroups());
            }
        }
        return activeGroups;
    }

    public synchronized JsonObject components() {
        if (merged == null) {
            EntitySpec spec = spec();
            merged = spec == null ? new JsonObject() : spec.mergedComponents(activeGroups());
        }
        return merged;
    }

    public synchronized boolean applyGroups(Collection<String> added, Collection<String> removed) {
        Set<String> groups = activeGroups();
        boolean changed = groups.removeAll(removed);
        changed |= groups.addAll(added);
        if (!changed) {
            return false;
        }
        merged = null;
        refresh();
        return true;
    }

    private void refresh() {
        EntitySpec spec = spec();
        if (spec == null) {
            return;
        }
        JsonObject active = components();
        applyRuntimeComponents(active);
        this.behaviorGroup = spec.behaviorGroup(this, active);
        if (this.behaviorGroup == null) {
            this.behaviorGroup = super.requireBehaviorGroup();
        }
    }

    private void applyRuntimeComponents(JsonObject active) {
        if (active.has("minecraft:instant_despawn")) {
            close();
            return;
        }
        JsonObject health = Json.obj(active, "minecraft:health");
        if (health != null) {
            Integer max = Json.integer(health, "max");
            Integer value = Json.integer(health, "value");
            if (max != null) {
                setHealthMax(max);
            }
            if (value != null) {
                setHealthCurrent(Math.min(value, getHealthMax()));
            }
        }
        JsonObject scale = Json.obj(active, "minecraft:scale");
        Float scaleValue = scale == null ? null : Json.decimal(scale, "value");
        if (scaleValue != null && scaleValue > 0) {
            setScale(scaleValue);
        }
        if (active.has("minecraft:is_baby")) {
            setBaby(true);
        }
        JsonObject variant = Json.obj(active, "minecraft:variant");
        Integer variantValue = variant == null ? null : Json.integer(variant, "value");
        if (variantValue != null) {
            setDataProperty(ActorDataTypes.VARIANT, variantValue);
        }
        JsonObject markVariant = Json.obj(active, "minecraft:mark_variant");
        Integer markValue = markVariant == null ? null : Json.integer(markVariant, "value");
        if (markValue != null) {
            setDataProperty(ActorDataTypes.MARK_VARIANT, markValue);
        }
        JsonObject skin = Json.obj(active, "minecraft:skin_id");
        Integer skinValue = skin == null ? null : Json.integer(skin, "value");
        if (skinValue != null) {
            setDataProperty(ActorDataTypes.SKIN_ID, skinValue);
        }
        if (active.has("minecraft:fire_immune")) {
            setOnFire(0);
        }
    }

    @Override
    public boolean onUpdate(int currentTick) {
        boolean result = super.onUpdate(currentTick);
        if (closed || getLevel() == null || currentTick % 20 != 0) {
            return result;
        }
        JsonObject active = components();
        tickTimer(active, currentTick);
        tickSpawnEntity(active, currentTick);
        tickDespawn(active);
        return result;
    }

    private void tickTimer(JsonObject active, int currentTick) {
        JsonObject timer = Json.obj(active, "minecraft:timer");
        if (timer == null) {
            return;
        }
        if (timerDeadline == 0) {
            timerDeadline = currentTick + timerLength(timer);
            return;
        }
        if (currentTick < timerDeadline) {
            return;
        }
        Boolean looping = Json.bool(timer, "looping");
        timerDeadline = looping == null || looping ? currentTick + timerLength(timer) : Integer.MAX_VALUE;
        JsonObject event = Json.obj(timer, "time_down_event");
        String name = event == null ? null : Json.string(event, "event", null);
        if (name != null) {
            EntityEvents.trigger(this, name);
        }
    }

    private static int timerLength(JsonObject timer) {
        Float seconds = Json.decimal(timer, "time");
        float[] range = Json.floats(timer.get("time"), 2);
        if (range != null) {
            float roll = range[0] + (range[1] - range[0]) * (float) Math.random();
            return Math.max(1, Math.round(roll * 20f));
        }
        return Math.max(1, Math.round((seconds == null ? 1f : seconds) * 20f));
    }

    private void tickSpawnEntity(JsonObject active, int currentTick) {
        JsonObject spawn = Json.obj(active, "minecraft:spawn_entity");
        if (spawn == null || getLevel() == null) {
            return;
        }
        String type = Json.string(spawn, "spawn_entity", null);
        if (type == null) {
            return;
        }
        Integer min = Json.integer(spawn, "min_wait_time");
        Integer max = Json.integer(spawn, "max_wait_time");
        int wait = Math.max(1, min == null ? 300 : min);
        int span = Math.max(0, (max == null ? wait : max) - wait);
        if (spawnDeadline == 0) {
            spawnDeadline = currentTick + (wait + (int) (Math.random() * span)) * 20;
            return;
        }
        if (currentTick < spawnDeadline) {
            return;
        }
        spawnDeadline = currentTick + (wait + (int) (Math.random() * span)) * 20;
        org.powernukkitx.entity.Entity spawned = org.powernukkitx.entity.Entity.createEntity(type,
                new org.powernukkitx.level.Location(x, y + 0.5, z, 0, 0, getLevel()));
        if (spawned != null) {
            spawned.spawnToAll();
        }
    }

    private void tickDespawn(JsonObject active) {
        JsonObject despawn = Json.obj(active, "minecraft:despawn");
        if (despawn == null || !getPassengers().isEmpty()) {
            return;
        }
        Integer minRange = Json.integer(Json.obj(despawn, "despawn_from_distance"), "min_distance");
        double distance = minRange == null ? 128 : minRange;
        for (Player player : getLevel().getPlayers().values()) {
            if (player.distance(this) < distance) {
                return;
            }
        }
        close();
    }

    @Override
    public boolean attack(org.powernukkitx.event.entity.EntityDamageEvent source) {
        JsonArray triggers = Json.array(components(), "minecraft:damage_sensor");
        JsonObject sensor = Json.obj(components(), "minecraft:damage_sensor");
        if (triggers == null && sensor != null) {
            triggers = Json.array(sensor, "triggers");
        }
        if (triggers != null) {
            String cause = source.getCause().name().toLowerCase(java.util.Locale.ROOT);
            for (JsonElement element : triggers) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject trigger = element.getAsJsonObject();
                String onDamage = Json.string(trigger, "cause", "any");
                if (!"any".equals(onDamage) && !"all".equals(onDamage)
                        && !onDamage.replace("_", "").equalsIgnoreCase(cause.replace("_", ""))) {
                    continue;
                }
                Boolean deals = Json.bool(trigger, "deals_damage");
                if (deals != null && !deals) {
                    return false;
                }
            }
        }
        return super.attack(source);
    }

    @Override
    public IBehaviorGroup requireBehaviorGroup() {
        EntitySpec spec = spec();
        IBehaviorGroup group = spec == null ? null : spec.behaviorGroup(this, components());
        return group != null ? group : super.requireBehaviorGroup();
    }

    @Override
    public RideableComponent getComponentRideable() {
        RideableComponent component = EntitySpec.rideable(components());
        return component != null ? component : super.getComponentRideable();
    }

    @Override
    public boolean isRideable() {
        return getComponentRideable() != null;
    }

    @Override
    public boolean onInteract(Player player, Item item, Vector3 clickedPos) {
        if (super.onInteract(player, item, clickedPos)) {
            return true;
        }
        if (handleInteractComponent(player, item)) {
            return false;
        }
        RideableComponent rideable = getComponentRideable();
        if (rideable != null && player != null
                && !(rideable.crouchingSkipInteract() && player.isSneaking())
                && isAllowedRider(player)
                && getPassengers().size() < Math.max(1, rideable.seatCount())
                && mountEntity(player, true)) {
            countMount(getIdentifier());
        }

        return false;
    }

    private boolean handleInteractComponent(Player player, Item item) {
        if (player == null) {
            return false;
        }
        JsonObject component = Json.obj(components(), "minecraft:interact");
        JsonArray interactions = Json.array(components(), "minecraft:interact");
        if (component != null) {
            JsonArray nested = Json.array(component, "interactions");
            interactions = nested != null ? nested : wrap(component);
        }
        if (interactions == null) {
            return false;
        }
        for (JsonElement element : interactions) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject interaction = element.getAsJsonObject();
            JsonObject onInteract = Json.obj(interaction, "on_interact");
            String required = requiredItem(onInteract);
            if (required != null && (item == null || !matchesItem(item, required))) {
                continue;
            }
            String sound = Json.string(interaction, "play_sounds", null);
            if (sound != null && getLevel() != null) {
                getLevel().addSound(this, sound, 1f, 1f);
            }
            String event = onInteract == null ? null : Json.string(onInteract, "event", null);
            if (event != null) {
                EntityEvents.trigger(this, event);
            }
            Boolean useItem = Json.bool(interaction, "use_item");
            if (useItem != null && useItem && item != null && !item.isNull() && !player.isCreative()) {
                item.setCount(item.getCount() - 1);
                player.getInventory().setItemInHand(item);
            }
            return true;
        }
        return false;
    }

    private static JsonArray wrap(JsonObject single) {
        JsonArray array = new JsonArray();
        array.add(single);
        return array;
    }

    private static String requiredItem(JsonObject onInteract) {
        JsonObject filters = onInteract == null ? null : Json.obj(onInteract, "filters");
        if (filters == null) {
            return null;
        }
        String direct = equipmentValue(filters);
        if (direct != null) {
            return direct;
        }
        for (String key : List.of("all_of", "any_of")) {
            JsonArray nested = Json.array(filters, key);
            if (nested == null) {
                continue;
            }
            for (JsonElement element : nested) {
                if (!element.isJsonObject()) {
                    continue;
                }
                String value = equipmentValue(element.getAsJsonObject());
                if (value != null) {
                    return value;
                }
            }
        }
        return null;
    }

    private static String equipmentValue(JsonObject filter) {
        String test = Json.string(filter, "test", null);
        if (!"has_equipment".equals(test) && !"is_holding".equals(test)) {
            return null;
        }
        return Json.string(filter, "value", null);
    }

    private static boolean matchesItem(Item item, String identifier) {
        String id = identifier.contains(":") ? identifier : "minecraft:" + identifier;
        return id.equals(item.getId()) || identifier.equals(item.getId());
    }

    @Override
    public Item[] getDrops(@NotNull Item weapon) {
        EntitySpec spec = spec();
        String table = spec == null ? null : EntitySpec.lootTable(components());
        if (table == null || !LootRegistry.has(table)) {
            return super.getDrops(weapon);
        }
        Player killer = getLastDamageCause() instanceof EntityDamageByEntityEvent event
                && event.getDamager() instanceof Player player ? player : null;
        List<Item> drops = LootRegistry.roll(table, new LootContext(weapon, killer));
        return drops.toArray(Item.EMPTY_ARRAY);
    }

    @Override
    public Integer getExperienceDrops() {
        JsonObject reward = Json.obj(components(), "minecraft:experience_reward");
        Integer flat = reward == null ? null : Json.integer(reward, "on_death");
        return flat != null ? flat : super.getExperienceDrops();
    }

    @Override
    public void saveNBT() {
        super.saveNBT();
        Set<String> groups = activeGroups();
        if (groups.isEmpty()) {
            return;
        }
        ListTag<StringTag> list = new ListTag<>();
        for (String group : groups) {
            list.add(new StringTag(group));
        }
        CompoundTag nbt = getNbt();
        if (nbt != null) {
            nbt.putList(GROUPS_TAG, list);
        }
    }
}
