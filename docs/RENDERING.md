# Heliolune 渲染与光影方案

> 版本：v0.22（2026-12-16）
> 原则：写实优先、默认零依赖、日全食全局正午窗口 + 动态遮挡/日冕渲染（v0.17 起取消 Local 全食带渲染/玩法；v0.18 起窗口内偏食→全食→复圆；v0.19 起视觉窗口 ±0.03 天/真实月面/新日冕/时钟稳定；v0.20 起日食时间线按中心永久闩锁、星星 3 秒平滑淡入）、光影可降级可桥接、纹理合法来源；v0.22 月全食（血月）渲染改用最近午夜锚定窗口（shifted c1–c4/u2–u3），窗口内强制满月相位并使用锚定几何的地心本影/半影显示红色血月。
> 不改动玩法内容边界：不新增物品/方块/实体/进度/自定义 GUI。

## 1. 渲染目标

- 真实太阳与月亮（圆盘、角直径随距离变化、月面真实反照率、昼夜分界线）
- 8 个月相与特殊月亮（超级月亮/微月/丰收月/血月）写实呈现
- 日食：偏/环/全/全环食由天文模型计算；**v0.17 起**仅渲染日全食事件——食日正午全局窗口 ±0.01 天、任意主世界位置均可见；**v0.18 起**窗口内按 `SolarEclipseVisual` 显示动态月盘；**v0.19 起**视觉窗口 ±0.03 天（72 秒）、全食平台 0.15（约 10.8 秒）、20° 倾斜路径、月盘用真实 `moon.png` 经独立月亮 pass 绘制、太阳 pass 不再画假月盘并重写日冕：偏食月牙→全食平台（近黑真实月面+柔和日冕）→复圆，独立的日偏食/日环食事件仍不渲染遮挡；Local 移动全食带/地面本影带已取消渲染，Local 几何仅作模型/调试；全食日冕、色球、日珥、贝利珠、钻石环、全食天空按程序化近似保留。
- 月食：半影/偏/全，铜红色调（渲染层不产生 UI/提示；血月通知由服务端通知系统按配置控制）
- 极光、流星雨、火流星、银河、星空
- 大气光学：彩虹、22° 晕、幻日、日柱、环天顶弧、绿闪、云隙光
- 兼容原版与光影（Iris / Oculus）、Sodium / Embeddium、资源包

## 2. 原版渲染机制与版本差异（已核实部分）

- **26.1 之前**：太阳 `assets/minecraft/textures/environment/sun.png`；月相 `assets/minecraft/textures/environment/moon_phases.png`（2 行 × 4 列，8 个相位切图）。
- **1.21.11 起（含 26.x）**：改为 `celestials` 图集，包含太阳 sprite 与 8 个月亮 sprite：
  - `assets/minecraft/textures/environment/celestial/sun.png`
  - `assets/minecraft/textures/environment/celestial/moon/{full_moon, waning_gibbous, third_quarter, waning_crescent, new_moon, waxing_crescent, first_quarter, waxing_gibbous}.png`
  - 来源：Minecraft Wiki（Java Edition 1.21.11）。

**结论**：Heliolune 使用自己的渲染与纹理（`assets/heliolune/textures/environment/...`），不依赖替换原版贴图；同时提供 `VANILLA_PACK` 模式，让资源包/光影的视觉继续显示，而机制仍由本模组控制。

> 待办（P0）：反编译 26.4 客户端，确认天空渲染的实际类、方法、渲染阶段与 mixin 注入点；不凭记忆写类名。26.x 的渲染管线早期版本和后期的 Blaze3D 渲染阶段可能不同。

## 3. 渲染分层与实现思路

### 3.1 天空大气

- 天空渐变、暮光、日出日落：基于太阳高度角与方位角的散射近似（可离线生成 LUT 或解析式），写实色彩；与天气、云量联动。
- 全食时：天空亮度按食分指数下降，过渡至近黑夜；星星/行星可见；地平线一圈暮色（全食特有的 360° 日落效果）。
- v0.17 起日全食为全局正午窗口，v0.18 起窗口内天空压暗与星点按实时月盘覆盖率 `coverage` 连续变化（全食平台 coverage=1，偏食/复圆按交面积递减）；所有主世界玩家在同一时刻看到相同相位；独立的日偏食/日环食事件不渲染遮挡与压暗。v0.19 起视觉窗口为 ±0.03 天（72 秒）、全食平台 15%（约 10.8 秒），月盘由独立月亮 pass 用真实 `moon.png` 绘制、太阳 pass 只画太阳，星辰先于太阳/月亮绘制，`SolarEclipseTimeline` 处理客户端时钟回跳与完成闩锁，避免动画重播。
- 光影模式下由光影接管时，本模组只同步状态并降级（见 §6）。

### 3.2 太阳与月亮盘面

- **太阳**：HDR 亮盘；临边昏暗（limb darkening）、米粒组织（granulation，程序化噪声或动画纹理）；视直径随日地距离变化（±1.7%）。
- **月亮**：
  - 真实反照率纹理（月海/月陆）+ 法线/高度贴图。
  - 球面着色/法线近似得到正确的明暗分界（terminator），不是简单 8 张贴图切换；相位由太阳方向实时计算。
  - 地球反照地照（暗面微光）、月晕。
  - 近地点/远地点视直径变化（视直径约 ±14% 的组合效果）。
- 采用自己的 sprite/quad 渲染层；支持资源包覆盖我们的纹理路径。
- 质量档：LOW（低清贴图、简化着色）/ MEDIUM / HIGH / ULTRA（4K 月面、法线、噪声细节）。

### 3.3 日食

- **几何**：月球视半径与太阳视半径比较决定偏/全/环；食分与月日中心角实时计算。
- **偏食**：月盘遮挡日盘，露出月牙状太阳。
- **环食**：月盘小于日盘，形成“火环”。
- **全食**：
  - **全食全局窗口（v0.17 起生效；v0.18 动态遮挡；v0.19 视觉窗口重做）**：日全食在食日正午 `floor(greatestDay)+0.5` 的玩法窗口 ±0.01 天、视觉窗口 ±0.03 天（72 秒）全局生效，所有主世界玩家同时看到同一过程——`SolarEclipseVisual` 将视觉相位映射为真实 `moon.png` 月盘沿 20° 路径（右下进/左上出）移动，中间 15% 为全食平台（约 10.8 秒，近黑真实月面+日冕）；太阳盘由太阳 pass 绘制，月盘由月亮 pass 绘制，星辰先于日月绘制；天空压暗/星点按覆盖率连续变化；不再按世界 x/z 映射 Local 观测点或绘制移动全天带。
  - **时间比例**：默认 ×1 真实比例，C1–C4 接触时刻与全食时长按真实天文比例；可选时间膨胀仅放慢天象动画时钟。
  - **日冕（v0.19 重写）**：核心需求。按真实日冕结构近似：内冕明亮平滑 + 柔和外冕渐暗，东西不对称的赤道盔状冕流（helmet streamers）、极区羽状流（polar plumes）、暗冕洞、细弱射线与多层指数衰减（约 1/r 到 1/r²），并叠加薄红粉色球层与局部日珥；朝向太阳磁轴，形态随活动周期近似变化。
    - 冕流结构：赤道头盔状冕流（helmet streamers）+ 极区羽状冕流（polar plumes），径向亮度随半径衰减（近似 1/r），可叠加噪声扰动。
    - 朝向按太阳北极方位角；其形态/延展随太阳活动周期（11 年）变化（极大期更圆/更活跃，极小期更赤道化，按物理特征近似）。
    - 亮度需呈 HDR，全食时配合 bloom/曝光适应；避免把冕做成“白色光晕贴图”。
  - **色球**：全食瞬间极薄红色亮环（H-α 近似）。
  - **日珥**：日面边缘红色/粉色环与喷流（程序化噪声或精灵）。
  - **贝利珠**：基于月球边缘地形轮廓（简化粗糙度/噪声，或真实月缘剖面数据）在 C2/C3 前后生成点状强光。
  - **钻石环**：C2/C3 的强光点 + 光晕/星芒。
  - **影带**：V2 未实现；当前不渲染地面/屏幕明暗波纹（全食带地面阴影带已按用户要求移除）。
  - **全食光照**：天空变暗、星空出现、地平线暮色、环境光下调；v0.18 起按 `coverage` 连续变化（全食平台达到最深，偏食/复圆较浅）；与服务器玩法/渲染统一使用全局正午全食窗口状态（v0.17）；v0.19 星辰在太阳/月亮之前渲染；v0.20 星星亮度由 `StarFadeEnvelope` 以 3 秒时间常数平滑淡入淡出（覆盖率 0.45→0.995、步长钳制 0.1 秒），并与原版星光取最大值。
  - **时钟稳定（v0.19；v0.20 永久闩锁）**：`SolarEclipseTimeline` 在客户端按日食中心永久闩锁单调视觉时间：同一日食忽略全部向后回跳、暂停/卡顿修正与跨日再入，仅向前推进，全食完成后永不回退；只有新日食中心或切换世界才重开；`force solar_eclipse`/`trigger total_solar_eclipse` 在食中/食后改跳到下一次未开始日食；`HelioluneSkyState` 快照含 `solarEclipseActive` 与 `harmonyActive`。
  - **日月同辉视觉（v0.19）**：buff 持有者在日食视觉窗口外由月亮 pass 绘制太阳右下的银灰满月（相机屏幕轴右 1.15R、向下 1.0R、半径 0.80R，深蓝暗边），与 buff 图标构图一致。
  - **星星淡入（v0.20）**：`StarFadeEnvelope` 对星星亮度做指数平滑（`FADE_START_COVERAGE=0.45`、`FADE_FULL_COVERAGE=0.995`、`FADE_TIME_CONSTANT_SECONDS=3.0`、`MAX_STEP_SECONDS=0.1`）：偏食加深时缓慢亮起，全食结束后缓慢淡出，不瞬间出现也不压暗原版星光。
  - **零提示**：日食事件不添加任何 HUD/字幕/标题/通知音效渲染；渲染层只呈现天空本身（月亮事件通知与服务端 v0.16 全食聊天安全传送坐标消息由服务端系统单独发送，不在渲染层）。
- **月食**：
  - 地球本影/半影覆盖月面；本影半径约 2.6 个月球视半径，半影约 4.6（写实近似）；食分/食延来自天文引擎。**v0.18 起**月食阴影改用**地心统一几何**（`sunVectorEr`/`moonVectorEr` 经 `toLocalSkyDirection` 投影到本地天球），所有主世界位置在同一时刻看到相同月食相位，不再使用玩家站心方向（旧方案会让部分位置在食甚看到本影外/食尾声）。
  - 全食铜红色（大气折射），色调随食分变化：本影外缘偏亮橙红，深本影暗红褐。
  - 月全食渲染层不产生任何 UI/通知；血月标题通知（可关）由服务端通知系统在月全食全食阶段（u2–u3）发送。

### 3.4 极光

- 2–4 层幕帘（curtains），噪声驱动的起伏与明暗变化；绿色（557.7 nm 主导）、红色（630 nm，较高海拔/高活动）、少量紫蓝。
- 强度由地磁 Kp 索引驱动（可见范围/亮度/颜色比例）；只在夜间且晴天可见。
- 与虚拟纬度关联（配置）；默认中纬度低概率，可提高。
- 极光属于非全食事件，可有普通公告（可关）。

### 3.5 流星与星空

- 流星：亮线 + 拖尾 + 衰减，辐射点与日期关联（流星雨）；火流星加闪光/空爆/余迹（V2）；不产生掉落物。
- 星空：恒星背景随天球旋转；银河（银河带，可程序化）；星星亮度随天空亮度/月相变化。
- 行星（V2）：金星/木星等简单标识点。

### 3.6 大气光学

- 彩虹：主虹 42°、副虹 51°（反日点）；需雨后 + 低太阳；可由屏幕空间或天空着色器实现。
- 22° 晕、幻日（22° 两侧）、环天顶弧、日柱：冰晶条件（寒冷群系/低温）；简化为天空着色器的环/弧/柱与亮度函数。
- 绿闪：日落地平线瞬间绿色小亮斑（极短、稀有）。
- 云隙光：可后处理或作为天空层辐射光。

## 4. 纹理与素材来源（合规）

| 素材 | 来源 | 许可 | 用途与要求 |
|---|---|---|---|
| 月面反照率、法线、位移 | NASA SVS CGI Moon Kit（https://svs.gsfc.nasa.gov/4720） | 公共领域（NASA 媒体使用准则） | 生成写实月相；需在致谢中指出来源，不暗示 NASA 背书 |
| 月面/行星基础贴图 | Solar System Scope Textures（https://www.solarsystemscope.com/textures/） | CC BY 4.0 | 需署名、附许可链接、标注修改 |
| 月缘地形剖面（可选） | LRO/LOLA 数据（NASA 公共领域） | 公共领域 | 贝利珠/真实月缘轮廓（V2） |
| 太阳表面/日冕细节 | 程序化生成 + 可选 NASA SDO 公共领域图像 | 公共领域/自绘 | 需在 credits 记录 |
| 星空、银河、极光、彩虹等 | 程序化/自绘 | 自有 | 不复制光影包 |

**禁止**：提取 Complementary / SEUS / Photon 等光影包的纹理或代码（多为 ARR/自有许可）；不复制 Eclipsera Skies 等资源包内容。

**致谢文件**：项目根 `CREDITS.md`（P8 建立），列出 NASA、Solar System Scope 等署名与许可链接。

## 5. 渲染架构（客户端）

- `client/sky`：
  - `SkyState`（由网络同步快照插值出的只读状态：太阳/月亮角度、食分、月相、Kp、天气、当地食带状态等）
  - `AtmosphereRenderer`、`SunRenderer`、`MoonRenderer`、`EclipseRenderer`、`CoronaRenderer`、`EclipseBandRenderer`、`AuroraRenderer`、`MeteorRenderer`、`OpticsRenderer`
  - `SkyRenderManager`：按质量档与模式编排渲染层级
- 资源：`assets/heliolune/textures/environment/...`、`shaders/...`（若采用核心着色器则按 26.4 渲染管线用法验证）。
- 性能：渲染线程不做堆分配；贴图按质量档惰性加载；冕/极光着色器注意 overdraw；提供“关闭重效果”开关；食带渲染已移除（v0.17）。

## 6. 光影兼容（重点与难点）

### 6.1 问题

- Iris / Oculus（以及 OptiFine 系光影）通常用自己的 `gbuffers_skytextured` / 天空程序接管太阳、月亮和天空，资源包替换原版贴图会被覆盖。
- Enhanced Celestials 2 专门出了 “Shader Support” 附加模组来桥接 Iris/Sodium，说明这是实际存在的兼容需求。
- Photon 的 `shaders/program/gbuffers_skytextured.fsh` 使用 `VANILLA_MOON` 宏与 `MOON_R/G/B` 常量处理原版月光；可作为“向光影传递状态”的参考案例（只看机制，不复制代码）。

### 6.2 兼容模式

| 模式 | 行为 | 适用情况 |
|---|---|---|
| `AUTO`（默认） | 检测到 Iris/Oculus 激活光影时自动进入降级或桥接；否则用原生渲染 | 多数玩家 |
| `NATIVE` | 强制使用 Heliolune 写实渲染（不和光影包天空混用） | 想完整看日冕的玩家（可能与光影天空冲突，需提示） |
| `VANILLA_PACK` | 日/月/天空视觉交给光影或资源包；Heliolune 只控制日历、玩法、光照数值与提示 | 喜欢光影天空的玩家 |

### 6.3 光影包优先级（按 Modrinth 下载量，2026-12-15 实核）

| 优先级 | 光影包 | Modrinth 下载量 | 首期目标 |
|---|---|---|---|
| T1 | Complementary Reimagined | 76,030,329 | 检测无崩溃 → 安全降级 → 状态桥接（日食/月相） |
| T1 | Complementary Unbound | 49,818,637 | 同上 |
| T1 | BSL Shaders | 33,219,927 | 同上 |
| T1 | Photon Shaders | 30,351,734 | 同上（已有 `VANILLA_MOON` 参考） |
| T2 | Solas Shader | 19,601,588 | 检测与降级；抽检桥接 |
| T2 | Bliss Shaders | 16,442,523 | 同上 |
| T2 | MakeUp - Ultra Fast | 15,097,452 | 同上 |
| T2 | Rethinking Voxels | 14,091,950 | 同上 |
| T2 | Mellow | 8,756,812 | 同上 |
| T2 | Super Duper Vanilla | 8,645,871 | 同上 |
| T2 | Insanity Shader | 8,360,144 | 同上 |
| T2 | AstraLex Shaders | 5,995,165 | 同上 |

- 数据来自 Modrinth 搜索 API（project_type:shader，sort_by=downloads，2026-12-15 查询）；发布前复测。
- P0 需核实每个包当前是否支持 26.4 + Iris/Oculus；尚不支持的包列为观察名单，不阻塞。
- CurseForge 上 SEUS、Sildur's Vibrant 等也需纳入非正式关注名单，但首期开发与验收以上表为准（下载量口径统一用 Modrinth）。
- 对“T1”包逐包写出兼容记录：版本、Iris 版本、可用性、模式（AUTO/NATIVE/VANILLA_PACK）、已知限制。

### 6.4 分阶段路线

1. **P0 技术验证（spike）**：反编译 26.4 + 当前 Iris（Fabric）/ Oculus（NeoForge）版本，确认可用的接入点：
   - 是否存在光影状态查询 API（如何检测光影激活、当前光影包名/版本）；
   - 能否通过自定义 uniform/宏向光影程序传入 `heliolune_eclipse`、`heliolune_moon_phase` 等状态；
   - 注入/补丁光影程序的可行性与合法性（不自动修改用户文件，仅内存/资源包级注入，需用户显式开启）。
2. **P2–P3 原生渲染完成**后，做**降级检测**：光影开启时自动切 `VANILLA_PACK` 或原生，避免日月重影/天空打架；玩法保持。
3. **P7 桥接**：优先为 T1（Complementary Reimagined/Unbound、BSL、Photon）实现状态注入；T2 抽检并按收益推进；客户端配置显式 opt-in；记录不支持的包并安全回退。
4. **对光影作者的接口文档**：公开 uniform/宏名称与建议公式，让光影包作者可原生支持 Heliolune。

### 6.5 诚实边界

- 无法保证“任何光影包、任何版本”自动显示日冕/真实月相；需要逐包适配与降级。
- 资源包（非光影）可与我们的原生渲染共存：我们的纹理路径可被资源包覆盖；原版 `moon_phases.png` 不再被我们依赖。
- 在光影接管天空的模式下，若未桥接，日全食的日冕可能看不到；此时玩法仍按全局正午窗口生效，并会明确告知当前为降级模式。全食不依赖观测带/玩家位置（v0.17）。

## 7. 测试矩阵

| 环境 | 必测 |
|---|---|
| Fabric 26.4 + 无光影 + Sodium | 原生渲染、性能、资源包覆盖、全局正午全食窗口（偏食→全食→复圆）与日冕、月全食地心影几何 |
| Fabric 26.4 + Iris + T1 包（Complementary Reimagined/Unbound、BSL、Photon） | 检测、降级/桥接、无崩溃、无重影 |
| Fabric 26.4 + Iris + T2 抽检（Solas、Bliss、MakeUp、Rethinking Voxels 等） | 安全降级为主 |
| NeoForge 26.4（beta）+ 无光影 | 原生渲染与注册 |
| NeoForge 26.4 + Oculus（若可用） | 同 Iris 项 |
| 专用服务器 + 无客户端模组 | 不加载客户端类、不崩溃 |
| 单人/LAN | 状态同步、全局正午窗口、×1 时间比例 |
| 全食窗口内 / 窗口外（任意位置） | 视觉窗口（±0.03 天/72 秒）内真实月面月盘沿 20° 路径右下进→15% 全食平台（约 10.8 秒）→左上出，太阳盘始终可见并按 `coverage` 压暗天空；窗口外恢复普通太阳；同一时刻所有位置相位一致，不再区分带内/边缘/带外；独立偏食/环食事件不渲染遮挡；日冕、星辰顺序、日月同辉伴月与时钟回跳重播防护 | v0.19 起更新 |
| 不同质量档与语言 | 性能与语言显示 |
| 日食事件 | 渲染层全程无任何提示/UI/通知音效（专项检查）；无标题/动作栏通知与未来预报；v0.16 起全食窗口开始时服务端聊天发送一次可点击安全传送点坐标消息（见 P6-REPORT，`eclipse_warp_enabled` 可关）；v0.17 起日全食为食日正午全局窗口 |

## 8. 渲染侧质量验证

- 截图回归（自动或人工留档）：晴天/雨天、新月/满月、月偏食/月全食（渲染层无提示；血月标题通知可配置）、日全食视觉窗口内（v0.19：±0.03 天/72 秒）偏食→全食→复圆动态阶段（真实月面月盘/新日冕）（v0.17 起任意位置一致，不再分带内/带外）与窗口外普通太阳；独立偏食/环食事件不渲染遮挡。渲染层无任何全食提示 UI；服务端聊天安全传送点消息见 P6-REPORT。
- 性能：记录各质量档在 1080p 的帧时间与显存；渲染线程无每帧分配；食带预计算不阻塞 tick。
- 视觉正确性：月相亮面朝向、日冕朝向与太阳活动周期；v0.19 起日全食视觉窗口 ±0.03 天（72 秒）、全食平台 15%（约 10.8 秒）、真实月面月盘 20° 倾斜路径，`SolarEclipseTimeline` 防回跳重播；日志仅在 `coverage >= 0.999` 时输出；月全食阴影采用地心统一几何、所有主世界位置相位一致。
- 验收留档：每个版本保存关键场景截图与兼容表。

> v0.18（2026-12-16）实现备注：`common/src/main/java/github/yifei/heliolune/astronomy/SolarEclipseVisual.java` 负责日食窗口内的月盘动态位置与圆盘交面积覆盖率；`HelioluneSkyState` 将其写入快照（`solarMoonX/Y`、`solarMoonRadiusRatio`、`eclipseObscuration`），`celestial.fsh` 在太阳 pass 绘制偏食月牙遮蔽和全食暗盘/日冕，月亮 pass 在全食时跳过；月全食阴影方向改为地心矢量再投影到观察地本地天球。

> v0.19（2026-12-16）实现备注：`SolarEclipseVisual`（`VISUAL_WINDOW_DAYS=0.03`、`TOTALITY_PLATEAU_FRACTION=0.15`、`PATH_ANGLE_DEG=20.0`、`MIN_RADIUS_RATIO=1.02`、`TRIGGER_LEAD_DAYS=0.0002`）负责视觉相位/月盘偏移/覆盖率；`SolarEclipseTimeline`（`BACKWARD_RESET_DAYS=0.015`、`LARGE_JUMP_DAYS=0.25`）稳定客户端时钟；`HelioluneSkyRenderer`（`SUN_EXTENT=3.2`；太阳类型 4、普通月亮 5、日月同辉银月 6、日食真实月盘 7）与 `SkyRendererMixin`（星辰先于日月）实现渲染顺序；`celestial.fsh` 重写日冕与月面日食/同辉着色；`DynamicGpuData` 每次绘制必须复制 `Matrix4f` 快照，否则 26.4 的去重会复用太阳参数切片（验证时曾导致月盘串帧）。
> v0.20（2026-12-16）实现备注：`SolarEclipseTimeline` 删除启发式回跳判断，按 `eclipseCenter` 永久闩锁（`NaN` 无食日保持闩锁，仅新中心/换世界重开；`started` 后只随向前时钟推进、`phase>1+1e-9` 置 `finished`）；`HelioluneSkyState` 新增静态 `StarFadeEnvelope` 与每帧时间差（`System.nanoTime`，0.1 秒钳制）驱动 `state.starBrightness`；`HelioluneAdminCommand.findEventCenter` 对已开始/结束的日食改取下一次 TOTAL 日食。实机 v0.19 截图验证的偏食月牙/真实月面/新日冕/复圆/银灰伴月不变；v0.20 单测 53 项 0 失败与双端构建成功，并完成 Fabric 隐藏窗口实机压力验证：服务端卡顿 `Running 224606ms or 4492 ticks behind` 期间同一日食仍只有一次 `visual started`（day=118.48522916666667）、一次 `total solar eclipse visible`（day=118.49544791666666, coverage=0.9990075099111867）与一次 `visual ended`（day=118.53001041666667），未重复播放；v0.20 未重复截图抓帧（v0.19 截图见 P5-REPORT §12）。

> v0.21（2026-12-16）备注：本次为服务端性能修复，渲染着色器、视觉窗口与截图结论不变（v0.19/v0.20 视觉结果仍有效）；`StarFadeEnvelope` 逐帧平滑与 `SolarEclipseTimeline` 中心闩锁保持。性能修复消除每 tick/每刷怪/每村民的重复天文搜索，避免日全食夜晚化刷怪放大调用导致的 TPS 下降，不会改变客户端时钟或故意减慢时间流速；全量 55 项测试 0 失败、双端构建成功。

> v0.22（2026-12-16）实现备注：`MoonEventModel` 新增最近午夜锚定 helper（`lunarEclipseNightCenter`/`lunarEclipseC1Day–C4Day`/`lunarEclipseGeometryDay`/`isLunarTotalWindow`）；`HelioluneSkyState` 按日缓存 `[dayKey-2, dayKey+3]` 的月全食、去掉 `|phaseFraction-0.5|<0.05` 门槛，窗口内强制 `displayPhase=FULL_MOON`、`phaseFraction=0.5`、`illumination=1.0`，按 `lunarEclipseGeometryDay` 计算地心影偏移、本影/半影半径，`celestial.fsh` 的红色本影/半影着色不变；Fabric 实机 day=281.0（`total_ticks=6738000`）日志 `sunAlt=-89.27..-85.70`、`moonAlt=+89.27..+85.70`、`shadowActive=true`、`umbra=2.6490687`、`penumbra=4.7120072`，截图确认红色血月；56 项测试 0 失败、双端构建成功（Fabric 3974086 / NeoForge 3973384 字节）。
