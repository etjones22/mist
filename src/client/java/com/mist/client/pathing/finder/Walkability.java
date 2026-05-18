package com.mist.client.pathing.finder;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;

public final class Walkability {
    public boolean isWalkable(ClientWorld world, BlockPos footPos) {
        if (!world.isInBuildLimit(footPos)) {
            return false;
        }

        BlockPos headPos = footPos.up();
        BlockPos floorPos = footPos.down();

        if (!world.isInBuildLimit(headPos) || !world.isInBuildLimit(floorPos)) {
            return false;
        }

        return hasPlayerClearance(world, footPos)
                && hasPlayerClearance(world, headPos)
                && hasFloor(world, floorPos);
    }

    private boolean hasPlayerClearance(ClientWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        VoxelShape collision = state.getCollisionShape(world, pos);
        return collision.isEmpty() && state.getFluidState().isEmpty();
    }

    private boolean hasFloor(ClientWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return !state.getCollisionShape(world, pos).isEmpty();
    }
}
