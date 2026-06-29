package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.InventorySyncManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GuiRenderDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * BuildPali GUI 메인 화면 - 리팩토링 완료
 *
 * 책임: 단일책임원칙 준수
 * - 각 매니저에 비즈니스 로직 위임
 * - 고수준 조율만 수행
 * - 사용자 요청 라우팅
 *
 * 구조:
 * BuildPaliGuiScreen (고수준 조율)
 *  ├── GuiLifecycleManager (init, close)
 *  ├── GuiRenderDispatcher (render 조율)
 *  ├── GuiInputDispatcher (입력 라우팅)
 *  ├── PanelLayoutManager (패널 관리)
 *  ├── TabStateManager (탭 관리)
 *  └── 기타 모듈들 (카메라, 마우스 등)
 */
@Environment(EnvType.CLIENT)
public class BuildPaliGuiScreen extends Screen {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-client");

    // 핵심 매니저들
    private GuiLifecycleManager lifecycleManager;
    private GuiRenderDispatcher renderDispatcher;
    private GuiInputDispatcher inputDispatcher;
    private PanelLayoutManager panelLayoutManager;
    private TabStateManager tabStateManager;

    // 상태 접근
    private GuiStateManager guiStateManager;
    private TabManager[] allTabManagers;
    private DockablePanel inventoryPanel;

    public BuildPaliGuiScreen() {
        super(Text.literal("BuildPali IDE"));
    }

    @Override
    protected void init() {
        super.init();

        // 1. 생명주기 초기화
        lifecycleManager = new GuiLifecycleManager(this.client);
        lifecycleManager.initialize(this.width, this.height);
        guiStateManager = lifecycleManager.getStateManager();
        PanelConfig.Config config = lifecycleManager.getConfig();

        // 2. 패널 레이아웃 초기화
        panelLayoutManager = new PanelLayoutManager(this.width, this.height, config, guiStateManager);
        panelLayoutManager.initialize();
        inventoryPanel = panelLayoutManager.getPanel("inventory");

        // 3. 탭 상태 초기화
        tabStateManager = new TabStateManager();
        boolean restored = tabStateManager.restoreTabsFromConfig(config);
        if (!restored) {
            tabStateManager.setupDefaultTabs(
                    panelLayoutManager.getPanel("creative"),
                    panelLayoutManager.getPanel("inventory"),
                    this.width, this.height
            );
        } else {
            tabStateManager.ensureIntegratedEditorTabs(
                    panelLayoutManager.getPanel("creative"),
                    panelLayoutManager.getPanel("inventory"),
                    this.width, this.height
            );
        }
        allTabManagers = tabStateManager.getAllTabManagers();

        // 4. 렌더링 디스패처 초기화
        renderDispatcher = new GuiRenderDispatcher(this.client, this.textRenderer, this.width, this.height);

        // 5. 입력 디스패처 초기화
        inputDispatcher = new GuiInputDispatcher(this.client, guiStateManager, tabStateManager, panelLayoutManager);

        // 6. 카메라 상태 저장 (GUI 닫을 때 복원용)
        // 카메라 perspective 값 저장 (0=1인칭, 1=3인칭 뒤, 2=3인칭 앞)
        if (this.client != null && this.client.options != null) {
            guiStateManager.savedCameraPerspective = this.client.options.getPerspective().ordinal();
        }

        // 7. 닫기 버튼
        this.addDrawableChild(ButtonWidget.builder(
                Text.literal("X"),
                button -> this.close()
        ).dimensions(this.width - 30, 10, 20, 20).build());

        // 8. 모듈 퀵 액션 버튼 (Core/AI/Terrain/3DIO)
        addModuleQuickActions();

        // 9. 인벤토리 동기화
        if (this.client != null && this.client.player != null) {
            InventorySyncManager.initializeSync(this.client.player);
        }

        LOGGER.info("BuildPaliGuiScreen initialized");
    }

    private void ensureBaseTabs(DockablePanel creativePanel, DockablePanel inventoryPanel) {
        TabManager leftManager = tabStateManager.getTabManager("left");
        TabManager rightManager = tabStateManager.getTabManager("right");

        if (leftManager != null && creativePanel != null && !hasPanelType(leftManager, DockablePanel.PanelType.CREATIVE)) {
            leftManager.addTab("크리에이티브", creativePanel, true);
        }
        if (rightManager != null && inventoryPanel != null && !hasPanelType(rightManager, DockablePanel.PanelType.INVENTORY)) {
            rightManager.addTab("인벤토리", inventoryPanel, true);
        }

        normalizeActiveTab(leftManager);
        normalizeActiveTab(rightManager);
    }

    private void normalizeActiveTab(TabManager manager) {
        if (manager == null) return;
        int size = manager.getTabs().size();
        if (size == 0) return;
        if (manager.getActiveTabIndex() < 0 || manager.getActiveTabIndex() >= size) {
            manager.setActiveTab(0);
        }
    }

    private boolean hasPanelType(TabManager manager, DockablePanel.PanelType type) {
        for (TabManager.Tab tab : manager.getTabs()) {
            if (tab.panel != null && tab.panel.panelType == type) {
                return true;
            }
        }
        return false;
    }

    private void addModuleQuickActions() {
        int bW  = 22;
        int bH  = 20;
        int bY  = (GuiLayoutConstants.TOOLBAR_HEIGHT - bH) / 2;
        int bX  = GuiLayoutConstants.LEFT_PANEL_WIDTH + 8;
        int bGap = 2;

        // ── 기본 편집 단축 ──────────────────────────────────
        addIconAction(bX, bY, bW, bH, "U", "Undo", "history undo"); bX += bW + bGap;
        addIconAction(bX, bY, bW, bH, "R", "Redo", "history redo"); bX += bW + bGap + 4;
        addIconAction(bX, bY, bW, bH, "C", "Copy",  "clip copy");   bX += bW + bGap;
        addIconAction(bX, bY, bW, bH, "V", "Paste", "clip paste");  bX += bW + bGap + 4;

        // ── owo-lib 패널 버튼 ────────────────────────────────
        // 기본 편집 패널 (Selection/Shape/Operations)
        int ow = 36;
        addOwoPanel(bX, bY, ow, bH, "✦Sel",  "선택 도구 (owo)",  "sel");   bX += ow + bGap;
        addOwoPanel(bX, bY, ow, bH, "✦도형", "도형 생성 (owo)",  "shape"); bX += ow + bGap;
        addOwoPanel(bX, bY, ow, bH, "✦Edit", "오퍼레이션 (owo)", "ops");   bX += ow + bGap + 4;
        // 고급 편집 패널 (Brush/Pattern/Mask)
        addOwoPanel(bX, bY, ow, bH, "✦Brsh", "브러시 (owo)",     "brush"); bX += ow + bGap;
        addOwoPanel(bX, bY, ow, bH, "✦Pat",  "패턴 팔레트 (owo)", "pat");  bX += ow + bGap;
        addOwoPanel(bX, bY, ow, bH, "✦Mask", "마스크 (owo)",     "mask");  bX += ow + bGap + 4;
        // 나머지 패널 (History/Terrain/AI/IO/Settings)
        addOwoPanel(bX, bY, ow, bH, "✦Hist", "히스토리 (owo)",   "hist");  bX += ow + bGap;
        addOwoPanel(bX, bY, ow, bH, "✦Trn",  "지형 편집 (owo)",  "trn");   bX += ow + bGap;
        addOwoPanel(bX, bY, ow, bH, "✦AI",   "AI 어시스턴트 (owo)", "ai"); bX += ow + bGap;
        addOwoPanel(bX, bY, ow, bH, "✦IO",   "3D I/O (owo)",    "io");    bX += ow + bGap;
        addOwoPanel(bX, bY, ow, bH, "✦Set",  "설정 (owo)",       "set");   bX += ow + bGap + 4;

        // ── 기타 단축 ───────────────────────────────────────
        addIconAction(bX, bY, bW, bH, "S", "Save", "schem save quicksave");
    }

    private void addOwoPanel(int x, int y, int w, int h,
                             String icon, String tooltip, String panelKey) {
        this.addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(
                net.minecraft.text.Text.literal(icon),
                button -> openOwoPanelScreen(panelKey)
        ).dimensions(x, y, w, h)
         .tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(
                 net.minecraft.text.Text.literal(tooltip)))
         .build());
    }

    /** owo 패널 화면 열기 (BaseOwoScreen extends Screen — runtime cast 안전) */
    private void openOwoPanelScreen(String panelKey) {
        if (this.client == null) return;

        // ── 모듈 가용성 체크 ──────────────────────────────
        if (!ModuleAvailabilityRegistry.isOwoPanelAvailable(panelKey)) {
            String mod = ModuleAvailabilityRegistry.getOwoPanelRequiredModule(panelKey);
            if (this.client.player != null) {
                this.client.player.sendMessage(
                    net.minecraft.text.Text.literal(
                        "§c[BuildPali] 이 패널은 §f" + mod + "§c 모듈이 필요합니다. " +
                        "모드 폴더에 해당 jar를 추가하세요."),
                    true // actionBar
                );
            }
            return;
        }

        @SuppressWarnings("unchecked")
        net.minecraft.client.gui.screen.Screen screen = switch (panelKey) {
            case "sel"   -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoSelectionScreen(this);
            case "shape" -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoShapeScreen(this);
            case "ops"   -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoOperationsScreen(this);
            case "brush" -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoBrushScreen(this);
            case "pat"   -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoPatternScreen(this);
            case "mask"  -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoMaskScreen(this);
            case "hist"  -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoHistoryScreen(this);
            case "trn"   -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoTerrainScreen(this);
            case "ai"    -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoAiScreen(this);
            case "io"    -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoIoScreen(this);
            case "set"   -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoSettingsScreen(this);
            default      -> null;
        };
        if (screen != null) {
            this.client.setScreen(screen);
        } else {
            LOGGER.warn("Unknown owo panel key: {}", panelKey);
        }
    }

    private void addIconAction(int x, int y, int w, int h, String icon, String tooltip, String command) {
        this.addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(
                net.minecraft.text.Text.literal(icon),
                button -> executeServerCommand(command)
        ).dimensions(x, y, w, h).tooltip(net.minecraft.client.gui.tooltip.Tooltip.of(
                net.minecraft.text.Text.literal(tooltip))).build());
    }

    private void executeServerCommand(String command) {
        if (this.client == null || this.client.player == null || this.client.player.networkHandler == null) {
            LOGGER.warn("Cannot execute command '{}': player or network handler unavailable", command);
            return;
        }

        try {
            String normalized = command.startsWith("bp ") ? command : "bp " + command;
            this.client.player.networkHandler.sendChatCommand(normalized);
            this.client.player.sendMessage(Text.literal("[BuildPali GUI] 실행: /" + normalized), true);
        } catch (Exception e) {
            LOGGER.error("Failed to execute GUI command: {}", command, e);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // 외부 인벤토리 변경 감지
        if (this.client != null && this.client.player != null) {
            InventorySyncManager.checkForExternalChanges(this.client.player);
        }

        // 렌더링 디스패치
        renderDispatcher.dispatch(context, mouseX, mouseY, delta, guiStateManager, allTabManagers, inventoryPanel);

        // 버튼 렌더링
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // No-op: avoid vanilla blur/background being drawn over custom UI.
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 입력 디스패치
        java.util.List<TabManager> tabList = java.util.Arrays.asList(allTabManagers);
        return inputDispatcher.handleMouseClick(mouseX, mouseY, button, tabList) ||
                super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        // ItemPropertiesPanel 스크롤 바 드래그 처리
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel.handleMouseDrag(mouseX, mouseY)) {
            return true;
        }

        java.util.List<TabManager> tabList = java.util.Arrays.asList(allTabManagers);
        return inputDispatcher.handleMouseDrag(mouseX, mouseY, button, tabList) ||
                super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        // ItemPropertiesPanel 스크롤 바 드래그 종료
        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel.handleMouseRelease(mouseX, mouseY, button)) {
            return true;
        }

        java.util.List<TabManager> tabList = java.util.Arrays.asList(allTabManagers);
        return inputDispatcher.handleMouseRelease(mouseX, mouseY, button, tabList) ||
                super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int centerX = GuiLayoutConstants.LEFT_PANEL_WIDTH;
        int centerY = GuiLayoutConstants.TOOLBAR_HEIGHT;
        int centerWidth = this.width - GuiLayoutConstants.LEFT_PANEL_WIDTH - GuiLayoutConstants.RIGHT_PANEL_WIDTH;
        int centerHeight = this.height - GuiLayoutConstants.TOOLBAR_HEIGHT;
        java.util.List<TabManager> tabList = java.util.Arrays.asList(allTabManagers);

        return inputDispatcher.handleMouseScroll(mouseX, mouseY, vertical,
                centerX, centerY, centerWidth, centerHeight, tabList) ||
                super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }


    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // super를 먼저 호출하여 텍스트 필드 등이 키를 우선 처리하도록
        // 속성 패널의 텍스트 입력이 핫바 키보다 우선
        return super.keyPressed(keyCode, scanCode, modifiers) ||
                inputDispatcher.handleKeyPress(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        // super를 먼저 호출하여 텍스트 필드가 문자를 우선 처리
        return super.charTyped(chr, modifiers) ||
                inputDispatcher.handleCharType(chr, modifiers);
    }

    @Override
    public void close() {
        cleanupAndRestore();

        LOGGER.info("BuildPaliGuiScreen closed");
        if (this.client != null) {
            this.client.setScreen(null);
        }
    }

    /**
     * removed() 메서드 - 화면이 제거될 때 항상 호출됨
     * close()가 호출되지 않는 강제 종료 시에도 보장됨
     */
    @Override
    public void removed() {
        cleanupAndRestore();
        super.removed();
    }

    /**
     * 정리 및 상태 복원 - close()와 removed() 모두에서 호출
     * 중복 호출 방지를 위한 플래그 사용
     */
    private boolean isCleanedUp = false;

    private void cleanupAndRestore() {
        if (isCleanedUp) {
            return; // 이미 정리됨
        }
        isCleanedUp = true;

        try {
            // 포커싱된 슬롯 해제 (인벤토리 창 닫을 때)
            dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler.clearFocus();

            // 상태 저장
            if (tabStateManager != null && lifecycleManager != null) {
                tabStateManager.saveTabStates(lifecycleManager.getConfig());
            }
            if (panelLayoutManager != null) {
                panelLayoutManager.savePanelStates();
            }

            // 생명주기 종료 (HUD 상태 복원 포함)
            if (lifecycleManager != null) {
                lifecycleManager.shutdown();
            }

            // 카메라 상태 복원 (GUI 닫을 때 이전 카메라 상태로 복원)
            if (this.client != null && this.client.options != null && guiStateManager != null) {
                int currentPerspective = this.client.options.getPerspective().ordinal();
                int targetPerspective = guiStateManager.savedCameraPerspective;

                // 현재 perspective가 저장된 상태와 다르면 맞춰주기
                while (currentPerspective != targetPerspective) {
                    this.client.options.getPerspective().next();
                    currentPerspective = this.client.options.getPerspective().ordinal();
                }
            }

            LOGGER.info("BuildPaliGuiScreen cleanup completed successfully");
        } catch (Exception e) {
            LOGGER.error("Error during GUI cleanup", e);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
