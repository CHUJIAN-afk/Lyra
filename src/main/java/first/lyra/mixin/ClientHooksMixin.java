package first.lyra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Either;
import first.lyra.client.tooltip.RarityTextRenderer;
import first.lyra.client.tooltip.RarityTextRenderers;
import first.lyra.client.tooltip.RarityTextTooltip;
import first.lyra.common.dataComponent.LyraRarity;
import first.lyra.register.LyraDataComponentRegister;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

@Mixin(value = ClientHooks.class, remap = false)
public class ClientHooksMixin {
    @WrapOperation(method = "gatherTooltipComponentsFromElements", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;map(Ljava/util/function/Function;)Ljava/util/stream/Stream;"))
    private static Stream<ClientTooltipComponent> renderName(Stream<Either<FormattedText, TooltipComponent>> stream,
            Function<Either<FormattedText, TooltipComponent>, ClientTooltipComponent> mapper,
            Operation<Stream<ClientTooltipComponent>> original, @Local RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        LyraRarity rarity = stack.get(LyraDataComponentRegister.RARITY);
        RarityTextRenderer renderer = lyra$findRenderer(event, rarity);
        if (renderer != null) {
            Either<FormattedText, TooltipComponent> title = event.getTooltipElements().getFirst();
            Function<Either<FormattedText, TooltipComponent>, ClientTooltipComponent> vanilla = mapper;
            mapper = element -> {
                ClientTooltipComponent line = vanilla.apply(element);
                return element == title ? lyra$withRenderer(line, stack, rarity, renderer) : line;
            };
        }
        return original.call(stream, mapper);
    }

    @WrapOperation(method = "gatherTooltipComponentsFromElements", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;flatMap(Ljava/util/function/Function;)Ljava/util/stream/Stream;"))
    private static Stream<ClientTooltipComponent> renderWrappedName(Stream<Either<FormattedText, TooltipComponent>> stream,
            Function<Either<FormattedText, TooltipComponent>, Stream<ClientTooltipComponent>> mapper,
            Operation<Stream<ClientTooltipComponent>> original, @Local RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        LyraRarity rarity = stack.get(LyraDataComponentRegister.RARITY);
        RarityTextRenderer renderer = lyra$findRenderer(event, rarity);
        if (renderer != null) {
            Either<FormattedText, TooltipComponent> title = event.getTooltipElements().getFirst();
            Function<Either<FormattedText, TooltipComponent>, Stream<ClientTooltipComponent>> vanilla = mapper;
            mapper = element -> {
                Stream<ClientTooltipComponent> lines = vanilla.apply(element);
                return element == title ? lines.map(line -> lyra$withRenderer(line, stack, rarity, renderer)) : lines;
            };
        }
        return original.call(stream, mapper);
    }

    @Unique
    @Nullable
    private static RarityTextRenderer lyra$findRenderer(RenderTooltipEvent.GatherComponents event, @Nullable LyraRarity rarity) {
        if (rarity != null && rarity.textEffect().isPresent()) {
            RarityTextRenderer renderer = RarityTextRenderers.get(rarity.textEffect().get());
            List<Either<FormattedText, TooltipComponent>> elements = event.getTooltipElements();
            if (renderer != null && !elements.isEmpty() && elements.getFirst().left()
                    .filter(text -> text.getString().equals(event.getItemStack().getHoverName().getString())).isPresent()) {
                return renderer;
            }
        }
        return null;
    }

    @Unique
    private static ClientTooltipComponent lyra$withRenderer(ClientTooltipComponent line, ItemStack stack, LyraRarity rarity,
            RarityTextRenderer renderer) {
        if (line instanceof ClientTextTooltipAccessor text) {
            return new RarityTextTooltip(text.lyra$getText(), stack, rarity, renderer);
        }
        return line;
    }
}
