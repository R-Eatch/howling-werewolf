# Howling Werewolf · Forge 1.20.1

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 1.20.1**, branch `1.20.1-forge`.

| | |
|---|---|
| Mod version | **1.6.0** |
| Minecraft Java Edition | 1.20.1 |
| Forge | 47.4.16 or later |
| Java | 17 |

Build with `./gradlew build`. The JAR is `build/libs/howlingwerewolf-1.6.0-forge.jar`. Install the same version on the server and on every client (network protocol 29).

## v1.6.0

- Faction leaders and the summoned Werewolf Brother sell explorer maps. Six new advancements guide players through active skills, settlements, Silverhide armor and faction trading.
- Enhanced skill and ritual effects are enabled by default. Choose `classic` in the client configuration for the classic particles, or disable `skillScreenEffects` to turn off screen effects. The Feral Leap reticle remains available in both styles.
- Servers can tune `gameplay.werewolfClawDamageMultiplier`. With Curios 5.x installed, an Alpha Werewolf Badge in a Charm slot grants its passive experience and revival effects. A badge in the hotbar takes priority.
- Hunters use an external-texture Blockbench model. Resource packs can override `hunter.bbmodel`, `hunter_watcher.bbmodel` and `hunter_captain.bbmodel`. Reload the pack with F3+T.

See the [configuration guide](docs/CONFIG.md), [progression guide](docs/PROGRESSION.md) and [companion guide](docs/COMPANIONS.md).

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
