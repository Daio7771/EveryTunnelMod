"""
Chapter 2's final credits: the end of Every Tunnel's timeline, for full orchestra, organ, piano and
solo violin. The notes are written here and played by real CC0 recordings through FluidSynth (the
orchestra of VSCO 2 CE and the Old Piano FB; tools/sounds/common/soundfonts/SOURCES.md, fetched by
fetch.py there). No audio generator is involved.

The idea. The two menu themes share a home, D, and neither ever gets there: Chapter 1's (the
author's, menu_piano.py) hangs on D major 7 with an E flat on top, Chapter 2's (menu_theme_ch2.py)
swerves to B flat with the melody still holding its D. This piece is both of them finally arriving.
They fit: Chapter 1's sixth bar and Chapter 2's sixth bar are the same two notes, F and E. The third
theme is the Observant Guard's lament (catalog_ch2.ch2l2_guard_lament), moved to D minor.

The parts (3/4 throughout; bars counted from 0):

- Black (0-9): a heartbeat, a low D and Chapter 1's theme on a piano, as written.
- Waltz (10-21): Chapter 2's theme, the solo violin over its old piano, then the strings and winds.
- Descent (22-37): the lament over a string ostinato (3+3+2+2+2 sixteenths) that keeps growing.
- Battle (38-53): Chapter 2's theme by everyone, its wandering middle part too, and again the swerve to B flat.
- Loss (54-61): the lament whole, solo violin and harp.
- Light (62-81): Chapter 1's theme in D major, a horn alone, then the strings, then all on the way up.
- Apotheosis (82-105): Chapter 1's theme on top and Chapter 2's, turned major, under it, with the organ.
- The door (106-114): everything held on the leading note both themes were left on, a silence, and D major.
- Home (115-125): piano and violin alone. The E flat of Chapter 1's last chord comes back, and this time it falls to D.

Not a loop. `BARS_AT` gives the second of each part, to time the credits by (run this file to print them).
"""

from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
import itertools
import re
import threading

import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('sounds')
import menu_piano  # noqa: E402
import sampler  # noqa: E402

SR = sampler.SR
SOUNDFONTS = Path(__file__).resolve().parents[1] / "common" / "soundfonts"
BEATS = 3


# ===========================================================================
# Time

# name, bars, tempo at its first and last beat
PARTS = [
    ("black", 10, 54, 54), ("waltz", 12, 56, 61), ("descent", 16, 66, 75), ("battle", 14, 75, 76), ("fall", 2, 66, 58),
    ("loss", 8, 58, 54), ("light", 8, 62, 64), ("climb", 12, 67, 74), ("apotheosis", 22, 76, 77), ("broadening", 2, 72, 60),
    ("leading note", 1, 42, 42), ("the door", 8, 66, 62), ("home", 11, 54, 44)]
# A breath (seconds) before a bar; before "the door" it is a full silence
BREATHS = {10: 0.5, 54: 0.5, 62: 0.5, 107: 1.7, 115: 0.9, 124: 0.35}
START_S = 0.6


def _clock():
    beats, first, bar = [START_S], {}, 0
    for name, bars, a, b in PARTS:
        first[name] = bar
        for i in range(bars * BEATS):
            if i % BEATS == 0:
                beats[-1] += BREATHS.get(bar + i // BEATS, 0.0)
            beats.append(beats[-1] + 60.0 / (a + (b - a) * i / max(1, bars * BEATS - 1)))
        bar += bars
    return np.array(beats), first, bar


CLOCK, FIRST_BAR, TOTAL_BARS = _clock()


def at(bar, beat=0.0):
    """Seconds of a beat of a bar."""
    b = bar * BEATS + beat
    return float(np.interp(b, np.arange(len(CLOCK)), CLOCK)) if b < len(CLOCK) - 1 else float(CLOCK[-1] + (b - len(CLOCK) + 1) * 60.0 / 44)


BARS_AT = {name: at(bar) for name, bar in FIRST_BAR.items()}


# ===========================================================================
# Notation

def line(text):
    """"A4:2 Bb4:1 | r:3" -> [(beat from the first bar, beats, MIDI)]; every bar has to add up."""
    out = []
    for i, bar in enumerate(text.split("|")):
        beat = 0.0
        for item in bar.split():
            name, held = item.split(":")
            if name != "r":
                out.append((i * BEATS + beat, float(held), sampler.note_number(name)))
            beat += float(held)
        if abs(beat - BEATS) > 1e-6:
            raise ValueError(f"bar {i} has {beat} beats: {bar}")
    return out


QUALITIES = {"": (0, 4, 7), "m": (0, 3, 7), "7": (0, 4, 7, 10), "maj7": (0, 4, 7, 11), "m7": (0, 3, 7, 10), "mM7": (0, 3, 7, 11),
             "7sus": (0, 5, 7, 10), "sus": (0, 5, 7), "add9": (0, 4, 7, 2), "6": (0, 4, 7, 9), "maj#11": (0, 4, 7, 6),
             "susb9": (0, 5, 7, 1), "no5": (0, 4)}


def chords(text):
    """"Dm | Bb/D:2 A7:1" -> [(beat, beats, bass pitch class, pitch classes)]."""
    out = []
    for i, bar in enumerate(text.split("|")):
        items, beat = bar.split(), 0.0
        for item in items:
            name, _, held = item.partition(":")
            held = float(held) if held else BEATS / len(items)
            root, quality, bass = re.fullmatch(r"([A-G][#b]?)([^/]*)(?:/([A-G][#b]?))?", name).groups()
            r = sampler.note_number(root + "4") % 12
            out.append((i * BEATS + beat, held, sampler.note_number((bass or root) + "4") % 12, [(r + q) % 12 for q in QUALITIES[quality]]))
            beat += held
    return out


def nearest(pitch_class, centre):
    """The MIDI note of a pitch class closest to `centre`."""
    return min((m for m in range(centre - 6, centre + 7) if m % 12 == pitch_class), key=lambda m: abs(m - centre))


def voicings(progression, low, high, count):
    """`count` notes for each chord between low and high, every note of the chord there if it fits, moving as little as possible."""
    out, previous = [], None
    for _, _, _, classes in progression:
        notes = [m for m in range(low, high + 1) if m % 12 in classes]
        centre = (low + high) / 2.0

        def cost(v):
            gaps = sum(4.0 for a, b in zip(v, v[1:]) if b - a < 3)
            missing = 7.0 * (min(count, len(classes)) - len({m % 12 for m in v}))
            if previous is None:
                return missing + gaps + 0.3 * abs(np.mean(v) - centre) - 0.2 * (v[-1] - v[0])
            return missing + gaps + sum(abs(a - b) for a, b in zip(v, previous)) + 0.15 * abs(np.mean(v) - centre)

        previous = min(itertools.combinations(notes, count), key=cost)
        out.append(previous)
    return out


# ===========================================================================
# The players

# name: (dB to a common level, dB in the balance, place -1..1, width, reverb, seconds a note is started early)
STAGE = {
    "piano": (2, 5, -0.10, 0.8, 0.30, 0.00), "old_piano": (2, 2, -0.15, 0.7, 0.35, 0.00),
    "solo_violin": (2, 1, -0.12, 0.5, 0.42, 0.06), "harp": (2, -6, -0.45, 0.6, 0.40, 0.01),
    "violins": (5, 4, -0.38, 0.8, 0.42, 0.14), "violins_spic": (0, -1, -0.38, 0.8, 0.30, 0.05), "violins_trem": (-1, -5, -0.38, 0.9, 0.45, 0.06),
    "violas": (3, -2, 0.12, 0.8, 0.40, 0.08), "violas_spic": (2, -1, 0.15, 0.8, 0.28, 0.035), "violas_trem": (2, -5, 0.12, 0.9, 0.42, 0.06),
    "cellos": (-4, 2, 0.35, 0.8, 0.36, 0.05), "cellos_spic": (2, 0, 0.35, 0.8, 0.24, 0.04), "cellos_pizz": (4, -3, 0.35, 0.8, 0.32, 0.015),
    "cellos_trem": (-5, -5, 0.35, 0.8, 0.36, 0.06),
    "basses": (-1, 3, 0.42, 0.6, 0.24, 0.05), "basses_spic": (3, 2, 0.42, 0.6, 0.20, 0.04), "basses_pizz": (3, -2, 0.42, 0.6, 0.28, 0.02),
    "flute": (5, -10, -0.12, 0.6, 0.48, 0.05), "oboe": (-1, -5, 0.08, 0.6, 0.46, 0.04), "clarinet": (3, -4, 0.10, 0.6, 0.46, 0.12),
    "piccolo": (-7, -10, -0.10, 0.6, 0.50, 0.04),
    "horns": (0, -3, -0.28, 0.8, 0.55, 0.05), "trumpets": (5, 2, 0.22, 0.7, 0.46, 0.03), "trombones": (2, -6, 0.34, 0.7, 0.44, 0.05),
    "tuba": (17, 6, 0.30, 0.5, 0.38, 0.05), "horns_stac": (10, -4, -0.28, 0.8, 0.50, 0.03), "trombones_stac": (3, -3, 0.34, 0.7, 0.40, 0.03),
    "organ": (0, -5, 0.0, 1.0, 0.50, 0.08), "organ_pedal": (-2, -1, 0.0, 0.8, 0.40, 0.10), "organ_soft": (7, -6, 0.0, 1.0, 0.50, 0.08),
    "bells": (0, -4, 0.40, 0.7, 0.55, 0.0), "glockenspiel": (-5, -6, -0.40, 0.6, 0.55, 0.0),
    "timpani": (0, 6, 0.10, 0.8, 0.40, 0.005), "timpani_roll": (0, 1, 0.10, 0.8, 0.42, 0.0),
    "giant_drum": (-8, 14, -0.05, 0.9, 0.42, 0.005), "drums": (0, 7, -0.05, 1.0, 0.42, 0.0),
}
LOW_CUT = {"violins": 170, "violins_spic": 170, "violins_trem": 200, "flute": 220, "oboe": 200, "trumpets": 150, "horns": 75, "harp": 60,
           "violas": 120, "violas_spic": 120, "solo_violin": 180, "clarinet": 130, "organ": 90, "organ_soft": 60, "piccolo": 400, "bells": 150,
           "glockenspiel": 400, "piano": 40}
BOWED = ("violins", "violas", "cellos", "solo_violin")      # their soft recordings swell in slowly
SOFT = 1                                                    # the channel where those play the loud ones, turned down
ROLL = 2                                                    # drums: the channel of the rolls and swells
SF_NAME = {"old_piano": "old_piano_fb"}
TOP = {"violins": 91, "violins_spic": 90, "violins_trem": 91, "trumpets": 86, "flute": 98, "oboe": 91, "horns": 79, "solo_violin": 98}


class Orchestra:
    def __init__(self, rng):
        self.rng = rng
        self.parts = {}
        self.turn = {}

    def part(self, name):
        if name not in self.parts:
            font = SF_NAME.get(name, "vsco_" + name)
            p = sampler.Part(SOUNDFONTS / f"{font}.sf2")
            if name in BOWED:
                p.control(0.0, 7, 58, channel=SOFT)                 # -9 dB against the default 100
            elif name.endswith(("_spic", "_pizz", "_stac")) or name in ("timpani", "drums", "giant_drum"):
                p.programs[1] = 1                                   # the second round robin
                p.channels.add(1)
            self.parts[name] = p
        return self.parts[name]

    def note(self, name, start, seconds, midi, velocity, loose=0.010, channel=None):
        """One note, a hair away from its time and its velocity."""
        while midi > TOP.get(name, 127):
            midi -= 12
        p = self.part(name)
        v = velocity + self.rng.normal(0.0, 2.2)
        if channel is None:
            channel = 0
            if name in BOWED and v < 74:
                channel, v = SOFT, max(66.0, v * 1.32)
            elif 1 in p.programs:
                channel = self.turn[name] = 1 - self.turn.get(name, 1)
        t = start - STAGE[name][5] + float(np.clip(self.rng.normal(0.0, loose), -2.2 * loose, 2.2 * loose))
        p.note(max(0.0, t), max(0.05, seconds), int(midi), v, channel=channel)

    def play(self, name, bar, text, velocity, octave=0, held=1.03, swell=0.0, bite=None):
        """A melody from `bar` on. velocity: one, or from-to over the line. swell: more towards its middle. bite: a short
        bowed attack under each note (the strings' long recordings speak softly)."""
        notes = line(text) if isinstance(text, str) else text
        a, b = velocity if isinstance(velocity, tuple) else (velocity, velocity)
        span = max(n[0] + n[1] for n in notes)
        for beat, beats, midi in notes:
            x = beat / span
            v = a + (b - a) * x + swell * np.sin(np.pi * x) + (3 if beat % BEATS == 0 else 0)
            t0, t1 = at(bar, beat), at(bar, beat + beats)
            self.note(name, t0, (t1 - t0) * held + 0.02, midi + 12 * octave, v)
            if bite:
                self.note(name + "_spic", t0, 0.4, midi + 12 * octave, v * bite)

    def pad(self, name, bar, text, low, high, count, velocity, held=1.02):
        """Held chords; a note two chords share is held through (up to 8 s)."""
        progression = chords(text)
        a, b = velocity if isinstance(velocity, tuple) else (velocity, velocity)
        span = progression[-1][0] + progression[-1][1]
        going = {}
        def end(midi, t):
            start, v = going.pop(midi)
            self.note(name, start, (t - start) * held + 0.05, midi, v)
        for (beat, beats, _, _), voices in zip(progression, voicings(progression, low, high, count)):
            t = at(bar, beat)
            for midi in list(going):
                if midi not in voices or at(bar, beat + beats) - going[midi][0] > 8.0:
                    end(midi, t)
            for midi in voices:
                going.setdefault(midi, (t, a + (b - a) * beat / span))
        for midi in list(going):
            end(midi, at(bar, span))

    def bass(self, name, bar, text, centre, velocity, octaves=(0,), held=1.0):
        a, b = velocity if isinstance(velocity, tuple) else (velocity, velocity)
        progression = chords(text)
        span = progression[-1][0] + progression[-1][1]
        for beat, beats, root, _ in progression:
            for o in octaves:
                t0, t1 = at(bar, beat), at(bar, beat + beats)
                self.note(name, t0, (t1 - t0) * held, nearest(root, centre) + 12 * o, a + (b - a) * beat / span)

    def ostinato(self, name, bar, text, centre, velocity, figure, accents=(0, 3, 6, 8, 10), step=0.25, weight=20):
        """Short notes on a chord: `figure` indexes root, fifth, octave, tenth, twelfth; None is a rest."""
        a, b = velocity if isinstance(velocity, tuple) else (velocity, velocity)
        progression = chords(text)
        span = progression[-1][0] + progression[-1][1]
        for beat, beats, root, classes in progression:
            low = nearest(classes[0] if name.startswith("vio") else root, centre)
            ladder = [m for m in range(low, low + 25) if m % 12 in classes[:3] or m == low]
            for k in range(int(round(beats / step))):
                slot = int(round((beat % BEATS) / step)) + k
                degree = figure[slot % len(figure)]
                if degree is None:
                    continue
                t = at(bar, beat + k * step)
                v = a + (b - a) * (beat + k * step) / span + (weight if slot % 12 in accents else 0)
                self.note(name, t, 0.35, ladder[min(degree, len(ladder) - 1)], min(v, 124), loose=0.006)

    def hits(self, name, bar, count, pattern, velocity, midi):
        """A drum pattern [(beat, share of the velocity)], every bar for `count` bars. midi: a note, or one for each bar."""
        a, b = velocity if isinstance(velocity, tuple) else (velocity, velocity)
        for i in range(count):
            for beat, share in pattern:
                v = (a + (b - a) * (i + beat / BEATS) / count) * share
                self.note(name, at(bar + i, beat), 1.5, midi[i % len(midi)] if isinstance(midi, list) else midi, min(v, 126), loose=0.005)

    def roll(self, name, bar, beat, to_bar, to_beat, midi, velocity, quiet=30, loud=127):
        """A roll growing to a point (its recording is even: the expression makes the crescendo)."""
        t0, t1 = at(bar, beat), at(to_bar, to_beat)
        p = self.part(name)
        channel = ROLL if name == "drums" else 0
        p.ramp(t0 - 0.05, t1 - t0, 11, quiet, loud, channel=channel)
        self.note(name, t0, t1 - t0, midi, velocity, loose=0.0, channel=channel)

    def cymbal_swell(self, bar, beat=0.0, velocity=90, size="long"):
        """A suspended cymbal rolled up to a beat (the recordings peak 1.2, 3.5 and 7 s in)."""
        midi, peak = {"short": (47, 1.23), "median": (48, 3.50), "long": (50, 7.0)}[size]
        self.note("drums", at(bar, beat) - peak, peak + 0.4, midi, velocity, loose=0.0, channel=3)

    def harp_arpeggio(self, bar, text, low, count, velocity, step=0.5, down=True):
        """The chord's notes from `low` up, one every `step` beats, and down again."""
        a, b = velocity if isinstance(velocity, tuple) else (velocity, velocity)
        progression = chords(text)
        for i, (beat, beats, root, classes) in enumerate(progression):
            first = nearest(root, low)
            notes = [first] + [m for m in range(first + 5, first + 48) if m % 12 in classes]
            up = notes[:count]
            order = up + (up[-2:0:-1] if down else [])
            for k in range(int(round(beats / step))):
                self.note("harp", at(bar, beat + k * step), 3.0, order[k % len(order)], a + (b - a) * i / len(progression) + (6 if k == 0 else 0))


# ===========================================================================
# The themes

CH2 = "A4:2 Bb4:1 | A4:1.5 G4:0.5 F4:1 | Bb4:2 A4:1 | G4:1 A4:1 C#5:1 | D5:2 E5:1 | F5:2 E5:1"
CH2_MIDDLE = "D5:2 C5:1 | Bb4:1.5 A4:0.5 Ab4:1 | G4:2 F4:1 | Bb4:2 A4:1 | A4:1.5 G4:0.5 F4:1 | B4:2 A4:1 | D5:2 C#5:1 | C#5:1 E5:1 G5:1"
CH2_MAJOR = "A4:2 B4:1 | A4:1.5 G4:0.5 F#4:1 | B4:2 A4:1 | G4:1 A4:1 C#5:1 | D5:3"
CH1_FIRST = "A4:2 C#5:1 | D5:2 B4:1 | A4:2 E4:1 | F#4:3 | A4:2 C#5:1 | F4:2 E4:1 | Bb4:2 A4:1 | Bb4:2 A4:1"
CH1_SECOND = "D5:1 C#5:1 A4:1 | E5:2 D5:1 | D5:2 E5:1 | F#5:2 D5:1 | A5:2 F#5:1 | F5:2 C#5:1 | E5:2 D5:1 | Bb4:2 D5:1"
LAMENT_LOW = "A4:2 G4:1 | F4:1 E4:1 D4:1 | D4:3 | r:3 | Bb4:2 A4:1 | G4:1 F4:1 D4:1 | E4:3 | C#4:3"
LAMENT_HIGH = "A4:2 G4:1 | F4:1 G4:1 A4:1 | C5:2 Bb4:1 | A4:1 G4:1 E4:1 | D5:2 C5:1 | Bb4:1 C5:1 D5:1 | E5:3 | C#5:1 E5:1 G5:1"

SIXTEENTHS = (0, 2, 1, 0, 2, 1, 0, 2, 0, 3, 0, 2)               # 3 + 3 + 2 + 2 + 2
EIGHTHS = (2, 3, 4, 3, 5, 4)
BIG_DRUMS = [(0, 1.0), (0.75, 0.72), (1.5, 0.86), (2.0, 0.68), (2.5, 0.80)]     # the same accents
SMALL_DRUMS = [(0, 1.0), (1.5, 0.75)]


# ===========================================================================
# The piece

def black(o):
    """0-9: the heartbeat, a low D, and Chapter 1's theme as its author wrote it."""
    for bar in range(10):
        o.note("giant_drum", at(bar), 1.2, 36, 54 + 1.5 * bar, loose=0.004)
        o.note("giant_drum", at(bar) + 0.30, 1.2, 36, 42 + 1.2 * bar, loose=0.004)
    for bar in (0, 3, 6):
        o.note("organ_soft", at(bar), at(bar + 3) - at(bar) + 0.6, 38, 62)
        o.note("basses", at(bar), at(bar + 3) - at(bar) + 0.5, 38, 46)
    o.note("organ_soft", at(9), at(10) - at(9) + 0.4, 45, 62)
    for i, (bass, chord, melody, opts) in enumerate(menu_piano.BARS[:8]):
        bar = 2 + i
        o.note("piano", at(bar), at(bar + 1) - at(bar) + 0.5, bass, 66)
        o.note("piano", at(bar) + 0.03, at(bar + 1) - at(bar) + 0.3, bass + 12, 54)
        for beat, v in ((1, 50), (2, 44)):
            if beat == 2 and opts.get("no_chord_beat3"):
                continue
            for k, midi in enumerate(chord):
                o.note("piano", at(bar, beat) + 0.07 * k, 2.2, midi, v, loose=0.014)
        for beat, midi, v in melody:
            o.note("piano", at(bar, beat), 2.6, midi, 48 + 68 * v, loose=0.016)
        if "upper" in opts:
            o.note("glockenspiel", at(bar, 2.5), 4.0, opts["upper"][0], 44)
    o.pad("violins_trem", 5, "Dmaj7 | Dmaj7 | DmM7 | Bbmaj7 | Asusb9", 74, 88, 2, (30, 52))
    o.pad("violas", 6, "D | Dm | Bb | Asusb9", 53, 65, 2, (40, 56))


def waltz(o):
    """10-21: Chapter 2's theme, first as its menu plays it, then opened up."""
    changes = "Dm | Dm | Gm | A7 | Dm | Dm/A:2 A7:1"
    opened = "Dm | Dm/F | Gm | A7 | Dm | Dm/A:2 A7:1"
    for bar, text, v in ((10, "Dm | Dm | Gm | A7 | Dm | A7", 50), (16, "Dm | Dm | Gm | A7 | Dm | A7", 54)):
        o.bass("old_piano", bar, text, 43, v + 10)
        for i, voices in enumerate(voicings(chords(text), 49, 60, 3)):
            for beat, soft in ((1, 0), (2, 6)):
                for k, midi in enumerate(voices):
                    o.note("old_piano", at(bar + i, beat) + 0.03 + 0.012 * k, 0.9, midi, v - soft)
        o.bass("cellos_pizz", bar, text, 45, v + 18)
        o.bass("basses_pizz", bar, text, 36, v + 14)
    o.play("solo_violin", 10, CH2, (84, 94), swell=6, held=1.05)
    o.pad("violas", 13, "A7 | Dm | Dm/A:2 A7:1", 53, 67, 2, (46, 54))
    # The second time: the violins and the winds an octave up, a horn answering
    o.play("violins", 16, CH2, (78, 100), octave=1, swell=5)
    o.play("violins", 16, CH2, (72, 94), swell=5)
    o.play("flute", 16, CH2, (72, 90), octave=1)
    o.play("oboe", 16, CH2, (66, 84))
    o.play("horns", 16, "D4:3 | F4:2 D4:1 | D4:3 | C#4:3 | F4:2 G4:1 | A4:3", (58, 80))
    o.pad("violas", 16, opened, 53, 69, 2, (60, 80))
    o.pad("cellos", 16, opened, 45, 58, 2, (58, 78))
    o.bass("basses", 16, opened, 38, (56, 76))
    o.harp_arpeggio(16, changes, 50, 4, (62, 84))
    o.roll("timpani_roll", 20, 0, 22, 0, 45, 60, quiet=20, loud=100)
    o.cymbal_swell(22, velocity=62, size="median")


def descent(o):
    """22-37: the lament over an ostinato that takes the whole orchestra in."""
    first = "Dm | Dm | Bb | Bb | Gm | Gm | A7sus | A7"
    second = "Dm | Bb | F | C/E | Bb | Gm | A7sus | A7"
    o.ostinato("cellos_spic", 22, first, 50, (62, 80), SIXTEENTHS)
    o.ostinato("cellos_spic", 30, second, 50, (82, 98), SIXTEENTHS)
    o.ostinato("violas_spic", 26, "Gm | Gm | A7sus | A7", 62, (58, 74), SIXTEENTHS)
    o.ostinato("violas_spic", 30, second, 62, (76, 96), SIXTEENTHS)
    o.ostinato("violins_spic", 30, second, 67, (66, 92), EIGHTHS, accents=(0, 6), step=0.5)
    o.bass("basses_pizz", 22, first, 38, (74, 92))
    o.bass("basses", 22, first, 38, (52, 72))
    o.bass("basses", 30, second, 38, (76, 100))
    o.bass("basses_spic", 30, second, 38, (84, 108))
    # The lament: cellos and horn, then everyone who sings
    o.play("cellos", 22, LAMENT_LOW, (72, 88), octave=-1, swell=6)
    o.play("horns", 22, LAMENT_LOW, (64, 84), octave=0, swell=4)
    o.play("clarinet", 25, "r:1 F5:1 D5:1 | D5:3 | r:3 | G4:1 A4:1 Bb4:1 | A4:3", (64, 80))
    o.play("oboe", 25, "r:1 F5:1 D5:1 | D5:3", 64)
    o.play("violins", 30, LAMENT_HIGH, (84, 112), octave=1, bite=0.8)
    o.play("violins", 30, LAMENT_HIGH, (80, 108))
    o.play("trumpets", 30, LAMENT_HIGH, (62, 104))
    o.play("horns", 30, "F4:3 | D4:3 | A4:3 | G4:3 | F4:3 | G4:3 | A4:3 | A4:3", (76, 108))
    o.pad("trombones", 30, second, 48, 62, 2, (56, 100))
    o.bass("tuba", 30, second, 38, (60, 100))
    o.pad("violas_trem", 30, second, 55, 72, 2, (60, 96))
    # Drums: from a pulse to a march
    o.hits("giant_drum", 22, 4, SMALL_DRUMS, (58, 70), 36)
    o.hits("giant_drum", 26, 4, BIG_DRUMS, (66, 82), 36)
    o.hits("giant_drum", 30, 8, BIG_DRUMS, (82, 112), 36)
    o.hits("giant_drum", 34, 4, [(0.5, 0.7), (1.0, 0.75), (1.75, 0.7), (2.25, 0.75), (2.75, 0.8)], (66, 100), 38)
    o.hits("timpani", 22, 8, [(0, 1.0)], (72, 88), [38, 38, 46, 46, 43, 43, 45, 45])
    o.hits("timpani", 30, 6, [(0, 1.0), (1.5, 0.8), (2.5, 0.85)], (88, 106), [38, 46, 41, 40, 46, 43])
    o.roll("timpani_roll", 36, 0, 38, 0, 45, 100, quiet=45)
    o.roll("drums", 36, 0, 38, 0, 39, 100, quiet=20, loud=120)
    o.cymbal_swell(30, velocity=66, size="median")
    o.cymbal_swell(38, velocity=112, size="long")


def battle(o):
    """38-53: Chapter 2's theme by the whole orchestra, its middle part, and the swerve to B flat."""
    one = "Dm | Bb | Gm | A7 | Dm/F | Dm/A:2 A7:1"
    two = "Bb | Gm | Fm | Eb/G | Dm/A | G | A7sus | A7"
    whole = one + " | " + two
    o.play("violins", 38, CH2, (112, 120), octave=1, bite=0.85)
    o.play("violins", 38, CH2, (108, 116), bite=0.8)
    o.play("trumpets", 38, CH2, (106, 118))
    o.play("flute", 38, CH2, 112, octave=1)
    o.play("oboe", 38, CH2, 108)
    o.play("horns", 38, "D4:1 E4:1 F4:1 | D4:3 | D4:1 C4:1 Bb3:1 | C#4:3 | F4:1 E4:1 D4:1 | A4:2 G4:1", (108, 116))
    # The middle part: low voices take it, the violins go over the top
    o.play("violins", 44, CH2_MIDDLE, (106, 122), octave=1, bite=0.85)
    o.play("violins", 44, CH2_MIDDLE, (102, 118))
    o.play("horns", 44, CH2_MIDDLE, (108, 122))
    o.play("cellos", 44, CH2_MIDDLE, (104, 118), octave=-1)
    o.play("trumpets", 47, "Bb4:2 A4:1 | A4:1.5 G4:0.5 F4:1 | B4:2 A4:1 | D5:2 C#5:1 | C#5:1 E5:1 G5:1", (92, 122))
    o.play("flute", 44, CH2_MIDDLE, (100, 118), octave=1)
    o.pad("trombones", 38, whole, 48, 64, 3, (102, 116))
    o.bass("tuba", 38, whole, 36, (104, 118))
    o.pad("violas", 38, whole, 55, 72, 2, (100, 114))
    o.pad("cellos", 38, one, 46, 60, 2, 100)
    o.bass("basses", 38, whole, 38, (108, 118))
    o.bass("organ_pedal", 38, whole, 41, (84, 104))
    o.ostinato("cellos_spic", 38, whole, 50, (96, 108), SIXTEENTHS, weight=16)
    o.ostinato("violas_spic", 38, whole, 62, (94, 106), SIXTEENTHS, weight=16)
    o.bass("trombones_stac", 38, whole, 45, 108)
    o.hits("giant_drum", 38, 13, BIG_DRUMS, (112, 122), 36)
    o.hits("giant_drum", 38, 13, [(0.5, 0.75), (1.0, 0.85), (1.75, 0.75), (2.25, 0.8), (2.75, 0.85)], (92, 106), 38)
    o.hits("drums", 38, 13, [(0, 1.0)], 112, 36)
    o.hits("drums", 38, 12, [(1, 0.9), (1.75, 0.6), (2, 0.9), (2.5, 0.6), (2.75, 0.7)], (70, 90), 38)
    o.hits("timpani", 38, 13, [(0, 1.0), (1.5, 0.8), (2.5, 0.9)], (108, 118), [38, 46, 43, 45, 41, 45, 46, 43, 41, 43, 45, 43, 45])
    for bar, v in ((38, 118), (42, 96), (44, 112), (48, 98), (49, 108)):
        o.note("drums", at(bar), 6.0, 49, v, loose=0.0)
    o.roll("timpani_roll", 51, 0, 52, 0, 45, 112, quiet=60)
    o.roll("drums", 50, 0, 52, 0, 39, 110, quiet=20)
    o.cymbal_swell(52, velocity=118, size="median")
    # 52-53: not D minor. B flat, the melody left holding its D
    o.play("violins", 52, "D5:3 | D5:2 r:1", (120, 84), octave=1)
    o.play("trumpets", 52, "D5:3 | r:3", 116)
    o.pad("horns", 52, "Bb", 53, 70, 2, 116)
    o.pad("trombones", 52, "Bb", 46, 65, 3, 116)
    o.pad("violas", 52, "Bb | Bb", 53, 70, 2, (108, 70))
    o.pad("cellos", 52, "Bb | Bb", 46, 58, 2, (108, 70))
    for name, midi, v in (("tuba", 34, 116), ("basses", 34, 118), ("organ_pedal", 46, 104), ("timpani", 46, 122), ("giant_drum", 36, 124), ("drums", 36, 122)):
        o.note(name, at(52), at(53, 1) - at(52), midi, v, loose=0.0)
    o.note("drums", at(52), 9.0, 46, 106, loose=0.0)
    o.note("drums", at(52), 7.0, 49, 114, loose=0.0)


def loss(o):
    """54-61: the lament whole."""
    text = "Bbmaj7 | F/A | Gm | Dm/F | Ebmaj7 | Bb/D | A7sus | A7"
    o.play("solo_violin", 54, "A5:2 G5:1 | F5:1.5 E5:0.5 C5:1 | Bb5:2 A5:1 | G5:1 F5:1 D5:1 | G5:2 F5:1 | F5:1 D5:1 Bb4:1 | D5:2 E5:1 | C#5:3",
           (92, 84), swell=10, held=1.06)
    o.play("clarinet", 54, "D4:3 | C4:3 | D4:3 | A3:3 | Bb3:3 | D4:3 | D4:3 | C#4:3", 62)
    o.harp_arpeggio(54, text, 46, 4, (66, 58))
    o.pad("violas", 54, text, 53, 67, 2, 52)
    o.pad("cellos", 54, text, 46, 60, 2, 52)
    o.bass("basses", 54, text, 38, 50)
    o.bass("piano", 54, text, 38, 44)
    o.note("bells", at(54), 8.0, 70, 34)
    for bar in (58, 60):
        o.note("giant_drum", at(bar), 1.2, 36, 56, loose=0.004)
        o.note("giant_drum", at(bar) + 0.30, 1.2, 36, 44, loose=0.004)


def light(o):
    """62-81: Chapter 1's theme, one horn, then the strings, then everyone climbing."""
    one = "D | G/D | Bbmaj7 | G | D/F# | DmM7/F | Bb | Asusb9"
    two = "D | D/F# | Bb | G | D/F# | Dm/F | Bbno5 | Bb/A"
    rise = "Bb | C | A7sus | A7"
    o.play("horns", 62, CH1_FIRST, (74, 88), swell=6)
    o.play("piano", 62, CH1_FIRST, (54, 62), octave=1, held=1.5)
    o.harp_arpeggio(62, one, 50, 4, (56, 66))
    o.pad("violins", 62, one, 66, 81, 2, (44, 62))
    o.pad("violas", 62, one, 57, 69, 2, (46, 64))
    o.pad("cellos", 62, one, 46, 60, 1, (46, 64))
    o.bass("basses", 62, one, 38, (46, 64))
    o.play("flute", 65, "r:1 D5:1 F#5:1 | A5:3 | A5:2 G5:1 | F5:3 | E5:3", 66)
    o.note("bells", at(62), 8.0, 74, 40)
    # The strings take it
    o.play("violins", 70, CH1_SECOND, (84, 106), swell=4)
    o.play("violins", 70, CH1_SECOND, (74, 102), octave=1)
    o.play("flute", 70, CH1_SECOND, (74, 100), octave=1)
    o.play("oboe", 70, CH1_SECOND, (68, 94))
    o.play("horns", 70, "F#4:3 | A4:3 | F4:3 | B3:3 | D4:2 C#4:1 | A3:3 | D4:3 | D4:3", (72, 100))
    o.pad("violas", 70, two, 57, 72, 2, (68, 94))
    o.pad("cellos", 70, two, 48, 62, 2, (68, 92))
    o.bass("basses", 70, two, 38, (70, 96))
    o.harp_arpeggio(70, two, 50, 5, (70, 90))
    o.ostinato("violas_spic", 70, two, 62, (54, 86), EIGHTHS, accents=(0, 6), step=0.5)
    o.ostinato("cellos_spic", 74, "D/F# | Dm/F | Bbno5 | Bb/A", 50, (66, 88), SIXTEENTHS)
    o.pad("trombones", 74, "D/F# | Dm/F | Bbno5 | Bb/A", 50, 64, 2, (56, 88))
    o.bass("organ_soft", 70, two, 41, (64, 90))
    o.hits("giant_drum", 70, 4, SMALL_DRUMS, (56, 68), 36)
    o.hits("giant_drum", 74, 4, BIG_DRUMS, (70, 92), 36)
    o.hits("timpani", 74, 4, [(0, 1.0), (1.5, 0.75)], (74, 96), [42, 41, 46, 45])
    # 78-81: up the scale to the leading note
    o.play("violins", 78, "F5:2 G5:1 | G5:2 A5:1 | A5:2 B5:1 | C#6:3", (106, 122), bite=0.8)
    o.play("violins", 78, "F5:2 G5:1 | G5:2 A5:1 | A5:2 B5:1 | C#6:3", (100, 118), octave=-1)
    o.play("trumpets", 78, "F4:2 G4:1 | G4:2 A4:1 | A4:2 B4:1 | C#5:3", (92, 118))
    o.play("flute", 78, "F5:2 G5:1 | G5:2 A5:1 | A5:2 B5:1 | C#6:3", (100, 114))
    o.play("horns", 78, "D4:3 | E4:3 | D4:3 | E4:1 G4:1 A4:1", (100, 118))
    o.pad("trombones", 78, rise, 50, 65, 3, (94, 114))
    o.pad("violas", 78, rise, 57, 72, 2, (96, 112))
    o.bass("tuba", 78, rise, 38, (92, 114))
    o.bass("basses", 78, rise, 38, (98, 116))
    o.bass("organ_pedal", 78, rise, 45, (76, 100))
    o.ostinato("cellos_spic", 78, rise, 50, (90, 108), SIXTEENTHS, weight=16)
    o.ostinato("violas_spic", 78, rise, 62, (88, 108), SIXTEENTHS, weight=16)
    o.hits("giant_drum", 78, 4, BIG_DRUMS, (94, 118), 36)
    o.hits("giant_drum", 80, 2, [(k * 0.25, 0.8 + 0.2 * (k % 4 == 0)) for k in range(12)], (70, 112), 38)
    o.hits("timpani", 78, 2, [(0, 1.0), (1.5, 0.8), (2.5, 0.85)], (98, 108), [46, 48])
    o.roll("timpani_roll", 80, 0, 82, 0, 45, 112, quiet=45)
    o.roll("drums", 80, 0, 82, 0, 39, 110, quiet=20)
    o.cymbal_swell(82, velocity=120, size="long")


def apotheosis(o):
    """82-105: both themes at once in D major."""
    one = "D | G | Bb | G | D/F# | Dm/F | Bb | Bb/A:2 A7:1"
    two = "D | A/C#:2 D:1 | Bb | G | D/F# | F | Bbno5 | C"
    three = "Bb | C | D | D/F# | G | Gm | D/A | A7sus:2 A7:1"
    whole = " | ".join((one, two, three))
    # Chapter 1 on top
    top = "A4:2 C#5:1 | D5:2 B4:1 | A4:2 E5:1 | F#5:3 | A4:2 C#5:1 | F5:2 E5:1 | Bb4:2 A4:1 | Bb4:2 A4:1"
    second = "D5:1 C#5:1 A4:1 | E5:2 D5:1 | D5:2 E5:1 | F#5:2 D5:1 | A5:2 F#5:1 | F5:2 C5:1 | E5:2 D5:1 | E5:1 F5:1 G5:1"
    crown = "D5:2 F5:1 | E5:2 G5:1 | F#5:2 A5:1 | D6:3 | B5:2 A5:1 | Bb5:2 A5:1 | A5:2 F#5:1 | E5:2 C#5:1"
    o.play("violins", 82, top, (114, 116), octave=1, bite=0.85)
    o.play("violins", 82, top, 110, bite=0.8)
    o.play("violins", 90, second, (112, 118), bite=0.9)
    o.play("violins", 90, second, (108, 114), octave=1)
    o.play("violins", 98, crown, (116, 124), bite=0.9)
    o.play("violins", 98, crown, (108, 116), octave=-1)
    o.play("flute", 82, top + " | " + second, (110, 118), octave=1)
    o.play("flute", 98, crown, 118, octave=1)
    o.play("piccolo", 90, second, (92, 104), octave=1)
    o.play("piccolo", 98, crown, 104, octave=1)
    o.play("oboe", 82, top + " | " + second, (104, 112))
    o.play("trumpets", 82, top, (106, 112))
    o.play("trumpets", 90, second, (106, 118))
    o.play("trumpets", 98, "D5:2 F5:1 | E5:2 G5:1 | F#5:2 A5:1 | A5:3 | G5:2 F#5:1 | G5:2 F5:1 | F#5:2 D5:1 | D5:2 C#5:1", (112, 122))
    # Chapter 2 under it, in major
    under = "A3:2 B3:1 | B3:1.5 A3:0.5 G3:1 | Bb3:2 A3:1 | G3:1 A3:1 B3:1 | D4:2 E4:1 | F4:2 E4:1 | D4:2 F4:1 | D4:2 C#4:1"
    under2 = "A3:2 B3:1 | A3:1.5 B3:0.5 C#4:1 | D4:2 F4:1 | D4:1 B3:1 G3:1 | D4:2 E4:1 | F4:2 A4:1 | D4:3 | E4:1 F4:1 G4:1"
    under3 = "F4:2 D4:1 | G4:2 E4:1 | A4:2 F#4:1 | F#4:3 | D4:1 E4:1 G4:1 | D4:1 E4:1 G4:1 | F#4:2 A4:1 | G4:2 E4:1"
    for bar, text in ((82, under), (90, under2), (98, under3)):
        o.play("horns", bar, text, (112, 118))
        o.play("cellos", bar, text, (108, 114))
    # The harmony, the organ, the ostinato
    o.pad("trombones", 82, whole, 50, 66, 3, (104, 118))
    o.pad("violas", 82, whole, 57, 74, 2, (104, 114))
    o.bass("tuba", 82, whole, 38, (106, 118))
    o.bass("basses", 82, whole, 38, (110, 118))
    o.pad("organ", 82, one + " | " + two, 57, 78, 4, (76, 88))
    o.pad("organ", 98, three, 57, 81, 5, (92, 106))
    o.bass("organ_pedal", 82, whole, 41, (96, 114))
    o.ostinato("cellos_spic", 82, whole, 50, (94, 104), SIXTEENTHS, weight=16)
    o.ostinato("violas_spic", 82, whole, 62, (94, 104), SIXTEENTHS, weight=16)
    o.harp_arpeggio(82, whole, 50, 6, 104, step=0.25)
    roots = [38, 43, 46, 43, 42, 41, 46, 45, 38, 49, 46, 43, 42, 41, 46, 48, 46, 48, 38, 42, 43, 43, 45, 45]
    o.hits("timpani", 82, 23, [(0, 1.0), (1.5, 0.78), (2.5, 0.88)], (110, 120), roots)
    o.hits("giant_drum", 82, 16, BIG_DRUMS, (112, 118), 36)
    o.hits("giant_drum", 82, 16, [(0.5, 0.7), (1.0, 0.8), (1.75, 0.7), (2.25, 0.75), (2.75, 0.8)], (88, 100), 38)
    o.hits("giant_drum", 98, 7, BIG_DRUMS, (118, 124), 36)
    o.hits("giant_drum", 98, 7, [(0.5, 0.75), (1.0, 0.9), (1.75, 0.75), (2.0, 0.8), (2.25, 0.8), (2.75, 0.85)], (100, 114), 38)
    o.hits("drums", 82, 23, [(0, 1.0)], 114, 36)
    o.hits("drums", 82, 23, [(1, 1.0), (1.5, 0.55), (1.75, 0.6), (2, 1.0), (2.5, 0.6), (2.75, 0.7)], (72, 92), 38)
    for bar, v in ((82, 122), (86, 98), (90, 114), (94, 100), (98, 118), (100, 108), (102, 118)):
        o.note("drums", at(bar), 6.0, 49, v, loose=0.0)
    for bar, midi in ((82, 74), (84, 70), (86, 69), (88, 70), (90, 74), (92, 70), (94, 69), (96, 70), (98, 70), (99, 72), (100, 74), (102, 67), (104, 69)):
        o.note("bells", at(bar), 6.0, midi, 96)
    for bar in (90, 98):
        o.cymbal_swell(bar, velocity=100, size="median")


def door(o):
    """106-114: the note both themes were left on, a silence, and home."""
    # 105's second half and 106: everything on A7, the C sharp on top, cut off before the silence
    end = at(107) - BREATHS[107]
    held = (end - at(106)) / (at(107) - at(106)) - 0.01
    o.play("violins", 106, "C#6:3", 122, held=held)
    o.play("violins", 106, "C#5:3", 118, held=held)
    o.play("flute", 106, "C#6:3", 118, held=held)
    o.play("trumpets", 106, "C#5:3", 118, held=held)
    o.play("trumpets", 106, "G4:3", 110, held=held)
    o.play("horns", 106, "E4:3", 116, held=held)
    o.play("horns", 106, "A3:3", 116, held=held)
    o.pad("trombones", 106, "A7", 49, 64, 3, 116, held=held)
    o.pad("violas_trem", 106, "A7", 57, 72, 2, 116, held=held)
    o.pad("cellos_trem", 106, "A7", 45, 58, 2, 114, held=held)
    o.pad("organ", 106, "A7", 57, 81, 5, 104, held=held)
    for name, midi in (("tuba", 33), ("basses", 33), ("organ_pedal", 45)):
        o.note(name, at(106), end - at(106), midi, 116, loose=0.0)
    for name, midi, quiet in (("timpani_roll", 45, 50), ("drums", 39, 25)):
        p = o.part(name)
        channel = ROLL if name == "drums" else 0
        p.ramp(at(105, 1), end - at(105, 1), 11, quiet, 127, channel=channel)
        o.note(name, at(105, 1), end - at(105, 1), midi, 116, loose=0.0, channel=channel)
    o.note("drums", end - 3.5, 3.55, 48, 122, loose=0.0, channel=3)

    # 107: D major
    text = "D | D/F# | G | A7 | Bb | C | D | D"
    tune = CH2_MAJOR + " | D5:3 | D5:3 | D5:3"
    o.play("violins", 107, tune, (122, 124), octave=1, bite=0.9)
    o.play("violins", 107, tune, 118, bite=0.8)
    o.play("trumpets", 107, tune, (118, 124))
    o.play("flute", 107, tune, 118, octave=1)
    o.play("oboe", 107, tune, 114)
    o.play("horns", 107, "F#4:3 | F#4:1.5 E4:0.5 D4:1 | D4:2 D4:1 | E4:2 G4:1 | F4:3 | G4:3 | F#4:3 | F#4:3", (118, 124))
    o.play("horns", 107, "A3:3 | A3:3 | B3:3 | C#4:3 | D4:3 | E4:3 | D4:3 | D4:3", (112, 120))
    o.pad("trombones", 107, text, 50, 66, 3, (116, 124))
    o.pad("violas", 107, text, 57, 74, 2, (112, 120))
    o.pad("cellos", 107, text, 45, 62, 2, (114, 120))
    o.bass("tuba", 107, text, 38, (116, 124))
    o.bass("basses", 107, text, 38, (118, 124))
    o.pad("organ", 107, text, 57, 81, 5, (106, 118))
    o.bass("organ_pedal", 107, text, 41, (112, 122))
    o.harp_arpeggio(107, "D | D | G | A7 | Bb | C | D", 50, 7, 110, step=0.25)
    o.hits("giant_drum", 107, 6, BIG_DRUMS, (124, 126), 36)
    o.hits("giant_drum", 108, 5, [(0.5, 0.75), (1.0, 0.85), (1.75, 0.75), (2.25, 0.8), (2.75, 0.85)], (104, 116), 38)
    o.hits("drums", 107, 6, [(0, 1.0)], 120, 36)
    o.hits("timpani", 107, 6, [(0, 1.0), (1.5, 0.8), (2.5, 0.9)], (120, 124), [38, 42, 43, 45, 46, 48])
    for bar, v in ((107, 125), (109, 108), (111, 118), (112, 118), (113, 125)):
        o.note("drums", at(bar), 7.0, 49, v, loose=0.0)
    for bar, midi in ((107, 74), (108, 69), (109, 67), (110, 69), (111, 70), (112, 72), (113, 74)):
        o.note("bells", at(bar), 8.0, midi, 108)
    o.note("drums", at(107), 9.0, 46, 100, loose=0.0)
    o.note("drums", at(113), 12.0, 46, 116, loose=0.0)
    o.cymbal_swell(113, velocity=118, size="median")
    for beat, v in ((0.0, 126), (0.75, 100), (1.5, 112)):
        o.note("giant_drum", at(113, beat), 1.5, 36, v, loose=0.0)
        o.note("timpani", at(113, beat), 3.0, 38, v, loose=0.0)
    o.note("drums", at(113), 3.0, 36, 124, loose=0.0)


def home(o):
    """115-125: the two instruments of the two menus, and the E flat that finally falls."""
    text = "D | G/D | A7sus | D | D | D/F# | G | A7 | D"
    for i, ((_, _, root, _), voices) in enumerate(zip(chords(text), voicings(chords(text), 54, 66, 3))):
        bar = 115 + i
        length = at(bar + 1) - at(bar)
        o.note("piano", at(bar), length + 0.6, nearest(root, 40), 70 - i)
        for beat, v in ((1, 52), (2, 46)):
            for k, midi in enumerate(voices):
                o.note("piano", at(bar, beat) + 0.06 * k, 2.4, midi, v, loose=0.014)
    o.play("piano", 115, "A4:2 C#5:1 | D5:2 B4:1 | A4:2 E4:1 | F#4:3", (88, 78), held=1.4)
    o.play("solo_violin", 119, "A4:2 B4:1 | A4:1.5 G4:0.5 F#4:1 | B4:2 A4:1 | G4:1 A4:1 C#5:1 | D5:3 ", (84, 72), swell=6, held=1.05)
    o.pad("violas", 119, "D | D/F# | G | A7 | D", 57, 69, 2, (40, 50))
    o.pad("cellos", 119, "D | D/F# | G | A7 | D", 45, 57, 1, (42, 50))
    o.bass("basses", 119, "D | D/F# | G | A7 | D", 38, (42, 48))
    for bar in (115, 117, 119, 121, 122):                   # the heart, slower, and then not
        o.note("giant_drum", at(bar), 1.2, 36, 52, loose=0.004)
        o.note("giant_drum", at(bar) + 0.34, 1.2, 36, 40, loose=0.004)
    # 124: Chapter 1's last chord, D major with an E flat on top... and D
    for k, midi in enumerate((38, 50, 57, 61, 66)):
        o.note("piano", at(124) + 0.10 * k, 7.0, midi, 60 - 2 * k)
    o.note("piano", at(124, 1), at(125) - at(124, 1) + 0.1, 75, 70)
    o.note("glockenspiel", at(124, 1), 3.0, 87, 40)
    last = at(125)
    o.note("piano", last, 9.0, 74, 68)
    o.note("glockenspiel", last + 0.02, 5.0, 86, 44)
    for k, midi in enumerate((38, 45, 50, 54, 57, 62, 66, 69, 74, 78, 81, 86)):
        o.note("harp", last + 0.25 + 0.13 * k, 6.0, midi, 60 - 1.5 * k)
    for name, midi, v in (("basses", 38, 50), ("cellos", 45, 50), ("cellos", 50, 50), ("violas", 57, 48), ("violas", 62, 46), ("violins", 66, 46),
                          ("violins", 74, 46), ("organ_soft", 38, 52)):
        o.note(name, last, 6.5, midi, v)
        p = o.part(name)
        for channel in (0, SOFT) if name in BOWED else (0,):
            p.ramp(last + 2.0, 5.0, 11, 127, 0, channel=channel)


def score(rng):
    o = Orchestra(rng)
    for part in (black, waltz, descent, battle, loss, light, apotheosis, door, home):
        part(o)
    return o


# ===========================================================================
# The hall and the mix

def hall(rng, seconds=3.4):
    """A large wooden hall's response, stereo: a few early reflections and a tail whose top dies first."""
    n = int(seconds * SR)
    t = np.arange(n) / SR
    out = np.zeros((n, 2))
    edges = [(40, 200, 2.9, 0.75), (200, 800, 2.7, 1.0), (800, 2500, 2.3, 0.9), (2500, 6000, 1.6, 0.6), (6000, 12000, 0.9, 0.3)]
    for c in range(2):
        for low, high, rt60, level in edges:
            noise = sosfilt(butter(2, [low, high], "band", fs=SR, output="sos"), rng.standard_normal(n))
            out[:, c] += level * noise / np.std(noise) * np.exp(-6.91 * t / rt60)
        out[:, c] *= 1.0 - np.exp(-np.maximum(t - 0.028, 0.0) / 0.035)       # it builds up after 28 ms
        for _ in range(9):
            i = int(rng.uniform(0.014, 0.085) * SR)
            out[i:i + 40, c] += rng.choice([-1, 1]) * rng.uniform(2.0, 5.0) * np.hanning(40)
    return out / np.sqrt(np.sum(out ** 2) / 2.0)


def place(x, name):
    """An instrument's render at its level and place on the stage, its rumble cut."""
    level, balance, pan, width, _, _ = STAGE[name]
    if name in LOW_CUT:
        x = sosfilt(butter(2, LOW_CUT[name], "high", fs=SR, output="sos"), x, axis=0)
    mid, side = (x[:, 0] + x[:, 1]) / 2.0, (x[:, 0] - x[:, 1]) / 2.0 * width
    angle = (pan * 0.75 + 1.0) * np.pi / 4.0
    gain = 10.0 ** ((level + balance) / 20.0) * np.sqrt(2.0)
    return np.stack([(mid + side) * np.cos(angle), (mid - side) * np.sin(angle)], axis=1).astype(np.float32) * np.float32(gain)


def compress(x, threshold_db, ratio, attack_s, release_s, block=441):
    """A slow bus compressor on the level of 10 ms blocks."""
    blocks = -(-len(x) // block)
    power = np.zeros(blocks * block)
    power[:len(x)] = (x ** 2).mean(axis=1)
    level = 10.0 * np.log10(power.reshape(blocks, block).mean(axis=1) + 1e-12)
    wanted = np.minimum(0.0, (threshold_db - level) * (1.0 - 1.0 / ratio))
    up, down = np.exp(-block / SR / release_s), np.exp(-block / SR / attack_s)
    gain, current = np.empty(blocks), 0.0
    for i, w in enumerate(wanted):
        k = down if w < current else up
        current = k * current + (1.0 - k) * w
        gain[i] = current
    curve = np.interp(np.arange(len(x)), (np.arange(blocks) + 0.5) * block, gain)
    return x * (10.0 ** (curve / 20.0))[:, None]


def limit(x, ceiling=0.89, block=64, release_s=0.18):
    """A look-ahead limiter: the gain is down before the peak comes."""
    blocks = -(-len(x) // block)
    peak = np.zeros(blocks * block)
    peak[:len(x)] = np.abs(x).max(axis=1)
    need = np.minimum(1.0, ceiling / (peak.reshape(blocks, block).max(axis=1) + 1e-12))
    ahead = 5
    padded = np.concatenate([need, np.ones(ahead)])
    need = np.min(np.stack([padded[i:i + blocks] for i in range(ahead + 1)]), axis=0)
    keep, gain, current = np.exp(-block / SR / release_s), np.empty(blocks), 1.0
    for i, w in enumerate(need):
        current = min(w, 1.0 - (1.0 - current) * keep)
        gain[i] = current
    gain = np.minimum(np.convolve(np.pad(gain, 2, mode="edge"), np.ones(5) / 5.0, mode="valid"), 1.0)
    return np.clip(x * np.interp(np.arange(len(x)), (np.arange(blocks) + 0.5) * block, gain)[:, None], -ceiling, ceiling)


LOUDNESS = 10.0 ** (2.2 / 20.0)        # into the bus: the loud parts just reach the compressor and the limiter
# The fader, (bar, dB): the quiet ends brought closer, the battle held back and the apotheosis let out in steps, so that the end is the top
RIDE = [(0, 4.5), (10, 0.5), (22, -0.5), (38, -2.2), (54, 1.5), (62, 0.5), (70, -1.5), (82, -2.0), (90, -1.2), (98, 0.0), (107, 1.2), (115, 4.5)]


def ride(x):
    """The fader's moves, one second long, each done by the time its bar starts."""
    seconds, levels = [0.0], [RIDE[0][1]]
    for bar, level in RIDE[1:]:
        seconds += [at(bar) - 1.0, at(bar) - 0.05]
        levels += [levels[-1], level]
    return x * (10.0 ** (np.interp(np.arange(len(x)) / SR, seconds, levels) / 20.0))[:, None]


def mix(o, length, stem=None):
    """Every instrument rendered by FluidSynth (a few at once) and added to the stage and to the hall's send."""
    dry, send = np.zeros((length, 2), np.float32), np.zeros((length, 2), np.float32)
    lock = threading.Lock()

    def one(name):
        x = place(o.parts[name].render(tail_s=6.0), name)[:length]
        if stem:
            stem(name, x)
        with lock:
            dry[:len(x)] += x
            send[:len(x)] += x * np.float32(STAGE[name][4])

    with ThreadPoolExecutor(6) as pool:
        list(pool.map(one, sorted(o.parts)))
    return dry, send


def render(rng, stem=None):
    """The whole piece, stereo float, peak 0.89."""
    o = score(rng)
    length = int((at(125) + 11.0) * SR)
    dry, send = mix(o, length, stem)
    response = hall(rng)
    wet = np.stack([fftconvolve(send[:, c], response[:, c])[:length] for c in range(2)], axis=1)
    x = dry.astype(np.float64) + 0.62 * wet
    x = sosfilt(butter(2, 28.0, "high", fs=SR, output="sos"), ride(x), axis=0) * LOUDNESS
    x += 0.8 * sosfilt(butter(1, 5000.0, "high", fs=SR, output="sos"), x, axis=0)      # a little air
    x = limit(compress(x, -15.0, 2.2, 0.06, 0.45))
    fade = int(4.5 * SR)
    x[-fade:] *= (np.cos(np.linspace(0.0, np.pi / 2.0, fade)) ** 2)[:, None]
    x[:int(0.02 * SR)] *= np.linspace(0.0, 1.0, int(0.02 * SR))[:, None]
    return x


if __name__ == "__main__":
    for part, second in BARS_AT.items():
        print(f"{int(second // 60)}:{second % 60:05.2f}  {part} (bar {FIRST_BAR[part]})")
    print(f"{int(at(125) // 60)}:{at(125) % 60:05.2f}  the last chord")
