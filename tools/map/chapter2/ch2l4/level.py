"""
Chapter 2, Level 4's map as cells (phase F1): layout.json's spaces (and the stairs it builds) turned into air, the shell around them in the style of
the space it belongs to, the raised platform and the big props, the invisible fill light. Plan coordinates, as Level 3's
(tools/map/chapter2/ch2l3/level.py): x east, z south, y up, the dock's floor at y 0.

What the tool knows of the map once built: `air` (cell -> id of the space), `shell` (cell -> (role, style)), `blocks` (what the decoration puts in the
air), `gates`, `texts`, `messages`, `anchors`, `dim` (fill light). Not yet here (F1 step 2): the decoration proper (lamps, containers, signs).
"""

import json
import random
from pathlib import Path

import offices

HERE = Path(__file__).resolve().parent
LAYOUT = HERE / "layout.json"
AROUND = [(dx, dy, dz) for dx in (-1, 0, 1) for dy in (-1, 0, 1) for dz in (-1, 0, 1) if dx or dy or dz]
ROLES = ["floor", "ceiling", "dado", "trim", "upper"]
WINDOW_Y0, WINDOW_Y1 = 8, 11   # the strip of windows in the docks' walls (the dock's ceiling is at 14)
WINDOW_PITCH = 4               # a pillar of wall where the position along the wall is a multiple of this
SOFT = ("minecraft:lantern", "minecraft:chain", "minecraft:light[", "_carpet", "every_tunnel:wall_text", "every_tunnel:fluorescent_light",
        "every_tunnel:blood_splatter", "every_tunnel:wall_speaker", "every_tunnel:floor_cable", "every_tunnel:drag_trail", "every_tunnel:wall_pipes")


def grid(a, b, spacing):
    """Positions spread over a .. b (inclusive) every `spacing`, centred; at least one."""
    length = b - a + 1
    n = max(1, (length + spacing // 2) // spacing)
    start = a + (length - (n - 1) * spacing - 1) // 2
    return [start + k * spacing for k in range(n)]


def is_soft(block):
    return any(block.startswith(p) or (p.startswith("_") and block.split("[")[0].endswith(p)) for p in SOFT)


class Level:
    def __init__(self, layout=None):
        self.layout = layout or json.loads(LAYOUT.read_text(encoding="utf-8"))
        self.seed = self.layout["seed"]
        self.styles = {k: v for k, v in self.layout["styles"].items() if not k.startswith("_")}
        self.spaces = {}
        for s in self.layout["spaces"]:
            self.add_space(s)
        st = self.layout["stairs"]
        for k in range(1, st["steps"] + 1):  # one step a block of run, a block of drop
            self.add_space({"id": f"step_{k:02d}", "box": [st["x"][0], st["z0"] + k - 1, st["x"][1], st["z0"] + k], "floor": -k, "height": st.get("height", 4),
                            "style": st["style"], "zone": st["zone"]})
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
        self.texts = []
        self.messages = []
        self.lights = []  # the fluorescent fixtures the level can switch
        self.anchors = [dict(a, pos=list(a["pos"])) for a in self.layout["anchors"]]
        self.problems = []
        self.decorate()
        self.dim = []
        self.place_fill_light()
        self.final = dict(self.shell)
        self.final.update(self.blocks)
        for cells, states, built in self.gates.values():
            if states[built] != "minecraft:air":
                for c in cells:
                    self.final[tuple(c)] = states[built]
        for c in self.dim:
            self.final[c] = self.light_block(c)

    def add_space(self, s):
        s = dict(s)
        s.setdefault("floor", 0)
        s.setdefault("height", 4)
        s.setdefault("style", "dock")
        if s["id"] in self.spaces:
            raise ValueError(f"space {s['id']} twice")
        self.spaces[s["id"]] = s

    # --- what the decoration uses ---------------------------------------------------------------

    def put(self, c, block, force=False):
        if c in self.blocks:
            return False
        if c in self.air or (force and c in self.shell):
            self.blocks[c] = block
            return True
        return False

    def fill(self, x0, y0, z0, x1, y1, z1, block):
        """The box from (x0, y0, z0) to (x1 - 1, y1 - 1, z1 - 1), far ends left out."""
        for x in range(x0, x1):
            for y in range(y0, y1):
                for z in range(z0, z1):
                    if not self.put((x, y, z), block):
                        self.problems.append(f"block at {(x, y, z)} is not free air")

    def solid(self, c):
        if c in self.blocks:
            return not is_soft(self.blocks[c])
        return c in self.shell

    def standable(self, x, y, z):
        return self.solid((x, y - 1, z)) and (x, y, z) in self.air and not self.solid((x, y, z)) and not self.solid((x, y + 1, z))

    def block_of(self, name):
        return self.layout["blocks"][name]

    def decorate(self):
        """F1 steps 1 and 2: the crane's platform, the trucks, the containers and the racking, the safety lines, the lamps, the offices' furniture and fixtures,
        the signs, and the gates of the big door."""
        b = self.block_of
        p = self.layout["platform"]
        x0, z0, x1, z1 = p["box"]
        self.fill(x0, 0, z0, x1, p["height"], z1, b("platform"))
        for k in range(1, p["height"]):  # steps up the west side: 1, 2, 3 blocks high, going west
            self.fill(x0 - k, 0, z0, x0 - k + 1, p["height"] - k, z1, b("platform"))
        for prop in self.layout["props"]:
            bx0, bz0, bx1, bz1 = prop["box"]
            self.fill(bx0, prop["y"][0], bz0, bx1, prop["y"][1], bz1, b(prop["block"]))
        for c in self.layout["containers"]:
            bx0, bz0, bx1, bz1 = c["box"]
            for t, colour in enumerate(c["tiers"]):
                self.fill(bx0, 3 * t, bz0, bx1, 3 * t + 3, bz1, b(f"container_{colour}"))
        for xa, xb, z in self.layout["lines"]:  # the dock's safety lines, east-west, set into the floor
            for x in range(xa, xb + 1):
                if (x, 0, z) in self.air:
                    self.put((x, -1, z), b("line"), True)
        offices.decorate(self)
        self.windows()
        self.task_props()
        self.hook()
        self.chamber()
        self.arena()
        self.pipes()
        self.yard()
        for sid in ("dock1", "dock2", "warehouse", "passage"):  # a tube light on chains from the ceiling every nine blocks
            s = self.spaces[sid]
            sx0, sz0, sx1, sz1 = s["box"]
            top = s["floor"] + s["height"]
            for z in grid(sz0, sz1 - 1, 9):
                for x in grid(sx0, sx1 - 1, 9):
                    for y in range(top - 4, top):
                        self.put((x, y, z), b("chain"))
                    if self.put((x, top - 5, z), b("fluorescent")):  # a tube light on its chains: the fuses (Phase 3) switch them
                        self.lights.append([x, top - 5, z])
        s = self.spaces["studio"]  # Phase 8: its own tubes on chains, lit (the fight makes them stutter); not the fuses'
        sx0, sz0, sx1, sz1 = s["box"]
        top = s["floor"] + s["height"]
        for z in grid(sz0, sz1 - 1, 8):
            for x in grid(sx0, sx1 - 1, 8):
                for y in range(top - 3, top):
                    self.put((x, y, z), b("chain"))
                self.put((x, top - 4, z), b("fluorescent"))
        for s in self.spaces.values():  # fluorescent fixtures in the offices' ceilings
            if s["style"] != "office" or s["id"].startswith(("door_", "step_", "tesseract")):
                continue
            sx0, sz0, sx1, sz1 = s["box"]
            y = s["floor"] + s["height"] - 1
            for z in grid(sz0, sz1 - 1, 6):
                for x in grid(sx0, sx1 - 1, 6):
                    if self.put((x, y, z), b("fluorescent")):
                        self.lights.append([x, y, z])
        for sign in self.layout["signs"]:
            key = f"every_tunnel.ch2.l4.{sign['id']}"
            c = tuple(sign["at"])
            if not self.put(c, b("text").format(facing=sign["facing"]), True):
                self.problems.append(f"sign {sign['id']} at {c}: the cell is not free")
            else:
                self.texts.append({"at": list(c), "text": key, "style": sign["style"]})
        door = self.spaces["dock_door"]
        zs = list(range(door["box"][1], door["box"][3]))
        half = len(zs) // 2
        for gid, part in (("dock_door_a", zs[:half]), ("dock_door_b", zs[half:])):
            cells = [[door["box"][0], y, z] for y in range(door["height"]) for z in part]
            self.gates[gid] = (cells, {"shut": b("gate"), "open": "minecraft:air"}, "shut")
        for gid in ("bunker_door", "garage_door"):  # Phase 4 and 14: the way down to the bunker (shut until the director has fallen), the garage's rolling shutter
            g = self.layout["gates"][gid]
            if "space" in g:
                sp = self.spaces[g["space"]]
                gx0, gz0, gx1, gz1 = sp["box"]
                cells = [[x, y, z] for y in range(sp["floor"], sp["floor"] + sp["height"]) for z in range(gz0, gz1) for x in range(gx0, gx1)]
                for x, y, z in cells:  # the night behind it, where it opens: black, not the wall of the plan
                    for k in range(1, g.get("night_depth", 1) + 1):
                        self.put((x, y, gz0 - k), b("night"), True)
            else:
                gx0, gz0, gx1, gz1 = g["box"]
                cells = [[x, y, z] for y in range(g["height"]) for z in range(gz0, gz1) for x in range(gx0, gx1)]
            self.gates[gid] = (cells, {"shut": b(g["block"]), "open": "minecraft:air"}, "shut")
        for gid, g in self.layout["house_gates"].items():  # Phase 5: the doors of Rowan's house
            if gid.startswith("_"):
                continue
            gx0, gz0, gx1, gz1 = g["box"]
            cells = [[x, y, z] for y in range(*g["y"]) for z in range(gz0, gz1) for x in range(gx0, gx1)]
            self.gates[gid] = (cells, {"shut": b("house_door"), "open": "minecraft:air"}, g["initial"])
        for c, (role, style) in self.shell.items():  # Phase 5: the house's walls are panelled along the floor
            if role == "dado" and style.startswith("house") and c[1] == self.spaces["house_hall"]["floor"]:
                self.put(c, "every_tunnel:house_wainscot", True)
        boards = self.layout["boards"]
        for bx0, bz0, bx1, bz1 in boards["rects"]:  # the worn boards of the living room, set into its floor
            for x in range(bx0, bx1):
                for z in range(bz0, bz1):
                    self.put((x, boards["floor"], z), b("creaky_board"), True)
        for f in self.layout["fixtures"]:  # blocks at a cell, the shell's included (the bunker door's keypad, light and stripes)
            c = tuple(f["at"])
            block = b(f["block"]) if f.get("palette") else f["block"]
            if not self.put(c, block, True):
                self.problems.append(f"fixture at {c}: the cell is taken")
        self.cabin()

    def cabin(self):
        """Phase 14: the crane's control cabin on the north edge of its platform (the side that looks at the hook): a glazed booth (a dado of grey concrete on the other three
        sides, glass down to the floor on the north one, posts at the corners), a roof, the door in the west wall, one desk along the north glass with the crane's panel,
        horn and garage button (task props) and a monitor at each end, a rack of servers on the east side and a chair."""
        b = self.block_of
        c = self.layout["cabin"]
        x0, z0, x1, z1 = c["box"]
        y0, h = c["y"], c["wall_height"]
        door = c["door"]
        for x in range(x0, x1):
            for z in range(z0, z1):
                edge_x, edge_z = x in (x0, x1 - 1), z in (z0, z1 - 1)
                if not (edge_x or edge_z):
                    self.put((x, y0 + h, z), b("cabin_roof"))
                    continue
                self.put((x, y0 + h, z), b("cabin_roof"))
                for y in range(y0, y0 + h):
                    if x == door["x"] and z in door["z"] and y < y0 + 2:
                        continue  # the doorway: two blocks high
                    corner = edge_x and edge_z
                    dado = y == y0 and z != z0  # the north wall (z0) is glass down to the floor
                    self.put((x, y, z), b("cabin_frame") if corner or dado else b("cabin_glass"))
        desk = c["desk"]
        dx0, dx1 = desk["x"]
        cells = [(x, desk["z"]) for x in range(dx0, dx1 + 1)]
        step = (-1, 0)  # for a desk facing south, as offices.py's LEFT
        for x, z in cells:
            left = (x + step[0], z) in cells
            right = (x - step[0], z) in cells
            self.put((x, y0, z), f"every_tunnel:office_desk[facing={desk['facing']},left={str(left).lower()},right={str(right).lower()}]")
        for x, block in desk["on"].items():
            self.put((int(x), y0 + 1, desk["z"]), block)
        r = c["racks"]
        for z in r["z"]:
            self.put((r["x"], y0, z), f"every_tunnel:server_rack[facing={r['facing']},up=true,down=false]")
            self.put((r["x"], y0 + 1, z), f"every_tunnel:server_rack[facing={r['facing']},up=false,down=true]")
        self.put(tuple(c["chair"]["at"]), c["chair"]["block"])
        for x, z in c["lamps"]:  # tube lights under the roof: the dock's fuses switch them with the rest
            if self.put((x, y0 + h - 1, z), b("fluorescent")):
                self.lights.append([x, y0 + h - 1, z])

    def hook(self):
        """Phase 4: the crane's hook over the dock floor: a chain from the ceiling down to a heavy block, and a hazard-striped square on the floor under it (the container falls
        on the square; the anchor `crane_hook` is its middle)."""
        h = self.layout["hook"]
        b = self.block_of
        hx, hz = h["at"]
        r = h["radius"]
        top = self.spaces["dock1"]["floor"] + self.spaces["dock1"]["height"]
        for y in range(h["hook_y"] + 1, top):
            self.put((hx, y, hz), b("chain"))
        if not self.put((hx, h["hook_y"], hz), b("hook_block")):
            self.problems.append(f"hook at {(hx, hz)}: the cell is not free")
        for x in range(hx - r, hx + r + 1):
            for z in range(hz - r, hz + r + 1):
                if max(abs(x - hx), abs(z - hz)) == r:  # the ring, alternating yellow and black
                    self.put((x, -1, z), b("hazard_a") if (x + z) % 2 == 0 else b("hazard_b"), True)

    def chamber(self):
        """Phase 7: the conservation chamber's broken capsule (a round base, a jagged ring of glass mostly gone on the side the player comes from, a metal
        cap up at the ceiling), the machines and desks along its walls, the cables across the floor and what leaked out. The anchor `capsule` is its
        middle, on top of the base; the player's way through (z 112 to 114) goes round it."""
        cx, cz = self.layout["chamber"]["capsule"]
        y = self.spaces["chamber"]["floor"]
        ring = {}  # (dx, dz) of the ring from the middle -> how high its glass still stands
        heights = {"north": (4, 4, 3, 2), "east": (4, 4, 4, 4), "south": (1, 3, 2, 4), "west": (1, 0, 0, 2)}
        for i, d in enumerate((-2, -1, 0, 1)):
            ring[(d, -3)] = heights["north"][i]
            ring[(2, d)] = heights["east"][i]
            ring[(d, 2)] = heights["south"][i]
            ring[(-3, d)] = heights["west"][i]
        cells = [(dx, dz) for dx in range(-3, 3) for dz in range(-3, 3) if not (dx in (-3, 2) and dz in (-3, 2))]
        for dx, dz in cells:
            edge = (dx, dz) in ring
            self.put((cx + dx, y, cz + dz), "every_tunnel:hazard_steel" if edge else "every_tunnel:metal_panel")
            self.put((cx + dx, y + 5, cz + dz), "every_tunnel:metal_panel")
            for level in range(ring.get((dx, dz), 0)):
                self.put((cx + dx, y + 1 + level, cz + dz), "every_tunnel:factory_glass")
        for dx, dz, pattern in ((-1, 0, 0), (0, -1, 2), (0, 1, 1)):  # inside, on the capsule's floor
            self.put((cx + dx, y + 1, cz + dz), f"every_tunnel:puddle[pattern={pattern}]")
        for dx, dz, pattern in ((-4, 0, 1), (-4, -2, 3), (-5, -1, 0), (-4, 2, 2), (-6, 1, 3), (1, 3, 0)):
            self.put((cx + dx, y, cz + dz), f"every_tunnel:puddle[pattern={pattern}]")
        x0, z0, x1, z1 = self.spaces["chamber"]["box"]
        for z in range(z0, cz - 3):  # cables from the capsule to the north wall's machines
            self.put((cx - 1, y, z), "every_tunnel:floor_cable[axis=z]")
            self.put((cx + 1, y, z), "every_tunnel:floor_cable[axis=z]")
        for x in range(cx + 3, x1 - 2):  # and one to the east
            self.put((x, y, cz - 2), "every_tunnel:floor_cable[axis=x]")
        for x in (cx - 4, cx - 3, cx - 2, cx + 2, cx + 3, cx + 4):  # the machines that fed him
            self.put((x, y, z0), "every_tunnel:server_rack[facing=south,up=true,down=false]")
            self.put((x, y + 1, z0), "every_tunnel:server_rack[facing=south,up=false,down=true]")
        for x, z, facing, on in ((cx - 7, z0, "south", "lab_monitor"), (cx + 6, z1 - 1, "north", "lab_monitor")):  # two desks
            self.put((x, y, z), f"every_tunnel:office_desk[facing={facing},left=false,right=true]")
            self.put((x + 1, y, z), f"every_tunnel:office_desk[facing={facing},left=true,right=false]")
            self.put((x + 1, y + 1, z), f"every_tunnel:{on}[facing={facing}]")

    def pipes(self):
        """Pipes along the side walls of the bunker's hall, only where there is a wall behind them."""
        s = self.spaces["bunker_hall"]
        x0, z0, x1, z1 = s["box"]
        for z in range(z0, z1):
            for x, behind, facing in ((x0, x0 - 1, "east"), (x1 - 1, x1, "west")):
                c = (x, s["floor"] + 3, z)
                if (behind, c[1], z) in self.shell:
                    self.put(c, f"every_tunnel:wall_pipes[facing={facing}]")

    def arena(self):
        """Phase 8's studio, a laboratory's arena: Rowan's glazed and lit booth over the north wall (they are seen through it), a ring painted on the floor,
        what earlier tests left behind (blood on the floor, the walls and the columns) and the horns their voice comes out of. The columns are
        props of the layout."""
        x0, z0, x1, z1 = self.spaces["studio"]["box"]
        floor = self.spaces["studio"]["floor"]
        booth = self.spaces["rowan_booth"]
        bx0, bz0, bx1, bz1 = booth["box"]
        by = booth["floor"]
        for x in range(bx0, bx1):  # the window, in the wall between the booth and the studio, and its frame
            for y in range(by, by + 5):
                edge = x in (bx0, bx1 - 1) or y in (by, by + 4)
                self.put((x, y, bz1), "every_tunnel:metal_panel" if edge else "every_tunnel:factory_glass", True)
        for x in (bx0 + 3, bx1 - 4):
            self.put((x, by + booth["height"] - 1, bz0 + 2), "minecraft:light[level=13]")
        for x in (bx0 + 3, bx0 + 9):  # a desk with a screen at each side of where they stand
            self.put((x, by, bz0), "every_tunnel:office_desk[facing=south,left=false,right=true]")
            self.put((x + 1, by, bz0), "every_tunnel:office_desk[facing=south,left=true,right=false]")
            self.put((x, by + 1, bz0), "every_tunnel:lab_monitor[facing=south]")
        for x in range(x0, x1):  # the ring
            for z in range(z0, z1):
                if 8.4 <= ((x + 0.5 - 165.0) ** 2 + (z + 0.5 - 112.0) ** 2) ** 0.5 < 9.4:
                    self.put((x, floor - 1, z), "every_tunnel:hazard_steel", True)
        trails = ((154, 110), (155, 110), (156, 111), (157, 111), (158, 111), (168, 108), (169, 108), (169, 109), (174, 115), (175, 116), (175, 117),
                  (161, 120), (162, 121), (163, 121), (171, 101), (156, 106), (170, 114), (153, 118))
        for n, (x, z) in enumerate(trails):
            self.put((x, floor, z), f"every_tunnel:drag_trail[facing=up,pattern={n % 3}]")
        splatters = ((159, 1, z0, "south"), (171, 2, z0, "south"), (155, 1, z1 - 1, "north"), (170, 2, z1 - 1, "north"),
                     (x1 - 1, 1, 103, "west"), (x1 - 1, 2, 120, "west"), (x0, 1, 105, "east"), (x0, 2, 119, "east"),
                     (156, 1, 106, "south"), (172, 1, 117, "north"), (163, 1, 108, "west"), (166, 2, 116, "east"))
        for x, up, z, facing in splatters:
            self.put((x, floor + up, z), f"every_tunnel:blood_splatter[facing={facing}]")
        for x, z, facing in ((154, z0, "south"), (176, z0, "south"), (157, z1 - 1, "north"), (175, z1 - 1, "north"),
                             (x1 - 1, 107, "west"), (x1 - 1, 116, "west")):
            self.put((x, floor + 5, z), f"every_tunnel:wall_speaker[facing={facing}]")

    def task_props(self):
        """The things the dock's tasks are done on (Phase 3): each is a block (or none: a block the map already has) at a cell, and an anchor of kind `prop` called by its id,
        at the middle of that cell, which is how the mod finds it (`Ch2L4Dock`). The blocks are the plan's own state; what the player has done puts them right (taken, filled)."""
        for prop in self.layout["task_props"]:
            c = tuple(prop["at"])
            if prop.get("block"):
                self.put(c, prop["block"].format(**{}) if "{" in prop["block"] else prop["block"])
                if self.blocks.get(c) != prop["block"]:
                    self.problems.append(f"task prop {prop['id']} at {c}: the cell is not free")
            elif c not in self.blocks:
                self.problems.append(f"task prop {prop['id']} at {c}: no block there for it")
            zone = self.spaces[self.air[c]].get("zone") if c in self.air else None
            if zone is None:
                zone = self.spaces[self.air[(c[0], 0, c[2])]].get("zone") if (c[0], 0, c[2]) in self.air else None
            if zone is None:
                self.problems.append(f"task prop {prop['id']} at {c}: not in a zone")
                continue
            self.anchors.append({"id": prop["id"], "zone": zone, "pos": [c[0] + 0.5, c[1], c[2] + 0.5], "yaw": 0, "kind": "prop", "_doc": prop.get("_doc", "")})

    def yard(self):
        """The game's ending (Ch2L4Exit): outside dock 1's garage door, the fenced yard where the police wait and the road out, under the open sky. Nothing of it is
        seen in play: the black behind the shutter is a gate of its own (`garage_night`), which only the ending opens."""
        g = self.layout["yard"]
        b = self.block_of
        garage = self.spaces["garage_door"]
        gx0, gz0, gx1, _ = garage["box"]
        night = [[x, y, gz0 - 1] for y in range(garage["height"]) for x in range(gx0, gx1)]
        self.gates["garage_night"] = (night, {"shut": b("night"), "open": "minecraft:air"}, "shut")
        rng = random.Random(self.seed + 97)

        def lay(c, block):  # outside the plan: wherever nothing of the building is
            if c not in self.air and c not in self.shell and c not in self.blocks:
                self.blocks[c] = block

        x0, z0, x1, z1 = g["ground"]
        fx0, fz0, fx1, fz1 = g["fence"]
        rx0, rx1 = g["road"]
        middle = (rx0 + rx1) // 2
        cx0, cz0, cx1, cz1 = g["cross_road"]
        cross_middle = (cz0 + cz1) // 2
        woods = g["woods"]

        def in_wood(x, z):
            return any(a <= x < c and d <= z < e for a, d, c, e in woods)

        for x in range(x0, x1):
            for z in range(z0, z1):
                if cx0 <= x < cx1 and cz0 <= z < cz1:
                    block = b("road_line") if z == cross_middle and x % 4 < 2 and x < rx0 else b("road")
                elif rx0 <= x < rx1 and z >= cz0:
                    block = b("road_line") if x == middle and z % 4 < 2 and z >= cz1 else b("road")
                elif fx0 <= x < fx1 and fz0 <= z < fz1:
                    block = b("paving")
                else:
                    block = b("dirt") if rng.random() < 0.16 else b("grass")
                lay((x, -1, z), block)
                if block in (b("grass"), b("dirt")) and not (fx0 <= x < fx1 and fz0 <= z < fz1) and not in_wood(x, z) and rng.random() < 0.11:
                    for y in range(2 if rng.random() < 0.3 else 1):  # a bush
                        lay((x, y, z), "minecraft:oak_leaves[persistent=true]")
        # The wood: a thick belt of leaves taller than anything far off, ragged in front and backed by solid trunks at the ground's edge.
        for wx0, wz0, wx1, wz1 in woods:
            for x in range(wx0, wx1):
                for z in range(wz0, wz1):
                    if x == x0 or z == z0:
                        for y in range(9):
                            lay((x, y, z), "minecraft:spruce_log")
                    front = (wz1 - 1 == z and wz0 == z0) or (wx1 - 1 == x and wx0 == x0)
                    height = 2 + rng.randrange(7) if front else 7 + rng.randrange(5)
                    leaves = "spruce" if rng.random() < 0.7 else "dark_oak"
                    for y in range(height):
                        lay((x, y, z), f"minecraft:{leaves}_leaves[persistent=true]")
        for x in range(gx0, gx1):  # the sill of the garage door
            self.blocks[(x, -1, gz0 - 1)] = b("paving")
        for y in range(3):
            for z in range(fz0 + 1, fz1):
                lay((fx0, y, z), "minecraft:iron_bars[north=true,south=true]")
                lay((fx1 - 1, y, z), "minecraft:iron_bars[north=true,south=true]")
            for x in range(fx0, fx1):
                # Across the road an unseen wall: the player, left in the yard when the scene ends, stays in it.
                lay((x, y, fz0), "minecraft:barrier" if rx0 <= x < rx1 else "minecraft:iron_bars[east=true,west=true]")
        for x in (rx0 - 1, rx1):  # the gate's two posts
            for y in range(4):
                self.blocks[(x, y, fz0)] = "minecraft:stone_bricks"
            self.blocks[(x, 4, fz0)] = b("lamp")
        for x, z in g["lamps"]:
            for y in range(4):
                lay((x, y, z), "minecraft:polished_blackstone_wall")
            lay((x, 4, z), b("lamp"))
        for x, z, height in g["trees"]:
            for y in range(height):
                lay((x, y, z), "minecraft:spruce_log")
            for dy in range(2, height + 2):
                reach = 0 if dy > height else 1 if (height - dy) % 2 == 0 else 2
                for dx in range(-reach, reach + 1):
                    for dz in range(-reach, reach + 1):
                        if abs(dx) + abs(dz) <= reach + (reach > 1):
                            lay((x + dx, dy, z + dz), "minecraft:spruce_leaves[persistent=true]")

    def windows(self):
        """The Loading Dock's high windows: a continuous strip in the outer walls of both docks, from y `WINDOW_Y0` to `WINDOW_Y1`, a pillar of wall every `WINDOW_PITCH`
        blocks. Behind each pane the outside is a shallow night yard (two blocks of air, a black backing) with a faint cold light, so that nothing of the world around the map shows;
        only where the wall has nothing behind it (no other space, no shell)."""
        glass, backing, light = self.block_of("window"), self.block_of("night"), self.block_of("window_light")
        spans = 0
        for sid in ("dock1", "dock2"):
            s = self.spaces[sid]
            x0, z0, x1, z1 = s["box"]
            walls = [(x, z0 - 1, 0, -1) for x in range(x0, x1)] + [(x, z1, 0, 1) for x in range(x0, x1)]
            walls += [(x0 - 1, z, -1, 0) for z in range(z0, z1)] + [(x1, z, 1, 0) for z in range(z0, z1)]
            for wx, wz, nx, nz in walls:
                along = wx if nz else wz
                if along % WINDOW_PITCH == 0:
                    continue
                depth = [(wx + nx * k, wz + nz * k) for k in range(1, 4)]
                for y in range(WINDOW_Y0, WINDOW_Y1 + 1):
                    if (wx, y, wz) not in self.shell:
                        continue
                    if any((cx, y, cz) in self.air or (cx, y, cz) in self.shell or (cx, y, cz) in self.blocks for cx, cz in depth):
                        continue
                    self.put((wx, y, wz), glass, True)
                    self.blocks[(depth[0][0], y, depth[0][1])] = light if (y == WINDOW_Y0 and along % 8 == 2) else "minecraft:air"
                    self.blocks[(depth[1][0], y, depth[1][1])] = "minecraft:air"
                    self.blocks[(depth[2][0], y, depth[2][1])] = backing
                    spans += 1
        if not spans:
            self.problems.append("windows: not one window cell was put")
        yard = [c for c in self.blocks if c not in self.air and c not in self.shell and self.blocks[c] != backing]
        for x, y, z in yard:  # its top, bottom and ends are black too: looking up or along it through the glass must not show the outside
            for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                c = (x + dx, y + dy, z + dz)
                if c not in self.air and c not in self.shell and c not in self.blocks:
                    self.blocks[c] = backing

    # --- the fill light -------------------------------------------------------------------------

    def light_block(self, c):
        return f"minecraft:light[level={self.styles[self.spaces[self.air[c]]['style']]['light']['level']}]"

    def place_fill_light(self):
        for s in sorted(self.spaces.values(), key=lambda s: s["id"]):
            x0, z0, x1, z1 = s["box"]
            spacing = self.styles[s["style"]]["light"]["spacing"]
            heights = [min(2, s["height"] - 1)] + ([6] if s["height"] >= 8 else [])
            for h in heights:
                for z in grid(z0, z1 - 1, spacing):
                    for x in grid(x0, x1 - 1, spacing):
                        for y in range(s["floor"] + h, s["floor"] + s["height"]):
                            c = (x, y, z)
                            if c in self.air and c not in self.blocks:
                                self.dim.append(c)
                                break
        self.dim = sorted(set(self.dim))

    # --- the plan -------------------------------------------------------------------------------

    def mix_of(self, material):
        role, style = material
        mix = self.styles[style][role]
        return mix if isinstance(mix, list) else [[mix, 1]]

    def mix_seed(self, material):
        role, style = material
        return self.seed * 31 + sorted(self.styles).index(style) * 7 + ROLES.index(role)

    def bounds(self):
        cells = list(self.air) + list(self.final)
        return (tuple(min(c[i] for c in cells) for i in range(3)), tuple(max(c[i] for c in cells) for i in range(3)))

    def zones(self):
        out = {}
        for s in self.spaces.values():
            if s.get("zone"):
                out.setdefault(s["zone"], []).append(s["id"])
        return out

    def zone_box(self, zone):
        spaces = [self.spaces[sid] for sid in self.zones()[zone]]
        return (min(s["box"][0] for s in spaces), min(s["floor"] for s in spaces) - 1, min(s["box"][1] for s in spaces),
                max(s["box"][2] for s in spaces) - 1, max(s["floor"] + s["height"] for s in spaces) - 1,
                max(s["box"][3] for s in spaces) - 1)


def merge_boxes(blocks):
    """Greedy, as Level 3's: runs along x, then the same runs on the next z, then the same boxes on the next y.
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
