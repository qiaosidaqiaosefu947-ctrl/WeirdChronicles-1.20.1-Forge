package com.weirdchronicles.block;

import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * Bootstrap-free production logic for {@link BossAltarBlock}, ported from Bedrock BlockManager.py
 * altar_chart (L37-49, L123-163).
 *
 * Kept free of Minecraft Block / FeatureElement class initialization so both production block
 * interactions and JUnit 5 unit tests execute the exact same rules without requiring Bootstrap.
 */
public final class BossAltarLogic {
    public static final int RITUAL_TICKS = 60;

    private static final Map<String, Map<String, List<String>>> ALTAR_CHART = Map.of(
        "weird_chronicles_boss_altar_boar", Map.of(
            "pig_bait", List.of("boar_king")
        ),
        "weird_chronicles_boss_altar_sworder", Map.of(
            "demon_sword_seal", List.of("sworder"),
            "fallen_sword_mourn_seal", List.of("evil_sworder")
        ),
        "boss_altar_gloomy", Map.of(
            "dark_soul_essence", List.of("cow_head_man", "horse_head_man", "white_minister", "black_minister"),
            "wrong_soul_essence", List.of("zhongkui")
        )
    );

    private BossAltarLogic() {
    }

    public static boolean hasAltar(String altarId) {
        return altarId != null && ALTAR_CHART.containsKey(altarId);
    }

    public static boolean acceptsOffering(String altarId, String itemPath) {
        if (altarId == null || itemPath == null) return false;
        Map<String, List<String>> offerings = ALTAR_CHART.get(altarId);
        return offerings != null && offerings.containsKey(itemPath);
    }

    /**
     * Pure deterministic-friendly candidate selector matching Bedrock BlockManager.py L157 random.choice.
     */
    public static String pickBossForAltar(String altarId, String itemPath, IntUnaryOperator nextIntBound) {
        if (altarId == null || itemPath == null || nextIntBound == null) return null;
        Map<String, List<String>> triggers = ALTAR_CHART.get(altarId);
        if (triggers == null) return null;
        List<String> candidates = triggers.get(itemPath);
        if (candidates == null || candidates.isEmpty()) return null;
        if (candidates.size() == 1) return candidates.get(0);
        int idx = Math.floorMod(nextIntBound.applyAsInt(candidates.size()), candidates.size());
        return candidates.get(idx);
    }

    /**
     * Pure per-item altar ritual timer step: resets if moved to a different altar or left & re-entered (>2 ticks gap).
     */
    public static int advanceRitualTicks(int currentTicks, long lastGameTime, long currentGameTime,
                                         long lastAltarPos, long currentAltarPos) {
        if (lastAltarPos != currentAltarPos) {
            return 1;
        }
        long delta = currentGameTime - lastGameTime;
        if (delta == 0L) {
            return currentTicks; // already ticked this server tick
        }
        if (delta < 0L || delta > 2L) {
            return 1; // left altar and re-entered later
        }
        return currentTicks + 1;
    }
}
