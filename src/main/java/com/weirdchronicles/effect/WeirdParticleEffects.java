package com.weirdchronicles.effect;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Color-matched Java 1.20.1 native particle registry covering all 41 original
 * Bedrock RP particles/weird_chronicles/*.json effects.
 */
public final class WeirdParticleEffects {
    public record ParticleProfile(String id, float r, float g, float b, float scale, ParticleOptions secondary) {}

    private static final Map<String, ParticleProfile> PROFILES = new LinkedHashMap<>();

    static {
        register("mine_sutando:bai", "bai", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:bai_hx", "bai_hx", 1.000f, 0.976f, 0.976f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:baiwan", "baiwan", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:baiwan_hx", "baiwan_hx", 0.984f, 0.592f, 0.051f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:chain", "chain", 1.000f, 1.000f, 1.000f, 1.00f, ParticleTypes.SMOKE);
        register("weird_chronicles:chain_knockback_roar", "chain_knockback_roar", 0.220f, 0.080f, 0.280f, 1.00f, ParticleTypes.SMOKE);
        register("weird_chronicles:crit_hit", "crit_hit", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:firecracker_large_projectile", "firecracker_large_projectile", 0.950f, 0.280f, 0.120f, 1.00f, ParticleTypes.FLAME);
        register("weird_chronicles:firecracker_small_projectile", "firecracker_small_projectile", 0.950f, 0.280f, 0.120f, 1.00f, ParticleTypes.FLAME);
        register("weird_chronicles:grow_sapling", "grow_sapling", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:increase_table", "increase_table", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("minecraft:knockback_roar_particle", "knockback_roar", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:peach_fairy_spawn0", "peach_fairy_spawn0", 1.000f, 0.620f, 0.720f, 1.00f, ParticleTypes.CHERRY_LEAVES);
        register("weird_chronicles:peach_fairy_spawn1", "peach_fairy_spawn1", 1.000f, 0.620f, 0.720f, 1.00f, ParticleTypes.CHERRY_LEAVES);
        register("mine_sutando:qian", "qian", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:qian_hx", "qian_hx", 0.051f, 0.984f, 0.231f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:qianwan", "qianwan", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:qianwan_hx", "qianwan_hx", 0.984f, 0.051f, 0.051f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:shiwan", "shiwan", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:shiwan_hx", "shiwan_hx", 0.984f, 0.051f, 0.945f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:soul_talisman", "soul_talisman", 0.250f, 0.850f, 0.950f, 1.00f, ParticleTypes.SOUL_FIRE_FLAME);
        register("weird_chronicles:soul_talisman_projectile", "soul_talisman_projectile", 0.250f, 0.850f, 0.950f, 1.00f, ParticleTypes.SOUL_FIRE_FLAME);
        register("weird_chronicles:talisman_agile", "talisman_agile", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_damage_projectile", "talisman_damage_projectile", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_fire", "talisman_fire", 0.950f, 0.280f, 0.120f, 1.00f, ParticleTypes.FLAME);
        register("weird_chronicles:talisman_fire_projectile", "talisman_fire_projectile", 0.950f, 0.280f, 0.120f, 1.00f, ParticleTypes.FLAME);
        register("weird_chronicles:talisman_fireproof", "talisman_fireproof", 0.950f, 0.280f, 0.120f, 1.00f, ParticleTypes.FLAME);
        register("weird_chronicles:talisman_insight", "talisman_insight", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_invisibility", "talisman_invisibility", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_mud", "talisman_mud", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_mud_projectile", "talisman_mud_projectile", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_power", "talisman_power", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_purify", "talisman_purify", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_soul_annihilate_projectile", "talisman_soul_annihilate_projectile", 0.250f, 0.850f, 0.950f, 1.00f, ParticleTypes.SOUL_FIRE_FLAME);
        register("weird_chronicles:talisman_soul_damage_projectile", "talisman_soul_damage_projectile", 0.250f, 0.850f, 0.950f, 1.00f, ParticleTypes.SOUL_FIRE_FLAME);
        register("weird_chronicles:talisman_soul_suppress", "talisman_soul_suppress", 0.250f, 0.850f, 0.950f, 1.00f, ParticleTypes.SOUL_FIRE_FLAME);
        register("weird_chronicles:talisman_vitality", "talisman_vitality", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("weird_chronicles:talisman_water", "talisman_water", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:wan", "wan", 0.850f, 0.850f, 0.950f, 1.00f, ParticleTypes.ENCHANT);
        register("mine_sutando:wan_hx", "wan_hx", 0.051f, 0.467f, 0.984f, 1.00f, ParticleTypes.ENCHANT);
        register("xm:xm", "xm.particle", 1.000f, 1.000f, 1.000f, 1.00f, ParticleTypes.ENCHANT);
    }

    private WeirdParticleEffects() {}

    private static void register(String fullId, String shortName, float r, float g, float b, float scale, ParticleOptions secondary) {
        ParticleProfile profile = new ParticleProfile(fullId, r, g, b, scale, secondary);
        PROFILES.put(fullId, profile);
        PROFILES.put(shortName, profile);
    }

    public static Map<String, ParticleProfile> getAllProfiles() {
        return Collections.unmodifiableMap(PROFILES);
    }

    public static void spawn(ServerLevel level, String particleId, double x, double y, double z, int count, double spread) {
        ParticleProfile p = PROFILES.get(particleId);
        if (p == null) {
            level.sendParticles(ParticleTypes.ENCHANT, x, y, z, Math.max(1, count), spread, spread, spread, 0.05);
            return;
        }
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(p.r(), p.g(), p.b()), p.scale());
        level.sendParticles(dust, x, y, z, Math.max(1, count), spread, spread, spread, 0.02);
        int secCount = Math.max(1, count / 3);
        level.sendParticles(p.secondary(), x, y, z, secCount, spread * 0.7, spread * 0.7, spread * 0.7, 0.03);
    }
}
