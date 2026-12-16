# Heliolune P6 验证报告 · 管理员命令、配置与数据包

> 日期：2026-12-16
> 状态：**P6 已完成（v1 范围）**（v0.17 全局日全食窗口、v0.18 动态日全食/血月 u2、v0.19 日全食视觉窗口±0.03 天/真实月盘/新日冕/时钟闩锁/语言重排；v0.20 日食永久闩锁/星星缓慢淡入收尾更新；v0.21 服务端事件/日食查询性能缓存修复；v0.22 月全食/血月锚定午夜全局窗口、命令改用 shifted U2/U3）
> 目标：Minecraft 26.4 · Fabric + NeoForge · Java 25

## 1. 范围与验收

按 `docs/FEATURES.md` §6 与 `docs/PLAN.md` P6 里程碑实现管理员命令、数据包 schema 与配置项；验收条件为**命令权限正确**、**无玩家侧全食预报**。硬约束保持不变：不新增物品/方块/实体/进度/自定义 GUI；日食事件（日全食、日偏食、日环食、全环食）**不发送标题/动作栏通知、无任何未来预报**；Apache-2.0；不初始化 Git。2026-12-16 用户后续调整：月亮事件（含月全食/血月）可以通知，且标题/副标题/颜色可按事件自定义；日食仍不发送标题/动作栏通知。**v0.16（2026-12-16）**：按用户要求新增全食聊天快捷传送——日全食与血月全食窗口开始时主世界在线玩家各收到一次带坐标的可点击聊天消息（顶层无权限命令 `/heliolune_eclipse_tp`，`eclipse_warp_enabled=true` 独立开关，服务端二次校验窗口/维度/模式/安全落点）；这是日食“无标题/动作栏通知与无预报”规则下唯一的聊天入口例外。 **v0.17（2026-12-16）**：按用户要求取消日全食真实观测带/站心依赖，日全食改为食日正午（`floor(greatestDay)+0.5`）±0.01 天全局窗口；`force solar_eclipse`/`trigger total_solar_eclipse` 只跳到窗口中心、不传送玩家；日月同辉取消当地地平线门槛；快捷传送目标改为世界出生点 `(0,0)` 附近安全落点。 **v0.18（2026-12-16）**：日全食窗口内支持动态偏食月牙→全食平台→复圆（`SolarEclipseVisual`），覆盖率驱动天空压暗；月全食阴影改地心统一几何；`blood_moon`/`lunar_eclipse`/`total_lunar_eclipse` 与 `force lunar_eclipse` 跳到全食开始 `u2Day()`。 **v0.19（2026-12-16）**：日全食视觉窗口 ±0.03 天（72 秒）、全食平台 15%（约 10.8 秒）、真实 `moon.png` 月盘经独立月亮 pass 沿 20° 路径移入/移出、太阳盘恒绘制、星辰先于日月、重写日冕；`SolarEclipseTimeline` 修复客户端时钟回跳造成的重复动画；`force solar_eclipse`/`trigger total_solar_eclipse` 跳到视觉窗口开始，`skip` 跳到窗口结束后 +0.02；`blood_moon` 事件显示名复用 `heliolune.event.blood_moon`、`total_solar_eclipse` 复用 `heliolune.solar_eclipse.total`；中英语言文件删除重复键并重排（各 87 键）。

## 2. 实现

| 文件 | 作用 |
|---|---|
| `common/src/main/java/github/yifei/heliolune/command/HelioluneAdminCommand.java` | `/heliolune` 命令树：`status`、`trigger <event> [force]`、`force solar_eclipse|lunar_eclipse`、`skip`、`reload`、`verify`、`help`、`debug sky|eclipse|band`；根节点要求权限等级 2（`Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER))`，即 `COMMANDS_GAMEMASTER`）。 |
| `common/src/main/java/github/yifei/heliolune/HelioluneEventPack.java` | 数据包 schema v1：读取 `data/<namespace>/heliolune/event/<name>.json`，支持可通知事件（6 个普通月亮事件与血月）的公告/副标题文本、显示名、标题颜色与通知开关覆盖；日食类事件 ID 一律忽略并记录警告。按 `MinecraftServer.getResourceManager()` 身份自动重载。 |
| `common/src/main/java/github/yifei/heliolune/HelioluneServerConfig.java` | 服务端配置扩展：`calendar_leap_rule=EVERY_4_YEARS|NONE`、`notifications_mode=TITLE|ACTIONBAR|CHAT|BOTH|OFF`（默认 `TITLE`，日食不进入该通知分支）、`notifications_enabled` 总开关；v0.16 新增 `eclipse_warp_enabled=true|false`（默认 true，独立控制全食聊天安全传送）；保留 P5 的全部 16 个键。 |
| `common/src/main/java/github/yifei/heliolune/gameplay/HelioluneEclipseWarp.java` | 全食快捷传送服务端逻辑：实时窗口判定（v0.17 日全食为全局正午窗口 `floor(greatestDay)+0.5` ±0.01 天；血月为 `u2Day..u3Day`）；目标点固定为世界出生点 `(0,0)` 附近的安全传送点（8 格半径搜索，仰角 `SKY_LOOK_PITCH=-80.0F`，不再解析观测带/可见经度带）；安全落点检查（加载区块、碰撞/流体/危险方块/世界边界/建筑高度）；每玩家每次全食一次可点击聊天消息（`ClickEvent.RunCommand("heliolune_eclipse_tp")` + 悬停 + 下划线 + 颜色）；`warp` 二次校验（配置、主世界、生存/冒险、实时全食窗口、安全落点）并清理摔落/乘坐状态；公开的 `teleportToSafePoint` 仍作为安全落点传送入口保留。 |
| `common/src/main/java/github/yifei/heliolune/command/HelioluneEclipseWarpCommand.java` | 顶层无权限命令 `/heliolune_eclipse_tp`（须玩家源）：执行 `HelioluneEclipseWarp.warp`，按状态给出成功或失败提示；不提供任何未来事件信息。v0.17 起传送目标为世界出生点附近安全点。 |
| `common/src/main/java/github/yifei/heliolune/astronomy/MoonEventModel.java` | 事件判定接收 `FictionalCalendar.LeapRule`（月边界与丰收月秋分换算随闰年规则变化），旧的单参重载保持默认规则；提供全球日全食窗口 `solarEclipseWindowCenter`/`totalSolarEclipseWindowCenter`/`isTotalSolarEclipseWindow`。 |
| `common/src/main/java/github/yifei/heliolune/astronomy/SolarEclipseVisual.java` | v0.18 新增、v0.19 扩展：日全食**视觉窗口**相位、月盘偏移与覆盖率（`VISUAL_WINDOW_DAYS=0.03`、`TOTALITY_PLATEAU_FRACTION=0.15`、`PATH_ANGLE_DEG=20.0`、`MIN_RADIUS_RATIO=1.02`、`TRIGGER_LEAD_DAYS=0.0002`，`visualStart/visualEnd`）；`SolarShadow at(phase, radiusRatio)` 两圆交面积 `overlap`。 |
| `common/src/main/java/github/yifei/heliolune/astronomy/SolarEclipseTimeline.java` | v0.19 新增、v0.20 重写：按日食中心永久闩锁的客户端视觉时间线（删除 `BACKWARD_RESET_DAYS`/`LARGE_JUMP_DAYS`/`RESTART_LATEST_PHASE`；同一日食忽略全部向后回跳、暂停/卡顿修正与跨日再入，只随向前时钟推进，`NaN` 无食日保持闩锁，仅新日食中心或切换世界重开；`phase>1+1e-9` 置 `finished`）。 |
| `common/src/main/java/github/yifei/heliolune/client/HelioluneSkyRenderer.java` | v0.19：`SUN_EXTENT=3.2`；太阳类型 4、普通月亮 5、日月同辉银月 6、日食真实月盘 7；`renderMoon` 在 `solarEclipseActive` 时以 `MOON_TEXTURE` 绘制真实月盘（半径=太阳盘半径×`solarMoonRadiusRatio`，偏移=`solarMoonX/Y`×太阳盘半径），`harmonyActive` 时在太阳右下绘制银月（相机屏幕轴右 1.15R/下 1.0R、半径 0.80R）；`drawBody` 每次复制 `Matrix4f` 快照以避开 26.4 `DynamicGpuData` 去重复用；`SkyRendererMixin` 星辰先于太阳/月亮绘制。 |
| `common/src/main/resources/assets/heliolune/shaders/core/celestial.fsh` | v0.19：太阳 pass 不再画假月盘，只画太阳盘与全食阶段的日冕（盔状冕流/极区羽流/暗冕洞/细弱射线/红粉色球层/日珥）；月亮 pass 区分普通相位月（type 5）、日月同辉银月（type 6，近全亮+深蓝暗边）、日食近黑月面（type 7，微地球反照+临边变暗、完全不透明）。 |
| `common/src/main/java/github/yifei/heliolune/gameplay/HelioluneGameplayService.java` | 按配置的闰年规则刷新每日事件状态；可通知事件（6 个普通月亮事件与血月）通知使用数据包覆盖文本/副标题/颜色与开关，支持原版 `/title` 标题栏（`ClientboundSetTitleTextPacket` + `ClientboundSetSubtitleTextPacket` + `ClientboundSetTitlesAnimationPacket`，10/70/20 ticks）、动作栏、聊天模式；血月在月全食 u2–u3 窗口动态通知，日食不进入通知分支；闰年规则热重载后立即失效当日缓存重算。 |
| `common/src/main/java/github/yifei/heliolune/Heliolune.java` | 命令注册入口：`HelioluneAdminCommand.register(...)`，v0.16 追加 `HelioluneEclipseWarpCommand.register(...)`。 |
| `common/src/main/resources/assets/heliolune/lang/zh_cn.json` / `en_us.json` | 全部 P6 命令文案与提示（帮助、状态、触发、跳过、重载、调试、未知事件、无服务端等）中英双语。 |

### 2.1 命令

| 子命令 | 行为 |
|---|---|
| `status` | 仅输出**当前**虚构日期/时间、月相、照明率、太阳活动与活跃事件；不列出未来日全食或月全食。玩家源可执行，非玩家控制台可执行；无服务端时优雅报错。 |
| `trigger <event> [force]` | 通过 `ServerClockManager.setTotalTicks` 把主世界时间跳到目标事件中心。日期型事件（`supermoon`、`micromoon`、`blue_moon`、`black_moon`、`harvest_moon`、`hunters_moon`、`full_moon`、`new_moon`）跳到满月/新月瞬间；`blood_moon`/`lunar_eclipse`/`total_lunar_eclipse` 跳到月全食全食开始 `u2Day()`（v0.18 起，便于看到完整全食阶段）；`total_solar_eclipse`/`solar_eclipse`（v0.17 全局正午窗口；v0.19）跳到视觉窗口开始 `SolarEclipseVisual.visualStart(MoonEventModel.solarEclipseWindowCenter(greatestDay))`（中心前 0.03 天+0.0002 天），不再传送到观测带、不调整玩家朝向；不再解析中心线可见视点。v0.20 起若本次日食视觉窗口已开始或结束（`fromDay >= visualStart(center)`），则改取下一次尚未开始的 TOTAL 日食并跳到其视觉窗口开始（`force` 同样），避免倒带重播。`force` 对非日食事件在当前活跃时回到本次目标时刻，否则同跳至下一次。事件别名兼容 `super_moon`、`micro_moon`、`solar_eclipse`、`lunar_eclipse`、`total_lunar_eclipse`。 |
| `force solar_eclipse` / `force lunar_eclipse` | 两个直接强制触发全食事件的快捷指令：分别等价于 `trigger total_solar_eclipse force` 与 `trigger blood_moon force`；v0.17 起 `force solar_eclipse` 不传送、不改视角；v0.19 起把主世界时间设到日全食视觉窗口开始（v0.19；v0.20 起若本次日食视觉已开始或结束则跳到下一次尚未开始的日食，避免回拨重播），玩家在任意位置（白天窗口）看到相同被遮太阳与日冕；`force lunar_eclipse` 跳到月全食全食开始 `u2Day()`（v0.18 起）。同为管理员权限等级 2，仅回复命令源，不向玩家广播。 |
| `skip` | 若当前存在活跃事件，跳到其结束后：日期型事件至下一日午夜，血月至全食结束 `u3` 后 0.01 天，日全食（v0.19）至 `SolarEclipseVisual.visualEnd(center)+0.02`（视觉窗口结束后）；无活跃事件时只回复管理员。 |
| `reload` | 重载 `heliolune-server.properties`、数据包列表与服务端资源管理器，再显式重载数据包事件覆盖；完成消息返回命令源。 |
| `verify` | 原有天文模型与食带几何自检（仅管理员，逐行输出给命令源）。 |
| `debug sky|eclipse|band` | 仅管理员/调试命令源输出：`sky` 输出日期/日月高度/月相/照明/距离；`eclipse` 输出当前日食/月食与下一食缓存信息；`band` 明确说明 P3 已按用户要求移除地面阴影带，不渲染。 |
| `help` | 管理员命令帮助（列出 `status`、`trigger <event>`、`force solar_eclipse|lunar_eclipse`、`skip`、`reload`、`verify`、`help`、`debug sky|eclipse|band`）。 |

- 不提供 `calendar`、`forecast`、`next` 等查询命令；所有 `/heliolune` 子命令（包括帮助）均要求权限等级 2，普通玩家无法调用，因此不存在玩家侧全食预报入口。
- **顶层无权限命令 `/heliolune_eclipse_tp`**（v0.16；v0.17 更新落点）：仅用于全食聊天坐标消息点击；必须由玩家执行，传送前在服务端再次校验 `eclipse_warp_enabled`、实时全食窗口、主世界维度、生存/冒险模式和安全落点；窗口外/创造/旁观/非主世界/无安全点均拒绝并提示回命令源，不暴露未来事件时间。v0.17 起落点固定为世界出生点 `(0,0)` 附近 8 格搜索的安全点（面向天空），不再依赖观测带；v0.19 起视觉窗口 ±0.03 天，但快捷传送仍只在 ±0.01 天玩法窗口内校验/生效。
- 所有调试/触发结果通过 `sendSuccess` 只发回命令源，不向其他玩家广播。
- `trigger` 属于管理员调试时间跳转，只在开发/测试/管理场景使用；它不改变天文模型的确定性。

### 2.2 配置

服务端配置路径：`config/heliolune-server.properties`（首次启动自动生成默认文件）。完整键（默认值）：

```properties
enabled=true
duration_seconds=60
gameplay_enabled=true
blood_moon_gameplay=true
sleep_blocked_by_blood_moon=true
crop_growth_enabled=true
breeding_enabled=true
low_gravity_enabled=true
blue_moon_luck_enabled=true
blue_moon_enchant_discount_enabled=true
notifications_enabled=true
monster_spawns_enabled=true
black_moon_spawn_enabled=true
full_moon_equipment_enabled=true
hunters_moon_xp_enabled=true
blue_moon_fishing_enabled=true
calendar_leap_rule=EVERY_4_YEARS
notifications_mode=TITLE
eclipse_warp_enabled=true
```

- `calendar_leap_rule`：`EVERY_4_YEARS`（默认，3000 年为闰年）或 `NONE`（固定 365 天）；非法值回退 `EVERY_4_YEARS`。它影响 `status`/`trigger`/事件判定与 `MoonEventModel` 月边界换算。
- `notifications_mode`：`TITLE`（默认，原版 `/title` 标题栏+副标题）、`ACTIONBAR`、`CHAT`、`BOTH`、`OFF`；不区分大小写，非法值回退 `TITLE`。它作用于 6 个普通月亮事件与血月；日食（太阳食）在代码路径上不进入任何通知分支。
- `eclipse_warp_enabled`（v0.16）：`true`（默认）/ `false`；独立于 `notifications_enabled`/`notifications_mode`，控制日全食（v0.17 玩法窗口 ±0.01 天，v0.19 视觉窗口 ±0.03 天）与血月全食窗口开始时是否向主世界在线玩家发送一次可点击的安全传送坐标聊天消息（目标为世界出生点 `(0,0)` 附近安全落点）；关闭后点击旧消息也会被服务端拒绝（`/heliolune reload` 立即生效）。
- 配置修改后可直接执行 `/heliolune reload` 热重载（无需重启）；旧配置文件中缺少的新键按默认值生效。
- 原先 P5 的 16 个玩法/效果键保持原义，由 `gameplay_enabled` 总控。

### 2.3 数据包 schema v1

文件路径：`data/<namespace>/heliolune/event/<name>.json`。示例（可通知事件 `supermoon`）：

```json
{
  "id": "heliolune:supermoon",
  "enabled": true,
  "display_name": "Super Moon",
  "announcement": "A supermoon rises tonight.",
  "subtitle": "The Moon is near perigee",
  "color": "#FFD76A"
}
```

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | string，可选 | 目标事件 ID，必须为 `heliolune:<event>`；省略时取 `<namespace>:<file-name>`。 |
| `enabled` | boolean，可选，默认 `true` | `false` 时抑制该可通知事件的提示（不影响事件判定与玩法）。 |
| `display_name` | string，可选 | 字面显示名，用于管理员 `status`/调试输出及事件提示的显示名。 |
| `announcement` | string，可选 | 字面通知标题文本，覆盖该事件的默认翻译文本（仅可通知事件）。 |
| `subtitle` | string，可选 | 字面副标题文本，覆盖默认的 `heliolune.event.<id>.subtitle` 翻译键（仅标题栏模式显示）。 |
| `color` | string/number，可选 | 标题与副标题文本颜色：`#RRGGBB`、`0xRRGGBB`、`RRGGBB` 或 0–0xFFFFFF 数字；非法值忽略并使用该事件默认颜色。 |

- 可自定义的可通知事件：`supermoon`、`micromoon`、`blue_moon`、`black_moon`、`harvest_moon`、`hunters_moon`、`blood_moon`（`lunar_eclipse`/`total_lunar_eclipse` 作为血月别名归一到 `blood_moon`）。
- 受保护的日食 ID：`total_solar_eclipse`、`solar_eclipse`、`annular_solar_eclipse`、`hybrid_solar_eclipse`、`partial_solar_eclipse`。任何针对这些 ID 的文件都会被忽略并输出警告（`solar eclipse events are never announced or overridable`），数据包无法为日食添加公告或覆盖其行为；血月属于可通知事件。
- 其他未知 ID 或非 `heliolune` 命名空间文件会被忽略并记录警告；非法 JSON 记录警告后跳过；同一事件多个文件覆盖时后者生效。
- 数据包在服务器启动、`/reload` 或 `/heliolune reload` 后重新加载；日志：`Heliolune data pack event overrides loaded (count=..., ids=...)`。
- Minecraft 26.4 数据包格式为 **129**；`pack.mcmeta` 对 >81 的版本必须同时写 `min_format` 与 `max_format`（例如 `"pack": {"min_format": 129, "max_format": 129, "description": "..."}`），只写旧字段 `pack_format` 会产生缺失字段警告。
- **v1 限制**：当前数据包仅支持覆盖可通知事件（6 个普通月亮事件与血月）的通知开关、标题文本、副标题文本、标题颜色与显示名；`docs/PLAN.md` §6 规划的触发权重/效果参数覆盖与全新自定义事件定义尚未实现，确定性天文模型与 P5 玩法数值不受数据包影响。日食事件在任何数据包下都不发送标题/动作栏通知且不可覆盖；v0.16 的全食安全传送聊天消息由服务端 `eclipse_warp_enabled` 控制，不受数据包影响。 v0.17 的全局正午窗口与快捷传送目标为出生点安全点，不改变数据包保护规则；v0.19 的视觉窗口、时钟闩锁与语言重排不改变任何数据包覆盖/保护规则。

### 2.4 事件通知定制（v0.13，2026-12-16）

- 通知对象：6 个普通月亮事件（`supermoon`、`micromoon`、`blue_moon`、`black_moon`、`harvest_moon`、`hunters_moon`）与**血月**（`blood_moon`；数据包文件可用别名 `lunar_eclipse`/`total_lunar_eclipse`，内部归一为 `blood_moon`）。**日食**（`total_solar_eclipse`、`solar_eclipse`、`annular_solar_eclipse`、`hybrid_solar_eclipse`、`partial_solar_eclipse`）不进入通知分支且数据包不可覆盖。
- 标题通知：发送原版 `/title` 同款数据包序列 `ClientboundSetTitlesAnimationPacket(10, 70, 20)` → `ClientboundSetSubtitleTextPacket` → `ClientboundSetTitleTextPacket`；标题与副标题使用同一个逐事件文本颜色。`notifications_mode` 支持 `TITLE`（默认）、`ACTIONBAR`、`CHAT`、`BOTH`、`OFF`，非法值回退 `TITLE`；`OFF` 时所有事件通知均关闭（含血月），但事件与玩法仍生效。
- 默认标题/副标题翻译键（中英双语）：`heliolune.event.<id>` / `heliolune.event.<id>.subtitle`；默认颜色：超级月亮 `0xFFD76A`、微月 `0xC9D6E8`、蓝月 `0x7FB6FF`、黑月 `0x8E8E9E`、丰收月 `0xFFA94D`、猎户月 `0xFF8C5A`、血月 `0xD0342C`。
- 血月：在月全食全食阶段（`u2Day`–`u3Day`）内对主世界在线玩家每玩家每次月食通知 1 次（`GameplayService.notifyBloodMoon`），不做提前预报，不发送通知音效/Boss 栏/进度；服务端日志 `Heliolune blood moon notification sent (mode=..., players=...)`。进入月食窗口前/离开窗口后不发送血月提示。
- 数据包字段扩展：`subtitle`（可选 string，字面副标题）、`color`（可选 string/number，支持 `#RRGGBB`、`0xRRGGBB`、`RRGGBB` 或 0–0xFFFFFF 数字；非法值忽略并保留默认）；`announcement`/`subtitle` 在 `TITLE` 模式下分别作为标题/副标题，`ACTIONBAR`/`CHAT`/`BOTH` 仍只使用标题文本（聊天模式为“标题 副标题”）。
- 验证：Fabric 客户端日志确认血月 `u2–u3` 窗口输出 `Heliolune blood moon notification sent (mode=TITLE, players=1)`；超级月亮标题截图已验证同一 `sendTitle` 发送路径；桌面遮挡导致本次未取得血月标题截图。

## 3. 测试与构建

- 新增/扩展单元测试 `common/src/test/java/github/yifei/heliolune/HelioluneCommandTest.java`，共 11 项：
  1. 命令树包含 8 个 `/heliolune` 子命令（`status`/`trigger`/`force`/`skip`/`reload`/`verify`/`help`/`debug`）、`force` 的 `solar_eclipse`/`lunar_eclipse` 子节点、`debug` 的 `sky/eclipse/band` 子节点，以及顶层无权限命令 `heliolune_eclipse_tp`；
  2. 根命令权限等级要求 `COMMANDS_GAMEMASTER`，`NO_PERMISSIONS` 被拒绝；
  3. 无服务端时 `status` 优雅失败；
  4. `trigger`/`skip` 使用的是确定性天文模型（首个超月 day 14、`fullMoonInstant`、首次月全食/日全食与 `skipTargetDay` 边界）；
  5. 配置解析默认值（`EVERY_4_YEARS`、`TITLE`）与非法值回退；
  6. 事件通知逐事件颜色与副标题（血月默认色 `0xD0342C`、`parseColor` 解析 `#RRGGBB`/`0xRRGGBB`/`RRGGBB`、副标题非空、可通知集合含 `blood_moon`、日食保护集合不含血月）；
  7. `verify` 中英文本地化；
  8. `help` 中英文本地化并包含命令列表。
  9. `forceSolarEclipseUsesGlobalNoonWindow`：`force solar_eclipse`/`total_solar_eclipse` 使用食日正午全局窗口（`floor(greatestDay)+0.5`），窗口中心被 `isTotalSolarEclipseWindow` 判为 true、窗口外 false，`findEventCenter`/`skipTargetDay` 对应中心与中心+0.02 天；不再有传送到观测带/朝向逻辑；
  10. `eclipseWarpChatMessageHasClickableCommandAndHover`：全食聊天消息带 `ClickEvent.RunCommand("heliolune_eclipse_tp")`、悬停文本、颜色与下划线；
  11. `globalTotalSolarEclipseWindowsAreAnchoredAtNoon`：所有 `TOTAL` 日食的窗口中心均等于其 `floor(greatestDay)+0.5`、正午处 `MoonEventModel.evaluate` 判定为日全食、无日食日窗口中心返回 `NaN`。
- `mc_gradle :common:test --offline`：通过（v0.21 当前全量为 **55 项** 0 失败（新增 `HeliolunePerformanceCacheTest` 2 项）：`HelioluneCommandTest` 11、`HelioluneAstronomyTest` 13、`MoonEventModelTest` 5、`SolarEclipseTimelineTest` 10、`SolarEclipseVisualTest` 3、`HelioluneClientConfigTest` 1、`HelioluneShaderPacksTest` 3、`StarFadeEnvelopeTest` 2、`SunMoonHarmonyTest` 5）；`HelioluneCommandTest` 覆盖强制日全食在视觉已开始时跳到下一次日食、skip 断言为 `visualEnd(solarCenter)+0.02`；`SolarEclipseTimelineTest` 覆盖暂停/卡顿大回跳、窗口中点回跳到开头不重播、跨无食日再入闩锁、新中心重开、同食前跳与无食日 inactive；`SolarEclipseVisualTest` 覆盖 72 秒窗口/15% 平台/20° 倾斜路径/覆盖率单调性；`StarFadeEnvelopeTest` 覆盖星星渐入与食后缓退。
- `mc_gradle build --offline`：v0.21 最终构建 BUILD SUCCESSFUL（17 tasks；Fabric `heliolune-fabric-0.1.0-SNAPSHOT.jar` 3973324 字节、NeoForge `heliolune-neoforge-0.1.0-SNAPSHOT.jar` 3972622 字节；v0.20 历史构建 3973106/3972403 字节），`mc_gradle :common:test --offline` 53 项 0 失败；历史记录：v0.19 构建 3971976/3971273 字节，v0.17 构建 3963470/3962767 字节，v0.18 构建 3966227/3965524 字节。
- 产物：`fabric/build/libs/heliolune-fabric-0.1.0-SNAPSHOT.jar`、`neoforge/build/libs/heliolune-neoforge-0.1.0-SNAPSHOT.jar`。

## 4. 实机验证

### 4.1 Fabric 客户端

- `:fabric:runClient --offline --args=--quickPlaySingleplayer P6Test --username HelioTester` 成功进入世界，无崩溃；日志：
  - `Heliolune server config loaded (enabled=true, durationSeconds=60, gameplayEnabled=true, leapRule=EVERY_4_YEARS, notificationsMode=TITLE)`
  - 命令树注册正常。曾发现使用 Brigadier `StringArgumentType` 会在 Fabric Command API v2 校验处报 `Invalid argument type: string()`；已改为 Minecraft 原生 `net.minecraft.commands.arguments.StringArgument.word()`，之后启动通过。
- 标题栏通知补充验证（v0.12，2026-12-16）：使用临时世界 `P7TitleTest`（day 14.5 超级月亮，生存模式），Fabric 客户端日志输出 `Heliolune moon events active (day=14, events=[heliolune.event.supermoon])`，截图确认屏幕中央出现原版 `/title` 样式的大标题“**超级月亮**”；当时血月/日全食均不通知（v0.13 起血月改为可通知，日食仍不通知）。测试后已删除临时世界与截图。
- 血月标题通知验证（v0.13，2026-12-16）：使用临时世界 `P5BloodTitle`（月全食日，overworld 时钟置于 u2 前约 30 秒），Fabric 客户端日志输出 `Heliolune blood moon notification sent (mode=TITLE, players=1)`；桌面遮挡导致捕获帧未包含 Minecraft 窗口，未取得血月标题截图，但日志确认发送分支在 u2–u3 窗口命中，且与已截图验证的超级月亮共用同一 `sendTitle` 路径（10/70/20 ticks，标题+副标题+颜色）。
- 强制日全食传送验证（v0.15，2026-12-16；v0.17 起改用于历史对照，不再有传送）：使用临时世界 `ForceEclipseTest` 与 `load` 函数 `execute as @a at @s run heliolune force solar_eclipse`，Fabric 客户端日志输出 `Heliolune total solar eclipse visible (day=118.48965625, realSunAlt=24.498129262539727 deg, coverage=1.0)`；同时确认日志 `Heliolune server config loaded (... eclipseWarpEnabled=true)` 与客户端尺寸 `sunScale=40.0, moonScale=80.0`。
- 全食聊天安全传送验证（v0.16，2026-12-16；v0.17 起目标改为出生点附近安全点，以下日志为历史观测带目标）：使用临时世界 `WarpEclipseTest`（生存模式）与数据包 `load` 函数依次执行 `execute as @a at @s run heliolune force solar_eclipse` 与 `execute as @a at @s run heliolune_eclipse_tp`；Fabric 日志输出：
  - `Heliolune server config loaded (enabled=true, durationSeconds=60, gameplayEnabled=true, leapRule=EVERY_4_YEARS, notificationsMode=TITLE, eclipseWarpEnabled=true)`
  - `Heliolune eclipse warp target resolved (type=solar, day=118.491092126951, x=-59610, y=73, z=-20615)`
  - `Heliolune eclipse warp used (player=HelioTester, type=solar, day=118.491092126951, x=-59610, y=73, z=-20615)`
  - `Heliolune total solar eclipse visible (day=118.48963541666667, realSunAlt=24.495056131343 deg, coverage=1.0)`
  - `Heliolune eclipse warp prompt sent (type=solar, day=118.491092126951, x=-59610, y=73, z=-20615, players=1)`
  - 客户端聊天收到 `日全食进行中！点击这里传送到安全观测点：-59610, 73, -20615`；未用鼠标实际点击（点击事件与命令行为由单元测试覆盖）。资料来源：`docs/P5-REPORT.md` §9。

- 全局日全食与正午窗口验证（v0.17，2026-12-16）：使用临时世界 `GlobalEclipseTest`（`world_clocks.dat` overworld `total_ticks=2838000` 即 day=118.5，出生点 `(0,146,0)` 向上看，Iris 临时关闭、`pauseOnLostFocus:false`）；Fabric 客户端日志：
  - `Heliolune server config loaded (enabled=true, durationSeconds=60, gameplayEnabled=true, leapRule=EVERY_4_YEARS, notificationsMode=TITLE, eclipseWarpEnabled=true)`
  - `Heliolune sun-moon harmony active (next total solar eclipse day=118.491092126951)`
  - `Heliolune celestial shader active (quality=HIGH, sunScale=40.0, moonScale=80.0)`
  - `Heliolune sky state active (day=118.501294..., phase=NEW_MOON, sunAlt=89.99, moonAlt=89.99, ...)`
  - **`Heliolune total solar eclipse visible (day=118.50129427083333, sunAlt=89.99, coverage=1.0)`**
  - 截图帧 `gex-0.png`（临时抓帧已清理）可见屏幕中央黑色太阳圆盘与明亮日冕环；随后窗口结束恢复正常太阳。确认任意位置（出生点、正午）日全食全局渲染生效，不依赖观测带。数据包自动 `force solar_eclipse` 尝试因 `load`/`tick` 函数在玩家加入前/单机失焦暂停未触发，未作为有效证据；最终以直设 `world_clocks.dat` 的 `total_ticks=2838000` 验证。资料来源：`docs/P5-REPORT.md` §10。
- 动态日全食与地心月食几何验证（v0.18，2026-12-16）：临时世界 `GlobalEclipseTest` 的 `world_clocks.dat` overworld `total_ticks=2837770`（day=118.49041666666666，窗口开始前），出生点 `(0,146,0)` 抬头 `pitch=-90`，Iris 临时关闭、`pauseOnLostFocus:false`；Fabric 客户端日志：
  - `Heliolune celestial shader active (quality=HIGH, sunScale=40.0, moonScale=80.0)`
  - `Heliolune sun-moon harmony granted to HelioTester for 1200 ticks (total solar eclipse day=118.491092126951)`
  - `Heliolune eclipse warp target resolved (type=solar, day=118.5, x=0, y=146, z=0)`
  - `Heliolune total solar eclipse visible (day=118.49548958333334, sunAlt=88.90157899559115 deg, coverage=0.9991193264762)`（19:24:09，进入世界为 19:24:04 day=118.4906875，约 5 秒后才达到全食阈值，符合偏食→全食动态过程）
  - 抓帧 `dyn-30/34/37/40`：蓝天太阳被月盘逐渐遮成月牙（偏食），随后暗天空+黑色日面+明亮日冕（全食），确认“动态被覆盖”而非瞬间消失；测试临时文件已清理。血月 geocentric 修复以模型探针验证（出生点本影影距由 2.67R 修正为 0.363R，食甚落入本影内），`force lunar_eclipse` 目标由 `u2Day()` 单测断言覆盖；未另行执行血月客户端截图验证。

### 4.2 Fabric 专用服务器 + RCON（命令实测）

使用临时 `P6Server` 世界与临时 RCON 配置执行管理员命令（测试后已恢复 `server.properties` 并删除测试世界）：

| 命令 | 结果 |
|---|---|
| `heliolune status` | `Heliolune status: 3000-01-01 (day 0.2526, 06:03) ... Active events: none`；仅显示当前状态，未泄漏未来全食。 |
| `heliolune debug sky` | 输出日期、太阳高度、月亮高度、月相、照明率与月距，数值正常。 |
| `heliolune debug eclipse` | 正常输出日食/月食缓存与活跃状态。 |
| `heliolune debug band` | 正常输出（说明地面阴影带已移除）。 |
| `heliolune trigger supermoon` | 时间设为 day 14.4858（3000-01-15）；随后 `status` 显示活跃事件 `Test Supermoon`（数据包 `display_name` 生效）。 |
| `heliolune skip` | 跳到 day 15.0000（事件结束后的下一日午夜）。 |
| `heliolune trigger blood_moon` | 时间设为 day 103.0082（3000-04-13）；`status` 显示 Blood Moon，`debug eclipse` 显示 `total lunar active=yes (u2..u3=102.9738..103.0425)`。 |
| `heliolune trigger total_solar_eclipse` | v0.12 当时时间设为 day 619.7500（3001-09-11）；v0.14 倾角调整后最大食为 day 619.7523，当前模型首个日全食 day 118.4911。v0.17 起命令设到食日正午全局窗口中心（`floor(greatestDay)+0.5`），不再设到最大食时刻、不传送玩家；`status`/`debug eclipse` 语义仍显示活跃日全食。 |
| `heliolune force solar_eclipse` / `heliolune force lunar_eclipse` | 两个快捷强制触发指令由同一 `trigger(..., true)` 路径实现（权限等级 2）；v0.17 起 `force solar_eclipse` 不传送，v0.19 起时间设到日全食视觉窗口开始 `visualStart(center)`（任意位置均可看到 72 秒完整过程），v0.20 起若本次日食视觉已开始/结束则跳到下一次尚未开始的日食（避免回拨重播）；`force lunar_eclipse` 跳到月全食全食开始 `u2Day()`（v0.18 起）；未单独执行 RCON 命令实测。 |
| `heliolune trigger rainbow` | 返回 `Unknown event 'rainbow'. Supported events: ...`。 |
| `heliolune reload` | 成功重载配置与数据包。测试数据包 `heliop6` 加载日志：`Heliolune data pack event overrides loaded (count=2, ids=[supermoon, black_moon])`；当时受保护的 `blood_moon.json` 被忽略并警告 `Ignoring Heliolune event file heliolune:heliolune/event/blood_moon.json: total eclipse events are never announced or overridable`（v0.10 记录；v0.13 起血月改为可通知并可被数据包覆盖，仅日食 ID 受保护）。测试包因使用旧 `pack_format:129` 触发过 26.4 的 `min_format/max_format` 警告（格式示例已在本报告 §2.3 更正）。 |
| `stop` | 专用服务器正常停止。 |

### 4.3 NeoForge 客户端

- `:neoforge:runClient --offline --args=--quickPlaySingleplayer P6Test --username HelioTester` 成功进入世界，无崩溃；日志：
  - `Heliolune server config loaded (enabled=true, durationSeconds=60, gameplayEnabled=true, leapRule=EVERY_4_YEARS, notificationsMode=TITLE)`
  - 命令树注册与共享 `common` 玩法/Mixin 启动正常（30 秒后超时终止）。

### 4.4 验证后清理

- 已恢复临时 RCON 修改的 `fabric/run/server.properties`（`enable-rcon=false`、`level-name=world`、`pause-when-empty-seconds=60`、`server-port=25575` 等）。
- 已删除 `fabric/run/P6Server`、`fabric/run/saves/P6Test`、`neoforge/run/saves/P6Test`、`fabric/run/saves/P7TitleTest`、`fabric/run/saves/P5BloodTitle`、`fabric/run/saves/ForceEclipseTest`、`fabric/run/saves/WarpEclipseTest` 及 `.tmp` 中 P6/P7/P5 测试脚本/截图/备份。 v0.17 另删除 `fabric/run/saves/GlobalEclipseTest` 以及 `.tmp/gex-*.png`、`.tmp/capture-sunfix.ps1`、`.tmp/iris.properties.gexbak`、`.tmp/options.txt.gexbak`。 v0.18 测试后已删除 `fabric/run/saves/GlobalEclipseTest`、`.tmp/dyn-*.jpg`、`.tmp/dyn-montage.jpg`、`.tmp/test-0.*`、`.tmp/capture-dyn.ps1`，并恢复 `fabric/run/config/iris.properties`（`enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`）与两端 `options.txt`（`pauseOnLostFocus:true`）。 v0.19 测试后已删除 `fabric/run/saves/V19EclipseTest`、截图 `v19-p-*.png`、`.tmp/v19-*`、`.tmp/capture-v19.ps1`、`.tmp/hide-v19.ps1`、`.tmp/iris.properties.v19bak`、`.tmp/options.txt.v19bak`，并恢复 Iris 与两端 `options.txt`（`fullscreen:false`、`pauseOnLostFocus:true`）；临时抓帧钩子（`HelioluneFabricClient`）与 `SunMoonHarmonyService` 调试日志已移除。
- `fabric/run/config/iris.properties` 保持 `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`；两端 `options.txt` 的 `pauseOnLostFocus:true` 已确认。

## 5. 已知限制与后续

1. 数据包 v1 只覆盖可通知事件（含血月）的通知开关/标题/副标题/颜色/显示名，尚未实现触发权重、效果参数与全新自定义事件定义；详见 §2.3。
2. `/heliolune trigger`/`skip` 直接移动主世界时间，会影响玩家当前昼夜与已有玩法状态；只应在管理/调试/测试时使用。
3. `status` 的“活跃事件”来自当前日期/时段判定；未来全食不展示给任何玩家侧命令，管理员可用 `debug eclipse` 查看缓存信息。
4. 命令权限等级 2 使用 Architectury 的 `Permissions.COMMANDS_GAMEMASTER`（等价原版管理员命令权限）；普通玩家无法看到或执行 `/heliolune`。
5. 数据包修改的文本是字面字符串，不参与本地化；未写 `announcement`/`subtitle` 时仍使用内置中英翻译键；副标题主要在 `TITLE` 模式显示（`ACTIONBAR`/`CHAT`/`BOTH` 仅使用标题文本，聊天为“标题 副标题”）。
6. `events.style`、时间膨胀等 PLAN/FEATURES 中的其他配置项尚未实现，当前实际可用配置以 §2.2 为准。
7. P7 已完成基础光影模式与 NATIVE 桥接（见 `docs/P7-REPORT.md`）；其余 T1/T2 光影包、Oculus 实包、光影包内自定义日月/日食桥接维度与定量性能基准留待后续。
8. 全食聊天安全传送依赖当前世界已加载区块生成/加载地表；v0.17 起目标固定为世界出生点 `(0,0)` 附近 8 格搜索的安全传送点（加载区块、碰撞/流体/危险方块/世界边界/建筑高度校验，优先目标列、失败就近搜索），不再依赖全食带/血月可见带；若出生点附近找不到安全块则提示失败，传送只对主世界生存/冒险玩家生效，窗口结束后旧消息点击会被拒绝；未进行鼠标真实点击的实机验证（消息点击命令由单元测试验证）。
9. v0.17 按用户要求把日全食改为全局正午窗口（`floor(greatestDay)+0.5` ±0.01 天），这是对真实局地全食带的有意简化：玩法/渲染不再按玩家坐标区分全食可见范围，管理员 `debug`/`verify` 仍可查看 Local/中心线天文模型；该口径与真实天象（局地全食带随时间移动）不同，文档与配置均以全局窗口为准。
10. v0.18 起日全食窗口内的偏食→全食→复圆与 `coverage` 是程序化近似（`SolarEclipseVisual` 的 15% 全食平台与圆盘交面积，v0.19 扩为 ±0.03 天/72 秒、20° 倾斜真实月面月盘），并非严格按真实 C1–C4 接触时刻逐帧复现；月全食阴影改用**地心统一几何**后，所有主世界位置在同一 `u2..u3` 时段看到一致的全食铜红月亮（不再按玩家站心位置变化），这是为修正站心几何导致部分位置食甚看不到本影而做的统一简化。

11. v0.19 的日全食视觉窗口（±0.03 天，72 秒）与全食平台（15%，约 10.8 秒）是程序化近似，并非严格按真实 C1–C4 接触时刻；日冕为程序化噪声/函数叠加（盔状冕流/极区羽流/暗冕洞/红粉色球层/日珥），贝利珠/钻石环与真实太阳活动周期形态仍留待后续；`SolarEclipseTimeline` 仅稳定客户端视觉推进，玩法/日月同辉/快捷传送窗口仍为 ±0.01 天。

## 6. v0.19 验证补充（2026-12-16）

- 实机（Fabric 26.4，隐藏窗口 framebuffer 抓帧，1600×900，Iris 临时关闭，`pauseOnLostFocus=false`，测试世界 `V19EclipseTest` 从 `fabric/run/world` 复制，`world_clocks.dat` overworld `total_ticks=2837760` 即 day=118.49，出生点 `(0,146,0)` 抬头 `pitch=-90`）：
  - 20:32:19 `Heliolune solar eclipse visual started (day=118.49034375, coverage=0.7494137772799718, moonOffset=0.14575776040845628,-0.4004661554325106)` → 20:32:25 `Heliolune total solar eclipse visible (day=118.49544791666666, sunAlt=88.89147031561973 deg, coverage=0.9990075099111867)` → `Heliolune sun-moon harmony granted to HelioTester for 1200 ticks (total solar eclipse day=118.491092126951)`、`Heliolune sun-moon harmony sky visual active (day=118.49591666666666)`；此前 20:19–20:30 的两次长时验证同样出现 `sky visual active`（end day=118.53002083333334）。
  - 截图：`v19-p-093/070/045/020.png`（偏食月牙，真实月面）、`v19-p-000.png`（近黑真实月面+柔和日冕+红粉色球层，星辰只在盘外）、`v19-p-020p/045p/070p/093p.png`（复圆）、`v19-p-108p/125p.png`（日食窗口后太阳右下银灰伴月，与 buff 图标构图一致）；已删除。
  - 期间客户端时钟因服务端修正/滞后出现回跳，`SolarEclipseTimeline` 修复后同一窗口只出现一次 started/ended；服务器 `Can't keep up! Running 184447ms or 3688 ticks behind` 属隐藏窗口/抓帧环境性能问题，不影响最终可见窗口验证。
  - 测试环境清理与配置恢复见 §4.4；最终 49 项测试 0 失败、双端构建见 §3。

## 7. v0.20 验证补充（2026-12-16）

- 用户反馈（m11375）：日食仍存在重复播放动画；星星入场需缓慢淡入而非瞬间出现。
- 修复：`SolarEclipseTimeline` 按日食中心永久闩锁（同一日食忽略全部回跳/暂停修正/跨日再入，仅新中心或换世界重开）；`HelioluneAdminCommand.findEventCenter` 在本次视觉窗口已开始时取下一次 TOTAL 日食，`trigger/force solar_eclipse` 跳到其视觉窗口开始；新增 `StarFadeEnvelope`（0.45→0.995 覆盖率目标、3 秒时间常数、最大步长 0.1 秒）由 `HelioluneSkyState` 逐帧驱动星星淡入/食后淡出。
- 验证：`mc_gradle :common:test --offline` 53 项 0 失败（`SolarEclipseTimelineTest` 10 项、`StarFadeEnvelopeTest` 2 项、`HelioluneCommandTest` 11 项含更新后的强制触发跳转到下一次日食断言）；`mc_gradle build --offline` BUILD SUCCESSFUL（17 tasks；Fabric 3973106 字节 / NeoForge 3972403 字节）。**Fabric 隐藏窗口实机压力验证**（`V20EclipseTest`，`total_ticks=2837640` 即 day=118.485，Iris 临时关闭、`pauseOnLostFocus:false`）：20:58:31 `Heliolune solar eclipse visual started (day=118.48522916666667, coverage=0.5046300245783406)` → 20:58:43 `Heliolune total solar eclipse visible (day=118.49544791666666, sunAlt=88.89147031561973 deg, coverage=0.9990075099111867)` → 21:02:22 服务端 `Can't keep up! ... Running 224606ms or 4492 ticks behind` → 21:02:36 `Heliolune solar eclipse visual ended (day=118.53001041666667, coverage=0.0)`，全场仅一次 started / total visible / ended；21:01:49 服务端追赶后仅一次 `sun-moon harmony granted ... 1200 ticks` 与 `eclipse warp prompt sent (type=solar, day=118.5, x=0, y=146, z=0, players=1)`。验证后已删除 `V20EclipseTest`、隐藏脚本与备份，恢复 Iris（`enableShaders=true`/`shaderPack=ComplementaryUnbound_r5.10.1.zip`）与两端 `options.txt`（`pauseOnLostFocus:true`）；`.tmp` 仅剩三个参考缓存、两端 `saves` 为空、无 `.git`。
- 限制：v0.20 的“force 跳到下一次日食”意味着食中/食后强制触发要等到下一次日食（约 372 天后）才能看到新的完整动画；这是为避免同一次日食倒带重播而做的语义取舍。星星缓慢淡入依赖客户端帧时间差（上限 0.1 秒），极端卡顿下仍保持单调平滑。

## 8. v0.21 性能修复验证（2026-12-16）

- 背景：用户反馈全食时感觉时间流速变慢、卡顿、区块加载慢并询问是否所有事件均受影响。确认代码无时间倍率/tick rate 修改（仅管理员触发跳时），问题为服务端热路径重复搜索：`bloodMoonEclipseAt` 每次调用重跑 900 天月食搜索（每 tick/每刷怪/每村民；影响平时及所有月亮事件），`HelioluneEclipseWarp.tick` 每 tick 重算日月食列表，随机刻非作物也做停长判定，warp 点击消息每 tick 构造；全食白天放行刷怪（G02）放大这些开销。
- 修复：`HelioluneGameplayService` 按事件缓存下一月食并支持回拨刷新；`HelioluneEclipseWarp` 按日缓存日食/月食列表、月食范围 `[dayKey-1.0, dayKey+2.0]`、warp 消息惰性构造；`BlockStateBaseMixin` 先判作物。新增 `HeliolunePerformanceCacheTest` 2 项。
- 验证：`mc_gradle :common:test --offline` 55 项 0 失败；`mc_gradle build --offline` BUILD SUCCESSFUL（17 tasks，Fabric 3973324 字节 / NeoForge 3972622 字节）。未在修复后执行实时客户端 TPS 复测；测试世界/临时基准与脚本均已清理，`.tmp` 仅剩参考缓存，Iris 与两端 options 已恢复最终配置，无 `.git`。

## 9. v0.22 月全食（血月）午夜锚定（2026-12-16）

- 根因：月全食真实食甚可在任意钟点（day 280.6540 为白天），强制血月显示太阳；改为最近午夜（`floor(greatestDay+0.5)`）全局窗口，shifted C1–C4/U2–U3 时长不变。
- 命令：`trigger blood_moon`/`lunar_eclipse`/`total_lunar_eclipse`、`force lunar_eclipse` 跳到锚定 U2；从 `fromDay` 选择下一次月全食按 `shiftedU2 > fromDay`；`skip` 到锚定 U3+0.01 天；`debug eclipse` 打印锚定 U2/U3。
- 验证：`HelioluneCommandTest` 更新/增加“白天真实食甚之后仍选中当天午夜锚定 U2”的断言；全量 56 项测试 0 失败；`mc_gradle build --offline` BUILD SUCCESSFUL（Fabric 3974086 字节 / NeoForge 3973384 字节）；Fabric 实机 day=281.0 红月日志/截图（见 P5-REPORT §15）；测试世界与临时文件已清理，配置已恢复，无 `.git`。
