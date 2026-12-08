package first.lyra.client;

import first.lyra.client.config.ClientConfig;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** 仅客户端初始化入口，注册客户端配置。 */
@OnlyIn(Dist.CLIENT)
public final class LyraClientSetup {

    private LyraClientSetup() {
    }

    public static void init() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, ClientConfig.Spec);
    }
}
