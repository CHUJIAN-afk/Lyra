package first.lyra.mixin.gecko;

import first.lyra.common.attachmentEntity.AttachmentEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;

@Mixin(AttachmentEntity.class)
public abstract class AttachmentEntityMixin implements GeoAnimatable {

    @Unique
    private AnimatableInstanceCache lyra$animationCache;

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        if (lyra$animationCache == null) {
            lyra$animationCache = GeckoLibUtil.createInstanceCache(this);
        }
        return lyra$animationCache;
    }

}
