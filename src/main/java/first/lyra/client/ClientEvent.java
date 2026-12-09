package first.lyra.client;

import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.api.distmarker.Dist;

import first.lyra.api.LyraAPI;
import first.lyra.client.render.IrisCompat;
import first.lyra.client.render.GenericParticleRenderer;
import first.lyra.Lyra;
import first.lyra.client.light.LyraLights;
import first.lyra.client.render.AfterimageManager;
import first.lyra.client.render.AttachmentEntityRenderDispatcher;
import first.lyra.client.render.CameraShake;
import first.lyra.client.render.LyraRenderTypes;
import first.lyra.client.render.TrailRenderBatch;
import first.lyra.client.render.WholeModelTransparency;
import first.lyra.client.render.EffectPipeline;
import first.lyra.client.tooltip.LyraTooltipHandler;
import first.lyra.client.tooltip.RarityTextRenderer;
import first.lyra.client.tooltip.TooltipProvider;
import first.lyra.common.item.SummonerWeaponItem;
import first.lyra.common.particle.genericParticle.GenericParticleProvider;
import first.lyra.register.LyraParticleRegister;
import first.lyra.register.LyraRarityRegister;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import first.lyra.client.render.EffectShader;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import java.util.ArrayList;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.List;

@EventBusSubscriber(modid = Lyra.MODID, value = Dist.CLIENT)
public class ClientEvent {

    @SubscribeEvent
    public static void registerRenderBuffers(RegisterRenderBuffersEvent event) {
        event.registerRenderBuffer(LyraRenderTypes.getTrail());
    }

    private static final List<EffectShader> programs = new ArrayList<>();

    @SubscribeEvent
    public static void pipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(LyraRenderTypes.TRAIL_PIPELINE);
        event.registerPipeline(LyraRenderTypes.VISIBLE_PIPELINE);
        event.registerPipeline(LyraRenderTypes.SORTED_TRAIL_PIPELINE);
    }

    private static EffectShader shader(net.minecraft.server.packs.resources.ResourceManager resources, String vertex, String fragment) {
        var shader = new EffectShader(resources, vertex, fragment);
        programs.add(shader);
        return shader;
    }

    @SubscribeEvent
    public static void shaders(AddClientReloadListenersEvent event) {
        event.addListener(Lyra.rl("effect_shaders"), (ResourceManagerReloadListener) resources -> {
            GenericParticleRenderer.clear();
            AfterimageManager.close();
            WholeModelTransparency.close();
            LyraLights.clear();
            EffectPipeline.close();
            TrailRenderBatch.close();
            programs.forEach(EffectShader::close);
            programs.clear();
            GenericParticleRenderer.setShader(shader(resources, "generic_particle", "generic_particle"));
            TrailRenderBatch.setShader(shader(resources, "trail_mixed", "trail_mixed"));
            WholeModelTransparency.setShader(shader(resources, "model_transparency", "model_transparency"));
            LyraLights.setShader(shader(resources, "dynamic_light", "dynamic_light"));
            LyraLights.setIrradianceShader(shader(resources, "dynamic_light", "dynamic_light_irradiance"));
            LyraLights.occlusion.setShader(shader(resources, "dynamic_light", "dynamic_light_visibility"));
            LyraLights.setVolumeShader(shader(resources, "dynamic_light", "dynamic_light_volume"));
            LyraLights.setBlurShader(shader(resources, "dynamic_light", "dynamic_light_blur"));
            EffectPipeline.setExtractShader(shader(resources, "effect_composite", "bloom_extract"));
            EffectPipeline.setDownsampleShader(shader(resources, "effect_composite", "bloom_downsample"));
            EffectPipeline.setUpsampleShader(shader(resources, "effect_composite", "bloom_upsample"));
            EffectPipeline.setCompositeShader(shader(resources, "bloom_composite", "bloom_composite"));
            EffectPipeline.setTextureShader(shader(resources, "effect_texture", "effect_texture"));
            EffectPipeline.setResolveShader(shader(resources, "effect_composite", "effect_composite"));
        });
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beginFrame(RenderFrameEvent.Pre event) {
        LyraLights.beginFrame();
    }

    @SubscribeEvent
    public static void renderParticles(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (!IrisCompat.isShadowPass() && !IrisCompat.isUsingShaderPack()) {
            GenericParticleRenderer.render(event);
            var particles = event.getLevelRenderer().getParticlesTarget();
            if (particles != null) {
                TrailRenderBatch.draw(particles);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void finishFrame(RenderLevelStageEvent.AfterLevel event) {
        if (!IrisCompat.isShadowPass()) {
            LyraLights.render(Minecraft.getInstance().gameRenderer.getMainCamera(), new org.joml.Matrix4f(event.getModelViewMatrix()), event.getLevelRenderState().cameraRenderState.projectionMatrix);
            WholeModelTransparency.prepareLighting();
            if (IrisCompat.isUsingShaderPack()) {
                GenericParticleRenderer.render(event);
                TrailRenderBatch.drawAfterShaders(event.getLevelRenderState().cameraRenderState);
            } else {
                TrailRenderBatch.draw();
            }
            WholeModelTransparency.finishFrame();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderAttachments(RenderLevelStageEvent.AfterTranslucentFeatures event) {
        if (!IrisCompat.isShadowPass()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) {
                MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
                float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
                AfterimageManager.render(minecraft.level, Minecraft.getInstance().gameRenderer.getMainCamera(), event.getPoseStack(), partialTick);
                AttachmentEntityRenderDispatcher.render(minecraft.level, Minecraft.getInstance().gameRenderer.getMainCamera(), event.getPoseStack(), TrailRenderBatch.collect(buffers), partialTick);
                buffers.endBatch();
            }
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        CameraShake.tick();
    }

    @SubscribeEvent
    public static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        CameraShake.apply(event);
    }

    @SubscribeEvent
    public static void loadChunk(ChunkEvent.Load event) {
        if (event.getLevel().isClientSide()) {
            var pos = event.getChunk().getPos();
            LyraLights.occlusion.markColumnDirty(pos.x(), pos.z());
        }
    }

    @SubscribeEvent
    public static void unloadChunk(ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            var pos = event.getChunk().getPos();
            LyraLights.occlusion.markColumnDirty(pos.x(), pos.z());
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            CameraShake.clear();
            LyraLights.clear();
            AfterimageManager.close();
            WholeModelTransparency.close();
            EffectPipeline.close();
            TrailRenderBatch.close();
        }
    }

    @SubscribeEvent
    public static void onItemTooltip(FMLClientSetupEvent event) {
        LyraAPI.tooltip(new TooltipProvider(-1, (itemStack, player) -> {
            if (itemStack.getItem() instanceof SummonerWeaponItem<?> summonerWeaponItem && player != null) {
                return summonerWeaponItem.getTooltips(itemStack, player);
            }
            return List.of();
        }));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onItemTooltip(ItemTooltipEvent event) {
        LyraTooltipHandler.handler(event);
    }

    @SubscribeEvent
    public static void registerRarityRenderers(FMLClientSetupEvent event) {
        LyraAPI.rarityRenderer(LyraRarityRegister.GRAY.get(), 0xFF828282);
        LyraAPI.rarityRenderer(LyraRarityRegister.WHITE.get(), 0xFFFFFFFF);
        LyraAPI.rarityRenderer(LyraRarityRegister.BLUE.get(), 0xFF9696FF);
        LyraAPI.rarityRenderer(LyraRarityRegister.GREEN.get(), 0xFF96FF96);
        LyraAPI.rarityRenderer(LyraRarityRegister.ORANGE.get(), 0xFFFFC896);
        LyraAPI.rarityRenderer(LyraRarityRegister.LIGHT_RED.get(), 0xFFFF9696);
        LyraAPI.rarityRenderer(LyraRarityRegister.PINK.get(), 0xFFFF96FF);
        LyraAPI.rarityRenderer(LyraRarityRegister.LIGHT_PURPLE.get(), 0xFFD2A0FF);
        LyraAPI.rarityRenderer(LyraRarityRegister.LIME.get(), 0xFF96FF0A);
        LyraAPI.rarityRenderer(LyraRarityRegister.YELLOW.get(), 0xFFFFFF0A);
        LyraAPI.rarityRenderer(LyraRarityRegister.CYAN.get(), 0xFF05C8FF);
        LyraAPI.rarityRenderer(LyraRarityRegister.RED.get(), 0xFFFF2864);
        LyraAPI.rarityRenderer(LyraRarityRegister.PURPLE.get(), 0xFFB428FF);
        LyraAPI.rarityRenderer(LyraRarityRegister.RAINBOW.get(), new RarityTextRenderer() {
            @Override
            public TextColor nameColor(ItemStack stack, double time) {
                double cycles = time / 200.0;
                return TextColor.fromRgb(Mth.hsvToRgb((float) (cycles - Math.floor(cycles)), 1.0F, 1.0F));
            }

            @Override
            public void render(Context context) {
                context.draw(0, 0, 0xFF000000 | nameColor(context.stack(), context.time()).getValue(), true);
            }
        });
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(LyraParticleRegister.Generic.get(), GenericParticleProvider::new);
    }
}
