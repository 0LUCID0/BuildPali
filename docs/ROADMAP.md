# 빌드빨리 (BuildPali) 로드맵

방향과 순서만 적습니다. 기능 구현·검증 현황은 [FEATURES](FEATURES.md)와 [명세 상태](spec/STATUS.md)가 원본이며, 완료된 사용자 변화는 [CHANGELOG](CHANGELOG.md)에 있습니다. 이 문서는 **아직 남은 방향과 순서**만 유지합니다.

## 목표

WorldEdit + Axiom 수준의 편집기이면서, **AI가 쓰기 좋은 환경**입니다. AI 쪽 기준은 보안이 중요한 환경입니다. 로컬 모델만으로도 돌아가야 하고, 고성능 원격 모델을 붙여도 같은 보안 수준을 지켜야 합니다.

## 남은 방향

순서는 영향 범위 순입니다. 나중 항목을 다시 고치게 만드는 변경을 먼저 합니다. 품질 기반이 먼저 깔려야 이후 브레이킹 변경을 자동으로 확인할 수 있습니다. 그다음 모든 입력이 바뀌어 들어갈 표준 형태와 타입 레지스트리를 정하고, 그 축으로 명령 트리(범주·이름·경계)를 한 번에 정리한 뒤, 그 트리 위에서 인자 → 별칭 → AI 실행 계약 → GUI 순으로 쌓습니다. 명령 문법과 도구 스키마가 굳은 뒤에 학습 데이터를 모으고, 다버전 이식은 옮길 코드가 안정된 맨 끝에 합니다.

### 1. 품질 기반 (남은 항목)
- [헤드리스 하네스 CI 워크플로](../.github/workflows/harness.yml)와 [리포트 검증 스크립트](../scripts/verify-editor-test-report.py)의 첫 GitHub Actions 러너 실기동 검증(푸시 후 `workflow_dispatch`로 `contract-smoke`·`sharded-full` 각 1회). PR 스모크 목록에 `ui.every_panel_and_modal_opens`·`world.*`를, 야간 `sharded-full`에 `world-util` 묶음을 넣었고, `-PeditorTestOnly`에 없는 케이스 이름이 있으면 `HARNESS ERROR`로 실패합니다(로컬에서 27/27 통과 확인).

### 2. 표준 형태 · 타입 레지스트리 · 한 기호 한 뜻
명령 글·GUI·별칭·AI 도구 호출·계획이 같은 내부 형태로 바뀐 뒤 실행되게 하는 바탕입니다. 3번(트리)의 범주 기준, 4번(인자)·5번(별칭)의 타입, 6번(명세·검사)이 모두 이 위에 섭니다. 이것을 나중에 정하면 앞의 이름과 인자를 다시 고쳐야 합니다.
- **원칙**:
  - **표준 형태는 도메인 축으로**: 편집 하나는 "연산(대상 ∩ 조건, 내용) → 바뀐 월드 + 기록"입니다. 축은 대상(칸의 집합: 선택·`box=`·`at=`+반경·오브젝트), 조건(칸 → 참/거짓: 마스크), 내용(칸 → 블록: 블록·패턴·클립보드·생성기), 연산, 시간(기록·스냅샷), 저장(이름 붙은 블록 덩어리)입니다. 연산은 값 바꾸기(`set`·`replace`·`overlay`), 기하 변환(`move`·`copy`·`rotate`·`stack`), 형태 연산(`smooth`·`erode`·`grow`·`hollow`), 생성(`shape`·`gen`·식)네 종류이고, 빛·높이 맵·흐르는 물처럼 계산되는 층을 다시 맞추는 일(`relight`·`fix`)은 따로 둡니다. 부르는 방식(명령·도구·브러시·GUI·AI)과 실행(작업 큐·제한·권한)은 도메인이 아닙니다. 실행 엔진과 AST는 이 축으로 만들고, 명령 범주는 찾기 쉬운 모양으로 남겨 같은 코드를 타게 합니다: `near replace`는 "대상이 점+반경인 `replace`"라 `edit replace`와 인자 모양이 저절로 같아집니다.
  - **새 표면 언어 대신 표준 형태 하나**: 사람이 배울 DSL은 만들지 않습니다(`/bp` 트리가 이미 DSL이고 별칭·사용자 함수·CraftScript에 한 층을 더하면 같은 규칙을 두 곳에서 정하게 됩니다). 대신 셋을 둡니다. (1) 명세에서 JSON 스키마나 문법 파일을 생성해 로컬 모델 출력을 제한합니다(llama.cpp 문법, Ollama `format`): 문법이 틀린 명령을 만들 수 없게 되어 "로컬 모델만으로" 목표에 가장 큽니다. (2) 계획(plan) 형식: 프롬프트의 즉석 지시어 `@offset`을 정식 명령 목록 + 변수 + 기준점으로 바꾸고, 전체를 한 번에 검사 → 미리보기 → 한 번에 적용·되돌리기(`history compound`, MCP `edit.propose`/`apply`와 같은 흐름). (3) 명령 글·GUI·별칭·AI 도구 호출·계획이 같은 내부 형태(AST)로 바뀐 뒤 실행되고, 학습 데이터도 그 형태로 남깁니다.
  - **타입 레지스트리 하나**: 키워드 집합(4번), 수치·`<point>`·마스크·패턴 타입(4번), 별칭 자리 타입과 사용자 정의 타입(5번), 명세 생성(6번)이 같은 레지스트리를 읽습니다. 타입마다 받는 단어인지(`accepts`), 값으로 바꾸기(`parse`), 자동완성 후보, 부모 타입을 둡니다.
  - **한 기호 한 뜻 (`/bp` 한 줄 전체)**: 기호는 논리 연산자만 쓰고 나머지는 함수나 `이름=값`으로, 바닐라 기호(`~ ^ @ # [] {} :`)는 바닐라 뜻이 먼저입니다(`PATTERN_GRAMMAR_DESIGN`이 패턴 안에서 이미 지킴). 이를 작은 언어마다가 아니라 한 줄 전체에 적용합니다. 남은 겹침: `?`(`$이름?` 고르기와 5번 `{seed:int?}` 생략 → 고르기를 함수로), `=`(옵션·블록 상태·함수 인자·`mask=y=0..10` → 범위 비교를 함수로), `-`(플래그와 음수: 뒤가 글자면 플래그, 숫자면 음수를 해석기 한 곳에서), `@`(바닐라 선택자와 `@offset` → 기준점은 위 계획 형식으로), `^`(마스크 xor와 로컬 좌표 → xor을 함수로), `[]`(블록 상태와 `$이름[2]`), `{}`(NBT·별칭 자리·식: 규칙 명시), `#color`(`mask texture` 도움말이 "`#`는 태그만"과 어긋남). 기호 표 문서 하나, 토큰화는 해석기 한 곳, 나누는 규칙(쉼표·따옴표·`..`·괄호)도 패턴·마스크·식·`box=`·별칭 틀·블록 상태에 한 벌로 둡니다. 검사는 JUnit과 staticAudit(lang·도움말·AI 프롬프트의 예시를 정규형 해석기로 읽기).
- **실행 순서**:
  1. 도메인 축으로 된 표준 형태(AST)와, 명령 글을 그 형태로 바꾸는 해석기 한 곳(토큰화·나누는 규칙·기호 표 포함).
  2. 타입 레지스트리와 타입 계층. 지금 명령의 인자 타입을 등록만 하고 동작은 바꾸지 않습니다.
  3. GUI·별칭·AI 도구 호출이 같은 형태를 거치게 연결하고, 기호 표와 해석기를 JUnit·staticAudit로 묶습니다.

### 3. 명령 트리 정리 (범주·이름·경계)
- **명령 트리 정리 (2026-12-09 검토)**: 경계는 `edit`(선택 영역, `box=`) · `near`(한 점 둘레의 반경 안에서 기존 지형 고치기, `at=`) · `gen`(한 점에 새로 짓기, `at=`). 옛 이름은 남기지 않습니다.
  - **자리 옮기기**: 선택 영역 미로는 `edit maze`(모양은 선택을 따름), 점 기준 원·반원·사분원·사각형 미로는 `gen maze at= ...`로 나눕니다. `gen generatebiome`의 선택 영역 형태는 `edit biome set`과 겹쳐 지우고 점·반경 형태는 `near biome <biome> <radius>`로 옮깁니다. `gen recipe`(arch·pillar·spiral·wall)는 지우고(프리셋·설계도가 대신함) `object recipe repeat`은 `object repeat`으로 바꿉니다.
  - **웨이포인트 묶음**: `gen curve waypoint|list|clear|run`과 `gen surface`를 `gen path point|list|clear|line|surface`로 모읍니다.
  - **이름**: `edit lay` → `edit surface`(같은 일을 하는 브러시 `tool brush surface`와 맞춤), `history tz` → `history timezone`, `selection distr`·`history distr` → `distribution`, `selection expandvert` → `selection expand max [up|down|vertical]`(`contract`도 같은 모양), `near fixlava`·`fixwater` → `near fix water|lava|liquid`, `near fill`·`fillr` → `near fill holes <pattern> <radius> [depth=<n>|depth=bottom]`, `near butcher` → `near remove mobs`, `near removeabove`·`removebelow` → `near remove above|below`, `selection refine bbox|hull` → `selection refine box|convex`.  `world chunkinfo`·`world pregen [status|stop]` → `world chunk info`·`world chunk pregen [status|stop]`. 선택 영역에 쓰는 빛 명령은 `edit light`로 모읍니다: `edit relight` → `edit light relight`, `world removelighting` → `edit light clear`, `world setblocklight`·`setskylight <level>` → `edit light block|sky <level>`. 차원 전체를 다시 계산하는 `world relight`만 `world`에 남깁니다.
  - **연결 선택**: `selection fuzzy` → `selection connected [max] [connect=face|edge|corner] [match=...]`. 지금 `FuzzySelector`는 면(6)과 면·모서리·꼭짓점(26)만 고르므로 모서리(18)를 더합니다.
  - **`near`의 마스크**: `near` 명령이 `edit`과 같은 `mask=`(고칠 대상 거르기)를 받고, 광역 마스크도 `edit`과 같은 규칙을 따릅니다.
  - **시간대**: 시각 글자의 오프셋(`14:00+09:00`, `14:00Z`) → 플레이어가 정한 값(저장해 재접속 뒤에도 남김) → 접속 때 클라이언트가 보낸 OS 시간대 → 서버 기본값 순으로 정합니다. 언어 설정은 시간대를 정하지 못하므로 쓰지 않고, 시각은 늘 오프셋을 붙여 보여 줍니다. 지금은 `SnapshotManager`가 서버 시간대를 기본으로 씁니다.
  - **history**: 종류는 block·selection·clip(brush 설정 기록은 지우는 후보). 실행 취소는 `history undo|redo [kind] [times]` 한 길로 두고(`kind`는 auto·block·selection·clip·all, 줄임말 `sel` 없음) 종류별 하위 명령은 `clear`·`list`만 남깁니다. GUI는 모든 종류를 시간순 타임라인 하나로 보여 주고 Ctrl+Z는 가장 최근 동작을 되돌리며, 한 동작이 여러 종류를 바꾸면(`edit move -s`) 기록 하나로 남겨 한 번에 되돌립니다.
  - **`gen deform`**: 한 점 둘레의 기존 지형을 고치므로 `near`로 옮기고, `edit deform`(수식)·`tool brush deform`과 겹치지 않는 이름(`sculpt` 후보)을 씁니다.
  - **남는 두 경로 없애기**: `selection undo|redo`(→ `history undo|redo selection`), `tool brush history undo|redo|clear`(→ `history`), `tool inspect`(= `tool blockinfo`), `sys menu`(= `sys gui`), 선택 완드를 주는 세 길(`tool give selection`·`tool bind selection`·`selection wand on`), `sys toggleplace`(= `sys placement`). `CommandTreeLint`의 같은 실행기 검사가 다시 생기는 것을 막습니다.
  - **범주 이름**: `COMMAND_STRUCTURE_DESIGN` 원칙 7대로 `gen`·`clip`·`schem`·`sys`·`nav` → `generate`·`clipboard`·`schematic`·`system`·`navigate`, 자주 치는 줄임은 redirect로. 권한 노드(`buildpali.sel` 등), `AiCommandRunner`의 명령 앞글자 판정, GUI가 보내는 명령 문자열을 같이 바꿉니다. 2026-12-09 점검의 줄임·합성어 표(`edit regen`, `sys cs`, `tool lrbuild`, `nav thru` 등)도 이때 정리합니다.
  - **범주 오타**: 루트 별칭 자리가 모든 낱말을 받아 `/bp edti set stone`이 "별칭이 없습니다"로 끝납니다. 별칭도 없으면 "명령이나 별칭이 없습니다"와 가까운 범주·별칭을 권합니다.
  - **도움말**: 트리의 모든 끝 경로가 en/ko 도움말을 가집니다. 키를 경로대로 옮겼고 빈 설명은 staticAudit 17번이 잡습니다(2026-12-11). 남은 것: 한국어 도움말은 문체 하나(명사구), 한 개념 한 말(스키매틱·블루프린트 → 하나), 인자와 맞는 설명(`nav jumpto`, `nav ascend`)으로 맞춥니다.
  - **범주 구조 (검토)**: 범주가 대상(`selection`·`clip`·`schem`·`object`·`world`·`mask`·`history`), 바꾸는 방식(`edit`·`near`·`gen`·`shape`), 도구·시스템(`tool`·`nav`·`sys`) 세 기준으로 섞여 있습니다. 검토할 것: `shape`는 경계상 "한 점에 새로 짓기"라 `gen` 아래로, "저장해 둔 블록 덩어리"인 클립보드 슬롯·설계도·오브젝트 아카이브를 저장소 하나로(저장소 여섯: `clip`·`schem`·`object archive`·`selection region`·`history snapshot`·`tool brush`의 `save`), `tool`의 브러시 종류와 브러시 설정(`size`·`mask`·`save`·`list`·`primary`) 가르기, `sys`의 사용자 확장(`alias`·`args`·`flag`·`macro`·`preset`·`cs`)을 따로 묶기. 아래 실행 순서처럼 이름 변경보다 먼저 정해야 두 번 옮기지 않습니다. 기준은 2번 "표준 형태는 도메인 축으로": `edit`·`near`와 `gen`·`shape`는 연산이 아니라 대상·내용으로 갈려 있습니다.
  - **조회 한 곳 `/bp query`**: 흩어진 읽기 명령(`selection count`·`distribution`, `history find`·`list`, `object list`, `world biome info`)을 `/bp query <대상> [where <마스크>]` 하나로 모읍니다. `where`는 지금 마스크 문법 그대로이고, 결과는 6번의 구조 결과로 AI에 돌려줍니다. 조회 결과를 선택으로 쓰는 `selection use query objects where kind=tree`는 10번 오브젝트 분류기와 맞물립니다. 편집을 SQL처럼 쓰는 것은 하지 않습니다(뜻은 이미 같고, 도형·이동·브러시는 표 모델에 맞지 않으며, 탭 완성이 나빠지고 모델이 없는 구문을 지어냅니다).
- **실행 순서**: 범주 구조(검토 항목)를 2번 축으로 먼저 정하고, 자리 옮기기·이름·`near` 마스크·시간대·history를 호환 분기 없이 한 번에 반영합니다. 명세 항목과 CHANGELOG를 같이 고치고, 문서의 옛 경로는 staticAudit 13번 검사가 잡습니다.

### 4. 키워드 집합 · 명령 인자 통일 (방향·축·수치·이름)
방향·축·노이즈 종류·미로 알고리즘·나무 종류·도형 종류 같은 닫힌 낱말 목록이 명령·GUI·별칭에 따로 적혀 있습니다(`DirectionArgumentType`, `FlipDirectionArgumentType`, `AxisArgumentType`, `ShapeTransform`, `ShapeCommands`, `EditCommandExecutors`, `GeneratePanelState`, `RecipeCommandHandler` 등). 7번의 "개념 SSOT"를 낱말 목록까지 넓힙니다.
- **원칙**:
  - **원본은 core/logic의 enum 하나(2번의 타입 레지스트리에 키워드 타입으로 등록)**: 표준 낱말(영어 CLI 키워드), 입력용 같은 뜻 낱말(줄임말), lang 키, 아이콘 ID, 동작(회전, 알고리즘 생성)을 함께 둡니다. 명령 인자·별칭 타입·도움말 선택지·GUI 드롭다운·AI 도구 스키마는 모두 이름 붙인 키워드 집합으로 이를 읽습니다. 바이옴·블록처럼 게임 레지스트리에서 오는 열린 집합은 같은 모습을 레지스트리로 구현합니다.
  - **방향 집합과 축 집합 둘만**: 방향은 `up` `down` `north` `south` `east` `west`, 줄임말 `u d n s e w`, `me`. 축은 `x` `y` `z`와 방향 낱말 전부(그 축으로 바꿈). 부호가 의미 있는 자리(옮기기·쌓기·늘이기·도형 방향)는 방향, 상관없는 자리(회전축·뒤집기·원의 법선)는 축 집합을 씁니다.
  - **좁혀야 하면 목록이 아니라 검사로**: 수평만 되는 명령(레시피의 문 등)도 같은 집합을 받고, `up`/`down`은 이유를 붙여 거절합니다.
  - **이름·표기**: 명령이 하는 일 자체가 방향이면 위치 인자 `<dir>`, 놓는 모양을 바꾸는 수식어면 옵션 `dir=`. `facing=`·`face`는 `dir=`로 바꿉니다.
  - **기본값**: 옮기는 명령(move·stack·clone·extrude·flip·selection shift/expand)은 `me`, 놓는 명령(shape·recipe·브러시 배치)은 `up`, 회전은 `y`.
  - **`me`는 한 곳에서** 6방향으로 풀고, 수평만 받는 명령은 그 수평 성분을 씁니다.
  - **수치 인자도 타입으로**: 같은 개념의 범위가 명령마다 다릅니다(`radius`만 25가지 이상, 정수와 실수 혼재; `height` 6가지; `density`는 정수 백분율·실수 백분율·비율 세 가지). `radius`·`height`·`size`·`thickness`·`depth`·`density`(백분율 하나로)를 2번의 타입 레지스트리 타입으로 두고, 명령마다 상한이 다르면 목록이 아니라 실행할 때 검사로 거절합니다.
  - **월드 높이는 실행할 때 그 월드에서**: 높이 상한·좌표 범위는 숫자로 적지 않고 명령을 실행한 플레이어의 월드(차원 타입의 바닥·높이)에서 읽습니다. 데이터팩이나 모드가 차원 타입으로 높이를 늘리면 그대로 따라가고, 차원마다 다른 높이도 맞습니다. Brigadier 인자 범위는 서버 시작 때 정해져 월드를 모르므로 넓게 두고 실행할 때 검사합니다. 차원 타입을 거치지 않는 무한 높이 방식의 모드는 대상이 아닙니다.
  - **같은 뜻은 한 이름**: 횟수(`amount`·`count`·`times`·`copies`), 세기(`intensity`·`strength`·`multiplier`), 반경(`radius`·`size`·`range`, 예: `near remove entity <type> <radius>`와 `near remove block <block> <size>`), 블록 자리(`pattern`과 `block`·`material`, 패턴인데 이름이 `name`인 곳), 난수 시드 옵션(`seed`·`rng`·`salt`)을 한 이름씩으로 맞춥니다(7번의 미출시 브레이킹 원칙).
  - **타입 없는 자리를 없애기**: `mask`는 줄 끝을 다 가져가는 문자열이라 자동완성·오류 위치가 없고 뒤에 옵션을 못 붙입니다. 패턴 인자와 짝인 마스크 인자 타입을 둡니다. 숫자 셋으로 따로 받는 좌표(`x y z`, `dx dy dz`)는 위치 인자나 묶음 타입(`x,y,z`)으로, 닫힌 목록인 `type` 낱말은 키워드 집합으로 바꿉니다.
  - **옵션도 선언으로**: 끝 경로 464개 중 143개가 줄 끝까지의 글 `<opts>`로 끝나 옵션 이름·값을 트리에서 알 수 없습니다. 명령마다 받는 `이름=값`을 타입 레지스트리에 선언해 탭 완성·거절 메시지(받는 이름 목록)·AI 도구 스키마가 같은 선언을 읽게 합니다. 줄 끝까지 받는 글은 허용 목록(`sys alias add`의 명령, `sys cs run`의 인자 등)만 남기고 staticAudit로 확인합니다.
  - **자리 순서**: 인자는 "무엇 → 얼마나" 순서입니다(`near replace <from> <to> <radius>`). 시간과 반경을 함께 받는 명령은 같은 순서로 둡니다(지금 `history find <radius> <minutes>`와 `history rollback <player> <minutes> <radius>`가 반대).
  - **범주가 달라도 같은 동사는 같은 인자 모양**: `replace`·`move`·`clone`·`rotate`·`smooth`가 범주마다 다른 모양을 받습니다. 같은 끝 낱말이면 같은 모양이고, 다른 모양이 꼭 필요하면 예외 목록에 이유와 함께 적습니다(staticAudit). 손 아이템에 묶는 명령(`tool replace`, `tool tree`, `tool flood` 등)은 `tool bind …` 아래로 모아 놓는 명령(`gen tree`)과 낱말로 가릅니다.
  - **플래그 글자 기준**: 불리언 옵션 중 어느 것이 한 글자 플래그를 갖는지 기준을 정하고(자주 쓰는 것만), 엔진에 보내는 줄 안의 글자(`-r` `-e` `-f`)가 `FlagDictionary`와 다른 뜻을 갖지 않게 합니다.
  - **동작 낱말 하나씩**: 저장소(별칭·매크로·프리셋·스냅샷·설계도·클립보드 슬롯 등)는 만들기 `add`(이름과 내용)·`save`(지금 상태를 저장), 읽기 `list`(목록)·`info`(하나), 고치기 `set`·`rename`, 지우기 `delete`, 비우기 `clear`, 불러오기 `load`·`restore`·`use`를 씁니다. `remove`는 월드의 블록·엔티티를 치울 때만(`near remove`) 씁니다. `del`·`rm`·`ls`·`show`·`get`·`create`·`new`는 쓰지 않습니다(staticAudit 16번). 저장소마다 갖춘 낱말 조합(예: `rename`·`info`의 유무)도 이 지도에 맞춥니다. 상태 낱말도 하나씩입니다: 켜고 끄기는 `on`·`off`(`preset enable|disable`도), 멈추기는 `stop`·`cancel` 중 하나(지금 `sys job`과 `sys macro`에 둘 다 있고 차이가 도움말에 없음). 고르기는 이름이나 번호를 한 자리에서 받는 `use` 하나로(`snapshot select <index>`·`use <name>`, `history clip slot`, `history switch`). `history clearall`, `alias list all`, `alias clear confirm` 같은 붙은 낱말도 지도에 맞춥니다. 따로 선 설정 명령(`fast`, `physics`, `perf`, `limit`, `timeout`, `speed`, `placement`)은 `sys config <key> <value>`의 키로 합칩니다.
  - **위치는 `<point>` 타입 하나**: 지금 점을 정하는 방식이 명령마다 다릅니다(`selection pos1`·`pos1 <x> <y> <z>`·`pos1 ray`, `at=x,y,z`, `at=pos2`, `me`). 공용 `<point>` 타입이 `me`(기본)·`x y z`·상대 좌표 `~ ~1 ~`·바라보는 블록(`aim`, 지금의 `ray`)·`pos1`/`pos2`를 받고, `selection pos1|pos2 [<point>]`와 모든 `at=`이 이 타입을 씁니다. `pos1`·`pos2`라는 이름은 줄임말 원칙의 예외로 남깁니다(사람과 모델 모두 이미 아는 말). 직육면체가 아닌 완드 모드(구·원통 등)에서는 두 점의 뜻(중심, 반지름 끝 등)을 모드마다 정하고 `selection info`와 액션바에 보여 줍니다.
- **실행 순서**:
  1. 키워드 집합의 공통 모습과 방향·축 enum, 공용 Brigadier 인자 둘(방향, 축). 위 인자 타입들과 도형·레시피·브러시의 손으로 쓴 목록을 이것으로 바꿉니다(받는 낱말이 늘어나는 것 말고는 동작 변화 없음).
  2. 노이즈 종류·미로 알고리즘·나무 종류·도형 종류를 enum으로 옮기고 명령·GUI 쪽 목록을 없앱니다.
  3. 이름·표기·기본값 정리(`facing=` → `dir=` 등)와 CHANGELOG·명세 항목. 7번의 미출시 브레이킹 원칙대로 호환 분기 없이 바꿉니다.
  4. staticAudit: 방향·축 인자는 공용 타입만 쓰는지, 모든 키워드에 en/ko lang 키와 아이콘이 있는지(7번 2단계와 함께).
  5. 수치 인자 타입(월드 높이는 실행할 때 검사), 마스크 인자 타입, 좌표 묶음, 같은 뜻 이름 통일과 플래그 글자 기준. 명세 항목과 CHANGELOG를 같이.
  6. 나중: 상대 방향(`forward` `back` `left` `right`)을 집합에 더해 모든 방향 명령이 한 번에 받게 하기, 값 객체의 속성(`{dir.opposite}`, `{dir.axis}`)을 별칭·사용자 함수(`FunctionValues`)에서 쓰기. 사용자 정의 집합은 5번의 사용자 정의 타입이 맡습니다.

### 5. 별칭 인자: 선언된 타입으로 해석하는 자유로운 순서
별칭은 지금 템플릿 순서대로만 채우고 타입은 그 뒤에 검사합니다(`AliasArgs`). `we_compat`은 `{args:rest=}`로 남은 단어를 넘깁니다. 해석기 안에 고정된 단어 종류 표를 두지 않고, 선언된 타입에게 묻는 방식으로 바꿉니다.
- **원칙**:
  - **타입 레지스트리(2번)**: 타입마다 받을 수 있는 단어인지, 값(객체)으로 읽기, 부모 타입(숫자 → 정수 → 너비, 키워드 → 방향), 범위·기본값·라벨·속성을 정합니다. 별칭 템플릿의 `{d:direction}`, 명령 인자 `<dir>`, GUI 드롭다운, AI 도구 스키마가 같은 정의를 읽습니다. 하위 타입은 자기 리터럴 모양(각도 `45deg`, 비율 `50%`)을 가질 수 있습니다.
  - **선언이 문법**: 단어마다 그 단어를 받는 빈자리가 후보입니다. 템플릿에 있는 이름의 `이름=값`이 먼저 그 자리로 가고, 나머지는 배정 전체를 한 문제로 풉니다(자리가 적어 모든 경우를 봄). 기준은 모든 단어가 들어감 → 필수 자리가 참 → 더 구체적인 타입이 먼저(`5`는 패턴보다 정수 자리) → 선언 순서. 똑같이 좋은 배정이 남으면 고르지 않고 사용법과 함께 모호함을 알립니다.
  - **같은 모양은 순서, 다르게 하려면 묶음 타입**: 상속은 의미(범위·라벨·검사)를 주지만 맨 `5`는 너비인지 높이인지 말하지 않습니다. 같은 단어를 받는 자리끼리는 선언 순서로 채우고, 순서를 없애려면 묶음 타입(크기 `5x3x2`, 좌표 `0,64,0`)이나 이름 쓰기를 씁니다. 자유로운 순서 안의 객체는 한 단어이고, 여러 단어를 받는 것은 끝의 `rest`와 `{...}`뿐입니다.
  - **타입 없는 옛 자리**: `{name}`(= `string`)과 `rest`는 배정에 끼지 않고 남은 단어를 순서대로 받으므로, 저장된 옛 별칭은 그대로 동작합니다. 타입이 있는 별칭에서 바뀌는 것은 옛 숫자 블록 ID가 숫자 자리로 먼저 가는 경우입니다(7번의 미출시 브레이킹 원칙).
  - **저장할 때 검사**: 같은 단어를 받는 자리 쌍을 알려 주고(묶음 타입이나 이름 쓰기를 권함), 끝이 아닌 여러 단어 자리와 모르는 타입·키워드 집합은 거절합니다.
  - **새 타입**: `flag`(받으면 `-h` 그대로), 키워드 집합 이름(한 번 쓰는 목록은 인라인 `choice(a|b)`), 묶음 `xyz`·크기.
  - **`{...}`**: 어느 자리도 가져가지 않은 단어를 입력 그대로 넘깁니다. 맨 `...`는 범위 `..`와 헷갈리므로 중괄호 안에 씁니다. 한 템플릿에 하나, `rest`와 함께 두지 않으며, 없으면 남은 단어는 지금처럼 오류입니다. 자리가 없는 템플릿은 끝에 `{...}`가 있는 것과 같습니다.
  - **`?` 표시**: 받았으면 `이름=값`, 아니면 아무것도 쓰지 않습니다(`{seed:int?}`). 대상 명령이 거절하는 옛 형태는 `{at:xyz?}`처럼 바꿔 넘깁니다(대괄호 선택 구간은 블록 상태와 부딪혀 쓰지 않음).
  - 템플릿에 없는 이름의 `이름=값`은 일반 단어로 둡니다(마스크 `y=0..10`이 같은 모양).
  - **자동완성도 선언된 타입으로**: 탭은 아직 비어 있는 모든 자리의 후보를 합쳐 보여 줍니다(템플릿 순서를 강요하지 않음). 사용법 줄은 정식 형태로 템플릿 순서를 보여 줍니다.
  - **오버로드**: 한 이름에 템플릿 여러 개(`sphere`의 `{p} {r}`과 `{p} {size:xyz}`). 각 템플릿에 같은 배정을 해 보고 맞는 것을, 둘 다 맞으면 더 구체적인 쪽을, 그래도 같으면 모호함을 알립니다.
  - **반복 인자**: `{blocks:pattern...}`처럼 같은 타입을 여러 개 받아 쉼표로 이어 씁니다(타입 검사 없는 `rest` 대신).
  - **별칭 중첩**: 펼친 결과가 다시 별칭이면 한 번 더 펼칩니다. 깊이 제한, 순환은 저장할 때 거절합니다.
  - **`sys alias explain <입력>`**: 실행하지 않고 어느 단어가 어느 자리로 갔는지와 펼친 명령을 보여 줍니다(자유로운 배정에서 오타가 엉뚱한 자리로 가는 것을 확인).
  - **별칭과 사용자 함수의 경계**: 별칭은 이름 바꾸기·인자 재배치·표준 모양으로 다시 쓰기만 하고 결과는 늘 명령 한 줄입니다. 계산(`{r*2}`), 조건, 여러 명령, 상태는 사용자 함수(`FunctionValues`)가 맡습니다. 속성 읽기(`{dir.opposite}`)는 계산이 아니라 별칭에 둡니다. 둘은 같은 타입 레지스트리를 씁니다.
  - **사용자 정의 타입**: 프리셋 JSON의 `"types"`로 레지스트리에 항목을 더합니다. 네 가지만 엽니다. 하위 타입(부모에 범위·기본값·라벨), 키워드 집합(목록과 같은 뜻 낱말), 값 매핑(`small` → `3`, `dark` → `dark_oak_planks`; 맵에 없는 단어는 부모 타입으로 읽음), 묶음(`5x3x7` → `{room.w}`). 리터럴 모양은 앞붙이·뒷붙이와 부모 타입으로만 정하고 임의의 정규식은 받지 않습니다(느린 해석, 겹침 검사 불가). 계산·조건은 사용자 함수의 몫이고, 내장 타입 이름은 가릴 수 없습니다. 범위는 플레이어 개인과 서버 프리셋 두 단계이며, 쓰는 곳은 별칭과 사용자 함수입니다(`/bp` 명령 인자는 내장 타입만). 저장할 때 순환·없는 부모·부모 타입에 맞지 않는 맵 값을 거절하고 다른 타입과 겹치는 낱말을 알립니다. 별칭을 내보낼 때(`AliasTransfer`) 쓰는 사용자 타입도 함께 내보내고, GUI 드롭다운·슬라이더와 AI 도구 스키마도 같은 정의를 읽습니다.
  - **성능 장치**: 배정은 모든 경우를 보지 않고 비용을 매긴 이분 매칭(헝가리안, 자리 수의 세제곱)으로 풉니다. 구체적인 타입 우선·선언 순서는 비용에 넣어 결과가 같고, 자리 수에는 상한(예: 16)을 둡니다. 타입의 받기 검사는 문자열 모양만 보는 가벼운 검사이고, 블록 존재·월드 높이·플레이어 이름처럼 월드가 필요한 검사는 배정이 끝난 뒤 한 번만 합니다. 템플릿과 사용자 타입은 저장할 때 한 번 컴파일해 캐시하고(자리 목록, 타입 참조, 겹침 표), 글자마다 도는 자동완성은 그 캐시로 비어 있는 자리의 후보만 합칩니다. 별칭이 바뀌거나 `/reload`할 때만 캐시를 버립니다. 키워드의 유일한 앞부분(`nor` → `north`)은 낱말이 늘면 옛 입력이 깨질 수 있어 자동완성에서만 씁니다.
- **실행 순서**:
  1. 자리 해석을 한 곳으로: `AliasArgs`와 `AliasParameterParser`에 따로 있는 자리 해석·타입 목록을 하나로 모읍니다(동작 변화 없음).
  2. 2번 타입 레지스트리에 별칭용 타입 `{...}`·`?`·`xyz`를 더합니다. `we_compat`의 `{args:rest=}`를 `{...}`로 바꾸고 도형에 `{at:xyz?}`를 넣습니다.
  3. 선언된 타입으로 배정하는 해석기와 저장할 때 검사, 저장할 때 컴파일하는 캐시와 매칭 기반 배정. 지금 되는 호출의 결과를 고정하는 `AliasArgsTest`를 먼저 씁니다.
  4. 자동완성·`explain`, 오버로드, 반복 인자, 별칭 중첩.
  5. 사용자 정의 타입(프리셋 `"types"`, 저장할 때 검사, 내보내기에 포함).
  6. 명세 항목(CMD-SYS-ALIAS-02 옆)과 사용 안내.

### 6. AI 실행 계약과 쓰기 쉬움 측정
2026-12-11 점검([AUDITS](AUDITS.md))에서 쓰기 쉬움은 AI 3.1점, 사람 5.0점이고 2~5번을 다 해도 4.4점, 6.2점입니다. 2~5번은 이름과 인자 모양을 고치지만, AI가 명령을 찾고 실행 전에 검사하고 결과를 읽는 길은 고치지 않습니다. 이 절이 그 길을 만들고, 점수를 눈으로 매기지 않고 재서 정합니다. 11번(학습 데이터)보다 먼저 합니다. 지금 기록은 실패한 명령도 성공으로 남기 때문입니다.
- **원칙**:
  - **결과는 구조로 돌려줍니다**: `AiCommandRunner`는 이제 반환값이 0이면 실패로 세고, 명령이 보낸 마지막 글을 실패 이유로 다음 사용자 메시지 앞에 붙여 모델에게 줍니다. 남은 것: 직접 `player.sendMessage`로 보낸 글은 못 잡고, 결과가 글 한 줄이라 구조가 없습니다. 반환값과 오류·안내 글을 잡아 `{ok, 오류 키, 오류 위치, 바뀐 블록 수, 작업 ID, 되돌리기 ID}`를 다음 턴에 모델에게 줍니다. 비동기 완료는 이제 명령 앞글자 목록이 아니라 플레이어 작업 큐가 비었는지로 압니다(남은 것: 작업 ID로, 작업 자체의 실패도). 사람용 색 채팅과 따로 기계용 결과 채널을 두어 영어 글을 해석하지 않게 합니다.
  - **명세는 하나에서 생성합니다**: 명령 트리 + 2번 타입 레지스트리 + 도움말 키로, 한 줄에 한 명령(경로, 인자 이름·타입·범위·기본값, 옵션 목록, 한 줄 설명, 예시 하나)인 명세를 만듭니다. MCP `command.list`(지금은 `BpCommandReference`가 경로와 형태만 채움)와 시스템 프롬프트가 같은 명세를 읽습니다. 토큰을 아끼려고 처음에는 범주 목록만 주고 범주별로 받아 오게 합니다. 명세가 트리와 어긋나면 staticAudit가 실패합니다.
  - **실행 전 검사**: 월드를 바꾸지 않고 줄을 해석만 해 보는 MCP 도구(`command.validate`)가 틀린 위치와 그 자리에서 받는 값을 돌려줍니다. AI 실행기도 실행 전에 같은 검사를 거칩니다.
  - **오류는 고칠 길까지**: 모든 오류가 틀린 자리, 받는 값, 고친 예시 하나를 보여 줍니다. 사람과 AI가 같은 메시지를 받고, AI는 구조로(위 결과) 받습니다.
  - **탭 완성은 선언에서**: 옵션 이름(`hollow=`), 키워드 집합, `me`, 블록 ID까지 완성하고 인자 힌트에 타입과 범위를 보여 줍니다.
  - **재서 정합니다**: AI는 11번 평가 세트에 "의도 → 명령" 골든 세트를 더해 로컬 모델의 첫 시도 성공률을 잽니다(목표 예: 95% 이상). 사람은 처음 쓰는 사람에게 정해 둔 과제(벽 쌓기, 되돌리기, 복사·붙여넣기)를 주고 도움 없이 끝내는지 봅니다(`specConfirm` 수동 항목). 처음 배울 것을 줄이려고 "처음 다섯 명령" 안내를 튜토리얼에 잇고, 선택 없이 실행한 명령은 할 일을 알려 줍니다.
  - **AI는 숨은 선택 상태에 기대지 않습니다**: `pos1`·`pos2`는 앞 명령이 남긴 상태라 모델이 지금 값을 모르면 엉뚱한 영역을 편집합니다. 프롬프트와 계획 형식에서는 영역을 `box=x1,y1,z1..x2,y2,z2`로 직접 적게 하고, 실행 결과(구조 결과)에 지금 선택 범위를 돌려줍니다.
- **실행 순서**:
  1. 구조 결과와 작업 ID 완료 판정(`AiCommandRunner`), 실패를 실패로 보고하는 하네스 케이스.
  2. 명세 생성과 트리 대조 staticAudit. (건축 범주의 명령 목록을 살아 있는 트리에서 읽어 프롬프트와 MCP `command.list`에 주는 것은 됨: `BpCommandReference`. `command.run`은 아직 그 이름들을 실행하지 못함.)
  3. `command.validate`와 실행 전 검사, 오류 메시지의 고친 예시.
  4. 옵션·키워드 탭 완성(4번 5단계, 5번 4단계와 함께).
  5. 골든 세트와 첫 시도 성공률, 사람 과제 확인. 점수를 AUDITS에 다시 적습니다.

### 7. GUI 표준 ID · 아이콘 1:1 매핑 · Textless UI
3~5번에서 굳은 CLI 표준 이름을 GUI·패킷·아이콘이 따릅니다.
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

### 8. 에디터 화면 구조·명세 마무리
[GUI 화면 명세](guides/gui-development/GUI_SCREEN_SPEC.md) 기준의 고정 도크·빠른 줄·시점 탭 구조와 구 owo 시절 명세 서술을 마무리하고, [명세 상태](spec/STATUS.md)의 수동 확인 항목(`specConfirm`)을 정리합니다.

### 9. 인게임 서버 툴용 수정키(Ctrl/Alt) 패킷 확장 (선택)
선택·도구 바인딩 및 클라이언트 GUI/스컬프트 수정키 일관성(1~5단계)은 반영되었으며, 인게임 손 아이템 툴까지 `Ctrl`/`Alt` 조합을 확장하려면 클라이언트→서버 입력 보조 패킷 설계가 추가로 필요합니다.

### 10. 오브젝트 분류기
스캔한 블록 덩어리를 나무 한 그루, 집 한 채, 길 하나 같은 오브젝트로 나누고 종류를 붙입니다. 정답이 정해진 일(땅 분리, 나무 나누기, 규칙 분류)은 `core`에서 AI 없이 하고, 해석이 필요한 일(이름·설명, 부분 나누기, 다시 분류)은 `ai` 모듈이 덧붙입니다. 평가 세트를 먼저 만들고 규칙을 그 수치로 다듬습니다. 계획: [오브젝트 분류기 계획](guides/OBJECT_CLASSIFIER_DESIGN.md).

### 11. 평가 세트 확장과 BP 전용 파인튜닝 (`ml/`)
[MCP 서버](guides/ai/MCP_SERVER_DESIGN.md)의 `McpTraceRecorder`로 쌓인 로컬 기록과 골든 평가 세트를 확장하고, 작은 오픈 가중치 모델을 학습시켜 로컬 환경에서도 고성능 모델에 가까운 품질을 내는 것을 목표로 합니다. 승인된 작업은 좋은 예시로, undo된 작업은 나쁜 예시로 씁니다.
- 원격 모델의 출력을 학습에 쓰기 전에 그 모델의 이용 약관을 확인합니다.
- 기반 모델은 시작하는 시점에 고릅니다.

### 12. 다버전·다로더
MC 버전과 로더(Forge 포함)는 BP가 확장할 때 함께 진행합니다. SulfurFrame의 다로더 지원도 이때 같이 합니다.
