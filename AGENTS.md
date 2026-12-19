# MechanicianCombat-Forge 项目规范

## 定位

- 本仓库是上游 `OrcosD-art/MechanicianCombat` 的 Forge 1.20.1 纯移植版。
- 当前完成基线是上游 **r1614**；与魔改版 `3128194922/MechanicianCombat` 分仓维护。
- 除平台前置替换外，纯移植版不叠加魔改仓库的动力剑立场/热量、自定义准心或本地腰射方案。
- 上游 r1614 的源码、资源与 mixin 配置已同步；后续增量应通过可复现移植提交同步，不得用魔改版源码覆盖本仓库。

## 平台与依赖

- Minecraft 1.20.1、Forge 47.4.28、Java 17、官方 Mojang 映射。
- 模组 ID / 资源命名空间：`tkgun`。
- 已批准运行前置：GeckoLib 4.8.4、PlayerAnimator 1.0.2-rc1、Curios 5.11.1。
- Accessories 的 Forge 1.20.1 替换方案固定为 Curios `back`/`charm` 槽；r1614 的机械师底衣本体位于 HEAD 装备槽，背包业务数据以底衣控制器为准；这是环境适配，不属于玩法魔改。
- 客户端类与专用服务端隔离；公共类不得引用 `net.minecraft.client.*`。

## 实现约束

- 优先保持上游状态机、伤害帧、动画名、骨骼名、音效事件与持久化语义。
- 1.21.1 数据组件转换为 1.20.1 `CompoundTag`，不得丢弃业务键。
- 网络保持服务端权威：客户端只发送意图，服务端校验槽位、弹药、冷却和状态。
- Forge 注册统一使用 `DeferredRegister`；生命周期与游戏事件分开。
- 不引入兼容加载层或动态版本；依赖版本保持锁定。
- 保留作者署名与许可说明，不重新授权上游美术资源。
- 不在成品 JAR 中提供 `net.fabricmc.loader.api.FabricLoader` 等会被其他跨加载器库探测的 Fabric 类；可选 mod 检测统一使用 Forge `ModList.get().isLoaded(...)`，避免触发 Lithium/NanoLiveConfig 的 Fabric 分支导致启动崩溃。
- 以 vanilla 类为目标的 `@Inject`/`@Redirect` 不得设置 `remap = false`（仅外部 mod 目标可设），并需确认成品 `tkgun.mixin-refmap.json` 有对应的 SRG 映射；否则开发/GameTest 能过但生产客户端会报 `could not find any targets`。

## 验证与维护

- 静态构建：`gradlew.bat build --offline`，必须退出 0。
- 部署到开发端与测试端：`pwsh ..\..\Tools\Deploy-Mod.ps1 -Project MyMods\MechanicianCombatForge -Build`。
- GameTest：`gradlew.bat runGameTestServer --offline`（r1614 基线 64/64 通过）；构建成功不能替代实机玩法验收。
- 客户端验证只能在 `TestClient`，服务端验证只能在 `MinecraftServer`；禁止启动 `MinecraftClient` 做测试。
- 未在游戏内复现的改动必须标注“未验证”。
- 纯移植版与魔改版不得混用 JAR；两者共享同一模组 ID，切换前先移除另一端 JAR。

## 双版本关系

- 纯移植版：`E:\MinecraftProject\MyMods\MechanicianCombatForge` / GitHub `3128194922/MechanicianCombat-Forge`。
- 魔改版：`E:\MinecraftProject\MyMods\MechanicianCombat` / GitHub `3128194922/MechanicianCombat`。
- 上游功能更新先在本仓库完成 Forge 适配与构建，再按需合入魔改仓库；魔改仓库的本地保留项见其 `AGENTS.md`。
