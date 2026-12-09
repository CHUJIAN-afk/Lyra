package first.lyra.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

@OnlyIn(Dist.CLIENT)
public final class AfterimageManager {

    private static final List<Image> IMAGES = new ArrayList<>();
    private static final List<ManagedBufferBuilder> CAPTURE_BUFFERS = new ArrayList<>();
    private static final Matrix4f INVERSE_POSE = new Matrix4f();
    private static final Matrix3f INVERSE_NORMAL = new Matrix3f();
    private static RenderContext<?> context;
    private static Vec3 cameraPosition;
    private static double time;
    private static boolean recording;
    private static boolean capturing;

    private AfterimageManager() {
    }

    static RenderContext<?> setContext(RenderContext<?> value) {
        RenderContext<?> previous = context;
        context = value;
        return previous;
    }

    public static void renderModel(PoseStack poseStack, MultiBufferSource original, float alpha, int packedLight, Consumer<MultiBufferSource> draw) {
        RenderContext<?> current = context;
        AfterimageContext settings = current == null ? null : current.afterimage;
        if (settings != null && settings.lifetime > 0 && settings.alpha > 0 && settings.color.getAlphaFloat() > 0 && recording && !capturing && !IrisCompat.isShadowPass()) {
            int color = settings.color.argbInt();
            float opacity = settings.alpha * settings.color.getAlphaFloat();
            int lifetime = settings.lifetime;
            Vec3 position = current.visualNode.pos();
            WholeModelTransparency.render(poseStack, original, alpha, packedLight, source -> {
                capturing = true;
                try (Capture capture = new Capture(source)) {
                    draw.accept(capture);
                    List<Mesh> meshes = new ArrayList<>(capture.builders.size());
                    Matrix4f toWorld = new Matrix4f().translation((float) (cameraPosition.x - position.x),
                            (float) (cameraPosition.y - position.y), (float) (cameraPosition.z - position.z)).mul(INVERSE_POSE);
                    for (var entry : capture.builders.entrySet()) {
                        BufferBuilder.RenderedBuffer rendered = entry.getValue().endOrDiscardIfEmpty();
                        if (rendered != null) {
                            if (!rendered.isEmpty()) {
                                BufferBuilder.DrawState drawState = rendered.drawState();
                                ByteBuffer vb = rendered.vertexBuffer();
                                byte[] data = new byte[vb.remaining()];
                                vb.get(data);
                                transform(data, drawState.format(), drawState.vertexCount(), toWorld, INVERSE_NORMAL);
                                meshes.add(new Mesh(entry.getKey(), drawState.format(), drawState.mode(), drawState.vertexCount(), drawState.indexCount(), data));
                            }
                            rendered.release();
                        }
                    }
                    if (!meshes.isEmpty()) {
                        IMAGES.add(new Image(position, meshes, color, opacity, lifetime, time, packedLight));
                    }
                } finally {
                    capturing = false;
                }
            });
        } else {
            WholeModelTransparency.render(poseStack, original, alpha, packedLight, draw);
        }
    }

    public static void render(ClientLevel level, Camera camera, PoseStack poseStack, float partialTick) {
        if (!IrisCompat.isShadowPass()) {
            double frameTime = level.getGameTime() + (double) partialTick;
            recording = cameraPosition == null || frameTime != time;
            cameraPosition = camera.getPosition();
            time = frameTime;
            INVERSE_POSE.set(poseStack.last().pose()).invert();
            INVERSE_NORMAL.set(poseStack.last().normal()).invert();
            var images = IMAGES.iterator();
            while (images.hasNext()) {
                Image image = images.next();
                double age = time - image.born;
                if (age >= image.lifetime) {
                    images.remove();
                } else {
                    float progress = (float) (age / image.lifetime);
                    float alpha = image.alpha * (1f - progress);
                    float scale = 0.97f - 0.02f * progress;
                    poseStack.pushPose();
                    poseStack.translate(image.position.x - cameraPosition.x, image.position.y - cameraPosition.y, image.position.z - cameraPosition.z);
                    poseStack.scale(scale, scale, scale);
                    WholeModelTransparency.renderAfterimage(poseStack, image.meshes, alpha, image.color, image.packedLight);
                    poseStack.popPose();
                }
            }
        }
    }

    static void transform(byte[] data, VertexFormat format, int vertexCount, Matrix4f pose, Matrix3f normal) {
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.nativeOrder());
        int stride = format.getVertexSize();
        int positionOffset = WholeModelTransparency.elementOffset(format, DefaultVertexFormat.ELEMENT_POSITION);
        int normalOffset = WholeModelTransparency.elementOffset(format, DefaultVertexFormat.ELEMENT_NORMAL);
        Vector3f value = new Vector3f();
        for (int i = 0; i < vertexCount; i++) {
            int base = i * stride;
            int p = base + positionOffset;
            pose.transformPosition(buf.getFloat(p), buf.getFloat(p + 4), buf.getFloat(p + 8), value);
            buf.putFloat(p, value.x);
            buf.putFloat(p + 4, value.y);
            buf.putFloat(p + 8, value.z);
            if (normalOffset >= 0) {
                int n = base + normalOffset;
                normal.transform(buf.get(n) / 127f, buf.get(n + 1) / 127f, buf.get(n + 2) / 127f, value);
                buf.put(n, (byte) Mth.clamp(Math.round(value.x * 127), -127, 127));
                buf.put(n + 1, (byte) Mth.clamp(Math.round(value.y * 127), -127, 127));
                buf.put(n + 2, (byte) Mth.clamp(Math.round(value.z * 127), -127, 127));
            }
        }
    }

    public static void close() {
        IMAGES.clear();
        for (ManagedBufferBuilder buffer : CAPTURE_BUFFERS) {
            buffer.close();
        }
        CAPTURE_BUFFERS.clear();
        context = null;
        cameraPosition = null;
        recording = false;
        capturing = false;
    }

    record Mesh(RenderType type, VertexFormat format, VertexFormat.Mode mode, int vertexCount, int indexCount, byte[] vertices) {
    }

    private record Image(Vec3 position, List<Mesh> meshes, int color, float alpha, int lifetime, double born, int packedLight) {
    }

    static final class Capture implements MultiBufferSource, AutoCloseable {
        final MultiBufferSource original;
        final Map<RenderType, ManagedBufferBuilder> builders = new LinkedHashMap<>();
        final List<ManagedBufferBuilder> overflow = new ArrayList<>();

        Capture(MultiBufferSource original) {
            this.original = original;
        }

        @Override
        public @NotNull VertexConsumer getBuffer(@NotNull RenderType type) {
            ManagedBufferBuilder builder = builders.computeIfAbsent(type, key -> {
                int slot = builders.size();
                ManagedBufferBuilder buffer;
                if (slot < CAPTURE_BUFFERS.size()) {
                    buffer = CAPTURE_BUFFERS.get(slot);
                } else {
                    buffer = new ManagedBufferBuilder(Math.max(16384, key.bufferSize()));
                    // Rare models with more layers still render; don't retain their overflow between captures.
                    if (slot < 32) {
                        CAPTURE_BUFFERS.add(buffer);
                    } else {
                        overflow.add(buffer);
                    }
                }
                buffer.begin(key.mode(), key.format());
                return buffer;
            });
            return VertexMultiConsumer.create(original.getBuffer(type), builder);
        }

        @Override
        public void close() {
            for (ManagedBufferBuilder builder : builders.values()) {
                if (builder.building()) {
                    BufferBuilder.RenderedBuffer unfinished = builder.endOrDiscardIfEmpty();
                    if (unfinished != null) {
                        unfinished.release();
                    }
                }
                builder.discard();
                builder.unsetDefaultColor();
            }
            for (ManagedBufferBuilder builder : overflow) {
                builder.close();
            }
            overflow.clear();
        }
    }
}
