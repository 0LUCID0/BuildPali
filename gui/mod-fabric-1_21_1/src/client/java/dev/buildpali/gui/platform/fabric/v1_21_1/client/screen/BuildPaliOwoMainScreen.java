package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.InventorySyncManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GuiRenderDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.WidgetTooltipManager;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.ws;

/**
 * BuildPali 메인 화면 — BaseOwoScreen 기반.
 *
 * <h3>렌더링 레이어</h3>
 * <pre>
 *  Layer 1 — GuiRenderDispatcher : 패널 콘텐츠 (바닐라 DrawContext)
 *  Layer 2 — owo-lib             : 툴바 + 독 탭바 + 독 배경 크롬
 *
 *  ┌─────────────────────────────────────────────────────┐
 *  │ owo-lib 툴바 (고정 높이)                             │
 *  ├──────────┬──────────────────────────┬───────────────┤
 *  │ owo 탭바 │                          │ owo 탭바(상)  │
 *  │ (좌측)   │  투명 — 게임/패널 보임   │ owo 패널(상)  │
 *  │ 패널콘텐츠│                          ├───────────────┤
 *  │ (바닐라) │                          │ owo 탭바(하)  │
 *  │          │                          │ 패널콘텐츠    │
 *  └──────────┴──────────────────────────┴───────────────┘
 * </pre>
 */
@Environment(EnvType.CLIENT)
public class BuildPaliOwoMainScreen extends BaseOwoScreen<FlowLayout> {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-owo");

    // ── 레이아웃 상수 ──────────────────────────────────
    private static final int LEFT_W    = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private static final int RIGHT_W   = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    private static final int TOOLBAR_H = GuiLayoutConstants.TOOLBAR_HEIGHT;
    private static final int C_TOOLBAR   = 0xFF1A1A1A; // 툴바 배경
    private static boolean openSettingsOnInit = false;

    // ── 기존 인프라 ────────────────────────────────────
    private GuiLifecycleManager lifecycleManager;
    private GuiRenderDispatcher renderDispatcher;
    private GuiInputDispatcher  inputDispatcher;
    private PanelLayoutManager  panelLayoutManager;
    private TabStateManager     tabStateManager;
    private GuiStateManager     guiStateManager;
    private TabManager[]        allTabManagers;
    private DockablePanel       inventoryPanel;
    private boolean             cleanedUp = false;

    // ── 독 컨테이너 참조 ──────────────────
    private FlowLayout bodyContainer;
    private FlowLayout centerViewportContainer;
    private FlowLayout leftDockContainer;
    private FlowLayout rightDockContainer;
    private BuildPaliSettingsModal settingsModal;
    private FlowLayout settingsModalOverlay;
    private BuildPaliCommandPaletteModal commandPaletteModal;
    private FlowLayout commandPaletteOverlay;

    public BuildPaliOwoMainScreen() {
        super(Text.translatable("gui.screen.ide"));
        this.statusBarManager = new BuildPaliStatusBar();
        this.activitySidebarManager = new BuildPaliActivitySidebar(this);
    }

    public static void openWithSettingsModal(MinecraftClient client) {
        if (client == null) return;
        openSettingsOnInit = true;
        client.setScreen(new BuildPaliOwoMainScreen());
    }

    // ══════════════════════════════════════════════════
    //  owo-lib 어댑터 생성
    // ══════════════════════════════════════════════════

    @Override
    protected @NotNull OwoUIAdapter<FlowLayout> createAdapter() {
        return OwoUIAdapter.create(this, Containers::verticalFlow);
    }

    // ══════════════════════════════════════════════════
    //  전체 레이아웃 빌드
    // ══════════════════════════════════════════════════

    private BuildPaliHeaderBar headerBarManager;
    private BuildPaliStatusBar statusBarManager;
    private BuildPaliActivitySidebar activitySidebarManager;
    public enum DockContext {
        LEFT_TOOL,
        RIGHT_PANEL
    }
    public enum LeftToolMenu {
        EDIT_CORE,
        BRUSH_SCULPT,
        SHAPE_STAMP,
        MATERIAL_PAINT
    }
    private LeftToolMenu leftToolMenu = LeftToolMenu.EDIT_CORE;
    private DockContext activeDockContext = DockContext.RIGHT_PANEL;
    private DockablePanel.PanelType activeRightPanelType = DockablePanel.PanelType.PROPERTIES;

    @Override
    protected void build(FlowLayout root) {
        if (headerBarManager == null) {
            headerBarManager = new BuildPaliHeaderBar(this);
        }
        root.surface(Surface.BLANK);
        root.sizing(Sizing.fill(), Sizing.fill());
        root.padding(Insets.of(0));

        // ── 1. 상단바 (BuildPaliHeaderBar 독립 관리) ──
        root.child(headerBarManager.createHeaderBar());

        // ── 2. 바디 (좌측 묶음 + 센터뷰포트 + 우측 묶음) ──
        // fill() 중심 뷰포트가 양쪽 고정 chrome을 밀어내지 않도록
        // 좌/우 sidebar를 각각 하나의 고정 묶음으로 감싼다.
        bodyContainer = Containers.horizontalFlow(Sizing.fill(), Sizing.fill());
        bodyContainer.surface(Surface.BLANK).padding(Insets.of(0));

        // 좌측 묶음: 액티비티바 + 독
        FlowLayout leftSidebar = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        leftSidebar.surface(Surface.BLANK).padding(Insets.of(0));
        leftSidebar.child(activitySidebarManager.createLeftActivityBar());
        leftDockContainer = activitySidebarManager.createLeftDockContainer();
        leftSidebar.child(leftDockContainer);
        bodyContainer.child(leftSidebar);

        // 중앙 뷰포트 — fill(100)이 아니라 fill()로 해야 남은 공간을 채움
        centerViewportContainer = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        centerViewportContainer.surface(Surface.BLANK);
        centerViewportContainer.padding(Insets.of(0));
        bodyContainer.child(centerViewportContainer);

        // 우측 묶음: 독 + 액티비티바
        FlowLayout rightSidebar = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        rightSidebar.surface(Surface.BLANK).padding(Insets.of(0));
        rightDockContainer = activitySidebarManager.createRightDockContainer();
        rightSidebar.child(rightDockContainer);
        rightSidebar.child(activitySidebarManager.createRightActivityBar());
        bodyContainer.child(rightSidebar);

        root.child(bodyContainer);
        updateBodyLayoutWidths();

        // ── 3. 하단 상태 표시줄 ──
        root.child(statusBarManager.createStatusBar());
        restyleButtons();
    }

    // ══════════════════════════════════════════════════
    //  탭바 동적 빌드 (init 완료 후 호출)
    // ══════════════════════════════════════════════════

    /**
     * TabStateManager 초기화 후 모든 탭바와 콘텐츠 영역을 재빌드한다.
     *
     * <p>탭바: owo-lib 버튼</p>
     * <p>콘텐츠: owo 패널 임베딩 또는 투명(바닐라 통과)</p>
     */
    public void openSettingsModal() {
        if (uiAdapter != null && uiAdapter.rootComponent != null) {
            closeCommandPaletteModal();
            if (settingsModalOverlay != null) {
                if (settingsModalOverlay.parent() != null) {
                    settingsModalOverlay.parent().removeChild(settingsModalOverlay);
                }
                settingsModalOverlay = null;
                settingsModal = null;
            }
            settingsModal = new BuildPaliSettingsModal(this, () -> {
                settingsModal = null;
                settingsModalOverlay = null;
            });
            settingsModalOverlay = settingsModal.buildModal();
            uiAdapter.rootComponent.child(settingsModalOverlay);
            restyleButtons();
        }
    }

    private BuildPaliDockManager dockManager;

    private void rebuildAllDockTabs() {
        if (dockManager == null) {
            dockManager = new BuildPaliDockManager(this);
        }
        dockManager.rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
    }

    // ══════════════════════════════════════════════════
    //  렌더링 (패널 콘텐츠 먼저, owo-lib 크롬 나중)
    // ══════════════════════════════════════════════════

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (statusBarManager != null) {
            statusBarManager.tick();
        }

        // 1. 바닐라 패널 콘텐츠 먼저 그리기
        if (renderDispatcher != null) {
            if (this.client != null && this.client.player != null)
                InventorySyncManager.checkForExternalChanges(this.client.player);
            renderDispatcher.dispatch(context, mouseX, mouseY, delta,
                    guiStateManager, allTabManagers, inventoryPanel,
                    activitySidebarManager.getLeftActivityWidth(),
                    activitySidebarManager.getLeftDockWidth(),
                    activitySidebarManager.getRightDockWidth(),
                    activitySidebarManager.getRightActivityWidth());
        }

        // 2. owo-lib 크롬(상단바/사이드바/하단바)을 가장 위에 고정
        try {
            context.disableScissor();
        } catch (Exception ignored) {
        }
        super.render(context, mouseX, mouseY, delta);

        // 3. 플로팅 툴팁 레이어 렌더링
        WidgetTooltipManager.renderFloatingTooltip(
                context, this.textRenderer, this.width, this.height);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // 배경 없음 — 게임 세계가 보임
    }

    // ══════════════════════════════════════════════════
    //  초기화
    // ══════════════════════════════════════════════════

    @Override
    protected void init() {
        super.init(); // build() 호출 → 독 구조 생성
        
        // 화면 크기 로깅
        LOGGER.info("BuildPaliOwoMainScreen.init() - screen dimensions: {}x{}", 
                    this.width, this.height);
        
        // rootComponent 크기 명시적 설정 (owo-lib 기반)
        if (this.uiAdapter != null && this.uiAdapter.rootComponent != null) {
            // owo-lib의 Component는 setSize 메서드가 없으므로 Sizing으로 관리됨
            // build()에서 이미 Sizing.fill(100)으로 설정됨
            LOGGER.info("rootComponent initialized");
        }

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

        renderDispatcher = new GuiRenderDispatcher(
                this.client, this.textRenderer, this.width, this.height);
        // owo-lib가 toolbar·tabbar chrome을 담당하므로 vanilla 이중 렌더링 제거
        renderDispatcher.setSkipChrome(true);
        inputDispatcher = new GuiInputDispatcher(
                this.client, guiStateManager, tabStateManager, panelLayoutManager);

        if (this.client != null && this.client.options != null)
            guiStateManager.savedCameraPerspective =
                    this.client.options.getPerspective().ordinal();

        if (this.client != null && this.client.player != null)
            InventorySyncManager.initializeSync(this.client.player);

        syncActiveRightPanelTypeFromTabState();

        // 탭 매니저 준비 후 도크 콘텐츠 채우기
        rebuildAllDockTabs();
        selectLeftToolMenu(this.leftToolMenu);
        if (!restored) {
            activateRightPanel(DockablePanel.PanelType.PROPERTIES);
        }

        if (openSettingsOnInit) {
            openSettingsOnInit = false;
            openSettingsModal();
        }

        LOGGER.info("BuildPaliOwoMainScreen initialized with actual docks - left reserved: {}, right reserved: {}",
                    activitySidebarManager.getLeftReservedWidth(),
                    activitySidebarManager.getRightReservedWidth());
    }

    // ══════════════════════════════════════════════════
    //  입력 이벤트
    // ══════════════════════════════════════════════════

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var tabList = Arrays.asList(allTabManagers);
        return super.mouseClicked(mouseX, mouseY, button) ||
               inputDispatcher.handleMouseClick(mouseX, mouseY, button, tabList);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel
                .handleMouseDrag(mouseX, mouseY)) return true;
        var tabList = Arrays.asList(allTabManagers);
        return super.mouseDragged(mouseX, mouseY, button, dx, dy) ||
               inputDispatcher.handleMouseDrag(mouseX, mouseY, button, tabList);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel
                .handleMouseRelease(mouseX, mouseY, button)) return true;
        var tabList = Arrays.asList(allTabManagers);
        return super.mouseReleased(mouseX, mouseY, button) ||
               inputDispatcher.handleMouseRelease(mouseX, mouseY, button, tabList);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        var tabList = Arrays.asList(allTabManagers);
        return super.mouseScrolled(mx, my, h, v) ||
               inputDispatcher.handleMouseScroll(mx, my, v, tabList);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) { // ESC
            if (closeTransientModals()) {
                return true;
            }
        }

        // Ctrl+P: 메인 스크린 안에서 AI 패널로 포커스 이동
        if (keyCode == 80 && (modifiers & 0x2) != 0) { // P key + Ctrl
            openCommandPalette();
            return true;
        }
        
        return super.keyPressed(keyCode, scanCode, modifiers) ||
               inputDispatcher.handleKeyPress(keyCode, scanCode, modifiers);
    }

    public void openCommandPalette() {
        if (uiAdapter == null || uiAdapter.rootComponent == null) {
            return;
        }
        if (settingsModalOverlay != null && settingsModalOverlay.parent() != null) {
            return;
        }
        closeCommandPaletteModal();
        commandPaletteModal = new BuildPaliCommandPaletteModal(this, "bp ", () -> {
            commandPaletteModal = null;
            commandPaletteOverlay = null;
        });
        commandPaletteOverlay = commandPaletteModal.buildModal();
        uiAdapter.rootComponent.child(commandPaletteOverlay);
        restyleButtons();
    }

    public void openChatWithPrefill(String prefill) {
        if (this.client == null) return;
        this.client.setScreen(new ChatScreen(prefill == null ? "" : prefill));
    }

    public void sendPaletteCommand(String command) {
        if (this.client == null || this.client.player == null || this.client.player.networkHandler == null) {
            return;
        }
        String normalized = command == null ? "" : command.trim();
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (normalized.isEmpty()) {
            return;
        }
        this.client.player.networkHandler.sendChatCommand(normalized);
        this.client.player.sendMessage(Text.literal("[BuildPali] /" + normalized), true);
    }

    private boolean closeTransientModals() {
        if (commandPaletteOverlay != null && commandPaletteOverlay.parent() != null) {
            closeCommandPaletteModal();
            return true;
        }
        if (settingsModalOverlay != null && settingsModalOverlay.parent() != null && settingsModal != null) {
            settingsModal.closeModal();
            return true;
        }
        return false;
    }

    private void closeCommandPaletteModal() {
        if (commandPaletteModal != null) {
            commandPaletteModal.closeModal();
            return;
        }
        if (commandPaletteOverlay != null && commandPaletteOverlay.parent() != null) {
            commandPaletteOverlay.parent().removeChild(commandPaletteOverlay);
        }
        commandPaletteOverlay = null;
        commandPaletteModal = null;
    }

    private void restyleButtons() {
        if (uiAdapter == null || uiAdapter.rootComponent == null) {
            return;
        }
        UIButtonStyler.apply(uiAdapter.rootComponent);
    }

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

    public boolean isLeftSidebarCollapsed() {
        return activitySidebarManager != null && activitySidebarManager.isLeftSidebarCollapsed();
    }

    public boolean isRightSidebarCollapsed() {
        return activitySidebarManager != null && activitySidebarManager.isRightSidebarCollapsed();
    }

    public String getTopbarContextText() {
        String left = activeTabName("left");
        String right = activeTabName("right");
        return "L:" + left + "  |  R:" + right;
    }

    private String activeTabName(String dockName) {
        if (tabStateManager == null) return "-";
        TabManager manager = tabStateManager.getTabManager(dockName);
        if (manager == null) return "-";
        int idx = manager.getActiveTabIndex();
        if (idx < 0 || idx >= manager.getTabs().size()) return "-";
        TabManager.Tab tab = manager.getTabs().get(idx);
        return tab != null && tab.name != null && !tab.name.isEmpty() ? tab.name : "-";
    }

    public void activateLeftPanel(DockablePanel.PanelType panelType) {
        activeDockContext = DockContext.LEFT_TOOL;
        activateDockPanel("left", panelType);
    }

    public void activateRightPanel(DockablePanel.PanelType panelType) {
        if (panelType != null) {
            activeRightPanelType = panelType;
        }
        activateDockPanel("right", panelType);
    }

    public LeftToolMenu getLeftToolMenu() {
        return this.leftToolMenu;
    }

    public DockContext getActiveDockContext() {
        return activeDockContext;
    }

    public DockablePanel.PanelType getActiveRightPanelType() {
        return activeRightPanelType;
    }

    public int getLeftReservedWidth() {
        return activitySidebarManager != null ? activitySidebarManager.getLeftReservedWidth() : LEFT_W;
    }

    public int getRightReservedWidth() {
        return activitySidebarManager != null ? activitySidebarManager.getRightReservedWidth() : RIGHT_W;
    }

    public ViewportBounds getViewportBounds() {
        return ViewportBounds.fromReserved(
            this.width,
            this.height,
            TOOLBAR_H,
            getLeftReservedWidth(),
            getRightReservedWidth()
        );
    }

    public void selectLeftToolMenu(LeftToolMenu menu) {
        if (menu == null) return;
        this.leftToolMenu = menu;
        this.activeDockContext = DockContext.LEFT_TOOL;
        activateDockPanel("left", DockablePanel.PanelType.OPERATIONS);
    }

    private void activateDockPanel(String dockName, DockablePanel.PanelType panelType) {
        if (tabStateManager == null || panelType == null) return;

        if ("left".equals(dockName) && activitySidebarManager != null) {
            activitySidebarManager.ensureLeftDockVisible();
        } else if ("right".equals(dockName) && activitySidebarManager != null) {
            activitySidebarManager.ensureRightDockVisible();
        }
        updateBodyLayoutWidths();

        TabManager manager = tabStateManager.getTabManager(dockName);
        if (manager == null) return;

        List<TabManager.Tab> tabs = manager.getTabs();
        for (int i = 0; i < tabs.size(); i++) {
            TabManager.Tab tab = tabs.get(i);
            if (tab == null || tab.panel == null || tab.panel.panelType != panelType) continue;

            if (tab.disabled) {
                String mod = tab.requiredModule != null ? tab.requiredModule : "알 수 없음";
                if (this.client != null && this.client.player != null) {
                    this.client.player.sendMessage(Text.translatable("gui.module.required", mod), true);
                }
                return;
            }

            manager.setActiveTab(i);
            if ("right".equals(dockName)) {
                activeRightPanelType = panelType;
            } else if ("left".equals(dockName)) {
                activeDockContext = DockContext.LEFT_TOOL;
            }
            rebuildAllDockTabs();
            if (headerBarManager != null) headerBarManager.rebuild();
            restyleButtons();
            return;
        }
    }

    private void syncActiveRightPanelTypeFromTabState() {
        if (tabStateManager == null) return;
        TabManager rightManager = tabStateManager.getTabManager("right");
        if (rightManager == null) return;

        int activeIndex = rightManager.getActiveTabIndex();
        if (activeIndex < 0 || activeIndex >= rightManager.getTabs().size()) return;
        TabManager.Tab activeTab = rightManager.getTabs().get(activeIndex);
        if (activeTab == null || activeTab.panel == null) return;
        activeRightPanelType = activeTab.panel.panelType;
    }

    private void updateBodyLayoutWidths() {
        if (centerViewportContainer == null || activitySidebarManager == null) {
            return;
        }
        int centerWidth = Math.max(0, this.width
            - activitySidebarManager.getLeftReservedWidth()
            - activitySidebarManager.getRightReservedWidth());
        centerViewportContainer.sizing(Sizing.fixed(centerWidth), Sizing.fill());
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        return super.charTyped(chr, modifiers) ||
               inputDispatcher.handleCharType(chr, modifiers);
    }

    @Override
    public boolean shouldPause() { return false; }

    // ══════════════════════════════════════════════════
    //  화면 닫기
    // ══════════════════════════════════════════════════

    @Override
    public void close() {
        cleanupAndRestore();
        if (this.client != null) this.client.setScreen(null);
    }

    @Override
    public void removed() { cleanupAndRestore(); super.removed(); }

    private void cleanupAndRestore() {
        if (cleanedUp) return;
        cleanedUp = true;
        try {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler.clearFocus();
            if (tabStateManager != null && lifecycleManager != null)
                tabStateManager.saveTabStates(lifecycleManager.getConfig());
            if (lifecycleManager != null && activitySidebarManager != null) {
                lifecycleManager.setSidebarCollapsedState(
                    activitySidebarManager.isLeftSidebarCollapsed(),
                    activitySidebarManager.isRightSidebarCollapsed());
            }
            if (panelLayoutManager != null) panelLayoutManager.savePanelStates();
            if (lifecycleManager != null) lifecycleManager.shutdown();
            restorePerspective();
            LOGGER.info("BuildPaliOwoMainScreen cleanup OK");
        } catch (Exception e) { LOGGER.error("GUI cleanup error", e); }
    }

    private void restorePerspective() {
        if (this.client == null || this.client.options == null || guiStateManager == null) return;
        int cur = this.client.options.getPerspective().ordinal();
        int tgt = guiStateManager.savedCameraPerspective;
        while (cur != tgt) {
            this.client.options.getPerspective().next();
            cur = this.client.options.getPerspective().ordinal();
        }
    }

    // ══════════════════════════════════════════════════
    //  owo 패널 열기
    // ══════════════════════════════════════════════════

    @SuppressWarnings("unchecked")
    private void openOwoPanelScreen(String panelKey) {
        if (this.client == null) return;
        if (!ModuleAvailabilityRegistry.isOwoPanelAvailable(panelKey)) {
            notifyModuleMissing(panelKey); return;
        }
        net.minecraft.client.gui.screen.Screen screen = switch (panelKey) {
            case "sel"      -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoSelectionScreen(this);
            case "shape"    -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoShapeScreen(this);
            case "ops"      -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoOperationsScreen(this);
            case "brush"    -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoBrushScreen(this);
            case "pat"      -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoPatternScreen(this);
            case "mask"     -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoMaskScreen(this);
            case "hist"     -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoHistoryScreen(this);
            case "trn"      -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoTerrainScreen(this);
            case "ai"       -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoAiScreen(this);
            case "io"       -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoIoScreen(this);
            case "set"      -> {
                openSettingsModal();
                yield this;
            }
            // 인벤토리 / 크리에이티브
            case "inv"      -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoInventoryScreen(this);
            case "creative" -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoCreativeScreen(this);
            case "macro"    -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoMacroScreen(this);
            case "clip"     -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoClipboardScreen(this);
            case "nbt"      -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoNbtEditorScreen(this);
            case "region"   -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoRegionInfoScreen(this);
            case "preset"   -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoToolPresetScreen(this);
            case "multisel" -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoMultiSelectionScreen(this);
            default         -> null;
        };
        if (screen != null) this.client.setScreen(screen);
        else LOGGER.warn("Unknown owo panel key: {}", panelKey);
    }

    private void notifyModuleMissing(String panelKey) {
        String mod = ModuleAvailabilityRegistry.getOwoPanelRequiredModule(panelKey);
        if (this.client != null && this.client.player != null)
            this.client.player.sendMessage(
                Text.translatable("gui.module.required_verbose", mod), true);
    }

    private void sendCmd(String command) {
        if (this.client == null || this.client.player == null
                || this.client.player.networkHandler == null) return;
        this.client.player.networkHandler.sendChatCommand(
                command.startsWith("bp ") ? command : "bp " + command);
    }

    // ── 버튼 팩토리 ──────────────────────────────────

    private ButtonComponent iconBtn(String icon, String tooltip,
            java.util.function.Consumer<ButtonComponent> onPress) {
        var btn = Components.button(Text.literal(icon), onPress::accept);
        size(btn, Sizing.fixed(22), Sizing.fixed(TOOLBAR_H - 8));
        tooltip(btn, Text.literal(tooltip));
        return (ButtonComponent)(Object) btn;
    }

    private ButtonComponent owoBtn(String label, String tooltip, String panelKey) {
        var btn = Components.button(Text.translatable("gui.button.plus", label),
                b -> openOwoPanelScreen(panelKey));
        size(btn, Sizing.fixed(label.length() * 6 + 18), Sizing.fixed(TOOLBAR_H - 8));
        tooltip(btn, Text.literal(tooltip + " (owo)"));
        return (ButtonComponent)(Object) btn;
    }

    private ButtonComponent moduleBtn(String label, String tooltip,
            String panelKey, boolean available) {
        String lbl = available ? "✦" + label : "🔒" + label;
        String tip = available ? tooltip + " (owo)"
                : tooltip + " — " +
                  ModuleAvailabilityRegistry.getOwoPanelRequiredModule(panelKey) + " 필요";
        var btn = Components.button(Text.literal(lbl), b -> {
            if (available) openOwoPanelScreen(panelKey);
            else notifyModuleMissing(panelKey);
        });
        size(btn, Sizing.fixed(label.length() * 6 + 18), Sizing.fixed(TOOLBAR_H - 8));
        tooltip(btn, Text.literal(tip));
        return (ButtonComponent)(Object) btn;
    }

    private Component sep() {
        FlowLayout s = Containers.verticalFlow(Sizing.fixed(1), Sizing.fixed(TOOLBAR_H - 8));
        s.surface(Surface.flat(0xFF3A3A3A));
        s.margins(Insets.horizontal(2));
        return s;
    }

    public dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager getGuiStateManager() {
        return this.guiStateManager;
    }

    public dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher getInputDispatcher() {
        return this.inputDispatcher;
    }
}
