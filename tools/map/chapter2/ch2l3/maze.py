"""
Chapter 2, Level 3's maze (the part of the map the drawing leaves to the tool): a grid of cells, each 3 x 3 of air with walls of 1 between,
grown depth first from the entrance with a fixed seed (the same maze every time), then a few walls taken out to make loops.

`Maze(cfg)` gives, in cell coordinates (column i, row j): `links` (the pairs of neighbouring cells that are open), `path` (the shortest way
from the entrance to the goal), `dead_ends`, and the plan-coordinate boxes of its air: `spaces()` (one space per cell and per opening).
The picks the layout asks for (`crts`, `hunters`, `redwalls`, `hides`) are made here too, from the seed alone.
"""

import random

PITCH = 4


def cell_box(i, j):
    """The air of cell (i, j): [x0, z0, x1, z1], far ends left out."""
    return [PITCH * i + 1, PITCH * j + 1, PITCH * i + 4, PITCH * j + 4]


def link_box(a, b):
    """The air of the opening between neighbouring cells a and b (it fills the wall between them)."""
    (i, j), (k, l) = sorted([a, b])
    if j == l:  # side by side along x
        return [PITCH * i + 4, PITCH * j + 1, PITCH * i + 5, PITCH * j + 4]
    return [PITCH * i + 1, PITCH * j + 4, PITCH * i + 4, PITCH * j + 5]


class Maze:
    def __init__(self, cfg):
        self.cols, self.rows = cfg["cols"], cfg["rows"]
        self.entrance, self.goal = tuple(cfg["entrance"]), tuple(cfg["goal"])
        rng = random.Random(cfg["seed"])
        self.links = set()
        seen = {self.entrance}
        stack = [self.entrance]
        while stack:
            c = stack[-1]
            options = [n for n in self.neighbours(c) if n not in seen]
            if not options:
                stack.pop()
                continue
            n = rng.choice(options)
            seen.add(n)
            self.links.add(frozenset((c, n)))
            stack.append(n)
        closed = [frozenset((c, n)) for c in self.cells() for n in self.neighbours(c) if frozenset((c, n)) not in self.links and c < n]
        rng.shuffle(closed)
        for pair in closed[:cfg["loops"]]:
            self.links.add(pair)
        self.dist = self.distances(self.entrance)
        self.path = self.shortest(self.entrance, self.goal)
        self.dead_ends = sorted(c for c in self.cells() if len(self.open_neighbours(c)) == 1 and c not in (self.entrance, self.goal))
        self.pick(cfg, rng)

    def cells(self):
        return [(i, j) for j in range(self.rows) for i in range(self.cols)]

    def neighbours(self, c):
        i, j = c
        return [n for n in ((i + 1, j), (i - 1, j), (i, j + 1), (i, j - 1)) if 0 <= n[0] < self.cols and 0 <= n[1] < self.rows]

    def open_neighbours(self, c):
        return [n for n in self.neighbours(c) if frozenset((c, n)) in self.links]

    def distances(self, start):
        dist, queue = {start: 0}, [start]
        for c in queue:
            for n in self.open_neighbours(c):
                if n not in dist:
                    dist[n] = dist[c] + 1
                    queue.append(n)
        return dist

    def shortest(self, a, b):
        dist = self.distances(b)
        path = [a]
        while path[-1] != b:
            path.append(min(self.open_neighbours(path[-1]), key=lambda n: (dist[n], n)))
        return path

    def pick(self, cfg, rng):
        """The crt dead ends, the three openings on the path the red walls close and the hunters' cells (on the path itself, at corners)."""
        ends = list(self.dead_ends)
        rng.shuffle(ends)
        self.crts = sorted(ends[:cfg["crts"]])
        on_path = set(self.path)
        n = cfg["redwalls"]
        steps = [round(len(self.path) * (k + 1) / (n + 1)) for k in range(n)]
        self.redwalls = [(self.path[s - 1], self.path[s]) for s in steps]
        # The hunters lie in ambush on the way itself, in the middle of the way (the corridor is three wide, a hunter there blocks it) in the cell just
        # past a corner, so the one who comes along the straight before it does not see it until they turn the corner. One in each stretch of the way (the
        # door to the first red wall, between two red walls, the last red wall to the exit), the cell nearest the middle of that stretch, never a red
        # wall's own cells nor a CRT's dead end; each faces the corner (`self.facing[cell]` is the cell it looks at).
        p = self.path
        corners = [k for k in range(1, len(p) - 1) if (p[k][0] - p[k - 1][0], p[k][1] - p[k - 1][1]) != (p[k + 1][0] - p[k][0], p[k + 1][1] - p[k][1])]
        taken = {c for pair in self.redwalls for c in pair}
        bounds = [0] + steps + [len(p) - 1]
        self.hunters = []
        self.facing = {}
        # F5.5: more hunters than stretches: the extra ones go to the last stretches (nearer the exit), two in each, spread along the stretch.
        stretches = list(zip(bounds, bounds[1:]))
        quotas = [cfg["hunters"] // len(stretches) + (1 if k >= len(stretches) - cfg["hunters"] % len(stretches) else 0) for k in range(len(stretches))]
        every = []  # every cell a hunter could lie at, for the ones the quotas could not place
        for (lo, hi), quota in zip(stretches, quotas):
            first = lo + (3 if lo == 0 else 1)  # never on top of the entrance
            inside = [k for k in range(first, hi - 1) if k - 1 in corners and p[k] not in taken and p[k] not in self.crts]
            every += inside
            for i in range(quota):
                target = lo + (hi - lo) * (i + 1) / (quota + 1)
                for k in sorted(inside, key=lambda k: (abs(k - target), k)):
                    c = p[k]
                    if c not in self.hunters and all(abs(c[0] - h[0]) + abs(c[1] - h[1]) > 3 for h in self.hunters):
                        self.hunters.append(c)
                        self.facing[c] = p[k - 1]
                        break
        while len(self.hunters) < cfg["hunters"]:
            near = lambda c, h: abs(c[0] - h[0]) + abs(c[1] - h[1])
            left = [k for k in every if p[k] not in self.hunters and all(near(p[k], h) > 2 for h in self.hunters)]
            if not left:
                break
            k = max(left, key=lambda k: (min(near(p[k], h) for h in self.hunters), -k))
            self.hunters.append(p[k])
            self.facing[p[k]] = p[k - 1]
        # The Unknown Guard's easter egg stands at the end of the longest straight run of the way (seen from far down it), never on a red wall's cells, a
        # CRT's dead end, a hunter's cell or the cell a hunter looks at (the corner it lies past), and no hunter lies on its run; it looks back along it.
        spots = {*self.hunters, *self.facing.values(), *taken, *self.crts, self.entrance, self.goal}
        runs, i = [], 0
        while i < len(p) - 1:
            d = (p[i + 1][0] - p[i][0], p[i + 1][1] - p[i][1])
            j = i + 1
            while j + 1 < len(p) and (p[j + 1][0] - p[j][0], p[j + 1][1] - p[j][1]) == d:
                j += 1
            runs.append((j - i, i, j))
            i = j
        self.watcher = None
        for length, i, j in sorted(runs, key=lambda r: (-r[0], r[1])):
            if p[j] not in spots and not set(p[i:j + 1]) & set(self.hunters):
                self.watcher = (p[j], p[j - 1])
                break
        # The Distortion Clouds lie across the middle of the longest straight runs of the way (the cloud is lethal to look at: one has to turn away, wait
        # for it to go or go round it): the cell in the middle of a run of at least three steps, never a red wall's cells, a CRT's dead end, the entrance,
        # the goal, a cell a hunter stands at or looks at, nor within one cell of a hunter or two of the watcher or of another cloud.
        near = lambda a, b: abs(a[0] - b[0]) + abs(a[1] - b[1])
        forbidden = {*self.hunters, *self.facing.values(), *taken, *self.crts, self.entrance, self.goal}
        self.clouds = []
        for length, i, j in sorted(runs, key=lambda r: (-r[0], r[1])):
            mid = p[(i + j) // 2]
            if length < 3 or mid in forbidden or any(near(mid, h) < 2 for h in self.hunters):
                continue
            if (self.watcher and near(mid, self.watcher[0]) < 3) or any(near(mid, c) <= 4 for c in self.clouds):
                continue
            self.clouds.append(mid)
            if len(self.clouds) == cfg.get("clouds", 0):
                break
        # A CRT in the entrance cell's side wall that tells a newcomer what the maze is: (cell, direction it faces, into the cell).
        self.entry_crt = None
        for side in ((-1, 0), (1, 0)):
            if side in self.closed_sides(self.entrance):
                self.entry_crt = (self.entrance, (-side[0], -side[1]))
                break
        self.pick_hides(cfg, rng, on_path)

    def closed_sides(self, c):
        """The sides of cell c that are wall (west, east, north, south as unit steps), the outer edge of the grid included."""
        return [d for d in ((-1, 0), (1, 0), (0, -1), (0, 1)) if (c[0] + d[0], c[1] + d[1]) not in self.open_neighbours(c)]

    def pick_hides(self, cfg, rng, on_path):
        """The hiding places (F5 revision): `hides` cells with a wall side to hollow, three nearest each hunter's cell by the way on foot and the rest
        spread along the shortest path; never the entrance, the goal, a CRT's dead end or a red wall's cells. `self.hides` is {cell: wall side}."""
        blocked = {self.entrance, self.goal, *self.crts, *self.hunters, *self.clouds, *([self.watcher[0]] if self.watcher else [])} | {c for pair in self.redwalls for c in pair}
        free = [c for c in self.cells() if c not in blocked and self.closed_sides(c)]
        chosen = []
        for h in self.hunters:
            dist = self.distances(h)
            near = sorted((c for c in free if c not in chosen and dist.get(c, 99) >= 1), key=lambda c: (dist.get(c, 99), c))
            chosen += near[:3]
        want = cfg["hides"]
        k = 0
        while len(chosen) < want and k < want * 4:
            k += 1
            at = round(len(self.path) * k / (want + 1)) % len(self.path)
            for off in range(len(self.path)):
                c = self.path[(at + off) % len(self.path)]
                if c in free and c not in chosen:
                    chosen.append(c)
                    break
        self.hides = {c: rng.choice(self.closed_sides(c)) for c in sorted(chosen[:want])}

    def spaces(self):
        """[(id, box)] for every cell and every opening."""
        out = [(f"maze_{i}_{j}", cell_box(i, j)) for i, j in self.cells()]
        out += [(f"maze_{a[0]}_{a[1]}_{b[0]}_{b[1]}", link_box(a, b)) for a, b in sorted(sorted(p) for p in self.links)]
        return out
