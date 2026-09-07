# 🎨 GUI Module (`:gui:mod-fabric-1_21_1`)

BuildPali 클라이언트 에디터 화면(owo-lib 기반 AXIOM 스타일 통합 인게임 IDE) 모듈입니다.

---

## 🧭 3단계 정보 탐색 (Progressive Navigation)
- **1단계 (현재 마크다운)**: GUI 레이아웃, 독/패널/입력 흐름, 패키지 맵
- **2단계 (하위 `package-info.java`)**: 각 서브패키지 책임, 클래스 목록, 핵심 상태 변수(`Key State`) 및 주요 메서드(`Key Methods`)
- **3단계 (클래스/메서드 Javadoc)**: UI 이벤트 핸들러, 렌더링 파이프라인, 위젯 생명주기 세부 구현

---

## 🏛️ 핵심 아키텍처 및 화면 구조

- **단일 상위 스크린**: `BuildPaliOwoMainScreen` (모든 패널/스플리터/모달의 루트 컨테이너)
- **독(Dock) 레이아웃**:
  - 상단: 공통 헤더 & 도구 툴바
  - 좌측: 액티브 툴 및 모드 선택 독
  - 중앙: 인게임 뷰포트 & 복셀 오버레이
  - 우측: Inspector & 속성 설정 독 (단일 섹션 시 자동 최적화)
  - 하단: Status Bar & 미니 히스토리 타임라인

---

## 🗺️ 2단계 핵심 패키지 네비게이션 맵

| 도메인 영역 | 2단계 `package-info.java` | 주요 역할 및 컴포넌트 |
| :--- | :--- | :--- |
| **에디터 상태** | [`client.state`](mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/package-info.java) | `EditorState`, `EditorSelectionState`, `EditorToolState`, `EditorSettingsState` |
| **입력 라우팅** | [`client.input`](mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/package-info.java) | `GuiInputDispatcher`, `MouseInputRouter`, `KeyboardInputRouter` |
| **생명주기/좌표**| [`client.lifecycle`](mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/lifecycle/package-info.java) | `MainScreenLifecycleCoordinator`, 종료 시점 상태 영속화 |
| **도킹 및 네비**| [`client.docking`](mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/docking/package-info.java) | `DockSplitterHandler`, `DockNavigationCoordinator`, 독 리사이징 |
| **패널 컨텐츠** | [`client.panel`](mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/panel/package-info.java) | `DockablePanelContentRenderer`, 월드 에디터, 크리에이티브 도구 패널 |
| **위젯 렌더링** | [`client.panel.renderer.ui`](mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/panel/renderer/ui/package-info.java) | `FeatureWidgetRenderer`, `FilterPanelsRenderer`, `PalettePanelsRenderer` |
| **모달/설정** | [`client.screen.modal`](mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/modal/package-info.java) | 설정 팝업, 확인 다이얼로그, 프리셋 브라우저 |
| **뷰포트 오버레이**| [`client.render`](mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/package-info.java) | 복셀 기즈모(Gizmo), 선택 영역 박스, 클립보드 고스트 렌더러 |