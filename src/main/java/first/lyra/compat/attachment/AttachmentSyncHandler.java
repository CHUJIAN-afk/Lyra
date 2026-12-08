package first.lyra.compat.attachment;

import first.lyra.compat.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** 附件网络同步处理器，对齐 NeoForge 1.21.1 AttachmentSyncHandler。 */
public interface AttachmentSyncHandler<T> {

    void write(@NotNull RegistryFriendlyByteBuf buf, T attachment, boolean initialSync);

    @Nullable T read(@NotNull IAttachmentHolder holder, @NotNull RegistryFriendlyByteBuf buf, @Nullable T previousValue);

    default boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer to) {
        return true;
    }
}
