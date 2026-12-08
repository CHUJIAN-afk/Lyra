package first.lyra.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.Tesselator;
import first.lyra.MinecraftTestBootstrap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.*;

class AfterimageBufferTest {
    @BeforeAll
    static void bootstrap() {
        MinecraftTestBootstrap.ensureBootstrapped();
    }

    @Test
    void managedGrowthPreservesAllBytesAndNativeOrder() {
        ByteBuffer first = ManagedBufferBuilder.allocate(32);
        first.putInt(0, 0x12345678);
        first.putInt(28, -72);
        first.limit(12).position(3);
        ByteBuffer grown = ManagedBufferBuilder.grow(first, 128);
        assertTrue(grown.isDirect());
        assertEquals(ByteOrder.nativeOrder(), grown.order());
        assertEquals(0, grown.position());
        assertEquals(128, grown.capacity());
        assertEquals(0x12345678, grown.getInt(0));
        assertEquals(-72, grown.getInt(28));
        assertEquals(3, first.position());
        assertEquals(12, first.limit());
    }

    @Test
    void capturesReuseSlotsAcrossTexturesAndReleaseThemOnReload() {
        AfterimageManager.close();
        RenderType a = RenderType.entityCutout(new ResourceLocation("lyra", "afterimage_test_a"));
        RenderType b = RenderType.entityCutout(new ResourceLocation("lyra", "afterimage_test_b"));
        BufferBuilder slot;
        try (AfterimageManager.Capture capture = new AfterimageManager.Capture(type -> Tesselator.getInstance().getBuilder())) {
            capture.getBuffer(a);
            capture.getBuffer(b);
            slot = capture.builders.get(a);
            assertNotSame(slot, capture.builders.get(b));
        }
        assertFalse(slot.building());
        try (AfterimageManager.Capture capture = new AfterimageManager.Capture(type -> Tesselator.getInstance().getBuilder())) {
            capture.getBuffer(b);
            assertSame(slot, capture.builders.get(b));
        }
        AfterimageManager.close();
        try (AfterimageManager.Capture capture = new AfterimageManager.Capture(type -> Tesselator.getInstance().getBuilder())) {
            capture.getBuffer(a);
            assertNotSame(slot, capture.builders.get(a));
        } finally {
            AfterimageManager.close();
        }
    }
}
