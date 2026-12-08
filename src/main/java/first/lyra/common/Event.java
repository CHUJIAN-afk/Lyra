package first.lyra.common;

import first.lyra.Lyra;
import first.lyra.api.MinionWeaponModifyEvent;
import first.lyra.common.attachment.*;
import first.lyra.common.attachmentEntity.AttachmentEntityDamageSource;
import first.lyra.common.dataComponent.MinionWeapon;
import first.lyra.common.summonMark.SummonMarkInstance;
import first.lyra.compat.component.ModifyDefaultComponentsEvent;
import first.lyra.register.LyraAttachmentRegister;
import first.lyra.register.LyraAttributeRegister;
import first.lyra.register.LyraDataComponentRegister;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.stream.Stream;

@Mod.EventBusSubscriber(modid = Lyra.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class Event {

    @Mod.EventBusSubscriber(modid = Lyra.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static class ModEvents {

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onModifyDefaultComponents(ModifyDefaultComponentsEvent event) {
            Stream<Item> allItems = event.getAllItems();
            allItems.forEach(item -> {
                MinionWeapon weapon = item.getDefaultInstance().get(LyraDataComponentRegister.MINION_WEAPON);
                if (weapon != null) {
                    MinionWeaponModifyEvent modifyEvent = new MinionWeaponModifyEvent(item, weapon);
                    MinecraftForge.EVENT_BUS.post(modifyEvent);
                    event.modify(item, builder -> builder.set(LyraDataComponentRegister.MINION_WEAPON.get(), modifyEvent.toMinionWeapon()));
                }
            });
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onEntityAttributeModification(EntityAttributeModificationEvent event) {
            for (EntityType<? extends LivingEntity> type : event.getTypes()) {
                event.add(type, LyraAttributeRegister.HealthRegen.get());
            }
            event.add(EntityType.PLAYER, LyraAttributeRegister.MinionMaxCount.get());
            event.add(EntityType.PLAYER, LyraAttributeRegister.SentryMaxCount.get());
            event.add(EntityType.PLAYER, LyraAttributeRegister.SummonDamage.get());
            event.add(EntityType.PLAYER, LyraAttributeRegister.SummonKnockback.get());
            event.add(EntityType.PLAYER, LyraAttributeRegister.SummonArmorPierce.get());
            event.add(EntityType.PLAYER, LyraAttributeRegister.SummonSearchRange.get());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity living = event.getEntity();
        if (!living.level().isClientSide()) {
            living.getData(LyraAttachmentRegister.HealthData).tick();
            living.getData(LyraAttachmentRegister.ImmunityData).tick();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerTickPost(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Player player = event.player;
            if (!player.level().isClientSide()) {
                player.getData(LyraAttachmentRegister.TargetCache).tick();
                player.getData(LyraAttachmentRegister.SummonMarkData).tick();
            }
            player.getData(LyraAttachmentRegister.EntityData).tick();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLevelTickPost(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ParticlesData.tick(event);
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onLivingDamagePre(LivingDamageEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        if (!target.level().isClientSide() && source instanceof AttachmentEntityDamageSource damageSource && damageSource.getEntity() instanceof Player attacker && target != attacker) {
            SummonMarkTracker tracker = attacker.getData(LyraAttachmentRegister.SummonMarkData);
            if (tracker.isTarget(target)) {
                List<SummonMarkInstance> summonMarkInstances = tracker.getSummonMarkInstances();
                for (SummonMarkInstance instance : summonMarkInstances) {
                    event.setAmount(instance.getType().damagePre(tracker, instance, target, damageSource, event.getAmount()));
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDamagePost(LivingDamageEvent event) {
        if (!event.isCanceled()) {
            LivingEntity target = event.getEntity();
            DamageSource source = event.getSource();
            Level level = target.level();
            if (!level.isClientSide()) {
                if (target instanceof Player player && source.getEntity() instanceof LivingEntity attacker && target != attacker) {
                    player.getData(LyraAttachmentRegister.TargetCache).record(attacker, 200);
                }
                if (source.getEntity() instanceof Player player && target != player) {
                    player.getData(LyraAttachmentRegister.TargetCache).record(target, 200);
                }
                if (source instanceof AttachmentEntityDamageSource damageSource) {
                    Player owner = damageSource.getOwner();
                    SummonMarkTracker tracker = owner.getData(LyraAttachmentRegister.SummonMarkData);
                    if (tracker.isTarget(target)) {
                        List<SummonMarkInstance> summonMarkInstances = tracker.getSummonMarkInstances();
                        if (source.getEntity() instanceof LivingEntity attacker && target != attacker) {
                            for (SummonMarkInstance instance : summonMarkInstances) {
                                instance.getType().damagePost(tracker, instance, target, damageSource, event.getAmount());
                            }
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeathPost(LivingDeathEvent event) {
        LivingEntity target = event.getEntity();
        DamageSource source = event.getSource();
        Level level = target.level();
        if (!event.isCanceled() && !level.isClientSide() && source instanceof AttachmentEntityDamageSource damageSource) {
            Player owner = damageSource.getOwner();
            SummonMarkTracker tracker = owner.getData(LyraAttachmentRegister.SummonMarkData);
            if (tracker.isTarget(target)) {
                List<SummonMarkInstance> summonMarkInstances = tracker.getSummonMarkInstances();
                if (source.getEntity() instanceof LivingEntity attacker && target != attacker) {
                    for (SummonMarkInstance instance : summonMarkInstances) {
                        instance.getType().kill(tracker, instance, target, damageSource);
                    }
                }
            }
        }
    }
}
