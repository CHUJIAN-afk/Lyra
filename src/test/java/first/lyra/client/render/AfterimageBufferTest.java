package first.lyra.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import first.lyra.MinecraftTestBootstrap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.management.BufferPoolMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AfterimageBufferTest {
    @BeforeAll
    static void bootstrap() {
        MinecraftTestBootstrap.ensureBootstrapped();
    }

    @Test
    void managedBufferUsesNativeMemoryTrackerGrowth() {
        BufferPoolMXBean direct = ManagementFactory.getPlatformMXBeans(BufferPoolMXBean.class).stream()
                .filter(bean -> "direct".equals(bean.getName()))
                .findFirst()
                .orElseThrow();
        new ManagedBufferBuilder(16).close();
        long before = direct.getTotalCapacity();
        ManagedBufferBuilder builder = new ManagedBufferBuilder(256);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 4000; i++) {
            builder.vertex(i, 1, 2).color(255, 255, 255, 255).endVertex();
        }
        BufferBuilder.RenderedBuffer rendered = builder.end();
        assertEquals(4000, rendered.drawState().vertexCount());
        assertEquals(3999f, rendered.vertexBuffer().getFloat(3999 * 16));
        rendered.release();
        builder.close();
        builder.close();
        assertEquals(before, direct.getTotalCapacity());
    }

    @Test
    void capturesReuseSlotsAcrossTexturesAndTrackOverflowAndReleaseOnReload() {
        AfterimageManager.close();
        RenderType a = RenderType.entityCutout(new ResourceLocation("lyra", "afterimage_test_a"));
        RenderType b = RenderType.entityCutout(new ResourceLocation("lyra", "afterimage_test_b"));
        ManagedBufferBuilder slot;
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
        List<RenderType> layers = new ArrayList<>();
        for (int i = 0; i < 35; i++) {
            layers.add(RenderType.entityCutoutNoCull(new ResourceLocation("lyra", "afterimage_overflow_" + i)));
        }
        AfterimageManager.Capture overflowCapture = new AfterimageManager.Capture(type -> Tesselator.getInstance().getBuilder());
        try (overflowCapture) {
            for (RenderType layer : layers) {
                overflowCapture.getBuffer(layer);
            }
            assertEquals(35, overflowCapture.builders.size());
            assertEquals(3, overflowCapture.overflow.size());
        }
        assertTrue(overflowCapture.overflow.isEmpty());
        AfterimageManager.close();
        try (AfterimageManager.Capture capture = new AfterimageManager.Capture(type -> Tesselator.getInstance().getBuilder())) {
            capture.getBuffer(a);
            assertNotSame(slot, capture.builders.get(a));
        } finally {
            AfterimageManager.close();
        }
    }
}
