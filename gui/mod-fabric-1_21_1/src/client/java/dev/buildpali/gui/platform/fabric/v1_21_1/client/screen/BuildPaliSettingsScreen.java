package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiContextManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiInputBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import imgui.ImGui;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiWindowFlags;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Shows the editor's settings on their own, without a world, so Mod Menu can open them from the title screen.
 */
public final class BuildPaliSettingsScreen extends Screen {
    private final Screen parent;
    private final ImGuiOverlayPanels panels = new ImGuiOverlayPanels();
    private EditorWorkspaceLayout workspaceLayout = EditorWorkspaceLayout.defaults();
    private String category = "build";
    private boolean sectionOpenAsPopup;
    private int capturedKeyUntilRelease = GLFW.GLFW_KEY_UNKNOWN;

    public BuildPaliSettingsScreen(Screen parent) {
        super(Text.literal("BuildPali"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        EditorConfigPersistenceManager.ensureLoaded();
        EditorState st = EditorState.get();
        if (st != null) {
            sectionOpenAsPopup = st.sectionOpenAsPopup;
            workspaceLayout = EditorWorkspaceLayout.fromJson(st.workspaceLayoutJson);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        EditorState st = EditorState.get();
        double scale = client != null && client.getWindow() != null ? client.getWindow().getScaleFactor() : 2.0;
        String font = st != null && st.editorCustomFont != null ? st.editorCustomFont : "";
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        ImGuiContextManager.useEditorSurface();
        ImGuiContextManager.beginFrame(width, height, scale, font);
        ImGuiMinecraftOverlay.beginFrame(scale);
        float w = Math.min(width * 0.9f, 720f), h = Math.min(height * 0.9f, 520f);
        ImGui.setNextWindowPos((width - w) / 2f, (height - h) / 2f, ImGuiCond.Always);
        ImGui.setNextWindowSize(w, h, ImGuiCond.Always);
        if (ImGui.begin(title.getString() + "##standalone_settings",
                ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoCollapse)) {
            category = panels.settings.draw(st, category, new ImGuiSettingsPanel.Host(sectionOpenAsPopup,
                    v -> sectionOpenAsPopup = v, workspaceLayout, l -> workspaceLayout = l,
                    this::saveLayout, this::applyCompact, this::close));
        }
        ImGuiFit.end();
        ImGuiMinecraftOverlay.renderItems(context);
        ImGuiContextManager.endFrameAndRender(context);
    }

    private void saveLayout() {
        EditorState st = EditorState.get();
        if (st != null) {
            st.sectionOpenAsPopup = sectionOpenAsPopup;
            st.workspaceLayoutJson = workspaceLayout.toJson();
        }
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    private void applyCompact() {
        BuildPaliEditorScreen.applyCompactLayout(workspaceLayout);
        saveLayout();
    }

    @Override
    public void close() {
        saveLayout();
        if (client != null) client.setScreen(parent);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        ImGuiInputBridge.onMouseMove(x, y);
        ImGuiInputBridge.onMouseButton(button, true);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        ImGuiInputBridge.onMouseMove(x, y);
        ImGuiInputBridge.onMouseButton(button, false);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double hAmount, double vAmount) {
        ImGuiInputBridge.onMouseScroll(hAmount, vAmount);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (panels.isCapturingKeybind()) {
            capturedKeyUntilRelease = keyCode;
            return panels.handleKeybindCapture(keyCode, modifiers);
        }
        if (keyCode == capturedKeyUntilRelease) return true;
        ImGuiInputBridge.onKey(keyCode, true, modifiers);
        // Esc leaves unless a text field has it
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && !ImGuiInputBridge.isTextInputActive()) {
            close();
            return true;
        }
        return true;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (keyCode == capturedKeyUntilRelease) capturedKeyUntilRelease = GLFW.GLFW_KEY_UNKNOWN;
        ImGuiInputBridge.onKey(keyCode, false, modifiers);
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        ImGuiInputBridge.onChar(chr);
        return true;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
