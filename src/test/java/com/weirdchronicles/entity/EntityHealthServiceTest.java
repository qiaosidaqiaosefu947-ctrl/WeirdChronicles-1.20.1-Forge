package com.weirdchronicles.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests directly exercising EntityHealthService's production virtual health & damage math.
 * Covers boundary values (1023, 1024, 1025, 50000, 1000000), single-hit exact deduction,
 * zero/negative damage immunity, capped healing, lethal handoff, and death-protection resync.
 */
class EntityHealthServiceTest {

    @Test
    void boundaryThresholdsAt1024Cap() {
        assertFalse(EntityHealthService.requiresVirtualHealth(1023.0));
        assertFalse(EntityHealthService.requiresVirtualHealth(1024.0));
        assertTrue(EntityHealthService.requiresVirtualHealth(1025.0));
        assertTrue(EntityHealthService.requiresVirtualHealth(50000.0));
        assertTrue(EntityHealthService.requiresVirtualHealth(1000000.0));
    }

    @Test
    void baseHighHpRegistryHasAll32EntitiesAbove1024() {
        assertEquals(32, EntityHealthService.getBaseHighHpMap().size());
        assertEquals(1000000.0, EntityHealthService.getBaseHighHpMap().get("zhongkui"));
        assertEquals(50000.0, EntityHealthService.getBaseHighHpMap().get("zhongkui_s"));
        assertEquals(25000.0, EntityHealthService.getBaseHighHpMap().get("taoist_lin"));
        EntityHealthService.getBaseHighHpMap().forEach((id, hp) ->
                assertTrue(hp > 1024.0, "Expected >1024 HP for " + id));
    }

    @Test
    void singleHitDeductsOnceWithoutDriftAndZeroDamageDoesNotDeduct() {
        EntityHealthService.DamageResolution r1 =
                EntityHealthService.computeVirtualDamage(1000000.0, 1000000.0, 1.0, 1024.0f, 1024.0f);
        assertEquals(999999.0, r1.newVirtualHp(), 1e-9);
        assertFalse(r1.lethal());
        assertEquals(0.0f, r1.vanillaDamageToApply(), 1e-6f);
        assertTrue(r1.syncedVanillaHealth() >= 1.0f && r1.syncedVanillaHealth() <= 1024.0f);

        EntityHealthService.DamageResolution rZero =
                EntityHealthService.computeVirtualDamage(999999.0, 1000000.0, 0.0, 1023.9f, 1024.0f);
        assertEquals(999999.0, rZero.newVirtualHp(), 1e-9);
        assertFalse(rZero.lethal());

        EntityHealthService.DamageResolution rNeg =
                EntityHealthService.computeVirtualDamage(999999.0, 1000000.0, -50.0, 1023.9f, 1024.0f);
        assertEquals(999999.0, rNeg.newVirtualHp(), 1e-9);
    }

    @Test
    void lethalHitHandsOffExactCurrentVanillaHealth() {
        EntityHealthService.DamageResolution lethal =
                EntityHealthService.computeVirtualDamage(250.0, 50000.0, 300.0, 5.12f, 1024.0f);
        assertTrue(lethal.lethal());
        assertEquals(0.0, lethal.newVirtualHp(), 1e-9);
        assertEquals(0.0f, lethal.syncedVanillaHealth(), 1e-6f);
        assertEquals(5.12f, lethal.vanillaDamageToApply(), 1e-6f);
    }

    @Test
    void healIncreasesAndCapsAtVirtualMaxHp() {
        assertEquals(42500.0, EntityHealthService.computeVirtualHeal(40000.0, 50000.0, 2500.0), 1e-9);
        assertEquals(50000.0, EntityHealthService.computeVirtualHeal(49000.0, 50000.0, 5000.0), 1e-9);
        assertEquals(40000.0, EntityHealthService.computeVirtualHeal(40000.0, 50000.0, -100.0), 1e-9);
    }

    @Test
    void rescuedEntityAfterCanceledDeathRecoversProportionalVirtualHp() {
        assertEquals(25000.0, EntityHealthService.computeRescuedVirtualHealth(512.0f, 1024.0f, 50000.0), 1e-6);
        assertEquals(1.0, EntityHealthService.computeRescuedVirtualHealth(0.001f, 1024.0f, 50000.0), 1e-6);
        assertEquals(0.0, EntityHealthService.computeRescuedVirtualHealth(0.0f, 1024.0f, 50000.0), 1e-6);
    }
}
