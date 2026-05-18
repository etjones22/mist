package com.mist.client.util.mod;

import com.mist.MistMetadata;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

public final class FabricModInfo {
    private FabricModInfo() {
    }

    public static String version() {
        return mistContainer()
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse(MistMetadata.VERSION);
    }

    public static String loaderVersion() {
        return FabricLoader.getInstance()
                .getModContainer("fabricloader")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
    }

    private static java.util.Optional<ModContainer> mistContainer() {
        return FabricLoader.getInstance().getModContainer(MistMetadata.MOD_ID);
    }
}
