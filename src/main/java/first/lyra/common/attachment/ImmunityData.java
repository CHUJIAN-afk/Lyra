package first.lyra.common.attachment;

import first.lyra.register.LyraAttachmentRegister;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.attachment.IAttachmentHolder;

import java.util.UUID;

public class ImmunityData {

    private final LivingEntity owner;

    public ImmunityData(IAttachmentHolder holder) {
        if (holder instanceof LivingEntity living) {
            this.owner = living;
        } else {
            throw new IllegalArgumentException("ImmunityData only supports LivingEntity");
        }
    }

    public static ImmunityData get(LivingEntity target) {
        return target.getData(LyraAttachmentRegister.ImmunityData);
    }

    private final Object2IntOpenHashMap<UUID> data = new Object2IntOpenHashMap<>();

    public void tick() {
        if (!data.isEmpty()) {
            data.replaceAll((uuid, integer) -> integer - 1);
            data.values().removeIf(v -> v <= 0);
        }
    }

    public void record(UUID uuid, int time) {
        data.put(uuid, time);
    }

    public boolean attack(DamageSource source, float amount) {
        if (!(owner.level() instanceof ServerLevel level)) {
            return false;
        }
        int invulnerableTime = owner.invulnerableTime;
        owner.invulnerableTime = 0;
        try {
            return owner.hurtServer(level, source, amount);
        } finally {
            owner.invulnerableTime = invulnerableTime;
        }
    }

    public boolean isActive(UUID uuid) {
        return data.containsKey(uuid);
    }
}
