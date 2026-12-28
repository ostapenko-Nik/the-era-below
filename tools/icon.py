"""Draws the mod icon: the head of Ashfang as a stained-glass medallion. Run from the project root: python tools/icon.py [out.png]

The dinosaur is the real model: boxes, skin colours and ember cracks come from dinosaurs.py, only the pose is set here.
Every pixel gets a pane number; lead lines are drawn wherever two panes meet.
"""
import math, os, sys
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage as nd   # needs scipy besides numpy and Pillow

sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import dinosaurs as dino

OUT = f"{dino.ROOT}/src/main/resources/assets/lostworld/icon.png"
SIZE, SS = 512, 4
N = SIZE * SS
U = N / 512                      # one pixel of the final icon
C = N / 2
R_OUT, R_IN = 253 * U, 219 * U   # rim
YAW, PITCH = 0.40, 0.10          # camera turned a little to the front and above
SCALE, ANCHOR = 9.7 * U, (224 * U, 200 * U)   # pixels per model unit, where the head joint lands
POSE = {"body": -0.25, "neck1": 0.95, "neck2": -0.36, "neck3": -0.26, "head": -0.26, "jaw": 0.50}
SEED = sum(ord(ch) * 7 ** i for i, ch in enumerate("Ashfang")) % 100000   # as in dinosaurs.write
BG, SKIN, BONE, EMBER, TOOTH, MOUTH, EYE, PUPIL, LEAF, RIM = range(10)
rng = np.random.default_rng(11)

yy, xx = np.mgrid[0:N, 0:N].astype(np.float32) + 0.5
label = np.zeros((N, N), np.int32)
kind = np.zeros((N, N), np.uint8)
color = np.zeros((N, N, 3), np.float32)
next_label = 1


def pane(mask, rgb, k):
    """Puts one flat pane of glass on the picture."""
    global next_label
    label[mask], kind[mask], color[mask] = next_label, k, rgb
    next_label += 1


def tint(rgb, spread=0.08):
    return np.array(rgb, float) * (1 + rng.uniform(-spread, spread))


# ---- background ----------------------------------------------------------------------------------------------

def background():
    """Irregular green panes: warped cells around scattered points, lighter behind the head."""
    pts = []
    for _ in range(4000):
        p = rng.uniform(20, 492, 2) * U
        if all(np.hypot(*(p - q)) > 84 * U for q in pts):
            pts.append(p)
    wx = xx + 16 * U * np.sin(yy / (52 * U) + 1.0) + 7 * U * np.sin(xx / (37 * U))
    wy = yy + 16 * U * np.sin(xx / (58 * U) + 2.2)
    cell = np.argmin(np.stack([(wx - p[0]) ** 2 + (wy - p[1]) ** 2 for p in pts]), 0)
    greens = [(70, 176, 128), (112, 206, 160), (58, 158, 104), (134, 214, 142), (84, 190, 168), (152, 224, 186)]
    for i, p in enumerate(pts):
        near = 1 - min(1, math.hypot(p[0] - 330 * U, p[1] - 190 * U) / (300 * U))
        pane(cell == i, tint(greens[i % len(greens)], 0.05) * (0.70 + 0.58 * near), BG)


# ---- dinosaur ------------------------------------------------------------------------------------------------

def cracks(pos):
    """The same field that draws the ember cracks on the skin texture."""
    s = dino.SPECIES["Ashfang"][6][1]
    return np.abs(dino.value_noise(SEED + 4, pos * s) - 0.5) + 0.35 * np.abs(dino.value_noise(SEED + 5, pos * s * 2.3) - 0.5)


def glass(rgb, k, face):
    """Skin colour of the texture turned into glass that lets light through."""
    light = {"top": 1.3, "front": 1.16, "right": 0.98, "bottom": 0.66}.get(face, 0.8)
    if k in ("bone",):
        return np.array(rgb) * np.array((1.22, 1.2, 1.12)) * {"top": 1.12, "front": 1.0, "right": 0.95}.get(face, 0.72)
    return (np.array(rgb) * np.array((1.55, 1.44, 1.56)) + (6, 4, 10)) * light


def dinosaur():
    sp = dino.SPECIES["Ashfang"]
    mats, bind, faces = {None: np.eye(4)}, {None: np.zeros(3)}, []
    for name, parent, pivot, rot, boxes in dino.ashfang():
        a = POSE.get(name, rot[0])
        m = np.eye(4)
        m[1:3, 1:3] = [[math.cos(a), -math.sin(a)], [math.sin(a), math.cos(a)]]
        m[:3, 3] = pivot
        mats[name], bind[name] = mats[parent] @ m, bind[parent] + np.array(pivot, float)
        if name in POSE:
            faces += [(name, b) for b in boxes]
    # Screen axes in model space: the animal faces -z, y points down.
    cy, sy, cp, sp_ = math.cos(YAW), math.sin(YAW), math.cos(PITCH), math.sin(PITCH)
    right = np.array([sy, 0, -cy])
    toward = np.array([-cy * cp, -sp_, -sy * cp])
    down = np.cross(toward, right)
    down *= np.sign(down[1])
    joint = mats["head"][:3, 3]
    zbuf = np.full((N, N), -1e9, np.float32)

    def quad(name, o, eu, ev, paint):
        """Rasterises a parallelogram; paint(a, e, area) fills the visible pixels."""
        m = mats[name]
        o, eu, ev = m[:3, :3] @ o + m[:3, 3] - joint, m[:3, :3] @ eu, m[:3, :3] @ ev
        A = np.array([[eu @ right, ev @ right], [eu @ down, ev @ down]]) * SCALE
        if abs(np.linalg.det(A)) < 1:
            return
        base = np.array([o @ right * SCALE + ANCHOR[0], o @ down * SCALE + ANCHOR[1]])
        c = np.array([base, base + A[:, 0], base + A[:, 1], base + A.sum(1)])
        x0, y0 = np.floor(c.min(0)).astype(int).clip(0, N)
        x1, y1 = np.ceil(c.max(0)).astype(int).clip(0, N)
        if x0 >= x1 or y0 >= y1:
            return
        area = np.s_[y0:y1, x0:x1]
        inv = np.linalg.inv(A)
        dx, dy = xx[area] - base[0], yy[area] - base[1]
        a, e = inv[0, 0] * dx + inv[0, 1] * dy, inv[1, 0] * dx + inv[1, 1] * dy
        z = o @ toward + a * (eu @ toward) + e * (ev @ toward)
        hit = (a >= 0) & (a <= 1) & (e >= 0) & (e <= 1) & (z > zbuf[area])
        paint(a, e, area, hit, z)

    def put(area, hit, z, rgb, k, depth=True):
        if not hit.any():
            return
        full = np.zeros((N, N), bool)
        full[area] = hit
        pane(full, rgb, k)
        if depth:
            zbuf[area] = np.where(hit, z, zbuf[area])

    # Throat behind the teeth, so that the open jaws read as a mouth.
    def throat(a, e, area, hit, z):
        reach = a + e + 0.9 * a * e
        put(area, hit & (reach < 0.56), z, (255, 108, 36), MOUTH)
        put(area, hit & (reach >= 0.56) & (reach < 1), z, (176, 34, 36), MOUTH)
    local = lambda name, v: np.linalg.solve(mats["head"], mats[name] @ np.array((*v, 1.0)))[:3]
    hinge = np.array((-1.0, 0.2, -4.0))
    quad("head", hinge, local("head", (-1, 0, -17.5)) - hinge, local("jaw", (-1, 0.3, -17.5)) - hinge, throat)

    for name, b in faces:
        (w, h, d), p, k = b["s"], np.array(b["p"], float), b["k"]
        if k == "eye":
            continue
        X, Y, Z = np.array([w, 0, 0.0]), np.array([0, h, 0.0]), np.array([0, 0, d])
        for face, o, eu, ev, fw, fh in (("right", p + Z, -Z, Y, d, h), ("front", p, X, Y, w, h), ("top", p + Z, X, -Z, w, d),
                                        ("bottom", p + Y + Z, X, -Z, w, d), ("left", p + X, Z, Y, d, h), ("back", p + X + Z, -X, Y, w, h)):
            normal = mats[name][:3, :3] @ {"right": (-1, 0, 0), "left": (1, 0, 0), "front": (0, 0, -1), "back": (0, 0, 1), "top": (0, -1, 0), "bottom": (0, 1, 0)}[face]
            if normal @ toward <= 0.02:
                continue
            if k in ("teeth", "lowteeth"):
                if face in ("top", "bottom"):
                    continue

                def teeth(a, e, area, hit, z, fw=fw, k=k):
                    pitch = fw / max(1, round(fw / 2.35))
                    along = np.abs((a * fw / pitch) % 1 - 0.5) * 2
                    depth = e if k == "teeth" else 1 - e
                    hit = hit & (along < 1.12 - depth * 1.05)
                    n = np.floor(a * fw / pitch)
                    for i in range(int(round(fw / pitch))):
                        put(area, hit & (n == i), z, tint((250, 240, 208), 0.04), TOOTH)
                quad(name, o, eu, ev, teeth)
                continue
            nx, ny = max(1, round(fw * dino.RES)), max(1, round(fh * dino.RES))
            gy, gx = np.mgrid[0:ny, 0:nx]
            bp = bind[name]
            at = lambda a, e: o + bp + a[..., None] * eu + e[..., None] * ev
            pos = at((gx + 0.5) / nx, (gy + 0.5) / ny)
            lo, hi = b["r"][0] + bp[1], b["r"][1] + bp[1]
            t = np.clip((pos[..., 1] - lo) / max(0.5, hi - lo), 0, 1)
            rgb, _, glow, _ = dino.shade(sp, k, "back" if face == "bottom" and b.get("limb") else face, pos, t, gx, gy, nx, ny, SEED)
            skin = k in ("skin", "foot")

            def solid(a, e, area, hit, z, fw=fw, fh=fh, rgb=rgb, glow=glow, face=face, k=k, skin=skin):
                cols, rows = (max(1, round(fw / 7.5)), max(1, round(fh / 7.5))) if skin else (1, 1)
                bend = rng.uniform(-0.09, 0.09, 4)
                i = np.clip(np.floor((a + bend[0] * (e - 0.5) * 2) * cols + (bend[1] if cols > 1 else 0)), 0, cols - 1)
                j = np.clip(np.floor((e + bend[2] * (a - 0.5) * 2) * rows + (bend[3] if rows > 1 else 0)), 0, rows - 1)
                for q in range(cols):
                    for r in range(rows):
                        cut = np.s_[r * ny // rows:max(r * ny // rows + 1, (r + 1) * ny // rows), q * nx // cols:max(q * nx // cols + 1, (q + 1) * nx // cols)]
                        cold = glow[cut] == 0
                        c = rgb[cut][cold].mean(0) if cold.any() else np.array(sp[2], float)
                        put(area, hit & (i == q) & (j == r), z, glass(tint(c, 0.12), k, face), {"bone": BONE, "mouth": MOUTH}.get(k, SKIN))
                if skin and hit.any():
                    field = np.full(hit.shape, 9.0)
                    field[hit] = cracks(at(a[hit], e[hit]))
                    if name == "head":                                   # keeps the skin around the eye dark
                        spot = at(a, e) - bp
                        field[np.hypot(spot[..., 2] + 4.3, spot[..., 1] + 7.6) < 3.6] = 9
                    hot = nd.binary_opening(field < sp[6][2] * 1.55, iterations=int(0.9 * U))
                    lab, n = nd.label(hot)
                    size = nd.sum_labels(hot, lab, range(n + 1))
                    keep = size > 150 * U * U
                    keep[0] = False
                    put(area, keep[lab], z, (255, 150, 40), EMBER)
            quad(name, o, eu, ev, solid)

    # The eye is one box of the model; here it is drawn a little larger to stay visible in small sizes.
    for b in dino.ashfang():
        if b[0] == "head":
            eye = next(q for q in b[4] if q["k"] == "eye")
    grow = 0.95
    o = np.array(eye["p"], float) + (-0.4, -grow, eye["s"][2] + grow)
    s = eye["s"][2] + 2 * grow

    def iris(a, e, area, hit, z):
        put(area, hit, z, (255, 206, 60), EYE)
        put(area, hit & (np.abs(a - 0.5) < 0.12) & (np.abs(e - 0.5) < 0.36), z, (20, 10, 10), PUPIL, False)
    zbuf[:] = np.where(zbuf > -1e8, -1e8, zbuf)
    quad("head", o, np.array([0, 0, -s]), np.array([0, s, 0]), iris)


# ---- leaves and rim ------------------------------------------------------------------------------------------

def poly(points):
    im = Image.new("1", (N, N))
    ImageDraw.Draw(im).polygon([(float(x), float(y)) for x, y in points], fill=1)
    return np.array(im)


def leaf(x, y, angle, length, width, bend, rgb):
    """Broad pointed leaf with a curved midrib; slanted veins cut each half into panes."""
    a = math.radians(angle)
    ax, ay = math.cos(a), math.sin(a)

    def at(t, s):
        along, across = t * length, s * width + bend * length * t * t
        return (x + ax * along - ay * across) * U, (y + ay * along + ax * across) * U
    edge = lambda t: 0.5 * math.sin(math.pi * min(1, max(0, t)) ** 0.8) ** 0.8
    cuts = [0, 0.26, 0.54, 1.0]
    for side, light in ((-1, 1.18), (1, 0.82)):
        for t0, t1 in zip(cuts, cuts[1:]):
            e0, e1 = (t0 + 0.16 if t0 else 0), min(1, t1 + 0.16)
            pts = [at(t, 0) for t in np.linspace(t0, t1, 8)] + [at(t, side * edge(t)) for t in np.linspace(e1, e0, 14)]
            pane(poly(pts), tint(rgb, 0.07) * light, LEAF)


def leaves():
    dark, plain, fresh = (40, 122, 54), (84, 164, 56), (152, 204, 70)
    for spec in ((78, 404, -84, 112, 64, -0.10, dark), (436, 404, -98, 112, 64, 0.10, dark),
                 (122, 452, -112, 118, 66, -0.14, plain), (392, 452, -66, 118, 66, 0.14, plain),
                 (330, 494, -84, 112, 62, 0.14, dark), (186, 492, -100, 112, 62, -0.12, dark),
                 (238, 500, -152, 132, 66, 0.22, fresh), (274, 500, -28, 132, 66, -0.22, fresh),
                 (256, 504, -90, 98, 62, 0.08, plain)):
        leaf(*spec)


def rim(r):
    ang = np.arctan2(yy - C, xx - C)
    n = 26
    cuts = np.sort((np.arange(n) + rng.uniform(-0.2, 0.2, n)) / n * 2 * math.pi - math.pi)
    seg = np.searchsorted(cuts, ang) % n
    reds = [(214, 40, 30), (232, 66, 34), (196, 28, 30), (240, 88, 40), (206, 34, 34)]
    for i in range(n):
        pane((seg == i) & (r > R_IN), tint(reds[(i * 3) % 5], 0.06), RIM)


# ---- glass ---------------------------------------------------------------------------------------------------

def blur(a, s):
    return nd.gaussian_filter(a, s * U)


def render():
    r = np.hypot(xx - C, yy - C)
    background()
    dinosaur()
    leaves()
    rim(r)

    def edges(a):
        e = np.zeros((N, N), bool)
        e[:, 1:] |= a[:, 1:] != a[:, :-1]
        e[1:] |= a[1:] != a[:-1]
        return e
    every = edges(np.where(kind == PUPIL, label - 1, label))
    group = np.array([0, 1, 1, 1, 1, 1, 1, 1, 2, 3])[kind]
    ember = nd.binary_dilation(np.isin(kind, (EMBER,)), iterations=2)
    far = lambda e: nd.distance_transform_edt(~e) / U
    strong = far(edges(group) | (np.abs(r - R_OUT) < 1))
    quiet = nd.binary_dilation(kind == BG, iterations=2)
    normal = np.minimum(far(every & ~ember & ~quiet), far(every & quiet) + 0.45)  # finer lead in the background
    thin = far(every & ember)
    lead = np.minimum(np.minimum(strong - 2.9, normal - 1.5), thin - 0.9)      # below zero inside the lead
    depth = np.maximum(lead, 0)

    # Panes: soft streaks, light in the middle, a bright bevel on the upper left side of each pane.
    m = N // 4
    streak = nd.gaussian_filter(rng.standard_normal((2 * m, 2 * m)), (3 * U / 4, 16 * U / 4))
    streak = nd.zoom(nd.rotate(streak, 28, reshape=False, order=1)[m // 2:m // 2 + m, m // 2:m // 2 + m], 4, order=1)
    streak /= streak.std()
    img = color * (0.80 + 0.26 * (1 - np.exp(-depth / 5)) + 0.05 * streak)[..., None]
    gy, gx = np.gradient(blur(np.minimum(depth, 6), 0.8))
    bevel = np.clip((gx + gy) * U, -1, 1) * np.exp(-depth / 2.6)
    img += (bevel * np.where(np.isin(kind, (SKIN,)), 46, 60))[..., None]
    light = np.clip(1.10 - 0.30 * ((xx - 0.42 * N) ** 2 + (yy - 0.34 * N) ** 2) / (0.62 * N) ** 2, 0.7, 1.12)
    img *= light[..., None]

    # Embers: yellow in the middle, orange at the edges.
    hot = kind == EMBER
    img[hot] = (np.array((255, 122, 24)) + np.clip(depth / 3.2, 0, 1)[..., None] * np.array((0, 96, 90)))[hot]
    eye = kind == EYE
    img[eye] = (np.array((255, 170, 30)) + np.clip(depth / 6, 0, 1)[..., None] * np.array((0, 66, 90)))[eye]

    metal = np.array((20, 17, 22)) + np.clip(-lead - 1.0, 0, 1.4)[..., None] * 14
    cover = np.clip(0.5 - lead * U / 2, 0, 1)[..., None]
    img = img * (1 - cover) + metal * cover

    # Light spilling over the lead.
    for m, s, rgb, power in ((hot, 5, (255, 110, 20), 0.55), (eye, 9, (255, 170, 40), 0.9)):
        img += blur(m.astype(np.float32), s)[..., None] * np.array(rgb) * power * np.where(kind == PUPIL, 0.1, 0.7)[..., None]
    img += np.stack([blur(np.maximum(img[..., i] - 150, 0), 7) for i in range(3)], -1) * 0.25

    alpha = np.clip((R_OUT + 1.5 * U - r) / 2, 0, 1)
    out = np.dstack([np.clip(img, 0, 255) * alpha[..., None], alpha * 255])
    out = out.reshape(SIZE, SS, SIZE, SS, 4).mean((1, 3))                       # premultiplied, so the edge stays clean
    a = out[..., 3:] / 255
    out[..., :3] = np.where(a > 0, out[..., :3] / np.maximum(a, 1e-4), 0)
    return Image.fromarray(np.clip(out + 0.5, 0, 255).astype(np.uint8))


if __name__ == "__main__":
    path = sys.argv[1] if len(sys.argv) > 1 else OUT
    render().save(path, optimize=True)
    print(path)
