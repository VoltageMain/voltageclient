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

## Features

142 modules grouped by category. Expand a category to see the list.

<details>
<summary><b>Combat</b> (20)</summary>

| | | |
|:--|:--|:--|
| AimAssist | AimBot | AnchorAura |
| AntiBot | Aura | AutoCerberus |
| AutoCrystal | AutoGapple | AutoPotion |
| AutoSwap | AutoThrow | AutoTotem |
| ElytraMace | Rich | TpAura |
| TpsSync | TriggerBot | TripleSwap |
| Velocity | WTap |  |

</details>

<details>
<summary><b>Movement</b> (21)</summary>

| | | |
|:--|:--|:--|
| AirStuck | Blink | ClickTP |
| ElytraBoost | ElytraFly | ElytraSpeed |
| Flight | FreeCam | GrimGlide |
| Gui Move | HighJump | NoSlow |
| NoWeb | Phase | PhaseTP |
| Scaffold | Speed | Spider |
| Sprint | Strafev2 | TargetStrafe |

</details>

<details>
<summary><b>Visuals</b> (66)</summary>

| | | |
|:--|:--|:--|
| AFK Camera | Ambience | AnchorFX |
| Armor | Arrows | AspectRatio |
| Beautifully | BoxEsp | Bubbles |
| Cigar Emote | ClawdPet | ClientSounds |
| ColorPlus | Cooldowns | CustomChat |
| CustomModels | EntityEsp | FakeRotation |
| FireFly | FrameSync | FreeLook |
| FullBright | GlowKill | HitColor |
| HitPop | HoleESP | ItemPhysics |
| Jellyfish | JumpCircles | KeyBinds |
| KillEffect | Larp | Lighting |
| Lightning | Lyrics3D | MotionBlur |
| MusicHud | Nametags | NarutoRun |
| NightMode | Particles | Potions |
| Predictions | PrismShards | RainCircles |
| RayTrace | Removals | RiftSparks |
| Saturation | SeeInvisibles | ServerBinds |
| ShaderESP | ShaderHands | SwingAnimations |
| TargetESP | TargetHUD | TNTBOOM |
| TNTTimer | Totem Skins | TotemPop |
| Trails | ViewModel | Watermark |
| WetWorld | WindFX | Zoom |

</details>

<details>
<summary><b>Player</b> (15)</summary>

| | | |
|:--|:--|:--|
| AuctionHelper | AutoAhSell | AutoArmor |
| AutoBuy | AutoCollector | AutoEat |
| AutoFish | AutoTool | ChestStealer |
| FastBreak | FastExp | NoDelay Right Click |
| NoInteract | NoJumpDelay | NoPush |

</details>

<details>
<summary><b>PvE</b> (7)</summary>

| | | |
|:--|:--|:--|
| AncientFarm | AppleFarm | AutoFarmRW |
| AutoMine | AutoWarden | AutoZamok |
| WarpFarm |  |  |

</details>

<details>
<summary><b>Misc</b> (12)</summary>

| | | |
|:--|:--|:--|
| AimTrainer | Anime | AutoAccept |
| ClickPearl | ElytraHelper | Ktleave |
| Music | NameProtect | Saper |
| ServerHelper | StructureInfo | Telegram |

</details>

<details>
<summary><b>Swords</b> (1)</summary>

| | | |
|:--|:--|:--|
| Item Replacer |  |  |

</details>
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
