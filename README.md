# Howling Werewolf · Fabric 26.3

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 26.3**, branch `26.3-fabric`.

| | |
|---|---|
| Mod version | **1.6.5** |
| Minecraft Java Edition | 26.3 |
| Fabric Loader | 0.20.1 or later |
| Fabric API | 0.166.2+26.3 or later |
| Java | 25 |

Build with `./gradlew build`. The JAR is `build/libs/howlingwerewolf-1.6.5-fabric-26.3.jar`. Install the same version on the server and on every client (protocol 32).

## v1.6.5

- Transformation animations now use the same directory on every supported v1.6.5 platform. Move any animation overrides to `assets/howlingwerewolf/werewolf_animations/dynamic/` and reload with **F3+T**.
- Third-person transformations have dedicated animations for all 12 directions between Human, Werewolf, Beast, and Wolf. Entering Modern Beast or Wolf from a wolf form performs a clean pose handoff followed by the authored rotation flourish, and exiting Modern Player Overlay plays the overlay clip in reverse.
- Camera eye-height easing, world transformation visuals, armor/held-item handoffs, and first-person quadruped rises now stay synchronized with the transition timing. Procedural form switches take 1.35 s–2.10 s, and Beast transitions take about 2.79 s–2.89 s.
- Fixed arm shoulder alignment, biped-to-quadruped waist grounding, Player Overlay claw pivots during morphs, and streamlined the in-game growth guide text.

## v1.6.4

- Transformation duration now varies by target form. Compared with v1.6.3, most forms take 1.5× as long, Beast takes 2.25×, and the quadruped Wolf takes 1.125×.
- During third-person transformations, the starting model stays visible as the new form appears. Body parts hand off individually in the dynamic animation.

## v1.6.3

- The three realm trials unlock at levels 5, 10, and 15. Start the rituals at night in the Overworld. A sky orb summons 4–7 foes at 10, 30, and 60 seconds, even if dawn breaks during the fight. The Timbergray Stalker, Blazefang Ravager, or Silver-Oath Moonwarden Captain joins the third wave. Nether and End foes have increased health, and Hunters can reinforce End waves. Companions can join. The trials are replayable, with +1/+1, +2/+1, and +3/+2 Skill Points and Skill-tree Points awarded on the first clears.
- The K progression screen shows your title, and its interactive guide shows the trial order and altar offerings. Enhanced visuals give the Alpha Trial its own larger sky orb. The Alpha Trial requires level 15 and all three realm clears. Players with a previous Alpha victory keep the Alpha title and can replay the Alpha Trial at level 15.
- All four Modern models use keyframed transformations. Resource-pack overrides reload with **F3+T**. Dynamic first-person transitions animate the growth and retraction of fur and claws. For third-person elastic scaling and instant first-person arm changes, set `effects.transformAnimationStyle` to `"classic"` in `config/howlingwerewolf-client.json`.
- Each realm trial has an advancement. The Last Alpha requires defeating Alpha and reaching werewolf level 20.

## v1.6.0

- Adds faction explorer maps, guide advancements and a recipe-book unlock for the Silver-Oath Crossbow. With a compatible Trinkets build installed, the Alpha Werewolf Badge also works in the necklace slot (`chest/necklace`). [Trade tables](docs/COMPANION-TABLES.md#merchant-trades)
- Moonblood Surge, Bloody Bite, Wolf Spirits, Feral Leap, transformations and the rituals have enhanced effects. Select the classic style in `config/howlingwerewolf-client.json`. The server can tune bare-claw damage and damaging leap landings. [Configuration guide](docs/CONFIG.md)
- Player form changes share a server-side entry point. Abilities, combat and survival rules have their own modules. The Alpha plays the generic entity hurt sound.
- Resource packs can replace Hunter, Silver-Oath Watcher and Hunter Captain Blockbench models independently and reload them with **F3+T**. [Hunter model guide](docs/CUSTOM_SKINS.md#hunter-models)

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
