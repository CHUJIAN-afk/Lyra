package first.lyra.compat.component;

import com.mojang.serialization.Codec;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** 物品附魔集合组件，对齐 1.21.1 ItemEnchantments 常用接口。 */
public final class ItemEnchantments {

    public static final ItemEnchantments EMPTY = new ItemEnchantments(Collections.emptyMap());

    public static final Codec<ItemEnchantments> CODEC = Codec.unboundedMap(BuiltInRegistries.ENCHANTMENT.byNameCodec(), Codec.INT)
            .xmap(ItemEnchantments::new, e -> e.enchantments);

    private final Map<Enchantment, Integer> enchantments;

    public ItemEnchantments(Map<Enchantment, Integer> enchantments) {
        this.enchantments = enchantments.isEmpty() ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(enchantments));
    }

    public int getLevel(Enchantment enchantment) {
        return enchantments.getOrDefault(enchantment, 0);
    }

    public boolean isEmpty() {
        return enchantments.isEmpty();
    }

    public Map<Enchantment, Integer> asMap() {
        return enchantments;
    }
}
