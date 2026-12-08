package first.lyra.common.particle.genericParticle;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GenericParticleTest {

    @Test
    void renderedQuadsFaceCameraAndMatch121OrientationAcrossCameraAngles() {
        try (NativeImage image = new NativeImage(6, 3, false);
             SpriteContents contents = new SpriteContents(new ResourceLocation("lyra", "generic"), new FrameSize(6, 3), image, AnimationMetadataSection.EMPTY, null)) {
            TextureAtlasSprite sprite = new TestSprite(contents);
            SpriteSet sprites = new SpriteSet() {
                @Override
                public @NotNull TextureAtlasSprite get(int age, int lifetime) {
                    return sprite;
                }

                @Override
                public @NotNull TextureAtlasSprite get(@NotNull RandomSource random) {
                    return sprite;
                }
            };
            GenericParticleOptions options = new GenericParticleOptions(0xF2C3FF, 0xA33ED2, 14, 0, 1.0f, 0.055f);
            TestParticle particle = new TestParticle(4.5, 2.0, -3.25, sprites, options);
            particle.setTestAge(3);
            float roll = particle.getTestRoll();
            float progress = 2.5f / 14.0f;
            float scale = 0.055f * (1.0f - progress * progress);

            for (float pitch : new float[]{-75, -30, 0, 35, 80}) {
                for (float yaw : new float[]{-140, 0, 65, 180, 290}) {
                    TestCamera camera = new TestCamera();
                    camera.setTestPosition(1.5, 0.5, 1.0);
                    camera.setTestRotation(yaw, pitch);

                    Quaternionf expected121 = new Quaternionf().rotationYXZ(Mth.PI - yaw * Mth.DEG_TO_RAD, -pitch * Mth.DEG_TO_RAD, 0);
                    if (roll != 0.0f) {
                        expected121.rotateZ(roll);
                    }
                    PoseStack viewPose = new PoseStack();
                    viewPose.mulPose(Axis.XP.rotationDegrees(pitch));
                    viewPose.mulPose(Axis.YP.rotationDegrees(yaw + 180.0f));
                    Matrix4f view = viewPose.last().pose();

                    RecordingConsumer consumer = new RecordingConsumer();
                    particle.render(consumer, camera, 0.5f);

                    assertEquals(8, consumer.vertices.size());
                    assertQuadFrontFacingAndMatches(consumer.vertices.subList(0, 4), view, expected121,
                            3.0f, 1.5f, -4.25f, scale, 0xF2, 0xC3, 0xFF);
                    assertQuadFrontFacingAndMatches(consumer.vertices.subList(4, 8), view, expected121,
                            3.0f, 1.5f, -4.25f, scale * 3.0f, 0xA3, 0x3E, 0xD2);
                }
            }
        }
    }

    private static void assertQuadFrontFacingAndMatches(List<Vertex> quad, Matrix4f view, Quaternionf expected121,
                                                        float cx, float cy, float cz, float halfSize,
                                                        int r, int g, int b) {
        Vector3f[] viewPositions = new Vector3f[4];
        float[][] corners = {{-halfSize, -halfSize}, {halfSize, -halfSize}, {halfSize, halfSize}, {-halfSize, halfSize}};
        for (int i = 0; i < 4; i++) {
            Vertex vertex = quad.get(i);
            Vector3f expected = new Vector3f(corners[i][0], corners[i][1], 0).rotate(expected121).add(cx, cy, cz);
            assertEquals(expected.x, vertex.x, 1.0e-5f);
            assertEquals(expected.y, vertex.y, 1.0e-5f);
            assertEquals(expected.z, vertex.z, 1.0e-5f);
            assertEquals(r, vertex.r);
            assertEquals(g, vertex.g);
            assertEquals(b, vertex.b);
            assertEquals(255, vertex.a);
            assertEquals(LightTexture.FULL_BRIGHT, vertex.light);
            viewPositions[i] = view.transformPosition(new Vector3f(vertex.x, vertex.y, vertex.z));
        }
        Vector3f edge1 = new Vector3f(viewPositions[1]).sub(viewPositions[0]);
        Vector3f edge2 = new Vector3f(viewPositions[2]).sub(viewPositions[0]);
        Vector3f normal = edge1.cross(edge2, new Vector3f());
        assertTrue(normal.z > 0, "Expected front-facing CCW quad in view space, got normal " + normal);
    }

    private static final class TestParticle extends GenericParticle {

        private TestParticle(double x, double y, double z, SpriteSet sprites, GenericParticleOptions options) {
            super(null, x, y, z, 0, 0, 0, sprites, options);
        }

        private void setTestAge(int value) {
            age = value;
        }

        private float getTestRoll() {
            return roll;
        }
    }

    private static final class TestCamera extends Camera {

        private void setTestPosition(double x, double y, double z) {
            setPosition(x, y, z);
        }

        private void setTestRotation(float yaw, float pitch) {
            setRotation(yaw, pitch);
        }
    }

    private static final class TestSprite extends TextureAtlasSprite {

        private TestSprite(SpriteContents contents) {
            super(new ResourceLocation("minecraft", "textures/atlas/particles.png"), contents, 6, 3, 0, 0);
        }
    }

    private record Vertex(float x, float y, float z, float u, float v, int r, int g, int b, int a, int light) {
    }

    private static final class RecordingConsumer implements VertexConsumer {

        private final List<Vertex> vertices = new ArrayList<>();
        private float x;
        private float y;
        private float z;
        private float u;
        private float v;
        private int r;
        private int g;
        private int b;
        private int a;
        private int light;

        @Override
        public @NotNull VertexConsumer vertex(double x, double y, double z) {
            this.x = (float) x;
            this.y = (float) y;
            this.z = (float) z;
            return this;
        }

        @Override
        public @NotNull VertexConsumer color(int red, int green, int blue, int alpha) {
            r = red;
            g = green;
            b = blue;
            a = alpha;
            return this;
        }

        @Override
        public @NotNull VertexConsumer uv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public @NotNull VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public @NotNull VertexConsumer uv2(int u, int v) {
            light = (u & 0xFFFF) | ((v & 0xFFFF) << 16);
            return this;
        }

        @Override
        public @NotNull VertexConsumer normal(float x, float y, float z) {
            return this;
        }

        @Override
        public void endVertex() {
            vertices.add(new Vertex(x, y, z, u, v, r, g, b, a, light));
        }

        @Override
        public void defaultColor(int defaultR, int defaultG, int defaultB, int defaultA) {
        }

        @Override
        public void unsetDefaultColor() {
        }
    }
}
