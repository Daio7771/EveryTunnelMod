"""
Turns an SFZ instrument (a text map over WAV files) into a SoundFont 2 file, so FluidSynth can play it.

The orchestra of VSCO 2 CE comes as WAV files with SFZ maps, and FluidSynth reads SoundFonts only.
This writes the smallest SoundFont that says the same thing: every region is a key and velocity
range over one stereo recording, with its root note and its release. What it takes care of:

- **Level.** A region's `volume` is multiplied into its samples (then all share one scale), because
  FluidSynth scales the format's own attenuation in a way of its own.
- **Round robins.** SoundFont has none: each `seq_position` (or `lorand` slice) becomes its own preset
  (program 0, 1, ...), and the piece plays its repeated notes on them in turn.
- **Silence before the note** is cut (`TRIM_DB`), so the notes speak when they are written.
- **Tuning and evenness.** Held notes are measured, their few cents of error corrected and the jumps in
  loudness from one recording to the next of a dynamic smoothed (`tune=True`). For struck instruments,
  whose partials are not harmonic, the error is given by hand (`tune={"file name start": cents sharp}`).
- **Range.** The lowest and highest recordings are stretched by a few semitones (`STRETCH`).

    convert(sfz_path, samples_root, "violins.sf2", tune=True)
"""

import re
import struct
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import audio_io  # noqa: E402

SR = 44100
TRIM_DB = -38.0         # the note begins where it first comes this close to its peak...
PRE_ROLL_S = 0.006      # ...less this
MAX_SECONDS = 14.0
STRETCH = 5             # semitones
MAX_TUNE_CENTS = 60.0


# --- the SFZ map ---------------------------------------------------------------------------------

def parse(path):
    """The regions of an SFZ file, each a dict of its opcodes with the ones of its headers above it."""
    scopes = {"control": {}, "global": {}, "group": {}, "region": {}}
    regions, current = [], None
    for raw in Path(path).read_text(encoding="utf-8", errors="replace").splitlines():
        line = raw.split("//")[0].strip()
        header = re.match(r"<(\w+)>", line)
        if header:
            current = header.group(1)
            if current == "region":
                regions.append({**scopes["control"], **scopes["global"], **scopes["group"]})
            elif current in scopes:
                scopes[current] = {}
            line = line[header.end():].strip()
        if "=" in line and current:
            scope = regions[-1] if current == "region" else scopes[current]
            for key, value in re.findall(r"(\w+)=(.*?)(?=\s+\w+=|$)", line):      # a value (a file name) may have spaces
                scope[key] = value.strip()
    return regions


def sample_path(region):
    return (region.get("default_path", "") + region["sample"]).replace("\\", "/")


# --- the recordings ------------------------------------------------------------------------------

def load(path):
    data, rate = audio_io.read(path)
    data = data.reshape(len(data), -1)
    if data.shape[1] == 1:
        data = np.repeat(data, 2, axis=1)
    data = data[:, :2]
    if rate != SR:
        from scipy.signal import resample_poly
        from math import gcd
        g = gcd(SR, rate)
        data = resample_poly(data, SR // g, rate // g, axis=0)
    loud = np.abs(data).max(axis=1)
    first = int(np.argmax(loud > loud.max() * 10 ** (TRIM_DB / 20.0)))
    data = data[max(0, first - int(PRE_ROLL_S * SR)):][:int(MAX_SECONDS * SR)].copy()
    fade_in, fade_out = min(len(data), int(0.003 * SR)), min(len(data), int(0.25 * SR))
    data[:fade_in] *= np.linspace(0.0, 1.0, fade_in)[:, None]
    data[-fade_out:] *= np.linspace(1.0, 0.0, fade_out)[:, None]
    return data


def cents_off(data, midi):
    """How many cents the recording is above `midi` (its first partials against the note's), or 0 if it is not clear."""
    mono = data[int(0.35 * SR):int(3.35 * SR)].mean(axis=1)
    if len(mono) < SR:
        return 0.0
    f0 = 440.0 * 2.0 ** ((midi - 69) / 12.0)
    n = 1 << 19
    spec = np.abs(np.fft.rfft(mono * np.hanning(len(mono)), n))
    offsets = np.arange(-MAX_TUNE_CENTS - 15, MAX_TUNE_CENTS + 16, 1.0)
    score = np.zeros(len(offsets))
    for k in range(1, 9):
        f = k * f0 * 2.0 ** (offsets / 1200.0)
        if f[-1] > 6000.0:
            break
        band = np.interp(f * n / SR, np.arange(len(spec)), spec)
        band = np.convolve(np.pad(band, 6, mode="edge"), np.hanning(13) / np.hanning(13).sum(), mode="valid")
        score += band / (band.max() + 1e-12) * min(1.0, k / 2.0)
    best = float(offsets[int(np.argmax(score))])
    return best if abs(best) <= MAX_TUNE_CENTS else 0.0


# --- the SoundFont -------------------------------------------------------------------------------

def _chunk(tag, data):
    return tag + struct.pack("<I", len(data)) + data + (b"\x00" if len(data) % 2 else b"")


def _name(text):
    return text.encode("ascii", "replace")[:19].ljust(20, b"\x00")


def _timecents(seconds):
    return int(np.clip(round(1200.0 * np.log2(max(seconds, 0.001))), -12000, 8000))


def _presets(regions):
    """The regions split by round robin; one that has no partner in a later preset is shared with it."""
    def position(r):
        if "seq_position" in r:
            return int(r["seq_position"]) - 1
        low = float(r.get("lorand", 0.0))
        width = float(r.get("hirand", 1.0)) - low
        return int(round(low / width)) if width < 0.99 else 0

    slots = {}
    for r in regions:
        slots.setdefault(position(r), []).append(r)

    def overlap(a, b):
        return (int(a["lokey"]) <= int(b["hikey"]) and int(b["lokey"]) <= int(a["hikey"])
                and int(a["lovel"]) <= int(b["hivel"]) and int(b["lovel"]) <= int(a["hivel"]))

    first = slots[min(slots)]
    out = []
    for i in sorted(slots):
        extra = [r for r in first if not any(overlap(r, s) for s in slots[i])] if slots[i] is not first else []
        out.append(slots[i] + extra)
    return out


def _even(audio, used, amount=0.75):
    """Pulls each recording's loudness towards the line its dynamic layer follows from low to high notes."""
    layers = {}
    for path, r in used.items():
        body = audio[path][int(0.1 * SR):int(3.0 * SR)]
        layers.setdefault(int(r["lovel"]), []).append((int(r["pitch_keycenter"]), 20.0 * np.log10(np.sqrt(np.mean(body ** 2)) + 1e-9), path))
    for rows in layers.values():
        if len(rows) < 4:
            continue
        keys, levels = np.array([r[0] for r in rows], float), np.array([r[1] for r in rows])
        line = np.polyval(np.polyfit(keys, levels, 1), keys)
        for (_, level, path), wanted in zip(rows, line):
            audio[path] *= 10.0 ** (amount * float(np.clip(wanted - level, -9.0, 9.0)) / 20.0)


def convert(sfz, samples_root, target, tune=False, keys=None, max_presets=2):
    """Writes `target`. `keys` keeps only the regions of those MIDI keys (a drum kit's). Returns a summary."""
    regions = [r for r in parse(sfz) if keys is None or int(r["lokey"]) in keys]
    presets = _presets(regions)[:max_presets]
    used = {sample_path(r): r for p in presets for r in p}
    root = Path(samples_root)
    audio, cents = {}, {}
    for path, r in used.items():
        data = load(root / path)
        if isinstance(tune, dict):
            sharp = next((c for start, c in tune.items() if Path(path).name.startswith(start)), 0.0)
        else:
            sharp = cents_off(data, int(r["pitch_keycenter"])) if tune else 0.0
        cents[path] = float(r.get("tune", 0)) - sharp
        audio[path] = data * 10.0 ** (float(r.get("volume", 0)) / 20.0)
    if tune is True:
        _even(audio, used)
    scale = 0.98 / max(np.abs(x).max() for x in audio.values())

    smpl, shdr, index, position = [], b"", {}, 0
    for i, (path, data) in enumerate(audio.items()):
        pcm = np.round(data * scale * 32767.0).astype("<i2")
        n = len(pcm)
        rootkey = int(used[path]["pitch_keycenter"])
        for side in (0, 1):
            me, other = 2 * i + side, 2 * i + 1 - side
            shdr += _name(f"s{i}{'LR'[side]}") + struct.pack("<IIIIIBbHH", position, position + n, position + 8, position + n - 8,
                                                             SR, rootkey, 0, other, 4 if side == 0 else 2)
            smpl.append(pcm[:, side].tobytes() + b"\x00" * 92)
            position += n + 46
        index[path] = 2 * i
    shdr += _name("EOS") + bytes(26)

    inst, ibag, igen, igen_n, ibag_n = b"", b"", b"", 0, 0
    phdr, pbag, pgen = b"", b"", b""
    title = Path(target).stem
    for p, group in enumerate(presets):
        inst += _name(f"{title}{p}") + struct.pack("<H", ibag_n)
        low, high = min(int(r["lokey"]) for r in group), max(int(r["hikey"]) for r in group)
        for r in group:
            path = sample_path(r)
            lo, hi = int(r["lokey"]), int(r["hikey"])
            if keys is None:
                lo, hi = (max(0, lo - STRETCH) if lo == low else lo), (min(127, hi + STRETCH) if hi == high else hi)
            total = int(round(cents[path]))
            coarse = int(round(total / 100.0))
            for side in (0, 1):
                gens = [struct.pack("<HBB", 43, lo, hi), struct.pack("<HBB", 44, int(r["lovel"]), int(r["hivel"])),
                        struct.pack("<Hh", 17, -500 if side == 0 else 500),
                        struct.pack("<Hh", 34, _timecents(float(r.get("ampeg_attack", 0.001)))),
                        struct.pack("<Hh", 38, _timecents(float(r.get("ampeg_release", 0.5)))),
                        struct.pack("<Hh", 51, coarse), struct.pack("<Hh", 52, total - 100 * coarse),
                        struct.pack("<Hh", 58, int(r["pitch_keycenter"])),
                        struct.pack("<HH", 53, index[path] + side)]
                ibag += struct.pack("<HH", igen_n, 0)
                ibag_n += 1
                igen += b"".join(gens)
                igen_n += len(gens)
        phdr += _name(f"{title}{p}") + struct.pack("<HHHIII", p, 0, p, 0, 0, 0)
        pbag += struct.pack("<HH", p, 0)
        pgen += struct.pack("<HH", 41, p)
    count = len(presets)
    inst += _name("EOI") + struct.pack("<H", ibag_n)
    ibag += struct.pack("<HH", igen_n, 0)
    igen += bytes(4)
    phdr += _name("EOP") + struct.pack("<HHHIII", 0, 0, count, 0, 0, 0)
    pbag += struct.pack("<HH", count, 0)
    pgen += bytes(4)

    info = b"INFO" + _chunk(b"ifil", struct.pack("<HH", 2, 1)) + _chunk(b"isng", b"EMU8000\x00") + _chunk(b"INAM", _name(title))
    pdta = b"pdta" + b"".join(_chunk(t, d) for t, d in (
        (b"phdr", phdr), (b"pbag", pbag), (b"pmod", bytes(10)), (b"pgen", pgen), (b"inst", inst),
        (b"ibag", ibag), (b"imod", bytes(10)), (b"igen", igen), (b"shdr", shdr)))
    body = b"sfbk" + _chunk(b"LIST", info) + _chunk(b"LIST", b"sdta" + _chunk(b"smpl", b"".join(smpl))) + _chunk(b"LIST", pdta)
    Path(target).write_bytes(_chunk(b"RIFF", body))
    lengths = [len(x) / SR for x in audio.values()]
    return {"presets": count, "samples": len(audio), "seconds": (min(lengths), max(lengths)),
            "cents": (min(cents.values()), max(cents.values()))}
