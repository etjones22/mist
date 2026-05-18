package com.mist.client.pathing.api;

import net.minecraft.util.math.BlockPos;

public record PathTarget(int x, int y, int z) {
    public static PathTarget from(BlockPos pos) {
        return new PathTarget(pos.getX(), pos.getY(), pos.getZ());
    }

    public BlockPos toBlockPos() {
        return new BlockPos(x, y, z);
    }

    public String asShortString() {
        return x + " " + y + " " + z;
    }
}
