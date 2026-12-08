# Lyra — CurseForge 简介中文审阅版

> 本文档为 [curseforge-description.md](curseforge-description.md) 的中文完整对照版，便于你审阅文案内容、结构与细节。实际上传 CurseForge 简介栏请使用英文版 [curseforge-description.md](curseforge-description.md)。
>
> **建议 CurseForge Summary（英文，≤250 字符）**：`A self-contained rendering, VFX, virtual-entity, and summoning library for Forge 1.20.1 & NeoForge 1.21.1 — featuring dynamic lights, HDR bloom, whole-model transparency, 3D trails, swept-OBB collision, path keyframes, and item rarities.`（239 字符）  
> **Summary 中文对照**：`面向 Forge 1.20.1 与 NeoForge 1.21.1 的自包含渲染、特效、虚拟实体与召唤框架前置库——内置动态光照、HDR 泛光、整体透明度、3D 拖尾、OBB 扫掠碰撞、路径关键帧与物品稀有度系统。`

---

> *驱动宇宙级 Boss 战、自定义着色器与高响应召唤物。面向现代 **Forge** 与 **NeoForge** 模组打造的自包含渲染、虚拟实体与战斗前置库。*

**Minecraft 1.20.1（Forge）与 1.21.1（NeoForge）· 内置 Registrate · 可选联动 GeckoLib 与 Iris / Oculus · 兼容光影**

---

## 模组简介

**Lyra** 是一款轻量、自包含的渲染、特效、虚拟实体与召唤框架前置库，为 **[Catalyst: Astrageldon（灾劫）](https://www.curseforge.com/minecraft/mc-mods/catalyst-astrageldon)** 等内容模组提供底层支持。

对**玩家**而言，Lyra 开箱即用，不添加多余的原版生存干扰内容，同时提供实时动态光照、HDR 泛光、无重叠伪影的整体透明度、光影实体阴影与可自由调节的客户端性能选项。

对**模组开发者**而言，Lyra 以统一精简的入口（`LyraAPI`）替代沉重的旧特效依赖栈——涵盖即时动态光照、RGBA16F 泛光合成、平滑 3D 拖尾与模型残影、OBB 扫掠虚拟实体、子刻路径关键帧、仆从/哨兵槽位管理、注册表驱动的物品稀有度渲染以及 1.20.1 Forge 现代兼容层。

---

## 渲染与特效管线

Lyra 自带原生动态光照与后处理特效管线，**不再需要 Photon、LDLib2 或 KilaGraph**。

### 实时动态光照（`LyraAPI.light()`）
- 支持每帧即时提交**点光源（Point）**与**聚光灯（Spot）**，提供链式参数配置（`at`、`direction`、`color`、`intensity`、`range`、`startRadius`、`sourceRadius`、`volumetric`、`shadows`）。
- 直接从场景深度缓冲重建表面世界坐标与法线，支持基于方块体素遮挡的软阴影与沿视线积分的体积散射。
- 按距离与强度排序并采用分块剔除（默认最多 **128 个可见光源**，每 64 像素分块最多 **32 个**），下一帧自动过期，避免对象泄漏。

### HDR 渲染目标与多级泛光（`HdrTarget` 与 `EffectPipeline`）
- 提供可复用的线性过滤 **`RGBA16F`** HDR 渲染目标（`HdrTarget.resize(...)`），自动保存并恢复调用方的帧缓冲、视口与 OpenGL 状态。
- 内置软阈值高亮提取与多级降采样/上采样 **Bloom 泛光**（`EffectPipeline.bloom(...)`，默认 5 级降采样、阈值 `1.001`、强度 `0.7`），保留原图 Alpha 且不增加额外遮挡。
- 提供预乘透明度合成（`EffectPipeline.composite(...)`）、全屏四边形绘制工具，以及面向光影自定义绘制层的 `IrisCompat.unlockDepthColor()`。

### 整体透明度与光影实体阴影
- **整体透明度（`WholeModelTransparency`）** — 将半透明模型收集至共享跨帧颜色/深度图集，按材质合批上传顶点与索引，彻底消除 Geo、JSON、虚拟实体与自定义模型自身的重叠透明伪影，同时保持硬件深度遮挡与 Lyra 动态光照集成。
- **Iris 与 Oculus 实体阴影** — 可选阴影通道联动（1.21.1 支持 **Iris `1.8+`** / 1.20.1 支持 **Oculus `1.7+`**），在光影实体阴影通道直接提交虚拟实体模型，不受玩家视野剔除影响，并提供可覆写的 `renderShadowModel` 钩子。

### 拖尾、残影、程序化特效与镜头抖动
- **Catmull-Rom 3D 拖尾** — 基于四元数球面插值的平滑拖尾构建器，内置三种形态：**丝带拖尾**（`RibbonTrailContext`，适合刀剑挥斩）、**圆锥拖尾**（`ConeTrailContext`，适合能量弹幕，支持 `.emissive()` 脱离方向光照）与**水滴拖尾**（`DropletTrailContext`，带半球圆润头部）。
- **模型残影（`LyraAPI.afterimage()`）** — 逐帧捕获模型姿态、材质、光照与世界坐标，并复用整体透明度管线平滑淡出，无需重算骨骼动画。
- **程序化特效构建器** — 多层 Alpha 梯度叠加的体积**激光**（`LyraAPI.laser()`）、确定性分叉**闪电链**（`LyraAPI.lightning()`）、体积发光**球体**（`LyraAPI.sphere()`）与独立 **JSON 静态模型**渲染器（`LyraAPI.model(...)`）。
- **批处理通用粒子（`LyraAPI.particle(level).generic(...)`）** — 支持中心/边缘双色 RGB、自转、阻力、缩放与随机抖动；服务端粒子按 tick 自动打包下发（`BatchedParticlesPayload`），大幅降低网络包开销。
- **镜头抖动（`LyraAPI.shakeCamera(...)`）** — 服务端广播、按距离线性衰减的第一人称俯仰/翻滚镜头震动，支持平滑插值并在暂停或切换维度时自动处理。

---

## 虚拟实体、路径系统与召唤框架

### 轻量虚拟实体与碰撞系统（`AttachmentEntity`）
- 归属于玩家、在服务端模拟并通过长度分帧位图增量同步的轻量虚拟实体体系（`AttachmentEntity`、`MomentumAttachmentEntity`、`Minion`、`MomentumMinion`、`GroundMinion`、`Projectile`），免去原版实体的额外 tick 开销，同时具备完整的目标 AI 调度（`AttachmentEntityGoalSelector`）。
- **OBB 扫掠实体碰撞（`IEntityCollision`）** — 跨 tick 连续 3D 有向包围盒（`OBB`）轨迹扫掠（自动按 ≥50% 重合度细分步进），按实际碰撞先后顺序返回命中实体与精确接触点。
- **方块碰撞（`IBlockCollision`）** — 基于原版包围盒算法的方块碰撞检测，支持弹性反弹系数与地面召唤物自动台阶抬升。
- **运动数学工具** — 内置 3D 椭圆曲线工具（`Ellipse`）与缓动曲线库（`EasingCurve`，含 Quad、Cubic、Back、Bounce、Elastic 预置及 De Casteljau 贝塞尔查找表构建器）。

### 路径关键帧与普通实体同步（`IPathEntity` 与 `ISyncEntity`）
- 将逐 tick 推进的逻辑 `PathNode`、`PlannedPath.run(...)` 服务端回调与子刻 **`RenderKeyframe`** 曲线采样（`PlannedPath.sample(...)`）结合，实现高速弧线运动与三轴翻滚的丝滑渲染。
- 任意普通 Minecraft `Entity`、`Mob` 或 `Projectile` 实现 `IPathEntity` 或 `ISyncEntity` 即可直接接入同一套路径关键帧、位图增量字段同步（`SyncFieldDispatcher`）、NBT 自动存取（`saveSyncFields` / `loadSyncFields`）与客户端三轴渲染辅助（`EntityPathRender`）。

### 召唤系统、智能索敌缓存与战斗机制
- **仆从与哨兵栏位（`LyraHelper` 与 `SummonerWeaponItem`）** — 内置**仆从（Minion）**与**哨兵（Sentry）**栏位上限与溢出检查、同类召唤物编队编号（`order` / `sameSize`）、链式 `MinionWeaponItemBuilder`、`MinionWeaponModifyEvent` 事件与自动工具提示。
- **智能索敌缓存（`TargetCache`）** — 提供每 tick 空间分块半径检索、区块段视线缓存、仇恨记录以及基于护甲与目标血量的多召唤物伤害压力均衡分配。
- **召唤标记系统（`SummonMarkType` 与 `SummonMarkTracker`）** — 为目标附加召唤标记，提供额外召唤伤害、额外护甲穿透、暴击率以及 `tick` / `damagePre` / `damagePost` / `kill` 全周期回调。
- **战斗与生存机制** — 按攻击源独立计时的无敌帧系统（`ImmunityData`）、连续生命再生/凋亡扣血（`HealthData`）、支持护甲穿透的 `lyra:summon` 伤害类型，以及召唤物击杀时直接归还玩家的经验发放机制。

### 内置实体属性

| 属性 ID | 名称 | 默认值 | 说明 |
| :--- | :--- | :---: | :--- |
| `lyra:health_regen` | 生命再生 | `0` | 全体生物可用的持续生命回复（负值则持续扣血） |
| `lyra:minion_max_count` | 仆从栏 | `1` | 玩家最大可用仆从栏位上限 |
| `lyra:sentry_max_count` | 哨兵栏 | `1` | 玩家最大可用哨兵栏位上限 |
| `lyra:summon_damage` | 召唤伤害 | `1.0` | 玩家召唤物与召唤武器的伤害倍率 |
| `lyra:summon_knockback` | 召唤击退 | `1.0` | 玩家召唤物的击退倍率 |
| `lyra:summon_armor_pierce` | 召唤护甲穿透 | `0` | 玩家召唤物攻击附加的固定护甲穿透值 |
| `lyra:summon_search_range` | 召唤索敌范围 | `1.0` | 玩家召唤物索敌半径倍率 |

---

## 物品稀有度、工具提示与开发者工具

- **注册表驱动的物品稀有度（`lyra:rarities` 与 `lyra:rarity`）** — 通过自定义注册表注册 `LyraRarity` 条目（内置灰至动态彩虹共 14 档预设），利用 `lyra:rarity` 物品组件挂载，并通过 `LyraAPI.rarityRenderer(...)` 绑定动态标题渲染器与悬停名称颜色。
- **优先级工具提示钩子（`LyraAPI.tooltip(...)`）** — 通过 `TooltipProvider` 按优先级统一注入物品提示信息。
- **常用构建器与数据生成工具** — 提供 `AttributeArmorItemBuilder`、`SimpleMobEffectBuilder`（支持随等级变化的属性修饰曲线）、`LyraAbstractLanguageProvider`（中英双语同步生成）与 `LyraAbstractLootProvider`（通过全局战利品修饰器向实体与箱子追加掉落）。
- **可选 GeckoLib 编译变体** — 运行时保持 GeckoLib 完全可选；使用 `AbstractAttachmentEntityGeoRenderer` 的子模组可在 Gradle 中声明 `first.lyra.gecko-api` 变体属性，编译期直接获得注入 `GeoAnimatable` 的 `AttachmentEntity` API。
- **1.20.1 Forge 现代兼容层（`first.lyra.compat.*`）** — 在 Minecraft 1.20.1 Forge 上提供与 NeoForge 一致的 `AttachmentType`（含同步与序列化）、`DataComponentType` / `DataComponents` 物品组件存储与 `CustomPacketPayload` + `StreamCodec` 网络协议层（含版本与载荷校验）。

---

## 客户端配置

Lyra 提供完整的**客户端配置**（`lyra-client.toml`；1.21.1 NeoForge 亦支持在游戏内模组配置界面直接修改），便于玩家自由平衡视觉效果与帧率：

- **`dynamic_lights`** / **`max_lights`** — 开关实时动态光照并限制单帧最大光源数（`1–512`，默认 `128`）
- **`bloom`** / **`bloom_with_shaders`** — 分别控制原版与光影包环境下的 HDR 泛光后处理开关
- **`bloom_levels`** / **`bloom_threshold`** / **`bloom_strength`** — 调整泛光金字塔模糊层级（`2–10`，默认 `5`）、高亮阈值（默认 `1.001`）与合成强度（默认 `0.7`）
- **`alpha_modify`** — 开启近距离透明度修正，避免靠近玩家的召唤物遮挡第一人称视线
- **`debug_mode`** — 开关虚拟实体碰撞与调试描边

---

## 前置依赖与兼容性

- **Minecraft 与加载器**：
  - **Minecraft `1.20.1`** — **Forge** `47.4.20+`
  - **Minecraft `1.21.1`** — **NeoForge** `21.1+`
- **内置依赖（无需单独下载）**：
  - **Registrate**（通过 Jar-in-Jar 内置；Forge 1.20.1 同时内置 MixinExtras）
- **可选联动**：
  - **GeckoLib 4** — `4.8.4` 至 `<5.0`（1.20.1 Forge）· `4.9.3` 至 `<5.0`（1.21.1 NeoForge）— 启用 `GeoAnimatable` 注入与 Geo 虚拟实体渲染器
  - **Iris**（1.21.1 NeoForge `1.8+`） / **Oculus**（1.20.1 Forge `1.7+`）— 启用虚拟实体阴影投影与光影安全的 HDR 泛光和动态光照
- **已移除的旧依赖**：不再需要 Photon、LDLib2 或 KilaGraph。

---

## 常见问题（FAQ）

**问：如果我只是普通玩家，需要安装 Lyra 吗？**  
答：Lyra 是前置支持库，游玩基于它开发的模组（例如 **[Catalyst: Astrageldon（灾劫）](https://www.curseforge.com/minecraft/mc-mods/catalyst-astrageldon)**）时需要安装。单独安装 Lyra 不会向生存模式添加独立物品、生物或世界生成内容。

**问：可以将 Lyra 加入整合包吗？**  
答：可以！欢迎在 CurseForge 公开或私人整合包中使用，但请勿在非官方渠道二次分发模组本体文件。

**问：目前支持哪些 Minecraft 版本与加载器？**  
答：官方支持 **Minecraft 1.20.1（Forge）** 与 **Minecraft 1.21.1（NeoForge）**，暂无 Fabric 移植计划。

**问：需要单独安装 Registrate 或 GeckoLib 吗？**  
答：**Registrate** 已内置于 Lyra 中，无需单独安装；**GeckoLib 4** 对 Lyra 本体为完全可选依赖，仅当其它子模组要求时才需要安装。

**问：兼容 Sodium + Iris 或 Embeddium + Oculus 光影吗？**  
答：兼容！动态光照、HDR 泛光、整体透明度与虚拟实体阴影均针对 **Sodium + Iris**（1.21.1）与 **Embeddium + Oculus**（1.20.1）进行了适配，并可在 `lyra-client.toml` 中按需开关与调节。

---

## 许可协议

- **许可协议**：**All Rights Reserved（ARR，保留所有权利）**
