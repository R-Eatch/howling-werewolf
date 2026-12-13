# 月厄狼人 · Forge 1.20.1

[English](README.md)

这里是《月厄狼人》**Minecraft 1.20.1** 版的源码，分支 `1.20.1-forge`。

| | |
|---|---|
| Mod 版本 | **1.6.8** |
| Minecraft Java 版 | 1.20.1 |
| Forge | 47.4.16 或更新版本 |
| Java | 17 |

用 `./gradlew build` 构建，JAR 位于 `build/libs/howlingwerewolf-1.6.8-forge.jar`。服务端和客户端需安装同一版本（网络协议 34）。

## v1.6.8

- 经典和现代模型共用独立持物层，处理双手持物、四足衔物和变身时的物品交接。服务端可用 `forms.enableBeastForm` 禁用野兽形态，默认开启。试炼音乐使用同一个跨版本资源包。

- 用 `/werewolf status` 查看野性值。野性值蓄满时，双足狼人和四足狼会失控 15 秒。没有目标时会四处奔窜，发现 24 格内可见的敌人或猎物后，会锁定并追到近身出爪。每次击杀恢复 1 点饱食度和 2 点生命值。**快捷栏全满时会丢出第 2 格的整组物品。** 野兽形态会触发原始狂怒，仍能自由行动。
- 主世界满月夜，「满月赐福」生效时会短暂显示文字提示。按 **K** 打开「变身与满月」查看加成，在「狼人特性」了解失控规则。详见[配置指南](docs/CONFIG-zh.md#野性值与满月)。
- 修正 Modern 野兽奔跑时的髋部连接，以及从人形变为狼人时的手臂衔接。
- 试炼音乐需单独安装并启用「月厄狼人 · 试炼音乐」资源包。缺少对应曲目时，原版音乐照常播放。
- Alpha 试炼在仪式激活、猎人波次、Alpha 初战和 Alpha 复起四个阶段之间交叉淡入淡出。主世界、下界和末地三场试炼各自循环一首曲目，从点燃仪式连续播放至三波结束。播放试炼音乐时会停止原版背景音乐。
- 在 `config/howlingwerewolf-client.toml` 中将 `audio.playTrialMusic` 设为 `false` 可关闭试炼音乐，默认开启。
- 资源包可逐首替换 `assets/howlingwerewolf/sounds/music/trial/` 下的曲目，也可覆盖 `sounds.json` 中的对应条目。游戏中按 **F3+T** 重载。 [试炼音乐配置](docs/CONFIG-zh.md#试炼音乐)

运行时 JEI 为可选组件。离线构建可通过 `-PwerewolfJeiApi=/path/to/jei.jar` 使用本地 Forge 1.20.1 JEI JAR。

## v1.6.5

- 修复 Forge 1.20.1 与 GeckoLib 4 共装时的启动崩溃。已有变身动画覆盖的资源包请把文件移至 `assets/howlingwerewolf/werewolf_animations/dynamic/`，再按 **F3+T** 重载。
- 人类、狼人、野兽与四足狼的 12 种第三人称形态切换均有对应动画。由狼形切入 Modern 野兽或四足时先完成准备姿态与 5 刻整身交接，再无缝衔接原稿旋转演出；Modern 玩家叠层变回人类支持倒放退毛收爪。
- 镜头眼高缓动、世界变身特效、护甲与手持物交接及第一人称四足起身均与变身时长同步。程序化互切时长为 1.35–2.10 秒，Modern 野兽切换约 2.79–2.89 秒。
- 修复狼人与野兽展臂肩窝对齐、双足撑地腰腿衔接及玩家叠层爪子变身漂移，并精简成长指南说明。

## v1.6.4

- 变身时长随目标形态调整。相比 v1.6.3，多数形态的时长为 1.5 倍，野兽为 2.25 倍，四足狼为 1.125 倍。
- 第三人称变身时，来源模型会在新形态出现的过程中保持可见。动态动画按身体部位分别交接。

## v1.6.3

- 三界试炼在狼人等级 5、10、15 依次解锁。天球在第 10、30、60 秒各召唤 4–7 只怪物，最后一波分别迎战林荫灰狼、赤焰狂狼或银誓守月人队长。下界和末地来袭者的生命值提高，末地还可能出现猎人援军。可携随从参战。三场首通分别奖励 1/1、2/1、3/2 点技能点与技能树点，通关后可重复挑战但无额外点数奖励。
- K 键进阶界面显示称号，内置交互指南显示试炼顺序和祭坛供品。增强特效下，Alpha 试炼拥有更大的专属天球。Alpha 试炼要求 15 级并通过三界试炼。已有 Alpha 胜利记录的玩家保留 Alpha 称号，并可在 15 级重打 Alpha 试炼。
- 四套现代模型支持关键帧变身，资源包覆盖可用 **F3+T** 重载。`effects.transformAnimationStyle` 设为 `"classic"` 可切换为第三人称弹性缩放与第一人称手臂即时切换。动态模式下，第一人称手臂会演出狼毛和利爪的生长与消退。
- 新增三界进度成就。The Last Alpha 要求击败 Alpha 并达到 20 级。

## v1.6.0

- 阵营首领与召唤的狼人兄弟出售探险家地图。新增六项指引进度，覆盖主动技能、阵营据点、银皮套装和阵营交易。
- 默认启用增强技能与仪式特效。客户端配置可将 `visualStyle` 设为 `classic` 使用经典粒子，也可用 `skillScreenEffects` 关闭屏幕特效。两种风格均保留野性飞跃选择盘。
- 服务端可调节 `gameplay.werewolfClawDamageMultiplier`。安装 Curios 5.x 后，护符槽中的 Alpha 狼人徽章可提供被动经验和复起效果。系统优先使用快捷栏中的徽章。
- 猎人改用外置贴图的 Blockbench 模型。资源包可覆盖 `hunter.bbmodel`、`hunter_watcher.bbmodel` 和 `hunter_captain.bbmodel`，按 F3+T 重新加载。

参阅[配置指南](docs/CONFIG-zh.md)、[进阶指南](docs/PROGRESSION-zh.md)及[随从指南](docs/COMPANIONS-zh.md)。

玩法介绍、其他版本与下载见 [main 分支](https://github.com/R-Eatch/howling-werewolf)。

代码采用 MPL-2.0，原创美术采用 CC BY-SA 4.0，详见 [LICENSE.md](LICENSE.md) 与 [LICENSE-ASSETS.md](LICENSE-ASSETS.md)。
