package com.weirdchronicles.combat;

import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class CombatOrderAndCooldownTest {

    @Test
    void rankSuppressionZeroesPostArtifactDamageOnTwoTierGap() {
        // Player tier 0 lv 1 vs target tier 2 lv 1 -> addition = (0 + 1 - 2) + 0 = -1.0 <= 0
        // Even if chain_iron_skin added 1% max HP (e.g. +300 damage), rank suppression runs AFTER and zeroes it.
        float preRankWithChainIronSkin = 50.0f + 300.0f;
        float finalDmg = CombatEventHandler.applyRankSuppression(preRankWithChainIronSkin, 0, 1, 2, 1, false);
        assertEquals(0.0f, finalDmg, 1e-6f, "2-tier rank gap must completely suppress all damage including chain_iron_skin");
    }

    @Test
    void rankSuppressionScalesSameTierNormally() {
        // Player tier 2 lv 10 vs target tier 2 lv 10 -> addition = (2 + 1 - 2) + 0 = 1.0
        float finalDmg = CombatEventHandler.applyRankSuppression(120.0f, 2, 10, 2, 10, false);
        assertEquals(120.0f, finalDmg, 1e-6f);
    }

    @Test
    void ignoreRanksBypassesSuppression() {
        float finalDmg = CombatEventHandler.applyRankSuppression(350.0f, 0, 1, 5, 99, true);
        assertEquals(350.0f, finalDmg, 1e-6f);
    }

    @Test
    void clearAllRuntimeStatePreventsCrossWorldLeakage() {
        CombatCooldowns.clearAllRuntimeState();
        AtomicBoolean ran = new AtomicBoolean(false);
        CombatCooldowns.schedule(5, () -> ran.set(true));
        CombatCooldowns.clearAllRuntimeState();
        assertFalse(ran.get(), "Clearing runtime state on server stop must drop queued tasks without executing them");
    }
}
