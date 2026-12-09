package first.lyra.client.render;

import net.neoforged.fml.ModList;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.gl.blending.DepthColorStorage;

public final class IrisCompat {

    private static final boolean IrisLoaded = ModList.get().isLoaded("iris");

    public static boolean isShadowPass() {
        return IrisLoaded && IrisApi.getInstance().isRenderingShadowPass();
    }

    public static boolean isUsingShaderPack() {
        return IrisLoaded && IrisApi.getInstance().isShaderPackInUse();
    }

    public static void unlockDepthColor() {
        if (IrisLoaded && DepthColorStorage.isDepthColorLocked()) {
            DepthColorStorage.unlockDepthColor();
        }
    }
}
