package com.weirdchronicles.client;

import com.weirdchronicles.config.ConfigManager;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Client-side mirror of player progression synced via SyncPlayerDataPacket.
 */
public final class ClientHudState {
    public static int rankTier = 0;
    public static int rankLevel = 1;
    public static int rankExp = 0;
    public static int copper = 0;
    public static int silver = 0;
    public static int gold = 0;
    public static int shieldNow = 0;
    public static int shieldMax = 0;
    public static String activeQuestId = "";
    public static String activeQuestTitle = "暂无进行中的主线任务";
    public static String activeQuestDesc = "";
    public static final Set<String> unlockedChapters = new HashSet<>();
    public static boolean hudVisible = true;
    public static boolean qinggongEnabled = true;
    public static boolean jixingEnabled = true;
    public static int towerClearedFloor = 1;
    public static double cachedLuck = 0.0;
    public static double cachedBonusDamage = 0.0;
    public static double cachedCrit = 0.0;
    public static double cachedDodge = 0.0;
    public static double cachedBloodsuck = 0.0;
    public static final List<String> slotSummaries = new ArrayList<>();

    private ClientHudState() {}

    public static boolean hasChapter(String chapterName) {
        return "源界".equals(chapterName) || unlockedChapters.contains(chapterName);
    }

    public static String getRankTitle() {
        if (ConfigManager.RANKS.isEmpty()) return "侠阶";
        int idx = Math.max(0, Math.min(rankTier, ConfigManager.RANKS.size() - 1));
        return ConfigManager.RANKS.get(idx).title();
    }
}
