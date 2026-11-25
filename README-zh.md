# 月厄狼人 · NeoForge 1.21.1

[English](README.md)

这里是《月厄狼人》**Minecraft 1.21.1** 版的源码，分支 `1.21.1-neoforge`。

| | |
|---|---|
| Mod 版本 | **1.5.3** |
| Minecraft Java 版 | 1.21.1 |
| NeoForge | 21.1.248 或更新的 21.1.x |
| Java | 21 |

用 `./gradlew build` 构建，JAR 位于 `build/libs/howlingwerewolf-1.5.3-neoforge.jar`。服务端和每个客户端需安装同一版本。

v1.5.3 升级气味追踪（2 技能点，贴地扩散风波与瞬间爆发高亮，风中众息 32 格 / 锁味追猎 64 格，四足狼 +25%、满月 +20%、雨中 -25%，持续 12 秒 / 冷却 40 秒），优化野性飞跃（多弧线自适应寻路、立体高对比度选择盘与轨迹预览、蓄力期防偏移锁定），调大月血沸腾狼嚎音效，并包含发光瞳色、狼人饮食配置、随从夜间寻床、原版狼音效与静默商人报价。

v1.5.1 新增**气味追踪**技能（默认 `X` 键 / `Shift+X` 切换模式，1 技能点，支持众生感知红/黄/绿阵营嗅探与定向物种追踪，含纯客户端彩色轮廓与气味微粒）、配置文件肉食兼容（`additionalWerewolfMeatEntries`，默认含 `*meat*` 通配符并保留 `#howlingwerewolf:werewolf_meat`）、皮肤界面**发光眼睛**开关（默认开启，NPC/随从由 `npcGlowingEyes` 控制，支持 `*_eye.png` 资源包自定义瞳色）、休息模式随从在可睡觉夜晚与雷雨天自动就近寻床入睡与双语对话，并修复猎人刷怪蛋及自然生成猎人无法刷出银誓猎弩的问题。

教程、随从指南与既有对白采用新版中英文润色文本，狼人酋长和守月人队长各新增三段随机闲谈。

玩法介绍、其他版本与下载见 [main 分支](https://github.com/R-Eatch/howling-werewolf)。

代码采用 MPL-2.0，原创美术采用 CC BY-SA 4.0，详见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。
