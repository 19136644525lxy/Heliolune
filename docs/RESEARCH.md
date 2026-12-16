# 调研与参考来源

> 核实日期：2026-12-15。竞品数据来自 Modrinth 页面与 API；版本信息来自 Fabric 元数据、Architectury 文档与 Modrinth API。

## 1. 竞品格局

| 模组 | 加载器 | 支持版本 | 覆盖内容 | 许可 | 下载量 |
|---|---|---|---|---|---|
| [Enhanced Celestials](https://modrinth.com/mod/enhanced-celestials) | Fabric/Forge/NeoForge/Quilt | 1.19.2–1.21.1 | 血月/蓝月/丰收月/超级月亮，玩法与着色 | LGPL-3.0 | 约 260 万 |
| [Enhanced Celestials 2: Default Lunar Events](https://modrinth.com/mod/enhanced-celestials-2-default-lunar-events) + [Core](https://modrinth.com/mod/enhanced-celestials-2-core) | Fabric/Forge/NeoForge | 1.20.1、1.21.1、26.1.2、26.2、26.3 | 重写版，数据包驱动事件；Core 是库；依赖 Data Anchor 与 CorgiLib | ARR | 约 9.7 万 |
| [EC2: Shader Support](https://modrinth.com/mod/enhanced-celestials-2-shader-support) | Fabric/Forge/NeoForge（客户端） | 1.20.1–26.3 | Iris/Sodium 桥接，让月光颜色在光影下生效 | ARR | — |
| [Lunar](https://modrinth.com/mod/lunar) | Fabric/Forge/NeoForge | 1.19.2–26.3 | 9 种月亮事件（重力、刷怪、白月等），纯机制向 | MIT | 约 69 万 |
| [Even Better Moon and Sun](https://modrinth.com/mod/even-better-moon-sun) | Fabric/NeoForge/Quilt（纯客户端） | 1.21.1、1.21.11、26.1.x | 29 天月相、太阳赤纬、日食（174 天）、血月、流星雨、极光；`/astro` 等命令 | MIT | 约 3 千 |
| [Celestial Skys](https://modrinth.com/mod/celestial-skys) | Fabric 1.20.1 / NeoForge 1.21.1 | 1.20.1、1.21.1 | 最丰富的日/月食视觉（全食路径、贝利珠、日冕）、月相、流星/极光、天气等 | ARR | 700+ |
| [Solar Eclipses](https://modrinth.com/mod/solar-eclipses) | Forge | 1.20.1 | 日食与怪物事件 | ARR | — |
| [The Solar Eclipse](https://modrinth.com/mod/the-solar-eclipse) | NeoForge | 1.21.8 | 日食事件，蜘蛛白天按夜晚行为 | ARR | — |
| [BetterWeather](https://modrinth.com/mod/betterweatherbios79) | Forge | 1.20.1–1.20.6 | 日食、极光、沙尘暴 | ARR | — |
| [Horde Nights](https://modrinth.com/mod/blood-moon) | 数据包/多加载器 | 1.19–1.21.x | 每 30–45 天的月亮强化事件 | ARR | 约 30 万 |
| [Better Moon Phases](https://modrinth.com/datapack/better-moon-phases) | 数据包 | 26.2、26.3 | 29.5 天真实朔望月、月出时间、黑暗之夜 | MIT | — |
| [LunarEvents](https://www.spigotmc.org/resources/lunarevents.124586/) | Spigot 插件 | 1.21 | Terraria 风格血月+日食、新掉落 | — | — |

### 结论

- “太阳月亮事件 + 渲染”已有多个竞品，但**没有一个把全套写实天象 + 日冕级日食渲染 + 完整玩法机制 + 26.4 Fabric/NeoForge 双端 + 光影兼容全集于一身**。
- 差异化：写实天文与可预报性、日食全食细节、所有月相/事件/机制、26.x 最新版支持、Apache-2.0 开源许可、common 多加载器结构。

## 2. 渲染与光影机制调研

- 原版纹理布局两代：
  - 26.1 前：`environment/sun.png` + `environment/moon_phases.png`（2×4）。
  - 1.21.11+：`celestials` 图集；`environment/celestial/sun.png` 与 `environment/celestial/moon/<8 个相位>.png`。来源：Minecraft Wiki（Java Edition 1.21.11）。
- 光影覆盖：Iris/OptiFine 通过 `gbuffers_skytextured` 等程序接管原版日月；自绘天空时资源包日月纹理被覆盖（Iris 文档、Eclipsera Skies 说明）。
- 参考实现：
  - [Photon](https://github.com/sixthsurge/photon/blob/main/shaders/program/gbuffers_skytextured.fsh)：注释表明处理 vanilla sun and moon；使用 `VANILLA_MOON` 宏与 `MOON_R/G/B` 等常量。
  - EC2 Shader Support 存在本身证明：改天体颜色的模组需要单独处理光影桥接。
  - [Majestico Shaders Pro](https://modrinth.com/shader/majestico-shaders-pro)（1.21.1–26.3，自带日食+极光）、[Aurelia Shader](https://modrinth.com/shader/aureliashader)（圆形日月 + 末地绿色日食）可作观感参考。
  - Complementary 与其兼容的 Cubic Sun & Moon 资源包说明：保留 vanilla 日月的 shader 才可被资源包影响。
- 资源包参考（仅作视觉参考，不复制素材）：
  - [Eclipsera Skies](https://modrinth.com/resourcepack/eclipsera-skies)（512px，兼容旧版与新布局；Modrinth 状态为 withheld，不能作为依赖）
  - [Fresh Moon Phases](https://modrinth.com/resourcepack/fresh-moon)
  - [Sun and Moon Circular](https://modrinth.com/resourcepack/sun-and-moon-circular)
  - [Blood Moon Horizon](https://modrinth.com/resourcepack/blood-moon-horizon)
  - [The Blood Moon (OptiFine)](https://modrinth.com/resourcepack/the-blood-moon)
  - [Semi-Realistic Moon](https://modrinth.com/resourcepack/semi-realistic-moon-vp)（MIT）
  - [Solar Eclipse 资源包](https://modrinth.com/resourcepack/solar-eclipse)
- 合法纹理来源：
  - [NASA SVS CGI Moon Kit](https://svs.gsfc.nasa.gov/4720)（Ernie Wright，公共领域）
  - [Solar System Scope Textures](https://www.solarsystemscope.com/textures/)（CC BY 4.0，需署名/链接/标注修改）
  - 不提取任何光影包纹理（多为 ARR/自有许可）。

## 3. 26.4 与 Architectury 核实

- MC 26.4：Fabric 版本元数据 `stable: true`；26.4.1-rc-2 为预发布。来源：https://meta.fabricmc.net/v2/versions/game
- Architectury 26.4 文档：https://docs.architectury.dev/api/getting-started/setup/
  - 要求 Java 25+、MC 26.4、Fabric Loader 0.20.0+、Fabric API 0.169.2+、NeoForge 26.4.0.16-beta+、Architectury Loom 1.17+（`loom-no-remap`）、Architectury Plugin 3.5+。
  - 官方建议使用模板生成器：https://generate.architectury.dev/
  - 结构：`common/`、`fabric/`、`neoforge/`。
- Architectury API 26.4 版本（Modrinth API）：23.2.3+fabric 与 23.2.3+neoforge，发布时间 2026-12-14。
- Fabric API 26.4 版本（Modrinth API）：0.169.4+26.4（release，2026-12-13）；更早 0.169.3+26.4。
- 需要注意：NeoForge 26.4 目前是 beta；社区资料也显示 26.4 初期只有 beta 构建，稳定版可能稍后发布。

## 4. 命名可用性检查

- `heliolune`：Modrinth 搜索无结果；公开网络搜索未见同名 Minecraft 模组（仅见同名世界观设定条目，非 Minecraft 模组）。发布前需再次检查 Modrinth/CurseForge。
- 曾考虑的名字：`Soluna`（已有 CurseForge 资源包 Soluna Visuals，弃用）、`Solunar`（Modrinth 无结果，备选）、`Caelestia`（Modrinth 无结果，备选）。

## 5. 用户最终决策摘要（2026-12-15，v0.2 规划依据）

- 包名：`github.yifei.heliolune`；许可：**Apache License 2.0**（根目录 `LICENSE` 已下载官方全文，11358 字节）。
- 日历：纯游戏虚构历法，纪元 **3000-01-01**；每个存档从 3000 年 1 月 1 日开始，不映射真实日期。
- 日全食（v0.17 起生效；v0.19 视觉更新）：按用户要求取消 Local 移动全食带/站心依赖，改为**食日正午（`floor(greatestDay)+0.5`）全局窗口**——玩法窗口 ±0.01 天，视觉接触窗口 ±0.03 天（72 秒，v0.19）；主世界所有玩家位置一致看到相同被真实 `moon.png` 月盘遮挡的太阳与日冕；Local 中心线/站心几何仅保留为天文模型与调试接口。原 Local 方案见 PLAN 历史记录。
- 全食时间：默认 **×1 真实比例**，天文引擎仍按真实比例计算 C1–C4 与全食时长；v0.19 游戏内视觉接触窗口为 ±0.03 天（72 秒），全食平台占中间 15%（约 10.8 秒），是对真实接触时刻的程序化近似（并非逐帧 C1–C4 复现）；时间膨胀为可选配置。
- 默认事件风格：**BALANCED = 写实稀有触发 + 均衡玩法数值**。
- 提示：日食事件**不发标题/动作栏通知、无任何未来预报**；v0.16 起日全食与血月全食窗口开始时发送一次可点击聊天安全传送点坐标消息（`eclipse_warp_enabled` 独立开关，见 P5-REPORT §9/§10 / P6-REPORT）；月亮事件（含月全食/血月）可提示（默认原版标题栏，可关；2026-12-16 用户调整）。v0.17 起日全食为食日正午全局窗口，快捷传送目标为世界出生点附近安全点。
- 内容边界：**不添加新物品/方块/实体/进度/自定义 GUI**；只接管太阳月亮等天象事件与渲染。
- 光影：优先兼容下载量最高的主流光影包（见 §6）。
- NeoForge 官方 Maven 暂时不可达，使用官方提供的镜像（见 §7）。

## 6. 光影包下载量（Modrinth，2026-12-15 查询）

查询：Modrinth 搜索 API，`project_type:shader`，`sort_by=downloads`，取前 12。

| 排名 | 光影包 | slug | 下载量 |
|---|---|---|---|
| 1 | Complementary Shaders - Reimagined | `complementary-reimagined` | 76,030,329 |
| 2 | Complementary Shaders - Unbound | `complementary-unbound` | 49,818,637 |
| 3 | BSL Shaders | `bsl-shaders` | 33,219,927 |
| 4 | Photon Shaders | `photon-shader` | 30,351,734 |
| 5 | Solas Shader | `solas-shader` | 19,601,588 |
| 6 | Bliss Shaders | `bliss-shader` | 16,442,523 |
| 7 | MakeUp - Ultra Fast | `makeup-ultra-fast-shaders` | 15,097,452 |
| 8 | Rethinking Voxels | `rethinking-voxels` | 14,091,950 |
| 9 | Mellow | `mellow` | 8,756,812 |
| 10 | Super Duper Vanilla | `super-duper-vanilla` | 8,645,871 |
| 11 | Insanity Shader | `insanity-shader` | 8,360,144 |
| 12 | AstraLex Shaders | `astralex` | 5,995,165 |

说明：这是 Modrinth 口径；CurseForge 上 SEUS、Sildur's Vibrant 等未计入。首期兼容优先级：T1 = 前 4（Complementary Reimagined/Unbound、BSL、Photon），T2 = 5–12。P0 需核实各包对 26.4 + Iris/Oculus 的实际可用性，发布前复测下载量。

## 7. NeoForge 镜像（2026-12-15 核对）

- 用户提供的官方提示截图（`F:\下载\1794806349_365575_UgWm.webp`）文字：
  - `NeoForge Maven is temporarily offline. Run the installer with this command:`
  - `java -jar neoforge-21.6.19-beta-installer.jar --mirror https://maven.creeperhost.net`
- 实测（2026-12-15，curl）：
  - `https://maven.creeperhost.net/` → HTTP 200，耗时约 3.7s
  - `https://maven.creeperhost.net/net/neoforged/neoforge/maven-metadata.xml` → HTTP 200
  - `https://maven.creeperhost.net/releases/net/neoforged/neoforge/maven-metadata.xml` → HTTP 404（不要加 `/releases`）
  - 镜像中 `net.neoforged:neoforge` 的 26.4 版本最新为 **26.4.0.32-beta**（27 个 26.4 版本区间内核对到的最大值）。
- 结论：Gradle 仓库用 Maven 根 `https://maven.creeperhost.net`；安装器用 `--mirror https://maven.creeperhost.net`。示例命令中的 `21.6.19-beta` 是官方示例版本，实际执行时替换为本项目目标版本 `26.4.0.32-beta` 的安装器文件名。P0 需进一步确认 Architectury Loom 是否访问其他 NeoForge 主机并在必要时镜像。

> v0.19 视觉/日冕备注（2026-12-16）：按真实日冕白光结构（K 日冕电子汤姆孙散射、内冕明亮平滑+外冕渐暗、赤道盔状冕流、极区羽流、暗冕洞、红粉色薄色球层与日珥）重写 `celestial.fsh` 日冕；日食月盘改由独立月亮 pass 使用 `moon.png` 真实月面，沿 20° 倾斜路径从右下移入、全食平台 15%（约 10.8 秒）后左上移出，视觉窗口 ±0.03 天（72 秒）；星星先于日月绘制；`SolarEclipseTimeline` 处理客户端时钟回跳/强制跳时/完成闩锁。实机验证见 P5-REPORT §12。
> v0.20 备注（2026-12-16）：针对客户端时钟回跳造成的日食重复动画，`SolarEclipseTimeline` 改为按日食中心永久闩锁（不再允许回跳入窗口开头即重播；仅新日食中心或换世界重开），强制触发在食中/食后跳到下一次日食；星星改为 `StarFadeEnvelope`（0.45→0.995、3 秒时间常数、0.1 秒步长上限）平滑淡入淡出。

> v0.21 备注（2026-12-16）：性能排查确认无刻意时间流速控制；日常/事件卡顿主因为 `bloodMoonEclipseAt` 缓存失效导致的高频 900 天月食搜索与 `HelioluneEclipseWarp` 每 tick 的日月食列表重算，已改为按事件/按日缓存并新增 2 项缓存测试（全量 55 项测试 0 失败、双端构建成功）。

> v0.22 备注（2026-12-16）：月全食（血月）时刻不固定（探针 day 103.0117 午夜、280.6540 白天、457.4403 上午、1137.2825 清晨），因此按最近午夜锚定全局窗口（`lunarEclipseNightCenter=floor(greatestDay+0.5)`，shifted C1–C4/U2–U3 时长不变）；玩法/通知/传送/命令/渲染统一使用锚定时刻，渲染窗口强制满月相位与地心影几何；全量 56 项测试 0 失败、双端构建成功、Fabric 实机 day 281.0 红月截图见 P5-REPORT §15。
