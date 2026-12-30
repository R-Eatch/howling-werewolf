# 制作自己的狼人皮肤

适用于 **月厄狼人 1.8.6 · Minecraft 1.21.1 NeoForge**。无需安装额外 Mod。

## 内置毛色对应关系

切换模型时，内置毛色会按同一顺序对应。Classic 保留原有标识，Adrian 对应 Rusty，Onyx 对应 Black，Ivory 对应 Snowy。其余六种沿用相同名称，包括 Ashen、Chestnut、Pale、Spotted、Stripped 和 Woods。两种模型的 UV 布局不同，绘制时需要使用对应模板。

## 从游戏内开始

1. 打开狼人菜单（默认 **K**）→ **皮肤和动画**，先在右上角选 **Classic / Modern**，再点击 **创建模板**。游戏会打开新建的资源包文件夹，其中包含当前系列的三形态贴图、Blockbench 模板和本说明；两套模型均可导出当前选中的内置配色。选择自定义皮肤时，Classic 使用 Adrian，Modern 使用 Ashen。重复点击会创建新文件夹，不会覆盖你的作品。
2. 用 [Blockbench](https://www.blockbench.net/) 打开 `blockbench` 文件夹中的 `.bbmodel`，切到 **Paint / 绘制** 模式画毛色、纹理和眼睛。请保留模型、UV 和透明区域；可以先只画一个形态。
3. 在 Blockbench 的纹理面板中**导出 PNG**，覆盖下表对应的文件。**只保存 `.bbmodel` 不会更新游戏皮肤**；未修改的形态仍使用模板中的配色。
4. 返回“皮肤和动画”页 → **资源包**，启用新建的 **My Wolf** 资源包并点击完成。选择导出时的 Classic / Modern 系列，用左侧翻页箭头找到 **My Wolf**，预览三个形态后点击 **应用**。
5. 之后修改 PNG 或皮肤说明，按 **F3 + T** 重新加载资源即可，无需重启游戏。

| 模板 | 导出的 PNG（资源包根目录下） | 默认尺寸 |
|---|---|---|
| `blockbench/werewolf.bbmodel` | `assets/mywolf/textures/entity/werewolf.png` | 128 × 128 |
| `blockbench/quadruped.bbmodel` | `assets/mywolf/textures/entity/quadruped_werewolf.png` | 64 × 32 |
| `blockbench/beast.bbmodel` | `assets/mywolf/textures/entity/beast.png` | 128 × 128 |

上述表格为 **Classic** 尺寸。**Modern** 的双足狼人和四足狼 UV 基准均为 **128 × 128**，野兽为 **256 × 256**；源贴图分别为 512 × 512、512 × 512、1024 × 1024。模板中的实际 PNG 已匹配对应模型。

游戏内创建的模板会把上述 `mywolf` 自动换成唯一的 `wolfskin_…` 文件夹名，以免多个作品互相覆盖。请使用你文件夹中实际存在的路径。可以编辑 `assets/<该文件夹名>/werewolf_skins/custom.json` 中的 `name`、`description`、`author`。JSON 的 `"model": "classic"` 或 `"model": "modern"` 决定使用哪套模型；省略时按 Classic 处理。`pack.mcmeta` 中的 `description` 用于修改资源包描述；资源包列表中的标题来自文件夹或 ZIP 文件名。

在“皮肤和动画”界面选择 Modern 后，可以在页首切换**完整模型／玩家模型**。两种双足样式读取同一套狼人的毛色纹理。玩家模型的身体仍使用你的 Minecraft 皮肤与动作，选中的毛色用于狼耳、利爪和尾巴。

### 自定义发光瞳色（`*_eye.png`）

完整模型支持发光眼睛（可在**皮肤和动画 → 发光眼睛**开关，默认开启）。点击**创建模板**时，会同步导出带透明底的 `werewolf_eye.png`、`quadruped_werewolf_eye.png` 与 `beast_eye.png`；直接重绘对应 `*_eye.png`（或在资源包中为任意内置/自定义贴图放置同名 `*_eye.png`，或在 `custom.json` 中声明可选的 `"eyes"` 字段）即可自由定制发光瞳色与形状。未提供 `*_eye.png` 时，模组会自动从底图提取默认眼部像素作为自发光层。

开启增强技能特效后，月血沸腾会暂时将发光眼染成血红。眼部形状仍由贴图决定，发光眼开关决定是否显示这一层。 [配置指南](CONFIG-zh.md)

## 分享与常见问题

- 将 `pack.mcmeta`、`assets` 等文件压缩到 ZIP 根目录，发给朋友放入自己的 `resourcepacks` 并启用。双方还需要安装 1.8.6 Mod。服务器也可以通过原版服务器资源包分发功能提供同一个包。
- 联机同步模型系列和皮肤 ID，不会自动上传图片。没有安装对应资源包的人会看到对应系列的默认皮肤（Classic 为 Adrian，Modern 为 Ashen）；已选皮肤 ID 仍保留，重新启用包后恢复。分享后不要随意改命名空间文件夹或 `custom.json` 文件名，它们共同决定皮肤 ID。
- 普通玩家的 64 × 64 人形皮肤不能直接套用。三张 PNG 都必须存在，支持表中尺寸的 **1、2、3、4 倍等比放大**，每张不超过 **1 MiB**。
- 皮肤 JSON 不超过 16 KiB；名称和作者各最多 48 字符，介绍最多 160 字符。自定义命名空间不能使用保留的 `howlingwerewolf`。无效条目会跳过，原因见 `logs/latest.log`。
- 自定义皮肤包中的 `blockbench/*.bbmodel` 仍是绘画和 UV 参考；游戏通过 PNG 和皮肤 JSON 添加配色，不会自动加载这里修改的模型或动作。Modern 本身的三个 bbmodel 位于 Mod 内的 `assets/howlingwerewolf/models/entity/modern/`，由独立的模型加载器读取；当前文件不含关键帧，动作为现有逻辑的骨骼适配。

公开模板也在源码的 `examples/custom-skin-pack` 文件夹中；手动复制整个文件夹到 `resourcepacks` 即可使用。

Classic 模板美术由 R_Eatch 创作，采用 [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/)。分享基于模板绘制的作品时请署名、注明修改并保留相同许可，详见 [美术许可](../LICENSE-ASSETS.md)。

Modern 普通狼人、四足狼和野兽三个模型，以及每个模型的九套皮肤，由 **thewolfulti**
设计、制作并分享。这批资源及其绘画模板同样遵循 **CC BY-SA 4.0** 协议。分享改编作品时，
请保留 thewolfulti 的署名、注明修改并沿用相同协议。

## 猎人模型

资源包可以用 Blockbench 5.0 的 `modded_entity` 工程替换猎人模型。使用盒式 UV 并翻转 Y 轴。工程的 UV 分辨率应与 PNG 图集匹配，内置贴图为 64 × 64。将文件放在 `assets/howlingwerewolf/` 下，按 **F3+T** 重新加载。

| 变体 | 模型 | 独立 PNG |
| --- | --- | --- |
| 猎人 | `models/entity/hunter.bbmodel` | `textures/entity/hunter.png` |
| 银誓守夜人 | `models/entity/hunter_watcher.bbmodel`（可选） | `textures/entity/hunter_watcher.png` |
| 银誓守月人 | `models/entity/hunter_captain.bbmodel`（可选） | `textures/entity/hunter_captain.png` |

PNG 贴图单独存放。加载器会跳过无效模型，并在 `logs/latest.log` 记录原因。变体缺少有效模型时，使用当前加载的 `hunter.bbmodel`。

保留 `head`、`body`、`right_arm`、`left_arm`、`right_leg` 和 `left_leg` 六个顶层骨骼，以沿用人形动画、手持物和护甲定位。可以添加箭袋或披风等子骨骼。`hat` 是可选骨骼，`body` 下可选的 `front_tail` 和 `back_tail` 会随腿部摆动。
