# Hunter Gear, Forging & Trials: The Numbers

[简体中文](HUNTER-GEAR-TRIALS-zh.md) · [Silver-Oath Hunter Guide](HUNTER.md) · [Hunting Contracts & Village Sieges](HUNTER-TRIALS-SIEGE.md) · [Back to README](../README.md)

This page lists exact **v1.8.6** stats, forging costs, affix pools, Hunting Contract bosses, and Tempering Anvil Alpha Trial mechanics for the **Silver-Oath Hunter** path. All affix values, forge XP levels, and multipliers can be tuned in `config/howlingwerewolf-common.toml` under `[hunter]`, `[hunter.affixes]`, `[hunter.forgeXp]`, and `[hunter.passives]`.

---

## Silver-Oath Tempering Anvil

- **Crafting**: `3 Silver Ingots` + `2 Wolfsbane` + `1 Anvil` + `3 Iron Ingots` (or purchased from a Rank 1+ Silver-Oath Moonwarden).
- **Independent gear progression**: Every piece of **Silverhide Armor** (4 slots), **Silver Sword**, and **Silver-Oath Crossbow** is tempered and ascended independently.
- **Tier usage gate**: Anyone can use **Tier 0** gear, but **Tier 1–3** gear requires Hunter Tier `1–3`, and **Tier 4** weapons require Tier 3 + **Tempering Anvil Alpha Trial Victory**. Unqualified armor is unequipped automatically; unqualified weapons are capped at `2.0` damage and lose forged bonuses.
- **Tempering rolls per tier**:
  - **Tier 0**: `5` rolls (pick 1 of 3 random eligible affixes) → ascend to Tier 1
  - **Tier 1**: `7` rolls → ascend to Tier 2
  - **Tier 2**: `8` rolls → ascend to Tier 3 (**20 total affixes sealed**)
  - **Tier 3**: `0` rolls (Silverhide Armor is maxed; Weapons can ascend to Tier 4 after defeating the Anvil Alpha Trial)
  - **Tier 4**: `0` rolls (**Sovereign Eclipse** — weapons only)

---

## Base Gear & Durability Scaling

### Silver Sword & Silver-Oath Crossbow (Tiers 0–4)

Both Silver Swords and Hunter Crossbows share a unified base anti-werewolf multiplier (`[hunter].silverWeaponWerewolfMultiplier`, default `1.30×`, range `1.0–3.0×`), scaling cleanly up to `1.45×` at Tier 4 (plus forged affixes). Silver Swords also inflict **Weakness II (5 s)** on transformed werewolves; Hunter Crossbows inflict **Weakness I (2 s, 5 s ICD)** and remain fully compatible with **Multishot** and **Quick Charge**.

| Gear Tier | Name | Sword Base ATK | Sword Base AS | Crossbow Bolt Mult | Crossbow Charge | Unified Anti-Wolf Mult | Innate Held Speed / Lifesteal | Durability (Sword / Xbow) |
|---:|---|---:|---:|---:|---:|---:|---|---:|
| **0** | Initiate | `6.0` | `1.60` | `100%` | `25 ticks` | `1.30×` | — | `250 / 465` |
| **1** | Silver-Oath Hunter | `8.0` | `1.65` | `110%` | `22 ticks` | `1.33×` | — | `650 / 900` |
| **2** | Moonslayer Officer | `10.0` | `1.72` | `122%` | `19 ticks` | `1.36×` | — | `1350 / 1600` |
| **3** | Silver Inquisitor | `12.5` | `1.82` | `135%` | `16 ticks` | `1.40×` | — | `2400 / 2600` |
| **4** | **Sovereign Eclipse** | `16.5` | `1.92` | `155%` | `12 ticks` | `1.45×` | `+18% Speed / +8% Lifesteal` | `4096 / 4096` |

### Tier 4 Sovereign Eclipse Silver Sword Specials

- **Frontal Right-Click Guard Block** (`enableTier4SwordBlock`, default `true`): Hold right-click to raise a cross-body parry guard (automatically yields when your offhand holds an actively usable item such as food, potions, shields, crossbows, or blocks).
  - Blocks **100%** of normal frontal melee, projectile, and explosive damage with knockback and parry sparks (piercing arrows pierce; axes disable guard for `5 s`, matching vanilla shields).
  - Blocks **55%** of attacker-caused frontal **Void** attacks (such as Beast Mode Void strikes or mirror Tier 4 Void), staggering guard for `1.5 s` on heavy hits (`≥ 10` raw damage).
- **Eclipse Void Edge** (`enableTier4SwordVoidDamage`, default `true`): Melee strikes unleash a follow-up out-of-world **Eclipse Void** slash equal to **10%** of strike damage (**20%** against werewolves, paced at 10 ticks per target), allowing Hunters to counter **Lv.20 Beast Form's 100% physical immunity** and heavily armored foes.

### Silverhide Armor (Tiers 0–3)

Built around raw armor hardness rather than stacked anti-wolf multipliers: **Tier 0** matches Vanilla Iron (`15 DEF`), while a maxed **Tier 3** set reaches roughly **2× Vanilla Netherite** effective tankiness. Each piece also grants `+0.005` base move speed and `1.5%` freezing DR.

| Gear Tier | Total Base DEF (Helm / Chest / Legs / Boots) | Total Base Toughness | Anti-Wolf DR / Piece | Full-Set Bonus DR | Durability Multiplier (vs Iron `15×`) |
|---:|---|---:|---:|---:|---:|
| **0** | `15` (`2 / 6 / 5 / 2`) | `0.0` | `1.5%` | `+4%` (`2%` vs Void) | `1.0×` |
| **1** | `17` (`3 / 6 / 5 / 3`) | `3.0` | `2.0%` | `+4%` (`2%` vs Void) | `2.0×` |
| **2** | `19` (`3 / 7 / 6 / 3`) | `7.0` | `2.5%` | `+4%` (`2%` vs Void) | `3.8×` |
| **3** | `20` (`3 / 8 / 6 / 3`) | `12.0` | `3.0%` | `+4%` (`2%` vs Void) + **Weakness/Poison Immunity + Full-Moon Will** | `6.5×` |

- **Anti-Werewolf DR Cap**: Combined armor-piece and affix anti-werewolf DR is strictly capped at **20%** (`[hunter].hunterArmorWerewolfDrCap`, configurable).

---

## All 18 Selectable Tempering Affixes

Every tempering roll offers 3 random eligible affixes. Each affix pairs with a thematic catalyst (`1×` base at T0–T1, `2×` at T2). Total weapon lifesteal is capped at `15%` (T0–T3) or `20%` (T4).

### Silverhide Armor Pool (6 Affixes, 25 Max Ranks Total)

| Affix | Per Rank | Max Ranks | Catalyst (T0–1 / T2) | Config Key (`hunter.affixes`) |
|---|---:|---:|---|---|
| **Armor** | `+0.25` | `4` | Iron Ingot (`1 / 2`) | `armorPerRank` |
| **Toughness** | `+0.25` | `4` | Obsidian (`1 / 2`) | `toughnessPerRank` |
| **Anti-Wolf DR** | `+0.5%` | `4` | Amethyst Shard (`1 / 2`) | `werewolfDrPerRank` |
| **Max Health** | `+0.50 HP` | `3` | Glistering Melon Slice (`1 / 2`) | `maxHealthPerRank` |
| **Move Speed** | `+1.5%` | `5` | Sugar (`2 / 4`) | `moveSpeedPerRank` |
| **KB Resist** | `+4%` | `5` | Chain (`1 / 2`) | `knockbackResistPerRank` |

### Silver Sword Pool (6 Affixes, 38 Max Ranks Total)

| Affix | Per Rank | Max Ranks | Catalyst (T0–1 / T2) | Config Key (`hunter.affixes`) |
|---|---:|---:|---|---|
| **Attack** | `+0.55` | `8` | Nether Quartz (`2 / 4`) | `swordAttackDamagePerRank` |
| **Attack Speed** | `+0.06` | `6` | Redstone Dust (`2 / 4`) | `swordAttackSpeedPerRank` |
| **Lifesteal** | `+1.5%` | `6` | Spider Eye (`1 / 2`) | `swordLifestealPerRank` |
| **Held Speed** | `+2.0%` | `6` | Feather (`2 / 4`) | `swordHeldSpeedPerRank` |
| **Critical** (`+15% + 5%×rank` crit mult) | `+4.0%` chance | `6` | Blaze Powder (`1 / 2`) | `swordCritPerRank` |
| **Wolf Slayer** | `+2.5%` wolf mult | `6` | Glowstone Dust (`2 / 4`) | `swordWerewolfDmgPerRank` |

### Silver-Oath Crossbow Pool (6 Affixes, 36 Max Ranks Total)

| Affix | Per Rank | Max Ranks | Catalyst (T0–1 / T2) | Config Key (`hunter.affixes`) |
|---|---:|---:|---|---|
| **Bolt Power** | `+5.0%` | `6` | Flint (`2 / 4`) | `crossbowBoltDamagePerRank` |
| **Fast Reload** (`≥ 8t` before Quick Charge) | `-1 tick` | `6` | Redstone Dust (`2 / 4`) | `crossbowReloadSpeedPerRank` |
| **Bolt Drain** | `+1.5%` | `6` | Spider Eye (`1 / 2`) | `crossbowLifestealPerRank` |
| **Held Speed** | `+2.5%` | `6` | Feather (`2 / 4`) | `crossbowHeldSpeedPerRank` |
| **Piercing Crit** (`+15% + 5%×rank` crit mult) | `+4.0%` chance | `6` | Blaze Powder (`1 / 2`) | `crossbowCritPerRank` |
| **Wolfbane Bolt** | `+3.0%` wolf mult | `6` | Glowstone Dust (`2 / 4`) | `crossbowWerewolfDmgPerRank` |

---

## Tempering, Ascension, Reroll & Repair Costs

### Tempering Steps (per roll `s`)

| Gear Tier | Steps | Base Materials (+ Chosen Affix Catalyst) | XP / Roll (`hunter.forgeXp`) |
|---:|---:|---|---:|
| **Tier 0** | `1–5` | Silver Ingots `1+(s-1)/2`, Werewolf Pelts `max(1, (s+1)/2)`, Wolfsbane `2+s/2` | `1 Lv` |
| **Tier 1** | `1–7` | Silver Ingots `1+(s+1)/2`, Werewolf Pelts `1+s/2`, Wolfsbane `1+(s+1)/2`, Wolf Fangs `1` (steps 4–5) / `2` (steps 6–7) | `2 Lv` |
| **Tier 2** | `1–8` | Silver Ingots `2+s/2`, Wolfsbane `2+s/2` (steps 1–5), Wolf Fangs `1+s/3`, Diamonds `1` (steps 4–6) / `2` (steps 7–8), Moonbane Pearl `1` (steps 6–8) | `3 Lv` |

### Ascension Costs (Fully Repairs Piece & Upgrades Texture)

| Ascension | Required Hunter Rank | Materials | XP (`hunter.forgeXp`) |
|---|---|---|---:|
| **Tier 0 → 1** | Tier 1 | 4 Silver Ingots, 4 Werewolf Pelts, 6 Wolfsbane | `6 Lv` |
| **Tier 1 → 2** | Tier 2 | 7 Silver Ingots, 6 Wolfsbane, 4 Wolf Fangs, 2 Diamonds, 1 Moonbane Pearl | `12 Lv` |
| **Tier 2 → 3** | Tier 3 | 11 Silver Ingots, 6 Wolf Fangs, 4 Diamonds, 2 Moonbane Pearls, **2 Eclipse Silver Cores** | `18 Lv` |
| **Tier 3 → 4** *(Weapons only)* | Tier 3 + **Anvil Alpha Trial Victory** | **4 Eclipse Silver Cores**, **1 Nether Star** | `30 Lv` |

### Rerolling & Mending

- **Lunar Quench Dust Reroll**: Redraws the 3 pending affix choices on T0 / T1 / T2 gear for **1 / 2 / 3 Lunar Quench Dust** (no XP cost). Automatically hidden/disabled once `≤ 3` eligible affixes remain so dust is never wasted.
- **Silver-Oath Repair Kit Mending**: Fully restores any damaged **Tier 1–4** Hunter piece on the Tempering Anvil without XP cost. Consumes `ceil(damageRatio × (tier + 1))` Repair Kits + `ceil(damageRatio × (tier + 1))` Silver Ingots (plus Wolf Fangs when `damageRatio > 35%` on T2+ and Diamonds when `damageRatio > 55%` on T3–T4).
- **Wolf Fang Drops**: Dropped by Feral Werewolves (**50%**), Tribe Werewolves (**60%**), and Tribe Chiefs (**100%**, `1–2`), respecting `doMobLoot`; also bartered with Moonwardens (`3 Pelts → 1 Fang`).

---

## Promotion Trials (Hunting Contracts)

Place a crafted or purchased **Hunting Contract** onto a **Silver-Oath Tempering Anvil** (right-click the anvil with the scroll) at night in the Overworld (non-Peaceful; all contracts share a configurable **1 Minecraft-day** cooldown). Breaking the anchor anvil or leaving the arena ward fails the contract. See [Hunting Contract Trials & Village Wolf Sieges](HUNTER-TRIALS-SIEGE.md) for the step-by-step flow.

| Contract | Prereqs | Waves & Wave 2 Boss (`Easy / Normal / Hard`, `0.8× / 1.0× / 1.25×`) | Boss Specials | First-Clear / Repeat Rewards |
|---|---|---|---|---|
| **Tier I Hunting Contract** (*Forest Purge*) | Tier 0 Hunter | W1: 4 Ferals → W2: 2 Ferals + **Sylvan Feral Alpha** (`96 / 120 / 150 HP`, `6.8 / 8.5 / 10.6 Atk`, `5 Armor`) | High speed pursuit | **Tier 1** + **Hawkeye** + 6 Silver, 4 Pelts, 2 Fangs *(repeat: 2 Silver, 1 Fang)* |
| **Tier II Hunting Contract** (*Tribe Crackdown*) | Tier 1 + `≥ 1` Siege win | W1: 4 Tribe Wolves → W2: 2 Tribe Wolves + **Crimson-Claw Warlord** (`160 / 200 / 250 HP`, `9.2 / 11.5 / 14.4 Atk`, `9 Armor`, **20% natural DR**, Strength I) | Periodic Howl Speed II surge (`14 s`) | **Tier 2** + **Silver Snare** + 10 Silver, 4 Fangs, 1 Moonbane Pearl *(repeat: 4 Silver, 2 Fangs)* |
| **Tier III Hunting Contract** (*Moon Reckoning*) | Tier 2 + `≥ 3` Siege wins | W1: 5 Pack Wolves → W2: 2 Tribe Wolves + **Eclipse Pack Archon** (`204 / 255 / 319 HP`, `10.4 / 13.0 / 16.3 Atk`, `11 Armor`, **30% natural DR**, Strength I + Speed I) | Blink ambush (`14 s`, `11 s` enraged); at `50% HP` triggers **Phase 2 Enrage** (Strength II, Speed II, Resistance I, +2 wolf adds) | **Tier 3** + **Moon Judgment** + **1–2 Eclipse Silver Cores** + 6 Fangs + 2 Moonbane Pearls *(Tier 3 repeat: 1–2 Cores + 3 Fangs; `40%` 2nd-core chance, `65%` on Full Moons)* |

---

## Tempering Anvil Alpha Trial (Tier 3 Endgame)

To earn the **Grand Silver Inquisitor** title and unlock **Tier 4 Sovereign Eclipse** weapons, Tier 3 Hunters confront the true **Alpha Werewolf** directly on a **Silver-Oath Tempering Anvil**:

- **Requirements**: Tier 3 Silver-Oath Hunter, Overworld, **Night** (`13000–22999`), non-Peaceful, no other player inside the **20-block Silver-Eclipse Barrier**.
- **Offerings**: Right-click a Tempering Anvil with **4 Eclipse Silver Cores** and **1 Alpha Werewolf Badge** (sneak-right-click empty hand to reclaim offerings before ignition), then right-click with an empty hand to ignite. Offerings are consumed on ignition.
- **Ceremony & Combat**:
  - **10-second** luminous Silver-Eclipse convergence ceremony erupts around the anvil, sealing a 20-block horizontal sanctuary.
  - Summons the real **Alpha Werewolf** configured for the Hunter Trial (`260 / 350 / 410 HP`, `16 / 19 / 23 Atk`, `10 Armor`, Revival on Normal/Hard, Blink Step, Prowl, Summoned Pack — see [Alpha Trial: the numbers](ALPHA-TRIAL.md#moon-crowned-alpha-werewolf) for full move details). As of v1.8.0, the Alpha **cannot ride boats, minecarts, or vehicles**.
  - **Tips**: Pair **Moonlight Judgment** (`O`, up to `35%` Werewolf DR + 3-hit Silver Etch healing detonations) with **Wolfsbane Silver Snare** (`I`, up to `-85%` healing reduction to curb the Alpha's natural regeneration!) and **Hunter's Hawkeye** (`U`).
- **Victory Rewards**:
  - **First clear**: Permanently crowns you **Grand Silver Inquisitor**, unlocks **Tier 4 Sovereign Eclipse** weapon ascension/wielding, and awards **2 Eclipse Silver Cores + 2 Moonbane Pearls**.
  - **Repeat clear**: **2 Eclipse Silver Cores** (Easy/Normal) or **3 Eclipse Silver Cores + 1 Moonbane Pearl** (Hard).
