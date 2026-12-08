package first.lyra.client.render.model.json;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import first.lyra.client.render.AfterimageManager;
import first.lyra.client.render.ColorBufferSource;
import first.lyra.client.render.LyraRenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class JsonModelRenderer {

    public static ResourceLocation resourcePath(ResourceLocation modelId) {
        return new ResourceLocation(
                modelId.getNamespace(),
                "lyra_model/json/" + modelId.getPath() + "/" + fileName(modelId.getPath())
        );
    }

    public static ModelResourceLocation standaloneLocation(ResourceLocation modelId) {
        return new ModelResourceLocation(resourcePath(modelId), "standalone");
    }

    private static String fileName(String path) {
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? path.substring(slash + 1) : path;
    }

    static boolean render(ModelResourceLocation modelLocation, PoseStack poseStack, MultiBufferSource bufferSource, int color, int packedLight) {
        ModelManager modelManager = Minecraft.getInstance().getModelManager();
        BakedModel model = modelManager.getModel(modelLocation);
        if (model == modelManager.getMissingModel()) {
            model = modelManager.getModel(new ResourceLocation(modelLocation.getNamespace(), modelLocation.getPath()));
        }
        if (model != modelManager.getMissingModel()) {
            BakedModel resolved = model;
            AfterimageManager.renderModel(poseStack, bufferSource, ((color >>> 24) & 255) / 255f, packedLight, source -> {
                ColorBufferSource tinted = new ColorBufferSource(source).setColor(color | 0xFF000000);
                VertexConsumer consumer = tinted.getBuffer(LyraRenderTypes.getModel());
                Minecraft.getInstance().getItemRenderer().renderModelLists(resolved, ItemStack.EMPTY, packedLight, OverlayTexture.NO_OVERLAY, poseStack, consumer);
            });
        }
        return true;
    }
}
