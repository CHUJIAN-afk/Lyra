package first.lyra.common.network;

import first.lyra.Lyra;
import first.lyra.compat.network.ByteBufCodecs;
import first.lyra.compat.network.CustomPacketPayload;
import first.lyra.compat.network.IPayloadContext;
import first.lyra.compat.network.LyraClientNetwork;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import first.lyra.compat.network.StreamCodec;
import first.lyra.utils.LyraStreamCodecs;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.NotNull;

public record CameraShakePayload(Vec3 pos, float range, float strength) implements CustomPacketPayload {

    public static final Type<CameraShakePayload> TYPE = new Type<>(Lyra.rl("camera_shake"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CameraShakePayload> STREAM_CODEC = StreamCodec.composite(
            LyraStreamCodecs.VEC_3, CameraShakePayload::pos,
            ByteBufCodecs.FLOAT, CameraShakePayload::range,
            ByteBufCodecs.FLOAT, CameraShakePayload::strength,
            CameraShakePayload::new
    );

    public static void handleClient(CameraShakePayload payload, IPayloadContext context) {
        Player player = context.player();
        if (player != null) {
            float distance = (float) player.position().distanceTo(payload.pos);
            float amount = payload.strength * Math.max(0f, 1f - distance / payload.range);
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LyraClientNetwork.applyCameraShake(amount));
        }
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
