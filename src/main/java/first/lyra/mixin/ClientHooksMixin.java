package first.lyra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Either;
import first.lyra.client.tooltip.RarityTextTooltip;
import first.lyra.register.LyraDataComponentRegister;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.RenderTooltipEvent;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

@OnlyIn(Dist.CLIENT)
@Mixin(value = ForgeHooksClient.class, remap = false)
public class ClientHooksMixin {

    @WrapOperation(method = "gatherTooltipComponentsFromElements", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;map(Ljava/util/function/Function;)Ljava/util/stream/Stream;"))
    private static Stream<ClientTooltipComponent> renderName(Stream<Either<FormattedText, TooltipComponent>> stream, Function<Either<FormattedText, TooltipComponent>, ClientTooltipComponent> mapper, Operation<Stream<ClientTooltipComponent>> original, @Local RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        ResourceLocation rarityId = stack.get(LyraDataComponentRegister.RARITY);
        Either<FormattedText, TooltipComponent> title = lyra$findTitle(event, rarityId);
        if (title != null) {
            Function<Either<FormattedText, TooltipComponent>, ClientTooltipComponent> vanilla = mapper;
            mapper = element -> {
                ClientTooltipComponent line = vanilla.apply(element);
                return element == title ? lyra$withRenderer(line, stack, rarityId) : line;
            };
        }
        return original.call(stream, mapper);
    }

    @WrapOperation(method = "gatherTooltipComponentsFromElements", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;flatMap(Ljava/util/function/Function;)Ljava/util/stream/Stream;"))
    private static Stream<ClientTooltipComponent> renderWrappedName(Stream<Either<FormattedText, TooltipComponent>> stream, Function<Either<FormattedText, TooltipComponent>, Stream<ClientTooltipComponent>> mapper, Operation<Stream<ClientTooltipComponent>> original, @Local RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        ResourceLocation rarityId = stack.get(LyraDataComponentRegister.RARITY);
        Either<FormattedText, TooltipComponent> title = lyra$findTitle(event, rarityId);
        if (title != null) {
            Function<Either<FormattedText, TooltipComponent>, Stream<ClientTooltipComponent>> vanilla = mapper;
            mapper = element -> {
                Stream<ClientTooltipComponent> lines = vanilla.apply(element);
                return element == title ? lines.map(line -> lyra$withRenderer(line, stack, rarityId)) : lines;
            };
        }
        return original.call(stream, mapper);
    }

    @Unique
    @Nullable
    private static Either<FormattedText, TooltipComponent> lyra$findTitle(RenderTooltipEvent.GatherComponents event, @Nullable ResourceLocation rarityId) {
        List<Either<FormattedText, TooltipComponent>> elements = event.getTooltipElements();
        if (rarityId != null && !elements.isEmpty()) {
            Either<FormattedText, TooltipComponent> title = elements.get(0);
            if (title.left().filter(text -> text.getString().equals(event.getItemStack().getHoverName().getString())).isPresent()) {
                return title;
            }
        }
        return null;
    }

    @Unique
    private static ClientTooltipComponent lyra$withRenderer(ClientTooltipComponent line, ItemStack stack, ResourceLocation rarityId) {
        if (line instanceof ClientTextTooltipAccessor text) {
            return new RarityTextTooltip(text.lyra$getText(), stack, rarityId);
        }
        return line;
    }
}
