package com.mist.client.ui;

import com.mist.client.pathing.PathingManager;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

import java.util.Locale;

public final class PathingHud implements HudElement {
    private static final int PANEL_X = 8;
    private static final int PANEL_Y = 8;
    private static final int PANEL_WIDTH = 154;
    private static final int PANEL_HEIGHT = 84;

    private final PathingManager pathingManager;

    public PathingHud(PathingManager pathingManager) {
        this.pathingManager = pathingManager;
    }

    @Override
    public void render(DrawContext context, RenderTickCounter tickCounter) {
        if (!pathingManager.isActive()) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.textRenderer == null) {
            return;
        }

        context.fill(PANEL_X, PANEL_Y, PANEL_X + PANEL_WIDTH, PANEL_Y + PANEL_HEIGHT, 0xB8121720);
        context.fill(PANEL_X, PANEL_Y, PANEL_X + 3, PANEL_Y + PANEL_HEIGHT, 0xFF2FE6D6);
        context.fill(PANEL_X + 3, PANEL_Y, PANEL_X + PANEL_WIDTH, PANEL_Y + 1, 0x552FE6D6);

        int textX = PANEL_X + 10;
        int y = PANEL_Y + 8;
        context.drawTextWithShadow(client.textRenderer, "Mist Pathfinder", textX, y, 0xFF7FFFF6);
        y += 12;
        context.drawTextWithShadow(client.textRenderer, "State: " + pathingManager.state(), textX, y, 0xFFEAF4FF);
        y += 10;
        context.drawTextWithShadow(client.textRenderer, "ETA: " + formatSeconds(pathingManager.estimatedSecondsLeft()), textX, y, 0xFFEAF4FF);
        y += 10;
        context.drawTextWithShadow(client.textRenderer, "Traversed: " + pathingManager.blocksTraversed(), textX, y, 0xFFEAF4FF);
        y += 10;
        context.drawTextWithShadow(client.textRenderer, "Left: " + pathingManager.blocksLeft() + " / " + pathingManager.totalBlocks(), textX, y, 0xFFEAF4FF);
        y += 10;
        context.drawTextWithShadow(client.textRenderer, "Replans: " + pathingManager.replanCount(), textX, y, 0xFFEAF4FF);
        y += 10;
        context.drawTextWithShadow(client.textRenderer, "Time: " + formatSeconds(pathingManager.ticksActive() / 20.0D), textX, y, 0xFF9BB4C8);
    }

    private String formatSeconds(double seconds) {
        if (seconds >= 60.0D) {
            int minutes = (int) (seconds / 60.0D);
            int remainingSeconds = (int) Math.round(seconds % 60.0D);
            return minutes + "m " + remainingSeconds + "s";
        }

        return String.format(Locale.ROOT, "%.1fs", seconds);
    }
}
