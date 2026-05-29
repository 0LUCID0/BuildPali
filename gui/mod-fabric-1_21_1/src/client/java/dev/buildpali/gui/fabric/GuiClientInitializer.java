package dev.buildpali.gui.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.GuiManager;

/**
 * Fabric client entry point for BuildPali GUI.
 */
@Environment(EnvType.CLIENT)
public class GuiClientInitializer implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        // Initialize GUI manager
        GuiManager.initialize(MinecraftClient.getInstance());

        // Initialize event handlers (key bindings, client tick)
        GuiEventHandler.initialize();
    }
}

