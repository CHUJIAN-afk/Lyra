package first.lyra.compat.attachment;

import first.lyra.compat.network.LyraNetwork;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import first.lyra.compat.registry.LyraCompatRegistries;
import first.lyra.mixin.compat.ChunkMapTrackingAccessor;
import first.lyra.mixin.compat.TrackedEntityPlayersAccessor;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

/** 宿主内部附件存储，负责读写、NBT 持久化、玩家死亡克隆与网络同步。 */
public final class AttachmentStorage {

    public static final String NBT_KEY = "lyra_attachments";

    private @Nullable Map<AttachmentType<?>, Object> attachments;

    public boolean isEmpty() {
        return attachments == null || attachments.isEmpty();
    }

    public boolean hasData(AttachmentType<?> type) {
        return attachments != null && attachments.containsKey(type);
    }

    @SuppressWarnings("unchecked")
    public <T> T getData(IAttachmentHolder holder, AttachmentType<T> type) {
        if (attachments == null) {
            attachments = new IdentityHashMap<>();
        }
        T existing = (T) attachments.get(type);
        if (existing == null && !attachments.containsKey(type)) {
            existing = type.createDefault(holder);
            attachments.put(type, existing);
        }
        return existing;
    }

    @SuppressWarnings("unchecked")
    public <T> Optional<T> getExistingData(AttachmentType<T> type) {
        if (attachments == null) {
            return Optional.empty();
        }
        return Optional.ofNullable((T) attachments.get(type));
    }

    @SuppressWarnings("unchecked")
    public <T> @Nullable T setData(AttachmentType<T> type, T data) {
        if (attachments == null) {
            attachments = new IdentityHashMap<>();
        }
        return (T) attachments.put(type, data);
    }

    @SuppressWarnings("unchecked")
    public <T> @Nullable T removeData(AttachmentType<T> type) {
        if (attachments == null) {
            return null;
        }
        return (T) attachments.remove(type);
    }

    public @Nullable CompoundTag serializeNBT(@Nullable RegistryAccess access) {
        if (attachments == null || attachments.isEmpty()) {
            return null;
        }
        CompoundTag root = new CompoundTag();
        for (Map.Entry<AttachmentType<?>, Object> entry : attachments.entrySet()) {
            writeEntry(root, entry.getKey(), entry.getValue(), access);
        }
        return root.isEmpty() ? null : root;
    }

    @SuppressWarnings("unchecked")
    private <T> void writeEntry(CompoundTag root, AttachmentType<T> type, Object value, @Nullable RegistryAccess access) {
        IAttachmentSerializer<Tag, T> serializer = type.serializer();
        if (serializer != null && value != null) {
            ResourceLocation key = LyraCompatRegistries.ATTACHMENT_TYPES.getKey(type);
            if (key != null) {
                Tag encoded = serializer.write((T) value, access);
                if (encoded != null) {
                    root.put(key.toString(), encoded);
                }
            }
        }
    }

    public void deserializeNBT(CompoundTag root, IAttachmentHolder holder, @Nullable RegistryAccess access) {
        for (String key : root.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null) {
                AttachmentType<?> type = LyraCompatRegistries.ATTACHMENT_TYPES.get(id);
                if (type != null) {
                    readEntry(root.get(key), holder, type, access);
                }
            }
        }
    }

    private <T> void readEntry(@Nullable Tag tag, IAttachmentHolder holder, AttachmentType<T> type, @Nullable RegistryAccess access) {
        IAttachmentSerializer<Tag, T> serializer = type.serializer();
        if (serializer != null && tag != null) {
            T decoded = serializer.read(holder, tag, access);
            if (decoded != null) {
                setData(type, decoded);
            }
        }
    }

    public void copyTo(AttachmentStorage target, IAttachmentHolder newHolder, @Nullable RegistryAccess access, boolean isDeath) {
        if (attachments != null) {
            for (Map.Entry<AttachmentType<?>, Object> entry : attachments.entrySet()) {
                copyEntry(target, newHolder, entry.getKey(), entry.getValue(), access, isDeath);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <T> void copyEntry(AttachmentStorage target, IAttachmentHolder newHolder, AttachmentType<T> type, Object value, @Nullable RegistryAccess access, boolean isDeath) {
        if (value != null && (!isDeath || type.isCopyOnDeath())) {
            IAttachmentCopyHandler<T> copyHandler = type.copyHandler();
            if (copyHandler != null) {
                T copied = copyHandler.copy((T) value, newHolder, access);
                if (copied != null) {
                    target.setData(type, copied);
                }
            } else if (type.isSerializable()) {
                IAttachmentSerializer<Tag, T> serializer = type.serializer();
                Tag encoded = serializer.write((T) value, access);
                if (encoded != null) {
                    T copied = serializer.read(newHolder, encoded, access);
                    if (copied != null) {
                        target.setData(type, copied);
                    }
                }
            }
        }
    }

    public <T> void syncSingle(IAttachmentHolder holder, AttachmentType<T> type) {
        AttachmentSyncHandler<T> handler = type.syncHandler();
        if (handler != null && holder instanceof Entity entity && entity.level() instanceof ServerLevel level) {
            ResourceLocation id = LyraCompatRegistries.ATTACHMENT_TYPES.getKey(type);
            if (id != null && hasData(type)) {
                T value = getData(holder, type);
                byte[] bytes = encodeSync(handler, value, false, entity.level().registryAccess());
                Object tracked = ((ChunkMapTrackingAccessor) level.getChunkSource().chunkMap).lyra$getTrackedEntities().get(entity.getId());
                if (tracked instanceof TrackedEntityPlayersAccessor tracker) {
                    for (ServerPlayerConnection connection : tracker.lyra$getTrackingPlayers()) {
                        ServerPlayer recipient = connection.getPlayer();
                        if (recipient != entity && handler.sendToPlayer(holder, recipient)) {
                            LyraNetwork.sendEntityAttachmentToPlayer(recipient, entity.getId(), id, false, bytes);
                        }
                    }
                }
                if (entity instanceof ServerPlayer self && handler.sendToPlayer(holder, self)) {
                    LyraNetwork.sendEntityAttachmentToPlayer(self, entity.getId(), id, false, bytes);
                }
            }
        }
    }

    public void syncAll(IAttachmentHolder holder, ServerPlayer recipient) {
        if (attachments != null && holder instanceof Entity entity && !entity.level().isClientSide()) {
            for (Map.Entry<AttachmentType<?>, Object> entry : attachments.entrySet()) {
                syncInitialEntry(entity, recipient, entry.getKey(), entry.getValue());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private <T> void syncInitialEntry(Entity entity, ServerPlayer recipient, AttachmentType<T> type, Object value) {
        AttachmentSyncHandler<T> handler = type.syncHandler();
        if (handler != null && value != null && handler.sendToPlayer(entity, recipient)) {
            ResourceLocation id = LyraCompatRegistries.ATTACHMENT_TYPES.getKey(type);
            if (id != null) {
                byte[] bytes = encodeSync(handler, (T) value, true, entity.level().registryAccess());
                LyraNetwork.sendEntityAttachmentToPlayer(recipient, entity.getId(), id, true, bytes);
            }
        }
    }

    public static <T> byte[] encodeSync(AttachmentSyncHandler<T> handler, T value, boolean initialSync, @Nullable RegistryAccess access) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        try {
            handler.write(buf, value, initialSync);
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }

    public static void handleClientSync(IAttachmentHolder holder, ResourceLocation attachmentId, boolean initialSync, byte[] data, @Nullable RegistryAccess access) {
        AttachmentType<?> type = LyraCompatRegistries.ATTACHMENT_TYPES.get(attachmentId);
        if (type != null) {
            applyClientSync(holder, type, data, access);
        }
    }

    private static <T> void applyClientSync(IAttachmentHolder holder, AttachmentType<T> type, byte[] data, @Nullable RegistryAccess access) {
        AttachmentSyncHandler<T> handler = type.syncHandler();
        if (handler != null) {
            T previous = holder.getExistingData(type).orElse(null);
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data), access);
            T updated;
            try {
                updated = handler.read(holder, buf, previous);
            } finally {
                buf.release();
            }
            if (updated != null) {
                holder.setData(type, updated);
            } else {
                holder.removeData(type);
            }
        }
    }
}
