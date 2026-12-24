package fr.linesia.addonbridge.script;

import java.util.Map;

public final class BuiltinModules {

    private BuiltinModules() {
    }

    private static final String SERVER = """
            const bridge = globalThis.__addonBridge;

            export const world = bridge.world;
            export const system = bridge.system;
            export const ItemStack = bridge.ItemStack;
            export const BlockPermutation = bridge.BlockPermutation;
            export const BlockVolume = bridge.BlockVolume;
            export const ItemComponentTypes = bridge.ItemComponentTypes;
            export const EntityComponentTypes = bridge.EntityComponentTypes;
            export const BlockComponentTypes = bridge.BlockComponentTypes;

            export const EquipmentSlot = Object.freeze({
              Head: "Head", Chest: "Chest", Legs: "Legs", Feet: "Feet",
              Mainhand: "Mainhand", Offhand: "Offhand", Body: "Body"
            });
            export const GameMode = Object.freeze({
              survival: "survival", creative: "creative",
              adventure: "adventure", spectator: "spectator"
            });
            export const Direction = Object.freeze({
              Down: "Down", Up: "Up", North: "North", South: "South", West: "West", East: "East"
            });
            export const TimeOfDay = Object.freeze({
              Sunrise: 23000, Day: 1000, Noon: 6000, Sunset: 12000, Night: 13000, Midnight: 18000
            });
            export const ItemLockMode = Object.freeze({ none: "none", slot: "slot", inventory: "inventory" });
            export const WeatherType = Object.freeze({ Clear: "Clear", Rain: "Rain", Thunder: "Thunder" });
            export const EntityDamageCause = Object.freeze({
              anvil: "anvil", blockExplosion: "blockExplosion", campfire: "campfire",
              charging: "charging", contact: "contact", drowning: "drowning",
              entityAttack: "entityAttack", entityExplosion: "entityExplosion",
              fall: "fall", fallingBlock: "fallingBlock", fire: "fire", fireTick: "fireTick",
              fireworks: "fireworks", flyIntoWall: "flyIntoWall", freezing: "freezing",
              lava: "lava", lightning: "lightning", magic: "magic", magma: "magma",
              none: "none", override: "override", piston: "piston", projectile: "projectile",
              selfDestruct: "selfDestruct", sonicBoom: "sonicBoom", soulCampfire: "soulCampfire",
              stalactite: "stalactite", stalagmite: "stalagmite", starve: "starve",
              suffocation: "suffocation", suicide: "suicide", temperature: "temperature",
              thorns: "thorns", void: "void", wither: "wither"
            });
            export const EntityInitializationCause = Object.freeze({
              Born: "Born", Event: "Event", Loaded: "Loaded", Spawned: "Spawned", Transformed: "Transformed"
            });
            export const ScriptEventSource = Object.freeze({
              Block: "Block", Entity: "Entity", NPCDialogue: "NPCDialogue", Server: "Server"
            });
            export const DisplaySlotId = Object.freeze({
              BelowName: "BelowName", List: "List", Sidebar: "Sidebar"
            });
            export const ObjectiveSortOrder = Object.freeze({ Ascending: "Ascending", Descending: "Descending" });
            export const WatchdogTerminateReason = Object.freeze({
              Hang: "Hang", StackOverflow: "StackOverflow"
            });
            export const SignSide = Object.freeze({ Back: "Back", Front: "Front" });
            export const StructureRotation = Object.freeze({
              None: "None", Rotate90: "Rotate90", Rotate180: "Rotate180", Rotate270: "Rotate270"
            });
            export const EasingType = Object.freeze({ Linear: "Linear", Spring: "Spring" });
            export const InputPermissionCategory = Object.freeze({
              Camera: "Camera", Movement: "Movement"
            });
            export const HudElement = Object.freeze({
              PaperDoll: 0, Armor: 1, ToolTips: 2, TouchControls: 3, Crosshair: 4,
              Hotbar: 5, Health: 6, ProgressBar: 7, Hunger: 8, AirBubbles: 9, HorseHealth: 10
            });
            export const HudVisibility = Object.freeze({ Hide: 0, Reset: 1 });
            export const EnchantmentTypes = Object.freeze({
              get(id) { return id ? { id } : undefined; },
              getAll() { return []; }
            });
            export const MolangVariableMap = class MolangVariableMap {
              setColorRGB() { return this; }
              setColorRGBA() { return this; }
              setFloat() { return this; }
              setSpeedAndDirection() { return this; }
              setVector3() { return this; }
            };
            export const GameRule = Object.freeze({});
            export const EntityQueryOptions = class EntityQueryOptions {};
            export const BlockRaycastOptions = class BlockRaycastOptions {};
            export const EntityRaycastOptions = class EntityRaycastOptions {};
            export const ExplosionOptions = class ExplosionOptions {};
            export const MusicOptions = class MusicOptions {};
            export const WorldSoundOptions = class WorldSoundOptions {};
            export const PlayerSoundOptions = class PlayerSoundOptions {};
            export const DimensionLocation = class DimensionLocation {};

            class MissingComponent {}
            export const EntityInventoryComponent = MissingComponent;
            export const EntityEquippableComponent = MissingComponent;
            export const EntityHealthComponent = MissingComponent;
            export const EntityProjectileComponent = MissingComponent;
            export const EntityRideableComponent = MissingComponent;
            export const EntityVariantComponent = MissingComponent;
            export const EntityTameableComponent = MissingComponent;
            export const ItemDurabilityComponent = MissingComponent;
            export const ItemEnchantableComponent = MissingComponent;
            export const ItemFoodComponent = MissingComponent;
            export const ItemCooldownComponent = MissingComponent;
            export const BlockInventoryComponent = MissingComponent;
            export const Container = MissingComponent;
            export const ContainerSlot = MissingComponent;
            export const Entity = MissingComponent;
            export const Player = MissingComponent;
            export const Block = MissingComponent;
            export const Dimension = MissingComponent;
            export const World = MissingComponent;
            export const System = MissingComponent;
            export const SystemAfterEvents = MissingComponent;
            export const SystemBeforeEvents = MissingComponent;
            export const WorldAfterEvents = MissingComponent;
            export const WorldBeforeEvents = MissingComponent;
            export const Effect = MissingComponent;
            export const EffectType = MissingComponent;
            export const Scoreboard = MissingComponent;
            export const ScoreboardObjective = MissingComponent;
            export const Structure = MissingComponent;
            export const StructureManager = MissingComponent;
            export const Camera = MissingComponent;
            export const ScreenDisplay = MissingComponent;

            export const CommandPermissionLevel = Object.freeze({
              Any: 0, GameDirectors: 1, Admin: 2, Host: 3, Owner: 4
            });
            export const CustomCommandSource = Object.freeze({
              Block: "Block", Entity: "Entity", NPCDialogue: "NPCDialogue", Server: "Server"
            });
            export const CustomCommandStatus = Object.freeze({ Success: 0, Failure: 1 });
            export class ListBlockVolume {
              constructor(locations) { this._list = [...(locations ?? [])]; }
              add(locations) { this._list.push(...locations); }
              getCapacity() { return this._list.length; }
              *getBlockLocationIterator() { yield* this._list; }
              isInside(p) { return this._list.some(q => q.x === p.x && q.y === p.y && q.z === p.z); }
            }

            export default { world, system, ItemStack, BlockPermutation };
            """;

    private static final String SERVER_UI = """
            const bridge = globalThis.__addonBridge;

            export const FormRejectReason = Object.freeze({
              MalformedResponse: "MalformedResponse",
              PlayerQuit: "PlayerQuit",
              ServerShutdown: "ServerShutdown"
            });

            export class FormResponse {
              constructor(canceled, cancelationReason) {
                this.canceled = canceled;
                this.cancelationReason = cancelationReason;
              }
            }

            export class ActionFormResponse extends FormResponse {
              constructor(canceled, selection, reason) {
                super(canceled, reason);
                this.selection = selection;
              }
            }

            export class MessageFormResponse extends FormResponse {
              constructor(canceled, selection, reason) {
                super(canceled, reason);
                this.selection = selection;
              }
            }

            export class ModalFormResponse extends FormResponse {
              constructor(canceled, formValues, reason) {
                super(canceled, reason);
                this.formValues = formValues;
              }
            }

            export class ActionFormData {
              constructor() { this._title = ""; this._body = ""; this._buttons = []; }
              title(text) { this._title = text; return this; }
              body(text) { this._body = text; return this; }
              button(text, icon) { this._buttons.push({ text, icon }); return this; }
              divider() { return this; }
              header(text) { this._buttons.push({ text, header: true }); return this; }
              label(text) { return this; }
              show(player) {
                return bridge.showActionForm(player, this._title, this._body, this._buttons)
                  .then(r => new ActionFormResponse(r.canceled, r.selection, r.cancelationReason));
              }
            }

            export class MessageFormData {
              constructor() { this._title = ""; this._body = ""; this._one = "OK"; this._two = "Cancel"; }
              title(text) { this._title = text; return this; }
              body(text) { this._body = text; return this; }
              button1(text) { this._one = text; return this; }
              button2(text) { this._two = text; return this; }
              show(player) {
                return bridge.showMessageForm(player, this._title, this._body, this._one, this._two)
                  .then(r => new MessageFormResponse(r.canceled, r.selection, r.cancelationReason));
              }
            }

            export class ModalFormData {
              constructor() { this._title = ""; this._controls = []; this._submit = undefined; }
              title(text) { this._title = text; return this; }
              textField(label, placeholder, options) {
                this._controls.push({ kind: "input", label, placeholder,
                  value: options?.defaultValue ?? "" });
                return this;
              }
              dropdown(label, options, extra) {
                this._controls.push({ kind: "dropdown", label,
                  options: options ?? [], value: extra?.defaultValueIndex ?? 0 });
                return this;
              }
              slider(label, min, max, extra) {
                this._controls.push({ kind: "slider", label, min, max,
                  step: extra?.valueStep ?? 1, value: extra?.defaultValue ?? min });
                return this;
              }
              toggle(label, extra) {
                this._controls.push({ kind: "toggle", label, value: extra?.defaultValue ?? false });
                return this;
              }
              label(text) { this._controls.push({ kind: "label", label: text }); return this; }
              divider() { return this; }
              header(text) { this._controls.push({ kind: "label", label: text }); return this; }
              submitButton(text) { this._submit = text; return this; }
              show(player) {
                return bridge.showModalForm(player, this._title, this._controls, this._submit)
                  .then(r => new ModalFormResponse(r.canceled, r.formValues, r.cancelationReason));
              }
            }

            class Observable {
              constructor(value) { this._value = value; this._listeners = []; }
              getData() { return this._value; }
              setData(value) { this._value = value; this._listeners.forEach(f => f(value)); }
              subscribe(listener) { this._listeners.push(listener); return listener; }
              unsubscribe(listener) { this._listeners = this._listeners.filter(f => f !== listener); }
            }
            export class ObservableBoolean extends Observable {}
            export class ObservableNumber extends Observable {}
            export class ObservableString extends Observable {}

            export class CustomForm {
              constructor(player, title) { this._player = player; }
              button() { return this; }
              closeButton() { return this; }
              divider() { return this; }
              dropdown() { return this; }
              header() { return this; }
              image() { return this; }
              label() { return this; }
              slider() { return this; }
              spacer() { return this; }
              textField() { return this; }
              toggle() { return this; }
              close() {}
              show() {
                this._player?.sendMessage("This menu is not supported on this server yet.");
                return Promise.resolve(undefined);
              }
            }

            export const uiManager = { closeAllForms() {} };
            export default { ActionFormData, MessageFormData, ModalFormData };
            """;

    private static final String EMPTY = """
            export default {};
            """;

    public static Map<String, String> sources() {
        return Map.of(
                "@minecraft/server", SERVER,
                "@minecraft/server-ui", SERVER_UI,
                "@minecraft/server-gametest", EMPTY,
                "@minecraft/server-net", EMPTY,
                "@minecraft/server-admin", EMPTY,
                "@minecraft/debug-utilities", EMPTY);
    }
}
