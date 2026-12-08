package first.lyra.compat.component;

import first.lyra.Lyra;
import first.lyra.compat.network.ByteBufCodecs;
import first.lyra.compat.registry.LyraCompatRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;

/** 常用 1.21.1 原版内置物品组件定义。 */
public final class DataComponents {

    public static final DataComponentType<Unbreakable> UNBREAKABLE = DataComponentType.<Unbreakable>builder()
            .persistent(Unbreakable.CODEC)
            .networkSynchronized(Unbreakable.STREAM_CODEC.cast())
            .build();

    public static final DataComponentType<ItemEnchantments> ENCHANTMENTS = DataComponentType.<ItemEnchantments>builder()
            .persistent(ItemEnchantments.CODEC)
            .build();

    public static final DataComponentType<ItemAttributeModifiers> ATTRIBUTE_MODIFIERS = DataComponentType.<ItemAttributeModifiers>builder()
            .build();

    public static final DataComponentType<CompoundTag> CUSTOM_DATA = DataComponentType.<CompoundTag>builder()
            .persistent(CompoundTag.CODEC)
            .networkSynchronized(ByteBufCodecs.COMPOUND_TAG.cast())
            .build();

    private static final DeferredRegister<DataComponentType<?>> REGISTER =
            DeferredRegister.create(LyraCompatRegistries.DATA_COMPONENT_TYPES_KEY, Lyra.MODID);

    static {
        registerBuiltin("unbreakable", UNBREAKABLE);
        registerBuiltin("enchantments", ENCHANTMENTS);
        registerBuiltin("attribute_modifiers", ATTRIBUTE_MODIFIERS);
        registerBuiltin("custom_data", CUSTOM_DATA);
    }

    private DataComponents() {
    }

    private static void registerBuiltin(String name, DataComponentType<?> type) {
        ResourceLocation id = new ResourceLocation(Lyra.MODID, name);
        LyraCompatRegistries.DATA_COMPONENT_TYPES.registerFallback(id, type);
        REGISTER.register(name, () -> type);
    }

    public static void init(IEventBus modBus) {
        REGISTER.register(modBus);
    }
}
