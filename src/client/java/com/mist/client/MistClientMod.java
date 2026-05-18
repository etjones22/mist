package com.mist.client;

import com.mist.MistMetadata;
import com.mist.client.command.ClientCommandDispatcher;
import com.mist.client.command.ClientCommandRegistry;
import com.mist.client.command.impl.CancelCommand;
import com.mist.client.command.impl.MineCommand;
import com.mist.client.command.impl.PathCommand;
import com.mist.client.command.impl.ResumeCommand;
import com.mist.client.command.impl.TestCommand;
import com.mist.client.mining.MiningManager;
import com.mist.client.pathing.PathingManager;
import com.mist.client.pathing.visual.PathRenderBridge;
import com.mist.client.ui.PathingHud;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.minecraft.util.Identifier;

public final class MistClientMod implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger(MistMetadata.MOD_NAME);

    private final PathingManager pathingManager = new PathingManager();
    private final MiningManager miningManager = new MiningManager(pathingManager);
    private final ClientCommandRegistry commandRegistry = new ClientCommandRegistry();
    private final ClientCommandDispatcher commandDispatcher = new ClientCommandDispatcher(commandRegistry);

    @Override
    public void onInitializeClient() {
        PathRenderBridge.register(pathingManager);
        registerCommands();
        ClientSendMessageEvents.ALLOW_CHAT.register(commandDispatcher::allowChatMessage);
        ClientTickEvents.START_CLIENT_TICK.register(pathingManager::tick);
        ClientTickEvents.START_CLIENT_TICK.register(miningManager::tick);
        HudElementRegistry.addFirst(Identifier.of(MistMetadata.MOD_ID, "pathing_hud"), new PathingHud(pathingManager));

        LOGGER.info("{} {} initialized for Minecraft {}",
                MistMetadata.MOD_NAME,
                MistMetadata.VERSION,
                MistMetadata.MINECRAFT_VERSION);
    }

    private void registerCommands() {
        commandRegistry.register(new TestCommand(pathingManager));
        commandRegistry.register(new PathCommand(pathingManager));
        commandRegistry.register(new CancelCommand(pathingManager));
        commandRegistry.register(new ResumeCommand(pathingManager));
        commandRegistry.register(new MineCommand(miningManager));
    }
}
