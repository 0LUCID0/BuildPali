package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.InventoryClickHandler;
import net.minecraft.text.Text;

/**
 * 도킹 가능한 패널 - 탭에 부착되는 콘텐츠 컨테이너
 *
 * 퍼사드 패턴 및 SRP 준수를 위한 리팩토링 완료:
 * - 패널의 위치, 크기, 도킹 상태 관리 및 레이아웃 배치 로직 담당
 * - 실제 콘텐츠 렌더링은 DockablePanelContentRenderer 로 위임
 * - 스크롤 오프셋 및 스크롤바 조작은 PanelScrollManager 로 위임
 * - 클릭/키보드 등 사용자 입력 처리는 PanelInputHandler 로 위임
 */
@Environment(EnvType.CLIENT)
public class DockablePanel {
    private static final int SLOT_SIZE = 18;

    // 패널 콘텐츠 고정 크기 상수 (패키지 외부 접근 불가, 위임 객체들 공유를 위해 package-private)
    static final int INVENTORY_CONTENT_HEIGHT = 220;
    static final int INVENTORY_CONTENT_WIDTH = 200;
    static final int CREATIVE_CONTENT_HEIGHT = 555;
    static final int CREATIVE_CONTENT_WIDTH = 360;
    static final int NBT_EDITOR_CONTENT_HEIGHT = 450;
    static final int NBT_EDITOR_CONTENT_WIDTH = 280;
    static final int RECIPE_VIEWER_CONTENT_HEIGHT = 550;
    static final int RECIPE_VIEWER_CONTENT_WIDTH = 330;
    static final int ENTITY_MANAGER_CONTENT_HEIGHT = 650;
    static final int ENTITY_MANAGER_CONTENT_WIDTH = 280;
    static final int MONITORING_CONTENT_HEIGHT = 350;
    static final int MONITORING_CONTENT_WIDTH = 260;
    static final int CREATIVE_TOOL_CONTENT_HEIGHT = 400;
    static final int CREATIVE_TOOL_CONTENT_WIDTH = 280;

    public enum PanelType {
        INVENTORY("gui.panel.type.inventory"),
        CREATIVE("gui.panel.type.creative"),
        PROPERTIES("gui.panel.type.properties"),
        NBT_EDITOR("gui.panel.type.nbt_editor"),
        RECIPE_VIEWER("gui.panel.type.recipe_viewer"),
        ENTITY_MANAGER("gui.panel.type.entity_manager"),
        MONITORING("gui.panel.type.monitoring"),
        BLOCK_HISTORY("gui.panel.type.block_history"),
        BLOCK_STATE_INSPECTOR("gui.panel.type.block_state_inspector"),
        BLOCK_VIEWPORT_3D("gui.panel.type.block_viewport_3d"),
        GRADIENT_BUILDER("gui.panel.type.gradient_builder"),
        PALETTE_MANAGER("gui.panel.type.palette_manager"),
        COLOR_FILTER("gui.panel.type.color_filter"),
        CUSTOM_COLLECTION("gui.panel.type.custom_collection"),
        PROPERTY_FILTER("gui.panel.type.property_filter"),
        SHAPE("gui.panel.type.shape"),
        SELECTION("gui.panel.type.selection"),
        CLIPBOARD("gui.panel.type.clipboard"),
        HISTORY("gui.panel.type.history"),
        TERRAIN("gui.panel.type.terrain"),
        IO("gui.panel.type.io"),
        AI("gui.panel.type.ai"),
        SETTINGS("gui.panel.type.settings"),
        OPERATIONS("gui.panel.type.operations"),
        BRUSH("gui.panel.type.brush"),
        GENERATE("gui.panel.type.generate"),
        MASK("gui.panel.type.mask"),
        PATTERN("gui.panel.type.pattern"),
        BIOME("gui.panel.type.biome"),
        REGION_INFO("gui.panel.type.region_info"),
        OBJECT("gui.panel.type.object"),
        WORLD("gui.panel.type.world");

        public final String translationKey;

        PanelType(String translationKey) {
            this.translationKey = translationKey;
        }

        public String getDisplayName() {
            return Text.translatable(translationKey).getString();
        }

        public Text getDisplayNameText() {
            return Text.translatable(translationKey);
        }
    }

    public final PanelType panelType;

    public int width;
    public int height;
    public int x;
    public int y;
    public int dockMode; // 0=left, 1=right, 2=floating
    public float splitRatio = 0.5f;

    // 리사이징 관련 변수
    public static final int MIN_PANEL_WIDTH = 200;
    public static final int MAX_PANEL_WIDTH = 600;
    public static final int MIN_PANEL_HEIGHT = 150;
    public static final int MAX_PANEL_HEIGHT = 800;
    private static final int RESIZE_EDGE_WIDTH = 5;

    private int configuredWidth = -1;
    private int configuredHeight = -1;

    public boolean skipWorldEditorContent = false;

    // 속성 편집기용 상태
    private ItemStack propertiesItemStack = ItemStack.EMPTY;
    private int propertiesSlotIndex = -1;
    private final ComponentEditor componentEditor = new ComponentEditor();

    // 월드 에디터 패널 상태
    private WorldEditorPanelState worldEditorState;

    // 책임 위임용 서브 컴포넌트 객체들
    private final PanelScrollManager scrollManager;
    private final DockablePanelContentRenderer contentRenderer;
    private final PanelInputHandler inputHandler;

    @SuppressWarnings("this-escape")
    public DockablePanel(int width, int height, int startX, int startY, int dockMode, PanelType panelType) {
        this.width = width;
        this.height = height;
        this.x = startX;
        this.y = startY;
        this.dockMode = dockMode;
        this.panelType = panelType;

        this.scrollManager = new PanelScrollManager(this);
        this.contentRenderer = new DockablePanelContentRenderer(this, this.scrollManager);
        this.inputHandler = new PanelInputHandler(this, this.scrollManager);
    }

    public DockablePanel(PanelType panelType, int width, int height) {
        this(width, height, 0, 0, 1, panelType);
    }

    // 기존 호환성을 위한 생성자
    public DockablePanel(int width, int height, int startX, int startY, int dockMode, boolean isCreative) {
        this(width, height, startX, startY, dockMode,
            isCreative ? PanelType.CREATIVE : PanelType.INVENTORY);
    }

    public PanelScrollManager getScrollManager() {
        return scrollManager;
    }

    public DockablePanelContentRenderer getContentRenderer() {
        return contentRenderer;
    }

    public PanelInputHandler getInputHandler() {
        return inputHandler;
    }

    public ItemStack getPropertiesItemStack() {
        return propertiesItemStack;
    }

    public int getPropertiesSlotIndex() {
        return propertiesSlotIndex;
    }

    public ComponentEditor getComponentEditor() {
        return componentEditor;
    }

    public boolean isCreativeBehavior() {
        return this.panelType == PanelType.CREATIVE ||
               (this.panelType == PanelType.INVENTORY &&
                MinecraftClient.getInstance().player != null &&
                MinecraftClient.getInstance().player.isCreative());
    }

    /**
     * 속성 패널에 표시할 아이템 설정
     */
    public void setPropertiesItem(ItemStack itemStack, int slotIndex) {
        this.propertiesItemStack = itemStack.copy();
        this.propertiesSlotIndex = slotIndex;
        componentEditor.loadFromItem(this.propertiesItemStack);
    }

    /**
     * 포커싱된 슬롯에서 자동으로 아이템 속성 업데이트
     */
    public void updatePropertiesFromFocus() {
        if (panelType != PanelType.PROPERTIES) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }

        int focusedSlot = InventoryClickHandler.getFocusedSlot();

        if (focusedSlot >= 0 && focusedSlot < 41) {
            ItemStack focusedItem = client.player.getInventory().getStack(focusedSlot);

            if (ItemPropertiesPanel.isVisible()) {
                boolean slotChanged = (focusedSlot != propertiesSlotIndex);
                boolean itemChanged = !ItemStack.areEqual(focusedItem, propertiesItemStack);

                if (slotChanged || itemChanged) {
                    ItemPropertiesPanel.showWithSize(this.x, this.y, this.width, this.height, focusedItem, focusedSlot);
                } else {
                    ItemPropertiesPanel.updatePositionAndSize(this.x, this.y, this.width, this.height);
                }
            } else {
                ItemPropertiesPanel.showWithSize(this.x, this.y, this.width, this.height, focusedItem, focusedSlot);
            }

            propertiesItemStack = focusedItem.copy();
            propertiesSlotIndex = focusedSlot;
        }
    }

    /**
     * 월드 에디터 상태 lazy init
     */
    public WorldEditorPanelState getOrCreateWorldEditorState() {
        if (worldEditorState == null) {
            worldEditorState = new WorldEditorPanelState();
        }
        return worldEditorState;
    }

    /**
     * 월드 에디터 패널 여부 확인
     */
    public boolean isWorldEditorPanel() {
        return switch (panelType) {
            case SHAPE, SELECTION, CLIPBOARD, HISTORY, TERRAIN, IO, AI, SETTINGS,
                 OPERATIONS, BRUSH, GENERATE, MASK, PATTERN, BIOME, REGION_INFO, OBJECT -> true;
            default -> false;
        };
    }

    /**
     * 패널 타입별 콘텐츠 높이 (스크롤 계산용)
     */
    public int getWorldEditorContentHeight() {
        return switch (panelType) {
            case SHAPE     -> WorldEditorPanelRenderer.SHAPE_CONTENT_H;
            case SELECTION -> WorldEditorPanelRenderer.SELECTION_CONTENT_H;
            case CLIPBOARD -> WorldEditorPanelRenderer.CLIPBOARD_CONTENT_H;
            case HISTORY   -> WorldEditorPanelRenderer.HISTORY_CONTENT_H;
            case TERRAIN   -> WorldEditorPanelRenderer.TERRAIN_CONTENT_H;
            case IO        -> WorldEditorPanelRenderer.IO_CONTENT_H;
            case AI        -> WorldEditorPanelRenderer.AI_CONTENT_H;
            case SETTINGS  -> WorldEditorPanelRenderer.SETTINGS_CONTENT_H;
            case OBJECT    -> WorldEditorPanelRenderer.OBJECT_CONTENT_H;
            default        -> 400;
        };
    }

    /**
     * 패널 레이아웃 좌표 계산 및 렌더링 위임
     */
    public void render(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer,
                      int screenWidth, int screenHeight, int leftPanelW, int rightPanelW, int toolbarH) {
        // 탭 바 높이 (26px)
        int panelStartY = toolbarH + GuiLayoutConstants.TAB_BAR_HEIGHT;
        int availableHeight = screenHeight - panelStartY - 1;

        splitRatio = Math.max(0.2f, Math.min(0.8f, splitRatio));
        int topHeight = (int)(availableHeight * splitRatio);
        int bottomHeight = availableHeight - topHeight;

        boolean externallyLaidOut = (dockMode != 2) && (y >= panelStartY + GuiLayoutConstants.TAB_BAR_HEIGHT);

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
            y = Math.max(y, panelStartY);
        } else if (dockMode == 3) {
            if (!externallyLaidOut) {
                x = 0;
                y = panelStartY;
                width = leftPanelW;
                height = topHeight;
            }
        } else if (dockMode == 4) {
            if (!externallyLaidOut) {
                x = 0;
                y = panelStartY + topHeight + GuiLayoutConstants.TAB_BAR_HEIGHT;
                width = leftPanelW;
                height = bottomHeight - GuiLayoutConstants.TAB_BAR_HEIGHT;
            }
        } else if (dockMode == 5) {
            if (!externallyLaidOut) {
                x = screenWidth - rightPanelW;
                y = panelStartY;
                width = rightPanelW;
                height = topHeight;
            }
        } else if (dockMode == 6) {
            if (!externallyLaidOut) {
                x = screenWidth - rightPanelW;
                y = panelStartY + topHeight + GuiLayoutConstants.TAB_BAR_HEIGHT;
                width = rightPanelW;
                height = bottomHeight - GuiLayoutConstants.TAB_BAR_HEIGHT;
            }
        }

        // 테두리 및 배경 그리기
        int panelBg = UIThemeManager.getColor("surface");
        int panelBorder = UIThemeManager.getColor("border");

        context.fill(x, y, x + width, y + height, panelBg);
        context.fill(x - 1, y, x, y + height, panelBorder);
        context.fill(x + width, y, x + width + 1, y + height, panelBorder);
        context.fill(x, y - 1, x + width, y, panelBorder);
        context.fill(x, y + height, x + width, y + height + 1, panelBorder);

        if (panelType == PanelType.PROPERTIES) {
            updatePropertiesFromFocus();
        }

        // 실제 내부 콘텐츠는 렌더러로 전면 위임
        contentRenderer.render(context, mouseX, mouseY, textRenderer);
    }

    // ========== 스크롤 처리 위임 ==========

    public boolean handleScroll(double mouseX, double mouseY, double scrollDelta) {
        return scrollManager.handleScroll(mouseX, mouseY, scrollDelta, false);
    }

    public boolean handleScroll(double mouseX, double mouseY, double scrollDelta, boolean isShiftPressed) {
        return scrollManager.handleScroll(mouseX, mouseY, scrollDelta, isShiftPressed);
    }

    public boolean handleScrollbarClick(double mouseX, double mouseY) {
        return scrollManager.handleScrollbarClick(mouseX, mouseY);
    }

    public void handleScrollbarDrag(double mouseX, double mouseY) {
        scrollManager.handleScrollbarDrag(mouseX, mouseY);
    }

    public void handleScrollbarRelease() {
        scrollManager.handleScrollbarRelease();
    }

    public int getInventoryScrollY() {
        return scrollManager.inventoryScrollY;
    }

    // ========== 입력 핸들러 위임 ==========

    public boolean handlePropertiesClick(double mouseX, double mouseY) {
        return inputHandler.handlePropertiesClick(mouseX, mouseY);
    }

    public boolean handleWorldEditorClick(double mouseX, double mouseY) {
        return inputHandler.handleWorldEditorClick(mouseX, mouseY);
    }

    public boolean handleWorldEditorKeyPress(int keyCode, int scanCode, int modifiers) {
        return inputHandler.handleWorldEditorKeyPress(keyCode, scanCode, modifiers);
    }

    public boolean handleWorldEditorCharTyped(char chr) {
        return inputHandler.handleWorldEditorCharTyped(chr);
    }

    public boolean handleWorldEditorMouseDrag(double mouseX, double mouseY, int button) {
        return inputHandler.handleWorldEditorMouseDrag(mouseX, mouseY, button);
    }

    public int getClickedSlot(double mouseX, double mouseY) {
        return inputHandler.getClickedSlot(mouseX, mouseY);
    }

    // ========== 유틸리티 헬퍼 및 리사이징 관련 메서드 ==========

    public int getSmartContentY(int viewportY, int contentHeight, int scrollY) {
        int viewportHeight = height - ViewportRenderer.SCROLLBAR_HEIGHT;
        if (contentHeight <= viewportHeight) {
            int verticalPadding = (viewportHeight - contentHeight) / 2;
            return viewportY + verticalPadding;
        } else {
            return viewportY - scrollY;
        }
    }

    public boolean isMouseOver(double mouseX, double mouseY) {
        // A panel the owo dock hosts is drawn by its owo view, never by this class, so its
        // x/y/size are never laid out (they keep the constructor's 0,0 300x400). Hit-testing
        // it made an invisible panel over the viewport that took clicks, scrolls and focus.
        if (skipWorldEditorContent) return false;
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public String getResizeEdge(double mouseX, double mouseY) {
        if (dockMode == 1 || dockMode == 5 || dockMode == 6) {
            if (mouseX >= x - RESIZE_EDGE_WIDTH && mouseX <= x + RESIZE_EDGE_WIDTH &&
                mouseY >= y && mouseY <= y + height) {
                return "left";
            }
        }
        if (dockMode == 0 || dockMode == 3 || dockMode == 4) {
            if (mouseX >= x + width - RESIZE_EDGE_WIDTH && mouseX <= x + width + RESIZE_EDGE_WIDTH &&
                mouseY >= y && mouseY <= y + height) {
                return "right";
            }
        }
        return null;
    }

    public boolean isResizing() {
        return getResizeEdge(scrollManager.dragStartX, scrollManager.dragStartY) != null && scrollManager.isDraggingScrollbar;
    }

    public int getConfiguredWidth() {
        return configuredWidth > 0 ? configuredWidth : getDefaultWidth();
    }

    public int getConfiguredHeight() {
        return configuredHeight > 0 ? configuredHeight : getDefaultHeight();
    }

    public void setWidth(int newWidth) {
        this.width = Math.max(MIN_PANEL_WIDTH, Math.min(MAX_PANEL_WIDTH, newWidth));
        this.configuredWidth = this.width;
    }

    public void setHeight(int newHeight) {
        this.height = Math.max(MIN_PANEL_HEIGHT, Math.min(MAX_PANEL_HEIGHT, newHeight));
        this.configuredHeight = this.height;
    }

    private int getDefaultWidth() {
        switch (panelType) {
            case INVENTORY: return INVENTORY_CONTENT_WIDTH;
            case CREATIVE: return CREATIVE_CONTENT_WIDTH;
            case NBT_EDITOR: return NBT_EDITOR_CONTENT_WIDTH;
            case RECIPE_VIEWER: return RECIPE_VIEWER_CONTENT_WIDTH;
            case ENTITY_MANAGER: return ENTITY_MANAGER_CONTENT_WIDTH;
            case MONITORING: return MONITORING_CONTENT_WIDTH;
            case PROPERTIES: return 280;
            case SHAPE: case SELECTION: case CLIPBOARD: case HISTORY:
            case TERRAIN: case IO: case AI: case SETTINGS: case OBJECT:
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
            case OBJECT:    return WorldEditorPanelRenderer.OBJECT_CONTENT_H;
            default: return 400;
        }
    }
}
