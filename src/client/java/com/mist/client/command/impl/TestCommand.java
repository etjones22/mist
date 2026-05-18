package com.mist.client.command.impl;

import com.mist.MistMetadata;
import com.mist.client.command.ClientCommand;
import com.mist.client.command.ClientCommandContext;
import com.mist.client.util.chat.ClientChat;
import com.mist.client.util.mod.FabricModInfo;

public final class TestCommand implements ClientCommand {
    @Override
    public String name() {
        return "test";
    }

    @Override
    public String description() {
        return "Prints Mist mod details.";
    }

    @Override
    public void execute(ClientCommandContext context) {
        String minecraftVersion = context.client().getGameVersion();

        ClientChat.info("Mist is loaded.");
        ClientChat.info("Name: " + MistMetadata.MOD_NAME);
        ClientChat.info("Version: " + FabricModInfo.version());
        ClientChat.info("Minecraft: " + minecraftVersion);
        ClientChat.info("Fabric Loader: " + FabricModInfo.loaderVersion());
        ClientChat.info("Command Prefix: " + MistMetadata.COMMAND_PREFIX);
        ClientChat.info("Purpose: " + MistMetadata.DESCRIPTION);
    }
}
