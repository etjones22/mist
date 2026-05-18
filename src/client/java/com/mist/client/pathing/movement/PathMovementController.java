package com.mist.client.pathing.movement;

import com.mist.client.pathing.PathingManager.MovementStepResult;
import com.mist.client.pathing.finder.Walkability;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.hit.BlockHitResult;

import java.util.List;

public final class PathMovementController {
    private static final double WAYPOINT_REACH_DISTANCE = 0.82D;
    private static final double SPRINT_MIN_DISTANCE = 1.35D;
    private static final int MAX_LOOKAHEAD_BLOCKS = 4;
    private static final float MAX_YAW_CHANGE_PER_TICK = 7.0F;
    private static final float MOVE_MAX_YAW_ERROR = 34.0F;
    private static final float SPRINT_MAX_YAW_ERROR = 18.0F;
    private static final int STUCK_JUMP_TICKS = 28;
    private static final int INTERACTION_COOLDOWN_TICKS = 12;

    private final Walkability walkability = new Walkability();
    private double lastX;
    private double lastZ;
    private int lowProgressTicks;
    private int interactionCooldown;

    public MovementStepResult moveToward(MinecraftClient client, List<BlockPos> waypoints, int currentWaypointIndex) {
        ClientPlayerEntity player = client.player;
        if (player == null) {
            release(client);
            return MovementStepResult.MOVING;
        }

        BlockPos currentWaypoint = waypoints.get(currentWaypointIndex);
        tickInteractionCooldown();
        openUpcomingPassage(client, currentWaypoint);

        double currentDx = currentWaypoint.getX() + 0.5D - player.getX();
        double currentDz = currentWaypoint.getZ() + 0.5D - player.getZ();
        double currentHorizontalDistance = Math.sqrt(currentDx * currentDx + currentDz * currentDz);

        if (currentHorizontalDistance <= WAYPOINT_REACH_DISTANCE && Math.abs(currentWaypoint.getY() - player.getY()) < 1.2D) {
            return MovementStepResult.REACHED_WAYPOINT;
        }

        BlockPos steeringWaypoint = selectLookaheadWaypoint(waypoints, currentWaypointIndex);
        double targetX = steeringWaypoint.getX() + 0.5D;
        double targetY = currentWaypoint.getY();
        double targetZ = steeringWaypoint.getZ() + 0.5D;
        double dx = targetX - player.getX();
        double dz = targetZ - player.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);

        float yawError = rotateSmoothly(player, dx, dz);
        boolean shouldMoveForward = yawError < MOVE_MAX_YAW_ERROR;
        boolean shouldSprint = shouldSprint(player, horizontalDistance, yawError);

        client.options.forwardKey.setPressed(shouldMoveForward);
        client.options.sprintKey.setPressed(shouldMoveForward && shouldSprint);
        client.options.backKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        client.options.sneakKey.setPressed(false);
        client.options.jumpKey.setPressed(shouldJump(player, targetY));
        player.setSprinting(shouldMoveForward && shouldSprint);

        trackProgress(player);
        if (lowProgressTicks > STUCK_JUMP_TICKS && player.isOnGround()) {
            client.options.jumpKey.setPressed(true);
        }

        return MovementStepResult.MOVING;
    }

    public void release(MinecraftClient client) {
        if (client == null || client.options == null) {
            return;
        }

        client.options.forwardKey.setPressed(false);
        client.options.backKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        client.options.jumpKey.setPressed(false);
        client.options.sneakKey.setPressed(false);
        client.options.sprintKey.setPressed(false);

        if (client.player != null) {
            client.player.setSprinting(false);
        }
    }

    public void reset() {
        lastX = 0.0D;
        lastZ = 0.0D;
        lowProgressTicks = 0;
        interactionCooldown = 0;
    }

    public void resetStuckTracker(ClientPlayerEntity player) {
        lastX = player.getX();
        lastZ = player.getZ();
        lowProgressTicks = 0;
    }

    public int lowProgressTicks() {
        return lowProgressTicks;
    }

    private boolean shouldJump(ClientPlayerEntity player, double targetY) {
        if (player.isTouchingWater()) {
            return targetY >= player.getY() - 0.25D;
        }

        if (player.isClimbing()) {
            return targetY > player.getY() + 0.15D;
        }

        return player.isOnGround() && targetY > player.getY() + 0.35D;
    }

    private void tickInteractionCooldown() {
        if (interactionCooldown > 0) {
            interactionCooldown--;
        }
    }

    private void openUpcomingPassage(MinecraftClient client, BlockPos waypoint) {
        if (interactionCooldown > 0 || client.world == null || client.player == null || client.interactionManager == null) {
            return;
        }

        BlockPos openablePos = findOpenable(client.world, waypoint);
        if (openablePos == null || client.player.squaredDistanceTo(openablePos.getX() + 0.5D, openablePos.getY() + 0.5D, openablePos.getZ() + 0.5D) > 9.0D) {
            return;
        }

        Vec3d hitPos = Vec3d.ofCenter(openablePos);
        BlockHitResult hitResult = new BlockHitResult(hitPos, Direction.UP, openablePos, false);
        client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hitResult);
        client.player.swingHand(Hand.MAIN_HAND);
        interactionCooldown = INTERACTION_COOLDOWN_TICKS;
    }

    private BlockPos findOpenable(ClientWorld world, BlockPos waypoint) {
        BlockState footState = world.getBlockState(waypoint);
        if (walkability.isDoorOrGate(footState) && !walkability.isOpenDoorLike(footState)) {
            return waypoint;
        }

        BlockState headState = world.getBlockState(waypoint.up());
        if (walkability.isDoorOrGate(headState) && !walkability.isOpenDoorLike(headState)) {
            return waypoint.up();
        }

        return null;
    }

    private BlockPos selectLookaheadWaypoint(List<BlockPos> waypoints, int currentWaypointIndex) {
        BlockPos selected = waypoints.get(currentWaypointIndex);
        if (currentWaypointIndex >= waypoints.size() - 1) {
            return selected;
        }

        int initialDx = Integer.compare(waypoints.get(currentWaypointIndex + 1).getX() - selected.getX(), 0);
        int initialDy = Integer.compare(waypoints.get(currentWaypointIndex + 1).getY() - selected.getY(), 0);
        int initialDz = Integer.compare(waypoints.get(currentWaypointIndex + 1).getZ() - selected.getZ(), 0);
        int furthestIndex = Math.min(waypoints.size() - 1, currentWaypointIndex + MAX_LOOKAHEAD_BLOCKS);

        for (int index = currentWaypointIndex + 1; index <= furthestIndex; index++) {
            BlockPos previous = waypoints.get(index - 1);
            BlockPos candidate = waypoints.get(index);
            int dx = Integer.compare(candidate.getX() - previous.getX(), 0);
            int dy = Integer.compare(candidate.getY() - previous.getY(), 0);
            int dz = Integer.compare(candidate.getZ() - previous.getZ(), 0);

            if (dx != initialDx || dy != initialDy || dz != initialDz) {
                break;
            }

            selected = candidate;
        }

        return selected;
    }

    private float rotateSmoothly(ClientPlayerEntity player, double dx, double dz) {
        float targetYaw = (float) (MathHelper.atan2(dz, dx) * MathHelper.DEGREES_PER_RADIAN) - 90.0F;
        float yawDelta = MathHelper.wrapDegrees(targetYaw - player.getYaw());
        float clampedDelta = MathHelper.clamp(yawDelta, -MAX_YAW_CHANGE_PER_TICK, MAX_YAW_CHANGE_PER_TICK);

        player.setYaw(player.getYaw() + clampedDelta);
        return Math.abs(yawDelta);
    }

    private boolean shouldSprint(ClientPlayerEntity player, double horizontalDistance, float yawError) {
        if (player.isTouchingWater() || player.isClimbing()) {
            return false;
        }

        return horizontalDistance > SPRINT_MIN_DISTANCE && yawError < SPRINT_MAX_YAW_ERROR;
    }

    private void trackProgress(ClientPlayerEntity player) {
        double movedX = player.getX() - lastX;
        double movedZ = player.getZ() - lastZ;
        double movedSquared = movedX * movedX + movedZ * movedZ;

        if (movedSquared < 0.0009D) {
            lowProgressTicks++;
        } else {
            lowProgressTicks = 0;
        }

        lastX = player.getX();
        lastZ = player.getZ();
    }
}
