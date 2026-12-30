# 配置文件指南

[English](CONFIG.md) · [返回 README](../README-zh.md)

本页适用于月厄狼人 1.8.6（Minecraft 1.20.1 / Forge）。

## 文件位置

| 文件 | 由谁决定 |
|---|---|
| `config/howlingwerewolf-common.toml` | 玩法、世界生成、野兽形态、野性值、满月赐福与银誓猎人体系由服务端决定。NPC 发光眼和装备渲染读取本地客户端的文件。 |
| `config/howlingwerewolf-client.toml` | 每位玩家自己的客户端。 |

游戏会自动生成配置文件并填入默认值。通用文件分为 `[gameplay]`、`[worldGeneration]`、`[forms]`、`[instinct]`、`[fullMoon]` 和 `[hunter]`，客户端文件分为 `[interface]`、`[effects]` 和 `[audio]`。

所有存档共用全局配置文件。

## 玩法（gameplay）

| 键 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `enableMoonfall` | `true` | true / false | 只有具有狼人血脉的玩家可以启动，人形下也可以，无需击败 Alpha。 允许启动噬昼，推进整个主世界的时间，昼夜循环暂停时也生效。关闭后隐藏相关提示并阻止新仪式，已开始的仪式会继续完成。 |
| `enableCompanions` | `true` | true / false | 商人、招募和随从指令的总开关。关闭后已有随从会暂时收起，背包物品不会删除，狩猎和冷却暂停；重新开启后恢复。 |
| `enableCompanionSorting` | `true` | true / false | 单独开关整理功能。关闭只停止整理，不删除已登记的容器，也不移动物品。 |
| `companionSortingReach` | `32` | 3–64 | 随从走不到跟前时，仍可隔空整理的最远距离（格）。能走到时随从总会走过去；设为 3 表示走不到就跳过。 |
| `npcModelSet` | `"modern"` | `modern` / `classic` | 两套模型各有九种对应毛色。野生狼人、刷怪蛋狼人和 Alpha 随机并保存毛色，召唤的援军继承 Alpha 的毛色。同一部落的成员和酋长沿用部落毛色。重载配置只切换外观，不改变玩家皮肤。旧实体若仅保存 Modern 毛色，Classic 会使用对应配色。 |
| `npcGlowingEyes` | `true` | true / false | 控制本客户端上的狼人 NPC 眼睛是否发光。 |
| `additionalWerewolfMeatEntries` | `["*meat*", "#c:foods/raw_fish", "#c:foods/cooked_fish"]` | 字符串列表 | 狼人可额外食用的物品 ID 或标签。支持 `*` 通配符，`#` 开头只匹配标签。 |
| `wolfInfectionChance` | `0.10` | 0.0–1.0 | 未驯服的原版狼伤害人类玩家时的感染几率。 |
| `feralWerewolfInfectionChance` | `0.20` | 0.0–1.0 | 野生失控狼人、部落狼人或部落酋长伤害人类玩家时的感染几率。Alpha 召唤的狼人不会感染。 |
| `werewolfExperienceGainMultiplier` | `1.0` | 0.0–100.0 | 狼人经验的最终倍率，不影响管理员经验命令。 |
| `alphaBadgeExperiencePerMinute` | `5` | 0–10000 | 每 1200 刻发放的徽章经验，乘以 `werewolfExperienceGainMultiplier`，不受狩猎的 0.7 系数或满月狩猎加成影响。多枚不叠加，小数结转。设为 0 只关闭徽章经验，保留复起。 |
| `werewolfClawDamageMultiplier` | `1.0` | 0.1–10.0 | 服务端空手爪击和有伤害的野性飞跃落地倍率。长爪和血腥撕咬从爪伤继承一次倍率。服务端重载后，下次攻击或属性刷新即生效。剑斧等武器和裂月百分比独立结算。 |
| `maxWerewolfLevel` | `20` | 1–25 | 狼人等级上限。调低后限制生效等级和等级提供的点数，保留存档等级。调高上限后恢复。 |
| `beastModeVoidDamage` | `false` | true / false | 为 `true` 时，野兽形态的近战改用虚空伤害类型；为 `false` 时与普通狼人攻击相同。 |
| `alphaTrialDamageFrequencyLimitTicks` | `10` | 0 起 | Alpha 试炼 Boss 两次受伤之间的最短间隔（游戏刻）。0 表示不额外限制。无来源且无视无敌时间的伤害、玩家野兽形态造成的虚空伤害不受此限。 |
| `preserveAlphaBadgeOnRevival` | `false` | true / false | 为 `true` 时，Alpha 狼人徽章抵挡致命伤害后不被消耗，且不看伤害类型（包括 `/kill` 和虚空）；掉出世界被救下的玩家会回到最近的安全地面，其次是重生点（不消耗重生锚），再次是世界出生点。为 `false` 时消耗一枚，复活效果与不死图腾相同。 |
| `showWerewolfEquipment` | `true` | true / false | 是否在普通狼人形态的模型上画出护甲和鞘翅。手持物品总会显示。设为 `false` 会在本机隐藏所有狼人的装备，优先于“皮肤和动画”页的“装备：显示”。 |
| `enableWerewolfAutoStep` | `true` | true / false | 自动跨越台阶：四足狼 1.0 格、狼人 1.5 格、野兽 2.0 格。`false` 恢复原版高度。 |
| `preventWerewolfFullMoonSleep` | `false` | true / false | 为 `true` 时，拥有狼人血脉的玩家在主世界满月夜从黄昏到天亮无法入睡。 |
| `enableAlphaIntimidation` | `true` | true / false | 允许变身后的 Alpha 狼人震慑普通敌对生物，使其主动逃离。 |
| `alphaIntimidationRadius` | `10.0` | 2.0–32.0 | 双足或四足形态 Alpha 狼人震慑普通敌对生物的生效半径（格）。 |
| `beastAlphaIntimidationRadius` | `16.0` | 2.0–48.0 | 野兽形态 Alpha 狼人震慑普通敌对生物的生效半径（格）。 |
| `alphaFearImmuneEntities` | `[]` | 实体类型 ID 列表 | 额外免受 Alpha 威慑的生物。示例为 `["minecraft:zombie", "minecraft:creeper"]`，也支持模组的完整实体 ID。名单中的生物不会被驱离，仍可锁定 Alpha。清空列表会保留内置豁免及 `#howlingwerewolf:alpha_fear_immune` 标签。此项不影响震岳狼嚎的击退。 |

## 世界生成（worldGeneration）

| 键 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `generateSilverOre` | `true` | true / false | 在新生成的区块中生成银矿，不改动已有区块。 |
| `generateWolfsbane` | `true` | true / false | 在新生成的区块中生成狼毒花，不改动已有区块。 |
| `generateHunterWatchtowers` | `true` | true / false | 生成新守望塔与银誓守卫。关闭后保留已有塔和守卫，旧塔也停止首次刷新与补员。 |
| `generateWerewolfTribes` | `true` | true / false | 生成新狼人部落与居民。关闭后保留已有部落和居民，旧部落也停止首次刷新与补员。 |
| `spawnVillageHunterPatrols` | `true` | true / false | 在村庄组建并补充猎人巡逻队。关闭后保留现有巡逻队员。 |
| `hunterSpawnWeightMultiplier` | `1.0` | 0.0–10.0 | 猎人自然生成权重（默认 25）的倍率；0 关闭自然生成。这是相对权重，不是生成概率。修改后需重新进入世界。 |
| `feralWerewolfSpawnWeightMultiplier` | `1.0` | 0.0–10.0 | 失控狼人自然生成权重（默认 200）的倍率；0 关闭自然生成。满月、夜晚和亮度规则仍然生效。修改后需重新进入世界。 |
| `wolfsbaneGenerationWeight` | `100` | 0–200 | 狼毒花生成频率。0 不生成；100 为默认频率（约每 8 个针叶林区块或 22 个森林区块尝试一次）；200 为两倍。 |

## 野兽形态

| 键 | 默认值 | 说明 |
|---|---|---|
| `enableBeastForm` | `true` | 允许击败 Alpha 的玩家使用野兽形态。关闭后，野兽形态的玩家会恢复为双足狼人，原始狂怒随之结束。重新开启后，已解锁的玩家可再次使用野兽形态。 |

## 野性值与满月

### 野性值（instinct）

| 键 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `enableInstinct` | `true` | true / false | 启用野性值。关闭后会清空野性值并解除失控。 |
| `gainMultiplier` | `1.0` | 0–10 | 调整野性值增长。设为 `2.0` 会让增长翻倍，设为 `0` 会停止自然增长。 |

可用实体类型标签 `#howlingwerewolf:feral_prey` 自定义失控猎物范围；具体机制可在游戏内按 **K** 打开「狼人特性」查看，管理员可用 `/hw werewolf setinstinct` 与 `/hw werewolf status`（或 `/howlingwerewolf ...`）调试。

### 满月赐福（fullMoon）

| 键 | 默认值 | 说明 |
|---|---|---|
| `enableFullMoonBuff` | `true` | 允许变身者在主世界满月夜获得「满月赐福」，生效时会短暂显示文字提示。 |

赐福加成采用固定数值，按 **K** 打开「变身与满月」可查看详情。

## 银誓猎人（hunter）

`[hunter]` 节的全部配置均由服务端权威控制并在热重载时自动同步到客户端，且与 `[worldGeneration]` 中的猎人 NPC 世界生成相互独立。

| 键 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `disableHunterPath` | `false` | true / false | 设为 `true` 时，禁用转变为银誓猎人（狼毒花药水或命令）并暂停整条猎人体系：主动战技、技能升级、银誓淬火砧锻造、狩猎契约、淬火砧 Alpha 试炼、村庄狼群守卫战、声望交易折扣、狼牙掉落与 1–4 阶装备加成。已有猎人存档进度会安全冻结而非删除，重新设为 `false` 即可恢复；不影响猎人 NPC 世界生成与狼人试炼。 |
| `maxHunterTier` | `3` | 0–3 | 银誓猎人最高生效阶层。调低后截断当前生效阶层、技能解锁与高阶装备穿戴上限，不删除存档历史进度。 |
| `enableTier4Weapons` | `true` | true / false | 启用淬火砧 Alpha 试炼供品召唤以及 4 阶（弑月终阶）武器升阶与使用。关闭会安全中止进行中的猎人 Alpha 试炼，保留已击败标记。 |
| `enableHunterGearForging` | `true` | true / false | 启用银誓淬火砧的强化、月银淬粉重铸词条、修补套件修复与装备升阶功能。 |
| `silverWeaponWerewolfMultiplier` | `1.3` | 1.0–3.0 | 银剑与银誓猎弩对狼人阵营目标的统一基础伤害倍率（高阶武器在此基础上等比例缩放）。 |
| `hunterArmorWerewolfDrCap` | `0.20` | 0.0–0.60 | 银鞣狼皮猎人护甲与词条对狼人专项减伤的叠加总上限（`0.20` 即 20%）。 |
| `enableTier4SwordVoidDamage` | `true` | true / false | 允许 4 阶银剑在近战命中时附加额外月蚀虚空（无视普通物理免伤）伤害，用于对策满级 Alpha / 野兽形态。 |
| `enableTier4SwordBlock` | `true` | true / false | 允许 4 阶银剑右键架剑进行正面盾牌式格挡。 |
| `enableHunterSkills` | `true` | true / false | 启用猎人三大主动战技（猎手鹰眼 / 狼毒银网 / 净月审判）与技能升级。关闭会清除激活中的技能状态与结界，不删除已升级的技能等级。 |
| `hunterSkillCooldownMultiplier` | `1.0` | 0.0–5.0 | 猎人主动战技的冷却倍率；设为 `0.0` 表示无技能冷却。 |
| `enableHunterTrials` | `true` | true / false | 启用 1–3 阶狩猎契约晋升试炼与淬火砧 Alpha 试炼。关闭会安全中止进行中的猎人试炼。 |
| `trialContractCooldownDays` | `1` | 0–30 | 激活任意狩猎契约后的共享冷却（MC 日）；`0` 为关闭冷却。 |
| `enableVillageWolfSiege` | `true` | true / false | 启用猎人村庄狼群守卫战（当 `disableHunterPath = true` 时自动停用）。 |
| `villageSiegeNaturalChance` | `0.03` | 0.0–1.0 | 猎人夜间驻留村庄时每 2 分钟自然触发狼群袭击的概率（满月夜为 1.5 倍）；设为 `0` 仅允许手动触发。 |
| `villageSiegeCooldownDays` | `5` | 0–30 | 同一村庄两次自然触发袭击之间的最短间隔（MC 日）。 |
| `villageSiegeManualCooldownDays` | `1` | 0–30 | 摇钟或向守月人协同手动开启守卫战后的个人冷却（MC 日）；`0` 为关闭冷却。 |
| `enableTribeChiefSiegeBan` | `false` | true / false | 旧配置升级到版本 3 时会重置为关闭，需要禁贸请在升级后重新开启。为 `true` 时，赢得过村庄守卫战的银誓猎人将被狼人部落酋长拒绝交易，直至破誓脱离猎人阵营。 |

### 猎人装备单条强化词条数值（`hunter.affixes`）

每级强化词条提供的单级增量，全部 18 项均会在服务端重载时自动同步到客户端，实时反映在装备提示与淬火砧预览卡片中。

| 键 | 默认值 | 范围 | 适用装备与属性 |
|---|---|---|---|
| `armorPerRank` | `0.25` | 0.0–5.0 | 银鞣狼皮护甲（护甲值） |
| `toughnessPerRank` | `0.25` | 0.0–5.0 | 银鞣狼皮护甲（盔甲韧性） |
| `werewolfDrPerRank` | `0.005` | 0.0–0.15 | 银鞣狼皮护甲（对狼人减伤，0.005 = +0.5%） |
| `maxHealthPerRank` | `0.50` | 0.0–10.0 | 银鞣狼皮护甲（最大生命值） |
| `moveSpeedPerRank` | `0.015` | 0.0–0.20 | 银鞣狼皮护甲（移动速度，0.015 = +1.5%） |
| `knockbackResistPerRank` | `0.04` | 0.0–0.25 | 银鞣狼皮护甲（击退抗性，0.04 = +4%） |
| `swordAttackDamagePerRank` | `0.55` | 0.0–10.0 | 银剑（攻击伤害） |
| `swordAttackSpeedPerRank` | `0.06` | 0.0–1.0 | 银剑（攻击速度） |
| `swordLifestealPerRank` | `0.015` | 0.0–0.15 | 银剑（生命偷取，0.015 = +1.5%） |
| `swordHeldSpeedPerRank` | `0.02` | 0.0–0.20 | 银剑（手持移动速度，0.02 = +2%） |
| `swordCritPerRank` | `0.04` | 0.0–0.25 | 银剑（白银暴击率，0.04 = +4%） |
| `swordWerewolfDmgPerRank` | `0.025` | 0.0–0.50 | 银剑（对狼人额外伤害倍率，0.025 = +2.5%） |
| `crossbowBoltDamagePerRank` | `0.05` | 0.0–0.50 | 银誓猎弩（弩箭伤害，0.05 = +5%） |
| `crossbowReloadSpeedPerRank` | `1.0` | 0.0–5.0 | 银誓猎弩（装填缩短刻数，每级 -1 刻） |
| `crossbowLifestealPerRank` | `0.015` | 0.0–0.15 | 银誓猎弩（生命偷取，0.015 = +1.5%） |
| `crossbowHeldSpeedPerRank` | `0.025` | 0.0–0.20 | 银誓猎弩（手持移动速度，0.025 = +2.5%） |
| `crossbowCritPerRank` | `0.04` | 0.0–0.25 | 银誓猎弩（白银暴击率，0.04 = +4%） |
| `crossbowWerewolfDmgPerRank` | `0.03` | 0.0–0.50 | 银誓猎弩（对狼人额外伤害倍率，0.03 = +3%） |

### 装备升级与进阶经验消耗（`hunter.forgeXp`）

| 键 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `tier0EnhanceXpLevels` | `1` | 0–100 | 0 阶装备每次淬炼强化消耗的经验等级。 |
| `tier1EnhanceXpLevels` | `2` | 0–100 | 1 阶装备每次淬炼强化消耗的经验等级。 |
| `tier2EnhanceXpLevels` | `3` | 0–100 | 2 阶装备每次淬炼强化消耗的经验等级。 |
| `ascendToTier1XpLevels` | `6` | 0–100 | 装备从 0 阶进阶至 1 阶消耗的经验等级。 |
| `ascendToTier2XpLevels` | `12` | 0–100 | 装备从 1 阶进阶至 2 阶消耗的经验等级。 |
| `ascendToTier3XpLevels` | `18` | 0–100 | 装备从 2 阶进阶至 3 阶消耗的经验等级。 |
| `ascendToTier4XpLevels` | `30` | 0–100 | 3 阶武器进阶至 4 阶（弑月终阶）消耗的经验等级。 |

> `howlingwerewolf-common.toml` 顶层会自动维护 `configVersion` 版本号：升级时保留自定义经验消耗。旧配置中的酋长禁贸开关会在迁移到版本 3 时关闭一次。

### 猎人升阶被动数值（`hunter.passives`）

| 键 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `tier1HostileDamageBonus` | `0.05` | 0.0–1.0 | 1 阶猎人手持白银武器对敌对生物与狼人的被动增伤（+5%）。 |
| `tier2HostileDamageBonus` | `0.10` | 0.0–1.0 | 2 阶猎人手持白银武器对敌对生物与狼人的被动增伤（+10%）。 |
| `tier3HostileDamageBonus` | `0.15` | 0.0–1.0 | 3 阶猎人手持白银武器对敌对生物与狼人的被动增伤（+15%）。 |
| `tier1NaturalDamageReduction` | `0.02` | 0.0–0.50 | 1 阶猎人自带的自然伤害减免（2%）。 |
| `tier2NaturalDamageReduction` | `0.04` | 0.0–0.50 | 2 阶猎人自带的自然伤害减免（4%）。 |
| `tier3NaturalDamageReduction` | `0.06` | 0.0–0.50 | 3 阶猎人自带的自然伤害减免（6%）。 |

## 客户端（interface）

| 键 | 默认值 | 说明 |
|---|---|---|
| `progressionNightfall` | `false` | 设为 `true` 时，K 进阶界面与猎人界面使用深色「夜幕」画布。默认使用白色「月白」。点击界面右上角的月牙切换会自动保存。 |
| `hunterHudOverlay` | `true` | 在屏幕左下角显示生效中的猎人主动战技计时 HUD（猎手鹰眼 / 净月审判）。 |
| `skillWheelMode` | `"hold"` | 技能轮盘（默认 `Left Alt`）触发方式：`"hold"` 按住呼出并甩鼠标松手释放，或 `"toggle"` 单击开关。 |
| `skillWheelKeepMoving` | `true` | 打开技能轮盘期间是否保持 `WASD` 与跳跃移动输入。 |
| `skillWheelSound` | `true` | 技能轮盘切换扇区、确认与取消时播放轻柔交互音效。 |

## 客户端音频（audio）

编辑本地 `config/howlingwerewolf-client.toml` 的 `[audio]` 节。

| 键 | 默认值 | 说明 |
|---|---|---|
| `instinctAudio` | `true` | 播放野性值相关的低吼、喘息、心跳和失控狼嚎。 |
| `moonfallAudio` | `true` | 播放噬昼仪式的内置声景与狼嚎，音量跟随方块滑块。 |
| `transformSoundStyle` | `"moonlit"` | `"moonlit"` 使用内置的「月辉」六种变身音效，`"classic"` 使用原版狼声与劫掠兽的组合。每位玩家单独选择，无需资源包。此项不改变震岳狼嚎的三种声线。 |
| `playTrialMusic` | `true` | 在 Alpha 试炼和三界试炼期间播放背景音乐。保存为 `false` 后，当前曲目会淡出。重新开启后，正在进行的试炼会恢复音乐。音量由 Minecraft 的主音量和音乐滑块控制。 |

### 试炼音乐

将单独下载的试炼音乐 ZIP 放入 `resourcepacks/` 并在游戏内启用。模组只注册声音事件，音频和事件映射均由资源包提供。缺少曲目时会保留原版音乐。

#### 用资源包替换曲目

在资源包根目录放置 `pack.mcmeta`，再把 Ogg Vorbis 音频按下表的路径放入资源包。Minecraft 1.20.1 的资源包格式为 `15`。已启用试炼音乐包时，可只替换想改的曲目。启用资源包后，将它放在其他会替换相同文件的资源包上方。

| 曲目 | 资源包内路径 | `sounds.json` 事件键 |
|---|---|---|
| Alpha 仪式激活 | `assets/howlingwerewolf/sounds/music/trial/alpha_activation.ogg` | `music.trial.alpha_activation` |
| Alpha 猎人波次 | `assets/howlingwerewolf/sounds/music/trial/alpha_hunters.ogg` | `music.trial.alpha_hunters` |
| Alpha 第一阶段 | `assets/howlingwerewolf/sounds/music/trial/alpha_phase1.ogg` | `music.trial.alpha_phase1` |
| Alpha 复起后第二阶段 | `assets/howlingwerewolf/sounds/music/trial/alpha_phase2.ogg` | `music.trial.alpha_phase2` |
| 主世界试炼 | `assets/howlingwerewolf/sounds/music/trial/stage_overworld.ogg` | `music.trial.stage_overworld` |
| 下界试炼 | `assets/howlingwerewolf/sounds/music/trial/stage_nether.ogg` | `music.trial.stage_nether` |
| 末地试炼 | `assets/howlingwerewolf/sounds/music/trial/stage_end.ogg` | `music.trial.stage_end` |

如需让某个事件指向其他文件，可在 `assets/howlingwerewolf/sounds.json` 中定义对应事件键，并在事件上设 `"replace": true`，在每个声音对象上设 `"stream": true`。保存后按 **F3+T**，正在进行的试炼会从更新后的资源包重新播放当前曲目。

## 修改建议

- 修改这三个建筑和巡逻队开关后请重启世界或服务器。建筑生成影响新区块，居民与巡逻队的首次刷新和补员也受旧区块内的开关控制。
- 多人游戏的玩法和世界生成由服务端控制。每位玩家可自行调节画面效果。
- 命令指南收录了管理员可用的设置和检查命令。 [管理员命令指南](ADMIN_COMMANDS-zh.md)

## 技能特效（effects）

从 **狼人进阶 → 皮肤和动画 → 变身与特效** 可调整以下选项及变身音效。左侧选择风格，右侧用箭头切换方向，拖动模型旋转，滚轮缩放，拖动进度条或点 1× 切到半速。电影般的动画在时间轴上标出落地、换形和起身三个时刻。这里仅预览模型动作，世界粒子、音效与实际运镜在变身时播放。点「保存设置」写入本机配置，返回则放弃更改。不会改变已穿戴的皮肤或向服务器发送设置。

新配置默认启用第三人称和「电影般的」。旧配置中已有的 `"dynamic"`、`"classic"` 和关闭自动切镜的选择会保留。想体验新版时，在此页选「电影般的」和「切到第三人称」。

在本地 `config/howlingwerewolf-client.toml` 的 `[effects]` 节里设置风格。两个风格都保留四种阵营色隔墙轮廓、飞跃落点瞄准盘、施法音效以及变身时的眼高缓动。

| 键 | 默认值 | 说明 |
|---|---|---|
| `combatAnimationStyle` | `"enhanced"` | 同时控制狼人动作（第三人称空手挥爪连段与主动技能动作）以及银誓猎人动作（第一/第三人称银剑三段连斩、4 阶格挡架势、猎弩后坐力与技能施法；检测到史诗战斗 / Better Combat 等模组时会自动让渡挥剑动作）。仅接受小写 `"enhanced"` 或 `"classic"`；填 `"classic"` 恢复原有动作。 |
| `visualStyle` | `"enhanced"` | 仅接受小写 `"enhanced"` 或 `"classic"`。增强风格使用立体技能、仪式和结界、变身弹性缩放、狂化血瞳及气味兽迹。经典风格采用原版风格粒子、双层风息环和试炼红石尘边界。 |
| `cinematicTransformations` | `true` | 自动切到第三人称，适用于三个系列。仅自己的变身会切换镜头。结束时恢复原视角，按切换视角键（默认 F5）会提前结束整段变身动画。关闭后保持当前视角。选择电影般的或动态动画时，第一人称下的空主手会随变身长出或收回毛发与利爪。 |
| `transformAnimationStyle` | `"cinematic"` | `"cinematic"` 为 12 个方向提供独立节奏和运镜，支持经典、现代及玩家叠层。人变狼人 9 秒，狼人变野兽 7.2 秒。使用经典特效或关闭屏幕特效时采用固定机位。`"dynamic"` 使用现代模型关键帧和第一人称狼毛利爪过渡。资源包可覆盖 `assets/howlingwerewolf/werewolf_animations/dynamic/`，按 **F3+T** 重载。无匹配片段时回退到经典动作。`"classic"` 使用短过渡。 |
| `skillScreenEffects` | `true` | 同时控制噬昼的地形光照、折射与视野变化。仅在增强风格下启用心跳与虚脱暗角、嗅觉方位弧光、FOV 脉冲、镜头微震及第三人称动态拉远。经典风格自动使用朴素镜头。 |
| `instinctVisuals` | `true` | 显示野性值爪印计时、屏幕泛红和阶段提醒。 |

另见：[进阶与伤害](PROGRESSION-zh.md)
