"""Items, ore, armour, loot, recipes, advancements, the guide book and both languages. Called by generate_assets.py."""
import math
import numpy as np
from generate_assets import ASSETS, DATA, Canvas, block_texture, blockstate, dump, model, noise, ramp, rng, save

L = "lostworld:"
M = "minecraft:"


# ---- pictures ------------------------------------------------------------------------------------------------

def sprite(name, rows, colors, folder="item"):
    c = Canvas()
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in colors:
                c.put(x, y, colors[ch])
    save(f"{ASSETS}/textures/{folder}/{name}.png", c.rgb, c.a)


AMBER = {"o": (70, 32, 14), "d": (150, 74, 20), "m": (222, 128, 34), "l": (255, 184, 70), "w": (255, 236, 170)}
WOOD = {"b": (58, 38, 24), "h": (110, 76, 46), "n": (138, 100, 62)}
BONE = {"e": (120, 106, 84), "t": (196, 182, 150), "i": (236, 226, 200)}
HIDE = {"q": (52, 40, 30), "r": (96, 72, 48), "s": (134, 102, 66), "u": (168, 134, 90)}
MOSS = {"g": (38, 62, 30), "k": (70, 108, 44), "y": (112, 156, 64), "z": (170, 236, 200)}
ROOT = {"p": (84, 22, 50), "v": (150, 44, 82), "x": (208, 86, 120), "c": (236, 196, 88)}
IRON = {"1": (54, 56, 62), "2": (110, 114, 122), "3": (176, 182, 190)}
ALL = {**AMBER, **WOOD, **BONE, **HIDE, **MOSS, **ROOT, **IRON}

SPRITES = {
    "cavern_map": ["", "  ttttt  tttt", " tiiiiittiiiit", " tikkiiiiiiiit", " tikykiivviiit", " tiikkiiivviit", " tiiiiiiivvi1t", " ti22iiiiviiit", " tii2iiiiimmit", " ti22iiiimlmit", " tiiiiiiiimmit", " tiiieiiiiiiit", " tiieieiiiiiit", " tiiiiiittiiit", "  ttttt  tttt"],
    "raw_amberite": ["", "", "      ooo", "    oollmo", "   odlwlmmo", "   omllmddoo", "  oomlmmdollo", " odlmmddoolwmo", " omlwmdoommlmo", " odmlmmodmmmdo", "  oddmddoddddo", "   oooooo oooo"],
    "amberite_ingot": ["", "", "", "         oooo", "      ooollwmo", "   ooollwwlmmo", "  olllwwllmmdo", "  ommllmmmdddo", "  ommmmmdddoo", "  odmmdddoo", "   odddoo", "    ooo"],
    "dino_hide": ["", "  qq        qq", " qsuqqqqqqqqsuq", " qsuusssrssuusq", "  qrsusssrssrq", "   qsrssusssq", "   qssrsssrsq", "   qrsssrssuq", "   qssussssrq", "  qsussrsssusq", " qsusrsssrssusq", " qrsqqqqqqqqsrq", "  qq        qq"],
    "dino_meat": ["", "", "       pppp", "     ppvxxvp", "    pvxxxxxvp", "   pvxxivxxvp", "   pvxxxxxxvp", "   pvxvxxxvp", "    pvxxxvp", "   tipvvvp", "  itt ppp", " titt", " iit", "  i"],
    "cooked_dino_meat": ["", "", "       bbbb", "     bbhnnhb", "    bhnnnnnhb", "   bhnnhhnnhb", "   bhnnnnnnhb", "   bhnhnnnhb", "    bhnnnhb", "   tibhhhb", "  itt bbb", " titt", " iit", "  i"],
    "smoldering_fang": ["            11", "          112o", "         12dmo", "        12dlm1", "       12dwl1", "      112lw21", "     112dlm1", "    1122ml1", "    12dml21", "   112lwd1", "   12dlm1", "  1222d11", "  eett11", " etiite", " etiie", "  eee"],
    "matriarch_heart": ["", "    k    y", "   kyk  kyk", "  ggkkggkkgg", " gkkykkkkykkg", " gkyzykkyzykg", " gkkykzzkykkg", " gkkkzzzzkkkg", "  gkkkzzkkkg", "  gkykkkkykg", "   gkkyykkg", "    gkkkkg", "     gkkg", "      gg"],
    "rootmaw_bulb": ["      c  c", "     xc cx", "    pvxcxvp", "   pvxxxxxvp", "  pvxvxxxvxvp", "  pvxvxcxvxvp", "  pvvxvxvxvvp", "  pvvvxxxvvvp", "   pvvvxvvvp", "    ppvvvpp", "   b bphpb b", "  bh b h b hb", "  b  h h h  b", "    b  b  b"],
    "spore_bomb": ["", "        nh", "       h  c", "      ggg", "    ggkkkgg", "   gkkyzykkg", "  gkyykkkyykg", "  gkzkkykkzkg", "  gkykyzykykg", "  gkkkkykkkkg", "  gkzkkkkkzkg", "   gkkyzykkg", "    ggkkkgg", "      ggg"],
    "guide_book": ["", "  qqqqqqqqqq", " qrsssssssssq", " qrsssommossq", " qrssomllmosq", " qrssmlowlmsq", " qrssmlowlmsq", " qrssomllmosq", " qrsssommossq", " qrsssssssssq", " qrsusususssq", " qqiiiiiiiiiq", " qtititititiq", " qqqqqqqqqqqq"],
    "rope_hook": ["     2    2", "    32    23", "    32 33 23", "     32332 3", "      3223", "       12", "       tit", "      t   t", "     tit   t", "    t   t  t", "   tit   tit", "  t   t t", "  tit  t", "  t tit", "   t", ""],
    "grapple": ["      33   33", "     32     23", "     32  3  23", "      32 2 23", "       32223", "        323", "        12", "       hnb", "      hnb", "     hnb t", "    hnb t t", "   hnb t  t", "  hnb  t  t", " hnb    tt", " bb"],
}


def tool(name, head):
    """Diagonal handle from the lower left; head is painted by a function (x, y) -> colour key."""
    rows = [[" "] * 16 for _ in range(16)]
    for i in range(11 if name.endswith("sword") else 12):
        x, y = 1 + i, 14 - i
        for dx, ch in ((0, "n"), (1, "h")):
            rows[y][x + dx] = ch
        if x > 0:
            rows[y][x - 1] = "b" if rows[y][x - 1] == " " else rows[y][x - 1]
    for y in range(16):
        for x in range(16):
            k = head(x, y)
            if k:
                rows[y][x] = k
    SPRITES[name] = ["".join(r) for r in rows]


def sword(x, y):
    along, side = x - y, x + y - 15
    if along in (-5, -4) and abs(side) < 5:
        return "o" if abs(side) > 3 else "d" if along == -5 else "m"
    if along > -4 and abs(side) <= 2 and x < 16 and y >= 0:
        return {0: "w", -1: "l", 1: "m", -2: "o", 2: "o"}[side]


def pick(x, y):
    r = math.hypot(x - 2.5, y - 13.5)
    if 10.4 < r < 13.4 and x - y > -5 and y < 12 and x > 3:
        return "o" if r < 11.1 or r > 12.7 else "w" if r > 12.1 else "m"


def axe(x, y):
    a, b = x - y, x + y
    if 3 <= a <= 10 and 7 <= b <= 15 and (b > 8 or 4 < a < 9):
        return "o" if a in (3, 10) or b in (7, 8) else "w" if b == 9 else "l" if b < 12 else "m" if b < 14 else "d"


def cleaver(x, y):
    along, side = x - y, x + y - 15
    if along in (-5, -4) and abs(side) < 5:
        return "e" if abs(side) > 3 else "t"
    if along > -4:
        # A broad dark blade with a saw back and a glowing edge.
        if side in (3, 4) and (along // 2) % 3 != 0 and along < 11:
            return "1"
        if -4 <= side <= 2 and not (side < -2 and along > 9):
            return "w" if side == -3 else "m" if side == -4 else "l" if side == -2 and along % 4 == 0 else "2" if side in (-2, -1) else "1"


for n, f in (("amberite_sword", sword), ("amberite_pickaxe", pick), ("amberite_axe", axe), ("abyss_cleaver", cleaver)):
    tool(n, f)

A = {"helmet": ["", "       oo", "      owlo", "    ooolmooo", "   owllomollmo", "  owllmomommmdo", "  olmmmomommddo", "  oooooooooooo", "  q1ww11ww11rq", "  q1lm11lm11rq", "  qsoooqqooorq", "  olmo    omdo", "  olmo    omdo", "   oo      oo"],
     "chestplate": ["", "  ooo      ooo", " owllo    olmmo", " olmmoqqqqommdo", " oomdollllomdoo", "  qoolmwwmlooq", "  qsolwllwmdrq", "   qolmwwmdoq", "   qsolmmdorq", "   qssooooorq", "   qqbbllbbqq", "   qsmmqqmdrq", "   qsmdqqddrq", "   qssrqqrrrq", "    qqqqqqqq"],
     "leggings": ["", "   qqqqqqqqqq", "   bbbollobbb", "   qmlsqqsmdq", "   qmlsqqsmdq", "   qmmsqqsddq", "   qssq  qsrq", "   olwo  olmo", "   olmo  omdo", "   qooq  qooq", "   qsuq  qsrq", "   qssq  qrrq", "   qqqq  qqqq"],
     "boots": ["", "", "", "", "   qqqq  qqqq", "   qssq  qsrq", "   olwo  olmo", "   olmo  omdo", "   olmo  omdo", "   qooq  qooq", "  qssrq  qssrq", " ollmsq  qrlmmo", " olmmdo  olmmdo", " tttttt  tttttt"]}
for k, v in A.items():
    SPRITES[f"pathfinder_{k}"] = v


def armour_layers(name="pathfinder"):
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


def blocks():
    v = noise("rock", 16, 16, 4) * 0.7 + noise("rock2", 16, 16, 2) * 0.3
    stones = {"amberite_ore": [(104, 104, 104), (116, 116, 116), (127, 127, 127), (137, 137, 137)],
              "deepslate_amberite_ore": [(56, 56, 60), (68, 68, 73), (80, 80, 84), (92, 92, 96)]}
    for name, colors in stones.items():
        px = ramp(v, colors)
        r = rng("vein")
        for cx, cy, n in ((4, 4, 7), (11, 3, 5), (7, 10, 8), (13, 12, 6), (2, 12, 4)):
            for _ in range(n):
                x, y = (cx + r.integers(-1, 2)) % 16, (cy + r.integers(-1, 2)) % 16
                px[y, x] = AMBER["dmlw"[r.integers(0, 4)]]
                px[(y + 1) % 16, x] = np.minimum(px[(y + 1) % 16, x], (130, 70, 30))
        block_texture(name, px)
    px = ramp(noise("amb", 16, 16, 4), [AMBER["d"], AMBER["m"], AMBER["m"], AMBER["l"]])
    px[0], px[:, 0], px[15], px[:, 15] = AMBER["l"], AMBER["l"], AMBER["o"], AMBER["o"]
    px[4:12, 4], px[4, 4:12], px[4:12, 11], px[11, 4:12] = AMBER["d"], AMBER["d"], AMBER["l"], AMBER["l"]
    block_texture("amberite_block", px)
    px = ramp(noise("bas", 16, 16, 2), [(50, 50, 56), (62, 62, 68), (74, 74, 80), (84, 84, 90)])
    for line in ([(0, 5), (2, 6), (4, 5), (6, 7), (8, 9), (9, 11), (11, 12), (13, 15)], [(6, 7), (8, 5), (10, 4), (12, 2), (15, 1)], [(4, 5), (3, 9), (4, 12), (2, 15)]):
        for (x0, y0), (x1, y1) in zip(line, line[1:]):
            for t in np.linspace(0, 1, 8):
                x, y = int(round(x0 + (x1 - x0) * t)), int(round(y0 + (y1 - y0) * t))
                px[y, x] = (20, 19, 22)
                if y < 15:
                    px[y + 1, x] = (104, 104, 110)
    block_texture("crumbling_basalt", px)
    v = noise("ash", 16, 16, 4) * 0.5 + noise("ash2", 16, 16, 2) * 0.5
    ash = ramp(v, [(52, 47, 47), (64, 58, 57), (76, 69, 67), (90, 82, 79)])
    ash[rng("ashes").random((16, 16)) > 0.955] = (128, 118, 112)
    block_texture("ash_block", ash)
    base = ramp(noise("vent", 16, 16, 4) * 0.6 + noise("vent2", 16, 16, 2) * 0.4, [(34, 31, 35), (44, 40, 45), (56, 51, 56), (68, 62, 66)])
    block_texture("fire_vent_side", base)
    top = base.copy()
    for y in range(16):
        for x in range(16):
            a = math.atan2(y - 7.5, x - 7.5)
            r = math.hypot(x - 7.5, y - 7.5) + 1.1 * math.sin(a * 5 + 1)
            if r < 5.2:
                top[y, x] = (24, 12, 10) if r > 4.2 else (150, 44, 14) if r > 3.1 else (240, 122, 26) if r > 1.8 else (255, 214, 110)
    block_texture("fire_vent_top", top)
    pale = ramp(noise("steam", 16, 16, 4) * 0.6 + noise("steam2", 16, 16, 2) * 0.4, [(206, 200, 184), (218, 213, 198), (228, 224, 211), (238, 235, 225)])
    block_texture("steam_vent_side", pale)
    top = pale.copy()
    for cx, cy, size in ((5, 5, 2.2), (11, 9, 2.6), (5, 12, 1.5), (12, 3, 1.3)):
        for y in range(16):
            for x in range(16):
                r = math.hypot(x - cx, y - cy)
                if r < size + 0.8:
                    top[y, x] = (176, 160, 130) if r > size else (52, 84, 88)
    block_texture("steam_vent_top", top)
    for n in ("fire_vent", "steam_vent"):
        model("block", n, {"parent": "minecraft:block/cube_top", "textures": {"top": f"{L}block/{n}_top", "side": f"{L}block/{n}_side"}})
        model("item", n, {"parent": f"{L}block/{n}"})
    blockstate("fire_vent", {"variants": {"": {"model": f"{L}block/fire_vent"}}})
    blockstate("steam_vent", {"variants": {"": {"model": f"{L}block/steam_vent"}}})
    clear = np.full((16, 16, 3), (196, 226, 246), float)
    alpha = 78 + 34 * noise("clear", 16, 16, 4)
    for x0, y0, n in ((1, 6, 5), (3, 6, 2), (9, 14, 5), (12, 3, 2)):
        for i in range(n):
            clear[y0 - i, x0 + i], alpha[y0 - i, x0 + i] = (250, 254, 255), 190
    block_texture("clear_ice", clear, alpha)
    for n in ("amberite_ore", "deepslate_amberite_ore", "amberite_block", "crumbling_basalt", "ash_block", "clear_ice"):
        blockstate(n, {"variants": {"": {"model": f"{L}block/{n}"}}})
        model("block", n, {"parent": "minecraft:block/cube_all", "textures": {"all": f"{L}block/{n}"}})
        model("item", n, {"parent": f"{L}block/{n}"})


MARKS = {
    # Icons of the map, 8x8.
    "entrance": ["..1111..", ".1wwww1.", "1wbbbbw1", "1wb11bw1", "1wb11bw1", "1wbbbbw1", ".1wwww1.", "..1111.."],
    "lakes": ["........", ".11..11.", "1bb11bb1", "bccbbccb", ".11..11.", "1bb11bb1", "bccbbccb", "........"],
    "sinkhole": ["..1111..", ".1bbbb1.", "1bccccb1", "1bc11cb1", "1bc1ccb1", "1bcc1111", ".1bbbbb1", "..11111."],
    "sea_spring": ["...11...", "..1cc1..", ".1cwwc1.", "11cwwc11", ".1bccb1.", ".1bccb1.", "1bbccbb1", "11111111"],
    "sea_camp": ["...11...", "..1oo1..", "..1oo1..", ".1o11o1.", ".1o11o1.", "1oo11oo1", "1oo11oo1", "11111111"],
    "sea_wreck": ["..1.....", "..11..1.", "..1w1.1.", "..1ww11.", "1.11111.", "111nnnn1", ".1nnn1n1", "..11111."],
    "sea_lair": ["11111111", "1w1ww1w1", "11r11r11", "1rrrrrr1", "1rrrrrr1", "11r11r11", "1w1ww1w1", "11111111"],
    "sea_graveyard": [".111111.", "1wwwwww1", "1w1ww1w1", "1w1ww1w1", "1wwwwww1", ".1w11w1.", ".1w1w11.", ".11111.."],
    "sea_thicket": ["..1111..", ".1cccc1.", "1cwccwc1", "1cccccc1", "11111111", "..1ww1..", "..1ww1..", "..1111.."],
    "leaning_stones": [".....11.", "..11.1s1", ".1s1.1s1", ".1s11ss1", "1ss11s1.", "1s1.1s1.", "1s111ss1", "11111111"],
    "nest": ["........", "..1111..", ".1wwww1.", ".1wwsw1.", "11wwww11", "1nnnnnn1", "1n1nn1n1", ".111111."],
    "lava_lake": ["...11...", "..1oo1..", "..1yo1..", ".1soos1.", ".1ssos1.", "1ssooss1", "1soyoos1", "11111111"],
    "arena": ["1......1", "11....11", "1s1111s1", ".1roor1.", ".1oyyo1.", "1s1oo1s1", "1ss11ss1", ".11..11."],
    "chasm": ["1111..11", "1ss1.1s1", "1s1..1s1", "1s1.1ss1", "1ss1.1s1", "11s1.1s1", ".1s1.111", ".111...."],
    "bone_maze": ["11111111", "1wwwwww1", "1w1111w1", "1w1ww1w1", "1w1w11w1", "1w1wwww1", "1w111111", "111....."],
    "rootmaw": ["1.1..1.1", "1p1111p1", "1ppppp1.", ".1pyyp1.", ".1ppp11.", "..1g1...", ".1gg1...", ".1111..."],
    "ship": ["...1....", "...1w1..", "...1ww1.", "...1www1", "1111111.", "1nnnnnn1", ".1nnnn1.", "..1111.."],
    "station": ["...11...", "..1nn1..", ".1nnnn1.", "1nnnnnn1", "11wwww11", ".1w11w1.", ".1w11w1.", ".111111."],
    "shrine": ["11111111", "1cccccc1", "11111111", ".1b..b1.", ".1byyb1.", ".1byyb1.", "11111111", "1cccccc1"],
}
INKS = {"1": (34, 24, 18), "w": (240, 236, 220), "b": (70, 130, 200), "c": (150, 205, 235), "s": (128, 122, 116), "n": (146, 98, 56), "o": (240, 120, 30), "y": (255, 214, 90),
        "r": (170, 44, 30), "p": (176, 52, 92), "g": (84, 128, 52)}


def map_icons():
    for n, rows in MARKS.items():
        c = Canvas(8, 8)
        for y, row in enumerate(rows):
            for x, ch in enumerate(row):
                if ch in INKS:
                    c.put(x, y, INKS[ch])
        save(f"{ASSETS}/textures/map/decorations/{n}.png", c.rgb, c.a)


def book_gui():
    px = np.zeros((256, 512, 4))
    r = np.random.default_rng(3)
    w, h = 292, 200
    px[0:h, 0:w] = (58, 38, 24, 255)
    px[2:h - 2, 2:w - 2] = (104, 72, 44, 255)
    px[3:h - 3, 3:w - 3, :3] *= (0.9 + 0.14 * r.random((h - 6, w - 6)))[..., None]
    for x0, x1 in ((8, w // 2), (w // 2, w - 8)):
        for x in range(x0, x1):
            d = min(1, abs(x - w / 2) / 26)
            edge = min(1, min(x - 7, w - 8 - x) / 10)
            tone = (0.76 + 0.24 * d ** 0.6) * (0.9 + 0.1 * edge)
            px[7:h - 7, x, :3] = np.array((240, 224, 188)) * tone * (0.975 + 0.035 * r.random((h - 14, 1)))
            px[7:h - 7, x, 3] = 255
    px[7:h - 7, w // 2 - 1:w // 2 + 1, :3] = (120, 92, 60)
    for _ in range(26):
        cx, cy, rad = r.integers(14, w - 14), r.integers(12, h - 12), r.uniform(1, 5)
        for y in range(int(cy - rad), int(cy + rad) + 1):
            for x in range(int(cx - rad), int(cx + rad) + 1):
                if math.hypot(x - cx, y - cy) < rad and 8 < y < h - 8 and 9 < x < w - 9:
                    px[y, x, :3] *= 0.955
    for cx, cy in ((4, 4), (w - 13, 4), (4, h - 13), (w - 13, h - 13)):
        for y in range(9):
            for x in range(9):
                if abs(x - 4) + abs(y - 4) <= 4:
                    px[cy + y, cx + x] = (*(AMBER["o"] if abs(x - 4) + abs(y - 4) == 4 else AMBER["l"] if x + y < 8 else AMBER["m"]), 255)
    save(f"{ASSETS}/textures/gui/guide.png", px[..., :3], px[..., 3])


# ---- data ----------------------------------------------------------------------------------------------------

def count(a, b):
    return {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": a, "max": b}}


def entry(name, weight=1, a=1, b=1, extra=None):
    return {"type": "minecraft:item", "name": name if ":" in name else L + name, "weight": weight, "functions": ([count(a, b)] if b > 1 else []) + (extra or [])}


ENCHANT = [{"function": "minecraft:enchant_with_levels", "levels": {"type": "minecraft:uniform", "min": 20, "max": 34}, "options": "#minecraft:on_random_loot"}]


def pool(rolls, *entries, chance=None):
    p = {"rolls": rolls if isinstance(rolls, int) else {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]}, "entries": list(entries)}
    if chance:
        p["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
    return p


def loot():
    def chest(name, *pools):
        dump(f"{DATA}/lostworld/loot_table/chests/{name}.json", {"type": "minecraft:chest", "pools": list(pools)})

    chest("explorer_camp", pool((4, 7), entry(M + "torch", 10, 4, 12), entry(M + "bread", 8, 2, 5), entry("cooked_dino_meat", 8, 1, 3), entry(M + "rope" if False else M + "lead", 4),
                                entry(M + "arrow", 7, 6, 16), entry(M + "iron_ingot", 7, 2, 6), entry("raw_amberite", 6, 1, 3), entry(M + "map", 3), entry(M + "compass", 3), entry("dino_hide", 5, 1, 4)),
          pool(1, entry("spore_bomb", 5, 2, 5), entry(M + "golden_apple", 2), entry("grapple", 1), entry("rope_hook", 3), entry(M + "iron_pickaxe", 3, 1, 1, ENCHANT)))
    chest("bone_maze", pool((4, 6), entry(M + "bone", 8, 3, 9), entry("raw_amberite", 9, 2, 6), entry(M + "gold_ingot", 7, 2, 7), entry(M + "diamond", 4, 1, 3), entry(M + "ender_pearl", 5, 1, 3), entry(M + "experience_bottle", 6, 3, 8)),
          pool(1, entry("amberite_sword", 3, 1, 1, ENCHANT), entry("amberite_pickaxe", 3, 1, 1, ENCHANT), entry("grapple", 3), entry(M + "enchanted_golden_apple", 1), entry(M + "book", 4, 1, 1, ENCHANT)),
          pool(1, entry(M + "music_disc_otherside", 1), entry(M + "netherite_scrap", 2), entry(M + "totem_of_undying", 1), chance=0.22))
    chest("lava_hoard", pool((4, 7), entry(M + "gold_ingot", 9, 3, 9), entry("amberite_ingot", 8, 1, 4), entry(M + "obsidian", 6, 3, 8), entry(M + "magma_cream", 5, 2, 5), entry(M + "blaze_rod", 4, 1, 3), entry(M + "diamond", 5, 1, 4)),
          pool(1, entry(M + "netherite_scrap", 2), entry("amberite_axe", 3, 1, 1, ENCHANT), entry(M + "ancient_debris", 1)))
    chest("ashfang_hoard", pool((5, 8), entry("amberite_ingot", 9, 2, 6), entry(M + "diamond", 7, 2, 5), entry(M + "gold_block", 4, 1, 3), entry(M + "experience_bottle", 6, 5, 12), entry(M + "emerald", 6, 4, 10)),
          pool(1, entry(M + "netherite_ingot", 1), entry(M + "netherite_scrap", 3, 1, 2), entry(M + "enchanted_golden_apple", 1), entry("amberite_axe", 3, 1, 1, ENCHANT)))
    # Only here: the sword that can be forged further. The chest rises after Ashfang's death.
    chest("ashfang_treasure", pool(1, entry("abyss_cleaver")), pool(1, entry("amberite_block", 1, 2, 3)), pool((3, 5), entry(M + "diamond", 7, 3, 7), entry(M + "gold_block", 4, 2, 4), entry(M + "emerald", 6, 6, 14), entry(M + "experience_bottle", 6, 8, 16)),
          pool(1, entry(M + "netherite_ingot", 2, 1, 2), entry(M + "totem_of_undying", 2), entry(M + "enchanted_golden_apple", 1)))
    cache = (pool((4, 6), entry(M + "torch", 9, 6, 16), entry(M + "cooked_beef", 8, 2, 6), entry(M + "leather_boots", 4, 1, 1, ENCHANT), entry(M + "iron_ingot", 7, 2, 6), entry(M + "ladder", 6, 6, 14), entry(M + "coal", 8, 4, 10)),)
    chest("glacier_entrance", pool(1, entry("cavern_map")), *cache)
    chest("glacier_station", pool(1, entry("cavern_map", 1), entry(M + "spyglass", 1), entry(M + "book", 2, 2, 5)), *cache, pool((1, 2), entry("raw_amberite", 4, 1, 4), entry("spore_bomb", 4, 1, 4), entry(M + "golden_apple", 2), entry(M + "iron_pickaxe", 3, 1, 1, ENCHANT)))
    chest("frozen_ship", pool((5, 8), entry(M + "gold_ingot", 8, 3, 9), entry(M + "emerald", 7, 2, 7), entry(M + "iron_ingot", 8, 3, 8), entry(M + "lapis_lazuli", 5, 4, 10), entry(M + "salmon", 5, 2, 6), entry(M + "string", 4, 2, 6), entry(M + "diamond", 3, 1, 3), entry("amberite_ingot", 4, 1, 3)),
          pool(1, entry(M + "trident", 1), entry("grapple", 2), entry(M + "crossbow", 4, 1, 1, ENCHANT), entry(M + "spyglass", 3), entry(M + "heart_of_the_sea", 1)))
    chest("ice_shrine", pool((3, 5), entry(M + "diamond", 7, 1, 4), entry("amberite_ingot", 8, 2, 5), entry(M + "experience_bottle", 6, 4, 10), entry(M + "blue_ice", 6, 4, 12), entry(M + "amethyst_shard", 5, 3, 8)),
          pool(1, entry(M + "book", 5, 1, 1, ENCHANT), entry(M + "totem_of_undying", 1), entry(M + "enchanted_golden_apple", 1), entry("amberite_sword", 2, 1, 1, ENCHANT)))
    chest("glacier_cache", pool((4, 6), entry(M + "torch", 9, 6, 16), entry(M + "cooked_beef", 8, 2, 6), entry(M + "leather_boots", 4, 1, 1, ENCHANT), entry(M + "iron_ingot", 7, 2, 6), entry(M + "ladder", 6, 6, 14), entry(M + "coal", 8, 4, 10)),
          pool(1, entry("spore_bomb", 4, 1, 3), entry(M + "spyglass", 3), entry(M + "iron_sword", 4, 1, 1, ENCHANT)))

    def mob(name, *pools):
        dump(f"{DATA}/lostworld/loot_table/entities/{name}.json", {"type": "minecraft:entity", "pools": list(pools)})

    smelt = [{"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}]}]
    for n, meat, hide in (("brachiosaurus", (6, 12), (4, 8)), ("triceratops", (3, 6), (3, 5)), ("ankylosaurus", (3, 6), (3, 6)), ("pachycephalosaurus", (1, 3), (1, 2)),
                          ("tyrannosaur", (4, 7), (3, 6)), ("baryonyx", (2, 5), (2, 4)), ("dilophosaurus", (1, 2), (1, 2)), ("mammoth", (4, 8), (4, 7)), ("pteranodon", (1, 2), (0, 1)),
                          ("diplodocus", (6, 11), (4, 8)), ("stegosaurus", (3, 6), (3, 5)), ("kentrosaurus", (2, 4), (1, 3)), ("iguanodon", (3, 6), (2, 4)), ("guanlong", (1, 2), (1, 2)),
                          ("dakotaraptor", (1, 3), (1, 2)), ("troodon", (0, 1), (0, 1)), ("archaeopteryx", (0, 1), (0, 1))):
        pools = [pool(1, entry("dino_meat", 1, meat[0], max(2, meat[1]), extra=smelt)), pool(1, entry("dino_hide", 1, hide[0], max(2, hide[1])))]
        if n in ("troodon", "archaeopteryx", "dakotaraptor", "guanlong"):
            pools.append(pool(1, entry(M + "feather", 1, 1, 3)))
        if n in ("tyrannosaur", "baryonyx", "triceratops", "mammoth", "diplodocus", "stegosaurus", "kentrosaurus"):
            pools.append(pool(1, entry(M + "bone", 1, 2, 5)))
        mob(n, *pools)
    mob("ashfang", pool(1, entry("smoldering_fang")), pool(1, entry("amberite_ingot", 1, 5, 10)), pool(1, entry("dino_hide", 1, 6, 12)), pool(1, entry(M + "diamond", 1, 3, 7)))
    mob("moss_matriarch", pool(2, entry("matriarch_heart")), pool(1, entry("dino_hide", 1, 10, 18)), pool(1, entry(M + "moss_block", 1, 8, 20)), pool(1, entry(M + "glow_berries", 1, 6, 14)))
    mob("rootmaw", pool(1, entry("rootmaw_bulb", 1, 3, 4)), pool(1, entry("spore_bomb", 1, 6, 12)), pool(1, entry("raw_amberite", 1, 5, 11)))
    for n in ("amberite_ore", "deepslate_amberite_ore"):
        silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
        dump(f"{DATA}/lostworld/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": L + n, "conditions": [silk]},
            {"type": "minecraft:item", "name": L + "raw_amberite", "functions": [{"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"}, {"function": "minecraft:explosion_decay"}]}]}]}]})
    for n in ("amberite_block", "crumbling_basalt", "ash_block", "fire_vent", "steam_vent"):
        dump(f"{DATA}/lostworld/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": L + n}]}]})
    dump(f"{DATA}/lostworld/loot_table/grant_guide.json", {"type": "minecraft:advancement_reward", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": L + "guide_book"}]}]})
    import depths
    more = dict(depths.TAGS)
    tag = lambda path, *v: dump(f"{DATA}/minecraft/tags/{path}.json", {"values": [x if ":" in x else L + x for x in (*v, *more.pop(path, ()))]})
    tag("block/mineable/pickaxe", "ancient_ice", "ancient_ice_slab", "sunlit_ice", "sunbeam_ice", "dino_egg", "amberite_ore", "deepslate_amberite_ore", "amberite_block", "crumbling_basalt", "fire_vent", "steam_vent", "clear_ice")
    tag("block/mineable/shovel", "ash_block")
    dump(f"{DATA}/lostworld/tags/block/foliage.json", {"values": ["#minecraft:leaves", L + "fern_trunk", L + "giant_fern", M + "brown_mushroom_block", M + "red_mushroom_block", M + "mushroom_stem", M + "vine", M + "cave_vines", M + "cave_vines_plant",
        M + "moss_carpet", M + "flowering_azalea", M + "azalea", M + "big_dripleaf", M + "big_dripleaf_stem", M + "lily_pad", M + "mangrove_roots", M + "stripped_jungle_log", M + "bamboo", M + "snow", M + "powder_snow", M + "dead_bush", *(L + x for x in depths.FOLIAGE)]})
    tag("block/mineable/axe", "fern_trunk")
    # Sawn like jungle and spruce: planks, fuel and everything else that takes logs.
    for kind in ("block", "item"):
        tag(f"{kind}/jungle_logs", "ancient_log", "ancient_wood")
        tag(f"{kind}/spruce_logs", "withered_wood")
        tag(f"{kind}/leaves", "ancient_leaves", "fern_fronds")
    for n in ("ancient_leaves", "fern_fronds"):
        dump(f"{DATA}/lostworld/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": L + n, "conditions": [{"condition": "minecraft:any_of", "terms": [silk, {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}}]}]},
            {"type": "minecraft:item", "name": "minecraft:stick", "conditions": [{"condition": "minecraft:random_chance", "chance": 0.06}]}]}]}]})
    tag("block/needs_diamond_tool", "amberite_ore", "deepslate_amberite_ore")
    tag("item/swords", "amberite_sword", "abyss_cleaver")
    tag("item/pickaxes", "amberite_pickaxe")
    tag("item/axes", "amberite_axe")
    tag("item/enchantable/durability", "grapple", "rope_hook")
    for slot, n in (("head", "helmet"), ("chest", "chestplate"), ("leg", "leggings"), ("foot", "boots")):
        tag(f"item/{slot}_armor", f"pathfinder_{n}")
    tag("item/meat", "dino_meat", "cooked_dino_meat")
    for path in list(more):
        tag(path)


def recipes():
    it = lambda n: {"item": n if ":" in n else L + n}

    def shaped(name, pattern, key, n=1, category="equipment"):
        dump(f"{DATA}/lostworld/recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": category, "pattern": pattern, "key": {k: it(v) for k, v in key.items()}, "result": {"id": L + name, "count": n}})

    import depths
    depths.recipes(shaped)
    a, s, h = "amberite_ingot", M + "stick", "dino_hide"
    shaped("amberite_sword", ["A", "A", "S"], {"A": a, "S": s})
    shaped("amberite_pickaxe", ["AAA", " S ", " S "], {"A": a, "S": s})
    shaped("amberite_axe", ["AA", "AS", " S"], {"A": a, "S": s})
    dump(f"{DATA}/lostworld/recipe/cleaver_upgrade.json", {"type": L + "cleaver_upgrade", "category": "equipment"})
    shaped("rope_hook", ["AI", "IC", " L"], {"A": a, "I": M + "iron_ingot", "C": M + "chain", "L": M + "lead"})
    shaped("grapple", ["AIA", " B ", " C "], {"A": a, "I": M + "iron_ingot", "B": "rootmaw_bulb", "C": M + "chain"})
    shaped("spore_bomb", [" S ", "MGM", " M "], {"S": M + "string", "M": M + "moss_block", "G": M + "gunpowder"}, 3, "misc")
    shaped("pathfinder_helmet", ["HHH", "AGA"], {"H": h, "A": a, "G": M + "glass_pane"})
    shaped("pathfinder_chestplate", ["H H", "AMA", "HHH"], {"H": h, "A": a, "M": "matriarch_heart"})
    shaped("pathfinder_leggings", ["HHH", "A A", "H H"], {"H": h, "A": a})
    shaped("pathfinder_boots", ["A A", "H H"], {"H": h, "A": a})
    shaped("amberite_block", ["AAA", "AAA", "AAA"], {"A": a}, 1, "building")
    dump(f"{DATA}/lostworld/recipe/amberite_ingot_from_block.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [it("amberite_block")], "result": {"id": L + a, "count": 9}})
    dump(f"{DATA}/lostworld/recipe/guide_book.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [it(M + "book"), it(M + "bone")], "result": {"id": L + "guide_book", "count": 1}})
    dump(f"{DATA}/lostworld/recipe/cavern_map.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [it(M + "map"), it(M + "bone")], "result": {"id": L + "cavern_map", "count": 1}})
    for kind, time in (("smelting", 200), ("blasting", 100)):
        dump(f"{DATA}/lostworld/recipe/amberite_ingot_{kind}.json", {"type": M + kind, "category": "misc", "ingredient": it("raw_amberite"), "result": {"id": L + a}, "experience": 1.2, "cookingtime": time})
    for kind, time in (("smelting", 200), ("smoking", 100), ("campfire_cooking", 600)):
        dump(f"{DATA}/lostworld/recipe/cooked_dino_meat_{kind}.json", {"type": M + kind, "category": "food", "ingredient": it("dino_meat"), "result": {"id": L + "cooked_dino_meat"}, "experience": 0.4, "cookingtime": time})


ADVANCEMENTS = {
    # id: parent, icon, frame, criterion, (title, text) en, ru
    "root": (None, "dino_egg", "task", {"trigger": "minecraft:location", "conditions": {"player": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"location": {"biomes": "#" + L + "cavern"}}}]}},
             ("Under the Ice", "Find the world beneath the glacier"), ("Под ледником", "Найдите мир под ледником")),
    "amberite": ("root", "amberite_ingot", "task", {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": L + "amberite_ingot"}]}},
                 ("Warm Metal", "Smelt an amberite ingot"), ("Тёплый металл", "Выплавьте слиток янтарита")),
    "map": ("root", "cavern_map", "task", {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": L + "cavern_map"}]}},
            ("Cartographer", "Get hold of a map of The Era Below"), ("Картограф", "Раздобудьте карту The Era Below")),
    "matriarch": ("root", "matriarch_heart", "goal", ("moss_matriarch",), ("Garden Gone Quiet", "Defeat the Moss Matriarch"), ("Сад затих", "Победите Моховую Матриарх")),
    "rootmaw": ("root", "rootmaw_bulb", "goal", ("rootmaw",), ("Weeding", "Uproot the Rootmaw"), ("Прополка", "Выкорчуйте Корнеглота")),
    "ashfang": ("amberite", "smoldering_fang", "challenge", ("ashfang",), ("The Ember Goes Out", "Defeat Ashfang"), ("Уголь погас", "Победите Пеплозуба")),
    "cleaver": ("ashfang", "abyss_cleaver", "challenge", {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": L + "abyss_cleaver"}]}},
                ("Buried Fire", "Take the Abyss Cleaver from the hidden hoard"), ("Погребённый огонь", "Достаньте Тесак бездны из потайного клада")),
    "cleaver_full": ("cleaver", "abyss_cleaver", "challenge", {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": L + "abyss_cleaver", "components": {L + "forged": 5}}]}},
                ("Nothing Left to Add", "Forge the Abyss Cleaver to its fifth level"), ("Больше некуда", "Улучшите Тесак бездны до пятого уровня")),
    "rider": ("root", "pteranodon_spawn_egg", "goal", {"trigger": "minecraft:started_riding", "conditions": {"player": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"vehicle": {"type": L + "pteranodon"}}}]}},
                ("Cleared for Take-off", "Ride a pteranodon"), ("Разрешаю взлёт", "Оседлайте птеранодона")),
    "pathfinder": ("matriarch", "pathfinder_chestplate", "challenge", {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": L + f"pathfinder_{p}"} for p in ("helmet", "chestplate", "leggings", "boots")]}},
                   ("Dressed for the Depths", "Collect the full Pathfinder set"), ("Одет для глубин", "Соберите полный комплект Следопыта")),
}

NAMES = {
    "block": {
        "ancient_ice": ("Ancient Ice", "Древний лёд"), "ancient_ice_slab": ("Ancient Ice Slab", "Плита из древнего льда"), "sunlit_ice": ("Sunlit Ice", "Солнечный лёд"),
        "sunbeam_ice": ("Sunbeam Ice", "Лучистый лёд"), "ancient_log": ("Ancient Log", "Древнее бревно"), "ancient_wood": ("Ancient Wood", "Древняя древесина"), "withered_wood": ("Withered Wood", "Сухостой"),
        "ancient_leaves": ("Ancient Leaves", "Древняя листва"), "fern_fronds": ("Tree Fern Fronds", "Вайи древовидного папоротника"), "fern_trunk": ("Tree Fern Trunk", "Ствол древовидного папоротника"), "giant_fern": ("Giant Fern", "Гигантский папоротник"),
        "horsetail": ("Horsetail", "Хвощ"), "dawn_bloom": ("Dawn Bloom", "Цветок зари"), "snapper_plant": ("Snapper Plant", "Хищное растение"), "dino_egg": ("Dinosaur Egg", "Яйцо динозавра"),
        "laughing_gas": ("Spore Fog", "Споровый туман"), "amberite_ore": ("Amberite Ore", "Янтаритовая руда"), "deepslate_amberite_ore": ("Deepslate Amberite Ore", "Глубинносланцевая янтаритовая руда"),
        "amberite_block": ("Block of Amberite", "Янтаритовый блок"), "crumbling_basalt": ("Crumbling Basalt", "Осыпающийся базальт"),
        "ash_block": ("Ash", "Пепел"), "fire_vent": ("Fire Vent", "Огненное жерло"), "steam_vent": ("Steam Vent", "Паровая отдушина"), "clear_ice": ("Clear Ice", "Прозрачный лёд")},
    "item": {
        "raw_amberite": ("Raw Amberite", "Необработанный янтарит"), "amberite_ingot": ("Amberite Ingot", "Слиток янтарита"), "dino_hide": ("Dinosaur Hide", "Шкура динозавра"),
        "dino_meat": ("Raw Dinosaur Meat", "Сырое мясо динозавра"), "cooked_dino_meat": ("Dinosaur Steak", "Жареное мясо динозавра"), "smoldering_fang": ("Smoldering Fang", "Тлеющий клык"),
        "matriarch_heart": ("Matriarch's Heart", "Сердце Матриарха"), "rootmaw_bulb": ("Rootmaw Bulb", "Луковица Корнеглота"), "amberite_sword": ("Amberite Sword", "Янтаритовый меч"),
        "amberite_pickaxe": ("Amberite Pickaxe", "Янтаритовая кирка"), "amberite_axe": ("Amberite Axe", "Янтаритовый топор"), "abyss_cleaver": ("Abyss Cleaver", "Тесак бездны"),
        "abyss_cleaver.tip": ("Burns, wounds dinosaurs deeper. Use: a fan of embers", "Поджигает, сильнее ранит динозавров. ПКМ: веер углей"), "grapple": ("Grappling Hook", "Крюк-кошка"),
        "grapple.tip": ("Use on rock up to 36 blocks away", "ПКМ по скале до 36 блоков"), "grapple.catch": ("Also catches pteranodons", "Ловит и птеранодонов"),
        "abyss_cleaver.level": ("Level %s of %s", "Уровень %s из %s"), "abyss_cleaver.next": ("Next level: craft together with %s", "Следующий уровень: в верстак вместе с «%s»"), "abyss_cleaver.full": ("Fully forged", "Улучшен до предела"),
        "rope_hook": ("Rope Hook", "Крюк-тарзанка"), "rope_hook.tip": ("Use: hang on a rope up to 48 blocks long, use again to let go", "ПКМ: повиснуть на верёвке до 48 блоков, ещё раз ПКМ: отцепиться"),
        "rope_hook.keys": ("Move keys swing, Jump pulls up, Sneak lets down", "WASD раскачивает, прыжок подтягивает, присед опускает"), "spore_bomb": ("Spore Bomb", "Споровая бомба"), "guide_book": ("Field Journal", "Полевой дневник"),
        "cavern_map": ("Map of The Era Below", "Карта The Era Below"), "cavern_map.blank": ("Use: draws the nearest cavern of The Era Below", "ПКМ: нанести ближайшую пещеру The Era Below"), "cavern_map.open": ("Use: unfold", "ПКМ: развернуть"),
        "cavern_map.nowhere": ("The Era Below does not exist in this dimension", "В этом измерении нет The Era Below"), "cavern_map.distance": ("%s: %s blocks", "%s: %s м"), "cavern_map.arrived": ("You are here: %s", "Вы на месте: %s"),
        "cavern_map.hint": ("Click a place to follow it, click again to stop", "Щёлкните место, чтобы идти к нему. Ещё щелчок отменит"),
        "pathfinder_helmet": ("Pathfinder Hood", "Капюшон Следопыта"), "pathfinder_chestplate": ("Pathfinder Coat", "Куртка Следопыта"), "pathfinder_leggings": ("Pathfinder Leggings", "Штаны Следопыта"),
        "pathfinder_boots": ("Pathfinder Boots", "Сапоги Следопыта")},
    "entity": {
        "brachiosaurus": ("Brachiosaurus", "Брахиозавр"), "triceratops": ("Triceratops", "Трицератопс"), "ankylosaurus": ("Ankylosaurus", "Анкилозавр"), "pachycephalosaurus": ("Pachycephalosaurus", "Пахицефалозавр"),
        "tyrannosaur": ("Tyrannosaurus", "Тираннозавр"), "baryonyx": ("Baryonyx", "Барионикс"), "dilophosaurus": ("Dilophosaurus", "Дилофозавр"), "pteranodon": ("Pteranodon", "Птеранодон"),
        "diplodocus": ("Diplodocus", "Диплодок"), "stegosaurus": ("Stegosaurus", "Стегозавр"), "kentrosaurus": ("Kentrosaurus", "Кентрозавр"), "iguanodon": ("Iguanodon", "Игуанодон"),
        "guanlong": ("Guanlong", "Гуаньлун"), "dakotaraptor": ("Dakotaraptor", "Дакотараптор"), "troodon": ("Troodon", "Троодон"), "archaeopteryx": ("Archaeopteryx", "Археоптерикс"),
        "rope_anchor": ("Rope Hook", "Крюк-тарзанка"), "rising_chest": ("Hidden Hoard", "Потайной клад"), "hoard": ("The ground trembles...", "Земля дрожит..."),
        "stays": ("%s waits here", "%s ждёт здесь"), "follows": ("%s follows you", "%s идёт за вами"), "roams": ("%s roams free around here", "%s гуляет и летает неподалёку"), "hatched": ("%s takes you for its parent", "%s принимает вас за родителя"),
        "pteranodon.hooked": ("Caught! Feed it raw meat or fish", "Поймали! Кормите сырым мясом или рыбой"), "pteranodon.wild": ("Catch it with the grappling hook first", "Сначала поймайте его крюком-кошкой"),
        "pteranodon.meals": ("It is getting used to you: %s of %s", "Привыкает к вам: %s из %s"), "pteranodon.tame": ("Tamed! Use to ride", "Приручён! ПКМ, чтобы сесть верхом"),
        "mammoth": ("Woolly Mammoth", "Шерстистый мамонт"), "leader": ("Leader: %s", "Вожак: %s"),
        "ashfang": ("Ashfang", "Пеплозуб"), "moss_matriarch": ("Moss Matriarch", "Моховая Матриарх"), "rootmaw": ("Rootmaw", "Корнеглот"), "spore_bomb": ("Spore Bomb", "Споровая бомба")},
}

EGGS = {"brachiosaurus", "triceratops", "ankylosaurus", "pachycephalosaurus", "tyrannosaur", "baryonyx", "dilophosaurus", "pteranodon", "diplodocus", "stegosaurus", "kentrosaurus", "iguanodon", "guanlong", "dakotaraptor",
        "troodon", "archaeopteryx", "mammoth", "ashfang", "moss_matriarch", "rootmaw"}

BIOMES = {"lost_world": ("The Era Below", "The Era Below"), "misty_lakes": ("Misty Lakes", "Туманные озёра"), "leaning_stones": ("Leaning Stones", "Наклонные камни"),
          "bone_chasm": ("Bone Chasm", "Костяной каньон"), "scorched_lands": ("Scorched Lands", "Выжженные земли"), "ancient_glacier": ("Ancient Glacier", "Древний ледник")}
LANDMARKS = {"entrance": ("Way In", "Вход"), "lakes": ("Misty Lakes", "Туманные озёра"), "sinkhole": ("Sinkhole", "Провал"), "sea_spring": ("Way Back Up", "Путь наверх"), "sea_camp": ("Castaway Camp", "Лагерь выживших"),
             "sea_wreck": ("Shipwreck", "Затонувший корабль"), "sea_lair": ("Lair of the Deep Maw", "Логово Пасти"), "sea_graveyard": ("Graveyard of Giants", "Кладбище гигантов"),
             "sea_thicket": ("Spore Thicket", "Споровая чаща"), "leaning_stones": ("Leaning Stones", "Наклонные камни"), "nest": ("Great Nest", "Большое гнездо"),
             "lava_lake": ("Lava Lake", "Лавовое озеро"), "arena": ("Ring of Horns", "Кольцо рогов"), "chasm": ("Chasm", "Каньон"), "bone_maze": ("Bone Maze", "Костяной лабиринт"),
             "rootmaw": ("Rootmaw's Lair", "Логово Корнеглота"), "ship": ("Frozen Ship", "Вмёрзший корабль"), "station": ("Research Station", "Станция полярников"), "shrine": ("Ice Shrine", "Ледяное святилище")}

BEASTS = ("tyrannosaur", "baryonyx", "dilophosaurus", "dakotaraptor", "guanlong", "troodon", "brachiosaurus", "diplodocus", "triceratops", "stegosaurus", "kentrosaurus", "ankylosaurus", "iguanodon", "pachycephalosaurus", "archaeopteryx", "pteranodon", "mammoth")
T = lambda k: ["text", k]
E = lambda k: ["entity", L + k]
R = lambda *k: ["recipe", ",".join(L + x for x in k)]
I = lambda **k: ["items", ",".join(f"{L}{a}={b}" for a, b in k.items())]
GUIDE = [
    ("path", "minecraft:compass", [
        ("path_start", "minecraft:iron_pickaxe", [T("path_start.1"), T("path_start.2")]),
        ("path_amber", "amberite_ingot", [T("path_amber.1"), R("rope_hook", "amberite_pickaxe")]),
        ("path_armor", "pathfinder_helmet", [T("path_armor.1"), R("pathfinder_helmet", "pathfinder_boots")]),
        ("path_rootmaw", "rootmaw_bulb", [T("path_rootmaw.1"), R("grapple")]),
        ("path_sky", "grapple", [T("path_sky.1"), E("pteranodon")]),
        ("path_matriarch", "matriarch_heart", [T("path_matriarch.1"), R("pathfinder_chestplate", "pathfinder_leggings")]),
        ("path_ashfang", "smoldering_fang", [T("path_ashfang.1"), T("path_ashfang.2")]),
        ("path_cleaver", "abyss_cleaver", [T("path_cleaver.1"), I(amberite_block="forge.1", smoldering_fang="forge.2", rootmaw_bulb="forge.3", matriarch_heart="forge.4")])]),
    ("world", "sunlit_ice", [
        ("entrance", "ancient_ice", [T("entrance.1"), T("entrance.2")]),
        ("map", "cavern_map", [T("map.1"), R("cavern_map"), T("map.2")]),
        ("glacier", "clear_ice", [T("glacier.1"), T("glacier.2"), T("glacier.3")]),
        ("jungle", "giant_fern", [T("jungle.1"), T("jungle.2")]),
        ("chasm", "crumbling_basalt", [T("chasm.1"), T("chasm.2")]),
        ("maze", "minecraft:bone_block", [T("maze.1"), T("maze.2")]),
        ("springs", "steam_vent", [T("springs.1")]),
        ("lava", "fire_vent", [T("lava.1"), T("lava.2")]),
        ("wild", "dino_meat", [T("wild.1"), T("wild.2")]),
        ("danger", "snapper_plant", [T("danger.1"), T("danger.2")])]),
    ("animals", "dino_egg", [(n, f"{n}_spawn_egg", [T(f"{n}.1"), E(n)] + ([T("pteranodon.2"), T("pteranodon.3")] if n == "pteranodon" else [])) for n in BEASTS]
        + [("young", "dino_egg", [T("young.1"), T("young.2")])]),
    ("bosses", "smoldering_fang", [
        ("ashfang", "smoldering_fang", [T("ashfang.1"), E("ashfang"), T("ashfang.2"), T("ashfang.3")]),
        ("moss_matriarch", "matriarch_heart", [T("moss_matriarch.1"), E("moss_matriarch"), T("moss_matriarch.2")]),
        ("rootmaw", "rootmaw_bulb", [T("rootmaw.1"), E("rootmaw"), T("rootmaw.2")])]),
    ("resources", "raw_amberite", [
        ("amberite", "deepslate_amberite_ore", [T("amberite.1"), R("amberite_ingot_smelting", "amberite_block")]),
        ("prey", "dino_hide", [I(dino_hide="prey.hide", dino_meat="prey.meat", cooked_dino_meat="prey.cooked", dino_egg="prey.egg"), R("cooked_dino_meat_smelting")]),
        ("trophies", "matriarch_heart", [I(smoldering_fang="trophy.fang", matriarch_heart="trophy.heart", rootmaw_bulb="trophy.bulb")])]),
    ("gear", "abyss_cleaver", [
        ("tools", "amberite_pickaxe", [T("tools.1"), R("amberite_sword", "amberite_pickaxe"), R("amberite_axe")]),
        ("cleaver", "abyss_cleaver", [T("cleaver.1"), I(amberite_block="forge.1", smoldering_fang="forge.2", rootmaw_bulb="forge.3", matriarch_heart="forge.4")]),
        ("grapple", "grapple", [T("grapple.1"), R("grapple")]),
        ("rope", "rope_hook", [T("rope.1"), R("rope_hook")]),
        ("bombs", "spore_bomb", [T("bombs.1"), R("spore_bomb")]),
        ("armor", "pathfinder_chestplate", [T("armor.1"), R("pathfinder_helmet", "pathfinder_chestplate"), R("pathfinder_leggings", "pathfinder_boots")])]),
    ("loot", "minecraft:chest", [
        ("chests", "minecraft:chest", [T("chests.1"), T("chests.2")])]),
]

BOOK = {
    "title": ("Field Journal", "Полевой дневник"), "contents": ("Contents", "Содержание"), "articles": ("Articles", "Статьи"), "back": ("Back", "Назад"), "health": ("Health: %s", "Здоровье: %s"),
    "intro": ("Notes on the world beneath the glacier: where to go in, who lives there, what is worth taking and how to come back alive.\n\nLeft click opens, right click goes back, the wheel and the arrow keys turn pages through the whole book.",
              "Записки о мире под ледником: где войти, кто там живёт, что стоит унести и как вернуться живым.\n\nЛевая кнопка открывает, правая возвращает назад, колесо и стрелки листают всю книгу подряд."),
    "world": ("The Era Below", "The Era Below"), "world.about": ("A jungle the size of a small country, lit through a roof of ice.", "Огромные джунгли под ледяным куполом. Свет проходит сквозь лёд, поэтому внизу всегда день."),
    "animals": ("Beasts", "Звери"), "animals.about": ("Plant eaters are peaceful until one is hurt: then the herd answers. Meat eaters attack on sight, but see a crouching traveller much later.",
        "Травоядные мирны, пока не ранен один из них: тогда отвечает всё стадо. Хищники нападают сами, но крадущегося замечают гораздо позже."),
    "bosses": ("Great Beasts", "Великие звери"), "bosses.about": ("Three beasts, three trophies. Below half health each of them becomes faster and angrier.", "Три зверя и три трофея. Когда здоровья остаётся меньше половины, каждый звереет: бьёт чаще и сильнее."),
    "resources": ("Resources", "Ресурсы"), "resources.about": ("What is mined and hunted here.", "Что здесь добывают в скалах и на охоте."),
    "gear": ("Gear", "Снаряжение"), "gear.about": ("Everything that can be made from the finds of The Era Below.", "Всё, что можно сделать из находок The Era Below."),
    "loot": ("Treasure", "Сокровища"), "loot.about": ("Where chests are and what lies in them.", "Где стоят сундуки и что в них лежит."),
    "entrance": ("The Way In", "Вход"),
    "entrance.1": ("Look for a glacier where there should not be one: ice horns, blue crevasses, stripes of rubble. An avenue of ice arches leads to a round shaft ringed by huge blades of ice.",
                   "Ищите ледник там, где его быть не должно: ледяные рога, синие трещины, полосы щебня. Аллея ледяных арок ведёт к круглой шахте, окружённой огромными клинками льда."),
    "entrance.2": ("By the arches stand two chests with supplies. A spiral ramp runs down inside the shaft.\n\nCommand for the impatient:\n/locate biome the_era_below",
                   "У арок стоят два сундука с припасами. Внутри шахты вниз идёт спиральный спуск.\n\nКоманда для нетерпеливых:\n/locate biome the_era_below"),
    "jungle": ("Jungle", "Джунгли"),
    "jungle.1": ("Giant trees, tree ferns, rivers, lakes and stone towers. Herds graze in the glades, hunters keep to the thickets.", "Гигантские деревья, папоротники, реки, озёра и каменные башни. На полянах пасутся стада, в чаще держатся хищники."),
    "jungle.2": ("Look for the camps of earlier explorers: a tent, a campfire and a chest.", "Высматривайте лагеря прежних исследователей: палатка, костёр и сундук."),
    "chasm": ("The Chasm", "Каньон"),
    "chasm.1": ("A black crack across half the cavern. A rib of rock spans it at the top. The way down on foot is the ramp at its shallow end, where the rivers fall in.", "Чёрная трещина через половину пещеры. Поверху её пересекает каменный мост. Пешком вниз ведёт пологий спуск на её мелком конце, там, куда падают реки."),
    "chasm.2": ("Spore fog lies on the floor: it poisons and tires the arms. The Pathfinder Hood keeps it out.\n\nCracked basalt gives way underfoot. Cross it crouching.", "На дне лежит споровый туман: он отравляет и замедляет руки. От него спасает капюшон Следопыта.\n\nТреснувший базальт осыпается под ногами. По нему ходят крадучись."),
    "maze": ("The Bone Maze", "Костяной лабиринт"),
    "maze.1": ("Someone built walls of bone right across the chasm floor. The way through always exists.", "Кто-то сложил стены из костей поперёк дна каньона. Сквозной путь есть всегда."),
    "maze.2": ("Chests stand in the dead ends: enchanted amberite weapons, diamonds, sometimes a totem. Beyond the maze lives the Rootmaw.", "Сундуки стоят в тупиках: зачарованное янтаритовое оружие, алмазы, изредка тотем. За лабиринтом живёт Корнеглот."),
    "map": ("Map", "Карта"),
    "map.1": ("One of the chests at the entrance always holds a blank map. Use it, and it shows the whole nearest cavern with its lands and landmarks.", "В одном из сундуков у входа всегда лежит чистая карта. Нажмите ПКМ, и на ней появится весь ближайший мир The Era Below: его земли и приметные места."),
    "map.2": ("Use a drawn map to unfold it. Click a place, and an arrow with the distance will lead you there. Click it again to stop.\n\nThe same with a command:\n/locate biome the_era_below lava_lake", "Нарисованную карту ПКМ разворачивает на весь экран. Щёлкните место, и к нему поведёт стрелка с расстоянием. Ещё щелчок отменит.\n\nТо же самое командой:\n/locate biome the_era_below lava_lake"),
    "glacier": ("Glacier", "Ледник"),
    "glacier.1": ("Bare peaks pierce the ice, deep blue crevasses cut it, arches of ice span the hollows. Mammoths wander here in small herds.", "Лёд пробивают голые скалы, рассекают глубокие синие трещины, над низинами стоят ледяные арки. Здесь бродят небольшие стада мамонтов."),
    "glacier.2": ("What the ice has kept:\n\nships with their cargo,\nhuts of polar stations,\nbroken watchtowers,\nshrines of old ice.\n\nEach has a chest.", "Что сохранил лёд:\n\nкорабли с грузом,\nизбы полярников,\nразбитые башни,\nсвятилища из старого льда.\n\nВ каждом есть сундук."),
    "glacier.3": ("Some blocks of clear ice hold whole beasts. They are not dead. Break away a third of the ice around one, and it wakes up. Think before you dig out a tyrannosaur.", "В глыбах прозрачного льда стоят целые звери. Они не мертвы. Сколите треть льда вокруг, и зверь проснётся. Подумайте, прежде чем откапывать тираннозавра."),
    "springs": ("Hot Springs", "Горячие источники"),
    "springs.1": ("Pale terraces with turquoise pools in the jungle glades. Bathe near a steaming vent and wounds heal by themselves.", "Светлые террасы с бирюзовой водой на полянах джунглей. Искупайтесь рядом с паром, и раны затянутся сами."),
    "lava": ("Scorched Lands", "Выжженные земли"),
    "lava.2": ("Black vents smoke all around. When one starts to hiss, step aside: a pillar of fire follows a second and a half later.\n\nAshfang waits in the ring of horns and never leaves it.", "Вокруг дымят чёрные жерла. Если жерло зашипело, отойдите: через полторы секунды ударит столб огня.\n\nВ кольце рогов ждёт Пеплозуб. За кольцо он не выходит."),
    "lava.1": ("A volcano stands in the lake, with claws of rock and stairs of basalt around it. Some islands hold hoards. Paths of crust lead there, but the crust breaks: crouch, or take a hook.", "Посреди озера стоит вулкан, вокруг торчат каменные когти и базальтовые лестницы. На островах лежат клады. К ним ведут тропы из корки, но она ломается: идите крадучись или берите крюк."),
    "wild": ("Law of the Wild", "Закон джунглей"),
    "wild.1": ("Species are at war. Tyrannosaurs hunt horned and armoured beasts, packs bring down what a loner cannot, herds stand together. The weaker side runs, and a cornered animal turns to fight.", "Виды враждуют. Тираннозавр охотится на рогатых и бронированных, стая валит того, кто не по зубам одиночке, стадо встаёт на защиту вместе. Слабый бежит, а загнанный в угол дерётся до конца."),
    "wild.2": ("The winner roars over the fallen and eats. Wounds of a wild beast do not heal.\n\nEvery victory makes it bigger and stronger. A beast with six wins leads its kind: look at it to read its name.\n\nEquals fight only until one gives in.", "Победитель ревёт над поверженным и ест. Раны у диких зверей не заживают.\n\nС каждой победой он крупнее и сильнее. Зверь с шестью победами становится вожаком: наведите на него взгляд, и увидите имя.\n\nРавные дерутся, пока один не уступит."),
    "danger": ("Dangers", "Опасности"),
    "danger.1": ("Snapper plants hold and bite.\n\nSpore fog poisons anyone without a hood.", "Хищные растения хватают и кусают.\n\nСпоровый туман отравляет всех, кто без капюшона."),
    "danger.2": ("Do not touch the eggs in the great nest unless you are ready for their mother.", "Не трогайте яйца в большом гнезде, если не готовы встретить их мать."),
    "brachiosaurus.1": ("The largest of all. Slow, calm, stamps when hurt. Plenty of meat and hide, but the herd is near.", "Самый большой из всех. Медлительный и спокойный, раненый топчет ногами. Много мяса и шкур, но рядом стадо."),
    "triceratops.1": ("Lives in small herds. Meets an attacker with its horns and throws them back.", "Живёт небольшими стадами. Встречает врага рогами и далеко отбрасывает."),
    "ankylosaurus.1": ("Walking armour. The club on its tail hits everyone around it, so stay near the head.", "Ходячая броня. Булава на хвосте бьёт всех вокруг, поэтому держитесь ближе к голове."),
    "pachycephalosaurus.1": ("Small and quick, butts with its thick skull. Tyrannosaurs hunt it.", "Небольшой и быстрый, бодается толстым лбом. На него охотятся тираннозавры."),
    "tyrannosaur.1": ("Sees you from 22 blocks and roars before it runs. The roar is your chance to hide or drink a potion.", "Замечает с 22 блоков и рычит перед погоней. Пока он рычит, можно спрятаться или выпить зелье."),
    "baryonyx.1": ("A lone hunter with a long narrow snout. Faster than the tyrannosaur, but weaker.", "Одинокий охотник с длинной узкой мордой. Быстрее тираннозавра, но слабее."),
    "dilophosaurus.1": ("Hunts in packs of three. Fight with your back to a rock.", "Охотится стаями по трое. Прижмитесь спиной к скале."),
    "pteranodon.1": ("Crosses the cavern in long straights, circles on warm air and drops into steep dives. When tired it lands, walks about and pokes for food; come close and it is gone. Harms nobody. Can be tamed and ridden.", "Пересекает пещеру, кружит в тёплом воздухе и срывается в крутые пике. Устав, садится, бродит и ищет корм, но близко не подпускает. Никого не трогает. Его можно приручить и летать на нём."),
    "start": ("To the start", "В начало"),
    "forge.1": ("Level II. Block of Amberite.", "Уровень II. Янтаритовый блок."),
    "forge.2": ("Level III. Smoldering Fang, from Ashfang.", "Уровень III. Тлеющий клык, с Пеплозуба."),
    "forge.3": ("Level IV. Rootmaw Bulb.", "Уровень IV. Луковица Корнеглота."),
    "forge.4": ("Level V. Matriarch's Heart.", "Уровень V. Сердце Матриарха."),
    "rope": ("Rope Hook", "Крюк-тарзанка"),
    "rope.1": ("Hangs you on a springy rope from the spot you hit.\n\nMove keys: swing.\nJump: pull yourself up.\nSneak: let out rope.\nUse again: let go and keep your speed.\n\nNo fall damage while you hang on.", "Подвешивает вас на упругой верёвке в точке выстрела.\n\nWASD: раскачка.\nПрыжок: подтянуться.\nПрисед: отпустить верёвку.\nЕщё раз ПКМ: отцепиться, скорость сохранится.\n\nПока висите, падение не ранит."),
    "pteranodon.2": ("To tame one:\n\n1. Hit it with the grappling hook, it will be dragged to you.\n2. Take raw dinosaur meat or fish and feed it three times.\n\nYou have half a minute between meals before it tears itself loose.", "Как приручить:\n\n1. Попадите в него крюком-кошкой, и его притянет к вам.\n2. Возьмите сырое мясо динозавра или рыбу и покормите три раза.\n\nМежду кормлениями есть полминуты, потом он сорвётся."),
    "pteranodon.3": ("Use: ride. Jump: take off and climb. It flies where you look. Forward: faster. Back: brake. Sneak: get off, better on the ground.\n\nWithout you it flies and walks near the place where you left it. Sneak and use: wait there. The hook calls it back.", "ПКМ: сесть. Прыжок: взлёт и набор высоты. Летит туда, куда смотрите. W: быстрее, S: тормоз. Присед: слезть, лучше на земле.\n\nБез вас он летает и гуляет там, где вы его оставили. Присед и ПКМ: ждать на месте. Крюк подтянет его к вам."),
    "young": ("Egg and Young", "Яйцо и детёныш"),
    "young.1": ("Carry an egg off and set it on or beside something hot: a steam vent, a lit campfire, magma, lava or a block of amberite. Stay within 32 blocks. In a few minutes it cracks twice and hatches.", "Унесите яйцо и поставьте на горячее или рядом: паровая отдушина, горящий костёр, магма, лава, янтаритовый блок. Не отходите дальше 32 блоков. Через несколько минут оно дважды треснет, и вылупится детёныш."),
    "young.2": ("Which one is a matter of luck, even a tyrannosaur. It takes you for its parent, follows and fights for you.\n\nGrows up in a day, faster if fed: meat for hunters, plants for the rest.\n\nSneak and use: wait or follow.", "Кто именно, решает случай, может быть и тираннозавр. Он принимает вас за родителя, ходит следом и дерётся за вас.\n\nВырастает за сутки, с кормом быстрее: хищникам мясо, остальным растения.\n\nПрисед и ПКМ: ждать или следовать."),
    "diplodocus.1": ("Longer than anything else alive: a low neck in front, a whip of a tail behind. Keep away from both ends.", "Длиннее всех живущих: впереди низкая шея, сзади хвост-хлыст. Держитесь подальше от обоих концов."),
    "stegosaurus.1": ("Two rows of plates and four spikes on the tail. Slow to turn, so it lashes out behind it. Stands up even to a tyrannosaur.", "Два ряда пластин и четыре шипа на хвосте. Поворачивается медленно, поэтому бьёт хвостом. Не отступает даже перед тираннозавром."),
    "kentrosaurus.1": ("The small cousin of the stegosaurus: plates in front, long spikes behind and on the flanks.", "Младший родич стегозавра: спереди пластины, сзади и на боках длинные шипы."),
    "iguanodon.1": ("Peaceful herds with a horny beak and a spike for a thumb. A favourite prey of raptors.", "Мирные стада, роговой клюв и шип вместо большого пальца. Любимая добыча рапторов."),
    "guanlong.1": ("An early cousin of the tyrannosaur with a tall crest. Light and quick, hunts in pairs.", "Ранний родич тираннозавра с высоким гребнем. Лёгкий и быстрый, охотится парами."),
    "dakotaraptor.1": ("A feathered raptor taller than a man, with a sickle claw on each foot. Rushes in from a distance.", "Пернатый раптор выше человека, на каждой лапе серповидный коготь. Бросается издалека."),
    "troodon.1": ("Small, sharp-eyed and never alone. Weak one by one.", "Маленький, глазастый и никогда не ходит один. Поодиночке слаб."),
    "archaeopteryx.1": ("Half lizard, half bird. Runs from people, hops and flutters a few blocks. Drops feathers.", "Наполовину ящер, наполовину птица. Убегает от людей, подпрыгивает и перепархивает на несколько блоков. С него падают перья."),
    "mammoth.1": ("Lives on the glacier, not under it. Calm, but the herd stands up for its own: tusks and a heavy stamp.", "Живёт на леднике, а не под ним. Спокойный, но стадо заступается за своих: бивни и тяжёлый топот."),
    "ashfang.1": ("Lord of the scorched lands. Lives in the ring of horns and never leaves it, so you choose when to fight. Black hide, bone plates, embers in the cracks.", "Хозяин выжженных земель. Живёт в кольце рогов и никогда его не покидает, так что время боя выбираете вы. Чёрная шкура, костяные пластины, угли в трещинах."),
    "ashfang.2": ("Charge: step aside at the last moment.\n\nSplit tail: hits all around, step back.\n\nStomp: cracks of fire run along the ground, stand between them.", "Рывок: уходите вбок в последний миг.\n\nРаздвоенный хвост: бьёт по кругу, отступите.\n\nТопот: по земле бегут огненные трещины, стойте между ними."),
    "ashfang.3": ("Roar: weakness and slowness. Shots from outside the ring do him no harm.\n\nWhen he falls, the ground shakes and five chests rise from it. The middle one holds the Abyss Cleaver, found nowhere else. From him drops the Smoldering Fang.", "Рык: слабость и замедление. Выстрелы из-за кольца его не ранят.\n\nКогда он падает, земля дрожит, и из неё поднимаются пять сундуков. В среднем лежит Тесак бездны, больше его нигде нет. С самого зверя падает Тлеющий клык."),
    "moss_matriarch.1": ("A walking garden that guards the great nest. Peaceful until someone breaks an egg or strikes her.", "Ходячий сад, который стережёт большое гнездо. Мирная, пока не разбили яйцо и не ударили её."),
    "moss_matriarch.2": ("Rears up and slams down: jump away. Breathes clouds of spores: leave them at once, milk helps.\n\nDrops the Matriarch's Heart.", "Встаёт на дыбы и бьёт о землю: отпрыгивайте. Выдыхает облака спор: сразу выходите из них, помогает молоко.\n\nС неё падает Сердце Матриарха."),
    "rootmaw.1": ("A trap rooted in the chasm floor beyond the maze. It cannot leave its place.", "Ловушка, вросшая в дно каньона за лабиринтом. Сойти с места не может."),
    "rootmaw.2": ("Drags prey in with its roots: hide behind a rock to break the hold. Earth shakes under your feet: move. Spits spore bombs.\n\nDrops bulbs for the grappling hook and the Abyss Cleaver.", "Тянет добычу корнями: спрячьтесь за скалу, и хватка сорвётся. Земля дрожит под ногами: отходите. Плюётся споровыми бомбами.\n\nС него падают луковицы для крюка-кошки и Тесака бездны."),
    "amberite": ("Amberite", "Янтарит"),
    "amberite.1": ("A warm glowing ore. Veins run through the chasm walls, single pockets sit in cliffs below Y -16. Needs a diamond pickaxe.", "Тёплая светящаяся руда. Жилы идут в стенах каньона, отдельные гнёзда встречаются в скалах ниже Y -16. Нужна алмазная кирка."),
    "prey": ("Hunting", "Охота"), "prey.hide": ("Armour material. Drops from every dinosaur.", "Материал для брони. Падает со всех динозавров."), "prey.meat": ("Edible, better cooked.", "Есть можно, но лучше пожарить."),
    "prey.cooked": ("Restores 6 drumsticks.", "Восстанавливает 6 окорочков."), "prey.egg": ("From the great nest. Angers the Matriarch. Hatches in warmth, see Beasts.", "Из большого гнезда. Злит Матриарха. В тепле из него вылупится детёныш, см. «Звери»."),
    "trophies": ("Trophies", "Трофеи"), "trophy.fang": ("From Ashfang. Third level of the Abyss Cleaver.", "С Пеплозуба. Третий уровень Тесака бездны."), "trophy.heart": ("Two from the Matriarch: for the Pathfinder Coat and the fifth level of the Cleaver.", "Два с Матриарха: для куртки Следопыта и пятого уровня Тесака."),
    "trophy.bulb": ("From the Rootmaw. For the grappling hook and the fourth level of the Cleaver.", "С Корнеглота. Для крюка-кошки и четвёртого уровня Тесака."),
    "tools": ("Amberite Tools", "Инструменты"), "tools.1": ("Stronger and longer lasting than diamond.", "Крепче и сильнее алмазных."),
    "cleaver": ("Abyss Cleaver", "Тесак бездны"), "cleaver.1": ("Lies in the middle chest of the hidden hoard, which opens when Ashfang falls. Sets fire to whatever it hits. Use: a fan of embers.\n\nTo raise its level, put it into a crafting grid with the trophy shown here. Level IV heals with every blow, at level V the embers fly in all directions.", "Лежит в среднем сундуке потайного клада, который открывается после смерти Пеплозуба. Поджигает всё, по чему бьёт. ПКМ: веер углей.\n\nЧтобы поднять уровень, положите его в верстак вместе с нужным трофеем. С IV уровня каждый удар лечит, на V угли летят во все стороны."),
    "grapple.1": ("Aim at rock up to 36 blocks away and fly. A shot in mid-air cancels the fall so far.\n\nHits a pteranodon too, up to 48 blocks away, and hauls it down. Use it again to let the beast go.", "Цельтесь в скалу до 36 блоков и летите. Выстрел в воздухе сбрасывает накопленную высоту падения.\n\nДо 48 блоков достаёт и до птеранодона и притягивает его вниз. Ещё раз ПКМ отпускает зверя."),
    "grapple": ("Grappling Hook", "Крюк-кошка"), "bombs": ("Spore Bombs", "Споровые бомбы"),
    "bombs.1": ("Hits everyone within 3.5 blocks and poisons. Dinosaurs take almost twice the damage. Blocks stay whole. Mind your own feet.", "Бьёт всех в радиусе 3,5 блока и отравляет. Динозаврам достаётся почти вдвое больше. Блоки остаются целы. Под ноги себе не бросайте: вас бомба не заденет, а друзей заденет."),
    "armor": ("Pathfinder Set", "Комплект Следопыта"), "armor.1": ("As strong as diamond and a little steadier.\n\nThe hood keeps out spore fog.\n\nFull set: fire resistance and higher jumps.", "Защищает как алмазная и чуть лучше держит удар.\n\nКапюшон спасает от спорового тумана.\n\nПолный комплект: огнестойкость и высокий прыжок."),
    "chests": ("Chests", "Сундуки"),
    "chests.1": ("Glacier: supplies and a map by the entrance; ships, huts, towers and shrines further off.\n\nCamps: tools, food, amberite, sometimes a hook.\n\nBone maze: enchanted weapons, diamonds.", "Ледник: у входа припасы и карта, дальше корабли, избы, башни и святилища.\n\nЛагеря: инструменты, еда, янтарит, изредка крюк.\n\nКостяной лабиринт: зачарованное оружие, алмазы."),
    "chests.2": ("Lava islands: gold, amberite, netherite scrap.\n\nRing of horns: the hoard lies underground until Ashfang falls. The richest of all, and the only place with the Abyss Cleaver.", "Лавовые острова: золото, янтарит, незеритовый лом.\n\nКольцо рогов: клад скрыт под землёй, пока жив Пеплозуб. Самый богатый, и только в нём лежит Тесак бездны."),
    "path": ("Progression", "Прогрессия"), "path.about": ("Eight steps from the first descent to the Cleaver of the fifth level. Each one gives what the next one asks for.", "Восемь шагов от первого спуска до Тесака пятого уровня. Каждый шаг даёт то, без чего не пройти следующий."),
    "path_start": ("1. Before the Descent", "1. Перед спуском"),
    "path_start.1": ("Bring iron armour, a bow, food, torches and a diamond pickaxe: amberite yields to nothing softer.\n\nAt the entrance take the supplies and the map from the chest.", "Возьмите железную броню, лук, еду, факелы и алмазную кирку: мягче янтарит не берёт.\n\nУ входа заберите из сундука припасы и карту."),
    "path_start.2": ("Search the camps in the jungle, they hold tools, food and the first amberite.\n\nHunt small animals for hides. The set takes 15. Keep away from the big ones, or crouch past them.", "Обыщите лагеря в джунглях: там инструменты, еда и первый янтарит.\n\nОхотьтесь на мелких зверей ради шкур. На весь комплект их нужно 15. Крупных обходите или крадитесь мимо."),
    "path_amber": ("2. Amberite", "2. Янтарит"), "path_amber.1": ("Go down the ramp to the upper ledges of the chasm and mine the glowing veins. Smelt the ore.\n\nFirst make the rope hook: with it a fall into the chasm is no longer the end. Then the pickaxe and the sword.", "Спуститесь на верхние уступы каньона и копайте светящиеся жилы. Руду переплавьте.\n\nПервым делайте крюк-тарзанку: с ним срыв в каньон уже не конец. Потом кирку и меч."),
    "path_armor": ("3. Hood and Boots", "3. Капюшон и сапоги"), "path_armor.1": ("The hood comes first: without it the spore fog on the chasm floor poisons you.\n\nThe boots need only hide and amberite as well. The coat has to wait for the Matriarch.", "Сначала капюшон: без него споровый туман на дне каньона отравляет.\n\nНа сапоги тоже хватит шкур и янтарита. Куртка подождёт до Матриарха."),
    "path_rootmaw": ("4. Rootmaw", "4. Корнеглот"), "path_rootmaw.1": ("Cross the bone maze on the chasm floor, look into its dead ends: enchanted weapons lie there.\n\nBeyond it sits the Rootmaw. It cannot move: shoot from afar and hide from its roots behind rocks. Its bulb makes the grappling hook.", "Пройдите костяной лабиринт на дне каньона и загляните в тупики: там зачарованное оружие.\n\nЗа ним сидит Корнеглот. Он не сходит с места: стреляйте издали, а от корней прячьтесь за скалы. Из его луковицы делают крюк-кошку."),
    "path_sky": ("5. Wings", "5. Крылья"), "path_sky.1": ("Catch a pteranodon with the grappling hook and feed it raw meat or fish three times.\n\nFrom the air every place on the map is a few minutes away, and the lava lake can be crossed safely.", "Поймайте птеранодона крюком-кошкой и трижды накормите сырым мясом или рыбой.\n\nПо воздуху до любого места на карте несколько минут, и над лавовым озером можно пройти спокойно."),
    "path_matriarch": ("6. Moss Matriarch", "6. Моховая Матриарх"), "path_matriarch.1": ("She guards the great nest. Jump back when she rears up and leave the spore clouds at once.\n\nShe drops two hearts: one for the coat, save the other for the Cleaver. The full set protects from fire, the lake demands it.", "Она стережёт большое гнездо. Встала на дыбы — отпрыгивайте, из облаков спор выходите сразу.\n\nС неё падают два сердца: одно на куртку, второе берегите для Тесака. Полный комплект защищает от огня, без него к озеру не ходите."),
    "path_ashfang": ("7. Ashfang", "7. Пеплозуб"), "path_ashfang.1": ("The strongest beast, in the ring of horns on the lava lake. It never leaves the ring, so you can step out and catch your breath. Wounds of beasts do not heal.", "Сильнейший зверь, живёт в кольце рогов на лавовом озере. Из кольца он не выходит, поэтому можно отступить и отдышаться. Раны у зверей не заживают."),
    "path_ashfang.2": ("When it falls, the ground shakes and the hoard rises: five chests. The Abyss Cleaver lies in the middle one.\n\nPick up the smoldering fang, it is needed for the third level.", "Когда он падёт, земля задрожит и поднимется клад: пять сундуков. В среднем лежит Тесак бездны.\n\nЗаберите тлеющий клык, он нужен для третьего уровня."),
    "path_cleaver": ("8. The Fifth Level", "8. Пятый уровень"), "path_cleaver.1": ("Raise the Cleaver step by step in a crafting grid, in the order shown here.\n\nThe bulb and the heart come from the beasts you have already beaten. Spent them? Another cavern holds others.", "Улучшайте Тесак в верстаке по шагам, в указанном порядке.\n\nЛуковица и сердце падают с уже побеждённых зверей. Если потратили их, ищите других в новой пещере."),
}
BOOK["bombs.1"] = ("Hits everyone but the thrower within 3.5 blocks and poisons. Dinosaurs take almost twice the damage. Blocks stay whole.",
                   "Бьёт всех, кроме бросившего, в радиусе 3,5 блока и отравляет. Динозаврам достаётся почти вдвое больше. Блоки остаются целы.")


def advancements():
    for n, (parent, icon, frame, criterion, en, ru) in ADVANCEMENTS.items():
        if isinstance(criterion, tuple):
            criterion = {"trigger": "minecraft:player_killed_entity", "conditions": {"entity": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"type": L + criterion[0]}}]}}
        value = {"display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"}, "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame},
                 "criteria": {"done": criterion}}
        if parent:
            value["parent"] = L + parent
        else:
            value["display"]["background"] = "minecraft:textures/block/moss_block.png"
        dump(f"{DATA}/lostworld/advancement/{n}.json", value)
    # Everybody starts with the journal.
    dump(f"{DATA}/lostworld/advancement/guide.json", {"criteria": {"done": {"trigger": "minecraft:tick"}}, "rewards": {"loot": [L + "grant_guide"]}})


def run():
    import depths, texts
    texts.add()
    ADVANCEMENTS.update(depths.ADVANCEMENTS)
    for n, rows in SPRITES.items():
        sprite(n, rows, ALL)
        handheld = n.startswith("amberite_") and n != "amberite_ingot" or n in ("abyss_cleaver", "grapple", "rope_hook")
        model("item", n, {"parent": "minecraft:item/handheld" if handheld else "minecraft:item/generated", "textures": {"layer0": f"{L}item/{n}"}})
    for n in NAMES["entity"]:
        if n in EGGS:
            model("item", f"{n}_spawn_egg", {"parent": "minecraft:item/template_spawn_egg"})
    blocks()
    armour_layers()
    book_gui()
    map_icons()
    loot()
    recipes()
    advancements()
    depths.run()
    full = lambda i: i if ":" in i else L + i
    dump(f"{ASSETS}/guide/guide.json", [{"id": c, "icon": full(icon), "entries": [{"id": e, "icon": full(i), "pages": p} for e, i, p in entries]} for c, icon, entries in GUIDE])
    used = {c for c, _, _ in GUIDE} | {f"{c}.about" for c, _, _ in GUIDE}
    for _, _, entries in GUIDE:
        for e, _, pages in entries:
            used.add(e)
            for kind, value in pages:
                used |= {value} if kind == "text" else {p.split("=")[1] for p in value.split(",")} if kind == "items" else set()
    for i, lang in enumerate(("en_us", "ru_ru")):
        out = {"itemGroup.lostworld": ("The Era Below", "The Era Below")[i], "commands.lostworld.nowhere": ("The Era Below cannot be found here", "Здесь нет The Era Below")[i]}
        out.update({f"biome.lostworld.{k}": v[i] for k, v in BIOMES.items()})
        out.update({f"landmark.lostworld.{k}": v[i] for k, v in LANDMARKS.items()})
        for kind, names in NAMES.items():
            out.update({f"{kind}.lostworld.{k}": v[i] for k, v in names.items()})
        out.update({f"item.lostworld.{k}_spawn_egg": (f"{v[0]} Spawn Egg", f"Яйцо призыва: {v[1]}")[i] for k, v in NAMES["entity"].items() if k in EGGS})
        import sounds
        out.update({f"subtitles.lostworld.{k}": v[i] for k, v in sounds.TITLES.items()})
        for n, a in texts.TITLES.items():
            out[f"advancement.lostworld.{n}"], out[f"advancement.lostworld.{n}.text"] = a[i]
        for n, a in ADVANCEMENTS.items():
            out[f"advancement.lostworld.{n}"], out[f"advancement.lostworld.{n}.text"] = a[4 + i]
        out.update({f"guide.lostworld.{k}": v[i] for k, v in BOOK.items()})
        for k in used:
            if k not in BOOK:
                assert k in NAMES["entity"], f"guide text missing: {k}"
                out[f"guide.lostworld.{k}"] = NAMES["entity"][k][i]
        import seasons
        out.update({k: v[i] for k, v in seasons.KEYS.items()})
        import glacier
        out.update({k: v[i] for k, v in glacier.KEYS.items()})
        dump(f"{ASSETS}/lang/{lang}.json", out)
