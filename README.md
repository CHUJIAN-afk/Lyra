# Lyra 1.20.1.43 / Forge

Lyra 自带动态光照和特效合成管线，不再需要 Photon、LDLib2 或 KilaGraph。Registrate 继续以 jarjar 内置。GeckoLib 仅为可选联动，使用 Geo 虚拟实体渲染器的子模组需要自行声明 GeckoLib 4.8.4 前置。

## 动态光照

在客户端渲染回调中提交当帧光源，下一帧自动过期：

```java
LyraAPI.light().point().at(pos.x, pos.y, pos.z)
        .color(255, 100, 30).intensity(8f).range(7.75f)
        .shadows(false);
LyraAPI.light().spot(20f, 35f).at(pos.x, pos.y, pos.z)
        .direction(0f, -1f, 0f).color(1f, 0.5f, 0.2f)
        .intensity(12f).range(10f).startRadius(0.5f);
```

`color(int, int, int)` 使用 0～255，`color(float, float, float)` 使用线性强度；位置、范围和光源半径以方块为单位，聚光角度以度为单位。光源在 `AFTER_SKY` 清空，在 `AFTER_LEVEL` 收集并照明；请在这两个阶段之间提交，不要缓存 `light()` 返回的池化对象。切换世界与重载资源会释放 GPU 资源。

`startRadius(float)` 设置聚光灯起始圆面的半径，单位为方块，默认 `0`。`sourceRadius(float)` 控制表面软阴影的光源采样半径。

光源按距离和强度排序，默认最多 128 个可见光源，每个 64 像素分块保留最多 32 个。表面光照从场景深度重建位置和法线，`volumetric` 控制沿视线积分的体积散射强度，`shadows(true)` 使用世界方块体素计算遮挡。Iris 阴影通道不会续期光源。

## HDR 与 bloom

自定义特效可以使用 `HdrTarget.resize(target, width, height, useDepth)` 复用 RGBA16F 目标，颜色纹理使用线性过滤，创建或缩放后恢复调用方的帧缓冲、视口与绘制状态。绘制完成后调用 `EffectPipeline.bloom(target)` 获取原图与辉光的合成结果；该方法采用亮度软阈值提取、多级降采样和逐级上采样，结束后恢复调用方状态。透明度保留原图 alpha，辉光不会增加遮挡。`EffectPipeline.composite(result)` 按预乘透明度绘入主目标；`drawFullscreenQuad()` 为自定义合成着色器提供全屏四边形。

使用独立效果层时可调用 `EffectPipeline.composite(source, target, true)`，将预乘颜色和透明度累积到指定目标；传入 `false` 则保留目标透明度。该重载恢复调用方渲染状态。Iris 自定义绘制入口可先调用 `IrisCompat.unlockDepthColor()` 解除光影程序的深度与颜色写入锁。

客户端配置提供 `dynamic_lights`、`max_lights`、`bloom`、`bloom_with_shaders`、`bloom_levels`、`bloom_threshold`、`bloom_strength`。Bloom 默认使用 5 级降采样，阈值为 1.001、强度为 0.7，开启光影包时仍可生效；已有配置保留用户设置。

## GeckoLib 可选接入

Lyra 的常规依赖保持 GeckoLib 可选。安装 GeckoLib 后，条件 Mixin 为 `AttachmentEntity` 注入 `GeoAnimatable`、实例动画缓存与 tick 实现。

使用 Geo 虚拟实体渲染器的子模组可以设置 Gradle 变体属性 `first.lyra.gecko-api`。Gradle 编译时会使用已注入接口的 Lyra API，运行时仍使用普通 Lyra 模组 JAR。子模组自行添加 GeckoLib 依赖，并在 `META-INF/mods.toml` 中声明 GeckoLib 为必需前置。

```groovy
configurations.configureEach {
    if (canBeResolved && attributes.getAttribute(Usage.USAGE_ATTRIBUTE)?.name == Usage.JAVA_API) {
        attributes.attribute(Attribute.of('first.lyra.gecko-api', Boolean), true)
    }
}

dependencies {
    modImplementation "software.bernie.geckolib:geckolib-forge-${minecraft_version}:${geckolib_version}"
    implementation "first:Lyra:${lyra_version}"
}
```

Geo 渲染器继续继承 `AbstractAttachmentEntityGeoRenderer<T>`。子实体可以用 `@Override` 覆写 `registerControllers`，并直接把 `this` 传给 `AnimationController`。没有动画的实体可以继承默认实现。通用渲染颜色使用 `first.lyra.client.render.Color`，在 Geo 渲染器边界转换为 GeckoLib 的颜色。

该编译变体依赖 Gradle 模块元数据。可以运行 `publishToMavenLocal` 后使用 `mavenLocal()`，也可以解压 GitHub Release 的 Maven ZIP，将解压目录添加为 Gradle 的 Maven 仓库。

## 整体透明度

半透明模型先收集网格，再按距离绘入共享颜色/深度图集。每个模型占用独立区域，消除自身重叠后只应用一次整体透明度。图集装满便批量合成并复用，不再为每个模型分配纹理、读取完整 GL 状态或复制世界深度。

同材质的模型整帧合并上传顶点和索引，连续绘制时只设置一次材质与着色器，每个模型按自己的索引范围绘制。面排序使用复用的基本类型数组，同距时保持原顺序。图集按模型占用面积扩容并跨帧复用，常规分辨率下颜色与深度纹理预算约 64 MiB；更高分辨率至少保留一屏大小。切换世界或重载资源时释放。

模型在世界透明层和 Lyra 世界照明后合成，使用硬件深度测试接受遮挡，不写世界深度。颜色、深度、Lyra 光源数据使用批量合成路径；没有光源时跳过光照计算。完全不透明的模型保留普通路径，完全透明的模型跳过。

Geo、JSON 与虚拟实体渲染器已接入；自定义模型可使用相同作用域：

```java
WholeModelTransparency.render(poseStack, buffers, opacity, packedLight, source -> {
    // 提交整个模型，顶点颜色不再乘整体 opacity。
});
```

## Iris 模型阴影

Iris 为可选联动，未安装时跳过阴影 Mixin。安装 Iris 1.8 及以上并启用支持实体阴影的光影包后，Lyra 会在 Iris 的实体阴影通道中提交虚拟实体模型，使用该通道的视图、相机坐标和缓冲，不依赖玩家画面是否看得到模型。

阴影使用模型正常透明度，跳过第一人称近距离淡出；完全透明的模型不投影。Geo、JSON、`LyraModelRenderer.virtualEntity` 及原版物品模型复用现有渲染代码，JSON 的物品图集材质在阴影通道转为直接写入阴影缓冲的实体材质，半透明模型不进入屏幕透明度图集。半透明阴影的混合与颜色由光影包决定。

阴影通道跳过上下文拖尾和残影，过滤拖尾材质及非模型顶点格式，不续期即时动态光。默认 `renderShadowModel` 会调用已有的 `renderModel` 与 `render`，兼容模型仍放在 `render` 中的旧渲染器；若 `render` 中含自绘着色器、粒子等附加操作，可覆写 `renderShadowModel(PoseStack, MultiBufferSource)`，仅提交需要投影的模型。

## 模型残影

在附件实体渲染器的 `createContext` 中设置可选的残影上下文：

```java
return super.createContext(entity, visualNode, partialTick, packedLight)
        .afterimage(new AfterimageContext()
                .color(Color.ofOpaque(0x66CCFF))
                .alpha(0.35f)
                .lifetime(8));
```

`color` 叠乘模型原有颜色，默认白色；`alpha` 是初始透明度，默认 0.35；`lifetime` 以 tick 为单位，默认 10 tick（0.5 秒）。颜色自身的 alpha 也参与透明度。每个渲染帧保存当前模型的姿态、材质、光照和世界位置，之后线性淡出，不重新计算动画，也不持有实体引用。停止设置上下文或移除实体后，已经生成的残影继续消散；游戏时间停止时暂停生成和计时。

只捕获 `renderModel` 和 `LyraModelRenderer` 的模型提交，不重放轨迹、附加渲染、粒子或光源。残影复用整体透明度管线，自己重叠的模型块只应用一次透明度。上下文写入后再修改颜色、透明度或寿命，只影响之后生成的残影。切换世界和重载资源时清空。

## 路径关键帧

普通实体可实现 `IPathEntity` 接入同一套路径关键帧与字段同步，或仅实现 `ISyncEntity` 注册同步字段。在实体 NBT 方法中委托 `saveSyncFields` / `loadSyncFields`，已注册字段自动保存和恢复。完整实体、客户端翻滚变换和继承接法见 [普通实体接入示例](docs/entity-path-sync.md)。

`PathNode` 继续作为逻辑关键帧，位置、历史节点和 `PlannedPath.run` 回调沿用原有逐 tick 推进。可在服务端为逻辑区间添加 `RenderKeyframe`，不增加逻辑 tick 或触发额外回调。

实现 `IEntityCollision` 的附件实体会在服务端沿中间关键帧分段检测碰撞，段内位置线性插值、朝向按四元数最短弧插值。同一 tick 内按首次命中的采样时间排序，折返经过同一目标只计一次。没有中间关键帧时仍按原有方式扫掠并选取距起点最近的命中点。

单 tick 内，若上一位置或任一中间关键帧距当前位置超过 32 格，实体和方块碰撞会以当前位置为锚点，将整条轨迹等比缩放到最远点距锚点 32 格后再检测。缩放不会改写真实位置、历史记录、渲染关键帧或碰撞盒尺寸。方块碰撞沿各段移动，在受阻或上台阶时结束本次路径；实体碰撞只检测已走过的部分。

曲线路径可直接采样：

```java
PlannedPath path = PlannedPath.sample("arc", 10, 4, t ->
        new PathNode(entity.calculateBezierPoint(t, start, control, end), 0f, 0f, 0f));
entity.setPath(path);
```

`10` 为逻辑区间数量，`4` 为每个区间的渲染分段数；两者必须为正数。采样函数接收整条路径的 0～1 进度，在服务端计算真实位置和朝向，每个区间额外采样 3 个中间点。起始节点保留旧路径的消费时序，设定后在第一次推进时消费一次；后续每 tick 消费一个逻辑节点。

已有逻辑节点也可手动补充渲染关键帧：

```java
PlannedPath path = new PlannedPath(nodes)
        .render(1, List.of(new RenderKeyframe(0.5f, midpoint)));
entity.setPath(path);
```

`render` 的下标指目标逻辑节点；上例在 `nodes[0]` 到 `nodes[1]` 之间插入中点。帧按 `partialTick` 严格递增排列，时间取值大于 0、小于 1；两个端点由系统补齐。`setPlannedPath` 同样支持渲染关键帧，且保留从当前位置开始推进的原有用法。

两类关键帧均随服务端实体同步分发，渲染区间带有完整端点，客户端按时间分段插值位置，朝向复用 `PathNode.lerp` 的四元数插值。一个客户端 tick 收到多个更新时使用最后一个区间；没有新更新时停留在逻辑终点，避免重复播放旧区间。模型、光源和残影通过现有 `getRenderNode` 自动使用渲染关键帧。

旧 `PathNode`、`PlannedPath` 构造器、`setPath`、`setPlannedPath` 和回调接口继续可用；没有渲染关键帧时仍使用原有插值。`setPath(PlannedPath)` 现在也会设置待推进路径，与列表重载保持一致。

## 镜头抖动

```java
LyraAPI.shakeCamera(level, position, 24f, 0.6f);
```

仅服务端调用有效，广播给同维度作用范围内的玩家。`position` 为震源世界坐标，`range` 为大于 0 的作用半径，单位为格；`strength` 为 0～1。客户端收到后，按玩家到震源的距离线性衰减，震源处为完整强度，半径边缘为 0。

连续震动累加强度，上限为 1；每个客户端世界 tick 保留 85%，低于 0.001 时归零，帧间插值平滑衰减。只影响第一人称镜头，最大俯仰振幅 3°、翻滚振幅 5°，不改变玩家朝向。第三人称仍正常衰减，游戏暂停时停止计时，切换世界时清空。

## 虚拟实体网络同步

虚拟实体附件同步在 1.21.1.24 起按载荷长度分帧，修复初次追踪、登录和切维度时多个附件合包导致的解码错位。客户端与服务端需要同时更新。新观察者接收当前字段的全量快照，不改变已有观察者的增量比较基线，也不消耗服务端待广播的历史节点重置标记。

## 仆从槽位检查

已加入管理器的仆从通过 `setSlotCost`、`setSlotType` 变更占用时会标记待检查状态；新增仆从合并到管理器时同样视为占用变化。管理器只在占用变化或有效槽位上限下降时检查溢出，稳定 tick、上限增加和重复设置相同值不会扫描仆从列表。运行时修改占用应使用这两个 setter，以便更新标记。

## 创造模式物品栏

子模组直接使用 `CreativeModeTab.builder()`，在 `displayItems` 回调中手动按顺序添加物品。Lyra 不再提供 `SectionCreativeModeTab`、分段横幅或空槽填充功能。

## 物品稀有度

在通用代码注册 `LyraRarity`，通过 `lyra:rarity` 物品组件设置稀有度 ID，再在客户端绑定 Tooltip 标题渲染器。接入示例和旧 API 迁移见 [物品稀有度](docs/item-rarity.md)。

## 构建

```powershell
# JAVA_HOME 应指向本机的 JDK 17。
.\gradlew.bat compileJava processResources
```

构建产物位于 `build/libs`，可通过 `publishToMavenLocal` 供本地子模组使用。

Forge 版通过必需的 Lyra 网络通道核对载荷 ID、方向及声明版本。更新此协议后，客户端和服务端需同步更新 Lyra，并保持已注册的网络载荷兼容；不注册载荷的客户端附属不参与此核对。

`ByteBufCodecs.BYTE_ARRAY` 默认最多传输 1 MiB（1,048,576 字节）；这比 1.21.1 的默认限制更严格。需要传输更大数据的附属可在两端使用 `ByteBufCodecs.byteArray(maxSize)` 声明实际所需的有限上限；解码时仍先检查剩余字节数，外层包的大小限制也仍然有效。
