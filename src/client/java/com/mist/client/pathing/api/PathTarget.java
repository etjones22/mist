package com.mist.client.pathing.api;

import net.minecraft.util.math.BlockPos;

public record PathTarget(int x, int y, int z) {
    public BlockPos toBlockPos() {
        return new BlockPos(x, y, z);
    }

    public String asShortString() {
        return x + " " + y + " " + z;
    }
}
