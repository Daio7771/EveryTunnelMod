"""Rowan's house (Chapter 2 Level 4, Phase 5): its shell, its furniture and the things its traps use, a "perfect home" of 1997, warm and
too tidy. Textures and block models; `tools/blocks/common/generate.py` calls [register]. A model's front faces north; the back (south)
is against the wall."""

import math

from PIL import Image, ImageDraw

NS = "every_tunnel"
SIZE = 32


def _clamp(c):
    return tuple(max(0, min(255, int(v))) for v in c)


def _grain(rng, colour, amount=5, size=SIZE):
    image = Image.new("RGB", (size, size))
    pixels = image.load()
    for x in range(size):
        for y in range(size):
            d = rng.randrange(-amount, amount + 1)
            pixels[x, y] = _clamp(c + d for c in colour)
    return image


def _wood(rng, colour):
    image = Image.new("RGB", (SIZE, SIZE))
    pixels = image.load()
    for x in range(SIZE):
        streak = rng.randrange(-9, 10)
        for y in range(SIZE):
            d = streak + rng.randrange(-3, 4) + 4 * math.sin((y + x * 3) / 5.0)
            pixels[x, y] = _clamp(c + d for c in colour)
    return image


# --- the studio's arena (Phase 8) -----------------------------------------------------------------------------------

def padded_panel(rng):
    """The quilted white padding of the arena's columns and of the walls' foot: four cushions, a button where they meet, grime."""
    image = _grain(rng, (204, 202, 194), 3)
    draw = ImageDraw.Draw(image)
    half = SIZE // 2
    for x0 in (0, half):
        for y0 in (0, half):
            draw.line((x0, y0, x0 + half - 1, y0), fill=(232, 231, 225))
            draw.line((x0, y0, x0, y0 + half - 1), fill=(226, 225, 219))
            draw.line((x0, y0 + half - 1, x0 + half - 1, y0 + half - 1), fill=(160, 156, 146))
            draw.line((x0 + half - 1, y0, x0 + half - 1, y0 + half - 1), fill=(166, 162, 152))
    for x, y in ((0, 0), (half, 0), (0, half), (half, half)):
        draw.rectangle((x, y, x + 1, y + 1), fill=(112, 108, 100))
    for _ in range(5):
        draw.point((rng.randrange(SIZE), rng.randrange(SIZE)), fill=(158, 144, 120))
    return image


def arena_tile(rng):
    """The arena's floor: pale clinical tiles, dark grout, a few scuffs."""
    image = _grain(rng, (168, 170, 170), 4)
    draw = ImageDraw.Draw(image)
    for p in (0, SIZE // 2):
        draw.line((p, 0, p, SIZE - 1), fill=(104, 106, 108))
        draw.line((0, p, SIZE - 1, p), fill=(104, 106, 108))
    for _ in range(3):
        x, y = rng.randrange(SIZE - 3), rng.randrange(SIZE)
        draw.line((x, y, x + 2, y), fill=(136, 134, 130))
    return image


def arena_wall(rng):
    """The arena's walls and ceiling: a large white panel, a seam at its edge and a screw at each corner."""
    image = _grain(rng, (206, 208, 206), 3)
    draw = ImageDraw.Draw(image)
    draw.line((0, 0, SIZE - 1, 0), fill=(226, 228, 226))
    draw.line((0, SIZE - 1, SIZE - 1, SIZE - 1), fill=(150, 154, 156))
    draw.line((SIZE - 1, 0, SIZE - 1, SIZE - 1), fill=(150, 154, 156))
    for x, y in ((2, 2), (SIZE - 4, 2), (2, SIZE - 4), (SIZE - 4, SIZE - 4)):
        draw.point((x, y), fill=(120, 122, 124))
    return image


def blood_splatter(rng):
    """Blood thrown against a wall: a blot, drops round it and two runs down from it; the rest is clear."""
    image = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    draw.ellipse((4, 3, 11, 9), fill=(104, 10, 10, 255))
    draw.ellipse((6, 4, 9, 7), fill=(72, 6, 8, 255))
    for _ in range(22):
        x, y = rng.randrange(1, SIZE - 1), rng.randrange(0, SIZE - 2)
        draw.point((x, y), fill=(rng.randrange(88, 128), 10, 10, 255))
    for x, end in ((5, 14), (9, 12)):
        draw.line((x, 8, x, end), fill=(94, 8, 10, 255))
        draw.point((x, end + 1), fill=(120, 16, 14, 255))
    return image


def speaker_grille(rng):
    image = _grain(rng, (52, 54, 58), 3)
    draw = ImageDraw.Draw(image)
    for y in range(3, SIZE - 2, 2):
        draw.line((3, y, SIZE - 4, y), fill=(16, 16, 18))
    draw.rectangle((0, 0, SIZE - 1, SIZE - 1), outline=(132, 136, 140))
    return image


def cable_rubber(rng):
    image = _grain(rng, (26, 26, 30), 4)
    draw = ImageDraw.Draw(image)
    for y in range(1, SIZE, 4):
        draw.line((0, y, SIZE - 1, y), fill=(58, 58, 64))
    return image


# --- the military bunker under the dock, and the pit under Rowan's house ---------------------------------------------

def _stains(image, rng, count, colour):
    """A few soft damp patches."""
    pixels = image.load()
    for _ in range(count):
        cx, cy, r = rng.randrange(SIZE), rng.randrange(SIZE), rng.uniform(1.5, 3.5)
        for x in range(SIZE):
            for y in range(SIZE):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r * r and rng.random() < 0.7:
                    pixels[x, y] = _clamp((pixels[x, y][i] * 2 + colour[i]) // 3 for i in range(3))


def bunker_concrete(rng):
    """Cast concrete: the formwork's seam, its tie holes, old damp."""
    image = _grain(rng, (128, 128, 120), 6)
    _stains(image, rng, 2, (84, 80, 64))
    draw = ImageDraw.Draw(image)
    draw.line((0, 0, SIZE - 1, 0), fill=(96, 96, 90))
    for x in (3, SIZE - 4):
        draw.rectangle((x, 7, x + 1, 8), fill=(70, 70, 66))
    return image


def bunker_dado(rng):
    """The olive paint along the foot of the walls, chipped to the concrete."""
    image = _grain(rng, (84, 94, 60), 4)
    _stains(image, rng, 1, (54, 56, 38))
    draw = ImageDraw.Draw(image)
    draw.line((SIZE - 1, 0, SIZE - 1, SIZE - 1), fill=(66, 74, 46))
    for _ in range(6):
        draw.point((rng.randrange(SIZE), rng.randrange(SIZE)), fill=(130, 130, 120))
    return image


def bunker_trim(rng):
    """Where the paint ends: concrete over a black line over olive."""
    image = bunker_concrete(rng)
    image.paste(bunker_dado(rng).crop((0, 0, SIZE, SIZE // 2)), (0, SIZE // 2))
    ImageDraw.Draw(image).rectangle((0, SIZE // 2 - 2, SIZE - 1, SIZE // 2 - 1), fill=(34, 34, 30))
    return image


def bunker_floor(rng):
    """Steel chequer plate."""
    image = _grain(rng, (84, 86, 88), 5)
    draw = ImageDraw.Draw(image)
    for y in range(1, SIZE - 2, 4):
        for x in range(1, SIZE - 2, 4):
            turn = (x // 4 + y // 4) % 2
            draw.line((x, y + 2 * turn, x + 2, y + 2 * (1 - turn)), fill=(136, 138, 140))
    _stains(image, rng, 1, (90, 60, 40))
    return image


def bunker_pipe(rng):
    image = _grain(rng, (104, 108, 84), 5)
    draw = ImageDraw.Draw(image)
    draw.line((0, 2, SIZE - 1, 2), fill=(150, 154, 124))
    _stains(image, rng, 2, (120, 66, 30))
    return image


def pit_stone(rng):
    """Rough dark stone, dug and never faced."""
    image = _grain(rng, (68, 64, 60), 9)
    draw = ImageDraw.Draw(image)
    for row, y in enumerate((0, 5, 11)):
        draw.line((0, y, SIZE - 1, y + rng.randrange(-1, 2)), fill=(34, 30, 28))
        for x in range(rng.randrange(2, 6) + row, SIZE, rng.randrange(6, 9)):
            draw.line((x, y, x + rng.randrange(-1, 2), y + 5), fill=(38, 34, 31))
    return image


def pit_dirt(rng):
    image = _grain(rng, (74, 54, 38), 9)
    draw = ImageDraw.Draw(image)
    for _ in range(9):
        x, y = rng.randrange(SIZE - 1), rng.randrange(SIZE - 1)
        draw.rectangle((x, y, x + 1, y), fill=(112, 100, 86))
    _stains(image, rng, 2, (40, 28, 20))
    return image


# --- the shell ------------------------------------------------------------------------------------------------------

def wallpaper(rng):
    image = _grain(rng, (214, 190, 138), 3)
    draw = ImageDraw.Draw(image)
    for x in range(0, SIZE, 8):
        draw.rectangle((x, 0, x + 2, SIZE - 1), fill=(200, 172, 120))
        draw.line((x + 3, 0, x + 3, SIZE - 1), fill=(226, 206, 160))
    for i, (x, y) in enumerate((x, y) for x in (6, 22) for y in (4, 20)):
        y = (y + (8 if x == 22 else 0)) % SIZE
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            image.putpixel(((x + dx) % SIZE, (y + dy) % SIZE), (164, 92, 76))
        image.putpixel((x, y), (232, 204, 120))
        image.putpixel((x, (y + 2) % SIZE), (112, 124, 82))
        image.putpixel(((x + 1) % SIZE, (y + 3) % SIZE), (112, 124, 82))
    return image


def wainscot(rng):
    image = _grain(rng, (232, 226, 212), 2)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 31, 2), fill=(246, 242, 232))
    draw.line((0, 3, 31, 3), fill=(170, 160, 142))
    for x0 in (2, 18):
        draw.rectangle((x0, 7, x0 + 11, 26), outline=(188, 180, 162))
        draw.line((x0 + 1, 8, x0 + 10, 8), fill=(206, 198, 182))
        draw.line((x0 + 1, 8, x0 + 1, 25), fill=(206, 198, 182))
        draw.line((x0 + 1, 25, x0 + 10, 25), fill=(250, 248, 240))
    draw.rectangle((0, 29, 31, 31), fill=(214, 206, 190))
    return image


def parquet(rng):
    image = Image.new("RGB", (SIZE, SIZE))
    pixels = image.load()
    tones = {(cx, cy): rng.randrange(-12, 13) for cx in range(4) for cy in range(4)}
    for x in range(SIZE):
        for y in range(SIZE):
            cx, cy = x // 8, y // 8
            across = (cx + cy) % 2 == 0
            d = tones[cx, cy] + rng.randrange(-4, 5)
            if (y if across else x) % 4 == 0:
                d -= 26
            if (x % 8 == 0) or (y % 8 == 0):
                d -= 18
            pixels[x, y] = _clamp(c + d for c in (146, 98, 58))
    return image


def carpet(rng):
    image = _grain(rng, (116, 40, 40), 8)
    draw = ImageDraw.Draw(image)
    for x in range(0, SIZE, 16):
        for y in range(0, SIZE, 16):
            draw.polygon((x + 8, y + 3, x + 13, y + 8, x + 8, y + 13, x + 3, y + 8), outline=(150, 84, 56))
            draw.point((x + 8, y + 8), fill=(186, 140, 84))
    return image


def tiles(rng):
    image = Image.new("RGB", (SIZE, SIZE))
    pixels = image.load()
    for x in range(SIZE):
        for y in range(SIZE):
            base = (228, 224, 214) if (x // 16 + y // 16) % 2 == 0 else (58, 62, 66)
            d = rng.randrange(-4, 5) - (22 if x % 16 == 0 or y % 16 == 0 else 0)
            pixels[x, y] = _clamp(c + d for c in base)
    return image


def ceiling(rng):
    image = _grain(rng, (236, 232, 222), 3)
    draw = ImageDraw.Draw(image)
    draw.rectangle((1, 1, 30, 30), outline=(218, 212, 200))
    draw.rectangle((2, 2, 29, 29), outline=(246, 244, 238))
    return image


def rotten_board(rng):
    image = Image.new("RGB", (SIZE, SIZE))
    pixels = image.load()
    for x in range(SIZE):
        for y in range(SIZE):
            base = (104, 84, 64) if (y // 8) % 2 == 0 else (92, 74, 57)
            d = rng.randrange(-7, 8) + (6 if (x + (y // 8) * 11) % 13 < 3 else 0)
            pixels[x, y] = _clamp(c + d for c in base)
    draw = ImageDraw.Draw(image)
    for y in (0, 8, 16, 24):
        draw.line((0, y, 31, y), fill=(24, 18, 14))
        for x in ((3, 28) if y % 16 == 0 else (13, 18)):
            draw.point((x, y + 3), fill=(150, 144, 134))
            draw.point((x, y + 4), fill=(40, 32, 26))
    draw.line((5, 9, 10, 12, 14, 11, 21, 15), fill=(20, 14, 10))
    draw.line((17, 25, 20, 28, 27, 29), fill=(20, 14, 10))
    draw.line((22, 2, 25, 4, 24, 7), fill=(30, 22, 16))
    draw.ellipse((2, 18, 7, 21), fill=(52, 46, 30))
    return image


def door(rng):
    image = _wood(rng, (108, 66, 40))
    draw = ImageDraw.Draw(image)
    for y0, y1 in ((3, 13), (18, 28)):
        for x0, x1 in ((3, 14), (18, 29)):
            draw.rectangle((x0, y0, x1, y1), outline=(58, 34, 20))
            draw.line((x0 + 1, y0 + 1, x1 - 1, y0 + 1), fill=(74, 44, 26))
            draw.line((x0 + 1, y1 - 1, x1 - 1, y1 - 1), fill=(146, 96, 62))
    return image


# --- the furniture's surfaces ---------------------------------------------------------------------------------------

def walnut(rng):
    return _wood(rng, (96, 58, 36))


def oak(rng):
    return _wood(rng, (164, 116, 70))


def enamel(rng):
    image = _grain(rng, (226, 228, 222), 2)
    ImageDraw.Draw(image).line((2, 2, 2, 29), fill=(246, 248, 244))
    return image


def chrome(rng):
    return _grain(rng, (172, 178, 184), 8)


def brass(rng):
    return _grain(rng, (194, 154, 72), 9)


def black(rng):
    return _grain(rng, (34, 32, 34), 3)


def red_paint(rng):
    return _grain(rng, (178, 40, 32), 6)


def velvet(colour):
    def texture(rng):
        image = _grain(rng, colour, 6)
        draw = ImageDraw.Draw(image)
        for x in range(4, SIZE, 8):
            for y in range(4, SIZE, 8):
                draw.point((x, y), fill=_clamp(c - 34 for c in colour))
                draw.point((x, y - 1), fill=_clamp(c + 24 for c in colour))
        return image
    return texture


def cloth(rng):
    image = _grain(rng, (232, 226, 210), 3)
    draw = ImageDraw.Draw(image)
    draw.rectangle((1, 1, 30, 30), outline=(186, 150, 112))
    return image


def lampshade(rng):
    image = _grain(rng, (255, 214, 140), 4)
    draw = ImageDraw.Draw(image)
    for x in range(0, SIZE, 5):
        draw.line((x, 0, x, 31), fill=(240, 190, 112))
    return image


def flame(rng):
    return _grain(rng, (255, 190, 80), 12)


def curtain(rng):
    image = Image.new("RGB", (SIZE, SIZE))
    pixels = image.load()
    for x in range(SIZE):
        fold = 26 * math.sin(x * math.pi / 3.0)
        for y in range(SIZE):
            pixels[x, y] = _clamp(c + fold + rng.randrange(-4, 5) for c in (140, 46, 44))
    return image


def evening(rng):
    """What the fake windows show: a sunset over black hills that never moves."""
    image = Image.new("RGB", (SIZE, SIZE))
    draw = ImageDraw.Draw(image)
    for y in range(SIZE):
        t = y / 31.0
        draw.line((0, y, 31, y), fill=_clamp((96 + 150 * t, 96 + 70 * t, 150 - 40 * t)))
    draw.ellipse((17, 15, 25, 23), fill=(255, 226, 150))
    draw.polygon((0, 31, 0, 23, 8, 19, 16, 24, 24, 21, 31, 25, 31, 31), fill=(40, 34, 48))
    return image


def books(rng):
    image = Image.new("RGB", (SIZE, SIZE), (58, 36, 22))
    draw = ImageDraw.Draw(image)
    colours = ((128, 40, 36), (44, 84, 66), (40, 58, 100), (164, 128, 66), (92, 52, 92), (188, 176, 150))
    for y0, y1 in ((2, 14), (18, 30)):
        x = 2
        while x < 30:
            w = rng.randrange(2, 4)
            top = y0 + rng.randrange(0, 3)
            colour = colours[rng.randrange(len(colours))]
            draw.rectangle((x, top, min(29, x + w - 1), y1), fill=colour)
            draw.line((x, top + 2, min(29, x + w - 1), top + 2), fill=(216, 190, 120))
            x += w + (1 if rng.randrange(5) == 0 else 0)
        draw.line((0, y1 + 1, 31, y1 + 1), fill=(132, 90, 56))
    return image


def drawers(rng):
    image = _wood(rng, (110, 68, 42))
    draw = ImageDraw.Draw(image)
    for y in (2, 12, 22):
        draw.rectangle((2, y, 29, y + 7), outline=(58, 34, 20))
        draw.line((3, y + 1, 28, y + 1), fill=(150, 100, 64))
        draw.rectangle((13, y + 3, 18, y + 4), fill=(206, 166, 80))
    return image


def doors_front(rng, base=(214, 206, 180)):
    image = _grain(rng, base, 3)
    draw = ImageDraw.Draw(image)
    for x0 in (2, 17):
        draw.rectangle((x0, 3, x0 + 12, 28), outline=_clamp(c - 60 for c in base))
        draw.rectangle((x0 + 2, 5, x0 + 10, 26), outline=_clamp(c - 30 for c in base))
    draw.rectangle((12, 14, 13, 18), fill=(150, 120, 60))
    draw.rectangle((18, 14, 19, 18), fill=(150, 120, 60))
    return image


def cupboard_inside(rng):
    image = _grain(rng, (44, 34, 26), 4)
    draw = ImageDraw.Draw(image)
    draw.line((0, 15, 31, 15), fill=(120, 96, 70))
    for x, h, colour in ((4, 8, (170, 60, 40)), (10, 6, (200, 190, 160)), (20, 9, (60, 100, 90)), (25, 5, (180, 140, 60))):
        draw.rectangle((x, 15 - h, x + 3, 14), fill=colour)
    draw.rectangle((6, 22, 14, 30), fill=(150, 150, 156))
    return image


def wardrobe_front(rng):
    image = doors_front(rng, (134, 86, 52))
    ImageDraw.Draw(image).line((15, 0, 15, 31), fill=(46, 28, 16))
    return image


def oven_front(rng):
    image = enamel(rng)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 31, 6), fill=(190, 194, 192))
    for x in (5, 12, 19, 26):
        draw.ellipse((x - 2, 1, x + 1, 4), fill=(40, 40, 44))
    draw.rectangle((4, 11, 27, 25), fill=(30, 26, 28), outline=(150, 154, 158))
    draw.line((5, 9, 26, 9), fill=(130, 134, 140))
    draw.line((7, 13, 12, 13), fill=(96, 90, 96))
    return image


def fridge_front(rng):
    image = enamel(rng)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 31, 31), outline=(186, 190, 188))
    draw.rectangle((24, 9, 26, 22), fill=(150, 156, 164), outline=(96, 100, 108))
    draw.rectangle((6, 6, 13, 13), fill=(240, 230, 190))
    draw.line((7, 8, 12, 8), fill=(60, 90, 170))
    draw.line((7, 11, 11, 11), fill=(190, 60, 50))
    draw.ellipse((9, 4, 11, 6), fill=(200, 50, 40))
    return image


def clock_face(rng):
    image = _wood(rng, (86, 50, 30))
    draw = ImageDraw.Draw(image)
    draw.ellipse((4, 4, 27, 27), fill=(236, 226, 196), outline=(186, 148, 70), width=2)
    for i in range(12):
        a = i * math.pi / 6
        draw.point((15.5 + 9 * math.sin(a), 15.5 - 9 * math.cos(a)), fill=(30, 24, 20))
    # Stopped at a quarter past three.
    draw.line((15, 15, 23, 15), fill=(20, 16, 12))
    draw.line((15, 15, 15, 10), fill=(20, 16, 12), width=2)
    return image


def clock_case(rng):
    image = _wood(rng, (86, 50, 30))
    draw = ImageDraw.Draw(image)
    draw.rectangle((8, 3, 23, 28), fill=(34, 24, 20), outline=(186, 148, 70))
    draw.line((16, 4, 12, 20), fill=(196, 160, 80))
    draw.ellipse((9, 18, 16, 25), fill=(206, 170, 88))
    return image


def rug(rng):
    image = _grain(rng, (38, 70, 66), 6)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 31, 31), outline=(178, 146, 90))
    draw.rectangle((3, 3, 28, 28), outline=(118, 50, 44))
    draw.polygon((16, 7, 25, 16, 16, 25, 7, 16), outline=(196, 168, 112))
    draw.polygon((16, 12, 20, 16, 16, 20, 12, 16), fill=(140, 58, 48))
    return image


def radio_front(rng):
    image = _wood(rng, (122, 72, 40))
    draw = ImageDraw.Draw(image)
    draw.rectangle((2, 4, 18, 27), fill=(184, 164, 122), outline=(60, 36, 20))
    for y in range(7, 26, 3):
        draw.line((4, y, 16, y), fill=(98, 80, 54))
    draw.rectangle((21, 5, 29, 13), fill=(232, 206, 130), outline=(60, 36, 20))
    draw.line((26, 6, 26, 12), fill=(176, 34, 28))
    for x in (23, 28):
        draw.ellipse((x - 2, 19, x + 1, 22), fill=(226, 222, 206), outline=(60, 36, 20))
    return image


def photo(rng):
    image = Image.new("RGB", (SIZE, SIZE), (150, 116, 60))
    draw = ImageDraw.Draw(image)
    draw.rectangle((3, 3, 28, 28), fill=(216, 196, 160))
    for x, y in ((10, 12), (21, 11), (16, 18)):
        draw.ellipse((x - 3, y - 3, x + 3, y + 3), fill=(120, 96, 76))
        draw.rectangle((x - 4, y + 4, x + 4, 28), fill=(92, 72, 58))
    return image


FACES = (  # hair, clothes, long hair, small
    ((70, 46, 30), (40, 44, 66), False, False),
    ((110, 64, 34), (112, 44, 52), True, False),
    ((160, 112, 60), (60, 96, 80), False, True),
)


def portrait(face, eyes):
    """A member of the family in a gilded frame; [eyes] 0 shut, 1 half open, 2 open and on you."""
    hair, clothes, long_hair, small = FACES[face]

    def texture(rng):
        image = Image.new("RGB", (SIZE, SIZE), (164, 128, 62))
        draw = ImageDraw.Draw(image)
        draw.rectangle((1, 1, 30, 30), outline=(214, 180, 98))
        draw.rectangle((3, 3, 28, 28), fill=(52, 36, 34), outline=(96, 72, 34))
        top = 10 if small else 7
        if long_hair:
            draw.rectangle((9, top + 1, 22, top + 17), fill=hair)
        draw.ellipse((9, top - 2, 22, top + 8), fill=hair)
        draw.ellipse((10, top + 1, 21, top + 16), fill=(222, 184, 150))
        draw.rectangle((11, top + 1, 20, top + 3), fill=hair)
        draw.polygon((6, 28, 10, top + 18, 21, top + 18, 25, 28), fill=clothes)
        draw.line((15, top + 17, 16, top + 17), fill=(230, 220, 200))
        y = top + 7
        for x in (12, 17):
            if eyes == 0:
                draw.line((x, y + 1, x + 2, y + 1), fill=(96, 62, 50))
            elif eyes == 1:
                draw.line((x, y, x + 2, y), fill=(96, 62, 50))
                draw.line((x, y + 1, x + 2, y + 1), fill=(236, 232, 220))
                image.putpixel((x + 1, y + 1), (60, 20, 20))
            else:
                draw.rectangle((x, y - 1, x + 2, y + 2), fill=(255, 252, 240))
                draw.rectangle((x + 1, y, x + 1, y + 1), fill=(176, 16, 12))
        mouth = top + 12
        if eyes == 2:
            draw.line((12, mouth, 13, mouth + 1, 18, mouth + 1, 19, mouth), fill=(120, 40, 40))
        else:
            draw.line((13, mouth, 18, mouth), fill=(150, 86, 76))
        return image
    return texture


def drag_trail(rng):
    """What the director leaves behind him on the dock: a dark smear and drops, on nothing."""
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))

    def drop(cx, cy, radius):
        for y in range(SIZE):
            for x in range(SIZE):
                if (x - cx) ** 2 + (y - cy) ** 2 <= radius * radius:
                    img.putpixel((x, y), _grain(rng, (74, 16, 14), 6, 1).getpixel((0, 0))[:3] + (235,))

    y = rng.uniform(SIZE * 0.35, SIZE * 0.65)
    for x in range(int(SIZE * 0.1), int(SIZE * 0.9), max(1, SIZE // 16)):           # the dragged smear, broken
        if rng.random() < 0.7:
            y += rng.uniform(-1.0, 1.0) * SIZE / 32
            drop(x, y, rng.uniform(0.5, 1.3) * SIZE / 16)
    for _ in range(5):                                                              # the drops round it
        drop(rng.uniform(0.15, 0.85) * SIZE, rng.uniform(0.15, 0.85) * SIZE, rng.uniform(0.4, 0.9) * SIZE / 16)
    return img


def register(a, el, prop, whole, rng, model, horizontal_blockstate, cube_all, material, glow):
    """Adds the house's textures, models and blocks to [a] with the generator's helpers; [material] is its Material class."""

    wood = material(0.3, porosity=0.4, relief=0.3)
    soft = material(0.05, porosity=0.8, relief=0.4)
    paint = material(0.35, relief=0.15)
    shiny = material(0.6, relief=0.15)
    lit = material(0.4, relief=0.0, emission=glow["DIFFUSER_GLOW"])

    def texture(name, draw, mat, tiles=False):
        a.texture(name, draw(rng(name)), mat, tiles=tiles)

    # The director's trail (the Loading Dock, his return): three marks, lying flat.
    variants = {}
    for n in range(3):
        texture(f"drag_trail_{n}", drag_trail, material(0.55, relief=0.05))
        a.models[f"drag_trail_{n}"] = {"parent": "minecraft:block/block", "ambientocclusion": False,
                                       "textures": {"t": f"every_tunnel:block/drag_trail_{n}", "particle": f"every_tunnel:block/drag_trail_{n}"},
                                       "elements": [{"from": [0, 0.1, 0], "to": [16, 0.1, 16], "faces": {"up": {"texture": "#t"}}}]}
    for facing in ("down", "up", "north", "south", "west", "east"):
        for pattern in range(16):
            variants[f"facing={facing},pattern={pattern}"] = {"model": f"every_tunnel:block/drag_trail_{pattern % 3}"}
    a.block("drag_trail", "Drag Trail", {"variants": variants},
            {"parent": "minecraft:item/generated", "textures": {"layer0": "every_tunnel:block/drag_trail_0"}})

    # The shell and the two full blocks that change.
    for bid, label, draw, mat in (
            ("house_wallpaper", "Wallpaper", wallpaper, soft),
            ("house_wainscot", "Wood Panelling", wainscot, paint),
            ("house_parquet", "Parquet", parquet, wood),
            ("house_carpet", "Carpet", carpet, soft),
            ("house_tile", "Kitchen Tile", tiles, shiny),
            ("house_ceiling", "House Ceiling", ceiling, soft),
            ("creaky_board", "Worn Floorboard", rotten_board, soft),
            ("house_door", "House Door", door, wood),
            ("padded_panel", "Padded Panel", padded_panel, soft),
            ("arena_tile", "Arena Tile", arena_tile, shiny),
            ("arena_wall", "Arena Panel", arena_wall, paint),
            ("bunker_concrete", "Bunker Concrete", bunker_concrete, soft),
            ("bunker_dado", "Bunker Paint", bunker_dado, paint),
            ("bunker_trim", "Bunker Paint Edge", bunker_trim, paint),
            ("bunker_floor", "Chequer Plate", bunker_floor, shiny),
            ("pit_stone", "Pit Stone", pit_stone, soft),
            ("pit_dirt", "Pit Earth", pit_dirt, soft)):
        texture(bid, draw, mat, tiles=True)
        a.models[bid] = cube_all(bid)
        a.block(bid, label, {"variants": {"": {"model": f"{NS}:block/{bid}"}}}, {"parent": f"{NS}:block/{bid}"})

    for name, draw, mat in (
            ("house_walnut", walnut, wood), ("house_oak", oak, wood), ("house_enamel", enamel, shiny), ("house_chrome", chrome, shiny),
            ("house_brass", brass, shiny), ("house_black", black, paint), ("house_red", red_paint, paint),
            ("house_green_velvet", velvet((66, 100, 74)), soft), ("house_red_velvet", velvet((138, 54, 52)), soft),
            ("house_cloth", cloth, soft), ("house_shade", lampshade, lit), ("house_flame", flame, lit), ("house_curtain", curtain, soft),
            ("house_evening", evening, lit), ("house_books", books, paint), ("house_drawers", drawers, wood),
            ("house_cupboard_front", doors_front, paint), ("house_cupboard_inside", cupboard_inside, paint),
            ("house_wardrobe_front", wardrobe_front, wood), ("house_oven_front", oven_front, shiny), ("house_fridge_front", fridge_front, shiny),
            ("house_clock_face", clock_face, paint), ("house_clock_case", clock_case, paint), ("house_rug", rug, soft),
            ("house_radio", radio_front, wood), ("photo_frame", photo, paint)):
        texture(name, draw, mat)

    for name, draw, mat in (("blood_splatter", blood_splatter, shiny), ("speaker_grille", speaker_grille, paint), ("cable_rubber", cable_rubber, paint),
                            ("bunker_pipe", bunker_pipe, paint)):
        texture(name, draw, mat)

    full = (0, 0, 16, 16)

    def legs(x0, x1, z0, z1, top, tex, w=2):
        return [el((x, 0, z), (x + w, top, z + w), tex) for x in (x0, x1 - w) for z in (z0, z1 - w)]

    def piece(block_id, name, textures, els, ao=True):
        prop(block_id, name, textures, whole(els) if any(v < 0 or v > 16 for e in els for v in (*e["from"], *e["to"])) else els, ao=ao)

    # The arena: blood against a wall (flat on it), the announcements' horn, and a thick cable lying on the floor (it replaces
    # chains laid flat, which hung a hand above it).
    a.models["blood_splatter"] = {"parent": "minecraft:block/block", "ambientocclusion": False,
                                  "textures": {"t": f"{NS}:block/blood_splatter", "particle": f"{NS}:block/blood_splatter"},
                                  "elements": [{"from": [0, 0, 15.9], "to": [16, 16, 16], "faces": {"north": {"texture": "#t"}}}]}
    a.block("blood_splatter", "Blood Splatter", horizontal_blockstate("blood_splatter"),
            {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:block/blood_splatter"}})
    piece("wall_speaker", "Wall Speaker", {"g": "speaker_grille", "m": "house_black"},
          [el((3, 4, 12), (13, 13, 16), "m", north="g"), el((5, 2, 14), (11, 4, 16), "m")])
    piece("wall_pipes", "Wall Pipes", {"p": "bunker_pipe", "m": "house_black"},
          [el((0, 9, 12), (16, 13, 16), "p"), el((0, 3.5, 13), (16, 6, 15.5), "p"), el((7, 2.5, 14), (9, 14, 16), "m")])
    a.models["floor_cable"] = model({"c": "cable_rubber"}, [el((5, 0, 0), (8.5, 2.5, 16), "c"), el((10, 0, 0), (11.5, 1.5, 16), "c")])
    a.block("floor_cable", "Floor Cable",
            {"variants": {"axis=z": {"model": f"{NS}:block/floor_cable"}, "axis=x": {"model": f"{NS}:block/floor_cable", "y": 90},
                          "axis=y": {"model": f"{NS}:block/floor_cable"}}},
            {"parent": f"{NS}:block/floor_cable"})

    # The long table: it is walked round, never over (its collision is taller than a jump). Which of the three settings a block shows
    # depends on where it stands, so that a long table is not one plate over and over.
    textures = {"c": "house_cloth", "w": "house_walnut", "s": "house_enamel", "b": "house_brass", "f": "house_flame"}
    bare = [el((0, 12, 0), (16, 14, 16), "c"), el((5, 0, 5), (11, 12, 11), "w")]
    settings = {
        "": bare,
        "_plate": bare + [el((3, 14, 3), (11, 14.5, 11), "s"), el((5, 14.5, 5), (9, 15, 9), "b"), el((12, 14, 11), (14, 17, 13), "s")],
        "_candle": bare + [el((6, 14, 6), (10, 15, 10), "b"), el((7.3, 15, 7.3), (8.7, 20, 8.7), "s"), el((7.5, 20, 7.5), (8.5, 22, 8.5), "f")],
    }
    for suffix, els in settings.items():
        a.models[f"house_table{suffix}"] = model(textures, els)
    a.block("house_table", "Dining Table",
            {"variants": {key: [{**value, "model": f"{NS}:block/house_table{suffix}", "weight": weight}
                                for suffix, weight in (("", 3), ("_plate", 3), ("_candle", 1))]
                          for key, value in horizontal_blockstate("house_table")["variants"].items()}},
            {"parent": f"{NS}:block/house_table_plate"})
    piece("house_chair", "Dining Chair", {"w": "house_walnut", "v": "house_red_velvet"},
          legs(3, 13, 3, 13, 7, "w") + [el((3, 7, 3), (13, 8, 13), "w"), el((4, 8, 4), (12, 9, 12), "v"),
                                       el((3, 9, 11), (5, 20, 13), "w"), el((11, 9, 11), (13, 20, 13), "w"),
                                       el((5, 14, 11), (11, 19, 12.5), "v"), el((3, 20, 11), (13, 21, 13), "w")])
    piece("house_dresser", "Chest of Drawers", {"w": "house_walnut", "d": "house_drawers", "b": "house_brass"},
          [el((0.5, 1, 1), (15.5, 15, 16), "w", north=("d", full)), el((0, 15, 0), (16, 16, 16), "w"),
           el((0.5, 0, 1), (2.5, 1, 3), "w"), el((13.5, 0, 1), (15.5, 1, 3), "w"), el((0.5, 0, 14), (2.5, 1, 16), "w"), el((13.5, 0, 14), (15.5, 1, 16), "w")])
    piece("house_ottoman", "Ottoman", {"w": "house_walnut", "v": "house_red_velvet", "b": "house_brass"},
          legs(2, 14, 2, 14, 2, "w") + [el((1, 2, 1), (15, 8, 15), "v"), el((0.8, 3, 0.8), (15.2, 4, 15.2), "b")])
    piece("house_sofa", "Parlour Sofa", {"w": "house_walnut", "v": "house_green_velvet", "c": "house_cloth"},
          legs(0.5, 15.5, 1, 15, 2, "w") + [el((0, 2, 0), (16, 5, 16), "v"), el((0.3, 5, 0.3), (15.7, 8, 12), "v"),
                                           el((0, 8, 12), (16, 15, 16), "v"), el((0, 14.5, 11.5), (16, 16, 16), "w"),
                                           el((4, 12, 11.6), (12, 15, 12), "c")])
    piece("house_coffee_table", "Coffee Table", {"w": "house_walnut", "o": "house_oak", "c": "house_cloth"},
          legs(1, 15, 1, 15, 6, "w") + [el((0, 6, 0), (16, 8, 16), "o"), el((2, 2, 2), (14, 3, 14), "w"), el((4, 3, 5), (11, 4, 11), "c")])
    piece("house_bookcase", "Parlour Bookcase", {"w": "house_walnut", "k": "house_books", "b": "house_brass"},
          [el((0, 0, 5), (16, 16, 16), "w"), el((1, 1, 4.5), (15, 15, 5), "w", north=("k", full)),
           el((0, 15, 4), (16, 16, 16), "w"), el((0, 0, 4), (1, 16, 5), "w"), el((15, 0, 4), (16, 16, 5), "w")])
    piece("house_wardrobe", "Wardrobe", {"w": "house_walnut", "f": "house_wardrobe_front"},
          [el((0, 0, 2), (16, 16, 16), "w", north=("f", full))])
    piece("house_fridge", "Refrigerator", {"e": "house_enamel", "f": "house_fridge_front", "k": "house_black"},
          [el((1, 1, 2), (15, 16, 16), "e", north=("f", full)), el((2, 0, 3), (14, 1, 15), "k")])
    piece("house_stove", "Gas Stove", {"e": "house_enamel", "f": "house_oven_front", "k": "house_black", "c": "house_chrome"},
          [el((0, 0, 1), (16, 14, 16), "e", north=("f", full)), el((0, 14, 1), (16, 15, 16), "c"),
           el((2, 15, 3), (7, 16, 8), "k"), el((9, 15, 3), (14, 16, 8), "k"), el((2, 15, 9), (7, 16, 14), "k"), el((9, 15, 9), (14, 16, 14), "k"),
           el((0, 15, 15), (16, 22, 16), "e")])
    piece("house_kitchen_unit", "Kitchen Unit", {"w": "house_oak", "f": "house_cupboard_front", "e": "house_enamel", "k": "house_black"},
          [el((0, 1, 2), (16, 14, 16), "e", north=("f", full)), el((0, 0, 4), (16, 1, 16), "k"), el((0, 14, 1), (16, 16, 16), "w")])

    # The wall cupboards the handwheel is looked for in: shut, or both doors swung out.
    body = [el((0, 0, 9), (16, 1, 16), "e"), el((0, 15, 9), (16, 16, 16), "e"), el((0, 1, 9), (1, 15, 16), "e"), el((15, 1, 9), (16, 15, 16), "e")]
    textures = {"e": "house_enamel", "f": "house_cupboard_front", "i": "house_cupboard_inside", "b": "house_brass"}
    a.models["house_cabinet"] = model(textures, body + [el((1, 1, 9), (15, 15, 16), "e", north=("f", full))])
    a.models["house_cabinet_open"] = model(textures, body + [
        el((1, 1, 15), (15, 15, 16), "i", north=("i", full)),
        el((0, 0, 2), (1, 16, 9), "e", west=("f", (0, 0, 8, 16)), east=("f", (8, 0, 16, 16))),
        el((15, 0, 2), (16, 16, 9), "e", west=("f", (0, 0, 8, 16)), east=("f", (8, 0, 16, 16)))])
    a.block("house_cabinet", "Kitchen Cupboard",
            {"variants": {f"{key},open={str(state).lower()}": {**value, "model": value["model"] + ("_open" if state else "")}
                          for key, value in horizontal_blockstate("house_cabinet")["variants"].items() for state in (False, True)}},
            {"parent": f"{NS}:block/house_cabinet"})

    # The gas valve on its pipe, without and with its red handwheel.
    pipe = [el((7, 0, 13), (9, 16, 15), "c"), el((6, 1, 12), (10, 3, 16), "c"), el((6, 13, 12), (10, 15, 16), "c"),
            el((5, 6, 12), (11, 10, 16), "b"), el((7, 7, 10), (9, 9, 12), "c")]
    wheel = [el((3, 12, 9), (13, 13.5, 10.5), "r"), el((3, 2.5, 9), (13, 4, 10.5), "r"), el((3, 4, 9), (4.5, 12, 10.5), "r"),
             el((11.5, 4, 9), (13, 12, 10.5), "r"), el((4.5, 7.4, 9), (11.5, 8.6, 10), "r"), el((7.4, 4, 9), (8.6, 12, 10), "r"),
             el((6.8, 6.8, 8.5), (9.2, 9.2, 10), "b")]
    textures = {"c": "house_chrome", "b": "house_brass", "r": "house_red"}
    a.models["house_valve"] = model(textures, pipe, ao=False)
    a.models["house_valve_wheel"] = model(textures, pipe + wheel, ao=False)
    a.block("house_valve", "Gas Valve",
            {"variants": {f"{key},wheel={str(state).lower()}": {**value, "model": value["model"] + ("_wheel" if state else "")}
                          for key, value in horizontal_blockstate("house_valve")["variants"].items() for state in (False, True)}},
            {"parent": f"{NS}:block/house_valve_wheel"})

    piece("house_radio", "Radio", {"w": "house_walnut", "f": "house_radio", "c": "house_chrome", "b": "house_brass"},
          [el((1, 0.5, 5), (15, 9, 11), "w", north=("f", full)), el((2, 0, 6), (4, 0.5, 10), "b"), el((12, 0, 6), (14, 0.5, 10), "b"),
           el((3, 9, 7), (13, 10, 9), "w"), el((13, 9, 9), (13.6, 16, 9.6), "c")], ao=False)
    piece("photo_frame", "Framed Photograph", {"p": "photo_frame", "w": "house_brass"},
          [el((4, 0, 7), (12, 10, 8), "w", north=("p", full)), el((7.5, 0, 8), (8.5, 6, 10), "w")], ao=False)

    # A window onto an evening that never ends, with its curtains tied back.
    piece("house_window", "Curtained Window", {"g": "house_evening", "w": "house_enamel", "c": "house_curtain", "b": "house_brass"},
          [el((2, 1, 15), (14, 15, 16), "w", north=("g", full)),
           el((1, 0, 14), (15, 1, 16), "w"), el((1, 15, 14.5), (15, 16, 16), "w"), el((1, 1, 14.5), (2, 15, 16), "w"), el((14, 1, 14.5), (15, 15, 16), "w"),
           el((7.6, 1, 14.6), (8.4, 15, 15), "w"), el((2, 7.6, 14.6), (14, 8.4, 15), "w"),
           el((-2, -3, 13), (3, 17, 14.4), "c"), el((13, -3, 13), (18, 17, 14.4), "c"), el((-3, 17, 12.5), (19, 18, 14), "b")], ao=False)
    piece("house_pendant", "Ceiling Lamp", {"s": "house_shade", "b": "house_brass"},
          [el((7.5, 11, 7.5), (8.5, 16, 8.5), "b"), el((5, 10, 5), (11, 11, 11), "s"), el((3, 7, 3), (13, 10, 13), "s"),
           el((2.8, 6.4, 2.8), (13.2, 7, 13.2), "b")], ao=False)
    piece("house_floor_lamp", "Standard Lamp", {"s": "house_shade", "b": "house_brass"},
          [el((5, 0, 5), (11, 1, 11), "b"), el((7.4, 1, 7.4), (8.6, 18, 8.6), "b"), el((4, 16, 4), (12, 22, 12), "s"),
           el((3.6, 16, 3.6), (12.4, 17, 12.4), "b")], ao=False)
    piece("house_clock", "Grandfather Clock", {"w": "house_walnut", "c": "house_clock_case", "f": "house_clock_face", "b": "house_brass"},
          [el((2, 0, 7), (14, 3, 16), "w"), el((3, 3, 8), (13, 18, 16), "w", north=("c", full)),
           el((2, 18, 7), (14, 28, 16), "w", north=("f", full)), el((1.5, 28, 6.5), (14.5, 30, 16), "w"), el((7, 30, 10), (9, 32, 12), "b")])
    piece("house_rug", "Rug", {"r": "house_rug"}, [el((0, 0, 0), (16, 0.6, 16), "r", up=("r", full))], ao=False)

    # The family's portraits: three faces (which one a portrait shows depends on where it hangs), each with its eyes shut, half open, open.
    for face in range(len(FACES)):
        for eyes in range(3):
            name = f"house_portrait_{face}_{eyes}"
            a.texture(name, portrait(face, eyes)(rng("house_portrait")), paint, tiles=False)
            a.models[name] = model({"p": name, "w": "house_brass"},
                                   whole([el((-3, -3, 15), (19, 19, 16), "w", north=("p", full))]), ao=False)
    variants = {}
    for key, value in horizontal_blockstate("house_portrait")["variants"].items():
        for eyes in range(3):
            variants[f"eyes={eyes},{key}"] = [{**value, "model": f"{NS}:block/house_portrait_{face}_{eyes}"} for face in range(len(FACES))]
    a.block("house_portrait", "Family Portrait", {"variants": variants}, {"parent": f"{NS}:block/house_portrait_0_0"})
