package first.lyra.compat.component;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlot;
import org.jetbrains.annotations.NotNull;

import java.util.function.Predicate;

/** 装备槽位分组枚举，对齐 1.21.1 EquipmentSlotGroup。 */
public enum EquipmentSlotGroup implements StringRepresentable {

    ANY("any", slot -> true),
    MAINHAND("mainhand", slot -> slot == EquipmentSlot.MAINHAND),
    OFFHAND("offhand", slot -> slot == EquipmentSlot.OFFHAND),
    HAND("hand", slot -> slot.getType() == EquipmentSlot.Type.HAND),
    FEET("feet", slot -> slot == EquipmentSlot.FEET),
    LEGS("legs", slot -> slot == EquipmentSlot.LEGS),
    CHEST("chest", slot -> slot == EquipmentSlot.CHEST),
    HEAD("head", slot -> slot == EquipmentSlot.HEAD),
    ARMOR("armor", slot -> slot.getType() == EquipmentSlot.Type.ARMOR),
    BODY("body", slot -> false);

    public static final Codec<EquipmentSlotGroup> CODEC = StringRepresentable.fromEnum(EquipmentSlotGroup::values);

    private final String key;
    private final Predicate<EquipmentSlot> predicate;

    EquipmentSlotGroup(String key, Predicate<EquipmentSlot> predicate) {
        this.key = key;
        this.predicate = predicate;
    }

    public static EquipmentSlotGroup bySlot(EquipmentSlot slot) {
        return switch (slot) {
            case MAINHAND -> MAINHAND;
            case OFFHAND -> OFFHAND;
            case FEET -> FEET;
            case LEGS -> LEGS;
            case CHEST -> CHEST;
            case HEAD -> HEAD;
        };
    }

    public boolean test(EquipmentSlot slot) {
        return predicate.test(slot);
    }

    @Override
    public @NotNull String getSerializedName() {
        return key;
    }
}
