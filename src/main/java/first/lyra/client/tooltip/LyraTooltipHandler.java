package first.lyra.client.tooltip;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public final class LyraTooltipHandler {

    private static final List<TooltipProvider> providers = new ArrayList<>();

    public static void register(TooltipProvider tooltipProvider) {
        providers.add(tooltipProvider);
        Collections.sort(providers);
    }

    public static void clearForTest() {
        providers.clear();
    }

    public static List<Component> collect(ItemStack itemStack, Player player) {
        List<Component> result = new ArrayList<>();
        for (TooltipProvider provider : providers) {
            List<Component> tooltip = provider.function().apply(itemStack, player);
            if (!tooltip.isEmpty()) {
                result.addAll(tooltip);
            }
        }
        return result;
    }

    public static void handler(ItemTooltipEvent event) {
        List<Component> extra = collect(event.getItemStack(), event.getEntity());
        if (!extra.isEmpty()) {
            event.getToolTip().addAll(extra);
        }
    }
}
