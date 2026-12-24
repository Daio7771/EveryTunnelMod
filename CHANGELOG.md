# Changelog

## 2.1-beta (2026-12-24): Chapter 2 complete

Chapter 2 is no longer a demo: this version adds its **Final Level** and the game's ending. Chapter 1 is
unchanged. This is a beta: not all of the game has been polished yet. The requirements are the same
(Minecraft 1.20.1, Fabric Loader, LambDynamicLights and Cardinal Components API).

### What is new

- **Chapter 2, Level 4: the Final Level.** It begins past Level 3's last door.
- **The game's ending**, with its own credits and their own song.
- A warning at every start: flashing lights, jumpscares, and that the game is still in development.
- New sounds, voices and secrets.

Updating from 2.0.3-demo: replace the old jar in mods/. The map updates itself on the next launch.

## 2.0.3-demo: Chapter 2, Level 3

Chapter 1 is unchanged and complete. This version adds **Level 3 (the Archives)** to the Chapter 2 demo.
The requirements are the same (Minecraft 1.20.1, Fabric Loader, LambDynamicLights and Cardinal Components API).

### What is new

- **Chapter 2, Level 3: the Archives.** A floor of offices and a maze of files, a chase down a long corridor,
  a lift, and what lies beyond it. The demo ends at its last door.
- New sounds, voices and secrets for the level.

### Known issues

- The demo ends at Level 3's last door, with a "To be continued" card.

Updating from 2.0.0-demo: replace the old jar in mods/. The map updates itself on the next launch.

## 2.0.0-demo: Chapter 2 demo

Chapter 1 is unchanged and complete. This version adds a demo of Chapter 2. The requirements are the
same (Minecraft 1.20.1, Fabric Loader, LambDynamicLights and Cardinal Components API).

### What is new

- **Chapter 2 (demo).** A prologue; **Level 1**, a factory where you are the new hire; and
  **Level 2**, the catacombs below it, with the Stone Maw.
- **SELECT CHAPTER** in the main menu. Each chapter has its own menu, scene and music. Chapter 2 unlocks
  when you finish Chapter 1 (the achievement "Nothing in There"); until then it only warns you about spoilers.
- **10 new achievements** in a Chapter 2 tab, some of them hidden.
- **Chapter 2's progress.** Level 1 is not saved: leaving the game gives you back your Chapter 1 place.
  Level 2 has checkpoints, and CONTINUE takes you back to the last one. Each chapter keeps its own saved game.
- New music, voices and sounds, and a few secrets.

### Known issues

- The guards' lines in Level 1 are text only: their voices are not recorded yet.

Updating from 1.0.1: replace the old jar in mods/. The map updates itself on the next launch.

## 1.0.1

Fixes and small changes since 1.0. The requirements are the same (Minecraft 1.20.1, Fabric Loader,
LambDynamicLights and Cardinal Components API).

### Changes

- **Food gives you energy.** Eating a plate, popcorn or a snack now also gives you 10 seconds of
  unlimited energy: sprinting and jumping cost nothing and the energy bar turns gold. Eat another
  before it ends and it is wasted. You can eat at full health, too.
- **The radiation detector is part of your gear.** In Level 5 there is nothing to pick up: it works
  from the airlock on. It does not work in the dark corridor that leads in.
- **What you no longer need stays behind.** The Employee of the Month's keycard is taken from you
  when you reach Level 3, and the master card and its four corners when you reach Level 5.

### Fixes

- The watcher of Level 3 still did not appear when you pressed CONTINUE inside Level 3. This time he does.
- Picking up a box or a book and moving it about in the inventory screen could leave one more of it
  than there should be (eleven boxes). It no longer does.

Updating from 1.0: replace the old jar in mods/. The map updates itself on the next launch.

## 1.0: Chapter 1 complete

What is new since 0.4. The requirements are the same (Minecraft 1.20.1, Fabric Loader,
LambDynamicLights and Cardinal Components API).

### Level 5: the laboratory

- **A way in.** From Level 4's dark stretch, through a steel frame and a long dark corridor
  between library shelves where something follows you, to an airlock.
- **A laboratory on three floors**, in the same cold look, with its own sounds: locked doors and
  levers, a fuse box that has to be filled before the stairs work, test chambers, a chemical
  puzzle whose answer changes every game, computers with files and company papers, and a flooded
  drain under it all. Deep water is not safe: keep to the catwalks.
- **New creatures.** Hunters, who come in threes and hunt by sight; Distortion Clouds, which you
  must not look at; and Distortion Juniors, which follow them.
- **New tools.** A wrench, and a radiation detector that clicks like a Geiger counter.
- **A final scene and a new ending**, with new final credits and a congratulations window when
  you return to the menu: the Observer with his coffee, and the time you played and your deaths
  over the whole game.

### Everything else

- **Spanish (Spain) translation** of the whole game: menus, items, signs, notes, subtitles and
  credits. Every Spanish locale uses it. The messages painted on the walls stay in English.
- **Death screen** that names what killed you, with a tip and a "Try again" button.
- **A new achievement**, "Nothing in There": 11 in all.
- **The main menu shows the version as "v1.0"**, without the beta tag.
- **Level titles and the laboratory's computers follow the game's language.**

### Fixes

- The watcher of Level 3 did not appear if you opened the world inside Level 3 (for example,
  with CONTINUE). It does now.
- Level 5's entry corridor was almost black without a shader pack. Without shaders the dark is
  now lifted a little while its game runs (`game_dark_lift` in `gameplay.json`; shader packs are
  untouched).
- The Cloud in the corridor to Level 5 could vanish just before its mini-game, taken by the
  map's own clean-up. It stays now.
- Hunters and Distortion Clouds had no glowing eyes without a shader pack (white and purple).
  They glow with vanilla graphics too.
- Credits and achievements no longer run into each other or off the screen with longer
  translations. The same goes for Level 3's lettering and the Observer's warning, which now
  shrinks to fit or takes two lines.
- The notes and the credits now agree on who Rowan, Daniel and the Observer are.

Earlier versions: see [Releases](https://github.com/Daio7771/EveryTunnelMod/releases).
