package first.lyra.mixin.compat;

import first.lyra.compat.attachment.AttachmentStorage;
import first.lyra.compat.attachment.IAttachmentHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEntity.class)
public abstract class BlockEntityAttachmentMixin implements IAttachmentHolder {

    @Shadow
    @Nullable
    protected Level level;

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

    @Inject(method = "saveAdditional", at = @At("RETURN"))
    private void lyra$saveAttachments(CompoundTag tag, CallbackInfo ci) {
        if (lyra$attachments != null && !lyra$attachments.isEmpty()) {
            CompoundTag encoded = lyra$attachments.serializeNBT(level != null ? level.registryAccess() : null);
            if (encoded != null) {
                tag.put(AttachmentStorage.NBT_KEY, encoded);
            }
        }
    }

    @Inject(method = "load", at = @At("RETURN"))
    private void lyra$loadAttachments(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains(AttachmentStorage.NBT_KEY, Tag.TAG_COMPOUND)) {
            lyra$getAttachments().deserializeNBT(
                    tag.getCompound(AttachmentStorage.NBT_KEY),
                    this,
                    level != null ? level.registryAccess() : null
            );
        }
    }
}
