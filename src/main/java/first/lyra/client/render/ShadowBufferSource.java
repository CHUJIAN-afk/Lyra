package first.lyra.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.jetbrains.annotations.NotNull;

final class ShadowBufferSource implements MultiBufferSource {

    private static final VertexConsumer DISCARD = new VertexConsumer() {
        @Override
        public @NotNull VertexConsumer addVertex(float x, float y, float z) {
            return this;
        }

        @Override
        public @NotNull VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public @NotNull VertexConsumer setColor(int argb) {
            return this;
        }

        @Override
        public @NotNull VertexConsumer setLineWidth(float width) {
            return this;
        }

        @Override
        public @NotNull VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public @NotNull VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public @NotNull VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public @NotNull VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    };

    private final MultiBufferSource inner;

    ShadowBufferSource(MultiBufferSource inner, float alpha) {
        this.inner = new ColorBufferSource(inner).setAlpha(alpha);
    }

    @Override
    public @NotNull VertexConsumer getBuffer(@NotNull RenderType type) {
        int blockAttributes = DefaultVertexFormat.BLOCK.getElementsMask();
        if (type == LyraRenderTypes.getTrail() || (type.format().getElementsMask() & blockAttributes) != blockAttributes) {
            return DISCARD;
        }
        RenderType shadowType = type == Sheets.translucentItemSheet() ? RenderTypes.entityTranslucent(TextureAtlas.LOCATION_ITEMS) : type;
        return inner.getBuffer(shadowType);
    }
}
