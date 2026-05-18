package com.mist.client.command.impl;

import com.mist.MistMetadata;
import com.mist.client.command.ClientCommand;
import com.mist.client.command.ClientCommandContext;
import com.mist.client.pathing.PathingManager;
import com.mist.client.pathing.api.PathTarget;
import com.mist.client.pathing.finder.PathResult;
import com.mist.client.pathing.finder.Walkability;
import com.mist.client.util.chat.ClientChat;
import com.mist.client.util.mod.FabricModInfo;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

public final class TestCommand implements ClientCommand {
    private static final int RANDOM_PATH_RADIUS = 192;
    private static final int RANDOM_PATH_ATTEMPTS = 48;
    private static final int RANDOM_VERTICAL_SCAN_UP = 48;
    private static final int RANDOM_VERTICAL_SCAN_DOWN = 80;

    private final PathingManager pathingManager;
    private final Walkability walkability = new Walkability();

    public TestCommand(PathingManager pathingManager) {
        this.pathingManager = pathingManager;
    }

    @Override
    public String name() {
        return "test";
    }

    @Override
    public String description() {
        return "Prints Mist mod details and runs test actions.";
    }

    @Override
    public void execute(ClientCommandContext context) {
        if (context.arguments().size() == 1 && context.arguments().getFirst().equalsIgnoreCase("random")) {
            pathToRandomTarget(context.client());
            return;
        }

        if (!context.arguments().isEmpty()) {
            ClientChat.error("Usage: ?test or ?test random");
            return;
        }

        String minecraftVersion = context.client().getGameVersion();

        ClientChat.info("Mist is loaded.");
        ClientChat.info("Name: " + MistMetadata.MOD_NAME);
        ClientChat.info("Version: " + FabricModInfo.version());
        ClientChat.info("Minecraft: " + minecraftVersion);
        ClientChat.info("Fabric Loader: " + FabricModInfo.loaderVersion());
        ClientChat.info("Command Prefix: " + MistMetadata.COMMAND_PREFIX);
        ClientChat.info("Purpose: " + MistMetadata.DESCRIPTION);
    }

    private void pathToRandomTarget(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            ClientChat.error("You need to be in a world before using ?test random.");
            return;
        }

        Optional<BlockPos> targetPos = findRandomWalkableTarget(client.world, client.player.getBlockPos());
        if (targetPos.isEmpty()) {
            ClientChat.error("Could not find a random walkable target within " + RANDOM_PATH_RADIUS + " blocks.");
            return;
        }

        PathTarget target = PathTarget.from(targetPos.get());
        ClientChat.info("Random test target: " + target.asShortString() + ". Planning path...");

        PathResult result = pathingManager.startPathing(client, target);
        if (!result.success()) {
            ClientChat.error(result.message());
            return;
        }

        ClientChat.info("Random path ready: " + result.plan().waypoints().size() + " blocks, "
                + result.visitedNodes() + " nodes checked.");
    }

    private Optional<BlockPos> findRandomWalkableTarget(ClientWorld world, BlockPos origin) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < RANDOM_PATH_ATTEMPTS; attempt++) {
            int dx = random.nextInt(-RANDOM_PATH_RADIUS, RANDOM_PATH_RADIUS + 1);
            int remainingRadius = RANDOM_PATH_RADIUS - Math.abs(dx);
            int dz = random.nextInt(-remainingRadius, remainingRadius + 1);

            if (dx == 0 && dz == 0) {
                continue;
            }

            Optional<BlockPos> target = findWalkableColumnTarget(world, origin.add(dx, 0, dz));
            if (target.isPresent() && origin.getManhattanDistance(target.get()) <= RANDOM_PATH_RADIUS) {
                return target;
            }
        }

        return Optional.empty();
    }

    private Optional<BlockPos> findWalkableColumnTarget(ClientWorld world, BlockPos column) {
        int topY = Math.min(world.getTopYInclusive(), column.getY() + RANDOM_VERTICAL_SCAN_UP);
        int bottomY = Math.max(world.getBottomY(), column.getY() - RANDOM_VERTICAL_SCAN_DOWN);

        for (int y = topY; y >= bottomY; y--) {
            BlockPos candidate = new BlockPos(column.getX(), y, column.getZ());
            if (walkability.isWalkable(world, candidate)) {
                return Optional.of(candidate);
            }
        }

        return Optional.empty();
    }
}
