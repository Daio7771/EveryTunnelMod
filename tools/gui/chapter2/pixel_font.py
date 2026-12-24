"""
The block letters of the ending's newspapers (`news_art.py`, `news_scenes.py`): a 5x7 pixel font of our own, proportional, with Spanish
accents, bold (drawn twice, a pixel apart) and italic (the rows leant). Capitals and figures are the skeletons of the wall messages' font.
"""

import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "common"))
from wall_font import GLYPHS as CAPITALS  # noqa: E402

SMALL = {
    "a": "00000 00000 01110 00001 01111 10001 01111", "b": "10000 10000 10110 11001 10001 10001 11110",
    "c": "00000 00000 01110 10000 10000 10001 01110", "d": "00001 00001 01101 10011 10001 10001 01111",
    "e": "00000 00000 01110 10001 11111 10000 01111", "f": "00110 01000 11110 01000 01000 01000 01000",
    "g": "00000 00000 01111 10001 10001 01111 00001 11110", "h": "10000 10000 10110 11001 10001 10001 10001",
    "i": "010 000 010 010 010 010 010", "j": "001 000 001 001 001 001 001 110", ",": "00 00 00 00 00 01 01 10",
    "k": "10000 10000 10010 10100 11000 10100 10010", "l": "010 010 010 010 010 010 001",
    "m": "00000 00000 11010 10101 10101 10001 10001", "n": "00000 00000 11110 10001 10001 10001 10001",
    "o": "00000 00000 01110 10001 10001 10001 01110", "p": "00000 00000 10110 11001 10001 11110 10000 10000",
    "q": "00000 00000 01101 10011 10001 01111 00001 00001", "r": "00000 00000 10110 11001 10000 10000 10000",
    "s": "00000 00000 01111 10000 01110 00001 11110", "t": "01000 01000 11100 01000 01000 01001 00110",
    "u": "00000 00000 10001 10001 10001 10011 01101", "v": "00000 00000 10001 10001 10001 01010 00100",
    "w": "00000 00000 10001 10001 10101 10101 01111", "x": "00000 00000 10001 01010 00100 01010 10001",
    "y": "00000 00000 10001 10001 10001 01111 00001 11110", "z": "00000 00000 11111 00010 00100 01000 11111",
    ":": "0 0 1 0 0 1 0", ";": "00 00 01 00 00 01 10", "(": "001 010 100 100 100 010 001", ")": "100 010 001 001 001 010 100",
    "·": "0 0 0 1 0 0 0", "¿": "00100 00000 00100 01100 10000 10001 01110", "¡": "1 0 1 1 1 1 1",
}
ACCENTS = {"á": ("a", "acute"), "é": ("e", "acute"), "í": ("i", "acute"), "ó": ("o", "acute"), "ú": ("u", "acute"), "ñ": ("n", "tilde"),
           "ü": ("u", "dots"), "Á": ("A", "acute"), "É": ("E", "acute"), "Í": ("I", "acute"), "Ó": ("O", "acute"), "Ú": ("U", "acute"),
           "Ñ": ("N", "tilde"), "Ü": ("U", "dots")}
MARKS = {"acute": ((2, 1), (3, 0)), "tilde": ((1, 1), (2, 0), (3, 1), (4, 0)), "dots": ((1, 0), (3, 0))}
SPACE = 3


def glyph(char):
    """The lit dots of a character, (column, row) with row 0 the top of a capital, and its width."""
    base, mark = ACCENTS.get(char, (char, None))
    rows = (SMALL.get(base) or CAPITALS.get(base) or "").split()
    if not rows:
        return [], SPACE
    dots = [(x, y) for y, row in enumerate(rows) for x, bit in enumerate(row) if bit == "1"]
    left = min(x for x, _ in dots)
    if mark:
        lift = -2 if base.isupper() else 0
        if base == "i":
            dots = [(x, y) for x, y in dots if y > 0]
            left -= 0
        middle = (min(x for x, _ in dots) + max(x for x, _ in dots)) / 2
        shift = round(middle - 2.5)
        dots += [(x + shift, y + lift) for x, y in MARKS[mark]]
    left = min(x for x, _ in dots)
    dots = [(x - left, y) for x, y in dots]
    return dots, max(x for x, _ in dots) + 1


class Face:
    """The font at a size: each of its dots [across] x [down] pixels."""

    def __init__(self, across, down=None, bold=False, italic=False, tight=0):
        self.across, self.down, self.italic, self.gap = max(1, across), max(1, down or across), italic, 1 - tight
        self.extra = (self.across + 1) // 2 if bold else 0

    def advance(self, char):
        return (glyph(char)[1] + self.gap) * self.across + self.extra

    def length(self, text):
        return sum(self.advance(c) for c in text)

    def draw(self, img, x, y, text, fill):
        """[text] on [img] with the top of its capitals at y."""
        pen = ImageDraw.Draw(img)
        x, y = round(x), round(y)
        for char in text:
            for gx, gy in glyph(char)[0]:
                lean = round((6 - gy) * 0.28 * self.across) if self.italic else 0
                px, py = x + gx * self.across + lean, y + gy * self.down
                pen.rectangle((px, py, px + self.across + self.extra - 1, py + self.down - 1), fill=fill)
            x += self.advance(char)

    def mask(self, text, margin=1):
        """The text alone, white on black, with [margin] dots round it."""
        lean = 2 * self.across if self.italic else 0
        img = Image.new("L", (self.length(text) + 2 * margin * self.across + lean, (8 + 2 * margin) * self.down), 0)
        self.draw(img, margin * self.across, margin * self.down, text, 255)
        return img
