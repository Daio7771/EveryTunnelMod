# Chapter 2, Level 3

*[Versión en español](../../es/chapter2/level-3.md) · [All pages](../README.md)*

Level 3 of Chapter 2 is The Archives: the offices the lift's fall drops the scientist into. A reception, a corridor of offices, a theatre, a room of six
pillars and a Big Door, a maze watched by the Archivists, a ventilation duct whose EXIT door never opens, a white void behind it, seven garages that
stop being what they were (the Tesseract), and a corridor to run down with a wall of void behind, ending at a lift; the lift hands the player over to the scientist's past and to the library of the fourth dimension, which ends at the "Final Level" door. It was built in phases (F1 to F12) on
the branch `chapter-2/level-3` (off `chapter-2/prologue`), and the pull request back into `chapter-2/prologue` is taken out of draft when the level closes.
**Where it stands: closed, F12 done** (F9 textures, light, sounds and the window; F10 the level's own blocks; F11 the lift's hand-over; F12 the Past and the library, below), ready for the user's test in game: nothing of F12 has been seen in the client yet.

Its code is under `daio7771.everytunnel.chapter2.level3` (`core`, plain Kotlin, and `platform`; the client's classes are in `src/client`), apart from the
base game, which never names it (see [Architecture](../common/architecture.md#chapters)). Its named places use Level 1's anchor format
(`level1.core.Ch2L1AnchorsParser`); its map is built by `platform.Ch2L3Build` (a `MapBuild`) from `data/every_tunnel/ch2/l3/map.json`, which the map generator writes.

## How it is reached

**Down Level 2's lift, without a break.** At the end of Level 2 the service lift falls (`level2.platform.Ch2L2Ending`); the level is built if it is not, and the
player wakes on the floor of the reception (`platform.Ch2L3Wake`: out of the fall's black, rising to the player's eyes, skippable). The first checkpoint is
taken when they are awake, not before: leaving the world during the fall or the wake makes CONTINUE stand them in the lift again and play the fall from its start.

On arriving (`platform.Ch2L3.enter`) the pockets are emptied (nothing is carried over from Level 2), stamina, thirst and battery are as `level.json` says
(`start`: all full), the lamps too (`lights`), and the player stands at the wake anchor. **Playing it** (`Ch2L3.active`), `Chapter2` gives the base game's
survival through `PlayerRules`: the player can be hurt, thirst and the battery run down, the bars are drawn, the steps make noise (`rules`).

## The state, the counters and the saved game

`core.Ch2L3State` has only two states, `START` and `AWAKE`: the level is not a line of encounters with a state each (Level 2's way) but a set of places
that each work out what to do from **counters** (`Ch2Progress.ch2L3Counter`) and the **zone** the player stands in. The counters live inside the
checkpoint's snapshot (`core.Ch2L3Snapshot`), so a death takes back what was done since, and **the world follows the counters**: the props, the pockets, the
placed pillars, the Big Door, the red walls and the hunters are put right by one sync (`Ch2L3Objects.sync`) whenever the level starts. The ones in use:

| Counter | Meaning |
|---|---|
| `obj_<office>` (1/0) | The object of that office has been picked up (`blueprint`, `hard_hat`, `flask`, `geiger`, `guard_light`, `wire_cube`, and the two Loot offices `loot_a`, `loot_b`) |
| `loot_thrown` (0..2) | Loot thrown; the Loot owed is the Loot picked up minus this |
| `placed_<id>` (1/0) | That object is on its pillar |
| `redwall_<n>_closed` (1/0) | Red wall `n` has shut behind the player |
| `wrench_taken`, `wrench_kills` | The wrench is taken; how many Archivists it has killed (it breaks at `objects.wrenchUses`) |
| `killed_<post>` (1/0) | That post's Archivist is dead and is not put again until a death takes the counter back |

**Checkpoints** (`level.json`, `checkpoints`; walking into the zone, once, takes it if it lies ahead of the last one taken): `reception` (`reception_wake`),
`pillars` (`cp2_pillars`), `ventilation` (`cp3_ventilation`, the red walls are then shut for good), `white_room` (`cp4_white_room`) and `chase`
(`cp5_chase`). Two CRT screens save too (below). A death brings the player back to the last place saved with that moment's state, counters and pockets, full of
health and resources, and starts the level again there (`Ch2L3.onStart`); CONTINUE (`Ch2L3.continueFromMenu`) does the same from the menu and keeps the way back
to Chapter 1 (`Ch2Return`). Leaving the world keeps the saved game.

## The route

| Place (zone) | What happens there | Phase |
|---|---|---|
| Reception (`zone_reception`) | The wake, checkpoint 1, a CRT screen that saves. The lift's burst door | F1, F4 |
| Corridor and offices (`zone_corridor`, `zone_<object>`) | Six offices, each with one object on its desk, two with a Loot. Nobody hunts here | F1, F2 |
| Junction and halls (`zone_junction`, `zone_halls`) | The way round to the Theatre; the Loot's noise has nobody to wake yet | F1 |
| Theatre (`zone_theater`) | Tiered seats, a projector booth, a CRT that saves, the wrench | F1, F4, F5.5 |
| Pillars room (`zone_pillars`) | Checkpoint 2, six pillars, the Big Door | F3 |
| The maze behind the Big Door | Six Archivists in ambush, ten hiding places, two Distortion Clouds, three red walls, nine hint CRTs | F4 to F6 |
| Ventilation (`zone_ventilation`) | Checkpoint 3; the duct ends in the EXIT door that never opens | F6, F9a |
| The pit (`zone_exit_pit`) | The floor gives way; the fall into the white | F9a |
| White Room (`zone_white_room`) | Checkpoint 4; a window onto an empty hall; a door | F7, F9B |
| Garages 1 to 7 (`zone_garage_<n>`, `zone_corridor_<n>`) | The Tesseract: the same garage, distorting | F7.5 |
| Hole, final room (`zone_final`) | The fall down the hole, six seconds of white, a second door | F7.5 |
| Chase (`zone_chase`) | Checkpoint 5; 150 blocks to run with the wall behind | F8 |
| End room (`zone_end`) | The lift: the white that hands the player over to the Past | F8d |
| Past hall and lab (`zone_past`, `zone_past_lab`) | The prologue's lab seen through a cut in its wall; the scientist notices the player; the corruption | F12A |
| Library (`zone_library`) | Five books, the Stone Maw, the white, the "Final Level" door | F12B, F12C |

## The objects, the pillars and the Big Door

**Seven kinds of thing** (`core.ArchiveObjects`, `platform.Ch2L3Objects`, `ArchivePropBlock`, `ArchiveLootItem`): the six puzzle objects (Blueprint, Hard Hat, Flask,
Geiger Counter, Guard Light, Wire Cube; items `archive_<id>`, `maxCount` 1) and the Loot, a throwable noise lure that stacks to 2. Each sits on a small non-solid
prop block on an office's desk; a right click picks it up (a sound, the action bar names it). All of them are **locked** to the player: no dropping, no moving, no
losses (a periodic server check deletes any lying on the ground and gives back what is owed, as Level 1's `Ch2L1KeyItems`). The Loot is thrown with a right click in a
short arc (`ThrownLootEntity`); where it lands it makes a noise (`NoiseSystem.emit`, source `INTERACT`, radius `objects.lootNoiseRadius`) with its own sound,
one throw a second.

**The six pillars** (`core.ArchivePillars`, `platform.Ch2L3Pillars`; `level.json` `pillars` is the order): a right click on a pillar with the object in hand places
it. Each pillar has a frame with a chalk drawing of its object (`ChalkFrameBlock`, no text), the only clue. A wrong pillar refuses it (the object stays) with a knock and a
noise of `objects.wrongPlaceNoiseRadius`. With the sixth placed the **Big Door** opens in a skippable cinematic of about ten seconds (`core.BigDoorScene`: shots A, B and C, the
mechanism, the seam, the leaves; the client shakes the camera), and it stays open (the counters hold it).

## CRT screens

The 12 `crt_screen` blocks (`core.ArchiveCrts`, `platform.Ch2L3Crts`, `client.Ch2L3CrtScreen`): a right click opens a full-screen green-text hint (the translation
`every_tunnel.ch2.l3.crt.<id>`). The two that **save** (`crt_reception`, `crt_theater`) make the game's state, counters and pockets the saved game there; a death or CONTINUE
brings the player back in front of that screen. The ten others (nine in the maze, one at its entry) only show their hint. Without limit and without noise.

## The Archivists, the maze and the wrench

**The Archivist** (`platform.ArchiveHunterEntity`, brain `core.ArchiveHunterBrain`, GeckoLib model and animations by `tools/entity/chapter2/archive_hunter.py`) is a
forgotten maintenance man. Six of them lie in ambush at the maze's posts (`hunters.posts`, `maze_1..6`, `afterBigDoor`: they are not there until the Big Door
opens, and are put again on every start with it open); they stand facing the anchor's yaw until they hear (`NoiseSystem`, muffled `wallMuffle` per solid block) or see
(a cone of `fovDegrees` within `sightRange`, half when the player sneaks, a clear line). The brain: `WANDER`, `LISTEN`, `INVESTIGATE`, `CHASE`, `SEARCH`, `RETURN`
(seeing beats hearing). They are slow and dull (chase speed 0.95 of a walking player) and a blow is announced: the wrench rises for `windupSeconds` and the player can walk
out of reach. A blow takes `hitFraction` (half) of the maximum health, so two kill; the first also throws the player back (`knockback`) and the Archivist then
staggers for `recoverSeconds`, still, facing them. They cannot be hurt except by the wrench (`/kill` and the void).

**Hiding places** (`core.ArchiveHiding`, `platform.Ch2L3Hiding`; anchors `hide_1..10`): one-block recesses between two stacks of archive boxes in the maze's walls. A player within `radius` of one
who stays still `stillSeconds` is hidden: not seen or hit unless an Archivist stands within `findDistance`, and what is done within `quietRadius` makes no noise.

**The wrench** (`core.ArchiveWrench`): lies in the Theatre; one blow kills an Archivist and after `objects.wrenchUses` kills it breaks. Its state is the counters above.

**The red walls** (`core.ArchiveRedWalls`, `platform.Ch2L3RedWalls`): three iron-bar gates (`redwall_1..3`, red stained glass as bars) that close behind the player once they stand more than
`closeDistance` beyond the opening, within `reach` along the way and `sideReach` of its axis: the way back is shut and the only way is on. A death before checkpoint 3 opens them again.

**Distortion Clouds** (`platform.ArchiveClouds`): two of the base game's, across the middle of the two longest straight corridors (`cloud_maze_1..2`), lethal to look at; they leave when nobody
has looked their way for a while, so the player turns away, waits out of sight and passes.

**The Unknown Guard** (`core.UnknownGuard`, `platform.UnknownGuards`): an easter egg. The first time a game starts, one die (`chance`, 1 in 6) decides whether a black figure with white dead eyes and a
grin stands far down the maze, watching; it vanishes without a trace when the player comes within `vanishDistance` or stares at it for `stareSeconds`. It is forgotten once seen.

## The Ventilation's EXIT and the fall

The maze ends in the Ventilation, a low duct (`vent` style) that ends in the mod's `emergency_door` with the lit `exit_sign` over it, framed in the cab's lining. It never opens
(`core.ArchiveExit`, `platform.Ch2L3Exit`; `level.json` `exit`). Within `triggerDistance` of it the duct's last seven blocks of floor (the plan gate `exit_floor`) **crack** for `crackSeconds` (dust, a
crack) and then fall away with a rumble; as they crack the duct's walls peel to white in patches (`exit_peel_1..6`, the nearest to the door first). Whoever is over it drops into a white pit (`exit_pit`, 14 deep so the fade ends before
the landing), where the hop `tp_escape` takes them to the White Room. Once nobody is within `holdDistance` for `resealSeconds` the floor is whole again (which is also how a world closed mid-fall is mended).

## The white area, the window and the Tesseract

**The teleport chain** (`core.ArchiveTeleports`, `platform.Ch2L3Teleports`; `level.json` `whiteArea.hops`): stepping on a hop's `from` anchor fades the screen to white
(`fadeOutSeconds`), stands the player at `to`, may hold them blind and still (`holdSeconds`), and fades back (`fadeInSeconds`); a cooldown stops loops, nothing leads back, nothing in
the white hurts. A hop may have a **title** in large letters once the white is gone (the first garage: "The Tesseract"). The hops: `tp_escape` (pit to the White Room), `tp_white_door` (door to garage 1), `tp_hole` (the hole to the
final room, six seconds held) and `tp_final_door` (to the chase).

**The white void** is the block `every_tunnel:white_void`: emissive pure white with no face shading and no ambient occlusion, because no vanilla block is truly white (Chapter 1's resource pack re-skins the stand-ins and
vanilla face shading greys them). Its two doors (`core.ArchiveTeleports`, `platform.Ch2L3WhiteDoors`) are plan gates of the mod's `white_door` block, opened with a click (its own click sound) and shut again when nobody
is within `FAR`.

**The window (F9B, trimmed in F13).** The White Room's west wall has a window, ten blocks wide, of invisible solid `barrier` blocks (so the player cannot walk out but sees through). Past it is the **Horizon hall** (`horizon_hall`,
x 70..98, z 14..29, eight high, white, unlit, never entered), whose far wall is plain black (`HORIZON_FAR` in `decor.py`, a placeholder) with nothing on it. F9B hung a black hole there (a picture of 128 tiles, with its own
rumble sound); the first playtest found it "slop" and F13 removed the picture, its block (`every_tunnel:horizon`), its sound (`ambient.ch2l3.horizon`) and the code that played it.

**The garages** (the Tesseract; `tools/map/chapter2/ch2l3/garages.py`, which runs Chapter 1's garage generator seven times with its wear, decals and clutter off, as a tool: no code of Chapter 1 enters the mod). Seven halls in a
serpentine (odd ones run east, even ones west, joined by four-wide corridors `corridor_k` on the north and south walls), clean in the first and distorting in each one more, **cumulatively**:

| Garage | Distortion |
|---|---|
| 1 | Clean, steady light (Chapter 1's first level as it was) |
| 2 | Every lamp flickers (`level.json` `lights`: `zone_corridor_k`, `zone_garage_k`, from garage 2 on) |
| 3 | Loose bookshelves three high, with fallen books (Chapter 1's Level 3) |
| 4 | Dartboards on the walls, each with an empty dart tray on a nightstand (Chapter 1's Level 4) |
| 5 | Three small black Hunters (Chapter 1's Level 5) run at the player when they enter the hall and, on reaching them, stop and ignore them, doing no harm (`core.ArchiveGarages`, `platform.Ch2L3Garages`) |
| 6 | The scientist stands far off with his back turned; within `triggerDistance` every lamp goes out for `blackoutSeconds` and he is gone when they return |
| 7 | A glass window in the south wall; behind it, in a sealed cell, the broken Observant Guard (`ObservantGuardEntity.display`, no AI, held still) stares into the hall; in the aisle, a 2 x 2 hole over a 14-deep white pit |

Everything is placed by a seeded generator, only where every cell is free air, so the map is the same on every run. The hole drops the player into the final room (a white room, held six seconds in the white),
whose door leads to the chase.

## The chase

A corridor of 150 blocks (`chase` space, x 100..249, z 2..6) with a **wall of void** behind the player (`core.ArchiveChase`, `platform.Ch2L3Chase`; `level.json` `chase`): a player in `zone_chase` starts it
`startDelaySeconds` later, `headStart` blocks ahead of its face; it advances at `speed` (4.0 blocks a second), ramping to `topSpeed` (5.0) over `rampSeconds` (20), turning every block it passes into
void (a bright bleached look, the corridor is white), and kills (a `fallingBlock` blow) anyone within `killMargin` of its face. A sprint is about 5.6 blocks a second and a walk 4.3, so hesitation and
jumps cost the lead but a straight run is fair. In the corridor: six single jumps (`chase_jump_1..6`), stacks and weaves, and four **falls** (`falls`: boxes coming down from the ceiling across some lanes, `fallLead` blocks before
the player). Its chunks are force-loaded while it runs (`setForced`) so that neither the wall nor the put-back skips a block. A death restarts at checkpoint 5 and puts the corridor back from the plan
(`Ch2L3Build.planState`).

What the player feels (`client.Ch2L3ChaseFeel`, one packet `ch2l3_chase` every two ticks with the lead and whether a jump is near): the camera shakes (`CameraShake.ambient`) stronger as the wall closes in; a heartbeat
(`event.ch2l3.chase_heartbeat`) that quickens with the distance; breathing (`event.ch2l3.chase_breath`) while winded (under half the stamina, not yet exhausted); and the jump key shown as a pulsing keycap from three blocks
before each jump to three after. A dark smoke fog goes ahead of the wall's face (vanilla particles), with a rumble at it (`event.ch2l3.chase_rumble`, three variations every two seconds) and the catch's boom (`event.ch2l3.chase_caught`).
`ArchiveChaseTest` simulates a runner with the stamina rule on the jar's real numbers, so a tuning that makes the chase unfair fails the build.

## The lift and the ending

The corridor ends in a lift (`core.ArchiveLift`, `platform.Ch2L3Lift`): three gates across the last column open from the middle when a player is within 6 blocks (`event.ch2l3.lift_door`). Stepping into
the cab (the end room, `lift` style, 5 x 5) holds the player; the door shuts from the edges, the cab trembles, the floor indicator over the back wall counts down into floors that do not exist, the wall of void
strikes the door (camera shake, the catch's boom) and the screen fades to white, with the cab's hum (`ambient.ch2l3.cab_hum`). Once the white is whole the player is taken to the Past hall (`past_arrival`) and the white clears (`ArchiveLift.HAND_OVER_AT`, tick 180: the white is held three seconds longer than at first, F13). What follows is the Past and the library, below; the lift's own part ends there. The cab has a hard hat in it.

## The Past (F12A)

A white hall facing north (`past_hall`, x 126..153, z 50..63) and, through a cut in its north wall, the prologue's laboratory (`past_lab`), the same room as the prologue's: both are in free ground between the maze and the garages, so the plan's bounds did not grow. `decor.py`'s `past()` puts the prologue's plan (`prologue_room.json`, the one source) at the lab's corner; the wall's course is grey as in the prologue, the cut (x 136..149) is invisible barrier (the player sees but cannot cross) and its edge thins into white void westwards. `core.ArchivePast` is the plain-Kotlin scene and `platform.Ch2L3Past` plays it, from the tick a player first stands in `zone_past` or `zone_past_lab`:

1. The scientist (`ScientistEntity`, anchor `past_scientist`) works at his bench and says the prologue's two quiet lines (`prologue_01`, `prologue_02`), with the prologue's hum, Geiger counter and flickering lamps (the room's own lights, moved to where the lab stands).
2. After a pause he **notices the player**, turns to them and asks who they are and how they got in (`past_01`, `past_02`, the same voice as the prologue's, ElevenLabs "Preview 3", the project's one AI-audio exception).
3. The player has touched time and prevents his change into a Pale man, so **everything corrupts**: the lamps flicker more and more, the white (`white_void`) eats the lab and then the hall block by block towards the player, the camera shakes, the screen flashes, and he says `past_03` and `past_04`, lost. Every line is played from him with subtitles drawn by the client (`Ch2L3PastSubtitles`).
4. The cut to white, held a moment; the blocks the white took are put back on ending. Nothing of the scene is saved: leaving the zones, dying or leaving the game ends it and the next visit starts afresh; a scene that ran to its end is not played again until the player has been away.

## The library of the fourth dimension (F12B)

When the Past's white is held the player is put at `library_arrival` (`Ch2L3Library.arrive`), two seconds of silence follow and the white clears over three; no text. The library is Chapter 2's own copy of Chapter 1 Level 3's book puzzle (no code of Chapter 1 enters the mod), a 40 x 40 island east of the plan (x 272..311, z 60..99, six high, `wood` style; `zone_library`): shelves round the walls and in rows, a clearing with the librarian's desk (a U of counters open to the south), a card catalogue, and a 5-block gap in the north wall kept for the door. Its anchors: `library_arrival`, `library_pale_home`, `library_book_1..5` and `library_return_1..5`.

**The books** (`core.ArchiveLibrary`, `platform.Ch2L3Library`, `LibraryBookBlock`): five books lie at fixed places, the same every time. The player carries one at a time in the hand (it follows the selected slot, a dropped one comes straight back, no sprinting, here and on the client), and a right click on the desk hands it in at the next free of five places on it; dying puts the carried one back at its spot and keeps the ones on the desk. The counter over the hotbar reads "n / 5", but from the second book on the number after the slash is corrupted (`ArchiveLibrary.DENOMINATORS`: 3.14…, 999, -1, ∞) while n stays honest. Nothing is saved: leaving the world restarts the library.

**The Stone Maw** (`core.ArchivePaleMan`, `platform.Ch2L3PaleMan`): the corrupted scientist as the Stone Maw (not Chapter 1's Pale man: chosen after the first playtest), which is Level 2's own creature (`VibrationCreatureEntity`, same body, same brain) driven through its `driver` hook with its own numbers (a little faster than in Level 2) and ears. He hunts by sound as in Level 2 inside `zone_library`, one step louder while the player carries a book (even sneaking is heard, walking is loud); handing a book in is a loud blow at the desk that draws him. His blow kills: the player comes back at the door. He hears nothing for the first ten seconds. He uses Level 2's creature's sounds; nothing new yet.

## The white and the "Final Level" door (F12C)

The fifth book on the desk starts the end (`core.ArchiveLibraryEnd`, `platform.Ch2L3LibraryEnd`): a ring of white spreads from the desk and covers every block of the library (floor, walls, ceiling, shelves, books; not blocks with an inventory, the invisible lights or the hall's blocks) in 15 s (`WHITE_TICKS`), a little uneven by a hashed chance, at most 500 blocks a tick, with a synthesized rising drone (`event.ch2l3.library_white`) that stops short at its loudest. The Stone Maw **stands still** (`Ch2L3PaleMan.freeze`) and the ring takes him when it reaches him. Three seconds after the white is complete the **plug** in the library's north wall (6 x 4, the plan's gates `library_gate_plug_*`: wall when shut, air when open) goes with a rumble and shows the **hall of the "Final Level" door** (F13, `library_gate`: a stone niche, two lanterns on the floor), and the door's name shows as a title (`title.every_tunnel.ch2.l3.final_level`). The door is a plain one, 3 wide and 4 high, of iron blocks in a frame of stone bricks (the size of the exit of the Tesseract in Level 4's offices). When a player comes within 10 blocks (`DOOR_OPEN_DISTANCE`) it slides open after half a second, column by column from the west (`ringsOpen`, plan gates `final_door_<column>_door`), on the white that lies behind it. Stepping into the doorway (`entersDoorway`) covers the screen in white and, after a second, hands the player over to **Level 4** (`Ch2L3LibraryEnd.onFinished`, wired in `Chapter2.intoTheOffices`: `Ch2L4.enter`, the corridor of offices out of the Tesseract); if Level 4 cannot be entered the card "To be continued" (`Ch2L3Lift.card`) is shown instead (the story: the player leaves the tesseract without knowing and arrives in 1997). The library starting afresh puts back what the white took from the plan (`Ch2L3LibraryEnd.reset`, from `Ch2L3Build.planState`) and shuts plug and door.

## The map

The map is written by the generator `tools/map/chapter2/ch2l3/generate.py [--install]` from `layout.json` (spaces with a `box [x0, z0, x1, z1]`, far ends left out, a `height`, a `style`, an optional `zone`; the maze
(`maze.py`) from a fixed seed; the offices, pillars and CRTs; `garages.py`; the decoration in `decor.py`), checks it (`checks.py`) and installs `map.json` and `anchors.json` in `data/every_tunnel/ch2/l3/`.
Coordinates: x east, z south, y up, the floor at y 0, the world origin at (1024, 64, 1536). The checks include that no two spaces overlap but the hand-placed `wood` rooms, and that no two islands (white room,
final room, chase, end room, garages, guard cell) share a walkable cell but the chase and the end room, which the lift's door joins; every named place stands on something to stand on and the chain is walkable.
Never edit the output by hand. The styles are `wood` (the offices' own look, F10A), `archive` (the maze, F10B), `vent`, `white`, `chase` (no lamps; its blocks glow), `lift` and `garage`.
The jar's textures come from `python3 tools/blocks/common/generate.py` (`lift_door`, `lift_cab`, `white_door`, `chase_wall`, `chase_floor`, the F10 blocks above...).

## The level's own blocks (F10)

Every surface of the level is a block of the mod's, drawn by `tools/blocks/common/generate.py` (never by hand) and registered in `Ch2Blocks`; the look is a neglected office
of the 1970s and 80s. The map's `layout.json` names them in each style's `blocks` and `layers`, and `Ch2L3PlanBlocksTest` checks that the plan uses each one.

- **F10A, the offices' shell** (style `wood`): `office_parquet` and `office_parquet_worn` (floor), `office_panel` and `office_trim` (the dado and its rail), `office_wallpaper` and `office_wallpaper_stained` (walls) and `office_ceiling` (tiles).
- **F10B, the theatre and the maze:** the theatre has `theater_stage`, `theater_carpet`, `theater_curtain`, `theater_screen` (the screen is filled before its frame, because `put` keeps what is already placed), `theater_booth`
  and `theater_seat` (stairs, `TheaterSeatBlock`). The maze has its own style `archive`: `archive_linoleum` and `archive_linoleum_worn`, `archive_cabinet` and `archive_cabinet_scuffed` (a dado of filing cabinets), `archive_trim`,
  `archive_shelf` and `archive_shelf_boxes` (the upper wall) and `archive_ceiling`. The hiding places are closed with `archive_boxes` (the layout's `hide_cover`).
- **F10C, furniture and fixtures:** `office_shelf` (the bookcases of the reception and the offices), `office_desk_wood` (the desks' body) and `office_desk_top` (a slab of the mod's: laminate on top, bare wood on its edge;
  the layout's `desk_top`, placed as `[type=bottom]`; the objects' prop block draws the same two textures on its own slab, and `Ch2L3Objects.DESK_TOP` and the pillars' slot check use the block), `big_door_leaf` and
  `big_door_frame` (the Big Door's gate and its frame and seam, replacing crimson planks and waxed copper), and `ceiling_pipe` (a slab placed as `[type=top]` in the corridors; `level.py`'s `SOFT` list knows it, so the
  checks still treat it as something a player can pass under).

What stays vanilla, on purpose: the lanterns (`lamp`), the red carpet (`rug`), the pillars' stripped dark oak, the iron bars of the red walls, the theatre's glass pane and spruce steps, the ventilation duct and the garages.

## The data files

The jar holds the defaults in `data/every_tunnel/ch2/l3/`; a file of the same name in `config/every_tunnel/ch2/l3/` takes its place while it is usable, and `/et reload` reads them again (with Levels 1 and 2's).
`anchors.json` and `map.json` are the generator's; `level.json` is by hand. **`level.json`** (`core.Ch2L3Level`, `Ch2L3Data`; each block after `checkpoints` is optional):

| Key | Holds |
|---|---|
| `rules`, `start`, `lights` | `flashlight` and `noise`; the resources on arriving (all full); each zone's lamps `on`, `flicker` or `off` |
| `objects` | `pickupReach`, `lootNoiseRadius`, `lootCooldownTicks`, `lootThrowSpeed`, `lootGravity`, `wrongPlaceNoiseRadius`, `wrenchUses` |
| `pillars` | The objects in pillar order |
| `hunters` | `posts` (`id`, `anchor`, `afterBigDoor`, `ambush`, optional `patrol`) and the brain's numbers (wander, hearing, sight, speeds, blow, knockback...) |
| `crts` | `id` (the anchor in front of it) and `saves` |
| `redWalls`, `hiding`, `clouds`, `unknownGuard` | The maze's rules above |
| `whiteArea` | The hops (`from`, `to`, optional times, `radius`, `title`) and the two `doors` |
| `garages` | Garage 5's `hunters`, garage 6's `scientist` and garage 7's `guard`: `zone`, `anchor` and their numbers |
| `exit` | The EXIT door: `doorAnchor`, `floorGate`, `pitZone`, the distances and seconds |
| `chase` | `zone`, the anchors, the speeds, `headStart`, `killMargin`, `fallLead`, `falls` |
| `checkpoints` | In order: `id`, `anchor`, `zone` |

## Debug commands

`level3.platform.Ch2L3Commands`, operator level 2, **development runs only** (`/et ch2 l3 ...`):

| Command | What it does |
|---|---|
| `enter` | Begins the level (built first if it is not); you are out of Chapters 1 and 2's other levels |
| `state` / `checkpoint` | Your state; the last checkpoint taken |
| `goto <anchor>` | To any anchor (`zone_<place>`, `garage_k_in`, `cp5_chase`, `exit_door`...) |
| `objects [reset]`, `give <object\|wrench\|all>` | The objects' counters (and forget them); put one in your pockets |
| `pillars [reset]`, `pillars place <1..6\|all>`, `door open\|shut` | The puzzle's state; place pillars; the Big Door at once |
| `hunters [put\|clear]`, `guard [put\|clear]` | The Archivists' posts, the Unknown Guard |
| `redwalls [reset]`, `redwalls close\|open <wall\|all>` | The red walls |
| `crt`, `crt use <id>` | The screens; use one as if clicked |
| `chase` | The chase's state in the chat |
| `library [start\|arrive\|fill\|end]`, `library pale [put\|clear]` | The library: begin the puzzle; arrive as from the Past; put four books on the desk; start the white at once; the Stone Maw |

Test jars (`-PtestBuild`) have the F8 **hack menu** (`core.Ch2HackMenu`): buttons that send these commands as the player's own (a "Level 3: the end" column goes to the chase, the EXIT door and the Past, runs the library's commands, and takes you to the Final Level door's hall).

## Tests

In `chapter2/level3/core` (plain Kotlin, no Minecraft): `Ch2L3LevelTest` (the jar's `level.json` without a problem, checkpoints in the route's order, a broken override falls back),
`ArchiveObjectsTest`, `ArchivePillarsTest`, `BigDoorSceneTest`, `ArchiveCrtsTest`, `ArchiveHunterBrain` through `ArchiveHuntersTest`, `ArchiveHidingTest`, `ArchiveRedWallsTest`, `UnknownGuardTest`, `ArchiveWrenchTest`,
`ArchiveTeleportsTest` (the white area's hops and parser), `ArchiveGaragesTest`, `ArchiveGarageRulesTest`, `ArchiveExitTest`, `ArchiveChaseTest` (the chase's rules, the fairness simulation and that the map has the
obstacles it needs), `ArchiveLiftTest`, `ArchivePastTest` (the scene's timeline), `ArchiveLibraryTest`, `ArchivePaleManTest` and `ArchiveLibraryEndTest` (the white's order and times, the door's moment and that the jar's plan has the door's gates); `Ch2L3PlanBlocksTest` (every block of the plan is known to the registry). The map generator's own checks run on every `--install`. The client was never launched
for the tuning: the game is tested by the user.

## Placeholders still to tune

Everything a number or a look decides, from the user's test: the Guard's pose; the EXIT crack (`crackSeconds` 1.6, `triggerDistance` 6, `holdDistance` 10, reseal 4 s) and the pit's depth; the Tesseract title's timings and the hops' fades;
the chase's numbers (speeds 4.0 to 5.0, ramp 20 s, head start 9, falls' positions and lanes, lead 6), the shake, heartbeat and breathing curves, the keycap's look, the fog, the rumble's rhythm and the catch's boom; the lift's cab, its
door, opening distance 6 and the ending's timeline, the white's 2.5 s and the card's text; the far wall's colour; the wooden rooms' fill light (level 7); and every texture, sound and volume of F9 and F10 (the F10 textures were not seen in game when written). Of F12, all of it: the cut's width (x 136..149) and tear, the white patches on the lab floor, the Past's timeline and lines (`past_01..04`), the corruption's look (it has no sound design yet), the Stone Maw's speed, ears and sounds (Level 2's), the book denominators, the 15 s white and its drone, the door's delay, size and title, and whether the "To be continued" card stays after the door. Proposed and **not applied** for the chase
(to be flagged first): `speed` 4.2, `topSpeed` 5.3, `rampSeconds` 25, `fallLead` 7.
