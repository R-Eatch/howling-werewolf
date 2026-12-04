# Howling Werewolf

<p align="center">
  <img src="src/main/resources/logo.png" alt="Howling Werewolf logo" width="128">
</p>

<p align="center">
  <a href="https://github.com/R-Eatch/howling-werewolf/tree/main"><img src="https://img.shields.io/badge/latest_source-1.6.5-blue?style=flat-square" alt="Latest source: 1.6.5"></a>
  <a href="https://github.com/R-Eatch/howling-werewolf/releases/latest"><img src="https://img.shields.io/github/v/release/R-Eatch/howling-werewolf?display_name=tag&amp;label=published%20release&amp;style=flat-square" alt="Published GitHub release"></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/howling-werewolf"><img src="https://img.shields.io/curseforge/dt/1672944?style=flat-square&amp;logo=curseforge&amp;label=CurseForge&amp;color=F16436" alt="CurseForge downloads"></a>
  <a href="https://modrinth.com/mod/howling-werewolf"><img src="https://img.shields.io/modrinth/dt/howling-werewolf?style=flat-square&amp;logo=modrinth&amp;label=Modrinth&amp;color=1BD96A" alt="Modrinth downloads"></a>
  <img src="https://img.shields.io/badge/Minecraft-1.20.1_%7C_1.21.1_%7C_1.21.11_%7C_26.1.2_%7C_26.3-62B47A?style=flat-square" alt="Minecraft 1.20.1, 1.21.1, 1.21.11, 26.1.2 and 26.3">
  <img src="https://img.shields.io/badge/loaders-Forge_%7C_NeoForge_%7C_Fabric-E04E14?style=flat-square" alt="Forge, NeoForge and Fabric">
  <a href="LICENSE.md"><img src="https://img.shields.io/badge/code-MPL--2.0-blue?style=flat-square" alt="Code license: MPL-2.0"></a>
  <a href="LICENSE-ASSETS.md"><img src="https://img.shields.io/badge/assets-CC_BY--SA_4.0-lightgrey?style=flat-square" alt="Asset license: CC BY-SA 4.0"></a>
</p>

<p align="center"><a href="README-zh.md">简体中文</a></p>

> This page serves as the project's public documentation and wiki, updated for **v1.6.5** (NeoForge 1.21.1 source baseline). Download builds for each Minecraft edition from the releases page.

> A werewolf transformation and progression Mod for Minecraft Java Edition, centered on infection, lunar transformations, two progression systems, three werewolf forms, Hunters and Silver, Wolfsbane, and the Alpha Trial.

## Before the first howl

A claw wound left in the forest may seem no different from any other injury at first. Then another night falls, the dormant bloodline begins to awaken, and the moon makes its first choice for you.

At first, becoming a werewolf is an ordeal to survive. Only later does it become a power you can master. You will learn when to submit to the full moon and when to transform by your own will. With every hunt, you will sharpen your claws and fangs, awaken new instincts, and ultimately race across the wilds on all fours.

Once you are strong enough, begin the Moon-Oath ritual and enter the Alpha Trial. The Alpha will decide whether you are worthy of awakening the Beast buried deep within your bloodline.

**Howling Werewolf** is an independently developed werewolf transformation and progression Mod for Minecraft Java Edition. It connects infection, awakening, lunar transformations, levels, a skill tree, learnable skills, three werewolf forms, Hunters and Silver weapons, Wolfsbane, and the final Alpha Trial into a complete survival journey.

The Mod was inspired by several outstanding werewolf Mods created by the Minecraft community, but its code, gameplay systems, and project content were all developed independently. It is not a port, fork, official continuation, or official remake of any other project, nor is it affiliated with or acting on behalf of their creators.

## How the journey begins

1. **Let the werewolf bloodline take hold.** Become infected when attacked by a Feral Werewolf or a wolf in the forest, then wait for a later night to awaken. Alternatively, use a Werewolf Potion to begin immediately.
2. **Level up and develop your skills.** Press `K` to open the Werewolf Progression screen, where you can view your level, skill tree, learnable skills, form descriptions, and the Moon-Oath ritual.
3. **Learn to control the transformation.** When the current rules allow it, press `J` to transform or return to human form. Under a full moon, your werewolf blood will leave you unable to control your form.
4. **Challenge the Alpha of old.** Build the Moon-Oath ritual shown in the progression screen, defeat the Silver-Oath Watchers and the Moon-Crowned Alpha Werewolf, and finally awaken Beast Form.

## What's new in v1.6.5 (since v1.6.3)

- **Directed Third-Person Morph Transitions (12 Routes) & Option A-Motion**:
  - Every directed transition among Human, Werewolf, Beast, and Quadruped Wolf now has dedicated preparation, handoff, and recovery poses (human arm flare into Modern Werewolf, foot-anchored resizing between Werewolf and Beast, geometry-solved four-point hand planting before Quadruped, and hind-leg rearing when returning upright).
  - Entering Modern Beast or Quadruped Wolf from another wolf form completes a clean full-size 5-tick crossfade and seamlessly plays the authored JSON rotation flourish without zero-scale model clipping; exiting Modern Player Overlay plays `werewolf_player.json` in reverse.
- **Synchronized Camera, VFX, Equipment & Rig Polish**:
  - Camera eye-height easing, world transformation visuals, armor/held-item handoffs (including Classic werewolf transition armor alignment), and first-person quadruped rises now stay synchronized with transition timing (procedural form switches take 1.35 s–2.10 s; Modern Beast switches take ~2.79 s–2.89 s).
  - Retargeted Modern Beast and Werewolf arm-spread rotations onto their shoulder sockets, locked waist-to-hip alignment during four-point planting, anchored Modern Player Overlay claws to the knuckle base, and streamlined the in-game Growth & Progression guide text.

## What's new in v1.6.3 (since v1.6.0)

- **Three-Realm Pre-Alpha Trials (`Forest Hunt` → `Cinder Blood` → `Silver Eclipse`) & Titles**:
  - Three linear realm trials unlock at werewolf levels **5, 10, and 15** at the five Moon-Oath altars (Overworld night, non-Peaceful, any transformed form, companions allowed; once started, trials advance by game ticks even if dawn breaks).
  - A hovering sky orb summons **4–7** glowing, loot-free, XP-free foes strictly at **10 s, 30 s, and 60 s**, culminating in a Wave 3 boss with no health regeneration and a permanent colored nametag: **Timbergray Stalker** (15% natural DR), **Blazefang Ravager** (30% natural DR, 1.25× Nether wave HP), and **Silver-Oath Moonwarden Captain** (25% natural DR, 1.50× End wave HP + Hunter reinforcements).
  - First clears award **`+1/+1`**, **`+2/+1`**, and **`+3/+2`** Skill Points / Skill-tree Points and advance your rank title (**Omega → Gamma → Beta → Prime → Alpha**); cleared realm trials can be replayed with no extra point rewards.
  - The Alpha Trial now requires **level 15 and all three realm clears** (legacy Alpha winners keep the **Alpha** title and can replay at level 15), and gains its own larger, brighter sky orb in Enhanced visuals.
- **Interactive Trial Guide, Header & Advancements**:
  - The `K` progression screen displays a clean two-line header (`Level · Points` and `Title: <Rank>`) and a clickable single-row trial flowchart (`Forest Hunt → Cinder Blood → Silver Eclipse → Alpha Trial`) that previews each trial's 5 offerings, level requirement, and concise rules.
  - Cleaned up the Growth & Progression guide chapter and added a tip for the server `gameplay.werewolfExperienceGainMultiplier` setting.
  - Added three realm-trial advancements chaining into Alpha, updated **The Last Alpha** to trigger immediately upon reaching level 20 after defeating Alpha, updated JEI for all five Moon-Oath rituals, and added `/werewolf settrial`.
- **Dynamic Transformation Animations & First-Person Fur/Claw Morph**:
  - Added client setting `effects.transformAnimationStyle` (`"dynamic"` default, `"classic"` fallback).
  - All four Modern forms load keyframed transformation clips from `assets/howlingwerewolf/animations/dynamic/` (`werewolf_player.json`, `werewolf.json`, `quadruped.json`, `beast.json`), hot-reloadable with **F3 + T**.
  - In Dynamic mode, empty-hand first-person transitions animate fur spreading across the player's arm and curved claws erupting (with unified Punchy empty-hand handoff).

## What's new in v1.6.0 (since v1.5.0)

- **New Skill: Scent Tracking (`X` / `Shift+X`, 2 Skill Points)**: Sweeps an unhurried terrain-hugging scent wave outward that reveals creatures with sudden particle bursts, glowing outlines, and fading pawprints. Supports **Wild Winds** (32-block faction-colored detection) and **Marked Quarry** (64-block tracked species), with +25% range in Quadruped Wolf form, +20% on full-moon nights, and -25% in rain (12s duration, 40s cooldown).
- **Wolf & Lunar Dual Visual Styles, Bare-Hand Claw Slashes & Transformation Polish**:
  - Added client `[effects]` settings: `visualStyle` (`"enhanced"` default, or `"classic"` to restore classic particle effects) and `skillScreenEffects` (independently toggling first-person crimson heartbeat / frosty exhaustion vignettes, FOV pulses, camera tremor, and third-person pullback).
  - Enhanced visuals bring wolf- and lunar-themed 3D skills, alternating bare-hand claw slash arcs, adaptive multi-arc Feral Leap targeting with 3D landing reticle / trajectory preview / rolling landing dust, 12-tick eased eye height on transformation, Moon-Oath ritual convergence, an 18-block three-phase Alpha Trial ward (turning **pale moonfire white** on revival), and vertical summoning columns for Alpha pack reinforcements.
- **Combat Scaling, Spell Mod Compatibility & Config Additions**:
  - Added server config `gameplay.werewolfClawDamageMultiplier` (default `1.0`, range `0.1–10.0`) scaling empty-hand claws, Long Claws splash, Bloody Bite, and damaging Feral Leap landings once, while keeping held weapons and Moonrend's max-health percentage independent.
  - Reworked damage pipeline priorities so natural reduction, fire/silver vulnerability, Silver-Oath Crossbow bonuses, and Silverhide mitigation resolve cleanly after third-party projectile/spell rewrites (such as Iron's Spells 'n Spellbooks + `aces_spell_utils`), with 100% immunity and rank-2 Landing Control canceling damage at entry.
  - The Moon-Crowned Alpha Werewolf now uses the standard entity hurt sound instead of a wolf whimper; Moonblood Surge plays one loud 64-block eye-height howl.
- **Appearance, Diet, Companions & Worldgen Upgrades**:
  - Added **glowing werewolf eyes** (toggleable in Skins, `npcGlowingEyes` for NPCs, with custom `*_eye.png` resource-pack support); Hunters, Silver-Oath Watchers, and Silver-Oath Moonwardens now load from `models/entity/hunter.bbmodel` with per-variant overrides and `F3 + T` hot reload.
  - Added configurable meat-diet matching (`additionalWerewolfMeatEntries`, defaulting to `*meat*` and fish tags); resting companions now seek nearby beds at night or during thunderstorms and yield immediately on first player click.
  - Hunter Watchtowers skip abandoned villages, support per-biome `/locate`, and have worldgen toggles alongside tribes and village hunter patrols; naturally spawned and spawn-egg Hunters now properly roll Silver-Oath Crossbows; werewolf NPCs use vanilla wolf sounds with cleaner trade confirmation audio.
- **Explorer Maps, New Advancements & Mod Compatibility**:
  - Tribe Chieftains, Silver-Oath Moonwardens, and summoned Werewolf Brothers sell explorer maps pointing to the opposing faction's settlements (14 Emeralds + 1 Compass).
  - Added 6 new guide advancements (including **Howling Werewolf** with the Alpha Badge icon), recipe book unlock for the Silver-Oath Crossbow, and renamed the first-companion advancement to **Werewolves**.
  - Added **Curios** (Forge / NeoForge) and **Trinkets** (Fabric 1.21.1) accessory-slot support for the Alpha Werewolf Badge, plus **JEI** ritual/brewing/badge integration on NeoForge 1.21.1.
- **Architecture Refactor & Stability Fixes**:
  - Split gameplay internals into focused `ability/`, `combat/`, `form/`, and slim `event/` packages with one unified server-side form-transition pipeline while keeping full compatibility with existing worlds, NBT, and attribute modifiers; fixed Alpha Trial offering refunds on failed spawns, cross-chunk wolf spirit expiration, and reserved empty-claw-slot pickup guards.

## What the bloodline brings

- Infection, delayed awakening, voluntary transformation, and forced full-moon transformations.
- Human form, normal Werewolf form, Quadruped Wolf form, and Alpha-unlocked Beast Form.
- A Werewolf Progression screen that serves as both a character sheet and an in-game guide.
- A skill tree, active and passive skills, form-unlock requirements, and Moon-Oath ritual guidance.
- Empty-hand claw combat, with damage and natural damage reduction that grow as you progress.
- Lifesteal, Long Claws, Fire Claws, Tool Claws, Bloody Bite, Moonblood Surge, and Feral Leap.
- Werewolf merchants and companions: summoning, trading, recruiting, following, guarding, sorting, hunting, tiers and revival.
- Werewolf Tribes, Hunter Watchtowers, wild Feral Werewolves, village patrols, Silver-Oath Moonwardens, Werewolf Chieftains, Silver Swords, Silver-Oath Crossbows, Silverhide armor, Wolfsbane, and two opposing potions.
- A complete single-player Alpha Trial: altar construction, a Hunter phase, a multi-stage boss fight, repeat rewards, and permanent Beast Form progression.
- Built-in Classic / Modern werewolf skins (including Modern Player Overlay), in-game previews, and resource-pack custom skins with drawing templates.
- Dedicated spawn egg icons for Werewolves, Hunters, the Moon-Crowned Alpha, Tribe Werewolves, Werewolf Chieftains, and Silver-Oath Moonwardens.
- Complete English and Simplified Chinese localization.
- Configurable infection chance, experience multiplier, maximum level, and many other gameplay values.

## Werewolf skins and custom skins

Press **K** → **Skins**, switch **Classic / Modern** in the upper-right corner, choose a coat, and select **Apply** to save it. Classic retains the original brown **Adrian**, amber-eyed gray **Ashen**, gold-eyed black **Onyx**, and red-eyed white **Ivory**. Modern offers nine palettes covering Werewolf, Quadruped Wolf, and Beast, and bipedal Modern werewolves can also toggle between **Full Model** and **Player Overlay** (keeping your vanilla skin with wolf ears, claws, and a swaying tail).

New players default to **Modern / Ashen**. Existing Classic choices and legacy saves without a model field remain Classic. Preview with mouse tracking, drag rotation, scroll zoom, and equipment visibility; previewing does not unlock or switch your actual form. Each player's model and coat are saved independently across death, dimension travel, level resets, and curing followed by reawakening. Third-person rendering, inventory previews, and first-person claws use the matching appearance.

Choose **Create Template** to export PNGs, Blockbench drawing templates, and resource-pack instructions for the selected model set. Modern templates use the selected built-in coat, or Ashen when exporting from a custom coat. Export your own PNGs, enable the pack, and press **F3 + T** to reload resources. Your work can then be selected in Skins.

Multiplayer synchronizes each player's model set and skin ID without uploading images. Built-in coats need no extra pack. Custom coats require the same pack on observing clients; missing resources fall back to Classic Adrian or Modern Ashen while preserving the saved selection. Resource-pack formats differ between Minecraft editions, so use templates from the matching branch.

See the [custom-skin guide](docs/CUSTOM_SKINS.md), also available in [Simplified Chinese](docs/CUSTOM_SKINS-zh.md).

## Installation

1. Choose the Minecraft version you want to play, then install its matching Forge, NeoForge or Fabric loader (Fabric also needs Fabric API) and Java version.
2. Download the matching Mod JAR from [GitHub Releases](https://github.com/R-Eatch/howling-werewolf/releases), [Modrinth](https://modrinth.com/mod/howling-werewolf), or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/howling-werewolf), then place it in the game's `mods` directory.
3. Start the game. Clients and servers should use the same Mod version for their Minecraft edition.

Back up important worlds before adding or updating any Mod.

## Your first nights

There are two main ways to acquire the werewolf bloodline:

- Become infected while being attacked by a wild wolf or Feral Werewolf in the forest. The default infection chance is configurable, and an infected player will awaken on a later night.
- Brew or obtain a Werewolf Potion, then drink it to awaken immediately.

Once awakened, press `J` to transform or return to human form whenever the bloodline's rules allow it. In the Overworld, a full moon will force a werewolf to transform, even if you would rather keep your bestial nature hidden that night.

Killing creatures while transformed grants werewolf experience. As you gain levels, you can invest the resulting progression points in the skill tree and new abilities.

Whenever you are unsure what to do next, press `K` to open the Werewolf Progression screen. It records your level and progression while also providing the skill tree, active and passive skills, form-unlock requirements, and the Moon-Oath structure, conditions, and rewards needed to begin the Alpha Trial.

Wolfsbane represents the path opposed to the werewolf bloodline. A Wolfsbane Potion can cure lycanthropy, while Hunters wield Silver Swords and provide a renewable source of Wolfsbane Flowers.

## Werewolf forms

| Form | Unlock and switch | Features |
|---|---|---|
| Human | Default form, or return with `J` | Uses normal equipment and survival rules and receives no transformed bonuses. |
| Werewolf | Press `J` after awakening, or be forced to transform under a full moon | Claw combat, level-scaled natural damage reduction, movement bonuses, and most werewolf abilities. |
| Quadruped Wolf | Learn **Wildstride Form**, then press `G` | Greatly increased movement speed and jump height, but slightly lower attack damage; cannot wear equipment. |
| Beast | Complete the Alpha Trial for the first time, then press `H` | Greatly enhanced combat, speed, jumping, and defense, but faster hunger drain; cannot wear equipment. |

Transformed werewolves cannot wear armor or elytra by default. **Armored Instinct** allows equipment only in normal Werewolf form. Equipped items are shown by default; the Equipment switch on the Skins page changes this, is applied with your coat and is seen by other players. Setting `showWerewolfEquipment=false` hides every werewolf's equipment on that computer.

Only equipment with a positive armor value weakens the natural damage reduction and movement bonuses provided by this ability. Zero-armor equipment such as elytra does not trigger this penalty.

## Levels, skill tree, and skills

Werewolf levels increase base claw damage and natural damage reduction. The default maximum level is 20 and can be configured up to 25.

The skill tree strengthens long-term attributes and passive effects, including:

- claw damage and Moonrend damage based on the target's maximum health;
- natural defense, speed, jumping, regeneration, knockback resistance, and fall resistance;
- lifesteal, satiety control, claw reach and looting, and additional hunting experience;
- Pack Oath, which sets your companion slots and their highest tier.

Skills unlock new actions and rules, including:

- Night Vision;
- Summon Wolf Spirits;
- Wildstride Form / Quadruped Wolf form;
- Moonblood Surge;
- Armored Instinct;
- Hard Life;
- Empty Claw;
- Long Claws;
- Tool Claws;
- Fire Claws;
- Bloody Bite;
- Feral Leap;
- Scent Tracking.

Once learned, Long Claws, Tool Claws and Fire Claws can be switched off and on again at any time on the Abilities page; it costs and refunds nothing.

For the experience and points of every level and the exact numbers of every skill-tree entry and skill, see [Levels, skill tree and skills: the numbers](docs/PROGRESSION.md).

### Alpha Werewolf Badge

An Alpha Werewolf Badge has two effects while placed in any hotbar slot:

- as long as you have werewolf blood, you gain **10 base werewolf XP per minute**, even while in human form;
- preventing a fatal hit additionally requires you to be transformed.

By default, fatal-hit protection consumes one badge. This behavior can be changed in the common configuration.

Moving the badge out of the hotbar disables both effects and resets any incomplete minute of passive experience progress.

## Default controls

All key bindings can be changed in Minecraft's Controls settings.

| Key | Action |
|---|---|
| `K` | Open Werewolf Progression |
| `J` | Transform or return to human form |
| `G` | Toggle Quadruped Wolf form |
| `H` | Toggle Beast Form |
| `V` | Toggle automatic Werewolf Night Vision |
| `N` | Summon Wolf Spirits |
| `B` | Use Bloody Bite |
| `R` | Release Moonblood Surge |
| `Z` | Aim and use Feral Leap |
| `X` | Trigger Scent Tracking (`Shift+X` shifts focus) |
| `C` | Open the companion window |

## Settlements, factions, and wild encounters

Hostile **Hunter Outposts** and **Werewolf Tribes** now dot the Overworld alongside wild encounters.

- **Hunter Watchtowers & Patrols**: Hunters stay neutral toward ordinary humans and attack transformed players and tribe werewolves. Villages may feature a watchtower, armory, and training yard alongside persistent patrols of **4–6 Hunters** (Hunters cannot spawn within 48 blocks of tribe buildings). Patrol Hunters carry **Silver Swords** or **Silver-Oath Crossbows** (arrows deal 25% bonus damage to werewolves and inflict Weakness I); the **Silver-Oath Moonwarden** wears **Silverhide armor**, throws Instant Health II potions to support allies, and trades and restocks by day (5 offers favoring silver and silver-for-pelt trades, with Wolfsbane Potions only).
- **Werewolf Tribes**: Generate in forests, birch forests, taigas, plains, and savannas from native materials, featuring the Chieftain's longhouse, workshops, storehouse, homes, and a ready-to-use **Moon-Oath ritual site** (bring offerings to start an Alpha Trial or summon a werewolf brother directly). Residents work by day and sleep at night; the **Werewolf Chieftain** trades and restocks by day (6 offers favoring Wolfsbane and Moonbane Pearls, with Werewolf Potions only) and heals nearby kin in combat. See the [trade tables](docs/COMPANION-TABLES.md#merchant-trades).
- **Silverhide Armor & Pelts**: Slain Feral Werewolves, tribe members, and trades yield **Werewolf Pelts**, which combine with Silver Ingots and Wolfsbane into **Silver-Tanned Hide** and a four-piece armor set matching iron protection and durability while being lighter, easier to enchant, and granting speed. Each piece reduces freezing and werewolf damage by 10%, with an extra 10% damage reduction for the full set.
- **Silver Swords, Wolfsbane, and Feral Werewolves**: Silver Swords deal 50% extra damage to werewolves and inflict Weakness II. Ordinary Hunters drop at least one Wolfsbane Flower, making them the steadiest source. Feral Werewolves naturally spawn only in eligible Overworld forests on dark full-moon nights. Moonbane Pearls are crafted from an Ender Pearl and Wolfsbane for rituals, companion upgrades, and Alpha Werewolf Badges.
- **Locate Commands**: With command permissions, use `/locate structure #howlingwerewolf:werewolf_tribes` to locate the nearest werewolf tribe, or `/locate structure #howlingwerewolf:hunter_watchtowers` to find a watchtower.

## The Moon-Oath and Alpha Trial

The Alpha Trial is the final challenge of werewolf progression.

After opening the Werewolf Progression screen with `K`, you can view the Moon-Oath page at any time. It records the altar layout, entry requirements, necessary offerings, and challenge rewards.

1. Reach werewolf level **15**, clear the three realm trials (**Forest Hunt** at Lv.5, **Cinder Blood** at Lv.10, and **Silver Eclipse** at Lv.15), and prepare one Central Moon-Oath Altar, four ordinary Moon-Oath Altars, one Alpha Werewolf Badge, and four Moonbane Pearls.
2. Place the four ordinary altars at the four cardinal points, exactly three blocks from the central altar and at the same height.
3. Offer the badge at the central altar and one pearl at each of the four outer altars.
4. Begin the ritual at night in the Overworld while in normal Werewolf form. Each trial is designed for a single participating player.
5. Defeat the Silver-Oath Watchers, then challenge the Moon-Crowned Alpha Werewolf.

Your first victory permanently unlocks Beast Form, awards the **Alpha** title, and grants its corresponding progression rewards.

Repeat victories award Moonbane Pearls based on difficulty. On Hard difficulty, they also grant additional Skill Points and Skill-tree Points.

## Struggling with the Alpha Trial? Here is the author's reference guide:

The Alpha Trial opens at werewolf **level 15** after clearing all three realm trials (legacy saves that already defeated Alpha can still replay at level 15), and because Beast Form is a powerful reward, the challenge is demanding. Boss health and combat phases vary with the game difficulty. Your first victory on any difficulty unlocks Beast Form.

### The Alpha's moves

1. **Melee attacks:** The Alpha attacks targets within melee reach.
2. **Summoning:** It periodically calls minions that inflict negative effects. Additional summons are queued when it first reaches half health and after revival. The Alpha pauses its attacks while channeling a summon, giving you an opening to deal damage, but existing minions still need your attention.
3. **Blink strike:** It teleports behind you and attempts a heavy strike that also applies a negative effect. Keep enough health in reserve to survive this burst.
4. **Prowling:** This occurs only before revival. Each successful melee hit has a **25%** chance to trigger a retreat intended to evade your attacks. These retreats give you some breathing room and reduce the pressure of continuous melee combat.
5. **Revival:** This occurs only on Normal and Hard, with the restored health depending on difficulty. The revived Alpha no longer prowls, making the final phase more relentless.

### Easy and Normal: levels and build

Consider reaching **level 15 on Easy** or **level 18 on Normal** before attempting the trial, with the following build:

- **Skill tree:** Max out Claw Damage, Moonrend Claws, Natural Defense, Regeneration, and Lifesteal. Raise Speed, Knockback Resistance, Resistance, and Claw Efficiency as far as you can.
- **Skills:** Learn Night Vision, Moonblood Surge, Bloody Bite, Empty Claw, and Long Claws.

### Hard: recommended at level 20

Hard is intended for late-game progression, with stronger boss bonuses and a more dangerous revival phase. The following approach also works on Easy and Normal:

1. **Hunter phase:** Use Long Claws' area damage while moving around the group to avoid being surrounded.
2. **Open against the Alpha:** Apply Weakness II with Bloody Bite, then focus on damage while the debuff lasts. Aim to remove roughly one fifth to one quarter of the boss's health during this opening.
3. **Follow with Moonblood Surge:** Depending on your health, activate Moonblood Surge as the bite's debuff is about to expire. Use its strong healing, absorption, and resistance to keep attacking, and try to finish the fight during the buff.
4. **Prepare another opening:** If the boss survives, stabilize your health and keep moving. Once Bloody Bite's cooldown finishes, reapply the debuff and look for another opening. Practice the attack rhythm, and try falling critical hits: when vanilla critical-hit conditions are met, base melee damage receives a **1.5×** multiplier.

You can also make use of Lifesteal by keeping other attackable creatures in the arena and attacking or killing them when you need health. Golden Apples, Totems of Undying, Alpha Werewolf Badges, and other healing supplies can provide more room for error. A badge must be in your hotbar, and its fatal-hit protection requires you to be transformed.

I have tested these recommended levels and builds in actual in-game fights on all three difficulties and defeated the Alpha. With practice, you can overcome the challenge too. Good luck defeating the Alpha!

### **Cheese strat**

I do not recommend the following methods, since they skip part of the gameplay experience, but I have included some strategies for players who want them.

- **Unlock the form first:** Defeat the Alpha on Easy, then use the unlocked Beast Form for Normal or Hard attempts.
- **Experiment with the arena:** Try a shelter with only two blocks of vertical clearance and fight beneath it, using a similar idea to an Enderman shelter. Adjust the layout around the Alpha's blink positions and movement.
- **Use a boat:** Trap the Alpha in a boat, just as you would force an Enderman into one. (Poor Alpha, stuck in a boat and toyed with at your leisure—how humiliating. I left the Alpha able to ride boats partly to give some players a cheese option, though I might prevent it from being trapped in boats in a future update :>)
- **Tune the challenge to your pace:** The configuration includes powerful optional settings that are disabled by default, such as keeping a badge after revival. Some settings can substantially reduce the challenge, making them useful for a relaxed playthrough or practicing the fight.

### Alpha Trial ritual and drops

The Alpha's numbers and moves on each difficulty, the Silver-Oath Watchers, the summoned werewolves, the starting and failure conditions and the rewards are in [Alpha Trial: the numbers](docs/ALPHA-TRIAL.md).

## Werewolf brothers: merchants and companions

The Moon-Oath altars are not only for the Alpha. With a different set of offerings they call a wandering werewolf brother.

**Summoning**

1. Learn **Pack Oath** on the skill tree.
2. Build the altars the same way as for the Alpha Trial.
3. Place a **Wolfsbane** flower on each outer altar and a **Moonbane Pearl** on the central one, then right-click the central altar with an empty hand.

| Ritual | Centre | Four outer altars |
|---|---|---|
| Summon a werewolf brother | Moonbane Pearl | Wolfsbane ×4 |
| Forest Hunt (Overworld Trial, Lv.5+) | Moonbane Pearl | Bone, Diamond, Iron Ingot, Dirt (any order) |
| Cinder Blood (Nether Trial, Lv.10+) | Moonbane Pearl | Netherrack, Blaze Rod, Glowstone Dust, Nether Quartz (any order) |
| Silver Eclipse (End Trial, Lv.15+) | Moonbane Pearl | Ender Pearl, End Rod, Chorus Fruit, End Stone (any order) |
| Alpha Trial (Lv.15+, 3 realm clears) | Alpha Werewolf Badge | Moonbane Pearl ×4 |

Summoning works at any time of day and any moon phase. The four Wolfsbane flowers are consumed while the central Moonbane Pearl remains on the altar for reuse or retrieval; a werewolf brother runs to you from afar and stays for 10 minutes.

**Trading**: right-click him to trade. Each merchant brings eight of thirteen trades, covering Silver Ingots, Wolfsbane, Werewolf Pelts, Moonbane Pearls, Werewolf Potions and Wolfsbane Potions, each with limited uses; they do not restock.

**Recruiting**: right-click him holding an Alpha Werewolf Badge and confirm; one badge is used and he becomes your lasting companion. Before you pass the Alpha Trial you can keep one companion; afterwards each Pack Oath rank adds a slot, up to three. A companion's highest tier equals your Pack Oath rank.

**Orders** (press **C** for the companion window, or right-click a companion to open it with that companion selected):

| Order | What it does |
|---|---|
| Follow | Stays close, and rejoins you across dimensions. Monsters do not turn hostile toward a companion that is following you. |
| Guard | Fights at your side: joins your attacks, protects you when you are hit, and strikes back. |
| Rest | Waits on the spot. Monsters ignore it. |
| Sort | Walks around and tidies chests and barrels within 16 blocks. A filled item frame on a container sets what it keeps; trapped chests and shulker boxes stay out of it. |
| Hunt | Leaves for 1.5–3 Minecraft days and brings back meat, hides, ores and more, then rests for two days. |

You can also **recall** it from any dimension, raise its **tier** with Moonbane Pearls (up to tier 3, with more health, damage, damage reduction and regeneration), **revive** it with a badge, rename it and change its coat, open its nine-slot pack, and **dismiss** it after a confirmation (its pack is handed back to you).

See the [companion guide](docs/COMPANIONS.md) and the [hunt and trade tables](docs/COMPANION-TABLES.md) for every detail.

## Configuration and datapacks

Each edition's common configuration allows you to adjust infection chance, experience multiplier, maximum level, and many other values, letting you change the pace of the entire werewolf journey to suit your preferences.

Configuration file: `config/howlingwerewolf-common.toml` (`config/howlingwerewolf-common.json` on Fabric). For every entry's default, range and effect, and for the client config, see the [configuration guide](docs/CONFIG.md).

Take care when changing settings that affect world generation or existing saves, and back up important worlds before making major adjustments.

Datapacks can extend the following item tags:

- `howlingwerewolf:silver_weapons`
- `howlingwerewolf:werewolf_meat`

Server operators and testers can consult the [administrator command guide](docs/ADMIN_COMMANDS.md), also available in [Simplified Chinese](docs/ADMIN_COMMANDS-zh.md).

### Quick test commands (cheats enabled)

Want to preview all forms, skills, and structures right away in a test world?

- `/werewolf awaken @s` — awaken immediately and enter Werewolf form
- `/werewolf setlevel @s 20` — set werewolf level to 20 (`settreepoints`, `setskillpoints`, and `settrial` are also available)
- `/werewolf unlockalpha @s` — unlock **Beast Form (`H`)** and Alpha companion slots
- `/locate structure #howlingwerewolf:werewolf_tribes` — locate the nearest **Werewolf Tribe**
- `/locate structure #howlingwerewolf:hunter_watchtowers` — locate the nearest **Hunter Watchtower**
- Locate an individual variant with the `howlingwerewolf:` namespace. Tribes use `werewolf_tribe` for forest and the suffixes `_birch`, `_taiga`, `_plains`, and `_savanna`. Towers use `hunter_watchtower` for plains and towers from older worlds, plus `_desert`, `_savanna`, `_taiga`, and `_snowy`.

## Testing and compatibility

Version 1.1.3 completed a full in-game playthrough, from a new survival world to defeating the Ender Dragon and obtaining elytra. Please report bugs through [GitHub Issues](https://github.com/R-Eatch/howling-werewolf/issues).

When reporting an issue, provide:

- the Minecraft version;
- the loader name and version (Forge, NeoForge or Fabric);
- the Howling Werewolf version;
- the relevant configuration;
- the list of installed Mods;
- the latest log or crash report.

## Source and building

The project maintains **NeoForge for Minecraft 1.21.1** (now the `main` branch source baseline), **Fabric for Minecraft 1.21.1**, **Forge for Minecraft 1.20.1**, **NeoForge for Minecraft 26.1.2**, and **Fabric for Minecraft 26.3** (all synchronized at **1.6.5**, network protocol `32`). Updates for **Fabric on Minecraft 1.21.11** are paused at **1.3.8**.

[GitHub project and latest news](https://github.com/R-Eatch/howling-werewolf) · [Release notes and available files](https://github.com/R-Eatch/howling-werewolf/releases) · [Modrinth](https://modrinth.com/mod/howling-werewolf) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/howling-werewolf) · [Report an issue](https://github.com/R-Eatch/howling-werewolf/issues)

Changelogs for each version are on the [releases page](https://github.com/R-Eatch/howling-werewolf/releases).

## Credits

Special thanks to **Leo (thewolfulti)** for designing, creating, and sharing all four Modern models and nine skins for each model.

Special thanks to **PastaPangolin** for creating and sharing the Dynamic transformation animations for all four Modern models.

These models, skins, and animations follow the project's existing **CC BY-SA 4.0** asset license. When sharing or adapting them, credit **Leo (thewolfulti)** for the Modern models and skins and **PastaPangolin** for the Dynamic transformation animations, identify your changes, and follow the ShareAlike requirements. Classic models and artwork are by **R_Eatch**. See [LICENSE-ASSETS.md](LICENSE-ASSETS.md) for the terms.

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
