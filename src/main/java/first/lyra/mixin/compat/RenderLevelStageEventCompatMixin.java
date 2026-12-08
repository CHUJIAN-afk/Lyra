package first.lyra.mixin.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import first.lyra.compat.extension.ILyraRenderLevelStageEventExtension;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@OnlyIn(Dist.CLIENT)
@Mixin(value = RenderLevelStageEvent.class, remap = false)
public class RenderLevelStageEventCompatMixin implements ILyraRenderLevelStageEventExtension {

    @Unique
    private static final Matrix4f LYRA_CAMERA_VIEW = new Matrix4f();

    @Shadow
    @Final
    private RenderLevelStageEvent.Stage stage;

    @Shadow
    @Final
    private PoseStack poseStack;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void lyra$captureCameraView(CallbackInfo ci) {
        if (stage != RenderLevelStageEvent.Stage.AFTER_LEVEL && poseStack != null) {
            LYRA_CAMERA_VIEW.set(poseStack.last().pose());
        }
    }

    @Override
    public Matrix4f getModelViewMatrix() {
        return stage == RenderLevelStageEvent.Stage.AFTER_LEVEL ? LYRA_CAMERA_VIEW : poseStack.last().pose();
    }
}
