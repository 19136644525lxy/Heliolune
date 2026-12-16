# Heliolune P5 验证报告 · 日月同辉

> 日期：2026-12-15（2026-12-16 增补 P5 其余月亮事件与玩法；2026-12-16 v0.14 平衡与日全食可见性修复见 §7；v0.15 强制日全食传送与尺寸见 §8；v0.16 全食聊天安全传送见 §9；v0.17 全局日全食简化见 §10；v0.18 动态日全食与地心月食影几何见 §11；v0.19 日全食视觉重做/时钟稳定/日月同辉图标化见 §12；v0.20 日食永久闩锁与星星缓慢淡入见 §13；v0.21 服务端事件/日食查询性能缓存见 §14；v0.22 月全食（血月）午夜锚定修复见 §15）
> 状态：**P5 已完成**（日月同辉 + 月亮事件 M09–M16 判定/视觉/玩法联动；部分 FEATURES 项见 §6）
> 目标：Minecraft 26.4 · Fabric + NeoForge · Java 25

## 1. 范围与用户要求

按用户要求先实现优先机制“日月同辉”，随后按“P5 其余的继续制作”增补其余 P5 月亮事件与玩法机制（管理员命令留待 P6）：

- 触发与日全食事件绑定（不使用随机计时），稀有权重与日全食一致。
- 短暂赋予**生存/冒险模式**玩家可飞行能力。
- 只使用**一个自定义 buff**：不挂任何原版状态效果、不显示其他原版效果图标；全部能力由该 buff 自身承载。
- 效果：创造飞行 + 力量 V + 饱腹 + 速度 III + 抗性提升 III。
- 图标使用项目真实的太阳与月亮贴图合成。
- 保持项目硬约束：不新增物品/方块/实体/进度/自定义 GUI；本阶段太阳食与月全食均为**零提示**（当时无聊天、动作栏、Boss 栏、标题、通知音效）；Apache-2.0；不初始化 Git。（2026-12-16 v0.13 用户调整：血月改为可通知，日食不发送标题/动作栏通知，详见 P6-REPORT §2.4。2026-12-16 v0.14：月球轨道倾角由 5.145° 调为 3.5° 以提高全食与日月同辉频率，并修复日全食在视觉日落角度下太阳消失，详见 §7。2026-12-16 v0.15/v0.16：新增全食聊天可点击安全传送坐标，日食仍无标题/动作栏通知与预报，详见 §9。） 2026-12-16 v0.17：日全食改为食日正午全局窗口，日月同辉取消当地日月地平线门槛、改为全局发放；快捷传送目标改为世界出生点附近安全点（详见 §10）。 2026-12-16 v0.18：日全食窗口内改为动态遮挡（偏食→全食平台→复圆），月全食改用地心影几何，强制/触发血月跳到 `u2`（详见 §11）。2026-12-16 v0.19：日全食视觉窗口 ±0.03 天（72 秒）、15% 全食平台（约 10.8 秒）、20° 倾斜路径的真实 `moon.png` 月盘、星星先于日月、新日冕、`SolarEclipseTimeline` 时钟闩锁；日月同辉视觉（buff 图标式太阳+右下银灰伴月）；语言文件去重重排（详见 §12）。

### 1.1 2026-12-16 增补范围

- `MoonEventModel`：按虚构历法确定性判定 M09–M14 与 M16（日/月全食），不使用随机数。
- 月亮事件视觉：超级月亮/微月视直径与亮度、蓝月冷蓝调、丰收月橙金、猎户月橙红（无光影且自定义天空激活时生效）。
- 玩法联动：G01/G02/G03/G04/G05/G06/G07/G08/G09/G10/G15（详见 §3.5），全部由 `heliolune-server.properties` 独立开关控制。
- 事件提示（本阶段为动作栏，每个玩家每事件每日一次，可关）；**日全食、月全食（血月）当时绝不提示**；2026-12-16 v0.13 起改为标题栏并允许血月通知（日食不发送标题/动作栏通知，详见 P6-REPORT §2.4）；v0.16 起日全食/血月全食窗口开始额外发送一次聊天可点击安全传送坐标（详见 §9）。 v0.17 起日全食为食日正午全局窗口，日月同辉全局发放（详见 §10）。
- 未实现项：M15 月份传统名、G11 夜间环境亮度与潜行/刷怪联动、G04 的动物归巢/村民躲家细节；G12–G14 随 P4 取消，详见 §6。

## 2. 实现

| 文件 | 作用 |
|---|---|
| `common/src/main/java/github/yifei/heliolune/effect/SunMoonHarmonyEffect.java` | 自定义 `MobEffect`（`heliolune:sun_moon_harmony`）。属性修饰符：`Attributes.ATTACK_DAMAGE` +15.0（`ADD_VALUE`，等同力量 V 的每级 +3×5）、`Attributes.MOVEMENT_SPEED` +0.6（`ADD_MULTIPLIED_TOTAL`，等同速度 III 的每级 +20%×3）；`applyEffectTick` 每 20 tick 调用 `player.getFoodData().eat(1, 1.0F)`（等同饱食 I）。抗性提升 III 由 `LivingEntityMixin` 拦截 `getDamageAfterMagicAbsorb` 将伤害乘以 0.4（减免 60%）。 |
| `common/src/main/java/github/yifei/heliolune/effect/SunMoonHarmonyService.java` | 服务端驱动（`TickEvent.SERVER_POST`）。缓存下一个 `TOTAL` 日食（跳过偏食/环食/全环食）；在每个日全食最大食时刻的 ±0.01 天（±12 秒）窗口内，对**主世界、存活、生存或冒险模式且当地太阳与月亮都位于地平线上**（真实天文模型判定）的玩家各发放一次 1200 tick（60 秒）buff（此项为 P5 当时行为；**v0.17 起**改为食日正午全局窗口 ±0.01 天、取消当地地平线门槛，所有主世界在线生存/冒险玩家各发放一次，见 §10）；同时打开 `Abilities.mayfly` 并同步客户端。每 tick 由 `reconcileFlight` 维持/清理由本 buff 授予的飞行能力（用持久实体标签 `heliolune_sun_moon_flight` 标记归属，能跨登出/重启恢复并正确清理）。只写服务器日志，不发送任何玩家侧提示。 |
| `common/src/main/java/github/yifei/heliolune/HelioluneServerConfig.java` | 服务端配置 `config/heliolune-server.properties`：`enabled`（默认 `true`）、`duration_seconds`（默认 60，允许 1–600，越界夹紧），首次读取自动生成默认文件，解析失败回退默认。 |
| `common/src/main/java/github/yifei/heliolune/mixin/LivingEntityMixin.java` | 抗性提升 III 的伤害乘算（排除 `BYPASSES_EFFECTS` / `BYPASSES_RESISTANCE` 伤害）；已登记到 `heliolune.mixins.json` 的 `mixins` 列表。 |
| `common/src/main/java/github/yifei/heliolune/Heliolune.java` | 注册效果 `heliolune:sun_moon_harmony` 与 `TickEvent.SERVER_POST` 回调；提供 `Heliolune.id(path)`。 |
| `common/src/main/resources/assets/heliolune/textures/mob_effect/sun_moon_harmony.png` | 18×18 效果图标：从 `textures/environment/sun.png` 与 `moon.png` 合成的真实太阳+月亮图案（深蓝描边、透明背景）。 |
| `assets/heliolune/lang/zh_cn.json` / `en_us.json` | `effect.heliolune.sun_moon_harmony`：日月同辉 / Sun-Moon Harmony。 |

### 2.1 效果对照

| 用户要求 | 实现方式 | 数值 |
|---|---|---|
| 创造飞行 | 效果期间 `Abilities.mayfly=true`（`flying` 由玩家操作控制），不授予 `instabuild` 或 `invulnerable` | 60 秒可配置 |
| 力量 V | 自定义效果属性 `ATTACK_DAMAGE`，`ADD_VALUE` | +15.0 攻击伤害（3.0×5） |
| 饱腹 | 效果 tick 每 20 tick 调用 `FoodData.eat` | 每秒 +1 食物值、+1 饱和度参数（等同饱食 I） |
| 速度 III | 自定义效果属性 `MOVEMENT_SPEED`，`ADD_MULTIPLIED_TOTAL` | +60%（0.2×3） |
| 抗性提升 III | `LivingEntityMixin` 在 `getDamageAfterMagicAbsorb` 返回前乘算 | 受到伤害 ×0.4（减免 60%） |
| 只显示该 buff 图标 | 不调用/注册任何原版 `MobEffect`；效果的 `MobEffectInstance` 参数 `showParticles=false, showIcon=true` | 状态栏仅显示“日月同辉”图标与倒计时 |

### 2.2 触发规则

- 时间：只在**日全食（TOTAL）**最大食时刻触发，不是随机概率；偏食、环食、全环食不触发。
- 窗口：最大食前后各 0.01 游戏日（约 12 秒真实时间，按原版 20 tick/秒），窗口内每 tick 检查，后加入的玩家也能获得；每名玩家每个日食最多一次。
- 对象：仅主世界（Overworld）中在线的生存/冒险模式玩家；创造/旁观、其他维度不发放。
- 位置条件：该玩家所在世界坐标映射到 Local 观测点后，真实天文模型的太阳与月亮高度角都大于 0（“日月同辉”字面条件）。（v0.17 起此位置条件已取消，详见 §10）
- 日志：仅服务端日志 `Heliolune sun-moon harmony granted to <player> for <ticks> ticks (total solar eclipse day=<day>)`；日月同辉本身不发任何玩家提示（仅由日全食触发；血月通知为后续 v0.13 功能，不影响此机制；v0.16 全食聊天安全传送坐标消息见 §9）。

## 3. 服务端配置

文件：`config/heliolune-server.properties`（首次使用生成）

```properties
# Whether the Sun-Moon Harmony buff is granted during a total solar eclipse.
enabled=true
# Duration of the buff in seconds (1-600).
duration_seconds=60
```

- 配置在首次读取后缓存；P6 起可执行 `/heliolune reload` 热重载，修改后无需重启（或重启游戏/服务器生效）。
- 客户端配置 `config/heliolune-client.properties` 保持原有渲染选项（默认太阳 20×、月亮 40×、质量 HIGH）；本机制不新增客户端开关。

### 3.5 P5 其余月亮事件与玩法（2026-12-16）

模型：`common/src/main/java/github/yifei/heliolune/astronomy/MoonEventModel.java`（纯模型，确定性判定）。视觉：`HelioluneSkyState` 每游戏日缓存事件状态并输出 `moonVisualScale`/`moonEventTint`，`HelioluneSkyRenderer` 与 `celestial.fsh` 消费。玩法：`common/src/main/java/github/yifei/heliolune/gameplay/HelioluneGameplayService.java`（服务端 `TickEvent.SERVER_POST`）与各 Mixin。

| 事件/机制 | 判定或规则 | 玩法与视觉 | 配置键（默认 true） |
|---|---|---|---|
| M09 超级月亮 | 满月且月距 ≤ 56.6 地球半径 | 满月视直径 ×1.14、亮度 ×1.30；生存/冒险玩家获得跳跃提升 I 等效（`JUMP_STRENGTH` +0.1）与摔落伤害 −25%（`FALL_DAMAGE_MULTIPLIER` ×0.75） | `low_gravity_enabled` |
| M10 微月 | 满月且月距 ≥ 63.0 地球半径 | 视直径 ×0.86、亮度 ×0.78；新月/微月敌对生成权重 +15% | —— |
| M11 蓝月 | 同一虚构历法月内第二次满月 | 月盘冷蓝调（×0.88/0.94/1.08）；生存/冒险获得幸运 I；钓鱼稀有战利品额外判定一次（仅保留稀有结果，普通鱼不翻倍）；附魔等级需求 −1（最低 1） | `blue_moon_luck_enabled`、`blue_moon_enchant_discount_enabled`、`blue_moon_fishing_enabled` |
| M12 黑月 | 同一虚构历法月内第二次新月 | 敌对生成亮度阈值放宽 1 | `black_moon_spawn_enabled` |
| M13 丰收月 | 最接近虚构历法 9 月 22 日秋分的满月 | 月盘橙金色（×1.16/0.96/0.76）；作物随机刻额外成长判定（4% 每次）；动物繁殖冷却减半（`setAge(3000)`） | `crop_growth_enabled`、`breeding_enabled` |
| M14 猎户月 | 丰收月后的下一次满月 | 月盘橙红色（×1.16/0.84/0.68）；怪物基础经验 +10% | `hunters_moon_xp_enabled` |
| M16 血月（月全食） | 月全食全食阶段（u2–u3） | 血月：敌对生成权重 ×3、全局敌对上限 +50%；新生成怪物速度 +20%、伤害 +15%、10% 概率获得无声抗性 I（5 分钟）；僵尸可破门；村民恐慌；禁止睡觉（返回无文本的 `OTHER_PROBLEM`）；月盘铜红（P3） | `blood_moon_gameplay`、`sleep_blocked_by_blood_moon` |
| 日全食玩法 | 最大食 ±0.01 天窗口 | 视为夜晚可刷敌对怪物；作物停止随机刻生长；动物繁殖暂停；与日月同辉共用窗口 | `blood_moon_gameplay`（G02/G03 组）、`crop_growth_enabled`、`breeding_enabled` |
| 满月日常 | 满月日 | 骷髅生成额外装备判定：满月 5%、血月 20%（已有装备不覆盖）；僵尸/骷髅/苦力怕生成权重 ×1.25；蓝月幸运 I/钓鱼/附魔 | `full_moon_equipment_enabled`、`monster_spawns_enabled` |
| 月亮事件提示 | 超级/微月/蓝月/黑月/丰收/猎户、血月（v0.13 起） | 按 `notifications_mode`（默认 `TITLE`：原版 `/title` 标题栏，标题+副标题+逐事件颜色；可选 `ACTIONBAR`/`CHAT`/`BOTH`/`OFF`）通知；普通月亮事件 1 次/玩家/事件/游戏日，血月在月全食 u2–u3 窗口实时通知；仅主世界玩家；**日食不产生标题/动作栏通知或未来预报**（v0.16 起全食窗口开始有一次可点击安全传送坐标聊天消息，`eclipse_warp_enabled` 可关；v0.17 起日全食为食日正午全局窗口） | `notifications_enabled`、`notifications_mode` |
| 总开关 | —— | 关闭后以上玩法全部停用（视觉渲染不受影响） | `gameplay_enabled` |

- 新增/修改 Mixin：`NaturalSpawnerMixin`、`NaturalSpawnerSpawnStateMixin`、`MonsterMixin`、`MobMixin`、`ZombieMixin`、`AbstractSkeletonMixin`、`AnimalMixin`、`BlockStateBaseMixin`、`CropBlockMixin`、`StemBlockMixin`、`ServerPlayerMixin`、`VillagerMixin`、`EnchantmentMenuMixin`、`FishingHookMixin`（均已登记在 `heliolune.mixins.json`）。
- 兼容性修复：`FishingHookMixin` 按 26.4 实际返回类型 `ObjectArrayList<ItemStack>` 重写 `@Redirect`；`CropBlockMixin` 不再依赖 loader 差异的 `getGrowthSpeed`，改用独立 4% 生长判定（NeoForge 方法签名为 `(BlockState, BlockGetter, BlockPos)`，Fabric 为 `(Block, BlockGetter, BlockPos)`）。
- 配置完整示例（`config/heliolune-server.properties`，旧文件缺少的新键自动取默认 `true`）：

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

## 4. 测试与构建

- 新增 `common/src/test/java/github/yifei/heliolune/effect/SunMoonHarmonyTest.java`（5 项）：
  1. 首个日全食日期存在且之前没有日全食；
  2. 中心线中点世界坐标处太阳和月亮高度角均 > 0，对跖点两者均 < 0；
  3. 触发窗口边界（最大食 ±0.01 天，含边界）；
  4. `dayOf(0)=0.25`、`dayOf(6000)=0.5`；
  5. 力量/速度/抗性数值常量为 15.0 / 0.6 / 0.4。
- 新增 `common/src/test/java/github/yifei/heliolune/astronomy/MoonEventModelTest.java`（5 项）：超级月亮/微月/丰收月/猎户月/蓝月/黑月判定、月全食窗口、日全食窗口、每日通知键集合（仅 6 个普通月亮事件，血月由玩法服务动态通知，日食不进每日键）。
- `mc_gradle :common:test --offline`：通过（共 25 项测试：12 项天文 + 3 项命令 + 5 项日月同辉 + 5 项月亮事件模型）。
- `mc_gradle build --offline`：Fabric 与 NeoForge 双端构建成功（17 tasks）。
- 产物：`fabric/build/libs/heliolune-fabric-0.1.0-SNAPSHOT.jar`、`neoforge/build/libs/heliolune-neoforge-0.1.0-SNAPSHOT.jar`。

## 5. 客户端实机验证（历史记录：v0.14 调整前模型，首次日全食 day=619.750039，world (-63010.5, 2125.1)）

测试存档由开发世界复制：生存模式（`GameType=0`）、时钟设为日全食最大食前 400 tick、玩家位于首次日全食中心线附近（太阳高度约 44°），关闭自动暂停。

### 5.1 Fabric（Iris 临时关闭，`--quickPlaySingleplayer P5Test`）

- 日志：`Heliolune server config loaded (enabled=true, durationSeconds=60)`、`Heliolune sun-moon harmony active (next total solar eclipse day=619.7500391047142)`、`Heliolune sun-moon harmony granted to HelioTester for 1200 ticks (total solar eclipse day=619.7500391047142)`；无崩溃。
- 截图观察（临时验证图）：生存模式背包界面右上角仅有一个状态效果“日月同辉”，带太阳+月亮图标与约 52 秒倒计时；无力量/速度/抗性/饱和等原版效果图标。

### 5.2 NeoForge（`--quickPlaySingleplayer P5Test`）

- 日志同样记录到 `granted to HelioTester for 1200 ticks (total solar eclipse day=619.7500391047142)`，无崩溃；游戏画面右上角显示唯一的太阳+月亮 buff 图标。
- 暂停保存后读取玩家 NBT 实证：
  - `abilities: mayfly=1, flying=1, invulnerable=0, instabuild=0`（创造飞行已授予，未获得无敌/瞬间破坏）；
  - `active_effects` 仅一项：`id=heliolune:sun_moon_harmony, duration=791, show_icon=1, show_particles=0`；`post_effects` 为空（无任何原版效果）。
- 验证后已恢复运行配置：`fabric/run/config/iris.properties` 的 `enableShaders=true`（光影包 ComplementaryUnbound_r5.10.1.zip），`fabric/run/options.txt` 与 `neoforge/run/options.txt` 的 `pauseOnLostFocus=true`；测试存档与临时截图/脚本已清理。

### 5.3 P5 其余机制启动验证（2026-12-16）

- 测试存档 `P5GameplayTest`（由开发世界复制，时钟设为 day≈14.5 超级月亮日，生存模式）分别复制到 Fabric 与 NeoForge 运行目录。
- **Fabric**（Iris 保持 `enableShaders=true`）：成功进入世界，无 Mixin 应用错误或崩溃。日志：
  - `Heliolune moon events active (day=14, events=[heliolune.event.supermoon])`
  - `Heliolune sun-moon harmony active (next total solar eclipse day=619.7500391047142)`
  - `Heliolune custom sky paused: an Iris shader pack is active ...`（因为 Iris 激活，超级月亮视觉本次未截取；测试时为白天，月亮在地平线下）。
- **NeoForge**：成功进入世界，无 Mixin 应用错误或崩溃。日志：
  - `Heliolune moon events active (day=14, events=[heliolune.event.supermoon])`
  - `Heliolune celestial shader active (quality=HIGH, sunScale=20.0, moonScale=40.0)`
  - `Heliolune sun-moon harmony active (next total solar eclipse day=619.7500391047142)`
- 修复的两处加载器差异：`FishingHookMixin` 的 `@Redirect` 返回类型、`CropBlockMixin` 的 `getGrowthSpeed` 签名（见 §3.5）。
- 验证后已清理 Fabric/NeoForge 的 `P5GameplayTest` 测试存档与 `.tmp` 临时截图/探测脚本；`iris.properties` 保持 `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`，两端 `options.txt` 的 `pauseOnLostFocus` 为 `true`。

## 6. 已知限制与后续

1. 仅主世界、生存/冒险模式发放；其他维度或创造/旁观玩家不参与（符合“短暂使生存/冒险玩家”要求）。
2. 触发位置要求太阳与月亮同时在地平线上（Local 观测点）。在日全食带附近通常满足；若玩家位于夜半球或日月之一落下，不会获得。（v0.17 起取消位置要求，改为全局正午窗口发放，详见 §10）
3. 效果时长 1–600 秒可配置；P6 起可 `/heliolune reload` 热重载，或重启生效。
4. 多人服务器中每个日食每名玩家只发放一次；若玩家在窗口内离线后重连，只要仍在窗口内会获得。
5. 飞行归属用持久实体标签识别：若其他模组在 buff 期间同时授予飞行，buff 结束时本模组只会清理自己记录授予的飞行；极少数跨模组叠加边界情况未逐项测试。
6. 抗性乘算只基于 `getDamageAfterMagicAbsorb` 的标准伤害管线；`/kill`、虚空、`bypasses_resistance` 类伤害不受影响（与原版抗性提升一致）。
7. 2026-12-16 增补的月亮事件与玩法已完成模型单测与 Fabric/NeoForge 启动验证（见 §5.3），但各玩法 Mixin 分支尚未逐项做长时间实机回归；未见 Mixin 应用错误。
8. 未实现项：M15 月份传统名、G11 夜间环境亮度/潜行判定联动、G04 的动物归巢与村民躲家细节、G01 的蓝月/黑月额外刷怪倍率（黑月仅放宽光照阈值）。G12–G14 随 P4 取消。
9. 新玩法默认开启；服务器管理员可通过 `heliolune-server.properties` 逐项关闭（配置缓存，修改后可 `/heliolune reload` 热重载，或重启）。
10. 光影包（Iris/Complementary）激活时自定义天空暂停，月亮事件的颜色/尺寸视觉不生效（玩法与提示不受影响）；光影包内自定义日月/日食桥接仍归 P7。
11. `/heliolune` 管理命令（status/trigger/skip/reload/verify/help/debug）已在 P6 实现，详见 `docs/P6-REPORT.md`。
12. v0.14 调整了月球轨道倾角（3.5°），§5 中的日食日期/坐标/日志（day=619.750039）为调整前历史验证记录；当前模型的首个日全食为 day=118.4911、最大食 day=619.7523，详见 §7。

## 7. v0.14 平衡与日全食可见性修复（2026-12-16）

### 7.1 日全食时太阳消失的修复

- **根因**：`HelioluneSkyState` 的日全食可见性判定使用原版视觉太阳方向 `sunDir.y() > 0.0`，且 `HelioluneSkyRenderer.renderSun` 在视觉太阳高度 `<-1°` 时提前返回。旧模型中首个日全食最大食时刻为 day 619.750039（日期小数 0.750，即游戏 18:00 日落边界），真实站心太阳/月亮仍在地平线上方约 44°，但视觉太阳角度刚好落到地平线下，于是 `coverage` 不置 1、太阳 billboard 被裁掉，画面中太阳完全消失。
- **修复**（`common/src/main/java/github/yifei/heliolune/client/HelioluneSkyState.java`）：全食判定改用真实站心太阳方向 `realSunDir.y() > 0.0`；进入全食时把渲染用太阳方向设为 `realSunDir` 并据此重算 `sunAlt/sunAz`（`renderSun` 的裁剪与其 billboard 位置随之使用真实方位），普通时段仍使用原版视觉升落角度。着色器/日冕分支未改，仍只渲染日全食并显示被月盘遮挡的暗盘与日冕。
- **运行验证**：Fabric 客户端临时世界 `SunFixTest`（day≈619.7523，中心线附近世界坐标 (-76712,120,14548)，spectator 观察，Iris 临时关闭）日志输出 `Heliolune total solar eclipse visible (day=619.7519583333333, realSunAlt=60.12913990039926 deg, coverage=1.0)`，无崩溃；确认全食分支命中且真实太阳高度 60°。桌面其他窗口遮挡导致本次抓帧未包含 Minecraft 画面，未取得可用截图。

### 7.2 全食与日月同辉频率调整

- **调整**：`common/src/main/java/github/yifei/heliolune/astronomy/OrbitalModel.java` 的 `MOON_INCLINATION_DEG` 由 `5.145°` 改为 `3.5°`。月相周期（29.530589 天）、月距与近/远地点、太阳模型均未变；只改变月球轨道与黄道夹角，因此日食/月食（尤其是全食）发生率提高，月相日期与普通月亮事件日期不变。
- **日月同辉**：v0.17 起改为全局正午窗口（`MoonEventModel.solarEclipseWindowCenter(greatestDay)` ±0.01 天），主世界在线生存/冒险玩家各发放一次，不再要求当地日月在地平线上（v0.14–v0.16 的“当地日月均在地平线上”为历史行为）。

### 7.3 当前事件概率（100 游戏年 = 36524 天模型模拟，确定性，非随机）

> 统计范围：从历元 day 0 起 100 游戏年，`EclipseCalculator`/`LunarEclipseCalculator`/`MoonEventModel` 确定性计算。日全食玩法/日月同辉只认 `TOTAL`（不含 `HYBRID` 全环食）。

| 事件 | 100 年次数 | 年均次数 | 平均间隔 | 日概率/说明 |
|---|---|---|---|---|
| 日全食（TOTAL） | 98 | 0.98 次/年 | 372.7 天 | 日月同辉/日食玩法触发事件 |
| 日全食+全环食（TOTAL+HYBRID） | 120 | 1.20 次/年 | 约 304 天 | 自然全食性质（HYBRID 不触发玩法） |
| 日偏食 PARTIAL | 131 | 1.31 次/年 | — | 全部日食共 368 次（3.68 次/年） |
| 日环食 ANNULAR | 117 | 1.17 次/年 | — | 全部日食共 368 次（3.68 次/年） |
| 全环食 HYBRID | 22 | 0.22 次/年 | — | 仅天文模型，不触发日全食玩法 |
| 月全食/血月（TOTAL） | 101 | 1.01 次/年 | 361.6 天 | u2–u3 窗口 |
| 月偏食 PARTIAL | 131 | 1.31 次/年 | — | 全部月食共 359 次（3.59 次/年） |
| 半影月食 PENUMBRAL | 127 | 1.27 次/年 | — | 全部月食共 359 次（3.59 次/年） |
| 满月 / 新月 | 1237 / 1237 | 12.37 / 12.37 次/年 | 29.53 天 | 每个朔望月各 1 次（各约 3.39% 游戏日） |
| M09 超级月亮 | 239 | 2.39 次/年 | 152.8 天 | 约 0.654% 游戏日（满月且月距 ≤56.6 ER） |
| M10 微月 | 235 | 2.35 次/年 | 155.4 天 | 约 0.643% 游戏日（满月且月距 ≥63.0 ER） |
| M11 蓝月 | 42 | 0.42 次/年 | 869.6 天 | 约 0.115% 游戏日（同月第二次满月） |
| M12 黑月 | 41 | 0.41 次/年 | 890.8 天 | 约 0.112% 游戏日（同月第二次新月） |
| M13 丰收月 | 100 | 1.00 次/年 | 365.2 天 | 约 0.274% 游戏日（最接近秋分的满月） |
| M14 猎户月 | 100 | 1.00 次/年 | 365.2 天 | 约 0.274% 游戏日（丰收月后的下一次满月） |
| 日月同辉（全局窗口） | 98 / 98 次日全食 | 0.98 次/年 | 约 372.7 天 | v0.17 起每次日全食窗口内主世界在线生存/冒险玩家各获得一次，不再依赖位置/地平线；旧固定出生点 45/98（0.45 次/年）为历史统计 |

- 11 年样本：日食 40（偏 14、环 13、全 12、全环 1）、月食 40（半影 15、偏 15、全 10）、超级月亮 23、微月 23、蓝月 5、黑月 5、丰收月 11、猎户月 11；固定出生点日月同辉 6/12（50%）。（日月同辉 6/12 与固定出生点 45/98 均为 v0.17 前的位置门槛历史统计）
- 当前模型前几次日全食 day：118.4911、619.7523、974.4562、1329.0368、1476.1652、1830.8028、2185.4304、2687.1321；前几次月全食 u2 day：102.9774、280.6192、457.4270、1137.2682、1491.5917、1668.0457。
- 旧模型（倾角 5.145°）对比：11 年日食 27（全 8、全环 1）、月食 27（全 6）；即全食频率约提升 1.5 倍。
- 提示规则（v0.14 当时）：日食（含日全食）零提示/零通报/零预报；血月与 6 个普通月亮事件按 `notifications_mode` 通知。v0.16 用户新增例外：日全食与血月全食窗口开始时主世界在线玩家收到一次可点击安全传送坐标聊天消息（`eclipse_warp_enabled` 独立开关），日食仍不发标题/动作栏通知与预报，详见 §9。v0.17 起日全食窗口为食日正午 ±0.01 天；日月同辉改为全局窗口发放、取消当地地平线门槛。

### 7.4 测试与最终验证

- `HelioluneAstronomyTest`：11 年日食/月食总数范围更新为 `30..55`，新增 `boostedInclinationRaisesTotalEclipseRates()`（倾角 3.5、11 年日全食 ≥11、月全食 ≥9）。
- 当前全量 **35 项**测试通过（`HelioluneAstronomyTest` 13、`HelioluneCommandTest` 8、`MoonEventModelTest` 5、`SunMoonHarmonyTest` 5、`HelioluneShaderPacksTest` 3、`HelioluneClientConfigTest` 1），0 失败。（v0.14 当时计数；当前 55 项见 §11/§12/§13/§14）
- 测试世界 `fabric/run/saves/SunFixTest` 与 `.tmp` 探针/截图已清理；`fabric/run/config/iris.properties` 恢复 `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`；两端 `options.txt` 的 `pauseOnLostFocus:true`。

## 8. v0.15 强制日全食传送到全食带与默认日月尺寸（2026-12-16；命令传送/观测带逻辑已被 v0.17 取代，以下为历史记录）

- **问题**：用户执行 `/heliolune force solar_eclipse` 后仍在出生点看到普通太阳。原因是 `trigger` 只把时钟拨到日全食最大食（当前模型首个 TOTAL 为 day 118.4911），不移动玩家；而出生点 (0,0) 在该次日食中只有偏食（食分约 0.150），全食带中心在约 x=-58908、z=-22009（lat 67.01°、lon -58.91°，真实太阳高度约 24.5°）。另外 Iris 激活且 `shader_mode=AUTO/VANILLA_PACK` 时自定义天空暂停，改用光影包/原版日月；要看到 Heliolune 日全食视觉需关闭光影或使用实验性 `shader_mode=NATIVE`。
- **命令修复**（`common/src/main/java/github/yifei/heliolune/command/HelioluneAdminCommand.java`）：`/heliolune trigger total_solar_eclipse` 与 `/heliolune force solar_eclipse` 在命令源为玩家时，先判断玩家当前位置是否已处于可见全食（`TOTAL`、全食时长 >0、太阳高度 >3°）；若不是，则从 `SolarEclipse.centerline()` 中选择满足可见条件且本地最大食与全局食甚相差 ≤ `TOTAL_SOLAR_WINDOW_DAYS`（0.01 天）的最长全食点，用 `getChunk` 加载区块并取 `MOTION_BLOCKING` 地表高度，把玩家传送到该点上方 0.1 格，令视角朝向真实太阳（yaw=`atan2(-sunDir.x, sunDir.z)`、pitch=`-asin(sunDir.y)`），把时间设为该点本地 `maxDay`，并在回复中追加视角提示（`heliolune.command.trigger.viewpoint`）。控制台/RCON 等非玩家源仍只设全局最大食时钟。
- **默认尺寸**（`common/src/main/java/github/yifei/heliolune/client/HelioluneClientConfig.java`）：`sun_size_scale` 默认由 `20.0` 调为 `40.0`，`moon_size_scale` 默认由 `40.0` 调为 `80.0`，允许范围仍为 0.25–256.0；两端运行配置同步为 40/80。仅在 `quality=HIGH` 且 `realistic_sizes=true` 时按真实角直径乘该倍率。
- **验证**：`mc_gradle :common:test --offline` 通过，当前全量 **36 项**测试（`HelioluneCommandTest` 9、`HelioluneAstronomyTest` 13、`MoonEventModelTest` 5、`SunMoonHarmonyTest` 5、`HelioluneShaderPacksTest` 3、`HelioluneClientConfigTest` 1），0 失败；新增 `forceSolarViewpointMovesSpawnIntoTheTotalityPath` 断言命令会把出生点玩家解析到中心线可见全食视点并朝向太阳。Fabric 客户端（Iris 临时关闭）实机加载含 `execute as @a at @s run heliolune force solar_eclipse` 的测试数据包后日志：`Heliolune client config loaded (quality=HIGH, realisticSizes=true, sunScale=40.0, moonScale=80.0, shaderMode=AUTO)`、`Heliolune celestial shader active (quality=HIGH, sunScale=40.0, moonScale=80.0)`、`Heliolune total solar eclipse visible (day=118.48965625, realSunAlt=24.498129262539727 deg, coverage=1.0)`，无崩溃；确认强制命令已把玩家移到全食带并进入全食渲染分支。
- **清理**：测试世界 `ForceEclipseTest`、`.tmp` 探针/脚本/备份已清理；`fabric/run/config/iris.properties` 恢复 `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`；两端 `options.txt` 的 `pauseOnLostFocus:true`。

## 9. v0.16 全食聊天可点击安全传送快捷功能（2026-12-16；观测带/可见带目标点已被 v0.17 取代，以下为历史记录）

- **用户需求**：全食（日全食与月全食/血月）时刻，聊天框给出安全坐标，点击即可传送。
- **实现文件**：
  - `common/src/main/java/github/yifei/heliolune/gameplay/HelioluneEclipseWarp.java`：全食窗口判定（日全食本地 `maxTotality` 时刻 ± `TOTAL_SOLAR_WINDOW_DAYS`（0.01 天）且本地可见；月全食 `u2Day..u3Day`）；每玩家每次全食只提示一次；目标点解析（太阳：从 `HelioluneAdminCommand.solarViewpointCandidates` 的可见中心线点中按全食先/本地优先选取；血月：在月食可见经度带、`moonAltitudeDeg >= 15` 的候选点中选取）；安全落点校验（加载目标区块、扫描目标列及附近 8 格半径，要求落脚方块可站立且脚/头空间无碰撞与流体，过滤岩浆块/火/仙人掌/细雪/营火/浆果丛/凋灵玫瑰/滴水石/孢子花/蜘蛛网等危险方块，检查 `worldBorder.isWithinBounds` 与建筑高度，优先目标列、失败就近搜索安全点）；`teleportTo` 传送前清理 `stopRiding()`，成功后清理 `resetFallDistance()`；`warp(ServerPlayer, MinecraftServer)` 重新校验窗口（`warpAvailable`）、主世界维度（`player.level().dimension()==Level.OVERWORLD`）、生存/冒险模式（`player.isSpectator()` 检查作为拒绝条件）、目标安全后再传送；日志 `Heliolune eclipse warp target resolved (...)`、`Heliolune eclipse warp used (...) / prompt sent (...)`。
  - `common/src/main/java/github/yifei/heliolune/command/HelioluneEclipseWarpCommand.java`：顶层无权限命令 `/heliolune_eclipse_tp`（`Commands.literal("heliolune_eclipse_tp")`，非管理员 2 级命令要求）；支持玩家源，按 `WarpResult.status()` 返回成功/失败提示（创造/旁观、窗口外、非主世界、无安全点、传送失败等）。
  - `common/src/main/java/github/yifei/heliolune/HelioluneServerConfig.java`：新增独立配置 `eclipse_warp_enabled=true`（默认开启，可热重载，与 `notifications_enabled`/`notifications_mode` 分离）。
  - `common/src/main/java/github/yifei/heliolune/HelioluneGameplayService.java`：`tick` 中调用 `HelioluneEclipseWarp.tick(server, overworld, day)`；日食仍不进入标题/动作栏通知分支，月亮事件/血月通知保持不变。
  - `common/src/main/java/github/yifei/heliolune/Heliolune.java`：注册 `HelioluneEclipseWarpCommand`。
  - 聊天消息：中英文键 `heliolune.eclipse.warp.solar` / `.lunar`，带逐事件颜色、下划线、`HoverEvent.ShowText` 与 `ClickEvent.RunCommand`（命令 `heliolune_eclipse_tp`，按原版聊天点击约定不带 `/`），消息内包含安全坐标；悬停文本键 `heliolune.eclipse.warp.hover`。
  - 数据安全：点击后不是客户端传送，而是执行服务端命令并再次完成全套校验；创造/旁观者或非主世界玩家即使收到消息也无法传送。
- **测试**：`mc_gradle :common:test --offline` 通过，当前全量 **38 项**测试 0 失败：`HelioluneCommandTest` 11（新增 `eclipseWarpChatMessageHasClickableCommandAndHover`、`lunarViewpointCandidatesFaceTheRealMoonAboveTheHorizon`、顶层命令/无权限/配置解析断言）、`HelioluneAstronomyTest` 13、`MoonEventModelTest` 5、`SunMoonHarmonyTest` 5、`HelioluneShaderPacksTest` 3、`HelioluneClientConfigTest` 1。
- **Fabric 实机验证**（临时世界 `WarpEclipseTest`，生存模式，数据包在 `load` 函数执行 `execute as @a at @s run heliolune force solar_eclipse` 与 `execute as @a at @s run heliolune_eclipse_tp`，Iris 临时关闭；验证后已恢复配置并删除临时世界）：
  - `Heliolune server config loaded (enabled=true, durationSeconds=60, gameplayEnabled=true, leapRule=EVERY_4_YEARS, notificationsMode=TITLE, eclipseWarpEnabled=true)`
  - `Heliolune eclipse warp target resolved (type=solar, day=118.491092126951, x=-59610, y=73, z=-20615)`
  - `Heliolune eclipse warp used (player=HelioTester, type=solar, day=118.491092126951, x=-59610, y=73, z=-20615)`
  - `Heliolune total solar eclipse visible (day=118.48963541666667, realSunAlt=24.495056131343 deg, coverage=1.0)`
  - `Heliolune eclipse warp prompt sent (type=solar, day=118.491092126951, x=-59610, y=73, z=-20615, players=1)`
  - 客户端聊天收到 `日全食进行中！点击这里传送到安全观测点：-59610, 73, -20615`（控制台行有乱码但内容一致）；无模组崩溃，日志无异常；未用鼠标实际点击（点击事件与命令由单测回归）。
- **清理**：删除 `fabric/run/saves/WarpEclipseTest` 与 `.tmp` 临时备份/脚本；`fabric/run/config/iris.properties` 恢复 `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`；两端 `options.txt` 恢复 `pauseOnLostFocus:true`。
- **规则说明**：本功能是用户明确要求的日食提示例外（仅“全食窗口开始”一次聊天坐标消息，可配置关闭）；日食不发送标题/动作栏通知、无任何未来预报，数据包仍不能覆盖日食 ID；客户端渲染层仍无任何 UI/通知音效。

## 10. v0.17 全局日全食简化（2026-12-16）

- **用户需求**：用户反馈执行强制日全食后即使站在“最佳观测角度”看到的仍是普通太阳，要求放弃 Local/真实观测带理论，日全食改成“在哪里都一样、跟原版一样，只是相当于添加了事件”——任意位置都能看到被月盘遮住的太阳与日冕。
- **实现口径**：不再用玩家坐标/真实站心日月方向判断或渲染日全食；日全食统一为**食日正午全局窗口**：每个 `TOTAL` 日食在其历法日正午 `floor(greatestDay)+0.5` 前后 `MoonEventModel.TOTAL_SOLAR_WINDOW_DAYS=0.01` 天（±12 秒）内全局生效，所有主世界玩家同时看到相同全食。Local 中心线与站心几何 (`EclipseCalculator.localCircumstances`/`SolarEclipse.centerline()`) 仅保留为天文模型与调试接口。
- **实现文件**：
  - `common/src/main/java/github/yifei/heliolune/astronomy/MoonEventModel.java`：新增 `solarEclipseWindowCenter(double greatestDay)`、`totalSolarEclipseWindowCenter(long calendarDay)`、`isTotalSolarEclipseWindow(double day)`；`evaluate(day)` 的 `totalSolarEclipse` 改用全局窗口。
  - `common/src/main/java/github/yifei/heliolune/client/HelioluneSkyState.java`：按日缓存全食窗口中心；窗口内 `coverage=1.0`、`moonRadiusRatio=max(1.02, actual)`、`solarMoonX/Y=0`；沿用原版视觉 `sunAngle/moonAngle` 方向与高度角，不再切到真实站心 `realSunDir`。全食日志 `Heliolune total solar eclipse visible (day={}, sunAlt={} deg, coverage={})`（旧日志字段 `realSunAlt` 已改为 `sunAlt`）。全食窗口外不渲染遮挡。
  - `common/src/main/java/github/yifei/heliolune/client/HelioluneSkyRenderer.java`：`renderMoon` 的跳过条件仅保留 `eclipseObscuration()>0`（太阳高于 -1°），移除日月角距误跳过。
  - `common/src/main/java/github/yifei/heliolune/astronomy/OrbitalModel.java`：倾角保持 v0.14 的 `3.5°`（概率统计不变）。
  - `common/src/main/java/github/yifei/heliolune/gameplay/HelioluneGameplayService.java`：`isTotalSolarEclipseAt` 按日缓存全局正午窗口。
  - `common/src/main/java/github/yifei/heliolune/effect/SunMoonHarmonyService.java`：触发窗口以食日正午为中心；`grantForEclipse` 取消 `isSunAndMoonUp` 位置门槛，主世界生存/冒险在线玩家在每次日全食窗口各获得一次（`isSunAndMoonUp` 仅留作接口/测试）。
  - `common/src/main/java/github/yifei/heliolune/command/HelioluneAdminCommand.java`：删除 `SolarViewpoint`/`solarViewpoint*`/`findSolarEclipseEvent`/`teleportToViewpoint`；`trigger total_solar_eclipse` 与 `force solar_eclipse` 只把时钟设到 `solarEclipseWindowCenter(greatestDay)`，不传送、不改朝向；`findEventCenter`/`skipTargetDay`/`activeTotalSolar` 均用全局正午窗口（skip = 中心 + 0.02 天）。
  - `common/src/main/java/github/yifei/heliolune/gameplay/HelioluneEclipseWarp.java`：删除 `LunarViewpoint`/`lunarViewpointCandidates`/观测带视点解析；快捷传送目标改为世界出生点 `(0,0)` 附近 8 格搜索安全落点（`SAFE_POINT_X/Z=0`、`SKY_LOOK_PITCH=-80.0F`、yaw 0）；`solarTargetFor` 的 `eventDay` 用正午窗口中心；`activeTotalSolar` 用全局正午窗口；保留每玩家每窗口一次可点击聊天消息（`/heliolune_eclipse_tp`）与服务端二次校验/安全落点/传送清理。
  - `common/src/main/java/github/yifei/heliolune/command/HelioluneEclipseWarpCommand.java`、`HelioluneServerConfig.java`、语言文件：`eclipse_warp_enabled` 独立开关保持；中英文 help/传送文案更新为“安全传送点”（删除 `heliolune.command.trigger.viewpoint`）；数据包保护日食 ID 规则不变。
- **测试**：`mc_gradle :common:test --offline` 通过，全量 **38 项**测试 0 失败：`HelioluneCommandTest` 11（`triggerAndSkipQueryHelpersUseAstronomicalModel` 改为断言窗口中心/中心+0.02；`forceSolarViewpointMovesSpawnIntoTheTotalityPath` 替换为 `forceSolarEclipseUsesGlobalNoonWindow`；新增 `globalTotalSolarEclipseWindowsAreAnchoredAtNoon`；删除 `lunarViewpointCandidatesFaceTheRealMoonAboveTheHorizon`；保留 `eclipseWarpChatMessageHasClickableCommandAndHover`）、`HelioluneAstronomyTest` 13、`MoonEventModelTest` 5、`SunMoonHarmonyTest` 5（触发窗口围绕正午中心断言）、`HelioluneShaderPacksTest` 3、`HelioluneClientConfigTest` 1。
- **Fabric 实机验证**：测试世界 `GlobalEclipseTest`（从 `fabric/run/world` 复制，`world_clocks.dat` overworld `total_ticks=2838000` 即 day=118.5，出生点 `(0,146,0)` 向上看，`pauseOnLostFocus:false`，Iris 临时关闭），运行 `:fabric:runClient --offline --args=--quickPlaySingleplayer GlobalEclipseTest --username HelioTester` 正常进入世界、无崩溃：
  - `Heliolune server config loaded (enabled=true, durationSeconds=60, gameplayEnabled=true, leapRule=EVERY_4_YEARS, notificationsMode=TITLE, eclipseWarpEnabled=true)`
  - `Heliolune sun-moon harmony active (next total solar eclipse day=118.491092126951)`
  - `Heliolune celestial shader active (quality=HIGH, sunScale=40.0, moonScale=80.0)`
  - `Heliolune sky state active (day=118.501294..., phase=NEW_MOON, sunAlt=89.99, moonAlt=89.99, ...)`
  - **`Heliolune total solar eclipse visible (day=118.50129427083333, sunAlt=89.99, coverage=1.0)`**
  - 截图帧 `gex-0.png`（`.tmp` 临时抓帧，已清理）可见屏幕中央黑色太阳圆盘与明亮日冕环；随后帧随窗口结束恢复正常太阳，确认任意位置（出生点、正午）全食渲染生效。
  - 注：数据包自动执行 `force solar_eclipse` 的测试尝试因 `load`/`tick` 函数时玩家未加入/单机失焦暂停未触发，最终改用直设 `world_clocks.dat` 的 `total_ticks=2838000` 验证；此为该次测试手段限制，非模组问题。
- **构建与清理**：语言文件修改后最终 `mc_gradle :common:test --offline` 通过（38 项 0 失败，19:13 重跑），`mc_gradle build --offline` BUILD SUCCESSFUL（17 tasks，Fabric `heliolune-fabric-0.1.0-SNAPSHOT.jar` 3963470 字节 / NeoForge `heliolune-neoforge-0.1.0-SNAPSHOT.jar` 3962767 字节，19:13）；清理 `fabric/run/saves/GlobalEclipseTest`、`.tmp/gex-*.png`、`.tmp/capture-sunfix.ps1`、`.tmp/iris.properties.gexbak`、`.tmp/options.txt.gexbak`；恢复 `fabric/run/config/iris.properties` 为 `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`，恢复两端 `options.txt` 的 `pauseOnLostFocus:true`。
- **规则说明**：v0.17 是对此前 Local 观测带设计的用户指定简化（玩法/渲染不再按真实世界位置区分全食可见范围，不等同于现实天象的局地全食带）；日食仍无标题/动作栏通知、无预报，只有 v0.16 起的全食窗口可点击安全传送点聊天消息（`eclipse_warp_enabled` 可关）；数据包仍不能覆盖日食 ID。

## 11. v0.18 动态日全食与地心月食影几何修复（2026-12-16）

- **用户反馈**：① 强制血月时“见不到全食时刻，而是快结束了”；② 日全食“不是动态地被覆盖，而是直接消失”。两项均在本地实机与模型探针中定位并修复。
- **日全食动态遮挡**：
  - 新增 `common/src/main/java/github/yifei/heliolune/astronomy/SolarEclipseVisual.java`：`TOTALITY_PLATEAU_FRACTION=0.45`、`MIN_RADIUS_RATIO=1.02`，`record SolarShadow(double moonX, double moonY, double radiusRatio, double coverage)`，`at(double phase, double angularRadiusRatio)` 将窗口相位映射为月盘从日面一侧 `R+1` 移入、在 |phase|≤0.45 时保持全食（距离按比例压到 R-1 以内）、之后从另一侧移出；`coverage` 用两圆交面积计算（d≥R+1 为 0，d≤R-1 为 1，中间连续）。
  - `common/src/main/java/github/yifei/heliolune/client/HelioluneSkyState.java`：窗口内 `phase=(day-窗口中心)/TOTAL_SOLAR_WINDOW_DAYS`，由 `SolarEclipseVisual.at` 填 `solarMoonX/Y`、`moonRadiusRatio`、`coverage`；`coverage>=0.999` 才记录日志 `Heliolune total solar eclipse visible (day={}, sunAlt={} deg, coverage={})`；天空压暗/星点继续按 `coverage` 连续变化。
  - `common/src/main/resources/assets/heliolune/shaders/core/celestial.fsh`：太阳 pass 支持偏食月牙（`disc*moonDisc*eclipseActive*(1-totalMask)`）与全食暗盘/日冕（`totalMask`）；月盘从一侧滑过太阳盘面，不再瞬间开关。
- **月全食地心影几何**：
  - 根因：旧 `HelioluneSkyState` 用 `OrbitalModel.sunSkyDirection/moonSkyDirection`（站心、按玩家 x/z 投影）计算月食阴影；首个 TOTAL 月食 `greatestDay=103.01165` 时，出生点 lat=45/lon=0 的站心影距为 **2.67 R⊕**，大于本影半径 **2.64 R⊕**，但小于半影 **4.59 R⊕**，所以玩家看到的是食甚外/半影尾声；地心统一几何下影距仅 **0.363 R⊕**，完整处于本影内。
  - 修复：`HelioluneSkyState` 改用 `OrbitalModel.toLocalSkyDirection(OrbitalModel.sunVectorEr(sun).normalize(), day, lat, lon)` 与 `...moonVectorEr(moon)...` 计算 `lunarShadowX/Y`、`lunarUmbraRadius/lunarPenumbraRadius`，所有主世界位置看到相同的 `u2..u3` 全食阶段（仍保留三维一致的本地月盘方向投影）。
  - `common/src/main/java/github/yifei/heliolune/command/HelioluneAdminCommand.java`：`findEventCenter` 对 `blood_moon`/`lunar_eclipse`/`total_lunar_eclipse` 改返回 `u2Day()`（下一次与 force 当前均如此），`/heliolune force lunar_eclipse`、`/heliolune trigger blood_moon` 从月全食全食开始播放，而不是从食甚开始（`skipTargetDay` 仍在 `u3Day()+0.01` 结束）。
- **测试**：新增 `common/src/test/java/github/yifei/heliolune/astronomy/SolarEclipseVisualTest.java` 2 项（偏食→全食平台→复圆的 `moonX`/`coverage` 对称与单调性）；`HelioluneCommandTest` 血月中心断言更新为 `u2Day()`；`mc_gradle :common:test --offline` 通过，全量 **40 项**测试 0 失败（`HelioluneCommandTest` 11、`HelioluneAstronomyTest` 13、`MoonEventModelTest` 5、`SunMoonHarmonyTest` 5、`HelioluneShaderPacksTest` 3、`HelioluneClientConfigTest` 1、`SolarEclipseVisualTest` 2）。
- **Fabric 实机验证**：测试世界 `GlobalEclipseTest`（`fabric/run/world` 复制，`world_clocks.dat` overworld `total_ticks=2837770` 即 day=118.49041666666666，出生点 `(0,146,0)` 抬头 `pitch=-90`，Iris 临时关闭、`pauseOnLostFocus=false`，验证后恢复）运行 `:fabric:runClient --offline --args=--quickPlaySingleplayer GlobalEclipseTest --username HelioTester`，日志：
  - `Heliolune server config loaded (enabled=true, durationSeconds=60, gameplayEnabled=true, leapRule=EVERY_4_YEARS, notificationsMode=TITLE, eclipseWarpEnabled=true)`
  - `Heliolune celestial shader active (quality=HIGH, sunScale=40.0, moonScale=80.0)`
  - `Heliolune sun-moon harmony granted to HelioTester for 1200 ticks (total solar eclipse day=118.491092126951)`
  - `Heliolune eclipse warp target resolved (type=solar, day=118.5, x=0, y=146, z=0)` / `prompt sent (... players=1)`
  - **`Heliolune total solar eclipse visible (day=118.49548958333334, sunAlt=88.90157899559115 deg, coverage=0.9991193264762)`**（`19:24:09`，较进入世界时 day=118.4906875 晚约 5 秒，证明先经历偏食阶段；旧实现会在窗口开始即记 coverage=1）
  - 抓帧 `.tmp/dyn-30/34/37/40.jpg`：蓝天下太阳被月盘逐渐遮成月牙（偏食）；随后暗天空+黑色日面+明亮日冕（全食），确认“动态被覆盖”而非瞬间消失。后续抓帧因测试期间全屏/窗口操作出现重复全食画面，不影响该连续验证；临时世界、抓帧、脚本与配置备份已删除/恢复（Iris `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`，两端 `pauseOnLostFocus:true`）。
- **构建**：`mc_gradle build --offline` BUILD SUCCESSFUL（17 tasks；Fabric `heliolune-fabric-0.1.0-SNAPSHOT.jar` 3966227 字节、NeoForge `heliolune-neoforge-0.1.0-SNAPSHOT.jar` 3965524 字节）。

## 12. v0.19 日全食视觉重做、时钟稳定与日月同辉图标化（2026-12-16）

- 用户 m10143 反馈：语言文件清理排布；日全食“播放两次动画、挡住太阳的不是真实月亮、事件过于短暂、星星覆盖太阳、开始/结束月盘位置不真实、日冕不够真实”；日月同辉视觉要与 buff 图标一致。
- **视觉窗口/几何**：`common/src/main/java/github/yifei/heliolune/astronomy/SolarEclipseVisual.java` 常量改为 `VISUAL_WINDOW_DAYS=0.03`（±0.03 天≈72 秒）、`TOTALITY_PLATEAU_FRACTION=0.15`（全食平台约 10.8 秒）、`PATH_ANGLE_DEG=20.0`（右下进入/左上离开）、`MIN_RADIUS_RATIO=1.02`；`SUN_EXTENT` 2.2→3.2 防止起止裁切；新增 `TRIGGER_LEAD_DAYS=0.0002`、`visualStart(center)=center-0.03+0.0002`、`visualEnd(center)=center+0.03`。玩法窗口 `MoonEventModel.TOTAL_SOLAR_WINDOW_DAYS=0.01`、日月同辉、快捷传送判定保持不变。
- **时钟稳定**：`SolarEclipseTimeline`（`BACKWARD_RESET_DAYS=0.015`、`LARGE_JUMP_DAYS=0.25`、`Frame(day, phase, active, finished)`）跟随向前原始时钟、忽略小幅回跳；强制设时回跳仅在窗口内且 phase≤`RESTART_LATEST_PHASE=-0.9` 时重播；全食完成后闩锁；19:50 日志曾出现 118.470010→118.466833→118.470010 与 118.53→118.502458 回跳导致重播，修复后同一窗口只在 20:26 出现一次 started/ended。
- **渲染**：`HelioluneSkyRenderer` 日全食用独立月亮 pass 以 `moon.png` 绘制（半径=太阳盘半径×`solarMoonRadiusRatio`、偏移=`(solarMoonX,Y)*sunDiscRadius`、类型 7），移除太阳着色器假月盘；普通月类型 5、日月同辉银月类型 6（太阳右下：右 1.15R、向下 1.0R、半径 0.80R）；`SkyRendererMixin` 先渲染星辰再太阳/月亮；`celestial.fsh` 重写日冕为盔状冕流/极区羽流/暗冕洞/细弱射线/红粉色球层/局部日珥，全食月面为近黑月照纹理（`albedo*vec3(0.120,0.125,0.145)+albedo²*vec3(0.012,0.013,0.017)` 及临边变暗）；修复 26.4 `DynamicGpuData` 复用统一矩阵导致的太阳/月亮参数串帧（`drawBody` 每次复制 `Matrix4f` 快照）。
- **命令**：`HelioluneAdminCommand.trigger` 对 `total_solar_eclipse` 设时钟到 `visualStart(center)`；`skipTargetDay` 日食改为 `visualEnd(center)+0.02`；事件显示名 `blood_moon` 复用 `heliolune.event.blood_moon`、`total_solar_eclipse` 复用 `heliolune.solar_eclipse.total`。
- **语言**：删除重复键 `heliolune.command.event.blood_moon` 与 `heliolune.command.event.total_solar_eclipse`（各语言 87 键），按 command/status/trigger/skip/reload/debug → warp → value → moon_phase → eclipse → verify → meteor_shower → event → effect 分组重排，中英键集一致。
- **测试**：`SolarEclipseTimelineTest` 8 项（含 `repeatedJitterDoesNotRatchetTheVisualClockForward`、`backwardCorrectionBelowTheWindowStartDoesNotEndTheShow`）、`SolarEclipseVisualTest` 3 项；全量 **49 项** 0 失败（`HelioluneCommandTest` 11、`HelioluneAstronomyTest` 13、`MoonEventModelTest` 5、`SolarEclipseTimelineTest` 8、`SolarEclipseVisualTest` 3、`HelioluneClientConfigTest` 1、`HelioluneShaderPacksTest` 3、`SunMoonHarmonyTest` 5）。
- **Fabric 实机**：隐藏窗口 1600×900、Iris 临时关闭，`world_clocks` day=118.49（`total_ticks=2837760`），日志序列：`visual started (day=118.49034375, coverage=0.7494137772799718)` → `total solar eclipse visible (day=118.49544791666666, sunAlt=88.89147031561973, coverage=0.9990075099111867)` → `sun-moon harmony granted to HelioTester for 1200 ticks` → `sun-moon harmony sky visual active` → `visual ended (day=118.53002083333334)`；Fabric 帧抓取确认偏食月牙（`v19-p-093/070/045/020.png`）→近黑真实月面+新日冕全食（`v19-p-000.png`）→复圆（`v19-p-020p/045p/070p/093p.png`）→窗口后太阳右下银灰伴月（`v19-p-108p/125p.png`，buff 图标左上太阳+右下月亮构图一致）。实机抓帧/临时钩子/调试日志均已移除。
- **构建**：`mc_gradle build --offline` BUILD SUCCESSFUL（17 tasks；Fabric 3971976 字节、NeoForge 3971273 字节）；测试世界 `V19EclipseTest`、截图、`.tmp` 临时文件已清理，Iris（`enableShaders=true`/`shaderPack=ComplementaryUnbound_r5.10.1.zip`）与两端 `pauseOnLostFocus:true` 已恢复。

## 13. v0.20 日食永久闩锁与星星缓慢淡入（2026-12-16）

- **用户反馈**（m11375）：日食仍有重复动画；星星的入场需要缓慢淡入，不能一瞬间出现。
- **根因**：v0.19 的 `SolarEclipseTimeline` 仍允许“向后回跳 ≥0.015 天且落在窗口开头（phase≤-0.9）”重播，并会在 `centerDay=NaN`/跨日后重置；暂停/卡顿造成的服务端时钟修正、以及日食活跃时 `force solar_eclipse` 把时钟拨回当前窗口开始都会命中该条件。星星亮度原先用 `smoothstep(0.90,0.995,coverage)`，在覆盖率快速越过阈值时几秒内突然全亮。
- **修复**：`SolarEclipseTimeline` 改为按 `eclipseCenter` 永久闩锁：同一日食忽略全部向后回跳、暂停/卡顿修正与跨日再入，只随向前时钟推进（`max`），`NaN` 无食日不清闩锁，只有新日食中心或切换世界才重开；`HelioluneAdminCommand.findEventCenter` 在 `fromDay>=visualStart(center)`（本次视觉已开始/结束）时改取下一次 TOTAL 日食，再让 `trigger solar_eclipse`/`force solar_eclipse` 跳到其 `visualStart`（不再倒退重播）。新增 `StarFadeEnvelope`（0.45→0.995 覆盖率目标、3 秒时间常数、最大步长 0.1 秒），`HelioluneSkyState` 逐帧平滑星星亮度、食后约 3 秒淡出并与原版星光取最大值。
- **测试**：`SolarEclipseTimelineTest` 10 项（动画整窗单次播放、小抖动、窗口前回跳、结束后修正、重复抖动不累积、暂停从食中点回跳到开头不重播、窗口开头回跳不重播、跨无食日再入仍闩锁且新中心 619.5 重开、同食前跳并闩锁结束、无食日恒为 inactive）；新增 `StarFadeEnvelopeTest` 2 项（渐入、食后缓退且不压暗原版星光）；`HelioluneCommandTest.forceSolarEclipseUsesGlobalNoonWindow` 更新为“窗口已开始后 force/trigger 返回下一次日食中心”。最终全量 **53 项** 0 失败（`HelioluneCommandTest` 11、`HelioluneAstronomyTest` 13、`MoonEventModelTest` 5、`SolarEclipseTimelineTest` 10、`SolarEclipseVisualTest` 3、`HelioluneClientConfigTest` 1、`HelioluneShaderPacksTest` 3、`StarFadeEnvelopeTest` 2、`SunMoonHarmonyTest` 5）。
- **构建**：`mc_gradle build --offline` BUILD SUCCESSFUL（17 tasks；Fabric 3973106 字节 / NeoForge 3972403 字节）。
- **Fabric 实机压力验证**（隐藏窗口 1600×900、Iris 临时关闭、`pauseOnLostFocus:false`，测试世界 `V20EclipseTest`，`world_clocks.dat` overworld `total_ticks=2837640` 即 day=118.485，出生点 `(0,146,0)` 抬头 -90°）：日志仅出现一次 `Heliolune solar eclipse visual started (day=118.48522916666667, coverage=0.5046300245783406)`（20:58:31）→ `Heliolune total solar eclipse visible (day=118.49544791666666, sunAlt=88.89147031561973 deg, coverage=0.9990075099111867)`（20:58:43）→ 服务端严重卡顿 `Can't keep up! Is the server overloaded? Running 224606ms or 4492 ticks behind`（21:02:22）→ 仅一次 `Heliolune solar eclipse visual ended (day=118.53001041666667, coverage=0.0)`（21:02:36）；即使客户端在服务端停滞/追赶期间时钟大幅回跳，也再未出现第二个 started 或 total visible，证明按中心永久闩锁在真实时钟回跳下生效；同日食窗口的 harmony 发放/传送提示恢复后各一次。验证后已删除测试世界与临时文件、恢复 Iris（`enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`）与两端 options（`pauseOnLostFocus:true`）；未做 v0.20 截图抓帧（v0.19 截图见 §12）。

## 14. v0.21 事件与日食查询性能修复（2026-12-16）

- 触发：用户反馈全食时刻感觉时间流速变慢、游戏卡顿、区块加载慢，并要求确认是否所有事件都存在该问题。
- 结论：**没有刻意设计时间减速**——代码中仅 `HelioluneAdminCommand` 用 `ServerClockManager.setTotalTicks` 跳时，`HelioluneServerConfig` 无时间流速/tick rate 项；卡顿来自服务端热路径的重复天文搜索。
- 根因与实测：`HelioluneGameplayService.bloodMoonEclipseAt(day)` 的缓存失效条件 `day < u2Day-0.5` 几乎每天成立，导致每次调用重跑 `LunarEclipseCalculator.nextLunarEclipse(day-1.0)`（约 2.67–3.3 ms/次）；该函数在默认开启的 `notifyEvents→notifyBloodMoon`（每 tick）、`VillagerMixin.tick`（每村民每 tick）、`NaturalSpawnerMixin.mobsAt` 每个怪物权重条目（`monsterSpawnWeight→isBloodMoonGameplay→isBloodMoon`）、`monsterCapMultiplier` 中反复调用；因此**平时与蓝月/黑月/丰收月/猎户月等事件也受该缺陷影响**。`HelioluneEclipseWarp.tick` 每 tick 调 `activeTotalSolar`/`activeTotalLunar` 无缓存重算日月食（`findSolarEclipses(calendarDay-1, calendarDay+2)` 日食日约 1.0–1.2 ms/次、正常日 0.14 ms；`findLunarEclipses(-1,+1)` 约 0.12–0.25 ms/次）。全食时 `MonsterMixin.isDarkEnoughToSpawn` HEAD 返回 true（G02）使白天刷怪尝试大增，放大上述开销；`SunMoonHarmonyService` 的 800 天扫描仅初始化/食后一次，`MoonEventModel.evaluate` 按日缓存，不是主因。
- 修复：`HelioluneGameplayService` 增加 `cachedLunarFromDay`，仅当缓存为空/`day > greatest+0.5`/`day < cachedLunarFromDay-0.5` 才刷新 `nextLunarEclipse(day-1.0)`（日全食/月食日共享，时钟回拨 0.5 天以上会刷新）；`HelioluneEclipseWarp` 的太阳/月食列表按 `floor(day)` 缓存，月食搜索范围改为 `[dayKey-1.0, dayKey+2.0]`（覆盖跨午夜 `u2`/`u3`），聊天消息只为未通知的主世界玩家构造；`BlockStateBaseMixin.randomTick` 先判断作物方块再查询停长规则。新增 `HeliolunePerformanceCacheTest` 2 项。
- 验证：55 项测试 0 失败；`mc_gradle build --offline` BUILD SUCCESSFUL（17 tasks，Fabric 3973324 / NeoForge 3972622 字节）；本轮为代码/单元测试与基准探针修复，未再启动 Fabric 客户端做实时 TPS 复测，运行配置未改动（Iris `enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`，两端 `pauseOnLostFocus:true`）。

## 15. v0.22 月全食（血月）午夜锚定修复（2026-12-16）

- 触发：用户反馈“月全食（血月）并不是月亮出来，而是太阳”。
- 根因：真实月全食时刻可落在任意钟点（探针：day 103.0117 在午夜、280.6540 在白天、457.4403 在上午、1137.2825 在清晨）；v0.17 后日月视觉沿用原版太阳/月亮角度（午夜月亮在头顶、正午太阳在头顶），强制血月跳到白天的真实食甚时显示的是太阳而不是月亮。
- 修复：`MoonEventModel` 新增 `lunarEclipseNightCenter=floor(greatestDay+0.5)` 与 `lunarEclipseC1Day/U2Day/U3Day/C4Day`、`lunarEclipseGeometryDay`、`isLunarTotalWindow`；`evaluate` 搜索范围扩为 `[calendarDay-2, calendarDay+3]` 并按 shifted 窗口判定；`HelioluneGameplayService`、`HelioluneEclipseWarp`、`HelioluneAdminCommand`（force/trigger 跳 shifted U2、skip 到 shifted U3+0.01、下一次事件按 anchored U2 > fromDay 选择）与 `HelioluneSkyState` 统一使用锚定窗口；`HelioluneSkyState` 月食视觉按最近午夜列表缓存、去掉真实相位接近满月的门槛、窗口内强制满月相位/照明 1.0 并用锚定几何计算地心本影/半影；红月渲染参数不变。
- 验证：`MoonEventModelTest` 扩为 6 项（新增锚定时钟午夜检查）、相关命令/性能缓存测试更新，全量 **56 项测试 0 失败**；`mc_gradle build --offline` BUILD SUCCESSFUL（17 tasks；Fabric 3974086 字节 / NeoForge 3973384 字节）；Fabric 实机测试世界 day=281.0（`total_ticks=6738000`，night 模式）日志 `sunAlt=-89.27..-85.70`、`moonAlt=+89.27..+85.70`、`shadowActive=true`、`umbra=2.6490687`、`penumbra=4.7120072`、`phaseFrac=0.5`，`blood-0`/`blood-3` 截图确认红色血月与月海；测试世界、截图、临时钩子、备份已清理，Iris（`enableShaders=true`、`shaderPack=ComplementaryUnbound_r5.10.1.zip`）与两端 options（`pauseOnLostFocus:true`）已恢复。
