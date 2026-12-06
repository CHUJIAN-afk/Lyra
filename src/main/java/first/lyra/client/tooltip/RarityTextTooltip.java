package first.lyra.client.tooltip;

import first.lyra.common.dataComponent.LyraRarity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

public final class RarityTextTooltip extends ClientTextTooltip {
    private final FormattedCharSequence text;
    private final ItemStack stack;
    private final LyraRarity rarity;
    private final RarityTextRenderer renderer;

    public RarityTextTooltip(FormattedCharSequence text, ItemStack stack, LyraRarity rarity, RarityTextRenderer renderer) {
        super(text);
        this.text = text;
        this.stack = stack;
        this.rarity = rarity;
        this.renderer = renderer;
    }

    @Override
    public void renderText(@NotNull Font font, int x, int y, @NotNull Matrix4f matrix, MultiBufferSource.@NotNull BufferSource buffers) {
        renderer.render(new RarityTextRenderer.Context(stack, font, text, x, y, matrix, buffers, rarity.color(), RarityTextRenderers.time()));
    }
}
