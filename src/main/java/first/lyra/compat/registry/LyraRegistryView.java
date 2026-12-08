package first.lyra.compat.registry;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.IForgeRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** 自定义注册表统一视图，同时支持 Forge IForgeRegistry 与单元测试独立注册。 */
public final class LyraRegistryView<T> {

    private final ResourceKey<Registry<T>> key;
    private volatile Supplier<IForgeRegistry<T>> forgeRegistrySupplier;
    private final Map<ResourceLocation, T> fallbackById = new LinkedHashMap<>();
    private final Map<T, ResourceLocation> fallbackByValue = new LinkedHashMap<>();
    private final List<T> fallbackIndexed = new ArrayList<>();

    public LyraRegistryView(ResourceKey<Registry<T>> key) {
        this.key = key;
    }

    public ResourceKey<Registry<T>> key() {
        return key;
    }

    public void bind(Supplier<IForgeRegistry<T>> supplier) {
        this.forgeRegistrySupplier = supplier;
    }

    public synchronized void registerFallback(ResourceLocation id, T value) {
        if (!fallbackById.containsKey(id)) {
            fallbackById.put(id, value);
            fallbackByValue.put(value, id);
            fallbackIndexed.add(value);
        }
    }

    public synchronized void clearFallbackForTest() {
        fallbackById.clear();
        fallbackByValue.clear();
        fallbackIndexed.clear();
    }

    private @Nullable IForgeRegistry<T> forgeRegistry() {
        Supplier<IForgeRegistry<T>> supplier = forgeRegistrySupplier;
        return supplier != null ? supplier.get() : null;
    }

    public @Nullable T get(@Nullable ResourceLocation id) {
        if (id == null) {
            return null;
        }
        IForgeRegistry<T> registry = forgeRegistry();
        if (registry != null) {
            T value = registry.getValue(id);
            if (value != null) {
                return value;
            }
        }
        return fallbackById.get(id);
    }

    public @Nullable ResourceLocation getKey(@Nullable T value) {
        if (value == null) {
            return null;
        }
        IForgeRegistry<T> registry = forgeRegistry();
        if (registry != null) {
            ResourceLocation id = registry.getKey(value);
            if (id != null) {
                return id;
            }
        }
        return fallbackByValue.get(value);
    }

    public int getId(T value) {
        IForgeRegistry<T> registry = forgeRegistry();
        if (registry instanceof ForgeRegistry<T> forge) {
            int id = forge.getID(value);
            if (id >= 0) {
                return id;
            }
        }
        return fallbackIndexed.indexOf(value);
    }

    public @Nullable T byId(int id) {
        IForgeRegistry<T> registry = forgeRegistry();
        if (registry instanceof ForgeRegistry<T> forge) {
            T value = forge.getValue(id);
            if (value != null) {
                return value;
            }
        }
        return id >= 0 && id < fallbackIndexed.size() ? fallbackIndexed.get(id) : null;
    }

    public Optional<Holder<T>> getHolder(int id) {
        T value = byId(id);
        if (value == null) {
            return Optional.empty();
        }
        IForgeRegistry<T> registry = forgeRegistry();
        if (registry != null) {
            Optional<Holder<T>> holder = registry.getHolder(value);
            if (holder.isPresent()) {
                return holder;
            }
        }
        return Optional.of(Holder.direct(value));
    }

    public Optional<Holder<T>> getHolder(ResourceLocation id) {
        IForgeRegistry<T> registry = forgeRegistry();
        if (registry != null) {
            Optional<Holder<T>> holder = registry.getHolder(id);
            if (holder.isPresent()) {
                return holder;
            }
        }
        T value = fallbackById.get(id);
        return value != null ? Optional.of(Holder.direct(value)) : Optional.empty();
    }

    public boolean containsKey(ResourceLocation id) {
        return get(id) != null;
    }

    public Set<Map.Entry<ResourceKey<T>, T>> entrySet() {
        IForgeRegistry<T> registry = forgeRegistry();
        if (registry != null) {
            return registry.getEntries();
        }
        Map<ResourceKey<T>, T> map = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, T> entry : fallbackById.entrySet()) {
            map.put(ResourceKey.create(key, entry.getKey()), entry.getValue());
        }
        return map.entrySet();
    }
}
