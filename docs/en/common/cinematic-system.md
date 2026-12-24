# Cinematic system

*[Versión en español](../../es/common/cinematic-system.md) · [All pages](../README.md)*

Level 5 ends with three scripted pieces, one after the other: **the director's scene** (a guided
camera, his voice, subtitles, a skip), **the fall** down the false exit, and **the final
credits**, followed by the congratulations window. This page explains how the director's scene
works, since it is the only one that takes the camera away from the player, and how the other two
are timed. The scene's place in the game is in [Game flow](game-flow.md#the-directors-scene).

## The pieces

| Layer | Files | Job |
|---|---|---|
| Plain Kotlin, unit tested (`core/cutscene/`) | `Cutscene.kt` | Camera poses, a scene's frame, shots, the fly-in and fly-out, the bands: where the camera is at any tick |
| | `DirectorScene.kt` | The director's scene built from his voice lines: framings, subtitles, gestures, gaze, the mask; `SkipPrompt` |
| | `DirectorLines.kt` | His voice lines and their subtitle cues, read from `cutscene/director.json` |
| | `DirectorLoop.kt` | The phrases he repeats afterwards |
| | `FinalCredits.kt` | The final credits' timeline |
| Server (`platform/`) | `DirectorSceneHooks.kt` | Starting, holding the player, the door, skipping, the end; `DirectorLoopHooks` (same file) |
| | `DirectorEntity.kt` | The director (GeckoLib); `DirectorHooks` puts him in his chair with the level |
| | `DirectorBlocks.kt` | `PairedDoorBlock`, his double door, which starts the scene |
| | `FalseExitHooks.kt`, `EndingHooks.kt` | The fall, and the end of the game |
| Client (`client/cutscene/`) | `CutsceneView.kt` | The camera, the HUD off, the player drawn from outside, his lines, the pose it gives the director, skipping |
| | `CutsceneScreen.kt` | Takes the keys and the mouse; the bands, the subtitles, the notice to skip |
| | `DirectorVoice.kt` | His phrases after the scene |
| | `render/DirectorRenderer.kt` | His model and its head turning |
| | `screen/FinalCreditsScreen.kt` | The final credits |
| Data | `assets/every_tunnel/cutscene/director.json`, `sounds/voice/director/*.ogg`, `lang/*.json` (`subtitle.every_tunnel.director.*`) | His lines: part, length, cues, voice files, subtitle text |
| Tools | `tools/sounds/common/voices.py`, `tools/entity/chapter1/director.py` | Write the data above, and his model and animations |

The scene and the credits are plain data: the server counts ticks, the client asks the same
objects what to draw. Nothing in `core/cutscene` knows Minecraft, which is why the timing is unit
tested (`CutsceneTest`).

## How a scene runs

```mermaid
sequenceDiagram
    participant P as Player
    participant S as Server (DirectorSceneHooks)
    participant C as Client (CutsceneView)
    P->>S: opens the director's door
    S->>C: director_scene_start (where he sits)
    Note over S: holds the player, counts ticks
    Note over C: own camera, bands, voice and subtitles by tick
    S->>S: tick 50 the door slams, tick 60 the player is put inside
    alt the scene runs out
        S->>C: director_scene_end (skipped = false)
    else jump pressed twice
        C->>S: director_scene_skip
        S->>C: director_scene_end (skipped = true)
    end
```

1. **Start.** Opening his door (`PairedDoorBlock.onUse`) calls `DirectorSceneHooks.doorOpened`. It
   starts only if the scene has not played since Level 5 was built, none is running, the world
   rules apply, the director's spawn point is within 24 blocks and the client can receive the
   packet. The server then holds the player (see below) and sends where he sits.
2. **The client takes over** (`CutsceneView.start`): a camera that exists only on the client
   becomes the view, the HUD is hidden (`InGameHudMixin` cancels `render` while
   `CutsceneView.active()`), the perspective is forced to first person (and restored at the end)
   and a `CutsceneScreen` takes every key and the mouse.
3. **Both sides count ticks** from the start with the same `Timeline` (`DirectorScene.SCENE`, built
   on both from `director.json`): the client draws, the server acts. At tick 50 the door slams
   shut, at 60 the player is moved just inside it, at the mask's tick the mask goes onto the desk.
4. **The end** is one function, `finish`, whether the scene runs out or is skipped, so the state
   afterwards is always the same: door shut and locked, the mask on the desk, his phrases started,
   the player inside the door, and that spot saved as the restart point (`ContinueGame.restartPoint`).
   Continuing from it finds him as he was left (`DirectorSceneHooks.levelBuilt`).

**Holding the player.** For the scene's length the server puts them back each tick if they have
moved (`requestTeleport`), zeroes their velocity, and refuses all damage to them; the client
screen takes their keys. The player is drawn from outside in the shots (`CutsceneView.drawPlayer`:
the game skips its own player whenever the camera is another entity, as in spectator), still: the
client zeroes their limb animation and velocity every tick.

**What is not saved.** The scene's state lives in memory only. Leaving the world during it drops
it; the next build of Level 5 plays it again. `doorLocked` is a plain flag read by both sides, as the
game is singleplayer (client and integrated server share a process).

## The camera

Everything is given from the scene's own point of view, so the shots are written once and fit
wherever Level 5's office is built.

- **`SceneFrame`**: a point on the floor and a yaw, here where the director sits, facing his door.
  `at(forward, right, up)` turns a place given from him into the world's.
- **`Shot(ticks, from, to, look)`**: the camera glides from one `Local` (forward, right, up) to
  another over `ticks`, eased (smoothstep), looking at a fixed place (`Look.At`) or at the player's
  eyes (`Look.Player`). Between two shots there is a **cut**.
- **`Cutscene(shots, flyIn, flyOut)`**: the black bands slide in over 20 ticks while the camera flies
  out of the player's eyes to the first shot (60 ticks), the shots follow, the camera flies back
  into the player's eyes (40 ticks, to where they stand at the end, which is inside the door) and the
  bands slide out. `pose(tick, ...)` and `bands(tick)` are all the client needs.
- **On the client**, `CutsceneView.place` puts the camera at tick *n* and lets the game blend to
  *n + 1* (its own interpolation between ticks); across a cut it puts it at *n + 1* already, so the
  cut does not blend. The camera is a marker entity that is never added to the world, with its eyes
  1.62 over its feet like a standing player's, so handing the view back moves nothing.
- **The bands** are 2.39:1 inside a 16:9 screen (`CutsceneScreen.BAND`), the subtitles go in the
  bottom one.

## The timeline comes from the voice

The director's lines are real recordings, so **their lengths set the pace** (`DirectorScene.build`):
each line begins after the one before with a pause (16 ticks, 30 between the speech's parts, 40
while he takes his mask off, 20 before the first), and nothing is hand-timed in ticks. Each of the
four framings (a wide shot pushing in; a close-up; over his shoulder at the player and then back
with his wall of monitors behind him; a wide one from the corner) lasts *until the pause after a
named line*, and cuts in the middle of that pause, never while he speaks. Everything else rides on
his lines too:

| What | How it is placed |
|---|---|
| Subtitles | One per cue of each line, from the cue's time (`director.json`) until the next cue, or 12 ticks after the voice, never past the next line's start |
| Gestures | A raised hand, a shrug, a tilt of the head, 8 ticks into chosen lines (`GESTURES`) |
| The mask | Starts coming off when the line before `boss_06` ends; lies on the desk 54 ticks later (`Timeline.maskDown`) |
| Standing and pointing | He stands 20 ticks into `boss_17`, points through `boss_18`, sits again after `boss_19` |
| Where he looks | `lookAway` ranges (the coffee, the subjects, the apology, the mask): his head turns to the player, or a little down, eased over 12 ticks (`Timeline.gazeAt`) |

Replacing a voice file therefore **retimes the whole scene**: run `tools/sounds/common/voices.py` (it
reads the lengths and finds each cue in the audio) and `tools/sounds/common/export.py`. `voices.py` writes
`cutscene/director.json` and the cues' texts into `tools/lang/src/common/en_us.json` (and rebuilds the lang files); the Spanish
subtitles live in `tools/lang/src/common/es_es.json` and are not touched, so after a rerun check them: `LangFilesTest` fails if a key exists in one language and not in the other.

**Voice and subtitles.** Each line is the sound event `voice.director.<id>`, played flat (no
distance, no direction) under the Voice/Speech slider, so every shot hears the same. Subtitles come
whole, a cue at a time, never ahead of the voice, white after his name in grey
(`subtitle.every_tunnel.speaker.director`), centred, short enough for two lines.

## The director

`DirectorEntity` is a GeckoLib entity that nothing can touch and that is never saved
(`DirectorHooks` puts it back whenever Level 5 is built; `KeptEntities` keeps it if its chunk
unloads). He sits in his chair; standing and every gesture are animations
(`animation.director.idle`, `raise_hand`, `shrug`, `tilt`, `mask_off`, `stand`, `point`), made by
`tools/entity/chapter1/director.py`.

- **During the scene** his pose comes from the client's timeline: `CutsceneView` sets
  `DirectorEntity.poseSource`, and the entity asks it what he does now (the action, how much he
  looks at the player, whether the mask is off). A skip shows him as the scene ends: breathing, the
  mask off.
- **Outside it** he breathes. With the mask on he looks at the player; after it, as much as the
  server's `look` says, which `DirectorLoopHooks` raises while he says a phrase (synced entity data,
  eased on the client).
- **The mask** is a bone on its own plate (the Cinema film's mask, `film_walker.paint_mask`). The
  server marks `maskOff` for good once it lies on his desk, as a block (`director_mask`, face up),
  and the model hides the bone. `/everytunnel director` puts it back on his face.
- **His head** follows the player's eyes as far as his pose's gaze says (`DirectorModel`).

## After the scene: his phrases

While the player stays in his office (the zone `director_office`) he repeats six phrases
(`voice.director.loop_1` to `loop_6`), from the last to the first, and round again
(`DirectorLoop`): one every 20 to 30 seconds after the one before ends; if the player leaves, he waits
at least 5 seconds after they return. He never attacks. Each time he looks at the player 15% less
(`DirectorLoop.gaze`). `DirectorLoopHooks` sends the phrase's id in `director_phrase`; the client
(`DirectorVoice`) plays it flat and shows its subtitles above the HUD on a dark strip. His
phrases stop when the false exit's floor gives way.

## The fall and the final credits

- **The fall** (`FalseExitHooks`): stepping onto the corridor's last stretch (zone tagged
  `false_exit_pit`) brings the lid down: rumble, shaking, dust, flickering lights; 8 ticks later
  the lid falls away with the player, who is unharmed; the fall's music plays in their head
  (`false_exit_fall`); two thirds of the way down the screen goes black; after the music's last
  hit, three seconds of black and silence.
- **The end** (`EndingHooks.theEnd`): the saved game is erased and `ending` is sent with the time
  played and the deaths.
- **The credits** (`FinalCreditsScreen`, timed by `chapter1.core.FinalCredits`, 94 s): black and
  silence, "THE END", the song comes in 2 s later, "Every Tunnel"; four screens of 18 s (the
  author's drawing fading in over 1.5 s, the title typed a letter every 0.045 s, its lines one by
  one, the credits under both); the tools, a group every 2 s; "Thank you for playing"; "Level 6
  coming soon"; black. Esc fades out at any moment. Then the congratulations window.

The credits' texts are the lang keys `every_tunnel.credits.*`; the drawings are
`tools/gui/chapter1/credits_art.py`'s.

## Chapter 2's prologue

Chapter 2 opens with its own cinematic, **the prologue**, which lives only on the private branch until
Levels 1 and 2 of the chapter are published. It is the second scene `CutsceneView` plays (a `Kind` of Chapter 2's own, `PrologueView.KIND`):
the same camera, bands, subtitles and skip, but it is not in a level. `/everytunnel prologue` starts it in development
(it leaves the player where they were) and so does the main menu: SELECT CHAPTER lists CHAPTER 1 and CHAPTER 2, and choosing CHAPTER 2 turns the whole menu into Chapter 2's (the prologue's laboratory behind it), whose NEW GAME opens the world for Chapter 2 (`ChapterRequest`: no map build, no new game; a saved game of Chapter 1 is not touched), plays it and takes the player into Level 1, the factory ([Chapter 2, Level 1](../chapter2/level-1.md)). CHAPTER 2 carries a padlock until the achievement "Nothing in There" is earned, which only shows a spoiler alert that can be played through. It lasts about 1 min 15 s.

- **The room** is not in the map. `tools/prologue/chapter2/room.py` writes a plan (`cutscene/prologue_room.json`:
  fills, single blocks, the ceiling's lights, where the scientist stands, where the radiation counter sounds and
  where the player is held); when the scene starts, `PrologueSceneHooks` places it at a fixed corner high over the
  world (2048, 200, 2048), far from every level, and clears it when the scene ends. A modern, clean laboratory
  20 x 5 x 9 with one long bench along its north wall: beakers, microscopes, monitors, tube racks, a recorder and
  the radiation counter (three blocks of `tools/blocks/common/generate.py`: an animated amber screen whose digits and
  bar climb, a blinking red light, glowing tubes).
- **The scientist** is `ScientistEntity` (GeckoLib, `tools/entity/chapter2/scientist.py`), a *passing* creature: spawned
  with the scene, discarded with it, never saved. He stands at the bench in a white coat, back to the camera,
  working with tubes. His `stage` (one of `PrologueStages`, synced to the client) is the scene's: working,
  trembling, **sick** (a pale blue-white skin with veins and milky eyes, `scientist_pale.png`, bent over his
  curling hands), **stretched** (the same skin, his arms and legs half as long again by scaling their bones, the
  body drawn thin, the head thrown back) and **Pale**, when `client.render.ScientistModel` draws him with the
  Level 2 Pale man's own model, texture, animation (`listen`) and glowing eyes. There is no new monster art.
- **The shots** are given from him (`PrologueScene`, a `SceneFrame` at his feet facing north, so his right is +x):
  the scene opens out of black (the screen is black 30 ticks while the room's chunks reach the client, then
  fades out over 50: `Timeline.blackTicks` / `fadeTicks`, drawn by `CutsceneScreen`), a 16 s tracking shot
  along the bench from left to right (+x) whose aim moves with the camera (`Shot.lookTo`), coming to a stop
  behind him and to his left as he enters the frame; a settling shot while the aim turns onto his back during
  his log entry; and from his third line a slow creep in on him. No fly-in from the player's eyes and no
  fly-out: the player is not in the scene (it is not drawn: `Kind.drawsPlayer`).
- **The voice sets the pace.** His log entry (`prologue_01`, `prologue_02`) begins 1.5 s after the camera stops, each
  line after the one before with a pause (`PrologueScene.build`, from `cutscene/prologue.json`, written by
  `tools/sounds/chapter2/prologue_voices.py`, which also turns the user's four MP3s into Ogg with one gain for the
  group). Subtitles come whole, a cue at a time, with no speaker's name (he is nobody the game names); the voice
  is flat under Voice/Speech.
- **The change** (`PrologueCues`, all on the scene's ticks). After a 3 s pause the third line begins and his hands
  shake. From its second cue (what is happening) the ceiling's lights flicker, each beat a dark tick or two
  and the gaps between them shorter every time (`PrologueScene.flicker`): the server swaps the lamps for plain ceiling
  and back (the counter's and the tubes' own glow stays), the client plays a fluorescent's flicker on each beat. Each
  flash finds him more changed: two of the beats, longer (4 ticks), hide the **sick** and **stretched** stages, a
  tick into each, with a crack of bones (`event.prologue.crack`) and a turn a little more from the bench towards the
  camera (`PrologueScene.facing`). The third line is cut right after its last "loud"; in the last beat, which hides
  it, he becomes the Pale man, facing the camera, curled over and smaller, and unfolds to his full height over 1.8 s (`ScientistEntity.unfolded`, drawn by `ScientistRenderer`) as the Level 2 stinger's hit lands and his breathing starts. The
  fourth line, his scream, begins 6 ticks later. From "WHAT'S HAPPENING" on, the third line and the whole of the
  fourth are the same voice three times over (the original, a copy 7 semitones down and a copy 7 up, kept in step
  by rubberband), 4 dB softer and squeezed, coming in over the first words, so the voice turns with him; the fourth
  ends dry (`prologue_voices.py`).
- **Weight for the change.** Everything that covers the model swap is on the same ticks (`PrologueScene.shake`,
  `flash`, `vignette`, `PrologueCues.lightOn`): the camera shakes (a faint tremor from his first signs, a jolt at
  each stage, a violent one at the change; `CutsceneView.shaken`), a dark vignette closes in on the screen's edges
  and opens again after the change, a white flash burns the change itself, dark ash and ink come off him at each
  stage and burst out at the change (the server's vanilla particles), and when the lights come back only every
  other one does, so the Pale man stands half in shadow.
- **The cut.** When the scream ends the screen goes black at once (`Timeline.cutAt`) and the hum, the drone and the
  counter stop dead. After 2 s of black and silence "CHAPTER 2" is typed on it letter by letter (`TitleCue`, drawn
  by `CutsceneScreen`, `title.every_tunnel.chapter_2`), a low blow on its first letter, held 3 s and faded; the
  scene ends and the view comes back to the player out of black.
- **The lab's sound** is `client.cutscene.PrologueSound`: the lights' hum (flat), a drone under it whose
  volume rises to the change, and the radiation counter's Geiger clicks, positional from the counter on the bench
  (`PrologueScene.COUNTER`, checked against the room's plan), ever faster (`GeigerClicks`, a seeded Poisson
  process, so it sounds the same each time).
- **The player** is held in the room's corner, unharmed, and put back where they were at the end, played
  through or skipped (`finish`); if they leave the world during it they are put back first (`abort`), so a saved
  game is never left inside the room.
- **Not there yet:** the hand-over to Chapter 2's Level 1 (the scene ends and gives the player back).

## The game's ending

The ending ([Chapter 2, Level 4](../chapter2/level-4.md)) added these to `CutsceneView.Kind`; every earlier scene keeps the defaults.

- `holdToSkip`: skipped by holding the jump key for 1.5 s (`core.cutscene.HoldSkip`), with a notice that fills, instead of pressing it twice.
- `framed = false`: no cinema bands (the television picture); the subtitles stand where the lower band would be, with a shadow.
- `draw`: a picture over the whole screen (the newspapers, the broadcast), under the bands and the subtitles.
- `leadsOn`: another scene follows, so the screen stays black until it begins (`SceneCurtain`, which gives the view back after 5 s if it never does).
- `hushesWorld`: every sound but the scene's own (`MASTER`) and the voices is turned down (`WorldHush`, through `SoundSystemMixin`).

A shot can also walk (`Shot.bob`) and keep its aim on something that moves (`Look.Moving`).

## Adding another cinematic

`CutsceneView` plays a `Kind` (the director's, the prologue's): each names its `Timeline`, the packet that skips
it, the speaker's lang key (none for the prologue) and its voice sounds' prefix. A new one needs, in this
order:

1. A scene object that builds a `Timeline` (a `Cutscene` of `Shot`s in a `SceneFrame`, plus whatever rides on it), in
   `core/cutscene` for the base game or in the chapter's own `core` (Chapter 2's prologue: `chapter2/prologue/core`), and a
   test for its timing (`CutsceneTest`, `PrologueTest`).
2. A `CutsceneView.Kind` and its start and end packets: in `CutsceneView.register` for the base game; a later chapter makes its
   own `Kind` in its client (overriding `started`, `ticked`, `stopped`, `shake`, `flash`, `vignette`, `endsOnBlack`, `subtitleText`, `speakerAt` as it needs:
   `PrologueView`, `Ch2L1IntroView`, `Ch2L1MeetingView`) and calls `CutsceneView.start` and `stop` from its own packet receivers. The start packet
   carries the scene's frame.
3. A hook like `DirectorSceneHooks` or `PrologueSceneHooks`: a trigger, holding the player and refusing damage,
   one `finish` for the end and for a skip, the state afterwards, and what happens if the player leaves or the
   level is built again.
4. Voice files, if it has voices: `tools/sounds/common/voices.py` is written for the director's files (a
   new speaker needs its own list, speaker label and keys), and the sound rule in
   [Audio](audio.md) applies: AI voices are the one AI exception.
5. This page, the code map and the packets table, in both languages.

## Debugging

- `/everytunnel director` puts you before his door (build Level 5 first with `/everytunnel setlevel 5`),
  his scene ready to play again and his mask back on. Opening the door plays it from the start.
- `/everytunnel congrats` opens the congratulations window with this game's numbers.
- The log says `Level 5: the director's scene begins (N s)`, then `ends` or `skipped`, and
  `Level 5: past the director's scene (checkpoint), his phrases start` when a game continues past it.
- A scene that never starts: the door must be his (`PairedDoorBlock` near the spawn point tagged
  `director`), the scene must not have played this build, and `canSend` must hold (the client has the
  mod).

## Tests

`CutsceneTest` (`core/cutscene`) checks the frame's maths, blending the short way round, the shots
and bands, the skip prompt, the director's pauses and cuts, the subtitles, the mask, standing and
pointing, his gaze, the loop (order, gaps, gaze) and the final credits' timeline. `CameraAimTest`
(`core/camera`) checks the anteroom's security camera.
