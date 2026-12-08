package first.lyra.mixin.compat;

import first.lyra.compat.extension.ILyraFoodPropertiesBuilderExtension;
import net.minecraft.world.food.FoodProperties;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(FoodProperties.Builder.class)
public class FoodPropertiesBuilderCompatMixin implements ILyraFoodPropertiesBuilderExtension {
}
