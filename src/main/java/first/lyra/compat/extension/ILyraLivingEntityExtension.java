package first.lyra.compat.extension;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** 注入到 LivingEntity 的 1.21.1 Holder/Supplier 属性与药水效果重载接口。 */
public interface ILyraLivingEntityExtension {

    default @Nullable AttributeInstance getAttribute(Holder<Attribute> attribute) {
        return ((LivingEntity) this).getAttribute(attribute.value());
    }

    default @Nullable AttributeInstance getAttribute(Supplier<? extends Attribute> attribute) {
        return ((LivingEntity) this).getAttribute(attribute.get());
    }

    default double getAttributeValue(Holder<Attribute> attribute) {
        return ((LivingEntity) this).getAttributeValue(attribute.value());
    }

    default double getAttributeValue(Supplier<? extends Attribute> attribute) {
        return ((LivingEntity) this).getAttributeValue(attribute.get());
    }

    default double getAttributeBaseValue(Holder<Attribute> attribute) {
        return ((LivingEntity) this).getAttributeBaseValue(attribute.value());
    }

    default double getAttributeBaseValue(Supplier<? extends Attribute> attribute) {
        return ((LivingEntity) this).getAttributeBaseValue(attribute.get());
    }

    default boolean hasEffect(Holder<MobEffect> effect) {
        return ((LivingEntity) this).hasEffect(effect.value());
    }

    default boolean hasEffect(Supplier<? extends MobEffect> effect) {
        return ((LivingEntity) this).hasEffect(effect.get());
    }

    default @Nullable MobEffectInstance getEffect(Holder<MobEffect> effect) {
        return ((LivingEntity) this).getEffect(effect.value());
    }

    default @Nullable MobEffectInstance getEffect(Supplier<? extends MobEffect> effect) {
        return ((LivingEntity) this).getEffect(effect.get());
    }

    default boolean removeEffect(Holder<MobEffect> effect) {
        return ((LivingEntity) this).removeEffect(effect.value());
    }

    default boolean removeEffect(Supplier<? extends MobEffect> effect) {
        return ((LivingEntity) this).removeEffect(effect.get());
    }
}
