package first.lyra.client.render;

import com.mojang.blaze3d.opengl.GlTexture;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import first.lyra.client.light.LyraLights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.lwjgl.opengl.GL33.*;

public final class WholeModelTransparency {
    private static final List<Model> MODELS = new ArrayList<>();
    private static final Map<RenderType, Material> MATERIALS = new IdentityHashMap<>();
    private static final Capture CAPTURE = new Capture();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f CLIP = new Matrix4f();
    private static Capture active;
    private static EffectShader shader;
    private static TextureTarget target;
    private static int width;
    private static int height;

    private WholeModelTransparency() {
    }

    public static void setShader(EffectShader value) {
        shader = value;
    }

    public static void render(PoseStack poseStack, MultiBufferSource original, float alpha, int packedLight, Consumer<MultiBufferSource> draw) {
        if (alpha > 0) {
            if (IrisCompat.isShadowPass()) {
                draw.accept(new ShadowBufferSource(original, alpha));
            } else if (active != null) {
                draw.accept(new ColorBufferSource(active).setAlpha(alpha));
            } else if (alpha >= 1) {
                draw.accept(original);
            } else {
                prepareFrame();
                active = CAPTURE;
                try {
                    draw.accept(CAPTURE);
                } finally {
                    active = null;
                }
                List<Batch> batches = new ArrayList<>(CAPTURE.materials.size());
                Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
                Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
                for (Material material : CAPTURE.materials) {
                    MeshData mesh = material.builder.build();
                    material.builder = null;
                    if (mesh != null) {
                        batches.add(new Batch(material, mesh));
                        bounds(mesh, min, max);
                    }
                }
                CAPTURE.materials.clear();
                enqueue(poseStack, batches, min, max, alpha, -1, packedLight);
            }
        }
    }

    static void renderAfterimage(PoseStack poseStack, List<AfterimageManager.Mesh> meshes, float alpha, int tint, int packedLight) {
        if (alpha > 0) {
            prepareFrame();
            List<Batch> batches = new ArrayList<>(meshes.size());
            Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
            Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
            for (AfterimageManager.Mesh saved : meshes) {
                Material material = MATERIALS.computeIfAbsent(saved.type(), Material::new);
                long address = material.memory.reserve(saved.vertices().length);
                MemoryUtil.memByteBuffer(address, saved.vertices().length).put(saved.vertices());
                MeshData mesh = new MeshData(material.memory.build(), saved.state());
                AfterimageManager.transform(mesh, poseStack.last().pose(), poseStack.last().normal());
                batches.add(new Batch(material, mesh));
                bounds(mesh, min, max);
            }
            enqueue(poseStack, batches, min, max, alpha, tint, packedLight);
        }
    }

    private static void prepareFrame() {
        if (MODELS.isEmpty()) {
            Minecraft client = Minecraft.getInstance();
            PROJECTION.set(client.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState.projectionMatrix);
            VIEW.set(RenderSystem.getModelViewMatrix());
            CLIP.set(PROJECTION).mul(VIEW);
            width = client.getMainRenderTarget().width;
            height = client.getMainRenderTarget().height;
        }
    }

    private static void enqueue(PoseStack pose, List<Batch> batches, Vector3f min, Vector3f max, float alpha, int tint, int light) {
        if (!batches.isEmpty()) {
            Rect rect = rectangle(min, max);
            if (rect.width > 0 && rect.height > 0) {
                var matrix = pose.last().pose();
                double distance = (double)matrix.m30() * matrix.m30() + (double)matrix.m31() * matrix.m31() + (double)matrix.m32() * matrix.m32();
                MODELS.add(new Model(batches, rect, alpha, tint, light, distance));
            } else {
                batches.forEach(batch -> batch.mesh.close());
            }
        }
    }

    public static void prepareLighting() {
        if (!MODELS.isEmpty() && shader != null) {
            int program = glGetInteger(GL_CURRENT_PROGRAM);
            shader.safeGetUniform("LyraEnabled").set(LyraLights.hasLights() ? 1 : 0);
            shader.safeGetUniform("LyraShadowSamples").set(16);
            if (LyraLights.hasLights()) {
                LyraLights.bindLights(shader);
            }
            glUseProgram(program);
        }
    }

    public static void finishFrame() {
        if (!MODELS.isEmpty()) {
            Minecraft client = Minecraft.getInstance();
            RenderTarget main = client.getMainRenderTarget();
            if (shader != null && width == main.width && height == main.height) {
                if (target == null) {
                    target = new TextureTarget("Lyra transparent models", width, height, true);
                } else if (target.width != width || target.height != height) {
                    target.resize(width, height);
                }
                MODELS.sort(Comparator.comparingDouble(Model::distance).reversed());
                var previousColor = RenderSystem.outputColorTextureOverride;
                var previousDepth = RenderSystem.outputDepthTextureOverride;
                var scissor = RenderSystem.getScissorStateForRenderTypeDraws();
                boolean clipped = scissor.enabled();
                int sx = scissor.x(), sy = scissor.y(), sw = scissor.width(), sh = scissor.height();
                var view = RenderSystem.getModelViewStack();
                view.pushMatrix().set(VIEW);
                try {
                    for (Model model : MODELS) {
                        Rect rect = model.rect;
                        RenderSystem.outputColorTextureOverride = target.getColorTextureView();
                        RenderSystem.outputDepthTextureOverride = target.getDepthTextureView();
                        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorTexture(), 0,
                                target.getDepthTexture(), 1, rect.x, rect.y, rect.width, rect.height);
                        RenderSystem.enableScissorForRenderTypeDraws(rect.x, rect.y, rect.width, rect.height);
                        for (Batch batch : model.batches) {
                            MeshData mesh = batch.forDraw();
                            if (batch.material.type.sortOnUpload()) {
                                mesh.sortQuads(batch.material.memory, RenderSystem.getProjectionType().vertexSorting());
                            }
                            batch.material.type.draw(mesh);
                        }
                        RenderSystem.outputColorTextureOverride = previousColor;
                        RenderSystem.outputDepthTextureOverride = previousDepth;
                        composite(main, model);
                    }
                } finally {
                    RenderSystem.outputColorTextureOverride = previousColor;
                    RenderSystem.outputDepthTextureOverride = previousDepth;
                    if (clipped) {
                        RenderSystem.enableScissorForRenderTypeDraws(sx, sy, sw, sh);
                    } else {
                        RenderSystem.disableScissorForRenderTypeDraws();
                    }
                    view.popMatrix();
                }
            } else {
                MODELS.forEach(model -> model.batches.forEach(batch -> batch.mesh.close()));
            }
            MODELS.clear();
        }
    }

    private static void composite(RenderTarget main, Model model) {
        RenderState state = new RenderState();
        var client = Minecraft.getInstance();
        var fog = client.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState.fogData;
        try {
            HdrTarget.bind(main, true);
            glDisable(GL_SCISSOR_TEST);
            glEnable(GL_DEPTH_TEST);
            glDepthFunc(GL_LEQUAL);
            glDepthMask(false);
            glDisable(GL_CULL_FACE);
            glEnable(GL_BLEND);
            glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            glColorMask(true, true, true, false);
            shader.setSampler("ModelColor", HdrTarget.color(target));
            shader.setSampler("ModelDepth", HdrTarget.depth(target));
            shader.setSampler("ModelLightmap", ((GlTexture)client.gameRenderer.levelLightmap().texture()).glId());
            shader.safeGetUniform("ScreenSize").set((float)width, (float)height);
            shader.safeGetUniform("InverseProjection").set(new Matrix4f(PROJECTION).invert());
            shader.safeGetUniform("FogColor").set(fog.color.x, fog.color.y, fog.color.z, fog.color.w);
            shader.safeGetUniform("FogStart").set(Math.min(fog.environmentalStart, fog.renderDistanceStart));
            shader.safeGetUniform("FogEnd").set(Math.min(fog.environmentalEnd, fog.renderDistanceEnd));
            shader.safeGetUniform("FogShape").set(1);
            shader.apply();
            try {
                Rect rect = model.rect;
                int light = LightCoordsUtil.block(model.packedLight) + 16 * LightCoordsUtil.sky(model.packedLight);
                BufferBuilder quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                for (int i = 0; i < 4; i++) {
                    int corner = i ^ (i >> 1);
                    int x = rect.x + ((corner & 1) == 0 ? 0 : rect.width);
                    int y = rect.y + ((corner & 2) == 0 ? 0 : rect.height);
                    quad.addVertex(2f * x / width - 1, 2f * y / height - 1, 0).setUv(model.alpha, light).setColor(model.tint).setUv2(x, y);
                }
                EffectPipeline.draw(quad.buildOrThrow());
            } finally {
                shader.clear();
            }
        } finally {
            state.restore();
        }
    }

    private static void bounds(MeshData mesh, Vector3f min, Vector3f max) {
        VertexFormat format = mesh.drawState().format();
        long address = MemoryUtil.memAddress(mesh.vertexBuffer()) + format.getOffset(VertexFormatElement.POSITION);
        float minX = min.x;
        float minY = min.y;
        float minZ = min.z;
        float maxX = max.x;
        float maxY = max.y;
        float maxZ = max.z;
        for (int i = 0; i < mesh.drawState().vertexCount(); i++) {
            float x = MemoryUtil.memGetFloat(address);
            float y = MemoryUtil.memGetFloat(address + 4);
            float z = MemoryUtil.memGetFloat(address + 8);
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
            address += format.getVertexSize();
        }
        min.set(minX, minY, minZ);
        max.set(maxX, maxY, maxZ);
    }

    private static Rect rectangle(Vector3f min, Vector3f max) {
        float left = 1;
        float right = -1;
        float bottom = 1;
        float top = -1;
        Vector4f point = new Vector4f();
        boolean near = false;
        boolean behind = true;
        for (int i = 0; i < 8; i++) {
            CLIP.transform(point.set((i & 1) == 0 ? min.x : max.x, (i & 2) == 0 ? min.y : max.y, (i & 4) == 0 ? min.z : max.z, 1));
            near |= point.w <= 0.001f;
            behind &= point.w <= 0.001f;
            left = Math.min(left, point.x / point.w);
            right = Math.max(right, point.x / point.w);
            bottom = Math.min(bottom, point.y / point.w);
            top = Math.max(top, point.y / point.w);
        }
        int x0 = near ? 0 : Math.clamp((int) Math.floor((left * 0.5 + 0.5) * width) - 2, 0, width);
        int y0 = near ? 0 : Math.clamp((int) Math.floor((bottom * 0.5 + 0.5) * height) - 2, 0, height);
        int x1 = near ? width : Math.clamp((int) Math.ceil((right * 0.5 + 0.5) * width) + 2, 0, width);
        int y1 = near ? height : Math.clamp((int) Math.ceil((top * 0.5 + 0.5) * height) + 2, 0, height);
        return behind ? new Rect(0, 0, 0, 0) : new Rect(x0, y0, x1 - x0, y1 - y0);
    }

    public static void close() {
        MODELS.forEach(model -> model.batches.forEach(batch -> batch.mesh.close()));
        MODELS.clear();
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
        MATERIALS.values().forEach(material -> material.memory.close());
        MATERIALS.clear();
    }

    private record Rect(int x, int y, int width, int height) {
    }

    private record Batch(Material material, MeshData mesh) {
        // Iris may append world-only vertex attributes at capture but request the vanilla layout at draw time.
        MeshData forDraw() {
            var state = mesh.drawState();
            VertexFormat captured = state.format();
            VertexFormat wanted = material.type.format();
            if (captured.equals(wanted)) {
                return mesh;
            }
            int count = state.vertexCount();
            int fromStride = captured.getVertexSize();
            int toStride = wanted.getVertexSize();
            long to = material.memory.reserve(count * toStride);
            long from = MemoryUtil.memAddress(mesh.vertexBuffer());
            MemoryUtil.memSet(to, 0, (long)count * toStride);
            for (var element : wanted.getElements()) {
                if (!captured.contains(element)) {
                    continue;
                }
                long src = from + captured.getOffset(element);
                long dst = to + wanted.getOffset(element);
                int bytes = element.byteSize();
                for (int i = 0; i < count; i++) {
                    MemoryUtil.memCopy(src, dst, bytes);
                    src += fromStride;
                    dst += toStride;
                }
            }
            MeshData translated = new MeshData(material.memory.build(), new MeshData.DrawState(wanted, count, state.indexCount(), state.mode(), state.indexType()));
            mesh.close();
            return translated;
        }
    }

    private record Model(List<Batch> batches, Rect rect, float alpha, int tint, int packedLight, double distance) {
    }

    private static class Material {
        final RenderType type;
        final ByteBufferBuilder memory;
        BufferBuilder builder;

        Material(RenderType type) {
            this.type = type;
            memory = new ByteBufferBuilder(Math.max(16384, type.bufferSize()));
        }
    }

    private static class Capture implements MultiBufferSource {
        final List<Material> materials = new ArrayList<>();

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            Material material = MATERIALS.computeIfAbsent(type, Material::new);
            if (material.builder == null) {
                material.builder = new BufferBuilder(material.memory, type.mode(), type.format());
                materials.add(material);
            }
            return material.builder;
        }
    }
}
