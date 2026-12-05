# 月厄狼人 · Fabric 1.21.1

[English](README.md)

这里是《月厄狼人》**Minecraft 1.21.1** 版的源码，分支 `1.21.1-fabric`。

| | |
|---|---|
| Mod 版本 | **1.6.5** |
| Minecraft Java 版 | 1.21.1 |
| Fabric Loader | 0.16.14 或更新版本 |
| Fabric API | 0.116.4+1.21.1 或更新版本 |
| Java | 21 |

用 `./gradlew build` 构建，JAR 位于 `build/libs/howlingwerewolf-1.6.5-fabric-1.21.1.jar`。服务端和每个客户端需安装同一版本（协议 32）。

## v1.6.5

- 修复 Fabric 1.21.1 与 GeckoLib 4 共装时的启动崩溃。覆盖变身动画的资源包请把文件移至 `assets/howlingwerewolf/werewolf_animations/dynamic/`，再按 **F3+T** 重载。

- 人类、狼人、野兽与四足狼的 12 种第三人称形态切换均有对应动画。由狼形切入 Modern 野兽或四足时先完成准备姿态与 5 刻整身交接，再无缝衔接原稿旋转演出；Modern 玩家叠层变回人类支持倒放退毛收爪。
- 镜头眼高缓动、世界变身特效、护甲与手持物交接及第一人称四足起身均与变身时长同步。程序化互切时长为 1.35–2.10 秒，Modern 野兽切换约 2.79–2.89 秒。
- 修复狼人与野兽展臂肩窝对齐、双足撑地腰腿衔接及玩家叠层爪子变身漂移，并精简成长指南说明。

## v1.6.4

- 变身时长随目标形态调整。相比 v1.6.3，多数形态的时长为 1.5 倍，野兽为 2.25 倍，四足狼为 1.125 倍。
- 第三人称变身时，来源模型会在新形态出现的过程中保持可见。动态动画按身体部位分别交接。

## v1.6.3

- 三界试炼在狼人等级 5、10、15 依次解锁，可在主世界夜间开启。天球在第 10、30、60 秒各召唤 4–7 只怪物，即使试炼中途天亮也会继续。最后一波分别迎战林荫灰狼、赤焰狂狼或银誓守月人队长。下界和末地来袭者的生命值提高，末地还可能出现猎人援军。可携随从参战。三场试炼均可重打，首通分别奖励 1/1、2/1、3/2 点技能点与技能树点。
- K 键进阶界面显示称号，内置交互指南显示试炼顺序和祭坛供品。增强特效下，Alpha 试炼拥有更大的专属天球。Alpha 试炼要求 15 级并通过三界试炼。已有 Alpha 胜利记录的玩家保留 Alpha 称号，并可在 15 级重打 Alpha 试炼。
- 四套现代模型支持关键帧变身，资源包覆盖可用 **F3+T** 重载。动态模式下，第一人称手臂会演出狼毛和利爪的生长与消退。将 `config/howlingwerewolf-client.json` 中的 `effects.transformAnimationStyle` 设为 `"classic"` 可切换为第三人称程序式过渡与第一人称手臂即时切换。
- 新增三界进度成就。The Last Alpha 要求击败 Alpha 并达到 20 级。

## v1.6.0

- 增加阵营探索地图、引导进度和银誓猎弩配方解锁。安装 Trinkets 后，Alpha 狼人徽章也可装备在项链槽（`chest/necklace`）。[交易表](docs/COMPANION-TABLES-zh.md#商人交易)
- 月血沸腾、血腥撕咬、狼灵、野性飞跃、变身和试炼均有增强表现，可在 `config/howlingwerewolf-client.json` 切回经典特效。服务端可调整空手爪击与造成伤害的飞跃落地倍率。[配置指南](docs/CONFIG-zh.md)
- 服务端统一变身入口，并将主动技能、战斗和生存规则拆入各自模块。Alpha 受击时播放通用受击音效。
- 资源包可独立替换猎人、银誓守夜人和守月人的 Blockbench 模型，按 **F3+T** 热重载。[猎人模型指南](docs/CUSTOM_SKINS-zh.md#猎人模型)

玩法介绍、其他版本与下载见 [main 分支](https://github.com/R-Eatch/howling-werewolf)。

代码采用 MPL-2.0，原创美术采用 CC BY-SA 4.0，详见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。
