package first.lyra.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import first.lyra.Lyra;
import first.lyra.api.LyraAPI;
import first.lyra.client.light.LyraLights;
import first.lyra.client.render.AfterimageManager;
import first.lyra.client.render.AttachmentEntityRenderDispatcher;
import first.lyra.client.render.CameraShake;
import first.lyra.client.render.EffectPipeline;
import first.lyra.client.render.GenericParticleRenderer;
import first.lyra.client.render.IrisCompat;
import first.lyra.client.render.TrailRenderBatch;
import first.lyra.client.render.WholeModelTransparency;
import first.lyra.client.tooltip.LyraTooltipHandler;
import first.lyra.client.tooltip.RarityTextRenderer;
import first.lyra.client.tooltip.TooltipProvider;
import first.lyra.common.item.SummonerWeaponItem;
import first.lyra.common.particle.genericParticle.GenericParticleProvider;
import first.lyra.register.LyraParticleRegister;
import first.lyra.register.LyraRarityRegister;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.io.IOException;
import java.util.List;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = Lyra.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ClientEvent {

    @OnlyIn(Dist.CLIENT)
    @Mod.EventBusSubscriber(modid = Lyra.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModEvents {

        @SubscribeEvent
        public static void shaders(RegisterShadersEvent event) throws IOException {
            AfterimageManager.close();
            WholeModelTransparency.close();
            LyraLights.clear();
            EffectPipeline.close();
            TrailRenderBatch.close();
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("generic_particle"), DefaultVertexFormat.POSITION), GenericParticleRenderer::setShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("trail_mixed"), DefaultVertexFormat.NEW_ENTITY), TrailRenderBatch::setEmissiveShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("trail_fabulous"), DefaultVertexFormat.NEW_ENTITY), TrailRenderBatch::setFabulousShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("model_transparency"), DefaultVertexFormat.PARTICLE), WholeModelTransparency::setShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("dynamic_light"), DefaultVertexFormat.POSITION), LyraLights::setShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("dynamic_light_irradiance"), DefaultVertexFormat.POSITION), LyraLights::setIrradianceShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("dynamic_light_visibility"), DefaultVertexFormat.POSITION), LyraLights.occlusion::setShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("dynamic_light_volume"), DefaultVertexFormat.POSITION), LyraLights::setVolumeShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("dynamic_light_blur"), DefaultVertexFormat.POSITION), LyraLights::setBlurShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("bloom_extract"), DefaultVertexFormat.POSITION), EffectPipeline::setExtractShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("bloom_downsample"), DefaultVertexFormat.POSITION), EffectPipeline::setDownsampleShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("bloom_upsample"), DefaultVertexFormat.POSITION), EffectPipeline::setUpsampleShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("bloom_composite"), DefaultVertexFormat.POSITION), EffectPipeline::setCompositeShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("effect_texture"), DefaultVertexFormat.POSITION_TEX_COLOR), EffectPipeline::setTextureShader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(), Lyra.rl("effect_composite"), DefaultVertexFormat.POSITION), EffectPipeline::setResolveShader);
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

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beginFrame(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY && !IrisCompat.isShadowPass()) {
            LyraLights.beginFrame();
        }
    }

    @SubscribeEvent
    public static void renderParticles(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES && !IrisCompat.isShadowPass()) {
            GenericParticleRenderer.render(event);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void finishFrame(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && !IrisCompat.isShadowPass()) {
            LyraLights.render(event.getCamera(), event.getModelViewMatrix(), event.getProjectionMatrix());
            WholeModelTransparency.prepareLighting();
            TrailRenderBatch.draw();
            WholeModelTransparency.finishFrame();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void renderAttachments(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES && !IrisCompat.isShadowPass()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) {
                MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
                float partialTick = event.getPartialTick();
                AfterimageManager.render(minecraft.level, event.getCamera(), event.getPoseStack(), partialTick);
                AttachmentEntityRenderDispatcher.render(minecraft.level, event.getCamera(), event.getPoseStack(), TrailRenderBatch.collect(buffers), partialTick);
                buffers.endBatch();
            }
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            CameraShake.tick();
        }
    }

    @SubscribeEvent
    public static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        CameraShake.apply(event);
    }

    @SubscribeEvent
    public static void loadChunk(ChunkEvent.Load event) {
        if (event.getLevel().isClientSide()) {
            var pos = event.getChunk().getPos();
            LyraLights.occlusion.markColumnDirty(pos.x, pos.z);
        }
    }

    @SubscribeEvent
    public static void unloadChunk(ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            var pos = event.getChunk().getPos();
            LyraLights.occlusion.markColumnDirty(pos.x, pos.z);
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

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onItemTooltip(ItemTooltipEvent event) {
        LyraTooltipHandler.handler(event);
    }
}
