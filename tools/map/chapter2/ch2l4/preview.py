"""
Chapter 2, Level 4's picture, seen from above, to check the map by eye before building it (generate.py writes `level_preview.png` into
tools/map/chapter2/ch2l4/output/, git-ignored): the floors in the colour of their style (the dock concrete grey, the offices light, the bunker warm,
the steps darker the deeper they go), the walls dark, the raised platform, the trucks and the shelves in their own colour, the big door amber, and the
anchors by kind: checkpoints green, others yellow. North is up.
"""

from PIL import Image, ImageDraw, ImageFont

SCALE = 8
MARGIN = 20
FLOOR = {"lab": (205, 214, 222), "dock": (150, 152, 158), "office": (214, 214, 206), "bunker": (176, 138, 96)}
WALL = (30, 26, 24)
VOID = (12, 12, 14)
CONTAINER = {"red": (180, 60, 50), "blue": (60, 100, 170), "green": (70, 140, 84), "rust": (150, 96, 60), "yellow": (232, 190, 50)}
PROP = {"capsule": (90, 190, 230), "pillar": (235, 235, 235), "truck": (240, 200, 40), "shelf": (60, 90, 130), "platform": (96, 110, 130)}
KIND = {"checkpoint": (60, 200, 90), "object": (250, 210, 40)}
NAMED_SKIP = ("door_", "step_", "tesseract", "nook_")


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

    d.text((MARGIN, 6), "Chapter 2 - Level 4: Loading Dock (F1 plan, from above; north is up; stand-in blocks)", fill=(235, 235, 235), font=font(14))
    spaces = sorted(level.spaces.values(), key=lambda s: s["floor"])
    for s in spaces:
        x0, z0, x1, z1 = s["box"]
        rect(x0 - 1, z0 - 1, x1 + 1, z1 + 1, WALL)
    for s in spaces:
        x0, z0, x1, z1 = s["box"]
        base = FLOOR.get(s["style"], (120, 90, 66))
        shade = max(0.45, 1 + s["floor"] * 0.05) if s["floor"] < 0 else 1.0
        rect(x0, z0, x1, z1, tuple(int(c * shade) for c in base))
    colours = {level.layout["blocks"][n]: c for n, c in PROP.items() if n in level.layout["blocks"]}
    for (x, y, z), block in sorted(level.blocks.items(), key=lambda kv: kv[0][1]):
        if block.startswith("every_tunnel:container_"):
            rect(x, z, x + 1, z + 1, CONTAINER[block.split("_")[-1]])
        elif block.startswith("every_tunnel:office_desk"):
            rect(x, z, x + 1, z + 1, (120, 84, 50))
        elif block in colours:
            rect(x, z, x + 1, z + 1, colours[block])
    for gid, (cells, _, _) in level.gates.items():
        for x, y, z in cells:
            rect(x, z, x + 1, z + 1, (212, 160, 40))
    for s in level.spaces.values():
        if s["id"].startswith(NAMED_SKIP):
            continue
        x0, z0, x1, z1 = s["box"]
        d.text(xy(x0 + 1, z0 + 1), s["id"].replace("_", " "), fill=(20, 20, 20), font=font(10))
    for a in level.anchors:
        px, _, pz = a["pos"]
        cx, cy = xy(px, pz)
        r = 5 if a["kind"] == "checkpoint" else 3
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=KIND.get(a["kind"], (255, 255, 255)), outline=(0, 0, 0))
        d.text((cx + 6, cy - 6), a["id"], fill=(10, 60, 20), font=font(10))
    img.save(path)
