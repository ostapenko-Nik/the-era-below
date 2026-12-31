"""Builds every animal: geometry (Java layer classes), skin textures and glow maps. Run from the project root.

Units are model pixels (16 = one block before the renderer scales it). Ground is y = 24, animals face -z.
part = (name, parent, pivot, rotation, boxes); box = dict(p=(x, y, z), s=(w, h, d), k=paint kind, r=(top, bottom) shading range)
"""
import math, os
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = f"{ROOT}/src/main/resources/assets/lostworld/textures/entity"
JAVA = f"{ROOT}/src/client/java/com/lostworld/client/model"
RES = 2


def half(v):
    return max(0.5, round(v * 2) / 2)


def box(x, y, z, w, h, d, k="skin", r=None):
    return dict(p=(x, y, z), s=(half(w), half(h), half(d)), k=k, r=r or (y, y + h))


def mid(cx, cy, z, w, h, d, k="skin", r=None):
    """Box centred on cx, cy, starting at z."""
    w, h = half(w), half(h)
    return box(cx - w / 2, cy - h / 2, z, w, h, d, k, r)


def interp(keys, t):
    for a, b in zip(keys, keys[1:]):
        if a[0] <= t <= b[0]:
            f = (t - a[0]) / (b[0] - a[0])
            f = f * f * (3 - 2 * f)
            return [p + (q - p) * f for p, q in zip(a[1:], b[1:])]
    return list(keys[0][1:] if t < keys[0][0] else keys[-1][1:])


def loft(keys, step=3, axis="z", k="skin", fine=True, seg=13):
    """Solid body along an axis. keys: (position, centre, width, height). One box per 13 units, so shapes stay big and plain."""
    out, start, end = [], keys[0][0], keys[-1][0]
    n = max(1, round((end - start) / seg))
    step = (end - start) / n
    for i in range(n):
        a = start + i * step
        c, w, h = interp(keys, a + step * 0.42)
        if axis == "z":
            out.append(mid(0, c, a, w, h, step, k, (c - h / 2, c + h / 2)))
        else:
            out.append(box(-half(w) / 2, a, c - half(h) / 2, w, step, h, k, (start - 9, end + 9)))
            out[-1]["limb"] = True
    return out


def chain(prefix, parent, pivot, rots, lengths, sizes, axis="z", k="skin", extra=None):
    """Tail (axis z) or neck (axis y, growing upwards) made of jointed, tapering pieces."""
    parts = []
    for i, (rot, length) in enumerate(zip(rots, lengths)):
        (w0, h0), (w1, h1) = sizes[i], sizes[i + 1]
        if axis == "z":
            boxes = loft([(-1, 0, w0, h0), (length, 0, w1, h1)], 3, "z", k, i < 4)
        else:
            boxes = loft([(-length, 0, w1, h1), (1.5, 0, w0, h0)], 3, "y", k)
        name = f"{prefix}{i + 1}"
        boxes += (extra or {}).get(i, [])
        parts.append((name, parent, pivot, (rot, 0, 0), boxes))
        parent = name
        pivot = (0, 0, length) if axis == "z" else (0, -length, 0)
    return parts


def leg(name, x, hip, z, lengths, rots, girth, toes=3, claw=2.5, spread=1.0):
    """Thigh, shin, foot. Returns parts whose sole rests on the ground when hip = leg_height(...)."""
    a, b, c = lengths
    g = girth
    thigh = [box(-half(g * 0.45), -g * 0.75, -g * 0.8, g * 0.9, g * 0.75 + a * 0.55, g * 1.5, r=(-g, a + 9)), box(-half(g * 0.38), a * 0.45, -g * 0.55, g * 0.76, a * 0.55 + 1, g * 1.0, r=(-g, a + 9))]
    for part in thigh:
        part["limb"] = True
    shin = loft([(-1, 0, g * 0.66, g * 0.8), (b * 0.3, 0.4, g * 0.68, g * 0.86), (b, 0, g * 0.42, g * 0.46)], 2.5, "y")
    foot = loft([(-0.5, 0, g * 0.44, g * 0.46), (c, 0, g * 0.5, g * 0.5)], 2.5, "y", "foot", False)
    sole = [mid(0, 0.95, -g * 0.8, g * 0.86, 1.9, g * 1.15, "foot")]
    for i in range(toes):
        o = (i - (toes - 1) / 2) * g * 0.86 / toes
        sole.append(mid(o, 1.1, -g * 0.8 - claw, max(1, g * 0.16), 1.5, claw, "claw"))
    r1, r2, r3 = rots
    return [(f"{name}1", None, (x, hip, z), (r1, 0, 0), thigh), (f"{name}2", f"{name}1", (0, a, 0), (r2, 0, 0), shin),
            (f"{name}3", f"{name}2", (0, b, 0), (r3, 0, 0), foot), (f"{name}4", f"{name}3", (0, c, 0), (-(r1 + r2 + r3), 0, 0), sole)]


def hip_for(lengths, rots):
    a, b, c = lengths
    r1, r2, r3 = rots
    return 24 - 1.9 - (a * math.cos(r1) + b * math.cos(r1 + r2) + c * math.cos(r1 + r2 + r3))


def eyes(x, y, z, size=2):
    size = min(size, 1.5)
    return [box(-x - 0.3, y, z, 1, size, size, "eye"), box(x - 0.7, y, z, 1, size, size, "eye")]


def pair(x, *rest):
    """The same box on both sides."""
    b = box(x, *rest)
    m = dict(b)
    m["p"] = (-x - b["s"][0], *b["p"][1:])
    return [b, m]


def nostrils(tip, size=1.0):
    """Two dark holes that stand a hair out of the sides of the box at the tip of a snout."""
    (x, y, z), (w, h, _) = tip["p"], tip["s"]
    return pair(w / 2 - 0.4, y + h * 0.22, z + 0.7, 0.5, size, size, "dark")


def jaws(length, w, h, tip=0.6, teeth=2, gape=0.14):
    """Snout with nostrils and separate teeth, plus the hinged lower jaw."""
    top = loft([(-length, -h * 0.36, w * tip, h * 0.6), (-length * 0.5, -h * 0.46, w * 0.8, h * 0.82), (0, -h * 0.5, w, h)], 2.5)
    top += [mid(0, teeth / 2 - 0.2, -length + 0.4, w * tip * 0.96, teeth, length * 0.8, "teeth")]
    top += nostrils(top[0])
    low = loft([(-length + 0.6, 1.2, w * tip * 0.9, h * 0.26), (0, 1.4, w * 0.86, h * 0.4), (3, 1, w * 0.8, h * 0.4)], 3, "z", "skin", False)
    low += [mid(0, -teeth / 2 + 0.6, -length + 1, w * tip * 0.8, teeth * 0.8, length * 0.7, "lowteeth")]
    return top, low, gape


def theropod(torso, legs, girth, stance, neck, neckrot, necksize, tail, tailsize, snout, skull, arm, extras=None, tailrot=None, spine=None):
    rots = (-0.5, 1.02, -0.86)
    hip = hip_for(legs, rots)
    top, low, gape = jaws(*snout)
    sw, sh, sd = skull
    front, _, first = torso[0], 0, torso[0][0]
    parts = [("body", None, (0, hip, 0), (-0.06, 0, 0), loft(torso, 3, seg=9) + (spine or []))]
    parts += chain("neck", "body", (0, front[1] - front[3] * 0.14, first + 4), neckrot, neck, necksize, "y")
    level = -sum(neckrot) + 0.1
    head = [mid(0, -sh * 0.45, -sd * 0.55, sw, sh * 0.8, sd), mid(0, -sh * 0.5, -sd * 0.5, sw * 0.8, sh, sd * 0.86)]
    for b in top:
        b["p"] = (b["p"][0], b["p"][1], b["p"][2] - sd * 0.5)
        b["r"] = (-sh, 0)
    head += top + eyes(sw / 2, -sh * 0.78, -sd * 0.44)
    head += pair(sw * 0.22, -sh * 0.98, -sd * 0.56, sw * 0.3, 1.5, sd * 0.5, "accent")
    head += (extras or {}).get("head", [])
    parts.append(("head", f"neck{len(neck)}", (0, -neck[-1] + 1, 0), (level, 0, 0), head))
    for b in low:
        b["p"] = (b["p"][0], b["p"][1], b["p"][2] - sd * 0.5 - 1)
        b["r"] = (-6, 3)
    parts.append(("jaw", "head", (0, 0.2, 1), (gape, 0, 0), low))
    back = torso[-1]
    n = len(tail)
    parts += chain("tail", "body", (0, back[1], back[0] - 1), tailrot or [0.02] + [0.03] * (n - 1), tail, tailsize, "z", "skin", (extras or {}).get("tail"))
    aw, al = arm
    for s, x in (("r", -1), ("l", 1)):
        ax = x * (front[2] / 2 + 0.2)
        parts.append((f"arm_{s}1", "body", (ax, front[1] + front[3] * 0.22, first + 3), (0.5, 0, 0), loft([(-1, 0, aw, aw * 1.2), (al, 0, aw * 0.8, aw * 0.8)], 2, "y", "skin", False)))
        hand = loft([(0, 0, aw * 0.8, aw * 0.8), (al * 0.8, 0, aw * 0.7, aw * 0.6)], 2, "y", "skin", False)
        hand += [mid(o * aw * 0.35, al * 0.8 + 1, -0.6, 0.8, 2.4, 1, "claw") for o in (-1, 0, 1)]
        parts.append((f"arm_{s}2", f"arm_{s}1", (0, al, 0), (-1.25, 0, 0), hand))
        parts += leg(f"leg_{s}", x * stance, hip, 1, legs, rots, girth)
    return parts


def quadruped(torso, legs, girth, xs, zs, neck, neckrot, necksize, tail, tailsize, head, spine=None, tailrot=None, headrot=None, extras=None, toes=3, front=None, pitch=0.0, claw=1.2):
    """front: lengths of the front legs if they differ; pitch: how far the back is tilted (negative lifts the shoulders)."""
    front_rot, back_rot = (0.22, -0.4, 0.18), (-0.24, 0.46, -0.22)
    front = front or legs
    hip, shoulder = hip_for(legs, back_rot), hip_for(front, front_rot)
    parts = [("body", None, (0, hip, 0), (pitch, 0, 0), loft(torso, 3, seg=9) + (spine or []))]
    f = torso[0]
    parts += chain("neck", "body", (0, f[1] - f[3] * 0.1, f[0] + 3), neckrot, neck, necksize, "y")
    parts.append(("head", f"neck{len(neck)}", (0, -neck[-1] + 1, 0), (-sum(neckrot) - pitch if headrot is None else headrot, 0, 0), head[0]))
    parts.append(("jaw", "head", head[2], (0.06, 0, 0), head[1]))
    parts += head[3] if len(head) > 3 else []
    b = torso[-1]
    parts += chain("tail", "body", (0, b[1], b[0] - 1), tailrot or [-0.16 - pitch] + [0.04] * (len(tail) - 1), tail, tailsize, "z", "skin", (extras or {}).get("tail"))
    for s, x in (("r", -1), ("l", 1)):
        parts += leg(f"leg_f{s}", x * xs[0], shoulder, zs[0], front, front_rot, girth * 0.9, toes, claw)
        parts += leg(f"leg_b{s}", x * xs[1], hip, zs[1], legs, back_rot, girth, toes, claw)
    return parts


def keel(torso, height, k="skin", a=0.05, b=0.95):
    """A thin continuous crest over the spine, so the back does not end in flat steps."""
    out, z0, z1 = [], torso[0][0], torso[-1][0]
    n = 5
    for i in range(n):
        f0 = a + (b - a) * i / n
        z = z0 + (z1 - z0) * f0
        d = (z1 - z0) * (b - a) / n
        c, w, h = interp(torso, z + d / 2)
        rise = height * (0.55 + 0.45 * math.sin(math.pi * (i + 0.5) / n))
        out.append(mid(0, c - h / 2 - rise / 2 + 0.6, z, max(1.5, w * 0.34), rise + 1.2, d + 0.3, k, (c - h / 2, c + h / 2)))
    return out


def blade(prefix, parent, pivot, steps, k):
    """A horn made of jointed pieces that points along -z: (pitch, yaw, length, thickness)."""
    out = []
    for i, (pitch, yaw, length, g) in enumerate(steps):
        out.append((f"{prefix}{i + 1}", parent, pivot, (pitch, yaw, 0), [mid(0, 0, -length, g, g, length + 0.6, k)]))
        parent, pivot = f"{prefix}{i + 1}", (0, 0, -length + 0.2)
    return out


def feathered(parts, *names):
    """Turns the bare skin of the named limbs into plumage."""
    for name, _, _, _, boxes in parts:
        if name.rstrip("0123456789") in names:
            for b in boxes:
                if b["k"] == "skin":
                    b["k"] = "coat"
    return parts


def feathers(parts, wing, fan, sickle=0):
    """Quills on the forearms, a fan at the end of the tail and the raised claw of the raptors."""
    last = max(int(p[0][4:]) for p in parts if p[0].startswith("tail"))
    for name, _, _, _, boxes in parts:
        if name in ("arm_r2", "arm_l2"):
            boxes.append(mid(0, wing[1] * 0.5 - 0.5, -0.3, 0.5, wing[1], wing[0], "quill"))
        if name in ("arm_r1", "arm_l1"):
            boxes.append(mid(0, wing[1] * 0.3, 0.4, 0.5, wing[1] * 0.7, wing[0] * 0.7, "quill"))
        if name == f"tail{last}" and fan:
            boxes.append(mid(0, 0, -fan[1] * 0.4, fan[0], 0.5, fan[1], "quill"))
        if sickle and name in ("leg_r4", "leg_l4"):
            x = -1.5 if name == "leg_r4" else 1.5
            boxes.append(mid(-x, -1.4, -sickle * 1.5, 0.9, 1.6, sickle, "claw"))
    return parts


def guanlong():
    """An early tyrannosauroid: light, long-armed, with a tall thin crest over the snout."""
    torso = [(-12, -4, 5.5, 7.5), (-6, -3, 7.5, 10), (2, -3, 7.5, 9.5), (9, -4, 5, 6.5)]
    crest = [mid(0, -5.2, -11, 0.6, 4, 12, "crest"), mid(0, -7.8, -9.6, 0.6, 2, 9.4, "crest"), mid(0, -9.2, -7, 0.6, 1.4, 6, "crest")]
    parts = theropod(torso, (9, 10, 6.5), 5.4, 3.6, [6, 5.5], [0.95, -0.35], [(5, 6.6), (4.2, 5.2), (3.8, 4.4)],
                     [10, 10, 10, 9, 9], [(5, 6.6), (4.2, 5), (3.2, 3.8), (2.4, 2.6), (1.6, 1.8), (1, 1)],
                     (9, 4.2, 4.4, 0.6, 1.3), (4.8, 5, 6), (1.7, 5.5), extras={"head": crest})
    return feathered(parts, "body", "neck", "tail")


def dakotaraptor():
    """A big raptor: quilled arms, stiff tail with a fan, a sickle claw held off the ground."""
    torso = [(-13, -4, 6.5, 8.5), (-6, -3, 9, 11.5), (2, -3, 9, 11), (10, -4, 6, 7.5)]
    parts = theropod(torso, (9.5, 10.5, 7), 6.4, 4, [6, 6], [0.8, -0.34], [(7, 8.5), (5.6, 6.6), (4.8, 5.4)],
                     [11, 11, 10, 9], [(6, 7.6), (4.6, 5.4), (3.2, 3.6), (2.2, 2.4), (1.4, 1.4)],
                     (9, 4.6, 4.8, 0.6, 1.4), (5.4, 5.6, 7), (2, 6.4))
    return feathers(feathered(parts, "body", "neck", "tail", "arm_r", "arm_l"), (7, 9), (13, 15), 3.4)


def troodon():
    """Small and clever, with large eyes that look ahead."""
    torso = [(-10, -4, 5, 6.5), (-4, -3, 6.5, 8.5), (3, -3, 6.2, 8), (8, -4, 4.4, 5.6)]
    parts = theropod(torso, (8, 9.5, 7), 4.6, 3, [5.5, 5], [0.74, -0.34], [(4.8, 5.8), (3.8, 4.4), (3.4, 3.8)],
                     [9, 9, 9, 8], [(4.4, 5.4), (3.2, 3.8), (2.4, 2.6), (1.6, 1.8), (1, 1)],
                     (6.4, 3.6, 3.6, 0.6, 1), (4.6, 4.8, 5.4), (1.4, 5), extras={"head": pair(1.75, -4.1, -3.4, 0.9, 1.9, 1.9, "eye")})
    return feathers(feathered(parts, "body", "neck", "tail", "arm_r", "arm_l"), (4.4, 6), (8, 10), 2.2)


def archaeopteryx():
    """No bigger than a raven: toothed snout, clawed wings, a long bony tail edged with feathers."""
    torso = [(-7, -3, 5, 6), (-2, -2.5, 6.5, 7.5), (4, -3, 5, 5.5)]
    parts = theropod(torso, (5, 6, 4), 3.4, 2.4, [4, 4], [0.66, -0.36], [(4, 4.6), (3.2, 3.6), (3, 3.2)],
                     [7, 7, 7], [(3.6, 4), (2.4, 2.6), (1.6, 1.8), (1, 1)],
                     (5, 2.6, 2.6, 0.6, 0.8), (3.8, 4, 4.6), (1.3, 4))
    parts = feathers(feathered(parts, "body", "neck", "tail", "arm_r", "arm_l"), (9.5, 6.5), (9, 11))
    # Folded against the flank: elbow back, feathers along the body. In flight the shoulder swings the whole panel out.
    turned = {"arm_r1": 1.25, "arm_l1": 1.25, "arm_r2": -1.0, "arm_l2": -1.0}
    parts = [(p[0], p[1], p[2], (turned.get(p[0], p[3][0]), p[3][1], p[3][2]), p[4]) for p in parts]
    for name, _, _, _, boxes in parts:
        if name == "tail2":
            boxes.append(mid(0, 0, 0, 7, 0.5, 7.4, "quill"))
    return parts


def diplodocus():
    """Whip-tailed giant that carries its neck low and far ahead; hips a little above the shoulders."""
    torso = [(-17, -1, 9, 12), (-9, 0, 14, 18), (1, -1, 15, 19), (10, -2, 12, 15), (17, -3, 8, 10)]
    head = [mid(0, -2, -4.6, 4.6, 4.2, 6), mid(0, -1.2, -9.4, 4, 2.8, 5.4), mid(0, -4, -4, 2.6, 0.8, 3.4)] + eyes(2.3, -3.4, -2.6)
    head += pair(0.4, -2.8, -7.4, 1, 0.5, 1, "dark")
    jaw = [mid(0, 0.8, -8.8, 3.6, 1.5, 9)]
    parts = quadruped(torso, (12, 12, 3.5), 7.6, (5.4, 5.4), (-11, 11), [12, 12, 12, 11, 10, 9], [1.02, 0.08, 0.06, 0.06, 0.04, 0.04],
                      [(9, 11), (7.4, 8.6), (6, 7), (5, 5.8), (4.2, 5), (3.6, 4.2), (3.2, 3.6)],
                      [12, 12, 12, 12, 11, 11, 10, 10], [(8, 10), (6.4, 8), (5, 6.2), (3.8, 4.6), (2.8, 3.2), (2, 2.2), (1.4, 1.5), (1, 1), (1, 1)],
                      (head, jaw, (0, 0.4, 0)), spine=keel(torso, 1.4), toes=4, front=(10.5, 11, 3.5), pitch=0.05, claw=0.8)
    # The row of small horny spines along the back and the root of the tail.
    for name, _, _, _, boxes in parts:
        if name == "body":
            for z in range(-14, 16, 5):
                c, w, h = interp(torso, z)
                boxes.append(mid(0, c - h / 2 - 1.6, z, 0.8, 2.6, 2, "accent"))
        if name in ("tail1", "tail2"):
            for z in (2, 7):
                boxes.append(mid(0, (-6 if name == "tail1" else -4.6) + z * 0.08, z, 0.8, 2, 1.8, "accent"))
    return parts


def bony(torso, spots, k="crest"):
    """Diamond plates standing on the back: (z, offset, size)."""
    out = []
    for z, x, size in spots:
        c, w, h = interp(torso, z)
        top = c - h / 2 + 0.6
        for y0, y1, wide in ((0, 0.3, 0.62), (0.25, 0.68, 1.0), (0.64, 0.88, 0.66), (0.84, 1.02, 0.34)):
            out.append(mid(x, top - size * (y0 + y1) / 2, z - size * wide * 0.42, 0.9, size * (y1 - y0) + 0.3, size * wide * 0.84, k))
    return out


def stegosaurus():
    """Arched back highest over the hips, a tiny head near the ground, two staggered rows of plates, four tail spikes."""
    torso = [(-16, 1, 9, 11), (-9, 0, 13, 17), (0, -1.5, 15, 20), (9, -2, 13.5, 18), (16, -1, 9, 12)]
    plates = bony(torso, [(-13, 1.4, 6), (-8.6, -1.4, 8), (-4, 1.6, 10), (1, -1.6, 12), (6.4, 1.6, 12.5), (11.6, -1.4, 10), (15.6, 1.2, 7.5)])
    head = [mid(0, -1.8, -4.4, 4.4, 4, 5.6), mid(0, -1, -8.6, 3.2, 2.8, 4.8), mid(0, -0.8, -10, 2.4, 2.4, 1.8, "beak")] + eyes(2.2, -3, -2.8)
    jaw = [mid(0, 0.8, -9, 2.8, 1.5, 9)]
    parts = quadruped(torso, (12, 10, 3), 7.4, (5.6, 5.6), (-10, 9), [6, 6], [1.42, 0.06], [(8, 9), (6, 7), (4.6, 5)],
                      [10, 10, 10, 9], [(8, 10), (6, 7.4), (4.2, 5), (3, 3.4), (1.8, 2)], (head, jaw, (0, 0.6, 0)),
                      spine=keel(torso, 1.4) + plates, toes=4, front=(7.5, 7, 3), pitch=0.16, claw=0.8, headrot=-1.2)
    for name, _, _, _, boxes in parts:
        if name in ("tail1", "tail2"):
            r = 5 if name == "tail1" else 3.6
            for z, x, size in ((2.4, -1, 6.4), (7, 1, 5)):
                size *= 1 if name == "tail1" else 0.66
                boxes += [mid(x, -r - size * 0.2, z - size * 0.4, 0.9, size * 0.7, size * 0.8, "crest"), mid(x, -r - size * 0.68, z - size * 0.24, 0.9, size * 0.4, size * 0.48, "crest")]
    for n, x in (("r", -1), ("l", 1)):
        for i, z in enumerate((3, 6.6)):
            parts += blade(f"spike_{n}{i}", "tail4", (x * 0.8, -0.6, z), [(-0.5, x * -2.1, 5, 1.6), (-0.06, 0, 4.4, 1)], "horn")
    return parts


def kentrosaurus():
    """Small plates over the shoulders that turn into paired spikes towards the tail, and one long spike on each flank."""
    torso = [(-13, 0, 8, 9.5), (-7, -0.5, 11.5, 13.5), (1, -1.5, 12.5, 15), (8, -1.5, 10.5, 13), (13, -1, 7, 9)]
    plates = bony(torso, [(-11, 1.8, 4), (-11, -1.8, 4), (-6.6, 2, 5.4), (-6.6, -2, 5.4), (-2, 2, 6), (-2, -2, 6)])
    head = [mid(0, -1.6, -4, 4, 3.8, 5), mid(0, -0.9, -7.6, 3, 2.6, 4.2), mid(0, -0.7, -9, 2.2, 2.2, 1.8, "beak")] + eyes(2, -2.8, -2.6)
    jaw = [mid(0, 0.8, -8, 2.6, 1.4, 8)]
    parts = quadruped(torso, (9.5, 8, 2.8), 6.4, (5, 5), (-8, 7), [5, 5], [1.36, 0.02], [(7, 8), (5.4, 6), (4.2, 4.6)],
                      [9, 9, 9, 8], [(6.5, 8), (5, 6), (3.6, 4.2), (2.6, 2.8), (1.6, 1.6)], (head, jaw, (0, 0.6, 0)),
                      spine=keel(torso, 1), toes=3, front=(6.6, 6, 2.8), pitch=0.12, claw=0.8, headrot=-1.1)
    parts[0][4].extend(plates)
    for n, x in (("r", -1), ("l", 1)):
        for i, (parent, y, z, long) in enumerate((("body", -8.4, 3.4, 5), ("body", -7.6, 8.6, 5.4), ("tail1", -3.4, 3, 5.4), ("tail2", -2.6, 3, 5), ("tail3", -1.8, 3, 4.6), ("tail4", -0.8, 5.6, 5.4))):
            parts += blade(f"spike_{n}{i}", parent, (x * 1.4, y, z), [(-0.95, x * -2.7, long, 1.6), (0.12, 0, long * 0.8, 0.9)], "horn")
        parts += blade(f"flank_{n}", "body", (x * 5, 0.6, 5), [(-0.12, x * -1.95, 6, 1.8), (-0.04, x * -0.12, 5, 1)], "horn")
    return parts


def iguanodon():
    """Heavy plant eater with a horse-like head, a horny beak and a spike for a thumb."""
    torso = [(-17, -1, 9, 12), (-9, -0.5, 13.5, 18), (1, -2, 14.5, 19), (10, -3, 11.5, 15), (16, -3, 8.5, 11)]
    head = [mid(0, -2.4, -6, 6, 6.6, 8), mid(0, -1.6, -11, 4.6, 5, 6), mid(0, -1, -14, 3.8, 3.8, 3.6), mid(0, -0.4, -15.4, 3.4, 3.4, 2.4, "beak"), mid(0, -5.6, -5.4, 4.2, 0.9, 6, "skin")] + eyes(3, -4.2, -4.6)
    head += pair(1.6, -2.2, -13.4, 0.5, 1, 1.4, "dark")
    jaw = [mid(0, 1, -12, 4.2, 2.6, 13), mid(0, 1, -14.4, 3, 2, 3, "beak")]
    parts = quadruped(torso, (12, 11, 3.5), 8, (5.4, 5.4), (-11, 8), [7, 7], [0.98, -0.24], [(9, 11), (7, 8.4), (6, 6.8)],
                      [12, 12, 11, 10], [(8.6, 11), (6.6, 8.4), (4.6, 5.6), (2.8, 3.2), (1.4, 1.4)], (head, jaw, (0, 1, 0)),
                      spine=keel(torso, 2), toes=3, front=(9.5, 9, 3), pitch=0.02, claw=1.4)
    for name, _, _, boxes in ((p[0], p[1], p[2], p[4]) for p in parts):
        if name[:6] in ("leg_fr", "leg_fl"):
            for b in boxes:
                # Front limbs are half as thick as the hind ones.
                b["p"] = (b["p"][0] * 0.72, b["p"][1], b["p"][2] * 0.72)
                b["s"] = (half(b["s"][0] * 0.72), b["s"][1], half(b["s"][2] * 0.72))
            if name.endswith("4"):
                x = 1 if name == "leg_fr4" else -1
                boxes.append(mid(x * 2.9, -2.4, -1.6, 1, 3, 1.2, "claw"))
    return parts


def ridge(torso, count, size, k="accent", lift=0.0, offset=0.0, gap=0.0):
    """Plates or spikes along the back, a few large ones."""
    out, a, b = [], torso[0][0] + 2, torso[-1][0] - 2
    n = max(3, count // 2)
    for i in range(n):
        z = a + (b - a) * (i + 0.5) / n
        c, w, h = interp(torso, z)
        s = size * (0.7 + 0.5 * math.sin(math.pi * (i + 0.5) / n))
        for side in ((-1, 1) if offset else (0,)):
            y = c - h / 2 * (1 - 0.35 * (offset > 0)) - lift
            out.append(mid(side * offset * w, y - s * 0.35, z - s * 0.5, max(1, s * 0.34), s * 1.3, s * 1.1, k))
    return out


# ---- species -------------------------------------------------------------------------------------------------

def tyrannosaur():
    """After the measured restoration: head 162, neck 120, tail 594, top of the hip 356 cm."""
    torso = [(-21, -5, 11, 14), (-13, -3, 15, 19), (-4, -2.5, 15, 20), (5, -4, 12.5, 17), (12, -5.5, 10, 13)]
    brow = pair(1.6, -9.8, -8.5, 2.6, 2, 3.5, "accent") + [mid(0, -6.6, -14, 3, 1.4, 7, "accent")]
    cheeks = pair(3.4, -8, -3.6, 2.4, 8.5, 6)
    return theropod(torso, (13, 13, 8), 10.5, 7, [7, 6], [1.0, -0.42], [(11, 15), (10, 12.5), (9, 11)],
                    [13, 12, 12, 11, 10], [(10, 13), (8, 10.5), (6, 8), (4.5, 5.5), (3, 3.5), (1.5, 1.5)],
                    (13, 8.5, 9.5, 0.74, 2), (10.5, 11, 10), (2, 4), spine=keel(torso, 2),
                    extras={"head": brow + cheeks})


def baryonyx():
    """Long straight neck, gharial jaws, strong arms with one huge claw."""
    tip = mid(0, -1.8, -21.4, 5, 3.6, 3.4)
    torso = [(-19, -5, 8.5, 11), (-11, -4, 11.5, 15), (-1, -4, 12, 16), (8, -5, 10, 13), (14, -6, 8, 10.5)]
    parts = theropod(torso, (11, 11, 7), 8, 5.5, [8, 7], [1.12, -0.3], [(8, 11), (7, 8.5), (6, 7)],
                     [12, 12, 12, 11, 10], [(8, 10.5), (6.5, 8.5), (5, 6.5), (3.5, 4.5), (2.5, 3), (1, 1.5)],
                     (17, 5.5, 5.5, 0.56, 1.5), (6.5, 6.5, 8), (3.4, 7), spine=keel(torso, 3.4, "accent"),
                     extras={"head": [mid(0, -6.6, -8, 1, 2, 5, "crest")] + [tip] + nostrils(tip)})
    for name, _, _, _, boxes in parts:
        if name in ("arm_r2", "arm_l2"):
            boxes.append(mid(0, 9, -1.6, 1.2, 4, 1.8, "claw"))
    return parts


def dilophosaur():
    """Slender, with a pair of rounded crests from the nostrils to the back of the skull."""
    torso = [(-14, -4, 6, 8.5), (-7, -3, 8.5, 11.5), (2, -3, 8.5, 11.5), (10, -4, 6, 8)]
    crest = []
    for s in (-1, 1):
        crest += [mid(s * 1.7, -5.6, -11, 0.5, 3.8, 13, "crest"), mid(s * 1.8, -8, -9.5, 0.5, 2, 10, "crest"), mid(s * 1.9, -9.4, -7.4, 0.5, 1.4, 6, "crest")]
    return theropod(torso, (10, 10.5, 7), 6, 4, [7, 6], [0.95, -0.35], [(6, 8), (5, 6), (4.2, 5)],
                    [11, 11, 11, 10, 9], [(6, 8), (5, 6), (4, 4.5), (2.8, 3), (1.8, 2), (1, 1)],
                    (9.5, 4.8, 4.8, 0.62, 1.5), (5.4, 5.6, 7), (1.8, 5), spine=keel(torso, 1.4), extras={"head": crest})


def cryolophosaur():
    """Hunter of the polar forests. The crest stands across the skull like a comb, not along it."""
    torso = [(-15, -5, 8, 10.5), (-8, -4, 11, 14), (2, -3.5, 11, 14), (11, -4, 7.5, 9.5)]
    crest = [mid(0, -7.4, -6.2, 6.4, 3, 1, "crest"), mid(0, -9.2, -5.8, 8.6, 2.6, 1, "crest"), mid(0, -10.8, -5.4, 6.4, 1.4, 1, "crest")] + pair(3.4, -11.4, -5.4, 1, 3, 1, "crest") + pair(0.9, -12.2, -5.2, 1, 2, 1, "crest")
    parts = theropod(torso, (10, 10.5, 7), 7.4, 5, [7, 6], [0.95, -0.36], [(8, 10), (6.8, 8), (6, 6.8)],
                     [11, 11, 11, 10, 9], [(7.6, 9.6), (6.2, 7.4), (4.8, 5.4), (3.2, 3.6), (2, 2.2), (1, 1)],
                     (10, 6, 6, 0.64, 1.9), (7, 7, 8), (2.2, 6), spine=keel(torso, 1.4), extras={"head": crest})
    return feathered(parts, "neck")


def rimecrest():
    """Original boss: a giant of that kind, grown into the ice it guards. The parts named rime fall off with its armour."""
    parts = cryolophosaur()
    r = np.random.default_rng(11)

    def shards(x, y, z, n, long, spread, sides=(-1, 1)):
        out = []
        for i in range(n):
            q = (i + 0.5) / n
            t = long * (0.6 + 0.5 * r.random())
            w = 1.6 + 1.4 * r.random()
            for s in sides:
                out.append(mid(s * (x * (0.7 + 0.4 * r.random())), y - t / 2 + 2.4 * r.random(), z + spread * q, w, t, w + 0.6, "ice"))
        return out
    plates = [mid(0, -9.6, -14, 9, 3, 11, "ice"), mid(0, -10.4, -2, 10, 3, 12, "ice"), mid(-6, -5, -9, 1.6, 8, 14, "ice"), mid(6, -5, -9, 1.6, 8, 14, "ice")]
    parts.append(("rime_body", "body", (0, 0, 0), (0, 0, 0), plates + shards(3.6, -9, -14, 5, 9, 24)))
    parts.append(("rime_neck", "neck1", (0, 0, 0), (0, 0, 0), [mid(0, -4, 2.4, 6, 8, 3, "ice")] + shards(1.8, -1, 4, 2, 6, 3)))
    parts.append(("rime_head", "head", (0, 0, 0), (0, 0, 0), [mid(0, -5.6, -13, 4.4, 1.6, 7, "ice")] + shards(3.4, -8, -5, 2, 7, 5)))
    for i in (1, 2, 3):
        parts.append((f"rime_tail{i}", f"tail{i}", (0, 0, 0), (0, 0, 0), [mid(0, -4.6 + i * 0.7, 1, 6.4 - i * 1.2, 2, 8, "ice")] + shards(1.6, -3.6 + i * 0.6, 1, 2, 7 - i, 8)))
    return parts


def leaellynasaura():
    """Small plant eater of the polar night: huge eyes, a warm coat and a tail three times as long as the rest."""
    torso = [(-10, -4, 5.5, 7.5), (-4, -3, 8, 10), (3, -3, 8, 10), (9, -4, 5.4, 7)]
    return feathered(theropod(torso, (7.5, 9, 6.5), 5, 3.4, [4.6, 4.4], [0.7, -0.3], [(5, 6.4), (4.2, 5), (3.8, 4.4)],
                              [11, 11, 11, 11, 11, 10, 9], [(5.6, 6.6), (5, 5.6), (4.4, 4.8), (3.8, 4), (3.2, 3.4), (2.6, 2.8), (2, 2.2), (1.4, 1.4)],
                              (4, 4, 3.8, 0.7, 0.5), (5.2, 5.4, 6), (1.4, 4), extras={"head": pair(2, -4.4, -3.6, 0.9, 2.2, 2.2, "eye")}), "body", "neck", "tail")


def pachycephalosaur():
    """Upright on two legs, deep belly, a smooth dome ringed with knobs."""
    torso = [(-13, -4, 7, 9.5), (-6, -2.5, 11, 14), (3, -2.5, 11.5, 14), (11, -4, 7.5, 10)]
    dome = [mid(0, -5.4, -5.6, 5.6, 2.6, 7.6, "dome"), mid(0, -7, -4.8, 4.6, 1.4, 6, "dome"), mid(0, -7.9, -3.8, 3, 0.8, 4, "dome")]
    dome += [mid(x, -5.2, 2.4, 1, 1.4, 1.8, "horn") for x in (-2.4, 0, 2.4)] + pair(2.6, -4.6, 0, 1, 1.4, 1.4, "horn") + pair(0.8, -4.4, -7.4, 1, 1, 1, "horn")
    return theropod(torso, (9, 8.5, 6), 7, 4.6, [5, 5], [0.72, -0.3], [(6.5, 8.5), (5.5, 6.5), (4.6, 5.6)],
                    [10, 10, 10, 9], [(7.5, 10), (6, 7), (4.5, 5), (3, 3), (1, 1.5)],
                    (4.5, 4.4, 4, 0.66, 0.5), (6, 6, 7), (1.8, 4.5), spine=keel(torso, 1.4), extras={"head": dome})


def brachiosaur():
    """Giraffe build: front legs longer than the hind ones, sloping back, long neck, short tail."""
    torso = [(-20, -3, 13, 16), (-12, -1, 19, 23), (-1, 0, 20, 24), (9, 0, 16, 19), (16, -1, 10, 12)]
    head = [mid(0, -3, -5, 6, 5, 7), mid(0, -1.8, -11, 5.4, 3.4, 7), mid(0, -5.8, -6.4, 3.4, 2.4, 5, "skin"), mid(0, -7, -5, 2.2, 1.2, 3, "accent")] + eyes(3, -4.4, -2.6)
    # The arch of the nose comes down to the snout.
    head += [mid(0, -4, -7.6, 3, 2.6, 3)] + pair(0.5, -7, -5.4, 1, 0.6, 1, "dark")
    jaw = [mid(0, 0.9, -10.4, 4.6, 1.8, 10.4)]
    return quadruped(torso, (12, 12, 3.5), 9, (7.4, 6.6), (-13, 10), [13, 13, 12, 12, 10], [0.92, -0.16, -0.18, -0.16, -0.12],
                     [(13, 15), (10, 11.5), (8, 9), (6.6, 7.4), (5.4, 6), (4.6, 5)],
                     [10, 10, 10, 9], [(10, 12), (7.5, 9), (5, 6), (3, 3.4), (1.4, 1.4)], (head, jaw, (0, 0.4, 0)),
                     spine=keel(torso, 1.6), toes=4, front=(16, 15, 4), pitch=-0.2, claw=0.8)


def triceratops():
    """Hips above the shoulders, a skull a quarter of the body long, and a frill that grows out of it and leans back."""
    torso = [(-17, -1, 12, 14), (-9, 0, 17, 19), (2, -1, 18, 20), (12, -1, 13, 15), (17, 0, 9, 10)]
    head = [mid(0, -1.6, -7, 10, 10, 9), mid(0, -0.4, -13, 7.5, 8, 7), mid(0, 1, -17.5, 4.4, 6, 5), mid(0, 3.4, -19.4, 2.4, 5, 3, "horn"), mid(0, -4, -15.4, 2, 3, 2.4, "horn"), mid(0, -5.8, -15.6, 1, 2, 1.4, "horn")]
    head += pair(3.6, 0.6, -4, 3, 4.6, 5) + eyes(5, -3.4, -6) + pair(2, -1, -17.6, 0.6, 1.4, 1.4, "dark")
    jaw = [mid(0, 1.2, -13, 5.4, 3.6, 14), mid(0, 1, -17.4, 3, 2.6, 5, "horn")]
    frill = [mid(0, -5.4, -1, 19, 9, 1.5, "frill"), mid(0, -11, -1, 15, 4.6, 1.5, "frill"), mid(0, -1.4, -1.6, 12, 4, 3), mid(0, -13.4, -0.8, 9, 1.4, 1.4, "frill")]
    frill += [mid(x, y, -0.8, 1.8, 1.8, 1.2, "horn") for x, y in ((-3, -14.4), (3, -14.4), (-6.6, -13.4), (6.6, -13.4), (-8.8, -10.4), (8.8, -10.4), (-9.8, -6.6), (9.8, -6.6), (-9.6, -2.8), (9.6, -2.8))]
    more = [("frill", "head", (0, -5, 1.4), (-0.72, 0, 0), frill)]
    for n, s in (("r", -1), ("l", 1)):
        more += blade(f"brow_{n}", "head", (s * 3.4, -5.6, -6), [(-0.75, s * -0.16, 6, 2.6), (0.12, s * 0.02, 6, 1.9), (0.16, s * 0.08, 5, 1.1)], "horn")
    return quadruped(torso, (10, 9, 3), 8.5, (7, 6.6), (-11, 10), [5, 4], [1.24, -0.1], [(12, 13), (11, 12), (10, 11)],
                     [9, 9, 8], [(9, 10), (6.5, 7), (4, 4), (1.5, 1.5)], (head, jaw, (0, 4, 0), more), headrot=-0.86, spine=keel(torso, 1.6), toes=4, front=(8, 8, 3), pitch=0.08)


def ankylosaur():
    """Low and very wide. Rows of oval plates, spikes along the flanks, a broad club on a stiff tail."""
    torso = [(-15, -1, 13, 9), (-7, -1.5, 21, 13), (4, -2, 23, 14), (12, -1.5, 17, 12), (18, -0.5, 9, 8)]
    armour = [mid(0, interp(torso, z)[0] - interp(torso, z)[2] / 2 - 0.4, z, interp(torso, z)[1] * 0.62, 2, 7, "skin") for z in (-12, -5, 2, 9)]
    for i in range(6):
        z = -13 + i * 5.4
        c, w, h = interp(torso, z + 1.5)
        top = c - h / 2
        for off, lift, size in ((0.13, 1.8, 3.4), (0.4, 0.2, 3.8)):
            for s in (-1, 1):
                armour.append(mid(s * off * w, top - lift, z, size, 1.4, 3.6, "scute"))
        for s in (-1, 1):
            armour.append(mid(s * (w / 2 + 1), c - 0.5 + (i % 2), z + 0.4, 3.4, 1.8, 2.6, "horn"))
    head = [mid(0, -1.2, -7, 9, 6, 8), mid(0, -0.4, -11, 7, 4.6, 5), mid(0, 0.4, -12.6, 5, 3, 2, "horn"), mid(0, -4.4, -7, 7, 1.2, 7, "scute")] + eyes(4.5, -2.6, -6)
    head += pair(3.6, -5, -0.6, 2.4, 2, 3.4, "horn") + pair(3.8, 1, -0.6, 2.4, 1.8, 3, "horn") + pair(0.6, -0.4, -12.8, 0.8, 0.8, 0.8, "dark")
    jaw = [mid(0, 0.9, -11, 5.4, 2, 11)]
    club = [mid(0, 0, 7, 11, 4.4, 6, "scute"), mid(0, 0, 6, 8, 5.4, 9, "scute"), mid(0, 0, 12.4, 6, 3.6, 3, "scute")]
    return quadruped(torso, (7, 6, 2.5), 7, (8, 7.6), (-10, 10), [5], [1.2], [(10, 8.5), (8.5, 7)],
                     [9, 9, 9, 9], [(9, 8), (7, 6), (5, 4.4), (3.6, 3), (3, 3)], (head, jaw, (0, 1.8, 0)), headrot=-1.08,
                     spine=armour, tailrot=[-0.02, 0, 0, 0], extras={"tail": {3: club}}, toes=4, front=(6, 5.5, 2.5), pitch=0.07)


def pteranodon():
    """Small body, huge head: a toothless beak balanced by a long crest. The wing tapers to the tip of the fourth finger."""
    body = [mid(0, 0, -6, 6.4, 6, 7), mid(0, 0.3, 1, 5, 5, 6), mid(0, 0.6, 7, 3, 3, 3)]
    parts = [("body", None, (0, 16, 0), (0, 0, 0), body)]
    parts += chain("neck", "body", (0, -0.8, -5), [1.2, -0.1], [4.5, 4.5], [(4, 4.6), (3.4, 3.8), (3, 3.4)], "y")
    head = [mid(0, -1.2, -4, 3.6, 4, 6), mid(0, -0.9, -9.4, 2.6, 2.8, 6, "beak"), mid(0, -0.4, -15, 1.6, 1.8, 6, "beak"), mid(0, 0, -20, 0.8, 1, 5.4, "beak")] + eyes(1.8, -2.4, -2.4)
    parts.append(("head", "neck2", (0, -4, 0), (-1.0, 0, 0), head))
    parts.append(("jaw", "head", (0, 0.8, -1), (0.06, 0, 0), [mid(0, 0.3, -8, 2.2, 1.4, 8.4, "beak"), mid(0, 0.1, -17, 1, 0.9, 9.4, "beak")]))
    parts.append(("crest1", "head", (0, -2.4, -3), (0.42, 0, 0), [mid(0, 0, 0, 1, 3.6, 8, "crest")]))
    parts.append(("crest2", "crest1", (0, 0, 7.4), (0.1, 0, 0), [mid(0, -0.3, 0, 1, 2.6, 7, "crest")]))
    parts.append(("crest3", "crest2", (0, -0.3, 6.6), (0.08, 0, 0), [mid(0, -0.2, 0, 0.5, 1.5, 5, "crest")]))
    for s, m in (("r", -1), ("l", 1)):
        def wing(name, parent, pivot, span, chord, bone, sweep):
            x = 0 if m > 0 else -span
            deep = max(chord)
            skin = dict(p=(x, -0.25, 0.6), s=(half(span), 0.5, half(deep)), k="membrane", r=(-1, 1), taper=(chord if m > 0 else chord[::-1], deep))
            parts.append((name, parent, pivot, (0, m * sweep, 0), [box(x, -bone / 2 - 0.2, -bone / 2, span + (0.4 if m > 0 else 0), bone, bone, "skin"), skin]))
        wing(f"wing_{s}1", "body", (m * 2.8, -1.8, -4), 13, (14, 10.5), 2, 0.12)
        wing(f"wing_{s}2", f"wing_{s}1", (m * 13, 0, 0), 13, (10.5, 7.5), 1.5, 0.0)
        wing(f"wing_{s}3", f"wing_{s}2", (m * 13, 0, 0), 17, (7.5, 0.4), 1, -0.3)
        for q in range(3):
            parts[-2][4].append(mid(m * (11.4 + q * 0.7), 0, -3, 0.5, 0.6, 2.4, "claw"))
        parts.append((f"leg_{s}1", "body", (m * 1.4, 1, 7), (1.25, 0, 0), loft([(0, 0, 1.6, 1.8), (6, 0, 1, 1)], 2, "y", "skin", False)))
        parts.append((f"leg_{s}2", f"leg_{s}1", (0, 6, 0), (0.2, 0, 0), loft([(0, 0, 1, 1), (5, 0, 1, 1)], 2.5, "y", "foot", False) + [mid(0, 5.4, -2, 1.6, 0.8, 2.6, "claw")]))
    return parts


def sails(parts, root, spans, chords, bones, claw=2.4, rake=-0.3):
    """Both wings: three bones each with skin behind them, and three free fingers at the wrist."""
    for s, m in (("r", -1), ("l", 1)):
        parent, pivot = "body", (m * root[0], root[1], root[2])
        for i, (span, bone) in enumerate(zip(spans, bones)):
            chord = (chords[i], chords[i + 1])
            x, deep = (0 if m > 0 else -span), max(chord)
            skin = dict(p=(x, -0.25, 0.6), s=(half(span), 0.5, half(deep)), k="membrane", r=(-1, 1), taper=(chord if m > 0 else chord[::-1], deep))
            boxes = [box(x, -bone / 2 - 0.2, -bone / 2, span + (0.4 if m > 0 else 0), bone, bone, "skin"), skin]
            if i == 1:
                boxes += [mid(m * (span - 1.6 + q * 0.7), 0, -claw - 0.6, 0.5, 0.6, claw, "claw") for q in range(3)]
            parts.append((f"wing_{s}{i + 1}", parent, pivot, (0, m * (0.12, 0, rake)[i], 0), boxes))
            parent, pivot = f"wing_{s}{i + 1}", (m * span, 0, 0)


def shanks(parts, x, y, z, a, b, g):
    for s, m in (("r", -1), ("l", 1)):
        parts.append((f"leg_{s}1", "body", (m * x, y, z), (1.25, 0, 0), loft([(0, 0, g * 1.6, g * 1.8), (a, 0, g, g)], 2, "y", "skin", False)))
        parts.append((f"leg_{s}2", f"leg_{s}1", (0, a, 0), (0.2, 0, 0), loft([(0, 0, g, g), (b, 0, g, g)], 2.5, "y", "foot", False) + [mid(0, b + 0.4, -g * 2, g * 1.6, 0.8, g * 2.6, "claw")]))


def quetzalcoatlus():
    """Built like a giraffe that learned to fly: a neck as long as the body and legs together, a spear for a beak."""
    body = [mid(0, 0, -7, 6.6, 6.6, 8), mid(0, 0.4, 1, 5.4, 5.6, 7), mid(0, 0.8, 8, 3.4, 3.4, 3)]
    parts = [("body", None, (0, 16, 0), (0, 0, 0), body)]
    parts += chain("neck", "body", (0, -1, -6), [1.12, 0.02, -0.14], [11, 11, 10], [(5, 5.4), (4, 4.4), (3.6, 4), (3.4, 3.8)], "y")
    head = [mid(0, -1.2, -5, 4, 4.6, 7), mid(0, -1, -12, 3, 3.2, 7.4, "beak"), mid(0, -0.5, -20, 2.2, 2.2, 8.4, "beak"), mid(0, 0, -28, 1.2, 1.3, 8.4, "beak")] + eyes(2, -2.6, -3)
    parts.append(("head", "neck3", (0, -10, 0), (-1.0, 0, 0), head))
    parts.append(("jaw", "head", (0, 1, -1), (0.05, 0, 0), [mid(0, 0.3, -11, 2.6, 1.5, 11, "beak"), mid(0, 0.1, -27, 1.3, 1, 16.4, "beak")]))
    parts.append(("crest1", "head", (0, -3.2, -7), (0.2, 0, 0), [mid(0, -1.6, 0, 1, 4.4, 8, "crest"), mid(0, -4, 2.4, 0.6, 1.6, 5, "crest")]))
    sails(parts, (3, -1.8, -4), (19, 19, 21), (15, 12, 9, 0.5), (2.4, 1.8, 1.2))
    shanks(parts, 1.7, 1, 8, 10, 9, 1.2)
    return parts


def dimorphodon():
    """Half of it is head: a deep, narrow beak like a puffin's with teeth in it. A long stiff tail with a vane at its end."""
    body = [mid(0, 0, -4.6, 5, 5, 5), mid(0, 0.3, 0.4, 4, 4, 5)]
    parts = [("body", None, (0, 16, 0), (0, 0, 0), body)]
    parts += chain("neck", "body", (0, -0.8, -4), [0.95], [3.4], [(4, 4.2), (3.4, 3.6)], "y")
    head = [mid(0, -1.6, -4, 3.6, 4.6, 5), mid(0, -1.6, -8.4, 3, 4.4, 4.6, "beak"), mid(0, -0.9, -11.6, 2, 2.8, 3.4, "beak")] + eyes(1.8, -2.4, -2.6)
    parts.append(("head", "neck1", (0, -3.2, 0), (-0.9, 0, 0), head))
    parts.append(("jaw", "head", (0, 0.8, -0.6), (0.06, 0, 0), [mid(0, 0.5, -7, 2.6, 1.6, 7, "beak"), mid(0, 0.4, -11, 1.6, 1.2, 4.2, "beak")]))
    parts.append(("crest1", "head", (0, -3.8, -7.6), (0, 0, 0), [mid(0, -0.4, 0, 0.8, 1.4, 5, "crest")]))
    parent, pivot = "body", (0, 0, 5)
    for i, g in enumerate((1.4, 1, 0.8)):
        parts.append((f"tail{i + 1}", parent, pivot, (0.04, 0, 0), [mid(0, 0, 0, g, g, 6.4)] + ([mid(0, 0, 3.6, 0.5, 3.4, 3.6, "crest")] if i == 2 else [])))
        parent, pivot = f"tail{i + 1}", (0, 0, 6)
    sails(parts, (2.2, -1.6, -3), (9, 9, 11), (9.4, 7.4, 5.4, 0.4), (1.4, 1.1, 0.8), 1.8)
    shanks(parts, 1.3, 1, 4.6, 3.7, 3.4, 0.9)
    return parts


def stormcrest():
    """Lord of the air: a crest like a torn sail that gathers lightning, spines down the neck, tatters on the wings."""
    body = [mid(0, 0, -6.6, 8, 7.4, 8), mid(0, 0.3, 1, 6.2, 6, 7), mid(0, 0.6, 7.6, 3.6, 3.4, 3.4)] + [mid(0, -4.4 + 0.2 * i, -5 + i * 3.4, 1, 3 - 0.4 * i, 2, "bone") for i in range(4)]
    parts = [("body", None, (0, 16, 0), (0, 0, 0), body)]
    spine = {i: [mid(0, -2 - 3.4 * i % 4, 1.8, 0.9, 2, 2.6, "bone")] for i in range(3)}
    parts += chain("neck", "body", (0, -1, -5.6), [1.15, -0.05, -0.1], [5, 5, 4.6], [(6, 6.4), (5, 5.2), (4.4, 4.6), (4, 4.2)], "y", extra=spine)
    head = [mid(0, -1.4, -5, 4.8, 5.4, 7.4), mid(0, -1.2, -11.4, 3.4, 4, 7, "beak"), mid(0, -0.6, -18, 2.2, 2.6, 7, "beak"), mid(0, 0.2, -23.6, 1, 1.4, 6, "beak")] + eyes(2.4, -2.8, -3) + pair(1.6, -4.4, -3.4, 1.2, 1.4, 4, "bone")
    parts.append(("head", "neck3", (0, -4.6, 0), (-1.0, 0, 0), head))
    parts.append(("jaw", "head", (0, 1.2, -1), (0.06, 0, 0), [mid(0, 0.4, -10, 3, 1.8, 10.4, "beak"), mid(0, 0.2, -21, 1.5, 1.2, 11.4, "beak")]))
    parts.append(("crest1", "head", (0, -2.4, -9), (0.24, 0, 0), [mid(0, -2.4, 0, 1.2, 6, 9, "crest"), mid(0, -6, 3, 0.8, 3, 6, "crest")]))
    parts.append(("crest2", "crest1", (0, -2.6, 8.4), (0.22, 0, 0), [mid(0, -1.6, 0, 1, 7, 8, "crest"), mid(0, -5.8, 2.6, 0.6, 3, 5, "crest")]))
    parts.append(("crest3", "crest2", (0, -2, 7.6), (0.12, 0, 0), [mid(0, -0.6, 0, 0.7, 4.6, 7, "crest"), mid(0, 0, 6.4, 0.5, 2, 4.6, "crest")]))
    # What shows when the crest is full of lightning.
    parts.append(("rime_head", "head", (0, -2.4, -9), (0.24, 0, 0), [mid(x, -2.6 - 1.6 * (i % 2), 0.6 + i * 2.1, 0.5, 6 + 2 * (i % 2), 0.7, "spark") for i in range(9) for x in (-0.75, 0.75)]
                  + [mid(x, -1 - 4.4 * q, 0.6, 0.5, 0.7, 18 - 4 * q, "spark") for q in range(2) for x in (-0.75, 0.75)]))
    sails(parts, (3.4, -1.8, -4), (13, 13, 18), (16, 13, 10, 0.4), (2.4, 1.9, 1.3), 3)
    shanks(parts, 1.8, 1, 7, 6, 5, 1.3)
    return parts


def ashfang():
    """Original boss: heavy shouldered, bone plates over the back, ember cracks, a tail that splits in two."""
    torso = [(-21, -8, 13, 15), (-13, -7, 19, 22), (-4, -5, 17, 21), (5, -5, 14, 17), (13, -6, 10, 12)]
    plates = ridge(torso, 7, 7.5, "bone", 0.4, 0.14) + ridge(torso, 6, 5, "bone", -2, 0.36)
    head = []
    for s in (-1, 1):
        head += [mid(s * 5.4, -9.4, 0.5, 3, 3, 6, "bone"), mid(s * 7, -11, 5.5, 2, 2, 7, "bone")]
        head.append(mid(s * 6.4, -2.5, 0.4, 1.5, 3, 4, "bone"))
    head += [mid(0, -8.5 + 0.5 * i, -7 - i * 3.2, 1.6, 2.6 - i * 0.4, 2.4, "bone") for i in range(2)]
    parts = theropod(torso, (13, 13, 8), 11.5, 9, [7, 7], [1.0, -0.42], [(14, 17), (12, 14), (11, 12.5)],
                     [11, 11, 10], [(10, 12), (8.5, 10), (7.5, 8), (7, 6.5)],
                     (15, 10, 9.5, 0.7, 3), (13, 12, 12), (3.6, 8), extras={"head": head}, spine=plates)
    for s, m in (("r", -1), ("l", 1)):
        parent, pivot = "tail3", (m * 1.8, 0, 9)
        for i in range(3):
            a, b = 5 - i * 1.3, 5 - (i + 1) * 1.3
            boxes = loft([(-1, 0, a, a), (10, 0, b, b)], 3) + [mid(0, -a / 2 - 0.8, 2 + q * 3.5, 1, 2.6 - 0.4 * i, 2.5, "bone") for q in range(2)]
            parts.append((f"fork_{s}{i + 1}", parent, pivot, (0.02, m * (0.36 if i == 0 else -0.05), 0), boxes))
            parent, pivot = f"fork_{s}{i + 1}", (0, 0, 10)
    return parts


def matriarch():
    """Original boss: a broad, low lizard whose back has become a mossy garden."""
    torso = [(-20, -4, 16, 15), (-10, -4, 25, 22), (3, -4, 27, 24), (14, -3, 20, 18), (21, -2, 11, 11)]
    r = np.random.default_rng(5)
    garden = []
    for i in range(12):
        z = -16 + 32 * (i + 0.5) / 12
        c, w, h = interp(torso, z)
        x = (r.random() - 0.5) * w * 0.8
        y = c - h / 2 * (1 - (abs(x) / w) ** 2 * 1.6)
        s = 6 + 5 * r.random()
        garden.append(mid(x, y, z - s / 2, s, 2.4, s, "moss"))
        if i % 3 == 0:
            t = 3 + 6 * r.random()
            garden += [mid(x, y - t / 2, z - 0.7, 1.4, t, 1.4, "stem"), mid(x, y - t - 0.6, z - 2.2, 5, 1.6, 5, "cap"), mid(x, y - t - 1.8, z - 1.4, 3, 1.2, 3, "cap")]
        elif i % 3 == 1:
            garden += [mid(x + q, y - 2.6, z + q * 0.4, 0.5, 3.6 + q, 0.5, "sprout") for q in (-1.2, 1.2)]
    head = loft([(-15, 1, 8, 5), (-7, -0.4, 13, 8.5), (0, -1.4, 14, 11), (4, -1.6, 12, 11)], 2.5) + eyes(7, -5, -5, 2.5)
    head += [mid(0, 3.2, -14.6, 7, 1.5, 9, "teeth"), mid(0, -6, -4, 9, 2.6, 7, "moss"), mid(0, -4.4, -10, 6, 2.4, 5, "moss")]
    for s in (-1, 1):
        head += [mid(s * 7.6, -4.5, 2, 2.5, 3, 6, "horn"), mid(s * 9, -1.5, 3, 2, 2.5, 5, "horn")]
    jaw = loft([(-14, 0.6, 7, 3), (0, 1, 11, 4.5)], 3, "z", "skin", False) + [mid(0, -0.8, -13, 6, 1.4, 8, "lowteeth")]
    for q in range(3):
        jaw.append(mid((q - 1) * 3, 4.4, -9 + (q % 3) * 2.4, 0.6, 4 + q % 3 * 1.5, 0.6, "sprout"))
    return quadruped(torso, (9, 8, 3), 10, (11, 10.5), (-13, 13), [6, 5], [1.15, -0.1], [(16, 14), (14, 13), (13, 12)],
                     [11, 11, 11, 11, 10], [(11, 11), (9, 9), (7, 7), (5, 5), (3.5, 3), (1.5, 1.5)], (head, jaw, (0, 3, 1)), headrot=-0.95,
                     spine=garden, toes=5)


def rootmaw():
    """Original boss: a rooted trap. A bulb, five hinged petals with thorn teeth, whipping roots."""
    parts = [("body", None, (0, 24, 0), (0, 0, 0), loft([(-10, 0, 13, 13), (-5, 0, 20, 20), (0, 0, 24, 24)], 2.5, "y", "bark"))]
    parts += chain("neck", "body", (0, -9, 0), [0.1, 0.12, -0.1], [10, 10, 9], [(12, 12), (9.5, 9.5), (8, 8), (9, 9)], "y", "vine")
    bulb = loft([(-9, 0, 15, 15), (-4, 0, 17, 17), (1, 0, 10, 10)], 2.5, "y", "vine") + [mid(0, -9.6, -5, 10, 1, 10, "throat")]
    parts.append(("head", "neck3", (0, -9, 0), (0.5, 0, 0), bulb))
    for i in range(5):
        a = i * math.tau / 5
        petal = [mid(0, -5, -1.2, 9, 10, 2, "petal"), mid(0, -14, -1.8, 6, 8, 2, "petal")]
        petal += [mid(s * w, y, 0.6, 1, 2, 3, "bone") for s in (-1, 1) for w, y in ((4.4, -4), (4.2, -8.5), (2.8, -14))]
        petal.append(mid(0, -19.4, -0.6, 1.4, 3, 1.4, "bone"))
        parts.append((f"petal{i + 1}", "head", (math.sin(a) * 6.5, -8, math.cos(a) * 6.5), (0, a + math.pi, 0), petal))
    for i in range(6):
        a = (i + 0.5) * math.tau / 6
        parent, pivot, yaw = "body", (math.sin(a) * 9, -4, math.cos(a) * 9), a
        for q in range(4):
            g, e = 5 - q * 1.1, 5 - (q + 1) * 1.1
            boxes = loft([(-1, 0, g, g), (11, 0, e, e)], 3, "z", "bark", False) + [mid(0, -g / 2 - 0.6, 3 + t * 4, 1, 2.5, 1, "bone") for t in range(1)]
            parts.append((f"root{i + 1}_{q + 1}", parent, pivot, (0.5 if q == 0 else -0.2, yaw, 0), boxes))
            parent, pivot, yaw = f"root{i + 1}_{q + 1}", (0, 0, 11), 0
    return parts


def mammoth():
    """Real proportions: domed head, dip behind it, high shoulder hump, back that falls away to low hips, column legs."""
    span = (-12, 13)
    coat = lambda cx, cy, z, w, h, d, k="coat": mid(cx, cy, z, w, h, d, k, span)
    body = [coat(0, 3, -13, 14, 17, 10), coat(0, -6.5, -11, 10, 4, 8), coat(0, 4, -4, 15, 15, 10), coat(0, 5.5, 5, 13, 12.5, 8), coat(0, 6.5, 12.5, 9, 9, 2.5)]
    # Hair that hangs from the flanks in two layers, nearly to the knees.
    for s in (-1, 1):
        body += [mid(s * 7.4, 10, -12.6, 1, 14, 11.6, "fringe"), mid(s * 7.9, 10.4, -1.5, 1, 13, 9, "fringe"), mid(s * 7, 10.4, 6.5, 1, 12, 8, "fringe")]
    body += [mid(0, 12, -13.4, 11, 10, 1, "fringe"), mid(0, 13.2, -8, 11, 5, 1, "fringe"), mid(0, 13.4, 3, 11, 5, 1, "fringe")]
    parts = [("body", None, (0, 0, 0), (0, 0, 0), body)]
    # One long slab laid over the steps turns the back into a slope.
    parts.append(("back", "body", (0, -7.6, -6), (-0.27, 0, 0), [coat(0, 3, 0, 11, 6, 19.5)]))
    parts.append(("neck1", "body", (0, -2, -11), (0, 0, 0), [coat(0, 0, -5, 10.5, 12, 7), mid(0, 7, -4, 8, 8, 4, "fringe")]))
    head = [coat(0, -1.5, -8.5, 9.5, 11, 8.5), coat(0, -7.6, -7.6, 8, 3.4, 6.8), coat(0, -9.3, -6.6, 5.6, 1.4, 4.8), mid(0, 1.6, -10, 6.6, 6.5, 3, "trunk", (-20, 30))]
    head += [mid(0, -10.4, -6.8, 4, 2.4, 1, "tuft"), mid(0, -10.3, -4.6, 5, 2.4, 1, "tuft"), mid(-4.6, 4.6, -7, 1, 6, 6, "fringe"), mid(4.6, 4.6, -7, 1, 6, 6, "fringe")]
    head += eyes(4.7, -2.4, -7.4)
    parts.append(("head", "neck1", (0, -2.5, -4), (0.06, 0, 0), head))
    parts.append(("jaw", "head", (0, 4, -3), (0.05, 0, 0), [coat(0, 1.2, -5, 5, 2.6, 5), mid(0, 3.8, -4.4, 3.4, 5, 1, "fringe")]))
    parent, pivot = "head", (0, 2.5, -9)
    for i, (rot, length, g) in enumerate([(-0.2, 6, 4.6), (0.12, 5.5, 3.8), (0.14, 5, 3.1), (-0.5, 4, 2.5), (-0.75, 3, 2.1)]):
        parts.append((f"trunk{i + 1}", parent, pivot, (rot, 0, 0), [mid(0, length / 2, -g / 2, g, length + 0.8, g, "trunk", (-20, 30))]))
        parent, pivot = f"trunk{i + 1}", (0, length, 0)
    for n, s in (("r", -1), ("l", 1)):
        parts.append((f"ear_{n}", "head", (s * 4.8, -4.5, -2.5), (0.12, s * -0.45, s * -0.18), [mid(s * 0.5, 3, -0.5, 1, 6.5, 4.5, "coat", (-14, 22))]))
        # Tusks leave the jaw downwards and apart, then sweep up and in again.
        parent, pivot = "head", (s * 2.9, 3.2, -8.6)
        for i, (pitch, yaw, length, g) in enumerate([(0.75, -0.34, 6, 2.4), (-0.36, -0.06, 6, 2.2), (-0.42, 0.24, 6, 1.9), (-0.42, 0.34, 5, 1.6), (-0.36, 0.32, 4, 1.2)]):
            parts.append((f"tusk_{n}{i + 1}", parent, pivot, (pitch, s * yaw, 0), [mid(0, 0, -length, g, g, length + 0.7, "ivory")]))
            parent, pivot = f"tusk_{n}{i + 1}", (0, 0, -length + 0.2)
    parts.append(("tail1", "body", (0, 3, 14.5), (0.12, 0, 0), [mid(0, 3, -1, 2, 7, 2, "coat", span)]))
    parts.append(("tail2", "tail1", (0, 6, 0), (0.08, 0, 0), [mid(0, 2.6, -1, 2.6, 6, 2, "fringe")]))
    for end, z, x, g in (("f", -8.5, 4.2, 6.2), ("b", 8.5, 3.7, 5.8)):
        for n, s in (("r", -1), ("l", 1)):
            name = f"leg_{end}{n}"
            nails = [mid(o * g * 0.3, 1.2, -g / 2 - 1.1, 1.6, 1.6, 1, "nail") for o in (-1, 0, 1)]
            parts += [(f"{name}1", None, (s * x, 10, z), (0, 0, 0), [mid(0, 2.5, -g / 2 - 0.4, g + 0.8, 7.5, g + 0.8, "coat", (-9, 12))]),
                      (f"{name}2", f"{name}1", (0, 6, 0), (0, 0, 0), [mid(0, 3, -g / 2, g, 6.8, g, "coat", (-14, 9))]),
                      (f"{name}3", f"{name}2", (0, 5, 0), (0, 0, 0), [mid(0, 0.6, -g / 2 - 0.3, g + 0.6, 2, g + 0.6, "fringe")]),
                      (f"{name}4", f"{name}3", (0, 1, 0), (0, 0, 0), [mid(0, 0.8, -g / 2 - 0.5, g + 0.6, 2.4, g + 1, "trunk", (-20, 30))] + nails)]
    return parts


def fin(name, pivot, yaw, droop, length, chord, k="skin"):
    """A flipper of two joints; the right one is mirrored by the caller through the sign of length."""
    side = 1 if length > 0 else -1
    a, b = abs(length) * 0.45, abs(length) * 0.55
    first = box(0 if side > 0 else -a, -1.1, -chord * 0.4, a + 0.5, 2.2, chord, k, (-4, 4))
    second = box(0 if side > 0 else -b, -0.6, -chord * 0.3, b, 1.2, chord * 0.72, k, (-4, 4))
    return [(f"{name}1", "body", pivot, (0, -side * yaw, side * droop), [first]), (f"{name}2", f"{name}1", (side * a, 0, chord * 0.08), (0, -side * yaw * 0.6, 0), [second])]


def fins(front, back):
    """front, back: ((x, y, z), yaw, droop, length, chord)"""
    out = []
    for n, (pivot, yaw, droop, length, chord) in (("f", front), ("b", back)):
        for s, sign in (("r", -1), ("l", 1)):
            out += fin(f"fin_{n}{s}", (sign * pivot[0], pivot[1], pivot[2]), yaw, droop, sign * length, chord)
    return out


def plesiosaur():
    torso = [(-15, -1, 7, 7), (-8, -0.5, 14, 10.5), (3, -0.5, 15, 11), (11, -0.5, 9, 7.5), (15, -0.5, 5.5, 5.5)]
    parts = [("body", None, (0, 16, 0), (0, 0, 0), loft(torso, 3, seg=8) + keel(torso, 1.6))]
    parts += chain("neck", "body", (0, -1, -13), [1.15, 0.16, 0.1, -0.1, -0.2, -0.26, -0.3], [7, 6.5, 6.5, 6, 6, 5.5, 5], [(6.4, 6.4), (5.6, 5.6), (4.9, 4.9), (4.4, 4.4), (4, 4), (3.8, 3.8), (3.6, 3.6), (3.6, 3.6)], "y")
    head = loft([(-8.5, -0.9, 2.2, 1.8), (-4, -1.4, 3.6, 2.8), (2.6, -1.6, 4.6, 3.8)], 3, seg=5) + eyes(2, -3, -3.4) + [mid(0, 0.3, -8, 2.2, 1.4, 6.6, "teeth")]
    jaw = loft([(-8, 0.9, 2, 1), (1.5, 1, 3.8, 1.8)], 3, seg=5) + [mid(0, -0.2, -7.4, 1.8, 1.2, 5.6, "lowteeth")]
    parts.append(("head", "neck7", (0, -4, 0), (-0.55, 0, 0), head))
    parts.append(("jaw", "head", (0, 0.2, 0.6), (0.06, 0, 0), jaw))
    parts += chain("tail", "body", (0, -0.5, 14), [0.02, 0.02, 0.02], [6, 6, 6], [(5, 5), (3.6, 3.8), (2.4, 2.6), (1.2, 1.4)], "z", "skin", {2: [mid(0, -1.6, 0, 0.6, 4.4, 6.5, "crest")]})
    return parts + fins(((5.8, 2.4, -7.5), 0.35, 0.22, 15, 6.4), ((5.2, 2.4, 8.5), 0.5, 0.2, 12.5, 5.6))


def ichthyosaur():
    torso = [(-9, 0, 5, 5.4), (-3, 0, 8, 9), (5, 0, 7, 8), (12, 0, 4.4, 5)]
    fluke = [mid(0, -4.4, 1.4, 0.6, 7, 3.6, "crest"), mid(0, 3.6, 1.4, 0.6, 6.4, 3.4, "crest"), mid(0, -7.6, 3.6, 0.6, 2.6, 2.4, "crest"), mid(0, 6.6, 3.4, 0.6, 2.4, 2.2, "crest")]
    parts = [("body", None, (0, 17, 0), (0, 0, 0), loft(torso, 3, seg=6) + [mid(0, -6.6, 0, 0.8, 5.4, 4.4, "crest"), mid(0, -5.4, 2.4, 0.8, 3, 4, "crest")])]
    head = loft([(-7, 0, 4.6, 5), (0.5, 0, 5.2, 5.8)], 3, seg=4) + loft([(-17, -0.3, 1.2, 1.1), (-6.6, -0.5, 2.6, 2.4)], 3, seg=5) + eyes(2.4, -1.7, -5) + [mid(0, 0.6, -16.4, 1.2, 1, 9.6, "teeth")]
    parts.append(("head", "body", (0, 0, -8.6), (0, 0, 0), head))
    parts.append(("jaw", "head", (0, 1, -5.6), (0.04, 0, 0), loft([(-10.6, 0.5, 1, 0.8), (0, 0.7, 2.4, 1.6)], 3, seg=5) + [mid(0, -0.1, -10.2, 0.9, 0.9, 8, "lowteeth")]))
    parts += chain("tail", "body", (0, 0, 11), [0, 0, 0], [6, 5.5, 5], [(4.2, 4.8), (3, 3.4), (2, 2.4), (1.2, 1.6)], "z", "skin", {2: fluke})
    return parts + fins(((3.4, 2.4, -4.5), 0.55, 0.35, 7.4, 3.6), ((2.6, 2, 7), 0.6, 0.35, 4, 2.2))


def mosasaur():
    torso = [(-18, 0, 11, 11), (-9, 0.4, 15, 15), (3, 0.4, 15, 14.5), (14, 0, 11, 11.5), (20, 0, 8.6, 9.6)]
    spikes = ridge(torso, 7, 3, "crest")
    parts = [("body", None, (0, 15, 0), (0, 0, 0), loft(torso, 3, seg=9) + keel(torso, 2.4) + spikes)]
    parts += [("neck1", "body", (0, 0, -16.5), (0, 0, 0), loft([(-9, 0, 9.6, 9.6), (1, 0, 10.6, 10.6)], 3, seg=9))]
    top, low, gape = jaws(17, 8.4, 7, 0.5, 2.4, 0.1)
    skull = [mid(0, -3.4, -7, 10, 7, 9), mid(0, -4, -6, 8, 8, 7)] + eyes(5, -5.6, -5, 2) + pair(1.6, -8.4, -6.5, 2.4, 1.4, 7, "accent")
    for b in top:
        b["p"] = (b["p"][0], b["p"][1], b["p"][2] - 6)
        b["r"] = (-8, 0)
    for b in low:
        b["p"] = (b["p"][0], b["p"][1], b["p"][2] - 6)
        b["r"] = (-6, 3)
    parts += [("head", "neck1", (0, 1.4, -7.4), (0, 0, 0), skull + top), ("jaw", "head", (0, 0.4, 1), (gape, 0, 0), low)]
    fluke = lambda h, y: [mid(0, y, 0, 0.8, h, 9, "crest")]
    parts += chain("tail", "body", (0, 0, 19), [0] * 7, [10, 10, 10, 9, 9, 8, 7], [(8, 9), (6.8, 8), (5.6, 7), (4.4, 6), (3.4, 5), (2.6, 4), (1.8, 3), (1, 1.6)], "z", "skin",
                   {3: fluke(8, -1), 4: fluke(11, -1.5), 5: fluke(14, -2), 6: fluke(11, -2.5)})
    return parts + fins(((6.4, 4, -9), 0.5, 0.3, 17, 7.6), ((5, 4, 12), 0.6, 0.3, 12, 5.6))


def harker():
    """Hunts in the dark by sound alone: no eyes, a bony mask, ears like sails and shelf fungus along the back."""
    torso = [(-13, -5, 6, 8), (-6, -4, 8, 11), (3, -3.6, 7.6, 10), (10, -4, 5, 7)]
    ears = [box(-9.6, -10, -1.6, 7.4, 6.6, 0.6, "frill"), box(2.2, -10, -1.6, 7.4, 6.6, 0.6, "frill"), box(-12.6, -12.4, -1.5, 5, 6, 0.6, "frill"), box(7.6, -12.4, -1.5, 5, 6, 0.6, "frill"), mid(0, -4.9, -4.6, 3.4, 1.2, 5, "dome")]
    caps = [mid(-1.6, -9.6, -7, 5, 1.2, 5, "cap"), mid(-1.6, -8.4, -5.6, 1.6, 2, 1.8, "stem"), mid(1.8, -9.4, -0.6, 4.4, 1.2, 4.4, "cap"), mid(1.8, -8.4, 0.4, 1.4, 2, 1.6, "stem"), mid(-0.8, -8.8, 5, 3.4, 1, 3.4, "cap")]
    parts = theropod(torso, (10, 11, 7.5), 5.2, 3.6, [6, 6, 5], [1.05, -0.1, -0.35], [(5, 6.4), (4, 5), (3.6, 4.4), (3.4, 4)],
                     [10, 10, 9, 9, 8], [(5, 6.4), (4, 5), (3, 3.8), (2.2, 2.8), (1.5, 1.8), (0.8, 1)], (9.5, 4.2, 3.8), (5, 4.6, 6), (2.2, 8), {"head": ears}, spine=caps)
    for name, _, _, _, boxes in parts:
        boxes[:] = [b for b in boxes if b["k"] != "eye"]
    return parts


def dunkleosteus():
    """A fish in armour: head and shoulders under thick plates, blades of bone for teeth, a bare shark's tail behind."""
    torso = [(-7, 0, 14, 15), (2, 0, 13, 14), (10, 0.4, 9.4, 11), (17, 0.6, 6.4, 7.6)]
    plates = [mid(0, -4.8, -9, 15.4, 7.2, 11, "armour"), mid(0, 4.6, -9, 15, 7.6, 9.6, "armour"), mid(0, -9, -6.6, 6, 2.4, 9, "armour"), mid(0, -9.6, 5, 0.9, 5, 6, "crest"), mid(0, -8, 9.6, 0.9, 3, 4.4, "crest")]
    parts = [("body", None, (0, 15.6, 0), (0, 0, 0), loft(torso, 3, seg=8) + plates)]
    skull = [mid(0, -4, -9.4, 14.4, 8.4, 10.4, "armour"), mid(0, -4.6, -13.4, 11.4, 7, 5, "armour"), mid(0, -4.2, -15.4, 8, 5, 3, "armour"), mid(0, -8.8, -8, 7, 1.8, 8, "armour")]
    skull += pair(5.4, -5.8, -11.6, 1.8, 4, 4, "horn") + [box(-8, -4.8, -10.6, 1, 2, 2, "eye"), box(7, -4.8, -10.6, 1, 2, 2, "eye")]
    # The blades: two fangs in front, then a shearing edge.
    skull += pair(0.7, -1.6, -15.6, 2.6, 5.6, 2, "bone") + pair(3.4, -0.6, -14.2, 1.2, 3.4, 6.4, "bone")
    jaw = [mid(0, 3.2, -11, 11, 4, 12, "armour"), mid(0, 3, -13.6, 7.6, 3.4, 3.4, "armour")] + pair(1, -1.8, -13.6, 1.8, 4.4, 1.8, "bone") + pair(3, -0.4, -12, 1.1, 2.6, 6, "bone")
    parts += [("head", "body", (0, 0, -8), (0, 0, 0), skull), ("jaw", "head", (0, 1.8, -0.6), (0.1, 0, 0), jaw)]
    fluke = {2: [mid(0, -3, 2, 0.9, 6, 7, "crest")], 3: [mid(0, -6, 1, 0.9, 9, 6.4, "crest"), mid(0, -11.4, 4, 0.9, 5, 5, "crest"), mid(0, 3.4, 0.4, 0.9, 6, 4.4, "crest")]}
    parts += chain("tail", "body", (0, 0.6, 16), [0, 0, -0.06, -0.1], [8, 8, 7, 7], [(6, 7.4), (4.6, 6), (3.2, 4.4), (2, 3), (1, 1.6)], "z", "skin", fluke)
    return parts + fins(((6.4, 4.4, -2), 0.6, 0.35, 11, 7), ((4, 4, 12), 0.7, 0.4, 6.4, 4.4))


def archelon():
    """The largest of turtles: a broad shell of leathery plates over ribs, a hooked beak, front flippers like wings."""
    shell, rows = [], 6
    for i in range(rows):
        z = -17 + i * 6.2
        t = (i + 0.5) / rows * 2 - 1
        wide = 34 * math.sqrt(max(0.1, 1 - 0.72 * abs(t) ** 2.4))
        high = 8.6 * (1 - 0.55 * t * t)
        shell += [mid(0, 2.2, z, wide, 3.6, 6.4, "plate", (-6, 14)), mid(0, 0.4 - high * 0.42, z + 0.2, wide * 0.84, high * 0.62, 6.2, "shell"), mid(0, -0.6 - high * 0.72, z + 0.4, wide * 0.52, high * 0.44, 5.9, "shell"), mid(0, -1.2 - high, z + 0.8, 3.4, 2, 4.6, "shell")]
    under = [mid(0, 5, -13, 22, 4, 27, r=(-4, 7)), mid(0, 4.6, -16, 15, 4.4, 33, r=(-4, 7))]
    parts = [("body", None, (0, 15, 0), (0, 0, 0), under + shell)]
    parts += [("neck1", "body", (0, 2.6, -14.5), (0, 0, 0), loft([(-8, 0, 7.6, 7), (2, 0, 9.4, 7.4)], 3, seg=10))]
    head = loft([(-9, -0.6, 6, 6), (1, -0.4, 8, 7.6)], 3, seg=5) + [mid(0, -0.2, -12.4, 4.4, 5, 4, "beak"), mid(0, 2.6, -13, 2.8, 2.4, 1.6, "beak")] + eyes(3.6, -2.4, -7) + pair(1, -4.8, -6, 2.4, 1, 5, "plate")
    parts += [("head", "neck1", (0, -0.4, -7), (0, 0, 0), head), ("jaw", "head", (0, 2.8, -1), (0.05, 0, 0), loft([(-10, 0.6, 3.6, 1.6), (0, 0.8, 6.4, 2.4)], 3, seg=10))]
    parts += chain("tail", "body", (0, 4, 16), [0.1, 0.1], [4, 4], [(5, 4), (3, 2.6), (1.2, 1.2)])
    return parts + fins(((13, 4, -11), 0.55, 0.18, 27, 9), ((9.6, 4.4, 12), 0.85, 0.2, 13, 7.4))


def tentacle(name, pivot, yaw, pitch, lengths, thick, k="skin", club=0):
    """An arm of the squid reaching forward, joint after joint."""
    parts, parent = [], "body"
    for i, length in enumerate(lengths):
        g = thick * (1 - 0.72 * i / len(lengths))
        boxes = [mid(0, 0, -length, g, g, length + 0.6, k, (-6, 8))]
        if i == len(lengths) - 1 and club:
            boxes = [mid(0, 0, -length, club, club * 0.7, length, k, (-6, 8)), mid(0, club * 0.36, -length + 0.6, club * 0.6, 0.8, length - 1.4, "teeth" if club > 3 else k)]
        elif club or thick > 2:
            boxes.append(mid(0, g * 0.5, -length + 0.4, g * 0.5, 0.7, length - 0.8, "horn"))
        parts.append((f"{name}_{i + 1}", parent, pivot, (pitch if i == 0 else 0, yaw if i == 0 else 0, 0), boxes))
        parent, pivot = f"{name}_{i + 1}", (0, 0, -length)
    return parts


def giantsquid():
    """Mantle behind, eyes as big as shields, eight arms and two long tentacles with hooked clubs reaching ahead."""
    mantle = [(2, 0, 11, 11), (10, 0, 13.6, 13.6), (22, 0, 11, 11), (34, 0, 6, 6), (42, 0, 2, 2)]
    parts = [("body", None, (0, 17.2, 0), (0, 0, 0), loft(mantle, 3, seg=7) + [mid(0, 5.6, 1, 4.6, 3, 5, "accent"), mid(0, -6.6, 6, 1.4, 1.2, 24, "crest")])]
    head = loft([(-8, 0, 9.6, 9.6), (3, 0, 10.4, 10.4)], 3, seg=6) + pair(4.4, -2.8, -5.4, 1.6, 5.6, 5.6, "accent")
    for s in (-1, 1):
        head.append(box(s * 6 - 0.5, -1.8, -4.2, 1, 3.4, 3.4, "eye"))
    parts.append(("head", "body", (0, 0, 0), (0, 0, 0), head + [mid(0, 0, -10, 3, 3.6, 3, "claw")]))
    n = 0
    for i in range(8):
        a = (i + 0.5) * math.pi / 4
        n += 1
        parts += tentacle(f"root{n}", (math.cos(a) * 3.8, math.sin(a) * 3.8, -7), -math.cos(a) * 0.26, math.sin(a) * 0.26, [8, 8, 7, 7, 6], 3.2)
    for s in (-1, 1):
        n += 1
        parts += tentacle(f"root{n}", (s * 1.6, 1, -8), -s * 0.12, 0.05, [11, 11, 11, 11, 9], 2, "skin", 4.4)
    for s, name in ((-1, "vane_r"), (1, "vane_l")):
        parts.append((name, "body", (s * 2, -0.6, 27), (0, 0, 0), [box(0 if s > 0 else -11, -0.5, 0, 11, 1, 13, "frill"), box(0 if s > 0 else -7, -0.5, -5, 7, 0.9, 5.4, "frill"), box(0 if s > 0 else -6, -0.5, 12.6, 6, 0.9, 4, "frill")]))
    return parts


def ammonite():
    """A flat ribbed coil, its spiral painted in whorl_paint(); whoever lives in it looks out below with a bunch of short arms."""
    coil = [mid(0, 0, -7, 6, 14, 14, "whorl"), mid(0, 0, -4.5, 5, 18, 9, "whorl"), mid(0, 0, -9, 5, 9, 18, "whorl"), mid(0, 4, -11, 7, 8, 8, "whorl"), mid(0, 4, -12, 7.5, 9, 1.5, "horn")]
    parts = [("body", None, (0, 14, 0), (0, 0, 0), coil)]
    y, z = 4.4, -11
    parts.append(("head", "body", (0, y, z), (0, 0, 0), [mid(0, 0, -4, 5, 5, 5)] + eyes(2.6, -1.6, -2.8)))
    for i in range(8):
        a = (i + 0.5) * math.pi / 4
        parts += tentacle(f"root{i + 1}", (math.cos(a) * 1.5, y + math.sin(a) * 1.4, z - 3.6), -math.cos(a) * 0.3, math.sin(a) * 0.3, [3.4, 3], 1.1)
    return parts


def trilobite():
    """Three lobes: a crescent of a head, jointed plates down the back, feelers and a fringe of legs."""
    lobes = lambda w, z, d, h: [mid(0, -h * 0.5, z, w * 0.36, h, d, "carapace"), mid(-w * 0.33, -h * 0.34, z, w * 0.34, h * 0.68, d, "carapace"), mid(w * 0.33, -h * 0.34, z, w * 0.34, h * 0.68, d, "carapace")]
    legs = lambda w, z: [box(-w * 0.62, 0.2, z, w * 0.24, 0.8, 0.8, "claw"), box(w * 0.38, 0.2, z, w * 0.24, 0.8, 0.8, "claw")]
    parts = [("body", None, (0, 22.6, 0), (0, 0, 0), lobes(11, -3, 3, 4) + legs(11, -2))]
    head = [mid(0, -1.6, -5, 12.6, 3.2, 5.2, "carapace"), mid(0, -1.4, -6.8, 9, 2.6, 2.4, "carapace"), mid(0, -2.6, -5.6, 4.4, 3.4, 5.4, "carapace")] + pair(2.6, -4.4, -3.6, 1.8, 1.6, 2, "eye") + pair(5, -0.6, -1, 1.4, 1.2, 7, "horn")
    for s in (-1, 1):
        head += [box(s * 2.4 - 0.4, -1, -13, 0.8, 0.8, 6.6, "claw")]
    parts.append(("head", "body", (0, 0, -3), (0, 0, 0), head))
    parent, pivot = "body", (0, 0, 0)
    for i, w in enumerate((10.4, 9.4, 8.2, 6.8, 5)):
        extra = [mid(0, -3.8 + i * 0.4, 0.8, 0.9, 1.4, 1.4, "horn")]
        parts.append((f"tail{i + 1}", parent, pivot, (0, 0, 0), lobes(w, 0, 2.8, 3.8 - 0.4 * i) + (legs(w, 0.8) if i < 4 else [mid(-1.4, -0.6, 2, 0.8, 0.8, 4, "horn"), mid(1.4, -0.6, 2, 0.8, 0.8, 4, "horn")]) + extra))
        parent, pivot = f"tail{i + 1}", (0, 0, 2.5)
    return parts


def furry(parts, *bare):
    """Hair instead of scales on every limb but the named ones."""
    for name, _, _, _, boxes in parts:
        if name not in bare:
            for b in boxes:
                if b["k"] in ("skin", "foot"):
                    b["k"] = "coat"
                    b.pop("limb", None)
    return parts


def cat_leg(name, x, hip, z, lengths, rots, g, thick, deep):
    """A cat's leg: a broad flat shoulder or haunch that narrows quickly, a slim shank, a round paw with toes."""
    a, b, c = lengths
    r1, r2, r3 = rots
    # One shade runs down the whole leg, from the colour of the flank to that of the paw.
    top, end = -a * 0.8, a + b + c + 5
    u, v, w = (top, end), (top - a, end - a), (top - a - b, end - a - b)
    upper = [mid(0, a * 0.2, -deep * 0.5, thick, a * 0.95, deep, "coat", u), mid(0, a * 0.72, -deep * 0.36, thick * 0.86, a * 0.66, deep * 0.72, "coat", u)]
    shank = [mid(0, b * 0.24, -g * 0.56, g * 0.88, b * 0.62, g * 1.16, "coat", v), mid(0, b * 0.72, -g * 0.46, g * 0.76, b * 0.66, g * 0.92, "coat", v)]
    paw = [mid(0, 0.9, -g * 0.95, g * 1.16, 2, g * 1.7, "coat", (-14, 6)), mid(0, 1.1, -g * 1.18, g * 0.96, 1.6, g * 0.5, "paw")]
    return [(f"{name}1", None, (x, hip, z), (r1, 0, 0), upper), (f"{name}2", f"{name}1", (0, a, 0), (r2, 0, 0), shank),
            (f"{name}3", f"{name}2", (0, b, 0), (r3, 0, 0), [mid(0, c * 0.4, -g * 0.36, g * 0.6, c + 1.2, g * 0.74, "coat", w)]),
            (f"{name}4", f"{name}3", (0, c, 0), (-(r1 + r2 + r3), 0, 0), paw)]


def feline(torso, fore, hind, stance, neck, tail, tailsize, tailrot, size, sabres=0.0, ruff=False):
    """A cat: deep chest, tucked belly, short face with a broad muzzle, round ears, soft paws.
    fore, hind: (lengths, shank girth, width of the upper leg, its depth); size scales the head."""
    q = lambda *v: tuple(round(i * size, 2) for i in v)
    skull = [mid(*q(0, -2.8, -4.8, 6.6, 5.6, 6.2)), mid(*q(0, -5.4, -3.8, 4.8, 1.2, 4.6)), mid(*q(0, -1.5, -8, 3, 3, 3.6)), mid(*q(0, -3.2, -7.2, 2.4, 1.2, 3))]
    skull += pair(*q(0.2, -1.6, -8.4, 1.9, 2.2, 2.6), "pad") + [mid(*q(0, -2.4, -8.7, 1.6, 1, 0.8), "nose")]
    skull += pair(*q(2.5, -2, -5.2, 1.1, 3, 3.2))
    skull += pair(*q(1.7, -7, -1.2, 2, 2.2, 1)) + pair(*q(2.1, -6.5, -1.5, 1.2, 1.4, 0.5), "ear")
    skull += eyes(3.3 * size, -4 * size, -4.7 * size, 1.5)
    if sabres:
        skull += pair(*q(1, 0, -7.9, 0.9), sabres * 0.6, 1.4 * size, "ivory") + pair(*q(1.1), sabres * 0.55, -7.6 * size, 0.6, sabres * 0.42, 1, "ivory")
    jaw = [mid(*q(0, 1, -7.2, 1.6 if sabres else 2.8, 1.3, 7)), mid(*q(0, 1.2, -2.8, 4.2, 1.8, 3.4))]
    if ruff:
        skull += pair(*q(3, -4.4, -1, 0.9, 6.4, 2.6), "fringe")
    front_rot, back_rot = (0.18, -0.28, 0.12), (-0.42, 0.86, -0.46)
    hip, shoulder = 24 - 1.9 - sum(l * math.cos(r) for l, r in zip(hind[0], (back_rot[0], back_rot[0] + back_rot[1], sum(back_rot)))), 24 - 1.9 - sum(l * math.cos(r) for l, r in zip(fore[0], (front_rot[0], front_rot[0] + front_rot[1], sum(front_rot))))
    # The body hangs from the shoulder blades, so its joint sits at the height of the hips.
    back = [(z, c, w, h) for z, c, w, h in torso]
    body = []
    for (z0, c0, w0, h0), (z1, _, _, _) in zip(back, back[1:]):
        body.append(mid(0, c0, z0, w0, h0, z1 - z0 + 0.6, "coat", (c0 - h0 / 2, c0 + h0 / 2)))
    parts = [("body", None, (0, hip, 0), (0, 0, 0), body)]
    f, e = back[0], back[-1]
    lengths, rots, sizes = neck
    parts += chain("neck", "body", (0, f[1] - f[3] * 0.2, f[0] + 2.4), rots, lengths, sizes, "y", "coat")
    parts.append(("head", f"neck{len(lengths)}", (0, -lengths[-1] + 0.8, 0), (-sum(rots), 0, 0), skull))
    parts.append(("jaw", "head", (0, 0.2 * size, 0), (0.06, 0, 0), jaw))
    parts += chain("tail", "body", (0, e[1] - e[3] * 0.3, e[0] - 0.4), tailrot, tail, tailsize, "z", "coat")
    for s, m in (("r", -1), ("l", 1)):
        parts += cat_leg(f"leg_f{s}", m * stance[0], shoulder, stance[2], fore[0], front_rot, *fore[1:])
        parts += cat_leg(f"leg_b{s}", m * stance[1], hip, stance[3], hind[0], back_rot, *hind[1:])
    if ruff:
        for name, _, _, _, boxes in parts:
            if name == "neck1":
                boxes.append(mid(0, -0.6, -sizes[0][1] * 0.5 - 0.7, sizes[0][0] * 0.8, 6, 0.9, "fringe"))
    return furry(parts)


def smilodon():
    """Sabre-toothed cat: a bear's shoulders and neck, a back that slopes to low hips, a stub of a tail and two blades of teeth."""
    torso = [(-12, -4.1, 8.4, 9.6), (-7.4, -3.7, 9.6, 11), (-0.6, -2.6, 8.4, 9), (5.4, -1.7, 7.6, 8), (10.4, -1.2, 5.6, 5.6)]
    return feline(torso, ((7.6, 6.2, 2.6), 3.7, 4.4, 7), ((6.2, 6.6, 3.4), 3.1, 4, 7), (3.6, 2.9, -7.6, 7.2), ([4, 3.6], [1.12, -0.06], [(7.2, 8), (6.4, 7), (5.6, 6)]),
                  [3.4, 3], [(2.4, 2.6), (2, 2), (1.5, 1.5)], [-0.75, 0.2], 1.06, sabres=6.6)


def cavelion():
    """Larger than any lion of today: long back, long legs, a light ruff and a tail that ends in a tuft."""
    torso = [(-13.4, -3.6, 7, 9), (-8.6, -3.1, 8.2, 10.4), (-0.6, -2.7, 7.4, 8.8), (6.6, -2.4, 6.8, 7.8), (12.4, -2, 5.2, 5.6)]
    parts = feline(torso, ((8.2, 7.6, 2.8), 2.9, 3.6, 6.4), ((7.6, 7.8, 4.2), 2.6, 3.5, 6.8), (3, 2.6, -9, 9.2), ([4.4, 4], [1.0, 0], [(6, 7.2), (5.2, 6), (4.6, 5.2)]),
                   [6.4, 6.4, 6], [(2, 2.2), (1.6, 1.7), (1.3, 1.3), (1.1, 1.1)], [-0.95, 0.22, 0.4], 1, ruff=True)
    for name, _, _, _, boxes in parts:
        if name == "tail3":
            boxes.append(mid(0, 0, 4.6, 2.2, 2.2, 3.8, "tip"))
    return parts


def columns(specs):
    """Pillar legs of the great woolly ones: (end, z, x, girth), as on the mammoth."""
    parts = []
    for end, z, x, g, high in specs:
        for n, s in (("r", -1), ("l", 1)):
            name = f"leg_{end}{n}"
            nails = [mid(o * g * 0.3, 1.2, -g / 2 - 1.1, 1.6, 1.6, 1, "nail") for o in (-1, 0, 1)]
            parts += [(f"{name}1", None, (s * x, 22 - high, z), (0, 0, 0), [mid(0, high * 0.2, -g / 2 - 0.4, g + 0.8, high * 0.62, g + 0.8, "coat", (-9, 12))]),
                      (f"{name}2", f"{name}1", (0, high * 0.5, 0), (0, 0, 0), [mid(0, high * 0.25, -g / 2, g, high * 0.57, g, "coat", (-14, 9))]),
                      (f"{name}3", f"{name}2", (0, high * 0.42, 0), (0, 0, 0), [mid(0, 0.6, -g / 2 - 0.3, g + 0.6, 2, g + 0.6, "fringe")]),
                      (f"{name}4", f"{name}3", (0, high * 0.08, 0), (0, 0, 0), [mid(0, 0.8, -g / 2 - 0.5, g + 0.6, 2.4, g + 1, "trunk", (-20, 30))] + nails)]
    return parts


def woollyrhino():
    """A wall of hair behind a horn as long as a man: hump over the shoulders, head carried low to sweep the snow aside."""
    span = (-9, 13)
    coat = lambda cx, cy, z, w, h, d, k="coat": mid(cx, cy, z, w, h, d, k, span)
    body = [coat(0, 5, -13, 13, 13, 9), coat(0, -1.8, -11.6, 9, 5, 9), coat(0, 6, -5, 15, 13.5, 11), coat(0, 6, 5.4, 13.6, 13, 8), coat(0, 7, 13, 9.4, 9, 2.4)]
    for s in (-1, 1):
        body += [mid(s * 7.4, 11.6, -4.8, 1, 9.6, 11, "fringe"), mid(s * 6.6, 11.4, -12.4, 1, 9, 7.4, "fringe"), mid(s * 6.8, 11.6, 6.2, 1, 9, 7, "fringe")]
    body += [mid(0, 13.8, -12, 10, 5, 1, "fringe"), mid(0, 14, 2, 10, 4, 1, "fringe")]
    parts = [("body", None, (0, 0, 0), (0, 0, 0), body), ("back", "body", (0, -3.4, -4), (-0.17, 0, 0), [coat(0, 2.4, 0, 10, 5, 17)])]
    parts.append(("neck1", "body", (0, 2.4, -11.6), (0.12, 0, 0), [coat(0, 0, -5.4, 9.6, 10.6, 7), mid(0, 6.4, -4.6, 7, 6, 4, "fringe")]))
    head = [coat(0, -1, -5.4, 7.6, 8, 6.4), coat(0, 0.4, -10.4, 6.2, 6.4, 5.4), mid(0, 1.2, -13.6, 5.6, 5, 3.6, "trunk", (-20, 30)), coat(0, -4.6, -4.4, 5.6, 1.8, 5)]
    head += pair(2.2, 0.6, -13.9, 0.8, 1, 0.8, "dark") + eyes(3.7, -2.4, -6.4)
    # The front horn is a flat blade that sweeps forward and up.
    parts.append(("head", "neck1", (0, 0.4, -4.4), (0.3, 0, 0), head))
    parts += blade("spear", "head", (0, -1, -12.6), [(-0.95, 0, 6, 3), (-0.22, 0, 6, 2.4), (-0.2, 0, 5.4, 1.7), (-0.16, 0, 4.4, 1)], "horn")
    parts += blade("spike", "head", (0, -3.2, -7.8), [(-1.25, 0, 4.4, 2.4), (-0.14, 0, 3.4, 1.4)], "horn")
    parts.append(("jaw", "head", (0, 3, -3), (0.04, 0, 0), [coat(0, 0.8, -9.4, 5, 2.4, 9.6), mid(0, 3, -5, 3.6, 4, 1, "fringe")]))
    for n, s in (("r", -1), ("l", 1)):
        parts.append((f"ear_{n}", "head", (s * 3, -4.8, -1), (-0.2, s * -0.3, s * 0.34), [mid(0, -1.8, -0.5, 2.2, 4, 1.2, "coat", (-8, 4))]))
    parts.append(("tail1", "body", (0, 3, 15), (0.14, 0, 0), [mid(0, 3.4, -0.9, 1.8, 7.6, 1.8, "coat", span)]))
    parts.append(("tail2", "tail1", (0, 6.6, 0), (0.06, 0, 0), [mid(0, 1.8, -1, 2.4, 4.4, 2, "fringe")]))
    return parts + columns((("f", -8.6, 4.2, 5.8, 11), ("b", 9.4, 4, 5.6, 11)))


def giantsloth():
    """A ground sloth as heavy as an elephant. Walks on the sides of its feet, sits on its tail, and rakes whole trees down with claws like scythes."""
    torso = [(-14, -3, 9, 11), (-7, -1, 13, 15), (2, 0.5, 17, 19), (11, 1, 16, 18), (17, 1, 11, 12)]
    head = [mid(0, -2.2, -5.4, 5.6, 5.8, 7), mid(0, -1.2, -9.6, 4.2, 4.4, 5), mid(0, -0.8, -11.6, 3.6, 3.4, 2.6, "trunk", (-20, 30)), mid(0, -5, -4, 4, 1.2, 4.6)] + pair(1, -1.8, -11.9, 0.7, 1, 0.6, "dark") + eyes(2.7, -3.4, -5.6)
    head += pair(2.4, -4.6, -0.8, 1.2, 2, 1.6)
    jaw = [mid(0, 1, -10.6, 3.6, 2, 11), mid(0, 2.6, -5, 2.4, 2.4, 1, "fringe")]
    parts = quadruped(torso, (9, 7.4, 2.6), 9, (6, 6.6), (-11, 10), [7, 6.5], [0.86, -0.12], [(9, 10.5), (7, 8), (5.6, 6)],
                      [9, 9, 8], [(12, 12), (8.6, 8.4), (5.6, 5.4), (3.4, 3.2)], (head, jaw, (0, 0.6, 0)), toes=3, front=(12, 10, 2.6), pitch=-0.2, claw=1.6)
    furry(parts)
    for name, _, _, _, boxes in parts:
        if name in ("leg_fr4", "leg_fl4"):
            boxes[:] = [b for b in boxes if b["k"] != "claw"]
            boxes += [mid(o * 2, 0.6, -9.4, 1.1, 1.6, 6, "horn") for o in (-1, 0, 1)] + [mid(o * 2, 1.2, -11.4, 0.7, 1, 2.6, "horn") for o in (-1, 0, 1)]
        if name in ("leg_fr2", "leg_fl2"):
            boxes.append(mid(0, 5.4, 2.4, 5, 8, 1, "fringe"))
        if name == "body":
            boxes += [mid(s * 8.4, 8.4, -3, 1, 8, 13, "fringe") for s in (-1, 1)] + [mid(0, 11, -4, 12, 5, 1, "fringe"), mid(0, 11, 5, 12, 5, 1, "fringe")]
        if name == "neck1":
            boxes.append(mid(0, -2, -6, 6, 6, 1, "fringe"))
    return parts


def meganeura():
    """A dragonfly with the span of an eagle: eyes that wrap the head, a needle of a body, four wings of glass."""
    body = [mid(0, 0, -4, 5, 5.4, 6, "carapace"), mid(0, -0.4, 1.6, 4, 4.4, 4, "carapace"), mid(0, -2.8, -2.6, 3, 1, 5, "accent")]
    parts = [("body", None, (0, 17, 0), (0, 0, 0), body)]
    head = [mid(0, 0, -2.6, 3.4, 3.4, 2.8, "carapace"), mid(0, 1.6, -3.2, 2, 1.4, 1.4, "dark")] + pair(0.7, -2, -3.4, 2.6, 3.4, 3.2, "facet")
    parts.append(("head", "body", (0, -0.4, -4), (0, 0, 0), head))
    parent, pivot = "body", (0, -0.4, 5.4)
    for i, g in enumerate((2.6, 2.2, 2, 2, 2.2, 1.6)):
        parts.append((f"tail{i + 1}", parent, pivot, (-0.02, 0, 0), [mid(0, 0, 0, g, g, 4.4, "carapace"), mid(0, -g / 2, 0.4, g * 0.5, 0.5, 1.4, "accent")] + (pair(0.4, -0.3, 4, 0.5, 0.5, 2.2, "claw") if i == 5 else [])))
        parent, pivot = f"tail{i + 1}", (0, 0, 4.2)
    for n, m in (("r", -1), ("l", 1)):
        for k, (z, span, chord, sweep) in enumerate(((-2.4, 25, 5.6, 0.1), (1.6, 23, 7, -0.12))):
            x = 0 if m > 0 else -span
            wing = dict(p=(x, -0.25, 0), s=(half(span), 0.5, half(chord)), k="gauze", r=(-1, 1), taper=((chord * 0.55, chord) if m > 0 else (chord, chord * 0.55), chord))
            parts.append((f"vein_{n}{k + 1}", "body", (m * 1.6, -2.4, z), (0, m * sweep, m * -0.06), [wing, box(x, -0.4, -0.3, span, 0.8, 0.8, "carapace")]))
        for k in range(3):
            parts.append((f"hook_{n}{k + 1}", "body", (m * 1.4, 2.4, -3 + k * 2), (0.5 - 0.3 * k, 0, m * -0.5), [mid(0, 2.2, -0.3, 0.6, 4.4, 0.6, "claw"), mid(0, 4.2, -1.8, 0.5, 0.5, 2, "claw")]))
    return parts


def arthropleura():
    """A millipede as long as a cart with its horse: thirty jointed plates, each on its own legs."""
    def lobes(w, z, d, h):
        return [mid(0, -h * 0.5, z, w * 0.46, h, d, "carapace"), mid(-w * 0.34, -h * 0.36, z, w * 0.32, h * 0.7, d, "carapace"), mid(w * 0.34, -h * 0.36, z, w * 0.32, h * 0.7, d, "carapace"),
                mid(0, -h - 0.1, z + d * 0.3, w * 0.2, 0.6, d * 0.44, "accent")] + pair(w * 0.44, -h * 0.4, z + d * 0.4, w * 0.13, 1, d * 0.7, "accent")

    def feet(parts, parent, i, w, z):
        for n, m in (("r", -1), ("l", 1)):
            x = 0 if m > 0 else -3
            parts.append((f"foot_{n}{i}", parent, (m * w * 0.36, -0.2, z), (0, 0, 0), [box(x, 0, 0, 3, 0.9, 0.9, "claw"), box(m * 2.4 - 0.4, 0, 0, 0.8, 3, 0.8, "claw"), box(x, 0, 2.4, 3, 0.9, 0.9, "claw"), box(m * 2.4 - 0.4, 0, 2.4, 0.8, 3, 0.8, "claw")]))
    parts = [("body", None, (0, 21.2, -14), (0, 0, 0), lobes(12.6, -3, 5.4, 4.6))]
    feet(parts, "body", 0, 12.6, -2)
    head = [mid(0, -1.6, -5, 9, 3.6, 5.4, "carapace"), mid(0, -1.4, -6.6, 6.4, 2.6, 2.2, "carapace")] + pair(2.4, -3.4, -5.4, 1.4, 1.4, 1.6, "eye") + pair(1, 0.2, -7.6, 1.4, 1, 2.6, "horn")
    parts.append(("head", "body", (0, 0, -3), (0.06, 0, 0), head))
    for n, m in (("r", -1), ("l", 1)):
        parts.append((f"feeler_{n}1", "head", (m * 2, -2.4, -6.4), (-0.35, m * -0.5, 0), [mid(0, 0, -6, 0.8, 0.8, 6.4, "claw")]))
        parts.append((f"feeler_{n}2", f"feeler_{n}1", (0, 0, -5.8), (0.4, m * -0.3, 0), [mid(0, 0, -5, 0.5, 0.5, 5.2, "claw")]))
    parent, pivot = "body", (0, 0, 2)
    for i, w in enumerate((13, 13.2, 13.2, 13, 12.6, 12, 11, 9.6, 7.6)):
        parts.append((f"tail{i + 1}", parent, pivot, (0, 0, 0), lobes(w, 0, 5, 4.6 - 0.12 * i) + (pair(1, -0.8, 4.4, 0.9, 0.9, 3.4, "horn") if i == 8 else [])))
        feet(parts, f"tail{i + 1}", i + 1, w, 0.8)
        parent, pivot = f"tail{i + 1}", (0, 0, 4.7)
    return parts


def helicoprion():
    """A slender shark of the open deep. Its lower teeth never fall out: they roll up into a wheel that stands between the jaws."""
    torso = [(-13, 0, 9, 10.4), (-5, 0.2, 11, 13), (4, 0.2, 10, 12.4), (13, 0, 7, 8.6), (19, 0, 4.6, 6)]
    # Fins grow in steps that lean back, so that their edges sweep.
    sail = lambda y, z, n, deep, up=-1, lean=1.5, tall=1.5: [mid(0, y + up * k * tall, z + k * lean, 1.1 - 0.06 * k, tall + 0.5, deep * (1 - 0.8 * (k / n) ** 1.3), "crest") for k in range(n)]
    back = sail(-6.4, -7, 8, 8.4) + sail(-5.4, 9, 3, 4)
    gills = [box(s * 5.7 - 0.25, -3.2, z, 0.5, 5.6, 0.7, "accent") for s in (-1, 1) for z in (-11.6, -9.6, -7.6, -5.6)]
    parts = [("body", None, (0, 15.4, 0), (0, 0, 0), loft(torso, 3, seg=9) + back + gills)]
    skull = loft([(-10, 0.4, 5, 4.6), (-4, -0.6, 7.6, 7), (1, -0.4, 8.6, 9)], 3, seg=6) + loft([(-17, 0.8, 2, 1.8), (-9.4, 0.2, 4.6, 3.8)], 3, seg=5) + eyes(3.5, -2.6, -5.4, 2) + [mid(0, 2.6, -13, 1.6, 1, 8, "teeth")] + pair(1.5, 1.2, -14.8, 0.7, 0.7, 0.9, "dome")
    # The whorl: a flat disc with teeth around its rim, half of it above the jaw.
    whorl = []
    for i in range(11):
        a = -0.35 + i * 2 * math.pi / 11
        y, z = 0.4 + 3.5 * math.sin(a), -9.6 + 3.5 * math.cos(a)
        whorl.append(mid(0, y, z - 0.9, 0.8, 1.8, 1.8, "bone"))
    whorl += [mid(0, 0.4, -12.2, 1.2, 5.2, 5.2, "horn"), mid(0, 0.4, -10.9, 1.5, 2.4, 2.4, "bone")]
    jaw = loft([(-13, 2.6, 2.6, 2), (-6, 2.4, 4.8, 3.2), (0.5, 1.8, 6.6, 4.2)], 3, seg=5) + whorl
    parts += [("head", "body", (0, 0, -12), (0, 0, 0), skull), ("jaw", "head", (0, 2.2, -0.6), (0.2, 0, 0), jaw)]
    fluke = {3: sail(-1, 0, 10, 6, -1, 1.1, 1.7) + sail(1, 0.4, 7, 5, 1, 0.9, 1.5)}
    parts += chain("tail", "body", (0, 0, 18), [0, 0, 0, 0], [7, 6.5, 6, 5], [(4.2, 5.4), (3.2, 4.2), (2.4, 3.2), (1.8, 2.6), (1.2, 1.8)], "z", "skin", fluke)
    return parts + fins(((4.6, 3.6, -6), 0.7, 0.32, 15, 6.4), ((3, 3.4, 11), 0.75, 0.42, 6.4, 3.8))


def basilosaurus():
    """The king of whales, as long as a bus and as slim as an eel: small sharp head, short flippers, a narrow fluke far behind."""
    torso = [(-24, 0, 9.4, 9.6), (-15, 0.4, 12.6, 13), (-4, 0.4, 12.8, 13.2), (9, 0.2, 11.6, 12), (22, 0, 9.6, 10)]
    grooves = [box(x - 0.2, 6.2 - abs(x) * 0.18, -23, 0.4, 0.7, 20, "accent") for x in (-3, -1, 1, 3)]
    parts = [("body", None, (0, 15, 0), (0, 0, 0), loft(torso, 3, seg=9) + grooves + [mid(0, -6.2, 9, 1, 2, 7, "crest"), mid(0, -7.6, 11, 0.9, 1.6, 4.4, "crest"), mid(0, -8.6, 13, 0.8, 1.2, 2.4, "crest")])]
    parts.append(("neck1", "body", (0, 0, -22.6), (0, 0, 0), loft([(-6, 0, 7.4, 7.4), (1, 0, 9, 9.2)], 3, seg=7)))
    head = loft([(-7, -0.4, 6, 5.4), (1, 0, 7.8, 7.6)], 3, seg=4) + loft([(-19, 0.2, 2.6, 2), (-6.4, -0.6, 5, 4)], 3, seg=6) + eyes(3, -0.6, -6, 1.6) + [mid(0, 1.8, -18.4, 2.2, 1.2, 11.6, "teeth"), mid(0, -3.6, -4.6, 1.6, 0.8, 2.2, "dome")]
    parts.append(("head", "neck1", (0, 0, -5.4), (0, 0, 0), head))
    parts.append(("jaw", "head", (0, 1.8, -1), (0.05, 0, 0), loft([(-17.4, 0.9, 2.2, 1.4), (-5, 1.2, 4.4, 2.6), (0.6, 1, 6, 3.6)], 3, seg=6) + [mid(0, -0.1, -16.6, 1.8, 1.1, 10.6, "lowteeth")]))
    flat = lambda w, z, d: [mid(0, 0, z, w, 0.9, d, "crest")]
    parts += chain("tail", "body", (0, 0, 21), [0] * 5, [9, 9, 8.5, 8, 7], [(9, 9.4), (7.4, 7.8), (5.8, 6.2), (4.2, 4.6), (2.8, 3), (1.4, 1.6)], "z", "skin", {4: flat(9, 1, 4) + flat(17, 3, 3.6) + flat(21, 5.4, 2.8) + pair(7.6, 0, 7.8, 5, 0.8, 2.2, "crest")})
    return parts + fins(((5.6, 4.2, -17), 0.7, 0.35, 12, 5.6), ((4, 4.6, 15), 0.8, 0.5, 4.4, 2.4))


def anomalocaris():
    """The first great hunter: a flat body with a fringe of swimming lobes, eyes on stalks and two curled, spiny arms before a round mouth."""
    body, lobes = [], []
    for i in range(9):
        z = -7 + i * 2.3
        t = i / 8
        wide = 6.6 * math.sqrt(max(0.12, 1 - 0.8 * t ** 2.2))
        body.append(mid(0, 0, z, wide, 3.2 - 1.3 * t, 2.5, "shell" if i % 2 else "skin"))
        body.append(mid(0, -1.7 + 0.6 * t, z + 0.3, wide * 0.5, 0.7, 1.7, "accent"))
        for s in (-1, 1):
            w = 5.4 * math.sin(min(1, 0.35 + t * 1.1) * math.pi * 0.62) * (1 - 0.55 * t ** 2)
            lobes.append(box(wide / 2 - 0.3 if s > 0 else -wide / 2 + 0.3 - w, 0.1 + 0.15 * (i % 2), z + 0.2, w, 0.5, 2.6, "frill"))
    parts = [("body", None, (0, 18, 0), (0, 0, 0), body + lobes)]
    head = [mid(0, 0, -4.4, 6, 3.2, 5, "shell"), mid(0, -1.9, -3.6, 4, 0.8, 3.2, "accent"), mid(0, 1.6, -4, 2.8, 0.7, 2.8, "horn")] + pair(3.6, -1.2, -3.2, 1.8, 0.9, 0.9, "horn")
    head += [box(-6.1, -2.2, -4, 1.9, 2, 2, "eye"), box(4.2, -2.2, -4, 1.9, 2, 2, "eye")]
    parts.append(("head", "body", (0, 0, -6.4), (0, 0, 0), head))
    for s, n in ((-1, "r"), (1, "l")):
        parent, pivot = "head", (s * 1.5, 1, -4.2)
        for k in range(4):
            g = 1.9 - 0.32 * k
            spines = [mid(0, g * 0.5 + 0.5, -1.8, 0.5, 1.3, 0.5, "claw")]
            parts.append((f"arm_{n}{k + 1}", parent, pivot, (0.1 if k == 0 else 0.42, -s * 0.14 if k == 0 else 0, 0), [mid(0, 0, -2.6, g, g, 2.9, "skin")] + spines))
            parent, pivot = f"arm_{n}{k + 1}", (0, 0, -2.4)
    fan = {1: [box(0.3, -0.3, 0.6, 5, 0.5, 2.4, "crest"), box(-5.3, -0.3, 0.6, 5, 0.5, 2.4, "crest"), box(0.3, -0.5, 2.2, 3.4, 0.5, 2.6, "crest"), box(-3.7, -0.5, 2.2, 3.4, 0.5, 2.6, "crest")]}
    parts += chain("tail", "body", (0, 0, 13), [0, 0], [3, 3], [(2.6, 1.6), (1.8, 1.2), (1, 0.8)], "z", "skin", fan)
    return parts + fins(((2.8, 0.3, -5), 0.35, 0.12, 7.4, 3.4), ((2.2, 0.3, 8), 0.5, 0.12, 5, 2.8))


SPECIES = {
    # name: builder, back, side, belly, pattern colour, accent, pattern (kind, scale, threshold)
    "Tyrannosaur": (tyrannosaur, (82, 60, 44), (132, 102, 72), (200, 180, 144), (50, 33, 26), (66, 42, 32), ("stripes", 0.42, 0.45)),
    "Baryonyx": (baryonyx, (92, 84, 52), (150, 134, 84), (214, 202, 160), (62, 60, 40), (122, 70, 42), ("bands", 0.3, 0.4)),
    "Dilophosaurus": (dilophosaur, (74, 80, 50), (122, 128, 78), (204, 196, 142), (40, 50, 36), (186, 96, 44), ("spots", 0.45, 0.6)),
    "Pachycephalosaurus": (pachycephalosaur, (112, 72, 44), (166, 118, 72), (222, 200, 158), (82, 50, 36), (130, 84, 52), ("stripes", 0.6, 0.6)),
    "Brachiosaurus": (brachiosaur, (86, 92, 78), (124, 130, 104), (190, 186, 152), (70, 76, 66), (134, 104, 74), ("spots", 0.22, 0.6)),
    "Triceratops": (triceratops, (90, 78, 60), (138, 120, 90), (200, 184, 146), (68, 58, 48), (160, 92, 56), ("spots", 0.3, 0.58)),
    "Ankylosaurus": (ankylosaur, (104, 84, 58), (144, 118, 80), (202, 184, 140), (78, 62, 46), (120, 98, 70), ("spots", 0.5, 0.62)),
    "Pteranodon": (pteranodon, (110, 80, 58), (156, 120, 86), (222, 202, 166), (84, 58, 44), (190, 92, 48), ("bands", 0.4, 0.6)),
    "Guanlong": (guanlong, (92, 70, 44), (158, 122, 70), (218, 198, 150), (62, 46, 34), (196, 74, 44), ("bands", 0.5, 0.5)),
    "Dakotaraptor": (dakotaraptor, (62, 46, 36), (116, 82, 54), (196, 172, 132), (38, 30, 28), (150, 98, 58), ("bands", 0.5, 0.5)),
    "Troodon": (troodon, (70, 76, 70), (118, 122, 104), (204, 200, 172), (46, 52, 50), (92, 116, 122), ("stripes", 0.6, 0.5)),
    "Archaeopteryx": (archaeopteryx, (34, 38, 48), (62, 70, 86), (176, 172, 160), (22, 24, 30), (54, 78, 104), ("stripes", 0.6, 0.5)),
    "Diplodocus": (diplodocus, (104, 92, 72), (148, 134, 106), (206, 194, 160), (82, 72, 60), (118, 88, 62), ("bands", 0.2, 0.5)),
    "Stegosaurus": (stegosaurus, (86, 88, 56), (134, 130, 82), (204, 194, 148), (64, 66, 46), (178, 104, 58), ("spots", 0.4, 0.6)),
    "Kentrosaurus": (kentrosaurus, (110, 80, 50), (160, 124, 78), (214, 194, 146), (76, 56, 40), (146, 82, 50), ("stripes", 0.4, 0.5)),
    "Iguanodon": (iguanodon, (80, 88, 66), (126, 132, 94), (206, 200, 160), (56, 62, 50), (120, 104, 70), ("stripes", 0.34, 0.5)),
    "Mammoth": (mammoth, (150, 102, 60), (104, 65, 40), (60, 37, 27), (48, 29, 22), (112, 72, 46), ("fur", 0.5, 0.6)),
    "Ashfang": (ashfang, (28, 26, 30), (46, 43, 48), (74, 66, 66), (18, 17, 20), (36, 33, 38), ("cracks", 0.16, 0.05)),
    "Cryolophosaurus": (cryolophosaur, (58, 70, 82), (112, 126, 134), (222, 224, 214), (34, 42, 54), (206, 92, 58), ("bands", 0.4, 0.45)),
    "Rimecrest": (rimecrest, (34, 46, 66), (84, 108, 134), (206, 220, 228), (20, 28, 44), (72, 168, 214), ("lights", 0.34, 0.6)),
    "Leaellynasaura": (leaellynasaura, (86, 78, 70), (156, 144, 124), (232, 226, 208), (54, 48, 46), (120, 156, 160), ("stripes", 0.6, 0.5)),
    "MossMatriarch": (matriarch, (66, 74, 44), (104, 100, 66), (158, 146, 104), (58, 88, 40), (84, 104, 50), ("spots", 0.2, 0.5)),
    "Plesiosaur": (plesiosaur, (44, 70, 84), (84, 118, 128), (206, 212, 200), (30, 48, 60), (70, 126, 136), ("spots", 0.34, 0.6)),
    "Ichthyosaur": (ichthyosaur, (40, 56, 78), (96, 116, 134), (222, 224, 218), (30, 40, 58), (58, 78, 102), ("bands", 0.4, 0.75)),
    "Mosasaur": (mosasaur, (26, 40, 50), (60, 82, 88), (190, 196, 182), (16, 24, 32), (92, 58, 48), ("lights", 0.34, 0.75)),
    "Dunkleosteus": (dunkleosteus, (46, 54, 58), (96, 104, 100), (204, 200, 176), (28, 34, 38), (132, 70, 48), ("spots", 0.4, 0.62)),
    "Archelon": (archelon, (66, 58, 42), (112, 108, 78), (212, 200, 156), (44, 44, 36), (182, 122, 58), ("spots", 0.42, 0.58)),
    "GiantSquid": (giantsquid, (92, 26, 34), (142, 48, 46), (208, 150, 134), (60, 14, 26), (176, 84, 74), ("lights", 0.4, 0.62)),
    "Ammonite": (ammonite, (150, 84, 48), (196, 142, 92), (236, 214, 176), (110, 54, 34), (208, 110, 74), ("stripes", 0.9, 0.5)),
    "Trilobite": (trilobite, (52, 44, 40), (104, 86, 70), (184, 164, 132), (34, 28, 28), (150, 96, 54), ("bands", 0.9, 0.5)),
    "Harker": (harker, (112, 104, 110), (166, 154, 154), (214, 200, 190), (84, 72, 84), (172, 104, 112), ("spots", 0.5, 0.62)),
    "Smilodon": (smilodon, (158, 98, 50), (204, 144, 82), (244, 224, 186), (64, 38, 26), (150, 82, 40), ("rosettes", 0.42, 0.6)),
    "CaveLion": (cavelion, (150, 112, 68), (200, 162, 108), (238, 220, 186), (92, 60, 38), (120, 92, 60), ("plain", 0.4, 0.6)),
    "WoollyRhino": (woollyrhino, (126, 84, 50), (96, 60, 36), (62, 40, 28), (48, 30, 22), (110, 74, 46), ("plain", 0.5, 0.6)),
    "GiantSloth": (giantsloth, (142, 116, 78), (116, 90, 58), (84, 64, 44), (58, 44, 32), (130, 104, 70), ("plain", 0.5, 0.6)),
    "Meganeura": (meganeura, (30, 74, 66), (44, 110, 92), (120, 160, 110), (18, 36, 36), (222, 150, 44), ("bands", 0.9, 0.5)),
    "Arthropleura": (arthropleura, (56, 34, 26), (112, 62, 38), (190, 140, 90), (34, 22, 20), (226, 138, 48), ("bands", 0.9, 0.5)),
    "Quetzalcoatlus": (quetzalcoatlus, (150, 136, 112), (202, 190, 164), (238, 230, 210), (108, 74, 54), (174, 74, 42), ("bands", 0.34, 0.45)),
    "Dimorphodon": (dimorphodon, (44, 50, 42), (82, 92, 70), (206, 198, 160), (28, 32, 30), (226, 146, 40), ("stripes", 0.7, 0.5)),
    "Stormcrest": (stormcrest, (30, 30, 50), (62, 62, 92), (150, 150, 172), (18, 18, 32), (74, 92, 168), ("lights", 0.34, 0.6)),
    "Helicoprion": (helicoprion, (48, 60, 76), (98, 114, 126), (222, 220, 208), (28, 36, 50), (62, 70, 88), ("bands", 0.36, 0.55)),
    "Basilosaurus": (basilosaurus, (34, 50, 66), (72, 98, 112), (214, 220, 214), (22, 34, 48), (58, 82, 98), ("spots", 0.24, 0.6)),
    "Anomalocaris": (anomalocaris, (150, 52, 34), (204, 96, 52), (240, 196, 150), (96, 28, 30), (54, 176, 172), ("bands", 0.8, 0.5)),
    "Rootmaw": (rootmaw, (52, 66, 36), (82, 104, 48), (130, 140, 72), (40, 48, 30), (120, 52, 92), ("stripes", 0.5, 0.5)),
}


# What each animal has in its mouth besides a palate, a tongue and a throat.
# pegs: blunt teeth of plant eaters, (first, last) as shares of the jaw from its tip; fangs: (pairs, length) of single long teeth.
MOUTHS = {
    "Helicoprion": dict(fangs=(2, 1.0)), "Basilosaurus": dict(fangs=(5, 1.5)),
    "Dimorphodon": dict(fangs=(3, 1)), "Smilodon": dict(fangs=(3, 1)), "CaveLion": dict(fangs=(4, 1.7)), "WoollyRhino": dict(pegs=(0.3, 0.85)), "GiantSloth": dict(pegs=(0.35, 0.85)),
    "Cryolophosaurus": dict(fangs=(3, 1.7)), "Rimecrest": dict(fangs=(4, 2.6)),
    "Tyrannosaur": dict(fangs=(5, 2.8)), "Baryonyx": dict(fangs=(4, 1.8)), "Ashfang": dict(fangs=(5, 3.4)), "Mosasaur": dict(fangs=(6, 2.6)), "MossMatriarch": dict(fangs=(3, 2.6)),
    "Dilophosaurus": dict(fangs=(3, 1.6)), "Dakotaraptor": dict(fangs=(3, 1.4)), "Harker": dict(fangs=(4, 2.4)), "Plesiosaur": dict(fangs=(3, 1.2)),
    "Diplodocus": dict(pegs=(0.0, 0.4)), "Brachiosaurus": dict(pegs=(0.0, 0.6)),
    "Stegosaurus": dict(pegs=(0.3, 0.8)), "Kentrosaurus": dict(pegs=(0.3, 0.8)), "Iguanodon": dict(pegs=(0.32, 0.85)), "Triceratops": dict(pegs=(0.35, 0.85)), "Ankylosaurus": dict(pegs=(0.25, 0.8)), "Mammoth": dict(pegs=(0.35, 0.9)),
}
FLESH = ("skin", "coat", "trunk", "beak", "horn", "armour")


def mouth(name, parts):
    """Lines the jaws from inside: palate, floor, tongue, and a gullet that turns with the lower jaw and closes the gap at the hinge.

    All of it is measured from the boxes of the head and the jaw, and lies inside them while the mouth is shut."""
    byname = {p[0]: p for p in parts}
    if "jaw" not in byname:
        return parts
    head, jaw, (_, py, pz) = byname["head"][4], byname["jaw"][4], byname["jaw"][2]
    # Everything below is in the space of the jaw: its hinge is 0, the tip lies at negative z.
    upper = [dict(b, p=(b["p"][0], b["p"][1] - py, b["p"][2] - pz)) for b in head if b["k"] in FLESH and abs(b["p"][0] + b["s"][0] / 2) < 0.4 and b["s"][0] >= 0.8]
    lower = [b for b in jaw if b["k"] in FLESH and abs(b["p"][0] + b["s"][0] / 2) < 0.4 and b["s"][0] >= 0.8]
    tip = min(b["p"][2] for b in lower)
    long = -tip
    at = lambda boxes, z: [b for b in boxes if b["p"][2] - 0.01 <= z <= b["p"][2] + b["s"][2] + 0.01]
    floor = lambda z: min((b["p"][1] for b in at(lower, z)), default=min(b["p"][1] for b in lower))
    width = lambda boxes, z: max((b["s"][0] for b in at(boxes, z)), default=0)

    def roof(z):
        near = [y for y in (b["p"][1] + b["s"][1] for b in at(upper, z)) if -2.4 < y < 1.5]
        return max(near) if near else None

    # Cut the jaw where the outline of either half changes, and line each stretch.
    cuts = sorted({round(min(0.0, max(tip + 0.5, z)), 2) for b in lower + upper for z in (b["p"][2], b["p"][2] + b["s"][2])} | {round(tip + 0.5, 2), 0.0})
    runs = []
    for a, b in zip(cuts, cuts[1:]):
        m = (a + b) / 2
        if b - a < 0.4 or not at(lower, m):
            continue
        key = (floor(m), roof(m), width(lower, m), width(upper, m))
        if runs and runs[-1][2] == key:
            runs[-1][1] = b
        else:
            runs.append([a, b, key])
    lining, palate = [], []
    for a, b, (low, high, wl, wu) in runs:
        lining.append(mid(0, low, a, max(0.5, wl - 0.9), 0.5, b - a, "mouth"))
        if high is not None:
            palate.append(mid(0, high + py, a + pz, max(0.5, min(wl, wu) - 0.9), 0.5, b - a, "palate"))
    # The gullet: tall enough that it still meets the palate when the jaw hangs open by a radian.
    skull = max((-b["p"][1] for b in at(upper, -long * 0.15)), default=4)
    deep = min(long * 0.34, skull * 0.72 / 1.25)
    wide = min(width(lower, -deep), width(upper, -deep) or 99) - 0.7
    base = floor(-deep)
    lining.append(mid(0, base + 0.5 - (deep * 1.25 + 0.5) / 2, -deep, max(0.5, wide), deep * 1.25 + 0.5, deep, "throat"))
    # The tongue: a thick root and a thinner, narrower tip.
    m = -long * 0.55
    broad = max(0.5, width(lower, m) * 0.5)
    lining.append(mid(0, floor(m) - 0.4, -long * 0.62, broad, 1, long * 0.62 - deep + 0.6, "tongue"))
    lining.append(mid(0, floor(-long * 0.75) - 0.3, -long * 0.84, max(0.5, broad * 0.72), 0.5, long * 0.24, "tongue"))
    more = MOUTHS.get(name, {})
    if "pegs" in more:
        first, last = more["pegs"]
        a, b = tip + 0.6 + first * long, min(tip + 0.6 + last * long, 0.1 - deep)
        m = (a + b) / 2
        w = half(min(width(lower, m), width(upper, m)) - 0.6)
        thick = 0.5 if w < 3.4 else 1
        lining += pair(w / 2 - thick, floor(m) - 0.9, a, thick, 1, b - a, "lowpegs")
        if roof(m) is not None:
            palate += pair(w / 2 - thick, roof(m) + py - 0.1, a + pz, thick, 1, b - a, "pegs")
            if first == 0:
                # Long-necked ones rake leaves with a row of pegs across the tip.
                lining.append(mid(0, floor(a) - 0.4, a - 0.3, w, 1, 0.6, "lowpegs"))
                palate.append(mid(0, roof(a) + py + 0.4, a + pz - 0.3, w, 1, 0.6, "pegs"))
    if "fangs" in more:
        count, size = more["fangs"]
        for i in range(count):
            z = tip + 0.8 + long * 0.55 * i / count
            s = size * (1 - 0.35 * abs(i - 1) / count)
            thick = 1 if size > 2 else 0.5
            if roof(z) is not None:
                palate += pair(width(upper, z) / 2 - thick - 0.05, roof(z) + py - 0.4, z + pz, thick, s, thick, "fang")
            if i < count - 1:
                # The lower ones stand between the upper ones, further in.
                z += long * 0.55 / count * 0.5
                lining += pair(max(0.0, width(lower, z) / 2 - thick - 0.4), floor(z) - s * 0.7 + 0.3, z, thick, s * 0.7, thick, "fang")
    head += palate
    jaw += lining
    return parts


# Colour of the iris and shape of the pupil: hunters look through a slit, plant eaters through a lying bar, the rest through a round one.
IRIS = {
    "Helicoprion": ((190, 226, 120), "slit"), "Basilosaurus": ((150, 190, 186), "round"), "Anomalocaris": ((70, 210, 196), "round"),
    "Quetzalcoatlus": ((236, 176, 52), "round"), "Dimorphodon": ((240, 120, 40), "round"), "Stormcrest": ((150, 236, 255), "slit"), "Smilodon": ((236, 184, 60), "slit"), "CaveLion": ((226, 170, 58), "round"), "WoollyRhino": ((96, 60, 34), "round"), "GiantSloth": ((112, 76, 40), "round"), "Arthropleura": ((40, 30, 30), "round"),
    "Tyrannosaur": ((232, 146, 30), "slit"), "Baryonyx": ((196, 200, 60), "slit"), "Dilophosaurus": ((240, 196, 50), "slit"), "Guanlong": ((226, 92, 36), "slit"), "Dakotaraptor": ((244, 206, 60), "slit"),
    "Troodon": ((128, 214, 96), "slit"), "Ashfang": ((255, 120, 24), "slit"), "Cryolophosaurus": ((120, 196, 226), "slit"), "Rimecrest": ((140, 236, 255), "slit"), "MossMatriarch": ((186, 212, 62), "slit"),
    "Mosasaur": ((120, 240, 220), "slit"), "Harker": ((236, 226, 214), "slit"), "Rootmaw": ((226, 90, 160), "slit"), "Dunkleosteus": ((212, 200, 150), "round"), "Pteranodon": ((230, 120, 40), "round"),
    "Archaeopteryx": ((216, 160, 46), "round"), "Leaellynasaura": ((110, 156, 206), "round"), "Ichthyosaur": ((88, 118, 150), "round"), "Plesiosaur": ((74, 150, 150), "round"), "GiantSquid": ((236, 200, 90), "bar"),
    "Mammoth": ((122, 74, 36), "round"), "Archelon": ((112, 92, 40), "round"), "Ammonite": ((214, 176, 70), "bar"), "Trilobite": ((60, 50, 60), "round"),
}


def lids(name, parts):
    """Sets every eye into the head: a dark socket around it, a brow over it, and a finely drawn eyeball."""
    for _, _, _, _, bs in parts:
        for b in [b for b in bs if b["k"] == "eye" and "tex" not in b]:
            (x, y, z), (w, h, d) = b["p"], b["s"]
            if name in ("Ammonite", "Trilobite", "Arthropleura") or h != d:
                b["tex"] = (2, 6, 6)
                continue
            # Big heads get big eyes, small ones keep theirs.
            wide = max((q["s"][0] for q in bs if q["k"] in FLESH), default=4)
            size = h if h > 1.6 else 2.5 if wide >= 8 else 1.9
            y, z = y - (size - h) / 2, z - (size - d) / 2
            out = 1 if x + w / 2 > 0 else -1
            # Never sunk into a part of the skull that is wider than the one it was made for.
            near = [q for q in bs if q["k"] in FLESH and q["p"][2] < z + size and q["p"][2] + q["s"][2] > z and q["p"][1] < y + size * 0.7 and q["p"][1] + q["s"][1] > y + size * 0.3 and abs(q["p"][0] + q["s"][0] / 2) < 0.4]
            side = max((q["s"][0] / 2 for q in near), default=0) + 0.3
            if side > abs(x + w / 2) + w / 2:
                x = side - w if out > 0 else -side
            b.update(p=(x, y, z), s=(w, size, size), tex=(2, 6, 6))
            hunter = IRIS.get(name, (0, "bar"))[1] == "slit"
            m = 0.4
            bs.append(dict(p=(x - out * 0.16, y - m, z - m), s=(w, size + 2 * m, size + 2 * m), k="lid", r=b["r"], tex=(1, 3, 3)))
            bs.append(dict(p=(x + out * (0.3 if hunter else 0.16), y - m - 0.12, z - m - 0.2), s=(w, 0.62, size + 2 * m + 0.4), k="brow", r=b["r"], tex=(1, 1, 3)))
    return parts


def eye(name, face, gx, gy, w, h, back, glows):
    """The eyeball seen from the side; f runs from the back of the head to the front. Returns colours and where it glows."""
    iris, pupil = IRIS.get(name, ((190, 124, 52), "bar"))
    iris = np.array(iris, float)
    lid = np.array(back, float) * 0.55
    if face not in ("left", "right"):
        return np.broadcast_to(lid, gx.shape + (3,)).copy(), np.zeros(gx.shape, bool)
    f = (gx + 0.5) / w if face == "right" else 1 - (gx + 0.5) / w
    t = (gy + 0.5) / h
    x, y = (f - 0.5) * 2, (t - 0.52) * 2
    r = np.hypot(x, y)
    fibre = 0.86 + 0.22 * np.sin(np.arctan2(y, x) * 11) * (r > 0.3)
    rgb = iris * (np.clip(1.28 - 0.62 * r, 0.4, 1.3) * fibre)[..., None]
    # Lit from above through the lens, so the lower half is the brighter one.
    rgb *= (0.8 + 0.34 * t)[..., None]
    rgb[r > 0.86] = iris * 0.26
    hole = {"slit": np.abs(x) < 0.27 * np.sqrt(np.clip(1 - (y / 0.92) ** 2, 0, 1)), "bar": (np.abs(y) < 0.27) & (np.abs(x) < 0.5), "round": r < 0.5}[pupil]
    rgb[hole] = (12, 9, 10)
    shine = np.hypot(x - 0.36, y + 0.42) < 0.24
    rgb[shine] = (255, 252, 240)
    rgb[np.hypot(x + 0.4, y - 0.46) < 0.13] = np.clip(iris * 1.5 + 40, 0, 255)
    # The corners are round, and a hunter's upper lid falls towards the snout.
    over = -0.8 + (0.42 * (x + 1) / 2 if pupil == "slit" else 0.1 * np.abs(x))
    shut = (y < over) | (y > 0.98 - 0.25 * x ** 2) | (np.abs(x) > 0.96) | (r > 1.18)
    rgb[~shut & (y < over + 0.3) & ~shine] *= 0.6
    rgb[shut] = lid
    return rgb, glows & ~shut & ~hole


def build(name):
    return lids(name, mouth(name, SPECIES[name][0]()))


def value_noise(seed, p):
    """Smooth 3D noise in 0..1 for an (n, 3) array."""
    i = np.floor(p).astype(np.int64)
    f = p - i
    f = f * f * (3 - 2 * f)
    out = 0
    for c in range(8):
        o = np.array([c & 1, c >> 1 & 1, c >> 2 & 1])
        q = i + o
        h = (q[..., 0] * 374761393 + q[..., 1] * 668265263 + q[..., 2] * 2147483647 + seed * 1274126177) & 0xFFFFFFFF
        h = ((h ^ h >> 13) * 1274126177) & 0xFFFFFFFF
        v = ((h ^ h >> 16) & 0xFFFF) / 65535
        out = out + v * np.prod(np.where(o, f, 1 - f), axis=-1)
    return out


def scales(seed, p):
    """Cell pattern: (distance to the border between two scales, random value of the scale)."""
    base = np.floor(p).astype(np.int64)
    near = np.full(p.shape[:-1], 9.0)
    second = np.full(p.shape[:-1], 9.0)
    tone = np.zeros(p.shape[:-1])
    for i in range(27):
        q = base + np.array([i % 3 - 1, i // 3 % 3 - 1, i // 9 - 1])
        h = (q[..., 0] * 73856093 + q[..., 1] * 19349663 + q[..., 2] * 83492791 + seed * 2654435761) & 0xFFFFFFFF
        h = ((h ^ h >> 15) * 2246822519) & 0xFFFFFFFF
        h = h ^ h >> 13
        o = np.stack([(h & 255) / 255, (h >> 8 & 255) / 255, (h >> 16 & 255) / 255], -1)
        d = np.linalg.norm(q + 0.2 + 0.6 * o - p, axis=-1)
        closer = d < near
        second = np.where(closer, near, np.minimum(second, d))
        tone = np.where(closer, (h >> 24 & 255) / 255, tone)
        near = np.where(closer, d, near)
    return second - near, tone


def shade(sp, kind, face, pos, t, gx, gy, w, h, seed, name=None):
    """Colour, alpha and glow for one face. pos: bind-space points, t: 0 at the back, 1 at the belly, gx/gy: texel in the face."""
    _, back, side, belly, mark, accent, (pattern, scale, limit) = sp
    c = lambda v: np.broadcast_to(np.array(v, float), pos.shape).copy()
    n = value_noise(seed, pos * 0.35)
    fine = value_noise(seed + 9, pos * 1.7)
    grain = np.random.default_rng(seed + w * 7 + h).random(t.shape)
    alpha = np.full(t.shape, 255.0)
    glow = np.zeros(t.shape)
    glow_rgb = c((255, 150, 40))
    edge = (gy == h - 1) | (gx == 0) & (w > 4)
    if kind in ("skin", "foot"):
        k = np.clip(t + 0.22 * (n - 0.5), 0, 1)[..., None]
        if face == "top":
            k = k * 0 + 0.05
        elif face == "bottom":
            k = k * 0 + 0.95
        rgb = np.where(k < 0.45, np.array(back) + (np.array(side, float) - back) * np.clip(k / 0.4, 0, 1), np.array(side) + (np.array(belly, float) - side) * np.clip((k - 0.55) / 0.3, 0, 1))
        wave = value_noise(seed + 3, pos * scale * np.array([0.6, 0.6, 1.5]))
        if pattern == "stripes":
            hit = np.abs(np.sin(pos[..., 2] * scale + (wave - 0.5) * 5 + pos[..., 1] * 0.1)) < limit * (1 - t)
        elif pattern == "bands":
            hit = (np.sin(pos[..., 2] * scale + (wave - 0.5) * 3) > limit) & (t < 0.6)
        else:
            hit = (wave > limit) & (t < 0.72)
        if pattern == "cracks":
            v = np.abs(value_noise(seed + 4, pos * scale) - 0.5) + 0.35 * np.abs(value_noise(seed + 5, pos * scale * 2.3) - 0.5)
            hot = v < limit
            rgb[v < limit * 2.1] = (74, 34, 24)
            rgb[hot] = (255, 158, 44)
            rgb[v < limit * 0.4] = (255, 224, 130)
            glow[hot] = 255
        else:
            rgb[hit] = rgb[hit] * 0.52 + np.array(mark) * 0.48
        if pattern == "lights" and kind == "skin":
            # Rows of cold lights along the flanks, dark until the beast is angry.
            row = np.abs(t - 0.42) < 0.07
            dot = row & (np.sin(pos[..., 2] * 0.8) > 0.55) & (np.array(face in ("left", "right")))
            rgb[dot], glow[dot], glow_rgb[:] = (120, 220, 214), 255, (90, 226, 230)
        # Scales of uneven size with dark seams, larger towards the belly, where they turn into broad plates.
        seam, tone = scales(seed, pos * (0.42 if face == "bottom" else 0.62))
        cold = glow == 0
        step = np.floor(tone * 4) / 4
        rgb = np.where(cold[..., None], rgb * (0.93 + 0.12 * step)[..., None], rgb)
        rgb[(seam < 0.08) & cold] *= 0.86
        rgb[(seam > 0.55) & cold] *= 1.05
        if face == "bottom" or face == "front":
            rgb[(np.floor(pos[..., 2] * 0.5) % 2 == 0) & (t > 0.8) & cold] *= 0.93
        # Soft light from above and a shadow along lower edges give the big faces some roundness.
        if face not in ("top", "bottom") and h > 6:
            f = gy / (h - 1)
            rgb = np.where(cold[..., None], rgb * (1.1 - 0.3 * f ** 2)[..., None], rgb)
        elif w > 8:
            f = np.abs(gx / (w - 1) - 0.5) * 2
            rgb = np.where(cold[..., None], rgb * (1.06 - 0.16 * f ** 3)[..., None], rgb)
        if kind == "foot":
            rgb *= 0.82
    elif kind in ("coat", "fringe", "tuft"):
        # Overlapping locks of hair: each lock is lit at its root, darkens downwards and ends in a ragged point over the next one.
        across = pos[..., 2] if face in ("left", "right") else pos[..., 0]
        down = -pos[..., 2] if face in ("top", "bottom") else pos[..., 1]
        wind = 1.3 * (value_noise(seed + 20, pos * np.array([0.12, 0.2, 0.12])) - 0.5) * 2
        cat = name in ("Smilodon", "CaveLion")
        lane = (across + wind) / (1.1 if cat else 1.6)
        col = np.floor(lane).astype(int)
        jitter = ((col * 7919 + 104729) % 97) / 97
        length = 3 if cat else 5.2 if kind == "coat" else 6
        run = down / length + jitter
        point = np.abs(lane - col - 0.5) * 2
        fall = (run + 0.32 * point) % 1
        lock = ((np.floor(run + 0.32 * point).astype(int) * 31 + col * 17) % 11) / 10
        hair = value_noise(seed + 21, np.stack([across * 2.6 + wind, down * 0.35, pos[..., 0] * 0 + 3], -1))
        k = np.clip(t + 0.3 * (n - 0.5), 0, 1)[..., None] if kind == "coat" else np.clip(0.62 + 0.3 * (gy / max(1, h - 1)) + 0.2 * (n - 0.5), 0, 1)[..., None]
        if kind == "tuft":
            k = k * 0 + 0.1
        b, m, d = np.array(back, float), np.array(side, float), np.array(belly, float)
        rgb = np.where(k < 0.5, b + (m - b) * k * 2, m + (d - m) * (k - 0.5) * 2)
        if cat:
            # Short and sleek: the light runs over the muscles, single hairs hardly show.
            muscle = value_noise(seed + 26, pos * 0.2)
            rgb = rgb * (0.98 + 0.26 * (muscle - 0.5) + 0.05 * (0.5 - fall) + 0.07 * (hair - 0.5))[..., None]
            if face not in ("top", "bottom") and h > 5:
                rgb *= (1.08 - 0.22 * (gy / (h - 1)) ** 2)[..., None]
        else:
            # Long hair in waves, warmer where the sun gets at it.
            wave = value_noise(seed + 26, pos * np.array([0.14, 0.09, 0.14]))
            rgb = rgb * (1.1 - 0.22 * fall + 0.1 * (lock - 0.5) + 0.14 * (hair - 0.5) + 0.34 * (wave - 0.5))[..., None]
            rgb = rgb * (1 + np.clip(wave - 0.55, 0, 1)[..., None] * np.array([0.5, 0.26, 0.02]))
            rgb[fall > 0.93] *= 0.9
        if face == "bottom":
            rgb *= 0.72
        if cat and kind == "coat":
            if name == "Smilodon":
                # Broken rings with a warm middle on the flanks, dwindling to spots below and on the legs.
                seam, _ = scales(seed + 40, pos * np.array([0.42, 0.42, 0.34]))
                size_ = np.clip(1.1 - t * 0.9, 0.15, 1)
                ring = (seam > 0.5 - 0.2 * size_) & (seam < 0.5 + 0.2 * size_) & (n > 0.26) & (t < 0.86)
                core = (seam >= 0.5 + 0.2 * size_) & (t < 0.6)
                rgb[core] = rgb[core] * 0.8 + np.array(accent, float) * 0.2
                rgb[ring] = rgb[ring] * 0.3 + np.array(mark, float) * 0.7
            # A darker line along the spine.
            spine = (np.abs(pos[..., 0]) < 1.1) & (face == "top")
            rgb[spine] = rgb[spine] * 0.72 + np.array(mark, float) * 0.2
        if kind in ("fringe", "tuft") and face not in ("top", "bottom"):
            f = (gy + 1) / h
            up = f if kind == "fringe" else 1 - f
            ragged = 0.6 + 0.4 * ((col * 37 % 13) / 12) - 0.26 * point
            alpha[up > ragged] = 0
            rgb *= (0.86 + 0.24 * f)[..., None]
        elif kind in ("fringe", "tuft"):
            alpha[:] = 0
    elif kind in ("pad", "paw", "nose", "ear", "tip"):
        # The small parts of a cat: whisker pads, toes, nose, the inside of the ears, the tuft of the tail.
        base = {"pad": np.array(belly, float) * 0.86 + np.array(side, float) * 0.12, "paw": np.array(belly, float) * 0.94, "nose": np.array((92, 54, 50)), "ear": np.array((150, 104, 88)), "tip": np.array(mark, float) * 0.7}[kind]
        rgb = c(base) * (0.95 + 0.12 * (n - 0.5) + 0.05 * (grain - 0.5))[..., None]
        if kind == "pad" and face in ("left", "right", "front"):
            rgb[(gy % 2 == 1) & (gx % 3 == 1) & (gy < h - 1)] *= 0.8
        if kind == "paw" and face == "front":
            rgb[(gx % max(2, w // 4) == 0) & (gx > 0) & (gy > 0)] *= 0.55
            rgb[(gx % max(2, w // 4) == 1) & (gy == h - 1)] = (46, 38, 34)
    elif kind == "trunk":
        # Bare wrinkled skin with sparse hair.
        rings = value_noise(seed + 22, pos * np.array([0.25, 1.5, 0.25]))
        rgb = c((104, 78, 62)) * (0.76 + 0.3 * rings + 0.16 * n + 0.08 * (grain - 0.5))[..., None]
        rgb[rings < 0.3] *= 0.8
        rgb[grain > 0.94] = (74, 46, 32)
    elif kind == "ivory":
        along = np.clip((gx if face in ("left", "right") else gy) / max(1, (w if face in ("left", "right") else h) - 1), 0, 1)
        rgb = c((232, 218, 184)) * (0.86 + 0.16 * n + 0.05 * (grain - 0.5))[..., None]
        rgb[value_noise(seed + 23, pos * 1.3) > 0.74] *= 0.88
        if face == "bottom":
            rgb *= 0.8
    elif kind == "nail":
        rgb = c((170, 152, 126)) * (0.85 + 0.2 * n)[..., None]
    elif kind in ("teeth", "lowteeth"):
        rgb = c((240, 232, 206)) * (0.86 + 0.14 * fine)[..., None]
        pitch = 4
        along = np.abs((gx % pitch) - (pitch - 1) / 2) / (pitch / 2)
        depth = (gy + 0.5) / h if kind == "teeth" else 1 - (gy + 0.5) / h
        alpha[(along > 1.05 - depth) & (depth > 0.2)] = 0
        if face in ("top", "bottom"):
            alpha[:] = 0
    elif kind == "ice":
        # Clear at the edges, milky inside, with a few bright cracks.
        deep = value_noise(seed + 31, pos * 0.5)
        rgb = c((126, 178, 212)) * (0.8 + 0.42 * deep + 0.08 * (grain - 0.5))[..., None]
        crack = np.abs(value_noise(seed + 32, pos * 0.8) - 0.5) < 0.035
        rgb[crack] = (226, 246, 255)
        glow[crack | (deep > 0.72)] = 150
        glow_rgb[:] = (70, 130, 170)
        rim = (gx == 0) | (gx == w - 1) | (gy == 0)
        rgb[rim] = rgb[rim] * 0.5 + np.array((228, 244, 252)) * 0.5
    elif kind == "spark":
        rgb = c((196, 240, 255)) * (0.8 + 0.3 * fine)[..., None]
        glow[:], glow_rgb[:] = 255, (150, 226, 255)
    elif kind == "eye":
        rgb, lit = eye(name, face, gx, gy, w, h, back, pattern in ("cracks", "lights"))
        glow[lit] = 255
        if pattern == "lights":
            glow_rgb[:] = (120, 240, 230)
    elif kind in ("lid", "brow"):
        # Wrinkled skin, darkest close to the eye.
        rgb = c(np.array(back, float) * (0.6 if kind == "lid" else 0.8) + np.array(side, float) * (0.12 if kind == "lid" else 0.16)) * (0.84 + 0.3 * grain)[..., None]
        if kind == "brow" and h > 1:
            rgb[gy == h - 1] *= 0.6
    elif kind in ("bone", "horn", "claw", "beak", "dome"):
        base = {"bone": (206, 194, 168), "horn": (190, 170, 130), "claw": (52, 44, 38), "beak": (204, 160, 96), "dome": (190, 158, 118)}[kind]
        rgb = c(base) * (0.78 + 0.3 * n + 0.08 * (grain - 0.5))[..., None]
        rgb[(gy % 3 == 0) & (fine > 0.55)] *= 0.84
        rgb[gy == h - 1] *= 0.8
    elif kind == "quill":
        # Flight feathers side by side, barred, each with its own pointed end.
        flat = face in ("top", "bottom")
        across = pos[..., 0] if flat else pos[..., 2]
        out = 1 - (gy + 0.5) / h if flat else (gy + 0.5) / h
        lane = across / 1.5 + (0 if flat else 100)
        col = np.floor(lane).astype(int)
        point = np.abs(lane - col - 0.5) * 2
        rgb = c(np.array(side, float) * 0.55 + np.array(accent, float) * 0.45) * (0.82 + 0.3 * n)[..., None]
        rgb[np.sin(out * 15 + col * 0.35) > 0.35] = np.array(back) * 0.85
        rgb[out > 0.84] = np.array(belly) * 0.92
        rgb[point > 0.8] *= 0.72
        middle = np.abs((gx + 0.5) / w - 0.5) * 2 if flat else 0 * out
        alpha[out > 1 - 0.13 * point - 0.05 * (col % 3) - 0.24 * middle ** 2] = 0
        if face in ("front", "back"):
            alpha[:] = 0
    elif kind == "scute":
        # Bony plate: pale worn middle, dark rim.
        rgb = c(np.array(side, float) * 0.55 + np.array(belly, float) * 0.5) * (0.82 + 0.3 * n)[..., None]
        rgb[(gx == 0) | (gy == 0) | (gx == w - 1) | (gy == h - 1)] *= 0.66
    elif kind == "armour":
        # Old bone: pitted, with growth lines around the middle of the plate, chipped pale at the upper edge, stained below.
        rim = np.minimum(np.minimum(gx, w - 1 - gx), np.minimum(gy, h - 1 - gy))
        k = np.clip(0.15 + 0.75 * t + 0.5 * (n - 0.5), 0, 1)[..., None]
        rgb = (np.array(back, float) * 1.25 * (1 - k) + (np.array(side, float) * 0.7 + np.array(belly, float) * 0.36) * k) * (0.86 + 0.28 * fine)[..., None]
        ring = np.abs((rim + 2.2 * n) % 4 - 2) < 0.5
        rgb[ring & (rim > 1)] *= 0.84
        pits = (value_noise(seed + 21, pos * 2.6) > 0.74) & (rim > 0)
        rgb[pits] *= 0.6
        rgb[np.roll(pits, 1, 0) & ~pits & (rim > 0)] *= 1.18
        stain = value_noise(seed + 22, pos * 0.5) > 0.6
        rgb[stain] = rgb[stain] * 0.68 + np.array(accent, float) * 0.36
        # The line by which a fish feels the water.
        if face in ("left", "right") and h > 8:
            line = np.abs(gy - h * 0.42 - 1.6 * np.sin(pos[..., 2] * 0.7)) < 0.8
            rgb[line] = np.array(back) * 0.55
        rgb[rim == 0] *= 0.55
        rgb[(rim == 1) & (gy <= 1) | (rim == 1) & (gx <= 1)] *= 1.3
    elif kind == "shell":
        # Rings of growth and amber rays, like polished tortoiseshell.
        rim = np.minimum(np.minimum(gx, w - 1 - gx), np.minimum(gy, h - 1 - gy))
        turn = np.arctan2(gy - h * 0.62, gx - (w - 1) / 2)
        far = np.hypot((gx - (w - 1) / 2) / max(w, 1), (gy - h * 0.62) / max(h, 1))
        ray = np.sin(turn * 9 + 5 * n) > 0.25 - far
        rgb = c(np.array(back, float) * 0.95) * (0.8 + 0.4 * fine)[..., None]
        rgb[ray] = (np.array(accent, float) * 0.95 * (0.72 + 0.45 * n)[..., None])[ray]
        rgb[far < 0.16] = np.array(accent) * 1.3
        rgb[rim % 3 == 2] *= 0.8
        rgb[rim == 0] = np.array(back) * 0.42
        rgb[(rim == 1) & (gy <= 1)] *= 1.35
        moss = (value_noise(seed + 23, pos * 0.45) > 0.7) & (grain > 0.25)
        rgb[moss] = rgb[moss] * 0.4 + np.array((74, 110, 58)) * 0.6
    elif kind == "whorl":
        # One spiral over all the pieces: ribs across, a dark seam where the coils meet, pale at the crest.
        Y, Z = pos[..., 1] - 14, pos[..., 2]
        r, a = np.hypot(Y, Z), np.arctan2(Y, Z)
        coil = (np.log(np.maximum(r, 0.4) / 9.6) / np.log(2.0) - a / (2 * np.pi)) % 1
        rgb = np.array(side, float) * (1 - coil[..., None]) + np.array(belly, float) * coil[..., None]
        rib = np.sin(a * 24 + coil * 1.6)
        if face in ("left", "right"):
            rgb[rib > 0.15] = (rgb * 0.62 + np.array(back, float) * 0.3)[rib > 0.15]
            rgb[(coil < 0.13) | (r < 0.9)] = np.array(mark) * 0.62
            rgb[(coil > 0.13) & (coil < 0.24)] *= 0.82
        else:
            rgb = c(np.array(side, float) * 0.5 + np.array(belly, float) * 0.5)
            rgb[rib > 0.15] = np.array(back) * 0.95
        flame = value_noise(seed + 24, pos * 0.5) > 0.64
        rgb[flame] = rgb[flame] * 0.7 + np.array(accent, float) * 0.28
        rgb = rgb * (0.86 + 0.24 * fine)[..., None]
    elif kind == "carapace":
        # Dark jointed armour: a light ridge on top, grains, rust along the hem.
        rim = np.minimum(np.minimum(gx, w - 1 - gx), np.minimum(gy, h - 1 - gy))
        rgb = (np.array(side, float) * (1.18 if face == "top" else 0.86)) * (0.74 + 0.44 * fine)[..., None]
        rgb[value_noise(seed + 25, pos * 2.4) > 0.7] *= 1.3
        hem = (gy >= h - 2) if face != "top" else (gx <= 1) | (gx >= w - 2)
        rgb[hem] = rgb[hem] * 0.55 + np.array(accent, float) * 0.42
        rgb[rim == 0] *= 0.6
    elif kind in ("accent", "crest", "frill", "plate"):
        base = np.array(accent, float) if kind != "plate" else np.array(side, float) * 0.8
        rgb = c(base) * (0.8 + 0.36 * n)[..., None]
        if kind in ("crest", "frill"):
            vein = np.abs(value_noise(seed + 30, pos * np.array([0.5, 0.35, 0.35])) - 0.5) < 0.06
            rgb[vein] = rgb[vein] * 0.6 + np.array(mark) * 0.3
        rgb[edge] *= 0.78
    elif kind == "membrane":
        # Skin stretched between fine struts, darker towards the trailing edge.
        rgb = c(np.array(side, float) * 0.6 + np.array(accent, float) * 0.35) * (0.86 + 0.24 * n)[..., None]
        if face in ("top", "bottom"):
            back_edge = 1 - gy / max(1, h - 1)
            rgb *= (1.08 - 0.34 * back_edge)[..., None]
            rgb[(gx + (back_edge * 5).astype(int)) % 9 == 0] *= 0.74
            rgb[back_edge > 0.96] *= 0.7
    elif kind == "gauze":
        # A net of dark veins with panes that catch the light; most of a pane is not there at all.
        cell = (gx // 5 * 13 + gy // 4 * 29 + gx // 10 * 7) % 11
        vein = ((gx + gy // 4 * 2) % 5 == 0) | (gy % 4 == 0) | (gy > h - 3)
        rgb = c((196, 214, 196)) * (0.8 + 0.3 * n)[..., None]
        rgb[vein] = np.array(accent, float) * 0.5 + (24, 22, 14)
        alpha[~vein & (((gx + gy) % 2 == 0) | (cell > 6))] = 0
        if face not in ("top", "bottom"):
            alpha[:] = 0
        spot = (np.abs(gx / max(1, w - 1) - (0.94 if face == "top" else 0.94)) < 0.03) & (gy < 4)
        rgb[spot], alpha[spot] = accent, 255
    elif kind == "facet":
        rgb = c((150, 44, 30)) * (0.8 + 0.4 * n)[..., None]
        rgb[(gx + gy) % 2 == 0] *= 0.62
        rgb[(gy < h * 0.4) & (gx < w * 0.4) & ((gx + gy) % 2 == 1)] = (244, 170, 120)
    elif kind in ("moss", "sprout"):
        rgb = c((84, 122, 44)) * (0.66 + 0.6 * fine)[..., None]
        rgb[grain > 0.93] = (150, 176, 84)
        if kind == "moss" and face not in ("top", "bottom"):
            alpha[(gy > h * 0.55) & (grain > 0.45)] = 0
    elif kind == "stem":
        rgb = c((206, 196, 162)) * (0.85 + 0.2 * fine)[..., None]
    elif kind == "cap":
        rgb = c((52, 140, 128)) * (0.8 + 0.35 * n)[..., None]
        dots = value_noise(seed + 7, pos * 1.1) > 0.68
        rgb[dots] = (176, 246, 214)
        glow[dots] = 200
        glow_rgb[:] = (120, 240, 200)
    elif kind == "petal":
        inner = face == "back"
        rgb = c((150, 44, 82) if inner else (76, 98, 44)) * (0.76 + 0.4 * n)[..., None]
        rgb[np.abs(np.sin(pos[..., 0] * 1.3)) < 0.25] *= 0.72
        if inner:
            spots = value_noise(seed + 7, pos * 0.9) > 0.7
            rgb[spots] = (236, 196, 88)
            glow[spots] = 220
            glow_rgb[:] = (240, 200, 90)
    elif kind in ("bark", "vine"):
        rgb = c((74, 56, 40) if kind == "bark" else side) * (0.72 + 0.5 * n)[..., None]
        rgb[np.abs(np.sin(pos[..., 0] * 1.1 + n * 4)) < 0.24] *= 0.7
        rgb[(value_noise(seed + 8, pos * 0.5) > 0.66)] = np.array((82, 118, 46)) * 0.9
    elif kind in ("mouth", "palate"):
        # Wet flesh with a paler gum along the rim; the palate is ribbed across.
        rim = np.minimum(gx, w - 1 - gx)
        rgb = c((142, 58, 60) if kind == "palate" else (126, 44, 46)) * (0.75 + 0.4 * n)[..., None]
        if kind == "palate" and face == "bottom":
            rgb[np.floor(pos[..., 2] * 1.0) % 2 == 0] *= 0.8
            rgb[np.abs(gx - (w - 1) / 2) < 0.8] *= 0.76
        if face in ("top", "bottom") and w > 4:
            rgb[rim == 0] = (178, 98, 92)
        if pattern == "cracks":
            glow[n > 0.55] = 170
    elif kind == "throat":
        # The way down: folds of flesh round a black hole. The sides are the muscle of the cheek.
        rgb = c((118, 36, 40)) * (0.72 + 0.4 * n)[..., None]
        if face in ("front", "back") or face == "top" and h == w:
            x, y = (gx + 0.5) / w * 2 - 1, (gy + 0.5) / h * 2 - 1
            far = np.hypot(x, y * 0.92 - (0.12 if face == "front" else 0))
            rgb *= np.clip(0.35 + 0.85 * far, 0, 1.15)[..., None]
            rgb[(np.sin(far * 13) > 0.7) & (far > 0.5)] *= 0.8
            rgb[far < 0.52] = (34, 8, 12)
            rgb[far < 0.36] = (12, 3, 5)
            if pattern == "cracks":
                rgb[far < 0.52], glow[far < 0.52] = (255, 120, 30), 230
                rgb[far < 0.3] = (255, 214, 120)
        else:
            rgb[np.abs(np.sin(pos[..., 1] * 1.6 + pos[..., 2] * 0.8 + n * 3)) < 0.3] *= 0.76
            rgb *= 0.86
    elif kind == "tongue":
        rgb = c((178, 88, 92)) * (0.82 + 0.28 * n)[..., None]
        if face == "top":
            rgb[np.abs(gx - (w - 1) / 2) < 0.8] *= 0.78
            rgb[grain > 0.9] = (206, 126, 122)
        elif face != "front":
            rgb *= 0.8
        if pattern == "cracks":
            rgb *= 0.6
    elif kind in ("pegs", "lowpegs"):
        # Close-set blunt teeth for plants, worn brown at the gum.
        out = (gy + 0.5) / h if kind == "pegs" else 1 - (gy + 0.5) / h
        rgb = c((222, 206, 164)) * (0.82 + 0.18 * fine)[..., None]
        rgb[out < 0.3] *= 0.8
        rgb[gx % 3 == 2] *= 0.55
        if face in ("top", "bottom"):
            rgb *= 0.9
    elif kind == "fang":
        out = (gy + 0.5) / h
        rgb = c((244, 236, 212)) * (0.84 + 0.16 * fine)[..., None]
        rgb[out < 0.2] *= 0.8
    else:
        rgb = c((20, 16, 16))
    return rgb, alpha, glow, glow_rgb


ALPHAS = {
    "Helicoprion": ((66, 26, 34), (128, 58, 58), (228, 200, 180), (38, 14, 22), (232, 160, 70)), "Basilosaurus": ((150, 158, 160), (196, 202, 200), (240, 240, 232), (104, 116, 124), (92, 140, 150)),
    "Smilodon": ((44, 38, 44), (92, 82, 88), (196, 186, 178), (20, 18, 24), (120, 60, 40)), "CaveLion": ((206, 200, 190), (228, 222, 212), (246, 242, 234), (160, 150, 140), (150, 120, 90)),
    "WoollyRhino": ((206, 196, 178), (168, 154, 134), (120, 106, 92), (88, 76, 66), (150, 132, 112)), "GiantSloth": ((92, 50, 32), (128, 70, 42), (70, 42, 30), (48, 28, 22), (150, 90, 54)),
    "Arthropleura": ((26, 30, 44), (52, 62, 88), (150, 160, 170), (16, 18, 28), (90, 206, 196)),
    "Cryolophosaurus": ((206, 212, 214), (164, 176, 184), (236, 236, 230), (96, 112, 128), (52, 132, 176)),
    # The strongest of a kind wear other colours: back, side, belly, pattern, accent.
    "Tyrannosaur": ((36, 26, 28), (94, 36, 32), (196, 160, 128), (18, 12, 14), (190, 60, 34)), "Baryonyx": ((30, 52, 62), (62, 104, 110), (214, 210, 176), (18, 32, 42), (214, 122, 48)),
    "Dilophosaurus": ((46, 34, 68), (96, 72, 118), (214, 196, 170), (28, 20, 44), (232, 170, 48)), "Pachycephalosaurus": ((44, 58, 88), (92, 112, 142), (222, 214, 190), (26, 34, 56), (204, 78, 52)),
    "Brachiosaurus": ((112, 104, 96), (178, 166, 146), (226, 216, 190), (78, 62, 58), (150, 78, 52)), "Triceratops": ((58, 34, 34), (132, 66, 48), (220, 188, 142), (36, 22, 26), (238, 164, 62)),
    "Ankylosaurus": ((38, 38, 44), (84, 82, 88), (186, 176, 158), (22, 22, 28), (202, 142, 60)), "Pteranodon": ((34, 34, 46), (74, 74, 92), (222, 214, 200), (20, 20, 30), (222, 92, 52)),
    "Guanlong": ((22, 44, 48), (44, 96, 96), (210, 204, 172), (12, 26, 32), (240, 152, 40)), "Dakotaraptor": ((22, 26, 40), (46, 58, 84), (190, 186, 178), (12, 14, 24), (214, 72, 56)),
    "Troodon": ((92, 78, 52), (170, 146, 92), (232, 220, 180), (58, 46, 32), (62, 158, 150)), "Archaeopteryx": ((64, 26, 30), (128, 52, 44), (224, 196, 150), (36, 14, 20), (236, 170, 60)),
    "Diplodocus": ((52, 66, 74), (102, 120, 124), (212, 210, 192), (32, 42, 50), (188, 120, 62)), "Stegosaurus": ((48, 36, 52), (104, 76, 92), (212, 188, 160), (30, 22, 34), (240, 128, 44)),
    "Kentrosaurus": ((30, 42, 34), (68, 92, 62), (204, 200, 150), (18, 26, 22), (224, 186, 70)), "Iguanodon": ((70, 46, 30), (150, 98, 54), (226, 204, 158), (42, 28, 22), (64, 116, 104)),
    "Mammoth": ((214, 206, 190), (176, 164, 146), (128, 114, 100), (90, 78, 68), (150, 134, 116)), "Plesiosaur": ((70, 34, 58), (134, 72, 96), (226, 206, 200), (42, 20, 38), (236, 150, 110)),
    "Dunkleosteus": ((70, 30, 28), (128, 62, 48), (220, 190, 152), (40, 18, 20), (226, 150, 60)), "Archelon": ((38, 58, 78), (74, 108, 124), (218, 212, 184), (24, 38, 54), (214, 164, 84)),
}
# Blocks per 16 model pixels, as in LostWorldClient.
SIZES = {"Cryolophosaurus": 2.1, "Tyrannosaur": 3.0, "Baryonyx": 2.5, "Dilophosaurus": 1.8, "Pachycephalosaurus": 1.9, "Triceratops": 2.8, "Ankylosaurus": 2.6, "Pteranodon": 3.6, "Guanlong": 1.35, "Dakotaraptor": 1.7, "Stegosaurus": 2.6,
         "Kentrosaurus": 1.8, "Iguanodon": 2.4, "Mammoth": 3.0, "Plesiosaur": 2.6, "Brachiosaurus": 4.6, "Diplodocus": 4.2, "Archelon": 3.4,
         "Basilosaurus": 3.0, "Smilodon": 1.9, "CaveLion": 2.0, "WoollyRhino": 2.6, "GiantSloth": 2.9, "Arthropleura": 2.2}
# Skeletons that can be dug up and put together.
BONES = ("Tyrannosaur", "Triceratops", "Stegosaurus", "Brachiosaurus", "Ankylosaurus", "Dakotaraptor", "Pteranodon", "Mammoth", "Plesiosaur", "Mosasaur")
SOFT = ("quill", "moss", "sprout", "fringe", "tuft", "membrane", "mouth", "palate", "throat", "tongue", "crest", "accent", "cap", "stem", "nail", "trunk", "dome", "petal", "vine", "lid", "brow")


def skeleton(name, parts):
    """The bones inside an animal, joint for joint, so that the same model code can pose them."""
    out = []
    # The plates of a stegosaur are bone too.
    soft = [k for k in SOFT if k != "crest"] if name == "Stegosaurus" else SOFT
    for pname, parent, pivot, rot, bs in parts:
        bones = []
        base = pname.rstrip("0123456789")
        solid = [b for b in bs if b["k"] in ("skin", "coat", "foot")]
        if base == "body":
            for b in solid[:len([1 for q in solid if q["s"][2] > 2])]:
                (x, y, z), (w, h, d) = b["p"], b["s"]
                if d < 3 or w < 4:
                    continue
                bones.append(mid(0, y + 1.6, z, max(1.5, w * 0.16), 2.2, d + 0.4, "bone"))
                n = max(1, int(d / 3.4))
                for i in range(n):
                    zz = z + (i + 0.5) * d / n - 0.6
                    bones.append(mid(0, y - 0.1, zz + 0.2, 0.8, 2.6, 0.8, "bone"))
                    bones.append(mid(0, y + 1.7, zz, w * 0.8, 1, 1.2, "bone"))
                    bones += [box(-w * 0.44, y + 1.6, zz, 1, h * 0.66, 1.2, "bone"), box(w * 0.44 - 1, y + 1.6, zz, 1, h * 0.66, 1.2, "bone")]
                    bones += [box(-w * 0.44, y + 1.2 + h * 0.66, zz, w * 0.26, 1, 1.2, "bone"), box(w * 0.18, y + 1.2 + h * 0.66, zz, w * 0.26, 1, 1.2, "bone")]
            bones += [dict(b, k="bone") for b in bs if name == "Stegosaurus" and b["k"] == "crest"]
        elif base in ("head", "jaw"):
            for b in bs:
                if b["k"] == "eye":
                    bones.append({**{q: v for q, v in b.items() if q != "tex"}, "k": "dark"})
                elif b["k"] not in soft and b["k"] != "dark":
                    (x, y, z), (w, h, d) = b["p"], b["s"]
                    f = 0.84 if b["k"] in ("skin", "coat") else 1
                    bones.append(mid(x + w / 2, y + h / 2, z, w * f, h * f, d, b["k"] if b["k"] in ("teeth", "lowteeth", "pegs", "lowpegs", "fang") else "bone"))
        else:
            for b in bs:
                (x, y, z), (w, h, d) = b["p"], b["s"]
                if b["k"] in soft:
                    continue
                if b["k"] not in ("skin", "coat", "foot"):
                    bones.append(dict(b, k="bone"))
                    continue
                axis = max(range(3), key=lambda i: b["s"][i]) if not base.startswith(("neck", "leg")) else 1
                if base == "tail":
                    axis = 2
                f = 0.5 if base in ("neck", "tail") else 0.44
                size = [max(0.8, q * (1 if i == axis else f)) for i, q in enumerate((w, h, d))]
                bones.append(box(x + (w - size[0]) / 2, y + (h - size[1]) / 2, z + (d - size[2]) / 2, *size, "bone"))
                if axis != 0 and base in ("neck", "tail"):
                    # Spines of the vertebrae.
                    if axis == 2:
                        bones.append(mid(0, y + h * 0.2, z + d * 0.3, 0.7, h * 0.36, d * 0.35, "bone"))
                    else:
                        bones.append(box(-0.35, y + h * 0.3, z + d * 0.68, 0.7, h * 0.4, max(0.8, d * 0.24), "bone"))
        out.append((pname, parent, pivot, rot, bones))
    return out


def armour(boxes, origin, offs, size):
    """Barding in the same sheet as the skin: overlapping bands of hide with amberite rims over back and flanks, a plate on the brow."""
    height, width = size
    px = np.zeros((height * RES, width * RES, 4))
    for pname, i, b in boxes:
        base = pname.rstrip("0123456789")
        if base not in ("body", "neck", "head") or b["k"] not in ("skin", "coat") or pname in ("neck3", "neck4", "neck5", "neck6", "neck7"):
            continue
        u, v = offs[pname, i]
        w, h, d = b["s"]
        for face, fx, fy, fw, fh in (("top", u + d, v, w, d), ("right", u, v + d, d, h), ("front", u + d, v + d, w, h), ("left", u + d + w, v + d, d, h)):
            nx, ny = int(round(fw * RES)), int(round(fh * RES))
            if nx == 0 or ny == 0:
                continue
            gy, gx = np.mgrid[0:ny, 0:nx]
            along = (gx + 0.5) / RES if face == "left" else d - (gx + 0.5) / RES if face == "right" else d - (gy + 0.5) / RES if face == "top" else gx * 0.0
            z = along + b["p"][2] if base != "neck" else (gy + 0.5) / RES + b["p"][1]
            t = (gy + 0.5) / ny if face != "top" else gy * 0.0
            band = np.floor(z / 4.2)
            f = z / 4.2 - band
            cover = t < (0.6 if base == "body" else 0.5) + 0.06 * np.sin(z * 1.5)
            if base == "head" and face != "top":
                cover = cover & (t < 0.34)
            r = np.random.default_rng(abs(int(b["p"][2] * 7)) + nx).random((ny, nx))
            hide = np.array((104, 78, 52)) * (0.82 + 0.26 * r)[..., None] * (1.08 - 0.3 * t)[..., None]
            metal = np.array((214, 128, 42)) * (0.8 + 0.3 * r)[..., None] * (1.1 - 0.4 * t)[..., None]
            rgb = np.where(((f < 0.3) | (band % 3 == 0))[..., None], metal, hide)
            rgb[f < 0.08] = (66, 34, 16)
            rgb[(f > 0.3) & (f < 0.38)] = (255, 206, 110)
            rivet = (f > 0.55) & (f < 0.7) & (np.abs((t * 5) % 1 - 0.5) < 0.14)
            rgb[rivet] = (232, 214, 168)
            low = t > (0.5 if base == "body" else 0.4)
            rgb[low & cover] = rgb[low & cover] * 0.72
            X, Y = int(round(fx * RES)), int(round(fy * RES))
            px[Y:Y + ny, X:X + nx] = np.dstack([np.clip(rgb, 0, 255), np.where(cover, 255, 0)])
    return px


def seat(name, parts):
    """Where a rider sits: the top of the back behind the neck. Returns blocks above the ground and forward, then the spot in the body's own pixels and its width."""
    _, _, pivot, rot, bs = parts[0]
    flesh = [b for b in bs if b["k"] in ("skin", "coat", *({"Archelon": ("shell",), "Arthropleura": ("carapace",)}.get(name, ()))) and b["s"][0] >= 3.5 and b["s"][2] >= 3]
    z0, z1 = min(b["p"][2] for b in flesh), max(b["p"][2] + b["s"][2] for b in flesh)
    z = z0 + (z1 - z0) * (0.36 if name != "Mammoth" else 0.3)
    here = [b for b in flesh if b["p"][2] - 1 <= z + 3 and b["p"][2] + b["s"][2] + 1 >= z - 3]
    top = min(b["p"][1] for b in here)
    wide = max(b["s"][0] for b in here if b["p"][1] < top + 5)
    if name in ("Stegosaurus", "Kentrosaurus"):
        top -= 0.5
    y = pivot[1] + top * math.cos(rot[0]) - z * math.sin(rot[0])
    ahead = -(pivot[2] + top * math.sin(rot[0]) + z * math.cos(rot[0]))
    s = SIZES[name] / 16
    return (24 - y) * s, ahead * s, top, z, wide


def seats(done):
    rows = []
    for name in SIZES:
        up, ahead, y, z, wide = seat(name, done[name])
        rows.append(f'\t\tMap.entry("{file_name(name)}", new Seat({up:.2f}, {ahead:.2f}, {y:.2f}F, {z:.2f}F, {wide:.1f}F, {SIZES[name]}F))')
    with open(f"{ROOT}/src/main/java/com/lostworld/entity/Seat.java", "w", newline="\n") as out:
        out.write("""package com.lostworld.entity;

import java.util.Map;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

/**
 * The place for a saddle on each animal: blocks above the ground and ahead of the middle, then the same spot in pixels of the
 * model's body with the width of the back. Generated by tools/dinosaurs.py from the models; edit the script, not this file.
 */
public record Seat(double up, double ahead, float y, float z, float width, float size) {
	private static final Map<String, Seat> ALL = Map.ofEntries(
""" + ",\n".join(rows) + """);

	/** Null for animals that nobody can saddle. */
	public static Seat of(EntityType<?> type) {
		return ALL.get(BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath());
	}
}
""")


# Long swimmers: blocks per 16 pixels (as in LostWorldClient), then the groups of parts that make one box each.
HULLS = {
    "Helicoprion": (2.4, ("body", "head|jaw", "tail[1-2]", "tail[3-4]")),
    "Basilosaurus": (3.0, ("body", "neck1|head|jaw", "tail[1-2]", "tail[3-5]", "fin_fr1", "fin_fl1")),
    "Plesiosaur": (2.6, ("body", "neck[1-3]", "neck[4-7]|head|jaw", "tail.", "fin_fr1", "fin_fl1", "fin_br1", "fin_bl1")),
    "Ichthyosaur": (1.2, ("body", "head|jaw", "tail.")),
    "Mosasaur": (4.2, ("body", "neck1|head|jaw", "tail[1-3]", "tail[4-7]", "fin_fr1", "fin_fl1", "fin_br1", "fin_bl1")),
    "Dunkleosteus": (2.6, ("body", "head|jaw", "tail[1-2]", "tail[3-4]")),
    "Arthropleura": (2.2, ("body|head", "tail[1-3]", "tail[4-6]", "tail[7-9]")),
    "Archelon": (3.4, ("body", "neck1|head|jaw", "fin_fr1", "fin_fl1", "fin_br1", "fin_bl1")),
    "GiantSquid": (4.0, ("body", "head", "vane_.", "root[1-8]_[12]", "root[1-8]_[345]", "root(9|10)_[345]")),
}


def hulls(done):
    import re
    rows = []
    for name, (size, groups) in HULLS.items():
        mats, corners = {None: np.eye(4)}, {}
        for pname, parent, pivot, rot, bs in done[name]:
            (cx, cy, cz), (sx, sy, sz) = np.cos(rot), np.sin(rot)
            m = np.eye(4)
            m[:3, :3] = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
            m[:3, 3] = pivot if parent else (0, 0, 0)
            mats[pname] = m = mats[parent] @ m
            corners[pname] = [(m @ np.array([b["p"][0] + i * b["s"][0], b["p"][1] + j * b["s"][1], b["p"][2] + k * b["s"][2], 1]))[:3]
                              for b in bs if min(b["s"][0], b["s"][2]) > 1 or len(bs) == 1 for i in (0, 1) for j in (0, 1) for k in (0, 1)]
        cells = []
        for group in groups:
            p = np.array([c for pname, cs in corners.items() if re.fullmatch(group, pname) for c in cs]) * size / 16
            blocks = p.reshape(-1, 8, 3)
            lo, hi = p.min(0), p.max(0)
            # A long group is cut across, so that each piece is only as thick as the body is there.
            n = max(1, min(4, round((hi[2] - lo[2]) / (1.3 * max(hi[0] - lo[0], hi[1] - lo[1])))))
            for k in range(n):
                z0, z1 = lo[2] + (hi[2] - lo[2]) * k / n, lo[2] + (hi[2] - lo[2]) * (k + 1) / n
                here = np.array([(b.min(0), b.max(0)) for b in blocks if b[:, 2].min() < z1 - 0.12 and b[:, 2].max() > z0 + 0.12])
                a, e = here[:, 0].min(0), here[:, 1].max(0)
                a[2], e[2] = max(z0, a[2]), min(z1, e[2])
                cells.append(f"new AABB({a[0]:.2f}, {-e[1]:.2f}, {-e[2]:.2f}, {e[0]:.2f}, {-a[1]:.2f}, {-a[2]:.2f})")
        up = 1.501 * size - done[name][0][2][1] * size / 16
        rows.append(f'\t\tMap.entry("{file_name(name)}", new Shape({up:.2f}, List.of(\n\t\t\t' + ",\n\t\t\t".join(cells) + ")))")
    with open(f"{ROOT}/src/main/java/com/lostworld/entity/HullShapes.java", "w", newline="\n") as out:
        out.write("""package com.lostworld.entity;

import java.util.List;
import java.util.Map;

import net.minecraft.world.phys.AABB;

/**
 * The bodies of the long swimmers as a few boxes, in blocks: x across, y up and z ahead of the joint the body turns about, which lies
 * the given height above the feet. Generated by tools/dinosaurs.py from the models; edit the script, not this file.
 */
final class HullShapes {
	record Shape(double up, List<AABB> boxes) {
	}

	static final Map<String, Shape> ALL = Map.ofEntries(
""" + ",\n".join(rows) + """);

	private HullShapes() {
	}
}
""")


def file_name(name):
    return {"MossMatriarch": "moss_matriarch", "GiantSquid": "giant_squid", "CaveLion": "cave_lion", "WoollyRhino": "woolly_rhino", "GiantSloth": "giant_sloth"}.get(name, name.lower())


INSIDE = ("mouth", "palate", "throat", "tongue", "pegs", "lowpegs", "fang")


def sheet_size(b):
    """How much of the sheet a box takes; more than its size where it is drawn finer."""
    return b.get("tex", b["s"])


def layout(name, boxes):
    """Packs the boxes into the smallest sheet: texture offsets, width, height."""
    foot = lambda b: (math.ceil(2 * (sheet_size(b)[0] + sheet_size(b)[2])), math.ceil(sheet_size(b)[1] + sheet_size(b)[2]))
    order = sorted(boxes, key=lambda e: (-foot(e[2])[1], -foot(e[2])[0]))
    for width, height in ((128, 128), (256, 128), (256, 256), (512, 256), (512, 512), (1024, 512)):
        offs, x, y, shelf = {}, 0, 0, 0
        for pname, i, b in order:
            fw, fh = foot(b)
            if x + fw > width:
                x, y, shelf = 0, y + shelf, 0
            if y + fh > height:
                break
            offs[pname, i] = (x, y)
            x, shelf = x + fw, max(shelf, fh)
        else:
            return offs, width, height
    raise ValueError(f"{name} does not fit into a sheet")


def write(name, sp, parts=None, java=None):
    """java: another name for a second layer built from the same species (its skeleton)."""
    parts = parts or build(name)
    origin = {None: np.zeros(3)}
    boxes = []
    for pname, parent, pivot, rot, bs in parts:
        origin[pname] = origin[parent] + np.array(pivot, float)
        boxes += [(pname, i, b) for i, b in enumerate(bs)]
    offs, width, height = layout(name, boxes)
    def paint(sp):
        px = np.zeros((height * RES, width * RES, 4))
        gl = np.zeros_like(px)
        seed = sum(ord(ch) * 7 ** i for i, ch in enumerate(name)) % 100000
        for pname, i, b in boxes:
            u, v = offs[pname, i]
            (w, h, d), p = sheet_size(b), np.array(b["p"]) + origin[pname]
            lo, hi = b["r"][0] + origin[pname][1], b["r"][1] + origin[pname][1]
            for face, fx, fy, fw, fh in (("top", u + d, v, w, d), ("bottom", u + d + w, v, w, d), ("right", u, v + d, d, h),
                                         ("front", u + d, v + d, w, h), ("left", u + d + w, v + d, d, h), ("back", u + 2 * d + w, v + d, w, h)):
                nx, ny = int(round(fw * RES)), int(round(fh * RES))
                if nx == 0 or ny == 0:
                    continue
                gy, gx = np.mgrid[0:ny, 0:nx]
                a, e = (gx + 0.5) / RES, (gy + 0.5) / RES
                z0 = np.zeros_like(a)
                pos = {"top": (a, z0, d - e), "bottom": (a, z0 + h, d - e), "right": (z0, e, d - a), "front": (a, e, z0), "left": (z0 + w, e, a), "back": (w - a, e, z0 + d)}[face]
                pos = np.stack(pos, -1) + p
                t = np.clip((pos[..., 1] - lo) / max(0.5, hi - lo), 0, 1)
                rgb, alpha, glow, grgb = shade(sp, b["k"], "back" if face == "bottom" and b.get("limb") else face, pos, t, gx, gy, nx, ny, seed, name)
                if "taper" in b:
                    # The trailing edge of a wing is cut out of the sheet as a smooth curve.
                    (c0, c1), deep = b["taper"]
                    if face in ("top", "bottom"):
                        f = (gx + 0.5) / nx
                        chord = (c0 + (c1 - c0) * f - 1.3 * np.sin(np.pi * f)) / deep
                        alpha = np.where(1 - (gy + 0.5) / ny > chord, 0, alpha)
                    else:
                        alpha = alpha * 0
                X, Y = int(round(fx * RES)), int(round(fy * RES))
                px[Y:Y + ny, X:X + nx] = np.dstack([np.clip(rgb, 0, 255), alpha])
                gl[Y:Y + ny, X:X + nx] = np.dstack([grgb * (glow / 255)[..., None], glow])
        return px, gl

    px, gl = paint(sp)
    low = file_name(name) + ("_bones" if java else "")
    os.makedirs(TEX, exist_ok=True)
    Image.fromarray(px.astype(np.uint8)).save(f"{TEX}/{low}.png")
    if gl[..., 3].any():
        Image.fromarray(gl.astype(np.uint8)).save(f"{TEX}/{low}_glow.png")
    if not java and name in ("Troodon", "Dakotaraptor", "Guanlong", "Dilophosaurus", "Tyrannosaur", "Baryonyx"):
        # What is left of the head in the dark.
        shine = np.zeros_like(px)
        for pname, i, b in boxes:
            if b["k"] == "eye":
                u, v = offs[pname, i]
                (w, h, d) = sheet_size(b)
                y0, y1, x0, x1 = (int(round(q * RES)) for q in (v, v + h + d, u, u + 2 * (w + d)))
                bright = px[y0:y1, x0:x1, :3].sum(-1) > 260
                shine[y0:y1, x0:x1][bright] = (214, 255, 150, 255)
        Image.fromarray(shine.astype(np.uint8)).save(f"{TEX}/{low}_eyes.png")
    if not java and name in ALPHAS:
        back, side, belly, mark, accent = ALPHAS[name]
        Image.fromarray(paint((sp[0], back, side, belly, mark, accent, sp[6]))[0].astype(np.uint8)).save(f"{TEX}/{low}_alpha.png")
    if not java and name in SIZES:
        Image.fromarray(armour(boxes, origin, offs, (height, width)).astype(np.uint8)).save(f"{TEX}/{low}_armor.png")
    name = java or name

    f = lambda q: f"{round(float(q), 3)}F"
    def cube(b):
        if "tex" not in b:
            return ", ".join(f(q) for q in (*b["p"], *b["s"]))
        # Laid out larger than it is and drawn in to its size, so that it has more texels.
        grow = [(q - r) / 2 for q, r in zip(b["s"], b["tex"])]
        return ", ".join(f(q) for q in (*(p + g for p, g in zip(b["p"], grow)), *b["tex"]))+ f", new CubeDeformation({', '.join(f(g) for g in grow)})"
    methods, calls = [], []
    def method(pname, parent, pivot, rot, bs, chosen):
        cubes = "".join(f"\n\t\t\t.texOffs({offs[pname, i][0]}, {offs[pname, i][1]}).addBox({cube(b)})" for i, b in enumerate(bs) if (b["k"] in INSIDE) == chosen)
        own = pname + "_mouth" if chosen else pname
        calls.append(f"\t\tPartDefinition {own} = {own}({parent or 'root'});")
        methods.append(f"\tprivate static PartDefinition {own}(PartDefinition parent) {{\n\t\treturn parent.addOrReplaceChild(\"{own}\", CubeListBuilder.create(){cubes},\n"
                       f"\t\t\tPartPose.offsetAndRotation({', '.join(f(q) for q in (*pivot, *rot))}));\n\t}}\n")

    for pname, parent, pivot, rot, bs in parts:
        method(pname, parent, pivot, rot, bs, False)
        # Teeth and flesh are a part of their own, which the game leaves out far away.
        if pname in ("head", "jaw") and any(b["k"] in INSIDE for b in bs):
            method(pname, pname, (0, 0, 0), (0, 0, 0), bs, True)
    nl = "\n"
    os.makedirs(JAVA, exist_ok=True)
    with open(f"{JAVA}/{name}Layer.java", "w", newline="\n") as out:
        out.write(f"""package com.lostworld.client.model;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Generated by tools/dinosaurs.py together with its texture. Edit the script, not this file. */
public final class {name}Layer {{
	private {name}Layer() {{
	}}

	public static LayerDefinition create() {{
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
{nl.join(calls)}
		return LayerDefinition.create(mesh, {width}, {height});
	}}

{nl.join(methods)}}}
""")
    print(f"{name}: {len(parts)} parts, {len(boxes)} boxes, sheet {width}x{height}")
    return parts


def preview(all_parts, path):
    """Side and three-quarter views drawn without the game."""
    tiles = []
    for name, parts in all_parts.items():
        mats = {None: np.eye(4)}
        quads = []
        for pname, parent, pivot, rot, bs in parts:
            cx, sx, cy, sy = math.cos(rot[0]), math.sin(rot[0]), math.cos(rot[1]), math.sin(rot[1])
            rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
            ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
            m = np.eye(4)
            m[:3, :3] = ry @ rx
            m[:3, 3] = pivot
            mats[pname] = mats[parent] @ m
            for b in bs:
                quads.append((mats[pname], b))
        sp = SPECIES[name]
        for yaw in (math.pi / 2, 0.75):
            img = np.zeros((300, 420, 3)) + 40
            depth = np.full((300, 420), 1e9)
            pts, cols = [], []
            for m, b in quads:
                (w, h, d), p = b["s"], np.array(b["p"])
                n = [max(2, int(q * 2.2) + 1) for q in (w, h, d)]
                g = [np.linspace(0, q, c) for q, c in zip((w, h, d), n)]
                for ax in range(3):
                    for end in (0, 1):
                        o = [i for i in range(3) if i != ax]
                        A, B = np.meshgrid(g[o[0]], g[o[1]])
                        q = np.zeros((A.size, 3))
                        q[:, o[0]], q[:, o[1]], q[:, ax] = A.ravel(), B.ravel(), (w, h, d)[ax] * end
                        q = (q + p) @ m[:3, :3].T + m[:3, 3]
                        col = {"teeth": (240, 235, 210), "lowteeth": (240, 235, 210), "eye": (255, 200, 60), "horn": (190, 170, 130), "bone": (206, 194, 168), "claw": (60, 50, 44),
                               "moss": (84, 122, 44), "cap": (60, 160, 140), "petal": (150, 44, 82), "bark": (84, 64, 46), "mouth": (126, 44, 46)}.get(b["k"], sp[2] if b["k"] in ("skin", "foot") else sp[5])
                        pts.append(q)
                        cols.append(np.tile(np.array(col, float) * (1.1 if ax == 1 and end == 0 else 0.6 if ax == 1 else 0.88 if ax == 0 else 0.76), (len(q), 1)))
            P, C = np.vstack(pts), np.vstack(cols)
            X = P[:, 0] * math.cos(yaw) + P[:, 2] * math.sin(yaw)
            Z = -P[:, 0] * math.sin(yaw) + P[:, 2] * math.cos(yaw)
            Y = P[:, 1] + (0.25 * Z if yaw < 1 else 0)
            s = min(400 / np.ptp(X), 280 / np.ptp(Y), 3)
            ix = ((X - X.mean() * 0 - (X.max() + X.min()) / 2) * s + 210).astype(int).clip(0, 419)
            iy = ((Y - (Y.max() + Y.min()) / 2) * s + 150).astype(int).clip(0, 299)
            order = np.argsort(-Z)
            img[iy[order], ix[order]] = C[order]
            tiles.append(img)
    rows = [np.hstack(tiles[i:i + 4] + [np.zeros((300, 420, 3))] * (4 - len(tiles[i:i + 4]))) for i in range(0, len(tiles), 4)]
    Image.fromarray(np.vstack(rows).clip(0, 255).astype(np.uint8)).save(path)


def flesh(name):
    return write(name, SPECIES[name])


def bones(name):
    return write(name, SPECIES[name], skeleton(name, build(name)), f"{name}Bones")


def everything():
    from concurrent.futures import ProcessPoolExecutor
    with ProcessPoolExecutor() as pool:
        done = dict(zip(SPECIES, pool.map(flesh, SPECIES)))
        list(pool.map(bones, BONES))
    seats(done)
    hulls(done)
    return done


if __name__ == "__main__":
    import sys
    done = everything()
    if len(sys.argv) > 1:
        preview(done, sys.argv[1])
