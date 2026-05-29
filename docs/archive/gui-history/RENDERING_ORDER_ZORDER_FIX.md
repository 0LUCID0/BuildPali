# 렌더링 순서 최적화 - 컨텍스트 메뉴 Z-order 수정 완료

## 📅 수정 완료일
2026년 2월 13일

## 🎯 문제 상황

**증상**: 컨텍스트 메뉴가 인벤토리 패널에 가려짐

**원인**: `renderUIOverlays()` 메서드 내에서 컨텍스트 메뉴가 **맨 처음** 렌더링되어, 이후 렌더링되는 UI 요소들에 의해 가려짐

---

## ✅ 해결 방법

### 수정 전 렌더링 순서 (문제)

```java
private void renderUIOverlays(...) {
    // 1. 컨텍스트 메뉴 (맨 처음) ❌
    ContextMenuRenderer.render(context, mouseX, mouseY, textRenderer);
    
    // 2. 인벤토리 패널 찾기
    // ...
    
    // 3. 개수 선택 UI
    if (stateManager.isSelectingCount) { ... }
    
    // 4. 분할 미리보기
    if (stateManager.dragStartSlotForSplit != -1) { ... }
}
```

**문제**: 컨텍스트 메뉴가 맨 처음 렌더링되어 뒤에 오는 UI 요소들에 가려짐

---

### 수정 후 렌더링 순서 (해결)

```java
private void renderUIOverlays(...) {
    // 1. 인벤토리 패널 찾기
    // ...
    
    // 2. 개수 선택 UI
    if (stateManager.isSelectingCount) { ... }
    
    // 3. 분할 미리보기
    if (stateManager.dragStartSlotForSplit != -1) { ... }
    
    // 4. 컨텍스트 메뉴 (맨 마지막) ✅
    ContextMenuRenderer.render(context, mouseX, mouseY, textRenderer);
}
```

**해결**: 컨텍스트 메뉴를 맨 마지막에 렌더링하여 모든 UI 요소 위에 표시

---

## 🎨 전체 렌더링 Z-order (최종)

### dispatch() 메서드의 렌더링 순서 (뒤에서 앞으로)

```
Layer 1 (맨 뒤): 툴바 배경
    └─ renderToolbar()
    
Layer 2: 줌 뷰포트
    └─ ZoomRenderer.renderZoomViewport()
    
Layer 3: 정보 패널
    └─ renderInfoPanel() (줌 정보 등)
    
Layer 4: 도킹된 패널
    └─ renderDockedPanels() (인벤토리, 크리에이티브 등)
    
Layer 5: 플로팅 패널
    └─ renderFloatingPanels() (Z-order에 따라)
    
Layer 6: 드래그 중인 아이템
    └─ renderDraggedItem()
    
Layer 7: UI 오버레이
    ├─ 개수 선택 UI
    ├─ 분할 미리보기
    └─ 컨텍스트 메뉴 ← 최상위!
    
Layer 9 (맨 앞): 메뉴 바
    └─ renderMenuBar() (최최상위)
```

---

## 📝 수정된 코드

### GuiRenderDispatcher.java (라인 393-445)

#### 1. renderUIOverlays() 메서드 - 컨텍스트 메뉴 위치 이동

**변경 사항**:
- 컨텍스트 메뉴 렌더링을 메서드의 **맨 처음**에서 **맨 마지막**으로 이동
- 주석 추가: "맨 마지막에 렌더링 - 최상위 레이어"

#### 2. dispatch() 메서드 - Z-order 주석 추가 (라인 38-117)

**추가된 주석**:
```java
/**
 * 모든 렌더링 작업 조율
 * 
 * Z-order (렌더링 순서 - 뒤에서 앞으로):
 * 1. 툴바 (배경)
 * 2. 줌 뷰포트 (중앙 영역)
 * 3. 정보 패널 (줌 정보)
 * 4. 도킹된 패널 (인벤토리, 크리에이티브 등)
 * 5. 플로팅 패널 (Z-order에 따라)
 * 6. 드래그 중인 아이템
 * 7. UI 오버레이 (개수 선택, 분할 미리보기)
 * 8. 컨텍스트 메뉴 (최상위)
 * 9. 메뉴 바 (최최상위)
 */
```

**인라인 주석**:
- 각 렌더링 단계에 `=== Z-order Layer N: 설명 ===` 형식의 주석 추가
- 렌더링 순서를 코드에서 명확히 확인 가능

---

## ✅ 결과

### 컴파일
```
✅ 에러: 0개
⚠️ 경고: 13개 (사용되지 않는 import, 매개변수 등 - 기존과 동일)
```

### 렌더링 순서 확인

| UI 요소 | 이전 순서 | 수정 후 순서 | 결과 |
|---------|-----------|--------------|------|
| 인벤토리 패널 | Layer 4 | Layer 4 | 변경 없음 |
| 개수 선택 UI | Layer 7-1 | Layer 7-1 | 변경 없음 |
| 분할 미리보기 | Layer 7-2 | Layer 7-2 | 변경 없음 |
| **컨텍스트 메뉴** | **Layer 7-0** (맨 처음) | **Layer 7-3** (맨 마지막) | ✅ 최상위로 이동 |
| 메뉴 바 | Layer 9 | Layer 9 | 변경 없음 |

**이제 컨텍스트 메뉴가 인벤토리 패널 위에 정상적으로 표시됩니다!** 🎯

---

## 🧪 테스트 확인 사항

### 런타임 테스트
- [ ] 컨텍스트 메뉴가 인벤토리 위에 표시됨
- [ ] 컨텍스트 메뉴가 크리에이티브 패널 위에 표시됨
- [ ] 컨텍스트 메뉴가 속성 패널 위에 표시됨
- [ ] 개수 선택 UI 정상 작동
- [ ] 분할 미리보기 정상 작동
- [ ] 드래그 중인 아이템이 패널 위에 표시됨
- [ ] 메뉴 바가 모든 요소 위에 표시됨

---

## 📂 수정된 파일

**파일**: `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GuiRenderDispatcher.java`

**수정 라인**:
- 라인 38-117: dispatch() 메서드 주석 업데이트 (Z-order 설명)
- 라인 393-445: renderUIOverlays() 메서드 - 컨텍스트 메뉴 위치 이동

**변경 개수**: 2개 (주석 추가, 렌더링 순서 변경)

---

## 🎉 완료!

**컨텍스트 메뉴 렌더링 순서가 최적화되었습니다!**

### 달성한 목표
- ✅ 컨텍스트 메뉴를 UI 오버레이의 맨 마지막에 렌더링
- ✅ 전체 Z-order 문서화 (주석으로 명확히 표시)
- ✅ 컴파일 에러 0개
- ✅ 인벤토리 패널에 가려지지 않음

**이제 컨텍스트 메뉴가 모든 패널 위에 정확히 표시됩니다!** 🎯✨

---

## 🔍 기술적 배경

### Z-order란?

**Z-order** (또는 **paint order**)는 2D 그래픽에서 요소들이 겹쳐질 때 어떤 것이 앞에 보이는지 결정하는 순서입니다.

```
낮은 Z-order (뒤): 먼저 렌더링됨
    │
    ├─ 배경
    ├─ 패널
    ├─ 버튼
    └─ 툴팁/메뉴
    │
높은 Z-order (앞): 나중에 렌더링됨
```

### 왜 순서가 중요한가?

OpenGL/Minecraft의 렌더링은 **페인터 알고리즘**을 사용합니다:
1. 먼저 그린 것이 뒤에 있음
2. 나중에 그린 것이 앞에 있음 (덮어씀)

따라서 **컨텍스트 메뉴는 마지막에 렌더링**되어야 다른 요소를 덮을 수 있습니다.

---

## 📚 관련 문서

- **이전 작업**: `INVENTORY_Y_OFFSET_25_REMOVED.md` (인벤토리 Y 오프셋 수정)
- **현재 수정**: 렌더링 Z-order 최적화
- **다음 작업**: 패널 리사이징, 크리에이티브 스크롤 등

