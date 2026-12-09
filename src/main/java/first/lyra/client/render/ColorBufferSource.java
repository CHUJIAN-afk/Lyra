package first.lyra.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.NotNull;

public class ColorBufferSource implements MultiBufferSource {

    private final MultiBufferSource inner;
    private int colorARGB = -1;
    private float alpha = 1.0f;

    public ColorBufferSource(MultiBufferSource inner) {
        this.inner = inner;
    }

    /** 拦截最终颜色（RGB 与 alpha 整体替换，-1 不启用）。 */
    public ColorBufferSource setColor(int argb) {
        this.colorARGB = argb;
        return this;
    }

    /** 调整最终透明度（乘数 [0,1]，1.0 不启用）。 */
    public ColorBufferSource setAlpha(float alpha) {
        this.alpha = alpha;
        return this;
    }

    @Override
    public @NotNull VertexConsumer getBuffer(@NotNull RenderType renderType) {
        VertexConsumer consumer = this.inner.getBuffer(renderType);
        if (this.colorARGB == -1 && this.alpha >= 1.0f) {
            return consumer;
        }
        return new ColorVertexConsumer(consumer, this.colorARGB, this.alpha);
    }

    /** 颜色 + 透明度拦截的 VertexConsumer 包装器。 */
    private record ColorVertexConsumer(VertexConsumer inner, int colorARGB, float alpha) implements VertexConsumer {

        @Override
        public @NotNull VertexConsumer addVertex(float x, float y, float z) {
            inner.addVertex(x, y, z);
            return this;
        }

        @Override
        public @NotNull VertexConsumer setColor(int r, int g, int b, int a) {
            if (this.colorARGB != -1) {
                r = ARGB.red(this.colorARGB);
                g = ARGB.green(this.colorARGB);
                b = ARGB.blue(this.colorARGB);
                a = ARGB.alpha(this.colorARGB);
            }
            if (this.alpha < 1.0f) {
                a = (int) (a * this.alpha);
            }
            inner.setColor(r, g, b, a);
            return this;
        }

        @Override
        public @NotNull VertexConsumer setUv(float u, float v) {
            inner.setUv(u, v);
            return this;
        }

        @Override
        public @NotNull VertexConsumer setUv1(int u, int v) {
            inner.setUv1(u, v);
            return this;
        }

        @Override
        public @NotNull VertexConsumer setUv2(int u, int v) {
            inner.setUv2(u, v);
            return this;
        }

        @Override
        public @NotNull VertexConsumer setNormal(float x, float y, float z) {
            inner.setNormal(x, y, z);
            return this;
        }

        @Override
        public @NotNull VertexConsumer setColor(int argb) {
            return setColor(ARGB.red(argb), ARGB.green(argb), ARGB.blue(argb), ARGB.alpha(argb));
        }

        @Override
        public @NotNull VertexConsumer setLineWidth(float width) {
            inner.setLineWidth(width);
            return this;
        }
    }
}
