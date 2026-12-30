package com.weirdchronicles.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/**
 * Lightweight native-JSON custom block with optional horizontal facing and exact per-block VoxelShape.
 */
public class WeirdCustomShapeBlock extends HorizontalDirectionalBlock {
    private final boolean directional;
    private final Map<Direction, VoxelShape> clipShapes = new EnumMap<>(Direction.class);
    private final Map<Direction, VoxelShape> collisionShapes = new EnumMap<>(Direction.class);

    public WeirdCustomShapeBlock(Properties properties, boolean directional, VoxelShape clipNorth, VoxelShape collisionNorth) {
        super(properties);
        this.directional = directional;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
        VoxelShape baseClip = clipNorth != null ? clipNorth : Shapes.block();
        VoxelShape baseCol = collisionNorth != null ? collisionNorth : baseClip;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            clipShapes.put(dir, directional ? WeirdShapeUtils.rotateHorizontal(dir, baseClip) : baseClip);
            collisionShapes.put(dir, directional ? WeirdShapeUtils.rotateHorizontal(dir, baseCol) : baseCol);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!directional) {
            return this.defaultBlockState();
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return clipShapes.getOrDefault(state.getValue(FACING), Shapes.block());
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return collisionShapes.getOrDefault(state.getValue(FACING), Shapes.empty());
    }
}
