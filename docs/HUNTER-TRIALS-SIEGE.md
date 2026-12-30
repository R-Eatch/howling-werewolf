# Hunting Contract Trials & Village Wolf Sieges

[简体中文](HUNTER-TRIALS-SIEGE-zh.md) · [Silver-Oath Hunter Guide](HUNTER.md) · [Hunter Gear, Forging & Trials](HUNTER-GEAR-TRIALS.md) · [Back to README](../README.md)

This guide documents the exact **v1.8.6** runtime flow for starting and clearing the three **Hunting Contract** promotion trials, as well as triggering, fighting, and settling **Village Wolf Sieges**.

---

## 1. How to Start Hunting Contract Trials

### Getting Contract Scrolls

Each contract can be crafted directly or purchased from a **Silver-Oath Moonwarden** once your Silver-Oath Reputation unlocks it:

| Contract | Crafting Recipe | Moonwarden Stock & Price |
|---|---|---|
| **Tier I Contract (*Forest Purge*)** | 2 Silver Ingots + 2 Wolfsbane + 1 Werewolf Pelt (cross, pelt centered) | Reputation Rank 2: `10` Emeralds |
| **Tier II Contract (*Tribe Crackdown*)** | 4 Silver Ingots + 2 Wolf Fangs + 2 Werewolf Pelts + 1 Moonbane Pearl (pearl centered) | Reputation Rank 2: `18` Emeralds |
| **Tier III Contract (*Moon Reckoning*)** | 4 Wolf Fangs + 2 Moonbane Pearls + 2 Silver Ingots + 1 Diamond (diamond centered) | Reputation Rank 3: `24` Emeralds + `1` Moonbane Pearl |

### Prerequisites

- **Identity & config**: Must be an active **Silver-Oath Hunter** with no other trial or siege running, Hunter trials enabled in server config, and target tier within `maxHunterTier`.
- **World & time**: **Overworld**, **non-Peaceful**, **night** (`dayTime % 24000` in `13000–22999`).
- **Tier & siege gates**:
  - **Tier I (*Forest Purge*)**: Hunter Tier `0+`, no siege wins required (`18`-block ward radius).
  - **Tier II (*Tribe Crackdown*)**: Hunter Tier `1+` and **`≥ 1` Village Wolf Siege win** (`20`-block ward radius).
  - **Tier III (*Moon Reckoning*)**: Hunter Tier `2+` and **`≥ 3` Village Wolf Siege wins** (`22`-block ward radius).
- **Shared cooldown**: All contracts share a personal cooldown of **`1` Minecraft day** by default (`[hunter].trialContractCooldownDays`, `0` disables).

### Step-by-Step Ignition (Must Use a Silver-Oath Tempering Anvil)

> **Important**: Right-clicking a contract scroll in open air will **not** start the trial—it prompts you to place the contract on a **Silver-Oath Tempering Anvil**.

1. Place a **Silver-Oath Tempering Anvil** on clear Overworld ground (make sure it has no Alpha Trial offerings and is not running another trial).
2. **Right-click the Tempering Anvil while holding the Hunting Contract scroll**:
   - The scroll is placed onto the anvil (`1` scroll consumed from your hand) and immediately attempts to ignite.
   - **If all conditions are met**: The anvil consumes the scroll, runs a **3-second (60-tick)** ignition ceremony, raises the ward barrier, and spawns Wave 1.
   - **If conditions are not yet met** (e.g., daytime, cooldown active, or missing siege wins): The scroll stays safely on the anvil. Once ready, **empty-hand right-click** the anvil to ignite—or **empty-hand sneak-right-click** to reclaim it.

### Battle Flow, Failure & Rewards

- **Two waves**: Wave 1 spawns 4–5 wild/tribe werewolves; clearing Wave 1 spawns Wave 2 (2 escorts + the Contract Boss).
  - Tier II's boss has **20% innate natural DR** (and howls for Speed II every 14 s); Tier III's boss has **30% innate natural DR** (blinks behind you every 14 s, dropping to 11 s and summoning 2 reinforcements when enraged below 50% HP).
- **Arena & failure**:
  - Approaching the barrier pushes you back; leaving horizontally or vertically beyond `radius + 4.5` blocks fails the trial.
  - **Breaking the anchor anvil**, dying, logging out, changing dimensions, switching to Peaceful, losing Hunter eligibility, or having trial mobs go missing for more than 5 seconds fails immediately and despawns remaining mobs.
- **Victory settlement**:
  - **First clear**: Promotes you to the next Hunter Tier, unlocks its active skill (Tier 1 **Hawkeye** / Tier 2 **Silver Snare** / Tier 3 **Moonlight Judgment**), and grants first-clear rewards (Tier I: 6 Silver Ingots, 4 Pelts, 2 Wolf Fangs; Tier II: 10 Silver Ingots, 4 Wolf Fangs, 1 Moonbane Pearl; Tier III: 1–2 Eclipse Silver Cores, 6 Wolf Fangs, 2 Moonbane Pearls).
  - **Repeat clear**: Tier I (2 Silver Ingots, 1 Wolf Fang); Tier II (4 Silver Ingots, 2 Wolf Fangs); Tier III (**1–2 Eclipse Silver Cores** + 3 Wolf Fangs; 2nd-core chance is **40%** normally, **65%** on full moons).

*(Tier 3 Hunters can then offer `4 Eclipse Silver Cores + 1 Alpha Werewolf Badge` on a Tempering Anvil to start the **Tempering Anvil Alpha Trial**—see [Hunter Gear, Forging & Trials](HUNTER-GEAR-TRIALS.md#tempering-anvil-alpha-trial-tier-3-endgame).)*

---

## 2. How to Start & Settle Village Wolf Sieges

### Three Trigger Methods

Requires **Overworld**, **non-Peaceful**, an active Hunter with no other trial/siege running, and no overlapping siege within 56 blocks:

| Trigger | How to Start | Time Window (`dayTime % 24000`) | Nearby Villagers | Cost & Cooldown |
|---|---|---|---|---|
| **Village Bell (Manual)** | Hold a **Silver Ingot** or **Werewolf Pelt** and **sneak-right-click** a Village Bell | `12500–23199` (dusk to pre-dawn) | `≥ 1` alive within 56 blocks | Consumes `1` held Silver Ingot or Pelt; personal cooldown defaults to `1` MC day (`villageSiegeManualCooldownDays`) |
| **Moonwarden Coordination (Manual)** | **Sneak-right-click** a **Silver-Oath Moonwarden** near a village (any held item) | `12500–23199` | `≥ 1` alive within 56 blocks | **Consumes no item**; shares the personal manual cooldown (`1` MC day) |
| **Natural Night Raid** | Checked automatically every `2400` ticks (2 min) while a Hunter stays in a village at night | `13200–20999` | `≥ 2` alive within 56 blocks | Default `3%` chance (`1.5×` on full moons); per-area cooldown `5` MC days (`villageSiegeCooldownDays`), independent of manual cooldown |

### Waves, Allies & Failure

- **Total waves**: **3 waves** for Tier 0–1 Hunters, **4 waves** for Tier 2–3 Hunters. Raider count, HP, armor, and attack scale with Hunter tier and game difficulty (`0.8× / 1.0× / 1.25×`).
- **Allied Vanguards**: `1` (Tier 0–1) or `2` (Tier 2–3) allied **Silver-Oath Vanguards** spawn at start (plus 1 reinforcement on the final wave if none survive). Nearby Hunters and Moonwardens within 64 blocks also target raiders.
- **Final wave**: Spawns the **Siege Packleader** plus `hunterTier` elite escorts.
- **Failure conditions** (despawns all raiders and summoned allies):
  - **All villagers** within 56 blocks are killed (checked every second);
  - Staying more than **72 blocks** from the village center for over **12 seconds**;
  - Dying, logging out, changing dimensions, breaking your Hunter oath, switching to Peaceful, or raiders going missing for over 5 seconds.

### Victory Settlement & Reputation

Clearing the final wave immediately settles the siege:

1. **Reputation & Wins**: Increments cumulative siege wins by `+1`, permanently unlocking **Silver-Oath Reputation Ranks 1 / 2 / 3** at `1 / 3 / 5` wins (active while sworn; cleared if you break the oath).
2. **Status effect**: Grants **20 minutes of Hero of the Village** (level = `max(1, Reputation Rank)`).
3. **Guaranteed loot** (drops at your feet if inventory is full):
   - **Silver Ingots**: `4 + 2 × hunterTier`
   - **Werewolf Pelts**: `3 + hunterTier`
   - **Wolf Fangs**: `1 + hunterTier`
   - **Lunar Quench Dust**: `1 + floor(hunterTier / 2)`
   - **Emeralds**: `6 + 2 × Reputation Rank`
   - **Silver-Oath Repair Kit**: `+1` for Tier `1+` Hunters
   - **Eclipse Silver Cores (Tier 3+)**: **`1–2`** dropped by the Siege Packleader (or granted at settlement if not already dropped; 2nd-core chance is **35%** normally, **60%** on full moons).
4. **Reputation discounts & stock** (discounts apply to Emerald-priced offers only; Pelt ↔ Fang barters stay fixed):

| Reputation Rank | Cumulative Wins | Permanent Villager Discount | Permanent Moonwarden Discount | Moonwarden Stock Unlocked |
|---:|---:|---:|---:|---|
| **Rank 1** | `1` win | `-5%` | `-5%` | Silver-Oath Tempering Anvil, Lunar Quench Dust, Silver-Oath Repair Kit |
| **Rank 2** | `3` wins | `-10%` | `-12%` | Tier I & Tier II Hunting Contracts |
| **Rank 3** | `5` wins | `-15%` | `-20%` | Wolf Fangs & Tier III Hunting Contracts (Emeralds + Moonbane Pearl) |

5. **Werewolf Tribe Chief trading**: By default (`enableTribeChiefSiegeBan = false`), winning Village Wolf Sieges does **not** block trading with Werewolf Tribe Chiefs; Chiefs only refuse trade if a server explicitly sets `[hunter].enableTribeChiefSiegeBan = true`.
