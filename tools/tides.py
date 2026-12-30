"""The second half of the Hushed Sea: reef, Abyss, drowned city, their beasts, shells, pages and songs. Lists are merged by add(), files written by run()."""
import math
import numpy as np
import content, depths
from content import E, I, L, M, R, T, entry, pool
from generate_assets import ASSETS, DATA, Canvas, block_texture, blockstate, dump, model, noise, ramp, rng, save


# ---- pictures of things ----------------------------------------------------------------------------------------

def shape(name, paint, edge=(34, 26, 30)):
    """paint(x, y) gives a colour or None, x and y from the middle of the picture. The outline comes by itself."""
    c = Canvas()
    for y in range(1, 15):
        for x in range(1, 15):
            got = paint(x - 7.5, y - 7.5)
            if got is not None:
                c.put(x, y, got)
    full = c.a > 0
    for y in range(16):
        for x in range(16):
            if not full[y, x] and any(0 <= x + i < 16 and 0 <= y + j < 16 and full[y + j, x + i] for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                c.put(x, y, edge)
    save(f"{ASSETS}/textures/item/{name}.png", c.rgb, c.a)


def tone(colors, v):
    return colors[int(np.clip(v, 0, 0.999) * len(colors))]


def items():
    pearly = [(126, 120, 150), (176, 172, 196), (214, 214, 228), (240, 240, 246), (255, 255, 255)]
    shape("pearl", lambda x, y: tone(pearly, 0.62 - (x + y) * 0.085) if math.hypot(x, y) < 4.6 else None, (70, 62, 88))

    shell = [(104, 54, 36), (150, 86, 54), (196, 134, 84), (226, 178, 122), (246, 216, 168)]

    def ammonite(x, y):
        r, a = math.hypot(x, y), math.atan2(y, x)
        if r > 6.4 + 0.5 * a / math.pi:
            return None
        coil = (r / 2.5 - a / (2 * math.pi)) % 1
        if coil < 0.24:
            return shell[0]
        return tone(shell, 0.42 + 0.3 * math.sin(a * 13) - (x + y) * 0.035)
    shape("ammonite_shell", ammonite)

    plate = [(48, 40, 38), (78, 64, 54), (112, 90, 70), (148, 122, 92), (184, 158, 122)]

    def trilobite(x, y):
        w = 4.9 * math.sqrt(max(0, 1 - (y / 7.2) ** 2)) + (0.9 if y < -2.5 else 0)
        if abs(x) > w or abs(y) > 6.5:
            return None
        if y < -3.2:
            return (214, 170, 70) if abs(abs(x) - 2.5) < 0.6 and abs(y + 4.5) < 0.6 else tone(plate, 0.66 - x * 0.05)
        return tone(plate, (0.72 if int(y + 20) % 2 else 0.34) - x * 0.04 + (0.16 if abs(x) < 1.6 else 0))
    shape("trilobite_plate", trilobite)

    steel = [(52, 60, 62), (78, 90, 92), (110, 124, 124), (152, 166, 162), (200, 210, 202)]

    def jaw(x, y):
        # A curved blade of bone with two points.
        r = math.hypot(x + 3.5, y - 5.5)
        if 6.2 < r < 10.6 - (0.9 if x > 3 else 0) and x > -5 and y < 5.5:
            return (222, 206, 170) if r < 7.4 else tone(steel, 0.5 + (r - 8.6) * 0.2 - x * 0.03)
        if -5.6 < x < -2.5 and -5 < y < 1.5 + x * 0.6 + 3:
            return (236, 224, 194)
        return None
    shape("jaw_plate", jaw)

    horn = [(20, 14, 18), (42, 26, 28), (74, 42, 38), (116, 66, 48), (170, 112, 76)]

    def beak(x, y):
        upper = y > 0.09 * (x + 1) ** 2 - 5.5 and y < 0.22 * (x - 1) ** 2 - 1.5 + (4 if x > 3 else 0) and x < 5.5
        return tone(horn, 0.55 - y * 0.08 - x * 0.03) if upper and x > -6 else None
    shape("squid_beak", beak, (12, 8, 10))

    def harpoon(x, y):
        along, off = (x - y) / 1.414, (x + y) / 1.414
        if along > 2.6 and abs(off) < (8.8 - along) * 0.42:
            return tone(horn, 0.75 - off * 0.2)
        if 1.2 < along <= 2.6 and abs(off) < 1.5:
            return (214, 160, 60)
        if -8.4 < along <= 1.2 and abs(off) < 0.75:
            return (128, 92, 58) if int(along + 20) % 3 else (90, 62, 40)
        if -5 < along < -3 and abs(off) < 1.5:
            return (222, 208, 176)
        return None
    shape("depth_harpoon", harpoon)

    pink = [(140, 74, 74), (190, 112, 98), (226, 160, 128), (246, 204, 168), (255, 234, 210)]

    def conch(x, y):
        along, off = (x - y) / 1.414, (x + y) / 1.414
        w = 4.7 * max(0, 1 - ((along + 1) / 7.6) ** 2)
        if abs(off) > w or abs(along) > 7.6:
            return None
        if off > 0.4 and -5 < along < 3 and off < w - 1:
            return (238, 124, 116) if off < 2 else (250, 176, 156)
        return tone(pink, 0.6 + (0.22 if int(along * 0.9 + off * 0.5 + 20) % 2 else -0.1) - off * 0.06)
    shape("conch", conch)

    glow = [(14, 70, 96), (22, 122, 146), (50, 184, 192), (130, 236, 222), (230, 255, 248)]

    def heart(x, y):
        X, Y = x / 5.9, -(y - 0.6) / 5.6
        if (X * X + Y * Y - 1) ** 3 - X * X * Y ** 3 > 0.02:
            return None
        swirl = math.sin(math.hypot(x + 1, y) * 1.5 - math.atan2(y, x + 1) * 2)
        return tone(glow, 0.55 + 0.26 * swirl - (x + y) * 0.03)
    shape("tide_heart", heart, (8, 34, 54))

    r = rng("page")

    def torn(x, y):
        ragged = 5.4 + 0.7 * math.sin(y * 2.3) if x > 0 else 5.0
        if abs(x) > ragged or y < -6.4 or y > 5.7 + 0.8 * math.sin(x * 1.9):
            return None
        if y > -4.6 and y < 4 and int(y + 20) % 2 == 0 and -3.6 < x < 3.4 - (2.5 if y > 2 else 0) and r.random() < 0.88:
            return (92, 68, 50)
        return tone([(186, 160, 112), (210, 186, 138), (226, 206, 160)], 0.4 + 0.5 * r.random())
    shape("torn_page", torn, (84, 62, 40))

    for n in ("pearl", "ammonite_shell", "trilobite_plate", "jaw_plate", "squid_beak", "conch", "tide_heart", "torn_page"):
        model("item", n, {"parent": "minecraft:item/generated", "textures": {"layer0": f"{L}item/{n}"}})
    model("item", "depth_harpoon", {"parent": "minecraft:item/handheld", "textures": {"layer0": L + "item/depth_harpoon"}})

    # The effect's icon: a drop under a roof.
    c = Canvas(18, 18)
    for y in range(18):
        for x in range(18):
            dx, dy = x - 8.5, y - 10.5
            if math.hypot(dx, dy) < 4.6 or abs(dx) < (y - 3) * 0.55 and 3 <= y < 9:
                c.put(x, y, tone(glow, 0.6 - (dx + dy) * 0.06))
            elif 6.2 < math.hypot(dx, dy) < 7.6 and dy < 3:
                c.put(x, y, (226, 178, 122))
    save(f"{ASSETS}/textures/mob_effect/deep_calm.png", c.rgb, c.a)

    # Paper of the diary: stained, one edge torn.
    w, h = 176, 208
    v = noise("paper", w, h, 32) * 0.5 + noise("paper2", w, h, 8) * 0.3 + rng("paper3").random((h, w)) * 0.2
    px = np.array((222, 202, 158), float)[None, None] * (0.86 + 0.2 * v)[..., None]
    gy, gx = np.mgrid[0:h, 0:w]
    rim = np.minimum(np.minimum(gx, w - 1 - gx), np.minimum(gy, h - 1 - gy))
    px *= np.clip(0.72 + rim / 40, 0, 1)[..., None]
    for cx, cy, rad in ((138, 40, 25), (34, 176, 19)):
        d = np.hypot(gx - cx, gy - cy)
        px[np.abs(d - rad) < 1.6] *= 0.88
        px[d < rad] *= 0.96
    tear = 4 + 3 * noise("tear", w, h, 8)[:, :1] + 2 * rng("tear2").random((h, 1))
    keep = (gx < w - tear) & (gx >= 2) & (gy >= 2) & (gy < h - 2 - 3 * noise("tear3", w, h, 8)[:1, :])
    save(f"{ASSETS}/textures/gui/page.png", px, keep * 255.0)


# ---- blocks ----------------------------------------------------------------------------------------------------

STONE = [(38, 62, 64), (50, 80, 80), (64, 98, 94), (80, 116, 108), (98, 134, 122)]


def masonry(name, joints, seed=None):
    """Old teal stone; joints(x, y) is true where the mortar shows."""
    v = noise(seed or name, 16, 16, 4) * 0.55 + rng(name).random((16, 16)) * 0.45
    px = ramp(v, STONE)
    for y in range(16):
        for x in range(16):
            if joints(x, y):
                px[y, x] = np.array((26, 42, 46)) * (0.9 + 0.2 * v[y, x])
            elif joints(x, (y - 1) % 16) or joints((x - 1) % 16, y):
                px[y, x] = px[y, x] * 1.16
    return px


def cube(a, b, tex="#0", rot=None, faces=("north", "south", "east", "west", "up", "down")):
    out = {"from": list(a), "to": list(b), "faces": {f: {"texture": tex} for f in faces}}
    if rot:
        out["rotation"] = rot
    return out


def blocks():
    whole = []

    def plain(name, px):
        block_texture(name, px)
        whole.append(name)

    # Living coral: warm pores in a bright skin.
    for name, dark, mid, light in (("rose_glowcoral", (176, 42, 104), (236, 92, 146), (255, 196, 214)), ("azure_glowcoral", (24, 98, 176), (56, 164, 226), (190, 244, 255)), ("amber_glowcoral", (196, 96, 22), (246, 158, 50), (255, 232, 164))):
        v = noise(name, 16, 16, 4) * 0.7 + noise(name + "2", 16, 16, 2) * 0.3
        px = ramp(v, [dark, tuple((a + b) / 2 for a, b in zip(dark, mid)), mid, mid, tuple((a + b) / 2 for a, b in zip(light, mid))])
        r = rng(name)
        for _ in range(11):
            x, y = r.integers(0, 16, 2)
            px[y, x] = light
            for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                px[(y + j) % 16, (x + i) % 16] = px[(y + j) % 16, (x + i) % 16] * 0.45 + np.array(light) * 0.55
        plain(name, px)

    plain("sunken_bricks", masonry("sunken_bricks", lambda x, y: y % 8 == 7 or x == (7 if y < 8 else 15)))
    plain("sunken_tiles", masonry("sunken_tiles", lambda x, y: x % 8 == 7 or y % 8 == 7))
    # A wave that runs from block to block, cut into the stone.
    wave = lambda x: 7.5 - 3.4 * math.sin(x * math.pi / 4)
    px = masonry("sunken_relief", lambda x, y: y in (0, 15))
    for x in range(16):
        for y in range(2, 14):
            d = y - wave(x + 0.5)
            if abs(d) < 1.1:
                px[y, x] = (150, 196, 172)
            elif abs(d - 1.9) < 0.9:
                px[y, x] = np.array(STONE[0]) * 0.8
    plain("sunken_relief", px)

    px = masonry("seal_stone", lambda x, y: x in (0, 15) or y in (0, 15))
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if abs(r - 5) < 0.7 or abs(r - 2) < 0.6 or (abs(x - 7.5) < 0.6 or abs(y - 7.5) < 0.6) and 2 < r < 5:
                px[y, x] = (92, 232, 210) if abs(r - 5) < 0.7 else (54, 170, 164)
    plain("seal_stone", px)

    for name, iris, pupil, white in (("stone_eye", (54, 78, 80), (22, 34, 38), (112, 140, 130)), ("stone_eye_lit", (70, 226, 214), (240, 255, 250), (182, 246, 226))):
        px = masonry("stone_eye", lambda x, y: x in (0, 15) or y in (0, 15))
        for y in range(16):
            for x in range(16):
                dx, dy = abs(x - 7.5), abs(y - 7.5)
                lid = 4.6 * (1 - (dx / 7) ** 2)
                if name == "stone_eye":
                    # Shut: one curved line with lashes, not to be mistaken for an open one.
                    low = 7.5 + 2.6 * (1 - (dx / 7) ** 2)
                    if dx < 7 and abs(y - low) < 0.9 or dx in (1.5, 4.5) and low < y < low + 3.4:
                        px[y, x] = (16, 26, 30)
                    elif dx < 7 and dy < lid + 0.8 and y < low:
                        px[y, x] = np.array(iris) * (1.15 - 0.03 * dy)
                    continue
                if dx < 7 and dy < lid:
                    r = math.hypot(dx, dy)
                    px[y, x] = pupil if r < 1.5 else iris if r < 3.3 else white
                elif dx < 7 and dy < lid + 1.2:
                    px[y, x] = np.array(STONE[0]) * 0.7
        block_texture(name, px)
        model("block", name, {"parent": "minecraft:block/cube_all", "textures": {"all": L + "block/" + name}})
    blockstate("stone_eye", {"variants": {"lit=false": {"model": L + "block/stone_eye"}, "lit=true": {"model": L + "block/stone_eye_lit"}}})
    model("item", "stone_eye", {"parent": L + "block/stone_eye_lit"})

    px = masonry("tide_lock", lambda x, y: x in (0, 15) or y in (0, 15))
    for k in range(5):
        x = 2 + 2 * k + (k > 0) + (k > 2)
        up = k % 2 == 0
        px[3:12, x] = (24, 38, 42)
        px[3 if up else 9:6 if up else 12, x] = (244, 196, 92)
    px[13, 3:13] = (92, 232, 210)
    plain("tide_lock", px)

    px = masonry("beam_lens", lambda x, y: x in (0, 15) or y in (0, 15))
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r < 6:
                px[y, x] = (196, 146, 60) if r > 4.7 else np.array((90, 220, 214)) * max(0, r - 1) / 4 + np.array((244, 255, 250)) * (1 - max(0, r - 1) / 4)
    block_texture("beam_lens", px)
    model("block", "beam_lens", {"parent": "minecraft:block/orientable", "textures": {"front": L + "block/beam_lens", "side": L + "block/sunken_bricks", "top": L + "block/sunken_bricks"}})
    model("item", "beam_lens", {"parent": L + "block/beam_lens"})
    around = (("north", 0), ("east", 90), ("south", 180), ("west", 270))
    turned = lambda y: {"y": y} if y else {}
    blockstate("beam_lens", {"variants": {f"facing={d}": {"model": L + "block/beam_lens", **turned(y)} for d, y in around}})

    # The mirror: polished bronze in a frame, on a foot.
    gy, gx = np.mgrid[0:16, 0:16]
    shine = ((gx + gy) % 16) / 16
    px = np.array((198, 138, 70))[None, None] * (0.72 + 0.5 * noise("mirror", 16, 16, 8))[..., None]
    px[(shine > 0.3) & (shine < 0.48)] = (255, 228, 168)
    px[(shine > 0.56) & (shine < 0.62)] = (244, 206, 136)
    block_texture("bronze_mirror", px)
    tex = {"0": L + "block/bronze_mirror", "1": M + "block/oxidized_copper", "particle": L + "block/bronze_mirror"}
    for name, angle in (("bronze_mirror", 45), ("bronze_mirror_turned", -45)):
        rot = {"origin": [8, 8, 8], "axis": "y", "angle": angle}
        model("block", name, {"parent": "minecraft:block/block", "textures": tex, "elements": [
            cube((5, 0, 5), (11, 2, 11), "#1"), cube((7, 2, 7), (9, 3, 9), "#1"), cube((2, 3, 7.4), (14, 15, 8.6), "#0", rot),
            cube((1, 2, 7), (15, 3, 9), "#1", rot), cube((1, 15, 7), (15, 16, 9), "#1", rot), cube((1, 3, 7), (2, 15, 9), "#1", rot), cube((14, 3, 7), (15, 15, 9), "#1", rot)]})
    blockstate("bronze_mirror", {"variants": {"turned=false": {"model": L + "block/bronze_mirror"}, "turned=true": {"model": L + "block/bronze_mirror_turned"}}})
    model("item", "bronze_mirror", {"parent": L + "block/bronze_mirror"})

    v = noise("clam", 16, 16, 4)
    px = np.zeros((16, 16, 3))
    for x in range(16):
        px[:, x] = (np.array((196, 168, 152)) if x % 4 < 2 else np.array((146, 112, 116)))[None] * (0.82 + 0.3 * v[:, x])[:, None]
    block_texture("pearl_clam", px)
    block_texture("pearl_clam_inside", ramp(noise("clamin", 16, 16, 8), [(222, 170, 190), (238, 196, 208), (250, 222, 228)]))
    block_texture("pearl_shine", ramp((gx + gy) / 32, [(255, 255, 255), (238, 238, 248), (204, 202, 222)]))
    tex = {"0": L + "block/pearl_clam", "1": L + "block/pearl_clam_inside", "2": L + "block/pearl_shine", "particle": L + "block/pearl_clam"}

    def half(y0, rot=None, up="#0", down="#0"):
        out = []
        for a, b in (((2, y0, 1), (14, y0 + 2.4, 15)), ((1, y0, 3), (2, y0 + 2.4, 13)), ((14, y0, 3), (15, y0 + 2.4, 13))):
            c = cube(a, b, "#0", rot)
            c["faces"]["up"]["texture"], c["faces"]["down"]["texture"] = up, down
            out.append(c)
        return out
    lid = {"origin": [8, 2.4, 15], "axis": "x", "angle": -22.5}
    model("block", "pearl_clam", {"parent": "minecraft:block/block", "textures": tex, "elements": half(0, up="#1") + half(2.4)})
    model("block", "pearl_clam_open", {"parent": "minecraft:block/block", "textures": tex, "elements": half(0, up="#1") + half(2.4, lid, down="#1") + [cube((6.4, 2.4, 6), (9.6, 5.2, 9.2), "#2")]})
    blockstate("pearl_clam", {"variants": {f"facing={d},open={o}": {"model": L + "block/pearl_clam" + ("_open" if o == "true" else ""), **turned(y)} for d, y in around for o in ("true", "false")}})
    model("item", "pearl_clam", {"parent": L + "block/pearl_clam_open"})

    side = ramp(noise("smoker", 16, 16, 4) * 0.6 + rng("smoker").random((16, 16)) * 0.4, [(26, 24, 28), (38, 35, 40), (54, 50, 54), (78, 66, 58)])
    block_texture("smoker_side", side)
    top = side.copy()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r < 5:
                top[y, x] = (250, 150, 54) if 3.4 < r else (110, 34, 16) if 2.2 < r else (10, 6, 8)
    block_texture("smoker_top", top)
    model("block", "smoker", {"parent": "minecraft:block/cube_bottom_top", "textures": {"side": L + "block/smoker_side", "bottom": L + "block/smoker_side", "top": L + "block/smoker_top"}})
    blockstate("smoker", {"variants": {"": {"model": L + "block/smoker"}}})
    model("item", "smoker", {"parent": L + "block/smoker"})

    for n in whole:
        blockstate(n, {"variants": {"": {"model": f"{L}block/{n}"}}})
        model("block", n, {"parent": "minecraft:block/cube_all", "textures": {"all": f"{L}block/{n}"}})
        model("item", n, {"parent": f"{L}block/{n}"})


# ---- data ------------------------------------------------------------------------------------------------------

DROPS = ("rose_glowcoral", "azure_glowcoral", "amber_glowcoral", "pearl_clam", "smoker", "sunken_bricks", "sunken_tiles", "sunken_relief", "stone_eye", "bronze_mirror", "beam_lens", "tide_lock")


def loot():
    def table(path, kind, *pools):
        dump(f"{DATA}/lostworld/loot_table/{path}.json", {"type": M + kind, "pools": list(pools)})

    book = lambda w: entry(M + "book", w, 1, 1, content.ENCHANT)
    page = lambda chance: pool(1, entry("torn_page"), chance=chance)
    table("chests/sunken_house", "chest", pool((3, 6), entry("pearl", 6, 1, 2), entry(M + "gold_nugget", 7, 4, 14), entry(M + "prismarine_shard", 6, 2, 6), entry(M + "copper_ingot", 7, 3, 9), entry(M + "emerald", 4, 1, 4), entry("ammonite_shell", 5, 1, 3), entry("trilobite_plate", 5, 1, 3),
          entry(M + "lapis_lazuli", 4, 2, 7)), page(0.35))
    table("chests/bell_tower", "chest", pool((3, 5), entry("pearl", 6, 2, 4), entry(M + "gold_ingot", 6, 2, 6), entry(M + "bell", 2), entry(M + "spyglass", 3), entry("amberite_ingot", 5, 1, 3), entry(M + "sea_lantern", 5, 1, 3)), pool(1, book(3), entry(M + "nautilus_shell", 4, 1, 3)), page(0.6))
    table("chests/city_treasury", "chest", pool((5, 8), entry("pearl", 8, 3, 8), entry(M + "gold_ingot", 8, 4, 12), entry(M + "emerald", 7, 3, 10), entry(M + "diamond", 6, 2, 5), entry("amberite_ingot", 6, 3, 7), entry(M + "gold_block", 3, 1, 2), entry(M + "nautilus_shell", 4, 1, 3), entry(M + "sea_lantern", 3, 2, 5)),
          pool(1, book(5), entry(M + "netherite_scrap", 2), entry(M + "golden_apple", 4, 1, 3), entry(M + "sniffer_egg", 1)))
    table("chests/city_heart", "chest", pool(1, entry("tide_heart")), pool(1, book(1)), pool(2, entry(M + "diamond", 1, 3, 6), entry("pearl", 1, 6, 10)))
    table("chests/singing_cove", "chest", pool(1, entry("conch", 2), entry(M + "heart_of_the_sea", 1), entry("pearl", 2, 6, 12)), pool((3, 6), entry("pearl", 7, 2, 5), entry(M + "nautilus_shell", 5, 1, 3), entry(M + "amethyst_shard", 6, 4, 12), entry("ammonite_shell", 5, 2, 4), entry(M + "diamond", 3, 1, 3)), page(0.5))
    table("chests/trench_hoard", "chest", pool((4, 7), entry(M + "raw_gold", 6, 4, 10), entry(M + "raw_copper", 6, 5, 14), entry(M + "diamond", 6, 2, 5), entry("raw_amberite", 6, 3, 8), entry(M + "obsidian", 4, 2, 6), entry("jaw_plate", 3, 1, 2), entry("trilobite_plate", 5, 2, 4)),
          pool(1, entry(M + "netherite_scrap", 3, 1, 2), entry(M + "ancient_debris", 1), book(4), entry(M + "experience_bottle", 5, 4, 10)), page(0.3))
    table("pots/city", "chest", pool(1, entry("pearl", 2), entry(M + "gold_nugget", 5, 2, 8), entry(M + "emerald", 3, 1, 2), entry(M + "prismarine_crystals", 5, 1, 4), entry(M + "glow_ink_sac", 4, 1, 2), entry("ammonite_shell", 2)))

    smelt = [{"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}]}]
    table("entities/dunkleosteus", "entity", pool(1, entry("jaw_plate", 1, 1, 2)), pool(1, entry(M + "cod", 1, 3, 7, smelt)), pool(1, entry(M + "bone", 1, 2, 5)))
    table("entities/archelon", "entity", pool(1, entry(M + "turtle_scute", 1, 2, 5)), pool(1, entry("dino_meat", 1, 3, 6, smelt)), pool(1, entry("dino_hide", 1, 2, 4)))
    table("entities/giant_squid", "entity", pool(1, entry("squid_beak")), pool(1, entry(M + "ink_sac", 1, 6, 14)), pool(1, entry(M + "glow_ink_sac", 1, 3, 8)), pool(1, entry("pearl", 1, 2, 5)))
    table("entities/ammonite", "entity", pool(1, entry("ammonite_shell")), pool(1, entry(M + "ink_sac"), chance=0.4))
    table("entities/trilobite", "entity", pool(1, entry("trilobite_plate")))
    for n in DROPS:
        dump(f"{DATA}/lostworld/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": L + n}]}]})
    dump(f"{DATA}/lostworld/damage_type/pressure.json", {"message_id": "lostworld.pressure", "exhaustion": 0.1, "scaling": "never", "effects": "drowning"})
    for t in ("bypasses_armor", "no_knockback"):
        dump(f"{DATA}/minecraft/tags/damage_type/{t}.json", {"values": [L + "pressure"]})
    dump(f"{DATA}/minecraft/tags/worldgen/biome/allows_tropical_fish_spawns_at_any_height.json", {"values": [L + "shining_reef"]})


def recipes(shaped):
    a, t, p, j = "ammonite_shell", "trilobite_plate", "pearl", "jaw_plate"
    shaped("shellguard_helmet", ["TTT", "PAP"], {"T": t, "P": p, "A": a})
    shaped("shellguard_chestplate", ["A A", "TJT", "TTT"], {"T": t, "J": j, "A": a})
    shaped("shellguard_leggings", ["TTT", "A A", "T T"], {"T": t, "A": a})
    shaped("shellguard_boots", ["T T", "A A"], {"T": t, "A": a})
    shaped("depth_harpoon", [" AB", " SA", "S  "], {"A": "amberite_ingot", "B": "squid_beak", "S": M + "stick"})
    shaped("bronze_mirror", ["CGC", "CPC", " C "], {"C": M + "copper_ingot", "G": M + "glass_pane", "P": p}, 1, "misc")


def world(biome):
    biome("shining_reef", 0x16414C, (0x2FC6D2, 0x0E5A6C), 0x6CC08A, "ambient.sea_drone", ("ambient.spore_rustle", 0.0008), "music.sea", True)
    biome("abyss", 0x020508, (0x0E3A4C, 0x010407), 0x3E6A64, "ambient.sea_drone", ("ambient.distant_roar", 0.002), "music.sea", False)


# ---- words -----------------------------------------------------------------------------------------------------

NEW = ("dunkleosteus", "archelon", "giant_squid", "ammonite", "trilobite")

NAMES = {
    "block": {
        "rose_glowcoral": ("Rose Glowcoral", "Розовый светокоралл"), "azure_glowcoral": ("Azure Glowcoral", "Лазурный светокоралл"), "amber_glowcoral": ("Amber Glowcoral", "Янтарный светокоралл"),
        "pearl_clam": ("Pearl Clam", "Жемчужница"), "smoker": ("Black Smoker", "Чёрный курильщик"), "sunken_bricks": ("Sunken Bricks", "Затонувшие кирпичи"), "sunken_tiles": ("Sunken Tiles", "Затонувшая плитка"),
        "sunken_relief": ("Sunken Relief", "Затонувший рельеф"), "seal_stone": ("Seal Stone", "Камень печати"), "stone_eye": ("Stone Eye", "Каменное око"), "bronze_mirror": ("Bronze Mirror", "Бронзовое зеркало"),
        "beam_lens": ("Beam Lens", "Лучевая линза"), "tide_lock": ("Tide Lock", "Замок прилива")},
    "item": {
        "sea_chart.city": ("Chart to the Drowned City", "Карта к затонувшему городу"), "torn_page": ("Torn Page", "Вырванная страница"), "torn_page.unread": ("Use to read", "ПКМ: прочесть"), "torn_page.number": ("Page %s of %s", "Страница %s из %s"),
        "pearl": ("Pearl", "Жемчужина"), "ammonite_shell": ("Ammonite Shell", "Раковина аммонита"), "trilobite_plate": ("Trilobite Plate", "Панцирь трилобита"), "jaw_plate": ("Jaw Plate", "Челюстная пластина"),
        "squid_beak": ("Giant Squid's Beak", "Клюв гигантского кальмара"), "depth_harpoon": ("Depth Harpoon", "Глубинный гарпун"), "depth_harpoon.about": ("Strikes harder in water and pulls prey closer", "В воде бьёт сильнее и подтягивает добычу"),
        "conch": ("Singing Conch", "Поющая раковина"), "conch.about": ("Calls your sea beasts to you", "Зовёт к вам ваших морских зверей"), "conch.heard": ("Your beasts heard you: %s", "Вас услышали: %s"),
        "tide_heart": ("Heart of the Tide", "Сердце прилива"), "tide_heart.about": ("In either hand: breathe, see and swim freely under water", "В любой руке: дышите, видите и свободно плаваете под водой"),
        "shellguard_helmet": ("Shell Helmet", "Панцирный шлем"), "shellguard_chestplate": ("Shell Cuirass", "Панцирная кираса"), "shellguard_leggings": ("Shell Leggings", "Панцирные поножи"), "shellguard_boots": ("Shell Boots", "Панцирные сапоги")},
    "entity": {"dunkleosteus": ("Dunkleosteus", "Дунклеостей"), "archelon": ("Archelon", "Архелон"), "giant_squid": ("Giant Squid", "Гигантский кальмар"), "ammonite": ("Ammonite", "Аммонит"), "trilobite": ("Trilobite", "Трилобит")},
    "effect": {"deep_calm": ("Calm of the Deep", "Покой глубин")},
    "death.attack": {"pressure": ("%1$s was crushed by the Abyss", "%1$s раздавлен Бездной"), "pressure.player": ("%1$s was crushed by the Abyss while fighting %2$s", "%1$s раздавлен Бездной в бою с %2$s")},
    "gui": {
        "pet.skill.shelter": ("Shelter", "Укрытие"), "pet.skill.shelter.about": ("Friends nearby take less harm and do not feel the weight of the Abyss.", "Свои рядом получают меньше урона и не чувствуют давления Бездны."),
        "pressure": ("The water crushes you. Go up, or put on shell armour", "Вода давит на вас. Всплывайте или наденьте панцирную броню"),
        "song.begins": ("Plesiosaurs are singing nearby. Follow them", "Рядом поют плезиозавры. Плывите за ними"), "song.lost": ("The song has faded away", "Песнь стихла вдали"), "song.arrived": ("They have brought you to their cove", "Они привели вас в свой грот"),
        "page.whole": ("The diary is whole. Its map leads to the drowned city", "Дневник собран. Карта из него ведёт к затонувшему городу"),
        "page.here": ("The city is right here, below.", "Город прямо здесь, внизу."), "page.way": ("On the back, a drawing: the city lies %s, about %s blocks away.", "На обороте набросок: город лежит %s, до него около %s блоков."),
        **{f"way.{i}": v for i, v in enumerate((("north", "на севере"), ("north-east", "на северо-востоке"), ("east", "на востоке"), ("south-east", "на юго-востоке"), ("south", "на юге"), ("south-west", "на юго-западе"), ("west", "на западе"), ("north-west", "на северо-западе")))},
        "page.1": ("Day 3", "День 3"),
        "page.1.text": ("The whirl took the boat and gave us back here, eleven of us, on black sand. No sun. Threads of light hang from the roof.\n\nMarta says it is a sea under the world. We have a fire, some fish and time to write.",
                        "Водоворот забрал лодку, а нас вернул здесь: одиннадцать душ на чёрном песке. Солнца нет. С потолка свисают нити света.\n\nМарта говорит, это море под миром. Есть костёр, рыба и время писать."),
        "page.2": ("Day 9", "День 9"),
        "page.2.text": ("Tomas ran through the mushroom wood. We heard clicking, then nothing. The things there are blind. Walk softly.\n\nSomething with plates for a face bit our raft in half. We go out in the bone boat only.",
                        "Томас побежал через грибной лес. Мы слышали щелчки, потом ничего. Те, кто там живёт, слепы. Ходите тихо.\n\nКто-то с пластинами вместо морды перекусил наш плот. Теперь выходим только на костяной лодке."),
        "page.3": ("Day 16", "День 16"),
        "page.3.text": ("At night the long-necks sang. Six of them, very close. We followed. When we fell behind, they waited.\n\nThey led us to a ring of rocks with a shining tree in it. Marta cried. I took a shell that still hums.",
                        "Ночью пели длинношеие. Шестеро, совсем рядом. Мы поплыли следом. Когда отставали, они ждали.\n\nОни привели нас к кольцу скал, внутри светится дерево. Марта плакала. Я взял раковину, она до сих пор гудит."),
        "page.4": ("Day 24", "День 24"),
        "page.4.text": ("There is a city on the bottom. A street, columns, a temple with a lamp on its roof, still lit.\n\nDive at the end of the first hall and you come up in air! Look at the stone eyes before that: which are open, which shut. The levers want the same.",
                        "На дне стоит город. Улица, колонны, храм, и на крыше до сих пор горит фонарь.\n\nНырните в конце первого зала, и вынырнете в воздухе! Но сперва взгляните на каменные очи: какие открыты, какие нет. Рычаги хотят того же."),
        "page.5": ("Day 31", "День 31"),
        "page.5.text": ("Second hall: a beam and mirrors that turn. The light has to reach the eye in the gate. Not every mirror is needed.\n\nOn the walls they drew a crack in the sea floor and arms reaching out of it. They did not flee from the water.",
                        "Второй зал: луч и поворотные зеркала. Свет должен дойти до ока в воротах. Нужны не все зеркала.\n\nНа стенах нарисована трещина в дне и руки, что тянутся из неё. Они бежали не от воды."),
        "page.6": ("Last day", "Последний день"),
        "page.6.text": ("We saw the Heart of the Tide and left it. Greta went down the crack without shells on. The deep closed over her like a fist.\n\nWe leave by the rising water. Whoever reads this: here is the way to the city. Be kinder to it than we were.",
                        "Мы видели Сердце прилива и оставили его. Грета спустилась в трещину без панциря. Глубина сжалась вокруг неё, как кулак.\n\nУходим через восходящую воду. Кто бы вы ни были, вот путь к городу. Будьте к нему добрее, чем мы.")},
}

BOOK = {
    "reef": ("Shining Reef", "Светящийся риф"), "reef.1": ("The only place in this sea where it is bright. Corals glow by themselves, and small fish are never far.\n\nAn open clam holds a pearl: use it. In water it grows a new one.\n\nLittle here wants to eat you.",
        "Единственное светлое место в этом море. Кораллы светятся сами, рядом всегда вьётся мелкая рыба.\n\nВ открытой раковине лежит жемчужина: ПКМ. В воде вырастет новая.\n\nЗдесь вас почти никто не хочет съесть."),
    "abyss": ("The Abyss", "Бездна"), "abyss.1": ("A crack in the floor of the sea. The deeper, the darker, and below fifty blocks the water itself crushes you.\n\nEach piece of shell armour takes off a quarter. The full set, or an archelon's shelter, takes off everything. The helmet sees further.",
        "Трещина в морском дне. Чем глубже, тем темнее, а ниже пятидесяти блоков давит сама вода.\n\nКаждая часть панцирной брони снимает четверть давления. Полный комплект или укрытие архелона снимают всё. Шлем видит дальше."),
    "abyss.2": ("At the bottom hot chimneys smoke, bones of giants lie, and beside the chimneys there are hoards.\n\nThe giant squid lives there too.", "На дне дымят горячие трубы, лежат кости гигантов, а у труб встречаются клады.\n\nТам же живёт гигантский кальмар."),
    "city": ("The Drowned City", "Затонувший город"), "city.1": ("Look for the light on the temple's roof. Pages in castaway chests tell the way; all six make a chart.\n\nUnder the temple's roof and the domes of the towers there is air.",
        "Ищите свет на крыше храма. Дорогу подскажут страницы из сундуков выживших, все шесть складываются в карту.\n\nПод крышей храма и куполами башен остался воздух."),
    "city.2": ("Two gates guard the treasury. The first listens to levers: set them the way the stone eyes in the flooded hall look.\n\nThe second waits for light: turn the mirrors with an empty hand until the beam reaches the eye.",
        "Сокровищницу стерегут двое ворот. Первые слушают рычаги: поставьте их так, как смотрят каменные очи в затопленном зале.\n\nВторые ждут света: поворачивайте зеркала пустой рукой, пока луч не дойдёт до ока."),
    "song": ("Song from the Deep", "Песнь из глубины"), "song.1": ("Every few days plesiosaurs gather near whoever is at sea, and sing. Follow them: they wait if you fall behind, but not for ever.\n\nThey lead to their cove. The conch from there calls your sea beasts.",
        "Раз в несколько дней плезиозавры собираются рядом с тем, кто в море, и поют. Плывите за ними: отставшего они ждут, но не вечно.\n\nОни приведут в свой грот. Раковина оттуда созывает ваших морских зверей."),
    "dunkleosteus.1": ("A fish in armour. Bites through planks, and armour wears out fast under its blades. From the front its plates turn half of every blow: strike from the side or behind.", "Рыба в броне. Перекусывает доски, а доспехи под её лезвиями быстро приходят в негодность. Спереди пластины гасят половину удара: бейте сбоку или сзади."),
    "archelon.1": ("A turtle the size of a cart. Harmless. Takes kelp, seagrass or sea pickles, three meals are enough. Slower than a plesiosaur, but carries twice as much, and shelters its friends from the pressure.", "Черепаха размером с телегу. Безобидна. Берёт ламинарию, морскую траву и морские огурцы, хватит трёх раз. Медленнее плезиозавра, зато несёт вдвое больше и укрывает своих от давления."),
    "giant_squid.1": ("Rises from the Abyss, seizes a swimmer or a boat and goes down with it. Strike it until it lets go. Wounded, it hides in ink once.\n\nIt and the Deep Maw are old enemies: meet both, and swim away.", "Поднимается из Бездны, хватает пловца или лодку и тянет вниз. Бейте, пока не отпустит. Раненый один раз прячется в чернилах.\n\nС Глубинной Пастью они давние враги: встретите обоих, плывите прочь."),
    "ammonite.1": ("Drifts over the bottom, shell first. Its shell goes into armour.", "Дрейфует над дном раковиной вперёд. Раковина идёт на броню."),
    "trilobite.1": ("Creeps along the bottom and hurries off when somebody comes close. Its plates go into armour.", "Ползает по дну и спешит прочь, когда к нему подходят. Его пластины идут на броню."),
    "shellguard": ("Shell Set", "Панцирный комплект"), "shellguard.1": ("Each piece carries a quarter of the weight of the Abyss, and in the helmet you see further there.\n\nPlates of trilobites, shells of ammonites, pearls from clams and one jaw plate of a dunkleosteus.",
        "Каждая часть несёт четверть давления Бездны, а в шлеме там видно дальше.\n\nНужны пластины трилобитов, раковины аммонитов, жемчуг из раковин и челюстная пластина дунклеостея."),
    "harpoon": ("Depth Harpoon", "Глубинный гарпун"), "harpoon.1": ("The squid's beak on a shaft. Strikes harder in the water and pulls prey towards you.", "Клюв кальмара на древке. В воде бьёт сильнее и подтягивает добычу к вам."),
}

ADVANCEMENTS = {
    "abyss": ("sea", "smoker", "task", {"trigger": "minecraft:location", "conditions": {"player": [{"condition": "minecraft:location_check", "predicate": {"biomes": L + "abyss", "position": {"y": {"max": -8}}}}]}},
              ("It Looks Back", "Go down into the Abyss"), ("Она смотрит в ответ", "Спуститесь в Бездну")),
    "dunkleosteus": ("sea", "jaw_plate", "goal", ("dunkleosteus",), ("Can Opener", "Defeat a Dunkleosteus"), ("Консервный нож", "Победите дунклеостея")),
    "giant_squid": ("abyss", "squid_beak", "challenge", ("giant_squid",), ("Hands Off", "Defeat a Giant Squid"), ("Руки прочь", "Победите гигантского кальмара")),
    "tide_heart": ("riddles", "tide_heart", "challenge", {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": L + "tide_heart"}]}},
                   ("Heart of the City", "Take the Heart of the Tide from the treasury"), ("Сердце города", "Заберите Сердце прилива из сокровищницы")),
}
HANDED = {
    "riddles": ("sea", "stone_eye", "goal", ("levers", "light"), (("Eyes and Levers", "Open both gates of the drowned city"), ("Очи и рычаги", "Откройте обои ворота затонувшего города"))),
    "song": ("sea", "conch", "goal", ("done",), (("Song from the Deep", "Follow the plesiosaurs to their cove"), ("Песнь из глубины", "Доплывите за плезиозаврами до их грота"))),
    "diary": ("sea", "torn_page", "goal", tuple(f"page{i}" for i in range(1, 7)), (("The Last Expedition", "Read all six pages of the castaways' diary"), ("Последняя экспедиция", "Прочтите все шесть страниц дневника выживших"))),
}

MARKS = {
    "sea_reef": ["1111..11", "1rr1.1p1", "1pr111p1", ".1rr1pp1", "..1rpp1.", "111rr1..", "1p1rr1..", "11111111"],
    "sea_abyss": ["11111111", "1b1111b1", "1bb11bb1", ".1b11b1.", ".1bb1b1.", "..1b11..", "...1b1..", "....1..."],
    "sea_city": ["...11...", "..1yy1..", ".1cccc1.", "1cccccc1", "11111111", ".1c11c1.", ".1c11c1.", "11111111"],
    "sea_cove": ["..1111..", ".1scps1.", "1s1cp1s1", "1sbpcbs1", "1sbnnbs1", "1ssbbss1", ".1s11s1.", "..1..1.."],
}
LANDMARKS = {"sea_reef": ("Shining Reef", "Светящийся риф"), "sea_abyss": ("The Abyss", "Бездна"), "sea_city": ("Drowned City", "Затонувший город"), "sea_cove": ("Singing Cove", "Поющий грот")}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.BIOMES.update({"shining_reef": ("Shining Reef", "Светящийся риф"), "abyss": ("The Abyss", "Бездна")})
    content.EGGS.update(NEW)
    content.BOOK.update(BOOK)
    content.MARKS.update(MARKS)
    content.LANDMARKS.update(LANDMARKS)
    depths.ADVANCEMENTS.update(ADVANCEMENTS)
    depths.STUDIED += NEW
    for path, ids in {"block/mineable/pickaxe": tuple(n for n in DROPS if n != "pearl_clam"), "item/enchantable/durability": ("depth_harpoon",), "item/enchantable/sharp_weapon": ("depth_harpoon",), "item/enchantable/sword": ("depth_harpoon",), "item/swords": ("depth_harpoon",)}.items():
        depths.TAGS[path] = depths.TAGS.get(path, ()) + ids
    import texts
    texts.TITLES.update({n: v[4] for n, v in HANDED.items()})
    guide = {c: (icon, entries) for c, icon, entries in content.GUIDE}
    guide["animals"][1].extend((n, f"{n}_spawn_egg", [T(f"{n}.1"), E(n)]) for n in NEW)
    guide["depths"][1].extend([
        ("reef", "rose_glowcoral", [T("reef.1")]), ("abyss", "smoker", [T("abyss.1"), T("abyss.2")]), ("city", "stone_eye", [T("city.1"), T("city.2"), R("bronze_mirror")]), ("song", "conch", [T("song.1")])])
    guide["gear"][1].append(("harpoon", "depth_harpoon", [T("harpoon.1"), R("depth_harpoon")]))


def run():
    items()
    blocks()
    loot()
    for n, (parent, icon, frame, criteria, _) in HANDED.items():
        dump(f"{DATA}/lostworld/advancement/{n}.json", {"parent": L + parent, "display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"},
            "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame}, "criteria": {c: {"trigger": "minecraft:impossible"} for c in criteria}})
