package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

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
    private static final int TITLE_BAR_HEIGHT = 25;
    private static final int SLOT_SIZE = 18;
    private static final int RESIZE_EDGE_SIZE = 5;

    // ========== 패널 타입 정의 ==========

    public enum PanelType {
        INVENTORY("인벤토리"),
        CREATIVE("크리에이티브"),
        PROPERTIES("속성 편집기"),
        NBT_EDITOR("NBT 편집기"),
        RECIPE_VIEWER("레시피 뷰어"),
        ENTITY_MANAGER("엔티티 관리");

        public final String displayName;

        PanelType(String displayName) {
            this.displayName = displayName;
        }
    }

    // ========== 패널 상태 ==========

    private final String title;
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
    public ItemStack getPropertiesItem() {
        return propertiesItemStack;
    }

    /**
     * 속성 패널의 슬롯 인덱스 가져오기
     */
    public int getPropertiesSlotIndex() {
        return propertiesSlotIndex;
    }

    public DockablePanel(String title, int width, int height, int startX, int startY, int dockMode, PanelType panelType) {
        this.title = title;
        this.width = width;
        this.height = height;
        this.x = startX;
        this.y = startY;
        this.dockMode = dockMode;
        this.panelType = panelType;
    }

    // 기존 호환성을 위한 생성자
    public DockablePanel(String title, int width, int height, int startX, int startY, int dockMode, boolean isCreative) {
        this(title, width, height, startX, startY, dockMode,
            isCreative ? PanelType.CREATIVE : PanelType.INVENTORY);
    }

    public void render(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer,
                      int screenWidth, int screenHeight, int leftPanelW, int rightPanelW, int toolbarH) {
        // 탭 바 높이 (26px)
        int TAB_BAR_HEIGHT = 26;
        int panelStartY = toolbarH + TAB_BAR_HEIGHT;
        int availableHeight = screenHeight - panelStartY - 1;

        // splitRatio 범위 보정
        splitRatio = Math.max(0.2f, Math.min(0.8f, splitRatio));
        int topHeight = (int)(availableHeight * splitRatio);
        int bottomHeight = availableHeight - topHeight;

        // 도킹 모드에 따라 위치 조정
        if (dockMode == 0) {
            x = 1;
            y = panelStartY;
            width = leftPanelW - 2;
            height = availableHeight;
        } else if (dockMode == 1) {
            x = screenWidth - rightPanelW + 1;
            y = panelStartY;
            width = rightPanelW - 2;
            height = availableHeight;
        } else if (dockMode == 3) { // left top
            x = 1;
            y = panelStartY;
            width = leftPanelW - 2;
            height = topHeight;
        } else if (dockMode == 4) { // left bottom
            x = 1;
            y = panelStartY + topHeight + TAB_BAR_HEIGHT + 5; // 탭과 패널 사이 5픽셀 간격 추가
            width = leftPanelW - 2;
            height = bottomHeight - TAB_BAR_HEIGHT - 5; // 간격만큼 높이 조정
        } else if (dockMode == 5) { // right top
            x = screenWidth - rightPanelW + 1;
            y = panelStartY;
            width = rightPanelW - 2;
            height = topHeight;
        } else if (dockMode == 6) { // right bottom
            x = screenWidth - rightPanelW + 1;
            y = panelStartY + topHeight + TAB_BAR_HEIGHT + 5; // 탭과 패널 사이 5픽셀 간격 추가
            width = rightPanelW - 2;
            height = bottomHeight - TAB_BAR_HEIGHT - 5; // 간격만큼 높이 조정
        }

        // 캐시 키 생성
        String cacheKey = "panel_bg_" + title + "_" + x + "_" + y + "_" + width + "_" + height;

        // 캐시에서 배경 가져오기
        Object cached = RenderCacheManager.get(cacheKey);
        if (cached == null) {
            // 캐시 미스 - 배경 렌더링
            // 패널 배경
            context.fill(x, y, x + width, y + height, 0xFF1E1E1E);
            // 패널 테두리
            context.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF3E3E3E);

            // 캐시에 저장 (더미 객체)
            RenderCacheManager.put(cacheKey, Boolean.TRUE);
        } else {
            // 캐시 히트 - 배경 재렌더링
            context.fill(x, y, x + width, y + height, 0xFF1E1E1E);
            context.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF3E3E3E);
        }

        // 컨텐츠 렌더링 - 패널 타입에 따라 다르게 (타이틀바 없음)
        int contentStartY = y + 5;
        int contentX = x + 5;

        switch (panelType) {
            case INVENTORY:
                PanelContentRenderer.renderInventoryContent(context, contentX, contentStartY, textRenderer);
                break;
            case CREATIVE:
                PanelContentRenderer.renderCreativeInventory(context, contentX, contentStartY, width - 15, textRenderer);
                break;
            case PROPERTIES:
                renderPropertiesPanel(context, contentX, contentStartY, textRenderer, mouseX, mouseY);
                break;
            case NBT_EDITOR:
                renderNBTEditorPanel(context, contentX, contentStartY, textRenderer);
                break;
            case RECIPE_VIEWER:
                renderRecipeViewerPanel(context, contentX, contentStartY, textRenderer);
                break;
            case ENTITY_MANAGER:
                renderEntityManagerPanel(context, contentX, contentStartY, textRenderer);
                break;
        }
    }

    /**
     * 속성 패널 마우스 클릭 처리
     */
    public boolean handlePropertiesClick(double mouseX, double mouseY) {
        if (panelType != PanelType.PROPERTIES || propertiesItemStack.isEmpty()) {
            return false;
        }

        int contentX = x + 5;
        int contentStartY = y + 5;
        int currentY = contentStartY + 25 + 5 + 15 + 5;
        int editorHeight = height - (currentY - y) - 40;

        // 적용 버튼 클릭 확인
        int buttonWidth = 80;
        int buttonHeight = 20;
        int buttonX = contentX + (width - 15 - buttonWidth) / 2;
        int buttonY = currentY + editorHeight + 10;

        if (mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
            mouseY >= buttonY && mouseY < buttonY + buttonHeight) {
            // 적용 버튼 클릭 - 변경사항을 아이템에 적용
            componentEditor.applyToItem(propertiesItemStack);

            // 실제 인벤토리에도 적용 (플레이어 인벤토리 업데이트)
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player != null && propertiesSlotIndex >= 0 && propertiesSlotIndex < 41) {
                client.player.getInventory().setStack(propertiesSlotIndex, propertiesItemStack.copy());
            }

            return true;
        }

        // ComponentEditor 클릭 처리
        return componentEditor.handleClick(mouseX, mouseY);
    }

    /**
     * 속성 패널 키 입력 처리
     */
    public boolean handlePropertiesKeyPress(int keyCode, int scanCode, char character) {
        if (panelType != PanelType.PROPERTIES || propertiesItemStack.isEmpty()) {
            return false;
        }

        return componentEditor.handleKeyPress(keyCode, scanCode, character);
    }

    /**
     * 속성 패널 스크롤 처리
     */
    public boolean handlePropertiesScroll(double amount) {
        if (panelType != PanelType.PROPERTIES || propertiesItemStack.isEmpty()) {
            return false;
        }

        return componentEditor.handleScroll(amount);
    }

    /**
     * ComponentEditor 가져오기
     */
    public ComponentEditor getComponentEditor() {
        return componentEditor;
    }

    // NBT 편집기 패널 렌더링
    private void renderPropertiesPanel(DrawContext context, int contentX, int contentStartY,
                                      TextRenderer textRenderer, int mouseX, int mouseY) {
        if (propertiesItemStack.isEmpty()) {
            context.drawTextWithShadow(textRenderer, "아이템 속성", contentX, contentStartY, 0xFFFFFF);
            context.drawTextWithShadow(textRenderer, "아이템을 선택하세요", contentX, contentStartY + 20, 0xFF888888);
            context.drawTextWithShadow(textRenderer, "(Ctrl+우클릭)", contentX, contentStartY + 35, 0xFF666666);
            return;
        }

        int currentY = contentStartY;

        // 아이템 아이콘 렌더링
        context.drawItem(propertiesItemStack, contentX, currentY);

        // 아이템 이름
        String itemName = propertiesItemStack.getName().getString();
        context.drawTextWithShadow(textRenderer, itemName, contentX + 20, currentY + 5, 0xFFFFFFFF);
        currentY += 25;

        // 구분선
        context.fill(contentX, currentY, contentX + width - 15, currentY + 1, 0xFF3E3E3E);
        currentY += 5;

        // 슬롯 정보
        context.drawTextWithShadow(textRenderer, "슬롯: " + propertiesSlotIndex, contentX, currentY, 0xFFAAAAAA);
        currentY += 15;

        // 구분선
        context.fill(contentX, currentY, contentX + width - 15, currentY + 1, 0xFF3E3E3E);
        currentY += 5;

        // 컴포넌트 편집기 렌더링
        int editorHeight = height - (currentY - y) - 40;
        componentEditor.render(context, contentX, currentY, width - 15, editorHeight,
            textRenderer, mouseX, mouseY);

        currentY += editorHeight + 10;

        // 적용 버튼
        int buttonWidth = 80;
        int buttonHeight = 20;
        int buttonX = contentX + (width - 15 - buttonWidth) / 2;
        int buttonY = currentY;

        boolean isButtonHovered = mouseX >= buttonX && mouseX < buttonX + buttonWidth &&
                                 mouseY >= buttonY && mouseY < buttonY + buttonHeight;

        int buttonBgColor = isButtonHovered ? 0xFF3C3C3C : 0xFF2C2C2C;
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + buttonHeight, buttonBgColor);
        context.fill(buttonX, buttonY, buttonX + buttonWidth, buttonY + 1, 0xFF4A9EFF);
        context.fill(buttonX, buttonY + buttonHeight - 1, buttonX + buttonWidth, buttonY + buttonHeight, 0xFF4A9EFF);

        String buttonText = "적용";
        int textWidth = textRenderer.getWidth(buttonText);
        context.drawTextWithShadow(textRenderer, buttonText,
            buttonX + (buttonWidth - textWidth) / 2, buttonY + 6, 0xFFFFFFFF);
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

    public boolean isMouseOverTitleBar(double mouseX, double mouseY) {
        // 타이틀바가 없으므로 항상 false
        return false;
    }

    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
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

        // 패널 영역 확인 (타이틀바 제거됨)
        if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height) {
            return -1;
        }

        int contentStartY = y + 5;
        int contentX = x + 5;
        int adjustedStartY = contentStartY + 98;

        // 핫바 (0-8)
        int hotbarY = adjustedStartY + 12;
        for (int i = 0; i < 9; i++) {
            int slotX = contentX + (i * (SLOT_SIZE + 4));
            if (mouseX >= slotX && mouseX < slotX + SLOT_SIZE &&
                mouseY >= hotbarY && mouseY < hotbarY + SLOT_SIZE) {
                return i;
            }
        }

        // 인벤토리 (9-35)
        int invY = hotbarY + SLOT_SIZE + 9;
        int invContentY = invY + 12;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIndex = 9 + row * 9 + col;
                int slotX = contentX + (col * (SLOT_SIZE + 4));
                int slotY = invContentY + (row * (SLOT_SIZE + 4));
                if (mouseX >= slotX && mouseX < slotX + SLOT_SIZE &&
                    mouseY >= slotY && mouseY < slotY + SLOT_SIZE) {
                    return slotIndex;
                }
            }
        }

        // 마네킹 근처 슬롯 (방어구, 왼손, 삭제칸)
        return getMannequinSlotClicked(mouseX, mouseY);
    }

    private int getMannequinSlotClicked(double mouseX, double mouseY) {
        int inventoryStartX = x + 10;
        int hotbarCenterX = inventoryStartX + (4 * (SLOT_SIZE + 4)) + SLOT_SIZE / 2;
        int mannequinX = hotbarCenterX - 5;
        int mannequinY = y + 75;

        // 오른쪽 방어구 4개
        int rightArmorX = mannequinX + 45;
        int armorStartY = mannequinY - 55;
        for (int i = 0; i < 4; i++) {
            int slotIndex = 39 - i;
            int slotY = armorStartY + (i * (SLOT_SIZE + 3));
            if (mouseX >= rightArmorX && mouseX < rightArmorX + SLOT_SIZE &&
                mouseY >= slotY && mouseY < slotY + SLOT_SIZE) {
                return slotIndex;
            }
        }

        // 왼손칸
        int leftOffhandX = mannequinX - 63;
        int offhandY = mannequinY - 25;
        if (mouseX >= leftOffhandX && mouseX < leftOffhandX + SLOT_SIZE &&
            mouseY >= offhandY && mouseY < offhandY + SLOT_SIZE) {
            return 40;
        }

        // 삭제칸
        int deleteX = mannequinX - (SLOT_SIZE / 2);
        int deleteY = mannequinY + 15;
        if (mouseX >= deleteX && mouseX < deleteX + SLOT_SIZE &&
            mouseY >= deleteY && mouseY < deleteY + SLOT_SIZE) {
            return 41;
        }

        return -1;
    }

    public void drag(double newX, double newY, double lastX, double lastY) {
        if (dockMode == 2) {
            x += (int)(newX - lastX);
            y += (int)(newY - lastY);
        }
    }

    public void toggleDockMode() {
        dockMode = (dockMode + 1) % 7;
    }

    public ResizeEdge getResizeEdge(double mouseX, double mouseY) {
        // 도킹 모드에 따라 리사이징 제한
        boolean onLeft = mouseX >= x - RESIZE_EDGE_SIZE && mouseX <= x + RESIZE_EDGE_SIZE;
        boolean onRight = mouseX >= x + width - RESIZE_EDGE_SIZE && mouseX <= x + width + RESIZE_EDGE_SIZE;
        boolean onTop = mouseY >= y - RESIZE_EDGE_SIZE && mouseY <= y + RESIZE_EDGE_SIZE;
        boolean onBottom = mouseY >= y + height - RESIZE_EDGE_SIZE && mouseY <= y + height + RESIZE_EDGE_SIZE;

        if (dockMode == 2) {
            if (onLeft && onTop) return ResizeEdge.TOP_LEFT;
            if (onRight && onTop) return ResizeEdge.TOP_RIGHT;
            if (onLeft && onBottom) return ResizeEdge.BOTTOM_LEFT;
            if (onRight && onBottom) return ResizeEdge.BOTTOM_RIGHT;
            if (onLeft && mouseY >= y && mouseY <= y + height) return ResizeEdge.LEFT;
            if (onRight && mouseY >= y && mouseY <= y + height) return ResizeEdge.RIGHT;
            if (onTop && mouseX >= x && mouseX <= x + width) return ResizeEdge.TOP;
            if (onBottom && mouseX >= x && mouseX <= x + width) return ResizeEdge.BOTTOM;
        } else if (dockMode == 0) {
            if (onRight && mouseY >= y && mouseY <= y + height) return ResizeEdge.RIGHT;
        } else if (dockMode == 1) {
            if (onLeft && mouseY >= y && mouseY <= y + height) return ResizeEdge.LEFT;
        } else if (dockMode == 3) { // left top
            if (onRight && mouseY >= y && mouseY <= y + height) return ResizeEdge.RIGHT;
            if (onBottom && mouseX >= x && mouseX <= x + width) return ResizeEdge.BOTTOM;
        } else if (dockMode == 4) { // left bottom
            if (onRight && mouseY >= y && mouseY <= y + height) return ResizeEdge.RIGHT;
            if (onTop && mouseX >= x && mouseX <= x + width) return ResizeEdge.TOP;
        } else if (dockMode == 5) { // right top
            if (onLeft && mouseY >= y && mouseY <= y + height) return ResizeEdge.LEFT;
            if (onBottom && mouseX >= x && mouseX <= x + width) return ResizeEdge.BOTTOM;
        } else if (dockMode == 6) { // right bottom
            if (onLeft && mouseY >= y && mouseY <= y + height) return ResizeEdge.LEFT;
            if (onTop && mouseX >= x && mouseX <= x + width) return ResizeEdge.TOP;
        }

        return null;
    }

    public void resizeByEdge(ResizeEdge edge, double newX, double newY, double lastX, double lastY, int screenHeight, int toolbarH) {
        if (edge == null) return;

        int deltaX = (int)(newX - lastX);
        int deltaY = (int)(newY - lastY);
        int minWidth = 200;
        int minHeight = 120;

        // 탭 바 높이
        int TAB_BAR_HEIGHT = 26;
        int panelStartY = toolbarH + TAB_BAR_HEIGHT;
        int availableHeight = screenHeight - panelStartY - 1;

        // 도킹 모드(0/1/3/4/5/6)는 제한된 리사이징만 허용
        if (dockMode == 0 || dockMode == 1 || dockMode == 3 || dockMode == 4 || dockMode == 5 || dockMode == 6) {
            if ((dockMode == 0 || dockMode == 3 || dockMode == 4) && edge == ResizeEdge.RIGHT) {
                width = Math.max(minWidth, width + deltaX);
                return;
            }
            if ((dockMode == 1 || dockMode == 5 || dockMode == 6) && edge == ResizeEdge.LEFT) {
                int newWidth = width - deltaX;
                if (newWidth >= minWidth) {
                    x += deltaX;
                    width = newWidth;
                }
                return;
            }
            // 상하 분할 모드에서 BOTTOM/TOP 리사이징 시 splitRatio 조절
            if ((dockMode == 3 || dockMode == 5) && edge == ResizeEdge.BOTTOM) {
                // top 패널의 하단을 드래그 = splitRatio 증가
                float newRatio = splitRatio + ((float)deltaY / availableHeight);
                splitRatio = Math.max(0.2f, Math.min(0.8f, newRatio));
                return;
            }
            if ((dockMode == 4 || dockMode == 6) && edge == ResizeEdge.TOP) {
                // bottom 패널의 상단을 드래그 = splitRatio 감소
                float newRatio = splitRatio - ((float)deltaY / availableHeight);
                splitRatio = Math.max(0.2f, Math.min(0.8f, newRatio));
                return;
            }
            return;
        }

        if (dockMode != 2) return;

        switch (edge) {
            case LEFT:
                int newWidth = width - deltaX;
                if (newWidth >= minWidth) {
                    x += deltaX;
                    width = newWidth;
                }
                break;
            case RIGHT:
                width = Math.max(minWidth, width + deltaX);
                break;
            case TOP:
                int newHeight = height - deltaY;
                if (newHeight >= minHeight) {
                    y += deltaY;
                    height = newHeight;
                }
                break;
            case BOTTOM:
                height = Math.max(minHeight, height + deltaY);
                break;
            case TOP_LEFT:
                int newW = width - deltaX;
                int newH = height - deltaY;
                if (newW >= minWidth && newH >= minHeight) {
                    x += deltaX;
                    y += deltaY;
                    width = newW;
                    height = newH;
                }
                break;
            case TOP_RIGHT:
                int newH2 = height - deltaY;
                if (newH2 >= minHeight) {
                    y += deltaY;
                    height = newH2;
                }
                width = Math.max(minWidth, width + deltaX);
                break;
            case BOTTOM_LEFT:
                int newW2 = width - deltaX;
                if (newW2 >= minWidth) {
                    x += deltaX;
                    width = newW2;
                }
                height = Math.max(minHeight, height + deltaY);
                break;
            case BOTTOM_RIGHT:
                width = Math.max(minWidth, width + deltaX);
                height = Math.max(minHeight, height + deltaY);
                break;
        }
    }
}
