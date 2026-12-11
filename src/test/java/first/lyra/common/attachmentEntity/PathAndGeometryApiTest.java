package first.lyra.common.attachmentEntity;

import first.lyra.compat.network.ByteBufCodecs;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import first.lyra.utils.EasingCurve;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** 验证字段增量同步、路径采样插值、OBB 碰撞检测、椭圆轨迹与缓动曲线等核心 API。 */
class PathAndGeometryApiTest {

    @Test
    void syncFieldDispatcherIncrementalBitmapInitialSnapshotAndNbt() {
        int[] serverValues = new int[10];
        int[] clientValues = new int[10];
        for (int i = 0; i < 10; i++) {
            serverValues[i] = i * 10;
        }

        SyncFieldDispatcher server = SyncFieldDispatcher.create(d -> {
            for (int i = 0; i < 10; i++) {
                int idx = i;
                d.field(ByteBufCodecs.VAR_INT, () -> serverValues[idx], v -> serverValues[idx] = v);
            }
        });
        SyncFieldDispatcher client = SyncFieldDispatcher.create(d -> {
            for (int i = 0; i < 10; i++) {
                int idx = i;
                d.field(ByteBufCodecs.VAR_INT, () -> clientValues[idx], v -> clientValues[idx] = v);
            }
        });

        // 首次增量同步应发送全部 10 个字段（跨越 2 字节位图）。
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), null);
        try {
            assertTrue(server.encodeChanges(buf, null, false));
            client.decode(buf, null);
            assertArrayEquals(serverValues, clientValues);

            // 无变化时返回 false，不写入字段数据。
            buf.clear();
            assertFalse(server.encodeChanges(buf, null, false));
            assertEquals(2, buf.readableBytes(), "Unchanged 10-field dispatcher should only write 2-byte zero mask");

            // 修改第 9 号字段（位于第二个位图字节），先做一次 initialSync 给新追踪者，不应破坏老客户端增量基线。
            serverValues[9] = 999;
            buf.clear();
            assertTrue(server.encodeChanges(buf, null, true));
            int[] newJoiner = new int[10];
            SyncFieldDispatcher joinerDispatcher = SyncFieldDispatcher.create(d -> {
                for (int i = 0; i < 10; i++) {
                    int idx = i;
                    d.field(ByteBufCodecs.VAR_INT, () -> newJoiner[idx], v -> newJoiner[idx] = v);
                }
            });
            joinerDispatcher.decode(buf, null);
            assertArrayEquals(serverValues, newJoiner);

            // 老客户端增量同步仍应收到第 9 号字段变更。
            buf.clear();
            assertTrue(server.encodeChanges(buf, null, false));
            client.decode(buf, null);
            assertEquals(999, clientValues[9]);
        } finally {
            buf.release();
        }

        // NBT 序列化与部分字段反序列化。
        CompoundTag saved = server.saveNBT(null);
        saved.remove("3");
        int[] loadedValues = new int[10];
        loadedValues[3] = -77;
        SyncFieldDispatcher loader = SyncFieldDispatcher.create(d -> {
            for (int i = 0; i < 10; i++) {
                int idx = i;
                d.field(ByteBufCodecs.VAR_INT, () -> loadedValues[idx], v -> loadedValues[idx] = v);
            }
        });
        loader.loadNBT(saved, null);
        assertEquals(999, loadedValues[9]);
        assertEquals(-77, loadedValues[3], "Missing NBT key should leave field untouched");
    }

    @Test
    void pathNodeDirectionQuaternionAndShortestArcSlerp() {
        assertEquals(0.0f, PathNode.yawFromDirection(new Vec3(0, 0, 1)), 1e-4f);
        assertEquals(-90.0f, PathNode.yawFromDirection(new Vec3(1, 0, 0)), 1e-4f);
        assertEquals(0.0f, PathNode.pitchFromDirection(Vec3.ZERO), 1e-4f);
        assertEquals(-90.0f, PathNode.pitchFromDirection(new Vec3(0, 1, 0)), 1e-4f);

        // 跨越 ±180° 边界的 slerp 应走最短弧（中点接近 ±180° 而非 0°）。
        PathNode from = new PathNode(new Vec3(0, 0, 0), 170.0f, 0.0f, 0.0f);
        PathNode to = new PathNode(new Vec3(10, 0, 0), -170.0f, 0.0f, 0.0f);
        PathNode mid = from.lerp(to, 0.5f);
        assertEquals(5.0, mid.pos().x, 1e-5);
        assertEquals(180.0f, Math.abs(mid.yaw()), 1e-3f);

        PathNode modified = from.modifyPos(new Vec3(1, 2, 3)).modifyEuler(10f, 20f, 30f);
        assertEquals(new PathNode(new Vec3(1, 2, 3), 10f, 20f, 30f), modified);
    }

    @Test
    void plannedPathSamplingCallbacksAndRenderKeyframeInterpolation() {
        PlannedPath path = PlannedPath.sample("slash", 4, 4, t -> new PathNode(new Vec3(t * 4, 0, 0), 0, 0, 0));
        assertEquals("slash", path.getIdentifier());
        assertEquals(5, path.getNodes().size());
        assertEquals(3, path.getRenderKeyframes(1).size());
        assertTrue(path.getRenderKeyframes(0).isEmpty());

        AtomicInteger triggeredAt = new AtomicInteger(-1);
        path.run(2, () -> triggeredAt.set(path.getCurrentIndex()));

        List<Double> xs = new ArrayList<>();
        while (!path.isFinished()) {
            xs.add(path.advance().pos().x);
        }
        assertNull(path.advance());
        assertEquals(List.of(0.0, 1.0, 2.0, 3.0, 4.0), xs);
        assertEquals(2, triggeredAt.get());

        List<RenderKeyframe> frames = List.of(
                new RenderKeyframe(0.0f, new PathNode(new Vec3(0, 0, 0), 0, 0, 0)),
                new RenderKeyframe(0.5f, new PathNode(new Vec3(2, 0, 0), 0, 0, 0)),
                new RenderKeyframe(1.0f, new PathNode(new Vec3(10, 0, 0), 0, 0, 0))
        );
        assertEquals(1.0, RenderKeyframe.interpolate(frames, 0.25f).pos().x, 1e-5);
        assertEquals(6.0, RenderKeyframe.interpolate(frames, 0.75f).pos().x, 1e-5);
        assertEquals(10.0, RenderKeyframe.interpolate(frames, 1.0f).pos().x, 1e-5);
    }

    @Test
    void collisionPathScalesAroundDestinationAndPreservesKeyframes() {
        var entity = new AttachmentEntity(() -> null) {
            @Override
            protected void registerSyncFields(SyncFieldDispatcher fields) {
            }
        };
        Vec3 anchor = new Vec3(17000000, 64, -24000000);
        PathNode start = new PathNode(anchor.add(0, 128, 0), 30, 0, 0);
        PathNode end = new PathNode(anchor, 60, 30, 15);
        var bend = new RenderKeyframe(0.25f, new PathNode(anchor.add(8, 64, 4), 10, 20, 30));
        entity.init(start);
        entity.setCurrentPathNode(end);
        entity.setRenderKeyframes(List.of(new RenderKeyframe(0, start), bend, new RenderKeyframe(1, end)));
        var path = entity.collisionPath();
        assertEquals(start.modifyPos(anchor.add(0, 32, 0)), path.start());
        assertEquals(List.of(new RenderKeyframe(0.25f, bend.node().modifyPos(anchor.add(2, 16, 1)))), path.frames());
        assertSame(end, path.end());
        assertSame(start, entity.getHistoryNodes().get(0));
        assertSame(bend, entity.getRenderKeyframes().get(1));
        entity.init(end);
        entity.setRenderKeyframes(List.of(new RenderKeyframe(0.5f, start)));
        assertEquals(anchor.add(0, 32, 0), entity.collisionPath().frames().get(0).node().pos());
    }

    @Test
    void obbBoundingBoxAndIntersection() {
        OBB axisAligned = new OBB(Vec3.ZERO, new Vec3(2, 2, 2), 0, 0, 0);
        assertEquals(new AABB(-1, -1, -1, 1, 1, 1), axisAligned.getBoundingBox());
        assertTrue(axisAligned.intersects(new AABB(0.5, -0.5, -0.5, 2.5, 0.5, 0.5)));
        assertFalse(axisAligned.intersects(new AABB(1.1, 0, 0, 2, 1, 1)));

        // 旋转 45° 的长条 OBB：其外接 AABB 包含 (2.5, 0, -2.5)，但实际 OBB 并不与之相交。
        OBB rotated = new OBB(Vec3.ZERO, new Vec3(10, 1, 1), 45, 0, 0);
        assertTrue(rotated.getBoundingBox().getXsize() > 7.0);
        assertTrue(rotated.intersects(new AABB(2.0, -0.5, 2.0, 3.0, 0.5, 3.0)));
        assertFalse(rotated.intersects(new AABB(2.0, -0.5, -3.0, 3.0, 0.5, -2.0)));

        OBB skew = new OBB(Vec3.ZERO, new Vec3(0.5, 0.5, 4), 45, 45, 0);
        AABB target = new AABB(-2, -0.25, -0.25, -1, 0.75, 0.75);
        assertTrue(skew.getBoundingBox().intersects(target));
        assertFalse(skew.intersects(target));
        assertTrue(skew.intersects(target.move(0.75, 0, 0)));
    }

    @Test
    void ellipseGeometryFociAndRandomPlaneNormal() {
        Vec3 a = new Vec3(-5, 0, 0);
        Vec3 b = new Vec3(5, 0, 0);
        Ellipse ellipse = new Ellipse(a, b, new Vec3(0, 1, 0), 0.6f);

        assertEquals(Vec3.ZERO, ellipse.getCenter());
        assertEquals(0.0, ellipse.getPoint(0.0f).distanceTo(b), 1e-5);
        assertEquals(0.0, ellipse.getPoint(0.5f).distanceTo(a), 1e-5);
        assertEquals(0.0, ellipse.getPoint(1.0f).distanceTo(b), 1e-5);
        assertEquals(1.0, ellipse.getTangent(0.25f).length(), 1e-5);

        // 焦点距离 c = sqrt(a^2 - b^2) = sqrt(25 - 9) = 4
        assertEquals(4.0, ellipse.getFocusNearA().distanceTo(Vec3.ZERO), 1e-5);
        assertEquals(4.0, ellipse.getFocusNearB().distanceTo(Vec3.ZERO), 1e-5);

        RandomSource random = RandomSource.create(42L);
        Vec3 normalHorizontal = Ellipse.randomPlaneNormal(random, a, b);
        assertEquals(1.0, normalHorizontal.length(), 1e-5);
        assertEquals(0.0, normalHorizontal.dot(ellipse.getMajorDir()), 1e-5);

        // 竖直长轴退化情况也应返回与长轴正交的单位向量。
        Vec3 verticalA = new Vec3(0, 0, 0);
        Vec3 verticalB = new Vec3(0, 10, 0);
        Vec3 normalVertical = Ellipse.randomPlaneNormal(random, verticalA, verticalB);
        assertEquals(1.0, normalVertical.length(), 1e-5);
        assertEquals(0.0, normalVertical.dot(new Vec3(0, 1, 0)), 1e-5);
    }

    @Test
    void easingCurvePresetsCompositionAndBezier() {
        List<EasingCurve> presets = List.of(
                EasingCurve.LINEAR,
                EasingCurve.EASE_IN_QUAD, EasingCurve.EASE_OUT_QUAD, EasingCurve.EASE_IN_OUT_QUAD,
                EasingCurve.EASE_IN_CUBIC, EasingCurve.EASE_OUT_CUBIC, EasingCurve.EASE_IN_OUT_CUBIC,
                EasingCurve.EASE_IN_BACK, EasingCurve.EASE_OUT_BACK, EasingCurve.EASE_IN_OUT_BACK,
                EasingCurve.EASE_OUT_BOUNCE, EasingCurve.EASE_OUT_ELASTIC
        );
        for (EasingCurve curve : presets) {
            assertEquals(0.0f, curve.apply(0.0f), 1e-4f);
            assertEquals(1.0f, curve.apply(1.0f), 1e-4f);
        }
        assertEquals(0.75f, EasingCurve.EASE_OUT_QUAD.apply(0.5f), 1e-5f);
        assertEquals(0.0625f, EasingCurve.EASE_IN_QUAD.compose(EasingCurve.EASE_IN_QUAD).apply(0.5f), 1e-5f);
        assertEquals(0.25f, EasingCurve.EASE_IN_QUAD.andThen(EasingCurve.LINEAR).apply(0.5f), 1e-5f);

        assertSame(EasingCurve.LINEAR, EasingCurve.bezier().build());

        EasingCurve uniformBezier = EasingCurve.bezier().control(0.1f).control(0.9f).build();
        assertEquals(0.0f, uniformBezier.apply(-0.5f), 1e-5f);
        assertEquals(1.0f, uniformBezier.apply(1.5f), 1e-5f);
        assertEquals(0.5f, uniformBezier.apply(0.5f), 0.02f);

        EasingCurve explicitBezier = EasingCurve.bezier().control(0.2f, 0.8f).control(0.8f, 0.95f).build();
        assertTrue(explicitBezier.apply(0.3f) > 0.5f);

        assertThrows(IllegalArgumentException.class, () ->
                EasingCurve.bezier().control(0.6f, 0.5f).control(0.4f, 0.8f));
    }
}
