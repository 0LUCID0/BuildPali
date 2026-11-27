package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.command.BuildPaliCommandDropdownManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliDockManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockNavigationCoordinator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockSplitterHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.ChildFocusNavigator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.AiChatView;
import org.lwjgl.glfw.GLFW;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GuiRenderDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Consumer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.vlm.VlmImageAttachmentManager;
import java.nio.file.Path;
import java.util.List;

/**
 * BuildPali 메인 화면 — BaseOwoScreen 기반.
 * 단일 책임 원칙(SRP)에 따라 Framebuffer 렌더링, 스플리터 드래그, 독 네비게이션, 입력 분기, 라이프사이클을
 * 독립 전용 서브모듈로 위임합니다.
 */
@Environment(EnvType.CLIENT)
public class BuildPaliOwoMainScreen extends BaseOwoScreen<FlowLayout> {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-owo");

    public static final int TOOLBAR_H = GuiLayoutConstants.TOOLBAR_HEIGHT;
    private static boolean openSettingsOnInit = false;

    // ── 인프라 매니저 ────────────────────────────────────
    private GuiLifecycleManager lifecycleManager;
    private GuiRenderDispatcher renderDispatcher;
    private GuiInputDispatcher inputDispatcher;
    private PanelLayoutManager panelLayoutManager;
    private TabStateManager tabStateManager;
    private GuiStateManager guiStateManager;
    private TabManager[] allTabManagers;
    private DockablePanel inventoryPanel;

    // ── 독 컨테이너 참조 ──────────────────
    private FlowLayout bodyContainer;
    private FlowLayout centerViewportContainer;
    private FlowLayout leftDockContainer;
    private FlowLayout rightDockContainer;

    // ── SRP 전용 매니저 ──────────────────
    private final BuildPaliCommandDropdownManager dropdownManager = new BuildPaliCommandDropdownManager();
    private final BuildPaliModalCoordinator modalCoordinator = new BuildPaliModalCoordinator();
    private MainScreenModalDelegate modalDelegate;
    private final ScreenDimRenderer screenDimRenderer = new ScreenDimRenderer();
    private final DockSplitterHandler splitterHandler = new DockSplitterHandler();
    private final DockNavigationCoordinator navigationCoordinator = new DockNavigationCoordinator();
    private final MainScreenLifecycleCoordinator lifecycleCoordinator = new MainScreenLifecycleCoordinator();
    private final ViewportSelectionBar viewportSelectionBar = new ViewportSelectionBar();
    private MainScreenInputCoordinator inputCoordinator;

    // ── 하위 호환성용 열거형 ──────────────────
    public enum DockContext {
        LEFT_TOOL,
        RIGHT_PANEL
    }

    public enum LeftToolMenu {
        EDIT_CORE,
        BRUSH_SCULPT,
        SHAPE_STAMP,
        MATERIAL_PAINT,
        GENERATE,
        SELECTION,
        TERRAIN,
        MASK,
        BIOME,
        CLENT
    }

    private BuildPaliHeaderBar headerBarManager;
    private BuildPaliStatusBar statusBarManager;
    private BuildPaliActivitySidebar activitySidebarManager;
    private BuildPaliDockManager dockManager;
    private final MainScreenFocusController focusController = new MainScreenFocusController();

    public FocusManager getFocusManager() { return focusController.getFocusManager(); }
    public PanelZone getActivePanelZone() { return focusController.getActivePanelZone(); }
    public void setActivePanelZone(PanelZone zone) { focusController.setActivePanelZone(zone); }
    public void cycleActivePanelZone() { focusController.cycleActivePanelZone(); }
    public void cycleActivePanelZoneBackward() { focusController.cycleActivePanelZoneBackward(); }
    public boolean cycleComponentFocusInActiveZone(boolean forward) {
        return focusController.cycleComponentFocusInActiveZone(this, forward);
    }

    public BuildPaliOwoMainScreen() {
        super(Text.translatable("gui.screen.ide"));
        this.statusBarManager = new BuildPaliStatusBar();
    }

    public MainScreenInputCoordinator getInputCoordinator() {
        if (this.inputCoordinator == null) {
            this.inputCoordinator = new MainScreenInputCoordinator(
                    this, modalCoordinator, splitterHandler, dropdownManager,
                    () -> this.headerBarManager, () -> this.activitySidebarManager,
                    () -> this.inputDispatcher, () -> this.allTabManagers
            );
        }
        return this.inputCoordinator;
    }

    private void ensureSidebarManager() {
        if (this.activitySidebarManager == null) {
            this.activitySidebarManager = new BuildPaliActivitySidebar(this);
        }
    }

    public static void openWithSettingsModal(MinecraftClient client) {
        if (client == null) return;
        openSettingsOnInit = true;
        client.setScreen(new BuildPaliOwoMainScreen());
    }

    @Override
    protected @NotNull OwoUIAdapter<FlowLayout> createAdapter() {
        return OwoUIAdapter.create(this, EditorRootLayout::new);   // its hover labels drawn last (over the top bar)
    }

    @Override
    protected void build(FlowLayout root) {
        ensureSidebarManager();
        if (headerBarManager == null) {
            headerBarManager = new BuildPaliHeaderBar(this);
        }
        var layout = MainScreenLayoutBuilder.build(root, headerBarManager, activitySidebarManager, statusBarManager);
        this.bodyContainer = layout.bodyContainer();
        this.centerViewportContainer = layout.centerViewportContainer();
        this.leftDockContainer = layout.leftDockContainer();
        this.rightDockContainer = layout.rightDockContainer();

        viewportSelectionBar.reset();
        updateBodyLayoutWidths();
        restyleButtons();
    }

    public void rebuildAllDockTabs() {
        if (dockManager == null) {
            dockManager = new BuildPaliDockManager(this);
        }
        dockManager.rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
        dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.BuildPaliFloatingPanelOverlay
                .sync(bodyContainer, this, this::rebuildAllDockTabs);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // the dock shows its active tab, however that tab was chosen
        if (dockManager != null) dockManager.syncWithActiveTabs(tabStateManager, leftDockContainer, rightDockContainer);
        viewportSelectionBar.sync(centerViewportContainer, modalCoordinator.isAnyModalOpen());
        MainScreenOverlayRenderer.render(this, context, mouseX, mouseY, delta, modalCoordinator, screenDimRenderer);
        var hook = afterRenderHook;
        if (hook != null) hook.accept(context);
    }

    private static volatile Consumer<DrawContext> afterRenderHook;

    public static void setAfterRenderHook(Consumer<DrawContext> hook) {
        afterRenderHook = hook;
    }

    void renderRootComponentDirect(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }

    FlowLayout getRootComponent() {
        return this.uiAdapter != null ? this.uiAdapter.rootComponent : null;
    }

    void inflateAndMountRoot() {
        if (this.uiAdapter != null) this.uiAdapter.inflateAndMount();
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // 배경 없음 — 게임 세계 투명
    }

    @Override
    protected void init() {
        var prevFocus = BuildPaliDockManager.captureFocusIn(getRootComponent());
        UiFrameCache.markDirty();
        super.init();
        // at the editor's own scale: if the window has another, lay out again (once: then they agree)
        if (this.client != null && Math.abs(this.client.getWindow().getScaleFactor()
                - EditorGuiScale.forWindow(this.client.getWindow(), this.client.forcesUnicodeFont())) > 1e-4) {
            EditorGuiScale.apply();
        }
        MainScreenInitCoordinator.initializeScreen(
                this,
                lifecycleCoordinator,
                navigationCoordinator,
                modalCoordinator,
                openSettingsOnInit,
                () -> openSettingsOnInit = false
        );
        if (!modalCoordinator.isAnyModalOpen()) {
            BuildPaliDockManager.restoreFocusIn(getRootComponent(), prevFocus);
        }
    }

    public void applyInitResult(MainScreenLifecycleCoordinator.InitResult initResult) {
        this.lifecycleManager = initResult.lifecycleManager();
        this.guiStateManager = initResult.guiStateManager();
        this.panelLayoutManager = initResult.panelLayoutManager();
        this.inventoryPanel = initResult.inventoryPanel();
        this.tabStateManager = initResult.tabStateManager();
        this.allTabManagers = initResult.allTabManagers();
        this.renderDispatcher = initResult.renderDispatcher();
        this.inputDispatcher = initResult.inputDispatcher();
    }

    // ── 입력 이벤트 ──────────────────
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        UiFrameCache.markDirty();
        dev.buildpali.gui.platform.fabric.v1_21_1.client.input.HeldKeys.onMouseButton();   // a held Shift is a modifier now, not flying down
        // an armed colour eyedropper takes this click as the pixel to pick
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.ScreenColorPick.handleClick(mouseX, mouseY, button)) return true;
        if (getInputCoordinator().handleMouseClickedPreSuper(mouseX, mouseY, button, this.width)) return true;
        return getInputCoordinator().handleMouseClicked(mouseX, mouseY, button, this.width, super.mouseClicked(mouseX, mouseY, button));
    }
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        UiFrameCache.markDirty();
        if (getInputCoordinator().handleMouseDraggedPreSuper(mouseX, mouseY, button, this.width)) return true;
        return getInputCoordinator().handleMouseDragged(mouseX, mouseY, button, dx, dy, this.width, super.mouseDragged(mouseX, mouseY, button, dx, dy));
    }
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        UiFrameCache.markDirty();
        if (getInputCoordinator().handleMouseReleasedPreSuper(button)) return true;
        return getInputCoordinator().handleMouseReleased(mouseX, mouseY, button, super.mouseReleased(mouseX, mouseY, button));
    }
    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        UiFrameCache.markDirty();
        if (getInputCoordinator().handleMouseScrolledPreSuper(mx, my, h, v)) return true;
        return getInputCoordinator().handleMouseScrolled(mx, my, h, v, super.mouseScrolled(mx, my, h, v));
    }
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        UiFrameCache.markDirty();
        // Esc shuts what is open first - a grab, the palette, a modal, the tool in hand - and leaves the editor only when
        // nothing is: the game's own Esc ran first and shut the whole editor from inside the palette or a modal
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.ScreenColorPick.cancel()) return true;
            if (getInputCoordinator().handleKeyPressed(keyCode, scanCode, modifiers, false)) return true;
            if (getModalCoordinator().isAnyModalOpen() && this.uiAdapter != null
                && this.uiAdapter.keyPressed(keyCode, scanCode, modifiers)) return true;
        }
        if (getModalCoordinator().isCommandPaletteOpen() && (keyCode == GLFW.GLFW_KEY_UP
                || keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_TAB
                || keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            if (getModalCoordinator().commandPaletteKey(keyCode)) return true;
        }
        if (keyCode == GLFW.GLFW_KEY_TAB && getModalCoordinator().isAnyModalOpen()
                && !getModalCoordinator().isCommandPaletteOpen() && !AiChatView.isChatInputFocused()
                && !KeybindingsSettingsPanel.isListening()) {
            FlowLayout overlay = getModalCoordinator().getActiveModalOverlay();
            if (overlay != null) {
                boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
                ChildFocusNavigator.cycleChildFocus(overlay, !shift);
                return true;
            }
        }
        return getInputCoordinator().handleKeyPressed(keyCode, scanCode, modifiers, super.keyPressed(keyCode, scanCode, modifiers));
    }
    @Override
    public boolean charTyped(char chr, int modifiers) {
        UiFrameCache.markDirty();
        return getInputCoordinator().handleCharTyped(chr, modifiers, super.charTyped(chr, modifiers));
    }
    @Override
    public boolean shouldPause() { return false; }

    // ── 모달 & 드롭다운 ──────────────────
    /** Opening and closing modals: {@code screen.modals().openExportModal()}. */
    public MainScreenModalDelegate modals() {
        if (this.modalDelegate == null) {
            this.modalDelegate = new MainScreenModalDelegate(this, modalCoordinator, dropdownManager);
        }
        return this.modalDelegate;
    }
    public BuildPaliModalCoordinator getModalCoordinator() { return modalCoordinator; }

    public void rebuildSettingsDetail() { modalCoordinator.rebuildSettingsDetail(); }


    public static void openSettings(int categoryIndex) {
        openSettings(categoryIndex, null);
    }

    public static void openSettings(int categoryIndex, String sectionFocus) {
        var client = MinecraftClient.getInstance();
        if (client != null && client.currentScreen instanceof BuildPaliOwoMainScreen screen) {
            screen.modals().openSettingsModal(categoryIndex, sectionFocus);
        }
    }


    public void openChatWithPrefill(String prefill) {
        MainScreenCommandRouter.openChatWithPrefill(this.client, prefill);
    }
    public void sendPaletteCommand(String command) {
        MainScreenCommandRouter.sendPaletteCommand(this.client, command);
    }
    public void updateCommandDropdown(String query) {
        dropdownManager.updateDropdown(uiAdapter != null ? uiAdapter.rootComponent : null, this.width, query, cmd -> {
            if (headerBarManager != null) headerBarManager.executeCommand(cmd);
        });
    }
    public void closeCommandDropdown() { dropdownManager.closeDropdown(); }
    public void restyleButtons() {
        if (uiAdapter == null || uiAdapter.rootComponent == null) return;
        UIButtonStyler.apply(uiAdapter.rootComponent);
    }

    // ── 독 및 사이드바 제어 ──────────────────
    public void toggleLeftSidebarCollapse() { MainScreenSidebarLayoutController.toggleLeftSidebar(this); }
    public void toggleRightSidebarCollapse() { MainScreenSidebarLayoutController.toggleRightSidebar(this); }
    public void toggleLeftDock() { MainScreenSidebarLayoutController.toggleLeftDock(this); }
    public void toggleRightDock() { MainScreenSidebarLayoutController.toggleRightDock(this); }
    public void refreshLayoutAndDocks() { MainScreenSidebarLayoutController.refreshLayoutAndDocks(this); }
    public boolean isLeftSidebarCollapsed() { return activitySidebarManager != null && activitySidebarManager.isLeftSidebarCollapsed(); }
    public boolean isRightSidebarCollapsed() { return activitySidebarManager != null && activitySidebarManager.isRightSidebarCollapsed(); }
    public String getTopbarContextText() { return navigationCoordinator.getTopbarContextText(tabStateManager); }
    public void activateLeftPanel(DockablePanel.PanelType panelType) { navigationCoordinator.activateLeftPanel(this, panelType); }
    public void pinPanelToLeft(DockablePanel.PanelType panelType) { navigationCoordinator.pinPanelToLeft(this, panelType); }
    public void toggleFloatRightPanel(DockablePanel.PanelType panelType) { navigationCoordinator.toggleFloatRightPanel(this, panelType); }
    public void activateRightPanel(DockablePanel.PanelType panelType) { navigationCoordinator.activateRightPanel(this, panelType); }
    public LeftToolMenu getLeftToolMenu() { return navigationCoordinator.getLeftToolMenu(); }
    public DockContext getActiveDockContext() { return navigationCoordinator.getActiveDockContext(); }
    public DockablePanel.PanelType getActiveRightPanelType() { return navigationCoordinator.getActiveRightPanelType(); }
    /** The left dock's panel, or null for the quick tools. */
    public DockablePanel.PanelType getActiveLeftPanelType() { return navigationCoordinator.getActiveLeftPanelType(); }
    public int getLeftReservedWidth() {
        return activitySidebarManager != null ? activitySidebarManager.getLeftReservedWidth() : GuiLayoutConstants.LEFT_PANEL_WIDTH;
    }
    public int getRightReservedWidth() {
        return activitySidebarManager != null ? activitySidebarManager.getRightReservedWidth() : GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    }
    public ViewportBounds getViewportBounds() {
        return ViewportBounds.fromReserved(width, height, GuiLayoutConstants.TOOLBAR_HEIGHT, getLeftReservedWidth(), getRightReservedWidth());
    }
    public void selectLeftToolMenu(LeftToolMenu menu) { navigationCoordinator.selectLeftToolMenu(this, menu); }
    public void updateBodyLayoutWidths() { splitterHandler.updateBodyLayoutWidths(centerViewportContainer, activitySidebarManager, width); }
    public void onStyleChanged() { MainScreenSidebarLayoutController.handleStyleChanged(this); }
    /** The open settings built again (a new theme preset: their labels hold the colours they were built with). */
    public void relayoutSettingsModal() { if (modalCoordinator != null) modalCoordinator.relayoutSettingsModal(getRootComponent()); }
    public void onUiScaleChanged() { refreshLayoutAndDocks(); }
    public void openOwoPanelScreen(String panelKey) { BuildPaliSubScreenRouter.routeToPanel(this, panelKey); }

    @Override
    public void filesDragged(List<Path> paths) {
        if (paths != null && !paths.isEmpty()) {
            for (Path p : paths) {
                if (VlmImageAttachmentManager.getInstance().attachImage(p)) {
                    refreshLayoutAndDocks();
                    break;
                }
            }
        }
        super.filesDragged(paths);
    }

    // ── 화면 종료 및 정리 ──────────────────
    @Override
    public void close() {
        cleanupAndRestore();
        if (this.client != null) this.client.setScreen(null);
    }

    @Override
    public void removed() {
        UiFrameCache.dispose();
        EditorStyle.setOnChange(null);
        cleanupAndRestore();
        super.removed();
        // the game's own GUI scale again (the next screen is current by the time this runs)
        EditorGuiScale.apply();
    }

    private void cleanupAndRestore() {
        lifecycleCoordinator.cleanupAndRestore(
                this.client, tabStateManager, lifecycleManager,
                activitySidebarManager, panelLayoutManager, guiStateManager,
                screenDimRenderer, LOGGER
        );
    }

    // ── Getters for Sub-Managers ──
    public TabStateManager getTabStateManager() { return this.tabStateManager; }
    public BuildPaliActivitySidebar getActivitySidebarManager() { return this.activitySidebarManager; }
    public BuildPaliDockManager getDockManager() { return this.dockManager; }
    public BuildPaliHeaderBar getHeaderBarManager() { return this.headerBarManager; }
    public GuiStateManager getGuiStateManager() { return this.guiStateManager; }
    public GuiInputDispatcher getInputDispatcher() { return this.inputDispatcher; }
    public MinecraftClient getClientInstance() { return this.client; }
    public TextRenderer getTextRenderer() { return this.textRenderer; }
    public GuiRenderDispatcher getRenderDispatcher() { return this.renderDispatcher; }
    public DockablePanel getInventoryPanel() { return this.inventoryPanel; }
    public TabManager[] getAllTabManagers() { return this.allTabManagers; }
    public BuildPaliStatusBar getStatusBarManager() { return this.statusBarManager; }
    public FlowLayout getLeftDockContainer() { return this.leftDockContainer; }
    public FlowLayout getRightDockContainer() { return this.rightDockContainer; }
    public FlowLayout getCenterViewportContainer() { return this.centerViewportContainer; }
    public FlowLayout getBodyContainer() { return this.bodyContainer; }
}
