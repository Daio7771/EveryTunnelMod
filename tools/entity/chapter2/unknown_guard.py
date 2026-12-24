#!/usr/bin/env python3
"""The Unknown Guard of Chapter 2 (Level 3's easter egg, F5.5): a figure all in black with huge white dead eyes and a wide white grin, that stands
far off in the maze and watches (one game in six; `level.json` `unknownGuard`).

Makes, under src/main/resources/assets/every_tunnel/:
  geo/entity/unknown_guard.geo.json                 the model: the Archivist's skeleton without the hat and the wrench, upright
  animations/entity/unknown_guard.animation.json    idle (it stands still, the head tilting very slowly)
  textures/entity/unknown_guard.png                 the skin: black all over (the face on the front of the head only)
  textures/entity/unknown_guard_glowmask.png        the eyes and the teeth, drawn at full brightness (client.render.EyesGlowLayer)
and the language lines (entity name) in tools/lang/src/chapter2, and in tools/entity/chapter2/output/ (git-ignored): unknown_guard_preview.png.

The face follows the Archivist's: a 16 x 16 grid of half-unit pixels, chunky like a Minecraft skin's. Everything is generated here; edit the tool and
rerun it, never the output. It shares the Archivist's skeleton, packing, geometry and file writers (archive_hunter.py).
"""
import random
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import archive_hunter as H  # noqa: E402
from PIL import Image, ImageDraw  # noqa: E402

NAME = "unknown_guard"
BLACK = ((7, 7, 9), (13, 13, 16), (3, 3, 4))
WHITE = (238, 238, 232)
EYE = (4, 6)  # the cell of each eye, mirrored: a single small white dot


def skeleton():
    """The Archivist's bones, upright, with no hat, no headlamp and no wrench."""
    H.STOOP = 0
    H.HEAD_DROP = 0
    b = H.skeleton()
    b["head"].cubes = [c for c in b["head"].cubes if c[2] == "head"]
    del b["wrench"]
    return b


def face(p, rects):
    """The front of the head, on a 16 x 16 grid of half-unit pixels."""
    x0, y0, x1, y1 = rects["north"]

    def cell(cx, cy, colour, glow=False, amount=2):
        p.texel(x0 + cx * H.TEXEL, y0 + cy * H.TEXEL, colour, amount)
        if glow:
            for dy in range(H.TEXEL):
                for dx in range(H.TEXEL):
                    p.glow.putpixel((x0 + cx * H.TEXEL + dx, y0 + cy * H.TEXEL + dy), colour + (255,))

    for cx in (EYE[0], 15 - EYE[0]):                                 # the eyes: one small white dot each, glowing, unblinking, in all that black
        cell(cx, EYE[1], WHITE, glow=True, amount=0)
    arc = {1: 11, 2: 12, 3: 13, 12: 13, 13: 12, 14: 11}              # the grin: a crescent across the whole face, an upper row of teeth and a
    arc.update({c: 14 for c in range(4, 12)})                        # lower, sawtooth one hanging from it
    for cx, top in arc.items():
        cell(cx, top, WHITE, glow=True, amount=0)
        if cx % 2 == 0:
            cell(cx, top + 1, WHITE, glow=True, amount=0)
    for cx, cy in ((0, 10), (15, 10)):                               # the corners of the mouth, rising towards the eyes
        cell(cx, cy, WHITE, glow=True, amount=0)


def texture(bones, uv):
    p = H.Painter(random.Random("unknown-guard-skin-1"))
    for bn, bone in bones.items():
        for i, (origin, size, kind, inflate) in enumerate(bone.cubes):
            rects = H.faces(*uv[(bn, i)], size, H.SCALE)
            for r in rects.values():
                p.fill(r, BLACK, speckle=0.08, amount=2)
            if kind == "head":
                face(p, rects)
    return p.img, p.glow


def animations():
    n = f"animation.{NAME}.idle"
    return {"format_version": "1.8.0", "geckolib_format_version": 2, "animations": {n: {"loop": True, "animation_length": 8.0, "bones": {
        "head": {"rotation": H.keys((0, [0, 0, 0]), (3.0, [0, 0, 0]), (5.0, [0, 0, 5]), (7.0, [0, 0, 5]), (8.0, [0, 0, 0]))},
        "torso": {"rotation": H.swing(8.0, 0.5)},
    }}}}


def write_preview(bones, uv, tex):
    shown = 2
    small = tex.resize((H.LAYOUT * 2, H.LAYOUT * 2), Image.NEAREST)
    h = 400
    sheet = Image.new("RGB", (H.PX * shown + 2 * 220 + 40, max(h, H.PX * shown) + 20), (96, 98, 108))
    sheet.paste(tex.resize((H.PX * shown, H.PX * shown), Image.NEAREST).convert("RGB"), (10, 10))
    d = ImageDraw.Draw(sheet)
    for n, (label, view) in enumerate((("front", "front"), ("side, front to the right", "side"))):
        ox = H.PX * shown + 30 + n * 220
        d.text((ox, 10), label, fill=(240, 240, 240))
        base = h - 10
        d.line((ox, base, ox + 200, base), fill=(150, 150, 150))
        H.draw_model(sheet, bones, uv, small, ox + 100, base, view)
    H.OUT.mkdir(exist_ok=True)
    sheet.save(H.OUT / f"{NAME}_preview.png")


def main():
    bones = skeleton()
    uv = H.pack(bones)
    tex, glow = texture(bones, uv)
    H.NAME = NAME
    H.write_json(H.ASSETS / "geo" / "entity" / f"{NAME}.geo.json", H.geo(bones, uv))
    H.write_json(H.ASSETS / "animations" / "entity" / f"{NAME}.animation.json", animations())
    (H.ASSETS / "textures" / "entity").mkdir(parents=True, exist_ok=True)
    tex.save(H.ASSETS / "textures" / "entity" / f"{NAME}.png")
    glow.save(H.ASSETS / "textures" / "entity" / f"{NAME}_glowmask.png")
    write_preview(bones, uv, tex)
    H.langfiles.update("chapter2", "en_us", {"entity.every_tunnel.unknown_guard": "Unknown Guard"})
    H.langfiles.update("chapter2", "es_es", {"entity.every_tunnel.unknown_guard": "Guardia Desconocido"})
    print(f"Unknown Guard: {len(bones)} bones, {sum(len(b.cubes) for b in bones.values())} cubes")


if __name__ == "__main__":
    sys.exit(main())
