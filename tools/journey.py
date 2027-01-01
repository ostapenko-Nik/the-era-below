"""The way on under the water and deeper still: steps nine to nineteen of the journal's Progression, and the two tabs of advancements that go with them."""
import content
from content import E, L, M, R, T
from generate_assets import DATA, dump

# Each group of steps stands on a page of its own.
STEPS = {
    "path_sea": [
        ("path_sinkhole", "minecraft:heart_of_the_sea", [T("path_sinkhole.1"), R("bone_boat", "sea_chart")]),
        ("path_reef", "pearl", [T("path_reef.1"), E("plesiosaur")]),
        ("path_shell", "shellguard_chestplate", [T("path_shell.1"), E("dunkleosteus"), R("shellguard_helmet", "shellguard_chestplate"), R("shellguard_leggings", "shellguard_boots")]),
        ("path_maw", "mosasaur_fang", [T("path_maw.1"), E("mosasaur")]),
        ("path_city", "tide_heart", [T("path_city.1"), T("path_city.2")]),
        ("path_abyss", "smoker", [T("path_abyss.1"), R("depth_harpoon")]),
    ],
    "path_below": [
        ("path_ring", "rift_rune", [T("path_ring.1"), R("echo_sounder")]),
        ("path_smokers", "orichalcum_ingot", [T("path_smokers.1"), R("orichalcum_ingot_smelting", "current_spear")]),
        ("path_team", "tide_chariot", [T("path_team.1"), R("tide_chariot")]),
        ("path_graves", "ghost_lantern", [T("path_graves.1"), E("helicoprion")]),
        ("path_leviathan", "song_shell", [T("path_leviathan.1"), T("path_leviathan.2")]),
    ],
}
BOOK = {
    "path.about": ("Eight steps lead from the first descent to the Cleaver of the fifth level. Each one gives what the next one asks for.\n\nThen the way goes on under the water, and from there deeper still. Turn the page.",
                   "Восемь шагов ведут от первого спуска до Тесака пятого уровня. Каждый шаг даёт то, без чего не пройти следующий.\n\nДальше путь уходит под воду, а оттуда ещё глубже. Переверните страницу."),
    "path_sea": ("Under the Water", "Под водой"), "path_below": ("Deeper Still", "Ещё глубже"),
    "path_sinkhole": ("9. The Sinkhole", "9. Провал"),
    "path_sinkhole.1": ("Find the whirlpool on the map of the cavern, it turns in the deepest lake. Pack food, torches, a bone boat and a good weapon, then step in.\n\nA chest in the camp where you surface holds a blank sea chart. Unfold it: it shows the camps, the lairs and the ways back up.",
                        "Найдите на карте пещеры водоворот, он крутится в самом глубоком озере. Возьмите еду, факелы, костяную лодку и хорошее оружие и шагайте в воронку.\n\nВ лагере, где вы вынырнете, в сундуке лежит чистая морская карта. Разверните её: на ней лагеря, логова и пути наверх."),
    "path_reef": ("10. Reef and Plesiosaur", "10. Риф и плезиозавр"),
    "path_reef.1": ("The Shining Reef is the safest water here. Take pearls out of the open clams: two go into armour, one into the echo sounder, one into the spear.\n\nFeed a plesiosaur raw fish three times. On its back your breath does not run out, so the whole sea lies open.",
                    "Светящийся риф: самая спокойная вода в этом море. Соберите жемчуг из открытых раковин: две жемчужины нужны на броню, одна на эхолот, одна на копьё.\n\nТрижды накормите плезиозавра сырой рыбой. Верхом на нём воздух не кончается, и всё море открыто."),
    "path_shell": ("11. Shellguard Armour", "11. Панцирная броня"),
    "path_shell.1": ("Without it the Abyss crushes you. Each piece carries a quarter of the pressure.\n\nThe whole set takes 15 trilobite plates, 7 ammonite shells, 2 pearls and a jaw plate. The jaw plate comes from the Dunkleosteus: strike from the side or from behind, its front is armour.",
                     "Без неё Бездна раздавит. Каждая часть снимает четверть давления.\n\nНа весь комплект нужно 15 пластин трилобитов, 7 раковин аммонитов, 2 жемчужины и челюстная пластина. Пластина падает с дунклеостея: бейте сбоку или сзади, спереди у него броня."),
    "path_maw": ("12. The Deep Maw", "12. Глубинная Пасть"),
    "path_maw.1": ("The master of the sea circles over a nest of bones, its lair is on the chart.\n\nDodge its charge to the side. When it sucks in water, swim across the stream, not away. Three fangs and prismarine make a trident, and a hoard lies under the nest.",
                   "Хозяин моря кружит над гнездом из костей, логово отмечено на карте.\n\nОт тарана уходите вбок. Когда он тянет воду, плывите поперёк, а не прочь. Три клыка и призмарин дают трезубец, а под гнездом лежит клад."),
    "path_city": ("13. The Drowned City", "13. Затонувший город"),
    "path_city.1": ("Look through the chests of the castaways and the wrecks for torn pages. All six together make a map to the city.\n\nUnder the roof of the temple and the domes of the towers there is air to rest in.",
                    "Ищите в сундуках выживших и на кораблях вырванные страницы. Все шесть вместе складываются в карту к городу.\n\nПод крышей храма и куполами башен остался воздух, там можно отдышаться."),
    "path_city.2": ("Two gates: set the levers the way the stone eyes look, then lead the light to the eye with the mirrors.\n\nBehind them lies the Heart of the Tide. Hold it in either hand and you breathe, see and swim freely under water.",
                    "Ворот двое: поставьте рычаги так, как смотрят каменные очи, затем зеркалами доведите свет до ока.\n\nЗа ними лежит Сердце прилива. Держите его в любой руке: вы дышите, видите и свободно плаваете под водой."),
    "path_abyss": ("14. The Abyss", "14. Бездна"),
    "path_abyss.1": ("Go down in the full set, in a bathyscaphe or beside an archelon: all three keep the pressure off.\n\nThe Giant Squid seizes swimmers and drags them down. Strike until it lets go. Its beak makes the harpoon. Hoards lie by the hot vents.",
                     "Спускайтесь в полном комплекте, в батискафе или рядом с архелоном: любой из них спасает от давления.\n\nГигантский кальмар хватает пловцов и тянет вниз. Бейте, пока не отпустит. Из его клюва делают гарпун. У горячих труб лежат клады."),
    "path_ring": ("15. The Ring", "15. Кольцо"),
    "path_ring.1": ("In the deepest hollows of the Abyss stands a ring of black stone, the sea chart shows it. Swim through.\n\nThe world behind it is flooded to the roof. Use the echo sounder at once: it leads to the nearest dome of air with an island in it.",
                    "В самых глубоких впадинах Бездны стоит кольцо из чёрного камня, оно есть на морской карте. Проплывите сквозь него.\n\nМир за ним затоплен до потолка. Сразу включите эхолот: он приведёт к ближайшему куполу с воздухом и островом."),
    "path_smokers": ("16. Orichalcum", "16. Орихалк"),
    "path_smokers.1": ("The echo sounder also finds the black smokers. Orichalcum grows in their crust, an iron pickaxe is enough. Mine at least five pieces: four for the chariot, one for the spear.\n\nThe hoard lies between the three largest chimneys.",
                       "Эхолот находит и чёрных курильщиков. В их корке растёт орихалк, хватит железной кирки. Добудьте хотя бы пять кусков: четыре на колесницу и один на копьё.\n\nКлад лежит между тремя самыми большими трубами."),
    "path_team": ("17. The Tide Chariot", "17. Колесница глубин"),
    "path_team.1": ("It is dry inside, and the deep does not press on it. But it needs beasts: tame a basilosaurus with fish, nobody is faster, and call it to the harness with a lead. There is room for two beasts.\n\nAt full speed the team rams whatever is in its way.",
                    "Внутри сухо, и глубина её не давит. Но ей нужны звери: приручите рыбой базилозавра, быстрее него никого нет, и поводком поставьте в упряжку. Места хватит двоим.\n\nНа полном ходу упряжка таранит всё на пути."),
    "path_graves": ("18. The Flagship", "18. Флагман"),
    "path_graves.1": ("Ships of all ages lie around the largest one. Look for the lantern that still burns at its stern: three chests with the best of the treasure are in there.\n\nHelicoprions hunt here. Hit one hard while it saws, and it lets go.",
                      "Корабли всех времён лежат вокруг самого большого. Ищите фонарь, который ещё горит на корме: там три сундука с лучшей добычей.\n\nЗдесь охотятся геликоприоны. Ударьте посильнее, пока он пилит, и он отпустит."),
    "path_leviathan": ("19. The Leviathan", "19. Левиафан"),
    "path_leviathan.1": ("The last step. In the largest dome an island drifts, and it is alive. Climb up over the tail and tear off five leeches, then their queen on the crown.\n\nIt shakes itself: sneak. Foam rises: step aside. It dives: hold on.",
                         "Последний шаг. В самом большом куполе дрейфует остров, и он живой. Заберитесь по хвосту и сорвите пять пиявок, затем королеву на темени.\n\nВстряхивается: пригнитесь. Пошла пена: отойдите. Ныряет: держитесь."),
    "path_leviathan.2": ("Set free, it gives you its voice in a shell. Blow it, and for three minutes you and your friends breathe under water and feel no pressure, while the hunters of the sea forget about you.\n\nThe deep is yours.",
                         "Освобождённый, он подарит вам свой голос в раковине. Подуйте в неё, и три минуты вы с друзьями дышите под водой и не чувствуете давления, а морские хищники ненадолго забудут о вас.\n\nГлубина теперь ваша."),
}

has = lambda *items: {"done": {"trigger": M + "inventory_changed", "conditions": {"items": [{"items": L + i} for i in items]}}}
at = lambda **where: {"trigger": M + "location", "conditions": {"player": [{"condition": M + "location_check", "predicate": where}]}}
ride = lambda *beasts: {"done": {"trigger": M + "started_riding", "conditions": {"player": [{"condition": M + "any_of", "terms": [
    {"condition": M + "entity_properties", "entity": "this", "predicate": {"vehicle": {"type": L + n}}} for n in beasts]}]}}}
slay = lambda n: {"done": {"trigger": M + "player_killed_entity", "conditions": {"entity": [{"condition": M + "entity_properties", "entity": "this", "predicate": {"type": L + n}}]}}}
WATERS = ("ink_plain", "smoker_field", "ship_graveyard", "air_hollow", "leviathan_vault")
# name: parent (or the picture behind a tab of its own), icon, frame, criteria, title and text in both languages
ADVANCEMENTS = {
    "silent_sea": ("sunken_bricks", "sea_chart", "task", {"done": at(dimension=L + "hushed_sea")}, ("The Hushed Sea", "A sea without a sun, under the lakes of the cavern"), ("Безмолвное море", "Море без солнца под озёрами пещеры")),
    "reef": ("silent_sea", "rose_glowcoral", "task", {"done": at(biomes=L + "shining_reef")}, ("A Light Left On", "Swim to the Shining Reef"), ("Кто-то оставил свет", "Доплывите до Светящегося рифа")),
    "pearl": ("reef", "pearl", "task", has("pearl"), ("It Was Open", "Take a pearl out of a clam"), ("Было не заперто", "Достаньте жемчужину из раковины")),
    "sea_rider": ("silent_sea", "plesiosaur_spawn_egg", "goal", ride("plesiosaur", "archelon", "basilosaurus"), ("Sea Legs", "Ride a beast of the sea"), ("Морская походка", "Прокатитесь верхом на морском звере")),
    "shellguard": ("dunkleosteus", "shellguard_chestplate", "challenge", has(*(f"shellguard_{p}" for p in content.PIECES)), ("Under Pressure", "Put together the whole Shellguard set"), ("Под давлением", "Соберите полный панцирный комплект")),
    "harpoon": ("giant_squid", "depth_harpoon", "goal", has("depth_harpoon"), ("Its Own Beak", "Make a depth harpoon"), ("Его же клювом", "Сделайте глубинный гарпун")),
    "under_abyss": ("rift_stone", "rift_rune", "task", {"done": at(dimension=L + "below_abyss")}, ("Below the Abyss", "A world flooded to the roof"), ("Под Бездной", "Мир, затопленный до потолка")),
    "orichalcum": ("under_abyss", "orichalcum_ingot", "task", has("orichalcum_ingot"), ("Red Gold", "Smelt an ingot of orichalcum"), ("Красное золото", "Выплавьте слиток орихалка")),
    "current_spear": ("orichalcum", "current_spear", "goal", has("current_spear"), ("Go with the Flow", "Make a current spear"), ("По течению", "Сделайте копьё течения")),
    "helicoprion": ("under_abyss", "helicoprion_spawn_egg", "goal", slay("helicoprion"), ("Sawn Off", "Defeat a Helicoprion"), ("Пила затупилась", "Победите геликоприона")),
    "all_waters": ("deep_breath", "echo_sounder", "challenge", {w: at(biomes=L + w) for w in WATERS}, ("Nothing Left Dark", "Visit all five waters below the Abyss"), ("Тёмных мест не осталось", "Побывайте во всех пяти водах под Бездной")),
}


def add():
    content.BOOK.update(BOOK)
    steps = next(entries for c, _, entries in content.GUIDE if c == "path")
    for group, entries in STEPS.items():
        steps.extend(entries)
        content.GROUPS.update({e: group for e, _, _ in entries})
    import texts
    texts.TITLES.update({n: v[4:] for n, v in ADVANCEMENTS.items()})


def run():
    for n, (parent, icon, frame, criteria, _, _) in ADVANCEMENTS.items():
        tab = n in ("silent_sea", "under_abyss")
        show = {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"}, "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame}
        if tab:
            # The step into that world has its own message already.
            show |= {"background": L + f"textures/block/{parent}.png", "show_toast": False, "announce_to_chat": False}
        dump(f"{DATA}/lostworld/advancement/{n}.json", ({} if tab else {"parent": L + parent}) | {"display": show, "criteria": criteria})
