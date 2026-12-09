package first.lyra.client.render;

import first.lyra.common.particle.genericParticle.GenericParticleOptions;
import first.lyra.mixin.ParticleSpriteSetAccessor;
import com.mojang.blaze3d.opengl.GlSampler;
import com.mojang.blaze3d.opengl.GlTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.GL;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.lwjgl.opengl.GL33.*;

public final class GenericParticleRenderer {

    private static final Map<Key, Batch> batches = new LinkedHashMap<>();
    private static final List<Pending> pending = new ArrayList<>();
    private static final Map<SpriteSet, SpriteFrames> spriteFrames = new LinkedHashMap<>();
    private static final Random random = new Random();
    private static EffectShader shader;
    private static long clock;

    public static void setShader(EffectShader value) {
        shader = value;
    }

    public static void add(double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, GenericParticleOptions options) {
        pending.add(new Pending(x, y, z, vx, vy, vz, sprites, options, random.nextFloat() * Mth.TWO_PI));
    }

    public static void tick() {
        clock++;
        var iterator = batches.values().iterator();
        while (iterator.hasNext()) {
            Batch batch = iterator.next();
            if (batch.particles.removeIf(particle -> clock - particle.birth > particle.particle.options.lifetime())) {
                batch.dirty = true;
            }
            if (batch.particles.isEmpty()) {
                batch.close();
                iterator.remove();
            }
        }
        for (Pending particle : pending) {
            GenericParticleOptions options = particle.options;
            Key key = new Key(options.centerColor() & 0xFFFFFF, options.edgeColor() & 0xFFFFFF,
                    Mth.floor(particle.x / 256), Mth.floor(particle.y / 256), Mth.floor(particle.z / 256), clock / 4096);
            Batch batch = batches.computeIfAbsent(key, Batch::new);
            batch.particles.add(new Instance(particle, clock));
            batch.sprites = particle.sprites;
            batch.dirty = true;
        }
        pending.clear();
    }

    public static void render(RenderLevelStageEvent event) {
        if (shader != null && !batches.isEmpty()) {
            RenderState state = new RenderState();
            Minecraft minecraft = Minecraft.getInstance();
            var frame = event.getLevelRenderState().cameraRenderState;
            Vec3 camera = frame.pos;
            Quaternionf rotation = frame.orientation;
            float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            var particles = IrisCompat.isUsingShaderPack() ? null : minecraft.levelRenderer.getParticlesTarget();
            HdrTarget.bind(particles != null ? particles : minecraft.getMainRenderTarget(), true);
            glDisable(GL_SCISSOR_TEST);
            glColorMask(true, true, true, true);
            glEnable(GL_DEPTH_TEST);
            glDepthFunc(GL_LEQUAL);
            glDepthMask(true);
            glEnable(GL_BLEND);
            glBlendEquation(GL_FUNC_ADD);
            glBlendFuncSeparate(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA, GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
            glDisable(GL_CULL_FACE);
            int activeTexture = glGetInteger(GL_ACTIVE_TEXTURE);
            glActiveTexture(GL_TEXTURE2);
            int previousBufferTexture = glGetInteger(GL_TEXTURE_BINDING_BUFFER);
            glActiveTexture(activeTexture);
            var atlas = minecraft.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
            shader.setSampler("Sampler0", ((GlTexture) atlas.getTexture()).glId());
            shader.setSampler("Sampler2", ((GlTexture) minecraft.gameRenderer.lightmap().texture()).glId());
            shader.safeGetUniform("ModelViewMat").set(event.getModelViewMatrix());
            shader.safeGetUniform("ProjMat").set(frame.projectionMatrix);
            shader.safeGetUniform("ColorModulator").set(1f, 1f, 1f, 1f);
            shader.safeGetUniform("FogStart").set(Math.min(frame.fogData.environmentalStart, frame.fogData.renderDistanceStart));
            shader.safeGetUniform("FogEnd").set(Math.min(frame.fogData.environmentalEnd, frame.fogData.renderDistanceEnd));
            shader.safeGetUniform("FogShape").set(1);
            shader.safeGetUniform("FogColor").set(frame.fogData.color.x, frame.fogData.color.y, frame.fogData.color.z, frame.fogData.color.w);
            shader.safeGetUniform("CameraRotation").set(rotation.x, rotation.y, rotation.z, rotation.w);
            for (Batch batch : batches.values()) {
                batch.upload();
                Key key = batch.key;
                SpriteFrames frames = spriteFrames.computeIfAbsent(batch.sprites, SpriteFrames::new);
                shader.safeGetUniform("Origin").set((float) (key.x * 256.0 - camera.x), (float) (key.y * 256.0 - camera.y), (float) (key.z * 256.0 - camera.z));
                shader.safeGetUniform("Time").set((float) (clock - key.epoch * 4096), partialTick);
                shader.safeGetUniform("FrameCount").set(frames.count);
                shader.safeGetUniform("CenterColor").set((key.center >> 16 & 255) / 255F, (key.center >> 8 & 255) / 255F, (key.center & 255) / 255F);
                shader.safeGetUniform("EdgeColor").set((key.edge >> 16 & 255) / 255F, (key.edge >> 8 & 255) / 255F, (key.edge & 255) / 255F);
                shader.apply();
                glBindSampler(0, ((GlSampler) atlas.getSampler()).getId());
                glActiveTexture(GL_TEXTURE2);
                glBindTexture(GL_TEXTURE_BUFFER, frames.texture);
                glUniform1i(glGetUniformLocation(shader.getId(), "SpriteFrames"), 2);
                glActiveTexture(activeTexture);
                glBindVertexArray(batch.vao);
                glDrawArraysInstanced(GL_TRIANGLES, 0, 12, batch.particles.size());
                shader.clear();
            }
            glActiveTexture(GL_TEXTURE2);
            glBindTexture(GL_TEXTURE_BUFFER, previousBufferTexture);
            glActiveTexture(activeTexture);
            state.restore();
        }
    }

    public static void clear() {
        for (Batch batch : batches.values()) {
            batch.close();
        }
        batches.clear();
        for (SpriteFrames frames : spriteFrames.values()) {
            glDeleteTextures(frames.texture);
            glDeleteBuffers(frames.buffer);
        }
        spriteFrames.clear();
        pending.clear();
        clock = 0;
    }

    private record Key(int center, int edge, int x, int y, int z, long epoch) {
    }

    private record Pending(double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites,
                           GenericParticleOptions options, float roll) {
    }

    private record Instance(Pending particle, long birth) {
    }

    private static final class SpriteFrames {
        private final int buffer;
        private final int texture;
        private final int count;

        private SpriteFrames(SpriteSet sprites) {
            List<TextureAtlasSprite> frames = ((ParticleSpriteSetAccessor) sprites).lyra$getSprites();
            count = frames.size();
            ByteBuffer data = MemoryUtil.memAlloc(count * 16);
            for (TextureAtlasSprite sprite : frames) {
                data.putFloat(sprite.getU0()).putFloat(sprite.getV0()).putFloat(sprite.getU1()).putFloat(sprite.getV1());
            }
            data.flip();
            int previousBuffer = glGetInteger(GL_TEXTURE_BUFFER);
            int previousTexture = glGetInteger(GL_TEXTURE_BINDING_BUFFER);
            buffer = glGenBuffers();
            glBindBuffer(GL_TEXTURE_BUFFER, buffer);
            glBufferData(GL_TEXTURE_BUFFER, data, GL_STATIC_DRAW);
            texture = glGenTextures();
            glBindTexture(GL_TEXTURE_BUFFER, texture);
            glTexBuffer(GL_TEXTURE_BUFFER, GL_RGBA32F, buffer);
            glBindTexture(GL_TEXTURE_BUFFER, previousTexture);
            glBindBuffer(GL_TEXTURE_BUFFER, previousBuffer);
            MemoryUtil.memFree(data);
        }
    }

    private static final class Batch {
        private final Key key;
        private final List<Instance> particles = new ArrayList<>();
        private SpriteSet sprites;
        private int vao;
        private int buffer;
        private int capacity;
        private ByteBuffer previous;
        private boolean dirty;

        private Batch(Key key) {
            this.key = key;
        }

        private void upload() {
            if (dirty) {
                if (vao == 0) {
                    vao = glGenVertexArrays();
                    buffer = glGenBuffers();
                    glBindVertexArray(vao);
                    glBindBuffer(GL_ARRAY_BUFFER, buffer);
                    String[] names = {"InstancePosition", "InstanceVelocity", "InstanceProperties"};
                    for (int i = 0; i < names.length; i++) {
                        int location = glGetAttribLocation(shader.getId(), names[i]);
                        glEnableVertexAttribArray(location);
                        glVertexAttribPointer(location, 4, GL_FLOAT, false, 48, i * 16L);
                        if (GL.getCapabilities().OpenGL33) {
                            glVertexAttribDivisor(location, 1);
                        } else {
                            ARBInstancedArrays.glVertexAttribDivisorARB(location, 1);
                        }
                    }
                }
                int bytes = particles.size() * 48;
                ByteBuffer data = MemoryUtil.memAlloc(bytes);
                for (Instance instance : particles) {
                    Pending particle = instance.particle;
                    GenericParticleOptions options = particle.options;
                    data.putFloat((float) (particle.x - key.x * 256.0));
                    data.putFloat((float) (particle.y - key.y * 256.0));
                    data.putFloat((float) (particle.z - key.z * 256.0));
                    data.putFloat((float) (instance.birth - key.epoch * 4096));
                    data.putFloat((float) particle.vx).putFloat((float) particle.vy).putFloat((float) particle.vz).putFloat(options.friction());
                    data.putFloat(options.scale()).putFloat(options.lifetime()).putFloat(options.spinSpeed()).putFloat(particle.roll);
                }
                data.flip();
                glBindBuffer(GL_ARRAY_BUFFER, buffer);
                if (capacity < bytes) {
                    capacity = Math.max(bytes, Math.max(3072, capacity * 2));
                    glBufferData(GL_ARRAY_BUFFER, capacity, GL_DYNAMIC_DRAW);
                    if (previous != null) {
                        MemoryUtil.memFree(previous);
                    }
                    previous = MemoryUtil.memAlloc(capacity);
                    glBufferSubData(GL_ARRAY_BUFFER, 0, data);
                } else {
                    int common = Math.min(previous.limit(), bytes);
                    int first = data.slice(0, common).mismatch(previous.slice(0, common));
                    if (first < 0) {
                        first = common;
                    }
                    if (first < bytes) {
                        first &= ~3;
                        glBufferSubData(GL_ARRAY_BUFFER, first, data.slice(first, bytes - first));
                    }
                }
                previous.clear();
                previous.put(data).flip();
                MemoryUtil.memFree(data);
                dirty = false;
            }
        }

        private void close() {
            if (vao != 0) {
                glDeleteVertexArrays(vao);
                glDeleteBuffers(buffer);
            }
            if (previous != null) {
                MemoryUtil.memFree(previous);
            }
        }
    }
}

