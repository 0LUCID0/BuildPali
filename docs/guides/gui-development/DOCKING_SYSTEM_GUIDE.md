# BuildPali 완벽한 도킹 로직 가이드

## 개요

BuildPali의 GUI 시스템은 완벽한 도킹 로직을 제공합니다. 패널(Panel)은 다음과 같은 도킹 모드를 지원합니다:

### 도킹 모드 (DockingMode)

| 모드 | 상수 | 설명 |
|------|------|------|
| FIXED_LEFT | 0 | 화면 좌측에 고정 도킹 (너비 고정) |
| FIXED_RIGHT | 1 | 화면 우측에 고정 도킹 (너비 고정) |
| FLOATING | 2 | 자유 배치 (플레이어가 이동/크기 조절) |
| SPLIT_LEFT_TOP | 3 | 좌측 상단에 도킹 (상하 분할) |
| SPLIT_LEFT_BOTTOM | 4 | 좌측 하단에 도킹 (상하 분할) |
| SPLIT_RIGHT_TOP | 5 | 우측 상단에 도킹 (상하 분할) |
| SPLIT_RIGHT_BOTTOM | 6 | 우측 하단에 도킹 (상하 분할) |

## 아키텍처

### 주요 컴포넌트

#### 1. DockingSystem (완벽한 도킹 시스템)
```java
// 도킹된 패널 관리
public void setDockedPanel(int dockMode, TabManager tabManager)
public void removeDockedPanel(int dockMode)

// 플로팅 패널 관리
public void addFloatingPanel(String panelId, TabManager tabManager, int x, int y, int width, int height)
public void removeFloatingPanel(String panelId)

// Z-order 관리
public void bringToFront(String panelId)

// 드래그 및 리사이징
public void startDrag(String panelId, double mouseX, double mouseY)
public void updateDrag(double mouseX, double mouseY, int screenWidth, int screenHeight)
public void endDrag()

public void startResize(String panelId, ResizeEdge edge, double mouseX, double mouseY)
public void updateResize(double mouseX, double mouseY)
public void endResize()
```

**위치**: `dev.buildpali.gui.platform.fabric.v1_21_1.client.docking.DockingSystem`

#### 2. DockingInputHandler (입력 처리)
```java
// 마우스 입력
public void handleMouseClick(double mouseX, double mouseY, int button)
public void handleMouseMove(double mouseX, double mouseY, int screenWidth, int screenHeight)
public void handleMouseRelease(double mouseX, double mouseY, int button)
public void handleScroll(double mouseX, double mouseY, double scrollDelta)

// 플로팅 패널 제어
public void createFloatingPanel(String panelId, TabManager tabManager, int x, int y, int width, int height)
public void removeFloatingPanel(String panelId)
```

**위치**: `dev.buildpali.gui.platform.fabric.v1_21_1.client.input.DockingInputHandler`

#### 3. GuiStateManager (상태 관리)
```java
// 도킹 시스템 접근
public final DockingSystem dockingSystem = new DockingSystem();
```

**위치**: `dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager`

#### 4. GuiRenderDispatcher (렌더링 관리)
```java
// 도킹된 패널 렌더링
private void renderDockedPanels(DrawContext context, int mouseX, int mouseY, float delta,
                                GuiStateManager stateManager, TabManager[] tabManagers)

// 플로팅 패널 렌더링 (Z-order 유지)
private void renderFloatingPanels(DrawContext context, int mouseX, int mouseY, float delta,
                                  GuiStateManager stateManager)
```

**위치**: `dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GuiRenderDispatcher`

#### 5. DockZoneManager (영역 판정 및 정규화)
```java
// 마우스 좌표 기반 영역(PanelZone) 히트테스팅
public static PanelZone resolveZoneAt(double mouseX, double mouseY, int screenWidth,
                                      int leftReservedWidth, int rightReservedWidth,
                                      int headerHeight, boolean isModalOpen)

// 표준 패널 타입 분류 (좌측/우측 표준 도크 배치 정의)
public static final Set<DockablePanel.PanelType> LEFT_CANONICAL_TYPES;
public static final Set<DockablePanel.PanelType> RIGHT_CANONICAL_TYPES;
```

**위치**: `dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockZoneManager`

#### 6. DockLayoutStore (도크 레이아웃 영속성 저장소)
```java
// 좌/우 탭 매니저 상태를 PanelConfig에 직렬화
public static void saveLayout(PanelConfig.Config config, TabStateManager stateManager)

// PanelConfig에서 탭 상태 및 분할 비율 역직렬화 복원
public static void restoreLayout(PanelConfig.Config config, TabStateManager stateManager,
                                 Function<PanelConfig.TabData, DockablePanel> panelFactory)
```

**위치**: `dev.buildpali.gui.platform.fabric.v1_21_1.client.dock.DockLayoutStore`

## 사용 방법

### 기본 설정

```java
GuiStateManager stateManager = new GuiStateManager();
DockingSystem dockingSystem = stateManager.dockingSystem;
DockingInputHandler inputHandler = new DockingInputHandler(stateManager);
```

### 도킹된 패널 추가

```java
// 좌측 도킹
TabManager leftPanel = new TabManager();
dockingSystem.setDockedPanel(DockingSystem.DOCK_LEFT, leftPanel);

// 우측 도킹
TabManager rightPanel = new TabManager();
dockingSystem.setDockedPanel(DockingSystem.DOCK_RIGHT, rightPanel);
```

### 플로팅 패널 추가

```java
// 플로팅 패널 생성 (좌표: 100, 100, 크기: 400x300)
inputHandler.createFloatingPanel("panel_1", tabManager, 100, 100, 400, 300);
```

### 입력 처리

```java
// GuiScreen의 mouseClicked()에서
@Override
public boolean mouseClicked(double mouseX, double mouseY, int button) {
    inputHandler.handleMouseClick(mouseX, mouseY, button);
    return true;
}

// GuiScreen의 mouseDragged()에서
@Override
public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
    inputHandler.handleMouseMove(mouseX, mouseY, this.width, this.height);
    return true;
}

// GuiScreen의 mouseReleased()에서
@Override
public boolean mouseReleased(double mouseX, double mouseY, int button) {
    inputHandler.handleMouseRelease(mouseX, mouseY, button);
    return true;
}

// GuiScreen의 mouseScrolled()에서
@Override
public boolean mouseScrolled(double mouseX, double mouseY, double scrollDelta) {
    inputHandler.handleScroll(mouseX, mouseY, scrollDelta);
    return true;
}
```

### 렌더링

```java
// GuiRenderDispatcher.dispatch() 메서드에서 자동으로 처리됨
// 순서:
// 1. 도킹된 패널 렌더링 (LEFT, RIGHT, SPLIT)
// 2. 플로팅 패널 렌더링 (Z-order 유지)
// 3. UI 오버레이 렌더링
// 4. 메뉴 바 렌더링 (최상위)
```

## 도킹 레이아웃 설명

### 좌측 도킹 (DOCK_LEFT = 0)
```
┌─────────────────────────────────────────────┐
│ 좌측 패널 (고정 너비 = LEFT_PANEL_WIDTH)     │
│ ├─ 탭 바                                     │
│ └─ 콘텐츠                                    │
└─────────────────────────────────────────────┘
```

### 우측 도킹 (DOCK_RIGHT = 1)
```
┌─────────────────────────────────────────────┐
│ 우측 패널 (고정 너비 = RIGHT_PANEL_WIDTH)    │
│ ├─ 탭 바                                     │
│ └─ 콘텐츠                                    │
└─────────────────────────────────────────────┘
```

### 상하 분할 도킹 (SPLIT_LEFT_TOP / SPLIT_LEFT_BOTTOM)
```
┌─────────────────────────────────────────────┐
│ 상단 패널 (높이 = splitRatio * availableHeight) │
│ ├─ 탭 바                                     │
│ └─ 콘텐츠                                    │
├─────────────────────────────────────────────┤  ← splitRatio로 조절 가능
│ 하단 패널 (높이 = (1-splitRatio) * availableHeight) │
│ ├─ 탭 바                                     │
│ └─ 콘텐츠                                    │
└─────────────────────────────────────────────┘
```

### 플로팅 패널 (DOCK_FLOATING = 2)
```
┌─────────────────────────────────────────┐
│ [타이틀 바]                         [X] │  ← 드래그로 이동 가능
├─────────────────────────────────────────┤
│ [탭 바]                                  │
├─────────────────────────────────────────┤
│ 콘텐츠                                   │
│                                 ╱╱╱╱╱ │  ← 드래그로 리사이징
└─────────────────────────────────────────┘
```

## 분할 비율 (Split Ratio)

상하 분할 도킹 모드에서 상단/하단 패널의 높이 비율을 조절합니다.

```java
// 분할 비율 설정 (0.2 ~ 0.8)
dockingSystem.setSplitRatio(0.6f); // 상단 60%, 하단 40%

// 분할 비율 조회
float ratio = dockingSystem.getSplitRatio();
```

### 분할 비율 범위
- **최소값**: 0.2 (상단 20%, 하단 80%)
- **최대값**: 0.8 (상단 80%, 하단 20%)
- **기본값**: 0.5 (상단 50%, 하단 50%)

## 플로팅 패널 고급 기능

### Z-order 관리

```java
// 패널을 맨 앞으로 (클릭한 패널이 자동 처리됨)
dockingSystem.bringToFront("panel_1");

// 마우스 위치의 최상단 패널 찾기
DockingSystem.FloatingPanelState panel = dockingSystem.getPanelAtMouse(mouseX, mouseY);
if (panel != null) {
    System.out.println("Clicked panel: " + panel.panelId);
}
```

### 패널 검색

```java
// 패널 ID로 검색
DockingSystem.FloatingPanelState panel = dockingSystem.getFloatingPanel("panel_1");

// 모든 플로팅 패널 조회
List<DockingSystem.FloatingPanelState> panels = dockingSystem.getFloatingPanels();
```

### 패널 위치/크기 조회

```java
DockingSystem.FloatingPanelState panel = dockingSystem.getFloatingPanel("panel_1");

// 위치
int x = panel.x;
int y = panel.y;

// 크기
int width = panel.width;
int height = panel.height;

// 마우스 오버 확인
boolean isOver = panel.isMouseOver(mouseX, mouseY);

// 마지막 상호작용 시간 확인
long lastTime = panel.lastInteractionTime;
```

## 제약 조건

### 최소 패널 크기
- **최소 너비**: 150px
- **최소 높이**: 120px

플로팅 패널은 이 최소 크기보다 작아질 수 없습니다.

### 화면 경계 처리
- 플로팅 패널은 화면 경계 내에 유지됩니다
- 일부가 화면 밖으로 나갈 수 있지만, 패널의 일부는 항상 보입니다 (일부 이동 가능)

### 도킹된 패널
- 도킹된 패널의 위치와 크기는 자동으로 계산됩니다
- 사용자가 수동으로 위치/크기를 변경할 수 없습니다

## 성능 최적화

### 렌더링 캐싱
```java
// GuiRenderDispatcher에서 자동으로 캐싱 처리
// - 패널 배경과 테두리는 RenderCacheManager에서 캐싱
// - 변경이 없으면 캐시 재사용
```

### 레이아웃 계산 최소화
```java
// DockingSystem에서 레이아웃 계산 최소화
// - 필요할 때만 calculatePanelBounds() 호출
// - 드래그/리사이징 중에만 상태 업데이트
```

## 문제 해결

### 패널이 보이지 않음
1. 패널이 도킹되었는지 확인: `dockingSystem.getDockedPanel(dockMode)`
2. 패널이 화면 밖으로 나갔는지 확인: 플로팅 패널의 x, y 좌표 확인
3. Z-order 확인: 다른 패널이 위에 있는지 확인

### 드래그가 작동하지 않음
1. `DockingInputHandler.handleMouseClick()`이 호출되는지 확인
2. `DockingInputHandler.handleMouseMove()`가 정기적으로 호출되는지 확인
3. 마우스가 타이틀 바 위에 있는지 확인 (패널 콘텐츠 위에서는 드래그 안 됨)

### 리사이징이 작동하지 않음
1. 마우스가 패널의 모서리 5px 범위 내에 있는지 확인
2. 리사이징 엣지가 올바르게 감지되었는지 확인
3. 최소 크기 제약이 있는지 확인 (150x120)

## 관련 클래스

- `DockablePanel`: 도킹 가능한 패널 (패널 타입, 위치, 크기 관리)
- `TabManager`: 탭 관리자 (패널 내 탭 관리)
- `ResizeEdge`: 리사이징 엣지 열거형 (8방향)
- `GuiLayoutConstants`: 레이아웃 상수 (패널 너비, 높이 등)
- `UIThemeManager`: 테마 관리 (색상 설정)

## 참고

- [RENDERING_CLIPPING_GUIDE.md](RENDERING_CLIPPING_GUIDE.md): 렌더링 및 클리핑 영역 관리
- [PANEL_RESIZING_AND_SCROLL_GUIDE.md](PANEL_RESIZING_AND_SCROLL_GUIDE.md): 패널 리사이징 및 스크롤 동작
- [RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md](RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md): 우측 바 레이아웃 및 영속성 관리

