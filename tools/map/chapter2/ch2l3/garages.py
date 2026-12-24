"""
Chapter 2, Level 3's garages (F7.5, the tesseract): a chain of seven parking halls, each the one Chapter 1's Level 1 is made of, clean and tidy.

The halls come from Chapter 1's own generator (tools/map/chapter1/garage/build.py, `build()`), run here with its worn-out settings turned
off (no wear, stains, clutter, oddities, dead lights, dark stretches or hanging cables, no signs: the world's pack paints sign tiles with Level 1's
words). The blocks are the stand-ins and props Level 1 uses, so in the same world they look the same: the pack re-skins them. Nothing of Chapter 1's
code enters the mod: this module only reads the tool.

Layout (plan coordinates, floor at y 0, the hall's own floor block at y -1): a zig-zag, as Chapter 1's Level 1 (tools/map/chapter1/garage/level.py):
hall 1 runs east along z = Z0 .. Z0 + WIDTH - 1, a corridor on its south wall near the east end leads down to hall 2, which runs west, a corridor near its
west end leads to hall 3, which runs east again, and so on (odd halls run east, even ones west). Each hall is built in its own frame (the generator's) and
copied in at `origin(k)`, its corridor mouths put where the generator wants them (`entry_x`, `exit_x`: the end of the hall the flow comes from and goes to);
the next hall's x is chosen so the corridor is straight. Hall k's air is a space `garage_k` (zone `zone_garage_k`), the corridor to hall k + 1 a space
`corridor_k` (zone `zone_corridor_k`, lit by fixtures of its own). The last hall holds the hole: a 2 x 2 shaft in the aisle, down to a white pit (space `hole_pit`).

F7.5b, the distortion: from the third hall on, things of the later levels stand where they do not belong, and each hall keeps what the ones before it
had (the flickering lights, from hall 2, are `level.json`'s `lights`, not blocks):
- bookshelves of Chapter 1's Level 3, loose and out of place (a run of three high, some across the aisle's lanes, some against the pillars, with a few
  fallen books), halls 3 to 7;
- dartboards of Chapter 1's Level 4 (the whole 3 x 3 board on a wall, with its tray, empty, on a nightstand beside it: decoration, nothing to throw), halls 4 to 7.
Both are placed from a seeded generator, so the map is the same every run; a spot is used only if every cell it needs is free air.

F7.5c and F7.5d, what happens in the later halls (the code is `platform.Ch2L3Garages`; this module gives it its places, `level.json`'s `garages` names them):
- hall 5: the anchor `garage_5_hunters` at the far end of the aisle, where three small black hunters appear and run at the player;
- hall 6: the anchor `garage_6_scientist` at the far end, where the scientist stands with his back turned until the lights go out;
- hall 7: a window in the middle of its south wall (WINDOW_W x WINDOW_H, glass) and, behind it, a sealed cell (space `guard_cell`, zone `zone_garage_7`: it is the hall's)
  where the broken Observant Guard stands (the anchor `garage_7_guard`, island `guard_cell`: it is not reachable on foot).

What this module gives the level (called by level.py):
- `spaces()`: the spaces to add before the air and the shell are worked out;
- `apply(lv)`: the halls' blocks (what Level 1's generator placed), the fixtures (`lv.lights`), the distortion, the anchors and the hole.
"""

import functools
import sys
import types
import random
from pathlib import Path

HERE = Path(__file__).resolve().parent
MAP = HERE.parents[1]
for sub in ("common", "chapter1"):
    path = str(MAP / sub)
    if path not in sys.path:
        sys.path.append(path)

import map_generator as MG  # noqa: E402
from garage import build as GB  # noqa: E402
from garage import mod_blocks as MB  # noqa: E402
from garage.glyphs import Glyphs  # noqa: E402

HALLS = 7
X0 = 200                        # plan x of the first hall's west wall plane
Z0 = 10                         # plan z of the first hall's north wall
WIDTH = 20
LENGTHS = [44, 48, 40, 52, 44, 48, 44]      # as Level 1's halls, 7 of them
CORRIDORS = [10, 14, 12, 10, 12, 10]        # cells between a hall's south wall and the next one's north wall (Level 1's connectors, no ramp)
DOOR_WIDTH = 4                  # the corridors' width, and the doorways', in cells (Level 1's)
HEIGHT = 4                      # air cells from the floor up
PIT_DEPTH = 14                  # the shaft under the hole: the pit's floor is this far under the hall's
WINDOW_X = 21                   # F7.5d: local x of the window's first column in the last hall's south wall (the hole is at 22 and 23, in front of it)
WINDOW_W = 3                    # the window's width in cells
WINDOW_Y = (1, 2)               # and the heights it covers
CELL_DEPTH = 6                  # the guard's cell behind it: air cells from the wall outward
CELL_MARGIN = 2                 # and the air cells it has either side of the window
CLEAN = dict(WEAR=0.0, DEAD_LIGHT_SHARE=0.0, GAP_SHARE=0.0, DARK_ZONES=0, ODDITIES=0, HANGING_CABLES=0, CARTS=0, CONES=0,
             CLUTTER_DENSITY=0.0, DECALS=False, SIGNS=False, WIDTH=WIDTH, CEILING_HEIGHT=HEIGHT)


# F7.5b: how many bookshelf runs and dartboards each hall holds (index = hall - 1). Placeholders to tune in the test.
SHELF_RUNS = [0, 0, 4, 5, 5, 6, 5]
BOARDS = [0, 0, 0, 3, 4, 4, 5]
SHELF_HEIGHT = 3                # blocks high (the air is HEIGHT = 4 high)
FACING = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}


def east(k):
    """Odd halls run east (their way in is at the west end), even ones west."""
    return k % 2 == 1


@functools.lru_cache(maxsize=None)
def hall_params(k):
    base = {n: getattr(MG, n) for n in dir(MG) if n.isupper()}
    blocks = {**base["STAND_INS"], **base["BLOCKS"], **base["MOD_BLOCKS"]}
    base.update(CLEAN, STAND_INS=blocks, LENGTH=LENGTHS[k - 1], SEED=1000 + k)
    return types.SimpleNamespace(**base)


@functools.lru_cache(maxsize=None)
def _garage(k):
    return GB.Garage(hall_params(k))


def aisle(k):
    """(first z, last z) of the aisle, local to the hall, and its centre."""
    g = _garage(k)
    return g.aisle_z0, g.aisle_z1, g.center_z


def entry_x(k):
    """Local x of the first of the DOOR_WIDTH cells of hall k's doorway on its north wall (k > 1): at the end the flow comes from, as Level 1's."""
    g = _garage(k)
    return (g.pillar_xs[0] if east(k) else g.pillar_xs[-2]) + 2


def exit_x(k):
    """Local x of the first of the DOOR_WIDTH cells of hall k's doorway on its south wall (k < HALLS): at the end the flow goes to."""
    g = _garage(k)
    return (g.pillar_xs[-2] if east(k) else g.pillar_xs[0]) + 2


@functools.lru_cache(maxsize=None)
def origin(k):
    """(x, z) in the plan of hall k's west and north wall planes: each hall hangs south of the one before, the corridor between them straight."""
    if k == 1:
        return X0, Z0
    hx, hz = origin(k - 1)
    return hx + exit_x(k - 1) - entry_x(k), hz + WIDTH + CORRIDORS[k - 2]


def spaces():
    out = []
    for k in range(1, HALLS + 1):
        hx, hz = origin(k)
        length = LENGTHS[k - 1]
        out.append({"id": f"garage_{k}", "box": [hx + 1, hz + 1, hx + length - 1, hz + WIDTH - 1], "height": HEIGHT, "style": "garage",
                    "zone": f"zone_garage_{k}", "nolight": True})
        if k < HALLS:
            # From hall k's south wall row (the doorway) to hall k + 1's north wall row (its doorway).
            x = hx + exit_x(k)
            out.append({"id": f"corridor_{k}", "box": [x, hz + WIDTH - 1, x + DOOR_WIDTH, origin(k + 1)[1] + 1], "height": HEIGHT, "style": "garage",
                        "zone": f"zone_corridor_{k}", "nolight": True})
    hx, hz = origin(HALLS)
    out.append({"id": "guard_cell", "box": [hx + WINDOW_X - CELL_MARGIN, hz + WIDTH, hx + WINDOW_X + WINDOW_W + CELL_MARGIN, hz + WIDTH + CELL_DEPTH],
                "height": HEIGHT, "style": "garage", "zone": f"zone_garage_{HALLS}", "nolight": True})
    cells = hole_cells()
    z0, z1, x0 = cells[0][1], cells[-1][1], cells[0][0]
    out.append({"id": "hole_pit", "box": [x0, z0, x0 + 2, z1 + 1], "floor": -PIT_DEPTH, "height": PIT_DEPTH, "style": "white", "nolight": True,
                "zone": "zone_hole"})
    return out


def hole_cells():
    """The 2 x 2 cells of the hole (plan x, z) in the last hall's aisle, mid-way along it."""
    k = HALLS
    hx, hz = origin(k)
    _, _, centre = aisle(k)
    x = hx + LENGTHS[k - 1] // 2
    z = hz + centre - 1
    return [(x, z), (x, z + 1), (x + 1, z), (x + 1, z + 1)]


@functools.lru_cache(maxsize=None)
def build_hall(k):
    """Level 1's generator for hall k: blocks by local cell. Doorways on the north wall (from the hall before) and the south (to the one after)."""
    p = hall_params(k)
    openings = []
    if k > 1:
        a = entry_x(k)
        openings.append({"side": "north", "a": a, "b": a + DOOR_WIDTH - 1, "height": HEIGHT})
    if k < HALLS:
        a = exit_x(k)
        openings.append({"side": "south", "a": a, "b": a + DOOR_WIDTH - 1, "height": HEIGHT})
    world, garage, report, lights = GB.build(p, "mod", Glyphs(p.STAND_INS["glyph"]), openings=openings)
    MB.finish(world, p, random.Random(f"{p.SEED}-mod-blocks"))
    return world.blocks


@functools.lru_cache(maxsize=None)
def _pillars(k):
    """Local (x, z) of hall k's pillars (the cells of black glazed terracotta at standing level)."""
    return sorted({(lx, lz) for (lx, ly, lz), state in build_hall(k).items() if ly == 1 and state.startswith("minecraft:black_glazed_terracotta")})


@functools.lru_cache(maxsize=None)
def _mouths(k):
    """Local (x, z) cells in front of hall k's doorways (the driveway and the aisle lane next to it): nothing of the distortion stands there."""
    a, b, _ = aisle(k)
    out = set()
    if k > 1:
        x = entry_x(k)
        out |= {(lx, lz) for lx in range(x - 1, x + DOOR_WIDTH + 1) for lz in range(1, a + 2)}
    if k < HALLS:
        x = exit_x(k)
        out |= {(lx, lz) for lx in range(x - 1, x + DOOR_WIDTH + 1) for lz in range(b - 1, WIDTH - 1)}
    if k == HALLS:
        # In front of the window: nothing stands between the player and what is behind the glass.
        out |= {(lx, lz) for lx in range(WINDOW_X - 2, WINDOW_X + WINDOW_W + 2) for lz in range(WIDTH - 5, WIDTH - 1)}
    return out


def _free(lv, cells):
    return all(c in lv.air and c not in lv.blocks for c in cells)


def _bookshelves(lv, k, rng):
    """Hall k's loose bookshelves: runs of 2 or 3 blocks, SHELF_HEIGHT high, across the aisle's lanes or against the pillars, some books fallen beside."""
    x0, z0 = origin(k)
    length = LENGTHS[k - 1]
    a, b, _ = aisle(k)
    mouths = _mouths(k)
    candidates = []
    for _ in range(80):
        n = rng.choice((2, 3))
        if rng.random() < 0.45:
            # Along the aisle, in its second or second-to-last lane, so the middle stays open.
            lane = rng.choice((a + 1, b - 1))
            lx = rng.randrange(7, length - 7 - n)
            candidates.append(([(lx + i, lane) for i in range(n)], rng.choice(("north", "south"))))
        else:
            # Against a pillar: a run along z beside it, in its bay.
            px, pz = rng.choice(_pillars(k))
            rows = range(pz - n + 1, pz + 1) if pz < a else range(pz, pz + n)
            candidates.append(([(px + rng.choice((-1, 1)), z) for z in rows], rng.choice(("east", "west"))))
    placed = 0
    taken = set()
    for cells, facing in candidates:
        if placed >= SHELF_RUNS[k - 1]:
            break
        if any(c in mouths for c in cells):
            continue
        world = [(x0 + lx, y, z0 + lz) for lx, lz in cells for y in range(SHELF_HEIGHT)]
        near = {(x + dx, y, z + dz) for x, y, z in world for dx in (-1, 0, 1) for dz in (-1, 0, 1)}
        if near & taken or not _free(lv, world):
            continue
        for x, y, z in world:
            lv.blocks[(x, y, z)] = f"every_tunnel:bookshelf[down={str(y > 0).lower()},facing={facing},up={str(y < SHELF_HEIGHT - 1).lower()}]"
        taken |= set(world)
        placed += 1
        # A book or two fallen on the floor beside the run.
        for _ in range(rng.choice((1, 2))):
            lx, lz = rng.choice(cells)
            dx, dz = rng.choice(list(FACING.values()))
            if (lx + 2 * dx, lz + 2 * dz) in mouths:
                continue
            c = (x0 + lx + 2 * dx, 0, z0 + lz + 2 * dz)
            lv.put(c, f"every_tunnel:fallen_books[facing={rng.choice(list(FACING))}]")


def _boards(lv, k, rng):
    """Hall k's dartboards: a 3 x 3 board on a wall (long or end), its rows at 1 to 3 above the floor, and beside it a nightstand with the tray, empty."""
    x0, z0 = origin(k)
    length = LENGTHS[k - 1]
    a, b, _ = aisle(k)
    mouths = _mouths(k)
    spots = []
    for lx in range(4, length - 6):
        spots.append(((lx, 1), "south", (1, 0)))                 # north wall, right-hand = east
        spots.append(((lx, WIDTH - 2), "north", (-1, 0)))        # south wall, right-hand = west
    for lz in list(range(2, a - 2)) + list(range(b + 3, WIDTH - 4)):
        spots.append(((1, lz), "east", (0, -1)))                 # west end wall (the hall's own), right-hand = north
        spots.append(((length - 2, lz), "west", (0, 1)))          # east end wall, right-hand = south
    rng.shuffle(spots)
    placed = 0
    for (cx, cz), facing, (rx, rz) in spots:
        if placed >= BOARDS[k - 1]:
            break
        # Left-most column first, so the right-hand direction (rx, rz) runs along the columns; the board's centre is (cx, cz).
        cols = [(cx + (c - 1) * rx, cz + (c - 1) * rz) for c in range(3)]
        tx, tz = cols[2][0] + 2 * rx, cols[2][1] + 2 * rz            # the tray: on a nightstand in the next cell along the wall, past the right-hand column
        if any(c in mouths for c in cols + [(tx, tz)]):
            continue
        cells = [(x0 + x, y, z0 + z) for x, z in cols for y in (1, 2, 3)]
        # The wall a board hangs on is the cells' back; make sure every cell is free and the board is not next to another one.
        if not _free(lv, cells) or any(abs(cells[0][0] - o[0]) + abs(cells[0][2] - o[2]) < 8 for o in getattr(lv, "boards", [])):
            continue
        stand = (x0 + tx, 0, z0 + tz)
        tray = (x0 + tx, 1, z0 + tz)
        if not _free(lv, [stand, tray]):
            continue
        for col in range(3):
            for row in range(3):
                x, z = cols[col]
                lv.blocks[(x0 + x, row + 1, z0 + z)] = f"every_tunnel:dartboard[col={col},facing={facing},hint=0,row={row}]"
        lv.blocks[stand] = f"every_tunnel:nightstand[facing={facing}]"
        lv.blocks[tray] = f"every_tunnel:dart_tray[facing={facing},has=false]"
        lv.boards = getattr(lv, "boards", []) + [cells[0]]
        placed += 1


def distort(lv, k):
    """Hall k's share of the distortion: the bookshelves from hall 3, the dartboards from hall 4."""
    if SHELF_RUNS[k - 1]:
        _bookshelves(lv, k, random.Random(f"{2000 + k}-shelves"))
    if BOARDS[k - 1]:
        _boards(lv, k, random.Random(f"{2000 + k}-boards"))


def _corridor_lights(lv, k):
    """Corridor k's fixtures: two lamps across it every five cells from the third, hanging in the top air cell as the halls' do."""
    hx, hz = origin(k)
    x = hx + exit_x(k)
    z_first, z_last = hz + WIDTH, origin(k + 1)[1] - 1
    for i, z in enumerate(range(z_first, z_last + 1)):
        if i % 5 == 2:
            for dx in (1, 2):
                c = (x + dx, HEIGHT - 1, z)
                lv.blocks[c] = MG.MOD_LIGHT % ("on", "true")
                lv.lights.append(list(c))


def _window(lv):
    """The last hall's window: glass in its south wall, WINDOW_W wide and WINDOW_Y high, and one lamp in the cell behind it (the zone's, so it flickers with the hall)."""
    hx, hz = origin(HALLS)
    for x in range(hx + WINDOW_X, hx + WINDOW_X + WINDOW_W):
        for y in range(WINDOW_Y[0], WINDOW_Y[1] + 1):
            c = (x, y, hz + WIDTH - 1)
            if c in lv.shell:
                lv.raw[c] = "minecraft:glass"
            else:
                lv.problems.append(f"garages: the window's cell {c} is not in the wall")
    lamp = (hx + WINDOW_X + WINDOW_W // 2, HEIGHT - 1, hz + WIDTH + CELL_DEPTH // 2)
    if lamp in lv.air:
        lv.blocks[lamp] = MG.MOD_LIGHT % ("on", "true")
        lv.lights.append(list(lamp))
    else:
        lv.problems.append(f"garages: the cell's lamp {lamp} is not in the cell")


def _places(lv):
    """The anchors the later halls' events use (F7.5c, F7.5d): where the hunters, the scientist and the guard stand."""
    _, _, centre = aisle(5)
    hx, hz = origin(5)
    lv.anchor("garage_5_hunters", "zone_garage_5", [hx + LENGTHS[4] - 5.5, 0, hz + centre + 0.5], 90, "spawn", island="garages",
              _doc="Garage 5: where the three hunters appear (the far end from the way in), facing the way they will run")
    hx, hz = origin(6)
    lv.anchor("garage_6_scientist", "zone_garage_6", [hx + 4.5, 0, hz + centre + 0.5], 90, "spawn", island="garages",
              _doc="Garage 6: where the scientist stands (the far end from the way in), his back to the player")
    hx, hz = origin(HALLS)
    lv.anchor("garage_7_guard", f"zone_garage_{HALLS}", [hx + WINDOW_X + WINDOW_W / 2, 0, hz + WIDTH + 1.5], 180, "spawn", island="guard_cell",
              _doc="Garage 7: where the broken Guard stands, behind the window, facing it")


def apply(lv):
    """Put the halls' blocks into the level: into `lv.blocks` where a cell is air (pillars, props, fixtures), into `lv.raw` where it is the shell."""
    lv.raw = getattr(lv, "raw", {})
    lv.lights = getattr(lv, "lights", [])
    hole = set(hole_cells())
    for k in range(1, HALLS + 1):
        hx, hz = origin(k)
        for (lx, ly, lz), state in build_hall(k).items():
            c = (hx + lx, ly - 1, hz + lz)
            if (c[0], c[2]) in hole and c[1] == -1:
                continue                     # the hole: no floor there
            if c in lv.air:
                lv.blocks[c] = state
                if state.startswith("every_tunnel:fluorescent_light"):
                    lv.lights.append(list(c))
            elif c in lv.shell:
                lv.raw[c] = state
    for k in range(1, HALLS):
        _corridor_lights(lv, k)
    for k in range(1, HALLS + 1):
        distort(lv, k)
    _window(lv)
    for k in range(1, HALLS + 1):
        hx, hz = origin(k)
        _, _, centre = aisle(k)
        if k == 1:
            # The white door's teleport lands at the west end, facing along the hall.
            pos, yaw = [hx + 3.5, 0, hz + centre + 0.5], 270
        else:
            # Just inside the doorway the corridor ends in, facing south, into the hall.
            pos, yaw = [hx + entry_x(k) + DOOR_WIDTH / 2, 0, hz + 2.5], 0
        lv.anchor(f"garage_{k}_in", f"zone_garage_{k}", pos, yaw, "teleport", island="garages", _doc=f"Garage {k}: where the way into it ends")
    _places(lv)
    hx, hz = hole_cells()[0]
    lv.anchor("tp_hole", "zone_hole", [hx + 1.0, -3, hz + 1.0], 270, "pit", _doc="The fall: the white takes the player here, in the pit under the hole")
