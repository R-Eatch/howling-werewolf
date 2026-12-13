# Howling Werewolf 管理员命令指南

[English](ADMIN_COMMANDS.md)

本文适用于 Howling Werewolf `1.6.8`（Minecraft 1.21.1 / Fabric Loader 0.16.14 / Fabric API 0.116.4+1.21.1）。这些命令用于开发、验收、服务器管理和存档诊断。 客户端与服务端需安装相同版本（协议 34）。变身命令改变形态时会触发相应的客户端演出。

## 使用条件

- 根命令为 `/werewolf`。
- 所有玩家都可用 `/werewolf status` 查询自己。指定目标和修改数据需要权限等级 2，可在开启作弊的单人世界、服务器管理员账号或命令方块上执行。
- `<target>` 必须解析为一名在线玩家，可使用玩家名或 `@s`、`@p` 等只选中一人的选择器。
- `true` 表示启用，`false` 表示禁用。
- 修改命令由服务端执行，刷新相关属性，并将结果同步到客户端。
- `settree` 与 `setability` 会提供合法 ID 的命令补全。

## 命令一览

| 命令 | 功能与注意事项 |
|---|---|
| `/werewolf infect <target>` | 将目标设为感染期人类，安排之后的夜间觉醒，并清除已有召唤狼。 |
| `/werewolf awaken <target>` | 立即觉醒，清除感染状态并进入普通狼人形态。 |
| `/werewolf cure <target>` | 清除狼人身份、感染、形态、成长、技能、能力、冷却和召唤狼；当前结果与 `reset` 相同，但保留为管理员“治愈”入口。 |
| `/werewolf transform <target> [state]` | 省略 `state` 时切换形态；`true` 进入普通狼人形态，`false` 回到人形。该命令会解除满月强制锁定。 |
| `/werewolf setlevel <target> <level>` | 设置狼人等级并清空当前等级经验。语法范围为 1–25，但不能超过服务器配置的最高等级。 |
| `/werewolf addxp <target> <amount>` | 增加 1–100000 点原始狼人经验，可触发升级，不套用正常经验倍率。 |
| `/werewolf setskillpoints <target> <amount>` | 将当前可用能力点设置为 0–100；不是追加点数。 |
| `/werewolf settreepoints <target> <amount>` | 将当前可用技能树点数设置为 0–100；不是追加点数。 |
| `/werewolf settree <target> <skill> <rank>` | 直接设置技能树等级，不消耗点数；`0` 表示清除，等级不能超过该技能上限。 |
| `/werewolf setability <target> <ability> <unlocked>` | 直接解锁或移除能力，不消耗点数。移除四足形态能力时会退出四足形态。 |
| `/werewolf settrial <target> <stage>` | 将三界试炼进度设为 0–3，并更新称号。不发放点数或成就。 |
| `/werewolf unlockalpha <target> [state]` | 一条命令解锁 Alpha，方便调试。省略或 `true`：目标成为狼人，并永久解锁野兽形态和 Alpha 相关的随从名额；`false`：撤销解锁并退出野兽形态。不发放徽章和试炼奖励。 |
| `/werewolf resettree <target>` | 清空所有技能树等级，保留狼人身份、等级和能力。 |
| `/werewolf resetabilities <target>` | 清空所有能力，保留狼人身份、等级和技能树。 |
| `/werewolf reset <target>` | 将全部狼人数据恢复为新玩家默认值。 |
| `/werewolf forcemoon <target> <state>` | `true` 强制进入并保持狼人形态；`false` 只解除锁定，不会自动变回人形，也不会把普通人设为狼人。 |
| `/werewolf setinstinct <target> <value>` | 将野性值设为 0–100，可带小数。每次设置都会清除原来的倒计时、保护和战斗计时。设为 100 需要先变身。仅对存活且非旁观模式的狼人有效。 |
| `/werewolf status [target]` | 显示身份、感染、形态、Alpha 状态、三界试炼进度、称号、等级、经验、可用点数、维度和持久化镜像状态。输出统一为英文。狼人还会看到野性值、阶段、剩余时间、当前增长倍率和对应形态的持续时间。控制台必须指定目标。 |

## 技能树 ID 与最高等级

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

`/werewolf status [target]` 输出中的 `persistedMirror` 表示：

- `match` 表示两者一致。图腾经验计时和野性值会在存档间隔内持续变化，比较时已排除这两项。
- `DIFF`：两者不一致，需要检查保存、换维度或同步流程。
- `missing`：尚未找到持久化恢复镜像。

## 调试野性值

请先变身并在快捷栏留一个空位。**快捷栏全满时，失控攻击会丢出第 2 格的整组物品。** 在空旷处测试，先确认没有目标时狼人会自行奔跑和变向。再在侧方 18 格处放一头牛，确保中间没有遮挡。观察镜头是否转向目标，狼人是否跑到近身才攻击。饱食度和生命值未满时，可检查击杀后是否分别恢复 1 点和 2 点。

```mcfunction
/werewolf setinstinct @s 40
/werewolf setinstinct @s 70
/werewolf status
/werewolf setinstinct @s 100
/werewolf setinstinct @s 0
```

逐条执行，依次观察躁动、嗜血、英文状态、失控和重置。设为 100 后先等 15 秒，确认野性值回落至 30 点并进入保护期。用 `/werewolf unlockalpha @s` 解锁野兽形态，变身后按 H 切换到野兽，再设为 100。原始狂怒同样持续 15 秒，期间可以自由行动。

## 常用测试流程

```mcfunction
/werewolf awaken @s
/werewolf setlevel @s 20
/werewolf settreepoints @s 50
/werewolf setskillpoints @s 30
/werewolf settree @s damage 6
/werewolf unlockalpha @s
/werewolf setability @s quadruped_form true
/werewolf status @s
/werewolf reset @s
```
