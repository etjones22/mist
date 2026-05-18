package com.mist.client.pathing.visual;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;

import java.util.List;

public final class PathParticleRenderer {
    private static final int REFRESH_INTERVAL_TICKS = 5;
    private static final int MAX_MARKERS_PER_REFRESH = 80;

    public void render(ClientWorld world, List<BlockPos> path, int currentIndex, int ticksActive) {
        if (ticksActive % REFRESH_INTERVAL_TICKS != 0 || path.isEmpty()) {
            return;
        }

        int markers = 0;
        for (int index = Math.max(0, currentIndex); index < path.size() && markers < MAX_MARKERS_PER_REFRESH; index++) {
            BlockPos waypoint = path.get(index);
            double x = waypoint.getX() + 0.5D;
            double y = waypoint.getY() + 0.16D;
            double z = waypoint.getZ() + 0.5D;

            if (index == currentIndex) {
                world.addParticleClient(ParticleTypes.ELECTRIC_SPARK, x, y + 0.25D, z, 0.0D, 0.04D, 0.0D);
            } else if (index == path.size() - 1) {
                world.addParticleClient(ParticleTypes.HAPPY_VILLAGER, x, y + 0.35D, z, 0.0D, 0.02D, 0.0D);
            } else {
                world.addParticleClient(ParticleTypes.END_ROD, x, y, z, 0.0D, 0.01D, 0.0D);
            }

            markers++;
        }
    }
}
