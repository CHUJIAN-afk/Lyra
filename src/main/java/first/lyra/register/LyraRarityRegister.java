package first.lyra.register;

import first.lyra.Lyra;
import first.lyra.common.dataComponent.LyraRarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class LyraRarityRegister {
    private static final DeferredRegister<LyraRarity> REGISTER = DeferredRegister.create(LyraRegistries.RARITIES, Lyra.MODID);

    public static final DeferredHolder<LyraRarity, LyraRarity> GRAY = REGISTER.register("gray", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> WHITE = REGISTER.register("white", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> BLUE = REGISTER.register("blue", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> GREEN = REGISTER.register("green", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> ORANGE = REGISTER.register("orange", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> LIGHT_RED = REGISTER.register("light_red", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> PINK = REGISTER.register("pink", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> LIGHT_PURPLE = REGISTER.register("light_purple", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> LIME = REGISTER.register("lime", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> YELLOW = REGISTER.register("yellow", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> CYAN = REGISTER.register("cyan", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> RED = REGISTER.register("red", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> PURPLE = REGISTER.register("purple", LyraRarity::new);
    public static final DeferredHolder<LyraRarity, LyraRarity> RAINBOW = REGISTER.register("rainbow", LyraRarity::new);

    public static void init(IEventBus modBus) {
        REGISTER.register(modBus);
    }
}
