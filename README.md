# Skyblock Odyssey - Minecraft 26.3 (Fabric)

A complete Skyblock experience: void world with floating islands, a respawning **Mystery Chest** with an animated 3D padlock,
one-time **Treasure Chests** that stay open forever, a void Nether, a Skyblock-style End and a compact playtime HUD.

> The code is built by the GitHub Action in `.github/workflows/build.yml`. It has not been tested by the author in-game.

## Requirements
| | |
|---|---|
| Minecraft | **26.3** |
| Loader | **Fabric Loader 0.19.5+** |
| Fabric API | 0.165.0+26.3 (or newer for 26.3) |
| Java | **25** |

## Installation
1. Install Fabric Loader for 26.3.
2. Put `skyblock-odyssey-<version>.jar` and the **Fabric API** into `.minecraft/mods`.
3. Create a new singleplayer world with the default world type. Existing worlds are not modified.

## Building
* **GitHub:** push the project, open *Actions* -> *Build Skyblock Odyssey* and download the JAR from *Artifacts*.
* **Local:** JDK 25 + Gradle 9.6, then `gradle build` -> `build/libs/`.
* Regenerate assets (optional): `python3 tools/generate_assets.py` (needs Pillow).

## Gameplay
* **World:** void Overworld, Nether and End. The start island (shape, tree and chest position depend on the seed) is at 0/64/0.
  Other islands (forest, mining, desert, snow, jungle, nether, rare, mushroom, badlands) are generated from the seed when you get close.
* **Timer:** `/start` starts the timer **and** the first Mystery Chest countdown. `/pause` pauses the timer. `/skyhud on|off` toggles the HUD.
* **Mystery Chest:** unlocks after 2 minutes (change with `/chest <minutes>`, `/chest` shows the status). Every slot has a 1/4 chance
  to contain any item. Slots are revealed one by one. After you take all items, a new countdown starts.
* **XP bar = chest timer:** the experience bar fills while the chest is locked; a full bar means the chest is ready.
* **Treasure Chests:** on many islands, openable once per world, loot depends on island type and rarity, then permanently open (45 degree lid).
* **Nether:** void only. After arriving, two obsidian blocks are placed in front of and behind the portal so you can step out.
* **End:** void with a small central island (dragon + 4 pillars with crystals), stepping-stone islands from the arrival platform and two treasure islands.
* **Client:** on the first launch the render distance is set to 24 and the simulation distance to 6 once (delete `config/skyodyssey_client_applied.txt` to apply again).

## Config (`config/skyodyssey.properties`)
* `display_animations` - smooth chest animation with display entities (falls back to block states).
* `display_model_flip` - set to `false` if lids/locks look turned around during animations.
* `default_chest_minutes` - default Mystery Chest cooldown for new worlds.

World data is stored in `skyodyssey_data.properties` inside the world folder.
