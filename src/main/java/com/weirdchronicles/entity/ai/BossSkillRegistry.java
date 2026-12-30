package com.weirdchronicles.entity.ai;

import com.weirdchronicles.combat.CombatCooldowns;
import com.weirdchronicles.effect.WeirdParticleEffects;
import com.weirdchronicles.entity.WeirdBossEntity;
import com.weirdchronicles.entity.WeirdMonsterEntity;
import com.weirdchronicles.entity.WeirdPetEntity;
import com.weirdchronicles.entity.WeirdProjectileEntity;
import com.weirdchronicles.registry.ModEffects;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Modular BOSS skill registry with authentic Bedrock damage scales,专属召唤物,
 * and Zhongkui 50,000 vs broken zhongkui_s 5,000 defense-break disparity (R10 R9-UNFIXED-02).
 */
public final class BossSkillRegistry {
    @FunctionalInterface
    public interface BossSkill {
        void execute(WeirdBossEntity boss, LivingEntity target, ServerLevel level, boolean enraged);
    }

    public static final float ZHONGKUI_UNBROKEN_SKILL_DAMAGE = 50000.0f;
    public static final float ZHONGKUI_BROKEN_SKILL_DAMAGE = 5000.0f;

    private static final Map<String, List<BossSkill>> BOSS_SKILLS = new HashMap<>();

    static {
        // Boar King (封豕): Charge Dash + Knockback Slam
        BOSS_SKILLS.put("boar_king", List.of(
            BossSkillRegistry::chargeDash,
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 5.5, enr ? 120f : 80f, 1.4)
        ));

        // Red Tiger (赤虎): Fierce Leap + Roar Weakness
        BOSS_SKILLS.put("red_tiger", List.of(
            BossSkillRegistry::chargeDash,
            (b, t, sl, enr) -> {
                shockwaveSlam(b, sl, 6.0, enr ? 150f : 100f, 1.1);
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, enr ? 2 : 1));
            }
        ));

        // Peach Fairy (桃灵妖): Summon Rattan Vines + Petal Wave
        BOSS_SKILLS.put("peach_fairy", List.of(
            (b, t, sl, enr) -> {
                WeirdParticleEffects.spawn(sl, "weird_chronicles:peach_fairy_spawn0", b.getX(), b.getY() + 1.0, b.getZ(), 20, 1.2);
                summonMinions(b, sl, "rattan", enr ? 3 : 2);
            },
            (b, t, sl, enr) -> swordWave(b, t, sl, enr ? 200f : 140f, 12)
        ));

        // Sworder / Evil Sworder (剑魔 / 邪剑仙): Piercing Sword Waves + Knockback Roar
        BOSS_SKILLS.put("sworder", List.of(
            (b, t, sl, enr) -> {
                spawnSkillProjectile(b, t, sl, ModEntities.SWORDER_EFFECT.get(), enr ? 300f : 200f, 1.5f);
                swordWave(b, t, sl, enr ? 300f : 200f, 14);
            },
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 6.0, enr ? 260f : 180f, 1.6)
        ));
        BOSS_SKILLS.put("evil_sworder", List.of(
            (b, t, sl, enr) -> {
                spawnSkillProjectile(b, t, sl, ModEntities.EVIL_SWORDER_SWORD.get(), enr ? 520f : 380f, 1.6f);
                swordWave(b, t, sl, enr ? 520f : 380f, 16);
            },
            (b, t, sl, enr) -> {
                Vec3 look = t.getLookAngle().multiply(1, 0, 1);
                Vec3 back = look.lengthSqr() > 1e-4 ? look.normalize().scale(-1.8) : new Vec3(-1.8, 0, 0);
                b.teleportTo(t.getX() + back.x, t.getY(), t.getZ() + back.z);
                sl.playSound(null, b.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 1.0f);
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY() + 1.0, t.getZ(), 4, 0.3, 0.3, 0.3, 0.0);
                if (isValidBossSkillTarget(t)) {
                    t.hurt(sl.damageSources().mobAttack(b), enr ? 500f : 360f);
                }
            },
            (b, t, sl, enr) -> summonMinions(b, sl, "sword_soul", enr ? 3 : 2),
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 7.0, enr ? 450f : 320f, 1.8)
        ));

        // Chain Iron Man / Chain Iron Beast (守门人 / 链铁兽): Pull + Heavy Slam
        BOSS_SKILLS.put("chain_iron_man", List.of(
            (b, t, sl, enr) -> chainPull(b, t, sl, enr ? 500f : 350f),
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 6.5, enr ? 480f : 340f, 1.5)
        ));
        BOSS_SKILLS.put("chain_iron_beast", List.of(
            (b, t, sl, enr) -> chainPull(b, t, sl, enr ? 850f : 600f),
            BossSkillRegistry::chargeDash,
            (b, t, sl, enr) -> {
                WeirdParticleEffects.spawn(sl, "weird_chronicles:chain_knockback_roar", b.getX(), b.getY() + 0.8, b.getZ(), 28, 1.6);
                shockwaveSlam(b, sl, 8.0, enr ? 800f : 560f, 2.0);
            }
        ));

        // Drought Demon (旱魃): Summon 3-color zombies (white/green/red) + Mud DoT Zone + Miasma Pulse
        BOSS_SKILLS.put("drought_demon", List.of(
            (b, t, sl, enr) -> {
                spawnSkillProjectile(b, t, sl, ModEntities.DROUGHT_DEMON_SKILL.get(), enr ? 380f : 260f, 1.3f);
                Vec3 center = t.position();
                float dmg = enr ? 320f : 220f;
                for (int s = 0; s < 5; s++) {
                    CombatCooldowns.schedule(s * 20 + 1, () -> {
                        WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_mud", center.x, center.y + 0.5, center.z, 18, 1.8);
                        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, 8, 4, 8), BossSkillRegistry::isValidBossSkillTarget)) {
                            e.hurt(sl.damageSources().mobAttack(b), dmg);
                            e.addEffect(new MobEffectInstance(ModEffects.MIASMA.get(), 80, 0));
                        }
                    });
                }
            },
            (b, t, sl, enr) -> {
                summonMinions(b, sl, "zombie_white", 1);
                summonMinions(b, sl, "zombie_green", 1);
                summonMinions(b, sl, "zombie_red", 1);
                shockwaveSlam(b, sl, 6.5, enr ? 360f : 240f, 1.4);
            }
        ));

        // Disaster Fox (祸狐): Summon 6 cursed fans (fan) + Slowness Curse + Flame Wave
        BOSS_SKILLS.put("disaster_fox", List.of(
            (b, t, sl, enr) -> {
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, enr ? 4 : 2));
                WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_fire", b.getX(), b.getY() + 1.0, b.getZ(), 20, 0.8);
                spawnSkillProjectile(b, t, sl, ModEntities.DISASTER_FOX_SWORD_EFFECT.get(), enr ? 650f : 450f, 1.5f);
                swordWave(b, t, sl, enr ? 650f : 450f, 14);
            },
            (b, t, sl, enr) -> {
                summonCursedFans(b, sl);
                shockwaveSlam(b, sl, 6.5, enr ? 550f : 380f, 1.4);
            }
        ));

        // Black Fox (玄狐): Fires 3 soul_fire projectiles + curse
        BOSS_SKILLS.put("black_fox", List.of(
            (b, t, sl, enr) -> {
                for (int i = 0; i < 3; i++) {
                    final int delay = i * 4;
                    CombatCooldowns.schedule(delay + 1, () -> {
                        if (b.isAlive() && t.isAlive()) {
                            spawnSkillProjectile(b, t, sl, ModEntities.SOUL_FIRE.get(), enr ? 320f : 220f, 1.4f);
                        }
                    });
                }
                t.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
            }
        ));

        // Nianshow (年兽): Explosive Lunge + Roar
        BOSS_SKILLS.put("nianshow", List.of(
            (b, t, sl, enr) -> {
                WeirdParticleEffects.spawn(sl, "weird_chronicles:firecracker_large_projectile", b.getX(), b.getY() + 1.0, b.getZ(), 22, 1.0);
                spawnSkillProjectile(b, t, sl, ModEntities.NIANSHOW_JN.get(), enr ? 750f : 500f, 1.4f);
                chargeDash(b, t, sl, enr);
            },
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 7.5, enr ? 720f : 480f, 1.8)
        ));

        // Zhongkui (未破防钟馗): 50,000 lethal judgment roar + 4 soul minions (forces talisman_soul_annihilate break)
        BOSS_SKILLS.put("zhongkui", List.of(
            (b, t, sl, enr) -> {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                if (bolt != null) {
                    bolt.moveTo(t.getX(), t.getY(), t.getZ());
                    sl.addFreshEntity(bolt);
                }
                WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_soul_damage_projectile", t.getX(), t.getY() + 0.6, t.getZ(), 28, 1.2);
                shockwaveSlam(b, sl, 8.0, ZHONGKUI_UNBROKEN_SKILL_DAMAGE, 2.0);
                summonMinions(b, sl, "soul", 4);
            }
        ));

        // Zhongkui_s (破防后钟馗): 5,000 judgment lightning + 4 soul minions + sword wave
        BOSS_SKILLS.put("zhongkui_s", List.of(
            (b, t, sl, enr) -> {
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
                if (bolt != null) {
                    bolt.moveTo(t.getX(), t.getY(), t.getZ());
                    sl.addFreshEntity(bolt);
                }
                WeirdParticleEffects.spawn(sl, "weird_chronicles:talisman_soul_damage_projectile", t.getX(), t.getY() + 0.6, t.getZ(), 24, 1.0);
                t.hurt(sl.damageSources().mobAttack(b), ZHONGKUI_BROKEN_SKILL_DAMAGE);
                summonMinions(b, sl, "soul", 4);
            },
            (b, t, sl, enr) -> swordWave(b, t, sl, enr ? 3200f : 2200f, 16)
        ));

        // Island Master (岛主): 8-block Poison Aura + Sword Wave
        BOSS_SKILLS.put("island_master", List.of(
            (b, t, sl, enr) -> {
                AABB aura = b.getBoundingBox().inflate(8.0);
                sl.sendParticles(ParticleTypes.SNEEZE, b.getX(), b.getY() + 1.0, b.getZ(), 32, 3.0, 0.8, 3.0, 0.03);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, aura, BossSkillRegistry::isValidBossSkillTarget)) {
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 120, enr ? 3 : 2));
                    e.hurt(sl.damageSources().mobAttack(b), enr ? 260f : 180f);
                }
            },
            (b, t, sl, enr) -> swordWave(b, t, sl, enr ? 280f : 190f, 14)
        ));

        // A Song (阿松): Fierce Dash + Heavy Slam
        BOSS_SKILLS.put("a_song", List.of(
            BossSkillRegistry::chargeDash,
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 6.0, enr ? 400f : 280f, 1.6)
        ));

        // Demon Tree Spirit (千年树妖): Summon Rattan + Root Shockwave
        BOSS_SKILLS.put("demon_tree_spirit", List.of(
            (b, t, sl, enr) -> {
                summonMinions(b, sl, "rattan", enr ? 3 : 2);
                shockwaveSlam(b, sl, 7.0, enr ? 380f : 260f, 1.5);
            }
        ));

        // Stele Spirit (碑灵): Suppressing Slam + Weakness/Slowness
        BOSS_SKILLS.put("stele_spirit", List.of(
            (b, t, sl, enr) -> {
                shockwaveSlam(b, sl, 6.5, enr ? 450f : 320f, 1.7);
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
                t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
            }
        ));

        // Underworld Four Ministers (牛头、马面、白无常、黑无常): Soul Chain Pull + Underworld Shockwave
        List<BossSkill> underworldMinisterSkills = List.of(
            (b, t, sl, enr) -> {
                chainPull(b, t, sl, enr ? 480f : 350f);
                t.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 1));
            },
            (b, t, sl, enr) -> {
                shockwaveSlam(b, sl, 7.0, enr ? 550f : 400f, 1.6);
                t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
            }
        );
        BOSS_SKILLS.put("cow_head_man", underworldMinisterSkills);
        BOSS_SKILLS.put("horse_head_man", underworldMinisterSkills);
        BOSS_SKILLS.put("white_minister", underworldMinisterSkills);
        BOSS_SKILLS.put("black_minister", underworldMinisterSkills);

        // Jade Ender Dragon / Meteor Wither: Ranged Barrage + Shockwave
        BOSS_SKILLS.put("jade_ender_dragon", List.of(
            (b, t, sl, enr) -> {
                spawnSkillProjectile(b, t, sl, ModEntities.SWORD_SPARROW_EFFECT.get(), enr ? 620f : 440f, 1.6f);
                swordWave(b, t, sl, enr ? 620f : 440f, 18);
            },
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 8.0, enr ? 580f : 420f, 1.8)
        ));
        BOSS_SKILLS.put("meteor_wither", List.of(
            (b, t, sl, enr) -> {
                spawnSkillProjectile(b, t, sl, ModEntities.SOUL_FIRE.get(), enr ? 680f : 480f, 1.6f);
                swordWave(b, t, sl, enr ? 680f : 480f, 18);
            },
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 8.0, enr ? 640f : 460f, 1.8)
        ));
    }

    private BossSkillRegistry() {}

    public static boolean isValidBossSkillTargetClass(boolean alive, boolean isPlayer, boolean isSpectatorOrCreative,
                                                      boolean isWeirdPet, boolean isWeirdMonster, boolean hasOwner) {
        if (!alive) return false;
        if (isPlayer) return !isSpectatorOrCreative;
        if (isWeirdPet) return hasOwner;
        if (isWeirdMonster) return hasOwner;
        return false;
    }

    public static boolean isValidBossSkillTarget(LivingEntity ent) {
        if (ent == null || !ent.isAlive()) return false;
        if (ent instanceof Player p) {
            return isValidBossSkillTargetClass(true, true, p.isSpectator() || p.isCreative(), false, false, false);
        }
        if (ent instanceof WeirdPetEntity pet) {
            return isValidBossSkillTargetClass(true, false, false, true, false, pet.getOwnerUUID() != null);
        }
        if (ent instanceof WeirdMonsterEntity wm) {
            return isValidBossSkillTargetClass(true, false, false, false, true, wm.getOwnerUUID() != null);
        }
        return false;
    }

    public static boolean hasExplicitSkills(String entityPath) {
        return BOSS_SKILLS.containsKey(entityPath);
    }

    public static List<BossSkill> getSkills(String entityPath) {
        return BOSS_SKILLS.getOrDefault(entityPath, List.of(
            (b, t, sl, enr) -> shockwaveSlam(b, sl, 5.0, enr ? 180f : 120f, 1.2)
        ));
    }

    private static void chargeDash(WeirdBossEntity boss, LivingEntity target, ServerLevel sl, boolean enraged) {
        Vec3 dir = target.position().subtract(boss.position()).normalize();
        double speed = enraged ? 1.8 : 1.3;
        boss.setDeltaMovement(dir.x * speed, 0.35, dir.z * speed);
        boss.hurtMarked = true;
        sl.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.0f, 1.0f);
    }

    private static void shockwaveSlam(WeirdBossEntity boss, ServerLevel sl, double radius, float dmg, double knockback) {
        WeirdParticleEffects.spawn(sl, "minecraft:knockback_roar_particle", boss.getX(), boss.getY() + 0.5, boss.getZ(), 18, 1.2);
        sl.sendParticles(ParticleTypes.EXPLOSION, boss.getX(), boss.getY() + 0.5, boss.getZ(), 8, 1.2, 0.4, 1.2, 0.05);
        sl.playSound(null, boss.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.0f, 0.8f);
        AABB box = boss.getBoundingBox().inflate(radius);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, box, BossSkillRegistry::isValidBossSkillTarget)) {
            e.hurt(sl.damageSources().mobAttack(boss), dmg);
            Vec3 push = e.position().subtract(boss.position()).normalize().scale(knockback);
            e.push(push.x, 0.45, push.z);
        }
    }

    private static void swordWave(WeirdBossEntity boss, LivingEntity target, ServerLevel sl, float dmg, int length) {
        Vec3 start = boss.position().add(0, 1.2, 0);
        Vec3 dir = target.position().subtract(boss.position()).multiply(1, 0, 1).normalize();
        for (int i = 1; i <= length; i++) {
            final Vec3 pt = start.add(dir.scale(i));
            CombatCooldowns.schedule(i * 2, () -> {
                sl.sendParticles(ParticleTypes.SWEEP_ATTACK, pt.x, pt.y, pt.z, 2, 0.2, 0.2, 0.2, 0);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(pt, 2.2, 2.2, 2.2), BossSkillRegistry::isValidBossSkillTarget)) {
                    e.hurt(sl.damageSources().mobAttack(boss), dmg);
                }
            });
        }
    }

    private static void chainPull(WeirdBossEntity boss, LivingEntity target, ServerLevel sl, float dmg) {
        Vec3 pull = boss.position().subtract(target.position()).normalize().scale(1.4);
        target.push(pull.x, 0.35, pull.z);
        target.hurtMarked = true;
        target.hurt(sl.damageSources().mobAttack(boss), dmg);
        WeirdParticleEffects.spawn(sl, "weird_chronicles:chain", target.getX(), target.getY() + 1.0, target.getZ(), 16, 0.5);
    }

    private static void summonMinions(WeirdBossEntity boss, ServerLevel sl, String minionPath, int count) {
        EntityType<?> type = ModEntities.getById(minionPath);
        if (type == null) return;
        for (int i = 0; i < count; i++) {
            Entity m = type.create(sl);
            if (m != null) {
                double ox = (sl.random.nextDouble() - 0.5) * 6.0;
                double oz = (sl.random.nextDouble() - 0.5) * 6.0;
                m.moveTo(boss.getX() + ox, boss.getY(), boss.getZ() + oz, 0, 0);
                sl.addFreshEntity(m);
            }
        }
    }

    private static void summonCursedFans(WeirdBossEntity boss, ServerLevel sl) {
        EntityType<?> fanType = ModEntities.getById("fan");
        if (fanType == null) return;
        for (int i = 0; i < 6; i++) {
            Entity m = fanType.create(sl);
            if (m instanceof WeirdMonsterEntity fanEnt) {
                double angle = i * (Math.PI / 3.0);
                double ox = Math.cos(angle) * 2.5;
                double oz = Math.sin(angle) * 2.5;
                fanEnt.moveTo(boss.getX() + ox, boss.getY() + 1.2, boss.getZ() + oz, 0.0f, 0.0f);
                fanEnt.setVariant(i);
                fanEnt.setNoGravity(true);
                sl.addFreshEntity(fanEnt);
            }
        }
    }

    private static void spawnSkillProjectile(WeirdBossEntity boss, LivingEntity target, ServerLevel sl,
                                             EntityType<WeirdProjectileEntity> type, float dmg, float speed) {
        WeirdProjectileEntity proj = type.create(sl);
        if (proj == null) return;
        proj.setOwner(boss);
        proj.moveTo(boss.getX(), boss.getEyeY() - 0.1, boss.getZ(), boss.getYRot(), boss.getXRot());
        proj.configure("", dmg);
        Vec3 dir = target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(proj.position());
        proj.shoot(dir.x, dir.y, dir.z, speed, 1.0f);
        sl.addFreshEntity(proj);
    }
}
