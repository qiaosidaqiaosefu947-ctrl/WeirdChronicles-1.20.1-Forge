package com.weirdchronicles.block;

import com.weirdchronicles.WeirdChroniclesMod;
import com.weirdchronicles.effect.WeirdParticleEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Optional;

/**
 * Natural-growing sapling block with randomTicks(), BonemealableBlock support,
 * and grow_sapling particles for peach_sapling and locust_sapling.
 */
public class WeirdSaplingBlock extends Block implements BonemealableBlock {
    private final String[] treeStructures;

    public WeirdSaplingBlock(Properties properties, String... treeStructures) {
        super(properties.randomTicks());
        this.treeStructures = treeStructures;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getMaxLocalRawBrightness(pos.above()) >= 9 && random.nextInt(7) == 0) {
            growTree(level, pos, random);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean isClient) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return random.nextFloat() < 0.20f;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        growTree(level, pos, random);
    }

    public void growTree(ServerLevel level, BlockPos pos, RandomSource random) {
        if (treeStructures.length == 0) return;
        String chosen = treeStructures[random.nextInt(treeStructures.length)];
        Optional<StructureTemplate> tpl = level.getStructureManager().get(new ResourceLocation(WeirdChroniclesMod.MOD_ID, chosen));
        if (tpl.isPresent()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            StructurePlaceSettings settings = new StructurePlaceSettings().setMirror(Mirror.NONE).setRotation(Rotation.NONE).setIgnoreEntities(true);
            tpl.get().placeInWorld(level, pos.offset(-8, 0, -8), pos.offset(-8, 0, -8), settings, random, 2);
            WeirdParticleEffects.spawn(level, "weird_chronicles:grow_sapling",
                    pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 18, 0.8);
        }
    }
}
