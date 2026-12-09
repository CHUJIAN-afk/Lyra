package first.lyra.common.attachment;

import first.lyra.Lyra;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import first.lyra.common.attachmentEntity.AttachmentEntityType;
import first.lyra.common.attachmentEntity.SyncFieldDispatcher;
import first.lyra.common.minion.Minion;
import first.lyra.common.network.BatchedParticlesPayload;
import first.lyra.common.particle.genericParticle.GenericParticleOptions;
import io.netty.buffer.Unpooled;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;

@EventBusSubscriber(modid = Lyra.MODID)
public class SyncGameTests {
    @SubscribeEvent
    private static void registerTests(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            registry.register(Lyra.rl("particle_delta_round_trip"), SyncGameTests::particleDeltaRoundTrip);
            registry.register(Lyra.rl("attachment_frame_keeps_following_data"), SyncGameTests::attachmentFrameKeepsFollowingData);
            registry.register(Lyra.rl("fresh_tracker_does_not_consume_pending_delta"), SyncGameTests::freshTrackerDoesNotConsumePendingDelta);
            registry.register(Lyra.rl("formations_use_their_own_size_and_order"), SyncGameTests::formationsUseTheirOwnSizeAndOrder);
        });
    }

    private static RegistryFriendlyByteBuf buffer(GameTestHelper helper) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
    }

    public static void particleDeltaRoundTrip(GameTestHelper helper) {
        var options = new GenericParticleOptions(0x8080ff, 0xffffff, 24, 0.1f, 0.98f, 1f);
        var first = new BatchedParticlesPayload.Entry(options, 1, 2, 3, 0, 0.1, 0);
        var second = new BatchedParticlesPayload.Entry(options, 1, 2.5, 3, 0, 0.1, 0);
        var ordinary = new BatchedParticlesPayload.Entry(ParticleTypes.FLAME, 4, 3, 2, 0, 0, 0);
        var batch = new BatchedParticlesPayload(List.of(first, ordinary, second));
        var buf = buffer(helper);
        try {
            BatchedParticlesPayload.STREAM_CODEC.encode(buf, batch);
            helper.assertValueEqual(BatchedParticlesPayload.STREAM_CODEC.decode(buf), batch, "particle values and order");
            helper.assertValueEqual(buf.readableBytes(), 0, "consumed particle bytes");
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    public static void attachmentFrameKeepsFollowingData(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var data = new AttachmentEntityData(player);
        var sync = new AttachmentEntityData.SyncHandler();
        var buf = buffer(helper);
        try {
            sync.write(buf, data, true);
            sync.write(buf, data, false);
            buf.writeInt(37);
            helper.assertTrue(sync.read(player, buf, data) == data, "first snapshot must reuse the holder data");
            helper.assertValueEqual(AttachmentEntityData.SyncHandler.readPayload(buf).length, 1, "empty snapshot count byte");
            helper.assertValueEqual(buf.readInt(), 37, "field after attachments");
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    public static void freshTrackerDoesNotConsumePendingDelta(GameTestHelper helper) {
        int[] value = {7};
        var sender = SyncFieldDispatcher.create(fields ->
                fields.field(ByteBufCodecs.VAR_INT, () -> value[0], v -> value[0] = v));
        int[] actual = {0};
        var receiver = SyncFieldDispatcher.create(fields ->
                fields.field(ByteBufCodecs.VAR_INT, () -> actual[0], v -> actual[0] = v));
        var buf = buffer(helper);
        try {
            helper.assertTrue(sender.encodeChanges(buf, helper.getLevel(), false), "initial delta");
            receiver.decode(buf, helper.getLevel());
            helper.assertValueEqual(actual[0], 7, "initial value");
            value[0] = 23;
            sender.encode(buf, helper.getLevel(), true);
            receiver.decode(buf, helper.getLevel());
            helper.assertTrue(sender.encodeChanges(buf, helper.getLevel(), false), "existing trackers still need the delta");
            receiver.decode(buf, helper.getLevel());
            helper.assertValueEqual(actual[0], 23, "updated value");
            helper.assertTrue(!sender.encodeChanges(buf, helper.getLevel(), false), "unchanged fields stay omitted");
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    public static void formationsUseTheirOwnSizeAndOrder(GameTestHelper helper) {
        Holder<AttachmentEntityType<?>> memberType = Holder.direct(new AttachmentEntityType<>(Lyra.rl("test_minion"), () -> null));
        class Member extends Minion {
            private final long group;

            Member(long group) {
                super(memberType);
                this.group = group;
            }

            @Override
            public long getSameHash() {
                return group;
            }

            @Override
            public int getSearchDistance() {
                return 0;
            }
        }
        var a = new Member(1);
        var b = new Member(2);
        var c = new Member(1);
        AttachmentEntityData.updateMinionFormations(List.of(List.<AttachmentEntity>of(a, b, c)));
        helper.assertValueEqual(List.of(a.getOrder(), b.getOrder(), c.getOrder()), List.of(0, 0, 1), "formation order");
        helper.assertValueEqual(List.of(a.getSameSize(), b.getSameSize(), c.getSameSize()), List.of(2, 1, 2), "formation size");
        helper.succeed();
    }
}
