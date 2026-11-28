# Howling Werewolf · Fabric 26.3

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 26.3**, branch `26.3-fabric`.

| | |
|---|---|
| Mod version | **1.6.0** |
| Minecraft Java Edition | 26.3 |
| Fabric Loader | 0.20.1 or later |
| Fabric API | 0.166.2+26.3 or later |
| Java | 25 |

Build with `./gradlew build`. The JAR is `build/libs/howlingwerewolf-1.6.0-fabric-26.3.jar`. Install the same version on the server and on every client.

## v1.6.0

- Adds faction explorer maps, guide advancements and a recipe-book unlock for the Silver-Oath Crossbow. With a compatible Trinkets build installed, the Alpha Werewolf Badge also works in the necklace slot (`chest/necklace`). [Trade tables](docs/COMPANION-TABLES.md#merchant-trades)
- Moonblood Surge, Bloody Bite, Wolf Spirits, Feral Leap, transformations and the rituals have enhanced effects. Select the classic style in `config/howlingwerewolf-client.json`. The server can tune bare-claw damage and damaging leap landings. [Configuration guide](docs/CONFIG.md)
- Player form changes share a server-side entry point. Abilities, combat and survival rules have their own modules. The Alpha plays the generic entity hurt sound.
- Resource packs can replace Hunter, Silver-Oath Watcher and Hunter Captain Blockbench models independently and reload them with **F3+T**. [Hunter model guide](docs/CUSTOM_SKINS.md#hunter-models)

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
