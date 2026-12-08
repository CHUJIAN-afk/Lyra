package first.lyra.mixin.compat;

import first.lyra.compat.attachment.AttachmentStorage;
import first.lyra.compat.attachment.IAttachmentHolder;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkAccess.class)
public abstract class ChunkAccessAttachmentMixin implements IAttachmentHolder {

    @Unique
    private @Nullable AttachmentStorage lyra$attachments;

    @Override
    public AttachmentStorage lyra$getAttachments() {
        if (lyra$attachments == null) {
            lyra$attachments = new AttachmentStorage();
        }
        return lyra$attachments;
    }

    @Override
    public @Nullable AttachmentStorage lyra$getAttachmentsOrNull() {
        return lyra$attachments;
    }
}
