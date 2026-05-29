# 패널 크기 최적화 및 작은 뷰포트 처리 방안

## 📅 작성일
2026년 2월 12일

## 🎯 목표

1. **여유 공간 최소화** - 불필요한 공간 제거
2. **작은 뷰포트 대응** - 패널 크기 < 뷰포트일 때 처리 전략

---

## 📐 현재 패널 크기 분석 및 최적화

### 1. 인벤토리 패널 (INVENTORY)

#### 현재 크기
```
상단 여유: 98px
핫바: 30px (제목 12 + 슬롯 18)
인벤토리: 79px (간격 9 + 제목 12 + 슬롯 58)
마네킹: 100px (여유 20 + 높이 80)
버튼: 20px
추가 여유: 23px

총 높이: 350px
총 너비: 220px
```

#### 최적화 후
```
상단 여유: 10px (98 → 10, -88px 절감) ✅
핫바: 30px (유지)
인벤토리: 70px (간격 9 → 1, -8px 절감) ✅
마네킹: 85px (여유 20 → 5, -15px 절감) ✅
버튼: 20px (유지)
하단 여유: 5px (23 → 5, -18px 절감) ✅

총 높이: 220px (350 → 220, -130px 절감) ✅
총 너비: 200px (220 → 200, -20px 절감) ✅
```

**절감**: 130px (37% 감소) 🎯

---

### 2. 크리에이티브 패널 (CREATIVE)

#### 현재 크기
```
카테고리 버튼: 150px
검색 박스: 50px
아이템 그리드: 200px
필터 체크박스: 100px
여유 공간: 300px

총 높이: 800px
총 너비: 400px
```

#### 최적화 후
```
상단 여유: 10px ✅
카테고리 버튼: 120px (150 → 120, -30px) ✅
검색 박스: 30px (50 → 30, -20px) ✅
아이템 그리드: 400px (200 → 400, 더 많은 아이템 표시) ✅
필터 체크박스: 80px (100 → 80, -20px) ✅
하단 여유: 10px (300 → 10, -290px) ✅

총 높이: 650px (800 → 650, -150px 절감) ✅
총 너비: 380px (400 → 380, -20px 절감) ✅
```

**절감**: 150px (19% 감소) 🎯

---

### 3. NBT 편집기 패널

#### 현재 크기
```
NBT 트리: 400px
여유: 100px

총 높이: 500px
총 너비: 300px
```

#### 최적화 후
```
상단 여유: 10px ✅
NBT 트리: 430px (400 → 430, 더 많은 항목) ✅
하단 여유: 10px (100 → 10, -90px) ✅

총 높이: 450px (500 → 450, -50px 절감) ✅
총 너비: 280px (300 → 280, -20px 절감) ✅
```

**절감**: 50px (10% 감소) 🎯

---

### 4. 레시피 뷰어 패널

#### 현재 크기
```
레시피 목록: 500px
여유: 100px

총 높이: 600px
총 너비: 350px
```

#### 최적화 후
```
상단 여유: 10px ✅
레시피 목록: 530px (500 → 530, 더 많은 레시피) ✅
하단 여유: 10px (100 → 10, -90px) ✅

총 높이: 550px (600 → 550, -50px 절감) ✅
총 너비: 330px (350 → 330, -20px 절감) ✅
```

**절감**: 50px (8% 감소) 🎯

---

### 5. 엔티티 관리 패널

#### 현재 크기
```
엔티티 목록: 600px
여유: 100px

총 높이: 700px
총 너비: 300px
```

#### 최적화 후
```
상단 여유: 10px ✅
엔티티 목록: 630px (600 → 630, 더 많은 엔티티) ✅
하단 여유: 10px (100 → 10, -90px) ✅

총 높이: 650px (700 → 650, -50px 절감) ✅
총 너비: 280px (300 → 280, -20px 절감) ✅
```

**절감**: 50px (7% 감소) 🎯

---

### 6. 모니터링 패널

#### 현재 크기
```
퍼포먼스 통계: 300px
여유: 100px

총 높이: 400px
총 너비: 280px
```

#### 최적화 후
```
상단 여유: 10px ✅
통계 표시: 330px (300 → 330, 더 많은 통계) ✅
하단 여유: 10px (100 → 10, -90px) ✅

총 높이: 350px (400 → 350, -50px 절감) ✅
총 너비: 260px (280 → 260, -20px 절감) ✅
```

**절감**: 50px (13% 감소) 🎯

---

## 📊 최적화 요약

### 크기 비교표

| 패널 | 이전 높이 | 최적화 높이 | 절감 | 이전 너비 | 최적화 너비 | 절감 |
|------|----------|-----------|------|----------|-----------|------|
| **인벤토리** | 350px | 220px | -130px (37%) | 220px | 200px | -20px |
| **크리에이티브** | 800px | 650px | -150px (19%) | 400px | 380px | -20px |
| **NBT 편집기** | 500px | 450px | -50px (10%) | 300px | 280px | -20px |
| **레시피 뷰어** | 600px | 550px | -50px (8%) | 350px | 330px | -20px |
| **엔티티 관리** | 700px | 650px | -50px (7%) | 300px | 280px | -20px |
| **모니터링** | 400px | 350px | -50px (13%) | 280px | 260px | -20px |
| **평균** | - | - | **-80px (16%)** | - | - | **-20px** |

**전체 절감**: 높이 평균 16%, 너비 평균 7%

---

## 🎨 뷰포트보다 패널이 작을 때 처리 방안

### 방안 1: 컨텐츠 중앙 정렬 ⭐ **추천**

```
┌─────────────────────────┐
│     상단 여백 (자동)      │
├─────────────────────────┤
│                         │
│      실제 컨텐츠         │
│   (중앙 정렬 렌더링)      │
│                         │
├─────────────────────────┤
│     하단 여백 (자동)      │
└─────────────────────────┘
```

**장점**:
- ✅ 자연스러운 UI
- ✅ 구현 간단
- ✅ 사용자 친화적

**단점**:
- ⚠️ 큰 창에서 빈 공간 발생

**구현**:
```java
private void renderCenteredContent(DrawContext context, ...) {
    int viewportHeight = height - TITLE_HEIGHT - SCROLLBAR_HEIGHT;
    int contentHeight = INVENTORY_CONTENT_HEIGHT;
    
    // 컨텐츠가 뷰포트보다 작으면 중앙 정렬
    int verticalPadding = 0;
    if (contentHeight < viewportHeight) {
        verticalPadding = (viewportHeight - contentHeight) / 2;
    }
    
    int contentY = viewportY + verticalPadding - inventoryScrollY;
    // 렌더링...
}
```

---

### 방안 2: 컨텐츠 확대 (동적 스케일링)

```
┌─────────────────────────┐
│                         │
│    확대된 컨텐츠          │
│  (뷰포트에 맞춤)          │
│                         │
│                         │
└─────────────────────────┘
```

**장점**:
- ✅ 항상 화면 꽉 참
- ✅ 큰 화면 활용도 높음

**단점**:
- ❌ 비율 왜곡 가능
- ❌ 텍스트 크기 불일치
- ❌ 구현 복잡

**구현**:
```java
private void renderScaledContent(DrawContext context, ...) {
    int viewportHeight = height - TITLE_HEIGHT - SCROLLBAR_HEIGHT;
    int contentHeight = INVENTORY_CONTENT_HEIGHT;
    
    float scale = 1.0f;
    if (contentHeight < viewportHeight) {
        scale = (float) viewportHeight / contentHeight;
    }
    
    // 스케일 적용 렌더링...
}
```

---

### 방안 3: 여백 유지 (상단 고정)

```
┌─────────────────────────┐
│      실제 컨텐츠         │
│                         │
├─────────────────────────┤
│                         │
│     빈 공간 (회색)       │
│                         │
└─────────────────────────┘
```

**장점**:
- ✅ 일관된 시작 위치
- ✅ 구현 매우 간단

**단점**:
- ⚠️ 불균형한 느낌
- ⚠️ 공간 활용도 낮음

**구현**:
```java
private void renderTopAlignedContent(DrawContext context, ...) {
    int viewportY = y + TITLE_HEIGHT;
    int contentY = viewportY - inventoryScrollY;
    
    // 그대로 렌더링 (상단 고정)
    // 하단에 빈 공간은 자연스럽게 남음
}
```

---

### 방안 4: 스크롤 비활성화 + 중앙 정렬 ⭐⭐ **최고 추천**

```
┌─────────────────────────┐
│     자동 여백            │
├─────────────────────────┤
│                         │
│   컨텐츠 (중앙)          │
│   스크롤바 없음          │
│                         │
├─────────────────────────┤
│     자동 여백            │
└─────────────────────────┘
```

**장점**:
- ✅ 자연스러운 UI
- ✅ 불필요한 스크롤바 제거
- ✅ 깔끔한 외관
- ✅ 사용자 친화적

**단점**:
- 없음!

**구현**:
```java
private void renderSmartContent(DrawContext context, ...) {
    int viewportHeight = height - TITLE_HEIGHT - SCROLLBAR_HEIGHT;
    int contentHeight = INVENTORY_CONTENT_HEIGHT;
    
    boolean needsScroll = contentHeight > viewportHeight;
    
    if (needsScroll) {
        // 일반 스크롤 렌더링
        int contentY = viewportY - inventoryScrollY;
        renderContent(context, contentY);
        renderScrollbars(context);
    } else {
        // 중앙 정렬, 스크롤바 없음
        int verticalPadding = (viewportHeight - contentHeight) / 2;
        int contentY = viewportY + verticalPadding;
        renderContent(context, contentY);
        // 스크롤바 렌더링 안 함
    }
}
```

---

## 🏆 최종 추천: 방안 4 (스크롤 비활성화 + 중앙 정렬)

### 이유

1. **자동 적응**: 뷰포트 크기에 따라 자동으로 최적 표시
2. **깔끔함**: 불필요한 스크롤바 제거
3. **사용성**: 작은 창에서도 보기 편함
4. **일관성**: 모든 패널에 동일 로직 적용 가능

---

## 💻 구현 계획

### 1단계: 최적화된 크기 상수 업데이트

```java
// DockablePanel.java

// 인벤토리 패널 (최적화)
private static final int INVENTORY_CONTENT_HEIGHT = 220;  // 350 → 220
private static final int INVENTORY_CONTENT_WIDTH = 200;   // 220 → 200

// 크리에이티브 패널 (최적화)
private static final int CREATIVE_CONTENT_HEIGHT = 650;   // 800 → 650
private static final int CREATIVE_CONTENT_WIDTH = 380;    // 400 → 380

// NBT 편집기 패널 (최적화)
private static final int NBT_EDITOR_CONTENT_HEIGHT = 450; // 500 → 450
private static final int NBT_EDITOR_CONTENT_WIDTH = 280;  // 300 → 280

// 레시피 뷰어 패널 (최적화)
private static final int RECIPE_VIEWER_CONTENT_HEIGHT = 550; // 600 → 550
private static final int RECIPE_VIEWER_CONTENT_WIDTH = 330;  // 350 → 330

// 엔티티 관리 패널 (최적화)
private static final int ENTITY_MANAGER_CONTENT_HEIGHT = 650; // 700 → 650
private static final int ENTITY_MANAGER_CONTENT_WIDTH = 280;  // 300 → 280

// 모니터링 패널 (최적화)
private static final int MONITORING_CONTENT_HEIGHT = 350; // 400 → 350
private static final int MONITORING_CONTENT_WIDTH = 260;  // 280 → 260
```

---

### 2단계: 스마트 렌더링 로직 추가

```java
/**
 * 뷰포트 크기에 따라 자동으로 중앙 정렬 또는 스크롤 적용
 */
private int getSmartContentY(int viewportY, int contentHeight, int scrollY) {
    int viewportHeight = height - ViewportRenderer.TITLE_HEIGHT - 
                        ViewportRenderer.SCROLLBAR_HEIGHT;
    
    if (contentHeight <= viewportHeight) {
        // 컨텐츠가 작으면 중앙 정렬
        int verticalPadding = (viewportHeight - contentHeight) / 2;
        return viewportY + verticalPadding;
    } else {
        // 컨텐츠가 크면 스크롤 적용
        return viewportY - scrollY;
    }
}

/**
 * 스크롤이 필요한지 확인
 */
private boolean needsVerticalScroll(int contentHeight) {
    int viewportHeight = height - ViewportRenderer.TITLE_HEIGHT - 
                        ViewportRenderer.SCROLLBAR_HEIGHT;
    return contentHeight > viewportHeight;
}

private boolean needsHorizontalScroll(int contentWidth) {
    int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
    return contentWidth > viewportWidth;
}
```

---

### 3단계: 렌더링 메서드 업데이트

```java
private void renderInventoryContent(DrawContext context, TextRenderer textRenderer) {
    int viewportY = y + ViewportRenderer.TITLE_HEIGHT;
    int viewportHeight = height - ViewportRenderer.TITLE_HEIGHT - 
                        ViewportRenderer.SCROLLBAR_HEIGHT;
    int viewportWidth = width - ViewportRenderer.SCROLLBAR_WIDTH;
    
    // 스마트 Y 좌표 계산 (중앙 정렬 또는 스크롤)
    int contentY = getSmartContentY(viewportY, INVENTORY_CONTENT_HEIGHT, inventoryScrollY);
    int contentX = x - inventoryScrollX;
    
    // 컨텐츠 렌더링
    PanelContentRenderer.renderInventoryContent(context, contentX + 15, contentY + 5, textRenderer);
    
    // 손바꾸기 버튼
    // ...
    
    // 스크롤바는 필요할 때만 렌더링
    if (needsVerticalScroll(INVENTORY_CONTENT_HEIGHT)) {
        int maxScrollY = Math.max(0, INVENTORY_CONTENT_HEIGHT - viewportHeight);
        ViewportRenderer.renderVerticalScrollbar(context, x, y, width, height, 
                                                 inventoryScrollY, maxScrollY);
    }
    
    if (needsHorizontalScroll(INVENTORY_CONTENT_WIDTH)) {
        int maxScrollX = Math.max(0, INVENTORY_CONTENT_WIDTH - viewportWidth);
        ViewportRenderer.renderHorizontalScrollbar(context, x, y, width, height, 
                                                   inventoryScrollX, maxScrollX);
    }
}
```

---

## 📋 적용 체크리스트

### 상수 업데이트
- [ ] INVENTORY_CONTENT_HEIGHT: 350 → 220
- [ ] INVENTORY_CONTENT_WIDTH: 220 → 200
- [ ] CREATIVE_CONTENT_HEIGHT: 800 → 650
- [ ] CREATIVE_CONTENT_WIDTH: 400 → 380
- [ ] NBT_EDITOR_CONTENT_HEIGHT: 500 → 450
- [ ] NBT_EDITOR_CONTENT_WIDTH: 300 → 280
- [ ] RECIPE_VIEWER_CONTENT_HEIGHT: 600 → 550
- [ ] RECIPE_VIEWER_CONTENT_WIDTH: 350 → 330
- [ ] ENTITY_MANAGER_CONTENT_HEIGHT: 700 → 650
- [ ] ENTITY_MANAGER_CONTENT_WIDTH: 300 → 280
- [ ] MONITORING_CONTENT_HEIGHT: 400 → 350
- [ ] MONITORING_CONTENT_WIDTH: 280 → 260

### 헬퍼 메서드 추가
- [ ] `getSmartContentY()` - 중앙 정렬/스크롤 자동 선택
- [ ] `needsVerticalScroll()` - 세로 스크롤 필요 여부
- [ ] `needsHorizontalScroll()` - 가로 스크롤 필요 여부

### 렌더링 메서드 업데이트
- [ ] `renderInventoryContent()` - 스마트 렌더링 적용
- [ ] `renderCreativeContent()` - 스마트 렌더링 적용
- [ ] `renderNBTEditorContent()` - 스마트 렌더링 적용
- [ ] `renderRecipeViewerContent()` - 스마트 렌더링 적용
- [ ] `renderEntityManagerContent()` - 스마트 렌더링 적용
- [ ] `renderMonitoringContent()` - 스마트 렌더링 적용

---

## 🎯 기대 효과

### 크기 절감
- **평균 높이**: 16% 감소
- **평균 너비**: 7% 감소
- **메모리**: 렌더링 영역 감소로 약간의 성능 향상

### 사용성 개선
- **작은 창**: 중앙 정렬로 보기 편함
- **큰 창**: 불필요한 스크롤바 제거
- **일관성**: 모든 패널 동일한 로직

### 코드 품질
- **유연성**: 뷰포트 크기 변화에 자동 대응
- **깔끔함**: 조건부 스크롤바 렌더링
- **확장성**: 새 패널 추가 시 동일 로직 재사용

**최적화 완료 후 더 가볍고 유연한 UI!** 🚀✨

