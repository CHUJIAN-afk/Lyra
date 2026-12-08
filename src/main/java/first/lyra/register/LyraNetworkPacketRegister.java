package first.lyra.register;

import first.lyra.Lyra;
import first.lyra.common.network.BatchedParticlesPayload;
import first.lyra.common.network.CameraShakePayload;
import first.lyra.compat.network.HandlerThread;
import first.lyra.compat.network.PayloadRegistrar;
import first.lyra.compat.network.RegisterPayloadHandlersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Lyra.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class LyraNetworkPacketRegister {

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(Lyra.MODID).executesOn(HandlerThread.MAIN);
        registrar.versioned("2").playToClient(BatchedParticlesPayload.TYPE, BatchedParticlesPayload.STREAM_CODEC, BatchedParticlesPayload::handleClient);
        registrar.playToClient(CameraShakePayload.TYPE, CameraShakePayload.STREAM_CODEC, CameraShakePayload::handleClient);
    }
}
