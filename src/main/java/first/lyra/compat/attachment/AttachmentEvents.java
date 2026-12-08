package first.lyra.compat.attachment;

import first.lyra.Lyra;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ChunkDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 监听 Forge 实体克隆、追踪、登录与区块读写事件以驱动附件生命周期。 */
@Mod.EventBusSubscriber(modid = Lyra.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class AttachmentEvents {

    private AttachmentEvents() {
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        Player original = event.getOriginal();
        Player cloned = event.getEntity();
        AttachmentStorage source = original.lyra$getAttachmentsOrNull();
        if (source != null && !source.isEmpty()) {
            source.copyTo(cloned.lyra$getAttachments(), cloned, cloned.level().registryAccess(), event.isWasDeath());
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Entity target = event.getTarget();
            AttachmentStorage storage = target.lyra$getAttachmentsOrNull();
            if (storage != null) {
                storage.syncAll(target, player);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AttachmentStorage storage = player.lyra$getAttachmentsOrNull();
            if (storage != null) {
                storage.syncAll(player, player);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AttachmentStorage storage = player.lyra$getAttachmentsOrNull();
            if (storage != null) {
                storage.syncAll(player, player);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AttachmentStorage storage = player.lyra$getAttachmentsOrNull();
            if (storage != null) {
                storage.syncAll(player, player);
            }
        }
    }

    @SubscribeEvent
    public static void onChunkSave(ChunkDataEvent.Save event) {
        ChunkAccess chunk = event.getChunk();
        AttachmentStorage storage = chunk.lyra$getAttachmentsOrNull();
        if (storage != null && !storage.isEmpty()) {
            CompoundTag encoded = storage.serializeNBT(null);
            if (encoded != null) {
                event.getData().put(AttachmentStorage.NBT_KEY, encoded);
            }
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkDataEvent.Load event) {
        CompoundTag data = event.getData();
        if (data.contains(AttachmentStorage.NBT_KEY, Tag.TAG_COMPOUND)) {
            ChunkAccess chunk = event.getChunk();
            chunk.lyra$getAttachments().deserializeNBT(data.getCompound(AttachmentStorage.NBT_KEY), chunk, null);
        }
    }
}
