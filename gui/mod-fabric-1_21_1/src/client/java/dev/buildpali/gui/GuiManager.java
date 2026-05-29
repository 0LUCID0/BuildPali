package dev.buildpali.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * Central manager for BuildPali GUI system.
 * Handles opening/closing screens, managing state, and coordinating between panels.
 */
public class GuiManager {
    private static GuiManager instance;
    private MinecraftClient client;
    private MainGuiScreen currentScreen;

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
        if (currentScreen == null) {
            currentScreen = new MainGuiScreen(Text.literal("BuildPali"));
        }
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
        if (client.currentScreen instanceof MainGuiScreen) {
            closeGui();
        } else {
            openMainGui();
        }
    }

    /**
     * Get the current screen instance
     */
    public MainGuiScreen getCurrentScreen() {
        return currentScreen;
    }

    /**
     * Check if GUI is open
     */
    public boolean isGuiOpen() {
        return currentScreen != null && client.currentScreen == currentScreen;
    }
}

