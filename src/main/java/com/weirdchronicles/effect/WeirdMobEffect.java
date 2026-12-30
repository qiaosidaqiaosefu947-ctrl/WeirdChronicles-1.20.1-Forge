package com.weirdchronicles.effect;

import com.weirdchronicles.registry.ModEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

public class WeirdMobEffect extends MobEffect {
    private final String effectId;

    public WeirdMobEffect(String effectId, MobEffectCategory category, int color) {
        super(category, color);
        this.effectId = effectId;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if ("miasma".equals(effectId) && !entity.level().isClientSide) {
            if (!entity.hasEffect(ModEffects.IMMUNITY_MIASMA.get())) {
                entity.hurt(entity.damageSources().magic(), 1.0F + amplifier);
            }
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return "miasma".equals(effectId) && duration % 20 == 0;
    }
}
