package com.weirdchronicles.worldgen;

import com.mojang.serialization.Codec;
import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.registry.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

/**
 * Native 1.20.1 worldgen Feature that places lossless .nbt trees, planted/floating swords,
 * iron chains, tombs, altars, and ruins directly during chunk generation.
 */
public class NbtStructureFeature extends Feature<NbtStructureConfig> {
    private static final ResourceLocation RUIN_CHEST_LOOT =
            new ResourceLocation(WeirdChroniclesMod.MOD_ID, "chests/ruin_chest");

    public NbtStructureFeature(Codec<NbtStructureConfig> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NbtStructureConfig> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        RandomSource random = ctx.random();
        NbtStructureConfig cfg = ctx.config();

        // Keep fixed landmark footprints clear in Demon Seal Tower & Naihe Bridge
        var dim = level.getLevel().dimension();
        if (ModDimensions.DEMON_SEAL.equals(dim)
                && origin.getX() >= -16 && origin.getX() <= 80
                && origin.getZ() >= -16 && origin.getZ() <= 80) {
            return false;
        }
        if (ModDimensions.NAIHE_BRIDGE.equals(dim)
                && origin.getX() >= -16 && origin.getX() <= 48
                && origin.getZ() >= -16 && origin.getZ() <= 48) {
            return false;
        }

        int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
        int placeY;
        if (cfg.fixedY() > NbtStructureConfig.USE_SURFACE_HEIGHT + 100) {
            placeY = cfg.fixedY();
        } else {
            if (!cfg.allowWater()) {
                BlockState ground = level.getBlockState(new BlockPos(origin.getX(), surfaceY - 1, origin.getZ()));
                if (ground.isAir() || !ground.getFluidState().isEmpty()) {
                    return false;
                }
            }
            placeY = surfaceY + cfg.yOffset();
        }

        if (placeY < level.getMinBuildHeight() + 2 || placeY >= level.getMaxBuildHeight() - 8) {
            return false;
        }

        Optional<StructureTemplate> opt = level.getLevel().getStructureManager().get(cfg.structure());
        if (opt.isEmpty()) {
            return false;
        }
        StructureTemplate template = opt.get();
        BlockPos placePos = new BlockPos(origin.getX(), placeY, origin.getZ());
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setMirror(Mirror.NONE)
                .setRotation(Rotation.NONE)
                .setIgnoreEntities(false);

        boolean placed = template.placeInWorld(level, placePos, placePos, settings, random, 2);
        if (placed) {
            Vec3i size = template.getSize();
            // Add solid ground foundation under overhanging surface buildings so they never float on slopes
            boolean isSurfaceBuilding = cfg.fixedY() <= NbtStructureConfig.USE_SURFACE_HEIGHT + 100
                    && !cfg.allowWater()
                    && size.getX() >= 5 && size.getZ() >= 5;
            if (isSurfaceBuilding) {
                BlockState foundation = Blocks.DIRT.defaultBlockState();
                BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
                for (int dx = 0; dx < size.getX(); dx++) {
                    for (int dz = 0; dz < size.getZ(); dz++) {
                        cursor.set(placePos.getX() + dx, placePos.getY(), placePos.getZ() + dz);
                        if (!level.ensureCanWrite(cursor)) continue;
                        BlockState floorState = level.getBlockState(cursor);
                        if (floorState.isAir() || !floorState.isSolidRender(level, cursor)) continue;
                        for (int depth = 1; depth <= 10; depth++) {
                            cursor.set(placePos.getX() + dx, placePos.getY() - depth, placePos.getZ() + dz);
                            if (!level.ensureCanWrite(cursor)) break;
                            BlockState below = level.getBlockState(cursor);
                            if (below.isSolidRender(level, cursor)) break;
                            level.setBlock(cursor, depth == 1 ? Blocks.COBBLESTONE.defaultBlockState() : foundation, 2);
                        }
                    }
                }
            }
            for (BlockPos pos : BlockPos.betweenClosed(
                    placePos,
                    placePos.offset(Math.max(0, size.getX() - 1), Math.max(0, size.getY() - 1), Math.max(0, size.getZ() - 1)))) {
                if (level.ensureCanWrite(pos)
                        && level.getBlockEntity(pos) instanceof ChestBlockEntity chest
                        && needsRuinLoot(chest)) {
                    chest.setLootTable(RUIN_CHEST_LOOT, random.nextLong());
                }
            }
        }
        return placed;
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
