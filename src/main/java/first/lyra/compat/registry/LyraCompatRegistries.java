package first.lyra.compat.registry;

import first.lyra.Lyra;
import first.lyra.compat.attachment.AttachmentType;
import first.lyra.compat.component.DataComponentType;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.NewRegistryEvent;
import net.minecraftforge.registries.RegistryBuilder;

/** Lyra 独立兼容层注册表：数据附件类型与物品数据组件类型。 */
@Mod.EventBusSubscriber(modid = Lyra.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class LyraCompatRegistries {

    public static final ResourceKey<Registry<AttachmentType<?>>> ATTACHMENT_TYPES_KEY =
            ResourceKey.createRegistryKey(Lyra.rl("attachment_types"));
    public static final ResourceKey<Registry<DataComponentType<?>>> DATA_COMPONENT_TYPES_KEY =
            ResourceKey.createRegistryKey(Lyra.rl("data_component_types"));

    public static final LyraRegistryView<AttachmentType<?>> ATTACHMENT_TYPES = new LyraRegistryView<>(ATTACHMENT_TYPES_KEY);
    public static final LyraRegistryView<DataComponentType<?>> DATA_COMPONENT_TYPES = new LyraRegistryView<>(DATA_COMPONENT_TYPES_KEY);

    private LyraCompatRegistries() {
    }

    @SubscribeEvent
    public static void createRegistries(NewRegistryEvent event) {
        ATTACHMENT_TYPES.bind(event.create(new RegistryBuilder<AttachmentType<?>>()
                .setName(ATTACHMENT_TYPES_KEY.location())));
        DATA_COMPONENT_TYPES.bind(event.create(new RegistryBuilder<DataComponentType<?>>()
                .setName(DATA_COMPONENT_TYPES_KEY.location())));
    }

    public static void init() {
    }
}
