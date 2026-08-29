# AddonBridge

Run **Minecraft Bedrock addons** (`.mcaddon` / `.mcpack`) on a **PowerNukkitX**
server. Drop the files in, restart, and everything is live: items, blocks,
entities, recipes, loot tables, spawn rules, AI, creative menu groups, the
resource pack served to players, and the **`@minecraft/server` scripts, actually
executed** by an embedded JavaScript engine.

No conversion, no manual BP/RP splitting, no code to write.

## Usage

```bash
plugins/AddonBridge/addons/
|- Rustic Furniture.mcaddon
|- Free Fire Gun 1.9.mcaddon
`- The Lost Age.mcaddon
```

1. Put the jar into `plugins/`.
2. Start once (this creates `plugins/AddonBridge/addons/` and `config.yml`).
3. Drop your `.mcaddon` files in there.
4. Restart.

AddonBridge accepts `.mcaddon`, `.mcpack`, `.zip` and already extracted folders,
including nested ones: a `.mcaddon` containing two `.mcpack` files is handled on
its own. Archives are extracted into `plugins/AddonBridge/cache/` and only
re-extracted when their content changes, so later restarts are immediate.

On startup:

```
[AddonBridge]: Addons detected: 14 packs (7 BP, 7 RP).
[AddonBridge]: Load finished in 3 s: 10232 items, 420 blocks, 29 entities,
               10126 recipes, 11 loot tables, 16 spawn rules,
               40 creative groups, 7 resource packs.
[AddonBridge]: Scripts active: 5 modules, 10 custom components.
```

### Command

`/addons` (alias `/addonbridge`), permission `addonbridge.command` (op):

| Command | Effect |
|-|-|
| `/addons list` | List the loaded addons and their packs (BP / RP) |
| `/addons status` | Counters from the last load |
| `/addons scripts` | JS engine state plus any missing `@minecraft/server` API reached |
| `/addons info <name>` | Details for one addon: version, uuid, scripts |

## What gets loaded

| Behavior pack content | Status |
|-|-|
| `items/**.json` | Full items: icon, name, durability, damage, armor, enchantability, digger, food, fuel, block placer, shooter/throwable, cooldown, tags, repairable |
| `blocks/**.json` | Full blocks: geometry, material instances, collision and selection boxes, integer **and string** states, permutations, tags, hardness, light, friction, map color |
| `blocks` with the `minecraft:placement_direction` trait | The block faces the player who places it |
| `entities/**.json` | Entities: health, collision box, speed, attack, families, physics, spawn egg, `/summon` |
| `entities` with `minecraft:behavior.*` | AI translated into PowerNukkitX behaviors: roaming, melee, targeting, retaliation, fleeing, looking |
| `loot_tables/**.json` | Block and entity drops: pools, rolls, weights, `set_count`, `set_damage`, `set_data`, `enchant_randomly`, `looting_enchant`, `specific_enchants`, and the `killed_by_player`, `random_chance`, `match_tool` conditions |
| `spawn_rules/**.json` | Natural spawning: surface, underground, underwater, brightness, height, biome, density, herd size, weight |
| `recipes/**.json` | `recipe_shaped`, `recipe_shapeless`, `recipe_furnace` |
| `item_catalog/**.json` | Custom creative menu groups |
| `scripts/**.js` | **Executed**, see the next section |
| Resource pack | Zipped and served to players, flagged as an addon pack |

Components PowerNukkitX does not model yet are **forwarded as is** to the client
(`passthrough-unknown-components`), so rendering stays correct even for recent
components.

## The `@minecraft/server` scripts

PowerNukkitX has no JavaScript engine, so AddonBridge embeds one: **GraalJS**,
full ES2023 including ES modules, classes, `async`/`await`, optional chaining and
private fields. Scripts run **on the main thread**, like on Bedrock, and are
loaded once the worlds are ready.

The implemented API covers the core of `@minecraft/server`:

| Area | Implemented |
|-|-|
| `world` | `getDimension`, `getAllPlayers`, `getEntity`, `sendMessage`, `getAbsoluteTime`, `getTimeOfDay`/`setTimeOfDay`, `getDay`, dynamic properties, `beforeEvents`/`afterEvents`, `scoreboard` (read) |
| `system` | `run`, `runTimeout`, `runInterval`, `runJob` (generators, sliced per tick), `clearRun`, `currentTick`, `waitTicks`, `beforeEvents.startup` |
| `Dimension` | `getBlock`, `getTopmostBlock`, `setBlockType`, `setBlockPermutation`, `spawnEntity`, `spawnItem`, `getEntities`/`getPlayers` with filters, `runCommand(Async)`, `createExplosion`, `playSound` |
| `Entity` / `Player` | Position, rotation, velocity, `teleport`, `getComponent`, effects, tags, `applyDamage`, `kill`, `runCommand`, dynamic properties, `nameTag`, `onScreenDisplay`, game mode, XP, `getBlockFromViewDirection` |
| `Block` | `typeId`, `permutation`, `setType`, `setPermutation`, `above`/`below`/`north`/`offset`, `getComponent("inventory")`, tags |
| `BlockPermutation` | `resolve`, `getState`, `withState`, `getAllStates`, `matches`, `clone`, `getItemStack` |
| `ItemStack` | Constructor, `typeId`, `amount`, `nameTag`, `getLore`/`setLore`, `clone`, `getComponent` |
| Components | `health`, `inventory` with `Container` and `ContainerSlot`, `equippable`, `movement`, `durability` |
| Events | `playerSpawn`, `playerJoin`, `playerLeave`, `playerBreakBlock`, `playerPlaceBlock`, `playerInteractWithBlock`, `playerInteractWithEntity`, `itemUse`, `entityHurt`, `entityHitEntity`, `entityDie`, `chatSend`. The `beforeEvents` variants are **cancellable** |
| Custom components | `blockComponentRegistry` and `itemComponentRegistry`: `onPlayerInteract`, `onPlace`, `onPlayerDestroy`, `onStepOn`, `onUse` |
| `@minecraft/server-ui` | `ActionFormData`, `MessageFormData`, `ModalFormData` mapped onto PowerNukkitX forms |

The API is not exhaustive. **When a script reaches an unimplemented method,
AddonBridge names it** in the console on startup and through `/addons scripts`,
instead of failing silently. That is how you find out exactly what is left to
add for a given addon.

### What is not loaded

- `trading/`, `dialogue/`, server side `animation_controllers`.
- Entity `component_groups` and `events` (`minecraft:entity_spawned`, adding or
  removing groups): base components are read, transitions are not.
- Complex AI behaviors: riding, breeding, taming, flying, swimming. Common
  ground behaviors are translated.
- Vanilla entity overrides (`minecraft:zombie` and friends) are ignored.
- An **obfuscated** addon loads and runs, but resolves API names dynamically,
  which is where `/addons scripts` helps most.

An item whose identifier already belongs to a block of the same addon is
skipped: that is the block item, already created when the block was registered.

## Configuration

`plugins/AddonBridge/config.yml`:

| Key | Default | Effect |
|-|-|-|
| `enabled` | `true` | Turn the plugin off entirely |
| `addons-folder` | `addons` | Scanned folder, relative to the plugin folder |
| `serve-resource-packs` | `true` | Send addon resource packs to players |
| `creative-menu` | `true` | Add content to the creative menu, see below |
| `register-items` / `-blocks` / `-entities` / `-recipes` / `-creative-groups` | `true` | Enable each content type |
| `register-loot-tables` | `true` | Drops driven by the addon loot tables |
| `register-entity-ai` | `true` | Translate `minecraft:behavior.*` into PowerNukkitX AI |
| `run-scripts` | `true` | Execute the `@minecraft/server` scripts |
| `passthrough-unknown-components` | `true` | Forward unmodelled components to the client |
| `apply-placement-traits` | `true` | Face blocks towards the player placing them |
| `force-reextract` | `false` | Re-extract archives on every startup |
| `disabled` | `[]` | File or folder names to ignore, without extension |
| `log-level` | `normal` | `quiet`, `normal` or `verbose` |

### `creative-menu` and very large addons

PowerNukkitX rescans the entire creative menu on **every** item added, which
makes filling it quadratic. Measured on this server with the same addons:

| Content | `creative-menu: true` | `creative-menu: false` |
|-|-|-|
| 6 addons, 442 items and blocks | **1 s** | 1 s |
| Plus one addon with 10232 items | **279 s** | **3 s** |

The `true` default is right in almost every case. Switching to `false` removes
nothing: content stays placeable, craftable and obtainable with `/give`, it just
no longer shows up in the creative tab, and custom creative groups are skipped
since they would be empty. AddonBridge prints the hint on its own past 3000
entries.

## How it works

During `onLoad`, before PowerNukkitX freezes its registries, the plugin:

1. Extracts archives into `cache/extracted/` with a SHA-256 fingerprint, zip
   slip protection and the same GBK encoding fallback PowerNukkitX uses.
2. Finds every `manifest.json` and classifies the pack as BP or RP.
3. Translates each JSON into a `CustomItemDefinition`, `CustomBlockDefinition`
   or `CustomEntityDefinition`.
4. **Generates one Java class per identifier at runtime** with ASM and
   `MethodHandles.Lookup.defineClass`, because the PowerNukkitX registries
   register by class and not by instance. That includes real Java enums for
   string block states.
5. Re-zips each resource pack into `cache/resourcepacks/` and adds it to the
   `ResourcePackManager` through a dedicated loader.

Then, once the worlds are loaded (`POSTWORLD`), it starts the GraalJS context,
publishes `@minecraft/server` as a virtual ES module backed by a Java bridge,
evaluates each pack script entry, emits `system.beforeEvents.startup` and hooks
its scheduler onto the server tick.

ASM comes from the server jar. GraalJS is bundled into the plugin jar, around
35 MB, which makes it self contained on a standard JDK 21.

## Build

```bash
./build.sh
```

```bash
./build.sh --deploy
```

The PowerNukkitX jar is a `compileOnly` dependency: the local dev server one by
default, otherwise `LINESIA_PNX_JAR=/path/to/powernukkitx.jar`.
