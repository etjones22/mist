package com.mist.client.config;

import com.mist.MistMetadata;

public final class MistConfig {
    private String commandPrefix = MistMetadata.COMMAND_PREFIX;

    public String commandPrefix() {
        return commandPrefix;
    }

    public void setCommandPrefix(String commandPrefix) {
        if (commandPrefix == null || commandPrefix.isBlank()) {
            throw new IllegalArgumentException("Command prefix cannot be blank.");
        }

        this.commandPrefix = commandPrefix;
    }
}
