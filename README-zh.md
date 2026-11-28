# 月厄狼人 · Forge 1.20.1

[English](README.md)

这里是《月厄狼人》**Minecraft 1.20.1** 版的源码，分支 `1.20.1-forge`。

| | |
|---|---|
| Mod 版本 | **1.6.0** |
| Minecraft Java 版 | 1.20.1 |
| Forge | 47.4.16 或更新版本 |
| Java | 17 |

用 `./gradlew build` 构建，JAR 位于 `build/libs/howlingwerewolf-1.6.0-forge.jar`。服务端和客户端需安装同一版本（网络协议 29）。

## v1.6.0

- 阵营首领与召唤的狼人兄弟出售探险家地图。新增六项指引进度，覆盖主动技能、阵营据点、银皮套装和阵营交易。
- 默认启用增强技能与仪式特效。客户端配置可将 `visualStyle` 设为 `classic` 使用经典粒子，也可用 `skillScreenEffects` 关闭屏幕特效。两种风格均保留野性飞跃选择盘。
- 服务端可调节 `gameplay.werewolfClawDamageMultiplier`。安装 Curios 5.x 后，护符槽中的 Alpha 狼人徽章可提供被动经验和复起效果。系统优先使用快捷栏中的徽章。
- 猎人改用外置贴图的 Blockbench 模型。资源包可覆盖 `hunter.bbmodel`、`hunter_watcher.bbmodel` 和 `hunter_captain.bbmodel`，按 F3+T 重新加载。

参阅[配置指南](docs/CONFIG-zh.md)、[进阶指南](docs/PROGRESSION-zh.md)及[随从指南](docs/COMPANIONS-zh.md)。

玩法介绍、其他版本与下载见 [main 分支](https://github.com/R-Eatch/howling-werewolf)。

代码采用 MPL-2.0，原创美术采用 CC BY-SA 4.0，详见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。
