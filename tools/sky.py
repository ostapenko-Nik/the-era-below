"""The sky under the vault: roots, springs of wind, the race bell, three flyers and what the journal says of them. Lists are merged by add(), files written by run()."""
import math
import numpy as np
import content, depths
from content import E, L, M, R, T, entry, pool
from generate_assets import ASSETS, DATA, blockstate, block_texture, dump, model, noise, ramp, rng, save
from tides import cube, shape, tone

BEASTS = ("quetzalcoatlus", "dimorphodon")
BARK = [(44, 34, 28), (64, 49, 38), (86, 67, 50), (110, 88, 64), (134, 110, 80)]


def blocks():
    # Old root: long fibres that run along it and part around knots.
    px = np.zeros((16, 16, 3))
    grain = noise("vaultroot", 16, 16, 2)
    for y in range(16):
        for x in range(16):
            bend = 1.2 * math.sin(y / 16 * 2 * math.pi)
            v = 0.44 + 0.13 * math.sin((x + bend) * math.pi / 2) + 0.1 * math.sin((x + bend) * math.pi / 4 + 1) + 0.5 * (grain[y // 3 * 3, x] - 0.5)
            knot = math.hypot((x - 10.5) * 0.9, (y - 6.5) * 0.6)
            px[y, x] = tone(BARK, 0.2 if knot < 1.1 else 0.62 if knot < 2 else v)
    for y, x in ((3, 2), (4, 2), (11, 6), (12, 6), (13, 7), (14, 13)):
        px[y, x] = (74, 92, 48)
    block_texture("vault_root", px)
    model("block", "vault_root", {"parent": M + "block/cube_column", "textures": {"end": L + "block/vault_root", "side": L + "block/vault_root"}})
    model("item", "vault_root", {"parent": L + "block/vault_root"})
    b = L + "block/vault_root"
    blockstate("vault_root", {"variants": {"axis=y": {"model": b}, "axis=x": {"model": b, "x": 90, "y": 90}, "axis=z": {"model": b, "x": 90}}})

    # Root hair: strands of unequal length that meet top and bottom, so that a curtain has no seams.
    for v in range(2):
        rgb, a = np.zeros((16, 16, 3)), np.zeros((16, 16))
        r = rng(f"roothair{v}")
        for s in range(6):
            x0, amp, phase = 1 + s * 2.6 + r.random(), 0.5 + r.random(), r.random() * 6
            for y in range(16):
                x = int(round(x0 + amp * math.sin(y / 16 * 2 * math.pi + phase)))
                if 0 <= x < 16:
                    rgb[y, x], a[y, x] = tone(BARK, 0.35 + 0.5 * r.random() - 0.1 * (s % 2)), 255
                    if r.random() < 0.13 and x + 1 < 16:
                        rgb[y, x + 1], a[y, x + 1] = (150, 134, 104), 255
        block_texture(f"root_hair_{v}", rgb, a)
        model("block", f"root_hair_{v}", {"parent": M + "block/cross", "textures": {"cross": L + f"block/root_hair_{v}"}})
    blockstate("root_hair", {"variants": {"": [{"model": L + f"block/root_hair_{v}"} for v in range(2)]}})
    model("item", "root_hair", {"parent": M + "item/generated", "textures": {"layer0": L + "block/root_hair_0"}})

    # Wind-worn stone with round holes; the draught has polished their rims.
    pale = [(118, 122, 122), (146, 150, 148), (172, 176, 172), (198, 201, 196)]
    side = ramp(noise("windvent", 16, 16, 4) * 0.5 + noise("windvent2", 16, 16, 2) * 0.5, pale)
    top = side.copy()
    for cx, cy, rad in ((4, 4, 2.4), (11, 5, 1.9), (6, 11, 1.9), (12, 11.5, 2.6)):
        for y in range(16):
            for x in range(16):
                d = math.hypot(x - cx, y - cy)
                if d < rad:
                    top[y, x] = (36, 40, 44) if d < rad - 0.9 else (70, 76, 78)
                elif d < rad + 1:
                    top[y, x] = (222, 226, 220) if x + y < cx + cy else (132, 136, 134)
    for y in range(16):
        for x in range(16):
            if (y * 2 + int(2 * math.sin(x * 0.8))) % 9 == 0:
                side[y, x] *= 0.8
    block_texture("wind_vent_top", top)
    block_texture("wind_vent", side)
    model("block", "wind_vent", {"parent": M + "block/cube_bottom_top", "textures": {"top": L + "block/wind_vent_top", "side": L + "block/wind_vent", "bottom": L + "block/wind_vent"}})
    model("item", "wind_vent", {"parent": L + "block/wind_vent"})
    blockstate("wind_vent", {"variants": {"": [{"model": L + "block/wind_vent", **({"y": q} if q else {})} for q in (0, 90, 180, 270)]}})

    # The bell: old bronze with a ring of wind signs.
    bronze = [(92, 62, 26), (136, 94, 38), (178, 130, 54), (214, 170, 82), (242, 210, 130)]
    v = noise("racebell", 16, 16, 4)
    px = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            px[y, x] = tone(bronze, 0.62 - 0.02 * abs(x - 5) + 0.35 * (v[y, x] - 0.5))
            if y in (4, 11):
                px[y, x] = bronze[0]
            if 6 <= y <= 9 and (x + (y % 2)) % 5 < 2:
                px[y, x] = (110, 190, 190)
    block_texture("race_bell", px)
    tex = {"0": L + "block/race_bell", "1": M + "block/dark_oak_log", "2": M + "block/gold_block", "particle": L + "block/race_bell"}
    model("block", "race_bell", {"parent": M + "block/block", "textures": tex, "elements": [
        cube((6.5, 14, 6.5), (9.5, 16, 9.5), "#1"), cube((6, 12.4, 6), (10, 14, 10)), cube((5, 6, 5), (11, 12.4, 11)), cube((4.2, 3.6, 4.2), (11.8, 6, 11.8)), cube((3.4, 2.4, 3.4), (12.6, 3.6, 12.6)), cube((7.2, 1, 7.2), (8.8, 2.4, 8.8), "#2")]})
    model("item", "race_bell", {"parent": L + "block/race_bell"})
    blockstate("race_bell", {"variants": {"": {"model": L + "block/race_bell"}}})


def pictures():
    # The hoop is tinted by the renderer, so this is white: streaks of wind on a band that fades at its edges.
    rgb, a = np.zeros((16, 64, 3)) + 255, np.zeros((16, 64))
    v = noise("windring", 64, 16, 8)
    for y in range(16):
        for x in range(64):
            streak = 0.5 + 0.5 * math.sin((x + 5 * math.sin(y * 0.7)) * math.pi / 8 + y * 0.5)
            a[y, x] = 255 * min(1, (0.42 + 0.4 * streak + 0.4 * (v[y, x] - 0.5)) * (1 if 1 <= y <= 14 else 0.5))
            rgb[y, x] = 255 - 40 * (1 - streak)
    save(f"{ASSETS}/textures/entity/wind_ring.png", rgb, a)

    def crest(x, y):
        # A torn sail between two spines, with lightning caught in it.
        u, v = (x - y) / math.sqrt(2), (x + y) / math.sqrt(2)
        w = 4.6 * math.sin(max(0, min(1, (u + 7.6) / 14)) * 2.5) + 0.4
        if not -7.4 < u < 7.6 or not -w * 0.9 < v < 1.6:
            return None
        if v > 0.7 or v < -w * 0.9 + 0.8:
            return (40, 38, 66)
        zig = -1.4 + 1.3 * (1 if int(u + 20) % 4 < 2 else -1) * (0.5 + 0.5 * math.sin(u))
        return (214, 246, 255) if abs(v - zig) < 0.75 else tone([(52, 62, 122), (74, 92, 168), (104, 128, 204)], 0.6 - v * 0.1)
    shape("storm_crest", crest, (22, 20, 38))

    ivory = [(150, 122, 82), (190, 162, 114), (224, 202, 154), (246, 232, 196)]

    def horn(x, y):
        # Curved, wide at the mouth top right.
        t = (x - y + 11) / 21
        if not 0 <= t <= 1:
            return None
        off = (x + y) / 1.414 - 3.4 * math.sin(t * math.pi) + 1.6
        w = 0.8 + 2.7 * t ** 1.6
        if abs(off) > w:
            return None
        if t > 0.93 or 0.3 < t < 0.38 or 0.6 < t < 0.67:
            return (110, 196, 200) if abs(off) < w * 0.6 else (74, 150, 160)
        return tone(ivory, 0.62 - off / w * 0.3)
    shape("wind_horn", horn, (62, 46, 30))

    def lance(x, y):
        u, v = (x - y) / math.sqrt(2), (x + y) / math.sqrt(2)
        if -9.6 < u < 2.4 and abs(v) < 0.95:
            return tone([(66, 48, 38), (92, 68, 50), (120, 92, 66)], 0.6 - v * 0.3 + (0.25 if int(u * 0.8 + 20) % 3 == 0 else 0))
        if 1.6 <= u < 3 and abs(v) < 2.4:
            return (206, 168, 84)
        if 3 <= u < 9.6:
            w = 2.1 * (1 - (u - 3) / 6.8) + 0.25
            if abs(v) < w:
                return (222, 248, 255) if abs(v) < 0.5 else (86, 112, 196) if v > 0 else (118, 150, 224)
        return None
    shape("storm_lance", lance, (26, 22, 34))
    for n in ("storm_crest", "wind_horn"):
        model("item", n, {"parent": M + "item/generated", "textures": {"layer0": L + f"item/{n}"}})
    model("item", "storm_lance", {"parent": M + "item/handheld", "textures": {"layer0": L + "item/storm_lance"}, "display": {
        "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 6, 1], "scale": [1.35, 1.35, 0.85]}, "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 6, 1], "scale": [1.35, 1.35, 0.85]}}})


def loot():
    def table(path, kind, *pools):
        dump(f"{DATA}/lostworld/loot_table/{path}.json", {"type": M + kind, "pools": list(pools)})
    smelt = [{"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}]}]
    meat = lambda a, b: pool(1, entry("dino_meat", 1, a, b, extra=smelt))
    table("chests/sky_garden", "chest", pool((3, 5), entry(M + "glow_berries", 7, 3, 9), entry(M + "phantom_membrane", 5, 1, 3), entry(M + "arrow", 5, 6, 16), entry(M + "string", 5, 2, 6), entry("amberite_ingot", 3, 1, 3), entry(M + "emerald", 4, 1, 4)),
          pool(1, entry(M + "spyglass", 2), entry("bone_glider", 2), entry(M + "book", 2, 1, 1, content.ENCHANT)))
    table("chests/sky_roost", "chest", pool((4, 6), entry(M + "cod", 6, 3, 8), entry("dino_meat", 5, 2, 5), entry(M + "phantom_membrane", 6, 2, 5), entry("amberite_ingot", 5, 2, 4), entry(M + "diamond", 3, 1, 3), entry(M + "firework_rocket", 4, 4, 10)),
          pool(1, entry("grapple", 2), entry(M + "golden_apple", 3, 1, 2), entry(M + "book", 4, 1, 1, content.ENCHANT)))
    table("chests/storm_nest", "chest", pool((5, 7), entry("amberite_ingot", 6, 3, 7), entry(M + "diamond", 5, 2, 5), entry(M + "copper_ingot", 6, 6, 18), entry(M + "experience_bottle", 5, 5, 12), entry(M + "emerald", 5, 3, 9)),
          pool(1, entry(M + "trident", 1), entry(M + "enchanted_golden_apple", 1), entry(M + "book", 4, 1, 1, content.ENCHANT)))
    table("entities/quetzalcoatlus", "entity", meat(4, 8), pool(1, entry("dino_hide", 1, 2, 5)), pool(1, entry(M + "phantom_membrane", 1, 2, 4)))
    table("entities/dimorphodon", "entity", meat(0, 1), pool(1, entry(M + "phantom_membrane", 1), chance=0.4))
    table("entities/stormcrest", "entity", pool(1, entry("storm_crest")), pool(1, entry("amberite_ingot", 1, 6, 12)), pool(1, entry("dino_hide", 1, 6, 12)), pool(1, entry(M + "phantom_membrane", 1, 6, 12)), pool(1, entry(M + "diamond", 1, 4, 9)))
    for b in ("vault_root", "wind_vent", "race_bell"):
        table(f"blocks/{b}", "block", pool(1, {"type": M + "item", "name": L + b}))
    shears = {"condition": "minecraft:any_of", "terms": [{"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}},
              {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}
    table("blocks/root_hair", "block", pool(1, {"type": M + "alternatives", "children": [{"type": M + "item", "name": L + "root_hair", "conditions": [shears]},
          {"type": M + "item", "name": M + "string", "conditions": [{"condition": "minecraft:random_chance", "chance": 0.12}]}]}))


def recipes(shaped):
    def loose(name, result, n, *parts):
        dump(f"{DATA}/lostworld/recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [{"item": p if ":" in p else L + p} for p in parts], "result": {"id": result, "count": n}})
    shaped("storm_lance", ["  C", " R ", "A  "], {"C": "storm_crest", "R": "vault_root", "A": "amberite_ingot"})
    shaped("wind_vent", ["CCC", "CBC", "CCC"], {"C": M + "calcite", "B": M + "breeze_rod"}, 4, "building")
    shaped("race_bell", ["RRR", "GMG", " G "], {"R": "vault_root", "G": M + "gold_ingot", "M": M + "phantom_membrane"}, 1, "building")
    loose("planks_from_root", M + "dark_oak_planks", 4, "vault_root")


NAMES = {
    "block": {"vault_root": ("Vault Root", "Корень свода"), "root_hair": ("Root Hair", "Корневые волоски"), "wind_vent": ("Wind Spring", "Источник ветра"), "race_bell": ("Race Bell", "Колокол гонки")},
    "item": {"storm_crest": ("Crest of the Storm", "Гребень бури"), "wind_horn": ("Wind Horn", "Рог ветра"), "wind_horn.about": ("Use: a gust throws you high into the air and others aside", "ПКМ: порыв ветра подбросит вас высоко вверх, а остальных раскидает"),
             "storm_lance": ("Storm Lance", "Копьё бури"), "storm_lance.about": ("From the saddle: the faster the mount, the harder the blow", "Верхом: чем быстрее зверь, тем сильнее удар")},
    "entity": {"quetzalcoatlus": ("Quetzalcoatlus", "Кетцалькоатль"), "dimorphodon": ("Dimorphodon", "Диморфодон"), "stormcrest": ("Stormcrest", "Бурекрыл"), "wind_ring": ("Ring of Wind", "Кольцо ветра"),
               "stormcrest.wakes": ("The lord of the air rises!", "Владыка неба взлетает!"), "stormcrest.charges": ("Its crest glows. Strike now!", "Гребень светится. Бейте сейчас!"),
               "stormcrest.falls": ("Its own lightning strikes it down. After it!", "Собственная молния сбила его. Добивайте!"), "stormcrest.dead": ("The storm is over", "Буря кончилась")},
    "gui": {"race.begins": ("Ring race: %s rings. Fly through the golden one, the clock starts there. Gold: under %s", "Гонка по кольцам: их %s. Летите в золотое, там пойдёт время. На золото: быстрее %s"),
            "race.best": ("Your best time: %s", "Ваш лучший результат: %s"), "race.ring": ("Ring %s of %s   %s", "Кольцо %s из %s   %s"), "race.off": ("Race called off", "Гонка отменена"), "race.late": ("The wind has dropped. Ring the bell to try again", "Ветер стих. Позвоните в колокол, чтобы попробовать снова"),
            "race.wings": ("Only wings count here", "Здесь считаются только крылья"), "race.nowhere": ("No room for the rings here", "Здесь кольцам не хватает места"),
            "race.done": ("Finished in %s: %s", "Финиш за %s: %s"), "race.need": ("Next medal: under %s", "Следующая медаль: быстрее %s"),
            "race.medal0": ("gold", "золото"), "race.medal1": ("silver", "серебро"), "race.medal2": ("bronze", "бронза"), "race.medal3": ("no medal", "без медали")},
}

BOOK = {
    "sky": ("Sky under the Vault", "Небо под сводом"),
    "sky.1": ("Islands of ice and rock hang under the dome, held by roots as thick as trees. Gardens grow on them, great flyers nest there, and some hide a chest.\n\nRoots as walkways join islands that lie close together.",
              "Под сводом висят острова из льда и камня, их держат корни толщиной с дерево. На них растут сады, гнездятся большие летуны, а кое-где спрятан сундук.\n\nБлизкие острова соединены корнями, по ним можно ходить."),
    "sky.2": ("The way up:\n\n1. Climb the hair on a root that reaches the ground.\n2. Open a glider over a wind spring, pale stone with holes. The wind holds you and lifts you to the islands; press forward to leave it.\n3. Fly in the saddle.",
              "Как подняться:\n\n1. Лезьте по волоскам корня, который достаёт до земли.\n2. Раскройте планёр над источником ветра, светлым камнем с дырами. Ветер удержит вас и поднимет до островов, W выведет из потока.\n3. Прилетите верхом."),
    "race": ("Ring Race", "Гонка по кольцам"),
    "race.1": ("Ring the bell on its island and rings of wind appear. The golden one is next. The clock starts in the first ring and stops above the bell. Each ring carries you on faster; a glider gains height.",
               "Позвоните в колокол на его острове, и появятся кольца ветра. Золотое следующее. Время идёт с первого кольца до последнего, над колоколом. Каждое кольцо разгоняет, а планёр ещё и поднимает."),
    "race.2": ("Glider or flyer, both count. Bronze, silver and gold each pay a prize once. For gold you get the wind horn: it throws you into the air wherever you stand.\n\nYou can build a bell of your own.",
               "Можно и на планёре, и верхом. За бронзу, серебро и золото приз дают один раз. За золото вы получите рог ветра: он подбросит вас в воздух где угодно.\n\nКолокол можно сделать и самому."),
    "quetzalcoatlus.1": ("As tall as a giraffe, with the wings of a small plane. Tame it like a Pteranodon: grappling hook, then five meals. It carries two, a friend sits down behind you. In the air the left button strikes, harder at speed.",
                         "Ростом с жирафа, с крыльями как у небольшого самолёта. Приручается как птеранодон: крюк-кошка и пять кормёжек. Везёт двоих, друг садится за вами. В полёте ЛКМ бьёт клювом, на скорости сильнее."),
    "dimorphodon.1": ("Hunts in flocks between the islands and dives at anyone who comes up to it. Those on the ground are left alone. Hold fish or meat and it stops: feed it and it is yours.",
                      "Охотится стаями между островами и пикирует на всех, кто поднялся к ним. Тех, кто на земле, не трогает. Возьмите в руку рыбу или мясо, и он перестанет. Накормите, и он ваш."),
    "stormcrest.1": ("Lord of the air. Its nest lies among standing stones on the largest island, marked on the cavern map. It dives, blows you off the edge and calls down lightning.",
                     "Владыка неба. Его гнездо среди стоячих камней на самом большом острове, оно отмечено на карте пещеры. Пикирует, сдувает с края и призывает молнии."),
    "stormcrest.2": ("Watch the crest. When it glows, hit it, with an arrow, a sword or your mount's beak. Its own lightning strikes it down and it lies stunned: now every blow counts more.",
                     "Следите за гребнем. Когда он светится, бейте: стрелой, мечом или клювом своего зверя. Собственная молния собьёт его, и он упадёт оглушённым. Тогда каждый удар сильнее."),
    "stormcrest.3": ("Lightning: rings of sparks show where it strikes. Turn aside, it aims at where you are heading.\n\nDive: go under it.\n\nGust: stay away from the edge.",
                     "Молнии: кольца искр показывают, куда ударит. Сворачивайте, он целит туда, куда вы летите.\n\nПике: уходите вниз.\n\nПорыв: держитесь дальше от края."),
    "storm_lance": ("Storm Lance", "Копьё бури"), "storm_lance.1": ("Long, and made for the saddle: the faster your mount, the harder the blow, and lightning jumps to those around. With the lance in hand the left button is yours, not your beast's.",
                    "Длинное и сделано для седла: чем быстрее ваш зверь, тем сильнее удар, а молния перескакивает на соседей. С копьём в руке ЛКМ бьёте вы, а не зверь."),
}

HANDED = {
    "sky_isle": ("root", "vault_root", "task", ("done",), (("Above the Treetops", "Set foot on an island under the vault"), ("Выше деревьев", "Ступите на остров под сводом"))),
    "two_aloft": ("sky_isle", "quetzalcoatlus_spawn_egg", "goal", ("done",), (("Room for Two", "Fly a Quetzalcoatlus with a friend"), ("Место для двоих", "Полетайте на кетцалькоатле с другом"))),
    "ring_race": ("sky_isle", "race_bell", "task", ("done",), (("Round and Back", "Finish a ring race"), ("Круг почёта", "Пройдите гонку по кольцам"))),
    "ring_gold": ("ring_race", "wind_horn", "challenge", ("done",), (("Faster than the Wind", "Win gold in a ring race"), ("Быстрее ветра", "Возьмите золото в гонке по кольцам"))),
    "stormcrest": ("sky_isle", "storm_crest", "challenge", ("done",), (("Calm after the Storm", "Defeat Stormcrest, lord of the air"), ("Затишье после бури", "Победите Бурекрыла, владыку неба"))),
    "short_circuit": ("sky_isle", "wind_vent", "goal", ("done",), (("Short Circuit", "Strike Stormcrest while its crest glows"), ("Короткое замыкание", "Ударьте Бурекрыла, пока светится гребень"))),
    "joust": ("stormcrest", "storm_lance", "goal", ("done",), (("Joust", "Hit something with the storm lance at full speed"), ("Рыцарский турнир", "Попадите копьём бури на полном ходу"))),
}

MARKS = {
    "storm_nest": ["...111..", "..1cc1..", ".1cc1...", "1ccccc1.", ".111cc1.", "..1cc1..", ".1c11...", ".11....."],
    "sky_bell": ["...11...", "..1yy1..", ".1yyyy1.", ".1yooy1.", ".1yooy1.", "1yyyyyy1", "11111111", "...11..."],
}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.LANDMARKS.update({"storm_nest": ("Storm Nest", "Гнездо бури"), "sky_bell": ("Race Bell", "Колокол гонки")})
    content.MARKS.update(MARKS)
    content.EGGS.update(BEASTS + ("stormcrest",))
    content.BOOK.update(BOOK)
    for path, ids in {"block/mineable/pickaxe": ("wind_vent", "race_bell"), "block/mineable/axe": ("vault_root",), "block/climbable": ("root_hair",), "item/swords": ("storm_lance",)}.items():
        depths.TAGS[path] = depths.TAGS.get(path, ()) + ids
    import texts
    texts.TITLES.update({n: v[4] for n, v in HANDED.items()})
    guide = {c: entries for c, _, entries in content.GUIDE}
    guide["world"].extend([("sky", "vault_root", [T("sky.1"), T("sky.2")]), ("race", "race_bell", [T("race.1"), T("race.2"), R("race_bell", "wind_vent")])])
    guide["animals"].extend((n, f"{n}_spawn_egg", [T(f"{n}.1"), E(n)]) for n in BEASTS)
    guide["bosses"].append(("stormcrest", "storm_crest", [T("stormcrest.1"), E("stormcrest"), T("stormcrest.2"), T("stormcrest.3")]))
    guide["gear"].append(("storm_lance", "storm_lance", [T("storm_lance.1"), R("storm_lance")]))


def run():
    blocks()
    pictures()
    loot()
    for n, (parent, icon, frame, criteria, _) in HANDED.items():
        dump(f"{DATA}/lostworld/advancement/{n}.json", {"parent": L + parent, "display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"},
            "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame}, "criteria": {c: {"trigger": "minecraft:impossible"} for c in criteria}})
