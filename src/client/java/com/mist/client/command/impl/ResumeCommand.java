package com.mist.client.command.impl;

import com.mist.client.command.ClientCommand;
import com.mist.client.command.ClientCommandContext;
import com.mist.client.pathing.PathingManager;
import com.mist.client.pathing.finder.PathResult;
import com.mist.client.util.chat.ClientChat;

public final class ResumeCommand implements ClientCommand {
    private final PathingManager pathingManager;

    public ResumeCommand(PathingManager pathingManager) {
        this.pathingManager = pathingManager;
    }

    @Override
    public String name() {
        return "resume";
    }

    @Override
    public String description() {
        return "Resumes pathing to the last cancelled target.";
    }

    @Override
    public void execute(ClientCommandContext context) {
        PathResult result = pathingManager.resume(context.client());
        if (!result.success()) {
            ClientChat.error(result.message());
            return;
        }

        ClientChat.info("Resumed path: " + result.plan().waypoints().size() + " blocks, "
                + result.visitedNodes() + " nodes checked.");
    }
}
