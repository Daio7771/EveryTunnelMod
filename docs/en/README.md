# Every Tunnel: technical docs

Every Tunnel is a singleplayer psychological horror mod for Minecraft 1.20.1 (Fabric,
Kotlin). The player is the new night-shift security guard of the Noname Complex, an
abandoned underground facility. The current release (2.1-beta) is Chapter 1, with five levels, and Chapter 2 (its prologue, a factory, the catacombs below, the Archives and the Final Level with the game's ending), both complete. Chapter 1's levels: Level 1 (B1)
has no enemies and teaches the player to listen; Level 2 (B2) adds the Pale man, who is blind and
hunts by sound; Level 3 (B3) has the Observer, who only sees; Level 4 (B4), the VIP lounge, is all
puzzles and no risk; Level 5 (B5), the laboratory, has the Hunters and the Distortions, and ends with
the director's scene, a fall and the credits. Sound design is the core of the mod.

*[Versión en español](../es/README.md)*

## Who these pages are for

- **Modders** who want to understand, change or extend the mod.
- **AI assistants** working on the code: start with [Contributing](contributing.md), which
  lists the rules of the project, then [Architecture](common/architecture.md).
- **Players** who want to know more than the [player guide](guide/01-how-to-play.md) says.

## Pages

Read them in this order the first time:

| Page | What it covers |
|---|---|
| [Architecture](common/architecture.md) | Layers, source sets, entrypoints, threads, packets, saved data, mixins |
| [Game flow](common/game-flow.md) | From the main menu to the end credits, step by step |
| [Levels](chapter1/levels.md) | The level JSON format, zone and spawn point tags, how levels are built |
| [Player systems](common/player.md) | Stamina, thirst, flashlight, HUD, loot, world rules, the config file |
| [Noise and the Pale man](chapter1/noise-and-pale-man.md) | The noise system, his hearing AI, his entity and music |
| [Audio](common/audio.md) | Every sound event, the client players, how sounds are made |
| [Graphics](common/graphics.md) | With and without shaders, lights, brightness, textures, art direction |
| [Cinematic system](common/cinematic-system.md) | The director's scene (guided camera, voice, subtitles, skipping), the fall, the final credits and Chapter 2's prologue |
| [Chapter 2, Level 1](chapter2/level-1.md) | The factory level, built in phases on a private branch: its state machine, its JSON data files (and how to tune them with `/et reload`) and its debug commands |
| [Chapter 2, Level 2](chapter2/level-2.md) | The catacombs under the factory, built in phases on a private branch: the way in down Level 1's manhole, its states, checkpoints and Chapter 2's saved game, the map made from `layout.json` by its generator and checks, its data files and its debug commands |
| [Chapter 2, Level 3](chapter2/level-3.md) | The Archives, built in phases on a branch: the wake after Level 2's lift, its counters and saved game, the objects and pillars, the Archivists' maze, the Ventilation's EXIT and the white area (the window and the Tesseract's garages), the chase and the lift's ending, the map from `layout.json`, its data files and debug commands |
| [Chapter 2, Level 4](chapter2/level-4.md) | The Final Level: the Loading Dock, the director's two fights, Rowan's house, Pale Man 14, the game's ending, its light, sounds, map and debug commands |
| [Python tools](common/tools.md) | The generators for map, sounds, blocks, entity art and GUI |
| [Building and release](common/building-and-release.md) | Gradle tasks, dev worlds, the release jar |
| [Debugging](common/debugging.md) | Debug commands and the `[playtest]` log |
| [How-to recipes](common/how-to.md) | Adding a level, a sound, a block, a tip, a config value... |
| [Code map](common/code-map.md) | Every source file and what it does |
| [Contributing](contributing.md) | Conventions, creature life cycles, testing, commits, rules for AI assistants |

## Player guide

These pages are also shown in game (main menu, GUIDE):

1. [How to play](guide/01-how-to-play.md)
2. [Noise](guide/02-noise.md)
3. [Graphics and mods](guide/03-graphics-and-mods.md)
4. [Technical data](guide/04-technical-data.md)

## Quick facts

| | |
|---|---|
| Minecraft | 1.20.1, Fabric Loader 0.19.5 |
| Language | Kotlin 2.4 (and a few Java mixins), Java 17 target |
| Mod id | `every_tunnel` |
| Package | `daio7771.everytunnel` |
| Required (bundled in the jar) | Fabric API, Fabric Language Kotlin, GeckoLib |
| Required (installed by the player) | LambDynamicLights, Cardinal Components |
| Recommended | Sound Physics Remastered, Sodium + Iris + Indium |
| Licence | All rights reserved (everything own; MIT up to 0.2.0), CC0 recordings, one CC BY song |
