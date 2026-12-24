# MechanicianCombat-Forge（Forge 1.20.1 纯移植版）

![Minecraft 1.20.1](https://img.shields.io/badge/Minecraft-1.20.1-62b47a?style=flat-square)
![Forge 47.4.28](https://img.shields.io/badge/Forge-47.4.28-f16436?style=flat-square)
![Java 17](https://img.shields.io/badge/Java-17-ee9258?style=flat-square)

本仓库是 [OrcosD-art/MechanicianCombat](https://github.com/OrcosD-art/MechanicianCombat) 的 **Minecraft 1.20.1 / Forge 纯移植版**，与魔改版分仓维护：

| 仓库 | 用途 |
| --- | --- |
| `3128194922/MechanicianCombat-Forge` | 本仓库：上游功能与表现优先的 Forge 1.20.1 移植基线 |
| `3128194922/MechanicianCombat` | 魔改版：在本移植基线之上保留本地手感、动力剑与准心/腰射定制 |

目标是在 1.20.1 上尽量完整地保留上游的枪械、近战、战斗背包、机械师护甲、技能、动画和视觉反馈，同时把 1.21.1 专用 API 替换为 1.20.1 / Forge 可用的实现。

> **这不是上游 1.21.1 版本的等价发行版。** 本 Fork 与上游的模组 ID、网络协议、物品数据和依赖均不同，不能与上游 JAR 混装，也不能直接加载 1.21.1 世界。

## 与上游版本的主要差异

| 项目 | 上游 OrcosD-art/MechanicianCombat | 本 Fork |
| --- | --- | --- |
| Minecraft | 1.21.1 | **1.20.1** |
| 加载器 | NeoForge 21.1+ / Fabric | **Forge 47.x（基准 47.4.28）** |
| Java | 21 | **17** |
| 模组 ID / 命名空间 | `mechaniciancombat` | **`tkgun`** |
| 管理命令 | `/mechaniciancombat` | **`/tkgun`** |
| 物品数据 | 1.21.1 数据组件 | **1.20.1 `CompoundTag` / NBT** |
| 饰品与背包槽 | Accessories | **Curios 适配（旧背包 `back` 槽；r1614 底衣为 HEAD 装备槽与背包数据控制器）** |
| 风弹 | 1.21.1 原版风弹 | **自带 `tkgun:wind_charge`，不依赖额外风弹模组** |
| 可选联动 | Better Combat、Cloth Config | **Combat Roll、Shoulder Surfing、Cloth Config** |
| 世界兼容 | 1.21.1 世界 | **仅 1.20.1；不支持 1.21.1 世界降级** |
| 内容基线 | r1614 | **纯移植基线：r1614；不叠加魔改仓库的本地手感方案** |

由于模组 ID 和资源命名空间从 `mechaniciancombat` 改成了 `tkgun`，上游 1.21.1 的资源包、数据包、配方、标签和命令不能直接套用；跨版本联机也不可行。

## 已移植的玩法内容

除平台适配外，本 Fork 保留并接入了以下系统：

- **枪械与弹药**：破垒重炮、静谧风暴、专注/腰射、装填、过热、弹药环，以及熔铁弩矢、爆破弹、切割风弹、幽匿弹、玫瑰石英弹、霰弹等弹种。
- **近战与技能**：枢德之裁、动能剑、灵魂之锚、灵魂锁链、战旗、要塞技能及相关冷却、粒子、音效和第一/第三人称表现。
- **战斗背包**：单个战斗背包、改装台、背包核心、便携发射器、自动便携发射器、跳跃背包推进器、推进导弹舱；背包业务数据集成在机械师底衣控制器上，发射器与模块由职业专精技能树解锁。
- **机械师护甲**：底衣、胸甲、护腿、战靴、护甲零件、内衬显示与服务端能力判定。
- **召唤物与部署物**：机械师猎矛及固定炮台、动力剑相关实体等。
- **表现层**：GeckoLib 模型、PlayerAnimator 玩家动作、越肩相机、HUD、准星、枪口火焰、能量与命中特效。

上游的部分玩法数值、动作时序和资源名保持不变，以便整合包作者按原项目文档配置。

## 移植实现上的差异

### 平台与数据

- 注册通过 `RegistryBridge` 挂接 Forge `RegisterEvent`，生命周期与游戏事件分离。
- 网络改为 Forge 1.20.1 `SimpleChannel`，沿用服务端权威的弹药、伤害、冷却和状态机设计。
- 1.21.1 数据组件替换为 1.20.1 NBT，保留原有键含义，并处理换枪、重登、空弹匣和菜单关闭后的持久化。
- 客户端渲染、按键和相机代码与专用服务端隔离，专用服务端不会加载 `net.minecraft.client.*`。

### 依赖替换

- **Accessories → Curios**：旧版 Accessories 背包兼容层映射到 Curios `back` 槽，`cape` 标签映射到 `charm` 槽；r1614 的机械师底衣改为 HEAD 装备槽并作为背包数据持久化控制器，护甲模块存于底衣控制器。
- **原版风弹 → 自带风弹**：1.20.1 没有原版风弹，因此新增 `tkgun:wind_charge` 物品、实体、方块交互、击退和坠落保护逻辑。
- **熔铁弩矢**：按 r1614 保持不可附魔并持续清除已有附魔；Forge 1.20.1 主手近战属性对齐三叉戟（攻击 9.6、攻速 -2.9），保留撞方块后 50% 消失的规则。
- **Combat Roll / Shoulder Surfing**：作为可选联动接入；未安装时不影响模组基础功能。

### 渲染与动画

- 1.21.1 的部分渲染管线、后处理和动画接口在 1.20.1 不存在，相关效果改为 GeckoLib、`PoseStack` / `BufferSource` 和手写状态同步实现。
- 玩家骨骼动作通过 PlayerAnimator 与自定义姿态桥接；猎矛部署等动作直接解析上游动画资源，避免依赖 1.21.1 的动画注册表行为。
- 受平台能力限制，个别特效的层次、遮挡和过渡不会与 1.21.1 逐帧一致。

## r1055 / r1071 已接入内容

- 玩家常态动作体系、动作平滑和第一/第三人称镜头过渡。
- 斩击命中五帧序列图与第一/第三人称特效层。
- 动能剑 `GS_ATK_2-5 / 3-5 / 4-5` 右键特殊分支、`rotate_effect` 旋转特效和专属 spark。
- 近战命中立即击退与镜头震动。

## r1256 → r1421 新增内容

- 驱雷怒钢雷锤：四段 `GH_ATK_1..4`、长按右键 GH-EX、四阶段蓄力/击飞、雷击溅射与专属 HUD。
- 破垒重炮迫击模式：弹道预览、8 发弹药消耗、空爆与 8 枚散布子弹，绑定跳跃键切换。
- 通用重炮遣迫胶囊与三变体空降仓：容器内胶囊/重炮右键绑定，召唤天线空投，落地冲击，空手取回重炮。
- 逐岚之罡 EX 连段：`GS_ATK_6_EX` 空中拉取、`EX2` 零重力蓄势、`EX3` 落地爆发。
- 机械师全套战甲连续减伤：每次受击 +8%，上限 64%，5 秒后逐秒衰减；战甲不可附魔、无耐久消耗。
- 新增 r1256/r1387/r1400/r1403/r1421 的模型、动画、贴图、音效与语言资源。

## r1421 → r1614 新增内容

- 机械师五职业专精技能树、装备改装界面与按钮交互；护甲模块和护甲台数据统一由 HEAD 底衣控制器承载。
- 战斗背包数据迁入底衣控制器，旧 Accessories/Curios 背包数据可迁移；移除 17 种旧颜色背包变体，仅保留单一 `combat_backpack`。
- 静谧风暴空中坠击、推进器音频与推进器能量 HUD、跳跃背包 `jump_fly` / `jump_cd` 动画与导弹冷发射更新。
- 破垒重炮迫击炮/专注装填修复、统一三把重炮图标、重炮副手激活与 F5 视角切换保护。
- 按 r1614 补齐全部 common / client mixin 清单（含 `FireworkRocketEntityAccessor`、`HelmetOxygenPauseMixin` 等），并保留 Combat Roll / Shoulder Surfing 可选联动门控。

> 以上为源码与资源层移植；实机验收结果见下方“当前状态与验证结果”。

## 当前状态与验证结果

- `gradlew build --offline`（含静态资源、注册表与网络契约）通过。
- `gradlew runGameTestServer --offline`：74/74 GameTest 通过。
- `0.8.11-r1614-pure` 修复普通附魔盔甲穿入装备槽后附魔被清空：护甲减伤 tick 会把四个
  装备槽交给机械师装备的清理工具，两个 `stripEnchantments` 原本只检查非空，因而每 tick
  删除任意盔甲的 `Enchantments` / `StoredEnchantments`。现加入 `MechanicianArmorItem` /
  `MechanicianUndersuitItem` 类型门禁，只清理机械师装备自身的非法附魔；新增 GameTest
  同时验证普通钻石胸甲保留保护 IV 与耐久 III、机械师装备仍持续清非法附魔。最终 JAR
  SHA256 `AFAB4803A247C2A68771C351F8D210CEB247C4BF678DCA914048D18BED481E2C`，
  开发端与 `TestClient` 一致；隔离桌面实机穿戴后读取 `ServerPlayer` 胸甲槽，Protection IV
  与 Unbreaking III 均保留，`isolatedDesktopReady=true`、`focusOwnedByTest=false`。
  证据：`Docs\Evidence\20261224-enchant-armor-fixed03\summary.json`。
- `0.8.10-r1614-pure` 修复使用 `NEW_ENTITY` 的公告板缺少 overlay/normal，导致
  `Not filled all elements of the vertex` 在渲染线程崩溃的问题；已补齐斩击、旋风、技能火花、
  投射物命中、回旋攻击、背包锁定与动力剑火花共 7 个渲染器，并扩展
  `VertexConsumerEndContract` 检查顶点元素完整性。最终 JAR SHA256
  `526C3A6857172D9BF6A0B3C5CDA8EA367C5EA1F30BC086970D9AC1D620437AF7`，开发端与
  `TestClient` 一致；`TestClient` 自动近战演示完整执行 310 tick，逐岚之剑命中并击杀目标，
  日志无该顶点异常。证据：
  `Docs\Evidence\20261222-083646-mechaniciancombat-0.8.10-vertex-fix\summary.json`。
- `0.8.9-r1614-pure` 修复穿戴机械师盔甲后身体消失：Forge 1.20.1 的
  `VertexConsumer` 需要显式 `endVertex()`，补齐盔甲几何及审计出的同类遗漏共 13 处，
  新增 `VertexConsumerEndContract` 防回归；最终 JAR SHA256
  `3D615C9E4C457915A3F0669C99994A309673423E656A8DE4FE520FCC324AD4F0`。
  `TestClient` 已复验加载 `0.8.9-r1614-pure`：第三人称正/背面、第一人称和装备站
  预览均显示完整盔甲身体；装备站/背包/腰射演示仍 PASS（`fullSet=true→false`、
  `shotSeq 1→2→3`、`demo complete`）。证据：
  `Docs\Evidence\20261220-181700-armor-body-fix-0.8.9\summary.json`。
- `0.8.8-r1614-pure` 最终 JAR SHA256 为
  `6E1BB33C5E103AADF522DFF70D2F7D6CAF4B104DED4E63D999E20DC1D47926A4`（开发端与
  `TestClient` 一致），已完成 `TestClient`（Forge 47.4.28 / Java 17）实机验收：
  - 主演示 PASS：38 次动画切换、`Focus_ready`、8 段专注射击步骤、翻滚 2 次、滑铲 1 次、
    `spawn=true` 11 次、日志 `script complete`，`tkgun` 错误 0。
  - 装备站 / 背包页 / 腰射 PASS：两个自定义界面实际打开，`fullSet=true` →
    `unequipped fullSet=false`，静止/移动腰射 `shotSeq 1→2→3`，日志 `demo complete`，
    `tkgun` 错误 0。
  - 验收中修复：Curios `onUnequip` 原栈传参、着装台破坏掉落不复制模块、配方编辑器写入
    1.20.1 `recipes` 并可由 `RecipeManager` 重载、悬浮三叉戟重力与朝向、灵魂锚/战旗第一
    人称取消原版手、熔铁傀儡绑定/护卫/协战/跟随、熔铁弩矢禁附魔与近战属性、双语
    `tkgun.*` 别名与上游一致、HUD 图标 UV/界面淡入/背部 Molang 缓存等客户端兼容项。
  - 证据：`Docs\Evidence\20261220-161200-r1614-acceptance-0.8.8\summary.json`。
- `0.8.7-r1614-pure` 最终 JAR 已完成 `TestClient`（Forge 47.4.28 / Java 17）三组定向验收，
  两端 SHA256 为 `BFD3BF26EC26881BD72335375FD2F1110430EDB8D46E619A3CC901429475A664`：
  - 三把重炮（`bowgun` / `abyssal_ancient_cannon` / `veritas_et_justitia`）PASS：
    `options.txt` 的 `swapOffhand` 为 `unknown` 且旧 `key.tkgun.reload` 行已消失时，
    客户端首次 tick 也会回退到 `F` 并保存；三炮 F 激活 3/3、真实装填、右键瞄准、
    各出膛 1 发（`shotSeq 1→2 / 5→6 / 9→10`）、数字键收回 3/3。
  - 雷锤/动力剑攻击特效 PASS：Forge 粒子工厂由 23 补齐到 26（新增 `KILL_SPARK`、
    `MORTAR_AIRBURST`、`KINETIC_SWORD_EX3_DUST_PILLAR`）；以 GeckoLib `animationTick`
    驱动第一/第三人称与特效时钟，并给 1–2 帧特效窗口加步长回看；雷锤 GH-EX stage3/4
    顿帧速度对齐 `0.08`。实机覆盖雷锤 `ATK_1/2/3`、GH-EX stage4，动力剑 `ATK_1`、
    `GS_ATK_2-5`、`GS_ATK_6_EX` 与 `ATK_1..4`，截图确认雷击/雷云/刀光/伤害反馈可见。
  - 玩家动作与 X 键 PASS：空手走路/跳跃时 `holdingGun=false`、
    `PlayerLocomotionRigClient.shouldEvaluate=false`、`hasActivePose=false`，截图保持原版
    玩家姿势；Monsters Expansion 的 `key.monsterexpansion.roll` 与背包动作键同绑 X 时，
    新增 `BackpackActionKeyReservationMixin` 将冲突翻滚映射按下状态压制，按下 X 后
    `isDown=false` 且客户端状态保持无 `ROLL`。
  - 证据：`Docs\Evidence\20261220-135800-testclient-cannons-final`、
    `Docs\Evidence\20261220-140200-testclient-weapon-fx`、
    `Docs\Evidence\20261220-141200-testclient-noweapon-final`。
- `0.8.6-r1614-pure` 最终 JAR 已完成 `TestClient`（Forge 47.4.28 / Java 17）实机验收，
  两端 SHA256 为 `45063D507D6A2BD2B349EC22ED10235808C3BB408CFA9D175164C12191CC693E`：
  - 三把重炮（`bowgun` / `abyssal_ancient_cannon` / `veritas_et_justitia`）玩家输入链路 PASS：
    放入副手后按 F 激活 3/3、真实装填、右键瞄准 `CONSUME using=true`、各出膛 1 发
    （共 3 次 `spawn=true`）、数字键收回 3/3。修复了旧魔改版 `options.txt` 将原版
    `key.swapOffhand` 解绑为 unknown 导致三炮全部不可用的问题；客户端首次 tick 会把旧
    `key.tkgun.reload` 键位自动迁移回 `keySwapOffhand` 并保存。
- `0.8.5-r1614-pure` 基线（功能代码与 0.8.6 相同）已完成完整主演示、装备站/腰射、
  猎矛炮台与战旗 TestClient 验收：
  - 完整主演示 PASS：38 次动画切换、专注状态与 8 次专注射击记录、翻滚 2 次、滑铲 1 次、
    服务端 11 次真实出膛，日志无 tkgun Mixin/渲染异常。
  - 装备站/背包页/腰射演示 PASS：`EquipmentModificationScreen` 与统一装备树实际打开；
    真实装填 34 tick 后静止、移动腰射各出膛 1 发（共 2 发）。
  - 猎矛炮台演示 PASS：炮台生成并开火（`fireSequence=2`）。
  - 战旗演示 PASS：战旗生成并给予玩家吸收 / 力量各 175 tick。
  - 启动日志确认 Forge 注册 11 个实体渲染器、1 个方块实体渲染器、23 个粒子工厂。
- 0.8.5 客户端修复：ShoulderSurfing 5.x 事件钩子适配、Forge 渲染器/粒子前移注册、
  原生 `MenuScreens.register`、GeckoLib/MCLib Molang 兼容表达式、生产 SRG 瞄准鼠标注入。
- 0.8.6 修复：旧版 `key.tkgun.reload` → 原版 `key.swapOffhand` 键位迁移，恢复三把重炮的
  F 激活/装填链路；新增 `tkgun.demoCannons` 玩家输入链路验收驱动。
- 仍未覆盖：真人手动键鼠操作手感、多人联机远端同步与延迟、专用服务器全玩法回归，
  以及全部技能/弹种/背包发射器/灵魂锚的逐项人工画面验收；构建、GameTest 与自动演示
  不等同于这些范围全部通过。
- 上游 1.21.1 Fabric 对照构建位于 `E:\MinecraftProject\MyMods\UpstreamMechanicianCombat`，
  产物为 `build\libs\MechanicianCombat-1.0.0-upstream-r1614.jar`（SHA256
  `CBE038552035FF56B146B73AE6898A58AB2DA4F227BEDDD4C782623A00906688`）；该目录仅用于
  对照构建，不修改上游仓库，也未把 1.21.1 JAR 放入 1.20.1 客户端。
- 详细证据与避坑记录见根目录 `Docs/MechanicianCombatForge-r1614移植与验收.md`、`Docs/Pitfalls.md`。
- 已同步上游 r1614；1.20.1 与 1.21.1 的物品/数据/网络差异仍按平台适配处理（风弹与沉重核心兼容项见上）。
- 不提供 Fabric 构建，也不提供 1.21.1 → 1.20.1 的世界转换。

## 安装

**环境**

- Minecraft **1.20.1**
- Minecraft Forge **47.4.28**（`mods.toml` 要求 `[47.4.28,48)`）
- Java **17**
- 客户端与服务端都需要安装本模组

**必需前置**

| 模组 | 版本 |
| --- | --- |
| GeckoLib | 4.8.4+（Forge 1.20.1） |
| PlayerAnimator | 1.0.2-rc1+1.20-forge 或更高 |
| Curios API | 5.11.1+1.20.1 或更高 |

**可选前置**

| 模组 | 用途 |
| --- | --- |
| Combat Roll 1.3.3+1.20.1 | 翻滚与闪避联动；需要 Cloth Config 11.1.136+ |
| Shoulder Surfing Reloaded 4.21.0 / 5.x | 越肩视角与相机联动（已适配 5.4.0 事件钩子） |

不要同时安装上游 1.21.1 版本与本 Fork。

## 构建

需要 JDK 17。项目使用 Gradle 8.8 / ForgeGradle 6.0.54 和 Mojang 官方 1.20.1 映射。

```powershell
.\gradlew.bat build
```

离线环境可使用项目脚本绕过 ForgeGradle 的联网证书预检：

```powershell
.\tools\build-offline.ps1 -Task build
```

产物位于 `build/libs/`。文件名带 `-gametests` 的是测试模组，不要放入正式整合包。

## 文档

- [移植指导](docs/PORTING_GUIDE.md)
- [移植执行记录](docs/PROGRESS.md)
- [r1055 / r1071 移植记录](../../Docs/r1055-r1071-port-2026-11-25.md)
- [Forge 47.4.28 移植现状](docs/Forge-47.4.28移植现状与后续行动报告.md)
- [依赖锁定清单](docs/DEPENDENCIES.json)
- [近期修复记录](docs/fixes-2026-11-23.md)

## 署名与许可

玩法、美术资源与原始代码来自 [OrcosD-art/MechanicianCombat](https://github.com/OrcosD-art/MechanicianCombat)。本仓库仅做 Minecraft 1.20.1 / Forge 平台移植与适配，不重新授权上游美术资源；源代码元数据沿用 MIT，原始资源权利归原作者所有。
