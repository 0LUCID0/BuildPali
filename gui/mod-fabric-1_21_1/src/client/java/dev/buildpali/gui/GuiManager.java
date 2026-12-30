package dev.buildpali.gui;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import net.minecraft.client.MinecraftClient;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VersionPayload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerVersionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.UpdateNotice;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/**
 * Central manager for BuildPali GUI system.
 */
public class GuiManager {
    private static GuiManager instance;
    private final MinecraftClient client;
    private Screen currentScreen;

    private GuiManager(MinecraftClient client) {
        this.client = client;
    }

    public static void initialize(MinecraftClient client) {
        instance = new GuiManager(client);
    }

    public static GuiManager getInstance() {
        if (instance == null) throw new IllegalStateException("GuiManager not initialized");
        return instance;
    }

    /**
     * Checks §9.5 server gate: allows singleplayer, offline/harness contexts, or servers supporting the
     * BuildPali editor packet channel; blocks vanilla multiplayer servers with a clear warning toast.
     */
    public static boolean canOpenOnCurrentServer(MinecraftClient mc) {
        if (mc == null || mc.getNetworkHandler() == null) {
            return true;
        }
        if (ServerVersionStore.speaksAnother()) {
            tellVersionsDiffer(mc);
            return false;
        }
        if (!mc.isIntegratedServerRunning() && !GuiEditorPackets.isServerSupported()) {
            String msg = GuiText.tr("gui.server.not_installed").getString();
            ToastNotificationManager.getInstance().showToast(msg, ToastNotificationManager.ToastType.WARNING);
            if (mc.player != null) {
                mc.player.sendMessage(Text.literal(msg), true);
            }
            return false;
        }
        if (!ClientPermissionStore.canOpenEditor()) {
            String msg = ClientPermissionStore.lockedText("gui.permission.denied_editor", "buildpali.editor");
            ToastNotificationManager.getInstance().showToast(msg, ToastNotificationManager.ToastType.WARNING);
            if (mc.player != null) {
                mc.player.sendMessage(Text.literal(msg), true);
            }
            return false;
        }
        return true;
    }

    /** Names both versions and offers the page of the one that matches the server. */
    private static void tellVersionsDiffer(MinecraftClient mc) {
        String theirs = ServerVersionStore.get().mod();
        mc.setScreen(new ConfirmScreen(open -> {
            mc.setScreen(null);
            if (open) UpdateNotice.openPage(theirs);
        }, GuiText.tr("gui.version.differs"),
            GuiText.tr("gui.version.differs.text", theirs.isEmpty() ? "?" : theirs, VersionPayload.installed()),
            GuiText.tr("gui.version.get_matching"), GuiText.tr("gui.version.close")));
    }

    /** Opens the Dear ImGui main editor screen ({@link BuildPaliEditorScreen}). */
    public void openMainGui() {
        if (!canOpenOnCurrentServer(client)) return;
        currentScreen = new BuildPaliEditorScreen();
        client.setScreen(currentScreen);
    }

    public void closeGui() {
        if (currentScreen != null) {
            client.setScreen(null);
            currentScreen = null;
        }
    }

    public void toggleGui() {
        if (isGuiOpen()) closeGui();
        else openMainGui();
    }

    public Screen getCurrentScreen() { return currentScreen; }

    public boolean isGuiOpen() {
        return currentScreen != null && client.currentScreen == currentScreen;
    }
}

