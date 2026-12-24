# Architecture

*[Versión en español](../../es/common/architecture.md) · [All pages](../README.md)*

## The big picture

Every Tunnel is a Fabric mod with two halves:

- **Common code** (`src/main/`) runs on the logical server. In singleplayer that is the
  integrated server inside the game. It owns the rules: levels, resources, noise, the
  Pale man, the game flow.
- **Client code** (`src/client/`) only runs on the game client. It owns what the player
  sees and hears: HUD, menus, loading screen, music, ambience, the flashlight's light.

Loom's `splitEnvironmentSourceSets()` keeps them apart: common code cannot reach client
classes by accident. The two talk through a few custom packets (see below).

Nothing happens outside **worlds with levels**. A world has levels when one of its
datapacks holds `data/every_tunnel/levels/*.json`. Any other world stays vanilla: no
world rules, no HUD, no flashlight, no loading screen.

## Layers

The code of `common` is split by how much it depends on Minecraft (a chapter has the same split inside each level):

```
config/   core/   systems/   entities/   util/      plain Kotlin, no Minecraft types, unit tested
world/                                              thin rules on top of core (still no MC types)
platform/                                           everything that touches Minecraft or Fabric
```

| Package | What it holds |
|---|---|
| `config` | `GameplayConfig` (every tunable number), its parser and the file on disk |
| `core` | `LevelManager` (loaded levels), `PlayerLocationTracker` (who is in which zone) |
| `core.level` | `LevelDefinition` and the level JSON parser |
| `core.guide` | `GuideMarkdown`, the reader of the player guide pages |
| `core.puzzle` | Level 3's valve code and the notes' text |
| `core.progress` | `PlayerProgress`, what a player has done (pieces, notes, scenes, checkpoint) |
| `core.achievement` | `Achievement`, the fourteen achievements |
| `core.hiding` | `LookLimit`, how far the head turns in a locker |
| `systems` | `ResourceSystem` (stamina, thirst, battery), `NoiseSystem`, `FlashlightBeam` (beam math) |
| `entities` | `PaleManBrain`, `ObserverBrain` and `HunterBrain`, the Pale man's, the Observer's and the Hunters' decisions; `Gaze` and the Distortions' clocks |
| `util` | `JsonFields`, a forgiving JSON reader shared by both parsers |
| `world` | `WorldRules` (when the rules apply), `LevelTriggers` (zone enter/exit listeners) |
| `platform` | Blocks, items, the entity, sounds, every `*Hooks` object, packets, commands |

The rule: **logic goes into the plain Kotlin layers, glue goes into `platform`.** The
plain layers take numbers, positions and UUIDs and return decisions; `platform` feeds them
from Minecraft and applies the result. That is why the brain, the resources, the noise
rules and the parsers have unit tests, and why a port to another Minecraft version should
mostly mean rewriting `platform` and the client.

The client (`src/client/kotlin/daio7771/everytunnel/client/`) is organised by what it
draws or plays:

| Package | What it holds |
|---|---|
| `client` | The client entrypoint, the flashlight key, the synced resources, shader detection and settings, the map world installer, the achievements earned |
| `client.compat` | LambDynamicLights integration (the flashlight's light) |
| `client.effects` | Everything heard (ambience, hum, heartbeat, breathing, music) and the screen fade |
| `client.hud` | Status bars, exhaustion vignette, the no-shader flashlight spot, the locker view, the achievement toast |
| `client.render` | The Pale man's renderer, loot on the floor, the guard uniform, the security cameras |
| `client.screen` | Main menu, player guide, achievements, loading screen and tips, the final credits, the menu figure |

Mixins live in Java: `src/main/java/.../mixin/` (common) and
`src/client/java/.../mixin/client/` (client). See [Mixins](#mixins).

## Chapters

The sources are in three parts under `daio7771.everytunnel`: **`common`** (the engine and what every chapter shares: the config, the level model, the menu, the HUD, the cutscene view, the progress, the player systems, the shared creatures and blocks, the mixins), **`chapter1`** (the base game's levels, one folder each) and **`chapter2`**. A chapter lives apart, in a package of its own with the same layers inside, one folder per level (the layers described above are `common`'s):

```
daio7771.everytunnel.common              EveryTunnel (entrypoint), config/ core/ systems/ entities/ util/ world/ audio/ platform/
                                         (client: common.client; mixins: common.mixin, common.mixin.client)
daio7771.everytunnel.chapter1            Chapter1 (entrypoint), core/ platform/ (what several levels share), client/ (client: Chapter1Client)
                        .level2 .. .level5   core/  platform/  client/     (Level 1, the garage, has no code of its own)
daio7771.everytunnel.chapter2            Chapter2 (entrypoint), core/ (its progress, its levels' map plans), platform/ (its registries, its progress
                                         component, the build of a level's map)
                        .prologue        core/  platform/            (client: chapter2.prologue.client)
                        .level1          core/  platform/            (client: chapter2.level1.client)
                        .level2          core/  platform/
                        .level3          core/  platform/
```

The rule: **`common` never names a chapter, a chapter reaches `common` only through its extension points, and a chapter never names another.** `ChapterBoundaryTest` checks every source
file (and that Chapter 1's code does not drift back into `common`: the few Chapter 1 pieces that stay there, because Chapter 2 or the engine uses them, are in its `sharedByName` list with the reason). A chapter has its own entrypoints in `fabric.mod.json` (after `common`'s) and reaches `common` only through
its extension points (names are relative to `common`):

| Extension point | What a chapter does with it |
|---|---|
| `platform.PlayerRules` | Says which of the base game's rules change for a player who plays it (flashlight, hiding, damage, noise, status bars, the player's skin) |
| `platform.ChapterRequest` | Registers what runs when the menu opened the world for it (`onLoaded`: NEW GAME, or CONTINUE, `continuing`), and writes the marker that tells the menu it has a saved game (`setSaved`, `markerName`) |
| `platform.ChapterRestarts` | Says where a player of its levels comes back after dying, and what it puts back then; the dying itself is `DeathHooks`'s |
| `ProgressService.onReset` | Clears its own progress (its own Cardinal component) on a Chapter 1 new game |
| `client.cutscene.CutsceneView.Kind` | Its scenes: a `Kind` with its timeline and whatever else it does, started with `CutsceneView.start` |
| `platform.DistortionHooks.putIn` / `discard` | Puts its own groups of Hunters in under a level id of its own, and takes them away |
| `platform.NoteHooks.addSource` | Names the note on a board that no base level holds, and remembers it was read |
| `platform.LootSpawner.addTakenListener` | Hears each pick-up of a loot block; a chapter lays its own loot blocks with `LootSpawner.LOOT` |
| `ModBlocks.TAB` and the block settings | Its blocks join the same creative tab and share the base game's settings and shapes |
| `platform.NewGame.addResetStep` / `addRebuiltStep` | Puts its own steps among those that put the world back for a new game (or after the levels were rebuilt); the phase numbers keep their order |
| `platform.DeathHooks.Listener` | What it adds to a death: at the fatal hit, where a death tagged `back_to_key` goes, and what goes back after the restart |
| `platform.ContinueGame.BuiltInPlay` | CONTINUE for its levels built in play (`wait` / `finishWaiting` while they are built again behind the loading screen) |
| `platform.LootBlock.takenListeners`, `LootSpawner.waitingForBuild` | What happens when one of its loot items is taken; the levels that are not stocked before they stand |
| `platform.NoteHooks.addValues` / `addShownRule` | The numbers its notes tell and which text a note shows |
| `platform.AchievementHooks.addDeathRule`, `PlaytestLog.describers` / `causeRules` / `levelNotes`, `DebugCommands.levelBuilders` | Its creatures in the achievements, the playtest log and `setlevel`; its own `/everytunnel` subcommands are another registration of the same root |
| `platform.PairedDoorBlock.locked` / `onOpened`, `MixerBlock.onPress`, the `PipeValve` marker | Shared blocks that call back into it, without naming it |

Its texts and sounds are apart too: the lang files are merged from `tools/lang/src/<part>/` (one part per chapter,
`tools/lang/common/build.py`), and its generated sounds are in their own catalog (`tools/sounds/chapter2/catalog_ch2.py`). Ids stay the mod's
(`every_tunnel:`), so worlds and saves do not change when code moves between packages.

## Entrypoints

Declared in `src/main/resources/fabric.mod.json`:

| Entrypoint | Class | Job |
|---|---|---|
| `main` | `common.EveryTunnel`, then `chapter1.Chapter1`, then `chapter2.Chapter2` | `common`: loads the config, then calls `register()` on every shared registry and hook object; then each chapter registers its own and plugs into the extension points |
| `client` | `common.client.EveryTunnelClient`, then `chapter1.client.Chapter1Client`, then `chapter2.Chapter2Client` | Registers the client effects, HUD, screens, key, packets; then each chapter's |
| `fabric-datagen` | `common.client.EveryTunnelDataGenerator` | Empty: assets are made by the Python tools instead |
| `lambdynlights:initializer` | `common.client.compat.LambDynamicLightsCompat` | Adds the flashlight beam as a dynamic light |
| `cardinal-components-entity` | `common.platform.CardinalProgress`, `chapter2.platform.Ch2Progress` | Gives every player the progress component, and Chapter 2's own |

`EveryTunnel.onInitialize()` is the table of contents of the server side. The order
matters only in that registries (items, blocks, entities, sounds) come first.

## How a server tick flows

Most of the game is driven by Fabric's `ServerTickEvents`, one hook object per concern:

```
LevelTrackingHooks  position -> PlayerLocationTracker -> LevelTriggers (zone changes)
                                   |-> AmbienceHooks, RespawnHooks, LevelEntryHooks,
                                   |   PaleManSpawner, LootSpawner, EndingHooks, IntroHooks
ResourceHooks       sprint/jumps -> ResourceSystem.step -> damage, sync packet
NoiseHooks          steps, jumps, landings, panting, game events -> NoiseSystem.emit
PaleManEntity.tick  NoiseSystem.audibleAt -> loudness (walls) -> PaleManBrain.tick -> move/hit
LoadingHooks, IntroHooks, DeathHooks, KeycardHooks, LevelEntryHooks   timed scenes
PlaytestLog         listens to everything and writes [playtest] lines
```

`LevelTriggers` is the main extension point: a system that cares about players walking
into or out of zones registers a `LevelTriggers.Listener` once, and is called on the
server thread with a `LocationChange` (level changed, zones entered, zones left). A
listener that throws is logged and does not stop the others.

## Threads

- Everything in `platform` and the plain layers runs on the **server thread**.
  `NoiseSystem` and `ResourceSystem` assume it and are not synchronised.
- `LevelManager` and `PlayerLocationTracker` are safe from any thread: the level set is
  swapped as one immutable snapshot, and locations live in a `ConcurrentHashMap`.
- `ConfigManager.gameplay` is `@Volatile` and replaced as a whole.
- Client code runs on the **render thread**. Packets from the server are handed to it with
  `client.execute { ... }`.

## Packets

All ids are `every_tunnel:<name>`. Fabric networking API (1.20.1 style,
`ServerPlayNetworking` / `ClientPlayNetworking` with `PacketByteBuf`).

| Id | Direction | Sent by | What it carries |
|---|---|---|---|
| `resources` | server → client | `ResourceSyncPacket` | Stamina, thirst, battery, flashlight on, exhausted, active, safe, energised (a food's energy), detector (Level 5, from the airlock on); rounded to 0.1, sent only on change |
| `toggle_flashlight` | client → server | `FlashlightControls` | The Flashlight key was pressed |
| `ambience` | server → client | `AmbienceHooks` | The ambience of the player's current level |
| `intro_music` | server → client | `IntroHooks` | Start or end (distort and fade) the intro song |
| `screen_fade` | server → client | `DeathHooks` | Target darkness (0 to 1) and seconds to get there |
| `loading` | server → client | `LoadingHooks` | Loading state: `0` loading, `1` ready |
| `loading_done` | client → server | `LoadingCover` | The client has drawn the world and faded in |
| `ending` | server → client | `EndingHooks` | Roll the final credits; carries the time played (long, ticks) and the deaths (var int) |
| `congrats` | server → client | `EndingHooks` | Development (`/everytunnel congrats`): open the congratulations window, same payload |
| `false_exit_fall` | server → client | `FalseExitHooks` | Play the fall's music, in the player's head |
| `director_scene_start` | server → client | `DirectorSceneHooks` | Begin the director's scene; carries where he sits (x, y, z as doubles, yaw as a float) |
| `director_scene_end` | server → client | `DirectorSceneHooks` | The scene is over; carries whether it was skipped (boolean) |
| `director_scene_skip` | client → server | `CutsceneView` | The player pressed jump a second time: end the scene now (no payload) |
| `prologue_scene_start` | server → client | `PrologueSceneHooks` | Begin Chapter 2's prologue; carries where the scientist stands (x, y, z as doubles, yaw as a float) |
| `prologue_scene_end` | server → client | `PrologueSceneHooks` | The prologue is over; carries whether it was skipped (boolean) |
| `prologue_scene_skip` | client → server | `CutsceneView` (`PrologueView.KIND`) | The player pressed jump a second time: end the prologue now (no payload) |
| `director_phrase` | server → client | `DirectorLoopHooks` | Play one of his phrases after the scene; carries its id (string) |

The Pale man's state reaches clients as tracked entity data (`PaleManEntity.brainState`),
not as a packet.

## Saved data

What the mod remembers is saved with the world, in `<world>/data/`, as vanilla
`PersistentState` files:

| File | Owner | What it remembers |
|---|---|---|
| `every_tunnel_resources.dat` | `ResourceHooks` | Each player's stamina, thirst, battery, flashlight |
| `every_tunnel_intro.dat` | `IntroHooks` | Who has had the elevator intro |
| `every_tunnel_loot.dat` | `LootSpawner` | Which loot spots were filled |
| `every_tunnel_pale_men.dat` | `PaleManSpawner` | Which Pale man spawn points have spawned |
| `every_tunnel_lights.dat` | `KeycardHooks` | The lights the keycard put out, to restore them |
| `every_tunnel_ch2_l1.dat` | `Ch2L1Build` | Which map plan Chapter 2's Level 1 was built from (its fingerprint), so it is rebuilt when the plan changes |
| `every_tunnel_ch2_l2.dat` | `Ch2L2Build` | The same for Chapter 2's Level 2, the catacombs |
| `every_tunnel_ch2_l3.dat` | `Ch2L3Build` | The same for Chapter 2's Level 3, The Archives |

`packMapWorld` leaves all of these out of the release jar, so a fresh install starts clean.

The player's progress is kept apart, with the player's own data: `platform.ProgressService`,
on Cardinal Components (`platform.CardinalProgress`; Chapter 2 keeps its own component, `chapter2.platform.Ch2Progress`: the only
classes that touch the library). It survives death and reaches that player's client; a new game clears both. Chapter 2's saved game (the last checkpoint of Levels 2 and 3: its state, counters and inventory; Level 3's also keeps a seed) is in that component;
only an empty file in the world's folder, `every_tunnel_chapter2_continue` (`ChapterRequest.setSaved`), tells the main menu, as
`every_tunnel_continue` does for Chapter 1.

Outside the world, in the game's `config/` folder: `every_tunnel/gameplay.json` (the
gameplay config) and `every_tunnel/shader_settings_applied.txt` (which shader packs
`ShaderSettings` has already set up), and, only when the developer puts them there, `every_tunnel/ch2/l1/*.json`, `every_tunnel/ch2/l2/*.json` and `every_tunnel/ch2/l3/*.json`
(edited copies of the data of Chapter 2's Levels 1 to 3, read on `/et reload`).

## Mixins

Kept to the minimum: a mixin only where Fabric API has no event.

| Mixin | Target | Why |
|---|---|---|
| `ServerWorldMixin` | `ServerWorld.emitGameEvent` | Lets the noise system hear doors, levers, chests (vanilla "vibrations"); changes nothing |
| `FlowableFluidMixin` | `FlowableFluid.canFill` | Flowing water no longer washes away the mod's own blocks (lamps, props) and drops them as items in a flooded level |
| `LivingEntityMixin` | `LivingEntity.shouldSpawnConsumptionEffects` | No vanilla sipping sound for the water bottle; it plays its own gulps |
| `ClientPlayerEntityMixin` | `canSprint` | No sprinting while exhausted (sprint is decided on the client) |
| `GameRendererMixin` | `tiltViewWhenHurt` (tail) | Shakes the camera in Level 3's tunnel collapse (`CameraShake`) |
| `InGameHudMixin` | `render`, `renderStatusBars`, `renderExperienceBar` | Hides the whole HUD while a cinematic plays, and vanilla's bars while the mod's HUD replaces them |
| `AbstractClientPlayerEntityMixin` | `getSkinTexture`, `getModel`, `getCapeTexture` | Every player wears the guard uniform in level worlds |
| `LightmapTextureManagerMixin` | `update` (gamma) | Brightness counts as Moody in the levels (a little lifted without shaders in Level 5's entry corridor game) |
| `MinecraftClientMixin` | `setScreen` | Replaces vanilla's title screen with the main menu |
| `MusicTrackerMixin` | `tick` | No vanilla music anywhere |
| `ScreenMixin` | `renderWithTooltip` | Draws the loading screen over vanilla's loading screens |
| `SplashOverlayMixin` | `render` | Draws the loading screen over the resource reload splash |
| `WorldListEntryMixin` | `openReadingWorldScreen` | Notices a world with levels opening from the world list |
| `QuickPlayMixin` | `startSingleplayer` | The same for quick play (dev runs, launchers) |
| `SoundSystemMixin` | `getAdjustedVolume`, `reloadSounds` | Silence behind the loading screen, fading in with the picture; menu music restarts after a sound reload |

## Design principles

- **Levels are data, not code.** A level is a JSON file of areas and points in the world's
  datapack; the blocks are built by a function. See [Levels](../chapter1/levels.md).
- **Forgiving input.** Config and level files never crash the game: every bad value is
  reported with its JSON path and replaced by its default, or the broken entry is skipped.
- **Vanilla stays vanilla.** Every feature checks `WorldRules.active` or
  `WorldRules.appliesTo(...)`. Creative and Spectator are exempt from the rules, so the
  map can be built by hand.
- **Generated content.** Sounds, textures, models and the map come from seeded Python
  scripts, so they can be remade from parameters. See [Python tools](tools.md).
- **Comments say why.** Every file starts with a KDoc that explains what it does and how
  it fits. This documentation summarises those headers; when in doubt, the code is right.
