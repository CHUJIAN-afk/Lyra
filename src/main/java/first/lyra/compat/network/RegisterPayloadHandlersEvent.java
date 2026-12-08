package first.lyra.compat.network;

import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.fml.event.IModBusEvent;

/** 在 Mod 总线上发布的载荷注册事件，供 Lyra 与下游模组注册 1.21.1 风格载荷。 */
public class RegisterPayloadHandlersEvent extends Event implements IModBusEvent {

    public PayloadRegistrar registrar(String version) {
        return new PayloadRegistrar(HandlerThread.MAIN).versioned(version);
    }
}
