package com.weirdchronicles.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Utility for building exact per-block VoxelShapes from normalized [0..1] AABBs
 * and rotating them cleanly across horizontal facing directions.
 */
public final class WeirdShapeUtils {
    private WeirdShapeUtils() {}

    public static VoxelShape normalizedBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double x1 = clamp(minX * 16.0, 0.0, 16.0);
        double y1 = clamp(minY * 16.0, 0.0, 16.0);
        double z1 = clamp(minZ * 16.0, 0.0, 16.0);
        double x2 = clamp(maxX * 16.0, 0.0, 16.0);
        double y2 = clamp(maxY * 16.0, 0.0, 16.0);
        double z2 = clamp(maxZ * 16.0, 0.0, 16.0);
        if (x2 <= x1) x2 = Math.min(16.0, x1 + 1.0);
        if (y2 <= y1) y2 = Math.min(16.0, y1 + 1.0);
        if (z2 <= z1) z2 = Math.min(16.0, z1 + 1.0);
        return Block.box(x1, y1, z1, x2, y2, z2);
    }

    public static VoxelShape rotateHorizontal(Direction target, VoxelShape northShape) {
        if (target == Direction.NORTH || northShape == Shapes.block() || northShape.isEmpty()) {
            return northShape;
        }
        int times = switch (target) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
        VoxelShape[] buffer = new VoxelShape[]{northShape, Shapes.empty()};
        for (int i = 0; i < times; i++) {
            buffer[0].forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) ->
                buffer[1] = Shapes.or(buffer[1], Shapes.box(1.0 - maxZ, minY, minX, 1.0 - minZ, maxY, maxX))
            );
            buffer[0] = buffer[1];
            buffer[1] = Shapes.empty();
        }
        return buffer[0];
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
