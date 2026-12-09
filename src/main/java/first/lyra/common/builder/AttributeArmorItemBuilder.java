package first.lyra.common.builder;

import first.lyra.Lyra;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;

import java.util.function.Consumer;

public class AttributeArmorItemBuilder {

    private final ArmorMaterial material;
    private final ArmorType type;
    private final ItemAttributeModifiers.Builder modifiers = ItemAttributeModifiers.builder();
    private Consumer<Item.Properties> customizer = properties -> {
    };

    public AttributeArmorItemBuilder(ArmorMaterial material, ArmorType type) {
        this.material = material;
        this.type = type;
    }

    public static AttributeArmorItemBuilder builder(ArmorMaterial material, ArmorType type) {
        return new AttributeArmorItemBuilder(material, type);
    }

    public AttributeArmorItemBuilder modifier(Holder<Attribute> attribute, AttributeModifier modifier) {
        modifiers.add(attribute, modifier, EquipmentSlotGroup.bySlot(type.getSlot()));
        return this;
    }

    public AttributeArmorItemBuilder modifier(Holder<Attribute> attribute, double value, AttributeModifier.Operation operation) {
        return modifier(attribute, new AttributeModifier(Lyra.rl("armor_" + type.getName()), value, operation));
    }

    public AttributeArmorItemBuilder properties(Consumer<Item.Properties> customizer) {
        this.customizer = this.customizer.andThen(customizer);
        return this;
    }

    /** 无参构建时需在 properties 中设置物品注册键。 */
    public Item build() {
        return build(new Item.Properties());
    }

    public Item build(Item.Properties properties) {
        properties.humanoidArmor(material, type)
                .component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
                .component(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        customizer.accept(properties);
        ItemAttributeModifiers attributes = modifiers.build();
        if (!attributes.modifiers().isEmpty()) {
            properties.attributes(attributes);
        }
        return new Item(properties);
    }
}
