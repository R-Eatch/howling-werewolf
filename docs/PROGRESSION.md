# Levels, talents and skills: the numbers

[简体中文](PROGRESSION-zh.md) · [Back to README](../README.md)

These values apply to Howling Werewolf 1.8.6 across all five maintained editions (`main` uses the NeoForge 1.21.1 source baseline). The default maximum level is 20 and can be raised to 25 in the [configuration](CONFIG.md); levels 21–25 exist only after raising it. The `K` progression screen shows your level, ranks and skill bonuses.

## Experience sources

| Source | Experience |
|---|---|
| Killing a mob while transformed | Target's maximum health × 50%, rounded up, at least 1; 60% with Hunting Mastery rank 1 and 75% with rank 2. Players and armor stands give none. |
| Alpha Werewolf Badge in the hotbar (or Curios Charm / Trinkets Necklace slot) | 5 per minute by default (configurable via `gameplay.alphaBadgeExperiencePerMinute`, `0` disables), also in human form; scaled only by `werewolfExperienceGainMultiplier`. |

Hunting experience is scaled by `0.7×` (preserving fractional remainders) and then multiplied by `werewolfExperienceGainMultiplier` (`1.0` by default). Administrator XP commands ignore the multiplier. No experience builds up once you reach the level cap.

**Example: killing a single Zombie (`maxHealth = 20`)** on a normal night with default `werewolfExperienceGainMultiplier = 1.0`:

| Hunting Mastery rank | Base value (`ceil(20 × ratio)`) | Effective XP after `0.7×` | Fractional remainder behavior |
|---|---:|---:|---|
| Rank `0` (`50%`) | `10` | **`7`** | No remainder |
| Rank `1` (`60%`) | `12` | **`8.4`** | Grants `8` XP immediately and stores `0.4` (5 kills = `42` XP total) |
| Rank `2` (`75%`) | `15` | **`10.5`** | 1st kill grants `10` XP (`0.5` stored); 2nd kill grants `11` XP (`21` XP total) |

*(On an Overworld full-moon night with Full Moon's Might enabled, these values are further multiplied by `1.5` → `10.5` / `12.6` / `15.75` XP.)*

## Levels

- Going from level L to L+1 takes `25 × (2L + 1)` experience.
- Level 1 gives 2 Skill Points and 5 Talent Points; each further level adds 1 Skill Point and 2 Talent Points.

| Level | Total XP | To next level | Skill Points (total) | Talent Points (total) |
|---|---:|---:|---:|---:|
| 1 | 0 | 75 | 2 | 5 |
| 2 | 75 | 125 | 3 | 7 |
| 3 | 200 | 175 | 4 | 9 |
| 4 | 375 | 225 | 5 | 11 |
| 5 | 600 | 275 | 6 | 13 |
| 6 | 875 | 325 | 7 | 15 |
| 7 | 1200 | 375 | 8 | 17 |
| 8 | 1575 | 425 | 9 | 19 |
| 9 | 2000 | 475 | 10 | 21 |
| 10 | 2475 | 525 | 11 | 23 |
| 11 | 3000 | 575 | 12 | 25 |
| 12 | 3575 | 625 | 13 | 27 |
| 13 | 4200 | 675 | 14 | 29 |
| 14 | 4875 | 725 | 15 | 31 |
| 15 | 5600 | 775 | 16 | 33 |
| 16 | 6375 | 825 | 17 | 35 |
| 17 | 7200 | 875 | 18 | 37 |
| 18 | 8075 | 925 | 19 | 39 |
| 19 | 9000 | 975 | 20 | 41 |
| 20 | 9975 | 1025 | 21 | 43 |
| 21 | 11000 | 1075 | 22 | 45 |
| 22 | 12075 | 1125 | 23 | 47 |
| 23 | 13200 | 1175 | 24 | 49 |
| 24 | 14375 | 1225 | 25 | 51 |
| 25 | 15600 | 1275 | 26 | 53 |

The "To next level" column no longer applies once you are at the current level cap. Clearing the three realm trials for the first time grants an extra `+6` Skill Points and `+4` Talent Points (`+1/+1`, `+2/+1`, `+3/+2`), bringing a level-20 werewolf to `27/33` Skill Points and `47/50` Talent Points. Each repeat Alpha Trial victory on Hard gives 1 extra Skill Point and 1 extra Talent Point (3 Hard clears max out all talents at level 20; 6 max out all 14 skills as well).

## Talents

There are 14 talents and 50 Talent Points are required to max them all; level 20 gives 43 by default. Unless noted otherwise, the effects apply only while transformed.

| Talent | Max rank | Per rank |
|---|---:|---|
| Claw Damage | 6 | Claw damage +30% (multiplies base claw damage; 2.8× at max rank). |
| Moonrend Claws | 3 | Claw attacks deal extra damage equal to 0.6% of the target's maximum health (1.8% at max rank). |
| Natural Defense | 5 | Natural damage reduction +8%. |
| Speed | 5 | Movement speed +0.02 (a player's base speed is 0.1). |
| Resistance | 5 | Ranks 1–3: clear Weakness, Poison and Slowness; rank 4: also Mining Fatigue and Blindness; rank 5: also Wither and Darkness. |
| Regeneration | 5 | Heals 0.5 health every 2.5 seconds. |
| Enhanced Jump | 3 | Jump height +1.2 blocks (about 1.25 blocks base). |
| Knockback Resistance | 2 | Knockback resistance +50%; max rank removes knockback entirely. |
| Landing Control | 2 | Rank 1 halves fall damage; rank 2 removes it. |
| Lifesteal | 3 | Heals 10% / 15% / 20% of final melee damage, up to maximum health. Long Claws splash and Bloody Bite do not trigger it. |
| Satiety | 3 | Lowers transformed hunger use from 1.5× to 1.33× / 1.16× / 1.0×. |
| Claw Efficiency | 3 | Empty-hand block and entity reach +0.8 blocks, and claw kills gain 1 level of Looting. |
| Hunting Mastery | 2 | Kill experience rises from 50% of the target's maximum health to 60% / 75%. |
| Pack Oath | 3 | Unlocks recruitment; a companion's highest tier equals your Pack Oath rank. Before the Alpha Trial you can keep 1 companion; afterwards you get as many as your rank (up to 3). Companion stats are in the [companion guide](COMPANIONS.md). |

**Extra damage taken while transformed**: fire damage ×1.5; hits from an enemy holding a silver weapon ×1.3 by default (configurable via `hunter.silverWeaponWerewolfMultiplier`), plus Weakness II for 5 seconds.

**Natural Defense & Max-Level Beast Immunity**: Natural damage reduction is `(level × 2% + Natural Defense × 8%)`, multiplied by `×1.25` in Beast Form and capped at `90%` outside Beast Form (or `99%` in Beast Form when not yet max-immune). Reaching **both** `level >= maxLevel` (default `20`) **and** `Natural Defense = 5` in Beast Form grants **100% immunity**, canceling incoming non-Void damage (including `/kill`). **Out-of-world Void (`FELL_OUT_OF_WORLD`)** and **Tier 4 Hunter Silver Sword Eclipse Void strikes** pass through at **50% natural DR** (and Silver hits still apply Weakness II unless cleared by `Resistance ≥ 1`).

## Skills

Skills are unlocked with Skill Points, once each; unlocking all 14 skills takes 33 points. Beast Form costs no points and is unlocked by the first Alpha Trial victory.

| Skill | Cost | Key | Numbers |
|---|---:|---|---|
| Night Vision | 1 | V | Toggleable automatic Night Vision while transformed. |
| Summon Wolf Spirits | 3 | N | Summons 5 wolf spirits that follow and assist you for 4 minutes; 120-second cooldown. |
| Wildstride Form | 4 | G | Switches between normal Werewolf and Quadruped Wolf. As a Quadruped Wolf, speed and jumping rise sharply, attack damage drops slightly, and no equipment can be worn. |
| Moonblood Surge | 3 | R | Regeneration III for 45 s, Absorption IV for 60 s, decaying Resistance (III for 10 s → II for 15 s → I for 35 s), and Strength II / Speed II / Jump Boost I / Fire Resistance for 90 s. Afterwards: Weakness II, Mining Fatigue III and Slowness I for 60 s. 4-minute cooldown. |
| Armored Instinct | 2 | — | Lets you wear armor and elytra in normal Werewolf form only. Each piece with an armor value: natural reduction −25%, movement and jump bonuses −17.5%; zero-armor pieces such as elytra do not count. |
| Hard Life | 2 | — | Lets you eat non-meat food while transformed. |
| Empty Claw | 1 | — | Keeps one hotbar slot empty. |
| Long Claws | 2 | — | Empty-hand attacks deal half damage to nearby enemies. Can be switched on the Abilities page. |
| Tool Claws | 2 | — | While transformed and empty-handed, your claws work like iron pickaxes, axes and shovels and can harvest iron-tier blocks. Can be switched on the Abilities page. |
| Fire Claws | 2 | — | Transformed empty-hand attacks work like Fire Aspect II (8 seconds of fire). Can be switched on the Abilities page. |
| Bloody Bite | 3 | B | Bites the aimed target for 1.8× your current claw damage and applies Weakness II, Slowness III, Hunger I and Poison I for 15 seconds each; 60-second cooldown. |
| Feral Leap | 3 | Z | Press `Z` to aim a landing marker, left-click to leap, or right-click to cancel. Max horizontal range: 25 / 30 / 27 blocks (biped / quadruped / Beast). Grants Speed I for 5 s on landing. Biped (3-block radius, base damage 7) and Beast (4-block radius, base damage 10, plus knockback) deal area damage scaled by Claw Damage; Quadruped applies Slowness. Shared 15-second cooldown. |
| Scent Tracking | 2 | X / Shift+X | While transformed, sweep an outward scent wave that reveals creatures with sudden particle bursts and glowing outlines: **Wild Winds** senses disposition within 32 blocks, while **Marked Quarry** remembers a watched creature's scent and tracks its kind within 64 blocks. Quadruped Wolf gains +25% range (40 / 80 blocks); Overworld full-moon nights add +20% and rain reduces range by 25%. Shift+X shifts focus. Lasts 12 seconds with a 40-second cooldown. |
| Seismic Howl | 3 | Y (transformed) | Releases a radial shockwave howl that knocks back eligible line-of-sight targets (respecting PvP rules and knockback resistance): radius `6 / 5 / 8` blocks and strength `1.15 / 0.85 / 1.55` for Werewolf / Quadruped / Beast. 20-second cooldown. |

## Reset

- Requires level 6 or higher and costs 5 levels.
- Clears every talent rank and unlocked skill, and points are handed out again for the new level.
- Realm trial progress, title, and extra points from realm trials or Hard Alpha Trial victories are cleared too (prior Alpha defeat / Beast Form unlock is preserved).
- Companions and their belongings are kept.

## Claw damage

You need an empty main hand to use claws in Werewolf, Quadruped Wolf or Beast form. The server can tune claw damage via `werewolfClawDamageMultiplier` in [the common configuration](CONFIG.md#gameplay-gameplay) (default `1.0`, range `0.1–10.0`).

| Component | Calculation |
|---|---|
| Empty-hand attack attribute | `(4 + floor(level / 5)) × (1 + 0.30 × Claw Damage rank) × werewolfClawDamageMultiplier` before other attribute modifiers. Vanilla attack recharge, critical hits and the form's melee modifier still apply. |
| Long Claws | Each nearby eligible target receives half of the primary claw's pre-mitigation damage with Moonrend removed. The secondary target applies its own armor and other damage reductions. |
| Bloody Bite | `Current empty-hand attack attribute × form melee modifier × 1.8`. |
| Feral Leap | `7 × Claw Damage skill multiplier × werewolfClawDamageMultiplier` as a normal Werewolf and the same formula with base `10` as a Beast. Quadruped Wolf landings apply Slowness. |
| Moonrend Claws | An additional `0.6% × rank` of the primary target's maximum health, calculated independently of the server claw multiplier. |

It is read again on attack and attribute refresh. Beast void melee inherits the empty-hand attribute before the damage type changes. Holding a weapon removes the claw attribute modifier so weapons are unaffected.

## Instinct

Instinct runs from `0` to `100` (configured under `[instinct]`). With level progress `P = (level − 1) / (effective maximum − 1)` (`0` when the cap is `1`), the effective gain multiplier is `gainMultiplier × (1 − 0.6P)`, multiplied by `0.8` after defeating the Alpha and by `1.5` during Overworld full-moon nights. Recovery rates and stage durations are fixed.

### Gain and recovery

| Condition | Effect |
|---|---|
| Transformed with `7–10` / `4–6` / `0–3` food | `+0.5` / `+1.5` / `+3.0` per second (scaled by gain multiplier) |
| Transformed below `30%` max health | `+0.5` extra per second (scaled by gain multiplier) |
| Damaged by another living entity while transformed | `+4` per hit (scaled by gain multiplier; `2` s minimum interval; resets combat timer) |
| Transformed, out of combat for `5` s, with `11–14` / `15–20` food | `−1` / `−3` per second (dealing or taking damage restarts the timer) |
| Human form | `−5` per second |
| Eating allowed meat | `−20` per serving (disabled while Feral / Primal Fury is active) |

### Stages and bonuses

| Stage | Range / Trigger | Effects |
|---|---|---|
| Composed | `0` to `< 40` | No modifier. |
| Restless | `40` to `< 70` | Visual and audio warning cues only. |
| Bloodlust | `70` to `< 100` | `+10%` melee damage and `+10%` movement speed (multiplicative) while transformed; blocks voluntary reversion to human form unless the Alpha has been defeated (full-moon lock still applies). |
| Feral | Werewolf / Quadruped Wolf at `100` | Lasts **15 s** (Instinct locked at `100`), replacing Bloodlust: **Haste III**, `+10%` melee damage, `+40%` movement speed. Locks form changes and locks active skills until the Alpha is defeated. Locks onto and pursues the nearest visible foe or `#howlingwerewolf:feral_prey` within **24 blocks**, striking empty-handed at full charge within **1.5 blocks** of the target's hitbox (a full 9-slot hotbar drops the stack in slot 2). Each credited mob kill restores **1 food point** (0 saturation) and **2 health (1 heart)**. |
| Primal Fury | Beast Form at `100` | Lasts **15 s** (Instinct locked at `100`). Grants the same **Haste III**, `+10%` melee damage and `+40%` movement speed as Feral while retaining full control, with no kill recovery. |
| Recovery grace | After Feral or Primal Fury ends | Resets Instinct to **30** and blocks gains for **15 s** (counted from the actual end of the episode, including offline) while recovery continues. |

## Full Moon rules and Full Moon's Might

On Overworld full-moon nights (moon phase `0`, `dayTime % 24000` in `13000–22999`), werewolves are forced to transform and—when `[fullMoon] enableFullMoonBuff = true`—transformed players receive fixed **Full Moon's Might** bonuses:

| Effect | Value / Rule |
|---|---|
| Melee damage | `+15%` (multiplicative, stacks multiplicatively with Instinct stages) |
| Movement speed | `+8%` (multiplicative) |
| Extra regeneration | `+0.5` health every `50` ticks (`2.5` s), stacked with the Regeneration skill |
| Hunting XP | `×1.5` (`+50%`) |
| Active skill cooldowns | `×0.8` (`−20%` on Bloody Bite, Moonblood Surge, Feral Leap, Scent Tracking and Summon Wolf Spirits) |
| Scent Tracking range | `+20%` (Overworld full-moon nights) |
| Instinct gain | `×1.5` (Overworld full-moon nights, independent of `enableFullMoonBuff`) |
| Full-moon sleep lock (optional) | When `gameplay.preventWerewolfFullMoonSleep = true`, werewolves cannot sleep in the Overworld from dusk (`dayTime % 24000 >= 12000`) through the full-moon night |

## Visual feedback

With `visualStyle = "enhanced"`, empty-hand hits leave alternating claw arcs shaped by Long Claws, Fire Claws, Moonblood Surge and critical hits; `combatAnimationStyle = "enhanced"` adds third-person alternating claw swings synced to the vanilla first-person swing pace and active-ability poses without changing damage or hit detection. Set either option to `"classic"` for the original presentation. [Client effect settings](CONFIG.md#skill-effects-effects)
