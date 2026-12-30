# Howling Werewolf Administrator Command Guide

[简体中文](ADMIN_COMMANDS-zh.md)

This guide applies to Howling Werewolf `1.8.6` for Minecraft 1.21.1 / Fabric Loader 0.16.14 / Fabric API 0.116.4+1.21.1. These commands are intended for development, acceptance testing, server administration, and save diagnostics. Use the same version on the server and client (protocol 48). Commands that change a player’s form also trigger the corresponding client animation.

HW pauses both native progressions if their coexistence is unconfirmed. Back up the save before resolving the conflict. An admin can use `/hw hunter leave <target>` to discard Hunter progress or `/hw werewolf cure <target>` to discard Werewolf progress.

## Requirements

- All commands are unified under the root command `/howlingwerewolf` and its short alias `/hw` (the legacy `/werewolf` and `/hunter` top-level roots were removed in `1.8.1` to prevent collisions with other werewolf/hunter mods).
  - Werewolf branch: `/howlingwerewolf werewolf ...` (short alias: `/hw werewolf ...`)
  - Hunter branch: `/howlingwerewolf hunter ...` (short alias: `/hw hunter ...`)
- All players can run `/howlingwerewolf werewolf status` and `/howlingwerewolf hunter status` (or `/hw ...`) for themselves. Giving a target or changing data requires permission level 2, normally an operator, a command block or a single-player world with cheats enabled.
- `<target>` must resolve to one online player. A player name or a single-target selector such as `@s` or `@p` can be used.
- `true` enables a state and `false` disables it.
- State-changing commands run on the server, refresh the affected attributes and synchronize the result to the client.
- `settree` and `setability` provide completion suggestions for valid IDs.

## Hunter commands (`/howlingwerewolf hunter` or `/hw hunter`)

All players can run `/hw hunter status` for themselves. All other Hunter commands require permission level 2. Omit `[target]` to act on yourself. Every `/hw hunter ...` command below also works with `/howlingwerewolf hunter ...`.

- **`/hw hunter join [target]` permanently clears werewolf progress and infection.** Other state-changing Hunter commands reject werewolves and infected players. Setting a hunter tier, reputation, wins, skill, or starting a trial can enroll an ordinary human automatically.
- **No manual Hunter demotion; potion-only oath break in gameplay:** Hunter progression commands cannot lower tier, skill levels, siege wins, reputation, or Alpha victory flags, and Werewolf bloodline/infection commands reject sworn Hunters. In normal gameplay, drinking a **Werewolf Potion** is the sole way to break the Silver Oath (1st bottle reverts to human and wipes Hunter progress; 2nd bottle awakens as a werewolf). Server operators (OP level 2) may use `/hw hunter leave [target]` for administration or testing.

| Command | Behavior and notes |
|---|---|
| `/hw hunter join [target]` | Enrolls the target as a Tier 0 Silver-Oath Hunter (permanently clears werewolf progress and infection). |
| `/hw hunter leave [target]` | Admin-only (OP level 2): removes the target's Silver-Oath Hunter identity and clears all Hunter progression, active trials, village sieges, snare zones, and tracked Moonwarden trade menus (works even while `disableHunterPath = true`). |
| `/hw hunter settier [target] <0..3>` | Raises Hunter rank up to `maxHunterTier` (cannot lower current tier). |
| `/hw hunter setskill [target] <hawkeye\|silver_snare\|moon_judgment\|all> <1..3>` | Raises one or all active Hunter skills to Lv.1–3 (cannot lower current skill levels), automatically promoting the target to the skill's required tier if needed. |
| `/hw hunter setreputation [target] <0..3>` | Raises Silver-Oath Reputation rank (1/3/5 siege wins for permanent Ranks 1–3; cannot lower current rank). |
| `/hw hunter setwins [target] <0..999>` | Raises accumulated Village Wolf Siege victory count and updates permanent reputation rank accordingly (cannot lower current wins). |
| `/hw hunter resetcd [all\|siege\|trial\|skills] [target]` | Resets active cooldowns: all Hunter cooldowns (`all`, default), manual/village siege cooldowns (`siege`), shared Hunting Contract cooldown (`trial`), or active skill cooldowns (`skills`). |
| `/hw hunter nocooldown [target] [state]` | Toggles or sets Hunter debug no-cooldown mode (`true`/`false`), clearing active skill, trial, and siege cooldowns when enabled. |
| `/hw hunter startsiege [target]` | Forces a Village Wolf Siege at the target's position (bypasses manual cooldown and night checks). |
| `/hw hunter starttrial <forest_purge\|tribe_crackdown\|moon_reckoning> [target]` | Starts the specified trial at the nearest idle Tempering Anvil within 8 blocks and 3 blocks vertically. If none is available, places an anvil two blocks ahead of the target if that space is empty. |
| `/hw hunter setalpha [target] <true\|false>` | Grants the Tempering Anvil Alpha Trial victory flag (`true`, promoting to Tier 3 and unlocking Tier 4 weapons / Grand Silver Inquisitor title). Setting `false` is rejected (no manual demotion). |
| `/hw hunter startalpha [target]` | Starts a debug Hunter Alpha Trial at a nearby Tempering Anvil (placing one in air 2 blocks ahead if needed). Leaves pre-existing offerings untouched. |
| `/hw hunter givegear [target] <tier 0..4> <level 0..8>` | Gives a full set of Silver Sword, Hunter Crossbow, and 4 Silverhide Armor pieces at the specified tier and tempering level (armor caps at Tier 3). |
| `/hw hunter givemats [target]` | Gives a testing bundle of Silver Ingots, Werewolf Pelts, Wolfsbane, Wolf Fangs, Eclipse Silver Cores, Lunar Quench Dust, Repair Kits, Moonbane Pearls, Alpha Badge, Nether Stars, Diamonds, and skill catalysts. |
| `/hw hunter status [target]` | Prints Hunter path toggle, oath/active status, tier, Alpha flag, skill levels, cleared trials, siege wins, reputation, permanent villager/warden discounts, cooldowns, and no-cooldown state. |

## Werewolf command reference (`/howlingwerewolf werewolf` or `/hw werewolf`)

Every `/hw werewolf ...` command below also works with `/howlingwerewolf werewolf ...`.

| Command | Behavior and notes |
|---|---|
| `/hw werewolf infect <target>` | Places the target in the infected-human stage, schedules awakening for a later night, and removes existing summoned spirit wolves. |
| `/hw werewolf awaken <target>` | Awakens immediately, clears infection, and enters normal Werewolf form. |
| `/hw werewolf cure <target>` | Clears werewolf identity, infection, form, progression, skills, abilities, cooldowns, and spirit wolves. Its current result matches `reset`, but it remains as the administrator-facing cure action. |
| `/hw werewolf transform <target> [state]` | Omitting `state` toggles transformation; `true` enters normal Werewolf form and `false` returns to human form. The command clears the full-moon lock. |
| `/hw werewolf setlevel <target> <level>` | Sets werewolf level and resets experience within that level. Syntax accepts 1–25, but the value cannot exceed the configured server maximum. |
| `/hw werewolf addxp <target> <amount>` | Adds 1–100000 raw werewolf experience and can trigger level-ups. The normal experience multiplier is not applied. |
| `/hw werewolf setskillpoints <target> <amount>` | Sets currently available ability points to 0–100; it does not add a delta. |
| `/hw werewolf settreepoints <target> <amount>` | Sets currently available talent points to 0–100; it does not add a delta. |
| `/hw werewolf settree <target> <skill> <rank>` | Sets a talent rank without spending points. Rank `0` clears it, and the value cannot exceed that talent's maximum. |
| `/hw werewolf setability <target> <ability> <unlocked>` | Unlocks or removes an ability without spending points. Removing Quadruped form exits that form. |
| `/hw werewolf settrial <target> <stage>` | Sets realm trial progress from 0 to 3 and updates the title. Grants no points or advancements. |
| `/hw werewolf unlockalpha <target> [state]` | Unlocks Alpha in one command, for testing. Omitted or `true` makes the target a werewolf with Beast form and the Alpha companion slots permanently unlocked; `false` removes the unlock and leaves Beast form. Gives no badge or trial rewards. |
| `/hw werewolf resettree <target>` | Clears all talent ranks while retaining identity, level, and abilities. |
| `/hw werewolf resetabilities <target>` | Clears all abilities while retaining identity, level, and talents. |
| `/hw werewolf reset <target>` | Restores all werewolf data to new-player defaults. |
| `/hw werewolf forcemoon <target> <state>` | `true` forces and locks Werewolf form; `false` only removes the lock and neither returns to human form nor grants the bloodline to an ordinary human. |
| `/hw werewolf setinstinct <target> <value>` | Set Instinct to 0–100, including fractions. Clears the current duration, protection and combat timers. The target must be a living, non-spectating werewolf and must be transformed to set 100. |
| `/hw werewolf nocooldown [target] [state]` | Debug no-cooldown mode (CD = 0). Toggles for the executing player when omitted, toggles for `<target>`, or sets `true`/`false` explicitly. Enabling immediately clears all active ability cooldowns and sets future active ability cooldowns to 0 for debugging. |
| `/hw werewolf status [target]` | Shows identity, infection, form, Alpha state, realm trial stage, title, level, experience, available points, no-cooldown flag, dimension and persistent-mirror state. Output is always in English. Werewolves also see Instinct, stage, time remaining, current gain and the duration for their form. The console must specify a target. |

## Talent IDs and maximum ranks

| ID | Maximum rank | ID | Maximum rank |
|---|---:|---|---:|
| `damage` | 6 | `moon_rend` | 3 |
| `defense` | 5 | `speed` | 5 |
| `resistance` | 5 | `regeneration` | 5 |
| `jump` | 3 | `knockback_resistance` | 2 |
| `fall_resistance` | 2 | `lifesteal` | 3 |
| `satiety` | 3 | `claw_efficiency` | 3 |
| `hunting_mastery` | 2 | `pack_oath` | 3 |

## Ability IDs

`night_vision`, `summon_wolf_spirit`, `quadruped_form`, `moonblood_surge`, `armored_instinct`, `hard_life`, `empty_claw_slot`, `long_claws`, `tool_claws`, `fire_claws`, and `bloody_bite`.

## Status diagnostics

The `persistedMirror` field reported by `/hw werewolf status [target]` means:

- `match` means live data and the recovery mirror agree. The comparison skips the totem XP timer and Instinct, which advance between saves.
- `DIFF`: the snapshots differ; inspect saving, dimension changes, or synchronization.
- `missing`: no persistent recovery mirror was found yet.

## Common test flow

```mcfunction
/hw werewolf awaken @s
/hw werewolf setlevel @s 20
/hw werewolf settreepoints @s 50
/hw werewolf setskillpoints @s 30
/hw werewolf settree @s damage 6
/hw werewolf unlockalpha @s
/hw werewolf setability @s quadruped_form true
/hw werewolf status @s
/hw werewolf reset @s
```
