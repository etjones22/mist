package com.mist.client.mining;

import net.minecraft.util.math.BlockPos;

public record MiningTarget(BlockPos blockPos, BlockPos accessPos, boolean accessBlock) {
}
