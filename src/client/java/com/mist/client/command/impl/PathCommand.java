package com.mist.client.command.impl;

import com.mist.client.command.ClientCommand;
import com.mist.client.command.ClientCommandContext;
import com.mist.client.pathing.PathingManager;
import com.mist.client.pathing.api.PathTarget;
import com.mist.client.pathing.finder.PathResult;
import com.mist.client.util.chat.ClientChat;

import java.util.List;

public final class PathCommand implements ClientCommand {
    private final PathingManager pathingManager;

    public PathCommand(PathingManager pathingManager) {
        this.pathingManager = pathingManager;
    }

    @Override
    public String name() {
        return "path";
    }

    @Override
    public String description() {
        return "Paths to world coordinates.";
    }

    @Override
    public void execute(ClientCommandContext context) {
        List<String> args = context.arguments();
        if (args.size() == 1 && args.getFirst().equalsIgnoreCase("stop")) {
            pathingManager.stop(context.client());
            ClientChat.info("Pathing stopped.");
            return;
        }

        if (args.size() == 1 && args.getFirst().equalsIgnoreCase("status")) {
            ClientChat.info(pathingManager.lastMessage());
            ClientChat.info("State: " + pathingManager.state());
            ClientChat.info("Traversed: " + pathingManager.blocksTraversed() + " | Left: " + pathingManager.blocksLeft());
            ClientChat.info("Replans: " + pathingManager.replanCount());
            return;
        }

        if (args.size() != 3) {
            ClientChat.error("Usage: ?path <x> <y> <z>");
            ClientChat.error("Extras: ?path stop, ?path status, ?cancel, ?resume");
            return;
        }

        PathTarget target;
        try {
            target = new PathTarget(parseCoordinate(args.get(0)), parseCoordinate(args.get(1)), parseCoordinate(args.get(2)));
        } catch (NumberFormatException exception) {
            ClientChat.error("Path coordinates must be whole numbers.");
            return;
        }

        ClientChat.info("Planning path to " + target.asShortString() + "...");
        PathResult result = pathingManager.startPathing(context.client(), target);
        if (!result.success()) {
            ClientChat.error(result.message());
            return;
        }

        ClientChat.info("Path ready: " + result.plan().waypoints().size() + " blocks, "
                + result.visitedNodes() + " nodes checked.");
    }

    private int parseCoordinate(String value) {
        return Integer.parseInt(value);
    }
}
