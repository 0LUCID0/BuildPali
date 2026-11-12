#  빌드빨리 (BuildPali) 구조 안내

> 최종 업데이트: 2026-11-11  
> 명칭 안내: 한글 공식 명칭은 **"빌드빨리"**이며, 영문 명칭 **`BuildPali`**는 발음 편의를 위해 '빨리'를 `Pali`로 의역한 표기입니다.  
> 원칙: **계약은 `api`**, **순수 로직은 `*/logic`**, **MC 런타임 통합은 `*/mod-*`**  
> 설계 표준: **SOLID 원칙 준수**, **단일 책임 원칙(SRP)**, **고응집/저결합(High Cohesion / Low Coupling)**, **변경 이유 단위로 분리 (줄 수는 점검 신호, 상한 아님 — 아래 규칙 4)**

이 문서는 모듈과 패키지의 경계를 다룹니다. 실행 중에 편집 하나가 어떤 순서로, 어느 스레드에서 처리되는지는 [런타임 구조](guides/ARCHITECTURE_RUNTIME.md)를, 다른 모드와 부딪히는 지점은 [모드 호환성](guides/MOD_COMPATIBILITY.md)을, 실제로 버그를 냈던 규칙은 [개발자 함정 모음](guides/DEVELOPER_PITFALLS.md)을 보세요.

---

## 루트 모듈 맵

```text
buildpali/
├── api/      # 공통 API 계약 (플랫폼 비종속, Java 8 타겟)
├── core/     # 편집 엔진 (logic: 순수 연산 / mod-fabric: MC 런타임 통합)
├── gui/      # 클라이언트 에디터 GUI (owo-lib 기반 Dockable IDE 화면)
├── terrain/  # 지형/노이즈 생성 (logic: 침식/노이즈 / mod-fabric: 런타임 제너레이터)
├── 3dio/     # 설계도 형식 (.schem/.schematic/.litematic; core의 기본 형식 .nbt 말고)
├── ai/       # AI 플래너 및 LLM 연동 (logic: 파이프라인 / mod-fabric: 게임 내 빌드 실행기)
├── ml/       # 오프라인 학습 파이프라인 (Python/PyTorch)
├── docs/     # 아키텍처 및 사용자/개발자 가이드
└── tools/    # 빌드/검증 스크립트
```

---

## Gradle 모듈 의존성 레이어 (`settings.gradle.kts`)

순서는 api → core → gui → terrain → 3dio → ai입니다. 여러 모듈을 나열하거나 함께 빌드·실행하는 곳(`settings.gradle.kts`, 루트 `build.gradle.kts`의 `moduleOrder`, 문서)은 모두 이 순서를 따릅니다.

```text
                         ┌────────────────┐
                         │     :api       │ (Java 8, 플랫폼 독립 인터페이스)
                         └───────┬────────┘
                                 │
       ┌───────────────┬─────────┴─────┬───────────────┬───────────────┐
       ▼               ▼               ▼               ▼               ▼
┌─────────────┐ ┌─────────────┐ ┌──────────────┐ ┌─────────────┐ ┌─────────────┐
│ :core:logic │ │ :gui:common │ │:terrain:logic│ │ :3dio:logic │ │  :ai:logic  │ (순수 로직)
└──────┬──────┘ └──────┬──────┘ └──────┬───────┘ └──────┬──────┘ └──────┬──────┘
       ▼               ▼               ▼                ▼               ▼
┌─────────────┐ ┌─────────────┐ ┌──────────────┐ ┌─────────────┐ ┌─────────────┐
│:core:mod-fab│ │:gui:mod-fab │ │:terrain:mod- │ │:3dio:mod-fab│ │ :ai:mod-fab │ (MC 1.21.1 패브릭 모드)
└─────────────┘ └─────────────┘ └──────────────┘ └─────────────┘ └─────────────┘
```

- 모든 패브릭 모드는 core 모드 위에서 돌고 `:core:logic`을 씁니다. gui는 owo-lib 기반 클라이언트 편집기입니다.
- 모든 순수 로직 모듈(`:core:logic`, `:terrain:logic`, `:3dio:logic`, `:ai:logic`)은 **오직 `:api`에만 의존**합니다. 모듈 간 공유되는 계약·3D 지오메트리(`dev.buildpali.api.geometry`)·노이즈(`dev.buildpali.api.terrain.noise`)·절차적 지형(`dev.buildpali.api.terrain.gen`)·브러시 계약(`dev.buildpali.api.terrain.brush.TerrainBrush`)은 모두 `:api`에 위치합니다.

### 아키텍처 규칙

1. **플랫폼 독립성**: `api`, `*/logic`는 Minecraft/Fabric/Forge 클래스에 절대 의존하지 않으며, 구버전 호환성을 위해 **Java 8**을 타겟팅합니다.
2. **단방향 의존성**: `core`는 상위 기능 모듈(`gui`, `terrain`, `3dio`, `ai`)에 역의존하지 않습니다.
3. **디렉터리-패키지 100% 일치**: 모든 `.java` 파일의 `package` 선언은 실제 파일시스템 디렉터리 경로와 엄격히 일치하며, 모든 패키지는 표준 `package-info.java`를 보유합니다.
4. **SRP와 파일 크기**: 클래스는 **변경 이유가 둘 이상일 때** 나눕니다. 줄 수는 그 신호일 뿐 기준이 아닙니다.
   - **점검 신호**: 보통 100~300줄. 400~500줄을 넘으면 변경 이유가 섞였는지 다시 봅니다. 1,000줄 이상은 거의 항상 분리 대상입니다.
   - **나누지 않는 경우**: 응집된 알고리즘(메시 변형, 청크 기록 등)은 500~700줄이어도 한 파일에 둡니다 — 쪼개면 흐름을 따라가려고 여러 파일을 오가야 합니다. 데이터에 가까운 파일(명령 표, help 페이지 등록, 테스트 케이스 목록)은 길어도 되지만 도메인별로 여러 파일에 나눕니다.
   - **전달만 하는 계층 금지**: 메서드 대부분이 다른 객체로 한 줄 위임만 하는 클래스는 만들지 않습니다(2026-09 모달 코디네이터가 4단 전달이었다가 2단으로 정리됨). 호출하는 쪽이 실제 소유자를 바로 부르게 합니다.
   - **점검 질문**: 이 클래스를 한 문장으로 설명할 수 있는가? 기능 하나를 따라가려면 파일을 몇 개 열어야 하는가?
   - **분리 후 확인**: 동작이 바뀌지 않았는지 인게임 하네스 전체 실행 결과를 전후로 비교하고, 하네스가 private 필드를 리플렉션으로 읽던 곳은 공개 getter로 바꿉니다(분리로 필드가 옮겨가면 조용히 빈 값이 됩니다).

---

##  3단계 계층적 정보 탐색 표준 (Progressive Information Architecture)

BuildPali는 사용자, 신규 기여자, LLM이 시스템을 점진적으로 탐색할 수 있도록 3단계 계층형 정보 표준을 준수합니다:

```text
Level 1: Markdown (전체 조감도 & 도메인 경계)
  └── docs/STRUCTURE.md, 각 모듈 README.md
Level 2: Package-Info (패키지 책임, 컴포넌트 맵, 핵심 상태/메서드)
  └── 각 디렉터리의 package-info.java (Responsibilities, Key State, Key Methods)
Level 3: Class & Method Javadoc/주석 (미시적 구현 알고리즘, 계약)
  └── 개별 .java 파일 (@param, @return, @throws, 불변식, 동시성 락)
```

---

## 주요 모듈별 SRP 세부 아키텍처 및 2단계 연계

### 1. GUI 클라이언트 (`:gui:mod-fabric-1_21_1`)
- **진입 화면**: `BuildPaliOwoMainScreen` (413줄)
  - `MainScreenInputCoordinator`: 모달, 스플리터, 드롭다운, 인풋 디스패처로의 입력 라우팅 전담.
  - `MainScreenLifecycleCoordinator`: 종료 시점 복원, 탭/패널 상태 영속화, Framebuffer 해제 전담.
  - `DockSplitterHandler` & `DockNavigationCoordinator`: 좌우 독 크기 조정 및 컨텍스트 패널 네비게이션 전담.
  - `ScreenDimRenderer`: 백그라운드 딤(Dim) 및 모달 다이얼로그 오버레이 렌더링 전담.
- **입력 시스템 (`client.input`)**:
  - `GuiInputDispatcher`: 최상위 디스패처 (88줄).
  - `MouseInputRouter`: 마우스 클릭/드래그/스크롤/해제 및 카메라 제스처 전담 (450줄).
  - `KeyboardInputRouter`: 단축키, 검색창 입력 버퍼 처리 전담 (99줄).
- **에디터 상태 계층 (`client.state`)**:
  - `EditorState`: 작업 큐(Job Queue), 실행 히스토리, 싱글톤 진입점 (65줄).
  - ↳ `EditorToolState`: 브러시, 도형, 메시 변형, 바이옴, 트리 식재 도구 파라미터.
  - ↳ `EditorSelectionState`: 주 선택 영역(Pos1/Pos2), 다중 선택(Multi-Region), VoxelObject 바인딩.
  - ↳ `EditorSettingsState`: 모달 설정창 전역 상태 및 표준 기본값 복원(`resetDefaults()`).
- **패널 내용 (`client.view.panels`, `client.panel`, `client.render.creative`)**:
  - 각 패널의 내용은 `client.view.panels`의 `*PanelView`/`*ToolView`가 owo 컴포넌트로 만듭니다(`SelectionPanelView`, `BrushPanelView`, `ShapePanelView`, `MonitoringPanelView`, `WorldPanelView` 등).
  - 패널의 도구 상태는 `client.panel`의 `*PanelState`(`SelectionPanelState`, `BrushPanelState` 등)가 가집니다.
  - `EnhancedFeaturePanelRenderer`: 위젯 렌더러 분리 (`FeatureWidgetRenderer`, `FilterPanelsRenderer`, `PalettePanelsRenderer`, `InteractivePanelsRenderer`).
- **2계층 색상 관리 시스템 (`client.ui`)**:
  - **`EditorStyle` (변경 가능 테마 색상 / Mutable Theme Colors)**: 사용자가 테마 탭이나 `BPStyle1` 프리셋(`dark`, `cyber`, `minimal`, `light`) 및 개별 토큰 오버라이드로 커스터마이징할 수 있는 UI 외관 색상 (`WINDOW_BG`, `PANEL_HEADER_BG`, `SECTION_BG`, `POPUP_BG`, `PILL_BG`, `BORDER`, `SEPARATOR`, `TEXT`, `TEXT_MUTED`, `ACCENT`, `BUTTON`, `CHIP_ARMED` 등). `UIThemeManager` 또한 이 토큰들을 실시간으로 브리지합니다.
  - **`EditorFixedColors` (불변 시맨틱·도메인 색상 / Immutable Semantic & Domain Colors)**: 테마가 바뀌어도 의미가 변질되면 안 되는 고정 색상 상수 (`Semantic`: 성공/경고/위험/정보/아이콘 틴트, `Ai`: AI 및 옴니채팅 채널 배지·버블·코드박스, `Overlay3D`: X/Y/Z 기즈모 축 및 VLM 비평 심각도, `Sky`: `TimeDialRenderer`의 밤/낮/황혼 하늘 및 날씨 아이콘 시뮬레이션).

### 2. 코어 명령어 및 엔진 (`:core:mod-fabric-1_21_1`)
- **히스토리 명령어 (`command.categories.history`)**:
  - `HistoryCommands` (143줄)
  - 서브 핸들러: `HistorySnapshotHandler`, `HistoryBranchHandler`, `SelectionHistoryHandler`, `BrushHistoryHandler`, `UnifiedHistoryHandler`.
- **생성 명령어 (`command.categories.gen`)**:
  - `GenCommands` (233줄)
  - 서브 핸들러: `CurveCommandHandler`, `MeshDeformCommandHandler`, `GenExecutionHelper`.
- **클립보드 명령어 (`command.categories.clip`)**:
  - `ClipCommands` (208줄)
  - 서브 핸들러: `EntityClipboardHandler`, `NamedSlotClipboardHandler`, `ShareClipboardHandler`, `BasicClipboardActionHandler`.
- **유틸리티 명령어 (`command.executor.util`)**:
  - `UtilCommandExecutor` (204줄)
  - 서브 핸들러: `UtilEntityCleanupHandler`, `UtilBiomeHandler`, `UtilAnalysisHandler`, `UtilPlayerConfigHandler`.
- **스코어보드 진행률 (`ui.scoreboard`)**:
  - `ScoreboardProgressDisplay` (143줄)
  - 서브 핸들러: `ScoreboardProgressFormatter`, `ScoreboardOperationQueue`, `ScoreboardObjectiveRenderer`.

### 3. AI 파이프라인 (`:ai:mod-fabric-1_21_1`)
- **AI 계획 및 다단계 빌딩 (`command.handlers.plan`)**:
  - `AiPlanHandler` (192줄)
  - 서브 핸들러: `AiPlanPresentationHelper`, `AiPlanMultiStepHandler`.
- **AI 공간 앵커 및 팩토리 (`command.support`)**:
  - `AiSpatialAnchorHelper`, `AiBuildingRequestFactory`.

---

## 엔트리 포인트 & 실행 기준

- **통합 개발 클라이언트 실행**: `.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient`
- **단일 모듈 컴파일 검증**: `.\gradlew.bat compileJava compileClientJava`
- **전체 단위 테스트 실행**: `.\gradlew.bat test`
