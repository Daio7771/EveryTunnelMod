"""
The project icon (docs/media/logo.png: README and CurseForge) and the mod's own icon (assets/every_tunnel/icon.png,
what a mod list shows): the mouth of a tunnel drawn by hand with the menu logo's chalk brush (logo.py) - a stone arch
between two heaps of stones, the rails going in, a flashlight above - and the picture's colors inverted, so it is dark
strokes on a pale board; only the tunnel's mouth stays dark. No picture or font is read; seeded, so every run is the same.

Run from the repository root:

    python3 tools/gui/common/icon.py            a preview only, in tools/gui/common/output/ (git-ignored)
    python3 tools/gui/common/icon.py --write    writes the two icons (committed)
"""

import math
import random
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import logo  # the chalk brush

ROOT = Path(__file__).resolve().parents[3]
PROJECT_ICON = ROOT / "docs" / "media" / "logo.png"
MOD_ICON = ROOT / "src" / "main" / "resources" / "assets" / "every_tunnel" / "icon.png"
OUT = Path(__file__).resolve().parent / "output"

SIZE = 512
MOD_SIZE = 128
CORNER = 26                 # the board's rounded corners
SEED = 7771
BOARD = 17                  # the board and the chalk, as greys, before the inversion
CHALK = 236

CX = 256
SPRING = 268                # where the arch starts to curve
FOOT = 362                  # where the stones stand
INNER, OUTER = 64, 100      # the arch's two radii


def polar(radius, angle):
    return (CX + radius * math.cos(math.radians(angle)), SPRING + radius * math.sin(math.radians(angle)))


def voussoirs():
    """The stones of the arch and its two legs, as polygons; the keystone stands out above the rest."""
    stones = []
    for a0, a1, outer in ((180, 206, OUTER), (206, 232, OUTER), (232, 256, OUTER), (256, 284, OUTER + 10),
                          (284, 308, OUTER), (308, 334, OUTER), (334, 360, OUTER)):
        ring = [polar(outer, a0 + (a1 - a0) * i / 5) for i in range(6)]
        ring += [polar(INNER, a1 - (a1 - a0) * i / 5) for i in range(6)]
        stones.append(ring)
    step = (FOOT - SPRING) / 3
    for side in (-1, 1):
        x0, x1 = sorted((CX + side * INNER, CX + side * OUTER))
        for i in range(3):
            y = SPRING + i * step
            stones.append([(x0, y), (x1, y), (x1, y + step), (x0, y + step)])
    return stones


def heaps():
    """The loose stones heaped against each side of the arch."""
    left = [(128, 250, 154, 292), (108, 292, 154, 330), (90, 330, 130, 366), (130, 330, 154, 366)]
    stones = []
    for x0, y0, x1, y1 in left:
        for a, b in ((x0, x1), (2 * CX - x1, 2 * CX - x0)):
            stones.append([(a, y0), (b, y0), (b, y1), (a, y1)])
    return stones


def inset(polygon, by):
    """The polygon drawn in towards its middle by `by` pixels, which leaves the mortar between two stones dark."""
    mx = sum(x for x, _ in polygon) / len(polygon)
    my = sum(y for _, y in polygon) / len(polygon)
    out = []
    for x, y in polygon:
        d = math.hypot(x - mx, y - my) or 1.0
        k = max(0.0, d - by) / d
        out.append((mx + (x - mx) * k, my + (y - my) * k))
    return out


def mouth_mask():
    """The opening of the arch, where the dark is."""
    r = INNER - 1
    points = [(CX - r, FOOT + 1)] + [polar(r, a) for a in range(180, 361, 6)] + [(CX + r, FOOT + 1)]
    hi = Image.new("L", (SIZE * 2, SIZE * 2), 0)
    ImageDraw.Draw(hi).polygon([(x * 2, y * 2) for x, y in points], fill=255)
    return np.asarray(hi.resize((SIZE, SIZE), Image.LANCZOS), dtype=np.float32) / 255.0


def drawing(rng, np_rng):
    """The chalk's alpha, 0..1."""
    lines = logo.Chalk(SIZE, SIZE, rng, np_rng)
    hatch = logo.Chalk(SIZE, SIZE, rng, np_rng)
    inside = Image.new("L", (SIZE, SIZE), 0)
    paint = ImageDraw.Draw(inside)

    for stone in voussoirs() + heaps():
        face = inset(stone, 3.5)
        paint.polygon(face, fill=255)
        lines.stroke(face + [face[0]], 3.6, 0.7)
        xs, ys = [x for x, _ in face], [y for _, y in face]
        low, high = min(xs) - (max(ys) - min(ys)), max(xs)
        x = low + rng.uniform(2, 7)
        while x < high:
            hatch.stroke([(x, max(ys) + 2), (x + (max(ys) - min(ys)) + 4, min(ys) - 2)], rng.uniform(2.4, 3.6), 0.6, 1)
            x += rng.uniform(6.0, 8.5)

    # The ground, open where the rails come out
    lines.stroke([(72, 369), (130, 368), (193, 367)], 4.6, 0.8)
    lines.stroke([(319, 367), (380, 368), (440, 369)], 4.6, 0.8)
    # The rails going into the dark, and two sleepers across them
    for side in (-1, 1):
        lines.stroke([(CX + side * 58, 399), (CX + side * 30, 351)], 4.0, 0.6)
        lines.stroke([(CX + side * 46, 399), (CX + side * 22, 353)], 3.4, 0.6)
    for y, half, width in ((366, 37, 4.0), (384, 45, 4.6)):
        lines.stroke([(CX - half, y), (CX + half, y)], width, 0.6)
        lines.stroke([(CX - half + 3, y + 7), (CX + half - 3, y + 7)], width * 0.7, 0.6, 1)

    # The flashlight, lit upwards
    head = [(241, 96), (271, 96), (271, 104), (264, 114), (248, 114), (241, 104), (241, 96)]
    lines.stroke(head, 4.0, 0.5)
    lines.stroke([(242, 104), (270, 104)], 2.6, 0.4, 1)
    lines.stroke([(249, 114), (249, 145), (263, 145), (263, 114)], 4.0, 0.5)
    lines.stroke([(256, 122), (256, 130)], 4.0, 0.3, 1)
    for ray in (((256, 85), (256, 71)), ((243, 89), (235, 77)), ((269, 89), (277, 77))):
        lines.stroke(list(ray), 4.4, 0.4)

    for x, y, r in ((171, 137, 3.8), (189, 151, 2.2), (133, 220, 3.0), (158, 206, 1.8), (349, 162, 3.0), (391, 159, 4.4),
                    (383, 217, 2.8), (427, 232, 3.0), (157, 382, 2.8), (126, 396, 2.0), (368, 394, 3.0), (437, 300, 1.8),
                    (76, 262, 1.8), (318, 128, 1.6)):
        lines.stroke([(x, y), (x + 0.6, y + 0.4)], r * 2, 0.3, 1)

    mask = np.asarray(inside, dtype=np.float32) / 255.0
    grain = np_rng.random((SIZE, SIZE)).astype(np.float32)
    faces = mask * (0.30 + 0.20 * grain)                                  # a dusting over each stone
    strokes = np.asarray(lines.render(), dtype=np.float32)[..., 3] / 255.0
    shading = np.asarray(hatch.render(), dtype=np.float32)[..., 3] / 255.0
    return np.clip(np.maximum.reduce([strokes, shading * mask, faces]), 0.0, 1.0)


def board(np_rng):
    """A wiped blackboard: uneven grey with a few broad marks of the eraser, as greys."""
    def noise(cell):
        small = (np_rng.random((SIZE // cell + 2, SIZE // cell + 2)) * 255).astype(np.uint8)
        return np.asarray(Image.fromarray(small).resize((SIZE, SIZE), Image.BICUBIC), dtype=np.float32) / 255.0

    swipes = Image.new("L", (SIZE, SIZE), 0)
    paint = ImageDraw.Draw(swipes)
    for _ in range(14):
        x, y = np_rng.uniform(-60, SIZE), np_rng.uniform(0, SIZE)
        paint.line([(x, y), (x + np_rng.uniform(80, 240), y + np_rng.uniform(-70, 30))], fill=int(np_rng.uniform(40, 110)),
                   width=int(np_rng.uniform(18, 46)))
    smear = np.asarray(swipes.filter(ImageFilter.GaussianBlur(14)), dtype=np.float32) / 255.0
    return BOARD + 14 * (noise(96) - 0.5) + 8 * (noise(24) - 0.5) + 5 * (noise(1) - 0.5) + 24 * smear * noise(6)


def build(seed=SEED):
    """The icon at SIZE as RGBA."""
    rng = random.Random(seed)
    np_rng = np.random.default_rng(seed)
    alpha = drawing(rng, np_rng)
    ground = board(np_rng)
    grain = np_rng.random((SIZE, SIZE)).astype(np.float32)
    grey = ground * (1.0 - alpha) + CHALK * (0.90 + 0.10 * grain) * alpha
    mouth = mouth_mask()
    picture = (255.0 - grey) * (1.0 - mouth) + grey * mouth              # inverted everywhere but in the tunnel's mouth
    out = np.zeros((SIZE, SIZE, 4), dtype=np.uint8)
    out[..., :3] = np.clip(picture, 0, 255)[..., None]
    corners = Image.new("L", (SIZE * 2, SIZE * 2), 0)
    ImageDraw.Draw(corners).rounded_rectangle([0, 0, SIZE * 2 - 1, SIZE * 2 - 1], CORNER * 2, fill=255)
    out[..., 3] = np.asarray(corners.resize((SIZE, SIZE), Image.LANCZOS))
    return Image.fromarray(out, "RGBA")


def preview():
    """The icon, and below it as small as a list shows it, on a mid grey."""
    OUT.mkdir(exist_ok=True)
    sheet = Image.new("RGBA", (SIZE + 48, SIZE + 136), (96, 96, 96, 255))
    icon = build()
    sheet.alpha_composite(icon, (24, 24))
    sheet.alpha_composite(icon.resize((64, 64), Image.LANCZOS), (SIZE // 2 - 8, SIZE + 52))
    sheet.save(OUT / "icon_preview.png")
    return OUT / "icon_preview.png"


def main():
    if "--write" in sys.argv:
        icon = build()
        icon.save(PROJECT_ICON)
        MOD_ICON.parent.mkdir(parents=True, exist_ok=True)
        icon.resize((MOD_SIZE, MOD_SIZE), Image.LANCZOS).save(MOD_ICON)
        print(f"wrote {PROJECT_ICON.relative_to(ROOT)} and {MOD_ICON.relative_to(ROOT)}")
    else:
        print(f"preview: {preview().relative_to(ROOT)}")


if __name__ == "__main__":
    main()
