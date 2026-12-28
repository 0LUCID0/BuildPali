# WorldEdit·FAWE 사용자를 위한 BuildPali 안내

WorldEdit이나 FAWE를 써 본 사람에게 BuildPali가 무엇이 같고 무엇이 다른지, 어떤 명령이 어디로 가는지, 무엇이 없는지, 옮겨 오는 법을 설명합니다. 명령 하나하나의 인자는 [명령 레퍼런스](COMMAND_GUIDE.md)가 원본이고, 기능별 구현·검증 상태는 [FEATURES](../../spec/FEATURES.md)가 원본입니다. 이 문서는 그 둘을 WorldEdit 쪽 눈으로 다시 묶은 것입니다.

## 1. 한눈에

| | WorldEdit / FAWE | BuildPali |
|---|---|---|
| 명령 모양 | `//set`, `/brush sphere`, `//sp` 같은 평평한 이름 수백 개 | 모두 `/bp <분류> <동작>` 아래. 분류 이름만 보고 무엇이 있을지 짐작할 수 있게 나눔 |
| 옵션 | 명령마다 정한 `-a`, `-e` 같은 글자 | 원래 형태는 `이름=값`(`entities=true`). 한 글자 플래그는 그 줄임이고, 글자의 뜻은 모든 명령에서 같음 |
| 브러시 | `/brush …`가 손에 든 아이템에 묶임 | 똑같이 아이템에 묶지만 도구의 한 종류라 `/bp tool brush …`. 풀기·목록은 `tool`이 함께 다룸 |
| 큰 편집 | WorldEdit은 편집이 끝날 때까지 서버가 멈춤. FAWE는 섹션 단위로 빠르게 씀 | 편집은 서버 작업 대기열의 **작업(job)**. 틱마다 정해진 시간만 쓰고, 멈추기·재개·취소가 됨 |
| 되돌리기 | 블록 편집만 | 블록 편집과 선택 변경을 함께 기록. 아직 도는 편집도 되돌릴 수 있음 |
| 화면 | 명령과 지팡이(선택 표시는 별도 CUI 모드) | 명령에 더해 GUI 에디터(gui 모듈). GUI의 모든 동작은 `/bp` 명령 하나로 서버에 감 |
| 짧은 이름 | 명령 자체가 짧음 | 트리에는 긴 이름 하나만 두고, 짧은 이름은 별칭 층(`we_compat` 팩, 사용자 별칭)이 맡음 |

## 2. 명령 트리

### 2.1 분류

| 분류 | 하는 일 | WorldEdit에서 오는 명령 예 |
|---|---|---|
| `selection` | 선택 영역 만들기·바꾸기·정보 | `//pos1` `//hpos1` `//expand` `//contract` `//shift` `//outset` `//inset` `//size` `//count` `//distr` `//chunk` `//sel` `//desel`(→ `selection clear`) |
| `edit` | 선택 영역에 하는 편집 | `//setbiome` `//set` `//replace` `//walls` `//faces` `//outline` `//overlay` `//center` `//stack` `//move` `//smooth` `//naturalize` `//regen` `//deform` `//hollow` `//line` `//curve` `//forest` `//flora` `//snow` `//thaw` `//green`, `//generate`, FAWE `//ore` `//ores` `//caves`(→ `edit generate`·`ore`·`ores`·`caves`) |
| `shape` | 플레이어 자리에 도형 짓기 | `//sphere` `//cyl` `//pyramid`(속 비우기는 `-h`, 2.3) |
| `generate` | 이미지·나무·바닐라 지형지물처럼 한 점에 새로 짓는 생성 | `//generatebiome`(점 둘레는 `near biome`, 선택 영역은 `edit biome set`) |
| `clipboard` | 클립보드 | `//copy` `//cut` `//paste` `//rotate` `//flip` `/clearclipboard`(→ `clipboard clear`), FAWE `//lazycopy` |
| `schematic` | 설계도 파일 | `/schem save/load/list/delete/formats` |
| `history` | 되돌리기·기록·스냅샷 | `//undo` `//redo` `//clearhistory`, `/snapshot …` `/restore`, FAWE `/history` `//rollback` |
| `tool` | 완드 지급, 손에 든 아이템에 클릭 동작 묶기(브러시 포함) | `//wand`(→ `tool give selection`) `/brush …` `/tool …` `//sp` `/none` `/range` `/tracemask` |
| `near` | 선택 없이 플레이어 주변을 고침 | `//drain` `//fixwater` `//fixlava` `//removeabove` `//removebelow` `//removenear` `//replacenear` `//fill` `//fillr` `/butcher` `/remove` `/ex` `/forestgen` `/pumpkins` |
| `world` | 월드 상태(바이옴·빛) | `/biomelist` `/biomeinfo` `//fixlighting` |
| `mask` | 다음 편집에 걸리는 전역 마스크·변환 | `//gmask`, FAWE `//gsmask` `//gtransform` `//gtexture` |
| `navigate` | 이동 | `/ascend` `/descend` `/ceil` `/thru` `/jumpto` `/up` `/unstuck` |
| `system` | 서버·플레이어 설정, 작업, 별칭·플래그·프리셋, 스크립트 | `//limit` `//timeout` `//perf` `//fast` `/searchitem` `//calc` `/cs` |
| `object` | 월드의 블록 묶음을 오브젝트로 다루기 | (BuildPali만) |
| `ai` | AI 계획·승인, MCP 도구 서버 | (BuildPali만) |

분류 이름이 같은 동작을 갈라 줍니다. `selection sphere`는 구 모양 선택, `shape sphere`는 구 짓기이고, `edit rotate`는 선택 영역을 그 자리에서 돌리고 `clipboard rotate`는 클립보드를 돌립니다.

도움말은 어디서나 닿습니다. `/bp help <분류> <동작>`, 또는 `/bp <분류>`만 치거나 `/bp <분류> <동작>`을 인자 없이 치면 그 페이지가 나옵니다.

### 2.2 명령 하나에 경로 하나

WorldEdit에는 `//cyl`과 `//cylinder`, `/brush s`와 `/brush sphere`처럼 같은 일을 하는 이름이 여럿입니다. BuildPali 트리는 같은 일에 경로를 하나만 둡니다(`cylinder`, `sphere`, `extinguish`, `jumpto`, `superpickaxe`). 짧은 이름은 3절의 별칭 층이 받습니다. 이 규칙은 하네스 `docs.command_tree_shape`와 `CommandTreeLint`가 지킵니다(명세 `CMD-TREE-01`).

### 2.3 옵션: `이름=값`과 한 글자 플래그

옵션은 명령 끝의 옵션 자리 하나에 씁니다. 원래 형태는 `이름=값`이고, 한 글자 플래그는 그것을 줄인 것입니다.

```bash
/bp clipboard copy entities=true biomes=true
/bp clipboard copy -eb            # 같은 뜻. -be, -e -b도 같음
/bp generate sphere stone 10 -h # = hollow=true (WorldEdit의 //hsphere)
/bp edit move 5 up -as       # = skipair=true moveselection=true
```

기본 글자는 모든 명령에서 같은 뜻입니다(`FlagDictionary`).

| 글자 | 펼친 형태 | WorldEdit에서 비슷한 것 |
|---|---|---|
| `-s` | `moveselection=true` | `//move -s`, `//stack -s` |
| `-a` | `skipair=true` | `//paste -a`, `//move -a` |
| `-e` | `entities=true` | `//copy -e` |
| `-b` | `biomes=true` | `//copy -b` |
| `-h` | `hollow=true` | `//hsphere`, `//hcyl`, `//hpyramid`, `/brush sphere -h` |
| `-f` | `filled=true` | 채운 원 브러시 |
| `-c` | `copy=true` | 오브젝트 옮기기 대신 복사 |
| `-d` | `states=true` | `//distr -d` |
| `-r` | `armorstands=true` | `/butcher -r` |

WorldEdit과 다른 점:

- **순서와 묶음이 자유롭습니다.** 공통 파서 하나가 플래그를 이름으로 펼친 뒤 명령에 넘깁니다.
- **명령에 없는 옵션은 거절합니다.** 펼친 이름이 그 명령에 선언돼 있지 않으면 어느 이름이 없는지 알려 주고 실행하지 않습니다. 받기만 하고 효과가 없는 옵션은 두지 않습니다.
- **값을 받는 옵션은 이름으로만 씁니다.** 예: `edit maze`의 `algo=prim shape=circle levels=3`, `distr`의 `from=clipboard`.
- **사용자 플래그.** 기본 사전이 쓰지 않는 글자에 자기 묶음을 붙일 수 있습니다. `/bp custom flag set m algo=prim shape=circle loops=0.2` 뒤에는 `-m`이 그 세 옵션입니다. 기본 글자는 다시 정할 수 없습니다. `custom flag list`, `custom flag delete`로 관리하고, 별칭과 같은 곳(`CommandAliasRegistry`)에 플레이어별로 저장됩니다.
- GUI와 명령 기록에는 펼친 원래 형태가 남습니다. 다른 사람이 복사해 실행해도 같은 결과가 나오게 하려는 것입니다.

### 2.4 브러시는 `/bp tool brush`

브러시는 "손에 든 아이템에 클릭 동작을 묶는 것"이라 도구와 같은 개념입니다. 그래서 `/brush`에 해당하는 것은 `/bp tool brush …` 하나이고, 묶기 관리는 `tool` 하나가 브러시와 도구를 함께 다룹니다.

| WorldEdit / FAWE | BuildPali |
|---|---|
| `/brush sphere stone 5`, `/br s …` | `/bp tool brush sphere stone 5` |
| `/brush cylinder …`, `/br cyl …` | `/bp tool brush cylinder …` |
| `/brush smooth` `raise` `lower` `gravity` `paint` `set` `clipboard` `forest` `butcher` `extinguish`, `/brush apply` | `/bp tool brush <같은 이름>`, `/bp tool apply` |
| FAWE `scatter` `spline` `catenary` `surfacespline` `heightmap` `image` `shatter` `line` `sweep` | `/bp tool brush <같은 이름>` |
| `/size` `/mask` `/material`, FAWE `/transform` | `/bp tool size`, `tool mask`, `tool transform` |
| `/none` | `/bp tool unbind` |
| `/tool tree` `deltree` `lrbuild` `cycler` `info` `repl` `stacker` `floodfill` | `/bp tool bind tree`, `tool bind deletetree`, `tool bind replace` … `/bp tool bind flood` |
| `//sp single/area/recursive` | `/bp tool bind superpickaxe single/area/recursive` |

WorldEdit에 없는 브러시도 같은 자리에 있습니다: `dilate`, `morph`, `gradient`, `texture`, `stencil`, `cliff`, `splatter` 등. 녹이기·거칠게·이음 메우기·섞기·손으로 그리기는 GUI 에디터의 브러시 도구로 씁니다(`EditorBrushActionDispatcher`). 전체 목록은 [브러시 가이드](BRUSH_GUIDE.md)와 `/bp help tool brush`입니다. 브러시 설정은 저장하고 다시 부를 수 있습니다(`custom brush save`/`load`).

### 2.5 비동기 편집 작업

WorldEdit은 편집이 끝날 때까지 서버 스레드를 붙잡습니다. FAWE는 이것을 빠른 쓰기로 줄입니다. BuildPali는 편집을 **작업**으로 만듭니다.

- 무거운 계산(도형, 식, 미로)은 서버 스레드 밖에서 하고, 블록 쓰기는 틱 끝마다 정해진 시간 안에서 나눠 합니다. 그래서 큰 편집 중에도 서버가 멈추지 않습니다(`NF-05`).
- 작업은 서버 전체 대기열에 들어갑니다. 한 사람의 큰 편집이 다른 사람을 막지 않고, 같은 사람의 편집은 보낸 순서대로 적용됩니다(`NF-04`, `PlayerWorkQueue`, `JobFootprint`).
- 큰 편집은 섹션(16×16×16) 단위로 통째로 씁니다(`REG-11`). 빛은 바닐라와 같은 결과로 다시 계산합니다(`NF-07`).
- 작업을 다룹니다: `/bp system job status|list|pause|resume|stop|cancel [id|all]`. `stop`은 바뀐 블록을 남기고, `cancel`은 되돌립니다.
- 한도를 넘는 편집은 확인을 받고 실행합니다(`system configuration limit`, `system configuration timeout`, 확인은 `system job confirm`).
- 모든 편집은 되돌릴 수 있습니다(`NF-03`). 편집이 아직 돌거나 기다리는 중에 `history undo`를 하면 그 편집을 되돌립니다.

속도는 같은 서버에서 WorldEdit·FAWE와 나란히 재는 벤치마크(`BenchmarkHarnessTest`, `NF-06`)로 비교합니다. 숫자는 기계와 실행마다 흔들려서 이 문서에 옮기지 않습니다.

### 2.6 되돌리기와 기록

- `history undo [auto|block|sel|all] [횟수]`: 선택 변경도 되돌릴 수 있습니다. 기본(`auto`)은 마지막 작업이 선택 변경이든 블록 편집이든 그것을 되돌립니다.
- 기록 목록·찾기·시점 이동(`history list`, `history find`), 반경 되돌리기(`history rollback`, FAWE `//rollback`에 해당), 스냅샷(`history snapshot …`)이 있습니다.
- 여러 사람이 같은 칸을 고쳤을 때 동작이 다릅니다. 예: A가 돌을 놓고, B가 그 칸을 금으로 바꾼 뒤, A가 되돌립니다.

  | 순서 | WorldEdit·FAWE | BuildPali |
  |---|---|---|
  | A가 되돌림 | 기록해 둔 이전 블록을 그대로 써서 B의 금이 지워짐 | A의 편집만 없던 일로 함: B의 금은 남음 |
  | 이어서 B가 되돌림 | A가 되돌린 돌이 다시 생김 | 두 편집 전 블록(공기)이 돌아옴 |
  | A가 되돌린 뒤 다시 실행 | 그 칸을 덮어씀 | 지금 하는 새 편집처럼 덮어씀. 다시 되돌리면 B의 금이 돌아옴 |

  `history rollback <플레이어>`(FAWE `//history rollback -u <이름>`)도 같습니다. FAWE의 롤백은 대상의 이전 블록을 그대로 써서 뒤에 다른 사람이 놓은 블록까지 지우고, 실행한 사람의 `//undo`로 되돌릴 수 없습니다. BuildPali의 롤백은 뒤에 다른 사람이 바꾼 칸을 남기고, 실행한 사람의 기록에 남아 `undo`로 되돌릴 수 있습니다.

  BuildPali는 남겨 두거나 덮어쓴 칸이 있으면 그 수를 알려 줍니다. 손으로 부순 블록처럼 기록에 없는 변경은 이 판단에 들어가지 않습니다.
- WorldEdit과 함께 설치해도 기록은 따로입니다. BuildPali 편집은 `/bp history undo`, WorldEdit 편집은 `//undo`로 되돌립니다([호환 가이드](../MOD_COMPATIBILITY.md) 7절).

### 2.7 선택

WorldEdit 선택 모양(직육면체, 다각형, 타원체, 구, 원기둥, 볼록)에 더해:

- **여러 선택을 합치고 빼기**(`selection union`, `selection intersect`, `selection subtract`), 마술봉 선택(`selection connected`), 올가미 선택(`selection lasso`).
- **선택을 마스크로 거르기**: `selection trim [마스크]`는 상자를 마스크에 맞는 블록까지 줄입니다(WorldEdit `//trim`). 선택을 맞는 블록만 남은 블록 집합으로 바꾸는 필터는 GUI 선택 패널에 있습니다.
- **어떤 모양이든 다듬기**: `selection refine grow|shrink|smooth|distort|box|convex`. 블록은 그대로이고 선택만 바뀝니다.
- 선택은 저장하고(`selection region save`) 다시 접속해도 남게 할 수 있습니다(`SEL-10`).

### 2.8 마스크와 패턴

- `/bp` 마스크와 패턴은 모두 마인크래프트 표기에 논리 연산·함수를 더한 네이티브 문법을 씁니다(마스크: `above(stone)`, `solid()`, `stone|dirt`, 패턴: `weight(3,stone),dirt`, `noise(simplex,stone,dirt,size=10)`, `gradient(y,stone,dirt)`). WorldEdit/FAWE 표기를 치면 바꿔 쓴 표기를 보여 주며 거절하고, `we_compat` 팩의 호환 별칭은 그 표기를 변환해서 넘깁니다([명령어 가이드](COMMAND_GUIDE.md) 마스크·패턴 절).
- 이름 붙인 값은 `$이름`으로 부릅니다([패턴 문법 설계](../PATTERN_GRAMMAR_DESIGN.md)).
- 전역 마스크는 `mask` 분류입니다: `//gmask` → `/bp mask set`, `//gsmask` → `/bp mask source`, `//gtransform` → `/bp mask transform`, `//gtexture` → `/bp mask texture`.

### 2.9 설계도 파일

- WorldEdit의 `.schem`(Sponge 형식)을 읽고 씁니다(`SpongeSchemIO`). 옛 `.schematic`도 읽습니다(`LegacySchematicIO`). 둘 다 3D I/O 모듈이 필요합니다.
- BuildPali 자체 저장 형식은 바닐라 구조물 `.nbt`입니다. WorldEdit 폴더(`config/worldedit/schematics`)의 `.schem`은 BuildPali 목록에도 읽기 전용으로 보이고, `/bp schematic export`로 그 폴더에 `.schem`을 씁니다.

## 3. 옮겨 오기: `we_compat` 팩

손에 익은 WorldEdit 이름을 그대로 쓰려면 [`examples/presets/we_compat.json`](../../../examples/presets/we_compat.json)을 서버의 `config/buildpali/presets/`에 넣고 서버를 시작합니다. 모드 안에 싣지 않으므로 넣은 서버에서만 쓸 수 있습니다(`GS-PRESET-13`). 설치한 팩은 `/bp custom preset list`로 확인합니다.

이 팩은 WorldEdit 이름을 BuildPali 경로로 보내는 별칭 묶음입니다.

- `"set": "bp edit set"`이면 `/bp set stone`이 `/bp edit set stone`이 됩니다. 별칭 뒤에 쓴 말은 그대로 뒤에 붙습니다.
- 루트 명령 `/<이름>`은 그 이름이 비어 있을 때만 붙습니다. WorldEdit이 설치돼 있으면 `//<이름>` 루트는 만들지 않습니다. 어느 별칭이 왜 루트로 붙지 않았는지는 `/bp custom alias root list`가 보여 줍니다. 별칭은 `/bp <이름>`으로는 늘 실행됩니다.

팩이 덮는 이름:

| 무리 | 이름 → 경로 |
|---|---|
| 선택 | `wand` → `tool give selection`, `hpos1`/`hpos2` → `selection pos1 ray`/`selection pos2 ray`, `pos1` `pos2` `chunk` `expand` `contract` `shift` `outset` `inset` `trim` `size` → `selection …`, `desel` `deselect` → `selection clear`, `count` `distr` → `selection count`/`selection distribution` |
| 편집 | `set` `replace` `walls` `faces`(`outline` 포함) `center`(`middle` 포함) `line` `hollow` `stack` `move`(둘 다 첫 수를 빼면 1) `naturalize` `overlay` `green` `snow` `thaw` `smooth` `snowsmooth` `deform` `regen` `update`(`fixblocks` 포함) → `edit …` |
| 도형 | `sphere` `cyl`(높이를 빼면 1) `cylinder` `pyramid` `cone` `torus` `dome` `ellipsoid` `feature` `structure` → `generate …`, `hsphere` `hcyl` `hpyramid` → 같은 도형에 `hollow=true` |
| 클립보드 | `copy` `cut` `paste` `rotate` `flip`(`mirror` 포함) → `clipboard …`, `clearclipboard` → `clipboard clear` |
| 기록 | `undo` `redo` → `history …`, `clearhistory` → `history clear`, `snapshot` `snap` → `history snapshot` |
| 도구 | `brush` → `tool brush`, `none` → `tool unbind`, `sp` `superpickaxe` → `tool bind superpickaxe` |
| 주변·월드 | `drain` `ex` `ext` `extinguish` `forestgen` `pumpkins` → `near …`, `fixwater` `fixlava` → `near fix water/lava`, `butcher` → `near remove mobs`, `removeabove` `removebelow` → `near remove above/below`, `removenear` → `near remove block`, `replacenear` → `near replace`, `remove` → `near remove entity`, `forest` `flora` → `edit …`(밀도 0~100을 0..1로 바꿔 넘김, `forestgen` `pumpkins`도 같음), `setbiome` → `edit biome set`, `biomelist` → `world biome list`, `biomeinfo` → `world biome info`, `calc` `calculate` `eval` → `system calculate`, `searchitem` → `system searchitem` |
| 이동 | `jumpto` `j` `thru` `up` `ascend` `descend` `ceil` `unstuck` → `navigate …` |
| 설계도 | `schemload` `schemsave` `schemdelete` `schemlist` → `schematic …`, `schem` → `schematic` |

팩이 덮지 않는 것:

- **하위 낱말의 짧은 이름**(`/br s`, `/brush cyl`): 별칭은 첫 낱말 하나만 바꿉니다. `/bp tool brush sphere …`, `/bp tool brush cylinder …`처럼 긴 이름을 쓰거나, 자주 쓰는 조합은 자기 별칭으로 만듭니다.
- 팩에 없는 WorldEdit 명령(`//sel`, `//curve`, `/restore`, `/tool` 등)은 2.1 표의 경로를 직접 쓰거나 별칭을 더합니다.

자기 별칭은 인자 자리를 가질 수 있습니다.

```bash
/bp custom alias add hs "bp generate sphere $block $radius -h" block=pattern(default=stone) radius=integer(default=8)
/bp hs glass 12           # → /bp generate sphere glass 12 -h
```

별칭·플래그·패턴 프리셋은 프리셋 묶음(`PresetPackCodec`)으로 내보내고 다른 서버에서 가져올 수 있습니다.

## 4. 없거나 해당하지 않는 것

일부러 하지 않기로 한 것입니다([FEATURES](../../spec/FEATURES.md) "범위 밖").

| WorldEdit / FAWE | 이유 |
|---|---|
| `/delchunks`, FAWE 오프라인 리전 파일 작업 | 되돌릴 수 없는 오프라인 작업. BuildPali 편집은 모두 되돌릴 수 있어야 함 |
| `//reorder`, `//watchdog` | 작업 대기열이 대신함(2.5) |
| `/world` | 서버 하나의 플레이어 월드만 편집 |
| `/drawsel`, WorldEdit CUI | GUI가 선택을 직접 그림 |
| CraftScripts | 없음. 반복 작업은 매크로(`/bp custom macro record`·`play`)와 별칭(`/bp custom alias`)으로 |
| FAWE 기록 가져오기, 웹 업로드·내려받기 | 웹 서비스 없음 |
| FAWE `=expr` 패턴, `#fullcopy` | 블록 하나씩 정하는 패턴 구조 밖 |
| Forge, 다른 Minecraft 버전 | [ROADMAP](../../ROADMAP.md) 4단계 |

## 5. BuildPali에만 있는 것 (간단히)

- **GUI 에디터**: 기즈모 이동·회전, 면 밀어내기, 편집 카메라, 블록 팔레트, 작업 모니터. GUI의 모든 동작은 `/bp` 명령 하나로 나타낼 수 있고 그 명령을 복사할 수 있습니다. 자세한 것은 [Axiom 사용자를 위한 안내](FROM_AXIOM.md)와 [GUI 화면 명세](../../spec/GUI_SCREEN_SPEC.md).
- **생성**: 미로, 절차적 나무, 바닐라 지형지물·구조물(`generate feature`, `generate structure`), 이미지·높이맵, 색·그라디언트 패턴.
- **클립보드**: 자유 각도 회전·확대, 이름 붙인 여러 슬롯, 클립보드 기록, 붙여넣기 미리보기.
- **별칭·매크로·사용자 플래그·패턴 프리셋**과 그 묶음 내보내기.
- **권한**: 분류마다 권한 노드(`buildpali.<분류>`). 권한 모드가 답하면 그것을 따르고, 답이 없으면 OP 레벨로 판단합니다([서버 관리 가이드](SERVER_ADMIN_GUIDE.md)).
- **AI**: `/bp ai` 계획·승인, 로컬 모델 우선, MCP 도구 서버([AI 가이드](../ai/AI_AGENT_GUIDE.md)).
