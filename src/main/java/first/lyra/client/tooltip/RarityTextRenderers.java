package first.lyra.client.tooltip;

import first.lyra.common.dataComponent.LyraRarity;
import first.lyra.register.LyraRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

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
}
