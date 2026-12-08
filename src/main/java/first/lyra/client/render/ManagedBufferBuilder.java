package first.lyra.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Uses JVM-owned direct storage so dropping a capture at resource reload does not orphan native memory. */
@OnlyIn(Dist.CLIENT)
public final class ManagedBufferBuilder extends BufferBuilder {
    public ManagedBufferBuilder(int capacity) {
        super(capacity);
    }

    public static ByteBuffer allocate(int size) {
        return ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder());
    }

    public static ByteBuffer grow(ByteBuffer previous, int size) {
        ByteBuffer next = allocate(size);
        next.put(0, previous.duplicate().clear(), 0, previous.capacity());
        return next;
    }
}
