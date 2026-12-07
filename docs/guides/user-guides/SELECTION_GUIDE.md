# 선택 영역 가이드

> 최종 업데이트: 2026-12-05

BuildPali의 선택 영역 시스템으로 영역을 지정하고 편집하는 방법입니다.

각 절 끝의 표는 그 절이 약속하는 동작(스펙 항목)입니다. `증거`는 그 동작을 확인하는 JUnit 테스트나 하네스 케이스이고, `관련 코드`의 첫 항목이 동작을 정하는 곳입니다.

---

## 선택 영역이란?

두 개의 점 (pos1, pos2)으로 **직육면체 영역**을 지정하여 대량의 블록을 한 번에 편집할 수 있습니다.

```
pos1 (모서리 1) ────────────┐
│                           │
│     선택된 영역          │
│                           │
└──────────────── pos2 (모서리 2)
```

---

## 기본 선택 방법

### 방법 1: 완드 (Wand) 사용 (추천)
```bash
# 1. 완드 받기
/bp sel wand

# 2. 나무 도끼를 손에 듦

# 3. 선택
[왼쪽 클릭] → pos1 설정
[오른쪽 클릭] → pos2 설정
```

**완드 단축키:**
| 동작 | 결과 | 거리 |
|------|------|------|
| **왼쪽 클릭** | pos1 | 직접 클릭 |
| **오른쪽 클릭** | pos2 | 직접 클릭 |
| **웅크리고(Shift) 허공에 왼쪽 클릭** | 바라보는 먼 블록이 pos1 | 기본 256블록 (`/bp tool range`로 1~1024) |
| **웅크리고(Shift) 허공에 오른쪽 클릭** | 바라보는 먼 블록이 pos2 | 위와 같음 |

`/bp sel toggleeditwand`를 실행하면 나무 도끼가 선택을 멈추고, 한 번 더 실행하면 다시 선택합니다.

### 방법 2: 명령어로 직접 지정
```bash
# 현재 위치를 pos1/pos2로
/bp sel pos1                     # 현재 위치 → pos1
/bp sel pos2                     # 현재 위치 → pos2

# 좌표로 직접 지정
/bp sel pos1 100 64 200
/bp sel pos2 150 80 250

# 바라보는 블록을 선택 (장거리)
/bp sel hpos1                    # 최대 256블록
/bp sel hpos2
```

### 방법 3: 자동 선택
```bash
# 청크 선택
/bp sel chunk                    # 현재 청크 (월드 바닥부터 꼭대기까지)
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-WAND-01 | `/bp sel wand`로 받은 나무 도끼로 블록을 왼쪽 클릭하면 pos1, 오른쪽 클릭하면 pos2가 그 블록으로 정해진다 | `sel.toggleeditwand_report` | `WandEventHandler`, `SelCommandExecutor` |
| SELG-WAND-02 | 완드를 들고 웅크린 채 허공을 클릭하면 바라보는 먼 블록(기본 256블록, `/bp tool range`로 변경)이 pos1/pos2가 된다 | `wand.far_pos1` | `LongRangeClickHandler`, `ToolTrace`, `WandEventHandler` |
| SELG-WAND-03 | `/bp sel toggleeditwand`로 끈 동안에는 완드 클릭이 선택을 바꾸지 않고, 다시 켜면 선택한다 | `sel.toggleeditwand_report` | `WandEventHandler`, `SelCommands` |
| SELG-POS-01 | 인자 없는 `/bp sel pos1`/`pos2`는 플레이어가 서 있는 블록 위치를 그 점으로 정한다 | 수동 | `SelCommandExecutor`, `SelCommands` |
| SELG-POS-02 | `/bp sel pos1 <x> <y> <z>`/`pos2 …`는 입력한 정수 좌표를 그 점으로 정하고, 입력한 순서대로 알린다 | `chat.pos_feedback_order` | `SelCommandExecutor`, `SelCommands`, `CompassService` |
| SELG-POS-03 | `/bp sel hpos1`/`hpos2`는 256블록 안에서 바라보는 블록을 그 점으로 정한다 | 수동 | `SelCommandExecutor` |
| SELG-CHUNK-01 | `/bp sel chunk`는 서 있는 청크 한 칸을 월드 바닥부터 꼭대기까지 선택한다 | 수동 | `SelChunkOperationsHandler`, `SelCommands` |

---

## 선택 영역 조작

### 확장 (Expand)
```bash
/bp sel expand <거리> [방향]

# 위로 10블록 확장
/bp sel expand 10 up

# 아래로 5블록 확장
/bp sel expand 5 down

# 북쪽으로 20블록 확장
/bp sel expand 20 north

# 바라보는 방향(동서남북 중 하나)으로 10블록 확장
/bp sel expand 10
```

**방향:**
- `up`, `down` (`u`, `d`)
- `north`, `south`, `east`, `west` (`n`, `s`, `e`, `w`)
- `me` 또는 생략: 플레이어가 바라보는 수평 방향(동서남북 중 가까운 쪽). 위·아래는 고르지 않습니다.

모든 면으로 한꺼번에 늘리거나 줄이려면 아래의 `outset`/`inset`을 쓰세요.

### 축소 (Contract)
```bash
/bp sel contract <거리> [방향]

# 위 면을 5블록 내리기
/bp sel contract 5 up

# 바라보는 방향의 면을 3블록 당기기
/bp sel contract 3
```
- 그 방향의 면이 안쪽으로 들어옵니다. 반대편 면을 넘어가지 않아 선택은 최소 한 블록 두께로 남습니다.

### 이동 (Shift)
```bash
/bp sel shift <거리> <방향>

# 북쪽으로 10블록 이동
/bp sel shift 10 north

# 위로 5블록 이동
/bp sel shift 5 up
```
- 선택 영역만 옮기고 블록은 그대로 둡니다.

### 안팎으로 줄이기/늘리기 (Inset/Outset)
```bash
# 안쪽으로 축소
/bp sel inset <거리>
/bp sel inset 3                  # 모든 면에서 3블록 안쪽으로

# 바깥쪽으로 확장
/bp sel outset <거리>
/bp sel outset 5                 # 모든 면으로 5블록 확장
```

구·원통·다각형 선택도 확장·축소·이동하면 상자만 남지 않고 그 모양 그대로 늘어나거나 옮겨집니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-EXP-01 | `/bp sel expand <거리> <방향>`은 그 방향의 면만 바깥으로 옮기며, pos1과 pos2 중 어느 쪽이 그 면에 있든 같다 | `SelectionExpandContractTest` | `SelectionOperations`, `SelTransformHandler`, `SelCommands` |
| SELG-EXP-02 | 방향을 생략하거나 `me`를 쓰면 플레이어가 바라보는 수평 방향(동서남북)으로 적용된다 | 수동 | `SelectionOperations`, `SelTransformHandler` |
| SELG-EXP-03 | 알 수 없는 방향 단어는 선택을 바꾸지 않고 잘못된 방향이라고 알린다 | 수동 | `SelectionOperations`, `SelTransformHandler` |
| SELG-CON-01 | `/bp sel contract`는 그 방향의 면을 안쪽으로 당기되 반대편 면을 넘지 않아 선택이 뒤집히지 않는다 | `SelectionExpandContractTest` | `SelectionOperations`, `SelTransformHandler` |
| SELG-SHIFT-01 | `/bp sel shift`는 두 점을 같은 거리만큼 옮기고 블록은 건드리지 않는다 | 수동 | `SelectionOperations`, `SelTransformHandler` |
| SELG-INSET-01 | `/bp sel inset`/`outset <거리>`는 여섯 면을 모두 그 거리만큼 안/밖으로 옮긴다 | 수동 | `SelectionOperations`, `SelTransformHandler` |
| SELG-KEEP-01 | 구·원통·다각형 선택을 확장·축소·이동해도 모양이 유지된 채 새 상자에 맞춰진다 | `FittedRegionTest` | `SelTransformHandler`, `FittedRegion` |

---

## 선택 영역 정보

### 선택 정보 확인
```bash
/bp sel info                     # 선택 영역 정보
/bp sel size                     # info와 같음
```

**출력 예시:**
```
(100,64,200)→(150,80,250) 51×17×51 (44217블록)
```
- 두 모서리, 축별 크기, 블록 수를 한 줄로 보여 줍니다. 선택이 없으면 선택이 없다고 알립니다.

### 선택 초기화
```bash
/bp sel clear                    # 선택 해제
/bp sel region clear              # /bp sel region save로 저장해 둔 영역 목록 비우기
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-INFO-01 | `/bp sel info`와 `size`는 두 모서리, 축별 크기(양 끝 포함), 블록 수를 한 줄로 알리고, 선택이 없으면 그렇다고 알린다 | 수동 | `SelCommandExecutor` |
| SELG-CLEAR-01 | `/bp sel clear`는 현재 선택을 지우고, `/bp sel region clear`는 `sel region save`로 저장한 영역 목록만 비운다 | 수동 | `SelCommandExecutor`, `SelStorageHandler`, `SelectionService` |

---

## 선택 영역 편집

### 채우기 (Set)
```bash
/bp edit set <블록>

# 예시
/bp edit set stone               # 돌로 채우기
/bp edit set air                 # 공기로 (삭제)
/bp edit set stone,dirt           # 패턴 사용
```

### 교체 (Replace)
```bash
/bp edit replace <찾을블록> <바꿀블록>

# 예시
/bp edit replace dirt stone      # 흙 → 돌
/bp edit replace oak_log birch_log
```
- 찾을 블록은 마스크로 읽습니다. `stone`은 돌만 찾고 `stone_bricks` 같은 다른 블록은 건드리지 않습니다.

### 벽 만들기 (Walls)
```bash
/bp edit walls <블록>

# 4개 수직 벽만 생성
/bp edit walls stone_bricks
```

### 면 만들기 (Faces)
```bash
/bp edit faces <블록>

# 6개 면 모두 생성 (WorldEdit의 //outline → we_compat에서 outline 별칭 제공)
/bp edit faces glass
```

### 중공 만들기 (Hollow)
```bash
/bp edit hollow [두께]

# 내부를 비우기
/bp edit hollow                  # 1블록 두께
/bp edit hollow 2                # 2블록 두께 (1~10)
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-EDIT-01 | `/bp edit set <패턴>`은 선택 영역 안의 블록을 패턴으로 채운다 | `selection.set` | `SetSelectionCommand`, `ShapeCommandExecutor`, `EditCommands` |
| SELG-EDIT-02 | `/bp edit replace <찾을> <바꿀>`은 찾을 블록을 마스크로 읽어 정확히 그 블록만 바꾼다 | `edit.replace_exact_and_type` | `ReplaceSelectionCommand`, `ShapeCommandExecutor`, `EditCommands` |
| SELG-EDIT-03 | `/bp edit walls`는 네 옆면만 채우고 안쪽은 그대로 둔다 | `selection.walls` | `WallsSelectionCommand`, `ShapeCommandExecutor`, `EditCommands` |
| SELG-EDIT-04 | `/bp edit faces`는 선택의 여섯 면을 채운다(`we_compat`의 `outline` 별칭 포함) | 수동 | `FacesSelectionCommand`, `EditCommands` |
| SELG-EDIT-05 | `/bp edit hollow [두께]`는 바깥 껍질(기본 1, 1~10)만 남기고 안쪽을 비운다 | 수동 | `HollowSelectionCommand`, `EditCommands` |

---

## 고급 선택 기능

### 다각형 선택 (Polygon / Lasso)
```bash
# 2D 다각형 (XZ 꼭짓점 추가 후 Y 범위로 확정)
/bp sel lasso add [x] [z]        # 꼭짓점 추가 (좌표 생략 시 현재 위치)
/bp sel lasso finish <minY> <maxY>
/bp sel lasso clear

# 3D 볼록 껍질 (3D 꼭짓점 추가 후 확정)
/bp sel lasso3d add [x] [y] [z]  # 꼭짓점 추가 (좌표 생략 시 현재 위치)
/bp sel lasso3d finish
/bp sel lasso3d clear
```
편집기의 올가미 도구로 화면에서 둘러 그려 선택할 수도 있습니다.
- 확정한 다각형이 선택 영역이 되어, 이후 편집은 다각형 안에만 적용됩니다.
- 3D 껍질은 꼭짓점 4개 이상이 필요하고, 껍질을 감싸는 상자가 400만 블록을 넘으면 거절합니다.

### 타원 선택 (Ellipsoid)
```bash
# 세 반지름(각 1~512)으로 타원 선택 (생략 시 플레이어 위치 중심, at=x,y,z 지원)
/bp sel ellipsoid <rx> <ry> <rz> [at=x,y,z]

/bp sel ellipsoid 10 5 10 at=100,64,200    # 납작한 타원
```

구와 원통 선택은 아래 [도형 기반 선택](#도형-기반-선택-sphere--cylinder)에 있습니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-POLY-01 | `/bp sel lasso finish <minY> <maxY>`로 확정한 다각형(또는 편집기 올가미)이 선택이 되어 편집이 다각형 안에만 적용된다 | `selection.lasso_triangle` | `SelLassoHandler`, `PolygonRegion`, `ShapeCommandExecutor` |
| SELG-POLY-02 | `/bp sel lasso3d finish`는 꼭짓점들의 볼록 껍질 안 블록을 선택하고, 감싸는 상자가 400만 블록을 넘으면 거절한다 | 수동 | `SelLassoHandler`, `BlockSetRegion` |
| SELG-ELLI-01 | `/bp sel ellipsoid <rx> <ry> <rz> [at=x,y,z]`는 중심(생략 시 플레이어 위치)과 세 반지름의 타원체를 선택하고 편집은 그 안에만 적용된다 | 수동 | `SelGeometryHandler`, `EllipsoidRegion` |

---

## 실전 활용 예시

### 예시 1: 건물 벽 만들기
```bash
# 1. 바닥 높이에서 영역 선택 (완드 사용)
/bp sel wand
[왼쪽 클릭 - 한쪽 모서리]
[오른쪽 클릭 - 반대 모서리]

# 2. 높이 확장 (1층 → 11층 높이)
/bp sel expand 10 up

# 3. 벽만 생성
/bp edit walls stone_bricks

# 4. 바닥 추가: 위 면을 10블록 내려 맨 아래 한 층만 남김
/bp sel contract 10 up
/bp edit set stone
```

### 예시 2: 정확한 직육면체 만들기
```bash
# 좌표로 정확히 지정
/bp sel pos1 0 60 0
/bp sel pos2 50 70 50

# 정보 확인
/bp sel info
# → 51 x 11 x 51

# 채우기
/bp edit set quartz_block
```

### 예시 3: 땅 평평하게 만들기
```bash
# 1. 평평하게 만들 영역 선택
/bp sel wand
[영역 선택]

# 2. Y=64까지 좌표 지정 (또는 /bp sel expand <높이> up)
/bp sel pos2 120 64 220

# 3. 흙으로 채우기
/bp edit set dirt

# 4. 표면을 잔디로: 아래 면을 (높이-1)블록 올려 맨 위 한 층만 남김
/bp sel contract <높이-1> down
/bp edit set grass_block
```

### 예시 4: 동굴 파기
```bash
# 1. 동굴 영역 선택
/bp sel pos1
/bp sel pos2

# 2. 내부 비우기
/bp edit set air

# 3. 벽 다듬기
/bp edit smooth 1
```

---

## 선택 영역 패턴

### 패턴 문법
```bash
# 단일 블록
stone

# 여러 블록 (같은 확률로 랜덤)
stone,dirt,gravel

# 가중치
weight(5,stone),weight(3,dirt),weight(2,gravel)

# 예시
/bp edit set weight(6,stone),weight(3,cobblestone),andesite
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-PAT-01 | 쉼표로 나열한 블록은 같은 확률로, `weight(수,블록)`을 붙인 블록은 그 비율로 섞여 놓인다 | `FawePatternSyntaxTest` | `PatternParser`, `WeightedPattern`, `RandomPattern` |

---

## 좌표 지정 방법

`/bp sel pos1`과 `/bp sel pos2`는 인자 없이 실행하면 현재 플레이어 위치로 설정되며, 좌표를 직접 지정할 때는 정수 `<x> <y> <z>`를 입력합니다(`~` 상대 좌표 및 `^` 로컬 좌표 문법은 지원하지 않습니다).

```bash
# 현재 위치로 설정
/bp sel pos1
/bp sel pos2

# 정수 좌표 직접 지정
/bp sel pos1 100 64 200
/bp sel pos2 120 80 220

# 바라보는 블록으로 설정
/bp sel hpos1
/bp sel hpos2
```

---

## 팁 & 트릭

### 빠른 영역 확인
```bash
# pos1, pos2 좌표를 빠르게 확인
/bp sel info
```

### 정확한 크기 만들기
```bash
# 10x10x10 정육면체
/bp sel pos1 0 64 0
/bp sel pos2 9 73 9
# (10개 = 0~9)
```

### 수직 기둥 선택
```bash
# pos1, pos2를 같은 곳에
/bp sel pos1
/bp sel pos2

# 위로 쭉 확장
/bp sel expand 256 up
```

### 얇은 벽 선택
```bash
# 1블록 두께 벽
/bp sel pos1 0 64 0
/bp sel pos2 0 74 20
# → X축 1블록, Y축 11블록, Z축 21블록
```

---

## 주의사항

**선택 영역은 플레이어별로 개별 관리됩니다**
- 각 플레이어가 자신만의 선택을 가집니다
- 다시 접속하거나 서버를 재시작해도 선택이 복원됩니다

**너무 큰 영역은 서버에 부담을 줍니다**
- 권장 최대: 100 x 100 x 100 (100만 블록)
- 그 이상은 나눠서 작업하세요

**편집 전 항상 확인하세요**
```bash
# 크기 확인
/bp sel info

# 안전하지 않으면 줄이기
/bp sel inset 10
```

**pos1과 pos2 순서는 상관없습니다**
- 자동으로 최소/최대 계산됩니다

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-STORE-01 | 선택은 플레이어마다 따로 저장되고, 다시 접속하거나 서버를 재시작해도 복원된다 | `SelectionStorageTest` | `SelectionPersistenceService`, `SelectionService` |
| SELG-ORDER-01 | pos1과 pos2 중 어느 쪽이 작은 좌표여도 선택 상자와 그 조작 결과는 같다 | `SelectionExpandContractTest` | `SelectionOperations`, `SelCommandExecutor` |

---

## 체크리스트

선택 전:
- [ ] 완드를 받았는가? (`/bp sel wand`)
- [ ] 올바른 도구를 들었는가?

선택 후:
- [ ] pos1과 pos2가 모두 설정되었는가?
- [ ] 크기가 적절한가? (`/bp sel info`)
- [ ] 원하는 영역이 맞는가?

편집 전:
- [ ] 백업했는가?
- [ ] Undo 가능 여부를 확인했는가?
- [ ] 명령어가 올바른가?

---

## 도형 기반 선택 (Sphere / Cylinder)

pos1/pos2 외에 구(球) 또는 원통으로 선택 영역을 설정할 수 있습니다.
pos1/pos2는 도형을 감싸는 상자로 설정되고, 도형 모양이 함께 저장되어 이후 편집은 도형 안의 블록에만 적용됩니다.

### 구형 선택 (Sphere)
```bash
/bp sel sphere <radius> [at=x,y,z]

# 예시
/bp sel sphere 20 at=100,64,200   # 반지름 20의 구 선택
/bp sel sphere 10                 # 내 위치 중심 반지름 10의 구
```

| 인자 | 설명 |
|------|------|
| `radius` | 반지름 (1~512) |
| `at=x,y,z` | 구의 중심 좌표 (생략 시 플레이어 위치) |

### 원통형 선택 (Cylinder)
```bash
/bp sel cylinder <radius> <height> [at=x,y,z]

# 예시
/bp sel cylinder 15 30 at=100,60,200   # 반지름 15, 높이 30의 원통
/bp sel cylinder 10 20                 # 내 위치 바닥 중심 원통
```

| 인자 | 설명 |
|------|------|
| `radius` | 수평 반지름 (1~512) |
| `height` | 높이 (Y 방향 레이어 수, 1~512) |
| `at=x,y,z` | 원통 바닥 중심 좌표 (생략 시 플레이어 위치) |

> **참고**: 구/원통 선택 후 다른 편집 명령어를 사용하면 감싸는 상자 전체가 아니라 도형 안에서만 작업됩니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| SELG-SHAPE-01 | `/bp sel sphere <반지름> [at=x,y,z]`는 그 중심(생략 시 플레이어 위치)과 반지름(1~512)의 구를 선택한다 | 수동 | `SelGeometryHandler`, `SphereRegion`, `SelectionOperations` |
| SELG-SHAPE-02 | `/bp sel cylinder <반지름> <높이> [at=x,y,z]`는 바닥 중심(생략 시 플레이어 위치)에서 위로 높이만큼의 원통을 선택한다 | `gen.maze_in_cylinder_selection` | `SelGeometryHandler`, `CylinderRegion`, `SelectionOperations` |
| SELG-SHAPE-03 | 도형 선택 뒤의 편집은 감싸는 상자가 아니라 도형 안의 블록에만 적용된다 | `gen.maze_in_cylinder_selection` | `ShapeCommandExecutor`, `SelectionService`, `SelGeometryHandler` |

---

## 관련 가이드

- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 전체 명령어 레퍼런스
- [CLIPBOARD_GUIDE.md](CLIPBOARD_GUIDE.md) - 클립보드 가이드
- [BRUSH_GUIDE.md](BRUSH_GUIDE.md) - 브러시 가이드
