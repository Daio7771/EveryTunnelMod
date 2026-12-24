"""
Chapter 2, Level 3's decoration (F1): what the rooms hold besides their shell. Hand-placed pieces by room (the reception, the offices, the Theater,
the Pillars room, the Big Door, the ventilation) and the rules that go everywhere (hanging lamps, copper pipes along the ceiling), plus the
places the later phases need: the CRT screens, the hunters' posts and the three openings the red walls close, all as anchors. F2 adds each
office's prop (the object to pick up) in the middle of its desk (the prop block carries the desk's slab), with the anchor `prop_<office>` that marks its block.
F3 adds, on each pillar of the Pillars room, a chalk frame with the drawing of its object and the anchor `pillar_slot_<n>` (kind `slot`) of the cell on its top where the placed object stands.
F8 adds the chase corridor's obstacles (what the player jumps over or goes round, and the anchors `chase_jump_<n>` the jump prompt is shown at);
F7.5 adds the white area's two doors (the White Room's and the last room's: a leaf of white wool in a gate each, opened by the player's hand); the garages
themselves are garages.py's.

Everything is a block of layout.json's `blocks` (or a vanilla one named here); nothing but the Big Door's gates does anything in F1.
"""

import json
import math
from pathlib import Path

import maze as M
from level import DIRS, cell_hash, yaw_towards

LANG = "every_tunnel.ch2.l3."
DOOR_FRAME = "every_tunnel:lift_cab"          # F7.5, F9: the steel frame round each white door (the cab's lining)


def apply(lv):
    reception(lv)
    offices(lv)
    theater(lv)
    pillars(lv)
    big_door(lv)
    ventilation(lv)
    white_doors(lv)
    horizon(lv)
    past(lv)
    library(lv)
    library_gate(lv)
    chase(lv)
    lift_door(lv)
    cab(lv)
    crts(lv)
    maze_marks(lv)
    hides(lv)
    maze_life(lv)
    lamps_and_pipes(lv)


def reception(lv):
    b = lv.block_of
    # Archive shelves along the north wall either side of the corridor, a counter each side of the way in, a runner from the lift to the corridor.
    for x0, x1 in ((21, 29), (35, 38), (39, 43)):  # the gap at x = 38 is the CRT's
        lv.fill(x0, 0, 161, x1, 3, 162, b("shelf"))
    for x0, x1 in ((22, 28), (36, 42)):
        lv.fill(x0, 0, 166, x1, 1, 168, b("desk"))
        lv.fill(x0, 1, 166, x1, 2, 168, b("desk_top"))
    lv.fill(30, 0, 161, 33, 1, 177, b("rug"))
    # The lift: its doors burst open, only the jambs and twisted bars left.
    for x in (29, 34):
        lv.fill(x, 0, 177, x + 1, 4, 178, "minecraft:iron_bars")


def offices(lv):
    b = lv.block_of
    for o in lv.layout["offices"]:
        s = lv.spaces[f"office_{o['id']}"]
        x0, z0, x1, z1 = s["box"]
        east = o["door"] == "east"
        back = x0 if east else x1 - 1
        d = 1 if east else -1
        zc = (z0 + z1) // 2
        lv.fill(back, 0, z0, back + 1, 3, z1, b("shelf"))
        for k in (1, 2, 3):
            for z in (z0, z1 - 1):
                lv.fill(back + d * k, 0, z, back + d * k + 1, 3, z + 1, b("shelf"))
        lv.fill(back + d * 4, 0, zc - 1, back + d * 4 + 1, 1, zc + 2, b("desk"))
        # F2: the office's object stands where the desk's middle slab would be: the prop block carries the slab in its model, so the desk stays whole
        # and the object sits on it. The prop faces the way in; its anchor marks the block (it is not a place to stand: checks.py reads it apart) and
        # `object_<office>` is where to stand.
        px = back + d * 4
        kind = "loot" if o["id"].startswith("loot_") else o["id"]
        if not lv.put((px, 1, zc), b("archive_prop", facing="east" if east else "west", kind=kind)):
            lv.problems.append(f"prop_{o['id']}: the cell {(px, 1, zc)} is not free for the prop")
        lv.anchor(f"prop_{o['id']}", f"zone_{o['id']}", (px + 0.5, 1, zc + 0.5), yaw_towards(-d, 0), "prop", object=o["object"])
        lv.fill(back + d * 4, 1, zc - 1, back + d * 4 + 1, 2, zc + 2, b("desk_top"))
        lv.anchor(f"object_{o['id']}", f"zone_{o['id']}", (back + d * 5 + 0.5, 0, zc + 0.5), yaw_towards(-d, 0), "object", object=o["object"])


def theater(lv):
    b = lv.block_of
    # (Stairs face towards their high side.) A stage along the north wall with a screen, curtains and steps; tiers of seats rising to the south, an aisle of steps up them; the
    # projector booth over the back. F10B: the theatre's own blocks (generate.py, theater_*): worn stage boards, burgundy carpet on the tiers, velvet curtains and seats, a
    # yellowed screen, the booth's dark wood. The aisle steps and the stage's steps stay vanilla stairs; the booth's window stays a glass pane.
    lv.fill(20, 0, 77, 44, 1, 81, "every_tunnel:theater_stage")
    lv.fill(30, 0, 81, 33, 1, 82, "minecraft:spruce_stairs[facing=north,half=bottom]")
    lv.fill(26, 2, 77, 38, 7, 78, "every_tunnel:theater_screen", True)     # the screen first: `put` keeps what is already placed, so the frame goes round it
    lv.fill(25, 1, 77, 39, 8, 78, "every_tunnel:theater_stage")
    lv.fill(20, 1, 77, 25, 7, 78, "every_tunnel:theater_curtain")
    lv.fill(39, 1, 77, 44, 7, 78, "every_tunnel:theater_curtain")
    for r in range(6):
        z0 = 86 + 2 * r
        if r:
            lv.fill(21, 0, z0, 43, r, z0 + 2, "every_tunnel:theater_carpet")
            lv.fill(30, r - 1, z0, 33, r, z0 + 1, "minecraft:spruce_stairs[facing=south,half=bottom]", True)
        for x in list(range(21, 30)) + list(range(33, 43)):
            lv.put((x, r, z0 + 1), "every_tunnel:theater_seat[facing=south,half=bottom]")
    lv.fill(21, 0, 98, 43, 5, 104, "every_tunnel:theater_booth")
    lv.fill(29, 5, 101, 35, 7, 104, "every_tunnel:theater_booth")
    lv.fill(30, 6, 101, 34, 7, 102, "minecraft:glass_pane[east=true,west=true]", True)
    # F5.5: the wrench lies on the stage, beside the CRT. It is the base game's loot block; the game keeps it by the level's counters (`wrench_taken`).
    if not lv.put((24, 1, 80), "every_tunnel:loot_wrench"):
        lv.problems.append("wrench: the cell (24, 1, 80) is not free for the wrench")
    lv.anchor("wrench", "zone_theater", (24.5, 1, 80.5), 0, "wrench")


def pillars(lv):
    b = lv.block_of
    lv.fill(29, 0, 52, 32, 1, 72, b("rug"))
    for x, z in ((22, 53), (41, 53), (22, 70), (41, 70)):
        lv.fill(x, 0, z, x + 1, 8, z + 1, "minecraft:stripped_dark_oak_wood")
    n = 0
    for side, x0 in (("west", 23), ("east", 36)):
        for z0 in (55, 60, 65):
            n += 1
            obj = lv.layout["pillars"][n - 1]
            lv.fill(x0, 0, z0, x0 + 2, 1, z0 + 2, b("desk"))
            lv.fill(x0, 1, z0, x0 + 2, 2, z0 + 2, b("desk_top"))
            # F3: the chalk frame on the pillar's aisle face (beside the plaque) shows the pillar's object, and the slot is the top cell nearest the aisle,
            # where the game stands the object once it is placed (the slab there is replaced by the prop, as on the desks).
            if side == "west":
                lv.text((x0 + 2, 0, z0), "every_tunnel:wall_text[facing=east]", f"{LANG}pillar_{n}", "plaque")
                lv.anchor(f"pillar_{n}", "zone_pillars", (27.5, 0, z0 + 1.0), 90, "pillar")
                frame, face, slot, yaw = (x0 + 2, 0, z0 + 1), "east", (x0 + 1, 1, z0 + 1), 90
            else:
                lv.text((x0 - 1, 0, z0), "every_tunnel:wall_text[facing=west]", f"{LANG}pillar_{n}", "plaque")
                lv.anchor(f"pillar_{n}", "zone_pillars", (34.5, 0, z0 + 1.0), 270, "pillar")
                frame, face, slot, yaw = (x0 - 1, 0, z0 + 1), "west", (x0, 1, z0 + 1), 270
            if not lv.put(frame, b("chalk_frame", facing=face, kind=obj)):
                lv.problems.append(f"pillar {n}: the cell {frame} is not free for the chalk frame")
            lv.anchor(f"pillar_slot_{n}", "zone_pillars", (slot[0] + 0.5, slot[1], slot[2] + 0.5), yaw, "slot", object=obj)


def big_door(lv):
    b = lv.block_of
    # The Big Door in the Pillars room's north wall: a brass frame and two wooden leaves with a brass seam, 3 x 3, shut. The gates open it.
    for x in (28, 32):
        lv.fill(x, 0, 51, x + 1, 4, 52, b("brass"), True)
    lv.fill(29, 3, 51, 32, 4, 52, b("brass"), True)
    cells = lambda xs: [[x, y, 51] for x in xs for y in range(3)]
    lv.gates["big_door"] = (cells((29, 31)), {"shut": "every_tunnel:big_door_leaf", "open": "minecraft:air"}, "shut")
    lv.gates["big_door_seam"] = (cells((30,)), {"shut": b("brass"), "open": "minecraft:air"}, "shut")


EXIT_FRAME = "every_tunnel:lift_cab"         # the metal frame round the EXIT door (F9: the cab's lining)
# The mod's own push-bar emergency door, the one Chapter 1's garage exits use (hands cannot open it; it never opens): facing east, away from the duct, so its leaf lies
# flush with the duct's end wall and the push bar and the running man look down the duct; and the lit green EXIT sign over it, mounted on the end wall, looking west.
EXIT_DOOR = "every_tunnel:emergency_door[facing=east,half={half},hinge=left,open=false,powered=false]"
EXIT_SIGN = "every_tunnel:exit_sign[facing=west]"
EXIT_FLOOR = "minecraft:polished_andesite"  # the vent style's floor block, what the breaking floor is while it holds
PEEL_PATCHES = 6                            # ArchiveExit.PEEL_PATCHES: the patches of the duct's walls that turn white as the floor cracks
PEEL_WHITE = "every_tunnel:white_void"      # what a peeled patch is: the white area's own block


def ventilation(lv):
    """F9a, the duct's end: a real EXIT door in the east wall (x 92): the mod's push-bar emergency door (two blocks high, one wide, in the middle of the 3-wide wall; it never
    opens) in a frame of metal (the cells beside it and the lintel over it) and the lit green EXIT sign over it, in the duct's last column. And the floor over the last seven
    blocks of the duct, a gate (`exit_floor`) built shut: it breaks when the player nears the door, over the white pit (`exit_pit`), and the fall is the way to the White Room
    (platform `Ch2L3Exit`). The door's frame is a placeholder look, F9 textures it."""
    wall = 92
    for z in (3, 4, 5):
        for y in (0, 1, 2):
            c = (wall, y, z)
            if c not in lv.shell:
                lv.problems.append(f"exit door: the cell {c} is not shell")
            elif z == 4 and y < 2:
                lv.raw[c] = EXIT_DOOR.format(half="lower" if y == 0 else "upper")
            else:
                lv.raw[c] = EXIT_FRAME
    if not lv.put((wall - 1, 2, 4), EXIT_SIGN):
        lv.problems.append(f"exit door: the cell {(wall - 1, 2, 4)} is not free air for the EXIT sign")
    cells = [[x, -1, z] for x in range(85, 92) for z in (3, 4, 5)]
    lv.gates["exit_floor"] = (cells, {"shut": EXIT_FLOOR, "open": "minecraft:air"}, "shut")
    lv.floor_gate.update(tuple(c) for c in cells)
    # The white climbs the walls as the floor cracks: PEEL_PATCHES patches of the side walls' foot (the dado rows), two columns each, going back from the door, a gate
    # each (`exit_peel_<n>`, built shut as the wall's own block): the game opens them in turn as the crack goes on (ArchiveExit.peeled) and shuts them with the floor.
    # Where the pit's own white already shows (the first row, over the pit) there is nothing to peel.
    dado = lv.styles["vent"]["dado"]
    for n in range(1, PEEL_PATCHES + 1):
        patch = [[x, y, z] for x in range(wall - 2 * n, wall - 2 * n + 2) for z in (2, 6) for y in (0, 1) if lv.shell.get((x, y, z)) == ("dado", "vent")]
        if not patch:
            lv.problems.append(f"exit peel {n}: no wall cell of the duct's dado to turn white")
        lv.gates[f"exit_peel_{n}"] = (patch, {"shut": dado, "open": PEEL_WHITE}, "shut")


def white_doors(lv):
    """F7.5, the two doors of the white area, 2 wide and 3 high: a leaf of white wool in a gate each, shut as built (the player opens it with a click, F7.5 Kotlin),
    the one that leaves the White Room (`white_door_start`) and the one at the end of the last room (`white_door_final`). The room's wall is lit and shows no
    edges, so a door in it was a patch like any other: each leaf has a frame of light gray wool, one block wide, round it (a placeholder look, F9 textures it)."""
    for gate, x, zs in (("white_door_start", 112, (21, 22)), ("white_door_final", 112, (89, 90))):
        lv.gates[gate] = ([[x, y, z] for y in range(3) for z in zs], {"shut": "every_tunnel:white_door", "open": "minecraft:air"}, "shut")
        frame = [(x, y, z) for y in range(4) for z in range(zs[0] - 1, zs[-1] + 2) if y == 3 or z in (zs[0] - 1, zs[-1] + 1)]
        for c in frame:
            if c in lv.shell:
                lv.raw[c] = DOOR_FRAME
            else:
                lv.problems.append(f"{gate}: the frame's cell {c} is not shell")


HORIZON_WINDOW = "minecraft:barrier"        # invisible and solid: the White Room's west wall is open to the eye and shut to the feet
HORIZON_WALL_X = 99                         # the wall the White Room and the hall share (the room's west wall)
HORIZON_FAR_X = 69                          # the hall's far (west) wall, what the window looks at
HORIZON_Z0, HORIZON_Z1 = 14, 29             # the hall's z range
HORIZON_Y0, HORIZON_ROWS = 0, 8             # the far wall's lowest row and its height: the whole wall, y 0..7 of the hall's 8
HORIZON_FAR = "minecraft:black_concrete"    # the far wall: a plain dark background with nothing on it (the black hole's picture was removed after the first playtest); placeholder, any block does
WINDOW_Z = range(17, 27)                    # the window: 10 wide in the White Room's 12 (z 16..27), full height of the room


def horizon(lv):
    """The White Room's window (F9B): the west wall has a window, ten blocks wide and as high as the room, of invisible barrier blocks (a view to look at, not to
    cross), and past it the Horizon hall, a white hall nobody enters (`horizon_hall`, in layout.json) 30 blocks deep. Its far wall is plain black, HORIZON_FAR, with
    nothing on it: the black hole picture that hung there (F9B) was removed after the first playtest."""
    for z in WINDOW_Z:
        for y in range(5):
            c = (HORIZON_WALL_X, y, z)
            if c in lv.shell:
                lv.raw[c] = HORIZON_WINDOW
            else:
                lv.problems.append(f"horizon: the window's cell {c} is not shell")
    for z in range(HORIZON_Z0, HORIZON_Z1 + 1):
        for row in range(HORIZON_ROWS):
            c = (HORIZON_FAR_X, HORIZON_Y0 + row, z)
            if c in lv.shell:
                lv.raw[c] = HORIZON_FAR
            else:
                lv.problems.append(f"horizon: the far wall's cell {c} is not shell")


# F12A, the Past hall and the lab behind its cut wall. The lab is the prologue's room as tools/prologue/chapter2/room.py plans it (one source: the same plan file the
# prologue builds from), put with its corner (cell 0, 0, 0 of the room) at PAST_CORNER; the hall lies south of it (`past_hall`, `past_lab` in layout.json) and the lab's
# south wall is cut from x PAST_CUT_X0 to its end: invisible barrier there, the wall's edge torn into white void westwards of it. Placeholders: the cut's width and its tear.
PAST_ROOM = Path(__file__).resolve().parents[4] / "src" / "main" / "resources" / "assets" / "every_tunnel" / "cutscene" / "prologue_room.json"
PAST_CORNER = (130, 0, 40)
PAST_WALL_Z = 49                          # the wall the lab and the hall share (z of the lab's south shell)
PAST_CUT_X0, PAST_CUT_X1 = 136, 149       # the cut, both ends in: the lab's air runs x 130..149
PAST_TEAR_X0 = 131                        # the tear's west end: from here to the cut the wall thins into white void
PAST_BARRIER = "minecraft:barrier"
PAST_WHITE = "every_tunnel:white_void"


def past(lv):
    """F12A, the lab behind the cut wall: the prologue's room (its bench, props, posters, ceiling lamps and vents from the plan file), the wall's second course in white
    as in the prologue (a style's dado is two high), the cut itself and the white tearing into the lab round its edge."""
    room = json.loads(PAST_ROOM.read_text(encoding="utf-8"))
    ox, oy, oz = PAST_CORNER
    for entry in room["blocks"]:
        x, y, z = entry["at"]
        c = (ox + x, oy + y, oz + z)
        if not lv.put(c, entry["block"], True):
            lv.problems.append(f"past: the room's block {entry['block']} at {c} has no free cell")
    for x in range(ox - 1, ox + 21):
        for z in range(oz - 1, oz + 10):
            c = (x, 1, z)
            if c in lv.shell and lv.shell[c] == ("dado", "lab"):
                lv.raw[c] = "minecraft:white_concrete"
    for x in range(PAST_CUT_X0, PAST_CUT_X1 + 1):
        for y in range(5):
            c = (x, y, PAST_WALL_Z)
            if c in lv.shell:
                lv.raw[c] = PAST_BARRIER
            else:
                lv.problems.append(f"past: the cut's cell {c} is not shell")
    span = PAST_CUT_X0 - PAST_TEAR_X0
    for x in range(PAST_TEAR_X0, PAST_CUT_X0):
        chance = 85 - (PAST_CUT_X0 - 1 - x) * 85 // span
        for y in range(5):
            c = (x, y, PAST_WALL_Z)
            if c in lv.shell and cell_hash(x, y, PAST_WALL_Z, lv.seed) % 100 < chance:
                lv.raw[c] = PAST_WHITE
    # Patches of white standing on the lab's floor and clinging to its ceiling in the cut's reach, as if the white had seeped in: a few cells a block high, nowhere near the bench.
    for x in range(PAST_TEAR_X0 + 1, PAST_CUT_X0 + 4):
        for z in (PAST_WALL_Z - 1, PAST_WALL_Z - 2):
            if cell_hash(x, 0, z, lv.seed + 1) % 100 < 45:
                lv.put((x, 0, z), PAST_WHITE)


# F12B-1: the library of the fourth dimension, a reduced copy of Chapter 1 Level 3's library (tools/map/chapter1/offices/furnish.py, library): bookshelves round
# the walls and in rows, a clearing in the middle with the librarian's desk (a U of counters) and a card catalogue, five fixed book spots. All of it is placeholders
# to tune in the test: the room's size, the rows' spacing, the clearing, the desk, the catalogue's place, the number of spots.
LIBRARY_SHELF_HEIGHT = 4
LIBRARY_AISLE = 2       # free cells between two rows of shelves
LIBRARY_EDGE = 2        # free cells between the wall's shelves and the rows
LIBRARY_CLEARING = 14   # the square round the desk kept free of rows
LIBRARY_GAP = (289, 295)  # x of the north wall's gap, left free of shelves: the plug of the Final Level door's hall (F13), 6 wide, centred on the door
LIBRARY_DESK = {"centre": (292, 80), "half": 3, "open": "south", "lamp": "northwest", "returns": 5}
LIBRARY_CATALOG = (286, (84, 88), "east")  # x, z range (far end out), facing
LIBRARY_BOOKS = {"carts": 2, "floor": 2, "catalog": 1}
ROW_LEFT = {"north": "east", "east": "south", "south": "west", "west": "north"}


def library(lv):
    """F12B-1: the shelves, the desk, the catalogue and the five book spots (anchors `library_book_<n>`, kind `book`: the cell the book stands in) with the five
    places on the desk the books go back to (`library_return_<n>`, kind `book_return`: the cell over the counter)."""
    x0, z0, x1, z1 = lv.spaces["library"]["box"]
    h = LIBRARY_SHELF_HEIGHT
    shelves = set()
    items = {}   # cell (x, z) -> (name, facing) of the furniture at y 0, for the joins

    def shelf(x, z, facing):
        for y in range(h):
            lv.put((x, y, z), f"every_tunnel:bookshelf[down={str(y > 0).lower()},facing={facing},up={str(y < h - 1).lower()}]")
        shelves.add((x, z))

    cx, cz = LIBRARY_DESK["centre"]
    half = LIBRARY_CLEARING // 2
    clearing = (cx - half, cz - half, cx + half, cz + half)
    gap = LIBRARY_GAP
    keep = [(gap[0] - 1, z0, gap[1] + 1, cz - half),                   # the way in from the north wall's gap to the clearing
            (clearing[0] - 1, clearing[1] - 1, clearing[2] + 1, clearing[3] + 1)]

    def kept(x, z):
        return any(a <= x < b and c <= z < d for a, c, b, d in keep)

    def at_gap(x, z):
        """The north wall's gap and the few cells round it: no book lies where the door will stand."""
        return gap[0] - 4 <= x < gap[1] + 4 and z < z0 + 5

    # Against the walls, facing in, but at the gap.
    for x in range(x0, x1):
        for z, facing in ((z0, "south"), (z1 - 1, "north")):
            if not (z == z0 and gap[0] <= x < gap[1]):
                shelf(x, z, facing)
    for z in range(z0 + 1, z1 - 1):
        for x, facing in ((x0, "east"), (x1 - 1, "west")):
            shelf(x, z, facing)
    # Rows running west-east, one block thick, AISLE apart, off the way in and the clearing.
    for z in range(z0 + 1 + LIBRARY_EDGE, z1 - 1 - LIBRARY_EDGE, LIBRARY_AISLE + 1):
        run = [x for x in range(x0 + 1 + LIBRARY_EDGE, x1 - 1 - LIBRARY_EDGE) if not kept(x, z)]
        for x in run:
            if (x - 1 in run) or (x + 1 in run):   # no lone shelves
                shelf(x, z, "north")
    # The librarian's desk: a U of counters round the middle, open on one side, each piece facing out; the corners go with the north and south rows.
    d = LIBRARY_DESK["half"]
    dx0, dz0, dx1, dz1 = cx - d, cz - d, cx + d, cz + d   # inclusive
    sides = {"north": [(x, dz0) for x in range(dx0, dx1 + 1)],
             "east": [(dx1, z) for z in range(dz0 + 1, dz1)],
             "south": [(x, dz1) for x in range(dx1, dx0 - 1, -1)],
             "west": [(dx0, z) for z in range(dz1 - 1, dz0, -1)]}
    order = ["north", "east", "south", "west"]
    start = (order.index(LIBRARY_DESK["open"]) + 1) % 4
    path = []
    for side in order[start:] + order[:start]:
        if side != LIBRARY_DESK["open"]:
            path += [(x, z, side) for x, z in sides[side]]
    for x, z, side in path:
        items[(x, z)] = ("library_counter", side)
    corners = {(dx0, dz0), (dx1, dz0), (dx0, dz1), (dx1, dz1)}
    lamp = {"northwest": (dx0, dz0), "northeast": (dx1, dz0), "southwest": (dx0, dz1), "southeast": (dx1, dz1)}[LIBRARY_DESK["lamp"]]
    if lamp not in [(x, z) for x, z, _ in path]:
        lv.problems.append(f"library: the desk's lamp corner {LIBRARY_DESK['lamp']} is on the open side")
    places = [c for c in path if (c[0], c[1]) not in corners]
    n = LIBRARY_DESK["returns"]
    returns = [places[round(i * (len(places) - 1) / (n - 1))] for i in range(n)]
    # The card catalogue, a column in the clearing.
    cat_x, (cat_z0, cat_z1), cat_facing = LIBRARY_CATALOG
    for z in range(cat_z0, cat_z1):
        items[(cat_x, z)] = ("card_catalog", cat_facing)
    for (x, z), (name, facing) in sorted(items.items()):
        if name == "library_counter":
            lx, lz = DIRS[ROW_LEFT[facing]]
            left = items.get((x + lx, z + lz)) == (name, facing)
            right = items.get((x - lx, z - lz)) == (name, facing)
            state = f"every_tunnel:{name}[facing={facing},left={str(left).lower()},right={str(right).lower()}]"
        else:
            state = f"every_tunnel:{name}[facing={facing}]"
        if not lv.put((x, 0, z), state):
            lv.problems.append(f"library: no free cell for the {name} at {(x, 0, z)}")
    lv.put((lamp[0], 1, lamp[1]), "every_tunnel:desk_lamp[facing=south]")
    # The book spots: in the aisles between the rows, against a shelf, off the kept ways, spread round the room and 4 blocks or more apart; carts and floor in turn.
    aisle = sorted((x, z) for x in range(x0 + 1, x1 - 1) for z in range(z0 + 1, z1 - 1)
                   if (x, 0, z) in lv.air and (x, 0, z) not in lv.blocks and (x, 1, z) not in lv.blocks and not kept(x, z) and not at_gap(x, z)
                   and ((x, z - 1) in shelves or (x, z + 1) in shelves) and (x - 1, z) not in shelves and (x + 1, z) not in shelves)
    ccx, ccz = (x0 + x1) / 2, (z0 + z1) / 2
    aisle.sort(key=lambda c: math.atan2(c[1] - ccz, c[0] - ccx))
    cfg = LIBRARY_BOOKS
    want = cfg["carts"] + cfg["floor"]
    picked = []
    for k in range(want):
        for j in range(len(aisle)):
            x, z = aisle[((k * len(aisle)) // want + j) % len(aisle)]
            if all(abs(x - a) + abs(z - b) >= 4 for a, b in picked):
                picked.append((x, z))
                break
    if len(picked) < want:
        lv.problems.append(f"library: room for {len(picked)} cart and floor spots, {want} wanted")
    spots, carts = [], cfg["carts"]
    for i, (x, z) in enumerate(picked):
        if carts > 0 and (i % 2 == 0 or want - i <= carts):
            carts -= 1
            lv.put((x, 0, z), "every_tunnel:book_cart[facing=north]")   # its long side along the aisle
            spots.append((x, 1, z))
        else:
            spots.append((x, 0, z))
    for k in range(cfg["catalog"]):
        spots.append((cat_x, 1, (cat_z0 + cat_z1) // 2 + k))
    for n_, (x, y, z) in enumerate(spots, 1):
        lv.anchor(f"library_book_{n_}", "zone_library", (x + 0.5, y, z + 0.5), 0, "book", island="library",
                  _doc="F12B-1: where a book appears (the cell it stands in: on a cart or the catalogue one block up, else on the floor)")
    for n_, (x, z, _) in enumerate(returns, 1):
        lv.anchor(f"library_return_{n_}", "zone_library", (x + 0.5, 1, z + 0.5), 0, "book_return", island="library",
                  _doc="F12B-1: where the n-th delivered book is put back on the librarian's desk (the cell over its counter)")


LIBRARY_GAP_HEIGHT = 4   # the wall's gap is 6 wide and 4 high: the plug (F13)
FINAL_DOOR_X0 = 291      # the Final Level door: 3 columns of 4 blocks, from here, on the hall's floor
FINAL_DOOR_COLS = 3
FINAL_DOOR_ROWS = 4
DOOR_LEAF = "minecraft:iron_block"
STONE_BRICKS = "minecraft:stone_bricks"
CHISELED = "minecraft:chiseled_stone_bricks"
LANTERN = "minecraft:lantern[hanging=false]"


def library_gate(lv):
    """F13: the "Final Level" door and the hall it stands in (spaces `library_gate` and `library_gate_beyond`, north of the library). The library's north wall has a gap,
    6 wide and 4 high (LIBRARY_GAP), plugged with the wall's own blocks (plan gates `library_gate_plug_dado/trim/upper`) until the white has covered the library (platform
    `Ch2L3LibraryEnd`). In the hall: a plain frame of stone bricks round the door in the far wall and a lantern on the floor at each side. The door is a plain one, 3 wide and
    4 high (the size of the exit of the Tesseract in Level 4's offices), of iron blocks: one plan gate for each column (`final_door_<column>_door`, open = air: the door slides
    open column by column, west to east). Behind it, the white slit, from where the player goes on into Level 4."""
    gx0, gx1 = LIBRARY_GAP
    gate = lv.spaces["library_gate"]["box"]
    wall = gate[3]                    # the library's north wall, shared with the hall
    back = gate[1] - 1                # the hall's far wall, where the leaf is
    wood = lv.styles["wood"]
    for role, ys in (("dado", (0, 1)), ("trim", (2,)), ("upper", (3,))):
        block = wood[role]
        block = block if isinstance(block, str) else block[0][0]
        cells = [[x, y, wall] for y in ys for x in range(gx0, gx1)]
        if any(tuple(c) not in lv.shell for c in cells):
            lv.problems.append(f"library gate: the plug's cells of {role} are not all shell")
        lv.gates[f"library_gate_plug_{role}"] = (cells, {"shut": block, "open": "minecraft:air"}, "shut")
    # The door: its leaf, one gate for each column.
    y0 = lv.spaces["library_gate_beyond"]["floor"]
    for u in range(FINAL_DOOR_COLS):
        cells = [[FINAL_DOOR_X0 + u, y0 + v, back] for v in range(FINAL_DOOR_ROWS)]
        for cell in cells:
            if tuple(cell) not in lv.shell:
                lv.problems.append(f"library gate: the leaf's cell {cell} is not shell")
        lv.gates[f"final_door_{u}_door"] = (cells, {"shut": DOOR_LEAF, "open": "minecraft:air"}, "shut")
    # The frame round it, in the far wall: a jamb at each side and a lintel across (stone bricks, one chiselled course on top).
    x_left, x_right = FINAL_DOOR_X0 - 1, FINAL_DOOR_X0 + FINAL_DOOR_COLS
    top = y0 + FINAL_DOOR_ROWS
    for x in (x_left, x_right):
        for y in range(0, top):
            lv.raw[(x, y, back)] = STONE_BRICKS
    for x in range(x_left, x_right + 1):
        lv.raw[(x, top, back)] = CHISELED
    # In front: a lantern on the floor at each side of the door.
    for x in (x_left - 1, x_right + 1):
        lv.put((x, 0, back + 2), LANTERN)


CHASE_BOX = "every_tunnel:cardboard_box"
CHASE_SHELF = "every_tunnel:bookshelf[down=false,facing=north,up=false]"


# The chase's obstacles (F8c), in the order the player meets them: ("jump" | "stack_right" | "stack_left" | "weave", first x, what it is made of).
# A jump is one block high across the whole width (the jump prompt stands three blocks before it); a stack is two high across three of the five cells,
# the free side on the right or the left; a weave is two-high boxes on every other cell. Every number is a placeholder to tune in the test.
CHASE_OBSTACLES = [
    ("jump", 112, CHASE_SHELF, 2), ("stack_right", 124, CHASE_BOX, 2), ("jump", 136, CHASE_BOX, 1), ("weave", 148, CHASE_BOX, 2),
    ("jump", 160, CHASE_SHELF, 2), ("stack_left", 172, CHASE_BOX, 2), ("jump", 183, CHASE_BOX, 1), ("stack_right", 194, CHASE_BOX, 2),
    ("weave", 205, CHASE_BOX, 2), ("jump", 216, CHASE_SHELF, 2), ("stack_left", 226, CHASE_BOX, 2), ("jump", 236, CHASE_BOX, 1),
]


# The echoes (the ideas round): things of the offices lying on the corridor's floor in the gaps between the obstacles, on an edge row (north or south), as if the level's memory
# leaked into the run: (x, object, row). Clear of every obstacle, every jump prompt's way and every box fall (`level.json` `chase.falls`); the prop is inert (a right click does
# nothing where no office's anchor stands). Placeholders: their places, their order, and their look (the prop block carries its desk's slab; F9 may give them a floor model).
CHASE_ECHOES = [(118, "blueprint", "north"), (130, "hard_hat", "south"), (166, "flask", "north"), (189, "geiger", "south"), (221, "guard_light", "north"), (232, "wire_cube", "south")]


def chase_box(lv):
    """The chase space's box [x0, z0, x1, z1] in layout.json: the corridor's place is the layout's alone (F8c', the corridor first lay on z 66..70 and its air
    merged with the second garage's: nothing here may hard-code a z)."""
    return next(s["box"] for s in lv.layout["spaces"] if s["id"] == "chase")


def chase(lv):
    """F8c, the chase corridor (the layout's `chase` space: plan x 100..249, five wide, 150 long) and what lies across it, all straight, nothing to open: fallen shelves and rows of
    boxes one block high that the player jumps over (each has an anchor `chase_jump_<n>`, kind `prompt`, three blocks before it, where the jump prompt is shown), stacks
    of boxes two high across three of the five cells that they go round (the free side alternates) and weaves of boxes on every other cell. The falling boxes (they come
    down from the ceiling as the player nears) are `level.json`'s `chase.falls`, not blocks of this plan. A placeholder look (F9 textures them); the wall of void
    swallows them like everything else."""
    def solid(x0, x1, z0, z1, high, block, what):
        for x in range(x0, x1):
            for y in range(high):
                for z in range(z0, z1):
                    if not lv.put((x, y, z), block):
                        lv.problems.append(f"chase: the cell {(x, y, z)} is not free air for {what}")

    _, z0, _, z1 = chase_box(lv)     # five cells across: z0 .. z1 - 1, the middle one z0 + 2
    jumps = 0
    for kind, x, block, depth in CHASE_OBSTACLES:
        what = f"the {kind} at x={x}"
        if kind == "jump":
            solid(x, x + depth, z0, z1, 1, block, what)
            jumps += 1
            lv.anchor(f"chase_jump_{jumps}", "zone_chase", (x - 3 + 0.5, 0, z0 + 2.5), 270, "prompt", island="chase",
                      _doc=f"Where the jump prompt (SPACE) is shown, three blocks before the obstacle {jumps} you jump over")
        elif kind == "stack_right":
            solid(x, x + depth, z0, z0 + 3, 2, block, what + " (the right side is free)")
        elif kind == "stack_left":
            solid(x, x + depth, z0 + 2, z1, 2, block, what + " (the left side is free)")
        else:
            for z in (z0, z0 + 2, z0 + 4):
                solid(x, x + depth, z, z + 1, 2, block, what)
    for x, obj, row in CHASE_ECHOES:
        c = (x, 0, z0 if row == "north" else z1 - 1)
        if not lv.put(c, lv.block_of("archive_prop", facing="west", kind=obj)):
            lv.problems.append(f"chase: the cell {c} is not free air for the echo of the {obj}")


LIFT_DOOR = "every_tunnel:lift_door"


def lift_door(lv):
    """F8d, the lift at the corridor's end: its door is three gates across the corridor's last column (the layout's chase box's last x, five cells wide and high), the middle one, the two
    beside it and the two at the edges, which the game opens one after the other from the middle (`ArchiveLift`) and shuts the same way from the edges once the player is in
    the cab (the end room, `lift` style, x 250..254). Shut as built: a wall of iron the wall of void never reaches in time. A placeholder look (F9 textures it)."""
    x0, z0, x1, z1 = chase_box(lv)
    mid = z0 + 2
    for gate, zs in (("lift_door_mid", (mid,)), ("lift_door_mid2", (mid - 1, mid + 1)), ("lift_door_edge", (z0, z1 - 1))):
        cells = [[x1 - 1, y, z] for y in range(5) for z in zs]
        for c in cells:
            if tuple(c) not in lv.air:
                lv.problems.append(f"{gate}: the cell {tuple(c)} is not air")
        lv.gates[gate] = (cells, {"shut": LIFT_DOOR, "open": "minecraft:air"}, "shut")


def cab(lv):
    """The ideas round, the lift's cab (the end room): a hard hat left on the floor against the back wall, and over it on that wall the floor indicator (a `wall_text` of the
    `screen` style, "3" as built: the game turns it, `ArchiveLift.floorAt`, to the floors that do not exist while the cab goes down; its anchor `lift_indicator` marks the block). The
    hard hat is inert like the corridor's echoes. Placeholders: their places and their look (F9)."""
    x0, z0, x1, z1 = next(s["box"] for s in lv.layout["spaces"] if s["id"] == "end_room")
    back, mid = x1 - 1, z0 + 2
    if not lv.put((back, 0, mid), lv.block_of("archive_prop", facing="west", kind="hard_hat")):
        lv.problems.append(f"cab: the cell {(back, 0, mid)} is not free air for the hard hat")
    lv.text((back, 3, mid), "every_tunnel:wall_text[facing=west]", LANG + "lift_floor", "screen")
    lv.anchor("lift_indicator", "zone_end", (back + 0.5, 3, mid + 0.5), 270, "display",
              _doc="The lift's floor indicator (a wall_text block): the game turns its text while the cab goes down (F9 ideas)")


def crts(lv):
    """The CRT screens: the layout's own and one in each of the maze's chosen dead ends, each with an anchor a player stands at to use it."""
    items = [(c["id"], c["zone"], tuple(c["at"]), c["y"], c["facing"]) for c in lv.layout["crt"]]
    for n, (i, j) in enumerate(lv.maze.crts, 1):
        (ni, nj), = lv.maze.open_neighbours((i, j))
        d = (ni - i, nj - j)
        x0, z0, _, _ = M.cell_box(i, j)
        face = next(k for k, v in DIRS.items() if v == d)
        items.append((f"crt_maze_{n}", "zone_maze", (x0 + 1 - d[0], z0 + 1 - d[1]), 0, face))
    if lv.maze.entry_crt:
        (i, j), d = lv.maze.entry_crt
        x0, z0, _, _ = M.cell_box(i, j)
        items.append(("crt_maze_entry", "zone_maze", (x0 + 1 - d[0], z0 + 1 - d[1]), 0, next(k for k, v in DIRS.items() if v == d)))
    for id, zone, (x, z), y, face in items:
        dx, dz = DIRS[face]
        if not lv.put((x, y, z), lv.block_of("crt", facing=face)):
            lv.problems.append(f"{id}: the cell {(x, y, z)} is not free air for the CRT")
        lv.anchor(id, zone, (x + dx + 0.5, y, z + dz + 0.5), yaw_towards(-dx, -dz), "crt")


def maze_marks(lv):
    m = lv.maze
    for n, (i, j) in enumerate(m.hunters, 1):
        x0, z0, _, _ = M.cell_box(i, j)
        fx, fz = m.facing[(i, j)]
        lv.anchor(f"hunter_maze_{n}", "zone_maze", (x0 + 1.5, 0, z0 + 1.5), yaw_towards(fx - i, fz - j), "hunter")  # looks at the corner it lies past
    if m.watcher:
        (i, j), (fx, fz) = m.watcher
        x0, z0, _, _ = M.cell_box(i, j)
        lv.anchor("unknown_guard", "zone_maze", (x0 + 1.5, 0, z0 + 1.5), yaw_towards(fx - i, fz - j), "guard")  # the easter egg, looking back along its run
    for n, (i, j) in enumerate(m.clouds, 1):
        x0, z0, _, _ = M.cell_box(i, j)
        lv.anchor(f"cloud_maze_{n}", "zone_maze", (x0 + 1.5, 0, z0 + 1.5), 0, "cloud")  # a Distortion Cloud across the middle of a long straight run
    for n, (a, b) in enumerate(m.redwalls, 1):
        x0, z0, x1, z1 = M.link_box(a, b)
        along_x = x1 - x0 == 1  # the opening is one wide in x: the way crosses it along x
        # The anchor's yaw is the way's direction through the opening, from a to b (Minecraft's: 0 south, 90 west, 180 north, 270 east): the game closes
        # the wall once the player is beyond it in that direction. The gate is the opening's whole air, iron bars when shut, open as built.
        yaw = (270 if b[0] > a[0] else 90) if along_x else (0 if b[1] > a[1] else 180)
        lv.anchor(f"redwall_{n}", "zone_maze", ((x0 + x1) / 2, 0, (z0 + z1) / 2), yaw, "redwall")
        cells = [[x, y, z] for x in range(x0, x1) for z in range(z0, z1) for y in range(4)]
        lv.gates[f"redwall_{n}"] = (cells, {"shut": lv.block_of("redwall"), "open": "minecraft:air"}, "open")


def hides(lv):
    """The hiding places of the maze: against a wall side of a cell, the middle block of that side's row is left as a recess and the two blocks
    beside it (two high) are stacks of archive boxes (F10B, `hide_cover`), so it reads as a booth, and a blue soul lantern hangs over it; its anchor `hide_<n>` (kind `hide`) is the recess's middle, facing out of it."""
    for n, ((i, j), (dx, dz)) in enumerate(sorted(lv.maze.hides.items()), 1):
        x0, z0, _, _ = M.cell_box(i, j)
        # the wall's column or row of the cell: (cx, cz) is the recess, (ax, az) the step along the wall
        cx, cz = x0 + (0 if dx < 0 else 2 if dx > 0 else 1), z0 + (0 if dz < 0 else 2 if dz > 0 else 1)
        ax, az = (0, 1) if dx else (1, 0)
        for s in (-1, 1):
            for y in (0, 1):
                if not lv.put((cx + ax * s, y, cz + az * s), lv.block_of("hide_cover")):
                    lv.problems.append(f"hide_{n}: the cell {(cx + ax * s, y, cz + az * s)} is not free air for the cover")
        if not lv.put((cx, 3, cz), lv.block_of("hide_marker")):  # a blue lamp over the recess, so a newcomer can tell a hiding place from afar
            lv.problems.append(f"hide_{n}: the cell {(cx, 3, cz)} is not free air for the marker")
        lv.anchor(f"hide_{n}", "zone_maze", (cx + 0.5, 0, cz + 0.5), yaw_towards(-dx, -dz), "hide")


# F5.5 life of the maze (placeholder texts: the user words them). Chalk scrawls inside the hiding places, one per hide in the order of `hides`
# (the last is cut off): lang keys `scrawl_<n>`, always English. Maintenance notices about employee 0927 (the Archivist's badge) on the way, and one
# abandoned workstation: a plaque over the CRT of the dead end `WORKSTATION_CRT`.
NOTICES = 5
WORKSTATION_CRT = 5


def maze_life(lv):
    m = lv.maze
    for n, ((i, j), (dx, dz)) in enumerate(sorted(m.hides.items()), 1):
        x0, z0, _, _ = M.cell_box(i, j)
        cx, cz = x0 + (0 if dx < 0 else 2 if dx > 0 else 1), z0 + (0 if dz < 0 else 2 if dz > 0 else 1)
        face = next(k for k, v in DIRS.items() if v == (-dx, -dz))  # the text faces out of the recess, onto the wall behind it
        lv.message((cx, 1, cz), face, f"{LANG}scrawl_{n}", 0.22, (-3.0, 2.0, -1.5, 3.0, 1.0)[n % 5])
    taken = {*m.hunters, *m.facing.values(), *m.crts, *m.hides, *m.clouds, m.entrance, m.goal, *(c for pair in m.redwalls for c in pair)}
    if m.watcher:
        taken.add(m.watcher[0])
    steps = [round(len(m.path) * (k + 1) / (NOTICES + 1)) for k in range(NOTICES)]
    for n, step in enumerate(steps, 1):
        cell = next((c for c in m.path[step:] + m.path[:step][::-1] if c not in taken), None)
        if cell is None:
            continue
        taken.add(cell)
        i, j = cell
        side = next(((dx, dz) for dx, dz in ((0, -1), (0, 1), (-1, 0), (1, 0)) if (i + dx, j + dz) not in m.open_neighbours(cell) and (i + dx, j + dz) not in m.crts), None)
        if side is None:
            continue
        dx, dz = side
        x0, z0, _, _ = M.cell_box(i, j)
        cx, cz = x0 + (0 if dx < 0 else 2 if dx > 0 else 1), z0 + (0 if dz < 0 else 2 if dz > 0 else 1)
        face = next(k for k, v in DIRS.items() if v == (-dx, -dz))
        lv.text((cx, 1, cz), f"every_tunnel:wall_text[facing={face}]", f"{LANG}notice_{n}", "plaque")
    if len(m.crts) >= WORKSTATION_CRT:
        (i, j) = m.crts[WORKSTATION_CRT - 1]
        (ni, nj), = m.open_neighbours((i, j))
        d = (ni - i, nj - j)
        x0, z0, _, _ = M.cell_box(i, j)
        face = next(k for k, v in DIRS.items() if v == d)
        lv.text((x0 + 1 - d[0], 2, z0 + 1 - d[1]), f"every_tunnel:wall_text[facing={face}]", f"{LANG}workstation_log", "plaque")


def lamps_and_pipes(lv):
    """A hanging lamp at the middle of every other maze cell and on a grid elsewhere (and at least one in each space), and a copper pipe along
    the ceiling in a row of cells every four blocks (not in the white rooms)."""
    lamp, pipe = lv.block_of("lamp"), lv.block_of("pipe")
    for s in lv.spaces.values():
        if s["style"] in ("white", "chase", "garage") or s["id"].startswith("door_"):
            continue
        x0, z0, x1, z1 = s["box"]
        top = s["floor"] + s["height"] - 1
        placed = 0
        for x in range(x0, x1):
            for z in range(z0, z1):
                if ((x - 2) % 8 == 0 and (z - 2) % 8 == 0) or ((x - 6) % 8 == 0 and (z - 6) % 8 == 0):
                    placed += lv.put((x, top, z), lamp)
        if not placed and (x1 - x0) * (z1 - z0) > 3:
            placed += lv.put((x0 + (x1 - x0) // 2, top, z0 + (z1 - z0) // 2), lamp)
        for x in range(x0, x1):
            for z in range(z0, z1):
                if z % 4 == 1 and s["height"] <= 4:
                    lv.put((x, top, z), pipe)
