# Combat and progression

[简体中文](PROGRESSION-zh.md) · [Back to README](../README.md)

These values apply to Howling Werewolf 1.8.5 on NeoForge 1.21.1. The K progression screen shows your level, ranks and skill bonuses. Related switches and multipliers live in [the common configuration](CONFIG.md#gameplay-gameplay).

## Seismic Howl

Spend **3 skill points** in the K menu. While transformed, press **Y** or select the goat horn on the Left Alt wheel. The howl pushes visible players and creatures away without direct damage. All forms share a 20-second cooldown, reduced to 16 seconds with the full moon blessing.

| Form | Radius | Base knockback strength |
|---|---:|---:|
| Quadruped | 5 blocks | 0.85 |
| Werewolf | 6 blocks | 1.15 |
| Beast | 8 blocks | 1.55 |

Client setting `visualStyle = "enhanced"` displays a moon sigil and three waves at the cast location. Knockback happens once on cast. Choose `"classic"` for the original gust. The third-person howl pose follows `combatAnimationStyle = "enhanced"` independently.

Terrain and knockback resistance affect displacement. The howl respects server PvP settings and the same ally protections as Feral Leap.

## Claw damage

You need an empty main hand to use claws in Werewolf, Quadruped Wolf or Beast form.

| Component | Calculation |
|---|---|
| Empty-hand attack attribute | `(4 + floor(level / 5)) × (1 + 0.30 × Claw Damage rank) × werewolfClawDamageMultiplier` before other attribute modifiers. Vanilla attack recharge, critical hits and the form's melee modifier still apply. |
| Long Claws | Each nearby eligible target receives half of the primary claw's pre-mitigation damage with Moonrend removed. The secondary target applies its own armor and other damage reductions. |
| Bloody Bite | `Current empty-hand attack attribute × form melee modifier × 1.8`. |
| Feral Leap | `7 × Claw Damage skill multiplier × werewolfClawDamageMultiplier` as a normal Werewolf and the same formula with base `10` as a Beast. Quadruped Wolf landings apply Slowness. |
| Moonrend Claws | An additional `0.6% × rank` of the primary target's maximum health, calculated independently of the server claw multiplier. |

The server multiplier defaults to `1.0` and accepts values from `0.1` to `10.0`. It is read again on attack and attribute refresh. Beast void melee inherits the empty-hand attribute before the damage type changes. Holding a weapon removes the claw attribute modifier.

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
| Recovery grace | After Feral or Primal Fury ends | Resets Instinct to **30** and blocks gains for **15 s** while recovery continues. |

## Full Moon rules and Full Moon's Might

On Overworld full-moon nights (moon phase `0`, `dayTime % 24000` in `13000–22999`), werewolves are forced to transform and—when `[fullMoon] enableFullMoonBuff = true`—transformed players receive fixed **Full Moon's Might** bonuses:

| Effect | Value / Rule |
|---|---|
| Melee damage | `+15%` (multiplicative, stacks multiplicatively with Instinct stages) |
| Movement speed | `+8%` (multiplicative) |
| Extra regeneration | `+0.5` health every `50` ticks (`2.5` s), stacked with the Regeneration skill |
| Hunting XP | `×1.5` (`+50%`) |
| Active skill cooldowns | `×0.8` (`−20%` on Bloody Bite, Moonblood Surge, Feral Leap, Scent Tracking, Seismic Howl and Summon Wolf Spirits) |
| Scent Tracking range | `+20%` (Overworld full-moon nights) |
| Instinct gain | `×1.5` (Overworld full-moon nights, independent of `enableFullMoonBuff`) |
| Full-moon sleep lock (optional) | When `gameplay.preventWerewolfFullMoonSleep = true`, werewolves cannot sleep in the Overworld from dusk (`dayTime % 24000 >= 12000`) through the full-moon night |

## Visual feedback

With `visualStyle = "enhanced"`, empty-hand hits leave alternating claw arcs shaped by Long Claws, Fire Claws, Moonblood Surge and critical hits; `combatAnimationStyle = "enhanced"` adds third-person alternating claw swings synced to the vanilla first-person swing pace and active-ability poses without changing damage or hit detection. Set either option to `"classic"` for the original presentation. [Client effect settings](CONFIG.md#skill-effects-effects)
