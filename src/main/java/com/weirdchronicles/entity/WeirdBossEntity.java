package com.weirdchronicles.entity;

import com.weirdchronicles.entity.ai.BossSkillGoal;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

/**
 * Boss entity with BossBar, modular multi-skill AI (BossSkillGoal),
 * synced skill animations, and Phase-2 enrage (<50% HP) variant texture switch.
 */
public class WeirdBossEntity extends WeirdMonsterEntity {
    private final ServerBossEvent bossBar;
    private boolean phaseTwoTriggered = false;

    public WeirdBossEntity(EntityType<? extends PathfinderMob> type, Level level,
                           String geoFile, String textureFile, String animationFile,
                           String idleAnim, String moveAnim) {
        super(type, level, geoFile, textureFile, animationFile, idleAnim, moveAnim);
        this.bossBar = new ServerBossEvent(this.getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
        this.bossBar.setVisible(false);
        this.setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new BossSkillGoal(this));
    }

    public boolean isPhaseTwo() {
        return this.getHealth() < this.getMaxHealth() * 0.5f;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            double vMax = Math.max(1.0, EntityHealthService.getVirtualMaxHealth(this));
            double vCur = Math.max(0.0, EntityHealthService.getVirtualHealth(this));
            float ratio = (float) Math.min(1.0, vCur / vMax);
            this.bossBar.setProgress(ratio);
            if (this.tickCount % 10 == 0) {
                this.bossBar.setName(this.getDisplayName());
            }
            if (!phaseTwoTriggered && ratio < 0.5f) {
                phaseTwoTriggered = true;
                this.bossBar.setColor(BossEvent.BossBarColor.RED);
                playSummonAnim();
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1.5, getZ(), 32, 1.0, 1.2, 1.0, 0.08);
                }
            }
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        // Boss bar disabled to keep top HUD clean when multiple elite/boss mobs are nearby.
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("PhaseTwoTriggered", this.phaseTwoTriggered);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.phaseTwoTriggered = tag.getBoolean("PhaseTwoTriggered");
        if (this.phaseTwoTriggered) {
            this.bossBar.setColor(BossEvent.BossBarColor.RED);
            if (getAnimProfile().hasVariantTexture()) {
                setVariant(1);
            }
        }
    }
}
