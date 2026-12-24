"""
Chapter 2, Level 4's emergency call: the cassette on the manager's desk (Loading Dock task 2).

It also holds the director's lines: AI voices (the project's AI-voice exception: ElevenLabs, the voice "Jefe" of the author's account), made from the
MP3s given with `--director <folder>`, each called as its line. Two groups, each brought to its level with one gain: his return on the Loading Dock
(`rematch_*`), and his scene in the manager's office (`meeting_1`, `_3` and `_4`) with the crane fight (`director_*`). A group
is made when all its files are in the folder.

And Rowan's nine lines at the studio (`rowan_1..9`: AI voice, the same exception), from the author's MP3s given with `--rowan <folder>`
(rowfinal1.mp3 ... rowfinal9.mp3). `--news <folder>` takes the newspapers' narrator and `--origins <folder>` Masterface's take (origins.mp3),
which goes through `broadcast`, the sound of a television of 1993. Rowan's Oggs here are clean; what goes into the mod is them through the studio's speakers
(`loudspeaker`).

Unlike those, the call is not an AI voice: it is a real recording of the project's author (a phone call, 71 s), handed over as
a video file (every_tunnel_call.mp4; only its audio is used). This tool turns it into mono Ogg, 44.1 kHz, in voice/ch2l4/call.ogg at -18 LUFS (as
the other voices), and prints its length, which `platform.Ch2L4Dock` waits for (`CALL_SECONDS`). export.py puts it into the mod as the sound
event `event.ch2l4.call`, heard within a few blocks of the recorder; the subtitles are timed in `Ch2L4Dock` (`CALL`), their text is in the lang files.

Run (from the repository root):   python3 tools/sounds/chapter2/ch2_l4_voices.py [the video or audio file]
Without a file it uses the one in ~/Documents/CallNiv4/ (call.mp4), and with none there the Ogg already in voice/ch2l4/.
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
import ch2_l1_voices  # noqa: E402  (`pa_filter`, the loudspeaker's voice of Level 1)
import prologue_voices  # noqa: E402  (decode and the group's gain)

HERE = Path(__file__).resolve().parent
VOICE = HERE / "voice" / "ch2l4"
SOURCE = Path.home() / "Documents" / "CallNiv4" / "call.mp4"
OGG_QUALITY = 0.6
PA_GAIN_DB = 4.0  # on top of the speaker's filter: he has to be heard over the boss's music
KNEE = 0.8  # the peaks above it are rounded off, never past PEAK
PEAK = 0.98
RETURN = ["rematch_return", "rematch_blind", "rematch_last"]
MEETING = ["meeting_1", "meeting_3", "meeting_4"]
FIGHT = ["director_enter", "director_struck_1", "director_struck_2", "director_fall"]
LINES = ["call", *RETURN, *FIGHT]
ROWAN = [f"rowan_{n}" for n in range(1, 10)]
NEWS = [f"news_{n}" for n in range(1, 4)]
ORIGINS = ["origins_1", "origins_2"]


def read(line_id):
    x, sr = audio_io.read(VOICE / f"{line_id}.ogg")
    if x.ndim > 1:
        x = x.mean(axis=1)
    assert sr == 44100, f"{line_id}: {sr} Hz"
    return x


def group(folder, names):
    """The lines [names] ({id: file name}) from their MP3s in [folder], with one gain for them all."""
    sources = [folder / f"{name}.mp3" for name in names.values()]
    factor = 10 ** (prologue_voices.group_gain_db(sources) / 20.0)
    VOICE.mkdir(parents=True, exist_ok=True)
    for line_id, source in zip(names, sources):
        x = np.clip(prologue_voices.decode(source) * factor, -0.98, 0.98)
        audio_io.write_ogg(VOICE / f"{line_id}.ogg", x, 44100, OGG_QUALITY)
        print(f"{line_id}: {len(x) / 44100:5.2f} s")


def director(folder):
    """The director's groups of lines whose MP3s are all in [folder]."""
    ready = [ids for ids in (RETURN, MEETING + FIGHT) if all((folder / f"{i}.mp3").is_file() for i in ids)]
    if not ready:
        raise SystemExit(f"{folder}: no whole group of the director's lines there ({', '.join(RETURN + MEETING + FIGHT)}, .mp3)")
    for ids in ready:
        group(folder, {i: i for i in ids})


def rowan(folder):
    """Rowan's lines from the MP3s, with one gain for the nine."""
    group(folder, {line_id: f"rowfinal{n}" for n, line_id in enumerate(ROWAN, start=1)})


def news(folder):
    """The narrator of the ending's newspapers (AI voice: ElevenLabs, the library voice "Guy - Serious TV Radio Announcer"), one gain for the three."""
    group(folder, {line_id: line_id for line_id in NEWS})


def origins(folder):
    """Masterface's two sentences (AI voice: ElevenLabs, the library voice "Christopher") from one take in [folder] (origins.mp3): cut at its pause,
    each through the broadcast of 1993, the two brought to their level with one gain."""
    import tempfile
    first, second = halves(prologue_voices.decode(folder / "origins.mp3"))
    said = [broadcast(first, 1993), broadcast(second, 1994)]
    VOICE.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as work:
        for line_id, x in zip(ORIGINS, said):
            audio_io.write_ogg(Path(work) / f"{line_id}.ogg", x, 44100, 0.9)
        factor = 10 ** (prologue_voices.group_gain_db([Path(work) / f"{line_id}.ogg" for line_id in ORIGINS]) / 20.0)
    for line_id, x in zip(ORIGINS, said):
        y = np.clip(x * factor, -PEAK, PEAK)
        audio_io.write_ogg(VOICE / f"{line_id}.ogg", y, 44100, OGG_QUALITY)
        print(f"{line_id}: {len(y) / 44100:5.2f} s")


def broadcast(x, seed=1993):
    """A live transmission of 1993, as it comes out of a television: a narrow band with its presence peak, the station's limiter, a little
    overdrive, the tape's wow and flutter, and under it all the carrier's hiss, the mains' hum, the tube's faint whistle and a few crackles."""
    from scipy import signal
    sr = 44100
    rng = np.random.default_rng(seed)
    x = np.concatenate([np.zeros(int(0.12 * sr)), x, np.zeros(int(0.18 * sr))])
    t = np.arange(len(x)) / sr
    y = np.interp(t + 0.0011 * np.sin(2 * np.pi * 0.7 * t) + 0.00009 * np.sin(2 * np.pi * 7.3 * t + 1.0), t, x)
    y = signal.sosfilt(signal.butter(4, (230, 4300), "bandpass", fs=sr, output="sos"), y)
    peak_b, peak_a = signal.iirpeak(2100, 1.4, fs=sr)
    y = y + 0.7 * signal.lfilter(peak_b, peak_a, y)
    y /= np.max(np.abs(y)) + 1e-9
    level = np.sqrt(signal.sosfiltfilt(signal.butter(2, 12, fs=sr, output="sos"), y * y).clip(1e-8))
    y *= np.minimum(1.0, (0.18 / level)) ** 0.55                                  # the limiter
    y = np.tanh(2.4 * y / (np.max(np.abs(y)) + 1e-9)) * 0.62                      # the overdrive
    hiss = signal.sosfilt(signal.butter(2, (900, 7000), "bandpass", fs=sr, output="sos"), rng.standard_normal(len(y)))
    y += 0.016 * hiss * (1.0 + 0.25 * np.sin(2 * np.pi * 3.1 * t))
    y += 0.006 * np.sin(2 * np.pi * 60 * t) + 0.004 * np.sin(2 * np.pi * 180 * t) + 0.0012 * np.sin(2 * np.pi * 15700 * t)
    for at in rng.integers(0, len(y) - 400, 14):                                  # crackles
        y[at:at + 120] += rng.standard_normal(120) * np.exp(-np.arange(120) / 18.0) * rng.uniform(0.04, 0.14)
    for at in rng.integers(sr // 3, len(y) - sr // 3, 2):                         # two dips of the signal
        width = int(sr * 0.04)
        y[at:at + width] *= 1.0 - 0.6 * np.hanning(width)
    return np.clip(y, -PEAK, PEAK)


def halves(x):
    """Masterface's take cut at its long pause: (the first sentence, the second), each trimmed to its sound."""
    loud = np.convolve(np.abs(x), np.ones(2205) / 2205, "same") > 0.012 * np.max(np.abs(x)) + 0.002
    on = np.flatnonzero(loud)
    gaps = np.diff(on)
    k = int(np.argmax(gaps))
    pad = 2205
    return x[max(0, on[0] - pad):on[k] + pad], x[on[k + 1] - pad:on[-1] + pad]


def main():
    if len(sys.argv) > 2 and sys.argv[1] == "--origins":
        origins(Path(sys.argv[2]))
        return 0
    if len(sys.argv) > 2 and sys.argv[1] == "--news":
        news(Path(sys.argv[2]))
        return 0
    if len(sys.argv) > 2 and sys.argv[1] == "--rowan":
        rowan(Path(sys.argv[2]))
        return 0
    if len(sys.argv) > 2 and sys.argv[1] == "--director":
        director(Path(sys.argv[2]))
        return 0
    source = Path(sys.argv[1]) if len(sys.argv) > 1 else SOURCE
    if not source.exists():
        if (VOICE / "call.ogg").exists():
            print(f"{source}: not there, using the Ogg files in {VOICE}")
            return 0
        raise SystemExit(f"{source}: missing")
    factor = 10 ** (prologue_voices.group_gain_db([source]) / 20.0)
    VOICE.mkdir(parents=True, exist_ok=True)
    x = prologue_voices.decode(source) * factor
    audio_io.write_ogg(VOICE / "call.ogg", x, 44100, OGG_QUALITY)
    print(f"call: {len(x) / 44100:5.2f} s  peak {20 * np.log10(np.max(np.abs(x))):.1f} dB")
    return 0


def loudspeaker(x):
    """Rowan through the studio's wall speakers: Level 1's loudspeaker effect, [PA_GAIN_DB] louder, the peaks rounded off above [KNEE]."""
    y = ch2_l1_voices.pa_filter(x) * 10 ** (PA_GAIN_DB / 20.0)
    over = np.abs(y) > KNEE
    y[over] = np.sign(y[over]) * (KNEE + (PEAK - KNEE) * np.tanh((np.abs(y[over]) - KNEE) / (PEAK - KNEE)))
    return y


def sounds():
    """(sound id, file path under sounds/, samples) of every file, for export.py."""
    for line_id in LINES:
        yield f"event.ch2l4.{line_id}", f"event/ch2l4/{line_id}", read(line_id)
    for line_id in NEWS + ORIGINS:
        yield f"voice.ch2l4.{line_id}", f"voice/ch2l4/{line_id}", read(line_id)
    for line_id in MEETING + ROWAN:  # their names begin `voice.`, so skipping a cinematic cuts them
        x = read(line_id)
        yield f"voice.ch2l4.{line_id}", f"voice/ch2l4/{line_id}", loudspeaker(x) if line_id in ROWAN else x


if __name__ == "__main__":
    sys.exit(main())
