package first.lyra.register;

import first.lyra.Lyra;
import first.lyra.common.dataComponent.LyraRarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class LyraRarityRegister {

    private static final DeferredRegister<LyraRarity> REGISTER = DeferredRegister.create(LyraRegistries.RARITIES_KEY, Lyra.MODID);

    public static final RegistryObject<LyraRarity> GRAY = REGISTER.register("gray", LyraRarity::new);
    public static final RegistryObject<LyraRarity> WHITE = REGISTER.register("white", LyraRarity::new);
    public static final RegistryObject<LyraRarity> BLUE = REGISTER.register("blue", LyraRarity::new);
    public static final RegistryObject<LyraRarity> GREEN = REGISTER.register("green", LyraRarity::new);
    public static final RegistryObject<LyraRarity> ORANGE = REGISTER.register("orange", LyraRarity::new);
    public static final RegistryObject<LyraRarity> LIGHT_RED = REGISTER.register("light_red", LyraRarity::new);
    public static final RegistryObject<LyraRarity> PINK = REGISTER.register("pink", LyraRarity::new);
    public static final RegistryObject<LyraRarity> LIGHT_PURPLE = REGISTER.register("light_purple", LyraRarity::new);
    public static final RegistryObject<LyraRarity> LIME = REGISTER.register("lime", LyraRarity::new);
    public static final RegistryObject<LyraRarity> YELLOW = REGISTER.register("yellow", LyraRarity::new);
    public static final RegistryObject<LyraRarity> CYAN = REGISTER.register("cyan", LyraRarity::new);
    public static final RegistryObject<LyraRarity> RED = REGISTER.register("red", LyraRarity::new);
    public static final RegistryObject<LyraRarity> PURPLE = REGISTER.register("purple", LyraRarity::new);
    public static final RegistryObject<LyraRarity> RAINBOW = REGISTER.register("rainbow", LyraRarity::new);

    public static void init(IEventBus modBus) {
        REGISTER.register(modBus);
    }
}
