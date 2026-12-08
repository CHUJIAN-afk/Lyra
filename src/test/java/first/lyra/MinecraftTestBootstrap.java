package first.lyra;

import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;

/** 单元测试前一次性初始化 Minecraft Bootstrap；纯 JUnit 环境下忽略末尾依赖 ModLauncher 的 NetworkHooks.init()。 */
public final class MinecraftTestBootstrap {

    private static volatile boolean bootstrapped;

    private MinecraftTestBootstrap() {
    }

    public static synchronized void ensureBootstrapped() {
        if (!bootstrapped) {
            SharedConstants.tryDetectVersion();
            try {
                Bootstrap.bootStrap();
            } catch (ExceptionInInitializerError error) {
                if (BuiltInRegistries.REGISTRY.keySet().isEmpty()) {
                    throw error;
                }
            }
            bootstrapped = true;
        }
    }
}
