# Howling Werewolf · NeoForge 26.1.2

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 26.1.2**, branch `26.1.2-neoforge`.

| | |
|---|---|
| Mod version | **1.6.3** |
| Minecraft Java Edition | 26.1.2 |
| NeoForge | 26.1.2.122 or a later 26.1.2.x release |
| Java | 25 |

Build with `./gradlew build`; the JAR is `build/libs/howlingwerewolf-1.6.3-neoforge-26.1.2.jar`. Install the same version on the server and on every client (network protocol 32).

## v1.6.3

- The three realm trials unlock at levels 5, 10, and 15. A sky orb summons 4–7 foes per wave at 10, 30, and 60 seconds, with the Timbergray Stalker, Blazefang Ravager, or Silver-Oath Moonwarden Captain in the third wave. Nether and End foes have increased health, and Hunters can reinforce End waves. Companions can join. First clears award +1/+1, +2/+1, and +3/+2 Skill Points and Skill-tree Points; cleared realm trials can be replayed with no extra point rewards.
- The K progression screen shows your title, and its interactive guide shows the trial order and altar offerings. Enhanced visuals give the Alpha Trial its own larger sky orb. The Alpha Trial requires level 15 and all three realm clears. Players with a previous Alpha victory keep the Alpha title and can replay the Alpha Trial at level 15.
- All four Modern models use keyframed transformations loaded from `assets/howlingwerewolf/animations/dynamic/`. Resource-pack overrides reload with **F3+T**. Set `effects.transformAnimationStyle` to `"classic"` for third-person elastic scaling and instant first-person arm changes. Dynamic first-person transitions animate the growth and retraction of fur and claws.
- Each realm trial has an advancement. The Last Alpha requires defeating Alpha and reaching werewolf level 20.

## v1.6.0

- Tribe chiefs and Moonwardens sell explorer maps to the opposing faction's settlements. Summoned Werewolf Brothers can sell both maps. New guide advancements and a recipe-book unlock for the Silver-Oath Crossbow track your progress. [Merchant trades](docs/COMPANION-TABLES.md#merchant-trades)
- Enhanced skill effects add crimson heartbeat and frost vignettes, fading scent footprints, an 18-block trial ward and pale moonfire when the Alpha revives. Classic restores the original particles and twin scent rings. [Client settings](docs/CONFIG.md#skill-effects-effects)
- Player form changes share one server-side flow. The server can tune empty-hand claw damage and damaging Feral Leap landings. Werewolf and Silverhide defenses resolve after spell damage rewrites. [Combat and progression](docs/PROGRESSION.md)
- Resource packs can replace Hunter, Silver-Oath Watcher and Hunter Captain models and reload them with **F3+T**. The Alpha Werewolf now plays the standard entity hurt sound. [Hunter model guide](docs/CUSTOM_SKINS.md#hunter-models)

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
