package first.lyra.compat.attachment;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Supplier;

/** 数据附件宿主接口，通过 Mixin 注入到 Entity、Level、BlockEntity、ChunkAccess。 */
public interface IAttachmentHolder {

    default <T> boolean hasData(AttachmentType<T> type) {
        return lyra$getAttachments().hasData(type);
    }

    default <T> boolean hasData(Supplier<? extends AttachmentType<T>> type) {
        return hasData(type.get());
    }

    default <T> T getData(AttachmentType<T> type) {
        return lyra$getAttachments().getData(this, type);
    }

    default <T> T getData(Supplier<? extends AttachmentType<T>> type) {
        return getData(type.get());
    }

    default <T> Optional<T> getExistingData(AttachmentType<T> type) {
        return lyra$getAttachments().getExistingData(type);
    }

    default <T> Optional<T> getExistingData(Supplier<? extends AttachmentType<T>> type) {
        return getExistingData(type.get());
    }

    default <T> @Nullable T setData(AttachmentType<T> type, T data) {
        T previous = lyra$getAttachments().setData(type, data);
        if (type.isSerializable()) {
            lyra$markAttachmentDirty();
        }
        return previous;
    }

    default <T> @Nullable T setData(Supplier<? extends AttachmentType<T>> type, T data) {
        return setData(type.get(), data);
    }

    default <T> @Nullable T removeData(AttachmentType<T> type) {
        T previous = lyra$getAttachments().removeData(type);
        if (previous != null && type.isSerializable()) {
            lyra$markAttachmentDirty();
        }
        return previous;
    }

    default <T> @Nullable T removeData(Supplier<? extends AttachmentType<T>> type) {
        return removeData(type.get());
    }

    default <T> void syncData(AttachmentType<T> type) {
        lyra$getAttachments().syncSingle(this, type);
    }

    default <T> void syncData(Supplier<? extends AttachmentType<T>> type) {
        syncData(type.get());
    }

    default void lyra$markAttachmentDirty() {
        if (this instanceof BlockEntity blockEntity) {
            blockEntity.setChanged();
        } else if (this instanceof ChunkAccess chunk) {
            chunk.setUnsaved(true);
        }
    }

    default boolean hasAttachments() {
        AttachmentStorage storage = lyra$getAttachmentsOrNull();
        return storage != null && !storage.isEmpty();
    }

    default AttachmentStorage lyra$getAttachments() {
        throw new UnsupportedOperationException("Implemented via Mixin");
    }

    default @Nullable AttachmentStorage lyra$getAttachmentsOrNull() {
        throw new UnsupportedOperationException("Implemented via Mixin");
    }
}
