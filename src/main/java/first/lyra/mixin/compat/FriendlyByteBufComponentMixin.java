package first.lyra.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import first.lyra.compat.component.ItemComponentStorage;
import first.lyra.compat.network.LyraNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FriendlyByteBuf.class)
public abstract class FriendlyByteBufComponentMixin {

    @Unique private static final String LYRA_NETWORK_PATCH = "lyra:network_components";
    @Unique private static final String LYRA_SHARE_TAG = "lyra:original_share_tag";

    @WrapOperation(method = "writeItemStack", remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/network/FriendlyByteBuf;writeNbt(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/network/FriendlyByteBuf;"))
    private FriendlyByteBuf lyra$writeComponentPatch(FriendlyByteBuf buffer, @Nullable CompoundTag tag,
                                                      Operation<FriendlyByteBuf> original, @Local(argsOnly = true) ItemStack stack) {
        ItemComponentStorage storage = stack.lyra$getComponentStorageOrNull();
        CompoundTag patch = storage == null ? null : storage.encodeNetworkPatch(LyraNetwork.itemRegistryAccess(buffer));
        if (patch != null || (tag != null && tag.contains(LYRA_NETWORK_PATCH))) {
            CompoundTag envelope = new CompoundTag();
            envelope.put(LYRA_NETWORK_PATCH, patch != null ? patch : new CompoundTag());
            if (tag != null) {
                envelope.put(LYRA_SHARE_TAG, tag);
            }
            tag = envelope;
        }
        return original.call(buffer, tag);
    }

    @WrapOperation(method = "readItem", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/item/ItemStack;readShareTag(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void lyra$readComponentPatch(ItemStack stack, @Nullable CompoundTag tag, Operation<Void> original) {
        if (tag != null && tag.contains(LYRA_NETWORK_PATCH, Tag.TAG_COMPOUND)) {
            original.call(stack, tag.contains(LYRA_SHARE_TAG, Tag.TAG_COMPOUND) ? tag.getCompound(LYRA_SHARE_TAG) : null);
            CompoundTag patch = tag.getCompound(LYRA_NETWORK_PATCH);
            if (!patch.isEmpty()) {
                stack.lyra$getComponentStorage().readNetworkPatch(patch, LyraNetwork.itemRegistryAccess((FriendlyByteBuf) (Object) this));
            }
        } else {
            original.call(stack, tag);
        }
    }
}
