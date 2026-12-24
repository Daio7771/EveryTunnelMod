"""
The pictures of Masterface's broadcast (the ending, part 3): the poster's layers, brought to the size the game draws them, the title card with its
"Coming soon" line in each language, and the television's noise and scanlines.

The layers are the author's render (the poster's package, too big to keep in the repository): `capa_1_fondo.png` (the office), `capa_2_cuerpo.png`,
`capa_3_cara.png` (head and mask), `capa_4_mesa.png` and `capa_6_letras.png`, all 7680x4320 and stacked without moving any. Nothing is drawn over
them or smoothed out of them: they are only scaled down, by area.

Run (from the repository root; needs numpy and Pillow):   python3 tools/gui/chapter2/origins_art.py <the layers' folder>
Written to textures/gui/origins/.
"""

import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from pixel_font import Face  # noqa: E402

OUT = Path(__file__).resolve().parents[3] / "src/main/resources/assets/every_tunnel/textures/gui/origins"
SIZE = (1920, 1080)
LAYERS = {"room": "capa_1_fondo", "body": "capa_2_cuerpo", "head": "capa_3_cara", "table": "capa_4_mesa"}
LETTERS = "capa_6_letras"
TITLE_SIZE = (1200, 360)  # its shape is `Ch2L4OriginsStage.TITLE_SHAPE`
SOON = {"en": "COMING SOON", "es": "PRÓXIMAMENTE"}
SOON_GREY = (176, 172, 164, 255)
# The station's captions, in English whatever the game's language, as a set of the time would print them (their shapes are
# `Ch2L4OriginsStage.LIVE_SHAPE` and `DATE_SHAPE`).
CAPTIONS = {"live": ((640, 96), "LIVE"), "date": ((1280, 96), "NOV 12 1993  23:47")}
WHITE = (240, 240, 236, 255)


def layer(folder, name):
    Image.MAX_IMAGE_PIXELS = None
    return Image.open(folder / f"{name}.png").convert("RGBA").resize(SIZE, Image.BOX)


def title(letters, language):
    card = Image.new("RGBA", TITLE_SIZE, (0, 0, 0, 0))
    words = letters.crop(letters.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox())
    if words.width > TITLE_SIZE[0] or words.height > 270:
        words.thumbnail((TITLE_SIZE[0], 270), Image.BOX)
    card.alpha_composite(words, ((TITLE_SIZE[0] - words.width) // 2, 6))
    face = Face(5)
    mask = Image.new("L", TITLE_SIZE, 0)
    text = SOON[language]
    face.draw(mask, (TITLE_SIZE[0] - face.length(text)) // 2, TITLE_SIZE[1] - 52, text, 255)
    card.paste(Image.new("RGBA", TITLE_SIZE, SOON_GREY), (0, 0), mask)
    return card


def caption(size, text):
    """[text] in the pixel font, white with a black drop shadow, from the picture's left edge."""
    card = Image.new("RGBA", size, (0, 0, 0, 0))
    face = Face(10, bold=True)
    for off, ink in ((7, (0, 0, 0, 255)), (0, WHITE)):
        mask = Image.new("L", size, 0)
        face.draw(mask, off, 8 + off, text, 255)
        card.paste(Image.new("RGBA", size, ink), (0, 0), mask)
    assert face.length(text) + 7 <= size[0], f"{text!r} does not fit in {size}"
    return card


def noise():
    rng = np.random.default_rng(1993)
    grey = rng.integers(0, 256, (256, 256), dtype=np.uint8)
    alpha = rng.integers(0, 256, (256, 256), dtype=np.uint8)
    return Image.fromarray(np.stack([grey, grey, grey, alpha], axis=2), "RGBA")


def scan():
    pixels = np.zeros((4, 4, 4), dtype=np.uint8)
    pixels[2:, :, 3] = 70
    return Image.fromarray(pixels, "RGBA")


def main():
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    folder = Path(sys.argv[1])
    OUT.mkdir(parents=True, exist_ok=True)
    pictures = {name: layer(folder, source) for name, source in LAYERS.items()}
    pictures["room"] = pictures["room"].convert("RGB")
    letters = layer(folder, LETTERS)
    pictures.update({f"title_{language}": title(letters, language) for language in SOON})
    pictures.update({name: caption(size, text) for name, (size, text) in CAPTIONS.items()})
    pictures.update({"noise": noise(), "scan": scan()})
    for name, picture in pictures.items():
        picture.save(OUT / f"{name}.png", optimize=True)
        print(f"{name}: {picture.width}x{picture.height}, {(OUT / f'{name}.png').stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
