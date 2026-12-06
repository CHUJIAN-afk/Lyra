package first.lyra.client.tooltip;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

public final class RarityTextTooltip extends ClientTextTooltip {
    private final FormattedCharSequence text;
    private final ItemStack stack;
    private final ResourceLocation rarityId;

    public RarityTextTooltip(FormattedCharSequence text, ItemStack stack, ResourceLocation rarityId) {
        super(text);
        this.text = text;
        this.stack = stack;
        this.rarityId = rarityId;
    }

    @Override
    public void renderText(@NotNull Font font, int x, int y, @NotNull Matrix4f matrix, MultiBufferSource.@NotNull BufferSource buffers) {
        RarityTextRenderer renderer = RarityTextRenderers.get(rarityId);
        Minecraft minecraft = Minecraft.getInstance();
        double time = minecraft.level == null ? Util.getMillis() / 50.0 : minecraft.level.getGameTime() + (double) minecraft.getTimer().getGameTimeDeltaPartialTick(true);
        renderer.render(new RarityTextRenderer.Context(stack, font, text, x, y, matrix, buffers, time));
    }
}
