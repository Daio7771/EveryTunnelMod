# Building and release

*[Versión en español](../../es/common/building-and-release.md) · [All pages](../README.md)*

## Requirements

- **JDK 17** for the game and **JDK 21** for Gradle. `./gradlew` finds them on its own.
- Everything else (Minecraft, Fabric, libraries, the dev-only mods) is downloaded by the
  build.
- Python 3 for the [tools](tools.md), only when changing generated content.

## Gradle tasks

| Task | What it does |
|---|---|
| `./gradlew build` | Compiles, runs the unit tests, builds the jar in `build/libs/` |
| `./gradlew test` | Only the unit tests |
| `./gradlew build -PtestBuild` | A test jar (what CI builds): the debug commands (`/everytunnel ...`, `/et ...`) are on in it (`DevWorlds.commands`); with cheats off, Open to LAN with cheats on to use them. It also has the Chapter 2 test menu (F8: buttons to go to a level, skip ahead, give survival items; `chapter2.client.Ch2HackMenuScreen`). A release is built without it |
| `./gradlew runClient` | The game, at the main menu |
| `./gradlew runClientMapWorld` | Straight into `noname_complex` (quick play). Fails early if the world or its datapack is missing |
| `./gradlew runClientDevWorld` | Straight into `dev_flat`, the superflat test world |
| `./gradlew everytunnerBuild` | The release jar: `build/libs/everytunnel-<version>.jar` |
| `./gradlew runDatagen` | Fabric data generation (no providers; assets come from the Python tools) |

Dev runs live in `run/` (not in git) and always log in as `Dev`, so worlds keep the player.
They also load the recommended mods (Sound Physics Remastered, Sodium, Iris, Indium) and
LambDynamicLights. The runtime classpath pins LWJGL to 3.3.1, because Sodium 0.5 refuses
the 3.3.2 Loom brings.

## Dev worlds

Both have to be created once, by hand: `./gradlew runClient`, then a **Superflat** world
with **commands allowed**, named exactly:

- `noname_complex`, the map. Then run `python3 tools/map/common/map_generator.py` to install the
  levels. The mod rebuilds them every time the world opens.
- `dev_flat`, for tests. Copy `examples/dev_flat_datapack/every_tunnel_levels` into
  `run/saves/dev_flat/datapacks/`. Its `level_2` has a Pale man spawn point.

**Starting from the same point every launch** (`platform.DevWorlds`, dev only): open the
world, stand where you want to start, run `/everytunnel devworld save` and quit. The world
is copied to `run/dev_templates/`, and each launch of the dev client puts it back before
opening it. `/everytunnel devworld forget` turns it off.

**A new PC:** install JDK 17 and 21; `./gradlew runClient` and create `noname_complex` as
above; `python3 tools/map/common/map_generator.py`; `./gradlew runClientMapWorld`.

## The release jar

`./gradlew everytunnerBuild` → `build/libs/everytunnel-<version>.jar` (about 26 MB). One jar
with everything except Fabric Loader, LambDynamicLights and Cardinal Components:

| Inside | How |
|---|---|
| The mod | `remapJar` |
| Fabric API, Fabric Language Kotlin, GeckoLib | jar-in-jar (`include`); Fabric Loader uses a newer copy if the player has one |
| The map world | `packMapWorld` zips `run/saves/noname_complex` into `every_tunnel/world/noname_complex.zip`. Without that world (CI, a fresh clone), `python3 tools/map/common/world_template.py` makes it from `tools/map/common/world_template/` (its `level.dat`: Superflat, no player; `--from <level.dat>` remakes it), then `map_generator.py` installs its levels; it has no regions, the mod builds the levels on opening. CI (`.github/workflows/build.yml`) does both |
| The player guide | `copyGuide` copies `docs/<lang>/guide/*.md` to `assets/every_tunnel/guide/<lang>/` |
| `LICENSE.txt`, `CREDITS.md` | Renamed with the mod's name; the CC BY credit has to travel with the mod, and the credits list the bundled libraries |

`packMapWorld` leaves out what belongs to whoever played the world: `playerdata/`,
`stats/`, `advancements/`, `session.lock`, `level.dat_old`, the mod's saved state
(`data/every_tunnel_*`), `data/chunks.dat` (force-loaded chunks), the saved mobs and items
(`entities/`: without the mod's record of having spawned him, a packed Observer would come
as a second one) and stray archives in `datapacks/`. It packs the world as
it is **at that moment**, so build the map first (and empty Chapter 2's Levels 1 and 2 with `/et ch2 l1 unbuild` and `/et ch2 l2 unbuild`: their region files would travel in the zip; Level 3 has no `unbuild` yet, so do not enter it in the world you pack). Without that world (a fresh clone), the
jar simply has no map.

Not bundled, for licence reasons:

- **LambDynamicLights**, required (`depends`): since 3.0 it is under the Lambda License,
  which does not allow sharing its jar without the author's written approval. Players
  install it; without it Fabric Loader stops at start-up and names it. (0.1.0 and 0.2.0
  bundled 4.4.0; 2.3.2, MIT, has a different API.)
- **Cardinal Components**, required (`depends`): MIT, so it could be bundled, but it is left
  out by choice and players install it. The mod compiles against two modules (base and
  entity); on Modrinth they come as one file.
- Sodium, Iris, Indium, Sound Physics Remastered, in `recommends` in `fabric.mod.json`.

### What a player does

1. Install Fabric Loader 0.19.5 or newer for Minecraft 1.20.1.
2. Put `everytunnel-<version>.jar`, LambDynamicLights (4.4.0 or newer) and Cardinal Components (5.2.3 or newer) in `mods/`.
3. Optionally: Sodium + Iris + Indium and a Complementary shader pack, and Sound Physics
   Remastered.
4. Start the game: the menu opens on Chapter 1, so press NEW GAME. SELECT CHAPTER switches to Chapter 2, which is locked until Chapter 1 is finished.

On first launch `client.MapWorldInstaller` unpacks the world into `saves/noname_complex`,
removes the stored player and makes it Survival. A later mod version only replaces the
world's datapacks and `resources.zip`.

## Publishing on CurseForge

[`CURSEFORGE.md`](../../../CURSEFORGE.md) at the repository root is the project's description,
exactly as players see it. To update it on CurseForge, open the file on GitHub, use **Copy
raw file**, and paste it into the description editor in **Markdown** mode. It links to GitHub
with full URLs, because relative links do not work there; its header and section titles are images
(`docs/media/curseforge_*.png`, from `tools/gui/common/curseforge_banners.py`) that show once they are on `main`.

When uploading:

| Field | Value |
|---|---|
| Summary (the line under the name) | `You are the new night-shift security guard of the Noname Complex, an abandoned underground facility. Two complete chapters of psychological horror, where sound is the game.` |
| Project icon | `docs/media/logo.png` (512×512) |
| Game version | 1.20.1 |
| Mod loader | Fabric |
| Java | 17 |
| Relations: Required Dependency | LambDynamicLights, Cardinal Components |
| Relations: Embedded Library | Fabric API, Fabric Language Kotlin, GeckoLib (inside the jar) |
| Relations: Optional Dependency | Sound Physics Remastered, Sodium, Iris, Indium |
| License | All Rights Reserved. The CC BY 4.0 music credit must stay in the description |
| Source | https://github.com/Daio7771/EveryTunnelMod |
| Issues | https://github.com/Daio7771/EveryTunnelMod/issues |
| File | The release jar (`everytunnerBuild`), display name `Every Tunnel Beta v<number>` (e.g. `Every Tunnel Beta v2.1`), release type **Beta** (see below) |
| File changelog | What changed in this version, for players |

The same jar goes to the repository's
[Releases](https://github.com/Daio7771/EveryTunnelMod/releases), which `README.md` and
`INSTALL.md` link to.

## Versions

All in `gradle.properties`:

| Component | Version |
|---|---|
| Minecraft / Yarn | 1.20.1 / 1.20.1+build.10 |
| Fabric Loader | 0.19.5 |
| Fabric API | 0.92.12+1.20.1 |
| Fabric Language Kotlin | 1.14.2+kotlin.2.4.21 |
| GeckoLib | 4.8.4 |
| LambDynamicLights | 4.4.0+1.20.1 |
| Cardinal Components | 5.2.3 |
| Sound Physics Remastered (dev) | fabric-1.20.1-1.5.1 |
| Sodium / Iris / Indium (dev) | 0.5.13 / 1.7.6 / 1.0.36 |
| Mod version | `mod_version` (2.1-beta, shown in the main menu as "v2.1-beta": the line is `menu.every_tunnel.version`, which takes the version) |

## Open release questions

Decided: the `[playtest]` log stays on (it helps with GitHub issues), and the shader packs
recommended are Complementary Reimagined, Bliss Shaders and Photon Shaders (tested), though any
shader pack works.

Release type on CurseForge: 2.1-beta (both chapters complete) is a **Beta**; move to **Release** once a jar has passed a clean-instance test (a new launcher instance with only
LambDynamicLights and Cardinal Components) and a few players' logs have come back without
mod errors. Also open: the world resource pack prompt, and whether the jar still needs the
pre-built regions (the map rebuilds on every open anyway).
