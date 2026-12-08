package first.lyra.compat.network;

/** 载荷回调处理器，对齐 NeoForge 1.21.1 IPayloadHandler。 */
@FunctionalInterface
public interface IPayloadHandler<T extends CustomPacketPayload> {

    void handle(T payload, IPayloadContext context);
}
