# P0 报告：骨架、构建与渲染入口验证

日期：2026-12-15

## 1. 结论

P0 已完成。项目现在是一个可编译、可打包、可启动的 Fabric + NeoForge 双加载器 Architectury 多加载器工程：

- Minecraft **26.4**，Java **25**，Gradle **9.9.3**
- Architectury Plugin **3.5.168**，Architectury Loom **1.17.495**（`loom-no-remap`）
- Architectury API **23.2.3**（Fabric + NeoForge）
- Fabric Loader **0.20.1**，Fabric API **0.169.4+26.4**
- NeoForge **26.4.0.32-beta**（仍为 beta）
- 包名 `github.yifei.heliolune`，mod id `heliolune`

已验证的事实：

1. `build` 成功，产出 Fabric 与 NeoForge 两个 jar。
2. Fabric 与 NeoForge 服务端都成功加载模组并进入 `Done`。
3. Fabric 与 NeoForge 客户端都能通过 quick-play 进入存档世界。
4. 26.4 天空渲染入口的两个 Mixin 注入点都在真实世界中触发：
   - `SkyRenderer.extractRenderState`
   - `SkyRenderer.render`
5. Fabric 26.4 下同时加载 Iris **1.12.4+mc26.4**、Sodium **0.9.4+mc26.4** 与 Complementary Unbound **r5.10.1** 成功，Iris 明确报告 `Using shaderpack: ComplementaryUnbound_r5.10.1.zip`，Heliolune 的天空钩子仍然触发。

本阶段只验证“入口可达”，**尚未实现任何视觉替换**；日食、日冕、移动全食带和光影桥接属于 P2/P3/P7。

## 2. 镜像与网络记录

### 2.1 NeoForge Maven

用户提供的官方提示（截图文字）：

```text
NeoForge Maven is temporarily offline. Run the installer with this command:
java -jar neoforge-21.6.19-beta-installer.jar --mirror https://maven.creeperhost.net
```

2026-12-15 实测：

| URL | 结果 |
|---|---|
| `https://maven.creeperhost.net/` | 200 |
| `https://maven.creeperhost.net/net/neoforged/neoforge/maven-metadata.xml` | 200 |
| `https://maven.creeperhost.net/releases/net/neoforged/neoforge/maven-metadata.xml` | 404 |
| 镜像中的 `26.4` 最新版本 | `26.4.0.32-beta` |

Gradle 侧必须使用根 URL `https://maven.creeperhost.net`，不能拼 `/releases`。`neoforge/build.gradle` 的仓库已按此配置。该镜像是临时措施，P1 开始前与每次升级时都应重新确认可达性。

### 2.2 Gradle 发行包

- `services.gradle.org` 的 9.9.3 下载超时（重定向到 GitHub 后不可达）。
- 腾讯镜像返回 989 字节 WAF HTML，被 Gradle 判为非法 zip（`zip END header not found`）。
- 华为云镜像 `https://repo.huaweicloud.com/gradle/gradle-9.9.3-bin.zip` 可用；SHA-256 与官方一致：
  `4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b`
- `gradle/wrapper/gradle-wrapper.properties` 已指向该镜像，并设置 `networkTimeout=180000`、`retries=3`，带 SHA-256 校验。

## 3. LWJGL / Architectury Transformer 兼容处理

**问题**：`org.lwjgl:lwjgl:3.4.3` 与 `3.4.3-mojang` 的 jar 内含 `META-INF/versions/27/...` 多版本类（class major 71，Java 27）。Architectury Transformer 5.2.91 内置的 ASM 9.10.1 无法解析这些类，导致：

- `:common:transformProductionNeoForge` 失败：`Unsupported class file major version 71`；
- Fabric 开发运行时 `TransformerRuntime.doInstrumentationStuff` 同样失败。

**处理**（当前工作副本内）：

- `gradle/local-m2/org/lwjgl/lwjgl/` 下提供去掉 `META-INF/versions/27` 的替换模块：
  - `3.4.3-helio1`（含 POM、windows / windows-arm64 natives）
  - `3.4.3-mojang-helio1`（含 POM、windows / windows-arm64 natives）
- 根 `build.gradle` 的 `resolutionStrategy` 把 `3.4.3` / `3.4.3-mojang` 映射到上述版本；
- `common/build.gradle` 把 `org.lwjgl:lwjgl` 从 `architecturyTransformerClasspath` 排除。

这是**临时变通**，不是上游修复。P1 每次改动构建环境后需重新验证；等 Architectury Transformer 的 ASM 升级、或 LWJGL 删除 Java 27 多版本条目后，应移除本地替换并恢复上游版本。

## 4. 构建与运行结果

所有 Gradle 操作都通过 `mc_gradle` 执行。

| 任务 | 结果 | 证据/备注 |
|---|---|---|
| `build` | 成功（4s，15 tasks） | 产出 `fabric/build/libs/heliolune-fabric-0.1.0-SNAPSHOT.jar`、`neoforge/build/libs/heliolune-neoforge-0.1.0-SNAPSHOT.jar` |
| `:fabric:runServer` | 成功加载 | 26.4 + Fabric Loader 0.20.1；`Heliolune mixin active (MinecraftServer.tickServer)`；`Done (2.295s)!` |
| `:neoforge:runServer` | 成功加载 | FancyModLoader 13.0.0 / NeoForge 26.4.0.32-beta；`Done (2.184s)!` |
| `:fabric:runClient` quick-play | 成功进入存档 | 世界内出现 `Heliolune sky hook active` 两条日志 |
| `:neoforge:runClient` quick-play | 成功进入存档 | 世界内出现 `Heliolune sky hook active` 两条日志 |
| Fabric 客户端 + Iris/Sodium + Complementary Unbound | 光影加载成功且无模组错误 | `Using shaderpack: ComplementaryUnbound_r5.10.1.zip`；Iris profile HIGH；Vulkan + RTX 4060；钩子日志存在 |

说明：`runClient` / `runServer` 不会自动退出，验证由 `mc_gradle` 超时终止；日志中的离线开发账号 401、Realms JWT 失败、以及强制关闭后的看门狗 `NoClassDefFoundError` 都不是模组崩溃。测试用世界、Iris/Sodium/Complementary 与 `run/` 目录均在 `.gitignore` 覆盖的测试目录内，不属于发布内容。

## 5. 26.4 天空渲染管线发现

反编译对象（Vineflower 1.12.0）：

- `net.minecraft.client.renderer.SkyRenderer`（746 行）
- `net.minecraft.client.renderer.state.level.SkyRenderState`
- `net.minecraft.client.renderer.LevelRenderer` 字节码调用点

26.4 已切换到**渲染状态 + `RenderPass`** 管线：

```java
public void extractRenderState(ClientLevel level, float partialTicks, Camera camera, SkyRenderState state)
public void prepare(SkyRenderState state)
public void render(SkyRenderState state, RenderPass renderPass, Vector4f fogColor)
```

关键事实：

- `extractRenderState` 从 `Camera.attributeProbe()` 读取太阳角、月亮角、星角、月相、天空色、天空遮挡等属性，写入 `SkyRenderState`。
- `SkyRenderState` 包含 `sunAngle`、`moonAngle`、`starAngle`、`moonPhase`、`skyColor`、`rainBrightness`、`starBrightness`、`sunriseAndSunsetColor`、`hasSkyOccluder`、`skybox` 等字段。
- `render` 内部按 `renderSkyDisc` → `renderSunriseAndSunset` → `renderSunMoonAndStars` → 可能的 `renderSkyOccluder` 执行。
- `renderSun` 使用 `applyCelestialBodyTransform(poseStack, 100.0F, 30.0F)`；`renderMoon` 使用 `applyCelestialBodyTransform(poseStack, 100.0F, 20.0F)`，月相通过 `moonPhase.index() * 4` 选择图集里的相位。
- 太阳/月亮绘制使用 `RenderPipelines.sky(new SkyParameters(SkyRenderer.SkyElement.CELESTIAL))`、`celestialsAtlas` 与 `RenderPass` 动态 uniform；太阳 sprite 为 `Identifier.withDefaultNamespace("sun")`。
- `LevelRenderer` 调用 `SkyRenderer.prepare` 与 `SkyRenderer.render`；没有发现它直接调用 `extractRenderState`，后续 P1/P2 需要继续确认状态提取的调用方（可能在 `LevelRenderer` 的其他渲染状态提取路径）。

因此 P0 的挂接点是：

```java
@Mixin(SkyRenderer.class)
// extractRenderState(...) at RETURN -> HelioluneSkyHooks.onSkyStateExtracted(state)
// render(...) at HEAD           -> HelioluneSkyHooks.onSkyRender(state)
```

`HelioluneSkyHooks` 目前只做一次性日志；P1/P2 会把“状态提供”和“替换渲染”接到这里。**不要**沿用旧版本的 `renderSky` / 旧 `SkyRenderer` 假设。

## 6. Iris spike 结论与边界

- Iris 1.12.4 + Sodium 0.9.4 能在 Fabric 26.4 下与 Heliolune 共存，完整 pipeline 建立成功。
- Complementary Unbound r5.10.1 被 Iris 识别并启用（`shaderPack` 已写入 `fabric/run/config/iris.properties`，测试环境专用）。
- Heliolune 的两个天空钩子在该组合下仍然触发，没有 Mixin 注入失败。
- 目前 Heliolune 不绘制任何东西，所以这只证明**加载层/入口层兼容**，不等于视觉层兼容。P2/P3 必须面对“光影包接管天空”时如何降级或桥接；P7 仍按计划做 T1/T2 逐包矩阵验证。

## 7. P0 退出检查

- [x] Architectury 多加载器 `common` / `fabric` / `neoforge` 骨架
- [x] Fabric + NeoForge 双端 build
- [x] Fabric + NeoForge 服务端 runServer 验证
- [x] Fabric + NeoForge 客户端 runClient 进入世界验证
- [x] Minecraft.tick / MinecraftServer.tickServer 空 Mixin 验证
- [x] 26.4 渲染入口（extractRenderState / render）空钩子验证
- [x] Iris + Sodium + Complementary Unbound 加载 spike
- [x] NeoForge 镜像与 Gradle 镜像记录
- [x] LWJGL / Transformer 变通记录
- [x] 本报告

## 8. 已知限制与 P1 入口

1. LWJGL 修补是本地 Maven 二进制，属于技术债；需要跟踪 Architectury Transformer / LWJGL 更新。
2. NeoForge 26.4 是 beta，升级 `neoforge_version` 前必须重新跑 P0 全部烟测。
3. 26.4 源码 jar 为空；本阶段通过反编译与字节码确认签名，后续写渲染代码前继续以反编译/运行时验证为准。
4. 自动退出测试服务端/客户端尚未实现，当前依赖 `mc_gradle` 超时结束进程。
5. 未做 git init（遵守工作区规则，等用户创建 GitHub 仓库并给出地址）。
6. P1 从纯 Java 天文核心开始：虚构历法（3000-01-01 历元）、月相、日月位置、Local 全食带几何、单元测试与 `/heliolune verify`。在 P1 开始前，应先把 `PLAN.md` §6 的数学常量（初始相位、食季、世界坐标映射）写成可测试的规格。
