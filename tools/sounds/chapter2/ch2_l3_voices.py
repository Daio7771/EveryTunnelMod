"""
Chapter 2, Level 3's voices: the two companions in the lift while it fails and falls (elevator step E2).

Like the other chapters' voices, they are the mod's one AI exception in sound (docs/en/common/audio.md, "AI voices"): the
project's own ElevenLabs voices COWORKER and WORKER B (the same as the Level 2 reunion), the lines written with the
project's author and chosen by them in the sound review. They arrive as MP3 files (fall_01.mp3 ... fall_06.mp3; a `_b`
means worker B speaks, none the coworker); this tool turns them into mono Ogg, 44.1 kHz, in voice/ch2l3/ with one and the
same gain for the group (-18 LUFS, as the others). They are not sound events of their own: catalog_ch2's fall track mixes
them in at their times (`FALL_VOICES`), inside the cab, so that they can never drift from the picture.

Run (from the repository root):   python3 tools/sounds/chapter2/ch2_l3_voices.py [mp3 folder]
Without the MP3 folder it uses the Ogg files already in voice/ch2l3/.
"""

import sys
from pathlib import Path

import numpy as np

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('sounds')
sys.path.insert(0, str(Path(__file__).resolve().parent))
import audio_io  # noqa: E402
import prologue_voices  # noqa: E402  (decode and the group's gain)

HERE = Path(__file__).resolve().parent
VOICE = HERE / "voice" / "ch2l3"
SOURCE = Path.home() / "Documents" / "FallNiv3"
OGG_QUALITY = 0.6

# (id, speaker, what is said), in the order of the scene.
LINES = [
    ("fall_01", "coworker", "Whoa- what was that?"),
    ("fall_02_b", "worker_b", "It's fine. It does that... right?"),
    ("fall_03", "coworker", "Nobody move."),
    ("fall_04_b", "worker_b", "That's not normal... that's not normal!"),
    ("fall_05", "coworker", "(a scream)"),
    ("fall_06", "coworker", "(panting in terror)"),
]


def read(line_id):
    x, sr = audio_io.read(VOICE / f"{line_id}.ogg")
    if x.ndim > 1:
        x = x.mean(axis=1)
    assert sr == 44100, f"{line_id}: {sr} Hz"
    return x


def main():
    source = Path(sys.argv[1]) if len(sys.argv) > 1 else SOURCE
    paths = [source / f"{i}.mp3" for i, _, _ in LINES]
    missing = [p.name for p in paths if not p.exists()]
    if missing:
        if all((VOICE / f"{i}.ogg").exists() for i, _, _ in LINES):
            print(f"{source}: no MP3s, using the Ogg files in {VOICE}")
            return 0
        raise SystemExit(f"{source}: missing {', '.join(missing)}")
    factor = 10 ** (prologue_voices.group_gain_db(paths) / 20.0)
    VOICE.mkdir(parents=True, exist_ok=True)
    for (line_id, speaker, _), path in zip(LINES, paths):
        x = prologue_voices.decode(path) * factor
        audio_io.write_ogg(VOICE / f"{line_id}.ogg", x, 44100, OGG_QUALITY)
        print(f"{line_id}: {len(x) / 44100:5.2f} s  {speaker}  peak {20 * np.log10(np.max(np.abs(x))):.1f} dB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
