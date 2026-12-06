package first.lyra.mixin;

import first.lyra.common.dataComponent.LyraRarity;
import first.lyra.register.LyraDataComponentRegister;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class ItemStackMixin {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
    private void applyRarityColor(CallbackInfoReturnable<Component> cir) {
        ItemStack stack = (ItemStack) (Object) this;
        LyraRarity rarity = stack.get(LyraDataComponentRegister.RARITY);
        if (rarity != null) {
            cir.setReturnValue(cir.getReturnValue().copy().withColor(rarity.color() & 0xFFFFFF));
        }
    }
}
