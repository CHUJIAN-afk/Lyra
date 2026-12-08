package first.lyra.client.render.trail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import first.lyra.client.render.LyraRenderTypes;
import first.lyra.client.render.RenderContext;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * 丝带拖尾上下文：相邻平滑节点间连成四边形带，尖端上下偏移决定丝带宽度。
 * <p>
 * 适用于剑状、刀锋、扁平物体、有明显方向性的实体。
 * </p>
 *
 * @param <T> 实体类型
 */
@OnlyIn(Dist.CLIENT)
public class RibbonTrailContext<T extends AttachmentEntity> extends TrailContext<T> {

    /** 尖端方向的偏移距离 */
    public float upOffset = 0F;

    /** 反方向的偏移距离 */
    public float downOffset = 0F;

    /** 尖端透明度增强函数 */
    public RenderContext.AlphaBoostFunction<T> tipAlphaBoost = (entity, progress) -> (1 - progress) * 20;

    /** 尖端亮度增强函数 */
    public RenderContext.BrightnessBoostFunction<T> tipBrightnessBoost = (entity, progress) -> (1 - (progress * 0.5F));

    public RibbonTrailContext<T> upOffset(float upOffset) {
        this.upOffset = upOffset;
        return this;
    }

    public RibbonTrailContext<T> downOffset(float downOffset) {
        this.downOffset = downOffset;
        return this;
    }

    public RibbonTrailContext<T> tipAlphaBoost(RenderContext.AlphaBoostFunction<T> function) {
        this.tipAlphaBoost = function;
        return this;
    }

    public RibbonTrailContext<T> tipBrightnessBoost(RenderContext.BrightnessBoostFunction<T> function) {
        this.tipBrightnessBoost = function;
        return this;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, RenderContext<T> context) {
        List<InterpolatedNode> nodes = buildSmoothNodes(context.entity, context.visualNode, context.partialTick);
        int nodeCount = nodes.size();
        if (nodeCount > 1) {
            VertexConsumer buffer = bufferSource.getBuffer(LyraRenderTypes.getTrail());
            Matrix4f pose = poseStack.last().pose();
            Vec3 renderPos = context.visualNode.pos();
            Vector3f currTip = new Vector3f(), currBase = new Vector3f(), prevTip = new Vector3f(), prevBase = new Vector3f();
            for (int i = 0; i < nodeCount - 1; i++) {
                InterpolatedNode curr = nodes.get(i);
                InterpolatedNode prev = nodes.get(i + 1);
                float currProgress = (float) i / (nodeCount - 1);
                float prevProgress = (float) (i + 1) / (nodeCount - 1);

                currTip.set(0, 0, upOffset).rotate(curr.rot());
                currBase.set(0, 0, downOffset).rotate(curr.rot());
                prevTip.set(0, 0, upOffset).rotate(prev.rot());
                prevBase.set(0, 0, downOffset).rotate(prev.rot());

                int currColorRGB = colorFunction.getColor(context.entity, currProgress, context.partialTick);
                int prevColorRGB = colorFunction.getColor(context.entity, prevProgress, context.partialTick);
                float currBright = tipBrightnessBoost.getBoost(context.entity, currProgress);
                float prevBright = tipBrightnessBoost.getBoost(context.entity, prevProgress);
                float currAlphaBoost = tipAlphaBoost.getBoost(context.entity, currProgress);
                float prevAlphaBoost = tipAlphaBoost.getBoost(context.entity, prevProgress);
                int currTipColor = packColor(currColorRGB, Math.max(0F, 1F - currProgress) * 0.1F * currAlphaBoost, currBright);
                int currBaseColor = packColor(currColorRGB, Math.max(0F, 1F - currProgress * 2.5F) * 0.04F * currAlphaBoost, currBright);
                int prevTipColor = packColor(prevColorRGB, Math.max(0F, 1F - prevProgress) * 0.1F * prevAlphaBoost, prevBright);
                int prevBaseColor = packColor(prevColorRGB, Math.max(0F, 1F - prevProgress * 2.5F) * 0.04F * prevAlphaBoost, prevBright);

                float crx = (float) (curr.pos().x - renderPos.x), cry = (float) (curr.pos().y - renderPos.y), crz = (float) (curr.pos().z - renderPos.z);
                float prx = (float) (prev.pos().x - renderPos.x), pry = (float) (prev.pos().y - renderPos.y), prz = (float) (prev.pos().z - renderPos.z);

                buffer.vertex(pose, crx + currTip.x, cry + currTip.y, crz + currTip.z).color(currTipColor).uv(0F, 0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 0, 1).endVertex();
                buffer.vertex(pose, crx + currBase.x, cry + currBase.y, crz + currBase.z).color(currBaseColor).uv(1F, 0F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 0, 1).endVertex();
                buffer.vertex(pose, prx + prevBase.x, pry + prevBase.y, prz + prevBase.z).color(prevBaseColor).uv(1F, 1F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 0, 1).endVertex();
                buffer.vertex(pose, prx + prevTip.x, pry + prevTip.y, prz + prevTip.z).color(prevTipColor).uv(0F, 1F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT).normal(0, 0, 1).endVertex();
            }
        }
    }
}
