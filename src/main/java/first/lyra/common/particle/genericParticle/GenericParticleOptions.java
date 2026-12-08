package first.lyra.common.particle.genericParticle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import first.lyra.compat.network.StreamCodec;
import first.lyra.register.LyraParticleRegister;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * 通用粒子选项，支持配置中心颜色、边缘颜色（RGB）、寿命、旋转速度、阻力、大小。
 */
public record GenericParticleOptions(int centerColor, int edgeColor, int lifetime, float spinSpeed, float friction, float scale) implements ParticleOptions {

    public static final Codec<GenericParticleOptions> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.fieldOf("centerColor").forGetter(GenericParticleOptions::centerColor),
                    Codec.INT.fieldOf("edgeColor").forGetter(GenericParticleOptions::edgeColor),
                    Codec.INT.fieldOf("lifetime").forGetter(GenericParticleOptions::lifetime),
                    Codec.FLOAT.fieldOf("spinSpeed").forGetter(GenericParticleOptions::spinSpeed),
                    Codec.FLOAT.fieldOf("friction").forGetter(GenericParticleOptions::friction),
                    Codec.FLOAT.fieldOf("scale").forGetter(GenericParticleOptions::scale)
            ).apply(instance, GenericParticleOptions::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, GenericParticleOptions> STREAM_CODEC = StreamCodec.of(
            GenericParticleOptions::writeCompact,
            GenericParticleOptions::readCompact
    );

    public static final Deserializer<GenericParticleOptions> DESERIALIZER = new Deserializer<>() {
        @Override
        public @NotNull GenericParticleOptions fromCommand(@NotNull ParticleType<GenericParticleOptions> type, @NotNull StringReader reader) throws CommandSyntaxException {
            reader.expect(' ');
            int center = reader.readInt();
            reader.expect(' ');
            int edge = reader.readInt();
            reader.expect(' ');
            int life = reader.readInt();
            reader.expect(' ');
            float spin = reader.readFloat();
            reader.expect(' ');
            float fric = reader.readFloat();
            reader.expect(' ');
            float sc = reader.readFloat();
            return new GenericParticleOptions(center, edge, life, spin, fric, sc);
        }

        @Override
        public @NotNull GenericParticleOptions fromNetwork(@NotNull ParticleType<GenericParticleOptions> type, @NotNull FriendlyByteBuf buffer) {
            return readCompact(buffer);
        }
    };

    private static void writeCompact(FriendlyByteBuf buffer, GenericParticleOptions options) {
        int flags = (options.centerColor == options.edgeColor ? 1 : 0)
                | (options.centerColor >>> 24 != 0 ? 2 : 0)
                | (options.edgeColor >>> 24 != 0 ? 4 : 0)
                | (Float.floatToRawIntBits(options.spinSpeed) != 0 ? 8 : 0)
                | (options.friction != 1.0F ? 16 : 0)
                | (options.scale != 1.0F ? 32 : 0)
                | (options.lifetime >>> 28 != 0 ? 64 : 0);
        buffer.writeByte(flags);
        if ((flags & 2) != 0) {
            buffer.writeInt(options.centerColor);
        } else {
            buffer.writeMedium(options.centerColor);
        }
        if ((flags & 1) == 0) {
            if ((flags & 4) != 0) {
                buffer.writeInt(options.edgeColor);
            } else {
                buffer.writeMedium(options.edgeColor);
            }
        }
        if ((flags & 64) != 0) {
            buffer.writeInt(options.lifetime);
        } else {
            buffer.writeVarInt(options.lifetime);
        }
        if ((flags & 8) != 0) {
            buffer.writeFloat(options.spinSpeed);
        }
        if ((flags & 16) != 0) {
            buffer.writeFloat(options.friction);
        }
        if ((flags & 32) != 0) {
            buffer.writeFloat(options.scale);
        }
    }

    private static GenericParticleOptions readCompact(FriendlyByteBuf buffer) {
        int flags = buffer.readUnsignedByte();
        int center = (flags & 2) != 0 ? buffer.readInt() : buffer.readUnsignedMedium();
        int edge = (flags & 1) != 0 ? center : (flags & 4) != 0 ? buffer.readInt() : buffer.readUnsignedMedium();
        int lifetime = (flags & 64) != 0 ? buffer.readInt() : buffer.readVarInt();
        float spin = (flags & 8) != 0 ? buffer.readFloat() : 0.0F;
        float friction = (flags & 16) != 0 ? buffer.readFloat() : 1.0F;
        float scale = (flags & 32) != 0 ? buffer.readFloat() : 1.0F;
        return new GenericParticleOptions(center, edge, lifetime, spin, friction, scale);
    }

    @Override
    public @NotNull ParticleType<GenericParticleOptions> getType() {
        return LyraParticleRegister.Generic.get();
    }

    @Override
    public void writeToNetwork(@NotNull FriendlyByteBuf buffer) {
        writeCompact(buffer, this);
    }

    @Override
    public @NotNull String writeToString() {
        return String.format(Locale.ROOT, "lyra:generic %d %d %d %.4f %.4f %.4f", centerColor, edgeColor, lifetime, spinSpeed, friction, scale);
    }
}
