"""
The newspapers' photographs and their table, built as Minecraft would: blocks and player-shaped figures (with the mod's own skins and patrol car)
rendered by `news_trace.py`. The works' gate being welded shut, the man in the white coat at a window over the city, the spring fair, the tunnel
half bricked up, and the table with its lamp. Every block texture is painted here (16 texels a block); none is taken from the game.

`render(name, width, height, samples)` gives a picture. A look at one:  python3 tools/gui/chapter2/news_scenes.py <name> <file> <w> <h> <samples>
"""

import math
import random
import sys
import time
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(ROOT / "tools"))
import toolpaths  # noqa: E402
toolpaths.use("entity", "lang")
sys.path.insert(0, str(ROOT / "tools" / "entity" / "chapter2"))
import news_trace  # noqa: E402
import police_car  # noqa: E402
from pixel_font import Face  # noqa: E402

SKINS = ROOT / "src/main/resources/assets/every_tunnel/textures/entity"
LIT = 128                              # a texel with this alpha shines by itself


# --- textures -------------------------------------------------------------------------------------

def speckle(colour, spread, seed, w=16, h=16):
    """A block's face of one colour, every texel a little its own."""
    rng = np.random.default_rng(seed)
    shade = rng.choice((-1.0, -0.5, 0.0, 0.0, 0.5, 1.0), size=(h, w))[..., None] * spread
    rgb = np.clip(np.array(colour, float)[None, None] + shade, 0, 255)
    return np.dstack([rgb, np.full((h, w), 255.0)])


def bricks(colour, mortar, spread, seed, long=8, high=4):
    t = speckle(colour, spread, seed)
    for y in range(16):
        row = y // high
        for x in range(16):
            if y % high == high - 1 or (x + row * long // 2) % long == long - 1:
                t[y, x, :3] = np.array(mortar) + (t[y, x, :3] - np.array(colour)) * 0.4
    return t


def planks(colour, seed):
    t = speckle(colour, 9, seed)
    rng = random.Random(seed)
    for board in range(4):
        y = board * 4
        t[y:y + 4, :, :3] *= rng.uniform(0.92, 1.07)
        t[y + 3, :, :3] *= 0.68
        t[y:y + 3, rng.randrange(2, 14), :3] *= 0.72
    for _ in range(14):
        x, y = rng.randrange(13), rng.randrange(4) * 4 + rng.randrange(3)
        t[y, x:x + 3, :3] *= 0.85
    return np.clip(t, 0, 255)


def cobble(colour, seed):
    rng = np.random.default_rng(seed)
    pts = rng.uniform(0, 16, (9, 2))
    tone = rng.uniform(0.8, 1.18, 9)
    y, x = np.mgrid[0:16, 0:16]
    d = np.stack([np.hypot((x - px + 8) % 16 - 8, (y - py + 8) % 16 - 8) for px, py in pts])
    order = np.sort(d, 0)
    t = speckle(colour, 8, seed)
    t[..., :3] *= tone[np.argmin(d, 0)][..., None]
    t[order[1] - order[0] < 0.9, :3] *= 0.6
    return np.clip(t, 0, 255)


def leaves(colour, seed):
    t = speckle(colour, 30, seed)
    holes = np.random.default_rng(seed + 1).random((16, 16)) < 0.16
    t[holes, 3] = 0
    return t


def stripes(one, other, seed):
    t = speckle(one, 7, seed)
    t[:, 8:] = speckle(other, 7, seed + 1)[:, 8:]
    return t


def framed(inner, frame, seed, w=16, h=16, edge=1, bars=()):
    """A flat panel in a frame: windows, lanterns. [bars] are columns of frame across it."""
    t = speckle(inner, 5, seed, w, h)
    rim = speckle(frame, 6, seed + 1, w, h)
    cover = np.zeros((h, w), bool)
    cover[:edge], cover[-edge:], cover[:, :edge], cover[:, -edge:] = True, True, True, True
    for x in bars:
        cover[:, x] = True
    cover[h // 3, :] |= bool(bars)
    cover[2 * h // 3, :] |= bool(bars)
    t[cover] = rim[cover]
    return t


def shine(t, where=None):
    t[where if where is not None else slice(None), ..., 3] = LIT
    return t


def writing(text, ink, paper, width, height, dot=1, bold=False):
    """A sign: pixel letters in the middle of a plate."""
    t = speckle(paper, 4, len(text), width, height)
    face = Face(dot, bold=bold)
    mask = Image.new("L", (width, height), 0)
    face.draw(mask, (width - face.length(text)) // 2, (height - 7 * dot) // 2, text, 255)
    t[np.asarray(mask) > 0, :3] = ink
    return t


def leaf_of_gate(seed):
    """One leaf of the works' iron door: plates, rivets, rust running down."""
    t = speckle((128, 130, 132), 10, seed, 24, 40)
    rng = random.Random(seed)
    for y in range(0, 40, 10):
        t[y, :, :3] *= 0.55
        t[y + 1, :, :3] *= 1.18
        for x in (2, 8, 15, 21):
            t[y + 3, x, :3] = (70, 66, 64)
    t[:, (0, 23), :3] *= 0.5
    for _ in range(26):
        x, y, n = rng.randrange(1, 23), rng.randrange(0, 36), rng.randrange(1, 7)
        t[y:y + n, x, :3] = np.array((132, 78, 46)) * rng.uniform(0.75, 1.1)
    return np.clip(t, 0, 255)


def windows(seed):
    """A tower's side: four windows to the block, some of them lit."""
    t = speckle((52, 46, 66), 4, seed)
    rng = random.Random(seed)
    for wy in (2, 10):
        for wx in (2, 10):
            if rng.random() < 0.45:
                t[wy:wy + 4, wx:wx + 4, :3] = rng.choice(((255, 214, 130), (255, 236, 180), (190, 220, 255)))
                t[wy:wy + 4, wx:wx + 4, 3] = LIT
            else:
                t[wy:wy + 4, wx:wx + 4, :3] = (30, 30, 48)
    return t


WOOL = {"red": (170, 40, 36), "white": (232, 232, 228), "blue": (52, 72, 170), "yellow": (240, 196, 40), "green": (86, 140, 42),
        "pink": (232, 130, 160), "orange": (232, 118, 30), "black": (30, 28, 32), "brown": (112, 72, 42), "grey": (90, 92, 98),
        "cyan": (30, 140, 150), "purple": (122, 52, 170)}


def textures():
    """Every texture the scenes use, by name."""
    out = {name: speckle(c, 9, 11 + k) for k, (name, c) in enumerate(WOOL.items())}
    out.update({
        "bricks": bricks((150, 82, 64), (170, 160, 150), 16, 1), "stone_bricks": bricks((124, 124, 126), (84, 84, 86), 12, 2, 16, 8),
        "mossy": bricks((108, 122, 90), (72, 84, 62), 16, 3, 16, 8), "stone": speckle((128, 128, 130), 10, 4),
        "dark_stone": bricks((66, 66, 72), (44, 44, 50), 9, 5, 16, 8), "cobble": cobble((126, 124, 122), 6), "gravel": cobble((132, 122, 114), 7),
        "dirt": speckle((126, 90, 64), 20, 8), "grass": speckle((100, 160, 58), 22, 9), "sand": speckle((214, 196, 150), 14, 10),
        "leaves": leaves((62, 122, 40), 12), "log": planks((104, 80, 48), 13).transpose(1, 0, 2), "oak": planks((172, 138, 84), 14),
        "spruce": planks((122, 86, 50), 15), "dark_oak": planks((76, 52, 32), 16), "iron": speckle((206, 206, 208), 8, 17),
        "black_iron": speckle((52, 52, 58), 8, 18), "quartz": speckle((236, 232, 224), 4, 19), "white_wall": speckle((206, 198, 190), 6, 20),
        "void": speckle((6, 6, 8), 2, 21), "gate": leaf_of_gate(22), "coffee": speckle((74, 42, 24), 8, 23), "paper": speckle((236, 226, 200), 8, 24),
        "leather": speckle((132, 70, 36), 14, 25), "glass": framed((44, 54, 82), (60, 58, 62), 26, 14, 24, 1, (6, 7)),
        "lantern": shine(framed((255, 196, 96), (52, 50, 58), 27, 8, 8, 1)), "lamp": shine(framed((255, 214, 140), (58, 48, 40), 28, 16, 16, 2)),
        "spark": shine(speckle((255, 210, 110), 30, 29, 4, 4)), "weld": shine(speckle((255, 130, 40), 40, 30, 4, 4)),
        "flood": shine(framed((240, 246, 255), (130, 140, 150), 31, 8, 8, 1)), "cloud": shine(speckle((244, 246, 250), 3, 32)),
        "red_awning": stripes((176, 40, 36), (232, 230, 224), 33), "blue_awning": stripes((46, 82, 168), (232, 230, 224), 35),
        "sign": writing("NONAME INDUSTRIES", (30, 34, 70), (228, 224, 212), 112, 18, 1, bold=False),
        "tape": writing("POLICE LINE  DO NOT CROSS", (20, 18, 16), (240, 196, 30), 156, 11),
    })
    for k in range(4):
        out[f"tower_{k}"] = windows(40 + k)
    return out


def person(seed):
    """A passer-by's skin in the game's own layout."""
    rng = random.Random(seed)
    skin = rng.choice(((232, 190, 160), (214, 160, 122), (168, 116, 84), (240, 204, 180)))
    hair = rng.choice(((52, 36, 24), (150, 96, 40), (220, 180, 90), (30, 26, 28), (150, 150, 152)))
    shirt, legs = rng.choice(list(WOOL.values())), rng.choice(((52, 62, 110), (60, 56, 52), (110, 84, 60), (44, 44, 50)))
    t = np.zeros((64, 64, 4))

    def paint(x, y, w, h, colour, k):
        t[y:y + h, x:x + w] = speckle(colour, 7, seed * 31 + k, w, h)

    paint(0, 0, 32, 16, skin, 1)
    paint(0, 0, 32, 11, hair, 2)
    paint(9, 10, 6, 6, skin, 3)
    t[12, 9:11, :3], t[12, 13:15, :3] = (245, 245, 245), (245, 245, 245)
    t[12, 10, :3], t[12, 13, :3] = (50, 60, 100), (50, 60, 100)
    paint(16, 16, 24, 16, shirt, 4)
    for x, y in ((40, 16), (32, 48)):
        paint(x, y, 16, 16, shirt, 5)
        paint(x, y + 11, 16, 5, skin, 6)
    for x, y in ((0, 16), (16, 48)):
        paint(x, y, 16, 16, legs, 7)
        paint(x, y + 13, 16, 3, (40, 34, 30), 8)
    return t


# --- building -------------------------------------------------------------------------------------

def turn(yaw=0.0, pitch=0.0, roll=0.0):
    """Degrees: [yaw] 0 faces the viewer and 90 the viewer's left; [pitch] swings what hangs down forwards; [roll] leans in the picture."""
    a, b, c = math.radians(yaw), math.radians(pitch), math.radians(roll)
    ry = np.array([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]])
    rx = np.array([[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]])
    rz = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return ry @ rx @ rz


SIDES = ("left", "right", "bottom", "top", "front", "back")          # -x +x -y +y -z +z


class Scene:
    def __init__(self):
        self.pictures, self.boxes, self.faces, self.flags, self.lights = [], [], [], [], []
        self.names = {}
        for name, t in textures().items():
            self.texture(name, t)
        self.env = np.zeros(28)
        self.env[24] = 0.6
        self.cam = None

    def texture(self, name, t):
        self.names[name] = len(self.pictures)
        self.pictures.append(np.asarray(t, float))
        return name

    def rect(self, name, x=0, y=0, w=None, h=None):
        t = self.pictures[self.names[name]]
        return (self.names[name], x, y, t.shape[1] if w is None else w, t.shape[0] if h is None else h)

    def cube(self, centre, half, rotation, rects, tile=0.0, shadow=True, glow=0.0):
        """One box; [rects] are six (texture, x, y, w, h) or None."""
        self.boxes.append(np.concatenate([centre, half, rotation.reshape(-1)]))
        self.faces.append([(*r, tile) if r else (0, 0, 0, 0, 0, 0) for r in rects])
        self.flags.append((1.0 if shadow else 0.0, glow))

    def box(self, low, high, tex, tile=1.0, rotation=None, shadow=True, glow=0.0, **other):
        """A box from [low] to [high] of one texture, or with some sides ([other]: left right bottom top front back) of their own."""
        low, high = np.array(low, float), np.array(high, float)
        rects = [self.rect(other.get(side, tex)) for side in SIDES]
        self.cube((low + high) / 2, (high - low) / 2, np.eye(3) if rotation is None else rotation, rects, tile, shadow, glow)

    def bit(self, low, high, tex, **kw):
        """A part of a block: its texture lies as if the whole block were there."""
        low, high = np.array(low, float), np.array(high, float)
        x = int((low[0] % 1.0) * 16)
        y = int(((-high[1]) % 1.0) * 16)
        w, h = max(1, min(16 - x, round((high[0] - low[0]) * 16))), max(1, min(16 - y, round((high[1] - low[1]) * 16)))
        self.cube((low + high) / 2, (high - low) / 2, np.eye(3), [self.rect(tex, x, y, w, h)] * 6, 0.0, **kw)

    def rod(self, a, b, thick, tex, **kw):
        """A beam from a to b."""
        a, b = np.array(a, float), np.array(b, float)
        along = b - a
        length = np.linalg.norm(along)
        x = along / length
        side = np.cross(x, (0, 0, 1) if abs(x[2]) < 0.9 else (0, 1, 0))
        side /= np.linalg.norm(side)
        rotation = np.stack([x, side, np.cross(x, side)], 1)
        self.cube((a + b) / 2, np.array([length / 2, thick / 2, thick / 2]), rotation, [self.rect(tex)] * 6, 1.0, **kw)

    def light(self, at, reach, colour):
        self.lights.append((*at, reach, *colour))

    def figure(self, skin, at, yaw=0.0, pose=None, scale=0.0586, over=("head", "body", "right_arm", "left_arm", "right_leg", "left_leg")):
        """A player-shaped figure standing at [at] with a 64 x 64 skin (a texture's name). [pose]: {part: (pitch, roll)}."""
        parts = {   # uv, the outer layer's uv, size, lowest corner, pivot
            "head": ((0, 0), (32, 0), (8, 8, 8), (-4, 24, -4), (0, 24, 0)),
            "body": ((16, 16), (16, 32), (8, 12, 4), (-4, 12, -2), (0, 24, 0)),
            "right_arm": ((40, 16), (40, 32), (4, 12, 4), (-8, 12, -2), (-5, 22, 0)),
            "left_arm": ((32, 48), (48, 48), (4, 12, 4), (4, 12, -2), (5, 22, 0)),
            "right_leg": ((0, 16), (0, 32), (4, 12, 4), (-4, 0, -2), (-2, 12, 0)),
            "left_leg": ((16, 48), (0, 48), (4, 12, 4), (0, 0, -2), (2, 12, 0)),
        }
        stand = turn(yaw)
        picture = self.pictures[self.names[skin]]
        for name, (uv, outer, (w, h, d), corner, pivot) in parts.items():
            pitch, roll = (pose or {}).get(name, (0, 0))
            swing = turn(0, pitch, roll)
            centre = np.array(corner) + np.array((w, h, d)) / 2
            centre = np.array(pivot) + swing @ (centre - np.array(pivot))
            for (u, v), grow in ((uv, 0.0), (outer, 0.5 if name == "head" else 0.25)):
                if grow and (name not in over or not picture[v:v + d + h, u:u + 2 * (w + d), 3].any()):
                    continue
                rects = [(u, v + d, d, h), (u + d + w, v + d, d, h), (u + d + w, v, w, d), (u + d, v, w, d),
                         (u + d, v + d, w, h), (u + 2 * d + w, v + d, w, h)]
                half = (np.array((w, h, d)) / 2 + grow) * scale
                self.cube(np.array(at) + stand @ centre * scale, half, stand @ swing, [(self.names[skin], *r) for r in rects])

    def patrol_car(self, at, yaw, scale=1 / 16):
        """The mod's own car (`tools/entity/chapter2/police_car.py`), its light bar lit."""
        for name, file in (("car", "police_car.png"), ("car_glow", "police_car_glowmask.png")):
            if name not in self.names:
                t = np.asarray(Image.open(SKINS / file).convert("RGBA"), float).copy()
                self.texture(name, t)
        bones = police_car.skeleton()
        uv = police_car.pack(bones)
        stand = turn(yaw)
        for bone_name, bone in bones.items():
            for i, (origin, size, kind, inflate, degrees) in enumerate(bone.cubes):
                lit = kind.startswith("lit_")
                faces = police_car.faces(*uv[(bone_name, i)], size)
                rects = [(self.names["car"], *faces[k]) for k in ("east", "west", "down", "up", "north", "south")]
                swing = turn(0, degrees)
                centre = np.array(origin) + np.array(size) / 2
                centre = np.array(bone.pivot) + swing @ (centre - np.array(bone.pivot))
                half = np.maximum(np.array(size) / 2 + inflate, 0.05) * scale
                self.cube(np.array(at) + stand @ centre * scale, half, stand @ swing, rects, glow=1.5 if lit else 0.0)

    def look(self, eye, target, across, aspect):
        eye, ahead = np.array(eye, float), np.array(target, float) - np.array(eye, float)
        ahead /= np.linalg.norm(ahead)
        right = np.cross((0, 1, 0), ahead)
        right /= np.linalg.norm(right)
        half = math.tan(math.radians(across) / 2)
        self.cam = np.concatenate([eye, right, np.cross(ahead, right), ahead, [half, half / aspect]])

    def weather(self, sun=(0, 1, 0), sunlight=(0, 0, 0), above=(0.5, 0.5, 0.5), below=(0.2, 0.2, 0.2), horizon=(0.5, 0.6, 0.8),
                zenith=(0.2, 0.3, 0.6), haze=0.0, haze_from=0.0, disc=None, disc_colour=(1, 1, 1), disc_at=None):
        sun = np.array(sun, float) / np.linalg.norm(sun)
        self.env[0:3], self.env[3:6], self.env[6:9], self.env[9:12] = sun, sunlight, above, below
        self.env[12:15], self.env[15:18], self.env[18], self.env[19] = horizon, zenith, haze, haze_from
        at = np.array(disc_at, float) if disc_at is not None else sun
        self.env[20], self.env[21:24], self.env[25:28] = disc or 0.0, disc_colour, at / np.linalg.norm(at)

    def shot(self, width, height, ss):
        # one atlas out of all the textures, in linear light
        wide, x, y, shelf, places = 1024, 0, 0, 0, []
        for t in self.pictures:
            h, w = t.shape[:2]
            if x + w > wide:
                x, y, shelf = 0, y + shelf, 0
            places.append((x, y))
            x, shelf = x + w, max(shelf, h)
        atlas = np.zeros((y + shelf, wide, 4), np.float32)
        for t, (px, py) in zip(self.pictures, places):
            h, w = t.shape[:2]
            atlas[py:py + h, px:px + w, :3] = (t[..., :3] / 255.0) ** 2.2
            atlas[py:py + h, px:px + w, 3] = t[..., 3] / 255.0
        faces = np.array([[(places[f[0]][0] + f[1], places[f[0]][1] + f[2], f[3], f[4], f[5]) for f in six] for six in self.faces], float)
        boxes = np.array(self.boxes, float)
        reach = np.abs(boxes[:, 6:].reshape(-1, 3, 3)) @ boxes[:, 3:6, None]
        nodes = news_trace.bvh(boxes[:, :3] - reach[..., 0], boxes[:, :3] + reach[..., 0])
        lights = np.array(self.lights, float).reshape(-1, 7)
        return news_trace.run(width, height, ss, self.cam, boxes, faces, np.array(self.flags), nodes, atlas, lights, self.env)


def skin_of(scene, name, file):
    return scene.texture(name, np.asarray(Image.open(SKINS / file).convert("RGBA"), float))


# --- the pictures ---------------------------------------------------------------------------------

def gate(aspect):
    """The works' door, welded: brick front, iron leaves barred across, the sign, police tape, the patrol car."""
    s = Scene()
    rng = random.Random(5)
    s.box((-30, -1, -30), (30, 0, 1), "grass")
    s.box((-3, -1, -30), (3, 0.01, 0), "cobble")
    s.box((3, -1, -6), (10, 0.005, 0), "gravel")
    for side in (-1, 1):
        s.box((min(side * 2.5, side * 11), 0, 0), (max(side * 2.5, side * 11), 8, 1), "bricks")
        s.box((min(side * 3.7, side * 11), 0, -0.12), (max(side * 3.7, side * 11), 1, 0), "stone_bricks")
        for at in (3.0, 7.0):
            s.box((min(side * at, side * (at + 0.7)), 0, -0.35), (max(side * at, side * (at + 0.7)), 8, 0), "stone_bricks")
        # an arched window
        s.box((min(side * 4.4, side * 6.2), 1.7, -0.04), (max(side * 4.4, side * 6.2), 4.3, 0), "glass", tile=0)
        s.box((min(side * 4.7, side * 5.9), 4.3, -0.04), (max(side * 4.7, side * 5.9), 4.8, 0), "glass", tile=0)
        s.box((min(side * 4.2, side * 6.4), 1.45, -0.25), (max(side * 4.2, side * 6.4), 1.7, 0), "stone")
        s.box((min(side * 2.5, side * 2.9), 0, -0.2), (max(side * 2.5, side * 2.9), 4.4, 0.4), "stone")
        s.box((side * 2.75 - 0.17, 2.9, -0.55), (side * 2.75 + 0.17, 3.35, -0.2), "lantern", tile=0, shadow=False)
        s.light((side * 2.75, 3.1, -0.75), 5.0, (1.5, 0.95, 0.45))
        s.box((min(0.0, side * 2.5), 0, 0.3), (max(0.0, side * 2.5), 4, 0.5), "gate", tile=0)
    s.box((-2.5, 4, 0), (2.5, 8, 1), "bricks")
    s.box((-2.9, 4, -0.2), (2.9, 4.4, 0.4), "stone")
    s.box((-11, 6.3, -0.35), (11, 6.7, 0), "stone")
    s.box((-0.09, 0, 0.24), (0.09, 4, 0.3), "black_iron")
    s.rod((-2.4, 0.5, 0.18), (2.4, 3.3, 0.18), 0.22, "black_iron")
    s.rod((-2.4, 3.3, 0.02), (2.4, 0.5, 0.02), 0.22, "black_iron")
    for k in range(9):
        y = 0.35 + k * 0.21 + rng.uniform(-0.05, 0.05)
        s.box((-0.07, y, 0.14), (0.07, y + 0.12, 0.24), "weld", tile=0, shadow=False)
    s.box((-3.1, 4.7, -0.5), (3.1, 5.75, -0.36), "black_iron", front="sign", tile=0)
    for x in (-2.2, 2.2):
        s.box((x - 0.14, 5.9, -0.6), (x + 0.14, 6.15, -0.35), "lantern", tile=0, shadow=False)
        s.light((x, 5.95, -1.0), 3.5, (1.6, 1.1, 0.6))
    skin_of(s, "police", "npc/police_1.png")
    skin_of(s, "welder", "guard.png")
    s.figure("police", (-4.0, 0, -2.0), -28, {"right_arm": (4, -4), "left_arm": (-4, 4)})
    s.figure("welder", (0.85, 0.01, -0.85), 140, {"right_arm": (72, 0), "left_arm": (40, 0), "head": (-8, 0),
                                                    "right_leg": (14, 0), "left_leg": (-14, 0)})
    s.rod((0.55, 1.18, -0.42), (0.2, 1.24, -0.1), 0.09, "black_iron")
    for _ in range(46):
        a, far = rng.uniform(0, math.tau), rng.random() ** 1.6 * 0.9
        p = np.array((0.08 + math.cos(a) * far, 1.22 + math.sin(a) * far - far * far * 0.5, -0.1 - rng.random() * 0.3))
        r = 0.035 * (1 - far * 0.6)
        s.box(p - r, p + r, "spark", tile=0, shadow=False)
    s.light((0.1, 1.3, -0.45), 3.4, (2.4, 1.3, 0.5))
    s.patrol_car((3.55, 0, -2.7), 68, 0.9 / 16)
    s.light((2.2, 2.6, -5.2), 6.5, (0.9, 0.85, 0.8))
    s.light((3.7, 2.2, -2.9), 3.6, (1.6, 0.1, 0.08))
    s.light((4.7, 2.2, -2.1), 3.6, (0.1, 0.25, 1.8))
    for x in (-6.4, -1.9, 1.9, 6.6):
        s.box((x - 0.07, 0, -4.3), (x + 0.07, 0.72, -4.16), "log")
    for a, b, tilt in ((-6.4, -1.9, 0), (-1.9, 1.9, 1), (1.9, 6.6, 0)):
        s.box((a, 0.46 - tilt * 0.08, -4.33), (b, 0.66 - tilt * 0.08, -4.31), "tape", tile=0)
    s.weather(sun=(-0.55, 0.45, -0.7), sunlight=(1.25, 0.66, 0.36), above=(0.36, 0.32, 0.56), below=(0.17, 0.12, 0.13),
              horizon=(0.9, 0.42, 0.24), zenith=(0.18, 0.12, 0.36))
    s.look((0, 2.4, -11), (0, 2.55, 0), 62, aspect)
    return s, dict(exposure=1.15)


def survivor(aspect):
    """The man in the white coat, from behind, at a great window over the city at sunset."""
    s = Scene()
    rng = random.Random(9)
    s.box((-8, -1, -6), (8, 0, 6.4), "dark_oak")
    s.box((-8, 4.0, -6), (8, 4.6, 6.4), "dark_oak")
    for side in (-1, 1):
        s.box((min(side * 4.5, side * 9), 0, 6), (max(side * 4.5, side * 9), 4, 6.4), "white_wall")
        s.box((side * 4.5 - 0.14, 0, 5.9), (side * 4.5 + 0.14, 4, 6.3), "spruce")
        s.box((side * 1.55 - 0.08, 0, 6.0), (side * 1.55 + 0.08, 4, 6.2), "spruce")
    s.box((-4.5, 0, 5.95), (4.5, 0.35, 6.4), "spruce")
    s.box((-4.5, 3.55, 5.95), (4.5, 4.0, 6.4), "spruce")
    s.box((-90, -16, 7), (90, -15, 90), "stone")
    for _ in range(150):
        x, z = rng.uniform(-42, 42), rng.uniform(16, 62)
        w, top = rng.choice((1, 1.5, 2)), rng.uniform(-9, 0.5) + (z - 16) * 0.05 + (rng.random() < 0.08) * 3
        s.box((x - w, -15, z - w), (x + w, round(top), z + w), f"tower_{rng.randrange(4)}", tile=1.6)
    skin_of(s, "scientist", "scientist.png")
    s.figure("scientist", (0, 0, 3.3), 180, {"right_arm": (-24, 7), "left_arm": (-24, -7)}, over=("head",))
    k = 0.0586
    s.cube(np.array((0, 9 * k, 3.3)), np.array((4.45, 3.45, 2.45)) * k, np.eye(3),     # the coat's skirt
           [(s.names["scientist"], x, y, w, 6) for x, y, w in ((16, 36, 4), (28, 36, 4))] +
           [(s.names["scientist"], 28, 32, 8, 4), (s.names["scientist"], 20, 32, 8, 4)] +
           [(s.names["scientist"], x, 36, 8, 6) for x in (32, 20)])
    # an armchair
    s.box((-4.6, 0.3, 3.4), (-3.0, 0.75, 4.9), "red")
    s.box((-4.9, 0.3, 3.4), (-4.6, 1.3, 4.9), "red")
    s.box((-4.6, 0.3, 4.6), (-3.0, 2.0, 4.9), "red")
    s.box((-4.6, 0, 3.6), (-4.4, 0.3, 3.8), "log")
    s.box((-3.2, 0, 3.6), (-3.0, 0.3, 3.8), "log")
    # a table with a lamp
    s.box((2.4, 0.85, 3.3), (3.9, 1.0, 4.5), "oak")
    s.box((3.0, 0, 3.75), (3.3, 0.85, 4.05), "log")
    s.box((3.05, 1.0, 3.8), (3.25, 1.45, 4.0), "black_iron")
    s.box((2.8, 1.45, 3.55), (3.5, 2.05, 4.25), "lamp", tile=0, shadow=False)
    s.light((3.15, 1.75, 3.4), 6.5, (1.7, 1.05, 0.55))
    s.box((-4.3, 0, 5.0), (-3.7, 0.6, 5.6), "bricks")
    s.box((-4.5, 0.6, 4.8), (-3.5, 1.7, 5.8), "leaves")
    s.weather(sun=(0.35, 0.3, 0.88), sunlight=(0.9, 0.5, 0.35), above=(0.34, 0.26, 0.36), below=(0.24, 0.18, 0.18),
              horizon=(0.98, 0.5, 0.36), zenith=(0.23, 0.14, 0.42), haze=0.018, haze_from=14, disc=0.05, disc_colour=(2.4, 1.6, 0.8),
              disc_at=(0.3, 0.02, 0.95))
    s.light((-1.4, 3.0, 0.6), 5.5, (0.85, 0.72, 0.6))
    s.look((0, 2.1, -1.7), (0, 1.55, 6), 58, aspect)
    return s, dict(exposure=1.12)


def fair(aspect):
    """Saturday at the fair: striped stalls, a big wheel, bunting, balloons and people."""
    s = Scene()
    rng = random.Random(21)
    s.box((-40, -1, -16), (40, 0, 44), "grass")
    s.box((-2.6, -1, -16), (2.6, 0.01, 17), "sand")
    for x, z, cloth in ((-6.2, 2.0, "red_awning"), (6.4, 1.0, "blue_awning"), (-8.0, 9.0, "blue_awning")):
        s.box((x - 1.7, 0, z - 0.9), (x + 1.7, 1.0, z - 0.6), "oak")
        for dx in (-1.6, 1.45):
            s.box((x + dx, 0, z - 0.9), (x + dx + 0.15, 2.6, z - 0.75), "log")
            s.box((x + dx, 0, z + 0.75), (x + dx + 0.15, 2.6, z + 0.9), "log")
        for level in range(3):
            w, d, y = 2.1 - level * 0.55, 1.35 - level * 0.4, 2.6 + level * 0.38
            s.box((x - w, y, z - d), (x + w, y + 0.38, z + d), cloth)
        for k in range(5):
            fx = x - 1.3 + k * 0.62
            s.box((fx, 1.0, z - 0.85), (fx + 0.34, 1.34, z - 0.65), rng.choice(("red", "yellow", "orange", "green", "pink")))
    # the wheel
    hub, radius = np.array((3.1, 4.4, 11.0)), 3.7
    colours = ("red", "yellow", "blue", "green", "pink", "orange", "cyan", "purple")
    points = [hub + radius * np.array((math.cos(a), math.sin(a), 0)) for a in np.linspace(0, math.tau, 17)[:-1]]
    for k, p in enumerate(points):
        s.rod(p, points[(k + 1) % len(points)], 0.2, "iron")
        s.rod(hub, p, 0.1, "iron")
        if k % 2 == 0:
            s.box(p + (-0.45, -0.95, -0.4), p + (0.45, -0.35, 0.4), colours[k // 2])
            s.box(p + (-0.5, -0.1, -0.45), p + (0.5, 0.06, 0.45), "white")
            s.box(p + (-0.04, -0.35, -0.04), p + (0.04, -0.1, 0.04), "black_iron")
    s.box(hub - (0.35, 0.35, 0.35), hub + (0.35, 0.35, 0.35), "red")
    for foot in (-2.2, 2.2):
        s.rod((hub[0] + foot, 0, 11.4), (hub[0], hub[1], 11.4), 0.28, "spruce")
    # bunting from pole to pole
    for a, b, z in ((-8.5, -0.5, 1.2), (-0.5, 8.5, 1.2)):
        for x in (a, b):
            s.box((x - 0.07, 0, z - 0.07), (x + 0.07, 4.3, z + 0.07), "log")
        for k in range(1, 20):
            t = k / 20
            x, y = a + (b - a) * t, 4.25 - 0.75 * 4 * t * (1 - t)
            s.box((x - 0.15, y - 0.38, z), (x + 0.15, y - 0.05, z + 0.04), colours[k % 8], shadow=False)
            s.box((x - 0.21, y - 0.05, z), (x + 0.21, y - 0.01, z + 0.04), "black_iron", shadow=False)
    # balloons, and the child who holds them
    s.texture("child", person(3))
    s.figure("child", (-3.1, 0.0, -3.4), -20, {"right_arm": (0, -150)}, scale=0.045)
    for k, (dx, dy) in enumerate(((0.0, 0.3), (0.45, 0.55), (-0.45, 0.6), (0.1, 0.95), (0.62, 1.05), (-0.35, 1.15))):
        p = np.array((-3.45 + dx, 2.35 + dy, -3.4 + rng.uniform(-0.25, 0.25)))
        s.box(p - (0.17, 0.2, 0.17), p + (0.17, 0.2, 0.17), ("red", "yellow", "blue", "green", "pink", "orange")[k])
        s.rod((-3.55, 1.45, -3.4), p - (0, 0.24, 0), 0.015, "white", shadow=False)
    spots = [(-4.6, -1.2), (-1.4, -2.0), (0.9, -0.6), (2.9, -2.6), (4.6, -1.0), (-5.6, 0.4), (-0.4, 2.8), (1.6, 3.4), (-3.3, 4.2), (3.8, 4.8),
             (0.3, 6.5), (-1.9, 8.0), (5.8, 5.4), (-6.8, 4.6), (2.2, 8.6), (7.4, -2.2)]
    for k, (x, z) in enumerate(spots):
        s.texture(f"person_{k}", person(40 + k))
        walk = rng.uniform(-30, 30)
        s.figure(f"person_{k}", (x, 0.01, z), rng.choice((0, 180, 90, -90)) + rng.uniform(-35, 35),
                 {"right_leg": (walk, 0), "left_leg": (-walk, 0), "right_arm": (-walk, -3), "left_arm": (walk, 3)},
                 scale=0.0586 * rng.uniform(0.82, 1.0))
    for k, x in enumerate((-19, -12.5, -6, 6.5, 13, 19.5)):
        wall = ("white_wall", "oak", "bricks", "quartz")[k % 4]
        high = 3 + k % 3
        s.box((x - 2.8, 0, 18), (x + 2.8, high, 22), wall)
        for level in range(4):
            s.box((x - 3.1 + level * 0.8, high + level * 0.55, 17.8), (x + 3.1 - level * 0.8, high + 0.55 + level * 0.55, 22.2),
                  "dark_oak" if k % 2 else "bricks")
        for wx in (-1.6, 0.6):
            s.box((x + wx, 1.2, 17.95), (x + wx + 1.0, 2.4, 18), "glass", tile=0)
    for x, z in ((-11.5, 6), (11, 7), (-14, 13), (9.5, 15), (-3, 16.5)):
        s.box((x - 0.4, 0, z - 0.4), (x + 0.4, 3, z + 0.4), "log")
        s.box((x - 1.6, 2.4, z - 1.6), (x + 1.6, 4.2, z + 1.6), "leaves")
        s.box((x - 0.9, 4.2, z - 0.9), (x + 0.9, 5.2, z + 0.9), "leaves")
    for _ in range(12):
        x, y, z = rng.uniform(-45, 45), rng.uniform(10, 15), rng.uniform(40, 70)
        s.box((x, y, z), (x + rng.choice((6, 9, 12)), y + 0.8, z + 4), "cloud", tile=0, shadow=False)
    s.weather(sun=(-0.45, 0.75, -0.5), sunlight=(1.25, 1.12, 0.92), above=(0.46, 0.52, 0.68), below=(0.3, 0.29, 0.2),
              horizon=(0.56, 0.72, 0.95), zenith=(0.14, 0.32, 0.8))
    s.look((0, 3.7, -12.5), (0, 2.7, 2), 60, aspect)
    return s, dict(exposure=0.96, vignette=0.12)


def tunnel(aspect):
    """The tunnel's mouth half bricked up, with the works' lamp and cones."""
    s = Scene()
    rng = random.Random(33)
    s.box((-12, -1, -14), (12, 0, 9), "gravel")
    for i in range(-18, 18):
        for j in range(0, 13):
            x, y = i * 0.5, j * 0.5
            cx, cy = x + 0.25, y + 0.25
            far = abs(cx) if cy < 2.0 else math.hypot(cx, cy - 2.0)
            if far < 2.5:
                continue
            tex = "stone" if far < 3.1 else ("mossy" if rng.random() < (0.05 if y < 4.5 else 0.45) else "stone_bricks")
            s.bit((x, y, -0.2 if far < 3.1 else 0.0), (x + 0.5, y + 0.5, 0.9), tex)
    for x in range(-10, 10):
        for z in (0, 1):
            s.box((x, 6.5, z - 0.1), (x + 1, 7.0 + rng.choice((0, 0, 0.25)), z + 0.9), "grass")
    for _ in range(12):
        x = rng.uniform(-6, 6)
        s.box((x, 6.0 - rng.uniform(0, 1.2), -0.12), (x + 0.25, 6.6, -0.02), "leaves")
    s.box((-3.6, 0, 0.9), (-2.5, 5, 9), "dark_stone")
    s.box((2.5, 0, 0.9), (3.6, 5, 9), "dark_stone")
    s.box((-2.5, 4.4, 0.9), (2.5, 5.2, 9), "dark_stone")
    s.box((-3.6, 0, 8.6), (3.6, 5, 9), "void")
    for row in range(8):
        y, x = row * 0.3, -2.5 - (row % 2) * 0.35
        while x < 2.5:
            top = 2.3 - max(0.0, x + 0.6) * 0.42
            if y + 0.3 <= top:
                s.box((max(x, -2.5) + 0.02, y + 0.02, 0.25), (min(x + 0.68, 2.5), y + 0.3, 0.6), "bricks", tile=1.2)
            x += 0.7
    # the works' lamp
    for dx, dz in ((-0.45, -0.3), (0.45, -0.3), (0.0, 0.45)):
        s.rod((-3.1 + dx, 0, -1.7 + dz), (-3.1, 1.7, -1.7), 0.08, "yellow")
    s.box((-3.45, 1.7, -1.9), (-2.75, 2.25, -1.6), "black_iron", tile=0)
    s.box((-3.4, 1.75, -1.6), (-2.8, 2.2, -1.55), "flood", tile=0, shadow=False)
    s.light((-2.8, 2.1, -1.2), 7.5, (1.25, 1.3, 1.45))
    for x, z in ((-1.1, -2.4), (1.0, -1.7)):
        s.box((x - 0.28, 0, z - 0.28), (x + 0.28, 0.08, z + 0.28), "black_iron")
        for level, tex in enumerate(("orange", "white", "orange", "orange")):
            w = 0.2 - level * 0.045
            s.box((x - w, 0.08 + level * 0.17, z - w), (x + w, 0.25 + level * 0.17, z + w), tex)
    s.box((2.4, 0, -1.9), (4.2, 0.15, -0.5), "oak")
    for level in range(4):
        for k in range(3 - level // 2):
            x = 2.5 + k * 0.55 + level % 2 * 0.15
            s.box((x, 0.15 + level * 0.25, -1.7), (x + 0.5, 0.39 + level * 0.25, -0.75), "bricks", tile=1.2)
    s.box((-0.1, 0, -1.2), (0.4, 0.45, -0.7), "iron")
    s.box((-0.05, 0.45, -1.15), (0.35, 0.47, -0.75), "stone", tile=0)
    s.weather(sun=(0.45, 0.6, -0.65), sunlight=(0.72, 0.6, 0.5), above=(0.42, 0.45, 0.58), below=(0.2, 0.17, 0.15),
              horizon=(0.55, 0.55, 0.66), zenith=(0.22, 0.26, 0.45))
    s.look((0, 2.6, -10), (0, 2.2, 0), 53, aspect)
    return s, dict(exposure=1.12)


TABLE_LAMP = (-3.0, 14.0, 3.9)        # where the light hangs, as in core.Ch2L4NewsStage


def table(aspect, eye=(0, 893, 2455), wide=3400, tall=1960):
    """The table's top, wide x tall page units round the page's middle, as seen from [eye] (page units from that middle: right, down, up): what
    stands on it leans away from the eye as it should when the picture is laid back on the flat table."""
    s = Scene()
    s.box((-26, -1, -18), (26, 0, 18), "spruce", tile=4.0)
    # a lantern
    s.box((-10.9, 0, 4.2), (-7.9, 0.45, 7.2), "black_iron", tile=3.0)
    s.box((-10.5, 0.45, 4.6), (-8.3, 2.9, 6.8), "lamp", tile=0, shadow=False)
    for x in (-10.65, -8.45):
        for z in (4.45, 6.65):
            s.box((x, 0.45, z), (x + 0.3, 2.9, z + 0.3), "black_iron", tile=3.0)
    s.box((-10.8, 2.9, 4.3), (-8.0, 3.35, 7.1), "black_iron", tile=3.0)
    s.box((-10.0, 3.35, 5.1), (-8.8, 3.8, 6.3), "black_iron", tile=3.0)
    s.light((-9.4, 2.2, 5.7), 8.0, (1.1, 0.68, 0.3))
    # a mug of coffee
    for low, high in (((8.0, 0, 3.4), (10.6, 2.4, 3.8)), ((8.0, 0, 5.6), (10.6, 2.4, 6.0)), ((8.0, 0, 3.8), (8.4, 2.4, 5.6)),
                      ((10.2, 0, 3.8), (10.6, 2.4, 5.6))):
        s.box(low, high, "quartz", tile=3.0)
    s.box((8.4, 0, 3.8), (10.2, 1.9, 5.6), "coffee", tile=3.0)
    for low, high in (((10.6, 1.6, 4.45), (11.6, 2.0, 4.95)), ((11.2, 0.6, 4.45), (11.6, 1.6, 4.95)), ((10.6, 0.4, 4.45), (11.6, 0.8, 4.95))):
        s.box(low, high, "quartz", tile=3.0)
    # a book, and a quill lying across it
    tilt = turn(14)
    for low, high, tex in (((7.0, 0.0, -6.8), (10.6, 0.25, -2.6), "leather"), ((7.3, 0.25, -6.6), (10.4, 0.8, -2.8), "paper"),
                           ((7.0, 0.8, -6.8), (10.6, 1.05, -2.6), "leather"), ((8.2, 1.05, -4.4), (9.6, 1.1, -3.8), "yellow")):
        low, high = np.array(low), np.array(high)
        middle = np.array((8.8, 0.5, -4.7))
        centre = middle + tilt @ ((low + high) / 2 - middle)
        s.cube(centre, (high - low) / 2, tilt, [s.rect(tex)] * 6, 3.0)
    s.rod((7.0, 1.25, -5.8), (11.4, 1.25, -2.4), 0.18, "black_iron")
    for k in range(6):
        t = 0.38 + k * 0.1
        p = np.array((7.0, 1.3, -5.8)) + t * np.array((4.4, 0, 3.4))
        s.rod(p, p + np.array((-0.55, 0, 0.75)) * (1 - 0.1 * k), 0.34, "quartz")
    # spectacles
    for x in (-10.2, -7.9):
        for low, high in (((0, -0.85), (1.9, -0.6)), ((0, 0.6), (1.9, 0.85)), ((0, -0.6), (0.25, 0.6)), ((1.65, -0.6), (1.9, 0.6))):
            s.box((x + low[0], 0.15, -5.0 + low[1]), (x + high[0], 0.4, -5.0 + high[1]), "black_iron", tile=3.0)
    s.box((-8.3, 0.2, -4.8), (-7.9, 0.35, -4.6), "black_iron", tile=3.0)
    s.rod((-10.1, 0.25, -4.2), (-9.0, 0.25, -2.0), 0.22, "black_iron")
    s.rod((-6.1, 0.25, -4.2), (-7.0, 0.25, -2.0), 0.22, "black_iron")
    s.light((TABLE_LAMP[0], TABLE_LAMP[1], TABLE_LAMP[2]), 42.0, (2.6, 1.95, 1.3))
    s.weather(above=(0.12, 0.09, 0.09), below=(0.06, 0.05, 0.05))
    s.env[24] = 1.6
    ex, ez, ey = eye[0] / 100, -eye[1] / 100, eye[2] / 100
    s.cam = np.array([ex, ey, ez, 1, 0, 0, 0, 0, 1, -ex, -ey, -ez, wide / 200, tall / 200], float)
    return s, dict(exposure=1.05, vignette=0.45)


SCENES = {"gate": gate, "survivor": survivor, "fair": fair, "tunnel": tunnel, "table": table}


def develop(img, exposure=1.0, vignette=0.2, bloom=0.12):
    """Linear light to the picture: a glow round what shines, a soft shoulder over white, the screen's gamma, darker corners."""
    h, w = img.shape[:2]
    img = np.maximum(img, 0) * exposure
    spill = np.maximum(img - 0.85, 0)
    glow = sum(np.stack([ndimage.gaussian_filter(spill[..., c], w * r) for c in range(3)], -1) for r in (0.006, 0.02)) / 2
    img = img + glow * bloom * 4
    img = np.where(img < 0.75, img, 0.75 + 0.25 * (1 - np.exp(-(img - 0.75) / 0.25)))
    y, x = np.mgrid[0:h, 0:w]
    img = img * (1 - vignette * ((x / w - 0.5) ** 2 + ((y / h - 0.5) * h / w) ** 2) / 0.32)[..., None]
    img = np.clip(img, 0, 1) ** (1 / 2.2)
    return Image.fromarray((img * 255 + 0.5).astype(np.uint8))


def render(name, width, height, samples):
    """The picture of one scene; [samples] rays to the pixel (up to 4 x 4)."""
    scene, look = SCENES[name](width / height)
    return develop(scene.shot(width, height, max(1, min(4, int(math.sqrt(samples))))), **look)


if __name__ == "__main__":
    began = time.time()
    render(sys.argv[1], *map(int, sys.argv[3:6])).save(sys.argv[2])
    print(f"{sys.argv[1]}: {time.time() - began:.0f} s")
