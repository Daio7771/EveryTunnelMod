# Chapter 2, Level 4 (the Final Level)

*[Versión en español](../../es/chapter2/level-4.md) · [All pages](../README.md)*

The last level of Chapter 2 is the Loading Dock in 1997 and what lies under it: offices, the dock and its warehouse, the director's two fights, Rowan's
house in a bunker, the survivors' corridor, the conservation chamber and the studio where Pale Man 14 waits. It was built in phases 0 to 10 on the branch
`chapter-2/level-4` (off `chapter-2/level-3`). **Where it stands: closed.** The level was played from start to end without errors (2026-12-23); the game's ending, which starts
after its last fight, has its four parts (see *The ending*) and shipped with 2.1-beta.

Its code is under `daio7771.everytunnel.chapter2.level4` (`core`, plain Kotlin and unit tested, and `platform`; the client's classes are in `src/client`).
The KDoc header of each file is the most precise description of it.

## How it is reached

Through the Final Level door at the end of [Level 3](level-3.md) (`platform.Ch2L4.enter`), or with `/et ch2 l4 enter`. The level is built if it is not, the
pockets are emptied, stamina, thirst and battery are as `level.json` says (`start`) and the player stands in the offices. While playing it, the flashlight
and noise rules apply (`rules`).

## The state, the counters and the saved game

`core.Ch2L4State` follows the route (offices, dock, director, bunker, studio). What the player has done is kept as **counters** (`core.Ch2L4Tasks`) inside the
checkpoint's snapshot (`core.Ch2L4Snapshot`), and **the world follows them**: lamps, doors, props and hunters are put right whenever the level starts (after a
death, CONTINUE, a skip or `build rebuild`). Checkpoints (`level.json`): `start`, `before_director`, `cabin`, `director_down`, `rematch`, `director_dead`,
`bunker_entry`, `cp_studio`, `cp_exit`.

## The route

An objective panel says what to do next and a blue arrow floats over it (`core.Ch2L4Objectives`, `core.Ch2L4Guide`).

1. **The light.** Three fuses lie about the dock and the warehouse; with all three in the fuse box the lamps come on.
2. **The tape.** The recorder on the manager's desk plays the emergency call. It is heard only near the recorder, and runs on while the player is away.
3. **The last shipment.** Seal the chemical leaks, hook containers that weigh exactly the target (`level.json` `cargo`) and check the load at the crane's panel.
4. **The task list** on the manager's terminal. Ticking the last box brings the director in (a first-person cinematic; the player is mute).
5. **The run** to the control cabin, which is safe.
6. **The director** (`platform.Ch2L4Director`). He is blind: he hunts by noise, and one cut kills. He is beaten by luring him under the hooked containers
   and dropping them on him.
7. **The stairs and his return** (`platform.Ch2L4Rematch`). The bunker opens, the lights go out and he is back with a wrench. An extinguisher off the wall
   blinds him; only then, and only from behind, does the pipe hurt him. A hit takes half of the maximum health for good, so the second kills.
8. **Rowan's house** (`platform.Ch2L4House`), five rooms in a fixed order: the hall; the kitchen (gas: find the handwheel in a cupboard, shut the valve, start
   the ventilation); the dining room (move while the portraits' eyes are shut, freeze when they open); the living room (the floor gives way: cross on the
   furniture); the bedroom (of four radios, choose the higher one; after dying twice the arrow points at it).
9. **The survivors' corridor**, where the old workers only watch, and **the conservation chamber**, with the broken capsule and loose notes to read.
10. **The studio** (`platform.Ch2L4Boss`). Guard 14 becomes Pale Man 14 while Rowan speaks through the wall speakers. A shotgun, one shell at a time off the
    floor; only a shot in the gem on his back counts. A charge dodged into a pillar stuns him; half way he is enraged. Two hits kill the player and the fight
    starts again from the door.

Every number of the fights and the traps is in `level.json` (`director`, `rematch`, `house`, `boss`).

## The ending, part 1: the way out

When Pale Man 14 dies, `platform.Ch2L4Exit` plays a first-person scene of about 50 seconds (timings and places: `core.Ch2L4ExitScript`). At dawn dock 1's
garage shutter rolls up on a fenced police yard; the player walks out and watches Rowan arrested: hands up, cuffed, walked past them head down without a look,
and driven away: the car turns at the junction beyond the gate and is lost to the west
(the client drives it, in step with the camera). Nobody speaks (police radio static only). It is skipped by **holding** the jump key. It ends with the player in the yard at the checkpoint
`cp_exit`; leaving the game before that plays it again. The yard is part of the map (`layout.json`, `yard`) behind its own gate, `garage_night`, which only
the ending opens. The patrol car is `tools/entity/chapter2/police_car.py`; the engine, the car and the birds are CC0 recordings (`SOURCES.md`).

## The ending, part 2: the newspapers

Right after it, `platform.Ch2L4News` plays a scene of about 43 seconds drawn over the screen (`client.Ch2L4NewsView`; timings and camera:
`core.Ch2L4NewsScript`; the table in perspective, the pages' bending, light, shadows and focus: `core.Ch2L4NewsStage`). Three front pages of The Daily News land on a table under a lamp: Noname shut for good, a fortune for the survivor, and,
in the corner of a page about a spring fair, the tunnels to be sealed. A narrator sums each one up (AI voice, ElevenLabs, `ch2_l4_voices.py
--news <folder>`), with subtitles. Held jump skips it; until it has been watched or skipped, entering the level plays it again. The pages (English
and Spanish, the filler blurred past reading) and the table are made by `tools/gui/chapter2/news_art.py`: they look as Minecraft does: the photographs and the table
are scenes of blocks (`news_scenes.py`, drawn by `news_trace.py`; it needs `numba`) and the type is a pixel font (`pixel_font.py`). It ends on black.

## The ending, part 3: the broadcast

After the newspapers, `platform.Ch2L4Origins` plays a teaser of about 14 seconds for The Origins: Masterface, live in November 1993, in the picture of
a television of that year, with no cinema bands (`client.Ch2L4OriginsView`; timings: `core.Ch2L4OriginsScript`; the picture: `core.Ch2L4OriginsStage`).
Black with a clock and a hum, a switch, the camera closes in while he does not move, two sentences (an AI voice through a broadcast effect written in
Python, `ch2_l4_voices.py --origins <folder>`, with subtitles), his mask tilts, black, and the title with its "Coming soon" line. The sounds are one
track (`ch2_l4_sfx.py`, `origins_bed`). The pictures are the author's poster layers, scaled by `tools/gui/chapter2/origins_art.py <folder>`. It is
skipped and remembered as the newspapers are (`Ch2L4EndingPart`).

From the boss's death to the broadcast the screen stays black between one scene and the next (`SceneCurtain`), and the world is silent under the two
drawn scenes (`WorldHush`).

## The ending, part 4: the credits

After the broadcast the server marks the game finished (CONTINUE is gone, as after Chapter 1) and the client shows the credits
(`client.Ch2L4CreditsScreen`; timing in `core.Ch2L4CreditsScript`; strokes, camera and dust in `core.Ch2L4CreditsChalk`, drawn by
`client.Ch2L4CreditsPen`). Their song (`music.ch2l4.credits`, 4:18, at the music volume) begins with them and ends over the sealed door; then, in
silence, the knocks: 4:26 in all. The song is composed in code by Claude from CC0 sounds and directed by the author
(`tools/sounds/common/own/SOURCES.md`). They take up the manner of Chapter 1's: on black, line drawings in chalk
that draw themselves and then take their colors, those of the mod's own characters and blocks. In order: the opening at the mouth of a tunnel;
eight screens, each with a drawing to one side and, on the other, its title typed out and its lines one by one; what the game was made with; the
thanks; and the sealed door, on which someone knocks three times. Each drawing has a layer behind and one in front that slide as the camera
moves, and between one drawing and the next the chalk comes off as dust that gathers into the new one. The strokes (`credits/ch2.json`) and the
color pictures (`textures/gui/ch2_credits/`) are written by `tools/gui/chapter2/credits_art.py`. Holding the jump key skips. Then the main menu
and Chapter 2's thank-you window (`client.Ch2L4ThanksScreen`); Chapter 1's is another. The texts are `every_tunnel.ch2.credits.*`.

## Leaving in the middle of the ending

Each part is remembered once it has been watched or skipped (the counters `arrest`, `news`, `origins` and `credits` in the checkpoint's
snapshot). Leaving the game during one of the first three plays that part again from its start on coming back. The credits count as soon as they
begin: the game is then finished, even if it is left before they end.

## Light and sound

The level is in half-dark: invisible fill light is low everywhere (`layout.json`, each style's `light`), and the dock and warehouse get a little more once the
fuses are in (`platform.Ch2L4Build`). The flashlight and the lamps do the rest.

Each zone has its ambience; music plays only in the run, the portraits' trap and Pale Man 14's fight (`core.Ch2L4Soundscape`), and goes down while Rowan
speaks. The director's chainsaw is a loop that follows him (`client.Ch2L4SawSound`). Sounds are made by `tools/sounds/chapter2/`: `ch2_l4_audio.py`
(ambience and music, synthesized), `ch2_l4_sfx.py` (effects from free recordings, listed in `tools/sounds/common/cc0/SOURCES.md`) and `ch2_l4_voices.py`
(the director's and Rowan's AI voices, the ending's narrator and broadcast, and the author's emergency call).

## Map and data

The map is generated: `python3 tools/map/chapter2/ch2l4/generate.py --install` writes `map.json` and `anchors.json` into `data/every_tunnel/ch2/l4/` from
`layout.json` and `level.py`; `level.json` is edited by hand. The level is built at (1024, 64, 1792). After changing the map, run `/et ch2 l4 build rebuild`.

## Debug commands (test jars only)

| Command (after `/et ch2 l4`) | What it does |
|---|---|
| `enter` | Begins the level |
| `build`, `build rebuild` | Builds the level, or clears it and builds it again |
| `tp <anchor>` | Goes to a place without beginning the level |
| `state`, `checkpoint`, `checkpoint take <id>`, `tasks`, `tasks reset` | Shows or changes the progress |
| `skip`, `skip <part>` | Jumps over the current part, or to one (`fuses`, `tape`, `cargo`, `tasklist`, `run`, `director`, `scare`, `rematch`, `stairs`, `gas`, `portraits`, `floor`, `radios`, `survivors`, `chamber`, `boss_intro`, `boss_1`, `boss_2`); `skip ending` puts you just after Pale Man 14 dies: the whole ending plays |
| `scene <name>` | Plays a cinematic: `meeting`, `scare`, `director_death`, `boss_intro`, `boss_death`, `exit` (the ending), `news` (its newspapers), `origins` (the broadcast), `credits` |
| `director spawn\|reset\|down\|rematch`, `boss` | Starts or ends a fight |
| `door open\|shut` | The dock's industrial door |
