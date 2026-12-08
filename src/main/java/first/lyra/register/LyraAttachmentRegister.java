package first.lyra.register;

import com.tterrag.registrate.Registrate;
import com.tterrag.registrate.util.entry.RegistryEntry;
import first.lyra.Lyra;
import first.lyra.common.attachment.*;
import first.lyra.common.entity.EntitySyncData;
import first.lyra.compat.attachment.AttachmentType;
import first.lyra.compat.registry.LyraCompatRegistries;

public class LyraAttachmentRegister {

    private static final Registrate REGISTER = Lyra.REGISTRATE.get();

    public static final RegistryEntry<AttachmentType<AttachmentEntityData>> EntityData =
            REGISTER.simple("attachment_entity_data", LyraCompatRegistries.ATTACHMENT_TYPES_KEY, () -> AttachmentType.builder(AttachmentEntityData::new)
                    .sync(new AttachmentEntityData.SyncHandler())
                    .build());

    public static final RegistryEntry<AttachmentType<EntitySyncData>> SyncData =
            REGISTER.simple("entity_sync_data", LyraCompatRegistries.ATTACHMENT_TYPES_KEY, () -> AttachmentType.builder(EntitySyncData::new)
                    .sync(new EntitySyncData.SyncHandler())
                    .build());

    public static final RegistryEntry<AttachmentType<SummonMarkTracker>> SummonMarkData =
            REGISTER.simple("summon_mark_tracker", LyraCompatRegistries.ATTACHMENT_TYPES_KEY, () -> AttachmentType.builder(SummonMarkTracker::new)
                    .sync(new SummonMarkTracker.SyncHandler())
                    .build());

    public static final RegistryEntry<AttachmentType<ImmunityData>> ImmunityData =
            REGISTER.simple("immunity_data", LyraCompatRegistries.ATTACHMENT_TYPES_KEY, () -> AttachmentType.builder(ImmunityData::new).build());

    public static final RegistryEntry<AttachmentType<HealthData>> HealthData =
            REGISTER.simple("health_data", LyraCompatRegistries.ATTACHMENT_TYPES_KEY, () -> AttachmentType.builder(HealthData::new).build());

    public static final RegistryEntry<AttachmentType<TargetCache>> TargetCache =
            REGISTER.simple("target_cache", LyraCompatRegistries.ATTACHMENT_TYPES_KEY, () -> AttachmentType.builder(TargetCache::new).build());

    public static final RegistryEntry<AttachmentType<ParticlesData>> BatchedParticles =
            REGISTER.simple("batched_particles", LyraCompatRegistries.ATTACHMENT_TYPES_KEY, () -> AttachmentType.builder(ParticlesData::new).build());

    public static void init() {
    }
}
