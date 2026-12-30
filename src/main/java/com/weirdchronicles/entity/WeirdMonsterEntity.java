package com.weirdchronicles.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.weirdchronicles.entity.ai.DelayedMeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Set;
import java.util.UUID;

public class WeirdMonsterEntity extends WeirdGeoEntity {
    private static final EntityDataAccessor<Boolean> DATA_FZ_MODE =
            SynchedEntityData.defineId(WeirdMonsterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDimensions FZ_DIMENSIONS = EntityDimensions.fixed(0.6f, 2.0f);

    private int attackAnimCursor = 0;
    @Nullable
    private static final Set<String> PASSIVE_ENTITIES = Set.of(
            "bamboo_ghost", "branches", "fan", "pheasant", "red_fox", "squirrel", "sword_sparrow"
    );
    private UUID ownerUUID = null;

    public boolean isPassiveSpecies() {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(this.getType());
        return key != null && PASSIVE_ENTITIES.contains(key.getPath());
    }

    public WeirdMonsterEntity(EntityType<? extends PathfinderMob> type, Level level,
                              String geoFile, String textureFile, String animationFile,
                              String idleAnim, String moveAnim) {
        super(type, level, geoFile, textureFile, animationFile, idleAnim, moveAnim);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_FZ_MODE, false);
    }

    /**
     * Enables or disables Demon Seal Tower Floor 10 "fz" formation mode
     * (ported from Bedrock entities/demon.json component_groups.fz):
     * stationary, non-chasing, non-attacking, unpushable by collisions/pistons,
     * knockback-immune, 0.6x2.0 hitbox, empty loot table, still killable.
     * Floor 2 and wild demons keep fzMode=false and behave normally.
     */
    public void setFzMode(boolean fz) {
        this.entityData.set(DATA_FZ_MODE, fz);
        if (fz) {
            this.setTarget(null);
            this.getNavigation().stop();
            this.setDeltaMovement(Vec3.ZERO);
            AttributeInstance moveAttr = this.getAttribute(Attributes.MOVEMENT_SPEED);
            if (moveAttr != null) {
                moveAttr.setBaseValue(0.0D);
            }
            AttributeInstance kbAttr = this.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (kbAttr != null) {
                kbAttr.setBaseValue(1.0D);
            }
            this.setPersistenceRequired();
        }
        this.refreshDimensions();
    }

    public boolean isFzMode() {
        return this.entityData.get(DATA_FZ_MODE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_FZ_MODE.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (isFzMode()) {
            return FZ_DIMENSIONS;
        }
        return super.getDimensions(pose);
    }

    public void setOwnerUUID(@Nullable UUID uuid) {
        this.ownerUUID = uuid;
        if (uuid != null && this.getTarget() != null && uuid.equals(this.getTarget().getUUID())) {
            this.setTarget(null);
        }
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    public boolean isFriendlyTo(LivingEntity other) {
        if (other == null) return false;
        if (ownerUUID == null) return false;
        if (ownerUUID.equals(other.getUUID())) return true;
        if (other instanceof WeirdPetEntity pet && ownerUUID.equals(pet.getOwnerUUID())) return true;
        if (other instanceof WeirdMonsterEntity mob && ownerUUID.equals(mob.getOwnerUUID())) return true;
        if (other instanceof WeirdNpcEntity || other instanceof WeirdUtilityEntity) return true;
        if (other instanceof Player p) {
            Player owner = this.level().getPlayerByUUID(ownerUUID);
            if (owner != null && owner.isAlliedTo(p)) return true;
        }
        return false;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this) {
            @Override
            public boolean canUse() {
                return !WeirdMonsterEntity.this.isFzMode() && super.canUse();
            }
        });
        this.goalSelector.addGoal(2, new DelayedMeleeAttackGoal(this, 1.25D, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D) {
            @Override
            public boolean canUse() {
                return !WeirdMonsterEntity.this.isFzMode()
                        && !"fan".equals(WeirdMonsterEntity.this.getEntityIdPath())
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !WeirdMonsterEntity.this.isFzMode()
                        && !"fan".equals(WeirdMonsterEntity.this.getEntityIdPath())
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() {
                return !WeirdMonsterEntity.this.isFzMode() && super.canUse();
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return !WeirdMonsterEntity.this.isFzMode() && !WeirdMonsterEntity.this.isPassiveSpecies() && super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                target -> !this.isFzMode() && !this.isPassiveSpecies() && this.ownerUUID == null));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                target -> !this.isFzMode() && this.ownerUUID != null && !isFriendlyTo(target)
                        && (target instanceof Monster || (target instanceof WeirdMonsterEntity wm && wm.getOwnerUUID() == null))));
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (isFzMode()) {
            super.setTarget(null);
            return;
        }
        if (target != null && isFriendlyTo(target)) {
            return;
        }
        super.setTarget(target);
    }

    /** Triggers the next synced attack animation clip without dealing instant tick-0 damage. */
    public void triggerNextAttackAnim() {
        playAttackAnim(attackAnimCursor++);
    }

    /**
     * Compensates single-hit melee damage for medium/large/giant mobs whose attack cadence
     * was slowed down for clearer wind-up telegraphs:
     * Small (<1.25): 1.0x | Wild Medium: 1.15x | Boss Medium: 1.25x | Wild Large/Giant: 1.30x | Boss Large/Giant: 1.45x
     */
    public float computeSizeDamageMultiplier() {
        float maxDim = Math.max(this.getBbWidth(), this.getBbHeight());
        boolean isBoss = (this instanceof WeirdBossEntity);
        if (maxDim >= 2.2F) {
            return isBoss ? 1.45F : 1.30F;
        }
        if (maxDim >= 1.25F) {
            return isBoss ? 1.25F : 1.15F;
        }
        return 1.0F;
    }

    /** Called on the impact frame of DelayedMeleeAttackGoal to deal damage after wind-up. */
    public boolean applyDelayedMeleeDamage(Entity target) {
        if (isFzMode()) {
            return false;
        }
        if (target instanceof LivingEntity le && isFriendlyTo(le)) {
            return false;
        }
        float mult = computeSizeDamageMultiplier();
        if (mult > 1.001F) {
            AttributeInstance atkAttr = this.getAttribute(Attributes.ATTACK_DAMAGE);
            if (atkAttr != null) {
                double base = atkAttr.getBaseValue();
                atkAttr.setBaseValue(base * mult);
                try {
                    return super.doHurtTarget(target);
                } finally {
                    atkAttr.setBaseValue(base);
                }
            }
        }
        return super.doHurtTarget(target);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (isFzMode()) {
            return false;
        }
        if (target instanceof LivingEntity le && isFriendlyTo(le)) {
            return false;
        }
        playAttackAnim(attackAnimCursor++);
        return super.doHurtTarget(target);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && "fan".equals(getEntityIdPath())) {
            if (this.tickCount == 2 || this.tickCount % 80 == 0) {
                MobEffect effect;
                int amp;
                switch (Math.max(0, Math.min(5, getVariant()))) {
                    case 0 -> { effect = MobEffects.CONFUSION; amp = 0; }
                    case 1 -> { effect = MobEffects.BLINDNESS; amp = 0; }
                    case 2 -> { effect = MobEffects.DIG_SLOWDOWN; amp = 2; }
                    case 3 -> { effect = MobEffects.MOVEMENT_SLOWDOWN; amp = 2; }
                    case 4 -> { effect = MobEffects.LEVITATION; amp = 1; }
                    default -> { effect = MobEffects.WEAKNESS; amp = 2; }
                }
                for (Player p : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(32.0),
                        pl -> pl.isAlive() && !pl.isSpectator() && !pl.isCreative())) {
                    p.addEffect(new MobEffectInstance(effect, 200, amp));
                }
            }
            if (this.tickCount >= 300) {
                this.discard();
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        if (isFzMode()) {
            this.getNavigation().stop();
            if (this.getTarget() != null) {
                super.setTarget(null);
            }
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.customServerAiStep();
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (isFzMode()) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.travel(travelVector);
    }

    @Override
    public boolean isPushable() {
        return !isFzMode() && super.isPushable();
    }

    @Override
    protected void doPush(Entity entity) {
        if (isFzMode()) return;
        super.doPush(entity);
    }

    @Override
    public void push(double x, double y, double z) {
        if (isFzMode()) return;
        super.push(x, y, z);
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return isFzMode() ? PushReaction.IGNORE : super.getPistonPushReaction();
    }

    @Override
    public void knockback(double strength, double x, double z) {
        if (isFzMode()) return;
        super.knockback(strength, x, z);
    }

    @Override
    public boolean shouldDropLoot() {
        // Floor 10 fz formation demons (Bedrock loot_tables/empty.json) and player-summoned allies never drop loot
        return !isFzMode() && this.ownerUUID == null;
    }

    @Override
    protected void dropAllDeathLoot(DamageSource source) {
        if (!shouldDropLoot()) {
            return;
        }
        // Skip drops when wild/hostile mobs kill each other with no player or player-pet involvement
        boolean killedByPlayerSide = this.lastHurtByPlayerTime > 0
                || source.getEntity() instanceof Player
                || source.getEntity() instanceof WeirdPetEntity
                || (source.getEntity() instanceof WeirdMonsterEntity wm && wm.getOwnerUUID() != null);
        if (!killedByPlayerSide) {
            return;
        }
        super.dropAllDeathLoot(source);
    }

    @Override
    public boolean shouldDropExperience() {
        return !isFzMode() && super.shouldDropExperience();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerUUID != null) {
            tag.putUUID("OwnerUUID", ownerUUID);
        }
        if (isFzMode()) {
            tag.putBoolean("WeirdFzMode", true);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) {
            ownerUUID = tag.getUUID("OwnerUUID");
        }
        if (tag.getBoolean("WeirdFzMode")) {
            setFzMode(true);
        }
    }
}
