# Credits and provenance

Everything in the mod is covered by the [MIT licence](LICENSE). This page says where each part comes from.

| Part | Origin |
| --- | --- |
| Code (`src/`) | Written for this mod. |
| Models, animal skins, glow maps | Computed by [`tools/dinosaurs.py`](tools/dinosaurs.py). |
| Block, item, armour and map textures | Computed by [`tools/generate_assets.py`](tools/generate_assets.py), [`content.py`](tools/content.py), [`depths.py`](tools/depths.py) and [`tides.py`](tools/tides.py). |
| Sounds and music | Synthesised by [`tools/sounds.py`](tools/sounds.py). Nothing is recorded or sampled. |
| Icon | Supplied by the author of the mod. `tools/icon.py` draws the older one. |
| Screenshots | Taken in the game by the robot in `src/shots`. Some use the Complementary Reimagined shader pack, which is not part of this repository. |

No textures, models or sounds of Minecraft or of other mods are included. A few block models point to vanilla textures by name; the game supplies them from the player's own copy.

## Used, not included

- [Fabric Loader and Fabric API](https://fabricmc.net/), Apache License 2.0: needed to run the mod, downloaded separately.
- [Gradle Wrapper](https://gradle.org/), Apache License 2.0: `gradlew`, `gradlew.bat` and `gradle/wrapper/gradle-wrapper.jar` are its files.
- The rivers follow the [Priority-Flood](https://arxiv.org/abs/1511.04463) method of Barnes, Lehman and Mulla. The code is our own.

## Trademarks

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
