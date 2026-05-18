package com.mist.client.pathing.finder;

import net.minecraft.util.math.BlockPos;

import java.util.List;

public record PathPlan(List<BlockPos> waypoints, int plannedNodes) {
    public PathPlan {
        waypoints = List.copyOf(waypoints);
    }
}
