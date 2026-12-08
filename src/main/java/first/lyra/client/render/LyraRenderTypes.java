package first.lyra.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import first.lyra.Lyra;
import net.minecraft.Util;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.function.Function;

/**
 * Lyra 渲染类型工厂（1.20.1）。
 * <p>
 * 模型管线：items atlas + entity translucent emissive（NEW_ENTITY 格式）。
 * 标记等 alwaysVisible 贴图使用无深度测试的半透明管线（可透视，不被方块遮挡）。
 * </p>
 */
@OnlyIn(Dist.CLIENT)
public class LyraRenderTypes extends RenderType {

    public LyraRenderTypes(String name, VertexFormat format, VertexFormat.Mode mode, int bufferSize, boolean affectsCrumbling, boolean sortOnUpload, Runnable setupState, Runnable clearState) {
        super(name, format, mode, bufferSize, affectsCrumbling, sortOnUpload, setupState, clearState);
    }

    private static final RenderType TRAIL = trail("lyra_trail", RENDERTYPE_ENTITY_TRANSLUCENT_SHADER, LEQUAL_DEPTH_TEST);
    private static final RenderType EMISSIVE_TRAIL = trail("lyra_emissive_trail", new ShaderStateShard(TrailRenderBatch::emissiveShader), LEQUAL_DEPTH_TEST);
    static final RenderType FABULOUS_TRAIL = trail("lyra_fabulous_trail", new ShaderStateShard(TrailRenderBatch::fabulousShader), NO_DEPTH_TEST);

    private static RenderType trail(String name, ShaderStateShard shader, DepthTestStateShard depthTest) {
        CompositeState state = CompositeState.builder()
                .setShaderState(shader)
                .setTextureState(new TextureStateShard(Lyra.rl("textures/trail.png"), false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setDepthTestState(depthTest)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(true);
        return create(name, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true, state);
    }

    public static RenderType getTrail() {
        return TRAIL;
    }

    public static RenderType getTrail(boolean emissive) {
        return emissive ? EMISSIVE_TRAIL : TRAIL;
    }

    public static RenderType getModel() {
        return Sheets.translucentItemSheet();
    }

    public static RenderType texture(ResourceLocation texture, boolean alwaysVisible) {
        return alwaysVisible ? NO_DEPTH_TEXTURE.apply(texture) : RenderType.entityTranslucent(texture);
    }

    private static final Function<ResourceLocation, RenderType> NO_DEPTH_TEXTURE = Util.memoize(texture -> {
        CompositeState state = CompositeState.builder()
                .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                .setTextureState(new TextureStateShard(texture, false, false))
                .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL)
                .setLightmapState(LIGHTMAP)
                .setOverlayState(OVERLAY)
                .setDepthTestState(NO_DEPTH_TEST)
                .setWriteMaskState(COLOR_WRITE)
                .createCompositeState(true);
        return create("lyra_texture_no_depth", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, true, true, state);
    });
}
