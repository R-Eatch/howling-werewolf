# Howling Werewolf · Forge 1.20.1

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 1.20.1**, branch `1.20.1-forge`.

| | |
|---|---|
| Mod version | **1.6.3** |
| Minecraft Java Edition | 1.20.1 |
| Forge | 47.4.16 or later |
| Java | 17 |

Build with `./gradlew build`. The JAR is `build/libs/howlingwerewolf-1.6.3-forge.jar`. Install the same version on the server and on every client (network protocol 32).

JEI integration is optional at runtime. Offline builds can pass a local Forge 1.20.1 JEI JAR via `-PwerewolfJeiApi=/path/to/jei.jar` instead of resolving the compile API.

## v1.6.3

- The three realm trials unlock at levels 5, 10, and 15. A sky orb summons 4–7 foes per wave at 10, 30, and 60 seconds, with the Timbergray Stalker, Blazefang Ravager, or Silver-Oath Moonwarden Captain in the third wave. Nether and End foes have increased health, and Hunters can reinforce End waves. Companions can join. First clears award +1/+1, +2/+1, and +3/+2 Skill Points and Skill-tree Points; cleared realm trials can be replayed with no extra point rewards.
- The K progression screen shows your title, and its interactive guide shows the trial order and altar offerings. Enhanced visuals give the Alpha Trial its own larger sky orb. The Alpha Trial requires level 15 and all three realm clears. Players with a previous Alpha victory keep the Alpha title and can replay the Alpha Trial at level 15.
- All four Modern models use keyframed transformations loaded from `assets/howlingwerewolf/animations/dynamic/`. Resource-pack overrides reload with **F3+T**. Set `effects.transformAnimationStyle` to `"classic"` for third-person elastic scaling and instant first-person arm changes. Dynamic first-person transitions animate the growth and retraction of fur and claws.
- Each realm trial has an advancement. The Last Alpha requires defeating Alpha and reaching werewolf level 20.

## v1.6.0

- Faction leaders and the summoned Werewolf Brother sell explorer maps. Six new advancements guide players through active skills, settlements, Silverhide armor and faction trading.
- Enhanced skill and ritual effects are enabled by default. Choose `classic` in the client configuration for the classic particles, or disable `skillScreenEffects` to turn off screen effects. The Feral Leap reticle remains available in both styles.
- Servers can tune `gameplay.werewolfClawDamageMultiplier`. With Curios 5.x installed, an Alpha Werewolf Badge in a Charm slot grants its passive experience and revival effects. A badge in the hotbar takes priority.
- Hunters use an external-texture Blockbench model. Resource packs can override `hunter.bbmodel`, `hunter_watcher.bbmodel` and `hunter_captain.bbmodel`. Reload the pack with F3+T.

See the [configuration guide](docs/CONFIG.md), [progression guide](docs/PROGRESSION.md) and [companion guide](docs/COMPANIONS.md).

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
