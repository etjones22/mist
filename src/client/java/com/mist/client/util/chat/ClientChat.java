package com.mist.client.util.chat;

import com.mist.MistMetadata;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Locale;

public final class ClientChat {
    private ClientChat() {
    }

    public static void info(String message) {
        send(Formatting.AQUA, message);
    }

    public static void error(String message) {
        send(Formatting.RED, message);
    }

    private static void send(Formatting accent, String message) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }

        MutableText prefix = Text.literal("[")
                .formatted(Formatting.DARK_GRAY)
                .append(Text.literal(MistMetadata.MOD_NAME.toUpperCase(Locale.ROOT)).formatted(accent))
                .append(Text.literal("] ").formatted(Formatting.DARK_GRAY));

        client.player.sendMessage(prefix.append(Text.literal(message).formatted(Formatting.WHITE)), false);
    }
}
