# Combat and progression

[简体中文](PROGRESSION-zh.md) · [Back to README](../README.md)

These values apply to Howling Werewolf 1.6.5 on NeoForge 26.1.2. The K progression screen shows your level, ranks and skill bonuses. The server sets the claw multiplier in [the common configuration](CONFIG.md#gameplay-gameplay).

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

## Visual feedback

Enhanced empty-hand hits leave alternating claw arcs. Long Claws widen the arc, Fire Claws light its edge, and Moonblood Surge and critical hits change its color and sparks. Set the visual style to Classic for the original attack presentation. [Client effect settings](CONFIG.md#skill-effects-effects)

## Alpha Werewolf Badge

A compatible Curios installation lets you equip the Alpha Werewolf Badge in a Charm slot. It grants the same experience and revival effects as a badge in the hotbar. The server’s [badge setting](CONFIG.md#gameplay-gameplay) controls whether revival consumes it.
