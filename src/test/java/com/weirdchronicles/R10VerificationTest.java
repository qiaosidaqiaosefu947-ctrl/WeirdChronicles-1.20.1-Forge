package com.weirdchronicles;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.weirdchronicles.combat.WorldGameplayEventHandler;
import com.weirdchronicles.config.ConfigManager;
import com.weirdchronicles.entity.EntityRankService;
import com.weirdchronicles.entity.ai.BossSkillRegistry;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * R10 Adversarial Verification Suite covering all 13 items from
 * WeirdChronicles_R9_审核与R10修复清单.txt.
 */
class R10VerificationTest {

    @Test
    void wildPetSpeciesMappingCoversChainIronManAndZhongkuiS() {
        assertEquals("chain_iron_beast_pet", WorldGameplayEventHandler.resolveWildPetSpecies("chain_iron_man"));
        assertEquals("chain_iron_beast_pet", WorldGameplayEventHandler.resolveWildPetSpecies("chain_iron_beast"));
        assertEquals("zhongkui_pet", WorldGameplayEventHandler.resolveWildPetSpecies("zhongkui"));
        assertEquals("zhongkui_pet", WorldGameplayEventHandler.resolveWildPetSpecies("zhongkui_s"));
        assertEquals("red_tiger_pet", WorldGameplayEventHandler.resolveWildPetSpecies("red_tiger"));
        assertNull(WorldGameplayEventHandler.resolveWildPetSpecies("red_tiger_pet"));
    }

    @Test
    void soulBeastTierWeightsMatchOriginal500_300_140_50_9_1() {
        assertArrayEquals(new int[]{500, 300, 140, 50, 9, 1}, WorldGameplayEventHandler.SOUL_BEAST_TIER_WEIGHTS);
        assertEquals(1, WorldGameplayEventHandler.rollSoulBeastTierIndex(0));
        assertEquals(1, WorldGameplayEventHandler.rollSoulBeastTierIndex(499));
        assertEquals(2, WorldGameplayEventHandler.rollSoulBeastTierIndex(500));
        assertEquals(2, WorldGameplayEventHandler.rollSoulBeastTierIndex(799));
        assertEquals(3, WorldGameplayEventHandler.rollSoulBeastTierIndex(800));
        assertEquals(3, WorldGameplayEventHandler.rollSoulBeastTierIndex(939));
        assertEquals(4, WorldGameplayEventHandler.rollSoulBeastTierIndex(940));
        assertEquals(4, WorldGameplayEventHandler.rollSoulBeastTierIndex(989));
        assertEquals(5, WorldGameplayEventHandler.rollSoulBeastTierIndex(990));
        assertEquals(5, WorldGameplayEventHandler.rollSoulBeastTierIndex(998));
        assertEquals(6, WorldGameplayEventHandler.rollSoulBeastTierIndex(999)); // 0.1% nian6
    }

    @Test
    void entityRankFormatUsesFiveTierColors() {
        assertEquals("§2黄阶§f 野猪 §a1级", EntityRankService.formatRankedEntityName(0, "野猪", 1));
        assertEquals("§3玄阶§f 赤虎 §a15级", EntityRankService.formatRankedEntityName(1, "赤虎", 15));
        assertEquals("§5地阶§f 剑魔 §a25级", EntityRankService.formatRankedEntityName(2, "剑魔", 25));
        assertEquals("§6天阶§f 旱魃 §a35级", EntityRankService.formatRankedEntityName(3, "旱魃", 35));
        assertEquals("§c圣阶§f 钟馗 §a50级", EntityRankService.formatRankedEntityName(4, "钟馗", 50));
    }

    @Test
    void bossSkillRegistryCoversAllBossesAndZhongkuiDisparity() {
        assertEquals(50000.0f, BossSkillRegistry.ZHONGKUI_UNBROKEN_SKILL_DAMAGE, 1e-4f);
        assertEquals(5000.0f, BossSkillRegistry.ZHONGKUI_BROKEN_SKILL_DAMAGE, 1e-4f);
        String[] bosses = {
                "boar_king", "red_tiger", "peach_fairy", "sworder", "evil_sworder",
                "chain_iron_man", "chain_iron_beast", "drought_demon", "disaster_fox",
                "black_fox", "nianshow", "zhongkui", "zhongkui_s", "island_master",
                "a_song", "demon_tree_spirit", "stele_spirit",
                "cow_head_man", "horse_head_man", "white_minister", "black_minister",
                "jade_ender_dragon", "meteor_wither"
        };
        for (String boss : bosses) {
            assertTrue(BossSkillRegistry.hasExplicitSkills(boss), "Missing explicit boss skills for " + boss);
            assertFalse(BossSkillRegistry.getSkills(boss).isEmpty());
        }
    }

    @Test
    void dimensionAndProjectileConfigsContainZeroIntegerConstantPoolLeftovers() {
        ConfigManager.loadAll();
        for (Map.Entry<String, JsonObject> e : ConfigManager.DIMENSION_CONFIG.entrySet()) {
            JsonObject obj = e.getValue();
            if (obj.has("sky_textures") && obj.get("sky_textures").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("sky_textures")) {
                    assertTrue(el.isJsonPrimitive() && el.getAsJsonPrimitive().isString(),
                            "dimension_config.json sky_textures must be string texture paths, not ints: " + e.getKey());
                    assertTrue(el.getAsString().endsWith(".png"));
                }
            }
        }
        for (Map.Entry<String, JsonObject> e : ConfigManager.PROJECTILES.entrySet()) {
            JsonObject obj = e.getValue();
            if (obj.has("remove_effect") && obj.get("remove_effect").isJsonArray()) {
                for (JsonElement el : obj.getAsJsonArray("remove_effect")) {
                    assertTrue(el.isJsonPrimitive() && el.getAsJsonPrimitive().isString(),
                            "projectile_config.json remove_effect must be string effect IDs, not ints: " + e.getKey());
                    assertTrue(el.getAsString().contains(":"));
                }
            }
        }
    }
}
