"""The Pathfinder set: its four pictures and the skins for client/model/PathfinderModel.java. The other sets are in armour.py."""
import numpy as np
from generate_assets import ASSETS, Canvas, rng, save

AMBER = {"o": (70, 32, 14), "d": (150, 74, 20), "m": (222, 128, 34), "l": (255, 184, 70), "w": (255, 236, 170)}
WOOD = {"b": (58, 38, 24), "h": (110, 76, 46), "n": (138, 100, 62)}
BONE = {"e": (120, 106, 84), "t": (196, 182, 150), "i": (236, 226, 200)}
HIDE = {"q": (52, 40, 30), "r": (96, 72, 48), "s": (134, 102, 66), "u": (168, 134, 90)}
IRON = {"1": (54, 56, 62), "2": (110, 114, 122), "3": (176, 182, 190)}
COLORS = {**AMBER, **WOOD, **BONE, **HIDE, **IRON}

A = {"helmet": ["", "       oo", "      owlo", "    ooolmooo", "   owllomollmo", "  owllmomommmdo", "  olmmmomommddo", "  oooooooooooo", "  q1ww11ww11rq", "  q1lm11lm11rq", "  qsoooqqooorq", "  olmo    omdo", "  olmo    omdo", "   oo      oo"],
     "chestplate": ["", "  ooo      ooo", " owllo    olmmo", " olmmoqqqqommdo", " oomdollllomdoo", "  qoolmwwmlooq", "  qsolwllwmdrq", "   qolmwwmdoq", "   qsolmmdorq", "   qssooooorq", "   qqbbllbbqq", "   qsmmqqmdrq", "   qsmdqqddrq", "   qssrqqrrrq", "    qqqqqqqq"],
     "leggings": ["", "   qqqqqqqqqq", "   bbbollobbb", "   qmlsqqsmdq", "   qmlsqqsmdq", "   qmmsqqsddq", "   qssq  qsrq", "   olwo  olmo", "   olmo  omdo", "   qooq  qooq", "   qsuq  qsrq", "   qssq  qrrq", "   qqqq  qqqq"],
     "boots": ["", "", "", "", "   qqqq  qqqq", "   qssq  qsrq", "   olwo  olmo", "   olmo  omdo", "   olmo  omdo", "   qooq  qooq", "  qssrq  qssrq", " ollmsq  qrlmmo", " olmmdo  olmmdo", " tttttt  tttttt"]}


def layers(name="pathfinder"):
    """Skins for client/model/PathfinderModel.java at two texels per unit. Hide below, amberite plates and crystals on top; the glow maps hold only what shines."""
    Z = 2

    def canvas():
        return np.zeros((64 * Z, 64 * Z, 4)), np.zeros((64 * Z, 64 * Z, 4))

    def faces(u, v, w, h, d):
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

    SHADE = {"top": 1.12, "bottom": 0.62, "front": 1.0, "back": 0.94, "left": 0.86, "right": 0.86}

    def put(px, x, y, c):
        px[y, x] = (*np.clip(c, 0, 255), 255)

    def hide(px, f, tone=1.0, seam=False):
        """Scaly dinosaur leather with a stitched edge."""
        for side, (x, y, w, h) in f.items():
            r = rng(f"hide{x}{y}")
            for j in range(h * Z):
                for i in range(w * Z):
                    scale = (i + (j // 3 % 2) * 2) % 4 == 0 or j % 3 == 0
                    c = np.array(HIDE["r"] if scale else HIDE["s"], float) * (0.74 + 0.16 * r.random()) * SHADE[side] * tone * (1.05 - 0.22 * j / (h * Z))
                    if seam and j == h * Z - 2 and i % 3 != 2:
                        c = np.array(BONE["t"], float) * 0.8
                    put(px, x * Z + i, y * Z + j, c)

    def plate(px, x, y, w, h, shade=1.0, glow=None):
        """One riveted plate in texels: bright upper left edge, dark rim, a cut facet running across."""
        r = rng(f"plate{x}{y}{w}{h}")
        for j in range(h):
            for i in range(w):
                t = 0.62 - 0.5 * j / max(1, h - 1) + 0.12 * (r.random() - 0.5) + (0.16 if (i + j * 2) % (w + 5) < 3 else 0) - (0.1 if i > w * 0.62 else 0)
                stops = [np.array(AMBER[k], float) for k in "odml"]
                t = min(0.999, max(0, t + 0.22)) * 3
                c = stops[int(t)] * (1 - t % 1) + stops[int(t) + 1] * (t % 1)
                if w > 3 and h > 3:
                    if i in (0, w - 1) or j in (0, h - 1):
                        c = np.array(AMBER["o"], float) * 0.85
                    elif i == 1 or j == 1:
                        c = np.array(AMBER["w"] if i + j < (w + h) * 0.45 else AMBER["l"], float) * 0.96
                    elif (i, j) in ((2, h - 3), (w - 3, h - 3)) and w > 7 and h > 7:
                        c = np.array(IRON["1"], float)
                put(px, x + i, y + j, c * shade)

    def plated(px, f):
        for side, (x, y, w, h) in f.items():
            plate(px, x * Z, y * Z, w * Z, h * Z, SHADE[side])

    def crystal(px, glow, f):
        for side, (x, y, w, h) in f.items():
            for j in range(h * Z):
                for i in range(w * Z):
                    t = j / max(1, h * Z - 1)
                    c = np.array(AMBER["w"], float) * (1 - t) + np.array(AMBER["m"], float) * t
                    c = c * (1.0 if i < w * Z / 2 else 0.8) * min(1.05, SHADE[side] + 0.1)
                    put(px, x * Z + i, y * Z + j, c)
                    put(glow, x * Z + i, y * Z + j, np.array(AMBER["w"], float) * (1 - t * 0.6) + np.array(AMBER["m"], float) * t * 0.6)

    def shine(px, glow, x, y, w, h, key="w", power=0.8):
        for j in range(h):
            for i in range(w):
                c = np.array(AMBER[key], float)
                put(px, x + i, y + j, c)
                put(glow, x + i, y + j, c * (0.6 + 0.4 * power))

    one, lit = canvas()
    head = faces(0, 0, 8, 8, 8)
    hide(one, head)
    for side in ("top",):
        x, y, w, h = head[side]
        plate(one, x * Z, y * Z, 7, 16)
        plate(one, x * Z + 9, y * Z, 7, 16)
    for side in ("right", "front", "left", "back"):
        x, y, w, h = head[side]
        plate(one, x * Z, y * Z, 8, 6, SHADE[side])
        plate(one, x * Z + 8, y * Z, 8, 6, SHADE[side])
    x, y, w, h = head["back"]
    plate(one, x * Z + 4, y * Z + 6, 8, 7, 0.9)
    x, y, w, h = head["front"]
    x, y = x * Z, y * Z
    one[y + 6:y + 16, x + 1:x + 15] = 0
    # Goggles over the eyes, the mouth stays free.
    one[y + 6:y + 11, x + 1:x + 15] = (*IRON["1"], 255)
    for k in (2, 9):
        plate(one, x + k, y + 6, 5, 5)
        shine(one, lit, x + k + 1, y + 7, 3, 3, "l", 0.55)
        shine(one, lit, x + k + 1, y + 7, 1, 1, "w", 0.8)
    body = faces(16, 16, 8, 12, 4)
    hide(one, body, seam=True)
    for side in ("front", "back", "left", "right"):
        x, y, w, h = body[side]
        x, y = x * Z, y * Z
        for k in range(2):
            # Overlapping bands around the waist.
            plate(one, x, y + 11 + k * 4, w * Z, 5, SHADE[side] * 0.9)
        one[y + 19:y + 21, x:x + w * Z] = (*WOOD["b"], 255)
    x, y, w, h = body["front"]
    shine(one, lit, x * Z + 6, y * Z + 19, 4, 2, "l", 0.4)
    x, y, w, h = body["back"]
    plate(one, x * Z + 1, y * Z + 1, 7, 10, 0.95)
    plate(one, x * Z + 8, y * Z + 1, 7, 10, 0.95)
    arm = faces(40, 16, 4, 12, 4)
    hide(one, arm, seam=False)
    for side in ("front", "back", "left", "right"):
        x, y, w, h = arm[side]
        plate(one, x * Z, y * Z + 14, w * Z, 6, SHADE[side] * 0.92)
        one[y * Z + 21:y * Z + 24, x * Z:(x + w) * Z] = 0
    x, y, w, h = arm["bottom"]
    one[y * Z:(y + h) * Z, x * Z:(x + w) * Z] = 0
    boot = faces(0, 16, 4, 12, 4)
    hide(one, {k: v for k, v in boot.items()})
    for side in ("front", "back", "left", "right"):
        x, y, w, h = boot[side]
        one[y * Z:y * Z + 11, x * Z:(x + w) * Z] = 0
        plate(one, x * Z, y * Z + 11, w * Z, 4, SHADE[side] * 0.95)
        one[y * Z + 22:y * Z + 24, x * Z:(x + w) * Z] = (*BONE["e"], 255)
    x, y, w, h = boot["top"]
    one[y * Z:(y + h) * Z, x * Z:(x + w) * Z] = 0
    plated(one, faces(0, 32, 9, 2, 1))
    crystal(one, lit, faces(20, 32, 1, 3, 2))
    crystal(one, lit, faces(26, 32, 1, 4, 2))
    plated(one, faces(32, 32, 1, 4, 4))
    plated(one, faces(0, 40, 9, 6, 1))
    crystal(one, lit, faces(42, 32, 3, 3, 1))
    plated(one, faces(0, 48, 6, 4, 7))
    crystal(one, lit, faces(50, 32, 2, 3, 2))
    plated(one, faces(26, 48, 5, 2, 6))
    plated(one, faces(20, 38, 1, 5, 5))
    plated(one, faces(34, 42, 5, 3, 2))
    plated(one, faces(48, 42, 3, 5, 1))
    # A glowing seam across the breastplate, below the crystal.
    x, y, w, h = faces(0, 40, 9, 6, 1)["front"]
    for k in range(4):
        shine(one, lit, x * Z + 3 + k, y * Z + 7 + k // 2, 1, 1, "l", 0.6)
        shine(one, lit, x * Z + 14 - k, y * Z + 7 + k // 2, 1, 1, "l", 0.6)

    two, faint = canvas()
    body = faces(16, 16, 8, 12, 4)
    for side in ("front", "back", "left", "right"):
        x, y, w, h = body[side]
        hide(two, {side: (x, y + 7, w, 5)}, 0.8)
        two[(y + 7) * Z:(y + 7) * Z + 3, x * Z:(x + w) * Z] = (*WOOD["b"], 255)
    x, y, w, h = body["front"]
    plate(two, x * Z + 5, (y + 7) * Z - 1, 6, 5)
    shine(two, faint, x * Z + 7, (y + 7) * Z + 1, 2, 1, "w", 0.5)
    leg = faces(0, 16, 4, 12, 4)
    hide(two, {k: ((x, y, w, 9) if k in ("front", "back", "left", "right") else (x, y, w, h)) for k, (x, y, w, h) in leg.items()}, 0.9, True)
    for side in ("front", "left", "right"):
        x, y, w, h = leg[side]
        plate(two, x * Z + 1, y * Z + 1, w * Z - 2, 6, SHADE[side] * 0.9)
    plated(two, faces(0, 32, 3, 3, 1))
    x, y, w, h = faces(0, 32, 3, 3, 1)["front"]
    shine(two, faint, x * Z + 2, y * Z + 2, 2, 2, "w", 0.6)
    plated(two, faces(8, 32, 1, 5, 4))
    for i, px, glow in ((1, one, lit), (2, two, faint)):
        save(f"{ASSETS}/textures/entity/{name}_{i}.png", px[..., :3], px[..., 3])
        save(f"{ASSETS}/textures/entity/{name}_{i}_glow.png", glow[..., :3], glow[..., 3])
        # The flat skin the game falls back to.
        save(f"{ASSETS}/textures/models/armor/{name}_layer_{i}.png", px[:32 * Z, :, :3], px[:32 * Z, :, 3])


def run():
    for piece, rows in A.items():
        c = Canvas()
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch in COLORS:
                    c.put(x, y, COLORS[ch])
        save(f"{ASSETS}/textures/item/pathfinder_{piece}.png", c.rgb, c.a)
    layers()
