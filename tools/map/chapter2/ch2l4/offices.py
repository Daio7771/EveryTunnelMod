"""
Chapter 2, Level 4: the offices, one by one (phase 14, after the first playtest). The four offices off the corridor, the manager's and the logistics office, each with its own
purpose, furniture and fixtures, all from the mod's existing blocks (nothing new is registered). Called from level.py's `decorate`; every block goes through `put`, so a block
that lands in a taken cell is a problem the checks report.

The corridor offices are drawn in the room's own terms (`Room`): `u` runs west to east along the room, `v` from the wall opposite the door (0) towards the door wall. Their door is in
the middle of the door wall (u 4 and 5 stay clear of furniture). The facings are the blocks' own: a desk faces the side its chair is on, a wall item faces into the room, row
furniture (desks, sofas, whiteboards) joins its neighbours in the run (`left` and `right`, as seen from in front of it).
Every theme, name and number is a placeholder to tune in the test.
"""

MOD = "every_tunnel:"
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east"}
# What is to the left of a block facing `facing`, as a step in x and z (a row facing north has its left to the east).
LEFT = {"north": (1, 0), "south": (-1, 0), "east": (0, 1), "west": (0, -1)}


def put(lv, cell, block, what=""):
    """Puts `block` (a name of the mod's, or a full one) in the cell, or reports it as a problem."""
    if not lv.put(cell, block if ":" in block else MOD + block):
        lv.problems.append(f"office: {what or block} at {cell} is not free air")


def run(lv, cells, y, block, facing):
    """A run of row furniture on the (x, z) cells, each joined to its neighbours in the run."""
    step = LEFT[facing]
    for x, z in cells:
        left = (x + step[0], z + step[1]) in cells
        right = (x - step[0], z - step[1]) in cells
        put(lv, (x, y, z), f"{block}[facing={facing},left={str(left).lower()},right={str(right).lower()}]")


def stack(lv, cell, block, facing):
    """A stack of two (server racks, lockers): the lower half and the upper."""
    x, y, z = cell
    put(lv, (x, y, z), f"{block}[facing={facing},up=true,down=false]")
    put(lv, (x, y + 1, z), f"{block}[facing={facing},up=false,down=true]")


class Room:
    """A corridor office (box [x0, z0, x1, z1), far ends left out) whose door wall is on the south (`door="south"`) or the north."""

    def __init__(self, lv, box, door):
        self.lv = lv
        self.x0, self.z0, self.x1, self.z1 = box
        self.door = door
        self.fd = door                      # towards the door: the way a wall item on the back wall faces
        self.fb = OPPOSITE[door]            # towards the back wall

    def at(self, u, v, y=0):
        return (self.x0 + u, y, self.z0 + v if self.door == "south" else self.z1 - 1 - v)

    def put(self, u, v, block, y=0):
        put(self.lv, self.at(u, v, y), block, f"{block} at u={u} v={v} y={y}")

    def run(self, us, v, block, facing, y=0):
        run(self.lv, [self.at(u, v)[::2] for u in us], y, block, facing)

    def desks(self, us, v, props, chairs=None):
        """A run of desks at `v`, a chair behind each (or those of `chairs`), the props on them ({u: block})."""
        self.run(us, v, "office_desk", self.fd)
        for u in us if chairs is None else chairs:
            self.put(u, v + 1, f"office_chair[facing={self.fb}]")
        for u, name in props.items():
            self.put(u, v, f"{name}[facing={self.fd}]", 1)


def accounts(lv, box):
    """North 1, Accounts: two rows of desks with CRTs and paper, cabinets along the east wall, the water cooler, a whiteboard, the clock."""
    r = Room(lv, box, "south")
    r.desks(range(0, 4), 2, {0: "crt_screen", 1: "paper_stack", 2: "crt_screen", 3: "desk_phone"})
    r.desks(range(0, 4), 5, {0: "paper_stack", 1: "crt_screen", 2: "paper_stack", 3: "desk_lamp"})
    for v in range(1, 5):
        r.put(9, v, "filing_cabinet[facing=west]")
    r.put(9, 6, "water_dispenser[facing=west]")
    r.put(9, 7, "trash_bin[facing=west]")
    r.put(0, 8, "potted_plant[facing=east]")
    r.put(1, 0, f"whiteboard[facing={r.fd},left=true,right=false]", 1)
    r.put(2, 0, f"whiteboard[facing={r.fd},left=false,right=true]", 1)
    r.put(6, 0, f"wall_clock[facing={r.fd}]", 2)
    r.put(8, 0, f"wall_sheet[facing={r.fd}]", 1)


def security(lv, box):
    """North 2, the guards' post: a console of CCTV monitors, the key rack, first aid, a kettle, an armchair for the night shift."""
    r = Room(lv, box, "south")
    r.run(range(2, 8), 1, "office_desk", r.fd)
    for i, u in enumerate(range(2, 8)):
        r.put(u, 1, f"monitor_bank[cam={i},facing={r.fd}]", 1)
    for u in (3, 6):
        r.put(u, 2, f"office_chair[facing={r.fb}]")
    r.put(1, 0, f"key_rack[facing={r.fd}]", 1)
    r.put(8, 0, f"note_board[facing={r.fd}]", 1)
    r.put(5, 0, f"wall_clock[facing={r.fd}]", 2)
    r.put(0, 4, "first_aid_box[facing=east]", 1)
    r.put(0, 6, "fire_extinguisher[facing=east]", 1)
    run(lv, [r.at(9, v)[::2] for v in (6, 7)], 0, "office_desk", "west")
    r.put(9, 6, "coffee_machine[facing=west]", 1)
    r.put(9, 7, "coffee_cup[facing=west]", 1)
    r.put(8, 3, "armchair[facing=west]")


def personnel(lv, box):
    """South 1, Personnel: cabinets on three walls, diplomas, a desk with a CRT and a lamp, a plant, the clock."""
    r = Room(lv, box, "north")
    for v in range(1, 8):
        r.put(0, v, "filing_cabinet[facing=east]")
    for u in (1, 2, 3, 6, 7, 8):
        r.put(u, 0, f"filing_cabinet[facing={r.fd}]")
    for v in (2, 4, 6):
        r.put(9, v, "diploma[facing=west]", 2)
    r.put(9, 3, "note_board[facing=west]", 1)
    r.desks(range(6, 9), 4, {6: "crt_screen", 7: "paper_stack", 8: "desk_lamp"}, chairs=[7])
    r.put(9, 7, "potted_plant[facing=west]")
    r.put(5, 0, f"wall_clock[facing={r.fd}]", 2)


def computers(lv, box):
    """South 2, the computer room: server racks along the west and back walls, terminals and CRTs on a bench, a chair."""
    r = Room(lv, box, "north")
    for v in range(1, 8):
        stack(lv, r.at(0, v), "server_rack", "east")
    for u in (1, 2, 3, 6, 7, 8):
        stack(lv, r.at(u, 0), "server_rack", r.fd)
    r.desks(range(6, 9), 5, {6: "noname_terminal", 7: "crt_screen", 8: "crt_screen"}, chairs=[7])
    r.put(9, 3, "trash_bin[facing=west]")
    r.put(9, 8, "potted_plant[facing=west]")
    r.put(5, 0, f"wall_clock[facing={r.fd}]", 2)


def manager(lv, box):
    """The manager's office (door in the north wall): the big desk with the anchor `manager_desk` in front of it, the credenza and trophies, a lounge corner."""
    # the desk: x 58..62, z 88; the anchor (60.5, 0, 90.5) is south of it, so the chair stands at x 62.
    desk = [(x, 88) for x in range(58, 63)]
    run(lv, desk, 0, "exec_desk", "south")
    put(lv, (62, 0, 90), "exec_chair[facing=north]")
    put(lv, (58, 1, 88), "desk_lamp[facing=south]")
    put(lv, (62, 1, 88), "desk_phone[facing=south]")
    run(lv, [(x, 96) for x in range(55, 62)], 0, "credenza", "north")
    put(lv, (56, 1, 96), "trophy_cup[facing=north]")
    put(lv, (60, 1, 96), "crystal_award[facing=north]")
    for x in (56, 58, 60):
        put(lv, (x, 2, 96), "diploma[facing=north]")
    run(lv, [(x, 93) for x in range(55, 58)], 0, "leather_sofa", "south")
    put(lv, (56, 0, 91), "low_table[facing=north]")
    put(lv, (59, 0, 92), "armchair[facing=west]")
    for x, z, f in ((54, 81, "east"), (67, 83, "west"), (67, 95, "west")):
        put(lv, (x, 0, z), f"potted_plant[facing={f}]" if z != 95 else f"trash_bin[facing={f}]")
    put(lv, (54, 2, 90), "lounge_painting[facing=east]")
    put(lv, (67, 2, 90), "wall_clock[facing=west]")


def logistics(lv, box):
    """The logistics office (door in the north wall): two benches of dispatchers, a shipments board, the time clock, a water cooler."""
    for x0, x1 in ((72, 75), (78, 81)):
        run(lv, [(x, 88) for x in range(x0, x1)], 0, "office_desk", "south")
        for x in range(x0, x1):
            put(lv, (x, 0, 89), "office_chair[facing=north]")
        put(lv, (x0, 1, 88), "crt_screen[facing=south]")
        put(lv, (x0 + 1, 1, 88), "paper_stack[facing=south]")
        put(lv, (x1 - 1, 1, 88), "desk_phone[facing=south]")
    put(lv, (83, 1, 86), "whiteboard[facing=west,left=true,right=false]")
    put(lv, (83, 1, 87), "whiteboard[facing=west,left=false,right=true]")
    put(lv, (83, 1, 90), "time_clock[facing=west,unlocked=false]")
    put(lv, (83, 1, 84), "wall_sheet[facing=west]")
    put(lv, (82, 0, 95), "water_dispenser[facing=north]")
    put(lv, (70, 0, 95), "potted_plant[facing=east]")
    put(lv, (72, 2, 81), "wall_clock[facing=south]")


def decorate(lv):
    boxes = {s["id"]: s["box"] for s in lv.layout["spaces"]}
    accounts(lv, boxes["office_n1"])
    security(lv, boxes["office_n2"])
    personnel(lv, boxes["office_s1"])
    computers(lv, boxes["office_s2"])
    manager(lv, boxes["manager"])
    logistics(lv, boxes["logistics"])
