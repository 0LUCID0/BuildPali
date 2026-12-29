package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.core.platform.fabric.v1_21_1.network.VersionPayload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.UpdateNotice;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiEntityPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiLayoutBoard;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiSceneFramebuffer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ControlDensity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings.Action;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.ViewportBindings;
import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.integration.SystemCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.BlockPlacement;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutKind;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.Slot;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiContextManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiInputBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiMinecraftOverlay;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiWindowManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiOverlayPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiRightPanels;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiToolOptionsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiToolsetLauncher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.SliderRest;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.CommandAssist;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteEntry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientProtectionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState.CloseKeyMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog.ToolItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolsetGridModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiWindowFlags;
import imgui.type.ImBoolean;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconButtonSized;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTileWithEdge;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.panelHeaderBar;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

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

    private record DevReloadSnapshot(
        EditorScreenId.RightGroup activeRightGroup,
        EditorScreenId activeRightPanel,
        String settingsCategory,
        String activeSavedView,
        boolean leftCollapsed,
        boolean rightCollapsed,
        EditorScreenId activeModal,
        List<EditorScreenId> openWindowIds
    ) {}

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-editor");
    private static volatile Runnable afterRenderHook;
    private static volatile DevReloadSnapshot pendingDevReload;
    private static boolean openSettingsOnInit = false;
    private static int pendingSettingsCategory = 0;

    private final ImGuiLayoutState layoutState = new ImGuiLayoutState();
    private final ImGuiWindowManager windowManager = new ImGuiWindowManager();
    private final ImGuiToolOptionsPanel toolOptionsPanel = new ImGuiToolOptionsPanel();
    private final ImGuiRightPanels rightPanels = new ImGuiRightPanels();

    /** The right dock's panels. */
    public ImGuiRightPanels rightPanels() { return rightPanels; }

    private final ImGuiOverlayPanels overlayPanels = new ImGuiOverlayPanels();
    private final ImGuiToolsetLauncher toolsetLauncher = new ImGuiToolsetLauncher();

    private EditorWorkspaceLayout workspaceLayout = EditorWorkspaceLayout.defaults();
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

    private EditorScreenId.RightGroup activeRightGroup = EditorScreenId.RightGroup.WORLD_JOBS;
    private EditorScreenId activeRightPanel = EditorScreenId.WORLD;
    /** The selection the inspector turned to last, and the block clicked last. */
    private BlockPos followed1, followed2, clickedBlock;
    private EditorScreenId activeSectionPopupTarget = EditorScreenId.OPERATIONS;
    /** The section shown at the top of the left dock; null when none is. */
    private EditorScreenId dockSection;
    private boolean sectionOpenAsPopup = false;

    private String settingsCategory = "build";
    private final ImString paletteSearch = new ImString("", 256);
    private final ImString savedViewInput = new ImString("", 48);
    private final ImString materialInput = new ImString("", 256);
    private final ImString shortcutLabelInput = new ImString("", 48);
    private final ImString shortcutCmdInput = new ImString("/bp ", 128);
    private final ImString renameViewInput = new ImString("", 48);
    private final Set<String> hiddenViewTabs = new LinkedHashSet<>();
    private String activeSavedView = "";
    private String draggingSavedView = null;

    private String lastCommandHint = "";
    private String lastCommandError = "";
    private final Set<String> visibleControlIds = new HashSet<>();
    private final Map<String, String> controlTexts = new HashMap<>();

    private boolean draggingLeftSplitter = false;
    private boolean draggingRightSplitter = false;
    private Action viewportGesture;
    private int viewportButton;
    private boolean pickOnRelease;
    private boolean movedDuringGesture;
    private double pressX, pressY;
    private boolean initializedWorkspace;
    private boolean viewportMouseCaptured = false;
    private boolean imguiAnyPopupOpen = false;
    private float[] lastVpSelBarRect = null;
    private java.util.List<ImGuiLayoutState.Rect> floatingBlockRects = new java.util.ArrayList<>();
    private boolean floatingBoundsDirty;
    private boolean consumeNextPopupOutsideClick = false;
    private boolean paletteFocusPending = false;
    private int paletteInputEpoch = 0;
    private int paletteSelectedIdx = 0;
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
        try {
            return net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment();
        } catch (Throwable ignored) {
            return false;
        }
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
        if (this.client == null || !isDevEnvironment()) return;
        saveWorkspaceLayout();
        windowManager.saveSessionWindows();
        List<EditorScreenId> openIds = new ArrayList<>();
        for (ImGuiWindowManager.WindowRect rect : windowManager.windowsSnapshot()) {
            if (rect != null && rect.id != null) {
                openIds.add(rect.id);
            }
        }
        ImGuiThemeBridge.attachListener();
        ImGuiThemeBridge.markDirty();
        BlockCatalogRegistry.invalidate();

        pendingDevReload = new DevReloadSnapshot(
            activeRightGroup,
            activeRightPanel,
            settingsCategory,
            activeSavedView,
            layoutState.isLeftCollapsed(),
            layoutState.isRightCollapsed(),
            windowManager.activeModal(),
            openIds
        );
        this.preserveSessionOnReload = true;
        this.client.setScreen(new BuildPaliEditorScreen());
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
        DevReloadSnapshot devSnap = pendingDevReload;
        pendingDevReload = null;
        cleanedUp = false;
        preserveSessionOnReload = false;
        viewportMouseCaptured = false;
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
            this.sectionOpenAsPopup = st.sectionOpenAsPopup;
            this.workspaceLayout = EditorWorkspaceLayout.fromJson(st.workspaceLayoutJson);
            if (!initializedWorkspace && st.compactWorkspace) {
                layoutState.setRightCollapsed(true, width);
                toolsetLauncher.setExpanded(true);
            }
            initializedWorkspace = true;
        }
        if (devSnap != null) {
            if (devSnap.activeRightGroup() != null) this.activeRightGroup = devSnap.activeRightGroup();
            if (devSnap.activeRightPanel() != null) this.activeRightPanel = devSnap.activeRightPanel();
            if (devSnap.settingsCategory() != null) this.settingsCategory = devSnap.settingsCategory();
            if (devSnap.activeSavedView() != null) this.activeSavedView = devSnap.activeSavedView();
            setLeftCollapsed(devSnap.leftCollapsed());
            setRightCollapsed(devSnap.rightCollapsed());
        }
        layoutState.setTopContextBarVisible(!workspaceLayout.blocksIn(Slot.TOP_CONTEXT_BAR).isEmpty());
        this.lastLayout = layoutState.compute(this.width, this.height);
        if (devSnap != null) {
            ImGuiLayoutState.Rect vp = this.lastLayout.viewport();
            for (EditorScreenId id : devSnap.openWindowIds()) {
                windowManager.openWindowInViewport(id, vp.x(), vp.y(), vp.width(), vp.height());
            }
            if (devSnap.activeModal() != null) {
                windowManager.openModal(devSnap.activeModal());
            }
            if (st != null) {
                st.showToast(Text.translatable("gui.toast.dev_ui_reloaded").getString(), false);
            }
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

    private static String keyHint(String action) {
        return BuildPaliKeybindingManager.get().hint(action);
    }

    private void applyAxiomProfile() {
        var st = EditorState.get();
        var preset = dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager.Preset.WORLDEDIT_AXIOM;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager.applyPreset(preset);
        st.keymapBase = preset.name();
        st.mouseScheme = "axiom";
        st.viewportBindings = null;
        GuiEventHandler.useRightShiftToOpen();
        st.closeKeyMode = CloseKeyMode.OPEN;
        applyCompactWorkspace();
    }

    private void applyCompactWorkspace() {
        applyCompactLayout(workspaceLayout);
        toolsetLauncher.setExpanded(true);
        setLeftCollapsed(false);
        setRightCollapsed(true);
        saveWorkspaceLayout();
    }

    /** The compact arrangement's block placements and tool order, shared with the standalone settings screen. */
    static void applyCompactLayout(EditorWorkspaceLayout workspaceLayout) {
        var ids = new EditorWorkspaceLayout.BlockId[]{EditorWorkspaceLayout.BlockId.CATEGORIES,
            EditorWorkspaceLayout.BlockId.MATERIAL_BAR, EditorWorkspaceLayout.BlockId.TOOL_OPTIONS};
        for (int i = 0; i < ids.length; i++) {
            workspaceLayout.placeAt(ids[i], Slot.LEFT_DOCK, i);
            workspaceLayout.setVisible(ids[i], true);
        }
        workspaceLayout.setVisible(EditorWorkspaceLayout.BlockId.SHORTCUTS, false);
        String[] order = {"panel.sel.mode.magic", "panel.sel.mode.box", "folder:select", "brush:paint",
            "brush:replace", "folder:sculpt", "folder:shape", "folder:line"};
        int column = 0;
        for (String id : order) if (workspaceLayout.toolset().indexOfEntry(id) >= 0)
            workspaceLayout.toolset().reorderTopLevel(id, column++);
        EditorState.get().controlDensity = ControlDensity.ICONS;
        EditorState.get().compactWorkspace = true;
    }

    private void saveWorkspaceLayout() {
        EditorState st = EditorState.get();
        if (st != null) {
            st.workspaceLayoutJson = workspaceLayout.toJson();
        }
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
        float alpha = draggingLeftSplitter || draggingRightSplitter ? 1f : st.animationAlpha(20f, dt);
        this.lastLayout = layoutState.compute(width, height, previousRenderedLayout, alpha);
        previousRenderedLayout = lastLayout;
        // Between frames input belongs to the outer workspace while arranging components.
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        ImGuiContextManager.useEditorSurface();
        boolean overUi = isPointOverUiOverlay(mouseX, mouseY);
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
            ? activeRightPanel == EditorScreenId.WORLD && activityPanelVisible() : blockVisible(BlockId.PANEL_WORLD);
        rightPanels.prepareWorldSceneFbo(context, EditorScreenId.WORLD, !worldVisible, scale, delta);

        String customFont = st != null && st.editorCustomFont != null ? st.editorCustomFont : "";
        ImGuiContextManager.beginFrame(this.width, this.height, scale, customFont);
        ImGuiMinecraftOverlay.beginFrame(scale);

        layoutState.setSavedViewsBarVisible(EditorState.get().savedViewTabs);
        drawTopBar(lastLayout.topBar());
        if (lastLayout.savedViewsBar().height() > 0) {
            drawSavedViewsBar(lastLayout.savedViewsBar(), st);
        }
        if (lastLayout.topContextBar().height() > 0) {
            drawTopContextBar(lastLayout.topContextBar(), st);
        }
        if (lastLayout.leftRail().width() > 0) {
            drawLeftActivityRail(lastLayout.leftRail());
        }
        if (lastLayout.leftDock().width() > 0) {
            drawLeftDock(lastLayout.leftDock(), st);
        }
        if (lastLayout.rightDock().width() > 0) {
            drawRightDock(lastLayout.rightDock(), st);
        }
        if (lastLayout.rightRail().width() > 0) {
            drawRightActivityRail(lastLayout.rightRail());
        }
        drawViewportSelectionBar(lastLayout.viewport(), st);
        drawFloatingBlocks(st);
        drawStatusBar(lastLayout.statusBar(), st);
        drawOverlays(st);
        overlayPanels.drawTutorialOverlay(st, captureLayoutSnapshot(), this.width, this.height, action -> { if (!invokeAction(action)) openScreen(action); });
        drawToasts(lastLayout.viewport());

        imguiAnyPopupOpen = ImGui.isPopupOpen("", imgui.flag.ImGuiPopupFlags.AnyPopup);

        ImGuiMinecraftOverlay.renderItems(context);
        ImGuiContextManager.endFrameAndRender(context);
        if (layoutEditor) {
            // Capture after the original editor, its item atlases and floating windows have rendered.
            workspacePreview.captureEditor(client);
            ImGuiContextManager.useWorkspaceSurface();
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            ImGuiContextManager.beginFrame(width, height, scale, customFont);
            drawWorkspaceEditor();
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

    private void drawWorkspaceEditor() {
        ImGui.getBackgroundDrawList().addRectFilled(0, 0, width, height,
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.WINDOW_BG) | 0xff000000));
        ImGui.setNextWindowPos(0, 0);
        ImGui.setNextWindowSize(width, height);
        if (ImGui.begin("##workspaceEditor", ImGuiWindowFlags.NoDecoration | ImGuiWindowFlags.NoSavedSettings
                | ImGuiWindowFlags.NoMove)) {
            if (ImGui.button(tr("gui.done"))) overlayPanels.editingWorkspace = false;
            ImGui.sameLine();
            if (ImGui.button(tr("gui.layout.components"))) ImGui.openPopup("##workspace_components");
            if (ImGuiFit.beginPopup("##workspace_components")) {
                for (BlockId parent : List.of(BlockId.SELECTION_ACTIONS, BlockId.GLOBAL_ACTIONS, BlockId.ACTIVITY_PANEL)) {
                    if (!ImGui.beginMenu(tr(parent.langKey))) continue;
                    for (BlockId unit : BlockId.values()) {
                        if (unit.parent != parent) continue;
                        boolean detached = workspaceLayout.placementOf(unit) != null;
                        if (ImGui.menuItem(tr(unit.langKey), "", detached)) {
                            if (detached) workspaceLayout.restoreToParent(unit);
                            else workspaceLayout.placeAt(unit, Slot.FLOATING, 0);
                            saveWorkspaceLayout();
                        }
                    }
                    ImGui.endMenu();
                }
                ImGuiFit.endPopup();
            }
            layoutBoard.draw(workspaceLayout, this::saveWorkspaceLayout, workspacePreview.textureId(),
                (float) workspacePreview.logicalWidth() / Math.max(1, workspacePreview.logicalHeight()));
        }
        ImGuiFit.end();
    }

    private boolean shouldShowOnboarding(EditorState st) {
        return st != null
            && Boolean.FALSE.equals(st.onboardingCompleted)
            && windowManager.activeModal() == null
            && !Boolean.getBoolean("buildpali.testHarness")
            && !Boolean.getBoolean("buildpali.editorTest")
            && afterRenderHook == null;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Transparent background so the live Minecraft world shows through the center viewport.
    }

    private enum HeaderMenu {
        FILE("gui.header.file"), EDIT("gui.header.edit"), SELECT("gui.header.select"), VIEW("gui.header.view");

        private final String key;
        HeaderMenu(String key) { this.key = key; }
        String label() { return tr(key); }
    }

    private void drawHeaderMenus(float width) {
        boolean classic = EditorState.get().classicMenuBar;
        float labelsWidth = 0;
        for (HeaderMenu menu : HeaderMenu.values()) labelsWidth += ImGui.calcTextSize(menu.label()).x + 16f;
        if (classic && width >= 2 * (labelsWidth + 64f) + 88f) {
            for (HeaderMenu menu : HeaderMenu.values()) {
                if (menu.ordinal() > 0) ImGui.sameLine(0, 2f);
                if (ImGuiWidgets.smallButton(menu.label())) ImGui.openPopup(menu.name());
                if (ImGuiFit.beginPopup(menu.name())) {
                    drawHeaderActions(menu);
                    ImGuiFit.endPopup();
                }
            }
        } else {
            if (iconTile("##main_menu", GuiIconResources.icon16("list_view"), 18f,
                    tr("gui.header.main"), null, false)) ImGui.openPopup("##main_menu_popup");
            if (ImGuiFit.beginPopup("##main_menu_popup")) {
                for (HeaderMenu menu : HeaderMenu.values()) {
                    if (ImGui.beginMenu(menu.label())) {
                        drawHeaderActions(menu);
                        ImGui.endMenu();
                    }
                }
                ImGuiFit.endPopup();
            }
        }
    }

    private void drawHeaderActions(HeaderMenu menu) {
        switch (menu) {
            case FILE -> {
                headerScreenItem(EditorScreenId.IO);
                headerScreenItem(EditorScreenId.SETTINGS);
                if (ImGui.menuItem(tr("menu.game"))) requestGameMenu = true;
            }
            case EDIT -> {
                if (ImGui.menuItem(tr("gui.panel.actions.undo"))) GuiEditorPackets.op("undo");
                if (ImGui.menuItem(tr("gui.panel.actions.redo"))) GuiEditorPackets.op("redo");
                headerScreenItem(EditorScreenId.PATTERN);
            }
            case SELECT -> {
                headerScreenItem(EditorScreenId.QUICK_SELECT);
                headerScreenItem(EditorScreenId.SELECTION);
            }
            case VIEW -> {
                if (ImGui.menuItem(tr("gui.dock.toggle_left"))) setLeftCollapsed(!isLeftCollapsed());
                if (ImGui.menuItem(tr("gui.dock.toggle_right"))) setRightCollapsed(!isRightCollapsed());
                if (ImGui.menuItem(tr("gui.layout.edit_workspace"))) openScreen("workspace_layout");
                headerScreenItem(EditorScreenId.COMMAND_PALETTE);
            }
        }
    }

    private void headerScreenItem(EditorScreenId id) {
        if (ImGui.menuItem(tr(id.langKey))) openScreen(id.id);
    }

    void resumeFromGameMenu() {
        lifecycleManager = null;
        returningFromMenu = true;
        client.setScreen(this);
    }

    /** The five icons at the right end of the top bar. */
    private static final float HEADER_RIGHT_W = 5 * 18f + 4 * 2f + 3f;

    private void drawTopBar(ImGuiLayoutState.Rect r) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TOOLBAR_BG)));
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 3f, 3f);
        if (ImGui.begin("##BPTopBar", flags)) {
            visibleControlIds.add("header.toggle_left");
            if (iconTile("##tb_tl",
                GuiIconResources.icon16(layoutState.isLeftCollapsed() ? "chevrons_right" : "chevrons_left"), 18f,
                tr("gui.dock.toggle_left"), null, false)) {
                setLeftCollapsed(!isLeftCollapsed());
            }
            ImGui.sameLine(0, 2f);
            drawHeaderMenus(r.width());
            ImGui.sameLine(0, 8f);
            visibleControlIds.add("header.undo");
            if (iconTile("##tb_undo", GuiIconResources.icon16("undo"), 18f,
                tr("gui.panel.actions.undo"), "/bp history undo", false)) {
                GuiEditorPackets.op("undo");
            }
            ImGui.sameLine(0, 2f);
            visibleControlIds.add("header.redo");
            if (iconTile("##tb_redo", GuiIconResources.icon16("redo"), 18f,
                tr("gui.panel.actions.redo"), "/bp history redo", false)) {
                GuiEditorPackets.op("redo");
            }

            // Centered Command Center pill (symmetric 3:3 groups left & right)
            UpdateNotice.Notice notice = UpdateNotice.current();
            float noticeW = notice == null ? 0f : ImGui.calcTextSize(tr("gui.version.new")).x + 10f + 8f;
            float reserved = Math.max(HEADER_RIGHT_W + noticeW + 8f, ImGui.getItemRectMaxX() + 8f - r.x());
            float searchW = Math.max(1f, Math.min(Math.min(260f, r.width() * 0.32f), r.width() - 2f * reserved));
            float searchX = Math.max(reserved, (r.width() - searchW) * 0.5f);
            ImGui.sameLine(searchX);
            ImVec2 sPos = ImGui.getCursorScreenPos();
            if (ImGui.invisibleButton("##tb_cmd_center", searchW, 18f)) {
                openScreen(EditorScreenId.COMMAND_PALETTE.id);
            }
            boolean sHov = ImGui.isItemHovered();
            ImDrawList dl = ImGui.getWindowDrawList();
            int pillBg = EditorStyle.get(sHov ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.ACTIVITY_BAR);
            dl.addRectFilled(sPos.x, sPos.y, sPos.x + searchW, sPos.y + 18f, ImGuiThemeBridge.abgr(pillBg), 3.0f);
            if (EditorStyle.outlined()) {
                dl.addRect(sPos.x, sPos.y, sPos.x + searchW, sPos.y + 18f,
                    ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.BORDER)), 3.0f);
            }
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("search"), sPos.x + 2f, sPos.y, 18f, 18f,
                EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
            float pillTextH = ImGui.getTextLineHeight();
            float pillTy = sPos.y + (float) Math.floor((18f - pillTextH) * 0.5f);
            String ctrlP = keyHint("command_palette");
            ImVec2 ctrlSz = ImGui.calcTextSize(ctrlP);
            float ctrlX = sPos.x + searchW - ctrlSz.x - 6f;
            // the words first, then the key; in a narrow window the hover text has what is left out
            String searchName = tr("gui.palette.search_short");
            float searchNameEnd = sPos.x + 21f + ImGui.calcTextSize(searchName).x;
            if (searchNameEnd <= sPos.x + searchW - 6f) {
                dl.addText(sPos.x + 21f, pillTy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), searchName);
            }
            if (sHov) ImGuiWidgets.tooltip(searchName, ctrlP);
            if (searchNameEnd + 8f <= ctrlX) dl.addText(ctrlX, pillTy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT_MUTED)), ctrlP);

            float rightX = Math.max(searchX + searchW + 8f, r.width() - HEADER_RIGHT_W);
            if (notice != null && rightX - noticeW >= searchX + searchW + 8f) {
                ImGui.sameLine(rightX - noticeW);
                drawVersionNotice(notice, noticeW - 8f);
            }
            ImGui.sameLine(rightX);
            drawSavedViewList();
            ImGui.sameLine(0, 2f);
            if (iconTile("##tb_pattern", GuiIconResources.icon16("palette"), 18f,
                tr(EditorScreenId.PATTERN.langKey), null, isScreenOpen(EditorScreenId.PATTERN.id))) {
                openScreen(EditorScreenId.PATTERN.id);
            }
            ImGui.sameLine(0, 2f);
            if (iconTile("##tb_keys", GuiIconResources.icon16("help"), 18f,
                tr(EditorScreenId.KEYBIND_SHEET.langKey), keyHint("cheat_sheet"), isScreenOpen(EditorScreenId.KEYBIND_SHEET.id))) {
                openScreen(EditorScreenId.KEYBIND_SHEET.id);
            }
            ImGui.sameLine(0, 2f);
            if (iconTile("##tb_settings", GuiIconResources.icon16("settings"), 18f,
                tr("gui.menu.settings"), null, isScreenOpen(EditorScreenId.SETTINGS.id))) {
                openScreen(EditorScreenId.SETTINGS.id);
            }
            ImGui.sameLine(0, 2f);
            visibleControlIds.add("header.toggle_right");
            if (iconTile("##tb_tr",
                GuiIconResources.icon16(layoutState.isRightCollapsed() ? "chevrons_left" : "chevrons_right"), 18f,
                tr("gui.dock.toggle_right"), null, false)) {
                setRightCollapsed(!isRightCollapsed());
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    /** When the notice was first drawn this game start: it shimmers from there, then stays still. */
    private static double noticeSince = -1;
    private static final double SHIMMER_SECONDS = 1.4;
    private static final int SHIMMERS = 3;

    /** The small label that a version is worth getting; a click says what changed and offers its page. */
    private void drawVersionNotice(UpdateNotice.Notice notice, float w) {
        visibleControlIds.add("header.new_version");
        ImVec2 at = ImGui.getCursorScreenPos();
        if (ImGui.invisibleButton("##tb_new", w, 18f)) ImGui.openPopup("##BPNewVersion");
        String title = tr(notice.forServer() ? "gui.version.server_runs" : "gui.version.available", notice.version());
        boolean hovered = ImGui.isItemHovered();
        if (hovered) ImGuiWidgets.tooltip(title, null);
        ImDrawList dl = ImGui.getWindowDrawList();
        int accent = ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACCENT));
        dl.addRectFilled(at.x, at.y + 2f, at.x + w, at.y + 16f,
            ImGuiThemeBridge.abgr(EditorStyle.get(hovered ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.ACTIVITY_BAR)), 3f);
        double now = ImGui.getTime();
        if (noticeSince < 0 || noticeSince > now) noticeSince = now;
        double turn = (now - noticeSince) / SHIMMER_SECONDS;
        if (turn < SHIMMERS && EditorState.get().uiAnimationSpeed > 0f) {
            // a light band crosses the label from left to right
            float x = at.x + (float) (turn - Math.floor(turn)) * (w + 16f) - 8f;
            int clear = accent & 0x00FFFFFF;
            int lit = clear | 0x99000000;
            dl.pushClipRect(at.x, at.y + 2f, at.x + w, at.y + 16f, true);
            dl.addRectFilledMultiColor(x - 8f, at.y + 2f, x, at.y + 16f, clear, lit, lit, clear);
            dl.addRectFilledMultiColor(x, at.y + 2f, x + 8f, at.y + 16f, lit, clear, clear, lit);
            dl.popClipRect();
        }
        dl.addRect(at.x, at.y + 2f, at.x + w, at.y + 16f, accent, 3f);
        dl.addText(at.x + 5f, at.y + (float) Math.floor((18f - ImGui.getTextLineHeight()) * 0.5f),
            ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), tr("gui.version.new"));
        if (!ImGuiFit.beginPopup("##BPNewVersion")) return;
        visibleControlIds.add("header.new_version.page");
        ImGui.textUnformatted(txt(title));
        ImGuiWidgets.note(txt(tr("gui.version.yours", VersionPayload.installed())));
        if (!notice.notes().isEmpty()) {
            ImGui.separator();
            ImGui.pushTextWrapPos(ImGui.getCursorPosX() + 260f);
            ImGui.textUnformatted(txt(notice.notes()));
            ImGui.popTextWrapPos();
        }
        ImGui.separator();
        if (ImGuiWidgets.primaryButton(tr("gui.version.open_page"))) {
            UpdateNotice.openPage(notice.version());
            ImGui.closeCurrentPopup();
        }
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.version.skip"))) {
            EditorState.get().skippedVersion = notice.version();
            ImGui.closeCurrentPopup();
        }
        ImGuiFit.endPopup();
    }

    /** Saved views as a list under one button: where the camera can go, and saving where it is. */
    private void drawSavedViewList() {
        if (iconTile("##tb_views", GuiIconResources.icon16("camera"), 18f, tr("gui.views.title"),
            activeSavedView == null || activeSavedView.isEmpty() ? null : activeSavedView, false)) {
            ImGui.openPopup("##BPViewList");
        }
        if (!ImGuiFit.beginPopup("##BPViewList")) return;
        for (SavedViewStore.View v : SavedViewStore.list()) {
            if (ImGui.menuItem(txt(v.name()), "", v.name().equals(activeSavedView))) {
                activeSavedView = v.name();
                SavedViewStore.go(v.name());
            }
            if (ImGui.isItemClicked(1)) renameViewInput.set(v.name());
            if (drawViewMenu(v, EditorState.get())) break;
        }
        if (SavedViewStore.list().isEmpty()) ImGuiWidgets.note(tr("gui.views.none"));
        ImGui.separator();
        drawSaveView();
        ImGuiFit.endPopup();
    }

    /** What a right click on a saved view offers; true when the views changed under the caller's loop. */
    private boolean drawViewMenu(SavedViewStore.View v, EditorState st) {
        if (!ImGuiFit.beginPopupContextItem("ctx_sv_" + v.name())) return false;
        ImGui.setNextItemWidth(110f);
        ImGui.inputText("##sv_ren_" + v.name(), renameViewInput);
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.views.rename") + "##sv_ren_btn_" + v.name())) {
            String nextName = renameViewInput.get().trim();
            if (SavedViewStore.rename(v.name(), nextName)) {
                if (v.name().equals(activeSavedView)) activeSavedView = nextName;
                if (hiddenViewTabs.remove(v.name())) hiddenViewTabs.add(nextName);
                ImGui.closeCurrentPopup();
                ImGuiFit.endPopup();
                return true;
            }
        }
        if (ImGui.menuItem(tr("gui.views.update"))) {
            SavedViewStore.save(v.name());
        }
        if (ImGui.menuItem(tr(v.isPinned() ? "gui.views.unpin" : "gui.views.pin"))) {
            SavedViewStore.togglePinned(v.name());
            if (v.isPinned()) hiddenViewTabs.remove(v.name());
        }
        ImGui.separator();
        ImGuiWidgets.note(tr("gui.views.layers"));
        boolean curSel = v.showSelection() != null ? v.showSelection() : (st == null || st.showSelectionHud);
        boolean curGhost = v.showGhost() != null ? v.showGhost() : (st == null || st.ghostPreview);
        boolean curNotes = v.showNotes() != null ? v.showNotes() : AnnotationStore.isVisible();
        boolean curSym = v.showSymmetry() != null ? v.showSymmetry() : (st == null || st.showSymmetryPlanes);
        ImBoolean bSel = new ImBoolean(curSel);
        ImBoolean bGhost = new ImBoolean(curGhost);
        ImBoolean bNotes = new ImBoolean(curNotes);
        ImBoolean bSym = new ImBoolean(curSym);
        boolean layerChanged = ImGuiWidgets.checkbox(tr("gui.views.layer.selection") + "##svl_s_" + v.name(), bSel);
        layerChanged |= ImGuiWidgets.checkbox(tr("gui.views.layer.ghost") + "##svl_g_" + v.name(), bGhost);
        layerChanged |= ImGuiWidgets.checkbox(tr("gui.views.layer.notes") + "##svl_n_" + v.name(), bNotes);
        layerChanged |= ImGuiWidgets.checkbox(tr("gui.views.layer.symmetry") + "##svl_m_" + v.name(), bSym);
        if (layerChanged) {
            SavedViewStore.updateLayers(v.name(), bSel.get(), bGhost.get(), bNotes.get(), bSym.get(), v.sliceHeight());
            if (v.name().equals(activeSavedView)) {
                if (st != null) {
                    st.showSelectionHud = bSel.get();
                    st.ghostPreview = bGhost.get();
                    st.showSymmetryPlanes = bSym.get();
                }
                AnnotationStore.setVisible(bNotes.get());
            }
        }
        if (!v.isPinned()) {
            ImGui.separator();
            if (ImGui.menuItem(tr("gui.views.hide_tab"))) {
                hiddenViewTabs.add(v.name());
            }
            if (ImGui.menuItem(tr("gui.common.delete"))) {
                if (v.name().equals(activeSavedView)) activeSavedView = "";
                hiddenViewTabs.remove(v.name());
                SavedViewStore.delete(v.name());
                ImGuiFit.endPopup();
                return true;
            }
        }
        ImGuiFit.endPopup();
        return false;
    }

    private void drawSaveView() {
        ImGui.setNextItemWidth(110f);
        ImGui.inputTextWithHint("##sv_name", tr("gui.views.name_hint"), savedViewInput);
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.common.save") + "##sv_save_btn")) {
            String n = savedViewInput.get().trim();
            if (!n.isEmpty() && SavedViewStore.save(n)) {
                hiddenViewTabs.remove(n);
                activeSavedView = n;
                savedViewInput.set("");
                ImGui.closeCurrentPopup();
            }
        }
    }

    private void drawSavedViewsBar(ImGuiLayoutState.Rect r, EditorState st) {
        if (r.height() <= 0 || r.width() <= 24) return;
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR)));
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 4f, 1f);
        if (ImGui.begin("##BPSavedViews", flags)) {
            boolean defActive = activeSavedView == null || activeSavedView.isEmpty();
            if (defActive) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            String defLabel = tr("gui.views.default_tab");
            if (smallButton(defLabel + "##sv_default")) {
                activeSavedView = "";
            }
            if (defActive) ImGui.popStyleColor();

            List<SavedViewStore.View> all = SavedViewStore.list();
            List<SavedViewStore.View> ordered = new ArrayList<>(all.size());
            for (SavedViewStore.View v : all) if (v.isPinned()) ordered.add(v);
            for (SavedViewStore.View v : all) if (!v.isPinned()) ordered.add(v);

            float usedW = ImGui.calcTextSize(defLabel).x + 16f;
            float maxTabW = Math.max(0f, r.width() - 56f); // Reserve room for overflow "..." and "+" buttons
            List<SavedViewStore.View> overflowViews = new ArrayList<>();
            boolean fitting = true;

            for (SavedViewStore.View v : ordered) {
                if (!v.isPinned() && hiddenViewTabs.contains(v.name())) {
                    overflowViews.add(v);
                    continue;
                }
                String tabTxt = v.isPinned() ? ("* " + v.name()) : v.name();
                float estW = ImGui.calcTextSize(tabTxt).x + 18f;
                if (!fitting || usedW + estW > maxTabW) {
                    fitting = false;
                    overflowViews.add(v);
                    continue;
                }
                usedW += estW;
                ImGui.sameLine(0, 4f);
                boolean sel = v.name().equals(activeSavedView);
                if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
                if (smallButton(txt(tabTxt) + "##sv_tab_" + v.name())) {
                    activeSavedView = v.name();
                    SavedViewStore.go(v.name());
                }
                if (sel) ImGui.popStyleColor();
                if (ImGui.isItemActive() && ImGui.isMouseDragging(0, 4f)) {
                    draggingSavedView = v.name();
                }
                if (draggingSavedView != null && !draggingSavedView.equals(v.name())
                        && ImGui.isItemHovered(imgui.flag.ImGuiHoveredFlags.AllowWhenBlockedByActiveItem)) {
                    SavedViewStore.reorder(draggingSavedView, v.name());
                }
                if (!v.isPinned() && ImGui.isItemClicked(2)) {
                    hiddenViewTabs.add(v.name());
                    continue;
                }
                if (ImGui.isItemClicked(1)) {
                    renameViewInput.set(v.name());
                }
                if (drawViewMenu(v, st)) break;
            }
            if (!ImGui.isMouseDown(0)) {
                draggingSavedView = null;
            }

            if (!overflowViews.isEmpty()) {
                ImGui.sameLine(0, 4f);
                if (smallButton("+" + overflowViews.size() + "##sv_more")) {
                    ImGui.openPopup("##BPOverflowViewsPopup");
                }
                if (ImGui.isItemHovered()) {
                    ImGuiWidgets.tooltip(tr("gui.views.overflow_tip"), null);
                }
                if (ImGuiFit.beginPopup("##BPOverflowViewsPopup")) {
                    for (SavedViewStore.View ov : overflowViews) {
                        String ovLabel = ov.isPinned() ? ("* " + ov.name()) : ov.name();
                        if (ImGui.menuItem(txt(ovLabel))) {
                            hiddenViewTabs.remove(ov.name());
                            activeSavedView = ov.name();
                            SavedViewStore.go(ov.name());
                        }
                    }
                    ImGuiFit.endPopup();
                }
            }

            ImGui.sameLine(0, 4f);
            if (iconTile("##sv_add", GuiIconResources.icon16("plus"), 16f,
                tr("gui.views.save_tip"), null, false)) {
                ImGui.openPopup("##BPSaveViewPopup");
            }
            if (ImGuiFit.beginPopup("##BPSaveViewPopup")) {
                drawSaveView();
                ImGuiFit.endPopup();
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    private void drawTopContextBar(ImGuiLayoutState.Rect r, EditorState st) {
        List<BlockPlacement> topBlocks = workspaceLayout.blocksIn(Slot.TOP_CONTEXT_BAR);
        if (topBlocks.isEmpty()) return;
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TOOLBAR_BG)));
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 6f, 3f);
        if (ImGui.begin("##BPTopContextBar", flags)) {
            for (int i = 0; i < topBlocks.size(); i++) {
                if (i > 0) ImGui.sameLine(0, 8f);
                renderBlock(topBlocks.get(i).id(), Math.max(120f, r.width() - 16f), true, st);
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    private void drawLeftActivityRail(ImGuiLayoutState.Rect r) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR)));
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 2f, 3f);
        if (ImGui.begin("##BPLeftRail", flags)) {
            EditorState st = EditorState.get();
            // a block tool taken up from anywhere (a key, the palette, the bar) leaves the entity workspace
            if (st.entityWorkspace && st.activeTool != null && !st.activeTool.isBlank()) st.setEntityWorkspace(false);
            if (st.hasSelection && st.selectionPos1 != null && st.selectionPos2 != null
                && !(st.selectionPos1.equals(followed1) && st.selectionPos2.equals(followed2))) {
                followed1 = st.selectionPos1;
                followed2 = st.selectionPos2;
                followPick(EditorScreenId.REGION_INFO);
            }
            boolean entities = st.entityWorkspace;
            if (iconTileWithEdge("##lr_tools", GuiIconResources.icon16("tools"), 18f,
                tr("gui.activity.tools"), null, !isLeftCollapsed() && !entities, 1)) toggleWorkspace(false);
            if (iconTileWithEdge("##lr_entities", GuiIconResources.icon16("armor_stand"), 18f,
                tr("gui.panel.entity.title"), null, !isLeftCollapsed() && entities, 1)) toggleWorkspace(true);
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    /** A left bar icon: opens its workspace, or puts the dock away when that one is open. */
    private void toggleWorkspace(boolean entities) {
        boolean showing = !isLeftCollapsed() && EditorState.get().entityWorkspace == entities;
        if (!showing) EditorState.get().setEntityWorkspace(entities);
        setLeftCollapsed(showing);
    }

    private void drawRightActivityRail(ImGuiLayoutState.Rect r) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.ACTIVITY_BAR)));
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 2f, 3f);
        if (ImGui.begin("##BPRightRail", flags)) {
            for (EditorScreenId.RightGroup group : EditorScreenId.RightGroup.values()) {
                boolean selected = activityPanelVisible() && group == activeRightGroup;
                if (iconTileWithEdge("##rr_" + group.name(),
                    GuiIconResources.icon16(ImGuiRightPanels.activityIcon(group)), 18f,
                    tr(group.langKey), null, selected, 0)) {
                    if (selected) {
                        hideActivityPanel();
                        continue;
                    }
                    activeRightGroup = group;
                    List<EditorScreenId> panels = EditorScreenId.byRightGroup(group);
                    if (!panels.isEmpty()) activeRightPanel = lastPanelOf(group, panels);
                    revealActivityPanel();
                }
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    private void drawLeftDock(ImGuiLayoutState.Rect r, EditorState st) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin("##BPLeftDock", flags | ImGuiWindowFlags.NoBringToFrontOnFocus)) {
            panelHeaderBar(tr(st.entityWorkspace ? "gui.panel.entity.title" : "gui.activity.tools"),
                null,
                () -> setLeftCollapsed(true));
            if (st.entityWorkspace) {
                visibleControlIds.add("workspace.entities");
                rightPanels.entities.drawWorkspace(st);
                ImGuiFit.end();
                return;
            }
            if (dockSection != null) {
                visibleControlIds.add("section." + dockSection.id);
                panelHeaderBar(tr(dockSection.langKey), null, () -> dockSection = null);
                overlayPanels.drawReplaceSection(st, () -> { });
                ImGui.separator();
            }
            List<BlockPlacement> leftBlocks = workspaceLayout.blocksIn(Slot.LEFT_DOCK);
            if (leftBlocks.isEmpty()) {
                ImGuiWidgets.paragraph(tr("gui.layout.empty_left"));
            } else {
                float availW = Math.max(60f, ImGui.getContentRegionAvail().x);
                for (int i = 0; i < leftBlocks.size(); i++) {
                    if (i > 0) ImGui.separator();
                    renderBlock(leftBlocks.get(i).id(), availW, false, st);
                }
            }
        }
        ImGuiFit.end();
    }

    private void drawRightDock(ImGuiLayoutState.Rect r, EditorState st) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoSavedSettings;
        if (ImGui.begin("##BPRightDock", flags | ImGuiWindowFlags.NoBringToFrontOnFocus)) {
            boolean inspector = activeRightGroup == EditorScreenId.RightGroup.INSPECTOR;
            panelHeaderBar(rightDockTitle(r.width()),
                inspector ? st.inspectorPinned : null,
                inspector ? () -> togglePin(st) : null,
                () -> setRightCollapsed(true));

            List<BlockPlacement> rightBlocks = workspaceLayout.blocksIn(Slot.RIGHT_DOCK);
            if (!rightBlocks.isEmpty()) {
                float availW = Math.max(60f, ImGui.getContentRegionAvail().x);
                for (BlockPlacement bp : rightBlocks) {
                    ImGui.separator();
                    renderBlock(bp.id(), availW, false, st);
                }
            }
        }
        ImGuiFit.end();
    }

    private boolean activityPanelVisible() {
        return blockVisible(BlockId.ACTIVITY_PANEL);
    }

    private boolean blockVisible(BlockId block) {
        var placement = workspaceLayout.placementOf(block);
        return placement != null && placement.visible() && switch (placement.slot()) {
            case LEFT_DOCK -> !isLeftCollapsed();
            case RIGHT_DOCK -> !isRightCollapsed();
            default -> true;
        };
    }

    /** The panel of the activity that was open last, if it may still be opened; else the first that may. */
    private static EditorScreenId lastPanelOf(EditorScreenId.RightGroup group, List<EditorScreenId> panels) {
        List<String> last = List.of(EditorState.get().lastRightPanels.split(","));
        EditorScreenId first = null;
        for (EditorScreenId panel : panels) {
            if (!ClientPermissionStore.has(ClientPermissionStore.requiredNodeForScreen(panel))) continue;
            if (last.contains(panel.id)) return panel;
            if (first == null) first = panel;
        }
        return first == null ? panels.get(0) : first;
    }

    /**
     * Something was picked in the world: the inspector turns to its panel. It opens no closed dock and leaves another
     * activity alone (the panel then waits there), and it stays put while pinned or while a value is being typed.
     */
    public void followPick(EditorScreenId panel) {
        if (EditorState.get().inspectorPinned || isTextInputActive()
            || !ClientPermissionStore.has(ClientPermissionStore.requiredNodeForScreen(panel))) return;
        if (activeRightGroup == EditorScreenId.RightGroup.INSPECTOR) activeRightPanel = panel;
        rememberPanel(panel);
    }

    private void togglePin(EditorState st) {
        st.inspectorPinned = !st.inspectorPinned;
        BlockHitResult hit = ViewportRaycastManager.getCurrentHit();
        st.inspectorBlock = !st.inspectorPinned || activeRightPanel != EditorScreenId.TARGET ? null
            : clickedBlock != null ? clickedBlock
            : hit != null && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
    }

    /** A block clicked with no tool in the hand. */
    public void pickBlock(BlockPos at) {
        clickedBlock = at;
        followPick(EditorScreenId.TARGET);
    }

    private void rememberPanel(EditorScreenId panel) {
        if (panel.rightGroup == null) return;
        List<String> kept = new ArrayList<>();
        for (String id : EditorState.get().lastRightPanels.split(",")) {
            EditorScreenId other = EditorScreenId.find(id);
            if (other != null && other.rightGroup != panel.rightGroup) kept.add(other.id);
        }
        kept.add(panel.id);
        String now = String.join(",", kept);
        if (now.equals(EditorState.get().lastRightPanels)) return;
        EditorState.get().lastRightPanels = now;
        EditorConfigPersistenceManager.autoSaveSettings();
    }

    /** Pressing the icon of the panel that is open puts it away again. */
    private void hideActivityPanel() {
        switch (workspaceLayout.placementOf(BlockId.ACTIVITY_PANEL).slot()) {
            case RIGHT_DOCK -> setRightCollapsed(true);
            case LEFT_DOCK -> setLeftCollapsed(true);
            default -> {
                workspaceLayout.setVisible(BlockId.ACTIVITY_PANEL, false);
                saveWorkspaceLayout();
            }
        }
    }

    /** The activity and its panel; only the panel when both do not fit the dock's title. */
    private String rightDockTitle(float width) {
        String panel = tr(activeRightPanel.langKey), group = tr(activeRightGroup.langKey);
        String both = group + " / " + panel;
        return group.equals(panel) || ImGui.calcTextSize(both).x > width - 24f ? panel : both;
    }

    private void revealActivityPanel() {
        rememberPanel(activeRightPanel);
        BlockId detached = BlockId.forPanel(activeRightPanel);
        BlockId target = detached != null && workspaceLayout.placementOf(detached) != null ? detached : BlockId.ACTIVITY_PANEL;
        var placement = workspaceLayout.placementOf(target);
        if (!placement.visible()) {
            workspaceLayout.setVisible(target, true);
            saveWorkspaceLayout();
        }
        if (placement.slot() == Slot.RIGHT_DOCK) setRightCollapsed(false);
        if (placement.slot() == Slot.LEFT_DOCK) setLeftCollapsed(false);
    }

    private void drawActivityPanel(EditorState st, boolean horizontal) {
        if (horizontal) {
            if (ImGuiWidgets.smallButton(tr(activeRightPanel.langKey))) ImGui.openPopup("##activity_details");
            if (!ImGuiFit.beginPopup("##activity_details")) return;
        }
        rightPanels.drawPinnedQuickBar(st);
        ImGui.separator();

        List<EditorScreenId> groupPanels = EditorScreenId.byRightGroup(activeRightGroup);
        // an activity with one panel needs no tabs: the dock's title already names it
        for (int i = 0; groupPanels.size() > 1 && i < groupPanels.size(); i++) {
            EditorScreenId p = groupPanels.get(i);
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean sel = p == activeRightPanel;
            String reqNode = ClientPermissionStore.requiredNodeForScreen(p);
            boolean locked = !ClientPermissionStore.has(reqNode);
            if (ImGuiWidgets.textTab(tr(p.langKey) + "##rp_" + p.id, sel, locked, reqNode)) {
                if (locked) ClientPermissionStore.notifyDenied(reqNode);
                else { activeRightPanel = p; revealActivityPanel(); }
            }
        }

        if (groupPanels.size() > 1) ImGui.dummy(0f, 2f);

        BlockId body = BlockId.forPanel(activeRightPanel);
        if (body != null && workspaceLayout.placementOf(body) == null) {
            ImGui.beginGroup();
            drawPanelComponent(activeRightPanel, st);
            ImGui.endGroup();
            if (layoutBoard != null && overlayPanels.editingWorkspace) layoutBoard.recordBlock(body);
        }
        if (horizontal) ImGuiFit.endPopup();
    }

    private void drawPanelComponent(EditorScreenId panel, EditorState st) {
        String permission = ClientPermissionStore.requiredNodeForScreen(panel);
        if (ClientPermissionStore.has(permission)) {
            rightPanels.drawPanelBody(panel, st, visibleControlIds, this::openScreen, this::invokeAction, this::openPaletteWithCommand);
        } else {
            ImGuiWidgets.note(ClientPermissionStore.lockedText("gui.permission.locked_panel", permission));
        }
    }

    private static final List<BlockId> VIEWPORT_ACTIONS = List.of(BlockId.FILL, BlockId.REPLACE, BlockId.HOLLOW,
        BlockId.WALLS, BlockId.CUT, BlockId.COPY, BlockId.PASTE, BlockId.CLEAR_SELECTION);

    private boolean onViewportBar(BlockId action) {
        return workspaceLayout.placementOf(action) == null && !blockVisible(action.parent);
    }

    private void drawWorkspaceAction(BlockId id, float size, EditorState st) {
        String permission = switch (id) {
            case COPY, CUT, PASTE, ROTATE, FLIP -> "buildpali.clipboard";
            case EXPAND, CLEAR_SELECTION -> "buildpali.selection";
            default -> "buildpali.edit";
        };
        String hint = switch (id) {
            case COPY -> "/bp clipboard copy";
            case CUT -> "/bp clipboard cut";
            case PASTE -> "/bp clipboard paste";
            case CLEAR_SELECTION -> "/bp selection clear";
            case FILL -> "/bp edit set " + CurrentMaterial.get();
            case REPLACE -> "/bp edit replace";
            case HOLLOW -> "/bp edit hollow";
            case WALLS -> "/bp edit walls";
            case EXPAND -> "/bp selection expand";
            case ROTATE -> "/bp clipboard rotate 90";
            case FLIP -> "/bp clipboard flip";
            default -> null;
        };
        boolean needsSelection = id.parent == BlockId.SELECTION_ACTIONS || id == BlockId.COPY || id == BlockId.CUT;
        boolean unavailable = needsSelection && (st == null || st.selectionPos1 == null || st.selectionPos2 == null);
        boolean locked = !ClientPermissionStore.has(permission);
        if (unavailable) ImGui.beginDisabled();
        boolean clicked = ImGuiWidgets.iconTileLocked("##action_" + id.name(), GuiIconResources.icon16(id.icon),
            size, tr(id.langKey), hint, false, locked, permission);
        if (unavailable) ImGui.endDisabled();
        if (layoutBoard != null && overlayPanels.editingWorkspace) layoutBoard.recordBlock(id);
        if (!clicked || unavailable) return;
        if (locked) {
            ClientPermissionStore.notifyDenied(permission);
            return;
        }
        switch (id) {
            case FILL -> GuiEditorPackets.op("set", CurrentMaterial.get());
            case REPLACE -> openSection(EditorScreenId.OPERATIONS);
            case HOLLOW -> EditCommandHelper.sendHollowCommand(1);
            case WALLS -> EditCommandHelper.sendWallsCommand(CurrentMaterial.get());
            case EXPAND -> SelectionCommandHelper.sendExpandCommand(1);
            case CLEAR_SELECTION -> SelectionCommandHelper.sendClearSelectionCommand();
            case COPY -> ClipboardCommandHelper.sendCopyCommandWithTracking();
            case CUT -> ClipboardCommandHelper.sendCutCommand();
            case PASTE -> st.armPastePlacement();
            case ROTATE -> GuiEditorPackets.op("rotate", 90);
            case FLIP -> GuiEditorPackets.op("flip");
            case GLOBAL_MASK -> openScreen(EditorScreenId.MASK_BUILDER.id);
            default -> throw new IllegalArgumentException(id.name());
        }
    }

    private void drawViewportSelectionBar(ImGuiLayoutState.Rect vp, EditorState st) {
        if (st == null || st.selectionPos1 == null || st.selectionPos2 == null) return;
        int count = 2;
        for (BlockId action : VIEWPORT_ACTIONS) if (onViewportBar(action)) count++;
        float barW = count * 20f + 10f;
        if (vp.width() - 8f < barW) return;
        float barH = 26f;
        float bx = vp.x() + (vp.width() - barW) * 0.5f;
        float by = vp.y() + vp.height() - barH - 6f;
        lastVpSelBarRect = new float[]{bx, by, barW, barH};

        ImGui.setNextWindowPos(bx, by, ImGuiCond.Always);
        ImGui.setNextWindowSize(barW, barH, ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.POPUP_BG)));
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 4f);
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 6f, 4f);
        if (ImGui.begin("##BPVpSelBar", flags)) {
            boolean editLocked = !ClientPermissionStore.has("buildpali.edit");
            if (onViewportBar(BlockId.FILL)) {
                drawWorkspaceAction(BlockId.FILL, 18f, st);
                ImGui.sameLine(0, 2f);
            }
            if (ImGuiWidgets.iconTileLocked("##vp_air", GuiIconResources.icon16("air"), 18f, tr("gui.panel.actions.air"), "/bp edit set air", false, editLocked, "buildpali.edit")) {
                if (editLocked) ClientPermissionStore.notifyDenied("buildpali.edit"); else EditCommandHelper.sendSetCommand("air");
            }
            for (BlockId action : VIEWPORT_ACTIONS) {
                if (action == BlockId.FILL || !onViewportBar(action)) continue;
                ImGui.sameLine(0, 2f);
                drawWorkspaceAction(action, 18f, st);
            }
            ImGui.sameLine(0, 2f);
            if (ImGuiWidgets.iconTileLocked("##vp_more", GuiIconResources.icon16("list_view"), 18f, tr("gui.sel.more"), null, false, editLocked, "buildpali.edit")) {
                if (editLocked) ClientPermissionStore.notifyDenied("buildpali.edit"); else ImGui.openPopup("##vp_sel_more");
            }
            if (ImGuiFit.beginPopup("##vp_sel_more")) {
                toolOptionsPanel.drawSelectionMore(st);
                ImGuiFit.endPopup();
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor();
    }

    private void drawFloatingBlocks(EditorState st) {
        boolean editing = overlayPanels.editingWorkspace;
        boolean down = ImGui.isMouseDown(0);
        for (var block : workspaceLayout.blocksIn(Slot.FLOATING)) {
            var id = block.id();
            var bounds = workspaceLayout.floatingPlacement(id).bounds(width, height);
            int cond = editing || !down ? ImGuiCond.Always : ImGuiCond.Appearing;
            ImGui.setNextWindowPos(bounds.x(), bounds.y(), cond);
            ImGui.setNextWindowSize(bounds.width(), bounds.height(), cond);
            ImGui.setNextWindowSizeConstraints(Math.min(65, width), Math.min(38, height), width, height);
            if (ImGui.begin(tr(id.langKey) + "###floating_" + id.name(), ImGuiWindowFlags.NoCollapse
                    | ImGuiWindowFlags.NoSavedSettings)) {
                ImVec2 pos = ImGui.getWindowPos(), size = ImGui.getWindowSize();
                var actual = new ImGuiLayoutState.Rect(Math.round(pos.x), Math.round(pos.y),
                    Math.round(size.x), Math.round(size.y));
                floatingBlockRects.add(actual);
                renderBlock(id, Math.max(30f, ImGui.getContentRegionAvail().x), false, st);
                if (editing && layoutBoard != null) layoutBoard.recordFloatingBounds(id, actual);
                if (!editing && down && ImGui.isWindowFocused() && !actual.equals(bounds)) {
                    workspaceLayout.setFloatingBounds(id, pos.x, pos.y, size.x, size.y, width, height);
                    floatingBoundsDirty = true;
                }
            }
            ImGuiFit.end();
        }
        if (!down && floatingBoundsDirty) {
            floatingBoundsDirty = false;
            saveWorkspaceLayout();
        }
    }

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
                    drawWorkspaceAction(action, horizontal ? 20f : 24f, st);
                    first = false;
                }
            }
            case ACTIVITY_PANEL -> drawActivityPanel(st, horizontal);
            case MATERIAL_BAR -> drawPinnedMaterialSlot(availW, horizontal);
            case CATEGORIES -> drawCategoriesBlock(availW, horizontal, st);
            case SHORTCUTS -> drawDynamicShortcutsBlock(availW, horizontal, st);
            case TOOL_OPTIONS -> toolOptionsPanel.drawActiveToolOptions(st, horizontal, visibleControlIds, this::openScreen, this::invokeAction);
            default -> {
                if (id.panel == null) drawWorkspaceAction(id, horizontal ? 20f : 24f, st);
                else if (!horizontal) drawPanelComponent(id.panel, st);
                else {
                    if (ImGuiWidgets.smallButton(tr(id.langKey))) ImGui.openPopup(id.name());
                    if (ImGuiFit.beginPopup(id.name())) {
                        drawPanelComponent(id.panel, st);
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

    private void drawPinnedMaterialSlot(float availW, boolean horizontal) {
        String mat = CurrentMaterial.get();
        ImGuiContextManager.ensureText(mat);
        visibleControlIds.add("material.bar");
        float barH = 18f;
        float patBtnW = horizontal ? 86f : Math.max(76f, availW - 21f);
        String editedMat = ImGuiWidgets.editablePatternBar("##mat_bar", mat, patBtnW, barH);
        if (editedMat != null) {
            CurrentMaterial.set(editedMat);
        }
        ImGui.sameLine(0, 2f);
        if (iconTile("##mat_pat", GuiIconResources.icon16("palette"), barH,
            tr(EditorScreenId.PATTERN.langKey), null, isScreenOpen(EditorScreenId.PATTERN.id))) {
            openScreen(EditorScreenId.PATTERN.id);
        }
    }

    private void drawCategoriesBlock(float availW, boolean horizontal, EditorState st) {
        toolsetLauncher.draw(workspaceLayout, availW, horizontal, st, visibleControlIds,
            this::executeToolCatalogItem, this::saveWorkspaceLayout);
    }

    private void drawDynamicShortcutsBlock(float availW, boolean horizontal, EditorState st) {
        List<ShortcutItem> list = workspaceLayout.shortcuts();
        float tileSz = horizontal ? 18f : 19f;
        float gap = 2f;
        int perRow = horizontal ? Integer.MAX_VALUE : Math.max(4, (int) Math.floor((availW + gap) / (tileSz + gap)));
        for (int i = 0; i < list.size(); i++) {
            ShortcutItem sc = list.get(i);
            if (horizontal ? (i > 0) : (i % perRow != 0)) {
                ImGui.sameLine(0, gap);
            }
            ToolItem toolMatch = sc.kind() == ShortcutKind.TOOL ? LeftToolCatalog.find(sc.target()) : null;
            String icName = toolMatch != null ? toolMatch.iconName() : (sc.kind() == ShortcutKind.COMMAND ? "command" : "pin");
            if (iconTile("##sc_" + i, GuiIconResources.icon16(icName), tileSz,
                toolMatch != null ? ImGuiToolsetLauncher.toolTitle(toolMatch) : sc.label(),
                toolMatch != null ? toolMatch.commandHint() : sc.target(), toolMatch != null && LeftToolCatalog.isItemActive(toolMatch, st))) {
                executeShortcut(sc, st);
            }
            if (ImGuiFit.beginPopupContextItem("ctx_sc_" + i)) {
                if (ImGui.menuItem(tr("gui.layout.move_prev"))) {
                    workspaceLayout.moveShortcut(i, -1);
                    saveWorkspaceLayout();
                }
                if (ImGui.menuItem(tr("gui.layout.move_next"))) {
                    workspaceLayout.moveShortcut(i, 1);
                    saveWorkspaceLayout();
                }
                if (ImGui.menuItem(tr("gui.layout.unpin"))) {
                    workspaceLayout.removeShortcutByTarget(sc.target());
                    saveWorkspaceLayout();
                }
                ImGuiFit.endPopup();
            }
        }
        int totalCount = list.size();
        if (horizontal ? (totalCount > 0) : (totalCount % perRow != 0)) {
            ImGui.sameLine(0, gap);
        }
        if (iconTile("##sc_add_btn", GuiIconResources.icon16("plus"), tileSz,
            tr("gui.layout.add_shortcut"), null, false)) {
            ImGui.openPopup("##BPShortcutAddPopup");
        }
        if (ImGuiFit.beginPopup("##BPShortcutAddPopup")) {
            ImGui.setNextItemWidth(100f);
            ImGui.inputTextWithHint("##sc_lbl", tr("gui.layout.shortcut_label_hint"), shortcutLabelInput);
            ImGui.setNextItemWidth(140f);
            ImGui.inputTextWithHint("##sc_cmd", txt("/bp ..."), shortcutCmdInput);
            if (smallButton(tr("gui.common.add") + "##sc_add_confirm")) {
                String cmd = shortcutCmdInput.get().trim();
                if (!cmd.isEmpty()) {
                    String lbl = shortcutLabelInput.get().trim();
                    if (lbl.isEmpty()) lbl = cmd;
                    workspaceLayout.addShortcut(new ShortcutItem("cmd:" + cmd, lbl, ShortcutKind.COMMAND, cmd));
                    saveWorkspaceLayout();
                    shortcutLabelInput.set("");
                    shortcutCmdInput.set("/bp ");
                    ImGui.closeCurrentPopup();
                }
            }
            ImGuiFit.endPopup();
        }
    }

    private void executeToolCatalogItem(ToolItem item, EditorState st) {
        if (item == null) return;
        switch (item.kind()) {
            case TOOL_ACTION -> invokeAction(item.target());
            case SECTION -> {
                EditorScreenId sid = EditorScreenId.find(item.target());
                if (sid != null) openSection(sid);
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

    private void drawStatusBar(ImGuiLayoutState.Rect r, EditorState st) {
        ImGui.setNextWindowPos(r.x(), r.y(), ImGuiCond.Always);
        ImGui.setNextWindowSize(r.width(), r.height(), ImGuiCond.Always);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.STATUS_BAR_BG)));
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowPadding, 5f, 2f);
        if (ImGui.begin("##BPStatusBar", flags)) {
            ImDrawList dl = ImGui.getWindowDrawList();
            float textH = ImGui.getTextLineHeight();
            float cy = r.y() + (float) Math.floor((r.height() - textH) * 0.5f);
            float iy = r.y() + (r.height() - STATUS_ICON) * 0.5f;
            float curX = r.x() + 5f;

            // Left: what is being done. The tool and its radius, the selection, then the last command
            if (st != null && st.entityWorkspace) {
                ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("armor_stand"), curX, iy, STATUS_ICON, STATUS_ICON,
                    EditorStyle.get(EditorStyle.Token.TEXT));
                curX += STATUS_ICON + 2f;
                String doing = txt(st.entityPlacing ? tr("gui.entity.workspace.status_place", ImGuiEntityPanels.kindName(st.displayKind))
                    : tr("gui.entity.workspace.status_pick"));
                dl.addText(curX, cy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), doing);
                curX += ImGui.calcTextSize(doing).x + 8f;
            } else if (st != null && st.activeTool != null && !st.activeTool.isBlank()) {
                String toolIcon = "left_brush".equals(st.activeTool) ? "brush"
                    : ("shape".equals(st.activeTool) ? "shapes" : "tools");
                ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16(toolIcon), curX, iy, STATUS_ICON, STATUS_ICON,
                    EditorStyle.get(EditorStyle.Token.TEXT));
                curX += STATUS_ICON + 2f;
                if ("left_brush".equals(st.activeTool) || "shape".equals(st.activeTool)) {
                    String radStr = txt(String.valueOf("shape".equals(st.activeTool) ? st.shapePreviewRadius : st.brushRadius));
                    dl.addText(curX, cy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), radStr);
                    curX += ImGui.calcTextSize(radStr).x + 8f;
                }
            }

            String selDim = "-";
            if (st != null && st.selectionPos1 != null && st.selectionPos2 != null) {
                BlockPos p1 = st.selectionPos1;
                BlockPos p2 = st.selectionPos2;
                int sw = Math.abs(p2.getX() - p1.getX()) + 1;
                int sh = Math.abs(p2.getY() - p1.getY()) + 1;
                int sd = Math.abs(p2.getZ() - p1.getZ()) + 1;
                long vol = (long) sw * sh * sd;
                selDim = sw + "\u00d7" + sh + "\u00d7" + sd + " (" + LargeNumberFormatter.format(vol) + ")";
            }
            int selColor = (st != null && st.hasSelection)
                ? EditorStyle.get(EditorStyle.Token.TEXT)
                : EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("selection"), curX, iy, STATUS_ICON, STATUS_ICON, selColor);
            curX += STATUS_ICON + 2f;
            String sTxt = txt(selDim);
            dl.addText(curX, cy, ImGuiThemeBridge.abgr(selColor), sTxt);
            curX += ImGui.calcTextSize(sTxt).x + 8f;

            // Right: the material, the place, and the frame rate when it is asked for
            String posText = "0, 0, 0";
            if (this.client != null && this.client.player != null) {
                BlockPos bp = this.client.player.getBlockPos();
                posText = bp.getX() + ", " + bp.getY() + ", " + bp.getZ();
            }
            int fps = this.client != null ? this.client.getCurrentFps() : 60;
            int fpsColor = fps >= 45 ? EditorStyle.get(EditorStyle.Token.TEXT_MUTED)
                : (fps >= 25 ? EditorStyle.semanticWarningText() : EditorStyle.semanticDangerText());
            String fpsTxt = txt(String.valueOf(fps));
            String posTxt = txt(posText);
            // the place keeps one width, so that walking does not shift what stands beside it
            float posW = Math.max(ImGui.calcTextSize("-00000, -00, -00000").x, ImGui.calcTextSize(posTxt).x);
            boolean showFps = st != null && st.showFps;
            float rightWidth = 20f + STATUS_ICON + 2f + posW + (showFps ? 8f + STATUS_ICON + 2f + ImGui.calcTextSize(fpsTxt).x : 0f);
            float rightStart = Math.max(curX + 8f, r.width() - rightWidth - 6f);

            // Large-ghost simplification notice pill (§7)
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostStats.isSimplifiedActive()
                && rightStart - curX >= 110f) {
                String simpStr = txt(tr("gui.status.ghost_simplified",
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostStats.simplifiedBlocks(),
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostStats.simplifiedThreshold()));
                float simpW = Math.min(200f, ImGui.calcTextSize(simpStr).x + 12f);
                if (rightStart - curX >= simpW + 8f) {
                    dl.addRectFilled(curX, r.y() + 2f, curX + simpW, r.y() + r.height() - 2f,
                        ImGuiThemeBridge.abgr(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic.WARNING_BG), 2.5f);
                    dl.pushClipRect(curX + 4f, r.y() + 2f, curX + simpW - 4f, r.y() + r.height() - 2f, true);
                    dl.addText(curX + 6f, cy,
                        ImGuiThemeBridge.abgr(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic.WARNING_TEXT), simpStr);
                    dl.popClipRect();
                    curX += simpW + 8f;
                }
            }

            // Last executed /bp command pill (clickable to copy, Principle 3 & spec §9.6)
            String lastCmd = (st != null && st.showCommandInStatusBar) ? GuiEditorPackets.lastExecutedCommand() : "";
            if (!lastCmd.isEmpty() && rightStart - curX >= 90f) {
                // all of it when the bar has room (within its share of the bar), else its first words
                String cmdDisp = ImGuiWidgets.firstLine(txt(lastCmd), Math.min(rightStart - curX - 20f, 160f));
                float pillW = ImGui.calcTextSize(cmdDisp).x + 12f;
                ImGui.setCursorScreenPos(curX, r.y() + 2f);
                if (ImGui.invisibleButton("##sb_last_cmd", pillW, Math.max(14f, r.height() - 4f))) {
                    if (this.client != null && this.client.keyboard != null) {
                        this.client.keyboard.setClipboard(lastCmd);
                    }
                    st.showToast(tr("gui.toast.copied", lastCmd), false);
                }
                boolean cmdHov = ImGui.isItemHovered();
                if (cmdHov) {
                    ImGuiWidgets.tooltip(lastCmd, tr("gui.status.cmd_copy_tip"));
                }
                int pillBg = EditorStyle.get(cmdHov ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.ACTIVITY_BAR);
                dl.addRectFilled(curX, r.y() + 2f, curX + pillW, r.y() + r.height() - 2f, ImGuiThemeBridge.abgr(pillBg), 2.5f);
                dl.addText(curX + 6f, cy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), cmdDisp);
                curX += pillW + 8f;
            }

            // Middle: what the mouse does, fixed to the middle of the window so that it never moves while editing
            Action[] guide = {Action.USE, Action.LOOK, Action.PAN, Action.ZOOM};
            for (int shown = guide.length; shown >= 2; shown -= 2) {
                float total = 0f;
                for (int i = 0; i < shown; i++) total += mouseGuide(dl, st, guide[i], 0f, 0f, 0f, false);
                float gx = r.x() + (float) Math.floor((r.width() - total) * 0.5f);
                if (gx < curX + 8f || gx + total > rightStart - 8f) continue;
                for (int i = 0; i < shown; i++) gx += mouseGuide(dl, st, guide[i], gx, iy, cy, true);
                break;
            }

            float rx = rightStart;
            ImGui.setCursorScreenPos(rx, iy);
            if (ImGui.invisibleButton("##sb_mat_item", 14f, 14f)) {
                openScreen(EditorScreenId.PATTERN.id);
            }
            if (ImGui.isItemHovered()) {
                ImGuiWidgets.tooltip(CurrentMaterial.get(), tr("gui.material.editor_tip"));
            }
            ImGuiMinecraftOverlay.submitBlock(CurrentMaterial.get(), rx, iy, 14f);
            rx += 20f;
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("pin"), rx, iy, STATUS_ICON, STATUS_ICON, EditorStyle.get(EditorStyle.Token.TEXT));
            rx += STATUS_ICON + 2f;
            dl.addText(rx, cy, ImGuiThemeBridge.abgr(EditorStyle.get(EditorStyle.Token.TEXT)), posTxt);
            rx += posW + 8f;
            if (showFps) {
                ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16("fps"), rx, iy, STATUS_ICON, STATUS_ICON, fpsColor);
                rx += STATUS_ICON + 2f;
                dl.addText(rx, cy, ImGuiThemeBridge.abgr(fpsColor), fpsTxt);
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
    }

    /** The box of an icon in the status bar. */
    private static final float STATUS_ICON = 18f;

    /** One mouse action with the button and keys it is on; returns the width it takes, drawn or only measured. */
    private static float mouseGuide(ImDrawList dl, EditorState st, Action action, float x, float iy, float cy, boolean draw) {
        int chord = ViewportBindings.get(st.mouseScheme, st.viewportBindings, action);
        String keys = ((chord & 8) != 0 ? "Ctrl+" : "") + ((chord & 16) != 0 ? "Alt+" : "") + ((chord & 4) != 0 ? "Shift+" : "");
        String label = tr(action.langKey);
        float keysW = ImGui.calcTextSize(keys).x;
        if (draw) {
            String icon = switch (chord & 3) {
                case 0 -> "mouse_left";
                case 1 -> "mouse_right";
                case 2 -> "mouse_middle";
                default -> "mouse_wheel";
            };
            int muted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            dl.addText(x, cy, ImGuiThemeBridge.abgr(muted), keys);
            ImGuiWidgets.drawIcon(dl, GuiIconResources.icon16(icon), x + keysW, iy, STATUS_ICON, STATUS_ICON, muted);
            dl.addText(x + keysW + STATUS_ICON + 2f, cy, ImGuiThemeBridge.abgr(muted), label);
        }
        return keysW + STATUS_ICON + 2f + ImGui.calcTextSize(label).x + 8f;
    }

    private void drawOverlays(EditorState st) {
        if (windowManager.activePopup() != null) {
            drawActivePopup(windowManager.activePopup(), st);
        }
        if (windowManager.activeModal() != null && !(overlayPanels.editingWorkspace
                && windowManager.activeModal() == EditorScreenId.SETTINGS)) {
            drawActiveModal(windowManager.activeModal(), st);
        }
        for (ImGuiWindowManager.WindowRect w : windowManager.windowsSnapshot()) {
            drawIndependentWindow(w, st);
        }
        if (shouldShowOnboarding(st)) {
            overlayPanels.drawOnboardingCard(st, this.width, this.height, this::applyAxiomProfile);
        }
    }

    private void drawActivePopup(EditorScreenId id, EditorState st) {
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 4.0f);
        if (id == EditorScreenId.COMMAND_PALETTE) {
            float pw = Math.min(440f, Math.max(240f, this.width - 24f));
            float ph = Math.min(300f, Math.max(160f, this.height - 48f));
            float px = (this.width - pw) * 0.5f;
            float py = 32f;
            ImGui.setNextWindowPos(px, py, ImGuiCond.Always);
            ImGui.setNextWindowSize(pw, ph, ImGuiCond.Always);
            int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
                | ImGuiWindowFlags.NoSavedSettings;
            if (ImGui.begin("##BPCommandPalette", flags)) {
                ImVec2 wp = ImGui.getWindowPos();
                ImVec2 ws = ImGui.getWindowSize();
                windowManager.recordOverlayBounds(id, "popup.command_palette", (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y);
                if (paletteFocusPending) {
                    ImGui.setKeyboardFocusHere();
                    paletteFocusPending = false;
                }
                visibleControlIds.add("palette.input");
                controlTexts.put("palette.input", paletteSearch.get());
                ImGui.setNextItemWidth(pw - 16f);
                ImGui.inputTextWithHint("##pal_in_" + paletteInputEpoch,
                    tr("gui.palette.search_hint"), paletteSearch);
                String q = paletteSearch.get();
                if (q.startsWith("/")) {
                    CommandAssist.Hint hint = CommandAssist.of(q);
                    if (hint != null) {
                        lastCommandError = hint.error() == null ? "" : hint.error();
                        lastCommandHint = hint.next() + (hint.rest().isEmpty() ? "" : " " + hint.rest());
                        controlTexts.put("palette.error", lastCommandError);
                        controlTexts.put("palette.hint", lastCommandHint);
                        if (!lastCommandError.isEmpty()) ImGuiWidgets.colored(1f, 0.45f, 0.45f, 1f, txt(lastCommandError));
                        if (!lastCommandHint.isEmpty()) ImGuiWidgets.note(txt(lastCommandHint));
                        if (!hint.choices().isEmpty()) {
                            visibleControlIds.add("palette.completion");
                            for (String c : hint.choices().keySet()) {
                                if (smallButton(txt(c))) {
                                    setControlText("palette.input", "/bp " + c + " ");
                                }
                            }
                        }
                    }
                } else {
                    List<PaletteEntry> hits = PaletteCatalog.search(PaletteCatalog.entries(this), q, null, 12);
                    for (int i = 0; i < hits.size(); i++) {
                        PaletteEntry e = hits.get(i);
                        visibleControlIds.add("palette.row." + e.id());
                        String reqNode = ClientPermissionStore.requiredNodeForPaletteEntry(e);
                        boolean locked = !ClientPermissionStore.has(reqNode);
                        String displayLabel = locked ? e.label() + " (" + reqNode + ")" : e.label();
                        if (locked) {
                            long lockGlId = ImGuiWidgets.iconGlId(GuiIconResources.LOCK);
                            if (lockGlId > 0L) {
                                ImGui.image(lockGlId, 12f, 12f);
                                ImGui.sameLine(0, 4f);
                            }
                            float[] muted = ImGuiWidgets.argbFloats(EditorStyle.get(EditorStyle.Token.TEXT_MUTED));
                            ImGui.pushStyleColor(ImGuiCol.Text, muted[0], muted[1], muted[2], muted[3]);
                        }
                        boolean clicked = ImGui.selectable(txt(displayLabel) + "##" + e.id(), i == paletteSelectedIdx);
                        if (locked) {
                            ImGui.popStyleColor();
                        }
                        if (clicked) {
                            if (locked) {
                                ClientPermissionStore.notifyDenied(reqNode);
                            } else {
                                executePaletteEntry(e);
                            }
                            break;
                        }
                    }
                }
            }
            ImGuiFit.end();
        } else {
            float pw = id == EditorScreenId.PICKER
                ? Math.min(540f, Math.max(300f, this.width - 32f))
                : Math.min(340f, Math.max(220f, this.width - 24f));
            float ph = id == EditorScreenId.PICKER
                ? Math.min(340f, Math.max(200f, this.height - 56f))
                : Math.min(240f, Math.max(140f, this.height - 64f));
            float px = windowManager.popupAnchorX() >= 0 ? windowManager.popupAnchorX() : (this.width - pw) * 0.5f;
            float py = windowManager.popupAnchorY() >= 0 ? windowManager.popupAnchorY() : 64f;
            px = Math.max(8f, Math.min(px, this.width - pw - 8f));
            py = Math.max(8f, Math.min(py, this.height - ph - 8f));
            ImGui.setNextWindowPos(px, py, ImGuiCond.Always);
            if (ImGuiWindowManager.fitsContent(id)) {
                ImGui.setNextWindowSizeConstraints(pw, 0f, pw, ph);
                ImGui.setNextWindowSize(pw, 0f, ImGuiCond.Always);
            } else {
                ImGui.setNextWindowSize(pw, ph, ImGuiCond.Always);
            }
            String popupTitle = (id == EditorScreenId.PICKER && overlayPanels.isBiomePickerMode())
                ? tr("gui.biome.select") : tr(id.langKey);
            if (ImGui.begin(popupTitle + "##popup_" + id.id, ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse)) {
                ImVec2 wp = ImGui.getWindowPos();
                ImVec2 ws = ImGui.getWindowSize();
                windowManager.recordOverlayBounds(id, "popup." + id.id, (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y);
                overlayPanels.drawOverlayContent(id, st, activeSectionPopupTarget, visibleControlIds,
                    this::invokeAction, windowManager::closePopup, windowManager::closeModal);
            }
            ImGuiFit.end();
        }
        ImGui.popStyleVar();
    }

    private void drawActiveModal(EditorScreenId id, EditorState st) {
        ImGui.setNextWindowPos(0, 0, ImGuiCond.Always);
        ImGui.setNextWindowSize(this.width, this.height, ImGuiCond.Always);
        int bgFlags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.NoScrollbar | ImGuiWindowFlags.NoSavedSettings | ImGuiWindowFlags.NoBringToFrontOnFocus;
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0, 0, 0, 120);
        if (ImGui.begin("##BPModalDim", bgFlags)) {
        }
        ImGuiFit.end();
        ImGui.popStyleColor();

        float mw = Math.min(640f, Math.max(260f, this.width - 32f));
        float mh = Math.min(440f, Math.max(200f, this.height - 48f));
        boolean fills = !ImGuiWindowManager.fitsContent(id);
        if (!fills) mw = Math.min(mw, 340f);
        ImGui.setNextWindowPos(this.width * 0.5f, this.height * 0.5f, ImGuiCond.Always, 0.5f, 0.5f);
        ImGui.setNextWindowSizeConstraints(mw, 0f, mw, mh);
        ImGui.setNextWindowSize(mw, fills ? mh : 0f, ImGuiCond.Always);
        ImBoolean open = new ImBoolean(true);
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 4.0f);
        if (ImGui.begin(tr(id.langKey) + "##modal_" + id.id, open, ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse)) {
            ImVec2 wp = ImGui.getWindowPos();
            ImVec2 ws = ImGui.getWindowSize();
            windowManager.recordOverlayBounds(id, "modal." + id.id, (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y);
            if (id == EditorScreenId.SETTINGS) {
                controlTexts.put("settings.active_category", settingsCategory);
                settingsCategory = overlayPanels.settings.draw(st, settingsCategory, new ImGuiSettingsPanel.Host(sectionOpenAsPopup,
                    val -> sectionOpenAsPopup = val, workspaceLayout, layout -> workspaceLayout = layout,
                    this::saveWorkspaceLayout, this::applyCompactWorkspace, windowManager::closeModal));
            } else {
                overlayPanels.drawOverlayContent(id, st, activeSectionPopupTarget, visibleControlIds,
                    this::invokeAction, windowManager::closePopup, windowManager::closeModal);
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
        if (!open.get()) {
            windowManager.closeModal();
        }
    }

    private void drawIndependentWindow(ImGuiWindowManager.WindowRect w, EditorState st) {
        if (w.repositionRequested) {
            ImGui.setNextWindowPos(Math.max(0f, Math.min(w.x, width - w.width)),
                Math.max(0f, Math.min(w.y, height - w.height)), ImGuiCond.Always);
            ImGui.setNextWindowSize(w.width, w.height, ImGuiCond.Always);
            w.repositionRequested = false;
        }
        boolean fits = ImGuiWindowManager.fitsContent(w.id);
        if (fits) ImGui.setNextWindowSize(w.width, 0f, ImGuiCond.Always);   // its width is the user's, its height follows what it holds
        ImGui.setNextWindowSizeConstraints(Math.min(160, width), fits ? 0f : Math.min(120, height), width, Math.max(1f, height - 48f));
        ImBoolean open = new ImBoolean(true);
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 4.0f);
        boolean expanded = ImGui.begin(tr(w.id.langKey) + "##win_" + w.id.id, open);
        if (ImGui.isWindowFocused()) windowManager.markFocused(w.id);
        ImVec2 wp = ImGui.getWindowPos();
        ImVec2 ws = ImGui.getWindowSize();
        w.x = wp.x;
        w.y = wp.y;
        windowManager.recordOverlayBounds(w.id, "window." + w.id.id, (int) wp.x, (int) wp.y, (int) ws.x, (int) ws.y);
        if (expanded) {
            w.width = ws.x;
            w.height = ws.y;
            overlayPanels.drawOverlayContent(w.id, st, activeSectionPopupTarget, visibleControlIds,
                this::invokeAction, windowManager::closePopup, windowManager::closeModal);
        }
        windowManager.rememberBounds(w.id, w.x, w.y, w.width, w.height);
        ImGuiFit.end();
        ImGui.popStyleVar();
        if (!open.get()) {
            windowManager.close(w.id);
        }
    }

    private void drawToasts(ImGuiLayoutState.Rect viewport) {
        ToastNotificationManager mgr = ToastNotificationManager.getInstance();
        var toasts = mgr.getSnapshot();
        if (toasts.isEmpty()) return;
        // inside the viewport, its right edge fixed, so a long message grows to the left and down, never over the dock
        float wrap = Math.max(80f, Math.min(240f, viewport.width() - 24f));
        ImGui.setNextWindowPos(viewport.x() + viewport.width() - 8f, Math.max(36f, viewport.y() + 8f), ImGuiCond.Always, 1f, 0f);
        int flags = ImGuiWindowFlags.NoTitleBar | ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove
            | ImGuiWindowFlags.AlwaysAutoResize | ImGuiWindowFlags.NoInputs | ImGuiWindowFlags.NoSavedSettings;
        ImGui.pushStyleVar(imgui.flag.ImGuiStyleVar.WindowRounding, 4.0f);
        if (ImGui.begin("##BPToasts", flags)) {
            for (var t : toasts) {
                ImGui.textUnformatted(ImGuiWidgets.wrapped(txt(t.message()), wrap));
            }
        }
        ImGuiFit.end();
        ImGui.popStyleVar();
    }

    private void openSection(EditorScreenId sectionId) {
        if (sectionId == EditorScreenId.MASK) {
            openScreen(EditorScreenId.MASK_BUILDER.id);
            return;
        }
        if (sectionOpenAsPopup) {
            activeSectionPopupTarget = sectionId;
            windowManager.openPopup(EditorScreenId.SECTION_POPUP);
        } else {
            EditorState.get().setEntityWorkspace(false);
            if (sectionId == EditorScreenId.OPERATIONS) dockSection = sectionId;
            layoutState.setLeftCollapsed(false, this.width);
        }
    }

    private void executePaletteEntry(PaletteEntry entry) {
        if (entry == null) {
            windowManager.closePopup();
            return;
        }
        String reqNode = ClientPermissionStore.requiredNodeForPaletteEntry(entry);
        if (!ClientPermissionStore.has(reqNode)) {
            ClientPermissionStore.notifyDenied(reqNode);
            windowManager.closePopup();
            return;
        }
        if (entry.id() != null && entry.id().startsWith("section:")) {
            windowManager.closePopup();
            openSection(EditorScreenId.OPERATIONS);
            return;
        }
        if (entry.run() != null) {
            windowManager.closePopup();
            entry.run().run();
            return;
        }
        if (entry.command() != null) {
            if (entry.command().endsWith(" ")) {
                setControlText("palette.input", entry.command());
                return;
            }
            windowManager.closePopup();
            MainScreenCommandRouter.sendPaletteCommand(this.client, entry.command());
        } else {
            windowManager.closePopup();
        }
    }

    // ── GLFW Input Routing ──

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        super.mouseMoved(mouseX, mouseY);
    }

    private boolean isPointOverUiOverlay(double mx, double my) {
        return isPointOverFloatingUi(mx, my) || !getViewportBounds().contains(mx, my);
    }

    private boolean isPointOverFloatingUi(double mx, double my) {
        if (overlayPanels.editingWorkspace || windowManager.activeModal() != null || shouldShowOnboarding(EditorState.get())) {
            return true;
        }
        if (windowManager.activePopup() != null && isPointInOverlay(windowManager.activePopup(), mx, my)) {
            return true;
        }
        for (RegionSnapshot snap : windowManager.overlaySnapshots()) {
            if (snap.visible() && mx >= snap.x() && mx < snap.x() + snap.width()
                && my >= snap.y() && my < snap.y() + snap.height()) {
                return true;
            }
        }
        RegionSnapshot tut = overlayPanels.lastTutorialSnapshot();
        if (tut != null && tut.visible() && mx >= tut.x() && mx < tut.x() + tut.width()
            && my >= tut.y() && my < tut.y() + tut.height()) {
            return true;
        }
        if (lastVpSelBarRect != null && mx >= lastVpSelBarRect[0] && mx < lastVpSelBarRect[0] + lastVpSelBarRect[2]
            && my >= lastVpSelBarRect[1] && my < lastVpSelBarRect[1] + lastVpSelBarRect[3]) {
            return true;
        }
        if (floatingBlockRects != null) {
            for (var rect : floatingBlockRects) if (rect.contains(mx, my)) return true;
        }
        return imguiAnyPopupOpen;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (EditorState.get().closeKeyMode == CloseKeyMode.OPEN && GuiEventHandler.matchesOpenMouse(button)
                && !overlayPanels.isCapturingKeybind() && !isTextInputActive()) {
            close();
            return true;
        }
        HeldKeys.onMouseButton();

        if (button == 0 && lastLayout != null && !isPointOverFloatingUi(mouseX, mouseY)
                && mouseY >= lastLayout.leftDock().y()
                && mouseY < lastLayout.leftDock().y() + lastLayout.leftDock().height()) {
            int lx = lastLayout.leftDock().x() + lastLayout.leftDock().width();
            int rx = lastLayout.rightDock().x();
            if (lastLayout.leftDock().width() > 0 && Math.abs(mouseX - lx) <= 4) {
                draggingLeftSplitter = true;
                ImGuiInputBridge.onMouseMove(mouseX, mouseY);
                return true;
            }
            if (lastLayout.rightDock().width() > 0 && Math.abs(mouseX - rx) <= 4) {
                draggingRightSplitter = true;
                ImGuiInputBridge.onMouseMove(mouseX, mouseY);
                return true;
            }
        }

        // a list opened from inside the popup may reach past its edge: a click there is not one outside
        if (windowManager.activePopup() != null && !imguiAnyPopupOpen && !isPointInOverlay(windowManager.activePopup(), mouseX, mouseY)) {
            windowManager.closePopup();
            consumeNextPopupOutsideClick = true;
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            ImGuiInputBridge.onMouseButton(button, true);
            return true;
        }

        if (isPointOverUiOverlay(mouseX, mouseY)) {
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            ImGuiInputBridge.onMouseButton(button, true);
            return true;
        }

        if (viewportMouseCaptured) return true;
        viewportMouseCaptured = true;
        viewportButton = button;
        pressX = mouseX;
        pressY = mouseY;
        movedDuringGesture = false;
        EditorState st = EditorState.get();
        int chord = ViewportBindings.chord(button, hasShiftDown(), hasControlDown(), hasAltDown());
        viewportGesture = button < 3 ? ViewportBindings.drag(st.mouseScheme, st.viewportBindings, chord) : null;
        pickOnRelease = button < 3 && ViewportBindings.get(st.mouseScheme, st.viewportBindings, Action.PICK) == chord;
        if (guiStateManager != null) {
            guiStateManager.lastMouseX = mouseX;
            guiStateManager.lastMouseY = mouseY;
        }
        ViewportRaycastManager.update(this.client, mouseX, mouseY, this.width, this.height, getViewportBounds());
        if (inputDispatcher != null) {
            if (viewportGesture == Action.USE) inputDispatcher.handleMouseClick(mouseX, mouseY, 0, List.of());
            else if (button == 1 && (dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.isGrabbing()
                    || dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.isGrabbing())) {
                inputDispatcher.handleMouseClick(mouseX, mouseY, 1, List.of());
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (draggingLeftSplitter && lastLayout != null) {
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            setLeftDockWidth((int) Math.round(SliderRest.rest(mouseX - lastLayout.leftRail().width(), dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState.DEFAULT_LEFT_WIDTH)));
            return true;
        }
        if (draggingRightSplitter && lastLayout != null) {
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            setRightDockWidth((int) Math.round(SliderRest.rest(lastLayout.rightRail().x() - mouseX, dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiLayoutState.DEFAULT_RIGHT_WIDTH)));
            return true;
        }
        if (consumeNextPopupOutsideClick) {
            ImGuiInputBridge.onMouseMove(mouseX, mouseY);
            return true;
        }
        if (viewportMouseCaptured) {
            if (button != viewportButton || inputDispatcher == null) return true;
            if (Math.hypot(mouseX - pressX, mouseY - pressY) >= 3) movedDuringGesture = true;
            if (pickOnRelease && !movedDuringGesture) return true;
            if (viewportGesture == Action.USE) {
                inputDispatcher.handleMouseDrag(mouseX, mouseY, 0, List.of());
            } else if (viewportGesture != null) {
                inputDispatcher.dragCamera(viewportGesture, mouseX, mouseY);
            }
            return true;
        }
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        if (ImGuiInputBridge.wantsCaptureMouse()) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && (draggingLeftSplitter || draggingRightSplitter)) {
            draggingLeftSplitter = false;
            draggingRightSplitter = false;
            return true;
        }
        if (viewportMouseCaptured) {
            if (button != viewportButton) {
                ImGuiInputBridge.onMouseButton(button, false);
                return true;
            }
            viewportMouseCaptured = false;
            EditorCameraManager.endOrbit();
            if (viewportGesture == Action.USE && inputDispatcher != null) {
                inputDispatcher.handleMouseRelease(mouseX, mouseY, 0, List.of());
            } else if (pickOnRelease && !movedDuringGesture && Math.hypot(mouseX - pressX, mouseY - pressY) < 3
                    && client != null && client.world != null) {
                ViewportRaycastManager.update(client, mouseX, mouseY, width, height, getViewportBounds());
                var pos = ViewportRaycastManager.getTargetBlockPos();
                if (pos != null) CurrentMaterial.set(net.minecraft.registry.Registries.BLOCK.getId(
                    client.world.getBlockState(pos).getBlock()).toString());
            }
            return true;
        }
        ImGuiInputBridge.onMouseMove(mouseX, mouseY);
        ImGuiInputBridge.onMouseButton(button, false);
        if (consumeNextPopupOutsideClick) {
            consumeNextPopupOutsideClick = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double hAmount, double vAmount) {
        if (isPointOverUiOverlay(mouseX, mouseY)) {
            ImGuiInputBridge.onMouseScroll(hAmount, vAmount);
            return true;
        }
        if (inputDispatcher != null) {
            return inputDispatcher.handleMouseScroll(mouseX, mouseY, vAmount, List.of());
        }
        return super.mouseScrolled(mouseX, mouseY, hAmount, vAmount);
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
        viewportMouseCaptured = false;
        imguiAnyPopupOpen = false;
        try {
            windowManager.saveSessionWindows();
            ImGuiContextManager.closeWorkspaceSurface();
            workspacePreview.dispose();
            rightPanels.dispose();
            ViewportRaycastManager.clear();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.clear();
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

    private boolean isPointInOverlay(EditorScreenId id, double x, double y) {
        for (RegionSnapshot snap : windowManager.overlaySnapshots()) {
            if (snap.id().endsWith(id.id)) {
                return x >= snap.x() && x < snap.x() + snap.width() && y >= snap.y() && y < snap.y() + snap.height();
            }
        }
        return false;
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
        if ("workspace_layout".equalsIgnoreCase(screenId)) {
            overlayPanels.editingWorkspace = true;
            return true;
        }
        if ("workspace.entities".equals(screenId)) {
            EditorState.get().setEntityWorkspace(true);
            setLeftCollapsed(false);
            return true;
        }
        if ("tutorial".equalsIgnoreCase(screenId)) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager.openPartList();
            return true;
        }
        if (screenId != null && (screenId.toLowerCase(Locale.ROOT).startsWith("tutorial.")
                || screenId.toLowerCase(Locale.ROOT).startsWith("tutorial:"))) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager.startPart(screenId.substring(9));
            return true;
        }
        EditorScreenId id = EditorScreenId.find(screenId);
        if (id == null) return false;
        switch (id.presentation) {
            case TOOL -> {
                QuickToolRegistry.toggle(id.id, EditorState.get());
                layoutState.setLeftCollapsed(false, this.width);
                return true;
            }
            case SECTION -> {
                openSection(id);
                return true;
            }
            case RIGHT_PANEL -> {
                if (id.rightGroup != null) activeRightGroup = id.rightGroup;
                activeRightPanel = id;
                revealActivityPanel();
                return true;
            }
            case POPUP -> {
                if (id == EditorScreenId.COMMAND_PALETTE) {
                    paletteFocusPending = true;
                    paletteInputEpoch++;
                } else if (id == EditorScreenId.PICKER) {
                    overlayPanels.setPickerModeBrush();
                }
                windowManager.openPopup(id);
                return true;
            }
            case MODAL -> {
                if (id == EditorScreenId.MASK_BUILDER) overlayPanels.openMaskBuilder("mask_builder.brush".equalsIgnoreCase(screenId));
                windowManager.openModal(id);
                return true;
            }
            case WINDOW -> {
                if (id == EditorScreenId.BLOCK_ENTITY_EDITOR) overlayPanels.openBlockEntity(ViewportRaycastManager.getCurrentHit());
                ImGuiLayoutState.Rect vp = this.lastLayout != null
                    ? this.lastLayout.viewport()
                    : new ImGuiLayoutState.Rect(0, 32, Math.max(160, this.width), Math.max(120, this.height - 56));
                windowManager.openWindowInViewport(id, vp.x(), vp.y(), vp.width(), vp.height());
                return true;
            }
        }
        return false;
    }

    public ImGuiEntityPanels entityPanels() { return rightPanels.entities; }

    /** Picks {@code entity} and shows its values in the right dock. */
    public void openEntityEditorFor(net.minecraft.entity.Entity entity) {
        boolean picked = dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.isSelected(entity);
        if (!picked) dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.select(entity);
        openScreen(EditorScreenId.ENTITY_MANAGER.id);
    }

    private void openPaletteWithCommand(String cmd) {
        paletteSearch.set(cmd == null ? "" : cmd);
        paletteFocusPending = true;
        paletteInputEpoch++;
        windowManager.openPopup(EditorScreenId.COMMAND_PALETTE);
    }

    @Override
    public boolean closeOverlay(String screenId) {
        if ("tutorial".equalsIgnoreCase(screenId)) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager.close();
            return true;
        }
        if (screenId == null) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager.close();
            windowManager.close(null);
            return true;
        }
        EditorScreenId id = EditorScreenId.find(screenId);
        if (id == null) return false;
        windowManager.close(id);
        return true;
    }

    @Override
    public boolean isScreenOpen(String screenId) {
        if ("tutorial".equalsIgnoreCase(screenId)) {
            return dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager.isOpen();
        }
        EditorScreenId id = EditorScreenId.find(screenId);
        if (id == null) return false;
        if (id.presentation == EditorScreenId.Presentation.RIGHT_PANEL) {
            BlockId detached = BlockId.forPanel(id);
            if (detached != null && workspaceLayout.placementOf(detached) != null) return blockVisible(detached);
            return activityPanelVisible() && activeRightPanel == id;
        }
        return windowManager.isOpen(id);
    }

    @Override
    public String activeToolId() {
        return EditorState.get().activeTool == null ? "" : EditorState.get().activeTool;
    }

    @Override
    public String activeRightActivityId() {
        return activeRightGroup.name();
    }

    @Override
    public String activeRightPanelId() {
        return activeRightPanel == null ? "" : activeRightPanel.id;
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
        this.lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
    }

    @Override
    public void setRightCollapsed(boolean collapsed) {
        layoutState.setRightCollapsed(collapsed, Math.max(1, this.width));
        this.lastLayout = layoutState.compute(Math.max(1, this.width), Math.max(1, this.height));
    }

    @Override
    public boolean invokeAction(String actionId) {
        if (actionId == null || actionId.isBlank()) return false;
        EditorState st = EditorState.get();
        if ("setup.axiom".equals(actionId)) {
            applyAxiomProfile();
            return true;
        }
        if (actionId.startsWith("entity.kind.")) {
            ImGuiEntityPanels.toggleKind(st, actionId.substring("entity.kind.".length()));
            return true;
        }
        if ("inspector.pin".equals(actionId)) {
            togglePin(st);
            return true;
        }
        if ("section.close".equals(actionId)) {
            dockSection = null;
            return true;
        }
        if (overlayPanels.runAction(actionId)) return true;
        if (QuickToolRegistry.find(actionId) != null) {
            QuickToolRegistry.toggle(actionId, st);
            return true;
        }
        if ("header.toggle_left".equals(actionId)) {
            setLeftCollapsed(!isLeftCollapsed());
            return true;
        }
        if ("header.toggle_right".equals(actionId)) {
            setRightCollapsed(!isRightCollapsed());
            return true;
        }
        if ("settings.section_open.popup".equals(actionId)) {
            sectionOpenAsPopup = true;
            st.sectionOpenAsPopup = true;
            return true;
        }
        if ("settings.section_open.dock".equals(actionId)) {
            sectionOpenAsPopup = false;
            st.sectionOpenAsPopup = false;
            return true;
        }
        if (actionId.startsWith("layout.tool_options.")) {
            String rawSlot = actionId.substring("layout.tool_options.".length()).toUpperCase(Locale.ROOT);
            try {
                Slot slot = Slot.valueOf(rawSlot);
                workspaceLayout.setSlot(BlockId.TOOL_OPTIONS, slot);
                saveWorkspaceLayout();
                return true;
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }
        if (actionId.startsWith("panel.sel.mode.")) {
            String m = actionId.substring("panel.sel.mode.".length());
            QuickToolRegistry.rememberSelectionTool(switch (m) {
                case "magic" -> "magic_select";
                case "free" -> "freehand_select";
                case "lasso" -> "lasso_select";
                case "ruler" -> "ruler";
                default -> "region_select";
            });
            switch (m) {
                case "magic" -> st.activateMagicSelectTool();
                case "free" -> st.activateFreehandSelectTool();
                case "lasso" -> st.activateLassoTool();
                case "ruler" -> st.activateRulerTool();
                default -> st.activateBoxSelectTool();
            }
            return true;
        }
        if (actionId.startsWith("panel.shape.type.")) {
            String shape = actionId.substring("panel.shape.type.".length());
            st.shapePreviewType = shape;
            st.activateShapeTool(shape, CurrentMaterial.get(), st.shapePreviewRadius, st.shapePreviewHeight);
            return true;
        }
        if (actionId.startsWith("panel.line.mode.")) {
            String m = actionId.substring("panel.line.mode.".length());
            QuickToolRegistry.rememberLineMode(m);
            switch (m) {
                case "catenary" -> st.activateCatenaryTool();
                case "gradient" -> st.activateGradientTool();
                case "sweep" -> QuickToolRegistry.armBrush(st, "sweep");
                case "path" -> st.activatePathTool();
                default -> st.activateLineTool();
            }
            return true;
        }
        if ("panel.path.build".equals(actionId)) {
            if (!st.pathPoints.isEmpty()) {
                GuiEditorPackets.path(new ArrayList<>(st.pathPoints), CurrentMaterial.get(), st.pathThickness, st.pathTension);
            }
            return true;
        }
        if ("panel.world.mode.clent".equals(actionId)) {
            QuickToolRegistry.rememberBiomeClentMode(true);
            st.activateClentaminator(st.clentMode);
            return true;
        }
        if ("panel.world.mode.biome".equals(actionId)) {
            QuickToolRegistry.rememberBiomeClentMode(false);
            st.activateBiomeTool(st.biomeToolId, false);
            return true;
        }
        if (actionId.startsWith("panel.clent.mode.")) {
            st.clentMode = actionId.substring("panel.clent.mode.".length());
            st.activateClentaminator(st.clentMode);
            return true;
        }
        if ("biome.picker_open".equals(actionId)) {
            overlayPanels.setPickerModeBiome();
            windowManager.openPopup(EditorScreenId.PICKER);
            return true;
        }
        if (actionId.startsWith("picker.")
                && windowManager.activePopup() == EditorScreenId.PICKER
                && overlayPanels.isBiomePickerMode()) {
            String biomeId = actionId.substring("picker.".length());
            if (!dev.buildpali.gui.platform.fabric.v1_21_1.client.autocomplete.BiomeAutocomplete.isBiomeKnown(biomeId)) {
                return false;
            }
            st.biomeToolId = biomeId;
            st.activateBiomeTool(biomeId, false);
            windowManager.closePopup();
            return true;
        }
        if ("feature.mode.paint".equals(actionId)) {
            st.brushType = "feature";
            BrushToolLogic.armBrushPaint(st);
            return true;
        }
        if (actionId.startsWith("settings.cat.")) {
            settingsCategory = actionId.substring("settings.cat.".length());
            return true;
        }
        if ("settings.theme.preset.light".equals(actionId)) {
            EditorStyle.setPreset(EditorStyle.LIGHT);
            ImGuiThemeBridge.markDirty();
            EditorConfigPersistenceManager.autoSaveSettings();
            return true;
        }
        if ("catalog.gold_block".equals(actionId)) {
            CurrentMaterial.set("gold_block");
            return true;
        }
        if ("pattern.mode_int".equals(actionId)) {
            overlayPanels.pattern.toggleUnits();
            return true;
        }
        if ("pattern.mix".equals(actionId) || "pattern.one".equals(actionId)) {
            overlayPanels.pattern.setMixing("pattern.mix".equals(actionId));
            return true;
        }
        if ("pattern.apply".equals(actionId)) {
            overlayPanels.pattern.apply();
            return true;
        }
        if ("toolset.expand".equals(actionId)) {
            toolsetLauncher.setExpanded(true);
            return true;
        }
        if ("toolset.collapse".equals(actionId)) {
            toolsetLauncher.setExpanded(false);
            return true;
        }
        if ("toolset.toggle_expand".equals(actionId)) {
            toolsetLauncher.setExpanded(!toolsetLauncher.isExpanded());
            return true;
        }
        if (actionId.startsWith("toolset.open_folder.")) {
            String folderId = actionId.substring("toolset.open_folder.".length());
            if (workspaceLayout.toolset().findEntry(folderId) != null) {
                toolsetLauncher.openFolder(folderId);
                return true;
            }
            return false;
        }
        if ("toolset.close_folder".equals(actionId)) {
            toolsetLauncher.closeFolder();
            return true;
        }
        for (ControlDensity density : ControlDensity.values()) {
            if (!density.langKey.equals("gui." + actionId)) continue;
            EditorState.get().controlDensity = density;
            return true;
        }
        if ("toolset.reset".equals(actionId)) {
            workspaceLayout.toolset().resetDefaults();
            toolsetLauncher.closeFolder();
            toolsetLauncher.setExpanded(true);
            saveWorkspaceLayout();
            return true;
        }
        if (actionId.startsWith("toolset.promote.")) {
            String rest = actionId.substring("toolset.promote.".length());
            int sep = rest.indexOf('.');
            if (sep > 0 && sep + 1 < rest.length()) {
                String folderId = rest.substring(0, sep);
                String itemId = rest.substring(sep + 1);
                if (workspaceLayout.toolset().promoteFromFolder(folderId, itemId, 0)) {
                    if (workspaceLayout.toolset().findEntry(folderId) == null) {
                        toolsetLauncher.closeFolder();
                    }
                    saveWorkspaceLayout();
                    return true;
                }
            }
            return false;
        }
        if (actionId.startsWith("jobs.item.toggle.")) {
            String num = actionId.substring("jobs.item.toggle.".length());
            SystemCommandHelper.sendJobResumeCommand(num);
            return true;
        }
        return false;
    }

    @Override
    public boolean setControlText(String controlId, String text) {
        if ("palette.input".equals(controlId)) {
            paletteSearch.set(text == null ? "" : text);
            paletteInputEpoch++;
            paletteFocusPending = true;
            controlTexts.put(controlId, paletteSearch.get());
            refreshCommandAssistState();
            return true;
        }
        if (overlayPanels.setReplaceText(controlId, text)) return true;
        if ("catalog.search".equals(controlId)) {
            overlayPanels.pattern.search().set(text == null ? "" : text);
            return true;
        }
        if ("pattern.share".equals(controlId)) {
            return text != null && overlayPanels.pattern.setShare(text);
        }
        if ("material.input".equals(controlId)) {
            materialInput.set(text == null ? "" : text);
            CurrentMaterial.set(materialInput.get());
            return true;
        }
        return false;
    }

    private void refreshCommandAssistState() {
        String q = paletteSearch.get();
        if (q.startsWith("/")) {
            CommandAssist.Hint hint = CommandAssist.of(q);
            if (hint != null) {
                lastCommandError = hint.error() == null ? "" : hint.error();
                lastCommandHint = hint.next() + (hint.rest().isEmpty() ? "" : " " + hint.rest());
                controlTexts.put("palette.error", lastCommandError);
                controlTexts.put("palette.hint", lastCommandHint);
                if (!hint.choices().isEmpty()) {
                    visibleControlIds.add("palette.completion");
                }
            }
        } else {
            lastCommandError = "";
            lastCommandHint = "";
        }
    }

    @Override
    public String controlText(String controlId) {
        if ("palette.input".equals(controlId)) return paletteSearch.get();
        if ("palette.error".equals(controlId)) return lastCommandError;
        if ("palette.hint".equals(controlId)) return lastCommandHint;
        if ("settings.active_category".equals(controlId)) return settingsCategory;
        if (controlId != null && controlId.startsWith("entity.")) return rightPanels.entities.shown(controlId.substring("entity.".length()));
        String window = overlayPanels.valueShown(controlId);
        if (window != null) return window;
        return controlTexts.getOrDefault(controlId, "");
    }

    @Override
    public boolean isControlVisible(String controlId) {
        if (visibleControlIds.contains(controlId)) return true;
        if (controlId != null && controlId.startsWith("palette.row.")
                && windowManager.activePopup() == EditorScreenId.COMMAND_PALETTE) {
            String targetId = controlId.substring("palette.row.".length());
            for (PaletteEntry e : PaletteCatalog.search(PaletteCatalog.entries(this), paletteSearch.get(), null, 12)) {
                if (e.id().equals(targetId)) return true;
            }
            return false;
        }
        if ("palette.completion".equals(controlId) && paletteSearch.get().startsWith("/")) {
            CommandAssist.Hint h = CommandAssist.of(paletteSearch.get());
            return h != null && !h.choices().isEmpty();
        }
        return false;
    }

    @Override
    public boolean dispatchKey(int keyCode, int modifiers) {
        return dispatchKey(keyCode, 0, modifiers);
    }

    private boolean dispatchKey(int keyCode, int scanCode, int modifiers) {
        EditorState settings = EditorState.get();
        if (keyCode != GLFW.GLFW_KEY_ESCAPE && !isTextInputActive()
                && ((settings.closeKeyMode == CloseKeyMode.OPEN && GuiEventHandler.matchesOpenKey(keyCode, scanCode))
                || (settings.closeKeyMode == CloseKeyMode.CUSTOM && keyCode == settings.customCloseKey))) {
            close();
            return true;
        }
        var keys = BuildPaliKeybindingManager.get();
        // Per GS-KEY-04 / GS-KEYMAP-14: palette (Ctrl+P), key sheet (F1), and zone focus cycling (F6/Shift+F6)
        // work even while a text input has focus.
        if (keys.matches("command_palette", keyCode, modifiers)) {
            if (windowManager.activePopup() == EditorScreenId.COMMAND_PALETTE) {
                windowManager.closePopup();
            } else {
                openScreen(EditorScreenId.COMMAND_PALETTE.id);
            }
            return true;
        }
        if (keys.matches("cheat_sheet", keyCode, modifiers)) {
            if (isScreenOpen(EditorScreenId.KEYBIND_SHEET.id)) closeOverlay(EditorScreenId.KEYBIND_SHEET.id);
            else openScreen(EditorScreenId.KEYBIND_SHEET.id);
            return true;
        }
        if (keys.matches("focus_next_zone", keyCode, modifiers)) {
            focusManager.cycleZone(true);
            return true;
        }
        if (keys.matches("focus_prev_zone", keyCode, modifiers)) {
            focusManager.cycleZone(false);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_F9 && modifiers == 0 && isDevEnvironment()) {
            triggerDevReload();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.isGrabbing()) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.cancelGrab();
                return true;
            }
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.isGrabbing()) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler.cancelGrab();
                return true;
            }
            if (ImGuiWidgets.cancelPatternEdit()) return true;
            if (windowManager.activePopup() == EditorScreenId.COMMAND_PALETTE) {
                windowManager.closePopup();
                return true;
            }
            if (isTextInputActive()) return true;
            if (windowManager.handleEscape()) return true;
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager.isOpen()) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager.close();
                return true;
            }
            EditorState st = EditorState.get();
            if (st.entityPlacing) {
                st.entityPlacing = false;
                return true;
            }
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.hasSelection()) {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.deselect();
                return true;
            }
            if (st.entityWorkspace) {
                st.setEntityWorkspace(false);
                return true;
            }
            if (st.activeTool != null && !st.activeTool.isBlank()) {
                st.deactivateActiveTool();
                return true;
            }
            if (settings.closeKeyMode == null || settings.closeKeyMode == CloseKeyMode.ESCAPE
                    || (settings.closeKeyMode == CloseKeyMode.OPEN && GuiEventHandler.matchesOpenKey(keyCode, scanCode))) {
                close();
            }
            return true;
        }
        if (windowManager.activePopup() == EditorScreenId.COMMAND_PALETTE) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                String q = paletteSearch.get();
                if (q.startsWith("/")) {
                    MainScreenCommandRouter.sendPaletteCommand(this.client, q);
                    windowManager.closePopup();
                } else {
                    List<PaletteEntry> hits = PaletteCatalog.search(PaletteCatalog.entries(this), q, null, 12);
                    if (!hits.isEmpty()) {
                        executePaletteEntry(hits.get(0));
                    }
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_TAB && paletteSearch.get().startsWith("/")) {
                CommandAssist.Hint h = CommandAssist.of(paletteSearch.get());
                if (h != null && !h.choices().isEmpty()) {
                    String raw = paletteSearch.get();
                    int sp = raw.lastIndexOf(' ');
                    String prefix = sp >= 0 ? raw.substring(sp + 1).toLowerCase(Locale.ROOT) : "";
                    String match = null;
                    for (String choice : h.choices().keySet()) {
                        if (prefix.isEmpty() || choice.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                            match = choice;
                            break;
                        }
                    }
                    if (match == null) match = h.choices().keySet().iterator().next();
                    String base = sp >= 0 ? raw.substring(0, sp + 1) : "/";
                    paletteSearch.set(base + match + " ");
                    paletteInputEpoch++;
                    paletteFocusPending = true;
                    refreshCommandAssistState();
                    return true;
                }
            }
        }

        // Gate viewport shortcuts strictly on WantTextInput per GUI_SCREEN_SPEC §9.4.
        if (isTextInputActive()) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_DELETE
                && dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.hasSelection()) {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController.deleteSelected();
            return true;
        }
        if (focusManager.handleFocusShortcut(keyCode, modifiers)) {
            return true;
        }
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.input.EditorKeyActions.handle(keyCode, scanCode, modifiers);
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
