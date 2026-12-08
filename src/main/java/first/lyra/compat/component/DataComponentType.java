package first.lyra.compat.component;

import com.mojang.serialization.Codec;
import first.lyra.compat.network.ByteBufCodecs;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import first.lyra.compat.network.StreamCodec;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** 独立实现的 1.21.1 DataComponentType，支持持久化 Codec 与网络 StreamCodec。 */
public interface DataComponentType<T> {

    static <T> Builder<T> builder() {
        return new Builder<>();
    }

    @Nullable Codec<T> codec();

    default Codec<T> codecOrThrow() {
        Codec<T> codec = codec();
        if (codec == null) {
            throw new IllegalStateException(this + " is not a persistent component");
        }
        return codec;
    }

    default boolean isTransient() {
        return codec() == null;
    }

    default boolean isPersistent() {
        return codec() != null;
    }

    @Nullable StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec();

    final class Builder<T> {

        private @Nullable Codec<T> codec;
        private @Nullable StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec;

        public Builder<T> persistent(Codec<T> codec) {
            this.codec = codec;
            return this;
        }

        public Builder<T> networkSynchronized(StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
            this.streamCodec = streamCodec;
            return this;
        }

        public Builder<T> cacheEncoding() {
            return this;
        }

        public DataComponentType<T> build() {
            StreamCodec<? super RegistryFriendlyByteBuf, T> resolvedStream = streamCodec != null
                    ? streamCodec
                    : (codec != null ? ByteBufCodecs.fromCodecWithRegistries(codec) : null);
            return new SimpleType<>(codec, resolvedStream);
        }

        private record SimpleType<T>(@Nullable Codec<T> codec, @Nullable StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) implements DataComponentType<T> {

            @Override
            public @NotNull String toString() {
                return "DataComponentType[persistent=" + (codec != null) + "]";
            }
        }
    }
}
