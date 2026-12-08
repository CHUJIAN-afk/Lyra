package first.lyra.register;

import com.mojang.serialization.Codec;
import first.lyra.Lyra;
import first.lyra.provider.LyraAddTableLootModifier;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class LyraLootModifierRegister {

    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> REGISTER =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Lyra.MODID);

    public static final RegistryObject<Codec<LyraAddTableLootModifier>> ADD_TABLE =
            REGISTER.register("add_table", () -> LyraAddTableLootModifier.CODEC);

    private LyraLootModifierRegister() {
    }

    public static void init(IEventBus modBus) {
        REGISTER.register(modBus);
    }
}
