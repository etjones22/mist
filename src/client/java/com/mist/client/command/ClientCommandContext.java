package com.mist.client.command;

import net.minecraft.client.MinecraftClient;

import java.util.List;

public record ClientCommandContext(
        MinecraftClient client,
        String rawInput,
        String commandName,
        List<String> arguments
) {
}
