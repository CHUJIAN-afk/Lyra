package first.lyra.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import first.lyra.client.config.ClientConfig;
import first.lyra.common.attachmentEntity.*;
import first.lyra.register.LyraAttachmentRegister;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AttachmentEntityRenderDispatcher {

    private static final Map<AttachmentEntityType<?>, IAttachmentEntityRenderer<?>> renderers = new HashMap<>();

    public static void render(ClientLevel level, Camera camera, PoseStack poseStack, MultiBufferSource bufferSource, float partialTick) {
        render(level, camera.position(), poseStack, bufferSource, partialTick, true);
    }

    public static void renderShadows(ClientLevel level, PoseStack poseStack, MultiBufferSource bufferSource, float partialTick, double cameraX, double cameraY, double cameraZ) {
        render(level, new Vec3(cameraX, cameraY, cameraZ), poseStack, new ShadowBufferSource(bufferSource, 1f), partialTick, false);
    }

    private static void render(ClientLevel level, Vec3 cameraPos, PoseStack poseStack, MultiBufferSource bufferSource,
                               float partialTick, boolean debug) {
        List<AbstractClientPlayer> players = level.players();
        for (AbstractClientPlayer player : players) {
            List<AttachmentEntity> entities = player.getData(LyraAttachmentRegister.EntityData).getRenderCache();
            int playerLight = getLightCoords(level, player.getLightProbePosition(partialTick));
            boolean showHitboxes = debug && Minecraft.getInstance().debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES);
            VertexConsumer debugConsumer = showHitboxes ? bufferSource.getBuffer(RenderTypes.lines()) : null;
            for (AttachmentEntity entity : entities) {
                poseStack.pushPose();
                PathNode renderNode = entity.getRenderNode(partialTick);
                Vec3 pos = renderNode.pos();
                poseStack.translate(pos.x() - cameraPos.x(), pos.y() - cameraPos.y(), pos.z() - cameraPos.z());
                // 渲染实体模型
                IAttachmentEntityRenderer<AttachmentEntity> renderer = getRenderer(entity);
                if (renderer != null) {
                    int lightCoords = LightCoordsUtil.max(playerLight, getLightCoords(level, pos));
                    renderer.render(entity, poseStack, bufferSource, partialTick, lightCoords, renderNode);
                }
                if (debug && ClientConfig.DebugMode.isTrue()) {
                    debugRender(poseStack, entity, showHitboxes, renderNode, debugConsumer);
                }
                poseStack.popPose();
            }
        }
    }

    private static int getLightCoords(Level level, Vec3 pos) {
        BlockPos blockPos = BlockPos.containing(pos);
        int sky = level.getBrightness(LightLayer.SKY, blockPos);
        int block = Math.max(level.getBrightness(LightLayer.BLOCK, blockPos), level.getBlockState(blockPos).getLightEmission(level, blockPos));
        return LightCoordsUtil.pack(block, sky);
    }

    private static void debugRender(PoseStack poseStack, AttachmentEntity entity, boolean showHitboxes, PathNode renderNode, VertexConsumer debugConsumer) {
        if (showHitboxes) {
            ShapeRenderer.renderShape(poseStack, debugConsumer, Shapes.box(-0.001, -0.001, -0.001, 0.001, 0.001, 0.001), 0, 0, 0, 0xFFFFFF00, 1);
            poseStack.pushPose();
            poseStack.mulPose(Axis.YN.rotationDegrees(renderNode.yaw()));
            poseStack.mulPose(Axis.XP.rotationDegrees(renderNode.pitch()));
            poseStack.mulPose(Axis.ZP.rotationDegrees(renderNode.roll()));
            ShapeRenderer.renderShape(poseStack, debugConsumer, Shapes.box(-0.0001, -0.0001, 0, 0.0001, 0.0001, 2), 0, 0, 0, 0xFF0000FF, 1);
            ShapeRenderer.renderShape(poseStack, debugConsumer, Shapes.box(-0.0001, 0, -0.0001, 0.0001, 0.5, 0.0001), 0, 0, 0, 0xFF0000FF, 1);
            if (entity instanceof IEntityCollision<?> iCollideAttack) {
                if (iCollideAttack.renderHitbox()) {
                    ShapeRenderer.renderShape(poseStack, debugConsumer, Shapes.create(iCollideAttack.getHitbox()), 0, 0, 0, 0xFFFF0000, 1);
                }
            }
            poseStack.popPose();
            if (entity instanceof IBlockCollision<?> iBlockCollision) {
                ShapeRenderer.renderShape(poseStack, debugConsumer, Shapes.create(iBlockCollision.getBlockCollisionBox()), 0, 0, 0, 0xFF00FF00, 1);
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static <T extends AttachmentEntity> IAttachmentEntityRenderer<T> getRenderer(T entity) {
        AttachmentEntityType<T> type = (AttachmentEntityType<T>) entity.getType();
        return (IAttachmentEntityRenderer<T>) renderers.get(type);
    }

    public static <T extends AttachmentEntity> void register(AttachmentEntityType<T> type, IAttachmentEntityRenderer<T> renderer) {
        if (!renderers.containsKey(type)) {
            renderers.put(type, renderer);
        }
    }
}
