"""
Chapter 2 Level 3's Archivist (the Archives' hunter): its model, animations and texture for GeckoLib.

Run after changing anything here (from the repository root):   python3 tools/entity/chapter2/archive_hunter.py

Writes into src/main/resources/assets/every_tunnel/ (committed with the mod):
  geo/entity/archive_hunter.geo.json                bones and cubes (Bedrock geometry, 16 units = 1 block)
  animations/entity/archive_hunter.animation.json   idle, walk, chase, attack (with its wind-up) and stagger
  textures/entity/archive_hunter.png                the skin, box UV, SCALE pixels per unit
  textures/entity/archive_hunter_glowmask.png       the headlamp, drawn at full brightness (client.render.EyesGlowLayer)
  and the entity's name and its death screen texts in Chapter 2's lang part (tools/lang/src/chapter2)
and, in tools/entity/chapter2/output/ (git-ignored): archive_hunter_preview.png (the texture enlarged, and front, side,
wind-up and chase views).

The look (the user's sketch "Maintenance Worker / Operational Residue / Forgotten Employee"): a forgotten maintenance man, as
tall as a player (about 1.9 blocks, its hard hat a little more), broad and tired. A worn dark blue-grey boiler suit patched
over and over, with a pale reflective band at each sleeve and each ankle, a belt of tools, an old company badge on the chest
(employee 0927: the maintenance man of the tape), brown work gloves and boots, a tired weathered face under a dull yellow hard
hat with a headlamp that still burns (the one glowing part, drawn from the glowmask). It carries a heavy wrench in its right
hand: a 3D piece that it raises in its attack. The textures are painted here, in code: the sketch is only a reference.

It walks slowly and heavily, stooped, the head hanging forwards (it is "slow and dull": level.json hunters). The attack lifts
the wrench over its head for [WINDUP] seconds (the brain's `hunters.windupSeconds` must match it) and strikes at that moment;
the stagger after the blow is a still, heavy-breathing stand, facing the player.

Conventions as in hunter.py (whose geometry, packing and preview helpers it follows): the model faces north (-z), rotations are
degrees [x, y, z]; a negative x rotation swings a hanging limb forwards, a positive one leans an upright part forwards;
box UV, LAYOUT x LAYOUT units painted at SCALE pixels per unit. Its right side is -x.
"""

import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('entity', 'lang')
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "lang" / "common"))
import langfiles  # noqa: E402
from observer import draw_model, extent  # noqa: E402
from pale_man import Bone, faces, keys, swing, write_json  # noqa: E402

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "every_tunnel"
OUT = Path(__file__).resolve().parent / "output"
NAME = "archive_hunter"
LAYOUT = 64
SCALE = 4
PX = LAYOUT * SCALE
TEXEL = SCALE // 2                 # the base cloth is painted in half-unit blocks, so that it reads as pixels

STOOP = 6                          # degrees the torso leans while standing
HEAD_DROP = 10                     # and the head hangs forwards (on top of the lean)
WINDUP = 0.3                       # seconds of the attack before the blow lands (level.json hunters.windupSeconds)

# Palette, from the sketch: (base, light, shade)
SUIT = ((58, 60, 74), (76, 78, 94), (38, 40, 52))
SUIT_PATCH = ((84, 80, 76), (102, 98, 92), (64, 60, 58))
BAND = ((142, 138, 128), (170, 166, 154), (104, 100, 94))
SKIN = ((150, 112, 96), (172, 132, 112), (108, 78, 68))
HAIR = ((44, 32, 26), (60, 44, 34), (28, 20, 16))
HAT = ((204, 156, 52), (232, 188, 76), (152, 108, 32))
HAT_SCUFF = ((120, 104, 76), (140, 122, 90), (92, 78, 58))
LEATHER = ((70, 50, 36), (92, 68, 50), (44, 30, 22))
STEEL = ((120, 120, 124), (160, 160, 164), (78, 78, 84))
RUST = (92, 50, 40)
LAMP = (255, 238, 186)
LAMP_RIM = (150, 140, 120)
BADGE = (126, 118, 104)
BADGE_DARK = (66, 60, 52)


# =====================================================================================
# Geometry

def skeleton():
    """Bones and cubes, in model units (y up from the soles, front towards -z). 31 tall, 33 with the hat."""
    b = {}

    def bone(name, parent, pivot, rotation=(0, 0, 0)):
        b[name] = Bone(name, parent, pivot, rotation)

    def cube(bone_name, origin, size, kind, inflate=0.0):
        b[bone_name].cubes.append((list(origin), list(size), kind, inflate))

    bone("root", None, (0, 0, 0))
    for side, x in (("left", 2.0), ("right", -2.0)):
        bone(f"{side}_thigh", "root", (x, 11, 0))
        cube(f"{side}_thigh", (x - 2, 5, -2), (4, 6, 4), "leg")
        bone(f"{side}_shin", f"{side}_thigh", (x, 5, 0))
        cube(f"{side}_shin", (x - 2, 0, -2), (4, 5, 4), "shin")
        cube(f"{side}_shin", (x - 2, 0, -4.5), (4, 2.5, 2.5), "toe")
    bone("torso", "root", (0, 11, 0), (STOOP, 0, 0))
    cube("torso", (-4, 11, -2), (8, 12, 4), "body")
    bone("head", "torso", (0, 23, 0), (HEAD_DROP, 0, 0))
    cube("head", (-4, 23, -4), (8, 8, 8), "head")
    cube("head", (-4.4, 29.0, -4.4), (8.8, 3.2, 8.8), "hat")           # the dome, over the top four rows of the face
    cube("head", (-4.7, 28.8, -7.4), (9.4, 0.8, 3.0), "brim")          # the peak, in front
    cube("head", (-1.5, 29.8, -5.6), (3, 2, 1.2), "lamp")              # the headlamp, on the dome's front
    for side, x in (("left", 6), ("right", -6)):
        bone(f"{side}_arm", "torso", (x, 22.5, 0), (-STOOP, 0, 0))     # hanging straight down
        cube(f"{side}_arm", (x - 2, 17, -2), (4, 5.5, 4), "sleeve")
        bone(f"{side}_forearm", f"{side}_arm", (x, 17, 0))
        cube(f"{side}_forearm", (x - 2, 13.5, -2), (4, 3.5, 4), "forearm")
        bone(f"{side}_hand", f"{side}_forearm", (x, 13.5, 0))
        cube(f"{side}_hand", (x - 2, 10.5, -2), (4, 3, 4), "glove")
    # The wrench, gripped by the right hand: its shaft down along the fist, its jaws at the bottom.
    bone("wrench", "right_hand", (-6, 12, 0))
    cube("wrench", (-6.6, 6.0, -0.6), (1.2, 8.0, 1.2), "shaft")
    cube("wrench", (-7.6, 4.0, -0.6), (3.2, 2.4, 1.2), "jaw_head")
    cube("wrench", (-7.6, 6.4, -0.6), (1.0, 1.4, 1.2), "jaw_tip")
    cube("wrench", (-5.4, 6.4, -0.6), (1.0, 1.4, 1.2), "jaw_tip")
    return b


def box_area(size):
    w, h, d = (math.ceil(s) for s in size)
    return 2 * (w + d), d + h


def pack(bones):
    """Shelf packing of every cube's box UV area (in units); returns {(bone, index): (u, v)}."""
    items = [(bn, i, box_area(c[1])) for bn, bone in bones.items() for i, c in enumerate(bone.cubes)]
    items.sort(key=lambda it: (-it[2][1], -it[2][0]))
    uv, x, y, shelf = {}, 0, 0, 0
    for bn, i, (w, h) in items:
        if x + w > LAYOUT:
            x, y = 0, y + shelf
            shelf = 0
        if y + h > LAYOUT:
            raise SystemExit(f"the Archivist's cubes do not fit in a {LAYOUT}x{LAYOUT} texture")
        uv[(bn, i)] = (x, y)
        x += w
        shelf = max(shelf, h)
    return uv


# =====================================================================================
# Painting

class Painter:
    def __init__(self, rng):
        self.rng = rng
        self.img = Image.new("RGBA", (PX, PX), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (PX, PX), (0, 0, 0, 0))

    def px(self, x, y, c, amount=0):
        d = self.rng.uniform(-amount, amount) if amount else 0
        self.img.putpixel((x, y), tuple(max(0, min(255, int(round(ch + d)))) for ch in c[:3]) + (255,))

    def texel(self, x, y, c, amount=4):
        """One half-unit block of the base cloth at pixel (x, y)."""
        d = self.rng.uniform(-amount, amount) if amount else 0
        col = tuple(max(0, min(255, int(round(ch + d)))) for ch in c[:3]) + (255,)
        for dy in range(TEXEL):
            for dx in range(TEXEL):
                if x + dx < PX and y + dy < PX:
                    self.img.putpixel((x + dx, y + dy), col)

    def fill(self, rect, tone, shade_bottom=0.0, speckle=0.12, amount=5):
        """The rectangle in the palette entry [tone] (base, light, shade): texel by texel, a little lighter and darker here and there."""
        base, light, dark = tone
        x0, y0, x1, y1 = rect
        for y in range(y0, y1, TEXEL):
            for x in range(x0, x1, TEXEL):
                r = self.rng.random()
                low = shade_bottom and (y - y0) / max(1, y1 - y0) > 1 - shade_bottom
                c = dark if low and r < 0.5 else light if r < speckle else dark if r > 1 - speckle else base
                self.texel(x, y, c, amount)

    def patch(self, rect, tone, size=(2, 2)):
        """A mended patch of [size] texels somewhere inside [rect], stitched round the edge."""
        x0, y0, x1, y1 = rect
        w, h = size[0] * TEXEL, size[1] * TEXEL
        if x1 - x0 <= w + TEXEL or y1 - y0 <= h + TEXEL:
            return
        px = x0 + TEXEL * self.rng.randrange(0, (x1 - x0 - w) // TEXEL)
        py = y0 + TEXEL * self.rng.randrange(0, (y1 - y0 - h) // TEXEL)
        for y in range(py, py + h, TEXEL):
            for x in range(px, px + w, TEXEL):
                self.texel(x, y, tone[0], 5)
        for x in range(px, px + w, 2):                              # the stitches
            self.px(x, py, tone[2])
            self.px(x, py + h - 1, tone[2])

    def stain(self, rect, colour, count=2):
        x0, y0, x1, y1 = rect
        for _ in range(count):
            sx = self.rng.randrange(x0, max(x0 + 1, x1 - TEXEL), TEXEL)
            sy = self.rng.randrange(y0, max(y0 + 1, y1 - TEXEL), TEXEL)
            for dx, dy in ((0, 0), (TEXEL, 0), (0, TEXEL)):
                if x0 <= sx + dx < x1 and y0 <= sy + dy < y1:
                    self.texel(sx + dx, sy + dy, colour, 10)


def paint(p, kind, rects):
    rng = p.rng
    S = SCALE
    if kind == "body":
        for name, r in rects.items():
            p.fill(r, SUIT, shade_bottom=0.2 if name in ("north", "south", "east", "west") else 0)
            p.stain(r, RUST, 1)
        x0, y0, x1, y1 = rects["north"]                              # 8 x 12 units, the front
        cx = (x0 + x1) // 2
        for y in range(y0 + 2 * S, y1 - 2 * S):                      # the zip, down the middle
            p.px(cx, y, SUIT[2])
            p.px(cx + 1, y, (96, 98, 110))
        for x in range(x0, x1):                                      # the shoulder yoke and the collar
            p.px(x, y0, SUIT[2])
            p.px(x, y0 + 1, SUIT[2])
        for x in range(x0 + 2 * S, x1 - 2 * S):
            p.px(x, y0 + 2, (100, 98, 96))
        for sx in (x0 + 1 * S, x1 - 2 * S):                          # the braces, to the belt
            for y in range(y0, y0 + 9 * S):
                p.px(sx, y, SUIT[2])
                p.px(sx + 1, y, (46, 42, 40))
        # The belt, at the waist, with its pouches and a hanging tool.
        by = y1 - 2 * S - 1
        for y in range(by, by + 2 * S):
            for x in range(x0, x1):
                p.px(x, y, LEATHER[0] if y % 4 else LEATHER[2], 3)
        for x in range(cx - 3, cx + 3):                              # the buckle
            for y in range(by + 1, by + 2 * S - 1):
                p.px(x, y, STEEL[1] if (x + y) % 5 else STEEL[0], 4)
        for px0 in (x0 + 1 * S, x1 - 3 * S):                         # two pouches
            for y in range(by + 2 * S, by + 4 * S):
                for x in range(px0, px0 + 2 * S):
                    p.px(x, y, LEATHER[0], 4)
            for x in range(px0, px0 + 2 * S):
                p.px(x, by + 2 * S, LEATHER[2])
        # The badge, on the chest, on its clip: a card 4.5 x 3 units with a bar and the number 0927.
        bx, byy = x0 + 11, y0 + 5 * S
        bw = 18
        for y in range(byy - 6, byy):                                # the lanyard
            p.px(bx + bw // 2, y, (30, 30, 36))
        for y in range(byy, byy + 3 * S + 1):
            for x in range(bx, bx + bw):
                p.px(x, y, BADGE, 3)
        for x in range(bx, bx + bw):
            p.px(x, byy, BADGE_DARK)
            p.px(x, byy + 3 * S, BADGE_DARK)
        for y in range(byy, byy + 3 * S + 1):
            p.px(bx, y, BADGE_DARK)
            p.px(bx + bw - 1, y, BADGE_DARK)
        for x in range(bx + 2, bx + bw - 2):                         # a header bar
            p.px(x, byy + 2, BADGE_DARK)
            p.px(x, byy + 3, BADGE_DARK)
        digits = {"0": ("111", "101", "101", "101", "111"), "9": ("111", "101", "111", "001", "111"),
                  "2": ("111", "001", "111", "100", "111"), "7": ("111", "001", "001", "001", "001")}
        for n, ch in enumerate("0927"):
            for gy, row in enumerate(digits[ch]):
                for gx, bit in enumerate(row):
                    if bit == "1":
                        p.px(bx + 2 + n * 4 + gx, byy + 6 + gy, BADGE_DARK)
        p.patch(rects["north"], SUIT_PATCH, (3, 2))
        p.patch(rects["south"], SUIT_PATCH, (3, 3))
        sx0, sy0, sx1, sy1 = rects["south"]                          # the back's belt, plain
        for y in range(by - rects["north"][1] + sy0, by - rects["north"][1] + sy0 + 2 * S):
            for x in range(sx0, sx1):
                p.px(x, y, LEATHER[0] if y % 4 else LEATHER[2], 3)
    elif kind == "leg":
        for name, r in rects.items():
            p.fill(r, SUIT, shade_bottom=0.15)
            p.stain(r, RUST, 1)
        p.patch(rects["north"], SUIT_PATCH, (2, 2))
        p.patch(rects["east"], SUIT_PATCH, (2, 2))
    elif kind == "shin":
        for name, r in rects.items():
            p.fill(r, SUIT, shade_bottom=0.1)
            x0, y0, x1, y1 = r
            if name in ("north", "south", "east", "west"):
                for y in range(y0 + 1 * S, y0 + 2 * S):                # a reflective band at the ankle...
                    for x in range(x0, x1):
                        c = BAND[0] if (x // TEXEL + y // TEXEL) % 5 else BAND[2]
                        p.px(x, y, c, 6)
                for y in range(y0 + 2 * S, y1):                        # ...and the boot under it
                    for x in range(x0, x1):
                        p.px(x, y, LEATHER[0] if rng.random() > 0.15 else LEATHER[2], 5)
                p.stain(r, RUST, 1)
            else:
                p.fill(r, LEATHER)
    elif kind == "toe":
        for name, r in rects.items():
            p.fill(r, LEATHER, speckle=0.2)
            if name == "north":
                x0, y0, x1, y1 = r
                for x in range(x0, x1):
                    p.px(x, y1 - 1, LEATHER[2])
    elif kind == "sleeve":
        for name, r in rects.items():
            p.fill(r, SUIT, shade_bottom=0.1)
        p.patch(rects["north"], SUIT_PATCH, (2, 2))
        p.patch(rects["west"], SUIT_PATCH, (2, 2))
        p.patch(rects["east"], SUIT_PATCH, (2, 2))
    elif kind == "forearm":
        for name, r in rects.items():
            p.fill(r, SUIT)
            x0, y0, x1, y1 = r
            if name in ("north", "south", "east", "west"):
                for y in range(y0 + 1 * S, y1):                        # the reflective band at the wrist
                    for x in range(x0, x1):
                        c = BAND[0] if (x // TEXEL + y // TEXEL) % 5 else BAND[2]
                        p.px(x, y, c, 6)
            else:
                p.fill(r, SUIT)
        p.stain(rects["north"], RUST, 1)
    elif kind == "glove":
        for name, r in rects.items():
            p.fill(r, LEATHER, speckle=0.2)
        for name in ("north", "south", "east", "west"):                # the knuckles and the cuff's seam
            x0, y0, x1, y1 = rects[name]
            for x in range(x0, x1, S):
                p.px(x, y0, LEATHER[2])
                p.px(x + 1, y0, LEATHER[2])
    elif kind == "head":
        for name, r in rects.items():
            if name in ("north",):
                continue
            p.fill(r, SKIN if name == "down" else HAIR)
        # The sides and the back: dark short hair, the ears showing a little.
        for name in ("east", "west"):
            x0, y0, x1, y1 = rects[name]
            for y in range(y0 + 4 * S, y1):
                for x in range(x0 + 2 * S, x0 + 5 * S):
                    p.texel(x - (x - x0) % TEXEL, y - (y - y0) % TEXEL, SKIN[0], 6)
        # The face, drawn like a Minecraft one (chunky square pixels, eyes with the white outside and the iris towards the nose, a nose, a flat
        # mouth) but on a 16 x 16 grid of half-unit pixels for more detail. The hat covers its top four rows (the dome) and its peak shades the fifth.
        x0, y0, x1, y1 = rects["north"]
        p.fill((x0, y0, x1, y1), SKIN, speckle=0.1, amount=4)

        def cell(cx, cy, colour, amount=3):
            p.texel(x0 + cx * TEXEL, y0 + cy * TEXEL, colour, amount)

        for cx in range(16):
            for cy in range(4):
                cell(cx, cy, HAIR[0], 6)                             # under the hat
            cell(cx, 4, SKIN[2], 4)                                  # the peak's shadow
        for cy in range(4, 10):                                      # the sideburns
            for cx in (0, 1, 14, 15):
                cell(cx, cy, HAIR[0] if cy < 8 else HAIR[1], 6)
        for first in (2, 10):                                        # the eyes, one each side of the nose (the iris towards it)
            inner = first == 2
            for k in range(4):
                cell(first + k, 7, HAIR[0], 4)                       # the brow
                cell(first + k, 8, SKIN[2], 3)                       # the heavy lid
                cell(first + k, 11, (122, 90, 86), 4)                # the bag under it
                white = (k < 2) if inner else (k >= 2)
                for cy in (9, 10):
                    cell(first + k, cy, (192, 184, 168) if white else (44, 36, 34), 3)
            glint = first + (2 if inner else 1)
            cell(glint, 9, (126, 116, 104), 2)                       # a dull glint in the iris
        for cy in range(9, 13):                                      # the nose
            cell(7, cy, SKIN[1], 3)
            cell(8, cy, SKIN[1], 3)
        for cy in (11, 12):
            cell(6, cy, SKIN[2], 3)
            cell(9, cy, SKIN[2], 3)
        cell(7, 12, (110, 74, 66), 3)
        cell(8, 12, (110, 74, 66), 3)
        for cx in range(5, 11):                                      # a flat mouth, its lower lip a little redder
            cell(cx, 13, (88, 56, 52), 3)
        for cx in range(6, 10):
            cell(cx, 14, (150, 100, 92), 3)
        for cy in (12, 13):                                          # lines of age, at the cheeks
            cell(2, cy, SKIN[2], 3)
            cell(13, cy, SKIN[2], 3)
        for cy in range(12, 16):                                     # a few days of stubble
            for cx in range(2, 14):
                if (cy == 13 and 5 <= cx <= 10) or (cy == 14 and 6 <= cx <= 9) or (cy == 12 and 6 <= cx <= 9):
                    continue
                if rng.random() < 0.25:
                    cell(cx, cy, (92, 66, 56), 6)
        for cx in range(0, 16):
            cell(cx, 15, SKIN[2], 5)                                 # the shade of the jaw
    elif kind == "hat":
        for name, r in rects.items():
            p.fill(r, HAT, shade_bottom=0.3 if name != "up" else 0, speckle=0.15)
            p.stain(r, HAT_SCUFF[0], 2)
            x0, y0, x1, y1 = r
            if name in ("north", "south", "east", "west"):
                for x in range(x0, x1):                              # the rim's edge
                    p.px(x, y1 - 1, HAT[2], 4)
        x0, y0, x1, y1 = rects["up"]                                 # the ridge along the top, scuffed
        cx = (x0 + x1) // 2
        for y in range(y0, y1):
            for dx in (-2, -1, 0, 1):
                p.px(cx + dx, y, HAT[1] if rng.random() > 0.3 else HAT[0], 6)
        for name in ("up", "north"):
            r = rects[name]
            for _ in range(3):                                       # grey, rubbed-through patches
                sx = rng.randrange(r[0], max(r[0] + 1, r[2] - S))
                sy = rng.randrange(r[1], max(r[1] + 1, r[3] - S))
                for dx in range(0, S + rng.randrange(0, S)):
                    for dy in range(0, S // 2 + rng.randrange(0, S // 2)):
                        if sx + dx < r[2] and sy + dy < r[3]:
                            p.px(sx + dx, sy + dy, HAT_SCUFF[0], 6)
    elif kind == "brim":
        for name, r in rects.items():
            p.fill(r, HAT, shade_bottom=0.0, speckle=0.18)
            p.stain(r, HAT_SCUFF[0], 1)
    elif kind == "lamp":
        for name, r in rects.items():
            x0, y0, x1, y1 = r
            for y in range(y0, y1):
                for x in range(x0, x1):
                    p.px(x, y, LAMP_RIM, 4)
        x0, y0, x1, y1 = rects["north"]                              # the lens: 3 x 2 units, the whole front but the rim
        for y in range(y0 + 1, y1 - 1):
            for x in range(x0 + 1, x1 - 1):
                p.px(x, y, LAMP, 3)
                p.glow.putpixel((x, y), LAMP + (255,))
    elif kind in ("shaft", "jaw_head", "jaw_tip"):
        for name, r in rects.items():
            p.fill(r, STEEL, speckle=0.25)
            p.stain(r, RUST, 1)
            if kind == "shaft":
                x0, y0, x1, y1 = r
                for y in range(y0, y1):
                    p.px(x0, y, STEEL[2])
                    p.px(x1 - 1, y, STEEL[2])


def texture(bones, uv):
    p = Painter(random.Random("archive-hunter-skin-1"))
    for bn, bone in bones.items():
        for i, (origin, size, kind, inflate) in enumerate(bone.cubes):
            paint(p, kind, faces(*uv[(bn, i)], size, SCALE))
    return p.img, p.glow


# =====================================================================================
# Files

def geo(bones, uv):
    out = []
    for bn, bone in bones.items():
        entry = {"name": bn, "pivot": bone.pivot}
        if bone.parent:
            entry["parent"] = bone.parent
        if any(bone.rotation):
            entry["rotation"] = bone.rotation
        cubes = [{"origin": o, "size": s, "uv": list(uv[(bn, i)]), **({"inflate": inf} if inf else {})}
                 for i, (o, s, _, inf) in enumerate(bone.cubes)]
        if cubes:
            entry["cubes"] = cubes
        out.append(entry)
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.{NAME}", "texture_width": LAYOUT, "texture_height": LAYOUT,
                        "visible_bounds_width": 2, "visible_bounds_height": 3, "visible_bounds_offset": [0, 1, 0]},
        "bones": out}]}


def animations():
    A = {}
    rest_arm = (-STOOP, 0, 0)
    # --- idle: it stands and breathes; now and then the head turns slowly, as if it forgot what it was doing ---
    A[f"animation.{NAME}.idle"] = {"loop": True, "animation_length": 4.0, "bones": {
        "torso": {"rotation": swing(4.0, 1.2, offset=(STOOP, 0, 0))},
        "head": {"rotation": keys((0, [HEAD_DROP, 0, 0]), (1.4, [HEAD_DROP, 0, 0]), (2.0, [HEAD_DROP - 2, -16, 4]),
                                  (2.9, [HEAD_DROP - 2, -16, 4]), (3.5, [HEAD_DROP, 0, 0]), (4.0, [HEAD_DROP, 0, 0]))},
        "left_arm": {"rotation": swing(4.0, 2.0, 1.0, offset=rest_arm)},
        "right_arm": {"rotation": swing(4.0, 1.0, 1.0, offset=rest_arm)},
        "wrench": {"rotation": swing(4.0, 3.0, 2.0, axis=2)},
    }}
    # --- walk: slow, heavy, a little stooped; the wrench arm barely swings ---
    walk = 1.4
    A[f"animation.{NAME}.walk"] = {"loop": True, "animation_length": walk, "bones": {
        "left_thigh": {"rotation": swing(walk, 22)},
        "right_thigh": {"rotation": swing(walk, 22, math.pi)},
        "left_shin": {"rotation": swing(walk, 16, -math.pi / 2, offset=(14, 0, 0))},
        "right_shin": {"rotation": swing(walk, 16, math.pi / 2, offset=(14, 0, 0))},
        "left_arm": {"rotation": swing(walk, 14, math.pi, offset=rest_arm)},
        "right_arm": {"rotation": swing(walk, 6, offset=rest_arm)},
        "torso": {"rotation": swing(walk, 2.0, math.pi / 2, offset=(STOOP, 0, 0), axis=2)},
        "head": {"rotation": swing(walk / 2, 2.5, offset=(HEAD_DROP, 0, 0))},
        "root": {"position": swing(walk / 2, 0.45, offset=(0, -0.3, 0), axis=1)},
        "wrench": {"rotation": swing(walk, 5, 1.0, axis=2)},
    }}
    # --- chase: faster, leaning in, the wrench held up before it ---
    chase = 0.9
    lean = 16
    A[f"animation.{NAME}.chase"] = {"loop": True, "animation_length": chase, "bones": {
        "torso": {"rotation": keys((0, [lean, 0, 0]))},
        "head": {"rotation": swing(chase / 2, 3, offset=(HEAD_DROP - 6, 0, 0))},
        "left_thigh": {"rotation": swing(chase, 36, offset=(-6, 0, 0))},
        "right_thigh": {"rotation": swing(chase, 36, math.pi, offset=(-6, 0, 0))},
        "left_shin": {"rotation": swing(chase, 28, -math.pi / 2, offset=(26, 0, 0))},
        "right_shin": {"rotation": swing(chase, 28, math.pi / 2, offset=(26, 0, 0))},
        "left_arm": {"rotation": swing(chase, 24, math.pi, offset=(-lean + 8, 0, 0))},
        "right_arm": {"rotation": swing(chase, 6, offset=(-70, 0, 12))},
        "right_forearm": {"rotation": keys((0, [-50, 0, 0]))},
        "root": {"position": swing(chase / 2, 0.6, offset=(0, -0.6, 0), axis=1)},
    }}
    # --- attack: [WINDUP] s raising the wrench over its head and leaning back, then the blow (at WINDUP), then it recovers ---
    w = WINDUP
    A[f"animation.{NAME}.attack"] = {"loop": False, "animation_length": round(w + 0.4, 3), "bones": {
        "torso": {"rotation": keys((0, [STOOP, 0, 0]), (w * 0.8, [-8, 0, -4]), (w, [-10, 0, -4]), (w + 0.1, [26, 0, 2]), (w + 0.4, [STOOP, 0, 0]))},
        "head": {"rotation": keys((0, [HEAD_DROP, 0, 0]), (w, [HEAD_DROP - 18, 0, 0]), (w + 0.1, [HEAD_DROP + 10, 0, 0]), (w + 0.4, [HEAD_DROP, 0, 0]))},
        "right_arm": {"rotation": keys((0, [-STOOP, 0, 0]), (w * 0.5, [-70, 0, 14]), (w, [-168, 0, 14]),
                                       (w + 0.1, [-48, 0, 0]), (w + 0.4, [-STOOP, 0, 0]))},
        "right_forearm": {"rotation": keys((0, [0, 0, 0]), (w, [-34, 0, 0]), (w + 0.1, [-10, 0, 0]), (w + 0.4, [0, 0, 0]))},
        "wrench": {"rotation": keys((0, [0, 0, 0]), (w, [-30, 0, 0]), (w + 0.1, [25, 0, 0]), (w + 0.4, [0, 0, 0]))},
        "left_arm": {"rotation": keys((0, [-STOOP, 0, 0]), (w, [-30, 0, -14]), (w + 0.1, [-50, 0, -6]), (w + 0.4, [-STOOP, 0, 0]))},
        "left_thigh": {"rotation": keys((0, [0, 0, 0]), (w + 0.1, [-14, 0, 0]), (w + 0.4, [0, 0, 0]))},
        "right_thigh": {"rotation": keys((0, [0, 0, 0]), (w + 0.1, [16, 0, 0]), (w + 0.4, [0, 0, 0]))},
    }}
    # --- stagger: after the blow, still and facing the player, hunched, breathing hard, swaying on its feet ---
    A[f"animation.{NAME}.stagger"] = {"loop": True, "animation_length": 2.0, "bones": {
        "torso": {"rotation": swing(2.0, 2.5, offset=(STOOP + 14, 0, 0))},
        "head": {"rotation": swing(2.0, 3.0, 0.5, offset=(HEAD_DROP + 8, 0, 0))},
        "left_arm": {"rotation": swing(2.0, 3.0, 1.0, offset=(-STOOP - 8, 0, 0))},
        "right_arm": {"rotation": swing(2.0, 2.0, 1.0, offset=(-STOOP - 14, 0, 6))},
        "wrench": {"rotation": swing(2.0, 6.0, 2.0, axis=2)},
        "left_thigh": {"rotation": keys((0, [-6, 0, 0]))},
        "right_thigh": {"rotation": keys((0, [8, 0, 0]))},
        "left_shin": {"rotation": keys((0, [8, 0, 0]))},
        "root": {"position": swing(2.0, 0.25, 0.5, offset=(0, -0.6, 0), axis=1)},
    }}
    return {"format_version": "1.8.0", "animations": A, "geckolib_format_version": 2}


# =====================================================================================
# Preview

def posed(rotations):
    b = skeleton()
    for name, rot in rotations.items():
        b[name].rotation = list(rot)
    return b


def write_preview(bones, uv, tex):
    shown = 2
    small = tex.resize((LAYOUT * 2, LAYOUT * 2), Image.NEAREST)           # draw_model reads 2 pixels per unit
    straight = posed({name: (0, 0, 0) for name in bones})
    windup = posed({"torso": (-10, 0, 0), "head": (HEAD_DROP - 18, 0, 0), "right_arm": (-168, 0, 14), "right_forearm": (-34, 0, 0),
                    "wrench": (-30, 0, 0), "left_arm": (-30, 0, 0)})
    chase = posed({"torso": (16, 0, 0), "head": (HEAD_DROP - 6, 0, 0), "left_thigh": (-40, 0, 0), "right_thigh": (24, 0, 0),
                   "left_shin": (50, 0, 0), "right_shin": (20, 0, 0), "left_arm": (8, 0, 0), "right_arm": (-70, 0, 12),
                   "right_forearm": (-50, 0, 0)})
    views = (("front", straight, "front"), ("side, front to the right", straight, "side"),
             ("wind-up, side", windup, "side"), ("chase, side", chase, "side"))
    h = 400
    sheet = Image.new("RGB", (PX * shown + len(views) * 220 + 40, max(h, PX * shown) + 20), (46, 48, 56))
    sheet.paste(tex.resize((PX * shown, PX * shown), Image.NEAREST).convert("RGB"), (10, 10))
    d = ImageDraw.Draw(sheet)
    for n, (label, pose, view) in enumerate(views):
        ox = PX * shown + 30 + n * 220
        d.text((ox, 10), label, fill=(220, 220, 220))
        base = h - 10
        d.line((ox, base, ox + 200, base), fill=(110, 110, 110))
        for blocks in (1, 1.95, 2.5):                              # a block, the hitbox, and a maze's recess ceiling-ish
            y = base - blocks * 160
            d.line((ox, y, ox + 200, y), fill=(80, 70, 70))
            d.text((ox + 170, y - 12), f"{blocks}", fill=(120, 110, 110))
        draw_model(sheet, pose, uv, small, ox + 100, base, view)
    OUT.mkdir(exist_ok=True)
    sheet.save(OUT / "archive_hunter_preview.png")


def main():
    bones = skeleton()
    uv = pack(bones)
    tex, glow = texture(bones, uv)
    write_json(ASSETS / "geo" / "entity" / f"{NAME}.geo.json", geo(bones, uv))
    write_json(ASSETS / "animations" / "entity" / f"{NAME}.animation.json", animations())
    (ASSETS / "textures" / "entity").mkdir(parents=True, exist_ok=True)
    tex.save(ASSETS / "textures" / "entity" / f"{NAME}.png")
    glow.save(ASSETS / "textures" / "entity" / f"{NAME}_glowmask.png")
    write_preview(bones, uv, tex)
    langfiles.update("chapter2", "en_us", {
        "entity.every_tunnel.archive_hunter": "The Archivist",
        "death.every_tunnel.archivist": "The Archivist",
        "death.every_tunnel.archivist.tip": "It is slow and half blind. Walk away the moment it raises the wrench, and stand still in the maze's recesses.",
    })
    langfiles.update("chapter2", "es_es", {
        "entity.every_tunnel.archive_hunter": "El Archivista",
        "death.every_tunnel.archivist": "El Archivista",
        "death.every_tunnel.archivist.tip": "Es lento y casi ciego. Aléjate en cuanto levante la llave inglesa y quédate quieto en los huecos del laberinto.",
    })
    e = extent(bones)
    print(f"Archivist: {len(bones)} bones, {sum(len(b.cubes) for b in bones.values())} cubes, "
          f"{len(animations()['animations'])} animations; {e['y'][1] / 16:.2f} blocks tall with the hat")


if __name__ == "__main__":
    sys.exit(main())
