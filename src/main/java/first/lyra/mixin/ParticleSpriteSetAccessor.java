package first.lyra.mixin;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(targets = "net.minecraft.client.particle.ParticleResources$MutableSpriteSet")
public interface ParticleSpriteSetAccessor {

    @Accessor("sprites")
    List<TextureAtlasSprite> lyra$getSprites();
}
