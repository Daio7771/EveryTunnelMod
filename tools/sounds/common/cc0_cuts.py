"""
Pieces of the recordings that go into the mod, and how they are cut: the CC0 ones (cc0/)
and the few under a license that needs credit (licensed/, see licensed/SOURCES.md and
CREDITS.md at the repository root).

Each Cut turns one source recording into one sound event with one or more variations:
segments are chosen (by hand as (start, end) seconds, or automatically), resampled to
44.1 kHz, optionally mixed to mono (needed for sounds positioned in the world), faded
and normalized. export.py writes them next to the generated sounds.
"""

from dataclasses import dataclass, field
from pathlib import Path
from typing import Callable, List, Optional, Tuple

import numpy as np
from scipy.signal import resample_poly

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('sounds')
import audio_io
from dsp import SR, fade, normalize

HERE = Path(__file__).resolve().parent


@dataclass
class Cut:
    id: str
    source: str                                     # file name inside `folder`
    use: str
    channels: str                                   # "mono" or "stereo" (stereo only for non-positional sounds)
    segments: Optional[List[tuple]] = None                # (start, end) or (file, start, end) in seconds
    auto: Optional[Callable] = None                 # (samples, count) -> [(start, end)] in seconds
    count: int = 1
    fade_in: float = 0.05
    fade_out: float = 0.5
    peak_db: float = -3.0
    notes: str = field(default="")
    # In-game balance, written to sounds.json like catalog.Sound's: base volume and the
    # distance in blocks at which a positioned sound fades out (None = Minecraft's 16).
    game_volume: float = 1.0
    attenuation: Optional[int] = None
    folder: str = "cc0"                             # "cc0", "licensed" (credited in CREDITS.md) or "own"


def loudest_windows(length_seconds):
    """Automatic segments: the most intense windows of the given length, not overlapping."""
    def pick(x, count):
        mono = x if x.ndim == 1 else x.mean(axis=1)
        hop = SR // 10
        energy = np.sqrt(np.convolve(mono ** 2, np.ones(hop) / hop, mode="valid")[::hop])
        width = int(length_seconds * 10)
        scores = np.convolve(energy, np.ones(width), mode="valid")
        chosen = []
        for i in np.argsort(scores)[::-1]:
            if all(abs(i - j) >= width for j in chosen):
                chosen.append(i)
            if len(chosen) == count:
                break
        return [(i / 10.0, i / 10.0 + length_seconds) for i in sorted(chosen)]
    return pick


def load(cut, source=None):
    """Source recording (the cut's own, or [source], another file of the same folder) at 44.1 kHz in the cut's channel layout."""
    x, sr = audio_io.read(HERE / cut.folder / (source or cut.source))
    if sr != SR:
        g = np.gcd(SR, sr)
        x = resample_poly(x, SR // g, sr // g, axis=0)
    if cut.channels == "mono" and x.ndim == 2:
        x = x.mean(axis=1)
    if cut.channels == "stereo" and x.ndim == 1:
        x = np.stack([x, x], axis=1)
    return x


def render(cut):
    """The cut's variations as normalized sample arrays, and each one's (start, end) seconds in its recording.

    A segment is (start, end) in the cut's source, or (file, start, end) in another recording of the same folder (a sound whose
    variations come from several takes, each a file of its own)."""
    x = load(cut)
    segments = cut.segments if cut.segments is not None else cut.auto(x, cut.count)
    others = {}
    out = []
    times = []
    for segment in segments:
        if len(segment) == 3:
            name, start, end = segment
            if name not in others:
                others[name] = load(cut, name)
            source = others[name]
        else:
            start, end = segment
            source = x
        piece = source[int(start * SR):int(end * SR)].copy()
        out.append(normalize(fade(piece, cut.fade_in, cut.fade_out), cut.peak_db))
        times.append((start, end))
    return out, times


CUTS = [
    Cut("player.breathing_exhausted", "breathing_heavy_exhausted.wav",
        "The player out of stamina (plays in the player's head, not positioned)",
        "stereo", auto=loudest_windows(8.0), count=2, fade_in=0.05, fade_out=2.5),
    # Three of the recording's calmer breaths; 7.3-11.3 s (louder, rasping) is not used.
    Cut("entity.pale_man.breathing", "breathing_creepy.wav",
        "The Pale man breathing; heard within 8 blocks, and he holds his breath while he listens",
        "mono", segments=[(2.8, 6.6), (11.8, 15.4), (16.9, 20.6)], fade_in=0.15, fade_out=0.6, attenuation=8),
    # Four single gulps (the fifth, 6.3 s, is louder and different); the game plays one about
    # every half second while the player drinks a water bottle.
    Cut("player.drink", "drinking_gulps.mp3", "One gulp while drinking a water bottle", "mono",
        segments=[(0.05, 0.6), (1.5, 2.0), (3.15, 3.65), (4.75, 5.3)], fade_in=0.02, fade_out=0.12, game_volume=0.8),
    # Chapter 2 Level 2: the pipe the creature strikes in the pump room's first silence; from its landing (0.22 s) to the end.
    Cut("event.ch2l2.pipe_fall", "metal_pipe_drop_2.mp3",
        "The pipe landing in the pump room after its fall: an iron clang, its bounce and its rattle (plays where it lands)",
        "mono", segments=[(0.22, 1.83)], fade_in=0.005, fade_out=0.35, peak_db=-1.0, attenuation=56),
    # Chapter 2 Level 3, the last corridor's chase: a winded player's breath, three takes of two real breaths each (18.5 to 23 s of the recording,
    # where the breaths are loud and close together). Dry, with their own attacks; in the player's head, not positioned.
    Cut("event.ch2l3.chase_breath", "breathing_heavy_exhausted.wav",
        "A winded player's breath in the last corridor's chase: two real, ragged breaths (3 variations; plays in the player's head)",
        "stereo", segments=[(18.5, 20.4), (21.0, 22.95), (28.15, 29.85)], fade_in=0.02, fade_out=0.25, peak_db=-3.0),
    # Chapter 2 Level 3 (F2), the objects of the offices. Picking one up: a map unfolded (paper rustling), the first half-second of it.
    Cut("event.ch2l3.object_pickup", "paper_map_use.wav",
        "Picking an object up from a desk in The Archives: paper rustling as a hand closes on it (soft, close; the hunters hear nothing)",
        "mono", segments=[(0.12, 0.62), (0.4, 0.95)], fade_in=0.01, fade_out=0.15, peak_db=-6.0, attenuation=16),
    # The Loot thrown: three real swishes of an arm through the air, each from its own file (0.15 to 0.2 s: a throw is quick).
    Cut("event.ch2l3.loot_throw", "swish_7.wav",
        "The Loot thrown: a short swish of air as the arm swings (3 variations)",
        "mono", segments=[(0.0, 0.19), ("swish_9.wav", 0.0, 0.2), ("swish_4.wav", 0.0, 0.15)],
        fade_in=0.004, fade_out=0.05, peak_db=-5.0, attenuation=24),
    # The Loot landing, the lure's noise: three takes of a piece of metal falling and bouncing on the floor, each from its own file.
    Cut("event.ch2l3.loot_land", "metal_falling_02.ogg",
        "The Loot landing on the floor, the lure's noise: metal hitting stone and bouncing (3 variations; plays where it lands, heard from far)",
        "mono", segments=[(0.0, 0.74), ("metal_falling_05.ogg", 0.0, 0.4), ("metal_falling_01.ogg", 0.15, 1.0)],
        fade_in=0.003, fade_out=0.2, peak_db=-3.0, attenuation=40),
    # Chapter 2 Level 3 (F3), the Pillars room. An object set on its pillar: a soft heavy set-down, three takes (metal thuds and a wood knock), from three files.
    Cut("event.ch2l3.pillar_place", "thud_3.wav",
        "An object set down on its pillar in The Archives: a soft heavy thud (3 variations; quiet, the hunters hear nothing)",
        "mono", segments=[(0.0, 0.42), ("thud_2.wav", 0.0, 0.5), ("wood_hit_03.ogg", 0.0, 0.4)],
        fade_in=0.003, fade_out=0.15, peak_db=-5.0, attenuation=20),
    # An object refused by a pillar: a dull knock (the lowest, dullest hits of the packs), three takes. Its noise is the level's (`objects.wrongPlaceNoiseRadius`).
    Cut("event.ch2l3.pillar_reject", "wood_hit_02.ogg",
        "An object on the wrong pillar of The Archives: a dull knock (3 variations; the noise a hunter hears is the level's, not this sound's range)",
        "mono", segments=[(0.0, 0.28), ("wood_hit_01.ogg", 0.0, 0.25), ("hit_02.ogg", 0.0, 0.5)],
        fade_in=0.003, fade_out=0.12, peak_db=-3.0, attenuation=32),
    # CC BY 4.0, credited in CREDITS.md. The intro waits 25 s and then distorts and fades it
    # over 3 s, so only the first 30 s are needed.
    Cut("music.elevator", "local_forecast_elevator.mp3",
        "The song in the elevator at the start of a new game (Kevin MacLeod, \"Local Forecast - Elevator\")",
        "stereo", segments=[(0.0, 30.0)], fade_in=0.0, fade_out=1.0, folder="licensed"),
    # Mono: it comes out of Level 4's ceiling speakers. Own work, see own/SOURCES.md.
    Cut("music.lounge", "everytunnel_nivel4_jazz.wav", "Level 4's jazz, without piano, by the project's author", "mono",
        segments=[(0.0, 112.6)], fade_in=0.0, fade_out=0.0, peak_db=-1.0, attenuation=64, folder="own"),
    # Stereo, in the head: the final credits' song, whole (its fade in and a skip's fade out are the game's,
    # client.screen.FinalCreditsScreen). Own work, see own/SOURCES.md.
    Cut("music.credits", "everytunnel_final_credits.wav", "The final credits' song, by the project's author", "stereo",
        segments=[(0.0, 94.0)], fade_in=0.0, fade_out=0.3, peak_db=-1.0, folder="own"),
]
