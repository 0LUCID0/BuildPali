# GUI 화면 명세 (초안)

<!-- names: record -->

> 상태: **2차 현행화 완료** (2026-12-07). ImGui 에디터(`BuildPaliEditorScreen`, `EditorScreenId`, `ImGuiOverlayPanels`) 기준으로 정리했습니다. 1–8절의 구 owo-lib 클래스 언급을 현행 이름·규칙에 맞게 맞추고, 설계 원칙·0절·9절의 **[정함]**과 11절 세부 컨트롤 명세를 함께 둡니다.

에디터 GUI가 **무엇을 보여 주고, 무엇을 받아, 무엇을 보내는지**를 UI 라이브러리와 상관없이 적습니다. 새 화면을 추가하거나 다른 로더로 포팅할 때 이 문서와 하네스 케이스가 기준입니다. 기능의 구현·검증 상태는 [`FEATURES.md`](FEATURES.md) 13절, 클래스와 패키지는 각 `package-info.java`에 있습니다.

## 읽는 법

- **화면 ID**: 각 화면의 고유 이름입니다. 하네스가 화면을 열고 조작할 때, 명령 팔레트가 화면을 찾을 때 함께 쓰는 액션 ID 후보이며 [`EditorScreenId`](../../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/screen/EditorScreenId.java)에 정의됩니다.
- **여는 곳**: 사용자가 그 화면에 닿는 길입니다.
- **보내는 것**: 서버에 전달하는 명령 문자열·구조화된 편집 요청, 또는 클라이언트에서 바꾸는 상태입니다. 전송 경로는 [런타임 구조](../guides/ARCHITECTURE_RUNTIME.md)에 있습니다.
- **증거**: 그 화면을 실제로 여는 하네스 케이스입니다. 비어 있으면 자동 검증이 없습니다.
- **단계**: "기본"은 처음 열었을 때 보이는 것, "고급"은 펼치거나 설정에서 켜야 보이는 것입니다(0절).
- 1–8절은 현재 구현을 옮긴 것이고, 0절과 각 절의 **[정함]** 표시는 이전 후 목표입니다. 둘이 다르면 목표가 우선입니다.

## 설계 원칙 [정함]

화면 결정은 [제품 원칙](FEATURES.md#제품-원칙-정함) 네 가지에 비춰 정합니다. 이 문서의 "설계 원칙 N"은 그 번호입니다.

원칙에 비춰 본 지금의 공백:

- 패턴 프리셋은 클라이언트에만 저장되고(`PalettePresetManager`) 명령어에서 부를 문법이 없습니다. 패턴 문법의 앞 글자 `^`, `*`, `$`, `%`, `#`는 이미 쓰이고 있어 새 표시를 정해야 합니다.
- GUI에서 실행한 명령을 사용자에게 보여 주는 곳이 없습니다(기록 패널에 명령 줄을 보여 줄지 등은 정해야 함).
- 건축 레시피는 원칙 2에 따라 화면과 명령 모두에서 없앴습니다(9절 2번).
- **제작자가 미리 넣어 둔 프리셋은 전부 뺍니다 [정함]**: 블록 팔레트 프리셋 6개(흑암, 이끼와 잡석, 네온, 사암, 돌벽, 흰 콘크리트), 변형 스튜디오 프리셋 7개, 갑옷 거치대 자세 프리셋 5개(서 있기, 방어, 달리기, 경례, 앉기). 각 자리에는 빈 슬롯과 "지금 것 저장하기"만 남기고, 처음 쓰는 사람에게는 빈 상태 안내로 저장하는 법을 알려 줍니다. 앞으로도 BP가 기본으로 싣는 프리셋은 기능 프리셋(동작을 정하는 것)만 둡니다.
- **프리셋은 파일로 나눕니다 [정함]**: 뺀 프리셋은 모드 밖의 프리셋 파일로 따로 배포할 수 있게 합니다. 사용자는 받아서 넣었을 때만 씁니다.
  - 사용자가 만든 프리셋과 배포용 프리셋은 같은 파일 형식입니다. 패턴, 변형, 자세, 도구 설정, 별칭, 매크로를 한 파일에 묶을 수 있고, 종류별로 나눌 수도 있습니다.
  - 내보내기와 가져오기는 GUI(각 프리셋 자리의 '내보내기/가져오기')와 명령어 양쪽에서 됩니다(설계 원칙 3). 설정 폴더의 프리셋 폴더에 파일을 넣어도 읽습니다.
  - 가져온 프리셋에는 출처(파일 이름)를 표시하고, 묶음 단위로 끄거나 지울 수 있습니다. 같은 이름이 있으면 덮어쓰지 않고 묻습니다.
  - **파일 형식 [정함]**: JSON 하나에 종류별 칸을 따로 둡니다. `{"buildpali_presets": 1, "name", "description", "patterns": {}, "masks": {}, "deform": {}, "poses": {}, "tools": {}, "aliases": {}, "macros": {}}`. 칸은 비워도 되고, 지금의 별칭 내보내기 파일(`{"buildpali_aliases": 1, "aliases": {...}}`)도 그대로 가져옵니다.
  - **폴더 [정함]**: `config/buildpali/presets/`. 지금 따로 있는 `alias_exports/`, 클라이언트의 `palette_presets/*.txt`는 이 형식으로 옮깁니다.
  - **명령 [정함]**: `/bp custom preset list | info <묶음> | import <파일|json> | export <이름> [종류...|all] | on <묶음> | off <묶음> | delete <묶음>`. 기존 `/bp custom alias export·import`는 같은 형식의 별칭 칸만 다루는 지름길로 남깁니다.
  - **기본 묶음 [정함]** (2026-12-13): 범주 줄임 별칭 묶음 `short_names`와 WorldEdit 이름 묶음 `we_compat`(2026-12-28)만 모드에 들어 있고 켜진 채 시작합니다. 목록에 보이고 끌 수 있지만 지울 수는 없으며, 설정 폴더에 같은 이름의 파일을 두면 그 파일이 대신합니다. 규칙은 [CMD-TREE-03](USER_OPERATIONS.md).
  - **프리셋을 명령에서 부르는 문법**: 아직 정하지 않음. `$이름`으로 부릅니다 [정함]. 프리셋의 패턴·마스크와 `/bp custom arguments` 변수는 한 이름 공간입니다. 문법 전체는 [패턴·마스크 문법 설계](../guides/PATTERN_GRAMMAR_DESIGN.md).

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| GS-PRIN-01 | GUI가 보내는 명령 문자열은 서버의 `/bp` 명령 트리에서 파싱된다 | `commands.gui_buttons_parse` | `GuiEditorPackets`, `MainScreenCommandRouter` |
| GS-PRIN-02 | 명령어로 할 수 있는 일은 GUI에서 최소한 명령 팔레트로 닿는다(`/`로 시작하는 입력은 그 명령으로 실행) | 수동 | `PaletteCatalog`, `MainScreenCommandRouter`, `BuildPaliEditorScreen` |
| GS-PRIN-03 | GUI에서 만든 프리셋은 명령어에서 이름으로 부를 수 있다 | 수동 | `PresetPackService`, `ArgsService`, `PalettePresetManager` |
| GS-PRIN-04 | 재료 칸은 패턴 프리셋 이름을 그대로 받는다 | 수동 | `ArgsService`, `ImGuiWidgets` |
| GS-PRIN-05 | 명령 팔레트는 사용자 별칭을 받아 실행한다 | 수동 | `CommandAliasRegistry`, `PaletteCatalog` |
| GS-PRIN-06 | 별칭은 타입 있는 인자 자리(본문의 `$radius`와 선언 `radius=integer(default=8)`)를 받아 채우고, 빠진 인자는 기본값을 쓴다 | `AliasArgsTest` | `AliasTemplate`, `AliasArgs`, `CommandAliasRegistry` |
| GS-PRESET-01 | BP는 블록 팔레트·변형 스튜디오·갑옷 거치대 자세 프리셋을 기본으로 싣지 않는다(기본으로 싣는 것은 기능 프리셋뿐) | 수동 | `PalettePresetManager`, `DeformPresetStore` |
| GS-PRESET-02 | 각 프리셋 자리에는 빈 슬롯과 "지금 것 저장하기"가 있고, 비어 있으면 저장하는 법을 빈 상태 안내로 알려 준다 | 수동 | `PalettePresetManager`, `DeformPresetStore`, `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels` |
| GS-PRESET-03 | 사용자 프리셋과 배포용 프리셋은 같은 JSON 형식(`buildpali_presets`, 종류별 칸 patterns·masks·deform·poses·tools·aliases·macros)이고, 칸을 비워도 읽는다 | `PresetPackManagerTest` | `PresetPackCodec`, `PresetPack` |
| GS-PRESET-04 | 지금의 별칭 내보내기 파일(`buildpali_aliases`)도 프리셋 묶음으로 그대로 가져온다 | `PresetPackManagerTest` | `PresetPackCodec`, `PresetPackManager` |
| GS-PRESET-05 | 프리셋 폴더(`config/buildpali/presets/`)에 넣은 파일을 읽는다 | `PresetPackManagerTest` | `PresetPackManager`, `PresetPackService` |
| GS-PRESET-06 | `alias_exports/`와 클라이언트의 `palette_presets/*.txt`는 프리셋 묶음 형식으로 옮긴다 | 수동 | `PresetPackService`, `PalettePresetManager`, `AliasCommands` |
| GS-PRESET-07 | `/bp custom preset`의 list, info, import, export, on, off, delete로 묶음을 다룬다 | 수동 | `PresetCommands`, `PresetPackManager` |
| GS-PRESET-08 | `/bp custom alias export·import`는 같은 형식의 별칭 칸만 다룬다 | 수동 | `AliasCommands`, `PresetPackCodec` |
| GS-PRESET-09 | GUI의 각 프리셋 자리에서 내보내기와 가져오기를 할 수 있다 | 수동 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels`, `PalettePresetManager` |
| GS-PRESET-10 | 가져온 프리셋에는 출처(파일 이름)를 표시한다 | 수동 | `PresetPackManager`, `PresetCommands` |
| GS-PRESET-11 | 묶음 단위로 끄거나 지울 수 있고, 끈 묶음의 패턴은 찾아지지 않으며 다시 읽어도 꺼진 채로 남는다 | `PresetPackManagerTest` | `PresetPackManager`, `PresetCommands` |
| GS-PRESET-12 | 가져올 때 같은 이름이 있으면 덮어쓰지 않고 충돌로 알려 묻는다 | `PresetPackManagerTest` | `PresetPackManager`, `PresetCommands` |
| GS-PRESET-13 | WorldEdit 이름 묶음 `we_compat`은 모드에 들어 있고 켜진 채 시작한다. WorldEdit가 깔려 있으면 꺼진 채 시작하며 `custom preset list`가 이유와 켜는 법을 보여 준다. 손으로 켜거나 끈 선택은 다시 시작해도 남는다 | `PresetPackManagerTest`, `commands.we_compat_built_in` | `PresetPackManager`, `core/logic/src/main/resources/presets/we_compat.json`, `PresetPackService`, `PresetCommands` |
| GS-PRESET-14 | 프리셋은 명령에서 `$이름`으로 부르고, 프리셋의 패턴·마스크와 `/bp custom arguments` 변수는 한 이름 공간이다 | 수동 | `ArgsService`, `PresetPackService`, `PresetPackManager` |

## 0. 사용자 모델 [정함]

2026-12-01 검토에서 정한 내용입니다.

**대상: 처음 쓰는 사람과 숙련자 둘 다, 단계 노출로.** 기본 화면은 명령을 몰라도 쓸 수 있을 만큼 적게 보이고, 숙련자는 '고급'을 펼치거나 설정에서 켜서 전부 봅니다. 명령 팔레트와 단축키는 단계와 상관없이 모든 화면에 닿습니다. 각 화면은 기본/고급 중 하나로 분류합니다(분류안은 9절 10번).

고급을 여는 길은 두 가지입니다.

- 각 패널과 도구 옵션 아래의 **'고급' 펼치기**. 펼친 상태는 화면별로 기억합니다.
- 설정의 **'항상 전부 보기'** 스위치. 켜면 모든 펼치기가 열리고, 고급 전용 패널과 창도 도크·메뉴에 나타납니다. 꺼져 있어도 고급 창과 패널은 명령 팔레트로 열 수 있습니다.

**도구 옵션: 기본은 도구당 3개 이하.** 하위 모드, 크기, 그 도구의 핵심 하나만 기본에 두고 나머지는 '고급' 펼치기 안에 둡니다. 재료는 재료 칸이 맡으므로 세지 않습니다. 도구별 목록 **[정함]** (2026-12-01, 각 도구 화면의 실제 옵션과 대조함):

| 도구 | 기본 1 | 기본 2 | 기본 3 | 고급으로 가는 것 (지금 있는 옵션) |
|---|---|---|---|---|
| 선택 | 모드(상자·마술봉·자유·올가미·자), 상자의 모양(직육면체·구·원기둥·타원체·청크) | 합치기(새로·합집합·교집합·차집합) | 해제 | 모양 다듬기·정도, 마술봉의 범위(면만·면과 모서리)·최대 블록 수·닿는 거리·표면만, 자 초기화 |
| 도형 | 모양 | 반경 | 속 비우기 | 벽 두께, 높이, 조준 위치 |
| 선 | 모드(직선·현수선·그라데이션·스윕·경로) | 두께 | 시작점 초기화(경로는 점 지우기) | 현수선 처짐, 경로의 장력·길/곡면 만들기 |
| 조각 | 프리셋(부드럽게·올리기·내리기·평평하게·침식) | 반경 | 반복 횟수 | 프리셋별 세부 값 |
| 지형 | 프리셋(노이즈·높이맵·표면·눈·이미지) | 반경 | 높이·깊이 | 노이즈·이미지 설정, 식, 바닐라 지형 |
| 칠하기 | 모드(칠하기·바꾸기·그리기) | 반경 | 적용할 블록(마스크) | 바꿀 블록, 최소 면 수 |
| 흩뿌리기 | 놓을 곳(땅 위·모든 칸) | 반경 | 밀도, 가장자리 옅게 | 무작위 회전, 붙이기, 비율 |
| 바이옴 | 모드(바이옴·정화) | 바이옴 고르기 | 반경 | 정화의 밀도·다 자란 작물·큰 풀 |
| 글자 | 세워서·바닥에 | 글자 입력 | 글자 크기 | 두께, 글꼴(5x7 도트·글꼴 폴더) |
| 나무·지물 | 종류 고르기 | 방식(한 번 찍기·칠하기) | 반경(칠하기일 때) | 밀도, 나무 모양 |
| 구조물 | 구조물 고르기 | 방식(한 번 찍기·칠하기) | 반경(칠하기일 때) | |
| 미로 | 모양 | 가로·세로(방 수) | 층 수 | 복도 너비, 문 너비, 벽 높이·두께, 층마다 벽 재료, 입구·목표·정답 길, 순환 길, 시드, 미리보기 |

대칭은 도구가 아니라 모든 도구에 걸리는 켜고 끄기라 이 표에 넣지 않습니다(도구 아래 공통 동작 줄).

**마스크: 기본은 블록 고르기, 문법은 고급.** 기본 화면의 마스크는 '적용할 블록' 칸입니다. 재료 창과 같은 방식으로 블록을 칩으로 고르고 "고른 것만 / 고른 것 빼고"를 정합니다. 마스크 문법 입력(`!air`, `#leaves` 등)과 조건 조립 창은 고급입니다. 이 칸은 칠하기 도구와 채우기 섹션에서는 기본에, 다른 도구에서는 고급 안에 둡니다. 고급에서 칩으로 나타낼 수 없는 문법을 입력하면 기본 칸은 그 문법을 읽기 전용으로 보여 주고 "고급에서 편집"으로 안내합니다.

**영역별 책임 [정함] (2026-12-05)**: 동작 하나는 집 하나에 둡니다. 같은 버튼을 두 영역에 두지 않습니다. 명령 팔레트와 단축키는 어디서나 닿는 길이라 중복으로 치지 않습니다. 새 기능의 초기 위치를 아래 표에서 정합니다. 사용자는 배치 편집으로 각 작업을 다른 도크나 독립 창에 옮길 수 있습니다.

| 영역 | 사용자 질문 | 담는 것 | 담지 않는 것 |
|---|---|---|---|
| 상단바 | 어디로 갈까 | 명령 팔레트, 주 메뉴, 도크 접기/펼치기, 저장한 시점, 패턴 창, 도움말, 설정 | 편집 동작(실행 취소·다시 실행만 예외) |
| 좌측 도크 | 다음에 무엇으로 무엇을 할까 | 재료, 도구, 도구 옵션, 다음 동작에 걸리는 설정(대칭, 전역 마스크), 선택 바에서 연 섹션의 입력 칸 | 초기 배치에서 선택 작업은 뷰포트 선택 바에 둔다 |
| 뷰포트 | 어디에 | 직접 조작(선택 상자, 기즈모, 브러시 칠하기) | 버튼 목록 |
| 뷰포트 선택 바 | 지금 고른 영역에 무엇을 할까 | 선택 영역에 하는 동작 전부 | |
| 우측 도크 | 무엇이 있고 무엇이 일어나나 | 살펴보기, 저장된 것(클립보드, 기록, 스키매틱) 관리 | |
| 하단 상태바 | 지금 어떤 상태인가 | 상태와 안내, 누르면 그것을 보는 창을 여는 위젯 | 월드를 바꾸는 동작 |
| 위에 뜨는 것 | 잠깐 정하거나 고르기 | 확인, 설정, 선택기(어떤 것을 모달로 둘지는 9절 3번) | |

상단 컨텍스트 바 자리는 처음에 비어 있습니다(9절).

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| GS-AREA-01 | 상단바는 왼쪽부터 왼쪽 도크 접기·주 메뉴·실행 취소·다시 실행, 가운데 검색 칸, 오른쪽에 저장한 시점·패턴·도움말·설정·오른쪽 도크 접기이고, 편집 동작 버튼은 실행 취소와 다시 실행뿐이다 | 수동 | `BuildPaliEditorScreen` |
| GS-AREA-02 | 초기 좌측 도크에는 재료·도구·도구 옵션이 놓인다. 배치 편집에서 선택 작업도 이곳으로 옮길 수 있으며, 선택이 필요한 버튼은 선택 영역이 있을 때 활성화된다 | 수동 | `EditorWorkspaceLayout`, `ImGuiToolOptionsPanel` |
| GS-AREA-03 | 뷰포트 위의 상시 버튼 줄은 뷰포트 선택 바 하나뿐이다 | 수동 | `BuildPaliEditorScreen` |
| GS-AREA-04 | 선택 영역에 하는 동작(채우기, 비우기, 바꾸기, 속 비우기, 벽, 잘라내기, 복사, 붙여넣기, 선택 해제, 더 보기의 애니메이션 다시 짓기와 엔티티 지우기)은 뷰포트 선택 바에 기본 배치하며 개별 배치한 작업은 해당 위치에서 실행한다 | 수동 | `BuildPaliEditorScreen`, `ImGuiToolOptionsPanel` |
| GS-AREA-05 | 우측 도크는 살펴보기와 저장된 것의 관리를 맡는다. 클립보드 패널에는 저장된 것만 있다: '내가 복사한 것', 보낸 사람 이름이 붙은 '받은 것'(없으면 나오지 않음), 기록 창 단추. 클릭하면 그 항목이 클립보드가 되고, 더블클릭하면 선택 영역 없이도 붙여넣기까지 시작한다 | `clipboard.stored_panel`, `ClipboardHistoryStoreTest` | `ImGuiLibraryPanels`, `ClipboardHistoryStore`, `StoredClipboards`, `EditorWorkspaceLayout` |
| GS-AREA-16 | 붙여넣기 중 좌측 도크에서 지면 맞추기를 켜면 바로 아래에 틈 채우기가 보인다. 미리보기가 일부만 도착해도 전체 복사 영역을 기준으로 회전·반전하며 클릭하면 선택한 옵션으로 전체를 놓는다. 일부만 보이는 경우 가로×깊이가 65,536열 이하면 열별 밑면으로 지면과 틈을 계산한다. 그보다 크면 미리보기는 조준점에 두고 지면 맞추기와 틈 채우기는 서버에서만 처리한다 | `PasteStampTest`, `clipboard.random_stamp`, 수동 | `PasteStamp`, `PastePreview`, `ClipboardToolOptions`, `GhostBlockRenderer`, `ClipboardCommandHelper`, `ShapeBiomeGhostHelper`, `SelectionCustomPayloads` |
| GS-AREA-15 | 클립보드에 무엇을 담고 어떻게 놓을지는 좌측 도크에서 고른다. 영역을 선택하면 복사·잘라내기에 포함할 것(엔티티: 끔·장식·전체, '이 블록만' 마스크)과 잘라낸 자리에 남길 패턴이, 붙여넣는 동안에는 회전·반전·지면 맞추기·무작위 회전·무작위 반전이 나온다. 마스크와 패턴 칸을 비우면 모든 블록과 공기다. 같은 설정을 선택 바, 단축키, 직접 배치한 단추가 모두 따른다 | `entities.clipboard_follows_blocks`, `entities.go_with_edits`, `clipboard.mask_and_fill` | `ClipboardToolOptions`, `ClipboardCommandHelper`, `ImGuiToolOptionsPanel` |
| GS-AREA-06 | 하단 상태바의 왼쪽은 지금 하는 일의 경로(`조각 > 거칠게 > 4`, 선택 도구면 선택 크기)와 마지막 명령(누르면 복사), 오른쪽은 안쪽부터 대칭·마스크·진행 중인 작업·재료·좌표·FPS·알림이다. 대칭·마스크·작업은 있을 때만 나오고 FPS는 켤 때만 나온다. 월드를 바꾸는 동작은 없다 | `ui.bottom_bar_widgets` | `ImGuiStatusBar`, `EditorSettingsState` |
| GS-AREA-07 | 상태바의 마우스 안내는 네 동작이 다 들어가면 네 개, 모자라면 앞의 두 개만 보이고, 늘 창의 한가운데에 있다 | 수동 | `ImGuiStatusBar` |
| GS-AREA-13 | 상태바의 위젯을 누르면 그 값을 바꾸는 곳이 열린다: 대칭은 작은 팝업, 마스크는 마스크 만들기, 작업은 작업 패널, 재료는 패턴 창, 알림은 최근 알림 20개. 못 본 경고와 오류가 있으면 알림이 경고 아이콘으로 바뀐다. 바를 우클릭하면 무엇을 보일지 고르고, 고른 것은 재시작 뒤에도 남는다 | `ui.bottom_bar_widgets` | `ImGuiStatusBar`, `ToastQueue`, `EditorSettingsState` |
| GS-AREA-14 | 상태바가 좁아지면 FPS, 좌표, 알림, 재료, 마스크, 대칭 차례로 "나머지 보기" 단추 아래로 들어가고, 현재 도구와 진행 중인 작업은 끝까지 남는다 | `ImGuiStatusBarTest` | `ImGuiStatusBar` |
| GS-AREA-08 | 저장한 시점은 상단바의 목록에서 고르고 저장한다. 월드 위의 탭 줄은 설정에서 켤 때만 나온다 | 수동 | `BuildPaliEditorScreen`, `EditorSettingsState` |
| GS-AREA-09 | 알릴 버전이 있으면 상단바의 저장한 시점 왼쪽에 작은 NEW 표시가 나온다. 처음 세 번 빛이 지나간 뒤 멈추고, 누르면 달라진 점과 내려받기 페이지 단추, '이 버전 건너뛰기'가 나온다 | `ui.version_differs` | `BuildPaliEditorScreen`, `UpdateNotice` |
| GS-AREA-10 | 새 버전은 게임을 켤 때 배포 페이지에 한 번만 묻고, 사용자나 서버의 정보를 보내지 않으며, 답이 없으면 아무 말도 하지 않고, 저절로 설치하지 않는다. 설정에서 끌 수 있다 | `UpdateNoticeTest` | `UpdateNotice`, `EditorSettingsState` |
| GS-AREA-11 | 이 모드가 있는 서버에 들어가 있으면 가장 새 버전이 아니라 그 서버의 버전을 알린다 | `UpdateNoticeTest` | `UpdateNotice`, `ServerVersionStore` |
| GS-AREA-12 | 서버와 전송 형식 번호가 다르면 접속과 `/bp` 명령은 되고 에디터만 열리지 않으며, 두 버전의 이름과 서버에 맞는 버전의 내려받기 페이지 단추가 나온다 | `ui.version_differs`, `VersionPayloadTest`, `staticAudit` | `WireFormat`, `VersionPayload`, `ServerVersionStore`, `GuiManager` |

- **재료 칸**: 현재 블록 재료(패턴)를 왼쪽 도크 맨 위에 기본적으로 보여 줍니다(설정에서 이동·숨김 가능). 누르면 패턴 창이 열립니다(`GS-LAYOUT-02`, `GS-MAT-01`). 선택 작업 섹션에서는 패턴 편집기가 빠지고, 상단바의 패턴 버튼은 이 칸과 같은 창을 엽니다.
- **카테고리·동적 바로가기·블록 자유 배치 [정함]**:
  - **5영역 뼈대는 고정**, 안의 **작업 블록**(재료 칸, 명령 카테고리, 동적 바로가기, 도구 옵션, 우측 패널)은 설정의 레이아웃 편집에서 **표시 여부·배치 슬롯(`좌측 도크`, `상단 컨텍스트 바`, `우측 도크`, `플로팅 창`)·순서**를 자유롭게 바꿀 수 있으며 JSON으로 내보내거나 가져옵니다.
  - **좌측 명령 카테고리(깊이 제한 최대 2단계)**: `/bp` 명령 체계를 GUI로 재해석한 고정 6분류(`선택`, `편집`, `도형`, `조각·지형`, `칠하기`, `생성`)를 두고, 분류를 누르면 바로 실행 가능한 도구·하위 모드가 1단계만 펼쳐집니다(깊은 중첩 금지).
  - **동적 바로가기**: 사용자가 자주 쓰는 도구, 도구 프리셋, `/bp` 명령·별칭·매크로, 화면 열기를 우클릭 또는 핀으로 꽂고 뺄 수 있는 빈 슬롯 줄입니다(기본은 비워 두고 빈 상태 안내만 표시).
  - **도구 옵션 위치 선택**: 설정에서 `좌측 도크 인라인`(기본), `상단 컨텍스트 바`, `뷰포트 플로팅 창`, `우측 도크 하단` 중 고릅니다.
  - 선택 바는 선택 영역이 있을 때 보입니다. 배치 편집에서 선택 작업·전역 작업을 묶음으로 배치하거나 개별 버튼을 분리할 수 있습니다. 저장된 배치를 불러오면 작업의 위치와 크기가 복원됩니다.
- **우측 활동**: 넷을 그대로 두고 소속만 고칩니다.
  - (취소) `BLOCK_HISTORY`·`RECIPE_VIEWER`를 옮기기로 한 결정은 패널 설명을 잘못 읽은 데서 나왔습니다. 두 패널은 9절 2번에서 다시 정합니다.
  - 작업 모니터는 패널(`MONITORING`)과 모달(`job_monitor`)이 같은 내용을 보여 줍니다. 월드와 작업의 패널 하나로 합치고 모달은 없앱니다.
- **위에 뜨는 것의 종류**: 하나로 묶지 않고 셋으로 나눕니다.

  | 종류 | 뒤 어둡게 | 키보드 포커스 | 닫힘 | 예 |
  |---|---|---|---|---|
  | 팝업 | 안 함 | 가져감 | Esc, 바깥 클릭, 실행하면 바로 | 명령 팔레트, 문맥 메뉴, 드롭다운 |
  | 모달 | 함 | 가져감 | Esc, 확인/취소 | 확인, 설정 |
  | 창 | 안 함 | 누를 때만 | 닫기 버튼 | (9절 3번에서 정함) |

  팝업 바깥을 클릭하면 팝업만 닫히고 그 클릭은 뷰포트로 넘기지 않습니다. 닫으려던 클릭이 월드를 고치면 안 되기 때문입니다.
- **명령 팔레트는 팝업 [정함]**: 상단바 검색 칸 바로 아래에 뜨고, 열리면 입력 칸에 포커스가 갑니다. 뒤를 어둡게 하지 않아 월드와 도크가 그대로 보입니다. 실행하면 닫히고, 실행한 것이 창이나 패널을 열면 포커스는 그쪽으로 갑니다.
- **팔레트에서 섹션을 고르면 도크로 포커스 [정함]**: 선택 작업 섹션(채우기, 바꾸기, 마스크...)을 고르면 따로 창을 띄우지 않고, 좌측 도크의 그 섹션으로 가서 펼치고 첫 입력 칸에 포커스를 줍니다. 그 섹션이 원래 어디 있는지 보여 주므로 다음에는 팔레트 없이 찾아갈 수 있습니다.
  - 좌측 도크가 접혀 있으면(좁은 화면 포함) 펼칩니다. 고급 안의 섹션이면 그 펼치기를 엽니다.
  - 선택 영역이 없어 섹션이 숨겨져 있으면 그 자리의 빈 상태 안내("영역을 먼저 고르세요")에 포커스를 줍니다.
  - 설정의 **"섹션을 팝업으로 열기"**(기본값 꺼짐, 도크)를 켜면, 팔레트에서 고른 섹션을 도크로 가지 않고 그 섹션만 담은 작은 팝업으로 엽니다. 팝업 규칙(어둡게 하지 않음, 포커스 가져감, Esc·바깥 클릭·실행으로 닫힘)을 따릅니다. 지금 구현의 `SectionModal`이 이 팝업 쪽에 해당합니다. 지금 구현(`BuildPaliCommandPaletteModal`)도 어둡게 하지 않고 바깥 클릭으로 닫히므로 동작은 거의 같고, 명세에서 모달로 분류하던 것을 바로잡은 것입니다.
- 패널 배치는 고정입니다. 나누기·옮기기·띄우기는 구형의 잔재라 넣지 않습니다(1절). 사용자가 바꾸는 배치는 도크 폭과 접기/펼치기뿐입니다.
- 내부 패널 종류(`PanelType` 32개)는 구현 사정이고 사용자에게 드러내지 않습니다. 명세와 화면 ID는 위 세 자리 기준으로 적습니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| GS-STAGE-01 | 명령 팔레트와 단축키는 기본/고급 단계와 상관없이 모든 화면에 닿는다 | 수동 | `PaletteCatalog`, `BuildPaliKeybindingManager` |
| GS-STAGE-02 | 각 패널과 도구 옵션 아래에 '고급' 펼치기가 있고, 펼친 상태는 화면별로 기억한다 | 수동 | `ImGuiWidgets`, `ImGuiToolOptionsPanel`, `EditorSettingsState` |
| GS-STAGE-03 | 설정의 '항상 전부 보기'를 켜면 모든 펼치기가 열리고 고급 전용 패널과 창이 도크·메뉴에 나타난다 | 수동 | `EditorSettingsState`, `ImGuiToolOptionsPanel`, `ImGuiRightPanels` |
| GS-STAGE-04 | '항상 전부 보기'가 꺼져 있어도 고급 창과 패널은 명령 팔레트로 열린다 | 수동 | `PaletteCatalog`, `EditorScreenId` |
| GS-TOOL-01 | 도구 옵션의 기본은 도구당 3개 이하(위 표의 기본 1-3)이고, 나머지는 '고급' 펼치기 안에 있다. 재료는 세지 않는다 | 수동 | `ImGuiToolOptionsPanel`, `LeftToolCatalog` |
| GS-TOOL-02 | 대칭은 도구 옵션이 아니라 도구 아래 공통 동작 줄의 켜고 끄기로, 모든 도구에 걸린다 | 수동 | `ImGuiToolOptionsPanel` |
| GS-TOOL-14 | 대칭의 조각 수는 1~64의 숫자 칸 하나로 고르고 1이면 끔이다. 슬라이더를 끄는 동안은 보내지 않고 놓을 때 한 번 보낸다. 중심은 선택 영역의 가운데(선택이 없으면 플레이어 자리)이고, 조각의 경계가 중심 블록의 바닥 높이에 옅은 선으로 보인다 | `tool.symmetry_panel` | `ImGuiToolOptionsPanel`, `MirrorModeManager`, `SymmetryMirrorRenderer` |
| GS-TOOL-15 | 대칭의 조각에서 블록의 방향은 자리와 함께 돈다. 90도의 배수면 모든 블록, 45도의 홀수 배면 계단도(곧은 계단은 그 대각선을 보는 모서리 계단이 되고 모서리 계단은 곧게 된다. 모서리의 안팎은 옆 계단에 게임의 규칙을 적용해 정하고, 옆에 계단이 없으면 바깥 모서리), 서 있는 표지판·현수막·머리처럼 16방향인 블록은 어느 각도든 가장 가까운 22.5도로 돈다. 그 밖에는 조각에 따라 더 돌지 않는다. 놓는 모양은 돌지 않는다. 도형과 구 브러시의 고스트는 모든 조각에 같은 방향으로 보인다 | `SymmetryStateTest`, `tool.symmetry_turns_stairs4`, `tool.symmetry_turns_stairs8`, `tool.symmetry_turns_corner8`, `tool.symmetry_turns_corner_back8`, `tool.symmetry_turns_stairs5`, `tool.symmetry_turns_ring_out_brush`, `tool.symmetry_turns_ring_in_brush`, `tool.symmetry_turns_sign8`, `tool.symmetry_turns_sign5`, `tool.symmetry_turns_log8`, `tool.symmetry_turns_door8`, `tool.symmetry_rings` | `SliceTurn`, `SymmetryState`, `EditorBrushActionDispatcher`, `GhostBlockRenderer` |
| GS-TOOL-16 | 브러시와 도형에 지정한 블록은 각 복사본의 X·Y·Z 축에 대해 클립보드와 같은 규칙으로 먼저 뒤집고 조각 각도만큼 돌린다. Y 대칭은 계단과 반 블록의 위아래를 바꾼다. 패턴이 월드에서 읽은 상태는 유지한다. 도형과 구 브러시의 고스트는 배치 결과와 일치한다 | `SymmetryStateTest`, `tool.symmetry_mirror_states` | `SliceTurn`, `MinecraftStateTransformer`, `SymmetryState`, `EditorBrushActionDispatcher`, `GhostBlockRenderer` |
| GS-TOOL-03 | 상자 선택의 도구 옵션에서 끌어서 만들 모양(직육면체·구·원기둥·타원체·청크)을 고르고, 상자 선택의 아이콘과 이름은 고른 모양을 따른다 | `ToolIconsTest` | `ShapedBoxSelect`, `ToolIcons`, `ImGuiToolOptionsPanel` |
| GS-TOOL-04 | 이미지 브러시의 옵션은 디더와 칠할 블록을 고르고, 바꿀 때마다 한 번 찍으면 남을 블록 색을 위쪽이 북쪽인 그림으로 보여 준다. 파일이나 칠할 블록이 없으면 그렇다고 적는다. `/bp mask texture`(`//gtexture`)로 칠할 블록이 바뀌어도 그림이 따라 바뀐다 | `ImageBrushTest`, `row.image_preview`, `row.image_preview_follows_texture` | `ImageBrush`, `EditorBrushActionDispatcher`, `ImGuiToolOptionsPanel` |
| GS-TOOL-05 | 스포이트(도구, 가운데 단추, 클릭 교체의 재료 집기)는 블록을 상태까지 가져온다: 거꾸로 놓인 계단을 집어 다시 놓으면 같은 방향의 거꾸로 된 계단이다. 기본값인 상태는 적지 않는다 | `mouse.eyedropper_takes_state`, `mouse.eyedropper_and_click_replace` | `BlockEyedropper`, `CurrentMaterial` |
| GS-TOOL-06 | 패턴 창은 연 패턴을 뜻 그대로 돌려준다: 노이즈 종류, 그라데이션의 축·`from`·`to`·`curve`·`cut`이 남고, 창이 고칠 수 없는 표기는 통째로 둔다 | `BlockPatternModelShareTest` | `BlockPatternModel` |
| GS-TOOL-07 | 조각 모드의 한 획은 되돌리기 한 번이고, 있던 블록을 상태와 데이터까지 돌려놓는다. 재료는 `/bp near sculpt`와 같이 패턴이라 상태를 적을 수 있고, 모르는 블록이면 아무것도 바꾸지 않고 알린다. 경사 칠하기는 평평한 곳에 재료를, 가파른 곳에 재료에 맞는 바위를 칠한다 | `tools.sculpt_keeps_states`, `tools.sculpt_mode` | `ServerSculptHandler`, `MeshDeformEngine`, `MeshDeformCommandHandler`, `SculptModeHandler` |
| GS-TOOL-08 | 상자를 끄는 동안 모서리는 아무리 빨리 움직여도 커서를 따라가고, 서버 응답이 상자를 앞 단계로 되돌리지 않는다. 놓으면 놓은 자리를 서버에 보내고, 그 뒤에는 서버의 선택을 따른다 | `CoreEditorViewTest`, `row.select.box` | `ActiveToolExecutionHandler`, `MouseInputRouter`, `CoreEditorView` |
| GS-TOOL-09 | 브러시·도형·바이옴 획은 아무리 빨리 끝내도 버튼을 놓은 자리까지 칠한다. 끄는 동안 보내는 횟수는 그대로다 | `brush.stroke_ends_at_release`, `EditorApplyPaceTest` | `ActiveToolExecutionHandler`, `MouseInputRouter`, `EditorBrushActionDispatcher` |
| GS-TOOL-10 | 도구로 편집한 뒤 그 도구의 값을 바꾸면 도구 옵션 맨 위의 '방금 것에 적용'이 켜진다. 누르면 방금 편집을 되돌리고 같은 자리에 지금 값으로 다시 해서, 되돌리기 한 번이면 전부 사라진다. 여러 번 눌러도 같다 | `tools.last_edit`, `tools.last_edit_one_at_a_time`, `tools.last_edit_path_slope` | `LastToolEdit`, `ImGuiToolOptionsPanel` |
| GS-TOOL-11 | 그 뒤에 다른 편집이나 되돌리기를 했거나 다른 차원에 있으면 '방금 것에 적용'은 꺼져 있고, 서버도 거절한다. 그 편집을 되돌려 다시 마지막이 되거나 돌아오면 켜진다 | `tools.last_edit`, `tools.last_edit_refused`, `tools.last_edit_dimension` | `LastToolEdit` |
| GS-TOOL-12 | 새 값을 서버가 거절하거나 새 값으로 바뀌는 블록이 없으면 방금 편집이 그대로 남고 그렇다고 알린다. 되돌리기 기록은 방금 편집 하나이고, 편집의 크기와 상관없다 | `tools.last_edit_refused`, `tools.last_edit_nothing`, `HistoryServiceImplTest` | `LastToolEdit` |
| GS-TOOL-13 | '방금 것에 적용'은 그 편집을 할 때의 선택 영역에 다시 하고, 그 뒤에 바꾼 선택은 그대로 둔다. 아직 진행 중인 편집이면 끝나기를 기다린다 | `tools.last_edit_selection`, `tools.last_edit_running` | `LastToolEdit` |
| GS-ICON-01 | 같은 도구·브러시·도형은 도구 목록, 도구 옵션, 선택기, 팔레트에서 같은 아이콘이고, 한 목록 안에서 아이콘이 겹치지 않는다 | `ToolIconsTest`, `ui.icons_distinct` | `ToolIcons`, `LeftToolCatalog`, `QuickToolRegistry` |
| GS-ICON-02 | 같은 화면과 패널은 우측 도크, 배치 편집, 팔레트에서 같은 아이콘이다 | `ToolIconsTest`, `ui.icons_distinct` | `PanelIcons`, `PaletteCatalog`, `ImGuiLayoutBoard` |
| GS-ICON-03 | 코드가 부르는 아이콘은 모두 그림 파일이 있다 | `staticAudit`, `ui.icons_load` | `GuiIconResources`, `ToolIcons`, `PanelIcons` |
| GS-DENSITY-01 | 도구 목록은 '아이콘만'(기본), '아이콘과 이름', '이름과 명령' 셋 중 하나로 보이고, 설정의 레이아웃이나 도구 목록의 보기 버튼에서 바꾼다. 패널의 동작은 늘 이름을 보이고, '이름과 명령'일 때 명령도 보인다 | `ControlDensityTest`, `ui.toolset_launcher` | `ControlDensity`, `ImGuiWidgets`, `ImGuiToolsetLauncher` |
| GS-ICON-04 | 아이콘만 보이는 곳은 도구 목록과 한 줄짜리 막대(상단바, 활동 막대, 빠른 줄, 가로 도구 옵션), 그리고 닫기·새로고침·더하기처럼 뜻이 하나인 작은 단추뿐이다. 그 밖의 패널 동작과 고르기는 아이콘 옆에 이름이 있다 | 수동 | `ImGuiWidgets`, `ImGuiRightPanels`, `ImGuiToolOptionsPanel` |
| GS-DENSITY-02 | 이름이 붙은 동작 타일이 줄에 들어가지 않으면 다음 줄로 내려간다. 명령이 자리보다 길면 앞 단어부터 빼고 끝 단어를 남긴다 | `ControlDensityTest` | `ControlDensity`, `ImGuiWidgets`, `ImGuiToolsetLauncher` |
| GS-DENSITY-03 | 표시 방식과 상관없이 툴팁의 첫 줄은 이름과 지금 배정된 단축키, 다음 줄은 `/bp` 명령이다. 단축키나 명령이 없으면 그 부분을 뺀다 | `ControlDensityTest` | `BuildPaliKeybindingManager`, `ImGuiWidgets`, `LeftToolCatalog` |
| GS-LOOK-01 | 강조색으로 채우는 것은 손에 쥔 도구와 창의 주 버튼, 켜진 스위치뿐이다. 고른 탭과 켜진 아이콘 버튼은 중립 바탕에 강조색 아이콘으로 보인다 | `EditorStyleTest` | `EditorStyle`, `ImGuiWidgets`, `ImGuiToolsetLauncher` |
| GS-LOOK-02 | 깊이는 바탕의 밝기로 나타낸다: 바와 입력칸이 가장 어둡고, 패널, 버튼, 가리킨 것, 고른 것 순으로 밝아진다. 버튼 테두리는 고대비 테마에만 있다 | 수동 | `EditorStyle`, `ImGuiThemeBridge` |
| GS-LOOK-03 | 간격은 2·4·8, 모서리는 3 하나만 쓴다 | 수동 | `ImGuiThemeBridge`, `ImGuiWidgets` |
| GS-LOOK-04 | 패널은 기본으로 비치지 않고, 설정에서 불투명도를 30~100%로 바꾼다 | 수동 | `EditorStyle`, `EditorSettingsState` |
| GS-MASK-01 | 기본 화면의 마스크는 '적용할 블록' 칸이고, 블록을 칩으로 고른 뒤 "고른 것만"과 "고른 것 빼고" 중 하나를 정한다 | 수동 | `ImGuiToolOptionsPanel`, `ImGuiWidgets` |
| GS-MASK-02 | 마스크 문법 입력(`!air`, `#leaves` 등)과 조건 조립 창은 고급이다 | 수동 | `ImGuiToolOptionsPanel`, `EditorScreenId` |
| GS-MASK-03 | '적용할 블록' 칸은 칠하기 도구와 채우기 섹션에서는 기본에, 다른 도구에서는 고급 안에 있다 | 수동 | `ImGuiToolOptionsPanel` |
| GS-MASK-04 | 칩으로 나타낼 수 없는 마스크 문법이 들어 있으면 기본 칸은 그 문법을 읽기 전용으로 보여 주고 "고급에서 편집"으로 안내한다 | 수동 | `ImGuiToolOptionsPanel`, `ImGuiWidgets` |
| GS-LAYOUT-01 | 처음 배치의 왼쪽 도크는 위에서부터 도구 격자, 재료 칸, 도구 옵션이다. 동적 바로가기는 처음 하나를 꽂을 때 나타난다 | `EditorWorkspaceLayoutTest` | `EditorWorkspaceLayout`, `ImGuiLayoutBoard` |
| GS-LAYOUT-02 | 재료 칸을 누르면 패턴 창(블록 목록·최근 블록·즐겨찾기·슬롯)이 열리고, 상단바의 패턴 버튼도 같은 창을 연다 | 수동 | `ImGuiOverlayPanels`, `EditorScreenId` |
| GS-LAYOUT-03 | 좌측·상단 작업 블록(재료 칸·명령 카테고리·동적 바로가기·도구 옵션)은 레이아웃 편집에서 표시 여부, 배치 슬롯(좌측 도크·상단 컨텍스트 바·우측 도크 하단·플로팅 창), 순서를 바꾸고 JSON으로 내보내고 가져온다 | `EditorWorkspaceLayoutTest` | `EditorWorkspaceLayout`, `ImGuiLayoutBoard` |
| GS-LAYOUT-04 | 좌측 도구 목록은 도구 타일의 격자이고, 비슷한 도구는 폴더 타일 하나로 묶인다. 폴더를 누르면 그 안의 도구가 한 단계만 펼쳐진다 | `ui.toolset_launcher` | `LeftToolCatalog`, `ImGuiToolsetLauncher` |
| GS-LAYOUT-05 | 동적 바로가기는 처음에 비어 있고 숨어 있다 | `EditorWorkspaceLayoutTest` | `EditorWorkspaceLayout`, `ImGuiToolsetLauncher` |
| GS-LAYOUT-06 | 도구, 도구 프리셋, `/bp` 명령·별칭·매크로, 화면 열기를 우클릭 또는 핀으로 동적 바로가기에 꽂고 뺀다 | 수동 | `EditorWorkspaceLayout`, `ImGuiToolsetLauncher` |
| GS-LAYOUT-07 | 도구 옵션 위치는 설정에서 좌측 도크 인라인(기본), 상단 컨텍스트 바, 뷰포트 플로팅 창, 우측 도크 하단 중에서 고른다 | `EditorWorkspaceLayoutTest` | `EditorWorkspaceLayout`, `ImGuiToolOptionsPanel` |
| GS-LAYOUT-08 | 선택 영역이 없으면 뷰포트 선택 바가 보이지 않고, 선택 영역을 고르면 뷰포트 아래 가운데에 나타난다 | 수동 | `BuildPaliEditorScreen` |
| GS-LAYOUT-09 | 우측 활동은 넷(살펴보기, 라이브러리, 월드와 작업, AI)이고, 모든 우측 패널은 정확히 한 활동에 속한다 | `EditorScreenIdTest`, `ui.activities_cover_panels` | `EditorScreenId`, `ImGuiRightPanels` |
| GS-LAYOUT-10 | 작업 모니터는 월드와 작업의 패널 하나이고 작업 모니터 모달은 없다 | 수동 | `EditorScreenId`, `ImGuiRightPanels` |
| GS-LAYOUT-11 | 우측 활동 패널은 배치 편집에서 하나씩 떼어 다른 슬롯(좌측 도크, 상단 컨텍스트 바, 플로팅 창)에 놓을 수 있다. 평소에는 도크 폭과 접기/펼치기만 바뀐다 | `ui.side_buttons_follow_docks`, `ui.activities_cover_panels`, `EditorWorkspaceLayoutTest` | `EditorWorkspaceLayout`, `ImGuiLayoutBoard`, `ImGuiLayoutState` |
| GS-LAYOUT-12 | 열려 있는 활동의 세로 아이콘을 다시 누르면 그 패널이 있는 도크가 접힌다 | `ui.side_icons_open_and_fold` | `BuildPaliEditorScreen` |
| GS-LAYOUT-13 | 활동을 열면 그 활동에서 마지막에 보던 패널이 나오고, 재시작 뒤에도 같다. 권한이 없는 패널이면 열 수 있는 첫 패널이 나온다 | `ui.side_icons_open_and_fold` | `BuildPaliEditorScreen`, `EditorSettingsState` |
| GS-LAYOUT-14 | 오른쪽 도크의 제목은 활동과 패널 이름을 함께 보이고, 둘이 안 들어가면 패널 이름만 보인다 | `ui.side_icons_open_and_fold` | `BuildPaliEditorScreen` |
| GS-LAYOUT-15 | 활동 안의 패널은 이름으로 된 탭 한 줄에서 고르고, 열린 탭은 강조색 밑줄로 보인다. 패널이 하나뿐인 활동에는 탭이 없다 | 수동 | `BuildPaliEditorScreen`, `ImGuiWidgets` |
| GS-LAYOUT-16 | 도구 옵션에서 바로 실행하는 단추(미로 만들기, 경로 짓기)는 이름이 적힌 주 단추다 | 수동 | `ImGuiToolOptionsPanel` |
| GS-LAYOUT-17 | 권한이 없어 쓸 수 없는 패널은 필요한 권한 이름과 요청할 곳을 알려 준다 | 수동 | `BuildPaliEditorScreen`, `ClientPermissionStore` |
| GS-LAYOUT-18 | 입력을 받는 창(변형, 흩뿌리기, 그라데이션, 동작 순서, 엔티티, 표지판, 확인)은 내용만큼만 높고, 주로 하는 일은 이름이 적힌 주 단추다. 목록을 보는 창(설정, 파일, 패턴, 브러시, 단축키)은 자기 크기가 있다 | 수동 | `ImGuiWindowManager`, `ImGuiOverlayPanels` |
| GS-LAYOUT-19 | 패널의 이름과 글은 한 왼쪽 선에서 시작하고, 비교하는 값(칸 안의 숫자, 목록의 크기·거리·개수, 블록 상태)과 숫자 칸·스위치·`+` 단추·진행률은 한 오른쪽 선에서 끝난다. 가운데 맞춤은 단추 안의 글자와 창 자체(대화상자, 검색 칸, 마우스 안내, 선택 바)에만 쓴다. 대화상자를 끝내는 단추는 오른쪽 아래, 패널과 도구 창의 단추는 왼쪽에 있다 | 수동 | `ImGuiWidgets`, `ImGuiOverlayPanels`, `ImGuiRightPanels` |
| GS-LAYOUT-20 | 선택 도구의 옵션은 기존 선택과 합치는 방식과 끄는 모양을 제목으로 나누고, 바로 실행되는 선택 해제는 선으로 가른다. 한 줄 막대에서는 묶음 사이에 세로선이 있다 | 수동 | `ImGuiToolOptionsPanel`, `ImGuiWidgets` |
| GS-LAYOUT-21 | 살펴보기는 창 너비와 상관없이 고른 것의 패널로 바뀐다: 영역을 고르면 영역 정보, 도구 없이 블록을 누르면 바라보는 블록, 엔티티를 고르면 엔티티. 다른 활동을 보고 있거나 도크가 접혀 있으면 그대로 두고, 값을 입력하는 중이거나 제목의 핀으로 고정했으면 바꾸지 않는다 | `ui.inspector_follows_pick`, `ui.narrow_window_follows_too` | `BuildPaliEditorScreen`, `EntityGizmoController` |
| GS-LAYOUT-22 | 슬라이더와 도크 경계는 부드럽게 끌리다가 자주 쓰는 자리에서 살짝 걸렸다 풀린다: 끌기 시작한 값, 설정의 기본값, 90도, 원래 크기, 백분율의 1/4 단위, 도크의 기본 너비. 걸림이 풀릴 때 값이 튀지 않는다 | `SliderRestTest`, `ui.slider_rests_on_marks` | `SliderRest`, `ImGuiWidgets`, `SettingRows`, `BuildPaliEditorScreen` |
| GS-LAYOUT-23 | 오른쪽 도크는 처음에 접혀 있고, 양쪽 도크의 접힘은 에디터를 닫았다 열거나 게임을 다시 시작해도 남는다 | 수동 | `EditorSettingsState`, `BuildPaliEditorScreen` |
| GS-MAT-01 | 패턴 창은 한 블록에서 시작한다: 목록의 블록을 누르면 그 블록으로 바뀌고, 상태(방향, 반쪽, 물에 잠김 등)를 골라 바꾼다. 기본값인 상태는 글에 적지 않는다 | `ui.one_block_grows_into_a_mix`, `BlockStateTextTest` | `PatternWindow`, `BlockStateRows`, `BlockStateText` |
| GS-MAT-02 | Shift+클릭이나 `섞기` 탭이 여러 블록의 섞기로 넓히고, `한 블록` 탭은 고른 칸만 남긴다. 그 블록을 그대로 두고 `섞기`로 돌아오면 원래 섞기가 그대로 있다. 유지·손 같은 특별한 재료도 섞을 수 있다 | `ui.one_block_grows_into_a_mix`, `BlockPatternModelShareTest` | `PatternWindow`, `BlockPatternModel` |
| GS-MAT-03 | 블록을 받는 칸(바꾸기, 마스크 조립, 흩뿌리기, 다중 그라데이션, 블록 디스플레이)은 앞의 아이콘을 눌러 같은 목록에서 고른다. 여러 개를 받는 칸은 Shift+클릭으로 더하고 뺀다 | `ui.one_block_grows_into_a_mix`, `BlockStateTextTest` | `BlockField`, `BlockCatalogGrid` |
| GS-MAT-04 | 최근에 쓴 블록은 목록의 첫 줄에 나오고, 최근 블록과 즐겨찾기는 다시 시작해도 남는다 | `RecentBlocksTest` | `RecentBlocks`, `FavoriteBlocks`, `EditorSettingsDtoMapper` |
| GS-MAT-05 | 패턴 창의 특별한 재료 아래에 핫바 아홉 칸이 보인다: 들고 있는 칸은 테두리로, `손`·`핫바` 재료가 놓을 칸은 바탕색으로 표시되고, 블록이 아닌 것은 흐리다. 칸을 누르면 그 블록을 고르고(Shift+클릭은 더하기), 우클릭하면 손에 든다 | `ui.one_block_grows_into_a_mix` | `HotbarRow`, `PatternWindow` |
| GS-MAT-06 | 패턴 창에서 블록 목록의 블록을 핫바 칸에 끌어다 놓으면 실제 핫바에 들어가고(크리에이티브만, 아니면 이유를 알린다), 칸을 다른 칸에 끌면 서로 바뀐다(서바이벌에서도) | `ui.one_block_grows_into_a_mix` | `HotbarRow`, `BlockCatalogGrid` |
| GS-OVL-01 | 팝업은 뒤를 어둡게 하지 않고 키보드 포커스를 가져가며, Esc·바깥 클릭·실행으로 닫힌다 | 수동 | `ImGuiWindowManager`, `BuildPaliEditorScreen` |
| GS-OVL-02 | 모달은 뒤를 어둡게 하고 키보드 포커스를 가져가며, Esc와 확인/취소로 닫힌다 | 수동 | `ImGuiWindowManager`, `BuildPaliEditorScreen` |
| GS-OVL-03 | 창은 뒤를 어둡게 하지 않고 누를 때만 키보드 포커스를 받으며, 닫기 버튼으로 닫힌다 | 수동 | `ImGuiWindowManager` |
| GS-OVL-04 | 팝업 바깥을 클릭하면 팝업만 닫히고 그 클릭은 뷰포트로 넘어가지 않는다 | 수동 | `ImGuiWindowManager`, `BuildPaliEditorScreen`, `MouseInputRouter` |
| GS-PAL-01 | 명령 팔레트는 상단바 검색 칸 바로 아래에 팝업으로 뜨고, 열리면 입력 칸에 포커스가 가며 뒤를 어둡게 하지 않는다 | 수동 | `BuildPaliEditorScreen`, `ImGuiWindowManager` |
| GS-PAL-02 | 팔레트에서 실행하면 팔레트가 닫히고, 실행한 것이 창이나 패널을 열면 포커스가 그쪽으로 간다 | 수동 | `BuildPaliEditorScreen`, `PaletteCatalog` |
| GS-PAL-03 | 팔레트에서 선택 작업 섹션을 고르면 창을 띄우지 않고 좌측 도크의 그 섹션을 펼쳐 첫 입력 칸에 포커스를 준다 | 수동 | `PaletteCatalog`, `BuildPaliEditorScreen` |
| GS-PAL-04 | 고른 섹션이 접힌 좌측 도크나 고급 펼치기 안에 있으면 도크와 펼치기를 연다 | 수동 | `PaletteCatalog`, `ImGuiLayoutState` |
| GS-PAL-05 | 선택 영역이 없어 섹션이 숨겨져 있으면 그 자리의 빈 상태 안내에 포커스를 준다 | 수동 | `PaletteCatalog`, `ImGuiLayoutBoard` |
| GS-PAL-06 | 설정 "섹션을 팝업으로 열기"(기본 꺼짐, 도크)를 켜면 팔레트에서 고른 섹션만 담은 작은 팝업이 팝업 규칙대로 열린다 | 수동 | `EditorSettingsState`, `PaletteCatalog`, `ImGuiWindowManager` |

## 1. 화면 골격

에디터는 다섯 영역 뼈대(상단바·좌측 도크·중앙 뷰포트·우측 도크·하단 상태바)와 플로팅 창 레이어를 둡니다. 다른 Minecraft 화면으로 넘어가지 않고, 모달·팝업·창도 이 화면 위에 뜹니다.

| 영역 | 내용 | 증거 |
|---|---|---|
| 상단바 (+ 선택 컨텍스트 바) | 명령 센터 입력, 도움말, 패턴 창, 설정, 좌·우 도크 접기/펼치기, 저장한 시점 줄, 배치된 상단 컨텍스트 블록 | `ui.side_buttons_follow_docks` |
| 좌측 도크 | 기본 배치(설정으로 이동 가능): 재료 칸, 명령 카테고리 6개(깊이 ≤ 2), 동적 바로가기, 도구 옵션, 선택 바에서 연 섹션(3절) | `ui.tool_groups`, `ui.quick_tool_options_only` |
| 뷰포트 | 월드 화면, 선택 상자·고스트 블록·기즈모 오버레이, 뷰포트 선택 바(선택 작업의 기본 위치, 7절), 자유 배치된 플로팅 블록 창 | `ui.responsive_and_viewport_bar` |
| 우측 도크 | 활동 4개(살펴보기·라이브러리·월드와 작업·AI)의 패널(4절), 고정 빠른 줄, 우측 도크에 배치된 작업 블록 | `ui.activities_cover_panels`, `ui.dock_follows_active_tab` |
| 상태바 | 현재 도구, 재료, 선택, 변형, 마우스 안내, 좌표, AI 진행 표시 | `ui.statusbar_fits_small_screen` |

도크 동작:

- 좌·우 도크 폭은 스플리터로 끌어 바꿉니다. 폭은 최소값과 최대값 사이로 제한됩니다.
- ~~우측 패널 위아래로 나누기, 반대쪽 도크로 옮기기, 떼어 내 띄우기~~: **구형의 잔재, 이전하지 않음 [정함]**. 2026-12에 코드에서 지웠습니다(패널 머리의 버튼, 나누기·띄우기 클래스와 상태, 명령 팔레트의 워크스페이스 프리셋, 하네스 케이스). 목표 화면에서 패널은 정해진 활동의 정해진 도크에만 놓입니다.
- 좁은 화면(에디터 배율 2에서 폭 427)에서는 도크 하나가 자동으로 접힙니다. 접힌 쪽 버튼은 '펼치기'로 보이고, 누르면 그쪽이 열리면서 반대쪽이 접힙니다.
- 탭을 바꾸면 다음 프레임에 내용도 그 탭의 것으로 바뀌어야 합니다. 탭만 바뀌고 내용이 남는 버그가 있었습니다.
- F6 / Shift+F6으로 영역 사이 키보드 포커스를 옮깁니다.

## 2. 좌측: 명령 카테고리 6개 + 아코디언 앱 런처 + 동적 바로가기 [정함]

고정 12타일 대신 `/bp` 명령 체계를 GUI에 맞게 재해석한 **얕은 분류(깊이 최대 2단계)**를 모바일 앱 홈 화면 식 **아코디언 런처(`ImGuiToolsetLauncher`)**로 승격해 배치합니다(증거: `ui.toolset_launcher`). 상단에는 **최근 사용 도구 3–4개 + `[도구 ▾]` / `[접기 ▴]` 한 줄 스트립(약 22px)**이 항상 자리하며, 수동 토글 버튼으로 최상단 바로가기 타일과 폴더 그리드를 접거나 펼칩니다. 단일 도구를 눌러도 메인 그리드는 그대로 유지되고, 폴더 안에서 도구를 고르면 해당 폴더 드로어만 닫힙니다. 타일을 끌어 순서를 바꾸거나, 폴더 밖으로 끌어 최상단으로 승격하거나, 다른 타일 위에 겹쳐 새 폴더를 만들 수 있으며, 헤더 우측 전환 버튼으로 그리드 보기와 2열 Axiom 식 목록 보기를 오갑니다. 기존 `quick.tool.*` / `quick.brush.*` ID는 명령 팔레트·단축키·하네스 호환용 내부 도구/액션 ID로 유지합니다.

| 카테고리 | 대응 `/bp` | 1단계 하위 도구·모드 (우클릭으로 동적 바로가기 고정) | 내부 빠른 ID 예시 |
|---|---|---|---|
| 선택 | `/bp selection` | 상자, 마술봉, 자유, 올가미, 자 | `quick.tool.select` |
| 편집 | `/bp edit` | 직선, 현수선, 경로, 그라데이션, 스윕, 채우기/치환 섹션, 마스크 섹션 | `quick.tool.line` |
| 도형 | `/bp generate` | 구, 돔, 원기둥, 직육면체, 토러스, 전체 선택기 | `quick.tool.shape` |
| 조각·지형 | `/bp tool brush` | 부드럽게, 올리기, 내리기, 평평하게, 침식, 노이즈, 높이맵, 표면, 전체 선택기 | `quick.brush.sculpt`, `quick.brush.terrain` |
| 칠하기 | `/bp tool brush` | 칠하기, 바꾸기, 흩뿌리기, 바이옴, 정화 | `quick.brush.paint`, `quick.brush.scatter`, `quick.tool.biome` |
| 생성 | `/bp generate` | 글자, 나무·지물, 구조물, 미로 | `quick.tool.text`, `quick.tool.feature`, `quick.tool.structure`, `quick.tool.maze` |

긴 목록(브러시 37종, 도형, 나무·지물, 구조물, 바이옴)은 도크에서 길게 늘이지 않고 선택기 팝업(5절 `picker`)을 엽니다.

도구 옵션은 기본적으로 좌측 도크에 인라인으로 표시됩니다. 설정의 `레이아웃` 페이지에서 바꿀 수 있는 배치와 공유 동작은 `GS-LAYOUT-03`에 정의합니다.

도구 아래 공통 동작 줄(`ImGuiToolsetLauncher`)에는 실행 취소/다시 실행, 붙여넣기 같은 전역 버튼이 있습니다.

## 3. 좌측: 선택 작업 섹션

도구가 선택된 상태에서 선택 영역에 할 일을 섹션으로 보여 줍니다. 명령 팔레트에서는 설정에 따라 좌측 도크 섹션을 펼치거나 작은 팝업(`ImGuiOverlayPanels`)으로 열 수 있습니다.

| 화면 ID | 섹션 | 하는 일 | 보내는 것 | 증거 |
|---|---|---|---|---|
| `SELECTION` | 선택 | 선택 영역 정보, 늘이기·줄이기, 다중 선택 | `sel ...` | `mouse.box_face_resize` |
| `OPERATIONS` | 채우기 | 채우기·바꾸기·속 비우기 등. 블록 치환·변형·흩뿌리기 스튜디오 모달로 이어짐 | `set`, `replace`, `hollow`... | `palette.replace_section` |
| `MASK` | 마스크 | 마스크 입력, 마스크 조립 모달로 이어짐 | `mask`, `gmask` | `ui.pattern_bar` |
| `OBJECT` | 오브젝트 | 오브젝트 단위 선택·조작 | | |
| `GRADIENT_BUILDER` | 그라데이션 | 블록 그라데이션 만들기, 다중 그라데이션 모달로 이어짐 | 패턴 문자열 | |
| `COLOR_FILTER` | 색 필터 | 색으로 블록 거르기 | | |
| `PROPERTY_FILTER` | 속성 필터 | 블록 상태 속성으로 거르기 | | |
| `PATTERN` (+ `INVENTORY`, `CREATIVE`, `PALETTE_MANAGER`, `CUSTOM_COLLECTION`) | 패턴 편집기 | 블록 카탈로그, 즐겨찾기, 미리 만든 패턴, 스포이트 | 패턴 문자열(로컬) | `ui.palette_hub`, `palette.pick_block`, `ui.palette_fits_small_screen` |

## 4. 우측: 활동과 패널

| 활동 | 화면 ID | 하는 일 | 이어지는 모달 | 증거 |
|---|---|---|---|---|
| 살펴보기 | `PROPERTIES` | 바라보는 블록·아이템의 속성과 NBT | `nbt_editor` | `nbt.editor_roundtrip` |
| | `BLOCK_STATE_INSPECTOR` | 블록 상태 값 | | |
| | `REGION_INFO` | 선택 영역 크기·블록 수 | | `palette.count_sphere` |
| | `BLOCK_HISTORY` | 조준한 블록·주변·선택 영역의 변경 기록 찾기와 시간 되돌리기(롤백) | | |
| | `ENTITY_MANAGER` | 고른 엔티티의 값과 자세 | `entity_editor` | `display.place_remove_undo` |
| 라이브러리 | `IO` | 스키매틱 불러오기·저장, 3D 내보내기 | `export`, `schematic_browser` | |
| | `CLIPBOARD` | 클립보드 슬롯, 회전·반전 | `clipboard_history` | `keys.ctrl_c_ctrl_v` |
| | `HISTORY` | 실행 취소 기록, 스냅샷 | | `keys.ctrl_z_undoes` |
| 월드와 작업 | `WORLD` | 시간(시계), 게임 규칙, 능력, 단면 보기. 세부 화면: 침대·농장·몹·서버·플레이어 | | `world.*`, `capabilities.*` |
| | `MONITORING` | 실행 중인 편집 작업, 시스템 상태 | `action_studio`, `job_monitor` | `jobs.monitor_live`, `jobs.cancel_takes_back` |
| AI | `AI` | AI 대화, 채널 대화(OmniChat), 추천 칩 | | `settings.ai_provider_key` |

목표 배치(9절 2번, 12번): 살펴보기 = 바라보는 블록, 영역 정보, 엔티티. 라이브러리 = 스키매틱(`IO`), 클립보드, 기록(내 작업 + 월드 변경). 월드와 작업 = 월드, 작업. AI = AI. 건축 레시피는 없앱니다.

도크 그룹에 들지 않고 다른 길로만 여는 패널:

- `NBT_EDITOR`, `BLOCK_VIEWPORT_3D`: 인벤토리 문맥 메뉴와 명령 팔레트 키워드로만 엽니다.
- `SETTINGS`: 패널이 아니라 설정 모달을 엽니다.
- `BRUSH`/`TERRAIN`, `CREATIVE`/`INVENTORY`: 둘씩 같은 화면을 씁니다.

명령 팔레트 키워드(`BuildPaliSubScreenRouter`)는 패널 하나에 별칭을 여러 개 둡니다. 예: `jobs`, `job`, `task`, `tasks`, `monitoring`, `system`, `system`은 모두 `MONITORING`을 엽니다.

## 5. 모달

모달은 에디터 화면 위에 뜨고, 뒤를 어둡게 덮습니다. 도크가 모달 위로 그려지면 안 됩니다.

| 화면 ID | 이름 | 하는 일 | 여는 곳 | 증거 |
|---|---|---|---|---|
| `command_palette` | 명령 팔레트 (목표: 팝업, 0절) | 명령·화면 검색과 실행. ↑↓ 고르기, Enter 실행, Tab 자동완성, Esc 닫기 | Ctrl+P, 상단바 검색 칸 | `ui.every_panel_and_modal_opens` |
| `settings` | 설정 | 6절 | 상단바 | `settings.pages_apply`, `settings.survives_resize` |
| `pattern` | 패턴 | 블록 패턴 고르기·만들기 | 상단바, 재료 칸 | `ui.every_panel_and_modal_opens` |
| `keybind_sheet` | 단축키 표 | 단축키 모아 보기 | F1, 상단바 도움말 | `ui.every_panel_and_modal_opens` |
| `job_monitor` | 작업 모니터 | 내 편집 작업(서버가 초당 두 번 보고) | 작업 패널 | `ui.every_panel_and_modal_opens` |
| `schematic_browser` | 스키매틱 목록 | 저장된 스키매틱 찾기·불러오기 | 라이브러리 | `ui.every_panel_and_modal_opens` |
| `decision` | 확인 | 되돌릴 수 없는 작업의 확인/취소 | 여러 곳 | `ui.every_panel_and_modal_opens` |
| `picker` | 선택기 | 긴 목록에서 하나 고르기(검색, 왼쪽 그룹, 아이콘 격자) | 브러시·도형·나무·구조물·바이옴 | `ui.brush_picker` |
| `section` | 섹션 창 (목표: 도크로 포커스, 0절) | 3절의 섹션 하나를 작은 창으로 | 명령 팔레트, 좌측 도구 | |
| `mask_builder` | 마스크 조립 | 조건 묶음으로 마스크 만들기 | 마스크 입력 칸 | |
| `block_replace` | 블록 치환 | 바꿀 블록 쌍을 보며 치환 | 채우기 섹션 | |
| `deform_studio` | 변형 스튜디오 | 수식으로 선택 영역 변형 | 채우기 섹션 | |
| `scatter_studio` | 흩뿌리기 스튜디오 | 식생·오브젝트 흩뿌리기 설정 | 채우기 섹션 | |
| `multi_gradient` | 다중 그라데이션 | 여러 색 구간 그라데이션 | 그라데이션 섹션 | |
| `clipboard_history` | 클립보드 기록 | 최근 복사본 보기·되살리기 | 클립보드 패널 | |
| `export` | 내보내기 | 3D·스키매틱 여러 형식으로 | 라이브러리 | |
| `nbt_editor` | NBT 편집기 | NBT와 블록 상태 깊이 보기·고치기 | 속성 패널 | |
| `entity_editor` | 엔티티 NBT | 고른 엔티티의 NBT 직접 입력 | 엔티티 패널 | |
| `action_studio` | 매크로 | 매크로 녹화·재생, 단계 편집. 서버에 저장된 매크로를 그대로 보여 주고 바꿀 때는 `custom macro` 명령을 보냄 | 작업 패널 | `ui.macro_window` |

설정 모달 위에는 하위 모달(색 고르기, 단축키 입력 대기, 기본값 되돌리기 확인)이 한 겹 더 뜹니다.

## 6. 설정 페이지

바꾸면 실제로 무언가 달라지는 항목만 둡니다. Core·AI 설정은 설정 파일에 쓰고, 싱글플레이에서만 `/bp system reload`, `/bp ai reload`를 보냅니다.

| 순서 | 페이지 | 내용 |
|---|---|---|
| 1 | 건축 도구 | 미리보기(고스트, 덮어쓸 블록 표시, 단순화 기준), 격자 맞추기 |
| 2 | 카메라 및 시점 | 비행 속도, 조작 방식과 왼쪽·오른쪽 바꾸기, 끌기별 버튼, 시점 반전 |
| 3 | 단축키 설정 | 조작 방식, 키별 바꾸기, 닫기 키 |
| 4 | UI 및 테마 | 에디터 배율, 테마 색(`EditorStyle`)과 주고받기, 움직임 속도, 큰 수 표기 |
| 5 | 레이아웃 | 도구 표시, "항상 전부 보기", 섹션 여는 곳(도크 / 팝업), "닫을 때 열려 있던 창 다시 열기", 메뉴 바, 작업 공간 배치와 주고받기, 동적 바로가기 |
| 6 | AI | 로컬 모델과 주소, 창의성, 자동 실행 |
| 7 | 성능 | 틱 예산, 기록 수 |
| 8 | 모듈 정보 | 조작 방식 고르기 다시 열기, 튜토리얼 |

| ID | 동작 | 증거 | 관련 코드 |
|---|---|---|---|
| GS-SET-01 | 설정 하나는 한 줄이다: 왼쪽에 이름과 설명, 오른쪽 끝에 조절 칸. 폭이 모자라면 조절 칸이 이름 아래로 내려간다. 비슷한 설정은 제목 아래 묶인다 | 수동 | `SettingRows` |
| GS-SET-02 | 바꾼 것은 확인 버튼 없이 바로 적용되고 저장된다 | `settings.pages_apply` | `SettingRows` |
| GS-SET-03 | 기본값과 다른 설정은 왼쪽에 강조색 막대가 생기고, 그 줄의 되돌리기 버튼이 그 설정만 기본값으로 돌린다 | 수동 | `SettingRows`, `ImGuiSettingsPanel` |
| GS-SET-04 | 창 위의 검색은 모든 페이지의 이름·설명·묶음 제목에서 찾아 페이지 이름과 함께 보이고, 같은 말로 단축키를 찾으러 갈 수 있다 | 수동 | `ImGuiSettingsPanel`, `SettingRows` |
| GS-SET-05 | '바뀐 것만'을 켜면 기본값과 다른 설정만 모든 페이지에서 모아 보인다 | 수동 | `ImGuiSettingsPanel`, `SettingRows` |
| GS-SET-06 | 단축키 표는 동작과 키 두 칸이다. 긴 동작 이름은 칸 너비에 맞춰 줄을 바꾸고, 키가 둘이면 한 줄에 함께 적는다. 설정의 단축키 화면은 기본 키와 보조 키를 두 칸에 나눠 보이고, 창이 좁아 동작 이름이 단어 중간에서 잘릴 때는 한 칸에 모은다. 버튼의 글자는 접히지 않는다 | 수동 | `ImGuiOverlayPanels` |

## 7. 뷰포트 상호작용

| 동작 | 입력 | 결과 | 증거 |
|---|---|---|---|
| 상자 선택 | 끌기 / 면 끌기 | 새 선택 / 면 늘이기·줄이기 | `mouse.box_select_drag`, `mouse.box_face_resize` |
| 기즈모 이동 | 화살표 끌기, G | 선택 이동, Alt+끌기는 쌓기. 좌측 도크의 '엔티티 포함'을 켜면 엔티티도 함께 | `gizmo.drag_move_negative`, `gizmo.alt_drag_stacks`, `entities.brush_and_gizmo` |
| 기즈모 회전·반전 | 고리 끌기, R / Shift+R, Ctrl+F | 90도 회전·반전 | `gizmo.ring_rotate`, `gizmo.flip_inplace` |
| 밀어내기·깎기 | 면 끌기, E | 면 밀어내기 / 깎기 | `gizmo.extrude_out`, `gizmo.extrude_carve` |
| 뷰포트 선택 바 | 선택 영역이 있을 때 뷰포트 아래 가운데 | 채우기·비우기·바꾸기·속 비우기·벽·잘라내기·복사·붙여넣기·선택 해제, 더 보기(애니메이션 다시 짓기, 선택 영역 엔티티 지우기). 뷰포트 문맥 메뉴는 두지 않고, 기즈모 우클릭과 끌지 않은 면 클릭은 아무것도 바꾸지 않는다 | `mouse.handle_menu_and_click` |
| 스포이트 | (도구별) | 바라본 블록을 상태까지 재료로 | `mouse.eyedropper_takes_state`, `mouse.eyedropper_and_click_replace` |
| 편집 카메라 | 이동 키, T(순간이동), Backspace(돌아오기) | 플레이어와 떨어진 카메라 | `camera.editor_cam_moves_view`, `camera.t_teleports_player` |
| 저장한 시점 | | 시점 저장·복원 | `views.saved_view_round_trip` |
| 메모 | | 월드에 핀 꽂고 그리기 | `annotations.pin_and_draw` |

### 고스트·미리보기 표시 규칙 [정함] (2026-12-01)

뷰포트 위에 그리는 미리보기는 표시 방식 하나에 뜻 하나입니다.

| 방식 | 뜻 | 쓰는 곳 | 색 |
|---|---|---|---|
| 실제 블록 고스트 (반투명 텍스처) | **놓일 것** | 도형, 브러시, 붙여넣기, 끌어 옮기기·복제, 글자, 나무·지물, 구조물, 그라데이션, 멀티플레이 튜토리얼 | 블록 자체 |
| 색 고스트 (단색 칸) | **상태** | 지워질 곳, 땅 보호로 건너뛸 곳, 겹쳐 덮어쓸 곳, 검증 결과(틀림·빠짐·맞음), 마술봉·마스크가 고를 곳, 조각 미리보기 | 고정 의미 색 |
| 테두리 (선·외곽) | **범위** | 선택 영역, 붙여넣기 상자, 편집할 수 있는 땅, 브러시 반경, 서버 한도, 모양 있는 선택의 겉면 | 테마 색 |

- **의미 색은 테마와 상관없이 고정**입니다(`EditorFixedColors`): 지움 빨강, 건너뜀 회색, 덮어씀 노랑, 검증의 틀림 빨강·빠짐 주황·맞음 초록. 색맹을 위해 상태 색에는 무늬도 둡니다(지움은 X, 건너뜀은 빗금). 범위 테두리는 테마 색(`PreviewPalette`)을 씁니다.
- **겹쳐 덮어쓸 곳**: 결과가 이미 있는 블록(공기가 아닌 칸)을 바꾸는 칸은 블록 고스트 위에 옅은 노란 테두리를 둡니다. 기본 켜짐, 설정에서 끔.
- **함께 보일 때**: 상태가 놓일 것보다 앞섭니다. 땅 보호로 건너뛸 칸은 블록 고스트 대신 회색 빗금 칸으로, 지워질 칸은 빨간 X 칸으로 보입니다.
- **가려짐**: 테두리는 벽 뒤로 흐리게 비칩니다(`SeeThroughLines`). 블록 고스트와 색 고스트는 지형에 가려집니다.
- **큰 고스트**: 칸 수가 한도(설정에서 바꿈)를 넘으면 블록 고스트를 바깥 표면의 단색과 테두리로 바꿔 그립니다. 상태 색은 그대로 둡니다. 바꿔 그리는 동안 상태바에 한 줄로 알립니다.
- **지금 구현과의 차이**: 블록 고스트·테두리·지움 빨간 상자는 있습니다(`GhostMesh`, `SelectionSkin`, `GhostRemovals`). 의미 색은 렌더러마다 따로 정해져 있고(검증, 조각), 건너뜀·덮어씀 표시, 무늬, 큰 고스트 바꿔 그리기는 없습니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| GS-GHOST-01 | 놓일 것(도형, 브러시, 붙여넣기, 끌어 옮기기·복제, 글자, 나무·지물, 구조물, 그라데이션, 멀티플레이 튜토리얼)은 반투명 실제 블록 고스트로 그리고, 고스트 칸은 실제로 놓이는 칸과 같다 | `ghost.matches_placed` | `GhostMesh`, `GhostPreviewRenderer`, `ClipboardPasteGhostRenderer`, `GradientGhost` |
| GS-GHOST-02 | 상태(지워질 곳, 땅 보호로 건너뛸 곳, 겹쳐 덮어쓸 곳, 검증 결과, 마술봉·마스크가 고를 곳, 조각 미리보기)는 고정 의미 색의 단색 칸으로 그린다 | 수동 | `EditorFixedColors`, `GhostRemovals`, `VerificationRenderer`, `SculptPreviewRenderer` |
| GS-GHOST-03 | 범위(선택 영역, 붙여넣기 상자, 편집할 수 있는 땅, 브러시 반경, 서버 한도, 모양 있는 선택의 겉면)는 테마 색 테두리로 그린다 | 수동 | `PreviewPalette`, `SelectionSkin` |
| GS-GHOST-04 | 의미 색은 테마와 상관없이 고정이다: 지움 빨강, 건너뜀 회색, 덮어씀 노랑, 검증의 틀림 빨강·빠짐 주황·맞음 초록 | 수동 | `EditorFixedColors`, `VerificationRenderer` |
| GS-GHOST-05 | 상태 색에는 색맹을 위한 무늬가 있다: 지움은 X, 건너뜀은 빗금 | 수동 | `EditorFixedColors`, `GhostSemanticOverlay`, `GhostRemovals` |
| GS-GHOST-06 | 공기가 아닌 칸을 바꾸는 칸은 블록 고스트 위에 옅은 노란 테두리를 두고, 이 표시는 기본 켜짐이며 설정에서 끈다 | 수동 | `EditorFixedColors`, `GhostMesh`, `EditorSettingsState` |
| GS-GHOST-07 | 상태가 놓일 것보다 앞선다: 땅 보호로 건너뛸 칸은 블록 고스트 대신 회색 빗금 칸, 지워질 칸은 빨간 X 칸으로 보인다 | 수동 | `GhostSemanticOverlay`, `ClientProtectionStore`, `GhostMesh` |
| GS-GHOST-08 | 범위 테두리는 벽 뒤로 흐리게 비친다 | 수동 | `SeeThroughLines`, `SelectionSkin` |
| GS-GHOST-09 | 블록 고스트와 색 고스트는 지형에 가려진다 | 수동 | `GhostMesh`, `GhostRemovals` |
| GS-GHOST-10 | 고스트 칸 수가 한도(설정에서 바꿈)를 넘으면 블록 고스트를 바깥 표면의 단색과 테두리로 바꿔 그리고, 상태 색은 그대로 둔다 | 수동 | `GhostMesh`, `EditorSettingsState` |
| GS-GHOST-11 | 큰 고스트를 바꿔 그리는 동안 상태바에 한 줄로 알린다 | 수동 | `GhostMesh`, `EditorHudRenderer` |
| GS-GHOST-12 | 선택을 끌 때의 블록 미리보기는 이미 불러온 청크의 비지 않은 섹션만 읽고(최대 100만 칸, 블록 5,000개), 청크를 불러오거나 만들지 않는다. 빠진 블록이 있으면 선택의 상자를 함께 그리고 상태바에 알리며, 이동 자체는 선택 전체에 적용된다 | `LoadedCellsTest` | `LoadedCells`, `ShapeBiomeGhostHelper`, `SelectionBoxRenderer`, `ClipboardGhostStore` |

## 8. 단축키 (기본값)

범위가 "전역"인 키는 에디터 밖 게임 화면에서도, "에디터"인 키는 에디터 안에서만 동작합니다.

기본값은 `BuildPaliKeybindingManager`가 정하고, 에디터 안 뷰포트 키가 하는 일은 `EditorKeyActions`가 정합니다(텍스트 칸에 포커스가 있으면 받지 않음).

| ID | 동작 | 범위 | 키 | 증거 | 관련 코드 |
|---|---|---|---|---|---|
| GS-KEYMAP-01 | 명령 팔레트를 열고 Esc로 닫는다 | 전역 | Ctrl+P, Ctrl+Shift+P | `row.keys.palette_open_close` | `BuildPaliKeybindingManager`, `BuildPaliEditorScreen` |
| GS-KEYMAP-02 | 선택 추가 | 전역 | Alt+S | 수동 | `BuildPaliKeybindingManager`, `GuiEventHandler` |
| GS-KEYMAP-03 | 도구 프리셋 1–5 | 전역 | Alt+1 – Alt+5 | 수동 | `BuildPaliKeybindingManager`, `GuiEventHandler` |
| GS-KEYMAP-04 | 자유 카메라 켜기·끄기, 카메라 위치로 순간이동 / 카메라를 플레이어에게 돌려보내기 | 에디터 | F4, Shift+T / Backspace | `row.keys.f4_camera_flight` | `EditorKeyActions`, `GuiEventHandler`, `EditorCameraManager` |
| GS-KEYMAP-05 | 단축키 표를 열고 닫는다 | 전역 | F1 | `row.keys.f1_key_sheet` | `BuildPaliKeybindingManager`, `BuildPaliEditorScreen` |
| GS-KEYMAP-06 | 실행 취소 / 다시 실행 | 에디터 | Ctrl+Z / Ctrl+Y, Ctrl+Shift+Z | `row.keys.undo_redo` | `EditorKeyActions`, `BuildPaliKeybindingManager` |
| GS-KEYMAP-07 | 복사 / 잘라내기 / 붙여넣기, 클립보드 회전 / 역회전 | 에디터 | Ctrl+C / Ctrl+X / Ctrl+V, Ctrl+R / Ctrl+Shift+R(R / Shift+R도 됨). 붙여넣기 키는 미리보기만 띄우고, 놓는 것은 클릭이다. 미리보기가 떠 있을 때 다시 눌러도 놓지 않고, 선택을 해제해도 미리보기의 블록은 남는다 | `row.keys.copy_rotate_cut_paste`, `keys.ctrl_c_ctrl_v`, `clipboard.paste_needs_a_preview` | `EditorKeyActions`, `BuildPaliKeybindingManager` |
| GS-KEYMAP-08 | 커서가 기즈모 화살표·고리에 있으면 선택 영역 블록을, 아니면 클립보드를 반전 | 에디터 | Ctrl+F | `row.keys.ctrl_f_flips_on_arrow` | `EditorKeyActions`, `SelectionGrabHandler` |
| GS-KEYMAP-09 | 자유 카메라가 선택 영역을 화면에 담는다 | 에디터 | F 또는 . | `row.keys.period_frames_selection` | `EditorKeyActions`, `EditorCameraManager` |
| GS-KEYMAP-10 | 선택 해제 | 에디터 | Alt+A | `row.keys.alt_a_deselects` | `EditorKeyActions`, `SelectionCommandHelper` |
| GS-KEYMAP-11 | 누르는 동안 정밀 확대 | 에디터 | C | `row.keys.c_hold_zooms` | `PrecisionZoom`, `BuildPaliKeybindingManager` |
| GS-KEYMAP-12 | 기즈모 잡기 / 밀어내기, 잡는 중 축 고정, Enter로 놓기, Esc로 취소 | 에디터 | G / E, X / Y / Z | `row.keys.g_grab_x_enter` | `EditorKeyActions`, `SelectionGrabHandler` |
| GS-KEYMAP-13 | 격자 맞추기 0.5 → 1 → 2 → 4 순환 | 에디터 | Ctrl+G | `row.keys.ctrl_g_ctrl_o_cycle` | `EditorKeyActions`, `EditorState` |
| GS-KEYMAP-14 | 다음 / 이전 영역으로 포커스 (비입력 시 Ctrl+0~3 직접 이동 포함) | 에디터 | F6 / Shift+F6 | `row.keys.text_input_and_focus_zones` | `FocusManager`, `BuildPaliEditorScreen`, `BuildPaliKeybindingManager` |
| GS-KEYMAP-15 | 조작 방식은 기본과 Blender 둘이고, 하나를 고르면 키와 마우스가 함께 바뀌며 하나씩 바꾼 키와 버튼도 그 방식의 값으로 돌아간다 | 에디터 | - | `BuildPaliKeybindingManagerTest` | `KeymapPresetManager`, `ViewportBindings` |
| GS-KEYMAP-16 | 기본 방식은 왼쪽 드래그로 시점을 돌리고 오른쪽 버튼으로 도구를 쓴다. 왼쪽·오른쪽 바꾸기를 켜면 둘의 버튼이 서로 바뀐다 | 에디터 | - | `ViewportBindingsTest`, `mouse.control_schemes` | `ViewportBindings`, `BuildPaliEditorScreen` |
| GS-KEYMAP-17 | 어느 방식에서도 기즈모 손잡이는 왼쪽 버튼으로 잡고 놓으며, 잡는 중의 오른쪽 버튼은 취소다. 기본 방식에서 도구 없이 왼쪽 클릭하면 그 자리의 것을 고른다 | 에디터 | - | `mouse.control_schemes` | `BuildPaliEditorScreen`, `SelectionGrabHandler` |
| GS-KEYMAP-18 | 에디터는 오른쪽 Shift로 열고, 같은 키나 Esc로 닫는다. Axiom이 함께 있으면 여는 키의 처음 값은 B다. 닫는 키는 설정에서 바꾼다 | 전역 | 오른쪽 Shift | 수동 | `GuiEventHandler`, `EditorSettingsState`, `BuildPaliEditorScreen` |

조합 키로 서로 구분되지만, 수식 키 없는 글자 키(R, F, C, G, E, X, Y, Z)가 많습니다. 텍스트 칸에 포커스가 있을 때 이 키를 누가 받는지는 9절에서 정합니다.

## 9. 사용자 관점 검토 항목

구현을 옮겨 적다 보니 보인 것들입니다. 하나씩 정한 뒤 이 절을 각 화면의 규칙으로 옮깁니다.

1. ~~**사용자에게 보이는 구조**~~ → 0절에서 정함.
2. **겹치는 화면** **[정함]** (2026-12-01):
    - **'바라보는 블록' 패널 하나**: 속성(`PROPERTIES`), 블록 상태(`BLOCK_STATE_INSPECTOR`), 3D 검사기(`BLOCK_VIEWPORT_3D`)를 살펴보기의 한 패널로 합칩니다. 기본은 이름·위치·블록 상태와 빠른 전환, 블록 엔티티면 요약과 '편집'(12번의 창). 고급은 물성 값(경도·폭발 저항·밝기·불투명), 선택 영역에서 같은 블록 찾기, NBT 트리. 디스플레이 엔티티 칸은 12번대로 엔티티 패널로 갑니다.
    - **'기록' 패널 하나, 두 부분**: 라이브러리의 '기록' 위쪽은 내 작업(실행 취소 단계, 스냅샷), 아래쪽(고급)은 월드 변경 기록(`BLOCK_HISTORY`: 조준한 블록·주변·선택 영역의 변경 찾기와 시간 되돌리기). 되돌리기를 한 곳에서 찾습니다. 살펴보기에서는 빠집니다.
    - **건축 레시피 없앰**: 미리 만든 건축물 목록은 설계 원칙 2에 어긋나므로 목표 화면에 두지 않습니다. 레시피 서버 명령과 `RECIPE_VIEWER` 패널 종류도 없앴습니다(2026-12-13).
    - **영역 정보는 역할 나누기**: 좌측 선택 섹션은 크기 한 줄과 늘이기·줄이기 같은 조작만, 우측 '영역 정보'는 중심·Pos1/2·블록 분포 같은 살펴보기만 맡습니다.
    - **내부에서만 겹치는 것**: `BRUSH`/`TERRAIN`은 빠른 도구(조각·지형)로, `CREATIVE`/`INVENTORY`/`PALETTE_MANAGER`/`CUSTOM_COLLECTION`/`PATTERN`은 재료 창으로, `NBT_EDITOR`는 12번의 편집 창으로 정리됩니다. 모달만 여는 `SETTINGS` 패널은 없앱니다(설정은 상단바와 명령 팔레트로). 작업 모니터 중복은 0절에서 정함.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-DUP-01 | 속성, 블록 상태, 3D 검사기는 살펴보기의 '바라보는 블록' 패널 하나에 있다 | 수동 | `EditorScreenId`, `ImGuiRightPanels` |
    | GS-DUP-02 | '바라보는 블록'의 기본은 이름·위치·블록 상태와 빠른 전환이고, 블록 엔티티면 요약과 '편집'이 나온다 | 수동 | `ImGuiRightPanels` |
    | GS-DUP-03 | '바라보는 블록'의 고급은 물성 값(경도·폭발 저항·밝기·불투명), 선택 영역에서 같은 블록 찾기, NBT 트리다 | 수동 | `ImGuiRightPanels` |
    | GS-DUP-04 | 라이브러리의 '기록' 패널 위쪽은 내 작업(실행 취소 단계, 스냅샷), 아래쪽(고급)은 월드 변경 기록(찾기와 시간 되돌리기)이다 | 수동 | `ImGuiRightPanels`, `EditorScreenId` |
    | GS-DUP-05 | 월드 변경 기록은 살펴보기에 따로 나오지 않는다 | 수동 | `EditorScreenId` |
    | GS-DUP-06 | 미리 만든 건축물 목록(건축 레시피)은 GUI 목표 화면에 없다 | 수동 | `EditorScreenId`, `PaletteCatalog` |
    | GS-DUP-07 | 좌측 선택 섹션은 영역 크기 한 줄과 늘이기·줄이기 같은 조작만 보여 준다 | 수동 | `ImGuiToolOptionsPanel`, `ImGuiLayoutBoard` |
    | GS-DUP-08 | 우측 '영역 정보'는 중심, Pos1/Pos2, 블록 분포 같은 살펴보기만 보여 준다 | 수동 | `ImGuiRightPanels` |
    | GS-DUP-09 | 설정을 여는 패널은 없고, 설정은 상단바와 명령 팔레트로 연다 | 수동 | `EditorScreenId`, `PaletteCatalog` |

3. **모달인가 도크인가**: 스튜디오 모달 5개(치환·변형·흩뿌리기·다중 그라데이션·매크로)와 섹션 창은 작업 중에 월드를 보면서 써야 할 수도 있습니다. 패널 띄우기는 없애기로 했으므로(0절) 선택지는 섹션, 팝업, 모달, 창입니다. **[정함]** 아래 표대로.

    기준:
    - **섹션**: 선택 영역에 할 일의 한 갈래이고, 입력이 몇 개뿐인 것
    - **팝업**: 하나 고르면 끝나는 것
    - **모달**: 정해야 다음으로 가는 것, 되돌릴 수 없는 것, 값을 정해 돌려주고 끝나는 것
    - **창**: 월드를 보면서 값을 조절하는 것, 작업하면서 옆에 두고 보는 것. 뷰포트 오른쪽 위에 열리고 끌어서 옮길 수 있으며, 도크에 붙지 않습니다.

    | 화면 | 지금 | 제안 | 이유 |
    |---|---|---|---|
    | 블록 치환 | 모달 | 섹션(채우기의 '바꾸기' 고급) | 채우기 섹션의 바꾸기와 하는 일이 같고, 반경 옵션 하나가 더 있음 |
    | 변형 스튜디오 | 모달 | 창 | 수식을 고치며 미리보기를 월드와 함께 봄 |
    | 흩뿌리기 스튜디오 | 모달 | 창 | 블록 목록과 비율을 고치며 결과를 봄 |
    | 다중 그라데이션 | 모달 | 창 | 색 구간을 고치며 미리보기 막대와 월드를 봄 |
    | 매크로 | 모달 | 창 | 동작을 기록하는 동안 다른 작업을 함 |
    | 자세 | 모달 | 엔티티 패널(살펴보기) | 12번에서 정함 |
    | NBT 편집기 | 모달 | 창('엔티티 NBT'·'블록 엔티티 편집'으로 나눔) | 12번에서 정함 |
    | 단축키 표 | 모달 | 창 | 작업하면서 옆에 두고 봄 |
    | 선택기 | 모달 | 팝업 | 하나 고르면 끝 |
    | 클립보드 기록 | 모달 | 팝업 | 하나 골라 되살리면 끝 |
    | 패턴(재료 창) | 모달 | 창 | 여러 블록과 비율을 편집하며 월드에 칠해 봄. 재료 칸을 누르면 열림 |
    | 마스크 조립 | 모달 | 모달 | 조건을 다 정해 칸에 돌려주고 끝. 바깥 클릭으로 닫히면 만든 것을 잃음 |
    | 스키매틱 목록 | 모달 | 모달 | 하나를 골라 불러오기까지 정함 |
    | 내보내기 | 모달 | 모달 | 형식과 파일을 정해야 끝 |
    | 설정 | 모달 | 모달 | 바꾼 것은 바로 적용됨 |
    | 확인 | 모달 | 모달 | 되돌릴 수 없는 작업 앞 |
    | 명령 팔레트 | 모달 | 팝업 | 0절에서 정함 |
    | 섹션 창 | 모달 | 도크 포커스 / 팝업 | 0절에서 정함 |
    | 작업 모니터 | 모달 | 없앰 | 0절에서 정함(패널로 합침) |

    창의 규칙 [정함]:
    - **여러 개를 함께** 열 수 있습니다. 같은 창은 하나만 열리고, 이미 열린 창을 다시 열면 맨 앞으로 옵니다.
    - 클릭한 창이 맨 앞으로 오고 키보드 포커스를 받습니다. Esc는 포커스가 있는 창 하나만 닫습니다.
    - 새 창은 앞 창과 겹치지 않게 조금씩 비켜 열립니다. 창은 뷰포트 밖(도크 위)으로 끌 수 없습니다.
    - 에디터를 다시 열 때 창을 복원할지는 설정 **"닫을 때 열려 있던 창 다시 열기"**(레이아웃 페이지)로 정합니다. 끄든 켜든 창마다 위치와 입력하던 값은 기억합니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-WIN-01 | 위에 뜨는 화면의 종류는 위 표대로다: 명령 팔레트·선택기·클립보드 기록·섹션 팝업은 팝업, 설정·마스크 조립·스키매틱 목록·내보내기·확인은 모달, 패턴·단축키 표·변형·흩뿌리기·다중 그라데이션·매크로·엔티티 편집·블록 엔티티 편집은 창 | `EditorScreenIdTest` | `EditorScreenId`, `ImGuiWindowManager` |
    | GS-WIN-02 | '바꾸기'는 좌측 도크 맨 위에 채우기/바꾸기 칸을 연다: 무엇을(마스크), 무엇으로(빈칸이면 지금 재료). 설정이 켜져 있으면 같은 칸이 팝업으로 열린다 | `ui.windows_show_current_values` | `ImGuiOverlayPanels`, `BuildPaliEditorScreen` |
    | GS-WIN-03 | 창은 뷰포트 오른쪽 위에 열리고 끌어서 옮길 수 있으며 도크에 붙지 않는다 | 수동 | `ImGuiWindowManager` |
    | GS-WIN-04 | 창은 여러 개를 함께 열 수 있고, 모달이 열려도 밑의 창은 닫히지 않는다 | `ImGuiWindowManagerTest`, `ui.window_stack_and_escape` | `ImGuiWindowManager` |
    | GS-WIN-05 | 같은 창은 하나만 열리고, 이미 열린 창을 다시 열면 맨 앞으로 온다 | 수동 | `ImGuiWindowManager` |
    | GS-WIN-06 | 클릭한 창이 맨 앞으로 오고 키보드 포커스를 받는다 | 수동 | `ImGuiWindowManager`, `BuildPaliEditorScreen` |
    | GS-WIN-07 | Esc는 팝업, 모달, 포커스가 있는 창 순서로 한 번에 하나만 닫는다 | `ImGuiWindowManagerTest`, `ui.window_stack_and_escape` | `ImGuiWindowManager`, `BuildPaliEditorScreen` |
    | GS-WIN-08 | 새 창은 앞 창과 겹치지 않게 조금씩 비켜 열린다 | `ImGuiWindowManagerTest` | `ImGuiWindowManager` |
    | GS-WIN-09 | 창은 뷰포트 밖(도크 위)으로 끌 수 없다 | 수동 | `ImGuiWindowManager` |
    | GS-WIN-10 | 설정 "닫을 때 열려 있던 창 다시 열기"(레이아웃 페이지)를 켜면 에디터를 다시 열 때 그 창들이 다시 열린다 | `ImGuiWindowManagerTest` | `ImGuiWindowManager`, `EditorSettingsState`, `BuildPaliEditorScreen` |
    | GS-WIN-11 | 다시 연 창은 설정과 상관없이 마지막 위치에 열린다 | `ImGuiWindowManagerTest` | `ImGuiWindowManager` |
    | GS-WIN-12 | 다시 연 창은 설정과 상관없이 입력하던 값을 유지한다 | 수동 | `ImGuiWindowManager`, `ImGuiOverlayPanels` |
    | GS-WIN-13 | 마스크 만들기 창은 연 곳의 마스크를 보여 주고 거기에 적용한다: 브러시 옵션에서 열면 브러시 마스크, 그 밖에는 모든 편집에 걸린 마스크(명령으로 정한 것도) | `ui.windows_show_current_values` | `ImGuiOverlayPanels`, `MaskRecipe`, `ServerEditorActionHandler` |
    | GS-WIN-14 | 변형 창은 변형 브러시와 같은 수식을, 흩뿌리기 창은 지금 재료의 블록과 비율을 보여 주고 고친다 | `ui.windows_show_current_values` | `ImGuiOverlayPanels`, `CurrentMaterial`, `EditorState` |
    | GS-WIN-15 | 저장한 변형 수식과 거치대 자세는 게임을 다시 켜도 남는다 | 수동 | `EditorSettingsState`, `EditorSettingsDtoMapper`, `ImGuiOverlayPanels` |
    | GS-WIN-16 | 블록 엔티티 편집 창은 열 때 가리킨 블록만 고치고, 표지판이면 적힌 글이 채워져 있다. NBT 칸에는 그 대상의 데이터만 보인다 | `ui.windows_show_current_values` | `ImGuiOverlayPanels`, `NbtViewStore`, `EditCommandHelper` |

4. **글자 키의 주인** **[정함]** (2026-12-01):
    - **포커스 하나가 받음**: 키는 키보드 포커스를 가진 곳 하나가 받습니다. 순서는 텍스트 칸 → 팝업 → 모달 → 창 → 도크 → 뷰포트입니다.
    - **편집 키는 텍스트 입력 중이 아니면 동작**: 도크의 버튼을 누른 뒤나 창을 클릭한 뒤에도 R·G·E 같은 편집 키(8절 '에디터' 범위)는 그대로 동작합니다. 모달이 열려 있으면 편집 키는 꺼집니다.
    - **텍스트 입력 중에는 Ctrl·Alt 조합과 F키만 단축키**: Ctrl+P, Alt+1~5, F1, F6/Shift+F6만 단축키로 받습니다. 글자, Shift+글자(Shift+T 포함), 숫자, Backspace는 입력입니다. Ctrl+C/X/V/Z/Y/A는 텍스트 편집입니다.
    - **입력 칸의 Enter·Esc·Tab**: Enter는 값을 적용하고 포커스를 뷰포트로 돌려 바로 편집 키를 쓸 수 있게 합니다. Esc는 고치던 값을 되돌리고 포커스만 풀며, 창이나 에디터를 닫지 않습니다(한 번 더 누르면 0절의 닫기 순서). Tab은 다음 칸입니다.
    - **E 키**: 에디터는 화면을 띄운 상태라 Minecraft 인벤토리 키와 부딪히지 않습니다. 바꿀 것 없음.
    - **구현 메모**: 지금은 텍스트 포커스 검사가 세 핸들러(`MainScreenGlobalKeyHandler`, `MainScreenGizmoKeyHandler`, `MainScreenInputCoordinator`)에 흩어져 있고, 기준도 `textInputFocused()`와 `AiChatView.isChatInputFocused()` 둘입니다. 한 곳의 판단으로 모읍니다. ImGui에서는 "키보드를 점유함"(`WantCaptureKeyboard`)이 아니라 "텍스트 입력 중"(`WantTextInput`)으로 판단해야 합니다. 앞의 것은 창이나 도크에 포커스만 있어도 참이 되어 편집 키를 막습니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-KEY-01 | 키는 키보드 포커스를 가진 곳 하나가 받고, 순서는 텍스트 칸, 팝업, 모달, 창, 도크, 뷰포트다 | 수동 | `BuildPaliEditorScreen`, `ImGuiInputBridge`, `ImGuiWindowManager` |
    | GS-KEY-02 | 텍스트 입력 중이 아니면 도크 버튼을 누른 뒤나 창을 클릭한 뒤에도 편집 키(8절 '에디터' 범위)가 동작한다 | 수동 | `BuildPaliEditorScreen`, `ImGuiInputBridge` |
    | GS-KEY-03 | 모달이 열려 있으면 편집 키는 동작하지 않는다 | 수동 | `BuildPaliEditorScreen`, `ImGuiWindowManager` |
    | GS-KEY-04 | 텍스트 입력 중에는 Ctrl+P, Alt+1~5, F1, F6/Shift+F6만 단축키로 받는다 | `row.keys.text_input_and_focus_zones` | `BuildPaliEditorScreen`, `ImGuiInputBridge`, `BuildPaliKeybindingManager` |
    | GS-KEY-05 | 텍스트 입력 중 글자, Shift+글자(Shift+T 포함), 숫자, Backspace는 입력으로 간다 | 수동 | `BuildPaliEditorScreen`, `ImGuiInputBridge` |
    | GS-KEY-06 | 텍스트 입력 중 Ctrl+C/X/V/Z/Y/A는 에디터 동작이 아니라 텍스트 편집이다 | 수동 | `BuildPaliEditorScreen`, `ImGuiInputBridge` |
    | GS-KEY-07 | 입력 칸에서 Enter는 값을 적용하고 포커스를 뷰포트로 돌려 바로 편집 키를 쓸 수 있게 한다 | 수동 | `ImGuiWidgets`, `BuildPaliEditorScreen` |
    | GS-KEY-08 | 입력 칸에서 Esc는 고치던 값을 되돌리고 포커스만 풀며, 창이나 에디터를 닫지 않는다 | 수동 | `BuildPaliEditorScreen`, `ImGuiWidgets` |
    | GS-KEY-09 | 입력 칸에서 Tab은 다음 칸으로 간다 | 수동 | `ImGuiWidgets` |
    | GS-KEY-10 | 텍스트 입력 중인지는 한 곳에서 ImGui의 "텍스트 입력 중"(`WantTextInput`)으로 판단하고, "키보드를 점유함"(`WantCaptureKeyboard`)으로 판단하지 않는다 | 수동 | `ImGuiInputBridge`, `BuildPaliEditorScreen`, `EditorCameraFlightHandler`, `PrecisionZoom` |

5. **권한과 서버 상태** **[정함]** (2026-12-01):
    - **에디터 열기 권한 `buildpali.editor`** (기본 OP 레벨 2): 지금은 열기 권한이 없어 누구나 열 수 있습니다. 서버는 이 노드를 권한 요약에 넣고, 없으면 에디터가 열리지 않고 "에디터를 열 권한이 없습니다 (buildpali.editor)" 토스트만 보입니다. 튜토리얼과 초기 설정도 열리지 않습니다. 노드 표는 [서버 관리 가이드](../guides/user-guides/SERVER_ADMIN_GUIDE.md)에 추가합니다.
    - **싱글플레이 주인은 항상 허용**: 치트 허용을 끈 월드에서도 월드 주인은 열기와 모든 기능이 됩니다. LAN으로 열어 들어온 다른 플레이어는 서버 규칙(권한 노드와 OP 레벨)을 따릅니다.
    - **땅 보호 연동 [정함]** (2026-12-01): 개인 땅·개인 월드를 주는 서버를 위해, 편집이 "그 플레이어가 지을 수 있는 곳"에만 들어가게 합니다. 지금 BP에는 땅 보호 연동이 없어 `buildpali.edit`만 있으면 남의 땅도 고칩니다.
      - 서버 설정으로 켭니다(기본 꺼짐). 켜면 편집 작업의 영향 범위를 계산할 때 블록마다 "이 플레이어가 여기 지을 수 있는가"를 물어, 지을 수 없는 블록은 건너뜁니다. 작업 전체를 거절하지 않고 잘라 냅니다.
      - **묻는 곳은 로더마다 다릅니다.** 로더를 가로지르는 공통 창구는 없습니다(2026-12-01 조사). BP는 Logic 쪽에 "보호 검사" 계약 하나를 두고, 플랫폼마다 어댑터를 둡니다.
        - Fabric: Patbox의 Common Protection API(Fabric·Quilt 전용). 이 API를 지원하는 땅 보호 모드만 걸립니다.
        - NeoForge·Forge: 블록 부수기·놓기 이벤트를 그 플레이어 이름으로 보내 땅 보호 모드가 취소하는지 봅니다(확인 필요: 어떤 모드가 이 방식에 답하는지, 큰 편집에서 블록마다 이벤트를 보내는 비용).
        - Paper(포트할 때): 블록 부수기·놓기 이벤트 또는 WorldGuard·PlotSquared 직접 연동.
        - 어댑터가 없거나 보호 모드가 답하지 않으면 잘라 내지 않고, 서버 시작 로그에 "땅 보호 검사: 연결된 곳 없음"을 남깁니다.
      - 결과에 "남의 땅이라 N개 블록을 건너뜀"을 보여 줍니다. 실행 취소 기록에는 실제로 바뀐 블록만 남습니다.
      - 관리자 우회 권한 `buildpali.bypass.protection`(기본 OP 레벨 4).
      - 개인 월드는 권한 모드의 월드별 설정(LuckPerms의 월드 문맥 등)으로 노드를 주는 것을 기본 방법으로 안내합니다. BP의 권한 검사가 그 문맥을 따르는지는 확인 필요.
      - 튜토리얼: 땅 보호가 켜진 서버에서는 튜토리얼의 실제 쓰기도 평소 편집처럼 잘려 들어가므로, 자기 땅 안에서는 `buildpali.tutorial.apply` 없이도 실제로 해 볼 수 있습니다(기능 권한은 필요). `buildpali.tutorial.apply`는 땅 보호가 없는 서버에서 실제 쓰기를 허락하는 권한입니다.
      - GUI: 미리보기에서 건너뛸 블록과 편집할 수 있는 범위를 보여 줍니다(표시 방식은 7절 고스트 규칙).
    - **권한 없는 기능은 보이되 누르면 이유**: 서버가 접속할 때와 권한이 바뀔 때 권한 요약을 보냅니다. 권한 없는 버튼·도구·섹션은 흐리게 자물쇠와 함께 보이고, 누르면 명령을 보내지 않고 필요한 권한(노드 이름)을 알려 줍니다. 숨기지 않으므로 어느 서버에서나 화면 구성이 같습니다. 명령 팔레트도 같은 표시를 합니다.
    - **BuildPali가 없는 서버에서는 에디터를 열지 않음**: 에디터 단축키를 누르면 "이 서버에서는 BuildPali를 쓸 수 없습니다" 토스트만 보입니다. 판단은 서버가 BP 채널을 받는지(`ClientPlayNetworking.canSend`)로 합니다. 설정과 프리셋 관리는 게임 설정 화면 쪽 길로 열 수 있어야 하는지는 따로 정합니다.
    - **서버 한도는 맞추고 이유 표시**: 슬라이더는 지금처럼 한도에서 멈추고(`ServerLimits`), 끝에 한도를 표시합니다. 입력 칸에 한도를 넘는 값을 치면 한도로 맞추고 칸 아래에 "서버 한도 64" 같은 한 줄을 보여 줍니다.
    - **지금 구현과의 차이**: 권한 요약을 보내는 패킷이 없습니다(새로 필요). GUI에는 BP 서버 여부 검사가 없습니다(`canSend`는 core의 썸네일 업로드 한 곳뿐). 바닐라 서버에서 지금 버튼을 누르면 어떻게 되는지는 실행해 보지 않았습니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-PERM-01 | 서버는 에디터 열기 권한 `buildpali.editor`(기본 OP 레벨 2)를 권한 요약에 넣는다 | 수동 | `PermissionSyncService`, `PermissionService` |
    | GS-PERM-02 | `buildpali.editor`가 없으면 에디터가 열리지 않고 "에디터를 열 권한이 없습니다 (buildpali.editor)" 토스트만 보인다 | 수동 | `GuiManager`, `ClientPermissionStore` |
    | GS-PERM-03 | 에디터 열기 권한이 없으면 튜토리얼과 초기 설정도 열리지 않는다 | 수동 | `GuiManager`, `EditorTutorialManager` |
    | GS-PERM-04 | 싱글플레이 월드 주인은 치트 허용을 끈 월드에서도 에디터 열기와 모든 기능이 된다 | 수동 | `PermissionService`, `PermissionSyncService` |
    | GS-PERM-05 | LAN으로 들어온 다른 플레이어는 서버 규칙(권한 노드와 OP 레벨)을 따른다 | 수동 | `PermissionService` |
    | GS-PERM-06 | 서버는 접속할 때와 권한·땅 보호 설정이 바뀔 때 권한 요약을 보내고, 클라이언트는 받은 요약대로 노드마다 허용을 판정한다 | `ClientPermissionStoreTest` | `PermissionSyncService`, `SelectionCustomPayloads`, `ClientPermissionStore` |
    | GS-PERM-07 | 권한 없는 버튼·도구·섹션은 숨기지 않고 흐리게 자물쇠와 함께 보인다 | 수동 | `ClientPermissionStore`, `ImGuiToolsetLauncher`, `ImGuiWidgets` |
    | GS-PERM-08 | 권한 없는 기능을 누르면 명령을 보내지 않고 필요한 권한 노드 이름을 알려 준다 | 수동 | `ClientPermissionStore`, `MainScreenCommandRouter` |
    | GS-PERM-09 | 명령 팔레트도 권한 없는 항목에 같은 자물쇠 표시를 한다 | 수동 | `PaletteCatalog`, `ClientPermissionStore` |
    | GS-PERM-10 | BuildPali가 없는 서버에서는 에디터 단축키를 눌러도 에디터가 열리지 않고 "이 서버에서는 BuildPali를 쓸 수 없습니다" 토스트만 보인다 | 수동 | `GuiManager`, `GuiEditorPackets` |
    | GS-PERM-11 | 슬라이더는 서버 한도에서 멈추고 끝에 한도를 표시한다 | 수동 | `ServerLimits`, `ImGuiWidgets` |
    | GS-PERM-12 | 입력 칸에 서버 한도를 넘는 값을 치면 한도로 맞추고 칸 아래에 "서버 한도 64" 같은 한 줄을 보여 준다 | 수동 | `ServerLimits`, `ImGuiWidgets` |
    | GS-PROT-01 | 땅 보호 연동은 땅 보호 모드가 있으면 저절로 켜지고, 서버 설정으로 끌 수 있다 | `FabricLandProtectionServiceTest`, `protection.on_by_itself` | `BuildPaliConfig`, `FabricLandProtectionService` |
    | GS-PROT-02 | 땅 보호가 켜지면 편집은 그 플레이어가 지을 수 없는 블록만 건너뛰고, 작업 전체를 거절하지 않는다 | `LandProtectionGuardTest` | `LandProtectionGuard`, `FabricWorldAccess`, `FabricLandProtectionService` |
    | GS-PROT-03 | 실행 취소 기록에는 실제로 바뀐 블록만 남는다 | `LandProtectionGuardTest` | `LandProtectionGuard`, `FabricWorldAccess` |
    | GS-PROT-04 | 보호 검사는 Logic의 계약 하나와 플랫폼별 어댑터로 묻고, Fabric은 Common Protection API를 지원하는 땅 보호 모드에 묻는다 | `protection.on_by_itself` | `LandProtectionChecker`, `FabricLandProtectionService` |
    | GS-PROT-05 | 어댑터가 없거나 보호 모드가 답하지 않으면 편집을 잘라 내지 않는다 | `LandProtectionGuardTest` | `FabricLandProtectionService`, `LandProtectionGuard` |
    | GS-PROT-06 | 연결된 보호 모드가 없으면 서버 시작 로그에 "땅 보호 검사: 연결된 곳 없음"을 남긴다 | 수동 | `FabricLandProtectionService` |
    | GS-PROT-07 | 편집 결과에 "남의 땅이라 N개 블록을 건너뜀"을 보여 준다 | 수동 | `SessionEditRunner`, `ShapeCommandExecutor`, `FabricWorldAccess` |
    | GS-PROT-08 | 관리자 우회 권한 `buildpali.bypass.protection`(기본 OP 레벨 4)이 있으면 땅 보호를 건너뛰지 않는다 | `protection.on_by_itself` | `FabricLandProtectionService`, `PermissionSyncService` |
    | GS-PROT-09 | 땅 보호가 켜진 서버에서는 `buildpali.tutorial.apply` 없이도 튜토리얼이 실제로 쓰고, 쓰기는 평소 편집처럼 잘려 들어간다 | `EditorTutorialManagerTest` | `ClientPermissionStore`, `EditorTutorialManager` |
    | GS-PROT-10 | 미리보기에서 땅 보호로 건너뛸 블록과 편집할 수 있는 범위를 보여 준다(7절 고스트 규칙) | 수동 | `GhostSemanticOverlay`, `ClientProtectionStore`, `SelectionCustomPayloads` |
    | GS-PROT-11 | 미리보기는 한 번에 한 변 48칸, 사람마다 1초에 평균 네 번까지만 묻는다. 답을 받지 못한 부분(묻는 중, 한도를 넘어 답이 없음, 48칸을 넘는 나머지)이 선택 안에 있으면 상태바가 "땅 보호 확인 안 됨"이라고 알린다 | `ProtectionPreviewLimitTest`, `ClientProtectionStoreTest` | `ProtectionPreviewLimit`, `ClientProtectionStore`, `ServerEditorActionHandler`, `ImGuiStatusBar` |

6. **처음 쓰는 사람** (2026-12-01). 지금은 첫 실행 안내가 없고 상태바 마우스 안내, F1 단축키 표, 화면마다 제각각인 빈 상태 문구만 있습니다.
    - **[정함] 첫 실행은 조작 방식 하나만**: 에디터를 처음 열면 조작 방식(기본, Blender) 하나만 묻습니다. 고르지 않고 시작하면 기본입니다.
    - **[정함] 설정 파일의 플래그 하나**: 초기 설정을 마치거나 건너뛰면 설정 파일에 완료 표시가 남습니다. 기존 설정 파일을 복사해 오면 이 표시도 따라오므로 초기 설정이 다시 뜨지 않습니다.
    - **[정함] 튜토리얼은 언제나 건너뛸 수 있고, 설정에서 파트별로 다시 엽니다.**
    - **[정함]** 아래도 (2026-12-01):
      - **고르는 즉시 반영**: 고르면 뒤의 에디터에 바로 반영되어 결과를 보면서 고릅니다. 에디터 크기와 도구 옵션 표시는 설정에, AI 연결은 AI 패널을 처음 열 때 있습니다.
      - **이전 버전 사용자**: 완료 표시가 없더라도 설정 파일이 이미 있으면 기존 사용자로 보고 초기 설정을 띄우지 않으며 표시만 남깁니다. 업데이트했다고 설정 화면이 뜨지 않게 하기 위함입니다.
      - **튜토리얼은 실제 에디터 안에서**: 따로 화면을 띄우지 않고, 진행 중인 단계의 자리를 강조하고 말풍선으로 할 일을 알려 줍니다. 파트는 선택, 도형, 브러시, 재료·패턴, 클립보드, 명령어·별칭·프리셋. 파트마다 진행 상태를 기억합니다.
      - **처음 상태가 Axiom에 가까움** — 오른쪽 Shift로 열고 닫기, 왼쪽 드래그 시점 회전과 오른쪽 버튼 도구, 왼쪽 도구 격자와 접힌 오른쪽 도크가 처음 상태이므로 따로 전환하지 않습니다. '둘러보기'는 시점 회전, 블록 집기, 선택, 재료, 도형 편집·실행 취소, 작업 기록을 차례로 안내합니다.
      - **독 접기·펼치기 실습** — 왼쪽 독을 펼쳐 도구를 고르고 접어서 월드를 넓게 봅니다. 오른쪽 독을 펼쳐 작업 정보를 확인한 뒤 다시 접습니다. 패턴 편집 창을 독 위로 끌 때는 독의 펼침 상태와 월드 시점이 유지되는지 확인합니다.
      - 아래 비교 화면에서 바깥쪽은 Axiom이고 중앙의 검색 바와 월드는 BuildPali입니다. 도구 격자 바로 아래에 선택한 도구의 옵션을 두는 배치를 참고합니다. BuildPali 실습은 기존 좌우 독을 사용합니다.

        ![Axiom의 도구와 옵션, 중앙 Minecraft 영역에서 열린 BuildPali](../guides/gui-development/images/axiom-buildpali-viewport.png)

      - **[정함] 멀티플레이 튜토리얼은 고스트까지만**: 서버에서는 튜토리얼의 결과를 고스트 블록(미리보기)으로만 보여 주고 월드에 쓰지 않습니다. 실행 버튼은 "여기서 실제로 하면 이렇게 됩니다"로 바뀌고, 실행 취소처럼 실제 결과가 필요한 단계는 설명으로 대신합니다. 싱글플레이에서는 실제로 고치고, 끝에 튜토리얼이 만든 블록을 되돌릴지 묻습니다.
      - **[정함] 서버장이 허락하면 멀티에서도 실제로**: 권한 노드 `buildpali.tutorial.apply`(기본 OP 레벨 4, 서버장이 권한 모드로 줌)가 있는 플레이어는 서버에서도 튜토리얼 결과를 월드에 씁니다. 실제로 쓰는 단계는 평소 명령과 같은 길로 가므로 그 기능의 권한(`buildpali.edit` 등)도 있어야 하고, 끝에 되돌릴지 묻는 것은 싱글과 같습니다. 노드 표는 서버 관리 가이드에 추가합니다.
      - **초기 설정이 끝나도 튜토리얼을 저절로 시작하지 않습니다.** 끝 화면에서 "기본 튜토리얼 해 보기 / 바로 시작"을 고릅니다.
      - **튜토리얼도 명령으로 엽니다**(설계 원칙 3): 설정, F1 단축키 표, 명령 팔레트, 명령어 모두에서 같은 파트 목록을 엽니다.
      - **빈 상태 문구 규칙**: 사과("없습니다") 대신 무엇을 하면 되는지와 그 행동 버튼. 예: 클립보드가 비었으면 "선택 영역을 Ctrl+C로 복사하면 여기에 쌓입니다"와 '선택 도구' 버튼.
    - **[정함] 실행한 명령 보여 주기(설계 원칙 3)**: 기록 패널의 작업 줄마다 그 명령을 보여 주고, 누르면 복사하거나 명령 팔레트에 넣습니다. 실행 직후 상태바에 명령을 잠깐 보여 주며, 설정에서 끌 수 있습니다. 명령어를 배우는 길이기도 합니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-FIRST-01 | 에디터를 처음 열면 조작 방식 하나만 묻는 화면이 보인다 | `mouse.control_schemes`, 수동 | `ImGuiOverlayPanels`, `EditorSettingsState` |
    | GS-FIRST-02 | 조작 방식을 고르지 않고 시작하면 기본 방식이다 | 수동 | `ImGuiOverlayPanels`, `EditorSettingsState` |
    | GS-FIRST-03 | 초기 설정을 마치거나 건너뛰면 설정 파일에 완료 표시가 남고, 그 설정 파일을 복사해 온 곳에서는 초기 설정이 다시 뜨지 않는다 | 수동 | `EditorConfigPersistenceManager`, `EditorSettingsState`, `ImGuiOverlayPanels` |
    | GS-FIRST-04 | 완료 표시가 없어도 설정 파일이 이미 있으면 기존 사용자로 보고 초기 설정을 띄우지 않으며 완료 표시만 남긴다 | 수동 | `EditorConfigPersistenceManager` |
    | GS-FIRST-05 | 첫 화면의 항목은 조작 방식 하나이고, 나중에 바꾸는 곳을 함께 알려 준다 | 수동 | `ImGuiOverlayPanels`, `KeymapPresetManager` |
    | GS-FIRST-06 | 초기 설정에서 고른 항목은 고르는 즉시 뒤의 에디터에 반영된다 | 수동 | `ImGuiOverlayPanels`, `EditorSettingsState` |
    | GS-FIRST-07 | AI 연결은 AI 패널을 처음 열 때 묻는다 | 수동 | `ImGuiRightPanels` |
    | GS-FIRST-08 | 튜토리얼은 언제나 건너뛸 수 있다(Esc로 닫힘) | `ui.tutorial_parts_and_callout` | `EditorTutorialManager`, `BuildPaliEditorScreen` |
    | GS-FIRST-09 | 설정에서 튜토리얼을 파트별로 다시 연다 | 수동 | `EditorTutorialManager`, `ImGuiOverlayPanels` |
    | GS-FIRST-10 | 튜토리얼은 따로 화면을 띄우지 않고 실제 에디터 안에서 진행 중인 단계의 자리를 강조하고 화면 안의 말풍선으로 할 일을 알려 준다 | `ui.tutorial_parts_and_callout` | `EditorTutorialManager`, `ImGuiOverlayPanels` |
    | GS-FIRST-11 | 튜토리얼 파트는 선택, 도형, 브러시, 재료·패턴, 클립보드, 명령어·별칭·프리셋, 둘러보기이고 단계마다 강조할 자리가 있다 | `EditorTutorialManagerTest` | `EditorTutorialManager` |
    | GS-FIRST-12 | 튜토리얼은 파트마다 진행 상태를 기억한다 | `EditorTutorialManagerTest` | `EditorTutorialManager`, `EditorSettingsState` |
    | GS-FIRST-13 | 처음 상태는 Axiom에 가깝다: 오른쪽 Shift로 열기·닫기, 왼쪽 드래그 시점 회전과 오른쪽 버튼 도구, 왼쪽 도구 격자와 접힌 오른쪽 도크 | `EditorWorkspaceLayoutTest`, `ViewportBindingsTest` | `EditorSettingsState`, `EditorWorkspaceLayout`, `ViewportBindings` |
    | GS-FIRST-14 | 카메라 설정에서 클릭·드래그·휠 조합을 고치고, 레이아웃 설정에서 배치를 처음으로 되돌릴 수 있다 | 수동 | `ImGuiSettingsPanel`, `EditorWorkspaceLayout` |
    | GS-FIRST-15 | 멀티플레이에서 튜토리얼 결과는 고스트 블록으로만 보이고 월드에 쓰지 않는다(`buildpali.tutorial.apply`도 땅 보호도 없을 때) | `EditorTutorialManagerTest` | `ClientPermissionStore`, `EditorTutorialManager` |
    | GS-FIRST-16 | 고스트로만 보일 때 실행 버튼은 "여기서 실제로 하면 이렇게 됩니다"로 바뀌고, 실제 결과가 필요한 단계는 설명으로 대신한다 | 수동 | `EditorTutorialManager`, `ImGuiOverlayPanels` |
    | GS-FIRST-17 | 실제로 쓰는 튜토리얼은 끝에 튜토리얼이 만든 블록을 되돌릴지 묻는다 | 수동 | `EditorTutorialManager` |
    | GS-FIRST-18 | `buildpali.tutorial.apply`(기본 OP 레벨 4)가 있는 플레이어는 서버에서도 튜토리얼 결과를 월드에 쓴다 | `EditorTutorialManagerTest` | `ClientPermissionStore`, `PermissionSyncService`, `EditorTutorialManager` |
    | GS-FIRST-19 | 초기 설정이 끝나도 튜토리얼은 저절로 시작하지 않고, 끝 화면에서 "기본 튜토리얼 해 보기"와 "바로 시작" 중에 고른다 | 수동 | `ImGuiOverlayPanels`, `EditorTutorialManager` |
    | GS-FIRST-20 | 설정, F1 단축키 표, 명령 팔레트, 명령어 모두에서 같은 튜토리얼 파트 목록을 연다 | 수동 | `EditorTutorialManager`, `PaletteCatalog`, `SysCommands` |
    | GS-FIRST-21 | 빈 상태 문구는 사과 대신 무엇을 하면 되는지와 그 행동 버튼을 보여 준다 | 수동 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/imgui/panels` |
    | GS-FIRST-22 | 기록 패널의 작업 줄마다 그 명령이 보이고, 누르면 복사하거나 명령 팔레트에 넣는다 | 수동 | `ImGuiRightPanels`, `MainScreenCommandRouter` |
    | GS-FIRST-23 | GUI에서 실행한 직후 상태바에 그 명령을 보여 주고, 설정에서 끌 수 있다. 보이는 줄은 서버가 실행한 줄 그대로이거나 채팅에 치면 똑같이 되는 줄이다(클릭한 자리는 `at=`으로). 그런 명령이 없는 동작(브러시 칠하기, 올가미)은 보여 주지 않는다 | `tool.shape_shows_the_command_it_is`, `EditorOpCommandTest` | `EditorOpLine`, `GuiEditorPackets`, `EditorOpActionDispatcher` |
    | GS-FIRST-24 | 튜토리얼이 월드에 실제로 쓰는 단계는 평소 명령과 같은 길로 가므로 그 기능의 권한(`buildpali.edit` 등)이 없으면 쓰지 않는다 | 수동 | `EditorTutorialManager`, `MainScreenCommandRouter` |

7. **좁은 화면과 배율** **[정함]** (2026-12-01):
    - **배율은 지금 규칙 유지**: 에디터 배율은 Minecraft GUI 배율과 따로이고 1.0~4.0 소수 배율입니다(`EditorGuiScale`). 자동이면 버튼과 글자를 데스크톱 도구 크기로 두고, 큰 화면에서 남는 자리는 작업 화면에 줍니다(2026-12-28 변경: 960×540 목표는 1080p에서 도크가 화면의 40%를 차지했음).
    - **도크는 지금 규칙 유지**: 폭 130~360, 뷰포트 최소 160. 논리 폭이 720보다 좁으면 도크는 한 번에 하나만 펼칩니다(한쪽을 열면 반대쪽이 접힘). 새로 생긴 창(9절 3번)은 뷰포트보다 커지지 않고, 뷰포트가 좁으면 뷰포트를 덮는 크기로 열립니다.
    - **작은 화면 모드**: 배율 1.0으로도 640×360에 못 미치면(창 모드로 작게 띄운 경우 등) 도크를 모두 접고 상단바와 뷰포트만 남깁니다. 도구와 패널은 팝업으로 열립니다. 창을 키우면 원래 배치로 돌아갑니다.
    - **에디터 UI 글꼴은 TTF만**: 기본은 내장 SUIT, 설정에서 사용자 글꼴(TTF/OTF). 소수 배율에서도 깨끗하므로 한글 짝수 배율 제약은 에디터 UI에서 없어집니다. UI 기호 규칙(`checkUiSymbols`)은 "쓰는 글꼴에 있는 글자만"으로 바뀝니다. 뷰포트 안의 라벨(자 길이, 메모)은 게임 글꼴을 유지하므로 그쪽에는 지금 규칙이 남습니다.
    - **확인 필요**: 한글 11,172자를 여러 크기로 아틀라스에 미리 굽으면 큽니다. 쓰는 글자만 그때그때 굽는 방식(ImGui의 동적 글꼴 아틀라스)을 imgui-java 버전이 지원하는지 봐야 합니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-NARROW-01 | 에디터 배율은 Minecraft GUI 배율과 따로이고 1.0~4.0 소수 배율이다 | `EditorGuiScaleTest` | `EditorGuiScale`, `MinecraftClientGuiScaleMixin` |
    | GS-NARROW-02 | 자동 배율은 1080p 1.5배, 1440p 2배, 4K 3배이고, 작은 창에서는 논리 화면 640×360이 남고 폭이 720 이상인 창이면 두 도크가 함께 열리는 폭 720도 남는 만큼 낮아진다(854×480이면 1.15배) | `EditorGuiScaleTest` | `EditorGuiScale` |
    | GS-NARROW-03 | 도크 폭은 130~360이고 뷰포트는 최소 160을 남긴다 | `ImGuiLayoutStateTest` | `ImGuiLayoutState` |
    | GS-NARROW-04 | 논리 폭이 720보다 좁으면 도크는 한 번에 하나만 펼쳐진다(한쪽을 열면 반대쪽이 접힘) | `ImGuiLayoutStateTest` | `ImGuiLayoutState` |
    | GS-NARROW-05 | 창은 뷰포트보다 커지지 않고, 뷰포트가 좁으면 뷰포트를 덮는 크기로 열린다 | `ImGuiWindowManagerTest` | `ImGuiWindowManager` |
    | GS-NARROW-06 | 배율 1.0으로도 640×360에 못 미치면 도크를 모두 접고 상단바와 뷰포트만 보인다. 도크는 상단바의 접기 버튼으로 한 번에 하나씩 연다 | `ImGuiLayoutStateTest` | `ImGuiLayoutState`, `BuildPaliEditorScreen` |
    | GS-NARROW-07 | 창을 키워 작은 화면을 벗어나면 전에 열려 있던 도크가 다시 열린다 | `ImGuiLayoutStateTest` | `ImGuiLayoutState` |
    | GS-NARROW-08 | 에디터 UI 글꼴은 TTF/OTF만 쓰고, 기본은 내장 SUIT, 설정에서 사용자 글꼴을 고른다 | 수동 | `ImGuiFontManager`, `EditorSettingsState` |
    | GS-NARROW-09 | 뷰포트 안의 라벨(자 길이, 메모)은 게임 글꼴을 쓴다 | 수동 | `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render` |
    | GS-NARROW-10 | 도크와 창의 버튼·체크박스·동작 타일·설명 글은 폭이 모자라면 다음 줄로 넘어가고, 한 줄에도 안 들어가는 이름은 여러 줄로 다 보인다. 목록의 줄은 들어가는 낱말까지 한 줄로 보이다가 고르면 전체가 펼쳐지고, 상단바와 하단바는 들어가는 낱말까지만 보인다. 말줄임표로 끊지 않는다. 논리 화면 640×360 이상에서는 한국어·영어 모두 오른쪽으로 잘리는 내용이 없다(`-PeditorTestFlag=layout`으로 잼) | `WrappedTextTest`, `staticAudit` | `ImGuiWidgets`, `WrappedText`, `ImGuiFit` |
    | GS-NARROW-11 | 아이콘은 그림의 픽셀 하나가 화면 픽셀 1·2·3·4칸을 정확히 차지하는 크기 중 버튼에 들어가는 가장 큰 것으로 그려지고, 같은 크기의 버튼에는 같은 크기의 아이콘이 나온다 | `IconSizeTest` | `IconSize`, `ImGuiWidgets` |
    | GS-NARROW-12 | 설정의 테마에서 배율을 자동으로 되돌릴 수 있고, 자동일 때 조절 막대는 지금 적용된 배율을 보인다 | 수동 | `ImGuiSettingsPanel`, `EditorGuiScale` |
    | GS-NARROW-13 | 도구 폴더의 타일은 그 폴더에서 쓰는 도구(없으면 첫 도구)의 아이콘 하나를 다른 타일과 같은 크기로 보이고, 오른쪽 아래 모서리 삼각형으로 더 있음을 알린다 | 수동 | `ImGuiToolsetLauncher` |
    | GS-NARROW-14 | 게임 규칙은 게임 언어의 이름으로 보이고, 명령에 쓰는 이름은 툴팁에 나온다. 규칙 검색은 두 이름 모두로 찾는다 | 수동 | `ImGuiRightPanels`, `WorldSliceCanvas` |
    | GS-NARROW-15 | 비어 있는 패널은 비어 있다는 말과 다음에 할 일을 보인다(선택 없음, 블루프린트 없음, 검색 결과 없음, 작업 없음, AI 대화 없음) | 수동 | `ImGuiRightPanels` |
    | GS-NARROW-16 | 에디터 문구의 모든 글자는 내장 글꼴로 그려진다(물음표로 바뀌는 글자가 없다) | `EditorFontCoverageTest` | `ImGuiWidgets`, `ImGuiFontManager` |

8. **명령 팔레트에서 화면 찾기** **[정함]** (2026-12-01):
    - **찾는 이름은 넷**: 화면 ID(영어 하나, 이 명세의 화면 ID), 번역된 이름, 한글 초성(예: `ㅅㅌ` → 선택), 언어 파일에 둔 찾기 키워드 몇 개. 모두 퍼지 검색(`gui/common`의 `FuzzyMatcher`)으로 맞춥니다. 키워드는 언어마다 따로 두므로 영어 사용자와 한국어 사용자가 각자 칠 낱말을 찾습니다.
    - **코드에 박힌 별칭 목록은 없앱니다**: `BuildPaliSubScreenRouter`의 패널별 영어 별칭(최대 7개)은 화면 ID와 키워드로 바뀝니다.
    - **화면 열기도 명령**: 지금 "사용할 수 없음"만 답하는 `/bp system gui`를 `/bp system gui open <화면ID>`로 바꿉니다. 그러면 사용자는 기존 별칭(`/bp custom alias`)으로 화면에 아무 이름이나 붙일 수 있고, 명령 팔레트는 사용자 별칭도 함께 보여 줍니다. 팔레트에서 화면을 여는 것도 이 명령을 실행한 것으로 기록에 남습니다(설계 원칙 3).
    - 정렬은 최근에 쓴 것, 자주 쓴 것이 먼저입니다(지금 팔레트의 '최근' 동작 유지).

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-FIND-01 | 명령 팔레트는 화면을 화면 ID(영어), 번역된 이름, 언어 파일의 찾기 키워드로 퍼지 검색해 찾는다 | 수동 | `PaletteCatalog`, `FuzzyMatcher` |
    | GS-FIND-02 | 명령 팔레트는 한글 초성으로도 화면을 찾는다(`ㅅㅌ` → 선택) | 수동 | `PaletteCatalog` |
    | GS-FIND-03 | 찾기 키워드는 언어마다 따로 있어 각 언어 사용자가 칠 낱말로 찾는다 | 수동 | `PaletteCatalog`, `GuiText` |
    | GS-FIND-04 | 코드에 박힌 패널별 영어 별칭 목록은 없고, 화면 ID와 키워드만 쓴다 | 수동 | `PaletteCatalog` |
    | GS-FIND-05 | `/bp system gui open <화면ID>`로 화면을 연다 | 수동 | `SysCommands`, `EditorScreenId`, `BuildPaliEditorScreen` |
    | GS-FIND-06 | 사용자가 화면 열기 명령에 붙인 별칭(`/bp custom alias`)을 명령 팔레트가 함께 보여 준다 | 수동 | `PaletteCatalog`, `CommandAliasRegistry` |
    | GS-FIND-07 | 팔레트에서 화면을 여는 것도 `/bp system gui open` 명령을 실행한 것으로 기록에 남는다 | 수동 | `PaletteCatalog`, `MainScreenCommandRouter` |
    | GS-FIND-08 | 팔레트 결과는 최근에 쓴 것, 자주 쓴 것이 먼저 나온다 | 수동 | `PaletteCatalog` |
9. **이름 정리** **[정함]** (2026-12-01): 아래 '용어집'을 둡니다.
    - 개념 하나에 한국어 낱말 하나와 영어 ID 하나. UI, 문서, 명령 도움말에 같은 낱말만 씁니다. 내부 이름(클래스·상수·화면 ID)은 영어 ID를 따릅니다.
    - 라이브러리 이름은 클래스 이름에서 뺍니다(완료: `BuildPaliEditorScreen`으로 ImGui 이전 완료, `LeftActivity` 빈 껍데기 및 `CAT_BRIDGE` 제거).
    - 라벨에 `&`, `+` 같은 기호를 쓰지 않습니다('라이브러리 & 월드', '채팅+에이전트').
    - 용어집의 '쓰지 않는 낱말'이 언어 파일에 나오면 `staticAudit`이 실패하게 합니다.
    - **명령 구조**: 사용자가 만드는 것(별칭·변수·프리셋·매크로·저장 브러시)은 `/bp custom` 아래에 둡니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-NAME-01 | 용어집의 '쓰지 않는 낱말'이 언어 파일(`ko_kr.json`)에 나오면 `staticAudit`이 실패한다 | 수동 | `gradle/conventions/static-audit.gradle.kts` |
    | GS-NAME-02 | UI 라벨에 `&`, `+` 같은 기호를 쓰지 않는다 | 수동 | `gui/mod-fabric-1_21_1/src/main/resources/assets/buildpali/lang` |
    | GS-NAME-03 | 사용자가 만드는 것(별칭·변수·프리셋·매크로·저장 브러시)의 명령은 `/bp custom` 아래에 있다 | `OptionsSiblingOrderingTest` | `ModCommandRegister`, `ArgsCommands`, `AliasCommands`, `PresetCommands`, `MacroCommands`, `FlagCommands`, `BrushAdvancedCommands` |
    | GS-NAME-04 | `/bp custom arguments`가 변수 관리의 유일한 경로다 | `OptionsSiblingOrderingTest` | `ArgsCommands`, `ModCommandRegister` |
10. **기본/고급 분류** (제안, 검토 중). 정한 것: 고급 여는 길(0절). 월드의 능력 가운데 노클립·먼 거리 손 닿기·강제 놓기는 기본 토글로, 블록 업데이트 끄기처럼 월드에 영향이 큰 능력과 단면 보기는 고급으로. 도구 옵션은 도구당 기본 3개 이하, 마스크는 블록 고르기가 기본(0절). 아래 표의 나머지 칸은 아직 제안.

    | 자리 | 기본 | 고급 |
    |---|---|---|
    | 왼쪽 | 재료 칸, 도구 12개와 자주 쓰는 옵션, 선택 작업의 선택·채우기·마스크 입력 | 도구별 세부 옵션, 선택 작업의 오브젝트·그라데이션·색 필터·속성 필터, 마스크 조립 |
    | 오른쪽 | 살펴보기의 속성·영역 정보, 라이브러리의 스키매틱·클립보드·기록, 월드의 시간·게임 규칙, 작업 진행, AI 대화 | 블록 상태, 엔티티, 조합법, 월드 세부 화면(침대·농장·몹·서버·플레이어), 능력, 단면, 시스템 상태, 채널 대화 |
    | 창 | 명령 팔레트, 설정, 확인, 선택기, 패턴, 단축키 표, 스키매틱 목록 | 블록 치환·변형·흩뿌리기·다중 그라데이션 스튜디오, NBT 편집기, 자세, 매크로, 클립보드 기록, 내보내기 |

    정한 부분만 항목으로 둡니다(나머지 칸은 제안):

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-ADV-01 | 노클립, 먼 거리 손 닿기, 강제 놓기는 기본 화면의 토글이다 | 수동 | `ImGuiRightPanels` |
    | GS-ADV-02 | 블록 업데이트 끄기처럼 월드에 영향이 큰 능력과 단면 보기는 고급이다 | 수동 | `ImGuiRightPanels` |

11. ~~**섹션을 팝업으로 여는 길**~~ → 설정의 "섹션을 팝업으로 열기"로 정함(0절).
12. **블록 엔티티·엔티티 편집** **[정함]** 아래 제안대로 (2026-12-01): 지금은 속성 패널, NBT 편집기 모달, 엔티티 패널, 자세 모달로 흩어져 있습니다. 기능을 먼저 정하고 화면 배치를 정합니다.

    기능 비교 (Axiom 공식 문서 2025-07-31판 기준, 2026-12-01 조사):

    | 기능 | Axiom | BP 지금 |
    |---|---|---|
    | 디스플레이 엔티티 만들기 | 아이템·블록·글자 3종. 유형별 속성(글자: 배경색·줄 너비·정렬·그림자)과 공통 고급 속성(밝기, 보는 거리, 빌보드, 보간 등) | 속성 패널 안 '디스플레이 엔티티' 칸: 바라보는 블록에 놓기, 크기(0.1 단위), 회전(15도 단위), 적용·제거. 글자 디스플레이와 고급 속성 없음 |
    | 디스플레이 엔티티 조작 | 가운데 점 클릭 → 기즈모(이동·회전·크기). 휠로 1/16칸, Ctrl·Shift로 간격. 복사·붙여넣기·지우기·실행 취소 | 클릭해 기즈모로 이동·회전·크기, 끄는 동안 그대로 보임, 맞춤은 켜고 끔, 여러 개 함께, 지우기·복제·실행 취소(`EntityGizmoController`) |
    | 디스플레이 편집 메뉴 | 기즈모에서 우클릭: 속성 다시 편집, 변형 값 직접 입력, 초기화, 로컬/전역 기즈모, 복제, 묶기·풀기, 소환 명령 복사 | 없음 |
    | 마커 엔티티 | 기즈모로 옮기기, 우클릭으로 NBT 입력. 만들기는 안 됨 | 없음 |
    | 블록 상태 바꾸기 | 빈손 우클릭으로 속성 순환(Tinker) | 있음(능력의 tinker, `capabilities.reach_replace_angel_tinker`) |
    | 블록 엔티티 데이터(NBT) 편집 | 없음. 복사·붙여넣기와 청사진이 NBT를 보존할 뿐 | 속성 패널의 NBT 검사기, 표지판 글 편집, NBT 편집기 모달(SNBT 직접 입력, 검증, 빠른 템플릿) |
    | 엔티티 일반 NBT 편집 | 없음(마커만) | NBT 편집기 모달(이름, 발광, 무적, NoAI 템플릿) |
    | 갑옷 거치대 자세 | 없음 | 자세 모달: 프리셋 5개, 관절 6곳 3축 회전, 팔·받침대·작은 크기·투명·중력. 조준점에 새로 소환만 함(있는 거치대 편집 아님) |
    | 엔티티 세기·지우기 | 없음 | 엔티티 패널: 반경 내 세기, 반경·선택 영역 내 지우기, 떨어진 아이템 지우기 |
    | 복사에 엔티티 포함 | '함께 복사'로 엔티티 포함, 붙여넣기 옵션 '엔티티 붙여넣기' | 좌측 도크의 '엔티티 포함'(끔·장식·전체), 명령은 `clipboard copy -e`(`EntityCopies`) |
    | 블록 보기 보조 | 충돌 모양·빛 블록·구조 공허 보이기, 히트박스 넓히기, 상호작용 막기 | 없음 |

    정한 내용:
    - **뷰포트에서 바로 잡기**: 디스플레이·갑옷 거치대는 월드에서 클릭하면 선택 기즈모(7절)로 옮기고 돌리고 크기를 바꿉니다. 새 조작 방식을 만들지 않고 선택 영역 기즈모를 그대로 씁니다.
    - **왼쪽은 만들고 고르기, 오른쪽은 고른 것의 값**: 왼쪽 세로 아이콘 줄의 '엔티티'가 엔티티 작업 공간입니다. 월드나 목록에서 고르면 살펴보기의 엔티티 패널이 대상 유형에 맞는 칸을 보입니다. 디스플레이는 내용과 변형 값, 갑옷 거치대는 자세, 마커는 위치입니다. 떠 있는 창에는 NBT 직접 입력만 남깁니다. 창이 월드를 가리지 않고, 다음에 놓을 것의 설정과 고른 것의 값이 섞이지 않게 하려는 것입니다.
    - **블록 엔티티 편집 창**: 바라보는 블록이 블록 엔티티(표지판, 상자, 명령 블록 등)면 살펴보기 속성 패널에 요약과 '편집'이 나오고, 누르면 같은 방식의 창이 열립니다. 표지판 글처럼 유형별 칸이 기본, SNBT 직접 입력이 고급입니다.
    - **만들기**: 엔티티 작업 공간에서 블록·아이템·글자 디스플레이나 갑옷 거치대를 고르고 월드를 클릭해 놓습니다. 놓은 것은 바로 골라집니다.
    - **엔티티 세기·지우기**: 세기는 살펴보는 일이라 우측 영역 정보 패널에, 지우기는 선택 영역에 하는 일이라 뷰포트 선택 바의 더 보기에 둡니다(0절 영역별 책임).
    - 복사에 엔티티를 포함할지는 영역을 선택했을 때 좌측 도크에서 고릅니다. 블록 보기 보조는 이번 범위에 넣지 않습니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-ENT-01 | 디스플레이·갑옷 거치대는 월드에서 클릭해 고르고, 선택 영역 기즈모와 같은 조작으로 옮기고 돌리고 크기를 바꾼다. 마커는 게임이 클라이언트에 보내지 않아 고를 수 없고 명령으로만 다룬다 | 수동 | `EntityGizmoController`, `EntityGizmoRenderer`, `EntityGizmoMath` |
    | GS-ENT-02 | 월드나 목록에서 엔티티를 고르면 살펴보기의 엔티티 패널이 그 엔티티를 보이고, Esc로 차례로 풀린다 | `gizmo.entity_editor_sync` | `EntityGizmoController`, `ImGuiEntityPanels`, `BuildPaliEditorScreen` |
    | GS-ENT-03 | 도구를 들고 있어도 엔티티를 우클릭하면 골라지고 같은 엔티티 패널이 열린다. 접힌 오른쪽 도크는 이때와 엔티티 작업 공간에서 고를 때만 펼쳐진다 | 수동 | `EntityGizmoController`, `ImGuiEntityPanels` |
    | GS-ENT-04 | 엔티티 패널의 칸은 대상 유형에 따라 바뀐다: 모두 위치와 복제·지우기, 디스플레이는 회전·크기·내용과 고급 속성, 갑옷 거치대는 회전·스위치·자세 | 수동 | `ImGuiEntityPanels`, `EntityValues` |
    | GS-ENT-05 | 떠 있는 엔티티 창에는 고른 엔티티의 NBT 직접 입력만 있고, 엔티티 패널의 단추로 연다 | 수동 | `ImGuiOverlayPanels`, `ImGuiEntityPanels` |
    | GS-ENT-06 | 자세 모달과 NBT 편집기 모달은 따로 없다. 자세는 엔티티 패널, NBT는 엔티티 창과 블록 엔티티 편집 창에 있다 | 수동 | `EditorScreenId`, `ImGuiEntityPanels`, `ImGuiOverlayPanels` |
    | GS-ENT-07 | 바라보는 블록이 블록 엔티티면 속성 패널에 요약과 '편집'이 나오고, 누르면 '블록 엔티티 편집' 창이 열린다 | 수동 | `ImGuiRightPanels`, `ImGuiOverlayPanels`, `EditorScreenId` |
    | GS-ENT-08 | '블록 엔티티 편집' 창은 표지판 글처럼 유형별 칸이 기본이고, SNBT 직접 입력이 고급이다 | 수동 | `ImGuiOverlayPanels` |
    | GS-ENT-09 | 왼쪽 아이콘 줄의 '엔티티'를 누르면 블록 도구를 내려놓고 왼쪽 도크가 엔티티 작업 공간이 된다. 종류를 고르고 월드를 클릭하면 놓이고 바로 골라지며, 종류를 고르지 않으면 클릭은 고르기만 한다 | `entities.workspace_places_and_picks` | `EntityGizmoController`, `ImGuiEntityPanels`, `EditorToolState` |
    | GS-ENT-12 | 엔티티 작업 공간에서 Esc는 놓기, 고른 것, 작업 공간 순서로 한 단계씩 끝내고, 블록 도구를 집으면 창 너비와 상관없이 도구로 돌아간다. 도크를 접어도 상태는 남고 하단 상태바에 보인다 | `entities.workspace_places_and_picks`, `ui.narrow_window_follows_too` | `BuildPaliEditorScreen`, `EditorToolState` |
    | GS-ENT-13 | 다음에 놓을 것의 종류·내용·크기는 왼쪽 도크에만 있고, 엔티티를 골라도 바뀌지 않는다. 주변 목록은 가까운 순서로 40개까지 보이고, 누르면 그 엔티티를 고른다 | 수동 | `ImGuiEntityPanels` |
    | GS-ENT-14 | 글자 디스플레이는 여러 줄을 받고 줄 맞춤(왼쪽·가운데·오른쪽)과 배경(기본·없음·색)을 고를 수 있으며, 모든 디스플레이는 항상 밝게 할 수 있다. 패널은 그 엔티티의 지금 값을 보이고, 바꾼 것은 되돌릴 수 있다 | `entities.text_display_look` | `DisplayEdits`, `ImGuiEntityPanels`, `EntityValues` |
    | GS-ENT-15 | Shift+클릭(월드와 목록)으로 엔티티를 더하고 빼며, 여러 개는 함께 옮기고, 가운데를 중심으로 돌리고 키우고, 복제하고 지운다. 한 번의 조작은 한 번에 되돌아간다. 한 번에 100개까지다 | `entities.several_together` | `EntityGizmoController`, `DisplayEdits`, `GuiEditorPackets` |
    | GS-ENT-16 | 기즈모를 끌면 마우스를 따라 부드럽게 움직이다가 간격의 눈금마다 살짝, 1칸·45도·원래 크기에서는 조금 더 오래 걸렸다 풀리고, 고른 엔티티는 끄는 동안 옮겨질 모습으로 그려진다. 간격(이동·회전·크기)은 엔티티 패널에 직접 입력하고 걸림은 끌 수 있으며, 끄는 동안 Ctrl은 눈금에 딱 맞춘다. 휠은 이동 간격만큼 옮긴다 | `EntityGizmoMathTest`, `entities.drag_shows_the_way`, `entities.several_together` | `EntityGizmoMath`, `EntityGizmoPreview`, `EntityGizmoController`, `ImGuiEntityPanels` |
    | GS-ENT-17 | 엔티티 하나를 고르면 기즈모의 화살표와 고리는 그 엔티티 자신의 축을 따르고, 패널의 좌표 기준에서 월드 축으로 바꿀 수 있다. 블록·아이템·글자 디스플레이는 모양이 돌아간 방향을(보는 사람 쪽으로 돌게 한 것도 저장된 방향을), 갑옷 거치대는 몸이 향한 쪽(y축 회전)만 따른다. 크기는 언제나 자기 축을 따라 바뀌며 블록과 아이템은 끄는 면의 반대쪽이 제자리에 남는다. 여러 개를 고르면 월드 축으로 함께 움직이고 공통 중심에서 돈다 | `entities.own_axes`, `entities.several_together`, `DisplayModelBoxTest`, `DisplayPoseTest` | `EntityGizmoController`, `EntityGizmoRenderer`, `EntityGizmoPreview`, `DisplayModelBox`, `DisplayPose`, `DisplayEdits` |
    | GS-ENT-11 | 디스플레이를 기즈모로 돌리거나 키우면 모양이 그 엔티티 자리를 중심으로 바뀌어 저장되고, 단계마다 되돌릴 수 있으며, 내용만 바꾸면 회전과 크기는 그대로다 | `entities.display_gizmo_transform`, `DisplayPoseTest` | `DisplayPose`, `DisplayEdits`, `EntityGizmoController` |
    | GS-ENT-10 | 선택 영역 엔티티 세기는 우측 영역 정보 패널에, 지우기(모두·아이템)는 뷰포트 선택 바의 더 보기에 있다 | 수동 | `ImGuiRightPanels`, `ImGuiToolOptionsPanel`, `BuildPaliEditorScreen` |

13. **저장한 시점은 뷰포트 위 탭 줄** **[정함]** (2026-12-01):
    - 브라우저 탭처럼 뷰포트 위쪽에 '기본' 탭과 저장한 시점들, 끝에 `+`를 둡니다. 탭을 누르면 그 시점으로 갑니다(편집 카메라가 켜져 있으면 카메라, 아니면 플레이어 이동 — 지금 `SavedViewStore`와 같음). 끌어서 순서 바꾸기, 가운데 클릭으로 닫기(지우기 아님, 목록에 남음), 우클릭으로 이름 바꾸기·위치 고정(핀)·지우기.
    - **시점은 위치와 보이기 레이어를 기억합니다**: 위치·방향·차원에 더해, 그림 도구의 레이어처럼 무엇을 보일지(단면 보기 높이, 메모 보이기, 선택·고스트 보이기, 대칭면 보이기)를 시점마다 저장합니다. 탭을 바꾸면 보이는 것도 바뀝니다. 선택 영역과 도구는 시점과 상관없습니다.
    - 월드 패널의 시점 목록과 카메라 경로 그림(`LiveCameraWaypointCanvas`)은 이 탭 줄로 옮기며 없앱니다. 메모 목록은 '메모 보이기' 레이어와 함께 탭의 우클릭 메뉴(또는 살펴보기)로 갑니다.
    - 좁은 화면(7번)에서는 탭이 넘치면 '나머지' 펼침 하나로 접습니다. 작은 화면 모드에서는 현재 시점 이름 하나만 보입니다.
    - 참고: Axiom 문서(2025-07-31판)의 Views는 게임 화면 위 탭(`+`로 추가), 위치만 저장, 위치·월드 고정(핀)입니다. 레이어처럼 보이기 상태를 저장하는 것은 BP의 추가입니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-VIEW-01 | 뷰포트 위쪽에 '기본' 탭, 저장한 시점 탭들, 끝에 `+`가 있는 탭 줄이 있다 | 수동 | `BuildPaliEditorScreen`, `SavedViewStore` |
    | GS-VIEW-02 | 시점 탭을 누르면 그 시점으로 간다(편집 카메라가 켜져 있으면 카메라, 아니면 플레이어가 같은 자리·방향으로 이동) | `views.saved_view_round_trip` | `SavedViewStore`, `BuildPaliEditorScreen` |
    | GS-VIEW-03 | 탭을 끌어서 순서를 바꾼다 | `SavedViewStoreTest` | `SavedViewStore`, `BuildPaliEditorScreen` |
    | GS-VIEW-04 | 탭을 가운데 클릭하면 탭만 닫히고 시점은 목록에 남는다 | 수동 | `BuildPaliEditorScreen`, `SavedViewStore` |
    | GS-VIEW-05 | 탭을 우클릭하면 이름 바꾸기, 위치 고정(핀), 지우기를 할 수 있다 | 수동 | `BuildPaliEditorScreen`, `SavedViewStore` |
    | GS-VIEW-06 | 시점은 위치·방향·차원과 보이기 레이어(단면 보기 높이, 메모, 선택·고스트, 대칭면)를 함께 저장한다 | `SavedViewStoreTest` | `SavedViewStore` |
    | GS-VIEW-07 | 탭을 바꾸면 보이기 레이어도 바뀌고, 선택 영역과 도구는 그대로다 | 수동 | `SavedViewStore`, `BuildPaliEditorScreen` |
    | GS-VIEW-08 | 월드 패널에는 시점 목록과 카메라 경로 그림이 없다(탭 줄로 옮김) | 수동 | `ImGuiRightPanels` |
    | GS-VIEW-09 | 좁은 화면에서 탭이 넘치면 '나머지' 펼침 하나로 접힌다 | 수동 | `BuildPaliEditorScreen`, `ImGuiLayoutState` |
    | GS-VIEW-10 | 작은 화면 모드에서는 탭 줄 대신 현재 시점 이름 하나만 보인다 | 수동 | `BuildPaliEditorScreen`, `ImGuiLayoutState` |
    | GS-VIEW-11 | 에디터가 열려 있거나 편집 카메라가 켜져 있으면 거리 안개가 없고, 불러온 청크 바깥은 하늘색 한 가지로 보인다(하늘 원판의 테두리와 플레이어가 지하일 때의 검은 원이 없음). 물·용암·가루눈 속과 실명·어둠 효과의 안개는 그대로다 | `camera.plain_backdrop` | `EditorBackdrop`, `BackgroundRendererBackdropMixin`, `WorldRendererDarkSkyMixin` |

14. **우측 도크: 장면은 두고 빠른 줄로 건너뛰기** **[정함]** (2026-12-01):
    - **월드 장면 유지**: 글자 없이 둘러보고 찾아가는 월드 장면(`WorldSlice`: 시계를 누르면 해를 끄는 `TimeDial`, 침대·농장·몹·서버·플레이어를 누르면 규칙 타일 세부 화면)은 그대로 둡니다. 설계 방향은 '글자 없는 조작 그림'이고, 다른 우측 패널도 이 방향을 따릅니다.
    - **빠른 줄**: 우측 도크 맨 위에 아이콘 칩 한 줄을 둡니다. 어느 활동 탭이든 보입니다. 장면·세부 화면의 타일이나 다이얼, 설정 항목은 우클릭 또는 핀으로 이 줄에 고정합니다. 칩은 누르면 토글, 값이 있는 것은 끌어서 바꾸고 누르면 숫자 입력. 이름은 툴팁. 기본 칩은 시간, 날씨, 노클립, 먼 거리 손 닿기, 강제 놓기, 격자 맞추기이고 사용자가 빼고 더합니다.
    - **명령 팔레트로도 건너뜀**: 규칙·능력·시간 같은 값은 팔레트에서 이름이나 초성으로 찾아 바로 바꿉니다(설계 원칙 3, 8번).
    - **보기 전용 그림은 옮김**: 월드 패널 아래의 애니메이션 다시 짓기(버튼)는 뷰포트 선택 바의 더 보기로, 시점 목록·카메라 경로 그림·메모는 13번의 탭 줄로 옮깁니다. 월드 패널에는 장면만 남습니다. 다른 패널의 보기 전용 그림(`InspectorCanvases` 등)도 같은 기준으로, 조작이 되는 그림은 두고 보기만 하는 그림은 고급으로 넣거나 없앱니다.
    - 공용 부품: 다이얼, 아이콘 토글, 아이콘+숫자 끌기, 아이콘 선택 그룹을 ImGui 쪽 공용 부품으로 만들어 장면·빠른 줄·패널이 함께 씁니다.
    - **월드 장면 보완 [정함]** (2026-12-01, 코드로만 검토, 화면은 보지 않음):
      - **꺼짐 표시를 하나 더**: 지금은 꺼지면 흐려지기만 합니다. 흐림에 더해 흑백 처리와 작은 사선 표시를 붙여, 작은 배율이나 리소스팩(텍스처 색이 다른 팩)에서도 켜짐과 꺼짐이 구분되게 합니다.
      - **'모든 규칙' 목록**: 장면 구석에 목록 보기 버튼을 둡니다. 장면에 자리가 없는 규칙, Minecraft 버전에 따라 생기거나 없어지는 규칙, 숫자 규칙이 모두 여기 나옵니다(아이콘과 짧은 이름, 찾기 칸). 장면은 대표 규칙만 맡고, 서버가 보내는 규칙 목록을 기준으로 장면에 없는 것은 목록에 자동으로 들어갑니다.
      - **장면은 Minecraft 버전마다 따로 그립니다 [정함]**: 버전마다 규칙과 그 버전다운 모습이 다르므로 장면을 조금씩 다르게 그립니다. 유지보수가 늘어나는 것은 감수합니다. 부담을 줄이기 위해 그리는 코드(블록·아이템·몹·하늘·클릭 영역 처리)는 공통으로 두고, 버전마다 다른 것(격자 배치, 물건과 그 규칙, 세부 화면으로 가는 물건)은 버전별 데이터로 둡니다(제안). 하네스는 "서버가 보낸 규칙이 모두 장면이나 '모든 규칙' 목록 어딘가에 있는지"를 버전마다 확인합니다.
      - **키보드 이동**: Tab이나 방향키로 장면 속 물건 사이를 옮기고 Space로 켜고 끕니다. 포커스가 간 물건은 마우스를 올렸을 때처럼 윤곽과 이름을 보입니다.
      - **ImGui 이전 방식**: 장면 그림(게임 텍스처, 아이템, 몹 박스)은 게임 렌더러로 텍스처에 그리고, ImGui에는 그 이미지와 클릭 영역 목록만 넘깁니다. 그림 코드는 로더별 플랫폼 쪽에 남습니다. 빠른 줄 고정(핀)과 시점의 보이기 레이어도 같은 클릭 영역 목록을 씁니다.

    | ID | 서술 | 증거 | 관련 코드 |
    |---|---|---|---|
    | GS-WORLD-01 | 월드 장면의 시계 다이얼을 돌리면 서버의 시간이 바뀌고 하늘이 따라 바뀐다 | 수동 | `TimeDialCanvas`, `TimeDialMath`, `WorldSliceCanvas` |
    | GS-WORLD-02 | 월드 장면의 물건(침대·농장·몹·서버·플레이어)을 누르면 그 규칙 타일 세부 화면이 열리고, 거기서 바꾼 규칙이 서버에 들어간다 | 수동 | `SliceLayout`, `WorldSliceCanvas`, `ImGuiRightPanels` |
    | GS-WORLD-03 | 우측 도크 맨 위에 아이콘 칩 한 줄(빠른 줄)이 있고, 어느 활동 탭에서든 보인다 | 수동 | `ImGuiRightPanels` |
    | GS-WORLD-04 | 장면·세부 화면의 타일이나 다이얼, 설정 항목을 우클릭 또는 핀으로 빠른 줄에 고정한다 | 수동 | `ImGuiRightPanels`, `WorldSliceCanvas` |
    | GS-WORLD-05 | 빠른 줄의 칩은 누르면 토글하고, 값이 있는 칩은 끌어서 바꾸거나 누르면 숫자를 입력하며, 이름은 툴팁으로 보인다 | 수동 | `ImGuiRightPanels`, `ImGuiWidgets` |
    | GS-WORLD-06 | 빠른 줄의 기본 칩은 시간, 날씨, 노클립, 먼 거리 손 닿기, 강제 놓기, 격자 맞추기이고, 사용자가 빼고 더한다 | 수동 | `ImGuiRightPanels` |
    | GS-WORLD-07 | 규칙·능력·시간 같은 값은 명령 팔레트에서 이름이나 초성으로 찾아 바로 바꾼다 | 수동 | `PaletteCatalog`, `WorldRuleStore` |
    | GS-WORLD-08 | 월드 패널에는 장면만 남고, 애니메이션 다시 짓기는 뷰포트 선택 바의 더 보기에 있다 | 수동 | `ImGuiRightPanels`, `ImGuiToolOptionsPanel`, `BuildPaliEditorScreen` |
    | GS-WORLD-09 | 장면에서 꺼진 물건은 흐림에 더해 흑백과 작은 사선 표시로 보인다 | 수동 | `WorldSliceCanvas` |
    | GS-WORLD-10 | 장면 구석의 목록 보기 버튼이 '모든 규칙' 목록(아이콘, 짧은 이름, 찾기 칸)을 열고, 장면에 자리가 없는 규칙·버전별 규칙·숫자 규칙이 여기 나온다 | 수동 | `ImGuiRightPanels`, `WorldRuleStore` |
    | GS-WORLD-11 | 서버가 보낸 규칙은 모두 장면이나 '모든 규칙' 목록 어딘가에 있다(장면에 없는 규칙은 목록에 자동으로 들어감) | `world.all_rules_covered` | `WorldRuleStore`, `SliceLayout`, `ImGuiRightPanels` |
    | GS-WORLD-12 | 장면은 Minecraft 버전마다 따로 그린다 | 수동 | `SliceLayout`, `WorldSliceCanvas` |
    | GS-WORLD-13 | Tab이나 방향키로 장면 속 물건 사이를 옮기고 Space로 켜고 끄며, 포커스가 간 물건은 윤곽과 이름을 보인다 | 수동 | `WorldSliceCanvas`, `ImGuiRightPanels` |
    | GS-WORLD-14 | 장면 그림은 게임 렌더러로 텍스처에 그리고, ImGui에는 그 이미지와 클릭 영역 목록만 넘긴다 | 수동 | `ImGuiRightPanels`, `WorldSliceCanvas`, `ImGuiSceneFramebuffer` |

## 용어집 [정함]

| 개념 | 쓰는 낱말 | 영어 ID | 쓰지 않는 낱말 |
|---|---|---|---|
| 실행 취소·변경 기록 | 기록 | history | 히스토리 |
| 오브젝트 단위 선택·분류 | 오브젝트 | object | 물체 |
| `.schem`/`.schematic` 파일 | 스키매틱 | schematic | 회로도 |
| BP의 `.bp` 묶음 | 블루프린트 | blueprint | (스키매틱과 섞어 쓰지 않음) |
| 색 섞기 | 그라데이션 | gradient | 그러데이션 |
| 블록 재료 | 재료 | material | 재질(UI에서) |
| 놓을 블록 식 | 패턴 | pattern | |
| 적용할 곳 식 | 마스크 | mask | |
| 미리보기 블록 | 고스트 | ghost | 홀로그램 |
| 위에 뜨는 것 | 팝업 / 모달 / 창 | popup / modal / window | (0절 정의대로 구분) |
| 진행 중인 편집 | 작업 | job | 모니터링 |
| 바라보는 블록 패널 | 바라보는 블록 | target | 속성 검사기, 속성 편집기 |

목록은 이전 작업에서 새 낱말이 나올 때마다 더합니다. 언어 파일·문서의 옛 낱말(`회로도`, `히스토리`, `그러데이션`, `속성 검사기`, `속성 편집기`, `라이브러리 & 월드`, `채팅+에이전트`, `3D 입출력`, `AI 코파일럿`)은 모두 정리되었으며 `staticAudit`이 재유입을 차단합니다.

15. **상단 컨텍스트 바 자리** (정함, 2026-12-30): 남기되 처음에는 비워 둡니다. 한 줄짜리 블록(재료, 바로가기, 도구 옵션, 선택 작업)만 놓을 수 있고, 넘치면 '더 보기'에 넣습니다. 아직 만들지 않은 부분은 [ROADMAP](../ROADMAP.md) 3번에 있습니다.

## 10. 검증 공백

- (해결) 통합된 17개 오버레이(팝업 4 · 모달 5 · 창 8) 전부에 대해 `ui.every_panel_and_modal_opens`와 `ui.window_stack_and_escape`가 실제 ImGui 렌더링 프레임, 화면 내 `RegionSnapshot` 경계, 다중 창 스택 및 `Esc` 우선순위를 `EditorUiSurface` 기준으로 검증합니다. 또한 `ui.permission_lock_gate`가 권한 잠금 표현을, `gizmo.entity_editor_sync`가 뷰포트 엔티티 선택과 엔티티 패널 연동을 검증합니다.
- (해결) 하네스 전체(`HarnessUi`, `LayoutAudit`, `MouseCases` 등)는 `EditorUiSurface`와 화면 ID(`EditorScreenId`) 기준으로 동작하며 `owo` 컴포넌트 직접 참조를 제거했습니다. 헤드리스 JUnit(`ImGuiWindowManagerTest`, `EditorScreenIdTest`, `ClientPermissionStoreTest`, `EntityGizmoMathTest`)도 함께 검증합니다.
- (해결) 각 화면의 세부 컨트롤(입력 칸·범위·기본값·서버 한도)은 11절 표에 정리했습니다.

## 11. 화면별 세부 컨트롤 명세 [정함]

### 11.1 좌측 빠른 도구 (12종: 기본 3개 이하 · 고급 펼치기 · 서버 한도)

| 도구 (`EditorScreenId`) | 기본 컨트롤 (유형 · 기본값 · 범위) | 고급 컨트롤 (유형 · 기본값 · 범위) | 서버 한도 |
|---|---|---|---|
| 선택 (`quick.tool.select`) | 모드(`box`/`magic`/`free`/`lasso`/`ruler`), 합치기(`new`/`add`/`sub`/`intersect`), 해제 버튼 | 마술봉 범위(`faces`/`all`)·최대 블록(`50,000`, `1–500,000`)·닿는 거리·표면만, 다듬기, 자 초기화 | `maxSelectionVolume` |
| 도형 (`quick.tool.shape`) | 모양(`sphere`/`dome`/`cylinder`/`cuboid`/`torus`, 기본 `sphere`), 반경(`5`, `1–한도`), 속 비우기(`false`) | 벽 두께(`1–16`), 높이(`5`, `1–한도`), 조준 위치(`target`/`player`) | `ServerLimits.shapeRadius()` |
| 선 (`quick.tool.line`) | 모드(`line`/`catenary`/`gradient`/`sweep`/`path`/`slope`), 두께(`1`, `1–32`), 초기화 버튼 | 현수선 처짐(`0.0–5.0`), 경로 장력(`0.0–1.0`)·곡면 생성. 경로의 납작한 길: 시작·끝 너비(`1–128`), 땅 따라가기, 매끈하게. 비탈: 너비(`1–128`), 옆면 기울기(`0–8`), 메우기·깎기·매끈하게·표면 재료 | `ServerLimits.shapeRadius()` |
| 조각 (`quick.brush.sculpt`) | 프리셋(`smooth`/`raise`/`lower`/`flatten`/`erode`/`deform`), 반경(`5`, `1–한도`), 반복(`1`, `1–64`) | 마스크(문법 입력+조립 모달), 변형 수식 입력·스튜디오 열기 | `ServerLimits.brushRadius()` |
| 지형 (`quick.brush.terrain`) | 프리셋(`noise`/`heightmap`/`surface`/`snow`/`image`), 반경(`5`, `1–한도`), 깊이(`4`, `1–64`) | 높이맵/이미지 파일 경로·모드(`raise`/`erase`/`flatten`)·회전, 마스크, 대칭 | `ServerLimits.brushRadius()` |
| 칠하기 (`quick.brush.paint`) | 모드(`paint`/`replace`/`draw`), 반경(`5`, `1–한도`), 기본 마스크 칩(고른 것만/빼고·현재 블록 추가) | 칠하기 깊이(`1–16`), 고급 마스크 문법·조립 모달, 대칭 | `ServerLimits.brushRadius()` |
| 흩뿌리기 (`quick.brush.scatter`) | 반경(`5`, `1–한도`), 밀도(`30%`, `1–100`), 놓을 곳(땅 위/모든 칸), 가장자리 옅게(`0`, `0–반경`) | 흩뿌리기 스튜디오 열기, 마스크, 대칭 | `ServerLimits.brushRadius()` |
| 바이옴 (`quick.tool.biome`) | 모드(`biome`/`clentaminator`), 바이옴/정화 모드(`decorations`/`terrain`/`crops`/`clear`), 반경(`5`, `1–한도`) | 정화 밀도(`1–100`), 마스크, 대칭 | `ServerLimits.brushRadius()` |
| 글자 (`quick.tool.text`) | 방향(세워서/바닥에), 글자 입력(최대 64자), 크기(`8`, `1–64`) | 두께(`1–16`), 글꼴 선택(내장 5x7 도트 또는 시스템/사용자 글꼴) | `ServerLimits.shapeRadius()` |
| 나무·지물 (`quick.tool.feature`) | 지물 선택(서버 레지스트리), 방식(한 번 찍기/칠하기), 반경(`5`, `1–한도`) | 밀도(`1–100`), 마스크 | `ServerLimits.brushRadius()` |
| 구조물 (`quick.tool.structure`) | 구조물 선택(서버 레지스트리), 방식(한 번 찍기/칠하기), 반경(`5`, `1–한도`) | 대칭·회전 | `ServerLimits.brushRadius()` |
| 미로 (`quick.tool.maze`) | 모양(`rect`/`circle`/`half`/`quarter`), 가로·세로 방 수(`5×5`, `2–32`), 층 수(`1`, `1–8`) | 복도·문 너비, 벽 높이·두께, 층별 재료, 입구·목표·정답 길·시드·고스트 미리보기 | `maxSelectionVolume` |

### 11.2 좌측 선택 작업 섹션 · 공통 줄

| 섹션 | 기본 컨트롤 | 고급 컨트롤 (펼치기) |
|---|---|---|
| 선택 (`SELECTION`) | 선택 모드, 늘이기·줄이기, 다중 선택 | |
| 뷰포트 선택 바 (섹션 아님) | 채우기·비우기·바꾸기·속 비우기·벽·잘라내기·복사·붙여넣기·해제 | 더 보기 팝업: 애니메이션 다시 짓기(속도 `1–200`, 순서 3종, 정지), 선택 영역 엔티티(모두 지우기·아이템 지우기) |
| 마스크 (`MASK`) | 블록 칩 추가/제거 + `고른 것만`/`고른 것 빼고` 토글(복잡한 식은 읽기 전용 + `고급에서 편집`) | 전체 마스크 문법 입력(`!air&notair()` 등) + `mask_builder` 조건 조립 모달 |
| 채우기/그라데이션/필터 | 블록 재료(`CurrentMaterial`), 축(`y`/`-y`/`x`/`z`/`radial`), 색/속성 필터 | `deform_studio`, `scatter_studio`, `multi_gradient` 창 열기 |

### 11.3 우측 활동 패널 (4활동 · 9패널)

| 활동 (`RightGroup`) | 패널 (`EditorScreenId`) | 주요 컨트롤 (유형 · 기본값 · 범위) |
|---|---|---|
| 살펴보기 (`INSPECTOR`) | `TARGET`, `REGION_INFO`, `ENTITY_MANAGER` | 바라보는 블록 ID·상태 순환·블록 엔티티 요약·편집 열기, 영역 블록 수·분포, 주변 엔티티 수·디스플레이 3종(블록·아이템·글자) 소환·편집 열기 |
| 라이브러리 (`LIBRARY`) | `IO`, `CLIPBOARD`, `HISTORY` | 스키매틱 저장/불러오기/내보내기·브라우저 열기, 클립보드 회전·반전·기록 팝업, 실행 취소/다시 실행·실행 명령 로그 목록·복사 + (고급) 월드 변경 기록 |
| 월드·작업 (`WORLD_JOBS`) | `WORLD`, `MONITORING` | 3모드(인터랙티브 장면·아이콘·모든 규칙), 숫자 규칙 직접 입력(`0–최대`), 시간 다이얼(`0–23:59`), 작업 진행 막대·일시정지/재개 |
| AI (`AI`) | `AI` | 프롬프트 입력(최대 512자), 전송/대화 비우기, AI 제안 고스트 승인·거절·초기 설정 연결 |

### 11.4 오버레이 17종 (팝업 4 · 모달 5 · 창 8) · 설정 8페이지

| 종류 | 화면 ID | 주요 컨트롤 (입력 칸 · 범위 · 기본값) |
|---|---|---|
| 팝업 | `command_palette`, `picker`, `clipboard_history`, `section_popup` | 통합 검색 칸(초성·화면 ID·`/bp` 자동완성), 브러시 37종·모드 격자, 클립보드 슬롯 목록, 섹션 치환 `from`/`to` |
| 모달 | `settings`, `mask_builder`, `schematic_browser`, `export`, `decision` | 설정 8카테고리(`keys`/`theme`/`camera`/`build`/`ai`/`perf`/`layout`/`about`), 마스크 조건 행(`!`·종류·인자), 스키매틱 검색·저장 이름, 내보내기 형식(`schematic`/`litematic`/`obj`/`gltf`)·파일명 |
| 창 | `pattern`, `keybind_sheet`, `deform_studio`, `scatter_studio`, `multi_gradient`, `action_studio`, `entity_editor`, `block_entity_editor` | 가중치 비율(`0–100%`/`정수`), 단축키 필터, `x`/`y`/`z` 수식 + 사용자 슬롯, 재료 가중치(`1–100`), 다중 정지점(최대 6), 매크로 녹화/단계 실행, 엔티티 SNBT, 표지판 4줄 + SNBT |
| 설정 범위 | `CAT_THEME` · `CAT_CAMERA` · `CAT_BUILD` · `CAT_PERF` | 배율(`auto`/`1.0–4.0`), 유리 투명도(`0–100%`), 카메라 속도·가속배율, 고스트 단순화 한계(`500–50,000`), 틱 예산(`5–45ms`), 기록 수(`5–200`), 레이아웃 JSON 공유 |
