"""The living cavern: cooling lava, plants that shine at night, and the words for what happens. Lists are merged by add(), files written by run()."""
import math
import numpy as np
from PIL import Image
import content, depths
from content import L, M, R, T
from generate_assets import ASSETS, DATA, blockstate, block_texture, dump, model, noise, rng

EVENTS = ("migration", "eruption", "ash_winter", "collapse", "flood")


def blocks():
    # Dark plates with fire in the cracks between them.
    r = rng("crust")
    cells = [(r.random() * 16, r.random() * 16, 0.75 + 0.4 * r.random()) for _ in range(9)]
    grain = noise("crust", 16, 16, 2)
    px = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            ds = sorted((math.hypot((x - cx + 8) % 16 - 8, (y - cy + 8) % 16 - 8), tone) for cx, cy, tone in cells)
            edge = ds[1][0] - ds[0][0]
            if edge < 0.7:
                px[y, x] = (255, 176, 62) if edge < 0.35 else (232, 96, 28)
            elif edge < 1.5:
                px[y, x] = (124, 44, 24)
            else:
                px[y, x] = np.array((48, 42, 44)) * ds[0][1] * (0.8 + 0.5 * grain[y, x])
    block_texture("cooling_lava", px)
    blockstate("cooling_lava", {"variants": {"": {"model": L + "block/cooling_lava"}}})
    model("block", "cooling_lava", {"parent": M + "block/cube_all", "textures": {"all": L + "block/cooling_lava"}})
    model("item", "cooling_lava", {"parent": L + "block/cooling_lava"})
    blockstate("high_water", {"variants": {"": {"model": M + "block/water"}}})
    dump(f"{DATA}/lostworld/loot_table/blocks/cooling_lava.json", {"type": M + "block", "pools": [{"rolls": 1, "entries": [{"type": M + "item", "name": M + "basalt"}]}]})

    for n, cold, hot, where in (("horsetail", 0.55, (150, 255, 214), lambda x, y, a, p: a[y, x] and (y == 0 or not a[y - 1, x] or p[y, x].sum() > 440)),
                                ("dawn_bloom", 0.7, (255, 236, 150), lambda x, y, a, p: a[y, x] and y < 10)):
        im = np.array(Image.open(f"{ASSETS}/textures/block/{n}.png").convert("RGBA")).astype(float)
        rgb, a = im[..., :3], im[..., 3] > 0
        out = rgb * cold + np.array((10, 26, 30))
        for y in range(16):
            for x in range(16):
                if where(x, y, a, rgb):
                    out[y, x] = rgb[y, x] * 0.25 + np.array(hot) * 0.8
        block_texture(f"{n}_lit", np.clip(out, 0, 255), im[..., 3])
        model("block", f"{n}_lit", {"parent": M + "block/cross", "textures": {"cross": L + f"block/{n}_lit"}})
    wild = [M + n for n in ("basalt", "smooth_basalt", "blackstone", "magma_block", "gravel", "sand", "moss_block", "cobbled_deepslate", "mud", "clay", "podzol", "calcite", "dripstone_block")]
    dump(f"{DATA}/lostworld/tags/block/wild_ground.json", {"values": wild + [L + "ash_block", L + "crumbling_basalt", L + "cooling_lava"]})


NAMES = {
    "block": {"cooling_lava": ("Cooling Lava", "Остывающая лава"), "high_water": ("High Water", "Паводок")},
}
KEYS = {
    "gamerule.eraBelowEvents": ("Events in the caverns of The Era Below", "События в пещерах The Era Below"),
    "event.lostworld.none.name": ("quiet", "спокойно"),
    "event.lostworld.migration": ("The ground hums: a great herd is on the move", "Земля гудит: идёт большое стадо"), "event.lostworld.migration.name": ("a great migration", "великое переселение"),
    "event.lostworld.migration.over": ("The herd has passed", "Стадо прошло"),
    "event.lostworld.eruption": ("The volcano has woken up! Watch the sky", "Вулкан проснулся! Следите за небом"), "event.lostworld.eruption.name": ("an eruption", "извержение"),
    "event.lostworld.eruption.over": ("The volcano falls silent. The lava is setting", "Вулкан затих. Лава застывает"),
    "event.lostworld.ash_winter": ("Ash hides the light. Hunters will be hungry", "Пепел закрыл свет. Хищники будут голодны"), "event.lostworld.ash_winter.name": ("an ash winter", "пепельная зима"),
    "event.lostworld.ash_winter.over": ("The ash settles, and green shoots come through it", "Пепел осел, сквозь него пробивается зелень"),
    "event.lostworld.collapse": ("The ice above you cracks!", "Лёд над вами трещит!"), "event.lostworld.collapse.name": ("the roof is coming down", "обвал свода"),
    "event.lostworld.collapse.over": ("Something dark is frozen in the fallen ice", "В упавшем льду темнеет что-то живое"),
    "event.lostworld.flood": ("The rivers rise over their banks", "Реки выходят из берегов"), "event.lostworld.flood.name": ("a flood", "паводок"),
    "event.lostworld.flood.over": ("The water runs off and leaves silt behind", "Вода уходит и оставляет ил"),
    "guide.lostworld.herds": ("Herds: %s. Hunters: %s", "Стада: %s. Хищники: %s"), "guide.lostworld.season": ("In the cavern: %s", "В пещере: %s"),
    "guide.lostworld.many.0": ("almost gone", "почти исчезли"), "guide.lostworld.many.1": ("few", "мало"), "guide.lostworld.many.2": ("some", "немного"),
    "guide.lostworld.many.3": ("plenty", "вдоволь"), "guide.lostworld.many.4": ("too many", "слишком много"),
}
BOOK = {
    "living": ("The Living Cavern", "Живая пещера"),
    "living.1": ("The cavern does not stand still. Herds of a dozen cross it with hunters at their heels. Rivers rise and leave silt behind, and sometimes old bones in it.\n\nPieces of the roof come down. What is frozen inside has better blood than anything born today: thaw it by a fire.",
                 "Пещера не стоит на месте. Через неё идут стада по дюжине зверей, а следом хищники. Реки разливаются и оставляют ил, а в нём иногда старые кости.\n\nСо свода падают глыбы. У зверя, вмёрзшего в такую глыбу, кровь лучше, чем у любого нынешнего: разморозьте его у костра."),
    "living.2": ("When the volcano wakes, glowing rocks fall and a stream of lava leaves its lake. Do not step on it while it glows. A few minutes later it is stone, and some of that stone is ore.\n\nAfter a great eruption ash hides the light for a while. Herds grow thin and hunters bold.",
                 "Когда просыпается вулкан, с неба летят раскалённые камни, а из озера выходит поток лавы. Пока он светится, не наступайте. Через несколько минут это камень, и в части его есть руда.\n\nПосле большого извержения пепел на время закрывает свет. Стада редеют, хищники смелеют."),
    "balance": ("Balance", "Равновесие"),
    "balance.1": ("The herds you hunt do not come back at once. Take too many and the hunters go hungry: they see you from further away and dare more. When there is nothing left at all, they leave.\n\nKill the hunters instead, and the herds grow beyond measure. The first page of this book says how things stand.",
                  "Стада, на которые вы охотитесь, возвращаются не сразу. Возьмёте слишком много, и хищники оголодают: замечают вас издалека и рискуют чаще. Если добычи не останется совсем, они уйдут.\n\nПеребьёте хищников, и стада разрастутся сверх меры. Как обстоят дела, сказано на первой странице этой книги."),
    "night": ("Night under the Ice", "Ночь подо льдом"),
    "night.1": ("When it gets dark above, the ice stops shining. Horsetails and dawn blooms light up, one after another.\n\nTroodons, dakotaraptors and guanlongs sleep by day and hunt now, in packs. You will see their eyes first.",
                "Когда наверху темнеет, лёд перестаёт светить. Один за другим загораются хвощи и цветы зари.\n\nТроодоны, дакотарапторы и гуаньлуны днём спят, а сейчас охотятся стаями. Первыми вы увидите их глаза."),
}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.BOOK.update(BOOK)
    depths.TAGS["block/mineable/pickaxe"] = depths.TAGS.get("block/mineable/pickaxe", ()) + ("cooling_lava",)
    import texts
    texts.TITLES["seasons"] = (("Living History", "See the cavern migrate, burn, freeze, break and flood"), ("Живая история", "Увидьте переселение, извержение, пепельную зиму, обвал и паводок"))
    first = next(entries for c, _, entries in content.GUIDE if c == "world")
    first.extend([("living", "cooling_lava", [T("living.1"), T("living.2")]), ("balance", "dino_meat", [T("balance.1")]), ("night", "dawn_bloom", [T("night.1")])])


def run():
    blocks()
    dump(f"{DATA}/lostworld/advancement/seasons.json", {"parent": L + "root", "display": {"icon": {"id": L + "cooling_lava"}, "title": {"translate": "advancement.lostworld.seasons"},
        "description": {"translate": "advancement.lostworld.seasons.text"}, "frame": "challenge"}, "criteria": {c: {"trigger": M + "impossible"} for c in EVENTS}})
