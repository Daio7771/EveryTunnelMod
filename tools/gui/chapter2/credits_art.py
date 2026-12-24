"""
Chapter 2's credits (the game's ending, part 4): line drawings in chalk that draw themselves, in the manner of chapter 1's (white strokes
on black), made from the mod's own characters (their models and skins). What the game draws is written here:

    textures/gui/ch2_credits/<name>_back.png   the colour of what stands behind, hatched like chalk
    textures/gui/ch2_credits/<name>_front.png  the colour of what stands in front
    textures/gui/ch2_credits/<name>_mask.png   black in the shape of what stands in front, to hide what is behind it
    credits/ch2.json                           every drawing's strokes, in the order a hand would draw them

Each drawing is a little 3D scene of boxes seen by one camera: the edges of the faces and of the colours of their textures that can be seen
become its strokes. The block textures of the props are painted here (none is taken from the game).

Run: python3 tools/gui/chapter2/credits_art.py

Space: x to the right, y up, z away from the camera, in blocks; a figure with no turn faces the camera. A stroke is a list of places on the
canvas, x0 y0 x1 y1 ...
"""
import json
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image

import news_scenes as news

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / "src/main/resources/assets/every_tunnel"
SKINS = ASSETS / "textures/entity"
GEO = ASSETS / "geo/entity"
OUT = ASSETS / "textures/gui/ch2_credits"
STAGE = ASSETS / "credits/ch2.json"

# ------------------------------------------------------------------------------------------------ textures

TEXTURES = {}


def texture(name, pixels):
    TEXTURES[name] = np.clip(np.asarray(pixels, float), 0, 255).astype(np.uint8)
    return name


def flat(colour, spread=8, seed=0, w=16, h=16):
    return news.speckle(colour, spread, seed, w, h)


def tiles(colour, joint, seed, size=8):
    t = flat(colour, 6, seed)
    t[size - 1::size, :, :3] = joint
    t[:, size - 1::size, :3] = joint
    return t


def rows(colour, seed, every=4, dark=0.72):
    t = flat(colour, 6, seed)
    t[every - 1::every, :, :3] *= dark
    return t


def picture(w, h, background, shapes):
    """A small painting: rectangles (x, y, w, h, colour) over a background."""
    t = flat(background, 4, w * 31 + h, w, h)
    for x, y, rw, rh, colour in shapes:
        t[y:y + rh, x:x + rw, :3] = colour
    return t


def portrait(seed, coat, hair):
    shapes = [(0, 0, 16, 1, (190, 148, 62)), (0, 19, 16, 1, (190, 148, 62)), (0, 0, 1, 20, (190, 148, 62)), (15, 0, 1, 20, (190, 148, 62)),
              (4, 4, 8, 3, hair), (5, 6, 6, 6, (214, 164, 126)), (6, 8, 1, 1, (40, 34, 34)), (9, 8, 1, 1, (40, 34, 34)), (6, 10, 4, 1, (150, 90, 80)),
              (3, 13, 10, 6, coat), (7, 13, 2, 5, (228, 224, 214))]
    return picture(16, 20, (58 + seed * 9, 44, 40), shapes)


def paint_blocks():
    named = {
        "lab_floor": tiles((206, 208, 206), (150, 154, 156), 1), "lab_wall": tiles((168, 190, 186), (128, 150, 148), 2, 16),
        "concrete": flat((126, 126, 128), 9, 3), "concrete_dark": flat((74, 74, 80), 7, 4), "asphalt": flat((56, 57, 62), 10, 5),
        "metal": tiles((112, 116, 124), (72, 76, 84), 6, 16), "stone_bricks": news.bricks((124, 124, 126), (78, 78, 82), 12, 7, 16, 8),
        "mossy": news.bricks((106, 118, 90), (66, 76, 60), 16, 8, 16, 8), "bricks": news.bricks((150, 80, 62), (166, 156, 146), 16, 9),
        "deep": news.bricks((62, 62, 70), (38, 38, 44), 9, 10, 16, 8), "oak": news.planks((172, 138, 84), 11), "spruce": news.planks((122, 86, 50), 12),
        "dark_oak": news.planks((80, 56, 36), 13), "log": np.transpose(news.planks((104, 80, 48), 14), (1, 0, 2)), "wallpaper": rows((96, 52, 58), 15, 4, 0.82),
        "iron": flat((204, 206, 210), 8, 16), "black_iron": flat((48, 48, 56), 8, 17), "quartz": flat((236, 232, 224), 4, 18),
        "red": flat((168, 42, 40), 9, 19), "red_dark": flat((110, 28, 30), 7, 20), "yellow": flat((236, 190, 44), 9, 21), "gold": flat((214, 166, 60), 16, 22),
        "white": flat((232, 232, 228), 6, 23), "blue": flat((52, 74, 166), 9, 24), "green": flat((74, 124, 52), 14, 25), "void": flat((5, 5, 7), 1, 26),
        "purple": flat((132, 62, 190), 14, 27), "bone": flat((214, 208, 186), 10, 28), "skin": flat((214, 164, 126), 6, 29), "pipe": rows((122, 130, 142), 30, 8),
        "water": rows((46, 104, 170), 31, 5, 1.22), "glass_green": flat((88, 214, 112), 22, 32), "glass_blue": flat((84, 170, 236), 22, 33),
        "flame": flat((255, 176, 70), 40, 34, 4, 4), "lamp_shade": flat((255, 216, 140), 12, 35), "eye_red": flat((255, 46, 40), 20, 36, 4, 4),
        "spark": flat((255, 214, 120), 30, 37, 4, 4), "green_light": flat((110, 255, 120), 20, 38, 4, 4), "fuse_on": flat((255, 186, 80), 26, 39, 4, 4),
        "fuse_off": flat((110, 92, 70), 8, 40, 4, 4), "streak": flat((214, 220, 232), 20, 41, 4, 4), "coat": rows((226, 228, 226), 42, 16, 0.86),
        "money": picture(16, 8, (70, 128, 74), [(6, 0, 4, 8, (222, 206, 156)), (1, 1, 3, 2, (120, 176, 116))]),
        "envelope": picture(16, 10, (196, 164, 108), [(1, 1, 14, 1, (150, 120, 76)), (7, 4, 3, 3, (156, 34, 30))]),
        "hazard": news.stripes((236, 190, 44), (34, 32, 36), 43), "drawer": picture(16, 16, (112, 124, 100), [(0, 0, 16, 1, (70, 80, 62)), (4, 5, 8, 4, (208, 200, 170)), (6, 11, 4, 2, (60, 62, 60))]),
        "badge": picture(24, 30, (232, 228, 214), [(0, 0, 24, 6, (44, 70, 160)), (3, 2, 18, 2, (232, 232, 232)), (7, 9, 10, 9, (116, 130, 150)), (9, 11, 6, 6, (214, 164, 126)), (9, 10, 6, 2, (80, 54, 36)),
                                                   (4, 21, 16, 1, (60, 60, 66)), (4, 23, 12, 1, (120, 120, 126)), (4, 25, 16, 4, (168, 42, 40))]),
        "newspaper": picture(32, 40, (222, 214, 192), [(3, 3, 26, 4, (34, 30, 28)), (3, 9, 26, 1, (120, 112, 100)), (3, 12, 13, 12, (116, 108, 98)), (6, 15, 7, 9, (70, 64, 60))]
                             + [(18, y, 11, 1, (110, 102, 90)) for y in range(12, 25, 2)] + [(3, y, 26, 1, (110, 102, 90)) for y in range(27, 38, 2)]),
        "gauge": picture(16, 12, (236, 230, 206), [(1, 1, 14, 1, (80, 70, 50)), (3, 8, 1, 1, (60, 50, 40)), (5, 6, 1, 1, (60, 50, 40)), (8, 4, 1, 5, (190, 40, 34)), (11, 6, 1, 1, (60, 50, 40)), (7, 10, 3, 2, (60, 50, 40))]),
        "reel": picture(12, 12, (44, 44, 48), [(2, 2, 8, 8, (196, 198, 204)), (5, 2, 2, 8, (80, 80, 88)), (2, 5, 8, 2, (80, 80, 88)), (5, 5, 2, 2, (30, 30, 34))]),
        "sunrise": np.dstack([np.concatenate([np.linspace((44, 30, 92), (252, 140, 84), 22), np.linspace((252, 140, 84), (255, 220, 150), 10)])[:, None, :].repeat(64, 1), np.full((32, 64), 255.0)]),
        "exit": news.writing("EXIT", (236, 250, 236), (34, 150, 76), 36, 13, 1),
        "portrait_1": portrait(0, (42, 52, 104), (90, 60, 40)), "portrait_2": portrait(1, (70, 40, 34), (150, 150, 150)), "portrait_3": portrait(2, (34, 34, 40), (34, 28, 30)),
    }
    for name, pixels in named.items():
        texture(name, pixels)


# The textures whose colours are drawn as lines too, with how close two shades must be to count as one.
FEATURES = {"drawer": 40, "portrait_1": 40, "portrait_2": 40, "portrait_3": 40, "reel": 40}


def described(model):
    """What a model's geometry file says of itself: the size of its texture in texels among it."""
    return json.loads((GEO / f"{model}.geo.json").read_text())["minecraft:geometry"][0]["description"]


def skin(name, file, alike=36, of=None):
    """[of]: the model it is for, whose size in texels it is brought to when it is painted at a finer one."""
    FEATURES[name] = alike
    image = Image.open(SKINS / file).convert("RGBA")
    if of:
        size = described(of)
        image = image.resize((size["texture_width"], size["texture_height"]), Image.NEAREST)
    return texture(name, np.asarray(image, float))


def shades(name):
    """The texture with its grain taken out: every colour replaced by the commonest one it is alike."""
    image = TEXTURES[name].astype(float)
    flat_ = image[..., :3].reshape(-1, 3)
    colours_, inverse, counts = np.unique(flat_[:], axis=0, return_inverse=True, return_counts=True)
    kept, label = [], np.zeros(len(colours_), int)
    for i in np.argsort(-counts):
        near = [k for k, c in enumerate(kept) if np.linalg.norm(c - colours_[i]) <= FEATURES[name]]
        if near:
            label[i] = near[0]
        else:
            label[i] = len(kept)
            kept.append(colours_[i])
    return label[inverse.reshape(-1)].reshape(image.shape[:2])


# ------------------------------------------------------------------------------------------------ geometry


def rotation(rx=0.0, ry=0.0, rz=0.0):
    """The turn of a model part's angles as the game reads them (degrees): a negative [rx] swings a hanging limb forwards."""
    a, b, c = math.radians(-rx), math.radians(ry), math.radians(-rz)
    x = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return z @ y @ x


def about(pivot, turn):
    """A 4 x 4 turn about [pivot]."""
    m = np.eye(4)
    m[:3, :3] = turn
    m[:3, 3] = np.array(pivot, float) - turn @ np.array(pivot, float)
    return m


def moved(by):
    m = np.eye(4)
    m[:3, 3] = by
    return m


def corners(low, high):
    """The six faces of a box, each top left, bottom left, bottom right, top right as seen from outside."""
    (x0, y0, z0), (x1, y1, z1) = low, high
    return {
        "front": [(x0, y1, z0), (x0, y0, z0), (x1, y0, z0), (x1, y1, z0)], "back": [(x1, y1, z1), (x1, y0, z1), (x0, y0, z1), (x0, y1, z1)],
        "left": [(x0, y1, z1), (x0, y0, z1), (x0, y0, z0), (x0, y1, z0)], "right": [(x1, y1, z0), (x1, y0, z0), (x1, y0, z1), (x1, y1, z1)],
        "top": [(x0, y1, z1), (x0, y1, z0), (x1, y1, z0), (x1, y1, z1)], "bottom": [(x0, y0, z0), (x0, y0, z1), (x1, y0, z1), (x1, y0, z0)],
    }


class Mesh:
    """Quads being built: (corners, texture, (u0, v0, u1, v1), emissive)."""

    def __init__(self):
        self.quads = []

    def quad(self, points, tex, uv=None, glow=False):
        h, w = TEXTURES[tex].shape[:2]
        self.quads.append((np.array(points, float), tex, uv or (0, 0, w, h), glow))

    def box(self, low, high, tex, glow=False, turn=None, pivot=None, **sides):
        """A box from [low] to [high] in blocks, one texture to each face. [sides] (top=, front= ...) take another texture; [turn] (rx, ry,
        rz) about [pivot], its middle if not said."""
        low, high = np.array(low, float), np.array(high, float)
        matrix = about((low + high) / 2 if pivot is None else pivot, rotation(*turn)) if turn else None
        for name, face in corners(low, high).items():
            points = [np.array(p, float) for p in face]
            if np.linalg.norm(points[3] - points[0]) < 1e-6 or np.linalg.norm(points[1] - points[0]) < 1e-6:
                continue
            if matrix is not None:
                points = [(matrix @ np.append(p, 1.0))[:3] for p in points]
            self.quad(points, sides.get(name, tex), glow=glow)
        return self

    def rod(self, a, b, thick, tex, glow=False):
        """A beam from a to b."""
        a, b = np.array(a, float), np.array(b, float)
        along = b - a
        length = float(np.linalg.norm(along))
        x = along / length
        side = np.cross(x, (0, 0, 1) if abs(x[2]) < 0.9 else (0, 1, 0))
        side /= np.linalg.norm(side)
        basis = np.stack([x, side, np.cross(x, side)], 1)
        middle = (a + b) / 2
        half = np.array([length / 2, thick / 2, thick / 2])
        for face in corners(-half, half).values():
            self.quad([middle + basis @ np.array(p) for p in face], tex, glow=glow)
        return self

    def add(self, other, at=(0, 0, 0), ry=0.0, scale=1.0):
        matrix = moved(at) @ about((0, 0, 0), rotation(0, ry, 0))
        for points, tex, uv, glow in other.quads:
            placed = [(matrix @ np.append(p * scale, 1.0))[:3] for p in points]
            self.quads.append((np.array(placed), tex, uv, glow))
        return self


# ------------------------------------------------------------------------------------------------ characters

PLAYER = [  # the player's model, classic arms: (name, parent, pivot, [(origin, size, uv)])
    ("body", None, (0, 12, 0), [((-4, 12, -2), (8, 12, 4), (16, 16))]),
    ("head", "body", (0, 24, 0), [((-4, 24, -4), (8, 8, 8), (0, 0))]),
    ("right_arm", "body", (-5, 22, 0), [((-8, 12, -2), (4, 12, 4), (40, 16))]),
    ("left_arm", "body", (5, 22, 0), [((4, 12, -2), (4, 12, 4), (32, 48))]),
    ("right_leg", None, (-2, 12, 0), [((-4, 0, -2), (4, 12, 4), (0, 16))]),
    ("left_leg", None, (2, 12, 0), [((0, 0, -2), (4, 12, 4), (16, 48))]),
]


def geo(name):
    data = json.loads((GEO / f"{name}.geo.json").read_text())["minecraft:geometry"][0]
    bones = []
    for bone in data["bones"]:
        cubes = [(c["origin"], c["size"], c.get("uv", (0, 0)), c.get("inflate", 0.0), c.get("mirror", False), c.get("rotation"), c.get("pivot"))
                 for c in bone.get("cubes", [])]
        bones.append((bone["name"], bone.get("parent"), bone.get("pivot", (0, 0, 0)), cubes, bone.get("rotation", (0, 0, 0))))
    return bones


def figure(model, tex, pose=None, hide=(), glow=None, extra=None):
    """A character as quads, in blocks, standing on the origin. [pose]: {part: (rx, ry, rz)} added to the model's own. [glow]: the texture
    of what shines. [extra]: {part: [(origin, size, texture)]} things worn, in the model's pixels, that move with the part."""
    pose, mesh, matrices, hidden = pose or {}, Mesh(), {None: np.eye(4)}, set()
    if isinstance(model, str):
        # A texture at another scale would be read in the wrong places and leave parts of the body out.
        size = described(model)
        assert TEXTURES[tex].shape[:2] == (size["texture_height"], size["texture_width"]), f"{tex} is not at the size of {model}"
    for bone in (geo(model) if isinstance(model, str) else model):
        name, parent, pivot, cubes = bone[0], bone[1], bone[2], bone[3]
        base = bone[4] if len(bone) > 4 else (0, 0, 0)
        add = pose.get(name, (0, 0, 0))
        matrix = matrices[parent] @ moved(add[3:] or (0, 0, 0)) @ about(pivot, rotation(*(base[i] + add[i] for i in range(3))))
        matrices[name] = matrix
        if name in hide or parent in hidden:
            hidden.add(name)
            continue
        for cube in cubes:
            origin, size, uv = cube[0], cube[1], cube[2]
            inflate, mirror, turn, turn_at = cube[3:7] if len(cube) > 3 else (0.0, False, None, None)
            m = matrix if not turn else matrix @ about(turn_at or pivot, rotation(*turn))
            low = np.array(origin, float) - inflate
            high = np.array(origin, float) + np.array(size, float) + inflate
            if isinstance(uv, dict):
                # A rectangle of its own for each side; a negative size reads it backwards.
                named = {"front": "north", "back": "south", "left": "east", "right": "west", "top": "up", "bottom": "down"}
                rects = {side: (*uv[name]["uv"], *uv[name]["uv_size"]) for side, name in named.items() if name in uv}
                mirror = False
            else:
                u, v = uv
                w, h, d = (int(math.floor(s)) for s in size)
                rects = {"left": (u, v + d, d, h), "right": (u + d + w, v + d, d, h), "bottom": (u + d + w, v, w, d), "top": (u + d, v, w, d),
                         "front": (u + d, v + d, w, h), "back": (u + 2 * d + w, v + d, w, h)}
                if mirror:
                    rects["left"], rects["right"] = rects["right"], rects["left"]
            for side, face in corners(low, high).items():
                x, y, rw, rh = (int(c) for c in rects.get(side, (0, 0, 0, 0)))
                if not rw or not rh:
                    continue
                seen = (slice(min(y, y + rh), max(y, y + rh)), slice(min(x, x + rw), max(x, x + rw)), 3)
                points = [(m @ np.append(p, 1.0))[:3] / 16.0 for p in face]
                texels = (x + rw, y, x, y + rh) if mirror else (x, y, x + rw, y + rh)
                if TEXTURES[tex][seen].any():
                    mesh.quad(points, tex, texels)
                if glow and TEXTURES[glow][seen].any():
                    mesh.quad(points, glow, texels, True)
        for origin, size, worn in (extra or {}).get(name, ()):
            low, high = np.array(origin, float), np.array(origin, float) + np.array(size, float)
            for face in corners(low, high).values():
                mesh.quad([(matrix @ np.append(p, 1.0))[:3] / 16.0 for p in face], worn)
    return mesh


# The characters' poses, by name.
STAND = {"right_arm": (0, 0, 4), "left_arm": (0, 0, -4)}
EAR = {"right_arm": (-150, 0, -28), "head": (4, 0, 8), "left_arm": (0, 0, -5)}
PUSH = {"right_arm": (-86, 0, -4), "left_arm": (-86, 0, 4), "body": (8, 0, 0), "right_leg": (-18, 0, 0), "left_leg": (22, 0, 0)}
HOLD = {"right_arm": (-52, 0, -10), "left_arm": (-52, 0, 10)}
# Sneaking: the body bent and lowered over the legs, the skirt of the coat (a bone of its own, see [long_coat]) straight down over them.
CROUCH = {"body": (18, 0, 0, 0, -2, 0), "coat": (0, 0, 0, 0, -2, 0), "head": (-16, 0, 0), "right_arm": (-30, 0, 4), "left_arm": (-6, 0, -6)}
SLUMP = {"body": (38, 0, 0), "head": (16, 0, 6), "right_arm": (-78, 0, -12), "left_arm": (-60, 0, 14)}
SCARED = {"body": (-12, 0, 0), "right_arm": (-150, 0, 26), "left_arm": (-138, 0, -26), "right_leg": (-34, 0, 0), "left_leg": (22, 0, 0), "head": (-10, 0, 0)}
POINT = {"right_arm": (-168, 0, -6), "left_arm": (0, 0, -8), "head": (-4, 0, 0)}
CUFFED = {"right_arm": (-36, 0, -24), "left_arm": (-36, 0, 24), "head": (20, 0, 0)}
HEADPHONES = {"head": [((-5.2, 26, -2), (1.4, 4, 4), "black_iron"), ((3.8, 26, -2), (1.4, 4, 4), "black_iron"), ((-4.6, 32, -1), (9.2, 1, 2), "black_iron")]}


def scientist(pose=STAND, extra=None):
    return figure("scientist", "scientist", pose, extra=extra)


def long_coat():
    """The scientist's bones with the skirt of his coat on one of its own: bent over, it must not swing out behind his legs."""
    out = []
    for name, parent, pivot, cubes, base in geo("scientist"):
        if name == "body":
            out.append(("coat", parent, pivot, [c for c in cubes if c[0][1] < pivot[1]], base))
            cubes = [c for c in cubes if c[0][1] >= pivot[1]]
        out.append((name, parent, pivot, cubes, base))
    return out


def walking(maker, pose=STAND, swing=30, frames=8):
    out = []
    for i in range(frames):
        s = math.sin(i / frames * math.tau) * swing
        legs = dict(pose)
        legs.update({"right_leg": (s, 0, 0), "left_leg": (-s, 0, 0), "right_arm": (-s * 0.7, 0, 4), "left_arm": (s * 0.7, 0, -4)})
        out.append(maker(legs))
    return out


# ------------------------------------------------------------------------------------------------ the models

MODELS = {}
LINES = {}  # lines of a model that are not the edge of anything: ribs, crosses


def model(name, frames, fps=0):
    MODELS[name] = {"fps": fps, "frames": frames if isinstance(frames, list) else [frames]}
    return name


def wall(name, tex, x0=-2.5, x1=2.5, height=2.0, cap=None):
    mesh = Mesh().box((x0, 0, 1.75), (x1, height, 2.0), tex)
    if cap:
        mesh.box((x0, height, 1.7), (x1, height + 0.12, 2.05), cap)
    return model(name, mesh)


def table(x0, x1, z0, z1, height=0.82, tex="oak"):
    mesh = Mesh().box((x0, height, z0), (x1, height + 0.14, z1), tex)
    for x in (x0 + 0.06, x1 - 0.18):
        for z in (z0 + 0.06, z1 - 0.18):
            mesh.box((x, 0, z), (x + 0.12, height, z + 0.12), "log")
    return mesh


def props():
    """Everything that is not a character."""
    wall("wall_lab", "lab_wall", height=1.5, cap="quartz")

    lab = table(-0.1, 1.7, 0.1, 0.85)
    for x, tall, liquid in ((0.25, 0.34, "glass_green"), (0.62, 0.22, "glass_blue"), (1.34, 0.26, "glass_green")):
        lab.box((x, 0.96, 0.35), (x + 0.22, 0.96 + tall * 0.6, 0.57), liquid, glow=True).box((x + 0.07, 0.96 + tall * 0.6, 0.42), (x + 0.15, 0.96 + tall, 0.50), "iron")
    lab.box((0.95, 0.96, 0.4), (1.15, 1.04, 0.6), "black_iron").box((0.9, 0.961, 0.14), (1.3, 0.975, 0.34), "quartz")
    model("lab_table", lab)
    model("flame", [Mesh().box((0.99, 1.04, 0.45), (1.11, 1.04 + h, 0.55), "flame", glow=True) for h in (0.14, 0.2, 0.11, 0.17)], 10)

    stand = Mesh().box((-0.3, 0, -0.1), (0.3, 0.08, 0.1), "log").box((-0.06, 0.08, -0.06), (0.06, 1.7, 0.06), "log")
    stand.box((-0.28, 0.55, -0.14), (0.28, 1.6, 0.14), "coat").box((-0.42, 0.75, -0.08), (-0.28, 1.55, 0.08), "coat").box((0.28, 0.75, -0.08), (0.42, 1.55, 0.08), "coat")
    stand.box((0.02, 1.25, -0.16), (0.2, 1.4, -0.14), "blue").box((-0.22, 1.68, -0.2), (0.22, 1.92, 0.2), "yellow").box((-0.28, 1.68, -0.26), (0.28, 1.73, 0.26), "yellow")
    model("coat_stand", stand)

    speaker = Mesh().box((-0.07, 0, -0.07), (0.07, 2.05, 0.07), "black_iron").box((-0.2, 2.0, -0.2), (0.2, 2.35, 0.2), "black_iron")
    speaker.box((0.2, 2.05, -0.18), (0.36, 2.3, 0.18), "iron").box((0.36, 1.98, -0.26), (0.52, 2.37, 0.26), "iron").box((0.52, 1.9, -0.34), (0.66, 2.45, 0.34), "iron")
    speaker.box((0.66, 2.02, -0.22), (0.665, 2.33, 0.22), "black_iron").box((-0.12, 2.35, -0.12), (0.0, 2.47, 0.0), "red")
    model("speaker", speaker)

    console = Mesh().box((-0.65, 0, -0.25), (0.65, 0.95, 0.25), "concrete_dark").box((-0.7, 0.95, -0.3), (0.7, 1.05, 0.3), "black_iron")
    for i in range(6):
        console.box((-0.52 + i * 0.2, 0.62, -0.262), (-0.42 + i * 0.2, 0.72, -0.25), "green_light" if i % 3 else "eye_red", glow=True)
    console.box((0.1, 1.05, -0.12), (0.14, 1.35, -0.08), "iron").box((0.05, 1.33, -0.17), (0.19, 1.45, -0.05), "black_iron")
    model("console", console)

    arch = Mesh()
    arch.box((-1.45, 0, 1.3), (-0.95, 1.9, 2.0), "bricks").box((0.95, 0, 1.3), (1.45, 1.9, 2.0), "bricks")
    arch.box((-1.45, 1.9, 1.3), (1.45, 2.2, 2.0), "bricks").box((-1.2, 2.2, 1.3), (1.2, 2.45, 2.0), "bricks").box((-0.8, 2.45, 1.3), (0.8, 2.65, 2.0), "bricks")
    arch.box((-0.95, 1.65, 1.35), (-0.7, 1.9, 1.95), "bricks").box((0.7, 1.65, 1.35), (0.95, 1.9, 1.95), "bricks")
    arch.box((-0.95, 0, 1.96), (0.95, 1.9, 2.0), "void")
    model("arch", arch)
    bones = Mesh()
    rng = random.Random(5)
    for x, z in ((-0.55, -0.5), (0.15, -0.65), (0.55, -0.3)):
        bones.box((x, 0, z), (x + 0.26, 0.24, z + 0.24), "bone")
        for dx in (0.04, 0.16):
            bones.box((x + dx, 0.09, z - 0.005), (x + dx + 0.06, 0.15, z), "void")
    for _ in range(9):
        x, z, a = rng.uniform(-0.8, 0.8), rng.uniform(-0.75, -0.1), rng.uniform(0, math.pi)
        bones.rod((x, 0.04, z), (x + math.cos(a) * 0.3, 0.04, z + math.sin(a) * 0.2), 0.06, "bone")
    model("bones", bones)

    model("lantern", Mesh().box((-0.13, 0, -0.13), (0.13, 0.05, 0.13), "black_iron").box((-0.1, 0.05, -0.1), (0.1, 0.3, 0.1), "lamp_shade", glow=True)
          .box((-0.13, 0.3, -0.13), (0.13, 0.36, 0.13), "black_iron").box((-0.03, 0.36, -0.03), (0.03, 0.44, 0.03), "black_iron"))

    cabinet = Mesh().box((-0.45, 0, -0.3), (0.45, 2.2, 0.3), "concrete_dark", front="drawer")
    model("cabinet", cabinet)
    model("paper", Mesh().box((-0.16, -0.005, -0.2), (0.16, 0.005, 0.2), "quartz", turn=(24, 30, 18)))

    crane = Mesh()
    for x in (-0.18, 0.18):
        crane.rod((x, 0, 0), (x, 2.45, 0), 0.08, "gold")
    for i in range(7):
        y = i * 0.35
        crane.rod((-0.18, y, 0), (0.18, y + 0.35, 0), 0.05, "gold")
    crane.rod((-0.3, 2.45, 0), (2.4, 2.45, 0), 0.09, "gold").rod((-0.3, 2.2, 0), (2.4, 2.2, 0), 0.07, "gold")
    for i in range(9):
        crane.rod((-0.3 + i * 0.3, 2.2, 0), (-0.15 + i * 0.3, 2.45, 0), 0.04, "gold")
    crane.rod((2.15, 2.2, 0), (2.15, 1.55, 0), 0.02, "black_iron").box((2.05, 1.4, -0.1), (2.25, 1.55, 0.1), "black_iron")
    model("crane", crane)

    boxes = Mesh()
    for x, y, size in ((0.0, 0.0, 0.62), (0.68, 0.0, 0.5), (0.1, 0.62, 0.44)):
        boxes.box((x, y, -size / 2), (x + size, y + size, size / 2), "oak").rod((x + 0.04, y + 0.04, -size / 2 - 0.01), (x + size - 0.04, y + size - 0.04, -size / 2 - 0.01), 0.04, "log")
    model("crates", boxes)

    deck = table(-0.55, 0.85, 0.0, 0.6, 0.68, "spruce")
    deck.box((-0.3, 0.82, 0.08), (0.6, 1.42, 0.34), "black_iron").box((-0.24, 0.86, 0.072), (0.54, 0.98, 0.08), "iron")
    for x in (-0.18, -0.02, 0.14, 0.3):
        deck.box((x, 0.89, 0.06), (x + 0.1, 0.95, 0.072), "eye_red" if x < 0 else "iron", glow=x < 0)
    model("recorder", deck)

    reels = []
    for k in range(4):
        pair = Mesh()
        for x in (-0.08, 0.38):
            points = [(x + math.cos(k / 4 * math.pi / 2 + i * math.tau / 4) * 0.19, 1.2 + math.sin(k / 4 * math.pi / 2 + i * math.tau / 4) * 0.19, 0.06) for i in range(4)]
            pair.quad([points[1], points[2], points[3], points[0]], "reel")
        reels.append(pair)
    model("reels", reels, 8)

    gun = Mesh().box((-0.55, 0.03, -0.06), (-0.2, 0.13, 0.06), "spruce").box((-0.22, 0.05, -0.05), (0.1, 0.17, 0.05), "black_iron")
    gun.box((0.1, 0.1, -0.04), (0.75, 0.16, 0.04), "black_iron").box((0.15, 0.03, -0.04), (0.45, 0.1, 0.04), "spruce")
    for x, z in ((0.3, -0.3), (0.5, -0.2), (0.7, -0.35)):
        gun.box((x, 0, z), (x + 0.08, 0.14, z + 0.08), "red").box((x, 0, z), (x + 0.08, 0.04, z + 0.08), "gold")
    model("shotgun", gun)

    frames = Mesh()
    for x, y, name in ((-0.95, 1.05, "portrait_1"), (-0.1, 1.3, "portrait_2"), (0.75, 1.1, "portrait_3")):
        frames.box((x - 0.32, y, 1.69), (x + 0.32, y + 0.8, 1.75), "gold", front=name)
    model("portraits", frames)

    trees = Mesh()
    for x, h in ((-2.3, 0.9), (1.7, 1.15), (2.25, 0.8)):
        trees.box((x - 0.07, 0, 1.6), (x + 0.07, 0.35, 1.74), "log")
        for i, half in enumerate((0.3, 0.22, 0.13)):
            trees.box((x - half, 0.3 + i * h / 3.4, 1.67 - half / 2), (x + half, 0.3 + (i + 1) * h / 3.4, 1.67 + half / 2), "green")
    model("trees", trees)

    sealed = Mesh().box((-1.25, 0, 0.5), (-0.95, 2.4, 0.95), "stone_bricks").box((0.95, 0, 0.5), (1.25, 2.4, 0.95), "stone_bricks").box((-1.25, 2.2, 0.5), (1.25, 2.45, 0.95), "stone_bricks")
    sealed.box((-0.95, 0, 0.68), (-0.02, 2.2, 0.82), "metal").box((0.02, 0, 0.68), (0.95, 2.2, 0.82), "metal").box((-0.02, 0, 0.8), (0.02, 2.2, 0.81), "lamp_shade", glow=True)
    for y0, y1 in ((1.65, 0.85), (0.85, 1.65)):
        for i in range(12):
            a = (-0.95 + i * 0.16, y0 + (y1 - y0) * i / 12, 0.62)
            b = (-0.95 + (i + 1) * 0.16, y0 + (y1 - y0) * (i + 1) / 12, 0.62)
            sealed.rod(a, b, 0.09 if i % 2 else 0.055, "black_iron")
    sealed.box((-0.17, 1.05, 0.5), (0.17, 1.35, 0.6), "gold").box((-0.11, 1.35, 0.52), (-0.06, 1.48, 0.57), "iron").box((0.06, 1.35, 0.52), (0.11, 1.48, 0.57), "iron")
    sealed.box((-0.11, 1.45, 0.52), (0.11, 1.5, 0.57), "iron").box((-0.03, 1.13, 0.49), (0.03, 1.24, 0.5), "void")
    model("sealed_door", sealed)

    mouth = Mesh()
    for k, z in enumerate((0.4, 1.0, 1.6)):
        mouth.box((-1.5, 0, z), (-1.0, 1.75, z + 0.55), "stone_bricks").box((1.0, 0, z), (1.5, 1.75, z + 0.55), "stone_bricks")
        mouth.box((-1.5, 1.75, z), (1.5, 2.0, z + 0.55), "stone_bricks").box((-1.1, 2.0, z), (1.1, 2.2, z + 0.55), "stone_bricks")
        mouth.box((-0.9, 1.68, z + 0.2), (0.9, 1.75, z + 0.3), "black_iron")
    mouth.box((-1.0, 0, 2.14), (1.0, 1.75, 2.2), "void")
    for x in (-0.42, 0.34):
        mouth.box((x, 0.0, -1.0), (x + 0.08, 0.05, 2.1), "iron")
    for i in range(8):
        mouth.box((-0.6, 0.0, -0.9 + i * 0.4), (0.6, 0.03, -0.74 + i * 0.4), "log")
    model("tunnel", mouth)

    # A shipping container on two chains, and its ribs.
    box = Mesh().box((-1.75, 2.02, 0.7), (0.35, 2.82, 1.5), "red_dark")
    for x in (-1.45, 0.05):
        y = 2.82
        while y < 4.4:
            box.box((x - 0.035, y, 1.08), (x + 0.035, y + 0.11, 1.1), "iron")
            box.box((x - 0.012, y + 0.08, 1.06), (x + 0.012, y + 0.2, 1.12), "iron")
            y += 0.17
    model("container", box)
    LINES["container"] = [((-1.75 + k * 2.1 / 13, 2.08, 0.7), (-1.75 + k * 2.1 / 13, 2.76, 0.7)) for k in range(1, 13)]
    # The crosses of the crates' boards.
    LINES["crates"] = []
    for x, y, size in ((0.0, 0.0, 0.62), (0.68, 0.0, 0.5), (0.1, 0.62, 0.44)):
        LINES["crates"] += [((x, y + size, -size / 2), (x + size, y, -size / 2))]
    # The cap a guard dropped.
    model("guard_cap", Mesh().box((-0.2, 0.0, -0.2), (0.2, 0.16, 0.2), "black_iron").box((-0.2, 0.0, -0.36), (0.2, 0.03, -0.2), "black_iron")
          .box((-0.06, 0.06, -0.212), (0.06, 0.13, -0.2), "gold"))


def tall(meshes, height):
    """[meshes] scaled together so that the first stands [height] blocks high."""
    now = max(float(points[:, 1].max()) for points, *_ in meshes[0].quads)
    return [Mesh().add(mesh, scale=height / now) for mesh in meshes]


def characters():
    skin("scientist", "scientist.png", 52)
    skin("rowan", "npc/rowan.png")
    skin("police_1", "npc/police_1.png")
    skin("police_2", "npc/police_2.png")
    skin("guard_14", "npc/guard_14.png")
    skin("director", "dock_director.png", of="dock_director")
    skin("pale_14", "pale_man_14.png", 75, of="pale_man_14")
    skin("pale_14_glow", "pale_man_14_glowmask.png", of="pale_man_14")
    skin("vibration", "vibration_creature.png", 140, of="vibration_creature")
    skin("archivist", "archive_hunter.png", 60, of="archive_hunter")
    skin("archivist_glow", "archive_hunter_glowmask.png", of="archive_hunter")
    skin("patrol", "police_car.png")
    skin("patrol_glow", "police_car_glowmask.png")

    model("sci", scientist())
    model("sci_walk", walking(scientist), 9)
    model("sci_cough", [scientist(SLUMP), scientist({**SLUMP, "body": (44, 0, 0), "head": (26, 0, 6)})], 1.6)
    model("sci_ear", scientist(EAR))
    model("sci_push", [scientist(PUSH), scientist({**PUSH, "body": (14, 0, 0)})], 2)
    model("sci_turn", [scientist({**HOLD, "right_arm": (-70 - k, 0, -10), "left_arm": (-70 + k, 0, 10)}) for k in (-14, 0, 14, 0)], 5)
    model("sci_hold", scientist(HOLD))
    model("sci_crouch", figure(long_coat(), "scientist", CROUCH))
    model("sci_scared", [scientist(SCARED), scientist({**SCARED, "right_arm": (-160, 0, 34), "left_arm": (-126, 0, -34)})], 6)
    model("sci_listen", scientist(EAR, HEADPHONES))
    model("sci_look", scientist({"head": (-16, 0, 0), "right_arm": (-44, 0, -16)}))
    model("sci_door", scientist({"head": (6, 0, 14), "body": (6, 0, 0), "right_arm": (-78, 0, -8), "left_arm": (0, 0, -6)}))

    rowan = lambda pose: figure(PLAYER, "rowan", pose)
    model("rowan", rowan(POINT))
    model("rowan_stand", rowan(STAND))
    model("rowan_cuffed", figure(PLAYER, "rowan", CUFFED, extra={"right_arm": [((-7.6, 12.4, -2.4), (3.2, 1.4, 4.8), "iron")], "left_arm": [((4.4, 12.4, -2.4), (3.2, 1.4, 4.8), "iron")]}))
    for name in ("police_1", "police_2"):
        model(name, figure(PLAYER, name, {"right_arm": (-20, 0, 8), "left_arm": (-4, 0, -6)}))
    model("guard_14", figure(PLAYER, "guard_14", STAND))

    saw = lambda shake: figure("dock_director", "director", {"right_arm": (-26 + shake, 0, 6), "right_forearm": (-30, 0, 0), "left_arm": (-6, 0, -8), "head": (4 + shake, 0, 0)}, hide=("wrench",))
    model("director", [saw(0), saw(1.6)], 14)
    pale = [figure("pale_man_14", "pale_14", {"right_arm": (-6 - k, 0, 4 + k), "left_arm": (-6 - k, 0, -4 - k), "head": (k, 0, 0)}, glow="pale_14_glow") for k in (0, 2, 4, 2)]
    # The man, and the creature he turns into.
    model("change", [MODELS["guard_14"]["frames"][0], tall(pale, 2.4)[0]])
    model("creature", tall([figure("vibration_creature", "vibration", {"head": (k, 0, 0)}) for k in (0, 6, 0, -6)], 2.0), 3)
    steps = walking(lambda pose: figure("archive_hunter", "archivist", {k: v for k, v in pose.items() if "leg" in k}, glow="archivist_glow"), swing=18)
    model("archivist", tall(steps, 2.15), 6)

    car = lambda: Mesh()
    bones = news.police_car.skeleton()
    uv = news.police_car.pack(bones)
    flashes = []
    for flash in range(2):
        mesh = car()
        for bone_name, bone in bones.items():
            for i, (origin, size, kind, inflate, degrees) in enumerate(bone.cubes):
                faces = news.police_car.faces(*uv[(bone_name, i)], size)
                low = np.array(origin, float) - inflate
                high = np.array(origin, float) + np.array(size, float) + inflate
                matrix = about(bone.pivot, rotation(0, 0, 0))
                if degrees:
                    matrix = about(bone.pivot, rotation(-degrees, 0, 0))
                shine = kind.startswith("lit_") and not (bone_name == "light_red" and flash) and not (bone_name == "light_blue" and not flash)
                for side, key in (("left", "east"), ("right", "west"), ("bottom", "down"), ("top", "up"), ("front", "north"), ("back", "south")):
                    x, y, w, h = faces[key]
                    if w <= 0 or h <= 0:
                        continue
                    points = [(matrix @ np.append(p, 1.0))[:3] / 16.0 for p in corners(low, high)[side]]
                    mesh.quad(points, "patrol", (x, y, x + w, y + h), shine)
        flashes.append(mesh)
    model("patrol_car", flashes, 4)


# ------------------------------------------------------------------------------------------------ the camera and the pen

CANVAS = (1280, 1020)  # the drawing's own units (and the size it is worked out at)
FILL = (768, 612)  # the colour pictures


class Camera:
    """A lens a little below the character's middle, turned [yaw] about the vertical, its picture fitted to the canvas."""

    def __init__(self, yaw, eye=1.05, far=6.0):
        self.c, self.s = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
        self.eye, self.far, self.lens, self.shift, self.horizon = eye, far, 1000.0, 0.0, 0.0

    def project(self, p):
        p = np.asarray(p, float)
        x, y, z = p[..., 0], p[..., 1], p[..., 2]
        depth = x * self.s + z * self.c + self.far
        return np.stack([self.shift + self.lens * (x * self.c - z * self.s) / depth, self.horizon - self.lens * (y - self.eye) / depth, depth], -1)

    def fit(self, points, margin=0.92):
        pr = self.project(points)
        lo, hi = pr[:, :2].min(0), pr[:, :2].max(0)
        self.lens *= min(CANVAS[0] * margin / (hi[0] - lo[0]), CANVAS[1] * margin / (hi[1] - lo[1]))
        pr = self.project(points)
        lo, hi = pr[:, :2].min(0), pr[:, :2].max(0)
        self.shift = CANVAS[0] / 2 - (lo[0] + hi[0]) / 2
        self.horizon = (CANVAS[1] - (hi[1] - lo[1])) / 2 - lo[1]
        return self


def raster(mesh, camera):
    """The nearest depth and the texel's colour at every place of the canvas."""
    w, h = CANVAS
    depth = np.full((h, w), 1e9)
    colour = np.zeros((h, w, 3))
    for points, tex, (u0, v0, u1, v1), _ in mesh.quads:
        pr = camera.project(points)
        uvs = np.array([(u0, v0), (u0, v1), (u1, v1), (u1, v0)], float)
        image = TEXTURES[tex]
        for tri in ((0, 1, 2), (0, 2, 3)):
            p = pr[list(tri)]
            x0, y0 = max(int(p[:, 0].min()), 0), max(int(p[:, 1].min()), 0)
            x1, y1 = min(int(p[:, 0].max()) + 2, w), min(int(p[:, 1].max()) + 2, h)
            if x1 <= x0 or y1 <= y0:
                continue
            d = (p[1, 1] - p[2, 1]) * (p[0, 0] - p[2, 0]) + (p[2, 0] - p[1, 0]) * (p[0, 1] - p[2, 1])
            if abs(d) < 1e-9:
                continue
            ys, xs = np.mgrid[y0:y1, x0:x1] + 0.5
            a = ((p[1, 1] - p[2, 1]) * (xs - p[2, 0]) + (p[2, 0] - p[1, 0]) * (ys - p[2, 1])) / d
            b = ((p[2, 1] - p[0, 1]) * (xs - p[2, 0]) + (p[0, 0] - p[2, 0]) * (ys - p[2, 1])) / d
            c = 1 - a - b
            inside = (a >= -1e-6) & (b >= -1e-6) & (c >= -1e-6)
            inverse = a / p[0, 2] + b / p[1, 2] + c / p[2, 2]
            z = 1.0 / np.where(inverse > 1e-9, inverse, 1e-9)
            u = (a * uvs[tri[0], 0] / p[0, 2] + b * uvs[tri[1], 0] / p[1, 2] + c * uvs[tri[2], 0] / p[2, 2]) * z
            v = (a * uvs[tri[0], 1] / p[0, 2] + b * uvs[tri[1], 1] / p[1, 2] + c * uvs[tri[2], 1] / p[2, 2]) * z
            ui = np.clip(u, min(u0, u1), max(u0, u1) - 1e-3).astype(int)
            vi = np.clip(v, min(v0, v1), max(v0, v1) - 1e-3).astype(int)
            texel = image[vi, ui]
            ok = inside & (texel[..., 3] > 25) & (z < depth[y0:y1, x0:x1])
            depth[y0:y1, x0:x1][ok] = z[ok]
            colour[y0:y1, x0:x1][ok] = texel[..., :3][ok]
    return depth, colour


def segments(mesh):
    """Every face's opaque edges and the places where its texture changes colour, pieces of one line joined."""
    found = {}

    def keep(a, b):
        found[tuple(sorted((tuple(np.round(a, 3)), tuple(np.round(b, 3)))))] = (a, b)

    for points, tex, (u0, v0, u1, v1), _ in mesh.quads:
        cols, rows_ = int(abs(u1 - u0)), int(abs(v1 - v0))
        if not cols or not rows_:
            continue
        us = np.arange(u0, u1) if u1 > u0 else np.arange(u0 - 1, u1 - 1, -1)
        vs = np.arange(v0, v1) if v1 > v0 else np.arange(v0 - 1, v1 - 1, -1)
        at_texels = np.ix_(vs.astype(int), us.astype(int))
        solid = TEXTURES[tex][at_texels][..., 3] > 25
        shade = shades(tex)[at_texels] if tex in FEATURES else np.zeros(solid.shape, int)
        tl, bl, br, tr = points

        def at(i, j):
            fx, fy = i / cols, j / rows_
            return (tl * (1 - fx) + tr * fx) * (1 - fy) + (bl * (1 - fx) + br * fx) * fy

        for i in range(cols):
            if solid[0, i]:
                keep(at(i, 0), at(i + 1, 0))
            if solid[-1, i]:
                keep(at(i, rows_), at(i + 1, rows_))
        for j in range(rows_):
            if solid[j, 0]:
                keep(at(0, j), at(0, j + 1))
            if solid[j, -1]:
                keep(at(cols, j), at(cols, j + 1))

        def differs(j, i, k, m):
            return solid[j, i] != solid[k, m] or (solid[j, i] and shade[j, i] != shade[k, m])

        for j in range(rows_):
            for i in range(cols):
                if i + 1 < cols and differs(j, i, j, i + 1):
                    keep(at(i + 1, j), at(i + 1, j + 1))
                if j + 1 < rows_ and differs(j, i, j + 1, i):
                    keep(at(i, j + 1), at(i + 1, j + 1))
    return joined(list(found.values()))


def joined(found):
    """Pieces of one straight line that touch or overlap, as one."""
    lines = {}
    for a, b in found:
        d = b - a
        length = np.linalg.norm(d)
        if length < 1e-6:
            continue
        d = d / length
        if tuple(np.round(d, 2) + 0.0) < (0.0, 0.0, 0.0):
            d = -d
        o = a - d * (a @ d)
        lines.setdefault((tuple(np.round(d, 2) + 0.0), tuple(np.round(o, 2) + 0.0)), []).append((sorted((a @ d, b @ d)), d, o))
    out = []
    for group in lines.values():
        group.sort(key=lambda g: g[0][0])
        (lo, hi), d, o = group[0]
        for (a, b), *_ in group[1:]:
            if a > hi + 0.01:
                out.append((o + d * lo, o + d * hi))
                lo = a
            hi = max(hi, b)
        out.append((o + d * lo, o + d * hi))
    return out


def visible(lines, camera, depth):
    """The parts of the lines that nothing of their own layer stands in front of, on the canvas."""
    w, h = CANVAS
    pad = np.pad(depth, 3, constant_values=1e9)
    around = np.max(np.stack([pad[3 + dy:3 + dy + h, 3 + dx:3 + dx + w] for dy in (-3, 0, 3) for dx in (-3, 0, 3)]), 0)
    runs = []
    for a, b in lines:
        ends = camera.project(np.stack([a, b]))
        n = max(2, int(np.hypot(*(ends[1, :2] - ends[0, :2])) / 2) + 1)
        p = camera.project(a + (b - a) * np.linspace(0, 1, n)[:, None])
        on = (p[:, 0] >= 0) & (p[:, 0] < w) & (p[:, 1] >= 0) & (p[:, 1] < h)
        x, y = np.clip(p[:, 0].astype(int), 0, w - 1), np.clip(p[:, 1].astype(int), 0, h - 1)
        seen = on & (p[:, 2] <= around[y, x] + 0.012)
        start = None
        for i in range(n + 1):
            if i < n and seen[i]:
                start = i if start is None else start
            elif start is not None:
                if i - start >= 2 and np.hypot(*(p[i - 1, :2] - p[start, :2])) >= 3:
                    runs.append(np.array([p[start, :2], p[i - 1, :2]]))
                start = None
    return runs


def length(p):
    return float(np.hypot(*np.diff(p, axis=0).T).sum())


def by_hand(paths):
    """The order a hand would draw them in: the next stroke is the nearest to where the pen is, long ones first among equals."""
    order, pen, left = [], np.array([CANVAS[0] / 2, 0.0]), list(range(len(paths)))
    while left:
        best = min(left, key=lambda k: min(np.linalg.norm(paths[k][0] - pen), np.linalg.norm(paths[k][-1] - pen)) - 0.25 * min(120, length(paths[k])))
        left.remove(best)
        p = paths[best]
        if np.linalg.norm(p[-1] - pen) < np.linalg.norm(p[0] - pen):
            p = p[::-1]
        order.append(p)
        pen = p[-1]
    return order


# ------------------------------------------------------------------------------------------------ the colour


def colours(depth, colour, seed):
    """The colour of each thing, laid on in slanted chalk hatching, and the grain of the chalk."""
    w, h = CANVAS
    rng = np.random.default_rng(seed)
    grain = np.asarray(Image.fromarray((150 + 105 * rng.random((h // 3, w // 3))).astype(np.uint8)).resize(CANVAS, Image.BILINEAR), float) / 255
    ys, xs = np.mgrid[0:h, 0:w]
    hatch = ((xs + ys + 4 * np.sin(xs * 0.031) + 3 * np.sin(ys * 0.047)) % 11) < 6.5
    out = np.zeros((h, w, 4))
    out[..., :3] = np.clip(40 + colour * 0.95, 0, 255)
    out[..., 3] = (depth < 1e8) * np.where(hatch, 0.92, 0.3) * grain * 255
    return out


def save_colour(pixels, path):
    image = Image.fromarray(pixels.astype(np.uint8), "RGBA").resize(FILL, Image.LANCZOS)
    image.quantize(96, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(path, optimize=True)


def save_mask(depth, path):
    """Black where the thing is, so that what lies behind does not show through it."""
    pixels = np.zeros((CANVAS[1], CANVAS[0], 4), np.uint8)
    pixels[..., 3] = (depth < 1e8) * 255
    image = Image.fromarray(pixels, "RGBA").resize(FILL, Image.LANCZOS)
    image.quantize(16, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE).save(path, optimize=True)


# ------------------------------------------------------------------------------------------------ the red strokes


def rays(camera, at, r0, r1, angles):
    """Short strokes going out from a place, at [angles] in degrees (0 to the right, 90 up)."""
    c = camera.project(at)[:2]
    return [np.array([c + r * np.array([math.cos(math.radians(a)), -math.sin(math.radians(a))]) for r in (r0, r1)]) for a in angles]


def arcs(camera, at, radii, centre, half):
    """Sound: parts of circles round a place, [half] degrees to each side of [centre]."""
    c = camera.project(at)[:2]
    return [np.array([c + r * np.array([math.cos(math.radians(a)), -math.sin(math.radians(a))]) for a in np.linspace(centre - half, centre + half, 12)]) for r in radii]


def rings(camera, at, radii, start=200, end=340):
    """Circles on the floor, seen in perspective: a step that is heard."""
    return [camera.project(np.array([(at[0] + r * math.cos(math.radians(a)), at[1], at[2] + r * math.sin(math.radians(a))) for a in np.linspace(start, end, 16)]))[:, :2]
            for r in radii]


def curls(camera, at, height, count, seed):
    """Vapour rising."""
    c, r = camera.project(at)[:2], random.Random(seed)
    out = []
    for i in range(count):
        x = c[0] + (i - (count - 1) / 2) * 34 + r.uniform(-8, 8)
        out.append(np.array([(x + math.sin(k * 1.1 + i) * 9, c[1] - k * height / 8) for k in range(9)]))
    return out


def eyes(camera, at, wide, apart):
    c = camera.project(at)[:2]
    out = []
    for side in (-1, 1):
        x = c[0] + side * apart / 2
        for dy in (-3, 3):
            out.append(np.array([(x - wide / 2, c[1] + dy), (x + wide / 2, c[1] + dy)]))
    return out


def floor_marks(seed):
    """The ground, in a few broken strokes."""
    r = random.Random(seed)
    out = []
    for x0, x1, y in ((0.05, 0.19, 0.962), (0.23, 0.28, 0.978), (0.38, 0.64, 0.968), (0.69, 0.73, 0.974), (0.79, 0.94, 0.958)):
        out.append(np.array([(x0 * CANVAS[0], y * CANVAS[1]), (x1 * CANVAS[0], y * CANVAS[1] + r.uniform(-4, 4))]))
    return out


# ------------------------------------------------------------------------------------------------ the drawings


def put(name, x=0.0, z=0.0, ry=0.0, y=0.0, scale=1.0, frame=0):
    return (name, (x, y, z), ry, scale, frame)


def drawings():
    """Every drawing: the camera's turn, what stands behind, what stands in front and the red strokes."""
    return {
        # The opening: into the tunnel.
        "intro": {"yaw": -20, "back": [put("tunnel")], "front": [put("sci_walk", 0.05, -0.55, 180, scale=0.85, frame=1)],
                  "red": lambda c: []},
        # 1. The scientist, at the table where the first one fell ill.
        "scientist": {"yaw": -22, "back": [put("wall_lab")],
                      "front": [put("lab_table", 0.0, 0.1), put("flame", 0.0, 0.1), put("sci_hold", -0.85, 0.25, -58)],
                      "red": lambda c: curls(c, (0.36, 1.45, 0.55), 150, 2, 3) + curls(c, (1.45, 1.4, 0.55), 120, 2, 4)},
        # 2. Rowan and his loudspeakers.
        "rowan": {"yaw": -20, "back": [put("speaker", -1.45, 1.1, 0), put("speaker", 1.55, 1.1, 180)],
                  "front": [put("console", 0.55, 0.0), put("rowan", 0.55, 0.75), put("sci_ear", -1.15, -0.1, -48)],
                  "red": lambda c: arcs(c, (-0.75, 2.18, 1.1), (30, 55, 80), 0, 38) + arcs(c, (0.85, 2.18, 1.1), (30, 55, 80), 180, 38)},
        # 3. The catacombs: every step is heard.
        "catacombs": {"yaw": -18, "least": 17, "back": [put("arch", 0.35, -0.1), put("creature", 0.45, 0.9, 6)],
                      "front": [put("bones", 0.35, 0.0), put("sci_crouch", -1.45, -0.25, -70), put("lantern", -0.65, -0.55)],
                      "red": lambda c: rings(c, (-1.45, 0.02, -0.25), (0.26, 0.39, 0.52)) + eyes(c, (0.45, 1.72, 0.55), 16, 40)},
        # 4. The Archives: someone watches the maze.
        "archives": {"yaw": -22, "back": [put("cabinet", -1.55, 0.9, -16), put("cabinet", 1.7, 0.9, 16), put("cabinet", -0.6, 1.55), put("cabinet", 1.0, 1.55)],
                     "front": [put("archivist", 0.45, 0.2, 8), put("sci_crouch", -1.5, -0.35, -62), put("paper", 1.35, -0.1, y=1.75), put("paper", -0.75, 0.3, y=2.2), put("paper", 1.2, -0.55, y=0.03)],
                     "red": lambda c: rays(c, (0.45, 2.02, -0.05), 85, 125, (25, 60, 120, 155))},
        # 5. 1997: the dock, and the tape.
        "dock": {"yaw": -24, "back": [put("crane", -1.6, 1.3), put("crates", 0.95, 1.0)],
                 "front": [put("sci_listen", -0.75, 0.15, -40), put("recorder", 0.45, 0.0), put("reels", 0.45, 0.0)],
                 "red": lambda c: arcs(c, (0.6, 1.45, 0.1), (40, 70, 100), 90, 42)},
        # 6. The director, under the hanging containers.
        "director": {"yaw": -24, "back": [put("container")], "front": [put("director", 0.05, -0.1, 6), put("crates", 0.85, 0.5)],
                     "red": lambda c: rays(c, (-0.78, 1.72, -0.25), 55, 95, (105, 140, 175, 210))},
        # 7. Guard 14.
        "guard": {"yaw": -20, "back": [put("speaker", -1.75, 1.0, -12), put("portraits", 1.0, 0.0)],
                  "front": [put("change", 0.2, 0.2, -8, frame=1), put("shotgun", -0.9, -0.5, 8), put("guard_cap", 0.95, -0.35, 20)],
                  "red": lambda c: rays(c, (0.2, 1.55, 0.0), 120, 170, (20, 45, 70, 110, 135, 160)) + arcs(c, (-1.05, 2.18, 1.0), (30, 55, 80), 0, 38)},
        # 8. The end: Rowan leaves in handcuffs at dawn, the sun coming up behind.
        "ending": {"yaw": -16, "back": [put("patrol_car", -2.15, 0.9, 62)],
                   "front": [put("police_1", -0.55, 0.0, -14), put("rowan_cuffed", 0.35, -0.15, 4), put("police_2", 1.25, 0.0, 16)],
                   "lines": lambda c: arcs(c, (0.35, 1.7, 2.4), (190,), 90, 90) + rays(c, (0.35, 1.7, 2.4), 220, 290, (15, 40, 65, 90, 115, 140, 165)),
                   "red": lambda c: rays(c, (-2.15, 1.8, 0.85), 40, 80, (35, 65, 90, 115, 145))},
        # The sealed door; its red strokes are the knocks, shown when they sound.
        "door": {"yaw": -14, "back": [], "front": [put("sealed_door"), put("sci_door", -1.1, 0.0, -58)],
                 "red": lambda c: arcs(c, (1.05, 1.35, 0.5), (45, 80, 115), 0, 40)},
        # The thank-you window.
        "thanks": {"yaw": -18, "back": [], "front": [put("sci", 0.0, 0.0, -24)], "red": lambda c: []},
    }


def layer_mesh(items):
    mesh, extra = Mesh(), []
    for name, at, ry, scale, frame in items:
        frames = MODELS[name]["frames"]
        mesh.add(frames[min(frame, len(frames) - 1)], at=at, ry=ry, scale=scale)
        matrix = moved(at) @ about((0, 0, 0), rotation(0, ry, 0))
        extra += [tuple((matrix @ np.append(np.array(p, float) * scale, 1.0))[:3] for p in line) for line in LINES.get(name, ())]
    return mesh, extra


def flat_points(path):
    return [int(round(float(v))) for point in path for v in point]


def main():
    paint_blocks()
    props()
    characters()

    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob("*.png"):
        old.unlink()
    data = {"canvas": list(CANVAS), "drawings": {}}
    for index, (name, spec) in enumerate(drawings().items()):
        layers = {side: layer_mesh(spec[side]) for side in ("back", "front")}
        points = np.concatenate([quad[0] for mesh, _ in layers.values() for quad in mesh.quads])
        camera = Camera(spec["yaw"]).fit(points[points[:, 1] < 3.05], 0.9)
        out = {}
        for side, (mesh, extra) in layers.items():
            behind = spec.get("lines", lambda _: [])(camera) if side == "back" else []
            if not mesh.quads:
                out[side] = []
                continue
            depth, colour = raster(mesh, camera)
            runs = visible(segments(mesh) + extra, camera, depth)
            if side == "front":
                runs += floor_marks(index)
                save_mask(depth, OUT / f"{name}_mask.png")
            if side == "back":
                # A thing made of many small boxes keeps only its longer lines.
                runs = [p for p in runs if length(p) >= spec.get("least", 0)]
            runs += behind
            out[side] = [flat_points(p) for p in by_hand(runs)]
            save_colour(colours(depth, colour, index * 2 + (side == "front")), OUT / f"{name}_{side}.png")
        out["red"] = [flat_points(p) for p in spec["red"](camera)]
        data["drawings"][name] = out
        print(f"{name}: {len(out['back'])} + {len(out['front'])} strokes")
    STAGE.parent.mkdir(parents=True, exist_ok=True)
    STAGE.write_text(json.dumps(data, separators=(",", ":")) + "\n")
    print(f"strokes file {STAGE.stat().st_size // 1024} KB, pictures {sum(p.stat().st_size for p in OUT.glob('*.png')) // 1024} KB")


if __name__ == "__main__":
    main()
