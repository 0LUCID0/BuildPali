# 플로팅 탭 및 도킹 시스템 가이드

## 개요
BuildPali GUI 시스템이 완전히 유연한 도킹 및 플로팅 패널 시스템을 지원하도록 업그레이드되었습니다.

## 주요 변경사항

### 1. 도킹 모드 (DockablePanel.dockMode)
```
0 = DOCK_LEFT       // 화면 왼쪽에 자동 정렬
1 = DOCK_RIGHT      // 화면 오른쪽에 자동 정렬
2 = DOCK_FLOATING   // 자유로운 위치 (플레이어가 배치)
3 = DOCK_LEFT_TOP   // 왼쪽 위
4 = DOCK_LEFT_BOTTOM// 왼쪽 아래
5 = DOCK_RIGHT_TOP  // 오른쪽 위
6 = DOCK_RIGHT_BOTTOM// 오른쪽 아래
```

### 2. 새로운 클래스

#### DockingManager
- 패널의 위치, 크기 관리
- 도킹 영역 자동 감지
- 플로팅 패널 컬렉션 관리

```java
DockingManager dockingManager = new DockingManager();
dockingManager.addPanel("panel_id", tabManager, x, y, width, height);
dockingManager.startDrag("panel_id", mouseX, mouseY);
dockingManager.updateDrag("panel_id", mouseX, mouseY, screenWidth, screenHeight);
dockingManager.endDrag("panel_id");
```

#### FloatingTabManager
- 독립적인 탭 창 관리
- 타이틀 바 드래그
- 모서리 리사이징

```java
FloatingTabManager floating = new FloatingTabManager("panel_id", tabManager, x, y, width, height);
floating.render(context, textRenderer, mouseX, mouseY, screenWidth, screenHeight);
floating.mouseClicked(mouseX, mouseY, button);
floating.mouseDragged(mouseX, mouseY);
```

## 사용 방법

### 기존 탭 방식 (도킹된 패널)
```
메뉴 → 창 → 인벤토리  (우측에 도킹)
메뉴 → 창 → 크리에이티브 (좌측에 도킹)
```

### 새로운 플로팅 방식 (자유 배치)
```
1. 탭을 화면 모서리로 드래그하면 자동 도킹
2. 탭을 화면 중앙에서 떼어내면 플로팅 패널이 됨
3. 플로팅 패널은 자유롭게 이동 및 리사이징 가능
```

## 기술 상세

### 렌더링 순서
1. 고정 탭 매니저 (좌측, 우측) - 자동 배치
2. 플로팅 패널 - 수동 배치 (Z-order 관리)
3. 중앙 뷰포트 - 카메라 표시

### 마우스 이벤트 처리 순서
1. 플로팅 패널 클릭 확인 (Z-order 역순)
2. 탭 클릭 확인
3. 패널 콘텐츠 클릭 확인
4. 중앙 뷰포트 클릭

### 도킹 영역 감지
- 모서리 20px 이내로 드래그하면 자동 도킹
- 화면 중앙 50% 이상으로 드래그하면 도킹 해제

## 구현 상태

✅ DockingManager 구현
✅ FloatingTabManager 구현  
✅ DockablePanel 플로팅 모드 지원
⚠️ BuildPaliGuiScreen 통합 진행 중

## 다음 단계

1. BuildPaliGuiScreen에 FloatingTabManager 통합
2. 마우스 이벤트 처리 로직 수정
3. Z-order 관리 로직 구현
4. 설정 저장/복원 기능 추가

