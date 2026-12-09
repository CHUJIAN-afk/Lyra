package first.lyra.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.nio.ByteBuffer;

@OnlyIn(Dist.CLIENT)
@Mixin(BufferBuilder.class)
public interface BufferBuilderAccessor {

    @Accessor("buffer")
    ByteBuffer lyra$getBuffer();

    @Accessor("buffer")
    void lyra$setBuffer(ByteBuffer buffer);
}
