# Configuration guide

[简体中文](CONFIG-zh.md) · [Back to README](../README.md)

This guide covers Howling Werewolf 1.6.5 for Minecraft 1.21.1 / NeoForge.

## Where the files are

| File | Who controls it |
|---|---|
| `config/howlingwerewolf-common.toml` | Server for gameplay and world generation. Local client copy for NPC eyes and equipment rendering. |
| `config/howlingwerewolf-client.toml` | Each player's own client. |

The game creates both files with defaults. The common file has `[gameplay]` and `[worldGeneration]` sections. The client file has `[interface]` and `[effects]` sections.

## Gameplay (gameplay)

| Key | Default | Range | What it does |
|---|---|---|---|
| `enableCompanions` | `true` | true / false | Master switch for merchants, recruitment and companion orders. When off, existing companions are put away without deleting their belongings, and hunts and cooldowns pause; everything resumes when it is turned back on. |
| `enableCompanionSorting` | `true` | true / false | Switches sorting on its own. Turning it off only stops sorting; registered containers are kept and no items are moved. |
| `companionSortingReach` | `32` | 3–64 | How far, in blocks, a companion can still sort a container it cannot walk up to. It always walks over when there is a way; 3 means it skips anything it cannot reach on foot. |
| `npcModelSet` | `"modern"` | `modern` / `classic` | Model set for wild werewolves, spawn-egg werewolves, the Alpha and its summoned pack. `modern`: the Alpha and pack use the Ashen coat, and wild werewolves keep a random coat; `classic`: all of them use Adrian. Existing entities update after the config reloads; players' own skins are not affected. |
| `npcGlowingEyes` | `true` | true / false | Controls glowing eyes on werewolf NPCs on this client. |
| `additionalWerewolfMeatEntries` | `["*meat*", "#c:foods/raw_fish", "#c:foods/cooked_fish"]` | List of strings | Extra item IDs or tags that count as meat. Supports `*` wildcards. A leading `#` matches tags only. |
| `wolfInfectionChance` | `0.10` | 0.0–1.0 | Chance that damage from an untamed vanilla wolf infects a human player. |
| `feralWerewolfInfectionChance` | `0.20` | 0.0–1.0 | Chance that damage from a wild Feral Werewolf, Tribe Werewolf, or Tribe Chief infects a human player. Werewolves summoned by the Alpha never infect. |
| `werewolfExperienceGainMultiplier` | `1.0` | 0.0–100.0 | Final multiplier on werewolf experience. Administrator XP commands are not affected. |
| `werewolfClawDamageMultiplier` | `1.0` | 0.1–10.0 | Server multiplier for empty-hand claws and damaging Feral Leap landings. Long Claws and Bloody Bite inherit it once. The next attack or attribute refresh uses the reloaded value. Held weapons and Moonrend’s percentage are calculated separately. |
| `maxWerewolfLevel` | `20` | 1–25 | Maximum werewolf level. If you lower it, saved levels above the new limit are brought down to it on load. |
| `beastModeVoidDamage` | `false` | true / false | When `true`, Beast Form melee uses the out-of-world damage type; when `false`, it uses the same type as normal werewolf attacks. |
| `alphaTrialDamageFrequencyLimitTicks` | `10` | 0 and up | Minimum gap, in ticks, between two hits that damage the Alpha Trial boss. 0 removes the extra limit. Attackerless damage that bypasses invulnerability, and the player's Beast Form void damage, are not limited. |
| `preserveAlphaBadgeOnRevival` | `false` | true / false | When `true`, the Alpha Werewolf Badge is kept after it prevents a fatal hit, whatever the damage, `/kill` and the void included; a player saved from falling out of the world is returned to the last safe ground, else the respawn point (a respawn anchor is not drained), else the world spawn. When `false`, one badge is used up and the revival works like a Totem of Undying. |
| `showWerewolfEquipment` | `true` | true / false | Draws worn armor and elytra on the normal werewolf model. Held items are always shown. `false` hides every werewolf's equipment on this machine and overrides "Equipment: shown" on the skin page. |
| `enableWerewolfAutoStep` | `true` | true / false | Steps up automatically: 1.0 block as a Quadruped Wolf, 1.5 as a Werewolf and 2.0 as a Beast. `false` restores normal stepping. |
| `preventWerewolfFullMoonSleep` | `false` | true / false | When `true`, a player with werewolf blood cannot sleep in the Overworld on a full-moon night (from dusk, tick 12000, until morning), so the full moon cannot be skipped. |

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

## Client (interface)

| Key | Default | What it does |
|---|---|---|
| `progressionNightfall` | `false` | Shows the K progression screen on the dark Nightfall canvas; `false` uses the white Moonlight one. Switching with the crescent in the screen's top-right corner saves it automatically. |

## Tips

- Restart the world or server after changing the three settlement and patrol switches. Structure generation applies to new chunks. Initial NPC spawns and replenishment also use these settings in existing chunks.
- On a multiplayer server, the server controls gameplay and world generation. Each client controls its own visuals.
- The command guide covers settings and checks for administrators. [Administrator command guide](ADMIN_COMMANDS.md)

## Skill effects (effects)

Choose a style in the `[effects]` section of your local `config/howlingwerewolf-client.toml`. Both styles retain the four colored Scent Tracking outlines through walls, the leap targeting marker, casting sounds and the 12-tick eye-height easing.

| Key | Default | What it does |
|---|---|---|
| `visualStyle` | `"enhanced"` | Accepts the lowercase values `"enhanced"` and `"classic"`. Enhanced uses 3D skills, rituals, sky orbs and wards, spring scaling on transformation, crimson eyes during the surge and scent footprints. Classic uses vanilla-style particles, the two-layer scent wave and a redstone-dust trial boundary. |
| `skillScreenEffects` | `true` | In Enhanced, enables heartbeat and crash vignettes, the scent direction arc, FOV pulses, camera shake and dynamic third-person pullback. Classic always uses the basic camera. |
| `transformAnimationStyle` | `"dynamic"` | Accepts `"dynamic"` (default) or `"classic"`. Dynamic plays hot-reloadable keyframed clips and rotation flourishes for all four Modern forms (from `assets/howlingwerewolf/werewolf_animations/dynamic/`, reloaded with **F3+T**), reverse-plays the Modern Player Overlay exit, and animates first-person fur-growth and claw-morph transitions on an empty main hand. Classic uses procedural third-person pose transitions and instant first-person arm switching. |

When upgrading from 1.5.6, `visualStyle` replaces `skillVisualEffects`. The new release reads `visualStyle` and defaults to Enhanced. If you previously disabled enhanced world effects, set `visualStyle = "classic"` explicitly. [Combat and progression](PROGRESSION.md)
