package first.lyra.client.light;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import first.lyra.client.config.ClientConfig;
import first.lyra.client.render.EffectPipeline;
import first.lyra.client.render.EffectShader;
import first.lyra.client.render.HdrTarget;
import first.lyra.client.render.IrisCompat;
import first.lyra.client.render.RenderState;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class LyraLights {

    public static final LightOcclusion occlusion = new LightOcclusion();
    private static final List<DynamicLight> lights = new ArrayList<>();
    private static final List<DynamicLight> visible = new ArrayList<>();
    private static final DynamicLight ignored = new DynamicLight();
    private static int count;
    private static int lightTexture = -1;
    private static int tileTexture = -1;
    private static int columns;
    private static int rows;
    private static TextureTarget scene;
    private static EffectShader shader;
    private static EffectShader irradianceShader;
    private static EffectShader volumeShader;
    private static EffectShader blurShader;
    private static HdrTarget volume;
    private static HdrTarget blur;
    private static HdrTarget irradiance;
    private static final Matrix4f viewInverse = new Matrix4f();
    private static Vec3 lightOrigin = Vec3.ZERO;

    public static void setShader(EffectShader value) {
        shader = value;
    }

    public static void setVolumeShader(EffectShader value) {
        volumeShader = value;
    }

    public static void setIrradianceShader(EffectShader value) {
        irradianceShader = value;
    }

    public static void setBlurShader(EffectShader value) {
        blurShader = value;
    }

    public static void beginFrame() {
        count = 0;
        visible.clear();
    }

    public static DynamicLight next() {
        if (IrisCompat.isShadowPass()) {
            return ignored.reset();
        }
        if (count == lights.size()) {
            lights.add(new DynamicLight());
        }
        return lights.get(count++).reset();
    }

    public static boolean hasLights() {
        return !visible.isEmpty();
    }

    public static void bindLights(EffectShader target) {
        target.setSampler("LyraLightData", lightTexture);
        target.setSampler("LyraLightTiles", tileTexture);
        target.safeGetUniform("LyraTileCount").set(columns, rows);
        target.safeGetUniform("LyraViewInverse").set(viewInverse);
        occlusion.bind(target, lightOrigin);
    }

    public static void render(Camera camera, Matrix4f view, Matrix4f projection) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        viewInverse.set(view).invert();
        visible.clear();
        if (ClientConfig.DynamicLights.get()) {
            Vec3 origin = camera.position();
            lightOrigin = origin;
            Matrix4f clip = new Matrix4f(projection).mul(view);
            for (int i = 0; i < count; i++) {
                DynamicLight light = lights.get(i);
                if (light.enabled && light.intensity > 0 && light.range > 0
                        && clip.testSphere((float) (light.position.x - origin.x), (float) (light.position.y - origin.y),
                        (float) (light.position.z - origin.z), light.range)) {
                    visible.add(light);
                }
            }
            visible.sort(Comparator.comparingDouble(light -> light.position.distanceSquared(origin.x, origin.y, origin.z) / Math.max(0.001f, light.intensity)));
            if (visible.size() > ClientConfig.MaxLights.get()) {
                visible.subList(ClientConfig.MaxLights.get(), visible.size()).clear();
            }
            if (!visible.isEmpty()) {
                RenderState state = new RenderState();
                if (scene == null || scene.useStencil != main.useStencil) {
                    if (scene != null) {
                        scene.destroyBuffers();
                    }
                    scene = new TextureTarget("Lyra dynamic light scene", main.width, main.height, true, main.useStencil);
                } else if (scene.width != main.width || scene.height != main.height) {
                    scene.resize(main.width, main.height);
                }
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                HdrTarget.bind(scene, false);
                int sceneFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
                HdrTarget.bind(main, true);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, sceneFramebuffer);
                GL30.glBlitFramebuffer(0, 0, main.width, main.height, 0, 0, main.width, main.height,
                        GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
                GL11.glColorMask(true, true, true, true);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glDepthMask(false);
                GL11.glDisable(GL11.GL_BLEND);
                GL11.glDisable(GL11.GL_CULL_FACE);
                int boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
                // 图集上传会保留像素行跨度，浮点数据使用紧密布局。
                int rowLength = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
                int skipPixels = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);
                int skipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
                int alignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
                GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
                upload(origin, view, projection, main.width, main.height);
                occlusion.render(Minecraft.getInstance().level, origin, viewInverse, visible, lightTexture);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, boundTexture);
                GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, rowLength);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, skipPixels);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, skipRows);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, alignment);
                Matrix4f inverseProjection = new Matrix4f(projection).invert();
                if (RenderSystem.getDevice().isZZeroToOne()) {
                    inverseProjection.translate(0, 0, 0.5f).scale(1, 1, 0.5f);
                }
                irradiance = HdrTarget.resize(irradiance, main.width, main.height, false);
                volume = HdrTarget.resize(volume, main.width, main.height, false);
                blur = HdrTarget.resize(blur, main.width, main.height, false);
                boolean shadows = visible.stream().anyMatch(light -> light.castShadows);
                for (int pass = 0; pass < 2; pass++) {
                    HdrTarget target = pass == 0 ? irradiance : volume;
                    EffectShader lightShader = pass == 0 ? irradianceShader : volumeShader;
                    target.bindWrite(true);
                    lightShader.safeGetUniform("LyraShadowSamples").set(1);
                    lightShader.safeGetUniform("LyraVolumeSteps").set(4);
                    lightShader.setSampler("SceneDepth", HdrTarget.depth(scene));
                    lightShader.safeGetUniform("ScreenSize").set((float) main.width, (float) main.height);
                    lightShader.safeGetUniform("InverseProjection").set(inverseProjection);
                    bindLights(lightShader);
                    lightShader.apply();
                    EffectPipeline.drawFullscreenQuad();
                    lightShader.clear();
                    if (shadows || pass == 1) {
                        for (int axis = 0; axis < 2; axis++) {
                            (axis == 0 ? blur : target).bindWrite(true);
                            blurShader.setSampler("LightBuffer", (axis == 0 ? target : blur).getColorTextureId());
                            blurShader.setSampler("SceneDepth", HdrTarget.depth(scene));
                            blurShader.safeGetUniform("ScreenSize").set((float) main.width, (float) main.height);
                            blurShader.safeGetUniform("InverseProjection").set(inverseProjection);
                            blurShader.safeGetUniform("SkyDepth").set(pass == 0 ? -1f : 10000f);
                            blurShader.safeGetUniform("BlurDirection").set(axis == 0 ? 1f : 0f, axis == 0 ? 0f : 1f);
                            blurShader.apply();
                            EffectPipeline.drawFullscreenQuad();
                            blurShader.clear();
                        }
                    }
                }
                HdrTarget.bind(main, true);
                shader.setSampler("SceneColor", HdrTarget.color(scene));
                shader.setSampler("SceneDepth", HdrTarget.depth(scene));
                shader.setSampler("VolumeLight", volume.getColorTextureId());
                shader.setSampler("Irradiance", irradiance.getColorTextureId());
                shader.safeGetUniform("ScreenSize").set((float) main.width, (float) main.height);
                shader.safeGetUniform("InverseProjection").set(inverseProjection);
                var fog = Minecraft.getInstance().gameRenderer.getGameRenderState().levelRenderState.cameraRenderState.fogData;
                shader.safeGetUniform("FogDistances").set(fog.environmentalStart, fog.environmentalEnd, fog.renderDistanceStart, fog.renderDistanceEnd);
                shader.safeGetUniform("FogAlpha").set(fog.color.w);
                shader.safeGetUniform("LyraViewInverse").set(viewInverse);
                shader.apply();
                EffectPipeline.drawFullscreenQuad();
                shader.clear();
                state.restore();
            }
        }
    }

    // 每个屏幕分块保存最多 32 个光源索引，光源按距离和强度优先。
    private static void upload(Vec3 origin, Matrix4f view, Matrix4f projection, int width, int height) {
        columns = (width + 63) / 64;
        rows = (height + 63) / 64;
        float[] tiles = new float[columns * rows * 33 * 4];
        FloatBuffer data = MemoryUtil.memCallocFloat(visible.size() * 20);
        for (int i = 0; i < visible.size(); i++) {
            DynamicLight light = visible.get(i);
            Vector3f position = view.transformPosition(new Vector3f((float) (light.position.x - origin.x),
                    (float) (light.position.y - origin.y), (float) (light.position.z - origin.z)));
            Vector3f direction = view.transformDirection(new Vector3f(light.direction));
            boolean spotlight = light.spotlight && direction.lengthSquared() > 1e-12f;
            if (spotlight) {
                direction.normalize();
            } else {
                direction.zero();
            }
            float outerAngle = Math.max(0.1f, Math.min(light.outerAngle, 179));
            float innerAngle = Math.max(0, Math.min(light.innerAngle, outerAngle - 0.05f));
            data.put(position.x).put(position.y).put(position.z).put(light.range);
            data.put(light.color.x * light.intensity).put(light.color.y * light.intensity).put(light.color.z * light.intensity).put(spotlight ? 1 : 0);
            data.put(direction.x).put(direction.y).put(direction.z).put((float) Math.cos(Math.toRadians(outerAngle)));
            data.put((float) Math.cos(Math.toRadians(innerAngle))).put(light.castShadows ? 1 : 0).put(light.sourceRadius).put(light.volumetric);
            data.put(Math.max(light.startRadius, 0)).put(0).put(0).put(0);
            int minX = 0;
            int minY = 0;
            int maxX = columns - 1;
            int maxY = rows - 1;
            if (position.z + light.range < -0.05f) {
                float left = 1;
                float bottom = 1;
                float right = -1;
                float top = -1;
                for (int corner = 0; corner < 8; corner++) {
                    Vector4f projected = projection.transform(new Vector4f(position.x + ((corner & 1) == 0 ? -light.range : light.range),
                            position.y + ((corner & 2) == 0 ? -light.range : light.range),
                            position.z + ((corner & 4) == 0 ? -light.range : light.range), 1));
                    left = Math.min(left, projected.x / projected.w);
                    right = Math.max(right, projected.x / projected.w);
                    bottom = Math.min(bottom, projected.y / projected.w);
                    top = Math.max(top, projected.y / projected.w);
                }
                minX = Math.max(0, (int) ((left * 0.5f + 0.5f) * width / 64));
                maxX = Math.min(maxX, (int) ((right * 0.5f + 0.5f) * width / 64));
                minY = Math.max(0, (int) ((bottom * 0.5f + 0.5f) * height / 64));
                maxY = Math.min(maxY, (int) ((top * 0.5f + 0.5f) * height / 64));
            }
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    int base = (y * columns + x) * 33 * 4;
                    int size = (int) tiles[base];
                    if (size < 32) {
                        tiles[base]++;
                        tiles[base + (size + 1) * 4] = i;
                    }
                }
            }
        }
        if (lightTexture == -1) {
            lightTexture = GL11.glGenTextures();
            tileTexture = GL11.glGenTextures();
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, lightTexture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, 5, visible.size(), 0, GL11.GL_RGBA, GL11.GL_FLOAT, data.flip());
        MemoryUtil.memFree(data);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tileTexture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, columns * 33, rows, 0, GL11.GL_RGBA, GL11.GL_FLOAT, tiles);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
    }

    public static void clear() {
        beginFrame();
        occlusion.clear();
        if (volume != null) {
            irradiance.destroyBuffers();
            volume.destroyBuffers();
            blur.destroyBuffers();
            volume = null;
            blur = null;
            irradiance = null;
        }
        if (scene != null) {
            scene.destroyBuffers();
            scene = null;
        }
        if (lightTexture != -1) {
            GL11.glDeleteTextures(lightTexture);
            GL11.glDeleteTextures(tileTexture);
            lightTexture = -1;
            tileTexture = -1;
        }
    }
}
