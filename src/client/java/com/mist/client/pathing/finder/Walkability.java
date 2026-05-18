package com.mist.client.pathing.finder;

import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;

import java.util.Optional;

public final class Walkability {
    public boolean isWalkable(ClientWorld world, BlockPos footPos) {
        return terrainAt(world, footPos).isPresent();
    }

    public Optional<PathTerrain> terrainAt(ClientWorld world, BlockPos footPos) {
        if (!world.isInBuildLimit(footPos)) {
            return Optional.empty();
        }

        BlockPos headPos = footPos.up();
        BlockPos floorPos = footPos.down();

        if (!world.isInBuildLimit(headPos) || !world.isInBuildLimit(floorPos)) {
            return Optional.empty();
        }

        BlockState footState = world.getBlockState(footPos);
        BlockState headState = world.getBlockState(headPos);
        BlockState floorState = world.getBlockState(floorPos);

        if (isLava(footState) || isLava(headState)) {
            return Optional.empty();
        }

        if (isDoorOrGate(footState) && hasFloor(world, floorPos)) {
            return Optional.of(PathTerrain.OPENABLE);
        }

        if (isClimbable(footState) || isClimbable(headState)) {
            return Optional.of(PathTerrain.CLIMBABLE);
        }

        if (isWater(footState) || isWater(headState)) {
            return Optional.of(PathTerrain.WATER);
        }

        if (isPassable(world, footPos, footState) && isPassable(world, headPos, headState) && hasFloor(world, floorPos)) {
            return Optional.of(floorTerrain(floorState));
        }

        if (isLowStandableSurface(world, footPos, footState) && isPassable(world, headPos, headState)) {
            return Optional.of(surfaceTerrain(footState));
        }

        return Optional.empty();
    }

    public boolean isClimbable(ClientWorld world, BlockPos pos) {
        return isClimbable(world.getBlockState(pos));
    }

    public boolean isWater(ClientWorld world, BlockPos pos) {
        return isWater(world.getBlockState(pos));
    }

    public boolean isDoorOrGate(BlockState state) {
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof FenceGateBlock;
    }

    private boolean isPassable(ClientWorld world, BlockPos pos, BlockState state) {
        if (isOpenDoorLike(state) || isClimbable(state) || isWater(state)) {
            return true;
        }

        VoxelShape collision = state.getCollisionShape(world, pos);
        return collision.isEmpty() && state.getFluidState().isEmpty();
    }

    private boolean hasFloor(ClientWorld world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return !state.getCollisionShape(world, pos).isEmpty();
    }

    private PathTerrain floorTerrain(BlockState state) {
        if (isStepBlock(state)) {
            return PathTerrain.STEP;
        }

        if (isOpenDoorLike(state)) {
            return PathTerrain.OPENABLE;
        }

        return PathTerrain.NORMAL;
    }

    private PathTerrain surfaceTerrain(BlockState state) {
        if (isStepBlock(state)) {
            return PathTerrain.STEP;
        }

        if (state.isIn(BlockTags.TRAPDOORS)) {
            return PathTerrain.OPENABLE;
        }

        return PathTerrain.NORMAL;
    }

    private boolean isLowStandableSurface(ClientWorld world, BlockPos pos, BlockState state) {
        if (!isStepBlock(state) && !(state.getBlock() instanceof TrapdoorBlock)) {
            return false;
        }

        if (isOpenTrapdoor(state)) {
            return false;
        }

        VoxelShape collision = state.getCollisionShape(world, pos);
        if (collision.isEmpty()) {
            return false;
        }

        return collision.getMin(Direction.Axis.Y) >= 0.0D && collision.getMax(Direction.Axis.Y) <= 1.0D;
    }

    private boolean isStepBlock(BlockState state) {
        return state.getBlock() instanceof StairsBlock || state.getBlock() instanceof SlabBlock;
    }

    public boolean isOpenDoorLike(BlockState state) {
        if (state.getBlock() instanceof DoorBlock) {
            return Boolean.TRUE.equals(state.get(DoorBlock.OPEN));
        }

        if (state.getBlock() instanceof FenceGateBlock) {
            return Boolean.TRUE.equals(state.get(FenceGateBlock.OPEN));
        }

        return isOpenTrapdoor(state);
    }

    private boolean isOpenTrapdoor(BlockState state) {
        return state.getBlock() instanceof TrapdoorBlock && Boolean.TRUE.equals(state.get(TrapdoorBlock.OPEN));
    }

    private boolean isClimbable(BlockState state) {
        return state.isIn(BlockTags.CLIMBABLE);
    }

    private boolean isWater(BlockState state) {
        return state.getFluidState().isIn(FluidTags.WATER);
    }

    private boolean isLava(BlockState state) {
        return state.getFluidState().isIn(FluidTags.LAVA);
    }
}
