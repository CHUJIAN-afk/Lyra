package first.lyra.register;

import first.lyra.compat.attribute.AttributeCompat;
import it.unimi.dsi.fastutil.ints.Int2DoubleFunction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Supplier;

public class SimpleMobEffectBuilder {

    private final MobEffectCategory category;
    private final int color;
    private final List<AttributeModifierEntry> attributeModifiers = new ArrayList<>();
    private final List<AttributeCurveEntry> attributeCurveModifiers = new ArrayList<>();
    private BiConsumer<LivingEntity, Integer> applyEffectTick = null;
    private BiFunction<Integer, Integer, Boolean> shouldApplyEffectTickThisTick = null;

    public SimpleMobEffectBuilder(MobEffectCategory category, int color) {
        this.category = category;
        this.color = color;
    }

    public SimpleMobEffectBuilder applyEffectTick(BiConsumer<LivingEntity, Integer> callback) {
        this.applyEffectTick = callback;
        return this;
    }

    public SimpleMobEffectBuilder shouldApplyEffectTickThisTick(BiFunction<Integer, Integer, Boolean> callback) {
        this.shouldApplyEffectTickThisTick = callback;
        return this;
    }

    public SimpleMobEffectBuilder addAttributeModifier(Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        return addAttributeModifier(attribute::value, id, amount, operation);
    }

    public SimpleMobEffectBuilder addAttributeModifier(Supplier<? extends Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        this.attributeModifiers.add(new AttributeModifierEntry(attribute, id, amount, operation));
        return this;
    }

    public SimpleMobEffectBuilder addAttributeModifier(Attribute attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        return addAttributeModifier(() -> attribute, id, amount, operation);
    }

    public SimpleMobEffectBuilder addAttributeModifier(Holder<Attribute> attribute, ResourceLocation id, Int2DoubleFunction curve, AttributeModifier.Operation operation) {
        return addAttributeModifier(attribute::value, id, curve, operation);
    }

    public SimpleMobEffectBuilder addAttributeModifier(Supplier<? extends Attribute> attribute, ResourceLocation id, Int2DoubleFunction curve, AttributeModifier.Operation operation) {
        this.attributeCurveModifiers.add(new AttributeCurveEntry(attribute, id, operation, curve));
        return this;
    }

    public SimpleMobEffectBuilder addAttributeModifier(Attribute attribute, ResourceLocation id, Int2DoubleFunction curve, AttributeModifier.Operation operation) {
        return addAttributeModifier(() -> attribute, id, curve, operation);
    }

    public MobEffect build() {
        Map<UUID, Int2DoubleFunction> curves = new HashMap<>();
        MobEffect effect = new MobEffect(category, color) {
            @Override
            public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
                if (applyEffectTick != null) {
                    applyEffectTick.accept(entity, amplifier);
                } else {
                    super.applyEffectTick(entity, amplifier);
                }
            }

            @Override
            public boolean isDurationEffectTick(int duration, int amplifier) {
                if (shouldApplyEffectTickThisTick != null) {
                    return shouldApplyEffectTickThisTick.apply(duration, amplifier);
                }
                return super.isDurationEffectTick(duration, amplifier);
            }

            @Override
            public double getAttributeModifierValue(int amplifier, @NotNull AttributeModifier modifier) {
                Int2DoubleFunction curve = curves.get(modifier.getId());
                if (curve != null) {
                    return curve.get(amplifier);
                }
                return super.getAttributeModifierValue(amplifier, modifier);
            }
        };
        for (AttributeModifierEntry entry : attributeModifiers) {
            UUID uuid = AttributeCompat.idToUuid(entry.id);
            effect.addAttributeModifier(entry.attribute.get(), uuid.toString(), entry.amount, entry.operation);
        }
        for (AttributeCurveEntry entry : attributeCurveModifiers) {
            UUID uuid = AttributeCompat.idToUuid(entry.id);
            curves.put(uuid, entry.curve);
            effect.addAttributeModifier(entry.attribute.get(), uuid.toString(), entry.curve.get(0), entry.operation);
        }
        return effect;
    }

    private record AttributeModifierEntry(Supplier<? extends Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
    }

    private record AttributeCurveEntry(Supplier<? extends Attribute> attribute, ResourceLocation id, AttributeModifier.Operation operation, Int2DoubleFunction curve) {
    }
}
