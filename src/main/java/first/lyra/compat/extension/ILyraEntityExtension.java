package first.lyra.compat.extension;

import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.Entity;

/** 注入到 Entity 的 1.21.1 便捷方法接口。 */
public interface ILyraEntityExtension {

    default RegistryAccess registryAccess() {
        return ((Entity) this).level().registryAccess();
    }
}
