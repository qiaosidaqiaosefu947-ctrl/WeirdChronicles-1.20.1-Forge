package com.weirdchronicles.entity;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * Bootstrap-free 1:1 registry of original Bedrock entity base scales (minecraft:scale from entities/*.json)
 * and floating melee attack damage ranges ([min, max] from minecraft:attack.damage).
 */
public final class EntityBaseScaleRegistry {
    private static final Map<String, Float> BASE_SCALES;
    private static final Map<String, int[]> ATTACK_RANGES;

    static {
        Map<String, Float> s = new HashMap<>();
        // All 59 non-1.0 entities from Bedrock behavior_packs entities/*.json
        s.put("a_song", 1.8f);
        s.put("bamboo_ghost_pet", 0.5f);
        s.put("black_fox", 1.2f);
        s.put("black_minister", 1.5f);
        s.put("boar_king", 1.5f);
        s.put("boar_king_pet", 0.4f);
        s.put("chain_iron_beast_pet", 0.3f);
        s.put("chain_iron_man", 0.65f);
        s.put("cow_head_man", 1.5f);
        s.put("dead_tiger", 2.0f);
        s.put("demon_tree_spirit", 2.0f);
        s.put("disaster_fox", 0.5f);
        s.put("disaster_fox_pet", 0.35f);
        s.put("drought_demon", 0.75f);
        s.put("drought_demon_pet", 0.35f);
        s.put("drought_demon_skill", 1.2f);
        s.put("evil_sworder", 1.5f);
        s.put("fan", 0.3f);
        s.put("goat", 2.0f);
        s.put("grizzly", 2.0f);
        s.put("horse_head_man", 1.5f);
        s.put("island_master", 1.6f);
        s.put("jackals_and_wolves", 1.5f);
        s.put("jade_ender_dragon", 1.5f);
        s.put("magic_bear", 2.0f);
        s.put("meteor_wither", 1.5f);
        s.put("nianshow", 3.0f);
        s.put("nianshow_jn", 3.5f);
        s.put("nianshow_pet", 0.3f);
        s.put("peach_fairy", 0.8f);
        s.put("peach_fairy_pet", 0.3f);
        s.put("pheasant", 1.5f);
        s.put("pheasant_pet", 0.9f);
        s.put("prison_wolf", 1.5f);
        s.put("python", 2.5f);
        s.put("red_fox", 0.73f);
        s.put("red_tiger", 2.5f);
        s.put("red_tiger_pet", 0.3f);
        s.put("soul_fire", 0.5f);
        s.put("stele_spirit", 2.2f);
        s.put("sword_lion", 2.0f);
        s.put("sword_rhinoceros", 2.5f);
        s.put("sword_rhinoceros_pet", 0.3f);
        s.put("sword_soul", 1.5f);
        s.put("sword_sparrow", 0.5f);
        s.put("sword_sparrow_pet", 0.35f);
        s.put("sword_tiger", 2.0f);
        s.put("sworder", 1.5f);
        s.put("sworder_pet", 0.5f);
        s.put("teleport_stone", 0.8f);
        s.put("tortoise", 2.5f);
        s.put("uang", 2.0f);
        s.put("viper", 0.55f);
        s.put("white_minister", 1.5f);
        s.put("zhongkui_pet", 0.35f);
        s.put("zombie_green", 1.5f);
        s.put("zombie_qing_pet", 0.5f);
        s.put("zombie_red", 1.5f);
        s.put("zombie_white", 1.5f);
        BASE_SCALES = Collections.unmodifiableMap(s);

        Map<String, int[]> atk = new HashMap<>();
        // Original Bedrock minecraft:attack.damage [min, max] ranges
        atk.put("a_song", new int[]{100, 150});
        atk.put("black_minister", new int[]{400, 600});
        atk.put("taoist_lin", new int[]{250, 450});
        atk.put("white_minister", new int[]{400, 600});
        atk.put("zombie_green", new int[]{200, 250});
        atk.put("zombie_qing", new int[]{100, 150});
        atk.put("zombie_red", new int[]{200, 250});
        atk.put("zombie_white", new int[]{200, 250});
        atk.put("demon", new int[]{20, 40});
        atk.put("boar_king", new int[]{30, 60});
        atk.put("cow_head_man", new int[]{300, 500});
        atk.put("horse_head_man", new int[]{300, 500});
        atk.put("evil_sworder", new int[]{350, 450});
        ATTACK_RANGES = Collections.unmodifiableMap(atk);
    }

    private EntityBaseScaleRegistry() {}

    public static Map<String, Float> getAllBaseScales() {
        return BASE_SCALES;
    }

    public static float getBaseScale(String entityPath) {
        if (entityPath == null || entityPath.isEmpty()) return 1.0f;
        return BASE_SCALES.getOrDefault(entityPath, 1.0f);
    }

    /**
     * Combines Bedrock base minecraft:scale with modUtils.set_ranks rank scale multiplier
     * (min(2.0f, 1.0f + level * 0.01f) when level > 1 and !ignoreScale).
     */
    public static float computeEffectiveScale(String entityPath, int rankLevel, boolean ignoreScale) {
        float base = getBaseScale(entityPath);
        if (ignoreScale || rankLevel <= 1) {
            return base;
        }
        float rankMult = Math.min(2.0f, 1.0f + rankLevel * 0.01f);
        return Math.max(0.15f, Math.min(6.0f, base * rankMult));
    }

    public static boolean hasAttackRange(String entityPath) {
        return entityPath != null && ATTACK_RANGES.containsKey(entityPath);
    }

    /**
     * Rolls original Bedrock [min, max] melee damage scaled by the entity's rank multiplier (1 + level * 0.03 when level > 1).
     */
    public static float rollRangeDamage(String entityPath, int rankLevel, IntUnaryOperator nextIntBound) {
        int[] range = entityPath != null ? ATTACK_RANGES.get(entityPath) : null;
        if (range == null || nextIntBound == null) return -1.0f;
        int min = range[0];
        int max = range[1];
        int baseRoll = min + (max > min ? Math.floorMod(nextIntBound.applyAsInt(max - min + 1), max - min + 1) : 0);
        if (rankLevel > 1) {
            return (float) (baseRoll + baseRoll * rankLevel * 0.03);
        }
        return (float) baseRoll;
    }
}
