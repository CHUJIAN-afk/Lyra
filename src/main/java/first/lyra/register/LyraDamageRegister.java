package first.lyra.register;

import first.lyra.Lyra;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.data.DatapackBuiltinEntriesProvider;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.Set;

public class LyraDamageRegister {

    public static final ResourceKey<DamageType> Summon = ResourceKey.create(Registries.DAMAGE_TYPE, Lyra.rl("summon"));

    public static void init(IEventBus modBus) {
        modBus.addListener((GatherDataEvent event) -> {
            RegistrySetBuilder builder = new RegistrySetBuilder()
                    .add(Registries.DAMAGE_TYPE, ctx -> ctx.register(Summon, new DamageType("minion", DamageScaling.NEVER, 0.0F)));
            event.getGenerator().addProvider(event.includeServer(),
                    new DatapackBuiltinEntriesProvider(event.getGenerator().getPackOutput(), event.getLookupProvider(), builder, Set.of(Lyra.MODID)));
        });
    }

    public static Holder<DamageType> getDamageTypeHolder(ResourceKey<DamageType> resourceKey, Level level) {
        Registry<DamageType> damageTypes = level.registryAccess().registry(Registries.DAMAGE_TYPE).orElse(null);
        if (damageTypes != null) {
            Holder.Reference<DamageType> holder = damageTypes.getHolder(resourceKey).orElse(null);
            if (holder != null) {
                return holder;
            }
        }
        return level.damageSources().generic().typeHolder();
    }

    public static DamageSource getDamageSource(ResourceKey<DamageType> resourceKey, Level level) {
        Registry<DamageType> damageTypes = level.registryAccess().registry(Registries.DAMAGE_TYPE).orElse(null);
        if (damageTypes != null) {
            Holder.Reference<DamageType> holder = damageTypes.getHolder(resourceKey).orElse(null);
            if (holder != null) {
                return new DamageSource(holder, null, null, null);
            }
        }
        return level.damageSources().generic();
    }
}
