package first.lyra.compat.attribute;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** 属性修改器 1.21.1 命名与基于 ResourceLocation 的确定性 UUID 适配。 */
public final class AttributeCompat {

    public static final AttributeModifier.Operation ADD_VALUE = AttributeModifier.Operation.ADDITION;
    public static final AttributeModifier.Operation ADD_MULTIPLIED_BASE = AttributeModifier.Operation.MULTIPLY_BASE;
    public static final AttributeModifier.Operation ADD_MULTIPLIED_TOTAL = AttributeModifier.Operation.MULTIPLY_TOTAL;

    private AttributeCompat() {
    }

    public static UUID idToUuid(ResourceLocation id) {
        return UUID.nameUUIDFromBytes(id.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static AttributeModifier create(ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        return new AttributeModifier(idToUuid(id), id.toString(), amount, operation);
    }
}
