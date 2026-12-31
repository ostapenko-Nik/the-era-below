"""Names, messages and journal pages for what depths.py makes, in both languages. Merged into content.py's own."""
import content
from content import E, I, R, T

SKILLS = {
    "ram": ("Ram", "Таран", "Runs through enemies and brushwood and throws both aside.", "Проносится сквозь врагов и заросли, раскидывая и тех и других."),
    "miner": ("Miner", "Рудокоп", "Its club cracks every ore within five blocks. The ore goes into the bags.", "Булавой раскалывает всю руду в пяти блоках. Добыча падает в сумки."),
    "scent": ("Tracker", "Следопыт", "Leads the way to whatever you hold: ore or an egg. With empty hands: to an alpha or an unopened chest.", "Ведёт к тому, что у вас в руке: к руде или гнезду. С пустой рукой: к альфе или нетронутому сундуку."),
    "fetch": ("Fetch", "Посыльный", "Brings you things lying around, on its own as well.", "Приносит вам вещи, что лежат вокруг. Делает это и сам."),
    "warmth": ("Warm Plates", "Тёплые пластины", "Fire resistance and healing for everybody of yours nearby. You do not freeze beside it.", "Огнестойкость и лечение всем своим рядом. Возле него вы не мёрзнете."),
    "thorns": ("Thorns", "Шипы", "A sweep of spikes all around.", "Круговой удар шипами."),
    "gallop": ("Gallop", "Галоп", "A long run at full speed. Carries twice as much as the others.", "Долгий бег на полной скорости. Несёт вдвое больше остальных."),
    "breaker": ("Breaker", "Пролом", "Goes through plain rock head first. A long press digs deeper.", "Пробивает головой камень. Чем дольше держать, тем глубже."),
    "venom": ("Venom", "Яд", "Spits a cone of poison that also blinds.", "Плюёт ядом веером, ослепляя врагов."),
    "pounce": ("Pounce", "Прыжок", "A leap far ahead. Wild beasts hardly notice its rider.", "Прыгает далеко вперёд. Дикие звери почти не замечают седока."),
    "fisher": ("Fisher", "Рыболов", "Pulls fish out of water close by.", "Выхватывает рыбу из воды рядом."),
    "terror": ("Terror", "Ужас", "A roar that puts everything to flight.", "Рёв, от которого бегут все."),
    "frost": ("Frost", "Мороз", "A stomp that freezes enemies to the ground.", "Топот, от которого враги примерзают к земле."),
    "torpedo": ("Torpedo", "Торпеда", "Shoots ahead under water and rams.", "Рывок под водой с ударом."),
}

NAMES = {
    "block": {
        "undertow": ("Undertow", "Восходящая вода"), "maelstrom": ("Maelstrom", "Водоворот"), "glowcap": ("Glowcap", "Светошляпник"), "duskcap": ("Duskcap", "Сумрачник"), "glowcap_stem": ("Glowcap Stem", "Ножка светошляпника"),
        "glowworms": ("Glowworm Rock", "Камень со светлячками"), "spore_tuft": ("Spore Tuft", "Споровый пучок"), "beast_trap": ("Beast Trap", "Капкан на зверя"),
        "skeleton_stand": ("Skeleton Stand", "Постамент для скелета"), "skeleton_stand.has": ("These bones are already in place", "Эти кости уже на месте"), "skeleton_stand.skull": ("Start with a skull", "Начните с черепа"),
        "display_case": ("Display Case", "Витрина"), "trophy": ("Trophy", "Трофей"), "trophy.of": ("Trophy: %s", "Трофей: %s"), "trophy.hint1": ("On a wall: the head. On the floor: a figurine", "На стене: голова. На полу: фигурка"),
        "trophy.hint2": ("Use: turn the figurine or hear its voice. Redstone wakes it too", "ПКМ: повернуть фигурку или услышать голос. Редстоун тоже его будит")},
    "item": {
        "sea_chart": ("Chart of the Hushed Sea", "Карта Безмолвного моря"), "sea_chart.blank": ("Take it in hand in the Hushed Sea: it draws the waters around you", "Возьмите в руку в Безмолвном море: нанесёт воды вокруг"),
        "sea_chart.open": ("Use: unfold", "ПКМ: развернуть"), "sea_chart.nowhere": ("Only the Hushed Sea can be drawn on this", "На неё можно нанести только Безмолвное море"),
        "beast_saddle": ("Beast Saddle", "Седло для зверя"), "pack_bags": ("Pack Bags", "Вьючные сумки"), "barding": ("Barding", "Броня для зверя"),
        "lure": ("Beast Horn", "Манок"), "lure.blank": ("Use on a beast to learn its voice", "ПКМ по зверю, чтобы запомнить его голос"), "lure.voice": ("Voice: %s", "Голос: %s"),
        "lure.tuned": ("The horn now calls: %s", "Манок теперь зовёт: %s"), "lure.heard": ("%s: %s heard you", "%s: услышали %s"), "lure.none": ("Nobody answers", "Никто не отзывается"),
        "smoke_bomb": ("Smoke Bomb", "Дымовая шашка"), "bone_glider": ("Bone Glider", "Костяной планер"), "bone_boat": ("Bone Boat", "Костяная лодка"), "silent_membrane": ("Silent Membrane", "Безмолвная перепонка"),
        "mosasaur_fang": ("Deep Fang", "Глубинный клык"), "naturalist_charm": ("Naturalist's Charm", "Амулет натуралиста"),
        "fossil_skull": ("Fossil Skull", "Окаменелый череп"), "fossil_skull.of": ("Fossil Skull: %s", "Окаменелый череп: %s"), "fossil_spine": ("Fossil Spine", "Окаменелый позвоночник"),
        "fossil_ribs": ("Fossil Ribs", "Окаменелые рёбра"), "fossil_limbs": ("Fossil Limbs", "Окаменелые лапы"), "fossil_tail": ("Fossil Tail", "Окаменелый хвост"),
        "shadow_helmet": ("Shadow Hood", "Капюшон Тени"), "shadow_chestplate": ("Shadow Cloak", "Накидка Тени"), "shadow_leggings": ("Shadow Leggings", "Штаны Тени"), "shadow_boots": ("Shadow Boots", "Сапоги Тени"),
        "rider_helmet": ("Rider Helmet", "Шлем Всадника"), "rider_chestplate": ("Rider Jacket", "Куртка Всадника"), "rider_leggings": ("Rider Breeches", "Штаны Всадника"), "rider_boots": ("Rider Boots", "Сапоги Всадника"),
        "firewalker_helmet": ("Firewalker Mask", "Маска Огнехода"), "firewalker_chestplate": ("Firewalker Cuirass", "Панцирь Огнехода"), "firewalker_leggings": ("Firewalker Greaves", "Поножи Огнехода"), "firewalker_boots": ("Firewalker Boots", "Сапоги Огнехода")},
    "entity": {
        "plesiosaur": ("Plesiosaur", "Плезиозавр"), "ichthyosaur": ("Ichthyosaur", "Ихтиозавр"), "mosasaur": ("Deep Maw", "Глубинная Пасть"), "harker": ("Harker", "Слухач"),
        "smoke_bomb": ("Smoke Bomb", "Дымовая шашка"), "smoke_cloud": ("Smoke", "Дым"), "bone_boat": ("Bone Boat", "Костяная лодка"), "alpha": ("Alpha: %s", "Альфа: %s"),
        "studied": ("New in the journal: %s", "Новое в дневнике: %s"),
        "full": ("%s is not hungry yet", "%s пока не хочет есть"), "no_gear": ("%s cannot wear this", "%s не может это носить"), "too_young": ("%s is too young for this", "%s ещё слишком мал для этого"),
        "no_trust": ("%s does not trust you enough: %s of %s", "%s пока недостаточно вам доверяет: %s из %s"), "won_over": ("%s is yours now", "%s теперь с вами"),
        "meals": ("%s eats from your hand: %s of %s", "%s ест с руки: %s из %s"),
        "trust.30": ("%s will carry a saddle now", "%s позволит надеть седло"), "trust.50": ("%s will carry bags now", "%s позволит повесить сумки"),
        "trust.70": ("%s will wear barding now", "%s позволит надеть броню"), "trust.80": ("%s trusts you fully: its skill is at full strength", "%s доверяет вам полностью: умение работает в полную силу"),
        "no_ore": ("No ore in reach", "Рядом нет руды"), "no_water": ("There is no water here", "Рядом нет воды"),
        "scent.none": ("It has lost the scent", "Следа нет"), "scent.ore": ("It smells ore, %s blocks away", "Чует руду, до неё %s м"), "scent.nest": ("It smells a nest, %s blocks away", "Чует гнездо, до него %s м"),
        "scent.alpha": ("It smells an alpha, %s blocks away", "Чует альфу, до неё %s м"), "scent.hoard": ("It smells an unopened chest, %s blocks away", "Чует нетронутый сундук, до него %s м"),
        "ashfang.storm": ("He goes dark. Get him to run into a horn!", "Он погас. Пусть врежется в каменный рог!"), "ashfang.dazed": ("The horn is broken, he is dazed: strike!", "Рог расколот, он оглушён: бейте!")},
    "gui": {
        "pet.stay": ("Wait here", "Жди здесь"), "pet.come": ("Follow me", "За мной"), "pet.rest": ("Rest here", "Отдыхай"), "pet.bags": ("Open bags", "Сумки"), "pet.strip": ("Take gear off", "Снять всё"),
        "pet.health": ("Health", "Здоровье"), "pet.trust": ("Trust", "Доверие"), "pet.growth": ("Growth", "Рост"), "pet.saddle": ("Saddle", "Седло"), "pet.pack": ("Bags", "Сумки"), "pet.armor": ("Barding", "Броня"),
        "pet.on": ("on", "надето"), "pet.may": ("can wear", "можно надеть"), "pet.needs": ("trust %s", "доверие %s"), "pet.skill": ("Skill:", "Умение:"),
        **{f"pet.skill.{k}": (v[0], v[1]) for k, v in SKILLS.items()}, **{f"pet.skill.{k}.about": (v[2], v[3]) for k, v in SKILLS.items()}},
}

BIOMES = {"hushed_sea": ("Hushed Sea", "Безмолвное море"), "pale_shore": ("Pale Shore", "Бледный берег"), "spore_thicket": ("Spore Thicket", "Споровая чаща"), "giants_graveyard": ("Giants' Graveyard", "Кладбище гигантов")}

TITLES = {
    "skeleton": (("Standing Again", "Assemble a whole skeleton on a stand"), ("Снова на ногах", "Соберите целый скелет на постаменте")),
    "naturalist": (("Naturalist", "Watch every beast with the journal in your pack"), ("Натуралист", "Понаблюдайте за каждым зверем с дневником в сумке")),
}

SETS = ("shadow", "rider", "firewalker", "shellguard")
pages = lambda s: [R(f"{s}_helmet", f"{s}_chestplate"), R(f"{s}_leggings", f"{s}_boots")]

COMPANIONS = ("companions", "beast_saddle", [
    ("young", "dino_egg", [T("young.1"), T("young.2")]),
    ("winning", "beast_trap", [T("winning.1"), R("beast_trap", "lure")]),
    ("trust", "dino_meat", [T("trust.1"), T("trust.2")]),
    ("riding", "beast_saddle", [T("riding.1"), R("beast_saddle", "pack_bags"), T("riding.2"), R("barding")]),
    ("skills", "smoldering_fang", [T("skills.1"), T("skills.2")])])
DEPTHS = ("depths", "glowcap", [
    ("sinkhole", "minecraft:heart_of_the_sea", [T("sinkhole.1"), T("sinkhole.2")]),
    ("sea", "bone_boat", [T("sea.1"), R("bone_boat")]),
    ("chart", "sea_chart", [T("chart.1"), R("sea_chart")]),
    ("thicket", "spore_tuft", [T("thicket.1"), T("thicket.2")]),
    ("graveyard", "minecraft:brush", [T("graveyard.1"), R("skeleton_stand")]),
    ("caves", "clear_ice", [T("caves.1")])])

BOOK = {
    "studied": ("Studied", "Изучен"), "unstudied": ("Not studied: watch it for two seconds", "Не изучен: смотрите на него две секунды"), "progress": ("Beasts studied: %s of %s", "Изучено зверей: %s из %s"),
    "companions": ("Companions", "Питомцы"), "companions.about": ("A beast can be hatched, won over in a trap or thawed out of the ice. Treat it well and it will carry you, your things and your fights.",
        "Зверя можно вырастить из яйца, приманить в капкане или оттаять изо льда. Будьте с ним ласковы, и он понесёт вас, ваши вещи и ваши битвы."),
    "depths": ("The Lower Tier", "Нижний ярус"), "depths.about": ("Under the lakes of the cavern lies a dark sea with its own shores, woods and dead.", "Под озёрами пещеры лежит тёмное море со своими берегами, лесами и мертвецами."),
    "young.2": ("Which one is a matter of luck, even a tyrannosaur. It takes you for its parent, follows and fights for you.\n\nGrows up in a day, faster if fed: meat for hunters, plants for the rest.\n\nSneak and use: opens a page about it, with orders and gear.",
                "Кто именно, решает случай, может быть и тираннозавр. Он принимает вас за родителя, ходит следом и дерётся за вас.\n\nВырастает за сутки, с кормом быстрее: хищникам мясо, остальным растения.\n\nПрисед и ПКМ: страничка о нём, приказы и снаряжение."),
    "winning": ("Winning a Wild One", "Как приручить дикого"), "winning.1": ("Set a beast trap on its path. It holds a beast for fifteen seconds: feed it three times and it is yours.\n\nThe horn helps: use it on a beast to learn the voice, then blow. Every wild one of that kind within a hundred blocks comes to look.\n\nGreat beasts cannot be held.",
        "Поставьте капкан на его пути. Он держит зверя пятнадцать секунд: покормите трижды, и зверь ваш.\n\nПоможет манок: ПКМ по зверю запомнит голос, ещё ПКМ протрубит. Все дикие этого вида в сотне блоков придут посмотреть.\n\nВеликих зверей капкан не держит."),
    "trust": ("Trust", "Доверие"), "trust.1": ("From 0 to 100. It grows with food, time spent together and shared victories, and falls when you strike your own beast.\n\n30: saddle\n50: bags\n70: barding\n80: skill at full strength",
        "От 0 до 100. Растёт от еды, времени рядом и общих побед, падает, если ударить своего зверя.\n\n30: седло\n50: сумки\n70: броня\n80: умение в полную силу"),
    "trust.2": ("A beast defends you: against whoever hurts you and whoever you strike.\n\nTold to wait, it stays on the spot. Otherwise it follows and catches up when you are far.", "Зверь вступается за вас: против того, кто ранил вас, и того, кого бьёте вы.\n\nС приказом ждать стоит на месте. Иначе идёт следом и догоняет, если вы ушли далеко."),
    "riding": ("In the Saddle", "Верхом"), "riding.1": ("Use a saddle, bags or barding on a grown beast to put it on.\n\nEmpty hand: ride. Left button: strike. Jump: its skill, hold for more. Sneak: get off.\n\nBags open from the beast's page.", "Седло, сумки и броню надевают на взрослого зверя ПКМ.\n\nПустая рука: сесть. Левая кнопка: удар. Прыжок: умение, держите дольше, чтобы вышло сильнее. Присед: слезть.\n\nСумки открываются со странички зверя."),
    "riding.2": ("Barding takes a good part of every blow.\n\nAn iguanodon carries twice as much. A plesiosaur is ridden under water.", "Броня гасит заметную часть каждого удара.\n\nИгуанодон несёт вдвое больше. На плезиозавре плавают под водой."),
    "skills": ("What They Can Do", "Кто что умеет"),
    "skills.1": ("\n".join(f"{b}: {t}" for b, t in (("Triceratops", "rams"), ("Ankylosaurus", "breaks ore"), ("Dakotaraptor", "tracks ore, nests, alphas and chests"), ("Troodon", "fetches things"), ("Stegosaurus", "warms and heals"), ("Kentrosaurus", "spikes all around"), ("Iguanodon", "gallops"))),
                 "\n".join(f"{b}: {t}" for b, t in (("Трицератопс", "таранит"), ("Анкилозавр", "раскалывает руду"), ("Дакотараптор", "ведёт к руде, гнезду, альфе, сундуку"), ("Троодон", "приносит вещи"), ("Стегозавр", "греет и лечит"), ("Кентрозавр", "бьёт шипами по кругу"), ("Игуанодон", "мчит галопом")))),
    "skills.2": ("\n".join(f"{b}: {t}" for b, t in (("Pachycephalosaurus", "breaks through rock"), ("Dilophosaurus", "spits venom"), ("Guanlong", "leaps, goes unseen"), ("Baryonyx", "fishes"), ("Tyrannosaurus", "puts all to flight"), ("Mammoth", "freezes"), ("Plesiosaur", "rams under water"))),
                 "\n".join(f"{b}: {t}" for b, t in (("Пахицефалозавр", "пробивает камень"), ("Дилофозавр", "плюёт ядом"), ("Гуаньлун", "прыгает, его не замечают"), ("Барионикс", "ловит рыбу"), ("Тираннозавр", "обращает в бегство"), ("Мамонт", "замораживает"), ("Плезиозавр", "таранит под водой")))),
    "sinkhole": ("The Sinkhole", "Провал"), "sinkhole.1": ("In the deepest lake of the cavern a whirl turns over a funnel in the rock. Let it take you, and you come up in another sea.\n\nThe cavern map shows the place. Bring food, torches and a boat.", "В самом глубоком озере пещеры крутится водоворот, воронка уходит глубоко в скалу. Шагните в неё и вынырнете в другом море.\n\nМесто отмечено на карте пещеры. Возьмите еду, факелы и лодку."),
    "sinkhole.2": ("The way back is a column of rising water by the standing stones on the island where you came up. Such columns stand on other islands too: look for the light.", "Обратно ведёт столб восходящей воды у стоячих камней, на том же острове. Такие столбы есть и на других островах, ищите свет."),
    "chart": ("Sea Chart", "Морская карта"), "chart.1": ("The camp beside the place where you come up has a blank chart in its chest. Use it, and it shows a thousand blocks of sea around you.\n\nMarked: ways back up, camps, wrecks, lairs. A click on a place leads you there.",
        "В лагере рядом с местом, где вы вынырнули, в сундуке лежит чистая морская карта. ПКМ: на ней появится море на тысячу блоков вокруг.\n\nОтмечены пути наверх, лагеря, корабли и логова. Щелчок по месту поведёт к нему."),
    "sea": ("The Hushed Sea", "Безмолвное море"), "sea.1": ("No sun here, only threads of light on the roof. Wrecks lie on the bottom, and there are chests in them.\n\nPlesiosaurs are gentle and take fish from the hand. A bone boat is faster than a wooden one and stands four rams from below.",
        "Солнца здесь нет, только нити света на своде. На дне лежат корабли, в них сундуки.\n\nПлезиозавры мирные и берут рыбу с руки. Костяная лодка быстрее деревянной и выдержит четыре удара снизу."),
    "thicket": ("Spore Thicket", "Споровая чаща"), "thicket.1": ("Mushrooms as tall as houses. Under the dark ones it is black as night; the light ones glow.\n\nHere live Harkers: blind, but they hear steps, digging, blows and doors.", "Грибы выше домов. Под тёмными черно, как ночью, светлые светятся.\n\nЗдесь живут Слухачи: слепые, но слышат шаги, копание, удары и двери."),
    "thicket.2": ("Go crouching, and they pass by. Something noisy thrown or blown far off draws them away.\n\nFrom them comes the silent membrane for the Shadow set.", "Идите крадучись, и они пройдут мимо. Шум в стороне, например манок, уводит их прочь.\n\nС них падает безмолвная перепонка для комплекта Тени."),
    "graveyard": ("Giants' Graveyard", "Кладбище гигантов"), "graveyard.1": ("Giants came here to die. Look for suspicious sand and gravel between the bones and clean it with a brush: skulls, spines, ribs, limbs and tails.\n\nSet them on a stand, skull first: it decides whose skeleton it will be. Empty hand turns it, sneaking changes the size.",
        "Сюда уходили умирать гиганты. Ищите среди костей подозрительный песок и гравий и чистите кистью: там черепа, позвоночники, рёбра, лапы и хвосты.\n\nСтавьте их на постамент, начиная с черепа: он решает, чей это скелет. Пустая рука поворачивает, с приседом меняет размер."),
    "caves": ("Frozen Caves", "Ледяные пещеры"), "caves.1": ("Holes with a ladder and a flag lead into the thick of the glacier. In the halls below beasts stand frozen in clear ice.\n\nPut fire or a torch beside the ice and wait. The beast wakes calm and eats from your hand.", "Проломы с лестницей и флажком ведут в толщу ледника. В залах внизу стоят звери, вмёрзшие в прозрачный лёд.\n\nПоставьте рядом огонь или факел и подождите. Зверь проснётся спокойным и возьмёт еду с руки."),
    "alphas": ("Alphas and Habits", "Альфы и повадки"), "alphas.1": ("One beast in fourteen is an alpha: larger, tougher, in other colours. Hunters call the pack with a roar and their bites bleed, plant eaters send a wave through the ground.\n\nAn alpha always leaves its head: hang it on a wall or stand a figurine of the beast on a shelf.",
        "Один зверь из четырнадцати альфа: крупнее, крепче, другого цвета. Хищники рёвом зовут стаю, и раны от них кровоточат, травоядные бьют волной по земле.\n\nС альфы всегда падает голова: её вешают на стену, а на полке из неё выходит фигурка."),
    "alphas.2": ("Beasts drink at the lakes, sleep in turns with one on guard, and gather at a carcass.\n\nA herd stands by its nest: touch the eggs and all of it comes for you.", "Звери ходят к воде, спят по очереди, оставив сторожа, и сходятся к туше.\n\nСтадо стережёт своё гнездо: троньте яйца, и на вас пойдут все."),
    "plesiosaur.1": ("Long neck, four flippers and no malice. Swims up to look at divers. Takes raw fish, three meals are enough. Ridden under water, and its rider does not run out of air.", "Длинная шея, четыре ласта и никакой злобы. Подплывает посмотреть на ныряльщиков. Берёт сырую рыбу, хватит трёх раз. На нём плавают под водой, и воздух у седока не кончается."),
    "ichthyosaur.1": ("Fast, shy, always in a school. Food for everything larger in this sea.", "Быстрый, пугливый, всегда в стае. Еда для всех, кто в этом море крупнее."),
    "harker.1": ("Blind hunter of the thicket. Clicks in the dark and listens. A crouching traveller does not exist for it, a running one is dinner. Silent membranes come from it.", "Слепой охотник чащи. Щёлкает в темноте и слушает. Крадущегося для него нет, бегущий для него ужин. С него падают безмолвные перепонки."),
    "mosasaur.1": ("Master of the Hushed Sea. Sleeps over a nest of bones on the bottom, with a hoard under it. Takes boats from below.", "Хозяин Безмолвного моря. Держится над гнездом из костей на дне, под которым лежит клад. Лодки бьёт снизу."),
    "mosasaur.2": ("Circles, then rams: swim aside. Opens its maw and draws in water: swim across, not away. Leaps out at whoever floats on top.\n\nBelow half health it puts out the lights and strikes from the dark.\n\nLeaves fangs: three of them and prismarine make a trident.",
        "Кружит, затем таранит: уходите вбок. Разевает пасть и тянет воду: плывите поперёк, а не прочь. Выпрыгивает на тех, кто на поверхности.\n\nКогда здоровья меньше половины, гасит огни и бьёт из темноты.\n\nОставляет клыки: три клыка и призмарин дают трезубец."),
    "ashfang.3": ("At half health he goes dark. Ash blinds you, blows hardly hurt him. Embers on the ground show his run: stand before a stone horn and step aside. The horn breaks, he is dazed and takes half as much again.\n\nWhen he falls, five chests rise. The middle one holds the Abyss Cleaver.",
        "На половине здоровья он гаснет. Пепел слепит, удары почти не ранят. Угли на земле показывают путь рывка: встаньте у каменного рога и отойдите вбок. Рог расколется, зверь оглушён и получает в полтора раза больше.\n\nКогда он падает, поднимаются пять сундуков. В среднем Тесак бездны."),
    "shadow": ("Shadow Set", "Комплект Тени"), "shadow.1": ("Full set: beasts notice you half as far away, and your steps make no sound. Harkers do not hear you walk.\n\nMembranes come from Harkers.", "Полный комплект: звери замечают вас вдвое ближе, а шаги не слышны. Слухачи не слышат, как вы идёте.\n\nПерепонки падают со Слухачей."),
    "rider": ("Rider Set", "Комплект Всадника"), "rider.1": ("Full set: the beast under you runs faster and hits a third harder, and trust grows twice as fast.", "Полный комплект: зверь под вами быстрее и бьёт на треть сильнее, а доверие растёт вдвое быстрее."),
    "firewalker": ("Firewalker Set", "Комплект Огнехода"), "firewalker.1": ("Full set: you walk on lava as on the ground and do not burn. Sneak to sink into it.", "Полный комплект: вы ходите по лаве, как по земле, и не горите. Присед, чтобы погрузиться."),
    "glider": ("Bone Glider", "Костяной планер"), "glider.1": ("Hold use in the air. It carries you where you look: down is faster, up is slower.\n\nOver steam vents, fire and lava warm air lifts you.", "Держите ПКМ в воздухе. Несёт туда, куда смотрите: вниз быстрее, вверх медленнее.\n\nНад отдушинами, огнём и лавой поднимает тёплый воздух."),
    "smoke": ("Smoke Bomb", "Дымовая шашка"), "smoke.1": ("Throw it. For fifteen seconds the smoke drives out spore fog, and no beast finds anybody inside.\n\nIt does not blind great beasts.", "Бросьте её. Пятнадцать секунд дым гонит споровый туман, и ни один зверь не найдёт того, кто внутри.\n\nВеликих зверей не обманешь."),
    "museum": ("Trophies and Museum", "Трофеи и музей"), "museum.1": ("Heads of alphas hang on walls. A display case shows one thing under glass. Skeletons stand on a stand.\n\nCarry this journal and watch each beast for two seconds: it is marked as studied. Whoever has studied them all gets the Naturalist's Charm.\n\nWith the charm in your pack plant eaters forgive and hunters notice you later.",
        "Головы альф вешают на стену. Витрина показывает одну вещь под стеклом. Скелеты стоят на постаменте.\n\nНосите этот дневник и смотрите на каждого зверя две секунды: он отметится изученным. Кто изучил всех, получит Амулет натуралиста.\n\nС ним в сумке травоядные вас прощают, а хищники замечают позже."),
}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.BIOMES.update(BIOMES)
    content.EGGS.update({"plesiosaur", "ichthyosaur", "mosasaur", "harker"})
    content.BOOK.update(BOOK)
    guide = {c: (icon, entries) for c, icon, entries in content.GUIDE}
    animals = guide["animals"][1]
    animals[:] = [e for e in animals if e[0] != "young"]
    animals += [(n, f"{n}_spawn_egg", [T(f"{n}.1"), E(n)]) for n in ("plesiosaur", "ichthyosaur", "harker")]
    animals.insert(0, ("alphas", "trophy", [T("alphas.1"), T("alphas.2")]))
    guide["bosses"][1].append(("mosasaur", "mosasaur_fang", [T("mosasaur.1"), E("mosasaur"), T("mosasaur.2")]))
    guide["gear"][1].extend([(s, f"{s}_chestplate", [T(f"{s}.1")] + pages(s)) for s in SETS] + [("glider", "bone_glider", [T("glider.1"), R("bone_glider")]), ("smoke", "smoke_bomb", [T("smoke.1"), R("smoke_bomb")])])
    guide["loot"][1].append(("museum", "display_case", [T("museum.1"), R("display_case", "skeleton_stand")]))
    names = [c for c, _, _ in content.GUIDE]
    content.GUIDE.insert(names.index("animals"), DEPTHS)
    content.GUIDE.insert(names.index("bosses") + 1, COMPANIONS)
    import tides
    tides.add()
    import lineage
    lineage.add()
    import seasons
    seasons.add()
    import glacier
    glacier.add()
    import expedition
    expedition.add()
    import eras
    import sky
    eras.add()
    sky.add()
    import deep
    deep.add()
