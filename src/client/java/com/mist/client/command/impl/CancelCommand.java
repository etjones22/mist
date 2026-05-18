package com.mist.client.command.impl;

import com.mist.client.command.ClientCommand;
import com.mist.client.command.ClientCommandContext;
import com.mist.client.pathing.PathingManager;
import com.mist.client.util.chat.ClientChat;

public final class CancelCommand implements ClientCommand {
    private final PathingManager pathingManager;

    public CancelCommand(PathingManager pathingManager) {
        this.pathingManager = pathingManager;
    }

    @Override
    public String name() {
        return "cancel";
    }

    @Override
    public String description() {
        return "Cancels movement while keeping the current path target resumable.";
    }

    @Override
    public void execute(ClientCommandContext context) {
        pathingManager.cancel(context.client());
        ClientChat.info(pathingManager.lastMessage());
    }
}
