# Howling Werewolf · Forge 1.20.1

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 1.20.1**, branch `1.20.1-forge`.

| | |
|---|---|
| Mod version | **1.8.6** |
| Minecraft Java Edition | 1.20.1 |
| Forge | 47.4.16 or a later 47.x release |
| Java | 17 |

Build with `./gradlew build`. The JAR is `build/libs/howlingwerewolf-1.8.6-forge.jar`. Install the same version on the server and on every client (network protocol 48).

## v1.8.6 · Hunter's Oath & Transformation Animation Update

1. **Brand-new Hunter path**: Ordinary humans who drink a Wolfsbane Potion swear the **Silver-Oath Hunter** path (with permanent bite immunity), featuring Tiers 0–3 plus Tier 4 Sovereign Eclipse weapons, 20-roll Tempering Anvil forging/rerolling/repairs, three upgradeable tactical skills (Hawkeye, Silver Snare, Moon Judgment), anvil-anchored Tier I–III Hunting Contracts and the Hunter Alpha Trial, Village Wolf Sieges with three-rank permanent reputation discounts, and two-way potion conversion with the werewolf bloodline.
2. **Cinematic werewolf transformations**: **Cinematic** shifts smoothly reshape between real form skeletons with dedicated camera choreography, first-person fur and claw transitions, an optional **Keep view** mode, a half-speed preview under **Werewolf Progression → Skins & Animations → Motion & Effects**, and built-in **Moonlit** transformation sounds.
3. **New skill and unified Skill Wheel**: Added **Seismic Howl** (3 skill points, default `Y`, with distinct range and knockback across Quadruped, Werewolf, and Beast forms) and a faction-aware **Skill Wheel** (`Left Alt`, supporting `hold` / `toggle` without interrupting movement) switching between the Werewolf Lunar Wheel and Hunter Silver Astrolabe.
4. **Nine Classic coats**: Added Chestnut, Pale, Spotted, Stripped, and Woods across all three forms for Classic, matching Modern's nine built-in coats across model switches, wild werewolves, Alpha packs, tribes, and merchants.
5. **Fixes and balance adjustments**: Scaled werewolf kill XP by 0.7× (effectively ~0.35× the target's max HP—about 3.5 XP for a 10 HP mob and 7 XP for a 20 HP Zombie); unified admin commands under `/howlingwerewolf` (`/hw`); updated network protocol to `48`; tuned silver multipliers, Hunter forging costs, and endgame weapons; expanded summoned Werewolf Merchant trades to 12 slots with faction-aware dialogue; added configurable Alpha Badge passive XP; and resolved cross-platform rendering/persistence bugs plus 21 in-game localization fixes.

## v1.7.0.1 · Forge rendering hotfix

Fixed black rectangles behind transformation effects, Feral Pounce landing markers and Scent Tracking paw prints when Enhanced effects are enabled. Gameplay, saves, configuration and network protocol 37 are unchanged.

## v1.7.0

- Werewolves can start Moonfall even in human form, before defeating the Alpha. Protection after going Feral now starts when the episode ends, including while offline.
- Added Enhanced third-person combat and active-ability animations (`effects.combatAnimationStyle = "enhanced"` by default; `"classic"` restores original poses). Unarmed swings match the vanilla first-person swing pace and alternate right claw first, then left claw, with form-specific motions, synchronized claw-slash trails, and distinct third-person poses for active abilities while keeping first-person hands unchanged.
- Added `/werewolf nocooldown [target] [state]` (permission level 2) to toggle zero active-ability cooldowns for testing and debugging.
- Simplified Full Moon's Might config to fixed default bonuses while keeping its enable and sleep-prevention switches, added subtle altar discovery cues for Alphas, and updated `CREDITS.txt`.
- Overhauled Enhanced visuals with core shaders and decoupled VFX modules: combat skills, terrain-hugging Scent Tracking, Minecraft-flavored particle transformations, dust-driven Feral Pounce landings, original non-Moonfall trial centerpieces, and a grand celebratory Victory finale.
- Redesigned the Instinct HUD badge with a modern curved claw emblem, radial progress/countdown gauge, and rounded timer pill.
- Fixed both knees coming apart during the Modern Beast gallop.
- Alphas can find a star-marked line in the Beast chapter.

## v1.6.8

- Classic and Modern models share a dedicated layer for held items, mouth carry and handoffs during transformations. Servers can disable Beast Form with `forms.enableBeastForm` (on by default). One optional trial music pack works across supported versions.

- Use `/werewolf status` to check Instinct. At full Instinct, bipedal werewolves and Quadruped Wolves go Feral for 15 seconds. You run wild until you spot prey or a foe within 24 blocks, then lock on and close in to strike. Each kill restores 1 food point and 2 health points. **A full hotbar drops the entire stack in slot 2.** Beast Form grants Primal Fury and leaves you in control.
- A brief message appears when Full Moon's Might takes effect. Press **K** to read about the bonus in the transformation chapter and about Feral in Werewolf Traits. See the [configuration guide](docs/CONFIG.md#instinct-and-the-full-moon).
- Fixed the Modern Beast’s hip attachment while running and the arm transition from human to werewolf.
- Install and enable the optional Howling Werewolf Trial Music resource pack separately. Vanilla music continues when a track is unavailable.
- The Alpha Trial crossfades between four tracks for ritual activation, the hunter wave, the initial Alpha fight and the revived Alpha fight. Each Realm Trial (Overworld, Nether and End) loops a single track from ignition through all three waves. Trial music replaces vanilla background music while it plays.
- Set `audio.playTrialMusic` to `false` in `config/howlingwerewolf-client.toml` to turn off trial music. The default is `true`.
- Resource packs can replace individual tracks under `assets/howlingwerewolf/sounds/music/trial/` or override their `sounds.json` entries. Press **F3+T** to reload during play. [Trial music configuration](docs/CONFIG.md#trial-music-audio)

JEI integration is optional at runtime. Offline builds can pass a local Forge 1.20.1 JEI JAR via `-PwerewolfJeiApi=/path/to/jei.jar` instead of resolving the compile API.

## v1.6.5

- Fixed a startup conflict with GeckoLib 4 on Forge 1.20.1. Move resource-pack animation overrides to `assets/howlingwerewolf/werewolf_animations/dynamic/` and reload with **F3+T**.
- Third-person transformations have dedicated animations for all 12 directions between Human, Werewolf, Beast, and Wolf. Entering Modern Beast or Wolf from a wolf form performs a clean pose handoff followed by the authored rotation flourish, and exiting Modern Player Overlay plays the overlay clip in reverse.
- Camera eye-height easing, world transformation visuals, armor/held-item handoffs, and first-person quadruped rises now stay synchronized with the transition timing. Procedural form switches take 1.35 s–2.10 s, and Beast transitions take about 2.79 s–2.89 s.
- Fixed arm shoulder alignment, biped-to-quadruped waist grounding, Player Overlay claw pivots during morphs, and streamlined the in-game growth guide text.

## v1.6.4

- Transformation duration now varies by target form. Compared with v1.6.3, most forms take 1.5× as long, Beast takes 2.25×, and the quadruped Wolf takes 1.125×.
- During third-person transformations, the starting model stays visible as the new form appears. Body parts hand off individually in the dynamic animation.

## v1.6.3

- The three realm trials unlock at levels 5, 10, and 15. A sky orb summons 4–7 foes per wave at 10, 30, and 60 seconds, with the Timbergray Stalker, Blazefang Ravager, or Silver-Oath Moonwarden Captain in the third wave. Nether and End foes have increased health, and Hunters can reinforce End waves. Companions can join. First clears award +1/+1, +2/+1, and +3/+2 Skill Points and Talent Points; cleared realm trials can be replayed with no extra point rewards.
- The K progression screen shows your title, and its interactive guide shows the trial order and altar offerings. Enhanced visuals give the Alpha Trial its own larger sky orb. The Alpha Trial requires level 15 and all three realm clears. Players with a previous Alpha victory keep the Alpha title and can replay the Alpha Trial at level 15.
- Open **Werewolf Progression → Skins & Animations → Motion & Effects** to choose Cinematic, Dynamic or Classic. Preview all 12 directions, pause, replay, rotate the model or scrub the timeline. Saving local settings leaves your pending skin selection alone.
- New configurations use Cinematic and automatic third person. Press the perspective key (default F5) to leave early or choose Keep view to disable automatic switching. Existing preferences are preserved.
- Each realm trial has an advancement. The Last Alpha requires defeating Alpha and reaching werewolf level 20.

## v1.6.0

- Faction leaders and the summoned Werewolf Brother sell explorer maps. Six new advancements guide players through active skills, settlements, Silverhide armor and faction trading.
- Enhanced skill and ritual effects are enabled by default. Choose `classic` in the client configuration for the classic particles, or disable `skillScreenEffects` to turn off screen effects. The Feral Leap reticle remains available in both styles.
- Servers can tune `gameplay.werewolfClawDamageMultiplier`. With Curios 5.x installed, an Alpha Werewolf Badge in a Charm slot grants its passive experience and revival effects. A badge in the hotbar takes priority.
- Hunters use an external-texture Blockbench model. Resource packs can override `hunter.bbmodel`, `hunter_watcher.bbmodel` and `hunter_captain.bbmodel`. Reload the pack with F3+T.

See the [configuration guide](docs/CONFIG.md), [progression guide](docs/PROGRESSION.md) and [companion guide](docs/COMPANIONS.md).

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
