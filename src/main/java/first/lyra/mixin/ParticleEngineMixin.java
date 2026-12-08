package first.lyra.mixin;

import first.lyra.client.render.GenericParticleRenderer;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@OnlyIn(Dist.CLIENT)
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void lyra$tickGenericParticles(CallbackInfo ci) {
        GenericParticleRenderer.tick();
    }

    @Inject(method = "clearParticles", at = @At("HEAD"))
    private void lyra$clearGenericParticles(CallbackInfo ci) {
        GenericParticleRenderer.clear();
    }
}
