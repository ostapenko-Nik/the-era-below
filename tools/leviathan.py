"""The Leviathan: its mesh and its skin. The hull follows the numbers in LeviathanShape.java, which one also stands on; everything else grows on it here.

The body is made of grids of four-cornered patches. Each patch gets its own piece of the sheet, 16 texels to a block, and is painted from where it lies on the
animal, so that nothing stretches and no seam shows. Only the left half is kept, the right one is its mirror. Writes meshes/leviathan.json and the sheets."""
import json
import math
import os
import re
import numpy as np
from generate_assets import ASSETS, ROOT, rng, save

PER = 16
WIDE = 1024
SHAPE = open(f"{ROOT}/src/main/java/com/lostworld/entity/LeviathanShape.java", encoding="utf-8").read()
KEYS = [[float(v) for v in row.split(",")] for row in re.findall(r"\{(-?\d[^{}]*)\}", SHAPE[SHAPE.index("KEYS = {"):SHAPE.index("How boxy")])]
SNOUT, TAIL, ROUND, BOXY = (float(re.search(rf"double {n} = (-?[\d.]+)", SHAPE).group(1)) for n in ("SNOUT", "TAIL", "ROUND", "BOXY"))
HINGE = 19.0
EYE, GAZE = np.array((10.3, 1.0, 23.0)), np.array((0.8, 0.0, 0.6))
EYE_SIZE = 1.75
FLIPPER = np.array((9.4, -5.6, 13.0))
# What moves a corner: the jaw, a flipper or the lid, by its weight.
BODY, JAW, FIN, LID = range(4)

SLATE = [(13, 22, 32), (21, 35, 48), (31, 50, 66), (43, 68, 85), (59, 90, 106), (82, 118, 131), (116, 152, 160)]
PALE = [(64, 66, 70), (98, 98, 98), (134, 131, 124), (168, 163, 150), (198, 192, 175), (222, 217, 200), (240, 237, 224)]
MOSS = [(20, 42, 34), (30, 62, 44), (46, 86, 52), (70, 112, 60), (102, 142, 74)]
FLESH = [(38, 10, 20), (70, 20, 32), (108, 36, 46), (146, 58, 64), (184, 88, 88), (214, 124, 116)]
HORN = [(58, 46, 40), (98, 82, 66), (142, 122, 94), (184, 164, 126), (218, 202, 164), (240, 228, 196)]
AMBER = [(70, 28, 12), (136, 62, 16), (206, 112, 26), (244, 166, 46), (255, 214, 104), (255, 244, 190)]


# ---- shape -------------------------------------------------------------------------------------------------------------

def key(z, what):
    i = 0
    while i < len(KEYS) - 2 and z > KEYS[i + 1][0]:
        i += 1
    a, b, c, d = KEYS[max(0, i - 1)][what], KEYS[i][what], KEYS[i + 1][what], KEYS[min(len(KEYS) - 1, i + 2)][what]
    t = min(1, max(0, (z - KEYS[i][0]) / (KEYS[i + 1][0] - KEYS[i][0])))
    v = 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3)
    return v if what == 1 else max(0.2, v) * (1 if z <= ROUND else max(0, 1 - ((z - ROUND) / (SNOUT - ROUND)) ** 2.3) ** (1 / 2.3))


def skin(z, angle, upper):
    c, s = math.cos(angle), math.sin(angle)
    return np.array((max(0, c) ** (2 / BOXY) * key(z, 2 if upper else 3), key(z, 1) + max(0, s) ** (2 / BOXY) * (key(z, 4) if upper else -key(z, 5)), z))


def even(z, upper, n):
    """Points from the line of the flank to the middle, the same way apart."""
    fine = np.array([skin(z, math.pi / 2 * i / 200, upper) for i in range(201)])
    way = np.concatenate(([0], np.cumsum(np.linalg.norm(np.diff(fine, axis=0), axis=1))))
    return np.array([[np.interp(way[-1] * k / n, way, fine[:, q]) for q in range(3)] for k in range(n + 1)])


def on(z, share, upper=True):
    """A place on the skin and the way out of it. share 0 is the flank line, 1 the ridge or the keel."""
    p = even(z, upper, 40)[int(round(share * 40))]
    k = int(round(share * 40))
    line = even(z, upper, 40)
    along = even(z + 0.4, upper, 40)[k] - p
    n = np.cross(line[min(40, k + 1)] - line[max(0, k - 1)], along)
    n /= np.linalg.norm(n)
    return p, n if n @ (p - (0, key(z, 1), z)) > 0 else -n


def jaw(z):
    t = min(1, max(0, (z - HINGE) / 5))
    return t * t * (3 - 2 * t)


# ---- patches -----------------------------------------------------------------------------------------------------------

class Mesh:
    def __init__(self):
        self.parts = []

    def grid(self, points, paint, bone=BODY, weight=None, smooth=False, across=None, tall=None, out=None, info=None):
        """points: rows by columns of places. across, tall: texels of the columns and rows where the places do not tell."""
        p = np.array(points, float)
        rows, cols = p.shape[0] - 1, p.shape[1] - 1
        w = np.zeros(p.shape[:2]) if weight is None else np.array(weight, float)
        self.parts.append({"p": p, "paint": paint, "bone": bone, "w": w, "smooth": smooth, "out": out, "info": info,
                           "across": [across or max(1, round(PER * np.linalg.norm(p[:, k + 1] - p[:, k], axis=1).mean())) for k in range(cols)],
                           "tall": [tall or max(1, round(PER * np.linalg.norm(p[r + 1] - p[r], axis=1).mean())) for r in range(rows)]})

    def ball(self, at, radii, paint, n=4, m=6, turn=None, bone=BODY, weight=0.0, low=-math.pi / 2, info=None):
        """An egg, or its upper part from the angle low on."""
        r = np.eye(3) if turn is None else turn
        pts = [[np.array(at) + r @ (np.array((math.cos(e) * math.cos(a), math.sin(e), math.cos(e) * math.sin(a))) * radii) for a in np.linspace(0, 2 * math.pi, m + 1)] for e in np.linspace(low, math.pi / 2, n + 1)]
        self.grid(pts, paint, bone, np.full((n + 1, m + 1), weight), out=np.array(at, float), info=info)


def frame(n, ahead=(0, 0, 1)):
    """Turns y to the way n."""
    x = np.cross(n, ahead)
    x /= np.linalg.norm(x)
    return np.stack((x, n, np.cross(x, n)), axis=1)


def limb(mesh, line, paint, bone, weigh):
    """A flat limb. line: (front edge, back edge, thickness, up) from root to tip."""
    rows, weight = [], []
    for k, (front, back, thick, up) in enumerate(line):
        front, back, up = (np.array(v, float) for v in (front, back, up))
        ring = [front, front * 0.7 + back * 0.3 + up * thick * 0.5, front * 0.25 + back * 0.75 + up * thick * 0.3, back, front * 0.25 + back * 0.75 - up * thick * 0.3, front * 0.7 + back * 0.3 - up * thick * 0.5, front]
        rows.append(ring)
        weight.append([weigh(k / (len(line) - 1))] * 7)
    mesh.grid(rows, paint, bone, weight)


def build():
    mesh = Mesh()
    rings = list(np.linspace(TAIL, HINGE, 31)) + list(np.linspace(HINGE, ROUND, 14))[1:] + [ROUND + (SNOUT - ROUND) * math.sin(a) for a in (0.3, 0.6, 0.88, 1.12, 1.32, 1.47, 1.565)]
    for upper in (True, False):
        mesh.grid([even(z, upper, 8) for z in rings], hide, JAW, [[0 if upper else jaw(z)] * 9 for z in rings], out="axis", info=upper)
    mouth = [z for z in rings if z >= HINGE]
    shares = (1, 0.93, 0.8, 0.55, 0.28, 0)
    arch = lambda z: min(2.6, 0.5 * key(z, 4))
    sink = lambda z: min(3.0, 0.55 * key(z, 5))

    def palate(z, s):
        return key(z, 1) + arch(z) * (1 - s ** 2.5)

    def floor(z, s):
        hump = max(0, 1 - (s / 0.62) ** 2) * min(1, max(0, (43 - z) / 8)) * 2.1
        return key(z, 1) - sink(z) * (1 - s ** 4) + hump
    mesh.grid([[(s * key(z, 2), palate(z, s), z) for s in shares] for z in mouth], maw, info="palate")
    mesh.grid([[(s * key(z, 3), floor(z, s), z) for s in shares] for z in mouth], maw, JAW, [[jaw(z)] * 6 for z in mouth], info="floor")
    mesh.grid([[(s * key(HINGE, 2), y(HINGE, s), HINGE) for s in shares] for y in (palate, floor)], maw, info="throat")
    # The skin of the cheek, between both lips.
    cheek = [z for z in mouth if z < 29]
    mesh.grid([[(key(z, 2), key(z, 1), z), (min(key(z, 2), key(z, 3)) - 0.9 * jaw(z), key(z, 1), z), (key(z, 3), key(z, 1), z)] for z in cheek], maw, JAW, [[0, 0.5 * jaw(z), jaw(z)] for z in cheek], across=20, out=(0, 0, 20), info="cheek")
    # Plates of horn along the rim of the palate.
    comb = [z for z in mouth if z > HINGE + 1]
    hang = lambda z: min(3.6, 0.62 * key(z, 5), 0.5 + (z - HINGE) * 0.5)
    mesh.grid([[(0.9 * key(z, 2), palate(z, 0.9), z), (0.84 * key(z, 2), key(z, 1) - hang(z), z)] for z in comb], baleen, out=(0, 0, 25))

    # The eye under its brow, with a lid.
    side = np.array((-GAZE[2], 0, GAZE[0]))
    look = lambda e, a: GAZE * math.cos(e) * math.cos(a) + side * math.cos(e) * math.sin(a) + np.array((0, math.sin(e), 0))
    mesh.grid([[EYE + EYE_SIZE * look(e, a) for a in np.linspace(-1.7, 1.7, 9)] for e in np.linspace(-1.45, 1.45, 9)], eye, smooth=True, out=EYE)
    tilted = lambda e, a, r: EYE + r * (side * math.sin(a) + math.cos(a) * (GAZE * math.cos(e) + np.array((0, math.sin(e), 0))))
    mesh.grid([[tilted(e, a, EYE_SIZE * 1.1) for a in np.linspace(-1.57, 1.57, 9)] for e in np.linspace(0, 2.2, 6)], lid, LID, np.ones((6, 9)), out=EYE)
    mesh.grid([[tilted(e, a, EYE_SIZE * 1.12) for a in np.linspace(-1.57, 1.57, 9)] for e in np.linspace(-2.2, -0.62, 5)], lid, out=EYE)
    mesh.ball(EYE + (-0.7, 2.25, 0.1), (2.2, 0.95, 3.6), hide, 6, 8, info="bump")
    mesh.ball(EYE + (-1.2, -1.95, -0.2), (1.9, 0.8, 2.9), hide, 6, 8, info="bump")

    # Nostrils behind a low wall, knobs on the snout and along the jaw, barnacles.
    p, n = on(28, 1)
    mesh.ball(p + (0.85, -0.05, 0), (0.75, 0.6, 1.9), hide, 4, 6, info="nostril")
    for z, share, size in ((32, 0.62, 0.75), (35.5, 0.6, 0.7), (39, 0.58, 0.65), (42, 0.55, 0.55), (34, 0.86, 0.6), (38, 0.87, 0.62), (41.5, 0.88, 0.55), (44.2, 0.8, 0.5), (29.5, 0.3, 0.7), (33.5, 0.28, 0.65), (37.4, 0.28, 0.6), (41, 0.27, 0.55), (44.3, 0.32, 0.45)):
        p, n = on(z, share)
        mesh.ball(p - n * 0.15, (size, size * 0.75, size), hide, 3, 6, frame(n), low=0, info="bump")
    for z, share, size in ((27, 0.1, 0.6), (30.5, 0.11, 0.7), (34, 0.1, 0.65), (37.5, 0.11, 0.65), (40.8, 0.11, 0.6), (43.6, 0.14, 0.5), (45.4, 0.2, 0.45)):
        p, n = on(z, share, False)
        mesh.ball(p - n * 0.15, (size, size * 0.75, size), hide, 3, 6, frame(n), JAW, jaw(z), low=0, info="chin")
    r = rng("levbarnacles")
    for z, share, upper in ((40, 0.33, False), (43, 0.4, False), (24, 0.45, True), (14, 0.2, True), (4, 0.16, False), (-9, 0.25, True), (-20, 0.1, True), (30, 0.45, True)):
        for _ in range(6):
            at, s = z + r.normal() * 0.9, min(0.95, max(0.03, share + r.normal() * 0.05))
            p, n = on(at, s, upper)
            size, t = 0.26 + 0.3 * r.random(), frame(n)
            pts = [[p + t @ np.array((q * size * math.cos(a), y * size, q * size * math.sin(a))) for a in np.linspace(0, 2 * math.pi, 7)] for q, y in ((1.15, -0.3), (0.72, 0.95), (0.42, 0.9), (0.02, 0.35))]
            mesh.grid(pts, shell, JAW, np.full((4, 7), 0 if upper else jaw(at)), out=p - n)

    # A ridge of horn towards the tail.
    for k, z in enumerate((-23, -27, -31, -34.6, -37.8, -40.6, -43)):
        size, base = 1.9 - 0.17 * k, key(z, 1) + key(z, 4)
        mesh.grid([[(0.34 * size * q * (1 - h * 0.85), base - 0.4 + h * size * 1.25, z + size * (0.95 * (1 - h) * (1 if f else -1) - 0.75 * h)) for q, f in ((0, 1), (1, 1), (1, 0), (0, 0))] for h in (0, 0.5, 1)], ridge, out=(0, base, z), info=(base, size))

    # Flippers with a knobbed front edge, flukes with a notch.
    away, back, up = np.array((0.80, -0.36, -0.48)), np.array((-0.42, 0.05, -0.9)), np.array((0.38, 0.92, -0.05))
    line = []
    for k in range(13):
        t = k / 12
        wide = 6.4 * (1 - 0.78 * t ** 1.5) * (1 if t < 1 else 0.35)
        front = FLIPPER + away * 20 * t - back * (wide * 0.45 + (0.42 if k % 2 and t < 0.95 else 0)) + back * 3.2 * t * t
        line.append((front, FLIPPER + away * 20 * t + back * (wide * 0.55 + 3.2 * t * t), 2.0 * (1 - 0.82 * t), up))
    limb(mesh, line, fin, FIN, lambda t: t)
    line = []
    for t in (0, 0.12, 0.25, 0.38, 0.5, 0.63, 0.75, 0.86, 0.94, 1):
        line.append(((12.5 * t, 0.35 + 0.5 * t, -42.6 - 9.4 * t ** 1.35), (12.5 * t, 0.35 + 0.5 * t, -48.4 - 5.4 * math.sin(min(1, t * 1.25) * math.pi / 2) ** 0.8 + (1.7 if t == 1 else 0.5 if t > 0.9 else 0)), 1.6 * (1 - 0.85 * t), (0, 1, 0)))
    limb(mesh, line, fluke, BODY, lambda t: 0)
    return mesh


# ---- paint -------------------------------------------------------------------------------------------------------------

def grain(name, p, cell):
    """Smooth noise in space, 0..1."""
    g = rng(name).random((32, 32, 32))
    q = p / np.array(cell, float)
    i = np.floor(q).astype(int)
    f = q - i
    f = f * f * (3 - 2 * f)
    out = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                out = out + g[(i[..., 0] + a) % 32, (i[..., 1] + b) % 32, (i[..., 2] + c) % 32] * np.abs(1 - a - f[..., 0]) * np.abs(1 - b - f[..., 1]) * np.abs(1 - c - f[..., 2])
    return out


def pick(ramp, v):
    return np.array(ramp, float)[np.clip(np.asarray(v), 0, len(ramp) - 1).astype(int)]


def speck(p, name="levspeck"):
    i = np.floor(p * PER).astype(int)
    return rng(name).random((61, 67, 71))[i[..., 0] % 61, i[..., 1] % 67, i[..., 2] % 71]


SCARS = [((7, 4, 35), (6.5, 6, 31)), ((7, 3.4, 34), (7, 5, 30.6)), ((7, 2.8, 33), (7, 4, 30.2)), ((11, 1.5, 6), (10.5, 4, 2.5)), ((11, 0.8, 5), (10.8, 3, 1.8)), ((8, 2.6, -15), (8, 0.4, -18))]


def hide(p, kind, *_):
    """Slate above with moss on the ridge, a ragged border, a pale grooved throat and belly."""
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    flat = np.array([[key(v, k) for k in range(1, 6)] for v in np.linspace(TAIL, SNOUT, 400)])
    line, wide, low, tall, deep = (np.interp(z, np.linspace(TAIL, SNOUT, 400), flat[:, k]) for k in range(5))
    big, mid, small = grain("levbig", p, 7), grain("levmid", p, 2.2), grain("levsmall", p, 0.55)
    dot = speck(p)
    up = np.where(y > line, (y - line) / np.maximum(tall, 0.1), (y - line) / np.maximum(deep, 0.1))
    v = 2.3 + 2.0 * (mid - 0.5) + 2.2 * (big - 0.5) + 1.3 * (small - 0.5) + 0.5 * (dot - 0.5) + 0.5 * up
    # Long wrinkles along the flank.
    fold = np.abs(((y * 0.62 + 2.6 * big + 0.5 * mid) % 1.5) - 0.75)
    v = np.where((fold < 0.05) & (mid > 0.36), v - 1.2, v)
    color = pick(SLATE, v)
    spots = grain("levspots", p, 1.1)
    color = np.where(((spots > 0.77) & (up < 0.75) & (up > -0.4))[..., None], pick(SLATE, v + 1.8), color)
    # The belly.
    border = -0.3 + 0.34 * (big - 0.5) + 0.3 * (mid - 0.5) + 0.16 * (small - 0.5) + 0.02 * (dot - 0.5) + np.clip((z - 20) / 50, 0, 0.2) - np.clip((-14 - z) / 60, 0, 0.3)
    pale = 4.3 + 1.6 * (mid - 0.5) + 1.2 * (big - 0.5) + 1.0 * (small - 0.5) - 0.7 * np.clip(-up, 0, 1)
    belly = up < border
    color = np.where(belly[..., None], pick(PALE, pale), color)
    color = np.where((np.abs(up - border) < 0.05)[..., None] & belly[..., None], pick(PALE, pale - 2), color)
    # Grooves from the chin to behind the flippers: the same number of them all the way.
    turn = np.arctan2(np.clip(line - y, 0, None) / np.maximum(deep, 0.1), np.clip(x, 0, None) / np.maximum(low, 0.1)) / (math.pi / 2)
    groove = (turn * 15 + 0.25 * (mid - 0.5)) % 1
    wall = np.maximum(low, deep) * 1.55 / 15
    throat = (turn > 0.2) & (z < 45.2) & (z > -7 + 9 * np.abs(turn - 0.6) + 2 * mid)
    color = np.where((throat & (groove * wall < 0.16))[..., None], np.where(belly[..., None], pick(PALE, pale - 3.4), pick(SLATE, v - 2)), color)
    color = np.where((throat & (groove * wall > wall - 0.1))[..., None], np.where(belly[..., None], pick(PALE, pale + 1), pick(SLATE, v + 1)), color)
    # Moss where the back stands out of the water.
    moss = (y > 5.1 + 1.6 * (mid - 0.5) + 0.8 * (dot - 0.5)) & (z > -27) & (z < 35 + 3 * mid) & (big + 0.4 * small > 0.52)
    color = np.where(moss[..., None], pick(MOSS, 1.9 + 3 * (small - 0.5) + 2 * (mid - 0.5) + 0.9 * (dot - 0.5)), color)
    for a, b in SCARS:
        a, b = np.array(a, float), np.array(b, float)
        t = np.clip(((p - a) @ (b - a)) / ((b - a) @ (b - a)), 0, 1)
        d = np.linalg.norm(p - a - t[..., None] * (b - a), axis=-1)
        # The line of a claw lies beside the skin; only its shadow on the skin counts.
        d = np.where((d < 2.2) & (t > 0) & (t < 1), np.abs(np.cross(p - a, b - a)[..., 0]) / np.linalg.norm(b - a), 9)
        color = np.where((d < 0.11 * np.sqrt(np.clip(t * (1 - t) * 4, 0, 1)) + 0.02 * (dot - 0.5))[..., None], pick(SLATE, 6), color)
    # Dark lips, a shadow around the eye.
    lip = (z > HINGE - 1.5) & (np.abs(y - line) < 0.24) if kind in (True, False) else np.zeros(z.shape, bool)
    color = np.where(lip[..., None], pick(SLATE, 0.3 + 0.8 * small), color)
    color = np.where(((z > HINGE) & (np.abs(y - line - 0.36) < 0.1) & (kind is True))[..., None], pick(SLATE, 5), color)
    near = np.linalg.norm((p - EYE) * (1, 1.25, 1), axis=-1)
    color = np.where((near < 2.5 + 0.5 * (mid - 0.5))[..., None], pick(SLATE, v - 1.3), color)
    if kind == "bump":
        color = pick(SLATE, v + 0.9 + 0.5 * np.clip(p[..., 1] - p[..., 1].mean(), -2, 2))
    if kind == "chin":
        color = pick(PALE, pale - 1.9 + 1.2 * np.clip(x - x.mean(), -1, 1))
    if kind == "nostril":
        slit = (np.abs(x - 0.85) < 0.2) & (np.abs(z - 28) < 1.2)
        color = np.where(slit[..., None], (6, 10, 16), pick(SLATE, v + 0.6))
    return color, None, lights(p, line) if kind in (True, False) else None


def spots():
    out = []
    for k in range(24):
        z = 15.5 - k * 2.5
        out.append((z, 0.13 + 0.05 * math.sin(k * 0.8), True, 0.42 - 0.011 * k))
    for k in range(9):
        out.append((23.5 + k * 2.5, 0.27 + 0.02 * math.sin(k * 1.3), False, 0.3))
    for k in range(5):
        out.append((13.5 - k * 7.5, 0.36 + 0.04 * (k % 2), True, 0.34))
    return [(on(z, s, u)[0], r) for z, s, u, r in out]


LAMPS = []


def lights(p, line):
    """Lamps along the flank and the jaw: colour and where there is any."""
    if not LAMPS:
        LAMPS.extend(spots())
    rgb, lit = np.zeros(p.shape), np.zeros(p.shape[:2])
    for at, r in LAMPS:
        d = np.linalg.norm(p - at, axis=-1)
        for reach, color in ((r + 0.13, (26, 104, 122)), (r, (84, 214, 212)), (r * 0.5, (222, 255, 246))):
            rgb[d < reach], lit[d < reach] = color, 255
    return rgb, lit


def maw(p, kind, *_):
    x, y, z = p[..., 0], p[..., 1], p[..., 2]
    mid, small = grain("levmaw", p, 1.2), grain("levmaw2", p, 0.4)
    v = 2.4 + 1.6 * (mid - 0.5) + 1.2 * (small - 0.5) + np.clip((z - 30) / 12, -1.6, 1)
    at = np.linspace(HINGE, SNOUT, 200)
    wide = np.interp(z, at, [key(v, 3 if kind == "floor" else 2) for v in at])
    if kind == "palate":
        v = np.where((z * 0.8 + 0.06 * x * x) % 1.4 < 0.3, v - 1, v) - 0.4
    if kind == "floor":
        tongue = np.abs(x) < 4.6
        v = np.where(tongue, v + 1.1 - (np.abs(x) < 0.12) * 1.6, v - 0.6)
    if kind == "throat":
        v = v * 0 + 0.4 * mid
    color = pick(FLESH, v)
    if kind in ("floor", "palate"):
        share = np.abs(x) / np.maximum(wide, 0.1)
        color = np.where((share > 0.91)[..., None], pick(SLATE, 1.6 + 2 * (small - 0.5)), color)
    return color, None, None


def baleen(p, kind, u, v):
    """u along the comb in texels, v from the gum to the fringe."""
    share = v / v.max()
    plate = u % 4
    tone = 3.6 - 2.2 * share + (plate == 1) * 1 - (plate == 3) * 1.4
    color = np.where((plate == 0)[..., None], HORN[0], pick(HORN, tone))
    alpha = np.where((share > 0.72) & ((plate == 0) | (share > 0.8 + 0.2 * ((u * 7919) % 13) / 13)), 0, 255)
    return color, alpha, None


def eye(p, *_):
    d = (p - EYE) / np.linalg.norm(p - EYE, axis=-1)[..., None]
    side = np.array((-GAZE[2], 0, GAZE[0]))
    a, b = d @ side, d[..., 1]
    r = np.hypot(a, b)
    ray = 0.5 + 0.5 * np.sin(np.arctan2(b, a) * 16)
    color = pick(AMBER, 3.9 - 3.4 * np.clip(r - 0.2, 0, 1) / 0.6 + 1.1 * (ray - 0.5) - 0.7 * b)
    color = np.where((r > 0.72)[..., None], (30, 22, 24), color)
    color = np.where((np.abs(a) * 2.9 + np.abs(b) * 0.95 < 0.52)[..., None], (6, 6, 10), color)
    color = np.where((np.hypot(a + 0.24, b - 0.3) < 0.13)[..., None], (255, 252, 236), color)
    return color, None, None


def lid(p, *_):
    d = (p - EYE) / np.linalg.norm(p - EYE, axis=-1)[..., None]
    e = np.arctan2(d[..., 1], d @ GAZE)
    v = 2.6 + 1.5 * (grain("levlid", p, 0.5) - 0.5)
    v = np.where((np.abs(e) % 0.42) < 0.1, v - 1, v)
    edge = (np.abs(e) < 0.1) | (np.abs(e + 0.66) < 0.1)
    return np.where(edge[..., None], pick(SLATE, 5), pick(SLATE, v)), None, None


def shell(p, kind, u, v):
    share = v / v.max()
    return np.where((share > 0.86)[..., None], HORN[0], pick(HORN, 3.7 - (u % 3 == 0) * 1.5 - 1.5 * (share < 0.2) + (share > 0.4) * 0.8 + 1.4 * (speck(p) - 0.5))), None, None


def ridge(p, base, *_):
    t = (p[..., 1] - base[0]) / base[1]
    return pick(HORN, 0.9 + 3.2 * t + 1.4 * (grain("levridge", p, 0.35) - 0.5) - ((p[..., 1] * 3) % 1 < 0.2)), None, None


def fin(p, kind, u, v):
    return web(p, u, v, FLIPPER)


def fluke(p, kind, u, v):
    return web(p, u, v, np.array((0, 0.4, -42)))


def web(p, u, v, root):
    """u runs around the limb: first over its upper side, then back below."""
    around = u / (u.max() + 1)
    below = around > 0.5
    out, mid, small = v / v.max(), grain("levfin", p, 1.6), grain("levfin2", p, 0.5)
    n = 2.5 + 2 * (mid - 0.5) + 1.2 * (small - 0.5) + 0.6 * (speck(p) - 0.5)
    chord = np.where(below, 1 - (around - 0.5) * 2, around * 2)
    # Rays towards the hind edge.
    bone = ((chord * 7 + out * 2.2) % 1 < 0.13) & (chord > 0.25) & (out > 0.1)
    color = pick(SLATE, n - bone * 1.1)
    white = below & (out > 0.12 + 0.3 * (mid - 0.5)) & (chord < 0.93)
    color = np.where(white[..., None], pick(PALE, n + 1.5 - bone * 1.4), color)
    rim = (chord < 0.05) | (chord > 0.96)
    return np.where(rim[..., None], pick(SLATE, 4.6 + small), color), None, None


# ---- the sheet ---------------------------------------------------------------------------------------------------------

def sheet(mesh):
    """Lays every row of patches on the sheet and paints it. Gives the quads, the sheets and, for looking at it offline, the place of each texel."""
    strips = [(part, r) for part in mesh.parts for r in range(len(part["tall"]))]
    strips.sort(key=lambda s: -s[0]["tall"][s[1]])
    x = y = high = 0
    spot = {}
    for part, r in strips:
        w, h = sum(part["across"]), part["tall"][r]
        if x + w > WIDE:
            x, y, high = 0, y + high, 0
        spot[id(part), r] = (x, y)
        x, high = x + w, max(high, h)
    tall = math.ceil((y + high) / 64) * 64
    rgb, alpha, glow, lit = np.zeros((tall, WIDE, 3)), np.zeros((tall, WIDE)), np.zeros((tall, WIDE, 3)), np.zeros((tall, WIDE))
    place = np.full((tall, WIDE, 3), np.nan)
    quads = []
    for part in mesh.parts:
        p, rows, cols = part["p"], len(part["tall"]), len(part["across"])
        edge = np.concatenate(([0], np.cumsum(part["across"])))
        deep = np.concatenate(([0], np.cumsum(part["tall"])))
        whole = np.zeros((deep[-1], edge[-1], 3))
        for r in range(rows):
            for k in range(cols):
                s, t = np.meshgrid((np.arange(part["across"][k]) + 0.5) / part["across"][k], (np.arange(part["tall"][r]) + 0.5) / part["tall"][r])
                s, t = s[..., None], t[..., None]
                whole[deep[r]:deep[r + 1], edge[k]:edge[k + 1]] = (p[r, k] * (1 - s) + p[r, k + 1] * s) * (1 - t) + (p[r + 1, k] * (1 - s) + p[r + 1, k + 1] * s) * t
        v, u = np.mgrid[0:deep[-1], 0:edge[-1]]
        if part["paint"] is baleen:
            u, v = v, u
        color, a, lamp = part["paint"](whole, part["info"], u, v)
        for r in range(rows):
            x0, y0 = spot[id(part), r]
            at = np.s_[y0:y0 + part["tall"][r], x0:x0 + edge[-1]]
            cut = np.s_[deep[r]:deep[r + 1]]
            rgb[at], place[at] = color[cut], whole[cut]
            alpha[at] = 255 if a is None else a[cut]
            if lamp:
                glow[at], lit[at] = lamp[0][cut], lamp[1][cut]
            for k in range(cols):
                c = [(r, k), (r, k + 1), (r + 1, k + 1), (r + 1, k)]
                mid = np.mean([p[i] for i in c], axis=0)
                n = np.cross(p[c[2]] - p[c[0]], p[c[1]] - p[c[3]])
                if np.linalg.norm(n) < 1e-9:
                    n = np.array((1.0, 0, 0))
                n /= np.linalg.norm(n)
                heart = part["out"]
                heart = np.array((0, key(mid[2], 1), min(mid[2], 38))) if isinstance(heart, str) else p[r:r + 2].mean(axis=(0, 1)) if heart is None else np.array(heart, float)
                if part["paint"] is maw and part["info"] != "cheek":
                    n = np.array({"palate": (0, -1, 0), "floor": (0, 1, 0), "throat": (0, 0, 1)}[part["info"]], float)
                elif n @ (mid - heart) < 0:
                    n = -n
                box = (x0 + edge[k], y0, x0 + edge[k + 1], y0 + part["tall"][r])
                quads.append({"p": [p[i] for i in c], "w": [part["w"][i] for i in c], "bone": part["bone"], "box": box, "n": [(p[i] - heart) / np.linalg.norm(p[i] - heart) for i in c] if part["smooth"] else [n] * 4,
                              "lit": bool(lit[box[1]:box[3], box[0]:box[2]].any()), "bright": part["paint"] is eye})
    return quads, rgb, alpha, glow, lit, place


def run():
    quads, rgb, alpha, glow, lit, _ = sheet(build())
    save(f"{ASSETS}/textures/entity/leviathan.png", rgb, alpha)
    save(f"{ASSETS}/textures/entity/leviathan_lights.png", glow, lit)
    # A quad: bone, whether it shines (1: a lamp on it, 2: an eye), its piece of the sheet, then x y z, normal and weight of its corners, all in hundredths.
    rows = []
    for q in quads:
        row = [q["bone"], 2 if q["bright"] else 1 if q["lit"] else 0, *(int(v) for v in q["box"])]
        for p, n, w in zip(q["p"], q["n"], q["w"]):
            row += [int(round(float(v) * 100)) for v in (*p, *n, w)]
        rows.append(row)
    path = f"{ASSETS}/meshes/leviathan.json"
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(json.dumps({"sheet": [WIDE, rgb.shape[0]], "hinge": [round(key(HINGE, 1), 3), HINGE], "flipper": [round(float(v), 3) for v in FLIPPER], "eye": [round(float(v), 3) for v in EYE], "gaze": [float(v) for v in GAZE]})[:-1])
        f.write(', "quads": [\n' + ",\n".join(json.dumps(r, separators=(",", ":")) for r in rows) + "\n]}\n")
