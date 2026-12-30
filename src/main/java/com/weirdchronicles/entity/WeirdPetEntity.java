package com.weirdchronicles.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/**
 * Full companion pet entity with ownerUUID sync/persistence, FollowOwnerGoal
 * (with long-range teleport), owner combat target sharing, damage immunity for owned pets,
 * and wild-only soul-beast loot drops.
 */
public class WeirdPetEntity extends WeirdGeoEntity {
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(WeirdPetEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    public WeirdPetEntity(EntityType<? extends PathfinderMob> type, Level level,
                          String geoFile, String textureFile, String animationFile,
                          String idleAnim, String moveAnim) {
        super(type, level, geoFile, textureFile, animationFile, idleAnim, moveAnim);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
    }

    public void setOwnerUUID(@Nullable UUID uuid) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(uuid));
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_OWNER_UUID).orElse(null);
    }

    @Nullable
    public Player getOwner() {
        UUID id = getOwnerUUID();
        return id == null ? null : this.level().getPlayerByUUID(id);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2D, true));
        this.goalSelector.addGoal(2, new FollowOwnerGoal(this, 1.15D, 4.0F, 14.0F));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.9D));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount % 10 == 0) {
            Player owner = getOwner();
            if (owner != null && owner.isAlive()) {
                LivingEntity ownerTarget = owner.getLastHurtMob();
                if (ownerTarget == null || !ownerTarget.isAlive()) {
                    ownerTarget = owner.getLastHurtByMob();
                }
                if (ownerTarget != null && ownerTarget.isAlive() && ownerTarget != owner
                        && !(ownerTarget instanceof WeirdPetEntity) && !(ownerTarget instanceof WeirdNpcEntity)) {
                    this.setTarget(ownerTarget);
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Owned soul-talisman pets are invulnerable; wild soul-beasts can be fought/captured/killed for hunshou loot
        if (getOwnerUUID() != null && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean shouldDropLoot() {
        // Only wild soul-beasts (no owner) drop hunshou_1..5 loot
        return getOwnerUUID() == null;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        UUID owner = getOwnerUUID();
        if (owner != null) tag.putUUID("OwnerUUID", owner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) setOwnerUUID(tag.getUUID("OwnerUUID"));
    }

    private static class FollowOwnerGoal extends Goal {
        private final WeirdPetEntity pet;
        private final double speed;
        private final float startDistSq;
        private final float tpDistSq;
        private Player owner;
        private int recalcTicks;

        FollowOwnerGoal(WeirdPetEntity pet, double speed, float startDist, float tpDist) {
            this.pet = pet;
            this.speed = speed;
            this.startDistSq = startDist * startDist;
            this.tpDistSq = tpDist * tpDist;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            Player o = pet.getOwner();
            if (o == null || o.isSpectator() || o.level() != pet.level()) return false;
            if (pet.distanceToSqr(o) < startDistSq) return false;
            this.owner = o;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (owner == null || !owner.isAlive() || owner.level() != pet.level()) return false;
            return pet.distanceToSqr(owner) > 4.0D;
        }

        @Override
        public void start() {
            recalcTicks = 0;
        }

        @Override
        public void tick() {
            pet.getLookControl().setLookAt(owner, 10.0F, (float) pet.getMaxHeadXRot());
            if (--recalcTicks <= 0) {
                recalcTicks = 10;
                double distSq = pet.distanceToSqr(owner);
                if (distSq >= tpDistSq) {
                    pet.moveTo(owner.getX() + 1.0, owner.getY(), owner.getZ() + 1.0, owner.getYRot(), 0.0F);
                    pet.getNavigation().stop();
                } else {
                    pet.getNavigation().moveTo(owner, speed);
                }
            }
        }
    }
}
