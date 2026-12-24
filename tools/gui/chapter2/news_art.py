#!/usr/bin/env python3
"""
The newspapers of the game's ending (`client.Ch2L4NewsView`): three front pages of The Daily News, in English and Spanish, and the table they
lie on under a lamp. Everything is made here from code and looks as Minecraft does: the photographs and the table are scenes of blocks
(`news_scenes.py`, `news_trace.py`) and the type is a pixel font (`pixel_font.py`).

A page is PAGE_W x PAGE_H units, drawn at S pixels to the unit. Its layout is what `core.Ch2L4NewsScript` aims the camera at, so keep the two
together: teasers 14..52, masthead 58..142, headline 170..330, subheadline 334..368, PHOTO, columns from 752; on page 3 the small story that
matters stands in the box BOX. What the story does not fill is filled with columns of blurred letters.

A page comes in two layers, so that the photographs are stored once for both languages: page_<n>.png (paper, pictures, filler) and
text_<n>_<en|es>.png (what can be read, on nothing); tunnel.png is the small story's photograph again, finer, for the camera to close in on. paper.png is the newsprint's grain, a tile the game multiplies over the page. table.png covers
TABLE_W x TABLE_H units centred on the page's middle, seen from EYE, the camera's place when the whole page shows.

Writes (committed) src/main/resources/assets/every_tunnel/textures/gui/news/*.png, and a contact sheet at tools/gui/chapter2/output/news_preview.png
(not committed). About a minute.

Needs Pillow, numpy, scipy and numba. Run (from the repository root):   python3 tools/gui/chapter2/news_art.py [--draft]
"""

import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter
from scipy import ndimage

sys.path.insert(0, str(Path(__file__).resolve().parent))
try:
    import news_scenes  # noqa: E402
    from pixel_font import Face  # noqa: E402
except ModuleNotFoundError as missing:
    raise SystemExit(f"news_art.py also needs {missing.name}: pip install numba scipy")

ROOT = Path(__file__).resolve().parents[3]
OUT = ROOT / "src/main/resources/assets/every_tunnel/textures/gui/news"
PREVIEW = Path(__file__).resolve().parent / "output" / "news_preview.png"

S = 2                                  # pixels to a page unit
BLOCK = 6                              # pixels to a square of the paper's marks
PAGE_W, PAGE_H = 720, 1020
PHOTO = (28, 378, 692, 722)
PHOTO_3 = (28, 378, 692, 678)
BOX = (424, 700, 692, 1004)
TABLE_W, TABLE_H = 3400, 1960          # page units
TABLE_PX = (2048, 1180)
EYE = (0, 893, 2455)                   # the camera over the page's middle: right, down, up (page units), as in core.Ch2L4NewsScript

PAPER = (243, 238, 226)
INK = (30, 27, 29)
GREY = (104, 99, 96)
RED = (172, 26, 30)
NAVY = (20, 38, 84)
GOLD = (222, 160, 38)
GREEN = (24, 104, 74)
ACCENT = {1: RED, 2: (150, 102, 18), 3: GREEN}

TEXT = {
    "en": {
        "date": "MORNING EDITION  ·  CITY AND COUNTY",
        "h1": "NONAME SHUT DOWN FOR GOOD", "s1": "Supervisor Rowan arrested at dawn", "c1": "The Noname Complex this morning.",
        "h2": "A FORTUNE FOR THE SURVIVOR", "s2": "Record settlement for the unnamed scientist", "c2": "The scientist declined to be photographed.",
        "h3": "SPRING FAIR DRAWS RECORD CROWDS", "s3": "Sunshine brings thousands to the old market square", "c3": "Saturday at the fair.",
        "box": "CITY TO SEAL THE TUNNELS",
    },
    "es": {
        "date": "EDICIÓN DE LA MAÑANA  ·  CIUDAD Y COMARCA",
        "h1": "NONAME, CERRADA PARA SIEMPRE", "s1": "El supervisor Rowan, detenido al amanecer", "c1": "El complejo Noname, esta mañana.",
        "h2": "UNA FORTUNA PARA EL SUPERVIVIENTE", "s2": "Indemnización récord para el científico sin nombre", "c2": "El científico no quiso ser fotografiado.",
        "h3": "LA FERIA DE PRIMAVERA BATE RÉCORDS", "s3": "El sol lleva a miles de personas a la plaza del mercado", "c3": "La feria, el sábado.",
        "box": "EL AYUNTAMIENTO TAPIARÁ LOS TÚNELES",
    },
}



def font(face, size, narrow=1.0):
    """The pixel font for type [size] units high: whole pixels to a dot, taller than wide where [narrow] asks."""
    down = max(1, round(size * S * 0.72 / 7 - 0.2))
    return Face(max(1, round(down * narrow)), down, bold="bold" in face, italic="italic" in face)


# --- type -----------------------------------------------------------------------------------------

def set_line(text, face, size, narrow=1.0, tight=0.0):
    """A line of type as a mask at S pixels to the unit, its baseline 0.95 em from the top."""
    f = font(face, size, narrow)
    mask = Image.new("L", (f.length(text) + (2 * f.across if f.italic else 0), round(size * 1.35 * S)), 0)
    f.draw(mask, 0, round(size * 0.95 * S) - 7 * f.down, text, 255)
    return mask


def put(layer, mask, x, y, ink):
    """[mask] in [ink] on the layer, its left at x and its baseline's 0.95 em box at y (units)."""
    layer.paste(Image.new("RGB", mask.size, ink), (round(x * S), round(y * S)), mask)


def halves(text):
    """The text on two lines as even as they go."""
    words = text.split()
    return min(((" ".join(words[:k]), " ".join(words[k:])) for k in range(1, len(words))), key=lambda p: (max(map(len, p)), len(p[0])))


def thirds(text):
    words = text.split()
    cuts = [(a, b) for a in range(1, len(words) - 1) for b in range(a + 1, len(words))]
    return min(((" ".join(words[:a]), " ".join(words[a:b]), " ".join(words[b:])) for a, b in cuts), key=lambda p: max(map(len, p)))


def headline(layer, lines, face, box, ink, biggest, narrow, lead=0.93, centre=False):
    """The lines as big as they fit in the box, squeezed as a tabloid's condensed face."""
    x0, y0, x1, y1 = box
    size = biggest
    while True:
        masks = [set_line(t, face, size, narrow, 0.018) for t in lines]
        if max(m.width for m in masks) <= (x1 - x0) * S and len(lines) * size * lead <= y1 - y0:
            break
        size -= 0.5
    y = y0 + (y1 - y0 - len(lines) * size * lead) / 2 - size * 0.16
    for m in masks:
        put(layer, m, x0 + ((x1 - x0) - m.width / S) / 2 if centre else x0, y, ink)
        y += size * lead


# --- filler: everything one is not meant to read -------------------------------------------------

class Greek:
    """Made-up words, set like a newspaper's and blurred just past reading."""

    def __init__(self, seed):
        self.rng = random.Random(seed)

    def word(self):
        r = self.rng
        return "".join(r.choice("bcdfglmnprstv") + r.choice("aeiou") + (r.choice("nrsl") if r.random() < 0.3 else "") for _ in range(r.randrange(1, 4)))

    def line(self, limit, face):
        words = [self.word()]
        while True:
            longer = words + [self.word()]
            if face.length(" ".join(longer)) > limit:
                return words
            words = longer

    def columns(self, page, box, count, size=10.5, lead=12.4, ink=INK, heads=True, cap=False, rule=True, byline=False, blur=0.8, accent=INK):
        x0, y0, x1, y1 = (v * S for v in box)
        layer = Image.new("L", page.size, 0)
        colour = Image.new("RGB", page.size, ink)
        tint = ImageDraw.Draw(colour)
        face, head, small = font("serif", size), font("serif_bold", size * 1.5), font("sans_bold", size * 0.95)
        gap, lead = 13 * S, lead * S
        width = (x1 - x0 - gap * (count - 1)) / count
        for c in range(count):
            left, y = x0 + c * (width + gap), y0
            until = self.rng.randrange(7, 15)
            if c == 0 and byline:
                small.draw(layer, left, y, " ".join(self.line(width * 0.7, small)).upper(), 235)
                tint.rectangle((left, y, left + width, y + lead), fill=accent)
                y += lead * 1.35
            indent = 0
            if c == 0 and cap:
                big = font("serif_bold", lead * 3.35 / S)
                big.draw(layer, left, y + lead * 0.15, self.rng.choice("LMTRB"), 255)
                tint.rectangle((left, y, left + lead * 2.2, y + lead * 3), fill=accent)
                indent = 3
            while y + lead * 0.9 <= y1:
                if heads and until <= 0 and y + lead * 5 < y1:
                    y += lead * 0.35
                    for _ in range(self.rng.randrange(1, 3)):
                        head.draw(layer, left, y, " ".join(self.line(width * 0.95, head)).capitalize(), 250)
                        y += lead * 1.5
                    until = self.rng.randrange(10, 20)
                    continue
                last = self.rng.random() < 0.10
                push = lead * 2.45 if indent > 0 else 0
                words = self.line((width - push) * (self.rng.uniform(0.35, 0.8) if last else 1.0), face)
                spare = 0 if last or len(words) < 3 else (width - push - face.length("".join(words))) / (len(words) - 1)
                x = left + push
                for w in words:                          # justified, as a column is
                    face.draw(layer, x, y, w, 225)
                    x += face.length(w) + (spare or face.length(" "))
                y += lead
                indent -= 1
                until -= 1
        page.paste(colour, (0, 0), layer.filter(ImageFilter.GaussianBlur(blur * S)))
        if rule:
            pen = ImageDraw.Draw(page)
            for c in range(1, count):
                x = x0 + c * (width + gap) - gap / 2
                pen.line((x, y0, x, y1), fill=(178, 172, 162), width=1)

    def words(self, page, x, y, limit, size, ink, face="sans_bold", blur=1.0, lines=1):
        """A loose line or two of filler."""
        layer = Image.new("L", page.size, 0)
        f = font(face, size)
        for k in range(lines):
            f.draw(layer, x * S, (y + k * size * 1.15) * S, " ".join(self.line(limit * S, f)).capitalize(), 245)
        page.paste(Image.new("RGB", page.size, ink), (0, 0), layer.filter(ImageFilter.GaussianBlur(blur * S)))


# --- print ----------------------------------------------------------------------------------------

def printed(name, units, samples, scale=S):
    """One of the photographs, [units] big, in ink on this paper: no blacker than ink, no whiter than the sheet."""
    img = news_scenes.render(name, round(units[0] * scale), round(units[1] * scale), samples)
    a = np.asarray(img, dtype=float) / 255
    low, high = np.array([20, 17, 20]) / 255, np.array(PAPER) / 255
    a = low + (high * 1.03 - low) * a
    return Image.fromarray((np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8))


def place(page, picture, box, frame=1):
    x0, y0, x1, y1 = (round(v * S) for v in box)
    page.paste(picture.resize((x1 - x0, y1 - y0), Image.LANCZOS) if picture.size != (x1 - x0, y1 - y0) else picture, (x0, y0))
    if frame:
        ImageDraw.Draw(page).rectangle((x0, y0, x1 - 1, y1 - 1), outline=INK, width=frame)


def sheet(seed):
    """Bare newsprint: a little uneven, the back's columns ghosting through."""
    rng = np.random.default_rng(seed)
    w, h = PAGE_W * S, PAGE_H * S
    tone = np.kron(rng.choice((-0.6, -0.2, 0.0, 0.0, 0.2, 0.6), (h // 8, w // 8)), np.ones((8, 8)))
    page = Image.new("RGB", (w, h), PAPER)
    back = Image.new("RGB", (w, h), PAPER)
    Greek(seed + 50).columns(back, (30, 170, 690, 1000), 4, size=11, lead=12.4, blur=2.4)
    page = Image.blend(page, back.transpose(Image.FLIP_LEFT_RIGHT), 0.055)
    a = np.asarray(page, dtype=float) * (1 + 0.022 * tone[..., None])
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))


def folded(page, seed):
    """The marks of having been folded and carried, in steps of BLOCK pixels as everything here: the crease across the middle, a softer one down
    it, and the worn edge of one of the game's own maps."""
    rng = np.random.default_rng(seed)
    w, h = page.size
    bw, bh = w // BLOCK, h // BLOCK
    y, x = np.mgrid[0:bh, 0:bw]
    shade = np.zeros((bh, bw))
    for k, light in ((-1, 0.045), (0, -0.085), (1, -0.03)):
        shade[bh // 2 + k, :] += light
        shade[:, bw // 2 + k] += light * 0.35
    edge = np.minimum(np.minimum(x, bw - 1 - x), np.minimum(y, bh - 1 - y)) + (rng.random((bh, bw)) < 0.45)
    worn = np.select([edge <= 0, edge == 1, edge == 2, edge <= 4], [0.34, 0.2, 0.09, 0.03], 0.0)
    a = np.asarray(page, dtype=float)
    mark = lambda v: np.kron(v, np.ones((BLOCK, BLOCK)))[:h, :w, None]      # noqa: E731
    a = a * (1 + mark(shade)) * (1 - mark(worn) * np.array([0.7, 1.0, 1.6]))
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))


# --- the pages ------------------------------------------------------------------------------------

def shots(draft):
    rays = 4 if draft else 16
    size = lambda b: (b[2] - b[0], b[3] - b[1])     # noqa: E731
    return {
        1: printed("gate", size(PHOTO), rays),
        2: printed("survivor", size(PHOTO), rays),
        3: printed("fair", size(PHOTO_3), rays),
        "tunnel": printed("tunnel", (244, 124), rays, scale=4),
    }


def teaser(photos, name, region, size):
    """A detail of one of the photographs for the strip over the masthead."""
    img = photos[name]
    w, h = img.size
    img = img.crop((round(region[0] * w), round(region[1] * h), round(region[2] * w), round(region[3] * h)))
    return img.resize((size[0] * S, size[1] * S), Image.LANCZOS)


TEASERS = {
    1: ((3, (0.08, 0.26, 0.29, 0.62)), (2, (0.70, 0.05, 0.99, 0.55))),
    2: ((3, (0.42, 0.02, 0.72, 0.52)), (1, (0.70, 0.55, 0.98, 0.98))),
    3: ((2, (0.12, 0.10, 0.42, 0.62)), (1, (0.22, 0.10, 0.52, 0.50))),
}


def base_page(n, photos):
    page = sheet(n)
    pen = ImageDraw.Draw(page)
    greek = Greek(100 + n)

    def bar(x0, y0, x1, y1, ink):
        pen.rectangle((round(x0 * S), round(y0 * S), round(x1 * S) - 1, round(y1 * S) - 1), fill=ink)

    # the strip of teasers and the masthead
    bar(28, 14, 692, 52, ACCENT[n])
    for k, (name, region) in enumerate(TEASERS[n]):
        x = 28 + k * 332
        place(page, teaser(photos, name, region, (76, 38)), (x, 14, x + 76, 52), frame=0)
        greek.words(page, x + 86, 17, 226, 13, (255, 252, 244), lines=2, blur=1.1)
    bar(28, 58, 692, 142, NAVY)
    bar(28, 142, 692, 145, RED)
    name = set_line("THE DAILY NEWS", "serif_bold", 80, 0.905, 0.005)
    put(page, name, 360 - name.width / S / 2, 52, (250, 247, 238))
    bar(28, 164, 692, 165, INK)

    if n < 3:
        place(page, photos[n], PHOTO)
        bar(28, 370, 692, 371, (170, 164, 154))
    else:
        place(page, photos[3], PHOTO_3)

    if n == 1:
        greek.columns(page, (28, 756, 522, 1000), 3, cap=True, byline=True, accent=RED)
        bar(536, 756, 692, 1000, (232, 224, 206))
        bar(536, 756, 692, 780, RED)
        greek.words(page, 546, 760, 130, 13, (255, 252, 244))
        for k in range(4):
            y = 790 + k * 52
            pen.ellipse(((546) * S, (y + 2) * S, (546 + 24) * S, (y + 26) * S), fill=RED)
            greek.columns(page, (578, y, 684, y + 40), 1, size=9.5, lead=11, heads=False, rule=False)
            if k:
                bar(546, y - 6, 682, y - 5.5, (178, 168, 150))
    elif n == 2:
        greek.columns(page, (28, 756, 354, 1000), 2, cap=True, byline=True, accent=ACCENT[2])
        # what the settlement comes to beside the others: bars, and the last one off the scale
        bar(370, 756, 692, 1000, (238, 228, 200))
        bar(370, 756, 692, 759, ACCENT[2])
        greek.words(page, 382, 764, 240, 16, INK, face="serif_bold", blur=1.0)
        for k in range(1, 5):
            bar(382, 965 - k * 38, 680, 965 - k * 38 + 0.5, (204, 192, 162))
        for k, high in enumerate((16, 24, 20, 33, 27, 41, 162)):
            x = 390 + k * 41
            shade = GOLD if k == 6 else (132, 126, 116)
            bar(x, 965 - high, x + 28, 965, shade)
            bar(x + 22, 965 - high, x + 28, 965, tuple(round(c * 0.78) for c in shade))
            greek.words(page, x, 971, 26, 7.5, GREY, blur=0.8)
        bar(382, 965, 680, 966.5, INK)
        greek.words(page, 382, 984, 280, 8, GREY, face="sans", blur=0.8)
    else:
        greek.columns(page, (28, 712, 410, 1004), 3, cap=True, byline=True, accent=GREEN)
        x0, y0, x1, y1 = BOX
        bar(x0, y0, x1, y1, INK)
        bar(x0 + 2, y0 + 2, x1 - 2, y1 - 2, (233, 226, 208))
        bar(x0 + 2, y0 + 2, x1 - 2, y0 + 8, INK)
        greek.columns(page, (x0 + 12, y0 + 236, x1 - 12, y1 - 8), 2, size=9.5, lead=11.2, heads=False)
        place(page, photos["tunnel"], (x0 + 12, y0 + 104, x0 + 256, y0 + 228), frame=0)
    return folded(page, n)


def text_page(n, words):
    """What can be read, in its ink, on nothing."""
    layers = []
    ink = INK

    def layer(paint, colour):
        mask = Image.new("RGB", (PAGE_W * S, PAGE_H * S), (0, 0, 0))
        paint(mask, (255, 255, 255))
        layers.append((mask.getchannel(0), colour))

    layer(lambda to, w: headline(to, halves(words[f"h{n}"]), "serif_bold", (30, 170, 690, 330), w, 92, 0.80), RED if n == 2 else ink)

    def small(to, w):
        sub = words[f"s{n}"]
        size = 29.0
        while (m := set_line(sub, "serif_italic", size, 0.94)).width > 656 * S:
            size -= 0.5
        put(to, m, 31, 351 - size * 0.66, w)
    layer(small, ink)

    def rest(to, w):
        date = set_line(words["date"], "sans_bold", 10.5, 0.95, -0.06)
        put(to, date, 360 - date.width / S / 2, 148.5, w)
        put(to, set_line(words[f"c{n}"], "serif_italic", 14.5, 0.98), 29, (725 if n < 3 else 681), w)
    layer(rest, GREY)
    if n == 3:
        x0, y0, x1, _ = BOX
        lines = thirds(words["box"]) if len(words["box"]) > 26 else halves(words["box"])
        layer(lambda to, w: headline(to, lines, "serif_bold", (x0 + 13, y0 + 12, x1 - 12, y0 + 101), w, 40, 0.86, lead=0.96), ink)
    # The empty parts keep the ink's colour, so that nothing pale creeps in round the letters when the game shrinks them.
    out = Image.new("RGB", (PAGE_W * S, PAGE_H * S), ink)
    alpha = Image.new("L", out.size, 0)
    for mask, colour in layers:
        out.paste(Image.new("RGB", out.size, colour), (0, 0), mask.filter(ImageFilter.MaxFilter(5)).point(lambda v: 255 if v else 0))
        alpha = ImageChops.lighter(alpha, mask)
    out.putalpha(alpha.point(lambda v: round(v * 0.96)))
    return out


def grain():
    """The paper close by: square flecks, light and dark round 1 (the game multiplies by it)."""
    rng = np.random.default_rng(77)
    v = rng.choice((0.9, 0.93, 0.945, 0.945, 0.96, 0.99), (128, 128))
    return Image.fromarray((np.kron(v, np.ones((4, 4))) * 255).astype(np.uint8), "L")


# --- saving ---------------------------------------------------------------------------------------

def save(img, name):
    OUT.mkdir(parents=True, exist_ok=True)
    img.save(OUT / name, optimize=True)


def few_colours(img, important=None):
    """255 colours chosen for the [important] part (the photographs), scattered so that no step shows: a third of the file's size."""
    source = img
    if important:
        parts = [img.crop([round(v * S) for v in box]) for box in important] + [img.resize((400, 566))]
        source = Image.new("RGB", (max(p.width for p in parts), sum(p.height for p in parts)), PAPER)
        y = 0
        for p in parts:
            source.paste(p, (0, y))
            y += p.height
    return img.quantize(palette=source.quantize(255, method=Image.MEDIANCUT, kmeans=1), dither=Image.FLOYDSTEINBERG)


def main():
    draft = "--draft" in sys.argv
    photos = shots(draft)
    bases = {n: base_page(n, photos) for n in (1, 2, 3)}
    texts = {(lang, n): text_page(n, TEXT[lang]) for lang in TEXT for n in (1, 2, 3)}
    for old in list(OUT.glob("*.png")) + list(OUT.glob("*.mcmeta")):
        old.unlink()
    for n, page in bases.items():
        save(few_colours(page, [(28, 14, 692, 52), PHOTO if n < 3 else PHOTO_3] + ([BOX] if n == 3 else [])), f"page_{n}.png")
    for (lang, n), page in texts.items():
        save(page, f"text_{n}_{lang}.png")
    save(few_colours(photos["tunnel"]), "tunnel.png")
    save(grain(), "paper.png")
    save(few_colours(news_scenes.render("table", *TABLE_PX, 4 if draft else 16)), "table.png")

    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    contact = Image.new("RGB", (PAGE_W * 3 + 80, PAGE_H * 2 + 60), (40, 40, 46))
    for row, lang in enumerate(("es", "en")):
        for n in (1, 2, 3):
            whole = bases[n].copy()
            whole.paste(texts[lang, n], (0, 0), texts[lang, n])
            contact.paste(whole.resize((PAGE_W, PAGE_H), Image.LANCZOS), (20 + (n - 1) * (PAGE_W + 20), 20 + row * (PAGE_H + 20)))
    contact.save(PREVIEW)
    for p in sorted(OUT.glob("*.png")):
        print(f"  {p.name:16} {p.stat().st_size // 1024:5} KB")
    print(f"news: {sum(p.stat().st_size for p in OUT.glob('*.png')) // 1024} KB in {OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    sys.exit(main())
