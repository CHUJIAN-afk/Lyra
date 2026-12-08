package first.lyra.common.particle.genericParticle;

import first.lyra.client.render.GenericParticleRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

@OnlyIn(Dist.CLIENT)
public class GenericParticleProvider implements ParticleProvider<GenericParticleOptions> {

    private final SpriteSet sprite;

    public GenericParticleProvider(SpriteSet sprite) {
        this.sprite = sprite;
    }

    @Override
    public Particle createParticle(@NotNull GenericParticleOptions options, @NotNull ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
        GenericParticleRenderer.add(x, y, z, vx, vy, vz, sprite, options);
        return null;
    }
}
