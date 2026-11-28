# 月厄狼人 · NeoForge 26.1.2

[English](README.md)

这里是《月厄狼人》**Minecraft 26.1.2** 版的源码，分支 `26.1.2-neoforge`。

| | |
|---|---|
| Mod 版本 | **1.6.0** |
| Minecraft Java 版 | 26.1.2 |
| NeoForge | 26.1.2.122 或更新的 26.1.2.x |
| Java | 25 |

用 `./gradlew build` 构建，JAR 位于 `build/libs/howlingwerewolf-1.6.0-neoforge-26.1.2.jar`。服务端和每个客户端需安装同一版本（网络协议 29）。

## v1.6.0

- 部落酋长和银誓守月人出售通往对方据点的探险地图，召唤的狼人兄弟可出售两种地图。新增指南进度，并补齐银誓猎弩的配方书解锁。 [商人交易表](docs/COMPANION-TABLES-zh.md#商人交易)
- 增强特效加入心跳血红暗角、虚脱冰霜、渐隐气味兽迹和 18 格试炼结界。Alpha 复起时结界转为苍白月火。可切换经典粒子和双层风息环。 [客户端配置](docs/CONFIG-zh.md#技能特效effects)
- 统一玩家形态切换入口。服务端可调整空手爪击和有伤害的野性飞跃落地倍率。狼人和银鞣皮减伤在法术改写伤害后结算。 [进阶与伤害](docs/PROGRESSION-zh.md)
- 猎人、银誓守夜人和银誓守月人支持资源包模型覆盖和 **F3+T** 重新加载。Alpha 狼人改用原版通用受击音效。 [猎人模型指南](docs/CUSTOM_SKINS-zh.md#猎人模型)

玩法介绍、其他版本与下载见 [main 分支](https://github.com/R-Eatch/howling-werewolf)。

代码采用 MPL-2.0，原创美术采用 CC BY-SA 4.0，详见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。
