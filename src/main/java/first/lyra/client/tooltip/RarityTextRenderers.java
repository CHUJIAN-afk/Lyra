package first.lyra.client.tooltip;

import first.lyra.common.dataComponent.LyraRarity;
import first.lyra.register.LyraRegistries;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@OnlyIn(Dist.CLIENT)
public final class RarityTextRenderers {

    private static final ConcurrentMap<LyraRarity, RarityTextRenderer> renderers = new ConcurrentHashMap<>();

    public static void register(LyraRarity rarity, RarityTextRenderer renderer) {
        ResourceLocation id = LyraRegistries.RARITIES.getKey(rarity);
        if (id == null) {
            throw new IllegalArgumentException("Cannot bind a renderer to an unregistered Lyra rarity");
        }
        if (renderers.putIfAbsent(rarity, renderer) != null) {
            throw new IllegalStateException("Duplicate rarity text renderer: " + id);
        }
    }

    public static void register(LyraRarity rarity, int argb) {
        TextColor color = TextColor.fromRgb(argb & 0xFFFFFF);
        register(rarity, new RarityTextRenderer() {
            @Override
            public TextColor nameColor(ItemStack stack, double time) {
                return color;
            }

            @Override
            public void render(Context context) {
                context.draw(0, 0, argb, true);
            }
        });
    }

    public static RarityTextRenderer get(ResourceLocation id) {
        LyraRarity rarity = LyraRegistries.RARITIES.get(id);
        if (rarity == null) {
            throw new IllegalStateException("Unregistered Lyra rarity: " + id);
        }
        RarityTextRenderer renderer = renderers.get(rarity);
        if (renderer == null) {
            throw new IllegalStateException("Missing rarity text renderer for " + id);
        }
        return renderer;
    }

    @Nullable
    public static TextColor nameColor(ResourceLocation id, ItemStack stack) {
        LyraRarity rarity = LyraRegistries.RARITIES.get(id);
        RarityTextRenderer renderer = rarity == null ? null : renderers.get(rarity);
        return renderer == null ? null : renderer.nameColor(stack, time());
    }

    public static void clearForTest() {
        renderers.clear();
    }

    static double time() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null || minecraft.level == null ? Util.getMillis() / 50.0 : minecraft.level.getGameTime() + (double) minecraft.getPartialTick();
    }
}
