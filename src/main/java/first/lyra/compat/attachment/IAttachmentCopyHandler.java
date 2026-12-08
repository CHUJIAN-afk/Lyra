package first.lyra.compat.attachment;

import net.minecraft.core.RegistryAccess;
import org.jetbrains.annotations.Nullable;

/** 附件跨死亡或克隆时的自定义复制处理器。 */
@FunctionalInterface
public interface IAttachmentCopyHandler<T> {

    @Nullable T copy(T attachment, IAttachmentHolder holder, @Nullable RegistryAccess access);
}
