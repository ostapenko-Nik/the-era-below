![The Era Below](docs/banner.jpg)

# The Era Below

[English](README.md) | **Русский**

Там, где ледника быть не должно, стоит ледник. Под ним джунгли, и в этих джунглях живут динозавры.

Мод для Fabric. Добавляет в обычный мир огромную каверну около 1300 блоков в поперечнике, освещённую сквозь ледяной свод, и тёмное море под ней. Там живут больше двадцати видов зверей и четыре босса.

| | |
| --- | --- |
| ![Джунгли](docs/screenshots/jungle.jpg) | ![Вулкан](docs/screenshots/volcano.jpg) |
| ![Разлом](docs/screenshots/chasm.jpg) | ![Пеплозуб](docs/screenshots/ashfang.jpg) |
| ![Раскрытые пасти](docs/screenshots/mouths.jpg) | ![Карта](docs/screenshots/map.jpg) |

## Установка

1. Поставьте [Fabric Loader](https://fabricmc.net/use/) 0.16.0 или новее для Minecraft 1.21.1.
2. Положите в папку `mods` [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) и сам мод. Мод есть на [CurseForge](https://www.curseforge.com/minecraft/mc-mods/the-era-below) и в [Releases](../../releases).
3. Для сетевой игры мод нужен и на сервере, и у каждого игрока.

В начале игры вы получите полевой дневник, он объясняет остальное. Ближайшую каверну покажет карта из пустой карты и кости или команда `/locate biome lost_world`.

В уже созданном мире каверна появится только в новых, ещё не открытых чанках.

## Сборка

Нужен JDK 21.

```
./gradlew build
```

Готовый файл появится в `build/libs`. В Windows можно запустить `START.bat`: он найдёт или скачает JDK и откроет игру с модом.

## Лицензия

[MIT](LICENSE). Мод можно добавлять в сборки и показывать в видео без спроса. Происхождение каждой части описано в [CREDITS.md](CREDITS.md), изменения по версиям в [CHANGELOG.md](CHANGELOG.md).

Это не официальный продукт Minecraft. Он не одобрен Mojang или Microsoft и не связан с ними.
