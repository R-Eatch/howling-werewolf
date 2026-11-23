# Howling Werewolf · NeoForge 1.21.1

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 1.21.1**, branch `1.21.1-neoforge`.

| | |
|---|---|
| Mod version | **1.5.2** |
| Minecraft Java Edition | 1.21.1 |
| NeoForge | 21.1.248 or a later 21.1.x release |
| Java | 21 |

Build with `./gradlew build`. The JAR is `build/libs/howlingwerewolf-1.5.2-neoforge.jar`. Install the same version on the server and on every client.

v1.5.2 adds Scent Tracking, glowing eyes, configurable meat rules, and bed-seeking companions. The server checks target visibility, and beds recover when their sleepers disappear. Feral and tribe werewolves and werewolf brothers use original voices. Werewolf merchants stay quiet while quoting or completing a trade.

v1.5.1 adds **Scent Tracking** (`X` / `Shift+X`, 1 Skill Point, Sense All disposition colors & Track Target species sniffing with client-only glowing outlines and scent particles), configurable werewolf meat compatibility (`additionalWerewolfMeatEntries` with `*meat*` wildcard support alongside `#howlingwerewolf:werewolf_meat`), emissive **Glowing Eyes** in the Skins screen (default on, NPC toggle via `npcGlowingEyes`, editable via `*_eye.png` resource-pack overlays), nighttime/thunderstorm bed sleeping with bilingual dialogue for resting companions, and restores the 30% Silver-Oath Crossbow spawn chance for Hunter spawn eggs and natural Hunter spawns.

The tutorial, companion guide, and existing dialogue use revised English and Chinese text. Tribe chiefs and Moonwardens each gain three additional ambient conversations.

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
