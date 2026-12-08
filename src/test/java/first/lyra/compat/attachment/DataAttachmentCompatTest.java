package first.lyra.compat.attachment;

import com.mojang.serialization.Codec;
import first.lyra.Lyra;
import first.lyra.MinecraftTestBootstrap;
import first.lyra.compat.network.ByteBufCodecs;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import first.lyra.compat.registry.LyraCompatRegistries;
import first.lyra.compat.registry.LyraRegistryView;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** 验证独立实现的 1.21.1 数据附件系统的默认构造、NBT 持久化、死亡保留、自定义拷贝与网络同步。 */
class DataAttachmentCompatTest {

    private static final class DummyHolder implements IAttachmentHolder {
        private final String name;
        private int dirtyMarks;
        private final AttachmentStorage storage = new AttachmentStorage();

        private DummyHolder(String name) {
            this.name = name;
        }

        @Override
        public void lyra$markAttachmentDirty() {
            dirtyMarks++;
        }

        @Override
        public AttachmentStorage lyra$getAttachments() {
            return storage;
        }

        @Override
        public AttachmentStorage lyra$getAttachmentsOrNull() {
            return storage;
        }
    }

    private AttachmentType<Integer> persistentScore;
    private AttachmentType<String> deathKeptTitle;
    private AttachmentType<AtomicInteger> customSerialized;
    private AttachmentType<String> holderBound;
    private AttachmentType<Integer> syncedCounter;

    @BeforeAll
    static void bootstrap() {
        MinecraftTestBootstrap.ensureBootstrapped();
    }

    @BeforeEach
    void setup() {
        LyraCompatRegistries.ATTACHMENT_TYPES.clearFallbackForTest();

        persistentScore = AttachmentType.builder(() -> 10)
                .serialize(Codec.INT)
                .build();
        deathKeptTitle = AttachmentType.builder(() -> "novice")
                .serialize(Codec.STRING)
                .copyOnDeath()
                .build();
        customSerialized = AttachmentType.builder(() -> new AtomicInteger(0))
                .serialize(new IAttachmentSerializer<>() {
                    @Override
                    public AtomicInteger read(IAttachmentHolder holder, Tag tag, @Nullable RegistryAccess access) {
                        return new AtomicInteger(((IntTag) tag).getAsInt());
                    }

                    @Override
                    public Tag write(AtomicInteger attachment, @Nullable RegistryAccess access) {
                        return IntTag.valueOf(attachment.get());
                    }
                })
                .copyOnDeath()
                .copyHandler((value, holder, access) -> new AtomicInteger(value.get() + 100))
                .build();
        holderBound = AttachmentType.builder(holder -> "owner:" + ((DummyHolder) holder).name).build();
        syncedCounter = AttachmentType.builder(() -> 0)
                .sync(new AttachmentSyncHandler<>() {
                    @Override
                    public void write(@NotNull RegistryFriendlyByteBuf buf, Integer attachment, boolean initialSync) {
                        buf.writeBoolean(initialSync);
                        buf.writeVarInt(attachment);
                    }

                    @Override
                    public @Nullable Integer read(@NotNull IAttachmentHolder holder, @NotNull RegistryFriendlyByteBuf buf, @Nullable Integer previousValue) {
                        boolean initial = buf.readBoolean();
                        int incoming = buf.readVarInt();
                        if (incoming < 0) {
                            return null;
                        }
                        return initial ? incoming : (previousValue == null ? incoming : previousValue + incoming);
                    }
                })
                .build();

        LyraCompatRegistries.ATTACHMENT_TYPES.registerFallback(Lyra.rl("test_score"), persistentScore);
        LyraCompatRegistries.ATTACHMENT_TYPES.registerFallback(Lyra.rl("test_title"), deathKeptTitle);
        LyraCompatRegistries.ATTACHMENT_TYPES.registerFallback(Lyra.rl("test_custom"), customSerialized);
        LyraCompatRegistries.ATTACHMENT_TYPES.registerFallback(Lyra.rl("test_synced"), syncedCounter);
    }

    @AfterEach
    void tearDown() {
        LyraCompatRegistries.ATTACHMENT_TYPES.clearFallbackForTest();
    }

    @Test
    void persistentMutationsMarkHolderButLoadingDoesNot() {
        DummyHolder holder = new DummyHolder("owner");
        holder.setData(holderBound, "session");
        holder.setData(persistentScore, 27);
        assertEquals(1, holder.dirtyMarks);
        CompoundTag saved = holder.storage.serializeNBT(null);
        DummyHolder restored = new DummyHolder("loaded");
        restored.storage.deserializeNBT(saved, restored, null);
        assertEquals(27, restored.getData(persistentScore));
        assertEquals(0, restored.dirtyMarks);
        restored.removeData(persistentScore);
        restored.removeData(persistentScore);
        assertEquals(1, restored.dirtyMarks);
    }

    @Test
    void lazyDefaultCreationAndHolderBoundFactory() {
        DummyHolder holder = new DummyHolder("alice");
        assertFalse(holder.hasData(persistentScore));
        assertEquals(Optional.empty(), holder.getExistingData(persistentScore));

        assertEquals(10, holder.getData(persistentScore));
        assertTrue(holder.hasData(persistentScore));
        assertEquals(Optional.of(10), holder.getExistingData(persistentScore));

        assertEquals("owner:alice", holder.getData(holderBound));
        assertEquals(10, holder.setData(persistentScore, 99));
        assertEquals(99, holder.removeData(persistentScore));
        assertFalse(holder.hasData(persistentScore));
    }

    @Test
    void nbtPersistenceRoundTripSkipsTransientAttachments() {
        DummyHolder source = new DummyHolder("bob");
        source.setData(persistentScore, 250);
        source.setData(deathKeptTitle, "champion");
        source.getData(customSerialized).set(77);
        source.getData(holderBound); // 非持久化附件

        CompoundTag saved = source.lyra$getAttachments().serializeNBT(null);
        assertNotNull(saved);
        assertEquals(3, saved.size(), "Only serializable attachments should be written to NBT");

        DummyHolder target = new DummyHolder("bob_reloaded");
        target.lyra$getAttachments().deserializeNBT(saved, target, null);
        assertEquals(250, target.getData(persistentScore));
        assertEquals("champion", target.getData(deathKeptTitle));
        assertEquals(77, target.getData(customSerialized).get());
        assertFalse(target.hasData(holderBound));
    }

    @Test
    void copyOnDeathAndCustomCopyHandlerSemantics() {
        DummyHolder original = new DummyHolder("player");
        original.setData(persistentScore, 50);
        original.setData(deathKeptTitle, "legend");
        original.getData(customSerialized).set(5);

        // 非死亡克隆（例如末地返回）：应复制所有可序列化附件。
        DummyHolder dimClone = new DummyHolder("player_end");
        original.lyra$getAttachments().copyTo(dimClone.lyra$getAttachments(), dimClone, null, false);
        assertEquals(50, dimClone.getData(persistentScore));
        assertEquals("legend", dimClone.getData(deathKeptTitle));
        assertEquals(105, dimClone.getData(customSerialized).get(), "Custom copyHandler must take precedence");

        // 死亡重生：只保留标记了 copyOnDeath() 的附件。
        DummyHolder respawnClone = new DummyHolder("player_respawn");
        original.lyra$getAttachments().copyTo(respawnClone.lyra$getAttachments(), respawnClone, null, true);
        assertFalse(respawnClone.hasData(persistentScore), "Non-copyOnDeath attachment must not survive death");
        assertEquals("legend", respawnClone.getData(deathKeptTitle));
        assertEquals(105, respawnClone.getData(customSerialized).get());
    }

    @Test
    void attachmentSyncEncodeAndClientHandle() {
        DummyHolder clientHolder = new DummyHolder("client");
        ResourceLocation id = Lyra.rl("test_synced");

        byte[] initialPacket = AttachmentStorage.encodeSync(syncedCounter.syncHandler(), 20, true, null);
        AttachmentStorage.handleClientSync(clientHolder, id, true, initialPacket, null);
        assertEquals(20, clientHolder.getData(syncedCounter));

        // 增量同步应携带客户端旧值 previousValue。
        byte[] deltaPacket = AttachmentStorage.encodeSync(syncedCounter.syncHandler(), 7, false, null);
        AttachmentStorage.handleClientSync(clientHolder, id, false, deltaPacket, null);
        assertEquals(27, clientHolder.getData(syncedCounter));

        // syncHandler.read 返回 null 时移除附件。
        byte[] removePacket = AttachmentStorage.encodeSync(syncedCounter.syncHandler(), -1, false, null);
        AttachmentStorage.handleClientSync(clientHolder, id, false, removePacket, null);
        assertFalse(clientHolder.hasData(syncedCounter));

        // 验证 StreamCodec 快捷构建的同步处理器。
        AttachmentType<String> streamSynced = AttachmentType.builder(() -> "")
                .sync(ByteBufCodecs.STRING_UTF8)
                .build();
        ResourceLocation streamId = Lyra.rl("test_stream_synced");
        LyraCompatRegistries.ATTACHMENT_TYPES.registerFallback(streamId, streamSynced);
        byte[] msg = AttachmentStorage.encodeSync(streamSynced.syncHandler(), "hello_lyra", true, null);
        AttachmentStorage.handleClientSync(clientHolder, streamId, true, msg, null);
        assertEquals("hello_lyra", clientHolder.getData(streamSynced));
    }

    @Test
    void registryViewFallbackLookupAndIndexing() {
        LyraRegistryView<String> view = new LyraRegistryView<>(ResourceKey.createRegistryKey(Lyra.rl("test_view")));
        ResourceLocation first = Lyra.rl("first");
        ResourceLocation second = Lyra.rl("second");
        view.registerFallback(first, "one");
        view.registerFallback(second, "two");

        assertEquals("one", view.get(first));
        assertEquals(second, view.getKey("two"));
        assertEquals(0, view.getId("one"));
        assertEquals(1, view.getId("two"));
        assertEquals("two", view.byId(1));
        assertNull(view.byId(99));
        assertTrue(view.containsKey(first));
        assertEquals("one", view.getHolder(first).orElseThrow().value());
        assertEquals("two", view.getHolder(1).orElseThrow().value());
        assertEquals(2, view.entrySet().size());
    }
}
