"""
Fetches the SoundFonts and sample sets the sampled music is played through (sampler.py).

Usage (from the repository root):
    python3 -I tools/sounds/common/soundfonts/fetch.py

Downloads each archive into its own folder under files/, checks its SHA-256, extracts it there
(7z or tar must be installed) and copies the .sf2 to tools/sounds/common/soundfonts/<name>.sf2. The
violin is a folder of WAV files (solo_violin/, each checked against solo_violin.sha256). The orchestra
(VSCO 2 CE: WAV files and SFZ maps, about 1.4 GB, each checked against vsco_orchestra.sha256) goes to
files/vsco/ and is turned into one SoundFont per instrument, vsco_<name>.sf2 (sfz2sf2.py). What is
already there is left alone. Nothing here is in git (see .gitignore): all of it is CC0 and its
sources are in SOURCES.md, so anyone can fetch it again.
"""

import hashlib
import shutil
import subprocess
import sys
import urllib.parse
import urllib.request
from concurrent.futures import ProcessPoolExecutor, ThreadPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sfz2sf2  # noqa: E402

HERE = Path(__file__).resolve().parent
FILES = HERE / "files"

# name, URL, SHA-256 of the archive
FONTS = [
    ("old_piano_fb", "https://github.com/freepats/old-piano-FB/releases/download/2020-04-01/PianoFB-small-SF2-20200401.7z",
     "e904474b1eb44088e3f508b65b9c387baa72cb58f7734f1495eab4c348cc89ce"),
]


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def extract(archive, into):
    into.mkdir(parents=True, exist_ok=True)
    if archive.name.endswith(".7z"):
        tool = shutil.which("7z") or shutil.which("7za") or shutil.which("7zr")
        if tool is None:
            sys.exit("7z is needed to unpack " + archive.name)
        subprocess.run([tool, "x", "-y", "-bso0", "-bsp0", f"-o{into}", str(archive)], check=True)
    else:
        subprocess.run(["tar", "-xf", str(archive), "-C", str(into)], check=True)


# The solo violin of VSCO 2 CE (Versilian Studios): sustained notes with vibrato, two dynamics, every third semitone
VIOLIN_URL = "https://raw.githubusercontent.com/sgossner/VSCO-2-CE/master/Strings/Solo%20Violin/Arco%20Vib/"


def fetch_violin():
    folder = HERE / "solo_violin"
    folder.mkdir(exist_ok=True)
    for line in (HERE / "solo_violin.sha256").read_text().splitlines():
        digest, name = line.split()
        target = folder / name
        if not target.exists():
            print(f"solo_violin: downloading {name}")
            urllib.request.urlretrieve(VIOLIN_URL + name, target)
        if sha256(target) != digest:
            sys.exit(f"{name}: the SHA-256 is not the one solo_violin.sha256 lists")
    print(f"solo_violin: {len(list(folder.glob('*.wav')))} files")


# The orchestra of VSCO 2 CE, at a fixed commit of its SFZ branch: name -> (SFZ map, whether it is tuned, the keys kept)
ORCHESTRA_URL = "https://raw.githubusercontent.com/sgossner/VSCO-2-CE/6dd651d55dde97fd4028699be9d4481f26917891/"
DRUM_KEYS = (36, 37, 38, 39, 46, 47, 48, 49, 50, 51, 79, 83, 84, 85, 86)     # bass drum, snare, gong, cymbals, triangle, bell tree
# How sharp the struck instruments' recordings are of the notes they are mapped to, measured on their principal partial
TIMPANI_CENTS = {"Timpani1": -53, "Timpani2": 77, "Timpani3": 48, "Timpani4": 41, "Timpani5": 57}
ORCHESTRA = {
    "violins": ("ViolinEnsSusVib", True, None), "violins_trem": ("ViolinEnsTrem", True, None),
    "violins_spic": ("ViolinEnsSpic", False, None),
    "violas": ("ViolaEnsSusVib", True, None), "violas_spic": ("ViolaEnsSpic", False, None), "violas_trem": ("ViolaEnsTrem", True, None),
    "cellos": ("CelloEnsSusVib", True, None), "cellos_spic": ("CelloEnsSpic", False, None), "cellos_pizz": ("CelloEnsPizz", False, None),
    "cellos_trem": ("CelloEnsTrem", True, None),
    "basses": ("ContrabassSusVB", True, None), "basses_spic": ("ContrabassSpic", False, None), "basses_pizz": ("ContrabassPizz", False, None),
    "solo_violin": ("SViolinVib", True, None),
    "horns": ("FHornSus", True, None), "horns_stac": ("FHornStac", False, None),
    "trumpets": ("TrumpetSus", True, None), "trumpets_stac": ("TrumpetStac", False, None),
    "trombones": ("TromboneSus", True, None), "trombones_stac": ("TromboneStac", False, None),
    "tuba": ("TubaSus", True, None), "tuba_stac": ("TubaStac", False, None),
    "flute": ("FluteSusVib", True, None), "oboe": ("OboeSusVib", True, None), "clarinet": ("ClarinetSus", True, None),
    "piccolo": ("PiccoloSus", True, None),
    "harp": ("Harp", False, None), "glockenspiel": ("Glockenspiel", {"glock": 13}, None), "bells": ("TubularBells", False, None),
    "timpani": ("Timpani", TIMPANI_CENTS, None), "timpani_roll": ("TimpaniRolls", TIMPANI_CENTS, None), "drums": ("GM-StylePerc", False, DRUM_KEYS),
    "giant_drum": ("giant_drum", False, (36, 38)),        # our own map: this drum has recordings in VSCO but no SFZ
    "piano": ("VSUpright1", False, None),
    "organ": ("OrganLoud", True, None), "organ_pedal": ("OrganLoudPedal", True, None), "organ_soft": ("OrganQuiet", True, None),
}


def orchestra_files():
    """What vsco_orchestra.sha256 lists: path -> SHA-256."""
    lines = (HERE / "vsco_orchestra.sha256").read_text(encoding="utf-8").splitlines()
    return {path: digest for digest, path in (line.split("  ", 1) for line in lines)}


def build_instrument(name):
    sfz, tune, keys = ORCHESTRA[name]
    folder = FILES / "vsco"
    own = HERE / f"{sfz}.sfz"
    done = sfz2sf2.convert(own if own.exists() else folder / f"{sfz}.sfz", folder, HERE / f"vsco_{name}.sf2", tune=tune, keys=keys)
    low, high = done["seconds"]
    return (f"vsco_{name}: {done['samples']} recordings of {low:.1f}-{high:.1f} s, {done['presets']} preset(s), "
            f"tuned by {done['cents'][0]:+.0f} to {done['cents'][1]:+.0f} cents")


def fetch_orchestra():
    missing = [name for name in ORCHESTRA if not (HERE / f"vsco_{name}.sf2").exists()]
    if not missing:
        print(f"vsco: {len(ORCHESTRA)} instruments there")
        return

    def get(item):
        path, digest = item
        target = FILES / "vsco" / path
        if not target.exists():
            target.parent.mkdir(parents=True, exist_ok=True)
            part = target.with_name(target.name + ".part")
            urllib.request.urlretrieve(ORCHESTRA_URL + urllib.parse.quote(path), part)
            part.replace(target)
        return None if sha256(target) == digest else path

    print("vsco: checking the recordings (downloading what is missing)")
    with ThreadPoolExecutor(12) as pool:
        wrong = [path for path in pool.map(get, orchestra_files().items()) if path]
    if wrong:
        sys.exit(f"{len(wrong)} files are not the ones vsco_orchestra.sha256 lists, e.g. {wrong[0]}")
    with ProcessPoolExecutor(4) as pool:
        for line in pool.map(build_instrument, missing):
            print(line)


def main():
    fetch_violin()
    fetch_orchestra()
    for name, url, digest in FONTS:
        target = HERE / f"{name}.sf2"
        if target.exists():
            print(f"{name}: there")
            continue
        folder = FILES / name
        folder.mkdir(parents=True, exist_ok=True)
        archive = folder / url.rsplit("/", 1)[1]
        if not archive.exists():
            print(f"{name}: downloading {url}")
            urllib.request.urlretrieve(url, archive)
        if sha256(archive) != digest:
            sys.exit(f"{archive.name}: the SHA-256 is not the one SOURCES.md was written for")
        extracted = folder / "extracted"
        if not extracted.exists():
            extract(archive, extracted)
        found = sorted(extracted.rglob("*.sf2"))
        if len(found) != 1:
            sys.exit(f"{name}: expected one .sf2 in the archive, found {len(found)}")
        shutil.copyfile(found[0], target)
        print(f"{name}: {target.name} ({target.stat().st_size / 1e6:.1f} MB)")


if __name__ == "__main__":
    main()
