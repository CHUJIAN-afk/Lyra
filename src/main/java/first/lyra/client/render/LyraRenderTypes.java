package first.lyra.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import first.lyra.Lyra;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import java.util.Optional;
import java.util.function.Function;

public final class LyraRenderTypes {
    public static final RenderPipeline TRAIL_PIPELINE = trailPipeline("trail", false);
    public static final RenderPipeline SORTED_TRAIL_PIPELINE = trailPipeline("sorted_trail", true);
    public static final RenderPipeline VISIBLE_PIPELINE = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
            .withLocation(Lyra.rl("pipeline/visible_texture")).withCull(false)
            .withShaderDefine("NO_CARDINAL_LIGHTING").withSampler("Sampler1").withShaderDefine("ALPHA_CUTOUT", 0.1f)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withDepthStencilState(Optional.empty()).build();
    private static final RenderType TRAIL = trail(TRAIL_PIPELINE);
    static final RenderType SORTED_TRAIL = trail(SORTED_TRAIL_PIPELINE);
    private static final Function<Identifier, RenderType> VISIBLE = Util.memoize(id -> RenderType.create("lyra_visible",
            RenderSetup.builder(VISIBLE_PIPELINE).withTexture("Sampler0", id).useLightmap().useOverlay().sortOnUpload().createRenderSetup()));

    private static RenderPipeline trailPipeline(String name, boolean writeDepth) {
        return RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
                .withLocation(Lyra.rl("pipeline/" + name)).withVertexShader(Lyra.rl("core/trail"))
                .withSampler("Sampler1").withShaderDefine("ALPHA_CUTOUT", 0.1f).withCull(false)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, writeDepth)).build();
    }

    private static RenderType trail(RenderPipeline pipeline) {
        return RenderType.create(pipeline.getLocation().getPath(), RenderSetup.builder(pipeline)
                .withTexture("Sampler0", Lyra.rl("textures/trail.png")).useLightmap().useOverlay().sortOnUpload().createRenderSetup());
    }

    public static RenderType getTrail() {
        return TRAIL;
    }

    public static RenderType getTrail(boolean emissive) {
        return TRAIL;
    }

    public static RenderType getModel() {
        return RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
    }

    public static RenderType texture(Identifier texture, boolean alwaysVisible) {
        return alwaysVisible ? VISIBLE.apply(texture) : RenderTypes.entityTranslucent(texture);
    }
}
