package first.lyra.compat.component;

import net.minecraft.world.item.Item;

import java.util.List;
import java.util.function.Supplier;

/** 注入到 Item.Properties 的 1.21.1 组件与属性配置接口。 */
public interface ILyraItemPropertiesExtension {

    default <T> Item.Properties component(DataComponentType<T> type, T value) {
        return component(() -> type, value);
    }

    default <T> Item.Properties component(Supplier<? extends DataComponentType<T>> type, T value) {
        throw new UnsupportedOperationException("Implemented via Mixin");
    }

    default Item.Properties attributes(ItemAttributeModifiers modifiers) {
        return component(DataComponents.ATTRIBUTE_MODIFIERS, modifiers);
    }

    default List<PendingComponent<?>> lyra$getPendingComponents() {
        throw new UnsupportedOperationException("Implemented via Mixin");
    }

    record PendingComponent<T>(Supplier<? extends DataComponentType<T>> type, T value) {
        public void applyTo(DataComponentMap.Builder builder) {
            DataComponentType<T> resolved = type.get();
            if (resolved != null) {
                builder.set(resolved, value);
            }
        }
    }
}
