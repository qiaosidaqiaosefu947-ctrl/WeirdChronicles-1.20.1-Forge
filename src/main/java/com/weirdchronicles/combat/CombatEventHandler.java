package com.weirdchronicles.combat;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.capability.WeirdPlayerDataProvider;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.entity.EntityBaseScaleRegistry;
import com.weirdchronicles.entity.EntityRankService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Unified combat hook porting EventManager.py:
 * bonus damage, crit (1.5 + crit_damage) with crit_hit particles, dodge (zero damage & knockback),
 * rank-tier damage suppression with god_heart exemption, bloodsuck heal,
 * shield absorption, ArtifactEffectRegistry, and PetSkillRegistry.
 * Note: Global >1024 virtual HP deduction executes downstream in EntityHealthService.onLivingDamage
 * (LivingDamageEvent, LOWEST) after vanilla armor, resistance, and absorption reductions.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class CombatEventHandler {
    private static final Map<UUID, Long> RECENT_DODGE_TICK = new ConcurrentHashMap<>();

    private CombatEventHandler() {}

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.isCanceled()) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;

        // 1. Player attacking a target
        // Exact Bedrock EventManager.py damage_pre order:
        // (1) Artifact/Pet on_attack on base weapon dmg -> (2) + attr['damage'] -> (3) * crit -> (4) * rank suppression
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && victim != attacker) {
            attacker.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                float dmg = event.getAmount();

                dmg = ArtifactEffectRegistry.applyOnAttack(attacker, victim, data, dmg);
                dmg = PetSkillRegistry.applyOnAttack(attacker, victim, data, dmg);

                dmg += (float) data.getCachedBonusDamage();

                // Crit roll: random(0..99) < crit -> int(damage * (1.5 + crit_damage))
                if (data.getCachedCrit() > 0 && attacker.getRandom().nextInt(100) < data.getCachedCrit()) {
                    dmg = (float) Math.floor(dmg * (1.5 + data.getCachedCritDamage()));
                    attacker.displayClientMessage(
                            Component.literal("§c§o会心一击! 造成" + (int) dmg + "点伤害. §7<"), true);
                    if (victim.level() instanceof ServerLevel sl) {
                        WeirdParticleEffects.spawn(sl, "weird_chronicles:crit_hit",
                                victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 14, 0.4);
                    }
                }

                // Rank suppression: player[2] + 1 - entityClass + (player[1] - entityLevel) * 0.015
                boolean hasGodHeart = false;
                for (ItemStack sp : data.getAllEquippedSpecials()) {
                    ResourceLocation rk = ForgeRegistries.ITEMS.getKey(sp.getItem());
                    if (rk != null && "weird_chronicles:god_heart".equals(rk.toString())) {
                        hasGodHeart = true;
                        break;
                    }
                }
                if (!EntityRankService.shouldIgnoreRanks(victim)) {
                    int entTier = EntityRankService.getEntityTier(victim);
                    int entLevel = EntityRankService.getEntityLevel(victim);
                    if (entTier > 0 || entLevel > 0) {
                        int pTier = hasGodHeart ? 5 : data.getRankTier();
                        int pLevel = hasGodHeart ? 999 : data.getRankLevel();
                        double addition = computeRankAddition(pTier, pLevel, entTier, entLevel);
                        dmg = applyRankSuppression(dmg, pTier, pLevel, entTier, entLevel, false);
                        if (addition <= 0.0) {
                            attacker.displayClientMessage(
                                    Component.literal("§c你的见闻阶级低于目标，攻击被完全压制!"), true);
                            event.setAmount(0.0f);
                            event.setCanceled(true);
                            return;
                        } else if (addition <= 0.5) {
                            attacker.displayClientMessage(
                                    Component.literal("§e你的见闻阶级略低于目标，伤害受到压制!"), true);
                        }
                    }
                }

                event.setAmount(Math.max(0.0f, dmg));
            });
        } else if (event.getSource().getEntity() instanceof LivingEntity mobAttacker
                && event.getSource().getDirectEntity() == mobAttacker) {
            // Original Bedrock floating melee damage range (direct melee hits only; skills/projectiles/thorns untouched)
            ResourceLocation atkKey = ForgeRegistries.ENTITY_TYPES.getKey(mobAttacker.getType());
            if (atkKey != null && WeirdChroniclesMod.MOD_ID.equals(atkKey.getNamespace())) {
                if ("zombie_qing".equals(atkKey.getPath())
                        && mobAttacker instanceof com.weirdchronicles.entity.WeirdMonsterEntity wm
                        && wm.getOwnerUUID() != null) {
                    event.setAmount(300.0f);
                } else if (EntityBaseScaleRegistry.hasAttackRange(atkKey.getPath())) {
                    int entLevel = EntityRankService.getEntityLevel(mobAttacker);
                    float rolled = EntityBaseScaleRegistry.rollRangeDamage(
                            atkKey.getPath(), entLevel, mobAttacker.getRandom()::nextInt);
                    if (rolled > 0.0f) {
                        event.setAmount(rolled);
                    }
                }
            }
        }

        // 2. Player taking damage
        if (victim instanceof ServerPlayer defender) {
            defender.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                // Dodge roll: cancel hurt & knockback + egg_destroy_emitter particle
                if (data.getCachedDodge() > 0 && defender.getRandom().nextInt(100) < data.getCachedDodge()) {
                    RECENT_DODGE_TICK.put(defender.getUUID(), defender.level().getGameTime());
                    event.setAmount(0.0f);
                    event.setCanceled(true);
                    if (defender.level() instanceof ServerLevel sl) {
                        WeirdParticleEffects.spawn(sl, "weird_chronicles:egg_destroy_emitter",
                                defender.getX(), defender.getY() + 1.0, defender.getZ(), 12, 0.4);
                    }
                    defender.displayClientMessage(Component.literal("§a§o闪避! 免疫本次伤害. §7<"), true);
                    return;
                }

                data.setLastHurtGameTime(defender.level().getGameTime());
                ArtifactEffectRegistry.applyOnHurtPre(defender, data, event.getAmount());
                float remaining = (float) data.absorbDamageWithShield(event.getAmount());
                remaining = ArtifactEffectRegistry.applyOnHurtPost(defender, data, remaining);
                event.setAmount(Math.max(0.0f, remaining));
            });
        }
    }

    /** Pure helper for rank damage multiplier so unit tests can verify ordering without Minecraft runtime. */
    public static double computeRankAddition(int pTier, int pLevel, int entTier, int entLevel) {
        return (pTier + 1 - entTier) + (pLevel - entLevel) * 0.015;
    }

    /** Pure helper applying rank suppression after artifact/pet bonuses. */
    public static float applyRankSuppression(float preRankDamage, int pTier, int pLevel,
                                             int entTier, int entLevel, boolean ignoreRanks) {
        if (ignoreRanks || (entTier <= 0 && entLevel <= 0)) return Math.max(0.0f, preRankDamage);
        double addition = computeRankAddition(pTier, pLevel, entTier, entLevel);
        if (addition <= 0.0) return 0.0f;
        return (float) Math.max(0.0, Math.floor(preRankDamage * addition));
    }

    /** Post-mitigation bloodsuck heal (runs after armor, resistance, and shield absorption). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.isCanceled() || event.getAmount() <= 0.0f) return;
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && victim != attacker) {
            attacker.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
                double bs = data.getCachedBloodsuck();
                if (bs > 0.0) {
                    double ratio = bs / 100.0;
                    float heal = (float) (event.getAmount() * Math.max(0.0, ratio));
                    if (heal > 0.0f) {
                        attacker.heal(heal);
                    }
                }
            });
        }
    }

    @SubscribeEvent
    public static void onLivingKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Long t = RECENT_DODGE_TICK.get(sp.getUUID());
            if (t != null && Math.abs(sp.level().getGameTime() - t) <= 1) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.level().isClientSide) {
            RECENT_DODGE_TICK.remove(player.getUUID());
            player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data ->
                ArtifactEffectRegistry.applyOnDeath(player, data)
            );
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        player.getCapability(WeirdPlayerDataProvider.PLAYER_DATA).ifPresent(data -> {
            ArtifactEffectRegistry.tickPeriodic(player, data);
            PetSkillRegistry.tickPeriodic(player, data);
        });
    }
}
