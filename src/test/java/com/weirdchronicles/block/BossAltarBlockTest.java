package com.weirdchronicles.block;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for BossAltarLogic (shared production helper used by BossAltarBlock):
 * candidate selection (random.choice matching Bedrock BlockManager.py L157)
 * and independent per-item 60-tick ritual timer state transitions.
 */
class BossAltarBlockTest {

    @Test
    void gloomyAltarDarkSoulEssencePicksExactlyOneOfFourCandidates() {
        assertEquals("cow_head_man", BossAltarLogic.pickBossForAltar("boss_altar_gloomy", "dark_soul_essence", b -> 0));
        assertEquals("horse_head_man", BossAltarLogic.pickBossForAltar("boss_altar_gloomy", "dark_soul_essence", b -> 1));
        assertEquals("white_minister", BossAltarLogic.pickBossForAltar("boss_altar_gloomy", "dark_soul_essence", b -> 2));
        assertEquals("black_minister", BossAltarLogic.pickBossForAltar("boss_altar_gloomy", "dark_soul_essence", b -> 3));
        assertEquals("zhongkui", BossAltarLogic.pickBossForAltar("boss_altar_gloomy", "wrong_soul_essence", b -> 0));
        assertNull(BossAltarLogic.pickBossForAltar("boss_altar_gloomy", "pig_bait", b -> 0));
    }

    @Test
    void ritualTimerStartsFreshOnEntryDedupesSameTickAndResetsOnLeaveOrAltarSwitch() {
        // First tick on altar A
        int t1 = BossAltarLogic.advanceRitualTicks(0, -100L, 500L, Long.MIN_VALUE, 1001L);
        assertEquals(1, t1);
        // Duplicate call within same server tick does not double increment
        assertEquals(1, BossAltarLogic.advanceRitualTicks(t1, 500L, 500L, 1001L, 1001L));
        // Consecutive tick advances
        int t2 = BossAltarLogic.advanceRitualTicks(t1, 500L, 501L, 1001L, 1001L);
        assertEquals(2, t2);
        // Leaving altar (>2 ticks gap) and re-entering resets to 1
        assertEquals(1, BossAltarLogic.advanceRitualTicks(45, 501L, 510L, 1001L, 1001L));
        // Moving to different altar resets to 1
        assertEquals(1, BossAltarLogic.advanceRitualTicks(45, 501L, 502L, 1001L, 2002L));
    }
}
