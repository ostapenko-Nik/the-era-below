"""The tier below and everything that came with it: the Hushed Sea, tame beasts and their gear, three armour sets, trophies. Called by content.py."""
import math, os
import numpy as np
from PIL import Image
import content
from content import AMBER, BONE, HIDE, IRON, L, M, WOOD, entry, pool
from generate_assets import ASSETS, DATA, Canvas, block_texture, blockstate, dump, model, noise, ramp, rng, save

GOLD = {"G": (120, 76, 18), "H": (204, 146, 44), "J": (250, 214, 110)}
CLOTH = {"R": (84, 24, 22), "S": (138, 44, 34), "T": (186, 74, 46)}
SEA = {"A": (14, 40, 58), "B": (28, 82, 102), "C": (64, 150, 160), "D": (170, 236, 226)}
DUSK = {"V": (34, 28, 48), "W": (66, 54, 88), "X": (112, 96, 142), "Y": (176, 162, 200)}
SMOKE = {"4": (66, 66, 70), "5": (110, 110, 114), "6": (164, 164, 166), "7": (214, 214, 214)}
ALL = {**content.ALL, **GOLD, **CLOTH, **SEA, **DUSK, **SMOKE}

SPRITES = {
    "sea_chart": ["", "  CCCCC  CCCC", " CABBBACCABBBC", " CBBBABBBBCDBC", " CBSSBBBACDDCB", " CBSSSBBBBCCBC", " CABBBBABBBBAC", " CBBABBBBiiBBC", " CBBBBBBiiiiBC", " CBCBCBBBiiBBC", " CBBCBBABBBBAC", " CBCBCBBBBABBC", " CABBBABBBBBBC", " CABBBACCABBAC", "  CCCCC  CCCC"],
    "beast_saddle": ["", "     qq", "    qssq     qq", "    qsuq    qssq", "    qrsuqqqqsssq", "     qrsuuuussrq", "    RqrsssssrqRR", "   RSTqqqqqqqTSR", "   RSSTTTTTTTSSR", "   RSTJSSTSSJTSR", "    RSSSRRRSSSR", "     RRRq qRRR", "       qs sq", "       HH HH", "       GG GG"],
    "pack_bags": ["", "", "   qqq    qqq", "  qsuuqqqqsuuq", "  qsssrrrrsssq", " qqqqqqqqqqqqqq", " qsuusq  qsuusq", " qsssrq  qsssrq", " qqHHqq  qqHHqq", " qsJHsq  qsJHsq", " qssssq  qssssq", " qsssrq  qsssrq", " qssrrq  qssrrq", "  qqqq    qqqq"],
    "barding": ["", "   oo      oo", "  olmoooooomdo", " olwlmmmmmmlmdo", " omlqqqqqqqqmdo", " oqsuussssssrqo", " omllmmmmmmmddo", " oqssussssrsrqo", " omlmmmmmmmmddo", " oqssssusssrrqo", " omlmmmmmmmmddo", "  oqsssssrrrqo", "   ommo  omdo", "    oo    oo"],
    "lure": ["", "           ttt", "         ttiit", "        tiieet", "       tiit11", "      tiit", "     HJit    3", "     GHt    3 3", "    tiit   3", "   tiitt", "  tiite", "  tiie", "  tHHe", "  eJGe", "   ee"],
    "smoke_bomb": ["", "      67", "    6 767", "     766 7", "      n67", "      h", "    445544", "   45665544", "  4567665544", "  4567665544", "  hnnnnnnnhb", "  4566655444", "  4556555444", "   45555444", "    444444"],
    "bone_glider": ["", " ttttttttttttt", " tieeeqqqqeeeit", " tiqsuqssqsuqit", "  tqssusssusqt", "  tiqsssssssit", "   tqssusssqt", "   tiqssssqit", "    tqssssqt", "     tqssqt", "     tiqqit", "      tiit", "      tiit", "       tt"],
    "bone_boat": ["", "", "", "", " tt          tt", " tit        tit", " tiit tt tt tiit", " qiiittitittiiiq", " qsiiiiiiiiiiisq", "  qsuuussuussrq", "  qssssssssssrq", "   qtsstsstssq", "    qtqqtqqtq", "     q  q  q"],
    "silent_membrane": ["", "    VVV   VV", "   VWWXVVVWXV", "  VWXXWWWXXYV", "  VXYXWXWWXXV", " VWXXWWXXWWV", " VWWVWXYXWWV", " VWXWWXXWVWWV", "  VXXWWWWWXXV", "  VWXYXWVWXYV", "   VWXXWWXXV", "   VVWWVVWWV", "     VV  VV"],
    "mosasaur_fang": ["", "          BB", "         BCDB", "        BDiiB", "        Biiit", "       Biiite", "      eiiitte", "      tiiite", "     etiitte", "     eiitte", "    etiite", "    eitte", "    ette", "   ette", "   ee"],
    "naturalist_charm": ["", "    2     2", "    32   23", "     32 23", "      323", "     ooooo", "    ollmmdo", "   olwkklmdo", "   olkyzkmdo", "   omkzykmdo", "   omlkkmmdo", "    odmmmdo", "     ooooo", "      tet", "      tit", "       e"],
    "fossil_skull": ["", "", "     eeeeeee", "   eettiiiite", "  ettiiiiiiite", "  etiqqiiiqiite", " etiqqqqiiqqiite", " etiiqqiiiiiiite", " etiiiiiiiiiiite", "  ettiiiteteiete", "   eetie t t t", "    etie  t t", "    ettittitte", "     eeeeeeee"],
    "fossil_spine": ["", "           ee", "          etie", "         etiie", "       e ette", "      eteie", "      etiie", "    e ettee", "   etetie", "   etiite", " e ettee", " etetie", " etiite", " ettee", "  ee"],
    "fossil_ribs": ["", "      eiie", "   eeettteee", "  ettteitette", " ette eiie ette", " ete eetee  ete", " et ettitte  te", " et et ii te te", " et et ee te te", " ete e ii  e ete", "  et e ee  e te", "  ete  ii   ete", "   et  ee   te", "    e      e"],
    "fossil_limbs": ["", "  eee     ee", " etiite  etie", " etiiie  etite", "  etiie   etie", "   etie   etie", "   etie  etite", "   etie  etie", "   ette etite", "  etiite etie", "  ettite  ete", "  eteteteetite", "  e e e etetete", "         e e e"],
    "fossil_tail": ["", " eee", " etiee", " etiiiee", "  ettiiiee", "   eettiiie", "     eettiie", "       eettie", "         ette", "          etie", "          ettie", "           etie", "            ette", "             ete", "              e"],
    "trophy": ["", " bbbbbbbbbbbbbb", " bnhhhhhhhhhhnb", " bhqqqqqqhhhhhb", " bhqssuusqqhhhb", " bqsuussusuqqhb", " bqssqyqsssuuqb", " bqsssqqssssusq", " bqrssssssssssq", " bqrsqitqitqitq", " bqrsq t  t  tb", " bqrssqqqqqqqqb", " bhqrrssssssqhb", " bhhqqqqqqqqhhb", " bnhhhhhhhhhhnb", " bbbbbbbbbbbbbb"],
}

# Three sets painted over the pattern of the Pathfinder one: metal o d m l w, hide q r s u, dark parts.
SETS = {
    "shadow": {"o": (20, 18, 30), "d": (40, 34, 58), "m": (66, 56, 92), "l": (104, 90, 138), "w": (166, 150, 204), "q": (16, 18, 24), "r": (32, 36, 46), "s": (48, 54, 68), "u": (72, 80, 98), "1": (14, 14, 20), "b": (24, 20, 34), "t": (96, 92, 116), "e": (50, 46, 66)},
    "rider": {"o": (52, 28, 18), "d": (104, 60, 34), "m": (142, 88, 50), "l": (206, 152, 66), "w": (246, 210, 116), "q": (54, 24, 22), "r": (104, 38, 32), "s": (142, 54, 42), "u": (180, 82, 58), "1": (60, 44, 34), "b": (46, 26, 18), "t": (226, 208, 166), "e": (150, 124, 84)},
    "shellguard": {"o": (48, 30, 24), "d": (120, 78, 52), "m": (178, 124, 82), "l": (222, 182, 134), "w": (250, 238, 222), "q": (26, 34, 38), "r": (44, 58, 62), "s": (64, 84, 86), "u": (94, 118, 116), "1": (30, 38, 42), "b": (28, 28, 30), "t": (206, 214, 206), "e": (110, 104, 96)},
    "firewalker": {"o": (18, 14, 16), "d": (46, 38, 42), "m": (72, 62, 66), "l": (240, 104, 24), "w": (255, 198, 84), "q": (26, 16, 16), "r": (60, 30, 26), "s": (88, 40, 30), "u": (124, 54, 34), "1": (30, 26, 30), "b": (36, 20, 18), "t": (190, 84, 30), "e": (92, 40, 20)},
}


def armour_sets():
    keep = {id(d): dict(d) for d in (AMBER, HIDE, WOOD, BONE, IRON)}
    for name, colors in SETS.items():
        for d in (AMBER, HIDE, WOOD, BONE, IRON):
            d.update({k: v for k, v in colors.items() if k in d})
        content.armour_layers(name)
        for piece, rows in content.A.items():
            content.sprite(f"{name}_{piece}", rows, {**content.ALL, **colors})
            model("item", f"{name}_{piece}", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{L}item/{name}_{piece}"}})
        for d in (AMBER, HIDE, WOOD, BONE, IRON):
            d.update(keep[id(d)])


# ---- skins of things ------------------------------------------------------------------------------------------

def leather(h, w, name, tone=(134, 92, 54), stitched=True):
    v = noise(name, w, h, 4) * 0.5 + rng(name).random((h, w)) * 0.5
    px = np.array(tone, float)[None, None] * (0.72 + 0.42 * v)[..., None]
    if stitched and h > 5 and w > 5:
        px[0], px[-1], px[:, 0], px[:, -1] = px[0] * 0.55, px[-1] * 0.5, px[:, 0] * 0.55, px[:, -1] * 0.55
        px[2, 2:-2:3] = px[-3, 2:-2:3] = (222, 196, 142)
    return px


def bonework(h, w, name):
    v = noise(name, w, h, 4) * 0.55 + rng(name).random((h, w)) * 0.45
    px = np.array((222, 208, 176), float)[None, None] * (0.76 + 0.3 * v)[..., None]
    if h > 3:
        px[-1] *= 0.6
        px[0] = np.minimum(px[0] * 1.12, 255)
    return px


def skins():
    R = 2

    def sheet(w, h):
        return np.zeros((h * R, w * R, 4))

    def put(px, x, y, w, h, rgb):
        px[y * R:(y + h) * R, x * R:(x + w) * R, :3] = rgb
        px[y * R:(y + h) * R, x * R:(x + w) * R, 3] = 255

    def boxed(px, u, v, w, h, d, paint):
        for side, (x, y, a, b) in {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}.items():
            shade = {"top": 1.08, "bottom": 0.6, "front": 1, "back": 0.92, "left": 0.85, "right": 0.85}[side]
            put(px, x, y, a, b, np.clip(paint(side, b * R, a * R) * shade, 0, 255))

    def blanket(side, h, w):
        px = leather(h, w, f"cloth{side}", (150, 46, 34), False)
        gy, gx = np.mgrid[0:h, 0:w]
        if side == "top":
            px[((gx + gy) % 8 == 0) | ((gx - gy) % 8 == 0)] = (206, 104, 50)
            px[:2], px[-2:] = (228, 178, 74), (228, 178, 74)
            px[:, :1], px[:, -1:] = (228, 178, 74), (228, 178, 74)
        else:
            px[h // 2:] = (228, 178, 74)
            px[:, ::4] = px[:, ::4] * 0.7
        return px

    tack = sheet(64, 64)
    boxed(tack, 0, 0, 13, 2, 11, blanket)
    boxed(tack, 0, 13, 7, 2, 7, lambda s, h, w: leather(h, w, f"seat{s}", (122, 76, 42)))
    boxed(tack, 28, 13, 5, 3, 1, lambda s, h, w: bonework(h, w, f"horn{s}"))
    boxed(tack, 28, 17, 7, 4, 1, lambda s, h, w: leather(h, w, f"back{s}", (104, 62, 36)))

    def strap(side, h, w):
        px = leather(h, w, f"strap{side}", (84, 52, 32), False)
        if h > 8:
            px[-5:] = (206, 150, 48)
            px[-4:-1, 1:-1] = (70, 46, 28)
        return px
    boxed(tack, 0, 22, 1, 9, 3, strap)

    def bag(side, h, w):
        px = leather(h, w, f"bag{side}", (146, 104, 62))
        if side in ("left", "right") and h > 8:
            px[:h // 3] *= 0.78
            px[h // 3] = (60, 38, 22)
            px[h // 3 - 1:h // 3 + 3, w // 2 - 1:w // 2 + 2] = (226, 172, 62)
        return px
    boxed(tack, 0, 36, 4, 8, 7, bag)
    boxed(tack, 22, 36, 14, 1, 4, lambda s, h, w: leather(h, w, f"belt{s}", (84, 52, 32), False))

    def roll(side, h, w):
        px = leather(h, w, f"roll{side}", (92, 110, 78), False)
        if side not in ("left", "right"):
            px[:, w // 5:w // 5 + 2] = px[:, -w // 5 - 2:-w // 5] = (70, 44, 26)
        return px
    boxed(tack, 22, 41, 10, 3, 5, roll)
    save(f"{ASSETS}/textures/entity/tack.png", tack[..., :3], tack[..., 3])

    def ribs(side, h, w):
        """Hide between upright bones under a long one."""
        px = leather(h, w, f"hull{side}{w}", (122, 92, 60), False)
        for x in range(2, w, 9):
            px[:, x:x + 3] = bonework(h, len(range(x, min(w, x + 3))), f"rib{x}")
        px[:3] = bonework(3, w, "rail")[:h]
        return px
    boat = sheet(128, 64)
    boxed(boat, 0, 0, 28, 16, 3, lambda s, h, w: leather(h, w, f"floor{s}", (112, 84, 54), False))
    for v, w in ((19, 18), (27, 16), (35, 28), (43, 28)):
        boxed(boat, 0, v, w, 6, 2, ribs)
    for v in (0, 20):
        boxed(boat, 62, v, 2, 2, 18, lambda s, h, w: bonework(h, w, f"oar{s}"))
        put(boat, 62, v, 16, 13, leather(26, 32, "blade", (150, 116, 78)))
    save(f"{ASSETS}/textures/entity/bone_boat.png", boat[..., :3], boat[..., 3])

    wing = sheet(128, 64)
    for v, w, d, name in ((0, 22, 17, "inner"), (18, 20, 14, "outer")):
        h, a = d * R, w * R
        for side, x in (("top", d), ("under", d + w)):
            gy, gx = np.mgrid[0:h, 0:a]
            px = np.array((196, 156, 108), float)[None, None] * (0.72 + 0.3 * noise(name, a, h, 8) + 0.14 * rng(name).random((h, a)))[..., None]
            # Fingers of bone fan out from the leading edge; the skin sags between them.
            for k in range(4):
                line = np.abs(gx - (a * (0.12 + 0.26 * k) + (h - gy) * (0.2 - 0.12 * k)))
                px[line < 1.2] = (232, 220, 190)
                px[(line >= 1.2) & (line < 2.6)] *= 0.72
            f = (gx / a * 3.9) % 1
            keep = (gy if side == "top" else gy) > 5 * np.sin(np.pi * f) * (1 if name == "inner" else 1.4)
            if name == "outer":
                far = gx / a
                keep &= gy > h * 0.75 * far ** 2.2
            X = x * R
            wing[v * R:v * R + h, X:X + a, :3] = px * (1 if side == "top" else 0.8)
            wing[v * R:v * R + h, X:X + a, 3] = keep * 255
    boxed(wing, 0, 40, 2, 2, 20, lambda s, h, w: bonework(h, w, f"keel{s}"))
    boxed(wing, 44, 40, 22, 2, 2, lambda s, h, w: bonework(h, w, f"arm{s}"))
    boxed(wing, 44, 45, 20, 2, 2, lambda s, h, w: bonework(h, w, f"tip{s}"))
    save(f"{ASSETS}/textures/entity/glider.png", np.clip(wing[..., :3], 0, 255), wing[..., 3])


# ---- blocks ----------------------------------------------------------------------------------------------------

def blocks():
    v = noise("cap", 16, 16, 8) * 0.6 + noise("cap2", 16, 16, 2) * 0.4
    px = ramp(v, [(18, 78, 92), (24, 98, 110), (32, 120, 128), (44, 142, 146)])
    for x, y, r in ((3, 4, 2.2), (11, 2, 1.6), (8, 10, 2.7), (14, 12, 1.7), (2, 13, 1.5)):
        for j in range(16):
            for i in range(16):
                d = math.hypot((i - x + 8) % 16 - 8, (j - y + 8) % 16 - 8)
                if d < r:
                    px[j, i] = (196, 255, 238) if d < r * 0.55 else (112, 222, 208)
    block_texture("glowcap", px)
    px = ramp(v, [(40, 32, 58), (52, 42, 72), (66, 54, 88), (82, 68, 104)])
    for x, y, r in ((5, 3, 1.5), (12, 7, 2), (3, 11, 1.7), (9, 14, 1.2)):
        for j in range(16):
            for i in range(16):
                if math.hypot((i - x + 8) % 16 - 8, (j - y + 8) % 16 - 8) < r:
                    px[j, i] = (124, 106, 148)
    block_texture("duskcap", px)
    r = rng("stem")
    px = np.zeros((16, 16, 3))
    for x in range(16):
        tone = 0.78 + 0.24 * r.random() - (0.16 if x % 5 == 0 else 0)
        for y in range(16):
            px[y, x] = np.array((186, 196, 184)) * (tone + 0.08 * math.sin(y * 0.8 + x) + 0.05 * r.random())
    block_texture("glowcap_stem", px)
    px = ramp(noise("worms", 16, 16, 4) * 0.6 + noise("worms2", 16, 16, 2) * 0.4, [(38, 40, 46), (48, 51, 58), (58, 62, 70), (70, 75, 83)])
    r = rng("threads")
    for _ in range(9):
        x, y, n = r.integers(0, 16), r.integers(0, 12), r.integers(3, 8)
        for k in range(n):
            px[(y + k) % 16, x] = np.array((70, 190, 210)) * (0.45 + 0.55 * k / n)
        px[(y + n) % 16, x] = (214, 255, 250)
    block_texture("glowworms", px)

    c = Canvas()
    for x, h, bend in ((3, 6, -1), (5, 10, -1), (8, 13, 0), (10, 9, 1), (13, 7, 1), (7, 5, 0)):
        for k in range(h):
            px_x = x + bend * (k / h) ** 2 * 2
            c.put(px_x, 15 - k, (44 + 5 * k, 82 + 7 * k, 92 + 6 * k))
        tip = (x + bend * 2, 15 - h)
        for dx, dy in ((0, 0), (-1, 0), (1, 0), (0, -1)):
            c.put(tip[0] + dx, tip[1] + dy, (130, 238, 220) if (dx, dy) != (0, 0) else (232, 255, 246))
    block_texture("spore_tuft", c.rgb, c.a)

    # Light that rises: sixteen frames, each a pixel further up.
    base = noise("under", 16, 16, 8) * 0.5 + np.repeat(rng("streak").random((1, 16)), 16, 0) * 0.5
    frames, alphas = [], []
    for k in range(16):
        g = np.roll(base * 0.6 + 0.4 * noise("under2", 16, 16, 4), -k, 0)
        frames.append(np.array((40, 170, 190))[None, None] + np.array((150, 80, 60))[None, None] * np.clip(g * 1.6 - 0.5, 0, 1)[..., None])
        alphas.append(110 + 90 * g)
    block_texture("undertow", np.vstack(frames), np.vstack(alphas))
    dump(f"{ASSETS}/textures/block/undertow.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})
    model("block", "undertow", {"parent": "minecraft:block/cube_all", "textures": {"all": L + "block/undertow"}})
    # Inside the funnel there is nothing to see but the whirl itself, which MaelstromRenderer draws.
    model("block", "undertow_down", {"textures": {"particle": L + "block/undertow"}})
    blockstate("undertow", {"variants": {"up=true": {"model": L + "block/undertow"}, "up=false": {"model": L + "block/undertow_down"}}})
    whirl()

    for n in ("glowcap", "duskcap", "glowcap_stem", "glowworms"):
        blockstate(n, {"variants": {"": {"model": f"{L}block/{n}"}}})
        model("block", n, {"parent": "minecraft:block/cube_all", "textures": {"all": f"{L}block/{n}"}})
        model("item", n, {"parent": f"{L}block/{n}"})
    blockstate("spore_tuft", {"variants": {"": {"model": L + "block/spore_tuft"}}})
    model("block", "spore_tuft", {"parent": "minecraft:block/cross", "textures": {"cross": L + "block/spore_tuft"}})
    model("item", "spore_tuft", {"parent": "minecraft:item/generated", "textures": {"layer0": L + "block/spore_tuft"}})

    iron = ramp(noise("jaw", 16, 16, 4) * 0.5 + rng("jaw").random((16, 16)) * 0.5, [(56, 50, 48), (74, 66, 62), (94, 86, 82), (118, 110, 104)])
    block_texture("beast_trap", iron)

    def cube(a, b, tex="#0", rot=None):
        out = {"from": list(a), "to": list(b), "faces": {f: {"texture": tex} for f in ("north", "south", "east", "west", "up", "down")}}
        if rot:
            out["rotation"] = rot
        return out
    plate = [cube((6, 0, 6), (10, 1, 10)), cube((0, 0, 7), (6, 0.8, 9)), cube((10, 0, 7), (16, 0.8, 9)), cube((-0.5, 0, 6.4), (1, 2.4, 9.6)), cube((15, 0, 6.4), (16.5, 2.4, 9.6))]
    opened = plate + [cube((1, 0.6, 1), (15, 1.6, 2)), cube((1, 0.6, 14), (15, 1.6, 15)), cube((1, 0.6, 2), (2, 1.6, 7)), cube((14, 0.6, 2), (15, 1.6, 7)), cube((1, 0.6, 9), (2, 1.6, 14)), cube((14, 0.6, 9), (15, 1.6, 14))]
    shut = plate + [cube((1, 8, 6.4), (15, 9, 7.4)), cube((1, 8, 8.6), (15, 9, 9.6)), cube((1, 1, 6.4), (2, 8, 7.4)), cube((14, 1, 6.4), (15, 8, 7.4)), cube((1, 1, 8.6), (2, 8, 9.6)), cube((14, 1, 8.6), (15, 8, 9.6))]
    for x in range(2, 14, 2):
        opened += [cube((x + 0.5, 1.6, 1.1), (x + 1.4, 4, 1.9)), cube((x + 0.5, 1.6, 14.1), (x + 1.4, 4, 14.9))]
        shut += [cube((x + 0.5, 8.1, 7.4), (x + 1.4, 8.9, 8.6))]
    tex = {"0": L + "block/beast_trap", "particle": L + "block/beast_trap"}
    model("block", "beast_trap", {"parent": "minecraft:block/block", "textures": tex, "elements": opened})
    model("block", "beast_trap_shut", {"parent": "minecraft:block/block", "textures": tex, "elements": shut})
    model("item", "beast_trap", {"parent": L + "block/beast_trap"})
    blockstate("beast_trap", {"variants": {"open=true": {"model": L + "block/beast_trap"}, "open=false": {"model": L + "block/beast_trap_shut"}}})

    stone = {"0": "minecraft:block/polished_deepslate", "1": "minecraft:block/chiseled_deepslate", "2": L + "block/amberite_block", "particle": "minecraft:block/polished_deepslate"}
    model("block", "skeleton_stand", {"parent": "minecraft:block/block", "textures": stone, "elements": [cube((0, 0, 0), (16, 2, 16)), cube((1, 2, 1), (15, 4, 15), "#1"), cube((0.5, 4, 0.5), (15.5, 6, 15.5)), cube((6, 2.4, 0.8), (10, 3.6, 15.2), "#2"), cube((0.8, 2.4, 6), (15.2, 3.6, 10), "#2")]})
    model("item", "skeleton_stand", {"parent": L + "block/skeleton_stand"})
    blockstate("skeleton_stand", {"variants": {"": {"model": L + "block/skeleton_stand"}}})
    case = {"0": "minecraft:block/dark_oak_planks", "1": "minecraft:block/glass", "particle": "minecraft:block/dark_oak_planks"}
    glass = {"from": [1, 3, 1], "to": [15, 15, 15], "faces": {f: {"texture": "#1"} for f in ("north", "south", "east", "west", "up")}}
    model("block", "display_case", {"parent": "minecraft:block/block", "textures": case, "elements": [cube((0, 0, 0), (16, 3, 16)), glass] + [cube((x, 3, z), (x + 1, 16, z + 1)) for x in (0, 15) for z in (0, 15)]
        + [cube((1, 15, 0), (15, 16, 1)), cube((1, 15, 15), (15, 16, 16)), cube((0, 15, 1), (1, 16, 15)), cube((15, 15, 1), (16, 16, 15))]})
    model("item", "display_case", {"parent": L + "block/display_case"})
    blockstate("display_case", {"variants": {"": {"model": L + "block/display_case"}}})
    board = {"0": "minecraft:block/dark_oak_planks", "1": "minecraft:block/spruce_planks", "particle": "minecraft:block/dark_oak_planks"}
    model("block", "trophy", {"parent": "minecraft:block/block", "textures": board, "elements": [cube((2, 1, 15), (14, 15, 16)), cube((1, 3, 14.9), (15, 13, 16)), cube((3, 3, 14), (13, 13, 15), "#1"), cube((6, 1.6, 14.2), (10, 2.6, 15.2), "#1")]})
    plinth = {**board, "2": "minecraft:block/gold_block"}
    model("block", "trophy_stand", {"parent": "minecraft:block/block", "textures": plinth, "elements": [cube((2, 0, 2), (14, 1.4, 14)), cube((3, 1.4, 3), (13, 2.4, 13), "#1"), cube((2.4, 2.4, 2.4), (13.6, 3, 13.6)), cube((5.5, 1.5, 2.8), (10.5, 2.3, 3), "#2")]})
    blockstate("trophy", {"variants": {f"facing={d},standing={'true' if s else 'false'}": {"model": L + "block/trophy" + ("_stand" if s else ""), **({"y": y} if y else {})} for s in (False, True) for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    # In the hand and in the bag it is the head itself.
    hold = lambda r, t, s: {"rotation": list(r), "translation": list(t), "scale": [s, s, s]}
    model("item", "trophy", {"parent": "minecraft:builtin/entity", "gui_light": "front", "textures": {"particle": "minecraft:block/dark_oak_planks"}, "display": {
        "gui": hold((18, 38, 0), (0, 0, 0), 0.98), "ground": hold((0, 0, 0), (0, 3, 0), 0.5), "fixed": hold((0, 0, 0), (0, 0, 0), 0.9), "head": hold((0, 180, 0), (0, 13, 0), 1.2),
        "thirdperson_righthand": hold((60, 0, 0), (0, 2, -2), 0.5), "thirdperson_lefthand": hold((60, 0, 0), (0, 2, -2), 0.5),
        "firstperson_righthand": hold((0, 40, 0), (0, 3, 0), 0.6), "firstperson_lefthand": hold((0, -40, 0), (0, 3, 0), 0.6)}})


# ---- data ------------------------------------------------------------------------------------------------------

BONES = ("tyrannosaur", "triceratops", "stegosaurus", "brachiosaurus", "ankylosaurus", "dakotaraptor", "pteranodon", "mammoth", "plesiosaur", "mosasaur")
STUDIED = content.BEASTS + ("plesiosaur", "ichthyosaur", "harker", "mosasaur", "ashfang", "moss_matriarch", "rootmaw")


def loot():
    def table(path, kind, *pools):
        dump(f"{DATA}/lostworld/loot_table/{path}.json", {"type": M + kind, "pools": list(pools)})

    skull = lambda n, w=1: entry("fossil_skull", w, extra=[{"function": "minecraft:set_components", "components": {L + "species": L + n}}])
    table("archaeology/giants", "archaeology", pool(1, *(skull(n) for n in BONES), entry("fossil_spine", 4), entry("fossil_ribs", 4), entry("fossil_limbs", 4), entry("fossil_tail", 4), entry(M + "bone", 5), entry("raw_amberite", 3), entry(M + "emerald", 2)))
    table("chests/sunken_hoard", "chest", pool((5, 8), entry(M + "gold_ingot", 9, 3, 10), entry(M + "emerald", 7, 2, 8), entry(M + "lapis_lazuli", 5, 4, 12), entry(M + "prismarine_crystals", 6, 3, 8), entry(M + "prismarine_shard", 6, 3, 9), entry(M + "nautilus_shell", 4, 1, 3), entry("amberite_ingot", 6, 1, 4), entry(M + "diamond", 4, 1, 3), entry(M + "leather", 4, 2, 6)),
          pool(1, entry(M + "trident", 1), entry(M + "heart_of_the_sea", 2), entry(M + "fishing_rod", 3, 1, 1, content.ENCHANT), entry(M + "book", 4, 1, 1, content.ENCHANT), entry("smoke_bomb", 4, 2, 5), entry("lure", 2)), pool(1, entry("torn_page"), chance=0.5))
    table("chests/mosasaur_hoard", "chest", pool((5, 8), entry("amberite_ingot", 8, 3, 7), entry(M + "diamond", 7, 2, 6), entry(M + "gold_block", 4, 1, 3), entry(M + "experience_bottle", 6, 5, 12), entry(M + "nautilus_shell", 6, 2, 5), entry(M + "sponge", 4, 1, 3)),
          pool(1, entry(M + "heart_of_the_sea", 3), entry(M + "netherite_scrap", 3, 1, 2), entry(M + "totem_of_undying", 2), entry(M + "enchanted_golden_apple", 1)), pool(1, skull("mosasaur"), skull("plesiosaur"), chance=0.5))
    table("chests/castaway", "chest", pool(1, entry("sea_chart")), pool((1, 2), entry("torn_page")), pool((4, 7), entry(M + "torch", 9, 6, 16), entry(M + "cooked_cod", 8, 2, 6), entry(M + "dried_kelp", 6, 3, 9), entry(M + "string", 6, 2, 6), entry(M + "bone", 7, 3, 8), entry("dino_hide", 6, 2, 5), entry(M + "ink_sac", 3, 1, 4)),
          pool(1, entry("bone_boat", 3), entry(M + "brush", 4), entry("smoke_bomb", 4, 2, 4)))
    # What stands about in the barrels of a camp.
    table("chests/camp_supplies", "chest", pool((2, 4), entry(M + "torch", 8, 3, 10), entry(M + "bread", 7, 1, 4), entry(M + "coal", 7, 2, 7), entry(M + "string", 5, 1, 4), entry("dino_hide", 5, 1, 3), entry("cooked_dino_meat", 6, 1, 3), entry(M + "arrow", 5, 3, 9), entry(M + "iron_nugget", 5, 3, 9), entry(M + "paper", 4, 1, 4)))
    smelt = [{"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}]}]
    table("entities/plesiosaur", "entity", pool(1, entry("dino_meat", 1, 3, 6, smelt)), pool(1, entry("dino_hide", 1, 2, 4)), pool(1, entry(M + "bone", 1, 1, 4)))
    table("entities/ichthyosaur", "entity", pool(1, entry(M + "cod", 1, 1, 3, smelt)), pool(1, entry("dino_hide", 1, 0, 2)))
    table("entities/harker", "entity", pool(1, entry("silent_membrane", 1, 1, 3)), pool(1, entry("dino_meat", 1, 1, 3, smelt)), pool(1, entry(M + "bone", 1, 1, 3)))
    table("entities/mosasaur", "entity", pool(1, entry("mosasaur_fang", 1, 2, 3)), pool(1, entry("dino_hide", 1, 8, 14)), pool(1, entry("dino_meat", 1, 8, 16, smelt)), pool(1, entry("amberite_ingot", 1, 4, 9)))
    for n in ("glowcap_stem", "glowworms", "spore_tuft", "beast_trap", "skeleton_stand", "display_case"):
        dump(f"{DATA}/lostworld/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": L + n}]}]})
    for n in ("glowcap", "duskcap"):
        dump(f"{DATA}/lostworld/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": L + n}]}]})
    dump(f"{DATA}/minecraft/tags/entity_type/can_breathe_under_water.json", {"values": [L + n for n in ("plesiosaur", "ichthyosaur", "mosasaur", "dunkleosteus", "archelon", "giant_squid", "ammonite", "trilobite")]})
    dump(f"{DATA}/lostworld/loot_table/grant_charm.json", {"type": "minecraft:advancement_reward", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": L + "naturalist_charm"}]}]})


# Added to the lists content.py writes, path: ids.
TAGS = {
    "block/mineable/pickaxe": ("glowworms", "beast_trap", "skeleton_stand"),
    "block/mineable/axe": ("glowcap", "duskcap", "glowcap_stem", "display_case", "trophy"),
    "block/mineable/hoe": ("spore_tuft",),
    "item/enchantable/durability": ("lure", "bone_glider"),
    **{f"item/{slot}_armor": tuple(f"{s}_{n}" for s in SETS) for slot, n in (("head", "helmet"), ("chest", "chestplate"), ("leg", "leggings"), ("foot", "boots"))},
}
FOLIAGE = ("glowcap", "duskcap", "glowcap_stem", "spore_tuft")


def recipes(shaped):
    a, h, leather_, s = "amberite_ingot", "dino_hide", M + "leather", M + "string"
    shaped("beast_saddle", ["HHH", "SLS", "A A"], {"H": h, "S": s, "L": leather_, "A": a})
    shaped("pack_bags", ["HSH", "H H", "HAH"], {"H": h, "S": s, "A": a})
    shaped("barding", ["AHA", "HHH", "A A"], {"A": a, "H": h})
    shaped("lure", ["  B", " HB", "AS "], {"B": M + "bone", "H": h, "A": a, "S": s})
    shaped("smoke_bomb", [" S ", "CGC", " A "], {"S": s, "C": M + "charcoal", "G": M + "gunpowder", "A": "ash_block"}, 4, "misc")
    shaped("bone_glider", ["BBB", "HSH", "H H"], {"B": M + "bone", "H": h, "S": s})
    shaped("bone_boat", ["B B", "BHB", "HHH"], {"B": M + "bone", "H": h}, 1, "misc")
    shaped("beast_trap", ["I I", "ACA", "I I"], {"I": M + "iron_ingot", "A": a, "C": M + "chain"}, 2, "misc")
    shaped("skeleton_stand", ["DDD", " A ", "DDD"], {"D": M + "polished_deepslate", "A": a}, 1, "misc")
    shaped("display_case", ["GGG", "G G", "PPP"], {"G": M + "glass_pane", "P": M + "dark_oak_planks"}, 1, "misc")
    import tides
    tides.recipes(shaped)
    import lineage
    lineage.recipes(shaped)
    import glacier
    glacier.recipes(shaped)
    import expedition
    expedition.recipes(shaped)
    import eras
    import sky
    import deep
    eras.recipes(shaped)
    sky.recipes(shaped)
    deep.recipes(shaped)
    shapes = {"helmet": ["HHH", "X X"], "chestplate": ["H H", "XYX", "HHH"], "leggings": ["HHH", "X X", "H H"], "boots": ["X X", "H H"]}
    for name, x, y in (("shadow", "silent_membrane", "silent_membrane"), ("rider", M + "gold_ingot", "amberite_ingot"), ("firewalker", M + "magma_cream", "amberite_block")):
        for piece, pattern in shapes.items():
            shaped(f"{name}_{piece}", pattern, {"H": h, "X": x, **({"Y": y} if piece == "chestplate" else {})})
    dump(f"{DATA}/lostworld/recipe/sea_chart.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [{"item": M + "map"}, {"item": M + "kelp"}], "result": {"id": L + "sea_chart", "count": 1}})
    dump(f"{DATA}/lostworld/recipe/trident.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": ["FFF", " P ", " P "], "key": {"F": {"item": L + "mosasaur_fang"}, "P": {"item": M + "prismarine_shard"}}, "result": {"id": M + "trident", "count": 1}})


def world():
    dump(f"{DATA}/lostworld/dimension_type/hushed_sea.json", {
        "ultrawarm": False, "natural": False, "coordinate_scale": 1.0, "has_skylight": False, "has_ceiling": True, "ambient_light": 0.12, "fixed_time": 18000, "monster_spawn_light_level": 0,
        "monster_spawn_block_light_limit": 0, "piglin_safe": False, "bed_works": True, "respawn_anchor_works": False, "has_raids": False, "logical_height": 224, "min_y": -64, "height": 256,
        "infiniburn": "#minecraft:infiniburn_overworld", "effects": L + "hushed_sea"})
    dump(f"{DATA}/lostworld/dimension/hushed_sea.json", {"type": L + "hushed_sea", "generator": {"type": L + "hushed_sea"}})

    def biome(name, fog, water, grass, ambient, additions, music, squid):
        dump(f"{DATA}/lostworld/worldgen/biome/{name}.json", {
            "has_precipitation": False, "temperature": 0.5, "downfall": 0.5,
            "effects": {"fog_color": fog, "sky_color": 0, "water_color": water[0], "water_fog_color": water[1], "grass_color": grass, "foliage_color": grass, "ambient_sound": L + ambient,
                        "mood_sound": {"sound": "minecraft:ambient.cave", "tick_delay": 9000, "block_search_extent": 8, "offset": 2.0},
                        "additions_sound": {"sound": L + additions[0], "tick_chance": additions[1]},
                        "music": {"sound": L + music, "min_delay": 1200, "max_delay": 5000, "replace_current_music": False}},
            "carvers": {}, "features": [], "creature_spawn_probability": 0.0, "spawn_costs": {},
            "spawners": {"monster": [], "creature": [], "ambient": [], "axolotls": [], "misc": [], "water_creature": [],
                         "underground_water_creature": [{"type": "minecraft:glow_squid", "weight": 10, "minCount": 2, "maxCount": 4}] if squid else [],
                         "water_ambient": [{"type": "minecraft:cod", "weight": 10, "minCount": 3, "maxCount": 6}, {"type": "minecraft:salmon", "weight": 6, "minCount": 2, "maxCount": 4}] if squid else []}})

    biome("hushed_sea", 0x0B1720, (0x1E6E86, 0x06222E), 0x4E8A74, "ambient.sea_drone", ("ambient.distant_roar", 0.0006), "music.sea", True)
    biome("pale_shore", 0x0C1922, (0x2A7F90, 0x08262F), 0x5E9A80, "ambient.sea_drone", ("ambient.chasm_echo", 0.0015), "music.sea", True)
    biome("spore_thicket", 0x05080D, (0x23606A, 0x061A20), 0x3E7A78, "ambient.sea_drone", ("ambient.spore_rustle", 0.004), "music.thicket", False)
    import tides
    tides.world(biome)
    biome("giants_graveyard", 0x2E2A26, (0x2E6A70, 0x0A2024), 0x8A8A5E, "ambient.sea_drone", ("ambient.bone_wind", 0.003), "music.sea", False)


ADVANCEMENTS = {
    "sea": ("root", "glowcap", "task", {"trigger": "minecraft:changed_dimension", "conditions": {"to": L + "hushed_sea"}},
            ("Deeper Still", "Go down the Sinkhole to the Hushed Sea"), ("Ещё глубже", "Спуститесь через Провал к Безмолвному морю")),
    "mosasaur": ("sea", "mosasaur_fang", "challenge", ("mosasaur",), ("Still Waters", "Defeat the Deep Maw"), ("Тихая вода", "Победите Глубинную Пасть")),
    "harker": ("sea", "silent_membrane", "goal", ("harker",), ("Not a Sound", "Defeat a Harker"), ("Ни звука", "Победите Слухача")),
    "saddle": ("root", "beast_saddle", "goal", {"trigger": "minecraft:started_riding", "conditions": {"player": [{"condition": "minecraft:any_of", "terms": [
        {"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"vehicle": {"type": L + n}}} for n in content.BEASTS if n not in ("pteranodon", "troodon", "archaeopteryx")]}]}},
               ("In the Saddle", "Ride a beast you have raised or won over"), ("В седле", "Прокатитесь на звере, которого вырастили или приручили")),
    "alpha": ("root", "trophy", "goal", {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": L + "trophy"}]}},
              ("Head of the Herd", "Take a trophy from an alpha"), ("Глава стада", "Добудьте трофей с альфы")),
}


def advancements():
    """The two that Naturalist.java hands out."""
    never = {"trigger": "minecraft:impossible"}
    for n, icon, criteria, extra in (("skeleton", "fossil_skull", {"done": never}, {}), ("naturalist", "guide_book", {s: never for s in STUDIED}, {"rewards": {"loot": [L + "grant_charm"], "experience": 300}})):
        dump(f"{DATA}/lostworld/advancement/{n}.json", {"parent": L + ("sea" if n == "skeleton" else "root"), "display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"},
            "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": "challenge"}, "criteria": criteria, **extra})


def whirl():
    """Streaks that run around the wall of the funnel, and the spiral at its bottom."""
    n = 128
    y, x = np.mgrid[0:n, 0:n]
    # Foam in long slanted threads; both directions wrap around.
    foam = np.zeros((n, n))
    r = rng("foam")
    for _ in range(150):
        cx, cy, length, thick, power = r.integers(0, n), r.integers(0, n), r.integers(14, 58), r.uniform(0.6, 2.2), r.uniform(0.25, 1)
        for k in range(length):
            f = math.sin(math.pi * k / length)
            px_x, px_y = (cx + k) % n, cy + k * 0.16 + 1.6 * math.sin(k * 0.12 + cx)
            for d in range(-3, 4):
                foam[int(px_y + d) % n, px_x] = max(foam[int(px_y + d) % n, px_x], power * f * max(0, 1 - abs(d) / (thick * f + 0.6)))
    deep = noise("whirl", n, n, 16) * 0.6 + noise("whirl2", n, n, 32) * 0.4
    foam = np.round(foam * 6) / 6
    rgb = np.array((46, 142, 160))[None, None] * (0.75 + 0.5 * deep[..., None]) * (1 - foam[..., None]) + np.array((232, 252, 250))[None, None] * foam[..., None]
    save(f"{ASSETS}/textures/entity/whirl.png", rgb, np.clip(150 + 105 * foam + 40 * deep, 0, 255))
    # The eye: three arms winding into the dark, light at the edge and a black heart.
    dx, dy = x - n / 2 + 0.5, y - n / 2 + 0.5
    d = np.hypot(dx, dy) / (n / 2)
    turn = np.arctan2(dy, dx) / (2 * np.pi)
    arm = (turn * 3 + 1.15 * np.log(np.maximum(d, 0.03)) + 0.12 * (noise("eye", n, n, 16) - 0.5)) % 1
    line = np.clip(1 - np.abs(arm - 0.5) * 3.4, 0, 1) ** 1.3
    thin = np.clip(1 - np.abs((arm * 2 + 0.3) % 1 - 0.5) * 5, 0, 1) * 0.45
    glow = np.round(np.clip(np.maximum(line, thin), 0, 1) * np.clip(d * 1.5, 0, 1) * 7) / 7
    dark = np.array((8, 34, 52))[None, None] * (0.35 + 0.9 * d[..., None]) + np.array((14, 84, 104))[None, None] * np.clip(d, 0, 1)[..., None] ** 2
    rgb = dark * (1 - glow[..., None]) + np.array((150, 244, 236))[None, None] * glow[..., None]
    rgb[d < 0.1] = (2, 10, 18)
    save(f"{ASSETS}/textures/entity/maelstrom.png", rgb, np.where(d < 1, 255, 0))
    # The block itself, seen where the great spiral does not reach.
    frames = []
    base = noise("mael", 16, 16, 4)
    for k in range(16):
        g = np.roll(base, k, 1) * 0.6 + np.roll(noise("mael2", 16, 16, 8), -k, 0) * 0.4
        frames.append(ramp(g, [(6, 30, 46), (10, 50, 68), (18, 84, 102), (60, 160, 168)]))
    block_texture("maelstrom", np.vstack(frames))
    dump(f"{ASSETS}/textures/block/maelstrom.png.mcmeta", {"animation": {"frametime": 2, "interpolate": True}})
    model("block", "maelstrom", {"parent": "minecraft:block/cube_all", "textures": {"all": L + "block/maelstrom"}})
    blockstate("maelstrom", {"variants": {"": {"model": L + "block/maelstrom"}}})


def run():
    for n, rows in SPRITES.items():
        content.sprite(n, rows, ALL)
        if n != "trophy":
            model("item", n, {"parent": "minecraft:item/generated", "textures": {"layer0": f"{L}item/{n}"}})
    armour_sets()
    skins()
    blocks()
    loot()
    world()
    advancements()
    import tides
    tides.run()
    import lineage
    lineage.run()
    import seasons
    seasons.run()
    import glacier
    glacier.run()
    import expedition
    expedition.run()
    import eras
    import sky
    eras.run()
    sky.run()
    import deep
    deep.run()
