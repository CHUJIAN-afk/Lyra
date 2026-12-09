package first.lyra.client.render;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
public final class TrailRenderBatch {

    private static ManagedBufferBuilder vertices;
    private static boolean building;
    private static boolean hasEmissive;
    private static ShaderInstance emissiveShader;
    private static ShaderInstance fabulousShader;
    private static final Matrix4f view = new Matrix4f();
    private static Matrix4f projection;
    private static VertexSorting sorting;
    private static Fog fog;

    public static void setEmissiveShader(ShaderInstance shader) {
        emissiveShader = shader;
    }

    static ShaderInstance emissiveShader() {
        return emissiveShader;
    }

    public static void setFabulousShader(ShaderInstance shader) {
        fabulousShader = shader;
    }

    static ShaderInstance fabulousShader() {
        return fabulousShader;
    }

    public static MultiBufferSource collect(MultiBufferSource buffers) {
        return type -> {
            boolean emissive = type == LyraRenderTypes.getTrail(true);
            return emissive || type == LyraRenderTypes.getTrail() ? trailBuffer(emissive) : buffers.getBuffer(type);
        };
    }

    private static VertexConsumer trailBuffer(boolean emissive) {
        if (!building) {
            var trail = LyraRenderTypes.getTrail();
            if (vertices == null) {
                vertices = new ManagedBufferBuilder(trail.bufferSize());
            }
            vertices.begin(trail.mode(), trail.format());
            building = true;
            hasEmissive = false;
            view.set(RenderSystem.getModelViewMatrix());
            projection = new Matrix4f(RenderSystem.getProjectionMatrix());
            sorting = RenderSystem.getVertexSorting();
            fog = Fog.capture();
        }
        hasEmissive |= emissive;
        return vertices;
    }

    public static void draw() {
        if (building) {
            building = false;
            vertices.setQuadSorting(sorting);
            BufferBuilder.RenderedBuffer mesh = vertices.endOrDiscardIfEmpty();
            if (mesh != null) {
                var minecraft = Minecraft.getInstance();
                var main = minecraft.getMainRenderTarget();
                var scene = Minecraft.useShaderTransparency() ? minecraft.levelRenderer.getParticlesTarget() : null;
                RenderState state = new RenderState();
                Matrix4f previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
                VertexSorting previousSorting = RenderSystem.getVertexSorting();
                Fog previousFog = Fog.capture();
                main.bindWrite(true);
                PoseStack modelView = RenderSystem.getModelViewStack();
                modelView.pushPose();
                modelView.last().pose().set(view);
                RenderSystem.applyModelViewMatrix();
                RenderSystem.setProjectionMatrix(projection, sorting);
                fog.apply();
                if (scene != null) {
                    var clouds = minecraft.levelRenderer.getCloudsTarget();
                    fabulousShader.setSampler("SceneDepth", scene.getDepthTextureId());
                    fabulousShader.setSampler("CloudColor", clouds.getColorTextureId());
                    fabulousShader.setSampler("CloudDepth", clouds.getDepthTextureId());
                    fabulousShader.safeGetUniform("HasClouds").set(minecraft.options.getCloudsType() != CloudStatus.OFF ? 1 : 0);
                    RenderSystem.disableDepthTest();
                    LyraRenderTypes.FABULOUS_TRAIL.setupRenderState();
                    BufferUploader.drawWithShader(mesh);
                    LyraRenderTypes.FABULOUS_TRAIL.clearRenderState();
                } else {
                    var trail = LyraRenderTypes.getTrail(hasEmissive);
                    trail.setupRenderState();
                    BufferUploader.drawWithShader(mesh);
                    trail.clearRenderState();
                }
                previousFog.apply();
                RenderSystem.setProjectionMatrix(previousProjection, previousSorting);
                modelView.popPose();
                RenderSystem.applyModelViewMatrix();
                state.restore();
            }
        }
    }

    public static void close() {
        if (vertices != null) {
            vertices.close();
            vertices = null;
        }
        building = false;
    }

    private record Fog(float start, float end, FogShape shape, float[] color) {

        private static Fog capture() {
            return new Fog(RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd(),
                    RenderSystem.getShaderFogShape(), RenderSystem.getShaderFogColor().clone());
        }

        private void apply() {
            RenderSystem.setShaderFogStart(start);
            RenderSystem.setShaderFogEnd(end);
            RenderSystem.setShaderFogShape(shape);
            RenderSystem.setShaderFogColor(color[0], color[1], color[2], color[3]);
        }
    }
}
