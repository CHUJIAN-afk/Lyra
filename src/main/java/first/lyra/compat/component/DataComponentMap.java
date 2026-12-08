package first.lyra.compat.component;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** 不可变数据组件映射，用于物品默认组件表与快照视图。 */
public final class DataComponentMap {

    public static final DataComponentMap EMPTY = new DataComponentMap(Collections.emptyMap());

    private final Map<DataComponentType<?>, Object> map;

    private DataComponentMap(Map<DataComponentType<?>, Object> map) {
        this.map = map;
    }

    public static Builder builder() {
        return new Builder();
    }

    @SuppressWarnings("unchecked")
    public <T> @Nullable T get(DataComponentType<? extends T> type) {
        return (T) map.get(type);
    }

    public <T> @Nullable T get(Supplier<? extends DataComponentType<? extends T>> type) {
        return get(type.get());
    }

    public <T> T getOrDefault(DataComponentType<? extends T> type, T defaultValue) {
        T value = get(type);
        return value != null ? value : defaultValue;
    }

    public <T> T getOrDefault(Supplier<? extends DataComponentType<? extends T>> type, T defaultValue) {
        return getOrDefault(type.get(), defaultValue);
    }

    public boolean has(DataComponentType<?> type) {
        return map.containsKey(type);
    }

    public boolean has(Supplier<? extends DataComponentType<?>> type) {
        return has(type.get());
    }

    public Set<DataComponentType<?>> keySet() {
        return Collections.unmodifiableSet(map.keySet());
    }

    public Set<Map.Entry<DataComponentType<?>, Object>> entrySet() {
        return Collections.unmodifiableSet(map.entrySet());
    }

    public int size() {
        return map.size();
    }

    public boolean isEmpty() {
        return map.isEmpty();
    }

    public DataComponentMap applyPatch(DataComponentPatch patch) {
        if (patch.isEmpty()) {
            return this;
        }
        Map<DataComponentType<?>, Object> copy = new IdentityHashMap<>(map);
        for (var entry : patch.entrySet()) {
            if (entry.getValue().isPresent()) {
                copy.put(entry.getKey(), entry.getValue().get());
            } else {
                copy.remove(entry.getKey());
            }
        }
        return copy.isEmpty() ? EMPTY : new DataComponentMap(copy);
    }

    public static final class Builder {

        private final Map<DataComponentType<?>, Object> map = new IdentityHashMap<>();

        public <T> Builder set(DataComponentType<T> type, @Nullable T value) {
            if (value == null) {
                map.remove(type);
            } else {
                map.put(type, value);
            }
            return this;
        }

        public <T> Builder set(Supplier<? extends DataComponentType<T>> type, @Nullable T value) {
            return set(type.get(), value);
        }

        public Builder addAll(DataComponentMap other) {
            map.putAll(other.map);
            return this;
        }

        public DataComponentMap build() {
            return map.isEmpty() ? EMPTY : new DataComponentMap(new IdentityHashMap<>(map));
        }
    }
}
