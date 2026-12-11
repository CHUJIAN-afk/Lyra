package first.lyra.common.attachmentEntity;

import first.lyra.Lyra;
import first.lyra.common.minion.GroundMinion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.registries.RegisterEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@EventBusSubscriber(modid = Lyra.MODID)
public class CollisionGameTests {
    @SubscribeEvent
    private static void registerTests(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            registry.register(Lyra.rl("skew_edges_require_cross_axis_test"), CollisionGameTests::skewEdgesRequireCrossAxisTest);
            registry.register(Lyra.rl("stationary_contact_includes_tangency"), CollisionGameTests::stationaryContactIncludesTangency);
            registry.register(Lyra.rl("offset_sweep_keeps_nearest_hit_and_order"), CollisionGameTests::offsetSweepKeepsNearestHitAndOrder);
            registry.register(Lyra.rl("rotating_offset_hits_between_endpoints"), CollisionGameTests::rotatingOffsetHitsBetweenEndpoints);
            registry.register(Lyra.rl("sampled_path_follows_bend_instead_of_chord"), CollisionGameTests::sampledPathFollowsBendInsteadOfChord);
            registry.register(Lyra.rl("return_path_hits_once_in_time_order"), CollisionGameTests::returnPathHitsOnceInTimeOrder);
            registry.register(Lyra.rl("keyframed_rotation_matches_render_pose"), CollisionGameTests::keyframedRotationMatchesRenderPose);
            registry.register(Lyra.rl("teleport_keeps_last32_blocks"), CollisionGameTests::teleportKeepsLast32Blocks);
            registry.register(Lyra.rl("teleport_scales_whole_curve_without_changing_path"), CollisionGameTests::teleportScalesWholeCurveWithoutChangingPath);
            registry.register(Lyra.rl("block_collision_keeps_only_travelled_bend"), CollisionGameTests::blockCollisionKeepsOnlyTravelledBend);
            registry.register(Lyra.rl("teleport_checks_only_blocks_near_landing"), CollisionGameTests::teleportChecksOnlyBlocksNearLanding);
        });
    }

    private static class Probe extends AttachmentEntity implements IEntityCollision<Probe> {
        private final AABB box;
        private List<HitContext> hits = List.of();
        private int attacks;

        Probe(GameTestHelper helper, AABB box, PathNode start) {
            super(Holder.direct(new AttachmentEntityType<>(Lyra.rl("test_collision"), () -> null)));
            this.box = box;
            setOwner(FakePlayerFactory.getMinecraft(helper.getLevel()));
            getTargetCache().tick();
            init(start);
        }

        @Override
        public @NotNull AABB getHitbox() {
            return box;
        }

        @Override
        public void onCollisionAttack(List<HitContext> hitContexts) {
            attacks++;
            hits = hitContexts;
        }
    }

    public static void skewEdgesRequireCrossAxisTest(GameTestHelper helper) {
        OBB obb = new OBB(Vec3.ZERO, new Vec3(0.5, 0.5, 4), 45, 45, 0);
        AABB target = new AABB(-2, -0.25, -0.25, -1, 0.75, 0.75);
        helper.assertTrue(obb.getBoundingBox().intersects(target), "overlapping bounds");
        helper.assertTrue(!obb.intersects(target), "separated edges");
        helper.assertTrue(obb.intersects(target.move(0.75, 0, 0)), "intersecting boxes");
        helper.succeed();
    }

    public static void stationaryContactIncludesTangency(GameTestHelper helper) {
        var target = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 0.5, 0.5));
        Vec3 origin = target.position();
        target.setBoundingBox(new AABB(0.5, -0.25, -0.25, 1, 0.25, 0.25).move(origin));
        var probe = new Probe(helper, new AABB(-0.5, -0.5, -0.5, 0.5, 0.5, 0.5), new PathNode(origin, 0, 0, 0));
        probe.entityCollision();
        helper.assertValueEqual(probe.hits, List.of(new IEntityCollision.HitContext(target, origin.add(0.5, 0, 0))), "tangent face");
        probe.hits = List.of();
        target.setBoundingBox(target.getBoundingBox().move(0.00001, 0, 0));
        probe.entityCollision();
        helper.assertTrue(probe.hits.isEmpty(), "separated faces");
        helper.succeed();
    }

    public static void offsetSweepKeepsNearestHitAndOrder(GameTestHelper helper) {
        var far = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 0.5, 1.5));
        var near = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 0.5, 0.5));
        Vec3 origin = near.position();
        AABB bounds = new AABB(origin, origin).inflate(0.25);
        near.setBoundingBox(bounds);
        far.setBoundingBox(bounds.move(0, 0, 1));
        var probe = new Probe(helper, new AABB(-0.125, -0.125, -2.125, 0.125, 0.125, -1.875), new PathNode(origin, 0, 0, 0));
        probe.setCurrentPathNode(new PathNode(origin.add(0, 0, 4), 0, 0, 0));
        probe.entityCollision();
        helper.assertValueEqual(probe.hits, List.of(new IEntityCollision.HitContext(near, origin),
                new IEntityCollision.HitContext(far, origin.add(0, 0, 0.75))), "closest points in distance order");
        helper.succeed();
    }

    public static void rotatingOffsetHitsBetweenEndpoints(GameTestHelper helper) {
        var target = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 0.5, 0.5));
        Vec3 origin = target.position();
        AABB box = new AABB(-0.125, -0.125, 1.875, 0.125, 0.125, 2.125);
        target.setBoundingBox(box.move(origin));
        var probe = new Probe(helper, box, new PathNode(origin, -60, 0, 0));
        probe.setCurrentPathNode(new PathNode(origin, 60, 0, 0));
        probe.entityCollision();
        helper.assertTrue(probe.hits.size() == 1 && probe.hits.getFirst().entity() == target, "mid-arc collision");
        helper.succeed();
    }

    public static void sampledPathFollowsBendInsteadOfChord(GameTestHelper helper) {
        Vec3 origin = helper.absoluteVec(new Vec3(0.5, 0.5, 0.5));
        var onSegment = helper.spawn(EntityType.ZOMBIE, new Vec3(1.5, 0.5, 1.5));
        var onChord = helper.spawn(EntityType.ZOMBIE, new Vec3(2.5, 0.5, 0.5));
        AABB box = new AABB(-0.125, -0.125, -0.125, 0.125, 0.125, 0.125);
        onSegment.setBoundingBox(box.move(onSegment.position()));
        onChord.setBoundingBox(box.move(onChord.position()));
        var probe = new Probe(helper, box, new PathNode(origin, 0, 0, 0));
        probe.setPath(PlannedPath.sample(1, 2, progress ->
                new PathNode(origin.add(4 * progress, 0, 8 * progress * (1 - progress)), 0, 0, 0)));
        probe.tickCurrentPathNode();
        probe.tickCurrentPathNode();
        helper.assertValueEqual(probe.attacks, 0, "no early attack");
        probe.tickCurrentPathNode();
        helper.assertTrue(probe.hits.size() == 1 && probe.hits.getFirst().entity() == onSegment, "only the bent path hits");
        probe.tickCurrentPathNode();
        helper.assertValueEqual(probe.attacks, 1, "no replay of the previous segment");
        helper.succeed();
    }

    public static void returnPathHitsOnceInTimeOrder(GameTestHelper helper) {
        Vec3 origin = helper.absoluteVec(new Vec3(0.5, 0.5, 0.5));
        var near = helper.spawn(EntityType.ZOMBIE, new Vec3(0.5, 0.5, 1.5));
        var far = helper.spawn(EntityType.ZOMBIE, new Vec3(3, 0.5, 0.5));
        AABB box = new AABB(-0.25, -0.25, -0.25, 0.25, 0.25, 0.25);
        near.setBoundingBox(box.move(near.position()));
        far.setBoundingBox(box.move(far.position()));
        PathNode start = new PathNode(origin, 0, 0, 0);
        var probe = new Probe(helper, box, start);
        probe.setPlannedPath(new PlannedPath(List.of(start.modifyPos(origin.add(0, 0, 2)))).render(0, List.of(
                new RenderKeyframe(0.01f, start.modifyPos(origin.add(3, 0, 0))),
                new RenderKeyframe(0.2f, start))));
        probe.tickCurrentPathNode();
        probe.tickCurrentPathNode();
        helper.assertValueEqual(probe.attacks, 1, "one attack for the entire tick");
        helper.assertValueEqual(probe.hits, List.of(new IEntityCollision.HitContext(far, origin.add(2.25, 0, 0)),
                new IEntityCollision.HitContext(near, origin.add(0, 0, 0.75))), "first contacts in path order");
        helper.succeed();
    }

    public static void keyframedRotationMatchesRenderPose(GameTestHelper helper) {
        Vec3 local = new Vec3(0.5, 0.5, 0.5);
        PathNode start = new PathNode(helper.absoluteVec(local), 0, 0, 0);
        AABB box = new AABB(-0.125, -0.125, 1.875, 0.125, 0.125, 2.125);
        var probe = new Probe(helper, box, start);
        probe.setPlannedPath(new PlannedPath(List.of(start)).render(0, List.of(
                new RenderKeyframe(0.25f, start.modifyEuler(90, 0, 90)))));
        probe.tickCurrentPathNode();
        Vec3 offset = new Vec3(box.getCenter().toVector3f().rotate(probe.getRenderNode(0.125f).toQuaternion()));
        var target = helper.spawn(EntityType.ZOMBIE, local.add(offset));
        target.setBoundingBox(new AABB(target.position(), target.position()).inflate(0.0625));
        probe.tickCurrentPathNode();
        helper.assertTrue(probe.hits.size() == 1 && probe.hits.getFirst().entity() == target, "interpolated rotation");
        helper.succeed();
    }

    public static void teleportKeepsLast32Blocks(GameTestHelper helper) {
        Vec3 local = new Vec3(0.5, 0.5, 0.5);
        var landing = helper.spawn(EntityType.ZOMBIE, local);
        var edge = helper.spawn(EntityType.ZOMBIE, local.add(0, 32, 0));
        var outside = helper.spawn(EntityType.ZOMBIE, local.add(0, 33, 0));
        AABB box = new AABB(-0.25, -0.25, -0.25, 0.25, 0.25, 0.25);
        for (var target : List.of(landing, edge, outside)) {
            target.setBoundingBox(box.move(target.position()));
        }
        PathNode end = new PathNode(landing.position(), 0, 0, 0);
        var probe = new Probe(helper, box, end);
        for (int distance : new int[]{32, 1024}) {
            probe.init(end.modifyPos(end.pos().add(0, distance, 0)));
            probe.setCurrentPathNode(end);
            probe.hits = List.of();
            probe.entityCollision();
            helper.assertValueEqual(probe.hits, List.of(new IEntityCollision.HitContext(edge, edge.position()),
                    new IEntityCollision.HitContext(landing, end.pos().add(0, 0.25, 0))), "landing segment at " + distance);
        }
        probe.init(end);
        probe.setRenderKeyframes(List.of(new RenderKeyframe(0, end),
                new RenderKeyframe(0.5f, end.modifyPos(end.pos().add(0, 1024, 0))), new RenderKeyframe(1, end)));
        probe.entityCollision();
        helper.assertValueEqual(probe.hits.stream().map(IEntityCollision.HitContext::entity).toList(),
                List.of(landing, edge), "return path with a distant intermediate frame");
        helper.succeed();
    }

    public static void teleportScalesWholeCurveWithoutChangingPath(GameTestHelper helper) {
        Vec3 local = new Vec3(0.5, 0.5, 0.5);
        PathNode end = new PathNode(helper.absoluteVec(local), 0, 0, 0);
        PathNode start = end.modifyPos(end.pos().add(0, 128, 0));
        var target = helper.spawn(EntityType.ZOMBIE, local.add(1, 24, 0.5));
        AABB box = new AABB(-0.125, -0.125, -0.125, 0.125, 0.125, 0.125);
        target.setBoundingBox(box.move(target.position()));
        var probe = new Probe(helper, box, start);
        var bend = new RenderKeyframe(0.25f, start.modifyPos(end.pos().add(8, 64, 4)));
        probe.setPlannedPath(new PlannedPath(List.of(end)).render(0, List.of(bend)));
        probe.tickCurrentPathNode();
        probe.entityCollision();
        helper.assertTrue(probe.hits.size() == 1 && probe.hits.getFirst().entity() == target, "scaled bend");
        helper.assertValueEqual(probe.getHistoryNodes().getFirst(), start, "unchanged history");
        helper.assertValueEqual(probe.getCurrentPathNode(), end, "unchanged destination");
        helper.assertValueEqual(probe.getRenderKeyframes().get(1), bend, "unchanged render frame");
        helper.succeed();
    }

    public static void blockCollisionKeepsOnlyTravelledBend(GameTestHelper helper) {
        class Walker extends GroundMinion implements IEntityCollision<Walker> {
            private List<HitContext> hits = List.of();

            Walker() {
                super(Holder.direct(new AttachmentEntityType<>(Lyra.rl("test_walker"), () -> null)));
                setOwner(FakePlayerFactory.getMinecraft(helper.getLevel()));
                getTargetCache().tick();
            }

            @Override
            public int getSearchDistance() {
                return 0;
            }

            @Override
            public @NotNull AABB getHitbox() {
                return getBlockCollisionBox();
            }

            @Override
            public void onCollisionAttack(List<HitContext> hitContexts) {
                hits = hitContexts;
            }
        }
        var walker = new Walker();
        Vec3 local = new Vec3(0.5, 12, 0.5);
        Vec3 origin = helper.absoluteVec(local);
        PathNode start = new PathNode(origin, 0, 0, 0);
        PathNode end = start.modifyPos(origin.add(4, 0, 0));
        var before = helper.spawn(EntityType.ZOMBIE, local.add(0, 0, 2));
        helper.spawn(EntityType.ZOMBIE, local.add(3, 0, 2));
        var frames = List.of(new RenderKeyframe(0.25f, start.modifyPos(origin.add(0, 0, 2))),
                new RenderKeyframe(0.75f, start.modifyPos(origin.add(4, 0, 2))));
        BlockPos chord = new BlockPos(2, 12, 0);
        BlockPos bend = new BlockPos(2, 12, 2);
        var chordState = helper.getBlockState(chord);
        var bendState = helper.getBlockState(bend);
        helper.assertTrue(bendState.isAir(), "clear bend before placing the wall");
        try {
            helper.setBlock(chord, Blocks.STONE);
            walker.init(start);
            walker.setCurrentPathNode(end);
            walker.setRenderKeyframes(frames);
            walker.blockCollision();
            helper.assertValueEqual(walker.getCurrentPathNode(), end, "avoid obstacle on chord");
            helper.setBlock(bend, Blocks.STONE);
            walker.tickCurrentPathNode();
            helper.assertTrue(walker.getPos().distanceTo(origin.add(1.2, 0, 2)) < 0.00001, "stop at first blocked segment");
            helper.assertTrue(walker.hits.size() == 1 && walker.hits.getFirst().entity() == before, "no hits beyond the wall");
        } finally {
            helper.setBlock(chord, chordState);
            helper.setBlock(bend, bendState);
        }
        helper.succeed();
    }

    public static void teleportChecksOnlyBlocksNearLanding(GameTestHelper helper) {
        var minion = new GroundMinion(Holder.direct(new AttachmentEntityType<>(Lyra.rl("test_ground"), () -> null))) {
            @Override
            public int getSearchDistance() {
                return 0;
            }
        };
        minion.setOwner(FakePlayerFactory.getMinecraft(helper.getLevel()));
        Vec3 landing = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
        minion.init(new PathNode(landing.add(0, 64, 0), 0, 0, 0));
        minion.setCurrentPathNode(new PathNode(landing, 0, 0, 0));
        BlockPos far = new BlockPos(0, 40, 0);
        BlockPos near = new BlockPos(0, 4, 0);
        var farState = helper.getBlockState(far);
        var nearState = helper.getBlockState(near);
        try {
            helper.setBlock(far, Blocks.STONE);
            helper.setBlock(near, Blocks.STONE);
            minion.blockCollision();
        } finally {
            helper.setBlock(far, farState);
            helper.setBlock(near, nearState);
        }
        helper.assertValueEqual(minion.getPos(), landing.add(0, 4, 0), "near floor instead of distant floor");
        helper.succeed();
    }
}
