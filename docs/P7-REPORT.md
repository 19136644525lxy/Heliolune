# P7 验证报告：光影兼容与性能

日期：2026-12-16
状态：**P7 已完成（本地范围内）**——三模式客户端配置、Iris/Oculus/Sodium 检测、光影包分级、AUTO 安全降级、NATIVE 实验性 Iris 管线桥接、帧内分配削减、单元测试与实机日志验证。仅在本机可用的 Complementary Unbound（T1）上做了实机验证；其余 T1/T2 包只做了分级单元测试，未安装实包。

## 1. 需求与验收

来自 `docs/PLAN.md` P7 里程碑与 `docs/RENDERING.md` §6：

- Iris / Oculus / Sodium 兼容模式；
- T1 / T2 光影包桥接与降级策略；
- 合法边界：不自动修改、不提取、不复制任何光影包源码或纹理；
- 矩阵测试与性能预算；
- 验收：T1 包激活时无崩溃（不要求强制接管光影包自带日月），降级正确。

实现原则：光影包激活时，默认把天空交还给光影包（`VANILLA_PACK`），保证永不崩溃、不出现双日双月；显式 `NATIVE` 才尝试通过 Iris 官方 API 注册 Heliolune 管线，失败自动降级。

## 2. 实现

| 文件 | 变更 |
|---|---|
| `common/src/main/java/github/yifei/heliolune/client/HelioluneShaderPacks.java` | 新增。按包名（小写去非字母数字）对光影包分级：T1 = Complementary Reimagined / Complementary Unbound / BSL / Photon；T2 = Solas / Bliss / MakeUp / Rethinking Voxels / Mellow / Super Duper Vanilla / Insanity / Astralex；其余或未知 = OTHER |
| `common/src/main/java/github/yifei/heliolune/client/HelioluneClientConfig.java` | 新增 `ShaderMode { AUTO, NATIVE, VANILLA_PACK }`，默认 `AUTO`；`heliolune-client.properties` 新键 `shader_mode=AUTO`；解析大小写不敏感，非法值回退 `AUTO` 并警告 |
| `common/src/main/java/github/yifei/heliolune/client/HelioluneIrisCompat.java` | 新增独立检测：`isIrisPresent()`、`isSodiumPresent()`、`currentPackName()`；新增 `assignCelestialPipeline(Object pipeline)`，通过反射调用 `IrisApi.getInstance().assignPipeline(RenderPipeline, IrisProgram.SKY_TEXTURED)`；`isShaderPackActive()` 不再依赖阶段桥接初始化成功 |
| `common/src/main/java/github/yifei/heliolune/client/HelioluneSkyRenderer.java` | 增加光影模式决策与日志：`resolveShaderPackMode(...)`、`logSkyMode(...)`、`logEnvironment()`；`canReplace()` 按 配置/质量/画面状态/Iris 激活 顺序决定回退或原生；NATIVE 时注册 Heliolune 管线，失败自动回退；渲染路径复用静态矩阵/颜色/参数对象，移除每帧 `Matrix4f`/`Vector3f` 分配与每组 billboard 的矩阵拷贝 |
| `common/src/main/java/github/yifei/heliolune/client/HelioluneSkyHooks.java` | 客户端 tick 调用 `HelioluneSkyRenderer.logEnvironment()`，环境变化时输出一行 |
| `common/src/test/java/github/yifei/heliolune/client/HelioluneShaderPacksTest.java` | 新增 3 项：T1、T2、OTHER 分级 |
| `common/src/test/java/github/yifei/heliolune/client/HelioluneClientConfigTest.java` | 新增 1 项：`shader_mode` 解析与非法回退 |

### 2.1 模式语义

| `shader_mode` | Iris/Oculus 未激活 | Iris/Oculus 激活 |
|---|---|---|
| `AUTO`（默认） | Heliolune 自定义天空 | 回退 `VANILLA_PACK`：使用光影包/原版日月 |
| `VANILLA_PACK` | Heliolune 自定义天空 | 回退 `VANILLA_PACK`：使用光影包/原版日月 |
| `NATIVE`（实验） | Heliolune 自定义天空 | 尝试向 Iris 注册 `heliolune:pipeline/celestial` 为 `SKY_TEXTURED`；注册成功则用 Heliolune 管线，失败则回退 `VANILLA_PACK` |

其他既有回退条件保持：`enabled=false`、`force_vanilla=true`、`quality=LOW`、纹理未预载、无关卡或天象状态未激活，一律走原版路径。

### 2.2 日志（仅状态变化时输出，日志内不含玩家侧全食预报）

- 环境：`Heliolune shader environment: irisPresent=..., irisActive=..., pack=..., tier=..., sodium=..., shaderMode=...`
- 解析：`Heliolune shader mode resolved: configured=..., effective=AUTO/VANILLA_PACK/NATIVE_BRIDGE, pack=..., tier=...`
- 桥接成功：`Heliolune Iris bridge: celestial pipeline assigned to Iris programme SKY_TEXTURED`
- 桥接失败：`Heliolune Iris pipeline bridge unavailable: ...`

### 2.3 合法边界

- 未修改、未复制任何光影包文件；未读取或提取光影包贴图/着色器源码。
- 未实现光影包自定义 uniform 的源码级注入（Iris 的 `ShaderPack.customUniforms` 在包加载时构建，公共 API 未提供运行期任意值写入）；因此 `VANILLA_PACK` 下光影包显示自己的日月与天空，Heliolune 的月相/日食着色器不会进入光影包内部；`NATIVE` 仅尝试让 Heliolune 管线被 Iris 的 `SKY_TEXTURED` 程序接管（实验结果见下）。

## 3. 验证

### 3.1 单元测试与构建

- `mc_gradle :common:test --offline`：**33 项测试通过**（含 `HelioluneShaderPacksTest` 3 项、`HelioluneClientConfigTest` 1 项，0 失败）。
- `mc_gradle build --offline`：BUILD SUCCESSFUL，Fabric 与 NeoForge jar 均更新。

### 3.2 Fabric 1.12.4+mc26.4 + Sodium 0.9.4+mc26.4 + Complementary Unbound r5.10.1（T1）

测试环境：`iris.properties` 为 `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`；测试存档 `P7Test` 为临时存档（验证后已删除）。

| 场景 | 日志证据 | 结果 |
|---|---|---|
| `AUTO` + Iris 激活 | `Heliolune shader environment: irisPresent=true, irisActive=true, pack=ComplementaryUnbound_r5.10.1.zip, tier=T1, sodium=true, shaderMode=AUTO`；`Heliolune shader mode resolved: configured=AUTO, effective=VANILLA_PACK, pack=ComplementaryUnbound_r5.10.1.zip, tier=T1 (Iris/Oculus shader-pack Sun and Moon are used)` | 进入世界，无崩溃；自定义天空按设计回退 |
| `NATIVE` + Iris 激活 | `Heliolune Iris bridge: celestial pipeline assigned to Iris programme SKY_TEXTURED`；`Heliolune shader mode resolved: configured=NATIVE, effective=NATIVE_BRIDGE, pack=ComplementaryUnbound_r5.10.1.zip, tier=T1 (Heliolune celestial pipeline handled by the shader pack; experimental)`；`Heliolune celestial shader active (quality=HIGH, sunScale=20.0, moonScale=40.0)` | 无崩溃；截图可见单一太阳（未出现双日），画面由光影包渲染 |
| `VANILLA_PACK` + Iris 激活 | `Heliolune shader mode resolved: configured=VANILLA_PACK, effective=VANILLA_PACK, pack=ComplementaryUnbound_r5.10.1.zip, tier=T1 (Iris/Oculus shader-pack Sun and Moon are used)` | 无崩溃，回退正常 |
| Iris 关闭（`enableShaders=false`）+ `AUTO` | `Heliolune celestial shader active (quality=HIGH, sunScale=20.0, moonScale=40.0)`，无 `shader mode resolved` 回退行 | 原生 Heliolune 自定义天空正常工作 |
| 运行中用户重新开启光影 | 日志：`Heliolune shader mode resolved: configured=AUTO, effective=VANILLA_PACK, pack=ComplementaryUnbound_r5.10.1.zip, tier=T1 ...` | 不重启直接切换，无崩溃 |

### 3.3 NeoForge 26.4.0.32-beta

- NeoForge 运行环境未安装 Oculus/Iris。启动测试存档 `P7Test`（临时，验证后已删除）进入世界，日志：`Heliolune sky textures loaded`、`Heliolune sky state active ...`、`Heliolune sky hook active (SkyRenderer.extractRenderState)`、`Heliolune sky hook active (SkyRenderer.render)`、`Heliolune celestial shader active (quality=HIGH, sunScale=20.0, moonScale=40.0)`；无崩溃。
- Oculus 路径未在本机实测（未安装），只做了与 Iris 相同的可选反射/检测代码路径；未验证 Oculus 实包。

### 3.4 性能

- 渲染循环内的临时对象分配已移除/复用：静态 `Matrix4f`/`Vector3f`/颜色常量、billboard 模型矩阵与参数矩阵复用；日志按状态变化只输出一次；
- `NATIVE` 管线分配与 Iris `assignPipeline` 查询仅在状态需要时执行（成功/失败结果缓存）；
- 本机未做帧率/帧时间定量基准测试（测试存档场景与用户手动交互导致无法得到可复现的对比数值），性能验收以分配削减与静态检查为准，定量基准留待 P8。

## 4. 已知限制与后续

1. **T1/T2 矩阵不完整**：本机仅有 Complementary Unbound_r5.10.1.zip；其余 T1（Complementary Reimagined、BSL、Photon）与全部 T2 包未实机验证，仅确认包名分级与 AUTO 中的安全回落逻辑。
2. **光影包内日月/日食不可见**：`VANILLA_PACK` 下光影包按自身逻辑绘制日月，Heliolune 月相、月食、日全食遮挡/日冕无法进入光影包渲染；未修改光影包源码或注入 uniform，这是当前遵守“不修改/不复制光影包”的边界。
3. **NATIVE 为实验功能**：依赖 Iris 能为自定义管线匹配到 `SKY_TEXTURED` 程序；本机 Complementary 日志显示匹配成功，但不同光影包可能匹配不同程序或失败，此时自动回退并记录警告。
4. **Oculus**：未安装，未实测；检测逻辑与 Iris 使用相同类名，失败会安全降级到原版/原生路径。
5. **定量性能预算**：未产出可复现 FPS 对比；留待 P8 在固定场景、固定种子和固定光影设置下补测。
6. 低质量档 `quality=LOW`、`force_vanilla=true` 仍按原设计强制走原版路径。

## 5. 配置示例

`config/heliolune-client.properties`：

```properties
# shader_mode: AUTO (fallback to shader pack/vanilla when Iris/Oculus is active), NATIVE (experimental Iris pipeline bridge), VANILLA_PACK (always hand sky to the shader pack when active)
shader_mode=AUTO
```
