package com.mist.client.pathing.finder;

public enum PathTerrain {
    NORMAL(1.0D),
    STEP(1.15D),
    OPENABLE(1.25D),
    CLIMBABLE(1.8D),
    WATER(6.0D);

    private final double cost;

    PathTerrain(double cost) {
        this.cost = cost;
    }

    public double cost() {
        return cost;
    }
}
