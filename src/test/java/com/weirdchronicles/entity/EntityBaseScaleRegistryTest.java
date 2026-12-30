package com.weirdchronicles.entity;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EntityBaseScaleRegistryTest {

    @Test
    void bedrockNonDefaultScalesMatchExactly() {
        assertEquals(59, EntityBaseScaleRegistry.getAllBaseScales().size(),
                "All 59 Bedrock non-1.0f entity scales must be registered");
        assertEquals(3.0f, EntityBaseScaleRegistry.getBaseScale("nianshow"), 1e-5f);
        assertEquals(2.5f, EntityBaseScaleRegistry.getBaseScale("red_tiger"), 1e-5f);
        assertEquals(2.5f, EntityBaseScaleRegistry.getBaseScale("python"), 1e-5f);
        assertEquals(2.5f, EntityBaseScaleRegistry.getBaseScale("sword_rhinoceros"), 1e-5f);
        assertEquals(2.0f, EntityBaseScaleRegistry.getBaseScale("demon_tree_spirit"), 1e-5f);
        assertEquals(0.5f, EntityBaseScaleRegistry.getBaseScale("disaster_fox"), 1e-5f);
        assertEquals(0.3f, EntityBaseScaleRegistry.getBaseScale("nianshow_pet"), 1e-5f);
        assertEquals(0.5f, EntityBaseScaleRegistry.getBaseScale("bamboo_ghost_pet"), 1e-5f);
        assertEquals(0.35f, EntityBaseScaleRegistry.getBaseScale("drought_demon_pet"), 1e-5f);
        assertEquals(1.0f, EntityBaseScaleRegistry.getBaseScale("zombie_qing"), 1e-5f);
    }

    @Test
    void effectiveScaleMultipliesBaseScaleByRank() {
        float lv1 = EntityBaseScaleRegistry.computeEffectiveScale("nianshow", 1, false);
        float lv50 = EntityBaseScaleRegistry.computeEffectiveScale("nianshow", 50, false);
        assertEquals(3.0f, lv1, 1e-4f);
        assertTrue(lv50 > lv1, "Rank scaling must multiply base scale upward");
        assertEquals(3.0f, EntityBaseScaleRegistry.computeEffectiveScale("nianshow", 99, true), 1e-4f,
                "ignoreScale must preserve base scale");
        assertEquals(0.3f, EntityBaseScaleRegistry.computeEffectiveScale("nianshow_pet", 1, false), 1e-4f);
    }

    @Test
    void bedrockFloatingAttackDamageRangesMatch() {
        assertEquals(100.0f, EntityBaseScaleRegistry.rollRangeDamage("a_song", 1, b -> 0), 1e-4f);
        assertEquals(150.0f, EntityBaseScaleRegistry.rollRangeDamage("a_song", 1, b -> b - 1), 1e-4f);
        assertEquals(400.0f, EntityBaseScaleRegistry.rollRangeDamage("black_minister", 1, b -> 0), 1e-4f);
        assertEquals(600.0f, EntityBaseScaleRegistry.rollRangeDamage("black_minister", 1, b -> b - 1), 1e-4f);
        assertEquals(400.0f, EntityBaseScaleRegistry.rollRangeDamage("white_minister", 1, b -> 0), 1e-4f);
        assertEquals(600.0f, EntityBaseScaleRegistry.rollRangeDamage("white_minister", 1, b -> b - 1), 1e-4f);
        assertEquals(250.0f, EntityBaseScaleRegistry.rollRangeDamage("taoist_lin", 1, b -> 0), 1e-4f);
        assertEquals(450.0f, EntityBaseScaleRegistry.rollRangeDamage("taoist_lin", 1, b -> b - 1), 1e-4f);
        assertEquals(200.0f, EntityBaseScaleRegistry.rollRangeDamage("zombie_green", 1, b -> 0), 1e-4f);
        assertEquals(250.0f, EntityBaseScaleRegistry.rollRangeDamage("zombie_green", 1, b -> b - 1), 1e-4f);
        assertEquals(200.0f, EntityBaseScaleRegistry.rollRangeDamage("zombie_red", 1, b -> 0), 1e-4f);
        assertEquals(250.0f, EntityBaseScaleRegistry.rollRangeDamage("zombie_red", 1, b -> b - 1), 1e-4f);
        assertEquals(200.0f, EntityBaseScaleRegistry.rollRangeDamage("zombie_white", 1, b -> 0), 1e-4f);
        assertEquals(250.0f, EntityBaseScaleRegistry.rollRangeDamage("zombie_white", 1, b -> b - 1), 1e-4f);
        assertEquals(100.0f, EntityBaseScaleRegistry.rollRangeDamage("zombie_qing", 1, b -> 0), 1e-4f);
        assertEquals(150.0f, EntityBaseScaleRegistry.rollRangeDamage("zombie_qing", 1, b -> b - 1), 1e-4f);
        assertFalse(EntityBaseScaleRegistry.hasAttackRange("boar"));
    }
}
