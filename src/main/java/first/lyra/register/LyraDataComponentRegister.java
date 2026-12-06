package first.lyra.register;

import com.tterrag.registrate.Registrate;
import com.tterrag.registrate.util.entry.RegistryEntry;
import first.lyra.Lyra;
import first.lyra.common.dataComponent.MinionWeapon;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;

public class LyraDataComponentRegister {

    private static final Registrate REGISTER = Lyra.REGISTRATE.get();

    public static final RegistryEntry<DataComponentType<?>, DataComponentType<MinionWeapon>> MINION_WEAPON =
            REGISTER.simple("minion_weapon", Registries.DATA_COMPONENT_TYPE, () -> DataComponentType.<MinionWeapon>builder()
                    .persistent(MinionWeapon.CODEC)
                    .networkSynchronized(MinionWeapon.STREAM_CODEC)
                    .build());

    public static final RegistryEntry<DataComponentType<?>, DataComponentType<ResourceLocation>> RARITY =
            REGISTER.simple("rarity", Registries.DATA_COMPONENT_TYPE, () -> DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC)
                    .build());

    public static void init() {
    }
}
