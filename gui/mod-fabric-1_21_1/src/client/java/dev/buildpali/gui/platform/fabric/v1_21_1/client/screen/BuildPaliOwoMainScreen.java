package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.AiChatView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.chat.OmniChatManager;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.InventorySyncManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GuiRenderDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WidgetTooltipManager;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;

/**
 * BuildPali 메인 화면 — BaseOwoScreen 기반.
 * 단일 책임 원칙(SRP)에 따라 Framebuffer 렌더링, 스플리터 드래그, 독 네비게이션, 입력 분기, 라이프사이클을
 * 독립 전용 서브모듈로 위임합니다.
 */
@Environment(EnvType.CLIENT)
public class BuildPaliOwoMainScreen extends BaseOwoScreen<FlowLayout> {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-owo");

    // ── 레이아웃 상수 ──────────────────────────────────
    private static final int LEFT_W    = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private static final int RIGHT_W   = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    public static final int TOOLBAR_H = GuiLayoutConstants.TOOLBAR_HEIGHT;
    private static boolean openSettingsOnInit = false;

    // ── 인프라 매니저 ────────────────────────────────────
    private GuiLifecycleManager lifecycleManager;
    private GuiRenderDispatcher renderDispatcher;
    private GuiInputDispatcher  inputDispatcher;
    private PanelLayoutManager  panelLayoutManager;
    private TabStateManager     tabStateManager;
    private GuiStateManager     guiStateManager;
    private TabManager[]        allTabManagers;
    private DockablePanel       inventoryPanel;

    // ── 독 컨테이너 참조 ──────────────────
    private FlowLayout bodyContainer;
    private FlowLayout centerViewportContainer;
    private FlowLayout leftDockContainer;
    private FlowLayout rightDockContainer;

    // ── SRP 전용 매니저 (Dedicated Sub-Managers) ──
    private final BuildPaliCommandDropdownManager dropdownManager = new BuildPaliCommandDropdownManager();
    private final BuildPaliModalCoordinator modalCoordinator = new BuildPaliModalCoordinator();
    private final ScreenDimRenderer screenDimRenderer = new ScreenDimRenderer();
    private final DockSplitterHandler splitterHandler = new DockSplitterHandler();
    private final DockNavigationCoordinator navigationCoordinator = new DockNavigationCoordinator();
    private final MainScreenLifecycleCoordinator lifecycleCoordinator = new MainScreenLifecycleCoordinator();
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
    private final FocusManager focusManager = new FocusManager(PanelZone.VIEWPORT);

    public FocusManager getFocusManager() {
        return focusManager;
    }

    public PanelZone getActivePanelZone() {
        return focusManager.getActiveZone();
    }

    public void setActivePanelZone(PanelZone zone) {
        focusManager.setActiveZone(zone);
    }

    public void cycleActivePanelZone() {
        focusManager.cycleZone(true);
    }

    public void cycleActivePanelZoneBackward() {
        focusManager.cycleZone(false);
    }

    public boolean cycleComponentFocusInActiveZone(boolean forward) {
        ParentComponent targetContainer = switch (getActivePanelZone()) {
            case HEADER_BAR -> headerBarManager != null ? headerBarManager.getContainer() : null;
            case LEFT_DOCK -> leftDockContainer;
            case RIGHT_DOCK -> rightDockContainer;
            default -> null;
        };
        if (targetContainer != null) {
            return dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.ChildFocusNavigator.cycleChildFocus(targetContainer, forward);
        }
        return false;
    }

    public BuildPaliOwoMainScreen() {
        super(Text.translatable("gui.screen.ide"));
        this.statusBarManager = new BuildPaliStatusBar();
    }

    public MainScreenInputCoordinator getInputCoordinator() {
        if (this.inputCoordinator == null) {
            this.inputCoordinator = new MainScreenInputCoordinator(
                this, modalCoordinator, splitterHandler, dropdownManager,
                () -> this.headerBarManager,
                () -> this.activitySidebarManager,
                () -> this.inputDispatcher,
                () -> this.allTabManagers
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

    // ══════════════════════════════════════════════════
    //  전체 레이아웃 빌드
    // ══════════════════════════════════════════════════

    @Override
    protected void build(FlowLayout root) {
        ensureSidebarManager();
        if (headerBarManager == null) {
            headerBarManager = new BuildPaliHeaderBar(this);
        }
        root.surface(Surface.BLANK);
        root.sizing(Sizing.fill(), Sizing.fill());
        root.padding(Insets.of(0));

        // 1. 상단바
        root.child(headerBarManager.createHeaderBar());

        // 2. 바디 (좌측 묶음 + 센터뷰포트 + 우측 묶음)
        bodyContainer = Containers.horizontalFlow(Sizing.fill(), Sizing.expand());
        bodyContainer.surface(Surface.BLANK).padding(Insets.of(0));

        FlowLayout leftSidebar = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        leftSidebar.surface(Surface.BLANK).padding(Insets.of(0));
        leftSidebar.child(activitySidebarManager.createLeftActivityBar());
        leftDockContainer = activitySidebarManager.createLeftDockContainer();
        leftSidebar.child(leftDockContainer);
        bodyContainer.child(leftSidebar);

        centerViewportContainer = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        centerViewportContainer.surface(Surface.BLANK).padding(Insets.of(0));
        bodyContainer.child(centerViewportContainer);

        FlowLayout rightSidebar = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        rightSidebar.surface(Surface.BLANK).padding(Insets.of(0));
        rightDockContainer = activitySidebarManager.createRightDockContainer();
        rightSidebar.child(rightDockContainer);
        rightSidebar.child(activitySidebarManager.createRightActivityBar());
        bodyContainer.child(rightSidebar);

        root.child(bodyContainer);
        updateBodyLayoutWidths();

        // 3. 하단 상태 표시줄
        root.child(statusBarManager.createStatusBar());
        restyleButtons();
    }

    public void rebuildAllDockTabs() {
        if (dockManager == null) {
            dockManager = new BuildPaliDockManager(this);
        }
        dockManager.rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
    }

    // ══════════════════════════════════════════════════
    //  렌더링
    // ══════════════════════════════════════════════════

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (statusBarManager != null) statusBarManager.tick();

        boolean modalDimActive = modalCoordinator.isModalDimActive();
        if (!modalDimActive) {
            ViewportRaycastManager.update(
                this.client, mouseX, mouseY, this.width, this.height, getViewportBounds());

            // 에디터 카메라 활성화 시 WASD/Space/Shift 비행 처리
            if (EditorCameraManager.isActive() && this.client != null) {
                long window = this.client.getWindow().getHandle();
                boolean inputFocused = modalCoordinator.isAnyModalOpen()
                                    || AiChatView.isChatInputFocused()
                                    || getInputCoordinator().textInputFocused();
                if (!inputFocused) {
                    boolean fwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_W);
                    boolean bwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_S);
                    boolean left = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_A);
                    boolean right = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_D);
                    boolean up = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_SPACE);
                    boolean down = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT);
                    boolean boost = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_CONTROL);

                    if (fwd || bwd || left || right || up || down) {
                        float frameDeltaSeconds = Math.min(delta, 2.0f) * 0.05f;
                        EditorCameraManager.moveFlight(fwd, bwd, left, right, up, down, boost, frameDeltaSeconds);
                    }
                }
            } else if (this.client != null && this.client.player != null
                    && inputDispatcher != null
                    && ViewportRaycastManager.isCursorInViewport()
                    && !modalCoordinator.isAnyModalOpen()
                    && !AiChatView.isChatInputFocused()) {
                // 에디터 자유 비행: 커서가 중앙 뷰포트 위에 있을 때만 WASD/Space/Shift 로 본체(=시점) 이동
                long window = this.client.getWindow().getHandle();
                boolean fwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_W);
                boolean bwd = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_S);
                boolean left = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_A);
                boolean right = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_D);
                boolean up = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_SPACE);
                boolean down = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT);
                boolean boost = InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_CONTROL);
                var cameraController = inputDispatcher.getCameraController();
                if (cameraController != null) {
                    cameraController.handleKeyboardFlight(this.client, fwd, bwd, left, right, up, down, boost, delta);
                }
            }
        }
        if (renderDispatcher != null && !modalDimActive) {
            if (this.client != null && this.client.player != null) InventorySyncManager.checkForExternalChanges(this.client.player);
            renderDispatcher.dispatch(context, mouseX, mouseY, delta,
                    guiStateManager, allTabManagers, inventoryPanel,
                    activitySidebarManager.getLeftActivityWidth(),
                    activitySidebarManager.getLeftDockWidth(),
                    activitySidebarManager.getRightDockWidth(),
                    activitySidebarManager.getRightActivityWidth());
        }

        try {
            context.disableScissor();
        } catch (Exception ignored) {}

        if (modalDimActive) {
            screenDimRenderer.renderEditorDimmedThenModal(
                    this, context, mouseX, mouseY, delta,
                    modalCoordinator, renderDispatcher, guiStateManager,
                    allTabManagers, inventoryPanel, activitySidebarManager);
        } else {
            super.render(context, mouseX, mouseY, delta);
        }

        WidgetTooltipManager.renderFloatingTooltip(context, this.textRenderer, this.width, this.height);
        dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager.getInstance()
            .render(context, this.textRenderer, this.width, this.height);
    }

    /** ScreenDimRenderer 전용 super.render 호출 브릿지 */
    void renderRootComponentDirect(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
    }

    FlowLayout getRootComponent() {
        return this.uiAdapter != null ? this.uiAdapter.rootComponent : null;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // 배경 없음 — 게임 세계 투명
    }

    // ══════════════════════════════════════════════════
    //  초기화
    // ══════════════════════════════════════════════════

    @Override
    protected void init() {
        super.init();
        // a style change is saved with the settings and repaints the labels (surfaces and
        // buttons read the palette as they draw)
        EditorStyle.setOnChange(this::onStyleChanged);

        lifecycleManager = new GuiLifecycleManager(this.client);
        lifecycleManager.initialize(this.width, this.height);
        guiStateManager = lifecycleManager.getStateManager();
        PanelConfig.Config config = lifecycleManager.getConfig();
        activitySidebarManager.setCollapsedState(
                lifecycleManager.isLeftSidebarCollapsed(),
                lifecycleManager.isRightSidebarCollapsed());
        updateBodyLayoutWidths();
        if (headerBarManager != null) headerBarManager.rebuild();

        panelLayoutManager = new PanelLayoutManager(this.width, this.height, config, guiStateManager);
        panelLayoutManager.initialize();
        inventoryPanel = panelLayoutManager.getPanel("inventory");

        tabStateManager = new TabStateManager();
        boolean restored = tabStateManager.restoreTabsFromConfig(config);
        if (!restored) {
            tabStateManager.setupDefaultTabs(
                    panelLayoutManager.getPanel("creative"),
                    panelLayoutManager.getPanel("inventory"),
                    this.width, this.height);
        } else {
            tabStateManager.ensureIntegratedEditorTabs(
                    panelLayoutManager.getPanel("creative"),
                    panelLayoutManager.getPanel("inventory"),
                    this.width, this.height);
        }
        allTabManagers = tabStateManager.getAllTabManagers();

        renderDispatcher = new GuiRenderDispatcher(this.client, this.textRenderer, this.width, this.height);
        renderDispatcher.setSkipChrome(true);
        inputDispatcher = new GuiInputDispatcher(this.client, guiStateManager, tabStateManager, panelLayoutManager);

        if (this.client != null && this.client.options != null) {
            guiStateManager.savedCameraPerspective = this.client.options.getPerspective().ordinal();
        }

        if (this.client != null && this.client.player != null) {
            InventorySyncManager.initializeSync(this.client.player);
        }

        navigationCoordinator.syncActiveRightPanelTypeFromTabState(tabStateManager);
        rebuildAllDockTabs();
        selectLeftToolMenu(navigationCoordinator.getLeftToolMenu());
        if (!restored) {
            activateRightPanel(DockablePanel.PanelType.PROPERTIES);
        }

        // a resize keeps the open modals: their backdrops and cards follow the new window size
        AdaptiveContainer.relayoutAll();

        if (openSettingsOnInit) {
            openSettingsOnInit = false;
            openSettingsModal();
        } else if (modalCoordinator.isSettingsOpen()) {
            // a resize: the same modal laid out for the new size, not a new one on the first page
            modalCoordinator.relayoutSettingsModal(uiAdapter != null ? uiAdapter.rootComponent : null);
            if (uiAdapter != null) uiAdapter.inflateAndMount();
        }

        engageEditorCameraMode();
    }

    /**
     * 에디터 진입 시 Axiom 스타일 독립 3D 에디터 카메라(Freecam / 6DOF / 3인칭 분리 뷰포트)를 활성화한다.
     * 플레이어 본체는 월드 내 마네킹으로 남고(1인칭 손 숨김), 카메라는 독립 뷰포트로 자유롭게 이동 및 회전한다.
     */
    private void engageEditorCameraMode() {
        if (this.client == null) return;
        EditorCameraManager.enable(this.client, true);

        if (this.client.player != null) {
            this.client.player.setVelocity(0, 0, 0);
            boolean canFly = this.client.player.isCreative() || this.client.player.isSpectator() || this.client.player.getAbilities().allowFlying;
            if (canFly) {
                this.client.player.getAbilities().flying = true;
            }
        }
    }

    // ══════════════════════════════════════════════════
    //  입력 이벤트 (MainScreenInputCoordinator 위임)
    // ══════════════════════════════════════════════════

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

    // ══════════════════════════════════════════════════
    //  모달 & 팔레트 & 드롭다운
    // ══════════════════════════════════════════════════

    public void openCommandPalette() { openCommandPalette("bp "); }

    public void openCommandPalette(String initialQuery) {
        dropdownManager.closeDropdown();
        modalCoordinator.openCommandPaletteModal(this, uiAdapter != null ? uiAdapter.rootComponent : null, initialQuery);
    }

    public void rebuildSettingsDetail() { modalCoordinator.rebuildSettingsDetail(); }

    public void openSettingsModal() {
        openSettingsModal(0);
    }

    public void openSettingsModal(int categoryIndex) {
        dropdownManager.closeDropdown();
        modalCoordinator.openSettingsModal(this, uiAdapter != null ? uiAdapter.rootComponent : null, categoryIndex);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeSettingsModal() {
        modalCoordinator.closeSettingsModal();
    }

    public static void openSettings(int categoryIndex) {
        var client = MinecraftClient.getInstance();
        if (client != null && client.currentScreen instanceof BuildPaliOwoMainScreen screen) {
            screen.openSettingsModal(categoryIndex);
        }
    }

    public void openPatternModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openPatternModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closePatternModal() {
        modalCoordinator.closePatternModal();
    }

    public void openDecisionModal(
            String title,
            String headline,
            String detailLine1,
            String detailLine2,
            String confirmLabel,
            String cancelLabel,
            int accentColor,
            Runnable onConfirm,
            Runnable onCancel
    ) {
        dropdownManager.closeDropdown();
        modalCoordinator.openDecisionModal(
                this,
                uiAdapter != null ? uiAdapter.rootComponent : null,
                title, headline, detailLine1, detailLine2,
                confirmLabel, cancelLabel, accentColor,
                onConfirm, onCancel
        );
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeDecisionModal() {
        modalCoordinator.closeDecisionModal();
    }

    public void openSchematicBrowserModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openSchematicBrowserModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeSchematicBrowserModal() {
        modalCoordinator.closeSchematicBrowserModal();
    }

    public void openKeybindCheatSheetModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openKeybindCheatSheetModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeKeybindCheatSheetModal() {
        modalCoordinator.closeKeybindCheatSheetModal();
    }

    public void openColorPickerModal(int initialColor, java.util.function.Consumer<Integer> onColorSelected) {
        dropdownManager.closeDropdown();
        modalCoordinator.openColorPickerModal(this, uiAdapter != null ? uiAdapter.rootComponent : null, initialColor, onColorSelected);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeColorPickerModal() {
        modalCoordinator.closeColorPickerModal();
    }

    public void openNbtEditorModal(String initialNbt, java.util.function.Consumer<String> onApply) {
        dropdownManager.closeDropdown();
        modalCoordinator.openNbtEditorModal(this, uiAdapter != null ? uiAdapter.rootComponent : null, initialNbt, onApply);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeNbtEditorModal() {
        modalCoordinator.closeNbtEditorModal();
    }

    public void openBlockReplaceModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openBlockReplaceModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeBlockReplaceModal() {
        modalCoordinator.closeBlockReplaceModal();
    }

    public void openExportModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openExportModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeExportModal() {
        modalCoordinator.closeExportModal();
    }

    public void openRadialMenuModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openRadialMenuModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeRadialMenuModal() {
        modalCoordinator.closeRadialMenuModal();
    }

    public void openClipboardHistoryModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openClipboardHistoryModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeClipboardHistoryModal() {
        modalCoordinator.closeClipboardHistoryModal();
    }

    public void openActionStudioModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openActionStudioModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeActionStudioModal() {
        modalCoordinator.closeActionStudioModal();
    }

    public void openMultiGradientModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openMultiGradientModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeMultiGradientModal() {
        modalCoordinator.closeMultiGradientModal();
    }

    public void openDeformStudioModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openDeformStudioModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeDeformStudioModal() {
        modalCoordinator.closeDeformStudioModal();
    }

    public void openJobMonitorModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openJobMonitorModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeJobMonitorModal() {
        modalCoordinator.closeJobMonitorModal();
    }

    public void openEntityPoseModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openEntityPoseModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeEntityPoseModal() {
        modalCoordinator.closeEntityPoseModal();
    }

    public void openScatterStudioModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openScatterStudioModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        if (uiAdapter != null) uiAdapter.inflateAndMount();
    }

    public void closeScatterStudioModal() {
        modalCoordinator.closeScatterStudioModal();
    }

    public void openChatWithPrefill(String prefill) {
        if (this.client == null) return;
        this.client.setScreen(new ChatScreen(prefill == null ? "" : prefill));
    }

    public void sendPaletteCommand(String command) {
        if (this.client == null || this.client.player == null || this.client.player.networkHandler == null) return;
        String normalized = command == null ? "" : command.trim();
        if (normalized.startsWith("/")) normalized = normalized.substring(1);
        if (normalized.isEmpty()) return;
        // a /bp line goes as the editor packet like every other GUI action; only a vanilla command
        // (tp, summon typed into the palette) is sent as a chat command
        if (normalized.startsWith("bp ")) {
            dev.buildpali.gui.integration.GuiEditorPackets.bpCommand(normalized.substring(3));
        } else {
            this.client.player.networkHandler.sendChatCommand(normalized);
        }
        this.client.player.sendMessage(Text.literal("[BuildPali] /" + normalized), true);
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

    // ══════════════════════════════════════════════════
    //  독 및 사이드바 제어 (Navigation Delegation)
    // ══════════════════════════════════════════════════

    public void toggleLeftSidebarCollapse() {
        if (activitySidebarManager == null) return;
        activitySidebarManager.toggleLeftSidebarCollapse();
        updateBodyLayoutWidths();
        rebuildAllDockTabs();
        if (headerBarManager != null) headerBarManager.rebuild();
        restyleButtons();
    }

    public void toggleRightSidebarCollapse() {
        if (activitySidebarManager == null) return;
        activitySidebarManager.toggleRightSidebarCollapse();
        updateBodyLayoutWidths();
        rebuildAllDockTabs();
        if (headerBarManager != null) headerBarManager.rebuild();
        restyleButtons();
    }

    public void toggleLeftDock() {
        if (activitySidebarManager == null) return;
        activitySidebarManager.toggleLeftDock();
        updateBodyLayoutWidths();
        rebuildAllDockTabs();
        if (headerBarManager != null) headerBarManager.rebuild();
        restyleButtons();
    }

    public void toggleRightDock() {
        if (activitySidebarManager == null) return;
        activitySidebarManager.toggleRightDock();
        updateBodyLayoutWidths();
        rebuildAllDockTabs();
        if (headerBarManager != null) headerBarManager.rebuild();
        restyleButtons();
    }

    public boolean isLeftSidebarCollapsed() {
        return activitySidebarManager != null && activitySidebarManager.isLeftSidebarCollapsed();
    }

    public boolean isRightSidebarCollapsed() {
        return activitySidebarManager != null && activitySidebarManager.isRightSidebarCollapsed();
    }

    public String getTopbarContextText() {
        return navigationCoordinator.getTopbarContextText(tabStateManager);
    }

    public void activateLeftPanel(DockablePanel.PanelType panelType) {
        navigationCoordinator.activateLeftPanel(this, panelType);
    }

    public void activateRightPanel(DockablePanel.PanelType panelType) {
        navigationCoordinator.activateRightPanel(this, panelType);
    }

    public LeftToolMenu getLeftToolMenu() {
        return navigationCoordinator.getLeftToolMenu();
    }

    public DockContext getActiveDockContext() {
        return navigationCoordinator.getActiveDockContext();
    }

    public DockablePanel.PanelType getActiveRightPanelType() {
        return navigationCoordinator.getActiveRightPanelType();
    }

    public int getLeftReservedWidth() {
        return activitySidebarManager != null ? activitySidebarManager.getLeftReservedWidth() : LEFT_W;
    }

    public int getRightReservedWidth() {
        return activitySidebarManager != null ? activitySidebarManager.getRightReservedWidth() : RIGHT_W;
    }

    public ViewportBounds getViewportBounds() {
        return ViewportBounds.fromReserved(
            this.width, this.height, TOOLBAR_H, getLeftReservedWidth(), getRightReservedWidth()
        );
    }

    public void selectLeftToolMenu(LeftToolMenu menu) {
        navigationCoordinator.selectLeftToolMenu(this, menu);
    }

    public void updateBodyLayoutWidths() {
        splitterHandler.updateBodyLayoutWidths(centerViewportContainer, activitySidebarManager, this.width);
    }

    /** The style editor changed a colour: remember it and rebuild what caches colours. */
    public void onStyleChanged() {
        var st = EditorState.get();
        st.selectedThemePreset = EditorStyle.preset();
        st.styleOverrides = EditorStyle.export();
        st.styleName = EditorStyle.name();
        st.uiAccentColor = EditorStyle.get(
            EditorStyle.Token.ACCENT);
        EditorConfigPersistenceManager.autoSaveSettings();
        rebuildAllDockTabs();
        if (headerBarManager != null) headerBarManager.rebuild();
    }

    public void onUiScaleChanged() {
        updateBodyLayoutWidths();
        rebuildAllDockTabs();
        if (headerBarManager != null) headerBarManager.rebuild();
        restyleButtons();
    }

    public void openOwoPanelScreen(String panelKey) {
        BuildPaliSubScreenRouter.routeToPanel(this, panelKey);
    }

    // ══════════════════════════════════════════════════
    //  화면 종료 및 정리
    // ══════════════════════════════════════════════════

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
}
