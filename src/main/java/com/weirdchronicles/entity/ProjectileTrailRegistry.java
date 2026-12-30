package com.weirdchronicles.entity;

import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure, bootstrap-free mapping from the 8 real projectile items in projectile_config.json
 * to their registered flight trail particle IDs.
 * Shared directly by WeirdProjectileEntity (production) and JUnit 5 unit tests without
 * triggering Minecraft BuiltInRegistries / EntityDataSerializers static initialization.
 */
public final class ProjectileTrailRegistry {
    private static final Map<String, String> ITEM_TO_TRAIL;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("weird_chronicles:soul_talisman", "weird_chronicles:soul_talisman_projectile");
        m.put("weird_chronicles:talisman_damage", "weird_chronicles:talisman_damage_projectile");
        m.put("weird_chronicles:talisman_fire", "weird_chronicles:talisman_fire_projectile");
        m.put("weird_chronicles:talisman_mud", "weird_chronicles:talisman_mud_projectile");
        m.put("weird_chronicles:firecracker_small", "weird_chronicles:firecracker_small_projectile");
        m.put("weird_chronicles:firecracker_large", "weird_chronicles:firecracker_large_projectile");
        m.put("weird_chronicles:talisman_soul_damage", "weird_chronicles:talisman_soul_damage_projectile");
        m.put("weird_chronicles:talisman_soul_annihilate", "weird_chronicles:talisman_soul_annihilate_projectile");
        ITEM_TO_TRAIL = Collections.unmodifiableMap(m);
    }

    private ProjectileTrailRegistry() {}

    public static Map<String, String> getAllTrailMappings() {
        return ITEM_TO_TRAIL;
    }

    public static @Nullable String resolveTrailParticle(@Nullable String itemId) {
        if (itemId == null || itemId.isEmpty()) return null;
        return ITEM_TO_TRAIL.get(itemId);
    }
}
