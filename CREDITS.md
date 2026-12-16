# Heliolune 版权与素材来源

## 月面纹理

- 文件：`common/src/main/resources/assets/heliolune/textures/environment/moon.png`（2048×1024 等距圆柱月面反照率贴图；P3 起月相、明暗界线、地照、天平动与月食用着色器实时计算，不再使用 P2 的 8 帧横条）
- 原始来源：**Solar System Scope** — https://www.solarsystemscope.com/textures/
- 原始文件：`2k_moon.jpg`
- 作者：Solar System Scope
- 许可：**Creative Commons Attribution 4.0 International（CC BY 4.0）** — https://creativecommons.org/licenses/by/4.0/
- 修改：将 `2k_moon.jpg` 转为 PNG 并作为 `moon.png` 打包（像素尺寸保持 2048×1024）；着色器在 `assets/heliolune/shaders/core/celestial.fsh` 中按真实相位/天平动/月食参数实时采样该贴图。修改后的纹理同样按 CC BY 4.0 分发。
- 署名要求：任何再分发须保留上述“Solar System Scope（https://www.solarsystemscope.com/textures/）、CC BY 4.0、已修改”的说明。

## 太阳纹理

- 文件：`common/src/main/resources/assets/heliolune/textures/environment/sun.png`
- 来源：**Heliolune 自绘**，由 Python/Pillow 程序化生成（临边昏暗与细微米粒组织），未使用第三方素材；按项目 Apache License 2.0 分发。

## 明确未使用的素材

- 未提取 **Celestial Skys**（All Rights Reserved）的任何纹理或代码。
- 未提取任何光影包（Complementary Reimagined / Unbound、BSL、Photon 等）的纹理、着色器或配置。月面只参考 NASA/SDO 公共领域图像作为调色依据，未将其嵌入发行包。
- 未从原版客户端截图或资源包中复制美术资源。

## P5 效果图标

- 文件：`common/src/main/resources/assets/heliolune/textures/mob_effect/sun_moon_harmony.png`（18×18 RGBA）
- 来源：由项目自身的 `textures/environment/sun.png`（Heliolune 自绘）与 `textures/environment/moon.png`（Solar System Scope，CC BY 4.0，已修改）缩放/正射投影采样后合成，添加深蓝描边；月面部分继续遵循 CC BY 4.0 署名与“已修改”说明。

## 代码依赖与许可

| 依赖 | 许可 | 用途 |
|---|---|---|
| Minecraft 26.4（Mojang） | 专有最终用户许可 | 运行平台 |
| Fabric Loader / Fabric API | Apache-2.0 | Fabric 端 |
| NeoForge 26.4.0.32-beta | LGPL-2.1 | NeoForge 端 |
| Architectury API 23.2.3 | LGPL-3.0（Architectury 项目） | 多加载器抽象 |
| JUnit Jupiter 5.10.2 | EPL-2.0 | 测试 |

## 版本

- v0.1（2026-12-15）：随 P2 建立；记录月面纹理 CC BY 4.0 署名、太阳自绘说明与未使用素材声明。项目所有人署名将在 P8 发布前补充。
- v0.2（2026-12-15）：P3 改为单张月面 `moon.png` + 实时着色器；更新修改说明并移除已弃用的 `moon_phases.png`。
- v0.3（2026-12-15）：P5 新增效果图标 `sun_moon_harmony.png`，说明其由 `sun.png` 与 `moon.png` 合成。
