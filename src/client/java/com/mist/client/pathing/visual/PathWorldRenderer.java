package com.mist.client.pathing.visual;

import com.mist.client.pathing.PathingManager;
import com.mist.client.pathing.finder.PathPlan;
import com.mist.client.pathing.finder.PathTerrain;
import com.mist.client.pathing.finder.Walkability;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.debug.DebugRenderer;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.List;

public final class PathWorldRenderer {
    private static final int MAX_RENDERED_WAYPOINTS = 180;
    private static final double BOX_MIN = 0.20D;
    private static final double BOX_MAX = 0.80D;
    private static final double BOX_Y_MIN = 0.04D;
    private static final double BOX_Y_MAX = 0.14D;

    private static final Walkability WALKABILITY = new Walkability();

    private PathWorldRenderer() {
    }

    public static void render(Matrix4f positionMatrix, Camera camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        PathingManager manager = PathRenderBridge.pathingManager();
        if (client.world == null || manager == null || !manager.isActive()) {
            return;
        }

        PathPlan plan = manager.activePlan().orElse(null);
        if (plan == null || plan.waypoints().isEmpty()) {
            return;
        }

        List<BlockPos> waypoints = plan.waypoints();
        int startIndex = Math.max(0, manager.currentWaypointIndex());
        int endIndex = Math.min(waypoints.size() - 1, startIndex + MAX_RENDERED_WAYPOINTS);
        if (startIndex > endIndex) {
            return;
        }

        MatrixStack matrices = new MatrixStack();
        matrices.multiplyPositionMatrix(positionMatrix);

        try (BufferAllocator allocator = new BufferAllocator(1536)) {
            VertexConsumerProvider.Immediate provider = VertexConsumerProvider.immediate(allocator);
            renderLines(matrices, provider, camera, waypoints, startIndex, endIndex, client);
            renderBoxes(matrices, provider, waypoints, startIndex, endIndex, client);
            provider.draw();
        }
    }

    private static void renderLines(MatrixStack matrices, VertexConsumerProvider provider, Camera camera, List<BlockPos> waypoints,
                                    int startIndex, int endIndex, MinecraftClient client) {
        VertexConsumer lines = provider.getBuffer(RenderLayer.getLines());
        MatrixStack.Entry entry = matrices.peek();
        Vec3d cameraPos = camera.getPos();

        for (int index = startIndex; index < endIndex; index++) {
            BlockPos from = waypoints.get(index);
            BlockPos to = waypoints.get(index + 1);
            PathRenderColor color = segmentColor(client, from, to);

            lines.vertex(entry, (float) (from.getX() + 0.5D - cameraPos.x), (float) (from.getY() + 0.18D - cameraPos.y), (float) (from.getZ() + 0.5D - cameraPos.z))
                    .color(color.red(), color.green(), color.blue(), 0.95F)
                    .normal(entry, 0.0F, 1.0F, 0.0F);
            lines.vertex(entry, (float) (to.getX() + 0.5D - cameraPos.x), (float) (to.getY() + 0.18D - cameraPos.y), (float) (to.getZ() + 0.5D - cameraPos.z))
                    .color(color.red(), color.green(), color.blue(), 0.95F)
                    .normal(entry, 0.0F, 1.0F, 0.0F);
        }
    }

    private static void renderBoxes(MatrixStack matrices, VertexConsumerProvider provider, List<BlockPos> waypoints,
                                    int startIndex, int endIndex, MinecraftClient client) {
        for (int index = startIndex; index <= endIndex; index++) {
            BlockPos waypoint = waypoints.get(index);
            PathRenderColor color = boxColor(client, waypoints, index, startIndex, endIndex);
            double height = index == startIndex || index == endIndex ? 0.22D : BOX_Y_MAX;

            DebugRenderer.drawBox(
                    matrices,
                    provider,
                    waypoint.getX() + BOX_MIN,
                    waypoint.getY() + BOX_Y_MIN,
                    waypoint.getZ() + BOX_MIN,
                    waypoint.getX() + BOX_MAX,
                    waypoint.getY() + height,
                    waypoint.getZ() + BOX_MAX,
                    color.red(),
                    color.green(),
                    color.blue(),
                    index == startIndex || index == endIndex ? 0.95F : 0.62F
            );
        }
    }

    private static PathRenderColor boxColor(MinecraftClient client, List<BlockPos> waypoints, int index, int startIndex, int endIndex) {
        if (index == startIndex) {
            return PathRenderColor.CURRENT;
        }

        if (index == endIndex) {
            return PathRenderColor.DESTINATION;
        }

        BlockPos previous = waypoints.get(Math.max(startIndex, index - 1));
        return segmentColor(client, previous, waypoints.get(index));
    }

    private static PathRenderColor segmentColor(MinecraftClient client, BlockPos from, BlockPos to) {
        if (client.world == null) {
            return PathRenderColor.WALK;
        }

        PathTerrain terrain = WALKABILITY.terrainAt(client.world, to).orElse(PathTerrain.NORMAL);
        if (terrain == PathTerrain.WATER) {
            return PathRenderColor.WATER;
        }

        if (terrain == PathTerrain.CLIMBABLE) {
            return PathRenderColor.CLIMB;
        }

        if (terrain == PathTerrain.OPENABLE) {
            return PathRenderColor.OPENABLE;
        }

        if (to.getY() > from.getY()) {
            return PathRenderColor.JUMP;
        }

        if (to.getY() < from.getY()) {
            return PathRenderColor.DROP;
        }

        return PathRenderColor.WALK;
    }
}
