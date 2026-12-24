# Installing Every Tunnel

Every Tunnel is one file. It carries the map and most libraries it needs, so the only things
to install with it are Fabric Loader, LambDynamicLights and Cardinal Components API.

- [1. Install Fabric Loader](#1-install-fabric-loader)
- [2. Add Every Tunnel](#2-add-every-tunnel)
- [3. Play](#3-play)
- [Recommended mods](#recommended-mods)
- [Shaders](#shaders)
- [Settings](#settings)
- [Updating and uninstalling](#updating-and-uninstalling)
- [Troubleshooting](#troubleshooting)

## 1. Install Fabric Loader

You need **Minecraft 1.20.1** with **Fabric Loader 0.19.5 or newer**. Forge and NeoForge are
not supported.

**Official Minecraft Launcher**

1. Download the installer from [fabricmc.net/use](https://fabricmc.net/use/installer/) and
   run it.
2. Choose Minecraft **1.20.1** and the latest loader version, then **Install**.
3. The launcher now has a profile called `fabric-loader-1.20.1`.

**CurseForge app, Modrinth App, Prism Launcher**

Create a new profile (instance) for Minecraft **1.20.1** with the **Fabric** loader. If you
install Every Tunnel from the CurseForge app, it does this for you.

## 2. Add Every Tunnel

Download the Every Tunnel `.jar` from
[Releases](https://github.com/Daio7771/EveryTunnelMod/releases) (or from CurseForge) and put it
in your profile's `mods` folder:

| Launcher | `mods` folder |
|---|---|
| Official launcher, Windows | `%appdata%\.minecraft\mods` |
| Official launcher, macOS | `~/Library/Application Support/minecraft/mods` |
| Official launcher, Linux | `~/.minecraft/mods` |
| CurseForge, Modrinth App, Prism | Open the profile and use its "Open folder" or "Mods" button |

Then download **[LambDynamicLights](https://modrinth.com/mod/lambdynamiclights/versions?g=1.20.1)**
(also on CurseForge), version 4.4.0 or newer for Minecraft 1.20.1, and put it in the same
`mods` folder. It gives your flashlight its light.

Do the same with **[Cardinal Components API](https://modrinth.com/mod/cardinal-components-api/versions?g=1.20.1)**, version 5.2.3 or newer for Minecraft
1.20.1. It keeps your progress. The CurseForge app installs both for you along with Every
Tunnel.

Do **not** add Fabric API, Fabric Language Kotlin or GeckoLib separately: they are inside
Every Tunnel. If you already have newer copies of them, that is fine too.

## 3. Play

1. Start the `fabric-loader-1.20.1` profile (or your Fabric 1.20.1 profile).
2. Each start opens with a warning (flashing lights, sudden loud noises, jumpscares, and that the
   game is a beta). After a few seconds, press any key.
3. The Every Tunnel main menu replaces Minecraft's title screen. Press **NEW GAME** to start Chapter 1.
4. **Chapter 2** is under **SELECT CHAPTER**. It is locked, with a spoiler warning, until you
   finish Chapter 1.

The first start puts the map in your worlds as **Noname Complex**. The map is rebuilt behind the
loading screen each time, which takes a moment. The game saves at the start of each level:
**CONTINUE** takes you back to the last one (Chapter 2 keeps its own saved game). To start over, press **Ctrl+Shift+D** in the main menu.

New to the game? Open **GUIDE** in the main menu first.

## Recommended mods

None of these are required. Each one makes the game better:

- **[Sound Physics Remastered](https://modrinth.com/mod/sound-physics-remastered)**: echoes
  and sound muffled through walls. The game's sounds are made dry, for it. Strongly
  recommended.
- **[Sodium](https://modrinth.com/mod/sodium)**, **[Iris](https://modrinth.com/mod/iris)** and
  **[Indium](https://modrinth.com/mod/indium)**: better performance and shader support. Use
  the versions for Minecraft 1.20.1 (Sodium 0.5.x with Iris 1.7.x).

Put them in the same `mods` folder.

## Shaders

The game is tuned for **[Complementary Reimagined](https://modrinth.com/shader/complementary-reimagined)**.

1. Install Sodium, Iris and Indium (above).
2. Put the Complementary Reimagined `.zip` in the `shaderpacks` folder, next to `mods`.
3. In game: **Options → Video Settings → Shader Packs**, select it.
4. In the shader pack's settings, set **RP Support** to **labPBR** to see the surfaces in full
   detail.

On its first start, Every Tunnel turns **colored lighting** off in Complementary (and the
reflections that depend on it). **Leave it off**: with it on, the lamps and your flashlight
light nothing.

**Bliss Shaders** and **Photon Shaders** have been tested too, and any other shader pack should work. Only Complementary is set up for you.

## Settings

- **Headphones.** You need to hear where sounds come from.
- **Music volume on.** The music tells you what the Pale man is doing.
- **Brightness** always counts as "Moody" in the levels. That is intended: the dark is part of
  the game.
- **Language:** the game follows Minecraft's language (English or Spanish); change it in
  Options → Language. The messages painted on the walls stay in English in both.

## Updating and uninstalling

- **Updating:** replace the old `.jar` with the new one (from 1.0.1 too). The map is updated on the next start.
- **Uninstalling:** remove the `.jar`. The map stays in your worlds as `noname_complex`;
  delete it from the world list if you don't want it.

## Troubleshooting

**The game crashes on start, or the mod is not loaded.**
Check that the profile is Minecraft **1.20.1** with **Fabric** (not Forge or NeoForge), and
that Fabric Loader is 0.19.5 or newer. If the error says LambDynamicLights or Cardinal
Components is missing, install it (step 2). The crash report names the mod that failed.

**"The map is missing. Reinstall the mod."**
The Noname Complex world was deleted or moved. Close the game; on the next start Every Tunnel
puts it back.

**Everything is very dark.**
Without shaders, your flashlight (key **F**) lights a round spot in the middle of the screen;
that is normal. If the flashlight does nothing, its battery may be empty: hold use with a
battery in your hand to change it.

**With shaders, the lamps and the flashlight give no light.**
Complementary's colored lighting was turned back on. Turn it off in the shader pack's settings.

**I want Minecraft's normal title screen.**
Press **Ctrl+Shift+V** in the main menu. Press it again to come back.

**Something else is wrong.**
[Open an issue on GitHub](https://github.com/Daio7771/EveryTunnelMod/issues) with your
`logs/latest.log` (in the `logs` folder, next to `mods`).

**Is it made with AI?**
The character voices (the Director's in Level 5; the scientist's, the supervisor's, the coworkers'
and the workers' in Chapter 2) are generated with AI (ElevenLabs library voices). The design and
story are the author's own, and so is Chapter 1's music; Chapter 2's menu theme and the song of its
credits were composed in code by Claude from CC0 sounds, directed and approved by the author. AI tools also helped with the code,
the tools that generate the game's assets, and parts of the text.
