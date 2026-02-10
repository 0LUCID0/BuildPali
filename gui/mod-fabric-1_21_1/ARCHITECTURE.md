# BuildPali GUI 아키텍처

## 개요

BuildPali GUI는 **IDE 스타일의 탭/패널 시스템**을 제공하는 마인크래프트 GUI 모드입니다.
브라우저 탭처럼 여러 패널을 열고 닫고, 도킹하고, 리사이징할 수 있습니다.

## 핵심 설계 원칙

### 관심사의 분리 (Separation of Concerns)

1. **TabManager** → UI 컨테이너 (탭 관리)
2. **DockablePanel** → 패널 컨테이너 (위치/크기)
3. **핸들러/렌더러** → 비즈니스 로직 (실제 기능)

```
┌─────────────────────────────────────────────────┐
│           BuildPaliGuiScreen (메인)             │
│  - 전체 레이아웃 관리                           │
│  - 이벤트 라우팅                                │
│  - 카메라/줌 제어                               │
└──────────────┬──────────────────────────────────┘
               │
       ┌───────┴────────┐
       │                │
   ┌───▼────┐      ┌────▼────┐
   │TabManager│    │TabManager│
   │ (좌측)  │    │  (우측)  │
   └───┬────┘      └────┬────┘
       │                │
   ┌───▼─────────┐  ┌───▼─────────┐
   │DockablePanel│  │DockablePanel│
   │ (인벤토리)  │  │(크리에이티브)│
   └───┬─────────┘  └───┬─────────┘
       │                │
       │                │
   ┌───▼────────────────────────┐   ┌───▼────────┐
   │   인벤토리 시스템 (통합)   │   │ Creative   │
   │                            │   │  Renderer  │
   ├────────────┬───────────────┤   └────────────┘
   │ Inventory  │  Mannequin    │
   │ Renderer   │  Renderer     │
   │ (2D 슬롯)  │  (3D 표현)    │
   ├────────────┴───────────────┤
   │  InventoryClickHandler     │
   │  (통합 클릭 처리)          │
   └────────────────────────────┘
        ↓
   player.getInventory()
   (단일 데이터 소스)
```

## 컴포넌트 구조

### 1. TabManager (탭 UI 컨테이너)

**역할:**
- ✅ 탭 바 렌더링
- ✅ 탭 추가/제거/전환
- ✅ 탭 드래그 & 도킹
- ✅ 탭 리사이징
- ✅ 포커싱 시각 효과

**제외된 역할:**
- ❌ 패널 내부 콘텐츠 렌더링
- ❌ 비즈니스 로직
- ❌ 이벤트 처리 (패널에 위임)

**코드 예시:**
```java
// TabManager는 탭 UI만 관리
TabManager leftTabManager = new TabManager();
leftTabManager.addTab("인벤토리", inventoryPanel, true);
leftTabManager.renderTabs(context, x, y, width, textRenderer, mouseX, mouseY);
```

### 2. DockablePanel (패널 컨테이너)

**역할:**
- ✅ 패널 위치/크기 관리
- ✅ 도킹 모드 (left, right, leftTop, leftBottom 등)
- ✅ 패널 배경/테두리 렌더링
- ✅ 적절한 렌더러/핸들러 호출
- ✅ 리사이징 엣지 감지
- ✅ 마우스 오버 감지

**제외된 역할:**
- ❌ 실제 콘텐츠 렌더링 (PanelContentRenderer로 위임)
- ❌ 클릭 로직 (InventoryClickHandler로 위임)

**코드 예시:**
```java
// DockablePanel은 컨테이너 역할
DockablePanel panel = new DockablePanel("인벤토리", 
    width, height, x, y, dockMode, PanelType.INVENTORY);

// 실제 렌더링은 렌더러에 위임
switch (panelType) {
    case INVENTORY:
        PanelContentRenderer.renderInventoryContent(...);
        break;
    case CREATIVE:
        PanelContentRenderer.renderCreativeInventory(...);
        break;
}
```

### 3. 기능 핸들러/렌더러 (비즈니스 로직)

#### 인벤토리 시스템 (통합)

> **중요:** 마네킹과 인벤토리는 **한 몸**입니다!
> 
> - 동일한 데이터: `player.getInventory()`
> - 마네킹: 방어구/왼손 슬롯의 **시각적 표현** (3D 렌더링)
> - 인벤토리: 모든 슬롯의 **그리드 표현** (2D 슬롯)
> - 상호작용: 동일한 `InventoryClickHandler` 사용

**PanelContentRenderer**
```java
// 인벤토리 슬롯 렌더링 (핫바, 인벤토리, 방어구, 왼손)
PanelContentRenderer.renderInventoryContent(context, x, y, textRenderer);
  ├─→ 핫바 (슬롯 0-8)
  ├─→ 인벤토리 (슬롯 9-35)
  ├─→ 방어구 (슬롯 36-39)
  ├─→ 왼손 (슬롯 40)
  └─→ 삭제칸 (슬롯 41, 가상 슬롯)

// 크리에이티브 아이템 목록 렌더링
PanelContentRenderer.renderCreativeInventory(context, x, y, textRenderer);
```

**PlayerMannequinRenderer**
```java
// 마네킹은 인벤토리의 일부 슬롯을 3D로 시각화
// 동일한 player.getInventory() 데이터 사용
PlayerMannequinRenderer.renderMannequin(context, x, y, yaw, pitch, player);
  ├─→ 머리 (슬롯 39) - 3D 렌더링
  ├─→ 가슴 (슬롯 38) - 3D 렌더링
  ├─→ 다리 (슬롯 37) - 3D 렌더링
  ├─→ 발 (슬롯 36) - 3D 렌더링
  └─→ Yaw/Pitch 조절 (드래그)
```

**InventoryClickHandler** (인벤토리 + 마네킹 통합 처리)
```java
// 모든 슬롯 클릭 처리 (마네킹 슬롯 포함)
InventoryClickHandler.handleSlotClick(player, slot, isRightClick, draggedStack, dragState);

// 슬롯 번호:
// - 0-8: 핫바
// - 9-35: 인벤토리
// - 36: 발 (마네킹)
// - 37: 다리 (마네킹)
// - 38: 가슴 (마네킹)
// - 39: 머리 (마네킹)
// - 40: 왼손
// - 41: 삭제칸

// 빠른 이동 (Shift+클릭)
InventoryClickHandler.handleQuickMove(player, slot);

// 아이템 복사/붙여넣기
InventoryClickHandler.copyItem(player, slot);
InventoryClickHandler.pasteItem(player, slot);
```

#### 컴포넌트 편집 시스템

**ComponentEditor**
```java
// 아이템으로부터 편집 가능한 필드 로드
ComponentEditor editor = new ComponentEditor();
editor.loadFromItem(itemStack);

// 편집된 값을 아이템에 적용
editor.applyToItem(itemStack);
```

#### UI 시스템

**ContextMenuRenderer**
```java
// Ctrl+우클릭 메뉴 표시
ContextMenuRenderer.show(mouseX, mouseY, targetSlot);
```

## 이벤트 처리 흐름

### 클릭 이벤트

```
사용자 클릭
    ↓
BuildPaliGuiScreen.mouseClicked(mouseX, mouseY, button)
    ↓
    ├─→ TabManager.handleTabClick() 
    │     └─→ 탭 전환/닫기
    │
    ├─→ DockablePanel.isMouseOver()
    │     └─→ 패널 클릭 감지
    │
    └─→ 패널 타입별 핸들러 호출:
          ├─→ INVENTORY: InventoryClickHandler.handleSlotClick()
          ├─→ CREATIVE: PanelContentRenderer.handleCreativeItemClick()
          └─→ PROPERTIES: ComponentEditor.handleClick()
```

### 포커싱 시스템

```
패널 클릭
    ↓
setAllTabManagersFocused(false)  // 모든 탭 포커싱 해제
    ↓
tabManager.setFocused(true)      // 클릭된 탭만 포커싱
    ↓
TabManager.renderTabs()          // 포커싱 시각 효과
    └─→ 파란색 강조선, 밝은 배경
```

## 도킹 시스템

### 도킹 모드

```java
public static final int DOCK_LEFT = 0;          // 좌측 전체
public static final int DOCK_RIGHT = 1;         // 우측 전체
public static final int DOCK_LEFT_TOP = 3;      // 좌측 상단
public static final int DOCK_LEFT_BOTTOM = 4;   // 좌측 하단
public static final int DOCK_RIGHT_TOP = 5;     // 우측 상단
public static final int DOCK_RIGHT_BOTTOM = 6;  // 우측 하단
```

### 상하 분할

```
┌──────────┐
│ [인벤토리] │ ← leftTopTabManager
├──────────┤
│          │
│ 상단패널 │
│          │
├──────────┤ ← 구분선 (드래그로 비율 조정)
│ [속성편집] │ ← leftBottomTabManager
├──────────┤
│          │
│ 하단패널 │
│          │
└──────────┘
```

## 리사이징 시스템

```java
// 리사이징 엣지 감지
ResizeEdge edge = panel.getResizeEdge(mouseX, mouseY);

// 드래그로 크기 조정
if (resizingPanel != null) {
    int deltaX = (int)(mouseX - lastMouseX);
    resizingPanel.width += deltaX;
}
```

## 렌더링 순서

렌더링은 뒤에서 앞으로 (Z-order) 진행됩니다:

```
1. 배경 (어두운 오버레이)
2. 중앙 뷰포트 (마인크래프트 화면)
3. 툴바 (메뉴 바 - "도구", "창", "설정")
4. 좌측 탭 바
5. 우측 탭 바
6. 좌측 패널
   ├─ 패널 배경/테두리
   ├─ 패널 콘텐츠 (PanelContentRenderer)
   └─ 마네킹 (PlayerMannequinRenderer)
7. 우측 패널
8. 속성 패널 (하단)
9. 기능성 블록 패널
10. 드래그 중인 아이템 (마우스 커서)
11. 개수 선택 UI ("Count: X")
12. 분할 드래그 미리보기 ("Distribute X items...")
13. 컨텍스트 메뉴 (Ctrl+우클릭) ← 최상위
14. 드롭다운 메뉴 (도구/창/설정) ← 최상위
```

**최상위 레이어 (항상 맨 위):**
- 컨텍스트 메뉴 (13번)
- 드롭다운 메뉴 (14번)

이 두 요소는 다른 모든 UI 위에 렌더링되어 항상 보입니다.

## 키보드 단축키

| 키 | 기능 |
|---|---|
| `G` | GUI 토글 (열기/닫기) |
| `Ctrl+좌클릭` | 슬롯 포커싱 |
| `Ctrl+우클릭` | 컨텍스트 메뉴 |
| `Ctrl+C` | 아이템 복사 |
| `Ctrl+V` | 아이템 붙여넣기 |
| `Ctrl+X` | 아이템 잘라내기 |
| `Shift+클릭` | 빠른 이동 |
| `마우스 휠` | 줌 인/아웃 |
| `우클릭 드래그` | 카메라 회전 |

## 확장 방법

### 새로운 패널 타입 추가

1. **PanelType에 타입 추가**
```java
public enum PanelType {
    // ...existing types...
    NEW_PANEL("새 패널");
}
```

2. **렌더러 구현**
```java
public class NewPanelRenderer {
    public static void render(DrawContext context, int x, int y, TextRenderer textRenderer) {
        // 렌더링 로직
    }
}
```

3. **DockablePanel.render()에 케이스 추가**
```java
switch (panelType) {
    case NEW_PANEL:
        NewPanelRenderer.render(context, contentX, contentStartY, textRenderer);
        break;
}
```

4. **BuildPaliGuiScreen에서 패널 생성**
```java
DockablePanel newPanel = new DockablePanel("새 패널",
    width, height, x, y, dockMode, PanelType.NEW_PANEL);
leftTabManager.addTab("새 패널", newPanel, true);
```

### 새로운 핸들러 추가

```java
public class CustomHandler {
    public static boolean handleClick(double mouseX, double mouseY, int button) {
        // 클릭 로직
        return true; // 이벤트 소비
    }
}
```

## 디버깅

### 로깅
```java
private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-gui-client");

LOGGER.info("Panel clicked: {}", panelType);
LOGGER.debug("Mouse position: ({}, {})", mouseX, mouseY);
```

### 포커싱 디버깅
```
탭 포커싱 시 로그:
- "Selected left tab"
- "Selected right tab"
- "Selected left bottom tab"

패널 클릭 시 로그:
- "Activated Inventory tab"
- "Picked up item: DIAMOND x64"
```

## 성능 고려사항

1. **렌더링 최적화**
   - 보이지 않는 패널은 렌더링하지 않음
   - `isMouseOver()` 체크로 불필요한 연산 방지

2. **이벤트 전파**
   - 이벤트가 처리되면 즉시 `return true`로 전파 중단
   - 우선순위 순서로 체크 (탭 → 패널 → 핸들러)

3. **메모리 관리**
   - 탭 닫을 때 패널 정리
   - 드래그 상태 즉시 초기화

## 문제 해결

### Q: 클릭이 작동하지 않음
**A:** 이벤트 처리 순서 확인
1. `mouseClicked()` 메서드에서 해당 핸들러가 호출되는지 확인
2. `isMouseOver()` 범위 확인
3. 다른 이벤트 핸들러가 먼저 `return true`하는지 확인

### Q: 패널이 렌더링되지 않음
**A:** 렌더링 순서 및 탭 활성화 확인
1. 탭이 활성화되어 있는지 확인
2. `panelType` switch 문에 케이스가 있는지 확인
3. 패널 위치/크기가 화면 범위 내인지 확인

### Q: 포커싱이 작동하지 않음
**A:** TabManager 포커싱 로직 확인
1. `setAllTabManagersFocused(false)` 호출되는지 확인
2. `tabManager.setFocused(true)` 호출되는지 확인
3. `renderTabs()`에서 `isFocused` 체크하는지 확인

## 참고 자료

- [MINECRAFT_TEST_GUIDE.md](../../../docs/guides/MINECRAFT_TEST_GUIDE.md) - 테스트 가이드
- [BuildPaliGuiScreen.java](src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/BuildPaliGuiScreen.java) - 메인 화면
- [TabManager.java](src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/TabManager.java) - 탭 관리
- [DockablePanel.java](src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/DockablePanel.java) - 패널 컨테이너

