<div align="center">

# Voltage Client

Client-side utility mod for Minecraft 26.2 on Fabric.

[![Telegram](https://img.shields.io/badge/Telegram-%40voltageclientik-2CA5E0?style=for-the-badge&logo=telegram&logoColor=white)](https://t.me/voltageclientik)
[![Release](https://img.shields.io/github/v/release/VoltageMain/voltageclient?style=for-the-badge&label=release&color=5865F2)](https://github.com/VoltageMain/voltageclient/releases)
[![License](https://img.shields.io/github/license/VoltageMain/voltageclient?style=for-the-badge&color=3DA639)](https://github.com/VoltageMain/voltageclient/blob/main/LICENSE)
[![Minecraft](https://img.shields.io/badge/Minecraft-26.2-62B47A?style=for-the-badge)](https://www.minecraft.net/)
[![Fabric](https://img.shields.io/badge/Fabric-0.18.4%2B-DBB69C?style=for-the-badge)](https://fabricmc.net/)

</div>

## Screenshots

| | |
|---|---|
| ![In-game HUD with watermark, target info and music player](docs/screenshots/photo1.jpg) | ![In-game HUD with keybinds, effects and ESP](docs/screenshots/photo2.jpg) |

## Requirements

- Minecraft 26.2
- Fabric Loader 0.18.4 or newer
- Java 25

## Installation

1. Install Fabric Loader for Minecraft 26.2.
2. Put `voltage-client-0.1.0.jar` into the `mods` folder.
3. Start the game with the Fabric profile.

Fabric API, Mod Menu, In-Game Account Switcher and ViaFabricPlus are bundled inside the jar, no extra downloads are needed.

## Building

JDK 25 is required. The jars the project compiles against live in `libs/` and are not tracked in this repository, they are published with the releases.

```bash
./gradlew clientJar
```

The jar is written to `build/libs/`.

## Status

Active development. Releases stay marked as pre-release until the core is stable.

## Third-party components

Bundled components keep their own licenses, see `LICENSE_modmenu`, `LICENSE_MixinExtras`, `LICENSE_viafabricplus` and `NOTICE`.

## License

MIT, see [LICENSE](LICENSE).
