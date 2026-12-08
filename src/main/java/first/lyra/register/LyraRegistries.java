package first.lyra.register;

import first.lyra.Lyra;
import first.lyra.common.attachmentEntity.AttachmentEntity;
import first.lyra.common.attachmentEntity.AttachmentEntityType;
import first.lyra.common.dataComponent.LyraRarity;
import first.lyra.compat.registry.LyraRegistryView;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.NewRegistryEvent;
import net.minecraftforge.registries.RegistryBuilder;

@Mod.EventBusSubscriber(modid = Lyra.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class LyraRegistries {

    public static final ResourceKey<Registry<AttachmentEntityType<? extends AttachmentEntity>>> ATTACHMENT_ENTITY_TYPE_KEY =
            ResourceKey.createRegistryKey(Lyra.rl("attachment_entity_types"));
    public static final ResourceKey<Registry<LyraRarity>> RARITIES_KEY =
            ResourceKey.createRegistryKey(Lyra.rl("rarities"));

    public static final LyraRegistryView<AttachmentEntityType<? extends AttachmentEntity>> ATTACHMENT_ENTITY_TYPES =
            new LyraRegistryView<>(ATTACHMENT_ENTITY_TYPE_KEY);
    public static final LyraRegistryView<LyraRarity> RARITIES =
            new LyraRegistryView<>(RARITIES_KEY);

    @SubscribeEvent
    public static void createRegistry(NewRegistryEvent event) {
        ATTACHMENT_ENTITY_TYPES.bind(event.create(new RegistryBuilder<AttachmentEntityType<? extends AttachmentEntity>>()
                .setName(ATTACHMENT_ENTITY_TYPE_KEY.location())));
        RARITIES.bind(event.create(new RegistryBuilder<LyraRarity>()
                .setName(RARITIES_KEY.location())));
    }

    public static void init() {
    }
}
