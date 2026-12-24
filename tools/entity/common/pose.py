"""
Where a GeckoLib model's cubes are at a moment of an animation, worked out as the game does it (GeckoLib 4: a bone's place, then its turn about its
pivot, z then y then x, on top of the geo's own, then its scale), so that an entity's tool can check its moves: no limb under the floor, how much
floor a body takes lying down. Units are the model's (16 to a block), y up from the soles, ahead is -z; x is the file's.

    boxes = pose.corners(bones, animation, 1.4)      # {bone: [(x, y, z), ...]} the eight corners of every cube
    pose.lowest(bones, animation)                    # (y, bone, time) of the lowest corner over the whole animation

[bones] are the tools' `Bone`s by name (parent, pivot, rotation, cubes as (origin, size, ...)).
"""

import math

EASES = {
    "linear": lambda t: t,
    "easeInOutSine": lambda t: 0.5 - 0.5 * math.cos(math.pi * t),
    "easeInQuad": lambda t: t * t,
    "easeOutQuad": lambda t: 1 - (1 - t) ** 2,
    "easeInCubic": lambda t: t ** 3,
    "easeOutCubic": lambda t: 1 - (1 - t) ** 3,
}


def pose_keys(rest, frames, ease="easeInOutSine"):
    """{bone: {"rotation": keys}} from poses: [frames] is {time: ({bone: (x, y, z)}, ease into it)} or {time: {bone: ...}}. A bone a frame does not name is eased past it
    (it goes from its last key to its next); one never named rests at [rest]."""
    names = {n for f in frames.values() for n in (f[0] if isinstance(f, tuple) else f)} | set(rest)
    first, out = min(frames), {}
    for name in names:
        track = {}
        for t in sorted(frames):
            f, e = frames[t] if isinstance(frames[t], tuple) else (frames[t], ease)
            if name in f:
                track[f"{t:g}"] = {"vector": list(f[name]), "easing": e}
        track.setdefault(f"{first:g}", {"vector": list(rest.get(name, (0, 0, 0))), "easing": ease})
        # Sorted by time: GeckoLib reads the keys in file order and refuses a "0" that comes after another, which fails the whole resource reload.
        out[name] = {"rotation": dict(sorted(track.items(), key=lambda key: float(key[0])))}
    return out


def value(channel, at, rest=(0.0, 0.0, 0.0)):
    """A channel's keyframes ({"0.5": [x, y, z]} or with "vector" and "easing", the ease INTO that key) at a time in seconds."""
    if not channel:
        return list(rest)
    frames = sorted((float(t), f) for t, f in channel.items())
    vector = lambda f: f["vector"] if isinstance(f, dict) else f
    if at <= frames[0][0]:
        return list(vector(frames[0][1]))
    for (t0, a), (t1, b) in zip(frames, frames[1:]):
        if at <= t1:
            e = EASES[b.get("easing", "linear") if isinstance(b, dict) else "linear"]((at - t0) / (t1 - t0))
            return [p + (q - p) * e for p, q in zip(vector(a), vector(b))]
    return list(vector(frames[-1][1]))


def _turn(p, rotation):
    """[p] turned by the file's degrees, x first, then y, then z (the matrix is Z * Y * X)."""
    x, y, z = p
    ax, ay, az = (math.radians(v) for v in rotation)
    # The file's x axis is the game's mirrored, and GeckoLib negates x and y: about x by -ax, about y by +ay, about z by -az.
    y, z = y * math.cos(-ax) - z * math.sin(-ax), y * math.sin(-ax) + z * math.cos(-ax)
    x, z = x * math.cos(ay) + z * math.sin(ay), -x * math.sin(ay) + z * math.cos(ay)
    x, y = x * math.cos(-az) - y * math.sin(-az), x * math.sin(-az) + y * math.cos(-az)
    return [x, y, z]


def corners(bones, animation, at, skip=()):
    moves = animation.get("bones", {})
    out = {}
    for name, bone in bones.items():
        if name in skip:
            continue
        points = []
        for cube in bone.cubes:
            (x, y, z), (w, h, d) = cube[0], cube[1]
            points += [[x + i * w, y + j * h, z + k * d] for i in (0, 1) for j in (0, 1) for k in (0, 1)]
        up = name
        while up:
            b, move = bones[up], moves.get(up, {})
            place, turn, scale = value(move.get("position"), at), value(move.get("rotation"), at), value(move.get("scale"), at, (1, 1, 1))
            turn = [p + q for p, q in zip(turn, b.rotation)]
            moved = []
            for p in points:
                q = _turn([(c - o) * s for c, o, s in zip(p, b.pivot, scale)], turn)
                moved.append([c + o + m for c, o, m in zip(q, b.pivot, place)])
            points = moved
            up = b.parent
        out[name] = points
    return out


def lowest(bones, animation, skip=(), step=0.05):
    length, best, t = animation["animation_length"], (1e9, None, 0.0), 0.0
    while t <= length + 1e-9:
        for name, points in corners(bones, animation, t, skip).items():
            for p in points:
                best = min(best, (p[1], name, round(t, 2)))
        t += step
    return best


def footprint(bones, animation, times, skip=()):
    """(ahead, behind, to a side, up) in model units: how far any corner goes from the feet over [times]."""
    points = [p for t in times for ps in corners(bones, animation, t, skip).values() for p in ps]
    return max(-p[2] for p in points), max(p[2] for p in points), max(abs(p[0]) for p in points), max(p[1] for p in points)


def ground(bones, animation, skip=(), root="root", step=0.05):
    """Keeps the body on the floor all through [animation]: its root goes up or down, moment by moment, until its lowest corner touches y 0 (feet, knees or
    back, whichever it is then). The root's own position keys give x and z; what they say of y does not count."""
    length = animation["animation_length"]
    count = max(1, round(length / step))
    moves = animation["bones"].setdefault(root, {})
    was = moves.get("position")
    keys = {}
    for i in range(count + 1):
        t = length * i / count
        place = value(was, t)
        low = min(p[1] for ps in corners(bones, animation, t, skip).values() for p in ps)
        keys[f"{t:.4g}"] = {"vector": [round(place[0], 3), round(place[1] - low, 3), round(place[2], 3)], "easing": "linear"}
    moves["position"] = keys
    return animation


def ending(animation):
    """A still animation of the last moment of [animation]: a body already lying there."""
    length = animation["animation_length"]
    bones = {}
    for name, moves in animation["bones"].items():
        bones[name] = {ch: {"0": {"vector": [round(v, 3) for v in value(keys, length)], "easing": "linear"}} for ch, keys in moves.items()}
    return {"loop": True, "animation_length": 1.0, "bones": bones}
