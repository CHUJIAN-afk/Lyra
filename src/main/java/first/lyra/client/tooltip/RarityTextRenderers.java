package first.lyra.client.tooltip;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class RarityTextRenderers {
    private static final ConcurrentMap<ResourceLocation, RarityTextRenderer> renderers = new ConcurrentHashMap<>();

    public static void register(ResourceLocation id, RarityTextRenderer renderer) {
        if (renderers.putIfAbsent(id, renderer) != null) {
            throw new IllegalStateException("Duplicate rarity text renderer: " + id);
        }
    }

    @Nullable
    public static RarityTextRenderer get(ResourceLocation id) {
        return renderers.get(id);
    }

    public static int color(ResourceLocation id, int fallback) {
        RarityTextRenderer renderer = get(id);
        if (renderer != null) {
            return renderer.color(fallback, time());
        }
        return fallback;
    }

    static double time() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            return minecraft.level.getGameTime() + (double) minecraft.getTimer().getGameTimeDeltaPartialTick(true);
        }
        return Util.getMillis() / 50.0;
    }
}
