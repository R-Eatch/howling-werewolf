# Alpha Trial: the numbers

[简体中文](ALPHA-TRIAL-zh.md) · [Back to README](../README.md)

This page lists the exact numbers, rules, and author's strategy guide for Howling Werewolf 1.8.6 across all five maintained editions (`main` uses the NeoForge 1.21.1 source baseline).

Damage below is the mob's attack attribute. Vanilla also scales mob damage to players by game difficulty: about half plus 1 on Easy, unchanged on Normal and ×1.5 on Hard.

## Pre-Alpha realm trials

Before starting the Alpha Trial, a challenger must clear three linear realm trials at the five Moon-Oath altars in the Overworld at night (non-Peaceful, any transformed form, single player within the 18-block ward; companions may join; once started, trials advance by game ticks and continue even if dawn arrives). Players who already defeated Alpha in an older save keep the **Alpha** title and may replay the Alpha Trial directly at level 15.

| Trial | Level | Offerings (Center + 4 unordered outer) | Wave HP / Pool | Wave 3 Boss (no regen, permanent colored nametag) | First-clear reward & title |
|---|---:|---|---|---|---|
| **Forest Hunt** (Overworld) | 5+ | Moonbane Pearl + Bone, Diamond, Iron Ingot, Dirt | 1.00× HP Overworld mobs | **Timbergray Stalker** (15% natural DR, HP 70/90/115, Atk 4/5/6.5) | `+1` SP, `+1` TP, **Gamma** |
| **Cinder Blood** (Nether) | 10+ | Moonbane Pearl + Netherrack, Blaze Rod, Glowstone Dust, Nether Quartz | 1.25× HP Nether mobs (lower Blaze weight) | **Blazefang Ravager** (30% natural DR, Fire Immune, HP 175/220/275, Atk 7.0/8.4/10.5) | `+2` SP, `+1` TP, **Beta** |
| **Silver Eclipse** (End) | 15+ | Moonbane Pearl + Ender Pearl, End Rod, Chorus Fruit, End Stone | 1.50× HP End mobs (lower Shulker weight) + Hunter reinforcements (45 HP) | **Silver-Oath Moonwarden Captain** (25% natural DR, full Silverhide + Silver Sword + Crossbow, HP 368/450/550, Base Atk 7.5/9.25/11.5 in v1.8.0; 220/270/330 HP & 6.5/8.0/10.0 Atk in v1.7.0) | `+3` SP, `+2` TP, **Prime** (unlocks Alpha Trial) |

- **Wave schedule**: A sky orb hovers above the central altar and spawns 4–7 glowing, loot-free, XP-free foes strictly at **10 s, 30 s, and 60 s** (`200 / 600 / 1200` ticks). All foes from all three waves plus the Wave 3 boss must be defeated.
- **Replay & failure**: Cleared realm trials can be replayed with no extra point rewards. Dying, leaving the ward, breaking an altar, or switching to Peaceful fails immediately and consumes all 5 offerings.

## Alpha Trial starting conditions

| Condition | Value |
|---|---|
| Dimension | Overworld |
| Time | Night, ticks 13000–22999 of the day (continues if dawn arrives after ignition) |
| Prerequisites | Werewolf level 15 or higher, and all three realm trials cleared (legacy Alpha winners may replay at level 15) |
| Form | Normal Werewolf form (not Quadruped Wolf or Beast) |
| Players | No other player within the 18-block barrier radius |
| Altars | Alpha Werewolf Badge on the central altar; 1 Moonbane Pearl on each of the four altars 3 blocks away to the north, south, east and west; all five at the same height |
| Game difficulty | Not Peaceful |

## Phases

| Phase | Value |
|---|---|
| Ritual start-up | 12 seconds |
| Barrier | Centred on the central altar, 18 blocks horizontal radius. The challenger is pushed back near the edge, other players are pushed out, and trial mobs are pulled back in. |
| Phase 1 | 7 Silver-Oath Watchers appear 8 blocks out. Killing all of them starts phase 2. |
| Phase 2 | The Moon-Crowned Alpha Werewolf |

## Failure

Any of the following ends the trial at once:

- the challenger goes offline, dies or leaves the dimension;
- the challenger is more than 18.5 blocks from the central altar;
- any of the five altars is broken;
- the game difficulty is set to Peaceful.

On defeat or interruption after starting, the Alpha Werewolf Badge drops beside the central altar and the four Moonbane Pearls are consumed. If the game rejects a required Watcher or the Alpha during spawning, the altar returns the badge and all four pearls. Either outcome removes this trial's remaining opponents.

## Silver-Oath Watchers

| Attribute | Value |
|---|---|
| Count | 7 |
| Health | 30 |
| Armor | 4 |
| Base attack | 3, holding a Silver Sword (iron-sword tier) |
| Movement speed | 0.27 |
| Permanent effects | Strength I, Speed I, Regeneration I, Resistance I, Glowing |
| On hitting a transformed werewolf | Slowness I and Mining Fatigue I for 10 seconds; the Silver Sword also deals ×1.3 damage by default (configurable via `hunter.silverWeaponWerewolfMultiplier`) and applies Weakness II for 5 seconds |
| Drops | 1 Wolfsbane, plus a 50% chance of 1 more; no normal loot, and the Silver Sword never drops |

## Moon-Crowned Alpha Werewolf

| Attribute | Easy | Normal | Hard |
|---|---:|---:|---:|
| Maximum health | 300 | 400 | 400 |
| Attack | 19 | 21 | 25 |
| Revival | None | Back to 20% (80) | Back to 42% (168) |

| Shared attribute | Value |
|---|---|
| Armor | 10 |
| Knockback resistance | 0.70 |
| Movement speed | 0.31 |
| Follow range | 48 blocks |
| Permanent effects | Strength I (II after revival), Speed I |
| Natural healing | 4 health every 2.5 seconds |
| Damage interval | At least 10 ticks between two hits that hurt it (`alphaTrialDamageFrequencyLimitTicks`) |
| Vehicles (since v1.8.0) | Cannot ride boats, minecarts, or other vehicles (automatically dismounts if seated) |
| Drops | No loot; rewards go straight to the challenger |

> **Hunter Alpha Trial (v1.8.0)**: Tier 3 Silver-Oath Hunters also challenge this same Alpha Werewolf directly on a **Silver-Oath Tempering Anvil** (`4 Eclipse Silver Cores + 1 Alpha Werewolf Badge`) to unlock Tier 4 Sovereign Eclipse weapons. See [Hunter Gear, Forging & Trials](HUNTER-GEAR-TRIALS.md#tempering-anvil-alpha-trial-tier-3-endgame).

### Moves

| Move | Value |
|---|---|
| Melee | Tries a melee attack every 2 seconds, reaching 2 blocks further than a normal mob. |
| Prowl (before revival) | After a melee hit lands, a 25% chance to back off for 6 seconds while still facing you, with Speed III for the first 3 seconds. |
| Blink Step | 1-second warning, then it teleports 2 blocks behind you and hits for attack ×1.25, with Slowness I for 10 seconds. About every 20 seconds, or every 15 seconds after revival. |
| Summon | A 5-second channel during which it neither moves nor attacks, then 4 werewolves appear around it. It summons once when the Alpha phase starts and then every 45 seconds, counted from the start of each channel. Dropping to 50% health and reviving each add one extra summon, which still waits for the 45-second cooldown. |
| Revival (Normal, Hard) | The first fatal hit is cancelled and health returns to the share in the table above. It gains Regeneration II and Resistance I for 60 seconds, Strength rises to II, the Blink Step cooldown drops to 15 seconds, it stops prowling, and it adds one summon. |

### Summoned werewolves

| Attribute | Easy / Normal | Hard |
|---|---:|---:|
| Health | 40 | 40 |
| Attack | 6 | 9 |

- Movement speed 0.30, knockback resistance 0.20.
- Permanent Strength I, Speed I and Glowing; Resistance I for their first 30 seconds.
- They take ×0.9 damage (except damage that bypasses invulnerability).
- Their hits apply Hunger II for 15 seconds and Poison II for 5 seconds.
- They attack any player but never infect; killing them gives no vanilla experience and no loot.
- They are removed when the trial fails; any still standing after the Alpha falls stay in the world.

## Rewards

| Result | Reward |
|---|---|
| First victory (any difficulty) | Beast Form unlocked for good, plus 1 Werewolf Potion, 1 Moonbane Pearl and 1 Alpha Werewolf Badge |
| Repeat victory: Easy / Normal | 1 Moonbane Pearl |
| Repeat victory: Hard | 2 Moonbane Pearls, 1 Skill Point and 1 Skill-tree Point |

With a full inventory, rewards drop at the challenger's feet. Resetting your progression clears the extra points from Hard victories; see [levels and skills](PROGRESSION.md#reset).

## Author's strategy guide

The Alpha Trial opens at werewolf **level 15** after clearing all three realm trials (legacy saves that already defeated Alpha can still replay at level 15), and because Beast Form is a powerful reward, the challenge is demanding. Your first victory on any difficulty unlocks Beast Form.

### Reading the Alpha's moves

1. **Melee attacks:** Hits targets within extended reach.
2. **Summoning:** Periodically calls minions that inflict negative effects; extra summons are queued at 50% health and after revival. The Alpha pauses while channeling, creating an opening, though existing minions still need attention.
3. **Blink Step:** Teleports behind you and attempts a heavy burst strike with Slowness I. Keep health in reserve for this hit.
4. **Prowling:** Occurs only before revival (25% chance after each landed melee hit) and creates breathing room.
5. **Revival:** Occurs only on Normal and Hard. Once revived, the Alpha stops prowling and hits harder, making the final phase relentless.

### Easy and Normal: recommended levels and build

Consider reaching **level 15 on Easy** or **level 18 on Normal** before attempting the trial:

- **Skill tree:** Max out Claw Damage, Moonrend Claws, Natural Defense, Regeneration, and Lifesteal. Raise Speed, Knockback Resistance, Resistance, and Claw Efficiency as far as you can.
- **Skills:** Learn Night Vision, Moonblood Surge, Bloody Bite, Empty Claw, and Long Claws.

### Hard: recommended at level 20

The following approach also works on Easy and Normal:

1. **Watcher phase:** Use Long Claws' area damage while kiting around the group to avoid being surrounded.
2. **Open against the Alpha:** Apply Weakness II with Bloody Bite, then burst during the debuff (aim to remove roughly one fifth to one quarter of its health).
3. **Follow with Moonblood Surge:** Trigger Moonblood Surge as the bite's debuff nears expiry. Use its healing, absorption, and resistance to keep pushing and try to finish the fight during the buff.
4. **Stabilize for the next opening:** If the boss survives, recover and kite until Bloody Bite returns, then reapply Weakness II. Falling critical hits grant vanilla's **1.5×** multiplier to base melee damage.

Keeping other attackable creatures in the arena lets you top up via Lifesteal. Golden Apples, Totems of Undying, and Alpha Werewolf Badges (in the hotbar, while transformed) provide extra margin for error.

### Cheese strategies

These skip part of the intended challenge, but are documented for players who want them:

- **Unlock the form first:** Defeat the Alpha on Easy, then use Beast Form for Normal or Hard attempts.
- **Two-block shelter:** Fight beneath a shelter with only two blocks of vertical clearance (similar to an Enderman shelter), adjusted around the Alpha's blink positions.
- **Boats no longer work (since v1.8.0):** The Alpha Werewolf can no longer ride boats, minecarts, or other vehicles and immediately dismounts if somehow seated.
- **Adjust the configuration:** Optional settings such as preserving a badge on revival can substantially reduce trial difficulty for relaxed runs or practice.
