package first.lyra.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.MultiBufferSource;
import org.joml.Matrix4f;

public final class TrailRenderBatch {
    private static final Matrix4f view = new Matrix4f();
    private static ByteBufferBuilder storage;
    private static BufferBuilder vertices;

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
                    if (sortedTarget == null) {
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
