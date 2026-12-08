package first.lyra.mixin;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@OnlyIn(Dist.CLIENT)
@Mixin(targets = "net.minecraft.client.particle.ParticleEngine$MutableSpriteSet")
public interface ParticleSpriteSetAccessor {

    @Accessor("sprites")
    List<TextureAtlasSprite> lyra$getSprites();
}
