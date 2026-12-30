# Howling Werewolf 管理员命令指南

[English](ADMIN_COMMANDS.md)

本文适用于 Howling Werewolf `1.8.6`（Minecraft 1.21.1 / Fabric Loader 0.16.14 / Fabric API 0.116.4+1.21.1）。这些命令用于开发、验收、服务器管理和存档诊断。客户端与服务端需安装相同版本（协议 48）。变身命令改变形态时会触发相应的客户端演出。

若检测到未经附属确认的 HW 双身份，系统会保留双方进度并暂停能力。请先备份存档。管理员可用 `/hw hunter leave <目标>` 清除猎人记录，或用 `/hw werewolf cure <目标>` 清除狼人记录。确认要保留的路线后再操作。

## 使用条件

- 全部命令统一收口至主根 `/howlingwerewolf` 与短别名 `/hw`（自 `1.8.1` 起已彻底移除旧顶层根 `/werewolf` 与 `/hunter`，避免与其他狼人/猎人模组命令冲突）：
  - 狼人分支：`/howlingwerewolf werewolf ...`（短别名：`/hw werewolf ...`）
  - 猎人分支：`/howlingwerewolf hunter ...`（短别名：`/hw hunter ...`）
- 所有玩家都可用 `/howlingwerewolf werewolf status` 与 `/howlingwerewolf hunter status`（或 `/hw ...`）查询自己。指定目标和修改数据需要权限等级 2，可在开启作弊的单人世界、服务器管理员账号或命令方块上执行。
- `<target>` 必须解析为一名在线玩家，可使用玩家名或 `@s`、`@p` 等只选中一人的选择器。
- `true` 表示启用，`false` 表示禁用。
- 修改命令由服务端执行，刷新相关属性，并将结果同步到客户端。
- `settree` 与 `setability` 会提供合法 ID 的命令补全。

## 猎人命令一览（`/howlingwerewolf hunter` 或 `/hw hunter`）

所有玩家都可用 `/hw hunter status` 查询自己；其余猎人命令需要权限等级 2，省略 `[target]` 时作用于执行者自己。下表全部 `/hw hunter ...` 命令均可使用完整主根 `/howlingwerewolf hunter ...` 执行。

- **`/hw hunter join [target]` 会永久清除目标的狼人进度与感染状态。** 其他修改类猎人命令会拒绝狼人与感染者。对普通人类执行升阶、设置声望/胜场/技能或开启试炼时，会自动为其立誓入团。
- **禁止手动降阶，日常仅允许狼人药水破誓**：猎人数值命令不允许下调阶层、技能等级、守村胜场、声望等级或 Alpha 通关标记；狼人感染/觉醒/变身类命令也会拒绝持有银誓的猎人。日常玩法中放弃猎人身份的唯一途径为饮用**狼人药水**（第 1 瓶中和狼毒并清空猎人进度变回普通人，第 2 瓶转为狼人）；管理员（权限 2）可在调试或服管场景使用 `/hw hunter leave [target]` 强制清除猎人身份。

| 命令 | 功能与注意事项 |
|---|---|
| `/hw hunter join [target]` | 使目标立誓成为 0 阶银誓猎人（会永久清除狼人进度与感染状态）。 |
| `/hw hunter leave [target]` | 管理员专用（权限 2）：清除目标的银誓猎人身份与全部猎人进度，同步中止活动试炼/守卫战、清理银网结界与守月人专属交易页（路径冻结时同样可用）。 |
| `/hw hunter settier [target] <0..3>` | 提升猎人阶层（不可超过服务端 `maxHunterTier`，不可下调当前阶层）。 |
| `/hw hunter setskill [target] <hawkeye\|silver_snare\|moon_judgment\|all> <1..3>` | 提升指定或全部猎人主动战技至 Lv.1–3（不可下调当前等级），必要时自动提升至解锁所需阶层。 |
| `/hw hunter setreputation [target] <0..3>` | 提升银誓声望等级（守村 1/3/5 胜对应 1–3 级永久折扣，不可下调当前声望）。 |
| `/hw hunter setwins [target] <0..999>` | 提升村庄狼群守卫战累计胜场，并按 1/3/5 阈值更新永久声望等级（不可下调当前胜场）。 |
| `/hw hunter resetcd [all\|siege\|trial\|skills] [target]` | 重置猎人冷却：`all`（默认，全部）、`siege`（手动与村庄守卫战冷却）、`trial`（狩猎契约共享冷却）、`skills`（三大主动技能冷却）。 |
| `/hw hunter nocooldown [target] [state]` | 切换或显式设置猎人调试无冷却模式（`true`/`false`），开启后立即清空技能、契约与守卫战冷却。 |
| `/hw hunter startsiege [target]` | 在目标当前位置强制发起一场村庄狼群守卫战（跳过昼夜与手动冷却限制）。 |
| `/hw hunter starttrial <forest_purge\|tribe_crackdown\|moon_reckoning> [target]` | 在目标附近 8 格内、上下相差不超过 3 格的最近空闲淬火砧上开启试炼。找不到时，若目标前方两格处为空位，则在那里放置淬火砧。 |
| `/hw hunter setalpha [target] <true\|false>` | 授予淬火砧 Alpha 试炼通关标记（仅允许 `true`，同步升至 3 阶并解锁 4 阶武器与「圣银大审判官」称号；拒绝 `false`）。 |
| `/hw hunter startalpha [target]` | 在附近淬火砧开启调试版猎人 Alpha 试炼（若附近无砧则尝试在前方两格空气处放置）；不消耗已有供品。 |
| `/hw hunter givegear [target] <tier 0..4> <level 0..8>` | 发放全套指定阶层与强化次数的银剑、银誓猎弩与四件银鞣狼皮甲（护甲最高 3 阶）。 |
| `/hw hunter givemats [target]` | 发放全套测试用锻造与试炼材料包（银锭、狼人毛皮、狼毒花、狼牙、月蚀银核、月银淬粉、修补套件、月厄珍珠、Alpha 徽章、下界之星、钻石与各类催化材料）。 |
| `/hw hunter status [target]` | 输出猎人路线开关、立誓/激活状态、阶层、Alpha 标记、三技能等级、已通关试炼、守村胜场、声望、永久村民/守月人折扣、各项冷却与无冷却开关状态。 |

## 狼人命令一览（`/howlingwerewolf werewolf` 或 `/hw werewolf`）

下表全部 `/hw werewolf ...` 命令均可使用完整主根 `/howlingwerewolf werewolf ...` 执行。

| 命令 | 功能与注意事项 |
|---|---|
| `/hw werewolf infect <target>` | 将目标设为感染期人类，安排之后的夜间觉醒，并清除已有召唤狼。 |
| `/hw werewolf awaken <target>` | 立即觉醒，清除感染状态并进入普通狼人形态。 |
| `/hw werewolf cure <target>` | 清除狼人身份、感染、形态、成长、技能、能力、冷却和召唤狼；当前结果与 `reset` 相同，但保留为管理员“治愈”入口。 |
| `/hw werewolf transform <target> [state]` | 省略 `state` 时切换形态；`true` 进入普通狼人形态，`false` 回到人形。该命令会解除满月强制锁定。 |
| `/hw werewolf setlevel <target> <level>` | 设置狼人等级并清空当前等级经验。语法范围为 1–25，但不能超过服务器配置的最高等级。 |
| `/hw werewolf addxp <target> <amount>` | 增加 1–100000 点原始狼人经验，可触发升级，不套用正常经验倍率。 |
| `/hw werewolf setskillpoints <target> <amount>` | 将当前可用能力点设置为 0–100；不是追加点数。 |
| `/hw werewolf settreepoints <target> <amount>` | 将当前可用天赋点数设置为 0–100；不是追加点数。 |
| `/hw werewolf settree <target> <skill> <rank>` | 直接设置天赋等级，不消耗点数；`0` 表示清除，等级不能超过该天赋上限。 |
| `/hw werewolf setability <target> <ability> <unlocked>` | 直接解锁或移除能力，不消耗点数。移除四足形态能力时会退出四足形态。 |
| `/hw werewolf settrial <target> <stage>` | 将三界试炼进度设为 0–3，并更新称号。不发放点数或成就。 |
| `/hw werewolf unlockalpha <target> [state]` | 一条命令解锁 Alpha，方便调试。省略或 `true`：目标成为狼人，并永久解锁野兽形态和 Alpha 相关的随从名额；`false`：撤销解锁并退出野兽形态。不发放徽章和试炼奖励。 |
| `/hw werewolf resettree <target>` | 清空所有天赋等级，保留狼人身份、等级和能力。 |
| `/hw werewolf resetabilities <target>` | 清空所有能力，保留狼人身份、等级和天赋。 |
| `/hw werewolf reset <target>` | 将全部狼人数据恢复为新玩家默认值。 |
| `/hw werewolf forcemoon <target> <state>` | `true` 强制进入并保持狼人形态；`false` 只解除锁定，不会自动变回人形，也不会把普通人设为狼人。 |
| `/hw werewolf setinstinct <target> <value>` | 将野性值设为 0–100，可带小数。每次设置都会清除原来的倒计时、保护和战斗计时。设为 100 需要先变身。仅对存活且非旁观模式的狼人有效。 |
| `/hw werewolf nocooldown [target] [state]` | 调试用无冷却模式（CD=0）。省略参数时为执行者切换开关，指定 `<target>` 时为目标切换，指定 `true`/`false` 时显式开启或关闭。开启后立即清除所有主动技能的现有冷却，并使后续主动技能冷却为 0，方便调试主动技能。 |
| `/hw werewolf status [target]` | 显示身份、感染、形态、Alpha 状态、三界试炼进度、称号、等级、经验、可用点数、无冷却模式、维度和持久化镜像状态。输出统一为英文。狼人还会看到野性值、阶段、剩余时间、当前增长倍率和对应形态的持续时间。控制台必须指定目标。 |

## 天赋 ID 与最高等级

| ID | 最高等级 | ID | 最高等级 |
|---|---:|---|---:|
| `damage` | 6 | `moon_rend` | 3 |
| `defense` | 5 | `speed` | 5 |
| `resistance` | 5 | `regeneration` | 5 |
| `jump` | 3 | `knockback_resistance` | 2 |
| `fall_resistance` | 2 | `lifesteal` | 3 |
| `satiety` | 3 | `claw_efficiency` | 3 |
| `hunting_mastery` | 2 | `pack_oath` | 3 |

## 能力 ID

`night_vision`、`summon_wolf_spirit`、`quadruped_form`、`moonblood_surge`、`armored_instinct`、`hard_life`、`empty_claw_slot`、`long_claws`、`tool_claws`、`fire_claws`、`bloody_bite`。

## 状态诊断

`/hw werewolf status [target]` 输出中的 `persistedMirror` 表示：

- `match` 表示两者一致。图腾经验计时和野性值会在存档间隔内持续变化，比较时已排除这两项。
- `DIFF`：两者不一致，需要检查保存、换维度或同步流程。
- `missing`：尚未找到持久化恢复镜像。

## 常用测试流程

```mcfunction
/hw werewolf awaken @s
/hw werewolf setlevel @s 20
/hw werewolf settreepoints @s 50
/hw werewolf setskillpoints @s 30
/hw werewolf settree @s damage 6
/hw werewolf unlockalpha @s
/hw werewolf setability @s quadruped_form true
/hw werewolf status @s
/hw werewolf reset @s
```
