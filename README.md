![The Era Below](docs/banner.jpg)

# The Era Below

[![build](https://github.com/ostapenko-Nik/the-era-below/actions/workflows/build.yml/badge.svg)](https://github.com/ostapenko-Nik/the-era-below/actions/workflows/build.yml)
[![licence: MIT](https://img.shields.io/badge/licence-MIT-green)](LICENSE)
[![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-blue)](https://www.curseforge.com/minecraft/mc-mods/the-era-below)
[![Fabric, NeoForge and Forge](https://img.shields.io/badge/loader-Fabric%20%7C%20NeoForge%20%7C%20Forge-dbd0b4)](#install)

**English** | [Русский](README_RU.md)

There is a glacier where there should not be one. Under it is a jungle, and the jungle is full of dinosaurs.

A mod for Fabric, NeoForge and Forge that adds one enormous cavern biome to the Overworld, about 1,300 blocks across and lit through a roof of ice, and a dark sea and a flooded world below it. Nearly forty species live there, along with seven bosses.

| | |
| --- | --- |
| ![The jungle](docs/screenshots/jungle.jpg) | ![The volcano](docs/screenshots/volcano.jpg) |
| ![The chasm](docs/screenshots/chasm.jpg) | ![Ashfang](docs/screenshots/ashfang.jpg) |
| ![Open mouths](docs/screenshots/mouths.jpg) | ![The map](docs/screenshots/map.jpg) |

The full tour is in the [description](docs/DESCRIPTION_EN.md).

## Install

The mod is for Minecraft 1.21.1. Get it from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/the-era-below) or from [Releases](../../releases) and put it into the `mods` folder. There is one file for each loader:

| Loader | File | Also needed |
| --- | --- | --- |
| [Fabric](https://fabricmc.net/use/) 0.16.0 or newer | `the-era-below-<version>.jar` | [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| [NeoForge](https://neoforged.net/) 21.1 | `the-era-below-neoforge-<version>.jar` | nothing |
| [Forge](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.21.1.html) 52.1 | `the-era-below-forge-<version>.jar` | nothing |

In multiplayer, install it on the server and on every client.

### On a server

1. Set up a Fabric, NeoForge or Forge server for Minecraft 1.21.1 and start it once.
2. Put the jar of this mod into its `mods` folder, on Fabric together with Fabric API. The mod has no settings to fill in.
3. Give it at least 4 GB of memory (`-Xmx4G`): the cavern is large, and players spread out.
4. Everybody who joins needs the same loader and the same version of the mod.

Tame beasts, race records, errands and riddles are kept for each player; the polar station, the fate of the glacier and the bosses belong to everybody. `/the_era_below` and `/locate biome` for the sea need operator rights.

You start with a Field Journal that explains the rest. To find the nearest cavern, craft a map from an empty map and a bone, or use `/locate biome lost_world`.

In an existing world the cavern only appears in chunks that have not been generated yet.

## Build

You need JDK 21.

```
./gradlew build
./gradlew -p neoforge build
forge/gradlew -p forge build
```

The first makes the jar for Fabric in `build/libs`, the second the one for NeoForge in `neoforge/build/libs`, the third the one for Forge in `forge/build/libs`. The build for Forge has a Gradle of its own and also wants JDK 8 and 25. On Windows, `START.bat` finds or downloads a JDK and starts the game with the mod.

## How it is made

| Path | What is there |
| --- | --- |
| `src/main` | World generation, animals, items, server side |
| `src/client` | Rendering, haze and light, screens |
| `platform` packages | All that the mod asks of its loader. Nothing else in `src` knows about Fabric |
| `neoforge` | The same two classes for NeoForge, and its build. The rest comes from `src` |
| `forge` | The same for Forge |
| `src/shots` | A robot that plays through scenes, takes screenshots and measures things. Not part of the jar |
| `tools` | Python scripts that compute every model, texture and sound |

Rivers run downhill to the chasm because the whole cavern is laid out first with a drainage search, then built chunk by chunk. See `Cavern.java` and `Hydrology.java`.

[CONTRIBUTING.md](CONTRIBUTING.md) tells how to report a bug and how to change a model. Changes are listed in [CHANGELOG.md](CHANGELOG.md).

## Licence

[MIT](LICENSE). You may use the mod in modpacks and videos without asking. Where every part comes from is listed in [CREDITS.md](CREDITS.md).

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
