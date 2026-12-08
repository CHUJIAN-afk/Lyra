package first.lyra.compat.network;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** 载荷分发入口，对齐 NeoForge 1.21.1 PacketDistributor。 */
public final class LyraPacketDistributor {

    private LyraPacketDistributor() {
    }

    public static void sendToServer(CustomPacketPayload payload) {
        LyraNetwork.sendToServer(payload);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        LyraNetwork.sendToPlayer(player, payload);
    }

    public static void sendToPlayersInDimension(ServerLevel level, CustomPacketPayload payload) {
        LyraNetwork.sendToPlayersInDimension(level, payload);
    }

    public static void sendToPlayersNear(ServerLevel level, @Nullable ServerPlayer excluded, double x, double y, double z, double radius, CustomPacketPayload payload) {
        LyraNetwork.sendToPlayersNear(level, excluded, x, y, z, radius, payload);
    }

    public static void sendToPlayersTrackingEntity(Entity entity, CustomPacketPayload payload) {
        LyraNetwork.sendToPlayersTrackingEntity(entity, payload);
    }

    public static void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload) {
        LyraNetwork.sendToPlayersTrackingEntityAndSelf(entity, payload);
    }

    public static void sendToAllPlayers(CustomPacketPayload payload) {
        LyraNetwork.sendToAllPlayers(payload);
    }
}
