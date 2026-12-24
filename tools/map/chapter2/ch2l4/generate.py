"""
Chapter 2, Level 4's map: from layout.json, the plan the mod builds and the named places.

Run (from the repository root):   python3 tools/map/chapter2/ch2l4/generate.py [--install]

It runs the checks of checks.py first and stops, writing nothing, if one fails. Then it writes tools/map/chapter2/ch2l4/output/
(git-ignored): map.json, anchors.json and level_preview.png (the map seen from above). With --install it also puts both into src/main/resources/data/every_tunnel/ch2/l4/
(committed with the mod): never edit those by hand, change layout.json (or level.py) and run this again.

map.json and anchors.json have Level 3's format (tools/map/chapter2/ch2l2/generate.py; chapter2.core.MapPlan): "origin", "clear",
"fills", "lights", "alarms", "dim" (the invisible light blocks the level's lamp switch turns), "texts", "messages" and "gates" (the big sliding door's);
and "dimension", "anchors" (points, each standing on its floor), "zones" and "paths", in world coordinates.
"""

import json
import shutil
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import checks  # noqa: E402
import level as L  # noqa: E402
import preview  # noqa: E402

ROOT = HERE.parents[3]
OUT = HERE / "output"
DATA = ROOT / "src" / "main" / "resources" / "data" / "every_tunnel" / "ch2" / "l4"


def compact(items):
    if not items:
        return "[]"
    return "[\n" + ",\n".join("  " + json.dumps(i, separators=(",", ":")) for i in items) + "\n ]"


def dump(doc, path):
    text = "{\n" + ",\n".join(
        f' "{key}": ' + (compact(value) if isinstance(value, list) else json.dumps(value, separators=(",", ":")))
        for key, value in doc.items()) + "\n}\n"
    path.write_text(text, encoding="utf-8", newline="\n")


def fill_entry(level, a, b, material):
    if isinstance(material, tuple):
        return {"from": list(a), "to": list(b), "mix": level.mix_of(material), "seed": level.mix_seed(material)}
    return {"from": list(a), "to": list(b), "block": material}


def write_plan(level):
    lo, hi = level.bounds()
    fills = L.merge_boxes(level.final)
    plan = {
        "origin": level.layout["origin"],
        "clear": {"from": list(lo), "to": list(hi)},
        "fills": [fill_entry(level, a, b, m) for a, b, m in fills],
        "lights": [list(c) for c in sorted(level.lights)],
        "alarms": [],
        "dim": [list(c) for c in level.dim],
        "texts": level.texts,
        "messages": level.messages,
        "gates": [{"id": gid, "cells": cells, "states": states, "built": built} for gid, (cells, states, built) in sorted(level.gates.items())],
    }
    dump(plan, OUT / "map.json")
    return len(fills)


def write_anchors(level):
    ox, oy, oz = level.layout["origin"]
    anchors = [{"id": a["id"], "pos": [round(ox + a["pos"][0], 2), round(oy + a["pos"][1], 2), round(oz + a["pos"][2], 2)],
                "yaw": a.get("yaw", 0)} for a in level.anchors]
    zones = []
    for zid in sorted(level.zones()):
        x0, y0, z0, x1, y1, z1 = level.zone_box(zid)
        zones.append({"id": zid, "from": [ox + x0, oy + y0, oz + z0], "to": [ox + x1, oy + y1, oz + z1]})
    dump({"dimension": level.layout["dimension"], "anchors": anchors, "zones": zones, "paths": []}, OUT / "anchors.json")
    return len(anchors), len(zones)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    level = L.Level()
    errors, report = checks.run(level)
    for line in report:
        print(line)
    if errors:
        print(f"\n{len(errors)} problem(s); nothing written:")
        for e in errors:
            print("  " + e)
        sys.exit(1)
    n_fills = write_plan(level)
    n_anchors, n_zones = write_anchors(level)
    lo, hi = level.bounds()
    dims = [hi[i] - lo[i] + 1 for i in range(3)]
    preview.render(level, OUT / "level_preview.png")
    print(f"{len(level.spaces)} space(s); {len(level.air)} cells of air, {len(level.shell)} of shell, {len(level.dim)} of fill light; "
          f"{n_fills} fills; plan {dims[0]} x {dims[1]} x {dims[2]} (x, y, z); origin {level.layout['origin']}")
    print(f"{n_anchors} anchors, {n_zones} zones")
    if "--install" in sys.argv:
        DATA.mkdir(parents=True, exist_ok=True)
        for name in ("map.json", "anchors.json"):
            shutil.copy(OUT / name, DATA / name)
        print(f"installed into {DATA.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
