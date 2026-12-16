# Heliolune P1 验证报告（天文核心与 Local 全食带几何）

> 注（v0.17，2026-12-16）：本报告为 P1 天文核心/Local 全食带几何历史验证。Local 中心线/站心几何现仅保留为天文模型与调试接口；日全食玩法/渲染自 v0.17 起统一为食日正午（`floor(greatestDay)+0.5`）±0.01 天全局窗口，管理员 `force solar_eclipse` 不再传送到观测带。详见 P5-REPORT §10 与 PLAN §5.3。

日期：2026-12-15
状态：**P1 完成（含 P1.1 中英文本地化）**；下一阶段 P2（基础天空渲染）。

## 1. 交付物

- `common/src/main/java/github/yifei/heliolune/astronomy/`：
  - `FictionalCalendar`、`LunarPhase`、`Vec3`、`SunPosition`、`MoonPosition`、`OrbitalModel`：虚构历法、月相与日月位置。
  - `Observer`、`BesselElements`、`EclipsePathPoint`、`LocalCircumstances`、`SolarEclipseType`、`SolarEclipse`、`EclipseCalculator`：日食与 Local 全食带。
  - `LunarEclipseType`、`LunarEclipse`、`LunarEclipseCalculator`：月食。
  - `SolarCycle`、`GeomagneticIndex`、`MeteorShower`：太阳周期、Kp/极光、8 大流星雨。
  - `WorldProjection`：虚拟观测点与世界 x/z 映射。
  - `HelioluneVerifier`：可复现的自检与调试输出。
- 命令：`/heliolune verify`、`/heliolune help`（Architectury `CommandRegistrationEvent`；权限 `Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER))`；输出只发给执行者，不广播）。
- 本地化：`common/src/main/resources/assets/heliolune/lang/en_us.json` 与 `zh_cn.json`（46 个 key，对等）；报告、枚举显示名与命令帮助全部走 `Component.translatable` / `translationKey()`。
- 测试：`common/src/test/java/` 下 14 项（11 项天文 + 3 项命令），JUnit 5.10.2；命令与验证输出测试在 `en_us` / `zh_cn` 两种语言下各跑一遍。

## 2. 模型参数与默认值（P1 冻结）

| 项 | 值 |
|---|---|
| 历元 | 虚构历 3000-01-01 00:00 = day 0；每个存档独立 |
| 历法 | 12 个月、月长 `[31,28,31,30,31,30,31,31,30,31,30,31]`；默认 `EVERY_4_YEARS`（3000 年为闰年；可用 `NONE` 固定 365 天） |
| 时间轴 | 1 游戏日 = 1200 游戏秒（20 分钟）；时间比例默认 ×1；日历午夜对应游戏 tick 18000（`getOverworldClockTime` 映射） |
| 朔望月 / 回归年 | 29.530589 天 / 365.2422 天 |
| 太阳模型 | 轨道偏心率 0.0167、近地点黄经 282.94°、黄赤交角 23.4392911°、历元太阳平黄经 280°；含均时差 |
| 月球模型 | 半长轴 60.2666 ER、偏心率 0.0549、轨道倾角 5.145°（2026-12-16 v0.14 按用户要求提高全食频率调为 3.5°，其余不变）；含部分摄动项；历元为新月（数值求解使 day0 照明为 0） |
| 日食 | 几何 Bessel 构造：`u=normalize(moon-sun)`，`s0=-M·u`，`l1/l2`、`tanF1/F2`、`x/y`、`gamma`；每朔求食、黄金分割最小 gamma、接触时刻二分；偏/环/全/全环分类；Local C1–C4、食分、全食时长与中心线 64 点 |
| 月食 | 月影本影/半影几何；半影、偏食、全食（血月） |
| 流星雨 | 8 大流星雨表（ZHR、峰值月日、极大日期），`activeOn` 与无月光预期每小时流星数 |
| 太阳周期 / 地磁 | 11 年活动指数 0..1；Kp 0–9；65°N 极光概率 |
| 世界映射 | 默认原点 45°N, 0°E；1000 方块/度（≈ 8.98 方块/km）；x 向东、-z 向北；纬度截断到 ±85°；经度周期 360°（360,000 方块） |

## 3. 验证结果

### 3.1 构建与测试

- `:common:test --offline`：**14 项测试全部通过**（`HelioluneAstronomyTest` 11 项 + `HelioluneCommandTest` 3 项）。
- `build --offline`：**BUILD SUCCESSFUL**，Fabric 与 NeoForge 两端 jar 均产出，Architectury Transformer 转换正常。
- 服务端启动验证（命令修复后）：`:fabric:runServer` 与 `:neoforge:runServer` 均干净加载 Heliolune、common 初始化、`MinecraftServer` mixin 生效后进入 `Done`；随后由验证命令主动超时终止（预期行为）。

### 3.2 模型自检输出（`/heliolune verify`）

| 项目 | 结果（11 年 = 4017.7 天，day0 = 3000-01-01） |
|---|---|
| 日食 | 27 次：偏食 10 / 环食 8 / 全食 8 / 全环 1 |
| 月食 | 27 次：半影 9 / 偏食 12 / 全食 6 |
| 满月 / 超级月亮 | 满月 136 次；近地点阈值 ≤ 361000 km 计 20 次 |
| 月相 | day0 照明 0.0000（NEW_MOON）；+1 朔望月 照明 0.0006（NEW_MOON） |
| 流星雨 | 3000-08-13：活跃 1 个（英仙座），无月光 ZHR ≈ 100/小时 |
| 太阳周期 / 地磁 | day0 活动指数 0.020；Kp 2.6（指数 3）；65°N 极光概率 0.00 |

Local 中心线样本（3001-09-11，γ=0.721）：

- 全食、食分 1.030、全食时长 **3.7 游戏秒**（×1 比例）；C1–C4 `619.70016..619.79895` 天；太阳高度 43.7°；世界映射往返误差 0.00000°，`CenterCheck=OK`。
- 全食带世界投影速度 ≈ 1499.1 方块/游戏秒（默认 1000 方块/度）。
- 食带几何输出：64 点；起点 `(74.33°, -179.34°)` 宽 169.9 km → 中点 `(42.87°, -63.01°)` 宽 209.9 km → 终点 `(17.55°, -18.20°)` 宽 168.8 km。

## 4. 与 P1 验收对照

| 验收项 | 结果 |
|---|---|
| 虚构历法（3000-01-01 历元、每存档独立） | 通过；`FictionalCalendar` + 映射测试 |
| 月相、日月位置 | 通过；day0 新月、136 次满月统计 |
| 日食/月食计算 | 通过；四类日食、三类月食均出现 |
| Local 全食带几何 | 通过；中心线 64 点、宽度、C1–C4、中心点 CenterCheck=OK |
| 太阳周期、流星雨表 | 通过；`SolarCycle`/`GeomagneticIndex`/`MeteorShower` 与验证输出 |
| `/heliolune verify` | 通过；命令树测试 + 真实 Brigadier 分发执行测试 |
| 食带几何可视化调试输出 | 通过（数值）；verify 输出点数、起点/中点/终点经纬度与宽度、投影速度；自定义 GUI 因“无新 GUI”约束不做 |
| 无新增物品/方块/实体/进度 | 遵守；P1 未添加任何内容物 |

## 5. 已知限制与后续

- 天文模型是**中等精度、模型自洽**实现：验证采用内部连续性/统计对照，**没有逐日期对照 NASA 星历**；月球采用 Schlyter 风格低精度模型加部分摄动项。
- 未包含大气折射、光行时精确改正、地形遮挡与极区细节；日食接触时刻为几何近似。
- `WorldProjection` 为游戏化线性映射（1000 方块/度、纬度 ±85° 截断、经度周期），不是球面真实距离；P6 配置化，P2 渲染按该映射取本地食分。
- 月食几何为简化本影/半影模型；流星雨峰值月日为虚构历固定值；太阳周期与 Kp 为确定性伪随机模型。
- 本轮**没有接线渲染与事件提示**：全食零提示/通报、Local 食带天空渲染、日冕、极光、流星、大气光学均在 P2/P3/P4 实现。
- 无新增物品、方块、实体、进度或自定义 GUI（遵守全局约束）。

## 6. 验证命令

```powershell
.\gradlew :common:test --offline
.\gradlew build --offline
.\gradlew :fabric:runServer --offline
.\gradlew :neoforge:runServer --offline
```

进入服务器后由 OP 执行 `/heliolune verify` 查看完整输出；`/heliolune help` 查看命令用法。

## 7. 相关文件

- 主规划：[PLAN.md](PLAN.md) §5、§11–§14
- 功能清单：[FEATURES.md](FEATURES.md)
- 渲染与光影：[RENDERING.md](RENDERING.md)
- P0 报告：[P0-REPORT.md](P0-REPORT.md)

## 8. P1.1 本地化（2026-12-15）

- 扫描 `common/src/main/java` 后，移除所有玩家可见硬编码中文与显示名字段：`LunarPhase`、`SolarEclipseType`、`LunarEclipseType`、`SolarCycle.Phase`、`MeteorShower` 统一提供 `translationKey()`；`HelioluneVerifier` 返回 `List<Component>`，全部由语言 key 拼装。
- 语言文件：`en_us.json`、`zh_cn.json` 各 46 个 key（命令帮助、日/月食与月相名称、太阳周期阶段、8 个流星雨、verify 报告各段），key 完全对等，无嵌套 key 泄漏。
- 测试：新增 `TestLanguageSupport` 加载隔离的 `Language`；命令与 verifier 测试在中英文下验证标题、类型名、`CenterCheck=OK` 且输出不含 `heliolune.`；新增 `/heliolune help` 本地化测试。
- 保留不本地化的内容：日志、异常消息、`CenterCheck=OK/FAIL` 调试标记等开发者/机器可读字符串。
- 构建已验证：`build --offline` 成功；Fabric 与 NeoForge 两个 jar 均包含 `assets/heliolune/lang/en_us.json` 与 `zh_cn.json`。
