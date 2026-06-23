package dev.buildpali.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliCommandScreen;

/**
 * Central manager for BuildPali GUI system.
 * Handles opening/closing screens, managing state, and coordinating between panels.
 */
public class GuiManager {
    private static GuiManager instance;
    private MinecraftClient client;
    private Screen currentScreen;

    private GuiManager(MinecraftClient client) {
        this.client = client;
    }

    /**
     * Initialize the GUI manager singleton
     */
    public static void initialize(MinecraftClient client) {
        instance = new GuiManager(client);
    }

    /**
     * Get the singleton instance
     */
    public static GuiManager getInstance() {
        if (instance == null) {
            throw new IllegalStateException("GuiManager not initialized");
        }
        return instance;
    }

    /**
     * Open the main BuildPali GUI screen
     */
    public void openMainGui() {
        currentScreen = new BuildPaliCommandScreen();
        client.setScreen(currentScreen);
    }

    /**
     * Close the current GUI screen
     */
    public void closeGui() {
        if (currentScreen != null) {
            client.setScreen(null);
            currentScreen = null;
        }
    }

    /**
     * Toggle GUI visibility
     */
    public void toggleGui() {
        if (isGuiOpen()) {
            closeGui();
        } else {
            openMainGui();
        }
    }

    /**
     * Get the current screen instance
     */
    public Screen getCurrentScreen() {
        return currentScreen;
    }

    /**
     * Check if GUI is open
     */
    public boolean isGuiOpen() {
        return currentScreen != null && client.currentScreen == currentScreen;
    }
}

