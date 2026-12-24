"""
Chapter 2 Level 4's director for GeckoLib: the man of Chapter 1's Level 5 (the same face, tuxedo and bow tie, and the Cinema film's mask on its own plate;
`tools/entity/chapter1/director.py` draws them and this tool reuses its drawing), on his feet and with a chainsaw in his right hand, for the fight at the Loading Dock.
He never takes the mask off here: the fight cracks it, three times (the game picks the texture by the cracks), and the third time he falls.

Run after changing anything here or in the Chapter 1 tool (from the repository root):   python3 tools/entity/chapter2/dock_director.py

Writes into src/main/resources/assets/every_tunnel/ (committed with the mod):
  geo/entity/dock_director.geo.json                 the standing player-sized body with knees and elbows, the mask's plate and a chainsaw on the right hand (its own bone: saw)
  animations/entity/dock_director.animation.json    idle, talk, walk, chase, attack, stunned, down, lying; blinded, swing, lunge, kneel, kneel_idle, point, fall, dead
  textures/entity/dock_director.png                 the mask whole; dock_director_1.png, _2.png, _3.png: with one, two and three cracks
and the entity's name in Chapter 2's lang part (tools/lang/src/chapter2). Rotations are degrees [x, y, z]; the model faces north (-z); a negative x swings an arm
or the body forward (as director.py's).
"""

import math
import random
import sys
from pathlib import Path

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('entity', 'lang')
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "lang" / "common"))
import director as base  # noqa: E402  (Chapter 1's: his drawing, the skeleton and the helpers)
import langfiles  # noqa: E402
import pose  # noqa: E402
from pose import pose_keys  # noqa: E402
from pale_man import Bone, write_json  # noqa: E402

ROOT = Path(__file__).resolve().parents[3]
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "every_tunnel"

SAW_BODY_UV, SAW_BAR_UV = (0, 32), (32, 32)
WRENCH_UV = (0, 64)                                                   # the wrench of his return: a strip of steel added under the skin
TEX_HEIGHT = 80
WRENCH_STEEL, WRENCH_EDGE = (132, 136, 144), (84, 86, 94)
SAW_BODY, SAW_BAR, SAW_DARK, SAW_STEEL, SAW_TEETH = (196, 88, 28), (150, 150, 156), (40, 40, 44), (176, 178, 184), (96, 96, 102)
CRACK = (20, 18, 16)


def skeleton():
    """Chapter 1's standing skeleton (no seat, no chair's offset) with the saw on his right hand."""
    base.BACK = 0.0
    bones = base.skeleton(posed=False)
    bones["mask"].parent = "head"                                     # the plate rides on the head (body lean, nods, turns), never clipping into it
    # Knees and elbows: each limb is two halves, the lower one on a bone of its own (its skin is the lower half of the limb's).
    for limb, lower, joint in (("right_leg", "right_shin", 6), ("left_leg", "left_shin", 6), ("right_arm", "right_forearm", 18), ("left_arm", "left_forearm", 18)):
        (x, y, z), (w, h, d), (u, v), inflate = bones[limb].cubes[0]
        half, pivot = h // 2, bones[limb].pivot
        bones[limb].cubes = [([x, y + half, z], [w, half, d], (u, v), inflate)]
        bones[lower] = Bone(lower, limb, (pivot[0], joint, pivot[2]), (0, 0, 0))
        bones[lower].cubes.append(([x, y, z], [w, half, d], (u, v + half), inflate))
    bones["saw"] = Bone("saw", "right_forearm", (-6, 13, 0), (0, 0, 0))
    bones["saw"].cubes.append(([-7.5, 10.5, -7.0], [3, 5, 10], SAW_BODY_UV, 0.0))    # the engine and its handle, round the fist
    bones["saw"].cubes.append(([-7.0, 12.0, -16.0], [2, 2, 9], SAW_BAR_UV, 0.0))     # the bar, ahead of it
    bones["wrench"] = Bone("wrench", "right_forearm", (-6, 13, 0), (0, 0, 0))            # his return: a big wrench in the same fist (the game shows one)
    bones["wrench"].cubes.append(([-6.5, 12.0, -9.0], [1, 2, 11], WRENCH_UV, 0.0))    # the handle
    bones["wrench"].cubes.append(([-6.5, 14.0, -12.0], [1, 2, 4], WRENCH_UV, 0.0))    # the upper jaw
    bones["wrench"].cubes.append(([-6.5, 10.0, -12.0], [1, 2, 4], WRENCH_UV, 0.0))    # the lower one
    return bones


def paint_saw(img, rng):
    for u, v, w, h, d, colour in ((*SAW_BODY_UV, 3, 5, 10, SAW_BODY), (*SAW_BAR_UV, 2, 2, 9, SAW_BAR)):
        for rect in base.skin_faces((u, v, w, h, d)).values():
            base.fill(img, rng, rect, colour, 6)
    bx, by, bw, bh = base.skin_faces((*SAW_BODY_UV, 3, 5, 10))["top"]
    for x in range(bw):                                               # the engine's black housing along the top
        base.put(img, (bx, by), x, 0, SAW_DARK)
    for rect in base.skin_faces((*SAW_BAR_UV, 2, 2, 9)).values():     # the chain: dark teeth along every face of the bar
        x0, y0, w, h = rect
        for x in range(0, w, 2):
            for y in range(h):
                base.put(img, (x0, y0), x, y, SAW_TEETH)


def paint_wrench(img, rng):
    u, v = WRENCH_UV
    base.fill(img, rng, (u, v, 24, TEX_HEIGHT - v), WRENCH_STEEL, 5)
    for x in range(24):
        for y in (0, 10, 12):                                         # a darker line along its edges
            base.put(img, (u, v), x, y, WRENCH_EDGE)


def cracked(tex, n):
    """A copy of the texture with the mask's [n] cracks (0: whole)."""
    img = tex.copy()
    if n == 0:
        return img
    front = base.skin_faces((*base.MASK_UV, 8, 8, 1))["front"][:2]
    strokes = {
        1: [(3, 0), (3, 1), (4, 2), (4, 3), (5, 4)],
        2: [(1, 1), (2, 2), (2, 3), (1, 4), (6, 0), (6, 1), (5, 2), (6, 3)],
        3: [(0, 5), (1, 5), (2, 5), (3, 5), (4, 5), (4, 6), (5, 6), (6, 7), (7, 5), (7, 6)],
    }
    for k in range(1, n + 1):
        for x, y in strokes[k]:
            base.put(img, front, x, y, CRACK)
    if n == 3:                                                        # a piece gone: his face shows through
        for x, y in ((0, 6), (0, 7), (1, 7), (1, 6)):
            base.put(img, front, x, y, base.SKIN_SHADE)
    return img


def geo(bones):
    out = base.geo(bones)
    out["minecraft:geometry"][0]["description"]["identifier"] = "geometry.dock_director"
    out["minecraft:geometry"][0]["description"]["texture_height"] = TEX_HEIGHT
    return out


TOOLS = ("saw", "wrench")                                            # what he carries does not hold him up
HANG = {"right_arm": (-10, 0, 3), "right_forearm": (-28, 0, 0), "left_arm": (4, 0, -3), "left_forearm": (-12, 0, 0)}
# On his knees: the thighs upright, the shins back along the floor.
KNEES = {"right_leg": (-4, 0, 2), "left_leg": (4, 0, -2), "right_shin": (94, 0, 0), "left_shin": (86, 0, 0)}


def animations(bones=None):
    """His moves. Each has its wind-up, its weight and its settling: a blow or a fall gathers speed (easeIn), what follows it runs out (easeOut), and `pose.ground` keeps
    him on the floor at every moment (his feet, his knees or his back). The scenes' own: talk, lunge, kneel (then kneel_idle), point, fall; lying and dead are the ends of down and
    fall, for a body that is already there."""
    bones = bones or skeleton()
    a = {}

    def add(name, length, tracks, loop=False, root=None):
        anim = {"animation_length": length, "bones": tracks}
        if loop:
            anim["loop"] = True
        if root:
            anim["bones"].setdefault("root", {})["position"] = base.keys(root)
        a[name] = pose.ground(bones, anim, skip=TOOLS)

    # Standing: he breathes, his weight goes from one foot to the other, his head follows late.
    add("idle", 4.0, pose_keys(HANG, {
        0: {"body": (1, 0, 0), "head": (0, 0, 0), **HANG, "right_leg": (0, 0, 2), "left_leg": (-3, 0, -2), "left_shin": (5, 0, 0)},
        1.1: {"head": (2, 14, 0)},
        2: {"body": (3.5, 3, 1), "right_arm": (-12, 0, 4), "right_forearm": (-31, 0, 0), "left_arm": (6, 0, -5), "left_forearm": (-15, 0, 0)},
        3.1: {"head": (3, -13, 1)},
        4: {"body": (1, 0, 0), "head": (0, 0, 0), **HANG, "right_leg": (0, 0, 2), "left_leg": (-3, 0, -2), "left_shin": (5, 0, 0)}}), loop=True)

    # Talking: the free hand goes with the words, open, then the finger; the body leans in on the strong ones.
    add("talk", 5.0, pose_keys(HANG, {
        0: {"body": (2, 0, 0), "head": (0, 0, 0), **HANG, "left_leg": (-4, 0, -3), "left_shin": (6, 0, 0), "right_leg": (2, 0, 3)},
        0.35: {"left_arm": (10, 0, -4), "left_forearm": (-20, 0, 0), "body": (0, 3, 0)},
        0.8: ({"left_arm": (-34, 0, -16), "left_forearm": (-62, 0, 0), "body": (6, -5, 0), "head": (5, -4, 4)}, "easeOutCubic"),
        1.2: {"left_arm": (-28, 0, -20), "left_forearm": (-50, 0, 0)},
        1.6: {"left_arm": (-40, 0, -14), "left_forearm": (-66, 0, 0), "head": (-2, 3, -3), "body": (3, 2, 0)},
        2.3: {"left_arm": (-6, 0, -5), "left_forearm": (-24, 0, 0), "head": (6, 0, 0), "right_arm": (-14, 0, 5)},
        2.9: ({"left_arm": (-62, 0, -4), "left_forearm": (-38, 0, 0), "body": (9, 7, 0), "head": (2, -6, 0)}, "easeOutCubic"),
        3.3: {"left_arm": (-54, 0, -4), "left_forearm": (-46, 0, 0)},
        3.6: {"left_arm": (-64, 0, -4), "left_forearm": (-34, 0, 0), "body": (10, 7, 0), "head": (6, -6, 2)},
        5: {"body": (2, 0, 0), "head": (0, 0, 0), **HANG}}), loop=True)

    def stride(length, swing, bend, lean, twist, right, left):
        """A walk: the leg that comes forward bends, the one on the floor is straight; the shoulders turn against the hips."""
        n, out = 12, {}
        def track(f):
            return {"rotation": {f"{length * i / n:.4g}": {"vector": [round(v, 2) for v in f(2 * math.pi * i / n)], "easing": "linear"} for i in range(n + 1)}}
        for side, phase, sign in (("right", 0.0, 1), ("left", math.pi, -1)):
            out[f"{side}_leg"] = track(lambda w, p=phase, s=sign: (swing * math.cos(w + p) - bend * 0.25 * max(0.0, math.sin(w + p)), 0, 1.5 * s))
            out[f"{side}_shin"] = track(lambda w, p=phase: (6 + bend * max(0.0, math.sin(w + p + 0.35)) ** 1.5, 0, 0))
        out["body"] = track(lambda w: (lean + 1.5 * math.cos(2 * w), twist * math.cos(w), 1.2 * math.sin(w)))
        out["head"] = track(lambda w: (-lean * 0.6 - 1.5 * math.cos(2 * w + 0.6), -twist * 0.8 * math.cos(w), 0))
        (ra, rf), (la, lf) = right, left
        out["right_arm"] = track(lambda w: (ra - swing * 0.12 * math.cos(w), 0, 4))
        out["right_forearm"] = track(lambda w: (rf - 3 * math.cos(2 * w), 0, 0))
        out["left_arm"] = track(lambda w: (la + swing * 0.8 * math.cos(w), 0, -4))
        out["left_forearm"] = track(lambda w: (lf - 8 * math.cos(w + math.pi), 0, 0))
        return out

    add("walk", 1.2, stride(1.2, 25, 42, 5, 5, (-10, -28), (0, -18)), loop=True)
    chase = stride(0.7, 40, 78, 17, 8, (-42, -34), (-8, -62))
    chase["saw"] = {"position": base.keys({0: (0, 0, 0), 0.1: (0.15, 0.2, 0), 0.2: (-0.15, -0.2, 0), 0.3: (0.15, 0.2, 0), 0.7: (0, 0, 0)}, "linear")}
    add("chase", 0.7, chase, loop=True)

    # The cut: the saw raised and swept across in front of him, then drawn back (0.9 s; its blow lands at 0.5 s).
    add("attack", 0.9, pose_keys(HANG, {
        0: {"body": (2, 0, 0), **HANG},
        0.3: ({"body": (-8, 26, 0), "head": (6, -20, 0), "right_arm": (-112, 0, 22), "right_forearm": (-46, 0, 0), "left_arm": (-24, 0, -18), "right_leg": (14, 0, 3),
               "left_leg": (-16, 0, -2), "left_shin": (18, 0, 0)}, "easeOutQuad"),
        0.5: ({"body": (24, -26, 0), "head": (-10, 16, 0), "right_arm": (-58, 0, -6), "right_forearm": (-8, 0, 0), "left_arm": (26, 0, -22), "right_leg": (26, 0, 3),
               "right_shin": (10, 0, 0), "left_leg": (-34, 0, -2), "left_shin": (34, 0, 0)}, "easeInQuad"),
        0.62: ({"body": (29, -31, 0), "right_arm": (-44, 0, -9)}, "easeOutQuad"),
        0.9: {"body": (2, 0, 0), "head": (0, 0, 0), **HANG, "right_leg": (0, 0, 2), "right_shin": (0, 0, 0), "left_leg": (-3, 0, -2), "left_shin": (5, 0, 0)}}))

    # Struck by the container: bowed over, the head hanging, swaying on bent knees.
    bent = {"right_leg": (-22, 0, 4), "right_shin": (34, 0, 0), "left_leg": (-12, 0, -5), "left_shin": (26, 0, 0)}
    add("stunned", 2.0, pose_keys({}, {
        0: {**bent, "body": (32, 0, -3), "head": (24, 0, 0), "right_arm": (-26, 0, 5), "right_forearm": (-8, 0, 0), "left_arm": (-36, 0, -8), "left_forearm": (-30, 0, 0)},
        0.7: {"head": (32, 8, 4)},
        1: {"body": (38, 5, 4), "right_arm": (-32, 0, 3), "left_arm": (-44, 0, -4), "left_forearm": (-40, 0, 0), "right_leg": (-28, 0, 4), "right_shin": (42, 0, 0)},
        1.7: {"head": (26, -7, -3)},
        2: {**bent, "body": (32, 0, -3), "head": (24, 0, 0), "right_arm": (-26, 0, 5), "right_forearm": (-8, 0, 0), "left_arm": (-36, 0, -8), "left_forearm": (-30, 0, 0)}}), loop=True)

    # Knocked down by the last container: driven down onto his knees' bend, he comes half up, and goes over backwards, flat on his back.
    add("down", 1.5, pose_keys(HANG, {
        0: {"root": (0, 0, 0), "body": (6, 0, 0), **HANG},
        0.14: ({"body": (40, 0, 4), "head": (26, 0, 0), "right_leg": (-52, 0, 4), "right_shin": (88, 0, 0), "left_leg": (-44, 0, -4), "left_shin": (78, 0, 0),
                "left_arm": (-50, 0, -20), "right_arm": (-30, 0, 12)}, "easeOutQuad"),
        0.5: {"root": (-6, 0, 0), "body": (-8, 6, -3), "head": (-18, 0, 0), "right_leg": (-8, 0, 4), "right_shin": (22, 0, 0), "left_leg": (-22, 0, -4), "left_shin": (20, 0, 0),
              "left_arm": (-60, 0, -46), "left_forearm": (-20, 0, 0), "right_arm": (-26, 20, 26)},
        1.1: ({"root": (-86, 0, 0), "body": (2, 0, 0), "head": (14, 0, 0), "right_leg": (-6, 0, 8), "right_shin": (8, 0, 0), "left_leg": (-34, 0, -8), "left_shin": (48, 0, 0),
               "left_arm": (-20, 0, -72), "right_arm": (0, 88, 40), "right_forearm": (0, 0, 0)}, "easeInQuad"),
        1.24: ({"head": (4, 6, 0), "left_arm": (4, 0, -60), "left_forearm": (-6, 0, 0)}, "easeOutQuad"),
        1.5: {"head": (-4, 16, 0), "left_arm": (0, 0, -64), "left_leg": (-28, 0, -10), "left_shin": (42, 0, 0)}}),
        root={0: (0, 0, 0), 0.5: (0, 0, 1), 1.1: (0, 0, 9), 1.5: (0, 0, 9)})

    # His return (Ch2L4Rematch): blinded by the extinguisher, both hands to his face, reeling.
    add("blinded", 1.4, pose_keys({}, {
        0: {"body": (16, -10, 0), "head": (16, -8, 0), "right_arm": (-78, -16, -8), "right_forearm": (-96, 0, 0), "left_arm": (-82, 18, 8), "left_forearm": (-100, 0, 0),
            "right_leg": (-16, 0, 4), "right_shin": (26, 0, 0), "left_leg": (12, 0, -4), "left_shin": (10, 0, 0)},
        0.35: {"head": (26, 10, 5)},
        0.7: {"body": (24, 11, 4), "right_arm": (-70, -20, -8), "left_arm": (-90, 14, 8), "right_leg": (10, 0, 4), "right_shin": (8, 0, 0), "left_leg": (-18, 0, -4), "left_shin": (30, 0, 0)},
        1.05: {"head": (12, -12, -5)},
        1.4: {"body": (16, -10, 0), "head": (16, -8, 0), "right_arm": (-78, -16, -8), "left_arm": (-82, 18, 8), "right_leg": (-16, 0, 4), "right_shin": (26, 0, 0),
              "left_leg": (12, 0, -4), "left_shin": (10, 0, 0)}}), loop=True)

    # The wrench's blow, slow enough to step out of: raised, held, and down at 0.9 s (when it hurts).
    add("swing", 1.4, pose_keys(HANG, {
        0: {"body": (2, 0, 0), **HANG},
        0.45: ({"body": (-10, 18, 0), "head": (8, -14, 0), "right_arm": (-138, 0, 14), "right_forearm": (-44, 0, 0), "left_arm": (-34, 0, -20), "left_forearm": (-40, 0, 0),
                "right_leg": (16, 0, 3), "right_shin": (6, 0, 0), "left_leg": (-14, 0, -3), "left_shin": (18, 0, 0)}, "easeOutQuad"),
        0.74: {"body": (-14, 23, 0), "right_arm": (-150, 0, 16), "right_forearm": (-58, 0, 0)},
        0.9: ({"body": (32, -14, 0), "head": (-14, 8, 0), "right_arm": (-62, 0, -2), "right_forearm": (-6, 0, 0), "left_arm": (28, 0, -16), "left_forearm": (-16, 0, 0),
               "right_leg": (26, 0, 3), "right_shin": (14, 0, 0), "left_leg": (-38, 0, -3), "left_shin": (42, 0, 0)}, "easeInQuad"),
        1.02: ({"body": (38, -17, 0), "right_arm": (-50, 0, -3)}, "easeOutQuad"),
        1.4: {"body": (2, 0, 0), "head": (0, 0, 0), **HANG, "right_leg": (0, 0, 2), "right_shin": (0, 0, 0), "left_leg": (-3, 0, -2), "left_shin": (5, 0, 0)}}))

    # The scare: out of a crouch in the doorway, one long step in with the wrench going up, and he plants himself and shouts, shaking with it.
    roar = {"body": (20, -8, 0), "head": (-22, 6, 0), "right_arm": (-104, 0, 38), "right_forearm": (-48, 0, 0), "left_arm": (-44, 0, -42), "left_forearm": (-58, 0, 0)}
    step = {"right_leg": (24, 0, 5), "right_shin": (12, 0, 0), "left_leg": (-34, 0, -5), "left_shin": (36, 0, 0)}
    frames = {
        0: {"body": (34, 24, 0), "head": (-16, -18, 0), "right_arm": (10, 0, 16), "right_forearm": (-70, 0, 0), "left_arm": (-30, 0, -10), "left_forearm": (-70, 0, 0),
            "right_leg": (-44, 0, 4), "right_shin": (72, 0, 0), "left_leg": (-20, 0, -4), "left_shin": (58, 0, 0)},
        0.3: ({"body": (-14, 10, 0), "head": (4, -8, 0), "right_arm": (-150, 0, 26), "right_forearm": (-30, 0, 0), "left_arm": (-58, 0, -34), "left_forearm": (-24, 0, 0),
               "right_leg": (16, 0, 4), "right_shin": (4, 0, 0), "left_leg": (-46, 0, -5), "left_shin": (44, 0, 0)}, "easeOutCubic"),
        0.52: ({**roar, **step, "body": (26, -10, 0)}, "easeInQuad"),
        0.75: ({"body": roar["body"]}, "easeOutQuad")}
    for i, t in enumerate(range(9, 27)):                              # the shout: a tremor that dies away
        w = (1 if i % 2 else -1) * (1.8 - i * 0.07)
        frames[t / 10] = ({"body": (20 + w * 0.6, -8 + w * 0.5, w * 0.5), "head": (-22 - w, 6 + w, w), "right_arm": (-104 + w * 2, 0, 38 + w), "left_arm": (-44 - w * 2, 0, -42 + w)}, "linear")
    add("lunge", 2.6, pose_keys({}, frames), root={0: (0, 0, 5), 0.3: (0, 0, -1), 0.52: (0, 0, -4), 2.6: (0, 0, -4)})

    # Beaten: the blow throws him back, he staggers, his knees go, and he comes down on them and folds. Then he breathes there (kneel_idle).
    limp = {"body": (18, 0, 0), "head": (20, 0, 0), "right_arm": (-18, 0, 5), "right_forearm": (-6, 0, 0), "left_arm": (-20, 0, -5), "left_forearm": (-8, 0, 0)}
    add("kneel", 1.6, pose_keys(HANG, {
        0: {"body": (4, 0, 0), "head": (0, 0, 0), **HANG, "right_leg": (0, 0, 2), "left_leg": (-3, 0, -2), "right_shin": (0, 0, 0), "left_shin": (5, 0, 0)},
        0.16: ({"body": (-18, 14, 5), "head": (-24, 10, 0), "right_arm": (24, 0, 26), "right_forearm": (-30, 0, 0), "left_arm": (-48, 0, -40), "left_forearm": (-34, 0, 0),
                "right_leg": (22, 0, 4), "right_shin": (16, 0, 0), "left_leg": (-14, 0, -3)}, "easeOutCubic"),
        0.6: {"body": (14, -6, -4), "head": (14, -8, 0), "right_arm": (-26, 0, 10), "left_arm": (-10, 0, -14), "right_leg": (-14, 0, 3), "right_shin": (24, 0, 0), "left_leg": (6, 0, -3),
              "left_shin": (12, 0, 0)},
        0.95: ({**KNEES, "body": (8, 0, 0), "head": (2, 0, 0), "right_arm": (-2, 0, 14), "left_arm": (-4, 0, -16)}, "easeInQuad"),
        1.14: ({**limp, "body": (30, 0, 0), "head": (32, 0, 0), "right_arm": (-34, 0, 4), "left_arm": (-36, 0, -4)}, "easeOutQuad"),
        1.6: limp}), root={0: (0, 0, 0), 0.16: (0, 0, 3), 0.6: (0, 0, 2), 0.95: (0, 0, 0), 1.6: (0, 0, 0)})
    add("kneel_idle", 2.4, pose_keys(KNEES, {
        0: {**KNEES, **limp}, 1.1: {"body": (23, 2, 0), "right_arm": (-23, 0, 5), "left_arm": (-25, 0, -5)}, 1.3: {"head": (26, 5, 0)}, 2.4: {**KNEES, **limp}}), loop=True)

    # Still on his knees: he gathers himself, and the left arm comes up straight ahead of him, at the stairs, and trembles there.
    pointing = {"body": (4, 9, 0), "head": (-10, -6, 0), "left_arm": (-94, 0, 2), "left_forearm": (-2, 0, 0), "right_arm": (-6, 0, 8), "right_forearm": (-10, 0, 0)}
    frames = {0: {**KNEES, **limp}, 0.3: {"body": (26, -6, 0), "head": (26, 0, 0), "left_arm": (-6, 0, -8), "left_forearm": (-46, 0, 0)}, 0.72: ({**pointing, "left_arm": (-102, 0, 2)}, "easeOutCubic"), 0.95: pointing}
    for i, t in enumerate(range(11, 27)):
        w = (1 if i % 2 else -1) * 1.3
        frames[t / 10] = ({"left_arm": (-94 + i * 0.7 + w, 0, 2 + w * 0.4), "body": (4 + i * 0.25, 9, 0), "head": (-10 + i * 0.4, -6 + w * 0.5, 0)}, "linear")
    add("point", 2.6, pose_keys(KNEES, frames))

    # The end, from there: the arm drops, he sways back, and goes over on his face, one arm ahead of him.
    last = {"body": (7.75, 9, 0), "head": (-4, -6, 0), "left_arm": (-83, 0, 2), "left_forearm": (-2, 0, 0), "right_arm": (-6, 0, 8), "right_forearm": (-10, 0, 0)}
    flat = {"root": (85, 0, 0), "right_leg": (0, 0, 6), "left_leg": (-2, 0, -7), "right_shin": (3, 0, 0), "left_shin": (6, 0, 0), "body": (0, 0, 0), "right_arm": (0, 88, 26),
            "right_forearm": (0, 0, 0), "left_arm": (-162, 0, -26), "left_forearm": (-20, 0, 0)}
    add("fall", 1.7, pose_keys(KNEES, {
        0: {"root": (0, 0, 0), **KNEES, **last},
        0.45: {"root": (-5, 0, 0), "body": (-8, 4, 3), "head": (-22, 0, 6), "left_arm": (-18, 0, -10), "left_forearm": (-14, 0, 0), "right_arm": (4, 20, 14)},
        0.6: {"root": (-2, 0, 0), "head": (-10, 0, 8)},
        1.05: ({**flat, "head": (-14, 30, 0)}, "easeInQuad"),
        1.18: ({"head": (-6, 48, 0), "body": (-4, 0, 0), "left_arm": (-156, 0, -30)}, "easeOutQuad"),
        1.35: {"body": (0, 0, 0), "head": (0, 62, 0)},
        1.7: {"head": (0, 66, 0), "left_arm": (-160, 0, -32)}}),
        root={0: (0, 0, 0), 0.6: (0, 0, 0), 1.05: (0, 0, -6), 1.7: (0, 0, -6)})
    a["lying"] = pose.ending(a["down"])
    a["dead"] = pose.ending(a["fall"])
    return {"format_version": "1.8.0", "geckolib_format_version": 2,
            "animations": {f"animation.dock_director.{name}": anim for name, anim in a.items()}}


# The floor (blocks: ahead, behind, to a side, up) his falls take, looked for free by `core.Ch2L4Bodies` (DIRECTOR_DOWN, DIRECTOR_DEATH, DIRECTOR_LUNGE): change one, change both.
TAKEN = {"down": (1.1, 1.95, 1.05, 2.2), "kneel": (1.8, 1.05, 0.85, 2.2), "point": (1.8, 1.05, 0.85, 2.2), "fall": (1.8, 1.05, 0.85, 2.2), "lunge": (1.25, 0.6, 0.85, 2.2)}


def check(bones, moves):
    """No move takes him under the floor (what he carries may brush it), he never leaves it, and his falls keep within the floor that is looked for."""
    for name, most in TAKEN.items():
        anim = moves["animations"][f"animation.dock_director.{name}"]
        times = [anim["animation_length"] * i / 60 for i in range(61)]
        taken = [v / 16 for v in pose.footprint(bones, anim, times, skip=TOOLS)]
        assert all(v <= m for v, m in zip(taken, most)), f"{name} takes {taken}"
    for name, anim in moves["animations"].items():
        low, bone, at = pose.lowest(bones, anim, skip=TOOLS, step=0.02)
        tool, _, when = pose.lowest(bones, anim, step=0.02)
        assert -0.6 <= low <= 0.05, f"{name}: his {bone} is at {low:.2f} at {at} s"
        assert tool > -2.0, f"{name}: what he carries is {-tool:.2f} under the floor at {when} s"


def main():
    bones = skeleton()
    moves = animations(bones)
    check(bones, moves)
    rng = random.Random("dock_director")
    tex = base.texture()
    taller = tex.crop((0, 0, tex.width, TEX_HEIGHT))                  # crop past the edge adds clear rows
    tex = taller
    paint_saw(tex, rng)
    paint_wrench(tex, rng)
    write_json(ASSETS / "geo" / "entity" / "dock_director.geo.json", geo(bones))
    write_json(ASSETS / "animations" / "entity" / "dock_director.animation.json", moves)
    for n in range(4):
        cracked(tex, n).save(ASSETS / "textures" / "entity" / ("dock_director.png" if n == 0 else f"dock_director_{n}.png"))
    langfiles.update("chapter2", "en_us", {"entity.every_tunnel.dock_director": "The Director"})
    langfiles.update("chapter2", "es_es", {"entity.every_tunnel.dock_director": "El Director"})
    print("The dock director: standing, the saw in his hand, four masks (whole, 1, 2 and 3 cracks)")


if __name__ == "__main__":
    sys.exit(main())
