package first.lyra.compat.component;

import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** 注入到 ItemStack 的 1.21.1 数据组件读写接口。 */
public interface ILyraItemStackExtension {

    default <T> @Nullable T get(DataComponentType<? extends T> type) {
        return lyra$getComponentStorage().get(type);
    }

    default <T> @Nullable T get(Supplier<? extends DataComponentType<? extends T>> type) {
        return get(type.get());
    }

    default <T> T getOrDefault(DataComponentType<? extends T> type, T defaultValue) {
        T value = get(type);
        return value != null ? value : defaultValue;
    }

    default <T> T getOrDefault(Supplier<? extends DataComponentType<? extends T>> type, T defaultValue) {
        return getOrDefault(type.get(), defaultValue);
    }

    default <T> @Nullable T set(DataComponentType<? super T> type, @Nullable T value) {
        return lyra$getComponentStorage().set(type, value);
    }

    default <T> @Nullable T set(Supplier<? extends DataComponentType<? super T>> type, @Nullable T value) {
        return set(type.get(), value);
    }

    default <T> @Nullable T remove(DataComponentType<? extends T> type) {
        return lyra$getComponentStorage().remove(type);
    }

    default <T> @Nullable T remove(Supplier<? extends DataComponentType<? extends T>> type) {
        return remove(type.get());
    }

    default boolean has(DataComponentType<?> type) {
        return lyra$getComponentStorage().has(type);
    }

    default boolean has(Supplier<? extends DataComponentType<?>> type) {
        return has(type.get());
    }

    default <T> @Nullable T update(DataComponentType<T> type, T defaultValue, UnaryOperator<T> updater) {
        T current = getOrDefault(type, defaultValue);
        return set(type, updater.apply(current));
    }

    default DataComponentMap getComponents() {
        return lyra$getComponentStorage().toMap();
    }

    default DataComponentPatch getComponentsPatch() {
        return lyra$getComponentStorage().toPatch();
    }

    default void applyComponents(DataComponentPatch patch) {
        lyra$getComponentStorage().applyPatch(patch);
    }

    default void applyComponents(DataComponentMap map) {
        lyra$getComponentStorage().applyMap(map);
    }

    default @Nullable ItemComponentStorage lyra$getComponentStorageOrNull() {
        return null;
    }

    default ItemComponentStorage lyra$getComponentStorage() {
        throw new UnsupportedOperationException("Implemented via Mixin");
    }
}
