package com.weirdchronicles.dimension;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.entity.EntityRankService;
import com.weirdchronicles.entity.WeirdMonsterEntity;
import com.weirdchronicles.registry.ModDimensions;
import com.weirdchronicles.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Full Java 1.20.1 Forge port of DimensionManager.py (12-floor 封魔塔 challenge).
 * R5 hardening:
 * - Floor 10: 8 stationary "fz" demons (0.6x2.0, unpushable, no chase/attack, empty loot), visible 4..11 labels,
 *   authoritative wc_bagua_index, strict 0 <= currentRound < targetRounds & valid 0..7 permutation check.
 * - Floor 2: natural demon base HP (200) & natural EntityRankService scaling (no artificial 300 HP lock), normal movement.
 * - Floors 3..12: exact fixed (ranks_class, ranks_level, finalMaxHp) via EntityRankService.applyFixedTowerRank.
 * - Deferred barrier cleanup via DemonSealTowerData.pendingBarrierCleanupFloors + ChunkEvent.Load.
 * - Atomic spawn rollback clears barriers too, and joinFloor checks active challenge state so players can safely retry.
 * - Floor 12 tick validates isFloor12CountdownValid() before ticking or applying timeout kill (prevents legacy-save phantom kills).
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID)
public final class DemonSealTowerService {
    public static final String TAG_BAGUA_INDEX = "wc_bagua_index";
    public static final String TAG_TOWER_CHALLENGE = "wc_tower_challenge";
    public static final String TAG_TOWER_FLOOR = "wc_tower_floor";
    public static final String TAG_TOWER_BATCH_ID = "wc_tower_batch_id";
    public static final String TAG_TOWER_COUNTED = "wc_tower_counted";

    public static final int[] BAGUA_DIGITS = {4, 5, 6, 7, 8, 9, 10, 11};
    public static final String[] BAGUA_SYMBOLS = {"☱", "☰", "☵", "☶", "☳", "☴", "☲", "☷"};

    public enum Floor10Outcome {
        IGNORE,
        WRONG,
        NEXT_ROUND,
        CLEARED
    }

    public record SpawnSpec(
            double x,
            double z,
            String entityPath,
            double health,
            int rankClass,
            int rankLevel,
            boolean fzMode
    ) {
        public boolean hasFixedRank() {
            return rankClass >= 0 && rankLevel >= 1;
        }

        public boolean hasLockedHealth() {
            return health > 0.0;
        }
    }

    public record FloorSpec(
            int floor,
            String targetEntityId,
            int targetCount,
            String message,
            boolean createBarrier,
            double tpX,
            double tpZ,
            List<SpawnSpec> spawns
    ) {}

    private static final Map<Integer, FloorSpec> FLOORS = new LinkedHashMap<>();

    static {
        FLOORS.put(1, new FloorSpec(1, "", 0, "> §a与传送石交互可前往其他楼层进行挑战.", false, 22.5, 24.5, List.of()));
        // Floor 2: Original DimensionManager.py has no 'spawn' rank/HP override (natural demon 200 base HP + natural ranks & normal movement, NOT fz)
        FLOORS.put(2, new FloorSpec(2, "weird_chronicles:demon", 3, "[§c目标§r] §a击败三只心魔.", true, 22.5, 24.5, List.of(
                new SpawnSpec(28.5, 33.5, "demon", -1, -1, -1, false),
                new SpawnSpec(31.5, 33.5, "demon", -1, -1, -1, false),
                new SpawnSpec(34.5, 33.5, "demon", -1, -1, -1, false)
        )));
        // Floors 3-12: Exact (ranks_class, ranks_level, health) from DimensionManager.py L35-187
        FLOORS.put(3, new FloorSpec(3, "weird_chronicles:boar_king", 1, "[§c目标§r] §a击败封豕.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "boar_king", 1200, 1, 25, false)
        )));
        FLOORS.put(4, new FloorSpec(4, "weird_chronicles:red_tiger", 1, "[§c目标§r] §a击败赤虎.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "red_tiger", 2300, 1, 25, false)
        )));
        FLOORS.put(5, new FloorSpec(5, "weird_chronicles:peach_fairy", 1, "[§c目标§r] §a击败桃灵妖.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "peach_fairy", 5000, 1, 25, false)
        )));
        FLOORS.put(6, new FloorSpec(6, "weird_chronicles:sworder", 1, "[§c目标§r] §a击败剑魔.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "sworder", 8000, 1, 25, false)
        )));
        FLOORS.put(7, new FloorSpec(7, "weird_chronicles:a_song", 1, "[§c目标§r] §a击败阿松.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "a_song", 5000, 2, 35, false)
        )));
        FLOORS.put(8, new FloorSpec(8, "weird_chronicles:island_master", 1, "[§c目标§r] §a击败岛主.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "island_master", 10000, 2, 25, false)
        )));
        FLOORS.put(9, new FloorSpec(9, "weird_chronicles:evil_sworder", 1, "[§c目标§r] §a击败邪剑仙.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "evil_sworder", 15000, 2, 25, false)
        )));
        FLOORS.put(10, new FloorSpec(10, "weird_chronicles:demon", 5, "§c你需要成功通过五次心魔考验，失败将重头开始.", false, 31.5, 33.5, List.of(
                new SpawnSpec(21.5, 33.5, "demon", 1, 1, 1, true),
                new SpawnSpec(24.5, 26.5, "demon", 2, 1, 1, true),
                new SpawnSpec(31.5, 23.5, "demon", 3, 1, 1, true),
                new SpawnSpec(38.5, 26.5, "demon", 4, 1, 1, true),
                new SpawnSpec(41.5, 33.5, "demon", 5, 1, 1, true),
                new SpawnSpec(38.5, 40.5, "demon", 6, 1, 1, true),
                new SpawnSpec(31.5, 43.5, "demon", 7, 1, 1, true),
                new SpawnSpec(24.5, 40.5, "demon", 8, 1, 1, true)
        )));
        FLOORS.put(11, new FloorSpec(11, "weird_chronicles:chain_iron_man", 1, "[§c目标§r] §a击败守门人.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "chain_iron_man", 35000, 2, 25, false)
        )));
        FLOORS.put(12, new FloorSpec(12, "weird_chronicles:chain_iron_beast", 1, "[§c目标§r] §a击败链铁兽 限时600秒.", true, 22.5, 24.5, List.of(
                new SpawnSpec(31.5, 33.5, "chain_iron_beast", 50000, 2, 25, false)
        )));
    }

    private DemonSealTowerService() {}

    public static @Nullable FloorSpec getFloorSpec(int floor) {
        return FLOORS.get(floor);
    }

    public static Map<Integer, FloorSpec> getAllFloorSpecs() {
        return Collections.unmodifiableMap(FLOORS);
    }

    public static int getBaguaHintDigit(int index) {
        if (index < 0 || index >= BAGUA_DIGITS.length) return -1;
        return BAGUA_DIGITS[index];
    }

    public static boolean isValidBaguaPermutation(int[] baguaOrder) {
        if (baguaOrder == null || baguaOrder.length != 8) return false;
        boolean[] seen = new boolean[8];
        for (int v : baguaOrder) {
            if (v < 0 || v >= 8 || seen[v]) return false;
            seen[v] = true;
        }
        return true;
    }

    public static boolean isValidTowerKill(boolean eventCanceled, boolean isTowerChallenge, boolean alreadyCounted,
                                           boolean challengeActive, int activeFloor, int mobFloor,
                                           long activeBatchId, long mobBatchId) {
        if (eventCanceled || !isTowerChallenge || alreadyCounted || !challengeActive) return false;
        if (activeFloor <= 1 || mobFloor != activeFloor) return false;
        return activeBatchId > 0L && mobBatchId == activeBatchId;
    }

    /**
     * Pure Floor 10 round evaluation (used directly in production & unit tests).
     * Strictly requires valid 0..7 permutation, 0 < targetRounds <= 8, 0 <= currentRound < targetRounds,
     * and 0 <= killedIndex < 8 (no HP-guessing fallback).
     */
    public static Floor10Outcome evaluateFloor10Kill(int[] baguaOrder, int currentRound, int killedIndex, int targetRounds) {
        if (!isValidBaguaPermutation(baguaOrder)) return Floor10Outcome.IGNORE;
        if (targetRounds <= 0 || targetRounds > 8) return Floor10Outcome.IGNORE;
        if (currentRound < 0 || currentRound >= targetRounds) return Floor10Outcome.IGNORE;
        if (killedIndex < 0 || killedIndex >= 8) return Floor10Outcome.IGNORE;
        int expectedIndex = baguaOrder[currentRound];
        if (killedIndex != expectedIndex) {
            return Floor10Outcome.WRONG;
        }
        return (currentRound + 1 >= targetRounds) ? Floor10Outcome.CLEARED : Floor10Outcome.NEXT_ROUND;
    }

    public static String getBaguaSymbol(int index) {
        if (index < 0 || index >= BAGUA_SYMBOLS.length) return "?";
        return BAGUA_SYMBOLS[index];
    }

    public static String formatFloor10TargetMessage(int baguaIndex) {
        String sym = getBaguaSymbol(baguaIndex);
        return "[§c目标§r] §a击败处于 §c" + sym + "§a 位的心魔.";
    }

    public static Component formatFloor10DemonName(int baguaIndex) {
        String sym = getBaguaSymbol(baguaIndex);
        return Component.literal("§e[心魔·" + sym + "]");
    }

    private static boolean isTowerChallengeMob(LivingEntity e) {
        return e.getPersistentData().getBoolean(TAG_TOWER_CHALLENGE);
    }

    private static boolean areBarrierCornersLoaded(ServerLevel level, int yBase) {
        return level.isLoaded(new BlockPos(20, yBase, 22))
                && level.isLoaded(new BlockPos(42, yBase, 22))
                && level.isLoaded(new BlockPos(20, yBase, 44))
                && level.isLoaded(new BlockPos(42, yBase, 44));
    }

    private static void flushPendingBarrierCleanups(ServerLevel level, DemonSealTowerData data) {
        if (!data.hasPendingBarrierCleanupFloors()) return;
        List<Integer> pending = new ArrayList<>(data.getPendingBarrierCleanupFloors());
        for (int floor : pending) {
            int yBase = -18 + floor * 20;
            if (areBarrierCornersLoaded(level, yBase)) {
                setBarrierWalls(level, yBase, false);
                data.removePendingBarrierCleanupFloor(floor);
            }
        }
    }

    public static void joinFloor(ServerPlayer player, int floor) {
        FloorSpec spec = FLOORS.get(floor);
        if (spec == null || player.getServer() == null) return;
        ServerLevel towerLevel = player.getServer().getLevel(ModDimensions.DEMON_SEAL);
        if (towerLevel == null) return;
        DimensionStructureService.ensureDimensionStructures(towerLevel, "demon_seal");

        DemonSealTowerData data = DemonSealTowerData.get(player.getServer().overworld());
        if (floor > 1 && floor > data.getClearedFloor() + 1) {
            player.sendSystemMessage(Component.literal("§c尚未解锁第 " + floor + " 层，请先通关第 " + (data.getClearedFloor() + 1) + " 层。"));
            return;
        }
        int yBase = -18 + floor * 20;
        int ySpawn = -15 + floor * 20;

        AABB arena = (floor == 10)
                ? new AABB(19, yBase, 21, 43, yBase + 16, 45)
                : new AABB(20, yBase, 22, 42, yBase + 16, 44);
        boolean playerAlreadyInside = !towerLevel.getEntitiesOfClass(ServerPlayer.class, arena).isEmpty();
        boolean activeChallengeRunning = playerAlreadyInside
                && data.isChallengeActive()
                && data.getActiveChallengeFloor() == floor
                && data.getActiveBatchId() > 0L;

        player.teleportTo(towerLevel, spec.tpX(), ySpawn, spec.tpZ(), player.getYRot(), player.getXRot());
        flushPendingBarrierCleanups(towerLevel, data);

        if (floor > data.getClearedFloor()) {
            player.sendSystemMessage(Component.literal(spec.message()));
            if (!activeChallengeRunning) {
                if (floor == 10) {
                    data.shuffleBaguaOrder();
                }
                for (LivingEntity mob : towerLevel.getEntitiesOfClass(LivingEntity.class, arena, DemonSealTowerService::isTowerChallengeMob)) {
                    mob.remove(Entity.RemovalReason.DISCARDED);
                }
                if (floor == 2) {
                    AABB f2Chamber = new AABB(16, 18, 16, 48, 42, 48);
                    for (LivingEntity stray : towerLevel.getEntitiesOfClass(LivingEntity.class, f2Chamber,
                            e -> e.getType() == ModEntities.DEMON.get() && !isTowerChallengeMob(e))) {
                        stray.remove(Entity.RemovalReason.DISCARDED);
                    }
                }
                // Always reset kill count on fresh arena entry or retry after failed spawn
                spawnFloorEntities(towerLevel, data, spec, true);
            } else if (floor == 10) {
                int idx = data.getBaguaOrder()[Math.min(7, data.getCurrentKillCount())];
                player.sendSystemMessage(Component.literal(formatFloor10TargetMessage(idx)));
            }
        }
    }

    /**
     * Atomically spawns all required challenge mobs for the floor.
     * If any required mob fails to create or enter the world, rolls back all spawned mobs AND clears barriers.
     */
    private static boolean spawnFloorEntities(ServerLevel level, DemonSealTowerData data, FloorSpec spec, boolean resetKillCount) {
        int yBase = -18 + spec.floor() * 20;
        int ySpawn = -15 + spec.floor() * 20;

        long batchId = resetKillCount
                ? data.beginNewBatch(spec.floor())
                : data.advanceBatchKeepingCount(spec.floor());

        List<SpawnSpec> spawns = spec.spawns();
        List<LivingEntity> spawnedMobs = new ArrayList<>(spawns.size());

        for (int i = 0; i < spawns.size(); i++) {
            SpawnSpec sp = spawns.get(i);
            EntityType<?> type = ModEntities.getById(sp.entityPath());
            if (type == null) {
                rollbackSpawned(spawnedMobs, data, level, spec.floor(), yBase);
                return false;
            }
            Entity ent = type.create(level);
            if (!(ent instanceof LivingEntity living)) {
                rollbackSpawned(spawnedMobs, data, level, spec.floor(), yBase);
                return false;
            }

            living.moveTo(sp.x(), ySpawn, sp.z(), 0, 0);
            living.getPersistentData().putBoolean(TAG_TOWER_CHALLENGE, true);
            living.getPersistentData().putInt(TAG_TOWER_FLOOR, spec.floor());
            living.getPersistentData().putLong(TAG_TOWER_BATCH_ID, batchId);

            if (spec.floor() == 10) {
                living.getPersistentData().putInt(TAG_BAGUA_INDEX, i);
            }

            if (sp.fzMode() && living instanceof WeirdMonsterEntity monster) {
                monster.setFzMode(true);
            }

            if (sp.hasFixedRank() && sp.hasLockedHealth()) {
                // R10 (R9-UNFIXED-01): Floor 10 demons MUST NOT show spoiler Bagua nameplate
                EntityRankService.applyFixedTowerRank(living, sp.rankClass(), sp.rankLevel(), sp.health(), null);
                if (spec.floor() == 10) {
                    living.setCustomName(null);
                    living.setCustomNameVisible(false);
                }
            }
            // Floor 2 has no fixed rank or HP override: natural EntityRankService scaling runs on addFreshEntity

            if (!level.addFreshEntity(living)) {
                rollbackSpawned(spawnedMobs, data, level, spec.floor(), yBase);
                return false;
            }
            spawnedMobs.add(living);
        }

        if (spec.createBarrier()) {
            setBarrierWalls(level, yBase, true);
        }

        if (spec.floor() == 10) {
            int idx = data.getBaguaOrder()[Math.min(7, data.getCurrentKillCount())];
            AABB arena = new AABB(19, yBase, 21, 43, yBase + 16, 45);
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, arena)) {
                p.sendSystemMessage(Component.literal(formatFloor10TargetMessage(idx)));
            }
        }

        if (spec.floor() == 12) {
            data.setFloor12CountdownTicks(600 * 20); // 600s at Java 20 TPS
        }
        return true;
    }

    private static void rollbackSpawned(List<LivingEntity> spawnedMobs, DemonSealTowerData data,
                                        ServerLevel level, int floor, int yBase) {
        for (LivingEntity mob : spawnedMobs) {
            mob.remove(Entity.RemovalReason.DISCARDED);
        }
        if (areBarrierCornersLoaded(level, yBase)) {
            setBarrierWalls(level, yBase, false);
            data.removePendingBarrierCleanupFloor(floor);
        } else {
            data.addPendingBarrierCleanupFloor(floor);
        }
        data.endChallenge();
        AABB arena = new AABB(20, yBase, 22, 42, yBase + 16, 44);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, arena)) {
            p.sendSystemMessage(Component.literal("§c封魔塔挑战怪物生成失败，已自动回滚并解除结界，可重新发起挑战。"));
        }
    }

    /**
     * Unified Demon Seal Tower reset invoked by seal_demon_scroll:
     * invalidates active batch & countdown, removes barriers and challenge mobs across loaded floors,
     * queues unloaded floors in pendingBarrierCleanupFloors for ChunkEvent.Load cleanup,
     * resets progress to Floor 1 cleared (Floor 2 ready), and teleports tower players to (32, 5, 32).
     */
    public static void resetTower(MinecraftServer server, @Nullable ServerPlayer initiator) {
        DemonSealTowerData data = DemonSealTowerData.get(server.overworld());
        data.resetAll();

        ServerLevel towerLevel = server.getLevel(ModDimensions.DEMON_SEAL);
        if (towerLevel != null) {
            for (int floor = 2; floor <= 12; floor++) {
                int yBase = -18 + floor * 20;
                if (areBarrierCornersLoaded(towerLevel, yBase)) {
                    setBarrierWalls(towerLevel, yBase, false);
                    data.removePendingBarrierCleanupFloor(floor);
                    AABB arena = new AABB(18, yBase - 2, 20, 44, yBase + 18, 46);
                    for (LivingEntity mob : towerLevel.getEntitiesOfClass(LivingEntity.class, arena, DemonSealTowerService::isTowerChallengeMob)) {
                        mob.remove(Entity.RemovalReason.DISCARDED);
                    }
                } else {
                    data.addPendingBarrierCleanupFloor(floor);
                }
            }
        } else {
            for (int floor = 2; floor <= 12; floor++) {
                data.addPendingBarrierCleanupFloor(floor);
            }
        }

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (ModDimensions.DEMON_SEAL.equals(sp.level().dimension())) {
                sp.teleportTo(32.0, 5.0, 32.0);
            }
        }
        if (initiator != null) {
            initiator.sendSystemMessage(Component.literal("§6[封魔重置卷轴] §a已重置封魔塔通关进度并清理残留挑战怪与结界。"));
        }
    }

    private static void setBarrierWalls(ServerLevel level, int yBase, boolean place) {
        Block barrier = ForgeRegistries.BLOCKS.getValue(new ResourceLocation(WeirdChroniclesMod.MOD_ID, "weird_chronicles_barrier"));
        if (barrier == null) barrier = Blocks.BARRIER;
        Block targetBlock = place ? barrier : Blocks.AIR;
        Block expectedBlock = place ? Blocks.AIR : barrier;

        for (int y = yBase; y <= yBase + 16; y++) {
            for (int x = 20; x <= 42; x++) {
                replaceIfMatch(level, new BlockPos(x, y, 22), expectedBlock, targetBlock);
                replaceIfMatch(level, new BlockPos(x, y, 44), expectedBlock, targetBlock);
            }
            for (int z = 22; z <= 44; z++) {
                replaceIfMatch(level, new BlockPos(20, y, z), expectedBlock, targetBlock);
                replaceIfMatch(level, new BlockPos(42, y, z), expectedBlock, targetBlock);
            }
        }
    }

    private static void replaceIfMatch(ServerLevel level, BlockPos pos, Block expected, Block replacement) {
        if (level.getBlockState(pos).is(expected)) {
            level.setBlock(pos, replacement.defaultBlockState(), 3);
        }
    }

    /**
     * Deferred barrier cleanup when previously unloaded Demon Seal Tower chunks finish loading.
     */
    @SubscribeEvent
    public static void onTowerChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!ModDimensions.DEMON_SEAL.equals(sl.dimension())) return;
        DemonSealTowerData data = DemonSealTowerData.get(sl.getServer().overworld());
        flushPendingBarrierCleanups(sl, data);
    }

    /**
     * Deferred entity cleanup for unloaded chunks: discards stale tower challenge mobs whose batch ID
     * no longer matches the active challenge (e.g., after seal_demon_scroll reset or floor clear).
     */
    @SubscribeEvent
    public static void onTowerEntityJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        if (!ModDimensions.DEMON_SEAL.equals(sl.dimension())) return;
        if (!(event.getEntity() instanceof LivingEntity living)) return;
        if (!isTowerChallengeMob(living)) return;

        DemonSealTowerData data = DemonSealTowerData.get(sl.getServer().overworld());
        long mobBatchId = living.getPersistentData().getLong(TAG_TOWER_BATCH_ID);
        int mobFloor = living.getPersistentData().getInt(TAG_TOWER_FLOOR);
        if (!data.isChallengeActive()
                || mobBatchId != data.getActiveBatchId()
                || mobFloor != data.getActiveChallengeFloor()) {
            living.remove(Entity.RemovalReason.DISCARDED);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTowerEntityDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel sl)) return;
        if (!ModDimensions.DEMON_SEAL.equals(sl.dimension())) return;
        MinecraftServer server = sl.getServer();
        DemonSealTowerData data = DemonSealTowerData.get(server.overworld());
        int activeFloor = data.getClearedFloor() + 1;
        FloorSpec spec = FLOORS.get(activeFloor);
        if (spec == null) return;

        boolean validKill = isValidTowerKill(
                event.isCanceled(),
                isTowerChallengeMob(dead),
                dead.getPersistentData().getBoolean(TAG_TOWER_COUNTED),
                data.isChallengeActive(),
                activeFloor,
                dead.getPersistentData().getInt(TAG_TOWER_FLOOR),
                data.getActiveBatchId(),
                dead.getPersistentData().getLong(TAG_TOWER_BATCH_ID)
        );
        if (!validKill) return;

        ResourceLocation killedKey = ForgeRegistries.ENTITY_TYPES.getKey(dead.getType());
        if (killedKey == null || !spec.targetEntityId().equals(killedKey.toString())) return;

        int yBase = -18 + activeFloor * 20;
        AABB arena = new AABB(20, yBase, 22, 42, yBase + 16, 44);
        if (!arena.inflate(2.0).contains(dead.position())) {
            return;
        }

        // Single-count guard before mutating any state
        dead.getPersistentData().putBoolean(TAG_TOWER_COUNTED, true);

        if (activeFloor == 10) {
            if (!dead.getPersistentData().contains(TAG_BAGUA_INDEX)) {
                return;
            }
            int killedIndex = dead.getPersistentData().getInt(TAG_BAGUA_INDEX);
            Floor10Outcome outcome = evaluateFloor10Kill(data.getBaguaOrder(), data.getCurrentKillCount(), killedIndex, spec.targetCount());
            if (outcome == Floor10Outcome.IGNORE) {
                return;
            }

            if (outcome == Floor10Outcome.WRONG) {
                data.endChallenge();
                for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, arena, DemonSealTowerService::isTowerChallengeMob)) {
                    mob.remove(Entity.RemovalReason.DISCARDED);
                }
                for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, arena)) {
                    p.teleportTo(sl, 32.0, 5.0, 32.0, p.getYRot(), p.getXRot());
                    p.sendSystemMessage(Component.literal("<心魔> §c你输了!"));
                }
                return;
            }

            if (outcome == Floor10Outcome.NEXT_ROUND) {
                data.setCurrentKillCount(data.getCurrentKillCount() + 1);
                for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, arena, DemonSealTowerService::isTowerChallengeMob)) {
                    mob.remove(Entity.RemovalReason.DISCARDED);
                }
                for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, arena)) {
                    p.teleportTo(sl, 31.5, yBase + 3.0, 33.5, p.getYRot(), p.getXRot());
                }
                spawnFloorEntities(sl, data, spec, false);
                return;
            }

            // Floor10Outcome.CLEARED
            for (LivingEntity mob : sl.getEntitiesOfClass(LivingEntity.class, arena, DemonSealTowerService::isTowerChallengeMob)) {
                mob.remove(Entity.RemovalReason.DISCARDED);
            }
            for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, arena)) {
                p.teleportTo(sl, 31.5, yBase + 3.0, 33.5, p.getYRot(), p.getXRot());
            }
            data.setClearedFloor(data.getClearedFloor() + 1);
            data.endChallenge();
            for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, arena)) {
                p.sendSystemMessage(Component.literal("[§c目标§r] §a目标达成."));
            }
            return;
        }

        if (activeFloor == 12) {
            data.setFloor12CountdownTicks(0);
        }

        if (data.getCurrentKillCount() + 1 >= spec.targetCount()) {
            setBarrierWalls(sl, yBase, false);
            data.setClearedFloor(data.getClearedFloor() + 1);
            data.endChallenge();
            for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, arena)) {
                p.sendSystemMessage(Component.literal("[§c目标§r] §a目标达成."));
            }
        } else {
            data.setCurrentKillCount(data.getCurrentKillCount() + 1);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        DemonSealTowerData data = DemonSealTowerData.get(server.overworld());
        int cd = data.getFloor12CountdownTicks();
        if (cd <= 0) return;

        // Guard against legacy or inconsistent saves: never penalize unless a real Floor 12 batch is active
        if (!data.isFloor12CountdownValid()) {
            data.setFloor12CountdownTicks(0);
            return;
        }

        ServerLevel tower = server.getLevel(ModDimensions.DEMON_SEAL);
        if (tower != null) {
            int yBase12 = -18 + 12 * 20; // 222
            AABB floor12 = new AABB(16, 214, 16, 48, 246, 48);
            if (cd == 9600 || cd == 6000 || cd == 3600 || cd == 2400) {
                int secs = cd / 20;
                for (ServerPlayer p : tower.getEntitiesOfClass(ServerPlayer.class, floor12)) {
                    p.sendSystemMessage(Component.literal("§c[封魔塔12层] 剩余时间: §e" + secs + " 秒！"));
                }
            }
            if (cd == 1) {
                // End challenge FIRST so timeout penalty executes strictly once
                data.endChallenge();
                for (ServerPlayer p : tower.getEntitiesOfClass(ServerPlayer.class, floor12)) {
                    p.sendSystemMessage(Component.literal("§c封魔塔第12层挑战超时，试炼失败！"));
                    p.kill();
                }
                for (LivingEntity mob : tower.getEntitiesOfClass(LivingEntity.class, floor12, DemonSealTowerService::isTowerChallengeMob)) {
                    mob.remove(Entity.RemovalReason.DISCARDED);
                }
                if (areBarrierCornersLoaded(tower, yBase12)) {
                    setBarrierWalls(tower, yBase12, false);
                } else {
                    data.addPendingBarrierCleanupFloor(12);
                }
                return;
            } else if (cd % 20 == 0) {
                int sec = cd / 20;
                if (sec == 60 || sec == 30 || sec <= 10) {
                    for (ServerPlayer p : tower.getEntitiesOfClass(ServerPlayer.class, floor12)) {
                        p.sendSystemMessage(Component.literal("§c倒计时 " + sec + " 秒"));
                    }
                }
            }
        }
        data.setFloor12CountdownTicks(cd - 1);
    }
}
