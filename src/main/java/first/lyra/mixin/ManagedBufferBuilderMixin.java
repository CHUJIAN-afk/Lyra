package first.lyra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.BufferBuilder;
import first.lyra.client.render.ManagedBufferBuilder;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.ByteBuffer;

@OnlyIn(Dist.CLIENT)
@Mixin(BufferBuilder.class)
public abstract class ManagedBufferBuilderMixin {
    @WrapOperation(method = "<init>(I)V", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/MemoryTracker;create(I)Ljava/nio/ByteBuffer;"))
    private ByteBuffer lyra$allocateCapture(int size, Operation<ByteBuffer> original) {
        return (Object) this instanceof ManagedBufferBuilder ? ManagedBufferBuilder.allocate(size) : original.call(size);
    }

    @WrapOperation(method = "ensureCapacity", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/MemoryTracker;resize(Ljava/nio/ByteBuffer;I)Ljava/nio/ByteBuffer;"))
    private ByteBuffer lyra$growCapture(ByteBuffer previous, int size, Operation<ByteBuffer> original) {
        return (Object) this instanceof ManagedBufferBuilder ? ManagedBufferBuilder.grow(previous, size) : original.call(previous, size);
    }
}
