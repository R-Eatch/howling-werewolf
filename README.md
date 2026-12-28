# Howling Werewolf · Forge 1.20.1

[简体中文](README-zh.md)

This is the source of Howling Werewolf for **Minecraft 1.20.1**, branch `1.20.1-forge`.

| | |
|---|---|
| Mod version | **1.8.4** |
| Minecraft Java Edition | 1.20.1 |
| Forge | 47.4.16 or later |
| Java | 17 |

Build with `./gradlew build`. The JAR is `build/libs/howlingwerewolf-1.8.4-forge.jar`. Install the same version on the server and on every client (network protocol 46).

## v1.8.4

- Rebalanced Hunter endgame weapons: lowered Tier 4 Sovereign Eclipse bonus Void damage to `+20%` vs Werewolves / `+10%` vs non-Werewolves (with Alpha Werewolf's 70% damage reduction and 10-tick frequency limit applying to Tier 4 Eclipse Void), tuned Tier 4 Silver Sword attack speed to `1.92`, and scaled Silver-Oath Crossbow damage multipliers to `1.00× / 1.10× / 1.22× / 1.35× / 1.55×` (keeping reload speeds unchanged).
- Anchored Hunting Contract promotion trials (Tier I–III) to the **Silver-Oath Tempering Anvil**: place a Hunting Contract onto a Tempering Anvil at night to ignite a 3-second ward ritual around the anvil; destroying the anvil terminates the trial immediately. Added innate natural damage reduction to Tier II (`20%`) and Tier III (`30%`) Contract Bosses without inflating HP, split the Hunter Alpha Trial pack-summon dialogue so Alpha no longer addresses Hunters as "usurpers", and changed `enableTribeChiefSiegeBan` default to `false` (configVersion `3`) so Hunters can experience all Tribe Chief tier/Alpha dialogues under cold-truce trade unless a server opts into strict siege trade lockout.
- Updated the summoned Werewolf Merchant (`MerchantRole.BROTHER`) to adapt dialogue address and tone across Werewolves (kin, plus dedicated Alpha Werewolf lines regardless of current form), Silver-Oath Hunters (wary truce, plus Grand Silver Inquisitor greeting), and ordinary Humans (traveler), and expanded its trade draw to 12 slots (+ up to 2 explorer maps) covering Wolf Fangs, Silverhide, Lunar Quench Dust, Silver Repair Kits, and wilderness catalysts/rations with non-arbitrageable rates.

## v1.8.3

- Unlock Seismic Howl for 3 skill points in the K menu. While transformed, press Y or use the nine-sector Left Alt wheel to repel nearby players and creatures. Wolf, werewolf and beast forms have distinct voices, ranges and knockback strengths.
- Choose Moonlit (default) or Classic transformation sounds in the client config. Both are built in. Updated the Silver-Oath forge textures and both altar inventory models.
- Enhanced Seismic Howl adds form-specific lunar sigils and expanding sound waves. Enhanced combat animations include a new howl pose.
- Servers can add entity IDs to `alphaFearImmuneEntities` to exempt them from Alpha intimidation. Updated the badge tooltip and name colors for the badge, forge and common supplies.
- Removed the Tier 3 Silverhide full-moon Speed/Strength buff (keeping permanent Weakness & Poison immunity), added a parabolic throw flight delay (`5–15` ticks with luminous orb & comet trail) before Silver Snare deploys on the ground, tightened overly long Hunter guide/skill texts and English UI bounds, lowered permanent reputation trade discounts to `-5% / -10% / -15%` (Villagers) and `-5% / -12% / -20%` (Moonwardens, Emerald-only with `floor` rounding to eliminate barter loops), and added tiered werewolf dialogues for both Moonwardens (human-disguise greetings & high-tier combat callouts) and Tribe Chiefs with 5 variants each for every Alpha-defeated tier.

## v1.8.2

- Rebalanced Silver-Oath Hunter tempering, ascension, repair, and skill-upgrade progression costs (protocol `44`): reduced Silver Ingot consumption (~42% lower full-set total) while raising Wolfsbane usage across Tier 0–2 tempering, Tier 0→2 ascensions, and skill upgrades (~3× total), cut default forge/ascension/skill XP level costs by ~41% (`tier0/1/2EnhanceXpLevels = 1 / 2 / 3`, `ascendToTier1..4XpLevels = 6 / 12 / 18 / 30`, skill upgrades `5 / 10`, `8 / 12`, `12 / 18`), and added automatic `configVersion` migration so untouched legacy defaults upgrade cleanly without overwriting custom edits.

## v1.8.1

- Added a unified faction-aware Skill Wheel HUD overlay (default key `Left Alt`, network protocol `44`, keeping all existing hotkeys plus `K` / `C` menus intact): **8-sector Lunar Eclipse Compass** for Werewolves (live moon phase core, 64-tick lunar ring, clickable Night Vision badge) and **3-sector Silver Astrolabe Triad** for Silver-Oath Hunters (counter-rotating astrolabe layers, inscribed silver triangle, Lv.1–3 skill pips, active/cooldown sweep arcs), preserving `WASD` movement in combat with configurable `hold` / `toggle` modes.
- Unified all admin/debug commands under `/howlingwerewolf` and its short alias `/hw` (`/howlingwerewolf werewolf ...`, `/howlingwerewolf hunter ...`, `/hw werewolf ...`, `/hw hunter ...`), removing the legacy `/werewolf` and `/hunter` top-level roots to prevent collisions with other mods.
- Restored the OP level 2 admin command `/howlingwerewolf hunter leave [target]` (`/hw hunter leave [target]`) with full active trial, village siege, snare, and Moonwarden trade cleanup.

## v1.8.0

- Silver-Oath Hunters can earn ranks through hunting contracts, defend villages, and temper equipment at the Silver-Oath Tempering Anvil. Defeat the anvil Alpha to unlock Tier 4 weapons.
- Before ignition, sneak-use the anvil with an empty hand to retrieve offerings or use it normally with an empty hand to retry. Starting the trial consumes 4 Eclipse Silver Cores and 1 Alpha Werewolf Badge regardless of outcome.
- Each forge action applies to the displayed offer only. Duplicate requests cannot charge for the next offer. Update the client and server together.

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

- The three realm trials unlock at levels 5, 10, and 15. A sky orb summons 4–7 foes per wave at 10, 30, and 60 seconds, with the Timbergray Stalker, Blazefang Ravager, or Silver-Oath Moonwarden Captain in the third wave. Nether and End foes have increased health, and Hunters can reinforce End waves. Companions can join. First clears award +1/+1, +2/+1, and +3/+2 Skill Points and Skill-tree Points; cleared realm trials can be replayed with no extra point rewards.
- The K progression screen shows your title, and its interactive guide shows the trial order and altar offerings. Enhanced visuals give the Alpha Trial its own larger sky orb. The Alpha Trial requires level 15 and all three realm clears. Players with a previous Alpha victory keep the Alpha title and can replay the Alpha Trial at level 15.
- All four Modern models use keyframed transformations. Resource-pack overrides reload with **F3+T**. Set `effects.transformAnimationStyle` to `"classic"` for third-person elastic scaling and instant first-person arm changes. Dynamic first-person transitions animate the growth and retraction of fur and claws.
- Each realm trial has an advancement. The Last Alpha requires defeating Alpha and reaching werewolf level 20.

## v1.6.0

- Faction leaders and the summoned Werewolf Brother sell explorer maps. Six new advancements guide players through active skills, settlements, Silverhide armor and faction trading.
- Enhanced skill and ritual effects are enabled by default. Choose `classic` in the client configuration for the classic particles, or disable `skillScreenEffects` to turn off screen effects. The Feral Leap reticle remains available in both styles.
- Servers can tune `gameplay.werewolfClawDamageMultiplier`. With Curios 5.x installed, an Alpha Werewolf Badge in a Charm slot grants its passive experience and revival effects. A badge in the hotbar takes priority.
- Hunters use an external-texture Blockbench model. Resource packs can override `hunter.bbmodel`, `hunter_watcher.bbmodel` and `hunter_captain.bbmodel`. Reload the pack with F3+T.

See the [configuration guide](docs/CONFIG.md), [progression guide](docs/PROGRESSION.md) and [companion guide](docs/COMPANIONS.md).

The gameplay guide, the other editions and downloads are on the [main branch](https://github.com/R-Eatch/howling-werewolf).

Code is licensed under MPL-2.0 and original art under CC BY-SA 4.0; see [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md).
