# Heliolune 主规划

> 文档版本：v0.22（2026-12-16）
> 状态：P0、P1、P2、P3 已完成（P3 日月视觉升落使用原版 sunAngle/moonAngle，真实模型保留月相/角半径/食象几何；按用户要求仅渲染日全食事件，v0.18 起窗口内含动态偏食→全食→复圆阶段，v0.19 起视觉窗口 ±0.03 天（72 秒）、真实月面月盘与新日冕、客户端时钟回跳闩锁，独立日偏食/环食不渲染遮挡与天空压暗；全食带地面阴影带已移除；光影包激活时暂停自定义天空回退原版/光影日月）。**P4 其他天象已按用户决定取消并移除。** P5 已完成“日月同辉”与其余月亮事件/玩法（当前全量 56 项测试通过，M15/G11/G12–G14 等未实现项见 P5-REPORT §6）；P6 已完成管理员命令、服务端配置、数据包 schema v1、标题栏通知、两个全食强制指令与聊天快捷传送（见 P6-REPORT）；P7 已完成 `shader_mode` 三模式、Iris/Oculus/Sodium 检测与 T1/T2 分级、AUTO 安全回退、NATIVE 实验桥接（见 P7-REPORT）。**v0.14** 倾角 5.145°→3.5° 提高食频；**v0.15** 默认太阳/月亮尺寸 40/80（0.25–256）；**v0.16** 全食聊天可点击安全传送（`/heliolune_eclipse_tp`，`eclipse_warp_enabled` 开关）；**v0.17** 按用户要求取消日全食真实观测带/站心依赖，日全食改为食日正午全局窗口（`floor(greatestDay)+0.5` ±0.01 天），任意位置同样可见被月盘遮挡的太阳与日冕；`force solar_eclipse`/`trigger total_solar_eclipse` 仅跳到窗口中心、不传送；日月同辉取消当地地平线门槛；快捷传送目标改为世界出生点 `(0,0)` 附近安全传送点；**v0.18（2026-12-16）** 日全食窗口内按月盘移入/全食平台/移出动态遮挡（`SolarEclipseVisual`），覆盖率驱动天空压暗；月全食阴影改地心统一几何；`force lunar_eclipse`/`trigger blood_moon` 跳到全食开始 `u2`；49 项测试通过；**v0.19（2026-12-16）** 日全食视觉重做：视觉窗口 ±0.03 天/72 秒、全食平台 15%/约 10.8 秒、20° 倾斜真实月面月盘、星星先于日月、新日冕、客户端时钟回跳闩锁；`force solar_eclipse`/`trigger total_solar_eclipse` 跳到视觉窗口开始；日月同辉图标化银灰伴月；语言文件删除重复键并按分组重排（各 87 键）；55 项测试与双端构建通过；**v0.20（2026-12-16）** 日食时间线改为按日食中心永久闩锁（忽略全部回跳/跨日再入，仅新中心或换世界重开），`force solar_eclipse`/`trigger total_solar_eclipse` 在食中/食后跳到下一次未开始日食，新增 `StarFadeEnvelope` 让星星 3 秒缓慢淡入淡出。**v0.21（2026-12-16）** 修复日食相关服务端性能问题（`bloodMoonEclipseAt` 缓存失效每 tick 重扫 900 天月食、`HelioluneEclipseWarp` 每 tick 计算日月食列表、随机刻非作物判断与 warp 点击消息重复构造；改为按日/按事件缓存，新增 2 项缓存测试，全量 55 项测试通过），并明确不存在刻意的时间流速缩放。**v0.22（2026-12-16）** 修复月全食（血月）显示太阳：真实月全食按最近午夜锚定全局窗口（`lunarEclipseNightCenter=floor(greatestDay+0.5)`，shifted C1/C4/U2/U3 时长不变），玩法/通知/快捷传送/命令/渲染统一使用锚定时刻，渲染窗口强制满月相位与地心影几何；`force lunar_eclipse`/`trigger blood_moon` 跳到锚定 U2；全量 56 项测试通过，Fabric 实机 day 281.0 截图确认红色血月，双端构建成功。下一步 P8 发布准备（或用户指定的补充项）。
> 相关文档：[FEATURES.md](FEATURES.md)（功能清单）、[RENDERING.md](RENDERING.md)（渲染与光影）、[RESEARCH.md](RESEARCH.md)（调研与来源）、[P0-REPORT.md](P0-REPORT.md)、[P1-REPORT.md](P1-REPORT.md)、[P2-REPORT.md](P2-REPORT.md)、[P3-REPORT.md](P3-REPORT.md)、[P5-REPORT.md](P5-REPORT.md)、[P6-REPORT.md](P6-REPORT.md)、[P7-REPORT.md](P7-REPORT.md)、[CREDITS.md](../CREDITS.md)

## 0. 已确认决策（2026-12-15，用户最终确认）

| 项 | 决定 |
|---|---|
| 模组名 | **Heliolune**（Helios + Luna），mod id `heliolune` |
| 项目文件夹 / 仓库名 | `MCMod-Heliolune` |
| 包名 | **`github.yifei.heliolune`** |
| 目标 MC 版本 | **26.4** |
| 加载器 | **Fabric + NeoForge**，Architectury MultiLoader（`common` / `fabric` / `neoforge`） |
| 架构要求 | 使用 `common` 共享模块 |
| 定位 | 视觉与游戏机制都做到写实、完整；**不添加新物品/方块/实体/进度/自定义 GUI**，纯粹接管太阳月亮等天象事件与渲染 |
| 事件范围 | 全部：所有月相、日食/月食、太阳突发事件、极光/流星雨/大气光学等 |
| 日历 | **纯游戏虚构历法**：纪元 3000 年 1 月 1 日；每个存档从 3000-01-01 开始，与真实日期无关 |
| 全食带 | **全局正午窗口（v0.17 起生效）**：日全食在食日正午 `floor(greatestDay)+0.5` ±0.01 天窗口内全局触发，所有主世界玩家看到同一被遮太阳与日冕，不依赖坐标；Local/中心线几何仅保留为天文模型与调试接口；月全食（血月）v0.22 起同样锚定最近午夜全局窗口（shifted u2–u3，时长不变），不再在白天的真实食甚显示太阳 |
| 全食时间 | 默认 **×1 真实比例**：完整计算 C1–C4 接触时刻、食分、全食时长；时间膨胀（2/4/8/16×）仅为可选项 |
| 事件风格 | 默认 **BALANCED = 写实稀有触发 + 均衡玩法数值**（不保底、不放大频率） |
| 提示规则 | **日食事件不发送标题/动作栏通知、无预报**：日全食、日偏食、日环食、全环食不出现动作栏/标题/副标题/Boss 栏/通知音效/进度/预报；v0.16 起日全食与血月全食窗口开始时向主世界在线玩家发送一次可点击的安全传送点坐标聊天消息（`/heliolune_eclipse_tp`，`eclipse_warp_enabled` 独立开关，传送经服务端二次校验）；v0.17 起日全食为食日正午全局事件（玩法窗口 ±0.01 天；v0.19 视觉窗口 ±0.03 天）；日食仍无标题/动作栏通知与预报；月亮事件（含月全食/血月）默认原版 `/title` 标题栏（标题+副标题+逐事件颜色），可配置聊天/动作栏/关闭，数据包可覆盖 |
| 光影 | 兼容主流光影，**优先适配下载量最高的光影包**（名单见 RENDERING §6） |
| 开源许可 | **Apache License 2.0**（根目录 `LICENSE`） |
| 当前动作 | P3、P5、P6、P7、v0.14–v0.21 补充均已完成（2026-12-16）；v0.21 修复全食与事件服务端热路径的重复天文搜索（`bloodMoonEclipseAt` 按事件缓存、`HelioluneEclipseWarp` 日月食列表按日缓存、随机刻先判作物、warp 点击消息按需构造），无刻意时间减速，当前全量 56 项测试；v0.17 全局日全食简化（正午窗口、无站心/观测带依赖、force 不传送、日月同辉全局发放、快捷传送目标改为出生点附近安全点）；v0.18 日全食窗口内动态偏食→全食→复圆（v0.19 起 15% 全食平台）、覆盖率驱动压暗、月全食地心影几何、血月强制/触发跳到 `u2`；v0.19 日全食视觉窗口 ±0.03 天/72 秒、真实月盘/新日冕、日月同辉伴月、语言键重排；v0.20 日食时间线按中心永久闩锁（消除重复播放）、force/trigger 在食中或食后跳到下一次未开始日食、星星 3 秒缓慢淡入；v0.22 修复月全食（血月）显示太阳：月全食锚定最近午夜全局窗口（shifted C1/U2/U3/C4 时长不变），玩法/通知/传送/命令/渲染统一用锚定时刻，实机 day 281.0 红月验证、56 项测试通过、双端构建成功；P4 其他天象已取消；下一步 P8 发布准备（或用户指定的补充项） |

## 1. 版本与技术基线（2026-12-15 核实）

| 依赖 | 版本 | 说明 |
|---|---|---|
| Minecraft | **26.4**（stable） | Fabric 元数据标记为 stable；26.4.1-rc-2 正在预发布中 |
| Java | **25+** | 26.1+ 要求 Java 25 |
| Fabric Loader | 0.20.1（最低 0.20.0+） | |
| Fabric API | 0.169.4+26.4（最低 0.169.2+26.4） | 最新 release 为 0.169.4+26.4（2026-12-13） |
| NeoForge | **26.4.0.32-beta**（官方最低 26.4.0.16-beta+） | 26.4 的 NeoForge 目前仍为 beta，这是当前最大的版本风险 |
| Architectury API | **23.2.3**（最低 23.1+，文档已切到 26.4） | 23.2.3 于 2026-12-14 同时发布 Fabric / NeoForge 版；23.x 相对 22.x 有破坏性变更 |
| Architectury Loom | 1.17+（`dev.architectury.loom-no-remap`） | 26.1 起 MC 不再混淆，使用 `loom-no-remap` |
| Architectury Plugin | 3.5+ | |
| Gradle | 以官方模板生成器生成的 wrapper 为准 | 不手写版本 |

**NeoForge 镜像（2026-12-15 核对）**

- NeoForge 官方 Maven 近期无法访问；官方给出的临时方案（用户提供截图）：
  `java -jar neoforge-21.6.19-beta-installer.jar --mirror https://maven.creeperhost.net`
- Gradle 仓库使用 Maven 根 **`https://maven.creeperhost.net`**。实测：根路径 200；`net/neoforged/neoforge/maven-metadata.xml` 200；`/releases/...` 404；镜像中 26.4 最新为 **26.4.0.32-beta**。
- 模板生成后把所有 NeoForge 仓库（含 NeoForge 依赖、moddev/Architectury 可能访问的 NeoForge Maven）优先指向该镜像；官方恢复后可切回。P0 需确认 Architectury Loom 是否还访问其他 NeoForge 主机（如 `maven.neoforged.net` 的 plugins 路径）并一并镜像。

来源：
- Fabric 版本元数据：https://meta.fabricmc.net/v2/versions/game
- Architectury 26.4 安装文档：https://docs.architectury.dev/api/getting-started/setup/
- Architectury API 26.4 发布（Modrinth）：https://modrinth.com/mod/architectury-api/versions （23.2.3，2026-12-14）
- 官方模板生成器：https://generate.architectury.dev/ （推荐起点）
- Fabric API 版本（Modrinth API）：project `fabric-api`，game_version 26.4
- NeoForge 镜像元数据：https://maven.creeperhost.net/net/neoforged/neoforge/maven-metadata.xml

## 2. 产品目标与边界

### 目标

1. 市面上最完整的**写实日月天象**模组：真实月相、日食、月食、极光、流星雨、大气光学。
2. 天象必须影响玩法，且每个机制可单独开关。
3. 默认安装即完整可用，不依赖额外资源包或光影；同时兼容主流光影（Iris / Oculus）和 Sodium / Embeddium。
4. Fabric 与 NeoForge 同源同功能，服务端权威，单人/多人一致。
5. 数据包可扩展事件，其他模组可调用 API。

### 非目标

- **不添加任何新物品、方块、实体、进度或自定义 GUI**；不做星盘、望远镜、日食眼镜、星屑、观星台。
- 不做专业天文星历软件；精度目标为“可信的写实”：月相、日出日落、日食类型与季节可信，日期按虚构历法可预测。
- 不内置光影包；不自动修改玩家光影包；不直接复制任何光影包、ARR 资源包的纹理或代码。
- 不以物理引擎模拟整个地球；全食带按世界坐标做可配置的“虚拟观测模型”。
- 不为日食事件提供标题/动作栏通知、未来预报或成就；日食与血月全食窗口开始时仅发送一次可点击的安全传送坐标聊天消息（`eclipse_warp_enabled` 独立开关，可关闭；客户端渲染层无 UI/音效提示）。月亮事件（含血月）可通知并可按配置关闭；不新增进度/成就。

## 3. 体验支柱

1. **抬头看见真实天象**：写实天空、日月与食相；月亮事件（含血月）有克制且可关闭的标题提示；日食事件完全隐匿，只能靠观察与天文知识发现。
2. **天象改变世界**：血月刷怪、丰收月促生长、蓝月加幸运、日全食让白天变成黑夜。
3. **写实为默认，风格化靠配置**：默认 BALANCED（写实稀有触发 + 均衡机制）；REALISTIC / DRAMATIC / CUSTOM 可选；奇幻事件默认关闭，只在 CUSTOM/DRAMATIC 数据包中启用。
4. **安全可卸载**：事件与天象状态尽量由时间与种子确定性推导，不引入不可逆的世界改动。
5. **光影友好**：任何渲染模式下机制都生效；视觉按光影模式自动切换或桥接。

## 4. 总体架构

### 4.1 模块划分

```
MCMod-Heliolune/
├── build.gradle / settings.gradle / gradle.properties
├── LICENSE                  Apache-2.0 全文
├── common/    共享代码 + 共享资源：
│              天文引擎、虚构历法、事件引擎、配置、网络包定义、命令逻辑、玩法控制器、
│              客户端渲染器（client 包，严格 dist 隔离）、数据包 schema、lang/assets
├── fabric/    fabric.mod.json、Fabric 入口、Fabric API 注册、网络传输、客户端入口
└── neoforge/  neoforge.mods.toml、@Mod 入口、DeferredRegister、网络传输、客户端入口
```

- **common 不引用任何加载器专属 API**；平台差异通过 Architectury API 与平台子模块接口实现。
- 客户端代码全部放在 `common` 的 `client` 包下，仅由各加载器的客户端入口/客户端 Mixin 引用，服务端永不触碰（Fabric 用 `ClientModInitializer`；NeoForge 用 `@ModClient` / `clientSideOnly` 机制，具体写法在 P0 以 26.4 文档与反编译源码核实）。
- Mixin 配置分服务端/客户端两份；客户端 Mixin 不进入服务端类加载路径。具体声明方式（Fabric `fmj`、NeoForge mod 元数据）在 P0 核实，不凭记忆写。

### 4.2 数据流

```
时间/世界数据（Server；虚构历法 3000-01-01 历元）
  → 天文引擎（连续日时间轴、月相、日月位置、食相几何、Local 全食带）
  → 事件引擎（匹配天文事件 / 数据包事件，生成 EventInstance）
  → 玩法控制器（服务端修改刷怪/掉落/作物/休眠/状态）
  → 网络同步（事件类型、阶段、强度、进度、天象角度快照、全食带几何）
  → 客户端渲染器（天空/日月/日冕/全食带/极光/流星/光学）
  + 数据包（自定义事件定义） / 配置（开关、频率、质量）
```

**线程与同步**

- 天文与事件计算只在服务端主线程执行；客户端只读同步快照并在渲染线程插值。
- 同步频率：每秒 1 次状态包 + 状态变化时立即推送；日食阶段切换、事件开始/结束单独发事件包。月亮事件按通知配置发送标题/动作栏/聊天提示；日食事件不发标题/动作栏通知，仅在日全食窗口开始时由服务端发送一次可点击的安全传送坐标聊天消息（`eclipse_warp_enabled` 独立控制），客户端渲染仍只同步几何快照。
- 所有服务器状态变化（刷怪、掉落、属性）都必须在服务端执行；客户端只做视觉。
- 下界/末地默认关闭天象渲染，可配置维度白名单（Local 全食带默认仅主世界）。

### 4.3 代码包规划（`common/src/main/java/github/yifei/heliolune/`）

| 包 | 内容 |
|---|---|
| `astronomy` | `SolarPosition`、`LunarPosition`、`LunarPhase`、`EclipseCalculator`、`EclipsePath`（Local 全食带）、`FictionalCalendar`、`SolarCycle`、`GeomagneticIndex`、`MeteorShower`（纯 Java，无 MC 依赖，可单测） |
| `event` | `EventType`、`EventInstance`、`EventScheduler`、`EventTrigger`、`EventEffect`、`EventWeatherGate`、`NotificationPolicy` |
| `data` | 数据包 Codec、事件定义加载、世界级 SavedData（历元/种子/偏移） |
| `gameplay` | 刷怪倍率、怪物属性、作物生长、繁殖、钓鱼/战利品、休眠规则、状态效果 |
| `command` | `/heliolune ...` 管理员命令逻辑 |
| `network` | 同步 payload 记录（使用 Architectury NetworkManager 或平台通道，P0 定） |
| `config` | 服务端/客户端配置（JSON 或 TOML，P0 定） |
| `api` | 对外 API：`HelioluneAPI` |
| `client` | 天空渲染、日月渲染、日冕、全食带、极光、流星、光学、客户端 Mixin（无自定义 GUI） |
| `platform` | Architectury 平台抽象、加载器桥接接口 |

### 4.4 构建与工程起点

- 工程骨架从 **Architectury 官方模板生成器**（https://generate.architectury.dev/ ）的 26.4 三模块模板出发，版本按第 1 节钉死；NeoForge 仓库指向第 1 节的镜像。
- 按工作区工具规则：新项目使用 `mc_scaffold` 生成平台基础，但 `mc_scaffold` 不直接生成 Architectury 三模块；因此 P0 采用“官方模板为骨架 + 平台子模块与 `mc_scaffold` 产物对照校验”的方式，所有构建一律走 `mc_gradle`。
- 渲染相关类名/方法签名不凭记忆：P0 反编译 26.4 客户端（或用 26.x 官方源码）确认天空渲染管线的真实入口后再设计 Mixin；所有 API 以实际 jar/source 为准。

## 5. 天文模型（核心差异化）

### 5.1 时间与虚构历法

- Minecraft 一天 = 24000 tick = 20 分钟；**1 游戏日 = 1 日历日**。
- **纯游戏虚构历法**：纪元为 **3000 年 1 月 1 日**；每个存档独立地从 3000-01-01 第 1 天开始；不与任何现实日期映射。
- 默认 12 个月、月长 `[31,28,31,30,31,30,31,31,30,31,30,31]`、**每 4 年一闰**（3000 年按此规则为闰年；即能被 4 整除的年份为闰年）；可在配置中改为固定 365 天。日历仅用于显示与事件查询；天文引擎的时间轴始终是“自历元起连续天数”，不依赖闰年规则。
- P1 已冻结的天象初值（模组常量，配置化留到 P6）：历元 3000-01-01 00:00 为新月相位；朔望月 **29.530589 天**；回归年 **365.2422 天**；太阳赤纬 ±23.44°；月球轨道倾角 3.5°（P1 初值 5.145°；2026-12-16 v0.14 按用户要求提高全食频率调为 3.5°）；以 Schlyter 低精度月球模型 + 摄动项实现，11 年样本覆盖偏/环/全/全环四类日食与半影/偏/全三类月食（当前模型 11 年日食 40、月食 40）。`/heliolune verify`（仅管理员）输出自检与食带几何。
- 月相/日月位置/季节/日食全部由连续日数推导，因此同一存档、同一天象在世界任何地方结果一致（v0.17 起日全食为全局正午窗口，所有主世界玩家同时看到相同的全食遮挡与日冕）。
- 模式：
  - **Realistic（默认）**：朔望月 29.530589 天；回归年 365.2422 天；按真实轨道要素计算。
  - **Vanilla**：保留 8 天月相的节奏，用于兼容习惯原版节奏的玩家。
  - **Custom**：自定义朔望月长度与年长（数据包/配置）。

### 5.2 计算模型

- 纯 Java 实现，不引入外部运行时库，便于单测与跨平台：
  - 太阳视位置：赤纬（±23.44°）、时差方程、日长、日出日落/晨昏蒙影。
  - 月球：月相角与照明比例、距离（近地点/远地点）、视直径、月面天平动（V2，可选）、轨道倾角 3.5°（v0.14 起；原 5.145°）与交点退行。
  - 日食/月食：基于新月/满月与交点（食季）、食甚、食分、全食/环食/偏食/全环食；全食带宽、中心线、移动方向与全食时长（Local 模式需 Besselian elements 或等价几何）。
  - 太阳活动：11 年太阳周期（太阳黑子数代理），影响日冕形态/尺度、极光概率、耀斑频率。
  - 地磁活动：Kp 指数式模型，由 CME/太阳风驱动，决定极光强度。
  - 流星雨：按国际流星组织（IMO）年度表设置辐射点、ZHR；极大日期按 IMO 的月/日映射到虚构历（例如英仙座约 8 月 12 日），辐射点按季节校准。
- 验证方式：天文算法采用 Meeus 等标准模型；P1 用已知日食的间隔、食分、类型统计与单元测试验证模型正确性，**不验证现实日期映射**（日期是虚构的）。`/heliolune verify` 输出自检结果。
- **这是 P1 的验收标准之一。**

### 5.3 日全食全局窗口（v0.17 起生效；v0.19 视觉窗口重做）

2026-12-16 用户要求取消日全食的真实观测带/站心理论，改为“在哪里都一样、跟原版一样，只是添加了事件”。因此：

- v0.18 起窗口内不再瞬间切换；v0.19 起 `SolarEclipseVisual` 用**视觉窗口相位** `phase=(day-中心)/0.03`：月盘从右下方 `R+1` 移入、在中间 `TOTALITY_PLATEAU_FRACTION=0.15` 的平台（约 10.8 秒）覆盖率 1、再从左上方移出（`PATH_ANGLE_DEG=20.0`）；偏食阶段为月牙状太阳，`coverage` 用两圆交面积计算并驱动天空压暗/星点，`coverage>=0.999` 才记录“全食可见”日志。玩法/日月同辉/快捷传送仍按 ±0.01 天全局窗口。
- **时钟稳定（v0.19；v0.20 永久闩锁）**：客户端 `SolarEclipseTimeline` 按日食中心（`eclipseCenter`）永久闩锁：同一日食期间忽略**全部**向后回跳、暂停/卡顿后的服务端修正与跨日再入，只随向前时钟推进（`visualDay=max(visualDay,rawDay)`），全食完成后永不回退；`NaN` 无食日不清除闩锁，只有新的日食中心（`|centerDay-eclipseCenter|>1e-9`）或切换世界时才重开；窗口开始前用原始日期对齐并等待 `rawDay>=visualStart` 才 `started`。`force solar_eclipse`/`trigger total_solar_eclipse` 若本次日食视觉已开始或结束则改跳到下一次尚未开始的日食，然后设时钟到 `SolarEclipseVisual.visualStart(center)=center-0.03+0.0002`；`skip` 设到 `visualEnd(center)+0.02`。
- **真实月盘与渲染顺序（v0.19）**：日全食遮挡由独立月亮 pass 用 `moon.png` 贴图绘制（不再由太阳着色器画纯色假月盘），太阳盘恒由太阳 pass 绘制；星辰在太阳/月亮之前绘制，避免星点覆盖日面；`SUN_EXTENT` 扩为 3.2 防止起止裁切。
- **日冕（v0.19）**：赤道盔状冕流（东西不对称）、极区羽流、冕洞暗区、多层指数衰减与红粉色色球/日珥，柔和写实，不再是均匀正弦星芒。
- **日月同辉视觉（v0.19）**：buff 持有者在日食视觉窗口外于太阳右下看到银灰满月（月亮 pass 类型 6，相机屏幕轴偏移右 1.15R、向下 1.0R，半径 0.80R），与 buff 图标构图一致。
- **星星淡入（v0.20）**：`HelioluneSkyState` 每帧调用 `StarFadeEnvelope.update(vanillaStars, coverage, rain, deltaSeconds)`：目标亮度 `smoothstep(0.45,0.995,coverage)*1.05*rain`，按 `1-exp(-dt/3.0)`（dt 钳制到 0.1 秒）向目标逼近，并与原版星光取最大值；星星随偏食加深逐渐淡入，全食结束后用约 3 秒缓慢淡出，不再瞬间出现。

- **全局正午窗口**：每个 TOTAL 日全食在其历法日正午（`floor(greatestDay)+0.5`）前后由 `TOTAL_SOLAR_WINDOW_DAYS=0.01` 天（玩法窗口，±12 秒）与 `SolarEclipseVisual.VISUAL_WINDOW_DAYS=0.03` 天（视觉接触窗口，±0.03 天≈72 秒）共同描述，玩法读取前者、视觉读取后者；`MoonEventModel.solarEclipseWindowCenter`/`totalSolarEclipseWindowCenter`/`isTotalSolarEclipseWindow` 是唯一口径。
- **渲染（v0.19 动态遮挡）**：所有主世界玩家在窗口内看到同一动态过程——`HelioluneSkyState` 沿用原版视觉 `sunAngle/moonAngle` 方向，由 `SolarEclipseVisual` 计算月盘相对日面的偏移 `solarMoonX/Y`、`moonRadiusRatio` 与实时 `coverage`：月盘从一侧逐渐遮入（偏食月牙）→ 窗口半宽中间 15% 的全食平台（约 10.8 秒，`coverage >= 0.999`，黑日面+日冕）→ 移出复圆；天空压暗与星点按 `coverage` 连续变化；独立的日偏食/日环食事件仍不渲染遮挡。不再用玩家坐标/真实站心方向判定全食。
- **月全食（v0.18）**：`HelioluneSkyState` 的月食影子改用地心统一几何（`OrbitalModel.sunVectorEr`/`moonVectorEr` 经 `toLocalSkyDirection` 投影到当地天空），不再使用玩家站心方向，避免非最佳位置把食甚算到本影之外、只看到月食尾声/半影；强制/触发血月跳到全食开始 `u2Day()`。
- **玩法**：`HelioluneGameplayService`、`SunMoonHarmonyService`、管理员命令与快捷传送统一按全局正午窗口判定；日月同辉不再要求当地日月在地平线上，窗口内主世界在线生存/冒险玩家各发放一次。
- **命令（v0.19）**：`/heliolune force solar_eclipse` 与 `trigger total_solar_eclipse` 把时钟设到视觉窗口开始 `SolarEclipseVisual.visualStart(center)=center-0.03+0.0002`，可观看完整入食→全食→出食；不再传送到全食带、不调整朝向；`skip` 跳到 `visualEnd(center)+0.02`。管理员 `debug sky/eclipse/band` 与 `/heliolune verify` 仍可查看天文 Local/中心线模型数据用于调试。
- **兼容接口**：`WorldProjection`、`EclipseCalculator.localCircumstances`、`SolarEclipse.centerline()` 等 Local 几何继续作为天文模型/调试接口保留，但不参与日全食触发、渲染、玩法或玩家传送。

### 5.4 时间尺度（写实优先）

- **默认 `×1` 真实比例**：日食 C1–C4 按真实天文时长映射到 20 分钟游戏日；全食时长真实（数秒），日冕渲染必须在这数秒内清晰可辨。
- 可选 `2× / 4× / 8× / 16×` 天象动画时钟放慢（仅影响天象动画时钟，不改变作物、刷怪等玩法 tick）；默认关闭。
- 月食同理，默认真实比例。

## 6. 事件引擎

- **预测阶段**：根据虚构历法计算未来事件；**日食事件不进入任何预告、日历、UI、玩家命令输出或网络提示**（仅管理员 `verify`/`debug` 可见）。月亮事件（含血月）可提示，默认仅在实际时段实时通知，不提供玩家侧预报。全食窗口开始时的可点击安全传送点聊天消息是实时消息（非预报），由 `eclipse_warp_enabled` 独立控制；v0.17 起日全食窗口为食日正午 ±0.01 天。
- **生命周期**：`预告（提前 3 游戏分钟内的即时提示，可配置；仅可通知的月亮事件） → 开始 → 进行中（阶段 progress） → 高潮（食甚/极大） → 结束`。日食与血月只有实时窗口消息（可点击安全传送点坐标），不做任何提前预告/提示。
- **触发条件**：日期、月相、天气（视觉事件要求晴天；多云时提示“天象被云遮挡”）、生物群系温度（冰晶光学需要寒冷）、维度、太阳周期。
- **频率风格**：
  - **BALANCED（默认）**：写实稀有触发（按天文模型，不额外保底、不放大频率）+ 均衡玩法数值；奇幻事件默认关闭。
  - REALISTIC：写实稀有触发，玩法效果也只保留写实必要项（或按配置关闭效果）。
  - DRAMATIC：缩短周期/保底间隔，适合小服务器/快节奏；默认非全食事件；奇幻事件可开启。
  - CUSTOM：数据包 + 配置自定义。
- **提示策略**：
  - **日食事件（日全食、日偏食、日环食、全环食）**：不发送动作栏/标题/副标题/Boss 栏通知、通知音效、进度、字幕或任何未来预报；v0.16 用户指定新增例外：日全食窗口开始时向主世界在线玩家发送一次可点击的安全传送点坐标聊天消息（`/heliolune_eclipse_tp`，`eclipse_warp_enabled` 独立开关，服务端二次校验安全落点）；v0.17 起日全食在该日历日正午 ±0.01 天全局触发，所有主世界玩家同时看到相同的遮挡/日冕；其他情况下仅同步渲染所需状态。月亮事件（含月全食/血月）可通知，默认原版 `/title` 标题栏（标题+副标题+颜色，可关）。
  - 其他事件：默认原版 `/title` 标题栏，另可配置动作栏/聊天/两者/关闭（可关）；不新增 Boss 栏 UI。
- **数据驱动**：事件定义 JSON 可扩展（路径在 P1 定稿，例如 `data/<namespace>/heliolune/event/<id>.json`），字段：id、类型、触发（日期/月相/随机权重/天气）、持续、视觉参数、玩法效果、公告 lang key。
- **冲突处理**：检测到其他天象模组（如 Enhanced Celestials）时启动警告并允许关闭本模组视觉/玩法，避免双倍刷怪与天空打架。

## 7. 渲染总览（详见 RENDERING.md）

- 渲染分层（v0.19）：星空/银河 → 太阳/月亮盘面 → 食相/日冕与天空压暗；星星先于太阳/月亮绘制，避免星点覆盖日面（其他天象已取消）。
- 26.1 起太阳/月亮资源改为 `celestials` 图集（8 个月相 sprite）；模组使用**自己的纹理**（NASA 公共领域 + CC BY 4.0 艺术资源），不依赖替换原版贴图。
- 日食（v0.19）：日全食视觉窗口为食日正午 ±0.03 天（72 秒），玩法窗口 ±0.01 天；太阳 pass 恒绘制太阳盘，日食月盘由月亮 pass 用 `moon.png` 沿 20° 路径从右下移入→15% 全食平台（约 10.8 秒）→左上移出；日冕仅在全食阶段叠加盔状冕流/极区羽流/暗冕洞/红粉色球层；天空压暗/星点按覆盖率连续变化，任意主世界位置在同一时刻看到相同相位。独立的偏食/环食事件不渲染遮挡；Local 中心线/站心计算仅保留为天文模型与调试接口。
- 月食：半影/偏食/全食，铜红色调随食分变化。
- 光影兼容策略：三模式 `AUTO / NATIVE / VANILLA_PACK`；默认检测 Iris/Oculus；优先适配下载量最高的光影包（名单见 RENDERING §6）；P0 先做技术验证（spike）。

## 8. 玩法机制总览（详见 FEATURES.md）

- 每个事件有“视觉”与“玩法”两层，均可独立开关。
- 默认数值只是建议初值，最终由配置与平衡调整。
- 服务端修改：刷怪权重/上限、怪物属性与装备、休眠、作物生长、繁殖、钓鱼/战利品、幸运、重力。
- 不引入永久性世界破坏；默认不改地形；不新增物品/方块/实体。

## 9. 内容边界、命令与音效

- **不添加任何新物品/方块/实体/进度/自定义 GUI**：星盘、望远镜、日食眼镜、星屑、观星台等均不做。
- **命令（仅管理员/调试，权限等级 2）**：`/heliolune status | trigger <event> [force] | force solar_eclipse|lunar_eclipse | skip | reload | verify | debug ...`；`force solar_eclipse`/`trigger total_solar_eclipse` 跳到日全食视觉窗口开始（v0.19）且不传送玩家；另有全食聊天消息点击使用的无权限命令 `/heliolune_eclipse_tp`（需玩家源，传送前由服务端二次校验全食窗口/维度/模式/安全落点，落点在世界出生点 `(0,0)` 附近）；不提供玩家侧 `calendar/forecast/next` 命令；`status` 不显示未来全食；`verify/debug` 仅调试自检用。
- **进度**：不新增进度/成就，避免通过进度条暴露日食事件。
- **音效与环境音**：全食不触发任何通知类音效；仅随昼夜/温度自然变化的写实环境声（如环境风声变化，V2），不做字幕/标题/聊天提示。其他事件音效可配置。

## 10. 兼容性与质量

- **目标光影/性能模组**：Iris（Fabric）、Oculus（NeoForge）、Sodium / Embeddium；资源包。
- **光影包优先级（按 Modrinth 下载量，2026-12-15 实核）**：
  - T1：Complementary Reimagined（76,030,329）、Complementary Unbound（49,818,637）、BSL Shaders（33,219,927）、Photon Shaders（30,351,734）。
  - T2：Solas Shader（19,601,588）、Bliss Shaders（16,442,523）、MakeUp - Ultra Fast（15,097,452）、Rethinking Voxels（14,091,950）、Mellow（8,756,812）、Super Duper Vanilla（8,645,871）、Insanity Shader（8,360,144）、AstraLex Shaders（5,995,165）。
  - P0 需核对每个包对 26.4+Iris/Oculus 的实际可用性，按“T1 逐包验证 → T2 抽检 → 其余安全降级”推进。
- **其他模组**：Enhanced Celestials 系列（冲突提示）、天气类、重力类模组（属性修改可能叠加，文档说明）。
- **服务端专用**：允许只装服务端时玩法生效、客户端无渲染；客户端缺席不影响服务器运行。
- **性能目标**：中端 GPU 1080p 高画质 60 FPS；渲染线程无每帧内存分配；低配预设可用。

**质量保证（以“质量很好”为交付目标的具体手段）**

- 每个里程碑必须有验收标准与可重复演示场景，不通过不进入下一阶段。
- 天文核心纯 Java 单测（目标覆盖率 ≥90%）；食带几何与 Besselian/NASA 日食要素数据交叉核对（只用模型验证，不映射现实日期）。
- 双加载器 CI：Fabric/NeoForge 分别 build + runClient/runServer 冒烟；每次提交跑单元测试。
- 渲染截图回归：晴天/雨天/新月/满月/月偏食/月全食/日偏食/日环食/日全食（全食带内/外）/极光/流星雨。
- 光影矩阵：T1 包逐包测试“检测 → 降级 → 桥接 → 无重影/无崩溃”，记录兼容表；T2 抽检。
- 代码评审、静态检查、依赖安全与许可证审计（Apache-2.0 兼容；纹理来源与署名核对）。
- 性能基准：各质量档 FPS/帧时间预算、每帧分配检查、食带预计算耗时。

## 11. 可行性评估（诚实回答“这个会好做吗”）

**结论：能做；机制与基础渲染可行，最难的是“写实日冕/接触细节 + 主流光影包兼容 + 双加载器/NeoForge beta 维护”。v0.17 起日全食采用全局正午窗口，不再需要 Local 移动全食带映射，工程风险显著下降。**

| 部分 | 难度 | 判断依据 | 主要风险 |
|---|---|---|---|
| 游戏机制（刷怪/作物/幸运等） | 低–中 | 原版事件 + 属性/战利品表即可实现 | 平衡性与兼容 |
| 虚构日历与月相 | 中 | 连续日时间轴 + 成熟天文算法，纯 Java 可单测 | 历元与初始相位要冻结、校验 |
| 基础天空渲染（写实日月） | 中 | 26.x 已有图集与渲染管线；自绘纹理与球面着色 | 26.4 渲染管线变化需实测 |
| 日食/日冕/贝利珠/日珥 | 中–高 | 自定义渲染、着色器、时序控制、纹理/噪声 | 写实度与性能 |
| 日全食全局窗口/日冕渲染 | 中 | 统一正午窗口 + 视觉太阳/月亮方向 + 着色器月盘遮挡/日冕；Local 几何仅作为模型接口 | 全食观感、窗口时序、性能 |
| 极光/流星/大气光学 | 中 | 程序化渲染可做 | 性能与观感调优 |
| 光影兼容（Iris/Oculus） | **高** | 光影包接管天空；EC2 需单独桥接模组 | 无法自动适配所有包；T1 包逐包验证与降级策略 |
| Fabric + NeoForge 双端 | 中–高 | Architectury 26.4 已支持；NeoForge 26.4 仍 beta；官方 Maven 暂时离线需镜像 | 版本漂移、镜像可用性、渲染钩子差异 |
| 整体工程量（粗估） | 大 | 约 2–3 万行 Java/资源/着色器/测试 + 文档（粗估，P0 后校准） | 时间与维护 |

**如实说明**

1. **“开任何光影都自动显示真实日冕”目前不现实。** 光影包会用自己的天空/日月渲染覆盖模组效果。计划是：原生模式完整写实；光影模式先做状态同步与安全降级（机制不受影响），再用 Iris/Oculus 接口/着色器注入做桥接，优先适配 T1 的 Complementary Reimagined/Unbound、BSL、Photon，并公开 uniform 供光影作者适配。
2. **“质量很好”是工程目标，不是零缺陷的空头保证。** 上面列出的单元测试、视觉回归、光影矩阵、双端 CI 与性能预算就是为了把质量做出来；真实结果取决于每阶段验收与实测。
3. **日食发现体验**：不做标题/动作栏通知或任何未来预报；v0.16 起日全食与血月全食窗口开始时会在聊天框发送一次可点击的安全传送点坐标（`eclipse_warp_enabled` 可关）；v0.17 起日全食在食日正午全局发生，玩家无需寻找观测点，自行决定是否看向天空或点击传送。
4. **写实天象在 Minecraft 里必然有艺术化处理**：历法为虚构历法、日全食按用户要求采用全局正午窗口、时间尺度默认 ×1，尽量少做艺术化；日冕等细节仍需程序化近似。

**P0 后校准（2026-12-15；v0.17 更新）**：P0 已证明双端工具链与 26.4 渲染入口可打通；实际验证中最大的工程性风险已转为“光影叠加与版本漂移”。v0.17 取消 Local 全食带依赖后，日全食渲染/触发由全局正午窗口统一承担。整体规模维持原估，未因此缩减。

**建议交付策略**：先做 P0–P3 的垂直切片（虚构历法 + 写实日月 + 日食/日冕 + 基础玩法 + 光影降级），验证后再铺开其余机制；v0.17 已完成日全食全局简化，v0.19 已完成日全食视觉重做（72 秒窗口/真实月盘/新日冕/时钟闩锁）、日月同辉视觉与语言文件重排。

## 12. 里程碑

| 阶段 | 内容 | 验收标准 |
|---|---|---|
| P0 骨架与验证 **（已完成，2026-12-15，见 P0-REPORT.md）** | Architectury 26.4 模板；NeoForge 镜像配置；Fabric/NeoForge 双端 build/runClient/runServer；反编译确认渲染钩子；Iris spike | 两个加载器都能进游戏；能挂一个空 Mixin；产出渲染入口与镜像报告 |
| P1 天文核心 | 虚构历法（3000-01-01 历元）、月相、日月位置、食计算、Local 全食带几何、太阳周期、流星雨表、单测 | 单测覆盖；已知日食模型特征可复现；`/heliolune verify` 通过；食带几何有可视化调试输出 |（v0.17 起日全食渲染/玩法改用全局正午窗口，Local 几何仅作为模型/调试接口）
| P2 基础渲染 **（已完成，2026-12-15，见 P2-REPORT.md）** | 写实日月、8 相、真实明暗界线、食分光照、夜空变暗、星点；资源包覆盖 | 原版客户端可见、可配置质量档；Sodium 不冲突（遗留：光影包覆盖、资源包覆盖未实机验证、月相 8 帧离散） |
| P3 日食/月食 **（已完成，2026-12-15，见 P3-REPORT.md）** | 日全食事件（程序化日冕；v0.18 起窗口内动态偏食→全食→复圆；v0.19 起真实月面月盘/±0.03 天视觉窗口/新日冕；独立偏食/环食不渲染）；全食天空/雾/云变暗与星点；日全食渲染（v0.17 起改为食日正午全局窗口，不再依赖 Local 全食带；地面阴影带已移除）；月全食铜红；日食无标题/动作栏提示（血月通知为后续 v0.13 服务端功能）；光影包启用时回退原版/光影日月 | 核心着色器渲染、全食日冕/血月、天空变暗验证通过；遗留：光影包桥接（P7）；无渲染层全食提示（v0.16 服务端聊天坐标见 P5 §9）；性能在预算内 |
| P4 其他天象 | **已取消**（用户决定只保留太阳与月亮相关事件；极光、流星雨、彩虹、22° 晕、幻日、日柱、绿闪已从代码移除） | — |
| P5 游戏机制 **（已完成：日月同辉 + 月亮事件/玩法机制，2026-12-16，见 P5-REPORT.md）** | ①“日月同辉”：与日全食同步触发、仅生存/冒险、单一自定义 buff（创造飞行+力量 V+饱食+速度 III+抗性提升 III）、真实太阳+月亮图标、只显示该图标；②月亮事件 M09–M16 判定/视觉/玩法（超级月亮低重力、微月、蓝月幸运/钓鱼/附魔、黑月光照、丰收月作物/繁殖、猎户月经验、血月刷怪/强化/破门/恐慌/禁睡、日全食刷怪/停长/停繁殖）、服务端逐项开关、月亮事件标题提示（含血月，日食不发标题/动作栏通知） | 服务端配置 `heliolune-server.properties`；当前全量 56 项测试通过；Fabric/NeoForge 客户端验证（日月同辉含 NBT 实证；其余机制含启动验证）；日食不发标题/动作栏通知（v0.16 全食聊天坐标消息见 §9）；未实现项（M15/G11/G12–G14 等）见 P5-REPORT §6；v0.14 平衡与日全食可见性修复见 P5-REPORT §7；v0.15/v0.16 见 §8/§9；v0.17 日月同辉改为全局正午窗口发放（取消当地日月地平线门槛）；v0.18 日全食窗口内动态遮挡与覆盖率压暗（见 P5 §11）；v0.22 月全食（血月）锚定最近午夜全局窗口并强制满月/影几何渲染（见 P5 §15） |
| P6 管理/数据 **（已完成，2026-12-16，见 P6-REPORT.md）** | 管理员命令（`status/trigger/skip/reload/verify/help/debug`）、服务端配置扩展与热重载、数据包 schema v1 | 权限等级 2 校验；无玩家侧全食预报；Fabric 专用服务器 RCON 实测（status/trigger/skip/reload/debug、数据包覆盖与日食保护）；Fabric/NeoForge 客户端启动；当前全量 56 项测试通过；v1 数据包覆盖可通知事件（含血月）的通知开关/标题/副标题/颜色/显示名（权重/效果参数覆盖未实现）；v0.16 新增 `eclipse_warp_enabled` 与 `/heliolune_eclipse_tp` 全食安全传送；v0.17 起 `force solar_eclipse`/`trigger total_solar_eclipse` 只跳到食日正午全局窗口、不传送，快捷传送目标改为世界出生点附近安全传送点；v0.18 起血月强制/触发跳到全食开始 u2（v0.22 起改为锚定午夜的 shifted U2）；v0.19 起日全食视觉窗口 72 秒、真实月面/新日冕/时钟闩锁、语言重排（各 87 键）、49 项测试通过 |
| P7 光影兼容与性能 **（已完成，2026-12-16，见 P7-REPORT.md）** | 客户端 `shader_mode`（AUTO/NATIVE/VANILLA_PACK）、Iris/Oculus/Sodium 检测与 T1/T2 分级、AUTO 安全回退、NATIVE 实验性 Iris `assignPipeline` 桥接（失败回退）、渲染循环临时分配削减 | Fabric + Complementary Unbound T1 实机验证 AUTO/NATIVE/VANILLA_PACK/无光影/运行中切换，无崩溃且 NATIVE 成功匹配 `SKY_TEXTURED`；NeoForge 无 Oculus 启动验证；33 项测试通过；其余 T1/T2 包与 Oculus 未安装未实机，光影包内自定义日月/日食桥接维度与定量性能基准未完成 |
| P8 发布准备 | 本地化、文档、CREDITS、许可证核对、打包 | 双端 release jar 可安装；Apache-2.0 标注完整 |

MVP 首发范围建议：P0–P3 + P5 机制 + P6 管理员命令；P5 已实现“日月同辉”与其余月亮事件/玩法，P6 已完成管理员命令、配置热重载与数据包 v1（触发权重/效果参数覆盖作为后续迭代）。

## 13. 风险与应对

| 风险 | 影响 | 应对 |
|---|---|---|
| NeoForge 26.4 为 beta | 构建/API 可能变动 | 锁定并跟踪 26.4.0.x-beta；关注更新；必要时评估 26.3 备选（需用户确认） |
| NeoForge 官方 Maven 不可达 | 依赖/插件解析失败 | 使用 `https://maven.creeperhost.net` 镜像；P0 锁定镜像地址与版本（当前最新 26.4.0.32-beta）；镜像失效时寻找官方替代源 |
| Architectury 23.x 破坏性变更 | API 调用失效 | 以 26.4 文档与源码为准；不照搬旧教程 |
| 26.4 渲染管线变化 | Mixin 失效/渲染错误 | P0 优先反编译与 spike，先验证再大量写渲染 |
| 日全食全局窗口与渲染 | 时序偏差、观感或性能问题 | 正午窗口中心由 `MoonEventModel` 统一计算并测试；着色器保留全食日冕；Local 几何仅作为模型/调试接口，不再影响玩家位置与传送 |
| Iris/Oculus API/兼容层 | 光影下视觉缺失或崩溃 | 先降级、再桥接；T1 包逐包验证；公开 uniform；矩阵测试 |
| 日食渲染性能 | 低端机卡顿 | 质量档、预计算纹理/噪声、避免每帧分配 |
| 纹理授权 | 发布纠纷 | 只用 NASA 公共领域、CC BY 4.0 并署名；不提取光影包纹理 |
| 数据包/模组冲突 | 双倍事件 | 启动检测、提示、可关闭本模组子系统 |
| 名称占用 | 发布时重名 | 发布前再查 Modrinth/CurseForge；当前 Modrinth 无 `heliolune` 结果 |

## 14. 待确认事项

所有影响设计的事项已确认（见 §0），无阻塞问题。闰年规则默认每 4 年一闰（`EVERY_4_YEARS`，3000 年为闰年；`NONE` 作为可选规则），已在 P6 通过服务端配置 `calendar_leap_rule` 配置化；CREDITS/NOTICE 的版权人署名在 P8 定稿。

## 15. 文档变更记录

- 2026-12-15（v0.1）：创建项目文件夹与规划文档；核实 MC 26.4 / Architectury 23.2.3 / NeoForge beta 状态。
- 2026-12-15（v0.2）：按用户最终决策更新——虚构历法 3000-01-01、Local 全食带、真实时间比例、默认 BALANCED（写实稀有）、全食零提示、不添加物品/方块/实体/进度、Apache-2.0、包名 `github.yifei.heliolune`、光影优先包与 NeoForge 镜像。
- 2026-12-15（v0.3）：P0 完成，记录构建/运行验证、26.4 SkyRenderer 入口、Iris spike 与 LWJGL 临时变通；详见 `docs/P0-REPORT.md`。
- 2026-12-15（v0.4）：P1 完成——天文核心（虚构历法/月相/日月位置/日食/月食/Local 全食带/太阳周期/地磁极光/流星雨）、`/heliolune verify`、13 项测试；详见 `docs/P1-REPORT.md`。
- 2026-12-15（v0.5）：P2 完成——26.4 天空渲染（日月纹理、8 相、20×/40× 尺寸配置、日食天空压暗与星点）、Fabric/NeoForge 客户端验证、客户配置与回退；新增 `docs/P2-REPORT.md` 与 `CREDITS.md`。
- 2026-12-15（v0.6）：P3 核心渲染完成——真实日月方向/高度、单张月面实时连续月相/明暗界线/天平动、日食月盘遮挡+程序化日冕/色球、月全食铜红、食分联动天空/雾/云压暗与星点；修正 JOML 矩阵、premultiplied 混合、新月透明与日冕边界；新增 `LevelExtractorMixin` 与 `docs/P3-REPORT.md`；测试 15 项通过，双端构建成功。遗留全食带世界空间阴影带、偏食/环食与贝利珠独立回归、光影包桥接（P7）。
- 2026-12-15（v0.7）：按用户决定取消 P4 其他天象（极光、流星雨、彩虹及其他大气光学）并移除相关代码、着色器、配置项与提示；只保留太阳与月亮（含日全食、月全食）。P4 期间实验性天气/夜间事件着色器与通知机制已删除，后续若恢复将在独立阶段重新设计。测试 15 项通过，双端构建成功。
- 2026-12-15（v0.8）：P5 完成用户指定的“日月同辉”机制——与日全食最大食同步（±0.01 天窗口）、仅主世界生存/冒险且当地日月均在地平线上的玩家、60 秒单一自定义效果 `heliolune:sun_moon_harmony`（真实太阳+月亮图标；内置创造飞行、力量 V、饱食、速度 III、抗性提升 III；无原版效果、全食零提示）、服务端配置 `heliolune-server.properties`；Fabric/NeoForge 客户端验证与玩家 NBT 实证；测试 20 项通过，双端构建成功；详见 `docs/P5-REPORT.md`。全食带地面阴影带已在 P3 阶段按用户要求移除。
- 2026-12-16（v0.9）：按“P5 其余的继续制作”增补其余 P5 内容——新增 `MoonEventModel`（M09–M16 确定性判定）与 `HelioluneGameplayService`、14 个跨加载器 Mixin（刷怪权重/上限、血月怪物强化、僵尸破门、骷髅装备、村民恐慌、繁殖暂停/冷却、作物停长/额外生长、禁睡、蓝月附魔折扣、蓝月钓鱼稀有判定）；月盘超级/微月尺寸与亮度、蓝月/丰收月/猎户月色调；服务端配置新增 14 个开关；非全食动作栏提示（全食绝不提示）；修复 Fabric/NeoForge 的 FishingHook/CropBlock Mixin 差异；测试 25 项通过，双端构建成功；详见 `docs/P5-REPORT.md`。
- 2026-12-16（v0.10）：P6 完成——`/heliolune status/trigger/skip/reload/verify/help/debug` 命令（权限等级 2，无玩家侧全食预报）、`HelioluneServerConfig` 新增 `calendar_leap_rule`/`notifications_mode` 与热重载、`HelioluneEventPack` 数据包 schema v1（非全食事件开关/公告/显示名；血月与日/月全食 ID 受保护忽略）、`MoonEventModel` 按闰年规则重载；Fabric 专用服务器 RCON 实测与双端客户端启动验证；测试 29 项通过，双端构建成功；详见 `docs/P6-REPORT.md`。
- 2026-12-16（v0.11）：P7 完成——客户端 `shader_mode`（AUTO/NATIVE/VANILLA_PACK）、Iris/Oculus/Sodium 检测与 T1/T2 光影包分级、AUTO 安全回退光影包/原版日月、NATIVE 实验性 Iris `assignPipeline` 桥接（失败自动回退）、渲染循环临时分配削减；Fabric（Iris 1.12.4 + Sodium + Complementary Unbound）实机验证 AUTO/NATIVE/VANILLA_PACK/无光影/运行中切换，NeoForge 启动验证；测试 33 项通过，双端构建成功；详见 `docs/P7-REPORT.md`。
- 2026-12-16（v0.12）：非全食月亮事件通知默认改为原版 `/title` 标题栏（`TITLE`，10/70/20 ticks；`ACTIONBAR`/`CHAT`/`BOTH`/`OFF` 保留），Fabric 客户端实机截图确认“超级月亮”标题；新增 `/heliolune force solar_eclipse` 与 `/heliolune force lunar_eclipse` 两个管理员指令直接强制触发日全食/月全食（等价 `trigger ... force`）；全食零提示规则不变；更新 P6/P5 报告与 README；测试 33 项通过，双端构建成功。
- 2026-12-16（v0.13）：按用户要求事件通知支持逐事件标题/副标题/文本颜色（中英翻译键，数据包可覆盖 `subtitle`/`color`），血月加入可通知事件（日食/太阳食保持零提示且数据包受保护）；血月在月全食 u2–u3 窗口实时通知；Fabric 客户端日志验证 `Heliolune blood moon notification sent (mode=TITLE, players=1)`；更新 P5/P6 报告、FEATURES、RENDERING、RESEARCH、README 与 PLAN；测试 34 项通过，双端构建成功。
- 2026-12-16（v0.14）：修复日全食时太阳消失（`HelioluneSkyState` 全食判定与全食期太阳方向改用真实站心 `realSunDir`，重算 `sunAlt/sunAz`）；`MOON_INCLINATION_DEG` 5.145°→3.5°，100 年模拟日全食 0.98 次/年、月全食 1.01 次/年，日月同辉固定点约 0.45 次/年；Fabric 客户端日志 `Heliolune total solar eclipse visible (day=619.7519583, realSunAlt=60.13 deg, coverage=1.0)`；更新 P5/P6 报告、FEATURES、README；测试 35 项通过，双端构建成功。
- 2026-12-16（v0.15）：修复强制日全食在出生点看不到全食的问题——`/heliolune force solar_eclipse` 与 `trigger total_solar_eclipse` 对玩家源检测本地是否在可见全食（TOTAL、太阳高度>3°、全食时长>0），否则从全食带中心线选择本地最大食最接近全局食甚的可见点并传送到该点地表、视角朝向真实太阳、时钟设为当地最大食；非玩家源保持仅设时钟。默认 `sun_size_scale=40.0`、`moon_size_scale=80.0`（0.25–256）。Fabric 实机日志 `Heliolune total solar eclipse visible (day=118.48965625, realSunAlt=24.498129262539727 deg, coverage=1.0)`；更新 P5/P6 报告、FEATURES、README、P2/P3 配置表；测试 36 项通过，双端构建成功。
- 2026-12-16（v0.16）：按用户要求新增全食聊天快捷传送——日全食与血月全食窗口开始时主世界在线玩家各收到一次可点击安全传送坐标消息（悬停提示/下划线，`ClickEvent.RunCommand` 执行无权限命令 `/heliolune_eclipse_tp`）；服务端传送时二次校验全食窗口、维度、生存/冒险模式与安全落点（先加载区块、避免危险方块/流体/碰撞、检查世界边界），传送后清理摔落距离与乘坐状态；新增独立配置 `eclipse_warp_enabled=true`（热重载）；日食仍不发标题/动作栏通知、无预报，数据包仍不能覆盖日食 ID；Fabric 实机验证日志 `Heliolune eclipse warp used (...) / Heliolune eclipse warp prompt sent (...)`；测试 38 项通过，双端构建成功；更新 P5/P6 报告、FEATURES、RENDERING、RESEARCH、P3 报告、README 与 PLAN。
- 2026-12-16（v0.17）：按用户要求取消日全食真实观测带/站心依赖——日全食改为食日正午全局窗口（`floor(greatestDay)+0.5`，±0.01 天）；`MoonEventModel` 新增 `solarEclipseWindowCenter`/`totalSolarEclipseWindowCenter`/`isTotalSolarEclipseWindow` 并在 `evaluate` 使用；`HelioluneSkyState` 沿用原版视觉日月方向、窗口内 `coverage=1.0`、`moonRadiusRatio=max(1.02, actual)`、`solarMoonX/Y=0`；`HelioluneSkyRenderer.renderMoon` 仅在全食遮挡时跳过；`HelioluneGameplayService` 与 `SunMoonHarmonyService` 统一切换全局窗口，日月同辉取消当地地平线门槛；`HelioluneAdminCommand` 删除 `SolarViewpoint`/观测带传送/朝向逻辑，`findEventCenter` 与 `skipTargetDay` 使用正午窗口；`HelioluneEclipseWarp` 取消观测带视点与 `LunarViewpoint`，快捷传送目标改为世界出生点 `(0,0)` 附近 8 格安全落点（面向天空 -80°）；更新命令/配置/测试/文档与中英语言文件；Fabric 实机日志 `Heliolune total solar eclipse visible (day=118.50129427083333, sunAlt=89.99, coverage=1.0)` 与截图确认黑色日面+日冕；38 项测试通过，双端构建成功。

- 2026-12-16（v0.19）：日全食视觉窗口 `VISUAL_WINDOW_DAYS=0.03`（72 秒）、全食平台 `TOTALITY_PLATEAU_FRACTION=0.15`（约 10.8 秒）、月影路径 `PATH_ANGLE_DEG=20°`（右下进/左上出）、`SUN_EXTENT=3.2`；独立月亮 pass 用 `moon.png` 绘制日食月盘（类型 7），太阳 pass 不再画假黑盘，星星先于日月；日冕重写为盔状冕流+极区羽流+暗冕洞+红粉色球层；新增 `SolarEclipseTimeline` 处理客户端时钟回跳/强制跳时/完成闩锁，`force solar_eclipse`/`trigger total_solar_eclipse` 跳到 `visualStart(center)`、`skip` 到 `visualEnd+0.02`；修复 26.4 `DynamicGpuData` 复用统一矩阵导致的参数串帧（每次绘制复制 `Matrix4f`）；日月同辉视觉（buff 图标式太阳+右下银灰月）与 `HasEffect` 判定；语言文件删除重复事件键并按分组重排（各 87 键）；测试 49 项、双端构建通过。
- 2026-12-16（v0.18）：按用户反馈修复日全食“直接消失”与强制血月“快结束”——新增 `SolarEclipseVisual`（`at(phase, radiusRatio)` 返回 `SolarShadow(moonX, moonY, radiusRatio, coverage)`，全食平台 `TOTALITY_PLATEAU_FRACTION=0.45`，`MIN_RADIUS_RATIO=1.02`），窗口内偏食月牙→全食暗盘+日冕→复圆；`HelioluneSkyState` 用其动态参数并按 `coverage` 压暗天空/星点，`coverage>=0.999` 才记全食日志；`celestial.fsh` 太阳/月亮 pass 支持偏食月牙遮蔽与全食暗盘/日冕；月全食阴影改用地心 `sunVectorEr`/`moonVectorEr` 经 `toLocalSkyDirection` 计算（修正出生点站心几何把食甚误算为本影外/尾声的问题）；`HelioluneAdminCommand.findEventCenter` 对血月返回 `u2Day()`；新增 `SolarEclipseVisualTest` 2 项，全量 40 项测试通过；Fabric 实机日志 `Heliolune total solar eclipse visible (day=118.49548958333334, sunAlt=88.90157899559115 deg, coverage=0.9991091193264762)`，截图确认偏食月牙→全食暗盘+日冕→复圆；`mc_gradle build --offline` 双端成功（Fabric 3966227 字节、NeoForge 3965524 字节）。
- 2026-12-16（v0.20）：按用户反馈修复日食仍有的重复动画并让星星缓慢入场——`SolarEclipseTimeline` 改为按日食中心永久闩锁：删除 `BACKWARD_RESET_DAYS`/`LARGE_JUMP_DAYS`/`RESTART_LATEST_PHASE` 启发式，同一日食忽略全部回跳、暂停/卡顿修正与跨日再入，仅新中心或换世界重开；`HelioluneAdminCommand` 在食中/食后调用 `trigger solar_eclipse`/`force solar_eclipse` 时改为跳到下一次未开始日食；新增 `client/StarFadeEnvelope.java`（0.45→0.995 覆盖率目标、3 秒时间常数、0.1 秒最大步长），`HelioluneSkyState` 逐帧平滑星星亮度并在食后淡出；`SolarEclipseTimelineTest` 10 项、`StarFadeEnvelopeTest` 2 项，全量 55 项测试 0 失败，`mc_gradle build --offline` BUILD SUCCESSFUL（Fabric 3973106 字节 / NeoForge 3972403 字节）；Fabric 隐藏窗口压力实机在服务端卡顿 224606ms/4492 ticks behind 下同一日食仅一次 started/total visible/ended（day 118.48522916666667 → 118.49544791666666 → 118.53001041666667），验证后测试世界、脚本、备份已清理并恢复 Iris/options。

- 2026-12-16（v0.21）：按用户反馈排查“全食时刻感觉时间变慢、卡顿、区块加载慢，是否所有事件都有此问题”。确认没有刻意的时间倍率/暂停控制（仅管理员触发用 `ServerClockManager.setTotalTicks`，服务器配置无时间倍率项）；根因是服务端热路径重复天文计算：`HelioluneGameplayService.bloodMoonEclipseAt` 的缓存条件让 `nextLunarEclipse`（约 2.7–3.3 ms/次）在默认开通知的每 tick、每次刷怪、每村民每 tick 反复执行，`HelioluneEclipseWarp.tick` 每 tick 重算太阳/月亮食列表（日食日 `findSolarEclipses` 约 1.0–1.2 ms 且构建 64 点路径），全食白天放行刷怪放大调用量；修复为按事件/按日缓存（回拨仍刷新、月食搜索范围 `[dayKey-1, dayKey+2]` 覆盖跨日全食相位）、`BlockStateBaseMixin` 先判作物、`notifyPlayers` 惰性构造消息；新增 `HeliolunePerformanceCacheTest` 2 项，55 项测试 0 失败、双端构建成功（Fabric 3973324 / NeoForge 3972622 字节）；未在修复后做 Fabric 实机 TPS 复测。

- 2026-12-16（v0.22）：按用户反馈“月全食（血月）并不是月亮出来，而是太阳”修复——真实月全食食甚可落在任意钟点（探针：day 103.0117 午夜、280.6540 白天、457.4403 上午、1137.2825 清晨），视觉沿用原版太阳/月亮角度时白天强制血月显示太阳；`MoonEventModel` 新增 `lunarEclipseNightCenter(greatestDay)=floor(greatestDay+0.5)`、`lunarEclipseC1Day/U2Day/U3Day/C4Day`、`lunarEclipseGeometryDay`、`isLunarTotalWindow`，`evaluate` 搜索范围 `[calendarDay-2, calendarDay+3]` 并按 shifted 窗口判定；`HelioluneGameplayService`、`HelioluneEclipseWarp`、`HelioluneAdminCommand`（跳到锚定 U2、skip 到锚定 U3+0.01、下一次事件按 anchored U2 选择）与 `HelioluneSkyState`（每日月食列表缓存、去掉真实相位满月门槛、窗口内强制满月相位/照明 1.0、用锚定几何计算地心影偏移）统一使用锚定窗口；`MoonEventModelTest` 新增锚定检查（6 项）、全量 56 项测试 0 失败；Fabric 实机 day=281.0（`total_ticks=6738000`）日志 `sunAlt=-89.27..-85.70`、`moonAlt=+89.27..+85.70`、`shadowActive=true`、`umbra=2.6490687`、`penumbra=4.7120072`，截图确认红色血月；`mc_gradle build --offline` BUILD SUCCESSFUL（Fabric 3974086 字节 / NeoForge 3973384 字节）；测试世界、截图、临时钩子与备份已清理，Iris 与两端 options 已恢复。
