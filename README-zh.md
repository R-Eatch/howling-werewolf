# 月厄狼人 / Howling Werewolf

<p align="center">
  <img src="src/main/resources/logo.png" alt="月厄狼人 Logo" width="128">
</p>

<p align="center">
  <a href="https://github.com/R-Eatch/howling-werewolf/tree/main"><img src="https://img.shields.io/badge/latest_source-1.8.6-blue?style=flat-square" alt="最新源码： 1.8.6"></a>
  <a href="https://github.com/R-Eatch/howling-werewolf/releases/latest"><img src="https://img.shields.io/github/v/release/R-Eatch/howling-werewolf?display_name=tag&amp;label=published%20release&amp;style=flat-square" alt="已发布的 GitHub Release"></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/howling-werewolf"><img src="https://img.shields.io/curseforge/dt/1672944?style=flat-square&amp;logo=curseforge&amp;label=CurseForge&amp;color=F16436" alt="CurseForge 下载量"></a>
  <a href="https://modrinth.com/mod/howling-werewolf"><img src="https://img.shields.io/modrinth/dt/howling-werewolf?style=flat-square&amp;logo=modrinth&amp;label=Modrinth&amp;color=1BD96A" alt="Modrinth 下载量"></a>
  <img src="https://img.shields.io/badge/Minecraft-1.20.1_%7C_1.21.1_%7C_1.21.11_%7C_26.1.2_%7C_26.3-62B47A?style=flat-square" alt="Minecraft 1.20.1, 1.21.1, 1.21.11, 26.1.2 and 26.3">
  <img src="https://img.shields.io/badge/loaders-Forge_%7C_NeoForge_%7C_Fabric-E04E14?style=flat-square" alt="Forge, NeoForge and Fabric">
  <a href="LICENSE.md"><img src="https://img.shields.io/badge/code-MPL--2.0-blue?style=flat-square" alt="代码许可证： MPL-2.0"></a>
  <a href="LICENSE-ASSETS.md"><img src="https://img.shields.io/badge/assets-CC_BY--SA_4.0-lightgrey?style=flat-square" alt="美术资源许可证： CC BY-SA 4.0"></a>
</p>

<p align="center"><a href="README.md">English</a></p>

> 本页面作为项目的公开总览与 Wiki 入口使用，已更新至 **v1.8.6**（`main` 分支源码基线采用 NeoForge 1.21.1）。具体数值、公式、表格与配置项已分别链接至各章节对应的详细文档；各 Minecraft 版本的发布包请前往 [GitHub Releases](https://github.com/R-Eatch/howling-werewolf/releases) 获取。

> 一款面向 Minecraft Java 版的狼人变身与成长 Mod，围绕感染、月相变身、三种狼人形态、野性值、Alpha 试炼、狼人随从以及对立的银誓猎人路线展开。

## 当第一声嚎叫尚未响起

森林里留下的一道爪伤，起初或许和其他伤口没有区别。直到又一个夜晚来临，沉睡的血脉开始苏醒，月亮替你作出了第一次选择。

最初，成为狼人是一场需要熬过去的意外；此后，它才逐渐成为一种可以掌握的力量。你会学着分辨何时顺从满月、何时凭自己的意志变身，也会在一次次狩猎中磨利爪牙、唤醒新的本能，最终以四足踏过荒野。

当你的力量足够强大，开启月誓仪式，进入 Alpha 试炼，Alpha 会决定你是否有资格唤醒血脉深处的野兽。

**月厄狼人（Howling Werewolf）** 是一款为 Minecraft Java 版独立开发的狼人变身与成长 Mod。它把感染、觉醒、月相变身、等级成长、天赋、可学习技能、三种狼人形态、狼人随从、猎人与银制武器、狼毒花，以及最终的 Alpha 试炼连接成一段完整的生存旅程。

## 这段旅程会怎样开始

1. **唤醒狼人血脉。** 在森林中承受野狼或失控狼人的攻击并受到感染，等待之后的夜晚完成觉醒；也可以饮用狼人药水，立即踏上狼人之路。
2. **随时按 `K` 查看教程与成长路线。** 本 Mod 的大部分玩法与教程——包括形态机制、等级成长、天赋、主动与被动技能、物品配方以及全部月誓试炼说明——都可以直接按 `K` 在狼人进阶界面查看。
3. **学会掌控变身与月圆。** 规则允许时，按 `J` 即可在人形与狼人形态间自由切换；但当主世界满月高悬时，血脉会迫使你显露兽性。
4. **历经三界试炼，挑战旧日 Alpha。** 循着进阶界面中的试炼指引依次通过三界前置试炼，再构筑月誓祭坛击败守夜人与月冠 Alpha，最终唤醒野兽形态。

## v1.8.6 更新摘要（自 v1.7.0 以来）

**本次更新的主题为「猎人誓约与变身动画更新」，服务端和客户端请一同升级至 `1.8.6`（网络协议 `48`）。**

1. **全新的猎人路线**：实装独立的**银誓猎人**成长体系，包含猎人手册（`Y`）、三大可升级战技（`U` / `I` / `O`）、银誓淬火砧 0–4 阶锻造、夜间狩猎契约试炼、村庄狼群守卫战与淬火砧 Alpha 试炼。
2. **狼人的电影级变身动画**：新增「电影般的」形态过渡动画与独立运镜，覆盖各形态间切换与第一人称手部表现，可在 **皮肤和动画 → 变身与特效** 中半速预览。
3. **新的技能，统一的技能轮盘**：变身狼人新增主动技能**震岳狼嚎**（`Y`），按住 **`Left Alt`** 即可呼出阵营感知的统一技能轮盘。
4. **九套 Classic 系列的皮肤**：为 Classic 模型补齐至与 Modern 一致的**九套配对毛色**，全面覆盖普通狼人、四足狼与野兽三种形态。
5. **各类修复与平衡调整**：对狼人击杀经验获取进行了 0.7 倍缩放（基础约为目标最大生命值的 0.35 倍，例如击杀一只 10 点生命值的生物约获得 3.5 点经验，20 点生命值的僵尸获得 7 点经验）；统一管理命令至 `/howlingwerewolf`（`/hw`）、调整银器与猎人数值，并修复五端多项渲染、持久化、文案与兼容性问题。

完整各版本更新日志见 [GitHub Releases](https://github.com/R-Eatch/howling-werewolf/releases)。

## 安装

1. 选择所需的 Minecraft 版本，安装对应的 **Forge**、**NeoForge** 或 **Fabric** 加载器（Fabric 还需要 **Fabric API**）及所需 Java。
2. 从 [GitHub Releases](https://github.com/R-Eatch/howling-werewolf/releases)、[Modrinth](https://modrinth.com/mod/howling-werewolf) 或 [CurseForge](https://www.curseforge.com/minecraft/mc-mods/howling-werewolf) 下载对应版本 JAR，放入游戏的 `mods` 目录。
3. 启动游戏。联机时客户端与服务端应安装对应游戏版本的相同 Mod 版本。

添加或更新任何 Mod 前，建议先备份重要世界。

## 狼人血脉带来了什么

- **变身与三种形态**：感染、延迟觉醒、主动变身与满月强制变身，可在普通狼人、四足狼与野兽形态间成长切换。
- **成长体系、野性值与内置指南**：融合属性天赋、14 项主动／被动技能、空手利爪战斗与野性值机制，按 `K` 即可在游戏内查阅完整指南。
- **双模型外观与电影级变身**：Classic / Modern 各九套配对毛色、Modern 玩家覆盖层、电影级 / 动态 / 经典变身动画，以及自定义皮肤包导出模板。
- **试炼、部落与狼人随从**：三界前置试炼与单人 Alpha 试炼、狼人部落与猎人守望塔阵营对抗，以及可交易招募的狼人随从。

## 最初的几个夜晚

获得狼人血脉主要有两种方式：

- 在森林中承受野狼或失控狼人的攻击并感染，等待之后的夜晚觉醒（感染概率可配置）。
- 酿造或获得**狼人药水**，饮用后立即觉醒。

觉醒后，在规则允许时按 **`J`** 即可变身或恢复人形；主世界满月则会强制变身。变身状态下击杀生物可获取狼人经验，随时按 **`K`** 打开狼人进阶界面加点或查阅配方与仪式。

**狼毒花药水**可以治愈狼人（人类饮用则立誓成为银誓猎人并免疫狼人感染）。同样，**狼人药水**由狼毒花药水 + 发酵蜘蛛眼酿造而成，饮用狼人药水可以让你成为狼人，而猎人饮用则会破誓变成普通人，并失去对狼人感染的免疫。

## 狼人形态

| 形态 | 解锁与切换 | 概述 |
|---|---|---|
| 人形 | 默认状态，或按 `J` 恢复 | 使用普通装备与生存规则，不享受变身加成。 |
| 普通狼人 | 觉醒后按 `J`，或在满月被强制变身 | 利爪战斗、自然减伤、移动加成及大部分狼人技能。 |
| 四足狼 | 学习“荒野奔行”后按 `G` | 移速和跳跃大幅提高，攻击略低，不能穿戴装备。 |
| 野兽 | 首次完成 Alpha 试炼后按 `H` | 战斗、速度、跳跃和防御显著增强，饥饿消耗更快，不能穿戴装备。 |

变身后默认不能穿戴护甲或鞘翅。**披甲本能**允许普通狼人形态穿戴装备（鞘翅等零护甲装备无惩罚，正护甲值装备会按件削弱自然减伤与机动性）。详见[等级、天赋与技能数值](docs/PROGRESSION-zh.md)。

## 等级、天赋、技能与狼人特点

- **等级与天赋**：升级可提升基础爪伤与自然减伤（默认满级 `20`，最高可配至 `25`），并获得**天赋点**与**技能点**。14 项**天赋**涵盖利爪伤害、裂月利爪、自然防御（野兽形态达**满级且自然防御满级**触发 **100% 免伤**）、速度、抗性、再生、跳跃提升、击退抗性、落地缓冲、吸血、饱食、狼爪效率、精通狩猎与狼群誓约。
- **14 项可学习技能**：消耗技能点解锁，包括夜视、召唤狼灵、荒野奔行、月血沸腾、披甲本能、生活不易、狼爪为空、可自由开关的利爪被动（长爪 / 工具爪 / 火焰爪）、血腥撕咬、野性飞跃、气味追踪与**震岳狼嚎**。
- **狼人特点与野性值**：变身时默认仅能食肉、畏惧火焰与银制武器，主世界满月夜会强制变身；饥饿、残血与战斗受击还会推动**野性值**经躁动、嗜血进入**失控**（野兽形态为可操控的**原始狂怒**）。
- **Alpha 狼人徽章**：置于快捷栏（或兼容 Curios / Trinkets 槽位）时，人形亦可获得被动经验，变身状态下可抵挡致命伤害（经验速率与复活规则均可配置）。

完整经验表、公式、天赋与技能数值及狼人特点细则：[等级、天赋与技能数值](docs/PROGRESSION-zh.md) · [野性值（Instinct）](docs/PROGRESSION-zh.md#野性值instinct)。

## 狼人皮肤与变身动画

按 **`K` → 皮肤和动画** 可在 **Classic** 与 **Modern** 两大模型系列间切换，各自拥有**九套配对毛色**（覆盖普通狼人、四足狼与野兽形态）。Modern 双足狼人还可切换**完整模型**与**玩家模型**（在原版皮肤上叠加狼耳、利爪与摆动尾巴），并独立控制发光眼与装备显示；其中**玩家模型将会在理论上与各类动作修改 Mod 有最好的兼容**。

在**变身与特效**页中可实时预览并选择**「电影般的」**、**「动态」**与**「经典」**三种变身动画风格，开关自动第三人称运镜并调整视听设置（含跨版本通用的可选**试炼音乐**资源包）。点击**创建模板**即可导出 PNG、Blockbench 模板与资源包说明，完成后按 **`F3 + T`** 重载资源即可选用。

相关文档：[自定义皮肤指南](docs/CUSTOM_SKINS-zh.md)（[English](docs/CUSTOM_SKINS.md)） · [视觉、动画与音频配置](docs/CONFIG-zh.md#技能特效effects)。

## 月誓与 Alpha 试炼

**Alpha 试炼**是狼人养成的终局挑战。达到 **15 级**并依次通过三场夜间界域试炼（**林影狩猎**、**赤焰淬血**、**银月断界**）后，在五座月誓祭坛献上 **Alpha 狼人徽章**与四颗**月厄珍珠**，击败**银誓守夜人**与**月冠 Alpha 狼人**。

首次在任意难度胜出均可永久解锁**野兽形态**并获封 **Alpha** 称号；困难难度重复通关可获得额外成长点数。

全部前置条件、首领招式、数值、奖励及作者参考攻略：[三界试炼与 Alpha 试炼](docs/ALPHA-TRIAL-zh.md) · [作者参考攻略](docs/ALPHA-TRIAL-zh.md#作者参考攻略)。

## 狼人伙伴：商人与随从

学会**狼群誓约**天赋后，月誓祭坛还可召唤游荡的狼人伙伴：中央放一颗**月厄珍珠**、四座外坛各放一朵**狼毒花**，空手右键中央祭坛即可召唤。

普通右键可与其交易，手持 **Alpha 狼人徽章**右键即可招募为长期同伴。按 **`C`**（或右键随从）可下达**跟随**、**守护**、**休息**、**整理**或**狩猎**指令，跨维度召回、用月厄珍珠升阶、打开背包或用徽章复活。

完整随从机制、阶数成长、狩猎掉落权重与交易清单：[随从指南](docs/COMPANIONS-zh.md) · [随从狩猎与交易表](docs/COMPANION-TABLES-zh.md)。

## 荒野据点、阵营与野外遭遇

主世界散布着彼此敌对的**狼人部落**与**猎人守望塔**：

- **狼人部落**：使用当地群系材料修建酋长长屋、工坊、仓库、民居与现成的**月誓祭坛区**；**狼人部落酋长**白天补货交易，并在战斗时治疗附近族人。
- **猎人守望塔与巡猎队**：猎人对普通人类保持中立，对变身玩家和部落狼人敌对；巡猎队持**银剑**或**银誓猎弩**，**银誓守月人**以治疗药水支援队友并在白天交易。
- **银、银鞣皮甲与狼毒花**：银制武器、**银鞣皮甲**与**月厄珍珠**构成对抗体系；普通猎人是狼毒花最稳定来源，失控狼人仅在主世界黑暗满月夜的森林自然生成。
- **定位指令**：使用 `/locate structure #howlingwerewolf:werewolf_tribes` 或 `/locate structure #howlingwerewolf:hunter_watchtowers`。

商人交易与装备数值：[商人交易表](docs/COMPANION-TABLES-zh.md#商人交易) · [猎人装备、淬火锻造与试炼数值](docs/HUNTER-GEAR-TRIALS-zh.md)。

## 银誓猎人分支

不想堕入兽性，而愿以冷银迎战满月狼群？**银誓猎人（Silver-Oath Hunter）**是一套与狼人血脉完全独立的平行成长体系：

- **立誓觉醒与血脉铁律**：纯净人类饮用**狼毒花药水**即可成为见习银誓猎手并永久免疫咬伤感染；随时按 **`Y`** 打开**银誓猎人手册**。*（切换阵营需饮用 2 瓶对立药水：第 1 瓶恢复常人并清空原路线进度。）*
- **阶层与战技（`U` / `I` / `O`）**：完成三场夜间**狩猎契约**晋升至 3 阶，解锁并升级**猎手鹰眼**（`U`）、**狼毒银网**（`I`）与**净月审判**（`O`）。
- **银誓淬火砧与 4 阶弑月武器**：在淬火砧上为**银鞣皮甲**、**银剑**与**银誓猎弩**进行词条淬火、修补与 0–3 阶升阶；击败**淬火砧 Alpha 试炼**可将双武器升至 **4 阶弑月终阶**（银剑兼具正面右键格挡与可配置的蚀月虚空斩击）。
- **村庄狼群守卫战与声望**：与银誓先锋并肩守卫村庄积累永久**银誓声望**，解锁村民与守月人交易折扣及专属军需货架。

猎人分支完整文档：[银誓猎人路线指南](docs/HUNTER-zh.md) · [狩猎契约与村庄守卫战流程](docs/HUNTER-TRIALS-SIEGE-zh.md) · [猎人装备、淬火锻造与试炼数值](docs/HUNTER-GEAR-TRIALS-zh.md)。

## 默认按键

所有按键都可以在 Minecraft 的控制设置中修改。

| 按键 | 功能 |
|---|---|
| `K` | 打开狼人进阶界面（含**皮肤和动画**） |
| `J` | 变身或恢复人形 |
| `G` | 切换四足狼形态 |
| `H` | 切换野兽形态 |
| `V` | 开关狼人自动夜视 |
| `N` | 召唤狼灵 |
| `B` | 血腥撕咬 |
| `R` | 月血沸腾 |
| `Z` | 瞄准并释放野性飞跃 |
| `X` | 气味追踪（`Shift+X` 切换嗅觉） |
| `Y` | **震岳狼嚎**（变身时） / **打开银誓猎人手册** |
| `C` | 打开随从窗口 |
| `Left Alt` | 打开统一**技能轮盘**（狼人 / 猎人） |
| `U` | 猎人技能：**猎手鹰眼***（1 阶）* |
| `I` | 猎人技能：**狼毒银网***（2 阶）* |
| `O` | 猎人技能：**净月审判***（3 阶）* |

## 配置与数据包

通用配置文件：`config/howlingwerewolf-common.toml`（Fabric 版为 `config/howlingwerewolf-common.json`），另有客户端界面、音频与特效配置。修改涉及世界生成或较大玩法的参数前，建议先备份重要世界。

数据包可以扩展以下物品标签：

- `howlingwerewolf:silver_weapons`
- `howlingwerewolf:werewolf_meat`

完整配置与命令文档：[配置文件指南](docs/CONFIG-zh.md) · [管理员命令指南](docs/ADMIN_COMMANDS-zh.md)（[English](docs/ADMIN_COMMANDS.md)）。

### 快速试玩命令（需开启作弊 / OP）

自 v1.8.1 起，全部命令统一收口至 **`/howlingwerewolf`** 与短别名 **`/hw`**（旧顶层根 `/werewolf` 与 `/hunter` 已移除）：

- `/hw werewolf awaken @s` —— 立即觉醒并进入普通狼人形态
- `/hw werewolf setlevel @s 20` —— 设为 20 级（同时支持 `settreepoints` / `setskillpoints` / `settrial`）
- `/hw werewolf unlockalpha @s` —— 一键解锁**野兽形态（`H`）**与 Alpha 随从位
- `/hw hunter join @s` / `/hw hunter settier @s 3` / `/hw hunter givegear @s 4 0` —— 快速体验**银誓猎人**体系与 4 阶弑月武器
- `/locate structure #howlingwerewolf:werewolf_tribes` · `/locate structure #howlingwerewolf:hunter_watchtowers`

## 测试与兼容性

目前可玩版本已完成全流程实机测试：从新存档常规生存到击败末影龙、取得鞘翅。遇到问题请到 [GitHub Issues](https://github.com/R-Eatch/howling-werewolf/issues) 反馈。

反馈问题时，请提供：

- Minecraft 版本；
- 加载器名称与版本（Forge、NeoForge 或 Fabric）；
- 月厄狼人版本；
- 相关配置；
- 已安装 Mod 列表；
- 最新日志或崩溃报告。

## 源码与构建

项目维护 **Minecraft 1.21.1 NeoForge**（`main` 分支源码基线）、**Minecraft 1.21.1 Fabric**、**Minecraft 1.20.1 Forge**、**Minecraft 26.1.2 NeoForge** 与 **Minecraft 26.3 Fabric**（全部同步至 **`1.8.6`**，网络协议 **`48`**）。**Minecraft 1.21.11 Fabric** 在 **`1.3.8`** 暂停更新。

[GitHub 项目与最新动态](https://github.com/R-Eatch/howling-werewolf) · [版本说明与已发布文件](https://github.com/R-Eatch/howling-werewolf/releases) · [Modrinth](https://modrinth.com/mod/howling-werewolf) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/howling-werewolf) · [反馈问题](https://github.com/R-Eatch/howling-werewolf/issues)

各版本的更新日志详见[发布页](https://github.com/R-Eatch/howling-werewolf/releases)。

## 致谢 / Credits

特别感谢 [**Leo（thewolfulti）**](https://www.curseforge.com/members/thewolfulti/projects) 为本 Mod 设计、制作并分享 Modern 系列的 4 个模型，以及每个模型的 9 套皮肤。

特别感谢 [**PastaPangolin**](https://www.curseforge.com/members/pastapangolin) 为全部四套 Modern 模型制作并分享动态（Dynamic）系列原始第三人称变身动画；游戏内的动态变身动画由 **R_Eatch** 在其作品基础上改编完善。

上述模型、皮肤与动画均遵循本项目现有的美术资源协议 **CC BY-SA 4.0**。分享或改编时，请分别为 Modern 模型／皮肤保留 [**Leo（thewolfulti）**](https://www.curseforge.com/members/thewolfulti/projects) 的署名、为动态系列原始第三人称变身动画保留 [**PastaPangolin**](https://www.curseforge.com/members/pastapangolin) 的署名，注明修改并遵守相同方式共享要求。除另有说明外，其余全部内容——包括 Classic 模型、美术、战斗与主动技能动作、其他所有动画及视觉特效——均为 **R_Eatch** 原创。详见 [LICENSE-ASSETS.md](LICENSE-ASSETS.md) 与 [CREDITS.txt](CREDITS.txt)。

## 许可与版权

Copyright © 2026 R_Eatch.

除另有说明外，《月厄狼人（Howling Werewolf）》的原创源代码采用 Mozilla Public License 2.0（MPL-2.0）开源。

除另有说明外，本项目原创美术资源采用 Creative Commons Attribution-ShareAlike 4.0 International（CC BY-SA 4.0）授权。

欢迎创建分支、移植版本以及继续开发，无需事先获得授权。如果你发布了移植版、分支或重要衍生项目，也欢迎通过 GitHub 或邮件告诉我。

官方 Logo、Howling Werewolf / 月厄狼人项目品牌标识不自动包含在 CC BY-SA 4.0 授权范围内。第三方代码与素材继续适用其各自的原始许可证。详细规则见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。

## 项目独立性声明

月厄狼人是非官方社区 Mod。

本项目与 Microsoft、Mojang Studios、Minecraft Forge，以及为本项目提供灵感的其他狼人 Mod 创作者不存在隶属、认可、授权或官方合作关系。

本项目并非任何其他狼人 Mod 的移植、分支、官方续作或官方重制版。
