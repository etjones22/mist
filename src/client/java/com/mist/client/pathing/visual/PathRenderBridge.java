package com.mist.client.pathing.visual;

import com.mist.client.pathing.PathingManager;

public final class PathRenderBridge {
    private static PathingManager pathingManager;

    private PathRenderBridge() {
    }

    public static void register(PathingManager manager) {
        pathingManager = manager;
    }

    public static PathingManager pathingManager() {
        return pathingManager;
    }
}
