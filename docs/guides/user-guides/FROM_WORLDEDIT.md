# WorldEdit·FAWE 사용자를 위한 BuildPali 안내

첫날은 아는 명령을 그대로 쓰면 됩니다. 그다음 정식 문법이 왜 더 쉬운지, WorldEdit·FAWE와 견주어 더하거나 다르게 한 것은 무엇인지, 없거나 다르게 동작하는 것은 무엇인지 차례로 설명합니다. 기능 하나하나의 비교와 출처는 [건축 도구 기능 비교](../../FEATURE_COMPARISON.md)에 있습니다. 명령 하나하나의 인자는 [명령 레퍼런스](COMMAND_GUIDE.md)가, 기능별 구현·검증 상태는 [FEATURES](../../spec/FEATURES.md)가 원본입니다.

## 1. 첫날: 아는 명령 그대로

### 1.1 그냥 치면 됩니다

```bash
//wand
//pos1 10,64,-3
//set 50%stone,50%dirt
//replace stone,dirt glass
//copy -e
//paste -a
//stack 3 north -a
/br sphere stone 5
//undo
```

WorldEdit 이름을 받는 별칭 묶음 `we_compat`이 모드에 들어 있고 켜져 있습니다. WorldEdit 표기의 마스크·패턴·수식도 이 묶음이 바꿔서 넘깁니다.

별칭을 쓰면 실제로 실행된 정식 명령을 한 줄로 보여 줍니다. 쓰다 보면 정식 문법이 눈에 익습니다.

```
//set 50%stone,50%dirt
→ /bp edit set weight(50,stone),weight(50,dirt)
```

별칭마다 처음 세 번만 보입니다. `/bp system configuration output.alias_expand always`로 늘 보거나 `off`로 끕니다.

### 1.2 WorldEdit와 함께 깔았다면

- `we_compat`은 꺼진 채 시작합니다. `//set`은 WorldEdit가 실행하고, BuildPali는 `/bp …`로 씁니다. `/bp custom preset list`가 꺼진 이유를 보여 줍니다.
- 그래도 켜려면 `/bp custom preset on we_compat`입니다. WorldEdit가 이미 가진 이름은 켜도 WorldEdit 것이고, `/bp set stone`처럼 `/bp` 아래에서는 묶음의 별칭이 실행됩니다.
- 기록은 따로입니다. BuildPali 편집은 `/bp history undo`, WorldEdit 편집은 `//undo`로 되돌립니다([호환 가이드](../MOD_COMPATIBILITY.md) 3절).
- WorldEdit 없이도 이 이름들이 필요 없으면 `/bp custom preset off we_compat`으로 끕니다.

### 1.3 어떤 이름을 받나

| 무리 | 이름 → 경로 |
|---|---|
| 선택 | `wand` → `tool give selection`, `hpos1`/`hpos2` → `selection pos1 aim`/`selection pos2 aim`, `pos1` `pos2` `chunk` `expand` `contract` `shift` `outset` `inset` `trim` `size` → `selection …`, `desel` `deselect` → `selection clear`, `count` `distr` → `selection count`/`selection distribution`, `sel` → `selection wand mode …`(아래 표) |
| 편집 | `set` `replace`(`re` `rep` 포함) `walls` `faces`(`outline` 포함) `center`(`middle` 포함) `line` `hollow` `stack` `move`(`mv` 포함. 둘 다 첫 수를 빼면 1) `naturalize` `overlay` `green` `snow` `thaw` `smooth` `snowsmooth` `deform` `regen` `update`(`fixblocks` 포함) `generate`(`gen` `g` 포함) `ores` `caves` `fall` `revolve` → `edit …`, `relight` `fixlighting` → `edit light relight` |
| 도형 | `sphere` `cyl`(높이를 빼면 1) `cylinder` `pyramid` `cone` `torus` `dome` `ellipsoid` `feature` `structure` → `generate …`, `hsphere` `hcyl` `hpyramid` → 같은 도형에 `hollow=true`, `curve` → `generate path line` |
| 클립보드 | `copy`(`cp` 포함) `lazycopy` `cut` `paste` `rotate` `flip`(`mirror` 포함) → `clipboard …`, `clearclipboard` `clearclip` → `clipboard clear` |
| 기록 | `undo` `redo` → `history …`, `clearhistory` → `history clear`, `snapshot` `snap` → `history snapshot`, `restore` → `history snapshot restore` |
| 도구 | `brush` `br` → `tool brush`, `range` `tracemask` → `tool range`/`tool tracemask`, `none` `unbind` → `tool unbind`, `tool` `repl` `flood`(`floodfill` 포함) `deltree` `tree` `cycler` `stacker` `lrbuild` `navwand` `farwand` `selwand` `superpickaxe`(`sp` `pickaxe` 포함) → `tool bind …` |
| 주변·월드 | `drain` `ex` `ext` `extinguish` `forestgen` `pumpkins` → `near …`, `fixwater` `fixlava` → `near fix water/lava`, `butcher` → `near remove mobs`, `removeabove` `removebelow` → `near remove above/below`, `removenear` → `near remove block`, `replacenear` → `near replace`, `remove`(`rem` `rement` 포함) → `near remove entity`, `forest` `flora` → `edit …`(밀도 0~100을 0..1로 바꿔 넘김, `forestgen` `pumpkins`도 같음), `setbiome` → `edit biome set`, `biomelist`(`biomels` `listbiomes` 포함) → `world biome list`, `biomeinfo` → `world biome info`, `calc` `calculate` `eval` `evaluate` `solve` → `system calculate`, `searchitem`(`search` `l` 포함) → `system searchitem`, `confirm` `cancel` → `system job confirm/cancel` |
| 이동 | `jumpto` `j` `thru` `up` `ascend`(`asc` 포함) `descend`(`desc` 포함) `ceil` `unstuck` → `navigate …` |
| 설계도 | `schemload` `schemsave` `schemdelete` `schemlist` → `schematic …`, `schem` → `schematic` |

다른 모드나 게임이 이미 쓰는 `/이름`은 가져오지 않습니다(예: 바닐라 `/fill`). 어느 이름이 왜 빠졌는지는 `/bp custom alias root list`가 보여 주고, `/bp <이름>`으로는 늘 실행됩니다.

낱말이 서로 다른 곳은 묶음이 바꿔서 넘깁니다.

| WorldEdit·FAWE에서 친 것 | 실행되는 것 |
|---|---|
| `//set 35:14`, `//replace 1 50%35:14,50%5` | 숫자 ID를 지금 이름으로: `red_wool`, `stone`, `oak_planks`. 마스크에서 수만 쓰면(`53`) 상태를 가리지 않습니다 |
| `//set =x%16` | `/bp edit set expr(x%16)`. 식의 값을 숫자 ID로 읽고, 그 번호의 블록이 없으면 그 칸을 그대로 둡니다 |
| `//set slot5` | `/bp edit set slot(5)`. 인벤토리 칸의 블록이고 번호는 게임과 같이 0부터입니다: 0~8이 핫바, 9~35가 그 위 칸 |
| `//replace #clipboard air` | `/bp edit replace clipboard() air`. 클립보드에 복사한 그 자리에서 견주어, 복사했을 때와 블록과 상태가 같은 칸만 맞습니다 |
| `//set #anglecolor[4]` | `/bp edit set anglecolor(4)`. 양옆 4블록에 걸친 경사로 음영을 줍니다 |
| `//copy -be -m stone`, `//cut 35:14 -m stone` | `… -be mask=stone`, `… fill=red_wool mask=stone` |
| `//paste -ab -m stone`, `//paste -n` | `… -ab mask=stone`, `… selectonly=true` |
| `//expand vert` | `/bp selection expand max vertical` |
| `//sel cyl`, `//sel poly`, `//sel convex`, `//sel fuzzy`, `//sel` | `selection wand mode cylinder`, `selection lasso`, `selection lasso3d`, `selection connected`, `selection clear` |
| `//curve stone 2` | `/bp generate path line stone 0.5 2`. 지나갈 점은 `/bp generate path point`로 먼저 찍습니다 |
| `/br s 35:14 5`, `/brush cyl -h stone 5 3` | `tool brush sphere red_wool 5`, `tool brush cylinder stone 5 3 -h` |
| `/tool repl stone`, `/tool farwand`, `/tool none` | `tool bind replace stone`, `tool bind selection`, `tool unbind` |

공개 설명서는 `slot5`의 번호를 어디부터 세는지, 마스크 `#clipboard`를 월드의 어디에 맞추는지 적지 않습니다. 위의 뜻은 BuildPali가 정한 것입니다.

`//copy -m`에서 맞지 않는 칸은 WorldEdit에서는 공기로 담기지만, 여기서는 담지 않습니다. 붙여넣으면 그 칸에는 원래 있던 블록이 남습니다.

묶음에 없는 명령은 2.1 표의 경로를 직접 쓰거나 별칭을 더합니다.

자기 별칭은 인자 자리를 가질 수 있습니다.

```bash
/bp custom alias add hs "bp generate sphere $block $radius -h" block=pattern(default=stone) radius=integer(default=8)
/bp hs glass 12           # → /bp generate sphere glass 12 -h
```

별칭·플래그·패턴 프리셋은 프리셋 묶음(`PresetPackCodec`)으로 내보내고 다른 서버에서 가져올 수 있습니다.

## 2. 정식 문법이 쉬운 이유

이름 수백 개를 외우는 대신 규칙 하나를 익힙니다: `/bp <분류> <동작> <인자> 옵션=값`. 탭을 누르면 다음에 올 수 있는 것이 뜨고, 값이 틀리면 실행하기 전에 어디가 틀렸는지 알려 줍니다.

### 2.1 분류

| 분류 | 하는 일 | WorldEdit에서 오는 명령 예 |
|---|---|---|
| `selection` | 선택 영역 만들기·바꾸기·정보 | `//pos1` `//hpos1` `//expand` `//contract` `//shift` `//outset` `//inset` `//size` `//count` `//distr` `//chunk` `//sel` `//desel`(→ `selection clear`) |
| `edit` | 선택 영역에 하는 편집 | `//setbiome` `//set` `//replace` `//walls` `//faces` `//outline` `//overlay` `//center` `//stack` `//move` `//smooth` `//naturalize` `//regen` `//deform` `//hollow` `//line` `//forest` `//flora` `//snow` `//thaw` `//green`, `//generate`, FAWE `//ore` `//ores` `//caves`(→ `edit generate`·`ore`·`ores`·`caves`) |
| `generate` | 도형·이미지·나무·바닐라 지형지물처럼 한 점에 새로 짓기 | `//sphere` `//cyl` `//pyramid`(속 비우기는 `-h`, 2.3), `//curve`(→ `generate path line`), `//generatebiome`(점 둘레는 `near biome`, 선택 영역은 `edit biome set`) |
| `clipboard` | 클립보드 | `//copy` `//cut` `//paste` `//rotate` `//flip` `/clearclipboard`(→ `clipboard clear`), FAWE `//lazycopy` |
| `schematic` | 설계도 파일 | `/schem save/load/list/delete/formats` |
| `history` | 되돌리기·기록·스냅샷 | `//undo` `//redo` `//clearhistory`, `/snapshot …` `/restore`, FAWE `/history` `//rollback` |
| `tool` | 완드 지급, 손에 든 아이템에 클릭 동작 묶기(브러시 포함) | `//wand`(→ `tool give selection`) `/brush …` `/tool …` `//sp` `/none` `/range` `/tracemask` |
| `near` | 선택 없이 플레이어 주변을 고침 | `//drain` `//fixwater` `//fixlava` `//removeabove` `//removebelow` `//removenear` `//replacenear` `//fill` `//fillr` `/butcher` `/remove` `/ex` `/forestgen` `/pumpkins` |
| `world` | 월드 상태(바이옴·빛) | `/biomelist` `/biomeinfo` `//fixlighting` |
| `mask` | 다음 편집에 걸리는 전역 마스크·변환 | `//gmask`, FAWE `//gsmask` `//gtransform` `//gtexture` |
| `navigate` | 이동 | `/ascend` `/descend` `/ceil` `/thru` `/jumpto` `/up` `/unstuck` |
| `system` | 서버·플레이어 설정, 작업 | `//limit` `//timeout` `//perf` `//fast` `/searchitem` `//calc` |
| `object` | 월드의 블록 묶음을 오브젝트로 다루기 | (BuildPali만) |
| `ai` | AI 계획·승인, MCP 도구 서버 | (BuildPali만) |

분류 이름이 같은 동작을 갈라 줍니다. `selection sphere`는 구 모양 선택, `generate sphere`는 구 짓기이고, `edit rotate`는 선택 영역을 그 자리에서 돌리고 `clipboard rotate`는 클립보드를 돌립니다.

도움말은 어디서나 닿습니다. `/bp help <분류> <동작>`, 또는 `/bp <분류>`만 치거나 `/bp <분류> <동작>`을 인자 없이 치면 그 페이지가 나옵니다.

### 2.2 명령 하나에 경로 하나

WorldEdit에는 `//cyl`과 `//cylinder`, `/brush s`와 `/brush sphere`처럼 같은 일을 하는 이름이 여럿입니다. BuildPali 트리는 같은 일에 경로를 하나만 둡니다(`cylinder`, `sphere`, `extinguish`, `jumpto`, `superpickaxe`). 짧은 이름은 1절의 별칭이 받습니다.

### 2.3 옵션: `이름=값`과 한 글자 플래그

옵션은 명령 끝의 옵션 자리 하나에 씁니다. 원래 형태는 `이름=값`이고, 한 글자 플래그는 그것을 줄인 것입니다.

```bash
/bp clipboard paste skipair=true origin=true
/bp clipboard paste -ao           # 같은 뜻. -oa, -a -o도 같음
/bp generate sphere stone 10 -h # = hollow=true (WorldEdit의 //hsphere)
/bp edit move 5 up -as       # = skipair=true moveselection=true
```

기본 글자는 모든 명령에서 같은 뜻입니다(`FlagDictionary`).

| 글자 | 펼친 형태 | WorldEdit에서 비슷한 것 |
|---|---|---|
| `-s` | `moveselection=true` | `//move -s`, `//stack -s` |
| `-a` | `skipair=true` | `//paste -a`, `//move -a` |
| `-e` | `entities=true` | `//copy -e` |
| `-b` | `biomes=true` | `//copy -b`, `//paste -b`(둘 다 적어야 바이옴이 옮겨짐) |
| `-h` | `hollow=true` | `//hsphere`, `//hcyl`, `//hpyramid`, `/brush sphere -h` |
| `-f` | `filled=true` | 채운 원 브러시 |
| `-c` | `copy=true` | 오브젝트 옮기기 대신 복사 |
| `-d` | `states=true` | `//distr -d` |
| `-r` | `armorstands=true` | `/butcher -r` |

WorldEdit과 다른 점:

- **순서와 묶음이 자유롭습니다.** 공통 파서 하나가 플래그를 이름으로 펼친 뒤 명령에 넘깁니다.
- **명령에 없는 옵션은 거절합니다.** 펼친 이름이 그 명령에 선언돼 있지 않으면 어느 이름이 없는지 알려 주고 실행하지 않습니다. 받기만 하고 효과가 없는 옵션은 두지 않습니다.
- **값을 받는 옵션은 이름으로만 씁니다.** 예: `edit maze`의 `algo=prim shape=circle levels=3`, `selection distribution`의 `from=clipboard`.
- **사용자 플래그.** 기본 사전이 쓰지 않는 글자에 자기 묶음을 붙일 수 있습니다. `/bp custom flag set m algo=prim shape=circle loops=0.2` 뒤에는 `-m`이 그 세 옵션입니다. 기본 글자는 다시 정할 수 없습니다. `custom flag list`, `custom flag delete`로 관리하고, 별칭과 같은 곳(`CommandAliasRegistry`)에 플레이어별로 저장됩니다.
- GUI와 명령 기록에는 펼친 원래 형태가 남습니다. 다른 사람이 복사해 실행해도 같은 결과가 나오게 하려는 것입니다.

### 2.4 브러시는 `/bp tool brush`

브러시는 "손에 든 아이템에 클릭 동작을 묶는 것"이라 도구와 같은 개념입니다. 그래서 `/brush`에 해당하는 것은 `/bp tool brush …` 하나이고, 묶기 관리는 `tool` 하나가 브러시와 도구를 함께 다룹니다.

| WorldEdit / FAWE | BuildPali |
|---|---|
| `/brush sphere stone 5`, `/br s …` | `/bp tool brush sphere stone 5` |
| `/brush cylinder …`, `/br cyl …` | `/bp tool brush cylinder …` |
| `/brush smooth` `raise` `lower` `gravity` `paint` `set` `clipboard` `extinguish` `erode` `morph`, `/brush apply` | `/bp tool brush <같은 이름>`, `/bp tool apply` |
| 참나무 숲 | `/bp tool brush feature minecraft:oak 8 0.1` |
| `/brush splatter stone 5` | `/bp tool brush scatter stone 5 0.5 cells=all edge=5` |
| `/brush butcher`, `/brush dilate`, FAWE `populateschematic` | `/bp tool brush removemobs`, `… fillgaps`, `… scatterclipboard` |
| FAWE `scatter` `spline` `catenary` `surfacespline` `heightmap` `image` `shatter` `line` `sweep` `stencil` `cliff` | `/bp tool brush <같은 이름>` |
| `/size` `/mask` `/material`, FAWE `/transform` | `/bp tool size`, `tool mask`, `tool transform` |
| `/none` | `/bp tool unbind` |
| `/tool tree` `deltree` `lrbuild` `cycler` `info` `repl` `stacker` `floodfill` | `/bp tool bind tree`, `tool bind deletetree`, `tool bind replace` … `/bp tool bind flood` |
| `//sp single/area/recursive` | `/bp tool bind superpickaxe single/area/recursive` |

WorldEdit·FAWE의 브러시 목록에 없는 브러시도 같은 자리에 있습니다: `gradient`, `texture` 등. 녹이기·거칠게·이음 메우기·섞기·손으로 그리기는 GUI 에디터의 브러시 도구로 씁니다(`EditorBrushActionDispatcher`). 전체 목록은 [브러시 가이드](BRUSH_GUIDE.md)와 `/bp help tool brush`입니다. 브러시 설정은 저장하고 다시 부를 수 있습니다(`custom brush save`/`load`).

### 2.5 마스크와 패턴

- `/bp` 마스크와 패턴은 모두 마인크래프트 표기에 논리 연산·함수를 더한 네이티브 문법을 씁니다(마스크: `above(stone)`, `solid()`, `stone|dirt`, 패턴: `weight(3,stone),dirt`, `noise(simplex,stone,dirt,size=10)`, `gradient(y,stone,dirt)`). WorldEdit/FAWE 표기를 치면 바꿔 쓴 표기를 보여 주며 거절하고, `we_compat` 묶음의 별칭은 그 표기를 변환해서 넘깁니다([명령어 가이드](COMMAND_GUIDE.md) 마스크·패턴 절).
- 이름 붙인 값은 `$이름`으로 부릅니다([패턴 문법 설계](../PATTERN_GRAMMAR_DESIGN.md)).
- 전역 마스크는 `mask` 분류입니다: `//gmask` → `/bp mask set`, `//gsmask` → `/bp mask source`, `//gtransform` → `/bp mask transform`, `//gtexture` → `/bp mask texture`.

## 3. 더하거나 다르게 한 것

WorldEdit·FAWE에도 있는 기능은 그렇다고 적었습니다. 양쪽 문서에서 없는 것을 확인한 목록은 [건축 도구 기능 비교](../../FEATURE_COMPARISON.md) 7절입니다.

### 3.1 말로 시키는 편집 (AI)

AI 모듈은 준비 중입니다. `/bp ai agent "돌 아치를 지어 줘"`로 계획을 요청하고, 내용을 확인한 뒤 승인하세요. 건축 결과를 되돌릴 수 있고 MCP로 외부 도구도 연결할 수 있습니다. [AI 가이드](../ai/AI_AGENT_GUIDE.md)를 참고하세요.

### 3.2 같은 명령은 같은 결과 (재현성)

- 무작위가 든 편집에 `seed=`를 붙이면 같은 결과가 다시 나옵니다: `/bp edit caves 0.4 seed=7`.
- GUI와 명령 기록에는 펼친 정식 명령이 남습니다. 복사해서 다른 사람이나 매크로가 그대로 다시 실행합니다.
- `for=(i=1..5)`로 한 줄을 값만 바꿔 되풀이하고, 되돌리기는 한 번입니다.

### 3.3 멈추지 않는 편집

FAWE는 큰 편집을 서버 스레드 밖에서 처리합니다. WorldEdit는 한꺼번에 놓습니다. 틱마다 나누어 놓자는 요청에 개발자가 가까운 계획이 없다고 답했습니다([EngineHub/WorldEdit#2505](https://github.com/EngineHub/WorldEdit/issues/2505)). BuildPali는 편집을 **작업**으로 만듭니다.

- 무거운 계산(도형, 식, 미로)은 서버 스레드 밖에서 하고, 블록 쓰기는 틱 끝마다 정해진 시간 안에서 나눠 합니다. 그래서 큰 편집 중에도 서버가 멈추지 않습니다(`NF-05`).
- 작업은 서버 전체 대기열에 들어갑니다. 한 사람의 큰 채우기나 바꾸기는 떨어진 곳에서 일하는 다른 사람을 막지 않고(되돌리기와 붙여넣기처럼 범위를 미리 알 수 없는 작업은 차례를 기다림), 같은 사람의 편집은 보낸 순서대로 적용됩니다(`NF-04`, `PlayerWorkQueue`, `JobFootprint`).
- 큰 편집은 섹션(16×16×16) 단위로 통째로 씁니다(`REG-11`). 빛은 바닐라와 같은 결과로 다시 계산합니다(`NF-07`).
- 작업을 다룹니다: `/bp system job status|list|pause|resume|stop|cancel [id|all]`. `stop`은 바뀐 블록을 남기고, `cancel`은 되돌립니다.
- 한도를 넘는 편집은 확인을 받고 실행합니다(`system configuration limit`, `system configuration timeout`, 확인은 `system job confirm`).
- 모든 편집은 되돌릴 수 있습니다(`NF-03`). 편집이 아직 돌거나 기다리는 중에 `history undo`를 하면 그 편집을 되돌립니다.

속도는 같은 서버에서 WorldEdit·FAWE와 나란히 재는 벤치마크(`BenchmarkHarnessTest`, `NF-06`)로 비교합니다. 숫자는 기계와 실행마다 흔들려서 이 문서에 옮기지 않습니다.

### 3.4 되돌리기와 기록

- `history undo [auto|block|sel|all] [횟수]`: 선택 변경도 되돌릴 수 있습니다. 기본(`auto`)은 마지막 작업이 선택 변경이든 블록 편집이든 그것을 되돌립니다.
- 기록 목록·찾기·시점 이동(`history list`, `history find`), 반경 되돌리기(`history rollback`, FAWE `//rollback`에 해당), 스냅샷(`history snapshot …`)이 있습니다. 목록·찾기·롤백은 FAWE에도 있습니다. WorldEdit의 스냅샷은 월드 백업에서 읽고, BuildPali의 스냅샷은 미리 저장한 영역에서 읽습니다.
- 여러 사람이 같은 칸을 고쳤을 때 동작이 다릅니다. 예: A가 돌을 놓고, B가 그 칸을 금으로 바꾼 뒤, A가 되돌립니다.

  | 순서 | WorldEdit·FAWE | BuildPali |
  |---|---|---|
  | A가 되돌림 | 기록해 둔 이전 블록을 그대로 써서 B의 금이 지워짐 | A의 편집만 없던 일로 함: B의 금은 남음 |
  | 이어서 B가 되돌림 | A가 되돌린 돌이 다시 생김 | 두 편집 전 블록(공기)이 돌아옴 |
  | A가 되돌린 뒤 다시 실행 | 그 칸을 덮어씀 | 지금 하는 새 편집처럼 덮어씀. 다시 되돌리면 B의 금이 돌아옴 |

  `history rollback <플레이어>`(FAWE `//history rollback -u <이름>`)도 같습니다. FAWE의 롤백은 대상의 이전 블록을 그대로 써서 뒤에 다른 사람이 놓은 블록까지 지우고, 실행한 사람의 `//undo`로 되돌릴 수 없습니다(FAWE로 재 본 결과이고, 지금 문서에 있는 `//history restore`는 시험하지 않았습니다). BuildPali의 롤백은 뒤에 다른 사람이 바꾼 칸을 남기고, 실행한 사람의 기록에 남아 `undo`로 되돌릴 수 있습니다.

  BuildPali는 남겨 두거나 덮어쓴 칸이 있으면 그 수를 알려 줍니다. 손으로 부순 블록처럼 기록에 없는 변경은 이 판단에 들어가지 않습니다.

### 3.5 선택

WorldEdit 선택 모양(직육면체, 다각형, 타원체, 구, 원기둥, 볼록)에 더해:

- **여러 선택을 합치고 빼기**(`selection union`, `selection intersect`, `selection subtract`), 마술봉 선택(`selection connected`, FAWE `//sel fuzzy`와 비슷함), 올가미 선택(`selection lasso`).
- **선택을 마스크로 거르기**: `selection trim [마스크]`는 상자를 마스크에 맞는 블록까지 줄입니다(WorldEdit `//trim`). 선택을 맞는 블록만 남은 블록 집합으로 바꾸는 필터는 GUI 선택 패널에 있습니다.
- **어떤 모양이든 다듬기**: `selection refine grow|shrink|smooth|distort|box|convex`. 블록은 그대로이고 선택만 바뀝니다.
- 선택은 저장하고(`selection region save`) 다시 접속해도 남게 할 수 있습니다(`SEL-10`).

### 3.6 그 밖에

- **GUI 에디터**: 기즈모 이동·회전, 면 밀어내기, 편집 카메라, 블록 팔레트, 작업 모니터. GUI의 모든 동작은 `/bp` 명령 하나로 나타낼 수 있고 그 명령을 복사할 수 있습니다. 자세한 것은 [Axiom 사용자를 위한 안내](FROM_AXIOM.md)와 [GUI 화면 명세](../../spec/GUI_SCREEN_SPEC.md).
- **생성**: 미로, 절차적 나무, 바닐라 지형지물·구조물(`generate feature`, `generate structure`), 이미지·높이맵, 색·그라디언트 패턴. 지형지물·구조물은 WorldEdit에도, 이미지·높이맵·색 패턴은 FAWE에도 있습니다.
- **클립보드**: 자유 각도 회전·확대, 번호로 고르는 클립보드 기록, 붙여넣기 미리보기.
- **별칭·매크로·사용자 플래그·패턴 프리셋**과 그 묶음 내보내기.
- **권한**: 분류마다 권한 노드(`buildpali.<분류>`). 권한 모드가 답하면 그것을 따르고, 답이 없으면 OP 레벨로 판단합니다. WorldEdit·FAWE는 명령마다 노드가 있습니다([서버 관리 가이드](SERVER_ADMIN_GUIDE.md)).

## 4. 없거나 다른 것

### 4.1 설계도 파일

- WorldEdit의 `.schem`(Sponge 형식)을 읽고 씁니다(`SpongeSchemIO`). 옛 `.schematic`도 읽습니다(`LegacySchematicIO`). 둘 다 3D I/O 모듈이 필요합니다.
- BuildPali 자체 저장 형식은 바닐라 구조물 `.nbt`입니다. WorldEdit 폴더(`config/worldedit/schematics`)의 `.schem`은 BuildPali 목록에도 읽기 전용으로 보이고, `/bp schematic export`로 그 폴더에 `.schem`을 씁니다.

### 4.2 일부러 하지 않기로 한 것

이유까지 적은 목록입니다([FEATURES](../../spec/FEATURES.md) "범위 밖").

| WorldEdit / FAWE | 이유 |
|---|---|
| `/delchunks`, FAWE 오프라인 리전 파일 작업 | 되돌릴 수 없는 오프라인 작업. BuildPali 편집은 모두 되돌릴 수 있어야 함 |
| `//reorder`, `//watchdog` | 작업 대기열이 대신함(3.3) |
| `/world` | 서버 하나의 플레이어 월드만 편집 |
| `/drawsel`, WorldEdit CUI | GUI가 선택을 직접 그림 |
| CraftScripts | 없음. 반복 작업은 매크로(`/bp custom macro record`·`play`)와 별칭(`/bp custom alias`)으로 |
| FAWE 기록 가져오기, 웹 업로드·내려받기 | 웹 서비스 없음 |
| FAWE `#fullcopy` | 칸마다 복사한 것을 통째로 놓아 선택 밖의 칸까지 바꿈. 바뀔 범위를 미리 알 수 없어 되돌리기, 작업 크기, 보호 구역 검사와 맞지 않음. 여러 개를 흩뿌리려면 `/bp tool brush scatterclipboard <반경> <개수> <간격>` |
| Forge, 다른 Minecraft 버전 | [ROADMAP](../../ROADMAP.md) 9번 |

### 4.3 다른 점 한눈에

| | WorldEdit / FAWE | BuildPali |
|---|---|---|
| 명령 모양 | `//set`, `/brush sphere`, `//sp` 같은 평평한 이름 수백 개 | 모두 `/bp <분류> <동작>` 아래. 분류 이름만 보고 무엇이 있을지 짐작할 수 있게 나눔 |
| 옵션 | 명령마다 정한 `-a`, `-e` 같은 글자 | 원래 형태는 `이름=값`(`entities=true`). 한 글자 플래그는 그 줄임이고, 글자의 뜻은 모든 명령에서 같음 |
| 브러시 | `/brush …`가 손에 든 아이템에 묶임 | 똑같이 아이템에 묶지만 도구의 한 종류라 `/bp tool brush …`. 풀기·목록은 `tool`이 함께 다룸 |
| 큰 편집 | FAWE는 큰 편집을 서버 스레드 밖에서 처리함. WorldEdit는 한꺼번에 놓음 | 편집은 서버 작업 대기열의 **작업(job)**. 틱마다 정해진 시간만 쓰고, 멈추기·재개·취소가 됨 |
| 되돌리기 | 편집만(선택 변경은 되돌리지 않음) | 블록 편집과 선택 변경을 함께 기록. 아직 도는 편집도 되돌릴 수 있음 |
| 화면 | 명령과 지팡이(선택 표시는 별도 CUI 모드) | 명령에 더해 GUI 에디터(gui 모듈). GUI의 모든 동작은 `/bp` 명령 하나로 서버에 감 |
| 짧은 이름 | 명령 자체가 짧음 | 트리에는 긴 이름 하나만 두고, 짧은 이름은 별칭(`we_compat` 묶음, 사용자 별칭)이 맡음 |
