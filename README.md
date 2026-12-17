# Heliolune

<img src="common/src/main/resources/assets/heliolune/icon.png" alt="Heliolune 模组图标" width="160">

[English](README_EN.md) | 简体中文

![Minecraft 26.4](https://img.shields.io/badge/Minecraft-26.4-62B47A)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBBF8B)
![NeoForge](https://img.shields.io/badge/Loader-NeoForge-E68A2E)
![Java 25](https://img.shields.io/badge/Java-25-ED8B00)
![Version](https://img.shields.io/badge/Version-0.1.2--Alpha-red)
![License](https://img.shields.io/badge/License-Apache--2.0-blue)

Heliolune 是面向 **Minecraft 26.4** 的写实日月天象模组：真实的日月运行与月相、日食与月食（含日全食日冕与血月），以及由天象驱动的玩法事件。支持 **Fabric** 与 **NeoForge**。

> **Alpha 社区测试版**：请先备份存档；遇到问题请附带加载器版本、`latest.log` 与截图提交到 [GitHub Issues](https://github.com/19136644525lxy/Heliolune/issues)。

**当前状态**：`0.1.2-Alpha`，面向 Minecraft 26.4 的 Fabric 与 NeoForge 测试版；70 项单元测试通过，Fabric 已实机验证日全食、血月、日月同辉（昼夜视觉、尺寸缩放与增益粒子）与 ModMenu 配置界面。

## 特性

- **写实天空**：太阳与月亮的运行、连续月相、天平动、月面纹理与事件染色。
- **日全食**：全局正午窗口（与玩家位置无关），真实月盘沿倾斜路径遮挡太阳，包含动态日冕、色球层、天空压暗与星星缓慢淡入。
- **月全食（血月）**：全局午夜窗口，血红色月面；所有玩家同时可见。
- **月亮事件**：超级月亮、微月、蓝月、黑月、丰收月、猎户月；配合轻度玩法变化（低重力、幸运、作物/繁殖加速、怪物经验等）。
- **日月同辉**：独立于日食的周期性特殊事件：每个 15 个游戏日周期随机触发一次，持续一个完整游戏日（24000 tick），昼夜均可开始。活动期间主世界生存/冒险玩家获得带自定义太阳/月亮像素粒子的增益；白天在太阳右下方显示银月，夜晚在真实月亮位置显示银月并在其左上方显示金色太阳符号与光晕，整体随客户端太阳/月亮尺寸倍率缩放，且固定在世界方向上。
- **无侵入内容边界**：不添加新物品、方块、实体、进度或玩法 GUI；所有玩法基于原版机制，仅新增模组配置界面。
- **管理员命令与配置**：事件触发、跳过、配置热重载、天文自检与调试命令；Fabric 上可通过 ModMenu 打开配置界面并即时保存生效；支持数据包对普通月亮事件文本的覆盖。

## 环境要求

| 项目 | 要求 |
|---|---|
| Minecraft | **26.4**（Java Edition） |
| Java | **25** |
| Fabric | Fabric Loader ≥ 0.20.1、Fabric API（0.169.4+26.4 测试）、Architectury API 23.2.3+（23.x）；可选 ModMenu ≥ 22.0.0 用于配置界面 |
| NeoForge | NeoForge 26.4.x（26.4.0.32-beta 测试）、Architectury API 23.2.3+（23.x） |
| 安装侧 | **客户端与服务端都需要安装**（单人游戏同时包含两端）；天象渲染与事件默认作用于主世界 |

## 安装

1. 安装对应加载器的 Minecraft 26.4 环境及 Java 25。
2. 将 **与加载器匹配** 的模组文件与必需前置（Architectury API；Fabric 还需要 Fabric API）放入 `mods/`：
   - Fabric：`Heliolune-MC26.4-Fabric-0.1.2-Alpha.jar`
   - NeoForge：`Heliolune-MC26.4-NeoForge-0.1.2-Alpha.jar`
3. 启动游戏。首次运行会生成客户端/服务端配置文件。

> **Iris 光影提示**：启用光影包时，默认 `shader_mode=AUTO` 会回退到原版天空渲染。要测试 Heliolune 的日月与日食，请先关闭光影包，或尝试 `shader_mode=NATIVE`（实验性）。

## 常用命令

`/heliolune` 需要权限等级 2（管理员/调试）：

| 命令 | 作用 |
|---|---|
| `/heliolune status` | 当前日期、月相、太阳活动与活跃事件（不列出未来日食） |
| `/heliolune trigger <event> [force]` | 触发事件，如 `total_solar_eclipse`、`blood_moon`、`sun_moon_harmony`、`supermoon` |
| `/heliolune force solar_eclipse\|lunar_eclipse` | 直接强制触发日全食 / 月全食 |
| `/heliolune skip` | 跳过当前事件 |
| `/heliolune harmony [targets]` | 开启日月同辉增益（默认持续一个完整游戏日，即 1200 秒；默认目标自己，控制台执行默认所有在线玩家） |
| `/heliolune reload` | 热重载配置与数据包 |
| `/heliolune verify` | 运行天文模型自检（仅调试） |
| `/heliolune debug sky\|eclipse\|band` | 天空/食象/食带调试输出 |

日全食与血月全食期间，主世界玩家会在聊天栏收到一次可点击的安全传送消息（执行 `/heliolune_eclipse_tp`），可在服务端配置中用 `eclipse_warp_enabled` 关闭。

## 配置与兼容性说明

- 客户端配置：`config/heliolune-client.properties`；服务端配置：`heliolune-server.properties`（由服务端生成）。
- 服务端配置的 `enabled` 控制自动事件总开关（含日月同辉周期事件）；`duration_seconds` 仅用于 `/heliolune harmony` 手动发放的时长（默认 1200 秒，即一个完整游戏日，范围 1–1200），自动日月同辉事件固定持续一个游戏日。客户端 `sun_size_scale` / `moon_size_scale` 同时影响普通日月、日食与日月同辉视觉的大小及相对位置。
- **ModMenu（Fabric）**：在模组列表打开 Heliolune 的配置界面，可修改天空开关、日月尺寸、渲染质量、光影模式等；点击“完成”立即写入配置文件并生效，无需重启。`NATIVE` 光影模式为**实验性**，已在界面、配置注释与文档中标注。
- **加载器兼容**：当前版本严格面向 Minecraft 26.4；Fabric 声明 `minecraft ~26.4`、Fabric Loader ≥ 0.20.1，NeoForge 声明 `minecraft [26.4,26.5)`、`neoforge [26.4.0,26.5.0)`，Architectury 限定 23.x。同一 26.4 系列内的加载器补丁更新通常可用；加载器或 Minecraft 升级到新系列后不保证兼容，需要重新适配与测试。
- 日食事件**不发送**标题/动作栏通知，也不提供未来预报；月亮事件（含血月）默认使用标题栏提示。
- 独立日偏食与日环食目前不渲染遮挡效果；数据包仅支持覆盖普通月亮事件的名称/公告/文本，触发权重与效果参数覆盖尚未实现。
- 日月与月亮事件视觉默认只在主世界生效；仅在无光影包或 `shader_mode=NATIVE` 时替换原版天空。

## 构建

需要 **JDK 25**。仓库内置 Gradle Wrapper：

```bash
./gradlew build
```

发行 jar 输出到 `fabric/build/libs/` 与 `neoforge/build/libs/`（文件名包含 MC 版本、加载器与版本号）。本地开发运行可使用 `./gradlew :fabric:runClient` / `:neoforge:runClient`。

## 文档与许可

- 版本记录：[CHANGELOG.md](CHANGELOG.md) | [简体中文](CHANGELOG_ZH.md)
- 素材署名与许可：[CREDITS.md](CREDITS.md)
- 源码与问题反馈：[GitHub](https://github.com/19136644525lxy/Heliolune)

本项目以 **Apache License 2.0** 开源（见 [LICENSE](LICENSE)）。月面纹理来自 Solar System Scope（CC BY 4.0，已修改），详见 [CREDITS.md](CREDITS.md)。
