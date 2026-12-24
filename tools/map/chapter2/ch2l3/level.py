"""
Chapter 2, Level 3's map as cells: layout.json's spaces (the hand-placed ones, their mirrored copies and the maze's) turned into air, the shell
around them in the style of the space it belongs to, the decoration (decor.py), and the invisible fill light. Plan coordinates, as Level 2's
(tools/map/chapter2/ch2l2/level.py): x east, z south, y up, every floor at y 0.

What the tool knows of the map once built:
- `air`: cell -> id of the space it belongs to (the first space that has it);
- `shell`: cell -> (role, style) for every cell touching the air that is not air (floor, ceiling, dado, trim, upper): a weighted mix of blocks
  the mod picks from, as Level 2's;
- `blocks`: cell -> block string, what the decoration puts in the air (and over the shell); `gates`; `texts`; `anchors`; `dim`.
"""

import json
from pathlib import Path

import garages
import maze as M

HERE = Path(__file__).resolve().parent
LAYOUT = HERE / "layout.json"
AROUND = [(dx, dy, dz) for dx in (-1, 0, 1) for dy in (-1, 0, 1) for dz in (-1, 0, 1) if dx or dy or dz]
ROLES = ["floor", "ceiling", "dado", "trim", "upper"]
# Blocks a player walks through (they do not stop the way, and do not hold a player up).
SOFT = ("minecraft:lantern", "minecraft:light[", "_carpet", "every_tunnel:wall_text", "every_tunnel:wall_message", "every_tunnel:exit_sign", "every_tunnel:loot_wrench", "every_tunnel:fallen_books", "every_tunnel:dart_tray", "every_tunnel:ceiling_pipe[type=top]")
DIRS = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}


def cell_hash(x, y, z, seed):
    """A well-mixed 32-bit number for a cell and a seed. Kotlin's MapPlan.cellHash is the same function, bit for bit."""
    h = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (seed * 2654435761)
    h &= 0xFFFFFFFF
    h ^= h >> 16
    h = (h * 0x45D9F3B) & 0xFFFFFFFF
    h ^= h >> 16
    h = (h * 0x45D9F3B) & 0xFFFFFFFF
    h ^= h >> 16
    return h


def grid(a, b, spacing):
    """Positions spread over a .. b (inclusive) every `spacing`, centred; at least one."""
    length = b - a + 1
    n = max(1, (length + spacing // 2) // spacing)
    start = a + (length - (n - 1) * spacing - 1) // 2
    return [start + k * spacing for k in range(n)]


def yaw_towards(dx, dz):
    """The yaw of a player looking along (dx, dz): 0 south, 90 west, 180 north, 270 east."""
    return {(0, 1): 0, (-1, 0): 90, (0, -1): 180, (1, 0): 270}[(dx, dz)]


def is_soft(block):
    return any(block.startswith(p) or (p.startswith("_") and block.split("[")[0].endswith(p)) or (p.startswith("waxed") and p in block)
               for p in SOFT)


class Level:
    def __init__(self, layout=None):
        self.layout = layout or json.loads(LAYOUT.read_text(encoding="utf-8"))
        self.seed = self.layout["seed"]
        self.styles = {k: v for k, v in self.layout["styles"].items() if not k.startswith("_")}
        self.maze = M.Maze(self.layout["maze"])
        self.spaces = {}
        axis = self.layout["mirror_axis"]
        for s in self.layout["spaces"]:
            self.add_space(s)
            if "mirror" in s:
                x0, z0, x1, z1 = s["box"]
                m = {k: v for k, v in s.items() if k != "mirror"}
                m.update(s["mirror"])
                m["box"] = [axis - x1, z0, axis - x0, z1]
                self.add_space(m)
        for sid, box in self.maze.spaces():
            self.add_space({"id": sid, "box": box, "height": 4, "style": "archive", "zone": "zone_maze", "nolight": sid.count("_") > 2})
        for s in garages.spaces():  # F7.5: the seven halls of the tesseract (garages.py)
            self.add_space(s)
        self.air = {}
        for s in self.spaces.values():
            x0, z0, x1, z1 = s["box"]
            for x in range(x0, x1):
                for z in range(z0, z1):
                    for y in range(s["floor"], s["floor"] + s["height"]):
                        self.air.setdefault((x, y, z), s["id"])
        self.shell = {}
        for c in sorted(self.air):
            for dx, dy, dz in AROUND:
                n = (c[0] + dx, c[1] + dy, c[2] + dz)
                if n in self.air or n in self.shell:
                    continue
                if (n[0], n[1] + 1, n[2]) in self.air:
                    role, owner = "floor", self.air[(n[0], n[1] + 1, n[2])]
                elif (n[0], n[1] - 1, n[2]) in self.air:
                    role, owner = "ceiling", self.air[(n[0], n[1] - 1, n[2])]
                else:
                    owner = next(self.air[(n[0] + a, n[1] + b, n[2] + d)] for a, b, d in AROUND if (n[0] + a, n[1] + b, n[2] + d) in self.air)
                    s = self.spaces[owner]
                    rel = n[1] - s["floor"]
                    role = "dado" if rel < 2 else "trim" if rel == 2 else "upper"
                self.shell[n] = (role, self.spaces[owner]["style"])
        self.blocks = {}
        self.gates = {}
        self.floor_gate = set()  # cells over air that a gate fills with a solid floor when shut (F9a: the duct's breaking floor), solid for the checks
        self.texts = []
        self.messages = []
        self.raw = {}      # shell cells the garages' own blocks take over (garages.py)
        self.lights = []   # the garages' fluorescent fixtures: cells the level can switch (the plan's "lights")
        self.anchors = [dict(a, pos=list(a["pos"])) for a in self.layout["anchors"]]
        self.problems = []
        import decor
        decor.apply(self)
        garages.apply(self)
        self.dim = []
        self.place_fill_light()
        self.final = dict(self.shell)
        self.final.update(self.raw)
        self.final.update(self.blocks)
        for cells, states, built in self.gates.values():  # a gate is built in its `built` state, as Level 2's
            if states[built] != "minecraft:air":
                for c in cells:
                    self.final[tuple(c)] = states[built]
        for c in self.dim:
            self.final[c] = self.light_block(c)

    def add_space(self, s):
        s = dict(s)
        s.setdefault("floor", 0)
        s.setdefault("height", 4)
        s.setdefault("style", "wood")
        if s["id"] in self.spaces:
            raise ValueError(f"space {s['id']} twice")
        self.spaces[s["id"]] = s

    # --- what the decoration uses -------------------------------------------------------------

    def put(self, c, block, force=False):
        """A block of the decoration at cell c: only into air that nothing else holds, unless `force` (then over the shell too)."""
        if c in self.blocks:
            return False
        if c in self.air or (force and c in self.shell):
            self.blocks[c] = block
            return True
        return False

    def fill(self, x0, y0, z0, x1, y1, z1, block, force=False):
        """The box from (x0, y0, z0) to (x1 - 1, y1 - 1, z1 - 1), far ends left out."""
        for x in range(x0, x1):
            for y in range(y0, y1):
                for z in range(z0, z1):
                    self.put((x, y, z), block, force)

    def text(self, c, block, key, style, offset=0.0):
        if not self.put(c, block, True):
            self.problems.append(f"text {key} at {c}: the cell is not free")
        else:
            entry = {"at": list(c), "text": key, "style": style}
            if offset:
                entry["offset"] = offset
            self.texts.append(entry)

    def message(self, c, facing, key, size, rotation, chalk="white"):
        """A scrawl (a `wall_message` block, drawn in chalk) at cell c, its text facing `facing`, with the lang key `key`; `size` is a line's height in blocks."""
        if not self.put(c, f"every_tunnel:wall_message[facing={facing}]"):
            self.problems.append(f"message {key} at {c}: the cell is not free")
        else:
            self.messages.append({"at": list(c), "text": key, "size": size, "rotation": rotation, "chalk": chalk})

    def anchor(self, id, zone, pos, yaw, kind, **extra):
        self.anchors.append(dict({"id": id, "zone": zone, "pos": list(pos), "yaw": yaw, "kind": kind}, **extra))

    def solid(self, c):
        if c in self.blocks:
            return not is_soft(self.blocks[c])
        return c in self.shell or c in self.floor_gate

    def standable(self, x, y, z):
        return self.solid((x, y - 1, z)) and (x, y, z) in self.air and not self.solid((x, y, z)) and not self.solid((x, y + 1, z))

    def block_of(self, name, **fmt):
        return self.layout["blocks"][name].format(**fmt)

    # --- the fill light ----------------------------------------------------------------------

    def light_block(self, c):
        return f"minecraft:light[level={self.styles[self.spaces[self.air[c]]['style']]['light']['level']}]"

    def place_fill_light(self):
        for s in sorted(self.spaces.values(), key=lambda s: s["id"]):
            if s.get("nolight") or s["id"].startswith("door_"):
                continue
            x0, z0, x1, z1 = s["box"]
            spacing = self.styles[s["style"]]["light"]["spacing"]
            heights = [min(2, s["height"] - 1)] + ([6] if s["height"] >= 8 else [])
            for h in heights:
                for z in grid(z0, z1 - 1, spacing):
                    for x in grid(x0, x1 - 1, spacing):
                        for y in range(s["floor"] + h, s["floor"] + s["height"]):  # the first free cell at or over the height
                            c = (x, y, z)
                            if c in self.air and c not in self.blocks:
                                self.dim.append(c)
                                break
        self.dim = sorted(set(self.dim))

    # --- the plan ----------------------------------------------------------------------------

    def mix_of(self, material):
        role, style = material
        mix = self.styles[style][role]
        return mix if isinstance(mix, list) else [[mix, 1]]

    def mix_seed(self, material):
        role, style = material
        return self.seed * 31 + sorted(self.styles).index(style) * 7 + ROLES.index(role)

    def bounds(self):
        """The box around every cell the plan sets or leaves as air, both corners included."""
        cells = list(self.air) + list(self.final)
        return (tuple(min(c[i] for c in cells) for i in range(3)), tuple(max(c[i] for c in cells) for i in range(3)))

    def zones(self):
        """{zone id: [space ids]} of the spaces that name a zone."""
        out = {}
        for s in self.spaces.values():
            if s.get("zone"):
                out.setdefault(s["zone"], []).append(s["id"])
        return out

    def zone_box(self, zone):
        """A zone's box [x0, y0, z0, x1, y1, z1], both corners in, from its spaces (their floor's blocks to their air's top)."""
        spaces = [self.spaces[sid] for sid in self.zones()[zone]]
        return (min(s["box"][0] for s in spaces), min(s["floor"] for s in spaces) - 1, min(s["box"][1] for s in spaces),
                max(s["box"][2] for s in spaces) - 1, max(s["floor"] + s["height"] for s in spaces) - 1,
                max(s["box"][3] for s in spaces) - 1)


def merge_boxes(blocks):
    """Greedy, as Level 2's generator does: runs along x, then the same runs on the next z, then the same boxes on the next y.
    `blocks` maps cells to any hashable material; returns [((x0, y0, z0), (x1, y1, z1), material)], both corners included."""
    runs = {}
    for (x, y, z), block in sorted(blocks.items(), key=lambda kv: (kv[0][1], kv[0][2], kv[0][0])):
        row = runs.setdefault((y, z), [])
        if row and row[-1][1] == x - 1 and row[-1][2] == block:
            row[-1] = (row[-1][0], x, block)
        else:
            row.append((x, x, block))
    slabs = {}
    for (y, z) in sorted(runs):
        open_boxes = slabs.setdefault(y, [])
        for x0, x1, block in runs[(y, z)]:
            for i, box in enumerate(open_boxes):
                if box[0] == x0 and box[1] == x1 and box[4] == block and box[3] == z - 1:
                    open_boxes[i] = (x0, x1, box[2], z, block)
                    break
            else:
                open_boxes.append((x0, x1, z, z, block))
    out, columns = [], {}
    for y in sorted(slabs):
        for x0, x1, z0, z1, block in slabs[y]:
            key = (x0, x1, z0, z1, block)
            if key in columns and columns[key][1] == y - 1:
                columns[key] = (columns[key][0], y)
            else:
                if key in columns:
                    out.append(((x0, columns[key][0], z0), (x1, columns[key][1], z1), block))
                columns[key] = (y, y)
    for (x0, x1, z0, z1, block), (y0, y1) in columns.items():
        out.append(((x0, y0, z0), (x1, y1, z1), block))
    return sorted(set(out), key=lambda f: (f[0][1], f[0][2], f[0][0], str(f[2])))
