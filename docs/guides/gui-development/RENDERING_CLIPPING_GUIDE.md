# 탭/패널 렌더링 및 이벤트 처리 개선

## 📋 개요

탭과 패널이 올바른 경계 내에서만 렌더링되고, 클릭 이벤트가 패널의 실제 위치를 기반으로 작동하도록 개선했습니다.

## 🎯 목표

1. **렌더링 격리**: 각 탭/패널이 자신의 영역 밖으로 그래픽이 넘치지 않도록 함
2. **이벤트 정확성**: 패널 위치가 바뀌어도 클릭 이벤트가 올바른 위치에서 작동
3. **레이어 순서**: 상위 탭/패널이 하위 탭/패널을 가리도록 함

## ✅ 구현된 변경사항

### 1. DockablePanel - Scissor 적용

**파일**: `DockablePanel.java`

**변경 내용**:
- `render()` 메서드에 `enableScissor()` / `disableScissor()` 추가
- 패널의 렌더링 영역을 `(x, y, x+width, y+height)`로 제한
- try-finally 블록으로 안전한 scissor 해제 보장

```java
public void render(DrawContext context, ...) {
    // 위치 계산
    // ...
    
    // ========== SCISSOR 적용 ==========
    context.enableScissor(x, y, x + width, y + height);
    
    try {
        // 배경 렌더링
        // 콘텐츠 렌더링
        // ...
    } finally {
        // ========== SCISSOR 해제 ==========
        context.disableScissor();
    }
}
```

**효과**:
- 패널 내부 콘텐츠가 패널 경계 밖으로 그려지지 않음
- 텍스트, 아이템, 그래픽이 모두 클리핑됨
- 겹쳐진 패널에서 상위 패널이 제대로 보임

### 2. TabManager - 탭 바 Scissor 적용

**파일**: `TabManager.java`

**변경 내용**:
- `renderTabs()` 메서드에 `enableScissor()` / `disableScissor()` 추가
- 탭 바 영역을 `(x, y, x+maxWidth, y+tabHeight)`로 제한
- try-finally 블록으로 안전한 scissor 해제 보장

```java
public void renderTabs(DrawContext context, int x, int y, int maxWidth, ...) {
    // ========== SCISSOR 적용 ==========
    context.enableScissor(x, y, x + maxWidth, y + tabHeight);
    
    try {
        // 탭 바 배경
        // 탭 렌더링
        // 텍스트, 닫기 버튼 등
        // ...
    } finally {
        // ========== SCISSOR 해제 ==========
        context.disableScissor();
    }
}
```

**효과**:
- 탭 바가 지정된 높이(26px) 밖으로 그려지지 않음
- 긴 탭 이름이 잘림
- 탭 간 구분선이 올바르게 표시됨

### 3. 클릭 이벤트 - 패널 위치 기반

**기존 구현 확인**:
모든 클릭 처리 메서드가 이미 패널의 실제 위치(`x`, `y`)를 사용하고 있음을 확인했습니다.

**주요 메서드**:

1. **getClickedSlot()** - 슬롯 클릭 감지
   ```java
   public int getClickedSlot(double mouseX, double mouseY) {
       // 패널 영역 확인
       if (mouseX < x || mouseX >= x + width || 
           mouseY < y || mouseY >= y + height) {
           return -1;
       }
       
       int contentX = x + 5;  // 패널 위치 기준
       int contentStartY = y + 5;
       // ... 슬롯 위치 계산
   }
   ```

2. **handlePropertiesClick()** - 속성 패널 클릭
   ```java
   public boolean handlePropertiesClick(double mouseX, double mouseY) {
       int contentX = x + 5;  // 패널 위치 기준
       int contentStartY = y + 5;
       // ... 버튼 위치 계산
   }
   ```

3. **isMouseOver()** - 마우스 오버 감지
   ```java
   public boolean isMouseOver(double mouseX, double mouseY) {
       return mouseX >= x && mouseX < x + width && 
              mouseY >= y && mouseY < y + height;
   }
   ```

4. **getResizeEdge()** - 리사이즈 엣지 감지
   ```java
   public ResizeEdge getResizeEdge(double mouseX, double mouseY) {
       boolean onLeft = mouseX >= x - RESIZE_EDGE_SIZE && 
                       mouseX <= x + RESIZE_EDGE_SIZE;
       // ... 패널 위치 기준으로 엣지 계산
   }
   ```

**효과**:
- 패널이 이동해도 클릭 이벤트가 정확하게 작동
- 플로팅 패널, 도킹 패널 모두 일관된 동작
- 슬롯, 버튼, 스크롤 등 모든 UI 요소가 올바른 위치에서 반응

### 4. MouseClickHandler - 탭 클릭 위치 전달

**파일**: `MouseClickHandler.java`

**기존 구현 확인**:
탭 클릭 처리 시 정확한 탭 바 위치를 전달하고 있음을 확인했습니다.

```java
// 좌측 탭
leftTabManager.handleTabClick(mouseX, mouseY, 
    0,              // x: 화면 왼쪽
    TOOLBAR_HEIGHT, // y: 툴바 아래
    LEFT_PANEL_WIDTH);

// 우측 탭
rightTabManager.handleTabClick(mouseX, mouseY,
    rightTabX,      // x: 화면 오른쪽
    panelStartY,    // y: 탭 바 시작 위치
    RIGHT_PANEL_WIDTH);

// 분할 패널 탭들
leftTopTabManager.handleTabClick(mouseX, mouseY, 0, leftTopTabY, LEFT_PANEL_WIDTH);
leftBottomTabManager.handleTabClick(mouseX, mouseY, 0, bottomTabY, LEFT_PANEL_WIDTH);
```

**효과**:
- 모든 탭 매니저가 정확한 위치 정보를 받음
- 분할 패널 모드에서도 정확한 탭 클릭 감지
- 드래그 앤 드롭이 올바른 위치에서 시작

## 🔧 기술적 세부사항

### Scissor Test (시저 테스트)

**개념**:
- OpenGL의 scissor test를 사용하여 지정된 사각형 영역 밖의 픽셀을 버림
- GPU 레벨에서 클리핑이 발생하여 성능 영향 최소화

**Minecraft DrawContext API**:
```java
context.enableScissor(x1, y1, x2, y2);  // 렌더링 영역 제한
// ... 렌더링 코드 ...
context.disableScissor();  // 제한 해제
```

**주의사항**:
- 반드시 `enableScissor()`와 `disableScissor()`를 쌍으로 호출
- try-finally 블록 사용으로 예외 발생 시에도 해제 보장
- 중첩된 scissor는 지원되지 않음 (마지막 호출이 우선)

### 좌표 시스템

**화면 좌표**:
- 원점: 화면 왼쪽 위 (0, 0)
- X축: 오른쪽으로 증가
- Y축: 아래로 증가

**패널 좌표**:
- `x`, `y`: 패널 왼쪽 위 모서리의 화면 좌표
- `width`, `height`: 패널 크기
- 패널 내부 좌표 = 화면 좌표 - 패널 오프셋

**변환 예시**:
```java
// 화면 좌표 -> 패널 내부 좌표
int localX = (int)(mouseX - panel.x);
int localY = (int)(mouseY - panel.y);

// 패널 내부 좌표 -> 화면 좌표
int screenX = panel.x + localX;
int screenY = panel.y + localY;
```

## 📊 테스트 시나리오

### 시나리오 1: 겹쳐진 패널 렌더링
- **설정**: 플로팅 패널을 도킹된 패널 위로 이동
- **예상 결과**: 플로팅 패널이 완전히 보이고, 아래 패널의 콘텐츠가 침범하지 않음
- **확인 방법**: 패널 경계를 육안으로 확인

### 시나리오 2: 패널 이동 후 클릭
- **설정**: 인벤토리 패널을 다른 위치로 이동
- **예상 결과**: 슬롯 클릭이 여전히 정확하게 작동
- **확인 방법**: 각 슬롯을 클릭하여 아이템 선택

### 시나리오 3: 분할 패널 탭 클릭
- **설정**: 좌측 패널을 상하로 분할
- **예상 결과**: 상단/하단 탭을 각각 클릭 가능
- **확인 방법**: 각 탭 바를 클릭하여 탭 전환

### 시나리오 4: 긴 텍스트 클리핑
- **설정**: 매우 긴 이름의 탭 생성
- **예상 결과**: 텍스트가 탭 영역 밖으로 나가지 않음
- **확인 방법**: 탭 이름이 "..."로 잘리는지 확인

### 시나리오 5: 속성 패널 버튼 클릭
- **설정**: 속성 패널을 플로팅 모드로 이동
- **예상 결과**: "적용" 버튼이 여전히 작동
- **확인 방법**: 버튼 클릭 후 아이템 속성 변경 확인

## 🎨 시각적 효과

### Before (개선 전)
```
┌─────────────┐
│  탭 A  탭 B │  ← 탭 바
├─────────────┤
│ 텍스트가 나가│  ← 텍스트가 경계 밖으로
│ 버림→→→→→  │
│             │
└─────────────┘
```

### After (개선 후)
```
┌─────────────┐
│  탭 A  탭 B │  ← 탭 바
├─────────────┤
│ 텍스트가 잘림│  ← 텍스트 클리핑
│             │
│             │
└─────────────┘
```

## 🔍 디버깅 팁

### Scissor 미작동 시
1. `enableScissor()`와 `disableScissor()` 쌍 확인
2. 좌표 순서 확인 (x1 < x2, y1 < y2)
3. 화면 좌표계 사용 확인 (패널 로컬 좌표가 아님)

### 클릭 이벤트 미작동 시
1. 패널 위치(`x`, `y`) 업데이트 확인
2. 마우스 좌표가 화면 좌표인지 확인
3. `isMouseOver()` 메서드로 영역 확인

### 렌더링 오류 시
1. try-finally 블록 확인
2. 예외 발생 시 scissor 해제 여부 확인
3. 중첩된 scissor 호출 확인

## 📝 변경 파일 목록

1. `DockablePanel.java` - 패널 렌더링 scissor 추가
2. `TabManager.java` - 탭 바 렌더링 scissor 추가
3. 이 문서 (`RENDERING_CLIPPING_GUIDE.md`)

## 🚀 향후 개선 사항

- [ ] 중첩된 scissor 지원 (스택 기반)
- [ ] 디버그 모드에서 scissor 영역 시각화
- [ ] 성능 프로파일링 도구 추가
- [ ] 자동 테스트 스크립트 작성

---

**작성일**: 2026-02-12  
**버전**: 1.0  
**작성자**: BuildPali Team

