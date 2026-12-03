# 月厄狼人 · NeoForge 26.1.2

[English](README.md)

这里是《月厄狼人》**Minecraft 26.1.2** 版的源码，分支 `26.1.2-neoforge`。

| | |
|---|---|
| Mod 版本 | **1.6.3** |
| Minecraft Java 版 | 26.1.2 |
| NeoForge | 26.1.2.122 或更新的 26.1.2.x |
| Java | 25 |

用 `./gradlew build` 构建，JAR 位于 `build/libs/howlingwerewolf-1.6.3-neoforge-26.1.2.jar`。服务端和每个客户端需安装同一版本（网络协议 32）。

## v1.6.3

- 三界试炼在狼人等级 5、10、15 依次解锁。天球在第 10、30、60 秒各召唤 4–7 只怪物，最后一波分别迎战林荫灰狼、赤焰狂狼或银誓守月人队长。下界和末地来袭者的生命值提高，末地还可能出现猎人援军。可携随从参战。三场首通分别奖励 1/1、2/1、3/2 点技能点与技能树点，通关后可重复挑战但无额外点数奖励。
- K 键进阶界面显示称号，内置交互指南显示试炼顺序和祭坛供品。增强特效下，Alpha 试炼拥有更大的专属天球。Alpha 试炼要求 15 级并通过三界试炼。已有 Alpha 胜利记录的玩家保留 Alpha 称号，并可在 15 级重打 Alpha 试炼。
- 四套现代模型的变身关键帧从 `assets/howlingwerewolf/animations/dynamic/` 载入，资源包覆盖可用 **F3+T** 重载。`effects.transformAnimationStyle` 设为 `"classic"` 可切换为第三人称弹性缩放与第一人称手臂即时切换。动态模式下，第一人称手臂会演出狼毛和利爪的生长与消退。
- 新增三界进度成就。The Last Alpha 要求击败 Alpha 并达到 20 级。

## v1.6.0

- 部落酋长和银誓守月人出售通往对方据点的探险地图，召唤的狼人兄弟可出售两种地图。新增指南进度，并补齐银誓猎弩的配方书解锁。 [商人交易表](docs/COMPANION-TABLES-zh.md#商人交易)
- 增强特效加入心跳血红暗角、虚脱冰霜、渐隐气味兽迹和 18 格试炼结界。Alpha 复起时结界转为苍白月火。可切换经典粒子和双层风息环。 [客户端配置](docs/CONFIG-zh.md#技能特效effects)
- 统一玩家形态切换入口。服务端可调整空手爪击和有伤害的野性飞跃落地倍率。狼人和银鞣皮减伤在法术改写伤害后结算。 [进阶与伤害](docs/PROGRESSION-zh.md)
- 猎人、银誓守夜人和银誓守月人支持资源包模型覆盖和 **F3+T** 重新加载。Alpha 狼人改用原版通用受击音效。 [猎人模型指南](docs/CUSTOM_SKINS-zh.md#猎人模型)

玩法介绍、其他版本与下载见 [main 分支](https://github.com/R-Eatch/howling-werewolf)。

代码采用 MPL-2.0，原创美术采用 CC BY-SA 4.0，详见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。
