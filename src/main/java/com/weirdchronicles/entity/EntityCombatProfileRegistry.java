package com.weirdchronicles.entity;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-entity melee combat cadence (wind-up ticks, recovery cooldown ticks, action animation speed).
 * Calibrated individually by species archetype (swift predators, humanoid fighters, heavy bruisers,
 * agile Bosses, and colossal Bosses) rather than a single one-size-fits-all formula.
 */
public final class EntityCombatProfileRegistry {
    public record CombatProfile(int windupTicks, int cooldownTicks, double animSpeedMultiplier) {}

    private static final Map<String, CombatProfile> PROFILES = new HashMap<>();

    static {
        // --- Swift predators, serpents, arachnids & agile spirits ---
        put("viper",              4, 16, 1.05);
        put("python",             5, 18, 1.00);
        put("demon_spider",       4, 16, 1.05);
        put("demon_scorpion",     5, 18, 1.00);
        put("zombie_worm",        4, 16, 1.05);
        put("lizard",             5, 18, 1.00);
        put("jackals_and_wolves", 5, 18, 1.00);
        put("prison_wolf",        5, 18, 1.00);
        put("specter",            5, 18, 1.00);
        put("soul",               4, 16, 1.05);

        // --- Agile humanoids, bandits & swordsmen ---
        put("poacher",            6, 20, 1.00);
        put("mountain_bandit",    6, 20, 1.00);
        put("evil_slave",         6, 20, 1.00);
        put("demon",              6, 20, 1.00);
        put("a_song",             6, 20, 0.98);
        put("sworder",            6, 20, 0.98);
        put("evil_sworder",       6, 20, 0.95);
        put("island_master",      6, 22, 0.95);

        // --- Wild beasts & medium-heavy fighters ---
        put("boar",               6, 22, 0.95);
        put("goat",               7, 24, 0.90);
        put("sword_tiger",        6, 20, 0.96);
        put("dead_tiger",         7, 22, 0.92);
        put("sword_lion",         7, 24, 0.90);
        put("uang",               7, 24, 0.92);
        put("goblin",             7, 24, 0.90);
        put("ghost_red",          7, 24, 0.92);
        put("ghost",              8, 26, 0.88);
        put("sword_soul",         7, 24, 0.92);
        put("greed_ghost",        8, 26, 0.88);
        put("tortoise",           9, 30, 0.80);

        // --- Jiangshi / Undead tiers ---
        put("zombie_qing",        6, 22, 0.95);
        put("zombie_white",       7, 24, 0.90);
        put("zombie_green",       7, 24, 0.90);
        put("zombie_red",         6, 22, 0.95);

        // --- Heavy bruisers (bears, rhinos, rooted vines) ---
        put("grizzly",            8, 28, 0.85);
        put("magic_bear",         8, 28, 0.85);
        put("sword_rhinoceros",   9, 30, 0.82);
        put("rattan",             9, 30, 0.82);
        put("rattan_gg",          9, 30, 0.82);

        // --- Agile / Mid-sized Bosses ---
        put("red_tiger",          7, 24, 0.92);
        put("boar_king",          8, 28, 0.85);
        put("black_fox",          6, 22, 0.95);
        put("peach_fairy",        8, 26, 0.88);
        put("white_minister",     7, 24, 0.92);
        put("black_minister",     9, 28, 0.85);
        put("horse_head_man",     8, 26, 0.88);
        put("cow_head_man",       9, 30, 0.82);
        put("zhongkui",           8, 26, 0.88);
        put("zhongkui_s",         8, 26, 0.88);
        put("nianshow",           9, 30, 0.82);

        // --- Colossal / Giant Bosses (dramatic telegraphed heavy strikes) ---
        put("disaster_fox",      10, 32, 0.82);
        put("jade_ender_dragon", 11, 34, 0.80);
        put("meteor_wither",     10, 32, 0.82);
        put("drought_demon",     12, 36, 0.76);
        put("chain_iron_beast",  12, 38, 0.75);
        put("chain_iron_man",    12, 38, 0.75);
        put("demon_tree_spirit", 12, 38, 0.75);
        put("stele_spirit",      11, 36, 0.78);
    }

    private EntityCombatProfileRegistry() {}

    private static void put(String entityId, int windup, int cooldown, double animSpeed) {
        PROFILES.put(entityId, new CombatProfile(windup, cooldown, animSpeed));
    }

    public static CombatProfile get(String entityId, float maxDimension) {
        if (entityId != null) {
            CombatProfile p = PROFILES.get(entityId);
            if (p != null) {
                return p;
            }
        }
        // Fallback by size if an unmapped entity attacks
        if (maxDimension >= 2.2F) return new CombatProfile(10, 32, 0.80);
        if (maxDimension >= 1.25F) return new CombatProfile(7, 24, 0.90);
        return new CombatProfile(5, 18, 1.00);
    }
}
