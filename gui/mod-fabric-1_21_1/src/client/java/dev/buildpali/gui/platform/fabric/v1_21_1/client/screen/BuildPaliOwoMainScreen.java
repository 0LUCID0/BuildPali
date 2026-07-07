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

    @Override
    protected void build(FlowLayout root) {
        root.surface(Surface.BLANK);
        root.sizing(Sizing.fill(100), Sizing.fill(100));
        root.padding(Insets.of(0));

        // ── 1. 툴바 ──────────────────────────────────
        FlowLayout toolbar = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fixed(TOOLBAR_H));
        toolbar.surface(Surface.flat(C_TOOLBAR));
        toolbar.padding(Insets.of(4, 6, 4, 6));
        toolbar.gap(3);
        buildToolbarContent(toolbar);
        root.child(toolbar);

        // ── 2. 바디 (좌독 + 센터 + 우독) ──────────────
        FlowLayout body = Containers.horizontalFlow(
                Sizing.fill(100), Sizing.fill(100));
        body.surface(Surface.BLANK).padding(Insets.of(0));

        // 좌측 독
        leftDockContainer = Containers.verticalFlow(
                Sizing.fixed(LEFT_W), Sizing.fill(100));
        leftDockContainer.surface(Surface.flat(C_BG_DARK)).padding(Insets.of(0));
        body.child(leftDockContainer);

        // 중앙 (투명 — 게임 세계 / 기존 패널 콘텐츠 보임)
        body.child(Components.label(Text.literal(" "))
                .sizing(Sizing.fill(), Sizing.fill()));

        // 우측 독
        rightDockContainer = Containers.verticalFlow(
                Sizing.fixed(RIGHT_W), Sizing.fill(100));
        rightDockContainer.surface(Surface.flat(C_BG_DARK)).padding(Insets.of(0));
        body.child(rightDockContainer);

        root.child(body);
    }

    // ── 툴바 내용 ─────────────────────────────────────

    private void buildToolbarContent(FlowLayout toolbar) {
        toolbar.child(w(iconBtn("↩", "실행 취소", b -> sendCmd("history undo"))));
        toolbar.child(w(iconBtn("↪", "다시 실행", b -> sendCmd("history redo"))));
        toolbar.child((Component)(Object) sep());
        toolbar.child(w(iconBtn("⎘", "복사",     b -> sendCmd("clip copy"))));
        toolbar.child(w(iconBtn("⎗", "붙여넣기", b -> sendCmd("clip paste"))));
        toolbar.child((Component)(Object) sep());

        toolbar.child((Component)(Object) owoBtn("선택",  "선택 도구",   "sel"));
        toolbar.child((Component)(Object) owoBtn("도형",  "도형 생성",   "shape"));
        toolbar.child((Component)(Object) owoBtn("편집",  "오퍼레이션",  "ops"));
        toolbar.child((Component)(Object) owoBtn("브러시","브러시",     "brush"));
        toolbar.child((Component)(Object) owoBtn("패턴",  "패턴 팔레트", "pat"));
        toolbar.child((Component)(Object) owoBtn("마스크","마스크",     "mask"));
        toolbar.child((Component)(Object) owoBtn("히스트","히스토리",   "hist"));
        toolbar.child((Component)(Object) owoBtn("📐",   "영역 정보",   "region"));
        toolbar.child((Component)(Object) owoBtn("⊕",    "복수 선택",   "multisel"));
        toolbar.child((Component)(Object) sep());

        toolbar.child((Component)(Object) moduleBtn("지형","지형 편집","trn",
                ModuleAvailabilityRegistry.isTerrainLoaded()));
        toolbar.child((Component)(Object) moduleBtn("AI","AI","ai",
                ModuleAvailabilityRegistry.isAiLoaded()));
        toolbar.child((Component)(Object) moduleBtn("I/O","3D I/O","io",
                ModuleAvailabilityRegistry.is3dioLoaded()));
        toolbar.child((Component)(Object) sep());

        // 스페이서
        toolbar.child(Components.label(Text.literal(" ")).sizing(Sizing.fill(), Sizing.content()));

        toolbar.child(w(iconBtn("💾", "빠른 저장", b -> sendCmd("schem save quicksave"))));
        toolbar.child((Component)(Object) owoBtn("⚙",  "설정",            "set"));
        toolbar.child((Component)(Object) owoBtn("⚡",  "도구 프리셋",    "preset"));
        toolbar.child((Component)(Object) owoBtn("📋", "클립보드 Gizmo", "clip"));
        toolbar.child((Component)(Object) owoBtn("🔧", "NBT 에디터",     "nbt"));
        toolbar.child((Component)(Object) owoBtn("🎬", "매크로",          "macro"));
        toolbar.child(ws(Components.button(Text.translatable("gui.button.close"), b -> close()),
                Sizing.fixed(22), Sizing.fixed(TOOLBAR_H - 8)));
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
    private void rebuildAllDockTabs() {
        if (tabStateManager == null) return;

        TabManager left        = tabStateManager.getTabManager("left");
        TabManager leftTop     = tabStateManager.getTabManager("leftTop");
        TabManager leftBottom  = tabStateManager.getTabManager("leftBottom");
        TabManager right       = tabStateManager.getTabManager("right");
        TabManager rightTop    = tabStateManager.getTabManager("rightTop");
        TabManager rightBottom = tabStateManager.getTabManager("rightBottom");

        // ── 좌측 독 내용 재구성 ──────────────────
        leftDockContainer.clearChildren();
        boolean isLeftSplit = !leftTop.getTabs().isEmpty() || !leftBottom.getTabs().isEmpty();
        if (!isLeftSplit) {
            leftTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            leftTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            leftDockContainer.child(leftTabBarContainer);

            leftContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            leftContentArea.surface(Surface.BLANK);
            leftContentArea.padding(Insets.of(4));
            leftContentArea.gap(3);
            leftDockContainer.child(leftContentArea);

            populateTabBar(leftTabBarContainer, left, LEFT_W);
            embedPanelContent(leftContentArea, left);
        } else {
            FlowLayout topSection = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(55));
            topSection.surface(Surface.BLANK);

            leftTopTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            leftTopTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            topSection.child(leftTopTabBarContainer);

            leftTopContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            leftTopContentArea.surface(Surface.BLANK);
            leftTopContentArea.padding(Insets.of(4));
            leftTopContentArea.gap(3);
            topSection.child(leftTopContentArea);
            leftDockContainer.child(topSection);

            FlowLayout splitLine = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(2));
            splitLine.surface(Surface.flat(C_SPLIT));
            leftDockContainer.child(splitLine);

            FlowLayout bottomSection = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(45));
            bottomSection.surface(Surface.BLANK);

            leftBottomTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            leftBottomTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            bottomSection.child(leftBottomTabBarContainer);

            leftBottomContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            leftBottomContentArea.surface(Surface.BLANK);
            leftBottomContentArea.padding(Insets.of(4));
            leftBottomContentArea.gap(3);
            bottomSection.child(leftBottomContentArea);
            leftDockContainer.child(bottomSection);

            populateTabBar(leftTopTabBarContainer, leftTop, LEFT_W);
            populateTabBar(leftBottomTabBarContainer, leftBottom, LEFT_W);
            embedPanelContent(leftTopContentArea, leftTop);
            embedPanelContent(leftBottomContentArea, leftBottom);
        }

        // ── 우측 독 내용 재구성 ──────────────────
        rightDockContainer.clearChildren();
        boolean isRightSplit = !rightTop.getTabs().isEmpty() || !rightBottom.getTabs().isEmpty();
        if (!isRightSplit) {
            rightTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            rightTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            rightDockContainer.child(rightTabBarContainer);

            rightContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            rightContentArea.surface(Surface.BLANK);
            rightContentArea.padding(Insets.of(4));
            rightContentArea.gap(3);
            rightDockContainer.child(rightContentArea);

            populateTabBar(rightTabBarContainer, right, RIGHT_W);
            embedPanelContent(rightContentArea, right);
        } else {
            FlowLayout topSection = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(55));
            topSection.surface(Surface.BLANK);

            rightTopTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            rightTopTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            topSection.child(rightTopTabBarContainer);

            rightTopContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            rightTopContentArea.surface(Surface.BLANK);
            rightTopContentArea.padding(Insets.of(4));
            rightTopContentArea.gap(3);
            topSection.child(rightTopContentArea);
            rightDockContainer.child(topSection);

            FlowLayout splitLine = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(2));
            splitLine.surface(Surface.flat(C_SPLIT));
            rightDockContainer.child(splitLine);

            FlowLayout bottomSection = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(45));
            bottomSection.surface(Surface.BLANK);

            rightBottomTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            rightBottomTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            bottomSection.child(rightBottomTabBarContainer);

            rightBottomContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            rightBottomContentArea.surface(Surface.BLANK);
            rightBottomContentArea.padding(Insets.of(4));
            rightBottomContentArea.gap(3);
            bottomSection.child(rightBottomContentArea);
            rightDockContainer.child(bottomSection);

            populateTabBar(rightTopTabBarContainer, rightTop, RIGHT_W);
            populateTabBar(rightBottomTabBarContainer, rightBottom, RIGHT_W);
            embedPanelContent(rightTopContentArea, rightTop);
            embedPanelContent(rightBottomContentArea, rightBottom);
        }
    }

    /**
     * 활성 탭에 owo 패널 콘텐츠를 임베딩한다.
     * owo 동등 패널이 없으면 투명(바닐라 통과)으로 유지한다.
     */
    private void embedPanelContent(FlowLayout contentArea, TabManager manager) {
        if (contentArea == null || manager == null) return;
        contentArea.clearChildren();

        int idx = manager.getActiveTabIndex();
        if (idx < 0 || idx >= manager.getTabs().size()) return;
        TabManager.Tab tab = manager.getTabs().get(idx);
        if (tab == null || tab.disabled || tab.panel == null) return;

        BaseOwoEditorPanel owoPanel = createOwoPanelFor(tab.panel.panelType);
        if (owoPanel != null) {
            // owo 패널 임베딩 — vanilla WorldEditorPanelRenderer 스킵
            tab.panel.skipWorldEditorContent = true;
            owoPanel.buildContentEmbedded(contentArea, this::rebuildAllDockTabs);
        } else {
            // owo 동등 없음 (INVENTORY, CREATIVE 등) — 바닐라 렌더링 통과
            tab.panel.skipWorldEditorContent = false;
        }
    }

    /**
     * DockablePanel.PanelType → 해당하는 owo 패널 인스턴스.
     * null이면 owo 동등 없음 (바닐라 그대로 사용).
     */
    private BaseOwoEditorPanel createOwoPanelFor(DockablePanel.PanelType type) {
        if (type == null) return null;
        return switch (type) {
            case SHAPE     -> new OwoShapeScreen(this);
            case SELECTION -> new OwoSelectionScreen(this);
            case CLIPBOARD -> new OwoClipboardScreen(this);
            case HISTORY   -> new OwoHistoryScreen(this);
            case TERRAIN   -> new OwoTerrainScreen(this);
            case AI        -> new OwoAiScreen(this);
            case IO        -> new OwoIoScreen(this);
            case SETTINGS  -> new OwoSettingsScreen(this);
            // Phase B 도킹 통합 — 이전에는 BuildPaliCommandScreen 툴바 오버레이로만 접근 가능
            case OPERATIONS  -> new OwoOperationsScreen(this);
            case BRUSH       -> new OwoBrushScreen(this);
            case MASK        -> new OwoMaskScreen(this);
            case PATTERN     -> new OwoPatternScreen(this);
            case REGION_INFO -> new OwoRegionInfoScreen(this);
            case GENERATE    -> new OwoGenerateScreen(this);
            case BIOME       -> new OwoBiomeScreen(this);
            // INVENTORY, CREATIVE, PROPERTIES, MONITORING, NBT_EDITOR 등 → 바닐라 유지
            default        -> null;
        };
    }

    /**
     * 하나의 탭바 컨테이너를 채운다.
     * @param container 탭바 FlowLayout
     * @param manager   대상 TabManager (null이면 no-op)
     * @param dockWidth 독 너비 (탭 너비 계산용)
     */
    private void populateTabBar(FlowLayout container, TabManager manager, int dockWidth) {
        if (container == null || manager == null) return;
        container.clearChildren();

        List<TabManager.Tab> tabs = manager.getTabs();
        if (tabs.isEmpty()) return;

        // 탭 너비: 독 너비 / 탭 수, 최소 30px
        int numTabs = tabs.size();
        int tabW    = Math.max(30, (dockWidth - 2) / numTabs);

        for (int i = 0; i < numTabs; i++) {
            final int idx      = i;
            final TabManager manager_ = manager; // effectively final
            TabManager.Tab tab = tabs.get(i);

            boolean active   = manager.getActiveTabIndex() == i;
            boolean disabled = tab.disabled;

            // 라벨: 활성 강조, 비활성 잠금 아이콘
            String lbl = disabled ? "🔒" + shorten(tab.name, 5)
                        : (active ? "●" + shorten(tab.name, 6)
                                  : shorten(tab.name, 7));

            var btn = Components.button(Text.literal(lbl), b -> {
                if (disabled) {
                    String mod = tab.requiredModule != null
                            ? tab.requiredModule : "알 수 없음";
                    if (this.client != null && this.client.player != null)
                        this.client.player.sendMessage(
                            Text.translatable("gui.module.required", mod), true);
                } else {
                    manager_.setActiveTab(idx);
                    rebuildAllDockTabs(); // 활성 표시 갱신
                }
            });

            size(btn, Sizing.fixed(tabW), Sizing.fixed(TAB_H));
            tooltip(btn, Text.literal(disabled
                    ? "🔒 " + tab.name + " — " + tab.requiredModule + " 필요"
                    : tab.name));

            container.child(w(btn));
        }
    }

    /** 탭 이름 길이 제한 */
    private String shorten(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : s.substring(0, maxLen - 1) + "…";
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
}
