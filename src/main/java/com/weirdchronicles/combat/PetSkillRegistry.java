package com.weirdchronicles.combat;

import com.weirdchronicles.capability.WeirdPlayerData;
import com.weirdchronicles.entity.WeirdMonsterEntity;
import com.weirdchronicles.entity.WeirdNpcEntity;
import com.weirdchronicles.entity.WeirdPetEntity;
import com.weirdchronicles.entity.WeirdUtilityEntity;
import com.weirdchronicles.registry.ModEntities;
import com.weirdchronicles.service.PlayerAttributeService;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Modular strategy registry for all 12 Soul-Talisman Pet skills from ItemManager.py.
 * Factors repeated dash-charge and sword-wave patterns into reusable helpers.
 */
public final class PetSkillRegistry {
    @FunctionalInterface
    public interface PetAttackSkill {
        float apply(ServerPlayer player, LivingEntity target, WeirdPlayerData data, float damage, int tierIndex);
    }

    private static final Map<String, PetAttackSkill> SKILLS = new LinkedHashMap<>();

    static {
        // 3 Dash-charge pets: boar_king, sword_rhinoceros, zombie_qing (10s CD, 10% proc, 3x/4x/5x damage)
        SKILLS.put("weird_chronicles:soul_talisman_boar_king", (p, t, d, dmg, idx) -> {
            triggerLineDash(p, d, "weird_chronicles:soul_talisman_boar_king", 10, new float[]{3f, 4f, 5f}[idx], 2);
            return dmg;
        });
        SKILLS.put("weird_chronicles:soul_talisman_sword_rhinoceros", (p, t, d, dmg, idx) -> {
            triggerLineDash(p, d, "weird_chronicles:soul_talisman_sword_rhinoceros", 10, new float[]{3f, 4f, 5f}[idx], 2);
            return dmg;
        });
        SKILLS.put("weird_chronicles:soul_talisman_zombie_qing", (p, t, d, dmg, idx) -> {
            triggerLineDash(p, d, "weird_chronicles:soul_talisman_zombie_qing", 10, new float[]{3f, 4f, 5f}[idx], 2);
            return dmg;
        });

        // 2 Sword-wave pets: sword_sparrow & sworder (1s CD, 10% proc)
        SKILLS.put("weird_chronicles:soul_talisman_sword_sparrow", (p, t, d, dmg, idx) -> {
            triggerLineDash(p, d, "weird_chronicles:soul_talisman_sword_sparrow", 1, new float[]{0.5f, 0.7f, 1.0f}[idx], 1);
            return dmg;
        });
        SKILLS.put("weird_chronicles:soul_talisman_sworder", (p, t, d, dmg, idx) -> {
            triggerLineDash(p, d, "weird_chronicles:soul_talisman_sworder", 1, new float[]{1.0f, 1.5f, 2.0f}[idx], 1);
            return dmg;
        });

        // Red Tiger: applies Weakness I/II/III for 5s
        SKILLS.put("weird_chronicles:soul_talisman_red_tiger", (p, t, d, dmg, idx) -> {
            t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, idx, false, true));
            return dmg;
        });

        // Peach Fairy: 5s CD, 10% proc spawns rattan_gg vine minion
        SKILLS.put("weird_chronicles:soul_talisman_peach_fairy", (p, t, d, dmg, idx) -> {
            String key = "weird_chronicles:soul_talisman_peach_fairy";
            if (!CombatCooldowns.isCooling(p.getUUID(), key) && p.getRandom().nextInt(100) < 10 && p.level() instanceof ServerLevel sl) {
                CombatCooldowns.setCooldownSeconds(p.getUUID(), key, 5);
                EntityType<?> type = ModEntities.getById("rattan_gg");
                if (type != null) {
                    Entity vine = type.create(sl);
                    if (vine instanceof LivingEntity living) {
                        double ox = (p.getRandom().nextDouble() - 0.5) * 6.0;
                        double oz = (p.getRandom().nextDouble() - 0.5) * 6.0;
                        living.moveTo(p.getX() + ox, p.getY(), p.getZ() + oz, 0, 0);
                        var atk = living.getAttribute(Attributes.ATTACK_DAMAGE);
                        if (atk != null) atk.setBaseValue(Math.max(1.0, d.getCachedBonusDamage() * new double[]{0.3, 0.4, 0.5}[idx]));
                        if (living instanceof WeirdMonsterEntity wm) {
                            wm.setOwnerUUID(p.getUUID());
                        }
                        sl.addFreshEntity(living);
                    }
                }
            }
            return dmg;
        });

        // Chain Iron Beast: 10s CD, 10% proc AoE chain burst in 8-block radius
        SKILLS.put("weird_chronicles:soul_talisman_chain_iron_beast", (p, t, d, dmg, idx) -> {
            String key = "weird_chronicles:soul_talisman_chain_iron_beast";
            if (!CombatCooldowns.isCooling(p.getUUID(), key) && p.getRandom().nextInt(100) < 10 && p.level() instanceof ServerLevel sl) {
                CombatCooldowns.setCooldownSeconds(p.getUUID(), key, 10);
                float burstDmg = (float) Math.max(0.0, d.getCachedBonusDamage() * new float[]{5f, 7f, 10f}[idx]);
                AABB box = p.getBoundingBox().inflate(8.0);
                for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileAoETarget(p, e) && e.isAlive())) {
                    mob.hurt(p.damageSources().playerAttack(p), burstDmg);
                    sl.sendParticles(ParticleTypes.CRIT, mob.getX(), mob.getY() + 1.0, mob.getZ(), 6, 0.2, 0.2, 0.2, 0.05);
                }
            }
            return dmg;
        });

        // Drought Demon: 30s CD, 6-second mud AoE pulse in 4-block radius around target
        SKILLS.put("weird_chronicles:soul_talisman_drought_demon", (p, t, d, dmg, idx) -> {
            String key = "weird_chronicles:soul_talisman_drought_demon";
            if (!CombatCooldowns.isCooling(p.getUUID(), key) && p.level() instanceof ServerLevel sl) {
                CombatCooldowns.setCooldownSeconds(p.getUUID(), key, 30);
                Vec3 center = t.position();
                float pulseDmg = (float) Math.max(0.0, d.getCachedBonusDamage() * new float[]{0.3f, 0.4f, 0.5f}[idx]);
                for (int sec = 0; sec < 6; sec++) {
                    CombatCooldowns.schedule(sec * 20 + 1, () -> {
                        AABB box = AABB.ofSize(center, 8.0, 4.0, 8.0);
                        sl.sendParticles(ParticleTypes.SMOKE, center.x, center.y + 0.5, center.z, 12, 1.5, 0.3, 1.5, 0.02);
                        for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileAoETarget(p, e) && e.isAlive())) {
                            mob.hurt(p.damageSources().indirectMagic(p, p), pulseDmg);
                        }
                    });
                }
            }
            return dmg;
        });

        // Disaster Fox: 5%/10%/15% chance to apply Slowness X for 3s
        SKILLS.put("weird_chronicles:soul_talisman_disaster_fox", (p, t, d, dmg, idx) -> {
            if (p.getRandom().nextInt(100) < 5 * (idx + 1)) {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 9, false, true));
            }
            return dmg;
        });

        // Zhongkui: 10s CD, 10% proc random multiplier [1.0..10.0] / [3.0..10.0] / [5.0..10.0] (int truncated)
        SKILLS.put("weird_chronicles:soul_talisman_zhongkui", (p, t, d, dmg, idx) -> {
            String key = "weird_chronicles:soul_talisman_zhongkui";
            if (!CombatCooldowns.isCooling(p.getUUID(), key) && p.getRandom().nextInt(100) < 10) {
                CombatCooldowns.setCooldownSeconds(p.getUUID(), key, 10);
                int minPct = new int[]{100, 300, 500}[idx];
                float mult = (minPct + p.getRandom().nextInt(1001 - minPct)) / 100.0f;
                return (float) Math.floor(dmg * mult);
            }
            return dmg;
        });
    }

    private PetSkillRegistry() {}

    private static boolean isHostileAoETarget(ServerPlayer owner, LivingEntity e) {
        if (e == null || e == owner) return false;
        if (owner.isAlliedTo(e)) return false;
        if (e instanceof WeirdNpcEntity || e instanceof WeirdUtilityEntity) return false;
        if (e instanceof WeirdPetEntity pet && owner.getUUID().equals(pet.getOwnerUUID())) return false;
        if (e instanceof WeirdMonsterEntity mob && owner.getUUID().equals(mob.getOwnerUUID())) return false;
        return true;
    }

    private static int highTierIndex(ItemStack petStack) {
        CompoundTag tag = petStack.getTag();
        String rank = tag != null ? tag.getString("wc_rank") : "";
        return switch (rank) {
            case "nian4" -> 0;
            case "nian5" -> 1;
            case "nian6" -> 2;
            default -> -1;
        };
    }

    private static void triggerLineDash(ServerPlayer player, WeirdPlayerData data, String key, int cdSec, float mult, int stepTicks) {
        if (CombatCooldowns.isCooling(player.getUUID(), key) || player.getRandom().nextInt(100) >= 10) return;
        if (!(player.level() instanceof ServerLevel sl)) return;
        CombatCooldowns.setCooldownSeconds(player.getUUID(), key, cdSec);
        Vec3 start = player.position().add(0, 1.0, 0);
        Vec3 dir = player.getLookAngle().multiply(1, 0, 1).normalize();
        float hitDmg = (float) Math.max(0.0, data.getCachedBonusDamage() * mult);
        for (int step = 1; step <= 10; step++) {
            final Vec3 point = start.add(dir.scale(step));
            CombatCooldowns.schedule(step * stepTicks, () -> {
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, point.x, point.y, point.z, 1, 0, 0, 0, 0);
                AABB box = AABB.ofSize(point, 2.2, 2.2, 2.2);
                for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, box, e -> isHostileAoETarget(player, e) && e.isAlive())) {
                    mob.hurt(player.damageSources().playerAttack(player), hitDmg);
                }
            });
        }
    }

    public static float applyOnAttack(ServerPlayer player, LivingEntity target, WeirdPlayerData data, float damage) {
        ItemStack pet = data.getPetSlot();
        if (pet.isEmpty()) return damage;
        int idx = highTierIndex(pet);
        if (idx < 0) return damage;
        String id = PlayerAttributeService.itemId(pet);
        PetAttackSkill skill = SKILLS.get(id);
        return skill != null ? skill.apply(player, target, data, damage, idx) : damage;
    }

    public static void tickPeriodic(ServerPlayer player, WeirdPlayerData data) {
        ItemStack pet = data.getPetSlot();
        String key = "weird_chronicles:soul_talisman_nianshow";
        if (!key.equals(PlayerAttributeService.itemId(pet))) {
            CombatCooldowns.resetCounter(player.getUUID(), key);
            return;
        }
        int idx = highTierIndex(pet);
        if (idx < 0) return;
        int threshold = new int[]{7200, 4800, 3600}[idx];
        if (CombatCooldowns.incrementCounter(player.getUUID(), key) >= threshold) {
            CombatCooldowns.resetCounter(player.getUUID(), key);
            Item luckyMoney = ForgeRegistries.ITEMS.getValue(new ResourceLocation("weird_chronicles", "lucky_money"));
            if (luckyMoney != null) {
                player.getInventory().placeItemBackInInventory(new ItemStack(luckyMoney, 1));
            }
        }
    }
}
