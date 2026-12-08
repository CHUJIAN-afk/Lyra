package first.lyra.compat.component;

import com.google.common.collect.Multimap;
import com.mojang.serialization.Codec;
import first.lyra.Lyra;
import first.lyra.MinecraftTestBootstrap;
import first.lyra.api.MinionWeaponModifyEvent;
import first.lyra.common.dataComponent.MinionWeapon;
import first.lyra.common.minion.MinionSlotType;
import first.lyra.compat.attribute.AttributeCompat;
import first.lyra.compat.network.ByteBufCodecs;
import first.lyra.compat.network.RegistryFriendlyByteBuf;
import first.lyra.compat.registry.LyraCompatRegistries;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** 验证独立实现的 1.21.1 物品数据组件系统的读写、持久化、默认值覆盖、移除及属性修饰器语义。 */
class DataComponentCompatTest {

    private DataComponentType<Integer> levelType;
    private DataComponentType<String> labelType;
    private DataComponentType<String> transientType;
    private DataComponentType<MinionWeapon> weaponType;

    @BeforeAll
    static void bootstrap() {
        MinecraftTestBootstrap.ensureBootstrapped();
    }

    @BeforeEach
    void setup() {
        LyraCompatRegistries.DATA_COMPONENT_TYPES.clearFallbackForTest();
        levelType = DataComponentType.<Integer>builder()
                .persistent(Codec.INT)
                .networkSynchronized(ByteBufCodecs.VAR_INT)
                .build();
        labelType = DataComponentType.<String>builder()
                .persistent(Codec.STRING)
                .networkSynchronized(ByteBufCodecs.STRING_UTF8)
                .build();
        transientType = DataComponentType.<String>builder().build();
        weaponType = DataComponentType.<MinionWeapon>builder()
                .persistent(MinionWeapon.CODEC)
                .networkSynchronized(MinionWeapon.STREAM_CODEC)
                .build();

        LyraCompatRegistries.DATA_COMPONENT_TYPES.registerFallback(Lyra.rl("test_level"), levelType);
        LyraCompatRegistries.DATA_COMPONENT_TYPES.registerFallback(Lyra.rl("test_label"), labelType);
        LyraCompatRegistries.DATA_COMPONENT_TYPES.registerFallback(Lyra.rl("test_weapon"), weaponType);
        LyraCompatRegistries.DATA_COMPONENT_TYPES.registerFallback(Lyra.rl("unbreakable"), DataComponents.UNBREAKABLE);
    }

    @AfterEach
    void tearDown() {
        LyraCompatRegistries.DATA_COMPONENT_TYPES.clearFallbackForTest();
    }

    @Test
    void dataComponentMapAndPatchOperations() {
        DataComponentMap defaults = DataComponentMap.builder()
                .set(levelType, 3)
                .set(labelType, "alpha")
                .build();

        assertEquals(3, defaults.get(levelType));
        assertEquals("alpha", defaults.get(labelType));
        assertEquals("fallback", defaults.getOrDefault(transientType, "fallback"));
        assertTrue(defaults.has(levelType));
        assertFalse(defaults.has(transientType));

        DataComponentPatch patch = DataComponentPatch.builder()
                .set(levelType, 9)
                .remove(labelType)
                .set(transientType, "runtime")
                .build();
        DataComponentMap patched = defaults.applyPatch(patch);

        assertEquals(9, patched.get(levelType));
        assertNull(patched.get(labelType));
        assertFalse(patched.has(labelType));
        assertEquals("runtime", patched.get(transientType));
        assertSame(defaults, defaults.applyPatch(DataComponentPatch.EMPTY));
    }

    @Test
    void itemComponentStoragePersistenceAndDefaultRemoval() {
        DataComponentMap defaults = DataComponentMap.builder()
                .set(levelType, 1)
                .set(labelType, "default_name")
                .build();
        AtomicReference<CompoundTag> tagRef = new AtomicReference<>(null);
        ItemComponentStorage storage = new ItemComponentStorage(() -> defaults, tagRef::get, tagRef::set);

        assertEquals(1, storage.get(levelType));
        assertEquals("default_name", storage.get(labelType));
        assertNull(tagRef.get(), "Reading default components must not allocate NBT");

        assertEquals(1, storage.set(levelType, 42));
        assertEquals("default_name", storage.remove(labelType));
        assertNotNull(tagRef.get());
        assertTrue(tagRef.get().contains(ItemComponentStorage.COMPONENTS_TAG));
        assertTrue(tagRef.get().contains(ItemComponentStorage.REMOVED_TAG));

        // 使用同一份 CompoundTag 创建全新存储实例，验证完整反序列化。
        CompoundTag savedCopy = tagRef.get().copy();
        AtomicReference<CompoundTag> reloadedRef = new AtomicReference<>(savedCopy);
        ItemComponentStorage reloaded = new ItemComponentStorage(() -> defaults, reloadedRef::get, reloadedRef::set);

        assertEquals(42, reloaded.get(levelType));
        assertNull(reloaded.get(labelType), "Explicitly removed default component must remain absent after reload");
        assertFalse(reloaded.has(labelType));

        // 重新写入被移除的默认组件后，移除标记应被清除。
        reloaded.set(labelType, "restored");
        assertEquals("restored", reloaded.get(labelType));
        assertFalse(reloadedRef.get().contains(ItemComponentStorage.REMOVED_TAG));
    }

    @Test
    void unbreakableVanillaTagInterop() {
        AtomicReference<CompoundTag> tagRef = new AtomicReference<>(null);
        ItemComponentStorage storage = new ItemComponentStorage(() -> DataComponentMap.EMPTY, tagRef::get, tagRef::set);

        storage.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        assertNotNull(tagRef.get());
        assertTrue(tagRef.get().getBoolean("Unbreakable"));
        assertTrue(storage.has(DataComponents.UNBREAKABLE));

        storage.remove(DataComponents.UNBREAKABLE);
        assertNull(tagRef.get(), "Removing last persistent component cleans up empty NBT");

        // 从原版 1.20.1 Unbreakable NBT 直接加载时，应自动映射为 DataComponents.UNBREAKABLE。
        CompoundTag vanillaTag = new CompoundTag();
        vanillaTag.putBoolean("Unbreakable", true);
        tagRef.set(vanillaTag);
        storage.markDirty();
        assertTrue(storage.has(DataComponents.UNBREAKABLE));
        assertTrue(storage.get(DataComponents.UNBREAKABLE).showInTooltip());
    }

    @Test
    void networkOnlyOverridesAndRemovalsCrossWireButNeverSave() {
        DataComponentType<Integer> networkType = DataComponentType.<Integer>builder()
                .networkSynchronized(ByteBufCodecs.VAR_INT).build();
        LyraCompatRegistries.DATA_COMPONENT_TYPES.registerFallback(Lyra.rl("wire_only"), networkType);
        DataComponentMap defaults = DataComponentMap.builder().set(networkType, 9).build();
        AtomicReference<CompoundTag> disk = new AtomicReference<>();
        ItemComponentStorage source = new ItemComponentStorage(() -> defaults, disk::get, disk::set);
        ItemComponentStorage target = new ItemComponentStorage(() -> defaults, disk::get, disk::set);
        source.set(transientType, "local-only");
        assertNull(source.encodeNetworkPatch(null));
        assertTrue(ItemComponentStorage.sameNetworkPatch(source, target));
        source.set(networkType, 42);
        assertFalse(ItemComponentStorage.sameNetworkPatch(source, target));
        target.readNetworkPatch(source.encodeNetworkPatch(null), null);
        assertEquals(42, target.get(networkType));
        assertNull(target.get(transientType));
        assertTrue(ItemComponentStorage.sameNetworkPatch(source, target));
        source.remove(networkType);
        target.readNetworkPatch(source.encodeNetworkPatch(null), null);
        assertNull(target.get(networkType));
        assertNull(disk.get());
    }

    @Test
    void transientComponentsDoNotTouchNbtAndCopyProperly() {
        AtomicReference<CompoundTag> tagRef = new AtomicReference<>(null);
        ItemComponentStorage source = new ItemComponentStorage(() -> DataComponentMap.EMPTY, tagRef::get, tagRef::set);

        source.set(transientType, "ephemeral");
        assertEquals("ephemeral", source.get(transientType));
        assertNull(tagRef.get(), "Transient component must not write to NBT");

        AtomicReference<CompoundTag> copyTagRef = new AtomicReference<>(null);
        ItemComponentStorage target = new ItemComponentStorage(() -> DataComponentMap.EMPTY, copyTagRef::get, copyTagRef::set);
        source.copyTo(target);
        assertEquals("ephemeral", target.get(transientType));
    }

    @Test
    void equipmentSlotGroupAndItemAttributeModifiers() {
        assertTrue(EquipmentSlotGroup.HAND.test(EquipmentSlot.MAINHAND));
        assertTrue(EquipmentSlotGroup.HAND.test(EquipmentSlot.OFFHAND));
        assertFalse(EquipmentSlotGroup.HAND.test(EquipmentSlot.HEAD));
        assertTrue(EquipmentSlotGroup.ARMOR.test(EquipmentSlot.CHEST));
        assertFalse(EquipmentSlotGroup.ARMOR.test(EquipmentSlot.MAINHAND));
        assertEquals(EquipmentSlotGroup.FEET, EquipmentSlotGroup.bySlot(EquipmentSlot.FEET));

        Attribute damageAttr = new RangedAttribute("attribute.lyra.test_damage", 1.0, 0.0, 1024.0);
        Attribute armorAttr = new RangedAttribute("attribute.lyra.test_armor", 0.0, 0.0, 100.0);
        ResourceLocation id1 = Lyra.rl("bonus_damage");
        ResourceLocation id2 = Lyra.rl("bonus_armor");

        ItemAttributeModifiers mods = ItemAttributeModifiers.builder()
                .add(damageAttr, AttributeCompat.create(id1, 5.0, AttributeCompat.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(armorAttr, AttributeCompat.create(id2, 3.0, AttributeCompat.ADD_VALUE), EquipmentSlotGroup.CHEST)
                .build();

        // 同属性同 ID 追加应替换旧值，不产生重复条目。
        ItemAttributeModifiers updated = mods.withModifierAdded(
                damageAttr, AttributeCompat.create(id1, 8.5, AttributeCompat.ADD_VALUE), EquipmentSlotGroup.MAINHAND
        );

        Multimap<Attribute, AttributeModifier> mainhand = updated.toMultimap(EquipmentSlot.MAINHAND);
        assertEquals(1, mainhand.size());
        assertEquals(8.5, mainhand.get(damageAttr).iterator().next().getAmount(), 1e-6);

        List<Attribute> chestAttrs = new ArrayList<>();
        updated.forEach(EquipmentSlot.CHEST, (attr, mod) -> chestAttrs.add(attr));
        assertEquals(List.of(armorAttr), chestAttrs);
    }

    @Test
    void minionWeaponCodecStreamCodecAndModifyEvent() {
        assertTrue(MinionWeapon.Empty.isEmpty());
        MinionWeapon original = new MinionWeapon(12.5f, 1.25f, 4.0f, MinionSlotType.Sentry, null);
        assertFalse(original.isEmpty());

        Tag encoded = MinionWeapon.CODEC.encodeStart(NbtOps.INSTANCE, original).result().orElseThrow();
        MinionWeapon decodedNbt = MinionWeapon.CODEC.parse(NbtOps.INSTANCE, encoded).result().orElseThrow();
        assertEquals(original, decodedNbt);

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), null);
        try {
            MinionWeapon.STREAM_CODEC.encode(buf, original);
            MinionWeapon decodedBuf = MinionWeapon.STREAM_CODEC.decode(buf);
            assertEquals(original, decodedBuf);
        } finally {
            buf.release();
        }

        MinionWeaponModifyEvent event = new MinionWeaponModifyEvent(null, original);
        event.damage = 20.0f;
        event.knockback = 2.0f;
        event.armorPierce = 6.0f;
        event.type = MinionSlotType.Minion;
        MinionWeapon modified = event.toMinionWeapon();
        assertEquals(20.0f, modified.damage());
        assertEquals(2.0f, modified.knockback());
        assertEquals(6.0f, modified.armorPierce());
        assertEquals(MinionSlotType.Minion, modified.type());
    }
}
