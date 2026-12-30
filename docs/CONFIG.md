# Configuration guide

[简体中文](CONFIG-zh.md) · [Back to README](../README.md)

This guide covers Howling Werewolf 1.8.6 for Minecraft 1.20.1 / Forge.

## Where the files are

| File | Who controls it |
|---|---|
| `config/howlingwerewolf-common.toml` | Server for gameplay, world generation, Beast Form, Instinct, Full Moon's Might and the Silver-Oath Hunter path. Local client copy for NPC eyes and equipment rendering. |
| `config/howlingwerewolf-client.toml` | Each player's own client. |

The game creates these files with default values. The common file has `[gameplay]`, `[worldGeneration]`, `[forms]`, `[instinct]`, `[fullMoon]` and `[hunter]` sections. The client file has `[interface]`, `[effects]` and `[audio]` sections.

All worlds share the global configuration files.

## Gameplay (gameplay)

| Key | Default | Range | What it does |
|---|---|---|---|
| `enableMoonfall` | `true` | true / false | Only werewolves can start it, including in human form. Defeating the Alpha is optional. Allow Moonfall to advance the Overworld clock, including when daylight cycling is paused. Disabling hides the hint and prevents new calls. An active ritual will finish. |
| `enableCompanions` | `true` | true / false | Master switch for merchants, recruitment and companion orders. When off, existing companions are put away without deleting their belongings, and hunts and cooldowns pause; everything resumes when it is turned back on. |
| `enableCompanionSorting` | `true` | true / false | Switches sorting on its own. Turning it off only stops sorting; registered containers are kept and no items are moved. |
| `companionSortingReach` | `32` | 3–64 | How far, in blocks, a companion can still sort a container it cannot walk up to. It always walks over when there is a way; 3 means it skips anything it cannot reach on foot. |
| `npcModelSet` | `"modern"` | `modern` / `classic` | Each family offers nine matching coats. Wild, spawn-egg and Alpha werewolves keep a random coat. Reinforcements inherit their Alpha’s coat. Tribe members and their chief share a settlement coat. Reloading switches models without rerolling or changing player skins. Older entities with only a Modern coat now show its Classic counterpart. |
| `npcGlowingEyes` | `true` | true / false | Controls glowing eyes on werewolf NPCs on this client. |
| `additionalWerewolfMeatEntries` | `["*meat*", "#c:foods/raw_fish", "#c:foods/cooked_fish"]` | List of strings | Extra item IDs or tags that count as meat. Supports `*` wildcards. A leading `#` matches tags only. |
| `wolfInfectionChance` | `0.10` | 0.0–1.0 | Chance that damage from an untamed vanilla wolf infects a human player. |
| `feralWerewolfInfectionChance` | `0.20` | 0.0–1.0 | Chance that damage from a wild Feral Werewolf, Tribe Werewolf, or Tribe Chief infects a human player. Werewolves summoned by the Alpha never infect. |
| `werewolfExperienceGainMultiplier` | `1.0` | 0.0–100.0 | Final multiplier on werewolf experience. Administrator XP commands are not affected. |
| `alphaBadgeExperiencePerMinute` | `5` | 0–10000 | XP per 1,200 ticks with an active Alpha Badge. Only `werewolfExperienceGainMultiplier` applies. Hunting’s 0.7 scale and full-moon bonus do not apply. Fractions carry over. Badges do not stack. Set to 0 to disable passive XP while keeping revival. |
| `werewolfClawDamageMultiplier` | `1.0` | 0.1–10.0 | Server multiplier for empty-hand claws and damaging Feral Leap landings. Long Claws and Bloody Bite inherit it once. The next attack or attribute refresh uses the reloaded value. Held weapons and Moonrend’s percentage are calculated separately. |
| `maxWerewolfLevel` | `20` | 1–25 | Maximum werewolf level. Lowering the cap limits effective level and earned points. The saved level returns when the cap is raised. |
| `beastModeVoidDamage` | `false` | true / false | When `true`, Beast Form melee uses the out-of-world damage type; when `false`, it uses the same type as normal werewolf attacks. |
| `alphaTrialDamageFrequencyLimitTicks` | `10` | 0 and up | Minimum gap, in ticks, between two hits that damage the Alpha Trial boss. 0 removes the extra limit. Attackerless damage that bypasses invulnerability, and the player's Beast Form void damage, are not limited. |
| `preserveAlphaBadgeOnRevival` | `false` | true / false | When `true`, the Alpha Werewolf Badge is kept after it prevents a fatal hit, whatever the damage, `/kill` and the void included; a player saved from falling out of the world is returned to the last safe ground, else the respawn point (a respawn anchor is not drained), else the world spawn. When `false`, one badge is used up and the revival works like a Totem of Undying. |
| `showWerewolfEquipment` | `true` | true / false | Draws worn armor and elytra on the normal werewolf model. Held items are always shown. `false` hides every werewolf's equipment on this machine and overrides "Equipment: shown" on the Skins & Animations page. |
| `enableWerewolfAutoStep` | `true` | true / false | Steps up automatically: 1.0 block as a Quadruped Wolf, 1.5 as a Werewolf and 2.0 as a Beast. `false` restores normal stepping. |
| `preventWerewolfFullMoonSleep` | `false` | true / false | When `true`, a player with werewolf blood cannot sleep in the Overworld from dusk to dawn on a full-moon night. |
| `enableAlphaIntimidation` | `true` | true / false | Allows transformed Alpha Werewolves to intimidate ordinary hostile mobs into fleeing. |
| `alphaIntimidationRadius` | `10.0` | 2.0–32.0 | Radius in blocks within which ordinary hostile mobs flee from a transformed Alpha Werewolf in standard or quadruped form. |
| `beastAlphaIntimidationRadius` | `16.0` | 2.0–48.0 | Radius in blocks within which ordinary hostile mobs flee from a transformed Alpha Werewolf in Beast Form. |
| `alphaFearImmuneEntities` | `[]` | Entity type IDs | Extra mobs immune to Alpha intimidation, e.g. `["minecraft:zombie", "minecraft:creeper"]`. Full modded IDs also work. These mobs can still target an Alpha. Clearing the list keeps built-in exemptions and `#howlingwerewolf:alpha_fear_immune`. Seismic Howl knockback is unaffected. |

## World generation (worldGeneration)

| Key | Default | Range | What it does |
|---|---|---|---|
| `generateSilverOre` | `true` | true / false | Generates silver ore in newly generated chunks. Existing chunks are not changed. |
| `generateWolfsbane` | `true` | true / false | Generates Wolfsbane in newly generated chunks. Existing chunks are not changed. |
| `generateHunterWatchtowers` | `true` | true / false | Generates new watchtowers and spawns wardens. Turning it off keeps existing towers and wardens and stops initial spawns and replacements at existing towers. |
| `generateWerewolfTribes` | `true` | true / false | Generates new tribes and spawns residents. Turning it off keeps existing tribes and residents and stops initial spawns and replacements at existing tribes. |
| `spawnVillageHunterPatrols` | `true` | true / false | Spawns and replenishes village hunter patrols. Turning it off keeps existing patrol members. |
| `hunterSpawnWeightMultiplier` | `1.0` | 0.0–10.0 | Multiplier on the Hunter's natural spawn weight (25 by default); 0 turns natural spawning off. This is a relative weight, not a spawn chance. Rejoin the world after changing it. |
| `feralWerewolfSpawnWeightMultiplier` | `1.0` | 0.0–10.0 | Multiplier on the Feral Werewolf's natural spawn weight (200 by default); 0 turns natural spawning off. The full-moon, night and light rules still apply. Rejoin the world after changing it. |
| `wolfsbaneGenerationWeight` | `100` | 0–200 | How often Wolfsbane generates. 0 turns it off; 100 is the default rate (about one attempt per 8 taiga chunks or 22 forest chunks); 200 doubles it. |

## Beast Form

| Key | Default | What it does |
|---|---|---|
| `enableBeastForm` | `true` | Allows Beast Form after defeating the Alpha. Disabling it returns active Beasts to bipedal Werewolf Form and ends Primal Fury. Re-enabling it restores access for players who have already unlocked Beast Form. |

## Instinct and the full moon

### Instinct (instinct)

| Key | Default | Range | What it does |
|---|---|---|---|
| `enableInstinct` | `true` | true / false | Enables Instinct. Turning it off clears Instinct and ends any active frenzy. |
| `gainMultiplier` | `1.0` | 0–10 | Scales Instinct gains. Set it to `2.0` to double gains or `0` to stop natural gains. |

Use the entity type tag `#howlingwerewolf:feral_prey` to customize Feral prey. Press **K** → **Werewolf Traits** for in-game mechanics, or use `/hw werewolf setinstinct` and `/hw werewolf status` (also available under `/howlingwerewolf`) for testing.

### Full Moon's Might (fullMoon)

| Key | Default | What it does |
|---|---|---|
| `enableFullMoonBuff` | `true` | Enables Full Moon's Might and its brief notification for transformed players on Overworld full-moon nights. |

Full Moon's Might uses fixed bonuses. Press **K** and open the transformation chapter for the in-game details.

## Silver-Oath Hunter (hunter)

All settings in `[hunter]` are server-controlled and synchronized automatically on reload. They are completely independent of Hunter NPC world generation in `[worldGeneration]`.

| Key | Default | Range | What it does |
|---|---|---|---|
| `disableHunterPath` | `false` | true / false | When `true`, disables awakening as a Silver-Oath Hunter and suspends the entire Hunter path: active skills, skill upgrades, Tempering Anvil forging, Hunting Contracts, Anvil Alpha Trial, Village Wolf Sieges, reputation discounts, Wolf Fang drops, and Tier 1–4 gear effects. Existing Hunter progress is safely frozen without deletion and resumes if set back to `false`. Does not affect Hunter NPC world generation or Werewolf trials. |
| `maxHunterTier` | `3` | 0–3 | Maximum effective Hunter promotion tier. Lowering it caps active tier, skill unlocks, and ascended gear eligibility without deleting saved progress. |
| `enableTier4Weapons` | `true` | true / false | Enables the Tempering Anvil Alpha Trial offering and Tier 4 (Sovereign Eclipse) weapon ascension and usage. Turning it off aborts active Hunter Alpha Trials without deleting saved victory flags. |
| `enableHunterGearForging` | `true` | true / false | Enables tempering, affix rerolling, repair-kit mending, and tier ascension at the Silver-Oath Tempering Anvil. |
| `silverWeaponWerewolfMultiplier` | `1.3` | 1.0–3.0 | Base damage multiplier dealt by Silver Swords and Hunter Crossbows against Werewolf-faction targets (higher weapon tiers scale proportionally from this base). |
| `hunterArmorWerewolfDrCap` | `0.20` | 0.0–0.60 | Maximum combined anti-werewolf damage reduction cap from Silverhide Hunter armor pieces and affixes (`0.20` = 20%). |
| `enableTier4SwordVoidDamage` | `true` | true / false | Allows Tier 4 Silver Swords to deal bonus Eclipse Void (out-of-world) damage on melee strikes to counter maxed Lv.20 Alpha/Beast immunity. |
| `enableTier4SwordBlock` | `true` | true / false | Allows Tier 4 Silver Swords to perform frontal shield-like Right-Click Guard Blocking. |
| `enableHunterSkills` | `true` | true / false | Enables active Hunter skills (Hawkeye, Silver Snare, Moon Judgment) and skill upgrades. Disabling clears active buffs and snare zones without deleting saved skill ranks. |
| `hunterSkillCooldownMultiplier` | `1.0` | 0.0–5.0 | Multiplier applied to active Hunter skill cooldowns. Set to `0.0` for no skill cooldowns. |
| `enableHunterTrials` | `true` | true / false | Enables Hunting Contract promotion trials (Tier 1–3) and the Tempering Anvil Alpha Trial. Disabling cleanly aborts running Hunter trials. |
| `trialContractCooldownDays` | `1` | 0–30 | Shared cooldown in Minecraft days after activating any Hunting Contract trial. `0` disables the cooldown. |
| `enableVillageWolfSiege` | `true` | true / false | Enables Village Wolf Sieges for Silver-Oath Hunters (automatically suppressed when `disableHunterPath` is `true`). |
| `villageSiegeNaturalChance` | `0.03` | 0.0–1.0 | Chance per night check (every 2 minutes) for a wolf siege to begin naturally while a Hunter stays inside a village (1.5x on full moons). `0` keeps sieges manual-only. |
| `villageSiegeCooldownDays` | `5` | 0–30 | Minimum Minecraft days between natural wolf sieges in the same village. |
| `villageSiegeManualCooldownDays` | `1` | 0–30 | Cooldown in Minecraft days after manually starting a Village Wolf Siege via bell or Moonwarden coordination. `0` disables the cooldown. |
| `enableTribeChiefSiegeBan` | `false` | true / false | Upgrading to config version 3 resets this flag to false. Re-enable after migration if needed. When `true`, Werewolf Tribe Chiefs refuse trade with Silver-Oath Hunters who have won a Village Wolf Siege until they break their Hunter oath. |

### Hunter gear affixes (`hunter.affixes`)

Per-rank value granted by each selectable tempering affix. All 18 affixes sync to clients automatically for tooltips and Tempering Anvil previews.

| Key | Default | Range | Target |
|---|---|---|---|
| `armorPerRank` | `0.25` | 0.0–5.0 | Silverhide Armor (+armor) |
| `toughnessPerRank` | `0.25` | 0.0–5.0 | Silverhide Armor (+toughness) |
| `werewolfDrPerRank` | `0.005` | 0.0–0.15 | Silverhide Armor (+0.5% anti-werewolf DR) |
| `maxHealthPerRank` | `0.50` | 0.0–10.0 | Silverhide Armor (+max health) |
| `moveSpeedPerRank` | `0.015` | 0.0–0.20 | Silverhide Armor (+1.5% move speed) |
| `knockbackResistPerRank` | `0.04` | 0.0–0.25 | Silverhide Armor (+4% knockback resistance) |
| `swordAttackDamagePerRank` | `0.55` | 0.0–10.0 | Silver Sword (+attack damage) |
| `swordAttackSpeedPerRank` | `0.06` | 0.0–1.0 | Silver Sword (+attack speed) |
| `swordLifestealPerRank` | `0.015` | 0.0–0.15 | Silver Sword (+1.5% lifesteal) |
| `swordHeldSpeedPerRank` | `0.02` | 0.0–0.20 | Silver Sword (+2% held move speed) |
| `swordCritPerRank` | `0.04` | 0.0–0.25 | Silver Sword (+4% silver crit chance) |
| `swordWerewolfDmgPerRank` | `0.025` | 0.0–0.50 | Silver Sword (+2.5% anti-werewolf multiplier) |
| `crossbowBoltDamagePerRank` | `0.05` | 0.0–0.50 | Hunter Crossbow (+5% bolt damage) |
| `crossbowReloadSpeedPerRank` | `1.0` | 0.0–5.0 | Hunter Crossbow (-1 tick charge time) |
| `crossbowLifestealPerRank` | `0.015` | 0.0–0.15 | Hunter Crossbow (+1.5% lifesteal) |
| `crossbowHeldSpeedPerRank` | `0.025` | 0.0–0.20 | Hunter Crossbow (+2.5% held move speed) |
| `crossbowCritPerRank` | `0.04` | 0.0–0.25 | Hunter Crossbow (+4% silver crit chance) |
| `crossbowWerewolfDmgPerRank` | `0.03` | 0.0–0.50 | Hunter Crossbow (+3% anti-werewolf multiplier) |

### Tempering & ascension XP costs (`hunter.forgeXp`)

| Key | Default | Range | What it does |
|---|---|---|---|
| `tier0EnhanceXpLevels` | `1` | 0–100 | Vanilla XP levels consumed per Tier 0 tempering roll. |
| `tier1EnhanceXpLevels` | `2` | 0–100 | Vanilla XP levels consumed per Tier 1 tempering roll. |
| `tier2EnhanceXpLevels` | `3` | 0–100 | Vanilla XP levels consumed per Tier 2 tempering roll. |
| `ascendToTier1XpLevels` | `6` | 0–100 | Vanilla XP levels consumed to ascend gear from Tier 0 to Tier 1. |
| `ascendToTier2XpLevels` | `12` | 0–100 | Vanilla XP levels consumed to ascend gear from Tier 1 to Tier 2. |
| `ascendToTier3XpLevels` | `18` | 0–100 | Vanilla XP levels consumed to ascend gear from Tier 2 to Tier 3. |
| `ascendToTier4XpLevels` | `30` | 0–100 | Vanilla XP levels consumed to ascend Tier 3 weapons to Tier 4 (Sovereign Eclipse). |

> `howlingwerewolf-common.toml` also tracks a top-level `configVersion` field automatically: custom XP costs are preserved. Migrating to version 3 turns off the Chief trade ban once.

### Hunter tier passives (`hunter.passives`)

| Key | Default | Range | What it does |
|---|---|---|---|
| `tier1HostileDamageBonus` | `0.05` | 0.0–1.0 | Tier 1 passive silver-weapon damage bonus vs hostile mobs & werewolves (+5%). |
| `tier2HostileDamageBonus` | `0.10` | 0.0–1.0 | Tier 2 passive silver-weapon damage bonus vs hostile mobs & werewolves (+10%). |
| `tier3HostileDamageBonus` | `0.15` | 0.0–1.0 | Tier 3 passive silver-weapon damage bonus vs hostile mobs & werewolves (+15%). |
| `tier1NaturalDamageReduction` | `0.02` | 0.0–0.50 | Tier 1 passive innate natural damage reduction (2%). |
| `tier2NaturalDamageReduction` | `0.04` | 0.0–0.50 | Tier 2 passive innate natural damage reduction (4%). |
| `tier3NaturalDamageReduction` | `0.06` | 0.0–0.50 | Tier 3 passive innate natural damage reduction (6%). |

## Client (interface)

| Key | Default | What it does |
|---|---|---|
| `progressionNightfall` | `false` | Shows the K progression screen and Hunter screens on the dark Nightfall canvas; `false` uses the white Moonlight one. Switching with the crescent in the screen's top-right corner saves it automatically. |
| `hunterHudOverlay` | `true` | Shows the active Silver-Oath Hunter skill timer HUD (Hawkeye / Moon Judgment) in the bottom-left corner. |
| `skillWheelMode` | `"hold"` | Skill Wheel (default `Left Alt`) activation mode: `"hold"` (hold to open, flick mouse, release to cast) or `"toggle"` (tap to open, click or tap again to cast). |
| `skillWheelKeepMoving` | `true` | Allows `WASD` movement and jumping while the Skill Wheel HUD overlay is open. |
| `skillWheelSound` | `true` | Plays subtle acoustic feedback when hovering sectors, confirming, or canceling on the Skill Wheel. |

## Client audio (audio)

Edit the `[audio]` section of your local `config/howlingwerewolf-client.toml`.

| Key | Default | What it does |
|---|---|---|
| `instinctAudio` | `true` | Plays Instinct growls, breathing, heartbeat and the Feral howl. |
| `moonfallAudio` | `true` | Play the built-in Moonfall score and howl at the Blocks volume. |
| `transformSoundStyle` | `"moonlit"` | `"moonlit"` uses six bundled transformation sounds. `"classic"` restores the original wolf and ravager mixes. Each player can choose independently without a resource pack. The three Seismic Howl voices stay the same. |
| `playTrialMusic` | `true` | Plays background music during the Alpha Trial and Realm Trials. Saving `false` fades out the current track. Turning it back on resumes music in an ongoing trial. Music follows Minecraft's Master and Music volume sliders. |

### Trial music (audio)

Place the separate Trial Music ZIP in `resourcepacks/` and enable it in game. The mod registers the events. The pack supplies the audio and event mappings. Missing tracks leave vanilla music enabled.

#### Replacing tracks with a resource pack

Place any Ogg Vorbis replacements at the paths below in a resource pack with `pack.mcmeta` at its root. The Minecraft 1.20.1 resource pack format is `15`. Enable the pack above any other pack that replaces the same files. With the Trial Music pack enabled, these paths alone are enough to override individual tracks.

| Track | Path in the resource pack | `sounds.json` event key |
|---|---|---|
| Alpha ritual activation | `assets/howlingwerewolf/sounds/music/trial/alpha_activation.ogg` | `music.trial.alpha_activation` |
| Alpha hunter wave | `assets/howlingwerewolf/sounds/music/trial/alpha_hunters.ogg` | `music.trial.alpha_hunters` |
| Alpha phase 1 | `assets/howlingwerewolf/sounds/music/trial/alpha_phase1.ogg` | `music.trial.alpha_phase1` |
| Revived Alpha phase 2 | `assets/howlingwerewolf/sounds/music/trial/alpha_phase2.ogg` | `music.trial.alpha_phase2` |
| Overworld Realm Trial | `assets/howlingwerewolf/sounds/music/trial/stage_overworld.ogg` | `music.trial.stage_overworld` |
| Nether Realm Trial | `assets/howlingwerewolf/sounds/music/trial/stage_nether.ogg` | `music.trial.stage_nether` |
| End Realm Trial | `assets/howlingwerewolf/sounds/music/trial/stage_end.ogg` | `music.trial.stage_end` |

To point an event to a different file, define its key in `assets/howlingwerewolf/sounds.json`. Set `"replace": true` on the event and `"stream": true` on each sound object. Press **F3+T** after saving your changes. An active trial restarts its current track from the updated pack.

## Tips

- Restart the world or server after changing the three settlement and patrol switches. Structure generation applies to new chunks. Initial NPC spawns and replenishment also use these settings in existing chunks.
- On a multiplayer server, the server controls gameplay and world generation. Each client controls its own visuals.
- The command guide covers settings and checks for administrators. [Administrator command guide](ADMIN_COMMANDS.md)

## Skill effects (effects)

Open **Werewolf Progression → Skins & Animations → Motion & Effects** to adjust the settings below and transformation sounds. Pick a style, switch directions with the arrows, drag to rotate, scroll to zoom and scrub the timeline or click 1× for half speed. Cinematic marks contact, form exchange and release on the timeline. The preview shows body motion only. World particles, sound and camera movement play during actual shifts. Save settings writes local preferences. Back discards edits. These controls leave the equipped skin untouched and send no settings to the server.

New configurations use Cinematic and automatic third person. Existing `"dynamic"`, `"classic"` and disabled camera preferences persist. To try the new defaults, select Cinematic and Third person here.

Choose a style in the `[effects]` section of your local `config/howlingwerewolf-client.toml`. Both styles retain the four colored Scent Tracking outlines through walls, the leap targeting marker, casting sounds and smooth camera eye-height changes during transformation.

| Key | Default | What it does |
|---|---|---|
| `combatAnimationStyle` | `"enhanced"` | Controls both Werewolf animations (enhanced third-person unarmed claw combos and active-ability poses) and Silver-Oath Hunter animations (first/third-person 3-hit Silver Sword combos, Tier 4 guard stance, crossbow recoil, and skill casts; yields automatically to Epic Fight / Better Combat). Accepts lowercase `"enhanced"` or `"classic"`. |
| `visualStyle` | `"enhanced"` | Accepts the lowercase values `"enhanced"` and `"classic"`. Enhanced uses 3D skills, rituals and wards, spring scaling on transformation, crimson eyes during the surge and scent footprints. Classic uses vanilla-style particles, the two-layer scent wave and a redstone-dust trial boundary. |
| `cinematicTransformations` | `true` | Switch to third person during your own shifts with any of the three animation styles. The original view returns at the end. Press the perspective key (default F5) to end the entire transformation animation early. When disabled, you keep your current view. In first person, Cinematic and Dynamic animate the fur and claws on your empty main hand. |
| `transformAnimationStyle` | `"cinematic"` | `"cinematic"` covers 12 directed changes on Classic, Modern and Player Overlay. Human to Werewolf takes 9 seconds and Werewolf to Beast 7.2 seconds. Classic visuals or disabled screen effects use a fixed angle. `"dynamic"` uses Modern keyframes and first-person fur and claw transitions. Resource packs can replace `assets/howlingwerewolf/werewolf_animations/dynamic/` and reload with **F3+T**. Missing clips fall back to Classic. `"classic"` gives short procedural transitions. |
| `skillScreenEffects` | `true` | Also controls Moonfall terrain lighting, refraction and FOV changes. In Enhanced, enables heartbeat and crash vignettes, the scent direction arc, FOV pulses, camera shake and dynamic third-person pullback. Classic always uses the basic camera. |
| `instinctVisuals` | `true` | Shows the Instinct claw timer, red screen edges and stage warnings. |

See also: [Combat and progression](PROGRESSION.md)
