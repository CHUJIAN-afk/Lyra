# 物品稀有度

`LyraRarity` 是 `lyra:rarities` 注册表中的条目。物品组件 `lyra:rarity` 的类型是 `ResourceLocation`，存档和网络同步使用 `命名空间:路径`。客户端在绘制物品 Tooltip 标题时根据 ID 找到注册条目，再调用该条目绑定的渲染器。

## 注册稀有度与赋值

在通用代码中创建 `DeferredRegister`，并在模组构造方法里调用 `ExampleRarities.register(modBus)`。客户端和服务端都执行这一步。

```java
import first.lyra.common.dataComponent.LyraRarity;
import first.lyra.register.LyraRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ExampleRarities {
    private static final DeferredRegister<LyraRarity> RARITIES =
            DeferredRegister.create(LyraRegistries.RARITIES, "example");

    public static final DeferredHolder<LyraRarity, LyraRarity> STORM =
            RARITIES.register("storm", LyraRarity::new);

    public static void register(IEventBus modBus) {
        RARITIES.register(modBus);
    }
}
```

给已有物品堆设置稀有度，或在注册物品时给所有同类物品设置默认稀有度。

```java
import first.lyra.register.LyraDataComponentRegister;
import net.minecraft.world.item.Item;

stack.set(LyraDataComponentRegister.RARITY, ExampleRarities.STORM.getId());

Item.Properties properties = new Item.Properties()
        .component(LyraDataComponentRegister.RARITY.get(), ExampleRarities.STORM.getId());
```

用命令获取测试物品。

```mcfunction
/give @s minecraft:diamond[lyra:rarity="example:storm"]
```

## 绑定客户端渲染器

在仅客户端加载的 `FMLClientSetupEvent` 监听器中，将渲染器绑定到已注册的条目。下例为文本叠加一层偏移的颜色，并在渲染器内部计算主文字的亮度。

```java
import first.lyra.api.LyraAPI;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = "example", value = Dist.CLIENT)
public final class ExampleClient {
    @SubscribeEvent
    public static void registerRarityRenderers(FMLClientSetupEvent event) {
        LyraAPI.rarityRenderer(ExampleRarities.STORM.get(), context -> {
            int blue = 192 + (int) (63 * (0.5 + 0.5 * Math.sin(context.time() / 8.0)));
            context.draw(1, 1, 0x883060FF, false);
            context.draw(0, 0, 0xFF66C000 | blue, false);
        });
    }
}
```

渲染上下文包含物品堆、当前行文本、字体、坐标、矩阵和渲染缓冲。`time()` 以游戏刻为单位并包含帧间插值。`draw(offsetX, offsetY, argb, shadow)` 按指定的 ARGB 颜色绘制当前行，可调用多次或直接使用上下文中的字体和缓冲提交绘制。标题换行时每行分别调用渲染器，布局使用原版文本尺寸。

Lyra 在绘制 Tooltip 中与物品名称匹配的首项文本时调用渲染器。未注册的稀有度 ID、已注册但未绑定渲染器的条目都会在绘制时抛出带 ID 的 `IllegalStateException`，客户端会崩溃。一个注册条目只能绑定一次。

使用 `LyraAPI.rarityRenderer(rarity, argb)` 绑定纯色时，客户端 `ItemStack.getHoverName()` 的名称样式也会采用该颜色，供读取名称颜色的边框使用。自定义渲染器可覆写 `nameColor(ItemStack stack, double time)` 并返回 `TextColor.fromRgb(rgb)` 提供名称颜色。返回 `null` 时沿用原有名称样式。

## 迁移旧用法

- 将内置常量替换为 `LyraRarityRegister` 中对应条目的 `getId()`，例如 `LyraRarity.Rainbow` 改用 `LyraRarityRegister.RAINBOW.getId()`。Lyra 自带纯色和彩虹条目的渲染器。
- 将 `new LyraRarity(color)` 和 `new LyraRarity(color, textEffect)` 改为通用注册、设置条目 ID、客户端绑定渲染器三个步骤。需要同步名称与边框颜色的渲染器可在 `nameColor(...)` 与 `render(...)` 中复用颜色计算。
- 将命令、数据文件和现有物品数据里的旧 `{color: ..., text_effect: ...}` 组件值替换成注册 ID 字符串，例如 `"example:storm"`。
