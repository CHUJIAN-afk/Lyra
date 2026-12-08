package first.lyra.mixin.compat;

import first.lyra.compat.extension.ILyraLivingEntityExtension;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntity.class)
public abstract class LivingEntityCompatMixin implements ILyraLivingEntityExtension {
}
