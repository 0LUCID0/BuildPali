# 건축 도구 기능 비교

이 문서는 BuildPali를 WorldEdit, FastAsyncWorldEdit(FAWE), Axiom, Litematica, Effortless Building·Structure, WorldPainter, FastAsyncVoxelSniper, 바닐라와 기능 하나씩 비교합니다. 다른 도구와 비교하는 문장은 여기 있는 줄만 근거로 씁니다.

## 1. 읽는 법

| 표시 | 뜻 |
|---|---|
| 됨 | 근거에 그 기능이 적혀 있습니다 |
| 일부 | 같은 일을 돌아서 하거나, 일부 경우에만 됩니다 |
| 안 됨 | 다른 도구: 그 도구의 전체 목록(명령, 도구, 메뉴)에 없거나, 문서가 없다고 적었습니다. BuildPali: 명세가 없다고 적었거나, 명령 목록 또는 코드에 없습니다 |
| 확인 못 함 | 문서만으로는 알 수 없습니다. "없다"는 뜻이 아닙니다 |
| 진행 중 | BuildPali에서 지금 만들고 있습니다 |

- 줄마다 무엇에 기대는지는 링크의 첫 글자로 압니다. 목록은 9절에 있습니다.

| 링크 | 근거의 종류 |
|---|---|
| `W1` `F1` `A1` | WorldEdit, FAWE, Axiom의 공식 문서 |
| `W@` `F@` `A@` `E@`와 버전 | 그 버전의 릴리스 노트(`E@`는 Effortless Structure) |
| `IW` `IF`와 번호 | WorldEdit, FAWE의 공개 이슈. 개발자의 답이나 고쳐진 결함입니다 |
| `S1` | 공개 소스에 등록된 명령·패턴·마스크·설정. WorldEdit, Litematica, Effortless, WorldPainter, FastAsyncVoxelSniper만 읽었습니다. FAWE와 Axiom의 소스는 읽지 않았습니다 |
| `G-` | Axiom 6.0.5를 게임에서 켜고 화면에서 본 것. 본 목록과 해 본 일을 9절에 적었습니다 |
| `L` `E` `P` `V` `M`과 번호 | Litematica, Effortless, WorldPainter, FastAsyncVoxelSniper, 바닐라의 문서 |

- BuildPali의 근거는 명세 ID([기능](spec/FEATURES.md), [명령·설정](spec/USER_OPERATIONS.md), [화면](spec/GUI_SCREEN_SPEC.md))나 [명령 목록](spec/COMMANDS.md)의 명령입니다. "코드만"은 코드에는 있지만 명세나 하네스 증거를 찾지 못했다는 뜻이고, "코드에서 못 찾음"은 관련 이름으로 저장소를 찾아도 나오지 않았다는 뜻입니다.
- WorldEdit의 패턴 문서는 목록이 완전하지 않을 수 있다고 적혀 있습니다. 그래서 "안 됨"은 소스에 등록된 패턴 목록이나, "FAWE가 더한 것"만 적는 FAWE 문서로 확인했습니다.
- Axiom의 "안 됨"에 `G-` 링크가 있으면, 공식 문서에 없고 화면의 메뉴·도구·마스크·명령 목록에도 없다는 뜻입니다. 사용자가 Lua 스크립트로 직접 짜는 경우는 넣지 않았습니다.
- 게임에서 본 것은 Axiom뿐이고, 다른 도구는 문서와 소스로 비교했습니다. BuildPali와 나란히 돌려 보지는 않았습니다. 남은 확인은 8절에 모았습니다.
- 속도는 여기서 비교하지 않습니다. 숫자는 [벤치마크](BENCHMARK.md)에만 있습니다.

### 확인한 버전 (2026-12-29)

| 도구 | 근거가 가리키는 버전 |
|---|---|
| WorldEdit | 공식 문서 7.4와 7.4.7까지의 릴리스 노트. Minecraft 1.21.1에서 쓸 수 있는 최신은 Fabric 7.3.8, Paper 7.3.10-beta-01입니다([Modrinth](https://modrinth.com/plugin/worldedit/versions), 2027-01-02) |
| FAWE | 공식 문서 2.16.3. Paper 전용 |
| Axiom | 공식 문서(마지막 갱신 2025-07-31)와 6.2.1까지의 릴리스 노트. 화면은 6.0.5(Minecraft 1.21.1, 2026-12-30) |
| Litematica | 0.30.3 소개 글과 위키. 위키는 더 오래됐습니다 |
| Effortless Building / Structure | 4.4.1 / 4.2.2 소개 글 |
| FastAsyncVoxelSniper | 3.3.0 문서 |
| WorldPainter | 공식 위키. 어느 버전인지 적혀 있지 않습니다 |
| 바닐라 | Minecraft Wiki. BuildPali가 지원하는 게임 버전보다 새 옵션은 메모에 적었습니다 |

## 2. 개수

가장 작은 기능 하나를 한 줄로 셉니다. 3절의 735줄은 네 도구를 함께 비교하고, 4절은 도구마다 BuildPali와 따로 비교합니다. 개수는 어느 기능을 줄로 골랐는지에 따라 달라지므로 점수로 쓰지 않습니다.

| 도구 (3절) | 됨 | 일부 | 안 됨 | 확인 못 함 | 진행 중 | 합 |
|---|---|---|---|---|---|---|
| WorldEdit | 271 | 66 | 393 | 5 | - | 735 |
| FastAsyncWorldEdit | 385 | 62 | 227 | 61 | - | 735 |
| Axiom | 420 | 54 | 179 | 82 | - | 735 |
| BuildPali | 530 | 46 | 142 | 17 | - | 735 |

| 도구 (4절) | 됨 | 일부 | 안 됨 | 확인 못 함 | 진행 중 | 합 |
|---|---|---|---|---|---|---|
| Litematica | 27 | 1 | 2 | 0 | - | 30 |
| └ 같은 줄의 BuildPali | 10 | 9 | 10 | 1 | - | 30 |
| Effortless Building | 24 | 0 | 0 | 0 | - | 24 |
| └ 같은 줄의 BuildPali | 9 | 10 | 3 | 2 | - | 24 |
| Effortless Structure | 14 | 0 | 0 | 0 | - | 14 |
| └ 같은 줄의 BuildPali | 7 | 5 | 2 | 0 | - | 14 |
| WorldPainter | 28 | 0 | 1 | 0 | - | 29 |
| └ 같은 줄의 BuildPali | 8 | 8 | 10 | 3 | - | 29 |
| FastAsyncVoxelSniper | 41 | 0 | 0 | 1 | - | 42 |
| └ 같은 줄의 BuildPali | 14 | 12 | 8 | 8 | - | 42 |
| 바닐라 명령·블록 | 21 | 1 | 1 | 3 | - | 26 |
| └ 같은 줄의 BuildPali | 20 | 3 | 1 | 2 | - | 26 |

WorldEdit의 "됨" 가운데 9줄은 7.4에서 생긴 기능입니다. Minecraft 1.21.1용 Fabric 판에는 없고, 그 줄의 메모에 `W@7.4.0`을 적었습니다. 공식 문서 대신 릴리스 노트로 찾았으므로, 노트에 적히지 않은 차이는 빠졌을 수 있습니다.

BuildPali의 "됨"과 "일부" 가운데 58줄은 코드로만 확인했습니다("코드만"). 하네스나 명세 증거가 없으므로 홍보 문구에 쓰기 전에 확인이 필요합니다.

## 3. WorldEdit, FAWE, Axiom과 비교

### 3.1 선택: 만들기

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 첫째·둘째 모서리를 서 있는 자리로 | 됨 `//pos1` [W1] | 됨 `//pos1` [F15] | 됨 [A88] | 됨 · SELG-POS-01 |  |
| 첫째·둘째 모서리를 좌표로 | 됨 [W1] | 됨 `//pos1` [F15] | 됨 [A88] | 됨 · SELG-POS-02 |  |
| 바라보는 블록을 모서리로 | 됨 `//hpos1` [W1] | 됨 `//hpos1` [F15] | 됨 [A88] | 됨 · SELG-POS-03 |  |
| 한 명령으로 모서리 여러 개 정하기 | 됨 [W1] | 안 됨 `//pos` [F15] | 안 됨 [G-cmd] | 안 됨 · 명령 목록에 없음 | BuildPali는 `selection pos1`과 `pos2`를 따로 씁니다 |
| 선택 막대(왼쪽·오른쪽 클릭) | 됨 `//wand` [W1] | 됨 [F19] | 됨 [A9] | 됨 · SELG-WAND-01 | Axiom은 빌더 도구에서 같은 조작을 씁니다 |
| 먼 곳을 막대로 찍기 | 됨 [W1] | 됨 [F19] | 확인 못 함 | 됨 · SELG-WAND-02 |  |
| 선택 막대 끄기 | 됨 [W1] | 됨 [F15] | 확인 못 함 | 됨 · SELG-WAND-03 |  |
| 지금 청크 고르기 | 됨 `//chunk` [W1] | 됨 `//chunk` [F15] | 안 됨 [G-menu] | 됨 · SELG-CHUNK-01 |  |
| 걸친 청크 전체로 넓히기 | 됨 [W1] | 됨 `//chunk` [F15] | 안 됨 [G-menu] | 안 됨 · 명령 목록에 없음 | `selection chunks`는 목록만 보여 줍니다 |
| 청크 좌표로 고르기 | 됨 [W1] | 됨 `//chunk` [F15] | 안 됨 [G-menu] | 안 됨 · 명령 목록에 없음 |  |
| 직육면체 | 됨 [W25] | 됨 [F11] | 됨 [A88] | 됨 · SELG-POS-02 |  |
| 클릭할수록 넓어지는 직육면체 | 됨 [W25] | 됨 [F11] | 확인 못 함 | 안 됨 · 코드에서 못 찾음 |  |
| 다각기둥 | 됨 [W25] | 됨 [F11] | 일부 [G-tools] | 됨 · SELG-POLY-01 |  |
| 볼록 다면체 | 됨 [W25] | 됨 [F11] | 됨 [A32] | 됨 · SELG-POLY-02 | Axiom은 이미 고른 모양을 볼록 껍질로 바꿉니다 |
| 타원체 | 됨 [W25] | 됨 [F11] | 일부 [G-tools] | 됨 · SELG-ELLI-01 |  |
| 구 | 됨 [W25] | 됨 [F11] | 됨 [A89] | 됨 · SELG-SHAPE-01 |  |
| 원기둥 | 됨 [W25] | 됨 [F11] | 일부 [G-tools] | 됨 · SELG-SHAPE-02 |  |
| 이어진 블록 고르기(마술봉) | 안 됨 [W25] | 됨 `//sel fuzzy` [F15] | 됨 [A92] | 됨 · SEL-08, CMD-SELECTION-09 |  |
| 마술봉: 같은 블록 / 같은 상태 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 됨 · CMD-SELECTION-09 |  |
| 마술봉: 단단한 블록 / 공기 아닌 블록 전부 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 됨 · CMD-SELECTION-09 |  |
| 마술봉: 개수 한도 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 됨 · CMD-SELECTION-09 |  |
| 마술봉: 표면만 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 됨 · 코드만: `ConnectedSelector` |  |
| 마술봉: 위로만·아래로만 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 됨 · 코드만: `ConnectedSelector` |  |
| 마술봉: 틈 건너뛰기 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 됨 · 코드만: `ConnectedSelector` |  |
| 마술봉: 수평만 켜고 끄기 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 안 됨 · `ConnectedSelector`에 없음 | 위·아래 제한만 있습니다 |
| 마술봉: 모서리로 닿은 블록 포함 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 됨 · CMD-SELECTION-09 |  |
| 마술봉: 끌어서 여러 종류 고르기 | 안 됨 [W25] | 확인 못 함 | 됨 [A92] | 안 됨 · 코드에서 못 찾음 |  |
| 바라보는 면만 고르기 | 안 됨 [W25] | 확인 못 함 | 됨 [A15] | 됨 · `/bp selection face` |  |
| 붓으로 칠해 고르기 | 안 됨 [W25] | 안 됨 [F18] | 됨 [A89] | 됨 · SEL-09 |  |
| 화면에 올가미 그려 고르기 | 안 됨 [W25] | 안 됨 [F18] | 됨 [A91] | 됨 · SEL-09 |  |
| 올가미 깊이·높이 정하기 | 안 됨 [W25] | 안 됨 [F18] | 됨 [A91] | 됨 · `/bp selection lasso finish` | BuildPali는 아래·위 높이로 정합니다 |
| 마우스로 상자 끌기 | 안 됨 [W25] | 안 됨 [F18] | 됨 [A88] | 됨 · GUI-04 |  |
| 끌어서 구·원기둥·타원체 고르기 | 안 됨 [W25] | 안 됨 [F18] | 안 됨 [G-tools] | 됨 · GS-TOOL-03 |  |

### 3.2 선택: 바꾸기

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 한쪽으로 늘리기 | 됨 `//expand` [W1] | 됨 `//expand` [F15] | 됨 [A88] | 됨 · SELG-EXP-01 |  |
| 한 명령으로 양쪽을 다르게 늘리기 | 됨 [W1] | 됨 `//expand` [F15] | 안 됨 [G-sel] | 됨 · 코드만: `DirectionalOffset` | `selection expand north=10 south=3` |
| 월드 끝까지 위아래로 늘리기 | 됨 `//expand vert` [W1] | 됨 `//expand vert` [F15] | 안 됨 [G-sel] | 됨 · CMD-SELECTION-13 |  |
| 위로만 / 아래로만 끝까지 | 안 됨 [S1] | 확인 못 함 | 안 됨 [G-sel] | 됨 · CMD-SELECTION-13 |  |
| 한쪽 줄이기 | 됨 `//contract` [W1] | 됨 `//contract` [F15] | 됨 [A88] | 됨 · SELG-CON-01 |  |
| 블록은 두고 선택만 옮기기 | 됨 `//shift` [W1] | 됨 `//shift` [F15] | 됨 [A35] | 됨 · SELG-SHIFT-01 |  |
| 사방으로 넓히기·좁히기 | 됨 `//outset` [W1] | 됨 `//outset` [F15] | 됨 [A32] | 됨 · SELG-INSET-01 |  |
| 수평만 / 수직만 넓히기·좁히기 | 됨 [W1] | 됨 `//outset` [F15] | 안 됨 [G-sel] | 됨 · 코드만: `DirectionalOffset` | `selection outset 5 horizontal` |
| 대각선 방향으로 늘리거나 옮기기 | 안 됨 [S2] | 확인 못 함 | 확인 못 함 | 안 됨 · CMD-DIR-02 | 방향은 여섯 가지와 `me`입니다 |
| 블록에 맞게 상자 줄이기 | 됨 `//trim` [W1] | 됨 `//trim` [F15] | 됨 [G-sel] | 됨 · `/bp selection trim` |  |
| 마스크에 맞는 블록만 선택에 남기기 | 안 됨 [W1] | 확인 못 함 | 됨 [A32] | 됨 · 코드만: `SelMaskFilterHandler` |  |
| 모양 키우기·줄이기(상자가 아닌 선택) | 일부 `//outset` [W1] | 일부 `//outset` [F15] | 됨 [A32] | 됨 · CMD-SELECTION-11, `/bp selection refine shrink` |  |
| 노이즈로 일그러뜨리기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A32] | 됨 · `/bp selection refine distort` |  |
| 부드럽게 하기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A32] | 됨 · `/bp selection refine smooth` |  |
| 감싸는 상자로 바꾸기 | 됨 [S3] | 확인 못 함 | 됨 [A32] | 됨 · `/bp selection refine box` | WorldEdit는 선택 종류를 `cuboid`로 바꾸면 감싸는 상자가 됩니다 |
| 볼록 껍질로 바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A32] | 됨 · `/bp selection refine convex` |  |
| 선택끼리 더하기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [G-tools] | 됨 · CMD-SELECTION-12 |  |
| 선택끼리 빼기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [G-tools] | 됨 · CMD-SELECTION-12 |  |
| 겹친 곳만 남기기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [G-tools] | 됨 · CMD-SELECTION-12 |  |
| 기즈모로 선택 크기 바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A35] | 됨 · GUI-04 |  |
| 선택 해제 | 됨 `//desel` [W1] | 됨 `//desel` [F15] | 됨 [A32] | 됨 · SELG-CLEAR-01 |  |
| 선택에 이름 붙여 저장·불러오기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@5.1.0] | 됨 · CMD-SELECTION-12, `/bp selection region save` |  |
| 다시 접속해도 선택 유지 | 일부 [W17] | 됨 [F@2.9.2] | 일부 [A@5.1.0] | 됨 · SELG-STORE-01 | WorldEdit는 나간 뒤 10분까지. Axiom은 직접 저장하고 불러올 때 |
| 선택 변경을 되돌리기 | 안 됨 [W14] | 안 됨 [F15] | 일부 [G-hist] | 됨 · CMD-HISTORY-02 | Axiom은 선택을 지우면 선택 기록도 사라집니다 |

### 3.3 선택: 알아보기

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 크기·모서리·칸 수 | 됨 `//size` [W1] | 됨 `//size` [F15] | 됨 [A15] | 됨 · SELG-INFO-01 |  |
| 맞는 블록 세기 | 됨 `//count` [W1] | 됨 `//count` [F15] | 됨 [A31] | 됨 · CMD-SELECTION-COUNT-01 |  |
| 종류별 분포 | 됨 `//distr` [W1] | 됨 `//distr` [F15] | 됨 [A31] | 됨 · CMD-SELECTION-COUNT-01 |  |
| 상태까지 나눈 분포 | 됨 [W1] | 됨 `//distr` [F15] | 안 됨 [G-sel] | 됨 · `/bp selection distribution` |  |
| 클립보드 분포 | 됨 [W1] | 됨 `//distr` [F15] | 안 됨 [G-paste] | 됨 · `/bp selection distribution` |  |
| 마스크를 건 분포 | 됨 [W1] | 안 됨 [F15] | 안 됨 [G-sel] | 안 됨 · 코드에서 못 찾음 | WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 포함된 청크 목록 | 됨 [W1] | 됨 `/listchunks` [F15] | 안 됨 [G-menu] | 됨 · `/bp selection chunks` |  |
| 블록 데이터(NBT) 보기 | 됨 [S4] | 됨 `//nbtinfo` [F15] | 확인 못 함 | 됨 · GUI-16 |  |
| 두 점 사이 거리 재기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A95] | 됨 · 코드만: `RulerLabelRenderer` | BuildPali는 코드로만 확인 |
| 맨해튼 거리·각도 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A95] | 안 됨 · `RulerLabelRenderer`에 없음 | BuildPali 자는 두 점의 축별 차이와 블록 수만 보여 줍니다 |
| 점 여러 개로 이어 재기·나누기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A95] | 안 됨 · `RulerLabelRenderer`에 없음 |  |
| 원을 그려 재기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A95] | 안 됨 · `RulerLabelRenderer`에 없음 |  |
| 걸어 다닐 수 있는지 검사 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-SELECTION-CHECK-01 |  |
| 물이 새는지 검사 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@6.0.0] | 됨 · CMD-SELECTION-CHECK-02 | Axiom은 채우기 도구의 옵션 |
| 떨어질 블록 검사 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-SELECTION-CHECK-03 |  |

### 3.4 영역 편집: 채우기와 바꾸기

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 채우기 | 됨 `//set` [W1] | 됨 `//set` [F15] | 됨 [A31] | 됨 · CMD-EDIT-01 |  |
| 비우기 | 됨 `//set` [W1] | 됨 `//air` [F15] | 됨 [A28] | 됨 · CMD-EDIT-07 |  |
| 옆면 네 곳만 | 됨 `//walls` [W1] | 됨 `//walls` [F15] | 됨 [A31] | 됨 · CMD-EDIT-08 |  |
| 여섯 면 | 됨 `//faces` [W1] | 됨 `//faces` [F15] | 됨 [A31] | 됨 · CMD-EDIT-08 |  |
| 맨 위만 / 맨 아래만 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A31] | 안 됨 · 명령 목록에 없음 |  |
| 가운데 블록 | 됨 `//center` [W1] | 됨 `//center` [F15] | 확인 못 함 | 됨 · CMD-EDIT-09 |  |
| 가장 가까운 블록으로 채우기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A31] | 안 됨 · 명령 목록에 없음 |  |
| 노이즈로 채우기 | 일부 [W22] | 됨 `#simplex` [F17] | 됨 [A@6.0.0] | 됨 · CMD-PAT-20 |  |
| 블록 바꾸기 | 됨 `//replace` [W1] | 됨 `//replace` [F15] | 됨 [A31] | 됨 · CMD-EDIT-03 |  |
| 상태를 지키며 종류만 바꾸기 | 됨 [W16] | 됨 `#typeswap` [F17] | 됨 [A31] | 됨 · CMD-EDIT-27 |  |
| 재질 계열 통째로 바꾸기(계단·반 블록 함께) | 안 됨 [S5] | 됨 `#typeswap` [F17] | 됨 [A31] | 됨 · CMD-EDIT-27 |  |
| 같은 재질에서 모양만 바꾸기 | 안 됨 [S5] | 확인 못 함 | 확인 못 함 | 됨 · CMD-EDIT-29 |  |
| 두 블록 맞바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-win] | 됨 · CMD-EDIT-26 |  |
| 여러 쌍을 한 번에 바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@6.0.0] | 됨 · `/bp edit replace pairs` |  |
| 위에 한 겹 얹기 | 됨 `//overlay` [W1] | 됨 `//overlay` [F15] | 확인 못 함 | 됨 · CMD-EDIT-04 |  |
| 기둥의 맨 위 블록을 바꾸기 | 일부 [W15] | 됨 `//lay` [F15] | 확인 못 함 | 됨 · CMD-EDIT-06 | WorldEdit는 위가 공기인 블록을 고르므로 굴 바닥도 함께 바뀝니다 |
| 윗면부터 여러 칸 깊이로 바꾸기 | 일부 [W15] | 확인 못 함 | 확인 못 함 | 됨 · CMD-EDIT-06 | WorldEdit는 식으로 |
| 자연화(풀·흙·돌) | 됨 `//naturalize` [W1] | 됨 `//naturalize` [F15] | 안 됨 [G-menu] | 일부 · CMD-EDIT-05 | 결과가 다릅니다. WorldEdit는 흙 3칸 아래를 돌로 바꾸고, BuildPali는 풀과 흙 2칸까지만 바꿉니다 |
| 속 비우기 | 됨 `//hollow` [W1] | 됨 `//hollow` [F15] | 됨 [A31] | 됨 · CMD-EDIT-11 |  |
| 비운 속을 다른 블록으로 | 됨 [W1] | 됨 `//hollow` [F15] | 안 됨 [G-menu] | 안 됨 · 명령 목록에 없음 | 비운 뒤 채워야 합니다 |
| 물체 안 빈 곳 메우기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A31] | 안 됨 · 명령 목록에 없음 |  |
| 닿을 수 없는 빈 곳 메우기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@5.1.0] | 안 됨 · 명령 목록에 없음 |  |
| 꼭짓점을 잇는 직선 | 됨 `//line` [W1] | 됨 `//line` [F15] | 됨 [A61] | 됨 · CMD-EDIT-10 |  |
| 직선 굵기 | 됨 [W1] | 됨 `//line` [F15] | 됨 [A61] | 됨 · CMD-GEN-CURVE-01 | `generate path line`의 두께 |
| 속 빈 관 모양 선 | 됨 `//line` [W1] | 됨 `//line` [F15] | 안 됨 [G-tools] | 확인 못 함 |  |

### 3.5 영역 편집: 옮기기와 모양

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 옮기기 | 됨 `//move` [W1] | 됨 `//move` [F15] | 됨 [A9] | 됨 · CMD-EDIT-12 |  |
| 옮긴 자리에 남길 블록 정하기 | 됨 [W1] | 됨 `//move` [F15] | 안 됨 [G-paste] | 안 됨 · CMD-EDIT-12 | 원래 자리는 늘 비웁니다 |
| 이어 붙여 반복하기 | 됨 `//stack` [W1] | 됨 `//stack` [F15] | 됨 [A12] | 됨 · CMD-EDIT-13 |  |
| 간격을 블록 수로 정해 반복하기 | 됨 [W1] | 됨 `//stack` [F15] | 확인 못 함 | 일부 · CMD-OPT-05 | `edit clone`에 `for=`를 붙입니다 |
| 원본을 두고 복제 | 일부 `//stack` [W1] | 일부 `//stack` [F15] | 됨 [A35] | 됨 · CMD-EDIT-14 |  |
| 대각선·임의 간격(x,y,z)으로 옮기기·쌓기 | 됨 [W1] | 안 됨 [F15] | 됨 [A12] | 안 됨 · CMD-DIR-02 | 기즈모로는 세 축을 차례로 옮길 수 있습니다 |
| 옮길 때 공기 빼기 | 됨 [W1] | 됨 `//move` [F15] | 됨 [A34] | 됨 · CMD-EDIT-15 |  |
| 옮길 때 엔티티도 | 됨 [W1] | 됨 `//move` [F15] | 됨 [A9] | 됨 · CMD-EDIT-ENT-01 |  |
| 옮길 때 바이옴도 | 됨 [W1] | 됨 `//move` [F15] | 안 됨 [G-paste] | 안 됨 · 명령 목록에 없음 |  |
| 옮길 때 마스크로 고르기 | 됨 [W1] | 됨 `//move` [F15] | 확인 못 함 | 일부 · CMD-EDIT-02 | `mask=`는 바뀔 자리의 조건입니다. 뜻이 다릅니다 |
| 선택도 함께 옮기기 | 됨 [W1] | 됨 `//move` [F15] | 됨 [A34] | 됨 · CMD-EDIT-15 |  |
| 사이를 끌어 늘이기(스미어) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A11] | 일부 · CMD-EDIT-16 | 면 돌출로 비슷하게만 됩니다 |
| 면 밀어내기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A76] | 됨 · CMD-EDIT-16, GUI-03 |  |
| 면 깎아 들어가기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A7] | 됨 · CMD-EDIT-16 |  |
| 한 겹 면을 복제하지 않고 밀기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A76] | 확인 못 함 |  |
| 제자리 회전(90도) | 일부 `//rotate` [W1] | 일부 `//rotate` [F15] | 됨 [A9] | 됨 · CMD-EDIT-17 | WorldEdit는 잘라서 돌려 붙입니다 |
| 제자리 회전(임의 각도) | 일부 [W1] | 일부 `//rotate` [F15] | 됨 [A34] | 됨 · CMD-EDIT-17 |  |
| 제자리 뒤집기 | 일부 `//flip` [W1] | 일부 `//flip` [F15] | 됨 [A9] | 됨 · CMD-EDIT-17 |  |
| 세로축 둘레로 돌려 붙이기(회전 복사) | 됨 `//revolve` [W1] | 안 됨 [F15] | 됨 [A78] | 됨 · 코드만: `RevolveMath` | `edit revolve 6`은 서 있는 자리 둘레로. WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 축 둘레로 이어서 늘이기(회전체) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A78] | 됨 · 코드만: `RevolveMath` | `edit revolve full` |
| 비틀기 | 일부 `//deform` [W1] | 일부 `//deform` [F15] | 됨 [A78] | 일부 · CMD-EDIT-28 | 수식 변형으로는 됩니다 |
| 일정 간격으로 여러 벌 복사 | 됨 `//stack` [W1] | 됨 `//stack` [F15] | 됨 [A78] | 됨 · CMD-OPT-05 | `for=`로 간격을 정합니다 |
| 수식으로 변형 | 됨 `//deform` [W1] | 됨 `//deform` [F15] | 일부 [A87] | 됨 · CMD-EDIT-28 |  |
| 수식 변형이 클립보드에서 읽기 | 됨 [W1] | 안 됨 [F15] | 확인 못 함 | 안 됨 · 명령 목록에 없음 | WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 수식의 원점 고르기(월드·배치·중심) | 됨 [W1] | 됨 `//deform` [F15] | 확인 못 함 | 일부 · 코드만: `DeformSelectionCommand` | `origin=true`와 `raw=true`가 있습니다. 기준 하나하나의 뜻은 비교하지 않았습니다 |
| 깨뜨리기(조각 틈) | 안 됨 [W1] | 됨 `/brush shatter` [F15] | 됨 [A80] | 됨 · `/bp edit shatter` |  |
| 노이즈로 일그러뜨리기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A75] | 됨 · `/bp edit distort` |  |
| 움직이며 다시 짓는 연출 | 안 됨 [W1] | 일부 [F12] | 됨 [A@2.8.1] | 됨 · GS-AREA-04 | FAWE는 블록 놓기를 늦추는 설정 |

### 3.6 영역 편집: 지형과 자연

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 다듬기 | 됨 `//smooth` [W1] | 됨 `//smooth` [F15] | 됨 [A81] | 됨 · CMD-EDIT-20 |  |
| 다듬기에 쓸 블록 고르기 | 됨 [W1] | 됨 `//smooth` [F15] | 됨 [A47] | 일부 · CMD-EDIT-02 | `mask=`는 바뀔 칸만 제한합니다 |
| 다듬어도 블록 수 지키기 | 안 됨 [W1] | 확인 못 함 | 됨 [A81] | 됨 · BRG-SMOOTH-02 |  |
| 굴·돌출부도 3차원으로 다듬기 | 안 됨 [W24] | 확인 못 함 | 확인 못 함 | 됨 · BRG-SMOOTH-04 | WorldEdit는 높이맵으로 다듬습니다 |
| 눈 층 고르기 | 됨 `//snowsmooth` [W1] | 됨 `//snowsmooth` [F15] | 됨 [A31] | 됨 · CMD-EDIT-21 |  |
| 눈 아래 눈 블록 층 수 | 됨 [W1] | 됨 `//snowsmooth` [F15] | 확인 못 함 | 일부 · CMD-EDIT-21 | 최대 쌓임 수만 정합니다 |
| 땅 전체 올리기·내리기 | 일부 `/brush raise` [W1] | 일부 [F15] | 됨 [A71] | 됨 · CMD-EDIT-RAISE-01 |  |
| 올릴 때 가장자리 경사 주기 | 안 됨 [W1] | 확인 못 함 | 됨 [A71] | 됨 · CMD-EDIT-RAISE-01 |  |
| 선택을 한 높이로 고르기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A71] | 됨 · `/bp edit flatten` |  |
| 두 점 사이 비탈 만들기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A73] | 됨 · CMD-GEN-SLOPE-01 |  |
| 원뿔꼴 비탈 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A73] | 안 됨 · 명령 목록에 없음 |  |
| 침식 / 팽창 | 됨 `/brush erode` [W1] | 됨 `/brush erode` [F15] | 됨 [A59] | 됨 · CMD-EDIT-TERRAIN-01 |  |
| 노이즈로 땅 올리고 내리기 | 일부 [W22] | 일부 `//deform` [F15] | 일부 [A75] | 됨 · CMD-EDIT-NOISE-01 |  |
| 떠 있는 블록 떨어뜨리기 | 일부 `/brush gravity` [W1] | 됨 `//fall` [F15] | 됨 [A31] | 됨 · CMD-EDIT-22 |  |
| 처음 지형으로 되돌리기 | 됨 `//regen` [W1] | 됨 `//regen` [F15] | 안 됨 [A31] | 됨 · CMD-EDIT-25 |  |
| 다른 시드로 다시 만들기 | 됨 [W1] | 됨 `//regen` [F15] | 안 됨 [A31] | 안 됨 · CMD-EDIT-25 |  |
| 바이옴도 다시 만들기 | 됨 [W1] | 됨 `//regen` [F15] | 안 됨 [A31] | 안 됨 · 코드에서 못 찾음 |  |
| 바이옴을 정해 다시 만들기 | 안 됨 `//regen` [W1] | 됨 [F15] | 안 됨 [A31] | 안 됨 · 명령 목록에 없음 |  |
| 다시 만든 것을 클립보드로 | 됨 [W1] | 안 됨 [F15] | 안 됨 [A31] | 안 됨 · 명령 목록에 없음 | WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 숲 만들기 | 됨 `//forest` [W1] | 됨 `//forest` [F15] | 일부 [A65] | 됨 · CMD-EDIT-19 |  |
| 꽃·풀 심기 | 됨 `//flora` [W1] | 됨 `//flora` [F15] | 일부 [A87] | 됨 · CMD-EDIT-19 |  |
| 눈 덮기·녹이기·잔디로 | 됨 `/thaw` [W1] | 됨 `/thaw` [F15] | 일부 [A31] | 됨 · CMD-EDIT-18 |  |
| 눈을 여러 층 쌓기 | 됨 [W1] | 됨 `/snow` [F15] | 됨 [A31] | 안 됨 · CMD-EDIT-18 | 한 겹만 |
| 호박밭 | 됨 `/pumpkins` [W1] | 됨 `/pumpkins` [F15] | 안 됨 [G-menu] | 됨 · CMD-NEAR-07 |  |
| 광맥 한 종류 넣기 | 안 됨 [W1] | 됨 `//ore` [F15] | 안 됨 [G-menu] | 됨 · CMD-EDIT-ORE-01 |  |
| 광석 모두 넣기 | 안 됨 [W1] | 됨 `//ores` [F15] | 안 됨 [G-menu] | 됨 · CMD-EDIT-ORES-01 |  |
| 광석 높이·희귀도 하나하나 정하기 | 안 됨 [W1] | 됨 [F15] | 안 됨 [G-menu] | 안 됨 · CMD-EDIT-ORE-01 |  |
| 동굴 | 안 됨 [W1] | 됨 `//caves` [F15] | 됨 [A87] | 됨 · CMD-EDIT-CAVES-01 |  |
| 동굴 크기·높이·덩어리 정하기 | 안 됨 [W1] | 됨 [F15] | 안 됨 [G-menu] | 안 됨 · CMD-EDIT-CAVES-01 | 밀도와 시드만 |
| 음영에 맞춰 다시 칠하기 | 안 됨 [W1] | 일부 `#anglecolor` [F17] | 됨 [A31] | 일부 · `/bp edit autoshade` | Axiom은 해 각도, 주변 가림, 빛 반사, 디더까지 있습니다. BuildPali는 빛 방향 하나와 팔레트입니다 |
| 색 공간에 블록 늘어놓기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A31] | 안 됨 · 명령 목록에 없음 |  |

### 3.7 물과 업데이트

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 물 빼기 | 됨 `//drain` [W1] | 됨 `//drain` [F15] | 됨 [A31] | 됨 · CMD-NEAR-01 |  |
| 물에 잠긴 블록의 물 빼기 | 됨 [W1] | 됨 `//drain` [F15] | 됨 [A31] | 일부 · 코드만: `FluidBrush` | 화면의 액체 브러시로만 |
| 물풀까지 빼기 | 안 됨 `//drain` [W1] | 됨 [F15] | 됨 [G-run] | 안 됨 · 코드에서 못 찾음 |  |
| 영역을 물로 채우고 잠기게 하기 | 일부 [W16] | 일부 `//set` [F15] | 됨 [A31] | 일부 · 코드만: `FluidBrush` | 브러시로만 |
| 흐르는 물·용암 멈추기 | 됨 `/fixwater` [W1] | 됨 `/fixwater` [F15] | 확인 못 함 | 됨 · CMD-NEAR-01 |  |
| 물 흐름 붓(길이·품질) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A69] | 일부 · 코드만: `FluidBrush` | 공 모양으로 채우고 빼기만 |
| 물을 부어 채우기 | 일부 `//fillr` [W1] | 일부 `//fillr` [F15] | 됨 [A68] | 일부 · CMD-NEAR-02 |  |
| 불 끄기 | 됨 `/extinguish` [W1] | 됨 `/extinguish` [F15] | 안 됨 [G-tools] | 됨 · CMD-NEAR-04 |  |
| 구멍 메우기(아래로) | 됨 `//fill` [W1] | 됨 `//fill` [F15] | 됨 [A68] | 됨 · CMD-NEAR-02 |  |
| 다른 방향으로 메우기 | 안 됨 `//fill` [W1] | 됨 [F15] | 됨 [A68] | 안 됨 · CMD-NEAR-02 |  |
| 이어진 구멍 메우기 | 됨 `//fillr` [W1] | 됨 `//fillr` [F15] | 됨 [A68] | 됨 · CMD-NEAR-02 |  |
| 연결 모양 고치기 | 됨 `//update` [W1] | 됨 `//fixblocks` [F15] | 됨 [A31] | 됨 · CMD-EDIT-23 |  |
| 업데이트 종류를 골라 적용 | 됨 `//update` [W1] | 안 됨 [F15] | 일부 [A@5.4.1] | 일부 · CMD-EDIT-23 | 모양과 물리 두 가지 |
| 빛 다시 계산 | 됨 `//update` [W1] | 됨 `//fixlighting` [F15] | 됨 [A@5.4.1] | 됨 · CMD-EDIT-24 |  |
| 빛 값 직접 정하기(블록·하늘) | 안 됨 [W1] | 됨 `//setblocklight` [F15] | 안 됨 [G-menu] | 됨 · CMD-EDIT-24 |  |
| 빛 지우기 | 안 됨 [W1] | 됨 `//removelighting` [F15] | 안 됨 [G-menu] | 됨 · CMD-EDIT-24 |  |
| 목표 밝기에 맞춰 광원 놓기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-EDIT-LIGHT-PLACE-01 |  |
| 어두운 칸 찾기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-EDIT-LIGHT-DARK-01 |  |

### 3.8 생성: 도형

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 구 | 됨 [W1] | 됨 [F15] | 됨 [A64] | 됨 · CMD-SHAPE-01 |  |
| 반지름을 축마다 다르게(타원체) | 됨 [W1] | 됨 `//sphere` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-01 |  |
| 바닥을 놓는 자리까지 올리기 | 됨 [W1] | 됨 `//sphere` [F15] | 됨 [A64] | 일부 · CMD-SHAPE-03 | `at=`으로 높이를 직접 더합니다 |
| 원기둥 | 됨 [W1] | 됨 [F15] | 됨 [A64] | 됨 · CMD-SHAPE-01 |  |
| 타원기둥 | 됨 [W1] | 됨 `//cyl` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-06 |  |
| 관(벽 두께를 정한 원기둥) | 안 됨 `//hcyl` [W1] | 됨 [F15] | 됨 [A64] | 안 됨 · CMD-SHAPE-02 | 속 빈 원기둥은 한 겹입니다 |
| 원뿔 | 됨 `//cone` [W1] | 됨 `//cone` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-01 |  |
| 속 빈 원뿔의 두께 | 됨 [W1] | 됨 `//cone` [F15] | 확인 못 함 | 안 됨 · CMD-SHAPE-02 |  |
| 피라미드 | 됨 `//pyramid` [W1] | 됨 `//pyramid` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-01 |  |
| 피라미드 높이 따로 정하기 | 안 됨 `//pyramid` [W1] | 확인 못 함 | 됨 [A64] | 됨 · CMD-SHAPE-07 |  |
| 직육면체(크기로) | 일부 `//set` [W1] | 일부 `//set` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-01 |  |
| 도넛(토러스) | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-01 |  |
| 돔 | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A@5.1.0] | 됨 · CMD-SHAPE-01 |  |
| 원·원판 | 됨 `//cyl` [W1] | 됨 `/brush circle` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-01 |  |
| 덩어리(울퉁불퉁한 구) | 안 됨 [W1] | 됨 `//blob` [F15] | 됨 [A62] | 됨 · `/bp generate blob` |  |
| 팔면체 | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A64] | 안 됨 · 명령 목록에 없음 | 식으로는 됩니다 |
| 초구(모서리 둥근 상자) | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A64] | 안 됨 · 명령 목록에 없음 | 식으로는 됩니다 |
| 십이면체·이십면체 | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A64] | 안 됨 · 명령 목록에 없음 |  |
| 정다각형 | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A64] | 안 됨 · 명령 목록에 없음 |  |
| 초타원 | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A64] | 안 됨 · 명령 목록에 없음 |  |
| 나선 | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A64] | 안 됨 · 명령 목록에 없음 |  |
| 도형 자르기(반구 등) | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A@5.1.0] | 일부 · CMD-SHAPE-01 | 돔만 따로 있고, 나머지는 `mask=y(..)`로 자릅니다 |
| 가까운 도형끼리 녹아 붙기(메타볼) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A64] | 안 됨 · 명령 목록에 없음 |  |
| 속 빈 도형 | 됨 `//hsphere` [W1] | 됨 `//hsphere` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-02 |  |
| 좌표를 정해 놓기 | 일부 `/placement` [W1] | 안 됨 [F15] | 확인 못 함 | 됨 · CMD-SHAPE-03 |  |
| 도형 눕히기(방향) | 안 됨 `//cyl` [W1] | 안 됨 `//cyl` [F15] | 됨 [A64] | 됨 · CMD-SHAPE-05 |  |
| 도형을 아무 각도로 기울이기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A64] | 됨 · CMD-OBJECT-19 |  |
| 지름으로 크기 정하기(짝수 폭) | 안 됨 [W1] | 확인 못 함 | 됨 [A64] | 됨 · CMD-SHAPE-10 |  |
| 소수 크기 | 됨 [S6] | 확인 못 함 | 됨 [A@5.1.0] | 확인 못 함 |  |
| 이미 있는 블록 지키며 놓기 | 됨 `/gmask` [W1] | 됨 `//gmask` [F15] | 됨 [A64] | 됨 · `/bp mask set` |  |
| 놓은 뒤에도 고칠 수 있는 도형 | 안 됨 [W1] | 안 됨 [F15] | 확인 못 함 | 됨 · CMD-OBJECT-19 |  |
| 식으로 만들기 | 됨 `//generate` [W1] | 됨 `//generate` [F15] | 됨 [A87] | 됨 · CMD-EDIT-GENERATE-01 |  |
| 식 결과로 재료까지 고르기 | 됨 [W18] | 됨 `//generate` [F15] | 됨 [A87] | 안 됨 · CMD-EDIT-GENERATE-01 | 식은 놓을지 말지만 정합니다 |
| 식으로 바이옴 정하기 | 됨 `//generatebiome` [W1] | 됨 `//generatebiome` [F15] | 확인 못 함 | 안 됨 · 명령 목록에 없음 | 원 둘레와 선택 영역만 됩니다 |

### 3.9 생성: 선과 곡면

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 부드러운 곡선 | 됨 `//curve` [W1] | 됨 `//curve` [F15] | 됨 [A61] | 됨 · CMD-GEN-CURVE-01 |  |
| 현수선(늘어진 줄) | 안 됨 [W1] | 됨 `/brush catenary` [F15] | 됨 [A61] | 됨 · `/bp tool brush catenary` |  |
| 위로 휜 현수선 | 안 됨 [W1] | 확인 못 함 | 됨 [A61] | 안 됨 · `CatenaryBrush`에 없음 |  |
| 베지에 곡선 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A61] | 일부 · `/bp generate path surface` | 면에만 있습니다 |
| 고리로 닫기 | 일부 `//curve` [W1] | 일부 `//curve` [F15] | 됨 [A61] | 일부 · `/bp generate path point` | 첫 점을 한 번 더 더합니다 |
| 점마다 굵기 다르게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A61] | 일부 · CMD-GEN-CURVE-02 | 처음과 끝의 너비(`width=7..3`). 가운데 점은 정하지 못합니다 |
| 점마다 블록 다르게(사이는 섞음) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A61] | 일부 · CMD-GEN-CURVE-03 | `gradient(path,...)`가 길을 따라 고르게 섞습니다. 점마다 정하지는 못합니다 |
| 계단·반 블록으로 매끈하게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A61] | 됨 · CMD-GEN-CURVE-02 |  |
| 납작한 길 | 안 됨 [W1] | 확인 못 함 | 됨 [A61] | 됨 · CMD-GEN-CURVE-02 |  |
| 클립보드를 길 따라 놓기 | 안 됨 [W1] | 됨 `/brush sweep` [F15] | 됨 [A61] | 됨 · `/bp tool brush sweep` |  |
| 길을 땅까지 내리기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A61] | 됨 · CMD-GEN-CURVE-02 | `ground=true` |
| 점을 기즈모로 고치기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A61] | 확인 못 함 |  |
| 땅을 따라가는 선 | 안 됨 [W1] | 됨 `/brush surfacespline` [F15] | 확인 못 함 | 됨 · `/bp tool brush surfacespline` |  |
| 점들로 면 만들기: 평면 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A60] | 됨 · `/bp generate path surface` |  |
| 점들로 면 만들기: 매끈한 면 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A60] | 됨 · `/bp generate path surface` |  |
| 점들로 면 만들기: 베지에 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A60] | 됨 · `/bp generate path surface` |  |
| 점들로 면 만들기: 순서 없는 점 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A60] | 됨 · `/bp generate path surface` |  |
| 점들을 감싸는 볼록 덩어리 | 일부 [W25] | 일부 `//sel` [F15] | 됨 [A60] | 일부 · SELG-POLY-02 | 볼록 선택을 만든 뒤 채웁니다 |
| 삼각형 띠·부채꼴 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A60] | 안 됨 · 명령 목록에 없음 |  |
| 길에 가시 모양 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@5.0.0] | 일부 · `/bp near sculpt spike` | 길이 아니라 한 자리에 |

### 3.10 생성: 자연과 그림

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 바닐라 지형지물 | 됨 `//feature` [W1] | 됨 `//feature` [F15] | 안 됨 [G-menu] | 됨 · GEN-09 |  |
| 바닐라 구조물 | 됨 `//structure` [W1] | 됨 `//structure` [F15] | 안 됨 [G-menu] | 됨 · GEN-09 |  |
| 주변에 숲 | 됨 `/forestgen` [W1] | 됨 `/forestgen` [F15] | 안 됨 [G-menu] | 됨 · CMD-NEAR-07 |  |
| 모양 만든 나무 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-GEN-07 |  |
| 노이즈 지형 새로 만들기 | 일부 `//generate` [W1] | 일부 `//generate` [F15] | 됨 [A87] | 됨 · CMD-TERRAIN-02 |  |
| 높이맵 그림으로 땅 만들기 | 일부 `/brush heightmap` [W1] | 됨 `/brush height` [F15] | 됨 [A71] | 됨 · CMD-GEN-03 | WorldEdit는 브러시로만 |
| 그림을 블록으로 | 안 됨 [W1] | 됨 `//image` [F15] | 안 됨 [A29] | 됨 · CMD-GEN-09 |  |
| 그림을 주소(URL)에서 받기 | 안 됨 [W1] | 됨 [F15] | 됨 [A93] | 안 됨 · CMD-GEN-09 | Axiom은 주석 그림만 |
| 그림 디더 | 안 됨 [W1] | 일부 [F15] | 안 됨 [A29] | 됨 · CMD-GEN-10 |  |
| 그림에 쓸 블록 고르기 | 안 됨 [W1] | 됨 `//gtexture` [F15] | 안 됨 [A29] | 됨 · CMD-GEN-11 |  |
| 지도 그림(평평·계단) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A29] | 됨 · CMD-GEN-12 |  |
| 글자: 내장 글꼴 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A66] | 됨 · GUI-10, `/bp generate text` |  |
| 글자: 글꼴 파일(TTF) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A66] | 일부 · 코드만: `BlockTextPlacer` | 코드에는 있고 명세 증거가 없습니다 |
| 글자: 계단·반 블록으로 매끈하게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A66] | 안 됨 · `BlockText`에 없음 |  |
| 미로 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-GEN-MAZE-01 |  |
| 미로: 여러 층·출구·난이도 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-GEN-MAZE-06, CMD-GEN-MAZE-11 |  |
| 작물·장식 꾸미기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A87] | 됨 · `/bp near dress crops` |  |

### 3.11 클립보드

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 복사 | 됨 `//copy` [W1] | 됨 `//copy` [F15] | 됨 [A35] | 됨 · CLG-COPY-01 |  |
| 엔티티 함께 | 됨 [W1] | 됨 `//copy` [F15] | 됨 [A35] | 됨 · CLG-COPY-04 |  |
| 바이옴 함께 | 됨 [W1] | 됨 `//copy` [F15] | 안 됨 [G-paste] | 안 됨 · 명령 목록에 없음 | 옵션을 거절합니다 |
| 마스크에 맞는 것만 복사 | 됨 [W1] | 됨 `//copy` [F15] | 안 됨 [G-paste] | 안 됨 · 명령 목록에 없음 | 마스크로 거른 선택을 복사하면 그 칸만 담깁니다 |
| 복사 기준점을 가운데 아래로 | 안 됨 `//copy` [W1] | 됨 [F15] | 확인 못 함 | 안 됨 · CMD-CLIP-01 | 늘 가장 작은 모서리 |
| 서 있는 자리를 기준점으로 | 됨 [W12] | 됨 `//copy` [F15] | 안 됨 [G-paste] | 됨 · CLG-PASTE-07 |  |
| 붙여넣을 때 읽는 복사 | 안 됨 [W1] | 됨 `//lazycopy` [F15] | 안 됨 [G-paste] | 됨 · CMD-CLIP-02 |  |
| 복사 없이 바로 옮겨 붙이기 | 안 됨 [W1] | 됨 `//place` [F15] | 됨 [A35] | 됨 · CMD-EDIT-14 |  |
| 잘라내기 | 됨 `//cut` [W1] | 됨 `//cut` [F15] | 됨 [A35] | 됨 · CLG-CUT-01 |  |
| 잘라낸 자리에 남길 블록 | 됨 [W1] | 됨 `//cut` [F15] | 안 됨 [G-paste] | 안 됨 · 명령 목록에 없음 |  |
| 붙여넣기 | 됨 `//paste` [W1] | 됨 `//paste` [F15] | 됨 [A38] | 됨 · CLG-PASTE-01 |  |
| 공기 빼고 붙여넣기 | 됨 [W1] | 됨 `//paste` [F15] | 됨 [A34] | 됨 · CLG-PASTE-02 |  |
| 구조물 공허 블록 포함 | 됨 [W1] | 확인 못 함 | 안 됨 [G-paste] | 안 됨 · 명령 목록에 없음 |  |
| 원래 자리에 붙여넣기 | 됨 [W1] | 됨 `//paste` [F15] | 확인 못 함 | 됨 · CMD-CLIP-05 |  |
| 붙인 자리를 선택 | 됨 [W1] | 됨 `//paste` [F15] | 됨 [A34] | 됨 · CMD-CLIP-05 |  |
| 붙이지 않고 선택만 | 됨 [W1] | 됨 `//paste` [F15] | 안 됨 [G-paste] | 안 됨 · 명령 목록에 없음 |  |
| 엔티티 붙여넣기 | 됨 [W1] | 됨 `//paste` [F15] | 됨 [A34] | 됨 · CLG-COPY-04 |  |
| 바이옴 붙여넣기 | 됨 [W1] | 됨 `//paste` [F15] | 안 됨 [G-paste] | 안 됨 · 명령 목록에 없음 |  |
| 붙일 때 원본 마스크 | 됨 [W1] | 됨 `//paste` [F15] | 안 됨 [G-paste] | 됨 · `/bp mask source` | `mask source`로 따로 겁니다 |
| 붙일 자리의 엔티티 지우기 | 안 됨 `//paste` [W1] | 됨 [F15] | 안 됨 [G-paste] | 안 됨 · 명령 목록에 없음 |  |
| 있던 블록 지키기 | 됨 `/gmask` [W1] | 됨 `//gmask` [F15] | 됨 [A34] | 됨 · `/bp mask set` |  |
| 겹치는 블록 합치기(반 블록 둘 등) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A34] | 안 됨 · 명령 목록에 없음 |  |
| 땅에 내려앉히기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A34] | 안 됨 · 명령 목록에 없음 |  |
| 놓기 전 블록 미리보기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A38] | 됨 · CLIP-07 |  |
| 미리보기를 기즈모로 맞추기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A34] | 확인 못 함 |  |
| 놓고 계속 들고 있기 | 됨 `//paste` [W1] | 됨 `//paste` [F15] | 됨 [A34] | 됨 · CLG-PASTE-01 |  |
| 90도 회전(세 축) | 됨 [W1] | 됨 `//rotate` [F15] | 됨 [A34] | 됨 · CLG-ROT-01 |  |
| 임의 각도 회전 | 일부 [W1] | 일부 `//rotate` [F15] | 됨 [A34] | 됨 · CLG-ROT-02 |  |
| 회전 방식: 칸 수가 그대로인 전단 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A34] | 됨 · CLG-ROT-02 |  |
| 회전 방식: RotSprite | 안 됨 [W1] | 안 됨 [F15] | 됨 [A34] | 안 됨 · 명령 목록에 없음 |  |
| 뒤집기 | 됨 `//flip` [W1] | 됨 `//flip` [F15] | 됨 [A34] | 됨 · CLG-FLIP-01 |  |
| 크기 바꾸기(배율) | 안 됨 [W1] | 일부 `#scale` [F20] | 됨 [A34] | 됨 · CLG-SCALE-01 |  |
| 매끈한 2배·3배(Scale2x·3x) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A34] | 안 됨 · 명령 목록에 없음 |  |
| 클립보드 비우기 | 됨 `/clearclipboard` [W1] | 됨 `/clearclipboard` [F15] | 됨 [A38] | 됨 · CLG-CLEAR-01 |  |
| 클립보드 기록 여러 칸 | 안 됨 [W1] | 일부 [F15] | 안 됨 [G-paste] | 됨 · CLG-HIST-02 |  |
| 클립보드 변환을 되돌리기 | 안 됨 [W14] | 확인 못 함 | 확인 못 함 | 됨 · CLG-HIST-01 |  |
| 클립보드 속 비우기·가운데 채우기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-paste] | 됨 · CLG-APPLY-01, CLG-APPLY-02 |  |
| 클립보드를 다른 사람에게 | 안 됨 [W1] | 안 됨 [F15] | 일부 [A4] | 됨 · `/bp clipboard share` |  |
| 재시작 뒤에도 클립보드 남기기 | 안 됨 [W17] | 됨 [F12] | 안 됨 [G-paste] | 안 됨 · CLG-OWN-01 |  |
| 다른 월드로 가져가기 | 일부 [W17] | 확인 못 함 | 일부 [G-paste] | 확인 못 함 |  |

### 3.12 설계도 파일

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 읽기: Sponge .schem | 됨 [W12] | 됨 [F10] | 됨 [A29] | 됨 · CMD-SCHEM-02 |  |
| 쓰기: Sponge .schem | 됨 `/schematic save` [W1] | 됨 `/schematic save` [F15] | 됨 [A29] | 됨 · CMD-SCHEM-04 |  |
| 읽기: 옛 .schematic | 됨 [S7] | 됨 [IF109] | 됨 [A29] | 됨 · SCH-03 |  |
| 읽기: Litematica .litematic | 안 됨 [IW1287] | 안 됨 [F@2.11.1] | 됨 [A@4.6.2] | 됨 · ADM-MOD-02 |  |
| 쓰기: Litematica .litematic | 안 됨 [IW1287] | 확인 못 함 | 확인 못 함 | 안 됨 · CMD-SCHEM-04 |  |
| 읽기: 바닐라 구조물 .nbt | 안 됨 [S7] | 확인 못 함 | 확인 못 함 | 됨 · CMD-SCHEM-01 |  |
| 쓰기: 바닐라 구조물 .nbt | 안 됨 [S7] | 됨 [F@2.11.0] | 됨 [A29] | 됨 · CMD-SCHEM-01 |  |
| Axiom 설계도 .bp | 안 됨 [S7] | 확인 못 함 | 됨 [A4] | 안 됨 · CMD-SCHEM-02 |  |
| 선택을 CSV로 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A29] | 안 됨 · 명령 목록에 없음 |  |
| 웹에서 볼 수 있는 3차원 파일(.html) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A29] | 됨 · 코드만: `Web3DViewerExporter` | 코드로만 확인 |
| 모델 파일(JSON) | 안 됨 [W1] | 안 됨 [F15] | 일부 [A@4.4.0] | 안 됨 · 명령 목록에 없음 | Axiom은 3.0에 넣었다가 4.4에서 뺐습니다 |
| 옛 버전용으로 내보내기 | 안 됨 [S7] | 확인 못 함 | 됨 [A29] | 안 됨 · 명령 목록에 없음 | 상업 라이선스 필요 |
| 저장·목록·지우기 | 됨 `/schematic list` [W1] | 됨 `/schematic list` [F15] | 됨 [A4] | 됨 · SCH-01 |  |
| 날짜순 정렬 | 됨 [W1] | 됨 `/schematic list` [F15] | 확인 못 함 | 안 됨 · 코드에서 못 찾음 |  |
| 이름으로 거르기·찾기 | 안 됨 [S8] | 됨 [F15] | 됨 [A4] | 됨 · SCH-05 |  |
| 폴더 | 됨 [W12] | 됨 `/schematic move` [F15] | 됨 [A4] | 됨 · `/bp schematic move` |  |
| 태그·작가 붙이기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A4] | 안 됨 · 코드에서 못 찾음 |  |
| 미리보기 그림 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A4] | 됨 · SCH-05 |  |
| 폴더째 불러와 무작위로 놓기 | 안 됨 [W1] | 됨 `/schematic loadall` [F15] | 됨 [A65] | 됨 · `/bp schematic loadall` |  |
| 불러올 때 무작위 회전 | 안 됨 [W1] | 됨 [F15] | 됨 [A65] | 안 됨 · 코드에서 못 찾음 |  |
| 인터넷으로 공유 | 됨 `/schematic share` [W1] | 됨 [F15] | 안 됨 [G-menu] | 안 됨 · FEATURES |  |
| 주소에서 바로 불러오기 | 안 됨 [W1] | 됨 [F15] | 안 됨 [G-menu] | 안 됨 · FEATURES |  |
| 글자 코드로 주고받기 | 안 됨 [W1] | 안 됨 [F15] | 확인 못 함 | 됨 · CMD-SCHEM-05 |  |
| 서버 공용 보관함 | 됨 `/schematic list` [W1] | 됨 [F15] | 됨 [A4] | 됨 · CMD-SCHEM-01 | 서버의 한 폴더를 함께 씁니다 |
| 사람마다 폴더 나누기 | 안 됨 [S8] | 됨 [F12] | 확인 못 함 | 안 됨 · 코드에서 못 찾음 |  |
| 필요한 재료 목록 | 안 됨 [W1] | 안 됨 [F15] | 일부 [G-sel] | 됨 · CMD-SCHEM-06 |  |
| 설계도대로 지었는지 검사 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-SCHEM-07 |  |
| 상자 내용·표지판 글 지키기 | 됨 [W16] | 됨 [F17] | 됨 [A@1.5.0] | 됨 · SCH-04 |  |

### 3.13 되돌리기와 기록

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 되돌리기·다시 하기 | 됨 `/undo` [W1] | 됨 `/undo` [F15] | 됨 [A28] | 됨 · CMD-HISTORY-01 |  |
| 여러 번 한 번에 | 됨 [W1] | 됨 `/undo` [F15] | 됨 [A39] | 됨 · CMD-HISTORY-02 |  |
| 다른 사람 편집 되돌리기 | 됨 [W1] | 됨 `//history rollback` [F15] | 안 됨 [G-hist] | 됨 · CMD-HISTORY-04 |  |
| 기본으로 기억하는 수 | 됨 [W14] | 확인 못 함 | 확인 못 함 | 됨 · CMD-HISTORY-15 | WorldEdit 15, BuildPali 20 |
| 재시작 뒤에도 기록 남기기 | 안 됨 [W17] | 됨 [F12] | 일부 [A39] | 됨 · ADM-CFG-06 | Axiom은 상업 라이선스에서만 |
| 기록 목록 보기 | 안 됨 [W1] | 됨 `//history list` [F15] | 됨 [A39] | 됨 · HIS-03 |  |
| 시간·반경으로 찾기 | 안 됨 [W1] | 됨 `//history find` [F15] | 안 됨 [G-menu] | 됨 · HIS-03 |  |
| 기록에서 눌러 그 시점으로 | 안 됨 [W1] | 확인 못 함 | 됨 [A39] | 됨 · HIS-03 |  |
| 한 편집의 블록 분포 | 안 됨 [W1] | 됨 `//history distr` [F15] | 일부 [A39] | 일부 · `/bp history distribution` |  |
| 사람·시간·반경으로 되돌리기 | 안 됨 [W1] | 됨 `//history rollback` [F15] | 안 됨 [G-menu] | 됨 · HIS-04 |  |
| 되돌린 것 다시 적용 | 안 됨 [W1] | 됨 `//history restore` [F15] | 안 됨 [G-menu] | 됨 · `/bp history rerun` |  |
| 되돌릴 때 뒤에 남이 바꾼 칸 남기기 | 안 됨 [S9] | 확인 못 함 | 안 됨 [G-hist] | 됨 · CMD-HISTORY-03 | WorldEdit는 지금 무엇이 있는지 보지 않고 예전 블록을 놓습니다 |
| 블록을 눌러 누가 바꿨는지 보기 | 안 됨 [W1] | 됨 `/tool inspect` [F15] | 안 됨 [G-menu] | 안 됨 · 명령 목록에 없음 | `history find`로 둘레를 찾습니다 |
| 기록 가져오기 | 안 됨 [W1] | 됨 `//history import` [F15] | 안 됨 [G-menu] | 안 됨 · FEATURES |  |
| 가지치기(되돌린 뒤 새 편집을 해도 옛 갈래 남김) | 안 됨 [S10] | 확인 못 함 | 안 됨 [G-hist] | 됨 · `/bp history branch list` |  |
| 여러 편집을 하나로 묶기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · `/bp history compound start` |  |
| 월드 백업에서 고른 곳만 되살리기 | 됨 [W26] | 됨 `/restore` [F15] | 안 됨 [G-menu] | 안 됨 · CMD-HISTORY-SNAPSHOT-01 | BuildPali 스냅샷은 미리 저장한 영역입니다 |
| 백업에서 바이옴·엔티티까지 | 안 됨 `/restore` [W1] | 됨 [F15] | 안 됨 [G-menu] | 안 됨 · 명령 목록에 없음 |  |
| 영역을 스냅샷으로 저장해 두기 | 안 됨 [W26] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-HISTORY-SNAPSHOT-01 |  |
| 진행 중인 편집 되돌리기 | 확인 못 함 | 확인 못 함 | 확인 못 함 | 됨 · NF-03 |  |
| 선택·클립보드·도구 기록 따로 되돌리기 | 안 됨 [W14] | 안 됨 [F15] | 안 됨 [G-hist] | 됨 · CMD-HISTORY-02 |  |

### 3.14 패턴(무엇을 놓을까)

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 블록과 상태 | 됨 [W16] | 됨 `//set` [F15] | 됨 [A37] | 됨 · CMD-PAT-01 |  |
| 블록에 NBT 붙이기 | 됨 [W16] | 됨 [F17] | 확인 못 함 | 됨 · CMD-PAT-16 |  |
| NBT 값 안에서 번호 매기기 | 안 됨 [S5] | 안 됨 [F17] | 확인 못 함 | 됨 · CMD-PAT-16 |  |
| NBT 값 안의 무작위 수(시드로 고정) | 안 됨 [S5] | 안 됨 [F17] | 확인 못 함 | 됨 · CMD-PAT-16 |  |
| 표지판 글 | 됨 [W16] | 확인 못 함 | 확인 못 함 | 됨 · CMD-PAT-18 |  |
| 머리 스킨을 이름으로 | 됨 [W16] | 확인 못 함 | 확인 못 함 | 일부 · CMD-PAT-16 | NBT로 직접 씁니다. `we_compat`의 `//set`은 `player_head\|이름`을 받습니다 |
| 스포너 몹 정하기 | 됨 [W16] | 됨 [F@2.12.3] | 확인 못 함 | 일부 · CMD-PAT-16 | NBT로 직접 씁니다 |
| 섞기(쉼표) | 됨 [W16] | 됨 `//set` [F15] | 됨 [A43] | 됨 · CMD-PAT-01 |  |
| 비율 섞기 | 됨 [W16] | 됨 `//set` [F15] | 일부 [G-tools] | 됨 · CMD-SEED-01 |  |
| 개수를 정확히 맞춘 섞기 | 안 됨 [S5] | 안 됨 [F17] | 안 됨 [G-tools] | 됨 · CMD-PAT-14 |  |
| 편집마다 하나만 골라 쓰기 | 안 됨 [S5] | 안 됨 [F17] | 안 됨 [G-tools] | 됨 · CMD-PAT-13 |  |
| 서로 떨어지게 흩기 | 안 됨 [S5] | 일부 `/brush scatter` [F15] | 됨 [A65] | 됨 · CMD-PAT-19 | Axiom은 설계도 찍기에서 |
| 손에 든 블록 | 됨 [W16] | 됨 [F17] | 됨 [A37] | 됨 · CMD-PAT-03 |  |
| 왼손 블록 | 됨 [W16] | 됨 [F17] | 안 됨 [G-tools] | 됨 · CMD-PAT-03 | `offhand()` |
| 핫바 칸 번호 | 안 됨 [F17] | 됨 [F17] | 안 됨 [G-tools] | 안 됨 · CMD-PAT-07 |  |
| 핫바 전체에서 무작위 | 안 됨 [F17] | 됨 `#hotbar` [F17] | 안 됨 [G-tools] | 됨 · CMD-SEED-01 |  |
| 첫째 모서리의 블록 | 됨 [W16] | 확인 못 함 | 안 됨 [G-tools] | 됨 · CMD-PAT-03 | `pos1()` |
| 태그 안에서 무작위 | 됨 [W16] | 됨 `//set` [F15] | 일부 [A43] | 됨 · MP-02 |  |
| 상태를 무작위로 | 됨 [W16] | 됨 `//set` [F15] | 안 됨 [G-tools] | 됨 · CMD-SEED-01 |  |
| 태그와 상태를 함께 무작위로 | 됨 [W16] | 확인 못 함 | 안 됨 [G-tools] | 됨 · 코드만: `PatternFunctions` | `anystate(#태그)` |
| 상태만 바꾸기 | 됨 [W16] | 됨 [IF501] | 확인 못 함 | 됨 · `/bp near state` |  |
| 종류만 바꾸기(상태 유지) | 됨 [W16] | 됨 `#typeswap` [F17] | 됨 [A86] | 됨 · CMD-EDIT-27 |  |
| 종류 이름을 정규식으로 바꾸기 | 안 됨 [F17] | 됨 [F17] | 안 됨 [G-tools] | 안 됨 · 명령 목록에 없음 |  |
| 있던 블록 그대로 | 일부 `#existing` [W15] | 됨 `#existing` [F17] | 됨 [A64] | 됨 · CMD-PAT-03 |  |
| 클립보드를 타일처럼 | 됨 [W16] | 됨 `#clipboard` [F17] | 됨 [A86] | 됨 · CMD-PAT-03 |  |
| 클립보드 타일 어긋내기 | 됨 [W16] | 됨 `#offset` [F17] | 확인 못 함 | 됨 · CMD-PAT-03 |  |
| 칸마다 클립보드 통째로 | 안 됨 [F17] | 됨 `#fullcopy` [F17] | 일부 [A65] | 안 됨 · FEATURES | 비슷한 일은 설계도 흩뿌리기 브러시로 |
| 바이옴을 패턴으로 | 안 됨 [F17] | 됨 `#biome` [F17] | 안 됨 [G-menu] | 됨 · CMD-PAT-03 |  |
| 마스크에 따라 다른 패턴 | 안 됨 [F17] | 됨 `#mask` [F17] | 됨 [A87] | 됨 · `/bp edit set`, 코드만: `PatternFunctions` |  |
| 같은 획에서 한 번만 바꾸기 | 안 됨 [F17] | 됨 `#buffer` [F17] | 확인 못 함 | 됨 · 코드만: `PatternFunctions` |  |
| 기둥마다 한 칸만 바꾸기 | 안 됨 [F17] | 됨 `#buffer2d` [F17] | 안 됨 [G-tools] | 됨 · 코드만: `PatternFunctions` |  |
| 다른 자리의 블록 가져오기 | 안 됨 [F17] | 됨 `#offset` [F17] | 일부 [A87] | 됨 · MP-04 |  |
| 둘레에서 무작위로 가져오기 | 안 됨 [F17] | 됨 `#spread` [F17] | 일부 [G-tools] | 됨 · MP-04 |  |
| 둘레의 단단한 블록만 가져오기 | 안 됨 [F17] | 됨 `#solidspread` [F17] | 확인 못 함 | 됨 · 코드만: `PatternFunctions` |  |
| 표면을 따라 번지게 | 안 됨 [F17] | 됨 `#surfacespread` [F17] | 확인 못 함 | 됨 · 코드만: `PatternFunctions` |  |
| 첫 클릭 자리에 맞추기 | 안 됨 [F17] | 됨 `#relative` [F17] | 됨 [A86] | 됨 · 코드만: `PatternFunctions` |  |
| 한 축 무시하기 | 안 됨 [F17] | 됨 `#!x` [F17] | 안 됨 [G-tools] | 됨 · 코드만: `PatternFunctions` |  |
| 차례대로 놓기 | 안 됨 [F17] | 됨 `#linear` [F17] | 안 됨 [G-tools] | 됨 · MP-04 |  |
| 좌표에 따라 되풀이(2차원·3차원) | 안 됨 [F17] | 됨 `#linear2d` [F17] | 일부 [G-tools] | 됨 · 코드만: `PatternFunctions` |  |
| 노이즈: 심플렉스 | 안 됨 [F17] | 됨 `#simplex` [F17] | 됨 [A85] | 됨 · CMD-PAT-20 |  |
| 노이즈: 펄린 | 안 됨 [F17] | 됨 `#perlin` [F17] | 안 됨 [G-tools] | 됨 · CMD-PAT-20 |  |
| 노이즈: 능선(ridged) | 안 됨 [F17] | 됨 `#rmf` [F17] | 안 됨 [G-tools] | 됨 · 코드만: `PatternFunctions` |  |
| 노이즈: 보로노이 | 안 됨 [F17] | 됨 `#voronoi` [F17] | 됨 [A85] | 됨 · 코드만: `PatternFunctions` |  |
| 노이즈: 월리·메타볼·흰 잡음 | 안 됨 [S5] | 안 됨 [F17] | 됨 [A85] | 안 됨 · `PatternFunctions`에 없음 |  |
| 노이즈: 겹 수·세기·찌그러뜨리기 | 안 됨 [S5] | 안 됨 [F17] | 됨 [A85] | 안 됨 · `NoiseFunctions`에 없음 | 여섯 겹으로 정해져 있습니다 |
| 노이즈: 축마다 다른 크기 | 안 됨 [S5] | 안 됨 [F17] | 됨 [A85] | 안 됨 · 코드에서 못 찾음 |  |
| 노이즈 시드 | 안 됨 [S5] | 안 됨 [F17] | 됨 [A85] | 됨 · CMD-PAT-20 |  |
| 색에 가까운 블록 | 안 됨 [F17] | 됨 `#color` [F17] | 됨 [A13] | 됨 · MP-05 |  |
| 평균 색으로 섞기 | 안 됨 [F17] | 됨 `#averagecolor` [F17] | 확인 못 함 | 됨 · 코드만: `PatternFunctions` |  |
| 진하게·흐리게·밝게·어둡게 | 안 됨 [F17] | 됨 `#lighten` [F17] | 확인 못 함 | 됨 · 코드만: `PatternFunctions` |  |
| 경사에 따라 어둡게 | 안 됨 [F17] | 됨 `#anglecolor` [F17] | 일부 [A31] | 됨 · 코드만: `PatternFunctions` |  |
| 색 계산에 쓸 블록 고르기 | 안 됨 [W1] | 됨 `//gtexture` [F15] | 됨 [A13] | 됨 · `/bp mask texture` |  |
| 두 블록 사이를 색으로 이어 주기 | 안 됨 [S5] | 일부 `#linear` [F17] | 됨 [A14] | 됨 · 코드만: `GradientLadder` |  |
| 그라데이션: 평면 | 안 됨 [S5] | 일부 `#linear` [F17] | 됨 [A83] | 됨 · MP-05 |  |
| 그라데이션: 구 | 안 됨 [S5] | 안 됨 [F17] | 됨 [A83] | 됨 · 코드만: `GradientPattern` |  |
| 그라데이션: 섞는 방식(디더) | 안 됨 [S5] | 안 됨 [F17] | 일부 [A83] | 됨 · CMD-PAT-21 |  |
| 그라데이션: 보간(딱 끊기·고르게·곡선) | 안 됨 [S5] | 안 됨 [F17] | 됨 [A83] | 됨 · 코드만: `GradientPattern` |  |
| 그라데이션: 양 끝 고정하고 여러 번 칠하기 | 안 됨 [S5] | 안 됨 [F17] | 됨 [A83] | 확인 못 함 |  |
| 높이마다 다른 패턴 | 일부 [W15] | 일부 `#mask` [F17] | 됨 [A47] | 됨 · CMD-PAT-09 |  |
| 경사·굴곡을 보고 자연스럽게 칠하기 | 안 됨 [S5] | 일부 `#angle` [F16] | 일부 [A87] | 됨 · CMD-PAT-10 |  |
| 살아남지 못할 블록 피하기(빈 곳 위 모래 등) | 안 됨 [S5] | 안 됨 [F17] | 안 됨 [G-tools] | 됨 · CMD-PAT-12 |  |
| 수식 패턴 | 안 됨 [S5] | 안 됨 [F17] | 됨 [A87] | 안 됨 · CMD-PAT-07 |  |
| 사용자가 만든 패턴 함수 | 안 됨 [S5] | 안 됨 [F17] | 됨 [A87] | 됨 · CMD-PAT-04 |  |
| 패턴을 이름으로 저장 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A43] | 됨 · GS-PRESET-14 |  |

### 3.15 마스크(어디를 바꿀까)

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 블록·상태 | 됨 [W15] | 됨 `//gmask` [F15] | 됨 [A47] | 됨 · CMD-MASK-02 |  |
| 태그 | 됨 [W15] | 됨 `//gmask` [F15] | 확인 못 함 | 됨 · CMD-MASK-02 |  |
| 상태만 보기(블록 상관없이) | 됨 [W15] | 됨 `//gmask` [F15] | 확인 못 함 | 됨 · CMD-MASK-02 |  |
| 또는 | 일부 [W15] | 됨 [F16] | 됨 [A47] | 됨 · CMD-MASK-02 | WorldEdit의 쉼표는 블록끼리만 |
| 그리고 | 됨 [W15] | 됨 [F16] | 됨 [A47] | 됨 · CMD-MASK-02 |  |
| 아님 | 됨 [W15] | 됨 [F16] | 됨 [A47] | 됨 · CMD-MASK-02 |  |
| 묶음 괄호 | 안 됨 [W15] | 일부 [F16] | 됨 [A47] | 됨 · CMD-MASK-02 |  |
| 공기가 아닌 블록 | 됨 `#existing` [W15] | 됨 `#existing` [F17] | 일부 [A47] | 됨 · CMD-MASK-04 |  |
| 단단한 블록 | 됨 `#solid` [W15] | 됨 `//gmask` [F15] | 됨 [A92] | 됨 · CMD-MASK-04 |  |
| 꽉 찬 블록 | 됨 `#fullcube` [W15] | 안 됨 [F16] | 안 됨 [G-mask] | 됨 · 코드만: `MaskFunctions` | `fullcube()`. WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 공기·액체 | 일부 [W15] | 됨 `#liquid` [F16] | 확인 못 함 | 됨 · CMD-MASK-04 |  |
| 광석·통나무·잎·자연 블록 묶음 | 일부 `##<tag>` [W15] | 일부 [F16] | 안 됨 [G-mask] | 됨 · CMD-MASK-04 |  |
| 핫바에 있는 블록 | 안 됨 [W15] | 됨 `#hotbar` [F16] | 안 됨 [G-mask] | 됨 · CMD-MASK-04 |  |
| 블록 이름 정규식 | 안 됨 [W15] | 됨 [F16] | 안 됨 [G-mask] | 됨 · CMD-MASK-06 |  |
| 위·아래 블록 조건 | 됨 [W15] | 됨 `//gmask` [F15] | 됨 [A47] | 됨 · CMD-MASK-04 |  |
| 임의로 떨어진 칸 조건 | 일부 [W15] | 됨 `#offset` [F16] | 됨 [A47] | 됨 · CMD-MASK-04 |  |
| 맞닿은 블록 조건(여섯 면) | 됨 [W15] | 됨 [F16] | 됨 [A47] | 됨 · CMD-MASK-07 | WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 옆 네 면만 | 안 됨 [W15] | 됨 [F16] | 됨 [A47] | 됨 · CMD-MASK-07 |  |
| 맞닿은 개수 범위 | 안 됨 [W15] | 됨 [F16] | 확인 못 함 | 됨 · CMD-MASK-07 |  |
| 꼭짓점까지 둘레 전체 | 안 됨 [W15] | 확인 못 함 | 확인 못 함 | 됨 · CMD-MASK-07 |  |
| 반경 안에 있는 블록 조건 | 안 됨 [W15] | 안 됨 [F16] | 됨 [A47] | 됨 · CMD-MASK-04 |  |
| 벽(옆이 트인 블록) | 안 됨 [W15] | 됨 `#wall` [F16] | 일부 [A47] | 됨 · CMD-MASK-04 |  |
| 드러난 표면 | 됨 [W15] | 됨 `//gmask` [F15] | 됨 [A47] | 됨 · CMD-MASK-04 |  |
| 땅속 | 일부 [W15] | 일부 [F16] | 일부 [A47] | 됨 · CMD-MASK-04 |  |
| 하늘이 보이는 칸 | 안 됨 [W15] | 안 됨 [F16] | 됨 [A47] | 됨 · 코드만: `MaskFunctions` |  |
| 밝기 | 안 됨 [W15] | 안 됨 [F16] | 안 됨 [G-mask] | 됨 · 코드만: `BrightnessMask` |  |
| 높이 | 됨 [W15] | 됨 `//gmask` [F15] | 됨 [A47] | 됨 · CMD-MASK-03 |  |
| 수식 | 됨 [W15] | 됨 `//gmask` [F15] | 됨 [A47] | 됨 · CMD-MASK-03 |  |
| 선택 안 | 됨 `#region` [W15] | 됨 `#region` [F18] | 됨 [A47] | 됨 · CMD-MASK-04 |  |
| 지금 선택을 따라 바뀌는 조건 | 됨 `#dregion` [W15] | 확인 못 함 | 됨 [A47] | 됨 · 코드만: `WorldEditMasks` | `region()` |
| 클립보드와 같은 블록 | 됨 [W15] | 안 됨 [F16] | 안 됨 [G-mask] | 안 됨 · `MaskFunctions`에 없음 | WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 바이옴 | 됨 [W15] | 됨 `$desert` [F16] | 됨 [G-mask] | 됨 · CMD-MASK-04 |  |
| 확률 | 됨 [W15] | 됨 `//gmask` [F15] | 확인 못 함 | 됨 · CMD-SEED-04 |  |
| 노이즈 | 일부 [W22] | 됨 `#simplex` [F16] | 확인 못 함 | 됨 · CMD-MASK-04 |  |
| 경사 | 안 됨 [W15] | 됨 `#angle` [F16] | 됨 [A47] | 됨 · MP-03 |  |
| 표면이 향한 각도 | 안 됨 [W15] | 됨 `#surfaceangle` [F16] | 됨 [G-mask] | 됨 · 코드만: `MaskFunctions` |  |
| 경사가 바뀌는 정도 | 안 됨 [W15] | 됨 `#roc` [F16] | 안 됨 [G-mask] | 됨 · 코드만: `MaskFunctions` |  |
| 봉우리·골짜기 | 안 됨 [W15] | 됨 `#extrema` [F16] | 안 됨 [G-mask] | 됨 · 코드만: `MaskFunctions` |  |
| 첫 블록과 같은 축 | 안 됨 [W15] | 됨 `#xaxis` [F16] | 안 됨 [G-mask] | 됨 · MP-03 |  |
| 첫 블록에서 거리 범위 | 안 됨 [W15] | 됨 [F16] | 안 됨 [G-mask] | 됨 · CMD-MASK-04 |  |
| 늘 참·늘 거짓 | 안 됨 [W15] | 됨 `#true` [F16] | 안 됨 [G-mask] | 됨 · CMD-MASK-04 |  |
| 모든 편집에 거는 마스크 | 됨 `/gmask` [W1] | 됨 `//gmask` [F15] | 됨 [A47] | 됨 · CMD-MASK-01 |  |
| 놓을 블록을 보는 마스크 | 안 됨 [W1] | 됨 [F16] | 안 됨 [G-mask] | 됨 · `/bp mask source` |  |
| 브러시마다 다른 마스크 | 됨 [W1] | 됨 `/mask` [F14] | 됨 [A36] | 됨 · `/bp tool mask` |  |
| 조건을 단추로 조립하는 창 | 안 됨 [W15] | 안 됨 [F16] | 됨 [A47] | 됨 · GS-MASK-02 |  |
| 마스크를 이름으로 저장 | 안 됨 [W15] | 안 됨 [F16] | 됨 [A36] | 됨 · GS-PRESET-14 |  |
| 스크립트 마스크(반복문·변수) | 안 됨 [W15] | 안 됨 [F16] | 됨 [A47] | 안 됨 · CMD-TEMPLATE-04 |  |

### 3.16 변환(놓일 자리를 바꾸기)

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 모든 편집에 거는 변환 | 안 됨 [W1] | 됨 `//gtransform` [F20] | 안 됨 [G-tools] | 됨 · `/bp mask transform` |  |
| 브러시에 거는 변환 | 안 됨 [W1] | 됨 `/transform` [F20] | 안 됨 [G-tools] | 됨 · `/bp tool transform` |  |
| 일정하게 밀기 | 안 됨 [W1] | 됨 `#offset` [F20] | 안 됨 [G-tools] | 됨 · 코드만: `BrushTransform` |  |
| 무작위로 밀기 | 안 됨 [W1] | 됨 `#spread` [F20] | 안 됨 [G-tools] | 됨 · 코드만: `BrushTransform` |  |
| 회전 | 안 됨 [W1] | 됨 `#rotate` [F20] | 안 됨 [G-tools] | 됨 · 코드만: `BrushTransform` |  |
| 회전: 세 축 | 안 됨 [W1] | 됨 `#rotate[x]` [F20] | 안 됨 [G-tools] | 안 됨 · `BrushTransform`에 없음 | 세로축만 |
| 크기 | 안 됨 `/size` [W1] | 됨 `/size` [F20] | 안 됨 [G-tools] | 됨 · 코드만: `BrushTransform` |  |
| 패턴으로 덮어쓰기 | 안 됨 [W1] | 됨 `#pattern` [F20] | 안 됨 [G-tools] | 안 됨 · `BrushTransform`에 없음 |  |
| 여러 변환 중 무작위·차례대로 | 안 됨 [W1] | 됨 `#linear` [F20] | 안 됨 [G-tools] | 안 됨 · `BrushTransform`에 없음 |  |
| 여러 변환 이어 쓰기 | 안 됨 [W1] | 됨 [F20] | 안 됨 [G-tools] | 됨 · 코드만: `BrushTransform` |  |

### 3.17 브러시: 놓기

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 구 | 됨 [W1] | 됨 [F15] | 됨 [A57] | 됨 · BRG-SPH-01 |  |
| 떨어지는 구 | 안 됨 `/brush sphere` [W1] | 됨 [F15] | 안 됨 [G-tools] | 안 됨 · 명령 목록에 없음 |  |
| 원기둥 | 됨 [W1] | 됨 [F15] | 됨 [A@2.0.0] | 됨 · BRG-CYL-01 |  |
| 원 | 일부 `/brush cylinder` [W1] | 됨 `/brush circle` [F15] | 일부 [A57] | 됨 · `/bp tool brush circle` |  |
| 정해진 모양으로 채우기 | 됨 `/brush set` [W1] | 됨 `/brush sphere` [F15] | 됨 [A57] | 됨 · `/bp tool brush set` |  |
| 브러시 모양: 상자 | 됨 [W27] | 확인 못 함 | 됨 [A74] | 확인 못 함 |  |
| 브러시 모양: 팔면체 | 안 됨 [W1] | 확인 못 함 | 됨 [A74] | 안 됨 · `BrushTool`에 없음 |  |
| 브러시 모양: 타원체·캡슐·쌍원뿔·원뿔 | 안 됨 [W1] | 확인 못 함 | 됨 [A@2.0.0] | 안 됨 · `BrushTool`에 없음 |  |
| 손으로 이어 그리기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A57] | 됨 · BR-12 |  |
| 클립보드 찍기 | 됨 `/brush clipboard` [W1] | 됨 `/brush clipboard` [F15] | 됨 [A65] | 됨 · BRG-CLIP-01 |  |
| 클립보드 찍기: 무작위 회전 | 안 됨 `/brush clipboard` [W1] | 됨 [F15] | 됨 [A65] | 됨 · 코드만: `ActiveToolExecutionHandler` | 에디터의 클립보드 창에서. 뒤집기도 됩니다 |
| 클립보드 찍기: 공기·엔티티·바이옴 옵션 | 됨 `/brush clipboard` [W1] | 됨 `/brush clipboard` [F15] | 일부 [A65] | 안 됨 · 명령 목록에 없음 | 인자가 없습니다 |
| 이어진 물체를 복사해 찍기 | 안 됨 [W1] | 됨 `/brush copypaste` [F15] | 안 됨 [G-tools] | 안 됨 · 명령 목록에 없음 |  |
| 설계도 여러 개 흩뿌리기 | 안 됨 [W1] | 됨 `/brush populateschematic` [F15] | 됨 [A65] | 됨 · `/bp tool brush scatterclipboard` |  |
| 흩뿌리기: 간격 | 안 됨 [W1] | 됨 `/brush scatter` [F15] | 됨 [A65] | 됨 · `/bp tool brush scatterclipboard` |  |
| 흩뿌리기: 무작위 뒤집기 | 안 됨 [W1] | 확인 못 함 | 됨 [A65] | 안 됨 · 코드에서 못 찾음 |  |
| 흩뿌리기: 바닥을 땅까지 잇기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A65] | 안 됨 · 명령 목록에 없음 |  |
| 흩뿌리기: 놓기 전에 하나씩 고치기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A65] | 안 됨 · 명령 목록에 없음 |  |
| 흩뿌리기: 벽·천장에 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A65] | 안 됨 · 명령 목록에 없음 |  |
| 점 흩뿌리기 | 일부 `/brush paint` [W1] | 됨 `/brush scatter` [F15] | 일부 [A85] | 됨 · `/bp tool brush scatter` |  |
| 튀긴 자국 | 됨 `/brush splatter` [W1] | 됨 `/brush splatter` [F15] | 됨 [A85] | 됨 · BRG-SPLAT-01 |  |
| 이어진 블록 칠하기 | 일부 `/tool floodfill` [W1] | 됨 `/brush recursive` [F15] | 일부 [A92] | 됨 · `/bp tool brush recursive` |  |
| 직선 | 일부 `//line` [W1] | 됨 `/brush line` [F15] | 됨 [A61] | 됨 · BRG-LINE-01 |  |
| 모양을 이어 주는 스플라인 | 안 됨 [W1] | 됨 `/brush spline` [F15] | 일부 [A61] | 됨 · BR-08 |  |
| 현수선 | 안 됨 [W1] | 됨 `/brush catenary` [F15] | 됨 [A61] | 됨 · BR-08 |  |
| 땅 위 스플라인 | 안 됨 [W1] | 됨 `/brush surfacespline` [F15] | 확인 못 함 | 됨 · BR-08 |  |
| 클립보드를 길 따라 | 안 됨 [W1] | 됨 `/brush sweep` [F15] | 됨 [A61] | 됨 · `/bp tool brush sweep` |  |
| 구덩이 메우기 | 일부 `//fill` [W1] | 일부 `//fill` [F15] | 됨 [A67] | 됨 · BRG-FILL-01 |  |
| 아이템 쓰기(씨앗·뼛가루 등) | 됨 [W1] | 됨 `/brush` [F15] | 안 됨 [G-tools] | 됨 · `/bp tool brush item` |  |
| 명령 실행 | 안 됨 [W1] | 됨 `/brush command` [F15] | 안 됨 [G-tools] | 됨 · CMD-SYS-ARGS-06 |  |
| 흩어진 자리마다 명령 | 안 됨 [W1] | 됨 `/brush scattercommand` [F15] | 안 됨 [G-tools] | 됨 · `/bp tool brush scattercommand` |  |
| 수식으로 놓기 | 일부 `/brush deform` [W1] | 일부 `//generate` [F15] | 됨 [A87] | 됨 · CMD-EXPR-03 |  |
| 프로그램으로 놓기(반복·여러 칸) | 일부 [W21] | 일부 `/cs` [F15] | 됨 [A87] | 안 됨 · CMD-TEMPLATE-04 |  |

### 3.18 브러시: 칠하기

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 표면만 칠하기 | 일부 [W15] | 됨 `/brush surface` [F15] | 됨 [A86] | 됨 · `/bp tool brush surface` |  |
| 있는 블록만 칠하기 | 일부 `#existing` [W15] | 일부 `#existing` [F17] | 됨 [A86] | 됨 · `/bp tool brush paint` |  |
| 칠할 때 원래 방향 지키기 | 됨 [W16] | 됨 `#typeswap` [F17] | 됨 [A86] | 됨 · 코드만: `PatternFunctions` | `typeswap(...)` |
| 깊이마다 다른 층 | 안 됨 [W1] | 됨 `/brush layer` [F15] | 안 됨 [G-tools] | 됨 · `/bp tool brush layer` |  |
| 노이즈로 칠하기 | 안 됨 [W1] | 일부 `#simplex` [F17] | 됨 [A85] | 됨 · CMD-PAT-20 | 브러시 재료에 `noise(...)`를 씁니다. `tool brush noise`는 땅을 울퉁불퉁하게 하는 다른 브러시입니다 |
| 노이즈 미리보기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [G-tools] | 안 됨 · 코드에서 못 찾음 |  |
| 그라데이션 칠하기(두 점) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A83] | 됨 · 코드만: `GradientPattern` |  |
| 가운데에서 바깥으로 그라데이션 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A86] | 됨 · BRG-GRAD-01 |  |
| 경사에 따라 두 재료 | 안 됨 [W1] | 일부 `#angle` [F16] | 일부 [A47] | 됨 · `/bp tool brush texture` |  |
| 이음새 섞기 | 안 됨 [W1] | 됨 `/brush blendball` [F15] | 됨 [A@5.4.1] | 됨 · BR-12 | BuildPali는 화면에서만 |
| 그림 모양으로 찍기 | 안 됨 [W1] | 됨 `/brush stencil` [F15] | 일부 [A71] | 됨 · `/bp tool brush stencil` |  |
| 그림을 표면에 칠하기 | 안 됨 [W1] | 됨 `/brush image` [F15] | 안 됨 [A84] | 됨 · BR-09 |  |
| 바이옴 칠하기 | 됨 `/brush biome` [W1] | 됨 `/brush` [F15] | 됨 [A82] | 됨 · GUI-11 | BuildPali는 화면 도구 |
| 바이옴을 기둥째 칠하기 | 됨 [W1] | 확인 못 함 | 됨 [A82] | 확인 못 함 |  |
| 바꿀 블록과 새 블록으로 칠하기 | 됨 `/mask` [W1] | 됨 `/mask` [F14] | 됨 [A47] | 됨 · BR-05 |  |
| 자연 표면 한 번에 칠하기(풀·모래 등) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-tools] | 됨 · CMD-PAT-10 | 정화 도구도 있습니다 |

### 3.19 브러시: 지형 다듬기

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 다듬기 | 됨 `//smooth` [W1] | 됨 `//smooth` [F15] | 됨 [A81] | 됨 · BRG-SMOOTH-01 |  |
| 다듬기 세기·블록 비율 조절 | 일부 `/brush smooth` [W1] | 일부 `/brush` [F15] | 됨 [A81] | 일부 · `/bp tool brush smooth` | 반경만 받습니다 |
| 높이기·낮추기 | 됨 `/brush raise` [W1] | 됨 `/brush pull` [F15] | 됨 [A71] | 됨 · BRG-RAISE-01 |  |
| 평평하게 | 일부 [W1] | 됨 `/brush flatten` [F15] | 됨 [A71] | 됨 · `/bp tool brush flatten` |  |
| 비탈 만들기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A73] | 됨 · CMD-GEN-SLOPE-01 | 브러시가 아니라 두 점을 찍는 도구 |
| 높이맵 그림 찍기 | 됨 `/brush heightmap` [W1] | 됨 `/brush height` [F15] | 됨 [A71] | 됨 · BR-09 |  |
| 높이맵 돌리기 | 안 됨 `/brush heightmap` [W1] | 됨 [F15] | 확인 못 함 | 일부 · 코드만: `BrushAdvancedCommands` | 무작위로 돌리기(`randomrotation=`)만 |
| 절벽 | 안 됨 [W1] | 됨 `/brush cliff` [F15] | 안 됨 [G-tools] | 됨 · `/bp tool brush cliff` |  |
| 침식 | 됨 `/brush erode` [W1] | 됨 `/brush erode` [F15] | 됨 [A59] | 됨 · BRG-ERO-01 |  |
| 침식 횟수·면 수 | 됨 `/brush morph` [W1] | 됨 [F15] | 됨 [A59] | 됨 · `/bp tool brush morph` |  |
| 팽창 | 됨 `/brush dilate` [W1] | 됨 `/brush pull` [F15] | 됨 [A67] | 됨 · `/bp tool brush fillgaps` |  |
| 녹이기(깎아 둥글게) | 일부 `/brush erode` [W1] | 일부 `/brush erode` [F15] | 됨 [A59] | 됨 · BR-10 |  |
| 이음새 메워 붙이기 | 일부 `/brush dilate` [W1] | 일부 `/brush pull` [F15] | 됨 [A67] | 됨 · BR-12 |  |
| 거칠게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A79] | 됨 · BR-10 |  |
| 거칠기: 드러날 면 수·비율 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A79] | 됨 · BR-10 |  |
| 깨뜨리기 | 안 됨 [W1] | 됨 `/brush shatter` [F15] | 됨 [A80] | 됨 · BR-10 |  |
| 깨뜨리기: 틈 너비·한 축으로만 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A80] | 일부 · `/bp edit shatter` | 틈 너비는 선택 편집에만 |
| 일그러뜨리기 | 일부 `/brush deform` [W1] | 일부 `//deform` [F15] | 됨 [A75] | 일부 · `/bp edit distort` | 선택 영역에만 |
| 바위 | 안 됨 [W1] | 됨 `/brush rock` [F15] | 됨 [A62] | 일부 · `/bp near sculpt rock` | 땅을 바위처럼 거칠게 합니다. 덩어리를 새로 놓는 것은 `generate blob`입니다 |
| 바위: 거친 정도·땅에 붙이기·시드 | 안 됨 [W1] | 됨 [F15] | 됨 [A62] | 일부 · `/bp near sculpt rock` | 반경, 세기, 감쇠 |
| 표면 방향으로 돋우기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A63] | 일부 · `/bp near sculpt inflate` | 코드 설명으로는 결과가 같은지 모릅니다 |
| 꼬집기·가시 | 안 됨 [W1] | 안 됨 [F15] | 일부 [A87] | 됨 · `/bp near sculpt pinch`, `/bp near sculpt spike` |  |
| 중력 | 됨 `/brush gravity` [W1] | 됨 `/brush gravity` [F15] | 됨 [A31] | 됨 · BRG-GRAV-01 |  |
| 수식 변형 | 됨 `/brush deform` [W1] | 확인 못 함 | 됨 [A87] | 됨 · `/bp tool brush deform` |  |
| 눈 덮기 | 됨 `/brush snow` [W1] | 확인 못 함 | 일부 [A69] | 됨 · BRG-SNOW-01 |  |
| 눈 쌓기(층) | 됨 [W1] | 확인 못 함 | 안 됨 [G-tools] | 안 됨 · 코드에서 못 찾음 |  |
| 눈 다듬기 | 됨 `/brush snowsmooth` [W1] | 됨 `/brush snowsmooth` [F15] | 일부 [G-menu] | 됨 · `/bp tool brush snowsmooth` |  |
| 숲 | 됨 `/brush forest` [W1] | 됨 `/brush forest` [F15] | 일부 [A65] | 됨 · BR-06 |  |
| 지형지물 | 됨 `/brush feature` [W1] | 됨 `/brush feature` [F15] | 안 됨 [G-tools] | 됨 · `/bp tool brush feature` |  |
| 구조물 | 안 됨 [W1] | 됨 `/brush structure` [F15] | 안 됨 [G-tools] | 됨 · `/bp tool brush structure` |  |
| 몹 지우기 | 됨 `/brush butcher` [W1] | 됨 `/brush butcher` [F15] | 안 됨 [G-tools] | 됨 · BRG-BUTCH-01 |  |
| 몹 지우기: 동물·애완·주민 등 고르기 | 됨 [W1] | 됨 `/brush butcher` [F15] | 안 됨 [G-tools] | 안 됨 · BRG-BUTCH-01 |  |
| 불 끄기 | 됨 `/extinguish` [W1] | 됨 `/extinguish` [F15] | 안 됨 [G-tools] | 됨 · BRG-EXT-01 |  |

### 3.20 브러시: 설정

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 크기 | 됨 `/size` [W1] | 됨 `/size` [F14] | 됨 [A57] | 됨 · BRG-SIZE-01 |  |
| 크기 한도 | 됨 [W2] | 됨 [F12] | 일부 [A74] | 됨 · ADM-CFG-02 |  |
| 재료 바꾸기 | 됨 `/material` [W1] | 됨 `/mat` [F14] | 됨 [A37] | 일부 · `/bp tool brush paint` | 명령으로는 브러시를 다시 겁니다. 화면에서는 바로 바꿉니다 |
| 닿는 거리 | 됨 `/range` [W1] | 됨 `/range` [F14] | 일부 [A@1.5.0] | 됨 · `/bp tool range` |  |
| 무엇에서 멈출지(추적 마스크) | 됨 `/tracemask` [W1] | 됨 `/targetmask` [F14] | 확인 못 함 | 됨 · `/bp tool tracemask` |  |
| 겨냥: 블록 / 면 / 허공의 점 | 안 됨 [W1] | 됨 [F14] | 확인 못 함 | 됨 · `/bp tool target` |  |
| 겨냥 자리 밀기 | 안 됨 [W1] | 됨 `/targetoffset` [F15] | 일부 [G-tools] | 됨 · `/bp tool target offset` |  |
| 한 아이템에 두 브러시(왼쪽·오른쪽) | 안 됨 [W1] | 됨 `/br secondary` [F14] | 안 됨 [G-tools] | 됨 · `/bp tool secondary` |  |
| 왼손 브러시 따로 | 안 됨 [W1] | 됨 [F14] | 안 됨 [G-tools] | 안 됨 · 명령 목록에 없음 |  |
| 휠로 크기·거리 바꾸기 | 안 됨 [W1] | 됨 [F14] | 일부 [A@2.0.0] | 됨 · `/bp tool scroll` | Axiom은 Ctrl+가운데 버튼을 끌어 크기를 바꿉니다 |
| 휠로 마스크·패턴·클립보드 바꾸기 | 안 됨 [W1] | 됨 `/br scroll pattern` [F14] | 확인 못 함 | 안 됨 · `/bp tool scroll` |  |
| 놓기 전 결과 미리보기 | 안 됨 [W1] | 확인 못 함 | 확인 못 함 | 됨 · GS-GHOST-01 |  |
| 브러시 저장·불러오기 | 안 됨 [W1] | 됨 `/brush savebrush` [F15] | 됨 [A36] | 됨 · `/bp custom brush save` |  |
| 브러시를 모두에게 공유 | 안 됨 [W1] | 됨 [F15] | 안 됨 [G-tools] | 됨 · GS-PRESET-07 |  |
| 대칭 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A10] | 됨 · GUI-08 |  |
| 대칭: 돌려서 네 벌 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A10] | 됨 · GUI-08 |  |
| 대칭: 블록 모서리·꼭짓점 기준 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A10] | 안 됨 · `SymmetryState`에 없음 | 블록 가운데만 됩니다 |
| 대칭: 손으로 놓는 블록에도 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A10] | 안 됨 · `SymmetryState`에 없음 | 에디터 브러시와 도형에만 |
| 무작위를 시드로 고정 | 안 됨 [W1] | 확인 못 함 | 됨 [A62] | 됨 · CMD-SEED-05 |  |
| 브러시 설정 바꾼 것 되돌리기 | 안 됨 [W14] | 안 됨 [F15] | 확인 못 함 | 됨 · BRG-HIST-01 |  |

### 3.21 손에 드는 도구

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 나무 심기 | 됨 `/tool tree` [W1] | 됨 `/tool tree` [F15] | 안 됨 [G-tools] | 됨 · TL-01 |  |
| 떠 있는 나무 지우기 | 됨 `/tool deltree` [W1] | 됨 `/tool deltree` [F15] | 안 됨 [G-tools] | 됨 · TL-01 |  |
| 블록 상태 바꾸기 | 됨 `/tool cycler` [W1] | 됨 `/tool cycler` [F15] | 됨 [A23] | 됨 · TL-03 |  |
| 블록 정보 보기 | 됨 `/tool info` [W1] | 됨 `/tool info` [F15] | 됨 [A45] | 됨 · TL-03 |  |
| 블록 바꾸기 | 됨 `//replace` [W1] | 됨 `//replace` [F15] | 됨 [A22] | 됨 · TL-03 |  |
| 이어진 블록 바꾸기 | 됨 `/tool floodfill` [W1] | 됨 `/tool floodfill` [F15] | 됨 [A37] | 됨 · TL-05 |  |
| 한 블록 쌓기 | 됨 `/tool stacker` [W1] | 됨 `/tool stacker` [F15] | 일부 [A12] | 됨 · TL-04 |  |
| 먼 곳에 놓고 부수기 | 됨 `/tool lrbuild` [W1] | 됨 `/tool lrbuild` [F15] | 됨 [A20] | 됨 · TL-02 |  |
| 누른 곳에 지형지물·구조물 | 안 됨 [W1] | 됨 `/tool featureplacer` [F15] | 안 됨 [G-tools] | 됨 · `/bp tool bind feature`, `/bp tool bind structure` |  |
| 누르면 명령 실행 | 안 됨 [W1] | 일부 `/brush command` [F15] | 안 됨 [G-tools] | 됨 · `/bp tool bind command` |  |
| 슈퍼곡괭이: 하나·넓게·이어서 | 됨 `/superpickaxe area` [W1] | 됨 `/superpickaxe area` [F15] | 일부 [A18] | 됨 · TL-06 |  |
| 이동 막대(나침반) | 됨 `/tool navwand` [W1] | 됨 [F19] | 확인 못 함 | 됨 · CMD-NAV-01 |  |
| 위·아래 층으로 | 됨 `/ascend` [W1] | 됨 `/ascend` [F15] | 안 됨 [G-cmd] | 됨 · UT-01 |  |
| 천장으로·위로 | 됨 `/ceil` [W1] | 됨 `/ceil` [F15] | 안 됨 [G-cmd] | 됨 · UT-01 |  |
| 벽 통과해 가기 | 됨 `/thru` [W1] | 됨 `/thru` [F15] | 됨 [A20] | 됨 · UT-01 |  |
| 보는 곳으로 | 됨 `/jumpto` [W1] | 됨 `/jumpto` [F15] | 됨 [A@3.2.1] | 됨 · CMD-NAV-01 |  |
| 끼였을 때 빠져나오기 | 됨 `/unstuck` [W1] | 됨 `/unstuck` [F15] | 안 됨 [G-cmd] | 됨 · UT-01 |  |
| 좌표·월드를 정해 이동 | 안 됨 `/jumpto` [W1] | 됨 [F15] | 됨 [A49] | 일부 · CMD-SELECTION-04 | 좌표만 |
| 다른 사람에게 이동(화면 목록) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@2.5.0] | 안 됨 · 코드에서 못 찾음 |  |

### 3.22 엔티티와 디스플레이

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 적대적 몹 지우기 | 됨 `/butcher` [W1] | 됨 `/butcher` [F15] | 안 됨 [G-menu] | 됨 · CMD-NEAR-05 |  |
| 지울 몹 종류 고르기 | 됨 [W1] | 됨 `/butcher` [F15] | 안 됨 [G-menu] | 일부 · `/bp near remove entity` | 종류 이름을 하나씩 씁니다 |
| 아이템·그림 등 종류로 지우기 | 됨 `/remove` [W1] | 됨 `/remove` [F15] | 안 됨 [G-menu] | 됨 · UT-06 |  |
| 지운 엔티티 되돌리기 | 됨 [S11] | 됨 [F@2.4.0] | 확인 못 함 | 됨 · UT-06 |  |
| 블록·아이템·글자 디스플레이 놓기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A24] | 됨 · CMD-ENTITY-01 |  |
| 디스플레이를 기즈모로 옮기기·돌리기·키우기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A24] | 됨 · GUI-15 |  |
| 디스플레이 세부 값(빛·보는 거리·그림자·빌보드) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A24] | 됨 · CMD-ENTITY-05 |  |
| 디스플레이 미세 조정(0.0001칸) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A24] | 확인 못 함 |  |
| 디스플레이 묶기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A24] | 안 됨 · 코드에서 못 찾음 | 여러 개를 골라 함께 옮깁니다 |
| 디스플레이를 소환 명령으로 복사 | 안 됨 [W1] | 안 됨 [F15] | 일부 [A@2.4.2] | 됨 · 코드만: `EntityGizmoController` | Axiom은 모양 값을 바꾸는 명령을 복사합니다 |
| 디스플레이를 아이템으로 복사 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A24] | 안 됨 · 명령 목록에 없음 |  |
| 갑옷 거치대 자세 편집 | 안 됨 [W1] | 안 됨 [F15] | 확인 못 함 | 됨 · GUI-15 |  |
| 마커 엔티티를 기즈모로 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A16] | 일부 · CMD-ENTITY-02 | 명령 대상에 마커가 들어갑니다 |
| 명령으로 엔티티 옮기기·돌리기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-cmd] | 됨 · CMD-ENTITY-03 |  |
| 블록·엔티티 NBT 편집 화면 | 안 됨 [W1] | 안 됨 [F15] | 일부 [A16] | 됨 · GUI-16 | Axiom은 마커의 NBT만 문서에 있습니다 |
| 브러시·설계도·기즈모에 엔티티 싣기 | 됨 [W1] | 됨 `/brush clipboard` [F15] | 됨 [A@4.2.0] | 됨 · CLG-PASTE-05 |  |

### 3.23 바이옴과 월드

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 바이옴 목록·확인 | 됨 `/biomelist` [W1] | 됨 `/biomelist` [F15] | 됨 [A45] | 됨 · UT-08 |  |
| 선택 영역 바이옴 정하기 | 됨 `//setbiome` [W1] | 됨 `//setbiome` [F15] | 됨 [A31] | 됨 · UT-08 |  |
| 한 바이옴만 골라 바꾸기 | 됨 `//replacebiome` [W1] | 안 됨 [F15] | 일부 [G-mask] | 일부 · CMD-MASK-04 | `mask=biome(...)`. WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 바이옴을 색으로 겹쳐 보기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A33] | 안 됨 · `CapabilityState`에 없음 | 코드와 언어 파일에서 찾지 못했습니다 |
| 시간·날씨 바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A50] | 됨 · GUI-12 |  |
| 게임 규칙 화면 | 안 됨 [W1] | 안 됨 [F15] | 일부 [A50] | 됨 · GUI-12 |  |
| 블록이 떨어지지 않게·농지 안 밟히게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A50] | 됨 · GUI-12 |  |
| 죽지 않게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A50] | 됨 · GUI-12 |  |
| 청크 미리 만들기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · `/bp world chunk pregenerate` |  |
| 청크 지우기 | 됨 `/delchunks` [W1] | 됨 `/delchunks` [F15] | 안 됨 [G-menu] | 안 됨 · FEATURES |  |
| 다른 월드를 편집 대상으로 | 됨 `//world` [W1] | 확인 못 함 | 안 됨 [G-menu] | 안 됨 · FEATURES |  |
| 블록·아이템 찾기 | 됨 `/searchitem` [W1] | 됨 `/searchitem` [F15] | 됨 [A15] | 됨 · UT-10 |  |
| 게임 등록 목록 찾기 | 됨 `//registry` [W1] | 됨 `//registry` [F15] | 확인 못 함 | 안 됨 · 명령 목록에 없음 | WorldEdit는 7.4부터라 1.21.1용 Fabric 판에는 없습니다 [W@7.4.0] |
| 계산기 | 됨 `//calculate` [W1] | 됨 `//calc` [F15] | 확인 못 함 | 됨 · UT-07 |  |

### 3.24 능력(건축 보조)

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 먼 거리 손 닿기 | 일부 `/tool lrbuild` [W1] | 일부 `/tool lrbuild` [F15] | 됨 [A20] | 됨 · GUI-13 |  |
| 바로 바꿔 놓기 | 일부 `/tool repl` [W1] | 일부 `/tool repl` [F15] | 됨 [A22] | 됨 · GUI-13 |  |
| 놓을 수 없는 곳에 놓기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A19] | 됨 · GUI-13 |  |
| 허공에 놓기 | 일부 `/up` [W1] | 일부 `/up` [F15] | 됨 [A20] | 됨 · GUI-13 |  |
| 업데이트 없이 놓고 부수기 | 일부 `//perf` [W1] | 일부 `//perf` [F15] | 됨 [A21] | 됨 · GUI-13 |  |
| 빠르게 놓기·부수기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A18] | 됨 · GUI-13 |  |
| 벽 통과 비행 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A20] | 됨 · GUI-13 |  |
| 압력판 등이 반응하지 않게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@5.0.0] | 됨 · GUI-13 |  |
| 빈손으로 상태 바꾸기 | 일부 `/tool cycler` [W1] | 일부 `/tool cycler` [F15] | 됨 [A23] | 됨 · GUI-13 |  |
| 빈손 상태 바꾸기: 누른 부분에 따라 다르게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A23] | 확인 못 함 |  |
| 빈손 상태 바꾸기: 계단·반 블록·이끼로 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A23] | 안 됨 · `Capabilities`에 없음 | 방향·축 같은 상태만 |
| 비행 속도 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A25] | 됨 · CMD-SYS-SPEED-01 |  |
| 비행 관성 끄기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A25] | 안 됨 · `CapabilityState`에 없음 |  |
| 게임 모드 바로 바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A25] | 됨 · 코드만: `BuilderContextMenuScreen` |  |
| 충돌 모양 보기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A17] | 안 됨 · `CapabilityState`에 없음 |  |
| 빛 블록·구조물 공허 보기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A17] | 안 됨 · `CapabilityState`에 없음 |  |
| 작은 블록도 한 칸 크기로 누르기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A17] | 안 됨 · `CapabilityState`에 없음 |  |
| 물을 손으로 부수기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A17] | 안 됨 · `CapabilityState`에 없음 |  |
| 블록 든 채 상자 안 열리게 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A17] | 안 됨 · `CapabilityState`에 없음 |  |
| 핫바 여러 벌 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A25] | 일부 · GUI-19 | 핫바 기록. 저장 칸 수 비교는 하지 않았습니다 |
| 블록의 상태까지 복사해 들기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A15] | 됨 · GS-TOOL-05 |  |

### 3.25 화면(에디터)

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 에디터 화면 | 안 됨 [W4] | 안 됨 [F24] | 됨 [A27] | 됨 · GUI-21 |  |
| 자유 카메라 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A27] | 됨 · GUI-05 |  |
| 이동 기즈모: 축·평면·가운데 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A26] | 일부 · GUI-01 | 축 이동은 확인. 평면·가운데 손잡이는 확인하지 않았습니다 |
| 회전 기즈모 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A26] | 됨 · GUI-02 |  |
| 기즈모 기준을 물체에 맞추기(로컬) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A26] | 확인 못 함 |  |
| 격자에 맞춰 옮기기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A26] | 됨 · GS-KEYMAP-13 |  |
| 놓을 것 미리보기(블록 그대로) | 안 됨 [W1] | 안 됨 [F15] | 됨 [A9] | 됨 · GS-GHOST-01 |  |
| 덮어쓸 곳·못 바꿀 곳을 색으로 | 안 됨 [W1] | 안 됨 [F15] | 확인 못 함 | 됨 · GS-GHOST-02 |  |
| 큰 미리보기 단순하게 그리기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@6.2.0] | 됨 · GS-GHOST-10 |  |
| 선택 상자 표시 | 일부 `//drawsel` [W1] | 일부 `//drawsel` [F15] | 됨 `//pos1` [A1] | 됨 · GS-GHOST-03 | WorldEdit는 별도 모드나 구조물 블록 표시 |
| 저장한 시점 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A49] | 됨 · GUI-06 |  |
| 시점: 다른 차원·위치 고정 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A49] | 확인 못 함 |  |
| 주석: 글 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A93] | 됨 · GUI-17 |  |
| 주석: 선 그리기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A93] | 됨 · GUI-17 |  |
| 주석: 테두리(외곽선) 그리기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A93] | 안 됨 · `AnnotationStore`에 없음 |  |
| 주석: 그림 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A93] | 안 됨 · `AnnotationStore`에 없음 |  |
| 주석을 여럿이 함께 보기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A93] | 안 됨 · `AnnotationStore`에 없음 |  |
| 참고 그림 창 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A29] | 안 됨 · `AnnotationStore`에 없음 |  |
| 어두운 곳 밝게 보기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A33] | 안 됨 · 코드에서 못 찾음 |  |
| 물 투명도 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A33] | 안 됨 · 코드에서 못 찾음 |  |
| 누른 키 보여 주기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A33] | 안 됨 · `CapabilityState`에 없음 |  |
| 다른 버전에 없는 블록 표시 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A33] | 안 됨 · `CapabilityState`에 없음 |  |
| 화면 크기 조절 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A33] | 됨 · GUI-21 |  |
| 창 배치 바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A40] | 됨 · GS-LAYOUT-11 |  |
| 테마 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A44] | 됨 · GUI-22 |  |
| 테마 내보내기·가져오기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A44] | 됨 · 코드만: `EditorStyle` |  |
| 단축키 바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A42] | 됨 · GUI-20 |  |
| 도구 설정 저장(프리셋) | 안 됨 [W1] | 일부 `/brush savebrush` [F15] | 됨 [A36] | 됨 · GS-KEYMAP-03 |  |
| 명령 팔레트(찾아서 실행) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · GS-PAL-01 |  |
| 화면 동작을 명령으로 보고 복사 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-FORM-02 |  |
| 핫바처럼 쓰는 빌더 도구 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A15] | 됨 · 코드만: `FirstPersonToolMode` |  |
| 이어진 128블록 지우기 | 일부 `/superpickaxe recursive` [W1] | 일부 `/superpickaxe` [F15] | 됨 [A6] | 됨 · `/bp tool bind superpickaxe recursive` |  |
| 게임 월드에 색으로 블록 찾기 | 안 됨 [W1] | 일부 `#color` [F17] | 됨 [A13] | 됨 · MP-05 |  |
| 언어 | 됨 [W6] | 됨 [F21] | 됨 [A@4.9.0] | 일부 · NF-08 | BuildPali는 한국어·영어 |

### 3.26 명령과 자동화

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 짧은 이름 만들기(별칭) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-SYS-ALIAS-01 |  |
| 별칭에 인자 자리 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-SYS-ALIAS-02 |  |
| 명령 기록해 다시 실행(매크로) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-SYS-MACRO-01 |  |
| 매크로 단계 순서 바꾸기·하나로 합치기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-SYS-MACRO-01 |  |
| 파일에 적은 명령 실행 | 일부 [W21] | 일부 `/cs` [F15] | 안 됨 [A1] | 됨 · CMD-RUN-04 | 데이터팩의 함수 파일로 |
| 명령 블록·데이터팩에서 실행 | 일부 [S12] | 일부 [IF1786] | 안 됨 [G-cmd] | 됨 · CMD-RUN-04 | WorldEdit는 명령 블록 설정을 켜면 됩니다. 데이터팩은 확인하지 못했습니다 |
| 옵션 하나로 명령을 값만 바꿔 되풀이 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-OPT-05 |  |
| 저장해 두고 어느 명령에서나 부르는 변수($이름) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-SYS-ARGS-01 |  |
| 명령 안에서 계산 | 안 됨 [W1] | 일부 [F15] | 안 됨 [A1] | 됨 · CMD-TEMPLATE-07 |  |
| 명령 옵션에서 파일의 목록을 한 줄씩 쓰기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-OPT-08 |  |
| 프로그램(스크립트) | 됨 [W21] | 됨 `/cs` [F15] | 됨 [A87] | 안 됨 · FEATURES |  |
| 수식: 사칙·함수 | 됨 [W22] | 됨 `//calc` [F15] | 됨 [A87] | 됨 · CMD-EXPR-05 |  |
| 수식: 반복문·조건문 | 됨 [W22] | 됨 `//generate` [F15] | 됨 [A87] | 안 됨 · CMD-TEMPLATE-04 |  |
| 수식: 노이즈 | 됨 [W22] | 됨 `//generate` [F15] | 됨 [A87] | 됨 · CMD-EXPR-01 |  |
| 수식: 다른 칸의 블록 읽기 | 됨 [W22] | 됨 `//generate` [F15] | 됨 [A87] | 됨 · CMD-EXPR-02 |  |
| 수식: 칸 사이에 값 기억(버퍼) | 됨 [W22] | 됨 `//generate` [F15] | 확인 못 함 | 안 됨 · CMD-TEMPLATE-04 |  |
| 결과를 시드로 되풀이 | 안 됨 `//set` [W1] | 안 됨 `//set` [F15] | 일부 [A62] | 됨 · CMD-SEED-02 |  |
| WorldEdit 명령 이름 그대로 쓰기 | 됨 [W1] | 됨 [F15] | 안 됨 [A1] | 일부 · CMD-SYS-PRESET-03 | 자주 쓰는 이름 132개. `//sel`, `/tool`, `//curve`는 아직 |
| 잘못된 명령에 고친 예 보여 주기 | 일부 [S13] | 확인 못 함 | 안 됨 [G-cmd] | 됨 · CMD-MASK-05 | WorldEdit는 바른 쓰는 법을 보여 줍니다 |
| 탭 완성 | 됨 [W16] | 됨 [F@2.9.1] | 됨 [G-cmd] | 됨 · CMD-OPT-04 |  |
| 도움말 | 됨 `//help` [W1] | 됨 `/worldedit help` [F15] | 됨 `/axiomdocs` [A1] | 됨 · CMD-HELP-01 |  |
| 설정 묶음 내보내기·가져오기 | 안 됨 [W1] | 안 됨 [F15] | 일부 [A36] | 됨 · GS-PRESET-07 |  |
| 말로 시키는 편집(AI) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-AI-01 |  |
| 다른 AI 도구 연결(MCP) | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-AI-MCP-01 |  |
| 건축물 평가 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [A1] | 됨 · CMD-AI-07 |  |

### 3.27 오브젝트(지은 것을 물체로 다루기)

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 주변 구조물을 물체로 찾기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-OBJECT-01 |  |
| 물체 옮기면 덮었던 자리 되살리기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-OBJECT-14 |  |
| 여러 번 돌려도 원본이 망가지지 않게 | 됨 [W1] | 확인 못 함 | 확인 못 함 | 됨 · CMD-OBJECT-11 | WorldEdit는 클립보드에서만 |
| 물체의 크기 다시 바꾸기 | 안 됨 [W1] | 안 됨 [F15] | 확인 못 함 | 됨 · CMD-OBJECT-12 |  |

### 3.28 서버와 권한

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 명령마다 권한 | 됨 [W7] | 됨 [F15] | 일부 [A@3.1.0] | 일부 · CMD-PERM-01 | BuildPali는 분류마다 |
| 사람 무리마다 다른 한도 | 안 됨 [W2] | 됨 [F13] | 확인 못 함 | 됨 · ADM-CFG-10 |  |
| 한 번에 바꿀 블록 수 한도 | 됨 [W2] | 됨 [F12] | 확인 못 함 | 됨 · NF-02 |  |
| 명령 시간 한도 | 됨 `//timeout` [W1] | 됨 [F12] | 안 됨 [G-menu] | 됨 · NF-02 |  |
| 큰 편집 전에 확인 | 안 됨 [W1] | 됨 `//confirm` [F15] | 안 됨 [G-run] | 됨 · NF-02 |  |
| 진행 중인 편집 취소 | 안 됨 [W1] | 됨 `//cancel` [F15] | 안 됨 [G-run] | 됨 · CMD-SYS-JOB-02 |  |
| 편집 멈췄다 이어 하기 | 안 됨 [W1] | 안 됨 [F15] | 안 됨 [G-menu] | 됨 · CMD-SYS-JOB-02 |  |
| 취소할 때 바뀐 것까지 되돌리기 | 안 됨 [W1] | 확인 못 함 | 안 됨 [G-run] | 됨 · CMD-SYS-JOB-02 |  |
| 서버를 멈추지 않는 큰 편집 | 안 됨 [IW2505] | 됨 [F12] | 확인 못 함 | 됨 · NF-05 | 속도는 [벤치마크](BENCHMARK.md) |
| 한 사람이 여러 편집을 줄 세우기 | 확인 못 함 | 일부 [F12] | 안 됨 [G-menu] | 됨 · NF-04 |  |
| 땅 보호: WorldGuard | 확인 못 함 | 됨 [F13] | 확인 못 함 | 안 됨 · FEATURES | Paper 플러그인입니다 |
| 땅 보호: PlotSquared·Towny·GriefPrevention | 확인 못 함 | 됨 [F13] | 확인 못 함 | 안 됨 · FEATURES | Paper 플러그인입니다 |
| 땅 보호: Fabric 보호 모드 | 확인 못 함 | 안 됨 [F22] | 확인 못 함 | 됨 · ADM-LAND-01 | Common Protection API를 쓰는 모드, Flan, Open Parties and Claims(ADM-LAND-07) |
| 쓸 수 없는 블록 정하기 | 됨 [W2] | 됨 [F12] | 확인 못 함 | 안 됨 · 코드에서 못 찾음 |  |
| 위험한 NBT 막기 | 됨 [S10] | 됨 [F12] | 확인 못 함 | 됨 · CMD-PERM-02 |  |
| 명령 기록 파일 | 됨 [W2] | 확인 못 함 | 확인 못 함 | 일부 · ADM-LOG-01 | 로그 수준을 올려 남깁니다. 명령만 적는 파일은 없습니다 |
| 서바이벌에서 가방의 블록 쓰기 | 됨 [W2] | 됨 [F12] | 확인 못 함 | 안 됨 · ADM-PERM-09 | 서바이벌에서 켤 수는 있지만 재료는 쓰지 않습니다 |
| 서바이벌에서 도구 막기 | 일부 [IW2804] | 확인 못 함 | 확인 못 함 | 됨 · ADM-PERM-09 | WorldEdit는 권한이 없는 사람에게 크리에이티브에서만 허용하는 설정 |
| 설정 다시 읽기 | 됨 `/worldedit reload` [W1] | 됨 `/worldedit reload` [F15] | 확인 못 함 | 됨 · `/bp system reload` |  |
| 부수 효과 골라 끄기 | 됨 `//perf` [W1] | 됨 `//perf` [F15] | 됨 [A21] | 됨 · CMD-SYS-PERF-02 |  |
| 놓는 순서 바꾸기 | 됨 `//reorder` [W1] | 됨 `//reorder` [F15] | 안 됨 [G-menu] | 안 됨 · FEATURES |  |
| 진단 보고서 | 됨 `/worldedit report` [W1] | 됨 `/fawe debugpaste` [F15] | 됨 `/whynoaxiom` [A1] | 됨 · CMD-SYS-03 |  |
| 여럿이 하는 서버에서 쓰기 | 됨 [W5] | 됨 [F22] | 일부 [A56] | 됨 · NF-01 | Axiom은 허용 목록이나 상업 라이선스가 필요합니다 |
| 클라이언트에 모드 없이 쓰기 | 됨 [W5] | 됨 [F22] | 안 됨 [A52] | 확인 못 함 | BuildPali 명령만 쓰는 경우를 확인하지 않았습니다 |
| Bukkit·Paper 서버 | 됨 [W5] | 됨 [F22] | 됨 [A@5.0.0] | 안 됨 · FEATURES |  |
| Fabric | 됨 [W5] | 안 됨 [F22] | 됨 [A@5.0.0] | 됨 · FEATURES |  |
| NeoForge | 됨 [W5] | 안 됨 [F22] | 안 됨 [A@Modrinth] | 안 됨 · FEATURES |  |
| 소스 공개 | 됨 [W4] | 됨 [F13] | 안 됨 [A@Modrinth] | 됨 · 코드만: `Capabilities` | LGPL-3.0 |

### 3.29 추가로 찾은 작은 차이

| 기능 | WorldEdit | FAWE | Axiom | BuildPali | 메모 |
|---|---|---|---|---|---|
| 비행: 보는 쪽으로 날기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A25] | 안 됨 · 코드에서 못 찾음 |  |
| 핫바 여러 벌을 월드끼리 옮기기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A25] | 확인 못 함 |  |
| 핫바 바꾸기: 그 아이템이 있는 핫바로 자동으로 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A25] | 안 됨 · 코드에서 못 찾음 |  |
| 다른 게임 모드에서 편집 메뉴를 열면 크리에이티브로 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A25] | 확인 못 함 |  |
| 명령으로 능력 켜고 끄기 | 안 됨 [W1] | 안 됨 [F15] | 됨 `/axiomtogglecapability` [A1] | 안 됨 · 명령 목록에 없음 |  |
| 스크립트: 가장 높은 블록 높이 | 됨 [S14] | 확인 못 함 | 됨 [A87] | 안 됨 · CMD-TEMPLATE-04 |  |
| 스크립트: 블록 상태를 바꿔 놓기 | 됨 [W21] | 확인 못 함 | 됨 [A87] | 안 됨 · CMD-TEMPLATE-04 |  |
| 베드록 리소스 팩의 블록 보기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@2.7.0] | 안 됨 · FEATURES |  |
| 편집에 도구 마스크를 적용할지 붙여넣을 때 고르기 | 일부 `/gmask` [W1] | 일부 `//gmask` [F15] | 됨 [A@5.1.0] | 일부 · `/bp mask set` |  |
| 창 배치를 문자열로 주고받기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@3.1.0] | 됨 · 코드만: `EditorWorkspaceLayout` |  |
| 디스플레이를 가운데 클릭으로 아이템으로 집기 | 안 됨 [W1] | 안 됨 [F15] | 됨 [A@3.1.0] | 확인 못 함 |  |
| 영역 제한을 잠깐 끄기(관리자) | 안 됨 [W1] | 됨 `/wea` [F15] | 확인 못 함 | 일부 · ADM-LAND-01 | 권한으로 건너뜁니다. 켜고 끄는 명령은 없습니다 |
| 편집할 수 있는 땅 고르기 | 안 됨 [W1] | 됨 `/wer` [F15] | 확인 못 함 | 안 됨 · 명령 목록에 없음 |  |
| 힌트 문구 켜고 끄기 | 안 됨 [W1] | 됨 `/tips` [F15] | 됨 [G-menu] | 됨 · `/bp system tips` |  |
| 스레드 상태 보기 | 안 됨 [W1] | 됨 [F15] | 안 됨 [G-menu] | 됨 · `/bp system threads` |  |
| 시간대 정하기 | 됨 `/worldedit tz` [W1] | 됨 `/worldedit` [F15] | 안 됨 [G-menu] | 됨 · `/bp history timezone` |  |
| 편집 추적 메시지 | 됨 `/worldedit trace` [W1] | 확인 못 함 | 안 됨 [G-menu] | 됨 · `/bp system trace` |  |

## 4. 다른 도구와 비교

도구마다 하는 일이 달라 줄을 따로 뽑았습니다.

### 4.1 Litematica

| 기능 | Litematica | BuildPali | 메모 |
|---|---|---|---|
| 지을 자리에 설계도를 반투명하게 띄워 두고 보기 | 됨 [L1] | 일부 · CLIP-07 | BuildPali는 놓기 전에만 보입니다 |
| 여러 설계도를 함께 띄우기 | 됨 [L1] | 안 됨 · 명령 목록에 없음 | 게임 안에 남는 설계도 배치가 없습니다 |
| 한 층씩 보기 | 됨 [L3] | 일부 · GUI-14 | 월드를 잘라 보는 창은 있습니다. 설계도 층 보기가 아닙니다 |
| 필요한 재료 목록 | 됨 [L3] | 됨 · CMD-SCHEM-06 |  |
| 설계도와 다른 곳 찾기 | 됨 [L3] | 됨 · CMD-SCHEM-07 |  |
| 맞는 블록을 자동으로 집어 놓기 | 됨 [L2] | 안 됨 · 명령 목록에 없음 |  |
| 서바이벌에서 쓰기 | 됨 [L2] | 일부 · ADM-PERM-09 | 서버가 허용할 때 명령만 |
| 서버에 모드 없이 쓰기 | 됨 [L2] | 안 됨 · FEATURES | BuildPali 편집은 서버에 있어야 합니다 |
| 크리에이티브에서 한 번에 붙이기 | 됨 [L6] | 됨 · CLG-PASTE-01 |  |
| 서버에서 붙일 때 명령 권한만으로 | 됨 `/setblock` [L6] | 안 됨 · FEATURES |  |
| 싱글에서 상자 내용까지 저장 | 됨 [L1] | 됨 · SCH-04 |  |
| 서버에서 상자 내용까지 저장 | 일부 [L1] | 됨 · SCH-04 | Litematica는 서버에 다른 모드가 필요합니다 |
| 불러온 설계도 안의 블록 바꾸기 | 됨 [L5] | 일부 · CMD-EDIT-03 | 붙인 뒤 편집하고 다시 저장합니다 |
| 설계도의 같은 블록을 한 번에 바꾸기 | 됨 [L5] | 일부 · CMD-EDIT-03 | 붙인 뒤에 |
| 이름 붙인 부분 여러 개로 나눈 선택 | 됨 [L4] | 일부 · CMD-SELECTION-12 | 이름 붙인 선택을 여러 개 저장합니다. 한 설계도 안에 나눠 담지는 않습니다 |
| 선택을 파일로 남기기 | 됨 [L4] | 됨 · SELG-STORE-01 |  |
| 배치에서 선택을 다시 만들기 | 됨 [L4] | 일부 · CMD-CLIP-05 | 붙인 자리를 선택으로 |
| 설계도를 돌리고 옮기기 | 됨 [L3] | 됨 · CLG-ROT-01 |  |
| 휠로 밀어 옮기기 | 됨 [L7] | 일부 · GUI-01 | 기즈모로 |
| 여러 키를 함께 누르는 단축키 | 됨 [L3] | 됨 · GUI-20 |  |
| 자동으로 지어 주기(프린터) | 안 됨 [L7] | 안 됨 · 명령 목록에 없음 | Litematica 설명이 다른 모드에 맡긴다고 합니다 |
| 되돌리기 | 안 됨 [S15] | 됨 · CMD-HISTORY-01 |  |
| 물속의 설계도 보기 | 됨 [L3] | 확인 못 함 |  |
| 옛 게임 버전 지원 | 됨 [L7] | 안 됨 · FEATURES |  |
| 설계도를 버전으로 나눠 관리하기 | 됨 [S16] | 안 됨 · 코드에서 못 찾음 |  |
| 격자로 되풀이해 붙이기 | 됨 [S17] | 일부 · CMD-EDIT-13 | 붙인 뒤 쌓기로 |
| 채우기·바꾸기·옮기기·지우기 도구 | 됨 [S17] | 됨 · CMD-EDIT-02 |  |
| 설계도와 다른 자리에 못 놓게 막기 | 됨 [S16] | 안 됨 · 코드에서 못 찾음 |  |
| 붙이기를 함수 파일로 내보내기 | 됨 [S16] | 안 됨 · 코드에서 못 찾음 |  |
| 창고에서 필요한 재료 표시 | 됨 [S16] | 안 됨 · 코드에서 못 찾음 |  |

### 4.2 Effortless Building

| 기능 | Effortless Building | BuildPali | 메모 |
|---|---|---|---|
| 한 블록·줄·벽·바닥·상자를 두세 번 눌러 놓기 | 됨 [E1] | 일부 · GS-TOOL-03 | 선택과 도형 도구로 합니다. 손에 든 블록을 바로 놓는 방식은 아닙니다 |
| 비스듬한 줄 | 됨 [E1] | 됨 · CMD-EDIT-10 |  |
| 비스듬한 벽 | 됨 [E1] | 일부 · `/bp generate path surface` |  |
| 경사 바닥 | 됨 [E1] | 일부 · `/bp generate path surface` |  |
| 원·원기둥·원뿔·구 | 됨 [E1] | 됨 · CMD-SHAPE-01 |  |
| 속 비우기 | 됨 [E1] | 됨 · CMD-SHAPE-02 |  |
| 원을 세워 놓기 | 됨 [E1] | 됨 · CMD-SHAPE-05 |  |
| 놓기 전 미리보기를 그 자리에 두고 둘러보기 | 됨 [E1] | 됨 · GS-GHOST-01 |  |
| 미리보기를 화살표로 옮기기 | 됨 [E1] | 일부 · GUI-01 | 기즈모로 |
| 거울 | 됨 [E1] | 됨 · GUI-08 |  |
| 거울을 손으로 놓는 블록에 | 됨 [E1] | 확인 못 함 |  |
| 배열(반복해서 놓기) | 됨 [E1] | 일부 · CMD-EDIT-13 | 이미 지은 것을 쌓습니다 |
| 부채꼴로 여러 조각 대칭 | 됨 [E1] | 일부 · GUI-08 | 네 조각만 |
| 무작위 블록 섞기 | 됨 [E1] | 됨 · CMD-PAT-01 |  |
| 섞기에 빈칸 넣기 | 됨 [E1] | 됨 · CMD-PAT-01 |  |
| 공기만·블록만·왼손 블록만 바꾸기 | 됨 [E1] | 일부 · CMD-MASK-01 | 마스크로. 왼손 블록은 읽지 않습니다 |
| 도구로 모양 안의 블록에 쓰기(껍질 벗기기·길 내기) | 됨 [E1] | 일부 · `/bp tool brush item` | 브러시로 |
| 가방의 블록을 쓰기 | 됨 [E1] | 안 됨 · ADM-PERM-09 |  |
| 서바이벌 거리·개수 한도 | 됨 [E1] | 일부 · ADM-CFG-02 | 브러시와 도형 크기, 편집 블록 수 |
| 도구 내구도 쓰기 | 됨 [E1] | 안 됨 · ADM-PERM-09 |  |
| 되돌리기·다시 하기 | 됨 [E1] | 됨 · CMD-HISTORY-01 |  |
| 창고 모드에서 재료 꺼내기 | 됨 [E1] | 안 됨 · ADM-PERM-09 |  |
| 땅 보호 모드 따르기 | 됨 [E1] | 일부 · ADM-LAND-01 | Common Protection API를 쓰는 모드와 Open Parties and Claims |
| 방사형 메뉴 | 됨 [E1] | 확인 못 함 |  |

### 4.3 Effortless Structure

| 기능 | Effortless Structure | BuildPali | 메모 |
|---|---|---|---|
| 피라미드·돔 | 됨 [E2] | 됨 · CMD-SHAPE-01 |  |
| 호 모양 줄·벽 | 됨 [E2] | 일부 · CMD-GEN-CURVE-01 | 점 셋 이상을 지나는 곡선 |
| 땅을 따라가는 바닥 | 됨 [E2] | 일부 · CMD-EDIT-04 | 맨 위에 얹기. 길은 `ground=true`로 땅을 따라갑니다 |
| 이어진 자리 채우기 | 됨 [E2] | 됨 · TL-05 |  |
| 돌려서 되풀이 | 됨 [E2] | 됨 · 코드만: `RevolveMath` | `edit revolve` |
| 붙여넣기 기록 | 됨 [E2] | 됨 · CLG-HIST-02 |  |
| 복사본 보관함 | 됨 [E2] | 됨 · SCH-05 |  |
| 상자 내용까지 복사 | 됨 [E2] | 됨 · SCH-04 |  |
| 땅 보호 FTB Chunks | 됨 [E2] | 일부 · ADM-LAND-01 | Common Protection API를 거칠 때만. 직접 확인하지 않았습니다 |
| 언어 20개 | 됨 [E2] | 일부 · NF-08 | 2개 |
| 여러 로더·게임 버전 | 됨 [E2] | 안 됨 · FEATURES |  |
| 서버와 다른 로더로 접속 | 됨 [E2] | 안 됨 · FEATURES |  |
| Litematica 파일 불러오기 | 됨 [E@4.0.0] | 됨 · CMD-SCHEM-02 |  |
| 고른 블록만 바꾸거나 부수기(목록) | 됨 [E@4.1.0] | 일부 · CMD-MASK-01 | 마스크로 |

### 4.4 WorldPainter

| 기능 | WorldPainter | BuildPali | 메모 |
|---|---|---|---|
| 게임 밖에서 지도처럼 위에서 그리기 | 됨 [P8] | 안 됨 · 명령 목록에 없음 | BuildPali는 게임 안에서만 씁니다 |
| 높이 올리고 내리기 | 됨 [P8] | 됨 · CMD-EDIT-RAISE-01 |  |
| 평평하게 | 됨 [P8] | 됨 · `/bp tool brush flatten` |  |
| 다듬기 | 됨 [P8] | 됨 · CMD-EDIT-20 |  |
| 산 도구 | 됨 [P8] | 일부 · CMD-EDIT-RAISE-01 | 가장자리 경사를 준 올리기로 |
| 물·용암으로 넘치게 | 됨 [P8] | 일부 · CMD-NEAR-02 |  |
| 높이맵 불러와 월드 만들기 | 됨 [P8] | 일부 · CMD-GEN-03 | 이미 있는 월드의 땅을 만듭니다 |
| 있는 월드와 합치기 | 됨 [P8] | 확인 못 함 |  |
| 회색조 그림 브러시 | 됨 [P5] | 됨 · BR-09 |  |
| 브러시 폴더로 정리 | 됨 [P5] | 안 됨 · 코드에서 못 찾음 |  |
| 브러시 15도씩 돌리기 | 됨 [P3] | 일부 · `/bp tool brush heightmap` |  |
| 브러시 세기를 숫자 키로 | 됨 [P8] | 확인 못 함 |  |
| 그림 태블릿 필압 | 됨 [P3] | 안 됨 · 코드에서 못 찾음 |  |
| 지형 전체에 한 번에 적용(전역 작업) | 됨 [P8] | 일부 · CMD-SELECTION-13 | 선택 한도 안에서 |
| 동굴 층: 바닥·천장 높이 따로 | 됨 [P2] | 안 됨 · CMD-EDIT-CAVES-01 |  |
| 동굴 바닥을 따로 그리기 | 됨 [P2] | 안 됨 · CMD-EDIT-CAVES-01 |  |
| 게임이 나무·광석을 채우게 표시 | 됨 [P10] | 일부 · GEN-09 | 지형지물을 하나씩 놓습니다 |
| 설계도 나무 숲 층 | 됨 [P6] | 됨 · `/bp tool brush scatterclipboard` |  |
| 시드로 바이옴 지도 보기 | 됨 [P1] | 안 됨 · 명령 목록에 없음 |  |
| 스크립트(JavaScript) | 됨 [P11] | 안 됨 · FEATURES |  |
| 화면 없는 서버에서 스크립트 | 됨 [P11] | 안 됨 · FEATURES |  |
| 플러그인 | 됨 [P9] | 일부 · NF-10 | 다른 모드가 쓰는 공개 API |
| 모드 블록 | 됨 [P4] | 확인 못 함 |  |
| 게임을 켠 채 고치기 | 안 됨 [P8] | 됨 · CMD-EDIT-01 | 파일로 내보내는 프로그램입니다 |
| 강 그리기 | 됨 [S18] | 안 됨 · 코드에서 못 찾음 | 바닥과 비탈까지 만듭니다 |
| 땅속 협곡 | 됨 [S19] | 안 됨 · 코드에서 못 찾음 |  |
| 땅속에 고른 블록 덩어리 | 됨 [S20] | 됨 · CMD-EDIT-ORE-01 |  |
| 땅 위에 한 겹 덮기 | 됨 [S21] | 됨 · CMD-EDIT-04 |  |
| 눈 덮고 물 얼리기 | 됨 [S22] | 일부 · CMD-EDIT-18 | 눈만 덮습니다 |

### 4.5 FastAsyncVoxelSniper

| 기능 | FastAsyncVoxelSniper | BuildPali | 메모 |
|---|---|---|---|
| 화살·화약으로 바로 쏘기 | 됨 [V1] | 일부 · BRG-USE-01 | 아무 아이템에나 브러시를 겁니다 |
| 아이템마다 브러시 묶음(툴킷) | 됨 `/btool assign` [V1] | 됨 · CMD-TOOL-GIVE-01 |  |
| 크기 0~500 | 됨 [V1] | 일부 · ADM-CFG-02 | 최대 128 |
| 크기를 권한에 따라 다르게 | 됨 [V1] | 안 됨 · ADM-CFG-02 |  |
| 이전 브러시로 돌아가기 | 됨 [V1] | 됨 · BRG-HIST-01 |  |
| 브러시마다 게임 안 설명 | 됨 [V1] | 됨 · CMD-HELP-01 |  |
| 브러시마다 권한 | 됨 [V1] | 확인 못 함 |  |
| 놓을 것·바꿀 것 조합(performer) | 됨 [V1] | 일부 · CMD-MASK-01 | 패턴과 마스크로 |
| 목록에 있는 블록만·빼고 | 됨 [V1] | 됨 · CMD-MASK-02 |  |
| 침식 네 값 직접 정하기 | 됨 [V1] | 됨 · `/bp tool brush morph` |  |
| 녹이기 등 미리 정한 값 | 됨 [V1] | 확인 못 함 |  |
| 겉흙 덮기 | 됨 [V1] | 됨 · `/bp tool brush layer` |  |
| 아래쪽에 덧대기 | 됨 [V1] | 확인 못 함 |  |
| 섞기(원판·공 등 모양별) | 됨 [V1] | 일부 · BR-12 | 공 모양만 |
| 물 빼기 브러시 | 됨 [V1] | 일부 · 코드만: `FluidBrush` |  |
| 체크무늬 원판 | 됨 [V1] | 확인 못 함 |  |
| 고리 | 됨 [V1] | 일부 · CMD-SHAPE-02 |  |
| 타원 | 됨 [V1] | 됨 · CMD-SHAPE-06 |  |
| 돔 | 됨 [V1] | 됨 · CMD-SHAPE-01 |  |
| 들쭉날쭉한 선 | 됨 [V1] | 확인 못 함 |  |
| 세 점 삼각형 | 됨 [V1] | 일부 · `/bp generate path surface` |  |
| 세 점 원 | 됨 [V1] | 안 됨 · 명령 목록에 없음 |  |
| 협곡 | 됨 [V1] | 확인 못 함 |  |
| 바다로 바꾸기 | 됨 [V1] | 안 됨 · 명령 목록에 없음 |  |
| 청크 다시 만들기 | 됨 [V1] | 됨 · CMD-EDIT-25 |  |
| 나선 계단 | 됨 [V1] | 안 됨 · 명령 목록에 없음 |  |
| 브러시 안을 2차원·3차원으로 돌리기 | 됨 [V1] | 일부 · CMD-EDIT-17 | 선택 영역으로 |
| 광석 찾기(스캐너) | 됨 [V1] | 일부 · CMD-SELECTION-COUNT-01 |  |
| 엔티티 소환·지우기 | 됨 [V1] | 일부 · CMD-NEAR-05 |  |
| 번개·유성·열선 | 됨 [V1] | 일부 · CMD-SYS-ARGS-06 | 번개는 명령 브러시로 됩니다 |
| 표지판 글 덮어쓰기 | 됨 [V1] | 됨 · `/bp near sign` |  |
| 클론 스탬프 | 됨 [V1] | 됨 · BRG-CLIP-01 |  |
| 스텐실 목록에서 무작위 | 됨 [V1] | 확인 못 함 |  |
| 자 | 됨 [V1] | 됨 · 코드만: `RulerLabelRenderer` |  |
| 레드스톤 세기 보기 | 됨 [V1] | 안 됨 · 명령 목록에 없음 |  |
| 해안 만들기(개발 중) | 됨 [V1] | 안 됨 · 명령 목록에 없음 |  |
| 좌표 위 땅으로 이동 | 됨 `/goto` [V1] | 일부 · CMD-NAV-01 |  |
| 클라이언트 화면 | 확인 못 함 | 됨 · GUI-21 |  |
| 나무 심기 | 됨 [S23] | 됨 · TL-01 |  |
| 레드스톤 부품 방향 한꺼번에 돌리기 | 됨 [S24] | 안 됨 · 코드에서 못 찾음 |  |
| 눈 원뿔 쌓기 | 됨 [S25] | 안 됨 · 코드에서 못 찾음 |  |
| 엔티티 태우기 | 됨 [S26] | 확인 못 함 |  |

### 4.6 바닐라 명령·블록

| 기능 | 바닐라 명령·블록 | BuildPali | 메모 |
|---|---|---|---|
| 채우기 | 됨 [M6] | 됨 · CMD-EDIT-01 |  |
| 빈 곳만 채우기 | 됨 [M6] | 됨 · CMD-MASK-04 |  |
| 속은 두고 겉만 | 됨 [M6] | 됨 · CMD-EDIT-08 |  |
| 속은 비우고 겉만 | 됨 [M6] | 일부 · CMD-EDIT-11 | 채운 뒤 비웁니다 |
| 아이템을 떨구며 부수기 | 됨 [M6] | 확인 못 함 |  |
| 업데이트 없이 놓기 | 됨 [M6] | 됨 · CMD-SYS-PERF-02 | 1.21.1보다 새 버전의 옵션입니다 |
| 한 블록만 골라 바꾸기 | 됨 [M6] | 됨 · CMD-EDIT-03 |  |
| 한 번에 32,768칸 넘게 | 일부 [M6] | 됨 · NF-02 | 바닐라는 게임 규칙으로 늘립니다 |
| 복사 | 됨 [M4] | 됨 · CMD-EDIT-14 |  |
| 공기 빼고 복사 | 됨 [M4] | 됨 · CMD-EDIT-15 |  |
| 겹치는 자리로 복사 | 됨 [M4] | 됨 · CMD-EDIT-14 |  |
| 다른 차원으로 복사 | 됨 [M4] | 확인 못 함 |  |
| 바이옴 채우기 | 됨 [M7] | 됨 · UT-08 |  |
| 한 바이옴만 바꾸기 | 됨 [M7] | 일부 · CMD-MASK-04 |  |
| 지형지물·구조물 놓기 | 됨 [M8] | 됨 · GEN-09 |  |
| 직소로 이어 만들기 | 됨 [M8] | 안 됨 · 코드에서 못 찾음 |  |
| 저장한 구조물 놓기 | 됨 [M8] | 됨 · CMD-SCHEM-01 |  |
| 구조물 블록으로 저장(48칸까지) | 됨 [M3] | 됨 · CMD-SCHEM-01 |  |
| 구조물을 일부만 놓기(온전함) | 됨 [M3] | 일부 · CMD-MASK-04 | 확률 마스크로 |
| 블록 상태 바꾸기(디버그 막대) | 됨 [M1] | 됨 · TL-03 |  |
| 엔티티 소환 | 됨 [M10] | 됨 · CMD-ENTITY-01 |  |
| 엔티티 데이터 고치기 | 됨 [M5] | 됨 · GUI-16 |  |
| 명령 블록에서 실행 | 확인 못 함 | 됨 · CMD-RUN-04 |  |
| 함수 파일로 여러 줄 실행 | 확인 못 함 | 됨 · CMD-RUN-04 |  |
| 되돌리기 | 확인 못 함 | 됨 · CMD-HISTORY-01 | 바닐라에는 명령을 찾지 못했습니다 |
| 좌표 없이 선택해서 쓰기 | 안 됨 [M6] | 됨 · SELG-WAND-01 |  |

## 5. 다른 도구에는 있고 BuildPali에는 없는 것

빌더가 아쉬워할 순서로 적었습니다. 순서는 이 문서를 쓴 사람의 판단이며, 사용자에게 물어본 결과가 아닙니다. "만들기"도 제안일 뿐이고 로드맵에는 넣지 않았습니다.

### 5.1 먼저 볼 것

| 순서 | 없는 것 | 있는 곳 | 제안 | 까닭과 지금 하는 방법 |
|---|---|---|---|---|
| 1 | 바이옴을 블록과 함께 옮기기(복사·붙여넣기·옮기기·쌓기) | WorldEdit, FAWE | 만들기 | 지형을 옮기면 풀·물 색이 달라집니다. 지금은 옮긴 뒤 `/bp edit biome set`으로 다시 칠해야 합니다 |
| 2 | 길 도구: 점마다 너비와 블록 | Axiom | 뺌 | 처음과 끝의 너비(`width=7..3`)와 길을 따라 섞는 재료(`gradient(path,...)`)까지만 두기로 했습니다 |
| 3 | 놓기 옵션: 겹치는 블록 합치기, 땅에 내려앉히기 | Axiom | 만들기 | 나무나 집을 비탈에 여러 번 놓을 때마다 높이를 맞춰야 합니다. 지금은 기즈모나 `at=`으로 직접 맞춥니다 |
| 4 | 보기 도움: 바이옴 색, 참고 그림, 밝게 보기, 충돌 모양·빛 블록 보기, 물 투명도 | Axiom | 만들기 | 블록을 바꾸지 않는 화면 기능이라 위험이 적습니다. 바이옴 색과 참고 그림을 먼저 권합니다 |
| 5 | 대각선·임의 간격으로 옮기기·쌓기 | WorldEdit, Axiom | 만들기 | 비스듬한 계단·지붕을 한 줄로 만듭니다. 지금은 `/bp edit move`를 축마다 나눠 두 번 이상 실행합니다 |
| 6 | 물체의 빈 곳 메우기 | Axiom | 만들기 | 돌리거나 키운 물체에 생긴 구멍을 한 번에 막습니다. 지금은 `/bp near fill`과 이음 메우기 브러시로 자리마다 고칩니다 |
| 7 | 반복문이 있는 스크립트 | WorldEdit, FAWE, Axiom | 이미 됨(일부) | 언어를 넣지 않기로 정했습니다(`CMD-TEMPLATE-04`). 한 줄 되풀이는 `/bp edit clone`에 `for=(i=1..5)`를 붙이고, 여러 줄은 매크로로 합니다. 한 칸에서 여러 칸을 놓는 도구가 정말 필요한지 사용자에게 묻는 것이 먼저입니다 |
| 8 | 복사·잘라내기에 마스크와 남길 블록 | WorldEdit, FAWE | 만들기 | 나무만 복사하거나 땅에서 떼어 낸 자리를 흙으로 채우는 일입니다. 지금은 선택을 마스크로 거른 뒤 복사하고, 빈자리는 `/bp edit replace`로 다시 채웁니다 |
| 9 | 도형 더 만들기: 다면체, 정다각형, 나선, 초구, 벽 두께 | WorldEdit, FAWE, Axiom | 만들기 | 벽 두께와 정다각형, 나선 차례로 권합니다. 지금은 `/bp edit generate`에 식을 써야 합니다 |
| 10 | 브러시 클립보드 찍기 옵션: 공기·엔티티·바이옴 | WorldEdit, FAWE, Axiom | 만들기 | 무작위 회전과 뒤집기는 에디터에 있습니다. 여러 모양은 `/bp schematic loadall`로 섞을 수 있습니다 |
| 11 | 블록을 눌러 누가 바꿨는지 보기 | FAWE | 만들기 | 여럿이 짓는 서버에서 관리자가 찾습니다. 기록은 이미 있어서 보여 주는 도구만 있으면 됩니다. 지금은 `/bp history find`를 씁니다 |
| 12 | 주석 함께 보기, 그림·테두리 주석 | Axiom | 만들기 | 여럿이 짓는 팀에서 자리와 할 일을 알리는 데 씁니다. 지금은 혼자만 보입니다 |
| 13 | 월드 백업에서 고른 곳만 되살리기 | WorldEdit, FAWE | 만들기(나중) | 기록이 없는 사고(폭발, 다른 모드)에서 되살립니다. 미리 저장해 둔 자리는 `/bp history snapshot`으로 됩니다 |
| 14 | 서바이벌에서 가방의 블록 쓰기 | WorldEdit, FAWE | 뺌 | BuildPali는 건축 서버와 크리에이티브용입니다. 재료를 세는 편집은 되돌리기와 작업 대기열까지 바꿔야 합니다 |
| 15 | Paper·NeoForge 서버 | WorldEdit, FAWE, Axiom | 이미 계획에 있음 | 다른 로더·버전은 [ROADMAP](ROADMAP.md)에 있습니다. 쓸 수 있는 사람 수에는 가장 크게 영향을 줍니다 |

### 5.2 나머지

| 제안 | 없는 것 | 까닭과 지금 하는 방법 |
|---|---|---|
| 만들기 | 비운 속을 다른 블록으로, 다른 시드로 다시 만들기, 바이옴도 다시 만들기, 물풀까지 빼기, 다른 방향으로 메우기, 눈을 여러 층 쌓기, 눈 쌓기(층), 마스크를 건 분포, 날짜순 정렬, 핫바 칸 번호, 맨 위만 / 맨 아래만 | 작은 옵션 하나로 됩니다 |
| 만들기 | 마술봉: 수평만 켜고 끄기, 마술봉: 끌어서 여러 종류 고르기, 맨해튼 거리·각도, 점 여러 개로 이어 재기·나누기, 원을 그려 재기, 대칭: 블록 모서리·꼭짓점 기준, 대칭: 손으로 놓는 블록에도, 브러시 모양: 팔면체, 브러시 모양: 타원체·캡슐·쌍원뿔·원뿔, 회전 방식: RotSprite, 매끈한 2배·3배(Scale2x·3x), 글자: 계단·반 블록으로 매끈하게, 태그·작가 붙이기, 휠로 마스크·패턴·클립보드 바꾸기 | 화면 도구의 옵션입니다 |
| 만들기(나중) | 클릭할수록 넓어지는 직육면체, 색 공간에 블록 늘어놓기, 가까운 도형끼리 녹아 붙기(메타볼), 삼각형 띠·부채꼴, 흩뿌리기: 바닥을 땅까지 잇기, 흩뿌리기: 놓기 전에 하나씩 고치기, 흩뿌리기: 벽·천장에, 광석 높이·희귀도 하나하나 정하기, 동굴 크기·높이·덩어리 정하기, 노이즈: 월리·메타볼·흰 잡음, 노이즈: 겹 수·세기·찌그러뜨리기, 노이즈: 축마다 다른 크기, 회전: 세 축, 패턴으로 덮어쓰기, 여러 변환 중 무작위·차례대로, 위로 휜 현수선, 재시작 뒤에도 클립보드 남기기, 디스플레이 묶기, 디스플레이를 아이템으로 복사, 다른 사람에게 이동(화면 목록), 빈손 상태 바꾸기: 계단·반 블록·이끼로, 비행 관성 끄기, 비행: 보는 쪽으로 날기, 핫바 바꾸기: 그 아이템이 있는 핫바로 자동으로, 작은 블록도 한 칸 크기로 누르기, 물을 손으로 부수기, 블록 든 채 상자 안 열리게, 누른 키 보여 주기, 식으로 바이옴 정하기, 식 결과로 재료까지 고르기, 쓸 수 없는 블록 정하기, 사람마다 폴더 나누기, 명령으로 능력 켜고 끄기 | 쓰는 사람이 적거나, 지금 방법으로도 비슷하게 됩니다 |
| 이미 됨 | 한 명령으로 모서리 여러 개 정하기 | `/bp selection pos1`과 `/bp selection pos2`를 차례로 씁니다 |
| 이미 됨 | 청크 좌표로 고르기 | 청크 안에 서서 `/bp selection chunk`를 씁니다 |
| 이미 됨 | 몹 지우기: 동물·애완·주민 등 고르기 | 동물은 `/bp near remove entity`에 종류를 적어 지웁니다 |
| 이미 됨 | 인터넷으로 공유, 주소에서 바로 불러오기 | `/bp schematic code`로 글자 코드를 주고받습니다. 웹 서비스는 두지 않기로 했습니다 |
| 이미 됨 | 그림을 주소(URL)에서 받기 | 그림 파일을 폴더에 넣고 `/bp generate image`를 씁니다. 서버가 아무 주소나 받는 것은 보안 위험입니다 |
| 이미 됨 | 칸마다 클립보드 통째로 | `/bp schematic loadall`과 `/bp tool brush scatterclipboard`을 함께 씁니다 |
| 이미 됨 | 종류 이름을 정규식으로 바꾸기 | 마스크 `regex('…')`로 고르고 `/bp edit remap material`로 바꿉니다 |
| 이미 됨 | 이어진 물체를 복사해 찍기 | 이어진 것을 `/bp selection connected`로 고르고 복사해 클립보드 브러시로 찍습니다 |
| 이미 됨 | 수식 패턴 | 조건이 식이면 마스크 `expr(...)`로 거릅니다 |
| 뺌 | 기록 가져오기, 청크 지우기, 다른 월드를 편집 대상으로, 놓는 순서 바꾸기 | FEATURES의 "범위 밖"에 이유가 있습니다 |
| 뺌 | Axiom 설계도 .bp | 파일 형식이 공개돼 있지 않습니다. Axiom에서 `.schem`으로 내보내면 읽습니다 |
| 뺌 | 수식 변형이 클립보드에서 읽기, 바이옴을 정해 다시 만들기, 다시 만든 것을 클립보드로, 구조물 공허 블록 포함, 붙이지 않고 선택만, 붙일 자리의 엔티티 지우기, 선택을 CSV로, 옛 버전용으로 내보내기, 클립보드와 같은 블록, 떨어지는 구, 왼손 브러시 따로, 게임 등록 목록 찾기, 다른 버전에 없는 블록 표시, 베드록 리소스 팩의 블록 보기, 편집할 수 있는 땅 고르기 | 건축에 쓰임이 적거나, 한 게임 버전만 다루는 지금 구조와 맞지 않습니다 |
| 만들기(나중) | 노이즈 미리보기 | 노이즈를 칠하기 전에 옵션 창에서 작은 그림으로 봅니다 |

### 5.3 4절의 도구에만 있는 것

5.1과 따로 세웠습니다. 여기서는 첫 줄이 가장 아쉽습니다.

| 순서 | 없는 것 | 있는 곳 | 제안 | 까닭과 지금 하는 방법 |
|---|---|---|---|---|
| 1 | 설계도를 월드에 계속 띄워 두고 층별로 보며 짓기, 여러 개 함께 띄우기 | Litematica | 만들기 | 손으로 짓는 사람이 Litematica를 쓰는 까닭입니다. BuildPali의 미리보기는 놓기 전에만 보입니다. 지은 뒤의 검사(CMD-SCHEM-07)는 이미 있습니다 |
| 2 | 부채꼴로 여러 조각 대칭 | Effortless Building | 만들기 | 둥근 건물에 씁니다. 지금은 네 조각까지입니다. 이미 지은 것은 `/bp edit revolve`로 돌려 붙입니다 |
| 3 | 손에 든 블록으로 줄·벽·바닥을 눌러서 바로 놓기 | Effortless Building | 만들기(나중) | 지금은 선택하고 채웁니다 |
| 4 | 나선 계단 | FastAsyncVoxelSniper | 만들기(나중) | 지금은 수식으로 모양을 만듭니다 |
| 5 | 크기 한도를 권한에 따라 다르게 | FastAsyncVoxelSniper | 이미 됨 | 권한 그룹마다 한도를 줍니다(ADM-CFG-10) |
| 6 | 맞는 블록을 자동으로 집어 놓기 | Litematica | 만들기(나중) | 1번이 있어야 뜻이 있습니다 |
| 7 | 직소로 이어 만들기 | 바닐라 | 뺌 | 바닐라 `/place jigsaw`를 그대로 쓰면 됩니다 |
| 8 | 가방의 재료, 도구 내구도, 창고 모드 | Effortless Building | 뺌 | BuildPali는 크리에이티브와 건축 서버용입니다 |
| 9 | 게임 밖에서 지도 전체 그리기, 시드로 바이옴 지도 보기, 태블릿 필압 | WorldPainter | 뺌 | 다른 종류의 도구입니다. WorldPainter로 큰 틀을 만들고 BuildPali로 다듬으면 됩니다 |
| 10 | 레드스톤 세기 보기, 번개·유성·열선, 바다로 바꾸기 | FastAsyncVoxelSniper | 뺌 | 건축에 쓰임이 적습니다 |
| 11 | 강 그리기(바닥과 비탈까지) | WorldPainter | 만들기(나중) | 지금은 `/bp near sculpt`와 물 채우기로 나눠 합니다 |
| 12 | 설계도와 다른 자리에 못 놓게 막기, 창고에서 재료 표시 | Litematica | 만들기(나중) | 1번이 있어야 뜻이 있습니다 |
| 13 | 설계도를 버전으로 나눠 관리, 붙이기를 함수 파일로 내보내기, 레드스톤 방향 돌리기, 눈 원뿔, 땅속 협곡 | Litematica, FastAsyncVoxelSniper, WorldPainter | 뺌 | 쓰는 사람이 적습니다. 버전은 설계도 이름과 편집 기록으로 나눌 수 있습니다 |

## 6. 다른 도구가 더 나은 것, 이름은 같고 결과가 다른 것

### 6.1 둘 다 되지만 다른 쪽이 더 나은 것

| 기능 | 더 나은 쪽 | 차이 |
|---|---|---|
| 자동 음영 | Axiom | 해 각도, 주변 가림, 빛 반사, 디더가 있습니다. BuildPali는 빛 방향 하나와 팔레트입니다 |
| 도형 종류 | Axiom | 다면체, 나선, 정다각형 등이 더 있고, 놓기 전에 기즈모로 고칩니다 |
| 길 도구 | Axiom | 점마다 굵기와 블록을 정합니다. BuildPali는 처음과 끝의 너비만 정하고 재료는 길을 따라 섞습니다 |
| 노이즈 칠하기 | Axiom | 노이즈 종류와 겹 수, 축마다 다른 크기를 고릅니다 |
| 높이·지형 도구 | Axiom | 다듬을 때 블록 비율과 가장자리 처리를 정하고, 원뿔꼴 비탈도 만듭니다 |
| 자 | Axiom | 각도, 맨해튼 거리, 점 여러 개, 원이 됩니다 |
| 물 | Axiom | 흐르는 길이와 품질을 정하는 붓이 있습니다. BuildPali는 공 모양으로 채우거나 뺍니다 |
| 보기 옵션 | Axiom | 바이옴 색, 충돌 모양, 참고 그림, 밝기, 물 투명도 |
| 스크립트 | WorldEdit, FAWE, Axiom | 반복문과 변수가 있습니다. BuildPali는 식과 되풀이 옵션만 있습니다 |
| 광석·동굴 | FAWE | 광석마다 높이와 희귀도, 동굴의 크기와 높이를 하나씩 정합니다 |
| 변환 | FAWE | 세 축 회전, 패턴 덮어쓰기, 차례대로·무작위 변환이 더 있습니다 |
| 브러시 휠 | FAWE | 크기와 거리 말고도 마스크, 패턴, 클립보드를 휠로 바꿉니다 |
| 땅 보호 | FAWE | 여러 보호 플러그인을 바로 지원합니다 |
| 복사 옵션 | WorldEdit, FAWE | 바이옴, 마스크, 남길 블록을 정합니다 |
| 설계도 보며 짓기 | Litematica | 설계도를 띄워 두고 층별로 보며 블록을 자동으로 집어 놓습니다 |
| 서바이벌 | Effortless Building | 가방의 재료와 도구 내구도를 씁니다 |
| 큰 지형을 처음부터 | WorldPainter | 게임 밖에서 지도 전체를 그립니다 |
| 브러시 크기 | FastAsyncVoxelSniper | 500까지입니다. BuildPali는 128까지입니다 |
| 지원 환경과 언어 | WorldEdit, Effortless Structure | 여러 로더와 게임 버전, 더 많은 언어를 지원합니다 |

### 6.2 이름은 같고 결과가 다른 것

문서에 적힌 규칙을 비교한 것입니다.

| 기능 | WorldEdit·FAWE | BuildPali |
|---|---|---|
| 붙여넣기 자리 | 복사할 때 서 있던 자리와의 관계를 지킵니다 | 클립보드의 가장 작은 모서리를 서 있는 자리에 놓습니다(CLG-PASTE-01) |
| 자연화 | 맨 위 풀, 흙 세 칸, 그 아래 돌 | 맨 위 풀, 흙 두 칸. 그 아래는 그대로(CMD-EDIT-05) |
| 90도가 아닌 회전 | 보간하지 않으므로 90도 배수를 권합니다 | 블록 수가 그대로인 방식으로 돌립니다(CLG-ROT-02) |
| 다듬기 | 높이맵으로 다듬습니다 | 굴이나 돌출부가 있으면 3차원으로 다듬습니다(BRG-SMOOTH-04) |
| 스냅샷 되살리기 | 월드 백업에서 읽습니다 | 미리 저장한 영역에서 읽습니다(CMD-HISTORY-SNAPSHOT-01) |
| 숲·꽃 밀도 | 0~100 | 0~1. WorldEdit 호환 이름으로 부르면 바꿔서 넘깁니다 |
| 마스크의 쉼표 | WorldEdit는 블록끼리 "또는" | 쉼표 대신 논리 기호를 씁니다. WorldEdit 표기를 치면 고친 예를 보여 줍니다(CMD-MASK-05) |
| 떨어지는 블록 브러시 | 옵션으로 맨 위 높이부터 떨어뜨립니다 | 브러시 반경 안에서만 떨어뜨립니다(BRG-GRAV-01) |

Axiom과 이름이 같은 도구(깨뜨리기, 녹이기, 거칠게, 일그러뜨리기)의 결과는 문서로 비교할 수 없어 8절에 넣었습니다.

## 7. BuildPali에만 있는 것

### 7.1 WorldEdit, FAWE, Axiom에 모두 없는 것으로 확인한 것

WorldEdit와 FAWE는 전체 명령 목록에, Axiom은 도구·메뉴·명령 목록에 없습니다. 2026-12-29에 본 공식 문서와 2026-12-30에 본 Axiom 6.0.5 화면 기준이며, 문서에 적히지 않은 기능까지 없다는 뜻은 아닙니다.

- 끌어서 구·원기둥·타원체 고르기 (GS-TOOL-03)
- 걸어 다닐 수 있는지 검사 (CMD-SELECTION-CHECK-01)
- 떨어질 블록 검사 (CMD-SELECTION-CHECK-03)
- 두 블록 맞바꾸기 (CMD-EDIT-26)
- 목표 밝기에 맞춰 광원 놓기 (CMD-EDIT-LIGHT-PLACE-01)
- 어두운 칸 찾기 (CMD-EDIT-LIGHT-DARK-01)
- 모양 만든 나무 (CMD-GEN-07)
- 지도 그림(평평·계단) (CMD-GEN-12)
- 미로 (CMD-GEN-MAZE-01)
- 미로: 여러 층·출구·난이도 (CMD-GEN-MAZE-06, CMD-GEN-MAZE-11)
- 회전 방식: 칸 수가 그대로인 전단 (CLG-ROT-02)
- 클립보드 속 비우기·가운데 채우기 (CLG-APPLY-01, CLG-APPLY-02)
- 웹에서 볼 수 있는 3차원 파일(.html) (코드만: `Web3DViewerExporter`)
- 설계도대로 지었는지 검사 (CMD-SCHEM-07)
- 여러 편집을 하나로 묶기 (`/bp history compound start`)
- 영역을 스냅샷으로 저장해 두기 (CMD-HISTORY-SNAPSHOT-01)
- 선택·클립보드·도구 기록 따로 되돌리기 (CMD-HISTORY-02)
- 개수를 정확히 맞춘 섞기 (CMD-PAT-14)
- 편집마다 하나만 골라 쓰기 (CMD-PAT-13)
- 살아남지 못할 블록 피하기(빈 곳 위 모래 등) (CMD-PAT-12)
- 밝기 (코드만: `BrightnessMask`)
- 자연 표면 한 번에 칠하기(풀·모래 등) (CMD-PAT-10)
- 명령으로 엔티티 옮기기·돌리기 (CMD-ENTITY-03)
- 청크 미리 만들기 (`/bp world chunk pregenerate`)
- 명령 팔레트(찾아서 실행) (GS-PAL-01)
- 화면 동작을 명령으로 보고 복사 (CMD-FORM-02)
- 짧은 이름 만들기(별칭) (CMD-SYS-ALIAS-01)
- 별칭에 인자 자리 (CMD-SYS-ALIAS-02)
- 명령 기록해 다시 실행(매크로) (CMD-SYS-MACRO-01)
- 옵션 하나로 명령을 값만 바꿔 되풀이 (CMD-OPT-05)
- 저장해 두고 어느 명령에서나 부르는 변수($이름) (CMD-SYS-ARGS-01)
- 명령 옵션에서 파일의 목록을 한 줄씩 쓰기 (CMD-OPT-08)
- 말로 시키는 편집(AI) (CMD-AI-01)
- 다른 AI 도구 연결(MCP) (CMD-AI-MCP-01)
- 건축물 평가 (CMD-AI-07)
- 주변 구조물을 물체로 찾기 (CMD-OBJECT-01)
- 물체 옮기면 덮었던 자리 되살리기 (CMD-OBJECT-14)
- 편집 멈췄다 이어 하기 (CMD-SYS-JOB-02)

### 7.2 어느 도구에서도 찾지 못했지만 하나 이상은 확인하지 못한 것

어느 도구를 확인하지 못했는지는 3절의 "확인 못 함" 칸에 있습니다. "BuildPali에만 있다"고 쓰지 않습니다.

- 위로만 / 아래로만 끝까지 (CMD-SELECTION-13)
- 놓은 뒤에도 고칠 수 있는 도형 (CMD-OBJECT-19)
- 글자 코드로 주고받기 (CMD-SCHEM-05)
- 되돌릴 때 뒤에 남이 바꾼 칸 남기기 (CMD-HISTORY-03)
- 가지치기(되돌린 뒤 새 편집을 해도 옛 갈래 남김) (`/bp history branch list`)
- NBT 값 안에서 번호 매기기 (CMD-PAT-16)
- 브러시 설정 바꾼 것 되돌리기 (BRG-HIST-01)
- 갑옷 거치대 자세 편집 (GUI-15)
- 덮어쓸 곳·못 바꿀 곳을 색으로 (GS-GHOST-02)
- 물체의 크기 다시 바꾸기 (CMD-OBJECT-12)
- 취소할 때 바뀐 것까지 되돌리기 (CMD-SYS-JOB-02)

재료 목록과 설계도 검사는 Litematica에 있고, 엔티티를 명령으로 옮기는 일은 바닐라 명령으로도 되므로 뺐습니다. 4절의 도구에 대해서는 위 목록을 하나하나 확인하지 않았습니다.

## 8. 아직 남은 확인

여기 없는 "확인 못 함"은 어느 쪽이든 결정이 달라지지 않으므로 그대로 둡니다.

### 8.1 서버에서 한 번에 뽑을 목록

시험 서버 두 개(Paper에 FAWE, Fabric에 WorldEdit)에서 같은 스크립트로 뽑습니다. 이 문서를 쓰면서는 돌리지 않았습니다. 결과에는 플러그인 버전과 게임 버전을 함께 적습니다.

**1. 명령 전체.** 콘솔에서 `//help -p 1`부터 마지막 쪽까지 받고, 나온 명령마다 `//help <명령>`, 하위 명령이 있으면 `//help -s <명령>`을 받습니다. 명령마다 이름, 별칭, 인자, 옵션, 설명을 한 줄로 남깁니다. 3절의 "안 됨"은 공식 목록에 없다는 근거뿐이므로, 여기에 나오면 고칩니다.

**2. 탭 완성.** 접속한 플레이어로 아래 글자까지 치고 완성 목록을 받습니다.

| 칠 것 | 정해지는 줄 |
|---|---|
| `//set `, `//set #`, `//set ##`, `//set ^`, `//set *`, `//set p` | 패턴 전체, 첫째 모서리의 블록, 태그와 상태를 함께 무작위로 |
| `//gmask `, `//gmask #`, `//gmask ~`, `//gmask \|` | 마스크 전체, 꼭짓점까지 둘레 전체 |
| `//sel `, `//sel fuzzy ` | 마술봉 줄 10개(FAWE) |
| `//expand 5 `, `//shift 5 ` | 대각선 방향, 위로만·아래로만 |
| `//schem save -f `, `//schem load -f ` | 파일 형식 줄 |
| `/brush `, 브러시마다 `/brush <이름> ` | 브러시 전체와 옵션, 브러시 모양, 눈 쌓기 |
| `//world `, `/worldedit ` | 다른 월드를 편집 대상으로, 편집 추적 메시지 |

**3. 실행해서 글로 답이 나오는 것.** 평지에 5칸 상자를 골라 두고 실행한 뒤, 나온 메시지와 `/data get block` 결과를 남깁니다.

| 실행 | 정해지는 줄 |
|---|---|
| `//schem formats` | `.nbt` 읽기, `.litematic` 쓰기 |
| `//set oak_sign\|a\|b`, `//set player_head\|<이름>`, `//set pos1`, `//set ##*slabs` | 표지판 글, 머리 스킨, 첫째 모서리의 블록, 태그와 상태(FAWE) |
| `//sphere stone 2.5` | 소수 크기(FAWE) |
| `//copy` 뒤 다른 월드에서 `//paste` | 다른 월드로 가져가기 |
| `//copy` `//rotate 90` `//undo` `//paste` | 클립보드 변환을 되돌리기 |
| 두 사람: 가가 `//set stone`, 나가 그 가운데 한 칸을 바꾸고, 가가 `//undo` | 되돌릴 때 뒤에 남이 바꾼 칸 남기기(FAWE) |
| FAWE: 가를 `//rollback`한 뒤 `//history restore` | 롤백을 어디까지 돌려놓는지. [WorldEdit에서 옮겨 오기](guides/user-guides/FROM_WORLDEDIT.md) 3.4절의 문장이 여기에 걸려 있습니다 |

설정 폴더의 `worldedit-config.yml`, `config.yml`(FAWE), `worldedit.properties`(Fabric)도 복사해 기본 기록 개수와 명령 기록 항목을 확인합니다.

### 8.2 게임에서 볼 것

한 번 들어가서 한 묶음을 끝냅니다.

- [ ] **BuildPali만 켜고, 화면에서.** 있으면 "됨"으로, 없으면 5절로 옮깁니다. 이동 기즈모를 물체 방향에 맞추기, 길 도구의 점과 붙여넣기 미리보기를 기즈모로 옮기기, 한 겹 면 밀기, 소수 크기, 브러시 모양 상자, 바이옴을 기둥째 칠하기, 그라데이션 양 끝 고정, 디스플레이 미세 조정과 가운데 클릭.
- [ ] **BuildPali 서버에 모드 없는 클라이언트로 접속.** 명령만으로 고르고 편집하고 되돌려 봅니다. 되면 "클라이언트에 모드 없이 쓰기"를 소개에 쓸 수 있습니다.
- [ ] **같은 언덕, 같은 크기로 Axiom과 BuildPali.** 다듬기, 녹이기, 이음 메우기, 거칠게, 깨뜨리기를 나란히 찍습니다. 결과가 뚜렷이 다르면 6.2에 적고, 우리 쪽이 못하면 고칩니다.
- [ ] **같은 건물을 22.5도와 45도로.** Axiom의 두 회전 방식과 BuildPali에서 빠진 블록 수를 셉니다. 7.1의 "칸 수가 그대로인 전단"을 내세울 수 있는지가 정해집니다.
- [ ] **Axiom에서 남은 것.** 슬라이더 끝보다 큰 크기(예: 구 지름 300)로 실제로 만들어지는지, 여러 명이 있는 서버에서 권한과 한도가 어떻게 되는지 봅니다. 큰 편집, 재시작 뒤의 클립보드, 넓히기 창은 확인했습니다(9절).
- [ ] **FTB Chunks를 함께 켜고** 남의 땅을 편집해 봅니다. 막히지 않으면 땅 보호 설명을 고칩니다.

## 9. 읽은 문서

모두 2026-12-29에 읽었습니다.


### WorldEdit 문서 (29쪽)

[W1] commands, [W2] config, [W3] faq, [W4] index, [W5] install, [W6] localisation, [W7] permissions, [W8] quickstart, [W9] source-code, [W10] support, [W11] usage, [W12] usage/clipboard, [W13] usage/general, [W14] usage/general/history, [W15] usage/general/masks, [W16] usage/general/patterns, [W17] usage/general/sessions, [W18] usage/generation, [W19] usage/navigation, [W20] usage/other, [W21] usage/other/craftscripts, [W22] usage/other/expressions, [W23] usage/regions, [W24] usage/regions/regionops, [W25] usage/regions/selections, [W26] usage/snapshots, [W27] usage/tools/brushes, [W28] usage/tools/tools, [W29] usage/utilities

### FAWE 문서 (24쪽)

[F1] api/api-examples, [F2] commands-in-detail/administrative, [F3] commands-in-detail/analysis, [F4] commands-in-detail/basic-commands, [F5] commands-in-detail/biomes, [F6] commands-in-detail/commands, [F7] commands-in-detail/geometry, [F8] commands-in-detail/nature, [F9] commands-in-detail/navigation, [F10] commands-in-detail/schematic, [F11] commands-in-detail/selection, [F12] customization/configuration, [F13] customization/permissions, [F14] features/brushes, [F15] features/main-commands-and-permissions, [F16] features/masks, [F17] features/patterns, [F18] features/selection, [F19] features/tool-items, [F20] features/transforms, [F21] getting-started/faq, [F22] getting-started/installation, [F23] home, [F24] index

### Axiom 문서 (95쪽)

[A1] advanced/commands, [A2] advanced/configuration, [A3] advanced/intro, [A4] editor/windows/blueprints, [A5] builder/buildertools/clone, [A6] builder/buildertools/erase, [A7] builder/buildertools/extrude, [A8] builder/buildertools/intro, [A9] builder/buildertools/move, [A10] builder/buildertools/setupsymmetry, [A11] builder/buildertools/smear, [A12] builder/buildertools/stack, [A13] builder/colourpicker, [A14] builder/gradienthelper, [A15] builder/intro, [A16] builder/marker, [A17] contextmenu/blockattributes, [A18] contextmenu/capabilities/bulldozer, [A19] contextmenu/capabilities/forceplace, [A20] contextmenu/capabilities/intro, [A21] contextmenu/capabilities/noupdates, [A22] contextmenu/capabilities/replacemode, [A23] contextmenu/capabilities/tinker, [A24] contextmenu/displayentities, [A25] contextmenu/intro, [A26] editor/gizmos, [A27] editor/intro, [A28] editor/mainmenubar/edit, [A29] editor/mainmenubar/file, [A30] editor/mainmenubar/intro, [A31] editor/mainmenubar/operations, [A32] editor/mainmenubar/select, [A33] editor/mainmenubar/view, [A34] editor/placement, [A35] editor/selections, [A36] editor/toolpresets, [A37] editor/windows/activeblock, [A38] editor/windows/clipboard, [A39] editor/windows/history, [A40] editor/windows/intro, [A41] editor/windows/inventory, [A42] editor/windows/keybinds, [A43] editor/windows/palette, [A44] editor/windows/styleeditor, [A45] editor/windows/targetinfo, [A46] editor/windows/textannotations, [A47] editor/windows/toolmasks, [A48] editor/windows/tooloptions, [A49] editor/windows/views, [A50] editor/windows/worldproperties, [A51] index, [A52] intro, [A53] other/commerciallicense, [A54] other/intro, [A55] other/resources, [A56] other/whitelist, [A57] tools/drawing/freehanddraw, [A58] tools/drawing/intro, [A59] tools/drawing/melt, [A60] tools/drawing/modelling, [A61] tools/drawing/path, [A62] tools/drawing/rock, [A63] tools/drawing/sculptdraw, [A64] tools/drawing/shape, [A65] tools/drawing/stamp, [A66] tools/drawing/text, [A67] tools/drawing/weld, [A68] tools/fluid/floodfill, [A69] tools/fluid/fluidball, [A70] tools/fluid/intro, [A71] tools/heightmap/elevation, [A72] tools/heightmap/intro, [A73] tools/heightmap/slope, [A74] tools/intro, [A75] tools/manipulation/distort, [A76] tools/manipulation/extrude, [A77] tools/manipulation/intro, [A78] tools/manipulation/modify, [A79] tools/manipulation/roughen, [A80] tools/manipulation/shatter, [A81] tools/manipulation/smooth, [A82] tools/painting/biomepainter, [A83] tools/painting/gradientpainter, [A84] tools/painting/intro, [A85] tools/painting/noisepainter, [A86] tools/painting/painter, [A87] tools/painting/scriptbrush, [A88] tools/selection/boxselect, [A89] tools/selection/freehandselect, [A90] tools/selection/intro, [A91] tools/selection/lasso, [A92] tools/selection/magicselect, [A93] tools/utility/annotation, [A94] tools/utility/intro, [A95] tools/utility/ruler

### 릴리스 노트 (표에서 쓴 버전)

[A@1.5.0] 1.5.0, [A@2.0.0] 2.0.0, [A@2.4.2] 2.4.2, [A@2.5.0] 2.5.0, [A@2.7.0] 2.7.0, [A@2.8.1] 2.8.1, [A@3.1.0] 3.1.0, [A@3.2.1] 3.2.1, [A@4.2.0] 4.2.0, [A@4.4.0] 4.4.0, [A@4.6.2] 4.6.2, [A@4.9.0] 4.9.0, [A@5.0.0] 5.0.0, [A@5.1.0] 5.1.0, [A@5.4.1] 5.4.1, [A@6.0.0] 6.0.0, [A@6.2.0] 6.2.0, [A@Modrinth] axiom, [W@7.4.0] 7.4.0, [F@2.4.0] 2.4.0, [F@2.9.1] 2.9.1, [F@2.9.2] 2.9.2, [F@2.11.0] 2.11.0, [F@2.11.1] 2.11.1, [F@2.12.3] 2.12.3

### 공개 소스

[S1] WorldEdit ExpandCommands, [S2] WorldEdit MultiDirection, [S3] WorldEdit CuboidRegionSelector, [S4] WorldEdit QueryTool, [S5] WorldEdit PatternFactory, [S6] WorldEdit GenerationCommands, [S7] WorldEdit BuiltInClipboardFormat, [S8] WorldEdit SchematicCommands, [S9] WorldEdit BlockChange, [S10] WorldEdit LocalSession, [S11] WorldEdit EntityRemove, [S12] WorldEdit LocalConfiguration, [S13] WorldEdit PlatformCommandManager, [S14] WorldEdit EditSession, [S15] Litematica Hotkeys, [S16] Litematica Configs, [S17] Litematica ToolMode, [S18] WorldPainter River, [S19] WorldPainter Chasms, [S20] WorldPainter UndergroundPocketsLayer, [S21] WorldPainter GroundCoverLayer, [S22] WorldPainter Frost, [S23] FastAsyncVoxelSniper TreeSnipeBrush, [S24] FastAsyncVoxelSniper SetRedstoneRotateBrush, [S25] FastAsyncVoxelSniper SnowConeBrush, [S26] FastAsyncVoxelSniper JockeyBrush

### 이슈

[IF109] FAWE 109, [IW1287] WorldEdit 1287, [IF501] FAWE 501, [IF1786] FAWE 1786, [IW2505] WorldEdit 2505, [IW2804] WorldEdit 2804

### Litematica

[L1] Basic-Operations, [L2] Easy-Place, [L3] Frequently-Asked-Questions, [L4] wiki, [L5] Schematic-Editing, [L6] Schematic-Pasting, [L7] litematica

### Effortless Building, Effortless Structure

[E@4.0.0] CHANGELOG.md, [E@4.1.0] CHANGELOG.md, [E1] effortless-building, [E2] effortless

### WorldPainter

[P1] BiomesViewer, [P2] CavesAndTunnels, [P3] Controls, [P4] CustomBlocks, [P5] CustomBrushes, [P6] CustomObjects, [P7] FAQ, [P8] KeyboardShortcuts, [P9] Plugins, [P10] Populate, [P11] Scripting, [P12] TitleIndex

### FastAsyncVoxelSniper

[V1] fastasyncvoxelsniper

### 바닐라 (Minecraft Wiki)

[M1] Debug_Stick, [M2] Jigsaw_Block, [M3] Structure_Block, [M4] clone, [M5] data, [M6] fill, [M7] fillbiome, [M8] place, [M9] setblock, [M10] summon

### Axiom을 화면에서 본 기록

Axiom만 넣은 새 싱글플레이 월드(크리에이티브)에서 봤습니다. 코드와 jar는 들여다보지 않았습니다.

| 링크 | 본 것 |
|---|---|
| `G-menu` | 위쪽 메뉴 전부와 하위 메뉴, 창 목록 |
| `G-tools` | 도구 32개의 옵션 창, 붓 모양·칠하기 방식·노이즈·도형·선 종류 목록 |
| `G-mask` | 도구 마스크 창의 조건 목록: 블록, 위, 아래, 가까이, 이웃, 맞닿음, 바이옴, 높이, 각도, 선택 안, 하늘이 보임, 표면. 또는·그리고·아님·밀기로 묶습니다 |
| `G-paste` | 복사·놓기 옵션과 클립보드 창. 오버월드에서 복사한 441칸을 엔드에 붙였습니다. 게임을 다시 켜면 클립보드가 비어 있습니다 |
| `G-hist` | 속을 비우고, 빈 칸 하나에 명령으로 금 블록을 놓고, 되돌리면 금 블록까지 돌로 덮입니다. 되돌린 뒤 새 편집을 하면 되돌린 기록이 사라집니다. 선택한 것도 기록에 남아 되돌리고 다시 할 수 있지만, 선택을 지우면 그 기록이 사라집니다 |
| `G-sel` | 넓히기·줄이기 창은 모든 방향에 같은 수 하나를 받습니다. 분포 창은 블록, 개수, 비율을 보여 줍니다. 상자 선택의 줄이기 단추는 공기가 아닌 블록에 맞게 줄입니다 |
| `G-run` | 3,375,000칸 채우기가 묻지 않고 바로 시작됐고, 조명 진행률이 화면에 나왔고, 취소 단추나 키는 없었습니다. 물 빼기는 물, 물풀, 물에 잠긴 반 블록의 물을 함께 뺐습니다 |
| `G-win` | 바꾸기 창(원래 블록 하나, 새 블록 하나), 자동 음영 창, 단축키 목록, 블록 고르기 창 |
| `G-cmd` | 채팅에서 `/axiom` 뒤에 나온 명령 다섯 개(설정, 문서, 치트 켜기, 소개, 능력 켜고 끄기) |

### Axiom 도구의 크기 한도

Axiom 6.0.5 화면에서 슬라이더를 오른쪽 끝까지 끌어 본 값입니다. 오른쪽 칸은 Ctrl+클릭으로 더 큰 수를 직접 넣어 본 것입니다. "칸에 들어감"은 숫자가 그대로 남았다는 뜻이고, 그 크기로 편집이 되는지는 Painter의 반지름 60에서만 확인했습니다(23,170칸이 칠해졌습니다).

| 도구 | 항목 | 기본값 | 슬라이더 끝 | 더 큰 수 직접 넣기 |
|---|---|---|---|---|
| Magic Select | 개수 한도 / 틈 | 100,000 / 1 | 1,000,000 / 5 | 2,000,000 / 9가 칸에 들어감 |
| Freehand Select | 반지름 | 5 | 50 | 99,999가 칸에 들어감 |
| Lasso Select | 깊이 | 1 | 64 | 99,999가 칸에 들어감 |
| Painter | 반지름 | 5 | 50 | 99,999가 칸에 들어감. 60으로 칠해짐 |
| Noise Painter | 반지름 | 5 | 50 | 100이 칸에 들어감. 99,999를 넣는 도중 게임이 멈췄음 |
| Noise Painter | 노이즈 크기 / 겹 수 | 8 / 1 | 64 / 8 | 넣어 보지 않음 |
| Sculpt Draw | 반지름 / 세기 | 5 / 0.5 | 32 / 5 | 반지름 300이 칸에 들어감 |
| Rock | 반지름 / 노이즈 반지름 | 5 / 5 | 50 / 30 | 반지름 300이 칸에 들어감 |
| Rock | 다듬기 표준편차 / 녹여 붙이기 세기 | 2 / 2 | 5 / 3 | 넣어 보지 않음 |
| Weld, Melt | 반지름 / 세기 / 문턱 | 5 / 2 / 0.1 | 50 / 10 / 1 | 반지름 300이 칸에 들어감 |
| Text | 글자 크기 | 64 | 256 | 300이 칸에 들어감 |
| Shape | 지름(구) | 5 | 64 | 300이 칸에 들어감 |
| Path | 반지름 | 0 | 32 | 300이 칸에 들어감 |
| Modelling | 두께 | 1 | 16 | 300이 칸에 들어감 |
| Floodfill | 개수 한도 | 100,000 | 10,000,000 | 넣어 보지 않음 |
| Fluid Ball | 반지름 / 품질 / 흐르는 길이 | 5 / 10 / 8 | 50 / 100 / 16 | 반지름 300이 칸에 들어감 |
| Elevation | 반지름 / 높이 한도 / 속도 | 8 / 64 / 8 | 32 / 64 / 32 | 반지름 300이 칸에 들어감 |
| Slope | 반지름 / 높이 한도 | 8 / 64 | 32 / 64 | 반지름 300이 칸에 들어감 |
| Smooth | 반지름 / 세기 / 블록 비율 | 5 / 2 / 100% | 50 / 10 / 200% | 반지름 300이 칸에 들어감 |
| Distort | 반지름 / 크기 / 거리 / 반복 | 5 / 16 / 2 / 2 | 50 / 32 / 16 / 5 | 반지름 300이 칸에 들어감 |
| Roughen | 반지름 / 비율 / 최소 면 | 5 / 0.2 / 1 | 50 / 1 / 4 | 반지름 300이 칸에 들어감 |
| Blend | 반지름 / 번지는 거리 | 5 / 4 | 50 / 16 | 반지름 300이 칸에 들어감 |
| Shatter | 반지름 / 크기 / 너비 | 5 / 8 / 1 | 50 / 50 / 8 | 반지름 300이 칸에 들어감 |
| Extrude | 개수 한도 / 횟수 | 100,000 / 1 | 10,000,000 / 32 | 넣어 보지 않음 |

Biome Painter, Gradient, Script Brush, Freehand Draw, Stamp의 한도는 재지 않았습니다. 서버 설정으로 이 값이 더 줄어드는지도 보지 않았습니다.

### 읽지 못했거나 읽지 않은 것

- 릴리스 노트는 WorldEdit의 변경 기록 전체, FAWE의 릴리스 298개, Axiom의 Modrinth 릴리스 노트, Effortless Structure의 변경 기록을 훑었습니다.
- 이슈는 "확인 못 함"인 기능의 이름으로 WorldEdit와 FAWE에서만 찾았습니다. 전체를 읽지는 않았습니다. Axiom의 공개 이슈 목록은 찾지 못했습니다(안내하는 곳은 Discord입니다).
- Axiom 6.0.5 화면에서 열어 보지 않은 것: 빌더 모드 메뉴, 블록 고르기 창에서 상태를 바꾸는 방법, 설정 파일, 다른 플레이어가 있는 서버. 6.0.5 뒤에 더해진 기능은 릴리스 노트로만 확인했습니다.
- Axiom의 소개 영상은 보지 못했습니다.
- WorldEdit 문서의 개발자용 쪽(api 아래)은 읽지 않았습니다. 권한과 빠른 시작 쪽은 훑어보기만 했습니다.
- FAWE 문서의 개발자용 쪽(api 사용법)은 읽지 않았습니다.
- Axiom 문서는 공개된 쪽을 모두 읽었지만 6.x의 새 기능은 릴리스 노트의 짧은 글로만 확인했습니다.
- Litematica는 위키의 여섯 쪽과 소개 글, 소스의 설정·단축키·도구 목록을 읽었습니다. 표시 설정 하나하나는 비교하지 않았습니다. 여러 구역 쪽의 링크는 위키 첫 쪽으로 걸었습니다.
- FastAsyncVoxelSniper의 브러시는 문서의 이름과 설명으로 비교했고, 다른 VoxelSniper 갈래는 읽지 않았습니다.
- Effortless Building은 소개 글을, Effortless Structure는 소개 글과 변경 기록을 읽었습니다.
- Building Gadgets 2는 배포 쪽이 막혀서, goPaint와 goBrush는 문서가 없어져서, Arceon은 배포 쪽을 찾지 못해서 비교하지 않았습니다.
- jar는 어느 도구도 열어 보지 않았습니다. FAWE, Paper, Axiom의 소스도 읽지 않았습니다. 읽은 소스에서 코드를 가져오지 않았습니다.

[A@1.5.0]: https://modrinth.com/mod/axiom/version/1.5.0
[A@2.0.0]: https://modrinth.com/mod/axiom/version/2.0.0
[A@2.4.2]: https://modrinth.com/mod/axiom/version/2.4.2
[A@2.5.0]: https://modrinth.com/mod/axiom/version/2.5.0
[A@2.7.0]: https://modrinth.com/mod/axiom/version/2.7.0
[A@2.8.1]: https://modrinth.com/mod/axiom/version/2.8.1
[A@3.1.0]: https://modrinth.com/mod/axiom/version/3.1.0
[A@3.2.1]: https://modrinth.com/mod/axiom/version/3.2.1
[A@4.2.0]: https://modrinth.com/mod/axiom/version/4.2.0
[A@4.4.0]: https://modrinth.com/mod/axiom/version/4.4.0
[A@4.6.2]: https://modrinth.com/mod/axiom/version/4.6.2
[A@4.9.0]: https://modrinth.com/mod/axiom/version/4.9.0
[A@5.0.0]: https://modrinth.com/mod/axiom/version/5.0.0
[A@5.1.0]: https://modrinth.com/mod/axiom/version/5.1.0
[A@5.4.1]: https://modrinth.com/mod/axiom/version/5.4.1
[A@6.0.0]: https://modrinth.com/mod/axiom/version/6.0.0
[A@6.2.0]: https://modrinth.com/mod/axiom/version/6.2.0
[A@Modrinth]: https://modrinth.com/mod/axiom
[A1]: https://axiomdocs.moulberry.com/advanced/commands.html
[A2]: https://axiomdocs.moulberry.com/advanced/configuration.html
[A3]: https://axiomdocs.moulberry.com/advanced/intro.html
[A4]: https://axiomdocs.moulberry.com/editor/windows/blueprints.html
[A5]: https://axiomdocs.moulberry.com/builder/buildertools/clone.html
[A6]: https://axiomdocs.moulberry.com/builder/buildertools/erase.html
[A7]: https://axiomdocs.moulberry.com/builder/buildertools/extrude.html
[A8]: https://axiomdocs.moulberry.com/builder/buildertools/intro.html
[A9]: https://axiomdocs.moulberry.com/builder/buildertools/move.html
[A10]: https://axiomdocs.moulberry.com/builder/buildertools/setupsymmetry.html
[A11]: https://axiomdocs.moulberry.com/builder/buildertools/smear.html
[A12]: https://axiomdocs.moulberry.com/builder/buildertools/stack.html
[A13]: https://axiomdocs.moulberry.com/builder/colourpicker.html
[A14]: https://axiomdocs.moulberry.com/builder/gradienthelper.html
[A15]: https://axiomdocs.moulberry.com/builder/intro.html
[A16]: https://axiomdocs.moulberry.com/builder/marker.html
[A17]: https://axiomdocs.moulberry.com/contextmenu/blockattributes.html
[A18]: https://axiomdocs.moulberry.com/contextmenu/capabilities/bulldozer.html
[A19]: https://axiomdocs.moulberry.com/contextmenu/capabilities/forceplace.html
[A20]: https://axiomdocs.moulberry.com/contextmenu/capabilities/intro.html
[A21]: https://axiomdocs.moulberry.com/contextmenu/capabilities/noupdates.html
[A22]: https://axiomdocs.moulberry.com/contextmenu/capabilities/replacemode.html
[A23]: https://axiomdocs.moulberry.com/contextmenu/capabilities/tinker.html
[A24]: https://axiomdocs.moulberry.com/contextmenu/displayentities.html
[A25]: https://axiomdocs.moulberry.com/contextmenu/intro.html
[A26]: https://axiomdocs.moulberry.com/editor/gizmos.html
[A27]: https://axiomdocs.moulberry.com/editor/intro.html
[A28]: https://axiomdocs.moulberry.com/editor/mainmenubar/edit.html
[A29]: https://axiomdocs.moulberry.com/editor/mainmenubar/file.html
[A30]: https://axiomdocs.moulberry.com/editor/mainmenubar/intro.html
[A31]: https://axiomdocs.moulberry.com/editor/mainmenubar/operations.html
[A32]: https://axiomdocs.moulberry.com/editor/mainmenubar/select.html
[A33]: https://axiomdocs.moulberry.com/editor/mainmenubar/view.html
[A34]: https://axiomdocs.moulberry.com/editor/placement.html
[A35]: https://axiomdocs.moulberry.com/editor/selections.html
[A36]: https://axiomdocs.moulberry.com/editor/toolpresets.html
[A37]: https://axiomdocs.moulberry.com/editor/windows/activeblock.html
[A38]: https://axiomdocs.moulberry.com/editor/windows/clipboard.html
[A39]: https://axiomdocs.moulberry.com/editor/windows/history.html
[A40]: https://axiomdocs.moulberry.com/editor/windows/intro.html
[A41]: https://axiomdocs.moulberry.com/editor/windows/inventory.html
[A42]: https://axiomdocs.moulberry.com/editor/windows/keybinds.html
[A43]: https://axiomdocs.moulberry.com/editor/windows/palette.html
[A44]: https://axiomdocs.moulberry.com/editor/windows/styleeditor.html
[A45]: https://axiomdocs.moulberry.com/editor/windows/targetinfo.html
[A46]: https://axiomdocs.moulberry.com/editor/windows/textannotations.html
[A47]: https://axiomdocs.moulberry.com/editor/windows/toolmasks.html
[A48]: https://axiomdocs.moulberry.com/editor/windows/tooloptions.html
[A49]: https://axiomdocs.moulberry.com/editor/windows/views.html
[A50]: https://axiomdocs.moulberry.com/editor/windows/worldproperties.html
[A51]: https://axiomdocs.moulberry.com/index.html
[A52]: https://axiomdocs.moulberry.com/intro.html
[A53]: https://axiomdocs.moulberry.com/other/commerciallicense.html
[A54]: https://axiomdocs.moulberry.com/other/intro.html
[A55]: https://axiomdocs.moulberry.com/other/resources.html
[A56]: https://axiomdocs.moulberry.com/other/whitelist.html
[A57]: https://axiomdocs.moulberry.com/tools/drawing/freehanddraw.html
[A58]: https://axiomdocs.moulberry.com/tools/drawing/intro.html
[A59]: https://axiomdocs.moulberry.com/tools/drawing/melt.html
[A60]: https://axiomdocs.moulberry.com/tools/drawing/modelling.html
[A61]: https://axiomdocs.moulberry.com/tools/drawing/path.html
[A62]: https://axiomdocs.moulberry.com/tools/drawing/rock.html
[A63]: https://axiomdocs.moulberry.com/tools/drawing/sculptdraw.html
[A64]: https://axiomdocs.moulberry.com/tools/drawing/shape.html
[A65]: https://axiomdocs.moulberry.com/tools/drawing/stamp.html
[A66]: https://axiomdocs.moulberry.com/tools/drawing/text.html
[A67]: https://axiomdocs.moulberry.com/tools/drawing/weld.html
[A68]: https://axiomdocs.moulberry.com/tools/fluid/floodfill.html
[A69]: https://axiomdocs.moulberry.com/tools/fluid/fluidball.html
[A70]: https://axiomdocs.moulberry.com/tools/fluid/intro.html
[A71]: https://axiomdocs.moulberry.com/tools/heightmap/elevation.html
[A72]: https://axiomdocs.moulberry.com/tools/heightmap/intro.html
[A73]: https://axiomdocs.moulberry.com/tools/heightmap/slope.html
[A74]: https://axiomdocs.moulberry.com/tools/intro.html
[A75]: https://axiomdocs.moulberry.com/tools/manipulation/distort.html
[A76]: https://axiomdocs.moulberry.com/tools/manipulation/extrude.html
[A77]: https://axiomdocs.moulberry.com/tools/manipulation/intro.html
[A78]: https://axiomdocs.moulberry.com/tools/manipulation/modify.html
[A79]: https://axiomdocs.moulberry.com/tools/manipulation/roughen.html
[A80]: https://axiomdocs.moulberry.com/tools/manipulation/shatter.html
[A81]: https://axiomdocs.moulberry.com/tools/manipulation/smooth.html
[A82]: https://axiomdocs.moulberry.com/tools/painting/biomepainter.html
[A83]: https://axiomdocs.moulberry.com/tools/painting/gradientpainter.html
[A84]: https://axiomdocs.moulberry.com/tools/painting/intro.html
[A85]: https://axiomdocs.moulberry.com/tools/painting/noisepainter.html
[A86]: https://axiomdocs.moulberry.com/tools/painting/painter.html
[A87]: https://axiomdocs.moulberry.com/tools/painting/scriptbrush.html
[A88]: https://axiomdocs.moulberry.com/tools/selection/boxselect.html
[A89]: https://axiomdocs.moulberry.com/tools/selection/freehandselect.html
[A90]: https://axiomdocs.moulberry.com/tools/selection/intro.html
[A91]: https://axiomdocs.moulberry.com/tools/selection/lasso.html
[A92]: https://axiomdocs.moulberry.com/tools/selection/magicselect.html
[A93]: https://axiomdocs.moulberry.com/tools/utility/annotation.html
[A94]: https://axiomdocs.moulberry.com/tools/utility/intro.html
[A95]: https://axiomdocs.moulberry.com/tools/utility/ruler.html
[E@4.0.0]: https://github.com/huskcasaca/effortless/blob/master/CHANGELOG.md
[E@4.1.0]: https://github.com/huskcasaca/effortless/blob/master/CHANGELOG.md
[E1]: https://modrinth.com/mod/effortless-building
[E2]: https://modrinth.com/mod/effortless
[W@7.4.0]: https://github.com/EngineHub/WorldEdit/blob/master/CHANGELOG.txt
[F@2.4.0]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.4.0
[F@2.9.1]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.9.1
[F@2.9.2]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.9.2
[F@2.11.0]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.11.0
[F@2.11.1]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.11.1
[F@2.12.3]: https://github.com/IntellectualSites/FastAsyncWorldEdit/releases/tag/2.12.3
[F1]: https://intellectualsites.gitbook.io/fastasyncworldedit/api/api-examples
[F2]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/administrative
[F3]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/analysis
[F4]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/basic-commands
[F5]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/biomes
[F6]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/commands
[F7]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/geometry
[F8]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/nature
[F9]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/navigation
[F10]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/schematic
[F11]: https://intellectualsites.gitbook.io/fastasyncworldedit/commands-in-detail/selection
[F12]: https://intellectualsites.gitbook.io/fastasyncworldedit/customization/configuration
[F13]: https://intellectualsites.gitbook.io/fastasyncworldedit/customization/permissions
[F14]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/brushes
[F15]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/main-commands-and-permissions
[F16]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/masks
[F17]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/patterns
[F18]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/selection
[F19]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/tool-items
[F20]: https://intellectualsites.gitbook.io/fastasyncworldedit/features/transforms
[F21]: https://intellectualsites.gitbook.io/fastasyncworldedit/getting-started/faq
[F22]: https://intellectualsites.gitbook.io/fastasyncworldedit/getting-started/installation
[F23]: https://intellectualsites.gitbook.io/fastasyncworldedit/home
[F24]: https://intellectualsites.gitbook.io/fastasyncworldedit/
[G-cmd]: #axiom을-화면에서-본-기록
[G-hist]: #axiom을-화면에서-본-기록
[G-mask]: #axiom을-화면에서-본-기록
[G-menu]: #axiom을-화면에서-본-기록
[G-paste]: #axiom을-화면에서-본-기록
[G-run]: #axiom을-화면에서-본-기록
[G-sel]: #axiom을-화면에서-본-기록
[G-tools]: #axiom을-화면에서-본-기록
[G-win]: #axiom을-화면에서-본-기록
[IF109]: https://github.com/IntellectualSites/FastAsyncWorldEdit/issues/109
[IF501]: https://github.com/IntellectualSites/FastAsyncWorldEdit/issues/501
[IF1786]: https://github.com/IntellectualSites/FastAsyncWorldEdit/issues/1786
[IW1287]: https://github.com/EngineHub/WorldEdit/issues/1287
[IW2505]: https://github.com/EngineHub/WorldEdit/issues/2505
[IW2804]: https://github.com/EngineHub/WorldEdit/issues/2804
[L1]: https://github.com/maruohon/litematica/wiki/Basic-Operations
[L2]: https://github.com/maruohon/litematica/wiki/Easy-Place
[L3]: https://github.com/maruohon/litematica/wiki/Frequently-Asked-Questions
[L4]: https://github.com/maruohon/litematica/wiki
[L5]: https://github.com/maruohon/litematica/wiki/Schematic-Editing
[L6]: https://github.com/maruohon/litematica/wiki/Schematic-Pasting
[L7]: https://modrinth.com/mod/litematica
[M1]: https://minecraft.wiki/w/Debug_Stick
[M2]: https://minecraft.wiki/w/Jigsaw_Block
[M3]: https://minecraft.wiki/w/Structure_Block
[M4]: https://minecraft.wiki/w/Commands/clone
[M5]: https://minecraft.wiki/w/Commands/data
[M6]: https://minecraft.wiki/w/Commands/fill
[M7]: https://minecraft.wiki/w/Commands/fillbiome
[M8]: https://minecraft.wiki/w/Commands/place
[M9]: https://minecraft.wiki/w/Commands/setblock
[M10]: https://minecraft.wiki/w/Commands/summon
[P1]: https://www.worldpainter.net/trac/wiki/BiomesViewer
[P2]: https://www.worldpainter.net/trac/wiki/CavesAndTunnels
[P3]: https://www.worldpainter.net/trac/wiki/Controls
[P4]: https://www.worldpainter.net/trac/wiki/CustomBlocks
[P5]: https://www.worldpainter.net/trac/wiki/CustomBrushes
[P6]: https://www.worldpainter.net/trac/wiki/CustomObjects
[P7]: https://www.worldpainter.net/trac/wiki/FAQ
[P8]: https://www.worldpainter.net/trac/wiki/KeyboardShortcuts
[P9]: https://www.worldpainter.net/trac/wiki/Plugins
[P10]: https://www.worldpainter.net/trac/wiki/Populate
[P11]: https://www.worldpainter.net/trac/wiki/Scripting
[P12]: https://www.worldpainter.net/trac/wiki/TitleIndex
[S1]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/command/ExpandCommands.java
[S2]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/internal/annotation/MultiDirection.java
[S3]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/regions/selector/CuboidRegionSelector.java
[S4]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/command/tool/QueryTool.java
[S5]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/extension/factory/PatternFactory.java
[S6]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/command/GenerationCommands.java
[S7]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/extent/clipboard/io/BuiltInClipboardFormat.java
[S8]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/command/SchematicCommands.java
[S9]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/history/change/BlockChange.java
[S10]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/LocalSession.java
[S11]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/history/change/EntityRemove.java
[S12]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/LocalConfiguration.java
[S13]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/extension/platform/PlatformCommandManager.java
[S14]: https://github.com/EngineHub/WorldEdit/blob/ba2b907b11/worldedit-core/src/main/java/com/sk89q/worldedit/EditSession.java
[S15]: https://github.com/sakura-ryoko/litematica/blob/ad4936a5a4/src/main/java/fi/dy/masa/litematica/config/Hotkeys.java
[S16]: https://github.com/sakura-ryoko/litematica/blob/ad4936a5a4/src/main/java/fi/dy/masa/litematica/config/Configs.java
[S17]: https://github.com/sakura-ryoko/litematica/blob/ad4936a5a4/src/main/java/fi/dy/masa/litematica/tool/ToolMode.java
[S18]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/River.java
[S19]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/Chasms.java
[S20]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/pockets/UndergroundPocketsLayer.java
[S21]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/groundcover/GroundCoverLayer.java
[S22]: https://github.com/Captain-Chaos/WorldPainter/blob/8e3329aa7e/WorldPainter/WPCore/src/main/java/org/pepsoft/worldpainter/layers/Frost.java
[S23]: https://github.com/IntellectualSites/fastasyncvoxelsniper/blob/0d888eaef5/src/main/java/com/thevoxelbox/voxelsniper/brush/type/TreeSnipeBrush.java
[S24]: https://github.com/IntellectualSites/fastasyncvoxelsniper/blob/0d888eaef5/src/main/java/com/thevoxelbox/voxelsniper/brush/type/redstone/SetRedstoneRotateBrush.java
[S25]: https://github.com/IntellectualSites/fastasyncvoxelsniper/blob/0d888eaef5/src/main/java/com/thevoxelbox/voxelsniper/brush/type/SnowConeBrush.java
[S26]: https://github.com/IntellectualSites/fastasyncvoxelsniper/blob/0d888eaef5/src/main/java/com/thevoxelbox/voxelsniper/brush/type/JockeyBrush.java
[V1]: https://intellectualsites.gitbook.io/fastasyncvoxelsniper/
[W1]: https://worldedit.enginehub.org/en/latest/commands/
[W2]: https://worldedit.enginehub.org/en/latest/config/
[W3]: https://worldedit.enginehub.org/en/latest/faq/
[W4]: https://worldedit.enginehub.org/en/latest/
[W5]: https://worldedit.enginehub.org/en/latest/install/
[W6]: https://worldedit.enginehub.org/en/latest/localisation/
[W7]: https://worldedit.enginehub.org/en/latest/permissions/
[W8]: https://worldedit.enginehub.org/en/latest/quickstart/
[W9]: https://worldedit.enginehub.org/en/latest/source-code/
[W10]: https://worldedit.enginehub.org/en/latest/support/
[W11]: https://worldedit.enginehub.org/en/latest/usage/
[W12]: https://worldedit.enginehub.org/en/latest/usage/clipboard/
[W13]: https://worldedit.enginehub.org/en/latest/usage/general/
[W14]: https://worldedit.enginehub.org/en/latest/usage/general/history/
[W15]: https://worldedit.enginehub.org/en/latest/usage/general/masks/
[W16]: https://worldedit.enginehub.org/en/latest/usage/general/patterns/
[W17]: https://worldedit.enginehub.org/en/latest/usage/general/sessions/
[W18]: https://worldedit.enginehub.org/en/latest/usage/generation/
[W19]: https://worldedit.enginehub.org/en/latest/usage/navigation/
[W20]: https://worldedit.enginehub.org/en/latest/usage/other/
[W21]: https://worldedit.enginehub.org/en/latest/usage/other/craftscripts/
[W22]: https://worldedit.enginehub.org/en/latest/usage/other/expressions/
[W23]: https://worldedit.enginehub.org/en/latest/usage/regions/
[W24]: https://worldedit.enginehub.org/en/latest/usage/regions/regionops/
[W25]: https://worldedit.enginehub.org/en/latest/usage/regions/selections/
[W26]: https://worldedit.enginehub.org/en/latest/usage/snapshots/
[W27]: https://worldedit.enginehub.org/en/latest/usage/tools/brushes/
[W28]: https://worldedit.enginehub.org/en/latest/usage/tools/tools/
[W29]: https://worldedit.enginehub.org/en/latest/usage/utilities/
