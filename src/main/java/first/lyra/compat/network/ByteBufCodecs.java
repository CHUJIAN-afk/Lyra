package first.lyra.compat.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

/** 独立实现的 1.21.1 ByteBufCodecs，兼容常见基础类型、集合与 Codec 包装。 */
public interface ByteBufCodecs {

    StreamCodec<ByteBuf, Boolean> BOOL = StreamCodec.of(ByteBuf::writeBoolean, ByteBuf::readBoolean);
    StreamCodec<ByteBuf, Byte> BYTE = StreamCodec.of((buf, v) -> buf.writeByte(v), ByteBuf::readByte);
    StreamCodec<ByteBuf, Short> SHORT = StreamCodec.of((buf, v) -> buf.writeShort(v), ByteBuf::readShort);
    StreamCodec<ByteBuf, Integer> UNSIGNED_SHORT = StreamCodec.of(ByteBuf::writeShort, ByteBuf::readUnsignedShort);
    StreamCodec<ByteBuf, Integer> INT = StreamCodec.of(ByteBuf::writeInt, ByteBuf::readInt);
    StreamCodec<ByteBuf, Integer> VAR_INT = StreamCodec.of(ByteBufCodecs::writeVarInt, ByteBufCodecs::readVarInt);
    StreamCodec<ByteBuf, Long> LONG = StreamCodec.of(ByteBuf::writeLong, ByteBuf::readLong);
    StreamCodec<ByteBuf, Long> VAR_LONG = StreamCodec.of(ByteBufCodecs::writeVarLong, ByteBufCodecs::readVarLong);
    StreamCodec<ByteBuf, Float> FLOAT = StreamCodec.of(ByteBuf::writeFloat, ByteBuf::readFloat);
    StreamCodec<ByteBuf, Double> DOUBLE = StreamCodec.of(ByteBuf::writeDouble, ByteBuf::readDouble);
    StreamCodec<ByteBuf, byte[]> BYTE_ARRAY = byteArray(1 << 20);
    StreamCodec<ByteBuf, String> STRING_UTF8 = stringUtf8(32767);
    StreamCodec<ByteBuf, UUID> UUID = StreamCodec.of(
            (buf, id) -> {
                buf.writeLong(id.getMostSignificantBits());
                buf.writeLong(id.getLeastSignificantBits());
            },
            buf -> new UUID(buf.readLong(), buf.readLong())
    );
    StreamCodec<ByteBuf, ResourceLocation> RESOURCE_LOCATION = STRING_UTF8.map(ResourceLocation::new, ResourceLocation::toString);
    StreamCodec<ByteBuf, Vector3f> VECTOR3F = StreamCodec.of(
            (buf, v) -> {
                buf.writeFloat(v.x());
                buf.writeFloat(v.y());
                buf.writeFloat(v.z());
            },
            buf -> new Vector3f(buf.readFloat(), buf.readFloat(), buf.readFloat())
    );
    StreamCodec<ByteBuf, Quaternionf> QUATERNIONF = StreamCodec.of(
            (buf, q) -> {
                buf.writeFloat(q.x());
                buf.writeFloat(q.y());
                buf.writeFloat(q.z());
                buf.writeFloat(q.w());
            },
            buf -> new Quaternionf(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat())
    );
    StreamCodec<FriendlyByteBuf, CompoundTag> COMPOUND_TAG = StreamCodec.of(
            FriendlyByteBuf::writeNbt,
            buf -> {
                CompoundTag tag = buf.readAnySizeNbt();
                return tag != null ? tag : new CompoundTag();
            }
    );

    static StreamCodec<ByteBuf, byte[]> byteArray(int maxSize) {
        return new StreamCodec<>() {
            @Override
            public byte[] decode(@NotNull ByteBuf buffer) {
                int size = readVarInt(buffer);
                if (size < 0 || size > maxSize || size > buffer.readableBytes()) {
                    throw new DecoderException("Invalid byte array length " + size);
                }
                byte[] bytes = new byte[size];
                buffer.readBytes(bytes);
                return bytes;
            }

            @Override
            public void encode(@NotNull ByteBuf buffer, byte @NotNull [] value) {
                if (value.length > maxSize) {
                    throw new EncoderException("ByteArray with size " + value.length + " is bigger than allowed " + maxSize);
                }
                writeVarInt(buffer, value.length);
                buffer.writeBytes(value);
            }
        };
    }

    static StreamCodec<ByteBuf, String> stringUtf8(int maxLength) {
        return new StreamCodec<>() {
            @Override
            public String decode(@NotNull ByteBuf buffer) {
                int maxBytes = maxLength * 3;
                int length = readVarInt(buffer);
                if (length > maxBytes) {
                    throw new DecoderException("The received encoded string buffer length is longer than maximum allowed (" + length + " > " + maxBytes + ")");
                }
                if (length < 0) {
                    throw new DecoderException("The received encoded string buffer length is less than zero");
                }
                String value = buffer.toString(buffer.readerIndex(), length, StandardCharsets.UTF_8);
                buffer.readerIndex(buffer.readerIndex() + length);
                if (value.length() > maxLength) {
                    throw new DecoderException("The received string length is longer than maximum allowed (" + value.length() + " > " + maxLength + ")");
                }
                return value;
            }

            @Override
            public void encode(@NotNull ByteBuf buffer, @NotNull String value) {
                if (value.length() > maxLength) {
                    throw new EncoderException("String too big (was " + value.length() + " characters, max " + maxLength + ")");
                }
                byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
                writeVarInt(buffer, bytes.length);
                buffer.writeBytes(bytes);
            }
        };
    }

    static <B extends ByteBuf, V> StreamCodec<B, Optional<V>> optional(StreamCodec<B, V> codec) {
        return new StreamCodec<>() {
            @Override
            public Optional<V> decode(@NotNull B buffer) {
                return buffer.readBoolean() ? Optional.of(codec.decode(buffer)) : Optional.empty();
            }

            @Override
            public void encode(@NotNull B buffer, @NotNull Optional<V> value) {
                buffer.writeBoolean(value.isPresent());
                value.ifPresent(v -> codec.encode(buffer, v));
            }
        };
    }

    static <B extends ByteBuf, V> StreamCodec.CodecOperation<B, V, List<V>> list() {
        return codec -> collection(ArrayList::new, codec, Integer.MAX_VALUE);
    }

    static <B extends ByteBuf, V> StreamCodec.CodecOperation<B, V, List<V>> list(int maxSize) {
        return codec -> collection(ArrayList::new, codec, maxSize);
    }

    static <B extends ByteBuf, V, C extends Collection<V>> StreamCodec<B, C> collection(IntFunction<C> factory, StreamCodec<? super B, V> elementCodec) {
        return collection(factory, elementCodec, Integer.MAX_VALUE);
    }

    static <B extends ByteBuf, V, C extends Collection<V>> StreamCodec<B, C> collection(IntFunction<C> factory, StreamCodec<? super B, V> elementCodec, int maxSize) {
        return new StreamCodec<>() {
            @Override
            public C decode(@NotNull B buffer) {
                int size = readVarInt(buffer);
                if (size > maxSize) {
                    throw new DecoderException("Collection size " + size + " exceeded max " + maxSize);
                }
                C result = factory.apply(Math.min(size, 65536));
                for (int i = 0; i < size; i++) {
                    result.add(elementCodec.decode(buffer));
                }
                return result;
            }

            @Override
            public void encode(@NotNull B buffer, @NotNull C value) {
                if (value.size() > maxSize) {
                    throw new EncoderException("Collection size " + value.size() + " exceeded max " + maxSize);
                }
                writeVarInt(buffer, value.size());
                for (V element : value) {
                    elementCodec.encode(buffer, element);
                }
            }
        };
    }

    static <B extends ByteBuf, K, V, M extends Map<K, V>> StreamCodec<B, M> map(
            IntFunction<? extends M> factory,
            StreamCodec<? super B, K> keyCodec,
            StreamCodec<? super B, V> valueCodec) {
        return new StreamCodec<>() {
            @Override
            public M decode(@NotNull B buffer) {
                int size = readVarInt(buffer);
                M map = factory.apply(Math.min(size, 65536));
                for (int i = 0; i < size; i++) {
                    map.put(keyCodec.decode(buffer), valueCodec.decode(buffer));
                }
                return map;
            }

            @Override
            public void encode(@NotNull B buffer, @NotNull M value) {
                writeVarInt(buffer, value.size());
                for (Map.Entry<K, V> entry : value.entrySet()) {
                    keyCodec.encode(buffer, entry.getKey());
                    valueCodec.encode(buffer, entry.getValue());
                }
            }
        };
    }

    static <T> StreamCodec<ByteBuf, T> idMapper(IntFunction<T> byId, ToIntFunction<T> toId) {
        return new StreamCodec<>() {
            @Override
            public T decode(@NotNull ByteBuf buffer) {
                return byId.apply(readVarInt(buffer));
            }

            @Override
            public void encode(@NotNull ByteBuf buffer, @NotNull T value) {
                writeVarInt(buffer, toId.applyAsInt(value));
            }
        };
    }

    static <T> StreamCodec<FriendlyByteBuf, T> fromCodec(Codec<T> codec) {
        return new StreamCodec<>() {
            @Override
            public T decode(@NotNull FriendlyByteBuf buffer) {
                CompoundTag wrapper = buffer.readAnySizeNbt();
                Tag tag = wrapper != null ? wrapper.get("v") : new CompoundTag();
                return codec.parse(NbtOps.INSTANCE, tag).getOrThrow(false, msg -> {
                    throw new DecoderException("Failed to decode: " + msg);
                });
            }

            @Override
            public void encode(@NotNull FriendlyByteBuf buffer, @NotNull T value) {
                Tag tag = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow(false, msg -> {
                    throw new EncoderException("Failed to encode: " + msg);
                });
                CompoundTag wrapper = new CompoundTag();
                wrapper.put("v", tag);
                buffer.writeNbt(wrapper);
            }
        };
    }

    static <T> StreamCodec<RegistryFriendlyByteBuf, T> fromCodecWithRegistries(Codec<T> codec) {
        return new StreamCodec<>() {
            @Override
            public T decode(@NotNull RegistryFriendlyByteBuf buffer) {
                CompoundTag wrapper = buffer.readAnySizeNbt();
                Tag tag = wrapper != null ? wrapper.get("v") : new CompoundTag();
                DynamicOps<Tag> ops = createOps(buffer.registryAccess());
                return codec.parse(ops, tag).getOrThrow(false, msg -> {
                    throw new DecoderException("Failed to decode: " + msg);
                });
            }

            @Override
            public void encode(@NotNull RegistryFriendlyByteBuf buffer, @NotNull T value) {
                DynamicOps<Tag> ops = createOps(buffer.registryAccess());
                Tag tag = codec.encodeStart(ops, value).getOrThrow(false, msg -> {
                    throw new EncoderException("Failed to encode: " + msg);
                });
                CompoundTag wrapper = new CompoundTag();
                wrapper.put("v", tag);
                buffer.writeNbt(wrapper);
            }
        };
    }

    static <T> StreamCodec<RegistryFriendlyByteBuf, T> registry(ResourceKey<? extends Registry<T>> registryKey) {
        return new StreamCodec<>() {
            @Override
            public T decode(@NotNull RegistryFriendlyByteBuf buffer) {
                Registry<T> registry = buffer.registryAccess().registryOrThrow(registryKey);
                return registry.byIdOrThrow(buffer.readVarInt());
            }

            @Override
            public void encode(@NotNull RegistryFriendlyByteBuf buffer, @NotNull T value) {
                Registry<T> registry = buffer.registryAccess().registryOrThrow(registryKey);
                buffer.writeVarInt(registry.getId(value));
            }
        };
    }

    static <T> StreamCodec<RegistryFriendlyByteBuf, Holder<T>> holderRegistry(ResourceKey<? extends Registry<T>> registryKey) {
        return new StreamCodec<>() {
            @Override
            public Holder<T> decode(@NotNull RegistryFriendlyByteBuf buffer) {
                Registry<T> registry = buffer.registryAccess().registryOrThrow(registryKey);
                return registry.getHolder(buffer.readVarInt()).orElseThrow();
            }

            @Override
            public void encode(@NotNull RegistryFriendlyByteBuf buffer, @NotNull Holder<T> value) {
                Registry<T> registry = buffer.registryAccess().registryOrThrow(registryKey);
                buffer.writeVarInt(registry.getId(value.value()));
            }
        };
    }

    private static DynamicOps<Tag> createOps(RegistryAccess access) {
        return access != null ? RegistryOps.create(NbtOps.INSTANCE, access) : NbtOps.INSTANCE;
    }

    static int readVarInt(ByteBuf buffer) {
        int value = 0;
        int shift = 0;
        byte current;
        do {
            current = buffer.readByte();
            value |= (current & 0x7F) << shift++ * 7;
            if (shift > 5) {
                throw new DecoderException("VarInt too big");
            }
        } while ((current & 0x80) == 0x80);
        return value;
    }

    static void writeVarInt(ByteBuf buffer, int value) {
        while ((value & -128) != 0) {
            buffer.writeByte(value & 0x7F | 0x80);
            value >>>= 7;
        }
        buffer.writeByte(value);
    }

    static long readVarLong(ByteBuf buffer) {
        long value = 0L;
        int shift = 0;
        byte current;
        do {
            current = buffer.readByte();
            value |= (long) (current & 0x7F) << shift++ * 7;
            if (shift > 10) {
                throw new DecoderException("VarLong too big");
            }
        } while ((current & 0x80) == 0x80);
        return value;
    }

    static void writeVarLong(ByteBuf buffer, long value) {
        while ((value & -128L) != 0L) {
            buffer.writeByte((int) (value & 0x7FL) | 0x80);
            value >>>= 7;
        }
        buffer.writeByte((int) value);
    }
}
