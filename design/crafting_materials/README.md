# 机械师合成材料图标

这套图标按当前 `Mechanician Combat` 的机械、玫瑰合金、蕴魔与幽匿弹药主题绘制，采用 16×16 逻辑网格、左上受光和硬边 Alpha。

| 资源 ID | 中文名 | 合成定位 |
| --- | --- | --- |
| `mechanician_scrap` | 机械师废件 | 拆解与基础机械材料 |
| `precision_gear_set` | 精密齿轮组 | 背包改装台与运动模块 |
| `induction_coil` | 感应线圈 | 便携发射器、自动发射器与能源组件 |
| `fire_control_chip` | 火控芯片 | 自动索敌、瞄准与炮台组件 |
| `rose_alloy_plate` | 玫瑰合金装甲板 | 机械师护甲、重炮外壳与背包框架 |
| `ironfounder_rivet` | 熔铁铆钉 | 重型武器、炮台与背包结构连接 |
| `arcane_propellant` | 蕴魔装药 | 特殊弹药、爆破弹与推进剂 |
| `sculk_resonator` | 幽匿谐振片 | 幽匿弹、召唤天线与音爆组件 |

## 版本

- `v1/`：第一版，统一深色描边，每张 7～8 色，结构清楚、偏图示化。
- `v2/`：第二版，参照
  `D:\Download\USER\work\AModel\A1贴图2699` 的 16×16 物品；轮廓改为材质最深色，
  使用 12～15 色、局部高光与材质纹理，更接近参照图的手绘物品密度。
- `v3/`：第三版，参照
  `D:\Download\USER\work\saint11_pixelart_ebook_Release` 中形体、明暗、抗锯齿、
  颜色、轮廓、金属、机械、宝石和闪光教程；减少散点，改用大像素簇、暖光冷影与
  集中高光。
- `v4/`：第四版，以
  `D:\Download\USER\work\AModel\A1材质\4144_465_16x16_Modern_Items\4144_465+_16x16_Modern_Items`
  的 16×16 现代物品为源素材，保留其斜向构图、黑色外轮廓和高密度细节，再改造成
  本模组的八种合成材料。

当前运行时贴图已更新为 v4，并同步至 Fabric 与 NeoForge 的
`assets/mechaniciancombat/textures/item/`。四版都保留完整 PNG、item model 与
`manifest.json`。

## 美术约束

- 画布固定为 16×16，四周保留至少 1 像素透明边。
- Alpha 只使用 0 或 255，不使用柔和抗锯齿。
- v1 每张使用 7～8 个可见 RGB；v2 使用 12～15 个；v3 使用 7～12 个；
  v4 使用 8～13 个。
- 轮廓使用材质最深色，不使用纯黑，也不机械地封闭每一段外缘。
- 统一光向为左上；高光写在受光转折处，右下压暗面。
- 系列共享机械灰、玫瑰红、蕴魔紫和幽匿青四组识别色。

预览图：`v1/crafting_materials_preview.png` 与
`v2/crafting_materials_preview.png`、`v3/crafting_materials_preview.png`、
`v4/crafting_materials_preview.png`。四版总对照为
`v1_v2_v3_v4_comparison.png`。单图三底色与放大检查位于各自版本的 `previews/`。
