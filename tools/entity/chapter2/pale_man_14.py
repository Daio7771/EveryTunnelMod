"""
Chapter 2 Level 4's last fight for GeckoLib: Pale Man 14, the Pale man's body (`tools/entity/common/pale_man.py`) grown thick with muscle, bare
chested, with the purple gem that grew out of his back, the only place a shot counts. Also the art of the fight's two items.

Run after changing anything here or in the Pale man's tool (from the repository root):   python3 tools/entity/chapter2/pale_man_14.py

Writes into src/main/resources/assets/every_tunnel/ (committed with the mod):
  geo/entity/pale_man_14.geo.json                  the Pale man's bones, thicker, with the gem on the torso's back
  animations/entity/pale_man_14.animation.json     idle, walk, roar, charge, swipe, stunned, grow, death, dead
  textures/entity/pale_man_14.png, _glowmask.png   the eyes and the gem glow
  textures/item/shotgun.png, shotgun_shell.png     and their models/item/*.json
"""

import math
import random
import sys
from pathlib import Path

from PIL import Image

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('entity')
import pale_man as pm  # noqa: E402
import pose  # noqa: E402
from pose import pose_keys  # noqa: E402

ASSETS = pm.ASSETS
# A bigger sheet: the thick limbs do not fit the Pale man's.
pm.LAYOUT = 128
pm.PX = pm.LAYOUT * pm.SCALE
pm.EYE = (178, 96, 255)
GEM, GEM_LIGHT, GEM_DARK = (150, 70, 230), (218, 170, 255), (78, 32, 130)

# How much thicker (width and depth, about the bone's pivot) each part is than the Pale man's.
BULK = {"root": 1.45, "thigh": 1.8, "shin": 1.6, "torso": 1.75, "neck": 1.9, "head": 1.15, "arm": 2.1, "forearm": 2.0, "hand": 1.5}


def thicker(value, pivot, factor):
    return round((pivot + (value - pivot) * factor) * 4) / 4


def skeleton():
    bones = pm.skeleton()
    for name, bone in bones.items():
        factor = BULK[name.split("_")[-1]]
        cubes = []
        for origin, size, kind, inflate in bone.cubes:
            if kind.startswith(("shirt", "sleeve")):
                continue  # bare chested: the clothes did not survive
            new_origin = [thicker(origin[0], bone.pivot[0], factor), origin[1], thicker(origin[2], bone.pivot[2], factor)]
            new_size = [round(size[0] * factor * 2) / 2, size[1], round(size[2] * factor * 2) / 2]
            cubes.append((new_origin, new_size, kind, inflate))
        bone.cubes = cubes
    # The arms' pivots move out with the shoulders.
    for side, sign in (("left", 1), ("right", -1)):
        for part in ("arm", "forearm", "hand"):
            bone = bones[f"{side}_{part}"]
            bone.pivot[0] += 3.0 * sign
            bone.cubes = [([o[0] + 3.0 * sign, o[1], o[2]], s, k, i) for o, s, k, i in bone.cubes]
    torso = bones["torso"]
    for side in (-1, 1):  # slabs of chest and the hump of the shoulders
        torso.cubes.append(([0.25 if side > 0 else -5.75, 30.5, -5.0], [5.5, 4.5, 2.0], "chest", 0.0))
        torso.cubes.append(([2.0 if side > 0 else -8.0, 33.5, -2.0], [6.0, 4.0, 5.0], "upper_arm", 0.0))
    back = 3.0  # the back's face (+z)
    bones["gem"] = pm.Bone("gem", "torso", (0, 32, back), (0, 0, 0))
    for origin, size in (([-2.0, 29.5, back], [4, 6, 2]), ([-1.0, 31.0, back + 2], [2, 3, 2]),
                         ([1.5, 34.0, back], [2, 3, 2]), ([-3.5, 28.5, back], [2, 3, 1])):
        bones["gem"].cubes.append((origin, size, "gem", 0.0))
    return bones


def paint_gem(painter, rects):
    for x0, y0, x1, y1 in rects.values():
        for y in range(y0, y1):
            for x in range(x0, x1):
                edge = x in (x0, x1 - 1) or y in (y0, y1 - 1)
                facet = (x - x0 + y - y0) % 5 == 0
                c = GEM_DARK if edge else GEM_LIGHT if facet else GEM
                d = painter.rng.randint(-10, 10)
                colour = (*[max(0, min(255, v + d)) for v in c], 255)
                painter.img.putpixel((x, y), colour)
                painter.glow.putpixel((x, y), colour)


def animations():
    """His moves, every one kept on the floor by `pose.ground`. The two of the cinematics: `grow` (out of the guard's size, `core.Ch2L4BossScripts.GROW_TICKS`) and `death`
    (`Ch2L4BossScripts`' CRACK, SHATTER, KNEES and LAND ticks are its seconds; change one, change both)."""
    k, swing = pm.keys, pm.swing
    a = {}
    skin = skeleton()

    def add(name, length, bones, loop=True):
        anim = {"loop": loop if loop else "hold_on_last_frame", "animation_length": length, "bones": bones}
        a[f"animation.pale_man_14.{name}"] = pose.ground(skin, anim)

    add("idle", 3.0, {"torso": {"rotation": swing(3.0, 2.5)}, "left_arm": {"rotation": swing(3.0, 3.0, math.pi / 2, offset=(0, 0, -8))},
                      "right_arm": {"rotation": swing(3.0, 3.0, math.pi, offset=(0, 0, 8))}})
    walk = 1.4
    add("walk", walk, {
        "left_thigh": {"rotation": swing(walk, 26, offset=(-6, 0, 0))}, "right_thigh": {"rotation": swing(walk, 26, math.pi, offset=(-6, 0, 0))},
        "left_shin": {"rotation": swing(walk, 14, -math.pi / 2, offset=(14, 0, 0))}, "right_shin": {"rotation": swing(walk, 14, math.pi / 2, offset=(14, 0, 0))},
        "left_arm": {"rotation": swing(walk, 14, math.pi, offset=(0, 0, -10))}, "right_arm": {"rotation": swing(walk, 14, offset=(0, 0, 10))},
        "root": {"position": swing(walk / 2, 0.7, offset=(0, -1.0, 0), axis=1)}})
    add("roar", 1.2, {
        "torso": {"rotation": k((0, (0, 0, 0)), (0.35, (-18, 0, 0)), (0.9, (28, 0, 0)), (1.2, (26, 0, 0)))},
        "head": {"rotation": k((0, (0, 0, 0)), (0.35, (-34, 0, 0)), (1.2, (-30, 0, 0)))},
        "left_arm": {"rotation": k((0, (0, 0, 0)), (0.35, (20, 0, -55)), (1.2, (25, 0, -35)))},
        "right_arm": {"rotation": k((0, (0, 0, 0)), (0.35, (20, 0, 55)), (1.2, (25, 0, 35)))}}, loop=False)
    run = 0.5
    add("charge", run, {
        "torso": {"rotation": k((0, (38, 0, 0)))}, "neck": {"rotation": k((0, (-30, 0, 0)))},
        "left_thigh": {"rotation": swing(run, 52, offset=(-20, 0, 0))}, "right_thigh": {"rotation": swing(run, 52, math.pi, offset=(-20, 0, 0))},
        "left_shin": {"rotation": swing(run, 30, -math.pi / 2, offset=(40, 0, 0))}, "right_shin": {"rotation": swing(run, 30, math.pi / 2, offset=(40, 0, 0))},
        "left_arm": {"rotation": swing(run, 30, math.pi, offset=(30, 0, -20))}, "right_arm": {"rotation": swing(run, 30, offset=(30, 0, 20))},
        "root": {"position": swing(run / 2, 0.9, offset=(0, -2.5, 0), axis=1)}})
    add("swipe", 1.0, {
        "torso": {"rotation": k((0, (0, 0, 0)), (0.6, (-8, -35, 0)), (0.75, (20, 35, 0)), (1.0, (6, 0, 0)))},
        "right_arm": {"rotation": k((0, (0, 0, 0)), (0.6, (-95, 0, 70)), (0.75, (-75, -60, -10)), (1.0, (-10, 0, 8)))}}, loop=False)
    add("stunned", 1.6, {
        "torso": {"rotation": k((0, (30, 0, 6)), (0.8, (30, 0, -6)), (1.6, (30, 0, 6)))},
        "head": {"rotation": k((0, (20, -14, 10)), (0.8, (20, 14, -10)), (1.6, (20, -14, 10)))},
        "left_arm": {"rotation": k((0, (-18, 0, -6)))}, "right_arm": {"rotation": k((0, (-18, 0, 6)))},
        "left_thigh": {"rotation": k((0, (-14, 0, -6)))}, "right_thigh": {"rotation": k((0, (-14, 0, 6)))},
        "left_shin": {"rotation": k((0, (26, 0, 0)))}, "right_shin": {"rotation": k((0, (26, 0, 0)))},
        "root": {"position": k((0, (0, -2.5, 0)))}})
    hang = {"left_arm": (0, 0, -8), "right_arm": (0, 0, 8)}
    # Out of the guard: a man's size and folded over himself, he grows in three heaves, each followed by a shudder; the gem breaks out of his back at the last.
    ball = {"torso": (58, 0, 0), "head": (34, 0, 0), "left_arm": (-52, 0, 24), "right_arm": (-52, 0, -24), "left_forearm": (-60, 0, 0), "right_forearm": (-60, 0, 0),
            "left_thigh": (-52, 0, -8), "right_thigh": (-52, 0, 8), "left_shin": (92, 0, 0), "right_shin": (92, 0, 0)}
    half = {"torso": (40, 12, 5), "head": (-8, -14, 0), "left_arm": (-34, 0, -34), "right_arm": (-60, 0, 10), "left_forearm": (-40, 0, 0), "right_forearm": (-70, 0, 0),
            "left_thigh": (-34, 0, -8), "right_thigh": (-30, 0, 8), "left_shin": (58, 0, 0), "right_shin": (54, 0, 0)}
    most = {"torso": (28, -14, -5), "head": (-26, 12, 0), "left_arm": (-64, 0, -12), "right_arm": (-20, 0, 44), "left_forearm": (-66, 0, 0), "right_forearm": (-30, 0, 0),
            "left_thigh": (-20, 0, -8), "right_thigh": (-22, 0, 8), "left_shin": (34, 0, 0), "right_shin": (38, 0, 0)}
    burst = {"torso": (-24, 0, 0), "head": (-36, 0, 0), "left_arm": (24, 0, -78), "right_arm": (24, 0, 78), "left_forearm": (-24, 0, 0), "right_forearm": (-24, 0, 0),
             "left_thigh": (-6, 0, -10), "right_thigh": (-6, 0, 10), "left_shin": (14, 0, 0), "right_shin": (14, 0, 0)}
    frames = {0: ball, 0.45: ({**half}, "easeOutCubic"), 0.85: {"torso": (46, 6, 0), "head": (6, 0, 0)}, 1.15: ({**most}, "easeOutCubic"), 1.6: {"torso": (36, -4, 0), "head": (4, 4, 0)},
              1.95: (burst, "easeOutCubic"), 2.3: {"torso": (-20, 0, 0)}, 2.8: {**{n: (0, 0, 0) for n in ball}, **hang}}
    grow = pose_keys({}, frames)
    size = lambda v: [v, v, v]
    grow["root"] = {"scale": k((0, size(0.52)), (0.12, size(0.5)), (0.45, size(0.7)), (0.85, size(0.66)), (1.15, size(0.86)), (1.6, size(0.82)), (1.95, size(1.05)), (2.3, size(1.0)), (2.8, size(1.0)))}
    grow["gem"] = {"scale": k((0, size(0.01)), (1.6, size(0.01)), (1.95, size(1.35)), (2.2, size(1.0)), (2.8, size(1.0)))}
    add("grow", 2.8, grow, loop=False)

    # The shot that kills him: thrown forward, a step to hold himself, his hands go back for the gem as it cracks; it bursts, he is wrung backwards, his knees go,
    # he sways on them and goes down on his face, turning on his hips, so that he takes as much floor behind his feet as ahead of them.
    knees = {"left_thigh": (4, 0, -7), "right_thigh": (-4, 0, 7), "left_shin": (86, 0, 0), "right_shin": (94, 0, 0)}
    death = pose_keys({}, {
        0: {"root": (0, 0, 0), "torso": (0, 0, 0), "head": (0, 0, 0), **hang, "left_forearm": (0, 0, 0), "right_forearm": (0, 0, 0), "left_thigh": (0, 0, 0), "right_thigh": (0, 0, 0),
            "left_shin": (0, 0, 0), "right_shin": (0, 0, 0)},
        0.18: ({"torso": (38, 8, 0), "head": (-30, 0, 0), "left_arm": (36, 0, -34), "right_arm": (30, 0, 40), "left_thigh": (-34, 0, -4), "left_shin": (40, 0, 0), "right_thigh": (18, 0, 4), "right_shin": (16, 0, 0)}, "easeOutCubic"),
        0.75: {"torso": (24, -10, -6), "head": (14, 8, 0), "left_arm": (-14, 0, -14), "right_arm": (-18, 0, 12), "left_thigh": (-16, 0, -7), "left_shin": (30, 0, 0), "right_thigh": (-22, 0, 7), "right_shin": (36, 0, 0)},
        1.2: {"torso": (6, 14, 4), "head": (-12, 24, 0), "left_arm": (52, 0, -14), "left_forearm": (-74, 0, 0), "right_arm": (56, 0, 12), "right_forearm": (-80, 0, 0)},
        1.45: ({"torso": (12, 8, -4), "head": (-4, 16, 6)}, "linear"),
        1.6: ({"torso": (2, 16, 5), "head": (-18, 26, -6)}, "linear"),
        1.75: ({"torso": (12, 9, -5), "head": (-6, 14, 8)}, "linear"),
        1.9: ({"torso": (4, 13, 3), "head": (-14, 20, 0)}, "linear"),
        2.08: ({"torso": (-30, 0, 0), "head": (-40, 0, 0), "left_arm": (10, 0, -84), "left_forearm": (-20, 0, 0), "right_arm": (10, 0, 84), "right_forearm": (-20, 0, 0), "left_thigh": (-10, 0, -8),
                "left_shin": (24, 0, 0), "right_thigh": (-14, 0, 8), "right_shin": (28, 0, 0)}, "easeOutCubic"),
        2.5: {"torso": (-22, 3, 2), "head": (-26, 6, 4), "left_arm": (4, 0, -40), "right_arm": (4, 0, 36)},
        2.95: ({**knees, "root": (0, 0, 0), "torso": (10, 0, 0), "head": (8, 0, 0), "left_arm": (-2, 0, -18), "right_arm": (-2, 0, 18)}, "easeInQuad"),
        3.15: ({"torso": (28, 0, 0), "head": (32, 0, 0), "left_arm": (-28, 0, -8), "right_arm": (-30, 0, 8)}, "easeOutQuad"),
        3.65: {"root": (-4, 0, 0), **knees, "torso": (-4, -6, -3), "head": (-8, -10, -6), "left_arm": (4, 0, -12), "right_arm": (4, 0, 12), "left_forearm": (-6, 0, 0), "right_forearm": (-6, 0, 0)},
        4.2: ({"root": (80, 0, 0), "torso": (0, 0, 0), "head": (-22, -30, 0), "left_arm": (-4, 0, -30), "right_arm": (-4, 0, 38), "left_forearm": (-4, 0, 0), "right_forearm": (-3, 0, 0),
               "left_thigh": (-2, 0, -8), "right_thigh": (2, 0, 9), "left_shin": (8, 0, 0), "right_shin": (3, 0, 0)}, "easeInQuad"),
        4.34: ({"torso": (-5, 0, 0), "head": (-12, -48, 0)}, "easeOutQuad"),
        4.55: ({"torso": (0, 0, 0), "head": (-4, -62, 0)}, "easeInQuad"),
        5.0: {"head": (-3, -66, 0)}})
    death["root"]["position"] = k((0, (0, 0, 0)), (3.65, (0, 0, 0)), (4.2, (0, 0, 14)), (5.0, (0, 0, 14)))
    death["gem"] = {"scale": k((0, size(1.0)), (1.2, size(1.0)), (1.35, size(1.12)), (1.5, size(0.98)), (1.7, size(1.18)), (1.85, size(1.05)), (1.98, size(1.3)), (2.0, size(0.01)), (5.0, size(0.01)))}
    add("death", 5.0, death, loop=False)
    a["animation.pale_man_14.dead"] = pose.ending(a["animation.pale_man_14.death"])
    for name in ("grow", "death"):
        low, bone, at = pose.lowest(skin, a[f"animation.pale_man_14.{name}"], step=0.02)
        assert -0.7 <= low <= 0.05, f"{name}: his {bone} is at {low:.2f} at {at} s"
    # The floor his death takes at the renderer's scale, in blocks: `core.Ch2L4Bodies.PALE_MAN_DEATH` looks for that much free.
    taken = [v / 16 * 1.3 for v in pose.footprint(skin, a["animation.pale_man_14.death"], [i / 20 for i in range(101)])]
    assert all(v <= most for v, most in zip(taken, (2.7, 1.5, 2.8, 3.9))), f"death takes {taken}"
    return {"format_version": "1.8.0", "geckolib_format_version": 2, "animations": a}


SHELL = [
    "................",
    "................",
    "................",
    "......kkkk......",
    ".....krrrrk.....",
    ".....krRrrk.....",
    ".....krRrrk.....",
    ".....krRrrk.....",
    ".....krrrrk.....",
    ".....krrrrk.....",
    ".....kbbbbk.....",
    ".....kbBbbk.....",
    "....kbbbbbbk....",
    "....kkkkkkkk....",
    "................",
    "................"]
PALETTE = {"k": (20, 18, 20), "m": (92, 96, 104), "w": (116, 76, 40), "r": (168, 40, 36), "R": (220, 82, 70), "b": (178, 140, 60), "B": (232, 204, 120)}


# The shotgun is a sawn-off double barrel in 3D, pointing north (-z). Its texture is four swatches of 8 x 8: steel, dark steel, wood and brass.
SWATCHES = {"steel": (0, 0, (138, 144, 154)), "dark": (8, 0, (60, 62, 70)), "wood": (0, 8, (150, 98, 52)), "brass": (8, 8, (206, 168, 82))}
# (from, to, swatch, turn about x in degrees round (8, 7, 17) or 0)
SHOTGUN_BOXES = [
    ((5.6, 8.0, -7.0), (7.9, 10.4, 12.0), "steel", 0),        # the left barrel
    ((8.1, 8.0, -7.0), (10.4, 10.4, 12.0), "steel", 0),       # the right one
    ((6.2, 8.6, -7.2), (7.3, 9.8, -7.0), "dark", 0),          # their mouths
    ((8.7, 8.6, -7.2), (9.8, 9.8, -7.0), "dark", 0),
    ((7.6, 10.4, -7.0), (8.4, 10.8, 12.0), "dark", 0),        # the rib between them
    ((7.7, 10.8, -6.6), (8.3, 11.5, -5.8), "brass", 0),       # the bead
    ((5.9, 6.0, -1.0), (10.1, 8.0, 10.0), "wood", 0),         # the fore-end
    ((5.4, 6.0, 12.0), (10.6, 10.8, 17.0), "dark", 0),        # the action
    ((7.2, 10.8, 14.5), (8.8, 12.0, 16.5), "steel", 0),       # the lever
    ((5.6, 9.4, 16.0), (6.6, 12.0, 17.0), "steel", 0),        # the hammers
    ((9.4, 9.4, 16.0), (10.4, 12.0, 17.0), "steel", 0),
    ((5.3, 7.2, 12.6), (5.4, 8.6, 16.4), "brass", 0),         # the side plates
    ((10.6, 7.2, 12.6), (10.7, 8.6, 16.4), "brass", 0),
    ((7.3, 3.4, 12.6), (8.7, 4.0, 16.4), "dark", 0),          # the trigger guard
    ((7.3, 4.0, 12.6), (8.7, 6.0, 13.2), "dark", 0),
    ((7.6, 4.2, 14.0), (8.4, 6.0, 14.8), "brass", 0),         # the triggers
    ((6.2, 4.8, 16.0), (9.8, 8.8, 20.0), "wood", 22.5),       # the grip, dropping back
    ((6.0, 4.0, 19.5), (10.0, 9.0, 24.0), "wood", 22.5),      # the stock
    ((5.9, 3.8, 24.0), (10.1, 9.2, 25.0), "dark", 22.5),      # the butt plate
]


def shotgun_texture():
    rng = random.Random("shotgun")
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for name, (x0, y0, colour) in SWATCHES.items():
        for y in range(8):
            shade = rng.randint(-14, 14) if name == "wood" else 0  # the wood's grain runs along
            for x in range(8):
                d = shade + rng.randint(-6, 6) + (18 if y == 1 else 0)
                img.putpixel((x0 + x, y0 + y), (*[max(0, min(255, v + d)) for v in colour], 255))
    return img


def shotgun_model():
    elements = []
    for frm, to, swatch, turn in SHOTGUN_BOXES:
        x0, y0, _ = SWATCHES[swatch]
        uv = [x0, y0, x0 + 8, y0 + 8]
        e = {"from": list(frm), "to": list(to), "faces": {f: {"texture": "#t", "uv": uv} for f in ("north", "south", "east", "west", "up", "down")}}
        if turn:
            e["rotation"] = {"origin": [8, 7, 17], "axis": "x", "angle": turn}
        elements.append(e)
    return {
        "textures": {"t": "every_tunnel:item/shotgun", "particle": "every_tunnel:item/shotgun"},
        "gui_light": "front",
        "elements": elements,
        "display": {
            # Side on, the barrels up and to the right.
            "gui": {"rotation": [90, -45, 90], "translation": [0, 0, 0], "scale": [0.62, 0.62, 0.62]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
            "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
            "firstperson_righthand": {"rotation": [2, 4, 0], "translation": [0.5, 2.5, -4], "scale": [0.75, 0.75, 0.75]},
            "firstperson_lefthand": {"rotation": [2, -4, 0], "translation": [0.5, 2.5, -4], "scale": [0.75, 0.75, 0.75]},
            "thirdperson_righthand": {"rotation": [90, 0, 0], "translation": [0, 3.5, 0], "scale": [0.8, 0.8, 0.8]},
            "thirdperson_lefthand": {"rotation": [90, 0, 0], "translation": [0, 3.5, 0], "scale": [0.8, 0.8, 0.8]}}}


def items():
    shotgun_texture().save(ASSETS / "textures" / "item" / "shotgun.png")
    pm.write_json(ASSETS / "models" / "item" / "shotgun.json", shotgun_model())
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(SHELL):
        for x, ch in enumerate(row):
            if ch != ".":
                img.putpixel((x, y), (*PALETTE[ch], 255))
    img.save(ASSETS / "textures" / "item" / "shotgun_shell.png")
    pm.write_json(ASSETS / "models" / "item" / "shotgun_shell.json",
                  {"parent": "minecraft:item/generated", "textures": {"layer0": "every_tunnel:item/shotgun_shell"}})


def main():
    bones = skeleton()
    uv = pm.pack(bones)
    painter = pm.Painter(random.Random("pale-man-14"))
    for bn, bone in bones.items():
        for i, (_, size, kind, _inflate) in enumerate(bone.cubes):
            rects = pm.faces(*uv[(bn, i)], size)
            if kind == "gem":
                paint_gem(painter, rects)
            else:
                pm.paint(painter, kind, rects)
    painter.img.save(ASSETS / "textures" / "entity" / "pale_man_14.png")
    painter.glow.save(ASSETS / "textures" / "entity" / "pale_man_14_glowmask.png")
    geo = pm.geo(bones, uv)
    description = geo["minecraft:geometry"][0]["description"]
    description.update({"identifier": "geometry.pale_man_14", "visible_bounds_width": 5, "visible_bounds_height": 6})
    pm.write_json(ASSETS / "geo" / "entity" / "pale_man_14.geo.json", geo)
    pm.write_json(ASSETS / "animations" / "entity" / "pale_man_14.animation.json", animations())
    items()
    print("Pale Man 14 and the fight's items")


if __name__ == "__main__":
    sys.exit(main())
