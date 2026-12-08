package first.lyra.register;

import com.mojang.serialization.Codec;
import com.tterrag.registrate.Registrate;
import com.tterrag.registrate.util.entry.RegistryEntry;
import first.lyra.Lyra;
import first.lyra.common.particle.genericParticle.GenericParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import org.jetbrains.annotations.NotNull;

public class LyraParticleRegister {

    private static final Registrate REGISTER = Lyra.REGISTRATE.get();

    public static final RegistryEntry<ParticleType<GenericParticleOptions>> Generic =
            REGISTER.simple("generic", Registries.PARTICLE_TYPE, () -> new ParticleType<GenericParticleOptions>(true, GenericParticleOptions.DESERIALIZER) {
                @Override
                public @NotNull Codec<GenericParticleOptions> codec() {
                    return GenericParticleOptions.CODEC;
                }
            });

    public static void init() {
    }
}
