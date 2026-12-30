package com.weirdchronicles.entity;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Bootstrap-free unit tests directly exercising ProjectileTrailRegistry (used by WeirdProjectileEntity.tick).
 * Verifies all 8 real projectile items resolve to their exact *_projectile particle IDs,
 * and all instant-use talismans & non-existent item IDs return null.
 */
class WeirdProjectileEntityTest {

    @Test
    void all8RealProjectileItemsResolveToExpectedTrailParticles() {
        Map<String, String> expected = Map.of(
                "weird_chronicles:soul_talisman", "weird_chronicles:soul_talisman_projectile",
                "weird_chronicles:talisman_damage", "weird_chronicles:talisman_damage_projectile",
                "weird_chronicles:talisman_fire", "weird_chronicles:talisman_fire_projectile",
                "weird_chronicles:talisman_mud", "weird_chronicles:talisman_mud_projectile",
                "weird_chronicles:firecracker_small", "weird_chronicles:firecracker_small_projectile",
                "weird_chronicles:firecracker_large", "weird_chronicles:firecracker_large_projectile",
                "weird_chronicles:talisman_soul_damage", "weird_chronicles:talisman_soul_damage_projectile",
                "weird_chronicles:talisman_soul_annihilate", "weird_chronicles:talisman_soul_annihilate_projectile"
        );
        assertEquals(8, ProjectileTrailRegistry.getAllTrailMappings().size());
        expected.forEach((itemId, particleId) ->
                assertEquals(particleId, ProjectileTrailRegistry.resolveTrailParticle(itemId)));
    }

    @Test
    void instantAndNonExistentItemsReturnNullTrail() {
        String[] invalidOrInstant = {
                "weird_chronicles:talisman_soul_suppress",
                "weird_chronicles:talisman_purify",
                "weird_chronicles:talisman_vitality",
                "weird_chronicles:talisman_power",
                "weird_chronicles:talisman_water",
                "weird_chronicles:talisman_insight",
                "weird_chronicles:talisman_invisibility",
                "weird_chronicles:talisman_fireproof",
                "weird_chronicles:talisman_agile",
                "weird_chronicles:talisman_clear",
                "weird_chronicles:talisman_strengthen",
                "weird_chronicles:talisman_thunder",
                "weird_chronicles:talisman_weak",
                "",
                null
        };
        for (String id : invalidOrInstant) {
            assertNull(ProjectileTrailRegistry.resolveTrailParticle(id),
                    "Expected null trail for non-projectile/invalid item: " + id);
        }
    }
}
