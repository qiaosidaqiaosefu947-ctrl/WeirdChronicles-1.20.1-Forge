package com.weirdchronicles.dimension;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/**
 * Places dimension-specific .nbt structures (converted from NetEase .mcstructure)
 * once per ServerLevel with per-shard placement tracking & placeInWorld return checks,
 * preventing partial-retry NPC/block duplication while persisting exact landmark coordinates.
 */
public class DimensionStructureService {
    private static final ResourceLocation RUIN_CHEST_LOOT = new ResourceLocation(WeirdChroniclesMod.MOD_ID, "chests/ruin_chest");

    public static void ensureDimensionStructures(ServerLevel level, String dimKeyName) {
        if (level == null || dimKeyName == null || "overworld".equals(dimKeyName)) {
            return;
        }
        PlacementState state = getState(level);
        if (state.isPlaced()) {
            return;
        }

        boolean allOk = true;
        switch (dimKeyName) {
            case "demon_seal" -> allOk = placeDemonSealTower(level, state);
            case "naihe_bridge" -> allOk = placeNaiheBridge(level, state);
            case "boar_forest" -> {
                allOk &= placeAtSurface(level, state, "lierenfang", 24, 24);
                allOk &= placeAtSurface(level, state, "touliezhe", -48, 32);
                allOk &= placeAtSurface(level, state, "yezhuchaoxue", 64, -48);
            }
            case "jingyang_ridge" -> {
                allOk &= placeAtSurface(level, state, "jiuguan", 24, 24);
                allOk &= placeAtSurface(level, state, "shanzaiqianxian", -56, 40);
                allOk &= placeAtSurface(level, state, "jushi", 72, -40);
            }
            case "peach_island" -> {
                allOk &= placeAtSurface(level, state, "nongyuantianju", 24, 24);
                allOk &= placeAtSurface(level, state, "nupufang", -52, 36);
                allOk &= place2x2AtSurface(level, state, "juxingtaoshu_0", "juxingtaoshu_1", "juxingtaoshu_2", "juxingtaoshu_3", 64, -64);
            }
            case "sword_tomb" -> {
                allOk &= place2x2AtSurface(level, state, "jiange_0", "jiange_1", "jiange_2", "jiange_3", 24, 24);
                allOk &= placeAtSurface(level, state, "fengjiantai", -64, -48);
            }
            case "ghostfire_forest" -> {
                allOk &= placeAtSurface(level, state, "zhenhunbei", 20, 20);
                allOk &= placeAtSurface(level, state, "luanzanggang", -56, 40);
                allOk &= placeAtSurface(level, state, "gufen0", 56, -40);
                allOk &= placeAtSurface(level, state, "gufen1", -48, -56);
            }
            case "silent_plain" -> {
                allOk &= placeAtSurface(level, state, "zhenhunbei", 20, 20);
                allOk &= placeAtSurface(level, state, "suihunlong", -56, 36);
                allOk &= placeAtSurface(level, state, "huyaojitan", 64, -52);
            }
            case "fengdu_ruins" -> {
                allOk &= placeAtSurface(level, state, "zhenhunbei", 20, 20);
                allOk &= place2x2AtSurface(level, state, "zhongkuijitan_1", "zhongkuijitan_2", "zhongkuijitan_3", "zhongkuijitan_4", 64, -64);
                allOk &= placeAtSurface(level, state, "fengdufeixu0", -52, 32);
                allOk &= placeAtSurface(level, state, "fengdufeixu1", -52, -48);
            }
            default -> {
                // underworld or other open dimension without fixed landmark override
            }
        }

        if (allOk) {
            state.markPlaced();
        } else {
            WeirdChroniclesMod.LOGGER.warn("Some structures failed to place in dimension {}; already-placed shards are cached and only failed shards will retry.", dimKeyName);
        }
    }

    private static PlacementState getState(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                PlacementState::load,
                PlacementState::new,
                "weird_chronicles_dim_structures"
        );
    }

    private static boolean placeDemonSealTower(ServerLevel level, PlacementState state) {
        boolean allOk = true;
        int index = 0;
        for (int z = 0; z <= 48; z += 16) {
            for (int x = 0; x <= 48; x += 16) {
                allOk &= placeStructureOnce(level, state, "fengmo_" + index, new BlockPos(x, 0, z));
                index++;
            }
        }
        state.recordLandmark("fengmo_0", new BlockPos(32, 5, 32));
        return allOk;
    }

    private static boolean placeNaiheBridge(ServerLevel level, PlacementState state) {
        boolean allOk = true;
        allOk &= placeStructureOnce(level, state, "naiheqiao_1", new BlockPos(0, 63, 0));
        allOk &= placeStructureOnce(level, state, "naiheqiao_2", new BlockPos(0, 63, 16));
        allOk &= placeStructureOnce(level, state, "naiheqiao_3", new BlockPos(16, 63, 0));
        allOk &= placeStructureOnce(level, state, "naiheqiao_4", new BlockPos(16, 63, 16));
        state.recordLandmark("naiheqiao_1", new BlockPos(16, 64, 16));
        return allOk;
    }

    private static boolean placeAtSurface(ServerLevel level, PlacementState state, String structureName, int x, int z) {
        if (state.isShardPlaced(structureName)) return true;
        level.getChunk(x >> 4, z >> 4);
        int y = Math.max(level.getMinBuildHeight() + 4, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1);
        BlockPos origin = new BlockPos(x, y, z);
        boolean ok = placeStructureOnce(level, state, structureName, origin);
        if (ok) {
            state.recordLandmark(structureName, origin);
        }
        return ok;
    }

    private static boolean place2x2AtSurface(ServerLevel level, PlacementState state, String s00, String s10, String s01, String s11, int baseX, int baseZ) {
        level.getChunk(baseX >> 4, baseZ >> 4);
        BlockPos existing = state.getLandmark(s00);
        int y = existing != null
                ? existing.getY()
                : Math.max(level.getMinBuildHeight() + 4, level.getHeight(Heightmap.Types.WORLD_SURFACE, baseX + 16, baseZ + 16) - 1);
        boolean ok = true;
        ok &= placeStructureOnce(level, state, s00, new BlockPos(baseX, y, baseZ));
        ok &= placeStructureOnce(level, state, s10, new BlockPos(baseX + 16, y, baseZ));
        ok &= placeStructureOnce(level, state, s01, new BlockPos(baseX, y, baseZ + 16));
        ok &= placeStructureOnce(level, state, s11, new BlockPos(baseX + 16, y, baseZ + 16));
        if (ok) {
            state.recordLandmark(s00, new BlockPos(baseX, y, baseZ));
        }
        return ok;
    }

    private static boolean placeStructureOnce(ServerLevel level, PlacementState state, String structureName, BlockPos origin) {
        if (state.isShardPlaced(structureName)) {
            return true;
        }
        ResourceLocation id = new ResourceLocation(WeirdChroniclesMod.MOD_ID, structureName);
        Optional<StructureTemplate> opt = level.getStructureManager().get(id);
        if (opt.isEmpty()) {
            WeirdChroniclesMod.LOGGER.warn("Missing structure template: {}", id);
            return false;
        }
        for (int dx = 0; dx <= 16; dx += 16) {
            for (int dz = 0; dz <= 16; dz += 16) {
                level.getChunk((origin.getX() + dx) >> 4, (origin.getZ() + dz) >> 4);
            }
        }
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(false);
        StructureTemplate template = opt.get();
        boolean placed = template.placeInWorld(level, origin, origin, settings, level.random, 2);
        if (!placed) {
            WeirdChroniclesMod.LOGGER.warn("StructureTemplate.placeInWorld returned false for {} at {}", id, origin);
            return false;
        }
        Vec3i size = template.getSize();
        for (BlockPos pos : BlockPos.betweenClosed(origin, origin.offset(Math.max(0, size.getX() - 1), Math.max(0, size.getY() - 1), Math.max(0, size.getZ() - 1)))) {
            if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest && needsRuinLoot(chest)) {
                chest.setLootTable(RUIN_CHEST_LOOT, level.random.nextLong());
            }
        }
        state.markShardPlaced(structureName);
        return true;
    }

    public static BlockPos locateStructure(ServerLevel level, String dimKeyName, String structureName) {
        if (level == null || dimKeyName == null || structureName == null) return null;
        ensureDimensionStructures(level, dimKeyName);
        PlacementState state = getState(level);
        BlockPos saved = state.getLandmark(structureName);
        if (saved != null) return saved;

        if ("jingyang_ridge".equals(dimKeyName) && "jushi".equals(structureName)) {
            int y = Math.max(level.getMinBuildHeight() + 4, level.getHeight(Heightmap.Types.WORLD_SURFACE, 72, -40) - 1);
            return new BlockPos(72, y, -40);
        }
        return locateLandmark(level, dimKeyName);
    }

    public static Map<String, BlockPos> locateAllLandmarks(ServerLevel level, String dimKeyName) {
        if (level == null || dimKeyName == null) return Collections.emptyMap();
        ensureDimensionStructures(level, dimKeyName);
        return getState(level).getAllLandmarks();
    }

    public static BlockPos locateLandmark(ServerLevel level, String dimKeyName) {
        if (level == null || dimKeyName == null) return null;
        ensureDimensionStructures(level, dimKeyName);
        PlacementState state = getState(level);
        if (!state.getAllLandmarks().isEmpty()) {
            return state.getAllLandmarks().values().iterator().next();
        }
        return switch (dimKeyName) {
            case "demon_seal" -> new BlockPos(32, 5, 32);
            case "naihe_bridge" -> new BlockPos(16, 64, 16);
            case "boar_forest", "jingyang_ridge", "peach_island", "sword_tomb",
                 "ghostfire_forest", "silent_plain", "fengdu_ruins", "underworld" -> {
                int y = Math.max(64, level.getHeight(Heightmap.Types.WORLD_SURFACE, 24, 24));
                yield new BlockPos(24, y, 24);
            }
            default -> null;
        };
    }

    public static class PlacementState extends SavedData {
        private boolean placed = false;
        private final Set<String> placedShards = new LinkedHashSet<>();
        private final Map<String, BlockPos> landmarks = new LinkedHashMap<>();

        public boolean isPlaced() { return placed; }

        public void markPlaced() {
            this.placed = true;
            this.setDirty();
        }

        public boolean isShardPlaced(String shardName) {
            return placedShards.contains(shardName);
        }

        public void markShardPlaced(String shardName) {
            if (shardName != null && placedShards.add(shardName)) {
                this.setDirty();
            }
        }

        public void recordLandmark(String name, BlockPos pos) {
            if (name != null && pos != null) {
                landmarks.put(name, pos.immutable());
                this.setDirty();
            }
        }

        public BlockPos getLandmark(String name) { return landmarks.get(name); }
        public Map<String, BlockPos> getAllLandmarks() { return Collections.unmodifiableMap(landmarks); }

        public static PlacementState load(CompoundTag tag) {
            PlacementState state = new PlacementState();
            state.placed = tag.getBoolean("Placed");
            ListTag shardList = tag.getList("PlacedShards", Tag.TAG_STRING);
            for (int i = 0; i < shardList.size(); i++) {
                state.placedShards.add(shardList.getString(i));
            }
            if (tag.contains("Landmarks", Tag.TAG_COMPOUND)) {
                CompoundTag lm = tag.getCompound("Landmarks");
                for (String k : lm.getAllKeys()) {
                    state.landmarks.put(k, BlockPos.of(lm.getLong(k)));
                }
            }
            return state;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            tag.putBoolean("Placed", placed);
            ListTag shardList = new ListTag();
            for (String s : placedShards) shardList.add(StringTag.valueOf(s));
            tag.put("PlacedShards", shardList);
            CompoundTag lm = new CompoundTag();
            for (Map.Entry<String, BlockPos> e : landmarks.entrySet()) {
                lm.putLong(e.getKey(), e.getValue().asLong());
            }
            tag.put("Landmarks", lm);
            return tag;
        }
    }

    private static boolean needsRuinLoot(ChestBlockEntity chest) {
        CompoundTag tag = chest.saveWithoutMetadata();
        if (tag.contains("LootTable", Tag.TAG_STRING)) {
            return false;
        }
        return !tag.contains("Items", Tag.TAG_LIST)
                || tag.getList("Items", Tag.TAG_COMPOUND).isEmpty();
    }
}
