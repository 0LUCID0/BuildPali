# 패널 리사이징 및 스크롤 개선 구현 가이드

## 📅 작성일
2026년 2월 12일

## 🎯 구현 항목

### 1. Shift+스크롤 가로 스크롤 ✅ (완료)
### 2. 탭-패널 너비 동기화 (구현 필요)
### 3. 드래그 리사이징 (구현 필요)
### 4. 크리에이티브 스크롤 (구현 필요)
### 5. 설정 저장 (구현 필요)

---

## ✅ 1. Shift+스크롤 가로 스크롤 (완료)

### 수정된 파일
- `GuiInputDispatcher.java`
- `DockablePanel.java` (수정 필요)

### 구현된 내용

#### GuiInputDispatcher.java
```java
// 라인 272-286
// Shift 키 감지 추가
boolean isShiftPressed = net.minecraft.client.gui.screen.Screen.hasShiftDown();
for (TabManager manager : tabManagers) {
    if (manager != null) {
        DockablePanel panel = manager.getActivePanel();
        if (panel != null && panel.isMouseOver(mouseX, mouseY)) {
            // Shift 누르면 가로 스크롤, 아니면 세로 스크롤
            if (panel.handleScroll(mouseX, mouseY, vertical, isShiftPressed)) {
                return true;
            }
        }
    }
}
```

### 추가 구현 필요

**DockablePanel.java**에 다음 메서드 추가:

```java
/**
 * 스크롤 처리 (Shift 키로 가로/세로 전환)
 */
public boolean handleScroll(double mouseX, double mouseY, double scrollDelta, boolean isShiftPressed) {
    if (!isMouseOver(mouseX, mouseY)) {
        return false;
    }

    int scrollAmount = (int)(scrollDelta * 10);

    if (isShiftPressed) {
        // 가로 스크롤
        return handleHorizontalScroll(scrollAmount);
    } else {
        // 세로 스크롤 (기존)
        return handleVerticalScroll(scrollAmount);
    }
}

private boolean handleHorizontalScroll(int scrollAmount) {
    int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
    int maxScrollX = 0;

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
        // ... 나머지 패널들도 동일
    }
    return false;
}

// 기존 메서드 오버로드 (하위 호환성)
public boolean handleScroll(double mouseX, double mouseY, double scrollDelta) {
    return handleScroll(mouseX, mouseY, scrollDelta, false);
}
```

---

## 📋 2. 탭-패널 너비 동기화 (구현 가이드)

### 문제
- 탭 너비: `maxWidth / numTabs` (균등 분배)
- 패널 너비: 고정값 (`LEFT_PANEL_WIDTH`, `RIGHT_PANEL_WIDTH`)
- → 탭과 패널 크기 불일치

### 해결 방안

#### TabManager.java 수정

```java
public void renderTabs(DrawContext context, int x, int y, int actualPanelWidth, 
                      TextRenderer textRenderer, double mouseX, double mouseY) {
    if (tabs.isEmpty()) return;

    int tabHeight = 26;
    hoveredTabIndex = -1;

    // 탭 너비 = 실제 패널 너비 사용
    int tabWidth = actualPanelWidth;

    // Scissor 적용
    context.enableScissor(x, y, x + tabWidth, y + tabHeight);

    try {
        // 탭 바 배경
        context.fill(x, y, x + tabWidth, y + tabHeight, bgColor);

        // 활성 탭만 렌더링
        Tab activeTab = tabs.get(activeTabIndex);
        boolean isHovered = mouseX >= x && mouseX < x + tabWidth &&
                           mouseY >= y && mouseY < y + tabHeight;

        // 탭 배경
        if (isHovered) {
            context.fill(x, y, x + tabWidth, y + tabHeight, hoverBgColor);
        }

        // 탭 텍스트
        context.drawTextWithShadow(textRenderer, activeTab.name, x + 8, y + 8, textColor);

        // 닫기 버튼
        if (activeTab.canClose) {
            int closeX = x + tabWidth - 18;
            int closeY = y + 7;
            // ... 닫기 버튼 렌더링
        }
    } finally {
        context.disableScissor();
    }
}
```

#### GuiRenderDispatcher.java 수정

```java
private void renderDockedPanel(DrawContext context, TabManager manager, 
                               int x, int y, int width, int height, 
                               TextRenderer textRenderer, double mouseX, double mouseY) {
    // 탭 렌더링 시 실제 패널 너비 전달
    manager.renderTabs(context, x, y, width, textRenderer, mouseX, mouseY);

    // 패널 렌더링
    DockablePanel panel = manager.getActivePanel();
    if (panel != null) {
        panel.render(context, mouseX, mouseY, textRenderer, x, y + TAB_HEIGHT, width, height - TAB_HEIGHT);
    }
}
```

---

## 🖱️ 3. 드래그 리사이징 (구현 가이드)

### 구현 단계

#### 1) DockablePanel에 리사이징 상태 추가

```java
// DockablePanel.java
private boolean isResizing = false;
private int resizeStartX = 0;
private int resizeStartWidth = 0;

/**
 * 리사이즈 가능 영역 체크 (좌/우측 테두리 5px)
 */
public boolean isOnResizeBorder(double mouseX, double mouseY) {
    if (!isMouseOver(mouseX, mouseY)) {
        return false;
    }

    // 우측 도킹: 좌측 테두리로 리사이즈
    if (dockMode == DockingSystem.DockMode.RIGHT || 
        dockMode == DockingSystem.DockMode.BOTTOM_RIGHT || 
        dockMode == DockingSystem.DockMode.TOP_RIGHT) {
        return mouseX >= x && mouseX < x + 5;
    }

    // 좌측 도킹: 우측 테두리로 리사이즈
    if (dockMode == DockingSystem.DockMode.LEFT || 
        dockMode == DockingSystem.DockMode.BOTTOM_LEFT || 
        dockMode == DockingSystem.DockMode.TOP_LEFT) {
        return mouseX >= x + width - 5 && mouseX < x + width;
    }

    return false;
}

/**
 * 리사이즈 시작
 */
public void startResize(int mouseX) {
    isResizing = true;
    resizeStartX = mouseX;
    resizeStartWidth = width;
}

/**
 * 리사이즈 업데이트
 */
public void updateResize(int mouseX) {
    if (!isResizing) return;

    int delta = mouseX - resizeStartX;

    // 우측 도킹: 왼쪽으로 드래그하면 확장
    if (dockMode == DockingSystem.DockMode.RIGHT || 
        dockMode == DockingSystem.DockMode.BOTTOM_RIGHT || 
        dockMode == DockingSystem.DockMode.TOP_RIGHT) {
        delta = -delta; // 반대 방향
    }

    int newWidth = Math.max(180, Math.min(500, resizeStartWidth + delta));
    setWidth(newWidth);
}

/**
 * 리사이즈 종료
 */
public void endResize() {
    isResizing = false;
}

/**
 * 너비 설정 (스크롤 재계산)
 */
public void setWidth(int newWidth) {
    this.width = newWidth;
    // 스크롤 maxScroll 재계산 필요
    recalculateScrollBounds();
}

private void recalculateScrollBounds() {
    int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
    
    // 모든 패널의 maxScrollX 재계산
    // (자동으로 다음 렌더링 시 적용됨)
}
```

#### 2) GuiInputDispatcher에서 리사이징 처리

```java
// GuiInputDispatcher.java

private DockablePanel resizingPanel = null;

public boolean handleMouseClick(double mouseX, double mouseY, int button, ...) {
    // 리사이즈 테두리 클릭 확인
    for (TabManager manager : tabManagers) {
        if (manager != null) {
            DockablePanel panel = manager.getActivePanel();
            if (panel != null && panel.isOnResizeBorder(mouseX, mouseY)) {
                panel.startResize((int)mouseX);
                resizingPanel = panel;
                return true;
            }
        }
    }
    
    // ...existing code...
}

public boolean handleMouseDrag(double mouseX, double mouseY, int button, ...) {
    // 리사이징 중이면 업데이트
    if (resizingPanel != null) {
        resizingPanel.updateResize((int)mouseX);
        return true;
    }
    
    // ...existing code...
}

public boolean handleMouseRelease(double mouseX, double mouseY, int button, ...) {
    // 리사이징 종료
    if (resizingPanel != null) {
        resizingPanel.endResize();
        resizingPanel = null;
        return true;
    }
    
    // ...existing code...
}
```

#### 3) 시각적 피드백 (선택사항)

```java
// DockablePanel.render()

// 리사이즈 가능 영역 하이라이트
if (isOnResizeBorder(mouseX, mouseY)) {
    int borderX = (dockMode == DockingSystem.DockMode.RIGHT || 
                   dockMode == DockingSystem.DockMode.BOTTOM_RIGHT || 
                   dockMode == DockingSystem.DockMode.TOP_RIGHT) ? x : x + width - 5;
    
    context.fill(borderX, y, borderX + 5, y + height, 0x550088FF); // 파란색 하이라이트
}
```

---

## 🎨 4. 크리에이티브 스크롤 최적화

### 현재 문제
- 크리에이티브 패널의 아이템 목록이 고정 레이아웃
- 스크롤이 제한적

### 해결 방안

```java
// PanelContentRenderer.java

public static void renderCreativeInventory(DrawContext context, int startX, int startY, 
                                          int panelWidth, TextRenderer textRenderer) {
    // 동적 아이템 그리드 계산
    int availableWidth = panelWidth - 20; // 좌우 여백
    int itemSize = 18;
    int itemGap = 2;
    int itemsPerRow = Math.max(1, availableWidth / (itemSize + itemGap));

    List<ItemStack> items = getFilteredCreativeItems();
    int totalRows = (int) Math.ceil((double) items.size() / itemsPerRow);
    int contentHeight = totalRows * (itemSize + itemGap);

    // 스크롤 적용 렌더링
    int currentY = startY;
    int currentX = startX;
    int itemsInRow = 0;

    for (ItemStack item : items) {
        context.drawItem(item, currentX, currentY);

        itemsInRow++;
        if (itemsInRow >= itemsPerRow) {
            // 다음 행으로
            currentY += itemSize + itemGap;
            currentX = startX;
            itemsInRow = 0;
        } else {
            currentX += itemSize + itemGap;
        }
    }

    // 컨텐츠 높이 반환하여 스크롤 계산에 사용
    return contentHeight;
}
```

---

## 💾 5. 설정 저장/복원

### PanelConfig.java 확장

```java
// PanelConfig.java

public static class PanelData {
    public String type;
    public int width = 250; // 기본값
    public int height = 400;
    // ...existing fields...
}

public static void savePanelWidth(DockablePanel panel) {
    // 현재 패널 너비를 config에 저장
    PanelData data = new PanelData();
    data.type = panel.panelType.name();
    data.width = panel.width;
    // ... 저장 로직
}

public static int loadPanelWidth(DockablePanel.PanelType type) {
    // config에서 패널 너비 로드
    PanelData data = loadPanelData(type);
    return data != null ? data.width : getDefaultWidth(type);
}

private static int getDefaultWidth(DockablePanel.PanelType type) {
    switch (type) {
        case INVENTORY: return 220;
        case CREATIVE: return 380;
        // ...나머지
        default: return 250;
    }
}
```

### BuildPaliGuiScreen.java에서 저장

```java
// BuildPaliGuiScreen.java

@Override
public void close() {
    // 패널 너비 저장
    for (TabManager manager : getAllTabManagers()) {
        DockablePanel panel = manager.getActivePanel();
        if (panel != null) {
            PanelConfig.savePanelWidth(panel);
        }
    }

    // 기존 저장 로직
    TabStateManager.saveAllTabManagerStates(...);

    super.close();
}
```

---

## 🎯 구현 우선순위

### High Priority (즉시 구현)
1. ✅ Shift+스크롤 가로 스크롤 → **거의 완료** (DockablePanel 메서드만 추가)
2. 탭-패널 너비 동기화 → **핵심 UX 개선**

### Medium Priority (주요 기능)
3. 드래그 리사이징 → **사용자 편의성**
4. 설정 저장 → **영속성**

### Low Priority (선택적)
5. 크리에이티브 스크롤 최적화 → **이미 작동 중**

---

## 📝 다음 단계

### 즉시 구현 가능
1. DockablePanel에 `handleScroll(isShiftPressed)` 메서드 추가
2. TabManager `renderTabs()` 시그니처 변경

### 주의사항
- 리사이징 시 모든 스크롤 계산 업데이트 필요
- 최소/최대 너비 제한 (180~500px 권장)
- config 저장 시 예외 처리 필요

---

## 🚀 예상 효과

### Shift+스크롤
- ✅ 모든 패널에서 가로 스크롤 가능
- ✅ 직관적인 조작 (웹 브라우저와 동일)

### 탭-패널 동기화
- ✅ 시각적 일관성
- ✅ 웹 브라우저 스타일 완성

### 드래그 리사이징
- ✅ 사용자 맞춤 레이아웃
- ✅ 유연한 작업 공간

### 설정 저장
- ✅ 재시작 후에도 설정 유지
- ✅ 개인화된 경험

**모든 기능 구현 시 완벽한 브라우저 스타일 UI 완성!** 🎉

