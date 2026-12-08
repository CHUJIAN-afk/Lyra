package first.lyra.compat.attachment;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/** 附件持久化序列化器接口，对齐 NeoForge 1.21.1 IAttachmentSerializer。 */
public interface IAttachmentSerializer<T extends Tag, A> {

    A read(IAttachmentHolder holder, T tag, @Nullable RegistryAccess access);

    @Nullable T write(A attachment, @Nullable RegistryAccess access);
}
