package first.lyra.client.tooltip;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class RarityTextTooltip extends ClientTextTooltip {
    private final FormattedCharSequence text;
    private final ItemStack stack;
    private final Identifier rarityId;

    public RarityTextTooltip(FormattedCharSequence text, ItemStack stack, Identifier rarityId) {
        super(text);
        this.text = text;
        this.stack = stack;
        this.rarityId = rarityId;
    }

    @Override
    public void extractText(@NotNull GuiGraphicsExtractor graphics, @NotNull Font font, int x, int y) {
        RarityTextRenderer renderer = RarityTextRenderers.get(rarityId);
        renderer.render(new RarityTextRenderer.Context(stack, font, text, x, y, graphics, RarityTextRenderers.time()));
    }
}
