package com.weirdchronicles.entity.ai;

import com.weirdchronicles.entity.EntityHealthService;
import com.weirdchronicles.entity.WeirdBossEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * AI Goal driving BOSS signature skills, exact skill-index-synced GeckoLib 4 animations,
 * and Phase-2 enrage (< 50% effective virtual/vanilla HP).
 */
public class BossSkillGoal extends Goal {
    private final WeirdBossEntity boss;
    private int cooldownTicks = 60;
    private boolean phase2Triggered = false;

    public BossSkillGoal(WeirdBossEntity boss) {
        this.boss = boss;
    }

    @Override
    public boolean canUse() {
        return boss.getTarget() != null && boss.getTarget().isAlive();
    }

    @Override
    public void tick() {
        LivingEntity target = boss.getTarget();
        if (target == null || !(boss.level() instanceof ServerLevel sl)) return;

        boolean enraged = EntityHealthService.getEffectiveHealthRatio(boss) <= 0.5;
        if (enraged && !phase2Triggered) {
            phase2Triggered = true;
            boss.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1200, 1));
            boss.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 1));
        }

        if (--cooldownTicks > 0) return;
        cooldownTicks = enraged ? 55 : 90;

        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(boss.getType());
        String path = key != null ? key.getPath() : "";
        List<BossSkillRegistry.BossSkill> skills = BossSkillRegistry.getSkills(path);
        if (!skills.isEmpty()) {
            int chosenIdx = boss.getRandom().nextInt(skills.size());
            // Synchronize skill index directly with the matching attack animation clip
            boss.playAttackAnim(chosenIdx);
            skills.get(chosenIdx).execute(boss, target, sl, enraged);
        }
    }
}
