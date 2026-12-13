# 配置文件指南

[English](CONFIG.md) · [返回 README](../README-zh.md)

本页适用于月厄狼人 1.6.8（Minecraft 1.21.1 / Fabric）。

## 文件位置

| 文件 | 由谁决定 |
|---|---|
| `config/howlingwerewolf-common.json` | 玩法、世界生成、野兽形态、野性值和满月赐福由服务端决定。NPC 发光眼和装备渲染读取本地客户端的文件。 |
| `config/howlingwerewolf-client.json` | 每位玩家自己的客户端。 |

游戏会按默认值创建两个 JSON 文件。键名使用点分前缀，如 `gameplay.werewolfClawDamageMultiplier` 和 `effects.visualStyle`。

所有存档共用全局配置。旧测试版存档里的服务端配置不再读取。若要保留自定义数值，请将相应设置复制到全局通用文件中。

## 玩法（gameplay）

| 键 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `gameplay.enableCompanions` | `true` | true / false | 商人、招募和随从指令的总开关。关闭后已有随从会暂时收起，背包物品不会删除，狩猎和冷却暂停；重新开启后恢复。 |
| `gameplay.enableCompanionSorting` | `true` | true / false | 单独开关整理功能。关闭只停止整理，不删除已登记的容器，也不移动物品。 |
| `gameplay.companionSortingReach` | `32` | 3–64 | 随从走不到跟前时，仍可隔空整理的最远距离（格）。能走到时随从总会走过去；设为 3 表示走不到就跳过。 |
| `gameplay.npcModelSet` | `"modern"` | `modern` / `classic` | 野生狼人、刷怪蛋狼人、Alpha 及其召唤狼群使用的模型。`modern`：Alpha 与狼群用 Ashen 毛色，野生狼人随机一种毛色并保存；`classic`：全部用 Adrian。配置重载后已有实体随之更新；玩家自己选的皮肤不受影响。 |
| `gameplay.npcGlowingEyes` | `true` | true / false | 控制本客户端上的狼人 NPC 眼睛是否发光。 |
| `gameplay.additionalWerewolfMeatEntries` | `["*meat*", "#c:foods/raw_fish", "#c:foods/cooked_fish"]` | 字符串列表 | 狼人可额外食用的物品 ID 或标签。支持 `*` 通配符，`#` 开头只匹配标签。 |
| `gameplay.wolfInfectionChance` | `0.10` | 0.0–1.0 | 未驯服的原版狼伤害人类玩家时的感染几率。 |
| `gameplay.feralWerewolfInfectionChance` | `0.20` | 0.0–1.0 | 野生失控狼人、部落狼人或部落酋长伤害人类玩家时的感染几率。Alpha 召唤的狼人不会感染。 |
| `gameplay.werewolfExperienceGainMultiplier` | `1.0` | 0.0–100.0 | 狼人经验的最终倍率，不影响管理员经验命令。 |
| `gameplay.werewolfClawDamageMultiplier` | `1.0` | 0.1–10.0 | 服务端空手爪击和有伤害的野性飞跃落地倍率。长爪和血腥撕咬从爪伤继承一次倍率。服务端重载后，下次攻击或属性刷新即生效。剑斧等武器和裂月百分比独立结算。 |
| `gameplay.maxWerewolfLevel` | `20` | 1–25 | 狼人等级上限。调低后，存档里超出上限的等级会在加载时降到上限。 |
| `gameplay.beastModeVoidDamage` | `false` | true / false | 为 `true` 时，野兽形态的近战改用虚空伤害类型；为 `false` 时与普通狼人攻击相同。 |
| `gameplay.alphaTrialDamageFrequencyLimitTicks` | `10` | 0 起 | Alpha 试炼 Boss 两次受伤之间的最短间隔（游戏刻）。0 表示不额外限制。无来源且无视无敌时间的伤害、玩家野兽形态造成的虚空伤害不受此限。 |
| `gameplay.preserveAlphaBadgeOnRevival` | `false` | true / false | 为 `true` 时，Alpha 狼人徽章抵挡致命伤害后不被消耗，且不看伤害类型（包括 `/kill` 和虚空）；掉出世界被救下的玩家会回到最近的安全地面，其次是重生点（不消耗重生锚），再次是世界出生点。为 `false` 时消耗一枚，复活效果与不死图腾相同。 |
| `gameplay.showWerewolfEquipment` | `true` | true / false | 是否在普通狼人形态的模型上画出护甲和鞘翅。手持物品总会显示。设为 `false` 会在本机隐藏所有狼人的装备，优先于皮肤页的“装备：显示”。 |
| `gameplay.enableWerewolfAutoStep` | `true` | true / false | 自动跨越台阶：四足狼 1.0 格、狼人 1.5 格、野兽 2.0 格。`false` 恢复原版高度。 |
| `gameplay.preventWerewolfFullMoonSleep` | `false` | true / false | 为 `true` 时，拥有狼人血脉的玩家在主世界满月之夜（黄昏 12000 刻起到天亮）无法入睡，不能靠睡觉跳过满月。 |

## 世界生成（worldGeneration）

| 键 | 默认值 | 范围 | 说明 |
|---|---|---|---|
| `worldGeneration.generateSilverOre` | `true` | true / false | 在新生成的区块中生成银矿，不改动已有区块。 |
| `worldGeneration.generateWolfsbane` | `true` | true / false | 在新生成的区块中生成狼毒花，不改动已有区块。 |
| `worldGeneration.generateHunterWatchtowers` | `true` | true / false | 生成新守望塔与银誓守卫。关闭后保留已有塔和守卫，旧塔也停止首次刷新与补员。 |
| `worldGeneration.generateWerewolfTribes` | `true` | true / false | 生成新狼人部落与居民。关闭后保留已有部落和居民，旧部落也停止首次刷新与补员。 |
| `worldGeneration.spawnVillageHunterPatrols` | `true` | true / false | 在村庄组建并补充猎人巡逻队。关闭后保留现有巡逻队员。 |
| `worldGeneration.hunterSpawnWeightMultiplier` | `1.0` | 0.0–10.0 | 猎人自然生成权重（默认 25）的倍率；0 关闭自然生成。这是相对权重，不是生成概率。修改后需重新进入世界。 |
| `worldGeneration.feralWerewolfSpawnWeightMultiplier` | `1.0` | 0.0–10.0 | 失控狼人自然生成权重（默认 200）的倍率；0 关闭自然生成。满月、夜晚和亮度规则仍然生效。修改后需重新进入世界。 |
| `worldGeneration.wolfsbaneGenerationWeight` | `100` | 0–200 | 狼毒花生成频率。0 不生成；100 为默认频率（约每 8 个针叶林区块或 22 个森林区块尝试一次）；200 为两倍。 |

## 野兽形态

服务端配置 `forms.enableBeastForm` 默认为 `true`，玩家仍需击败 Alpha 才能使用野兽形态。设为 `false` 后，已在野兽形态的玩家会恢复为双足狼人，原始狂怒随之结束。称号和试炼进度保留，重新开启后无需重打试炼。

## 野性值与满月

修改服务端配置后用 `/reload` 重载。服务端的 `instinct.*` 只有两个设置。`enableInstinct` 默认为 `true`，关闭后会清空野性值并解除失控。`gainMultiplier` 默认为 `1.0`，范围 0–100。设为 `2.0` 会让野性值增长翻倍，设为 `0` 会停止自然增长。旧测试版中的其他失控设置已停用。

用 `/werewolf status` 查看英文状态，包括野性值、阶段、剩余时间和当前增长倍率。管理员可按[调试步骤](ADMIN_COMMANDS-zh.md#调试野性值)复现各个阶段。

| 条件 | 对野性值的影响 |
| --- | --- |
| 变身后饱食度 7–10、4–6、0–3 | 每秒分别增加 0.5、1.5、3 点 |
| 变身后生命值低于 30% | 每秒额外增加 0.5 点 |
| 变身后被其他生物实际打伤 | 每次增加 4 点，间隔至少 2 秒 |
| 主世界满月夜 | 所有正向积累乘 1.5，恢复速度不变 |
| 变身后脱战 5 秒，饱食度 11–14、15–20 | 每秒分别减少 1、3 点。造成伤害或受伤会重新计时 |
| 人形、进食允许的肉类 | 人形每秒减少 5 点。每份肉固定减少 20 点 |
| 0 至不足 40、40 至不足 70 | 依次为冷静、躁动 |
| 70 至不足 100 | 嗜血。变身时近战伤害和移速各提高 10%，可自由行动和使用主动技能，通常无法主动恢复人形。野性值降至 70 以下即解除 |
| 双足狼人、四足狼达到 100 | 失控 15 秒。急迫 III、近战伤害 +10%、移速 +40%。强制追击，限制变身和主动技能 |
| 野兽形态达到 100 | 原始狂怒 15 秒。获得与失控相同的属性加成，保留操作权 |
| 失控或原始狂怒结束 | 野性值回落到 30 点，随后 15 秒只降不升 |

等级进度 `P = (当前等级 − 1) / (有效满级 − 1)`，满级为 1 时取 0。增长倍率为 `gainMultiplier × (1 − 0.6P)`，击败 Alpha 后再乘 0.8，主世界满月夜再乘 1.5。恢复速度和持续时间固定。击败 Alpha 后，嗜血时可在未受满月束缚的情况下恢复人形，失控时仍能使用主动技能。

失控和原始狂怒会取代嗜血加成。期间野性值固定为 100，吃肉无法提前结束状态。

失控时会发出一声短嚎，开启发光眼的狼人双眼变红。找不到目标时，狼人会四处奔窜，每隔 0.6–1.2 秒随机变向，撞墙时会提前折返。此时仍可自由转动视角。

发现目标后，视角锁定 24 格内最近的可见敌人或猎物，狼人会持续追击。目标死亡、被遮挡或超出范围时重新索敌。只有面向目标、攻击蓄满且距目标碰撞箱不超过 1.5 格才会出爪。长爪的触及距离不会放宽这个限制。

失控期间，每击杀一个生物可恢复 1 点饱食度和 2 点生命值（1 颗心），不增加饱和度。击杀归属与狩猎经验一致，玩家和盔甲架不计入。嗜血和原始狂怒没有这项恢复效果。

**失控时请留意快捷栏。** 自动攻击会先切换到空格。若 9 格全满，会丢出第 2 格的整组物品。丢弃被阻止时跳过攻击。可用实体类型标签 `#howlingwerewolf:feral_prey` 调整猎物范围。

主世界满月夜，变身者获得「满月赐福」时会看到约 3 秒的文字提示。`extraHealing` 表示每 50 刻额外恢复的生命值。关闭 `enableFullMoonBuff` 会取消赐福和提示。强制变身和满月夜野性值增长加快的规则仍然生效。

```json
{
  "forms.enableBeastForm": true,
  "instinct.enableInstinct": true,
  "instinct.gainMultiplier": 1.0,
  "fullMoon.enableFullMoonBuff": true,
  "fullMoon.damageMultiplier": 1.15,
  "fullMoon.speedMultiplier": 1.08,
  "fullMoon.extraHealing": 0.5,
  "fullMoon.huntingXpMultiplier": 1.5,
  "fullMoon.cooldownMultiplier": 0.8
}
```

## 客户端（interface）

| 键 | 默认值 | 说明 |
|---|---|---|
| `interface.progressionNightfall` | `false` | 设为 `true` 时，K 进阶界面使用深色「夜幕」画布。默认使用白色「月白」。点击界面右上角的月牙切换会自动保存。 |

`effects.instinctVisuals` 控制爪印倒计时、屏幕泛红和阶段提醒，`audio.instinctAudio` 控制低吼、喘息、心跳和失控狼嚎。两项默认均为 `true`。个人偏好不影响随机移动、强制转头、追击和攻击，也不影响满月提示。

## 试炼音乐

将单独下载的试炼音乐 ZIP 放入 `resourcepacks/` 并在游戏内启用。模组只注册声音事件，音频和事件映射均由资源包提供。缺少曲目时会保留原版音乐。

编辑本地 `config/howlingwerewolf-client.json` 的 `audio.playTrialMusic` 节。

| 键 | 默认值 | 说明 |
|---|---|---|
| `audio.playTrialMusic` | `true` | 在 Alpha 试炼和三界试炼期间播放背景音乐。保存为 `false` 后，当前曲目会淡出。重新开启后，正在进行的试炼会恢复音乐。音量由 Minecraft 的主音量和音乐滑块控制。 |

### 用资源包替换曲目

在资源包根目录放置 `pack.mcmeta`，再把 Ogg Vorbis 音频按下表的路径放入资源包。已启用试炼音乐包时，可只替换想改的曲目。启用资源包后，将它放在其他会替换相同文件的资源包上方。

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

在本地 `config/howlingwerewolf-client.json` 中编辑 `effects.visualStyle`，重启客户端后生效。两个风格都保留四种阵营色隔墙轮廓、飞跃落点瞄准盘、施法音效以及 12 刻眼高缓动。

| 键 | 默认值 | 说明 |
|---|---|---|
| `effects.visualStyle` | `"enhanced"` | 仅接受小写 `"enhanced"` 或 `"classic"`。增强风格使用立体技能、仪式、天球与结界、变身弹性缩放、狂化血瞳及气味兽迹。经典风格采用原版风格粒子、双层风息环和试炼红石尘边界。 |
| `effects.skillScreenEffects` | `true` | 仅在增强风格下启用心跳与虚脱暗角、嗅觉方位弧光、FOV 脉冲、镜头微震及第三人称动态拉远。经典风格自动使用朴素镜头。 |
| `effects.transformAnimationStyle` | `"dynamic"` | 仅接受 `"dynamic"`（默认）或 `"classic"`。动态模式为四套现代模型播放可热重载的关键帧变身与动作演出（位于 `assets/howlingwerewolf/werewolf_animations/dynamic/`，按 **F3+T** 重载）、Modern 玩家叠层变回人类倒放，以及空主手第一人称狼毛生长与利爪变形；经典模式切回第三人称程序化姿态过渡与第一人称手臂即时切换。 |

升级时保留已有的 `interface.progressionNightfall` 设置。缺省的特效键采用本页所列默认值。 [进阶与伤害](PROGRESSION-zh.md)

服务端修改 `gameplay.werewolfClawDamageMultiplier` 后运行 `/reload`，下次攻击或属性刷新会使用新倍率。
