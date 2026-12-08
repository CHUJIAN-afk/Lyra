package first.lyra.compat.component;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** 物品属性修饰器集合，对齐 1.21.1 ItemAttributeModifiers 并兼容 1.20.1 Multimap。 */
public final class ItemAttributeModifiers {

    public static final ItemAttributeModifiers EMPTY = new ItemAttributeModifiers(Collections.emptyList(), true);

    private final List<Entry> modifiers;
    private final boolean showInTooltip;

    public ItemAttributeModifiers(List<Entry> modifiers, boolean showInTooltip) {
        this.modifiers = modifiers.isEmpty() ? Collections.emptyList() : List.copyOf(modifiers);
        this.showInTooltip = showInTooltip;
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<Entry> modifiers() {
        return modifiers;
    }

    public boolean showInTooltip() {
        return showInTooltip;
    }

    public boolean isEmpty() {
        return modifiers.isEmpty();
    }

    public ItemAttributeModifiers withModifierAdded(Holder<Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
        return withModifierAdded(attribute::value, modifier, slot);
    }

    public ItemAttributeModifiers withModifierAdded(Supplier<? extends Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
        List<Entry> next = new ArrayList<>(modifiers.size() + 1);
        for (Entry existing : modifiers) {
            if (!(existing.modifier().getId().equals(modifier.getId()) && existing.attribute().get() == attribute.get())) {
                next.add(existing);
            }
        }
        next.add(new Entry(attribute, modifier, slot));
        return new ItemAttributeModifiers(next, showInTooltip);
    }

    public ItemAttributeModifiers withModifierAdded(Attribute attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
        return withModifierAdded(() -> attribute, modifier, slot);
    }

    public void forEach(EquipmentSlot slot, BiConsumer<Attribute, AttributeModifier> consumer) {
        for (Entry entry : modifiers) {
            if (entry.slot().test(slot)) {
                Attribute attribute = entry.attribute().get();
                if (attribute != null) {
                    consumer.accept(attribute, entry.modifier());
                }
            }
        }
    }

    public Multimap<Attribute, AttributeModifier> toMultimap(EquipmentSlot slot) {
        ImmutableMultimap.Builder<Attribute, AttributeModifier> builder = ImmutableMultimap.builder();
        forEach(slot, builder::put);
        return builder.build();
    }

    public record Entry(Supplier<? extends Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
    }

    public static final class Builder {

        private final List<Entry> entries = new ArrayList<>();

        public Builder add(Holder<Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
            entries.add(new Entry(attribute::value, modifier, slot));
            return this;
        }

        public Builder add(Supplier<? extends Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
            entries.add(new Entry(attribute, modifier, slot));
            return this;
        }

        public Builder add(Attribute attribute, AttributeModifier modifier, EquipmentSlotGroup slot) {
            entries.add(new Entry(() -> attribute, modifier, slot));
            return this;
        }

        public ItemAttributeModifiers build() {
            return entries.isEmpty() ? EMPTY : new ItemAttributeModifiers(entries, true);
        }
    }
}
