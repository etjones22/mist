package com.mist.client.command;

import com.mist.MistMetadata;
import com.mist.client.util.chat.ClientChat;
import net.minecraft.client.MinecraftClient;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class ClientCommandDispatcher {
    private final ClientCommandRegistry registry;

    public ClientCommandDispatcher(ClientCommandRegistry registry) {
        this.registry = registry;
    }

    public boolean allowChatMessage(String message) {
        if (!message.startsWith(MistMetadata.COMMAND_PREFIX)) {
            return true;
        }

        dispatch(message);
        return false;
    }

    private void dispatch(String rawInput) {
        String commandLine = rawInput.substring(MistMetadata.COMMAND_PREFIX.length()).trim();
        if (commandLine.isEmpty()) {
            ClientChat.error("Type ?test to verify Mist is loaded.");
            return;
        }

        List<String> parts = Arrays.stream(commandLine.split("\\s+"))
                .filter(part -> !part.isBlank())
                .toList();
        String commandName = parts.getFirst().toLowerCase(Locale.ROOT);
        List<String> arguments = parts.size() > 1 ? parts.subList(1, parts.size()) : List.of();

        registry.find(commandName).ifPresentOrElse(
                command -> command.execute(new ClientCommandContext(
                        MinecraftClient.getInstance(),
                        rawInput,
                        commandName,
                        arguments
                )),
                () -> ClientChat.error("Unknown Mist command: " + MistMetadata.COMMAND_PREFIX + commandName)
        );
    }
}
