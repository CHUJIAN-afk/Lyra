package first.lyra.client.tooltip;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

@FunctionalInterface
public interface RarityTextRenderer {
    void render(Context context);

    @Nullable
    default TextColor nameColor(ItemStack stack, double time) {
        return null;
    }

    // time 以游戏刻为单位，包含当前帧的插值。
    record Context(ItemStack stack, Font font, FormattedCharSequence text, int x, int y, GuiGraphicsExtractor graphics, double time) {
        public void draw(float offsetX, float offsetY, int argb, boolean shadow) {
            TextColor color = TextColor.fromRgb(argb & 0xFFFFFF);
            FormattedCharSequence tinted = sink -> text.accept((index, style, codePoint) -> sink.accept(index, style.withColor(color), codePoint));
            graphics.pose().pushMatrix();
            graphics.pose().translate(offsetX, offsetY);
            graphics.text(font, tinted, x, y, argb, shadow);
            graphics.pose().popMatrix();
        }
    }
}
