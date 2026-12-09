package first.lyra.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import first.lyra.mixin.BufferBuilderAccessor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/** 沿用原版 MemoryTracker 分配器并在关闭时显式释放并置空底层缓冲。 */
@OnlyIn(Dist.CLIENT)
public final class ManagedBufferBuilder extends BufferBuilder implements AutoCloseable {

    public ManagedBufferBuilder(int capacity) {
        super(capacity);
    }

    @Override
    public void close() {
        if ((Object) this instanceof BufferBuilderAccessor accessor) {
            ByteBuffer buffer = accessor.lyra$getBuffer();
            if (buffer != null) {
                accessor.lyra$setBuffer(null);
                long address = MemoryUtil.memAddressSafe(buffer);
                if (address != 0L) {
                    MemoryUtil.getAllocator(false).free(address);
                }
            }
        }
    }
}
