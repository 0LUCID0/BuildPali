# BuildPali 도킹 구조 가이드

> 최종 업데이트: 2026-10-06 (지금 편집기 화면 기준)

편집기 화면(`BuildPaliOwoMainScreen`)의 좌우 독, 패널 탭, 독 크기 조절, 레이아웃 저장을 맡는 클래스들입니다. 화면은 owo-lib 컴포넌트로 만들고, 패널 내용은 `client.view.panels`의 뷰가 그립니다.

## 화면 구성

```text
┌──────────────────────── 상단바 (BuildPaliHeaderBar) ────────────────────────┐
│ 활동바 │ 좌측 독 (도구 패널) │      뷰포트(월드)      │ 우측 독 (패널 탭) │ 활동바 │
│        │◀─ 스플리터 ─▶       │                        │       ◀─ 스플리터 ─▶│        │
└──────────────────────── 하단바 (BuildPaliStatusBar) ────────────────────────┘
```

## 클래스

| 클래스 | 하는 일 |
|---|---|
| `screen.BuildPaliDockManager` | 좌우 독의 탭과 패널을 다시 만들고(`rebuildAllDockTabs`), 활성 탭과 맞춥니다(`syncWithActiveTabs`). 패널 내용은 `*PanelView`로 직접 붙입니다. |
| `screen.DockNavigationCoordinator` | 어느 패널이 활성인지, 왼쪽 도구 메뉴 선택(`selectLeftToolMenu`), 패널 활성화(`activateLeftPanel`, `activateRightPanel`), 상단바 문맥 문구 |
| `screen.DockSplitterHandler` | 독과 뷰포트 사이 스플리터를 끌어 독 너비를 바꾸고(`handleMouseClick/Drag/Release`), 화면 폭에 맞춰 뷰포트 너비를 다시 계산(`updateBodyLayoutWidths`) |
| `dock.DockZoneManager` | 화면 좌표가 어느 영역인지(`resolveZoneAt`), 패널 종류별 기본 독(`preferredDockFor`), 좌/우 독에 있어야 할 패널을 바로잡기(`enforceCanonicalDockAssignments`) |
| `dock.DockLayoutStore` | 탭 레이아웃을 `PanelConfig`로 저장·복원(`saveToFile`, `loadFromFile`) |
| `state.TabStateManager` | 좌우 `TabManager`(탭 목록, 활성 탭)를 가짐 |
| `panel.DockablePanel` | 패널 종류(`PanelType`)와 그 패널의 독 위치 |

## 흐름

1. **화면 열기:** `DockLayoutStore.loadFromFile`이 지난 탭 배치를 복원하고, `DockZoneManager.enforceCanonicalDockAssignments`가 좌/우에 맞지 않는 패널을 제자리로 돌립니다. 그다음 `BuildPaliDockManager.rebuildAllDockTabs`가 독을 그립니다.
2. **탭/도구 선택:** `DockNavigationCoordinator`가 활성 패널을 바꾸고, `BuildPaliDockManager.syncWithActiveTabs`가 화면을 맞춥니다.
3. **독 너비:** 마우스가 스플리터를 누르면 `DockSplitterHandler`가 드래그를 맡고, 놓으면 너비가 정해집니다.
4. **화면 닫기:** `DockLayoutStore.saveToFile`이 탭 배치를 저장합니다.

## 예전 구조에 대해

`client.docking.DockingSystem`(떠 있는 패널, 분할 독 상수, 끌어서 옮기기)이 아직 남아 있습니다. 하지만 지금 편집기는 여기에 패널을 넣지 않습니다(`addFloatingPanel`/`setDockedPanel`을 부르는 곳이 없음). 그래서 떠 있는 패널 목록은 늘 비어 있고, 떠 있는 패널 기능은 지금 화면에 없습니다. 이 구조를 설명하던 옛 문서(떠 있는 탭 가이드, 패널 크기 조절 구현 계획)는 아카이브로 옮겼다가 2026-10-08 아카이브 정리로 지웠습니다(git 기록 `871497d8`).

## 관련 문서

- [RENDERING_CLIPPING_GUIDE.md](RENDERING_CLIPPING_GUIDE.md): 렌더링과 잘라내기 영역
- [RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md](RIGHT_SIDEBAR_LAYOUT_AND_PERSISTENCE_GUIDE.md): 우측 바 배치와 저장
