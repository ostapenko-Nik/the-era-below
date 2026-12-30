"""The temple under the glacier: its stones, the key, the two gifts, and every word written there. Lists are merged by add(), files written by run()."""
import math
import numpy as np
import content, depths
from content import E, L, M, R, T, entry, pool
from generate_assets import ASSETS, DATA, blockstate, block_texture, dump, model, noise, ramp, rng, save
from tides import cube, shape, tone
from lineage import turned

SIGNS = {
    "root": ((150, 236, 120), ["....##....", "....##....", "..#.##.#..", "..######..", "....##....", ".##.##.##.", "#..####..#", "#.#.##.#.#", "..#.##.#..", ".#..##..#."]),
    "moss": ((96, 232, 190), ["....##....", "...####...", "..##..##..", ".##.##.##.", ".#.####.#.", ".#.####.#.", ".##.##.##.", "..#.##.#..", "....##....", "...####..."]),
    "ember": ((255, 168, 62), ["....#.....", "....##....", "...###.#..", "..####.##.", ".###.####.", ".##...###.", "###.#..###", "###.##.###", ".###..###.", "..######.."]),
    "tide": ((110, 200, 255), ["..........", "..###.....", ".##.##...#", "##...##.##", "......###.", "..###.....", ".##.##...#", "##...##.##", "......###.", ".........."]),
}
STONE = [(72, 92, 116), (90, 112, 138), (108, 132, 158), (130, 156, 180)]
DROPS = ("rime_bricks", "rime_tiles", "rime_lamp", "sign_relief", "glacier_brazier")


def slab(name, dark=1.0):
    """A dressed stone with a bevel, frost in its upper corners."""
    px = ramp(noise(name, 16, 16, 4) * 0.6 + noise(name + "f", 16, 16, 2) * 0.4, STONE) * dark
    px[0, :], px[:, 0] = px[0, :] * 1.18, px[:, 0] * 1.1
    px[15, :], px[:, 15] = px[15, :] * 0.62, px[:, 15] * 0.7
    r = rng(name)
    for x in range(16):
        for y in range(int(r.integers(0, 3))):
            px[y, x] = px[y, x] * 0.45 + np.array((222, 240, 250)) * 0.55
    return px


def carve(px, rows, colour, ox=3, oy=3, k=1.0):
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch == "#":
                px[oy + y, ox + x] = np.array(colour) * (0.86 + 0.14 * k)
                if oy + y + 1 < 16 and (y + 1 >= len(rows) or rows[y + 1][x] != "#"):
                    px[oy + y + 1, ox + x] = px[oy + y + 1, ox + x] * 0.55 + np.array(colour) * 0.12
    return px


def whole(name, px):
    block_texture(name, px)
    model("block", name, {"parent": M + "block/cube_all", "textures": {"all": L + f"block/{name}"}})


def simple(name, px):
    whole(name, px)
    blockstate(name, {"variants": {"": {"model": L + f"block/{name}"}}})
    model("item", name, {"parent": L + f"block/{name}"})


def blocks():
    px = ramp(noise("rimebrick", 16, 16, 4) * 0.55 + noise("rimebrick2", 16, 16, 2) * 0.45, STONE)
    for y in range(16):
        for x in range(16):
            row = y // 8
            if y % 8 == 7 or (x + row * 8) % 16 == 15:
                px[y, x] = (40, 52, 70)
            elif y % 8 == 0:
                px[y, x] = px[y, x] * 0.6 + np.array((206, 230, 244)) * 0.4
    simple("rime_bricks", px)
    px = slab("rimetile")
    for i in range(3, 13):
        for a, b in ((3, i), (12, i), (i, 3), (i, 12)):
            px[a, b] = px[a, b] * 0.72
    simple("rime_tiles", px)

    px = slab("rimelamp", 0.8)
    for y in range(3, 13):
        for x in range(3, 13):
            d = max(abs(x - 7.5), abs(y - 7.5)) / 5
            px[y, x] = np.array((250, 255, 255)) * (1 - d) + np.array((118, 206, 246)) * d
    simple("rime_lamp", px)
    px = slab("rimeseal", 0.62)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            a = math.degrees(math.atan2(y - 7.5, x - 7.5)) % 60
            if abs(d - 5.6) < 0.6 or d < 1.8 or abs(d - 3.6) < 0.7 and a < 34:
                px[y, x] = (134, 222, 255) if d > 2 else (230, 250, 255)
    simple("rime_seal", px)

    for i, (n, (colour, rows)) in enumerate(SIGNS.items()):
        whole(f"sign_relief_{n}", carve(slab("relief" + n), rows, colour))
        px = slab("tile" + n, 0.86)
        for k in range(1, 15):
            for a, b in ((1, k), (14, k), (k, 1), (k, 14)):
                px[a, b] = px[a, b] * 0.5 + np.array(colour) * 0.3
        whole(f"sign_tile_{n}", carve(px, rows, colour))
    names = list(SIGNS)
    for b in ("sign_relief", "sign_tile"):
        blockstate(b, {"variants": {f"sign={i}": {"model": L + f"block/{b}_{n}"} for i, n in enumerate(names)}})
        model("item", b, {"parent": L + f"block/{b}_root"})

    # A face with an open mouth; the sides are plain slabs.
    face = slab("rimemaw", 0.9)
    for y in range(16):
        for x in range(16):
            ex, ey = abs(x - 7.5), y - 4.5
            mouth = (ex / 5.2) ** 2 + ((y - 10.6) / 3.6) ** 2
            if (ex - 4) ** 2 / 3.4 + ey ** 2 / 1.6 < 1:
                face[y, x] = (176, 238, 255)
            elif mouth < 1:
                face[y, x] = np.array((14, 26, 44)) + np.array((30, 66, 96)) * mouth
                if y < 9 and x % 3 == 1 or y > 12 and x % 3 == 0:
                    face[y, x] = (216, 236, 246)
            elif mouth < 1.4 or (ex - 4) ** 2 / 6.5 + ey ** 2 / 3.6 < 1:
                face[y, x] = face[y, x] * 0.6
    block_texture("rime_maw", face)
    model("block", "rime_maw", {"parent": M + "block/orientable", "textures": {"front": L + "block/rime_maw", "side": L + "block/rime_tiles", "top": L + "block/rime_tiles"}})
    model("item", "rime_maw", {"parent": L + "block/rime_maw"})
    turned("rime_maw", {"": "rime_maw"})

    px = slab("rimetablet", 1.05)
    r = rng("script")
    for row in range(5):
        x = 2
        while x < 13:
            n = int(r.integers(1, 4))
            for k in range(min(n, 13 - x)):
                px[2 + row * 3 - (k % 2 if n == 3 else 0) + 0, x + k] = (164, 232, 250)
            x += n + 1
    simple("rime_tablet", px)
    blockstate("rime_tablet", {"variants": {"": {"model": L + "block/rime_tablet"}}})

    coal = ramp(noise("coal", 16, 16, 2), [(30, 28, 32), (46, 42, 46), (64, 58, 60)])
    block_texture("brazier_cold", coal)
    hot = coal.copy()
    r = rng("hotcoal")
    for y in range(16):
        for x in range(16):
            if r.random() < 0.5:
                hot[y, x] = tone([(170, 52, 18), (232, 106, 26), (255, 178, 62), (255, 232, 140)], r.random())
    block_texture("brazier_hot", hot)
    bowl = [cube((4, 0, 4), (12, 2, 12), "#1"), cube((5.5, 2, 5.5), (10.5, 6, 10.5), "#1"), cube((3, 6, 3), (13, 8, 13), "#1"), cube((1, 8, 1), (15, 10, 15), "#1"),
            cube((1, 10, 1), (3, 14, 15)), cube((13, 10, 1), (15, 14, 15)), cube((3, 10, 1), (13, 14, 3)), cube((3, 10, 13), (13, 14, 15)), cube((3, 10, 3), (13, 12, 13), "#2", faces=("up",))]
    flame = [{"from": [1, 11, 8], "to": [15, 25, 8], "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": a, "rescale": True}, "shade": False,
              "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#3"} for f in ("north", "south")}} for a in (45, -45)]
    for n in names:
        for lit in (False, True):
            tex = {"0": L + f"block/sign_relief_{n}", "1": L + "block/rime_tiles", "2": L + ("block/brazier_hot" if lit else "block/brazier_cold"), "3": M + "block/campfire_fire", "particle": L + "block/rime_tiles"}
            model("block", f"glacier_brazier_{n}{'_lit' if lit else ''}", {"parent": M + "block/block", "textures": tex, "elements": bowl + (flame if lit else [])})
    blockstate("glacier_brazier", {"variants": {f"lit={str(lit).lower()},sign={i}": {"model": L + f"block/glacier_brazier_{n}{'_lit' if lit else ''}"} for i, n in enumerate(names) for lit in (False, True)}})
    model("item", "glacier_brazier", {"parent": L + "block/glacier_brazier_ember_lit"})

    # The Heart: fire behind ice, then all ice, then all fire.
    for i, (deep, mid_, light) in enumerate((((150, 40, 20), (240, 122, 40), (255, 226, 130)), ((24, 72, 140), (84, 170, 226), (224, 248, 255)), ((190, 48, 14), (255, 150, 40), (255, 250, 196)))):
        v = noise(f"heart{i}", 16, 16, 4) * 0.6 + noise(f"heartb{i}", 16, 16, 2) * 0.4
        px = np.zeros((16, 16, 3))
        for y in range(16):
            for x in range(16):
                q = np.clip(1.25 * v[y, x] + 0.35 - math.hypot(x - 7.5, y - 7.5) / 18, 0, 1)
                px[y, x] = np.array(deep) * (1 - q * 2) + np.array(mid_) * q * 2 if q < 0.5 else np.array(mid_) * (2 - q * 2) + np.array(light) * (q * 2 - 1)
        block_texture(f"glacier_heart_{i}", px)
        core = [dict(cube((4.5, 1, 4.5), (11.5, 15, 11.5)), shade=False), dict(cube((3, 3, 3), (13, 12, 13)), shade=False), cube((2, 0, 2), (14, 1, 14), "#1")]
        horns = [cube((a, 0, b), (a + 2.4, h, b + 2.4), "#2") for a, b, h in ((1, 1, 9), (12.6, 1, 12), (1, 12.6, 13), (12.6, 12.6, 8))]
        model("block", f"glacier_heart_{i}", {"parent": M + "block/block", "textures": {"0": L + f"block/glacier_heart_{i}", "1": L + "block/rime_tiles", "2": M + "block/blue_ice", "particle": L + f"block/glacier_heart_{i}"},
                                              "elements": core + horns})
    blockstate("glacier_heart", {"variants": {f"fate={i}": {"model": L + f"block/glacier_heart_{i}"} for i in range(3)}})
    model("item", "glacier_heart", {"parent": L + "block/glacier_heart_0"})

    # Light that runs upwards.
    n = 16
    sheet, alpha = np.zeros((16 * n, 16, 3)), np.zeros((16 * n, 16))
    base = noise("gate", 16, 16, 4)
    for f in range(n):
        for y in range(16):
            for x in range(16):
                v = 0.5 * base[(y + f) % 16, x] + 0.5 * base[(y + 2 * f + 5) % 16, (x + 7) % 16]
                sheet[f * 16 + y, x] = np.array((70, 140, 214)) * (1 - v) + np.array((226, 250, 255)) * v
                alpha[f * 16 + y, x] = 130 + 100 * v
    save(f"{ASSETS}/textures/block/glacier_gate.png", sheet, alpha)
    dump(f"{ASSETS}/textures/block/glacier_gate.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})
    model("block", "glacier_gate", {"parent": M + "block/cube_all", "textures": {"all": L + "block/glacier_gate"}})
    blockstate("glacier_gate", {"variants": {"": {"model": L + "block/glacier_gate"}}})
    for b in DROPS:
        dump(f"{DATA}/lostworld/loot_table/blocks/{b}.json", {"type": M + "block", "pools": [{"rolls": 1, "entries": [{"type": M + "item", "name": L + b}]}]})


def items():
    ice = [(48, 92, 142), (84, 148, 200), (136, 200, 236), (204, 238, 252)]

    def flat(name):
        model("item", name, {"parent": M + "item/generated", "textures": {"layer0": L + f"item/{name}"}})

    # Quarters of one disc: put together they make the key.
    for k, (n, (colour, _)) in enumerate(SIGNS.items()):
        sx, sy = (-1, -1, 1, 1)[k], (-1, 1, -1, 1)[k]

        def shard(x, y):
            u, v = x * sx + 5.4, y * sy + 5.4
            d = math.hypot(u, v)
            if u < 0.4 or v < 0.4 or d > 11.2 or d < 2.6:
                return None
            if abs(d - 7.2) < 1 and 0.25 < math.atan2(v, u) < 1.3:
                return tuple(int(c * (0.8 + 0.03 * u)) for c in colour)
            return tone(ice, 0.4 + 0.3 * (d > 10.2) - 0.02 * (x + y) + 0.18 * (int(u * 1.3 + v) % 5 == 0))
        shape(f"{n}_shard", shard, (26, 40, 66))
        flat(f"{n}_shard")

    colours = [c for c, _ in SIGNS.values()]

    def key(x, y):
        u, v = (x - y) / math.sqrt(2), (x + y) / math.sqrt(2)
        d = math.hypot(u, v + 3.4)
        if d < 4.4:
            if d < 1.3:
                return (255, 190, 84)
            if 2 < d < 3.3:
                return colours[int((math.atan2(v + 3.4, u) + math.pi) / (math.pi / 2)) % 4]
            return tone(ice, 0.62 - 0.06 * (x + y))
        if abs(u) < 1.1 and 0 < v < 8.6 or 5.4 < v < 7 and 0 < u < 3.6 or 7.4 < v < 8.6 and 0 < u < 2.8:
            return tone(ice, 0.66 - 0.2 * u)
        return None
    shape("glacier_key", key, (22, 36, 60))
    flat("glacier_key")

    def heart(cols, core):
        def paint(x, y):
            q = (x / 6.2) ** 2 + ((0.6 - y - 1.05 * math.sqrt(abs(x))) / 5.6) ** 2
            if q > 1:
                return None
            d = math.hypot(x, y - 0.5)
            return core if d < 1.6 else tone(cols, 0.95 - d * 0.13 - 0.03 * (x + y) + 0.14 * (int(x * 1.7 - y * 1.1) % 4 == 0))
        return paint
    shape("winter_heart", heart([(34, 78, 140), (70, 136, 200), (126, 196, 238), (206, 240, 255)], (255, 255, 255)), (18, 34, 66))
    flat("winter_heart")
    shape("living_ember", heart([(120, 30, 16), (196, 62, 20), (246, 132, 36), (255, 206, 96)], (255, 250, 210)), (56, 16, 12))
    flat("living_ember")


def world():
    dump(f"{DATA}/lostworld/dimension_type/heart.json", {
        "ultrawarm": False, "natural": False, "coordinate_scale": 1.0, "has_skylight": False, "has_ceiling": True, "ambient_light": 0.42, "fixed_time": 18000, "monster_spawn_light_level": 0,
        "monster_spawn_block_light_limit": 0, "piglin_safe": False, "bed_works": True, "respawn_anchor_works": False, "has_raids": False, "logical_height": 128, "min_y": 0, "height": 128,
        "infiniburn": "#minecraft:infiniburn_overworld", "effects": L + "heart"})
    dump(f"{DATA}/lostworld/dimension/heart.json", {"type": L + "heart", "generator": {"type": L + "heart"}})
    dump(f"{DATA}/lostworld/worldgen/biome/heart_of_ice.json", {
        "has_precipitation": False, "temperature": 0.0, "downfall": 0.5,
        "effects": {"fog_color": 0x16304A, "sky_color": 0x16304A, "water_color": 0x3D8FD6, "water_fog_color": 0x0A2A44, "grass_color": 0x80B497, "foliage_color": 0x60A17B,
                    "mood_sound": {"sound": "minecraft:ambient.cave", "tick_delay": 4000, "block_search_extent": 8, "offset": 2.0},
                    "additions_sound": {"sound": L + "ambient.chasm_echo", "tick_chance": 0.0016},
                    "music": {"sound": L + "music.glacier", "min_delay": 1200, "max_delay": 5000, "replace_current_music": False},
                    "particle": {"options": {"type": "minecraft:snowflake"}, "probability": 0.0012}},
        "carvers": {}, "features": [], "creature_spawn_probability": 0.0, "spawn_costs": {},
        "spawners": {k: [] for k in ("monster", "creature", "ambient", "axolotls", "misc", "water_creature", "underground_water_creature", "water_ambient")}})


def loot():
    def table(path, kind, *pools):
        dump(f"{DATA}/lostworld/loot_table/{path}.json", {"type": M + kind, "pools": list(pools)})
    smelt = [{"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}]}]
    table("chests/glacier_temple", "chest", pool((4, 6), entry("amberite_ingot", 7, 2, 5), entry(M + "golden_carrot", 8, 4, 9), entry(M + "diamond", 5, 1, 3), entry(M + "experience_bottle", 6, 4, 10), entry(M + "blue_ice", 5, 6, 16), entry(M + "gold_ingot", 6, 3, 9)),
          pool(1, entry(M + "golden_apple", 5, 2, 4), entry(M + "book", 4, 1, 1, content.ENCHANT), entry("spore_bomb", 3, 6, 12)))
    table("chests/glacier_heart", "chest", pool(1, entry("amberite_block", 1, 2, 4)), pool((5, 7), entry(M + "diamond", 8, 3, 7), entry(M + "gold_block", 5, 2, 4), entry(M + "emerald", 6, 6, 14), entry(M + "experience_bottle", 6, 8, 16), entry("pearl", 4, 3, 6)),
          pool(1, entry(M + "netherite_scrap", 4, 1, 3), entry(M + "enchanted_golden_apple", 2), entry(M + "totem_of_undying", 3)), pool(1, entry(M + "book", 1, 1, 1, content.ENCHANT)))
    table("entities/rimecrest", "entity", pool(1, entry("amberite_ingot", 1, 6, 12)), pool(1, entry("dino_hide", 1, 8, 14)), pool(1, entry(M + "diamond", 1, 4, 9)), pool(1, entry(M + "blue_ice", 1, 10, 24)))
    table("entities/cryolophosaurus", "entity", pool(1, entry("dino_meat", 1, 2, 4, extra=smelt)), pool(1, entry("dino_hide", 1, 2, 3)), pool(1, entry(M + "bone", 1, 1, 3)))
    table("entities/leaellynasaura", "entity", pool(1, entry("dino_meat", 1, 0, 1, extra=smelt)), pool(1, entry(M + "feather", 1, 1, 2)))


def recipes(shaped):
    shaped("glacier_key", [" R ", "MAE", " T "], {"R": "root_shard", "M": "moss_shard", "E": "ember_shard", "T": "tide_shard", "A": "amberite_block"}, 1, "misc")
    shaped("rime_bricks", ["ID", "DI"], {"I": "ancient_ice", "D": M + "deepslate_tiles"}, 4, "building")
    shaped("rime_tiles", ["BB", "BB"], {"B": "rime_bricks"}, 4, "building")
    shaped("rime_lamp", [" B ", "BSB", " B "], {"B": "rime_bricks", "S": "sunlit_ice"}, 4, "building")
    shaped("glacier_brazier", ["BCB", " B "], {"B": "rime_tiles", "C": M + "coal_block"}, 1, "misc")


NAMES = {
    "block": {"rime_bricks": ("Rime Bricks", "Инеистые кирпичи"), "rime_tiles": ("Rime Tiles", "Инеистая плитка"), "rime_lamp": ("Rime Lamp", "Инеистая лампа"), "rime_seal": ("Rime Seal", "Ледяная печать"),
              "sign_relief": ("Relief with a Sign", "Рельеф со знаком"), "sign_tile": ("Sign Tile", "Плита со знаком"), "rime_maw": ("Rime Maw", "Стужеуст"), "glacier_brazier": ("Glacier Brazier", "Жаровня ледника"),
              "rime_tablet": ("Tablet", "Скрижаль"), "glacier_heart": ("Heart of the Glacier", "Сердце ледника"), "glacier_gate": ("Gate in the Ice", "Врата во льду")},
    "item": {"root_shard": ("Shard of the Root", "Осколок корня"), "moss_shard": ("Shard of the Moss", "Осколок мха"), "ember_shard": ("Shard of the Ember", "Осколок угля"), "tide_shard": ("Shard of the Tide", "Осколок прилива"),
             "glacier_key": ("Key of the Glacier", "Ключ ледника"), "glacier_key.about": ("Use on a wall of ice, three wide and four high, in the cavern or on the glacier", "ПКМ по ледяной стене 3 на 4 блока в пещере или на леднике"),
             "winter_heart": ("Heart of Winter", "Сердце зимы"), "winter_heart.about": ("Use: freezes enemies, water and lava around you", "ПКМ: замораживает врагов, воду и лаву вокруг"),
             "living_ember": ("Living Ember", "Живой уголь"), "living_ember.about": ("Use: heals you and your beasts, melts ice", "ПКМ: лечит вас и ваших зверей, топит лёд")},
    "entity": {"rimecrest": ("Rimecrest", "Стужегрив"), "cryolophosaurus": ("Cryolophosaurus", "Криолофозавр"), "leaellynasaura": ("Leaellynasaura", "Леэллиназавра"),
               "rimecrest.wakes": ("The ice bursts. The keeper is awake!", "Лёд лопается. Страж проснулся!"), "rimecrest.armour": ("Blows glance off the rime. It has to melt", "Удары скользят по инею. Его надо растопить"),
               "rimecrest.bare": ("The armour has burst: strike!", "Броня лопнула: бейте!"), "rimecrest.frost": ("The rime has grown back. Light another fire!", "Иней нарос снова. Зажгите другой огонь!"),
               "rimecrest.falls": ("The keeper has fallen. The way to the Heart is open", "Страж пал. Путь к Сердцу открыт")},
    "gui": {
        "pet.skill.lookout": ("Lookout", "Дозор"), "pet.skill.lookout.about": ("Sees who means you harm, even in the dark, and makes them visible to you.", "Видит врагов даже в темноте и показывает их вам."),
        "shard": ("You feel cold in your hand: %s", "В ладони холод: %s"),
        "key.wall": ("The key needs a wall of ice three wide and four high", "Ключу нужна ледяная стена 3 блока в ширину и 4 в высоту"), "key.nowhere": ("The key stays silent. There is no cavern under this ice", "Ключ молчит. Под этим льдом нет пещеры"),
        "fate": ("The Heart waits for an answer", "Сердце ждёт ответа"), "fate.once": ("This cavern is asked only once", "Для этой пещеры ответ даётся один раз"), "fate.sure": ("Sure? Press again", "Точно? Нажмите ещё раз"),
        "fate.keep": ("Keep the ice", "Сохранить лёд"), "fate.melt": ("Melt the ice", "Растопить лёд"),
        "fate.keep.about": ("The roof stays whole. No ash winter comes again, and beasts from fallen ice have even better blood.\n\nPolar beasts move onto the glacier.\n\nYou receive the Heart of Winter.",
                            "Свод останется цел. Пепельных зим больше не будет, а у зверей из упавшего льда кровь станет ещё лучше.\n\nНа ледник придут полярные звери.\n\nВы получите Сердце зимы."),
        "fate.melt.about": ("The sky opens above a part of the jungle. A green vale with a lake and falls grows there, and polar beasts move in.\n\nHerds recover faster.\n\nYou receive the Living Ember.",
                            "Над частью джунглей откроется небо. Там вырастет зелёная долина с озером и водопадами, в неё придут полярные звери.\n\nСтада восстанавливаются быстрее.\n\nВы получите Живой уголь."),
        "fate.done.1": ("The Heart sleeps. The ice will stay", "Сердце спит. Лёд останется"), "fate.done.2": ("The Heart burns. Above, the ice is melting", "Сердце горит. Наверху тает лёд"),
        "fate.lost": ("The Heart is silent. Come through a gate from the cavern", "Сердце молчит. Войдите через врата из пещеры"),
        "fate.told.1": ("%s has decided: the ice stays", "%s решает: лёд останется"), "fate.told.2": ("%s has decided: let the ice melt. The sky opens over the cavern", "%s решает: пусть лёд растает. Над пещерой открывается небо"),
        "riddle.turn.0": ("First: %s", "Первым: %s"), "riddle.turn.1": ("Then: %s", "Затем: %s"), "riddle.turn.2": ("After it: %s", "После: %s"), "riddle.turn.3": ("Last: %s", "Последним: %s"),
        "riddle.0": ("the one that never left its place.", "тот, кто не сходит с места."), "riddle.1": ("the one that carries a garden.", "тот, кто носит на себе сад."),
        "riddle.2": ("the one that burns without wood.", "тот, кто горит без дров."), "riddle.3": ("the one no fire can dry.", "тот, кого не высушит огонь."),
        "page.11": ("The Way Up", "Путь наверх"), "page.11.text": ("We built where the sea was warm. Then arms came out of the crack in the sea floor, and in one night the lower streets were empty.\n\nWhat holds fast to the deep hates the cold. So we went up, to the ice.",
                                                                  "Мы строили там, где море тёплое. Но из трещины на дне поднялись руки, и за одну ночь нижние улицы опустели.\n\nТо, что живёт в глубине, не терпит холода. И мы ушли наверх, ко льду."),
        "page.12": ("What We Carried", "Что мы несли"), "page.12.text": ("We took one fire from the smokers of the deep. It needs neither wood nor air. We laid it here and called it the Heart.\n\nThe ice above stays whole, the valley below stays warm. Whoever drinks at its lakes drinks our fire.",
                                                                       "Мы взяли один огонь из курильщиков глубины. Ему не нужны ни дрова, ни воздух. Мы положили его здесь и назвали Сердцем.\n\nЛёд над ним не тает, долина под ним не стынет. Кто пьёт из её озёр, тот пьёт наш огонь."),
        "page.13": ("The Four", "Четверо"), "page.13.text": ("Root, moss, ember, tide: four great beasts held the valley, and to each of them we gave a part of the key.\n\nWalk in their order. The stone bears only those who read the wall.",
                                                           "Корень, мох, уголь, прилив: четыре великих зверя держали долину, и каждому мы отдали часть ключа.\n\nСтупайте в их порядке. Камень держит лишь того, кто прочёл стену."),
        "page.14": ("Four Fires", "Четыре огня"), "page.14.text": ("Wake them with a bare hand, one after another. A fire out of turn puts out the rest.", "Будите их голой рукой, один за другим. Огонь, зажжённый не в свой черёд, погасит остальные."),
        "page.15": ("To Whoever Comes", "Тому, кто придёт"), "page.15.text": ("We are few now, and old. The keeper sleeps in the ice and knows only cold.\n\nThe Heart can hold the ice for another thousand years. Or it can be let go, and the valley will see the sky. We did not dare. You choose.",
                                                                            "Нас мало, и мы стары. Страж спит во льду и знает только холод.\n\nСердце может держать лёд ещё тысячу лет. А можно его отпустить, и долина увидит небо. Мы не решились. Решайте вы."),
        "page.16": ("Worn Stone", "Стёртый камень"), "page.16.text": ("Nothing can be read here any more.", "Здесь уже ничего не прочесть.")},
}
KEYS = {"commands.lostworld.vale": ("The ice melts at %s, %s", "Лёд тает возле %s, %s")}
BOOK = {
    "heart": ("Heart of the Glacier", "Сердце ледника"),
    "heart.1": ("Why is it warm under so much ice? Those who built the drowned city knew.\n\nEach of the four great beasts leaves you a part of a key: Rootmaw, the Moss Matriarch, Ashfang and the Deep Maw. If you have beaten them before, the shards come by themselves.",
                "Почему под таким льдом тепло? Это знали те, кто построил затонувший город.\n\nКаждый из четырёх великих зверей оставляет вам часть ключа: Корнеглот, Моховая Матриарх, Пеплозуб и Глубинная Пасть. Если вы победили их раньше, осколки появятся сами."),
    "heart.2": ("Hold the key against a wall of ice, three blocks wide and four high, in the cavern or on the glacier. A gate opens. It leads both ways, and the key is not used up.",
                "Приложите ключ к ледяной стене шириной 3 и высотой 4 блока в пещере или на леднике. Откроются врата. Они ведут в обе стороны, а ключ не тратится."),
    "temple": ("The Temple", "Храм"),
    "temple.1": ("First hall: a stone face breathes frost. It draws breath before that: get behind a pillar.\n\nSecond hall: the floor. Read the four signs on the wall and step on them in that order, again and again. A wrong slab drops you into the snow, there is a ladder.",
                 "Первый зал: каменный лик дышит стужей. Перед этим он делает вдох: прячьтесь за колонну.\n\nВторой зал: пол. Прочтите на стене четыре знака и ступайте по ним в этом порядке, снова и снова. Неверная плита уронит вас в снег, там есть лестница."),
    "temple.2": ("Third hall: four fires. The tablet in the middle tells which goes first. A bare hand lights them.\n\nRest and eat before the last door. Behind it somebody sleeps in the ice.",
                 "Третий зал: четыре огня. Скрижаль посередине говорит, какой зажечь первым. Хватит голой руки.\n\nПеред последней дверью отдохните и поешьте. За ней кто-то спит во льду."),
    "rimecrest.1": ("Keeper of the Heart, a giant Cryolophosaurus grown into the ice. Its armour of rime stops almost every blow.", "Страж Сердца, огромный криолофозавр, вросший в лёд. Броня из инея гасит почти любой удар."),
    "rimecrest.2": ("Light a brazier with your hand and lure the beast to it. The armour bursts, the fire goes out, and for a while every blow counts.\n\nIts breath puts fires out from afar: light one only when the beast is close.",
                    "Зажгите рукой жаровню и подманите зверя к ней. Броня лопнет, огонь погаснет, и какое-то время удары бьют в полную силу.\n\nЕго дыхание гасит огни издалека: зажигайте, когда зверь уже рядом."),
    "rimecrest.3": ("Stamp: ice falls from the dome, step out of the ring of frost.\n\nBreath: run around the beast, it turns slowly.\n\nWhen it falls, the way to the Heart opens.", "Топот: с купола падает лёд, выходите из инеевого круга.\n\nДыхание: бегите вокруг зверя, он поворачивается медленно.\n\nКогда он падёт, откроется путь к Сердцу."),
    "fate": ("What Becomes of the Ice", "Судьба льда"),
    "fate.1": ("The Heart asks once for each cavern.\n\nKeep the ice: no more ash winters, better blood from fallen ice, polar beasts on the glacier, and the Heart of Winter for you.\n\nMelt it: a vale under the open sky, faster herds, and the Living Ember.",
               "Сердце спрашивает один раз для каждой пещеры.\n\nСохранить лёд: ни одной пепельной зимы, лучшая кровь из упавшего льда, полярные звери на леднике и Сердце зимы для вас.\n\nРастопить: долина под открытым небом, стада растут быстрее, и Живой уголь."),
    "fate.2": ("The vale melts for about a minute while somebody is near. What you have built stays where it is.", "Долина тает около минуты, пока рядом кто-то есть. Всё, что вы построили, останется на месте."),
    "cryolophosaurus.1": ("Hunter of the polar forests with a comb across its brow. Comes to the glacier or to the thawed vale once the fate of the ice is decided. Can be tamed and freezes enemies around it.",
                          "Охотник полярных лесов с гребнем поперёк лба. Приходит на ледник или в талую долину, когда решена судьба льда. Приручается и замораживает врагов вокруг."),
    "leaellynasaura.1": ("Small, warm-coated, with huge eyes and a tail three times as long as itself. Lives in little herds. A tame one shows you who is lying in wait.",
                         "Маленькая, в тёплой шубке, с огромными глазами и хвостом втрое длиннее тела. Живёт стайками. Ручная показывает, кто на вас охотится."),
}

HANDED = {
    "glacier_key": ("root", "glacier_key", "goal", ("rootmaw", "matriarch", "ashfang", "mosasaur"), (("Four Shards", "Defeat the four lords and collect the parts of the key"), ("Четыре осколка", "Победите четырёх владык и соберите части ключа"))),
    "temple": ("glacier_key", "rime_tiles", "goal", ("done",), (("Read the Walls", "Light the four fires of the temple in their order"), ("Читайте стены", "Зажгите четыре огня храма в верном порядке"))),
    "rimecrest": ("temple", "rime_seal", "challenge", ("done",), (("Thawed Out", "Defeat Rimecrest, keeper of the Heart"), ("Оттаял", "Победите Стужегрива, стража Сердца"))),
    "fate": ("rimecrest", "glacier_heart", "challenge", ("done",), (("It Is Yours to Decide", "Decide what becomes of the ice"), ("Решать вам", "Решите судьбу льда"))),
}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.BIOMES.update({"thawed_vale": ("Thawed Vale", "Талая долина"), "heart_of_ice": ("Heart of the Glacier", "Сердце ледника")})
    content.EGGS.update({"rimecrest", "cryolophosaurus", "leaellynasaura"})
    content.BOOK.update(BOOK)
    depths.TAGS["block/mineable/pickaxe"] = depths.TAGS.get("block/mineable/pickaxe", ()) + DROPS
    import texts
    texts.TITLES.update({n: v[4] for n, v in HANDED.items()})
    guide = {c: entries for c, _, entries in content.GUIDE}
    guide["world"].extend([("heart", "glacier_key", [T("heart.1"), R("glacier_key"), T("heart.2")]), ("temple", "rime_seal", [T("temple.1"), T("temple.2")]),
                           ("fate", "glacier_heart", [T("fate.1"), T("fate.2")])])
    guide["bosses"].append(("rimecrest", "winter_heart", [T("rimecrest.1"), E("rimecrest"), T("rimecrest.2"), T("rimecrest.3")]))
    guide["animals"].extend((n, f"{n}_spawn_egg", [T(f"{n}.1"), E(n)]) for n in ("cryolophosaurus", "leaellynasaura"))


def run():
    blocks()
    items()
    world()
    loot()
    for n, (parent, icon, frame, criteria, _) in HANDED.items():
        dump(f"{DATA}/lostworld/advancement/{n}.json", {"parent": L + parent, "display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"},
            "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame}, "criteria": {c: {"trigger": "minecraft:impossible"} for c in criteria}})
