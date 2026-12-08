package first.lyra.client.render.geo;

import com.mojang.blaze3d.vertex.PoseStack;
import first.lyra.client.render.AbstractAttachmentEntityRenderer;
import first.lyra.client.render.RenderContext;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

import java.util.List;
import java.util.function.Function;

@OnlyIn(Dist.CLIENT)
@SuppressWarnings("UnstableApiUsage")
public abstract class AbstractAttachmentEntityGeoRenderer<T extends AttachmentEntity> extends AbstractAttachmentEntityRenderer<T> implements GeoRenderer<GeoAnimatable> {

    protected final AttachmentEntityGeoModel<T> model;
    protected final AttachmentEntityGeoRenderer<T> renderer;

    protected AbstractAttachmentEntityGeoRenderer(ResourceLocation location) {
        this(renderContext -> location);
    }

    protected AbstractAttachmentEntityGeoRenderer(Function<RenderContext<T>, ResourceLocation> resolver) {
        this.model = new AttachmentEntityGeoModel<>(resolver);
        this.renderer = new AttachmentEntityGeoRenderer<>(this, this.model);
    }

    @Override
    protected void renderModel(PoseStack poseStack, MultiBufferSource bufferSource) {
        T entity = context.entity;
        float partialTick = context.partialTick;
        model.resolve(context);
        ResourceLocation textureLocation = getTextureLocation(entity);
        if (textureLocation != null) {
            RenderType renderType = getRenderType((GeoAnimatable) entity, textureLocation, bufferSource, partialTick);
            renderer.render(poseStack, (GeoAnimatable) entity, bufferSource, renderType, renderType != null ? bufferSource.getBuffer(renderType) : null, context.packedLight);
        }
    }

    public ResourceLocation getTextureLocation(T entity) {
        return model.getTextureResource((GeoAnimatable) entity);
    }

    @Override
    public Color getRenderColor(GeoAnimatable animatable, float partialTick, int packedLight) {
        return new Color(context.color.getColor());
    }

    @Override
    public RenderType getRenderType(GeoAnimatable animatable, ResourceLocation texture, MultiBufferSource bufferSource, float partialTick) {
        return RenderType.entityTranslucentCull(texture);
    }

    @Override
    public GeoModel<GeoAnimatable> getGeoModel() {
        return renderer.getGeoModel();
    }

    @Override
    public GeoAnimatable getAnimatable() {
        return renderer.getAnimatable();
    }

    @Override
    public List<GeoRenderLayer<GeoAnimatable>> getRenderLayers() {
        return renderer.getRenderLayers();
    }

    @Override
    public void fireCompileRenderLayersEvent() {
        renderer.fireCompileRenderLayersEvent();
    }

    @Override
    public boolean firePreRenderEvent(PoseStack poseStack, BakedGeoModel bakedGeoModel, MultiBufferSource multiBufferSource, float partialTick, int packedLight) {
        return renderer.firePreRenderEvent(poseStack, bakedGeoModel, multiBufferSource, partialTick, packedLight);
    }

    @Override
    public void firePostRenderEvent(PoseStack poseStack, BakedGeoModel bakedGeoModel, MultiBufferSource multiBufferSource, float partialTick, int packedLight) {
        renderer.firePostRenderEvent(poseStack, bakedGeoModel, multiBufferSource, partialTick, packedLight);
    }

    @Override
    public void updateAnimatedTextureFrame(GeoAnimatable animatable) {
        renderer.updateAnimatedTextureFrame(animatable);
    }
}
