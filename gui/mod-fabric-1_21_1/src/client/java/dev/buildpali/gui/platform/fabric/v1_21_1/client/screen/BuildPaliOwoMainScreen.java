package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.GuiInputDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.inventory.InventorySyncManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.PanelLayoutManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.lifecycle.GuiLifecycleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.PanelConfig;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GuiRenderDispatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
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
    private static final int TAB_H     = GuiLayoutConstants.TAB_BAR_HEIGHT;

    // ── 색상 ──────────────────────────────────────────
    private static final int C_BG_DARK   = 0xFF161616; // 독 배경
    private static final int C_TAB_BAR   = 0xFF121212; // 탭바 배경
    private static final int C_TAB_ACT   = 0xFF1A3A5C; // 활성 탭
    private static final int C_TAB_DIS   = 0xFF1A1A1A; // 비활성 탭(모듈 없음)
    private static final int C_TAB_HOV   = 0xFF252525; // 호버 탭
    private static final int C_ACCENT    = 0xFF4A9EFF; // 액센트
    private static final int C_SPLIT     = 0xFF2A2A2A; // 분할선
    private static final int C_TOOLBAR   = 0xFF1A1A1A; // 툴바 배경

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
    private FlowLayout leftDockContainer;
    private FlowLayout rightDockContainer;

    // ── 탭바 컨테이너 참조 ──────────────────
    private FlowLayout leftTabBarContainer;
    private FlowLayout leftTopTabBarContainer;
    private FlowLayout leftBottomTabBarContainer;
    private FlowLayout rightTabBarContainer;
    private FlowLayout rightTopTabBarContainer;
    private FlowLayout rightBottomTabBarContainer;

    // ── 독 콘텐츠 영역 참조 ─────────────
    private FlowLayout leftContentArea;
    private FlowLayout leftTopContentArea;
    private FlowLayout leftBottomContentArea;
    private FlowLayout rightContentArea;
    private FlowLayout rightTopContentArea;
    private FlowLayout rightBottomContentArea;

    public BuildPaliOwoMainScreen() {
        super(Text.translatable("gui.screen.ide"));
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

    private final BuildPaliHeaderBar headerBarManager = new BuildPaliHeaderBar(this);
    private final BuildPaliStatusBar statusBarManager = new BuildPaliStatusBar();
    private final BuildPaliActivitySidebar activitySidebarManager = new BuildPaliActivitySidebar();

    @Override
    protected void build(FlowLayout root) {
        root.surface(Surface.BLANK);
        root.sizing(Sizing.fill(100), Sizing.fill(100));
        root.padding(Insets.of(0));

        // ── 1. 상단바 (BuildPaliHeaderBar 독립 관리: Undo, Redo, Search, ⚙️ Settings, ❌ Close) ──
        root.child(headerBarManager.createHeaderBar());

        // ── 2. 바디 (좌측 액티비티바 + 좌독 + 센터 뷰포트 + 우독 + 우측 액티비티바) ──
        FlowLayout body = Containers.horizontalFlow(Sizing.fill(100), Sizing.fill());
        body.surface(Surface.BLANK).padding(Insets.of(0));

        body.child(activitySidebarManager.createLeftActivityBar());
        leftDockContainer = activitySidebarManager.createLeftDockContainer();
        body.child(leftDockContainer);

        // 중앙 (투명 — 게임 세계 / 기존 패널 콘텐츠 보임)
        body.child(Components.label(Text.literal(" "))
                .sizing(Sizing.fill(), Sizing.fill()));

        rightDockContainer = activitySidebarManager.createRightDockContainer();
        body.child(rightDockContainer);
        body.child(activitySidebarManager.createRightActivityBar());

        root.child(body);

        // ── 3. 하단 상태 표시줄 (BuildPaliStatusBar 독립 관리: 선택 영역, 좌표, FPS) ──
        root.child(statusBarManager.createStatusBar());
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
            BuildPaliSettingsModal modal = new BuildPaliSettingsModal(this);
            uiAdapter.rootComponent.child(modal.buildModal());
        }
    }

    private final BuildPaliDockManager dockManager = new BuildPaliDockManager(this);

    private void rebuildAllDockTabs() {
        dockManager.rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
    }

    // ══════════════════════════════════════════════════
    //  렌더링 (패널 콘텐츠 먼저, owo-lib 크롬 나중)
    // ══════════════════════════════════════════════════

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // 1. 바닐라: 기존 패널/탭 콘텐츠 렌더링 (탭바도 여전히 그리지만 owo가 덮음)
        if (renderDispatcher != null) {
            if (this.client != null && this.client.player != null)
                InventorySyncManager.checkForExternalChanges(this.client.player);
            renderDispatcher.dispatch(context, mouseX, mouseY, delta,
                    guiStateManager, allTabManagers, inventoryPanel);
        }
        // 2. owo-lib: 툴바 + 독 탭바 + 독 배경 크롬 렌더링
        super.render(context, mouseX, mouseY, delta);

        // 3. 플로팅 툴팁 레이어 렌더링
        dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.FloatingTooltipManager.render(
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

        lifecycleManager = new GuiLifecycleManager(this.client);
        lifecycleManager.initialize(this.width, this.height);
        guiStateManager = lifecycleManager.getStateManager();
        PanelConfig.Config config = lifecycleManager.getConfig();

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

        // 탭 매니저 준비 후 탭바 버튼 채우기
        rebuildAllDockTabs();

        LOGGER.info("BuildPaliOwoMainScreen initialized");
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
        int cx = LEFT_W, cy = TOOLBAR_H;
        int cw = this.width - LEFT_W - RIGHT_W;
        int ch = this.height - TOOLBAR_H;
        var tabList = Arrays.asList(allTabManagers);
        return super.mouseScrolled(mx, my, h, v) ||
               inputDispatcher.handleMouseScroll(mx, my, v, cx, cy, cw, ch, tabList);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return super.keyPressed(keyCode, scanCode, modifiers) ||
               inputDispatcher.handleKeyPress(keyCode, scanCode, modifiers);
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
            case "set"      -> (net.minecraft.client.gui.screen.Screen)(Object) new OwoSettingsScreen(this);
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
