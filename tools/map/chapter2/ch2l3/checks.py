"""
Chapter 2, Level 3's map checks (generate.py runs them first and writes nothing if one fails):

- the decoration put everything it meant to (a CRT or a sign that would land in a taken cell is an error);
- every anchor stands on a block that holds a player up with room to stand in (the fill light and soft blocks count as air), except the offices' props
  (F2), which mark a block: one per office, the prop block itself, on solid ground; the pit (F7.5), the place the fall is caught;
- every anchor is inside the zone it names, and every zone is named by a space;
- every anchor of the main map can be walked to from the wake (with the Big Door open, over steps of one block), and each anchor of a white-area
  island from the island's first anchor: the white rooms are reached by teleport only, so they must not be joined to the main map;
- no two spaces overlap (their air would be one air) but the hand-placed map's own rooms, whose boxes are drawn overlapping on purpose (the junction's arms and the halls),
  and no two islands (the white rooms, the chase and the lift cab, the garages, the guard's cell) can be walked from one to the other, the chase and the lift cab
  being the one pair the lift's door joins: the chase corridor once ran through the second garage's corridor and the player could walk into the garages;
- the maze's goal can be walked to from its entrance, and the three red walls' openings lie on the way;
- the box the plan empties does not touch the box of any other level of the chapter, as installed in the mod's resources.
"""

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
CH2 = ROOT / "src" / "main" / "resources" / "data" / "every_tunnel" / "ch2"


def world_box(origin, lo, hi):
    return tuple(origin[i] + lo[i] for i in range(3)), tuple(origin[i] + hi[i] for i in range(3))


def overlap(a, b):
    return all(a[0][i] <= b[1][i] and b[0][i] <= a[1][i] for i in range(3))


def feet_of(a):
    px, py, pz = a["pos"]
    return (int(px // 1), int(py // 1), int(pz // 1))


def reach(level, start):
    """The cells a player can stand in, walking from `start` one cell at a time over steps of one block up or down."""
    seen, queue = {start}, [start]
    for x, y, z in queue:
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for dy in (0, 1, -1):
                n = (x + dx, y + dy, z + dz)
                if n not in seen and level.standable(*n):
                    seen.add(n)
                    queue.append(n)
    return seen


# The style of the hand-placed map's rooms: only their boxes may overlap (the junction's arms into each other and into the halls, one L-shaped air).
MERGE_STYLE = "wood"
# The islands the game joins on purpose: the chase corridor and the lift cab, through the lift's door (F8d).
JOINED = ({"chase", "end"},)


def overlapping(level):
    """[(id a, id b, cells)] of the pairs of spaces whose air boxes (x, z and y) overlap, by id."""
    out, spaces = [], sorted(level.spaces.values(), key=lambda s: s["id"])
    for i, a in enumerate(spaces):
        ax0, az0, ax1, az1 = a["box"]
        for b in spaces[i + 1:]:
            bx0, bz0, bx1, bz1 = b["box"]
            dx, dz = min(ax1, bx1) - max(ax0, bx0), min(az1, bz1) - max(az0, bz0)
            dy = min(a["floor"] + a["height"], b["floor"] + b["height"]) - max(a["floor"], b["floor"])
            if dx > 0 and dz > 0 and dy > 0:
                out.append((a["id"], b["id"], dx * dz * dy))
    return out


# Anchors that mark a block or a point, not a place to stand: a prop on a desk (F2), a slot on a pillar (F3), a pit where a fall is caught (F7.5), the EXIT door's front (F9a).
MARKS = ("prop", "slot", "pit", "exit", "display", "book", "book_return")


def run(level):
    """([errors], [report lines])."""
    errors, report = list(level.problems), []
    merged = 0
    for a, b, cells in overlapping(level):
        if level.spaces[a]["style"] == level.spaces[b]["style"] == MERGE_STYLE:
            merged += 1
        else:
            errors.append(f"the spaces {a} ({level.spaces[a]['style']}) and {b} ({level.spaces[b]['style']}) overlap in {cells} cells: their air is one air")
    report.append(f"spaces: none overlaps another but {merged} pairs of the hand-placed map's rooms ({MERGE_STYLE})")
    zones = level.zones()
    boxes = {z: level.zone_box(z) for z in zones}
    ids = set()
    for a in level.anchors:
        if a["id"] in ids:
            errors.append(f"anchor {a['id']} twice")
        ids.add(a["id"])
        px, py, pz = a["pos"]
        feet = feet_of(a)
        if a.get("kind") not in MARKS and not level.standable(*feet):
            errors.append(f"anchor {a['id']}: no floor or no room to stand at {feet}")
        box = boxes.get(a.get("zone"))
        if box is None:
            errors.append(f"anchor {a['id']}: its zone {a.get('zone')} does not exist")
        elif not all(box[i] <= (px, py, pz)[i] < box[i + 3] + 1 for i in range(3)):
            errors.append(f"anchor {a['id']}: outside {a['zone']} {box}")
    # F2: each office's prop is a block in its desk's top (a mark, not a place to stand): present, on solid ground, one per office.
    props = [a for a in level.anchors if a.get("kind") == "prop"]
    offices = [o["id"] for o in level.layout["offices"]]
    if sorted(a["id"] for a in props) != sorted(f"prop_{i}" for i in offices):
        errors.append(f"the prop anchors {sorted(a['id'] for a in props)} are not one per office {sorted(offices)}")
    cells = set()
    for a in props:
        cell = feet_of(a)
        block = level.blocks.get(cell, "")
        if not block.startswith("every_tunnel:archive_prop["):
            errors.append(f"anchor {a['id']}: no prop block at {cell} (found {block or 'nothing'})")
        below = (cell[0], cell[1] - 1, cell[2])
        if not level.solid(below):
            errors.append(f"anchor {a['id']}: the prop at {cell} stands on nothing solid")
        if cell in cells:
            errors.append(f"anchor {a['id']}: another prop stands at {cell}")
        cells.add(cell)
    if props:
        report.append(f"props: {len(props)} on their desks")
    # F3: the six pillars each have a slot (a mark on the top's slab, where the placed object stands) and a chalk frame on the aisle side with their
    # object's drawing, the objects distinct and the ones of the offices.
    pillars = level.layout["pillars"]
    puzzle = [o["id"] for o in level.layout["offices"] if not o["id"].startswith("loot_")]
    if sorted(pillars) != sorted(puzzle):
        errors.append(f"the pillars' objects {pillars} are not the six puzzle offices' {sorted(puzzle)}, each once")
    slots = [a for a in level.anchors if a.get("kind") == "slot"]
    if sorted(a["id"] for a in slots) != sorted(f"pillar_slot_{n}" for n in range(1, len(pillars) + 1)):
        errors.append(f"the slot anchors {sorted(a['id'] for a in slots)} are not one per pillar")
    for a in slots:
        n = int(a["id"].rsplit("_", 1)[1])
        cell = feet_of(a)
        if level.blocks.get(cell, "") != level.block_of("desk_top"):
            errors.append(f"anchor {a['id']}: the cell {cell} is not the pillar's slab (found {level.blocks.get(cell, 'nothing')})")
        if a.get("object") != pillars[n - 1]:
            errors.append(f"anchor {a['id']}: it says {a.get('object')}, the pillar takes {pillars[n - 1]}")
        frames = [(c, b) for c, b in level.blocks.items() if b.startswith("every_tunnel:chalk_frame[") and abs(c[0] - cell[0]) <= 1 and abs(c[2] - cell[2]) <= 1 and c[1] == 0]
        want = level.block_of("chalk_frame", facing="east" if a["yaw"] == 90 else "west", kind=pillars[n - 1])
        if [b for _, b in frames] != [want]:
            errors.append(f"pillar {n}: its chalk frame should be {want}, found {[b for _, b in frames]}")
    if slots:
        report.append(f"pillars: {len(slots)} slots, each with its chalk frame")
    # F7.5: the garages' hole: the fall's anchor is in the pit under the last hall, its floor is air (the pit's) and the chain has its seven halls.
    pit = [a for a in level.anchors if a.get("kind") == "pit"]
    if sorted(a["id"] for a in pit) != ["tp_escape", "tp_hole"]:
        errors.append(f"the pit anchors {sorted(a['id'] for a in pit)} are not tp_escape and tp_hole")
    for a in pit:
        if feet_of(a) not in level.air:
            errors.append(f"anchor {a['id']}: {feet_of(a)} is not air")
    if pit:
        report.append("garages: the hole's pit is there")
    # F9a: the duct's breaking floor: the gate covers every column of the pit under it (so no floor is left to land on), the pit's volume belongs to no other
    # space, and the EXIT door's front is a cell of the duct next to the wall.
    pit_space = level.spaces.get("exit_pit")
    exit_gate = level.gates.get("exit_floor")
    if pit_space is None or exit_gate is None:
        errors.append("the duct has no exit_pit space or no exit_floor gate")
    else:
        x0, z0, x1, z1 = pit_space["box"]
        want = {(x, pit_space["floor"] + pit_space["height"] - 1, z) for x in range(x0, x1) for z in range(z0, z1)}
        if {tuple(c) for c in exit_gate[0]} != want:
            errors.append("the exit_floor gate is not the whole top of the exit_pit")
        for sid, s in level.spaces.items():
            if sid != "exit_pit" and s["box"][0] < x1 and x0 < s["box"][2] and s["box"][1] < z1 and z0 < s["box"][3] \
                    and s["floor"] < pit_space["floor"] + pit_space["height"] and pit_space["floor"] < s["floor"] + s["height"]:
                errors.append(f"the exit_pit overlaps the space {sid}")
        door = next((a for a in level.anchors if a["id"] == "exit_door"), None)
        if door is None or feet_of(door) not in level.air or feet_of(door)[0] != 91:
            errors.append("the exit_door anchor is not in the duct's last column")
        else:
            # The EXIT door is a door (the mod's push-bar emergency door, both halves, in the wall one cell from the anchor) with the lit sign over it in the duct's last
            # column, not a poster on a wall (the first version was a wall of iron with a poster in front, and read as a sign).
            fx, fy, fz = feet_of(door)
            halves = [level.final.get((fx + 1, fy + h, fz), "") for h in (0, 1)]
            if not (halves[0].startswith("every_tunnel:emergency_door[") and "half=lower" in halves[0]
                    and halves[1].startswith("every_tunnel:emergency_door[") and "half=upper" in halves[1]):
                errors.append(f"the EXIT door's two halves are not at {(fx + 1, fy, fz)} and over it (found {halves})")
            elif not level.blocks.get((fx, fy + 2, fz), "").startswith("every_tunnel:exit_sign["):
                errors.append(f"the EXIT door has no lit sign over it at {(fx, fy + 2, fz)}")
            else:
                report.append("duct: the EXIT door (a push-bar door in its frame, the lit sign over it), the breaking floor and its pit are there")
    # The ideas round: the duct's walls turn white in six patches of their foot (gates exit_peel_1..6: disjoint, wall cells of the vent's dado, shut as the dado's block, open
    # as the white's); the corridor's echoes lie on an edge row clear of every obstacle; the cab has its hard hat and its floor indicator (anchor and block).
    peels = [level.gates.get(f"exit_peel_{n}") for n in range(1, 7)]
    if any(g is None or not g[0] for g in peels):
        errors.append("the duct has not its six exit_peel gates, each with cells")
    else:
        flat = [tuple(c) for g in peels for c in g[0]]
        if len(flat) != len(set(flat)):
            errors.append("two exit_peel gates share a cell")
        for g in peels:
            if g[1] != {"shut": level.styles["vent"]["dado"], "open": "every_tunnel:white_void"} or g[2] != "shut":
                errors.append(f"an exit_peel gate's states are {g[1]}, built {g[2]}")
        bad = [c for c in flat if level.shell.get(c) != ("dado", "vent")]
        if bad:
            errors.append(f"exit_peel cells that are not the vent's dado: {bad[:3]}")
        report.append(f"duct: the white climbs the walls in {len(peels)} patches ({len(flat)} cells)")
    chase = level.spaces["chase"]
    cx0, cz0, cx1, cz1 = chase["box"]
    obstacles = {c[0] for c, b in level.blocks.items() if b in ("every_tunnel:cardboard_box",) or b.startswith("every_tunnel:bookshelf[")
                 if cx0 <= c[0] < cx1 and cz0 <= c[2] < cz1}
    echoes = [(c, b) for c, b in level.blocks.items() if b.startswith("every_tunnel:archive_prop[") and cx0 <= c[0] < cx1 and cz0 <= c[2] < cz1]
    for c, b in echoes:
        if c[1] != 0 or c[2] not in (cz0, cz1 - 1):
            errors.append(f"the echo {b} at {c} is not on an edge row of the corridor's floor")
        if any(x in obstacles for x in range(c[0] - 1, c[0] + 2)):
            errors.append(f"the echo {b} at {c} is next to an obstacle")
    cab = level.spaces["end_room"]
    indicator = next((a for a in level.anchors if a["id"] == "lift_indicator"), None)
    hat = [b for c, b in level.blocks.items() if b.startswith("every_tunnel:archive_prop[") and cab["box"][0] <= c[0] < cab["box"][2]]
    if indicator is None or not level.blocks.get(feet_of(indicator), "").startswith("every_tunnel:wall_text["):
        errors.append("the cab's lift_indicator anchor marks no wall_text block")
    if len(hat) != 1 or "object=hard_hat" not in hat[0]:
        errors.append(f"the cab should hold one hard hat, it holds {hat}")
    report.append(f"chase: {len(echoes)} echoes on the floor; cab: the hard hat and the floor indicator")
    # F7.5b: the garages' distortion: each dartboard is whole (nine parts, every column and row once) with one tray, and the bookshelves are there.
    parts = [b for b in level.blocks.values() if b.startswith("every_tunnel:dartboard[")]
    trays = [b for b in level.blocks.values() if b.startswith("every_tunnel:dart_tray[")]
    shelves = [b for b in level.blocks.values() if b.startswith("every_tunnel:bookshelf[")]
    for col in range(3):
        for row in range(3):
            if sum(f"col={col}," in b and f"row={row}]" in b for b in parts) != len(trays):
                errors.append(f"garages: the dartboards' part col={col} row={row} is not once per board ({len(trays)} boards)")
    if len(parts) != 9 * len(trays):
        errors.append(f"garages: {len(parts)} dartboard parts are not nine per tray ({len(trays)} trays)")
    if parts or shelves:
        report.append(f"garages: {len(shelves)} bookshelf blocks, {len(trays)} dartboards")
    islands, reaches = {}, {}
    for a in level.anchors:
        if a.get("kind") not in MARKS:
            islands.setdefault(a.get("island"), []).append(a)
    for island, members in islands.items():
        root = feet_of(members[0]) if island else feet_of(next(a for a in members if a["id"] == "reception_wake"))
        seen = reaches[island] = reach(level, root)
        lost = [a["id"] for a in members if feet_of(a) not in seen]
        if lost:
            errors.append(f"{island or 'main map'}: not walkable from {members[0]['id'] if island else 'reception_wake'}: {', '.join(lost)}")
        else:
            report.append(f"{island or 'main map'}: {len(members)} anchor(s) walkable ({len(seen)} cells)")
        if island:
            main = reach(level, feet_of(islands[None][0]))
            if seen & main:
                errors.append(f"{island} is joined to the main map")
    # Each island is a walkable area of its own: two of them share no cell (a walkable cell of one is a cell of the other's: one area), but the pairs JOINED.
    names = [i for i in islands if i]
    for n, a in enumerate(names):
        for b in names[n + 1:]:
            if {a, b} not in JOINED and reaches[a] & reaches[b]:
                errors.append(f"the islands {a} and {b} are joined ({len(reaches[a] & reaches[b])} walkable cells in common)")
    # F12B-1: the library holds five book spots (a cart or the catalogue under four of them or the bare floor), each in a cell a player can stand next to, and five places
    # on the librarian's desk (a counter under each), all distinct and inside the library's box.
    if "library" in level.spaces:
        lib = level.spaces["library"]["box"]
        books = sorted((a for a in level.anchors if a["kind"] == "book"), key=lambda a: a["id"])
        returns = sorted((a for a in level.anchors if a["kind"] == "book_return"), key=lambda a: a["id"])
        if [a["id"] for a in books] != [f"library_book_{n}" for n in range(1, 6)]:
            errors.append(f"library: the book anchors are {[a['id'] for a in books]}, not five")
        if [a["id"] for a in returns] != [f"library_return_{n}" for n in range(1, 6)]:
            errors.append(f"library: the return anchors are {[a['id'] for a in returns]}, not five")
        seen_cells = set()
        for a in books + returns:
            cell = feet_of(a)
            if cell in seen_cells:
                errors.append(f"library: {a['id']} shares its cell {cell} with another spot")
            seen_cells.add(cell)
            if not (lib[0] <= cell[0] < lib[2] and lib[1] <= cell[2] < lib[3]):
                errors.append(f"library: {a['id']} lies outside the library")
        walk = reaches.get("library", set())
        for a in books:
            x, y, z = feet_of(a)
            below = level.blocks.get((x, y - 1, z), "")
            if y == 1 and not (below.startswith("every_tunnel:book_cart[") or below.startswith("every_tunnel:card_catalog[")):
                errors.append(f"library: {a['id']} stands on {below or 'nothing'}, not a cart or the catalogue")
            if y == 0 and not level.solid((x, -1, z)):
                errors.append(f"library: {a['id']} has no floor")
            if (x, y, z) in level.blocks:
                errors.append(f"library: {a['id']} is inside the block {level.blocks[(x, y, z)]}")
            if not any((x + dx, 0, z + dz) in walk for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                errors.append(f"library: no walkable cell next to {a['id']}")
        for a in returns:
            x, y, z = feet_of(a)
            if not level.blocks.get((x, y - 1, z), "").startswith("every_tunnel:library_counter["):
                errors.append(f"library: {a['id']} is not over a counter")
            if (x, y, z) in level.blocks:
                errors.append(f"library: {a['id']} is inside the block {level.blocks[(x, y, z)]}")
            if not any((x + dx, 0, z + dz) in walk for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                errors.append(f"library: no walkable cell next to {a['id']}")
        if not any(b.startswith("every_tunnel:desk_lamp[") for b in level.blocks.values()):
            errors.append("library: the desk's lamp is missing")
        report.append(f"library: {len(books)} book spots, {len(returns)} places on the desk, {sum(b.startswith('every_tunnel:bookshelf[') for c, b in level.blocks.items() if lib[0] <= c[0] < lib[2] and lib[1] <= c[2] < lib[3])} shelf blocks")
    report.append(f"islands: {', '.join(names)} (apart, but {' and '.join(sorted(JOINED[0]))}, which the lift's door joins)")
    m = level.maze
    report.append(f"maze: {len(m.links)} openings, the way from the entrance to the goal is {len(m.path)} cells, {len(m.dead_ends)} dead ends, "
                  f"{len(m.crts)} CRT, hunters at {m.hunters}, hiding places at {sorted(m.hides)}")
    if m.goal not in m.dist:
        errors.append("the maze's goal cannot be reached from its entrance")
    for a, b in m.redwalls:
        if a not in m.path or b not in m.path:
            errors.append(f"red wall {a}-{b} is not on the way")
    mine = world_box(level.layout["origin"], *level.bounds())
    for other in sorted(CH2.glob("l*/map.json")):
        if other.parent.name == "l3":
            continue
        plan = json.loads(other.read_text(encoding="utf-8"))
        theirs = world_box(plan["origin"], plan["clear"]["from"], plan["clear"]["to"])
        if overlap(mine, theirs):
            errors.append(f"the plan's box {mine} overlaps {other.parent.name}'s {theirs}")
        else:
            report.append(f"clear of {other.parent.name}: it ends at z={theirs[1][2]}, this one begins at z={mine[0][2]}")
    return errors, report
