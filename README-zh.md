# 月厄狼人 · NeoForge 1.21.1

[English](README.md)

这里是《月厄狼人》**Minecraft 1.21.1** 版的源码，分支 `1.21.1-neoforge`。

| | |
|---|---|
| Mod 版本 | **1.5.2** |
| Minecraft Java 版 | 1.21.1 |
| NeoForge | 21.1.248 或更新的 21.1.x |
| Java | 21 |

用 `./gradlew build` 构建，JAR 位于 `build/libs/howlingwerewolf-1.5.2-neoforge.jar`。服务端和每个客户端需安装同一版本。

v1.5.2 新增气味追踪、发光瞳色、狼人饮食配置和随从夜间寻床。服务端复核选靶和遮挡，床会在失去占用者后恢复。野生狼人、部落狼人和狼人兄弟使用原创语音，狼人商人报价与成交时保持安静。

v1.5.1 新增**气味追踪**技能（默认 `X` 键 / `Shift+X` 切换模式，1 技能点，支持众生感知红/黄/绿阵营嗅探与定向物种追踪，含纯客户端彩色轮廓与气味微粒）、配置文件肉食兼容（`additionalWerewolfMeatEntries`，默认含 `*meat*` 通配符并保留 `#howlingwerewolf:werewolf_meat`）、皮肤界面**发光眼睛**开关（默认开启，NPC/随从由 `npcGlowingEyes` 控制，支持 `*_eye.png` 资源包自定义瞳色）、休息模式随从在可睡觉夜晚与雷雨天自动就近寻床入睡与双语对话，并修复猎人刷怪蛋及自然生成猎人无法刷出银誓猎弩的问题。

教程、随从指南与既有对白采用新版中英文润色文本，狼人酋长和守月人队长各新增三段随机闲谈。

玩法介绍、其他版本与下载见 [main 分支](https://github.com/R-Eatch/howling-werewolf)。

代码采用 MPL-2.0，原创美术采用 CC BY-SA 4.0，详见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。
