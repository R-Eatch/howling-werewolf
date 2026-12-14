# Configuration guide

[简体中文](CONFIG-zh.md) · [Back to README](../README.md)

This guide covers Howling Werewolf 1.6.9 for Minecraft 1.21.1 / NeoForge.

## Where the files are

| File | Who controls it |
|---|---|
| `config/howlingwerewolf-common.toml` | Server for gameplay, world generation, Beast Form, Instinct and Full Moon's Might. Local client copy for NPC eyes and equipment rendering. |
| `config/howlingwerewolf-client.toml` | Each player's own client. |

The game creates these files with default values. The common file has `[gameplay]`, `[worldGeneration]`, `[forms]`, `[instinct]` and `[fullMoon]` sections. The client file has `[interface]`, `[effects]` and `[audio]` sections.

All worlds share the global configuration. World-specific settings from earlier test builds are ignored. To keep custom values, copy them into the global common file.

## Gameplay (gameplay)

| Key | Default | Range | What it does |
|---|---|---|---|
| `enableMoonfall` | `true` | true / false | Allow Moonfall to advance the Overworld clock, including when daylight cycling is paused. Disabling hides the hint and prevents new calls. An active ritual will finish. |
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

## Beast Form

The server setting `forms.enableBeastForm` defaults to `true`. Players must still defeat the Alpha to unlock Beast Form. Setting it to `false` returns active Beasts to bipedal Werewolf Form and ends Primal Fury. Titles and trial progress stay intact, so players do not need to repeat the trial when the setting is enabled again.

## Instinct and the full moon

The server has two `[instinct]` settings. `enableInstinct` defaults to `true`. Turning it off clears Instinct and ends any active frenzy. `gainMultiplier` defaults to `1.0` and accepts 0–100. Set it to `2.0` to double gains or `0` to stop natural gains. Other Instinct settings from earlier test builds are ignored.

Run `/werewolf status` to check Instinct, stage, time remaining and current gain in English. Operators can [test each stage](ADMIN_COMMANDS.md#testing-instinct) directly.

| Condition | Effect on Instinct |
| --- | --- |
| Transformed with 7–10, 4–6 or 0–3 food | Gain 0.5, 1.5 or 3 per second respectively |
| Transformed below 30% health | Gain an extra 0.5 per second |
| Damaged by another living entity while transformed | Gain 4 per hit, at most once every 2 seconds |
| Full moon night in the Overworld | Gain ×1.5, recovery unchanged |
| Transformed and out of combat for 5 seconds with 11–14 or 15–20 food | Lose 1 or 3 per second respectively. Dealing or taking combat damage restarts the timer |
| Human form or allowed meat | Lose 5 per second in human form and a flat 20 per serving of meat |
| 0 to below 40, 40 to below 70 | Composed and Restless, respectively |
| 70 to below 100 | Bloodlust grants +10% melee damage and +10% movement speed while transformed. You retain control and active skills, but normally cannot revert voluntarily. Bloodlust ends when Instinct drops below 70 |
| Bipedal werewolf or Quadruped Wolf at 100 | Feral for 15 seconds. Haste III, +10% melee damage, +40% movement speed, automatic pursuit, form and skill locks |
| Beast Form at 100 | Primal Fury for 15 seconds with the same bonuses and full control |
| Feral or Primal Fury ends | Reset to 30 and block gains for 15 seconds. Recovery still works |

Level progress is `P = (level − 1) / (effective maximum − 1)`, or 0 if the maximum is 1. Gain scales with `gainMultiplier × (1 − 0.6P)`. Multiply by 0.8 after defeating the Alpha and by 1.5 on full moon nights in the Overworld. Recovery and duration stay fixed. Defeating the Alpha also allows reversion during Bloodlust unless moonbound and enables active skills while Feral.

Feral and Primal Fury replace the Bloodlust bonuses and hold Instinct at 100 until they end. Meat cannot shorten these timers.

Going Feral triggers a short howl and turns glowing eyes red. With no target in sight, you run in random directions, turning every 0.6–1.2 seconds or doubling back sooner if you hit a wall. You can still look around freely.

Your gaze locks onto the nearest visible foe or prey within 24 blocks. You chase it until it dies, leaves range or moves out of sight, then seek a new target. You must face the target with a fully charged attack and come within 1.5 blocks of its hitbox to strike, even with extended reach.

While Feral, each mob kill credited to you restores 1 food point and 2 health points (1 heart) without adding saturation. Players and armor stands do not count. Bloodlust and Primal Fury grant no such recovery.

**Leave an empty hotbar slot when going Feral.** Automatic attacks switch to an empty slot. With all nine slots full, you drop the entire stack in slot 2. A blocked drop cancels that attack. Use the entity type tag `#howlingwerewolf:feral_prey` to customize prey.

When Full Moon's Might takes effect on a transformed player in the Overworld, a message appears for about 3 seconds. The `extraHealing` value adds health points every 50 ticks. Disabling `enableFullMoonBuff` removes the bonus and its notification. Forced transformations and faster Instinct gains under the full moon still apply.

```toml
[instinct]
enableInstinct = true
gainMultiplier = 1.0

[fullMoon]
enableFullMoonBuff = true
damageMultiplier = 1.15
speedMultiplier = 1.08
extraHealing = 0.5
huntingXpMultiplier = 1.5
cooldownMultiplier = 0.8
```

## Client (interface)

| Key | Default | What it does |
|---|---|---|
| `progressionNightfall` | `false` | Shows the K progression screen on the dark Nightfall canvas; `false` uses the white Moonlight one. Switching with the crescent in the screen's top-right corner saves it automatically. |

`effects.instinctVisuals` controls the claw timer, red screen edges and stage warnings. `audio.instinctAudio` controls growls, breathing, heartbeat and the Feral howl. Both default to `true`. These preferences leave random movement, camera lock, pursuit, attacks and the full moon notification unchanged.

## Trial music (audio)

Place the separate Trial Music ZIP in `resourcepacks/` and enable it in game. The mod registers the events. The pack supplies the audio and event mappings. Missing tracks leave vanilla music enabled.

Edit the `[audio]` section of your local `config/howlingwerewolf-client.toml`.

| Key | Default | What it does |
|---|---|---|
| `formChangeSoundStyle` | `"wildcall"` | `"wildcall"` uses wolf howls and Beast roars. Choose `"classic"` for the six original cues. Independent of model and animation style. |
| `formChangeAudio` | `true` | Play form changes at the Players volume. |
| `moonfallAudio` | `true` | Play the built-in Moonfall score and howl at the Blocks volume. |
| `playTrialMusic` | `true` | Plays background music during the Alpha Trial and Realm Trials. Saving `false` fades out the current track. Turning it back on resumes music in an ongoing trial. Music follows Minecraft's Master and Music volume sliders. |

### Replacing tracks with a resource pack

Place any Ogg Vorbis replacements at the paths below in a resource pack with `pack.mcmeta` at its root. Enable the pack above any other pack that replaces the same files. With the Trial Music pack enabled, these paths alone are enough to override individual tracks.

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

Choose a style in the `[effects]` section of your local `config/howlingwerewolf-client.toml`. Both styles retain the four colored Scent Tracking outlines through walls, the leap targeting marker, casting sounds and the 12-tick eye-height easing.

| Key | Default | What it does |
|---|---|---|
| `visualStyle` | `"enhanced"` | Accepts the lowercase values `"enhanced"` and `"classic"`. Enhanced uses 3D skills, rituals and wards, spring scaling on transformation, crimson eyes during the surge and scent footprints. Classic uses vanilla-style particles, the two-layer scent wave and a redstone-dust trial boundary. |
| `transformAnimationStyle` | `"dynamic"` | Accepts the lowercase values `"dynamic"` and `"classic"`. Dynamic uses keyframed Modern entrances, Player Overlay reversal, rotation flourishes on Beast and Quadruped switches, and animated first-person fur/claw transitions (loaded from `assets/howlingwerewolf/werewolf_animations/dynamic/`, reloadable with **F3+T**). Classic uses procedural third-person transitions and instant first-person arm changes. |
| `skillScreenEffects` | `true` | Also controls Moonfall terrain lighting, refraction and FOV changes. In Enhanced, enables heartbeat and crash vignettes, the scent direction arc, FOV pulses, camera shake and dynamic third-person pullback. Classic always uses the basic camera. |

When upgrading from 1.5.6, `visualStyle` replaces `skillVisualEffects`. The new release reads `visualStyle` and defaults to Enhanced. If you previously disabled enhanced world effects, set `visualStyle = "classic"` explicitly. [Combat and progression](PROGRESSION.md)
