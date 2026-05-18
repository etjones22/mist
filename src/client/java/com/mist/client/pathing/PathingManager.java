package com.mist.client.pathing;

import com.mist.client.pathing.api.PathTarget;
import com.mist.client.pathing.finder.AStarPathfinder;
import com.mist.client.pathing.finder.PathPlan;
import com.mist.client.pathing.finder.PathResult;
import com.mist.client.pathing.movement.PathMovementController;
import com.mist.client.pathing.visual.PathParticleRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Optional;

public final class PathingManager {
    private final AStarPathfinder pathfinder = new AStarPathfinder();
    private final PathMovementController movementController = new PathMovementController();
    private final PathParticleRenderer particleRenderer = new PathParticleRenderer();

    private PathingState state = PathingState.IDLE;
    private PathPlan activePlan;
    private PathTarget target;
    private int currentWaypointIndex;
    private int blocksTraversed;
    private int ticksActive;
    private String lastMessage = "Idle";

    public PathingState state() {
        return state;
    }

    public PathResult startPathing(MinecraftClient client, PathTarget target) {
        if (client.world == null || client.player == null) {
            return PathResult.failed("You need to be in a world before using ?path.");
        }

        BlockPos start = client.player.getBlockPos();
        PathResult result = pathfinder.findPath(client.world, start, target.toBlockPos());
        if (!result.success()) {
            stop(client);
            lastMessage = result.message();
            return result;
        }

        this.activePlan = result.plan();
        this.target = target;
        this.currentWaypointIndex = Math.min(1, activePlan.waypoints().size());
        this.blocksTraversed = 0;
        this.ticksActive = 0;
        this.state = PathingState.FOLLOWING;
        this.lastMessage = "Following path to " + target.asShortString();
        movementController.reset();

        return result;
    }

    public void tick(MinecraftClient client) {
        if (!isActive()) {
            return;
        }

        if (client.world == null || client.player == null || activePlan == null) {
            stop(client);
            return;
        }

        ticksActive++;
        ClientPlayerEntity player = client.player;
        List<BlockPos> waypoints = activePlan.waypoints();
        if (currentWaypointIndex >= waypoints.size()) {
            complete(client);
            return;
        }

        MovementStepResult stepResult = movementController.moveToward(client, waypoints.get(currentWaypointIndex));
        if (stepResult == MovementStepResult.REACHED_WAYPOINT) {
            currentWaypointIndex++;
            blocksTraversed++;
            movementController.resetStuckTracker(player);
            if (currentWaypointIndex >= waypoints.size()) {
                complete(client);
                return;
            }
        }

        particleRenderer.render(client.world, waypoints, currentWaypointIndex, ticksActive);
    }

    public void stop(MinecraftClient client) {
        movementController.release(client);
        state = PathingState.IDLE;
        activePlan = null;
        target = null;
        currentWaypointIndex = 0;
        blocksTraversed = 0;
        ticksActive = 0;
        lastMessage = "Stopped";
    }

    public boolean isActive() {
        return state == PathingState.FOLLOWING || state == PathingState.PLANNING;
    }

    public Optional<PathPlan> activePlan() {
        return Optional.ofNullable(activePlan);
    }

    public Optional<PathTarget> target() {
        return Optional.ofNullable(target);
    }

    public int currentWaypointIndex() {
        return currentWaypointIndex;
    }

    public int blocksTraversed() {
        return blocksTraversed;
    }

    public int blocksLeft() {
        if (activePlan == null) {
            return 0;
        }

        return Math.max(0, activePlan.waypoints().size() - currentWaypointIndex);
    }

    public int totalBlocks() {
        return activePlan == null ? 0 : activePlan.waypoints().size();
    }

    public int ticksActive() {
        return ticksActive;
    }

    public String lastMessage() {
        return lastMessage;
    }

    public double estimatedSecondsLeft() {
        return blocksLeft() / 4.3D;
    }

    private void complete(MinecraftClient client) {
        movementController.release(client);
        state = PathingState.IDLE;
        lastMessage = "Arrived at " + (target == null ? "target" : target.asShortString());
        activePlan = null;
        target = null;
        currentWaypointIndex = 0;
        ticksActive = 0;
    }

    public enum MovementStepResult {
        MOVING,
        REACHED_WAYPOINT
    }
}
