package first.lyra.mixin.compat;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import first.lyra.compat.component.DataComponents;
import first.lyra.compat.component.ILyraItemStackExtension;
import first.lyra.compat.component.ItemAttributeModifiers;
import first.lyra.compat.component.ItemComponentStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackComponentMixin implements ILyraItemStackExtension {

    @Shadow
    public abstract Item getItem();

    @Shadow
    public abstract boolean isEmpty();

    @Shadow
    @Nullable
    private CompoundTag tag;

    @Unique
    private @Nullable ItemComponentStorage lyra$components;

    @Override
    public @Nullable ItemComponentStorage lyra$getComponentStorageOrNull() {
        return lyra$components;
    }

    @Inject(method = "isSameItemSameTags", at = @At("RETURN"), cancellable = true)
    private static void lyra$compareNetworkComponents(ItemStack left, ItemStack right, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && !ItemComponentStorage.sameNetworkPatch(left.lyra$getComponentStorageOrNull(), right.lyra$getComponentStorageOrNull())) {
            cir.setReturnValue(false);
        }
    }

    public boolean areShareTagsEqual(ItemStack other) {
        ItemStack self = (ItemStack) (Object) this;
        return java.util.Objects.equals(self.getShareTag(), other.getShareTag())
                && ItemComponentStorage.sameNetworkPatch(lyra$components, other.lyra$getComponentStorageOrNull());
    }

    @Override
    public ItemComponentStorage lyra$getComponentStorage() {
        if (lyra$components == null) {
            lyra$components = new ItemComponentStorage(
                    () -> getItem().components(),
                    () -> tag,
                    newTag -> tag = newTag
            );
        }
        return lyra$components;
    }

    @Inject(method = "setTag", at = @At("TAIL"))
    private void lyra$onSetTag(@Nullable CompoundTag compoundTag, CallbackInfo ci) {
        if (lyra$components != null) {
            lyra$components.markDirty();
        }
    }

    @Inject(method = "copy", at = @At("RETURN"))
    private void lyra$onCopy(CallbackInfoReturnable<ItemStack> cir) {
        ItemStack copied = cir.getReturnValue();
        if (lyra$components != null && !copied.isEmpty()) {
            lyra$components.copyTo(copied.lyra$getComponentStorage());
        }
    }

    @Inject(method = "isDamageableItem", at = @At("HEAD"), cancellable = true)
    private void lyra$checkUnbreakable(CallbackInfoReturnable<Boolean> cir) {
        if (!isEmpty() && has(DataComponents.UNBREAKABLE)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "getAttributeModifiers", at = @At("RETURN"), cancellable = true)
    private void lyra$applyAttributeComponent(EquipmentSlot slot, CallbackInfoReturnable<Multimap<Attribute, AttributeModifier>> cir) {
        if (!isEmpty()) {
            ItemAttributeModifiers mods = get(DataComponents.ATTRIBUTE_MODIFIERS);
            if (mods != null && !mods.isEmpty()) {
                Multimap<Attribute, AttributeModifier> base = cir.getReturnValue();
                ImmutableMultimap.Builder<Attribute, AttributeModifier> merged = ImmutableMultimap.builder();
                merged.putAll(base);
                mods.forEach(slot, (attribute, modifier) -> {
                    boolean duplicate = false;
                    for (AttributeModifier existing : base.get(attribute)) {
                        if (existing.getId().equals(modifier.getId())) {
                            duplicate = true;
                            break;
                        }
                    }
                    if (!duplicate) {
                        merged.put(attribute, modifier);
                    }
                });
                cir.setReturnValue(merged.build());
            }
        }
    }
}
