"""
The ray caster of the newspapers' pictures (`news_scenes.py`): textured boxes, as Minecraft's blocks and models are, lit as the game lights them
(faces shaded by the way they look, corners darkened) with sun and lamp shadows on top.

A box is a centre, half sizes and a turn; each of its six faces (-x, +x, -y, +y, -z, +z) takes a rectangle of one texture atlas, stretched over
the face or repeated every [tile] units. A texel's alpha says what it is: under 0.25 a hole, under 0.75 lit by itself, else an ordinary surface.
x is right, y up, z away from the viewer.

Needs numpy and numba (`pip install numba`); only the tools do, never the mod.
"""

import math

import numpy as np
from numba import njit, prange

fast = njit(fastmath=True, error_model="numpy")
LEAF = 4


def bvh(low, high):
    """A tree of bounding boxes over the boxes [low]..[high]: (node low, node high, first, count, order)."""
    order = np.arange(len(low))
    lows, highs, first, count = [None], [None], [0], [0]
    todo = [(0, 0, len(low))]
    while todo:
        node, a, b = todo.pop()
        ids = order[a:b]
        lows[node], highs[node] = low[ids].min(0), high[ids].max(0)
        if b - a <= LEAF:
            first[node], count[node] = a, b - a
            continue
        mid = (low[ids] + high[ids]) / 2
        axis = int(np.argmax(mid.max(0) - mid.min(0)))
        order[a:b] = ids[np.argsort(mid[:, axis], kind="stable")]
        half = (a + b) // 2
        child = len(lows)
        first[node] = child
        for _ in range(2):
            lows.append(None)
            highs.append(None)
            first.append(0)
            count.append(0)
        todo += [(child, a, half), (child + 1, half, b)]
    return np.array(lows), np.array(highs), np.array(first), np.array(count), order


@fast
def slab(o, inv, low, high, far):
    near = 0.0
    for k in range(3):
        a, b = (low[k] - o[k]) * inv[k], (high[k] - o[k]) * inv[k]
        if a > b:
            a, b = b, a
        near = max(near, a)
        far = min(far, b)
    return near <= far


@fast
def nearest(o, d, far, boxes, faces, flags, nodes, atlas, shadow):
    """The first thing the ray meets: (distance, box, face, r, g, b, alpha); distance < 0 for none."""
    low, high, first, count, order = nodes
    inv = np.empty(3)
    for k in range(3):
        inv[k] = 1.0 / d[k] if abs(d[k]) > 1e-12 else 1e12
    stack = np.empty(64, np.int64)
    stack[0] = 0
    top = 1
    best, bi, bf, br, bg, bb, ba = far, -1, 0, 0.0, 0.0, 0.0, 0.0
    lo, ld = np.empty(3), np.empty(3)
    while top > 0:
        top -= 1
        node = stack[top]
        if not slab(o, inv, low[node], high[node], best):
            continue
        if count[node] == 0:
            stack[top] = first[node]
            stack[top + 1] = first[node] + 1
            top += 2
            continue
        for j in range(first[node], first[node] + count[node]):
            i = order[j]
            if shadow and flags[i, 0] == 0:
                continue
            near, out, axis = -1e30, 1e30, 0
            for k in range(3):
                a, b, c = boxes[i, 6 + k], boxes[i, 9 + k], boxes[i, 12 + k]      # the k-th local axis in the world
                lo[k] = a * (o[0] - boxes[i, 0]) + b * (o[1] - boxes[i, 1]) + c * (o[2] - boxes[i, 2])
                ld[k] = a * d[0] + b * d[1] + c * d[2]
                if abs(ld[k]) < 1e-12:
                    if abs(lo[k]) > boxes[i, 3 + k]:
                        near, out = 1e30, -1e30
                    continue
                t0, t1 = (-boxes[i, 3 + k] - lo[k]) / ld[k], (boxes[i, 3 + k] - lo[k]) / ld[k]
                if t0 > t1:
                    t0, t1 = t1, t0
                if t0 > near:
                    near, axis = t0, k
                out = min(out, t1)
            if near > out or near < 1e-4 or near >= best:
                continue
            face = 2 * axis + (0 if ld[axis] > 0 else 1)
            x, y, z = lo[0] + ld[0] * near, lo[1] + ld[1] * near, lo[2] + ld[2] * near
            hx, hy, hz = boxes[i, 3], boxes[i, 4], boxes[i, 5]
            if face == 0:
                su, sv, w, h = hz - z, hy - y, 2 * hz, 2 * hy
            elif face == 1:
                su, sv, w, h = z + hz, hy - y, 2 * hz, 2 * hy
            elif face == 2:
                su, sv, w, h = x + hx, z + hz, 2 * hx, 2 * hz
            elif face == 3:
                su, sv, w, h = x + hx, hz - z, 2 * hx, 2 * hz
            elif face == 4:
                su, sv, w, h = x + hx, hy - y, 2 * hx, 2 * hy
            else:
                su, sv, w, h = hx - x, hy - y, 2 * hx, 2 * hy
            u0, v0, du, dv, tile = faces[i, face, 0], faces[i, face, 1], faces[i, face, 2], faces[i, face, 3], faces[i, face, 4]
            if du <= 0:
                continue
            if tile > 0:
                fu, fv = su / tile % 1.0, sv / tile % 1.0
            else:
                fu, fv = su / w, sv / h
            px = int(u0) + min(max(int(fu * du), 0), int(du) - 1)
            py = int(v0) + min(max(int(fv * dv), 0), int(dv) - 1)
            if atlas[py, px, 3] < 0.25:
                continue
            best, bi, bf, br, bg, bb, ba = near, i, face, atlas[py, px, 0], atlas[py, px, 1], atlas[py, px, 2], atlas[py, px, 3]
    if bi < 0:
        best = -1.0
    return best, bi, bf, br, bg, bb, ba


@fast
def sky(d, env):
    """env: 0-2 sun direction, 3-5 sunlight, 6-8 light from above, 9-11 light from below, 12-14 horizon, 15-17 zenith, 18 haze, 19 where it
    starts, 20 the square sun's half size, 21-23 its colour, 24 reach of the corner darkening, 25-27 where the square sun stands."""
    up = max(d[1], 0.0) ** 0.55
    r = env[12] + (env[15] - env[12]) * up
    g = env[13] + (env[16] - env[13]) * up
    b = env[14] + (env[17] - env[14]) * up
    if env[20] > 0:
        sx, sy, sz = env[25], env[26], env[27]
        along = d[0] * sx + d[1] * sy + d[2] * sz
        if along > 0:
            n = math.sqrt(sx * sx + sz * sz) + 1e-9
            rx, rz = sz / n, -sx / n
            ux, uy, uz = sy * rz, sz * rx - sx * rz, -sy * rx
            if abs((d[0] * rx + d[2] * rz) / along) < env[20] and abs((d[0] * ux + d[1] * uy + d[2] * uz) / along) < env[20]:
                return env[21], env[22], env[23]
    return r, g, b


@njit(fastmath=True, error_model="numpy", parallel=True)
def run(width, height, ss, cam, boxes, faces, flags, nodes, atlas, lights, env):
    """The picture, height x width x 3 in linear light, [ss] x [ss] rays to the pixel."""
    out = np.zeros((height, width, 3))
    for row in prange(height):
        np.random.seed(row * 7919 + 11)
        o, d, p, s, n = np.empty(3), np.empty(3), np.empty(3), np.empty(3), np.empty(3)
        for col in range(width):
            tr = tg = tb = 0.0
            for q in range(ss * ss):
                u = ((col + (q % ss + 0.5) / ss) / width * 2 - 1) * cam[12]
                v = (1 - (row + (q // ss + 0.5) / ss) / height * 2) * cam[13]
                for k in range(3):
                    o[k] = cam[k]
                    d[k] = cam[9 + k] + cam[3 + k] * u + cam[6 + k] * v
                length = math.sqrt(d[0] ** 2 + d[1] ** 2 + d[2] ** 2)
                for k in range(3):
                    d[k] /= length
                t, i, f, cr, cg, cb, a = nearest(o, d, 1e9, boxes, faces, flags, nodes, atlas, False)
                if t < 0:
                    sr, sg, sb = sky(d, env)
                    tr, tg, tb = tr + sr, tg + sg, tb + sb
                    continue
                axis, sign = f // 2, -1.0 if f % 2 == 0 else 1.0
                for k in range(3):
                    n[k] = boxes[i, 6 + 3 * k + axis] * sign
                    p[k] = o[k] + d[k] * t + n[k] * 0.002
                if a < 0.75 or flags[i, 1] > 0:
                    glow = max(flags[i, 1], 1.0)
                    lr, lg, lb = cr * glow, cg * glow, cb * glow
                else:
                    face = 0.64 * n[0] ** 2 + (1.0 if n[1] > 0 else 0.55) * n[1] ** 2 + 0.82 * n[2] ** 2
                    # corner darkening: one short ray out of the surface
                    z, ang = np.random.random() * 2 - 1, np.random.random() * 6.2831853
                    w = math.sqrt(1 - z * z)
                    s[0], s[1], s[2] = n[0] + w * math.cos(ang), n[1] + w * math.sin(ang), n[2] + z
                    m = math.sqrt(s[0] ** 2 + s[1] ** 2 + s[2] ** 2) + 1e-9
                    for k in range(3):
                        s[k] /= m
                    ao = 1.0 if nearest(p, s, env[24], boxes, faces, flags, nodes, atlas, True)[0] < 0 else 0.42
                    mixn = 0.5 + 0.5 * n[1]
                    er = (env[9] + (env[6] - env[9]) * mixn) * face * ao
                    eg = (env[10] + (env[7] - env[10]) * mixn) * face * ao
                    eb = (env[11] + (env[8] - env[11]) * mixn) * face * ao
                    facing = n[0] * env[0] + n[1] * env[1] + n[2] * env[2]
                    if facing > 0 and env[3] + env[4] + env[5] > 0:
                        for k in range(3):
                            s[k] = env[k] + (np.random.random() - 0.5) * 0.04
                        if nearest(p, s, 1e9, boxes, faces, flags, nodes, atlas, True)[0] < 0:
                            er += env[3] * facing
                            eg += env[4] * facing
                            eb += env[5] * facing
                    for li in range(lights.shape[0]):
                        for k in range(3):
                            s[k] = lights[li, k] + (np.random.random() - 0.5) * 0.3 - p[k]
                        far = math.sqrt(s[0] ** 2 + s[1] ** 2 + s[2] ** 2) + 1e-9
                        if far >= lights[li, 3]:
                            continue
                        for k in range(3):
                            s[k] /= far
                        facing = n[0] * s[0] + n[1] * s[1] + n[2] * s[2]
                        if facing <= 0:
                            continue
                        if nearest(p, s, far, boxes, faces, flags, nodes, atlas, True)[0] < 0:
                            fall = (1 - far / lights[li, 3]) ** 1.6 * (0.35 + 0.65 * facing) * (0.5 + 0.5 * ao)
                            er += lights[li, 4] * fall
                            eg += lights[li, 5] * fall
                            eb += lights[li, 6] * fall
                    lr, lg, lb = cr * er, cg * eg, cb * eb
                if env[18] > 0:
                    clear = math.exp(-env[18] * max(0.0, t - env[19]))
                    lr = lr * clear + env[12] * (1 - clear)
                    lg = lg * clear + env[13] * (1 - clear)
                    lb = lb * clear + env[14] * (1 - clear)
                tr, tg, tb = tr + lr, tg + lg, tb + lb
            out[row, col, 0] = tr / (ss * ss)
            out[row, col, 1] = tg / (ss * ss)
            out[row, col, 2] = tb / (ss * ss)
    return out
