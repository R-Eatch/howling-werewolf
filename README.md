# Howling Werewolf

<p align="center">
  <img src="src/main/resources/logo.png" alt="Howling Werewolf logo" width="128">
</p>

<p align="center">
  <a href="https://github.com/R-Eatch/howling-werewolf/tree/main"><img src="https://img.shields.io/badge/latest_source-1.8.6-blue?style=flat-square" alt="Latest source: 1.8.6"></a>
  <a href="https://github.com/R-Eatch/howling-werewolf/releases/latest"><img src="https://img.shields.io/github/v/release/R-Eatch/howling-werewolf?display_name=tag&amp;label=published%20release&amp;style=flat-square" alt="Published GitHub release"></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/howling-werewolf"><img src="https://img.shields.io/curseforge/dt/1672944?style=flat-square&amp;logo=curseforge&amp;label=CurseForge&amp;color=F16436" alt="CurseForge downloads"></a>
  <a href="https://modrinth.com/mod/howling-werewolf"><img src="https://img.shields.io/modrinth/dt/howling-werewolf?style=flat-square&amp;logo=modrinth&amp;label=Modrinth&amp;color=1BD96A" alt="Modrinth downloads"></a>
  <img src="https://img.shields.io/badge/Minecraft-1.20.1_%7C_1.21.1_%7C_1.21.11_%7C_26.1.2_%7C_26.3-62B47A?style=flat-square" alt="Minecraft 1.20.1, 1.21.1, 1.21.11, 26.1.2 and 26.3">
  <img src="https://img.shields.io/badge/loaders-Forge_%7C_NeoForge_%7C_Fabric-E04E14?style=flat-square" alt="Forge, NeoForge and Fabric">
  <a href="LICENSE.md"><img src="https://img.shields.io/badge/code-MPL--2.0-blue?style=flat-square" alt="Code license: MPL-2.0"></a>
  <a href="LICENSE-ASSETS.md"><img src="https://img.shields.io/badge/assets-CC_BY--SA_4.0-lightgrey?style=flat-square" alt="Asset license: CC BY-SA 4.0"></a>
</p>

<p align="center"><a href="README-zh.md">简体中文</a></p>

> This page serves as the project's public overview and Wiki entry point, updated for **v1.8.6** (NeoForge 1.21.1 source baseline). Exact numbers, formulas, tables, and configuration keys are linked inside each section below. Download builds for each Minecraft edition from [GitHub Releases](https://github.com/R-Eatch/howling-werewolf/releases).

> A werewolf transformation and progression Mod for Minecraft Java Edition, centered on infection, lunar transformations, three werewolf forms, Instinct, the Alpha Trial, werewolf companions, and the opposing Silver-Oath Hunter path.

## Before the first howl

A claw wound left in the forest may seem no different from any other injury at first. Then another night falls, the dormant bloodline begins to awaken, and the moon makes its first choice for you.

At first, becoming a werewolf is an ordeal to survive. Only later does it become a power you can master. You will learn when to submit to the full moon and when to transform by your own will. With every hunt, you will sharpen your claws and fangs, awaken new instincts, and ultimately race across the wilds on all fours.

Once you are strong enough, begin the Moon-Oath ritual and enter the Alpha Trial. The Alpha will decide whether you are worthy of awakening the Beast buried deep within your bloodline.

**Howling Werewolf** is an independently developed werewolf transformation and progression Mod for Minecraft Java Edition. It connects infection, awakening, lunar transformations, levels, talents, learnable skills, three werewolf forms, werewolf companions, Hunters and Silver weapons, Wolfsbane, and the final Alpha Trial into a complete survival journey.

## How the journey begins

1. **Awaken the werewolf bloodline.** Become infected after being attacked by a wild wolf or Feral Werewolf in the forest and wait for a later night to awaken—or drink a Werewolf Potion to begin right away.
2. **Press `K` anytime for in-game guides and progression.** Most of the Mod's gameplay content and tutorials—including form mechanics, levels, talents, learnable skills, item recipes, and every Moon-Oath ritual—can be viewed directly in the Werewolf Progression screen.
3. **Master your shift and the full moon.** Press `J` to shift between Human and Werewolf form whenever the rules allow it; under an Overworld full moon, however, your bloodline forces the beast out.
4. **Conquer the realm trials and challenge the Alpha.** Follow the trial flowchart in the progression screen to clear the three realm trials, then build the Moon-Oath altar to defeat the Silver-Oath Watchers and the Moon-Crowned Alpha Werewolf, awakening Beast Form.

## What's new in v1.8.6 (since v1.7.0)

**This release is the *Hunter's Oath & Transformation Animation Update*. Update server and clients together for network protocol `48`.**

1. **Brand-new Silver-Oath Hunter Path**: A standalone mortal progression featuring the Hunter Handbook (`Y`), three upgradeable tactical skills (`U` / `I` / `O`), Silver-Oath Tempering Anvil Tiers 0–4 forging, nocturnal Hunting Contracts, Village Wolf Sieges, and the Tempering Anvil Alpha Trial.
2. **Cinematic Werewolf Transformation Animations**: Smoothly reshaped skeleton transitions with choreographed camera framing and first-person hand animation across forms, plus a half-speed preview under **Skins & Animations → Motion & Effects**.
3. **New Skills & Unified Skill Wheel**: Added **Seismic Howl** (`Y` while transformed) and a faction-aware **Skill Wheel** (`Left Alt`).
4. **Nine Matched Coats for Classic**: Expanded the Classic model set to **nine matched coats** mirroring Modern across Werewolf, Quadruped Wolf, and Beast Form.
5. **Fixes & Balance Adjustments**: Scaled werewolf kill XP by 0.7× (effectively ~0.35× the target's max HP—about 3.5 XP for a 10 HP mob and 7 XP for a 20 HP Zombie), unified admin commands under `/howlingwerewolf` (`/hw`), tuned silver and Hunter balance, and resolved rendering, persistence, localization, and compatibility issues across all five maintained editions.

Full version release notes live on [GitHub Releases](https://github.com/R-Eatch/howling-werewolf/releases).

## Installation

1. Choose the Minecraft version you want to play, then install its matching **Forge**, **NeoForge**, or **Fabric** loader (Fabric also requires **Fabric API**) and Java runtime.
2. Download the matching Mod JAR from [GitHub Releases](https://github.com/R-Eatch/howling-werewolf/releases), [Modrinth](https://modrinth.com/mod/howling-werewolf), or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/howling-werewolf), then place it in the game's `mods` directory.
3. Start the game. Clients and servers should use the same Mod version for their Minecraft edition.

Back up important worlds before adding or updating any Mod.

## What the bloodline brings

- **Transformations & Three Forms**: Infection, delayed awakening, voluntary shifting, and forced full-moon transformations across Werewolf, Quadruped Wolf, and Beast Form.
- **Progression, Instinct & Built-in Guide**: Attribute talents, 14 active and passive skills, empty-hand claw combat, and Instinct stages—with an in-game guide always one `K` press away.
- **Dual Models & Cinematic Shifts**: Classic and Modern model sets with nine matched coats each, Modern Player Overlay, Cinematic / Dynamic / Classic animations, and custom skin-pack templates.
- **Trials, Tribes & Companions**: Three realm trials and the single-player Alpha Trial, Werewolf Tribes vs. Hunter Watchtowers, plus recruitable werewolf companions.

## Your first nights

There are two ways to acquire the werewolf bloodline:

- Become infected while being attacked by a wild wolf or Feral Werewolf in the forest and awaken on a later night (infection chances are configurable).
- Brew or obtain a **Werewolf Potion** and drink it to awaken immediately.

Once awakened, press **`J`** to transform or return to human form whenever the rules allow it. In the Overworld, a full moon forces you to transform. Killing creatures while transformed earns werewolf experience, and **`K`** opens the in-game progression screen whenever you want to spend points or check recipes and rituals.

A **Wolfsbane Potion** cures lycanthropy (while an ordinary human who drinks it swears the Silver Oath to become a Silver-Oath Hunter and gains immunity to werewolf infection). Likewise, a **Werewolf Potion** is brewed from a Wolfsbane Potion and a Fermented Spider Eye: drinking it turns a human into a werewolf, whereas a Hunter who drinks it breaks their oath, returns to an ordinary human, and loses immunity to werewolf infection.

## Werewolf forms

| Form | Unlock and switch | Overview |
|---|---|---|
| Human | Default form, or return with `J` | Uses normal equipment and survival rules with no transformed bonuses. |
| Werewolf | Press `J` after awakening, or forced under a full moon | Claw combat, natural damage reduction, movement bonuses, and most werewolf skills. |
| Quadruped Wolf | Learn **Wildstride Form**, then press `G` | Greatly increased speed and jump height with slightly lower melee damage; cannot wear equipment. |
| Beast | Complete the Alpha Trial for the first time, then press `H` | Greatly enhanced combat, speed, jumping, and defense, with faster hunger drain; cannot wear equipment. |

Transformed werewolves cannot wear armor or elytra by default. **Armored Instinct** allows equipment in normal Werewolf form only (zero-armor pieces such as elytra incur no penalty, while armor-bearing pieces reduce natural defense and mobility). See [Werewolf Progression: forms, defense & numbers](docs/PROGRESSION.md).

## Levels, talents, skills & werewolf traits

- **Levels & Talents**: Leveling up raises base claw damage and natural damage reduction (default cap `20`, configurable up to `25`) and awards **Talent Points** and **Skill Points**. The 14 **Talents** strengthen Claw Damage, Moonrend, Natural Defense (up to **max-level Beast 100% immunity** at max level + max Natural Defense), Speed, Resistance, Regeneration, Jump, Knockback Resistance, Landing Control, Lifesteal, Satiety, Claw Efficiency, Hunting Mastery, and Pack Oath.
- **14 Learnable Skills**: Unlocked with Skill Points, including Night Vision, Summon Wolf Spirits, Wildstride Form, Moonblood Surge, Armored Instinct, Hard Life, Empty Claw, switchable claw passives (Long Claws, Tool Claws, Fire Claws), Bloody Bite, Feral Leap, Scent Tracking, and **Seismic Howl**.
- **Werewolf Traits & Instinct**: Transformed werewolves follow a carnivorous diet by default, take extra fire and silver damage, and shift involuntarily under an Overworld full moon; hunger, low health, and combat hits also build **Instinct** through Restless and Bloodlust toward **Feral** (or controllable **Primal Fury** in Beast Form).
- **Alpha Werewolf Badge**: Keeping a badge in your hotbar (or supported Curios / Trinkets slot) grants passive werewolf XP even in human form and prevents a fatal hit while transformed (default XP rate and revival behavior are configurable).

Exact formulas, XP tables, talent/skill numbers, and werewolf traits: [Levels, talents and skills](docs/PROGRESSION.md) · [Instinct](docs/PROGRESSION.md#instinct).

## Werewolf skins and transformation animations

Press **`K` → Skins & Animations** to switch between **Classic** and **Modern** model sets—each provides **nine matched coats** across Werewolf, Quadruped Wolf, and Beast Form. Modern bipedal werewolves can also toggle between **Full Model** and **Player Overlay** (keeping your vanilla skin with wolf ears, claws, and a swaying tail), as well as glowing eyes and equipment visibility; **Player Overlay theoretically offers the best compatibility with animation-overhaul Mods**.

Open **Motion & Effects** to preview and choose between **Cinematic**, **Dynamic**, and **Classic** transformation styles, toggle auto third-person camera framing, and adjust visual/sound preferences (including the optional universal **Trial Music** resource pack). Click **Create Template** to export PNGs, Blockbench templates, and resource-pack instructions for custom skins, then press **`F3 + T`** to reload.

Guides: [Custom Skins & Templates](docs/CUSTOM_SKINS.md) ([简体中文](docs/CUSTOM_SKINS-zh.md)) · [Visual, Animation & Audio Config](docs/CONFIG.md#skill-effects-effects).

## The Moon-Oath and Alpha Trial

The **Alpha Trial** is the climax of werewolf progression. Reach level **15**, clear the three nocturnal realm trials (**Forest Hunt**, **Cinder Blood**, and **Silver Eclipse**) at the five Moon-Oath altars, then offer an **Alpha Werewolf Badge** and four **Moonbane Pearls** to face the **Silver-Oath Watchers** and the **Moon-Crowned Alpha Werewolf**.

Your first victory on any difficulty permanently unlocks **Beast Form**, awards the **Alpha** title, and grants progression rewards; Hard repeat clears award extra progression points.

Exact trial prerequisites, boss phases, moves, rewards, and the author's step-by-step tactics: [Realm Trials & Alpha Trial](docs/ALPHA-TRIAL.md) · [Author's Strategy Guide](docs/ALPHA-TRIAL.md#authors-strategy-guide).

## Werewolf partners: merchants and companions

The Moon-Oath altars also summon wandering werewolf partners once you learn the **Pack Oath** talent: place a **Moonbane Pearl** on the central altar and four **Wolfsbane** flowers on the outer altars, then right-click the center with an empty hand.

Right-click a visiting werewolf to trade, or offer an **Alpha Werewolf Badge** to recruit him as a lasting companion. Press **`C`** (or right-click a companion) to issue orders—**Follow**, **Guard**, **Rest**, **Sort**, or **Hunt**—recall across dimensions, upgrade his tier with Moonbane Pearls, open his pack, or revive him with a badge.

Full mechanics, tiers, loot weights, and trade tables: [Companion Guide](docs/COMPANIONS.md) · [Hunt & Trade Tables](docs/COMPANION-TABLES.md).

## Settlements, factions, and wild encounters

Hostile **Werewolf Tribes** and **Hunter Watchtowers** dot the Overworld alongside wild encounters:

- **Werewolf Tribes**: Built from native biome materials with a Chieftain's longhouse, workshops, storehouse, homes, and a ready-to-use **Moon-Oath ritual site**. The **Werewolf Chieftain** trades by day and heals nearby kin in combat.
- **Hunter Watchtowers & Patrols**: Neutral toward ordinary humans and hostile toward transformed players and tribe werewolves. Watchtowers and village patrols carry **Silver Swords** and **Silver-Oath Crossbows**; the **Silver-Oath Moonwarden** supports allies with healing potions and trades by day.
- **Silver, Silverhide & Wolfsbane**: Craft Silver weapons, **Silverhide Armor**, and **Moonbane Pearls**. Hunters are the steadiest source of Wolfsbane Flowers, and Feral Werewolves naturally spawn in eligible dark forests on full-moon nights.
- **Locate Commands**: Use `/locate structure #howlingwerewolf:werewolf_tribes` or `/locate structure #howlingwerewolf:hunter_watchtowers`.

Merchant trades and gear stats: [Merchant Trades](docs/COMPANION-TABLES.md#merchant-trades) · [Hunter Gear, Forging & Trials](docs/HUNTER-GEAR-TRIALS.md).

## Silver-Oath Hunter Path

Prefer to hunt with cold silver instead of embracing the curse? The **Silver-Oath Hunter** path is a full, standalone progression track parallel to the Werewolf bloodline:

- **Awakening & Oath Laws**: Drink a **Wolfsbane Potion** as an ordinary human to become a **Silver-Oath Initiate** with permanent bite immunity; press **`Y`** for the **Silver-Oath Hunter Handbook**. *(Switching paths requires two opposing potions: the first returns you to human and clears current progress.)*
- **Tiers & Tactical Skills (`U` / `I` / `O`)**: Clear three nocturnal **Hunting Contracts** to climb from Tier 0 to Tier 3 and unlock/upgrade **Hunter's Hawkeye** (`U`), **Wolfsbane Silver Snare** (`I`), and **Moonlight Judgment** (`O`).
- **Silver-Oath Tempering Anvil & Tier 4 Weapons**: Temper **Silverhide Armor**, **Silver Swords**, and **Silver-Oath Crossbows** across affix choices, repair with kits, and ascend through Tiers 0–3. Defeat the **Tempering Anvil Alpha Trial** to forge **Tier 4 Sovereign Eclipse** weapons (with frontal Right-Click Guard Block and configurable Eclipse Void strikes on the Silver Sword).
- **Village Wolf Sieges & Reputation**: Defend villages alongside allied Vanguards to raise permanent **Silver-Oath Reputation**, unlocking Villager and Moonwarden discounts and quartermaster stock.

Complete Hunter documentation: [Silver-Oath Hunter Guide](docs/HUNTER.md) · [Hunting Contracts & Village Wolf Sieges](docs/HUNTER-TRIALS-SIEGE.md) · [Hunter Gear, Forging & Trials](docs/HUNTER-GEAR-TRIALS.md).

## Default controls

All key bindings can be changed in Minecraft's Controls settings.

| Key | Action |
|---|---|
| `K` | Open Werewolf Progression (includes **Skins & Animations**) |
| `J` | Transform or return to human form |
| `G` | Toggle Quadruped Wolf form |
| `H` | Toggle Beast Form |
| `V` | Toggle automatic Werewolf Night Vision |
| `N` | Summon Wolf Spirits |
| `B` | Bloody Bite |
| `R` | Moonblood Surge |
| `Z` | Aim and use Feral Leap |
| `X` | Scent Tracking (`Shift+X` shifts focus) |
| `Y` | **Seismic Howl** (while transformed) / **Open Silver-Oath Hunter Handbook** |
| `C` | Open companion window |
| `Left Alt` | Open unified **Skill Wheel** (Werewolf or Hunter) |
| `U` | Hunter Skill: **Hunter's Hawkeye** *(Tier 1)* |
| `I` | Hunter Skill: **Wolfsbane Silver Snare** *(Tier 2)* |
| `O` | Hunter Skill: **Moonlight Judgment** *(Tier 3)* |

## Configuration and datapacks

Common config file: `config/howlingwerewolf-common.toml` (`config/howlingwerewolf-common.json` on Fabric), alongside client interface, audio, and visual settings. Back up important worlds before changing world-generation or major gameplay settings.

Datapacks can extend these item tags:

- `howlingwerewolf:silver_weapons`
- `howlingwerewolf:werewolf_meat`

Full config reference and command docs: [Configuration Guide](docs/CONFIG.md) · [Administrator Commands](docs/ADMIN_COMMANDS.md) ([简体中文](docs/ADMIN_COMMANDS-zh.md)).

### Quick test commands (cheats / OP enabled)

Since v1.8.1, all commands are unified under **`/howlingwerewolf`** and its short alias **`/hw`** (legacy `/werewolf` and `/hunter` roots were removed):

- `/hw werewolf awaken @s` — awaken immediately and enter Werewolf form
- `/hw werewolf setlevel @s 20` — set werewolf level to 20 (`settreepoints`, `setskillpoints`, and `settrial` are also available)
- `/hw werewolf unlockalpha @s` — unlock **Beast Form (`H`)** and Alpha companion slots
- `/hw hunter join @s` / `/hw hunter settier @s 3` / `/hw hunter givegear @s 4 0` — quickly test the **Silver-Oath Hunter** path and Tier 4 weapons
- `/locate structure #howlingwerewolf:werewolf_tribes` · `/locate structure #howlingwerewolf:hunter_watchtowers`

## Testing and compatibility

Current playable versions have completed a full in-game playthrough, from a new survival world to defeating the Ender Dragon and obtaining elytra. Please report bugs through [GitHub Issues](https://github.com/R-Eatch/howling-werewolf/issues).

When reporting an issue, provide:

- the Minecraft version;
- the loader name and version (Forge, NeoForge, or Fabric);
- the Howling Werewolf version;
- the relevant configuration;
- the list of installed Mods;
- the latest log or crash report.

## Source and building

The project maintains **NeoForge for Minecraft 1.21.1** (`main` branch source baseline), **Fabric for Minecraft 1.21.1**, **Forge for Minecraft 1.20.1**, **NeoForge for Minecraft 26.1.2**, and **Fabric for Minecraft 26.3** (all synchronized at **`1.8.6`**, network protocol **`48`**). Updates for **Fabric on Minecraft 1.21.11** are paused at **`1.3.8`**.

[GitHub project and latest news](https://github.com/R-Eatch/howling-werewolf) · [Release notes and available files](https://github.com/R-Eatch/howling-werewolf/releases) · [Modrinth](https://modrinth.com/mod/howling-werewolf) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/howling-werewolf) · [Report an issue](https://github.com/R-Eatch/howling-werewolf/issues)

Changelogs for each version are on the [releases page](https://github.com/R-Eatch/howling-werewolf/releases).

## Credits

Special thanks to [**Leo (thewolfulti)**](https://www.curseforge.com/members/thewolfulti/projects) for designing, creating, and sharing all four Modern models and nine skins for each model.

Special thanks to [**PastaPangolin**](https://www.curseforge.com/members/pastapangolin) for creating and sharing the original third-person transformation animations of the Dynamic series for all four Modern models; the in-game Dynamic transformation animations are adapted and refined from their work by **R_Eatch**.

These models, skins, and animations follow the project's existing **CC BY-SA 4.0** asset license. When sharing or adapting them, credit [**Leo (thewolfulti)**](https://www.curseforge.com/members/thewolfulti/projects) for the Modern models and skins and [**PastaPangolin**](https://www.curseforge.com/members/pastapangolin) for the original third-person transformation animations of the Dynamic series, identify your changes, and follow the ShareAlike requirements. Unless otherwise stated, all other content—including the Classic models, artwork, combat and active-skill animations, all other animations, and visual effects—is original work by **R_Eatch**. See [LICENSE-ASSETS.md](LICENSE-ASSETS.md) and [CREDITS.txt](CREDITS.txt) for details.

## License and copyright

Copyright © 2026 R_Eatch.

Unless otherwise stated, the original source code of **Howling Werewolf** is open source under the Mozilla Public License 2.0 (`MPL-2.0`).

Unless otherwise stated, the project's original art assets are licensed under the Creative Commons Attribution-ShareAlike 4.0 International License (`CC BY-SA 4.0`).

Forks, ports, and continued development are welcome and do not require prior authorization. If you publish a port, fork, or significant derivative project, you are also welcome to let me know through GitHub or email.

The official logo and the Howling Werewolf project branding are not automatically included within the scope of the CC BY-SA 4.0 license. Third-party code and materials remain subject to their original licenses. See [LICENSE.md](LICENSE.md) and [LICENSE-ASSETS.md](LICENSE-ASSETS.md) for details.

## Project independence

Howling Werewolf is an unofficial community-created Mod.

The project is not affiliated with, endorsed by, authorized by, or officially partnered with Microsoft, Mojang Studios, Minecraft Forge, or the creators of other werewolf Mods that inspired it.

It is not a port, fork, official continuation, or official remake of any other werewolf Mod.
