package first.lyra.compat.network;

import com.mojang.brigadier.StringReader;
import com.mojang.serialization.Codec;
import first.lyra.Lyra;
import first.lyra.MinecraftTestBootstrap;
import first.lyra.common.attachmentEntity.PathNode;
import first.lyra.common.attachmentEntity.RenderKeyframe;
import first.lyra.common.minion.MinionSlotType;
import first.lyra.common.network.CameraShakePayload;
import first.lyra.common.particle.genericParticle.GenericParticleBuilder;
import first.lyra.common.particle.genericParticle.GenericParticleOptions;
import first.lyra.utils.LyraStreamCodecs;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** 验证独立实现的 StreamCodec、ByteBufCodecs、LyraStreamCodecs、自定义 Payload 编解码与粒子压缩协议。 */
class NetworkAndCodecTest {

    private record SixTuple(boolean a, int b, long c, float d, double e, String f) {
    }

    private record SamplePayload(String key, int value) implements CustomPacketPayload {
        static final Type<SamplePayload> TYPE = new Type<>(Lyra.rl("test_sample_payload"));
        static final StreamCodec<RegistryFriendlyByteBuf, SamplePayload> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, SamplePayload::key,
                ByteBufCodecs.VAR_INT, SamplePayload::value,
                SamplePayload::new
        );

        @Override
        public @NotNull Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @BeforeAll
    static void bootstrap() {
        MinecraftTestBootstrap.ensureBootstrapped();
    }

    @AfterEach
    void cleanup() {
        LyraNetwork.clearRegistrationsForTest();
    }

    @Test
    void defaultByteArrayRoundTripsItsFullBudget() {
        byte[] data = new byte[1 << 20];
        data[data.length - 1] = 42;
        assertArrayEquals(data, roundTrip(ByteBufCodecs.BYTE_ARRAY, data));
    }

    @Test
    void byteBufCodecsRoundTripAndBounds() {
        assertRoundTrip(ByteBufCodecs.BOOL, true);
        assertRoundTrip(ByteBufCodecs.BYTE, (byte) -42);
        assertRoundTrip(ByteBufCodecs.SHORT, (short) -12345);
        assertRoundTrip(ByteBufCodecs.UNSIGNED_SHORT, 65000);
        assertRoundTrip(ByteBufCodecs.INT, Integer.MIN_VALUE);
        assertRoundTrip(ByteBufCodecs.VAR_INT, 0);
        assertRoundTrip(ByteBufCodecs.VAR_INT, 300);
        assertRoundTrip(ByteBufCodecs.VAR_INT, -123456);
        assertRoundTrip(ByteBufCodecs.LONG, 98765432101234L);
        assertRoundTrip(ByteBufCodecs.VAR_LONG, -98765432101234L);
        assertRoundTrip(ByteBufCodecs.FLOAT, 3.1415926f);
        assertRoundTrip(ByteBufCodecs.DOUBLE, -2.718281828459);
        assertArrayEquals(new byte[]{1, 2, 3, -4}, roundTrip(ByteBufCodecs.BYTE_ARRAY, new byte[]{1, 2, 3, -4}));
        assertRoundTrip(ByteBufCodecs.STRING_UTF8, "Lyra-1.20.1-中文测试");
        assertRoundTrip(ByteBufCodecs.UUID, UUID.randomUUID());
        assertRoundTrip(ByteBufCodecs.RESOURCE_LOCATION, Lyra.rl("sample/path"));
        assertRoundTrip(ByteBufCodecs.VECTOR3F, new Vector3f(1.5f, -2.5f, 3.25f));
        assertRoundTrip(ByteBufCodecs.QUATERNIONF, new Quaternionf(0.1f, 0.2f, 0.3f, 0.9f));

        assertRoundTrip(ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Optional.empty());
        assertRoundTrip(ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Optional.of("present"));
        assertRoundTrip(ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), List.of(1, 2, 3, 5, 8));

        StreamCodec<ByteBuf, Map<String, Integer>> mapCodec = ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT);
        assertRoundTrip(mapCodec, Map.of("a", 1, "b", 2));

        StreamCodec<ByteBuf, MinionSlotType> idCodec = ByteBufCodecs.idMapper(i -> MinionSlotType.values()[i], Enum::ordinal);
        assertRoundTrip(idCodec, MinionSlotType.Sentry);

        // 校验越界保护
        ByteBuf buf = Unpooled.buffer();
        try {
            assertThrows(EncoderException.class, () -> ByteBufCodecs.byteArray(2).encode(buf, new byte[]{1, 2, 3}));
            assertThrows(EncoderException.class, () -> ByteBufCodecs.stringUtf8(3).encode(buf, "abcd"));
            ByteBufCodecs.VAR_INT.encode(buf, 5);
            assertThrows(DecoderException.class, () -> ByteBufCodecs.byteArray(2).decode(buf));
        } finally {
            buf.release();
        }
    }

    @Test
    void streamCodecCompositeDispatchUnitAndCodecWrapper() {
        StreamCodec<ByteBuf, SixTuple> sixCodec = StreamCodec.composite(
                ByteBufCodecs.BOOL, SixTuple::a,
                ByteBufCodecs.VAR_INT, SixTuple::b,
                ByteBufCodecs.VAR_LONG, SixTuple::c,
                ByteBufCodecs.FLOAT, SixTuple::d,
                ByteBufCodecs.DOUBLE, SixTuple::e,
                ByteBufCodecs.STRING_UTF8, SixTuple::f,
                SixTuple::new
        );
        assertRoundTrip(sixCodec, new SixTuple(true, 7, 999L, 1.5f, 2.5, "ok"));

        StreamCodec<ByteBuf, String> unitCodec = StreamCodec.unit("const");
        assertRoundTrip(unitCodec, "const");

        StreamCodec<ByteBuf, Object> dispatchCodec = ByteBufCodecs.BOOL.dispatch(
                v -> v instanceof Integer,
                isInt -> isInt ? ByteBufCodecs.VAR_INT : ByteBufCodecs.STRING_UTF8
        );
        assertEquals(42, roundTrip(dispatchCodec, 42));
        assertEquals("text", roundTrip(dispatchCodec, "text"));

        CompoundTag nbt = new CompoundTag();
        nbt.putInt("power", 9001);
        RegistryFriendlyByteBuf rbuf = new RegistryFriendlyByteBuf(Unpooled.buffer(), null);
        try {
            ByteBufCodecs.COMPOUND_TAG.encode(rbuf, nbt);
            assertEquals(nbt, ByteBufCodecs.COMPOUND_TAG.decode(rbuf));

            StreamCodec<RegistryFriendlyByteBuf, List<String>> fromCodec = ByteBufCodecs.fromCodecWithRegistries(Codec.STRING.listOf());
            List<String> input = List.of("x", "y", "z");
            fromCodec.encode(rbuf, input);
            assertEquals(input, fromCodec.decode(rbuf));
        } finally {
            rbuf.release();
        }
    }

    @Test
    void lyraStreamCodecsRoundTrip() {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), null);
        try {
            LyraStreamCodecs.MINION_SLOT_TYPE.encode(buf, MinionSlotType.Sentry);
            assertEquals(MinionSlotType.Sentry, LyraStreamCodecs.MINION_SLOT_TYPE.decode(buf));

            Vec3 vec = new Vec3(1.25, -4.5, 9.75);
            LyraStreamCodecs.VEC_3.encode(buf, vec);
            assertEquals(vec, LyraStreamCodecs.VEC_3.decode(buf));

            PathNode node = new PathNode(vec, 45.0f, -15.0f, 30.0f);
            LyraStreamCodecs.PATH_NODE.encode(buf, node);
            assertEquals(node, LyraStreamCodecs.PATH_NODE.decode(buf));

            List<RenderKeyframe> keyframes = List.of(
                    new RenderKeyframe(0.25f, node),
                    new RenderKeyframe(0.75f, new PathNode(Vec3.ZERO, 90f, 0f, 0f))
            );
            LyraStreamCodecs.RENDER_KEYFRAMES.encode(buf, keyframes);
            assertEquals(keyframes, LyraStreamCodecs.RENDER_KEYFRAMES.decode(buf));

            Optional<UUID> someId = Optional.of(UUID.randomUUID());
            LyraStreamCodecs.OPTIONAL_UUID.encode(buf, someId);
            assertEquals(someId, LyraStreamCodecs.OPTIONAL_UUID.decode(buf));

            LyraStreamCodecs.OPTIONAL_UUID.encode(buf, Optional.empty());
            assertEquals(Optional.empty(), LyraStreamCodecs.OPTIONAL_UUID.decode(buf));
        } finally {
            buf.release();
        }
    }

    @Test
    void protocolFingerprintUsesDirectionIdAndVersionNotRegistrationOrder() {
        var event = new RegisterPayloadHandlersEvent();
        var first = event.registrar("v1");
        var second = first.versioned("v2").executesOn(HandlerThread.NETWORK);
        first.playToClient(CameraShakePayload.TYPE, CameraShakePayload.STREAM_CODEC, (p, ctx) -> {});
        second.playToServer(SamplePayload.TYPE, SamplePayload.CODEC, (p, ctx) -> {});
        String expected = LyraNetwork.protocolFingerprint();
        LyraNetwork.clearRegistrationsForTest();
        second.playToServer(SamplePayload.TYPE, SamplePayload.CODEC, (p, ctx) -> {});
        first.playToClient(CameraShakePayload.TYPE, CameraShakePayload.STREAM_CODEC, (p, ctx) -> {});
        assertEquals(expected, LyraNetwork.protocolFingerprint());
        first.playToServer(SamplePayload.TYPE, SamplePayload.CODEC, (p, ctx) -> {});
        assertNotEquals(expected, LyraNetwork.protocolFingerprint());
        LyraNetwork.clearRegistrationsForTest();
        second.playToClient(SamplePayload.TYPE, SamplePayload.CODEC, (p, ctx) -> {});
        first.playToClient(CameraShakePayload.TYPE, CameraShakePayload.STREAM_CODEC, (p, ctx) -> {});
        assertNotEquals(expected, LyraNetwork.protocolFingerprint());
    }

    @Test
    void payloadRegistrarAndLyraNetworkRoundTrip() {
        RegisterPayloadHandlersEvent event = new RegisterPayloadHandlersEvent();
        PayloadRegistrar registrar = event.registrar(Lyra.MODID).versioned("2").executesOn(HandlerThread.MAIN);
        registrar.playToClient(CameraShakePayload.TYPE, CameraShakePayload.STREAM_CODEC, (p, ctx) -> {});
        registrar.playBidirectional(SamplePayload.TYPE, SamplePayload.CODEC, (p, ctx) -> {});

        assertTrue(LyraNetwork.isClientboundRegistered(CameraShakePayload.TYPE.id()));
        assertFalse(LyraNetwork.isServerboundRegistered(CameraShakePayload.TYPE.id()));
        assertTrue(LyraNetwork.isClientboundRegistered(SamplePayload.TYPE.id()));
        assertTrue(LyraNetwork.isServerboundRegistered(SamplePayload.TYPE.id()));

        CameraShakePayload shake = new CameraShakePayload(new Vec3(10, 64, -5), 32.0f, 0.75f);
        byte[] encodedShake = LyraNetwork.encodePayload(shake, false, null);
        CustomPacketPayload decodedShake = LyraNetwork.decodePayload(CameraShakePayload.TYPE.id(), encodedShake, false, null);
        assertEquals(shake, decodedShake);

        SamplePayload sample = new SamplePayload("sync", 123);
        byte[] encodedSample = LyraNetwork.encodePayload(sample, true, null);
        CustomPacketPayload decodedSample = LyraNetwork.decodePayload(SamplePayload.TYPE.id(), encodedSample, true, null);
        assertEquals(sample, decodedSample);

        assertThrows(IllegalArgumentException.class, () -> LyraNetwork.encodePayload(shake, true, null));
    }

    @Test
    void genericParticleOptionsCompactWireCodecAndCommandDeserializer() throws Exception {
        List<GenericParticleOptions> cases = List.of(
                new GenericParticleOptions(0xFF00AA, 0xFF00AA, 20, 0.0f, 1.0f, 1.0f),
                new GenericParticleOptions(0x112233, 0x445566, 40, 0.25f, 0.92f, 0.6f),
                new GenericParticleOptions(0x80112233, 0x90445566, -1, -0.5f, 0.8f, 2.5f)
        );
        for (GenericParticleOptions option : cases) {
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), null);
            try {
                GenericParticleOptions.STREAM_CODEC.encode(buf, option);
                GenericParticleOptions decoded = GenericParticleOptions.STREAM_CODEC.decode(buf);
                assertEquals(option, decoded);
            } finally {
                buf.release();
            }

            Tag nbt = GenericParticleOptions.CODEC.encodeStart(NbtOps.INSTANCE, option).result().orElseThrow();
            GenericParticleOptions fromNbt = GenericParticleOptions.CODEC.parse(NbtOps.INSTANCE, nbt).result().orElseThrow();
            assertEquals(option, fromNbt);
        }

        GenericParticleOptions cmdTarget = new GenericParticleOptions(0xABCDEF, 0x123456, 35, 0.5f, 0.9f, 1.25f);
        String args = cmdTarget.writeToString().substring("lyra:generic".length());
        GenericParticleOptions fromCmd = GenericParticleOptions.DESERIALIZER.fromCommand(null, new StringReader(args));
        assertEquals(cmdTarget, fromCmd);

        GenericParticleOptions built = GenericParticleBuilder.create()
                .centerColor(0x00FF00)
                .edgeColor(0x0000FF)
                .lifetime(30)
                .spin(0.2f)
                .friction(0.95f)
                .scale(1.5f)
                .build();
        assertEquals(0x00FF00, built.centerColor());
        assertEquals(0x0000FF, built.edgeColor());
        assertEquals(30, built.lifetime());
        assertEquals(0.2f, built.spinSpeed(), 1e-6f);
        assertEquals(0.95f, built.friction(), 1e-6f);
        assertEquals(1.5f, built.scale(), 1e-6f);
    }

    private static <T> T roundTrip(StreamCodec<ByteBuf, T> codec, T value) {
        ByteBuf buf = Unpooled.buffer();
        try {
            codec.encode(buf, value);
            T decoded = codec.decode(buf);
            assertEquals(0, buf.readableBytes(), "StreamCodec left unread trailing bytes");
            return decoded;
        } finally {
            buf.release();
        }
    }

    private static <T> void assertRoundTrip(StreamCodec<ByteBuf, T> codec, T value) {
        assertEquals(value, roundTrip(codec, value));
    }
}
