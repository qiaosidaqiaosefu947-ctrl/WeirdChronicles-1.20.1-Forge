package com.weirdchronicles.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

public class SyncPlayerDataPacket {
    public final int rankTier;
    public final int rankLevel;
    public final int rankExp;
    public final int copper;
    public final int silver;
    public final int gold;
    public final int shieldNow;
    public final int shieldMax;
    public final String activeQuestId;
    public final String activeQuestTitle;
    public final String activeQuestDesc;
    public final Set<String> unlockedChapters;
    public final int towerClearedFloor;
    public final double cachedLuck;
    public final double cachedBonusDamage;
    public final double cachedCrit;
    public final double cachedDodge;
    public final double cachedBloodsuck;
    public final List<String> slotSummaries;
    public final boolean qinggongEnabled;
    public final boolean jixingEnabled;

    public SyncPlayerDataPacket(int rankTier, int rankLevel, int rankExp,
                                int copper, int silver, int gold,
                                int shieldNow, int shieldMax,
                                String activeQuestId, String activeQuestTitle, String activeQuestDesc,
                                Set<String> unlockedChapters) {
        this(rankTier, rankLevel, rankExp, copper, silver, gold, shieldNow, shieldMax,
                activeQuestId, activeQuestTitle, activeQuestDesc, unlockedChapters,
                1, 0.0, 0.0, 0.0, 0.0, 0.0, Collections.emptyList());
    }

    public SyncPlayerDataPacket(int rankTier, int rankLevel, int rankExp,
                                int copper, int silver, int gold,
                                int shieldNow, int shieldMax,
                                String activeQuestId, String activeQuestTitle, String activeQuestDesc,
                                Set<String> unlockedChapters,
                                int towerClearedFloor, double cachedLuck,
                                double cachedBonusDamage, double cachedCrit,
                                double cachedDodge, double cachedBloodsuck,
                                List<String> slotSummaries) {
        this.rankTier = rankTier;
        this.rankLevel = rankLevel;
        this.rankExp = rankExp;
        this.copper = copper;
        this.silver = silver;
        this.gold = gold;
        this.shieldNow = shieldNow;
        this.shieldMax = shieldMax;
        this.activeQuestId = activeQuestId == null ? "" : activeQuestId;
        this.activeQuestTitle = activeQuestTitle == null ? "" : activeQuestTitle;
        this.activeQuestDesc = activeQuestDesc == null ? "" : activeQuestDesc;
        this.unlockedChapters = unlockedChapters == null ? Collections.emptySet() : new HashSet<>(unlockedChapters);
        this.towerClearedFloor = Math.max(1, Math.min(12, towerClearedFloor));
        this.cachedLuck = cachedLuck;
        this.cachedBonusDamage = cachedBonusDamage;
        this.cachedCrit = cachedCrit;
        this.cachedDodge = cachedDodge;
        this.cachedBloodsuck = cachedBloodsuck;
        this.slotSummaries = slotSummaries == null ? Collections.emptyList() : List.copyOf(slotSummaries);
        this.qinggongEnabled = true;
        this.jixingEnabled = true;
    }

    public SyncPlayerDataPacket(int rankTier, int rankLevel, int rankExp,
                                int copper, int silver, int gold,
                                int shieldNow, int shieldMax,
                                String activeQuestId, String activeQuestTitle, String activeQuestDesc,
                                Set<String> unlockedChapters,
                                int towerClearedFloor, double cachedLuck,
                                double cachedBonusDamage, double cachedCrit,
                                double cachedDodge, double cachedBloodsuck,
                                List<String> slotSummaries,
                                boolean qinggongEnabled, boolean jixingEnabled) {
        this.rankTier = rankTier;
        this.rankLevel = rankLevel;
        this.rankExp = rankExp;
        this.copper = copper;
        this.silver = silver;
        this.gold = gold;
        this.shieldNow = shieldNow;
        this.shieldMax = shieldMax;
        this.activeQuestId = activeQuestId == null ? "" : activeQuestId;
        this.activeQuestTitle = activeQuestTitle == null ? "" : activeQuestTitle;
        this.activeQuestDesc = activeQuestDesc == null ? "" : activeQuestDesc;
        this.unlockedChapters = unlockedChapters == null ? Collections.emptySet() : new HashSet<>(unlockedChapters);
        this.towerClearedFloor = Math.max(1, Math.min(12, towerClearedFloor));
        this.cachedLuck = cachedLuck;
        this.cachedBonusDamage = cachedBonusDamage;
        this.cachedCrit = cachedCrit;
        this.cachedDodge = cachedDodge;
        this.cachedBloodsuck = cachedBloodsuck;
        this.slotSummaries = slotSummaries == null ? Collections.emptyList() : List.copyOf(slotSummaries);
        this.qinggongEnabled = qinggongEnabled;
        this.jixingEnabled = jixingEnabled;
    }

    public SyncPlayerDataPacket(FriendlyByteBuf buf) {
        this.rankTier = buf.readInt();
        this.rankLevel = buf.readInt();
        this.rankExp = buf.readInt();
        this.copper = buf.readInt();
        this.silver = buf.readInt();
        this.gold = buf.readInt();
        this.shieldNow = buf.readInt();
        this.shieldMax = buf.readInt();
        this.activeQuestId = buf.readUtf(64);
        this.activeQuestTitle = buf.readUtf(128);
        this.activeQuestDesc = buf.readUtf(256);
        int chCount = Math.min(64, Math.max(0, buf.readInt()));
        Set<String> set = new HashSet<>();
        for (int i = 0; i < chCount; i++) {
            set.add(buf.readUtf(64));
        }
        this.unlockedChapters = set;
        this.towerClearedFloor = Math.max(1, Math.min(12, buf.readInt()));
        this.cachedLuck = buf.readDouble();
        this.cachedBonusDamage = buf.readDouble();
        this.cachedCrit = buf.readDouble();
        this.cachedDodge = buf.readDouble();
        this.cachedBloodsuck = buf.readDouble();
        int slotCnt = Math.min(8, Math.max(0, buf.readInt()));
        List<String> slots = new ArrayList<>(slotCnt);
        for (int i = 0; i < slotCnt; i++) {
            slots.add(buf.readUtf(128));
        }
        this.slotSummaries = slots;
        this.qinggongEnabled = buf.readBoolean();
        this.jixingEnabled = buf.readBoolean();
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeInt(rankTier);
        buf.writeInt(rankLevel);
        buf.writeInt(rankExp);
        buf.writeInt(copper);
        buf.writeInt(silver);
        buf.writeInt(gold);
        buf.writeInt(shieldNow);
        buf.writeInt(shieldMax);
        buf.writeUtf(activeQuestId, 64);
        buf.writeUtf(activeQuestTitle, 128);
        buf.writeUtf(activeQuestDesc, 256);
        buf.writeInt(unlockedChapters.size());
        for (String ch : unlockedChapters) {
            buf.writeUtf(ch == null ? "" : ch, 64);
        }
        buf.writeInt(towerClearedFloor);
        buf.writeDouble(cachedLuck);
        buf.writeDouble(cachedBonusDamage);
        buf.writeDouble(cachedCrit);
        buf.writeDouble(cachedDodge);
        buf.writeDouble(cachedBloodsuck);
        buf.writeInt(slotSummaries.size());
        for (String s : slotSummaries) {
            buf.writeUtf(s == null ? "" : s, 128);
        }
        buf.writeBoolean(qinggongEnabled);
        buf.writeBoolean(jixingEnabled);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.weirdchronicles.client.ClientPacketHandler.handleSyncPlayerData(this)));
        ctx.get().setPacketHandled(true);
    }
}
