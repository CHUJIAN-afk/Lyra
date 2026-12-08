package first.lyra.mixin.compat;

import first.lyra.compat.attachment.AttachmentStorage;
import first.lyra.compat.attachment.IAttachmentHolder;
import first.lyra.compat.extension.ILyraEntityExtension;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityAttachmentMixin implements IAttachmentHolder, ILyraEntityExtension {

    @Shadow
    public abstract Level level();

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

    @Inject(method = "saveWithoutId", at = @At("RETURN"))
    private void lyra$saveAttachments(CompoundTag compound, CallbackInfoReturnable<CompoundTag> cir) {
        if (lyra$attachments != null && !lyra$attachments.isEmpty()) {
            CompoundTag encoded = lyra$attachments.serializeNBT(level() != null ? level().registryAccess() : null);
            if (encoded != null) {
                compound.put(AttachmentStorage.NBT_KEY, encoded);
            }
        }
    }

    @Inject(method = "load", at = @At("RETURN"))
    private void lyra$loadAttachments(CompoundTag compound, CallbackInfo ci) {
        if (compound.contains(AttachmentStorage.NBT_KEY, Tag.TAG_COMPOUND)) {
            lyra$getAttachments().deserializeNBT(
                    compound.getCompound(AttachmentStorage.NBT_KEY),
                    this,
                    level() != null ? level().registryAccess() : null
            );
        }
    }
}
