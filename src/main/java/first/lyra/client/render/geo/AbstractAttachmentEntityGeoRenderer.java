package first.lyra.client.render.geo;

import com.geckolib.animatable.GeoAnimatable;
import com.mojang.blaze3d.vertex.PoseStack;
import first.lyra.client.render.AbstractAttachmentEntityRenderer;
import first.lyra.client.render.RenderContext;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

import java.util.function.Function;

public abstract class AbstractAttachmentEntityGeoRenderer<T extends AttachmentEntity> extends AbstractAttachmentEntityRenderer<T> {

    protected final AttachmentEntityGeoModel<T> model;
    protected final AttachmentEntityGeoRenderer<T> renderer;

    protected AbstractAttachmentEntityGeoRenderer(Identifier location) {
        this(renderContext -> location);
    }

    protected AbstractAttachmentEntityGeoRenderer(Function<RenderContext<T>, Identifier> resolver) {
        model = new AttachmentEntityGeoModel<>(resolver);
        renderer = new AttachmentEntityGeoRenderer<>(this, model);
    }

    @Override
    protected void renderModel(PoseStack poseStack, MultiBufferSource bufferSource) {
        model.resolve(context);
        if (getTextureLocation(context.entity) != null) {
            renderer.render(context, poseStack, bufferSource);
        }
    }

    public Identifier getTextureLocation(T entity) {
        return model.getTextureResource(null);
    }

    public int getRenderColor(GeoAnimatable animatable, float partialTick, int packedLight) {
        return context.color.getColor();
    }

    public RenderType getRenderType(GeoAnimatable animatable, Identifier texture, MultiBufferSource source, float partialTick) {
        return RenderTypes.entityTranslucentCullItemTarget(texture);
    }

    public AttachmentEntityGeoModel<T> getGeoModel() {
        return model;
    }
}
