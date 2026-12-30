package com.weirdchronicles.dimension;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests directly exercising DemonSealTowerService & DemonSealTowerData:
 * - Floor 10 fz formation vs Floor 2 natural movable demons (no locked 300 HP, no fixed rank, no fz)
 * - Floors 3..12 exact fixed (ranks_class, ranks_level, health)
 * - Batch ID & single-count kill gating
 * - Floor 10 round progression, strict currentRound < targetRounds bound, and valid permutation check
 * - Legacy R3 save migration (ClearedFloor=11, Floor12Countdown=1) clears phantom timeout & queues barrier cleanup
 */
class DemonSealTowerServiceTest {

    @Test
    void floor2IsNormalNaturalWhileFloor10IsFzFormation() {
        DemonSealTowerService.FloorSpec f2 = DemonSealTowerService.getFloorSpec(2);
        assertNotNull(f2);
        assertEquals(3, f2.spawns().size());
        for (DemonSealTowerService.SpawnSpec sp : f2.spawns()) {
            assertEquals("demon", sp.entityPath());
            assertFalse(sp.fzMode(), "Floor 2 demon must NOT use fz stationary mode");
            assertFalse(sp.hasFixedRank(), "Floor 2 has no fixed rank override in original DimensionManager.py");
            assertFalse(sp.hasLockedHealth(), "Floor 2 uses natural demon base HP (200) + natural rank scaling");
        }

        DemonSealTowerService.FloorSpec f10 = DemonSealTowerService.getFloorSpec(10);
        assertNotNull(f10);
        assertEquals(8, f10.spawns().size());
        assertEquals(5, f10.targetCount());
        double[][] expected = {
                {21.5, 33.5, 1}, {24.5, 26.5, 2}, {31.5, 23.5, 3}, {38.5, 26.5, 4},
                {41.5, 33.5, 5}, {38.5, 40.5, 6}, {31.5, 43.5, 7}, {24.5, 40.5, 8}
        };
        for (int i = 0; i < 8; i++) {
            DemonSealTowerService.SpawnSpec sp = f10.spawns().get(i);
            assertEquals("demon", sp.entityPath());
            assertTrue(sp.fzMode(), "Floor 10 demon " + i + " MUST use fz stationary mode");
            assertEquals(1, sp.rankClass());
            assertEquals(1, sp.rankLevel());
            assertEquals(expected[i][0], sp.x(), 1e-9);
            assertEquals(expected[i][1], sp.z(), 1e-9);
            assertEquals(expected[i][2], sp.health(), 1e-9);
            assertEquals(4 + i, DemonSealTowerService.getBaguaHintDigit(i));
        }
        assertEquals(-1, DemonSealTowerService.getBaguaHintDigit(-1));
        assertEquals(-1, DemonSealTowerService.getBaguaHintDigit(8));
    }

    @Test
    void floors3To12HaveExactOriginalFixedRanksAndHp() {
        Object[][] expected = {
                {3, "boar_king", 1, 25, 1200.0},
                {4, "red_tiger", 1, 25, 2300.0},
                {5, "peach_fairy", 1, 25, 5000.0},
                {6, "sworder", 1, 25, 8000.0},
                {7, "a_song", 2, 35, 5000.0},
                {8, "island_master", 2, 25, 10000.0},
                {9, "evil_sworder", 2, 25, 15000.0},
                {11, "chain_iron_man", 2, 25, 35000.0},
                {12, "chain_iron_beast", 2, 25, 50000.0}
        };
        for (Object[] row : expected) {
            int floor = (int) row[0];
            DemonSealTowerService.FloorSpec spec = DemonSealTowerService.getFloorSpec(floor);
            assertNotNull(spec);
            assertEquals(1, spec.spawns().size());
            DemonSealTowerService.SpawnSpec sp = spec.spawns().get(0);
            assertEquals(row[1], sp.entityPath());
            assertEquals(row[2], sp.rankClass());
            assertEquals(row[3], sp.rankLevel());
            assertEquals((double) row[4], sp.health(), 1e-9);
            assertFalse(sp.fzMode());
        }
    }

    @Test
    void towerKillValidationRejectsWildStaleCanceledAndDoubleCounted() {
        assertTrue(DemonSealTowerService.isValidTowerKill(false, true, false, true, 10, 10, 7L, 7L));
        assertFalse(DemonSealTowerService.isValidTowerKill(true, true, false, true, 10, 10, 7L, 7L));
        assertFalse(DemonSealTowerService.isValidTowerKill(false, false, false, true, 10, 10, 7L, 7L));
        assertFalse(DemonSealTowerService.isValidTowerKill(false, true, true, true, 10, 10, 7L, 7L));
        assertFalse(DemonSealTowerService.isValidTowerKill(false, true, false, false, 10, 10, 7L, 7L));
        assertFalse(DemonSealTowerService.isValidTowerKill(false, true, false, true, 10, 2, 7L, 7L));
        assertFalse(DemonSealTowerService.isValidTowerKill(false, true, false, true, 10, 10, 7L, 6L));
    }

    @Test
    void floor10EvaluationEnforces5RoundBoundAndValidPermutation() {
        int[] order = {3, 7, 0, 5, 2, 1, 6, 4};
        assertEquals(DemonSealTowerService.Floor10Outcome.NEXT_ROUND,
                DemonSealTowerService.evaluateFloor10Kill(order, 0, 3, 5));
        assertEquals(DemonSealTowerService.Floor10Outcome.NEXT_ROUND,
                DemonSealTowerService.evaluateFloor10Kill(order, 3, 5, 5));
        assertEquals(DemonSealTowerService.Floor10Outcome.CLEARED,
                DemonSealTowerService.evaluateFloor10Kill(order, 4, 2, 5));
        assertEquals(DemonSealTowerService.Floor10Outcome.WRONG,
                DemonSealTowerService.evaluateFloor10Kill(order, 0, 4, 5));

        // Audit regression: out-of-range round 5 (with targetRounds=5, zero-based 0..4) MUST be ignored
        assertEquals(DemonSealTowerService.Floor10Outcome.IGNORE,
                DemonSealTowerService.evaluateFloor10Kill(new int[]{0, 1, 2, 3, 4, 5, 6, 7}, 5, 5, 5));
        // Duplicate/invalid permutation MUST be ignored
        assertEquals(DemonSealTowerService.Floor10Outcome.IGNORE,
                DemonSealTowerService.evaluateFloor10Kill(new int[]{0, 0, 2, 3, 4, 5, 6, 7}, 0, 0, 5));
        // Missing / out-of-bounds killedIndex MUST be ignored
        assertEquals(DemonSealTowerService.Floor10Outcome.IGNORE,
                DemonSealTowerService.evaluateFloor10Kill(order, 0, -1, 5));
        assertEquals(DemonSealTowerService.Floor10Outcome.IGNORE,
                DemonSealTowerService.evaluateFloor10Kill(order, 0, 8, 5));
    }

    @Test
    void legacyR3SaveMigrationClearsPhantomFloor12CountdownAndSchedulesBarrierCleanup() {
        CompoundTag legacyR3 = new CompoundTag();
        legacyR3.putInt("ClearedFloor", 11);
        legacyR3.putInt("KillCount", 2);
        legacyR3.putInt("Floor12Countdown", 1);

        DemonSealTowerData migrated = DemonSealTowerData.load(legacyR3);
        assertEquals(11, migrated.getClearedFloor());
        assertEquals(0, migrated.getCurrentKillCount());
        assertEquals(0, migrated.getFloor12CountdownTicks());
        assertFalse(migrated.isChallengeActive());
        assertFalse(migrated.isFloor12CountdownValid());
        assertTrue(migrated.getPendingBarrierCleanupFloors().contains(12));
        assertEquals(11, migrated.getPendingBarrierCleanupFloors().size());

        // Active R5 Floor 12 challenge preserves valid countdown across save/load
        DemonSealTowerData activeF12 = new DemonSealTowerData();
        activeF12.setClearedFloor(11);
        activeF12.beginNewBatch(12);
        activeF12.setFloor12CountdownTicks(600 * 20);
        CompoundTag saved = activeF12.save(new CompoundTag());
        DemonSealTowerData reloaded = DemonSealTowerData.load(saved);
        assertTrue(reloaded.isFloor12CountdownValid());
        assertEquals(600 * 20, reloaded.getFloor12CountdownTicks());
    }
}
