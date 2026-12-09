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

### 8. 키워드 집합 · 방향과 축을 받는 범위 통일
방향·축·노이즈 종류·미로 알고리즘·나무 종류·도형 종류 같은 닫힌 낱말 목록이 명령·GUI·별칭에 따로 적혀 있습니다(`DirectionArgumentType`, `FlipDirectionArgumentType`, `AxisArgumentType`, `ShapeTransform`, `ShapeCommands`, `EditCommandExecutors`, `GeneratePanelState`, `RecipeCommandHandler` 등). 7번의 "개념 SSOT"를 낱말 목록까지 넓힙니다.
- **원칙**:
  - **원본은 core/logic의 enum 하나**: 표준 낱말(영어 CLI 키워드), 입력용 같은 뜻 낱말(줄임말), lang 키, 아이콘 ID, 동작(회전, 알고리즘 생성)을 함께 둡니다. 명령 인자·별칭 타입·도움말 선택지·GUI 드롭다운·AI 도구 스키마는 모두 이름 붙인 키워드 집합으로 이를 읽습니다. 바이옴·블록처럼 게임 레지스트리에서 오는 열린 집합은 같은 모습을 레지스트리로 구현합니다.
  - **방향 집합과 축 집합 둘만**: 방향은 `up` `down` `north` `south` `east` `west`, 줄임말 `u d n s e w`, `me`. 축은 `x` `y` `z`와 방향 낱말 전부(그 축으로 바꿈). 부호가 의미 있는 자리(옮기기·쌓기·늘이기·도형 방향)는 방향, 상관없는 자리(회전축·뒤집기·원의 법선)는 축 집합을 씁니다.
  - **좁혀야 하면 목록이 아니라 검사로**: 수평만 되는 명령(레시피의 문 등)도 같은 집합을 받고, `up`/`down`은 이유를 붙여 거절합니다.
  - **이름·표기**: 명령이 하는 일 자체가 방향이면 위치 인자 `<dir>`, 놓는 모양을 바꾸는 수식어면 옵션 `dir=`. `facing=`·`face`는 `dir=`로 바꿉니다.
  - **기본값**: 옮기는 명령(move·stack·clone·extrude·flip·selection shift/expand)은 `me`, 놓는 명령(shape·recipe·브러시 배치)은 `up`, 회전은 `y`.
  - **`me`는 한 곳에서** 6방향으로 풀고, 수평만 받는 명령은 그 수평 성분을 씁니다.
- **실행 순서**:
  1. 키워드 집합의 공통 모습과 방향·축 enum, 공용 Brigadier 인자 둘(방향, 축). 위 인자 타입들과 도형·레시피·브러시의 손으로 쓴 목록을 이것으로 바꿉니다(받는 낱말이 늘어나는 것 말고는 동작 변화 없음).
  2. 노이즈 종류·미로 알고리즘·나무 종류·도형 종류를 enum으로 옮기고 명령·GUI 쪽 목록을 없앱니다.
  3. 이름·표기·기본값 정리(`facing=` → `dir=` 등)와 CHANGELOG·명세 항목. 7번의 미출시 브레이킹 원칙대로 호환 분기 없이 바꿉니다.
  4. staticAudit: 방향·축 인자는 공용 타입만 쓰는지, 모든 키워드에 en/ko lang 키와 아이콘이 있는지(7번 2단계와 함께).
  5. 나중: 상대 방향(`forward` `back` `left` `right`)을 집합에 더해 모든 방향 명령이 한 번에 받게 하기, 값 객체의 속성(`{dir.opposite}`, `{dir.axis}`)을 별칭·사용자 함수(`FunctionValues`)에서 쓰기, 프리셋 JSON의 사용자 정의 집합.

### 9. 별칭 인자: 자유로운 순서와 넘기기
별칭은 지금 템플릿 순서대로만 채우고 타입은 그 뒤에 검사합니다(`AliasArgs`). `we_compat`은 `{args:rest=}`로 남은 단어를 넘깁니다.
- **원칙**:
  - **순서대로 먼저, 실패하면 종류로**: 지금처럼 템플릿 순서로 채워 보고, 타입이 맞지 않거나 단어가 남거나 필수 자리가 비면 그때만 단어의 종류(플래그·선택지·참거짓·숫자·글)로 다시 나눕니다. 같은 종류끼리는 순서를 지킵니다. 지금 되는 호출은 결과가 바뀌지 않고(옛 숫자 블록 ID `5` 같은 경우 포함), 실패하면 순서대로 채운 오류를 보여 줍니다. 자동완성과 사용법 줄은 템플릿 순서 그대로입니다.
  - **새 타입**: `flag`(받으면 `-h` 그대로), 선택지(8번의 키워드 집합 이름, 한 번 쓰는 목록은 인라인 `choice(a|b)`), `xyz`(숫자 세 단어 또는 `0,64,0`·`pos1` 한 단어).
  - **`{...}`**: 어느 자리도 가져가지 않은 단어를 입력 그대로 넘깁니다. 맨 `...`는 범위 `..`와 헷갈리므로 중괄호 안에 씁니다. 한 템플릿에 하나, `rest`와 함께 두지 않으며, `{...}`가 없으면 남은 단어는 지금처럼 오류입니다. 자리가 없는 템플릿은 끝에 `{...}`가 있는 것과 같습니다.
  - **`?` 표시**: 받았으면 `이름=값`, 아니면 아무것도 쓰지 않습니다(`{seed:int?}`). 대상 명령이 거절하는 옛 형태는 `{at:xyz?}`처럼 이것으로 바꿔 넘깁니다(대괄호 선택 구간은 블록 상태와 부딪혀 쓰지 않음).
  - 템플릿에 없는 이름의 `이름=값`은 지금처럼 일반 단어로 둡니다(마스크 `y=0..10`이 같은 모양).
- **실행 순서**:
  1. 자리 해석을 한 곳으로: `AliasArgs`와 `AliasParameterParser`에 따로 있는 자리 해석·타입 목록을 `AliasArgs` 하나로 모읍니다(동작 변화 없음).
  2. `{...}`, `?`, `xyz`. `we_compat`의 `{args:rest=}`를 `{...}`로 바꾸고 도형에 `{at:xyz?}`를 넣어 옛 좌표 형태를 살립니다.
  3. 종류로 채우는 보조 단계와 `flag`·선택지 타입. 지금 되는 호출이 같은 결과인지 확인하는 `AliasArgsTest`를 먼저 씁니다.
  4. 명세 항목(CMD-SYS-ALIAS-02 옆)과 사용 안내.
