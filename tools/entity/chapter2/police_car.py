"""
The patrol car of the game's ending (Chapter 2 Level 4's exit): a black and white saloon of the 1990s for GeckoLib.

Run after changing anything here (from the repository root):   python3 tools/entity/chapter2/police_car.py

Writes into src/main/resources/assets/every_tunnel/ (committed with the mod):
  geo/entity/police_car.geo.json                 bones and cubes (Bedrock geometry, 16 units = 1 block)
  animations/entity/police_car.animation.json    an empty one: the game turns the wheels, swings the doors and flashes the lights itself
  textures/entity/police_car.png                 the paint, box UV, SCALE pixels per unit
  textures/entity/police_car_glowmask.png        what glows: the lit halves of the light bar, the head and tail lamps
and the entity's name in the lang files (tools/lang/src/chapter2); in tools/entity/chapter2/output/ (git-ignored) a side and front view.

Conventions (Bedrock / GeckoLib): the car faces north (-z), its left side (the driver's) is +x. The bones the game moves:
wheel_fl, wheel_fr, wheel_rl, wheel_rr (they spin about x), door_front_left and door_rear_left (they swing about their front edge),
light_red and light_blue (the lit halves of the light bar, shown in turns).
"""

import json
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
sys.path.insert(0, str(ROOT / "tools" / "lang" / "common"))
import langfiles  # noqa: E402

ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "every_tunnel"
OUT = HERE / "output"

LAYOUT = 256
SCALE = 2

BLACK, BLACK_DARK, BLACK_LIGHT = (22, 23, 27), (13, 14, 17), (40, 42, 50)
WHITE, WHITE_SHADE = (226, 228, 230), (184, 188, 196)
GLASS, GLASS_GLINT = (34, 46, 60), (78, 100, 122)
CHROME, CHROME_DARK = (170, 174, 180), (112, 116, 124)
TYRE, HUB = (18, 18, 20), (150, 154, 160)
RED, RED_LIT = (108, 22, 20), (255, 70, 50)
BLUE, BLUE_LIT = (22, 40, 108), (70, 130, 255)
LAMP, TAIL = (248, 240, 205), (150, 24, 20)
GOLD = (210, 172, 70)

LETTERS = {
    "P": ("111", "101", "111", "100", "100"), "O": ("111", "101", "101", "101", "111"), "L": ("100", "100", "100", "100", "111"),
    "I": ("111", "010", "010", "010", "111"), "C": ("111", "100", "100", "100", "111"), "E": ("111", "100", "110", "100", "111"),
}


class Bone:
    def __init__(self, name, parent, pivot):
        self.name, self.parent, self.pivot = name, parent, list(pivot)
        self.cubes = []  # (origin, size, painter kind, inflate, degrees about x round the bone's pivot)


def skeleton():
    """Bones and cubes, in model units (y up from the road, front towards -z, the driver's side +x)."""
    b = {}

    def bone(name, parent, pivot):
        b[name] = Bone(name, parent, pivot)

    def cube(bone_name, origin, size, kind, inflate=0.0, turn=0):
        b[bone_name].cubes.append((list(origin), list(size), kind, inflate, turn))

    bone("root", None, (0, 0, 0))
    cube("root", (-15, 5, -36), (30, 10, 24), "front")        # bonnet and front wings
    cube("root", (-15, 5, -12), (30, 2, 26), "sill")          # the floor under the doors
    cube("root", (-15, 7, -12), (15, 8, 26), "side_right")    # the passenger's side, both doors painted on it
    cube("root", (0, 7, -12), (1, 8, 26), "inside")           # behind the driver's doors: dark, seen when one is open
    cube("root", (-15, 5, 14), (30, 10, 22), "rear")          # boot and rear wings
    cube("root", (-14, 24, -9), (28, 2, 22), "roof")
    cube("root", (-14, 15, -12), (28, 9, 1), "windscreen", -0.01)
    cube("root", (-14, 15, 15), (28, 9, 1), "rear_window", -0.01)
    cube("root", (-14, 15, -11), (1, 9, 26), "glass_right", -0.02)
    for x in (13, -14):                                        # the pillars between the windows
        cube("root", (x, 15, 1), (1, 9, 2), "pillar")
    cube("root", (-13, 8, -4), (10, 9, 3), "seat")
    cube("root", (3, 8, -4), (10, 9, 3), "seat")
    cube("root", (-13, 8, 8), (26, 9, 3), "seat")
    cube("root", (-16, 5, -38), (32, 4, 3), "bumper")
    cube("root", (-16, 5, 35), (32, 4, 3), "bumper")
    for x in (-13, 7):
        cube("root", (x, 9, -36.4), (6, 4, 1), "headlamp")
        cube("root", (x, 9, 35.4), (6, 4, 1), "taillamp")
    cube("root", (-6, 9, -36.3), (12, 4, 1), "grille")
    cube("root", (-11, 26, -2), (22, 1, 5), "bar_base")
    cube("root", (-10, 27, -1.5), (9, 3, 4), "bar_red")
    cube("root", (1, 27, -1.5), (9, 3, 4), "bar_blue")
    cube("root", (-1, 27, -1.5), (2, 3, 4), "bar_base")
    bone("light_red", "root", (-5.5, 28.5, 0.5))
    cube("light_red", (-10, 27, -1.5), (9, 3, 4), "lit_red", 0.3)
    bone("light_blue", "root", (5.5, 28.5, 0.5))
    cube("light_blue", (1, 27, -1.5), (9, 3, 4), "lit_blue", 0.3)
    for name, z in (("door_front_left", -12), ("door_rear_left", 2)):
        length = 14 if name == "door_front_left" else 12
        bone(name, "root", (14, 10, z))
        cube(name, (14, 7, z), (1, 8, length), "door_front" if name == "door_front_left" else "door_rear")
        cube(name, (13, 15, z + 1), (1, 9, length - 2), "door_window", -0.02)
    for name, x, z, out in (("wheel_fl", 12.5, -30, 1), ("wheel_fr", -17.5, -30, -1), ("wheel_rl", 12.5, 19, 1), ("wheel_rr", -17.5, 19, -1)):
        middle = z + 5.5
        bone(name, "root", (x + 2.5, 5.5, middle))
        # The tyre: six bars through the hub make twelve sides. Each a hair thinner, so that no two faces share a plane.
        for n in range(6):
            cube(name, (x, 0, middle - 1.5), (5, 11, 3), "tyre", -0.02 * n, n * 30)
        hub = x + 4.5 if out > 0 else x - 0.5                  # its outer face
        for n in range(4):
            cube(name, (hub, 2.5, middle - 1.5), (1, 6, 3), "hub", -0.22 - 0.02 * n, n * 45)
        cube(name, (hub + 0.3 * out, 4.5, middle - 1), (1, 2, 2), "cap", -0.1)
        cube(name, (hub + 0.3 * out, 7, middle - 0.5), (1, 1, 1), "mark", -0.1)    # off the middle, so that the turning shows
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
            raise SystemExit(f"the car's cubes do not fit in a {LAYOUT}x{LAYOUT} texture")
        uv[(bn, i)] = (x, y)
        x += w
        shelf = max(shelf, h)
    return uv


def faces(u, v, size):
    """Pixel rectangles (x0, y0, width, height) of each face in box UV (Bedrock/Blockbench layout)."""
    w, h, d = (math.ceil(s) for s in size)
    r = {
        "up": (u + d, v, w, d), "down": (u + d + w, v, w, d),
        "east": (u, v + d, d, h), "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h),
    }
    return {k: tuple(c * SCALE for c in rect) for k, rect in r.items()}


def fill(img, rect, colour, x=0, y=0, w=None, h=None):
    """A block of [colour] inside the face [rect], in pixels from its top left corner; clipped to the face."""
    x0, y0, fw, fh = rect
    w, h = fw if w is None else w, fh if h is None else h
    for yy in range(max(0, y), min(fh, y + h)):
        for xx in range(max(0, x), min(fw, x + w)):
            img.putpixel((x0 + xx, y0 + yy), (*colour, 255))


def word(img, rect, text, colour, y):
    width = len(text) * 4 - 1
    start = (rect[2] - width) // 2
    for n, letter in enumerate(text):
        for row, bits in enumerate(LETTERS[letter]):
            for col, on in enumerate(bits):
                if on == "1":
                    fill(img, rect, colour, start + n * 4 + col, y + row, 1, 1)


def body_face(img, rect, colour, edge):
    fill(img, rect, colour)
    fill(img, rect, edge, 0, rect[3] - 2, rect[2], 2)


def door_paint(img, rect, lettered):
    """A white door with its seams, its handle and, on the front ones, POLICE and a shield."""
    fill(img, rect, WHITE)
    fill(img, rect, WHITE_SHADE, 0, rect[3] - 2, rect[2], 2)
    fill(img, rect, BLACK_DARK, 0, 0, 1, rect[3])
    fill(img, rect, BLACK_DARK, rect[2] - 1, 0, 1, rect[3])
    fill(img, rect, CHROME_DARK, rect[2] - 6, 2, 4, 1)
    if lettered:
        word(img, rect, "POLICE", BLACK_DARK, 5)
        fill(img, rect, GOLD, rect[2] // 2 - 2, 11, 4, 3)


def glass_face(img, rect):
    fill(img, rect, GLASS)
    for i in range(rect[3]):
        fill(img, rect, GLASS_GLINT, 3 + i // 2, rect[3] - 1 - i, 2, 1)
    fill(img, rect, BLACK_DARK, 0, 0, rect[2], 1)
    fill(img, rect, BLACK_DARK, 0, rect[3] - 1, rect[2], 1)


def paint(img, glow, kind, f):
    every = list(f.values())
    if kind in ("front", "rear"):
        for name, rect in f.items():
            body_face(img, rect, BLACK, BLACK_DARK)
        fill(img, f["up"], BLACK_LIGHT, 4, 0, 1, f["up"][3])
        fill(img, f["up"], BLACK_LIGHT, f["up"][2] - 5, 0, 1, f["up"][3])
        for side in ("east", "west"):
            fill(img, f[side], CHROME_DARK, 0, 8, f[side][2], 1)
    elif kind == "side_right":
        for rect in every:
            body_face(img, rect, WHITE, WHITE_SHADE)
        for side in ("east", "west"):
            w = f[side][2]
            door_paint(img, (f[side][0], f[side][1], w // 2 + 2, f[side][3]), True)
            door_paint(img, (f[side][0] + w // 2 + 2, f[side][1], w - w // 2 - 2, f[side][3]), False)
    elif kind in ("door_front", "door_rear"):
        for rect in every:
            fill(img, rect, WHITE)
        for side in ("east", "west"):
            door_paint(img, f[side], kind == "door_front")
    elif kind == "roof":
        for rect in every:
            body_face(img, rect, WHITE, WHITE_SHADE)
    elif kind in ("windscreen", "rear_window"):
        for rect in every:
            fill(img, rect, BLACK_DARK)
        for side in ("north", "south"):
            glass_face(img, f[side])
    elif kind in ("glass_right", "door_window"):
        for rect in every:
            fill(img, rect, BLACK_DARK)
        for side in ("east", "west"):
            glass_face(img, f[side])
    elif kind in ("headlamp", "taillamp"):
        colour = LAMP if kind == "headlamp" else TAIL
        for rect in every:
            fill(img, rect, CHROME_DARK)
        lit = f["north" if kind == "headlamp" else "south"]
        fill(img, lit, colour, 1, 1, lit[2] - 2, lit[3] - 2)
        fill(glow, lit, colour, 1, 1, lit[2] - 2, lit[3] - 2)
    elif kind == "grille":
        for rect in every:
            fill(img, rect, BLACK_DARK)
        for y in range(1, f["north"][3], 2):
            fill(img, f["north"], CHROME_DARK, 0, y, f["north"][2], 1)
    elif kind in ("lit_red", "lit_blue", "bar_red", "bar_blue"):
        colour = {"lit_red": RED_LIT, "lit_blue": BLUE_LIT, "bar_red": RED, "bar_blue": BLUE}[kind]
        for rect in every:
            fill(img, rect, colour)
            if kind.startswith("lit"):
                fill(glow, rect, colour)
    else:
        colour = {"tyre": TYRE, "hub": HUB, "cap": CHROME_DARK, "mark": BLACK_DARK, "sill": BLACK_DARK, "inside": (30, 26, 26), "pillar": BLACK, "seat": (44, 40, 40), "bumper": CHROME, "bar_base": CHROME_DARK}[kind]
        for rect in every:
            fill(img, rect, colour)
        if kind == "bumper":
            for rect in every:
                fill(img, rect, CHROME_DARK, 0, rect[3] - 2, rect[2], 2)


def texture(bones, uv):
    size = LAYOUT * SCALE
    img, glow = Image.new("RGBA", (size, size), (0, 0, 0, 0)), Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for bn, bone in bones.items():
        for i, (_, s, kind, _, _) in enumerate(bone.cubes):
            paint(img, glow, kind, faces(*uv[(bn, i)], s))
    return img, glow


def geo(bones, uv):
    out = []
    for bn, bone in bones.items():
        entry = {"name": bn, "pivot": bone.pivot}
        if bone.parent:
            entry["parent"] = bone.parent
        cubes = []
        for i, (o, s, _, inflate, turn) in enumerate(bone.cubes):
            c = {"origin": o, "size": s, "uv": list(uv[(bn, i)])}
            if inflate:
                c["inflate"] = inflate
            if turn:
                c["pivot"], c["rotation"] = bone.pivot, [turn, 0, 0]
            cubes.append(c)
        if cubes:
            entry["cubes"] = cubes
        out.append(entry)
    return {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.police_car", "texture_width": LAYOUT, "texture_height": LAYOUT,
                        "visible_bounds_width": 7, "visible_bounds_height": 3, "visible_bounds_offset": [0, 1, 0]},
        "bones": out}]}


def views(bones, uv, img):
    """A side view (from the driver's side) and a front view, the faces' pixels stretched onto their cubes: enough to check the paint and the wheels."""
    scale = 6
    sheet = Image.new("RGBA", ((84 + 44) * scale, 36 * scale), (120, 124, 132, 255))
    draw = ImageDraw.Draw(sheet)
    for view, ox in (("side", 42), ("front", 84 + 22)):
        drawn = []
        for bn, bone in bones.items():
            if bn.startswith("light_"):
                continue
            for i, (o, s, _, inflate, turn) in enumerate(bone.cubes):
                f = faces(*uv[(bn, i)], s)
                if view == "side":
                    drawn.append((o[0] + s[0], o[2] - inflate, o[1] - inflate, s[2] + 2 * inflate, s[1] + 2 * inflate, f["east"], turn, bone.pivot))
                else:
                    drawn.append((-o[2], o[0], o[1], s[0], s[1], f["north"], 0, bone.pivot))
        for _, a, y, w, h, rect, turn, pivot in sorted(drawn, key=lambda d: d[0]):
            tile = img.crop((rect[0], rect[1], rect[0] + rect[2], rect[1] + rect[3]))
            if turn:
                c, sn = math.cos(math.radians(turn)), math.sin(math.radians(turn))
                corners = [(a, y), (a + w, y), (a + w, y + h), (a, y + h)]
                turned = [(pivot[2] + (z - pivot[2]) * c - (v - pivot[1]) * sn, pivot[1] + (z - pivot[2]) * sn + (v - pivot[1]) * c) for z, v in corners]
                draw.polygon([((ox + z) * scale, (33 - v) * scale) for z, v in turned], fill=tile.getpixel((0, 0)))
                continue
            tile = tile.resize((max(1, round(w * scale)), max(1, round(h * scale))), Image.NEAREST)
            sheet.alpha_composite(tile, (round((ox + a) * scale), round((33 - y - h) * scale)))
    return sheet


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def main():
    bones = skeleton()
    uv = pack(bones)
    img, glow = texture(bones, uv)
    write_json(ASSETS / "geo" / "entity" / "police_car.geo.json", geo(bones, uv))
    write_json(ASSETS / "animations" / "entity" / "police_car.animation.json", {"format_version": "1.8.0", "animations": {}})
    img.save(ASSETS / "textures" / "entity" / "police_car.png")
    glow.save(ASSETS / "textures" / "entity" / "police_car_glowmask.png")
    langfiles.update("chapter2", "en_us", {"entity.every_tunnel.police_car": "Police Car"})
    langfiles.update("chapter2", "es_es", {"entity.every_tunnel.police_car": "Coche de policía"})
    OUT.mkdir(parents=True, exist_ok=True)
    views(bones, uv, img).save(OUT / "police_car_preview.png")
    print(f"police car: {sum(len(b.cubes) for b in bones.values())} cubes; preview in {OUT.relative_to(ROOT)}/police_car_preview.png")


if __name__ == "__main__":
    main()
