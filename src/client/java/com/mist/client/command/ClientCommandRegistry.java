package com.mist.client.command;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ClientCommandRegistry {
    private final Map<String, ClientCommand> commands = new LinkedHashMap<>();

    public void register(ClientCommand command) {
        commands.put(command.name().toLowerCase(Locale.ROOT), command);
    }

    public Optional<ClientCommand> find(String commandName) {
        return Optional.ofNullable(commands.get(commandName.toLowerCase(Locale.ROOT)));
    }

    public int size() {
        return commands.size();
    }
}
