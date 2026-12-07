# BuildPali 명령어 완전 레퍼런스

**최종 업데이트**: 2026-12-05  
**상태**: docs 완전 통합 (모든 명령어 최신 - object 및 ai 모듈 포함)

---

## 카테고리 구조
- 모든 명령은 `/bp <category> <subcommand>` 형식으로 호출됩니다.
- 주요 카테고리: `sel`, `edit`, `clip`, `shape`, `gen`, `tool` (브러시 포함), `object` (월드 객체화), `ai` (AI 어시스턴트/플래너), `schem`, `near`, `world`, `mask`, `nav`, `history`, `sys` (작업, 매크로, 별칭 포함).
- 모든 명령은 `/bp <category> ...` 구조를 따릅니다.

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-TREE-01 | `/bp` 트리는 구조 규칙을 지킨다: 잡동사니 분류(`util`) 없음, 트리에 낱말로 등록한 옵션과 글 한 칸 옵션 없음, 같은 명령 묶음이 두 경로에 없음, 한 부모 아래 짧은 이름·긴 이름 동의어 없음, 거울 명령 없음, 설치된 별칭은 모두 있는 경로에 닿음 | `docs.command_tree_shape`, `CommandTreeLintTest` | `CommandTreeLint`, `ModCommandRegister`, `DocTreeCases` |

## 권한
- 각 카테고리에 권한 노드가 있습니다(`buildpali.edit`, `buildpali.sel` 등).
- LuckPerms 같은 권한 모드가 허용/거부하면 그 답을 따르고, 설정이 없으면 OP 레벨 2(일부 3)로 판단합니다.
- 노드 목록, 노드 이름 바꾸기, 함께 쓰는 모드: [서버 관리 가이드](SERVER_ADMIN_GUIDE.md)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PERM-01 | 각 카테고리는 권한 노드(`buildpali.<카테고리>`)로 막힌다. 권한 모드가 허용/거부하면 그 답을 따르고, 답이 없으면 OP 레벨 2로 판단한다 | `permissions.mod_answers_decide` | `BuildPaliCoreFabricMod`, `EditCommands`, `GenCommands` |

---

## 명령어 목록

### 도움말
```bash
/bp help                     # 카테고리 목록
/bp help <category>          # 카테고리 상세
/bp help <category> <cmd>    # 단일 명령어 도움말
/bp sys info                 # 버전, 메모리, 실행 중인 편집 작업
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-HELP-01 | `/bp help`는 카테고리 목록, `/bp help <경로>`는 그 카테고리나 명령의 도움말을 보여 준다 | `help.bare_equals_help` | `HelpCommands`, `HelpTreeResolver`, `HelpPageFormatter` |
| CMD-HELP-02 | 하위 명령 없이 카테고리나 명령만 치면(`/bp sys`, `/bp edit move`) 그 도움말이 나온다 | `help.bare_equals_help` | `HelpCommands`, `EditCommands` |
| CMD-HELP-03 | 등록된 모든 명령에 도움말 항목이 있다 | `help.covers_every_command` | `HelpRegistry`, `HelpDefaultCategories` |

---

### 선택 영역

```bash
/bp sel wand              # 선택 도구 (나무 도끼)
```

#### Wand 사용법
| 동작 | 결과 | 거리 |
|------|------|------|
| **왼쪽 클릭** | pos1 설정 | 블록 직접 클릭 |
| **오른쪽 클릭** | pos2 설정 | 블록 직접 클릭 |
| **Shift+왼쪽 클릭** | 멀리 있는 블록을 pos1으로 | `/bp tool range` 거리 (기본 256, 최대 1024) |
| **Shift+오른쪽 클릭** | 멀리 있는 블록을 pos2로 | `/bp tool range` 거리 (기본 256, 최대 1024) |

```bash
/bp sel pos1              # 현재 위치를 pos1으로
/bp sel pos2              # 현재 위치를 pos2로
/bp sel pos1 <x> <y> <z>  # 좌표로 pos1 지정

/bp sel hpos1             # 바라보는 블록을 pos1으로 (최대 256블록)
/bp sel hpos2             # 바라보는 블록을 pos2로 (최대 256블록)

/bp sel info              # 선택 영역 정보

# 도형 기반 선택
/bp sel sphere <radius> [at=x,y,z]                     # 구형 선택
/bp sel cylinder <radius> <height> [at=x,y,z]          # 원통형 선택
```

#### 영역 조작
```bash
/bp sel expand <량> [방향]    # 확장
/bp sel contract <량> [방향]  # 축소
/bp sel shift <량> [방향]     # 이동

# 방향: up, down, north, south, east, west, me (생략하거나 me면 바라보는 수평 방향: 동서남북 중 하나)
# 예시:
/bp sel expand 10 up         # 위로 10블록 확장
/bp sel shift 5              # 바라보는 방향으로 5블록 이동
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SEL-01 | `/bp sel wand`는 선택 도구(나무 도끼)를 준다. 블록을 왼쪽 클릭하면 pos1, 오른쪽 클릭하면 pos2 | 수동 | `WandEventHandler`, `SelCommandExecutor` |
| CMD-SEL-02 | 선택 도구를 든 채 Shift+클릭하면 `/bp tool range` 거리(기본 256, 최대 1024) 안의 바라보는 블록이 pos1/pos2가 된다 | `wand.far_pos1` | `LongRangeClickHandler`, `ToolTrace`, `WandEventHandler` |
| CMD-SEL-03 | `sel pos1`/`pos2`는 인자가 없으면 플레이어 위치, `<x> <y> <z>`가 있으면 그 좌표를 점으로 정한다 | `sel.trim_to_blocks` | `SelCommandExecutor`, `SelCommands` |
| CMD-SEL-04 | `sel hpos1`/`hpos2`는 256블록 안의 바라보는 블록을 점으로 정하고, 블록이 없으면 거절한다 | 수동 | `SelCommandExecutor` |
| CMD-SEL-05 | `sel info`(`size`)는 선택 영역 정보를 보여 준다 | 수동 | `SelCommandExecutor`, `SelCommands` |
| CMD-SEL-06 | `sel sphere <r> [at=x,y,z]`, `sel cylinder <r> <h> [at=x,y,z]`는 반지름·높이 1~512로 그 모양을 선택한다 | `gen.maze_in_cylinder_selection` | `SelGeometryHandler`, `SelCommands` |
| CMD-SEL-07 | `sel expand`/`contract`/`shift <양> [방향]`: 방향은 up/down/north/south/east/west/me, 생략하거나 me면 바라보는 수평 방향, 모르는 방향은 거절 | `selection.expand`, `SelectionExpandContractTest` | `SelectionOperations`, `SelTransformHandler`, `SelCommands` |
| CMD-SEL-08 | expand/contract는 pos1이 어느 모서리든 이름 붙은 면을 움직이고, contract는 상자를 뒤집지 않는다 | `SelectionExpandContractTest` | `SelectionOperations`, `SelTransformHandler` |

---

### 영역 채우기

```bash
/bp edit set <패턴>

# 예시
/bp edit set stone                                  # 돌
/bp edit set oak_log,stone                          # 50% 혼합 (균등)
/bp edit set weight(3,stone),weight(3,dirt),weight(4,grass_block) # 가중치 패턴
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-01 | `edit set <패턴>`은 선택 영역 전체를 패턴으로 채우고, 같은 플레이어의 편집은 보낸 순서대로 적용된다 | `selection.set`, `edit.jobs_apply_in_order` | `SetSelectionCommand`, `EditCommandExecutors`, `EditCommands` |

---

### 편집 명령 (Edit - /bp edit)

선택 영역(Selection)을 대상으로 블록을 채우고, 교체하고, 이동/변형합니다.  
> **박스 인라인 오버라이드 지원:**  
> 대부분의 `/bp edit` 선택 편집 명령(`set`, `replace`, `walls`, `faces`, `center`, `line`, `hollow`, `smooth`, `naturalize`, `overlay`, `flora`, `green`, `snow`, `thaw`, `lay`, `fall`, `air`, `swap`, `move`, `stack`, `clone`, `rotate`, `flip`, `forest`, `snowsmooth`, `update`, `light`, `regen`, `remap`, `deform`)은 `box=x1,y1,z1..x2,y2,z2` 옵션으로 현재 선택 영역을 바꾸지 않고 대상 박스를 즉석 지정할 수 있습니다. (커맨드 블록 및 매크로 최적화)

#### 1. 기본 채우기 / 교체
```bash
/bp edit set <패턴> [mask=...] [box=x1,y1,z1..x2,y2,z2]
/bp edit replace <대상> <교체> [mask=...] [box=...]
/bp edit replace <교체>                          # 공기가 아닌 블록 전부를 교체
/bp edit overlay <패턴> [mask=...] [box=...]      # 노출된 표면 바로 위에 패턴 한 겹 덮기
/bp edit naturalize [mask=...] [box=...]          # 맨 위 1칸=잔디, 그 아래 2칸=흙 (나머지는 그대로)
/bp edit lay <패턴> [mask=...] [box=...]          # 영역 내 각 수직 기둥의 최상단 블록을 패턴으로 치환
/bp edit air [mask=...] [box=...]                 # 선택 영역을 즉시 공기로 채우기 (//air)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-02 | `/bp edit` 선택 편집 명령(`set`, `replace`, `walls`, `faces`, `center`, `line`, `hollow`, `smooth`, `naturalize`, `overlay`, `flora`, `green`, `snow`, `thaw`, `lay`, `fall`, `air`, `swap`, `move`, `stack`, `clone`, `rotate`, `flip`, `forest`, `snowsmooth`, `update`, `light`, `regen`, `remap`, `deform`)은 `box=x1,y1,z1..x2,y2,z2` 옵션으로 현재 선택 영역을 건드리지 않고 대상 박스를 지정한다 | `edit.rotate_flip_and_box_override` | `EditCommandExecutors`, `EditCommands`, `BoxOption` |
| CMD-EDIT-03 | `edit replace <대상> <교체>`는 대상에 맞는 블록만 바꾸고, 인자가 하나면 공기가 아닌 블록 전부를 바꾼다 | `edit.replace_exact_and_type` | `ReplaceSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-04 | `edit overlay <패턴>`은 각 기둥의 맨 위 블록 바로 위에 패턴을 한 겹 놓는다 | `SelectionAndEnvCommandsTest` | `OverlaySelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-05 | `edit naturalize`는 각 기둥의 맨 위를 잔디, 그 아래 2칸을 흙으로 바꾼다 | 수동 | `NaturalizeSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-06 | `edit lay <패턴>`은 각 기둥의 맨 위 블록을 패턴으로 바꾼다 | `fawe.lay_and_recursive` | `LaySelectionCommand`, `EditCommands` |
| CMD-EDIT-07 | `edit air`는 `edit set air`와 같다 | 수동 | `EditCommands` |

#### 2. 구조 윤곽 및 중공
```bash
/bp edit walls <패턴> [mask=...] [box=...]  # 4면 수직 벽면만 채우기
/bp edit faces <패턴> [mask=...] [box=...]  # 상하/좌우/앞뒤 6면 모두 감싸기 (we_compat: outline)
/bp edit center <패턴> [mask=...] [box=...] # 선택 영역의 기하학적 중심점 블록 배치
/bp edit line <패턴> [mask=...] [box=...]   # pos1에서 pos2로 이어지는 직선(Bresenham) 긋기
/bp edit hollow [두께] [mask=...] [box=...] # 속 비우기 (두께: 1~10, 기본값: 1)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-08 | `edit walls`는 옆 4면, `edit faces`(`we_compat`의 `outline`)는 6면 모두를 패턴으로 채운다 | `selection.walls` | `WallsSelectionCommand`, `FacesSelectionCommand`, `EditCommands` |
| CMD-EDIT-09 | `edit center`는 선택 영역 가운데 블록(짝수 길이 축에서는 2칸)을 채운다 | `SelectionAndEnvCommandsTest` | `CenterSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-10 | `edit line`은 pos1에서 pos2까지 직선을 긋는다 | 수동 | `LineSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-11 | `edit hollow [두께 1~10, 기본 1]`은 겉 두께만 남기고 속을 비운다 | 수동 | `HollowSelectionCommand`, `EditCommands` |

#### 3. 이동, 복제, 돌출 (Move / Stack / Clone / Extrude)
```bash
/bp edit move <거리> [방향] [-s] [-a]            # 블록 이동 (거리: 1~1000, 기본 방향: me)
/bp edit stack <횟수> [방향] [-s]                # 연속 반복 적재 (횟수: 1~100, 기본 방향: me)
/bp edit clone <거리> [방향] [-s]                # 원본 유지한 채 지정 오프셋에 복제본 생성
/bp edit extrude <거리> [방향]                   # 면 돌출/함몰 (거리: -64~64, 방향: north/south/east/west/up/down/me)

# 방향 인수: north, south, east, west, up, down, me (플레이어 시선)
# -s 플래그: 실행 후 선택 영역(Selection)도 함께 이동
# -a 플래그(move만): 선택 영역의 공기는 옮기지 않음 (도착 자리의 블록이 남음)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-12 | `edit move <1~1000> [방향]`은 블록을 옮기고 원래 자리는 비운다. 방향 생략 시 me | `selection.move` | `MoveSelectionCommand`, `EditCommands` |
| CMD-EDIT-13 | `edit stack <1~100> [방향]`은 선택 영역을 그 방향으로 이어 붙여 반복한다 | `selection.stack` | `StackSelectionCommand`, `EditCommands` |
| CMD-EDIT-14 | `edit clone <1~1000> [방향]`은 원본을 남긴 채 그만큼 떨어진 곳에 복제본을 놓는다 | `selection.clone` | `CloneSelectionCommand`, `EditCommands` |
| CMD-EDIT-15 | move/stack/clone의 `-s`는 선택 영역도 함께 옮기고, move의 `-a`는 선택 영역의 공기를 옮기지 않는다 | 수동 | `EditCommands`, `MoveSelectionCommand` |
| CMD-EDIT-16 | `edit extrude <-64~64> [방향]`은 그 방향 면을 돌출(양수)하거나 함몰(음수)시킨다 | 수동 | `EditCommandExecutors`, `EditCommands` |

#### 4. 회전 및 반전 (In-place Transform)
```bash
/bp edit rotate <각도> [x|y|z] [box=...]         # 선택 영역 중심 기준 제자리 회전 (-360~360도, 기본 y)
/bp edit flip [방향|me] [box=...]                # 선택 영역 중심 기준 제자리 반전 (생략·me면 시선 방향, 또는 x/y/z/방위)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-17 | `edit rotate <-360~360> [x/y/z]`와 `edit flip [방향/me]`은 `clip rotate/flip`과 같은 인자 규약으로 선택 영역을 제자리 회전·반전한다 | `gizmo.rotate_inplace`, `gizmo.flip_inplace`, `edit.rotate_flip_and_box_override` | `ClipboardTransformService`, `EditCommands`, `EditCommandExecutors` |

#### 5. 자연 효과 및 생태계
```bash
/bp edit green                                   # 표면의 흙 블록을 잔디 블록으로 변환
/bp edit snow                                    # 표면 위에 1겹 눈 배치
/bp edit thaw                                    # 선택 영역 내 눈 레이어 및 얼음 제거
/bp edit flora [밀도]                             # 꽃/잔디 등 식생 무작위 배치 (밀도: 1~100%, 기본값: 10)
/bp edit forest [수종] [밀도] [box=...]           # 지표면에 숲 자동 식재 (수종: tree/oak/spruce/birch 등, 밀도: 0~100)
/bp edit smooth [반복횟수] [box=...]             # 지형 표면 높낮이 스무딩 (반복: 1~10, 기본값: 1)
/bp edit snowsmooth [반복] [최대적재] [box=...]   # 눈 층 적설 스무딩 (반복: 1~10, 최대적재: 0~8)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-18 | `edit green`은 노출된 흙을 잔디로, `edit snow`는 노출된 표면에 눈 한 겹, `edit thaw`는 눈과 얼음만 없앤다 | `SelectionAndEnvCommandsTest` | `GreenSelectionCommand`, `SnowSelectionCommand`, `ThawSelectionCommand` |
| CMD-EDIT-19 | `edit flora [1~100, 기본 10]`은 땅 위에 꽃·풀을, `edit forest [수종, 기본 tree] [0~100, 기본 5]`는 나무를 심는다 | `gen.flora_and_forest`, `FloraSelectionCommandTest` | `FloraSelectionCommand`, `EditCommands` |
| CMD-EDIT-20 | `edit smooth [1~10, 기본 1]`은 지형 표면 높낮이를 그 횟수만큼 고른다 | 수동 | `SmoothSelectionCommand`, `EditCommands` |
| CMD-EDIT-21 | `edit snowsmooth [반복 1~10] [최대적재 0~8]`은 눈 층 높이를 고른다 | `edit.snowsmooth`, `SnowSmootherTest` | `SnowSmoother`, `EditCommands` |

#### 6. 월드 상태 및 물리 갱신
```bash
/bp edit fall [box=...]                           # 허공에 떠 있는 모래/자갈 등 중력 블록 낙하 처리
/bp edit update [shapes|physics] [box=...]       # 블록 연결 상태(펜스/유리판) 또는 물리 갱신 (`we_compat`: fixblocks)
/bp edit light [box=...]                          # 선택 영역 블록 광원을 재계산함 (최대 maxSelectionVolume 제한)
/bp edit regen [box=...]                          # 선택 영역을 월드 시드 기반 순수 원형으로 지형 재생성
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-22 | `edit fall`은 선택 영역에서 떠 있는 블록을 기둥마다 아래로 떨어뜨린다 | 수동 | `FallSelectionCommand`, `EditCommands` |
| CMD-EDIT-23 | `edit update`(=`shapes`, `we_compat`의 `fixblocks`)는 블록 연결 모양을, `update physics`는 물리까지 갱신한다 | `edit.update_shapes` | `EditCommandExecutors`, `EditCommands` |
| CMD-EDIT-24 | `edit light`는 선택 영역의 블록과 광원을 다시 계산해 갱신된 블록 수를 알린다 | `clipboard.slots_rotate_axis_flip_paste_opts` | `EditCommandExecutors`, `UtilCommandExecutor`, `EditOperations` |
| CMD-EDIT-25 | `edit regen`은 선택 영역을 월드 시드로 처음 지형으로 되돌린다 | `edit.regen_restores_terrain` | `EditCommandExecutors`, `EditCommands` |

#### 7. 변형 및 교환 (Deform / Swap / Remap)
```bash
/bp edit swap <블록1> <블록2>                     # 두 블록 종류를 서로 1:1 맞교환
/bp edit remap <원재질> <대상재질> [box=...]       # 목재/석재 등 재질 패밀리 일괄 변경 (`oak>spruce`도 됨)
/bp edit deform <수학식> [raw=true] [origin=true|-o] [mask=...] [box=...] # 3차원 수식 기반 형상 필터링/절삭
# 예: /bp edit deform "y+=sin(x/5)*3"            # 사인파 지형 왜곡
# 예: /bp edit deform "x^2+y^2+z^2 < 200"        # 구형 절삭
# 예: /bp edit deform "y-=2" raw=true            # 정규화 없는 원좌표 변형 (origin=true/-o는 원점 기준)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EDIT-26 | `edit swap <블록1> <블록2>`는 선택 영역에서 두 블록 종류를 맞바꾼다 | 수동 | `SwapSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-27 | `edit remap <원재질> <대상재질>`(또는 `원>대상`)은 재질 패밀리를 통째로 바꾼다 | `MaterialRemapperTest` | `MaterialRemapper`, `RemapSelectionCommand`, `EditCommandExecutors` |
| CMD-EDIT-28 | `edit deform <식>`: 대입식(`y+=...`)이면 각 칸이 옮겨진 점의 블록을 가져오고, 참/거짓 식이면 거짓인 칸을 깎는다. 틀린 문장은 이름을 대며 거절 | `edit.deform_moves_blocks`, `DeformExpressionTest` | `DeformSelectionCommand`, `DeformExpression` |

#### 마스크 (Mask) — 편집 필터 (유틸리티)
```bash
/bp mask set <마스크>                 # 내 모든 편집이 거치는 마스크 (맞는 칸만 바뀐다)
/bp mask set none                     # 마스크 해제
/bp mask source <마스크|none>         # 브러시가 보는 칸, 복사/잘라내기가 가져가는 칸
/bp mask transform <변환|none>        # 전역 쓰기 좌표 변환 설정/해제
/bp mask texture <마스크|none>        # `#color` 패턴 등이 참고하는 전역 텍스처 제한 설정/해제

# 마스크 문법 = 마인크래프트 표기 + 논리 연산 + 함수
# stone                    → stone 블록 (minecraft:stone, #logs 태그도 같은 표기)
# oak_stairs[facing=north] → 블록 상태가 맞는 블록, [facing=north]는 블록 무관
# [waterlogged]            → 그 속성이 있는 블록 (적힌 속성은 모두 있어야 함)
# stone|dirt               → 둘 중 하나 (쉼표가 아니라 |)
# stone&!air               → 둘 다 (공백이 아니라 &),  ! = 아님
# stone^dirt               → 둘 중 하나만 (XOR)
# (stone|dirt)&y>64        → 괄호로 묶기
# y>64, y<128, y=64..128   → 높이 (y>64는 65부터)
# expr(y>64 & x<10)        → 식 마스크 (함수 문법; `=y>64&&x<10` 호환 형식도 지원)
# true, false              → 전부, 아무것도
# 함수는 이름(인자), 인자가 없어도 () 필수, 범위는 a..b:
#   existing() solid() air() surface() wall() underground() region() natural()
#   ores() logs() leaves() liquid() hotbar()
#   above(stone) below(stone) offset(0,-1,0,stone) axis(y)
#   touching(stone) touching(stone,1..3) beside(stone,1..4)
#   chance(0.5) biome(desert) angle(40..50) roc(..) extrema(..) surfaceangle(..)
#   noise(simplex,0.3..0.7,size=16) noise(perlin,0.5..) brightness(0..7) brightness(15..15,sky) radius(2..3)
# 단위: 비율은 0..1, 각도는 도. 다른 단위는 percent(50) deg(30) rad(0.5) slope(1)
# 이름 붙인 인자(size=16)는 맨 끝
```

WorldEdit/FAWE 표기(`>stone`, `#solid`, `%50`, `~stone`, `stone,dirt`, `^[facing=north]` 등)는 `/bp`에서 받지 않고, 바꿔 쓴 표기를 함께 보여 준다(예: `>stone` → `above(stone)`). 그 표기는 `we_compat` 프리셋의 `//count`, `//replace`, `//replacenear`(`wemask` 인자)가 변환해서 넘긴다.

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-MASK-01 | `mask set <마스크>`는 내 모든 선택 영역 편집에 적용되고 `mask set none`은 해제한다. 틀린 식은 저장 전에 거절 | `mask.gmask_limits_set`, `gen.maze_under_mask`, `MaskPatternSyntaxTest` | `UtilCommandExecutor`, `MaskParser`, `UtilCommands` |
| CMD-MASK-02 | 마스크는 마인크래프트 표기(블록 ID, `#태그`, `[상태]`)에 논리 연산(또는, 그리고 `&`, 배타적 또는 `^`, 아님 `!`, 묶기 `( )`)을 더한 식이다. `[a=b]`는 적힌 속성이 모두 맞아야 하고 `[a]`는 속성이 있기만 하면 된다. 쉼표와 공백은 이유를 대며 거절 | `MaskTest`, `MaskPatternSyntaxTest` | `MaskParser`, `BlockStateMask`, `CompositeMask` |
| CMD-MASK-03 | `y>`, `y<`, `y=a..b` 높이 마스크. `y>64`는 64 초과, `y<128`은 미만 | `MaskTest`, `MaskPatternSyntaxTest` | `MaskParser`, `Masks` |
| CMD-MASK-04 | 함수 마스크는 `이름(인자)`로 쓰고 인자가 없어도 `()`가 필요하며, 범위는 `a..b`, 이름 붙인 인자(`size=`)는 맨 끝. 수는 그 값의 기본 단위(비율 0..1, 각도는 도)이고 `percent()`, `deg()`, `rad()`, `slope()`가 다른 단위를 말한다. 괄호 없는 함수 이름이나 모르는 함수, 틀린 인자는 쓰는 법을 보여 주며 거절 | `MaskTest`, `mask.we_space_and_surface`, `mask.fawe_adjacent_angle_yaxis` | `MaskFunctions`, `MaskParser`, `AdjacentMask` |
| CMD-MASK-05 | WorldEdit/FAWE 마스크 표기는 `/bp`에서 바꿔 쓴 표기를 보여 주며 거절되고, `we_compat`의 `wemask` 인자만 그 표기를 변환한다 | `MaskTest`, `FaweMaskSyntaxTest`, `AliasArgsTest` | `WorldEditMasks`, `MaskParser`, `AliasArgs` |

#### 통계 (유틸리티)
```bash
/bp sel count <블록>                 # 선택 영역 내 특정 블록/패턴 수
/bp sel distr [-d|-c]                # 블록 종류별 분포 통계 (-d: 블록 상태 포함, -c: 클립보드)
/bp sys searchitem <검색어> [페이지]  # 블록/아이템 ID·이름 검색

# 예시
/bp sel count stone                  # stone 블록 수
/bp sel distr                        # 선택 영역 블록 분포
/bp sel distr -d                     # 블록 상태 포함 분포
/bp sys searchitem stone             # stone 포함 블록/아이템 검색
/bp sys searchitem stone 2           # 검색 결과 2페이지
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-STAT-01 | `sel count <블록>`은 선택 영역의 그 블록 수, `sel distr`는 종류별 분포를 많은 순으로 보여 준다(`-d` 상태 포함, `-c` 클립보드) | `SelectionAndEnvCommandsTest` | `UtilAnalysisHandler`, `CountSelectionCommand`, `DistrSelectionCommand` |
| CMD-STAT-02 | `sys searchitem <검색어> [페이지]`는 정확히 맞는 것을 먼저 놓고 페이지로 나눠 보여 준다 | `ChunkAndToolCommandsTest` | `UtilSearchItemHandler`, `UtilCommands` |

---

### 도형 생성

- 도형은 배치 위치에 생깁니다. 기본은 플레이어 위치이고 `/bp sys placement`로 바꿀 수 있습니다.
- 끝에 `-h` 또는 `hollow=true`를 붙이면 속이 빈 도형이 됩니다.
- 모든 도형은 `at=x,y,z` 옵션을 붙이면 그 위치에 놓입니다.

| 도형 | 명령 | 범위 | 빈 도형 |
|---|---|---|---|
| 구 | `/bp shape sphere <블록> <반지름>` | 반지름 0.1~1000 | 속 빔 |
| 원기둥 | `/bp shape cylinder <블록> <반지름> <높이>` (`cyl`) | 반지름 0.1~1000, 높이 1~1000 | 속 빔 |
| 원뿔 | `/bp shape cone <블록> <반지름> <높이>` | 반지름 0.1~1000, 높이 1~1000 | 속 빔 |
| 피라미드 | `/bp shape pyramid <블록> <크기>` | 1~500 | 속 빔 |
| 토러스 | `/bp shape torus <블록> <주반경> <부반경>` | 1~500, 0.1~100 | 속 빔 |
| 반구 | `/bp shape dome <블록> <반지름>` | 0.1~1000 | 속 빔 |
| 원 | `/bp shape circle <블록> <반지름> [축]` | 0.1~1000 | 테두리 |
| 타원체 | `/bp shape ellipsoid <블록> <rx> <ry> <rz>` | 각 0.1~500 | 속 빔 |
| 직육면체 | `/bp shape cuboid <블록> <너비> <높이> <깊이>` | 각 1~256 | 속 빔 |

```bash
/bp shape sphere stone 10
/bp shape sphere glass 15 -h               # 속이 빈 유리 구 (= hollow=true)
/bp shape sphere stone 10 at=100,64,200    # 좌표 지정
/bp shape cylinder oak_log 5 20
/bp shape cone dirt 10 20 -h
/bp shape torus stone 20 5
/bp shape circle stone 10 z                # 원만 축을 받음: x, y(기본), z
/bp shape cuboid stone 10 20 15 hollow=true
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SHAPE-01 | `shape sphere/cylinder(cyl)/cone/pyramid/torus/dome/circle/ellipsoid/cuboid`는 표의 인자·범위로 도형을 만든다 | `shape.sphere`, `shape.cylinder`, `shape.torus` | `ShapeCommands`, `ShapeCommandExecutor`, `SphereShapeCommand` |
| CMD-SHAPE-02 | 끝에 `-h`나 `hollow=true`를 붙이면 속이 빈 도형(원은 테두리)이 된다 | `shape.hollow_sphere` | `ShapeCommands`, `ShapeCommandExecutor` |
| CMD-SHAPE-03 | 모든 도형은 `at=x,y,z` 자리에 놓이고, 없으면 배치 위치(기본 플레이어 위치, `/bp sys placement`)에 놓인다 | `util.placement_pos1` | `ShapeCommandExecutor`, `UtilSubcommandExecutors` |
| CMD-SHAPE-04 | 블록 자리에는 패턴, `$변수`, 상태가 붙은 블록, 옛 숫자 ID를 쓸 수 있다 | `ShapeBlockResolverTest` | `ShapeBlockResolver`, `PatternArgumentType` |
| CMD-SHAPE-05 | `shape circle`만 축(x, y(기본), z)을 받는다 | 수동 | `CircleShapeCommand`, `ShapeCommands` |

- 원기둥과 원뿔은 늘 세로(Y축)입니다.
- 반구는 늘 위쪽입니다.
- 블록 자리에는 패턴(`stone,glass`, `weight(3,stone),dirt`, `$변수`)을 쓸 수 있습니다.

### 좌표와 영역 지정

- `/bp shape ...` 명령은 기본적으로 배치 위치(보통 플레이어 위치)를 기준으로 실행됩니다. 특정 좌표에 배치하려면 `at=x,y,z` 옵션을 추가하세요.
  - 예: `/bp shape sphere stone 10 at=100,64,200`
- 편집 명령(`/bp edit set`, `replace`, `walls` 등)은 선택 영역이 필요합니다. `/bp sel wand`로 pos1/pos2를 지정한 뒤 실행하세요.
- 콘솔/커맨드 블럭에서 실행할 때도 동일하게 숫자 좌표를 명시하거나, 명령 전에 선택 영역을 만들어둬야 합니다.

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-COORD-01 | 선택 영역이 필요한 편집 명령은 선택 영역이 없으면 실행하지 않고 거절 메시지를 보낸다 | `cmd.refusals_and_sys_answers` | `SelectionCommandContext`, `ShapeCommandExecutor` |

---

### 클립보드 (Clipboard - /bp clip)

선택 영역을 메모리에 복사, 잘라내기, 변형(회전/반전), 붙여넣기 및 슬롯 파일로 관리합니다.

#### 1. 복사 및 잘라내기 (Copy & Cut)
```bash
/bp clip copy                      # 기본 복사 (플레이어 발 위치가 origin)
/bp clip copy -e                   # 엔티티(Entity) 포함 복사
/bp clip copy -b                   # 바이옴(Biome) 정보 포함 복사
/bp clip copy -eb                  # 엔티티 및 바이옴 동시 포함 복사
/bp clip lazycopy                  # 참조 기반 가상 복사 (붙여넣을 때 원본을 실시간 참조, FAWE 스타일)

/bp clip cut                       # 잘라내기 (클립보드 저장 후 원본은 공기로 치환)
/bp clip cut -e                    # 엔티티 포함 잘라내기
/bp clip cut -b                    # 바이옴 포함 잘라내기
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-01 | `clip copy`는 선택 영역을 플레이어 발 위치 기준으로 복사한다(`-e` 엔티티, `-b` 바이옴, `-eb` 둘 다) | `clipboard.copy_paste` | `BasicClipboardActionHandler`, `ClipboardEngine`, `EntityClipboardHandler` |
| CMD-CLIP-02 | `clip lazycopy`는 붙여넣는 순간의 원본을 읽는다. 선택 영역이 없거나 너무 크면 거절 | `clip.lazycopy_reads_at_paste` | `ClipboardEngine`, `ClipCommands` |
| CMD-CLIP-03 | `clip cut`은 복사한 뒤 원본을 공기로 바꾼다(`-e`, `-b`) | 수동 | `BasicClipboardActionHandler` |

#### 2. 붙여넣기 (Paste) 및 고급 플래그
```bash
/bp clip paste                     # 클립보드의 가장 작은 모서리를 플레이어가 선 블록에 맞춰 붙여넣기
/bp clip paste -a                  # [-a] 클립보드의 공기 칸은 건너뜀 (기존 블록 보존)
/bp clip paste -o                  # [-o] 복사한 원래 위치(origin)에 붙여넣기
/bp clip paste -s                  # [-s] 붙여넣은 영역으로 선택(pos1/pos2) 이동
```

`-a`(`skipair=true`), `-o`(`origin=true`), `-s`(`moveselection=true`) 플래그와 묶음 표기(`-os`, `-a -o`)를 지원합니다. 자세한 것은 [클립보드 가이드](CLIPBOARD_GUIDE.md).

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-04 | `clip paste`는 클립보드의 가장 작은 모서리를 플레이어가 선 블록에 맞춰 붙여넣는다 | `clipboard.copy_paste` | `ClipboardEngine`, `BasicClipboardActionHandler` |
| CMD-CLIP-05 | `clip paste`는 `-a`(공기 건너뜀), `-o`(복사 원점에 배치), `-s`(붙여넣은 범위로 선택 이동) 옵션을 적용한다 | `clipboard.slots_rotate_axis_flip_paste_opts`, `CommandOptionsTest` | `BasicClipboardActionHandler`, `ClipCommands` |

#### 3. 클립보드 변형 및 관리 (Transform & Manage)
```bash
/bp clip rotate <각도> [축]        # 클립보드를 지정 축(x/y/z, 기본 y)으로 회전 (-360~360도)
/bp clip flip [방향]               # 클립보드 반전 (생략·me면 플레이어 시선 방향 반전)
/bp clip info                      # 클립보드 블록 수
/bp clip clear                     # 클립보드 메모리 비우기
/bp clip share <플레이어>          # 다른 플레이어에게 활성 클립보드 복사 공유
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-06 | `clip rotate <-360~360> [x/y/z]`는 클립보드를 지정 축(기본 Y축)으로 돌리고 블록 방향도 돌린다 | `clipboard.rotate`, `clipboard.slots_rotate_axis_flip_paste_opts`, `ClipboardTransformTest` | `ClipboardEngine`, `BasicClipboardActionHandler` |
| CMD-CLIP-08 | `clip info`는 블록 수를 알리고, `clip clear`는 클립보드를 비운다 | `clipboard.preview_follows_load` | `BasicClipboardActionHandler`, `ClipCommands` |

#### 4. flip 방향 옵션
| 방향 인수 | 설명 |
| :--- | :--- |
| `z`, `north`, `south` | 남북 뒤집기 |
| `y`, `up`, `down` | 상하 뒤집기 |
| `x`, `east`, `west` | 동서 뒤집기 |
| `me` 또는 생략 | 플레이어 시선 방향(위/아래 45도 이상이면 상하, 수평이면 바라보는 동서남북) |

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-09 | `clip flip`은 z/north/south면 남북, y/up/down이면 상하, x/east/west면 동서, me나 생략이면 시선 방향으로 뒤집는다 | `ClipboardFlipDirectionTest` | `ClipboardTransformService`, `BasicClipboardActionHandler` |

#### 5. 이름 기반 슬롯 관리
```bash
/bp clip save <이름>               # 현재 클립보드를 이름 슬롯에 저장
/bp clip load <이름>               # 저장된 슬롯을 활성 클립보드로 불러오기
/bp clip list                      # 저장된 슬롯 목록 및 용량 확인
/bp clip delete <이름>             # 슬롯 삭제
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CLIP-10 | `clip save/load/list/delete <이름>`은 활성 클립보드를 이름 붙은 슬롯에 저장·불러오기·목록·삭제한다 | `clipboard.slots_rotate_axis_flip_paste_opts`, `NamedClipboardStoreTest` | `NamedSlotClipboardHandler`, `NamedClipboardStore`, `ClipCommands` |

---

### 고급 생성 (Gen)

복잡한 생성 명령어들을 다룹니다.

#### 미로 (Maze) — 선택 영역 필요
```bash
/bp gen maze <벽 패턴> [방크기] [벽두께] [옵션...]
# 방크기 1~50(기본 5), 벽두께 1~10(기본 1). 옵션을 쓰려면 방크기와 벽두께를 먼저 적어야 함
# 벽 패턴: 블록 하나(stone) 또는 섞임(stone,andesite / weight(3,stone),andesite), 상태 포함(oak_leaves[persistent=true])

# 옵션 (순서 자유)
# -a <알고리즘>   dfs(기본), prim, kruskal, grow, div, eller, bsp
# 원형·선택 모양·여러 층에서는 dfs/prim/kruskal/grow (div·eller·bsp는 dfs로)
# -s <모양>       rect(기본: 선택 영역 모양), circle, half, quarter
# -e <입구>       개수(3, 0은 닫힘) 또는 위치 목록: n ne e se s sw w nw, 45d(북쪽 기준 시계 방향 각도),
# X/Z(그 블록 자리에), in(반원·사분원의 중심 방에서 평평한 변/모서리로)
# 여러 층이면 층을 앞에: 3:n(아래부터 1), top:n. 없으면 1층 무작위 1개
# -l <층 수>      선택 높이를 나눠 쌓은 입체 미로(층마다 높이 3 이상), 층 사이는 비계
# -v <퍼센트>     층마다 위층으로 가는 방의 비율 (기본 2 — 층 사이 길은 지름길이라 많으면 쉬워짐)
# -c <방식>       층 사이: scaffolding(기본, 비계) 또는 ladder(서쪽 벽에 붙은 사다리; 원형은 비계)
# -w <너비>       문·통로 너비 (기본 2, 방보다 넓지 않게, 곡선에서는 2 이상)
# -r <시드>       같은 시드면 같은 미로 (결과 메시지에 쓴 시드가 나옴)
# -b <퍼센트>     막다른 곳을 그 비율만큼 옆 방과 뚫어 순환 길을 만듦 (기본 0: 길이 하나뿐인 미로)
# -g <블록>       입구에서 가장 먼 방(길을 따라)에 그 블록을 놓음 (목표)
# -p <블록>       그 방에서 가장 가까운 출구까지의 길(정답)에 블록을 깜. 걷는 층에 놓이니 카펫 같은
# 얇은 블록이면 그대로 걸을 수 있음(0.2칸보다 높은 블록이면 결과에 경고). 입구가 없으면(-e 0) 깔지 않음
# -p <블록>,first: 가장 가까운 출구 대신 첫 입구까지
# -m <재질/재질/...> 층마다 벽 재질(아래층부터, 모자라면 처음부터 다시). 각 재질은 패턴: weight(3,stone),andesite
# -d <난이도>     easy(prim, 순환 25%, 위층 길 10%) / normal(kruskal, 3%)
# hard(1%, div·grow·dfs 중 이 미로에서 가장 어려운 것을 재서 고름)
# 직접 쓴 옵션이 우선, 나머지만 채움
# x y z           반원·사분원이 향할 지점 (GUI는 조준한 블록을 보냄)

# 예시
/bp gen maze stone 3 1                          # 상자 미로, 입구 무작위 1개
/bp gen maze stone 5 1 -a prim                  # Prim 알고리즘
/bp gen maze stone_bricks 2 1 -s circle -e n,s  # 원형, 북·남 입구
/bp gen maze oak_leaves[persistent=true] 2 1 -s quarter -e ne,in   # 사분원, 바깥 입구 + 모서리 출구
/bp gen maze stone 3 1 -e 120/-45               # 그 블록 자리에 입구
/bp gen maze stone_bricks 2 1 -l 3 -v 20 -e s   # 3층, 방의 20%에 위층 길
/bp gen maze stone 3 1 -w 3 -r 42               # 문 너비 3, 시드 42
/bp gen maze stone 3 1 -b 30                    # 막다른 곳 30%를 뚫은 순환 미로
/bp gen maze stone_bricks 2 1 -l 3 -d hard -c ladder -g gold_block -e s,top:n   # 어려운 3층, 사다리, 목표, 맨 위 출구
/bp gen maze stone 3 1 -g gold_block -p red_carpet   # 목표와, 거기서 출구까지 빨간 카펫
/bp gen maze stone 3 1 -e n,s -g gold_block -p red_carpet,first   # 첫 입구(북쪽)에서 목표까지
/bp gen maze stone_bricks 2 1 -l 3 -m stone_bricks/mossy_stone_bricks/cracked_stone_bricks   # 층마다 다른 벽
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-MAZE-01 | `gen maze <벽 패턴> [방크기 1~50, 기본 5] [벽두께 1~10, 기본 1]`는 선택 영역 높이의 벽으로 미로를 만든다. 벽 패턴은 섞임·상태를 받는다 | `gen.maze_pattern_walls`, `MazeSelectionCommandTest` | `MazeSelectionCommand`, `GenMazeAndShapeCommandHandler`, `GenExecutionHelper` |
| CMD-MAZE-02 | 옵션은 순서가 자유롭고, 블록 자리 입구는 음수 좌표도 받으며, 조준점 `x y z`는 맨 끝에 온다 | `MazeSelectionCommandTest` | `MazeSelectionCommand` |
| CMD-MAZE-03 | `-a`는 7가지 알고리즘. 원형·잘린 선택 모양·여러 층에서 div/eller/bsp는 dfs로 만들고 결과 메시지에 적는다 | `MazeStyleTest`, `MazeCutAndPathTest` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-MAZE-04 | `-s`는 rect/circle/half/quarter. 원기둥·타원체·다각형 선택이면 미로가 그 모양을 따른다 | `gen.maze_in_cylinder_selection`, `gen.maze_quarters_round_pond`, `PolarMazeTest` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-MAZE-05 | `-e`는 입구 개수(0은 닫힘) 또는 방위·각도·블록 자리·in 목록, 여러 층이면 `층:위치`. 없으면 1층 무작위 1개 | `MazeEntrancesTest`, `gen.maze_seed_and_doors` | `MazeSelectionCommand` |
| CMD-MAZE-06 | `-l`은 선택 높이를 층으로 나누고(층마다 3 이상), `-v`는 위층 길 비율(기본 2), `-c`는 비계(기본) 또는 사다리(원형은 비계) | `gen.maze_three_levels`, `MazeLevelsTest`, `gen.maze_hard_ladders_goal` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-MAZE-07 | `-w`는 문 너비(기본 2), `-r`은 시드: 같은 시드면 같은 미로이고 결과 메시지에 시드가 나온다 | `gen.maze_seed_and_doors`, `MazeStyleTest` | `MazeSelectionCommand` |
| CMD-MAZE-08 | `-b`는 막다른 곳을 그 비율만큼 뚫어 순환 길을 만든다(기본 0) | `MazeExtrasTest` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-MAZE-09 | `-g`는 입구에서 가장 먼 방에 목표 블록, `-p`는 거기서 가장 가까운 출구(`,first`면 첫 입구)까지 정답 길. 입구가 없으면 길을 깔지 않고, 0.2칸보다 높은 블록이면 경고 | `gen.maze_solution_path`, `gen.maze_solution_path_levels`, `MazeCutAndPathTest` | `MazeSelectionCommand` |
| CMD-MAZE-10 | `-m`은 층마다 벽 재질(아래층부터, 모자라면 처음부터 다시) | `gen.maze_level_materials` | `MazeSelectionCommand` |
| CMD-MAZE-11 | `-d easy/normal/hard`는 나머지 옵션을 채우고, 직접 쓴 옵션이 우선한다. hard는 후보 중 가장 어려운 것을 재서 고른다 | `MazeExtrasTest`, `gen.maze_hard_ladders_goal` | `MazeSelectionCommand` |
| CMD-MAZE-12 | 마스크가 켜져 있으면 마스크가 허락한 곳에 맞춰 만들고, 남는 방이 둘보다 적거나 바깥 둘레에 방이 없으면 거절한다 | `gen.maze_under_mask`, `gen.maze_round_cut_by_mask` | `MazeSelectionCommand`, `MazeGenerator` |
| CMD-MAZE-13 | 순환 길(`-b`)이 없으면 모든 방이 정확히 한 길로 이어진다(여러 층 포함) | `PolarMazeTest`, `MazeLevelsTest` | `MazeGenerator`, `MazeSelectionCommand` |
| CMD-MAZE-14 | GUI 미로 도구의 미리보기는 서버와 같은 계산이고, 켜면 시드가 정해져 그대로 생성하면 같은 미로가 된다(선택 모양은 반영, 마스크는 미반영) | `gen.maze_preview_is_the_maze`, `gen.maze_preview_cut_shape` | `MazeGenerator`, `MazeSelectionCommand` |

> 선택 영역(pos1/pos2)을 먼저 설정해야 합니다. 원기둥·타원체·다각형 선택이면 미로가 그 모양을 따릅니다(방과 둘레 벽이 통째로 들어가는 칸만 씀). 벽 높이는 선택 영역 높이입니다.
> 마스크가 켜져 있으면 상자·선택 모양 미로는 마스크가 허락한 곳에 맞춰 만들어집니다(벽에 틈이 생기지 않음). 원형·반원·사분원은 선택 모양이나 마스크가 자른 방을 빼고, 남은 방 중 가장 큰 덩어리로 만듭니다. 빠진 방과 맞닿은 곳에는 벽이 남아 틈이 생기지 않습니다. 남는 방이 둘보다 적거나 바깥 둘레에 방이 하나도 없으면 거절합니다.
> div·eller는 꽉 찬 상자에서만 쓸 수 있습니다. 원형 미로나 잘린 선택 모양에서는 dfs로 만들고, 결과 메시지에 그렇게 적습니다. 원형 미로에 사다리를 고르면 벽이 휘어 있어 비계를 씁니다(이것도 메시지에 나옴).
> GUI에서는 왼쪽 도구 줄의 **미로** 도구(배치 묶음)를 쓰면 됩니다. 설정은 도구 칸에 있고, 선택 영역 위에 미리보기가 보이며, 월드를 클릭하면 만들어집니다. 미리보기는 서버와 같은 계산으로 미로를 미리 보여 줍니다. 켜면 시드가 정해져서, 그대로 생성하면 미리보기와 같은 미로가 됩니다. 선택 모양(원기둥 등)은 미리보기에 반영되지만, 마스크는 반영되지 않습니다. 기본 설정 아래 네 묶음(층 / 알고리즘·문·순환 길 / 입구·목표·정답 길 / 시드·미리보기)은 눌러서 펼칩니다.
> 미로마다 모든 방이 정확히 한 길로 이어집니다(여러 층이면 층을 오가는 길까지 포함).

#### 수식 기반 생성 (Generate) — 선택 영역 필요
```bash
/bp gen generate <블록패턴> <수학식> [mask=...] [box=...]

# 수학식: x, y, z는 선택 영역 중심에서 잰 상대 좌표 (공백 포함 시 따옴표로 묶기). 식이 참인 위치에 블록 배치
# 예시
/bp gen generate stone x^2+y^2+z^2<100          # 구
/bp gen generate glass x^2+y^2<50               # 원기둥
/bp gen generate dirt sqrt(x^2+z^2)<20          # 원
/bp gen generate stone abs(x)+abs(z)<10         # 다이아몬드
/bp gen generate stone "y < sin(x/5)*5"         # 사인파 경계
# sin, cos, tan과 그 역함수는 라디안. 도는 deg(30), 라디안임을 밝히려면 rad(0.5)
/bp gen generate stone "y < tan(deg(30))*x"     # 30도 경사면
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-01 | `gen generate <패턴> <식>`은 선택 영역 중심 기준 x, y, z로 식이 참인 칸에 패턴을 놓고, `/bp sys timeout`을 넘으면 멈춘다 | `util.timeout_stops_generate`, `ExpressionParserTest` | `GenerateSelectionCommand`, `GenTerrainCommandHandler` |

#### 식에서 쓰는 노이즈·월드 함수
```bash
# 노이즈(식을 받는 곳 어디서나): simplex(x,y,z) perlin(x,y,z) ridged(x,y,z) voronoi(x,y,z)
#   값은 0~1, 같은 점이면 늘 같은 값. 나눠서 크기를 정함(x/12 → 12칸 크기 무늬)
/bp gen generate stone "simplex(x/12,y/12,z/12) > 0.5"

# 월드 읽기: is('마스크', dx, dy, dz)
#   지금 정하는 블록에서 (dx, dy, dz)만큼 떨어진 블록이 마스크에 맞으면 1, 아니면 0. 오프셋을 빼면 그 블록 자신
#   따옴표 안은 마스크 문법 그대로(블록, 상태 [age=7], 태그, existing(), surface() ...)
#   마스크(=...), GUI 스크립트 브러시, gen generate에서만 됨. edit deform과 sys calc는 거절
/bp mask set =is('grass_block',0,-1,0) && is('air')                        # 잔디 바로 위 빈칸만
/bp gen generate oak_leaves "is('air') && is('existing()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"
```

스크립트 브러시는 한 번 칠할 때 놓을 칸을 모두 먼저 정하고 나서 놓습니다. 그래서 `is()`는 칠하기 전의 월드를 읽고, 같은 획에서 방금 놓은 블록은 보지 않습니다.

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-EXPR-01 | 식의 `simplex`·`perlin`·`ridged`·`voronoi(x,y,z)`는 0~1이고 같은 점에서 늘 같은 값이다. 인자가 셋이 아니면 거절 | `ExpressionWorldFunctionsTest` | `ExpressionParser`, `NoiseFunctions` |
| CMD-EXPR-02 | 식의 `is('마스크', dx, dy, dz)`는 지금 블록에서 그만큼 떨어진 블록이 마스크에 맞으면 1이다. 마스크 식(`=...`)은 묶이기 전에는 모두 통과시키고, 따옴표 안의 틀린 마스크는 마스크를 만들 때 거절한다 | `ExpressionWorldFunctionsTest` | `ExpressionParser`, `MaskExpressionWorld`, `ExpressionMask` |
| CMD-EXPR-03 | 스크립트 브러시의 `is()`는 클릭한 자리 주변의 월드를 읽고, 같은 획에서 놓은 블록은 읽지 않는다 | `ScriptBrushWorldTest` | `ScriptBrush`, `MaskExpressionWorld` |
| CMD-EXPR-04 | `edit deform`은 `is()`를 거절한다(월드가 없고, 깎기 모드는 못 읽는 칸을 지우므로) | `ExpressionWorldFunctionsTest` | `DeformExpression`, `DeformSelectionCommand` |

#### 레이어 적용 (Layers) — 선택 영역 필요
```bash
/bp gen layers <레이어정의> [mask=...] [box=...]

# 레이어정의: y=start-end:block,y=start-end:block,...  (Y 좌표 범위로 블록 지정, `y=`는 생략 가능, Y는 0 이상의 정수만)
# 예시
/bp gen layers y=0-10:stone,y=11-20:dirt,y=21-50:grass_block
/bp gen layers 0-5:bedrock,6-30:stone,31-60:dirt,61-64:grass_block
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-02 | `gen layers`는 `[y=]시작-끝:블록` 항목마다 그 Y 범위를 채우고, 형식이 틀린 항목은 거절한다 | 수동 | `LayersSelectionCommand`, `GenTerrainCommandHandler` |

#### 높이맵 적용 (Heightmap)
```bash
/bp gen heightmap <파일> <블록패턴> [최대높이] [at=x,y,z]

# 파일: 게임 폴더 buildpali/heightmaps/ 의 이미지 (PNG, JPG, BMP, GIF; 확장자 생략 가능)
# 최대높이: 1~256 (기본 255)
# 선택 영역이 있고 좌표가 없으면 선택 영역 바닥에 이미지를 늘려 맞춤, 아니면 이미지 크기로 좌표(또는 배치 위치) 중심에
# 예시
/bp gen heightmap mountain.png stone 100
/bp gen heightmap terrain.jpg dirt,grass 200
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-03 | `gen heightmap <파일> <패턴> [최대높이]`는 픽셀 밝기만큼 높은 기둥을 세운다. 선택 영역이 있으면 그 바닥에 맞추고, 너무 크면 거절 | `gen.heightmap_image_and_brush` | `Heightmaps`, `GenTerrainCommandHandler` |

#### 노이즈 지형 (Noise) — 선택 영역 필요
```bash
/bp gen noise <타입> [스케일]

# 타입: ridged, billow, voronoi(= cellular), 그 밖의 이름(perlin, simplex, value 등)은 모두 펄린 노이즈
# 스케일: 0.01~100 (높을수록 거친 지형, 기본=1.0)
# 예시
/bp gen noise perlin 1.0                # 부드러운 Perlin 지형
/bp gen noise ridged 2.0               # 능선 지형
/bp gen noise voronoi 0.5              # 셀룰러/크랙 패턴
/bp gen noise billow 1.5               # 구름 모양 지형
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-04 | `gen noise <타입> [0.01~100, 기본 1.0]`는 선택 영역 지표를 노이즈로 올리고 내린다. ridged/billow/voronoi(cellular) 외의 이름은 펄린 | 수동 | `NoiseSelectionCommand`, `WorldEditCommandsHelper` |

#### 광석 생성 (Ore) — 선택 영역 필요
```bash
/bp gen ore <블록> <크기> [개수]

# 크기: 광맥 반지름 (1~64)
# 개수: 생성할 광맥 수 (1~256, 기본=1)
# 예시
/bp gen ore diamond_ore 3 10           # 반지름 3의 다이아 광맥 10개
/bp gen ore iron_ore 5 20              # 반지름 5의 철 광맥 20개
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-05 | `gen ore <블록> <1~64> [1~256, 기본 1]`은 선택 영역의 고체 블록 속에 둥근 광맥을 흩어 놓는다 | 수동 | `OreSelectionCommand`, `GenMazeAndShapeCommandHandler` |

#### 동굴 생성 (Caves) — 선택 영역 필요
```bash
/bp gen caves [밀도]

# 밀도: 0.1(조금)~1.0(많이), 기본=0.5
# 예시
/bp gen caves                          # 기본 밀도 (0.5)
/bp gen caves 0.3                      # 적은 동굴
/bp gen caves 0.8                      # 많은 동굴
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-06 | `gen caves [0.1~1.0, 기본 0.5]`는 선택 영역의 고체 블록에 노이즈 동굴을 판다 | 수동 | `CavesSelectionCommand`, `GenMazeAndShapeCommandHandler` |

#### 나무 생성 (Tree)
```bash
/bp gen tree <타입> [at=x,y,z] [salt=<시드>]

# 타입: oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea
# big_oak, mega_spruce, mega_jungle
# 예시
/bp gen tree oak
/bp gen tree mega_spruce at=100,64,200 # 좌표 지정
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-07 | `gen tree <타입> [at=x,y,z] [salt=<시드>]`는 13가지 나무를 플레이어 위치나 좌표에 기른다 | `TreeShapeGeneratorTest` | `TreeShapeCommand`, `GenMazeAndShapeCommandHandler` |

#### 바이옴 설정 (GenerateBiome)
```bash
/bp gen generatebiome <바이옴> [at=x,y,z] [radius=<0~64>] # 선택 영역의 바이옴을 바꿈. 좌표/반경을 주면 그 점 주변(반경 0~64)

# 예시
/bp gen generatebiome forest
/bp gen generatebiome desert
/bp gen generatebiome swamp
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-GEN-08 | `gen generatebiome <바이옴>`은 선택 영역의 바이옴을 바꾸고, `x y z [반경 0~64]`를 주면 그 점 주변을 바꾼다 | 수동 | `ShapeCommandExecutor`, `GenTerrainCommandHandler`, `GenExecutionHelper` |

---

원하는 서버에서 WorldEdit 호환 별칭이나 예제 돌 패턴을 사용하려면 [선택 설치용 팩](../../../examples/presets)의 해당 JSON을 서버의 `config/buildpali/presets/`에 넣고 서버를 시작하세요. 설치한 팩은 `/bp sys preset list`에서 확인할 수 있습니다.

### 별칭 (Alias)

자주 쓰는 명령어를 짧은 이름으로 저장

```bash
# 인자 문법·자동완성·내보내기: ALIAS_GUIDE.md
/bp sys alias add <이름> <명령어>
/bp sys alias info <이름>
/bp sys alias list
/bp sys alias delete <이름>
/bp sys alias clear confirm     # clear만 치면 확인 안내만 나옴

# 예시
/bp sys alias add stone10 bp shape sphere stone 10
/bp sys alias add wall bp edit set stone_bricks

# 인자 자리가 있는 별칭
/bp sys alias add glassball bp shape sphere glass {radius:int=8} hollow
/bp glassball 20            # → /bp shape sphere glass 20 hollow
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-ALIAS-01 | `sys alias add <이름> <명령>`으로 만든 별칭은 `/bp <이름>`으로 실행되고, `info`·`list`·`delete`로 보고 지운다 | `commands.alias_info_transfer_palette`, `AliasStoreTest` | `AliasMutationCommandHandler`, `AliasCommands`, `AliasQueryCommandHandler` |
| CMD-ALIAS-02 | 별칭의 인자 자리(`{이름:타입=기본값}`)는 부를 때 준 값이나 기본값으로 채운다 | `AliasArgsTest`, `commands.alias_args_one_way` | `AliasArgs`, `AliasContext` |
| CMD-ALIAS-03 | `sys alias clear`는 확인 안내만 하고, `clear confirm`이어야 모두 지운다 | 수동 | `AliasCommands`, `AliasMutationCommandHandler` |
| CMD-ALIAS-04 | 기본 명령어 이름은 별칭 이름으로 거절된다 | 수동 | `CommandUtils`, `AliasMutationCommandHandler` |
| CMD-ALIAS-05 | 별칭은 재시작 후에도 남는다 | `AliasStoreTest` | `CommandAliasRegistry`, `AliasCommands` |
| CMD-ALIAS-06 | `config/buildpali/presets/`의 팩 JSON은 별칭으로 읽히고 `sys preset list`에 나온다. 목록·정보는 권한 없이도 된다 | `CommandAliasRegistryTest`, `PresetCommandsTest` | `PresetPackCodec`, `PresetCommands`, `CommandAliasRegistry` |

**제한사항**: 기본 명령어 이름(set, sphere, undo 등)은 별칭으로 사용 불가

---

### 실행 취소 / 다시 실행

```bash
/bp history undo                     # 마지막 작업 취소 (선택 영역 변경이든 블록 편집이든)
/bp history undo <종류> [횟수]       # 종류: auto, block, sel, all / 횟수 1~1000 (예: undo block 3)
/bp history redo                     # 다시 실행
/bp history redo <종류> [횟수]
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-HIST-01 | `history undo`/`redo`는 마지막 작업(선택 영역 변경 또는 블록 편집)을 되돌리고, 편집이 아직 돌거나 대기 중이면 그 편집을 되돌린다 | `history.undo_big_chunk_edit`, `HistoryServiceImplTest` | `UnifiedHistoryHandler`, `HistoryCommands` |
| CMD-HIST-02 | `history undo <auto/block/sel/all> [1~1000]`는 그 종류를 그 횟수만큼 되돌리고, 모르는 종류는 거절한다 | `edit.section_fill_undo` | `UnifiedHistoryHandler`, `HistoryCommands` |

---

### 플레이어 속도

```bash
/bp sys speed               # 현재 이동 속도 표시
/bp sys speed <배수>        # 걷기/비행 속도 설정 (0.1~10.0)
/bp sys speed reset         # 기본 속도(1.0x)로 초기화

# 예시
/bp sys speed 2             # 2배 빠르게
/bp sys speed 0.5           # 절반 속도
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SPEED-01 | `sys speed`는 현재 속도를 보여 주고, `<0.1~10>`은 걷기·비행 속도를 정하며, `reset`은 1.0으로 되돌린다 | 수동 | `UtilPlayerConfigHandler`, `UtilCommands` |

---

### 작업 관리

```bash
/bp sys job status             # 작업 큐 상태
/bp sys job list               # 활성 작업 목록
/bp sys job pause [id|all]     # 작업 일시정지
/bp sys job resume [id|all]    # 작업 재개
/bp sys job stop [id|all]      # 작업 중지(변경 유지)
/bp sys job cancel [id|all]    # 작업 취소(변경 롤백)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-JOB-01 | `sys job status`/`list`는 내 작업 대기열과 활성 작업을 보여 준다 | `cmd.refusals_and_sys_answers` | `JobControlCommands`, `PlayerJobControlManager` |
| CMD-JOB-02 | `pause`/`resume`/`stop`/`cancel [id/all]`: stop은 바뀐 블록을 남기고 cancel은 되돌린다. 없는 id에는 그렇다고 답한다 | `jobs.monitor_live`, `cmd.refusals_and_sys_answers` | `PlayerJobControlManager`, `JobControlCommands` |

---

### 성능

```bash
/bp sys info          # 버전, Java, 메모리, 실행 중인 편집 작업
/bp sys threads       # 스레드 수, 편집 작업 스레드 수, 내 대기열
/bp sys report        # 진단 보고서를 파일로 저장
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SYS-01 | `sys info`는 버전, Java, 메모리, 실행 중인 편집 작업을 보여 준다 | `cmd.refusals_and_sys_answers` | `SysConfig`, `SysCommands` |
| CMD-SYS-02 | `sys threads`는 스레드 수와 내 대기열을 보기만 하고, 스레드 수를 바꾸는 명령은 없다 | 수동 | `SysCommands` |
| CMD-SYS-03 | `sys report`는 게임 폴더 `buildpali/reports/report-<날짜시각>.txt`에 진단 보고서를 쓴다 | `sel.toggleeditwand_report` | `SysReport`, `SysCommands` |

---

스레드 수를 바꾸는 명령은 없습니다. `/bp sys threads`는 보기만 합니다.

---

## 패턴 문법

| 형식 | 예시 | 설명 |
|------|------|------|
| 단일 | `stone` | 돌 블록 |
| 네임스페이스 | `minecraft:stone` | 전체 ID |
| 모드 | `create:cogwheel` | 모드 블록 |
| 랜덤 | `stone,dirt,sand` | 균등 분포 |
| 가중치 | `weight(3,stone),dirt` | 비율 지정 (`weight(수,패턴)`) |

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PAT-01 | 패턴은 블록 ID(네임스페이스·모드 블록 포함), 쉼표 목록(균등), `weight(수,패턴)`(가중치)을 받는다 | `MaskPatternSyntaxTest`, `FawePatternSyntaxTest` | `PatternParser`, `PatternArgumentType` |

---

## 팁

### 탭 자동완성
```bash
/bp shape sphere [TAB]              # 블록 목록
/bp shape sphere minecraft:oa[TAB]  # oak 관련 필터
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PAT-02 | 블록·패턴 자리에서 Tab을 누르면 입력한 글자로 거른 블록 목록이 나온다 | 수동 | `PatternSuggestionProvider`, `BlockSuggestionProvider` |

### 이동 속도 권장값
- 기본: 1.0
- 빠르게: 2.0~3.0
- 매우 빠르게: 5.0~10.0
- 느리게: 0.5

### 중공(Hollow) 옵션
```bash
/bp shape sphere stone 10 h      # h 접미사
/bp shape sphere stone 10 hollow=true # hollow=true 옵션
```

---

## 주의사항

1. `/bp edit set`은 선택 영역 필요 (`pos1`, `pos2`)
2. 도형은 플레이어 위치 기준이며, 필요하면 `at=x,y,z` 옵션을 명시
3. 큰 도형(반지름 50+)은 서버 렉 가능
4. WorldEdit과 **별개 모드** - `/bp`만 사용

---

## 추가된 기능 (v0.5 ~ v0.7)

마스크 함수 목록과 예시는 위 [마스크](#마스크-mask--편집-필터-유틸리티) 절에 있다.

### 패턴
```bash
/bp edit set "clipboard()"                          # 클립보드 내용을 공간적 패턴으로
/bp edit set "existing()"                           # 현재 블록 유지
/bp edit set "hand()"                               # 손에 든 블록
/bp edit set "biomesurface()"                       # 바이옴 표면 블록
/bp edit set "surfacelayer(2,grass_block)"          # 상위 2레이어 표면만
/bp edit set "noise(perlin,stone,dirt,grass_block,size=20)"  # 노이즈 패턴
/bp edit set "gradient(y,stone,andesite,dirt,dither=true)"   # 그라디언트 패턴
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PAT-03 | 패턴은 `clipboard()`(오프셋 인자 가능), `existing()`(지금 블록 유지), `hand()`, `biomesurface()`, `surfacelayer(겹,패턴)`, `noise(종류,목록,size=)` 등 함수 문법을 받는다 | `MaskPatternSyntaxTest`, `pattern.fawe_shade_biome_radius` | `PatternParser`, `PatternFunctions` |

### 선택
```bash
/bp sel fuzzy [max]                        # 연결된 같은 블록 전부 선택
/bp sel sphere <r> [at=x,y,z]               # 구형 선택
/bp sel cylinder <r> <h> [at=x,y,z]        # 원통형 선택
/bp sel ellipsoid <rx> <ry> <rz> [at=x,y,z] # 타원체 선택 (새)
/bp sel grow [amount]                     # 인접 블록으로 확장 (새)
/bp sel region save [이름]                # 현재 선택 영역을 이름 붙여 저장
/bp sel region list|delete|clear [이름]   # 저장한 영역 목록·삭제·비우기
/bp sel union                             # 현재 + 저장 영역 합집합 (새)
/bp sel intersect                         # 교집합 (새)
/bp sel subtract                          # 차집합 (새)
/bp sel expandvert                        # 전체 높이로 확장
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SEL-09 | `sel fuzzy [max]`는 이어진 같은 블록을 선택한다(기본 50,000, 최대 500,000) | `FuzzySelectorOptionsTest` | `SelFuzzyHandler`, `SelTransformHandler` |
| CMD-SEL-10 | `sel ellipsoid <rx ry rz> [at=x,y,z]`는 반지름 1~512로 타원체를 선택한다 | `schem.nbt_keeps_copy_shape` | `SelGeometryHandler`, `SelCommands` |
| CMD-SEL-11 | `sel grow [1~64]`는 선택 영역을 이웃 블록으로 넓힌다 | 수동 | `SelTransformHandler`, `SelCommands` |
| CMD-SEL-12 | `sel union`/`intersect`/`subtract`는 지금 선택 영역과 저장된 영역(`sel region save`)을 합치고 겹치고 뺀다 | `selection.union_fills_only_boxes` | `SelStorageHandler`, `SelCommands` |
| CMD-SEL-13 | `sel expandvert`는 선택 영역을 월드 전체 높이로 늘린다 | 수동 | `SelTransformHandler` |

### 유틸리티 (위치/분석/도구)
```bash
/bp near drain <radius> [at=x,y,z]              # 물/용암 제거 (반경 1~256)
/bp near fixwater <radius> [at=x,y,z]           # 물 근원 블록 복원
/bp near fixlava <radius> [at=x,y,z]            # 용암 근원 블록 복원
/bp near removeabove <size> [height] [at=x,y,z] # 위쪽 블록 제거 (size 1~256, height 1~384, 기본 256)
/bp near removebelow <size> [height] [at=x,y,z] # 아래쪽 블록 제거
/bp near removenear <block> <size> [at=x,y,z]   # 주변 특정 블록 제거
/bp near replacenear <size> <from> <to> [at=x,y,z] # 주변 블록 치환
/bp near fill <pattern> <r> [depth] [at=x,y,z] # 구멍 채우기
/bp near fillr <pattern> <r> [at=x,y,z]           # 반경 구멍 재귀 채우기
/bp near extinguish [radius] [at=x,y,z]          # 불 끄기 (ex, 반경 1~200, 기본 40)
/bp near flora [반경] [밀도] [at=x,y,z]          # 주변 식물 뿌리기
/bp near forest <종류> <반경> [밀도] [at=x,y,z]  # 주변 나무 심기
/bp near pumpkins [반경] [밀도] [at=x,y,z]       # 주변 호박 밭 생성
/bp edit fall                                   # 중력 시뮬레이션 (선택 영역)
/bp near butcher [radius] [-r] [at=x,y,z]       # 적대적 몹 제거 (반경 생략·0 이하는 128, -r은 갑옷 거치대까지)
/bp near remove <type> <radius> [at=x,y,z]       # 지정 엔티티 종류 제거
/bp world fixlighting                           # 선택 영역 빛 다시 계산 (light)
/bp sel distr -d                                # 블록 상태까지 세부 분포 (새)
# 블록 엔티티 NBT 보기/편집: 편집기의 NBT 패널
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-UTIL-01 | `near drain <1~256> [at=x,y,z]`은 주변의 물과 용암을 없앤다 | `util.drain` | `UtilEditEngine`, `UtilCommandExecutor` |
| CMD-UTIL-02 | `near fill <패턴> <반경> [깊이] [at=x,y,z]`는 주변 구멍을 채운다 | 수동 | `UtilCommandExecutor`, `UtilCommands` |
| CMD-UTIL-03 | `near removeabove`/`removebelow <크기> [높이] [at=x,y,z]`는 위·아래 블록을 없앤다 | `util.removeabove` | `UtilEditEngine`, `UtilCommandExecutor` |
| CMD-UTIL-04 | `near extinguish`(`ex`) `[1~200, 기본 40] [at=x,y,z]`은 주변 불을 끈다 | `util.extinguish` | `UtilSubcommandExecutors`, `UtilCommands` |
| CMD-UTIL-05 | `near butcher [반경] [-r] [at=x,y,z]`은 적대적 몹만 없앤다. 반경 생략·0 이하는 128, `-r`은 갑옷 거치대까지 (`near remove <종류> <반경> [at=x,y,z]`는 지정 엔티티) | 수동 | `UtilEntityCleanupHandler`, `UtilCommandExecutor` |
| CMD-UTIL-06 | `world fixlighting`(`light`)은 선택 영역의 빛을 다시 계산하고, 선택 영역이 없으면 거절한다 | 수동 | `UtilCommandExecutor`, `EditOperations` |
| CMD-UTIL-07 | `near flora/forest/pumpkins`는 중심 위치(생략 시 플레이어, `at=x,y,z` 지원) 주변 반경 1~100 안에 식물·나무·호박을 밀도만큼 놓는다 | `gen.pumpkins` | `UtilCommands`, `FeatureScatter`, `ShapeCommandExecutor` |

### 스냅샷
```bash
/bp history snapshot save [name]           # 선택 영역 스냅샷 저장 (이름 생략 시 default)
/bp history snapshot restore [name]        # 스냅샷 복원
/bp history snapshot list                  # 목록
/bp history snapshot delete <name>         # 삭제
/bp history snapshot use|sel|before|after  # 스냅샷 비교 대상 지정 및 차이 확인
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SNAP-01 | `history snapshot save [이름]`은 선택 영역을 블록 상태째 저장하고, `restore [이름]`은 되돌리며, `list`는 목록, `delete`는 삭제한다(`use`/`sel`/`before`/`after` 지원) | `history.snapshot_keeps_state`, `history.snap_select_restore`, `SnapshotSelectionTest` | `HistorySnapshotHandler`, `SnapshotManager`, `HistoryCommands` |

### 클립보드
```bash
/bp clip copy -e                          # 엔티티 포함 복사
/bp clip share <플레이어>                 # 클립보드 공유 (새)
/bp clip save/load/slots/delete          # 이름 기반 슬롯
```

### 설계도 (스키매틱)
```bash
/bp schem save <이름>                     # 클립보드를 config/buildpali/schematics/<이름>.nbt로 저장
/bp schem load <이름>                     # 불러오기 (.nbt, 3D I/O 모듈이 있으면 .schem .schematic .litematic도)
/bp schem list                            # 목록 (WorldEdit 폴더의 파일도 함께, 읽기 전용)
/bp schem export <이름> [overwrite=true]              # WorldEdit 폴더에 .schem으로 내보내기 (3D I/O 모듈 필요)
/bp schem code [이름]                     # 공유 코드(bpstruct1:...)를 복사
/bp schem formats                         # 이 서버가 읽고 쓰는 형식
/bp schem materials                       # 클립보드 재료 목록
/bp schem verify start <파일> [at=x,y,z]  # 설계도대로 지었는지 표시 (3D I/O 모듈)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SCHEM-01 | `schem save <이름>`은 클립보드를 `config/buildpali/schematics/<이름>.nbt`(바닐라 구조물 파일)로 저장하고 `schem load`로 다시 읽는다 | `schem.cli_roundtrip`, `schem.vanilla_places_our_nbt` | `SchemIOCommandHandler`, `SchematicManagerState` |
| CMD-SCHEM-02 | 3D I/O 모듈이 있으면 `schem load`가 `.schem` `.schematic` `.litematic`도 읽는다 | `schem.reads_litematic`, `schem.worldedit_interop` | `SchemIOCommandHandler`, `SchematicCommands` |
| CMD-SCHEM-03 | `schem list`는 WorldEdit 폴더의 파일도 읽기 전용으로 함께 보여 준다 | 수동 | `SchematicManagerState`, `SchemIOCommandHandler` |
| CMD-SCHEM-04 | `schem export <이름> [overwrite=true]`는 WorldEdit 폴더에 `.schem`으로 내보낸다(3D I/O 모듈) | `schem.export_to_worldedit` | `SchemIOCommandHandler`, `SchematicManagerState` |
| CMD-SCHEM-05 | `schem code [이름]`은 `bpstruct1:` 공유 코드를 만든다 | `schem.code_install` | `SchemIOCommandHandler` |
| CMD-SCHEM-06 | `schem formats`는 읽고 쓰는 형식, `schem materials`는 클립보드 재료 목록을 보여 준다 | 수동 | `SchemCommands`, `SchemMaterialsExecutor` |
| CMD-SCHEM-07 | `schem verify start <파일> [at=x,y,z]`는 설계도대로 지었는지 표시한다(3D I/O 모듈) | 수동 | `SchematicCommands` |

- 저장 형식은 바닐라 구조물 파일(`.nbt`)입니다. 구조물 블록과 `/place template`도 이 파일을 읽습니다.
- 구·원기둥·올가미로 복사하면 그 모양 안의 칸만 저장되어, 붙여 넣을 때 모양 밖은 그대로 남습니다. `.schem`은 상자 하나를 채우는 형식이라 빈칸이 공기로 저장됩니다.
- 2026-10 이전의 `.bpschem` 파일과 `bpschem1:` 공유 코드는 더 이상 열리지 않습니다.

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-SCHEM-08 | 구·원기둥·올가미로 복사한 설계도는 그 모양 안의 칸만 저장되어, 붙여 넣을 때 모양 밖은 그대로 남는다 | `schem.nbt_keeps_copy_shape` | `SchemIOCommandHandler`, `SchematicManagerState` |

### Curve / Gen
```bash
/bp gen curve waypoint [x y z]           # 웨이포인트 추가
/bp gen curve run <pattern> [t] [thick]  # 곡선 생성
/bp gen maze stone 3 1 -a prim -s circle   # 미로 (7 알고리즘, 4 모양, 입구·층 옵션)
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-CURVE-01 | `gen curve waypoint [x y z]`는 곡선 점을 더하고, `gen curve run <패턴> [장력 0~1] [두께]`는 점들을 잇는 곡선을 만든다 | 수동 | `GenCurveCommandHandler`, `CurveCommandHandler` |

> **스크립팅 대신 매크로**: `/bp sys macro record <이름>` → 실행 → `/bp sys macro stop`  
> 재생: `/bp sys macro play <이름>` | 목록: `/bp sys macro list`

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-MACRO-01 | `sys macro record <이름>` 뒤의 명령이 `stop`까지 기록되고 `play`로 재생된다. 기록한 매크로는 재시작 후에도 남는다 | `MacroStorageTest` | `MacroService`, `MacroCommands`, `MacroStorage` |

---

## 문제 해결

| 오류 | 해결 |
|------|------|
| "No selection" | `/bp sel wand`로 영역 선택 |
| "Unknown block" | `/bp shape sphere [TAB]`으로 확인 |
| 별칭 안됨 | `/bp sys alias list`로 확인 |
| 비행 느림 | `/bp sys speed 3` |
| surface() 작동 안함 | WorldAwareMask — 편집 실행 시 자동 주입됨 |

---

**BuildPali는 독립 모드입니다. `/bp` 명령어만 사용하세요!**

---

### 지형 명령어

#### 브러시 설정
```bash
/bp terrain brush <type> [radius] [intensity]
```
- **type**: `smooth`, `erode`, `raise`, `lower`
- **radius**: 브러시 반경 (기본값: 5, 최대: 50)
- **intensity**: 강도 (기본값: 0.5, 범위: 0.0~1.0)
- 설정만 저장합니다. `/bp terrain apply [at=x,y,z]`로 플레이어 위치(또는 `at=` 좌표)에 적용합니다.

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-TERR-01 | `terrain brush <smooth/erode/raise/lower> [1~50, 기본 5] [0~1, 기본 0.5]`는 설정만 저장하고, `terrain apply [at=x,y,z]`가 플레이어 위치(또는 지정 좌표)에 적용한다 | `TerrainCommandsTest`, `TerrainBrushesTest` | `TerrainCommands` |

#### 지형 생성
```bash
/bp terrain generate <type> [radius] [seed] [at=x,y,z]
```
- **type**: `perlin`, `simplex`, `flat`
- **radius**: 생성 반경 (기본값: 32, 최대: 128)
- **seed**: 노이즈 생성 시드 (기본값: 현재 시간)
- **at=x,y,z**: 생성 중심 좌표 (생략 시 플레이어 위치)

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-TERR-02 | `terrain generate <perlin/simplex/flat> [1~128, 기본 32] [시드] [at=x,y,z]`는 플레이어 둘레(또는 지정 좌표)에 지형을 만들고, 모르는 타입은 거절한다 | `TerrainCommandsTest`, `TerrainGenerationNoiseTest` | `TerrainCommands` |

---

### 네비게이션 명령어

#### 나침반 사용
- **왼쪽 클릭**: `/bp nav jumpto <x> <y> <z>`
- **오른쪽 클릭**: `/bp nav thru <x> <y> <z>`

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-NAV-01 | 나침반 왼쪽 클릭은 조준한 블록으로 `nav jumpto`, 오른쪽 클릭은 `nav thru`를 실행한다(멀리 있는 블록도) | `tool.compass_far_jump` | `CompassEventHandler`, `LongRangeClickHandler`, `NavCommands` |

---

### 매개변수 활용

#### 사용자 정의 매개변수 (`$변수`)
```bash
/bp sys args add <name> <value>
/bp edit set $<name>          # 단어 안에서도: 50%$<name>,dirt
/bp edit set $<name>[2]       # 목록의 두 번째 항목
/bp edit set $<name>?         # 비율에 따라 하나를 무작위로
```
- 문자 그대로의 `$`는 `$$`로 씁니다. 없는 변수는 그대로 두고 알려 줍니다.
- 변수는 `config/buildpali_args.json`에 저장되어 재시작 후에도 남습니다.
- 예시:
  ```bash
  /bp sys args add blocks stone,dirt,grass_block
  /bp edit set $blocks
  ```
- 결과: `stone,dirt,grass_block`으로 치환

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-ARGS-01 | 명령 속 `$이름`은 `sys args add`로 정한 값으로 바뀐다. 단어 안에서도 되고 `[n]`은 n번째, `?`는 무작위 하나, `$$`는 `$` 그대로, 없는 이름은 남기고 알려 준다 | `ArgsServiceTest` | `ArgsService`, `ArgsCommands` |
| CMD-ARGS-02 | 변수는 `config/buildpali_args.json`에 저장되어 재시작 후에도 남는다 | `ArgsServiceTest` | `ArgsService`, `CommandRegistryState` |

---

### 성능 및 부작용 제어

#### 고속 모드 및 부작용 설정
```bash
/bp sys fast [on|off]                # 고속 배치 모드 토글/설정
/bp sys perf [effect] [state]        # 조명/이웃 갱신 등 배치 부작용 제어
```
- 대규모 편집 시 불필요한 블록 갱신/조명 계산을 줄여 처리 속도를 높입니다.

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-PERF-01 | `sys fast`는 인자 없이 켜고 끄고, `on`/`off`로 정한다 | `edit.section_fill`, `jobs.monitor_live` | `UtilPlayerConfigHandler`, `UtilCommands` |
| CMD-PERF-02 | `sys perf`는 인자 없이 상태를 보여 주고, `<효과/all> <상태>`로 조명·이웃 갱신 같은 부작용을 정한다 | `util.perf_side_effects` | `UtilSubcommandExecutors`, `SideEffects` |

---

### 월드 객체화 (World Object - /bp object)

월드 내 연결된 구조체나 건축물을 단일 **독립 객체(Object)**로 감지하고, 선택, 이동, 복제, 회전, 변환할 수 있는 기능입니다.

#### 1. 객체 탐지 및 선택
```bash
/bp object scan [radius] [at=x,y,z] # 주변 구조체 스캔 (반경 5~50, 기본값: 15)
/bp object list                # 감지된 객체 목록 표시
/bp object select <id>         # 특정 ID의 객체 선택
/bp object target              # 시선(Raycast)이 향하는 객체 즉시 선택
/bp object next                # 다음 객체 순차 선택
/bp object prev                # 이전 객체 순차 선택
/bp object deselect            # 객체 선택 해제
/bp object info                # 선택된 객체의 크기, 블록 수, 경계 정보 확인
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-OBJ-01 | `object scan [5~50, 기본 15] [at=x,y,z]`은 주변의 이어진 구조물을 객체로 찾는다 | `object.move_keeps_state_and_undoes` | `ObjectScanCommandHandler`, `VoxelObjectSessionManager` |
| CMD-OBJ-02 | `object list/select/target/next/prev/deselect/info`로 객체를 고르고 정보를 본다 | 수동 | `ObjectSelectionCommandHandler`, `VoxelObjectSessionManager` |

#### 2. 객체 조작 및 변형
```bash
# 객체 상대 이동 (copy=true 또는 -c 옵션으로 복사 이동 지원)
/bp object move <dx> <dy> <dz> [copy=true|-c]

# 객체 회전 (-360 ~ 360도, 축: x/y/z, 기본 y)
/bp object rotate <degrees> [x|y|z]

# 반전 (생략·me면 시선 방향, 또는 x/y/z/동서남북)
/bp object flip [direction|me]

# 객체 복제 (오프셋 지정 가능, 생략하면 0 0 0이라 제자리)
/bp object clone [dx] [dy] [dz]

# 객체 삭제 (공기 블록으로 치환)
/bp object delete

# 객체 내 특정 블록 치환
/bp object replace <from> <to>

# 객체 배치 레시피 반복 실행 (1~100회)
/bp object recipe repeat <count>

# 객체 구조 및 연결성 분석
/bp object analyze
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-OBJ-03 | `object move <dx dy dz>`(각 -256~256)는 선택한 객체를 블록 상태째 옮기고 되돌릴 수 있다. `-c`(`copy=true`)면 원본을 남긴다 | `object.move_keeps_state_and_undoes`, `VoxelObjectModifierTest` | `ObjectModificationCommandHandler`, `VoxelObjectModifier` |
| CMD-OBJ-04 | `object rotate <-360~360> [x/y/z]`는 방향 속성까지 돌리고(기본 y), `object flip [방향/me]`은 뒤집는다 | `VoxelObjectModifierTest` | `VoxelObjectModifier`, `ObjectModificationCommandHandler` |
| CMD-OBJ-05 | `object clone [dx dy dz]`는 오프셋만큼 떨어진 곳에 복제한다(생략하면 0 0 0) | 수동 | `ObjectModificationCommandHandler` |
| CMD-OBJ-06 | `object delete`는 객체를 공기로 바꾸고, `object replace <from> <to>`는 객체 안의 블록만 바꾼다 | `VoxelObjectModifierTest` | `ObjectModificationCommandHandler`, `VoxelObjectModifier` |
| CMD-OBJ-07 | `object recipe repeat <1~100>`은 객체 배치 레시피를 반복한다 | `VoxelObjectModifierTest` | `ObjectModificationCommandHandler`, `VoxelObjectModifier` |
| CMD-OBJ-08 | `object analyze`는 객체의 구조와 연결성을 알려 준다 | 수동 | `ObjectModificationCommandHandler` |

---

### AI 어시스턴트 및 플래너 (AI - /bp ai)

LLM(로컬 Ollama 또는 클라우드 OpenAI 모델)을 기반으로 인게임 건축 계획 수립, 다단계 빌드 파이프라인, 대화형 코파일럿을 지원합니다.  
*(※ 상세 가이드: `docs/guides/ai/LOCAL_LLM_GUIDE.md` 참조)*

#### 1. 대화 및 에이전트 인터랙션
```bash
/bp ai chat <message>          # AI 어시스턴트와 자유 대화 및 건축 자문
/bp ai agent <prompt>          # 자연어 프롬프트를 바탕으로 건축 계획 수립 및 대기열 등록
/bp ai approve                 # 제안된 AI 건축 변경 사항 승인 및 실행
/bp ai reject                  # 제안된 AI 대기 작업 취소 및 폐기
/bp ai status                  # 현재 AI 세션 상태, 대기 작업 수 확인
/bp ai reload                  # AI 설정 및 프롬프트 템플릿 재로딩
/bp ai reset                   # 현재 세션 대화 및 상태 초기화
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-01 | `ai chat/agent/approve/reject/status/reload/reset`으로 AI와 대화하고 제안을 승인·거절한다 | 수동 | `AiCommands`, `AiAgentHandler` |

#### 2. 다단계 건축 플래너 (Multi-Step Plan)
```bash
/bp ai plan start [force] <goal>       # 목표 기반 건축 계획 생성 (대형 작업 시 force)
/bp ai plan large [force] <goal>       # 대규모 구조물 전용 플랜 생성
/bp ai plan refine <note>              # 생성된 플랜에 추가 피드백/수정사항 반영
/bp ai plan finalize                   # 플랜 확정
/bp ai plan status                     # 현재 플랜의 진행 단계 확인
/bp ai plan execute                    # 현재 단계 연산 실행
/bp ai plan next                       # 다음 단계로 이동
/bp ai plan auto <on|off>             # 각 단계를 자동으로 연속 실행할지 설정
/bp ai plan feedback <message>         # 실행 결과에 대한 피드백 전송
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-02 | `ai plan start/large [force] <goal>`로 계획을 만들고 `refine/finalize/status/execute/next/auto/feedback`으로 진행한다 | 수동 | `AiPlanHandler`, `AiCommands` |

#### 3. 모듈 & 파이프라인 (Build Modules)
```bash
# 모듈 단위 실행
/bp ai module list                     # 등록된 빌드 모듈(기초, 벽, 지붕 등) 목록
/bp ai module info <id>                # 모듈 상세 설명 및 요구사항 확인
/bp ai module run <id> <goal>          # 특정 모듈 단독 실행
/bp ai module rununtil <id> [max] <goal> # 결과가 충분할 때까지 다시 실행 (max 1~20, 기본 5)

# 파이프라인 프리셋 실행
/bp ai pipeline list                   # 파이프라인 프리셋 목록
/bp ai pipeline run <preset> <goal>    # 프리셋 일괄 실행
/bp ai pipeline rununtil <preset> [max] <goal> # 결과가 충분할 때까지 다시 실행 (max 1~20, 기본 5)
/bp ai pipeline define <name> <csv>    # 모듈 id로 프리셋 만들기 (예: terrain,building,decoration)

# 모듈이 쓰는 프롬프트
/bp ai prompts list                    # 덮어쓰기 폴더의 프롬프트 파일 목록
/bp ai prompts reload                  # 프롬프트 파일 다시 읽기
/bp ai prompts show <id>               # 모듈이 지금 쓰는 프롬프트
/bp ai prompts reset <id>              # 메모리 안 덮어쓰기 지우기
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-03 | `ai module list/info/run/rununtil`과 `ai pipeline list/run/rununtil/define`이 등록되어 있고, rununtil의 max(1~20, 기본 5)는 목표 앞에 온다 | `ModuleCommandsTreeTest` | `ModuleCommands`, `PipelineSubCommandHandler` |
| CMD-AI-04 | `ai prompts list/reload/show/reset`으로 모듈 프롬프트를 보고 다시 읽는다 | `ModuleCommandsTreeTest` | `PromptsSubCommandHandler`, `ModuleCommands` |

#### 4. AI 전용 히스토리
```bash
/bp ai history list                    # AI 생성 작업 기록 조회
/bp ai history undo [count]            # AI 작업만 선택적 되돌리기 (1~50회)
/bp ai history redo [count]            # AI 작업 다시 실행 (1~50회)
/bp ai history clear                   # AI 히스토리 비우기
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-05 | `ai history undo/redo [1~50]`은 AI가 한 작업만 되돌리거나 다시 하고, `list`·`clear`로 기록을 보고 비운다 | 수동 | `AiHistoryHandler`, `AiCommands` |

#### 5. 실시간 설정 관리
```bash
/bp ai config                          # 현재 AI 설정 요약
/bp ai config uselocal <on|off>       # 로컬 LLM(Ollama 등) 사용 여부
/bp ai config model <model>            # 클라우드 모델 선택 (gpt-4o, o1-mini 등)
/bp ai config localmodel <name>        # 로컬 모델 이름 지정
/bp ai config apikey <key>             # OpenAI API Key 설정
/bp ai config temperature <val>        # 생성 온도 설정 (0.0 ~ 1.0)
/bp ai config autoexecute <on|off>    # 승인 과정 없이 즉시 실행할지 여부
/bp ai config chainofthought <on|off> # 단계별 사고(CoT) 사용 여부
/bp ai config fewshot <on|off>        # 예시 프롬프트(Few-shot) 사용 여부
/bp ai config maxtokens <count>        # 최대 출력 토큰 수
/bp ai config localcachettl <sec>      # 로컬 모델 목록 캐시 유지 시간
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-06 | `ai config`는 설정 요약을, `ai config <키> <값>`은 그 설정을 바꾼다 | 수동 | `AiConfigHandler`, `AiCommands` |

#### 6. 건축 분석 및 품질 평가
```bash
/bp ai evaluate [scores]               # 선택 영역 건축물 품질 평가 감사
/bp ai colorvariance                   # 블록 색상 대비 및 분산도 분석
/bp ai analyzetree                     # 구조물/나무 프랙탈 분석
/bp ai strategy status                 # 전략별 성능 및 성공률 모니터링
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-AI-07 | `ai evaluate/colorvariance/analyzetree/strategy status`는 선택 영역 건축물과 전략 성과를 분석해 알려 준다 | 수동 | `AiCommands` |

#### 7. MCP 도구 서버 (`/bp ai mcp`)
```bash
/bp ai mcp status                      # 로컬 MCP v1 HTTP 서버 상태 및 토큰 파일 경로 확인
/bp ai mcp start [port]                # 로컬 루프백(127.0.0.1) MCP 서버 시작 (기본 포트 25580)
/bp ai mcp stop                        # MCP 서버 중지
/bp ai mcp proposals                   # 외부 에이전트가 제출한 대기 중 편집 제안 목록 조회
/bp ai mcp approve <id>                # 대기 중인 MCP 편집 제안 승인
/bp ai mcp apply <id>                  # 대기 또는 승인된 MCP 편집 제안을 월드에 적용
/bp ai mcp reject <id>                 # MCP 편집 제안 거절(폐기)
/bp ai mcp trace [on|off]              # 옵트인 로컬 MCP 트레이스 기록 확인 및 전환
```

| ID | 서술 | 증거 | 관련 코드 |
|----|------|------|-----------|
| CMD-MCP-01 | `ai mcp start [포트]`는 127.0.0.1에 MCP 서버를 연다(기본 포트 25580). `status`·`stop`으로 보고 멈춘다 | `FabricMcpServiceTest`, `mcp.propose_ghost_apply_and_reject` | `AiMcpHandler`, `FabricMcpService`, `McpServerConfig` |
| CMD-MCP-02 | 외부 에이전트의 편집 제안은 `proposals`로 보고 `approve`·`apply`·`reject`로 처리한다 | `FabricMcpServiceTest`, `mcp.propose_ghost_apply_and_reject` | `FabricMcpService`, `AiMcpHandler` |
| CMD-MCP-03 | `ai mcp trace [on/off]`는 로컬 트레이스 기록을 보여 주거나 켜고 끈다 | `FabricMcpServiceTest` | `FabricMcpService`, `AiMcpHandler` |
