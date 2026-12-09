package first.lyra.client.render.model;

import first.lyra.client.render.model.json.JsonModelRenderOptions;
import first.lyra.client.render.model.json.JsonModelRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.minecraft.resources.Identifier;

public final class LyraModelRenderer {

    private LyraModelRenderer() {
    }

    public static JsonModelRenderOptions json(StandaloneModelKey<BlockStateModelPart> model) {
        return new JsonModelRenderOptions(model);
    }

    public static JsonModelRenderOptions json(Identifier modelId) {
        return new JsonModelRenderOptions(JsonModelRenderer.standaloneLocation(modelId));
    }

    public static StandaloneModelKey<BlockStateModelPart> jsonLocation(Identifier modelId) {
        return JsonModelRenderer.standaloneLocation(modelId);
    }

    public static void register(ModelEvent.RegisterStandalone event, Identifier modelId) {
        event.register(jsonLocation(modelId), SimpleUnbakedStandaloneModel.simpleModelWrapper(JsonModelRenderer.resourcePath(modelId)));
    }
}
