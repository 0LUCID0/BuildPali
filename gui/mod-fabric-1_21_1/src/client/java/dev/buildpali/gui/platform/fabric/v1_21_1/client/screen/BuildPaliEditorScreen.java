package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.common.layout.ViewportBounds;
import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.Slot;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiContextManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiInputBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiSceneFramebuffer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.WorkspaceLayoutHistory;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiEntityPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiLayoutBoard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiRightPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiStatusBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiToolOptionsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiToolsetLauncher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientProtectionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.UpdateNotice;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog.ToolItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import imgui.ImGui;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * The editor screen: lays out the top bar, activity rails, docks, viewport bar and status bar, and routes mouse and
 * keys.
 * <p>It is also the {@link EditorUiSurface} that actions and the harness drive (open screens, dock widths, controls,
 * keys).
 * <p>Parts: init, dev reload and workspace presets · top bar, header menus and saved views · activity rails, docks
 * and floating blocks · status bar, popups, modals and toasts · input handling and the EditorUiSurface methods
 * (openScreen, invokeAction, dispatchKey)
 */
public class BuildPaliEditorScreen extends Screen implements EditorUiSurface {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor");
    private static volatile Runnable afterRenderHook;
    private static boolean openSettingsOnInit = false;
    private static int pendingSettingsCategory = 0;

    private final ImGuiLayoutState layoutState = new ImGuiLayoutState();
    private final ImGuiWindowManager windowManager = new ImGuiWindowManager();
    private final ImGuiToolOptionsPanel toolOptionsPanel = new ImGuiToolOptionsPanel();
    private final ImGuiRightPanels rightPanels = new ImGuiRightPanels();
    private final ImGuiStatusBar statusBar = new ImGuiStatusBar();

    /** The right dock's panels. */
    public ImGuiRightPanels rightPanels() { return rightPanels; }

    private final ImGuiOverlayPanels overlayPanels = new ImGuiOverlayPanels();
    private final ImGuiToolsetLauncher toolsetLauncher = new ImGuiToolsetLauncher();

    private EditorWorkspaceLayout workspaceLayout = EditorWorkspaceLayout.defaults();
    private final WorkspaceLayoutHistory workspaceLayoutHistory = new WorkspaceLayoutHistory();
    private final java.util.Set<BlockId> minimizedFloating = new java.util.LinkedHashSet<>();
    private ImGuiLayoutState.LayoutFrame lastLayout;

    private GuiLifecycleManager lifecycleManager;
    private ImGuiLayoutBoard layoutBoard;
    private final ImGuiSceneFramebuffer workspacePreview = new ImGuiSceneFramebuffer();
    private ImGuiLayoutState.LayoutFrame previousRenderedLayout;
    private long previousRenderTime;
    private boolean requestGameMenu;
    private boolean returningFromMenu;
    private net.minecraft.util.math.Vec3d pausedEye;
    private float pausedYaw;
    private float pausedPitch;
    private GuiStateManager guiStateManager;
    private GuiInputDispatcher inputDispatcher;

    private final EditorActivityDockController activityDock = new EditorActivityDockController();
    private final EditorScreenRouter screenRouter = new EditorScreenRouter();

    private String settingsCategory = "build";
    private final SavedViewBarRenderer savedViewBar = new SavedViewBarRenderer();
    private final ImString shortcutLabelInput = new ImString("", 48);
    private final ImString shortcutCmdInput = new ImString("/bp ", 128);

    private final Set<String> visibleControlIds = new HashSet<>();
    private final Map<String, String> controlTexts = new HashMap<>();

    private final EditorMouseGestureHandler mouseGestures = new EditorMouseGestureHandler();
    private boolean initializedWorkspace;
    private boolean imguiAnyPopupOpen = false;
    private float[] lastVpSelBarRect = null;
    private java.util.List<ImGuiLayoutState.Rect> floatingBlockRects = new java.util.ArrayList<>();
    private boolean cleanedUp = false;
    private boolean preserveSessionOnReload = false;
    private final FocusManager focusManager = new FocusManager();

    public BuildPaliEditorScreen() {
        super(Text.translatable("gui.screen.ide"));
    }

    public FocusManager focusManager() {
        return focusManager;
    }

    public static void setAfterRenderHook(Runnable hook) {
        afterRenderHook = hook;
    }

    private static boolean isDevEnvironment() {
        return EditorDevReloader.isDevEnvironment();
    }

    /**
     * Reconstructs the active editor screen in dev environments while preserving camera, GUI scale,
     * active right tabs, and open windows so hotswapped fields/layouts/caches appear immediately.
     */
    public static boolean devReloadActive(MinecraftClient client) {
        if (!isDevEnvironment() || client == null) return false;
        if (client.currentScreen instanceof BuildPaliEditorScreen screen) {
            screen.triggerDevReload();
            return true;
        }
        return false;
    }

    private void triggerDevReload() {
        EditorDevReloader.captureAndReload(this.client, windowManager, layoutState, activityDock, settingsCategory,
            savedViewBar, this::saveWorkspaceLayout, () -> this.preserveSessionOnReload = true);
    }

    public static void openWithSettingsModal(MinecraftClient client) {
        if (client == null || !dev.buildpali.gui.GuiManager.canOpenOnCurrentServer(client)) return;
        pendingSettingsCategory = 0;
        openSettingsOnInit = true;
        client.setScreen(new BuildPaliEditorScreen());
    }

    public static void openSettings(int categoryIndex) {
        openSettings(categoryIndex, null);
    }

    public static void openSettings(int categoryIndex, String sectionFocus) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.currentScreen instanceof BuildPaliEditorScreen scr) {
            scr.selectSettingsCategoryByIndex(categoryIndex);
            scr.openScreen(EditorScreenId.SETTINGS.id);
        } else {
            pendingSettingsCategory = categoryIndex;
            openSettingsOnInit = true;
        }
    }

    @Override
    protected void init() {
        super.init();
        EditorDevReloader.Snapshot devSnap = EditorDevReloader.consumePending();
        cleanedUp = false;
        preserveSessionOnReload = false;
        mouseGestures.resetCapture();
        imguiAnyPopupOpen = false;
        EditorConfigPersistenceManager.ensureLoaded();
        if (this.client != null && this.client.getWindow() != null) {
            ignoreHeldOpenKey = GuiEventHandler.isOpenKeyHeld(this.client.getWindow().getHandle());
            EditorGuiScale.applyEditorScaleNow(this.client);
            this.width = this.client.getWindow().getScaledWidth();
            this.height = this.client.getWindow().getScaledHeight();
            if (this.lifecycleManager == null) {
                this.lifecycleManager = new GuiLifecycleManager(this.client);
                this.lifecycleManager.initialize(this.width, this.height);
                this.guiStateManager = this.lifecycleManager.getStateManager();
                TabStateManager tabState = new TabStateManager();
                PanelLayoutManager panelLayout = new PanelLayoutManager(
                    Math.max(1, this.width), Math.max(1, this.height),
                    this.lifecycleManager.getConfig(), this.guiStateManager
                );
                this.inputDispatcher = new GuiInputDispatcher(this.client, this.guiStateManager, tabState, panelLayout);
                ServerLimits.request();
                ClientPermissionStore.request();
                if (devSnap == null || !EditorCameraManager.isActive()) {
                    EditorCameraFlightHandler.engageEditorCameraMode(this.client);
                }
            }
        }
        EditorState st = EditorState.get();
        if (st != null) {
            screenRouter.setSectionOpenAsPopup(st.sectionOpenAsPopup);
            this.workspaceLayout = EditorWorkspaceLayout.fromJson(st.workspaceLayoutJson);
            this.workspaceLayoutHistory.reset(this.workspaceLayout.toJson());
            if (!initializedWorkspace) {
                if (st.leftDockFolded) layoutState.setLeftCollapsed(true, width);
                if (st.rightDockFolded) layoutState.setRightCollapsed(true, width);
            }
            initializedWorkspace = true;
        }
        if (devSnap != null) {
            if (devSnap.activeRightGroup() != null) activityDock.setActiveRightGroup(devSnap.activeRightGroup());
            if (devSnap.activeRightPanel() != null) activityDock.setActiveRightPanel(devSnap.activeRightPanel());
            if (devSnap.settingsCategory() != null) this.settingsCategory = devSnap.settingsCategory();
            if (devSnap.activeSavedView() != null) savedViewBar.setActiveSavedView(devSnap.activeSavedView());
            setLeftCollapsed(devSnap.leftCollapsed());
            setRightCollapsed(devSnap.rightCollapsed());
        }
        layoutState.setTopContextBarVisible(!workspaceLayout.blocksIn(Slot.TOP_CONTEXT_BAR).isEmpty());
        this.lastLayout = layoutState.compute(this.width, this.height);
        if (devSnap != null) {
            EditorDevReloader.restoreWindows(devSnap, windowManager, this.lastLayout.viewport(), st);
        } else if (!returningFromMenu && st != null && st.reopenWindowsOnOpen) {
            ImGuiLayoutState.Rect vp = this.lastLayout.viewport();
            windowManager.restoreSessionWindows(vp.x(), vp.y(), vp.width(), vp.height());
        }
        if (returningFromMenu && pausedEye != null) {
            EditorCameraManager.setView(pausedEye, pausedYaw, pausedPitch);
            pausedEye = null;
        }
        returningFromMenu = false;
        if (openSettingsOnInit) {
            openSettingsOnInit = false;
            selectSettingsCategoryByIndex(pendingSettingsCategory);
            windowManager.openModal(EditorScreenId.SETTINGS);
        }
    }

    private void saveWorkspaceLayout() {
        String json = workspaceLayout.toJson();
        workspaceLayoutHistory.record(json);
        EditorState st = EditorState.get();
        if (st != null) {
            st.workspaceLayoutJson = json;
        }
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    /** Reverts the most recent workspace layout change (Roadmap 3). */
    public boolean undoWorkspaceLayout() {
        String prev = workspaceLayoutHistory.undo();
        if (prev == null) return false;
        applyWorkspaceLayoutSnapshot(prev);
        return true;
    }

    /** Re-applies a previously undone workspace layout change (Roadmap 3). */
    public boolean redoWorkspaceLayout() {
        String next = workspaceLayoutHistory.redo();
        if (next == null) return false;
        applyWorkspaceLayoutSnapshot(next);
        return true;
    }

    private void applyWorkspaceLayoutSnapshot(String json) {
        this.workspaceLayout = EditorWorkspaceLayout.fromJson(json);
        EditorState st = EditorState.get();
        if (st != null) st.workspaceLayoutJson = json;
        layoutState.setTopContextBarVisible(!workspaceLayout.blocksIn(Slot.TOP_CONTEXT_BAR).isEmpty());
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    private void selectSettingsCategoryByIndex(int idx) {
        this.settingsCategory = switch (idx) {
            case 1 -> "camera";
            case 2 -> "theme";
            case 3 -> "keybinds";
            case 4 -> "ai";
            case 5 -> "perf";
            case 6 -> "layout";
            case 7 -> "about";
            default -> "build";
        };
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        visibleControlIds.clear();
        controlTexts.clear();
        lastVpSelBarRect = null;
        if (floatingBlockRects == null) floatingBlockRects = new java.util.ArrayList<>();
        floatingBlockRects.clear();

        EditorState st = EditorState.get();
        ClientProtectionStore.maybeQuery(st != null ? st.selectionPos1 : null, st != null ? st.selectionPos2 : null);
        if (!overlayPanels.editingWorkspace) EditorCameraFlightHandler.handleFlight(this.client, this, this.inputDispatcher, delta);

        double scale = this.client != null && this.client.getWindow() != null
            ? this.client.getWindow().getScaleFactor() : 2.0;
        layoutState.setTopContextBarVisible(!workspaceLayout.blocksIn(Slot.TOP_CONTEXT_BAR).isEmpty());
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - previousRenderTime) / 1_000_000_000f);
        previousRenderTime = now;
        float alpha = mouseGestures.isDraggingSplitter() ? 1f : st.animationAlpha(20f, dt);
        this.lastLayout = layoutState.compute(width, height, previousRenderedLayout, alpha);
        previousRenderedLayout = lastLayout;
        // Between frames input belongs to the outer workspace while arranging components.
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        ImGuiContextManager.useEditorSurface();
        boolean overUi = mouseGestures.isPointOverUiOverlay(mouseX, mouseY, mouseGestureHost());
        // the cursor ray from the cursor's fractional GUI position: render() hands it cut to whole units, which put the
        // ray up to a unit (several pixels at high scales) up and left of the cursor
        double rayX = mouseX, rayY = mouseY;
        if (this.client != null && this.client.getWindow() != null && this.client.getWindow().getWidth() > 0) {
            rayX = this.client.mouse.getX() * this.width / this.client.getWindow().getWidth();
            rayY = this.client.mouse.getY() * this.height / this.client.getWindow().getHeight();
        }
        ViewportRaycastManager.update(this.client, overUi ? -1.0 : rayX, overUi ? -1.0 : rayY,
            this.width, this.height, getViewportBounds());
        windowManager.clearFrameSnapshots();

        // Render Minecraft-native world diorama / dial into offscreen FBO before ImGui owns GL state.
        boolean layoutEditor = overlayPanels.editingWorkspace;
        if (!layoutEditor && layoutBoard != null) {
            ImGuiContextManager.closeWorkspaceSurface();
            workspacePreview.dispose();
            layoutBoard = null;
        }
        if (layoutEditor) {
            if (layoutBoard == null) layoutBoard = new ImGuiLayoutBoard();
            layoutBoard.beginEmbeddedFrame(lastLayout, windowManager.windowsSnapshot());
            var io = ImGui.getIO();
            io.clearEventsQueue();
            io.clearInputMouse();
            io.clearInputKeys();
            io.addMousePosEvent(-Float.MAX_VALUE, -Float.MAX_VALUE);
        }
        boolean worldVisible = workspaceLayout.placementOf(BlockId.PANEL_WORLD) == null
            ? activityDock.activeRightPanel() == EditorScreenId.WORLD && activityPanelVisible() : blockVisible(BlockId.PANEL_WORLD);
        rightPanels.prepareWorldSceneFbo(context, EditorScreenId.WORLD, !worldVisible, scale, delta);

        String customFont = st != null && st.editorCustomFont != null ? st.editorCustomFont : "";
        ImGuiContextManager.beginFrame(this.width, this.height, scale, customFont);
        ImGuiMinecraftOverlay.beginFrame(scale);

        layoutState.setSavedViewsBarVisible(EditorState.get().savedViewTabs);
        var dockHost = activityDockHost();
        activityDock.followState(EditorState.get(), dockHost);
        drawTopBar(lastLayout.topBar());
        if (lastLayout.savedViewsBar().height() > 0) savedViewBar.drawSavedViewsBar(lastLayout.savedViewsBar(), st);
        if (lastLayout.topContextBar().height() > 0) activityDock.drawTopContextBar(lastLayout.topContextBar(), st, dockHost);
        if (lastLayout.leftRail().width() > 0) activityDock.drawLeftActivityRail(lastLayout.leftRail(), dockHost);
        if (lastLayout.leftDock().width() > 0) activityDock.drawLeftDock(lastLayout.leftDock(), st, dockHost);
        if (lastLayout.rightDock().width() > 0) activityDock.drawRightDock(lastLayout.rightDock(), st, dockHost);
        if (lastLayout.rightRail().width() > 0) activityDock.drawRightActivityRail(lastLayout.rightRail(), dockHost);
        WorkspaceBlockWidgets.drawViewportSelectionBar(lastLayout.viewport(), st, VIEWPORT_ACTIONS, workspaceBlockHost());
        floatingRenderer.draw(st, width, height, overlayPanels.editingWorkspace,
            isLeftCollapsed() && isRightCollapsed(), workspaceLayout, layoutBoard,
            minimizedFloating, floatingBlockRects, new WorkspaceFloatingRenderer.Host() {
                @Override public void renderBlock(BlockId id, float availW, boolean horizontal, EditorState state) {
                    BuildPaliEditorScreen.this.renderBlock(id, availW, horizontal, state);
                }
                @Override public void saveWorkspaceLayout() { BuildPaliEditorScreen.this.saveWorkspaceLayout(); }
            });
        statusBar.draw(lastLayout.statusBar(), st, () -> toolOptionsPanel.drawSymmetry(st), this::openScreen, visibleControlIds, controlTexts);
        drawOverlays(st);
        overlayPanels.drawTutorialOverlay(st, captureLayoutSnapshot(), this.width, this.height, action -> { if (!invokeAction(action)) openScreen(action); });
        EditorToastsRenderer.draw(lastLayout.viewport());

        imguiAnyPopupOpen = ImGui.isPopupOpen("", imgui.flag.ImGuiPopupFlags.AnyPopup);

        ImGuiMinecraftOverlay.renderItems(context);
        ImGuiContextManager.endFrameAndRender(context);
        if (layoutEditor) {
            // Capture after the original editor, its item atlases and floating windows have rendered.
            workspacePreview.captureEditor(client);
            ImGuiContextManager.useWorkspaceSurface();
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            ImGuiContextManager.beginFrame(width, height, scale, customFont);
            WorkspaceDockRenderer.drawWorkspaceEditor(width, height, overlayPanels, workspaceLayout, workspaceLayoutHistory,
                layoutBoard, workspacePreview, this::undoWorkspaceLayout, this::redoWorkspaceLayout, this::saveWorkspaceLayout);
            ImGuiContextManager.endFrameAndRender(context);
        }
        if (requestGameMenu && client != null) {
            requestGameMenu = false;
            returningFromMenu = true;
            if (EditorCameraManager.isActive()) {
                pausedEye = EditorCameraManager.getPos();
                pausedYaw = EditorCameraManager.getYaw(1f);
                pausedPitch = EditorCameraManager.getPitch(1f);
            }
            client.setScreen(new EditorGameMenu(this));
        }
        if (afterRenderHook != null) {
            afterRenderHook.run();
        }
    }

    private boolean shouldShowOnboarding(EditorState st) {
        return st != null
            && Boolean.FALSE.equals(st.onboardingCompleted)
            && windowManager.activeModal() == null
            && (ImGuiOverlayPanels.onboardingInTests || !Boolean.getBoolean("buildpali.testHarness")
                && !Boolean.getBoolean("buildpali.editorTest")
                && afterRenderHook == null);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Transparent background so the live Minecraft world shows through the center viewport.
    }

    void resumeFromGameMenu() {
        lifecycleManager = null;
        returningFromMenu = true;
        client.setScreen(this);
    }

    private void drawTopBar(ImGuiLayoutState.Rect r) {
        EditorTopBarRenderer.draw(r, layoutState, visibleControlIds, new EditorTopBarRenderer.Host() {
            @Override public boolean isLeftCollapsed() { return BuildPaliEditorScreen.this.isLeftCollapsed(); }
            @Override public void setLeftCollapsed(boolean collapsed) { BuildPaliEditorScreen.this.setLeftCollapsed(collapsed); }
            @Override public boolean isRightCollapsed() { return BuildPaliEditorScreen.this.isRightCollapsed(); }
            @Override public void setRightCollapsed(boolean collapsed) { BuildPaliEditorScreen.this.setRightCollapsed(collapsed); }
            @Override public void openScreen(String screenId) { BuildPaliEditorScreen.this.openScreen(screenId); }
            @Override public boolean isScreenOpen(String screenId) { return BuildPaliEditorScreen.this.isScreenOpen(screenId); }
            @Override public String keyHint(String action) { return BuildPaliKeybindingManager.get().hint(action); }
            @Override public void drawVersionNotice(UpdateNotice.Notice notice, float width) {
                versionNoticeBadge.draw(notice, width, visibleControlIds);
            }
            @Override public void drawSavedViewList() { savedViewBar.drawSavedViewList(); }
            @Override public void requestGameMenu() { requestGameMenu = true; }
        });
    }

    private final VersionNoticeBadge versionNoticeBadge = new VersionNoticeBadge();

    private EditorActivityDockController.Host activityDockHost() {
        return new EditorActivityDockController.Host() {
            @Override public boolean isLeftCollapsed() { return BuildPaliEditorScreen.this.isLeftCollapsed(); }
            @Override public void setLeftCollapsed(boolean collapsed) { BuildPaliEditorScreen.this.setLeftCollapsed(collapsed); }
            @Override public boolean isRightCollapsed() { return BuildPaliEditorScreen.this.isRightCollapsed(); }
            @Override public void setRightCollapsed(boolean collapsed) { BuildPaliEditorScreen.this.setRightCollapsed(collapsed); }
            @Override public boolean isTextInputActive() { return BuildPaliEditorScreen.this.isTextInputActive(); }
            @Override public boolean openScreen(String screenId) { return BuildPaliEditorScreen.this.openScreen(screenId); }
            @Override public boolean invokeAction(String actionId) { return BuildPaliEditorScreen.this.invokeAction(actionId); }
            @Override public void openPaletteWithCommand(String cmd) { BuildPaliEditorScreen.this.openPaletteWithCommand(cmd); }
            @Override public void renderBlock(BlockId id, float availW, boolean horizontal, EditorState st) {
                BuildPaliEditorScreen.this.renderBlock(id, availW, horizontal, st);
            }
            @Override public void drawDockBlocks(Slot slot, float availW, boolean leadingSeparator, EditorState st) {
                WorkspaceDockRenderer.drawDockBlocks(workspaceLayout, slot, availW, leadingSeparator,
                    (id, w) -> renderBlock(id, w, false, st), BuildPaliEditorScreen.this::saveWorkspaceLayout);
            }
            @Override public void saveWorkspaceLayout() { BuildPaliEditorScreen.this.saveWorkspaceLayout(); }
            @Override public EditorWorkspaceLayout workspaceLayout() { return workspaceLayout; }
            @Override public ImGuiRightPanels rightPanels() { return rightPanels; }
            @Override public ImGuiOverlayPanels overlayPanels() { return overlayPanels; }
            @Override public ImGuiLayoutBoard layoutBoard() { return layoutBoard; }
            @Override public Set<String> visibleControlIds() { return visibleControlIds; }
            @Override public Map<String, String> controlTexts() { return controlTexts; }
        };
    }

    private boolean activityPanelVisible() { return activityDock.activityPanelVisible(activityDockHost()); }
    private boolean blockVisible(BlockId block) { return activityDock.blockVisible(block, activityDockHost()); }
    public void followPick(EditorScreenId panel) { activityDock.followPick(panel, activityDockHost()); }
    public void pickBlock(BlockPos at) { activityDock.pickBlock(at, activityDockHost()); }

    private static final List<BlockId> VIEWPORT_ACTIONS = List.of(BlockId.FILL, BlockId.REPLACE, BlockId.HOLLOW,
        BlockId.WALLS, BlockId.CUT, BlockId.COPY, BlockId.PASTE, BlockId.CLEAR_SELECTION);

    private boolean onViewportBar(BlockId action) {
        return workspaceLayout.placementOf(action) == null && !blockVisible(action.parent);
    }

    private WorkspaceBlockWidgets.Host workspaceBlockHost() {
        return new WorkspaceBlockWidgets.Host() {
            @Override public boolean onViewportBar(BlockId action) { return BuildPaliEditorScreen.this.onViewportBar(action); }
            @Override public boolean isScreenOpen(String screenId) { return BuildPaliEditorScreen.this.isScreenOpen(screenId); }
            @Override public void openScreen(String screenId) { BuildPaliEditorScreen.this.openScreen(screenId); }
            @Override public void openSection(EditorScreenId sectionId) { screenRouter.openSection(sectionId, screenRouterHost()); }
            @Override public void saveWorkspaceLayout() { BuildPaliEditorScreen.this.saveWorkspaceLayout(); }
            @Override public void executeShortcut(ShortcutItem shortcut, EditorState st) { BuildPaliEditorScreen.this.executeShortcut(shortcut, st); }
            @Override public void setLastViewportSelectionBarRect(float[] rect) { lastVpSelBarRect = rect; }
            @Override public EditorWorkspaceLayout workspaceLayout() { return workspaceLayout; }
            @Override public ImGuiLayoutBoard layoutBoard() { return layoutBoard; }
            @Override public boolean editingWorkspace() { return overlayPanels.editingWorkspace; }
            @Override public ImGuiToolOptionsPanel toolOptionsPanel() { return toolOptionsPanel; }
            @Override public Set<String> visibleControlIds() { return visibleControlIds; }
            @Override public ImString shortcutLabelInput() { return shortcutLabelInput; }
            @Override public ImString shortcutCmdInput() { return shortcutCmdInput; }
        };
    }

    private final WorkspaceFloatingRenderer floatingRenderer = new WorkspaceFloatingRenderer();

    private void renderBlock(BlockId id, float availW, boolean horizontal, EditorState st) {
        boolean measure = layoutBoard != null && overlayPanels.editingWorkspace;
        if (measure) ImGui.beginGroup();
        switch (id) {
            case SELECTION_ACTIONS, GLOBAL_ACTIONS -> {
                float rowEnd = ImGui.getCursorScreenPos().x + availW;
                boolean first = true;
                for (BlockId action : BlockId.values()) {
                    if (action.parent != id || workspaceLayout.placementOf(action) != null) continue;
                    if (!first && (horizontal || ImGui.getItemRectMax().x + 27f <= rowEnd)) ImGui.sameLine(0, 4f);
                    WorkspaceBlockWidgets.drawWorkspaceAction(action, horizontal ? 20f : 24f, st, workspaceBlockHost());
                    first = false;
                }
            }
            case ACTIVITY_PANEL -> activityDock.drawActivityPanel(st, horizontal, activityDockHost());
            case MATERIAL_BAR -> WorkspaceBlockWidgets.drawPinnedMaterialSlot(availW, horizontal, workspaceBlockHost());
            case CATEGORIES -> toolsetLauncher.draw(workspaceLayout, availW, horizontal, st, visibleControlIds,
                this::executeToolCatalogItem, this::saveWorkspaceLayout);
            case SHORTCUTS -> WorkspaceBlockWidgets.drawDynamicShortcutsBlock(availW, horizontal, st, workspaceBlockHost());
            case TOOL_OPTIONS -> toolOptionsPanel.drawActiveToolOptions(st, horizontal, visibleControlIds, this::openScreen, this::invokeAction);
            default -> {
                if (id.panel == null) WorkspaceBlockWidgets.drawWorkspaceAction(id, horizontal ? 20f : 24f, st, workspaceBlockHost());
                else if (!horizontal) activityDock.drawPanelComponent(id.panel, st, activityDockHost());
                else {
                    if (ImGuiWidgets.smallButton(tr(id.langKey))) ImGui.openPopup(id.name());
                    if (ImGuiFit.beginPopup(id.name())) {
                        activityDock.drawPanelComponent(id.panel, st, activityDockHost());
                        ImGuiFit.endPopup();
                    }
                }
            }
        }
        if (measure) {
            ImGui.endGroup();
            layoutBoard.recordBlock(id);
        }
    }

    private void executeToolCatalogItem(ToolItem item, EditorState st) {
        if (item == null) return;
        switch (item.kind()) {
            case TOOL_ACTION -> invokeAction(item.target());
            case SECTION -> {
                EditorScreenId sid = EditorScreenId.find(item.target());
                if (sid != null) screenRouter.openSection(sid, screenRouterHost());
            }
            case PICKER -> openScreen(EditorScreenId.PICKER.id);
            default -> LeftToolCatalog.executeNonUi(item, st);
        }
    }

    private void executeShortcut(ShortcutItem sc, EditorState st) {
        if (sc == null) return;
        switch (sc.kind()) {
            case TOOL -> {
                ToolItem ti = LeftToolCatalog.find(sc.target());
                if (ti != null) {
                    executeToolCatalogItem(ti, st);
                } else {
                    invokeAction(sc.target());
                }
            }
            case COMMAND -> MainScreenCommandRouter.sendPaletteCommand(this.client, sc.target());
            case SCREEN -> openScreen(sc.target());
        }
    }

    private void drawOverlays(EditorState st) {
        EditorOverlayRenderer.drawOverlays(st, windowManager, overlayPanels, visibleControlIds, controlTexts, new EditorOverlayRenderer.Host() {
            @Override public int width() { return BuildPaliEditorScreen.this.width; }
            @Override public int height() { return BuildPaliEditorScreen.this.height; }
            @Override public boolean shouldShowOnboarding(EditorState state) { return BuildPaliEditorScreen.this.shouldShowOnboarding(state); }
            @Override public boolean consumePaletteFocusPending() { return screenRouter.consumePaletteFocusPending(); }
            @Override public ImString paletteSearch() { return screenRouter.paletteSearch(); }
            @Override public int paletteInputEpoch() { return screenRouter.paletteInputEpoch(); }
            @Override public int paletteSelectedIdx() { return screenRouter.paletteSelectedIdx(); }
            @Override public void recordCommandAssist(String error, String hint) { screenRouter.recordCommandAssist(error, hint); }
            @Override public void setControlText(String controlId, String text) { BuildPaliEditorScreen.this.setControlText(controlId, text); }
            @Override public List<PaletteEntry> searchPalette(String query) {
                return PaletteCatalog.search(PaletteCatalog.entries(BuildPaliEditorScreen.this), query, null, 12);
            }
            @Override public void executePaletteEntry(PaletteEntry entry) { screenRouter.executePaletteEntry(entry, screenRouterHost()); }
            @Override public EditorScreenId activeSectionPopupTarget() { return screenRouter.activeSectionPopupTarget(); }
            @Override public java.util.function.Predicate<String> actionInvoker() { return BuildPaliEditorScreen.this::invokeAction; }
            @Override public String settingsCategory() { return settingsCategory; }
            @Override public void setSettingsCategory(String category) { settingsCategory = category; }
            @Override public boolean sectionOpenAsPopup() { return screenRouter.sectionOpenAsPopup(); }
            @Override public void setSectionOpenAsPopup(boolean popup) { screenRouter.setSectionOpenAsPopup(popup); }
            @Override public EditorWorkspaceLayout workspaceLayout() { return workspaceLayout; }
            @Override public void setWorkspaceLayout(EditorWorkspaceLayout layout) { workspaceLayout = layout; }
            @Override public void saveWorkspaceLayout() { BuildPaliEditorScreen.this.saveWorkspaceLayout(); }
        });
    }

    private EditorScreenRouter.Host screenRouterHost() {
        return new EditorScreenRouter.Host() {
            @Override public BuildPaliEditorScreen screen() { return BuildPaliEditorScreen.this; }
            @Override public int width() { return BuildPaliEditorScreen.this.width; }
            @Override public int height() { return BuildPaliEditorScreen.this.height; }
            @Override public void setLeftCollapsed(boolean collapsed) { BuildPaliEditorScreen.this.setLeftCollapsed(collapsed); }
            @Override public void revealActivityPanel() { activityDock.revealActivityPanel(activityDockHost()); }
            @Override public boolean activityPanelVisible() { return BuildPaliEditorScreen.this.activityPanelVisible(); }
            @Override public boolean blockVisible(BlockId block) { return BuildPaliEditorScreen.this.blockVisible(block); }
            @Override public EditorActivityDockController activityDock() { return activityDock; }
            @Override public ImGuiLayoutState layoutState() { return layoutState; }
            @Override public ImGuiLayoutState.LayoutFrame lastLayout() { return lastLayout; }
            @Override public ImGuiWindowManager windowManager() { return windowManager; }
            @Override public ImGuiOverlayPanels overlayPanels() { return overlayPanels; }
            @Override public ImGuiRightPanels rightPanels() { return rightPanels; }
            @Override public EditorWorkspaceLayout workspaceLayout() { return workspaceLayout; }
            @Override public Set<String> visibleControlIds() { return visibleControlIds; }
            @Override public Map<String, String> controlTexts() { return controlTexts; }
            @Override public String settingsCategory() { return settingsCategory; }
            @Override public MinecraftClient client() { return BuildPaliEditorScreen.this.client; }
        };
    }

    // ── GLFW Input Routing ──

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    private EditorMouseGestureHandler.Host mouseGestureHost() {
        return new EditorMouseGestureHandler.Host() {
            @Override public boolean shouldShowOnboarding(EditorState st) { return BuildPaliEditorScreen.this.shouldShowOnboarding(st); }
            @Override public float[] lastVpSelBarRect() { return lastVpSelBarRect; }
            @Override public List<ImGuiLayoutState.Rect> floatingBlockRects() { return floatingBlockRects; }
            @Override public boolean isTextInputActive() { return BuildPaliEditorScreen.this.isTextInputActive(); }
            @Override public boolean imguiAnyPopupOpen() { return imguiAnyPopupOpen; }
            @Override public void close() { BuildPaliEditorScreen.this.close(); }
            @Override public void setLeftDockWidth(int width) { BuildPaliEditorScreen.this.setLeftDockWidth(width); }
            @Override public void setRightDockWidth(int width) { BuildPaliEditorScreen.this.setRightDockWidth(width); }
            @Override public ViewportBounds viewportBounds() { return getViewportBounds(); }
            @Override public ImGuiLayoutState.LayoutFrame lastLayout() { return lastLayout; }
            @Override public ImGuiWindowManager windowManager() { return windowManager; }
            @Override public ImGuiOverlayPanels overlayPanels() { return overlayPanels; }
            @Override public GuiStateManager guiStateManager() { return guiStateManager; }
            @Override public GuiInputDispatcher inputDispatcher() { return inputDispatcher; }
            @Override public MinecraftClient client() { return BuildPaliEditorScreen.this.client; }
            @Override public int width() { return BuildPaliEditorScreen.this.width; }
            @Override public int height() { return BuildPaliEditorScreen.this.height; }
            @Override public boolean hasShiftDown() { return Screen.hasShiftDown(); }
            @Override public boolean hasControlDown() { return Screen.hasControlDown(); }
            @Override public boolean hasAltDown() { return Screen.hasAltDown(); }
        };
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return mouseGestures.mouseClicked(mouseX, mouseY, button, mouseGestureHost());
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        Boolean handled = mouseGestures.mouseDragged(mouseX, mouseY, button, mouseGestureHost());
        return handled != null ? handled : super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        Boolean handled = mouseGestures.mouseReleased(mouseX, mouseY, button, mouseGestureHost());
        return handled != null ? handled : super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double hAmount, double vAmount) {
        Boolean handled = mouseGestures.mouseScrolled(mouseX, mouseY, hAmount, vAmount, mouseGestureHost());
        return handled != null ? handled : super.mouseScrolled(mouseX, mouseY, hAmount, vAmount);
    }

    private boolean ignoreHeldOpenKey;
    private int capturedKeyUntilRelease = GLFW.GLFW_KEY_UNKNOWN;

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (overlayPanels.editingWorkspace) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) overlayPanels.editingWorkspace = false;
            return true;
        }
        if (overlayPanels.isCapturingKeybind()) {
            capturedKeyUntilRelease = keyCode;
            return overlayPanels.handleKeybindCapture(keyCode, modifiers);
        }
        if ((keyCode != GLFW.GLFW_KEY_UNKNOWN && keyCode == capturedKeyUntilRelease)
                || (ignoreHeldOpenKey && GuiEventHandler.matchesOpenKey(keyCode, scanCode))) return true;
        ImGuiInputBridge.onKey(keyCode, true, modifiers);
        if (dispatchKey(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (GuiEventHandler.matchesOpenKey(keyCode, scanCode)) ignoreHeldOpenKey = false;
        if (keyCode == capturedKeyUntilRelease) capturedKeyUntilRelease = GLFW.GLFW_KEY_UNKNOWN;
        ImGuiInputBridge.onKey(keyCode, false, modifiers);
        return super.keyReleased(keyCode, scanCode, modifiers);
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

    @Override
    public void resize(MinecraftClient client, int width, int height) {
        this.width = width;
        this.height = height;
        this.lastLayout = layoutState.compute(width, height);
    }

    @Override
    public void close() {
        cleanupAndRestore();
        if (this.client != null) this.client.setScreen(null);
    }

    @Override
    public void removed() {
        boolean preserve = this.preserveSessionOnReload;
        cleanupAndRestore();
        super.removed();
        if (!preserve) {
            EditorGuiScale.restoreGameScaleNow(this.client);
        }
    }

    private void cleanupAndRestore() {
        if (cleanedUp) return;
        cleanedUp = true;
        mouseGestures.resetCapture();
        EditorState.get().boxDragging = false;   // closed mid-drag: no release comes, and the server's selection counts again
        imguiAnyPopupOpen = false;
        try {
            windowManager.saveSessionWindows();
            ImGuiContextManager.closeWorkspaceSurface();
            workspacePreview.dispose();
            rightPanels.dispose();
            ViewportRaycastManager.clear();
            EntityGizmoController.clear();
            if (lifecycleManager != null) {
                lifecycleManager.setSidebarCollapsedState(layoutState.isLeftCollapsed(), layoutState.isRightCollapsed());
                lifecycleManager.shutdown();
            } else if (this.client != null) {
                new GuiLifecycleManager(this.client).restoreHudState();
            }
            if (!preserveSessionOnReload) {
                if (!returningFromMenu && EditorCameraManager.isActive()) {
                    EditorCameraManager.teleportPlayerToCamera(this.client);
                }
                EditorCameraManager.disable(this.client, true);
            }
        } catch (Exception e) {
            LOGGER.error("BuildPaliEditorScreen cleanup error", e);
        }
    }

    @Override
    public void filesDragged(List<Path> paths) {
        super.filesDragged(paths);
    }

    // ── EditorUiSurface ──

    @Override
    public ViewportBounds getViewportBounds() {
        if (lastLayout == null) {
            lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
        }
        return lastLayout.viewportBounds();
    }

    @Override
    public boolean isTextInputActive() {
        return ImGuiInputBridge.isTextInputActive();
    }

    @Override
    public boolean openScreen(String screenId) {
        return screenRouter.openScreen(screenId, screenRouterHost());
    }

    public ImGuiEntityPanels entityPanels() { return rightPanels.entities; }

    /** Picks {@code entity} and shows its values in the right dock. */
    public void openEntityEditorFor(net.minecraft.entity.Entity entity) {
        boolean picked = EntityGizmoController.isSelected(entity);
        if (!picked) EntityGizmoController.select(entity);
        openScreen(EditorScreenId.ENTITY_MANAGER.id);
    }

    private void openPaletteWithCommand(String cmd) {
        screenRouter.openPaletteWithCommand(cmd, screenRouterHost());
    }

    @Override
    public boolean closeOverlay(String screenId) {
        return screenRouter.closeOverlay(screenId, screenRouterHost());
    }

    @Override
    public boolean isScreenOpen(String screenId) {
        return screenRouter.isScreenOpen(screenId, screenRouterHost());
    }

    @Override
    public String activeToolId() {
        return EditorState.get().activeTool == null ? "" : EditorState.get().activeTool;
    }

    @Override
    public String activeRightActivityId() {
        return activityDock.activeRightGroup().name();
    }

    @Override
    public String activeRightPanelId() {
        EditorScreenId panel = activityDock.activeRightPanel();
        return panel == null ? "" : panel.id;
    }

    @Override
    public int leftDockWidth() {
        return lastLayout != null ? lastLayout.leftDock().width() : layoutState.compute(Math.max(1, this.width), Math.max(1, this.height)).leftDock().width();
    }

    @Override
    public int rightDockWidth() {
        if (lastLayout == null) lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
        return lastLayout.rightDock().width();
    }

    @Override
    public void setLeftDockWidth(int width) {
        layoutState.setRequestedLeftWidth(width);
        this.lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
    }

    @Override
    public void setRightDockWidth(int width) {
        layoutState.setRequestedRightWidth(width);
        this.lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
    }

    @Override
    public boolean isLeftCollapsed() {
        return lastLayout != null ? lastLayout.leftDock().width() == 0 : layoutState.isLeftCollapsed();
    }

    @Override
    public boolean isRightCollapsed() {
        return lastLayout != null ? lastLayout.rightDock().width() == 0 : layoutState.isRightCollapsed();
    }

    @Override
    public void setLeftCollapsed(boolean collapsed) {
        layoutState.setLeftCollapsed(collapsed, Math.max(1, this.width));
        EditorState st = EditorState.get();
        if (st.leftDockFolded != collapsed) {
            st.leftDockFolded = collapsed;
            EditorConfigPersistenceManager.autoSaveSettings();
        }
        this.lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
    }

    @Override
    public void setRightCollapsed(boolean collapsed) {
        layoutState.setRightCollapsed(collapsed, Math.max(1, this.width));
        EditorState st = EditorState.get();
        if (st.rightDockFolded != collapsed) {
            st.rightDockFolded = collapsed;
            EditorConfigPersistenceManager.autoSaveSettings();
        }
        this.lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
    }

    @Override
    public boolean invokeAction(String actionId) {
        return EditorActionDispatcher.invoke(actionId, new EditorActionDispatcher.Host() {
            @Override public void togglePin(EditorState st) { activityDock.togglePin(st); }
            @Override public void closeDockSection() { activityDock.setDockSection(null); }
            @Override public boolean isLeftCollapsed() { return BuildPaliEditorScreen.this.isLeftCollapsed(); }
            @Override public void setLeftCollapsed(boolean collapsed) { BuildPaliEditorScreen.this.setLeftCollapsed(collapsed); }
            @Override public boolean isRightCollapsed() { return BuildPaliEditorScreen.this.isRightCollapsed(); }
            @Override public void setRightCollapsed(boolean collapsed) { BuildPaliEditorScreen.this.setRightCollapsed(collapsed); }
            @Override public void setSectionOpenAsPopup(boolean popup) { screenRouter.setSectionOpenAsPopup(popup); }
            @Override public void setSettingsCategory(String category) { settingsCategory = category; }
            @Override public void saveWorkspaceLayout() { BuildPaliEditorScreen.this.saveWorkspaceLayout(); }
            @Override public EditorWorkspaceLayout workspaceLayout() { return workspaceLayout; }
            @Override public ImGuiOverlayPanels overlayPanels() { return overlayPanels; }
            @Override public ImGuiWindowManager windowManager() { return windowManager; }
            @Override public ImGuiToolsetLauncher toolsetLauncher() { return toolsetLauncher; }
        });
    }

    @Override
    public boolean setControlText(String controlId, String text) {
        return screenRouter.setControlText(controlId, text, screenRouterHost());
    }

    @Override
    public String controlText(String controlId) {
        return screenRouter.controlText(controlId, screenRouterHost());
    }

    @Override
    public boolean isControlVisible(String controlId) {
        return screenRouter.isControlVisible(controlId, screenRouterHost());
    }

    @Override
    public boolean dispatchKey(int keyCode, int modifiers) {
        return dispatchKey(keyCode, 0, modifiers);
    }

    private boolean dispatchKey(int keyCode, int scanCode, int modifiers) {
        return EditorKeyDispatcher.dispatch(keyCode, scanCode, modifiers, new EditorKeyDispatcher.Host() {
            @Override public boolean isTextInputActive() { return BuildPaliEditorScreen.this.isTextInputActive(); }
            @Override public void close() { BuildPaliEditorScreen.this.close(); }
            @Override public boolean isScreenOpen(String screenId) { return BuildPaliEditorScreen.this.isScreenOpen(screenId); }
            @Override public boolean openScreen(String screenId) { return BuildPaliEditorScreen.this.openScreen(screenId); }
            @Override public boolean closeOverlay(String screenId) { return BuildPaliEditorScreen.this.closeOverlay(screenId); }
            @Override public boolean isDevEnvironment() { return BuildPaliEditorScreen.isDevEnvironment(); }
            @Override public void triggerDevReload() { BuildPaliEditorScreen.this.triggerDevReload(); }
            @Override public ImGuiWindowManager windowManager() { return windowManager; }
            @Override public FocusManager focusManager() { return focusManager; }
            @Override public MinecraftClient client() { return BuildPaliEditorScreen.this.client; }
            @Override public ImString paletteSearch() { return screenRouter.paletteSearch(); }
            @Override public List<PaletteEntry> searchPalette(String query) {
                return PaletteCatalog.search(PaletteCatalog.entries(BuildPaliEditorScreen.this), query, null, 12);
            }
            @Override public void executePaletteEntry(PaletteEntry entry) { screenRouter.executePaletteEntry(entry, screenRouterHost()); }
            @Override public void applyPaletteCompletion(String completedText) {
                screenRouter.applyPaletteCompletion(completedText, screenRouterHost());
            }
        });
    }

    @Override
    public List<RegionSnapshot> captureLayoutSnapshot() {
        if (lastLayout == null) {
            layoutState.setTopContextBarVisible(!workspaceLayout.blocksIn(Slot.TOP_CONTEXT_BAR).isEmpty());
            lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
        }
        List<RegionSnapshot> out = new ArrayList<>(lastLayout.toSnapshots());
        out.addAll(windowManager.overlaySnapshots());
        if (overlayPanels.lastTutorialSnapshot() != null) {
            out.add(overlayPanels.lastTutorialSnapshot());
        }
        return out;
    }
}
