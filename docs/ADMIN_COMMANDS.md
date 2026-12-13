# Howling Werewolf Administrator Command Guide

[简体中文](ADMIN_COMMANDS-zh.md)

This guide applies to Howling Werewolf `1.6.8` for Minecraft 1.21.1 / Fabric Loader 0.16.14 / Fabric API 0.116.4+1.21.1. These commands are intended for development, acceptance testing, server administration, and save diagnostics. Use the same version on the server and client (protocol 34). Commands that change a player’s form also trigger the corresponding client animation.

## Requirements

- The root command is `/werewolf`.
- All players can run `/werewolf status` for themselves. Giving a target or changing data requires permission level 2, normally an operator, a command block or a single-player world with cheats enabled.
- `<target>` must resolve to one online player. A player name or a single-target selector such as `@s` or `@p` can be used.
- `true` enables a state and `false` disables it.
- State-changing commands run on the server, refresh the affected attributes and synchronize the result to the client.
- `settree` and `setability` provide completion suggestions for valid IDs.

## Command reference

| Command | Behavior and notes |
|---|---|
| `/werewolf infect <target>` | Places the target in the infected-human stage, schedules awakening for a later night, and removes existing summoned spirit wolves. |
| `/werewolf awaken <target>` | Awakens immediately, clears infection, and enters normal Werewolf form. |
| `/werewolf cure <target>` | Clears werewolf identity, infection, form, progression, skills, abilities, cooldowns, and spirit wolves. Its current result matches `reset`, but it remains as the administrator-facing cure action. |
| `/werewolf transform <target> [state]` | Omitting `state` toggles transformation; `true` enters normal Werewolf form and `false` returns to human form. The command clears the full-moon lock. |
| `/werewolf setlevel <target> <level>` | Sets werewolf level and resets experience within that level. Syntax accepts 1–25, but the value cannot exceed the configured server maximum. |
| `/werewolf addxp <target> <amount>` | Adds 1–100000 raw werewolf experience and can trigger level-ups. The normal experience multiplier is not applied. |
| `/werewolf setskillpoints <target> <amount>` | Sets currently available ability points to 0–100; it does not add a delta. |
| `/werewolf settreepoints <target> <amount>` | Sets currently available skill-tree points to 0–100; it does not add a delta. |
| `/werewolf settree <target> <skill> <rank>` | Sets a skill-tree rank without spending points. Rank `0` clears it, and the value cannot exceed that skill's maximum. |
| `/werewolf setability <target> <ability> <unlocked>` | Unlocks or removes an ability without spending points. Removing Quadruped form exits that form. |
| `/werewolf settrial <target> <stage>` | Sets realm trial progress from 0 to 3 and updates the title. Grants no points or advancements. |
| `/werewolf unlockalpha <target> [state]` | Unlocks Alpha in one command, for testing. Omitted or `true` makes the target a werewolf with Beast form and the Alpha companion slots permanently unlocked; `false` removes the unlock and leaves Beast form. Gives no badge or trial rewards. |
| `/werewolf resettree <target>` | Clears all skill-tree ranks while retaining identity, level, and abilities. |
| `/werewolf resetabilities <target>` | Clears all abilities while retaining identity, level, and the skill tree. |
| `/werewolf reset <target>` | Restores all werewolf data to new-player defaults. |
| `/werewolf forcemoon <target> <state>` | `true` forces and locks Werewolf form; `false` only removes the lock and neither returns to human form nor grants the bloodline to an ordinary human. |
| `/werewolf setinstinct <target> <value>` | Set Instinct to 0–100, including fractions. Clears the current duration, protection and combat timers. The target must be a living, non-spectating werewolf and must be transformed to set 100. |
| `/werewolf status [target]` | Shows identity, infection, form, Alpha state, realm trial stage, title, level, experience, available points, dimension and persistent-mirror state. Output is always in English. Werewolves also see Instinct, stage, time remaining, current gain and the duration for their form. The console must specify a target. |

## Skill-tree IDs and maximum ranks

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

The `persistedMirror` field reported by `/werewolf status [target]` means:

- `match` means live data and the recovery mirror agree. The comparison skips the totem XP timer and Instinct, which advance between saves.
- `DIFF`: the snapshots differ; inspect saving, dimension changes, or synchronization.
- `missing`: no persistent recovery mirror was found yet.

## Testing Instinct

Transform and leave a hotbar slot empty. **A full hotbar drops the entire stack in slot 2 during a Feral attack.** Go Feral in an open area without targets and check that you run and change direction on your own. Then place a cow 18 blocks to one side with a clear line of sight. Check that your view turns toward it and you close the gap before striking. If your food and health bars have room, check that the kill restores 1 food point and 2 health points.

```mcfunction
/werewolf setinstinct @s 40
/werewolf setinstinct @s 70
/werewolf status
/werewolf setinstinct @s 100
/werewolf setinstinct @s 0
```

Run each command separately to see Restless, Bloodlust, English status output, Feral and a full reset. Wait 15 seconds after setting 100 to check that Instinct falls to 30 and protection begins. Use `/werewolf unlockalpha @s` to unlock Beast Form. Press H while transformed and set 100 again. Primal Fury also lasts 15 seconds and leaves you in control.

## Common test flow

```mcfunction
/werewolf awaken @s
/werewolf setlevel @s 20
/werewolf settreepoints @s 50
/werewolf setskillpoints @s 30
/werewolf settree @s damage 6
/werewolf unlockalpha @s
/werewolf setability @s quadruped_form true
/werewolf status @s
/werewolf reset @s
```
