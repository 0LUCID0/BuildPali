# 선택 영역 가이드

BuildPali의 선택 영역 시스템으로 영역을 지정하고 편집하는 방법입니다.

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
/bp tool give selection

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
| **웅크리고(Shift) 허공에 왼쪽 클릭** | 바라보는 먼 블록이 pos1 | 기본 256블록 (`/bp tool range 128`처럼 1~1024) |
| **웅크리고(Shift) 허공에 오른쪽 클릭** | 바라보는 먼 블록이 pos2 | 위와 같음 |

서바이벌 모드에서는 나무 도끼가 평범한 도끼입니다. 서버가 `buildpali.survival` 권한을 준 플레이어만 서바이벌에서도 완드로 씁니다.

`/bp selection wand off`는 내 완드의 선택 클릭을 멈추고, `/bp selection wand on`은 다시 켭니다. 두 명령 모두 아이템 연결을 보존합니다. `/bp tool unbind`는 손에 든 아이템 종류에 연결한 도구와 기본·보조 브러시를 해제합니다.

```bash
/bp selection wand mode         # 현재 선택 모드 확인
/bp selection wand mode sphere  # 완드로 구형 선택
/bp tool bind selection         # 손에 든 아이템 종류에 선택 기능 연결
/bp tool bind command bp selection face  # 우클릭으로 조준한 면 선택
```

### 방법 2: 명령어로 직접 지정
```bash
# 현재 위치를 pos1/pos2로
/bp selection pos1                     # 현재 위치 → pos1
/bp selection pos2                     # 현재 위치 → pos2

# 좌표로 직접 지정 (마인크래프트 좌표처럼 ~ 상대, ^ 시선 기준도 됨)
/bp selection pos1 100 64 200
/bp selection pos2 ~5 ~ ~5

# 바라보는 블록을 선택 (장거리)
/bp selection pos1 aim                    # 최대 256블록
/bp selection pos2 aim
```

### 방법 3: 자동 선택
```bash
# 청크 선택
/bp selection chunk                    # 현재 청크 (월드 바닥부터 꼭대기까지)
```

### CLI ↔ GUI 대칭: 선택 도구 (`Box` · `v More` 전체 인자)

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어 (/bp)</span>

```bash
# 선택 형태 전환 · 모서리 지정 · 해제
/bp selection wand mode sphere
/bp selection pos1 100 64 200
/bp selection pos2 ~20 ~18 ~20
/bp selection clear

# 선택한 영역 즉시 편집 & 이름 붙여 저장
/bp edit set stone_bricks
/bp edit walls oak_planks
/bp selection region save courtyard
```

| GUI 패널 위젯 (`Select · v More`) | 대응 `/bp` 명령 |
|---|---|
| `Box` / `Drag shape` | `/bp selection pos1` · `pos2` · `/bp selection wand mode` |
| `With the selection` | `/bp edit set` · `walls` · `replace` · `hollow` |
| `Deselect` | `/bp selection clear` |
| `Combine with the saved region` | `/bp selection region save` 및 불리언 연산 |
| `100% Material` | 편집 명령의 `<패턴>` |
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Select 도구 (전체 인자)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Select · v More</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Select 도구 전체 인자 스크롤 패널](../../assets/images/panel-select-full.png#only-dark)
![Select 도구 전체 인자 스크롤 패널](../../assets/images/panel-select-full-light.png#only-light)
</div>
</div>
<div markdown>
![에디터 좌측 Select(Box) 도구와 3D 선택 영역 외곽선](../../assets/images/shot-select-tool.png#only-dark)
![에디터 좌측 Select(Box) 도구와 3D 선택 영역 외곽선](../../assets/images/shot-select-tool-light.png#only-light)

좌측 `Select (Box)` 패널을 스크롤하면 선택 직후 동작, 드래그 형태, 선택 해제, 저장된 영역 결합, 재질 슬롯까지 모든 옵션을 확인할 수 있습니다.
</div>
</div>
</div>
</div>

---

## 선택 영역 조작

### 확장 (Expand)
```bash
/bp selection expand <거리> [방향]

# 위로 10블록 확장
/bp selection expand 10 up

# 아래로 5블록 확장
/bp selection expand 5 down

# 북쪽으로 20블록 확장
/bp selection expand north=10 south=3
/bp selection expand 20 north

# 바라보는 방향으로 10블록 확장
/bp selection expand 10
```

**방향:**
- `up`, `down`, `north`, `south`, `east`, `west`
- `me` 또는 생략 시 시선을 따릅니다. 위나 아래로 45도 이상 보면 위나 아래로 움직입니다.
- `forward`, `back`, `left`, `right`는 수평 방향만 따릅니다.

모든 면으로 한꺼번에 늘리거나 줄이려면 아래의 `outset`/`inset`을 쓰세요.

### 축소 (Contract)
```bash
/bp selection contract <거리> [방향]

# 위 면을 5블록 내리기
/bp selection contract up=2 east=1
/bp selection contract 5 up

# 바라보는 방향의 면을 3블록 당기기
/bp selection contract 3
```
- 그 방향의 면이 안쪽으로 들어옵니다. 반대편 면을 넘어가지 않아 선택은 최소 한 블록 두께로 남습니다.

### 이동 (Shift)
```bash
/bp selection shift <거리> [방향]

# 북쪽으로 10블록 이동
/bp selection shift 10 north

# 위로 5블록 이동
/bp selection shift 5 up
```
- 선택 영역만 옮기고 블록은 그대로 둡니다.

### 안팎으로 줄이기/늘리기 (Inset/Outset)
```bash
# 안쪽으로 축소
/bp selection inset <거리>
/bp selection inset 3                  # 모든 면에서 3블록 안쪽으로

# 바깥쪽으로 확장
/bp selection outset <거리>
/bp selection outset 5                 # 모든 면으로 5블록 확장
```

구·원통·다각형 선택도 확장·축소·이동하면 상자만 남지 않고 그 모양 그대로 늘어나거나 옮겨집니다.

---

## 선택 영역 정보

### 선택 정보 확인
```bash
/bp selection info                     # 선택 영역 정보
```

**출력 예시:**
```
(100,64,200)→(150,80,250) 51×17×51 (44217블록)
```
- 두 모서리, 축별 크기, 블록 수를 한 줄로 보여 줍니다. 선택이 없으면 선택이 없다고 알립니다.

### 선택 초기화
```bash
/bp selection clear                    # 선택 해제
/bp selection region clear              # /bp selection region save로 저장해 둔 영역 목록 비우기
```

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

# 6개 면 모두 생성
/bp edit faces glass
```

### 중공 만들기 (Hollow)
```bash
/bp edit hollow 1

# 내부를 비우기
/bp edit hollow                  # 1블록 두께
/bp edit hollow 2                # 2블록 두께 (1~10)
```

채우기·교체·벽 만들기·속 비우기의 명령과 예시는 [명령어 가이드](COMMAND_GUIDE.md)에 있습니다.

---

## 고급 선택 기능

### 다각형 선택 (Polygon / Lasso)
```bash
# 2D 다각형 (XZ 꼭짓점 추가 후 Y 범위로 확정)
/bp selection lasso add aim        # 꼭짓점 추가 (좌표 생략 시 현재 위치)
/bp selection lasso finish 60 80
/bp selection lasso clear

# 3D 볼록 껍질 (3D 꼭짓점 추가 후 확정)
/bp selection lasso3d add aim  # 꼭짓점 추가 (좌표 생략 시 현재 위치)
/bp selection lasso3d finish
/bp selection lasso3d clear
```
편집기의 올가미 도구로 화면에서 둘러 그려 선택할 수도 있습니다.
- 확정한 다각형이 선택 영역이 되어, 이후 편집은 다각형 안에만 적용됩니다.
- 3D 껍질은 꼭짓점 4개 이상이 필요하고, 껍질을 감싸는 상자가 400만 블록을 넘으면 거절합니다.

### 타원 선택 (Ellipsoid)
```bash
# 세 반지름(각 1부터 서버 작업량 반경 한도까지, 기본 256, 최대 512)으로 타원 선택 (생략 시 플레이어 위치 중심, at=x,y,z 지원)
/bp selection ellipsoid <rx> <ry> <rz> [at=x,y,z]

/bp selection ellipsoid 10 5 10 at=100,64,200    # 납작한 타원
```

구와 원통 선택은 아래 [도형 기반 선택](#도형-기반-선택-sphere--cylinder)에 있습니다.

### 연결된 블록, 넓히기, 저장한 영역과 합치기
```bash
/bp selection connected 4096                 # 바라보는 블록과 이어진 같은 블록 전부 선택
/bp selection connected connect=corner          # 모서리·꼭짓점으로 닿은 것도 (face|edge|corner, 기본 face)
/bp selection connected match=any               # 공기가 아닌 블록이면 모두 (block|state|solid|any, 기본 block)
/bp selection grow 1                     # 인접 블록으로 넓히기
/bp selection expand max
/bp selection expand max vertical          # 월드 위·아래 끝까지 넓히기 (기본 vertical)
/bp selection region save courtyard                # 현재 선택 영역을 이름 붙여 저장
/bp selection region list
/bp selection union                             # 현재 영역과 저장한 영역의 합집합
/bp selection intersect                         # 교집합
/bp selection subtract                          # 차집합
/bp selection region delete courtyard  # 저장한 영역 하나 삭제
```

---

### 선택 모양 다듬기와 검사

`/bp selection face 1024`로 바라보는 면에서 이어진 부분을 고르세요. `/bp selection trim !air`는 공기를 제외한 블록에 맞춰 상자를 줄입니다. 아래 예시는 각각 따로 쓰세요. 다듬기는 선택만 바꾸고 검사는 블록을 바꾸지 않습니다.



| 예시 | 동작 |
|---|---|
| `/bp selection refine grow 2` | 바깥으로 늘리기(1~8칸) |
| `/bp selection refine shrink 2` | 안으로 줄이기(1~8칸) |
| `/bp selection refine smooth 2 0.5` | 반경 2에서 포함 비율 0.5로 다듬기 |
| `/bp selection refine distort 8 2` | 굴곡 크기 8, 세기 2로 변형 |
| `/bp selection refine convex` | 오목한 곳 메우기 |
| `/bp selection refine box` | 감싸는 직육면체로 바꾸기 |
| `/bp selection count stone_bricks` | 석재 벽돌 개수 세기 |
| `/bp selection distribution from=clipboard` | 클립보드 분포 확인 |
| `/bp selection distribution -d` | 상태별 분포 확인 |
| `/bp selection chunks` | 선택이 걸친 청크 확인 |
| `/bp selection check walk` | 걷거나 뛰어넘을 수 있는 구간 확인 |
| `/bp selection check water level=70` | 높이 70까지 물을 채울 때 샐 곳 찾기 |
| `/bp selection check gravity` | 떠 있는 모래, 자갈, 콘크리트 가루 찾기 |

## 실전 활용 예시

### 예시 1: 건물 벽 만들기
```bash
# 1. 바닥 높이에서 영역 선택 (완드 사용)
/bp tool give selection
[왼쪽 클릭 - 한쪽 모서리]
[오른쪽 클릭 - 반대 모서리]

# 2. 높이 확장 (1층 → 11층 높이)
/bp selection expand 10 up

# 3. 벽만 생성
/bp edit walls stone_bricks

# 4. 바닥 추가: 위 면을 10블록 내려 맨 아래 한 층만 남김
/bp selection contract 10 up
/bp edit set stone
```

### 예시 2: 정확한 직육면체 만들기
```bash
# 좌표로 정확히 지정
/bp selection pos1 0 60 0
/bp selection pos2 50 70 50

# 정보 확인
/bp selection info
# → 51 x 11 x 51

# 채우기
/bp edit set quartz_block
```

### 예시 3: 땅 평평하게 만들기
```bash
# 1. 평평하게 만들 영역 선택
/bp tool give selection
[영역 선택]

# 2. Y=64까지 좌표 지정 (또는 /bp selection expand <높이> up)
/bp selection pos1 100 60 200
/bp selection pos2 120 64 220

# 3. 흙으로 채우기
/bp edit set dirt

# 4. 표면을 잔디로: 아래 면을 (높이-1)블록 올려 맨 위 한 층만 남김
/bp selection contract 4 down
/bp edit set grass_block
```

### 예시 4: 동굴 파기
```bash
# 1. 동굴 영역 선택
/bp selection pos1
/bp selection pos2

# 2. 내부 비우기
/bp edit set air

# 3. 벽 다듬기
/bp edit smooth 1
```

---

## 선택 영역 패턴

채울 블록을 쓰는 법(여러 블록, 가중치, 패턴 함수)은 [명령 안내의 패턴 문법](COMMAND_GUIDE.md#패턴-문법)에 있습니다.

```bash
/bp edit set weight(6,stone),weight(3,cobblestone),andesite
```

---

## 좌표 지정 방법

생략하거나 `me`를 쓰면 내 위치입니다. 절대 좌표, 상대 좌표(`~`), 시선 기준 좌표(`^`), 기존 모서리(`pos1`, `pos2`) 또는 256블록 안에 보이는 블록(`aim`)을 지정하세요.

```bash
# 현재 위치로 설정
/bp selection pos1
/bp selection pos2

# 정수 좌표 직접 지정
/bp selection pos1 100 64 200
/bp selection pos2 120 80 220
/bp selection pos2 ^ ^ ^2

# 바라보는 블록으로 설정
/bp selection pos1 aim
/bp selection pos2 aim
```

---

## 팁 & 트릭

### 빠른 영역 확인
```bash
# pos1, pos2 좌표를 빠르게 확인
/bp selection info
```

### 정확한 크기 만들기
```bash
# 10x10x10 정육면체
/bp selection pos1 0 64 0
/bp selection pos2 9 73 9
# (10개 = 0~9)
```

### 수직 기둥 선택
```bash
# pos1, pos2를 같은 곳에
/bp selection pos1
/bp selection pos2

# 위로 쭉 확장
/bp selection expand 256 up
```

### 얇은 벽 선택
```bash
# 1블록 두께 벽
/bp selection pos1 0 64 0
/bp selection pos2 0 74 20
# → X축 1블록, Y축 11블록, Z축 21블록
```

---

## 주의사항

**선택 영역은 플레이어별로 개별 관리됩니다**
- 각 플레이어가 자신만의 선택을 가집니다
- 다시 접속하거나 서버를 재시작해도 선택이 복원됩니다

**너무 큰 영역은 서버에 부담을 줍니다**
- 큰 영역은 나눠서 작업하세요

**편집 전 항상 확인하세요**
```bash
# 크기 확인
/bp selection info

# 안전하지 않으면 줄이기
/bp selection inset 10
```

**pos1과 pos2 순서는 상관없습니다**
- 자동으로 최소/최대 계산됩니다

---

## 체크리스트

선택 전:
- [ ] 완드를 받았는가? (`/bp tool give selection`)
- [ ] 올바른 도구를 들었는가?

선택 후:
- [ ] pos1과 pos2가 모두 설정되었는가?
- [ ] 크기가 적절한가? (`/bp selection info`)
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
/bp selection sphere <radius> [at=x,y,z]

# 예시
/bp selection sphere 20 at=100,64,200   # 반지름 20의 구 선택
/bp selection sphere 10                 # 내 위치 중심 반지름 10의 구
```

| 인자 | 설명 |
|------|------|
| `radius` | 반지름 (1부터 서버 작업량 반경 한도까지, 기본 256, 최대 512) |
| `at=x,y,z` | 구의 중심 좌표 (생략 시 플레이어 위치) |

### 원통형 선택 (Cylinder)
```bash
/bp selection cylinder <radius> <height> [at=x,y,z]

# 예시
/bp selection cylinder 15 30 at=100,60,200   # 반지름 15, 높이 30의 원통
/bp selection cylinder 10 20                 # 내 위치 바닥 중심 원통
```

| 인자 | 설명 |
|------|------|
| `radius` | 수평 반지름 (1부터 서버 작업량 반경 한도까지, 기본 256, 최대 512) |
| `height` | 높이 (1부터 월드 높이까지) |
| `at=x,y,z` | 원통 바닥 중심 좌표 (생략 시 플레이어 위치) |

> **참고**: 구/원통 선택 후 다른 편집 명령어를 사용하면 감싸는 상자 전체가 아니라 도형 안에서만 작업됩니다.

---

## 관련 가이드

- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 전체 명령어 레퍼런스
- [CLIPBOARD_GUIDE.md](CLIPBOARD_GUIDE.md) - 클립보드 가이드
- [BRUSH_GUIDE.md](BRUSH_GUIDE.md) - 브러시 가이드
