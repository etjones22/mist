package com.mist.client.mining;

public enum MiningState {
    IDLE,
    SCANNING,
    PATHING_TO_TARGET,
    MINING_TARGET,
    PATHING_TO_ACCESS_BLOCK,
    MINING_ACCESS_BLOCK
}
