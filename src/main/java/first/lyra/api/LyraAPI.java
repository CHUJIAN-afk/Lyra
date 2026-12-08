package first.lyra.api;

import first.lyra.client.light.DynamicLight;
import first.lyra.client.light.LyraLights;
import first.lyra.client.render.AfterimageContext;
import first.lyra.client.render.model.LyraModelRenderer;
import first.lyra.client.render.model.json.JsonModelRenderOptions;
import first.lyra.client.render.rendererHelper.LaserRendererHelper;
import first.lyra.client.render.rendererHelper.LightningRendererHelper;
import first.lyra.client.render.rendererHelper.SphereRendererHelper;
import first.lyra.client.tooltip.LyraTooltipHandler;
import first.lyra.client.tooltip.RarityTextRenderer;
import first.lyra.client.tooltip.RarityTextRenderers;
import first.lyra.client.tooltip.TooltipProvider;
import first.lyra.common.dataComponent.LyraRarity;
import first.lyra.common.network.CameraShakePayload;
import first.lyra.compat.network.LyraPacketDistributor;
import first.lyra.utils.ParticleHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Lyra 对外唯一入口：每个功能只暴露一个方法，直接返回该功能的实现对象。
 */
public interface LyraAPI {

    static LyraHelper entity(Player player) {
        return LyraHelper.get(player);
    }

    static ParticleHelper particle(Level level) {
        return ParticleHelper.create(level);
    }

    /** 当帧光源，由调用方配置 point()/spot()。 */
    @OnlyIn(Dist.CLIENT)
    static DynamicLight light() {
        return LyraLights.next();
    }

    /** 仅服务端广播；range 为正数，单位为格；strength 为 0～1。 */
    static void shakeCamera(Level level, Vec3 pos, float range, float strength) {
        if (level instanceof ServerLevel serverLevel) {
            LyraPacketDistributor.sendToPlayersNear(serverLevel, null, pos.x, pos.y, pos.z, range, new CameraShakePayload(pos, range, strength));
        }
    }

    @OnlyIn(Dist.CLIENT)
    static void tooltip(TooltipProvider provider) {
        LyraTooltipHandler.register(provider);
    }

    @OnlyIn(Dist.CLIENT)
    static void rarityRenderer(LyraRarity rarity, RarityTextRenderer renderer) {
        RarityTextRenderers.register(rarity, renderer);
    }

    @OnlyIn(Dist.CLIENT)
    static void rarityRenderer(LyraRarity rarity, int argb) {
        RarityTextRenderers.register(rarity, argb);
    }

    @OnlyIn(Dist.CLIENT)
    static LaserRendererHelper laser() {
        return LaserRendererHelper.builder();
    }

    @OnlyIn(Dist.CLIENT)
    static LightningRendererHelper lightning() {
        return LightningRendererHelper.builder();
    }

    @OnlyIn(Dist.CLIENT)
    static SphereRendererHelper sphere() {
        return SphereRendererHelper.builder();
    }

    @OnlyIn(Dist.CLIENT)
    static AfterimageContext afterimage() {
        return new AfterimageContext();
    }

    @OnlyIn(Dist.CLIENT)
    static JsonModelRenderOptions model(ResourceLocation location) {
        return LyraModelRenderer.json(location);
    }
}
