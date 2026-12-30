"""Generates every texture, block model and the dinosaur model classes. Run from the project root."""
import json, math, os
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = f"{ROOT}/src/main/resources/assets/lostworld"
DATA = f"{ROOT}/src/main/resources/data"


def rng(name):
    return np.random.default_rng(sum(ord(c) * 31 ** i for i, c in enumerate(name)) % 2**32)


def noise(name, w, h, cell):
    """Tileable value noise in 0..1."""
    r = rng(name)
    gw, gh = max(1, w // cell), max(1, h // cell)
    g = r.random((gh, gw))
    out = np.zeros((h, w))
    for y in range(h):
        for x in range(w):
            fx, fy = x / w * gw, y / h * gh
            ix, iy = int(fx), int(fy)
            tx, ty = fx - ix, fy - iy
            tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
            a = g[iy % gh, ix % gw] * (1 - tx) + g[iy % gh, (ix + 1) % gw] * tx
            b = g[(iy + 1) % gh, ix % gw] * (1 - tx) + g[(iy + 1) % gh, (ix + 1) % gw] * tx
            out[y, x] = a * (1 - ty) + b * ty
    return out


def ramp(values, colors):
    colors = np.array(colors, float)
    idx = np.clip((values * len(colors)).astype(int), 0, len(colors) - 1)
    return colors[idx]


def save(path, rgb, alpha=None):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    h, w = rgb.shape[:2]
    a = np.full((h, w), 255.0) if alpha is None else alpha
    Image.fromarray(np.dstack([np.clip(rgb, 0, 255), a]).astype(np.uint8), "RGBA").save(path)


def dump(path, value):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(value, f, indent=2, ensure_ascii=False)
        f.write("\n")


def block_texture(name, rgb, alpha=None):
    save(f"{ASSETS}/textures/block/{name}.png", rgb, alpha)


# ---- blocks --------------------------------------------------------------------------------------------------

def ice_textures():
    v = noise("ice", 16, 16, 4) * 0.75 + noise("ice2", 16, 16, 2) * 0.25
    ice = ramp(v, [(118, 168, 214), (138, 187, 226), (160, 205, 236), (184, 221, 243)])
    for i in range(16):
        ice[(i * 5 + 3) % 16 if i < 6 else (i + 9) % 16, i] += 22
    block_texture("ancient_ice", ice)


def bark(name, variant, colors, stretch=5, moss=0.0, cracks=0.0):
    """Upright ridges lit from the left. All variants share their border pixels, so any two of them fit together."""
    def ridges(key):
        a, b = noise(key, 16, 16, 2), noise(key + "wide", 16, 16, 4)
        rows = [int(y / 16 * max(1, 16 // stretch)) for y in range(16)]
        long = np.array([a[(r * 5) % 16] for r in rows])
        # Neighbouring rows run into each other, which turns the stripes into plates that split and join.
        for _ in range(2):
            long = (long + np.roll(long, 1, 0) + np.roll(long, -1, 0)) / 3
        return long * 0.8 + b * 0.2
    base, own = ridges(name), ridges(name + str(variant))
    edge = np.minimum.outer(np.minimum(np.arange(16), 15 - np.arange(16)), np.full(16, 99))
    edge = np.minimum(edge, edge.T)
    keep = np.clip(edge / 3.0, 0, 1)
    h = base * (1 - keep) + own * keep
    h = (h - h.min()) / (h.max() - h.min())
    light = h * 0.72 + (h - np.roll(h, 1, 1)) * 0.75 + 0.14 + (rng(name + "grain").random((16, 16)) - 0.5) * 0.1
    out = ramp(np.clip(light, 0, 0.999), colors)
    if cracks:
        out[h < cracks] = np.array(colors[0]) * 0.72
    if moss:
        m = noise(f"moss{name}{variant}", 16, 16, 4) * keep
        for y in range(16):
            for x in range(16):
                if m[y, x] > 1 - moss and light[y, x] > 0.3:
                    out[y, x] = [(62, 78, 34), (82, 100, 42), (106, 124, 54)][min(2, int(light[y, x] * 3))]
    return out


def rings(name, bark_color, dark, pale, heart, split=2):
    """A sawn trunk: uneven growth rings, a dark heart, drying cracks and a rim of bark."""
    r = rng(name)
    wobble = noise(name + "ring", 16, 16, 8)
    out = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            square, round_ = max(abs(x - 7.5), abs(y - 7.5)), math.hypot(x - 7.5, y - 7.5)
            d = square * 0.55 + round_ * 0.45 + (wobble[y, x] - 0.5) * 1.6
            c = heart if d < 1.3 else dark if int(d * 1.15) % 2 else pale
            if square > 7:
                c = [k * (0.8 if (x * 7 + y * 5) % 3 else 1.15) for k in bark_color]
            out[y, x] = np.array(c) + r.integers(-5, 6)
    for k in range(split):
        a = 0.7 + k * 2.4
        for t in range(1, 6 - k):
            out[int(round(7.5 + math.sin(a) * t)), int(round(7.5 + math.cos(a) * t))] = np.array(dark) * 0.6
    return out


def foliage(name, variant, colors, count, fronds=False):
    """Leaves stacked from the dark inside of the crown to the lit ones on top, with gaps to look through."""
    r = rng(f"{name}{variant}")
    rgb, a = np.zeros((16, 16, 3)), np.zeros((16, 16))

    def put(x, y, c):
        rgb[int(y) % 16, int(x) % 16] = c
        a[int(y) % 16, int(x) % 16] = 255
    if fronds:
        # Feathers crossing each other: a pale rib, leaflets on every second pixel that shorten towards the tip.
        for i in range(count):
            layer = min(2, i * 3 // count)
            dark, mid, pale = colors[layer], colors[layer + 1], colors[layer + 2]
            x, y = r.integers(0, 16), r.integers(0, 16)
            side = 1 if (i + variant) % 2 else -1
            steep = r.random() < 0.35
            for t in range(12):
                px, py = (t * 0.55, t) if steep else (t, t * 0.5)
                long = min(3, (13 - t) // 3 + 1) if t > 1 else 0
                if t % 2 == 0:
                    for k in range(1, long + 1):
                        put(x + (px + k * (1 if steep else 0.4)) * side, y + py - k * (0.3 if steep else 1), mid if k < 3 else dark)
                        put(x + (px - k * (1 if steep else 0.1)) * side, y + py + k * (0.6 if steep else 1), dark if k > 1 else mid)
                put(x + px * side, y + py, pale)
        return rgb, a
    for i in range(count):
        layer = min(2, i * 3 // count)
        x, y = r.integers(0, 16), r.integers(0, 16)
        side = 1 if r.random() < 0.5 else -1
        dark, mid, pale = colors[layer], colors[layer + 1], colors[layer + 2]
        # One leaf: tip down, lit along its upper edge, darker below the middle vein.
        for dx, dy, c in ((0, 0, mid), (1, 0, pale), (0, 1, dark), (1, 1, mid), (2, 1, pale), (1, 2, dark), (2, 2, mid), (3, 3, dark)):
            put(x + dx * side, y + dy, c)
    return rgb, a


def trunk_textures():
    ancient = [(44, 31, 24), (62, 45, 33), (82, 60, 43), (101, 76, 54), (121, 94, 67), (142, 114, 83)]
    for v in range(4):
        block_texture(f"ancient_wood_{v}", bark("ancient", v, ancient, moss=(0, 0.3, 0, 0.42)[v], cracks=0.12))
    block_texture("ancient_log_top", rings("ancient", (72, 53, 39), (150, 112, 74), (182, 143, 98), (112, 74, 48)))
    withered = [(74, 66, 60), (98, 88, 79), (118, 107, 96), (136, 125, 112), (152, 142, 128), (170, 161, 147)]
    for v in range(3):
        block_texture(f"withered_wood_{v}", bark("withered", v, withered, stretch=8, cracks=0.09))
    # Tree fern: rows of oval scars left by shed fronds, over dark fibres.
    r = rng("trunk")
    fibre = bark("fern", 0, [(38, 27, 20), (50, 36, 26), (62, 45, 31), (74, 54, 37)], stretch=8)
    scar = {(1, 0): (92, 68, 45), (2, 0): (92, 68, 45), (0, 1): (92, 68, 45), (1, 1): (142, 110, 74), (2, 1): (126, 96, 64), (3, 1): (80, 58, 39), (0, 2): (86, 63, 42), (1, 2): (118, 89, 59), (2, 2): (98, 73, 49), (3, 2): (70, 50, 34),
            (1, 3): (58, 41, 29), (2, 3): (48, 34, 24)}
    for row in range(4):
        for col in range(3):
            left = (col * 16 / 3 + (2.6 if row % 2 else 0))
            for (dx, dy), c in scar.items():
                fibre[(row * 4 + dy) % 16, int(left + dx) % 16] = np.array(c) + r.integers(-5, 6)
    block_texture("fern_trunk", fibre)
    block_texture("fern_trunk_top", rings("fern", (58, 42, 30), (104, 80, 52), (138, 112, 72), (74, 52, 36), split=0))
    green = [(26, 46, 22), (38, 64, 28), (54, 86, 34), (76, 112, 42), (104, 140, 54)]
    for v in range(3):
        block_texture(f"ancient_leaves_{v}", *foliage("ancient", v, green, 38))
        block_texture(f"fern_fronds_{v}", *foliage("fronds", v, [(34, 62, 26), (48, 84, 32), (64, 106, 38), (86, 130, 46), (116, 158, 60)], 11, True))


class Canvas:
    def __init__(self, w=16, h=16):
        self.rgb = np.zeros((h, w, 3))
        self.a = np.zeros((h, w))

    def put(self, x, y, c):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < self.a.shape[1] and 0 <= y < self.a.shape[0]:
            self.rgb[y, x] = c
            self.a[y, x] = 255


def plants():
    # Giant fern: arching fronds drawn on 16x32 and split into halves.
    c = Canvas(16, 32)
    for angle, length in ((-1.15, 15), (1.15, 15), (-0.65, 23), (0.7, 22), (-0.2, 29), (0.25, 27)):
        for i in range(length * 2):
            t = i / (length * 2)
            x = 7.5 + math.sin(angle) * length * t * 0.62
            y = 31 - math.cos(angle) * length * t * 1.15 + abs(angle) * 7 * t ** 3
            shade = (58 + 46 * t, 116 + 58 * t, 38 + 18 * t)
            c.put(x, y, (70, 92, 40))
            if t > 0.18 and i % 3 != 0:
                leaf = 3.2 * math.sin(math.pi * min(1, t * 1.05))
                for k in range(1, int(leaf) + 1):
                    c.put(x - k, y + k * 0.55, shade)
                    c.put(x + k, y + k * 0.55, tuple(v * 0.84 for v in shade))
    block_texture("giant_fern_top", c.rgb[:16], c.a[:16])
    block_texture("giant_fern_bottom", c.rgb[16:], c.a[16:])

    c = Canvas()
    for x, top in ((3, 6), (6, 1), (9, 3), (12, 7)):
        for y in range(top, 16):
            joint = (y - top) % 3 == 0
            c.put(x, y, (196, 178, 96) if joint else (88, 142, 58))
            if joint and y < 14:
                c.put(x - 1, y - 1, (112, 170, 70))
                c.put(x + 1, y - 1, (96, 152, 60))
    block_texture("horsetail", c.rgb, c.a)

    c = Canvas()
    for y in range(8, 16):
        c.put(7 + (y > 12), y, (74, 128, 58))
    for x, y in ((5, 13), (6, 14), (10, 12), (9, 13), (11, 11), (4, 12)):
        c.put(x, y, (92, 152, 66))
    for i in range(6):
        a = i * math.pi / 3 + 0.3
        for r in (1, 2, 3, 4):
            c.put(7.5 + math.cos(a) * r, 5 + math.sin(a) * r, (255, 158 - r * 14, 72 + r * 16))
    for p in ((7, 5), (8, 5), (7, 4), (8, 4)):
        c.put(*p, (255, 240, 150))
    block_texture("dawn_bloom", c.rgb, c.a)

    c = Canvas()
    for y in range(10, 16):
        c.put(7, y, (58, 106, 48)); c.put(8, y, (74, 128, 56))
    for i in range(6):
        c.put(2 + i, 14 - i * 0.4, (70, 128, 56)); c.put(13 - i, 14 - i * 0.4, (60, 112, 50))
    for y in range(1, 10):
        half = [2, 4, 5, 6, 6, 5, 4, 3, 2][y - 1]
        for x in range(-half, half):
            edge = x in (-half, half - 1)
            c.put(8 + x, y, (102, 156, 62) if edge else (176, 42, 74) if y in (4, 5, 6) else (140, 72, 126))
    for x in range(3, 13, 2):
        c.put(x, 4, (246, 240, 210)); c.put(x + 1, 6, (246, 240, 210))
    block_texture("snapper_plant", c.rgb, c.a)

    v = noise("egg", 16, 16, 4)
    egg = ramp(noise("egg2", 16, 16, 2), [(214, 200, 164), (224, 212, 178), (232, 222, 190)])
    egg[v > 0.62] = (128, 112, 84)
    egg[(v > 0.56) & (v <= 0.62)] = (170, 152, 118)
    block_texture("dino_egg", egg)
    for stage, lines in ((1, (5,)), (2, (3, 9, 12))):
        broken = egg.copy()
        for k, x in enumerate(lines):
            for y in range(1 + k * 2, 15 - k):
                x = min(15, max(0, x + (1, 0, -1, 1, 1, -1, 0, -1)[(y * 3 + k + stage) % 8]))
                broken[y, x] = (52, 40, 30)
        block_texture(f"dino_egg_{stage}", broken)


def blockstate(name, value):
    dump(f"{ASSETS}/blockstates/{name}.json", value)


def model(kind, name, value):
    dump(f"{ASSETS}/models/{kind}/{name}.json", value)


def block_models():
    blockstate("ancient_ice", {"variants": {"": {"model": "lostworld:block/ancient_ice"}}})
    model("block", "ancient_ice", {"parent": "minecraft:block/cube_all", "textures": {"all": "lostworld:block/ancient_ice"}})
    model("item", "ancient_ice", {"parent": "lostworld:block/ancient_ice"})
    # The glowing kinds borrow the looks of the ice around them, so nobody sees where the light comes from.
    for n in ("sunlit_ice", "sunbeam_ice"):
        blockstate(n, {"variants": {"look=0": {"model": "lostworld:block/ancient_ice"}, "look=1": {"model": "minecraft:block/packed_ice"}, "look=2": {"model": "minecraft:block/blue_ice"}}})
        model("item", n, {"parent": "lostworld:block/ancient_ice"})
    tex = {k: "lostworld:block/ancient_ice" for k in ("bottom", "top", "side")}
    model("block", "ancient_ice_slab", {"parent": "minecraft:block/slab", "textures": tex})
    model("block", "ancient_ice_slab_top", {"parent": "minecraft:block/slab_top", "textures": tex})
    model("item", "ancient_ice_slab", {"parent": "lostworld:block/ancient_ice_slab"})
    blockstate("ancient_ice_slab", {"variants": {
        "type=bottom": {"model": "lostworld:block/ancient_ice_slab"},
        "type=top": {"model": "lostworld:block/ancient_ice_slab_top"},
        "type=double": {"model": "lostworld:block/ancient_ice"}}})
    lw = "lostworld:block/"
    turned = lambda v: [{"model": v}, {"model": v, "y": 90}, {"model": v, "y": 180}, {"model": v, "y": 270}]
    for n, count, parent in (("ancient_wood", 4, "cube_all"), ("withered_wood", 3, "cube_all"), ("ancient_leaves", 3, "leaves"), ("fern_fronds", 3, "leaves")):
        for v in range(count):
            model("block", f"{n}_{v}", {"parent": f"minecraft:block/{parent}", "textures": {"all": f"{lw}{n}_{v}"}})
        model("item", n, {"parent": f"{lw}{n}_0"})
        # Plain bark is the common one, moss the exception.
        spread = [{"model": f"{lw}{n}_{v}", "weight": 1 if n == "ancient_wood" and v % 2 else 3} for v in range(count)]
        if parent == "leaves":
            blockstate(n, {"variants": {"": [one for v in range(count) for one in turned(f"{lw}{n}_{v}")]}})
        else:
            blockstate(n, {"variants": {"axis=y": spread, "axis=x": [dict(one, x=90, y=90) for one in spread], "axis=z": [dict(one, x=90) for one in spread]}})
    for v in range(4):
        model("block", f"ancient_log_{v}", {"parent": "minecraft:block/cube_column", "textures": {"end": lw + "ancient_log_top", "side": f"{lw}ancient_wood_{v}"}})
    model("item", "ancient_log", {"parent": lw + "ancient_log_0"})
    spread = [{"model": f"{lw}ancient_log_{v}", "weight": 1 if v % 2 else 3} for v in range(4)]
    blockstate("ancient_log", {"variants": {"axis=y": spread, "axis=x": [dict(one, x=90, y=90) for one in spread], "axis=z": [dict(one, x=90) for one in spread]}})
    model("block", "fern_trunk", {"parent": "minecraft:block/cube_column", "textures": {
        "end": "lostworld:block/fern_trunk_top", "side": "lostworld:block/fern_trunk"}})
    model("item", "fern_trunk", {"parent": "lostworld:block/fern_trunk"})
    blockstate("fern_trunk", {"variants": {
        "axis=y": {"model": "lostworld:block/fern_trunk"},
        "axis=x": {"model": "lostworld:block/fern_trunk", "x": 90, "y": 90},
        "axis=z": {"model": "lostworld:block/fern_trunk", "x": 90}}})
    for n in ("horsetail", "dawn_bloom", "snapper_plant"):
        blockstate(n, {"variants": {"": {"model": f"lostworld:block/{n}"}} if n == "snapper_plant" else {"lit=false": {"model": f"lostworld:block/{n}"}, "lit=true": {"model": f"lostworld:block/{n}_lit"}}})
        model("block", n, {"parent": "minecraft:block/cross", "textures": {"cross": f"lostworld:block/{n}"}})
        model("item", n, {"parent": "minecraft:item/generated", "textures": {"layer0": f"lostworld:block/{n}"}})
    for half, part in (("lower", "bottom"), ("upper", "top")):
        model("block", f"giant_fern_{part}", {"parent": "minecraft:block/cross", "textures": {"cross": f"lostworld:block/giant_fern_{part}"}})
    blockstate("giant_fern", {"variants": {
        "half=lower": {"model": "lostworld:block/giant_fern_bottom"}, "half=upper": {"model": "lostworld:block/giant_fern_top"}}})
    model("item", "giant_fern", {"parent": "minecraft:item/generated", "textures": {"layer0": "lostworld:block/giant_fern_top"}})
    layers = [(4, 0, 12, 1), (3, 1, 13, 3), (2, 3, 14, 9), (3, 9, 13, 12), (4, 12, 12, 14), (5, 14, 11, 15), (6, 15, 10, 16)]
    model("block", "dino_egg", {"parent": "minecraft:block/block",
        "textures": {"all": "lostworld:block/dino_egg", "particle": "lostworld:block/dino_egg"},
        "elements": [{"from": [a, y0, a], "to": [b, y1, b],
                      "faces": {f: {"texture": "#all"} for f in ("north", "south", "east", "west", "up", "down")}} for a, y0, b, y1 in layers]})
    for stage in (1, 2):
        model("block", f"dino_egg_{stage}", {"parent": "lostworld:block/dino_egg", "textures": {"all": f"lostworld:block/dino_egg_{stage}", "particle": f"lostworld:block/dino_egg_{stage}"}})
    blockstate("dino_egg", {"variants": {f"hatch={i}": {"model": "lostworld:block/dino_egg" + ("" if i == 0 else f"_{i}")} for i in range(3)}})
    model("item", "dino_egg", {"parent": "lostworld:block/dino_egg"})
    blockstate("laughing_gas", {"variants": {"": {"model": "minecraft:block/air"}}})


# No pockets of dirt, gravel or granite: they show up as odd patches on the bare cliffs.
ORES = ["minecraft:ore_andesite_upper",
        "minecraft:ore_andesite_lower",
        "minecraft:ore_tuff",
        "minecraft:ore_coal_upper",
        "minecraft:ore_coal_lower",
        "minecraft:ore_iron_upper",
        "minecraft:ore_iron_middle",
        "minecraft:ore_iron_small",
        "minecraft:ore_gold",
        "minecraft:ore_gold_lower",
        "minecraft:ore_redstone",
        "minecraft:ore_redstone_lower",
        "minecraft:ore_diamond",
        "minecraft:ore_diamond_medium",
        "minecraft:ore_diamond_large",
        "minecraft:ore_diamond_buried",
        "minecraft:ore_lapis",
        "minecraft:ore_lapis_buried",
        "minecraft:ore_copper"]


def data_files():
    for n in ("ancient_log", "ancient_wood", "withered_wood", "ancient_ice", "ancient_ice_slab", "sunlit_ice", "sunbeam_ice", "fern_trunk", "horsetail", "dawn_bloom", "snapper_plant", "dino_egg", "giant_fern"):
        entry = {"type": "minecraft:item", "name": f"lostworld:{n}"}
        if n == "giant_fern":
            entry["conditions"] = [{"condition": "minecraft:block_state_property", "block": "lostworld:giant_fern", "properties": {"half": "lower"}}]
        if n == "ancient_ice_slab":
            entry["functions"] = [{"function": "minecraft:set_count", "count": 2, "conditions": [
                {"condition": "minecraft:block_state_property", "block": "lostworld:ancient_ice_slab", "properties": {"type": "double"}}]}]
        dump(f"{DATA}/lostworld/loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [entry]}]})
    under = ["lost_world", "misty_lakes", "leaning_stones", "bone_chasm", "scorched_lands", "thawed_vale"]
    dump(f"{DATA}/minecraft/tags/worldgen/biome/is_overworld.json", {"values": [f"lostworld:{n}" for n in under + ["ancient_glacier"]]})
    dump(f"{DATA}/lostworld/tags/worldgen/biome/cavern.json", {"values": [f"lostworld:{n}" for n in under]})

    def biome(name, fog, water, grass, foliage, particle=None, additions=None, music="lostworld:music.jungle", mood="minecraft:ambient.cave", snow=False, sky=0xC9D8A0, creatures=(), monsters=(), fish=True):
        effects = {"fog_color": fog, "sky_color": sky, "water_color": water[0], "water_fog_color": water[1], "grass_color": grass, "foliage_color": foliage,
                   "mood_sound": {"sound": mood, "tick_delay": 12000, "block_search_extent": 8, "offset": 2.0},
                   "music": {"sound": music, "min_delay": 6000, "max_delay": 18000, "replace_current_music": False}}
        if particle:
            effects["particle"] = {"options": {"type": particle[0]}, "probability": particle[1]}
        if additions:
            effects["additions_sound"] = {"sound": additions[0], "tick_chance": additions[1]}
        spawn = lambda rows: [{"type": f"minecraft:{t}", "weight": w, "minCount": lo, "maxCount": hi} for t, w, lo, hi in rows]
        dump(f"{DATA}/lostworld/worldgen/biome/{name}.json", {
            "has_precipitation": snow, "temperature": -0.4 if snow else 0.95, "downfall": 0.5 if snow else 0.9, "effects": effects,
            # Same order as the vanilla biomes, otherwise the feature sorter reports a cycle.
            "carvers": {}, "features": [[], [], [], [], [], [], ORES],
            "creature_spawn_probability": 0.0, "spawn_costs": {},
            # Dinosaurs are kept up by Population, the vanilla spawner would give up on them.
            "spawners": {"monster": spawn(monsters), "creature": spawn(creatures), "ambient": [], "axolotls": [], "underground_water_creature": [], "water_creature": [],
                         "water_ambient": spawn([("tropical_fish", 10, 3, 6)]) if fish else [], "misc": []}})

    parrots = [("parrot", 6, 1, 2)]
    birds = ("minecraft:entity.parrot.ambient", 0.0025)
    biome("lost_world", 0xA9C08A, (0x2FA79B, 0x0F4F4A), 0x6FBF3A, 0x62BC38, ("minecraft:end_rod", 0.0002), birds, creatures=parrots)
    biome("misty_lakes", 0xA8C6B4, (0x2FB3A8, 0x0F5650), 0x5FBF52, 0x55B84C, ("minecraft:end_rod", 0.0004), birds, creatures=parrots)
    biome("leaning_stones", 0xB9B890, (0x3A9C90, 0x174F48), 0x8CB445, 0x80AE40, None, ("lostworld:ambient.distant_roar", 0.0008), creatures=parrots)
    biome("bone_chasm", 0x5A6A5C, (0x2F7A70, 0x0C3833), 0x5E8E46, 0x588A40, None, ("lostworld:ambient.chasm_echo", 0.0022), music="lostworld:music.chasm", fish=False)
    biome("scorched_lands", 0x5C2012, (0x6E5A4C, 0x33241C), 0x6A5A3A, 0x6A5232, ("minecraft:ash", 0.02), ("minecraft:ambient.basalt_deltas.additions", 0.008),
          music="lostworld:music.fire", mood="minecraft:ambient.basalt_deltas.mood", sky=0x5C2012, fish=False)
    biome("thawed_vale", 0xB4D2C8, (0x3FC4C0, 0x145A5C), 0x74C94A, 0x68C244, ("minecraft:cherry_leaves", 0.0006), birds, creatures=parrots, sky=0x8FC4E8)
    biome("ancient_glacier", 0xC4DCEE, (0x3D57D6, 0x050533), 0x80B497, 0x60A17B, ("minecraft:snowflake", 0.0015), None, music="lostworld:music.glacier", snow=True, sky=0x8FB8E8,
          creatures=[("polar_bear", 2, 1, 2)], monsters=[("stray", 20, 1, 2)], fish=False)


if __name__ == "__main__":
    ice_textures()
    trunk_textures()
    plants()
    block_models()
    data_files()
    import content
    import dinosaurs
    content.run()
    dinosaurs.everything()
    import sounds
    sounds.run()
