package dev.buildpali.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;

/**
 * Central manager for BuildPali GUI system.
 *
 * <p>메인 화면을 {@link BuildPaliOwoMainScreen} (BaseOwoScreen 기반)으로 교체.
 * 기존 {@code BuildPaliCommandScreen} 은 하위 호환성 유지를 위해 보존.
 * 레거시 {@code BuildPaliGuiScreen} 은 Phase A-3 에서 제거됨
 * ({@link BuildPaliOwoMainScreen} 이 내부적으로 {@code DockablePanel} 인프라를 그대로 재사용).</p>
 */
public class GuiManager {
    private static GuiManager instance;
    private MinecraftClient client;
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
     * 메인 GUI 열기.
     * owo-lib 기반 {@link BuildPaliOwoMainScreen} 사용.
     */
    public void openMainGui() {
        // BuildPaliOwoMainScreen 으로 교체
        // (BaseOwoScreen extends Screen — cast 안전)
        currentScreen = (Screen)(Object) new BuildPaliOwoMainScreen();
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

