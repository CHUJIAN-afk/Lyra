package first.lyra.compat.extension;

import net.minecraft.world.food.FoodProperties;

/** 注入到 FoodProperties.Builder 的 1.21.1 saturationModifier 接口。 */
public interface ILyraFoodPropertiesBuilderExtension {

    default FoodProperties.Builder saturationModifier(float saturationModifier) {
        return ((FoodProperties.Builder) this).saturationMod(saturationModifier);
    }
}
