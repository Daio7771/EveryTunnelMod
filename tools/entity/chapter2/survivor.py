"""
Chapter 2 Level 4's survivors for GeckoLib: old workers turned Pale men who held on to themselves. The Pale man's body and painter
(`tools/entity/common/pale_man.py`), black, with purple eyes that glow, in what is left of work clothes (three colours), and a cardboard sign that one
of them holds (its words are drawn by the game, in its language).

Run after changing anything here or in the Pale man's tool (from the repository root):   python3 tools/entity/chapter2/survivor.py

Writes into src/main/resources/assets/every_tunnel/ (committed with the mod):
  geo/entity/survivor.geo.json                 the Pale man with a `sign` bone (the game shows it on one of them)
  animations/entity/survivor.animation.json    idle, sign (both arms holding the board); the head is the game's (it follows the player)
  textures/entity/survivor_0.png, _1, _2       one for each set of clothes, each with its _glowmask.png (the eyes)
and the sign's words in Chapter 2's lang part (tools/lang/src/chapter2).
"""

import random
import sys
from pathlib import Path

import sys as _sys
from pathlib import Path as _Path
_sys.path.insert(0, str(_Path(__file__).resolve().parents[2]))
import toolpaths  # noqa: E402  (where each area keeps its common/chapter folders)
toolpaths.use('entity', 'lang')
sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "lang" / "common"))
import pale_man as pm  # noqa: E402
import langfiles  # noqa: E402

ASSETS = pm.ASSETS
# The black body: every colour of the Pale man's painter but the clothes.
pm.SKIN, pm.SKIN_SHADE, pm.VEIN, pm.EAR = (24, 22, 27), (15, 14, 19), (44, 30, 62), (32, 25, 35)
pm.EYE, pm.SOCKET, pm.NAIL, pm.DIRT = (178, 96, 255), (8, 6, 12), (44, 40, 48), (12, 10, 12)
# Work clothes: (cloth, light, dark) of a blue overall, an orange one and a grey coat.
CLOTHES = [((48, 62, 84), (70, 86, 110), (28, 36, 52)),
           ((124, 72, 30), (158, 98, 44), (76, 42, 18)),
           ((92, 90, 84), (120, 118, 110), (56, 54, 50))]
CARD, CARD_DARK = (164, 130, 86), (112, 86, 54)
# In front of the hands (the raised arms reach to about z -15 at its height), so that they hold it from behind and nothing covers its words.
BOARD = ([-7.0, 14.5, -16.0], [14, 8, 1])


def skeleton():
    bones = pm.skeleton()
    bones["sign"] = pm.Bone("sign", "root", (0, 18.5, -15.5), (0, 0, 0))
    bones["sign"].cubes.append((list(BOARD[0]), list(BOARD[1]), "board", 0.0))
    return bones


def paint_board(img, rects, rng):
    for x0, y0, x1, y1 in rects.values():
        for y in range(y0, y1):
            for x in range(x0, x1):
                c = CARD_DARK if x in (x0, x1 - 1) or y in (y0, y1 - 1) else CARD
                d = rng.randint(-7, 7)
                img.putpixel((x, y), (*[max(0, min(255, v + d)) for v in c], 255))


def animations():
    k = pm.keys
    breathing = {"rotation": k((0, (0, 0, 0)), (2.5, (1.6, 0, 0)), (5, (0, 0, 0)))}
    idle = {"loop": True, "animation_length": 5.0, "bones": {"torso": breathing}}
    holding = {"loop": True, "animation_length": 5.0, "bones": {
        "torso": breathing,
        "left_arm": {"rotation": k((0, (-32, 0, -3)), (5, (-32, 0, -3)))},
        "right_arm": {"rotation": k((0, (-32, 0, 3)), (5, (-32, 0, 3)))}}}
    return {"format_version": "1.8.0", "geckolib_format_version": 2,
            "animations": {"animation.survivor.idle": idle, "animation.survivor.sign": holding}}


def main():
    bones = skeleton()
    uv = pm.pack(bones)
    for n, (cloth, light, dark) in enumerate(CLOTHES):
        pm.NAVY, pm.NAVY_LIGHT, pm.NAVY_DARK, pm.TAG = cloth, light, dark, light
        painter = pm.Painter(random.Random("survivor-%d" % n))
        for bn, bone in bones.items():
            for i, (_, size, kind, _inflate) in enumerate(bone.cubes):
                rects = pm.faces(*uv[(bn, i)], size)
                if kind == "board":
                    paint_board(painter.img, rects, painter.rng)
                else:
                    pm.paint(painter, kind, rects)
        painter.img.save(ASSETS / "textures" / "entity" / f"survivor_{n}.png")
        painter.glow.save(ASSETS / "textures" / "entity" / f"survivor_{n}_glowmask.png")
    geo = pm.geo(bones, uv)
    geo["minecraft:geometry"][0]["description"]["identifier"] = "geometry.survivor"
    pm.write_json(ASSETS / "geo" / "entity" / "survivor.geo.json", geo)
    pm.write_json(ASSETS / "animations" / "entity" / "survivor.animation.json", animations())
    langfiles.update("chapter2", "en_us", {"every_tunnel.ch2.l4.survivor.sign": "Help us", "entity.every_tunnel.survivor": "Survivor"})
    langfiles.update("chapter2", "es_es", {"every_tunnel.ch2.l4.survivor.sign": "Ayúdanos", "entity.every_tunnel.survivor": "Superviviente"})
    print("The survivors: three sets of clothes, the sign, idle and holding")


if __name__ == "__main__":
    sys.exit(main())
