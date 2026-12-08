package first.lyra.compat.component;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** 数据组件差异补丁，支持覆写组件值或显式移除默认组件。 */
public final class DataComponentPatch {

    public static final DataComponentPatch EMPTY = new DataComponentPatch(Collections.emptyMap());

    private final Map<DataComponentType<?>, Optional<?>> map;

    private DataComponentPatch(Map<DataComponentType<?>, Optional<?>> map) {
        this.map = map;
    }

    public static Builder builder() {
        return new Builder();
    }

    @SuppressWarnings("unchecked")
    public <T> @Nullable Optional<? extends T> get(DataComponentType<? extends T> type) {
        return (Optional<? extends T>) map.get(type);
    }

    public Set<Map.Entry<DataComponentType<?>, Optional<?>>> entrySet() {
        return Collections.unmodifiableSet(map.entrySet());
    }

    public boolean isEmpty() {
        return map.isEmpty();
    }

    public int size() {
        return map.size();
    }

    public static final class Builder {

        private final Map<DataComponentType<?>, Optional<?>> map = new IdentityHashMap<>();

        public <T> Builder set(DataComponentType<T> type, T value) {
            map.put(type, Optional.of(value));
            return this;
        }

        public <T> Builder set(Supplier<? extends DataComponentType<T>> type, T value) {
            return set(type.get(), value);
        }

        public <T> Builder remove(DataComponentType<T> type) {
            map.put(type, Optional.empty());
            return this;
        }

        public <T> Builder remove(Supplier<? extends DataComponentType<T>> type) {
            return remove(type.get());
        }

        public DataComponentPatch build() {
            return map.isEmpty() ? EMPTY : new DataComponentPatch(new IdentityHashMap<>(map));
        }
    }
}
