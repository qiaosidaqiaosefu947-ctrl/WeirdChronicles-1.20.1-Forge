package com.weirdchronicles.combat;

import com.weirdchronicles.capability.WeirdPlayerData;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.entity.EntityHealthService;
import com.weirdchronicles.entity.EntityRankService;
import com.weirdchronicles.entity.WeirdMonsterEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
import com.weirdchronicles.registry.ModEntities;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.*;

/**
 * Modular strategy registry for all Artifact passives from ItemManager.py.
 * Adding a new artifact requires only registering one handler here instead of editing a god method.
 */
public final class ArtifactEffectRegistry {
    @FunctionalInterface
    public interface AttackEffect {
        float apply(ServerPlayer player, LivingEntity target, WeirdPlayerData data, float damage, int stackCount);
    }

    @FunctionalInterface
    public interface HurtPreEffect {
        void apply(ServerPlayer player, WeirdPlayerData data, float damage, int stackCount);
    }

    @FunctionalInterface
    public interface HurtPostEffect {
        float apply(ServerPlayer player, WeirdPlayerData data, float damage, int stackCount);
    }

    private static final Map<String, AttackEffect> ATTACK_EFFECTS = new LinkedHashMap<>();
    private static final Map<String, HurtPreEffect> HURT_PRE_EFFECTS = new LinkedHashMap<>();
    private static final Map<String, HurtPostEffect> HURT_POST_EFFECTS = new LinkedHashMap<>();

    static {
        // --- On-Attack Artifacts ---
        ATTACK_EFFECTS.put("weird_chronicles:black_hand", (player, target, data, dmg, count) -> {
            if (player.getRandom().nextInt(100) < 5) {
                data.addMoney(0, 100 * count);
            }
            return dmg;
        });

        ATTACK_EFFECTS.put("weird_chronicles:tiger_stick", (player, target, data, dmg, count) -> {
            if (!EntityRankService.hasRanks(target) || EntityRankService.getRankClass(target) > 0) return dmg;
            return dmg + (float) Math.floor(dmg * 0.2f * count);
        });

        ATTACK_EFFECTS.put("weird_chronicles:sword_shell", (player, target, data, dmg, count) -> {
            if (!EntityRankService.hasRanks(target) || EntityRankService.getRankClass(target) > 1) return dmg;
            return dmg + (float) Math.floor(dmg * 0.1f * count);
        });

        ATTACK_EFFECTS.put("weird_chronicles:chain_iron_strip", (player, target, data, dmg, count) -> {
            if (player.getRandom().nextInt(100) < 10) {
                double maxHp = EntityHealthService.getVirtualMaxHealth(target);
                return dmg + (float) Math.floor(maxHp * 0.01 * count);
            }
            return dmg;
        });

        ATTACK_EFFECTS.put("weird_chronicles:chain_iron_horn", (player, target, data, dmg, count) -> {
            String key = "weird_chronicles:chain_iron_horn";
            if (!CombatCooldowns.isCooling(player.getUUID(), key)) {
                CombatCooldowns.setCooldownSeconds(player.getUUID(), key, 3);
                float echoDmg = dmg;
                CombatCooldowns.schedule(10, () -> {
                    if (target.isAlive() && player.isAlive()) {
                        target.hurt(player.damageSources().playerAttack(player), echoDmg);
                    }
                });
            }
            return dmg;
        });

        ATTACK_EFFECTS.put("weird_chronicles:heroic_heart", (player, target, data, dmg, count) -> {
            if (!EntityRankService.hasRanks(target) || EntityRankService.getRankClass(target) > 1) return dmg;
            return dmg + (float) Math.floor(dmg * 0.2f * count);
        });

        // Karma: 50% chance 2x damage, 50% chance 0.5x damage
        ATTACK_EFFECTS.put("weird_chronicles:karma", (player, target, data, dmg, count) ->
            player.getRandom().nextBoolean() ? dmg * 2.0f : Math.max(0.0f, dmg / 2.0f));

        ATTACK_EFFECTS.put("weird_chronicles:suppress_evil", (player, target, data, dmg, count) -> {
            if (!EntityRankService.hasRanks(target) || EntityRankService.getRankClass(target) > 2) return dmg;
            return dmg + (float) Math.floor(dmg * 0.15f * count);
        });

        // --- On-Hurt-Pre Artifacts ---
        HURT_PRE_EFFECTS.put("weird_chronicles:revolt_heart", (player, data, dmg, count) ->
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60 * count, 0, false, true))
        );

        // Tiger Bone: 60s CD, grants (maxHP / 2) temporary shield for 3*count seconds
        HURT_PRE_EFFECTS.put("weird_chronicles:tiger_bone", (player, data, dmg, count) -> {
            String key = "weird_chronicles:tiger_bone";
            if (CombatCooldowns.isCooling(player.getUUID(), key)) return;
            CombatCooldowns.setCooldownSeconds(player.getUUID(), key, 60);
            double shieldGain = Math.max(0.0, player.getMaxHealth() / 2.0);
            data.addTempBuff(key, Map.of("shield", shieldGain), player.level().getGameTime() + 60L * count);
            data.setCurrentShield(data.getCurrentShield() + shieldGain);
        });

        HURT_PRE_EFFECTS.put("weird_chronicles:spring_aegis", (player, data, dmg, count) -> {
            String key = "weird_chronicles:spring_aegis";
            if (CombatCooldowns.isCooling(player.getUUID(), key)) return;
            CombatCooldowns.setCooldownSeconds(player.getUUID(), key, 10);
            player.heal(30.0f * count);
        });

        HURT_PRE_EFFECTS.put("weird_chronicles:corpse_talisman", (player, data, dmg, count) -> {
            String key = "weird_chronicles:corpse_talisman";
            if (CombatCooldowns.isCooling(player.getUUID(), key)) return;
            if (player.getRandom().nextInt(100) < 10 * count && player.level() instanceof ServerLevel sl) {
                CombatCooldowns.setCooldownSeconds(player.getUUID(), key, 15);
                EntityType<?> type = ModEntities.getById("zombie_qing");
                if (type != null) {
                    Entity summoned = type.create(sl);
                    if (summoned instanceof LivingEntity living) {
                        living.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
                        var hpAttr = living.getAttribute(Attributes.MAX_HEALTH);
                        if (hpAttr != null) hpAttr.setBaseValue(player.getMaxHealth() * 5.0);
                        living.setHealth(living.getMaxHealth());
                        if (living instanceof WeirdMonsterEntity wm) {
                            wm.setOwnerUUID(player.getUUID());
                        }
                        sl.addFreshEntity(living);
                    }
                }
            }
        });

        // --- On-Hurt-Post Artifacts ---
        // Fox Tail: cheat lethal damage to 1 HP + Speed III + Resistance V
        HURT_POST_EFFECTS.put("weird_chronicles:fox_tail", (player, data, dmg, count) -> {
            String key = "weird_chronicles:fox_tail";
            if (CombatCooldowns.isCooling(player.getUUID(), key)) return dmg;
            if (dmg >= player.getHealth()) {
                CombatCooldowns.setCooldownSeconds(player.getUUID(), key, Math.max(20, 140 - 20 * count));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 2, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 4, false, true));
                return Math.max(0.0f, player.getHealth() - 1.0f);
            }
            return dmg;
        });
    }

    private ArtifactEffectRegistry() {}

    public static Map<String, Integer> countEquippedArtifacts(WeirdPlayerData data) {
        Map<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < WeirdPlayerData.ARTIFACT_SLOTS; i++) {
            String id = PlayerAttributeService.itemId(data.getArtifact(i));
            if (id != null) counts.merge(id, 1, Integer::sum);
        }
        return counts;
    }

    public static float applyOnAttack(ServerPlayer player, LivingEntity target, WeirdPlayerData data, float baseDamage) {
        float dmg = baseDamage;
        // Stone Ring Sword bonus: +3% per total cultivation rank level
        if ("weird_chronicles:stone_ring_sword".equals(PlayerAttributeService.itemId(player.getMainHandItem()))) {
            dmg += (float) Math.floor(dmg * data.getTotalRankLevel() * 0.03f);
        }
        Map<String, Integer> counts = countEquippedArtifacts(data);
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            AttackEffect eff = ATTACK_EFFECTS.get(e.getKey());
            if (eff != null) {
                dmg = eff.apply(player, target, data, dmg, e.getValue());
            }
        }
        return dmg;
    }

    public static void applyOnHurtPre(ServerPlayer player, WeirdPlayerData data, float damage) {
        Map<String, Integer> counts = countEquippedArtifacts(data);
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            HurtPreEffect eff = HURT_PRE_EFFECTS.get(e.getKey());
            if (eff != null) eff.apply(player, data, damage, e.getValue());
        }
    }

    public static float applyOnHurtPost(ServerPlayer player, WeirdPlayerData data, float damage) {
        float dmg = damage;
        Map<String, Integer> counts = countEquippedArtifacts(data);
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            HurtPostEffect eff = HURT_POST_EFFECTS.get(e.getKey());
            if (eff != null) dmg = eff.apply(player, data, dmg, e.getValue());
        }
        return dmg;
    }

    public static void applyOnDeath(ServerPlayer player, WeirdPlayerData data) {
        int blastCount = countEquippedArtifacts(data).getOrDefault("weird_chronicles:blast", 0);
        if (blastCount <= 0 || !(player.level() instanceof ServerLevel sl)) return;
        float explosionDmg = player.getMaxHealth() * 10.0f * blastCount;
        AABB box = player.getBoundingBox().inflate(6.0);
        for (LivingEntity nearby : sl.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
            nearby.hurt(player.damageSources().explosion(player, player), explosionDmg);
        }
    }

    public static void tickPeriodic(ServerPlayer player, WeirdPlayerData data) {
        int scrollCount = countEquippedArtifacts(data).getOrDefault("weird_chronicles:experience_scroll", 0);
        String key = "weird_chronicles:experience_scroll";
        if (scrollCount <= 0) {
            CombatCooldowns.resetCounter(player.getUUID(), key);
            return;
        }
        int ticks = CombatCooldowns.incrementCounter(player.getUUID(), key);
        if (ticks >= 200) {
            CombatCooldowns.resetCounter(player.getUUID(), key);
            int gain = 2 * scrollCount;
            data.addRankValue(0, gain);
            onAddRanks(player, data, gain);
        }
    }

    public static int applyMoneyBonus(WeirdPlayerData data, int baseAmount) {
        int count = countEquippedArtifacts(data).getOrDefault("weird_chronicles:make_money", 0);
        if (count <= 0) return baseAmount;
        return (int) Math.floor(baseAmount * (1.0 + 0.2 * count));
    }

    /**
     * Port of ItemManager.on_add_ranks: equipped evolving artifacts absorb rank exp
     * and transform into their next stage (or stone_ring_sword) when reaching threshold.
     */
    public static void onAddRanks(ServerPlayer player, WeirdPlayerData data, int points) {
        if (points <= 0) return;
        for (int slot = 0; slot < WeirdPlayerData.ARTIFACT_SLOTS; slot++) {
            ItemStack stack = data.getArtifact(slot);
            String id = PlayerAttributeService.itemId(stack);
            if (id == null) continue;
            var evo = ConfigManager.ARTIFACT_EVOLUTIONS.get(id);
            if (evo == null) continue;
            CompoundTag tag = stack.getOrCreateTag();
            int accumulated = tag.getInt("wc_rank_progress") + points;
            tag.putInt("wc_rank_progress", accumulated);
            if (accumulated < evo.threshold()) continue;

            if ("sword".equals(evo.nextItem())) {
                Item sword = ForgeRegistries.ITEMS.getValue(new ResourceLocation("weird_chronicles", "stone_ring_sword"));
                if (sword != null) {
                    player.getInventory().placeItemBackInInventory(new ItemStack(sword, 1));
                }
                data.setArtifact(slot, ItemStack.EMPTY);
            } else {
                Item next = ForgeRegistries.ITEMS.getValue(new ResourceLocation(evo.nextItem()));
                if (next != null) {
                    data.setArtifact(slot, new ItemStack(next, 1));
                }
            }
            player.sendSystemMessage(Component.literal("§9你身上某件法宝发生了异变."));
        }
    }
}
