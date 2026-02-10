package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.List;


/**
 * BuildPali GUI 메인 화면 - IDE 스타일 탭/패널 레이아웃
 *
 * ============================================================
 * 아키텍처 구조:
 * ============================================================
 *
 * 1. TabManager (탭 UI 컨테이너)
 *    - 역할: 탭 바 렌더링, 탭 추가/제거/전환, 도킹, 리사이징
 *    - 위치: 화면 상단/하단 (상하 분할 지원)
 *    - 포커싱: 시각적 강조 (파란색 테두리)
 *
 * 2. DockablePanel (패널 컨테이너)
 *    - 역할: 패널 위치/크기 관리, 배경 렌더링, 핸들러 호출
 *    - 타입: INVENTORY, CREATIVE, PROPERTIES, NBT_EDITOR 등
 *    - 도킹: left, right, leftTop, leftBottom, rightTop, rightBottom
 *
 * 3. 기능 핸들러/렌더러 (비즈니스 로직 분리)
 *    - PanelContentRenderer: 인벤토리/크리에이티브 콘텐츠 렌더링
 *    - InventoryClickHandler: 인벤토리 클릭 로직 (아이템 이동, 분할 등)
 *    - ComponentEditor: 속성 편집 기능 (NBT/컴포넌트 수정)
 *    - PlayerMannequinRenderer: 3D 마네킹 렌더링
 *    - ContextMenuRenderer: 우클릭 컨텍스트 메뉴
 *
 * ============================================================
 * 레이아웃:
 * ============================================================
 *
 * ┌─────────────────────────────────────────────────────┐
 * │ [메뉴 바: 도구, 창, 설정]                           │ ← TOOLBAR (40px)
 * ├──────────┬────────────────────────┬─────────────────┤
 * │[L탭]     │                        │         [R탭]   │ ← TAB_BAR (26px)
 * ├──────────┤  중앙 뷰포트           ├─────────────────┤
 * │          │  (마인크래프트 화면)   │                 │
 * │ 좌측패널 │                        │    우측 패널    │
 * │(인벤토리)│  - 카메라 이동         │ (크리에이티브)  │
 * │          │  - NoClip 모드         │                 │
 * │          │  - Zoom                │                 │
 * ├──────────┤                        ├─────────────────┤
 * │[L탭하단] │                        │      [R탭하단]  │
 * ├──────────┤                        ├─────────────────┤
 * │ 하단패널 │                        │   하단 패널     │
 * │(속성편집)│                        │                 │
 * └──────────┴────────────────────────┴─────────────────┘
 *
 * ============================================================
 * 이벤트 흐름:
 * ============================================================
 *
 * 사용자 클릭
 *   ↓
 * BuildPaliGuiScreen.mouseClicked()
 *   ↓
 * TabManager.handleTabClick() → 탭 전환/닫기
 *   ↓
 * DockablePanel.isMouseOver() → 패널 클릭 감지
 *   ↓
 * 패널 타입별 핸들러 호출:
 *   - INVENTORY → InventoryClickHandler.handleSlotClick()
 *   - CREATIVE → PanelContentRenderer.handleCreativeItemClick()
 *   - PROPERTIES → ComponentEditor.handleClick()
 *
 * ============================================================
 */
@Environment(EnvType.CLIENT)
public class BuildPaliGuiScreen extends Screen {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-client");

    // ========== 레이아웃 설정 ==========

    private static final int LEFT_PANEL_WIDTH = 205;
    private static final int RIGHT_PANEL_WIDTH = 200;
    private static final int TOOLBAR_HEIGHT = 40;
    private static final int TAB_BAR_HEIGHT = 26; // 탭 바 높이

    // ========== 카메라/줌 설정 (GuiStateManager에서 관리) ==========
    // zoom, lastMouseX, lastMouseY, isNoClip는 guiStateManager에서 관리

    // ========== 인벤토리 드래그 상태 (GuiStateManager에서 관리) ==========
    // dragState는 guiStateManager.dragState로 접근
    // 개수 선택, 분할 드래그, 우클릭 드래그 등은 guiStateManager에서 관리

    // 패널
    private DockablePanel inventoryPanel;
    private DockablePanel creativePanel;
    private DockablePanel draggingPanel = null;
    private DockablePanel resizingPanel = null;
    private ResizeEdge resizingEdge = null;
    private static final int DOCK_LEFT = 0;
    private static final int DOCK_RIGHT = 1;
    private static final int DOCK_FLOATING = 2;
    private static final int DOCK_LEFT_TOP = 3;
    private static final int DOCK_LEFT_BOTTOM = 4;
    private static final int DOCK_RIGHT_TOP = 5;
    private static final int DOCK_RIGHT_BOTTOM = 6;
    private long lastClickTime = 0;
    private double lastClickX = 0;
    private double lastClickY = 0;

    // 설정
    private PanelConfig.Config config;

    // ========== 모듈화된 핸들러/관리자 ==========
    private GuiStateManager guiStateManager;
    private CameraController cameraController;
    private TabDragHandler tabDragHandler;
    private MenuHandler menuHandler;

    // 플레이어 마네킹 회전 (GuiStateManager에서 관리)
    private float playerMannequinYaw = 0.0f;

    // 마우스 커서 고정 상태 (GuiStateManager에서 관리)
    // isDraggingMannequin, lastDragMouseX, isMouseLocked는 guiStateManager에서 관리

    // 탭 관리자
    private TabManager leftTabManager;
    private TabManager rightTabManager;
    private TabManager leftTopTabManager;
    private TabManager leftBottomTabManager;
    private TabManager rightTopTabManager;
    private TabManager rightBottomTabManager;

    // 메뉴 상태 (GuiStateManager에서 관리)
    // openedMenuIndex는 guiStateManager에서 관리
    // 포커싱 추적 (속성 자동 업데이트용)
    private int lastFocusedSlot = -1;
    private ItemStack lastFocusedItem = ItemStack.EMPTY; // 포커싱된 슬롯의 아이템 추적


    public BuildPaliGuiScreen() {
        super(Text.literal("BuildPali IDE"));
    }

    /**
     * 마우스 커서를 화면 중앙에 고정
     */
    private void lockMouse() {
        if (this.client == null || this.client.getWindow() == null || guiStateManager.isMouseLocked) return;

        long window = this.client.getWindow().getHandle();
        org.lwjgl.glfw.GLFW.glfwSetInputMode(window, org.lwjgl.glfw.GLFW.GLFW_CURSOR, org.lwjgl.glfw.GLFW.GLFW_CURSOR_DISABLED);
        guiStateManager.isMouseLocked = true;
        LOGGER.info("Mouse locked");
    }

    /**
     * 마우스 커서 고정 해제
     */
    private void unlockMouse() {
        if (this.client == null || this.client.getWindow() == null || !guiStateManager.isMouseLocked) return;

        long window = this.client.getWindow().getHandle();
        org.lwjgl.glfw.GLFW.glfwSetInputMode(window, org.lwjgl.glfw.GLFW.GLFW_CURSOR, org.lwjgl.glfw.GLFW.GLFW_CURSOR_NORMAL);
        guiStateManager.isMouseLocked = false;
        LOGGER.info("Mouse unlocked");
    }

    @Override
    protected void init() {
        super.init();

        // 마네킹의 초기 회전각을 정면(0도)로 설정
        playerMannequinYaw = 0.0f;

        // 설정 로드
        config = PanelConfig.load();

        // ========== 모듈 초기화 ==========
        if (guiStateManager == null) {
            guiStateManager = new GuiStateManager();
        }
        if (cameraController == null) {
            cameraController = new CameraController(guiStateManager);
        }
        if (tabDragHandler == null) {
            tabDragHandler = new TabDragHandler(guiStateManager, this.width, this.height,
                TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH);
        }
        if (menuHandler == null) {
            menuHandler = new MenuHandler(guiStateManager);
        }

        // 좌측 패널: 인벤토리 (기본 도킹)
        // 탭 바 높이 포함
        int panelStartY = TOOLBAR_HEIGHT + TAB_BAR_HEIGHT;
        int panelHeight = this.height - panelStartY;

        PanelConfig.PanelData invData = config.panels.get("inventory");
        if (invData != null) {
            inventoryPanel = new DockablePanel("인벤토리", invData.width, invData.height,
                invData.x, invData.y, invData.dockMode, DockablePanel.PanelType.INVENTORY);
            inventoryPanel.splitRatio = invData.splitRatio;
        } else {
            inventoryPanel = new DockablePanel("인벤토리", RIGHT_PANEL_WIDTH,
                panelHeight, this.width - RIGHT_PANEL_WIDTH, panelStartY, DOCK_RIGHT, DockablePanel.PanelType.INVENTORY);
        }

        // 좌측 패널: 크리에이티브 (기본 도킹)
        PanelConfig.PanelData creativeData = config.panels.get("creative");
        if (creativeData != null) {
            creativePanel = new DockablePanel("크리에이티브", creativeData.width, creativeData.height,
                creativeData.x, creativeData.y, creativeData.dockMode, DockablePanel.PanelType.CREATIVE);
            creativePanel.splitRatio = creativeData.splitRatio;
        } else {
            creativePanel = new DockablePanel("크리에이티브", LEFT_PANEL_WIDTH,
                panelHeight, 0, panelStartY, DOCK_LEFT, DockablePanel.PanelType.CREATIVE);
        }

        // 탭 매니저 초기화
        leftTabManager = new TabManager();
        leftTabManager.addTab("크리에이티브", creativePanel, true);

        rightTabManager = new TabManager();
        rightTabManager.addTab("인벤토리", inventoryPanel, true);

        // 상하 분할용 탭 매니저
        leftTopTabManager = new TabManager();
        leftBottomTabManager = new TabManager();
        rightTopTabManager = new TabManager();
        rightBottomTabManager = new TabManager();

        // 속성 편집기는 우측 하단에 배치
        DockablePanel propertiesPanel = new DockablePanel("속성 편집", RIGHT_PANEL_WIDTH,
            panelHeight / 2, this.width - RIGHT_PANEL_WIDTH, panelStartY + panelHeight / 2,
            DOCK_RIGHT_BOTTOM, DockablePanel.PanelType.PROPERTIES);
        rightBottomTabManager.addTab("속성", propertiesPanel, false);

        // 닫기 버튼
        this.addDrawableChild(ButtonWidget.builder(
            Text.literal("X"),
            button -> this.close()
        ).dimensions(this.width - 30, 10, 20, 20).build());
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // 기본 배경 렌더링 비활성화
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    public boolean shouldRenderHud() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // 성능 모니터링 시작
        RenderingPerformanceMonitor.startFrame();
        MemoryProfiler.update();

       // 이벤트 배칭 처리
      EventBatcher.processBatch();

        // FOV 배율 설정
        CameraOffsetHelper.setFovMultiplier(guiStateManager.zoom);

        // 상단 툴바 배경
        RenderingPerformanceMonitor.startSection("Toolbar");
        context.fill(0, 0, this.width, TOOLBAR_HEIGHT, 0xFF1E1E1E);
        RenderingPerformanceMonitor.recordDrawCall();
        context.fill(0, TOOLBAR_HEIGHT - 1, this.width, TOOLBAR_HEIGHT, 0xFF3E3E3E);

        // 메뉴 바 렌더링
        menuHandler.renderMenuBar(context, mouseX, mouseY, this.textRenderer);

        // 중앙 뷰포트 영역 설정
        int centerX = LEFT_PANEL_WIDTH;
        int centerY = TOOLBAR_HEIGHT;
        int centerWidth = this.width - LEFT_PANEL_WIDTH - RIGHT_PANEL_WIDTH;
        int centerHeight = this.height - TOOLBAR_HEIGHT;

        // 뷰포트 테두리
        if (leftTabManager != null && !leftTabManager.getTabs().isEmpty()) {
            context.fill(centerX - 1, centerY, centerX, centerY + centerHeight, 0xFF3E3E3E);
        }
        if (rightTabManager != null && !rightTabManager.getTabs().isEmpty()) {
            context.fill(centerX + centerWidth, centerY, centerX + centerWidth + 1, centerY + centerHeight, 0xFF3E3E3E);
        }

        // 줌/플레이어 정보
        int infoY = this.height - 15;
        float zoomPercent = guiStateManager.zoom * 100f;
        StringBuilder zoomBuilder = ObjectPoolManager.acquireStringBuilder();
        zoomBuilder.append("Zoom: ");
        appendOneDecimal(zoomBuilder, zoomPercent);
        zoomBuilder.append('%');
        String zoomText = zoomBuilder.toString();
        ObjectPoolManager.releaseStringBuilder(zoomBuilder);
        context.drawTextWithShadow(this.textRenderer, zoomText, centerX + 10, infoY, 0xFFFFFF);

        if (this.client != null && this.client.player != null) {
            StringBuilder posBuilder = ObjectPoolManager.acquireStringBuilder();
            posBuilder.append("X:");
            appendOneDecimal(posBuilder, (float) this.client.player.getX());
            posBuilder.append(" Y:");
            appendOneDecimal(posBuilder, (float) this.client.player.getY());
            posBuilder.append(" Z:");
            appendOneDecimal(posBuilder, (float) this.client.player.getZ());
            String posText = posBuilder.toString();
            ObjectPoolManager.releaseStringBuilder(posBuilder);
            context.drawTextWithShadow(this.textRenderer, posText, centerX + 120, infoY, 0xFFFFFF);

            StringBuilder rotBuilder = ObjectPoolManager.acquireStringBuilder();
            rotBuilder.append("Yaw:");
            appendOneDecimal(rotBuilder, this.client.player.getYaw());
            rotBuilder.append("° Pitch:");
            appendOneDecimal(rotBuilder, this.client.player.getPitch());
            String rotText = rotBuilder.toString();
            ObjectPoolManager.releaseStringBuilder(rotBuilder);
            context.drawTextWithShadow(this.textRenderer, rotText, centerX + 320, infoY, 0xFFFFFF);
        }

        // 모든 탭과 패널 렌더링 (모듈화됨)
        PanelRenderer.renderAllPanels(context, mouseX, mouseY, delta, this.textRenderer,
            this.width, this.height, leftTabManager, rightTabManager,
            leftTopTabManager, leftBottomTabManager, rightTopTabManager, rightBottomTabManager,
            LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT);

        // 인벤토리 관련 추가 렌더링
        renderInventoryAndCreativeExtras(context, mouseX, mouseY);

        // 버튼 렌더링
        super.render(context, mouseX, mouseY, delta);

        // 위 컴포넌트들 위에 렌더링할 레이어
        ItemPropertiesPanel.render(context, this.textRenderer);
        FunctionalBlocksPanel.render(context, mouseX, mouseY, this.textRenderer);

        // 드래그 중인 아이템 렌더링
        RenderingModule.renderDraggedItem(context, guiStateManager.dragState.getStack(),
            mouseX, mouseY, this.textRenderer);

        // 컨텍스트 메뉴 렌더링
        ContextMenuRenderer.render(context, mouseX, mouseY, this.textRenderer);

        // 개수 선택 드래그 UI
        if (guiStateManager.isSelectingCount) {
            int[] slotPos = getSlotScreenPosition(guiStateManager.dragStartSlot);
            RenderingModule.renderCountSelection(context, guiStateManager.selectedCount,
                guiStateManager.dragStartSlot, slotPos, mouseX, mouseY, this.textRenderer);
        }

        // 좌클릭 드래그 분배 미리보기
        if (guiStateManager.dragStartSlotForSplit != -1 && guiStateManager.dragEndSlotForPreview != -1) {
            RenderingModule.renderDragSplitPreview(context, guiStateManager.dragState.getStack(),
                guiStateManager.dragStartSlotForSplit, guiStateManager.dragEndSlotForPreview,
                mouseX, mouseY, this.textRenderer);
        }

        // 탭 매니저 통합 확인
        consolidateTabManagers();

        // 포커싱 변경 시 속성 패널 업데이트
        updateFocusedPropertiesPanel();

        // 성능 모니터링 종료 및 통계
        RenderingPerformanceMonitor.endSection("Toolbar");
        RenderingPerformanceMonitor.endFrame();

       // 입력 지연 측정 완료
       InputLatencyMonitor.recordRender();

        // 성능 정보 표시 (디버그 모드)
        if (RenderingPerformanceMonitor.isEnabled()) {
            renderPerformanceStats(context);
        }
    }

    /**
     * 성능 통계 렌더링
     */
    private void renderPerformanceStats(DrawContext context) {
        int y = 50;
        int x = this.width - 200;

        StringBuilder sb = ObjectPoolManager.acquireStringBuilder();

       try {
            // FPS
            sb.append("FPS: ");
            appendOneDecimal(sb, RenderingPerformanceMonitor.getCurrentFPS());
            sb.append(" (Avg: ");
            appendOneDecimal(sb, RenderingPerformanceMonitor.getAverageFPS());
            sb.append(')');
            context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, 0xFFFFFF00);
            sb.setLength(0);

            // 프레임 시간
            y += 12;
            sb.append("Frame: ");
            appendTwoDecimals(sb, RenderingPerformanceMonitor.getFrameTimeMs());
            sb.append("ms");
            context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, 0xFFFFFF00);
            sb.setLength(0);

            // 드로우 콜
            y += 12;
            sb.append("Draw Calls: ").append(RenderingPerformanceMonitor.getDrawCallsThisFrame());
            context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, 0xFFFFFF00);
            sb.setLength(0);

            // 성능 등급
            y += 12;
            String gradeText = RenderingPerformanceMonitor.getPerformanceGrade();
            int gradeColor = gradeText.contains("A+") || gradeText.contains("A") ? 0xFF00FF00 : 0xFFFF0000;
            context.drawTextWithShadow(this.textRenderer, gradeText, x, y, gradeColor);

            // 메모리 사용량
            y += 12;
            sb.append("Mem: ").append(MemoryProfiler.getUsedMemoryMB()).append("MB (");
            appendOneDecimal(sb, MemoryProfiler.getMemoryUsagePercent());
            sb.append("%)");
            context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, 0xFF00FFFF);
            sb.setLength(0);

            // GC 상태
            y += 12;
            sb.append("GC: ").append(MemoryProfiler.getGCCount()).append(" (last ")
                .append(MemoryProfiler.getTimeSinceLastGC()).append("ms)");
            context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, 0xFF00FFFF);
            sb.setLength(0);

            // 객체 풀 통계
            y += 12;
            sb.append("Pool: ");
            appendOneDecimal(sb, ObjectPoolManager.getTotalReuseRate());
            sb.append("% reuse");
            context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, 0xFF00FF00);
           sb.setLength(0);

           // 렌더 캐시 통계
           y += 12;
           sb.append("Cache: ");
           appendOneDecimal(sb, RenderCacheManager.getHitRate() * 100);
           sb.append("% hit");
           context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, 0xFFFFAA00);
          sb.setLength(0);

          // 입력 지연 통계
          y += 12;
          float avgLatency = InputLatencyMonitor.getAverageLatency();
          sb.append("Latency: ");
          appendOneDecimal(sb, avgLatency);
          sb.append("ms");
          int latencyColor = avgLatency < 16 ? 0xFF00FF00 : (avgLatency < 33 ? 0xFFFFAA00 : 0xFFFF0000);
          context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, latencyColor);
          sb.setLength(0);

          // 이벤트 배칭 효율
          y += 12;
          float batchEff = EventBatcher.getBatchingEfficiency();
          sb.append("Batch: ");
          appendOneDecimal(sb, batchEff);
          sb.append("% (Q:");
          sb.append(EventBatcher.getQueueSize());
          sb.append(")");
          int batchColor = batchEff > 50 ? 0xFF00FF00 : (batchEff > 20 ? 0xFFFFAA00 : 0xFF888888);
          context.drawTextWithShadow(this.textRenderer, sb.toString(), x, y, batchColor);
       } finally {
            ObjectPoolManager.releaseStringBuilder(sb);
       }
    }

    private static void appendOneDecimal(StringBuilder sb, float value) {
        int whole = (int) value;
        int frac = Math.abs((int) (value * 10) % 10);
        sb.append(whole).append('.').append(frac);
    }

    private static void appendTwoDecimals(StringBuilder sb, float value) {
        int whole = (int) value;
        int frac = Math.abs((int) (value * 100) % 100);
        sb.append(whole).append('.');
        if (frac < 10) {
            sb.append('0');
        }
        sb.append(frac);
    }

    private static final int SLOT_SIZE = 18;
    private static final int SLOT_SPACING = 4;

    private void renderInventoryExtras(DrawContext context, DockablePanel panel) {
        if (this.client == null || this.client.player == null || panel == null) {
            return;
        }

        int inventoryStartX = panel.x + 10;
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + SLOT_SPACING)) + (SLOT_SIZE / 2);
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = panel.y + 75;

        PlayerMannequinRenderer.renderMannequin(context, mannequinX, mannequinY, 25.0f,
            this.client.player, playerMannequinYaw, this.client);

        int offhandSlotX = mannequinX - 63;
        int offhandSlotY = panel.y + 75 - 25;
        PanelContentRenderer.renderHandSwapButton(context, offhandSlotX, offhandSlotY);
    }

    private void renderCreativeExtras(DrawContext context, DockablePanel panel, double mouseX, double mouseY) {
        if (panel == null) {
            return;
        }

        int buttonX = panel.x + panel.width - 90;
        int buttonY = panel.y + 5;
        RenderingModule.renderFunctionalBlockButton(context, buttonX, buttonY, 80, 18, mouseX, mouseY, this.textRenderer);
    }

    private void renderFocusHighlight(DrawContext context, DockablePanel panel) {
        int focusedSlot = InventoryClickHandler.getFocusedSlot();
        if (focusedSlot == -1) {
            return;
        }

        int[] pos = getSlotScreenPosition(focusedSlot);
        RenderingModule.renderFocusHighlight(context, pos);
    }

    private int[] getSlotScreenPosition(int slotIndex) {
        DockablePanel panel = inventoryPanel;
        if (panel == null) {
            return null;
        }

        int startX = panel.x + 5;
        int startY = panel.y + 5;
        int adjustedStartY = startY + 98;
        int hotbarY = adjustedStartY + 12;

        if (slotIndex >= 0 && slotIndex <= 8) {
            int slotX = startX + (slotIndex * (SLOT_SIZE + SLOT_SPACING));
            return new int[] {slotX, hotbarY};
        }

        if (slotIndex >= 9 && slotIndex <= 35) {
            int invY = hotbarY + SLOT_SIZE + 9;
            int invContentY = invY + 12;
            int index = slotIndex - 9;
            int row = index / 9;
            int col = index % 9;
            int slotX = startX + (col * (SLOT_SIZE + SLOT_SPACING));
            int slotY = invContentY + (row * (SLOT_SIZE + SLOT_SPACING));
            return new int[] {slotX, slotY};
        }

        int inventoryStartX = panel.x + 10;
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + SLOT_SPACING)) + (SLOT_SIZE / 2);
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = panel.y + 75;

        if (slotIndex >= 36 && slotIndex <= 39) {
            int rightArmorX = mannequinX + 45;
            int armorStartY = mannequinY - 55;
            int armorIndex = 39 - slotIndex;
            int slotY = armorStartY + (armorIndex * (SLOT_SIZE + 3));
            return new int[] {rightArmorX, slotY};
        }

        if (slotIndex == 40) {
            int leftOffhandX = mannequinX - 63;
            int offhandY = mannequinY - 25;
            return new int[] {leftOffhandX, offhandY};
        }

        if (slotIndex == 41) {
            int deleteX = mannequinX - (SLOT_SIZE / 2);
            int deleteY = mannequinY + 15;
            return new int[] {deleteX, deleteY};
        }

        return null;
    }

    private void consolidateTabManagers() {
        // Placeholder for future consolidation logic.
    }

    private void setAllTabManagersFocused(boolean focused) {
        if (leftTabManager != null) leftTabManager.setFocused(focused);
        if (rightTabManager != null) rightTabManager.setFocused(focused);
        if (leftTopTabManager != null) leftTopTabManager.setFocused(focused);
        if (leftBottomTabManager != null) leftBottomTabManager.setFocused(focused);
        if (rightTopTabManager != null) rightTopTabManager.setFocused(focused);
        if (rightBottomTabManager != null) rightBottomTabManager.setFocused(focused);
    }

    private void openPropertiesTab(ItemStack itemStack, int slotIndex) {
        PropertiesPanelManager.openPropertiesTab(itemStack, slotIndex, this.client,
            rightBottomTabManager, rightTabManager, rightTopTabManager,
            RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT,
            DOCK_RIGHT_TOP, DOCK_RIGHT_BOTTOM, this.height, this.width);
    }

    private void handleMenuItemClick(int menuIndex, int itemIndex) {
        MenuServiceModule.handleMenuItemClick(menuIndex, itemIndex,
            leftTabManager, leftTopTabManager, leftBottomTabManager, rightTabManager, rightBottomTabManager,
            LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH, TOOLBAR_HEIGHT, TAB_BAR_HEIGHT,
            this.width, this.height, this.client);
    }

    private void deleteOneFromHand() {
        ItemStack draggedStack = guiStateManager.dragState.getStack();
        if (!draggedStack.isEmpty()) {
            draggedStack.decrement(1);
            if (draggedStack.isEmpty()) {
                guiStateManager.dragState.clear();
            }
            LOGGER.info("Deleted 1 item via right-click");
        }
    }

    /**
     * 인벤토리 및 크리에이티브 패널 추가 렌더링
     */
    private void renderInventoryAndCreativeExtras(DrawContext context, double mouseX, double mouseY) {
        // 좌측 패널
        boolean hasLeftSplit = !leftTopTabManager.getTabs().isEmpty() || !leftBottomTabManager.getTabs().isEmpty();
        if (!hasLeftSplit && leftTabManager != null) {
            DockablePanel activePanel = leftTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.INVENTORY &&
                this.client != null && this.client.player != null) {
                renderInventoryExtras(context, activePanel);
                renderFocusHighlight(context, activePanel);
            }
        } else {
            DockablePanel topPanel = leftTopTabManager.getActivePanel();
            if (topPanel != null && topPanel.panelType == DockablePanel.PanelType.INVENTORY &&
                this.client != null && this.client.player != null) {
                renderInventoryExtras(context, topPanel);
                renderFocusHighlight(context, topPanel);
            }
            DockablePanel bottomPanel = leftBottomTabManager.getActivePanel();
            if (bottomPanel != null && bottomPanel.panelType == DockablePanel.PanelType.INVENTORY &&
                this.client != null && this.client.player != null) {
                renderInventoryExtras(context, bottomPanel);
                renderFocusHighlight(context, bottomPanel);
            }
        }

        // 우측 패널
        boolean hasRightSplit = !rightTopTabManager.getTabs().isEmpty() || !rightBottomTabManager.getTabs().isEmpty();
        if (!hasRightSplit && rightTabManager != null) {
            DockablePanel activePanel = rightTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.CREATIVE) {
                renderCreativeExtras(context, activePanel, mouseX, mouseY);
            }
        } else {
            DockablePanel topPanel = rightTopTabManager.getActivePanel();
            if (topPanel != null && topPanel.panelType == DockablePanel.PanelType.CREATIVE) {
                renderCreativeExtras(context, topPanel, mouseX, mouseY);
            }
            DockablePanel bottomPanel = rightBottomTabManager.getActivePanel();
            if (bottomPanel != null && bottomPanel.panelType == DockablePanel.PanelType.CREATIVE) {
                renderCreativeExtras(context, bottomPanel, mouseX, mouseY);
            }
        }
    }

    /**
     * 포커싱된 슬롯 업데이트
     */
    private void updateFocusedPropertiesPanel() {
        int currentFocusedSlot = InventoryClickHandler.getFocusedSlot();
        if (currentFocusedSlot != lastFocusedSlot && currentFocusedSlot != -1) {
            lastFocusedSlot = currentFocusedSlot;
            if (this.client != null && this.client.player != null) {
                lastFocusedItem = this.client.player.getInventory().getStack(currentFocusedSlot).copy();
            }
           // 속성 패널 업데이트를 배칭
           int slot = currentFocusedSlot;
           EventBatcher.addEvent("properties_update",
               EventBatcher.Priority.HIGH,
               () -> updatePropertiesPanel(slot),
               "properties_panel");
        }

        // 포커싱된 슬롯의 아이템이 변경되었을 때도 업데이트
        if (currentFocusedSlot != -1 && this.client != null && this.client.player != null) {
            ItemStack currentItem = this.client.player.getInventory().getStack(currentFocusedSlot);
            if (!ItemStack.areEqual(lastFocusedItem, currentItem)) {
                lastFocusedItem = currentItem.copy();
               // 속성 패널 업데이트를 배칭 (중복 제거)
               int slot = currentFocusedSlot;
               EventBatcher.addEvent("properties_update",
                   EventBatcher.Priority.HIGH,
                   () -> updatePropertiesPanel(slot),
                   "properties_panel");
            }
        }
    }



    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        // 속성 패널 위에서 스크롤 (leftBottomTabManager)
        if (leftBottomTabManager != null) {
            DockablePanel activePanel = leftBottomTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES &&
                activePanel.isMouseOver(mouseX, mouseY)) {
                activePanel.handlePropertiesScroll(vertical);
                return true;
            }
        }

        // 속성 패널 위에서 스크롤 (leftTabManager)
        if (leftTabManager != null) {
            DockablePanel activePanel = leftTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES &&
                activePanel.isMouseOver(mouseX, mouseY)) {
                activePanel.handlePropertiesScroll(vertical);
                return true;
            }
        }

        // 속성 패널 위에서 스크롤 (leftTopTabManager)
        if (leftTopTabManager != null) {
            DockablePanel activePanel = leftTopTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES &&
                activePanel.isMouseOver(mouseX, mouseY)) {
                activePanel.handlePropertiesScroll(vertical);
                return true;
            }
        }

        // 크리에이티브 패널 위에서 스크롤: 아이템 목록 스크롤
        if (rightTabManager != null) {
            DockablePanel activeRightPanel = rightTabManager.getActivePanel();
            if (activeRightPanel != null && activeRightPanel.panelType == DockablePanel.PanelType.CREATIVE &&
                activeRightPanel.isMouseOver(mouseX, mouseY)) {
                PanelContentRenderer.handleCreativeScroll(vertical, activeRightPanel.x, activeRightPanel.y,
                    activeRightPanel.width, activeRightPanel.height);
                return true;
            }
        }

        // 인벤토리 패널 위에서 스크롤: 핫바 선택 변경
        if (leftTabManager != null && this.client != null && this.client.player != null) {
            DockablePanel activeLeftPanel = leftTabManager.getActivePanel();
            if (activeLeftPanel != null && activeLeftPanel.panelType == DockablePanel.PanelType.INVENTORY &&
                activeLeftPanel.isMouseOver(mouseX, mouseY)) {
                int currentSlot = this.client.player.getInventory().selectedSlot;
                int newSlot = currentSlot - (int)Math.signum(vertical);

                // 0-8 범위로 순환
                if (newSlot < 0) newSlot = 8;
                if (newSlot > 8) newSlot = 0;

                this.client.player.getInventory().selectedSlot = newSlot;
                LOGGER.info("Hotbar slot changed: {} -> {}", currentSlot, newSlot);
                return true;
            }
        }

        // 중앙 영역에서 스크롤: 줌
        cameraController.handleZoom(vertical);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        // 좌측 탭 드래그로 도킹 모드 변경
        if (leftTabManager != null && leftTabManager.getDraggedTabIndex() != -1 && button == 0) {
            // 좌측(0)에서 우측(1)으로 드래그하면 도킹 모드 변경
            if (mouseX > this.width / 2) {
                leftTabManager.updateTabDrag(mouseX, mouseY, 1); // 우측 도킹
            } else {
                leftTabManager.updateTabDrag(mouseX, mouseY, 0); // 좌측 도킹
            }
            return true;
        }

        // 우측 탭 드래그로 도킹 모드 변경
        if (rightTabManager != null && rightTabManager.getDraggedTabIndex() != -1 && button == 0) {
            // 우측(1)에서 좌측(0)으로 드래그하면 도킹 모드 변경
            if (mouseX < this.width / 2) {
                rightTabManager.updateTabDrag(mouseX, mouseY, 0); // 좌측 도킹
            } else {
                rightTabManager.updateTabDrag(mouseX, mouseY, 1); // 우측 도킹
            }
            return true;
        }

        // 마네킹 드래그 회전 처리
        if (guiStateManager.isDraggingMannequin && button == 0) {
            double mouseDelta = mouseX - guiStateManager.lastDragMouseX;
            // 마우스 좌우 이동에 따라 회전 (1픽셀당 0.5도)
            playerMannequinYaw += (float)(mouseDelta * 0.5f);
            // yaw 값을 0~360 범위로 정규화
            playerMannequinYaw = playerMannequinYaw % 360;
            guiStateManager.lastDragMouseX = mouseX;
            LOGGER.info("Rotating mannequin, yaw: {}", playerMannequinYaw);
            return true;
        }

        // 개수 선택 드래그 처리 (내려놓은 상태)
        if (guiStateManager.isSelectingCount && button == 1) {
            if (this.client != null && this.client.player != null) {
                ItemStack slotStack = this.client.player.getInventory().getStack(guiStateManager.dragStartSlot);
                if (!slotStack.isEmpty()) {
                    int actualCount = slotStack.getCount();
                    int maxCount = slotStack.getMaxCount();

                    int deltaX = (int)(mouseX - guiStateManager.dragStartX);

                    // 좌우 드래그로 개수 선택 (10픽셀 = 1개 아이템)
                    // 실제 아이템 개수를 넘지 않도록 제한
                    int newCount = guiStateManager.selectedCount + (deltaX / 10);
                    newCount = Math.max(1, Math.min(actualCount, Math.min(maxCount, newCount)));

                    if (newCount != guiStateManager.selectedCount) {
                        guiStateManager.selectedCount = newCount;
                        LOGGER.info("Selected count: {} / actual: {} / max: {}", newCount, actualCount, maxCount);
                    }
                }
                return true;
            }
        }

        // 아이템 든 상태에서 드래그 처리
        ItemStack draggedStack = guiStateManager.dragState.getStack();
        if (!draggedStack.isEmpty()) {
            // 인벤토리 패널 위에서만 드래그 효과
            if (leftTabManager != null) {
                DockablePanel activeLeftPanel = leftTabManager.getActivePanel();
                if (activeLeftPanel != null && activeLeftPanel.panelType == DockablePanel.PanelType.INVENTORY &&
                    mouseX >= activeLeftPanel.x && mouseX < activeLeftPanel.x + activeLeftPanel.width &&
                    mouseY >= activeLeftPanel.y && mouseY < activeLeftPanel.y + activeLeftPanel.height) {

                    if (button == 0) {
                        // 좌클릭 드래그: 슬롯을 지날 때마다 n분의1 분할
                        int currentSlot = activeLeftPanel.getClickedSlot(mouseX, mouseY);

                        if (currentSlot != -1 && currentSlot != 41 && this.client != null && this.client.player != null) {
                            // 드래그 시작
                            if (guiStateManager.dragStartSlotForSplit == -1) {
                                guiStateManager.dragStartSlotForSplit = currentSlot;
                                guiStateManager.dragEndSlotForPreview = currentSlot;
                                guiStateManager.dragBackupSlots.clear();
                                guiStateManager.dragOriginalSlots.clear();

                                // 백업 생성 - dragState가 있으면 사용, 없으면 클립보드 사용
                                if (!guiStateManager.dragState.isEmpty()) {
                                    guiStateManager.dragBackupStack = guiStateManager.dragState.getStack().copy();
                                    LOGGER.info("Started left-drag from hand: {} x{}", guiStateManager.dragBackupStack.getItem(), guiStateManager.dragBackupStack.getCount());
                                } else {
                                    ItemStack clipboard = InventoryClickHandler.getClipboard();
                                    if (!clipboard.isEmpty()) {
                                        guiStateManager.dragBackupStack = clipboard.copy();
                                        guiStateManager.dragState.set(guiStateManager.dragBackupStack.copy());
                                        LOGGER.info("Started left-drag from clipboard: {} x{}", clipboard.getItem(), clipboard.getCount());
                                    }
                                }
                            }

                            // 새로운 슬롯을 지나갈 때만 처리
                            if (currentSlot != guiStateManager.dragEndSlotForPreview && !guiStateManager.dragBackupStack.isEmpty()) {
                                guiStateManager.dragEndSlotForPreview = currentSlot;

                                // 이 슬롯을 처음 지나가는가?
                                if (!guiStateManager.dragOriginalSlots.containsKey(currentSlot)) {
                                    ItemStack original = this.client.player.getInventory().getStack(currentSlot);
                                    guiStateManager.dragOriginalSlots.put(currentSlot, original.isEmpty() ? ItemStack.EMPTY : original.copy());

                                    // 비어있거나 같은 아이템인 경우만 처리
                                    if (original.isEmpty() || ItemStack.areItemsAndComponentsEqual(original, guiStateManager.dragBackupStack)) {
                                        // 지나간 빈 슬롯 개수 계산
                                        int emptySlotCount = 0;
                                        for (Map.Entry<Integer, ItemStack> entry : guiStateManager.dragOriginalSlots.entrySet()) {
                                            ItemStack slot = entry.getValue();
                                            if (slot.isEmpty() || ItemStack.areItemsAndComponentsEqual(slot, guiStateManager.dragBackupStack)) {
                                                emptySlotCount++;
                                            }
                                        }

                                        // 전체 아이템을 다시 분할
                                        if (emptySlotCount > 0 && !guiStateManager.dragBackupStack.isEmpty()) {
                                            int totalItems = guiStateManager.dragBackupStack.getCount();
                                            int itemsPerSlot = totalItems / emptySlotCount;
                                            int remainder = totalItems % emptySlotCount;

                                            // 모든 지나간 슬롯에 재분배
                                            int slotIndex = 0;
                                            int distributed = 0;
                                            for (Map.Entry<Integer, ItemStack> entry : guiStateManager.dragOriginalSlots.entrySet()) {
                                                int slot = entry.getKey();
                                                ItemStack slotOriginal = entry.getValue();

                                                if (slotOriginal.isEmpty() || ItemStack.areItemsAndComponentsEqual(slotOriginal, guiStateManager.dragBackupStack)) {
                                                    int toPlace = itemsPerSlot;
                                                    if (slotIndex == emptySlotCount - 1) {
                                                        toPlace += remainder;
                                                    }

                                                    if (toPlace > 0) {
                                                        int baseCount = slotOriginal.isEmpty() ? 0 : slotOriginal.getCount();
                                                        int maxCount = slotOriginal.isEmpty() ? guiStateManager.dragBackupStack.getMaxCount() : slotOriginal.getMaxCount();
                                                        int addCount = Math.min(toPlace, maxCount - baseCount);

                                                        if (addCount > 0) {
                                                            ItemStack updated = (slotOriginal.isEmpty() ? guiStateManager.dragBackupStack.copy() : slotOriginal.copy());
                                                            updated.setCount(baseCount + addCount);
                                                            this.client.player.getInventory().setStack(slot, updated);
                                                            distributed += addCount;
                                                        }
                                                    }
                                                    slotIndex++;
                                                }
                                            }

                                            int remaining = guiStateManager.dragBackupStack.getCount() - distributed;
                                            if (remaining > 0) {
                                                ItemStack remainingStack = guiStateManager.dragBackupStack.copy();
                                                remainingStack.setCount(remaining);
                                                guiStateManager.dragState.set(remainingStack);
                                            } else {
                                                guiStateManager.dragState.clear();
                                            }

                                            LOGGER.info("Left-drag: distributed {} items to {} slots", distributed, emptySlotCount);
                                        }
                                    }
                                }
                            }
                        }
                        return true;
                    } else if (button == 1) {
                        // 우클릭 드래그: 슬롯을 지날 때마다 1개씩 배치
                        int rightClickSlot = activeLeftPanel.getClickedSlot(mouseX, mouseY);

                        if (guiStateManager.rightDragStartSlot == -1 && rightClickSlot != -1 && rightClickSlot != 41) {
                            guiStateManager.rightDragStartSlot = rightClickSlot;
                            guiStateManager.lastRightDragSlot = rightClickSlot;
                            guiStateManager.rightDragVisitedSlots.clear();
                            guiStateManager.rightDragVisitedSlots.add(rightClickSlot);  // 시작점 등록
                            LOGGER.info("Started right-drag at slot {}", rightClickSlot);
                        }

                        if (rightClickSlot != -1 && rightClickSlot != 41 &&
                            this.client != null && this.client.player != null) {

                            if (guiStateManager.rightDragVisitedSlots.add(rightClickSlot)) {
                                guiStateManager.lastRightDragSlot = rightClickSlot;

                                ItemStack targetStack = this.client.player.getInventory().getStack(rightClickSlot);
                                ItemStack heldStack = guiStateManager.dragState.getStack();

                                if (!heldStack.isEmpty() &&
                                    (targetStack.isEmpty() || ItemStack.areItemsAndComponentsEqual(targetStack, heldStack))) {

                                    if (targetStack.isEmpty()) {
                                        ItemStack placed = heldStack.split(1);
                                        this.client.player.getInventory().setStack(rightClickSlot, placed);
                                        LOGGER.info("Right-drag: placed 1 item in empty slot {}", rightClickSlot);
                                    } else if (targetStack.getCount() < targetStack.getMaxCount()) {
                                        targetStack.increment(1);
                                        heldStack.decrement(1);
                                        LOGGER.info("Right-drag: added 1 item to slot {}", rightClickSlot);
                                    }

                                    if (heldStack.isEmpty()) {
                                        guiStateManager.dragState.clear();
                                        LOGGER.info("Right-drag: finished, no more items");
                                    }
                                }
                            }
                        }
                        return true;
                    }
                }
            }
        }

        if (resizingPanel != null && resizingEdge != null) {
            resizingPanel.resizeByEdge(resizingEdge, mouseX, mouseY, guiStateManager.lastMouseX, guiStateManager.lastMouseY, this.height, TOOLBAR_HEIGHT);
            guiStateManager.lastMouseX = mouseX;
            guiStateManager.lastMouseY = mouseY;
            return true;
        }

        if (draggingPanel != null) {
            draggingPanel.drag(mouseX, mouseY, guiStateManager.lastMouseX, guiStateManager.lastMouseY);
            guiStateManager.lastMouseX = mouseX;
            guiStateManager.lastMouseY = mouseY;
            return true;
        }

        int centerX = LEFT_PANEL_WIDTH;
        int centerY = TOOLBAR_HEIGHT;
        int centerWidth = this.width - LEFT_PANEL_WIDTH - RIGHT_PANEL_WIDTH;
        int centerHeight = this.height - TOOLBAR_HEIGHT;

        // 아이템을 들고 있는 상태에서는 카메라 조작 불가
        if (guiStateManager.dragState.isEmpty() && mouseX > centerX && mouseX < centerX + centerWidth &&
            mouseY > centerY && mouseY < centerY + centerHeight) {

            if (button == 0) { // 좌클릭: 카메라 회전
                cameraController.handleRotation(this.client, mouseX, mouseY);
            } else if (button == 1) { // 우클릭: 플레이어 위치 이동
                cameraController.handleMovement(this.client, mouseX, mouseY);
            }
        }

        guiStateManager.lastMouseX = mouseX;
        guiStateManager.lastMouseY = mouseY;
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 입력 지연 측정 시작
        InputLatencyMonitor.recordInput();

        guiStateManager.lastMouseX = mouseX;
        guiStateManager.lastMouseY = mouseY;

        // 속성 패널 클릭 처리
        if (ItemPropertiesPanel.isCloseButtonClicked(mouseX, mouseY)) {
            ItemPropertiesPanel.hide();
            return true;
        }
        if (ItemPropertiesPanel.handleClick(mouseX, mouseY)) {
            return true;
        }

        // DockablePanel 속성 패널 클릭 처리
        if (handlePropertiesPanelClicks(mouseX, mouseY)) {
            return true;
        }

        // 기능성 블록 패널 클릭 처리
        if (FunctionalBlocksPanel.isCloseButtonClicked(mouseX, mouseY)) {
            FunctionalBlocksPanel.hide();
            return true;
        }
        if (FunctionalBlocksPanel.handleClick(mouseX, mouseY)) {
            return true;
        }

        // 컨텍스트 메뉴 클릭
        if (handleContextMenuClick(mouseX, mouseY)) {
            return true;
        }

        if (button == 0) { // 좌클릭
            // 메뉴 바 클릭
            if (handleMenuClick(mouseX, mouseY)) {
                return true;
            }

            // 기능성 블록 버튼 클릭
            if (handleFunctionalBlockButtonClick(mouseX, mouseY)) {
                return true;
            }

            // 손 바꾸기 버튼 클릭
            if (handleHandSwapButtonClick(mouseX, mouseY)) {
                return true;
            }

            // Ctrl+좌클릭: 슬롯 포커싱
            if (Screen.hasControlDown() && handleSlotFocusing(mouseX, mouseY)) {
                return true;
            }

            // 크리에이티브 패널 아이템 클릭
            if (handleCreativeItemClick(mouseX, mouseY, button)) {
                return true;
            }

            // 탭 클릭 및 드래그 시작
            if (handleTabClicks(mouseX, mouseY)) {
                return true;
            }

            // 마네킹 드래그 시작
            if (handleMannequinDragStart(mouseX, mouseY)) {
                return true;
            }

            // 인벤토리 슬롯 클릭
            if (handleInventorySlotClicks(mouseX, mouseY, false)) {
                return true;
            }

            // 패널 포커싱
            handlePanelFocusing(mouseX, mouseY);

            // 패널 리사이징
            if (handlePanelResizing(mouseX, mouseY)) {
                return true;
            }

        } else if (button == 1) { // 우클릭
            // Ctrl+우클릭: 컨텍스트 메뉴
            if (Screen.hasControlDown() && this.client != null && this.client.player != null) {
                int focusedSlot = InventoryClickHandler.getFocusedSlot();
                if (focusedSlot != -1 && focusedSlot != 41) {
                    ContextMenuRenderer.show((int)mouseX, (int)mouseY, focusedSlot);
                    return true;
                }
            }

            // 크리에이티브 패널 아이템 우클릭
            if (handleCreativeItemClick(mouseX, mouseY, button)) {
                return true;
            }

            // 인벤토리 슬롯 우클릭
            if (handleInventorySlotClicks(mouseX, mouseY, true)) {
                return true;
            }

        } else if (button == 2) { // 휠클릭
            // 크리에이티브 패널 아이템 휠클릭
            if (handleCreativeItemClick(mouseX, mouseY, button)) {
                return true;
            }

            // 인벤토리 휠클릭
            if (handleInventoryWheelClick(mouseX, mouseY)) {
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    /**
     * 속성 패널 클릭 처리
     */
    private boolean handlePropertiesPanelClicks(double mouseX, double mouseY) {
        TabManager[] managers = {leftBottomTabManager, leftTabManager, leftTopTabManager};
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel activePanel = manager.getActivePanel();
                if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES &&
                    activePanel.isMouseOver(mouseX, mouseY)) {
                    setAllTabManagersFocused(false);
                    manager.setFocused(true);
                    if (activePanel.handlePropertiesClick(mouseX, mouseY)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 컨텍스트 메뉴 클릭 처리
     */
    private boolean handleContextMenuClick(double mouseX, double mouseY) {
        if (!ContextMenuRenderer.isVisible()) {
            return false;
        }

        int menuItem = ContextMenuRenderer.getClickedMenuItem(mouseX, mouseY);
        if (menuItem != -1 && this.client != null && this.client.player != null) {
            int targetSlot = ContextMenuRenderer.getTargetSlot();
            switch (menuItem) {
                case 0: InventoryClickHandler.cutItem(this.client.player, targetSlot); break;
                case 1: InventoryClickHandler.copyItem(this.client.player, targetSlot); break;
                case 2: InventoryClickHandler.pasteItem(this.client.player, targetSlot); break;
                case 3: InventoryClickHandler.duplicateItem(this.client.player, targetSlot); break;
                case 4: InventoryClickHandler.deleteItem(this.client.player, targetSlot); break;
                case 5:
                    ItemStack itemToShow = this.client.player.getInventory().getStack(targetSlot);
                    openPropertiesTab(itemToShow, targetSlot);
                    break;
            }
            ContextMenuRenderer.hide();
            return true;
        }
        ContextMenuRenderer.hide();
        return true;
    }

    /**
     * 메뉴 클릭 처리
     */
    private boolean handleMenuClick(double mouseX, double mouseY) {
        int menuX = 10, menuY = 10, menuSpacing = 80;
        String[] menus = {"도구", "창", "설정"};

        for (int i = 0; i < menus.length; i++) {
            int mx = menuX + (i * menuSpacing);
            int textWidth = this.textRenderer.getWidth(menus[i]);
            if (mouseX >= mx && mouseX < mx + textWidth + 10 && mouseY >= menuY && mouseY < menuY + 20) {
                guiStateManager.openedMenuIndex = (guiStateManager.openedMenuIndex == i) ? -1 : i;
                return true;
            }
        }

        // 드롭다운 메뉴 클릭
        if (guiStateManager.openedMenuIndex != -1) {
            int dropdownX = menuX + (guiStateManager.openedMenuIndex * menuSpacing);
            int dropdownY = menuY + 20;
            int menuWidth = 150, itemHeight = 20;
            String[] menuItems = getMenuItems(guiStateManager.openedMenuIndex);
            int menuHeight = menuItems.length * itemHeight + 4;

            for (int i = 0; i < menuItems.length; i++) {
                int itemY = dropdownY + 2 + (i * itemHeight);
                if (mouseX >= dropdownX && mouseX < dropdownX + menuWidth &&
                    mouseY >= itemY && mouseY < itemY + itemHeight) {
                    handleMenuItemClick(guiStateManager.openedMenuIndex, i);
                    guiStateManager.openedMenuIndex = -1;
                    return true;
                }
            }

            if (mouseX < dropdownX || mouseX >= dropdownX + menuWidth ||
                mouseY < dropdownY || mouseY >= dropdownY + menuHeight) {
                guiStateManager.openedMenuIndex = -1;
            }
        }
        return false;
    }

    private String[] getMenuItems(int menuIndex) {
        return switch (menuIndex) {
            case 0 -> new String[]{"속성 편집기", "NBT 편집기", "레시피 뷰어", "엔티티 관리"};
            case 1 -> new String[]{"인벤토리", "크리에이티브", "기능 블록"};
            case 2 -> new String[]{"GUI 설정", "키 바인딩", "테마"};
            default -> new String[0];
        };
    }

    /**
     * 기능성 블록 버튼 클릭 처리
     */
    private boolean handleFunctionalBlockButtonClick(double mouseX, double mouseY) {
        if (rightTabManager != null) {
            DockablePanel activeRightPanel = rightTabManager.getActivePanel();
            if (activeRightPanel != null && activeRightPanel.panelType == DockablePanel.PanelType.CREATIVE) {
                int buttonX = activeRightPanel.x + activeRightPanel.width - 90;
                int buttonY = activeRightPanel.y + 5;
                if (mouseX >= buttonX && mouseX < buttonX + 80 && mouseY >= buttonY && mouseY < buttonY + 18) {
                    FunctionalBlocksPanel.show(this.width / 2 - 125, this.height / 2 - 200);
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 손 바꾸기 버튼 클릭 처리
     */
    private boolean handleHandSwapButtonClick(double mouseX, double mouseY) {
        TabManager[] managers = {leftTabManager, leftTopTabManager};
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY &&
                    panel.isMouseOver(mouseX, mouseY)) {
                    int inventoryStartX = panel.x + 10;
                    int hotbarCenterX = inventoryStartX + (4 * 22) + 9;
                    int mannequinX = hotbarCenterX - 5;
                    int offhandSlotX = mannequinX - 63;
                    int offhandSlotY = panel.y + 75 - 25;
                    if (PanelContentRenderer.handleHandSwapButtonClick(mouseX, mouseY, offhandSlotX, offhandSlotY)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 슬롯 포커싱 처리
     */
    private boolean handleSlotFocusing(double mouseX, double mouseY) {
        TabManager[] managers = {leftTabManager, leftTopTabManager};
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    int clickedSlot = panel.getClickedSlot(mouseX, mouseY);
                    if (clickedSlot != -1 && clickedSlot != 41) {
                        InventoryClickHandler.setFocusedSlot(clickedSlot);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * 크리에이티브 아이템 클릭 처리
     */
    private boolean handleCreativeItemClick(double mouseX, double mouseY, int button) {
        // 좌측 크리에이티브 패널
        if (leftTabManager != null) {
            DockablePanel panel = leftTabManager.getActivePanel();
            if (panel != null && panel.panelType == DockablePanel.PanelType.CREATIVE && panel.isMouseOver(mouseX, mouseY)) {
                setAllTabManagersFocused(false);
                leftTabManager.setFocused(true);
                int contentX = panel.x + 5, contentY = panel.y + 5;
                if (PanelContentRenderer.handleCreativeItemClick(mouseX, mouseY, contentX, contentY, button)) {
                    return true;
                }
            }
        }

        // 우측 크리에이티브 패널
        if (rightTabManager != null) {
            DockablePanel panel = rightTabManager.getActivePanel();
            if (panel != null && panel.panelType == DockablePanel.PanelType.CREATIVE && panel.isMouseOver(mouseX, mouseY)) {
                setAllTabManagersFocused(false);
                rightTabManager.setFocused(true);
                int contentX = panel.x + 5, contentY = panel.y + 5;
                if (PanelContentRenderer.handleCreativeCategoryClick(mouseX, mouseY, contentX, contentY, panel.width - 10, this.textRenderer)) {
                    return true;
                }
                if (PanelContentRenderer.handleCreativeSearchBoxClick(mouseX, mouseY, contentX, contentY + 15, panel.width - 10)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 탭 클릭 처리
     */
    private boolean handleTabClicks(double mouseX, double mouseY) {
        return MouseClickHandler.handleTabClick(mouseX, mouseY,
            leftTabManager, rightTabManager, leftTopTabManager, leftBottomTabManager,
            TOOLBAR_HEIGHT, TAB_BAR_HEIGHT, LEFT_PANEL_WIDTH, RIGHT_PANEL_WIDTH,
            this.width, this.height, guiStateManager);
    }

    /**
     * 마네킹 드래그 시작 처리
     */
    private boolean handleMannequinDragStart(double mouseX, double mouseY) {
        TabManager[] managers = {leftTabManager, leftTopTabManager};
        for (TabManager manager : managers) {
            if (this.client != null && this.client.player != null && manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (MouseClickHandler.handleMannequinClick(panel, mouseX, mouseY, guiStateManager, this::lockMouse)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 인벤토리 슬롯 클릭 처리
     */
    private boolean handleInventorySlotClicks(double mouseX, double mouseY, boolean isRightClick) {
        TabManager[] managers = {leftTabManager, leftTopTabManager};
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY &&
                    this.client != null && this.client.player != null) {
                    int clickedSlot = panel.getClickedSlot(mouseX, mouseY);
                    if (clickedSlot != -1) {
                        setAllTabManagersFocused(false);
                        manager.setFocused(true);
                        if (MouseClickHandler.handleInventorySlotClick(panel, mouseX, mouseY, isRightClick,
                            this.client, guiStateManager, this::lockMouse)) {
                            return true;
                        }
                    } else if (panel.isMouseOver(mouseX, mouseY)) {
                        setAllTabManagersFocused(false);
                        manager.setFocused(true);
                    }
                }
            }
        }
        return false;
    }

    /**
     * 인벤토리 휠클릭 처리
     */
    private boolean handleInventoryWheelClick(double mouseX, double mouseY) {
        TabManager[] managers = {rightTabManager, leftTopTabManager};
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY &&
                    this.client != null && this.client.player != null) {
                    int clickedSlot = panel.getClickedSlot(mouseX, mouseY);
                    if (clickedSlot != -1 && clickedSlot != 41) {
                        ItemStack slotStack = this.client.player.getInventory().getStack(clickedSlot);
                        if (!slotStack.isEmpty()) {
                            ItemStack pickedUp = slotStack.copy();
                            pickedUp.setCount(pickedUp.getMaxCount());
                            guiStateManager.dragState.set(pickedUp);
                            LOGGER.info("Picked up item (wheel click): {} x{}", slotStack.getItem(), pickedUp.getCount());
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /**
     * 패널 포커싱 처리
     */
    private void handlePanelFocusing(double mouseX, double mouseY) {
        TabManager[] managers = {leftTopTabManager, leftBottomTabManager, rightTopTabManager, rightBottomTabManager};
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.isMouseOver(mouseX, mouseY)) {
                    setAllTabManagersFocused(false);
                    manager.setFocused(true);
                    return;
                }
            }
        }
    }

    /**
     * 패널 리사이징 처리
     */
    private boolean handlePanelResizing(double mouseX, double mouseY) {
        if (leftTabManager != null) {
            DockablePanel panel = leftTabManager.getActivePanel();
            if (panel != null) {
                ResizeEdge edge = panel.getResizeEdge(mouseX, mouseY);
                if (edge != null) {
                    resizingPanel = panel;
                    resizingEdge = edge;
                    return true;
                }
            }
        }
        if (rightTabManager != null) {
            DockablePanel panel = rightTabManager.getActivePanel();
            if (panel != null) {
                ResizeEdge edge = panel.getResizeEdge(mouseX, mouseY);
                if (edge != null) {
                    resizingPanel = panel;
                    resizingEdge = edge;
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        // 모듈화된 탭 드래그 종료 처리
        if (button == 0 && tabDragHandler != null) {
            tabDragHandler.endTabDrag(leftTabManager, rightTabManager, mouseX, mouseY);
        }

        // 마네킹 드래그 종료
        if (guiStateManager.isDraggingMannequin && button == 0) {
            guiStateManager.isDraggingMannequin = false;
            unlockMouse(); // 마우스 고정 해제
            LOGGER.info("Stopped dragging mannequin, yaw: {}", playerMannequinYaw);
            return true;
        }

        // 패널 밖에 아이템을 놓았을 때 버리기 (모든 드래그 상태에서 최우선 확인)
        if (!guiStateManager.dragState.isEmpty() && this.client != null && this.client.player != null) {
            // 인벤토리 패널 영역 확인
            boolean isOutsidePanel = (mouseX < inventoryPanel.x || mouseX >= inventoryPanel.x + inventoryPanel.width ||
                mouseY < inventoryPanel.y || mouseY >= inventoryPanel.y + inventoryPanel.height);

            // 크리에이티브 패널 영역도 확인
            if (isOutsidePanel && (mouseX < creativePanel.x || mouseX >= creativePanel.x + creativePanel.width ||
                mouseY < creativePanel.y || mouseY >= creativePanel.y + creativePanel.height)) {
                ItemStack draggedStack = guiStateManager.dragState.getStack();
                if (!draggedStack.isEmpty()) {
                    // 플레이어의 dropItem 메서드를 사용하여 서버에서 처리되도록 함
                    if (button == 1) {
                        // 우클릭: 1개만 버리기
                        ItemStack singleItem = draggedStack.split(1);
                        this.client.player.dropItem(singleItem, true); // true = 앞으로 던지기
                        LOGGER.info("Dropped 1 item: {}", singleItem.getItem());
                    } else {
                        // 좌클릭/기타: 전체 버리기
                        ItemStack toDrop = draggedStack.copy();
                        guiStateManager.dragState.clear();
                        this.client.player.dropItem(toDrop, true); // true = 앞으로 던지기
                        LOGGER.info("Dropped all items: {} x{}", toDrop.getItem(), toDrop.getCount());
                    }
                }

                if (draggedStack.isEmpty()) {
                    guiStateManager.dragState.clear();
                }
                guiStateManager.dragBackupStack = ItemStack.EMPTY;
                guiStateManager.dragBackupSlots.clear();
                guiStateManager.dragOriginalSlots.clear();
                guiStateManager.dragStartSlotForSplit = -1;
                guiStateManager.dragEndSlotForPreview = -1;
                return true;
            }
        }

        // 좌클릭 아이템 분할 드래그 종료
        if (guiStateManager.dragStartSlotForSplit != -1 && button == 0 && this.client != null && this.client.player != null) {
            ItemStack draggedStack = guiStateManager.dragState.getStack();

            int endSlot = inventoryPanel.getClickedSlot(mouseX, mouseY);

            // 삭제칸에 놓았을 때 아이템 삭제
            if (endSlot == 41 && !draggedStack.isEmpty()) {
                LOGGER.info("Deleted dragged item by dropping on delete slot: {} x{}",
                    draggedStack.getItem(), draggedStack.getCount());
                guiStateManager.dragState.clear();
                guiStateManager.dragBackupStack = ItemStack.EMPTY;
                guiStateManager.dragBackupSlots.clear();
                guiStateManager.dragOriginalSlots.clear();
                guiStateManager.dragStartSlotForSplit = -1;
                guiStateManager.dragEndSlotForPreview = -1;
                return true;
            }

            if (guiStateManager.dragStartSlotForSplit != -1 && guiStateManager.dragEndSlotForPreview != -1 && endSlot != -1) {
                int startSlot = guiStateManager.dragStartSlotForSplit;
                int endSlotPreview = guiStateManager.dragEndSlotForPreview;
                int minSlot = Math.min(startSlot, endSlotPreview);
                int maxSlot = Math.max(startSlot, endSlotPreview);
                boolean isInRange = endSlot >= minSlot && endSlot <= maxSlot && endSlot != 41;

                if (!isInRange && !guiStateManager.dragBackupStack.isEmpty()) {
                    // 범위 밖이면 원본 상태로 복구
                    for (Map.Entry<Integer, ItemStack> entry : guiStateManager.dragOriginalSlots.entrySet()) {
                        ItemStack original = entry.getValue();
                        if (original.isEmpty()) {
                            this.client.player.getInventory().setStack(entry.getKey(), ItemStack.EMPTY);
                        } else {
                            this.client.player.getInventory().setStack(entry.getKey(), original.copy());
                        }
                    }
                    guiStateManager.dragState.set(guiStateManager.dragBackupStack.copy());
                    LOGGER.info("Drag cancelled, restored {} items to hand (out of range)", guiStateManager.dragBackupStack.getCount());
                }
            }

            guiStateManager.dragBackupStack = ItemStack.EMPTY;
            guiStateManager.dragBackupSlots.clear();
            guiStateManager.dragOriginalSlots.clear();
            guiStateManager.dragStartSlotForSplit = -1;
            guiStateManager.dragEndSlotForPreview = -1;
            return true;
        }

        // 우클릭 드래그 종료
        if (button == 1 && !guiStateManager.dragState.isEmpty()) {
            // 삭제칸 위에서 우클릭 드래그 종료 시 삭제
            int currentSlot = inventoryPanel.getClickedSlot(mouseX, mouseY);
            if (currentSlot == 41) {
                deleteOneFromHand();
                guiStateManager.rightDragStartSlot = -1;
                guiStateManager.lastRightDragSlot = -1;
                guiStateManager.rightDragVisitedSlots.clear();
                return true;
            }

            guiStateManager.rightDragStartSlot = -1;
            guiStateManager.lastRightDragSlot = -1;
            guiStateManager.rightDragVisitedSlots.clear();
        }

        // 개수 선택 드래그 종료
        if (guiStateManager.isSelectingCount && button == 1) {
            guiStateManager.isSelectingCount = false;
            unlockMouse(); // 마우스 고정 해제

            // 선택한 개수만큼 슬롯에서 분할하여 드래그 스택으로 옮기기
            if (this.client != null && this.client.player != null) {
                ItemStack slotStack = this.client.player.getInventory().getStack(guiStateManager.dragStartSlot);
                if (!slotStack.isEmpty() && guiStateManager.selectedCount > 0) {
                    // 선택한 개수만큼 분할
                    ItemStack picked = slotStack.split(guiStateManager.selectedCount);
                    guiStateManager.dragState.set(picked);
                    LOGGER.info("Split stack: picked up {} items", guiStateManager.selectedCount);
                }
            }
            return true;
        }

        draggingPanel = null;
        resizingPanel = null;
        resizingEdge = null;

        // 우클릭 해제 시 중력 다시 활성화 (크리에이티브 모드가 아닌 경우)
        if (button == 1 && guiStateManager.isNoClip && this.client != null && this.client.player != null) {
            if (!this.client.player.isCreative()) {
                this.client.player.getAbilities().flying = false;
            }
            guiStateManager.isNoClip = false;
        }

        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // 크리에이티브 패널 검색 입력 처리 (백스페이스, Escape)
        if (rightTabManager != null) {
            DockablePanel activePanel = rightTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.CREATIVE) {
                if (keyCode == 259) {  // 백스페이스
                    PanelContentRenderer.handleCreativeSearchInput("\b");
                    return true;
                } else if (keyCode == 256) {  // Escape
                    PanelContentRenderer.clearCreativeSearch();
                    return true;
                }
            }
        }

        // 속성 패널 키 입력 처리 (최우선)
        if (ItemPropertiesPanel.handleKeyPress(keyCode, scanCode)) {
            return true;
        }

        // DockablePanel 속성 패널 키 입력 처리 (leftBottomTabManager)
        if (leftBottomTabManager != null) {
            DockablePanel activePanel = leftBottomTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES) {
                if (activePanel.handlePropertiesKeyPress(keyCode, scanCode, (char)0)) {
                    return true;
                }
            }
        }

        // DockablePanel 속성 패널 키 입력 처리 (leftTabManager)
        if (leftTabManager != null) {
            DockablePanel activePanel = leftTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES) {
                if (activePanel.handlePropertiesKeyPress(keyCode, scanCode, (char)0)) {
                    return true;
                }
            }
        }

        // DockablePanel 속성 패널 키 입력 처리 (leftTopTabManager)
        if (leftTopTabManager != null) {
            DockablePanel activePanel = leftTopTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES) {
                if (activePanel.handlePropertiesKeyPress(keyCode, scanCode, (char)0)) {
                    return true;
                }
            }
        }

        if (this.client != null && this.client.options != null) {
            // 숫자 키(1-9)로 핫바 선택
            if (this.client.player != null) {
                for (int i = 0; i < 9; i++) {
                    if (this.client.options.hotbarKeys[i].matchesKey(keyCode, scanCode)) {
                        this.client.player.getInventory().selectedSlot = i;
                        LOGGER.info("Hotbar slot selected via key: {}", i);
                        return true;
                    }
                }
            }


            // Ctrl+X: 잘라내기
            if (Screen.hasControlDown() && keyCode == 88) { // 'X' key
                int focusedSlot = InventoryClickHandler.getFocusedSlot();
                if (focusedSlot != -1 && focusedSlot != 41 && this.client.player != null) {
                    InventoryClickHandler.cutItem(this.client.player, focusedSlot);
                    return true;
                }
            }

            // Ctrl+C: 복사
            if (Screen.hasControlDown() && keyCode == 67) { // 'C' key
                int focusedSlot = InventoryClickHandler.getFocusedSlot();
                if (focusedSlot != -1 && focusedSlot != 41 && this.client.player != null) {
                    InventoryClickHandler.copyItem(this.client.player, focusedSlot);
                    return true;
                }
            }

            // Ctrl+V: 붙여넣기
            if (Screen.hasControlDown() && keyCode == 86) { // 'V' key
                int focusedSlot = InventoryClickHandler.getFocusedSlot();
                if (focusedSlot != -1 && focusedSlot != 41 && this.client.player != null) {
                    InventoryClickHandler.pasteItem(this.client.player, focusedSlot);
                    return true;
                }
            }

            // Q키: 드래그 중인 아이템 버리기
            if (this.client.options.dropKey.matchesKey(keyCode, scanCode)) {
                ItemStack draggedStack = guiStateManager.dragState.getStack();
                if (!draggedStack.isEmpty() && this.client.player != null) {
                    this.client.player.dropItem(draggedStack, true);
                    guiStateManager.dragState.clear();
                    LOGGER.info("Dropped dragged item");
                    return true;
                }
            }

            // 인벤토리 키는 차단
            if (this.client.options.inventoryKey.matchesKey(keyCode, scanCode)) {
                return true;
            }

            // 이동 키들은 플레이어에게 전달
            if (this.client.options.forwardKey.matchesKey(keyCode, scanCode) ||
                this.client.options.backKey.matchesKey(keyCode, scanCode) ||
                this.client.options.leftKey.matchesKey(keyCode, scanCode) ||
                this.client.options.rightKey.matchesKey(keyCode, scanCode) ||
                this.client.options.jumpKey.matchesKey(keyCode, scanCode) ||
                this.client.options.sneakKey.matchesKey(keyCode, scanCode) ||
                this.client.options.sprintKey.matchesKey(keyCode, scanCode)) {
                return false;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        // 크리에이티브 패널 검색 입력 처리
        if (rightTabManager != null) {
            DockablePanel activePanel = rightTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.CREATIVE) {
                PanelContentRenderer.handleCreativeSearchInput(String.valueOf(chr));
                return true;
            }
        }

        // DockablePanel 속성 패널 문자 입력 처리 (leftBottomTabManager)
        if (leftBottomTabManager != null) {
            DockablePanel activePanel = leftBottomTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES) {
                if (activePanel.handlePropertiesKeyPress(0, 0, chr)) {
                    return true;
                }
            }
        }

        // DockablePanel 속성 패널 문자 입력 처리 (leftTabManager)
        if (leftTabManager != null) {
            DockablePanel activePanel = leftTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES) {
                if (activePanel.handlePropertiesKeyPress(0, 0, chr)) {
                    return true;
                }
            }
        }

        // DockablePanel 속성 패널 문자 입력 처리 (leftTopTabManager)
        if (leftTopTabManager != null) {
            DockablePanel activePanel = leftTopTabManager.getActivePanel();
            if (activePanel != null && activePanel.panelType == DockablePanel.PanelType.PROPERTIES) {
                if (activePanel.handlePropertiesKeyPress(0, 0, chr)) {
                    return true;
                }
            }
        }

        return super.charTyped(chr, modifiers);
    }

    @Override
    public void close() {
        // 마우스 고정 해제
        unlockMouse();

        // 드래그 중인 아이템이 있으면 인벤토리에 반환
        ItemStack draggedStack = guiStateManager.dragState.getStack();
        if (!draggedStack.isEmpty() && this.client != null && this.client.player != null) {
            // 비어있는 슬롯에 아이템 반환
            for (int i = 0; i < 36; i++) {
                ItemStack slot = this.client.player.getInventory().getStack(i);
                if (slot.isEmpty()) {
                    this.client.player.getInventory().setStack(i, draggedStack.copy());
                    guiStateManager.dragState.clear();
                    LOGGER.info("Returned dragged item to inventory");
                    break;
                }
            }

            // 비어있는 슬롯이 없으면 바닥에 드롭
            if (!guiStateManager.dragState.isEmpty()) {
                this.client.player.dropItem(guiStateManager.dragState.getStack(), true);
                guiStateManager.dragState.clear();
                LOGGER.info("Dropped remaining items");
            }
        }

        config.panels.put("inventory", new PanelConfig.PanelData(
            inventoryPanel.x, inventoryPanel.y,
            inventoryPanel.width, inventoryPanel.height,
            inventoryPanel.dockMode, inventoryPanel.splitRatio
        ));
        config.panels.put("creative", new PanelConfig.PanelData(
            creativePanel.x, creativePanel.y,
            creativePanel.width, creativePanel.height,
            creativePanel.dockMode, creativePanel.splitRatio
        ));
        PanelConfig.save(config);
        LOGGER.info("GUI closed, config saved");
        if (this.client != null) {
            this.client.setScreen(null);
        }
    }

    private void updatePropertiesPanel(int slotIndex) {
        if (this.client == null || this.client.player == null) {
            return;
        }

        ItemStack itemStack = this.client.player.getInventory().getStack(slotIndex);
        TabManager[] managers = {
            leftBottomTabManager, leftTabManager, leftTopTabManager,
            rightBottomTabManager, rightTabManager, rightTopTabManager
        };

        for (TabManager manager : managers) {
            if (manager == null) {
                continue;
            }

            for (TabManager.Tab tab : manager.getTabs()) {
                if (tab.panel != null && tab.panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                    tab.panel.setPropertiesItem(itemStack, slotIndex);
                }
            }
        }
    }
}
