"""
The scientist's four lines in the Past (Chapter 2, Level 3, step F12A-3), and their subtitles.

Like the prologue's, they are the mod's one AI exception in sound (docs/en/common/audio.md, "AI voices"): an ElevenLabs
voice, here a *designed* one ("Past Lab", Voice Design, chosen by the project's author) because the prologue's own cloned voice cannot be used
through the connector. It is close to the prologue's but not the same, and the author accepted that. The lines are the ones of
docs/temporal/ch2_l3_f12_voice_script.md, one take each, by the author's choice.

They arrive as four MP3 files (past_01.mp3 to past_04.mp3, by default in ~/Documents/PastVoices); this tool turns them into mono Ogg, 44.1 kHz, in
voice/ as past_01.ogg to past_04.ogg, with one and the same gain (GAIN_DB) chosen so that they sit with the prologue's two calm lines they
are heard after (prologue_01 and prologue_02, about -22 LUFS each): the group's own loudness would put them 4 dB louder. Without the MP3s
it keeps the Ogg files already in voice/.

The subtitles are cut and placed exactly as the prologue's are (prologue_voices.align_cues): a cue at a time, each beginning where the
punctuation puts it. They go into src/main/resources/assets/every_tunnel/cutscene/past.json (each line's length and cues, ms from the
line's start, as prologue.json) and the English texts under subtitle.every_tunnel.ch2.past_<n>_<k> in tools/lang/src/chapter2/en_us.json (then
the lang files are rebuilt); the Spanish ones are written by hand in es_es.json, then tools/lang/common/build.py.

The scene plays the prologue's own first two lines too (voice.prologue_01 and _02, cues in prologue.json); both files are read by
`chapter2.level3.core.ArchivePast.lines`.

Run (from the repository root):   python3 tools/sounds/chapter2/past_voices.py [FOLDER WITH THE MP3s]
"""

import json
import sys
from pathlib import Path

import numpy as np

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('lang', 'sounds')
sys.path.insert(0, str(Path(__file__).resolve().parent))
import audio_io  # noqa: E402
import prologue_voices  # noqa: E402  (decode, the cues' alignment, the lang writer)

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "lang" / "common"))
import langfiles  # noqa: E402

HERE = Path(__file__).resolve().parent
VOICE = HERE / "voice"
SCENE = prologue_voices.ASSETS / "cutscene" / "past.json"
KEY = "subtitle.every_tunnel.ch2.past_"
DEFAULT_SOURCE = Path.home() / "Documents" / "PastVoices"
OGG_QUALITY = 0.6

# The gain on the four MP3s (dB): the MP3s sit at -17 to -20 LUFS, the prologue's calm lines at -22 and -21.5, and the peak stays under -4 dBFS.
GAIN_DB = -3.5

# (id, the MP3 it comes from, text exactly as the voice says it), in the order of the scene.
LINES = [
    ("past_01", "past_01.mp3", "Hm? ...Who's there? There's nobody on the log for tonight."),
    ("past_02", "past_02.mp3", "How did you get in here? The door's been locked since six."),
    ("past_03", "past_03.mp3", "Wait. The counter's gone quiet. It's never quiet. ...What did you do?"),
    ("past_04", "past_04.mp3", "Why is it so white in here? ...Where did the walls go?"),
]


def convert(source):
    paths = [source / name for _, name, _ in LINES]
    missing = [p.name for p in paths if not p.exists()]
    if missing:
        raise SystemExit(f"{source}: missing {', '.join(missing)}")
    factor = 10 ** (GAIN_DB / 20.0)
    VOICE.mkdir(parents=True, exist_ok=True)
    for (line_id, _, _), path in zip(LINES, paths):
        x = prologue_voices.decode(path) * factor
        peak = 20 * np.log10(np.max(np.abs(x)))
        audio_io.write_ogg(VOICE / f"{line_id}.ogg", x, 44100, OGG_QUALITY)
        print(f"{line_id}: {len(x) / 44100:5.2f} s, peak {peak:5.1f} dBFS")


def main():
    source = Path(sys.argv[1]).expanduser() if len(sys.argv) > 1 else DEFAULT_SOURCE
    if source.is_dir() and all((source / name).exists() for _, name, _ in LINES):
        convert(source)
    elif not all((VOICE / f"{line_id}.ogg").exists() for line_id, _, _ in LINES):
        raise SystemExit(f"no MP3s in {source} and no past_0N.ogg in voice/")
    lang = {}
    scene = {"lines": []}
    total = 0
    for line_id, _, text in LINES:
        cues, ms = prologue_voices.align_cues(line_id, text)
        total += ms
        entry = {"id": line_id, "part": 0, "ms": ms, "cues": []}
        for i, (at, cue) in enumerate(cues):
            key = f"{KEY}{line_id.split('_')[1]}_{i + 1}"
            lang[key] = cue
            entry["cues"].append({"at": at, "text": key})
            print(f"{line_id} {at / 1000:5.2f}/{ms / 1000:5.2f} s  {cue}")
        scene["lines"].append(entry)
    SCENE.parent.mkdir(parents=True, exist_ok=True)
    SCENE.write_text(json.dumps(scene, indent=2) + "\n", encoding="utf-8")
    langfiles.update("chapter2", "en_us", lang, drop_prefix=KEY)
    print(f"{len(LINES)} lines, {total / 1000:.1f} s of voice")


def sounds():
    """(sound id, file path under sounds/, samples) of every voice file, for export.py."""
    for line_id, _, _ in LINES:
        x, sr = audio_io.read(VOICE / f"{line_id}.ogg")
        if x.ndim > 1:
            x = x.mean(axis=1)
        yield f"voice.{line_id}", f"voice/past/{line_id}", x


if __name__ == "__main__":
    sys.exit(main())
