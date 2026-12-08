package first.lyra.compat.component;

import com.mojang.serialization.Codec;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.RegistryAccess;
import first.lyra.compat.registry.LyraCompatRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** 物品堆数据组件运行时存储与 CompoundTag 双向同步器。 */
public final class ItemComponentStorage {

    public static final String COMPONENTS_TAG = "lyra_components";
    public static final String REMOVED_TAG = "lyra_components_removed";
    private static final int MAX_NETWORK_PATCH_BYTES = 1 << 20;
    private static final String VANILLA_UNBREAKABLE_TAG = "Unbreakable";

    private final Supplier<DataComponentMap> defaultsSupplier;
    private final Supplier<@Nullable CompoundTag> tagGetter;
    private final Consumer<@Nullable CompoundTag> tagSetter;

    private final Map<DataComponentType<?>, Optional<?>> transientPatch = new IdentityHashMap<>();
    private final Map<DataComponentType<?>, Optional<?>> persistentCache = new IdentityHashMap<>();
    private @Nullable CompoundTag cachedTag;
    private boolean dirty = true;

    public ItemComponentStorage(
            Supplier<DataComponentMap> defaultsSupplier,
            Supplier<@Nullable CompoundTag> tagGetter,
            Consumer<@Nullable CompoundTag> tagSetter) {
        this.defaultsSupplier = defaultsSupplier;
        this.tagGetter = tagGetter;
        this.tagSetter = tagSetter;
    }

    public void markDirty() {
        dirty = true;
    }

    private void ensureLoaded() {
        CompoundTag current = tagGetter.get();
        if (dirty || current != cachedTag) {
            dirty = false;
            cachedTag = current;
            persistentCache.clear();
            if (current != null) {
                if (current.getBoolean(VANILLA_UNBREAKABLE_TAG)) {
                    persistentCache.put(DataComponents.UNBREAKABLE, Optional.of(new Unbreakable(true)));
                }
                if (current.contains(COMPONENTS_TAG, Tag.TAG_COMPOUND)) {
                    CompoundTag compTag = current.getCompound(COMPONENTS_TAG);
                    for (String key : compTag.getAllKeys()) {
                        ResourceLocation id = ResourceLocation.tryParse(key);
                        if (id != null) {
                            DataComponentType<?> type = LyraCompatRegistries.DATA_COMPONENT_TYPES.get(id);
                            if (type != null) {
                                decodeIntoCache(type, compTag.get(key));
                            }
                        }
                    }
                }
                if (current.contains(REMOVED_TAG, Tag.TAG_LIST)) {
                    ListTag removed = current.getList(REMOVED_TAG, Tag.TAG_STRING);
                    for (int i = 0; i < removed.size(); i++) {
                        ResourceLocation id = ResourceLocation.tryParse(removed.getString(i));
                        if (id != null) {
                            DataComponentType<?> type = LyraCompatRegistries.DATA_COMPONENT_TYPES.get(id);
                            if (type != null) {
                                persistentCache.put(type, Optional.empty());
                            }
                        }
                    }
                }
            }
        }
    }

    private <T> void decodeIntoCache(DataComponentType<T> type, @Nullable Tag raw) {
        Codec<T> codec = type.codec();
        if (codec != null && raw != null) {
            codec.parse(NbtOps.INSTANCE, raw).result().ifPresent(val -> persistentCache.put(type, Optional.of(val)));
        }
    }

    @SuppressWarnings("unchecked")
    public <T> @Nullable T get(DataComponentType<? extends T> type) {
        if (type.isPersistent()) {
            ensureLoaded();
            Optional<?> override = persistentCache.get(type);
            if (override != null) {
                return (T) override.orElse(null);
            }
        } else {
            Optional<?> override = transientPatch.get(type);
            if (override != null) {
                return (T) override.orElse(null);
            }
        }
        return defaultsSupplier.get().get(type);
    }

    public boolean has(DataComponentType<?> type) {
        return get(type) != null;
    }

    @SuppressWarnings("unchecked")
    public <T> @Nullable T set(DataComponentType<? super T> type, @Nullable T value) {
        if (value == null) {
            return remove((DataComponentType<? extends T>) type);
        }
        T previous = get((DataComponentType<? extends T>) type);
        if (type.isPersistent()) {
            ensureLoaded();
            persistentCache.put(type, Optional.of(value));
            writePersistentSet(type, value);
        } else {
            transientPatch.put(type, Optional.of(value));
        }
        return previous;
    }

    @SuppressWarnings("unchecked")
    public <T> @Nullable T remove(DataComponentType<? extends T> type) {
        T previous = get(type);
        boolean hasDefault = defaultsSupplier.get().has(type);
        if (type.isPersistent()) {
            ensureLoaded();
            if (hasDefault) {
                persistentCache.put(type, Optional.empty());
            } else {
                persistentCache.remove(type);
            }
            writePersistentRemove(type, hasDefault);
        } else {
            if (hasDefault) {
                transientPatch.put(type, Optional.empty());
            } else {
                transientPatch.remove(type);
            }
        }
        return previous;
    }

    public DataComponentMap toMap() {
        ensureLoaded();
        DataComponentMap defaults = defaultsSupplier.get();
        if (persistentCache.isEmpty() && transientPatch.isEmpty()) {
            return defaults;
        }
        DataComponentMap.Builder builder = DataComponentMap.builder().addAll(defaults);
        applyOverlay(builder, persistentCache);
        applyOverlay(builder, transientPatch);
        return builder.build();
    }

    public DataComponentPatch toPatch() {
        ensureLoaded();
        if (persistentCache.isEmpty() && transientPatch.isEmpty()) {
            return DataComponentPatch.EMPTY;
        }
        DataComponentPatch.Builder builder = DataComponentPatch.builder();
        copyPatchEntries(builder, persistentCache);
        copyPatchEntries(builder, transientPatch);
        return builder.build();
    }

    public void applyPatch(DataComponentPatch patch) {
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : patch.entrySet()) {
            applySinglePatch(entry.getKey(), entry.getValue());
        }
    }

    public void applyMap(DataComponentMap map) {
        for (Map.Entry<DataComponentType<?>, Object> entry : map.entrySet()) {
            applySingleSet(entry.getKey(), entry.getValue());
        }
    }

    public static boolean sameNetworkPatch(@Nullable ItemComponentStorage left, @Nullable ItemComponentStorage right) {
        if (left == right) {
            return true;
        }
        Map<DataComponentType<?>, Optional<?>> a = left == null ? Map.of() : left.transientPatch;
        Map<DataComponentType<?>, Optional<?>> b = right == null ? Map.of() : right.transientPatch;
        for (var entry : a.entrySet()) {
            if (entry.getKey().streamCodec() != null && !entry.getValue().equals(b.get(entry.getKey()))) {
                return false;
            }
        }
        for (var type : b.keySet()) {
            if (type.streamCodec() != null && !a.containsKey(type)) {
                return false;
            }
        }
        return true;
    }

    public @Nullable CompoundTag encodeNetworkPatch(@Nullable RegistryAccess access) {
        CompoundTag result = null;
        int budget = MAX_NETWORK_PATCH_BYTES;
        for (var entry : transientPatch.entrySet()) {
            DataComponentType<?> type = entry.getKey();
            if (type.streamCodec() != null) {
                ResourceLocation id = LyraCompatRegistries.DATA_COMPONENT_TYPES.getKey(type);
                if (id == null) {
                    throw new EncoderException("Unregistered network component: " + type);
                }
                if (result == null) {
                    result = new CompoundTag();
                }
                if (entry.getValue().isEmpty()) {
                    result.putBoolean(id.toString(), false);
                } else {
                    byte[] bytes = encodeNetworkValue(type, entry.getValue().get(), access, budget);
                    result.putByteArray(id.toString(), bytes);
                    budget -= bytes.length;
                }
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private static <T> byte[] encodeNetworkValue(DataComponentType<T> type, Object value, @Nullable RegistryAccess access, int budget) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(Math.min(64, budget), budget), access);
        try {
            type.streamCodec().encode(buffer, (T) value);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    public void readNetworkPatch(CompoundTag patch, @Nullable RegistryAccess access) {
        int budget = MAX_NETWORK_PATCH_BYTES;
        for (String key : patch.getAllKeys()) {
            DataComponentType<?> type = LyraCompatRegistries.DATA_COMPONENT_TYPES.get(ResourceLocation.tryParse(key));
            if (type != null && type.isTransient() && type.streamCodec() != null) {
                if (patch.contains(key, Tag.TAG_BYTE_ARRAY)) {
                    byte[] bytes = patch.getByteArray(key);
                    if (bytes.length > budget) {
                        throw new DecoderException("Network component patch exceeds its byte budget");
                    }
                    budget -= bytes.length;
                    RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes), access);
                    try {
                        transientPatch.put(type, Optional.of(type.streamCodec().decode(buffer)));
                        if (buffer.isReadable()) {
                            throw new DecoderException("Unread bytes in network component: " + key);
                        }
                    } finally {
                        buffer.release();
                    }
                } else if (patch.contains(key, Tag.TAG_BYTE)) {
                    transientPatch.put(type, Optional.empty());
                }
            }
        }
    }

    public void copyTo(ItemComponentStorage target) {
        target.transientPatch.clear();
        target.transientPatch.putAll(this.transientPatch);
        target.markDirty();
    }

    @SuppressWarnings("unchecked")
    private <T> void applySinglePatch(DataComponentType<T> type, Optional<?> value) {
        if (value.isPresent()) {
            set(type, (T) value.get());
        } else {
            remove(type);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> void applySingleSet(DataComponentType<T> type, Object value) {
        set(type, (T) value);
    }

    @SuppressWarnings("unchecked")
    private static void applyOverlay(DataComponentMap.Builder builder, Map<DataComponentType<?>, Optional<?>> overlay) {
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : overlay.entrySet()) {
            DataComponentType<Object> type = (DataComponentType<Object>) entry.getKey();
            builder.set(type, entry.getValue().orElse(null));
        }
    }

    @SuppressWarnings("unchecked")
    private static void copyPatchEntries(DataComponentPatch.Builder builder, Map<DataComponentType<?>, Optional<?>> source) {
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : source.entrySet()) {
            DataComponentType<Object> type = (DataComponentType<Object>) entry.getKey();
            if (entry.getValue().isPresent()) {
                builder.set(type, entry.getValue().get());
            } else {
                builder.remove(type);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <T> void writePersistentSet(DataComponentType<? super T> type, T value) {
        CompoundTag root = tagGetter.get();
        if (root == null) {
            root = new CompoundTag();
            tagSetter.accept(root);
        }
        if (type == DataComponents.UNBREAKABLE) {
            root.putBoolean(VANILLA_UNBREAKABLE_TAG, true);
        }
        ResourceLocation id = LyraCompatRegistries.DATA_COMPONENT_TYPES.getKey(type);
        Codec<T> codec = (Codec<T>) type.codec();
        if (id != null && codec != null) {
            Tag encoded = codec.encodeStart(NbtOps.INSTANCE, value).result().orElse(null);
            if (encoded != null) {
                CompoundTag compTag = root.contains(COMPONENTS_TAG, Tag.TAG_COMPOUND)
                        ? root.getCompound(COMPONENTS_TAG)
                        : new CompoundTag();
                compTag.put(id.toString(), encoded);
                root.put(COMPONENTS_TAG, compTag);
            }
            removeFromRemovedList(root, id.toString());
        }
        cachedTag = root;
        dirty = false;
    }

    private void writePersistentRemove(DataComponentType<?> type, boolean hasDefault) {
        CompoundTag root = tagGetter.get();
        if (root == null && !hasDefault) {
            return;
        }
        if (root == null) {
            root = new CompoundTag();
            tagSetter.accept(root);
        }
        if (type == DataComponents.UNBREAKABLE) {
            root.remove(VANILLA_UNBREAKABLE_TAG);
        }
        ResourceLocation id = LyraCompatRegistries.DATA_COMPONENT_TYPES.getKey(type);
        if (id != null) {
            String key = id.toString();
            if (root.contains(COMPONENTS_TAG, Tag.TAG_COMPOUND)) {
                CompoundTag compTag = root.getCompound(COMPONENTS_TAG);
                compTag.remove(key);
                if (compTag.isEmpty()) {
                    root.remove(COMPONENTS_TAG);
                }
            }
            if (hasDefault) {
                addToRemovedList(root, key);
            } else {
                removeFromRemovedList(root, key);
            }
        }
        if (root.isEmpty()) {
            tagSetter.accept(null);
            cachedTag = null;
        } else {
            cachedTag = root;
        }
        dirty = false;
    }

    private static void addToRemovedList(CompoundTag root, String key) {
        ListTag list = root.contains(REMOVED_TAG, Tag.TAG_LIST) ? root.getList(REMOVED_TAG, Tag.TAG_STRING) : new ListTag();
        for (int i = 0; i < list.size(); i++) {
            if (list.getString(i).equals(key)) {
                return;
            }
        }
        list.add(StringTag.valueOf(key));
        root.put(REMOVED_TAG, list);
    }

    private static void removeFromRemovedList(CompoundTag root, String key) {
        if (root.contains(REMOVED_TAG, Tag.TAG_LIST)) {
            ListTag list = root.getList(REMOVED_TAG, Tag.TAG_STRING);
            for (int i = list.size() - 1; i >= 0; i--) {
                if (list.getString(i).equals(key)) {
                    list.remove(i);
                }
            }
            if (list.isEmpty()) {
                root.remove(REMOVED_TAG);
            }
        }
    }
}
