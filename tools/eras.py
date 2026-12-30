"""The land below the eras: old tunnels, trees of the age of coal, amber, the beasts of two ages and everything the journal says of them. Lists are merged by add(), files written by run()."""
import math
import numpy as np
import content, depths
from content import E, L, M, R, T, entry, pool
from generate_assets import ASSETS, DATA, blockstate, block_texture, dump, foliage, model, noise, ramp, rings, rng, save
from tides import cube, shape, tone

OLD = [(74, 64, 56), (94, 82, 70), (114, 100, 86), (136, 121, 104)]
RESIN = [(150, 72, 12), (200, 108, 20), (236, 152, 40), (255, 200, 92), (255, 236, 164)]
STONES = ("tunnel_bricks", "tunnel_tiles", "tunnel_relief", "frost_rune", "coal_rune")
DROPS = STONES + ("scale_log", "calamite", "amber_lamp")
BEASTS = ("smilodon", "cave_lion", "woolly_rhino", "giant_sloth", "meganeura", "arthropleura")
GLYPHS = {
    "frost": ((150, 222, 255), ["....#.....", ".#..#..#..", "..#.#.#...", "...###....", "#########.", "...###....", "..#.#.#...", ".#..#..#..", "....#.....", ".........."]),
    "coal": ((255, 176, 70), ["....#.....", "...###....", "..#.#.#...", ".#..#..#..", "...###....", "..#.#.#...", ".#..#..#..", "....#.....", "....#.....", "....#....."]),
    "mammoth": ((178, 158, 132), ["..........", "...###....", "..######..", ".#######.#", "#######.#.", "#.#####...", "#.#..##...", ".##..##...", "..#..##...", ".........."]),
    "millipede": ((178, 158, 132), ["..........", ".####.....", "#....#....", "#.##.#....", "#..#.#.##.", ".#.#.##..#", "..##.....#", "....#####.", "..........", ".........."]),
}


def simple(name, px, alpha=None):
    block_texture(name, px, *(() if alpha is None else (alpha,)))
    model("block", name, {"parent": M + "block/cube_all", "textures": {"all": L + f"block/{name}"}})
    model("item", name, {"parent": L + f"block/{name}"})
    blockstate(name, {"variants": {"": {"model": L + f"block/{name}"}}})


def slab(name, dark=1.0):
    px = ramp(noise(name, 16, 16, 4) * 0.55 + noise(name + "g", 16, 16, 2) * 0.45, OLD) * dark
    px[0, :], px[:, 0] = px[0, :] * 1.16, px[:, 0] * 1.1
    px[15, :], px[:, 15] = px[15, :] * 0.6, px[:, 15] * 0.68
    return px


def carve(px, rows, colour, glow):
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == "#":
                px[3 + y, 3 + x] = np.array(colour)
            elif glow and any(0 <= y + j < 10 and 0 <= x + i < 10 and rows[y + j][x + i] == "#" for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[3 + y, 3 + x] = px[3 + y, 3 + x] * 0.55 + np.array(colour) * 0.25
            else:
                px[3 + y, 3 + x] = px[3 + y, 3 + x] * 0.72
    return px


def blocks():
    # Large stones of unequal width, laid dry.
    px = ramp(noise("tunnelbrick", 16, 16, 4) * 0.5 + noise("tunnelbrick2", 16, 16, 2) * 0.5, OLD)
    for x0, y0, w, h, k in ((0, 0, 9, 7, 1.0), (9, 0, 7, 7, 0.88), (0, 7, 5, 9, 0.9), (5, 7, 11, 5, 1.06), (5, 12, 6, 4, 0.94), (11, 12, 5, 4, 1.0)):
        px[y0:y0 + h, x0:x0 + w] *= k
        px[y0, x0:x0 + w] *= 1.16
        px[y0 + h - 1, x0:x0 + w] = (48, 41, 37)
        px[y0:y0 + h, x0 + w - 1] = (52, 45, 40)
    simple("tunnel_bricks", px)
    px = slab("tunneltile")
    for y in range(16):
        for x in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            if abs(d - 5) < 0.6 or d < 1.6:
                px[y, x] *= 0.7
    simple("tunnel_tiles", px)
    for n in ("mammoth", "millipede"):
        px = carve(slab("relief" + n), GLYPHS[n][1], GLYPHS[n][0], False)
        block_texture(f"tunnel_relief_{n}", px)
        model("block", f"tunnel_relief_{n}", {"parent": M + "block/cube_all", "textures": {"all": L + f"block/tunnel_relief_{n}"}})
    blockstate("tunnel_relief", {"variants": {"": [{"model": L + "block/tunnel_relief_mammoth"}, {"model": L + "block/tunnel_relief_millipede"}]}})
    model("item", "tunnel_relief", {"parent": L + "block/tunnel_relief_mammoth"})
    for n in ("frost", "coal"):
        simple(f"{n}_rune", carve(slab("rune" + n, 0.8), GLYPHS[n][1], GLYPHS[n][0], True))

    # Bark of a scale tree: a net of diamonds, each with the scar of a fallen leaf.
    bark = [(52, 50, 44), (72, 68, 58), (94, 88, 74), (118, 110, 92)]
    grain = noise("scalebark", 16, 16, 2)
    px = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            u, v = (x + (4 if y // 8 % 2 else 0)) % 8 - 3.5, y % 8 - 3.5
            d = abs(u) / 4 + abs(v) / 4.4
            px[y, x] = tone(bark, 0.2 + 0.25 * grain[y, x] + (0.4 if 0.5 < d < 0.92 and u + v < 0 else 0.16 if d < 0.92 else -0.2))
            if abs(u) < 1 and abs(v) < 1.6:
                px[y, x] = (142, 132, 106) if v < 0 else (46, 43, 38)
    block_texture("scale_log", px)
    block_texture("scale_log_top", rings("scale", (62, 58, 50), (126, 112, 82), (168, 152, 112), (88, 78, 58), split=0))
    model("block", "scale_log", {"parent": M + "block/cube_column", "textures": {"end": L + "block/scale_log_top", "side": L + "block/scale_log"}})
    model("item", "scale_log", {"parent": L + "block/scale_log"})
    b = L + "block/scale_log"
    blockstate("scale_log", {"variants": {"axis=y": {"model": b}, "axis=x": {"model": b, "x": 90, "y": 90}, "axis=z": {"model": b, "x": 90}}})
    turns = []
    for v in range(3):
        block_texture(f"scale_leaves_{v}", *foliage("scaleleaf", v, [(28, 50, 34), (40, 70, 42), (58, 94, 50), (82, 122, 60), (120, 158, 78)], 13, True))
        model("block", f"scale_leaves_{v}", {"parent": M + "block/leaves", "textures": {"all": L + f"block/scale_leaves_{v}"}})
        turns += [{"model": L + f"block/scale_leaves_{v}", **({"y": a} if a else {})} for a in (0, 90, 180, 270)]
    blockstate("scale_leaves", {"variants": {"": turns}})
    model("item", "scale_leaves", {"parent": L + "block/scale_leaves_0"})

    green = [(44, 74, 36), (62, 98, 44), (86, 126, 54), (116, 156, 70)]
    px = np.zeros((16, 16, 3))
    grain = noise("calamite", 16, 16, 4)
    for y in range(16):
        for x in range(16):
            px[y, x] = tone(green, 0.3 + 0.3 * grain[y, x] + (0.28 if x % 3 == 0 else -0.08 if x % 3 == 2 else 0.08))
            if y in (0, 1):
                px[y, x] = (150, 164, 96) if y else (92, 104, 56)
            elif y == 2:
                px[y, x] = px[y, x] * 0.6
    block_texture("calamite", px)
    rgb, a = np.zeros((16, 16, 3)), np.zeros((16, 16))
    for s in (-1, 1):
        for k, (rise, long) in enumerate(((0.9, 7), (0.35, 8), (-0.25, 7), (1.9, 5))):
            for t in np.arange(2, long + 0.01, 0.4):
                x, y = int(7.5 + s * t + 0.5), int(3 - rise * t * 0.7 + 0.05 * t * t + 2)
                if 0 <= x < 16 and 0 <= y < 16:
                    rgb[y, x], a[y, x] = tone(green, 0.95 - 0.07 * t + 0.1 * (k % 2)), 255
    block_texture("calamite_whorl", rgb, a)
    cross = [{"from": [0, 0, 8], "to": [16, 16, 8], "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": q, "rescale": False}, "shade": False,
              "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#1"} for f in ("north", "south")}} for q in (45, -45)]
    model("block", "calamite", {"parent": M + "block/block", "ambientocclusion": False, "textures": {"0": L + "block/calamite", "1": L + "block/calamite_whorl", "particle": L + "block/calamite"},
                                "elements": [cube((6, 0, 6), (10, 16, 10)), cube((5.4, 14.4, 5.4), (10.6, 16, 10.6))] + cross})
    blockstate("calamite", {"variants": {"": [{"model": L + "block/calamite", **({"y": q} if q else {})} for q in (0, 90, 180, 270)]}})
    model("item", "calamite", {"parent": L + "block/calamite"})

    # Amber: light caught in resin, with a midge in it.
    v = noise("amber", 16, 16, 8) * 0.6 + noise("amberb", 16, 16, 4) * 0.4
    px = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            px[y, x] = tone(RESIN, 0.15 + 0.7 * v[y, x] + 0.14 * ((x * 2 + y) % 11 == 0) - 0.02 * abs(x - 7) + 0.05)
    for y, x in ((9, 6), (9, 7), (10, 7), (10, 8), (8, 5), (11, 6), (11, 9), (8, 8), (12, 9)):
        px[y, x] = (92, 40, 14)
    simple("amber_block", px)
    side = slab("amberlamp", 0.72)
    for y in range(2, 14):
        for x in range(2, 14):
            d = max(abs(x - 7.5), abs(y - 7.5)) / 6
            if (x, y) in ((2, 2), (2, 13), (13, 2), (13, 13)):
                continue
            side[y, x] = tone(RESIN, 1.0 - 0.62 * d + 0.12 * (v[y, x] - 0.5))
    for k in range(2, 14):
        side[k, 7] = side[k, 8] = side[k, 7] * 0.55 if k in (2, 3, 12, 13) else side[k, 7]
    simple("amber_lamp", side)

    n = 16
    sheet, alpha = np.zeros((16 * n, 16, 3)), np.zeros((16 * n, 16))
    base = noise("eragate", 16, 16, 8) * 0.6 + noise("eragate2", 16, 16, 4) * 0.4
    for f in range(n):
        for y in range(16):
            for x in range(16):
                q = 0.5 * base[(y + f) % 16, (x + f) % 16] + 0.5 * base[(y - f) % 16, (x + 7) % 16]
                q = float(np.clip((q - 0.25) * 2, 0, 1))
                sheet[f * 16 + y, x] = np.array((196, 96, 22)) * (1 - q) + np.array((255, 226, 150)) * q if (x + y + f) % 16 > 5 else np.array((170, 116, 74)) * (1 - q) + np.array((214, 240, 255)) * q
                alpha[f * 16 + y, x] = 140 + 90 * q
    save(f"{ASSETS}/textures/block/era_gate.png", sheet, alpha)
    dump(f"{ASSETS}/textures/block/era_gate.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})
    model("block", "era_gate", {"parent": M + "block/cube_all", "textures": {"all": L + "block/era_gate"}})
    blockstate("era_gate", {"variants": {"": {"model": L + "block/era_gate"}}})


def items():
    ivory = [(136, 112, 78), (184, 160, 118), (222, 204, 164), (246, 236, 208), (255, 252, 240)]
    grip = [(58, 34, 22), (88, 54, 34), (120, 78, 48)]

    def tooth(x, y, big=1.0, ox=0.0, oy=0.0):
        """A long curved fang from top right down to the left."""
        x, y = (x - ox) / big, (y - oy) / big
        t = (y - x + 9) / 18
        if not 0 <= t <= 1:
            return None
        bow = (x + y) / 1.414 - 3.2 * math.sin(t * math.pi) + 1.4
        w = 2.5 * (1 - t) ** 0.6 + 0.25
        return tone(ivory, 0.75 - bow / w * 0.34 - 0.3 * (t < 0.14)) if abs(bow) < w else None
    shape("sabre_fang", tooth, (62, 44, 30))

    def sabre(x, y):
        u, v = (x - y) / math.sqrt(2), (x + y) / math.sqrt(2)
        # u runs from the pommel, bottom left, to the tip.
        if -9 < u < -3 and abs(v) < 1.1:
            return tone(grip, 0.5 + 0.3 * (int(u * 1.2) % 2) - v * 0.2)
        if -3.2 <= u < -1.6 and abs(v) < 3.4:
            return tone([(150, 92, 20), (214, 146, 40), (250, 206, 104)], 0.6 - v * 0.14)
        if -1.6 <= u < 9.4:
            q = (u + 1.6) / 11
            mid = -1.9 * math.sin(q * 2.6) + 1.2
            w = 1.9 * (1 - q) ** 0.55 + 0.2
            if abs(v - mid) < w:
                return tone(ivory, 0.72 - (v - mid) / w * 0.3)
        return None
    shape("sabre", sabre, (54, 38, 28))

    r = rng("pelt")
    fur = [(66, 40, 24), (92, 58, 34), (124, 82, 48), (158, 112, 70)]

    def pelt(x, y):
        edge = 5.4 + 0.9 * math.sin(math.atan2(y, x) * 7) + 0.8 * math.cos(math.atan2(y, x) * 4)
        if math.hypot(x * 0.94, y) > edge:
            return None
        return tone(fur, 0.42 + 0.34 * math.sin(x * 1.3 + math.sin(y * 0.9)) - y * 0.035 + (r.random() - 0.5) * 0.3)
    shape("woolly_pelt", pelt, (38, 22, 14))

    def plate(x, y):
        d = (x / 6.4) ** 2 + ((y - 4) / 8.4) ** 2
        if d > 1 or y > 4.6 - 0.03 * x * x:
            return None
        band = int((d * 5) % 2)
        return (232, 140, 48) if d > 0.84 else tone([(62, 30, 20), (94, 48, 28), (132, 72, 38), (176, 104, 54)], 0.62 - 0.3 * d + 0.12 * band - x * 0.03)
    shape("chitin_plate", plate, (34, 16, 12))

    def wing(x, y):
        u, v = (x - y) / math.sqrt(2) + 8, (x + y) / math.sqrt(2)
        if not 0 < u < 16.4:
            return None
        w = 3.5 * math.sin(min(1, u / 16.4 * 1.06 + 0.04) * math.pi) ** 0.55 + 0.3
        if abs(v) > w:
            return None
        if abs(v + w * 0.8) < 0.7 or abs(v) < 0.45:
            return (92, 84, 62)
        if (int(u * 1.05) + int(v * 0.8 + 9)) % 3 == 0:
            return (150, 164, 146)
        return (214, 232, 220) if v < 0 else (186, 214, 208)
    shape("gauze_wing", wing, (70, 66, 52))

    def drop(x, y):
        w = 4.9 * math.sqrt(max(0, 1 - ((y - 1.4) / 5) ** 2)) if y > -1.6 else max(0, (y + 6.4)) * 0.86
        if abs(x) > w or y < -6:
            return None
        if (round(x), round(y)) in ((0, 2), (1, 2), (0, 3), (-1, 1), (2, 1), (-1, 4), (1, 4)):
            return (92, 40, 14)
        return (255, 250, 214) if x + 2.4 > 0 > x + 0.8 and -1 < y < 1 else tone(RESIN, 0.72 - (x + y) * 0.07)
    shape("amber", drop, (96, 42, 10))

    # A chart in two halves: snow and coal with roads between their halls.
    def chart(x, y):
        edge = max(abs(x), abs(y))
        if edge > 6.4 + 0.5 * math.sin(x * 2 + y * 3):
            return None
        if edge > 5.6:
            return (168, 128, 82)
        for i, (cx, cy) in enumerate(((-3, -3), (3, -3), (-3, 3), (3, 3))):
            if math.hypot(x - cx, y - cy) < 2:
                return ((206, 226, 238), (92, 116, 62), (92, 116, 62), (206, 226, 238))[i]
        if abs(abs(x) - 3) < 0.6 or abs(abs(y) - 3) < 0.6:
            return (188, 104, 40)
        return (222, 190, 136) if (int(x + 9) * 3 + int(y + 9)) % 5 else (208, 172, 118)
    shape("era_map", chart, (92, 60, 34))
    for n in ("sabre_fang", "woolly_pelt", "chitin_plate", "gauze_wing", "amber", "era_map"):
        model("item", n, {"parent": M + "item/generated", "textures": {"layer0": L + f"item/{n}"}})
    model("item", "sabre", {"parent": M + "item/handheld", "textures": {"layer0": L + "item/sabre"}})


def world():
    dump(f"{DATA}/lostworld/dimension_type/eras.json", {
        "ultrawarm": False, "natural": False, "coordinate_scale": 1.0, "has_skylight": False, "has_ceiling": True, "ambient_light": 0.1, "fixed_time": 18000, "monster_spawn_light_level": 0,
        "monster_spawn_block_light_limit": 0, "piglin_safe": False, "bed_works": True, "respawn_anchor_works": False, "has_raids": False, "logical_height": 192, "min_y": -64, "height": 192,
        "infiniburn": "#minecraft:infiniburn_overworld", "effects": L + "eras"})
    dump(f"{DATA}/lostworld/dimension/eras.json", {"type": L + "eras", "generator": {"type": L + "eras"}})
    for n, fog, water, deep, grass, leaves, temperature, music, particle in (
            ("mammoth_steppe", 0xA8C6E0, 0x3D74B8, 0x14365C, 0x9FB383, 0x7C9A78, 0.0, "music.glacier", ("minecraft:snowflake", 0.004)),
            ("coal_forest", 0x6C7042, 0x5E6B34, 0x2C3418, 0x7E9A3C, 0x6A8A34, 0.95, "music.thicket", ("minecraft:mycelium", 0.012)),
            ("ancient_tunnel", 0x100E0D, 0x3F5F7A, 0x101A24, 0x7F9460, 0x6C8450, 0.5, None, None)):
        effects = {"fog_color": fog, "sky_color": fog, "water_color": water, "water_fog_color": deep, "grass_color": grass, "foliage_color": leaves,
                   "mood_sound": {"sound": "minecraft:ambient.cave", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0}}
        if music:
            effects["music"] = {"sound": L + music, "min_delay": 1200, "max_delay": 5000, "replace_current_music": False}
            effects["particle"] = {"options": {"type": particle[0]}, "probability": particle[1]}
        else:
            effects["additions_sound"] = {"sound": L + "ambient.chasm_echo", "tick_chance": 0.0016}
        dump(f"{DATA}/lostworld/worldgen/biome/{n}.json", {
            "has_precipitation": False, "temperature": temperature, "downfall": 0.5, "effects": effects, "carvers": {}, "features": [], "creature_spawn_probability": 0.0, "spawn_costs": {},
            "spawners": {k: [] for k in ("monster", "creature", "ambient", "axolotls", "misc", "water_creature", "underground_water_creature", "water_ambient")}})


def loot():
    def table(path, kind, *pools):
        dump(f"{DATA}/lostworld/loot_table/{path}.json", {"type": M + kind, "pools": list(pools)})
    smelt = [{"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}]}]
    food = (entry(M + "bread", 6, 2, 5), entry(M + "torch", 8, 6, 14), entry(M + "coal", 6, 3, 9))
    table("chests/tunnel_mouth", "chest", pool(1, entry("era_map")), pool((3, 5), *food, entry("amber", 5, 1, 3), entry(M + "leather", 4, 1, 3)))
    table("chests/tunnel_cache", "chest", pool((4, 6), *food, entry("amber", 7, 2, 5), entry(M + "iron_ingot", 6, 2, 6), entry("amberite_ingot", 4, 1, 3), entry(M + "gold_ingot", 4, 2, 5)), pool(1, entry(M + "book", 2, 1, 1, content.ENCHANT), entry(M + "diamond", 3, 1, 3), entry("era_map", 2)))
    table("chests/mammoth_hut", "chest", pool((4, 6), entry("woolly_pelt", 7, 1, 4), entry(M + "bone", 7, 3, 8), entry(M + "cooked_mutton", 6, 2, 5), entry(M + "flint", 5, 2, 6), entry("amber", 4, 1, 3), entry(M + "arrow", 5, 4, 12), entry(M + "leather", 5, 2, 5)), pool(1, entry("sabre_fang"), chance=0.35))
    table("chests/lion_den", "chest", pool(1, entry("sabre_fang", 1, 1, 2)), pool((4, 6), entry("amberite_ingot", 6, 2, 5), entry(M + "diamond", 5, 1, 4), entry(M + "emerald", 5, 3, 8), entry(M + "experience_bottle", 5, 4, 10), entry("woolly_pelt", 6, 2, 5)), pool(1, entry(M + "golden_apple", 3, 1, 2), entry(M + "book", 4, 1, 1, content.ENCHANT)))
    table("chests/great_hollow", "chest", pool(1, entry("amber_block", 1, 1, 3)), pool((4, 6), entry("chitin_plate", 6, 2, 5), entry("gauze_wing", 5, 1, 3), entry("amberite_ingot", 6, 2, 5), entry(M + "diamond", 5, 1, 4), entry(M + "experience_bottle", 5, 4, 10)), pool(1, entry(M + "golden_apple", 3, 1, 2), entry(M + "book", 4, 1, 1, content.ENCHANT)))
    table("chests/era_camp", "chest", pool((4, 6), *food, entry("amber", 6, 1, 4), entry(M + "string", 5, 2, 6), entry(M + "honeycomb", 5, 2, 6), entry("dino_meat", 4, 1, 3), entry(M + "glass_bottle", 3, 1, 3)), pool(1, entry(M + "compass", 2), entry(M + "spyglass", 2), entry("era_map", 1)))
    meat = lambda a, b: pool(1, entry("dino_meat", 1, a, b, extra=smelt))
    table("entities/smilodon", "entity", meat(1, 3), pool(1, entry("dino_hide", 1, 1, 2)), pool(1, entry("sabre_fang", 1, 1, 2), chance=0.6))
    table("entities/cave_lion", "entity", meat(2, 4), pool(1, entry("woolly_pelt", 1, 1, 3)), pool(1, entry(M + "bone", 1, 1, 3)))
    table("entities/woolly_rhino", "entity", meat(4, 8), pool(1, entry("woolly_pelt", 1, 2, 5)), pool(1, entry(M + "bone", 1, 1, 4)))
    table("entities/giant_sloth", "entity", meat(4, 8), pool(1, entry("woolly_pelt", 1, 3, 6)), pool(1, entry(M + "bone", 1, 2, 4)))
    table("entities/meganeura", "entity", pool(1, entry("gauze_wing", 1, 1, 3)))
    table("entities/arthropleura", "entity", pool(1, entry("chitin_plate", 1, 2, 5)))
    for b in DROPS:
        table(f"blocks/{b}", "block", pool(1, {"type": M + "item", "name": L + b}))
    silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
    either = lambda *children: pool(1, {"type": M + "alternatives", "children": list(children)})
    table("blocks/amber_block", "block", either({"type": M + "item", "name": L + "amber_block", "conditions": [silk]}, entry("amber", 1, 2, 4)))
    table("blocks/scale_leaves", "block", either(
        {"type": M + "item", "name": L + "scale_leaves", "conditions": [{"condition": "minecraft:any_of", "terms": [silk, {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}}]}]},
        {"type": M + "item", "name": L + "amber", "conditions": [{"condition": "minecraft:random_chance", "chance": 0.015}]},
        {"type": M + "item", "name": M + "stick", "conditions": [{"condition": "minecraft:random_chance", "chance": 0.06}]}))


def recipes(shaped):
    def loose(name, result, n, *parts):
        dump(f"{DATA}/lostworld/recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [{"item": p if ":" in p else L + p} for p in parts], "result": {"id": result, "count": n}})
    shaped("tunnel_bricks", ["TM", "MT"], {"T": M + "tuff", "M": M + "packed_mud"}, 4, "building")
    shaped("tunnel_tiles", ["BB", "BB"], {"B": "tunnel_bricks"}, 4, "building")
    shaped("tunnel_relief", ["T", "T"], {"T": "tunnel_tiles"}, 2, "building")
    shaped("frost_rune", [" I ", "BAB"], {"B": "tunnel_bricks", "A": "amber", "I": M + "packed_ice"}, 2, "building")
    shaped("coal_rune", [" I ", "BAB"], {"B": "tunnel_bricks", "A": "amber", "I": M + "coal"}, 2, "building")
    shaped("amber_block", ["AA", "AA"], {"A": "amber"}, 1, "building")
    shaped("amber_lamp", [" B ", "BAB", " B "], {"B": "tunnel_bricks", "A": "amber_block"}, 2, "building")
    shaped("sabre", ["F", "F", "I"], {"F": "sabre_fang", "I": "amberite_ingot"})
    for piece, rows in {"helmet": ["CCC", "P P"], "chestplate": ["C C", "PAP", "CCC"], "leggings": ["CCC", "P P", "C C"], "boots": ["P P", "C C"]}.items():
        shaped(f"chitin_{piece}", rows, {"C": "chitin_plate", "P": "woolly_pelt", **({"A": "amber_block"} if piece == "chestplate" else {})})
    loose("leather_from_pelt", M + "leather", 2, "woolly_pelt")
    loose("membrane_from_wing", M + "phantom_membrane", 1, "gauze_wing")
    loose("bamboo_from_calamite", M + "bamboo", 2, "calamite")
    loose("era_map", L + "era_map", 1, M + "map", "amber")


NAMES = {
    "block": {"tunnel_bricks": ("Tunnel Bricks", "Кирпичи туннеля"), "tunnel_tiles": ("Tunnel Tiles", "Плитка туннеля"), "tunnel_relief": ("Tunnel Relief", "Рельеф туннеля"),
              "frost_rune": ("Rune of Ice", "Руна льда"), "coal_rune": ("Rune of Coal", "Руна угля"), "scale_log": ("Scale Tree Log", "Бревно чешуедрева"), "scale_leaves": ("Scale Tree Leaves", "Листва чешуедрева"),
              "calamite": ("Calamite", "Каламит"), "amber_block": ("Amber Block", "Блок янтаря"), "amber_lamp": ("Amber Lamp", "Янтарная лампа"), "era_gate": ("Gate of Eras", "Врата эпох")},
    "item": {"sabre_fang": ("Sabre Fang", "Саблезубый клык"), "woolly_pelt": ("Woolly Pelt", "Косматая шкура"), "chitin_plate": ("Chitin Plate", "Хитиновая пластина"), "gauze_wing": ("Gauze Wing", "Прозрачное крыло"),
             "amber": ("Amber", "Янтарь"), "sabre": ("Sabre of Two Fangs", "Сабля из клыков"), "sabre.about": ("From behind: more than double damage", "Удар со спины: урон больше чем вдвое"),
             "era_map": ("Map of the Eras", "Карта эпох"), "era_map.blank": ("Take it in hand below the eras: it draws the halls around you", "Возьмите в руку в подземье эпох: на ней появятся залы вокруг"),
             "era_map.open": ("Use: unfold", "ПКМ: развернуть"), "era_map.nowhere": ("Only the land below the eras can be drawn on this", "На неё можно нанести только подземье эпох"),
             "chitin_helmet": ("Chitin Helmet", "Хитиновый шлем"), "chitin_chestplate": ("Chitin Cuirass", "Хитиновая кираса"), "chitin_leggings": ("Chitin Leggings", "Хитиновые поножи"), "chitin_boots": ("Chitin Boots", "Хитиновые сапоги")},
    "entity": {"smilodon": ("Smilodon", "Смилодон"), "cave_lion": ("Cave Lion", "Пещерный лев"), "woolly_rhino": ("Woolly Rhinoceros", "Шерстистый носорог"), "giant_sloth": ("Giant Sloth", "Гигантский ленивец"),
               "meganeura": ("Meganeura", "Меганевра"), "arthropleura": ("Arthropleura", "Артроплевра")},
    "gui": {"era.ice": ("The Age of Ice", "Ледниковая эпоха"), "era.coal": ("The Age of Coal", "Каменноугольная эпоха"), "era.above": ("%s. Above: the cavern at %s, %s", "%s. Наверху: пещера на %s, %s")},
}

BOOK = {
    "eras": ("The Second Era", "Вторая эпоха"),
    "eras.1": ("In the wall of every cavern stands an old arch, half buried. Dig through the rubble: at the end of the tunnel a gate glows.\n\nThe cavern map shows the place, also on maps you already have.",
               "В стене каждой пещеры стоит старая арка, наполовину засыпанная. Разберите завал: в конце туннеля светятся врата.\n\nМесто отмечено на карте пещеры, и на старых картах тоже."),
    "eras.2": ("Behind it lies the land below the eras. Under one cavern it is the age of ice, under the next the age of coal, like the squares of a chessboard.\n\nThe gate in each hall leads up to the cavern above it.",
               "За ними подземье эпох. Под одной пещерой ледниковая эпоха, под соседней каменноугольная, как клетки шахматной доски.\n\nВрата в каждом зале ведут наверх, в пещеру над ним."),
    "tunnels": ("Ancient Tunnels", "Древние туннели"),
    "tunnels.1": ("Tunnels join each hall with its four neighbours. Blue runes on an arch point to the ice, amber ones to the coal. Halfway lies a round room, often with a chest.",
                  "Туннели соединяют каждый зал с четырьмя соседними. Синие руны на арке обращены ко льду, янтарные к углю. На полпути круглый зал, часто с сундуком."),
    "tunnels.2": ("It is six times shorter down here: five hundred blocks below are three thousand above. Whoever walks the tunnels travels between caverns fast.\n\nThe map of the eras shows the halls around you.",
                  "Внизу всё в шесть раз ближе: пятьсот блоков здесь равны трём тысячам наверху. По туннелям быстро добираются от пещеры к пещере.\n\nКарта эпох показывает залы вокруг вас."),
    "coal_age": ("Forest of Coal", "Угольный лес"),
    "coal_age.1": ("Scale trees, tree ferns and calamites as tall as houses. Seams of coal run through the rock. Amber sits in the bark; what looks out of it is older than any dinosaur.",
                   "Чешуедревья, древовидные папоротники и каламиты высотой с дом. В скале лежат пласты угля. В коре блестит янтарь, а то, что смотрит из него, старше любого динозавра."),
    "smilodon.1": ("Fangs as long as a hand. Waits in ambush, leaps, and lets go again. Its fangs make a sabre.", "Клыки длиной с ладонь. Ждёт в засаде, прыгает и отпускает. Из его клыков делают саблю."),
    "cave_lion.1": ("Hunts mammoths in a pack. The lord of the pride lives in a den in the wall of the glacier, among bones, and guards the best of its prey.", "Охотится стаей на мамонтов. Вожак живёт в логове в стене ледника, среди костей, и стережёт лучшую добычу."),
    "woolly_rhino.1": ("Peaceful until you come too near. Then a horn longer than you comes at a run. A tame one breaks trees in its way.", "Мирный, пока не подойти вплотную. Тогда на вас несётся рог длиннее вас самих. Ручной ломает деревья на пути."),
    "giant_sloth.1": ("As tall as a house when it stands up. Slow, patient, with claws like scythes. A tame one breaks stone.", "Встанет на дыбы и будет ростом с дом. Медленный, терпеливый, с когтями как косы. Ручной ломает камень."),
    "meganeura.1": ("A dragonfly as wide as a phantom. Shy: go crouching or with food in your hand. It eats meat, spider eyes and honeycomb, no trap needed. A tame one shows you who is lying in wait.", "Стрекоза размером с фантома. Пугливая: подходите крадучись или с едой в руке. Ест мясо, паучьи глаза и соты, ловушка не нужна. Ручная показывает, кто на вас охотится."),
    "arthropleura.1": ("A millipede as long as a boat. Eats rotten wood and harms nobody who leaves it alone. Carries a rider and digs out ore. The largest lives in the hollow stump of the greatest tree.", "Многоножка длиной с лодку. Ест гнилое дерево и не трогает тех, кто не трогает её. Возит всадника и выкапывает руду. Самая большая живёт в пне величайшего дерева."),
    "sabre": ("Sabre of Two Fangs", "Сабля из клыков"), "sabre.1": ("Quick, and from behind it does more than double damage. Wait until the beast turns to somebody else, or come crouching.", "Быстрая, а со спины бьёт больше чем вдвое сильнее. Дождитесь, пока зверь отвернётся, или подкрадитесь."),
    "chitin": ("Chitin Set", "Хитиновый комплект"), "chitin.1": ("Full set: you climb any wall you lean against, like a millipede. Sneak to hold on. Tough as diamond.", "Полный комплект: вы лезете по любой стене, к которой прижались, как многоножка. Присядьте, чтобы держаться на месте. Крепкий, как алмаз."),
}

HANDED = {
    "second_era": ("root", "era_map", "goal", ("ice", "coal"), (("Twice Below", "See the age of ice and the age of coal"), ("Дважды вниз", "Увидьте ледниковую и каменноугольную эпохи"))),
    "era_tunnels": ("second_era", "coal_rune", "task", ("done",), (("From Age to Age", "Walk through a tunnel into another age"), ("Из эпохи в эпоху", "Пройдите по туннелю в другую эпоху"))),
    "era_lords": ("second_era", "amber_block", "challenge", ("lion", "millipede"), (("Lords of Two Ages", "Defeat the lord of the den and the lord of the hollow"), ("Владыки двух эпох", "Победите владыку логова и владыку пня"))),
    "backstab": ("second_era", "sabre", "task", ("done",), (("It Never Saw You", "Strike a beast from behind with the sabre"), ("Он вас не видел", "Ударьте зверя саблей со спины"))),
}

MARKS = {
    "tunnel": ["..1111..", ".1ssss1.", "1ss11ss1", "1s1oo1s1", "1s1oo1s1", "1s1yy1s1", "1s1yy1s1", "11111111"],
    "era_gate": ["..1111..", ".1yyyy1.", "1yooooy1", "1yo11oy1", "1yo11oy1", "1yooooy1", ".1yyyy1.", "..1111.."],
    "era_den": ["1.1..1.1", "1w1111w1", "1wwwwww1", "1w1ww1w1", "1wwwwww1", ".1wrrw1.", ".1w11w1.", "..1..1.."],
    "era_hollow": ["11....11", "1n1111n1", "1nnnnnn1", "1nn11nn1", "1n1oo1n1", "1n1oo1n1", "1n1oo1n1", "11111111"],
    "era_huts": ["...11...", "..1ww1..", ".1wnnw1.", ".1nnnn1.", "1wn11nw1", "1nn11nn1", "1wn11nw1", "11111111"],
    "era_camp": ["...11...", "..1gg1..", "..1gg1..", ".1g11g1.", ".1g11g1.", "1gg11gg1", "1gg11gg1", "11111111"],
    "era_cross": ["........", ".11..11.", "1oo11oo1", ".1o11o1.", ".1o11o1.", "1oo11oo1", ".11..11.", "........"],
}
SHELL = {"o": (30, 14, 10), "d": (74, 36, 22), "m": (112, 58, 32), "l": (214, 124, 40), "w": (250, 190, 92), "q": (28, 20, 16), "r": (62, 42, 30), "s": (92, 62, 42), "u": (134, 96, 64), "1": (24, 16, 14), "b": (30, 20, 16), "t": (190, 160, 116), "e": (104, 84, 62)}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.BIOMES.update({"mammoth_steppe": ("Mammoth Steppe", "Мамонтова степь"), "coal_forest": ("Coal Forest", "Угольный лес"), "ancient_tunnel": ("Ancient Tunnel", "Древний туннель")})
    content.LANDMARKS.update({"tunnel": ("Ancient Tunnel", "Древний туннель"), "era_gate": ("Gate of Eras", "Врата эпох"), "era_den": ("Den of the Lions", "Логово львов"), "era_hollow": ("Great Hollow", "Великий пень"),
                              "era_huts": ("Mammoth Hunters", "Охотники на мамонтов"), "era_camp": ("Camp", "Лагерь"), "era_cross": ("Crossroads", "Перепутье")})
    content.MARKS.update(MARKS)
    content.EGGS.update(BEASTS)
    content.BOOK.update(BOOK)
    depths.SETS["chitin"] = SHELL
    depths.FOLIAGE += ("scale_leaves", "calamite")
    for path, ids in {"block/mineable/pickaxe": STONES + ("amber_block", "amber_lamp"), "block/mineable/axe": ("scale_log", "calamite"), "block/leaves": ("scale_leaves",), "item/leaves": ("scale_leaves",),
                      "block/jungle_logs": ("scale_log",), "item/jungle_logs": ("scale_log",), "item/swords": ("sabre",), "item/head_armor": ("chitin_helmet",), "item/chest_armor": ("chitin_chestplate",),
                      "item/leg_armor": ("chitin_leggings",), "item/foot_armor": ("chitin_boots",)}.items():
        depths.TAGS[path] = depths.TAGS.get(path, ()) + ids
    import texts
    texts.TITLES.update({n: v[4] for n, v in HANDED.items()})
    guide = {c: entries for c, _, entries in content.GUIDE}
    guide["world"].extend([("eras", "era_map", [T("eras.1"), T("eras.2")]), ("tunnels", "coal_rune", [T("tunnels.1"), R("era_map"), T("tunnels.2")]), ("coal_age", "amber", [T("coal_age.1"), R("amber_lamp", "amber_block")])])
    guide["animals"].extend((n, f"{n}_spawn_egg", [T(f"{n}.1"), E(n)]) for n in BEASTS)
    guide["gear"].extend([("sabre", "sabre", [T("sabre.1"), R("sabre")]), ("chitin", "chitin_chestplate", [T("chitin.1"), R("chitin_helmet", "chitin_chestplate"), R("chitin_leggings", "chitin_boots")])])


def run():
    blocks()
    items()
    world()
    loot()
    for n, (parent, icon, frame, criteria, _) in HANDED.items():
        dump(f"{DATA}/lostworld/advancement/{n}.json", {"parent": L + parent, "display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"},
            "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame}, "criteria": {c: {"trigger": "minecraft:impossible"} for c in criteria}})
