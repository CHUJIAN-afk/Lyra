package first.lyra.compat.extension;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/** 仅客户端接口：注入到 RenderLevelStageEvent，补齐 1.21.1 getModelViewMatrix()。 */
@OnlyIn(Dist.CLIENT)
public interface ILyraRenderLevelStageEventExtension {

    default Matrix4f getModelViewMatrix() {
        throw new UnsupportedOperationException("Implemented via Mixin");
    }
}
