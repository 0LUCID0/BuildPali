# 빌드빨리 (BuildPali) 로드맵

방향과 순서만 적습니다. 기능 구현·검증 현황은 [FEATURES](FEATURES.md)와 [명세 상태](spec/STATUS.md)가 원본이며, 완료된 사용자 변화는 [CHANGELOG](CHANGELOG.md)에 있습니다. 이 문서는 **아직 남은 방향과 순서**만 유지합니다.

## 목표

WorldEdit + Axiom 수준의 편집기이면서, **AI가 쓰기 좋은 환경**입니다. AI 쪽 기준은 보안이 중요한 환경입니다. 로컬 모델만으로도 돌아가야 하고, 고성능 원격 모델을 붙여도 같은 보안 수준을 지켜야 합니다.

## 남은 방향

### 1. 평가 세트 확장과 BP 전용 파인튜닝 (`ml/`)
[MCP 서버](guides/ai/MCP_SERVER_DESIGN.md)의 `McpTraceRecorder`로 쌓인 로컬 기록과 골든 평가 세트를 확장하고, 작은 오픈 가중치 모델을 학습시켜 로컬 환경에서도 고성능 모델에 가까운 품질을 내는 것을 목표로 합니다. 승인된 작업은 좋은 예시로, undo된 작업은 나쁜 예시로 씁니다.
- 원격 모델의 출력을 학습에 쓰기 전에 그 모델의 이용 약관을 확인합니다.
- 기반 모델은 시작하는 시점에 고릅니다.

### 2. 에디터 화면 구조·명세 마무리
[GUI 화면 명세](guides/gui-development/GUI_SCREEN_SPEC.md) 기준의 고정 도크·빠른 줄·시점 탭 구조와 구 owo 시절 명세 서술을 마무리하고, [명세 상태](spec/STATUS.md)의 수동 확인 항목(`specConfirm`)을 정리합니다.

### 3. 오브젝트 분류기
스캔한 블록 덩어리를 나무 한 그루, 집 한 채, 길 하나 같은 오브젝트로 나누고 종류를 붙입니다. 정답이 정해진 일(땅 분리, 나무 나누기, 규칙 분류)은 `core`에서 AI 없이 하고, 해석이 필요한 일(이름·설명, 부분 나누기, 다시 분류)은 `ai` 모듈이 덧붙입니다. 평가 세트를 먼저 만들고 규칙을 그 수치로 다듬습니다. 계획: [오브젝트 분류기 계획](guides/OBJECT_CLASSIFIER_DESIGN.md).

### 4. 다버전·다로더
MC 버전과 로더(Forge 포함)는 BP가 확장할 때 함께 진행합니다. SulfurFrame의 다로더 지원도 이때 같이 합니다.

### 5. 품질 기반 (남은 항목)
- [헤드리스 하네스 CI 워크플로](../.github/workflows/harness.yml)와 [리포트 검증 스크립트](../scripts/verify-editor-test-report.py) 첫 GitHub Actions 러너 실기동 검증 및 `ui.every_panel_and_modal_opens`·`world.*` 계열 확장.

### 6. 인게임 서버 툴용 수정키(Ctrl/Alt) 패킷 확장 (선택)
선택·도구 바인딩 및 클라이언트 GUI/스컬프트 수정키 일관성(1~5단계)은 반영되었으며, 인게임 손 아이템 툴까지 `Ctrl`/`Alt` 조합을 확장하려면 클라이언트→서버 입력 보조 패킷 설계가 추가로 필요합니다.

### 7. 키워드 일관성 · 아이콘 1:1 매핑 · Textless UI 정리
- **확정 원칙**:
  - **미출시 브레이킹 일괄 통일 (내부 하위 호환 없음)**: 내부 도구 ID·패킷/API 문자열 토큰·브러시 ID·설정 스키마 폴백·고아/레거시 키는 호환 심 없이 표준명으로 한 번에 정리합니다. 단, UX 검색 동의어(`PaletteCatalog`의 `box`/`cuboid`/`magic`/`fuzzy`/`sub`/`erosion` 등)와 제품 목표의 외부 호환(`.schem`/`.litematic`/`.nbt`, `we_compat`)만 유지합니다.
  - **개념 SSOT (CLI 표준 영어 키워드 기준)**: CLI 표준 키워드(`selection wand mode cuboid|sphere|cylinder|ellipsoid|chunk`, `selection fuzzy`, `selection union|subtract|intersect`, `terrain brush erode` 등)를 내부·API·GUI 공통 표준명으로 두고 한글 용어집과 1:1 정렬합니다. 확정 표준 ID는 `box_select` → `region_select`, 선택 결합 `new`/`union`/`subtract`/`intersect`(`add`/`sub` 대체), 침식 브러시 동사형 `erode`(`erosion` 대체)입니다.
  - **내부 표준명 vs 좁은 UI 잘림 방지 분리**: 내부 ID·토큰·CLI는 풀네임 표준명을 쓰되, 좁은 버튼·칩·세로 도크는 글자 잘림 방지를 위해 아이콘 전용(Textless) 우선 또는 짧은 i18n 라벨(`New`/`Add`/`Sub`/`Int`, `새로`/`합`/`차`/`교`, 필요 시 `*.short`)을 허용하고 풀네임·단축키·표준 `/bp` 명령은 호버 툴팁과 커맨드 팔레트에 표기합니다.
  - **`region_select` 동적 연동**: 내부 ID는 `region_select`로 통일하되, 표시명과 아이콘은 현재 선택 형태(`cuboid`/`sphere`/`cylinder`/`ellipsoid`/`chunk`)에 맞게 동적으로 연동합니다(`selection_box`/`sphere`/`cylinder`/`ellipsoid`/`chunk`).
  - **3단 표시 밀도**: `아이콘 전용(Textless)` / `아이콘+라벨` / `키워드·명령 병기` 3단 옵션을 제공하고, 기본값은 아이콘 중심 + 표준 호버 툴팁(`[이름 · 단축키 · /bp 키워드]`)으로 둡니다.
- **실행 순서**:
  1. **1단계 — 표준 ID·토큰·키워드·힌트 브레이킹 통일**: `box_select` → `region_select`, 선택 결합 `add`/`sub` → `union`/`subtract`(`new`/`union`/`subtract`/`intersect`), 침식 `erosion` → `erode`를 전 모듈에서 호환 분기 없이 일괄 통일하고, [`PaletteCatalog`](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/palette/PaletteCatalog.java) 대소문자 불일치 수정·`EditorScreenId` 별칭/UX 동의어·`QuickToolRegistry` 12종·개별 선택 도구 5종 등록·고아 키/구 폴백 삭제, [`LeftToolCatalog`](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/tool/LeftToolCatalog.java) 잘못된 `commandHint` 수정 + `commandHint` 실명령 트리 계약 테스트를 추가합니다.
  2. **2단계 — 아이콘 1:1 매핑 및 중복 해소**: [`GuiIconResources`](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/GuiIconResources.java) 기존 전용 아이콘을 활용해 개념당 고유 아이콘 1:1 배정(`marquee` 3중 중복 해소, `plus`/`minus` 대신 `union`/`subtract`, 반경 슬라이더 `ruler` → `action_radius`), `region_select` 형태 연동 동적 아이콘 적용
  3. **3단계 — Textless 표시 밀도 확장**: [`ImGuiToolsetLauncher`](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiToolsetLauncher.java)·[`ImGuiToolOptionsPanel`](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels/ImGuiToolOptionsPanel.java)(세로 도크 포함) 및 주요 패널에 3단 표시 밀도 옵션(좁은 영역 짧은 라벨 포함)과 표준 호버 툴팁 규격 적용
