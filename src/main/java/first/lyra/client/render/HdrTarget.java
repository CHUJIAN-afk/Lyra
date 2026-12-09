package first.lyra.client.render;

import java.util.IdentityHashMap;
import java.util.Map;
import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;

import static org.lwjgl.opengl.GL33.*;

public class HdrTarget extends TextureTarget {
    private static final Map<RenderTarget, Integer> framebuffers = new IdentityHashMap<>();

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
        int fbo = framebuffers.computeIfAbsent(target, key -> glGenFramebuffers());
        glBindFramebuffer(GL_FRAMEBUFFER, fbo);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, color(target), 0);
        if (target.useDepth) {
            glFramebufferTexture2D(GL_FRAMEBUFFER, target.useStencil ? GL_DEPTH_STENCIL_ATTACHMENT : GL_DEPTH_ATTACHMENT,
                    GL_TEXTURE_2D, depth(target), 0);
        }
        if (viewport) {
            glViewport(0, 0, target.width, target.height);
        }
    }

    @Override
    public void destroyBuffers() {
        Integer framebuffer = framebuffers.remove(this);
        if (framebuffer != null) {
            glDeleteFramebuffers(framebuffer);
        }
        super.destroyBuffers();
    }

    static void releaseBindings() {
        framebuffers.values().forEach(org.lwjgl.opengl.GL30::glDeleteFramebuffers);
        framebuffers.clear();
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
