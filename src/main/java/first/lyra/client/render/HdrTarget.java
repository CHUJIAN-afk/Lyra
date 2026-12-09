package first.lyra.client.render;

import com.mojang.blaze3d.GraphicsWorkarounds;
import com.mojang.blaze3d.opengl.DirectStateAccess;
import org.lwjgl.opengl.GL;
import java.util.HashSet;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL33.*;

public class HdrTarget extends TextureTarget {
    private static DirectStateAccess access;
    public HdrTarget(int width, int height, boolean depth) {
        super("Lyra HDR", width, height, depth);
    }

    @Override
    public void createBuffers(int width, int height) {
        super.createBuffers(width, height);
        int previous = glGetInteger(GL_TEXTURE_BINDING_2D);
        glBindTexture(GL_TEXTURE_2D, getColorTextureId());
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA16F, width, height, 0, GL_RGBA, GL_HALF_FLOAT, (ByteBuffer) null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glBindTexture(GL_TEXTURE_2D, previous);
        RenderSystem.getDevice().createCommandEncoder().clearColorTexture(getColorTexture(), 0);
    }

    public static int color(RenderTarget target) {
        return ((GlTexture) target.getColorTexture()).glId();
    }

    public static int depth(RenderTarget target) {
        return ((GlTexture) target.getDepthTexture()).glId();
    }

    public static void bind(RenderTarget target, boolean viewport) {
        var color = (GlTexture) target.getColorTexture();
        if (access == null) {
            access = DirectStateAccess.create(GL.getCapabilities(), new HashSet<>(), GraphicsWorkarounds.get(RenderSystem.getDevice()));
        }
        glBindFramebuffer(GL_FRAMEBUFFER, color.getFbo(access, target.getDepthTexture()));
        if (viewport) {
            glViewport(0, 0, target.width, target.height);
        }
    }

    public int getColorTextureId() {
        return color(this);
    }

    public int getDepthTextureId() {
        return depth(this);
    }

    public void bindWrite(boolean viewport) {
        bind(this, viewport);
    }

    public static HdrTarget resize(HdrTarget target, int width, int height, boolean depth) {
        if (target == null) {
            target = new HdrTarget(width, height, depth);
        } else if (target.width != width || target.height != height) {
            target.resize(width, height);
        }
        return target;
    }
}
