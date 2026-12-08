package first.lyra.compat.network;

import first.lyra.Lyra;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** 封装 Forge 1.20.1 SimpleChannel，提供 CustomPacketPayload 与附件同步传输。 */
public final class LyraNetwork {

    private static final String PROTOCOL_VERSION = "2";
    private static SimpleChannel channel;
    private static final Map<ResourceLocation, RegisteredPayload<?>> CLIENTBOUND = new ConcurrentHashMap<>();
    private static final Map<ResourceLocation, RegisteredPayload<?>> SERVERBOUND = new ConcurrentHashMap<>();

    private LyraNetwork() {
    }

    public static synchronized void initChannel() {
        if (channel == null) {
            String version = protocolFingerprint();
            channel = NetworkRegistry.newSimpleChannel(
                    Lyra.rl("main"),
                    () -> version,
                    version::equals,
                    version::equals
            );
            channel.registerMessage(0, PayloadEnvelope.class, PayloadEnvelope::encode, PayloadEnvelope::decode, PayloadEnvelope::handle);
            channel.registerMessage(1, AttachmentSyncMessage.class, AttachmentSyncMessage::encode, AttachmentSyncMessage::decode, AttachmentSyncMessage::handle);
        }
    }

    static String protocolFingerprint() {
        var hash = com.google.common.hash.Hashing.sha256().newHasher();
        hash.putUnencodedChars(PROTOCOL_VERSION);
        for (var registrations : java.util.List.of(CLIENTBOUND, SERVERBOUND)) {
            hash.putInt(registrations.size());
            for (var entry : new java.util.TreeMap<>(registrations).entrySet()) {
                String id = entry.getKey().toString();
                String version = entry.getValue().version();
                hash.putInt(id.length()).putUnencodedChars(id);
                hash.putInt(version.length()).putUnencodedChars(version);
            }
        }
        return PROTOCOL_VERSION + ":" + hash.hash();
    }

    public static <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler,
            HandlerThread thread) {
        registerClientbound(type, codec, handler, thread, "1");
    }

    static <T extends CustomPacketPayload> void registerClientbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler,
            HandlerThread thread,
            String version) {
        requireOpenRegistration();
        CLIENTBOUND.put(type.id(), new RegisteredPayload<>(type, codec, handler, thread, version));
    }

    public static <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler,
            HandlerThread thread) {
        registerServerbound(type, codec, handler, thread, "1");
    }

    static <T extends CustomPacketPayload> void registerServerbound(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler,
            HandlerThread thread,
            String version) {
        requireOpenRegistration();
        SERVERBOUND.put(type.id(), new RegisteredPayload<>(type, codec, handler, thread, version));
    }

    public static <T extends CustomPacketPayload> void registerBidirectional(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler,
            HandlerThread thread) {
        registerBidirectional(type, codec, handler, thread, "1");
    }

    static <T extends CustomPacketPayload> void registerBidirectional(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler,
            HandlerThread thread,
            String version) {
        requireOpenRegistration();
        RegisteredPayload<T> entry = new RegisteredPayload<>(type, codec, handler, thread, version);
        CLIENTBOUND.put(type.id(), entry);
        SERVERBOUND.put(type.id(), entry);
    }

    private static void requireOpenRegistration() {
        if (channel != null) {
            throw new IllegalStateException("Register payloads during RegisterPayloadHandlersEvent");
        }
    }

    public static void clearRegistrationsForTest() {
        CLIENTBOUND.clear();
        SERVERBOUND.clear();
    }

    public static boolean isClientboundRegistered(ResourceLocation id) {
        return CLIENTBOUND.containsKey(id);
    }

    public static boolean isServerboundRegistered(ResourceLocation id) {
        return SERVERBOUND.containsKey(id);
    }

    public static byte[] encodePayload(CustomPacketPayload payload, boolean toServer, @Nullable RegistryAccess access) {
        ResourceLocation id = payload.type().id();
        RegisteredPayload<?> entry = (toServer ? SERVERBOUND : CLIENTBOUND).get(id);
        if (entry == null) {
            throw new IllegalArgumentException("Unregistered payload: " + id + " (toServer=" + toServer + ")");
        }
        return encodeWithEntry(entry, payload, access);
    }

    public static CustomPacketPayload decodePayload(ResourceLocation id, byte[] data, boolean toServer, @Nullable RegistryAccess access) {
        RegisteredPayload<?> entry = (toServer ? SERVERBOUND : CLIENTBOUND).get(id);
        if (entry == null) {
            throw new IllegalArgumentException("Unregistered payload: " + id + " (toServer=" + toServer + ")");
        }
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), access);
        try {
            return entry.codec.decode(buf);
        } finally {
            buf.release();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends CustomPacketPayload> byte[] encodeWithEntry(RegisteredPayload<T> entry, CustomPacketPayload payload, @Nullable RegistryAccess access) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        try {
            entry.codec.encode(buf, (T) payload);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }

    public static void sendToServer(CustomPacketPayload payload) {
        initChannel();
        channel.sendToServer(new PayloadEnvelope(payload.type().id(), encodePayload(payload, true, resolveRegistryAccess(false))));
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        initChannel();
        channel.send(PacketDistributor.PLAYER.with(() -> player),
                new PayloadEnvelope(payload.type().id(), encodePayload(payload, false, player.level().registryAccess())));
    }

    public static void sendToPlayersInDimension(ServerLevel level, CustomPacketPayload payload) {
        initChannel();
        channel.send(PacketDistributor.DIMENSION.with(level::dimension),
                new PayloadEnvelope(payload.type().id(), encodePayload(payload, false, level.registryAccess())));
    }

    public static void sendToPlayersNear(ServerLevel level, @Nullable ServerPlayer excluded, double x, double y, double z, double radius, CustomPacketPayload payload) {
        initChannel();
        channel.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(excluded, x, y, z, radius, level.dimension())),
                new PayloadEnvelope(payload.type().id(), encodePayload(payload, false, level.registryAccess())));
    }

    public static void sendToPlayersTrackingEntity(Entity entity, CustomPacketPayload payload) {
        initChannel();
        channel.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity),
                new PayloadEnvelope(payload.type().id(), encodePayload(payload, false, entity.level().registryAccess())));
    }

    public static void sendToPlayersTrackingEntityAndSelf(Entity entity, CustomPacketPayload payload) {
        initChannel();
        channel.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity),
                new PayloadEnvelope(payload.type().id(), encodePayload(payload, false, entity.level().registryAccess())));
    }

    public static void sendToAllPlayers(CustomPacketPayload payload) {
        initChannel();
        channel.send(PacketDistributor.ALL.noArg(),
                new PayloadEnvelope(payload.type().id(), encodePayload(payload, false, resolveRegistryAccess(true))));
    }

    public static void sendEntityAttachmentToPlayer(ServerPlayer recipient, int entityId, ResourceLocation attachmentId, boolean initialSync, byte[] data) {
        initChannel();
        channel.send(PacketDistributor.PLAYER.with(() -> recipient), new AttachmentSyncMessage(entityId, attachmentId, initialSync, data));
    }

    public static void sendEntityAttachmentToTrackingAndSelf(Entity entity, ResourceLocation attachmentId, boolean initialSync, byte[] data) {
        initChannel();
        channel.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), new AttachmentSyncMessage(entity.getId(), attachmentId, initialSync, data));
    }

    public static @Nullable RegistryAccess itemRegistryAccess(FriendlyByteBuf buffer) {
        if (buffer instanceof RegistryFriendlyByteBuf withRegistries && withRegistries.registryAccess() != null) {
            return withRegistries.registryAccess();
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null ? server.registryAccess() : resolveRegistryAccess(false);
    }

    private static @Nullable RegistryAccess resolveRegistryAccess(boolean server) {
        if (server) {
            MinecraftServer current = ServerLifecycleHooks.getCurrentServer();
            return current != null ? current.registryAccess() : null;
        }
        return DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> () -> LyraClientNetwork.clientRegistryAccess());
    }

    private record RegisteredPayload<T extends CustomPacketPayload>(
            CustomPacketPayload.Type<T> type,
            StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
            IPayloadHandler<T> handler,
            HandlerThread thread,
            String version) {

        void dispatch(byte[] data, NetworkEvent.Context ctx, @Nullable RegistryAccess access) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), access);
            T decoded;
            try {
                decoded = codec.decode(buf);
            } finally {
                buf.release();
            }
            IPayloadContext payloadContext = new ForgePayloadContext(ctx);
            if (thread == HandlerThread.MAIN) {
                ctx.enqueueWork(() -> handler.handle(decoded, payloadContext));
            } else {
                handler.handle(decoded, payloadContext);
            }
        }
    }

    private static final class ForgePayloadContext implements IPayloadContext {

        private final NetworkEvent.Context inner;

        private ForgePayloadContext(NetworkEvent.Context inner) {
            this.inner = inner;
        }

        @Override
        public CompletableFuture<Void> enqueueWork(Runnable task) {
            return inner.enqueueWork(task);
        }

        @Override
        public Player player() {
            if (inner.getDirection().getReceptionSide().isServer()) {
                return inner.getSender();
            }
            return DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> () -> LyraClientNetwork.clientPlayer());
        }

        @Override
        public NetworkDirection direction() {
            return inner.getDirection();
        }
    }

    private record PayloadEnvelope(ResourceLocation id, byte[] data) {

        private static void encode(PayloadEnvelope msg, FriendlyByteBuf buf) {
            buf.writeResourceLocation(msg.id);
            buf.writeByteArray(msg.data);
        }

        private static PayloadEnvelope decode(FriendlyByteBuf buf) {
            return new PayloadEnvelope(buf.readResourceLocation(), buf.readByteArray());
        }

        private static void handle(PayloadEnvelope msg, Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context ctx = supplier.get();
            boolean toServer = ctx.getDirection().getReceptionSide().isServer();
            RegisteredPayload<?> entry = (toServer ? SERVERBOUND : CLIENTBOUND).get(msg.id);
            if (entry != null) {
                RegistryAccess access = toServer
                        ? (ctx.getSender() != null ? ctx.getSender().level().registryAccess() : resolveRegistryAccess(true))
                        : resolveRegistryAccess(false);
                entry.dispatch(msg.data, ctx, access);
            }
            ctx.setPacketHandled(true);
        }
    }

    private record AttachmentSyncMessage(int entityId, ResourceLocation attachmentId, boolean initialSync, byte[] data) {

        private static void encode(AttachmentSyncMessage msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.entityId);
            buf.writeResourceLocation(msg.attachmentId);
            buf.writeBoolean(msg.initialSync);
            buf.writeByteArray(msg.data);
        }

        private static AttachmentSyncMessage decode(FriendlyByteBuf buf) {
            return new AttachmentSyncMessage(buf.readVarInt(), buf.readResourceLocation(), buf.readBoolean(), buf.readByteArray());
        }

        private static void handle(AttachmentSyncMessage msg, Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context ctx = supplier.get();
            if (ctx.getDirection().getReceptionSide().isClient()) {
                ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        LyraClientNetwork.applyEntityAttachmentSync(msg.entityId, msg.attachmentId, msg.initialSync, msg.data)));
            }
            ctx.setPacketHandled(true);
        }
    }
}
