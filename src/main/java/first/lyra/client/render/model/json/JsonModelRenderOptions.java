package first.lyra.client.render.model.json;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/**
 * Render options for a static model registered as a vanilla JSON model.
 * Animation, bones and entity state are intentionally unavailable here.
 */
public final class JsonModelRenderOptions {

    private final StandaloneModelKey<BlockStateModelPart> model;
    private int color = -1;
    private int packedLight = LightCoordsUtil.FULL_BRIGHT;

    public JsonModelRenderOptions(StandaloneModelKey<BlockStateModelPart> model) {
        this.model = model;
    }

    public JsonModelRenderOptions color(int argb) {
        this.color = argb;
        return this;
    }

    public JsonModelRenderOptions light(int packedLight) {
        this.packedLight = packedLight;
        return this;
    }

    public boolean render(PoseStack poseStack, MultiBufferSource bufferSource) {
        return JsonModelRenderer.render(model, poseStack, bufferSource, color, packedLight);
    }
}
