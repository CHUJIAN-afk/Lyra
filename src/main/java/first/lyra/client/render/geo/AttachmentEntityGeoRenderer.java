package first.lyra.client.render.geo;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.constant.DataTickets;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoObjectRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import first.lyra.client.render.RenderContext;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;

public class AttachmentEntityGeoRenderer<T extends AttachmentEntity> extends GeoObjectRenderer<GeoAnimatable, RenderContext<T>, GeoRenderState> {

    private final AbstractAttachmentEntityGeoRenderer<T> parent;
    private final SubmitNodeStorage nodes = new SubmitNodeStorage();
    private final ForwardBuffers buffers = new ForwardBuffers();
    private FeatureRenderDispatcher features;
    private RenderContext<T> context;

    public AttachmentEntityGeoRenderer(AbstractAttachmentEntityGeoRenderer<T> parent, GeoModel<GeoAnimatable> model) {
        super(model);
        this.parent = parent;
    }

    public void render(RenderContext<T> context, PoseStack pose, MultiBufferSource bufferSource) {
        Minecraft client = Minecraft.getInstance();
        if (features == null) {
            features = new FeatureRenderDispatcher(nodes, client.getModelManager(), buffers, client.getAtlasManager(),
                    client.renderBuffers().outlineBufferSource(), client.renderBuffers().crumblingBufferSource(),
                    client.font, client.gameRenderer.getGameRenderState());
        }
        this.context = context;
        buffers.source = bufferSource;
        try {
            performRenderPass((GeoAnimatable)context.entity, context, pose, nodes, client.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState,
                    context.packedLight, context.partialTick);
            features.renderAllFeatures();
        } finally {
            nodes.endFrame();
            buffers.source = null;
            this.context = null;
        }
    }

    @Override
    public int getRenderColor(GeoAnimatable animatable, RenderContext<T> context, float partialTick) {
        return parent.getRenderColor(animatable, partialTick, context.packedLight);
    }

    @Override
    public void addRenderData(GeoAnimatable animatable, RenderContext<T> context, GeoRenderState state, float partialTick) {
        state.addGeckolibData(DataTickets.TICK, (double)context.entity.getTickCount() + partialTick);
    }

    @Override
    public RenderType getRenderType(GeoRenderState state, Identifier texture) {
        return parent.getRenderType((GeoAnimatable)context.entity, texture, buffers.source, context.partialTick);
    }

    @Override
    public Identifier getTextureLocation(GeoRenderState state) {
        return parent.getTextureLocation(context.entity);
    }

    @Override
    public void adjustRenderPose(RenderPassInfo<GeoRenderState> pass) {
        // Attachment poses already use the object's origin, not the center of a block.
    }

    private static final class ForwardBuffers extends MultiBufferSource.BufferSource {
        private MultiBufferSource source;

        ForwardBuffers() {
            super(null, new LinkedHashMap<>());
        }

        @Override
        public VertexConsumer getBuffer(RenderType type) {
            return source.getBuffer(type);
        }
    }
}
