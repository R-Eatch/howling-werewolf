# Howling Werewolf · NeoForge 1.21.1

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 1.21.1**, branch `1.21.1-neoforge`.

| | |
|---|---|
| Mod version | **1.8.6** |
| Minecraft Java Edition | 1.21.1 |
| NeoForge | 21.1.248 or a later 21.1.x release |
| Java | 21 |

Build with `./gradlew build`. The JAR is `build/libs/howlingwerewolf-1.8.6-neoforge.jar`. Install the same version on the server and on every client (network protocol 48). Offline builds require the cached JEI compile API `mezz.jei:jei-1.21.1-common-api:19.22.0.315`.

## v1.8.6 · Hunter's Oath & Transformation Animation Update

1. **Brand-new Hunter path**: Ordinary humans who drink a Wolfsbane Potion swear the **Silver-Oath Hunter** path (with permanent bite immunity), featuring Tiers 0–3 plus Tier 4 Sovereign Eclipse weapons, 20-roll Tempering Anvil forging/rerolling/repairs, three upgradeable tactical skills (Hawkeye, Silver Snare, Moon Judgment), anvil-anchored Tier I–III Hunting Contracts and the Hunter Alpha Trial, Village Wolf Sieges with three-rank permanent reputation discounts, and two-way potion conversion with the werewolf bloodline.
2. **Cinematic werewolf transformations**: **Cinematic** shifts smoothly reshape between real form skeletons with dedicated camera choreography, first-person fur and claw transitions, an optional **Keep view** mode, a half-speed preview under **Werewolf Progression → Skins & Animations → Motion & Effects**, and built-in **Moonlit** transformation sounds.
3. **New skill and unified Skill Wheel**: Added **Seismic Howl** (3 skill points, default `Y`, with distinct range and knockback across Quadruped, Werewolf, and Beast forms) and a faction-aware **Skill Wheel** (`Left Alt`, supporting `hold` / `toggle` without interrupting movement) switching between the Werewolf Lunar Wheel and Hunter Silver Astrolabe.
4. **Nine Classic coats**: Added Chestnut, Pale, Spotted, Stripped, and Woods across all three forms for Classic, matching Modern's nine built-in coats across model switches, wild werewolves, Alpha packs, tribes, and merchants.
5. **Fixes and balance adjustments**: Scaled werewolf kill XP by 0.7× (effectively ~0.35× the target's max HP—about 3.5 XP for a 10 HP mob and 7 XP for a 20 HP Zombie); unified admin commands under `/howlingwerewolf` (`/hw`); updated network protocol to `48`; tuned silver multipliers, Hunter forging costs, and endgame weapons; expanded summoned Werewolf Merchant trades to 12 slots with faction-aware dialogue; added configurable Alpha Badge passive XP; and resolved cross-platform rendering/persistence bugs plus 21 in-game localization fixes.

## v1.7.0

- Added Enhanced third-person combat and active-ability animations (`effects.combatAnimationStyle = "enhanced"` by default; `"classic"` restores original poses). Unarmed swings match the vanilla first-person swing pace and alternate right claw first, then left claw, with form-specific motions, synchronized claw-slash trails, and distinct third-person poses for active abilities while keeping first-person hands unchanged.
- Added `/werewolf nocooldown [target] [state]` (permission level 2) to toggle zero active-ability cooldowns for testing and debugging.
- Simplified Full Moon's Might config to fixed default bonuses while keeping its enable and sleep-prevention switches, added subtle altar discovery cues for Alphas, and updated `CREDITS.txt`.

## v1.6.9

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

## v1.6.5

- Fixed a startup conflict with GeckoLib 4 on NeoForge 1.21.1. Move resource-pack animation overrides to `assets/howlingwerewolf/werewolf_animations/dynamic/` and reload with **F3+T**.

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

- Player form changes share one server-side flow. Abilities, combat and survival rules now have separate modules. Spell damage ordering and network protocol 29 are preserved.
- Resource packs can replace Hunter, Silver-Oath Watcher and Hunter Captain models and reload them with **F3+T**. [Hunter model guide](docs/CUSTOM_SKINS.md#hunter-models)
- The Alpha Werewolf now plays the standard entity hurt sound when hit.

## v1.5.7

- Enhanced effects now use blood moons, crescents, claw gouges and thicker ground mist. Empty-hand melee adds brief alternating slashes shaped by your form, Long Claws, Fire Claws, Moonblood Surge and critical hits. Feral Leap kicks up block fragments and rolling dust. Scent Tracking adds fading pawprints and full-moon glints. Alpha revival and its revived ward now burn with pale moonfire, Alpha pack summons gain arrival beams, and the **Howling Werewolf** advancement uses the Alpha Werewolf Badge icon.
- Set `effects.visualStyle` to `"classic"` for the original particles, two-layer scent wave and redstone trial boundary. In the default `"enhanced"` style, `skillScreenEffects` controls screen cues and camera feedback independently. [Configuration guide](docs/CONFIG.md#skill-effects-effects)
- The server can tune empty-hand claw damage and damaging Feral Leap landings with `werewolfClawDamageMultiplier`. Long Claws and Bloody Bite inherit that multiplier once. Moonrend damage is calculated separately. [Combat and progression](docs/PROGRESSION.md)

## v1.5.6

- Werewolf resistance, fire and silver vulnerability, Silver-Oath Crossbow damage and Silverhide mitigation resolve after spell damage rewrites. Full immunity and rank-two fall protection cancel damage at entry.
- Moonblood Surge gains a blood-moon sigil, an energy column and a heartbeat vignette. Bloody Bite adds spectral jaws and crossing slashes. Wolf Spirits and Feral Leap gain summon, trail and impact effects. Each transformation has its own animation and eased camera eye height.
- Both Moon Oath rituals gain convergence and arrival effects. The Alpha Trial’s 18-block ward changes color by phase, shows runes up close, and ripples on contact. [Companion guide](docs/COMPANIONS.md) · [Client effect settings](docs/CONFIG.md#skill-effects-effects)

## v1.5.5

- Moonblood Surge sends out a blood-moon shockwave, links nearby recruited companions and tints their glowing eyes during the surge. Falling gray ash marks the crash. Bloody Bite adds spectral fangs, directional blood mist and a wound that drips while the bite's debuffs last. [Companion guide](docs/COMPANIONS.md)
- Scent Tracking adds a terrain-hugging wave with full-moon glints and rain mist. The wave reveals targets with colored ripples. Marked Quarry adds a cyan trail and a subtle edge cue toward the nearest quarry.
- World visuals and screen effects have separate client switches, both enabled by default. [Configuration guide](docs/CONFIG.md)
- The first-companion advancement is now called **Werewolves**. Successfully casting Moonblood Surge while transformed earns **Howling Werewolf**. The Chinese JEI Moon Oath entries also wrap more cleanly.

## v1.5.4

- Tribe chiefs sell Hunter Watchtower Explorer Maps, Silver-Oath Moonwardens sell Werewolf Tribe Explorer Maps, and summoned Werewolf Merchants can sell both. Pay 14 Emeralds and a Compass for a map in the Overworld when the destination can be located. [Merchant trades](docs/COMPANION-TABLES.md#merchant-trades)
- Five advancements cover a first active skill, discovering each faction's structure, wearing a complete Silverhide set, and trading with either settlement leader. The Silver-Oath Crossbow now unlocks in the recipe book.
- Moonblood Surge plays one loud howl from eye height with a 64-block broadcast range. Its heartbeat still plays.
- With Curios installed, a Charm slot grants the Alpha Werewolf Badge's hotbar effects. It gives 5 werewolf XP per minute by default and protects against fatal damage while transformed. Revival consumes the badge from its slot according to `preserveAlphaBadgeOnRevival`.
- With JEI installed, look up the uses of either Moon Oath altar for both rituals. The two potion brews and the Alpha Werewolf Badge's crafting layout also appear in their respective categories.

## Earlier updates

v1.5.3 upgrades Scent Tracking (2 Skill Points, outward terrain-hugging scent wave with sudden reveal bursts, Wild Winds 32 / Marked Quarry 64 blocks, +25% in Quadruped Wolf form, full-moon boost and rain dampening, 12s duration / 40s cooldown), refines Feral Leap (multi-arc trajectory solving, high-visibility 3D reticle and parabolic arc preview, windup input lock), boosts Moonblood Surge howl volume, and keeps glowing eyes, configurable meat rules, bed-seeking companions, vanilla wolf sounds, and quiet werewolf merchant quotes.

v1.5.1 adds **Scent Tracking** (`X` / `Shift+X`, 1 Skill Point, Sense All disposition colors & Track Target species sniffing with client-only glowing outlines and scent particles), configurable werewolf meat compatibility (`additionalWerewolfMeatEntries` with `*meat*` wildcard support alongside `#howlingwerewolf:werewolf_meat`), emissive **Glowing Eyes** in the Skins & Animations screen (default on, NPC toggle via `npcGlowingEyes`, editable via `*_eye.png` resource-pack overlays), nighttime/thunderstorm bed sleeping with bilingual dialogue for resting companions, and restores the 30% Silver-Oath Crossbow spawn chance for Hunter spawn eggs and natural Hunter spawns.

The tutorial, companion guide, and existing dialogue use revised English and Chinese text. Tribe chiefs and Moonwardens each gain three additional ambient conversations.

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
