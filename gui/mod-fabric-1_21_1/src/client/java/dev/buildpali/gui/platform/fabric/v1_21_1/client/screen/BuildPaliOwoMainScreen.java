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

import java.util.ArrayList;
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
    private net.minecraft.client.gl.Framebuffer settingsBgFbo; // 설정 모달 배경(에디터 디밍) 오프스크린 타겟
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

    // ── SRP 전용 매니저 (Dedicated Managers) ──
    private final BuildPaliCommandDropdownManager dropdownManager = new BuildPaliCommandDropdownManager();
    private final BuildPaliModalCoordinator modalCoordinator = new BuildPaliModalCoordinator();

    // ── 스플리터 드래그 리사이징 상태 ──
    private enum DraggingSplitter { NONE, LEFT, RIGHT }
    private DraggingSplitter draggingSplitter = DraggingSplitter.NONE;

    public BuildPaliOwoMainScreen() {
        super(Text.translatable("gui.screen.ide"));
        this.statusBarManager = new BuildPaliStatusBar();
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
        MATERIAL_PAINT,
        GENERATE,
        SELECTION,
        TERRAIN,
        MASK
    }
    private LeftToolMenu leftToolMenu = LeftToolMenu.EDIT_CORE;
    private DockContext activeDockContext = DockContext.RIGHT_PANEL;
    private DockablePanel.PanelType activeRightPanelType = DockablePanel.PanelType.PROPERTIES;

    @Override
    protected void build(FlowLayout root) {
        ensureSidebarManager();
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

        // 1. 바닐라 패널 콘텐츠 (설정 모달이 열리면 에디터를 그리지 않는다 —
        //    MC 텍스트 배칭으로 에디터 텍스트가 모달 위로 새어나오는 문제를 원천 차단)
        boolean settingsOpen = modalCoordinator.isSettingsOpen();
        if (renderDispatcher != null && !settingsOpen) {
            if (this.client != null && this.client.player != null)
                InventorySyncManager.checkForExternalChanges(this.client.player);
            renderDispatcher.dispatch(context, mouseX, mouseY, delta,
                    guiStateManager, allTabManagers, inventoryPanel,
                    activitySidebarManager.getLeftActivityWidth(),
                    activitySidebarManager.getLeftDockWidth(),
                    activitySidebarManager.getRightDockWidth(),
                    activitySidebarManager.getRightActivityWidth());
        }

        try {
            context.disableScissor();
        } catch (Exception ignored) {
        }

        if (settingsOpen) {
            // 에디터를 오프스크린 FBO에 렌더 → 텍스처로 구워(텍스트 포함) 어둡게 틴트 합성 → 모달 crisp.
            renderEditorDimmedThenModal(context, mouseX, mouseY, delta);
        } else {
            // 2. owo-lib 크롬(상단바/사이드바/하단바)
            super.render(context, mouseX, mouseY, delta);
        }

        // 3. 플로팅 툴팁 레이어 렌더링
        WidgetTooltipManager.renderFloatingTooltip(
                context, this.textRenderer, this.width, this.height);
    }

    /** 설정 모달 배경: 에디터를 오프스크린 FBO에 렌더한 뒤 텍스처로 어둡게 합성하고, 그 위에 모달만 선명히 그린다. */
    private void renderEditorDimmedThenModal(DrawContext context, int mouseX, int mouseY, float delta) {
        var mc = this.client;
        if (mc == null) { super.render(context, mouseX, mouseY, delta); return; }
        var window = mc.getWindow();
        int fbw = window.getFramebufferWidth();
        int fbh = window.getFramebufferHeight();
        try {
            if (settingsBgFbo == null) {
                settingsBgFbo = new net.minecraft.client.gl.SimpleFramebuffer(fbw, fbh, true, MinecraftClient.IS_SYSTEM_MAC);
            } else if (settingsBgFbo.textureWidth != fbw || settingsBgFbo.textureHeight != fbh) {
                settingsBgFbo.resize(fbw, fbh, MinecraftClient.IS_SYSTEM_MAC);
            }

            // 1) 에디터를 FBO에 렌더
            settingsBgFbo.setClearColor(0.03f, 0.03f, 0.04f, 1.0f);
            settingsBgFbo.clear(MinecraftClient.IS_SYSTEM_MAC);
            settingsBgFbo.beginWrite(true);
            if (renderDispatcher != null) {
                if (mc.player != null) InventorySyncManager.checkForExternalChanges(mc.player);
                renderDispatcher.dispatch(context, mouseX, mouseY, delta,
                        guiStateManager, allTabManagers, inventoryPanel,
                        activitySidebarManager.getLeftActivityWidth(),
                        activitySidebarManager.getLeftDockWidth(),
                        activitySidebarManager.getRightDockWidth(),
                        activitySidebarManager.getRightActivityWidth());
            }
            try { context.disableScissor(); } catch (Exception ignored) {}
            super.render(context, mouseX, mouseY, delta);
            context.draw(); // 배칭된 에디터 텍스트/버텍스를 FBO에 flush(텍스처로 구움)

            // 2) 메인 프레임버퍼 복귀
            mc.getFramebuffer().beginWrite(true);

            // 3) FBO 텍스처를 어둡게 틴트해 전체 화면 합성(텍스트도 함께 균일 디밍)
            drawDimmedTexture(context, settingsBgFbo.getColorAttachment(), 0.30f);
        } catch (Throwable e) {
            LOGGER.error("settings bg fbo render failed, fallback to flat dim", e);
            com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
            context.fill(0, 0, this.width, this.height, 0xE60A0A0F);
        }

        // 4) 모달만 선명히 위에 그린다.
        //    owo 어댑터가 정상 렌더 시 하는 전체화면 base scissor를 여기서도 세팅해야
        //    ScrollContainer의 뷰포트 scissor가 정상 동작한다(미설정 시 스크롤 내용이 상/하로 새어나옴).
        var overlay = modalCoordinator.getSettingsOverlay();
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        if (overlay != null) {
            com.mojang.blaze3d.platform.GlStateManager._enableScissorTest();
            com.mojang.blaze3d.platform.GlStateManager._scissorBox(0, 0, window.getFramebufferWidth(), window.getFramebufferHeight());
            var owoCtx = io.wispforest.owo.ui.core.OwoUIDrawContext.of(context);
            overlay.draw(owoCtx, mouseX, mouseY, delta, delta);
            context.draw();
            com.mojang.blaze3d.platform.GlStateManager._disableScissorTest();
        } else {
            context.draw();
        }
    }

    /** 주어진 GL 텍스처(FBO 컬러)를 화면 전체에 밝기 배수 tint로 그린다. FBO 텍스처는 상하 반전이므로 v를 뒤집는다. */
    private void drawDimmedTexture(DrawContext context, int glTexId, float brightness) {
        com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionTexColorProgram);
        com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0, glTexId);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
        int c = Math.max(0, Math.min(255, (int) (brightness * 255)));
        org.joml.Matrix4f mat = context.getMatrices().peek().getPositionMatrix();
        int w = this.width, h = this.height;
        var tess = net.minecraft.client.render.Tessellator.getInstance();
        var bb = tess.begin(net.minecraft.client.render.VertexFormat.DrawMode.QUADS,
                net.minecraft.client.render.VertexFormats.POSITION_TEXTURE_COLOR);
        bb.vertex(mat, 0, 0, 0).texture(0f, 1f).color(c, c, c, 255);
        bb.vertex(mat, 0, h, 0).texture(0f, 0f).color(c, c, c, 255);
        bb.vertex(mat, w, h, 0).texture(1f, 0f).color(c, c, c, 255);
        bb.vertex(mat, w, 0, 0).texture(1f, 1f).color(c, c, c, 255);
        net.minecraft.client.render.BufferRenderer.drawWithGlobalProgram(bb.end());
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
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
        } else if (modalCoordinator.isSettingsOpen()) {
            // Window resize (min/max) re-runs init(); root is rebuilt so the modal
            // attached to the old root gets detached. Drop the stale modal and reopen on the new root.
            modalCoordinator.closeSettingsModal();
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
        if (modalCoordinator.isAnyModalOpen()) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        if (button == 0 && activitySidebarManager != null) {
            int leftSplitterX = activitySidebarManager.getLeftReservedWidth();
            if (!activitySidebarManager.isLeftDockCollapsed() && Math.abs(mouseX - leftSplitterX) <= 6) {
                draggingSplitter = DraggingSplitter.LEFT;
                return true;
            }
            int rightSplitterX = this.width - activitySidebarManager.getRightReservedWidth();
            if (!activitySidebarManager.isRightDockCollapsed() && Math.abs(mouseX - rightSplitterX) <= 6) {
                draggingSplitter = DraggingSplitter.RIGHT;
                return true;
            }
        }

        var tabList = Arrays.asList(allTabManagers);
        return super.mouseClicked(mouseX, mouseY, button) ||
               inputDispatcher.handleMouseClick(mouseX, mouseY, button, tabList);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (modalCoordinator.isAnyModalOpen()) {
            return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        }

        if (draggingSplitter == DraggingSplitter.LEFT && activitySidebarManager != null) {
            int newWidth = (int) mouseX - activitySidebarManager.getLeftActivityWidth();
            activitySidebarManager.setLeftDockWidth(newWidth);
            return true;
        } else if (draggingSplitter == DraggingSplitter.RIGHT && activitySidebarManager != null) {
            int newWidth = this.width - (int) mouseX - activitySidebarManager.getRightActivityWidth();
            activitySidebarManager.setRightDockWidth(newWidth);
            return true;
        }

        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel
                .handleMouseDrag(mouseX, mouseY)) return true;
        var tabList = Arrays.asList(allTabManagers);
        return super.mouseDragged(mouseX, mouseY, button, dx, dy) ||
               inputDispatcher.handleMouseDrag(mouseX, mouseY, button, tabList);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingSplitter != DraggingSplitter.NONE) {
            draggingSplitter = DraggingSplitter.NONE;
            return true;
        }

        if (modalCoordinator.isAnyModalOpen()) {
            return super.mouseReleased(mouseX, mouseY, button);
        }

        if (dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel
                .handleMouseRelease(mouseX, mouseY, button)) return true;
        var tabList = Arrays.asList(allTabManagers);
        return super.mouseReleased(mouseX, mouseY, button) ||
               inputDispatcher.handleMouseRelease(mouseX, mouseY, button, tabList);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (modalCoordinator.isAnyModalOpen()) {
            return super.mouseScrolled(mx, my, h, v);
        }

        // 드롭다운이 열려있을 때 마우스 휠 스크롤로 추천 항목 선택 이동
        if (dropdownManager.isOpen()) {
            if (v < 0) {
                dropdownManager.navigate(1);
                return true;
            } else if (v > 0) {
                dropdownManager.navigate(-1);
                return true;
            }
        }
        var tabList = Arrays.asList(allTabManagers);
        return super.mouseScrolled(mx, my, h, v) ||
               inputDispatcher.handleMouseScroll(mx, my, v, tabList);
    }


    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // 단축키 리바인드 리스닝: 설정 모달이 키 입력을 대기 중이면 최우선으로 캡처한다.
        if (modalCoordinator.isSettingsOpen()
                && dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel.isListening()) {
            if (dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel.handleRebindKey(keyCode, modifiers)) {
                return true;
            }
        }

        if (keyCode == 256) { // ESC
            if (closeTransientModals()) {
                return true;
            }
        }

        // ⬇ 아래 방향키 (264 / GLFW_KEY_DOWN)
        if (keyCode == 264 && dropdownManager.isOpen()) {
            dropdownManager.navigate(1);
            return true;
        }

        // ⬆ 위 방향키 (265 / GLFW_KEY_UP)
        if (keyCode == 265 && dropdownManager.isOpen()) {
            dropdownManager.navigate(-1);
            return true;
        }

        // 엔터 키: 드롭다운 추천 항목이 선택되어 있으면 해당 항목 즉시 실행
        if (dropdownManager.isOpen() && dropdownManager.getSelectedItem() != null && (keyCode == 257 || keyCode == 335)) {
            var selected = dropdownManager.getSelectedItem();
            dropdownManager.closeDropdown();
            if (headerBarManager != null) {
                headerBarManager.executeCommand(selected.command());
            }
            return true;
        }

        // 엔터 키: 상단바 인라인 입력창에 포커스가 있거나 커맨드 팔레트 모달이 열려있을 때 즉시 실행
        if (headerBarManager != null && headerBarManager.isInputFocused() && (keyCode == 257 || keyCode == 335)) {
            headerBarManager.executeCurrentInput();
            return true;
        }
        if (modalCoordinator.isCommandPaletteOpen() && (keyCode == 257 || keyCode == 335)) {
            modalCoordinator.runCommandPaletteQuery();
            return true;
        }

        // Ctrl+P: 메인 스크린 안에서 Spotlight 커맨드 팔레트 모달 열기
        if (keyCode == 80 && (modifiers & 0x2) != 0) { // P key + Ctrl
            openCommandPalette();
            return true;
        }

        // Ctrl+K: 상단바 인라인 검색창으로 즉시 포커스 이동
        if (keyCode == 75 && (modifiers & 0x2) != 0) { // K key + Ctrl
            if (headerBarManager != null) {
                headerBarManager.focusInput();
                return true;
            }
        }

        // / (슬래시): 모달이나 다른 텍스트 입력창이 비활성일 때 상단바 인라인 입력창 포커스
        if (keyCode == 47 && (modifiers == 0) && (headerBarManager != null && !headerBarManager.isInputFocused())
                && !modalCoordinator.isAnyModalOpen()) {
            headerBarManager.focusInput();
            return true;
        }
        
        return super.keyPressed(keyCode, scanCode, modifiers) ||
               inputDispatcher.handleKeyPress(keyCode, scanCode, modifiers);
    }


    public void openCommandPalette() {
        openCommandPalette("bp ");
    }

    public void openCommandPalette(String initialQuery) {
        dropdownManager.closeDropdown();
        modalCoordinator.openCommandPaletteModal(this, uiAdapter != null ? uiAdapter.rootComponent : null, initialQuery);
    }

    public void rebuildSettingsDetail() { modalCoordinator.rebuildSettingsDetail(); }

    public void openSettingsModal() {
        dropdownManager.closeDropdown();
        modalCoordinator.openSettingsModal(this, uiAdapter != null ? uiAdapter.rootComponent : null);
        // 동적 추가된 모달 오버레이가 화면 크기/절대위치를 제대로 받도록 전체 트리를 재-레이아웃한다.
        if (uiAdapter != null) uiAdapter.inflateAndMount();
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

    public void updateCommandDropdown(String query) {
        dropdownManager.updateDropdown(uiAdapter != null ? uiAdapter.rootComponent : null, this.width, query, cmd -> {
            if (headerBarManager != null) {
                headerBarManager.executeCommand(cmd);
            }
        });
    }

    public void closeCommandDropdown() {
        dropdownManager.closeDropdown();
    }

    private boolean closeTransientModals() {
        if (dropdownManager.isOpen()) {
            dropdownManager.closeDropdown();
            return true;
        }
        return modalCoordinator.closeTransientModals();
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
        if (activitySidebarManager != null) {
            activitySidebarManager.ensureLeftDockVisible();
        }
        updateBodyLayoutWidths();

        if (dockManager != null && dockManager.switchLeftToolContext(menu)) {
            if (headerBarManager != null) headerBarManager.rebuild();
            restyleButtons();
            return;
        }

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

        if ("right".equals(dockName)) {
            DockablePanel newPanel = new DockablePanel(panelType, 300, 400);
            manager.addTab(panelType.displayName, newPanel, true);
            manager.setActiveTab(manager.getTabs().size() - 1);
            activeRightPanelType = panelType;
            rebuildAllDockTabs();
            if (headerBarManager != null) headerBarManager.rebuild();
            restyleButtons();
            return;
        }

        if ("left".equals(dockName) && !tabs.isEmpty()) {
            manager.setActiveTab(0);
            activeDockContext = DockContext.LEFT_TOOL;
            rebuildAllDockTabs();
            if (headerBarManager != null) headerBarManager.rebuild();
            restyleButtons();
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
        // 반응형: 좁은 화면에서 좌/우 독이 넘쳐 우측 패널이 화면 밖으로 밀리지 않도록
        // 실제 화면 폭에 맞춰 독 폭을 먼저 축소한다.
        activitySidebarManager.fitToScreenWidth(this.width);
        int centerWidth = Math.max(0, this.width
            - activitySidebarManager.getLeftReservedWidth()
            - activitySidebarManager.getRightReservedWidth());
        centerViewportContainer.sizing(Sizing.fixed(centerWidth), Sizing.fill());
    }

    /** UI 배율(UiScale) 변경 시 전체 레이아웃을 재적용한다. 설정 슬라이더에서 호출. */
    public void onUiScaleChanged() {
        updateBodyLayoutWidths();
        rebuildAllDockTabs();
        if (headerBarManager != null) headerBarManager.rebuild();
        restyleButtons();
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
            if (settingsBgFbo != null) { settingsBgFbo.delete(); settingsBgFbo = null; }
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

    public void openOwoPanelScreen(String panelKey) {
        BuildPaliSubScreenRouter.routeToPanel(this, panelKey);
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
        return btn;
    }

    private ButtonComponent owoBtn(String label, String tooltip, String panelKey) {
        var btn = Components.button(Text.translatable("gui.button.plus", label),
                b -> openOwoPanelScreen(panelKey));
        size(btn, Sizing.fixed(label.length() * 6 + 18), Sizing.fixed(TOOLBAR_H - 8));
        tooltip(btn, Text.literal(tooltip + " (owo)"));
        return btn;
    }

    private ButtonComponent moduleBtn(String label, String tooltip,
            String panelKey, boolean available) {
        String lbl = available ? "✦" + label : "" + label;
        String tip = available ? tooltip + " (owo)"
                : tooltip + " — " +
                  ModuleAvailabilityRegistry.getOwoPanelRequiredModule(panelKey) + " 필요";
        var btn = Components.button(Text.literal(lbl), b -> openOwoPanelScreen(panelKey));
        size(btn, Sizing.fixed(label.length() * 6 + 18), Sizing.fixed(TOOLBAR_H - 8));
        tooltip(btn, Text.literal(tip));
        return btn;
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
