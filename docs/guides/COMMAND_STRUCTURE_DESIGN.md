# 명령 구조 정리 (설계 제안)

`/bp` 명령 트리를 GUI 명세 원칙 3·4("명령어와 GUI의 경계가 없다", "명령어는 구조적이되 별칭으로 짧게 쓴다")에 맞춥니다. 이 문서는 제안이고, 아래 "정할 것"이 정해지면 그 결과를 `COMMAND_GUIDE.md`와 명세 항목으로 옮기고 이 문서는 지웁니다.

## 0. 원칙

1. **명령 하나에 경로 하나.** 같은 일을 하는 명령이 트리 안에 두 경로로 있지 않습니다. 다른 프로그램식 이름은 트리가 아니라 별칭 층(`we_compat` 프리셋, 사용자 별칭)이 맡습니다. 예외는 `/bp` 안의 줄임말로, 정식 노드로 가는 `redirect`만 둡니다(원칙 7).
2. **분류는 뜻으로 나눕니다.** 분류 이름만 보고 그 안에 무엇이 있을지 짐작할 수 있어야 합니다. "기타"(지금의 `util`) 분류는 두지 않습니다.
3. **옵션의 원래 형태는 `이름=값` 하나.** 패턴 함수의 이름 붙은 인자와 같은 표기입니다. `-` + 한 글자 플래그는 그것을 줄인 별칭이고, 글자의 뜻은 사전 한 곳에서 정합니다(D5).
4. **같은 것에는 같은 인자 이름.** 패턴을 받는 자리는 `<pattern>`, 블록 하나만 받는 자리는 `<block>`입니다(패턴 문법은 `PATTERN_GRAMMAR_DESIGN.md`).
5. **아직 출시 전입니다**(태그 없음). 그래서 옛 경로를 오래 남겨 둘 이유가 없습니다. 옮긴 경로는 한 번에 바꾸고, 옛 이름을 쓰던 습관은 별칭 층이 받습니다.
6. **좌표는 역할에 따라 표기합니다.** 점을 직접 지정하는 명령은 `<x> <y> <z>`를 받습니다. 기본 배치 위치를 바꾸는 옵션은 `at=x,y,z`, 이번 편집의 대상 범위를 지정하는 옵션은 `box=x1,y1,z1..x2,y2,z2`입니다. 옵션 안에서 쉼표는 한 지점의 세 성분을, `..`는 범위의 두 끝점을 구분합니다. 함수식에서 위치 값을 만들 때는 `position(x,y,z)`를 씁니다.
7. **정식 이름은 줄이지 않은 영어 단어입니다** [정함] (2026-12-09). 분류·동작·옵션 모두 해당합니다(`selection`, `generate`, `clipboard`, `schematic`, `system`, `navigate`). 도움말·가이드·GUI·명세, 프리셋·매크로·레시피에 저장하는 형태, 변환 안내에는 정식 이름만 씁니다. 줄임말은 트리에 두지 않고 별칭 층에만 둡니다(2026-12-13 고침: 트리의 줄임 노드는 Tab 목록에 정식 이름과 나란히 떠 한 명령이 두 번 보였습니다). WorldEdit 습관(`//cyl`, `//schem`, `//pos1`)은 받아서 넣는 `we_compat` 묶음이, `/bp` 범주의 줄임(`sel` `gen` `clip` `schem` `sys` `nav`)은 모드에 들어 있는 기본 묶음 `short_names`가 맡습니다. 기본 묶음은 `/bp` 아래에서만 통하고(최상위 명령이 되지 않음) 끌 수 있으며, 설정 폴더에 같은 이름의 파일을 두면 그 파일로 바뀝니다. 별칭은 경로 중간에 닿지 못하므로 범주 아래 낱말의 줄임(`near ex`)은 두지 않습니다. 저장하는 형태는 정식 이름으로 정규화해 씁니다. 정식 이름이 6자 이하면(`edit`, `shape`, `tool`, `help`) 줄임말을 두지 않습니다. 지금 줄임말이 정식 경로인 분류(`gen`, `clip`, `schem`, `sys`, `nav`)는 원칙 5대로 한 번에 옮기고, `util`은 이름을 바꾸지 않고 나눕니다(D6). 정식 경로와 명세에 줄임말이 남았는지는 `staticAudit`으로 확인할 예정입니다.

## 1. 지금 상태 (2026-12-05 실측)

근거는 하네스 `DocTreeCases`가 실제 서버에서 뽑은 `command-tree.txt`(경로 1117개)입니다.

- 모든 명령은 `/bp <분류> <동작>` 아래에 있고, 분류는 14개입니다: brush clip edit gen help history nav object schem sel shape sys tool util.
- 분류 없이 붙은 것은 `/bp help`와 별칭 자리(`/bp <별칭>`)뿐입니다.
- 3단(`system macro list`, `history snap …`)은 묶음이라 구조를 깨는 것으로 보지 않습니다.

구조를 깨는 곳은 아래와 같습니다.

### 1.1 같은 명령이 두 경로에 있음

| 명령 | 경로 | 비고 |
|---|---|---|
| 브러시 63개 동작 | `/bp brush …`, `/bp tool brush …` | `ModCommandRegister`가 `BrushCommands`를 두 번 등록합니다. `we_compat`의 `//brush`는 `/bp brush`로 갑니다 |
| 슈퍼 곡괭이 | `/bp tool sp` (`superpickaxe`), `/bp util sp` | 처리하는 코드가 다릅니다(`ToolCommands`의 손 아이템 묶기, `UtilCommandExecutor`). 하위 낱말도 다릅니다(`recursive`와 `recur`, `off`는 util에만) |
| 블록 한도 | `/bp util limit`, `/bp system limit` | `SysCommands`가 일부러 비춰 둔 거울(죽은 경로를 고치려고 만든 것) |
| 도움말 | `/bp help`, `/bp system help` | 같은 거울 |
| 손 도구 풀기 | `/bp brush none`, `/bp tool none` | |

### 1.2 한 분류 안의 동의어

`brush cyl`/`cylinder`, `brush s`/`sphere`, `brush ex`/`extinguish`, `util ex`/`extinguish`, `shape cyl`/`cylinder`, `navigate j`/`jumpto`, `tool sp`/`superpickaxe`. `util light`/`fixlighting`도 동의어입니다. `brush paint`/`set`, `edit lay`/`overlay`는 인자 모양만 같고 다른 명령입니다(1.8).

### 1.3 옵션 표기가 셋

| 표기 | 예 |
|---|---|
| 대시 + 한 글자 | `brush circle -f`, `brush stencil -w`, `edit move -a -s`, `edit stack -s`, `schematic export -f` |
| 대시 + 낱말 | `object move -copy` |
| 맨 낱말 | `brush sphere … h`, `shape sphere … h`·`hollow`(둘 다 받음), `object paste all`, `history rollback sel`, `history rerun sel` |

`generate image flat|wall`은 모드를 고르는 값이라 옵션이 아니라 인자로 봅니다(원칙 3).

옵션을 읽는 방식도 둘입니다.

- **트리의 낱말로 등록**(clip copy·cut·paste, edit move·stack·clone, sel chunk, brush circle·stencil, schem export, object move, util distr): 받는 조합을 손으로 나열합니다. 그래서 `clipboard copy -eb`는 되지만 `-be`와 `-e -b`는 안 되고, `clipboard paste -a -o -s`는 되지만 `-s -a`는 안 됩니다. 순서가 결과를 바꿉니다.
- **글 한 칸(`<flags>`, `<options>`)으로 받아 직접 읽음**(brush catenary·heightmap, util butcher, gen maze): 명령마다 읽는 코드가 따로입니다. catenary는 정규식 `-[hs]+`, heightmap은 `contains("-e")`, butcher는 `contains("-r")`, maze는 값을 받는 옵션(`-a prim`, `-e n,s`)을 자기 파서로 읽습니다. 글자 포함 여부로 읽는 곳은 `-re`처럼 다른 글자와 붙어도 켜집니다.

같은 글자가 명령마다 다른 뜻입니다.

| 글자 | 뜻 |
|---|---|
| `-s` | 선택 영역도 같이 옮김(edit move·stack·clone), 붙여 넣은 곳 선택(clip paste, 효과 없음), 미로 모양(gen maze), 사슬(brush catenary), sel chunk(뜻 미확인) |
| `-a` | 공기 건너뜀(clip paste, edit move), 미로 알고리즘 |
| `-e` | 엔티티 포함(clip copy·cut), 지우기 모드(brush heightmap), 미로 입구 |
| `-b` | 바이옴 포함(clip copy·cut), 미로 순환 길 |
| `-c` | 클립보드에서 셈(util distr), 미로 층 사이 오르기 |
| `-d` | 블록 상태 포함(util distr), 미로 난이도 |
| `-w` | brush stencil(뜻 미확인), 미로 문 너비 |
| `-r` | 갑옷 거치대도 지움(util butcher), 미로 시드 |
| `-f` | 채운 원(brush circle), schem export(덮어쓰기로 보임, 미확인) |
| `-h` | 속 빈 밧줄(brush catenary). 다른 도형의 속 비우기는 맨 낱말 `h`/`hollow` |

정리 전에는 `clipboard paste`의 `-o`, `-s`, `-n`을 받아도 효과가 없었습니다(`CMD-CLIP-05`).

다른 기호와는 겹치지 않습니다. 패턴·마스크 문법(`PATTERN_GRAMMAR_DESIGN.md`)이 쓰는 기호는 연산자 `,` `:n` `|` `&` `!` `( )`, 블록 상태 `[ ]`, 태그 `#`, 이름 붙인 값 `$`, 함수 `이름(인자, 이름=값)`이고 `-`는 쓰지 않습니다. 음수는 값 자리에만 나옵니다(`-e 120/-45`, 좌표 인자). 패턴의 출처·노이즈·변형·위치는 이미 함수 형식으로 옮겼고(`noise(simplex, scale=10)` 등, 2.3 표의 ✓), 값을 이름으로 주는 표기는 `이름=값`입니다.

### 1.4 `util`이 잡동사니

동작 42개에 성격이 다른 것들이 섞여 있습니다.

- 선택 영역 없이 플레이어 주변을 고치는 것: butcher, remove entity, remove block, removeabove, removebelow, replacenear, fill, fillr, drain, fixwater, fixlava, ex, extinguish
- 월드 상태: biome info, biome list, fixlighting, removelighting, setblocklight, setskylight, light, pregen
- 다음 편집에 걸리는 설정: gmask, gsmask, mask, gtexture, gtransform
- 서버·플레이어 설정: limit, timeout, perf, placement, toggleplace, speed, fast, physics
- 작업 제어: cancel, confirm (`system job`이 따로 있음)
- 셈과 찾기: count, distr, calc, searchitem
- 도구: sp (1.1)

### 1.5 인자 이름이 갈림

같은 "놓을 블록"이 `edit set <pattern>`, `brush set <block>`, `brush circle <pattern>`, `brush sphere <block>`으로 다릅니다.

### 1.6 `we_compat` 프리셋의 죽은 대상 (확인 필요)

`examples/presets/we_compat.json`의 대상 71개 중 6개가 트리에 없는 경로를 가리킵니다.

- `//count` → `bp selection count`, `//distr` → `bp selection distr` (실제로는 `util count`, `util distr`)
- `//hsphere`, `//hcyl`, `//hcylinder`, `//hpyramid` → `bp generate h…` (트리에는 `shape sphere … h`만 있음)

`WorldEditLegacyHandler`와 `ShapeCommandHandler`가 `hsphere` 같은 문자열을 따로 읽긴 합니다. 하지만 `/bp generate` 아래에는 아무 낱말이나 받는 인자 자리가 없어서, Brigadier가 먼저 거절할 가능성이 큽니다. 1단계에서 게임 안에서 확인합니다.

### 1.7 묶기가 두 저장소로 갈림 (확인 필요)

브러시와 도구는 둘 다 손에 든 아이템에 클릭 동작을 묶습니다. 그런데 저장하는 곳이 다릅니다(`BrushManager`, `ToolEventHandler`). 코드로 보면 `/bp brush none`은 브러시만 풀고(`BrushLifecycleHandler`), `/bp tool none`은 도구만 풉니다(`ToolCommands`). `list`, `info`도 양쪽에 따로 있습니다. 그래서 `tool none`을 해도 같은 아이템의 브러시는 남을 수 있습니다. 한 아이템에 브러시와 도구가 함께 묶이면 무엇이 이기는지도 확인해야 합니다.

### 1.8 1단계 확인 결과 (2026-12-05)

게임 안 확인은 SulfurFrame으로 `SFAgent` 월드에서 했습니다. 플레이어로 실행해야 하는 명령은 `execute as @p run …`으로 돌렸습니다.

| 확인한 것 | 결과 | 방법 |
|---|---|---|
| `we_compat`의 죽은 대상(1.6) | **실패 확인.** `/bp hsphere stone 3`, `/bp hcyl stone 3 2`는 "잘못된 인수, `bp generate`", `/bp count stone`, `/bp distr`는 "잘못된 인수, `bp selection`"로 끝납니다. `/bp generate sphere stone 3 h`는 됩니다 | 게임 |
| 기본 프리셋을 어디서 읽나 | `we_compat`은 모드에 싣지 않고 사용자가 서버의 `config/buildpali/presets/`에 넣을 때만 씁니다(`GS-PRESET-13`, 일부러 정한 것). 이 실행 폴더에 있는 것은 그렇게 넣어 둔 복사본이고 `examples/presets/we_compat.json`과 한 줄(`searchitem`)만 다릅니다. 남은 것: `CommandAliasRegistry.loadDefaultPresets`가 아직 클래스패스의 `presets/we_compat.json`을 읽으려 합니다. 싣지 않기로 한 파일이라 늘 비어 있는 코드입니다. 그리고 D4의 짧은 이름은 `we_compat`을 넣은 서버에서만 쓸 수 있습니다 | 코드, 파일 비교 |
| 두 묶기 저장소(1.7) | **확인.** 같은 막대기에 `tool superpickaxe single`과 `brush sphere`를 묶으면, `tool list`에는 도구만, `brush list`에는 브러시만 나옵니다. `tool none`은 "both 해제"라고 말하지만 브러시는 남고, `brush none`을 따로 해야 풀립니다 | 게임 |
| 한 아이템에 둘 다 묶였을 때 | 브러시가 이깁니다. `BrushEventHandler`가 `ToolEventHandler`보다 먼저 등록되고, 브러시가 있으면 클릭을 끝냅니다(`SUCCESS`). 그래서 도구는 조용히 가려집니다 | 코드(클릭은 게임에서 하지 않음) |
| 슈퍼 곡괭이 둘(D2) | **`util sp`는 가짜입니다.** `UtilPlayerConfigHandler.executeSuperPickaxe`는 "슈퍼 곡괭이를 켰습니다"만 말하고 아무것도 저장하지 않습니다. 게임에서도 `util sp area 3` 뒤 `tool list`는 비어 있었습니다. 실제로 동작하는 것은 `tool sp`(`ToolEventHandler` → `ToolActionExecutors`)뿐입니다 | 코드, 게임 |
| `brush paint`/`set` | 동의어 아님. paint는 드러난 겉면만 바꾸고(반경 1-20), set은 패턴을 놓습니다(반경 1-50) | 코드, 도움말 |
| `edit lay`/`overlay` | 동의어 아님. lay는 기둥마다 맨 위 블록을 바꾸고, overlay는 그 위에 얹습니다 | 코드, 도움말 |
| `edit relight` / `world relight` | 선택 영역·명시한 상자와 현재 차원의 로드된 청크 전체로 범위를 구분합니다. | 코드 |
| `history distr` / `util distr` | 다른 일. history는 마지막 편집이 놓고 없앤 블록, util은 선택 영역(또는 클립보드)의 분포입니다 | 코드, 도움말 |
| `object paste … all` | 엔티티가 아니라 **숨긴 오브젝트까지** 붙여 넣기(`includeHidden`)입니다 | 코드 |
| 뜻을 몰랐던 플래그 | `selection chunk -s`는 선택 영역을 청크 경계까지 넓힘(`executeChunkExpand`), `brush stencil -w`는 이미지의 흰 곳만 칠함(`onlyWhite`), `schematic export -f`는 같은 이름 파일을 덮어씀(`overwrite`) | 코드 |
| 브러시의 `<block>` 인자(D7) | 이미 패턴을 받습니다(`PatternArgumentType`). 이름만 `<pattern>`으로 바꾸면 됩니다 | 코드 |
| 덤: `brush list` | 목록 줄이 채워지지 않은 틀(`{alias} → {command}`)로 나옵니다. 브러시 이름과 설정이 보이지 않습니다 | 게임 |

## 2. 정할 것과 권하는 답

명세: 트리 구조 규칙은 [CMD-TREE-01](../spec/USER_OPERATIONS.md)이 검사합니다. 2026-12-05: D1-D4와 D6-D8은 아래 권하는 답대로 **[정함]**. D3은 도움말을 예외로 두게 고쳤고(`system help`도 없앰), D5도 1.3의 조사를 보고 아래처럼 고쳐 **[정함]**.

| ID | 정할 것 | 권하는 답 | 이유 |
|---|---|---|---|
| D1 | 브러시의 집 | 브러시는 "손에 든 아이템에 클릭 동작을 묶는 것"이라 도구와 같은 개념입니다. `/bp tool brush …`만 남기고 `/bp brush`를 없앰. 묶기 관리(`none`, `list`, `info`)는 `tool` 하나로 합치고 브러시와 도구를 함께 다룸. 브러시에만 있는 설정(`size`, `mask`, `primary`/`secondary`, `save`/`load`)은 `tool brush` 아래에 둠. `//brush`는 `we_compat`이 `bp tool brush`로 보냄 | 원칙 1·2. 지금은 브러시는 `BrushManager`, 도구는 `ToolEventHandler`에 따로 묶이고, `brush none`과 `tool none`이 각자 자기 것만 풉니다(1.7) |
| D2 | 슈퍼 곡괭이의 집 | `/bp tool sp`(손 아이템에 묶는 도구)만 남기고 `util sp`를 없앰. 하위 낱말은 `single`/`area`/`recursive`, 풀기는 `tool none` | 다른 도구와 같은 방식입니다. 없애기 전에 `UtilCommandExecutor` 쪽에만 있는 동작이 없는지 확인합니다 |
| D3 | 거울 명령 | `system limit`과 `system help`를 없앰. 도움말은 원칙 1의 예외로 여러 자리에서 닿지만, 뒤에 붙이는 `help`는 두지 않음(아래 2.2) | 원칙 1. 두 거울은 죽은 경로를 막으려고 만든 것이고, 고칠 곳은 경로를 보내던 쪽입니다 |
| D4 | 동의어 | 트리에는 긴 이름 하나(`cylinder`, `sphere`, `extinguish`, `jumpto`, `superpickaxe`)만 남기고, 짧은 이름은 `we_compat`과 기본 별칭으로 옮김 | 원칙 1, GUI 명세 원칙 4 |
| D5 | 옵션 표기 | **원래 형태는 `이름=값` 하나**이고, 패턴 함수의 이름 붙인 인자와 같은 표기입니다(`hollow=true`, `entities=true`, `algo=prim`). **한 글자 플래그는 그것을 줄인 별칭**입니다: `-h` = `hollow=true`, `-e` = `entities=true`. 명령은 이름 붙은 옵션만 선언하고, 공통 파서 하나가 플래그를 이름으로 펼친 뒤 넘깁니다. 그래서 순서와 묶음이 자유롭고(`-eb` = `-be` = `-e -b`), 글자의 뜻은 사전(2.3) 한 곳에서 정해져 모든 명령에서 같습니다. 명령에 없는 이름으로 펼쳐지는 플래그는 거절합니다. 효과 없는 옵션(`clipboard paste -n`)은 선언하지 않습니다 | 원칙 1·3. 명령의 원래 경로 하나에 짧은 이름은 별칭 층이 맡는 것과 같은 구조입니다. GUI는 원래 형태를 보내므로 명령 기록이 읽기 쉽고, 도움말은 선언에서 두 표기를 함께 만들 수 있습니다 |
| D6 | `util` 나누기 | 아래 2.1 표 | 원칙 2 |
| D7 | 인자 이름 | 패턴을 받으면 `<pattern>`, 블록 하나만 받으면 `<block>`. 브러시의 `<block>` 자리가 실제로 패턴을 받는지 먼저 확인 | 원칙 4 |
| D8 | 분류가 달라도 이름이 같은 것 | 그대로 둠(`selection sphere`는 선택, `generate sphere`는 짓기, `edit rotate`와 `clipboard rotate`) | 분류가 뜻을 갈라 주므로 원칙 1 위반이 아닙니다 |

### 2.1 D6: `util` 나누기 (권하는 자리)

| 지금 | 갈 곳 | 정할 점 |
|---|---|---|
| butcher, remove entity, remove block, removeabove, removebelow, replacenear, fill, fillr, drain, fixwater, fixlava, extinguish | 새 분류 `near`(플레이어 주변, 선택 영역 없이) | 분류 이름 |
| biome info, biome list, relight, chunkinfo, pregen | `world` | 선택과 독립적인 월드·청크 작업입니다. removelighting·setblocklight·setskylight는 선택 영역에 쓰므로 `edit light`로 갑니다([USER_OPERATIONS](../spec/USER_OPERATIONS.md)). 선택 영역의 바이옴 설정은 `edit biome set`, 조명 재계산은 `edit relight`입니다. |
| gmask, gsmask, mask, gtexture, gtransform | 새 분류 `mask`(`set`, `clear`, `global` 등) | 패턴 문법 정리(`PATTERN_GRAMMAR_DESIGN.md`)와 함께 정함 |
| limit, timeout, perf, placement, toggleplace, speed, fast, physics | `system` | `system config`의 키로 합칠지, 동작으로 둘지 |
| cancel, confirm | `system job` | |
| count, distr | `sel` | `we_compat`이 이미 `selection count`/`selection distr`를 기대합니다(1.6). `history distr`은 다른 일이라 그대로 둠 |
| calc, searchitem | `system` | |
| sp | `tool sp` (D2) | |

### 2.3 D5: 플래그 사전 [정함, 구현함]

명세: [CMD-OPT-01](../spec/USER_OPERATIONS.md). 사전은 코드 한 곳(`FlagDictionary`)에만 있고, 이 문서에 다시 적지 않습니다. 사전의 글자와 부딪치거나 값을 받는 옵션은 이름으로만 씁니다(`algo=`, `mode=erase` 등). 묶음 옵션(미로의 `difficulty=hard`처럼 여러 옵션을 한 이름으로)은 그 명령의 명세 항목에 둡니다.

### 2.4 사용자 플래그 [정함, 구현함] (2026-12-05)

명세: [CMD-OPT-02](../spec/USER_OPERATIONS.md). 이유: 패턴 프리셋(`$이름`)과 별칭처럼 사용자가 자주 쓰는 옵션 묶음에 글자를 붙이되, 기본 사전의 글자는 다시 정할 수 없게 해 같은 글자가 사람마다 다른 뜻이 되지 않게 합니다. GUI와 명령 기록에 펼친 원래 형태를 쓰는지(다른 사람이 복사해 실행해도 같은 결과)는 확인하지 않았습니다.

### 2.2 도움말은 여러 자리에서 닿음 [정함]

명세: [CMD-HELP-01·02](../spec/USER_OPERATIONS.md).

도움말은 명령 팔레트·단축키와 같은 "어디서나 닿는 길"이라, 같은 페이지가 여러 자리에서 열려도 원칙 1 위반으로 보지 않습니다. 지금 트리에서 닿는 자리:

- `/bp help <분류> <동작>` (`HelpCommands`, 어떤 깊이든)
- `/bp <분류>`만 치면 그 분류의 페이지, `/bp <분류> <동작>`을 인자 없이 치면 그 동작의 페이지
뒤에 붙이는 `help`(`/bp <분류> <동작> help`)는 두지 않습니다. 지금 트리에는 `/bp system help` 하나만 있는데, 이것도 없앱니다(D3). 이유는 둘입니다. 모든 명령에 열면 `help`를 값으로 받는 자리(패턴 인자 등)와 부딪칩니다. `system`에만 두면 다른 분류와 어긋납니다.

결과: 분류 14개 → 16개(`util` 없음, `near`·`world`·`mask` 더함). 분류를 늘리기 싫다면 `near`를 `edit`에 넣는 방법도 있지만, `edit`는 "선택 영역에 하는 편집"이라 뜻이 흐려집니다.

### 2.5 마스크 [정함] (2026-12-05)

명세: [CMD-MASK-01·02·05](../spec/USER_OPERATIONS.md). 아래는 정한 이유입니다.

- **마스크는 둘:** 전역 마스크 `/bp mask set <마스크|none>`(WorldEdit `//gmask`, `none`은 해제)와 브러시 마스크 `/bp tool brush mask`(WorldEdit `/mask`). `/bp mask source <마스크|none>`는 FAWE `//gsmask`. 같은 분류의 `source`·`gtexture`가 이미 `none`으로 해제하므로 `mask clear`를 따로 두지 않습니다
- **세션에 두던 "active mask"(`mask mask`)는 없앰.** WorldEdit에 없는 세 번째 마스크였고, 읽는 명령(smooth, naturalize, maze 등 블록마다 놓을 것을 계산하는 명령)은 모두 전역 마스크도 읽습니다. 그 명령 하나에만 걸고 싶으면 옵션 `mask=<마스크>`를 씁니다(그 명령에만, 해제할 것 없음). 모든 명령에서 `mask=`의 뜻은 "이 명령이 바꿔도 되는 곳" 하나입니다. WorldEdit `//smooth`의 "땅으로 볼 블록"(입력 거르기)이 필요해지면 다른 이름(`ground=` 등)으로 따로 더합니다
- **`/bp` 마스크 문법은 프로그래밍의 논리식을 따릅니다:** `|` = 또는, `&` = 그리고, `!` = 아님, `( )` = 묶기, `^` = 배타적 또는(xor, 둘 중 하나만), 우선순위는 `!` > `&` > `^` > `|`(`a|b&c`는 a 또는 (b 그리고 c)). `,`는 구분자만 맡습니다(블록 상태 `[facing=north,half=top]`, FAWE 인자 `#offset[0,-1,0]`, 식 함수 `is('stone',0,-1,0)`, 패턴의 섞기 목록 `50%stone,50%andesite`). 마스크 최상위의 `,`와 마스크 사이의 띄어쓰기는 고칠 형태(`stone|dirt`, `stone&!air`)를 알려 주며 거절합니다. `=` 뒤의 식 마스크는 식 언어라 `&&`·`||`와 띄어쓰기를 그대로 씁니다
- **WorldEdit 문법은 `we_compat` 별칭이 바꿔 넘깁니다.** 별칭 자리표시자 타입 `wemask`(남은 글 전체)가 WorldEdit 마스크를 이 문법으로 바꿉니다: 블록 목록의 `,` → `|`, 띄어쓰기 → `&`, 목록이 다른 마스크와 붙으면 괄호로 묶음. `//gmask stone,dirt !air` → `/bp mask set (stone|dirt)&!air`, `!stone,dirt` → `!(stone|dirt)`. 상태 마스크 `^[a=b]`(속성이 없는 블록도 통과) → `([a=b]|![a])`, 엄격한 `^=[a=b]` → `[a=b]`, FAWE `~[m][1][3]` → `touching(m,1..3)`, `>m` → `above(m)`, `#solid` → `solid()`. FAWE 대괄호 안의 마스크(`#adjacent[!air >stone][1][6]` → `touching(!air&above(stone),1..6)`)도 FAWE 문법의 일부라 같은 변환을 거칩니다
- **블록 표기는 마인크래프트 것을 따르고 `^`·`~`는 좌표에 남깁니다 (2026-12-06).** 상태 마스크는 블록 id에서 이름을 뺀 `[facing=north]`(그 속성과 값이 있는 아무 블록)이고, 값 없는 `[waterlogged]`는 "그 속성이 있음"입니다. 적은 속성은 모두 있어야 합니다. `^`는 마스크 사이의 xor만 맡고, 마스크 첫머리의 `^`·`~`는 고칠 형태(`[..]`, `touching(..)`)를 알려 주며 거절합니다. 마인크래프트에서 `^`·`~`는 로컬·상대 좌표라, 나중에 좌표를 받는 마스크(`offset(^0,^0,^1,m)` 같은)가 생겨도 괄호 안이라 xor와 섞이지 않습니다. 높이 범위 `y(64..128)`도 마인크래프트의 `..` 범위 표기와 같습니다
- **도움말:** `/bp help mask`는 `mask` 분류 쪽, 마스크 문법은 `/bp help mask syntax`

### 2.6 `generate`과 `edit`의 경계, 도형 방향 [정함] (2026-12-09)

명세: [CMD-SHAPE-03·05·06](../spec/USER_OPERATIONS.md).

- **선택 영역 안의 블록을 바꾸는 명령은 `edit`, 한 점에 새로 짓는 명령은 `generate`·`shape`입니다.** 앞쪽은 범위를 `box=`로, 뒤쪽은 자리를 `at=`로 받습니다(원칙 6). 이 기준으로 `generate`·`ore`·`ores`·`caves`를 `edit`로 옮겼습니다(`layers`·`noise`는 먼저 옮김). `generate`에는 `maze`·`tree`·`blob`·`heightmap`·`image`·`curve`·지형지물이 남습니다.
- `maze`는 선택 영역 모양을 따르지만 미로라는 새 구조물을 짓는 생성기라 `generate`에 둡니다. `generatebiome`도 점 둘레(`at=`·`radius=`)를 칠하는 쪽으로 `generate`에 두고, 선택 영역 전체는 `edit biome set`입니다.
- 입력을 거르는 마스크는 `mask=`(바꿔도 되는 곳)와 따로 이름을 붙입니다. `edit ores`의 `ground=`(광맥이 자라는 블록)가 처음입니다.
- **도형의 방향과 배율은 도형마다 인자를 두지 않고 `dir=`·`scale=` 두 옵션으로 모든 도형에 똑같이 줍니다.** 도형은 자기 축(윗면이 +y)으로 만든 뒤 늘이고(`scale=`, 도형 자신의 축), 기준점(`at=`)을 중심으로 돌립니다(`dir=`, 회전만). 임의 각도 회전은 아직 없습니다. 생기면 같은 자리에 더합니다.

### 2.7 범주 구조 [정함] (2026-12-12)

범주는 도메인 축(대상·조건·내용·연산·시간·저장, [`COMMAND_FORM_DESIGN.md`](COMMAND_FORM_DESIGN.md) 1장)을 따르고, 모듈이 아니라 축으로 나눕니다. 모듈은 자기 명령을 이 범주 안에 등록합니다.

| 범주 | 맡는 것 | 지금에서 오는 것 |
|---|---|---|
| `edit` | 선택 영역(`box=`) 안의 블록 바꾸기 | 그대로 |
| `near` | 한 점 둘레(`at=` + 반경)의 기존 지형 고치기 | 그대로, `gen deform`(새 이름) |
| `generate` | 한 점에 새로 짓기: 도형과 생성기. terrain 모듈이 있으면 지역 지형 생성 `generate terrain`도 여기 등록 | `gen`, `shape`, terrain 모듈의 `terrain generate` |
| `selection` | 선택 영역과 저장된 선택 | 그대로 |
| `clipboard` | 작업 중인 클립보드와 그 기록, 나누기(`share`) | `clip`(이름 붙은 슬롯 `save`·`load`·`list`·`delete`는 `schematic`으로) |
| `schematic` | 이름 붙은 블록 덩어리를 저장하는 유일한 곳. 오브젝트 보관본(`.bpobj`)도 같은 목록과 브라우저에 자기 형식으로 들어감 | `schem`, `clip save`·`load`·`list`·`delete`, `object archive` |
| `object` | 오브젝트 고르기·분석·변형 | 그대로(`archive`는 `schematic`으로) |
| `history` | 기록·되돌리기·스냅샷 | 그대로 |
| `world` | 청크·빛 같은 월드 관리 | 그대로 |
| `mask` | 광역 마스크 | 그대로 |
| `tool` | 손에 든 아이템에 묶는 도구와 브러시. 브러시 설정(`size`·`mask`·`primary`·`secondary` …)은 `tool range`·`tool tracemask`처럼 `tool` 바로 아래에서 손에 든 것에 걸리고, `tool brush <종류>`는 종류만 받음 | 그대로(terrain 모듈의 `terrain brush`는 core 브러시의 사본이라 지움) |
| `navigate` | 이동 | `nav` |
| `system` | 설정·작업·성능·진단 | `sys`(사용자 확장은 `custom`으로) |
| `custom` | 사용자가 만드는 것: 별칭·인자 변수·플래그·매크로·프리셋. 브러시 설정 저장(`tool brush save`·`load`·`list`)도 프리셋의 한 종류 | `sys alias`·`args`·`flag`·`macro`·`preset`, `tool brush save`·`load`·`list` |
| `help` | 도움말 | 그대로 |
| `ai` | AI(ai 모듈) | 그대로 |

- **모듈의 몫** [정함] (2026-12-12): 모듈은 쓰는 사람층이 따로이고 그 몫이 크거나 무거운 의존·데이터를 가져올 때만 나눕니다. 작은 지형 고치기(`smooth`·`raise`·`erosion`·`flatten` …)는 모든 층이 쓰므로 core에 두고, 브러시로만 있는 연산(`erosion` `raise` `lower` `flatten` `dilate` `cliff` `gravity` `splatter` `scatter` `morph` `pull` `sweep` `layer`)은 대상을 적는 명령(`edit`의 선택·`box=`, `near`의 `at=`+반경)으로도 부를 수 있게 하고 브러시는 같은 연산을 부릅니다(AI는 클릭할 수 없음). terrain 모듈은 풍경을 만드는 사람층의 몫: 지역 지형 생성(`generate terrain`, 스타일·높이·시드를 적는 한 번의 호출), 침식 시뮬레이션, 이미지·실제 고도 데이터의 높이, 기존 지형의 모양 따라 하기(`InverseNoiseEstimator`), 바이옴에 따른 지역 꾸미기. 지금 모듈에 있는 core 사본(브러시 넷과 `terrain generate`의 노이즈)은 지웁니다. AI 지형 도구(`SculptTerrainTool`)는 한 칸씩 `set` 명령을 늘어놓는 대신 모듈이 있을 때 `generate terrain`을 부릅니다.
- 루트에서 없어지는 범주: `gen`, `shape`, `clip`, `schem`, `sys`, `nav`, `terrain`. 자주 치는 줄임은 기본 별칭 묶음이 맡습니다(원칙 7).
- `generate` 안에서 도움말은 도형과 생성기를 따로 묶어 보여 줍니다. 이름이 겹치는 하위 낱말은 없습니다(2026-12-12 트리에서 확인).
- 정확한 인자 모양(`schematic save`가 오브젝트를 저장하는 형태, 클립보드 슬롯이 없어진 뒤의 `clipboard` 기록)은 범주별 구현([USER_OPERATIONS](../spec/USER_OPERATIONS.md))에서 인자 규칙과 함께 정합니다.
- 권한 노드는 범주를 따르므로(`CMD-PERM-01`) 새 범주(`generate`, `schematic`, `custom` …)의 노드를 새로 줍니다. 출시 전이라 옛 노드를 이어 주지 않습니다.
- 골든 세트 100개 중 22개가 `shape`·`gen`을, 2개가 `clip save`·`load`를 씁니다(2026-12-12). 이 둘은 실행 채점이 가장 낮은 범주(도형 2/12, 생성 2/8)라 새 이름이 생긴 뒤 [AUDITS](../AUDITS.md)의 골든 세트 측정에서 비교합니다.

### 2.8 자리·이름·경계 [정함]

명령 경로는 2.7의 새 범주 이름(`generate`, `system`, `navigate` 등)으로 적습니다. `maze`의 자리는 2.6보다 이 절이 나중 결정입니다.

- **자리 옮기기**: 선택 영역 미로는 `edit maze`(모양은 선택을 따름), 점 기준 원·반원·사분원·사각형 미로는 `generate maze at= ...`로 나눕니다. `generate generatebiome`의 선택 영역 형태는 `edit biome set`과 겹쳐 지우고 점·반경 형태는 `near biome <biome> <radius>`로 옮깁니다. `generate recipe`(arch·pillar·spiral·wall)는 지우고(프리셋·설계도가 대신함) `object recipe repeat`은 `object repeat`으로 바꿉니다.
- **웨이포인트 묶음**: `generate curve waypoint|list|clear|run`과 `generate surface`를 `generate path point|list|clear|line|surface`로 모읍니다. [했음] (2026-12-13): `line`·`surface`는 `points=x,y,z;...`로 준 점도 받고, GUI 경로·면 도구는 이것으로 같은 명령을 탑니다.
- **이름**: `edit lay` → `edit surface`(같은 일을 하는 브러시 `tool brush surface`와 맞춤), `history tz` → `history timezone`, `selection distr`·`history distr` → `distribution`, `selection expandvert` → `selection expand max [up|down|vertical]`(`contract`도 같은 모양), `near fixlava`·`fixwater` → `near fix water|lava|liquid`, `near fill`·`fillr` → `near fill holes <pattern> <radius> [depth=<n>|depth=bottom]`, `near butcher` → `near remove mobs`, `near removeabove`·`removebelow` → `near remove above|below`, `selection refine bbox|hull` → `selection refine box|convex`.  `world chunkinfo`·`world pregen [status|stop]` → `world chunk info`·`world chunk pregen [status|stop]`. 선택 영역에 쓰는 빛 명령은 `edit light`로 모읍니다: `edit relight` → `edit light relight`, `world removelighting` → `edit light clear`, `world setblocklight`·`setskylight <level>` → `edit light block|sky <level>`. 차원 전체를 다시 계산하는 `world relight`만 `world`에 남깁니다.
- **연결 선택**: `selection fuzzy` → `selection connected [max] [connect=face|edge|corner] [match=block|state|solid|any]`. [했음] (2026-12-27): `connect=edge`(18)도 고릅니다([CMD-SELECTION-09](../spec/USER_OPERATIONS.md)).
- **`near`의 마스크**: `near` 명령이 `edit`과 같은 `mask=`(고칠 대상 거르기)를 받고, 광역 마스크도 `edit`과 같은 규칙을 따릅니다.
- **시간대**: 시각 글자의 오프셋(`14:00+09:00`, `14:00Z`) → 플레이어가 정한 값(저장해 재접속 뒤에도 남김) → 접속 때 클라이언트가 보낸 OS 시간대 → 서버 기본값 순으로 정합니다. 언어 설정은 시간대를 정하지 못하므로 쓰지 않고, 시각은 늘 오프셋을 붙여 보여 줍니다. 지금은 `SnapshotManager`가 서버 시간대를 기본으로 씁니다.
- **history**: 종류는 block·selection·clip(brush 설정 기록은 지우는 후보). 실행 취소는 `history undo|redo [kind] [times]` 한 길로 두고(`kind`는 auto·block·selection·clip·all, 줄임말 `sel` 없음) 종류별 하위 명령은 `clear`·`list`만 남깁니다. GUI는 모든 종류를 시간순 타임라인 하나로 보여 주고 Ctrl+Z는 가장 최근 동작을 되돌리며, 한 동작이 여러 종류를 바꾸면(`edit move -s`) 기록 하나로 남겨 한 번에 되돌립니다.
- **`generate deform`**: 한 점 둘레의 기존 지형을 고치므로 `near`로 옮기고, `edit deform`(수식)·`tool brush deform`과 겹치지 않는 이름(`sculpt` 후보)을 씁니다. [했음] (2026-12-13): `near sculpt <raise|lower|smooth|spike|flatten|inflate|pinch|carve|slopepaint|rock> [반경] [세기] [감쇠] [패턴] [at=]`.
- **남는 두 경로 없애기**: `selection undo|redo`(→ `history undo|redo selection`), `tool brush history undo|redo|clear`(→ `history`), `tool inspect`(= `tool blockinfo`), `system menu`(= `system gui`), 선택 완드를 주는 세 길(`tool give selection`·`tool bind selection`·`selection wand on`), `system toggleplace`(= `system placement`). `CommandTreeLint`의 같은 실행기 검사가 다시 생기는 것을 막습니다.
- **범주 이름** [했음] (2026-12-13): `COMMAND_STRUCTURE_DESIGN` 원칙 7대로 `gen`·`clip`·`schem`·`sys`·`nav` → `generate`·`clipboard`·`schematic`·`system`·`navigate`, 자주 치는 줄임(`sel` `gen` `clip` `schem` `sys` `nav`)은 기본 별칭 묶음 `short_names`로(원칙 7). 권한 노드(`buildpali.selection` 등), `AiCommandRunner`의 명령 앞글자 판정, GUI가 보내는 명령 문자열도 같이 바꿨습니다. 범주 안의 줄임·합성어 정리는 아직입니다. [AUDITS](../AUDITS.md)의 2026-12-09 점검 기록에 있는 줄임·합성어 표(`edit regen`, `tool lrbuild`, `nav thru` 등)도 이때 정리합니다.
- **`shape` → `generate`** [했음] (2026-12-13): 도형 아홉(`sphere` `cuboid` `cylinder` `cone` `pyramid` `dome` `torus` `ellipsoid` `circle`)이 `generate` 바로 아래로 옮겼고 권한 노드도 `buildpali.generate` 하나입니다. 도움말은 `generate` 안에서 도형 묶음(`help generate shape`)을 따로 보여 줍니다.
- **`terrain` 범주 없앰** [했음] (2026-12-13): 지형 모듈의 `terrain generate`는 `generate terrain`으로 core 범주에 붙고(권한 노드 `buildpali.generate`), core 브러시의 사본인 `terrain brush`와 그 설정을 적용하던 `terrain apply`는 지웠습니다. 지형 브러시 클래스는 core 브러시 레지스트리에 어댑터로 남습니다. `buildpali.terrain` 노드는 없앴습니다.
- **범주 아래 줄임말** [했음] (2026-12-13): 원칙 7대로 `edit regen`·`selection distr`·`history distr`·`history tz`·`navigate thru`·`selection refine bbox`·`system calc`·`system perf`·`system config`·`system args`·`tool lrbuild`·`world pregen`을 줄이지 않은 이름(`regenerate`·`distribution`·`timezone`·`through`·`boundingbox`·`calculate`·`performance`·`configuration`·`arguments`·`longrangebuild`·`pregenerate`)으로 바꿨습니다. `selection expandvert`는 `selection expand vertical`, `near fillr`는 `near fill`의 `recursive` 옵션이 됐습니다. WorldEdit 습관 이름(`regen` `distr` `thru` `fill` `fillr` `calc`)은 `we_compat` 별칭이 새 경로로 보냅니다. `pos1`·`pos2`는 점 이름(`at=pos1`)으로도 쓰여 그대로 둡니다. `ai config`는 AI 모듈 범주 정리 때 같이 바꿉니다.
- **인자 낱말의 줄임** [했음] (2026-12-13): 별칭이 인자 자리에 닿도록 별칭 묶음에 `words` 절(낱말 → 정식 낱말)을 두었습니다. 키워드 enum의 같은 뜻 낱말은 없애고 `short_names`로 옮겼습니다(방향 `u d n s e w`, 미로 `div` `backtracker` `growing` `dungeon`, 노이즈 `cellular` `worley`). 미로의 정식 낱말은 `div` → `division`. 명세는 CMD-TREE-04.
- **범주 오타**: 루트 별칭 자리가 모든 낱말을 받아 `/bp edti set stone`이 "별칭이 없습니다"로 끝납니다. 별칭도 없으면 "명령이나 별칭이 없습니다"와 가까운 범주·별칭을 권합니다.
- **도움말**: 한국어 도움말은 문체 하나(명사구), 한 개념 한 말(스키매틱·블루프린트 → 하나), 인자와 맞는 설명(`navigate jumpto`, `navigate ascend`)으로 맞춥니다.

### 2.9 브러시 연산의 선택 영역 형태 [정함] (2026-12-13)

브러시로만 있던 지형 연산(`erosion` `raise` `lower` `flatten` `dilate` `gravity` `pull` `morph` `scatter` `splatter` `layer`)은 지금 브러시마다 클릭 둘레 원을 손으로 돌고, 가장자리로 갈수록 약해지는 세기와 위아래 몇 칸의 높이 창(침식은 ±5)을 따로 적습니다. 한 점 형태(`near <연산> <반경>`)는 이 브러시를 그대로 부릅니다([CMD-NEAR-09](../spec/USER_OPERATIONS.md#주변-편집-near)).

- **영역과 연산을 나눔**: 연산 하나는 "어느 칸을 얼마나 세게"를 받아 그 위에서 돕니다. 브러시는 원과 가장자리 감쇠를, `edit <연산>`은 선택 영역(`box=`)의 기둥과 그 높이 전체를 넘깁니다. 연산의 구현은 하나라 브러시와 명령이 갈라지지 않습니다. 고를 수 있던 다른 둘(브러시 도장을 격자로 찍기, 선택을 덮는 큰 브러시 하나)은 겹친 곳에서 두 번 적용되거나(`raise`가 두 번 올림) 가장자리가 약해지고, 둘 다 높이 창에 잘려 버렸습니다.
- **세기**: `edit` 형태는 선택 영역 어디서나 같은 세기이고, `edge=<n>` 옵션을 주면 경계에서 안쪽 n칸 동안 세기를 줄여 밖의 땅과 이어지게 합니다. 기본은 경계 없이 같은 세기입니다.
- **옮기는 순서**: 연산 하나씩 옮깁니다. 옮기기 전에 그 브러시가 정해진 시드·지형에서 내는 결과를 테스트로 고정해 두고, 옮긴 뒤 브러시 결과가 같아야 합니다. `edit` 형태는 다른 `edit` 명령처럼 `mask=`·`box=`를 받습니다.
- **옮긴 뒤 정한 것**(2026-12-13): `edge=`는 세기가 뜻이 있는 연산(raise·lower·flatten·erosion·scatter·splatter)만 받고, 하거나 안 하거나인 연산(surface·morph·dilate)은 받지 않습니다. gravity 브러시의 선택 영역 형태는 이미 있던 `edit fall`이라 두 곳이 한 연산을 씁니다. pull은 플레이어가 선 자리 쪽으로 당기는 연산이라 선택 영역에서는 뜻이 없어 브러시로만 둡니다(블록 옮기기는 `edit move`). `edit layer`(땅 위쪽 몇 칸 칠하기)와 `edit layers`(높이 구간 채우기)는 이름이 둘 다 모호해 없앴습니다(2026-12-13): 앞쪽은 같은 일을 하는 `edit surface`의 `depth=`가 되고, 뒤쪽은 어느 명령·브러시에서나 쓰는 패턴 `height(범위,패턴,...)`가 됩니다([CMD-PAT-09](../spec/USER_OPERATIONS.md)).

## 3. 단계

| 단계 | 할 일 | 끝난 기준 |
|---|---|---|
| 0. 정하기 | D1-D8과 2.1 표를 사용자가 정함 | 이 문서의 표가 [정함]으로 바뀜 |
| 1. 확인 | 1.6의 죽은 대상을 게임 안에서 확인. 1.7의 두 묶기 저장소(풀기, 목록, 한 아이템에 둘 다 묶였을 때)를 게임 안에서 확인. D2의 두 슈퍼 곡괭이, D6의 `light`·`distr`, D7의 브러시 인자를 코드에서 비교 | **끝남(2026-12-05)**, 결과는 1.8 |
| 2. 검사 먼저 | `command-tree.txt`를 읽는 검사를 더함(하네스 케이스 또는 저장해 둔 트리를 보는 `staticAudit`): 같은 실행기를 부르는 두 경로, 대시 없는 옵션 낱말, `util` 분류, 트리에 없는 `we_compat` 대상을 실패로 잡음 | **끝남(2026-12-05).** 규칙은 `CommandTreeLint`(JUnit `CommandTreeLintTest` 7개 PASS), 실제 트리는 하네스 `docs.command_tree_shape`(명세 `CMD-TREE-01`)가 봅니다. 지금 트리에서 FAIL 109건: 옵션 낱말 83, 동의어 10, 글 한 칸 옵션 6, 별칭 대상 6, 거울 2, 같은 묶음 1(`brush` = `tool brush`), 잡동사니 분류 1. 전체 목록은 실행 폴더의 `command-tree-lint.txt` |
| 3. 트리 고치기 | D1-D7을 `ModCommandRegister`와 각 분류 파일에 반영. 공통 옵션 파서와 플래그 사전, 사용자 플래그(2.4)를 만듦. `we_compat`에 짧은 이름과 옛 경로를 더함 | 2단계 검사 통과. 파서와 사용자 플래그는 JUnit으로 확인(순서·묶음, 사전 글자 다시 정하기 거절, 선언 없는 이름 거절). **끝남(2026-12-05)**: `docs.command_tree_shape` PASS(0건), JUnit PASS. 정한 것과 벗어난 점은 3.1 |
| 4. 따라오는 곳 | GUI가 보내는 명령 문자열(`bp_command` 패킷, `GuiEditorPackets`, `EditCommandHelper`), 명령 팔레트, 도움말 트리(`HelpDefaultCategories`), 언어 파일의 `/bp …` 안내, `COMMAND_GUIDE.md`, 하네스 케이스를 새 경로로 바꿈 | `commands.gui_buttons_parse`, `help.covers_every_command`가 PASS. 언어 파일과 문서에 옛 경로가 0개 |
| 5. 기록 | CHANGELOG에 바뀐 경로 표, 정한 것은 `COMMAND_GUIDE.md`와 명세 항목(ID·증거·관련 코드)으로 옮기고 이 문서를 지움 | `docs/README.md`에서 이 문서 줄이 빠짐 |

### 3.1 3단계에서 정한 것과 벗어난 점 (2026-12-05)

- `history rollback`·`rerun`의 `sel` 낱말은 `-s`가 아니라 이름만 있는 `inselection=true`가 됐습니다(`s`는 사전에서 `moveselection`)
- 아무 일도 안 하던 옵션은 이제 조용히 무시하지 않고 거절합니다: `clipboard paste -n`, `clipboard copy`·`cut -b`, `clipboard cut -e`
- `near`, `world`, `mask`는 다른 분류처럼 권한 노드(`buildpali.near` 등, 없으면 OP 2)를 따릅니다. 예전 `util`에는 노드가 없어 누구나 썼습니다
- `/bp help mask`는 마스크 문법 쪽이라, `mask` 분류 쪽은 맨 `/bp mask`나 `/bp help mask <명령>`으로만 열립니다(정할 것)
- `we_compat`의 `hsphere`·`hcyl`·`hcylinder`·`hpyramid`는 없는 명령을 가리켜서 뺐습니다. 별칭은 앞부분만 바꾸므로 끝에 `-h`를 붙일 수 없습니다. 이미 설치된 서버의 프리셋 사본은 바뀌지 않습니다
- 브러시 도움말은 `tool brush` 아래에만 있습니다(따로 떨어진 `brush` 쪽 없음). 미로 선택지 표는 GUI도 함께 쓰도록 `MazeOptionNames`로 옮겼습니다
- `commands.gui_buttons_parse`, `help.covers_every_command`는 3단계 전에도 통과 기록이 없었습니다. 남은 실패(인자 없이는 실행되지 않는 팔레트 항목, 흐름이 없는 `selection refine`·`system preset`)는 이번 변경에서 생긴 것이 아닙니다. `gen.maze_preview_cut_shape`, `gen.maze_level_materials`는 미로가 미리보기와 똑같이 지어지는데도 다른 검사(클라이언트 선택 모양, 층 사이 블록 몇 개)에서 실패합니다. 원인은 아직 보지 않았습니다

## 4. 확인하지 않은 것

- 1.1의 각 쌍이 정말 같은 결과를 내는지(D2만 코드가 다르다는 것을 봤음)
- 1.2의 `paint`/`set`, `lay`/`overlay`가 동의어인지
- 1.6의 대상이 게임 안에서 실제로 실패하는지
- 다른 모듈(terrain, 3dio, ai)이 `/bp` 문자열을 만들어 보내는 곳의 수
- 분류를 옮기면 권한이 어떻게 바뀌는지. 권한 노드는 분류를 따릅니다(`CMD-PERM-01`, `buildpali.<분류>`). 그래서 `util`을 나누면 `buildpali.util`을 준 서버에서 새 분류(`near`, `world`, `mask`)의 권한을 다시 줘야 합니다. 3단계에서 옛 노드를 새 노드로 이어 줄지 정합니다
