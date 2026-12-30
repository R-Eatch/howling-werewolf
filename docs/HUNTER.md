# Silver-Oath Hunter Path

[简体中文](HUNTER-zh.md) · [Hunting Contracts & Village Sieges](HUNTER-TRIALS-SIEGE.md) · [Gear, Forging & Trials Reference](HUNTER-GEAR-TRIALS.md) · [Back to README](../README.md)

This guide covers the **Silver-Oath Hunter** faction path introduced in Howling Werewolf **v1.8.0**. The Hunter path is a standalone progression parallel to the Werewolf bloodline, with its own handbook (`Y`), tactical skills (`U` / `I` / `O`), Tempering Anvil progression, Village Wolf Sieges, Hunting Contract trials, and Tempering Anvil Alpha Trial.

For full gear base stats, all 18 tempering affixes, anvil recipes/costs, and trial boss tables, see [Hunter Gear, Forging & Trials](HUNTER-GEAR-TRIALS.md). For server switches and tuning keys, see the [Configuration Guide](CONFIG.md).

---

## Awakening & Oath Laws

| Action | Starting Identity | Result |
|---|---|---|
| Drink **Wolfsbane Potion** | Ordinary Human | Awakens as a **Tier 0 Silver-Oath Initiate** (grants permanent immunity to wolf/werewolf bite infection and unlocks the Hunter Handbook `Y`). |
| Drink **Wolfsbane Potion** | Werewolf or Infected | **1st bottle** cures lycanthropy back to an Ordinary Human and **permanently clears all Werewolf level, skills, and progression**. Drink a **2nd bottle** while human to take the Silver Oath. |
| Drink **Werewolf Potion** | Silver-Oath Hunter | **1st bottle** neutralizes the Wolfsbane oath back to an Ordinary Human, **permanently erasing all Hunter tier, trial, siege win, skill rank, and reputation progress** and restoring vulnerability to infection. Drink a **2nd bottle** while human to become a Werewolf. |

- **Press `Y`** anytime to open the **Silver-Oath Hunter Handbook** (Arsenal preview & gear mastery, Trials & Skills astrolabe with in-UI skill upgrades, and illustrated Silver-Oath Codex with live crafting/brewing recipes).
- **Server toggle**: Server operators can freeze the entire Hunter path without deleting saved progress via `[hunter].disableHunterPath = true` (frozen Hunters still retain involuntary wolf/werewolf bite immunity until they break their oath).

---

## Hunter Tiers & Innate Passives

Hunters advance from **Tier 0** to **Tier 3** by completing nocturnal **Hunting Contract** promotion trials, then earn the supreme title **Grand Silver Inquisitor** by defeating the real Alpha Werewolf on a Tempering Anvil.

| Tier | Title | How to Unlock | Silver-Weapon Hostile Bonus | Innate Natural DR | Unlocks |
|---:|---|---|---:|---:|---|
| **0** | **Silver-Oath Initiate** | Drink Wolfsbane Potion while human | `+0%` | `0%` | Bite immunity, Tier 0 gear & tempering (`5` rolls) |
| **1** | **Silver-Oath Hunter** | Clear **Tier I Hunting Contract** (*Forest Purge*) | `+5%` | `2%` | Tier 1 gear ascension (`7` rolls), **Hunter's Hawkeye** (`U`) |
| **2** | **Moonslayer Officer** | Tier 1 + `≥ 1` Village Siege win + clear **Tier II Contract** (*Tribe Crackdown*) | `+10%` | `4%` | Tier 2 gear ascension (`8` rolls), **Wolfsbane Silver Snare** (`I`) |
| **3** | **Silver Inquisitor** | Tier 2 + `≥ 3` Village Siege wins + clear **Tier III Contract** (*Moon Reckoning*) | `+15%` | `6%` | Tier 3 gear ascension, **Moonlight Judgment** (`O`), Boss **Eclipse Silver Core** drops (`1–2`), Anvil Alpha Trial eligibility |
| **3★** | **Grand Silver Inquisitor** | Conquer the **Tempering Anvil Alpha Trial** at Tier 3 | `+15%` | `6%` | **Tier 4 (Sovereign Eclipse)** Silver Sword & Hunter Crossbow ascension and wielding |

- **Silver-Oath Edge**: Passive damage bonus (`+5% / +10% / +15%`, configurable under `[hunter.passives]`) applies to Silver Swords and Hunter Crossbows against all hostile mobs and werewolves.
- **Silver-Tempered Resilience**: Innate natural damage reduction (`2% / 4% / 6%`, configurable under `[hunter.passives]`) works identically to Werewolf natural DR and applies at half value (`1% / 2% / 3%`) against out-of-world Void damage.
- **Moon-Hunter's Will (Full Tier 3 Silverhide Set)**: Wearing all four pieces of Tier 3 Silverhide Armor grants permanent immunity to **Weakness** and **Poison**, and on Overworld **Full Moon nights** grants constant **Speed** and **Strength**.

---

## Active Tactical Skills (Lv.1–Lv.3)

Each promotion trial unlocks one tactical skill at **Lv.1**. Unlocked skills can be upgraded to **Lv.2** and **Lv.3** directly from the **Trials & Skills** tab in the Hunter Handbook (`Y`) using materials and vanilla XP levels. All cooldowns scale with `[hunter].hunterSkillCooldownMultiplier` (with a 0.5 s anti-spam floor even at `0.0`).

### 1. Hunter's Hawkeye (`U`, Tier 1)

Sends a 32-block silver-cyan perception pulse that outlines nearby hostiles and werewolves with **Glowing**, empowering your next silver weapon strikes to pierce armor and strip a capped portion of werewolf natural DR (never bypasses maxed Lv.20 Beast 100% physical immunity).

| Level | Duration | Cooldown | Empowered Hits | Bonus Damage | Vanilla Armor / Enchant / Effect Pierce | Werewolf Natural DR Strip |
|---:|---:|---:|---:|---:|---:|---|
| **Lv.1** | `10 s` | `45 s` | `2` | `+8%` | `15%` | `min(8%, 20% of target DR)` |
| **Lv.2** | `11 s` | `40 s` | `3` | `+10%` | `20%` | `min(12%, 25% of target DR)` |
| **Lv.3** | `12 s` | `35 s` | `3` | `+12%` | `25%` | `min(16%, 30% of target DR)` |

### 2. Wolfsbane Silver Snare (`I`, Tier 2)

Two-stage ground-targeted throw (up to **18 blocks**, mirroring Feral Leap ergonomics): press `I` to preview the terrain-hugging hexagonal ward and parabolic arc (automatically snapping beneath an aimed enemy), **Left-Click** to throw, or **Right-Click / `I`** to cancel cleanly without cooldown. Caught hostiles and werewolves are pulled downward out of leaps/pounces, debuffed, and suffer reduced healing and increased incoming damage (up to 3 simultaneous snares per Hunter).

| Level | Duration | Cooldown | Radius | Slowness | Weakness | Healing Reduction | Damage Vulnerability |
|---:|---:|---:|---:|---|---|---:|---:|
| **Lv.1** | `6 s` | `48 s` | `4.0 blocks` | Slowness I | Weakness I | `-50%` | `+8%` |
| **Lv.2** | `7 s` | `44 s` | `4.5 blocks` | Slowness II | Weakness I | `-70%` | `+12%` |
| **Lv.3** | `8 s` | `40 s` | `5.0 blocks` | Slowness II | Weakness II | `-85%` | `+15%` |

### 3. Moonlight Judgment (`O`, Tier 3)

The Hunter's signature counter against maxed Werewolves and Beast Form: immediately cleanses **Poison, Weakness, Slowness, Wither, and Darkness**, grants **Speed** and **Haste I**, raises dedicated Werewolf and Beast Void damage reduction, and etches visible **Silver Etch** marks (shared on the target across Hunters, lasting **10 seconds** per refresh). Every **3rd silver weapon hit** detonates Silver Etch for magic burst damage and heals the Hunter.

| Level | Duration | Cooldown | Speed Buff | Werewolf DR | Beast Void DR | Detonation Burst (Non-Wolf, `5% MaxHP`) | Detonation Burst (Werewolf, `7.5% MaxHP`) | Self-Heal per Detonation |
|---:|---:|---:|---|---:|---:|---:|---:|---:|
| **Lv.1** | `14 s` | `90 s` | Speed I | `20%` | `30%` | `8 – 16` | `10 – 20` | `+1.5 HP` |
| **Lv.2** | `16 s` | `82 s` | Speed I | `28%` | `42%` | `10 – 20` | `12 – 26` | `+2.5 HP` |
| **Lv.3** | `18 s` | `75 s` | Speed II | `35%` | `55%` | `12 – 24` | `14 – 32` | `+3.5 HP` |

### Skill Upgrade Costs

| Skill | Upgrade | Materials | Vanilla XP |
|---|---|---|---:|
| **Hawkeye** | Lv.1 → Lv.2 | 5 Silver Ingots, 6 Wolfsbane, 4 Wolf Fangs, 8 Amethyst Shards, 8 Glowstone Dust | `5 Lv` |
| **Hawkeye** | Lv.2 → Lv.3 | 9 Silver Ingots, 8 Wolf Fangs, 2 Diamonds, 1 Moonbane Pearl, 1 Spyglass | `10 Lv` |
| **Silver Snare** | Lv.1 → Lv.2 | 6 Silver Ingots, 12 Wolfsbane, 6 Wolf Fangs, 8 Chains | `8 Lv` |
| **Silver Snare** | Lv.2 → Lv.3 | 10 Silver Ingots, 14 Wolfsbane, 8 Wolf Fangs, 4 Lunar Quench Dust, 2 Moonbane Pearls | `12 Lv` |
| **Moon Judgment** | Lv.1 → Lv.2 | 10 Silver Ingots, 8 Wolf Fangs, 2 Moonbane Pearls, 1 Eclipse Silver Core, 4 Diamonds | `12 Lv` |
| **Moon Judgment** | Lv.2 → Lv.3 | 15 Silver Ingots, 12 Wolf Fangs, 3 Eclipse Silver Cores, 6 Diamonds, 8 Glistering Melon Slices | `18 Lv` |

---

## Village Wolf Sieges & Silver-Oath Reputation

Hunters defend inhabited Overworld villages against nocturnal werewolf raids to raise **Silver-Oath Reputation**, satisfy Tier II / Tier III trial gates, earn trade discounts, and farm Endgame materials.

### Triggering & Defense Rules

- **Manual trigger (night, Overworld, ≥ 1 nearby villager)**:
  - Sneak-right-click a **Village Bell** while holding a **Silver Ingot** or **Werewolf Pelt**, OR
  - Sneak-right-click a **Silver-Oath Moonwarden** near a village to coordinate the defense.
  - Shares a personal cooldown of **1 Minecraft day** (`[hunter].villageSiegeManualCooldownDays`, configurable).
- **Natural night raids**: While a Hunter stays inside a village at night (`≥ 2` villagers nearby), a raid has a **3% chance per 2-minute check** (`1.5×` on full moons; `5` MC-day village cooldown; independent of manual cooldown; configurable via `villageSiegeNaturalChance`).
- **Battle flow**: Raiders scale with the defending Hunter's tier across **3–4 waves**, culminating in a **Siege Packleader**. `1–2` allied **Silver-Oath Vanguards** arrive to assist. Keep at least **1 villager alive** and stay within **72 blocks** until all waves fall.

### Reputation Ranks, Discounts & Consequences

| Reputation Rank | Cumulative Siege Wins | Permanent Villager Discount | Permanent Moonwarden Discount | Moonwarden Emerald Stock Unlocked |
|---:|---:|---:|---:|---|
| **Rank 1** | `1` win | `-5%` | `-5%` | Silver-Oath Tempering Anvil, Lunar Quench Dust, Silver-Oath Repair Kit |
| **Rank 2** | `3` wins | `-10%` | `-12%` | Tier I & Tier II Hunting Contracts |
| **Rank 3** | `5` wins | `-15%` | `-20%` | Wolf Fangs & Tier III Hunting Contracts (Emeralds + Moonbane Pearl); maximum Reputation (`3` golden stars) |

- **Permanent discounts while sworn**: Reputation trade discounts remain permanently active for as long as you keep your Silver Oath (no per-trade charge consumption). Fixed field barters at the Moonwarden (`3 Pelts → 1 Wolf Fang`, `2 Wolf Fangs → 3 Pelts`) are available to all Hunters at fixed rates.
- **Siege victory rewards**: Wolf Fangs, Lunar Quench Dust, and Silver-Oath Repair Kits. **Tier 3 Hunters** also claim **1–2 guaranteed Eclipse Silver Cores** (`35%` for 2nd, `60%` on Full Moons) directly from the Siege Packleader!
- **Werewolf Tribe Chief Trading**: By default (`enableTribeChiefSiegeBan = false`), winning Village Wolf Sieges does **not** block trading with Werewolf Tribe Chiefs; Chiefs refuse trade only when a server explicitly sets `[hunter].enableTribeChiefSiegeBan = true`.

For step-by-step contract ignition and full Village Wolf Siege triggers, waves, and settlement rewards, see [Hunting Contract Trials & Village Wolf Sieges](HUNTER-TRIALS-SIEGE.md).

---

## Default Hunter Controls & Admin Commands

All Hunter bindings live in their own Controls category (**Howling Werewolf — Silver-Oath Hunter**):

| Key | Action |
|---|---|
| `Y` | Open Silver-Oath Hunter Handbook |
| `U` | Cast **Hunter's Hawkeye** (Tier 1) |
| `I` | Aim / throw **Wolfsbane Silver Snare** (Tier 2) |
| `O` | Invoke **Moonlight Judgment** (Tier 3) |

### Quick Test Commands (Cheats / OP Level 2)

Since v1.8.1, all commands use `/howlingwerewolf` or its short alias `/hw`:

- `/hw hunter join @s` — Awaken immediately as Tier 0 Hunter *(clears werewolf progress)*
- `/hw hunter settier @s 3` — Set Hunter tier (`0–3`)
- `/hw hunter setskill @s all 3` — Set all active skills to Lv.3
- `/hw hunter givegear @s 4 0` — Give Tier 4 weapons & maxed Tier 3 Silverhide Armor
- `/hw hunter givemats @s` — Give a full forging & trial testing bundle
- `/hw hunter startalpha @s` — Start a debug Tempering Anvil Alpha Trial
- `/hw hunter status @s` — Inspect full Hunter progression, timers, and active config gates

See the complete command list in [Administrator Commands](ADMIN_COMMANDS.md), and continue to [Hunter Gear, Forging & Trials](HUNTER-GEAR-TRIALS.md) for full weapon, armor, affix, and boss numbers.
