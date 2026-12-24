"""
The lift's fall (Chapter 2 Level 3, elevator step E2) for the sound review: each stem of `catalog_ch2.FALL_STEMS` alone and
the scene's whole track (`event.ch2l3.fall`), as MP3s in the folder given (default tools/sounds/common/out/fall_review/,
not in git).

    python3 tools/sounds/chapter2/fall_review.py [out_dir]

Needs ffmpeg for the MP3s. The audio is the catalog's own, seeded as generate.py seeds it.
"""
import subprocess
import sys
import tempfile
from pathlib import Path

import sys as _sys
_sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402
toolpaths.use('sounds')
import numpy as np  # noqa: E402
import catalog  # noqa: E402,F401  (first: it imports catalog_ch2 itself)
import catalog_ch2 as c2  # noqa: E402
from dsp import normalize, write_wav  # noqa: E402
from generate import seed_for  # noqa: E402

OUT = Path(__file__).resolve().parents[1] / "common" / "out" / "fall_review"


def mp3(path, audio, rng):
    with tempfile.TemporaryDirectory() as tmp:
        wav = Path(tmp) / "x.wav"
        write_wav(wav, audio, rng)
        subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-i", str(wav), "-codec:a", "libmp3lame", "-q:a", "3", str(path)], check=True)


def main():
    out = Path(sys.argv[1]) if len(sys.argv) > 1 else OUT
    out.mkdir(parents=True, exist_ok=True)
    for i, (name, _, start, _, _) in enumerate(c2.FALL_STEMS, start=1):
        rng = np.random.default_rng(seed_for("event.ch2l3.fall." + name, 0))
        mp3(out / f"{i:02d}_{name}.mp3", normalize(c2.fall_stem(name, rng), -1.0), rng)
        print(f"{i:02d}_{name}.mp3  (at {start:.1f} s)")
    rng = np.random.default_rng(seed_for("event.ch2l3.fall", 0))
    mp3(out / "00_full.mp3", normalize(c2.ch2l3_fall(rng, 0), -1.0), rng)
    print(f"00_full.mp3 in {out}")


if __name__ == "__main__":
    main()
