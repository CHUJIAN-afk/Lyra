package first.lyra.client.render.trail;

import first.lyra.MinecraftTestBootstrap;
import first.lyra.client.render.LyraRenderTypes;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EmissiveTrailTest {
    @Test
    void dropletUsesTheOriginalMaterialUntilOptedIn() {
        MinecraftTestBootstrap.ensureBootstrapped();
        var trail = new DropletTrailContext<AttachmentEntity>();
        List<RenderType> materials = new ArrayList<>();
        MultiBufferSource capture = type -> {
            materials.add(type);
            return null;
        };
        assertEquals(OverlayTexture.NO_OVERLAY, trail.trailOverlay());
        trail.trailBuffer(capture);
        assertSame(trail, trail.emissive());
        trail.trailBuffer(capture);
        assertSame(LyraRenderTypes.getTrail(), materials.get(0));
        assertNotSame(materials.get(0), materials.get(1));
        assertEquals(-1, (short) trail.trailOverlay());
        assertEquals(OverlayTexture.NO_OVERLAY >>> 16, trail.trailOverlay() >>> 16);
        assertEquals(OverlayTexture.NO_OVERLAY, new ConeTrailContext<>().trailOverlay());
    }
}
