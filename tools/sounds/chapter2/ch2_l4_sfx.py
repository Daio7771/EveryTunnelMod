"""
Chapter 2, Level 4: its effects and odd noises, built from real recordings (CC0 and public domain, tools/sounds/common/cc0/SOURCES.md).

The code only cuts them, pitches them by playing them faster or slower, stacks them and puts them in a room; nothing here is synthesized. The chainsaw's idle and
full throttle are loops cut from a steady stretch of a real saw, so the engine holds one note for as long as it runs (the game loops the file itself,
`client.Ch2L4SawSound`).
"""

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('sounds')

from fractions import Fraction  # noqa: E402

import numpy as np  # noqa: E402
from scipy.signal import resample_poly  # noqa: E402

import audio_io  # noqa: E402
import physical as ph  # noqa: E402
from dsp import SR, drive, fade, highpass, lowpass, samples, smooth_random  # noqa: E402

CC0 = _Path(__file__).resolve().parents[1] / "common" / "cc0"


# --- helpers --------------------------------------------------------------------------------------

def real(name, start=0.0, length=None, speed=1.0):
    """A recording as mono at the mod's rate, peak 1. [start] and [length] cut it (seconds of the recording); [speed] below 1 slows it and lowers it."""
    x, sr = audio_io.read(CC0 / name)
    x = np.asarray(x.mean(axis=1) if x.ndim > 1 else x, dtype=float)
    x = x[int(start * sr): None if length is None else int((start + length) * sr)]
    ratio = Fraction(SR, int(round(sr * speed))).limit_denominator(2000)
    if ratio != 1:
        x = resample_poly(x, ratio.numerator, ratio.denominator)
    return x / (np.max(np.abs(x)) + 1e-9)


def soft(x, into=0.008, out=0.06):
    """[x] without clicks at its cut ends."""
    return fade(x, into, out)


def lay(seconds, *layers):
    """The [layers] (signal, at seconds, gain) on one track [seconds] long."""
    y = np.zeros(samples(seconds))
    for signal, at, gain in layers:
        i = samples(at)
        m = min(len(signal), len(y) - i)
        if m > 0:
            y[i:i + m] += gain * signal[:m]
    return y


def norm(x):
    return x / (np.max(np.abs(x)) + 1e-9)


def finish(y, rng, push=1.0, size=0.0, tail=0.0, wet=0.0, dark=4000.0, out=0.12):
    """Loudness pushed by [push] (a soft clip), a room if [wet] says, and a clean end."""
    y = norm(y)
    if push > 1.0:
        y = norm(drive(y, push))
    if wet > 0.0:
        y = ph.room(y, rng, size=size, tail=tail, wet=wet, dark=dark)
    return fade(norm(y), 0.002, out)


def steady_loop(x, start, length, cross, level=0.7):
    """A loop cut from a steady stretch of [x]: its length is nudged (a few ms) so the crossfade meets in phase, and its loudness is evened out by [level]."""
    f, s0, size = samples(cross), samples(start), samples(length)
    head = x[s0:s0 + f]
    reach = samples(0.012)
    scores = []
    for d in range(-reach, reach, 4):
        other = x[s0 + size + d:s0 + size + d + f]
        scores.append((float(np.dot(head, other)) / (np.linalg.norm(other) + 1e-9), d))
    size += max(scores)[1]
    segment = x[s0:s0 + size + f].copy()
    w = samples(0.06)
    loudness = np.sqrt(np.convolve(segment ** 2, np.ones(w) / w, mode="same")) + 1e-6
    segment *= (np.median(loudness) / loudness) ** level
    out = segment[:size].copy()
    ramp = np.linspace(0.0, 1.0, f)
    out[:f] = segment[:f] * ramp + segment[size:size + f] * (1.0 - ramp)
    return out


# --- the chainsaw ---------------------------------------------------------------------------------

def _rev_loop():
    """Full throttle: a stretch of the real saw held at about 210 Hz."""
    return norm(steady_loop(real("chainsaw_rev.ogg"), 41.62, 1.15, 0.14))


def saw_rev(rng, variant):
    """The saw at full throttle (a seamless loop, one note for as long as he hunts)."""
    loop = _rev_loop()
    y = norm(highpass(np.tile(loop, 3), 70.0, order=2))[len(loop):2 * len(loop)]
    return norm(drive(norm(y), 1.7))


def saw_idle(rng, variant):
    """The saw ticking over (a seamless loop): the real saw's idle, with its own full throttle slowed to a third underneath so the two-stroke is heard."""
    idle = norm(steady_loop(real("chainsaw_idle.ogg"), 4.0, 3.6, 0.3, level=0.4))
    loop = _rev_loop()
    ratio = Fraction(3, 1)
    chug = resample_poly(np.tile(loop, 4), ratio.numerator, ratio.denominator)
    start = len(loop) * 3
    chug = chug[start:start + len(idle)]
    chug = steady_loop(np.concatenate([chug, chug, chug]), len(chug) / SR - 0.001, len(chug) / SR, 0.05, level=0.0)
    chug = np.resize(chug, len(idle))
    ramp = np.linspace(0.0, 1.0, samples(0.02))
    chug[:len(ramp)] *= ramp
    chug[-len(ramp):] *= ramp[::-1]
    putter = 0.75 + 0.25 * smooth_random(len(idle), 11.0, rng, periodic=True)
    return norm(drive(norm(0.8 * idle + 0.7 * norm(chug) * putter), 1.4))


def saw_start(rng, variant):
    """The saw started off-screen (3.8 s): two pulls of the cord, the engine coughing into life and screaming up."""
    pull = soft(real("chainsaw_idle.ogg", 0.62, 0.62), 0.01, 0.1)
    again = soft(real("chainsaw_idle.ogg", 0.62, 0.62, speed=1.12), 0.01, 0.1)
    catch = soft(real("chainsaw_rev.ogg", 34.9, 1.55), 0.04, 0.15)
    up = soft(real("chainsaw_rev.ogg", 38.6, 1.5), 0.2, 0.25)
    y = lay(3.8, (pull, 0.0, 0.55), (again, 0.62, 0.75), (catch, 1.2, 0.85), (up, 2.3, 1.0))
    return finish(y, rng, push=1.5, size=0.7, tail=0.5, wet=0.14, out=0.2)


# --- the director's arrival and his fight ---------------------------------------------------------

def chain_rattle(rng, variant):
    """The crane's chain paying out (1.9 s): a real chain winch."""
    winch = soft(real("chain_winch.wav", 0.2, 2.0, speed=1.05), 0.03, 0.15)
    y = highpass(lay(1.9, (winch, 0.0, 1.0), (soft(real("metal_sheet_01.ogg", speed=1.5)), 1.55, 0.25)), 120.0, order=2)
    return finish(y, rng, push=1.8, size=0.8, tail=0.5, wet=0.15)


def container_hit(rng, variant):
    """A container landing (2.8 s): a slowed steel slam and a boulder's weight, the metal and rubble settling after."""
    y = lay(2.8,
            (soft(real("metal_slam_01.ogg", speed=0.38)), 0.0, 1.0),
            (soft(real("boulder_drop_0.ogg", speed=0.55)), 0.0, 0.9),
            (soft(real("metal_crash_falling.ogg", speed=0.6)), 0.08, 0.65),
            (soft(lowpass(real("cave_in.ogg", 0.0, 1.8), 1800.0, order=2), 0.01, 0.6), 0.05, 0.55),
            (soft(real("metal_pipe_drop.mp3", speed=0.45)), 0.14, 0.3))
    return finish(y, rng, push=1.8, size=1.0, tail=1.0, wet=0.3, dark=3000.0, out=0.5)


def door_knock(rng, variant):
    """Three blows on the dock's side door from outside (1.6 s): fist on sheet steel, the third heavier."""
    thud = soft(real("thud_2.wav"))
    y = lay(1.6,
            (soft(real("metal_sheet_01.ogg", speed=0.7)), 0.0, 0.8), (thud, 0.0, 0.7),
            (soft(real("metal_sheet_03.ogg", speed=0.7)), 0.44, 0.85), (thud, 0.44, 0.7),
            (soft(real("metal_slam_01.ogg", speed=0.75)), 0.92, 1.0), (thud, 0.92, 0.9))
    return finish(y, rng, push=1.4, size=0.8, tail=0.5, wet=0.22, dark=3000.0)


def door_burst(rng, variant):
    """The side door bursting open (2.2 s): the lock and the frame breaking, the steel slamming round and ringing."""
    y = lay(2.2,
            (soft(real("wood_breaking_01.ogg", speed=0.75)), 0.0, 0.8),
            (soft(real("metal_slam_01.ogg", speed=0.62)), 0.02, 1.0),
            (soft(real("metal_sheet_06.ogg", speed=0.5)), 0.08, 0.7),
            (soft(real("iron_door_0.ogg"), 0.005, 0.2), 0.1, 0.5),
            (soft(real("metal_crash_falling.ogg", speed=0.8)), 0.36, 0.55))
    return finish(y, rng, push=1.8, size=0.9, tail=0.8, wet=0.25, out=0.35)


def screamer(rng, variant):
    """He bursts back in (1.5 s): steel, glass and wood breaking at once under a real scream."""
    scream = soft(real("scream_horror.mp3", 2.0, 1.35, speed=0.9), 0.02, 0.25)
    y = lay(1.55,
            (soft(real("metal_slam_01.ogg", speed=0.7)), 0.0, 1.0),
            (soft(real("thud_2.wav", speed=0.6)), 0.0, 0.8),
            (soft(real("wood_breaking_01.ogg")), 0.0, 0.7),
            (soft(real("glass_breaking.wav"), 0.001, 0.3), 0.02, 0.6),
            (scream, 0.04, 0.95))
    return finish(y, rng, push=2.0, size=0.6, tail=0.4, wet=0.15, out=0.25)


# --- Pale Man 14 and the shotgun ------------------------------------------------------------------

def boss_roar(rng, variant):
    """Pale Man 14's roar (3.6 s): real roars stacked, one slowed far down for the size of him."""
    y = lay(3.6,
            (soft(real("creature_troll.ogg", speed=0.5), 0.02, 0.2), 0.0, 0.7),
            (soft(real("monster_roar.wav", 0.15, 3.0, speed=0.85), 0.04, 0.5), 0.1, 1.0),
            (soft(real("monster_roar.wav", 0.15, 2.3, speed=0.62), 0.05, 0.6), 0.16, 0.6),
            (soft(real("creature_roar.ogg", speed=0.6), 0.01, 0.2), 0.4, 0.55))
    return finish(y, rng, push=3.2, size=1.0, tail=0.9, wet=0.22, dark=3500.0, out=0.6)


def boss_gem(rng, variant):
    """A shot in the gem on his back (1.2 s): real crystal struck and cracking."""
    y = lay(1.2,
            (soft(real("glass_hit.ogg")), 0.0, 1.0),
            (soft(real("glass_hit.ogg", speed=1.35)), 0.035, 0.6),
            (soft(real("glass_breaking.wav", 0.0, 0.8), 0.001, 0.3), 0.05, 0.6),
            (soft(real("thud_3.wav", speed=0.8)), 0.0, 0.5))
    return finish(y, rng, push=1.3, size=0.6, tail=0.4, wet=0.18, dark=8000.0, out=0.3)


def shotgun(rng, variant):
    """The studio's shotgun (1.8 s): a real blast, the same slowed under it for the chest and the room's answer."""
    y = lay(1.8,
            (real("shotgun_blast.wav"), 0.0, 1.0),
            (soft(lowpass(real("shotgun_blast.wav", speed=0.55), 1200.0, order=2)), 0.004, 0.9),
            (soft(lowpass(real("boulder_drop_0.ogg", speed=0.7), 320.0, order=2)), 0.0, 0.8))
    return finish(y, rng, push=2.6, size=1.0, tail=0.9, wet=0.28, dark=4500.0, out=0.45)


# --- odd noises -----------------------------------------------------------------------------------

def house_creak(rng, variant):
    """A board or a joist giving somewhere in the house (mono, three of them): real wood creaking."""
    start, length, speed = ((0.40, 1.35, 0.9), (1.75, 1.45, 0.8), (4.25, 1.15, 0.85))[variant % 3]
    creak = soft(real("tree_creak.flac", start, length, speed=speed), 0.05, 0.3)
    crack = soft(real("wood_cracking_01.ogg" if variant % 2 == 0 else "wood_cracking_03.ogg", speed=0.8))
    y = lay(len(creak) / SR + 0.3, (creak, 0.0, 1.0), (crack, len(creak) / SR * 0.55, 0.25))
    return finish(y, rng, size=0.4, tail=0.3, wet=0.2, dark=3500.0, out=0.25)


def news_page(rng, variant):
    """A newspaper put down on a table (1.1 s): the sheet sliding in, a crumple and the soft slap of it."""
    slide = highpass(real("paper_map_use.wav", 0.1, 0.8), 700.0, order=2)
    slap = lowpass(real("thud_2.wav", speed=1.5), 900.0, order=2)
    y = lay(1.1, (soft(slide, 0.1, 0.2), 0.0, 0.7), (soft(slap, 0.004, 0.15), 0.34, 0.55))
    return finish(y, rng, size=0.5, tail=0.3, wet=0.08, out=0.2)


def news_room(rng, variant):
    """The quiet room the newspapers are read in (44 s): a clock ticking somewhere, a low hum of the lamp and hardly anything else."""
    seconds = 44.0
    air = lowpass(smooth_random(samples(seconds), 900.0, rng), 500.0, order=2)
    hum = sum(np.sin(2.0 * np.pi * f * np.arange(samples(seconds)) / SR) * g for f, g in ((100.0, 1.0), (200.0, 0.35), (300.0, 0.15)))
    y = 0.16 * air / (np.max(np.abs(air)) + 1e-9) + 0.035 * hum
    click = soft(highpass(real("metal_sheet_01.ogg", 0.0, 0.05, speed=2.6), 1800.0, order=2), 0.001, 0.03)
    for second in range(1, int(seconds) - 1):
        at = samples(second)
        y[at: at + len(click)] += click * (0.55 if second % 2 else 0.4)
    return fade(norm(y), 1.5, 4.0)


def exit_birds(rng, variant):
    """The dawn outside the complex (36 s, played once under the ending's first scene): real birds, the take folded onto itself to be long enough."""
    birds = highpass(real("birds-isaiah658.ogg"), 300.0, order=2)
    cross = samples(3.0)
    head, tail = birds[:cross].copy(), birds[-cross:].copy()
    mix = np.linspace(0.0, 1.0, cross)
    joined = np.concatenate([birds[:-cross], tail * (1.0 - mix) + head * mix, birds[cross:]])
    return fade(norm(joined[:samples(36.0)]), 2.0, 3.0)


def exit_shutter(rng, variant):
    """The garage's rolling shutter going up (4.2 s): a chain winch hauling it, the steel slats knocking, the stop at the top."""
    winch = soft(real("chain_winch.wav", 0.2, 3.4, speed=0.8), 0.05, 0.25)
    rumble = soft(lowpass(real("rumble_fx.wav", 1.0, 3.6, speed=1.3), 500.0, order=2), 0.2, 0.4)
    slats = [(soft(real("metal_sheet_0%d.ogg" % n, speed=speed)), at, gain)
             for n, speed, at, gain in ((3, 0.9, 0.05, 0.5), (1, 1.2, 0.8, 0.2), (6, 1.0, 1.7, 0.2), (1, 1.1, 2.6, 0.18))]
    y = lay(4.2, (winch, 0.0, 0.8), (rumble, 0.0, 0.7), *slats, (soft(real("iron_door_0.ogg", speed=0.7)), 3.45, 0.8))
    return finish(y, rng, push=1.5, size=0.8, tail=0.6, wet=0.18, out=0.3)


def exit_car_door(rng, variant):
    """A car door shut (0.7 s): the thud of it, the latch and a little of the sheet."""
    y = lay(0.7,
            (soft(real("thud_2.wav", speed=0.9)), 0.0, 1.0),
            (soft(real("metal_slam_01.ogg", speed=1.3)), 0.005, 0.35),
            (soft(real("iron_door_0.ogg", 0.0, 0.25, speed=1.6)), 0.02, 0.25))
    return finish(lowpass(y, 3500.0, order=2), rng, push=1.3, out=0.1)


def exit_car_start(rng, variant):
    """The patrol car's engine catching (1.8 s): a real starter and engine."""
    return finish(soft(real("generic_car_startengine.wav"), 0.01, 0.2), rng, out=0.2)


def exit_car_leave(rng, variant):
    """The patrol car pulling away down the road (7.5 s): a real car going off."""
    return finish(soft(real("car1.wav", 5.0, 7.5), 0.5, 3.0), rng, out=1.5)


def far_metal(rng, variant):
    """Something of steel struck far across the dock (mono, three of them): a real blow, most of its top lost on the way."""
    if variant % 3 == 0:
        layers = ((soft(real("metal_crash_falling.ogg", speed=0.55)), 0.0, 1.0),)
    elif variant % 3 == 1:
        layers = ((soft(real("metal_pipe_drop.mp3", speed=0.6)), 0.0, 1.0),)
    else:
        layers = ((soft(real("metal_sheet_06.ogg", speed=0.45)), 0.0, 1.0), (soft(real("metal_slam_01.ogg", speed=0.5)), 0.55, 0.6))
    y = lowpass(lay(3.4, *layers), 2200.0, order=2)
    return finish(y, rng, size=1.0, tail=1.3, wet=0.55, dark=1800.0, out=0.7)


def origins_bed(rng, variant):
    """Under Masterface's broadcast (14.4 s), timed to `Ch2L4OriginsScript`: a clock and a hum in the black, the switch (2 s), the bulb's buzz and his
    breathing behind the mask, a paper stirring, a chess piece set down as his mask tilts (7 s), a low note that grows and is cut with the picture
    (8.8 s), and after a breath of silence one deep blow for the title (9 s), left to ring while the title stands."""
    seconds = 14.4
    t = np.arange(samples(seconds)) / SR
    hum = sum(np.sin(2.0 * np.pi * f * t) * g for f, g in ((50.0, 1.0), (100.0, 0.6), (150.0, 0.2)))
    hum *= np.where((t >= 2.0) & (t < 8.8), 0.03, 0.0) + np.where(t < 2.0, 0.014, 0.0)
    hiss = lowpass(highpass(rng.standard_normal(len(t)), 900.0, order=2), 6000.0, order=2)
    y = hum + 0.006 * norm(hiss)
    tick = soft(highpass(real("metal_sheet_01.ogg", 0.0, 0.05, speed=2.6), 1800.0, order=2), 0.001, 0.03)
    for second in range(9):
        y += lay(seconds, (tick, second + 0.25, 0.11 if second % 2 else 0.08))
    switch = soft(highpass(real("wood_hit_02.ogg", 0.0, 0.06, speed=2.4), 500.0, order=2), 0.001, 0.02)
    y += lay(seconds, (switch, 2.0, 0.5), (tick, 2.03, 0.3))
    buzz = highpass(real("electric_buzz.ogg"), 200.0, order=2)
    buzz = soft(lay(6.8, *((soft(buzz, 0.1, 0.1), 0.8 * i, 1.0) for i in range(9))), 0.02, 0.02)
    y += lay(seconds, (buzz, 2.0, 0.035))
    breath = soft(lowpass(real("breathing_creepy.wav", 0.4, 4.0, speed=0.92), 850.0, order=3), 0.4, 0.8)
    y += lay(seconds, (breath, 2.9, 0.2))
    rustle = soft(real("paper_map_use.wav", 0.2, 0.6, speed=0.8), 0.08, 0.2)
    y += lay(seconds, (rustle, 4.9, 0.09))
    piece = soft(real("wood_hit_01.ogg", 0.0, 0.14, speed=1.9), 0.001, 0.07)
    y += lay(seconds, (piece, 7.0, 0.42), (piece, 7.11, 0.12))
    grow = np.clip((t - 6.0) / 2.8, 0.0, 1.0) ** 2 * (t < 8.8)
    note = np.sin(2.0 * np.pi * 46.2 * t) + 0.4 * np.sin(2.0 * np.pi * 92.4 * t + 0.6) + 0.15 * np.sin(2.0 * np.pi * 138.9 * t)
    y += 0.2 * grow * note
    blow = lowpass(real("thud_3.wav", speed=0.45), 420.0, order=3)
    iron = lowpass(real("metal_slam_01.ogg", speed=0.5), 700.0, order=2)
    n = samples(5.0)
    deep = np.sin(2.0 * np.pi * np.cumsum(38.0 + 30.0 * np.exp(-np.arange(n) / SR / 0.08)) / SR) * np.exp(-np.arange(n) / SR / 1.3)
    y += lay(seconds, (soft(blow, 0.002, 0.2), 9.0, 0.8), (soft(iron, 0.002, 0.6), 9.0, 0.35), (soft(deep, 0.003, 0.3), 9.0, 0.75))
    return fade(norm(y), 0.05, 0.25)
