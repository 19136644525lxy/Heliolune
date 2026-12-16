# Heliolune P2 验证报告（基础天空渲染）

> 注（v0.17，2026-12-16）：本报告为 P2 阶段历史记录。日全食渲染自 v0.17 起改为食日正午全局窗口并沿用原版视觉日月方向，不再使用 Local 观测点食分；渲染层仍无提示 UI/音效，服务端全食聊天安全传送点消息见 P6-REPORT。详见 P5-REPORT §10 与 PLAN §5.3。

日期：2026-12-15
状态：**P2 已实现并通过双端客户端验证**；遗留缺口见 §7（光影包自绘月亮覆盖、资源包覆盖未做实机替换测试、月相为 8 帧离散）。

## 1. 交付物

- `common/src/main/java/github/yifei/heliolune/client/`：
  - `HelioluneClientConfig`：读取 `config/heliolune-client.properties`，首次启动写出默认文件。
  - `HelioluneSkyState`：每个客户端 tick 从 `ClientLevel.getOverworldClockTime()`、相机世界坐标与 `OrbitalModel` 推算 day、月相、日月角半径；按日缓存下次日食，在食窗口内计算本地 `LocalCircumstances.obscuration()`，以 `sin(π·(day−c1)/(c4−c1))` 加权得到当前食分遮蔽。
  - `HelioluneSkyRenderer`：复用原版 26.4 `RenderPipelines.sky(SkyParameters(CELESTIAL))`（POSITION_TEX、QUADS、OVERLAY）与 `RenderPass`，使用自备太阳/月亮纹理与 8 相条；角半径 `scale = tan(radians(angularRadius))·100/0.98 · sizeScale`；异常自动 `disable()` 回退原版。
  - `HelioluneIrisCompat`：反射接触 Iris `Iris.getPipelineManager()` → `PipelineManager.getPipelineNullable()`，仅做管线阶段桥接提示；未修改 Iris。
  - `HelioluneSkyHooks`：Mixin 侧入口；客户端 tick 时预加载纹理与配置。
- Mixin：`SkyRendererMixin`（extract 后的天空状态叠加 + `renderSunMoonAndStars` 头部替换日月绘制，保留原版星星/天空盘/暮光）、`SkyRendererAccessor`（调用原版 `renderStars`）、`MinecraftMixin`（客户端 tick 调 `onClientTick`）。
- 纹理（`common/src/main/resources/assets/heliolune/textures/environment/`）：
  - `sun.png`（512×512，自绘临边昏暗太阳盘）、`sun.png.mcmeta`。
  - `moon_phases.png`（4096×512，8 帧横条，帧序 0 新月…4 满月…7 残月；帧 0 全透明；含微弱地照）、`moon_phases.png.mcmeta`（`blur:true, clamp:true` → 线性过滤）。
  - 月面基于 Solar System Scope `2k_moon.jpg`（CC BY 4.0，见 `CREDITS.md`）。
- 玩家可见文案：P2 未新增任何玩家可见字符串（命令/报告沿用 P1 的 `en_us`/`zh_cn` 本地化）。
- 未新增物品、方块、实体、进度或自定义 GUI；全食提示逻辑未改动。

## 2. 实现方式（26.4 渲染管线）

- 26.4 的 `SkyRenderer.renderSunMoonAndStars(RenderPass, PoseStack, float sunAngle, float moonAngle, float starAngle, MoonPhase, float rainBrightness, float starBrightness)` 内部 `rotateDegrees(Axis.YP,-90)` 后分别 `rotate(Axis.XP, sunAngle)` → `renderSun(...)`、`rotate(Axis.XP, moonAngle)` → `renderMoon(...)`，最后 `renderStars(...)`。
- Heliolune 在该方法 HEAD 注入（cancellable）：仍采用原版天空旋转与太阳/月亮方向（真实天文方位属 P3），只替换日月绘制。太阳与月亮各自建立 `GpuBuffer`（8 帧 × 4 顶点、POSITION_TEX），基础顶点 = `phase.index()*4`；UV 与原版一致做水平翻转（左顶点取右边界）；使用原版 CELESTIAL 管线与 `DynamicTransforms` 的 `ColorModulator` 乘雨/亮度。
- 尺寸单位：`applyCelestialBodyTransform(poseStack,100,scale)`，原版太阳 30 / 月亮 20；P2 `HIGH` 档以真实角半径乘 `size_scale` 后换算为同一四边面尺度，默认 **太阳 20×、月亮 40×**（因真实 0.53° 在常规 FOV 下过小，按用户“要看得清”的要求放大；真实比例可设为 1.0）。
- 食分：`HelioluneSkyState` 修改 `SkyRenderState.skyColor`、`sunriseAndSunsetColor`（乘 `dim = 1 − 0.88·obsc`）与 `starBrightness`（取 `max(原值, obsc²·1.1·rainBrightness)`），天空变暗与星点显现。

## 3. 客户端配置（`config/heliolune-client.properties`）

| 键 | 默认 | 说明 |
|---|---|---|
| `enabled` | `true` | 自定义天空总开关 |
| `force_vanilla` | `false` | 强制原版日月 |
| `realistic_sizes` | `true` | `HIGH` 档使用真实角半径 × `size_scale`；`false` 时用原版 30/20 |
| `sun_size_scale` | `40.0`（v0.15 起；P2 时期为 20.0） | 太阳真实角直径倍率（0.25–256） |
| `moon_size_scale` | `80.0`（v0.15 起；P2 时期为 40.0） | 月亮真实角直径倍率（0.25–256） |
| `darken_sky_during_eclipse` | `true` | 日食期间压暗天空与增亮星点 |
| `quality` | `HIGH` | `LOW`=原版回退；`MEDIUM`=自定义纹理原版尺寸；`HIGH`=P2 完整效果 |

## 4. 验证结果

### 4.1 构建与单元测试

- `build --offline`：**BUILD SUCCESSFUL in 8s**（17 tasks），Fabric/NeoForge 两个 0.1.0-SNAPSHOT jar 均产出并包含 P2 纹理。
- `:common:test --offline`：**14 项测试全部通过**（11 天文 + 3 命令），P2 未改动天文核心与本地化测试。

### 4.2 实际客户端

| 场景 | 结果 | 证据 |
|---|---|---|
| Fabric 无光影、满月 | 日志 `day=15.1401 phase=FULL_MOON`、`Heliolune sky textures loaded`、`Heliolune custom sky renderer active (quality=HIGH)`；截图为星空中的 40× 写实满月，准星在月亮下方且不被遮挡；无崩溃 | 人工目视截图验证 |
| Fabric 日食日（3002-09-01，day≈974.3944，NEW_MOON） | 天空明显变暗且出现星点（白天），玩家位于全食带内；无崩溃 | 人工目视截图验证 |
| Fabric + Iris + Complementary Unbound | Iris 加载、自定义天空渲染器正常初始化；无崩溃。光影包仍自绘日月并覆盖 Heliolune 日月（见 §7） | 人工目视截图验证 |
| NeoForge 无光影、满月 | 日志 `day=15.00015 phase=FULL_MOON`、`Heliolune custom sky renderer active (quality=HIGH)`；截图为夜空中的写实满月（在云层之后，深度正确）；无崩溃 | 人工目视截图验证 |

> 验证时的截图位于 `.tmp/`，已在收尾清理时删除。

### 4.3 过程中修复的问题

1. **渲染期间首次上传纹理导致 RenderPass 状态异常**：`drawBody` 在打开 RenderPass 后调用 `TextureManager.getTexture` 触发上传，抛 `IllegalStateException: Close the existing render pass before performing additional commands`，继而调试组未关闭导致 `Render pass had debug groups left open!`。修复：客户端 tick 阶段 `preloadTextures()` 预加载两张贴图；`canReplace()` 增加 `texturesPreloaded` 门禁；`drawBody` 先取 `TextureHandle`，`pushDebugGroup` 用 `try/finally` 关闭。
2. **月亮纹理左右翻转**：对齐原版 quad 水平翻转（左顶点用 u1）。
3. **线性过滤**：新增 `.mcmeta`（`blur:true, clamp:true`）避免 8 帧与月面放大后的像素感。
4. **`realistic_sizes=false` 未生效**：`renderSun/renderMoon` 的 HIGH 判定补上 `config.realisticSizes()`。
5. **NeoForge 26.4 因 `@OnlyIn` 警告阻止进入世界**：common 客户端类上的 Fabric `@Environment(EnvType.CLIENT)` 被 Architectury Transformer 转成 `@OnlyIn(Dist.CLIENT)`，NeoForge 启动弹出警告界面。修复：移除这 5 个客户端类上的 `@Environment(EnvType.CLIENT)` 注解；确认转换产物无 `OnlyIn` 后 NeoForge 正常进入世界。
6. **`HUD` 光影回退方案已否决并删除**：曾尝试光影开启时用 HUD 层画月亮，但会遮挡准星且像贴在镜头上，不符合天空渲染语义；用户否决后删除 `HelioluneHudRenderer`/`HudMixin` 并还原 `canReplace()`。

## 5. 与 P2 验收对照

| 验收项 | 状态 | 说明 |
|---|---|---|
| 写实日月 | ✅ | 自绘太阳 + CC BY 月面；纹理受 `HelioluneSkyRenderer` 控制 |
| 8 相 | ✅（离散） | 8 帧烘焙，按 `LunarPhase.index()` 选择；帧间不插值，连续相位为后续优化 |
| 真实明暗界线 | ⚠️ 预烘焙 | 贴图生成时按太阳方向烘焙明暗界线与地照（每帧 45° 步进），非逐像素实时计算 |
| 食分光照 / 星空变暗 | ✅（食分驱动天空压暗与星点） | 本地食分来自 P1 的 `EclipseCalculator.localCircumstances`；日全食太阳吞食本体归 P3 |
| 星点 / 夜空变暗 | ⚠️ 部分 | 沿用原版星场，日食时提高 `starBrightness`；未自绘银河/星座 |
| 原版客户端可见 | ✅ | Fabric、NeoForge 客户端均已进世界截图验证 |
| 可配置质量档 | ✅ | `quality=LOW/MEDIUM/HIGH`、`force_vanilla`、尺寸倍率等 |
| Sodium 不冲突 | ✅（加载层） | 测试环境同时加载 Sodium 0.9.4+mc26.4 与 Iris 1.12.4+mc26.4，无冲突或崩溃；未单独跑无 Iris 的 Sodium-only 组合 |
| 资源包覆盖 | ⚠️ 未做实机替换 | 纹理按 `assets/heliolune/textures/environment/` 路径经 `TextureManager` 加载，资源包替换同名文件即可覆盖；P2 的调色测试包因 `pack_format` 过期被游戏拒绝，未完成验证 |

## 6. 版本与依赖（沿用 P0/P1）

MC 26.4 / Java 25 / Gradle 9.9.3 / Architectury Plugin 3.5.168 / Loom 1.17.495 / Architectury API 23.2.3 / Fabric Loader 0.20.1 / Fabric API 0.169.4+26.4 / NeoForge 26.4.0.32-beta。LWJGL 多版本条目改写与 NeoForge 镜像仍沿用 P0 的临时方案。

## 7. 已知限制与后续项

- **光影包（Iris/Oculus）**：开启 Complementary Unbound 时，光影包在 `gbuffers_skytextured` / `gbuffers_skybasic` 阶段用自身纹理重绘日月，Heliolune 的贴图/尺寸/月相不可见（仅管线阶段与状态桥接已准备）。完整桥接、降级策略归 **P7**；P2 结论仅保证“加载不崩溃”。
- **资源包覆盖**：机制已就绪但未完成实机覆盖测试（需先确认 26.4 的 `pack_format`）。
- **月相连续性**：8 帧离散；后续可改为单帧月面 + 着色器实时明暗界线或 16/32 帧。
- **真实日月方位**：P2 仍沿用原版天空旋转角（太阳/月亮方向），真实黄道/地平坐标与月相位置由 **P3** 接管；`HelioluneSkyState` 已提供 day/角半径/月相/食分。
- **太阳吞食视觉、日冕、色球、贝利珠、钻石环**：P3。
- **技术债**：LWJGL 3.4.3 本地去掉 `META-INF/versions/27` 的本地 m2（见 P0 报告）；common 客户端类已不使用 `@Environment` 注解，若后续拆分 client 源集需重新评估。
- 项目未 `git init`（遵守工作区规则）。
