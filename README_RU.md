![The Era Below](docs/banner.jpg)

# The Era Below

[English](README.md) | **Русский**

Там, где ледника быть не должно, стоит ледник. Под ним джунгли, и в этих джунглях живут динозавры.

Мод для Fabric, NeoForge и Forge. Добавляет в обычный мир огромную каверну около 1300 блоков в поперечнике, освещённую сквозь ледяной свод, и тёмное море под ней. Там живут больше двадцати видов зверей и четыре босса.

| | |
| --- | --- |
| ![Джунгли](docs/screenshots/jungle.jpg) | ![Вулкан](docs/screenshots/volcano.jpg) |
| ![Разлом](docs/screenshots/chasm.jpg) | ![Пеплозуб](docs/screenshots/ashfang.jpg) |
| ![Раскрытые пасти](docs/screenshots/mouths.jpg) | ![Карта](docs/screenshots/map.jpg) |

## Установка

Мод сделан для Minecraft 1.21.1. Скачайте его с [CurseForge](https://www.curseforge.com/minecraft/mc-mods/the-era-below) или из [Releases](../../releases) и положите в папку `mods`. Для каждого загрузчика свой файл:

| Загрузчик | Файл | Что ещё нужно |
| --- | --- | --- |
| [Fabric](https://fabricmc.net/use/) 0.16.0 или новее | `the-era-below-<версия>.jar` | [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| [NeoForge](https://neoforged.net/) 21.1 | `the-era-below-neoforge-<версия>.jar` | ничего |
| [Forge](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.21.1.html) 52.1 | `the-era-below-forge-<версия>.jar` | ничего |

Для сетевой игры мод нужен и на сервере, и у каждого игрока.

В начале игры вы получите полевой дневник, он объясняет остальное. Ближайшую каверну покажет карта из пустой карты и кости или команда `/locate biome lost_world`.

В уже созданном мире каверна появится только в новых, ещё не открытых чанках.

## Сборка

Нужен JDK 21.

```
./gradlew build
./gradlew -p neoforge build
forge/gradlew -p forge build
```

Файл для Fabric появится в `build/libs`, для NeoForge в `neoforge/build/libs`, для Forge в `forge/build/libs`. Сборке под Forge нужны ещё JDK 8 и 25. В Windows можно запустить `START.bat`: он найдёт или скачает JDK и откроет игру с модом.

## Лицензия

[MIT](LICENSE). Мод можно добавлять в сборки и показывать в видео без спроса. Происхождение каждой части описано в [CREDITS.md](CREDITS.md), изменения по версиям в [CHANGELOG.md](CHANGELOG.md).

Это не официальный продукт Minecraft. Он не одобрен Mojang или Microsoft и не связан с ними.
