# Contributing

Bug reports and pull requests are welcome.

## Reporting a bug

Open an [issue](../../issues/new/choose) with the mod version, the list of other mods and `logs/latest.log` (or the crash report). For world generation bugs add the world seed and coordinates.

## Building

You need JDK 21.

```
./gradlew build              # the jar for Fabric appears in build/libs
./gradlew -p neoforge build  # the one for NeoForge in neoforge/build/libs
forge/gradlew -p forge build # the one for Forge in forge/build/libs, also wants JDK 8 and 25
./gradlew runClient          # starts the game with the mod
```

## Generated files

Models, textures and sounds are written by the scripts in `tools/`. Edit the script and run it from the project root; do not edit what it writes.

```
pip install -r tools/requirements.txt
python tools/dinosaurs.py                      # animals: models, skins, hit boxes, seats
python tools/portrait.py out.png 0.7 head      # draws every head with an open mouth, without the game
```

`tools/sounds.py` also needs `ffmpeg` on the path.

## Style

- Tabs in Java, four spaces in Python, LF line endings.
- Only contribute what you made yourself or may release under the MIT licence. No assets from films, games or other mods.
