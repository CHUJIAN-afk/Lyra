package first.lyra.common.minion;

import first.lyra.common.attachment.TargetCache;
import first.lyra.common.attachmentEntity.*;
import first.lyra.register.LyraAttachmentRegister;
import first.lyra.register.LyraDamageRegister;
import first.lyra.utils.LyraStreamCodecs;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public abstract class Minion extends AttachmentEntity {

    protected LivingEntity target;
    protected boolean targetChange = false;
    protected MinionSlotType slotType = MinionSlotType.None;
    protected int slotCost = 1;
    protected int order = 0;
    protected int sameSize = 1;

    public Minion(Holder<AttachmentEntityType<?>> type) {
        super(type);
    }

    public Minion(Supplier<? extends AttachmentEntityType<?>> type) {
        super(type);
    }

    public abstract int getSearchDistance();

    @Override
    protected void registerSyncFields(SyncFieldDispatcher fields) {
        super.registerSyncFields(fields);
        fields.field(LyraStreamCodecs.INT, () -> target != null ? target.getId() : -1, (level, id) -> target = level.getEntity(id) instanceof LivingEntity living ? living : null);
        fields.field(LyraStreamCodecs.MINION_SLOT_TYPE, this::getSlotType, this::setSlotType);
        fields.field(LyraStreamCodecs.INT, this::getSlotCost, this::setSlotCost);
        fields.field(LyraStreamCodecs.INT, this::getOrder, this::setOrder);
        fields.field(LyraStreamCodecs.INT, this::getSameSize, this::setSameSize);
    }

    @Override
    public @NotNull DamageSource getDamageSource() {
        return new AttachmentEntityDamageSource(LyraDamageRegister.getDamageTypeHolder(LyraDamageRegister.Summon, getLevel()), null, owner, getPos(), this);
    }

    @Override
    public boolean isAlive() {
        return owner != null && owner.isAlive();
    }

    @Override
    public void onLevelChange() {
        init(getCurrentPathNode().modifyPos(getOwner().getBoundingBox().getCenter()));
        if (slotType == MinionSlotType.Sentry) {
            setRemove();
        }
    }

    public long getSameHash() {
        return Objects.hash(this.getType()) * 43L;
    }

    public int getSlotCost() {
        return slotCost;
    }

    public int getOrder() {
        return order;
    }

    public void setOrder(int order) {
        this.order = order;
    }

    public void setSameSize(int sameSize) {
        this.sameSize = sameSize;
    }

    public void setSlotCost(int slotCost) {
        if (this.slotCost != slotCost) {
            this.slotCost = slotCost;
            if (owner != null && !owner.level().isClientSide()) {
                owner.getData(LyraAttachmentRegister.EntityData).markSlotCostChanged(this);
            }
        }
    }

    public int getSameSize() {
        return sameSize;
    }

    @Override
    public void tick() {
        super.tick();
        setTargetChange(false);
        setTarget(searchTarget());
        goalSelector.tick();
    }

    /**
     * 在仆从周围搜索有效目标
     */
    public LivingEntity searchTarget() {
        int baseDistance = getSearchDistance();
        if (baseDistance > 0 && owner != null) {
            TargetCache targetCache = getTargetCache();
            float distance = targetCache.getSummonSearchRange(owner, baseDistance);
            List<LivingEntity> targets = targetCache.getEntitiesInRadius(getPos(), distance, living -> targetCache.isTarget(living) && targetCache.isVisibility(this, living));
            if (!targets.isEmpty()) {
                return targetCache.getNewTarget(this, targets, 0, true);
            }
        }
        return null;
    }

    public LivingEntity getTarget() {
        return target;
    }

    public void setTarget(LivingEntity target) {
        if (this.target != target) {
            if (this.target != null) {
                setTargetChange(true);
            }
            if (owner instanceof ServerPlayer && !isRemove()) {
                getTargetCache().updateAssignment(this.target, target, getDamage());
            }
        }
        this.target = target;
    }

    public boolean isTargetChange() {
        return targetChange;
    }

    public void setTargetChange(boolean targetChange) {
        this.targetChange = targetChange;
    }

    public AttachmentEntityGoalSelector getGoalSelector() {
        return goalSelector;
    }

    public MinionSlotType getSlotType() {
        return slotType;
    }

    public void setSlotType(MinionSlotType slotType) {
        if (this.slotType != slotType) {
            this.slotType = slotType;
            if (owner != null && !owner.level().isClientSide()) {
                owner.getData(LyraAttachmentRegister.EntityData).markSlotCostChanged(this);
            }
        }
    }

    public SoundSource getSoundSource() {
        return owner != null ? owner.getSoundSource() : SoundSource.MASTER;
    }
}
