package com.mist.client.command.impl;

import com.mist.client.command.ClientCommand;
import com.mist.client.command.ClientCommandContext;
import com.mist.client.mining.MiningManager;
import com.mist.client.util.chat.ClientChat;
import net.minecraft.util.Identifier;

import java.util.List;

public final class MineCommand implements ClientCommand {
    private final MiningManager miningManager;

    public MineCommand(MiningManager miningManager) {
        this.miningManager = miningManager;
    }

    @Override
    public String name() {
        return "mine";
    }

    @Override
    public String description() {
        return "Mines nearby blocks matching the requested block id.";
    }

    @Override
    public void execute(ClientCommandContext context) {
        List<String> args = context.arguments();
        if (args.size() == 1 && args.getFirst().equalsIgnoreCase("stop")) {
            miningManager.stop(context.client());
            ClientChat.info("Mining stopped.");
            return;
        }

        if (args.size() == 1 && args.getFirst().equalsIgnoreCase("status")) {
            ClientChat.info(miningManager.lastMessage());
            ClientChat.info("State: " + miningManager.state());
            ClientChat.info("Target: " + miningManager.targetId().map(Identifier::toString).orElse("none"));
            ClientChat.info("Mined: " + miningManager.minedTargets() + " | Access blocks: " + miningManager.minedAccessBlocks());
            return;
        }

        if (args.size() != 1) {
            ClientChat.error("Usage: ?mine <block_id>");
            ClientChat.error("Examples: ?mine diamond_ore, ?mine minecraft:deepslate_diamond_ore");
            ClientChat.error("Extras: ?mine status, ?mine stop");
            return;
        }

        Identifier blockId;
        try {
            blockId = parseBlockId(args.getFirst());
        } catch (IllegalArgumentException exception) {
            ClientChat.error("Invalid block id: " + args.getFirst());
            return;
        }

        if (!miningManager.start(context.client(), blockId)) {
            ClientChat.error(miningManager.lastMessage());
            return;
        }

        ClientChat.info("Mining " + blockId + ". Use ?mine stop to cancel.");
    }

    private Identifier parseBlockId(String value) {
        if (value.contains(":")) {
            return Identifier.of(value);
        }

        return Identifier.of("minecraft", value);
    }
}
