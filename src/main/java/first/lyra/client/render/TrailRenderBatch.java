package first.lyra.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.blaze3d.opengl.GlTexture;
import first.lyra.Lyra;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.level.CardinalLighting;
import org.joml.Matrix4f;

import static org.lwjgl.opengl.GL33.*;

public final class TrailRenderBatch {
    private static EffectShader shader;

    private static final Matrix4f view = new Matrix4f();
    private static ByteBufferBuilder storage;
    private static BufferBuilder vertices;

    public static void setShader(EffectShader value) {
        shader = value;
    }

    public static MultiBufferSource collect(MultiBufferSource source) {
        return type -> type == LyraRenderTypes.getTrail() ? trail() : source.getBuffer(type);
    }

    private static VertexConsumer trail() {
        if (vertices == null) {
            var type = LyraRenderTypes.getTrail();
            if (storage == null) {
                storage = new ByteBufferBuilder(type.bufferSize());
            }
            view.set(RenderSystem.getModelViewMatrix());
            vertices = new BufferBuilder(storage, type.mode(), type.format());
        }
        return vertices;
    }

    public static void draw() {
        draw(null);
    }

    public static void draw(RenderTarget sortedTarget) {
        draw(sortedTarget, null);
    }

    public static void drawAfterShaders(CameraRenderState camera) {
        draw(null, camera);
    }

    private static void draw(RenderTarget sortedTarget, CameraRenderState camera) {
        if (vertices != null) {
            var mesh = vertices.build();
            vertices = null;
            if (mesh != null) {
                mesh.sortQuads(storage, VertexSorting.DISTANCE_TO_ORIGIN);
                var previousColor = RenderSystem.outputColorTextureOverride;
                var previousDepth = RenderSystem.outputDepthTextureOverride;
                var matrices = RenderSystem.getModelViewStack();
                matrices.pushMatrix().set(view);
                try {
                    if (camera != null) {
                        var minecraft = Minecraft.getInstance();
                        var state = new RenderState();
                        try {
                            // Iris has resolved the shaderpack; write into the final scene with its depth still intact.
                            HdrTarget.bind(minecraft.getMainRenderTarget(), true);
                            glDisable(GL_SCISSOR_TEST);
                            glColorMask(true, true, true, true);
                            glDisable(GL_CULL_FACE);
                            glEnable(GL_DEPTH_TEST);
                            glDepthFunc(GL_LEQUAL);
                            glDepthMask(false);
                            glEnable(GL_BLEND);
                            glBlendEquation(GL_FUNC_ADD);
                            glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
                            shader.setSampler("Sampler0", ((GlTexture) minecraft.getTextureManager().getTexture(Lyra.rl("textures/trail.png")).getTexture()).glId());
                            shader.setSampler("Sampler1", ((GlTexture) minecraft.gameRenderer.overlayTexture().getTextureView().texture()).glId());
                            shader.setSampler("Sampler2", ((GlTexture) minecraft.gameRenderer.lightmap().texture()).glId());
                            shader.safeGetUniform("ModelViewMat").set(view);
                            shader.safeGetUniform("ProjMat").set(camera.projectionMatrix);
                            shader.safeGetUniform("NetherLighting").set(minecraft.level.dimensionType().cardinalLightType() == CardinalLighting.Type.NETHER ? 1 : 0);
                            var fog = camera.fogData;
                            shader.safeGetUniform("FogStart").set(Math.min(fog.environmentalStart, fog.renderDistanceStart));
                            shader.safeGetUniform("FogEnd").set(Math.min(fog.environmentalEnd, fog.renderDistanceEnd));
                            shader.safeGetUniform("FogColor").set(fog.color.x, fog.color.y, fog.color.z, fog.color.w);
                            shader.apply();
                            try {
                                EffectPipeline.draw(mesh);
                            } finally {
                                shader.clear();
                            }
                        } finally {
                            state.restore();
                        }
                    } else if (sortedTarget == null) {
                        LyraRenderTypes.getTrail().draw(mesh);
                    } else {
                        RenderSystem.outputColorTextureOverride = sortedTarget.getColorTextureView();
                        RenderSystem.outputDepthTextureOverride = sortedTarget.getDepthTextureView();
                        LyraRenderTypes.SORTED_TRAIL.draw(mesh);
                    }
                } finally {
                    RenderSystem.outputColorTextureOverride = previousColor;
                    RenderSystem.outputDepthTextureOverride = previousDepth;
                    matrices.popMatrix();
                }
            }
        }
    }

    public static void close() {
        if (storage != null) {
            storage.close();
            storage = null;
            vertices = null;
        }
    }
}
