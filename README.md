# Cinematic Weapon Wheel / 电影级武器轮盘

A floating, cinematic weapon and tool wheel for Minecraft, with four customizable presets.

一个悬浮在玩家身边的电影级武器、工具轮盘，支持四套自定义预设。

## In-game wheel / 游戏内轮盘

- Hold **Left Alt**, scroll to select an item, and release Alt to equip it.
- While holding Alt, press **1–4** to switch presets.

- 按住 **左 Alt** 打开轮盘，滚动鼠标滚轮选择物品，松开 Alt 即可装备。
- 按住 Alt 时按 **1–4** 可以切换预设。

![In-game weapon wheel](docs/gameplay-wheel.gif)

## Inventory presets / 背包预设编辑

- Press **E** to open inventory, then hold **Left or Right Alt**.
- Click an inventory item to add it to or remove it from the selected preset. Click an occupied wheel slot to remove it; drag items to change their placement.
- Choose a preset with **1–4** or the on-screen buttons. Release Alt to close.

- 按 **E** 打开背包，然后按住 **左 Alt 或右 Alt**。
- 点击背包物品添加或移除；点击轮盘中已有物品可移除，拖动物品可以调整位置。
- 按 **1–4** 或点击界面上的按钮切换预设，松开 Alt 关闭编辑界面。

![Inventory preset editing](docs/inventory-preset-wheel.gif)

Press **F8** for settings. / 按 **F8** 打开设置。

## Installation / 安装

Choose the exact Minecraft version and mod loader, and place the matching mod JAR in the instance's mods folder. Fabric also needs Fabric API. Install the matching version on a supported modded server to enable multiplayer wheel synchronization.

选择游戏版本和模组加载器对应的 JAR，放入 mods 文件夹。Fabric 需要 Fabric API。需要多人轮盘同步时，在支持的服务端安装相同版本。

## Supported build targets / 构建目标

| Minecraft | Fabric | Forge | NeoForge |
|---|:---:|:---:|:---:|
| 1.20.1 | Yes | Yes | — |
| 1.20.2, 1.20.4, 1.20.6 | Yes | — | Yes |
| 1.21.1, 1.21.3, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11 | Yes | — | Yes |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4, 26.4.1 | Yes | — | Yes |

18 exact Minecraft versions; 36 loader-specific build targets. These are exact targets, not every intermediate patch. See [versions/](versions/) for loader and Java versions.

共 18 个具体游戏版本、36 个构建目标。并非区间内每个补丁版本均有独立构建。详见 [versions/](versions/)。

## Source build / 源码构建

One Stonecutter source tree; see [BUILDING.md](BUILDING.md) for instructions, and [versions/](versions/) for target metadata.

The original production build passed 36 artifact checks; later localization and icon-only package changes kept compiled classes unchanged. This public source checkout retains the Fabric template placeholder icon and has portability edits that have not yet been rebuilt across all 36 targets in a clean environment. This repository currently provides source only.

统一 Stonecutter 源码工程，构建依赖与命令见 [BUILDING.md](BUILDING.md)。原正式构建的 36 个目标均通过产物检查，后续翻译与图标更新未修改编译后的类。本公开仓库暂保留 Fabric 示例占位图，调整后的公开构建流程尚未在全新环境重跑全部目标。目前仓库只提供源码。

## License / 许可证

Original project code: [MIT](LICENSE). The upstream Fabric template (CC0 1.0 Universal) and Gradle wrapper (Apache 2.0) retain their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

项目原创代码使用 [MIT](LICENSE)；上游 Fabric 示例和 Gradle Wrapper 分别遵循其原始许可证，见 [第三方声明](THIRD_PARTY_NOTICES.md)。

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
