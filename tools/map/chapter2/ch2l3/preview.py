"""
Chapter 2, Level 3's picture, seen from above, to check the map by eye before building it (generate.py writes `level_preview.png` into
tools/map/chapter2/ch2l3/output/, git-ignored): the floors in the colour of their style (wood warm, ventilation grey, the white area white, the garages grey, the
lift steel), the walls dark, the big furniture (shelves, desks, seats, pedestals, the Big Door) in its own colour, and the anchors by kind:
checkpoints green, CRT screens blue, hunters red H, the three red walls red bars, teleports purple, objects and pillars yellow, the hole's pit pink.
"""

from PIL import Image, ImageDraw, ImageFont

SCALE = 6
MARGIN = 20
FLOOR = {"wood": (176, 138, 96), "lift": (120, 126, 134), "vent": (120, 130, 140), "white": (242, 242, 242), "chase": (240, 240, 238), "garage": (150, 150, 156), "archive": (122, 128, 122), "lab": (205, 205, 208), "stone_hall": (128, 128, 132)}
WALL = (30, 26, 24)
VOID = (12, 12, 14)
KIND = {"checkpoint": (60, 200, 90), "crt": (70, 130, 255), "hunter": (230, 50, 50), "redwall": (230, 50, 50), "hide": (150, 90, 40),
        "teleport": (170, 70, 220), "object": (250, 210, 40), "pillar": (250, 210, 40), "slot": (250, 210, 40), "pit": (255, 60, 200)}
FURNITURE = {"office_shelf": (110, 70, 40), "office_desk_wood": (84, 60, 36), "office_desk_top": (84, 60, 36), "bookshelf": (110, 70, 40), "dark_oak_planks": (84, 60, 36), "dark_oak_slab": (84, 60, 36), "crimson_stairs": (150, 40, 50),
             "spruce_stairs": (120, 90, 60), "red_wool": (150, 30, 30), "white_wool": (255, 255, 255), "stripped_dark_oak_wood": (70, 50, 30),
             "glass_pane": (150, 200, 230), "crimson_planks": (130, 40, 60), "red_carpet": (160, 40, 40)}
NAMED_SKIP = ("maze_", "door_", "arm_", "bigdoor", "vent_door")


def font(size):
    for path in ("/usr/share/fonts/TTF/DejaVuSans-Bold.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        try:
            return ImageFont.truetype(path, size)
        except OSError:
            continue
    return ImageFont.load_default()


def render(level, path):
    lo, hi = level.bounds()
    w, h = (hi[0] - lo[0] + 1) * SCALE + 2 * MARGIN, (hi[2] - lo[2] + 1) * SCALE + 2 * MARGIN + 28
    img = Image.new("RGB", (w, h), VOID)
    d = ImageDraw.Draw(img)

    def xy(x, z):
        return MARGIN + (x - lo[0]) * SCALE, MARGIN + 28 + (z - lo[2]) * SCALE

    def rect(x0, z0, x1, z1, colour):
        a, b = xy(x0, z0), xy(x1, z1)
        d.rectangle([a[0], a[1], b[0] - 1, b[1] - 1], fill=colour)

    d.text((MARGIN, 6), "Chapter 2 - Level 3: The Archives (F1 plan, from above; north is up)", fill=(235, 235, 235), font=font(14))
    for (x, y, z) in sorted(level.shell):
        if y < 0 and (x, 0, z) in level.air:
            pass
    for z in range(lo[2], hi[2] + 1):
        for x in range(lo[0], hi[0] + 1):
            if (x, 0, z) in level.air:
                rect(x, z, x + 1, z + 1, FLOOR[level.spaces[level.air[(x, 0, z)]]["style"]])
            elif any(((x + a, 0, z + b) in level.air) for a in (-1, 0, 1) for b in (-1, 0, 1)):
                rect(x, z, x + 1, z + 1, WALL)
    for (x, y, z), block in sorted(level.blocks.items(), key=lambda kv: kv[0][1]):
        name = block.split("[")[0].split(":")[1]
        if name in FURNITURE and (x, 0, z) in level.air and level.air.get((x, 0, z)):
            rect(x, z, x + 1, z + 1, FURNITURE[name])
    for gid, (cells, _, _) in level.gates.items():
        for x, y, z in cells:
            rect(x, z, x + 1, z + 1, (212, 160, 40))
    for s in level.spaces.values():
        if s["id"].startswith(NAMED_SKIP):
            continue
        x0, z0, x1, z1 = s["box"]
        d.text(xy(x0 + 1, z0 + 1), s["id"].replace("_", " "), fill=(20, 20, 20) if s["style"] != "vent" else (240, 240, 240), font=font(10))
    for a in level.anchors:
        px, _, pz = a["pos"]
        cx, cy = xy(px, pz)
        colour = KIND.get(a["kind"], (255, 255, 255))
        if a["kind"] == "hunter":
            d.text((cx - 4, cy - 7), "H", fill=colour, font=font(13))
        elif a["kind"] == "redwall":
            d.rectangle([cx - 3, cy - 9, cx + 3, cy + 9] if a["yaw"] in (90, 270) else [cx - 9, cy - 3, cx + 9, cy + 3], fill=colour)
        else:
            r = 5 if a["kind"] == "checkpoint" else 3
            d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=colour, outline=(0, 0, 0))
            if a["kind"] == "checkpoint":
                d.text((cx + 6, cy - 6), a["id"].split("_")[0].replace("cp", "CP").replace("reception", "CP1"), fill=(10, 90, 30), font=font(11))
    img.save(path)
