package first.lyra.common.builder;

import first.lyra.Lyra;
import first.lyra.compat.attribute.AttributeCompat;
import first.lyra.compat.component.DataComponents;
import first.lyra.compat.component.EquipmentSlotGroup;
import first.lyra.compat.component.ItemAttributeModifiers;
import first.lyra.compat.component.ItemEnchantments;
import first.lyra.compat.component.Unbreakable;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class AttributeArmorItemBuilder {

    private final ArmorMaterial material;
    private final ArmorItem.Type type;
    private final Item.Properties properties;
    private final ItemAttributeModifiers.Builder modifiers = ItemAttributeModifiers.builder();

    public AttributeArmorItemBuilder(ArmorMaterial material, ArmorItem.Type type) {
        this.material = material;
        this.type = type;
        this.properties = new Item.Properties().durability(-1)
                .component(DataComponents.UNBREAKABLE, new Unbreakable(true))
                .component(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
    }

    public AttributeArmorItemBuilder(Holder<ArmorMaterial> material, ArmorItem.Type type) {
        this(material.value(), type);
    }

    public static AttributeArmorItemBuilder builder(ArmorMaterial material, ArmorItem.Type type) {
        return new AttributeArmorItemBuilder(material, type);
    }

    public static AttributeArmorItemBuilder builder(Holder<ArmorMaterial> material, ArmorItem.Type type) {
        return new AttributeArmorItemBuilder(material, type);
    }

    public AttributeArmorItemBuilder modifier(Holder<Attribute> attribute, AttributeModifier modifier) {
        modifiers.add(attribute, modifier, EquipmentSlotGroup.bySlot(type.getSlot()));
        return this;
    }

    public AttributeArmorItemBuilder modifier(Supplier<? extends Attribute> attribute, AttributeModifier modifier) {
        modifiers.add(attribute, modifier, EquipmentSlotGroup.bySlot(type.getSlot()));
        return this;
    }

    public AttributeArmorItemBuilder modifier(Attribute attribute, AttributeModifier modifier) {
        modifiers.add(attribute, modifier, EquipmentSlotGroup.bySlot(type.getSlot()));
        return this;
    }

    public AttributeArmorItemBuilder modifier(Holder<Attribute> attribute, double value, AttributeModifier.Operation operation) {
        return modifier(attribute, AttributeCompat.create(Lyra.rl("armor_" + type.getName()), value, operation));
    }

    public AttributeArmorItemBuilder modifier(Supplier<? extends Attribute> attribute, double value, AttributeModifier.Operation operation) {
        return modifier(attribute, AttributeCompat.create(Lyra.rl("armor_" + type.getName()), value, operation));
    }

    public AttributeArmorItemBuilder modifier(Attribute attribute, double value, AttributeModifier.Operation operation) {
        return modifier(attribute, AttributeCompat.create(Lyra.rl("armor_" + type.getName()), value, operation));
    }

    public AttributeArmorItemBuilder properties(Consumer<Item.Properties> customizer) {
        customizer.accept(properties);
        return this;
    }

    public ArmorItem build() {
        return new ArmorItem(material, type, properties.attributes(modifiers.build()));
    }
}
