# BuildPali 변경 기록

> 최근 변경부터. 커밋 해시는 `feat/permission-mapper-clean` 브랜치 기준입니다(아직 푸시 전).

---

## 2026-10-07 (색과 그라데이션)

블록을 색과 질감으로 고르는 기능을 새로 만들었습니다. 사용법은 [색과 그라데이션 가이드](guides/user-guides/COLOR_AND_GRADIENT_GUIDE.md), 측정 방법은 [텍스처 특징 명세](guides/TEXTURE_FEATURES.md)에 있습니다.

### 색 모델과 측정
- **하나의 색 모델(Oklab):** 블록을 색으로 고르는 모든 곳이 같은 기준을 씁니다(`#color`, 이미지를 블록으로, `#darken` 계열, GUI 색 필터·그라데이션). 블록 고르기는 색상을 명도보다 중시합니다. (`5a15b888`)
- **면 특징표:** 지금 쓰는 리소스팩에서 블록 상태 × 면마다 대표색, 거칠기, 이음매, 반복, 테두리, 투명, 애니메이션을 잽니다. 팩을 바꾸면 다시 잽니다. (`21aefa96`)
- **옆면 분류:** 네 옆면이 같음 / 돌린 그림 / 앞면 / 섞임인지 나눕니다. 색표의 옆면은 앞면이 아닌 대표 옆면입니다. (`9bade25b`)

### 서버
- **색 패턴이 텍스처 색을 씁니다:** 기본 리소스 색표(363블록)가 함께 들어가고, 플레이어마다 자기 리소스팩의 색표를 보내면 그 플레이어의 색 명령은 그 표로 고릅니다. 지도 색은 두 표에 없는 블록에만 씁니다. (`b3a27e1e`)
- **`#gradient`:** `[line:점:점]`, `[sphere:점:점]`, `[smooth]`, `[cut]`을 받습니다. (`7ed12605`)
- **편집 패킷의 패턴 길이:** 256자에서 4096자로 늘렸습니다. 클라이언트와 서버의 BuildPali 버전이 같아야 합니다. (`8ef85ceb`)

### GUI
- **그라데이션 사다리:** 사이 블록을 색, 거칠기, 맞닿는 가장자리로 고르고, 색 점프를 가능한 가장 작은 값의 1.25배 안에 둡니다. 채도 있는 끝 사이는 회색을 지나지 않습니다. (`bfe79f29`, `969ac7e0`, `581ab289`)
- **그라데이션 도구(선 도구 묶음):** 두 클릭으로 선택 영역을 칠합니다. 평면/구, 곡선, 끝 바깥, 섞기, 빈 칸 채우기 설정이 있습니다. 결과와 똑같은 반투명 미리보기와 구 반지름 원이 보입니다. (`7ed12605`, `4ae57769`, `4438a14c`, `88c7ef30`)
- **팔레트 교체 섹션:** 선택 영역의 블록을 세고, 줄마다 바꿀 블록을 적고, 기준 줄의 변화로 나머지를 제안한 뒤 한 번의 편집으로 바꿉니다. 작업 패널의 한 줄짜리 입력란은 이 섹션으로 대신했습니다. (`8ef85ceb`)
- **비슷한 블록 추천:** 팔레트 패널에 "비슷해 보이는 블록"과 "같은 질감, 다른 색" 줄이 생겼습니다. (`ab21ffd1`)
- **고를 블록 플래그:** 기능 블록, 앞면 있는 블록, 광석(기본으로 뺌), 빛나는 블록, 무늬 돌린 블록을 자동 선택 후보에서 빼는 토글입니다. (`bcf00d6c`)

### 개발
- 하네스: `color.*`(면 표, 옆면 분류, 바닐라 색표, 플레이어 색표, 사다리, Axiom 비교), `palette.replace_section`, `palette.similar_blocks`, `row.gradient`. `ui.icons_load`가 도구 줄과 명령 팔레트의 아이콘을 모두 확인합니다.
- `color.axiom_compare`(Axiom이 실행에 있을 때만): Axiom의 공개 색 메서드의 답만 받아 비교합니다. 코드는 열지 않습니다.

---

## 2026-10-07

### 설계도 형식
- **기본 형식이 바닐라 구조물 `.nbt`입니다.** 구조물 블록, `/place template`, 다른 도구가 읽는 형식입니다.
  - 복사한 칸만 기록해서, 구·원기둥·올가미로 복사한 것이 붙일 때도 그 모양을 지킵니다(모양 밖은 그대로 남음).
  - 복사 위치는 게임이 무시하는 `BuildPali{min, origin}` 태그에 담습니다.
- **`.bpschem`은 완전히 없앴습니다.** 이전 `.bpschem` 파일과 `bpschem1:` 공유 코드는 열리지 않습니다. 공유 코드는 `bpstruct1:`입니다.
- **형식 등록소(api `ClipboardFormats`):** core는 `.nbt`를 등록하고, 3D I/O 모듈이 다음을 등록합니다. 목록, 불러오기, 브라우저, `/bp schem formats`, WorldEdit 내보내기는 등록된 형식만 씁니다.
  - WorldEdit `.schem` 읽기·쓰기 (core에서 옮김)
  - MCEdit `.schematic` 읽기
  - Litematica `.litematic` 읽기 (새로 작성: 모든 영역, 값이 long 두 개에 걸치는 비트 배열)
- 3D I/O 모듈이 없으면 `.nbt`만 쓸 수 있고, `.schem` 내보내기는 이유를 알려 주고 거절합니다.
- `/bp schem verify`는 3D I/O 모듈만 등록합니다. 같은 명령을 core 빈 껍데기와 둘 다 등록해서 늦게 등록한 쪽이 이기던 문제를 없앴습니다. 3D I/O 모듈이 core의 schem 도움말을 덮어쓰던 것도 없앴습니다.
- 고장 나 있던 3D I/O의 옛 Sponge·Litematica·구조물 읽기와 쓰이지 않던 api `SchematicIO`를 지웠습니다.

### 선택
- 구·원기둥·타원 선택 뒤에 pos1/pos2를 같은 모서리에 다시 찍으면, 편집이 계속 그 모양에만 들어가던 문제를 고쳤습니다(`SelectionService.setPos1/2`가 같은 위치면 모양 선택을 지우지 않았음). `/bp sel mode cuboid`도 모양 선택을 지웁니다.

### 개발 환경
- 개발 실행과 하네스에 3D I/O 모듈이 들어갑니다(`-PnoIo3d`로 뺌).
- `3dio/logic/build`만 동기화 폴더 밖으로 연결되어 있지 않아 "Unable to delete directory"로 테스트가 실패하던 것을 다른 모듈처럼 연결했습니다.
- 하네스 형식 케이스 4개: 구 모양 복사 보존, 바닐라 `StructureTemplate`이 우리 `.nbt`를 배치, 바닐라가 저장한 구조물 읽기, `.litematic` 읽기.
- `-Plitematica`: Litematica 0.19.61과 MaLiLib을 개발 실행에 넣고, 하네스 `schem.reads_real_litematic`이 Litematica 자체 코드로 쓴 파일(Version 7, 팔레트 7개 = 3비트, 21번 칸이 long 두 개에 걸침)을 읽어 24칸과 상자 내용물을 비교합니다. 통과. 지운 예전 3D I/O 읽기(최소 4비트, 걸침 없음)는 같은 파일의 21번 칸을 공기로 읽었을 것입니다.
- gui 단위 테스트: `AdaptiveContainerTest`가 owo 없는 테스트 실행에서 실패하던 것을, owo를 모르는 `gui/common`의 `ResponsiveLayoutBoundsTest`로 옮겨 `ResponsiveLayoutMath`를 직접 시험하게 했습니다. `AdaptiveContainer.fillWeightedPercent`의 별도 구현도 `ResponsiveLayoutMath`로 합쳤습니다. 전체 단위 테스트 실패 0.

---

## 2026-10-06

### 권한 · 함께 쓰는 모드
- **권한 모드 호환:** Fabric Permissions API를 jar 안에 넣고 그 API로 권한을 묻습니다. LuckPerms 등 권한 모드의 허용/거부가 그대로 적용되고, 설정이 없으면 OP 레벨로 판단합니다.
  - 이전에는 없는 API 메서드를 불러 권한 모드의 답이 무시됐습니다.
  - 거부한 노드도 OP 레벨로 다시 허용됐습니다.
- **권한 노드 이름 바꾸기:** `config/buildpali/permissions.csv`가 실제로 적용됩니다. 이전에는 읽고 버렸습니다.
- **ScalableLux 호환** (`4b738dec`)
  - ScalableLux는 청크의 하늘빛 표면 정보를 비워 두는데, BuildPali의 대량 쓰기가 그 값을 읽다가 실패해 편집이 사라졌습니다. 이제 그 정보가 없으면 건너뜁니다.
  - 개발 실행과 하네스는 ScalableLux를 함께 돌립니다(`-PnoScalableLux`로 끔).
  - 측정 결과(보기 거리 32청크, 같은 장면): 총 할당 49.5GB → 24.7GB, 빛 데이터 복사 19.3GB → 0.
- **Moonrise 호환 1단계**(진행 중)
  - Moonrise의 빛 엔진이 빛 작업 미루기(`enqueue`)를 지원하지 않아 서버가 크래시했습니다. 이제 바로 검사를 보내는 경로로 돌립니다.
  - 자유 카메라 청크용 Moonrise 경로를 추가했습니다(mixin 플러그인이 둘 중 하나만 적용).
  - Moonrise의 빛 큐는 작업을 꺼낸 뒤 계산해서, 계산 중에도 비어 보였습니다. 하네스가 빛 값이 10틱 동안 바뀌지 않을 때까지 기다린 뒤 비교하도록 했습니다. 그 결과 섹션 채우기의 빛 차이(27,239칸)는 측정 시점 문제였고, 실제로는 0칸이었습니다.
  - Moonrise로 하네스의 빛·편집·자유 카메라 테스트 8개가 통과합니다.
- **Moonrise 호환 2단계** (`ff8bf379`, `debcd6ef`)
  - Fabric API를 0.115.6으로 고정했습니다. Moonrise는 1.21.1에서 0.110~0.115.x가 필요합니다(낮으면 `CHUNK_GENERATE` 없음, 0.116 이상은 `ChunkHolderMixin` 충돌).
  - `setblocklight`/`setskylight`/`removelighting`: Moonrise는 바닐라의 빛 데이터 쓰기를 무시합니다. 이제 Moonrise의 빛 저장소에 직접 씁니다(`StarlightLightWriter`). 세 빛 엔진 모두에서 통과합니다.
  - 넓은 편집 케이스 116/117 통과.

### AI 명령
- `/bp ai module`, `/bp ai pipeline`, `/bp ai prompts`가 실제로 동작합니다. 처리 코드는 있었지만 명령 트리에 연결된 적이 없어 "알 수 없는 명령"이 났습니다.
- `run-until`이 괄호 하나 차이로 `run` 아래(`/bp ai module run run-until ...`)에 붙어 있던 것을 `module`/`pipeline` 바로 아래로 옮겼습니다.
- `run-until <id> <횟수> <목표>`의 횟수가 읽힙니다. 이전에는 나머지 전부를 받는 목표 인자가 먼저 등록돼 "3 집 짓기"를 통째로 목표로 읽었습니다.
- 도움말에 module, pipeline, prompts 하위 분류를 추가했습니다.
- AI·3dio·지형 모듈만 쓰는 언어 키 50개(`help.cmd.ai.*`, `help.cmd.schem.*` 일부, `help.cmd.terrain.*`)를 core 언어 파일에서 각 모듈의 언어 파일로 옮겼습니다.
- core 언어 파일에서 어디에서도 쓰지 않는 키 83개를 지웠습니다(en/ko 각 1322 → 1239). 예전 메시지 체계(`msg.undo.*`, `msg.perf.*`, `msg.info.*`, `job.queued` 등), 쓰이지 않는 방향 이름(`dir.*`), gui로 옮겨 간 키 이름(`key.open_gui`, `category.core`)입니다. 문자열 조합으로 만들어지는 키(`msg.brush.smask.set` 등 8개)는 남겼습니다.
- 나머지 모듈의 언어 파일에서도 쓰지 않는 키를 지웠습니다: gui 369개(2433 → 2064), AI 10개(옛 파이프라인 메시지와 `ai.prefix`), 3dio 14개(지금은 core가 맡는 schem save/load/list/delete 메시지). 하네스가 "보이면 안 된다"고만 확인하던 `gui.panel.sel.lasso`는 그리는 UI가 없어 검사 항목과 함께 지웠습니다. 코드가 읽는 키 가운데 이번에 사라진 것은 없습니다.
- **하드코딩된 문구를 언어 키로:** 화면과 채팅에 나가던 영어·한글 고정 문구를 en/ko 언어 키로 옮겼습니다.
  - 엔진(core/logic)의 실패 이유 111곳: `CommandResult.refused(키, 이름, 값…)`로 키만 담고 Fabric 쪽에서 번역합니다. 없는 명령 `/bp pos1` 안내는 `/bp sel pos1`로 고쳤습니다.
  - 브러시 메시지: `BrushTool.BrushContext.sendKey`로 키를 넘깁니다.
  - core 명령 메시지(올가미, 마스크 거르기, 자동 음영, 디스플레이, 갈래 기록, 절차 브러시, 높이맵, 설계도 등)와 gui(액션 스튜디오 프리셋·카드, 변형 스튜디오, 토스트, 카메라 알림).
  - 액션 스튜디오가 스스로 만드는 이름은 키로 저장하고 화면에서 번역합니다(`GuiText.label`). 플레이어가 입력한 이름은 그대로 보입니다.
  - AI의 `[대규모 계획]` 표시는 언어와 상관없는 `[large-plan]` 표시로 바꿨습니다.
  - 파서 예외(마스크, 패턴, 수식, 변형식, 브러시 변환, 색, 도형 크기, 명령 인자) 108곳: `api.msg.InputException(키, 영어 문장, 이름, 값…)`. 화면에서는 번역되고 `getMessage()`는 로그용 영어 그대로입니다. 메시지에 예외를 넘기는 곳은 문자열 대신 예외 객체를 넘깁니다.
  - 그대로 둔 것: 플레이어 입력과 서버 채팅을 알아보는 한글 키워드·정규식, 디버그 추적, 단축키 표기, 블록 id 기본값, 날짜 형식.
- AI 모드의 단위 테스트가 이제 실행됩니다(`useJUnitPlatform`). `ModuleCommandsTreeTest` 4개.

### 문서
- 새 문서: [런타임 구조](guides/ARCHITECTURE_RUNTIME.md), [모드 호환성](guides/MOD_COMPATIBILITY.md), [개발자 함정 모음](guides/DEVELOPER_PITFALLS.md), [편집이 동작하는 방식](guides/user-guides/HOW_EDITS_WORK.md).
- 명령 문서를 서버의 실제 명령 트리(`docs.command_tree_dump`)와 대조해 고쳤습니다. 도형은 `/bp shape`, 없는 명령(`sel all`, `sel poly`, `brush material` 등)은 지웠습니다.
- 지금 코드와 맞지 않는 GUI 문서 두 개(떠 있는 패널, 패널 크기 조절 계획)를 `docs/archive/gui-history/`로 옮겼습니다.

### 별칭 · 인자 (`9d742134`, `0b4993b7`, `838de612`)
- **치환 통합:** `/이름`과 `/bp 이름`이 같은 치환(`AliasArgs`)을 씁니다. 자리 없는 별칭은 두 경로 모두 입력한 단어를 붙입니다. 이전에는 `/bp` 쪽이 버렸습니다.
- **인자 오류:** 필수 인자 누락, 초과, 타입 오류를 인자 이름과 사용법으로 알려 줍니다. 이전에는 `{radius}`가 글자 그대로 명령에 들어갔습니다.
- **타입 검사:** 숫자와 참/거짓은 직접, 패턴은 패턴 파서로, 플레이어는 접속자 목록으로 검사합니다. 없는 타입은 등록할 때 거절합니다.
- **새 인자 문법:**
  - 이름으로 넘기기: `radius=20`
  - 위치 인자: `{0}`
  - 따옴표 인자: `"a b"`
  - 상황 값: `{@pos}` `{@pos1}` `{@pos2}` `{@facing}` `{@hand}` `{@player}`
  - 기본값에 `$변수`
- **자동완성:** 커서가 있는 자리의 타입에 맞춰 제안합니다(블록, `$변수`, 접속자, 기본값, `이름=`).
- **`/bp sys alias info`:** 사용법, 루트 명령 여부와 이유, 자동 값, 소유자, 공개/공유, 매크로 안내를 보여 줍니다.
- **`listroot`:** 루트 명령으로 등록하지 못한 이름과 이유를 보여 줍니다.
- **내보내기/가져오기:** `/bp sys alias export|import`. 클릭해서 복사하는 JSON 한 줄과 `config/buildpali/alias_exports/` 파일을 씁니다.
- **팔레트:** 편집기 명령 팔레트(Ctrl+P)에 실행할 수 있는 별칭이 사용법과 함께 나옵니다.
- **저장 버그:** 별칭 저장 파일이 소유자를 잃어 재시작하면 사용자 별칭이 사라졌습니다. 이제 공개·공유 표시까지 저장합니다.
- **전역 공개:** 사본 대신 표시로 바꿨습니다. 이전에는 프리셋이 저장소에 두 번 들어 있었습니다.
- **조회 순서:** 내 것 → 공유받은 것 → 공개 → 관리자만 남의 것으로 하나로 정했습니다.
- **루트 별칭:** 이름당 한 번만 등록하고, 디스패처별로 기록하고, 다른 모드 명령 등록 뒤에 붙입니다. 이전에는 `/reload` 뒤 루트 별칭이 사라졌습니다.
- **`CustomArgRegistry` 삭제:** 참조하는 곳이 없고, 약속한 명령도 없었습니다.

### `$변수`
- **저장:** `config/buildpali_args.json`에 저장되고 재시작 후에도 남습니다.
- **치환 개선:**
  - 단어 안에서도 바뀝니다: `50%$stone,$dirt`
  - 문자 `$`는 `$$`로 씁니다.
  - 목록 선택: `$목록[2]`, `$목록?`(비율에 따른 무작위)
  - 없는 변수는 그대로 두고 알려 줍니다.

### 선택 영역 저장 (`7f07bc4e`)
- **복원:** 접속할 때 저장된 선택 영역이 그 플레이어에게 복원됩니다. 이전에는 가짜 ID `__storage__`에 들어갔습니다.
- **보관 기한:** 30일, 최대 1000명분입니다. 이전에는 기한 설정을 읽지 못해 아무것도 지워지지 않았습니다.

### 로그 (`92f6349f`)
- **SLF4J로 통일:** 자바 기본 로거와 표준 출력을 없애고, 로거를 영역별(`buildpali-<영역>`)로 나눴습니다.
- **편집 기록 디버그 출력:** TRACE로 내렸습니다. 이 출력이 전체 하네스 로그의 58%였습니다.
- **수준 전환:** `-Dbuildpali.log=영역:수준`. 하네스에서는 `-PbpLog`로 넘깁니다.
- **오류 원인:** 오류 로그가 예외 객체를 함께 남깁니다. 실패를 숨기던 빈 catch 48곳에 로그를 달았습니다.
- **재발 방지:** `checkLogging`이 표준 출력과 자바 기본 로거를 다시 쓰면 빌드를 막습니다.

### 편집기 · 성능 (`090dfd10` 외)
- **UI 버퍼:** 편집기 UI를 버퍼에 그려 두고 바뀔 수 있을 때만 다시 그립니다(UI를 연 상태의 FPS가 닫은 상태와 거의 같아짐).
- **도구 줄:** 가운데 정렬로 바꾸고, 잘린 버튼이 눌리지 않게 했습니다.
- **호버 라벨:** 창 밖으로 그려지지 않습니다.
- **자유 카메라 청크:** 카메라 주변 청크가 순간이동, 차원 이동, 리스폰 뒤에도 옵니다.
- **선택 도구:** 선택 도구들의 동작을 바로잡았습니다. 되돌리기 때 선택 영역도 복원되고, 영역 크기와 자 길이가 실시간으로 갱신되며, 올가미는 그리는 대로 보입니다.

### 개발 · 테스트
- **새 하네스 테스트:**
  - `commands.alias_args_one_way`
  - `commands.alias_info_transfer_palette`
  - `commands.alias_roots_once_and_after_reload`
  - `permissions.mod_answers_decide`
  - `fps.ui_open_vs_shut`
  - `ui.frame_cache_matches`
  - `chunks.*`
- **새 단위 테스트:** `AliasArgsTest`, `AliasStoreTest`, `ArgsServiceTest`, `SelectionPersistenceKeepTest`
- **하네스 플레이어 고정:** 하네스는 `BuildPaliTest` 한 명으로 접속합니다.
- **실행 옵션:** `-PbpLog`, `-PbpJvm`, `-PnoScalableLux`, `-Pmoonrise` ([개발 환경 가이드](guides/dev-environment.md))
