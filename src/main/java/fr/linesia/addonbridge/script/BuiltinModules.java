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

            const read = v => v instanceof Observable ? v.getData() : v;
            const text = v => String(read(v) ?? "");

            export class CustomForm {
              constructor(player, title) {
                this._player = player; this._title = title; this._items = []; this._showing = false;
              }
              _add(item) { this._items.push(item); return this; }
              label(value) { return this._add({ kind: "label", label: value }); }
              header(value) { return this._add({ kind: "label", label: value }); }
              divider() { return this._add({ kind: "label", label: "" }); }
              spacer() { return this; }
              image() { return this; }
              closeButton() { return this; }
              button(label, onClick, options) { return this._add({ kind: "button", label, onClick, options }); }
              toggle(label, data) { return this._add({ kind: "toggle", label, data }); }
              slider(label, data, min, max, options) {
                return this._add({ kind: "slider", label, data, min, max, options });
              }
              dropdown(label, data, choices) { return this._add({ kind: "dropdown", label, data, choices }); }
              textField(label, data) { return this._add({ kind: "input", label, data }); }
              isShowing() { return this._showing; }
              close() { this._showing = false; }

              async show() {
                this._showing = true;
                const inputs = this._items.some(i => i.kind !== "label" && i.kind !== "button");
                const buttons = this._items.filter(i => i.kind === "button");
                const off = b => !!read(b.options?.disabled);
                const name = b => text(b.label) + (off(b) ? " (unavailable)" : "");
                while (this._showing) {
                  let pressed;
                  if (!inputs) {
                    const body = this._items.filter(i => i.kind === "label").map(i => text(i.label)).join("\\n");
                    const list = buttons.length ? buttons.map(b => ({ text: name(b) })) : [{ text: "Close" }];
                    const r = await bridge.showActionForm(this._player, text(this._title), body, list);
                    if (r.canceled) break;
                    pressed = buttons[r.selection];
                    if (!pressed) break;
                  } else {
                    const shown = this._items.filter(i => i.kind !== "button");
                    const controls = shown.map(i => {
                      const c = { kind: i.kind, label: text(i.label) };
                      if (i.kind === "toggle") c.value = !!read(i.data);
                      if (i.kind === "input") c.value = text(i.data);
                      if (i.kind === "slider") {
                        c.min = read(i.min); c.max = read(i.max);
                        c.step = read(i.options?.step) ?? 1; c.value = read(i.data);
                      }
                      if (i.kind === "dropdown") {
                        c.options = i.choices.map(o => text(o.label));
                        c.value = Math.max(0, i.choices.findIndex(o => o.value === read(i.data)));
                      }
                      return c;
                    });
                    if (buttons.length) {
                      controls.push({ kind: "dropdown", label: "Action", options: buttons.map(name), value: 0 });
                    }
                    const r = await bridge.showModalForm(this._player, text(this._title), controls);
                    if (r.canceled) break;
                    shown.forEach((i, n) => {
                      const v = r.formValues[n];
                      if (i.kind === "dropdown") i.data.setData(i.choices[v].value);
                      else if (i.kind !== "label") i.data.setData(v);
                    });
                    if (!buttons.length) break;
                    pressed = buttons[r.formValues[shown.length]];
                  }
                  if (!off(pressed)) await pressed.onClick?.();
                  else if (pressed.options?.tooltip) this._player.sendMessage(text(pressed.options.tooltip));
                }
                this._showing = false;
                return "ClientClosed";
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
