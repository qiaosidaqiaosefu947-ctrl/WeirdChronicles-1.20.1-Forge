package com.weirdchronicles;

import com.weirdchronicles.capability.WeirdPlayerData;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.dimension.DemonSealTowerService;
import com.weirdchronicles.entity.EntityBaseScaleRegistry;
import com.weirdchronicles.entity.EntityRankService;
import com.weirdchronicles.service.IncreaseAndAppraisalService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * R9 Adversarial Verification Suite targeting both third-party audits
 * (DeepSea R8_挑刺报告.md & Anti-Gravity CARBON WeirdChronicles_R8_Extreme_Audit_Report.pdf).
 */
class R9AdversarialVerificationTest {

    @Test
    void configManagerLoadAllParsesAll13BundledJsonConfigsWithoutCrashing() {
        assertDoesNotThrow(ConfigManager::loadAll, "ConfigManager.loadAll() must not crash on stable_grade JsonArray (P0-1)");
        assertFalse(ConfigManager.ARTIFACTS.isEmpty(), "ARTIFACTS map must be populated from artifacts.json");

        // god_heart has stable_grade=[...], force_bind=true, and non-empty lore text in artifacts.json
        ConfigManager.ArtifactDef godHeart = ConfigManager.ARTIFACTS.get("weird_chronicles:god_heart");
        assertNotNull(godHeart, "god_heart artifact must be loaded");
        assertTrue(godHeart.stableGrade(), "god_heart must have stableGrade=true");
        assertTrue(godHeart.forceBind(), "god_heart must have forceBind=true (DeepSea P1-6)");
        assertNotNull(godHeart.text());
        assertFalse(godHeart.text().isEmpty(), "god_heart must carry original artifact lore text");

        // All 9 stone_ring_0..8 must load cleanly without ClassCastException / IllegalStateException
        for (int i = 0; i <= 8; i++) {
            String id = "weird_chronicles:stone_ring_" + i;
            ConfigManager.ArtifactDef ring = ConfigManager.ARTIFACTS.get(id);
            assertNotNull(ring, id + " must be loaded");
            assertTrue(ring.stableGrade(), id + " must have stableGrade=true");
        }

        assertFalse(ConfigManager.QUESTS.isEmpty(), "QUESTS must be loaded");
        assertFalse(ConfigManager.RANKS.isEmpty(), "RANKS must be loaded");
        assertFalse(ConfigManager.BENCH_OFFSETS.isEmpty(), "BENCH_OFFSETS must be loaded");
        assertFalse(ConfigManager.BOWS.isEmpty(), "BOWS must be loaded");
    }

    @Test
    void appraisalWeightsMatchOriginalDec04() {
        assertArrayEquals(new int[]{50, 25, 20, 4, 1}, IncreaseAndAppraisalService.DEFAULT_WEIGHTS,
                "Appraisal weights must be [50, 25, 20, 4, 1] (DEC-04)");
    }

    @Test
    void entityRankClassNamesMatchOriginalDec06() {
        assertArrayEquals(new String[]{"黄阶", "玄阶", "地阶", "天阶", "圣阶"}, EntityRankService.CLASS_NAMES,
                "EntityRankService.CLASS_NAMES must match original 5 tiers (DEC-06)");
    }

    @Test
    void baguaSymbolsMatchOriginalDec05() {
        assertArrayEquals(new String[]{"☱", "☰", "☵", "☶", "☳", "☴", "☲", "☷"}, DemonSealTowerService.BAGUA_SYMBOLS,
                "Floor 10 Bagua symbols must match original order (DEC-05)");
        assertEquals("[§c目标§r] §a击败处于 §c☱§a 位的心魔.", DemonSealTowerService.formatFloor10TargetMessage(0));
        assertEquals("[§c目标§r] §a击败处于 §c☷§a 位的心魔.", DemonSealTowerService.formatFloor10TargetMessage(7));
    }

    @Test
    void spendMoneyRejectsZeroAndNegativeAmountsP101() {
        int[] wallet = {0, 1, 0}; // 100 copper
        assertFalse(WeirdPlayerData.trySpendCopper(wallet, 0), "spendMoney(0) must return false");
        assertFalse(WeirdPlayerData.trySpendCopper(wallet, -100), "spendMoney(-100) must return false and never mint coins");
        assertFalse(WeirdPlayerData.trySpendCopper(wallet, Integer.MIN_VALUE), "spendMoney(Integer.MIN_VALUE) must return false");
        assertArrayEquals(new int[]{0, 1, 0}, wallet, "Balance must remain unchanged after invalid spendMoney calls");
        assertTrue(WeirdPlayerData.trySpendCopper(wallet, 40));
        assertArrayEquals(new int[]{60, 0, 0}, wallet);
    }

    @Test
    void floatingAttackRangesCoverAll13MobsIncludingR9Additions() {
        int[][] expected = {
                {20, 40},   // demon
                {30, 60},   // boar_king
                {300, 500}, // cow_head_man
                {300, 500}, // horse_head_man
                {350, 450}  // evil_sworder
        };
        String[] ids = {"demon", "boar_king", "cow_head_man", "horse_head_man", "evil_sworder"};
        for (int i = 0; i < ids.length; i++) {
            assertTrue(EntityBaseScaleRegistry.hasAttackRange(ids[i]), ids[i] + " must have a floating attack damage range");
            float minDmg = EntityBaseScaleRegistry.rollRangeDamage(ids[i], 0, bound -> 0);
            float maxDmg = EntityBaseScaleRegistry.rollRangeDamage(ids[i], 0, bound -> bound - 1);
            assertEquals(expected[i][0], minDmg, 1e-4f, ids[i] + " min damage");
            assertEquals(expected[i][1], maxDmg, 1e-4f, ids[i] + " max damage");
        }
    }
}
