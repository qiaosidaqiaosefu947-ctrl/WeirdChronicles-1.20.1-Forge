package com.weirdchronicles.registry;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.effect.WeirdMobEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, WeirdChroniclesMod.MOD_ID);

    public static final RegistryObject<MobEffect> CORPSE_TALISMAN = EFFECTS.register("corpse_talisman", () -> new WeirdMobEffect("corpse_talisman", MobEffectCategory.HARMFUL, 0xFFFFFF));
    public static final RegistryObject<MobEffect> DUMPLING = EFFECTS.register("dumpling", () -> new WeirdMobEffect("dumpling", MobEffectCategory.BENEFICIAL, 0xFFFFFF));
    public static final RegistryObject<MobEffect> FOX_TAIL = EFFECTS.register("fox_tail", () -> new WeirdMobEffect("fox_tail", MobEffectCategory.BENEFICIAL, 0xFFFFFF));
    public static final RegistryObject<MobEffect> GOSSIP_COMPASS = EFFECTS.register("gossip_compass", () -> new WeirdMobEffect("gossip_compass", MobEffectCategory.BENEFICIAL, 0xFFFFFF));
    public static final RegistryObject<MobEffect> IMMUNITY_MIASMA = EFFECTS.register("immunity_miasma", () -> new WeirdMobEffect("immunity_miasma", MobEffectCategory.BENEFICIAL, 0xFFFFFF));
    public static final RegistryObject<MobEffect> MIASMA = EFFECTS.register("miasma", () -> new WeirdMobEffect("miasma", MobEffectCategory.HARMFUL, 0xFFFFFF));
    public static final RegistryObject<MobEffect> SPRING_AEGIS = EFFECTS.register("spring_aegis", () -> new WeirdMobEffect("spring_aegis", MobEffectCategory.BENEFICIAL, 0xFFFFFF));
    public static final RegistryObject<MobEffect> TIGER_BONE = EFFECTS.register("tiger_bone", () -> new WeirdMobEffect("tiger_bone", MobEffectCategory.BENEFICIAL, 0xFFFFFF));
}
