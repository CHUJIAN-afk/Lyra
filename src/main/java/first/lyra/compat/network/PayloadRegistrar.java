package first.lyra.compat.network;

/** 载荷注册器，将 1.21.1 风格的 CustomPacketPayload 注册到 Lyra 统一通道。 */
public class PayloadRegistrar {

    private final HandlerThread thread;
    private final String version;

    public PayloadRegistrar(HandlerThread thread) {
        this(thread, "1");
    }

    private PayloadRegistrar(HandlerThread thread, String version) {
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("Missing payload version");
        }
        this.thread = thread;
        this.version = version;
    }

    public PayloadRegistrar versioned(String version) {
        return new PayloadRegistrar(thread, version);
    }

    public PayloadRegistrar executesOn(HandlerThread thread) {
        return new PayloadRegistrar(thread, version);
    }

    public <T extends CustomPacketPayload> PayloadRegistrar playToClient(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler) {
        LyraNetwork.registerClientbound(type, codec, handler, thread, version);
        return this;
    }

    public <T extends CustomPacketPayload> PayloadRegistrar playToServer(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler) {
        LyraNetwork.registerServerbound(type, codec, handler, thread, version);
        return this;
    }

    public <T extends CustomPacketPayload> PayloadRegistrar playBidirectional(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler) {
        LyraNetwork.registerBidirectional(type, codec, handler, thread, version);
        return this;
    }
}
