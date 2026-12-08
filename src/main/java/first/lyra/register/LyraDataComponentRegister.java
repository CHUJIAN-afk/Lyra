package first.lyra.register;

import com.tterrag.registrate.Registrate;
import com.tterrag.registrate.util.entry.RegistryEntry;
import first.lyra.Lyra;
import first.lyra.common.dataComponent.MinionWeapon;
import first.lyra.compat.component.DataComponentType;
import first.lyra.compat.network.ByteBufCodecs;
import first.lyra.compat.registry.LyraCompatRegistries;
import net.minecraft.resources.ResourceLocation;

public class LyraDataComponentRegister {

    private static final Registrate REGISTER = Lyra.REGISTRATE.get();

    public static final RegistryEntry<DataComponentType<MinionWeapon>> MINION_WEAPON =
            REGISTER.simple("minion_weapon", LyraCompatRegistries.DATA_COMPONENT_TYPES_KEY, () -> DataComponentType.<MinionWeapon>builder()
                    .persistent(MinionWeapon.CODEC)
                    .networkSynchronized(MinionWeapon.STREAM_CODEC)
                    .build());

    public static final RegistryEntry<DataComponentType<ResourceLocation>> RARITY =
            REGISTER.simple("rarity", LyraCompatRegistries.DATA_COMPONENT_TYPES_KEY, () -> DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ByteBufCodecs.RESOURCE_LOCATION.cast())
                    .build());

    public static void init() {
    }
}
