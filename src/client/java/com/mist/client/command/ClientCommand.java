package com.mist.client.command;

public interface ClientCommand {
    String name();

    String description();

    void execute(ClientCommandContext context);
}
