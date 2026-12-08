package first.lyra.client.render.geo;

import first.lyra.client.render.RenderContext;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

import java.util.function.Function;

@OnlyIn(Dist.CLIENT)
public class AttachmentEntityGeoModel<T extends AttachmentEntity> extends GeoModel<GeoAnimatable> {

    private final Function<RenderContext<T>, ResourceLocation> basePathResolver;
    private ResourceLocation cachedPath;
    private ResourceLocation model;
    private ResourceLocation texture;
    private ResourceLocation animation;

    public AttachmentEntityGeoModel(Function<RenderContext<T>, ResourceLocation> basePathResolver) {
        this.basePathResolver = basePathResolver;
    }

    public void resolve(RenderContext<T> context) {
        ResourceLocation basePath = basePathResolver.apply(context);
        if (basePath != null && !basePath.equals(cachedPath)) {
            cachedPath = basePath;
            String path = basePath.getPath();
            model = new ResourceLocation(basePath.getNamespace(), "geo/" + path + ".geo.json");
            texture = new ResourceLocation(basePath.getNamespace(), "textures/" + path + ".png");
            animation = new ResourceLocation(basePath.getNamespace(), "animations/" + path + ".animation.json");
        }
    }

    @Override
    public RenderType getRenderType(GeoAnimatable animatable, ResourceLocation texture) {
        return RenderType.entityTranslucentCull(texture);
    }

    @Override
    public ResourceLocation getModelResource(GeoAnimatable animatable) {
        return model;
    }

    @Override
    public ResourceLocation getTextureResource(GeoAnimatable animatable) {
        return texture;
    }

    @Override
    public ResourceLocation getAnimationResource(GeoAnimatable animatable) {
        return animation;
    }
}
