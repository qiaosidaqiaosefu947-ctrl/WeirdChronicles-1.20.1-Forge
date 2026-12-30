package com.weirdchronicles.entity.ai;

import com.weirdchronicles.entity.EntityCombatProfileRegistry;
import com.weirdchronicles.entity.WeirdMonsterEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/**
 * R12.8: Wind-up -> Impact-frame -> Recovery melee attack goal.
 * Fixes the critical MeleeAttackGoal cancellation bug where stopping navigation during wind-up
 * caused canContinueToUse() to abort before the impact frame when followingTargetEvenIfNotSeen=false.
 */
public class DelayedMeleeAttackGoal extends MeleeAttackGoal {
    private final WeirdMonsterEntity weirdMob;
    private int windupTicksRemaining = 0;
    private int recoveryTicksRemaining = 0;
    private boolean hitAppliedThisSwing = false;

    public DelayedMeleeAttackGoal(WeirdMonsterEntity mob, double speedModifier, boolean followingTargetEvenIfNotSeen) {
        super(mob, speedModifier, followingTargetEvenIfNotSeen);
        this.weirdMob = mob;
    }

    /**
     * Computes (hitDelayTicks, totalSwingCooldownTicks) from mob physical size.
     * Small (<1.25): hit @ 5t (0.25s), cooldown 18t (0.90s)
     * Medium (1.25..2.2): hit @ 7t (0.35s), cooldown 24t (1.20s)
     * Large (>=2.2): hit @ 10t (0.50s), cooldown 32t (1.60s)
     */
    public static int computeHitDelayTicks(float maxDimension) {
        if (maxDimension >= 2.2F) return 10;
        if (maxDimension >= 1.25F) return 7;
        return 5;
    }

    public static int computeAttackCooldownTicks(float maxDimension) {
        if (maxDimension >= 2.2F) return 32;
        if (maxDimension >= 1.25F) return 24;
        return 18;
    }

    @Override
    public boolean canUse() {
        return !weirdMob.isFzMode() && !weirdMob.isPassiveSpecies() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (weirdMob.isFzMode() || weirdMob.isPassiveSpecies()) {
            return false;
        }
        if (this.windupTicksRemaining > 0) {
            LivingEntity target = this.weirdMob.getTarget();
            return target != null && target.isAlive();
        }
        return super.canContinueToUse();
    }

    @Override
    public void stop() {
        super.stop();
        this.windupTicksRemaining = 0;
        this.recoveryTicksRemaining = 0;
        this.hitAppliedThisSwing = false;
    }

    @Override
    public void tick() {
        if (this.recoveryTicksRemaining > 0) {
            this.recoveryTicksRemaining--;
        }

        LivingEntity target = this.weirdMob.getTarget();
        if (this.windupTicksRemaining > 0) {
            this.windupTicksRemaining--;
            if (target != null && target.isAlive()) {
                this.weirdMob.getLookControl().setLookAt(target, 30.0F, 30.0F);
                if (this.windupTicksRemaining == 0 && !this.hitAppliedThisSwing) {
                    this.hitAppliedThisSwing = true;
                    double distSqr = this.weirdMob.getPerceivedTargetDistanceSquareForMeleeAttack(target);
                    double reachSqr = this.getAttackReachSqr(target) * 1.45D;
                    if (distSqr <= reachSqr) {
                        this.weirdMob.applyDelayedMeleeDamage(target);
                    }
                }
            }
            return;
        }

        super.tick();
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target, double distToEnemySqr) {
        if (this.windupTicksRemaining > 0 || this.recoveryTicksRemaining > 0) {
            return;
        }
        double reachSqr = this.getAttackReachSqr(target);
        if (distToEnemySqr <= reachSqr && this.isTimeToAttack()) {
            float size = Math.max(this.weirdMob.getBbWidth(), this.weirdMob.getBbHeight());
            var profile = EntityCombatProfileRegistry.get(this.weirdMob.getEntityIdPath(), size);
            int hitDelay = profile.windupTicks();
            int cooldown = profile.cooldownTicks();

            this.weirdMob.triggerNextAttackAnim();
            this.windupTicksRemaining = hitDelay;
            this.recoveryTicksRemaining = cooldown;
            this.hitAppliedThisSwing = false;
            this.resetAttackCooldown();
        }
    }
}
