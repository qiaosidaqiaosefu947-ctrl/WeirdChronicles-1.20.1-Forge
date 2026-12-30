package com.weirdchronicles.client;

import com.weirdchronicles.client.screen.WeirdChroniclesInfoScreen;
import com.weirdchronicles.client.screen.WeirdIncreaseScreen;
import com.weirdchronicles.client.screen.WeirdStoreScreen;
import com.weirdchronicles.client.screen.WeirdTalkScreen;
import com.weirdchronicles.client.screen.WeirdTowerTeleportScreen;
import com.weirdchronicles.network.OpenGuiPacket;
import com.weirdchronicles.network.SyncPlayerDataPacket;
import net.minecraft.client.Minecraft;

/**
 * Client-only packet handler kept in com.weirdchronicles.client so dedicated
 * servers never load client classes.
 */
public final class ClientPacketHandler {
    private ClientPacketHandler() {}

    public static void handleSyncPlayerData(SyncPlayerDataPacket pkt) {
        ClientHudState.rankTier = pkt.rankTier;
        ClientHudState.rankLevel = pkt.rankLevel;
        ClientHudState.rankExp = pkt.rankExp;
        ClientHudState.copper = pkt.copper;
        ClientHudState.silver = pkt.silver;
        ClientHudState.gold = pkt.gold;
        ClientHudState.shieldNow = pkt.shieldNow;
        ClientHudState.shieldMax = pkt.shieldMax;
        ClientHudState.activeQuestId = pkt.activeQuestId;
        ClientHudState.activeQuestTitle = pkt.activeQuestTitle;
        ClientHudState.activeQuestDesc = pkt.activeQuestDesc;
        ClientHudState.unlockedChapters.clear();
        if (pkt.unlockedChapters != null) {
            ClientHudState.unlockedChapters.addAll(pkt.unlockedChapters);
        }
        ClientHudState.towerClearedFloor = pkt.towerClearedFloor;
        ClientHudState.cachedLuck = pkt.cachedLuck;
        ClientHudState.cachedBonusDamage = pkt.cachedBonusDamage;
        ClientHudState.cachedCrit = pkt.cachedCrit;
        ClientHudState.cachedDodge = pkt.cachedDodge;
        ClientHudState.cachedBloodsuck = pkt.cachedBloodsuck;
        ClientHudState.slotSummaries.clear();
        if (pkt.slotSummaries != null) {
            ClientHudState.slotSummaries.addAll(pkt.slotSummaries);
        }
        ClientHudState.qinggongEnabled = pkt.qinggongEnabled;
        ClientHudState.jixingEnabled = pkt.jixingEnabled;
    }

    public static void handleOpenGui(OpenGuiPacket pkt) {
        Minecraft mc = Minecraft.getInstance();
        switch (pkt.type) {
            case INCREASE -> mc.setScreen(new WeirdIncreaseScreen());
            case STORE -> mc.setScreen(new WeirdStoreScreen(pkt.arg));
            case TOWER -> {
                int cleared = 1;
                try {
                    if (pkt.arg != null && !pkt.arg.isEmpty()) cleared = Math.max(1, Integer.parseInt(pkt.arg));
                } catch (NumberFormatException ignored) {}
                mc.setScreen(new WeirdTowerTeleportScreen(cleared));
            }
            case TALK -> mc.setScreen(new WeirdTalkScreen(pkt.arg, pkt.pages));
            case INFO -> mc.setScreen(new WeirdChroniclesInfoScreen());
            case CLOSE -> mc.setScreen(null);
        }
    }
}
