[简体中文](README.md) | English

# Cinematic Weapon Wheel

A floating, cinematic weapon and tool wheel for Minecraft, with four customizable presets.

## In-game wheel

- Hold **Left Alt** to open the wheel, scroll to select an item, and release Alt to equip it.
- While holding Alt, press **1–4** to switch presets.

![In-game weapon wheel](docs/gameplay-wheel.gif)

## Inventory preset editing

- Press **E** to open the inventory, then hold **Left or Right Alt**.
- Click an inventory item to add it to or remove it from the selected preset. Click an occupied wheel slot to remove the item, or drag items to change their placement.
- Press **1–4** or click the on-screen buttons to switch presets. Release Alt to close the editor.

![Inventory preset editing](docs/inventory-preset-wheel.gif)

Press **F8** to open settings.

## Installation

Choose the JAR matching your exact Minecraft version and mod loader, and place it in the instance's `mods` folder. Fabric also requires Fabric API.

Install the matching version on a supported modded server to enable multiplayer wheel synchronization.

## Supported build targets

| Minecraft version | Fabric | Forge | NeoForge |
|---|:---:|:---:|:---:|
| 1.20.1 | Yes | Yes | — |
| 1.20.2, 1.20.4, 1.20.6 | Yes | — | Yes |
| 1.21.1, 1.21.3, 1.21.4, 1.21.5, 1.21.8, 1.21.10, 1.21.11 | Yes | — | Yes |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3, 26.4, 26.4.1 | Yes | — | Yes |

18 exact Minecraft versions and 36 loader-specific build targets. These are exact targets, not every intermediate patch. See [versions/](versions/) for the corresponding loader and Java versions.

## Source build

The project uses one Stonecutter source tree. See [BUILDING.md](BUILDING.md) for build dependencies and commands, and [versions/](versions/) for target configurations.

The original production builds passed all 36 artifact checks. Later localization and icon-only updates kept compiled classes unchanged. This public source checkout retains the Fabric template placeholder icon, and its portability edits have not yet been rebuilt across all 36 targets in a clean environment. This repository currently provides source only.

## License

Original project code: [MIT License](LICENSE). The upstream Fabric template (CC0 1.0 Universal) and Gradle wrapper (Apache 2.0) retain their own licenses; see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.
