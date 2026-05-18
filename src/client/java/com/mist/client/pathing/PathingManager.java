package com.mist.client.pathing;

import com.mist.client.pathing.api.PathTarget;
import com.mist.client.pathing.finder.AStarPathfinder;
import com.mist.client.pathing.finder.PathPlan;
import com.mist.client.pathing.finder.PathResult;
import com.mist.client.pathing.finder.Walkability;
import com.mist.client.pathing.movement.PathMovementController;
import com.mist.client.util.chat.ClientChat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Optional;

public final class PathingManager {
    private static final int WAYPOINT_SYNC_LOOKAHEAD = 10;
    private static final double WAYPOINT_SYNC_DISTANCE_SQUARED = 1.55D * 1.55D;
    private static final double OFF_ROUTE_DISTANCE_SQUARED = 5.5D * 5.5D;
    private static final int BLOCKED_CHECK_LOOKAHEAD = 3;
    private static final int STUCK_REPLAN_TICKS = 90;
    private static final int SAME_BLOCK_FAILSAFE_TICKS = 100;
    private static final int REPLAN_COOLDOWN_TICKS = 35;
    private static final int MAX_REPLANS = 12;

    private final AStarPathfinder pathfinder = new AStarPathfinder();
    private final Walkability walkability = new Walkability();
    private final PathMovementController movementController = new PathMovementController();

    private PathingState state = PathingState.IDLE;
    private PathPlan activePlan;
    private PathTarget target;
    private int currentWaypointIndex;
    private int blocksTraversed;
    private int ticksActive;
    private int replanCount;
    private int lastReplanTick = -REPLAN_COOLDOWN_TICKS;
    private BlockPos lastPlayerBlock;
    private int sameBlockTicks;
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
        this.replanCount = 0;
        this.lastReplanTick = -REPLAN_COOLDOWN_TICKS;
        resetSameBlockFailsafe(client.player);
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
        if (updateSameBlockFailsafe(client, player)) {
            return;
        }

        List<BlockPos> waypoints = activePlan.waypoints();
        if (currentWaypointIndex >= waypoints.size()) {
            complete(client);
            return;
        }

        syncWaypointToPlayer(player, waypoints);
        if (currentWaypointIndex >= waypoints.size()) {
            complete(client);
            return;
        }

        ReplanReason replanReason = findReplanReason(client, player, waypoints);
        if (replanReason != ReplanReason.NONE && tryReplan(client, replanReason)) {
            return;
        }

        MovementStepResult stepResult = movementController.moveToward(client, waypoints, currentWaypointIndex);
        if (stepResult == MovementStepResult.REACHED_WAYPOINT) {
            currentWaypointIndex++;
            blocksTraversed++;
            movementController.resetStuckTracker(player);
            resetSameBlockFailsafe(player);
            if (currentWaypointIndex >= waypoints.size()) {
                complete(client);
                return;
            }
        }
    }

    public void stop(MinecraftClient client) {
        movementController.release(client);
        state = PathingState.IDLE;
        activePlan = null;
        target = null;
        currentWaypointIndex = 0;
        blocksTraversed = 0;
        ticksActive = 0;
        replanCount = 0;
        lastReplanTick = -REPLAN_COOLDOWN_TICKS;
        resetSameBlockFailsafe(null);
        lastMessage = "Stopped";
    }

    public void cancel(MinecraftClient client) {
        movementController.release(client);
        activePlan = null;
        currentWaypointIndex = 0;
        blocksTraversed = 0;
        ticksActive = 0;
        lastReplanTick = -REPLAN_COOLDOWN_TICKS;
        resetSameBlockFailsafe(null);

        if (target == null) {
            state = PathingState.IDLE;
            lastMessage = "No active path to cancel.";
            return;
        }

        state = PathingState.PAUSED;
        lastMessage = "Path cancelled. Use ?resume to continue to " + target.asShortString() + ".";
    }

    public PathResult resume(MinecraftClient client) {
        if (target == null) {
            return PathResult.failed("No cancelled path target to resume.");
        }

        PathTarget resumeTarget = target;
        PathResult result = startPathing(client, resumeTarget);
        if (result.success()) {
            lastMessage = "Resumed path to " + resumeTarget.asShortString() + ".";
        }

        return result;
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

    public int replanCount() {
        return replanCount;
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
        resetSameBlockFailsafe(null);
    }

    private void syncWaypointToPlayer(ClientPlayerEntity player, List<BlockPos> waypoints) {
        int furthestIndex = Math.min(waypoints.size() - 1, currentWaypointIndex + WAYPOINT_SYNC_LOOKAHEAD);
        int bestIndex = currentWaypointIndex;
        double bestDistance = Double.MAX_VALUE;

        for (int index = currentWaypointIndex; index <= furthestIndex; index++) {
            double distance = distanceSquaredToWaypoint(player, waypoints.get(index));
            if (distance < bestDistance) {
                bestDistance = distance;
                bestIndex = index;
            }
        }

        if (bestIndex > currentWaypointIndex && bestDistance <= WAYPOINT_SYNC_DISTANCE_SQUARED) {
            blocksTraversed += bestIndex - currentWaypointIndex;
            currentWaypointIndex = bestIndex + 1;
            movementController.resetStuckTracker(player);
            resetSameBlockFailsafe(player);
        }
    }

    private boolean updateSameBlockFailsafe(MinecraftClient client, ClientPlayerEntity player) {
        BlockPos currentBlock = player.getBlockPos();
        if (!currentBlock.equals(lastPlayerBlock)) {
            lastPlayerBlock = currentBlock;
            sameBlockTicks = 0;
            return false;
        }

        sameBlockTicks++;
        if (sameBlockTicks < SAME_BLOCK_FAILSAFE_TICKS) {
            return false;
        }

        ClientChat.info("Failsafe activated trying to repath...");
        sameBlockTicks = 0;
        tryReplan(client, ReplanReason.FAILSAFE, true);
        return true;
    }

    private void resetSameBlockFailsafe(ClientPlayerEntity player) {
        lastPlayerBlock = player == null ? null : player.getBlockPos();
        sameBlockTicks = 0;
    }

    private ReplanReason findReplanReason(MinecraftClient client, ClientPlayerEntity player, List<BlockPos> waypoints) {
        if (isOffRoute(player, waypoints)) {
            return ReplanReason.OFF_ROUTE;
        }

        if (hasBlockedUpcomingWaypoint(client, waypoints)) {
            return ReplanReason.BLOCKED;
        }

        if (movementController.lowProgressTicks() >= STUCK_REPLAN_TICKS) {
            return ReplanReason.STUCK;
        }

        return ReplanReason.NONE;
    }

    private boolean isOffRoute(ClientPlayerEntity player, List<BlockPos> waypoints) {
        double nearestDistance = Double.MAX_VALUE;
        for (int index = currentWaypointIndex; index < waypoints.size(); index++) {
            nearestDistance = Math.min(nearestDistance, distanceSquaredToWaypoint(player, waypoints.get(index)));
            if (nearestDistance <= OFF_ROUTE_DISTANCE_SQUARED) {
                return false;
            }
        }

        return true;
    }

    private boolean hasBlockedUpcomingWaypoint(MinecraftClient client, List<BlockPos> waypoints) {
        if (client.world == null) {
            return false;
        }

        int furthestIndex = Math.min(waypoints.size() - 1, currentWaypointIndex + BLOCKED_CHECK_LOOKAHEAD);
        for (int index = currentWaypointIndex; index <= furthestIndex; index++) {
            if (!walkability.isWalkable(client.world, waypoints.get(index))) {
                return true;
            }
        }

        return false;
    }

    private boolean tryReplan(MinecraftClient client, ReplanReason reason) {
        return tryReplan(client, reason, false);
    }

    private boolean tryReplan(MinecraftClient client, ReplanReason reason, boolean force) {
        if (target == null || client.player == null || client.world == null) {
            stop(client);
            return false;
        }

        if (!force && ticksActive - lastReplanTick < REPLAN_COOLDOWN_TICKS) {
            return false;
        }

        if (replanCount >= MAX_REPLANS) {
            fail(client, "Path failed: too many replans.");
            return false;
        }

        state = PathingState.PLANNING;
        movementController.release(client);

        PathResult result = pathfinder.findPath(client.world, client.player.getBlockPos(), target.toBlockPos());
        lastReplanTick = ticksActive;
        replanCount++;

        if (!result.success()) {
            fail(client, "Replan failed: " + result.message());
            return false;
        }

        activePlan = result.plan();
        currentWaypointIndex = Math.min(1, activePlan.waypoints().size());
        state = PathingState.FOLLOWING;
        lastMessage = "Replanned path (" + reason.label + ").";
        movementController.resetStuckTracker(client.player);
        return true;
    }

    private void fail(MinecraftClient client, String message) {
        movementController.release(client);
        state = PathingState.FAILED;
        activePlan = null;
        currentWaypointIndex = 0;
        resetSameBlockFailsafe(null);
        lastMessage = message;
    }

    private double distanceSquaredToWaypoint(ClientPlayerEntity player, BlockPos waypoint) {
        double dx = waypoint.getX() + 0.5D - player.getX();
        double dy = waypoint.getY() - player.getY();
        double dz = waypoint.getZ() + 0.5D - player.getZ();
        return dx * dx + (dy * dy * 0.35D) + dz * dz;
    }

    private enum ReplanReason {
        NONE("none"),
        OFF_ROUTE("off route"),
        BLOCKED("blocked"),
        STUCK("stuck"),
        FAILSAFE("failsafe");

        private final String label;

        ReplanReason(String label) {
            this.label = label;
        }
    }

    public enum MovementStepResult {
        MOVING,
        REACHED_WAYPOINT
    }
}
