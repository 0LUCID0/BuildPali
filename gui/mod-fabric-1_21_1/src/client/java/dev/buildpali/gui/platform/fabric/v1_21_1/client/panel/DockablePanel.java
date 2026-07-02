package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.integration.CommandBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EventBatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockPropertyFilter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockStateInspector;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockViewport3D;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.InputLatencyMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.MemoryProfiler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.RenderingPerformanceMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pool.ObjectPoolManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.RenderCacheManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import dev.buildpali.gui.integration.CommandBuilder;

/**
 * 도킹 가능한 패널 - 탭에 부착되는 콘텐츠 컨테이너
 *
 * 아키텍처:
 * TabManager (탭 UI) -> DockablePanel (패널 컨테이너) -> ContentRenderer/Handler (실제 기능)
 *
 * 역할:
 * - 패널의 위치, 크기, 도킹 모드 관리
 * - 패널 배경 및 테두리 렌더링
 * - 패널 타입별로 적절한 렌더러/핸들러 호출
 * - 리사이징 엣지 감지
 * - 마우스 오버 감지
 *
 * 실제 기능 구현은 다음으로 위임:
 * - PanelContentRenderer: 인벤토리, 크리에이티브 렌더링
 * - ComponentEditor: 속성 편집 기능
 * - InventoryClickHandler: 인벤토리 클릭 로직
 * - PlayerMannequinRenderer: 마네킹 렌더링
 */
@Environment(EnvType.CLIENT)
public class DockablePanel {
    private static final int SLOT_SIZE = 18;

    // ========== 패널별 컨텐츠 크기 상수 (최적화) ==========

    // 인벤토리 패널 크기 계산 (최적화)
    // 상단 여유: 10px (98 → 10)
    // 핫바: 30px (제목 12 + 슬롯 18)
    // 인벤토리: 70px (간격 1 + 제목 12 + 슬롯 3행 57)
    // 마네킹: 85px (여유 5 + 높이 80)
    // 버튼: 20px (손 바꾸기)
    // 하단 여유: 5px
    // 총 높이: 10 + 30 + 70 + 85 + 20 + 5 = 220 (130px 절감, 37% 감소)
    private static final int INVENTORY_CONTENT_HEIGHT = 220;  // 350 → 220
    private static final int INVENTORY_CONTENT_WIDTH = 200;   // 220 → 200

    // 크리에이티브 패널 크기 계산 (최적화 v2)
    // 상단 여유: 10px
    // 카테고리 버튼: 100px (3x3 그리드, 더 촘촘하게)
    // 검색 박스: 25px
    // 아이템 그리드: 350px (적절한 아이템 수)
    // 필터 체크박스: 60px (간격 줄임)
    // 하단 여유: 10px
    // 총 높이: 10 + 100 + 25 + 350 + 60 + 10 = 555 (95px 추가 절감)
    private static final int CREATIVE_CONTENT_HEIGHT = 555;   // 650 → 555
    private static final int CREATIVE_CONTENT_WIDTH = 360;    // 380 → 360

    // NBT 편집기 패널 (최적화)
    // 총 높이: 450 (50px 절감, 10% 감소)
    private static final int NBT_EDITOR_CONTENT_HEIGHT = 450; // 500 → 450
    private static final int NBT_EDITOR_CONTENT_WIDTH = 280;  // 300 → 280

    // 레시피 뷰어 패널 (최적화)
    // 총 높이: 550 (50px 절감, 8% 감소)
    private static final int RECIPE_VIEWER_CONTENT_HEIGHT = 550; // 600 → 550
    private static final int RECIPE_VIEWER_CONTENT_WIDTH = 330;  // 350 → 330

    // 엔티티 관리 패널 (최적화)
    // 총 높이: 650 (50px 절감, 7% 감소)
    private static final int ENTITY_MANAGER_CONTENT_HEIGHT = 650; // 700 → 650
    private static final int ENTITY_MANAGER_CONTENT_WIDTH = 280;  // 300 → 280

    // 모니터링 패널 (최적화)
    // 총 높이: 350 (50px 절감, 13% 감소)
    private static final int MONITORING_CONTENT_HEIGHT = 350; // 400 → 350
    private static final int MONITORING_CONTENT_WIDTH = 260;  // 280 → 260

    // 크리에이티브 도구 패널들 (공통 크기)
    private static final int CREATIVE_TOOL_CONTENT_HEIGHT = 400;
    private static final int CREATIVE_TOOL_CONTENT_WIDTH = 280;

    // ========== 패널 타입 정의 ==========

    public enum PanelType {
        INVENTORY("인벤토리"),
        CREATIVE("크리에이티브"),
        PROPERTIES("속성 편집기"),
        NBT_EDITOR("NBT 편집기"),
        RECIPE_VIEWER("레시피 뷰어"),
        ENTITY_MANAGER("엔티티 관리"),
        MONITORING("모니터링"),
        // 크리에이티브 도구 패널 (10 기능)
        BLOCK_HISTORY("블록 히스토리"),
        BLOCK_STATE_INSPECTOR("블록 상태 검사기"),
        BLOCK_VIEWPORT_3D("3D 뷰포트"),
        GRADIENT_BUILDER("그라디언트 빌더"),
        PALETTE_MANAGER("팔레트 관리"),
        COLOR_FILTER("색상 필터"),
        CUSTOM_COLLECTION("커스텀 컬렉션"),
        PROPERTY_FILTER("속성 필터"),
        // ── 월드 에디터 기능 패널 (베드락 월드에디터 수준) ──
        SHAPE("도형 생성"),
        SELECTION("선택 도구"),
        CLIPBOARD("클립보드"),
        HISTORY("히스토리"),
        TERRAIN("지형 편집"),
        IO("3D I/O"),
        AI("AI 어시스턴트"),
        SETTINGS("설정"),
        // ── 편집 도구 (owo 전용, Phase B 도킹 통합) ──
        OPERATIONS("편집"),
        BRUSH("브러시"),
        GENERATE("생성"),
        MASK("마스크"),
        PATTERN("패턴 팔레트"),
        BIOME("바이옴"),
        REGION_INFO("영역 정보");

        public final String displayName;

        PanelType(String displayName) {
            this.displayName = displayName;
        }
    }

    // ========== 패널 상태 ==========

    public final PanelType panelType;

    public int width;
    public int height;
    public int x;
    public int y;
    public int dockMode; // 0=left, 1=right, 2=floating, 3=leftTop, 4=leftBottom, 5=rightTop, 6=rightBottom
    public float splitRatio = 0.5f; // 상하 분할 비율 (0.0 ~ 1.0)

    // ========== 기능별 핸들러/에디터 ==========

    // 속성 편집기용
    private ItemStack propertiesItemStack = ItemStack.EMPTY;
    private int propertiesSlotIndex = -1;
    private final ComponentEditor componentEditor = new ComponentEditor(); // 속성 편집 기능

    // 월드 에디터 패널 상태 (SHAPE, SELECTION, CLIPBOARD, HISTORY, TERRAIN, IO, AI, SETTINGS)
    private WorldEditorPanelState worldEditorState; // lazy init

    // 모니터링 갱신 속도 제어
    private long lastMonitoringUpdateTime = 0;
    private static final long MONITORING_UPDATE_INTERVAL = 200; // 200ms마다 갱신 (약 5FPS)

    // ========== 브라우저 탭 스타일: 각 패널별 스크롤 오프셋 ==========
    private int inventoryScrollX = 0;
    private int inventoryScrollY = 0;
    private int creativeScrollX = 0;
    private int creativeScrollY = 0;
    private int nbtEditorScrollX = 0;
    private int nbtEditorScrollY = 0;
    private int recipeViewerScrollX = 0;
    private int recipeViewerScrollY = 0;
    private int entityManagerScrollX = 0;
    private int entityManagerScrollY = 0;
    private int monitoringScrollX = 0;
    private int monitoringScrollY = 0;

    // 크리에이티브 도구 패널들의 스크롤
    private int creativeToolScrollX = 0;
    private int creativeToolScrollY = 0;

    // ========== 스크롤바 드래그 상태 ==========
    private boolean isDraggingScrollbar = false;
    private boolean isDraggingVertical = false; // true: 세로, false: 가로
    private int dragStartX = 0;
    private int dragStartY = 0;
    private int dragStartScrollX = 0;
    private int dragStartScrollY = 0;

    // ========== 리사이징 관련 ==========
    public static final int MIN_PANEL_WIDTH = 200;
    public static final int MAX_PANEL_WIDTH = 600;
    public static final int MIN_PANEL_HEIGHT = 150;
    public static final int MAX_PANEL_HEIGHT = 800;
    private static final int RESIZE_EDGE_WIDTH = 5; // 드래그 감지 영역 너비

    private int configuredWidth = -1; // 사용자가 설정한 너비 (-1이면 기본값)
    private int configuredHeight = -1; // 사용자가 설정한 높이 (-1이면 기본값)

    /**
     * owo-lib가 해당 패널 콘텐츠를 독 안에 직접 렌더링할 때 true.
     * true이면 vanilla WorldEditorPanelRenderer 렌더링을 건너뜀.
     */
    public boolean skipWorldEditorContent = false;

    /**
     * 속성 패널에 표시할 아이템 설정
     */
    public void setPropertiesItem(ItemStack itemStack, int slotIndex) {
        this.propertiesItemStack = itemStack.copy();
        this.propertiesSlotIndex = slotIndex;
        // 컴포넌트 편집기에 아이템 로드
        componentEditor.loadFromItem(this.propertiesItemStack);
    }

    /**
     * 속성 패널의 아이템 가져오기
     */

    /**
     * 포커싱된 슬롯에서 자동으로 아이템 속성 업데이트
     */
    private void updatePropertiesFromFocus() {
        if (panelType != PanelType.PROPERTIES) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }

        // 포커싱된 슬롯 가져오기
        int focusedSlot = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler.getFocusedSlot();

        // 포커싱된 슬롯이 있으면 ItemPropertiesPanel로 표시
        if (focusedSlot >= 0 && focusedSlot < 41) {
            ItemStack focusedItem = client.player.getInventory().getStack(focusedSlot);

            // ItemPropertiesPanel이 열려있으면
            if (ItemPropertiesPanel.isVisible()) {
                boolean slotChanged = (focusedSlot != propertiesSlotIndex);
                boolean itemChanged = !ItemStack.areEqual(focusedItem, propertiesItemStack);

                // 슬롯/아이템이 변경되었으면 show 호출
                if (slotChanged || itemChanged) {
                    // ========== 도킹 패널 위치/크기에 맞춤 (올바른 방식) ==========
                    ItemPropertiesPanel.showWithSize(this.x, this.y, this.width, this.height, focusedItem, focusedSlot);
                } else {
                    // 아이템은 같지만 위치/크기만 업데이트
                    ItemPropertiesPanel.updatePositionAndSize(this.x, this.y, this.width, this.height);
                }
            } else {
                // 처음 열 때도 도킹 패널 위치/크기에 맞춤
                ItemPropertiesPanel.showWithSize(this.x, this.y, this.width, this.height, focusedItem, focusedSlot);
            }

            // 내부 상태도 업데이트 (호환성 유지)
            propertiesItemStack = focusedItem.copy();
            propertiesSlotIndex = focusedSlot;
        }
    }

    public DockablePanel(int width, int height, int startX, int startY, int dockMode, PanelType panelType) {
        this.width = width;
        this.height = height;
        this.x = startX;
        this.y = startY;
        this.dockMode = dockMode;
        this.panelType = panelType;
    }

    // 기존 호환성을 위한 생성자
    public DockablePanel(int width, int height, int startX, int startY, int dockMode, boolean isCreative) {
        this(width, height, startX, startY, dockMode,
            isCreative ? PanelType.CREATIVE : PanelType.INVENTORY);
    }

    public void render(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer,
                      int screenWidth, int screenHeight, int leftPanelW, int rightPanelW, int toolbarH) {
        // 탭 바 높이 (26px)
        int panelStartY = toolbarH + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int availableHeight = screenHeight - panelStartY - 1;

        // splitRatio 범위 보정
        splitRatio = Math.max(0.2f, Math.min(0.8f, splitRatio));
        int topHeight = (int)(availableHeight * splitRatio);
        int bottomHeight = availableHeight - topHeight;

        boolean externallyLaidOut = (dockMode != 2) && (y >= panelStartY + GuiLayoutConstants.TAB_BAR_HEIGHT);

        // 도킹 모드에 따라 위치 조정 (플로팅 모드(2)는 위치 변경 안함)
        if (dockMode == 0) {
            if (!externallyLaidOut) {
                x = 0;
                y = panelStartY;
                width = leftPanelW;
                height = availableHeight;
            }
        } else if (dockMode == 1) {
            if (!externallyLaidOut) {
                x = screenWidth - rightPanelW;
                y = panelStartY;
                width = rightPanelW;
                height = availableHeight;
            }
        } else if (dockMode == 2) {
            // FLOATING: 현재 위치/크기 유지 (사용자가 설정한 위치 존중)
            // 메뉴 바 영역 침범 방지
            y = Math.max(y, panelStartY);
        } else if (dockMode == 3) { // left top
            if (!externallyLaidOut) {
                x = 0;
                y = panelStartY;
                width = leftPanelW;
                height = topHeight;
            }
        } else if (dockMode == 4) { // left bottom
            if (!externallyLaidOut) {
                x = 0;
                y = panelStartY + topHeight + GuiLayoutConstants.TAB_BAR_HEIGHT;
                width = leftPanelW;
                height = bottomHeight - GuiLayoutConstants.TAB_BAR_HEIGHT;
            }
        } else if (dockMode == 5) { // right top
            if (!externallyLaidOut) {
                x = screenWidth - rightPanelW;
                y = panelStartY;
                width = rightPanelW;
                height = topHeight;
            }
        } else if (dockMode == 6) { // right bottom
            if (!externallyLaidOut) {
                x = screenWidth - rightPanelW;
                y = panelStartY + topHeight + GuiLayoutConstants.TAB_BAR_HEIGHT;
                width = rightPanelW;
                height = bottomHeight - GuiLayoutConstants.TAB_BAR_HEIGHT;
            }
        }

        // ========== 패널 배경 렌더링 ==========
        int panelBg = UIThemeManager.getColor("surface");
        int panelBorder = UIThemeManager.getColor("border");

        context.fill(x, y, x + width, y + height, panelBg);
        context.fill(x - 1, y, x, y + height, panelBorder); // 좌측
        context.fill(x + width, y, x + width + 1, y + height, panelBorder); // 우측
        context.fill(x, y - 1, x + width, y, panelBorder); // 상단
        context.fill(x, y + height, x + width, y + height + 1, panelBorder); // 하단

        // ========== 타이틀바는 탭에서 렌더링하므로 패널에서는 제거 ==========
        // 웹 브라우저 스타일: 탭 = 타이틀, 패널 = 컨텐츠만

        // ========== 컨텐츠 렌더링 - 브라우저 탭 구조 적용 ==========
        // PROPERTIES 패널은 별도 처리 (Scissor 중첩 방지)
        if (panelType == PanelType.PROPERTIES) {
            // 포커싱된 슬롯이 있으면 자동으로 해당 아이템 표시
            updatePropertiesFromFocus();

            // ItemPropertiesPanel이 열려있으면 그것을 렌더링
            if (ItemPropertiesPanel.isVisible()) {
                ItemPropertiesPanel.render(context, textRenderer);
            } else {
                // 패널이 안 열려있으면 안내 메시지 표시
                int contentX = this.x + 15;
                int contentStartY = this.y + 15;
                int viewportY = y;
                int viewportHeight = height; // 스크롤바 포함 전체 높이

                // ========== 메뉴 바 영역 침범 방지: Scissor 상단을 TOOLBAR_HEIGHT 아래로 제한 ==========
                int scissorTop = Math.max(viewportY, GuiLayoutConstants.TOOLBAR_HEIGHT);
                int scissorBottom = viewportY + viewportHeight;

                context.enableScissor(x, scissorTop, x + width, scissorBottom);
                try {
                    context.drawTextWithShadow(textRenderer, "§l아이템 속성", contentX, contentStartY, 0xFFFFFF);
                    context.drawTextWithShadow(textRenderer, "", contentX, contentStartY + 20, 0xFF888888);
                    context.drawTextWithShadow(textRenderer, "§6Ctrl+클릭 §f또는 §6Ctrl+우클릭→속성", contentX, contentStartY + 40, 0xFFFFFF);
                    context.drawTextWithShadow(textRenderer, "으로 아이템 속성을 확인하세요", contentX, contentStartY + 55, 0xFF888888);
                } finally {
                    context.disableScissor();
                }

                // ========== 스크롤바 렌더링 (다른 패널과 동일) ==========
                // 컨텐츠가 없어도 스크롤바 영역은 표시 (웹 브라우저 스타일)
                int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
                int actualViewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;
                int maxScrollY = 0; // 안내 메시지만 있으므로 스크롤 없음
                int maxScrollX = 0;

                ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, 0, maxScrollY);
                ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, 0, maxScrollX);
            }
        } else {
            // ========== SCISSOR 적용: 패널 전체 영역 (타이틀바 없음) ==========
            int viewportY = y; // 타이틀바 제거로 패널 상단부터 시작
            int viewportHeight = height; // 스크롤바 포함 전체 높이

            // ========== 메뉴 바 영역 침범 방지: Scissor 상단을 TOOLBAR_HEIGHT 아래로 제한 ==========
            int scissorTop = Math.max(viewportY, GuiLayoutConstants.TOOLBAR_HEIGHT);
            int scissorBottom = viewportY + viewportHeight;

            context.enableScissor(x, scissorTop, x + width, scissorBottom);

            try {
                // 컨텐츠 렌더링
                switch (panelType) {
                    case INVENTORY:
                        renderInventoryContent(context, textRenderer);
                        break;
                    case CREATIVE:
                        renderCreativeContent(context, textRenderer);
                        break;
                    case NBT_EDITOR:
                        renderNBTEditorContent(context, textRenderer);
                        break;
                    case RECIPE_VIEWER:
                        renderRecipeViewerContent(context, textRenderer);
                        break;
                    case ENTITY_MANAGER:
                        renderEntityManagerContent(context, textRenderer);
                        break;
                    case MONITORING:
                        renderMonitoringContent(context, textRenderer);
                        break;
                    case BLOCK_HISTORY:
                    case BLOCK_STATE_INSPECTOR:
                    case BLOCK_VIEWPORT_3D:
                    case GRADIENT_BUILDER:
                    case PALETTE_MANAGER:
                    case COLOR_FILTER:
                    case CUSTOM_COLLECTION:
                    case PROPERTY_FILTER:
                        renderCreativeToolContent(context, textRenderer);
                        break;
                    // ── 월드 에디터 패널들 ──────────────────────────
                    case SHAPE:
                        renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                        break;
                    case SELECTION:
                        renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                        break;
                    case CLIPBOARD:
                        renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                        break;
                    case HISTORY:
                        renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                        break;
                    case TERRAIN:
                        renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                        break;
                    case IO:
                        renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                        break;
                    case AI:
                        renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                        break;
                    case SETTINGS:
                        renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                        break;
                }
            } finally {
                // ========== SCISSOR 해제: 렌더링 완료 후 반드시 해제 ==========
                context.disableScissor();
            }
        }
    }

    /**
     * 속성 패널 마우스 클릭 처리
     */
    public boolean handlePropertiesClick(double mouseX, double mouseY) {
        if (panelType != PanelType.PROPERTIES) {
            return false;
        }

        // ItemPropertiesPanel이 열려있으면 그쪽으로 위임
        if (ItemPropertiesPanel.isVisible()) {
            return ItemPropertiesPanel.handleClick(mouseX, mouseY);
        }

        return false;
    }


    // NBT 편집기 패널 렌더링
    private void renderNBTEditorPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, "NBT 편집기", contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, "[구현 예정]", contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    // 레시피 뷰어 패널 렌더링
    private void renderRecipeViewerPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, "레시피 뷰어", contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, "[구현 예정]", contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    // 엔티티 관리 패널 렌더링
    private void renderEntityManagerPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, "엔티티 관리", contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, "[구현 예정]", contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    private void renderMonitoringPanel(DrawContext context, int x, int y, TextRenderer textRenderer) {
        // 갱신 속도 제어: 200ms마다만 업데이트
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastMonitoringUpdateTime < MONITORING_UPDATE_INTERVAL) {
            // 캐시된 데이터 사용 (이전 갱신 데이터 표시)
            renderMonitoringCached(context, x, y, textRenderer);
            return;
        }
        lastMonitoringUpdateTime = currentTime;

        // 실제 데이터 갱신
        int lineHeight = 12;
        int cursorY = y + 4;
        int textColor = UIThemeManager.getColor("text_primary");

        String fps = String.format("FPS: %.1f (Avg: %.1f)",
            RenderingPerformanceMonitor.getCurrentFPS(),
            RenderingPerformanceMonitor.getAverageFPS());
        context.drawTextWithShadow(textRenderer, fps, x, cursorY, textColor);
        cursorY += lineHeight;

        String frame = String.format("Frame: %.2fms", RenderingPerformanceMonitor.getFrameTimeMs());
        context.drawTextWithShadow(textRenderer, frame, x, cursorY, textColor);
        cursorY += lineHeight;

        String drawCalls = "Draw Calls: " + RenderingPerformanceMonitor.getDrawCallsThisFrame();
        context.drawTextWithShadow(textRenderer, drawCalls, x, cursorY, textColor);
        cursorY += lineHeight;

        String grade = RenderingPerformanceMonitor.getPerformanceGrade();
        context.drawTextWithShadow(textRenderer, grade, x, cursorY,
            grade.contains("A+") || grade.contains("A") ? 0xFF00FF00 : 0xFFFF0000);
        cursorY += lineHeight;

        String mem = String.format("Mem: %dMB (%.1f%%)",
            MemoryProfiler.getUsedMemoryMB(),
            MemoryProfiler.getMemoryUsagePercent());
        context.drawTextWithShadow(textRenderer, mem, x, cursorY, textColor);
        cursorY += lineHeight;

        String gc = "GC: " + MemoryProfiler.getGCCount() + " (last " +
            MemoryProfiler.getTimeSinceLastGC() + "ms)";
        context.drawTextWithShadow(textRenderer, gc, x, cursorY, textColor);
        cursorY += lineHeight;

        String pool = String.format("Pool: %.1f%% reuse", ObjectPoolManager.getTotalReuseRate());
        context.drawTextWithShadow(textRenderer, pool, x, cursorY, textColor);
        cursorY += lineHeight;

        String cache = String.format("Cache: %.1f%% hit", RenderCacheManager.getHitRate() * 100);
        context.drawTextWithShadow(textRenderer, cache, x, cursorY, textColor);
        cursorY += lineHeight;

        String latency = String.format("Latency: %.1fms", InputLatencyMonitor.getAverageLatency());
        context.drawTextWithShadow(textRenderer, latency, x, cursorY, textColor);
        cursorY += lineHeight;

        String batch = String.format("Batch: %.1f%% (Q:%d)",
            EventBatcher.getBatchingEfficiency(),
            EventBatcher.getQueueSize());
        context.drawTextWithShadow(textRenderer, batch, x, cursorY, textColor);
    }

    /**
     * 모니터링 캐시된 데이터 렌더링 (갱신 속도 제어)
     */
    private void renderMonitoringCached(DrawContext context, int x, int y, TextRenderer textRenderer) {
        // 마지막 갱신 이후 200ms 이내면 같은 데이터 표시
        int lineHeight = 12;
        int cursorY = y + 4;
        int textColor = UIThemeManager.getColor("text_primary");

        String fps = String.format("FPS: %.1f (Avg: %.1f)",
            RenderingPerformanceMonitor.getCurrentFPS(),
            RenderingPerformanceMonitor.getAverageFPS());
        context.drawTextWithShadow(textRenderer, fps, x, cursorY, textColor);
        cursorY += lineHeight;

        String frame = String.format("Frame: %.2fms", RenderingPerformanceMonitor.getFrameTimeMs());
        context.drawTextWithShadow(textRenderer, frame, x, cursorY, textColor);
        cursorY += lineHeight;

        String drawCalls = "Draw Calls: " + RenderingPerformanceMonitor.getDrawCallsThisFrame();
        context.drawTextWithShadow(textRenderer, drawCalls, x, cursorY, textColor);
        cursorY += lineHeight;

        String grade = RenderingPerformanceMonitor.getPerformanceGrade();
        context.drawTextWithShadow(textRenderer, grade, x, cursorY,
            grade.contains("A+") || grade.contains("A") ? 0xFF00FF00 : 0xFFFF0000);
        cursorY += lineHeight;

        String mem = String.format("Mem: %dMB (%.1f%%)",
            MemoryProfiler.getUsedMemoryMB(),
            MemoryProfiler.getMemoryUsagePercent());
        context.drawTextWithShadow(textRenderer, mem, x, cursorY, textColor);
        cursorY += lineHeight;

        String gc = "GC: " + MemoryProfiler.getGCCount() + " (last " +
            MemoryProfiler.getTimeSinceLastGC() + "ms)";
        context.drawTextWithShadow(textRenderer, gc, x, cursorY, textColor);
        cursorY += lineHeight;

        String pool = String.format("Pool: %.1f%% reuse", ObjectPoolManager.getTotalReuseRate());
        context.drawTextWithShadow(textRenderer, pool, x, cursorY, textColor);
        cursorY += lineHeight;

        String cache = String.format("Cache: %.1f%% hit", RenderCacheManager.getHitRate() * 100);
        context.drawTextWithShadow(textRenderer, cache, x, cursorY, textColor);
        cursorY += lineHeight;

        String latency = String.format("Latency: %.1fms", InputLatencyMonitor.getAverageLatency());
        context.drawTextWithShadow(textRenderer, latency, x, cursorY, textColor);
        cursorY += lineHeight;

        String batch = String.format("Batch: %.1f%% (Q:%d)",
            EventBatcher.getBatchingEfficiency(),
            EventBatcher.getQueueSize());
        context.drawTextWithShadow(textRenderer, batch, x, cursorY, textColor);
    }


    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    /**
     * 마우스 스크롤 처리
     * @param mouseX 마우스 X 좌표
     * @param mouseY 마우스 Y 좌표
     * @param scrollDelta 스크롤 델타 (양수: 위로, 음수: 아래로)
     * @return 스크롤이 처리되었으면 true
     */
    /**
     * 스크롤 처리 (기존 메서드 - 하위 호환성)
     */
    public boolean handleScroll(double mouseX, double mouseY, double scrollDelta) {
        return handleScroll(mouseX, mouseY, scrollDelta, false);
    }

    /**
     * 스크롤 처리 (Shift 키로 가로/세로 전환)
     * @param mouseX 마우스 X 좌표
     * @param mouseY 마우스 Y 좌표
     * @param scrollDelta 스크롤 델타 (양수: 위로, 음수: 아래로)
     * @param isShiftPressed Shift 키 눌림 여부 (true: 가로 스크롤, false: 세로 스크롤)
     * @return 스크롤 처리 여부
     */
    public boolean handleScroll(double mouseX, double mouseY, double scrollDelta, boolean isShiftPressed) {
        // 패널 영역 체크
        if (!isMouseOver(mouseX, mouseY)) {
            return false;
        }

        // 스크롤 양 계산 (10픽셀 단위)
        int scrollAmount = (int)(scrollDelta * 10);

        // Shift 키로 가로/세로 스크롤 전환
        if (isShiftPressed) {
            // 가로 스크롤
            return handleHorizontalScroll(scrollAmount);
        } else {
            // 세로 스크롤 (기존 동작)
            return handleVerticalScroll(scrollAmount);
        }
    }

    /**
     * 세로 스크롤 처리 (기존 로직)
     */
    private boolean handleVerticalScroll(int scrollAmount) {
        // 패널 타입별 세로 스크롤 처리
        switch (panelType) {
            case INVENTORY:
                return handleInventoryScroll(scrollAmount);
            case CREATIVE:
                return handleCreativeScroll(scrollAmount);
            case NBT_EDITOR:
                return handleNBTEditorScroll(scrollAmount);
            case RECIPE_VIEWER:
                return handleRecipeViewerScroll(scrollAmount);
            case ENTITY_MANAGER:
                return handleEntityManagerScroll(scrollAmount);
            case MONITORING:
                return handleMonitoringScroll(scrollAmount);
            case PROPERTIES:
                // 속성 패널은 ItemPropertiesPanel에서 별도 처리
                return false;
            case BLOCK_HISTORY:
            case BLOCK_STATE_INSPECTOR:
            case BLOCK_VIEWPORT_3D:
            case GRADIENT_BUILDER:
            case PALETTE_MANAGER:
            case COLOR_FILTER:
            case CUSTOM_COLLECTION:
            case PROPERTY_FILTER:
                return handleCreativeToolScroll(scrollAmount);
            // ── 월드 에디터 패널 스크롤 ──
            case SHAPE:
            case SELECTION:
            case CLIPBOARD:
            case HISTORY:
            case TERRAIN:
            case IO:
            case AI:
            case SETTINGS:
                return handleWorldEditorScroll(scrollAmount);
        }
        return false;
    }

    /**
     * 가로 스크롤 처리 (새로 추가)
     */
    private boolean handleHorizontalScroll(int scrollAmount) {
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int maxScrollX = 0;

        // 패널 타입별 가로 스크롤 처리
        switch (panelType) {
            case INVENTORY:
                maxScrollX = Math.max(0, INVENTORY_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    inventoryScrollX = Math.max(0, Math.min(maxScrollX, inventoryScrollX - scrollAmount));
                    return true;
                }
                break;
            case CREATIVE:
                maxScrollX = Math.max(0, CREATIVE_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    creativeScrollX = Math.max(0, Math.min(maxScrollX, creativeScrollX - scrollAmount));
                    return true;
                }
                break;
            case NBT_EDITOR:
                maxScrollX = Math.max(0, NBT_EDITOR_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    nbtEditorScrollX = Math.max(0, Math.min(maxScrollX, nbtEditorScrollX - scrollAmount));
                    return true;
                }
                break;
            case RECIPE_VIEWER:
                maxScrollX = Math.max(0, RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    recipeViewerScrollX = Math.max(0, Math.min(maxScrollX, recipeViewerScrollX - scrollAmount));
                    return true;
                }
                break;
            case ENTITY_MANAGER:
                maxScrollX = Math.max(0, ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    entityManagerScrollX = Math.max(0, Math.min(maxScrollX, entityManagerScrollX - scrollAmount));
                    return true;
                }
                break;
            case MONITORING:
                maxScrollX = Math.max(0, MONITORING_CONTENT_WIDTH - viewportWidth);
                if (maxScrollX > 0) {
                    monitoringScrollX = Math.max(0, Math.min(maxScrollX, monitoringScrollX - scrollAmount));
                    return true;
                }
                break;
            default:
                return false;
        }

        return false;
    }

    private boolean handleInventoryScroll(int scrollAmount) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT; // 타이틀바 제거

        int maxScrollY = Math.max(0, INVENTORY_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            inventoryScrollY = Math.max(0, Math.min(maxScrollY, inventoryScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleCreativeScroll(int scrollAmount) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int maxScrollY = Math.max(0, CREATIVE_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            creativeScrollY = Math.max(0, Math.min(maxScrollY, creativeScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleNBTEditorScroll(int scrollAmount) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int maxScrollY = Math.max(0, NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            nbtEditorScrollY = Math.max(0, Math.min(maxScrollY, nbtEditorScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleRecipeViewerScroll(int scrollAmount) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int maxScrollY = Math.max(0, RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            recipeViewerScrollY = Math.max(0, Math.min(maxScrollY, recipeViewerScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleEntityManagerScroll(int scrollAmount) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int maxScrollY = Math.max(0, ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            entityManagerScrollY = Math.max(0, Math.min(maxScrollY, entityManagerScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleMonitoringScroll(int scrollAmount) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int maxScrollY = Math.max(0, MONITORING_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            monitoringScrollY = Math.max(0, Math.min(maxScrollY, monitoringScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    private boolean handleCreativeToolScroll(int scrollAmount) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, CREATIVE_TOOL_CONTENT_HEIGHT - viewportHeight);

        if (maxScrollY > 0) {
            creativeToolScrollY = Math.max(0, Math.min(maxScrollY, creativeToolScrollY - scrollAmount));
            return true;
        }
        return false;
    }

    /**
     * 월드 에디터 패널 스크롤 처리
     */
    private boolean handleWorldEditorScroll(int scrollAmount) {
        WorldEditorPanelState state = getOrCreateWorldEditorState();
        int contentH = getWorldEditorContentHeight();
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, contentH - viewportHeight);
        if (maxScrollY > 0) {
            state.scrollY = Math.max(0, Math.min(maxScrollY, state.scrollY - scrollAmount));
            return true;
        }
        return false;
    }

    /**
     * 월드 에디터 패널 클릭 처리 (버튼/선택/스테퍼 모두 처리)
     */
    public boolean handleWorldEditorClick(double mouseX, double mouseY) {
        if (!isWorldEditorPanel()) return false;
        if (!isMouseOver(mouseX, mouseY)) return false;
        WorldEditorPanelState state = getOrCreateWorldEditorState();
        return switch (panelType) {
            case SHAPE     -> WorldEditorPanelRenderer.handleShapeClick(mouseX, mouseY, x, y, width, state);
            case SELECTION -> WorldEditorPanelRenderer.handleSelectionClick(mouseX, mouseY, x, y, width, state);
            case CLIPBOARD -> WorldEditorPanelRenderer.handleClipboardClick(mouseX, mouseY, x, y, width, state);
            case HISTORY   -> WorldEditorPanelRenderer.handleHistoryClick(mouseX, mouseY, x, y, width, state);
            case TERRAIN   -> WorldEditorPanelRenderer.handleTerrainClick(mouseX, mouseY, x, y, width, state);
            case IO        -> WorldEditorPanelRenderer.handleIoClick(mouseX, mouseY, x, y, width, state);
            case AI        -> WorldEditorPanelRenderer.handleAiClick(mouseX, mouseY, x, y, width, state);
            case SETTINGS  -> WorldEditorPanelRenderer.handleSettingsClick(mouseX, mouseY, x, y, width, state);
            default        -> false;
        };
    }

    /**
     * 월드 에디터 텍스트 입력용 키 처리
     */
    public boolean handleWorldEditorKeyPress(int keyCode, int scanCode, int modifiers) {
        if (!isWorldEditorPanel()) return false;
        WorldEditorPanelState state = getOrCreateWorldEditorState();
        boolean ctrl = net.minecraft.client.gui.screen.Screen.hasControlDown();
        boolean shift = net.minecraft.client.gui.screen.Screen.hasShiftDown();

        // ESC: 텍스트 포커스 해제
        if (keyCode == 256) {
            if (state.aiPromptFocused || state.ioFileNameFocused) {
                state.aiPromptFocused = false;
                state.ioFileNameFocused = false;
                state.ioMouseSelecting = false;
                return true;
            }
            return false;
        }

        // Ctrl+Enter: AI 즉시 실행
        if (panelType == PanelType.AI && ctrl && (keyCode == 257 || keyCode == 335)) {
            CommandBuilder.sendAiCommand(
                WorldEditorPanelState.STYLE_IDS[Math.max(0, Math.min(state.aiStyleIndex, WorldEditorPanelState.STYLE_IDS.length - 1))],
                state.aiPrompt.isEmpty() ? "build" : state.aiPrompt);
            state.aiStatus = "AI 처리 중...";
            return true;
        }

        // Ctrl+S: IO 저장
        if (panelType == PanelType.IO && ctrl && (keyCode == 83)) {
            if (state.ioFileName != null && !state.ioFileName.isBlank()) {
                CommandBuilder.sendSchematicSaveCommand(state.ioFileName);
            }
            return true;
        }

        if (panelType == PanelType.IO && state.ioFileNameFocused) {
            return handleTextFieldKey(keyCode, true, state, ctrl, shift);
        }
        if (panelType == PanelType.AI && state.aiPromptFocused) {
            return handleTextFieldKey(keyCode, false, state, ctrl, shift);
        }
        return false;
    }

    /**
     * 월드 에디터 텍스트 입력용 문자 처리
     */
    public boolean handleWorldEditorCharTyped(char chr) {
        if (!isWorldEditorPanel()) return false;
        if (chr < 32 || chr == 127) return false;

        WorldEditorPanelState state = getOrCreateWorldEditorState();
        if (panelType == PanelType.IO && state.ioFileNameFocused) {
            String current = state.ioFileName == null ? "" : state.ioFileName;
            int cursor = Math.max(0, Math.min(state.ioCursorPos, current.length()));
            int selStart = Math.max(0, Math.min(state.ioSelectionStart, current.length()));
            int selEnd = Math.max(0, Math.min(state.ioSelectionEnd, current.length()));
            if (selStart > selEnd) {
                int t = selStart; selStart = selEnd; selEnd = t;
            }
            if (current.length() >= 96) return true;
            if (hasSelection(state.ioSelectionStart, state.ioSelectionEnd)) {
                current = current.substring(0, selStart) + current.substring(selEnd);
                cursor = selStart;
            }
            state.ioFileName = current.substring(0, cursor) + chr + current.substring(cursor);
            state.ioCursorPos = cursor + 1;
            state.ioSelectionStart = state.ioCursorPos;
            state.ioSelectionEnd = state.ioCursorPos;
            return true;
        }
        if (panelType == PanelType.AI && state.aiPromptFocused) {
            String current = state.aiPrompt == null ? "" : state.aiPrompt;
            int cursor = Math.max(0, Math.min(state.aiCursorPos, current.length()));
            int selStart = Math.max(0, Math.min(state.aiSelectionStart, current.length()));
            int selEnd = Math.max(0, Math.min(state.aiSelectionEnd, current.length()));
            if (selStart > selEnd) {
                int t = selStart; selStart = selEnd; selEnd = t;
            }
            if (current.length() >= 512) return true;
            if (hasSelection(state.aiSelectionStart, state.aiSelectionEnd)) {
                current = current.substring(0, selStart) + current.substring(selEnd);
                cursor = selStart;
            }
            state.aiPrompt = current.substring(0, cursor) + chr + current.substring(cursor);
            state.aiCursorPos = cursor + 1;
            state.aiSelectionStart = state.aiCursorPos;
            state.aiSelectionEnd = state.aiCursorPos;
            return true;
        }
        return false;
    }

    public boolean handleWorldEditorMouseDrag(double mouseX, double mouseY, int button) {
        if (!isWorldEditorPanel() || panelType != PanelType.IO) return false;
        WorldEditorPanelState state = getOrCreateWorldEditorState();
        if (button != 0) {
            state.ioMouseSelecting = false;
            return false;
        }
        if (!state.ioFileNameFocused || !state.ioMouseSelecting) return false;

        int fieldX = x + WorldEditorPanelRenderer.PAD;
        int fieldY = getIoInputFieldY(state);
        int fieldW = width - (WorldEditorPanelRenderer.PAD * 2);
        if (mouseY < fieldY || mouseY >= fieldY + WorldEditorPanelRenderer.BTN_H) {
            return false;
        }
        int clickOffset = (int) mouseX - (fieldX + 4);
        int estimated = Math.max(0, clickOffset / 6);
        int cursor = Math.max(0, Math.min(estimated, state.ioFileName.length()));
        state.ioCursorPos = cursor;
        state.ioSelectionEnd = cursor;
        return true;
    }

    private boolean handleTextFieldKey(int keyCode, boolean ioField, WorldEditorPanelState state, boolean ctrl, boolean shift) {
        String text = ioField ? (state.ioFileName == null ? "" : state.ioFileName)
                              : (state.aiPrompt == null ? "" : state.aiPrompt);
        int cursor = ioField ? state.ioCursorPos : state.aiCursorPos;
        int selStart = ioField ? state.ioSelectionStart : state.aiSelectionStart;
        int selEnd = ioField ? state.ioSelectionEnd : state.aiSelectionEnd;
        cursor = Math.max(0, Math.min(cursor, text.length()));

        if (ctrl && keyCode == 65) { // Ctrl+A
            selStart = 0;
            selEnd = text.length();
            cursor = text.length();
            applyFieldState(ioField, state, text, cursor, selStart, selEnd);
            return true;
        }
        if (ctrl && keyCode == 67) { // Ctrl+C
            String selected = extractSelection(text, selStart, selEnd);
            if (!selected.isEmpty() && MinecraftClient.getInstance() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(selected);
            }
            return true;
        }
        if (ctrl && keyCode == 88) { // Ctrl+X
            String selected = extractSelection(text, selStart, selEnd);
            if (!selected.isEmpty() && MinecraftClient.getInstance() != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(selected);
                text = removeSelection(text, selStart, selEnd);
                cursor = Math.min(Math.max(selStart, 0), text.length());
                selStart = cursor;
                selEnd = cursor;
                applyFieldState(ioField, state, text, cursor, selStart, selEnd);
            }
            return true;
        }
        if (ctrl && keyCode == 86) { // Ctrl+V
            String clip = MinecraftClient.getInstance() == null ? "" : MinecraftClient.getInstance().keyboard.getClipboard();
            if (clip == null) clip = "";
            if (!ioField) {
                // AI 는 멀티라인 허용
            } else {
                clip = clip.replace("\r", "").replace("\n", "");
            }
            if (!clip.isEmpty()) {
                if (hasSelection(selStart, selEnd)) {
                    text = removeSelection(text, selStart, selEnd);
                    cursor = Math.min(Math.max(selStart, 0), text.length());
                }
                int maxLen = ioField ? 96 : 512;
                int allowed = Math.max(0, maxLen - text.length());
                if (clip.length() > allowed) {
                    clip = clip.substring(0, allowed);
                }
                text = text.substring(0, cursor) + clip + text.substring(cursor);
                cursor += clip.length();
                selStart = cursor;
                selEnd = cursor;
                applyFieldState(ioField, state, text, cursor, selStart, selEnd);
            }
            return true;
        }

        boolean hadSelection = hasSelection(selStart, selEnd);
        int normSelStart = Math.min(selStart, selEnd);
        int normSelEnd = Math.max(selStart, selEnd);

        switch (keyCode) {
            case 259: // backspace
                if (hadSelection) {
                    text = removeSelection(text, normSelStart, normSelEnd);
                    cursor = normSelStart;
                } else if (cursor > 0) {
                    text = text.substring(0, cursor - 1) + text.substring(cursor);
                    cursor--;
                }
                selStart = cursor;
                selEnd = cursor;
                break;
            case 261: // delete
                if (hadSelection) {
                    text = removeSelection(text, normSelStart, normSelEnd);
                    cursor = normSelStart;
                } else if (cursor < text.length()) {
                    text = text.substring(0, cursor) + text.substring(cursor + 1);
                }
                selStart = cursor;
                selEnd = cursor;
                break;
            case 263: // left
                cursor = Math.max(0, cursor - 1);
                if (shift) {
                    if (!hadSelection) selStart = Math.min(text.length(), cursor + 1);
                    selEnd = cursor;
                } else {
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            case 262: // right
                cursor = Math.min(text.length(), cursor + 1);
                if (shift) {
                    if (!hadSelection) selStart = Math.max(0, cursor - 1);
                    selEnd = cursor;
                } else {
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            case 268: // home
                cursor = 0;
                if (shift) {
                    if (!hadSelection) selStart = text.length();
                    selEnd = cursor;
                } else {
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            case 269: // end
                cursor = text.length();
                if (shift) {
                    if (!hadSelection) selStart = 0;
                    selEnd = cursor;
                } else {
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            case 257: // enter
            case 335: // keypad enter
                if (!ioField && text.length() < 512) {
                    if (hadSelection) {
                        text = removeSelection(text, normSelStart, normSelEnd);
                        cursor = normSelStart;
                    }
                    text = text.substring(0, cursor) + "\n" + text.substring(cursor);
                    cursor++;
                    selStart = cursor;
                    selEnd = cursor;
                }
                break;
            default:
                return false;
        }

        applyFieldState(ioField, state, text, cursor, selStart, selEnd);
        return true;
    }

    private void applyFieldState(boolean ioField, WorldEditorPanelState state, String text, int cursor, int selStart, int selEnd) {
        int safeCursor = Math.max(0, Math.min(cursor, text.length()));
        int safeSelStart = Math.max(0, Math.min(selStart, text.length()));
        int safeSelEnd = Math.max(0, Math.min(selEnd, text.length()));
        if (ioField) {
            state.ioFileName = text;
            state.ioCursorPos = safeCursor;
            state.ioSelectionStart = safeSelStart;
            state.ioSelectionEnd = safeSelEnd;
        } else {
            state.aiPrompt = text;
            state.aiCursorPos = safeCursor;
            state.aiSelectionStart = safeSelStart;
            state.aiSelectionEnd = safeSelEnd;
        }
    }

    private boolean hasSelection(int start, int end) {
        return start >= 0 && end >= 0 && start != end;
    }

    private String extractSelection(String text, int start, int end) {
        if (!hasSelection(start, end)) return "";
        int s = Math.max(0, Math.min(start, end));
        int e = Math.min(text.length(), Math.max(start, end));
        if (s >= e) return "";
        return text.substring(s, e);
    }

    private String removeSelection(String text, int start, int end) {
        int s = Math.max(0, Math.min(start, end));
        int e = Math.min(text.length(), Math.max(start, end));
        if (s >= e) return text;
        return text.substring(0, s) + text.substring(e);
    }

    private int getIoInputFieldY(WorldEditorPanelState state) {
        int y0 = y - state.scrollY;
        y0 = y0 + (WorldEditorPanelRenderer.SEC_H + 2 + WorldEditorPanelRenderer.SEC_PAD) + (WorldEditorPanelRenderer.BTN_H + WorldEditorPanelRenderer.ROW_GAP) + WorldEditorPanelRenderer.SEC_PAD;
        y0 = y0 + (WorldEditorPanelRenderer.SEC_H + 2 + WorldEditorPanelRenderer.SEC_PAD);
        int listItemH = WorldEditorPanelRenderer.LABEL_H + 5;
        int listRows = Math.max(1, state.ioFileList.size());
        y0 = y0 + listRows * (listItemH + 1) + WorldEditorPanelRenderer.SEC_PAD;
        y0 = y0 + (WorldEditorPanelRenderer.SEC_H + 2 + WorldEditorPanelRenderer.SEC_PAD);
        return y0;
    }

    /**
     * 월드 에디터 패널 여부 확인
     */
    public boolean isWorldEditorPanel() {
        return switch (panelType) {
            case SHAPE, SELECTION, CLIPBOARD, HISTORY, TERRAIN, IO, AI, SETTINGS,
                 OPERATIONS, BRUSH, GENERATE, MASK, PATTERN, BIOME, REGION_INFO -> true;
            default -> false;
        };
    }

    /**
     * 월드 에디터 상태 lazy init
     */
    private WorldEditorPanelState getOrCreateWorldEditorState() {
        if (worldEditorState == null) worldEditorState = new WorldEditorPanelState();
        return worldEditorState;
    }

    /**
     * 패널 타입별 콘텐츠 높이 (스크롤 계산에 사용)
     */
    private int getWorldEditorContentHeight() {
        return switch (panelType) {
            case SHAPE     -> WorldEditorPanelRenderer.SHAPE_CONTENT_H;
            case SELECTION -> WorldEditorPanelRenderer.SELECTION_CONTENT_H;
            case CLIPBOARD -> WorldEditorPanelRenderer.CLIPBOARD_CONTENT_H;
            case HISTORY   -> WorldEditorPanelRenderer.HISTORY_CONTENT_H;
            case TERRAIN   -> WorldEditorPanelRenderer.TERRAIN_CONTENT_H;
            case IO        -> WorldEditorPanelRenderer.IO_CONTENT_H;
            case AI        -> WorldEditorPanelRenderer.AI_CONTENT_H;
            case SETTINGS  -> WorldEditorPanelRenderer.SETTINGS_CONTENT_H;
            default        -> 400;
        };
    }

    /**
     * 월드 에디터 패널 렌더링 (Scissor 는 상위에서 이미 적용됨)
     */
    private void renderWorldEditorContent(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        // ── 필수 모듈 미로드 시 대체 메시지 표시 ─────────────
        if (!ModuleAvailabilityRegistry.isPanelAvailable(panelType)) {
            renderModuleUnavailable(context, textRenderer);
            return;
        }

        // ── owo-lib가 이 콘텐츠를 이미 그리면 스킵 ─
        if (skipWorldEditorContent) {
            // owo-lib 콘텐츠가 위에서 렌더링됨 — 스크롤바만 표시
            WorldEditorPanelState state = getOrCreateWorldEditorState();
            int contentH  = getWorldEditorContentHeight();
            int viewportH = height - ViewportRenderer.SCROLLBAR_HEIGHT;
            int maxScrollY = Math.max(0, contentH - viewportH);
            ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, state.scrollY, maxScrollY);
            return;
        }

        WorldEditorPanelState state = getOrCreateWorldEditorState();
        int contentH = getWorldEditorContentHeight();
        int viewportH = height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, contentH - viewportH);

        // 스크롤 오프셋은 각 렌더러 내부에서 적용한다.
        int startY = y;

        switch (panelType) {
            case SHAPE     -> WorldEditorPanelRenderer.renderShape(context, textRenderer, x, startY, width, height, mouseX, mouseY, state);
            case SELECTION -> WorldEditorPanelRenderer.renderSelection(context, textRenderer, x, startY, width, height, mouseX, mouseY, state);
            case CLIPBOARD -> WorldEditorPanelRenderer.renderClipboard(context, textRenderer, x, startY, width, height, mouseX, mouseY, state);
            case HISTORY   -> WorldEditorPanelRenderer.renderHistory(context, textRenderer, x, startY, width, height, mouseX, mouseY, state);
            case TERRAIN   -> WorldEditorPanelRenderer.renderTerrain(context, textRenderer, x, startY, width, height, mouseX, mouseY, state);
            case IO        -> WorldEditorPanelRenderer.renderIo(context, textRenderer, x, startY, width, height, mouseX, mouseY, state);
            case AI        -> WorldEditorPanelRenderer.renderAi(context, textRenderer, x, startY, width, height, mouseX, mouseY, state);
            case SETTINGS  -> WorldEditorPanelRenderer.renderSettings(context, textRenderer, x, startY, width, height, mouseX, mouseY, state);
        }

        // 스크롤바
        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, state.scrollY, maxScrollY);
    }

    // ========== 스마트 렌더링 헬퍼 메서드 ==========

    /**
     * 뷰포트 크기에 따라 자동으로 중앙 정렬 또는 스크롤 적용
     * @param viewportY 뷰포트 시작 Y 좌표
     * @param contentHeight 컨텐츠 총 높이
     * @param scrollY 현재 스크롤 오프셋
     * @return 컨텐츠 렌더링 Y 좌표
     */
    private int getSmartContentY(int viewportY, int contentHeight, int scrollY) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT; // 타이틀바 제거

        if (contentHeight <= viewportHeight) {
            // 컨텐츠가 뷰포트보다 작거나 같으면 중앙 정렬
            int verticalPadding = (viewportHeight - contentHeight) / 2;
            return viewportY + verticalPadding;
        } else {
            // 컨텐츠가 크면 스크롤 적용
            return viewportY - scrollY;
        }
    }

    /**
     * 인벤토리 스크롤 Y 값 가져오기 (SlotPositionCalculator용)
     */
    public int getInventoryScrollY() {
        return inventoryScrollY;
    }


    /**
     * 스크롤바 클릭 처리 (드래그 시작)
     * @return 클릭이 처리되었으면 true
     */
    public boolean handleScrollbarClick(double mouseX, double mouseY) {
        if (!isMouseOver(mouseX, mouseY)) {
            return false;
        }

        // 패널별 maxScroll 계산 (타이틀바 제거)
        int maxScrollY;
        int maxScrollX;
        int currentScrollY;
        int currentScrollX;

        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT; // 타이틀바 제거

        switch (panelType) {
            case INVENTORY:
                maxScrollY = Math.max(0, INVENTORY_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, INVENTORY_CONTENT_WIDTH - viewportWidth);
                currentScrollY = inventoryScrollY;
                currentScrollX = inventoryScrollX;
                break;
            case CREATIVE:
                maxScrollY = Math.max(0, CREATIVE_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, CREATIVE_CONTENT_WIDTH - viewportWidth);
                currentScrollY = creativeScrollY;
                currentScrollX = creativeScrollX;
                break;
            case NBT_EDITOR:
                maxScrollY = Math.max(0, NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, NBT_EDITOR_CONTENT_WIDTH - viewportWidth);
                currentScrollY = nbtEditorScrollY;
                currentScrollX = nbtEditorScrollX;
                break;
            case RECIPE_VIEWER:
                maxScrollY = Math.max(0, RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);
                currentScrollY = recipeViewerScrollY;
                currentScrollX = recipeViewerScrollX;
                break;
            case ENTITY_MANAGER:
                maxScrollY = Math.max(0, ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);
                currentScrollY = entityManagerScrollY;
                currentScrollX = entityManagerScrollX;
                break;
            case MONITORING:
                maxScrollY = Math.max(0, MONITORING_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, MONITORING_CONTENT_WIDTH - viewportWidth);
                currentScrollY = monitoringScrollY;
                currentScrollX = monitoringScrollX;
                break;
            default:
                return false;
        }

        // 세로 스크롤바 클릭 체크
        int newScrollY = ViewportRenderer.handleVerticalScrollbarClick(
            mouseX, mouseY, x, y, width, height, currentScrollY, maxScrollY);

        if (newScrollY >= 0) {
            isDraggingScrollbar = true;
            isDraggingVertical = true;
            dragStartX = (int)mouseX;
            dragStartY = (int)mouseY;
            dragStartScrollY = newScrollY;
            applyScrollOffset(newScrollY, currentScrollX);
            return true;
        }

        // 가로 스크롤바 클릭 체크
        int newScrollX = ViewportRenderer.handleHorizontalScrollbarClick(
            mouseX, mouseY, x, y, width, height, currentScrollX, maxScrollX);

        if (newScrollX >= 0) {
            isDraggingScrollbar = true;
            isDraggingVertical = false;
            dragStartX = (int)mouseX;
            dragStartY = (int)mouseY;
            dragStartScrollX = newScrollX;
            applyScrollOffset(currentScrollY, newScrollX);
            return true;
        }

        return false;
    }

    /**
     * 스크롤바 드래그 처리
     */
    public void handleScrollbarDrag(double mouseX, double mouseY) {
        if (!isDraggingScrollbar) {
            return;
        }

        // 패널별 maxScroll 계산 (타이틀바 제거)
        int maxScrollY;
        int maxScrollX;
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT; // 타이틀바 제거

        switch (panelType) {
            case INVENTORY:
                maxScrollY = Math.max(0, INVENTORY_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, INVENTORY_CONTENT_WIDTH - viewportWidth);
                break;
            case CREATIVE:
                maxScrollY = Math.max(0, CREATIVE_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, CREATIVE_CONTENT_WIDTH - viewportWidth);
                break;
            case NBT_EDITOR:
                maxScrollY = Math.max(0, NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, NBT_EDITOR_CONTENT_WIDTH - viewportWidth);
                break;
            case RECIPE_VIEWER:
                maxScrollY = Math.max(0, RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);
                break;
            case ENTITY_MANAGER:
                maxScrollY = Math.max(0, ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);
                break;
            case MONITORING:
                maxScrollY = Math.max(0, MONITORING_CONTENT_HEIGHT - viewportHeight);
                maxScrollX = Math.max(0, MONITORING_CONTENT_WIDTH - viewportWidth);
                break;
            default:
                return;
        }

        if (isDraggingVertical) {
            int newScrollY = ViewportRenderer.handleVerticalScrollbarDrag(
                mouseY, y, height, maxScrollY, dragStartY, dragStartScrollY);
            applyScrollOffset(newScrollY, getCurrentScrollX());
        } else {
            int newScrollX = ViewportRenderer.handleHorizontalScrollbarDrag(
                mouseX, width, maxScrollX, dragStartX, dragStartScrollX);
            applyScrollOffset(getCurrentScrollY(), newScrollX);
        }
    }

    /**
     * 스크롤바 드래그 종료
     */
    public void handleScrollbarRelease() {
        isDraggingScrollbar = false;
    }

    /**
     * 현재 패널의 세로 스크롤 오프셋 가져오기
     */
    private int getCurrentScrollY() {
        switch (panelType) {
            case INVENTORY: return inventoryScrollY;
            case CREATIVE: return creativeScrollY;
            case NBT_EDITOR: return nbtEditorScrollY;
            case RECIPE_VIEWER: return recipeViewerScrollY;
            case ENTITY_MANAGER: return entityManagerScrollY;
            case MONITORING: return monitoringScrollY;
            default: return 0;
        }
    }

    /**
     * 현재 패널의 가로 스크롤 오프셋 가져오기
     */
    private int getCurrentScrollX() {
        switch (panelType) {
            case INVENTORY: return inventoryScrollX;
            case CREATIVE: return creativeScrollX;
            case NBT_EDITOR: return nbtEditorScrollX;
            case RECIPE_VIEWER: return recipeViewerScrollX;
            case ENTITY_MANAGER: return entityManagerScrollX;
            case MONITORING: return monitoringScrollX;
            default: return 0;
        }
    }

    /**
     * 스크롤 오프셋 적용
     */
    private void applyScrollOffset(int scrollY, int scrollX) {
        switch (panelType) {
            case INVENTORY:
                inventoryScrollY = scrollY;
                inventoryScrollX = scrollX;
                break;
            case CREATIVE:
                creativeScrollY = scrollY;
                creativeScrollX = scrollX;
                break;
            case NBT_EDITOR:
                nbtEditorScrollY = scrollY;
                nbtEditorScrollX = scrollX;
                break;
            case RECIPE_VIEWER:
                recipeViewerScrollY = scrollY;
                recipeViewerScrollX = scrollX;
                break;
            case ENTITY_MANAGER:
                entityManagerScrollY = scrollY;
                entityManagerScrollX = scrollX;
                break;
            case MONITORING:
                monitoringScrollY = scrollY;
                monitoringScrollX = scrollX;
                break;
        }
    }

    /**
     * 클릭된 인벤토리 슬롯 인덱스 반환
     * @return 슬롯 인덱스 (클릭되지 않았으면 -1)
     */
    public int getClickedSlot(double mouseX, double mouseY) {
        // 인벤토리와 크리에이티브 패널만 슬롯 클릭 처리
        if (panelType != PanelType.INVENTORY && panelType != PanelType.CREATIVE) {
            return -1;
        }

        // 패널 영역 확인
        if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height) {
            return -1;
        }

        // 중앙 정렬 오프셋 계산 (렌더링과 동일, 타이틀바 제거)
        int viewportY = y; // 패널 상단부터 시작
        int contentY = getSmartContentY(viewportY, INVENTORY_CONTENT_HEIGHT, inventoryScrollY);

        // 클릭 위치 조정 (중앙 정렬 오프셋 적용)
        int verticalOffset = contentY - viewportY; // 중앙 정렬로 인한 오프셋

        int contentStartY = y + 5 + verticalOffset; // 타이틀바 제거
        int contentX = x + 10 + 15; // Viewport contentX + 15

        int adjustedStartY = contentStartY + 98;

        // 핫바 (0-8)
        int hotbarY = adjustedStartY + 12;
        for (int i = 0; i < 9; i++) {
            int slotX = contentX + (i * (SLOT_SIZE + 2));
            // 테두리 포함 클릭 범위 (-1 ~ SLOT_SIZE+1)
            if (mouseX >= slotX - 1 && mouseX < slotX + SLOT_SIZE + 1 &&
                mouseY >= hotbarY - 1 && mouseY < hotbarY + SLOT_SIZE + 1) {
                return i;
            }
        }

        // 인벤토리 (9-35)
        int invY = hotbarY + SLOT_SIZE + 9;
        int invContentY = invY + 12; // 렌더링과 클릭 위치 동일

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = 9 + row * 9 + col;
                int slotX = contentX + (col * (SLOT_SIZE + 2));
                int slotY = invContentY + (row * (SLOT_SIZE + 2));
                // 테두리 포함 클릭 범위 (-1 ~ SLOT_SIZE+1)
                if (mouseX >= slotX - 1 && mouseX < slotX + SLOT_SIZE + 1 &&
                    mouseY >= slotY - 1 && mouseY < slotY + SLOT_SIZE + 1) {
                    return slotIndex;
                }
            }
        }

        // 마네킹 근처 슬롯 (방어구, 왼손, 삭제칸)
        return getMannequinSlotClicked(mouseX, mouseY);
    }

    private int getMannequinSlotClicked(double mouseX, double mouseY) {
        // 중앙 정렬 오프셋 계산 (렌더링과 동일, 타이틀바 제거)
        int viewportY = y;
        int contentY = getSmartContentY(viewportY, INVENTORY_CONTENT_HEIGHT, inventoryScrollY);

        // 클릭 위치 조정 (중앙 정렬 오프셋 적용)
        int verticalOffset = contentY - viewportY;

        int contentStartY = y + 5 + verticalOffset; // 타이틀바 제거
        int contentX = x + 10 + 15; // Viewport contentX + 15

        // 렌더링과 동일한 위치 계산
        int inventoryStartX = contentX;
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + 2)) + SLOT_SIZE / 2;
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = contentStartY + 70;

        // 오른쪽 방어구 4개
        int rightArmorX = mannequinX + 45;
        int armorStartY = mannequinY - 55;
        for (int i = 0; i < 4; i++) {
            int slotIndex = 39 - i;
            int slotY = armorStartY + (i * (SLOT_SIZE + 3));
            // 테두리 포함 클릭 범위
            if (mouseX >= rightArmorX - 1 && mouseX < rightArmorX + SLOT_SIZE + 1 &&
                mouseY >= slotY - 1 && mouseY < slotY + SLOT_SIZE + 1) {
                return slotIndex;
            }
        }

        // 왼손칸
        int leftOffhandX = mannequinX - 63;
        int offhandY = mannequinY - 25;
        // 테두리 포함 클릭 범위
        if (mouseX >= leftOffhandX - 1 && mouseX < leftOffhandX + SLOT_SIZE + 1 &&
            mouseY >= offhandY - 1 && mouseY < offhandY + SLOT_SIZE + 1) {
            return 40;
        }

        // 삭제칸
        int deleteX = mannequinX - (SLOT_SIZE / 2);
        int deleteY = mannequinY + 15;
        // 테두리 포함 클릭 범위
        if (mouseX >= deleteX - 1 && mouseX < deleteX + SLOT_SIZE + 1 &&
            mouseY >= deleteY - 1 && mouseY < deleteY + SLOT_SIZE + 1) {
            return 41;
        }

        return -1;
    }


    // ========== 브라우저 탭 구조: 각 패널 컨텐츠 렌더링 메서드 ==========
    // 주의: Scissor는 상위 render()에서 이미 적용됨 - 여기서는 적용/해제하지 말 것!

    private void renderInventoryContent(DrawContext context, TextRenderer textRenderer) {
        // Viewport 좌표 계산 (타이틀바 제거)
        int viewportY = y; // 패널 상단부터 시작
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        // 스마트 Y 좌표 계산 (중앙 정렬 또는 스크롤)
        int contentY = getSmartContentY(viewportY, INVENTORY_CONTENT_HEIGHT, inventoryScrollY);
        int contentX = x - inventoryScrollX;

        // 컨텐츠 렌더링
        PanelContentRenderer.renderInventoryContent(context, contentX + 15, contentY + 5, textRenderer);

        // 손바꾸기 버튼
        int inventoryStartX = contentX + 25;
        int hotbarCenterX = inventoryStartX + (4 * 20) + 9;
        int mannequinX = hotbarCenterX - 5;
        int offhandSlotX = mannequinX - 63;
        int offhandSlotY = contentY + 55;
        PanelContentRenderer.renderHandSwapButton(context, offhandSlotX, offhandSlotY);

        // 스크롤바는 항상 렌더링 (웹 브라우저 스타일)
        int maxScrollY = Math.max(0, INVENTORY_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, INVENTORY_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, inventoryScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, inventoryScrollX, maxScrollX);
    }

    private void renderCreativeContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = y;
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        // 스마트 Y 좌표 계산
        int contentY = getSmartContentY(viewportY, CREATIVE_CONTENT_HEIGHT, creativeScrollY);
        int contentX = x - creativeScrollX;

        PanelContentRenderer.renderCreativeInventory(context, contentX + 5, contentY + 5,
                                                    viewportWidth - 10, textRenderer);

        // 스크롤바는 항상 렌더링 (웹 브라우저 스타일)
        int maxScrollY = Math.max(0, CREATIVE_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, CREATIVE_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, creativeScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, creativeScrollX, maxScrollX);
    }

    private void renderNBTEditorContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = y;
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = getSmartContentY(viewportY, NBT_EDITOR_CONTENT_HEIGHT, nbtEditorScrollY);
        int contentX = x - nbtEditorScrollX;

        renderNBTEditorPanel(context, contentX + 5, contentY + 5, textRenderer);

        // 스크롤바는 항상 렌더링
        int maxScrollY = Math.max(0, NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, NBT_EDITOR_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, nbtEditorScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, nbtEditorScrollX, maxScrollX);
    }

    private void renderRecipeViewerContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = y;
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = getSmartContentY(viewportY, RECIPE_VIEWER_CONTENT_HEIGHT, recipeViewerScrollY);
        int contentX = x - recipeViewerScrollX;

        renderRecipeViewerPanel(context, contentX + 5, contentY + 5, textRenderer);

        // 스크롤바는 항상 렌더링
        int maxScrollY = Math.max(0, RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, recipeViewerScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, recipeViewerScrollX, maxScrollX);
    }

    private void renderEntityManagerContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = y;
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = getSmartContentY(viewportY, ENTITY_MANAGER_CONTENT_HEIGHT, entityManagerScrollY);
        int contentX = x - entityManagerScrollX;

        renderEntityManagerPanel(context, contentX + 5, contentY + 5, textRenderer);

        // 스크롤바는 항상 렌더링
        int maxScrollY = Math.max(0, ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, entityManagerScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, entityManagerScrollX, maxScrollX);
    }

    private void renderMonitoringContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = y;
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = getSmartContentY(viewportY, MONITORING_CONTENT_HEIGHT, monitoringScrollY);
        int contentX = x - monitoringScrollX;

        renderMonitoringPanel(context, contentX + 5, contentY + 5, textRenderer);

        // 스크롤바는 항상 렌더링
        int maxScrollY = Math.max(0, MONITORING_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, MONITORING_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, monitoringScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, monitoringScrollX, maxScrollX);
    }

    /**
     * 크리에이티브 도구 패널 렌더링 (8가지 기능 도구)
     * 각 PanelType에 맞는 데이터를 EnhancedCreativeTabManager에서 가져와 표시
     */
    private void renderCreativeToolContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = y;
        int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = getSmartContentY(viewportY, CREATIVE_TOOL_CONTENT_HEIGHT, creativeToolScrollY);
        int contentX = x - creativeToolScrollX + 8;

        int textColor = UIThemeManager.getColor("text_primary");
        int accentColor = UIThemeManager.getColor("primary");
        int mutedColor = UIThemeManager.getColor("text_secondary");
        int lineH = 13;
        int cy = contentY + 6;

        // 패널 타이틀
        context.drawTextWithShadow(textRenderer, "§l" + panelType.displayName, contentX, cy, accentColor);
        cy += lineH + 4;

        try {
            EnhancedCreativeTabManager mgr = EnhancedCreativeTabManager.getInstance();

            switch (panelType) {
                case BLOCK_HISTORY: {
                    BlockHistoryManager hist = mgr.getHistoryManager();
                    java.util.List<BlockHistoryManager.HistoryEntry> entries = hist.getAllHistory();
                    context.drawTextWithShadow(textRenderer,
                        "최근 사용 블록 (" + entries.size() + "개)",
                        contentX, cy, textColor);
                    cy += lineH;
                    int shown = 0;
                    for (BlockHistoryManager.HistoryEntry e : entries) {
                        if (shown >= 15) break;
                        String blockName = Registries.BLOCK.getId(e.block).getPath();
                        String line = "§7[" + e.action + "] §f" + blockName;
                        context.drawTextWithShadow(textRenderer, line, contentX + 4, cy, textColor);
                        cy += lineH;
                        shown++;
                    }
                    if (entries.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, "§8(히스토리 없음)", contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case BLOCK_STATE_INSPECTOR: {
                    BlockStateInspector insp = mgr.getStateInspector();
                    net.minecraft.block.Block inspected = insp.getInspectedBlock();
                    if (inspected != null) {
                        String blockId = Registries.BLOCK.getId(inspected).toString();
                        context.drawTextWithShadow(textRenderer, "§6검사 대상:", contentX, cy, textColor);
                        cy += lineH;
                        context.drawTextWithShadow(textRenderer, "§f" + blockId, contentX + 4, cy, accentColor);
                        cy += lineH + 2;
                        java.util.List<BlockStateInspector.PropertyEditor> editors = insp.getPropertyEditors();
                        if (editors.isEmpty()) {
                            context.drawTextWithShadow(textRenderer, "§8(속성 없음)", contentX + 4, cy, mutedColor);
                        } else {
                            for (BlockStateInspector.PropertyEditor editor : editors) {
                                String propLine = "§e" + editor.getName() + ": §f" + editor.currentValue;
                                context.drawTextWithShadow(textRenderer, propLine, contentX + 4, cy, textColor);
                                cy += lineH;
                            }
                        }
                    } else {
                        context.drawTextWithShadow(textRenderer, "§8크리에이티브 패널에서", contentX, cy, mutedColor); cy += lineH;
                        context.drawTextWithShadow(textRenderer, "§8블록을 우클릭해 검사하세요", contentX, cy, mutedColor);
                    }
                    break;
                }
                case BLOCK_VIEWPORT_3D: {
                    context.drawTextWithShadow(textRenderer, "§7원하는 블록을 크리에이티브에서", contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§7Shift+클릭하면 여기에 표시됩니다", contentX, cy, mutedColor); cy += lineH + 6;
                    // 뷰포트를 패널 중앙에 렌더링
                    int vpSize = Math.min(width - 20, height - 60);
                    if (vpSize > 40) {
                        context.drawTextWithShadow(textRenderer, "§e3D 미리보기 영역", contentX, cy, accentColor); cy += lineH + 2;
                        context.fill(x + 8, cy, x + width - 12, cy + vpSize, 0xFF1A1A2E);
                        // 드래그 안내
                        int midX = x + width / 2 - 25;
                        int midY = cy + vpSize / 2 - 4;
                        context.drawTextWithShadow(textRenderer, "§8(드래그: 회전)", midX, midY, mutedColor);
                    }
                    break;
                }
                case GRADIENT_BUILDER: {
                    context.drawTextWithShadow(textRenderer, "§7두 가지 블록 색상을", contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§7선택해 그라디언트를 생성합니다", contentX, cy, mutedColor); cy += lineH + 4;
                    context.drawTextWithShadow(textRenderer, "§e사용법:", contentX, cy, accentColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§71. 크리에이티브에서 시작 블록 선택", contentX + 4, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§72. Shift+클릭으로 끝 블록 선택", contentX + 4, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§73. 그라디언트 단계 조절 (2~20)", contentX + 4, cy, textColor); cy += lineH;
                    break;
                }
                case PALETTE_MANAGER: {
                    java.util.Collection<PalettePresetManager.PalettePreset> presets = PalettePresetManager.getAllPresets();
                    context.drawTextWithShadow(textRenderer, "팔레트 (" + presets.size() + "개)", contentX, cy, textColor); cy += lineH + 2;
                    int shown = 0;
                    for (PalettePresetManager.PalettePreset preset : presets) {
                        if (shown >= 12) break;
                        String desc = preset.description.isEmpty() ? "" : " §8(" + preset.description + ")";
                        context.drawTextWithShadow(textRenderer,
                            "§e" + preset.name + desc + " §7[" + preset.blockIds.size() + "]",
                            contentX + 4, cy, textColor);
                        cy += lineH;
                        shown++;
                    }
                    if (presets.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, "§8(저장된 팔레트 없음)", contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case COLOR_FILTER: {
                    context.drawTextWithShadow(textRenderer, "§7색상/재질 필터", contentX, cy, mutedColor); cy += lineH + 2;
                    ColorFilterSystem.MaterialType[] materials = ColorFilterSystem.MaterialType.values();
                    context.drawTextWithShadow(textRenderer, "재질 분류:", contentX, cy, textColor); cy += lineH;
                    int col = 0;
                    for (ColorFilterSystem.MaterialType mat : materials) {
                        int tx = contentX + 4 + (col % 2) * 120;
                        int ty = cy + (col / 2) * lineH;
                        context.drawTextWithShadow(textRenderer, "§7▪ §f" + mat.name(), tx, ty, textColor);
                        col++;
                    }
                    cy += ((materials.length + 1) / 2) * lineH + 4;
                    context.drawTextWithShadow(textRenderer, "§8크리에이티브에서 색상 스포이드로", contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§8블록을 필터링하세요", contentX, cy, mutedColor);
                    break;
                }
                case CUSTOM_COLLECTION: {
                    java.util.Collection<CustomCollectionManager.BlockCollection> collections = CustomCollectionManager.getAllCollections();
                    context.drawTextWithShadow(textRenderer, "컬렉션 (" + collections.size() + "개)", contentX, cy, textColor); cy += lineH + 2;
                    int shown = 0;
                    for (CustomCollectionManager.BlockCollection col2 : collections) {
                        if (shown >= 12) break;
                        context.drawTextWithShadow(textRenderer,
                            "§e" + col2.name + " §7[" + col2.blockIds.size() + "블록]",
                            contentX + 4, cy, textColor);
                        if (!col2.description.isEmpty()) {
                            cy += lineH;
                            context.drawTextWithShadow(textRenderer, "  §8" + col2.description, contentX + 4, cy, mutedColor);
                        }
                        cy += lineH;
                        shown++;
                    }
                    if (collections.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, "§8(컬렉션 없음)", contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case PROPERTY_FILTER: {
                    BlockPropertyFilter.FilterSettings fs = mgr.getPropertyFilter().getSettings();
                    context.drawTextWithShadow(textRenderer, "§7블록 속성 필터", contentX, cy, mutedColor); cy += lineH + 2;
                    context.drawTextWithShadow(textRenderer,
                        "밝기: " + fs.minLightLevel + " ~ " + fs.maxLightLevel +
                        (fs.filterByLight ? " §a[활성]" : " §8[비활성]"),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        "경도: " + String.format("%.1f", fs.minHardness) + " ~ " + String.format("%.1f", fs.maxHardness) +
                        (fs.filterByHardness ? " §a[활성]" : " §8[비활성]"),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        "폭발 저항: " + String.format("%.0f", fs.minBlastResistance) + " ~ " +
                        String.format("%.0f", fs.maxBlastResistance) +
                        (fs.filterByBlastResistance ? " §a[활성]" : " §8[비활성]"),
                        contentX, cy, textColor); cy += lineH + 2;
                    context.drawTextWithShadow(textRenderer,
                        "투명: " + boolStr(fs.requiresTransparent) +
                        "  불투명: " + boolStr(fs.requiresOpaque),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        "고체: " + boolStr(fs.requiresSolid) +
                        "  가연성: " + boolStr(fs.requiresFlammable),
                        contentX, cy, textColor); cy += lineH;
                    if (!fs.searchText.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, "검색: §e" + fs.searchText, contentX, cy, textColor);
                    }
                    break;
                }
                default:
                    break;
            }
        } catch (Exception e) {
            context.drawTextWithShadow(textRenderer, "§c오류: " + e.getMessage(), contentX, cy, 0xFFFF4444);
        }

        // 스크롤바 렌더링
        int maxScrollY = Math.max(0, CREATIVE_TOOL_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, CREATIVE_TOOL_CONTENT_WIDTH - viewportWidth);
        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, creativeToolScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, creativeToolScrollX, maxScrollX);
    }

    private String boolStr(boolean val) {
        return val ? "§a켜짐" : "§8꺼짐";
    }

    /**
     * 필수 모듈이 로드되지 않았을 때 표시하는 대체 화면.
     * 패널 중앙에 잠금 아이콘 + 모듈 이름 + 설치 안내를 렌더링한다.
     */
    private void renderModuleUnavailable(DrawContext context, TextRenderer textRenderer) {
        String requiredMod = ModuleAvailabilityRegistry.getRequiredModuleName(panelType);
        int cx = x + width / 2;
        int cy = y + height / 2;

        // 배경 오버레이 (반투명 어두운 배경)
        context.fill(x, y, x + width, y + height, 0xCC111111);

        // 잠금 아이콘 (큰 텍스트)
        String icon = "🔒";
        int iconW = textRenderer.getWidth(icon) * 2;
        context.drawTextWithShadow(textRenderer, icon,
            cx - iconW / 2, cy - 28, 0xFFAAAAAA);

        // 모듈 이름
        String modLine = requiredMod != null ? requiredMod : "알 수 없는 모듈";
        int modW = textRenderer.getWidth(modLine);
        context.drawTextWithShadow(textRenderer, "§c" + modLine,
            cx - modW / 2, cy - 6, 0xFFFFFFFF);

        // 설명
        String desc1 = "이 패널은 위 모듈이 필요합니다.";
        String desc2 = "모드 폴더에 해당 jar를 추가하세요.";
        int d1w = textRenderer.getWidth(desc1);
        int d2w = textRenderer.getWidth(desc2);
        context.drawTextWithShadow(textRenderer, "§7" + desc1, cx - d1w / 2, cy + 10, 0xFFAAAAAA);
        context.drawTextWithShadow(textRenderer, "§8" + desc2, cx - d2w / 2, cy + 22, 0xFF777777);

        // 패널 이름 (상단)
        String panelName = "§8[" + panelType.displayName + "]";
        context.drawTextWithShadow(textRenderer, panelName, x + 8, y + 8, 0xFF555555);
    }

    // ========== 리사이징 관련 메서드 ==========

    /**
     * 마우스가 리사이징 엣지 위에 있는지 확인
     * @param mouseX 마우스 X 좌표
     * @param mouseY 마우스 Y 좌표
     * @return 리사이징 엣지 타입 ("left", "right", null)
     */
    public String getResizeEdge(double mouseX, double mouseY) {
        // 우측 도킹 패널은 왼쪽 경계만 리사이징 가능
        if (dockMode == 1 || dockMode == 5 || dockMode == 6) { // RIGHT, RIGHT_TOP, RIGHT_BOTTOM
            if (mouseX >= x - RESIZE_EDGE_WIDTH && mouseX <= x + RESIZE_EDGE_WIDTH &&
                mouseY >= y && mouseY <= y + height) {
                return "left";
            }
        }

        // 좌측 도킹 패널은 오른쪽 경계만 리사이징 가능
        if (dockMode == 0 || dockMode == 3 || dockMode == 4) { // LEFT, LEFT_TOP, LEFT_BOTTOM
            if (mouseX >= x + width - RESIZE_EDGE_WIDTH && mouseX <= x + width + RESIZE_EDGE_WIDTH &&
                mouseY >= y && mouseY <= y + height) {
                return "right";
            }
        }

        return null;
    }

    /**
     * 리사이징 중인지 확인
     */
    public boolean isResizing() {
        return getResizeEdge(dragStartX, dragStartY) != null && isDraggingScrollbar;
    }

    /**
     * 사용자 설정 너비 가져오기 (설정되지 않았으면 기본값)
     */
    public int getConfiguredWidth() {
        return configuredWidth > 0 ? configuredWidth : getDefaultWidth();
    }

    /**
     * 사용자 설정 높이 가져오기 (설정되지 않았으면 기본값)
     */
    public int getConfiguredHeight() {
        return configuredHeight > 0 ? configuredHeight : getDefaultHeight();
    }

    /**
     * 너비 설정 (최소/최대 제한 적용)
     */
    public void setWidth(int newWidth) {
        this.width = Math.max(MIN_PANEL_WIDTH, Math.min(MAX_PANEL_WIDTH, newWidth));
        this.configuredWidth = this.width;
    }

    /**
     * 높이 설정 (최소/최대 제한 적용)
     */
    public void setHeight(int newHeight) {
        this.height = Math.max(MIN_PANEL_HEIGHT, Math.min(MAX_PANEL_HEIGHT, newHeight));
        this.configuredHeight = this.height;
    }

    /**
     * 패널 타입별 기본 너비
     */
    private int getDefaultWidth() {
        switch (panelType) {
            case INVENTORY: return INVENTORY_CONTENT_WIDTH;
            case CREATIVE: return CREATIVE_CONTENT_WIDTH;
            case NBT_EDITOR: return NBT_EDITOR_CONTENT_WIDTH;
            case RECIPE_VIEWER: return RECIPE_VIEWER_CONTENT_WIDTH;
            case ENTITY_MANAGER: return ENTITY_MANAGER_CONTENT_WIDTH;
            case MONITORING: return MONITORING_CONTENT_WIDTH;
            case PROPERTIES: return 280;
            // 월드 에디터 패널은 좌측 패널 너비와 같게
            case SHAPE: case SELECTION: case CLIPBOARD: case HISTORY:
            case TERRAIN: case IO: case AI: case SETTINGS:
                return 220;
            default: return 250;
        }
    }

    private int getDefaultHeight() {
        switch (panelType) {
            case INVENTORY: return INVENTORY_CONTENT_HEIGHT;
            case CREATIVE: return CREATIVE_CONTENT_HEIGHT;
            case NBT_EDITOR: return NBT_EDITOR_CONTENT_HEIGHT;
            case RECIPE_VIEWER: return RECIPE_VIEWER_CONTENT_HEIGHT;
            case ENTITY_MANAGER: return ENTITY_MANAGER_CONTENT_HEIGHT;
            case MONITORING: return MONITORING_CONTENT_HEIGHT;
            case PROPERTIES: return 500;
            case SHAPE:     return WorldEditorPanelRenderer.SHAPE_CONTENT_H;
            case SELECTION: return WorldEditorPanelRenderer.SELECTION_CONTENT_H;
            case CLIPBOARD: return WorldEditorPanelRenderer.CLIPBOARD_CONTENT_H;
            case HISTORY:   return WorldEditorPanelRenderer.HISTORY_CONTENT_H;
            case TERRAIN:   return WorldEditorPanelRenderer.TERRAIN_CONTENT_H;
            case IO:        return WorldEditorPanelRenderer.IO_CONTENT_H;
            case AI:        return WorldEditorPanelRenderer.AI_CONTENT_H;
            case SETTINGS:  return WorldEditorPanelRenderer.SETTINGS_CONTENT_H;
            default: return 400;
        }
    }
}


