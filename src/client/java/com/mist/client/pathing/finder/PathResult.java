package com.mist.client.pathing.finder;

public record PathResult(boolean success, String message, PathPlan plan, int visitedNodes) {
    public static PathResult success(PathPlan plan, int visitedNodes) {
        return new PathResult(true, "Path found.", plan, visitedNodes);
    }

    public static PathResult failed(String message) {
        return new PathResult(false, message, null, 0);
    }
}
