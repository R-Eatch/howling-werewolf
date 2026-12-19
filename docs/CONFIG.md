# Configuration guide

[简体中文](CONFIG-zh.md) · [Back to README](../README.md)

This guide covers Howling Werewolf 1.7.0 for Minecraft 26.3 / Fabric.

## Where the files are

| File | Who controls it |
|---|---|
| `config/howlingwerewolf-common.json` | Server for gameplay, world generation, Beast Form, Instinct and Full Moon's Might. Local client copy for NPC eyes and equipment rendering. |
| `config/howlingwerewolf-client.json` | Each player's own client. |

The game creates both JSON files with defaults. Use dotted keys such as `gameplay.werewolfClawDamageMultiplier` and `effects.visualStyle`.

All worlds share the global configuration files.

## Gameplay (gameplay)

| Key | Default | Range | What it does |
|---|---|---|---|
| `gameplay.enableMoonfall` | `true` | true / false | Only werewolves can start it, including in human form. Defeating the Alpha is optional. Allow Moonfall to advance the Overworld clock, including when daylight cycling is paused. Disabling hides the hint and prevents new calls. An active ritual will finish. |
| `gameplay.enableCompanions` | `true` | true / false | Master switch for merchants, recruitment and companion orders. When off, existing companions are put away without deleting their belongings, and hunts and cooldowns pause; everything resumes when it is turned back on. |
| `gameplay.enableCompanionSorting` | `true` | true / false | Switches sorting on its own. Turning it off only stops sorting; registered containers are kept and no items are moved. |
| `gameplay.companionSortingReach` | `32` | 3–64 | How far, in blocks, a companion can still sort a container it cannot walk up to. It always walks over when there is a way; 3 means it skips anything it cannot reach on foot. |
| `gameplay.npcModelSet` | `"modern"` | `modern` / `classic` | Model set for wild werewolves, spawn-egg werewolves, the Alpha and its summoned pack. `modern`: the Alpha and pack use the Ashen coat, and wild werewolves keep a random coat; `classic`: all of them use Adrian. Existing entities update after the config reloads; players' own skins are not affected. |
| `gameplay.npcGlowingEyes` | `true` | true / false | Controls glowing eyes on werewolf NPCs on this client. |
| `gameplay.additionalWerewolfMeatEntries` | `["*meat*", "#c:foods/raw_fish", "#c:foods/cooked_fish"]` | List of strings | Extra item IDs or tags that count as meat. Supports `*` wildcards. A leading `#` matches tags only. |
| `gameplay.wolfInfectionChance` | `0.10` | 0.0–1.0 | Chance that damage from an untamed vanilla wolf infects a human player. |
| `gameplay.feralWerewolfInfectionChance` | `0.20` | 0.0–1.0 | Chance that damage from a wild Feral Werewolf, Tribe Werewolf, or Tribe Chief infects a human player. Werewolves summoned by the Alpha never infect. |
| `gameplay.werewolfExperienceGainMultiplier` | `1.0` | 0.0–100.0 | Final multiplier on werewolf experience. Administrator XP commands are not affected. |
| `gameplay.werewolfClawDamageMultiplier` | `1.0` | 0.1–10.0 | Server multiplier for empty-hand claws and damaging Feral Leap landings. Long Claws and Bloody Bite inherit it once. The next attack or attribute refresh uses the reloaded value. Held weapons and Moonrend’s percentage are calculated separately. |
| `gameplay.maxWerewolfLevel` | `20` | 1–25 | Maximum werewolf level. If you lower it, saved levels above the new limit are brought down to it on load. |
| `gameplay.beastModeVoidDamage` | `false` | true / false | When `true`, Beast Form melee uses the out-of-world damage type; when `false`, it uses the same type as normal werewolf attacks. |
| `gameplay.alphaTrialDamageFrequencyLimitTicks` | `10` | 0 and up | Minimum gap, in ticks, between two hits that damage the Alpha Trial boss. 0 removes the extra limit. Attackerless damage that bypasses invulnerability, and the player's Beast Form void damage, are not limited. |
| `gameplay.preserveAlphaBadgeOnRevival` | `false` | true / false | When `true`, the Alpha Werewolf Badge is kept after it prevents a fatal hit, whatever the damage, `/kill` and the void included; a player saved from falling out of the world is returned to the last safe ground, else the respawn point (a respawn anchor is not drained), else the world spawn. When `false`, one badge is used up and the revival works like a Totem of Undying. |
| `gameplay.showWerewolfEquipment` | `true` | true / false | Draws worn armor and elytra on the normal werewolf model. Held items are always shown. `false` hides every werewolf's equipment on this machine and overrides "Equipment: shown" on the skin page. |
| `gameplay.enableWerewolfAutoStep` | `true` | true / false | Steps up automatically: 1.0 block as a Quadruped Wolf, 1.5 as a Werewolf and 2.0 as a Beast. `false` restores normal stepping. |
| `gameplay.preventWerewolfFullMoonSleep` | `false` | true / false | When `true`, a player with werewolf blood cannot sleep in the Overworld from dusk to dawn on a full-moon night. |

## World generation (worldGeneration)

| Key | Default | Range | What it does |
|---|---|---|---|
| `worldGeneration.generateSilverOre` | `true` | true / false | Generates silver ore in newly generated chunks. Existing chunks are not changed. |
| `worldGeneration.generateWolfsbane` | `true` | true / false | Generates Wolfsbane in newly generated chunks. Existing chunks are not changed. |
| `worldGeneration.generateHunterWatchtowers` | `true` | true / false | Generates new watchtowers and spawns wardens. Turning it off keeps existing towers and wardens and stops initial spawns and replacements at existing towers. |
| `worldGeneration.generateWerewolfTribes` | `true` | true / false | Generates new tribes and spawns residents. Turning it off keeps existing tribes and residents and stops initial spawns and replacements at existing tribes. |
| `worldGeneration.spawnVillageHunterPatrols` | `true` | true / false | Spawns and replenishes village hunter patrols. Turning it off keeps existing patrol members. |
| `worldGeneration.hunterSpawnWeightMultiplier` | `1.0` | 0.0–10.0 | Multiplier on the Hunter's natural spawn weight (25 by default); 0 turns natural spawning off. This is a relative weight, not a spawn chance. Rejoin the world after changing it. |
| `worldGeneration.feralWerewolfSpawnWeightMultiplier` | `1.0` | 0.0–10.0 | Multiplier on the Feral Werewolf's natural spawn weight (200 by default); 0 turns natural spawning off. The full-moon, night and light rules still apply. Rejoin the world after changing it. |
| `worldGeneration.wolfsbaneGenerationWeight` | `100` | 0–200 | How often Wolfsbane generates. 0 turns it off; 100 is the default rate (about one attempt per 8 taiga chunks or 22 forest chunks); 200 doubles it. |

## Beast Form

| Key | Default | What it does |
|---|---|---|
| `forms.enableBeastForm` | `true` | Allows Beast Form after defeating the Alpha. Disabling it returns active Beasts to bipedal Werewolf Form and ends Primal Fury. Re-enabling it restores access for players who have already unlocked Beast Form. |

## Instinct and the full moon

### Instinct (instinct)

| Key | Default | Range | What it does |
|---|---|---|---|
| `instinct.enableInstinct` | `true` | true / false | Enables Instinct. Turning it off clears Instinct and ends any active frenzy. |
| `instinct.gainMultiplier` | `1.0` | 0–10 | Scales Instinct gains. Set it to `2.0` to double gains or `0` to stop natural gains. |

Use the entity type tag `#howlingwerewolf:feral_prey` to customize Feral prey. Press **K** → **Werewolf Traits** for in-game mechanics, or use `/werewolf setinstinct` and `/werewolf status` for testing.

### Full Moon's Might (fullMoon)

| Key | Default | What it does |
|---|---|---|
| `fullMoon.enableFullMoonBuff` | `true` | Enables Full Moon's Might and its brief notification for transformed players on Overworld full-moon nights. |

Full Moon's Might uses fixed bonuses. Press **K** and open the transformation chapter for the in-game details.

## Client (interface)

| Key | Default | What it does |
|---|---|---|
| `interface.progressionNightfall` | `false` | Shows the K progression screen on the dark Nightfall canvas; `false` uses the white Moonlight one. Switching with the crescent in the screen's top-right corner saves it automatically. |

## Client audio (audio)

Edit the `audio.*` section of your local `config/howlingwerewolf-client.json`.

| Key | Default | What it does |
|---|---|---|
| `audio.instinctAudio` | `true` | Plays Instinct growls, breathing, heartbeat and the Feral howl. |
| `audio.moonfallAudio` | `true` | Play the built-in Moonfall score and howl at the Blocks volume. |
| `audio.playTrialMusic` | `true` | Plays background music during the Alpha Trial and Realm Trials. Saving `false` fades out the current track. Turning it back on resumes music in an ongoing trial. Music follows Minecraft's Master and Music volume sliders. |

### Trial music (audio)

Place the separate Trial Music ZIP in `resourcepacks/` and enable it in game. The mod registers the events. The pack supplies the audio and event mappings. Missing tracks leave vanilla music enabled.

#### Replacing tracks with a resource pack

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

Choose a style in the `effects.*` section of your local `config/howlingwerewolf-client.json`. Both styles retain the four colored Scent Tracking outlines through walls, the leap targeting marker, casting sounds and smooth camera eye-height changes during transformation.

| Key | Default | What it does |
|---|---|---|
| `effects.combatAnimationStyle` | `"enhanced"` | Enhanced third-person unarmed claw attacks and active-ability animations; leaves first-person rendering and hit mechanics unchanged. Accepts lowercase `"enhanced"` or `"classic"`; choose `"classic"` for original poses. |
| `effects.visualStyle` | `"enhanced"` | Accepts the lowercase values `"enhanced"` and `"classic"`. Enhanced uses 3D skills, rituals and wards, spring scaling on transformation, crimson eyes during the surge and scent footprints. Classic uses vanilla-style particles, the two-layer scent wave and a redstone-dust trial boundary. |
| `effects.transformAnimationStyle` | `"dynamic"` | Accepts the lowercase values `"dynamic"` and `"classic"`. Dynamic uses keyframed Modern entrances, Player Overlay reversal, rotation flourishes on Beast and Quadruped switches, and animated first-person fur/claw transitions (loaded from `assets/howlingwerewolf/werewolf_animations/dynamic/`, reloadable with **F3+T**). Classic uses procedural third-person transitions and instant first-person arm changes. |
| `effects.skillScreenEffects` | `true` | Also controls Moonfall's FOV changes. Ritual lights and shockwaves use world geometry on this version. In Enhanced, enables heartbeat and crash vignettes, the scent direction arc, FOV pulses, camera shake and dynamic third-person pullback. Classic always uses the basic camera. |
| `effects.instinctVisuals` | `true` | Shows the Instinct claw timer, red screen edges and stage warnings. |

See also: [Combat and progression](PROGRESSION.md)

Run `/reload` after editing `gameplay.werewolfClawDamageMultiplier` on the server. The next attack or attribute refresh uses the new value.
