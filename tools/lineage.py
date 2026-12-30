"""Breeding and the ring: nest, trough, gong, eggs, prizes, and the words for them. Lists are merged by add(), files written by run()."""
import math
import numpy as np
import content, depths
from content import I, L, M, R, T, entry, pool
from generate_assets import ASSETS, DATA, blockstate, block_texture, dump, model, noise, ramp, rng
from tides import cube, shape, tone

BLOCKS = ("nest", "trough", "arena_gong")
SIDES = (("north", 0), ("east", 90), ("south", 180), ("west", 270))


def turned(name, states):
    """Four directions for every other state."""
    out = {}
    for extra, m in states.items():
        for d, y in SIDES:
            key = ",".join(x for x in (f"facing={d}", extra) if x)
            out[key] = {"model": f"{L}block/{m}", **({"y": y} if y else {})}
    blockstate(name, {"variants": out})


def items():
    egg = [(92, 74, 58), (142, 118, 88), (186, 160, 122), (220, 200, 160), (244, 232, 204)]

    def bred(x, y):
        w = 4.6 * math.sqrt(max(0, 1 - (y / 6.6) ** 2)) * (1 + 0.12 * y / 6.6)
        if abs(x) > w or abs(y) > 6.4:
            return None
        if (x * 1.9 + y * 0.8) % 4.4 < 1.2 and abs(y) < 5:
            return (188, 92, 48)
        return tone(egg, 0.66 - (x + y) * 0.075)
    shape("bred_egg", bred, (52, 38, 30))
    model("item", "bred_egg", {"parent": "minecraft:item/generated", "textures": {"layer0": L + "item/bred_egg"}})


def blocks():
    r = rng("nesttwigs")
    straw = ramp(noise("nest", 16, 16, 4) * 0.4 + r.random((16, 16)) * 0.6, [(74, 54, 32), (104, 78, 44), (140, 108, 62), (176, 144, 86)])
    for _ in range(26):
        x, y, n, d = r.integers(0, 16), r.integers(0, 16), r.integers(4, 9), r.choice((-1, 0, 1))
        c = np.array((62, 42, 26)) if r.random() < 0.5 else np.array((196, 166, 104))
        for k in range(n):
            straw[(y + d * (k // 2)) % 16, (x + k) % 16] = c * (0.85 + 0.25 * r.random())
    block_texture("nest", straw)
    shell = ramp(noise("clutch", 16, 16, 8) * 0.5 + noise("clutch2", 16, 16, 2) * 0.5, [(196, 172, 132), (214, 194, 156), (228, 212, 178), (238, 226, 198)])
    for x, y, q in ((3, 4, 1.6), (10, 3, 1.3), (7, 9, 1.9), (13, 11, 1.5), (3, 13, 1.4)):
        for j in range(16):
            for i in range(16):
                if math.hypot((i - x + 8) % 16 - 8, (j - y + 8) % 16 - 8) < q:
                    shell[j, i] = (176, 88, 48)
    block_texture("clutch_egg", shell)
    tex = {"0": L + "block/nest", "1": L + "block/clutch_egg", "particle": L + "block/nest"}
    ring = [cube((1, 0, 1), (15, 2, 15)), cube((0, 0, 2), (2.5, 4.5, 14)), cube((13.5, 0, 2), (16, 4.5, 14)), cube((2, 0, 0), (14, 4.5, 2.5)), cube((2, 0, 13.5), (14, 4.5, 16)),
            cube((1, 1, 1), (3.5, 5, 3.5)), cube((12.5, 1, 1), (15, 5, 3.5)), cube((1, 1, 12.5), (3.5, 5, 15)), cube((12.5, 1, 12.5), (15, 5, 15))]
    egg = [cube((5, 2, 5), (11, 11.5, 11), "#1"), cube((4.3, 3.5, 4.3), (11.7, 9.5, 11.7), "#1"), cube((6, 11.5, 6), (10, 13.2, 10), "#1")]
    model("block", "nest", {"parent": "minecraft:block/block", "textures": tex, "elements": ring})
    model("block", "nest_egg", {"parent": "minecraft:block/block", "textures": tex, "elements": ring + egg})
    model("item", "nest", {"parent": L + "block/nest"})
    blockstate("nest", {"variants": {"egg=false": {"model": L + "block/nest"}, "egg=true": {"model": L + "block/nest_egg"}}})

    wood = {"0": "minecraft:block/spruce_planks", "1": "minecraft:block/stripped_spruce_log", "2": L + "block/nest", "particle": "minecraft:block/spruce_planks"}
    body = [cube((0, 3, 3), (16, 4.5, 13)), cube((0, 4.5, 3), (16, 10, 4.5)), cube((0, 4.5, 11.5), (16, 10, 13)), cube((0, 4.5, 4.5), (1.5, 10, 11.5)), cube((14.5, 4.5, 4.5), (16, 10, 11.5)),
            cube((1, 0, 3.5), (3, 3, 5.5), "#1"), cube((13, 0, 3.5), (15, 3, 5.5), "#1"), cube((1, 0, 10.5), (3, 3, 12.5), "#1"), cube((13, 0, 10.5), (15, 3, 12.5), "#1")]
    model("block", "trough", {"parent": "minecraft:block/block", "textures": wood, "elements": body})
    model("block", "trough_full", {"parent": "minecraft:block/block", "textures": wood, "elements": body + [cube((1.5, 4.5, 4.5), (14.5, 8.5, 11.5), "#2"), cube((3, 8.5, 5.5), (12, 9.6, 10.5), "#2")]})
    model("item", "trough", {"parent": L + "block/trough"})
    turned("trough", {"filled=false": "trough", "filled=true": "trough_full"})

    px = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            v = 0.55 + 0.28 * math.sin(d * 1.7) - (x + y - 15) * 0.012 + 0.08 * r.random()
            px[y, x] = np.array((226, 158, 62)) * v + (16, 8, 4)
            if d < 2.6:
                px[y, x] = np.array((255, 214, 120)) * (0.82 + 0.1 * r.random())
    block_texture("arena_gong", px)
    metal = {"0": L + "block/arena_gong", "1": "minecraft:block/dark_oak_log", "2": "minecraft:block/chain", "particle": L + "block/arena_gong"}
    frame = [cube((0, 0, 6.5), (2, 16, 9.5), "#1"), cube((14, 0, 6.5), (16, 16, 9.5), "#1"), cube((0, 14, 6.4), (16, 16, 9.6), "#1"), cube((0, 0, 5), (3, 1.5, 11), "#1"), cube((13, 0, 5), (16, 1.5, 11), "#1")]
    disc = [cube((4, 2.5, 7.4), (12, 12.5, 8.6)), cube((3, 3.5, 7.4), (13, 11.5, 8.6)), cube((6.5, 6, 6.9), (9.5, 9, 9.1)), cube((4.6, 12, 7.7), (5.2, 14, 8.3), "#1"), cube((10.8, 12, 7.7), (11.4, 14, 8.3), "#1")]
    model("block", "arena_gong", {"parent": "minecraft:block/block", "textures": metal, "elements": frame + disc})
    model("item", "arena_gong", {"parent": L + "block/arena_gong"})
    turned("arena_gong", {"": "arena_gong"})
    for n in BLOCKS:
        dump(f"{DATA}/lostworld/loot_table/blocks/{n}.json", {"type": M + "block", "pools": [{"rolls": 1, "entries": [{"type": M + "item", "name": L + n}]}]})


def loot():
    def table(path, *pools):
        dump(f"{DATA}/lostworld/loot_table/{path}.json", {"type": M + "empty", "pools": list(pools)})
    table("arena/bronze", pool(1, entry("raw_amberite", 6, 1, 3), entry(M + "gold_ingot", 6, 2, 4), entry("dino_hide", 5, 2, 5), entry(M + "emerald", 4, 2, 5), entry(M + "experience_bottle", 4, 2, 5)))
    table("arena/silver", pool(2, entry("amberite_ingot", 6, 1, 3), entry(M + "gold_ingot", 6, 3, 8), entry(M + "diamond", 4, 1, 2), entry(M + "emerald", 5, 4, 9), entry(M + "golden_apple", 2), entry("beast_saddle", 1)))
    table("arena/gold", pool(3, entry("amberite_ingot", 6, 2, 5), entry(M + "diamond", 6, 1, 4), entry("amberite_block", 2), entry(M + "golden_apple", 3, 1, 2), entry(M + "netherite_scrap", 1), entry("barding", 2), entry(M + "book", 3, 1, 1, content.ENCHANT)))


def recipes(shaped):
    h = "dino_hide"
    shaped("nest", ["S S", "FHF", "SSS"], {"S": M + "stick", "F": "giant_fern", "H": h}, 1, "misc")
    shaped("trough", ["P P", "PHP", "S S"], {"P": M + "spruce_planks", "H": h, "S": M + "stick"}, 1, "misc")
    shaped("arena_gong", ["LLL", "LCL", "LAL"], {"L": M + "dark_oak_log", "C": M + "copper_block", "A": "amberite_ingot"}, 1, "misc")


NAMES = {
    "block": {"nest": ("Nest", "Гнездо"), "nest.empty": ("Feed two grown beasts of one kind beside it", "Накормите рядом двух взрослых зверей одного вида"), "nest.warm": ("%s: %s%%, warm", "%s: %s%%, в тепле"),
              "nest.cool": ("%s: %s%%. Something hot beside it would help", "%s: %s%%. С чем-нибудь горячим рядом пойдёт быстрее"), "nest.waits": ("%s: waits for its owner", "%s: ждёт хозяина"),
              "trough": ("Trough", "Кормушка"), "arena_gong": ("Arena Gong", "Гонг арены")},
    "item": {"bred_egg": ("Egg from a Nest", "Яйцо из гнезда"), "bred_egg.of": ("Egg: %s", "Яйцо: %s"), "bred_egg.tip": ("Lay it into a nest", "Положите в гнездо")},
    "entity": {"grown": ("%s has grown up. Its nature: %s", "%s теперь взрослый зверь. Нрав: %s")},
    "gui": {
        "pet.line": ("Family", "Родословная"), "pet.about": ("Back", "Назад"),
        "line.vigor": ("Vigour", "Живучесть"), "line.might": ("Might", "Сила"), "line.pace": ("Pace", "Скорость"), "line.build": ("Build", "Рост"),
        "line.gifts": ("Vigour %s, might %s, pace %s, build %s", "Живучесть %s, сила %s, скорость %s, рост %s"),
        "line.coat": ("Coat", "Окрас"), "line.nature": ("Nature", "Нрав"), "line.born": ("Origin", "Откуда"), "line.arena": ("Arena", "Арена"),
        "line.rank": ("%s of %s", "%s из %s"), "line.generation": ("Generation %s", "Поколение %s"), "line.found": ("Wild egg", "Дикое яйцо"), "line.wild": ("Born wild", "Дикий"),
        **{f"line.coat.{i}": v for i, v in enumerate((("Wild", "Дикий"), ("Rust", "Ржавый"), ("Sand", "Песчаный"), ("Slate", "Сизый"), ("Moss", "Моховой"), ("Umber", "Бурый"), ("Frost", "Морозный"), ("Heather", "Вересковый")))},
        "line.mutation.albino": ("Albino", "Альбинос"), "line.mutation.melanist": ("Night-black", "Чёрный как ночь"), "line.mutation.luminous": ("Glowing", "Светящийся"), "line.mutation.giant": ("Giant", "Гигант"),
        "line.temper.none": ("Unformed", "Не сложился"), "line.temper.fierce": ("Fierce", "Свирепый"), "line.temper.hardy": ("Hardy", "Выносливый"), "line.temper.swift": ("Swift", "Быстрый"), "line.temper.gentle": ("Gentle", "Ласковый"),
        "arena.busy": ("A fight is under way", "Бой уже идёт"), "arena.nobody": ("No grown beast of yours is near the gong", "Рядом с гонгом нет вашего взрослого зверя"),
        "arena.hurt": ("%s is hurt. Feed it first", "%s ранен. Сначала накормите"), "arena.called": ("%s waits for an opponent...", "%s ждёт противника..."),
        "arena.begins": ("%s against %s!", "%s против %s!"), "arena.won": ("%s wins!", "Побеждает %s!"), "arena.no_room": ("No room for a fight here: clear a wider ring", "Здесь тесно для боя: расчистите круг пошире"),
        "arena.challenger": ("%s, challenger %s", "%s, претендент %s")},
}

BOOK = {
    "lineage": ("Breeding", "Разведение"),
    "lineage.1": ("Build a nest and bring two grown beasts of one kind with trust of 70 or more. Feed both beside it. Hearts rise, and a few seconds later there is an egg in the nest.\n\nIt hatches in ten minutes, in three on heat. Crouch to take the egg out and give it to a friend.",
                  "Сделайте гнездо и приведите двух взрослых зверей одного вида с доверием от 70. Накормите обоих рядом. Поднимутся сердечки, и через несколько секунд в гнезде будет яйцо.\n\nОно зреет десять минут, в тепле три. Присев, яйцо можно вынуть и подарить."),
    "lineage.2": ("Every beast has four gifts: vigour, might, pace and build. A child takes each from one parent, more often the better one, and sometimes goes a step further. Coats are passed on too.\n\nVery rarely a beast is born white, black, glowing or giant. With such a parent the chance is far better.",
                  "У каждого зверя четыре дара: живучесть, сила, скорость и рост. Детёныш берёт каждый у одного из родителей, чаще лучший, а иногда идёт на шаг дальше. Передаётся и окрас.\n\nСовсем редко рождаются белые, чёрные, светящиеся и гиганты. С таким родителем шанс намного выше."),
    "upbringing": ("Upbringing", "Воспитание"),
    "upbringing.1": ("Childhood shapes a beast for life. Fights make it fierce, plenty of food hardy, walks with you swift, quiet days at home gentle.\n\nA trough feeds every tame beast within 16 blocks. Look at the Family page of a beast to see what became of it.",
                     "Детство остаётся со зверем навсегда. Бои делают его свирепым, сытная еда выносливым, прогулки с вами быстрым, тихие дни дома ласковым.\n\nКормушка кормит всех приручённых зверей в 16 блоках. Что вышло, видно на странице «Родословная»."),
    "arena": ("The Ring", "Арена"),
    "arena.1": ("Strike the gong with a grown beast beside you. If another player strikes it within five seconds, your beasts meet. Otherwise a challenger comes out of the smoke.\n\nNobody dies here: the one that falls below a fifth of its health has lost. Ten ranks, each harder, each with a prize.",
                "Ударьте в гонг, когда рядом ваш взрослый зверь. Если за пять секунд ударит и другой игрок, сойдутся ваши звери. Если нет, из дыма выйдет претендент.\n\nЗдесь никто не гибнет: проигрывает тот, у кого осталась пятая часть здоровья. Десять рангов, каждый труднее и каждый с наградой."),
}

HANDED = {
    "lineage": ("saddle", "nest", "task", ("done",), (("Family Matters", "Hatch an egg of your own beasts"), ("Семейное дело", "Вырастите яйцо от своих зверей"))),
    "mutation": ("lineage", "bred_egg", "goal", ("done",), (("One in a Thousand", "Breed a beast like no other"), ("Один на тысячу", "Выведите зверя, не похожего на других"))),
    "dynasty": ("lineage", "amberite_block", "challenge", ("done",), (("Dynasty", "Breed a beast whose gifts add up to 24"), ("Династия", "Выведите зверя, у которого сумма даров не меньше 24"))),
    "arena": ("saddle", "arena_gong", "task", ("done",), (("First Blood", "Win a fight at the gong"), ("Первая победа", "Победите в бою у гонга"))),
    "champion": ("arena", "arena_gong", "challenge", ("done",), (("Champion of the Ring", "Raise a beast to the tenth rank"), ("Чемпион арены", "Доведите зверя до десятого ранга"))),
}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.BOOK.update(BOOK)
    depths.TAGS["block/mineable/axe"] = depths.TAGS.get("block/mineable/axe", ()) + BLOCKS
    import texts
    texts.TITLES.update({n: v[4] for n, v in HANDED.items()})
    guide = {c: entries for c, _, entries in content.GUIDE}
    guide["companions"].extend([
        ("lineage", "nest", [T("lineage.1"), R("nest"), T("lineage.2")]), ("upbringing", "trough", [T("upbringing.1"), R("trough")]), ("arena", "arena_gong", [T("arena.1"), R("arena_gong")])])


def run():
    items()
    blocks()
    loot()
    for n, (parent, icon, frame, criteria, _) in HANDED.items():
        dump(f"{DATA}/lostworld/advancement/{n}.json", {"parent": L + parent, "display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"},
            "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame}, "criteria": {c: {"trigger": "minecraft:impossible"} for c in criteria}})
