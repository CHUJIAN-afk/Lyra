package first.lyra.client.render.model.json;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import first.lyra.client.render.AfterimageManager;
import first.lyra.client.render.LyraRenderTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class JsonModelRenderer {

    private static final Map<Identifier, StandaloneModelKey<BlockStateModelPart>> keys = new ConcurrentHashMap<>();

    public static Identifier resourcePath(Identifier modelId) {
        String path = modelId.getPath();
        return modelId.withPath("lyra_model/json/" + path + "/" + path.substring(path.lastIndexOf('/') + 1));
    }

    public static StandaloneModelKey<BlockStateModelPart> standaloneLocation(Identifier modelId) {
        return keys.computeIfAbsent(modelId, id -> new StandaloneModelKey<>(id::toString));
    }

    static boolean render(StandaloneModelKey<BlockStateModelPart> key, PoseStack pose, MultiBufferSource buffers, int color, int light) {
        BlockStateModelPart model = Minecraft.getInstance().getModelManager().getStandaloneModel(key);
        if (model != null) {
            AfterimageManager.renderModel(pose, buffers, (color >>> 24) / 255f, light, source -> {
                VertexConsumer consumer = source.getBuffer(LyraRenderTypes.getModel());
                QuadInstance instance = new QuadInstance();
                instance.setColor(color | 0xFF000000);
                instance.setLightCoords(light);
                for (Direction direction : Direction.values()) {
                    for (BakedQuad quad : model.getQuads(direction)) {
                        consumer.putBakedQuad(pose.last(), quad, instance);
                    }
                }
                for (BakedQuad quad : model.getQuads(null)) {
                    consumer.putBakedQuad(pose.last(), quad, instance);
                }
            });
        }
        return model != null;
    }
}
