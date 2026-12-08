package first.lyra.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import first.lyra.client.tooltip.RarityTextRenderers;
import first.lyra.register.LyraDataComponentRegister;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@OnlyIn(Dist.CLIENT)
@Mixin(ItemStack.class)
public class ItemStackMixin {
    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
    private void applyRarityColor(CallbackInfoReturnable<Component> cir) {
        if (RenderSystem.isOnRenderThread()) {
            ItemStack stack = (ItemStack) (Object) this;
            ResourceLocation rarityId = stack.get(LyraDataComponentRegister.RARITY);
            if (rarityId != null) {
                TextColor color = RarityTextRenderers.nameColor(rarityId, stack);
                if (color != null) {
                    Component name = cir.getReturnValue();
                    cir.setReturnValue(name.copy().setStyle(name.getStyle().withColor(color)));
                }
            }
        }
    }
}
