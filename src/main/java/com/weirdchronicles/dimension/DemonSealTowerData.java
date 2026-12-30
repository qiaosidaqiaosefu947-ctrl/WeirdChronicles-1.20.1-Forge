package com.weirdchronicles.dimension;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Persistent world state for the 12-floor Demon Seal Tower (封魔塔 / dim4).
 * R5 hardening:
 * - Safely migrates legacy R3 saves (missing ActiveBatchId / ChallengeActive / ActiveChallengeFloor):
 *   preserves ClearedFloor & BaguaOrder, clears unverified transient killCount/floor12CountdownTicks,
 *   and schedules pending barrier cleanup for floors 2..12.
 * - Persists pendingBarrierCleanupFloors so unloaded chunks clear stale barriers upon ChunkEvent.Load.
 */
public class DemonSealTowerData extends SavedData {
    private static final String DATA_NAME = "weird_chronicles_demon_seal_tower";

    private int clearedFloor = 1;
    private int currentKillCount = 0;
    private int[] baguaOrder = new int[]{0, 1, 2, 3, 4, 5, 6, 7};
    private int floor12CountdownTicks = 0;
    private long activeBatchId = 0L;
    private boolean challengeActive = false;
    private int activeChallengeFloor = 0;
    private final Set<Integer> pendingBarrierCleanupFloors = new LinkedHashSet<>();

    public static DemonSealTowerData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(DemonSealTowerData::load, DemonSealTowerData::new, DATA_NAME);
    }

    public int getClearedFloor() { return clearedFloor; }
    public void setClearedFloor(int floor) { this.clearedFloor = Math.max(1, floor); setDirty(); }

    public int getCurrentKillCount() { return currentKillCount; }
    public void setCurrentKillCount(int count) { this.currentKillCount = Math.max(0, count); setDirty(); }

    public long getActiveBatchId() { return activeBatchId; }
    public boolean isChallengeActive() { return challengeActive; }
    public int getActiveChallengeFloor() { return activeChallengeFloor; }

    public Set<Integer> getPendingBarrierCleanupFloors() {
        return Collections.unmodifiableSet(pendingBarrierCleanupFloors);
    }

    public boolean hasPendingBarrierCleanupFloors() {
        return !pendingBarrierCleanupFloors.isEmpty();
    }

    public void addPendingBarrierCleanupFloor(int floor) {
        if (floor >= 2 && floor <= 12 && pendingBarrierCleanupFloors.add(floor)) {
            setDirty();
        }
    }

    public void removePendingBarrierCleanupFloor(int floor) {
        if (pendingBarrierCleanupFloors.remove(floor)) {
            setDirty();
        }
    }

    /**
     * Starts a fresh challenge batch on the given floor, invalidating any prior batch ID
     * and resetting currentKillCount to 0.
     */
    public long beginNewBatch(int floor) {
        this.activeBatchId++;
        this.challengeActive = true;
        this.activeChallengeFloor = floor;
        this.currentKillCount = 0;
        this.pendingBarrierCleanupFloors.remove(floor);
        setDirty();
        return this.activeBatchId;
    }

    /**
     * Advances to a new round batch ID on the same floor while preserving currentKillCount
     * (used between Floor 10 rounds so simultaneous AoE kills from the previous round cannot bleed in).
     */
    public long advanceBatchKeepingCount(int floor) {
        this.activeBatchId++;
        this.challengeActive = true;
        this.activeChallengeFloor = floor;
        setDirty();
        return this.activeBatchId;
    }

    /**
     * Ends the current active challenge and invalidates the current batch ID so lingering deaths cannot count.
     */
    public void endChallenge() {
        this.activeBatchId++;
        this.challengeActive = false;
        this.activeChallengeFloor = 0;
        this.currentKillCount = 0;
        this.floor12CountdownTicks = 0;
        setDirty();
    }

    public int[] getBaguaOrder() { return baguaOrder; }
    public void shuffleBaguaOrder() {
        List<Integer> list = new ArrayList<>(8);
        for (int i = 0; i < 8; i++) list.add(i);
        Collections.shuffle(list);
        for (int i = 0; i < 8; i++) baguaOrder[i] = list.get(i);
        currentKillCount = 0;
        setDirty();
    }

    public int getFloor12CountdownTicks() { return floor12CountdownTicks; }
    public void setFloor12CountdownTicks(int ticks) { this.floor12CountdownTicks = Math.max(0, ticks); setDirty(); }

    /**
     * Returns true only when a Floor 12 timed challenge is genuinely active and consistent.
     */
    public boolean isFloor12CountdownValid() {
        return floor12CountdownTicks > 0
                && challengeActive
                && activeChallengeFloor == 12
                && clearedFloor == 11
                && activeBatchId > 0L;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("ClearedFloor", clearedFloor);
        tag.putInt("KillCount", currentKillCount);
        tag.putIntArray("BaguaOrder", baguaOrder);
        tag.putInt("Floor12Countdown", floor12CountdownTicks);
        tag.putLong("ActiveBatchId", activeBatchId);
        tag.putBoolean("ChallengeActive", challengeActive);
        tag.putInt("ActiveChallengeFloor", activeChallengeFloor);
        int[] pendingArr = pendingBarrierCleanupFloors.stream().mapToInt(Integer::intValue).toArray();
        tag.putIntArray("PendingBarrierCleanupFloors", pendingArr);
        return tag;
    }

    public static DemonSealTowerData load(CompoundTag tag) {
        DemonSealTowerData d = new DemonSealTowerData();
        d.clearedFloor = Math.max(1, tag.getInt("ClearedFloor"));
        int[] bo = tag.getIntArray("BaguaOrder");
        if (bo.length == 8) d.baguaOrder = bo;

        boolean hasBatchSchema = tag.contains("ActiveBatchId")
                || tag.contains("ChallengeActive")
                || tag.contains("ActiveChallengeFloor");

        if (!hasBatchSchema) {
            // Legacy R3 save migration: preserve ClearedFloor, clear unverified transient challenge/countdown,
            // and schedule barrier cleanup for all challenge floors (2..12) so no stale R3 walls remain.
            d.currentKillCount = 0;
            d.floor12CountdownTicks = 0;
            d.activeBatchId = 0L;
            d.challengeActive = false;
            d.activeChallengeFloor = 0;
            for (int f = 2; f <= 12; f++) {
                d.pendingBarrierCleanupFloors.add(f);
            }
            d.setDirty();
            return d;
        }

        d.currentKillCount = Math.max(0, tag.getInt("KillCount"));
        d.floor12CountdownTicks = Math.max(0, tag.getInt("Floor12Countdown"));
        d.activeBatchId = Math.max(0L, tag.getLong("ActiveBatchId"));
        d.challengeActive = tag.getBoolean("ChallengeActive");
        d.activeChallengeFloor = Math.max(0, tag.getInt("ActiveChallengeFloor"));
        for (int f : tag.getIntArray("PendingBarrierCleanupFloors")) {
            if (f >= 2 && f <= 12) {
                d.pendingBarrierCleanupFloors.add(f);
            }
        }

        // Sanitize inconsistent countdown or challenge state so phantom Floor 12 timeout kills can never occur
        if (!d.isFloor12CountdownValid() && d.floor12CountdownTicks > 0) {
            d.floor12CountdownTicks = 0;
            d.setDirty();
        }
        if (d.challengeActive && (d.activeBatchId <= 0L || d.activeChallengeFloor < 2 || d.activeChallengeFloor > 12)) {
            d.challengeActive = false;
            d.activeChallengeFloor = 0;
            d.currentKillCount = 0;
            d.floor12CountdownTicks = 0;
            d.setDirty();
        }
        return d;
    }

    /**
     * Reset tower progress to Floor 1 cleared so Floor 2 (clearedFloor + 1) is immediately accessible,
     * and invalidate active batch ID so unloaded-chunk challenge mobs auto-discard when reloaded.
     */
    public void resetAll() {
        this.activeBatchId++;
        this.clearedFloor = 1;
        this.currentKillCount = 0;
        this.floor12CountdownTicks = 0;
        this.challengeActive = false;
        this.activeChallengeFloor = 0;
        this.setDirty();
    }
}
