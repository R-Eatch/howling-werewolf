# 月厄狼人 · Fabric 1.21.1

[English](README.md)

这里是《月厄狼人》**Minecraft 1.21.1** 版的源码，分支 `1.21.1-fabric`。

| | |
|---|---|
| Mod 版本 | **1.6.0** |
| Minecraft Java 版 | 1.21.1 |
| Fabric Loader | 0.16.14 或更新版本 |
| Fabric API | 0.116.4+1.21.1 或更新版本 |
| Java | 21 |

用 `./gradlew build` 构建，JAR 位于 `build/libs/howlingwerewolf-1.6.0-fabric-1.21.1.jar`。服务端和每个客户端需安装同一版本。

## v1.6.0

- 增加阵营探索地图、引导进度和银誓猎弩配方解锁。安装 Trinkets 后，Alpha 狼人徽章也可装备在项链槽（`chest/necklace`）。[交易表](docs/COMPANION-TABLES-zh.md#商人交易)
- 月血沸腾、血腥撕咬、狼灵、野性飞跃、变身和试炼均有增强表现，可在 `config/howlingwerewolf-client.json` 切回经典特效。服务端可调整空手爪击与造成伤害的飞跃落地倍率。[配置指南](docs/CONFIG-zh.md)
- 服务端统一变身入口，并将主动技能、战斗和生存规则拆入各自模块。Alpha 受击时播放通用受击音效。
- 资源包可独立替换猎人、银誓守夜人和守月人的 Blockbench 模型，按 **F3+T** 热重载。[猎人模型指南](docs/CUSTOM_SKINS-zh.md#猎人模型)

玩法介绍、其他版本与下载见 [main 分支](https://github.com/R-Eatch/howling-werewolf)。

代码采用 MPL-2.0，原创美术采用 CC BY-SA 4.0，详见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。
