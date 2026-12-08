package first.lyra.client.tooltip;

import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@OnlyIn(Dist.CLIENT)
@FunctionalInterface
public interface RarityTextRenderer {
    void render(Context context);

    @Nullable
    default TextColor nameColor(ItemStack stack, double time) {
        return null;
    }

    // time 以游戏刻为单位，包含当前帧的插值。
    @OnlyIn(Dist.CLIENT)
    record Context(ItemStack stack, Font font, FormattedCharSequence text, int x, int y, Matrix4f matrix, MultiBufferSource.BufferSource buffers, double time) {
        public void draw(float offsetX, float offsetY, int argb, boolean shadow) {
            TextColor color = TextColor.fromRgb(argb & 0xFFFFFF);
            FormattedCharSequence tinted = sink -> text.accept((index, style, codePoint) -> sink.accept(index, style.withColor(color), codePoint));
            font.drawInBatch(tinted, x + offsetX, y + offsetY, argb, shadow, matrix, buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
    }
}
