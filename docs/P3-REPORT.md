# Heliolune P3 验证报告（日食/月食与写实日月着色器）

> 注（v0.17，2026-12-16；v0.18、v0.19 更新）：本报告记录 P3 阶段实现。按用户要求，日全食自 v0.17 起改为食日正午（`floor(greatestDay)+0.5`）±0.01 天全局窗口；v0.18 起窗口内为动态遮挡（偏食月牙→中间 45% 全食平台黑日面+日冕→复圆），以 `SolarEclipseVisual` 圆盘偏移/覆盖率驱动天空压暗与星点，渲染沿用原版视觉日月方向，不再按玩家坐标/真实站心方向判定全食、不再有 Local 观测带；独立的日偏食/日环食事件仍不渲染遮挡。月全食阴影自 v0.18 起改用地心统一几何。Local 几何仅保留为天文模型/调试接口。渲染层仍无提示 UI/音效；v0.16 服务端全食聊天安全传送消息见 P6-REPORT。v0.19 起日全食视觉窗口为 ±0.03 天（72 秒），全食平台 15%（约 10.8 秒），月盘由独立月亮 pass 用真实 `moon.png` 绘制并沿 20° 路径（右下进/左上出）移动，星星先于日月绘制，日冕重写为盔状冕流/极区羽流/暗冕洞/红粉色球层；`SolarEclipseTimeline` 防止客户端时钟回跳重播。v0.22 起月全食（血月）锚定最近午夜全局窗口并强制满月相位/影几何显示红色血月；详见 P5-REPORT §10/§11/§12/§15 与 PLAN §5.3。

日期：2026-12-15
状态：**P3 已完成并通过双端客户端验证**；日食范围按用户要求收窄为**仅渲染日全食**（偏食/环食不画月面暗盘、不压暗天空）。遗留项见 §6（光影包下暂停自定义天空并回退原版/光影日月、光影包内日食桥接归 P7）。

## 1. 交付物

- 天文扩展（`common/src/main/java/github/yifei/heliolune/astronomy/OrbitalModel.java`）：
  - `toLocalSkyDirection(Vec3 inertialDirection, double day, double latitudeDeg, double longitudeDeg)`：按地面观测者构造东/上/北本地天球基（`east = pole × up`、`north = up × east`，返回 `(east, up, -north)`，即 +X 东、+Y 上、-Z 北）。
  - `sunSkyDirection(day, lat, lon)`、`moonSkyDirection(day, lat, lon)`：用站心向量（天体惯性向量减观测者向量）计算真实本地天空方向。
- 天空状态（`client/HelioluneSkyState.java`）：重写为逐帧计算 `Snapshot`（25 字段）：
  - `day = (clockTicks + partialTicks + 6000) / 24000`，观测者由 `WorldProjection.DEFAULT.observerAt(camera x, z)` 给出。
  - **视觉位置**：日月天空方向由 `SkyRenderState.sunAngle/moonAngle`（原版升落角度，弧度）换算 `(-sin a, cos a, 0)`，保持原版东升西落、正午太阳在天顶、月亮与太阳对置的节奏；不再用真实经纬度决定可见位置。真实站心方向（`OrbitalModel.sunSkyDirection/moonSkyDirection`）仍用于食象几何、角半径与月面方向。
  - 日月角半径、月相 `phase` / `phaseFraction` / `illumination` 仍来自真实天文模型。
  - 日食几何：以太阳角半径为单位的月面偏移 `solarMoonX/Y`、半径比 `solarMoonRadiusRatio`（按真实站心方向计算）。仅当视觉太阳在地平线上、半径比 ≥ 1 且间距 ≤ 半径比 − 1 时判定为日全食（`eclipseObscuration = 1.0`），其余情况（偏食、环食、新月）为 `0.0`；偏食/环食不产生压暗与遮挡。
  - 月食几何：满月窗口内按日缓存 `LunarEclipseCalculator.nextLunarEclipse(day - 0.35)`；计算月面阴影中心 `lunarShadowX/Y`、本影/半影半径（以月亮角半径为单位的 `umbraRadiusEr / MOON_RADIUS_ER`）与 `lunarShadowActive`。
  - 天平动：`librationLongitudeDeg = -deg(2e·sin M)`、`librationLatitudeDeg = -i·sin F`。
  - 天空压暗：`dim = 1 - 0.88·coverage³` 乘到 `SkyRenderState.skyColor` 与 `sunriseAndSunsetColor`；星点 `smoothstep(0.90, 0.995, coverage)·1.05·rainBrightness`。
- 着色器（`common/src/main/resources/assets/heliolune/shaders/core/celestial.vsh` / `celestial.fsh`）：
  - 自定义 26.4 `RenderPipeline`：`Identifier "heliolune:pipeline/celestial"`，着色器 `heliolune:core/celestial`，绑定组 `PROJECTION + DYNAMIC_TRANSFORMS + SAMPLER0`，`POSITION_TEX`、`QUADS`、`withCull(false)`、混合 `TRANSLUCENT_PREMULTIPLIED_ALPHA`；参数经 `DynamicTransforms.TextureMat` 四列传入（太阳/月亮类型、相位、雨亮、日食月面偏移/半径比、月食阴影/半径/天平动/遮蔽率）。
  - 太阳 pass：`sun.png` 临边昏暗日面；**平时只画干净日面**。仅当日全食（`coverage` ≥ 0.985 且月面半径比足够）时，按 `solarMoonX/Y` 与 `moonRadiusRatio` 画月面暗盘并叠加程序化日冕（多频射线、冕流、指数衰减、内缘增亮、边缘渐隐避免方形边界）；旧的偏食月牙、贝利珠/钻石环弧线已移除，不再出现“太阳多出一条弧线”。
  - 月亮 pass：`moon.png` 等距圆柱月面反照率按球面法线映射；连续相位照明 `dot(normal, lightDir)` 生成实时明暗界线（不再使用 8 帧烘焙）；天平动旋转；暗面地球反照；月食半影变暗 + 本影铜红；雨衰。`opaque = max(lit, lunarActive)`，暗面/新月完全透明（新月不遮挡太阳与白天天空，夜间暗面透出星空）。
- 渲染管线（`client/HelioluneSkyRenderer.java`）：
  - 复用 `GLOBALS_SNIPPET` 构建自定义管线；用真实日月方向（east/up/-north）构造相机 billboard，`billboardModelView` 修正 JOML 列主序：`m00/m01/m02 = right*scale`、`m20/m21/m22 = up*scale`、`m30/m31/m32 = direction*100`；太阳/月亮相互独立 pass，全食时跳过月亮 pass 以免遮挡日冕；偏食几何不画月亮 pass，避免白昼月牙叠在日面上。
  - 尺寸：HIGH 且 `realistic_sizes=true` 时 `tan(radians(angularRadius))·100·sizeScale·SUN_EXTENT`（太阳，`SUN_EXTENT=2.2`）/ `·sizeScale`（月亮）；默认 `sun_size_scale=40`、`moon_size_scale=80`（v0.15 起；P3 时期为 20/40），范围 0.25–256。低于地平线 -1° 不绘制。
  - 纹理在客户端 tick 预加载（`preloadTextures`），避免 RenderPass 内上传纹理崩溃；异常自动 `disable()` 永久回退原版。
  - `HelioluneIrisCompat.isShaderPackActive()` 反射检测 `Iris.isPackInUseQuick()`；检测到光影包启用时 `canReplace()` 返回 false 并一次性日志 `Heliolune custom sky paused: an Iris shader pack is active ...`，让原版/Iris 光影接管日月与星点，避免 Iris 跳过自定义管线后天空日月全部消失。硬件/包未启用时仍使用 Heliolune 自定义天空。
  - 保留 `force_vanilla` / `quality=LOW` 回退。
- Mixin：
  - `SkyRendererMixin`：`extractRenderState` RETURN 调用 `HelioluneSkyHooks.onSkyStateExtracted`；`renderSunMoonAndStars` HEAD 替换日月绘制并调用原版星星。
  - `SkyRendererAccessor`：调用原版 `renderStars`。
  - `MinecraftMixin`：客户端 tick 调用 `HelioluneSkyHooks.onClientTick()`（配置与纹理预加载）。
  - `LevelExtractorMixin`（新增，登记在 `heliolune.mixins.json` client 列表）：在 `LevelExtractor.extract` TAIL 压暗 `levelRenderState.cameraRenderState.fogData.color` 与 `levelRenderState.cloudColor`，使全食时地平线雾和云层同步变暗（仅主世界且有食分时）。
- 世界空间全食带阴影：曾实现贴地移动的本影带（`HelioluneShadowBand` + `LevelRendererMixin` + `shadow_band` 着色器），因地面网格叠加观感不自然，已按用户要求整体移除（代码、mixin、着色器均已删除）；全食表现保留天空/雾/云压暗、星点显现与日冕。
- 纹理（`common/src/main/resources/assets/heliolune/textures/environment/`）：
  - `moon.png`（2048×1024，Solar System Scope `2k_moon.jpg`，CC BY 4.0，见 `CREDITS.md`）、`moon.png.mcmeta`（`blur:true, clamp:false`）。
  - `sun.png`（512×512，自绘）、`sun.png.mcmeta`。
  - P2 的 `moon_phases.png` 已弃用并删除（着色器实时月相取代 8 帧烘焙）。
- 未新增物品、方块、实体、进度或自定义 GUI；未新增任何全食聊天/动作栏/Boss 栏/标题/音效提示（渲染层全食零提示保持；v0.16 服务端全食聊天安全传送坐标消息见 P5-REPORT §9）。 v0.17 起日全食改为全局正午窗口（任意位置一致），渲染层仍无提示 UI/音效。

## 2. 关键修复过程（2026-12-15）

1. **相机视图矩阵问题**：早期自绘日月不可见。矩阵调试日志显示天空 pass 中 `RenderSystem.getModelViewMatrixCopy()` 为单位矩阵，且 JOML 4×4 列主序写入错位（基向量写到了错误的行列）。修复为显式填充 `m00/m01/m02`、`m20/m21/m22`、`m30/m31/m32`，日月按真实方向稳定出现在视野内。
2. **自定义管线/混合**：自定义管线加入 `RenderPipelines.GLOBALS_SNIPPET`；混合最终采用 `BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA`（`ONE, ONE_MINUS_SRC_ALPHA`），因为 `OVERLAY`（`SRC_ALPHA, ONE`）在完全遮挡（alpha=0）时会把日冕加色结果乘没。
3. **新月遮挡太阳**：月亮 pass 原来对新月暗面也输出 `alpha=disc`，正午出现巨大黑盘盖住太阳；改为 `opaque = max(lit, lunarActive)` 后暗面完全透明。
4. **地照方形/淡圆环**：暗面地照以 `alpha=0` 加色仍会在 premultiplied 混合下叠加可见圆盘；改为 `premultiplied = color * disc * opaque` 后消失。
5. **日冕方形边缘**：日食画面出现方形贴图边界；加入 `edgeFade = 1 - smoothstep(SUN_EXTENT*0.55, SUN_EXTENT*0.96, mr)` 并调整射线/冕流衰减后边界消失，日冕更自然。
6. **全食天空仍亮**：清屏色/星点压暗之外，云和地平线雾未被压暗；新增 `LevelExtractorMixin` 压暗 `fogData.color` 与 `cloudColor`，全食时天空、星点、云、远景整体变暗。
7. **太阳弧线/偏食渲染（P3 历史）**：原先偏食时着色器把月面暗盘和残余日牙画进太阳 pass，视觉上像“太阳多出一条弧线”，且白昼月亮 pass 也会叠出月牙。按用户要求收窄：只保留日全食事件（`eclipseObscuration = 1.0`），独立的偏食/环食事件不再画暗盘、月牙、贝利珠弧线，也不压暗天空；平时太阳只是一枚干净圆盘。v0.18 起日全食窗口内本身含偏食月牙→全食→复圆动态阶段（`SolarEclipseVisual`）；v0.19 起太阳 pass 不再绘制任何假月盘/月牙，遮挡统一由月亮 pass 的真实月面完成（仅在日全食视觉窗口内），太阳 pass 只负责太阳盘与全食日冕，星星改在太阳/月亮之前绘制。
8. **光影包启用时日月消失**：早期 `SkyRendererMixin` 取消原版日月绘制后，Iris 又因无自定义管线映射而跳过 Heliolune draw，导致天空无日月；现在检测到光影包启用时直接暂停自定义天空，回退到光影/原版日月，切换光影后可即时恢复（开发验证中用户 K 键切换正常）。
9. **按原版升落逻辑简化（用户 2026-12-15 要求）**：真实经纬度方位导致“某些夜晚月亮在地平线下/白天看不到月亮”和位置漂移，用户要求改用原版升落逻辑。`HelioluneSkyState` 的视觉 `sunDirection/moonDirection` 改由 `SkyRenderState.sunAngle/moonAngle` 计算（`directionFromVanillaAngle`），月亮每天与太阳对置、夜晚始终在天上；真实天文方向仅用于食象、角半径、月相与天平动。日全食仍按真实食相时刻叠加在当时的太阳视觉位置上。 v0.17 起日全食判定/渲染进一步改为全局正午窗口，不再使用真实站心方向判定全食。

## 3. 客户端配置（`config/heliolune-client.properties`，不变）

| 键 | 默认 | 说明 |
|---|---|---|
| `enabled` | `true` | 自定义天空总开关 |
| `force_vanilla` | `false` | 强制原版日月 |
| `realistic_sizes` | `true` | HIGH 档使用真实角半径倍率；false 回退原版 30/20 比例 |
| `sun_size_scale` | `40.0`（v0.15 起；P3 时期为 20.0） | 太阳真实角半径倍率（0.25–256） |
| `moon_size_scale` | `80.0`（v0.15 起；P3 时期为 40.0） | 月亮真实角半径倍率（0.25–256） |
| `darken_sky_during_eclipse` | `true` | 日食期间压暗天空/雾/云并增亮星点 |
| `quality` | `HIGH` | `LOW`=原版回退；`MEDIUM`=自定义纹理原版尺寸；`HIGH`=完整着色器效果（太阳/月亮真实尺寸） |

> 配置加载时旧键 `size_scale` 仍作为 `moon_size_scale` 的回退。

## 4. 验证结果

### 4.1 构建与单元测试

- `:common:test --offline`：**BUILD SUCCESSFUL in 5s**；15 项测试全部通过（12 天文 + 3 命令）。
- `build --offline`：**BUILD SUCCESSFUL in 4s**（17 tasks），Fabric / NeoForge 两个 `heliolune-0.1.0-SNAPSHOT` jar 均产出。
- 新增测试 `skyDirectionsAreNormalizedAndFollowDayCycle`：验证 `sunSkyDirection`/`moonSkyDirection` 单位向量、正午太阳在地平线上（day 0.5, lat 45, lon 0）、午夜在地平线下、满月样本（day 15.14）高度角 > 0.6。

### 4.2 Fabric 客户端（无光影，逐帧多批截图）

测试环境：Iris 1.12.4+mc26.4、Sodium 0.9.4+mc26.4 同时加载，验证期间临时将 `fabric/run/config/iris.properties` 的 `enableShaders` 设为 `false`（验证后已恢复 `true` 与 `ComplementaryUnbound_r5.10.1.zip`）。测试存档 `P3Test`，离线用户 `HelioTester`。

| 场景 | 设置 | 结果 |
|---|---|---|
| 满月 | day 15.14–15.18，45°N/0°E，朝月（yaw≈69, pitch≈-62） | 日志 `phase=FULL_MOON`、`Heliolune celestial shader active (quality=HIGH, sunScale=20.0, moonScale=40.0)`；截图为 40× 写实满月，周期表、月海可辨，背景星空与地形遮挡正常，无崩溃 |
| 上弦月（实时明暗界线） | day≈7.8，正对月亮 | 截图为右半亮、左半透明可见星空的写实半月，明暗界线平滑，无 8 帧跳变；无崩溃 |
| 正午太阳（新月暗面透明修复） | day≈0.500，仰角 22°，面向太阳 | 截图太阳为干净白色日盘，无黑月遮挡、无暗面淡圆环；无崩溃 |
| 日全食（3002-09-01，day≈974.3937–974.3945，全食带中心线附近，世界 (-16190.5, 260, 17194.5)） | 太阳/月亮仰角 ≈35.84°，月面偏移与半径比由真实模型算出 | 日志 `phase=NEW_MOON`、`sunAlt=35.8`、`moonAlt=35.8`、`sunR=0.264`、`moonR=0.276`；截图：白天天空明显变暗、星点可见、云层与地平线雾同步变暗；太阳被月盘完全遮挡，外缘为程序化日冕（射线/冕流、内缘增亮、无方形边界）与亮边；无崩溃 |
| 月全食（day 2878.9111，月食甚，45°N/0°E） | 月仰角 55.35°，月面阴影中心/半径由 `LunarEclipseCalculator` 计算 | 日志 `phase=FULL_MOON`、`moonAlt=55.3`；截图为整盘铜红色血月（本影），略暗边缘与纹理清晰，背景星空正常；无崩溃 |
| 正午太阳（收窄为仅日全食之后） | day 5.5，太阳仰角 22.65°，无光影 | 日志 `phase=WAXING_CRESCENT`；截图为干净白色日面，无弧线/暗盘；同屏可见真实白昼月牙（真实方位与月相，属模型正常结果） |
| 干净 Fabric 安装环境（无 Iris/Sodium，无光影） | 临时移走 run/mods 的 Iris/Sodium，`enableShaders=false`，ProdTest 世界，day 15.14 满月 | 日志 `Heliolune sky textures loaded`、`Heliolune sky state active (day=15.1402, phase=FULL_MOON, sunAlt=-43.53, moonAlt=52.23, moonR=0.2753, sunR=0.2709)`、`Heliolune celestial shader active (quality=HIGH, sunScale=20.0, moonScale=40.0)`；截图为夜空中的 40× 写实满月，无崩溃 |
| 光影开启（Iris + Complementary Unbound） | `enableShaders=true`，恢复 Iris/Sodium | 日志 `Heliolune custom sky paused: an Iris shader pack is active ...`，Iris 接管天空并显示光影日月，无崩溃；游戏内 K 键关闭光影期间日志切到 `Heliolune celestial shader active`，开启后切回暂停状态 |

> 以上截图位于 `.tmp/` 为临时验证产物，收尾时清理。

### 4.3 NeoForge 客户端

- 同一存档复制到 `neoforge/run/saves/P3Test`（NeoForge 26.4.0.32-beta，Architectury 23.2.3）；`:neoforge:runClient --args=--username HelioTester --quickPlaySingleplayer P3Test`。
- 日志：`Heliolune sky textures loaded`、`Heliolune sky state active (day=2878.9113333..., phase=FULL_MOON, ... moonAlt=55.347..., moonR=0.2786, sunR=0.2696)`、`Heliolune sky hook active`、`Heliolune celestial shader active (quality=HIGH, sunScale=20.0, moonScale=40.0)`。
- 截图：NeoForge 窗口夜空中的铜红血月（与 Fabric 一致），无警告界面、无崩溃。

### 4.4 性能

- 日月各 1 次 quad 绘制（6 索引），每帧仅在天空 pass 多做 1–2 个 draw call；动态 UBO 追加 1 个 64 字节 Transform 记录，无每帧堆分配；未观察到帧率异常或崩溃（开发环境 RTX 4060 / 2560×1600 窗口缩放 870×519 截图）。

### 4.5 全食带世界空间阴影带（已移除）

- 经用户确认阴影带观感异常且非必需，已整体移除；不再包含 `HelioluneShadowBand`、`LevelRendererMixin` 或 `shadow_band.vsh/.fsh`。

## 5. 与 P3 验收对照

| 验收项 | 状态 | 说明 |
|---|---|---|
| 太阳/月亮位置 | ✅ | 视觉升落按原版 `sunAngle/moonAngle` 轨迹（`directionFromVanillaAngle`），真实站心方向保留用于食象几何、角半径与月面方向（按用户要求从完全真实方位改为原版轨迹） |
| 连续月相、实时明暗界线、地照 | ✅ | 着色器球面反照率 + 相位光照 + 天平动；暗面透明（保留 `color` 中的 earthshine 项用于交界过渡，独立的地照圆盘不可见） |
| 日全食盘面遮挡与天空变暗 | ✅ | 仅日全食事件画月面暗盘并压暗天空/雾/云、增亮星点；v0.18 起窗口内按月盘覆盖率动态显示偏食月牙→全食平台→复圆；v0.19 起真实月面月盘/±0.03 天视觉窗口/新日冕/星辰先于日月；独立的偏食/环食事件不渲染遮挡与压暗（按用户要求收窄） |
| 日冕/色球 | ✅（截图验证） | 日全食程序化日冕与亮边已截图验证；贝利珠/钻石环在收窄后不再单独绘制，接触阶段弧线已移除 |
| 月全食铜红（本影/半影） | ✅ | 月全食截图为整盘铜红血月 |
| 全食零提示 | ✅ | 渲染层未新增任何聊天/动作栏/Boss 栏/标题/音效/进度提示（v0.16 服务端全食聊天安全传送点消息见 P5-REPORT §9；v0.17 起日全食为全局正午窗口） |
| Local 全食带世界空间阴影带渲染 | ➖ 已移除 | 按用户要求移除地面本影带叠加；v0.17 起取消 Local 全食带渲染/玩法，日全食统一为全局正午窗口；全食表现由天空/雾/云变暗、星点与日冕承担 |
| 双端客户端验证 | ✅ | Fabric（无光影）与 NeoForge 均进世界验证，构建通过 |
| 光影包下日月显示 | ⚠️ 回退原版/光影日月 | 光影包激活时暂停 Heliolune 自定义天空，由光影/原版接管日月，无崩溃；把自定义日全食/自定义月相桥接进光影包归 P7 |

## 6. 已知限制与后续

1. **光影包（Iris/Oculus）**：Complementary Unbound 等光影包会接管天空通道并只识别原版 `RenderPipelines.sky` 系列；Heliolune 现在检测到光影包启用时暂停自定义天空（`Heliolune custom sky paused`），显示光影/原版日月，安全（无崩溃）。若需要把 Heliolune 的写实月相与日全食着色器叠加进光影包，归 P7（Iris/Oculus 管线映射、阶段桥接）。
2. **全食带世界空间渲染**：已按用户要求移除（非必要且观感不自然）；不涉及 P7。
3. **日冕/日珥/贝利珠写实度**：v0.19 已重写日冕着色器（内冕明亮平滑、柔和外冕、东西不对称盔状冕流、极区羽流、暗冕洞、多层指数衰减、红粉色球层与局部日珥），仍为程序化近似；贝利珠/钻石环与随太阳周期变化的形态仍留待后续迭代。
4. **天空清屏色压暗的联动范围**：已覆盖 `skyColor`、`sunriseAndSunsetColor`、天空雾色、云色与星点；玩家所处维度光照/实体环境光尚未调整（P6 光照贴图联动计划）。
5. **P2 遗留**：资源包替换路径仍为 `assets/heliolune/textures/environment/{sun.png,moon.png}`，可由资源包覆盖；调色测试包未做完整实机回归（`pack_format` 26.4 新格式 `min_format/max_format=104` 已确认可用）。
6. **“实际安装后看不到月亮”排查**：确认日志出现 `Heliolune celestial shader active` 且没有 `Heliolune custom sky paused`（前者说明自定义天空生效，后者说明有 Iris 光影包接管了天空）；再检查该时刻 `Heliolune sky state active` 日志里的 `phase` 与 `moonAlt`——新月/残月亮面极细或月亮在地平线下时不可见属真实天文结果；满月（day≈15）且 `moonAlt>0` 应可见；`force_vanilla=true` 或 `quality=LOW` 会回退原版日月；旧版 `heliolune-client.properties` 的 `size_scale` 仅回退为 `moon_size_scale`，不影响显示与否。

> v0.19 备注（2026-12-16）：日全食改为视觉窗口 ±0.03 天（72 秒）、全食平台 15%（约 10.8 秒）、20° 倾斜路径的真实 `moon.png` 月盘（类型 7，独立月亮 pass），太阳 pass 仅绘制太阳与全食日冕，星辰先于日月；`SolarEclipseTimeline` 消除时钟回跳重播；实机截图与 49 项测试见 P5-REPORT §12。
> v0.20 备注（2026-12-16）：日食重复动画改由 `SolarEclipseTimeline` 按日食中心永久闩锁解决（忽略全部回跳/跨日再入，仅新中心重开），`force solar_eclipse`/`trigger total_solar_eclipse` 在食中/食后跳到下一次未开始日食；星星亮度新增 `StarFadeEnvelope` 3 秒时间常数平滑淡入淡出；全量 53 项测试通过、双端构建成功；v0.19 实机截图见 P5-REPORT §12。

> v0.21 备注（2026-12-16）：渲染与日食视觉未变；本次修复服务端日食/月食热路径的重复天文搜索（`bloodMoonEclipseAt` 缓存、`HelioluneEclipseWarp` 按日列表缓存、随机刻先判作物），缓解全食期间因白天放行刷怪（G02）放大的 TPS 卡顿；55 项测试 0 失败、双端构建成功。

> v0.22 备注（2026-12-16）：月全食渲染改为锚定最近午夜全局窗口（shifted c1–c4/u2–u3），窗口内强制满月相位与照明 1.0，并按锚定几何重算地心影偏移；Fabric 实机 day 281.0 截图确认红月、56 项测试通过、双端构建成功。
