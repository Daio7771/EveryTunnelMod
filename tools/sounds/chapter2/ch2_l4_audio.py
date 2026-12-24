"""
Chapter 2, Level 4: its ambiences (one for each part of the level), the two odd noises they drop around the player, and its music (the run to the cabin, Pale Man 14's
fight and its rage, the portraits' trap). Made here from synthesis and real recordings, with no generator services.

Every loop is built circularly, so it has no seam: each tone has a whole number of cycles in the loop, the noise is made and filtered in the frequency domain, the reverb is
a circular convolution and whatever is struck near the end rings on over the beginning. The breathing and the blows of the drums are real recordings
(`ch2_l4_sfx.real`); the level's effects and odd noises are in `ch2_l4_sfx.py`.
"""

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('sounds')

import numpy as np  # noqa: E402

import ch2_l4_sfx as sfx  # noqa: E402
from dsp import SR, drive, fade, loop_frequency, samples, shaped_noise, smooth_random  # noqa: E402

TAU = 2.0 * np.pi


# --- circular helpers -----------------------------------------------------------------------------

def _filt(x, lo=None, hi=None, order=2):
    """[x] through a gentle band filter that wraps round: Butterworth magnitudes laid on the loop's own spectrum."""
    f = np.fft.rfftfreq(len(x), 1.0 / SR)
    gain = np.ones_like(f)
    if lo is not None:
        gain *= 1.0 / np.sqrt(1.0 + (lo / np.maximum(f, 1e-6)) ** (2 * order))
    if hi is not None:
        gain *= 1.0 / np.sqrt(1.0 + (f / hi) ** (2 * order))
    return np.fft.irfft(np.fft.rfft(x) * gain, len(x))


def _room(x, rng, seconds, wet, dark=3000.0):
    """[x] in a room whose tail runs round the loop."""
    m = min(samples(seconds), len(x))
    t = np.arange(m) / SR
    impulse = np.zeros(len(x))
    impulse[:m] = rng.standard_normal(m) * np.exp(-t / (seconds / 5.0)) * np.minimum(1.0, t / 0.012)
    impulse = _filt(impulse, 120.0, dark)
    impulse /= np.sqrt(np.sum(impulse ** 2)) + 1e-12
    return x + wet * np.fft.irfft(np.fft.rfft(x) * np.fft.rfft(impulse), len(x))


def _place(buffer, sound, at, gain=1.0):
    """Adds [sound] at [at] seconds, its end running on over the loop's start."""
    start = samples(at) % len(buffer)
    index = (start + np.arange(len(sound))) % len(buffer)
    np.add.at(buffer, index, gain * sound)


def _stereo(left, right):
    y = np.stack([left, right], axis=1)
    return y / (np.max(np.abs(y)) + 1e-12)


def _wide(mono, rng, seconds, wet, dark=3000.0):
    """A mono loop spread in stereo by two rooms of its own."""
    return _stereo(_room(mono, rng, seconds, wet, dark), _room(mono, rng, seconds, wet, dark))


# --- struck and sung things -----------------------------------------------------------------------

def _boom(f0=95.0, f1=42.0, tau=0.14, length=0.6, punch=1.6):
    """A drum or a heart: a low tone falling in pitch."""
    t = np.arange(samples(length)) / SR
    f = f1 + (f0 - f1) * np.exp(-t / 0.035)
    y = np.sin(TAU * np.cumsum(f) / SR) * np.exp(-t / tau) * np.minimum(1.0, t / 0.003)
    return drive(y, punch)


def _metal(rng, f0, decay=0.6, length=1.4, strike=0.5):
    """A blow on steel: partials that are not harmonics, each dying at its own pace, over the blow's own click."""
    t = np.arange(samples(length)) / SR
    y = np.zeros(len(t))
    for ratio, level in zip((1.0, 1.47, 2.32, 2.89, 3.91, 5.13, 6.77), (1.0, 0.7, 0.6, 0.45, 0.3, 0.2, 0.14)):
        f = f0 * ratio * (1.0 + rng.uniform(-0.01, 0.01))
        y += level * np.sin(TAU * f * t + rng.uniform(0, TAU)) * np.exp(-t / (decay / ratio ** 0.55))
    y += strike * rng.standard_normal(len(t)) * np.exp(-t / 0.006)
    return fade(y / (np.max(np.abs(y)) + 1e-12), 0.001, 0.15)


def _tick(rng, f, length=0.06):
    t = np.arange(samples(length)) / SR
    y = np.sin(TAU * f * t) * np.exp(-t / 0.008) + 0.6 * rng.standard_normal(len(t)) * np.exp(-t / 0.0015)
    return y / np.max(np.abs(y))


def _saw(phase, top, f):
    """A sawtooth from its partials, none above [top] Hz (no aliasing)."""
    y = np.zeros(len(phase))
    for k in range(1, max(2, int(top / f)) + 1):
        y += np.sin(k * phase) / k
    return y


def _strings(n, rng, freq, players=5, spread=0.006, vibrato=0.004, top=3500.0):
    """A section holding one note: [players] sawtooths a little apart in pitch, each with its own vibrato; all of it fits the loop."""
    seconds = n / SR
    t = np.arange(n) / SR
    y = np.zeros(n)
    for i in range(players):
        f = loop_frequency(freq * (1.0 + spread * (i - (players - 1) / 2) / max(1, players - 1) * 2), seconds)
        rate = loop_frequency(rng.uniform(4.6, 6.2), seconds)
        depth = vibrato * f / rate
        phase = TAU * f * t + depth * np.sin(TAU * rate * t + rng.uniform(0, TAU)) + rng.uniform(0, TAU)
        y += _saw(phase, top, f)
    return y / players


# --- ambiences ------------------------------------------------------------------------------------

def ambient_dock(rng, variant):
    """The Loading Dock (16 s loop): wind pushing through a big steel hall in slow gusts, a thin whistle at some gap and a low rumble under it."""
    n = samples(16.0)
    sides = []
    for _ in range(2):
        gust = 0.55 + 0.45 * smooth_random(n, 0.3, rng, periodic=True)
        wind = shaped_noise(n, rng, exponent=1.0, lo=90.0, hi=1100.0) * gust
        whistle = shaped_noise(n, rng, exponent=0.0, lo=610.0, hi=660.0) * np.clip(smooth_random(n, 0.4, rng, periodic=True), 0.0, 1.0) ** 2
        rumble = shaped_noise(n, rng, exponent=1.5, lo=28.0, hi=110.0) * (0.7 + 0.3 * smooth_random(n, 0.2, rng, periodic=True))
        sides.append(wind / np.std(wind) + 0.22 * whistle / np.std(whistle) + 0.6 * rumble / np.std(rumble))
    return _stereo(_room(sides[0], rng, 2.6, 0.5, 2000.0), _room(sides[1], rng, 2.6, 0.5, 2000.0))


def ambient_offices(rng, variant):
    """The offices (16 s loop): the fluorescent tubes' buzz and a wall clock ticking the seconds, tick and tock."""
    seconds = 16.0
    n = samples(seconds)
    t = np.arange(n) / SR
    hum = np.zeros(n)
    for freq, level in ((100.0, 1.0), (200.0, 0.4), (300.0, 0.28), (400.0, 0.12), (1200.0, 0.03)):
        hum += level * np.sin(TAU * loop_frequency(freq, seconds) * t + rng.uniform(0, TAU))
    hum *= 0.9 + 0.1 * smooth_random(n, 3.0, rng, periodic=True)
    sizzle = shaped_noise(n, rng, exponent=0.0, lo=3500.0, hi=9000.0)
    bed = 0.16 * hum + 0.012 * sizzle / np.std(sizzle)
    clock = np.zeros(n)
    for second in range(int(seconds)):
        _place(clock, _tick(rng, 2500.0 if second % 2 == 0 else 1900.0), second + 0.02, 0.5 if second % 2 == 0 else 0.36)
    clock = _room(clock, rng, 0.7, 0.35, 5000.0)
    return _stereo(_room(bed, rng, 0.5, 0.2) + 0.85 * clock, _room(bed, rng, 0.5, 0.2) + clock)


def ambient_house(rng, variant):
    """Rowan's house (16 s loop): almost silence, the dead air of closed rooms; its creaks are loose sounds (`house_creak`)."""
    n = samples(16.0)
    sides = []
    for _ in range(2):
        air = shaped_noise(n, rng, exponent=2.0, lo=30.0, hi=260.0)
        breeze = shaped_noise(n, rng, exponent=0.5, lo=400.0, hi=2500.0)
        swell = 0.75 + 0.25 * smooth_random(n, 0.2, rng, periodic=True)
        sides.append((air / np.std(air) + 0.09 * breeze / np.std(breeze)) * swell)
    return _stereo(sides[0], sides[1])


def _breaths(name, speed):
    """The single breaths of a recording: the stretches that rise above its quiet, each with clean ends."""
    x = sfx.real(name, speed=speed)
    w = samples(0.06)
    loud = np.sqrt(np.convolve(x ** 2, np.ones(w) / w, mode="same"))
    on = loud > 0.2 * np.percentile(loud, 96)
    edges = np.flatnonzero(np.diff(np.concatenate([[0], on.astype(np.int8), [0]])))
    runs = []
    for a, b in zip(edges[::2], edges[1::2]):
        if runs and a - runs[-1][1] < samples(0.12):
            runs[-1][1] = b
        else:
            runs.append([a, b])
    pad = samples(0.09)
    found = [x[max(0, a - pad):b + pad] for a, b in runs if samples(0.3) <= b - a <= samples(3.0)]
    return [sfx.soft(f / (np.max(np.abs(f)) + 1e-9), 0.09, 0.2) for f in found]


def ambient_survivors(rng, variant):
    """The survivors' rows (16 s loop): three people breathing, real breaths with silence between them, each at its own pace and place. No bed under
    them: with one it was heard as wind."""
    seconds = 16.0
    n = samples(seconds)
    left, right = np.zeros(n), np.zeros(n)
    people = (
        ("breathing_heavy_exhausted.wav", 0.82, 4, 0.22, 1.0, 0.3),
        ("breathing_creepy.wav", 0.95, 3, 0.8, 0.85, 2.1),
        ("breathing_creepy.wav", 1.12, 3, 0.5, 0.45, 4.0),
    )
    for name, speed, count, pan, level, offset in people:
        breaths = _breaths(name, speed)
        period = seconds / count
        first = int(rng.integers(len(breaths)))
        for i in range(count):
            breath = breaths[(first + i) % len(breaths)][:samples(period * 0.7)]
            breath = sfx.soft(breath, 0.05, 0.2)
            at = offset + i * period + rng.uniform(-0.2, 0.2)
            _place(left, breath, at, level * (1.0 - pan))
            _place(right, breath, at, level * pan)
    return _stereo(_room(left, rng, 0.9, 0.14, 4000.0), _room(right, rng, 0.9, 0.14, 4000.0))


def ambient_studio(rng, variant):
    """The studio (16 s loop): one deep unmoving drone, low saws a hair apart that beat against each other, swelling twice a loop."""
    seconds = 16.0
    n = samples(seconds)
    t = np.arange(n) / SR
    sides = []
    for _ in range(2):
        y = np.zeros(n)
        for freq, level in ((36.7, 1.0), (36.95, 0.9), (55.0, 0.6), (73.4, 0.35), (110.2, 0.18), (155.6, 0.08)):
            f = loop_frequency(freq * (1.0 + rng.uniform(-0.002, 0.002)), seconds)
            y += level * _saw(TAU * f * t + rng.uniform(0, TAU), 700.0, f)
        y *= 0.75 + 0.25 * np.sin(TAU * loop_frequency(0.125, seconds) * t + rng.uniform(0, TAU))
        sides.append(_filt(y, 28.0, 420.0))
    return _stereo(_room(sides[0], rng, 3.0, 0.35, 900.0), _room(sides[1], rng, 3.0, 0.35, 900.0))


# --- music: the run to the cabin ------------------------------------------------------------------

def run_a(rng, variant):
    """The run, version A (heart and drone): a heart at 138 a minute, a bass that pushes on every half beat and a high cluster that trembles."""
    bpm, beats = 138.0, 32
    beat = 60.0 / bpm
    seconds = beats * beat
    n = samples(seconds)
    t = np.arange(n) / SR
    heart, bass = np.zeros(n), np.zeros(n)
    for i in range(beats):
        _place(heart, _boom(90.0, 44.0, 0.11, 0.4), i * beat, 1.0)
        _place(heart, _boom(80.0, 40.0, 0.08, 0.3), i * beat + 0.34 * beat, 0.6)
        for half in range(2):
            freq = 73.4 if i % 8 < 6 else 77.8
            tt = np.arange(samples(beat * 0.45)) / SR
            note = _saw(TAU * freq * tt, 900.0, freq) * np.exp(-tt / 0.09) * np.minimum(1.0, tt / 0.006)
            _place(bass, note, (i + 0.5 * half) * beat, 0.9 if half == 0 else 0.55)
    high = _strings(n, rng, 587.3, 4, 0.01) + _strings(n, rng, 622.3, 4, 0.01)
    high *= (0.6 + 0.4 * np.sin(TAU * loop_frequency(9.2, seconds) * t)) * (0.55 + 0.45 * np.sin(TAU * t / seconds - np.pi / 2))
    mix = 1.0 * heart + 0.42 * _filt(bass, 40.0, 600.0) + 0.22 * _filt(high, 300.0, 3000.0)
    return _wide(mix, rng, 1.2, 0.2)


# --- music: Pale Man 14 ---------------------------------------------------------------------------

def _war_kit(rng):
    """The war drums of the fight: each a synthesized weight with a real recording's blow on it."""
    big = sfx.lay(0.9, (_boom(100.0, 38.0, 0.28, 0.9, 3.0), 0.0, 1.0), (sfx.soft(sfx.real("thud_2.wav", speed=0.6)), 0.0, 0.8),
                  (sfx.soft(sfx.real("boulder_drop_0.ogg", speed=0.8), 0.002, 0.2), 0.0, 0.5))
    toms = [sfx.lay(0.45, (_boom(f * 2.0, f, 0.11, 0.4, 2.4), 0.0, 1.0), (sfx.soft(sfx.real("wood_hit_01.ogg", speed=f / 130.0)), 0.0, 0.7))
            for f in (82.0, 98.0, 118.0)]
    anvil = sfx.lay(0.9, (sfx.soft(sfx.real("metal_slam_01.ogg", speed=0.85)), 0.0, 1.0), (_metal(rng, 310.0, 0.25, 0.8, 0.9), 0.0, 0.4))
    impact = sfx.lay(2.0, (sfx.soft(sfx.real("metal_slam_01.ogg", speed=0.4)), 0.0, 1.0), (sfx.soft(sfx.real("boulder_drop_0.ogg", speed=0.5)), 0.0, 0.8))
    return big, toms, anvil, impact


def _braam(rng, freq, seconds):
    """A great bellow of low brass: saws an octave, a fifth and a semitone apart, opening as it is blown and closing as it dies."""
    t = np.arange(samples(seconds)) / SR
    y = np.zeros(len(t))
    for ratio, level in ((0.5, 0.9), (1.0, 1.0), (1.004, 0.8), (1.498, 0.45), (1.0595, 0.3), (2.0, 0.3)):
        y += level * _saw(TAU * freq * ratio * t + rng.uniform(0, TAU), 3200.0, freq * ratio)
    y /= np.max(np.abs(y))
    opening = np.minimum(1.0, t / 0.18) * np.exp(-t / (seconds * 0.7))
    spectrum_dark = _filt(y, None, 450.0)
    y = spectrum_dark + (y - spectrum_dark) * opening
    shape = np.minimum(1.0, t / 0.04) * np.clip((seconds - t) / (seconds * 0.35), 0.0, 1.0)
    return drive(y / np.max(np.abs(y)), 3.0) * shape


def _war(rng, bpm, rage):
    """Eight bars of war drums on a fixed grid of sixteenths, the bellows over them. The accents fall 3+3+2 twice a bar, the anvil on two and four."""
    beat = 60.0 / bpm
    step = beat / 4.0
    bars = 8
    n = samples(bars * 4 * beat)
    big, toms, anvil, impact = _war_kit(rng)
    drums, rolls, steel, horns = np.zeros(n), np.zeros(n), np.zeros(n), np.zeros(n)
    accents = {0, 3, 6, 8, 11, 14}
    roots = (73.4, 73.4, 77.8, 69.3) if rage else (73.4, None, 69.3, None, 73.4, None, 77.8, None)
    bellows = {f: _braam(rng, f, beat * (2.0 if rage else 2.75)) for f in set(roots) if f is not None}
    high = _braam(rng, 103.8, beat * 1.2)
    for bar in range(bars):
        start = bar * 4 * beat
        for s, level in (((0, 1.0), (4, 0.8), (8, 0.95), (12, 0.8)) if rage else ((0, 1.0), (8, 0.9))):
            _place(drums, big, start + s * step, level)
        if not rage and bar % 2 == 1:
            _place(drums, big, start + 14 * step, 0.6)
        fill = bar % 4 == 3
        for s in range(16):
            if fill and s >= 8:
                _place(rolls, toms[min(2, (s - 8) // 3)], start + s * step, 0.45 + 0.07 * (s - 8))
            elif s in accents:
                _place(rolls, toms[0], start + s * step, 0.9 if rage else 0.75)
            elif rage or s % 2 == 0:
                _place(rolls, toms[1], start + s * step, 0.36 if rage else 0.22)
        for s, level in (((4, 0.9), (12, 0.9), (14, 0.55)) if rage else ((4, 0.8), (12, 0.8))):
            _place(steel, anvil, start + s * step, level)
        root = roots[bar % len(roots)]
        if root is not None:
            _place(horns, bellows[root], start, 1.0)
        if rage and bar % 2 == 1:
            _place(horns, high, start + 10 * step, 0.7)
        if bar % 4 == 0:
            _place(steel, impact, start, 0.9)
    mix = 1.0 * drums + 0.6 * rolls + 0.5 * steel + (0.75 if rage else 0.7) * horns
    mix = drive(mix / np.max(np.abs(mix)), 2.6 if rage else 2.2)
    return _wide(mix, rng, 1.6, 0.16, 5000.0)


def boss_a(rng, variant):
    """Pale Man 14's fight, calm: war drums at 100 on a steady grid and a great bellow every other bar."""
    return _war(rng, 100.0, rage=False)


def boss_a_rage(rng, variant):
    """Pale Man 14 enraged: the same drums at 132, a blow on every beat and a bellow every bar."""
    return _war(rng, 132.0, rage=True)


# --- music: the portraits -------------------------------------------------------------------------

def portraits_a(rng, variant):
    """The portraits, version A (strings out of tune, 16 s): a few soft high players a quarter tone apart that swell and fall back, over a
    low held note; now and then one of them slides."""
    seconds = 16.0
    n = samples(seconds)
    t = np.arange(n) / SR
    mix = np.zeros(n)
    for freq, cycles, level in ((659.3, 2, 1.0), (678.0, 3, 0.8), (987.8, 1, 0.45), (1017.0, 4, 0.3)):
        swell = (0.5 - 0.5 * np.cos(TAU * cycles * t / seconds + rng.uniform(0, TAU))) ** 1.5
        mix += level * _strings(n, rng, freq, 3, 0.004, 0.006, 4000.0) * swell
    cello = _strings(n, rng, 82.4, 4, 0.006, 0.003, 700.0) * (0.75 + 0.25 * np.sin(TAU * loop_frequency(0.125, seconds) * t))
    k = np.clip((t - 9.0) / 3.0, 0.0, 1.0)
    slide_f = 440.0 * 2 ** (-(k * 1.0) / 12.0)
    slide = np.sin(np.cumsum(TAU * slide_f / SR)) * np.sin(np.pi * np.clip((t - 8.0) / 5.0, 0.0, 1.0)) ** 2
    mix = _filt(mix, 250.0, 3800.0) + 0.55 * cello + 0.12 * slide
    return _wide(mix, rng, 2.8, 0.45, 3500.0)

