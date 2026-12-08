package first.lyra.compat.attachment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import first.lyra.compat.network.StreamCodec;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import java.util.function.Supplier;

/** 独立实现的 1.21.1 数据附件类型定义，支持默认构造、Codec 持久化、死亡保留与网络同步。 */
public final class AttachmentType<T> {

    private final Function<IAttachmentHolder, T> defaultValueSupplier;
    private final @Nullable IAttachmentSerializer<Tag, T> serializer;
    private final @Nullable AttachmentSyncHandler<T> syncHandler;
    private final boolean copyOnDeath;
    private final @Nullable IAttachmentCopyHandler<T> copyHandler;

    private AttachmentType(
            Function<IAttachmentHolder, T> defaultValueSupplier,
            @Nullable IAttachmentSerializer<Tag, T> serializer,
            @Nullable AttachmentSyncHandler<T> syncHandler,
            boolean copyOnDeath,
            @Nullable IAttachmentCopyHandler<T> copyHandler) {
        this.defaultValueSupplier = defaultValueSupplier;
        this.serializer = serializer;
        this.syncHandler = syncHandler;
        this.copyOnDeath = copyOnDeath;
        this.copyHandler = copyHandler;
    }

    public static <T> Builder<T> builder(Supplier<T> defaultValueSupplier) {
        return new Builder<>(holder -> defaultValueSupplier.get());
    }

    public static <T> Builder<T> builder(Function<IAttachmentHolder, T> defaultValueSupplier) {
        return new Builder<>(defaultValueSupplier);
    }

    public T createDefault(IAttachmentHolder holder) {
        return defaultValueSupplier.apply(holder);
    }

    public @Nullable IAttachmentSerializer<Tag, T> serializer() {
        return serializer;
    }

    public boolean isSerializable() {
        return serializer != null;
    }

    public @Nullable AttachmentSyncHandler<T> syncHandler() {
        return syncHandler;
    }

    public boolean isSynced() {
        return syncHandler != null;
    }

    public boolean isCopyOnDeath() {
        return copyOnDeath;
    }

    public @Nullable IAttachmentCopyHandler<T> copyHandler() {
        return copyHandler;
    }

    public static final class Builder<T> {

        private final Function<IAttachmentHolder, T> defaultValueSupplier;
        private @Nullable IAttachmentSerializer<Tag, T> serializer;
        private @Nullable AttachmentSyncHandler<T> syncHandler;
        private boolean copyOnDeath;
        private @Nullable IAttachmentCopyHandler<T> copyHandler;

        private Builder(Function<IAttachmentHolder, T> defaultValueSupplier) {
            this.defaultValueSupplier = defaultValueSupplier;
        }

        public Builder<T> serialize(Codec<T> codec) {
            this.serializer = new IAttachmentSerializer<>() {
                @Override
                public T read(IAttachmentHolder holder, Tag tag, @Nullable RegistryAccess access) {
                    DynamicOps<Tag> ops = access != null ? RegistryOps.create(NbtOps.INSTANCE, access) : NbtOps.INSTANCE;
                    return codec.parse(ops, tag).result().orElseGet(() -> defaultValueSupplier.apply(holder));
                }

                @Override
                public @Nullable Tag write(T attachment, @Nullable RegistryAccess access) {
                    DynamicOps<Tag> ops = access != null ? RegistryOps.create(NbtOps.INSTANCE, access) : NbtOps.INSTANCE;
                    return codec.encodeStart(ops, attachment).result().orElse(null);
                }
            };
            return this;
        }

        public Builder<T> serialize(IAttachmentSerializer<Tag, T> serializer) {
            this.serializer = serializer;
            return this;
        }

        public Builder<T> copyOnDeath() {
            this.copyOnDeath = true;
            return this;
        }

        public Builder<T> copyHandler(IAttachmentCopyHandler<T> copyHandler) {
            this.copyHandler = copyHandler;
            return this;
        }

        public Builder<T> sync(AttachmentSyncHandler<T> syncHandler) {
            this.syncHandler = syncHandler;
            return this;
        }

        public Builder<T> sync(StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
            this.syncHandler = new AttachmentSyncHandler<>() {
                @Override
                public void write(@NotNull RegistryFriendlyByteBuf buf, T attachment, boolean initialSync) {
                    streamCodec.encode(buf, attachment);
                }

                @Override
                public T read(@NotNull IAttachmentHolder holder, @NotNull RegistryFriendlyByteBuf buf, @Nullable T previousValue) {
                    return streamCodec.decode(buf);
                }
            };
            return this;
        }

        public AttachmentType<T> build() {
            return new AttachmentType<>(defaultValueSupplier, serializer, syncHandler, copyOnDeath, copyHandler);
        }
    }
}
