package first.lyra.client.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexSorting;
import first.lyra.client.light.LyraLights;
import first.lyra.mixin.LightTextureAccessor;
import first.lyra.mixin.RenderTypeAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@OnlyIn(Dist.CLIENT)
public final class WholeModelTransparency {

    private static final List<Model> MODELS = new ArrayList<>();
    private static final Map<RenderType, Material> MATERIALS = new IdentityHashMap<>();
    private static final Capture CAPTURE = new Capture();
    private static final Matrix4f PROJECTION = new Matrix4f();
    private static final Matrix4f VIEW = new Matrix4f();
    private static final Matrix4f CLIP = new Matrix4f();
    private static ByteBuffer vertexStage;
    private static ByteBuffer indexStage;
    private static long[] quadOrder = new long[0];
    private static Capture active;
    private static ShaderInstance shader;
    private static Page atlas;
    private static int width;
    private static int height;

    private WholeModelTransparency() {
    }

    public static void setShader(ShaderInstance value) {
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
                draw.accept(CAPTURE);
                active = null;
                List<Batch> batches = new ArrayList<>(CAPTURE.materials.size());
                Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
                Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
                for (Material material : CAPTURE.materials) {
                    BufferBuilder.RenderedBuffer rendered = material.builder.endOrDiscardIfEmpty();
                    material.building = false;
                    if (rendered != null) {
                        if (!rendered.isEmpty()) {
                            BufferBuilder.DrawState drawState = rendered.drawState();
                            ByteBuffer vb = rendered.vertexBuffer();
                            byte[] bytes = new byte[vb.remaining()];
                            vb.get(bytes);
                            Batch batch = new Batch(material, drawState.format(), drawState.mode(), drawState.vertexCount(), drawState.indexCount(), bytes);
                            batches.add(batch);
                            bounds(batch, min, max);
                        }
                        rendered.release();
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
                byte[] copy = saved.vertices().clone();
                AfterimageManager.transform(copy, saved.format(), saved.vertexCount(), poseStack.last().pose(), poseStack.last().normal());
                Batch batch = new Batch(material, saved.format(), saved.mode(), saved.vertexCount(), saved.indexCount(), copy);
                batches.add(batch);
                bounds(batch, min, max);
            }
            enqueue(poseStack, batches, min, max, alpha, tint, packedLight);
        }
    }

    private static void prepareFrame() {
        if (MODELS.isEmpty()) {
            PROJECTION.set(RenderSystem.getProjectionMatrix());
            VIEW.set(RenderSystem.getModelViewMatrix());
            CLIP.set(PROJECTION).mul(VIEW);
            width = GlStateManager.Viewport.width();
            height = GlStateManager.Viewport.height();
        }
    }

    private static void enqueue(PoseStack poseStack, List<Batch> batches, Vector3f min, Vector3f max, float alpha, int tint, int packedLight) {
        if (!batches.isEmpty()) {
            Rect rect = rectangle(min, max);
            if (rect.width > 0 && rect.height > 0) {
                for (Batch batch : batches) {
                    batch.material.batches.add(batch);
                }
                var pose = poseStack.last().pose();
                double distance = (double) pose.m30() * pose.m30() + (double) pose.m31() * pose.m31() + (double) pose.m32() * pose.m32();
                MODELS.add(new Model(batches, rect, alpha, tint, packedLight, distance));
            }
        }
    }

    public static void prepareLighting() {
        if (!MODELS.isEmpty()) {
            shader.safeGetUniform("LyraEnabled").set(LyraLights.hasLights() ? 1 : 0);
            if (LyraLights.hasLights()) {
                LyraLights.bindLights(shader);
            }
        }
    }

    public static void finishFrame() {
        if (!MODELS.isEmpty()) {
            Minecraft minecraft = Minecraft.getInstance();
            var main = minecraft.getMainRenderTarget();
            if (width == main.width && height == main.height) {
                RenderState state = new RenderState();
                Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
                var sorting = RenderSystem.getVertexSorting();
                PoseStack view = RenderSystem.getModelViewStack();
                view.pushPose();
                view.last().pose().set(VIEW);
                RenderSystem.applyModelViewMatrix();
                RenderSystem.setProjectionMatrix(PROJECTION, sorting);
                prepareAtlas();
                for (Material material : MATERIALS.values()) {
                    if (!material.batches.isEmpty()) {
                        material.upload();
                    }
                }
                shader.setSampler("ModelColor", atlas.target.getColorTextureId());
                shader.setSampler("ModelDepth", atlas.target.getDepthTextureId());
                shader.safeGetUniform("ScreenSize").set((float) width, (float) height);
                shader.safeGetUniform("InverseProjection").set(new Matrix4f(PROJECTION).invert());
                shader.safeGetUniform("FogColor").set(RenderSystem.getShaderFogColor());
                shader.safeGetUniform("FogStart").set(RenderSystem.getShaderFogStart());
                shader.safeGetUniform("FogEnd").set(RenderSystem.getShaderFogEnd());
                shader.safeGetUniform("FogShape").set(RenderSystem.getShaderFogShape().getIndex());
                atlas.clear();
                MODELS.sort(Comparator.comparingDouble(Model::distance).reversed());
                BufferBuilder quads = Tesselator.getInstance().getBuilder();
                quads.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                for (Model model : MODELS) {
                    if (!atlas.fits(model.rect)) {
                        atlas.draw();
                        composite(quads);
                        atlas.clear();
                        quads.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                    }
                    quad(quads, model, atlas.pack(model));
                }
                atlas.draw();
                composite(quads);
                RenderSystem.setProjectionMatrix(projection, sorting);
                view.popPose();
                RenderSystem.applyModelViewMatrix();
                state.restore();
            }
            MODELS.clear();
            for (Material material : MATERIALS.values()) {
                material.batches.clear();
            }
        }
    }

    private static void prepareAtlas() {
        int minWidth = Math.max(1024, width);
        int minHeight = Math.max(1024, height);
        int atlasWidth = Math.max(minWidth, atlas == null ? 0 : atlas.target.width);
        int atlasHeight = Math.max(minHeight, atlas == null ? 0 : atlas.target.height);
        int limit = Math.min(4096, RenderSystem.maxSupportedTextureSize());
        long budget = Math.max(8L * 1024 * 1024, (long) minWidth * minHeight);
        if ((long) atlasWidth * atlasHeight > budget) {
            atlasWidth = minWidth;
            atlasHeight = minHeight;
        }
        long area = 0;
        for (Model model : MODELS) {
            area += (long) model.rect.width * model.rect.height;
        }
        area = Math.min(budget, area + area / 4);
        while ((long) atlasWidth * atlasHeight < area) {
            int nextWidth = (int) Math.min(Math.min((long) atlasWidth * 2, limit), budget / atlasHeight);
            int nextHeight = (int) Math.min(Math.min((long) atlasHeight * 2, limit), budget / atlasWidth);
            if (nextWidth > atlasWidth && (atlasWidth <= atlasHeight || nextHeight <= atlasHeight)) {
                atlasWidth = nextWidth;
            } else if (nextHeight > atlasHeight) {
                atlasHeight = nextHeight;
            } else {
                break;
            }
        }
        if (atlas == null || atlas.target.width != atlasWidth || atlas.target.height != atlasHeight) {
            if (atlas != null) {
                atlas.target.destroyBuffers();
            }
            atlas = new Page(atlasWidth, atlasHeight);
        }
    }

    private static void composite(BufferBuilder quads) {
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        RenderSystem.disableScissor();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        RenderSystem.colorMask(true, true, true, false);
        RenderSystem.setShader(() -> shader);
        BufferUploader.drawWithShader(quads.end());
    }

    private static void quad(BufferBuilder quads, Model model, Slot slot) {
        Rect rect = model.rect;
        float ambient = ambient(model.packedLight);
        for (int i = 0; i < 4; i++) {
            int corner = i ^ (i >> 1);
            int x = (corner & 1) == 0 ? 0 : rect.width;
            int y = (corner & 2) == 0 ? 0 : rect.height;
            quads.vertex(2f * (rect.x + x) / width - 1, 2f * (rect.y + y) / height - 1, 0)
                    .uv(model.alpha, ambient)
                    .color(model.tint)
                    .uv2(slot.x + x, slot.y + y)
                    .endVertex();
        }
    }

    private static float ambient(int packedLight) {
        var texture = Minecraft.getInstance().gameRenderer.lightTexture();
        var pixels = ((LightTextureAccessor) texture).getLightPixels();
        int color = pixels.getPixelRGBA((packedLight & 0xFFFF) / 16, (packedLight >>> 16) / 16);
        return Math.max(0.01f, (0.2126f * (color & 255) + 0.7152f * (color >> 8 & 255) + 0.0722f * (color >> 16 & 255)) / 255f);
    }

    static int elementOffset(VertexFormat format, VertexFormatElement element) {
        var elements = format.getElements();
        for (int i = 0; i < elements.size(); i++) {
            if (elements.get(i).equals(element)) {
                return format.getOffset(i);
            }
        }
        return -1;
    }

    private static void bounds(Batch batch, Vector3f min, Vector3f max) {
        VertexFormat format = batch.format;
        int stride = format.getVertexSize();
        int offset = elementOffset(format, DefaultVertexFormat.ELEMENT_POSITION);
        ByteBuffer buf = ByteBuffer.wrap(batch.vertexBytes).order(java.nio.ByteOrder.nativeOrder());
        float minX = min.x;
        float minY = min.y;
        float minZ = min.z;
        float maxX = max.x;
        float maxY = max.y;
        float maxZ = max.z;
        for (int i = 0; i < batch.vertexCount; i++) {
            int p = i * stride + offset;
            float x = buf.getFloat(p);
            float y = buf.getFloat(p + 4);
            float z = buf.getFloat(p + 8);
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
        }
        min.set(minX, minY, minZ);
        max.set(maxX, maxY, maxZ);
    }

    private static void writeIndices(Batch batch, boolean sorted, VertexSorting sorting, long address, int vertexOffset) {
        if (batch.mode == VertexFormat.Mode.QUADS || batch.mode == VertexFormat.Mode.LINES) {
            int count = batch.vertexCount / 4;
            sorted &= batch.mode == VertexFormat.Mode.QUADS;
            if (sorted) {
                sortQuads(batch, sorting, count);
            }
            for (int i = 0; i < count; i++) {
                int vertex = vertexOffset + (sorted ? (int) quadOrder[i] : i) * 4;
                MemoryUtil.memPutInt(address, vertex);
                MemoryUtil.memPutInt(address + 4, vertex + 1);
                MemoryUtil.memPutInt(address + 8, vertex + 2);
                MemoryUtil.memPutInt(address + 12, vertex + (batch.mode == VertexFormat.Mode.QUADS ? 2 : 3));
                MemoryUtil.memPutInt(address + 16, vertex + (batch.mode == VertexFormat.Mode.QUADS ? 3 : 2));
                MemoryUtil.memPutInt(address + 20, vertex + (batch.mode == VertexFormat.Mode.QUADS ? 0 : 1));
                address += 24;
            }
        } else {
            for (int i = 0; i < batch.indexCount; i++) {
                MemoryUtil.memPutInt(address, vertexOffset + i);
                address += Integer.BYTES;
            }
        }
    }

    private static void sortQuads(Batch batch, VertexSorting sorting, int count) {
        if (quadOrder.length < count) {
            quadOrder = new long[Math.max(count, quadOrder.length * 2)];
        }
        int stride = batch.format.getVertexSize();
        int offset = elementOffset(batch.format, DefaultVertexFormat.ELEMENT_POSITION);
        ByteBuffer buf = ByteBuffer.wrap(batch.vertexBytes).order(java.nio.ByteOrder.nativeOrder());
        boolean distanceSort = sorting == VertexSorting.DISTANCE_TO_ORIGIN || sorting == VertexSorting.ORTHOGRAPHIC_Z;
        Vector3f[] centers = distanceSort ? null : new Vector3f[count];
        Vector3f center = new Vector3f();
        for (int i = 0; i < count; i++) {
            int p = i * stride * 4 + offset;
            int opposite = p + stride * 2;
            float x = (buf.getFloat(p) + buf.getFloat(opposite)) / 2f;
            float y = (buf.getFloat(p + 4) + buf.getFloat(opposite + 4)) / 2f;
            float z = (buf.getFloat(p + 8) + buf.getFloat(opposite + 8)) / 2f;
            if (distanceSort) {
                float distance = sorting == VertexSorting.ORTHOGRAPHIC_Z ? -z : center.set(x, y, z).distanceSquared(0, 0, 0);
                int bits = Float.floatToIntBits(distance);
                int key = ~(bits ^ ((bits >> 31) & Integer.MAX_VALUE));
                quadOrder[i] = ((long) key << 32) | (i & 0xFFFFFFFFL);
            } else {
                centers[i] = new Vector3f(x, y, z);
            }
        }
        if (distanceSort) {
            Arrays.sort(quadOrder, 0, count);
        } else {
            int[] order = sorting.sort(centers);
            for (int i = 0; i < count; i++) {
                quadOrder[i] = order[i];
            }
        }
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
        int x0 = near ? 0 : Mth.clamp((int) Math.floor((left * 0.5 + 0.5) * width) - 2, 0, width);
        int y0 = near ? 0 : Mth.clamp((int) Math.floor((bottom * 0.5 + 0.5) * height) - 2, 0, height);
        int x1 = near ? width : Mth.clamp((int) Math.ceil((right * 0.5 + 0.5) * width) + 2, 0, width);
        int y1 = near ? height : Mth.clamp((int) Math.ceil((top * 0.5 + 0.5) * height) + 2, 0, height);
        return behind ? new Rect(0, 0, 0, 0) : new Rect(x0, y0, x1 - x0, y1 - y0);
    }

    private static ByteBuffer ensureStage(ByteBuffer buffer, int needed) {
        if (buffer == null || buffer.capacity() < needed) {
            if (buffer != null) {
                MemoryUtil.memFree(buffer);
            }
            return MemoryUtil.memAlloc(Math.max(needed, 65536));
        }
        buffer.clear();
        return buffer;
    }

    public static void close() {
        MODELS.clear();
        if (atlas != null) {
            atlas.target.destroyBuffers();
            atlas = null;
        }
        for (Material material : MATERIALS.values()) {
            material.close();
        }
        MATERIALS.clear();
        if (vertexStage != null) {
            MemoryUtil.memFree(vertexStage);
            vertexStage = null;
        }
        if (indexStage != null) {
            MemoryUtil.memFree(indexStage);
            indexStage = null;
        }
        quadOrder = new long[0];
    }

    private record Rect(int x, int y, int width, int height) {
    }

    private record Slot(int x, int y) {
    }

    private static class Batch {
        final Material material;
        final VertexFormat format;
        final VertexFormat.Mode mode;
        final int vertexCount;
        final int indexCount;
        final byte[] vertexBytes;
        final VertexSorting sorting = RenderSystem.getVertexSorting();
        int indexOffset;
        int layer;
        Rect rect;
        Slot slot;

        Batch(Material material, VertexFormat format, VertexFormat.Mode mode, int vertexCount, int indexCount, byte[] vertexBytes) {
            this.material = material;
            this.format = format;
            this.mode = mode;
            this.vertexCount = vertexCount;
            this.indexCount = indexCount;
            this.vertexBytes = vertexBytes;
        }
    }

    private record Model(List<Batch> batches, Rect rect, float alpha, int tint, int packedLight, double distance) {
    }

    private record Blend(boolean additive, int source) {
        static Blend current() {
            boolean additive = GL11.glIsEnabled(GL11.GL_BLEND) && GL11.glGetInteger(GL14.GL_BLEND_DST_RGB) == GL11.GL_ONE;
            return new Blend(additive, additive ? GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB) : GL11.GL_SRC_ALPHA);
        }
    }

    private static class Material {
        final RenderType type;
        final ManagedBufferBuilder builder;
        final List<Batch> batches = new ArrayList<>();
        final int order = MATERIALS.size();
        boolean building;
        int vao;
        int vbo;
        int ibo;
        ShaderInstance shader;
        Blend blend;

        Material(RenderType type) {
            this.type = type;
            this.builder = new ManagedBufferBuilder(Math.max(16384, type.bufferSize()));
        }

        void upload() {
            VertexFormat format = batches.get(0).format;
            int totalVertexBytes = 0;
            int indexCount = 0;
            for (Batch batch : batches) {
                totalVertexBytes += batch.vertexBytes.length;
                indexCount += batch.indexCount;
            }
            vertexStage = ensureStage(vertexStage, totalVertexBytes);
            indexStage = ensureStage(indexStage, indexCount * Integer.BYTES);
            long indexBase = MemoryUtil.memAddress(indexStage);
            int vertexOffset = 0;
            int indexOffset = 0;
            boolean sortOnUpload = ((RenderTypeAccessor) type).lyra$sortOnUpload();
            for (Batch batch : batches) {
                vertexStage.put(batch.vertexBytes);
                batch.indexOffset = indexOffset;
                writeIndices(batch, sortOnUpload, batch.sorting, indexBase + (long) indexOffset * Integer.BYTES, vertexOffset);
                vertexOffset += batch.vertexCount;
                indexOffset += batch.indexCount;
            }
            vertexStage.flip();
            indexStage.limit(indexCount * Integer.BYTES);
            if (vao == 0) {
                vao = GL30.glGenVertexArrays();
                vbo = GL15.glGenBuffers();
                ibo = GL15.glGenBuffers();
            }
            BufferUploader.invalidate();
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertexStage, GL15.GL_DYNAMIC_DRAW);
            format.setupBufferState();
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, ibo);
            GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indexStage, GL15.GL_DYNAMIC_DRAW);
            GL30.glBindVertexArray(0);
        }

        void begin() {
            RenderSystem.enableCull();
            type.setupRenderState();
            atlas.target.bindWrite(false);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            if (blend == null) {
                blend = Blend.current();
            }
            BufferUploader.invalidate();
            GL30.glBindVertexArray(vao);
            shader = RenderSystem.getShader();
            EffectPipeline.applyDefaultUniforms(shader, type.mode(), VIEW, PROJECTION, Minecraft.getInstance().getWindow());
            shader.apply();
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(blend.source, blend.additive ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA,
                    blend.additive ? GL11.GL_ZERO : GL11.GL_ONE, blend.additive ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
        }

        void end() {
            shader.clear();
            BufferUploader.invalidate();
            GL30.glBindVertexArray(0);
            type.clearRenderState();
        }

        void close() {
            if (vao != 0) {
                GL30.glDeleteVertexArrays(vao);
                GL15.glDeleteBuffers(vbo);
                GL15.glDeleteBuffers(ibo);
                vao = 0;
                vbo = 0;
                ibo = 0;
            }
            builder.close();
        }
    }

    private static class Page {
        final TextureTarget target;
        final List<Batch> draws = new ArrayList<>();
        final Comparator<Batch> drawOrder = Comparator.comparingInt((Batch batch) -> batch.layer).thenComparingInt(batch -> batch.material.order);
        int x;
        int y;
        int rowHeight;

        Page(int width, int height) {
            target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
        }

        boolean fits(Rect rect) {
            return rect.width <= target.width && (x + rect.width <= target.width ? y + Math.max(rowHeight, rect.height) : y + rowHeight + rect.height) <= target.height;
        }

        Slot pack(Model model) {
            Rect rect = model.rect;
            if (x + rect.width > target.width) {
                y += rowHeight;
                x = 0;
                rowHeight = 0;
            }
            Slot slot = new Slot(x, y);
            x += rect.width;
            rowHeight = Math.max(rowHeight, rect.height);
            for (int layer = 0; layer < model.batches.size(); layer++) {
                Batch batch = model.batches.get(layer);
                batch.layer = layer;
                batch.rect = rect;
                batch.slot = slot;
                draws.add(batch);
            }
            return slot;
        }

        void draw() {
            draws.sort(drawOrder);
            Material current = null;
            for (Batch batch : draws) {
                if (current != batch.material) {
                    if (current != null) {
                        current.end();
                    }
                    current = batch.material;
                    current.begin();
                }
                Rect rect = batch.rect;
                Slot slot = batch.slot;
                RenderSystem.viewport(slot.x - rect.x, slot.y - rect.y, width, height);
                RenderSystem.enableScissor(slot.x, slot.y, rect.width, rect.height);
                GlStateManager._drawElements(current.type.mode().asGLMode, batch.indexCount,
                        GL11.GL_UNSIGNED_INT, (long) batch.indexOffset * Integer.BYTES);
            }
            if (current != null) {
                current.end();
            }
            draws.clear();
        }

        void clear() {
            x = 0;
            y = 0;
            rowHeight = 0;
            RenderSystem.disableScissor();
            RenderSystem.depthMask(true);
            RenderSystem.colorMask(true, true, true, true);
            target.bindWrite(true);
            RenderSystem.clearColor(0, 0, 0, 0);
            RenderSystem.clearDepth(1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }
    }

    private static class Capture implements MultiBufferSource {
        final List<Material> materials = new ArrayList<>();

        @Override
        public @NotNull VertexConsumer getBuffer(@NotNull RenderType type) {
            Material material = MATERIALS.computeIfAbsent(type, Material::new);
            if (!material.building) {
                material.builder.begin(type.mode(), type.format());
                material.building = true;
                materials.add(material);
            }
            return material.builder;
        }
    }
}
