package first.lyra.common.builder;

import first.lyra.common.attachmentEntity.AttachmentEntityType;
import first.lyra.common.dataComponent.MinionWeapon;
import first.lyra.common.item.SummonerWeaponItem;
import first.lyra.common.minion.Minion;
import first.lyra.common.minion.MinionSlotType;
import first.lyra.register.LyraDataComponentRegister;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.apache.logging.log4j.util.TriConsumer;
import org.jetbrains.annotations.NotNull;

import java.util.function.Supplier;

/**
 * 仆从武器构建器，通过链式配置创建武器物品。
 */
public class MinionWeaponItemBuilder<T extends Minion> {

    private final Supplier<AttachmentEntityType<T>> typeSupplier;
    private float damage = 0;
    private float knockback = 0;
    private float armorPierce = 0;
    private MinionSlotType slotType = MinionSlotType.Minion;
    private Supplier<Holder<SoundEvent>> soundEventSupplier = null;
    private TriConsumer<@NotNull SummonerWeaponItem<T>, @NotNull Player, @NotNull ItemStack> summonConsumer = null;
    private TriConsumer<@NotNull SummonerWeaponItem<T>, @NotNull Player, @NotNull ItemStack> removeConsumer = null;

    public MinionWeaponItemBuilder(ResourceLocation identifier, @NotNull Supplier<AttachmentEntityType<T>> typeSupplier) {
        this.typeSupplier = typeSupplier;
    }

    public MinionWeaponItemBuilder<T> damage(float damage) {
        this.damage = damage;
        return this;
    }

    public MinionWeaponItemBuilder<T> knockback(float knockback) {
        this.knockback = knockback;
        return this;
    }

    public MinionWeaponItemBuilder<T> armorPierce(float armorPierce) {
        this.armorPierce = armorPierce;
        return this;
    }

    public MinionWeaponItemBuilder<T> slotType(MinionSlotType slotType) {
        this.slotType = slotType;
        return this;
    }

    public MinionWeaponItemBuilder<T> sound(Holder<SoundEvent> soundEventHolder) {
        this.soundEventSupplier = soundEventHolder != null ? () -> soundEventHolder : null;
        return this;
    }

    public MinionWeaponItemBuilder<T> sound(Supplier<? extends SoundEvent> soundSupplier) {
        this.soundEventSupplier = soundSupplier != null ? () -> {
            SoundEvent sound = soundSupplier.get();
            return sound != null ? Holder.direct(sound) : null;
        } : null;
        return this;
    }

    public MinionWeaponItemBuilder<T> sound(SoundEvent soundEvent) {
        this.soundEventSupplier = soundEvent != null ? () -> Holder.direct(soundEvent) : null;
        return this;
    }

    public MinionWeaponItemBuilder<T> summon(TriConsumer<SummonerWeaponItem<T>, Player, ItemStack> summonConsumer) {
        this.summonConsumer = summonConsumer;
        return this;
    }

    public MinionWeaponItemBuilder<T> remove(TriConsumer<SummonerWeaponItem<T>, Player, ItemStack> removeConsumer) {
        this.removeConsumer = removeConsumer;
        return this;
    }

    public SummonerWeaponItem<T> build(Item.Properties properties) {
        properties.stacksTo(1);
        Holder<SoundEvent> soundHolder = resolveSoundNow();
        properties.component(LyraDataComponentRegister.MINION_WEAPON, new MinionWeapon(damage, knockback, armorPierce, slotType, soundHolder));
        return new SummonerWeaponItem<>(properties, typeSupplier, summonConsumer, removeConsumer, soundEventSupplier);
    }

    private Holder<SoundEvent> resolveSoundNow() {
        if (soundEventSupplier == null) {
            return null;
        }
        try {
            return soundEventSupplier.get();
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
