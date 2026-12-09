package first.lyra.client.render.geo;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import first.lyra.client.render.RenderContext;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import net.minecraft.resources.Identifier;

import java.util.function.Function;

public class AttachmentEntityGeoModel<T extends AttachmentEntity> extends GeoModel<GeoAnimatable> {

    private final Function<RenderContext<T>, Identifier> resolver;
    private Identifier path;
    private Identifier texture;

    public AttachmentEntityGeoModel(Function<RenderContext<T>, Identifier> resolver) {
        this.resolver = resolver;
    }

    public void resolve(RenderContext<T> context) {
        Identifier resolved = resolver.apply(context);
        if (!java.util.Objects.equals(path, resolved)) {
            path = resolved;
            texture = resolved == null ? null : resolved.withPath(value -> "textures/" + value + ".png");
        }
    }

    @Override
    public Identifier getModelResource(GeoRenderState state) {
        return path;
    }

    @Override
    public Identifier getTextureResource(GeoRenderState state) {
        return texture;
    }

    @Override
    public Identifier getAnimationResource(GeoAnimatable animatable) {
        return path;
    }
}
