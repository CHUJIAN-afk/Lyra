package first.lyra.common.particle.genericParticle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * 通用粒子 - 自定义渲染中心色块和边缘色块。
 * <p>
 * 颜色为 RGB（不含透明度），透明度由粒子进度自动控制。
 * 缩放通过 {@link #getProgress} 计算渲染进度，无冗余中间变量。
 * </p>
 */
public class GenericParticle extends SingleQuadParticle {

    private final SpriteSet spriteSet;
    private final float baseScale;
    private final float spinSpeed;
    private final int centerColor;
    private final int edgeColor;

    public GenericParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet, GenericParticleOptions options) {
        super(level, x, y, z, vx, vy, vz, spriteSet.get(0, options.lifetime()));
        this.spriteSet = spriteSet;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.friction = options.friction();
        this.gravity = 0.0F;
        this.quadSize = options.scale();
        this.baseScale = this.quadSize;
        this.lifetime = options.lifetime();
        // 颜色（RGB直接存储）
        this.centerColor = options.centerColor();
        this.edgeColor = options.edgeColor();
        // 旋转
        this.spinSpeed = options.spinSpeed();
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.alpha = 1F;
        this.setSpriteFromAge(spriteSet);
        this.hasPhysics = false;
    }

    public static GenericParticle createWithOptions(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet spriteSet, GenericParticleOptions options) {
        return new GenericParticle(level, x, y, z, vx, vy, vz, spriteSet, options);
    }

    private float getProgress(float partialTick) {
        return (Mth.lerp(partialTick, age - 1, age)) / (float) this.lifetime;
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.spriteSet);
        this.oRoll = this.roll;
        this.roll += this.spinSpeed * (1 - getProgress(0));
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }

    @Override
    protected void extractRotatedQuad(QuadParticleRenderState state, Quaternionf q, float x, float y, float z, float partialTick) {
        float progress = getProgress(partialTick);
        float scale = baseScale * (1 - progress * progress);
        float u0 = getU0();
        float v0 = getV0();
        float du = getU1() - u0;
        float dv = getV1() - v0;
        int light = LightCoordsUtil.FULL_BRIGHT;
        state.add(getLayer(), x, y, z, q.x, q.y, q.z, q.w, scale, u0 + du / 6f, u0 + du / 3f,
                v0 + dv / 3f, v0 + 2f * dv / 3f, centerColor | 0xff000000, light);
        state.add(getLayer(), x, y, z, q.x, q.y, q.z, q.w, scale * 3f, u0 + du / 2f, u0 + du,
                v0, v0 + dv, edgeColor | 0xff000000, light);
    }
}
