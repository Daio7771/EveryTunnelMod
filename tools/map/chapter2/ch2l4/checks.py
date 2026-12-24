"""
Chapter 2, Level 4's map checks (generate.py runs them first and writes nothing if one fails):

- the decoration put everything it meant to (a block that would land in a taken cell is an error);
- every anchor stands on a block that holds a player up with room to stand in, is inside the zone it names, and every zone is named by a space;
- every anchor can be walked to from the `start` anchor (the big door open, over steps of one block up or down): the dock, the offices, the
  warehouse, the stairs and the bunker's stub are one connected map;
- no two spaces overlap (their air would be one air);
- nowhere does the outside show: from the air of the level, through every block that does not fill its cell or has clear pixels (glass, a sign or a keypad set into a wall)
  and with every gate open or shut, one never comes to a cell the plan leaves empty (`outside`);
- what hangs on a wall has a whole block behind it, never a doorway or a gate, and no doorway is blocked by furniture (`doorways`);
- a camera's anchor (kind `camera`, the cinematics') is in free air;
- the box the plan empties does not touch the box of any other level of the chapter, as installed in the mod's resources.
"""

import json
import re
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[4]
CH2 = ROOT / "src" / "main" / "resources" / "data" / "every_tunnel" / "ch2"
OWN = "l4"
ROLES = ("floor", "ceiling", "dado", "trim", "upper")
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "every_tunnel"
SIDES = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
FACING = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0)}
VANILLA_WHOLE = ("smooth_stone", "iron_block")  # and any concrete; every other vanilla block of the plan counts as see-through
# What hangs on the wall behind it (the side opposite to where it faces).
ON_WALLS = {"alarm_light", "blood_splatter", "diploma", "fire_extinguisher", "first_aid_box", "fuse_holder", "house_portrait", "house_valve", "house_window",
            "key_rack", "keypad", "lounge_painting", "note_board", "time_clock", "wall_clock", "wall_pipes", "wall_sheet", "wall_speaker", "wall_text", "whiteboard"}
# Furniture meant to stand at a doorway: the first and the last stepping stone over the living room's floor.
AT_DOORWAYS = {(69, -10, 121), (77, -10, 112)}


# The kinds of anchor nobody stands at.
MARKS = ("rowan", "prop", "camera", "outside")


def feet_of(a):
    px, py, pz = a["pos"]
    return (int(px // 1), int(py // 1), int(pz // 1))


def reach(level, start):
    seen, queue = {start}, [start]
    for x, y, z in queue:
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for dy in (0, 1, -1):
                n = (x + dx, y + dy, z + dz)
                if n not in seen and level.standable(*n):
                    seen.add(n)
                    queue.append(n)
    return seen


def overlapping(level):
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


def name_of(block):
    return block.split("[")[0].split(":")[1]


class Whole:
    """Which blocks hide what is behind them: whole cubes with no clear pixel, from the mod's own models and textures."""

    def __init__(self, level):
        self.level, self.known = level, {}

    def __call__(self, material):
        if isinstance(material, tuple):
            return all(self(m) for m, _ in self.level.mix_of(material))
        key = material.split("[")[0]
        if key not in self.known:
            self.known[key] = self.look(key)
        return self.known[key]

    def look(self, key):
        space, name = key.split(":")
        if space == "minecraft":
            return name in VANILLA_WHOLE or name.endswith("_concrete")
        file = ASSETS / "blockstates" / f"{name}.json"
        if not file.is_file():
            return True  # another check says it
        for model in set(re.findall(r'"model":\s*"([^"]+)"', file.read_text(encoding="utf-8"))):
            if not model.startswith("every_tunnel:"):
                return False
            m = json.loads((ASSETS / "models" / f"{model.split(':')[1]}.json").read_text(encoding="utf-8"))
            if "elements" in m or not str(m.get("parent", "")).split("/")[-1].startswith("cube"):
                return False
            for t in m.get("textures", {}).values():
                if t.startswith("every_tunnel:"):
                    with Image.open(ASSETS / "textures" / f"{t.split(':')[1]}.png") as img:
                        if img.convert("RGBA").getchannel("A").getextrema()[0] < 255:
                            return False
        return True


def outside(level, whole):
    """{cell: what is in it} for the cells the outside shows through, seen from the level's air with every gate open (a shut one only hides more); the
    ending's night gate (`garage_night`) excepted: opening it is showing the outside."""
    final = dict(level.final)
    for cells in (cells for gid, (cells, _, _) in level.gates.items() if gid != "garage_night"):
        for c in cells:
            final[tuple(c)] = "minecraft:air"
    for c in level.air:
        final.setdefault(c, "minecraft:air")
    queue = [c for c in level.air if not whole(final[c])]
    seen, holes = set(queue), {}
    for c in queue:
        for d in SIDES:
            n = (c[0] + d[0], c[1] + d[1], c[2] + d[2])
            if n in seen:
                continue
            if n not in final:
                holes[c] = final[c]
            elif not whole(final[n]):
                seen.add(n)
                queue.append(n)
    return holes


def doorways(level, whole):
    """What is wrong at the doors: things hung on no wall, and furniture in or right in front of a doorway."""
    out = []
    gates = {tuple(c) for cells, _, _ in level.gates.values() for c in cells}
    for c, block in sorted(level.blocks.items()):
        facing = re.search(r"facing=(north|south|east|west)", block)
        if not block.startswith("every_tunnel:") or name_of(block) not in ON_WALLS or not facing:
            continue
        d = FACING[facing[1]]
        behind = (c[0] - d[0], c[1] - d[1], c[2] - d[2])
        if behind in gates or not whole(level.final.get(behind, "minecraft:air")):
            out.append(f"{name_of(block)} at {c}: no wall behind it, at {behind}" + (" (a door)" if behind in gates else ""))
    for s in level.spaces.values():
        if not s["id"].startswith("door_"):
            continue
        x0, z0, x1, z1 = s["box"]
        cells = {(x, z) for x in range(x0, x1) for z in range(z0, z1)}
        front = {(x + dx, z + dz) for x, z in cells for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))} | cells
        for x, z in sorted(front):
            for y in (s["floor"], s["floor"] + 1):
                c = (x, y, z)
                if c in level.air and c not in gates and c in level.blocks and level.solid(c) and c not in AT_DOORWAYS:
                    out.append(f"{level.blocks[c]} at {c}: in the way of {s['id']}")
    return out


def run(level):
    """([errors], [report lines])."""
    errors, report = list(level.problems), []
    for a, b, cells in overlapping(level):
        errors.append(f"the spaces {a} and {b} overlap in {cells} cells: their air is one air")
    report.append("spaces: none overlaps another")
    whole = Whole(level)
    holes = outside(level, whole)
    errors += [f"the outside shows through {block} at {c}" for c, block in sorted(holes.items())[:20]]
    if len(holes) > 20:
        errors.append(f"the outside shows through {len(holes)} cells in all")
    errors += doorways(level, whole)
    report.append("walls: the outside shows nowhere; nothing hangs on a doorway or blocks one")
    zones = level.zones()
    boxes = {z: level.zone_box(z) for z in zones}
    ids = set()
    for a in level.anchors:
        if a["id"] in ids:
            errors.append(f"anchor {a['id']} twice")
        ids.add(a["id"])
        px, py, pz = a["pos"]
        feet = feet_of(a)
        if a.get("kind") == "camera" and level.final.get(feet, "minecraft:air").split("[")[0] not in ("minecraft:air", "minecraft:light"):
            errors.append(f"anchor {a['id']}: the camera is inside a block at {feet}")
        if a.get("kind") not in MARKS and not level.standable(*feet):
            errors.append(f"anchor {a['id']}: no floor or no room to stand at {feet}")
        if a.get("kind") == "outside":  # the ending's yard: under the open sky, outside every zone and reached only by its scene
            if not (level.final.get((feet[0], feet[1] - 1, feet[2])) and level.final.get(feet, "minecraft:air") == "minecraft:air"):
                errors.append(f"anchor {a['id']}: no floor or no room to stand at {feet}")
            continue
        box = boxes.get(a.get("zone"))
        if box is None:
            errors.append(f"anchor {a['id']}: its zone {a.get('zone')} does not exist")
        elif not all(box[i] <= (px, py, pz)[i] < box[i + 3] + 1 for i in range(3)):
            errors.append(f"anchor {a['id']}: outside {a['zone']} {box}")
    start = next((a for a in level.anchors if a["id"] == "start"), None)
    if start is None:
        errors.append("no `start` anchor")
    else:
        seen = reach(level, feet_of(start))
        for a in level.anchors:
            if a.get("kind") not in MARKS and feet_of(a) not in seen:
                errors.append(f"anchor {a['id']} cannot be walked to from start")
        report.append(f"reach: {len(seen)} cells can be walked from start; {sum(feet_of(a) in seen for a in level.anchors)} of {len(level.anchors)} anchors among them")
    assets = ROOT / "src" / "main" / "resources" / "assets" / "every_tunnel"
    ours = sorted({b.split(":")[1].split("[")[0] for b in list(level.final.values()) if isinstance(b, str) and b.startswith("every_tunnel:")}
                  | {m[0].split(":")[1] for style in level.styles.values() for role in ROLES for m in
                     (style[role] if isinstance(style[role], list) else [[style[role], 1]]) if m[0].startswith("every_tunnel:")})
    for name in ours:
        if not (assets / "blockstates" / f"{name}.json").is_file():
            errors.append(f"block every_tunnel:{name}: no blockstate (run tools/blocks/common/generate.py)")
    lang = {loc: json.loads((ROOT / "tools" / "lang" / "src" / "chapter2" / f"{loc}.json").read_text(encoding="utf-8")) for loc in ("en_us", "es_es")}
    for t in level.texts:
        for loc, names in lang.items():
            if t["text"] not in names:
                errors.append(f"text {t['text']}: not in tools/lang/src/chapter2/{loc}.json")
    report.append(f"assets: {len(ours)} blocks of the mod have a blockstate; {len(level.texts)} texts in English and Spanish")
    lo, hi = level.bounds()
    ox, oy, oz = level.layout["origin"]
    mine = ((ox + lo[0], oy + lo[1], oz + lo[2]), (ox + hi[0], oy + hi[1], oz + hi[2]))
    for f in sorted(CH2.glob("*/map.json")):
        if f.parent.name == OWN:
            continue
        clear = json.loads(f.read_text(encoding="utf-8"))["clear"]
        other = (tuple(clear["from"]), tuple(clear["to"]))
        if all(mine[0][i] <= other[1][i] and other[0][i] <= mine[1][i] for i in range(3)):
            errors.append(f"the plan's box {mine} touches {f.parent.name}'s {other}")
    report.append(f"world box {mine[0]} .. {mine[1]}: clear of the other levels")
    return errors, report
