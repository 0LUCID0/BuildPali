package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;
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
    private MainScreenNavigationBridge navigationBridge;

    public MainScreenNavigationBridge getNavigationBridge() {
        if (this.navigationBridge == null) {
            this.navigationBridge = new MainScreenNavigationBridge(this, navigationCoordinator, splitterHandler);
        }
        return this.navigationBridge;
    }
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
        MASK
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
        return OwoUIAdapter.create(this, Containers::verticalFlow);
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

        updateBodyLayoutWidths();
        restyleButtons();
    }

    public void rebuildAllDockTabs() {
        if (dockManager == null) {
            dockManager = new BuildPaliDockManager(this);
        }
        dockManager.rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        MainScreenOverlayRenderer.render(this, context, mouseX, mouseY, delta, modalCoordinator, screenDimRenderer);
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
        super.init();
        MainScreenInitCoordinator.initializeScreen(
                this,
                lifecycleCoordinator,
                navigationCoordinator,
                modalCoordinator,
                openSettingsOnInit,
                () -> openSettingsOnInit = false
        );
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
        return getInputCoordinator().handleMouseClicked(mouseX, mouseY, button, this.width, super.mouseClicked(mouseX, mouseY, button));
    }
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        return getInputCoordinator().handleMouseDragged(mouseX, mouseY, button, dx, dy, this.width, super.mouseDragged(mouseX, mouseY, button, dx, dy));
    }
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return getInputCoordinator().handleMouseReleased(mouseX, mouseY, button, super.mouseReleased(mouseX, mouseY, button));
    }
    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        return getInputCoordinator().handleMouseScrolled(mx, my, h, v, super.mouseScrolled(mx, my, h, v));
    }
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return getInputCoordinator().handleKeyPressed(keyCode, scanCode, modifiers, super.keyPressed(keyCode, scanCode, modifiers));
    }
    @Override
    public boolean charTyped(char chr, int modifiers) {
        return getInputCoordinator().handleCharTyped(chr, modifiers, super.charTyped(chr, modifiers));
    }
    @Override
    public boolean shouldPause() { return false; }

    // ── 모달 & 드롭다운 ──────────────────
    public MainScreenModalDelegate getModalDelegate() {
        if (this.modalDelegate == null) {
            this.modalDelegate = new MainScreenModalDelegate(this, modalCoordinator, dropdownManager);
        }
        return this.modalDelegate;
    }
    public BuildPaliModalCoordinator getModalCoordinator() { return modalCoordinator; }

    public void openCommandPalette() { openCommandPalette("bp "); }
    public void openCommandPalette(String initialQuery) { getModalDelegate().openCommandPalette(initialQuery); }
    public void rebuildSettingsDetail() { modalCoordinator.rebuildSettingsDetail(); }

    public void openSettingsModal() { openSettingsModal(0); }
    public void openSettingsModal(int categoryIndex) { getModalDelegate().openSettingsModal(categoryIndex); }
    public void closeSettingsModal() { getModalDelegate().closeSettingsModal(); }

    public static void openSettings(int categoryIndex) {
        var client = MinecraftClient.getInstance();
        if (client != null && client.currentScreen instanceof BuildPaliOwoMainScreen screen) {
            screen.openSettingsModal(categoryIndex);
        }
    }

    public void openPatternModal() { getModalDelegate().openPatternModal(); }
    public void closePatternModal() { getModalDelegate().closePatternModal(); }
    public void openDecisionModal(String title, String headline, String detail1, String detail2, String confirm, String cancel, int accent, Runnable onConfirm, Runnable onCancel) {
        getModalDelegate().openDecisionModal(title, headline, detail1, detail2, confirm, cancel, accent, onConfirm, onCancel);
    }
    public void closeDecisionModal() { getModalDelegate().closeDecisionModal(); }
    public void openSchematicBrowserModal() { getModalDelegate().openSchematicBrowserModal(); }
    public void closeSchematicBrowserModal() { getModalDelegate().closeSchematicBrowserModal(); }
    public void openKeybindCheatSheetModal() { getModalDelegate().openKeybindCheatSheetModal(); }
    public void closeKeybindCheatSheetModal() { getModalDelegate().closeKeybindCheatSheetModal(); }
    public void openColorPickerModal(int initialColor, Consumer<Integer> onColorSelected) { getModalDelegate().openColorPickerModal(initialColor, onColorSelected); }
    public void closeColorPickerModal() { getModalDelegate().closeColorPickerModal(); }
    public void openNbtEditorModal(String initialNbt, Consumer<String> onApply) { getModalDelegate().openNbtEditorModal(initialNbt, onApply); }
    public void closeNbtEditorModal() { getModalDelegate().closeNbtEditorModal(); }
    public void openBlockReplaceModal() { getModalDelegate().openBlockReplaceModal(); }
    public void closeBlockReplaceModal() { getModalDelegate().closeBlockReplaceModal(); }
    public void openExportModal() { getModalDelegate().openExportModal(); }
    public void closeExportModal() { getModalDelegate().closeExportModal(); }
    public void openRadialMenuModal() { getModalDelegate().openRadialMenuModal(); }
    public void closeRadialMenuModal() { getModalDelegate().closeRadialMenuModal(); }
    public void openClipboardHistoryModal() { getModalDelegate().openClipboardHistoryModal(); }
    public void closeClipboardHistoryModal() { getModalDelegate().closeClipboardHistoryModal(); }
    public void openActionStudioModal() { getModalDelegate().openActionStudioModal(); }
    public void closeActionStudioModal() { getModalDelegate().closeActionStudioModal(); }
    public void openMultiGradientModal() { getModalDelegate().openMultiGradientModal(); }
    public void closeMultiGradientModal() { getModalDelegate().closeMultiGradientModal(); }
    public void openDeformStudioModal() { getModalDelegate().openDeformStudioModal(); }
    public void closeDeformStudioModal() { getModalDelegate().closeDeformStudioModal(); }
    public void openJobMonitorModal() { getModalDelegate().openJobMonitorModal(); }
    public void closeJobMonitorModal() { getModalDelegate().closeJobMonitorModal(); }
    public void openEntityPoseModal() { getModalDelegate().openEntityPoseModal(); }
    public void closeEntityPoseModal() { getModalDelegate().closeEntityPoseModal(); }
    public void openScatterStudioModal() { getModalDelegate().openScatterStudioModal(); }
    public void closeScatterStudioModal() { getModalDelegate().closeScatterStudioModal(); }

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
    public void toggleLeftSidebarCollapse() { getNavigationBridge().toggleLeftSidebarCollapse(); }
    public void toggleRightSidebarCollapse() { getNavigationBridge().toggleRightSidebarCollapse(); }
    public void toggleLeftDock() { getNavigationBridge().toggleLeftDock(); }
    public void toggleRightDock() { getNavigationBridge().toggleRightDock(); }
    public void refreshLayoutAndDocks() { getNavigationBridge().refreshLayoutAndDocks(); }
    public boolean isLeftSidebarCollapsed() { return getNavigationBridge().isLeftSidebarCollapsed(); }
    public boolean isRightSidebarCollapsed() { return getNavigationBridge().isRightSidebarCollapsed(); }
    public String getTopbarContextText() { return getNavigationBridge().getTopbarContextText(); }
    public void activateLeftPanel(DockablePanel.PanelType panelType) { getNavigationBridge().activateLeftPanel(panelType); }
    public void activateRightPanel(DockablePanel.PanelType panelType) { getNavigationBridge().activateRightPanel(panelType); }
    public LeftToolMenu getLeftToolMenu() { return getNavigationBridge().getLeftToolMenu(); }
    public DockContext getActiveDockContext() { return getNavigationBridge().getActiveDockContext(); }
    public DockablePanel.PanelType getActiveRightPanelType() { return getNavigationBridge().getActiveRightPanelType(); }
    public int getLeftReservedWidth() { return getNavigationBridge().getLeftReservedWidth(); }
    public int getRightReservedWidth() { return getNavigationBridge().getRightReservedWidth(); }
    public ViewportBounds getViewportBounds() { return getNavigationBridge().getViewportBounds(); }
    public void selectLeftToolMenu(LeftToolMenu menu) { getNavigationBridge().selectLeftToolMenu(menu); }
    public void updateBodyLayoutWidths() { getNavigationBridge().updateBodyLayoutWidths(); }
    public void onStyleChanged() { getNavigationBridge().onStyleChanged(); }
    public void onUiScaleChanged() { getNavigationBridge().onUiScaleChanged(); }
    public void openOwoPanelScreen(String panelKey) { getNavigationBridge().openOwoPanelScreen(panelKey); }

    // ── 화면 종료 및 정리 ──────────────────
    @Override
    public void close() {
        cleanupAndRestore();
        if (this.client != null) this.client.setScreen(null);
    }

    @Override
    public void removed() {
        EditorStyle.setOnChange(null);
        cleanupAndRestore();
        super.removed();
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
}
