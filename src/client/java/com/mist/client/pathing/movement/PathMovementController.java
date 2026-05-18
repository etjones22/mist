package com.mist.client.pathing.movement;

import com.mist.client.pathing.PathingManager.MovementStepResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public final class PathMovementController {
    private static final double WAYPOINT_REACH_DISTANCE = 0.45D;
    private static final int STUCK_JUMP_TICKS = 28;

    private double lastX;
    private double lastZ;
    private int lowProgressTicks;

    public MovementStepResult moveToward(MinecraftClient client, List<BlockPos> waypoints, int currentWaypointIndex) {
        ClientPlayerEntity player = client.player;
        if (player == null) {
            release(client);
            return MovementStepResult.MOVING;
        }

        BlockPos waypoint = waypoints.get(currentWaypointIndex);
        double targetX = waypoint.getX() + 0.5D;
        double targetY = waypoint.getY();
        double targetZ = waypoint.getZ() + 0.5D;
        double dx = targetX - player.getX();
        double dz = targetZ - player.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);

        if (horizontalDistance <= WAYPOINT_REACH_DISTANCE && Math.abs(targetY - player.getY()) < 1.2D) {
            return MovementStepResult.REACHED_WAYPOINT;
        }

        float yaw = (float) (MathHelper.atan2(dz, dx) * MathHelper.DEGREES_PER_RADIAN) - 90.0F;
        player.setYaw(yaw);
        player.setSprinting(horizontalDistance > 1.8D);

        client.options.forwardKey.setPressed(true);
        client.options.sprintKey.setPressed(horizontalDistance > 1.8D);
        client.options.backKey.setPressed(false);
        client.options.leftKey.setPressed(false);
        client.options.rightKey.setPressed(false);
        client.options.sneakKey.setPressed(false);
        client.options.jumpKey.setPressed(shouldJump(player, targetY));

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
    }

    public void resetStuckTracker(ClientPlayerEntity player) {
        lastX = player.getX();
        lastZ = player.getZ();
        lowProgressTicks = 0;
    }

    private boolean shouldJump(ClientPlayerEntity player, double targetY) {
        return player.isOnGround() && targetY > player.getY() + 0.35D;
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
