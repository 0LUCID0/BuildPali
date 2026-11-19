# 선택 영역 가이드

> 최종 업데이트: 2026-02-07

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
| **Shift + 왼쪽** | hpos1 (장거리) | 최대 512블록 |
| **Shift + 오른쪽** | hpos2 (장거리) | 최대 512블록 |

### 방법 2: 명령어로 직접 지정
```bash
# 현재 위치를 pos1/pos2로
/bp sel pos1                     # 현재 위치 → pos1
/bp sel pos2                     # 현재 위치 → pos2

# 좌표로 직접 지정
/bp sel pos1 100 64 200
/bp sel pos2 150 80 250

# 바라보는 블록을 선택 (장거리)
/bp sel hpos1                    # 최대 512블록
/bp sel hpos2
```

### 방법 3: 자동 선택
```bash
# 청크 선택
/bp sel chunk                    # 현재 청크
```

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

# 모든 방향으로 10블록 확장
/bp sel expand 10
```

**방향:**
- `up`, `down`
- `north`, `south`, `east`, `west`
- `me` (플레이어 보는 방향)

### 축소 (Contract)
```bash
/bp sel contract <거리> [방향]

# 위에서 5블록 줄이기
/bp sel contract 5 up

# 모든 방향에서 3블록 줄이기
/bp sel contract 3
```

### 이동 (Shift)
```bash
/bp sel shift <거리> <방향>

# 북쪽으로 10블록 이동
/bp sel shift 10 north

# 위로 5블록 이동
/bp sel shift 5 up
```

### 들어올리기 (Inset/Outset)
```bash
# 안쪽으로 축소
/bp sel inset <거리>
/bp sel inset 3                  # 모든 면에서 3블록 안쪽으로

# 바깥쪽으로 확장
/bp sel outset <거리>
/bp sel outset 5                 # 모든 면으로 5블록 확장
```

---

## 선택 영역 정보

### 선택 정보 확인
```bash
/bp sel info                     # 선택 영역 정보
/bp sel size                     # 크기만 표시
```

**출력 예시:**
```
선택 영역:
  pos1: (100, 64, 200)
  pos2: (150, 80, 250)
  크기: 51 x 17 x 51 (44,217 블록)
  중심: (125, 72, 225)
```

### 선택 초기화
```bash
/bp sel clear                    # 선택 해제
/bp sel clearregions             # 추가 영역(다중 선택)까지 해제
```

---

## 선택 영역 편집

### 채우기 (Set)
```bash
/bp edit set <블록>

# 예시
/bp edit set stone               # 돌로 채우기
/bp edit set air                 # 공기로 (삭제)
/bp edit set 50%stone,50%dirt    # 패턴 사용
```

### 교체 (Replace)
```bash
/bp edit replace <찾을블록> <바꿀블록>

# 예시
/bp edit replace dirt stone      # 흙 → 돌
/bp edit replace oak_log birch_log
```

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

### 외곽선 (Outline)
```bash
/bp edit outline <블록>

# 12개 모서리 라인
/bp edit outline gold_block
```

### 중공 만들기 (Hollow)
```bash
/bp edit hollow [두께]

# 내부를 비우기
/bp edit hollow                  # 1블록 두께
/bp edit hollow 2                # 2블록 두께
```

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

### 타원 선택 (Ellipsoid)
```bash
# 중심 좌표와 세 반지름으로 타원 선택
/bp sel ellipsoid <cx> <cy> <cz> <rx> <ry> <rz>

/bp sel ellipsoid 100 64 200 10 5 10    # 납작한 타원
```

### 구 선택 (Sphere)
```bash
# 중심 좌표와 반지름으로 구 선택
/bp sel sphere <cx> <cy> <cz> <반지름>

/bp sel sphere 100 64 200 20     # (100, 64, 200) 중심 반지름 20 구
```

---

## 실전 활용 예시

### 예시 1: 건물 벽 만들기
```bash
# 1. 영역 선택 (완드 사용)
/bp sel wand
[왼쪽 클릭 - 한쪽 모서리]
[오른쪽 클릭 - 반대 모서리]

# 2. 높이 확장
/bp sel expand 10 up

# 3. 벽만 생성
/bp edit walls stone_bricks

# 4. 바닥 추가
/bp sel contract 1 up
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

# 4. 표면을 잔디로
/bp sel contract 1 down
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

# 여러 블록 (랜덤)
stone,dirt,gravel

# 가중치
50%stone,30%dirt,20%gravel

# 예시
/bp edit set 60%stone,30%cobblestone,10%andesite
```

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
# pos1 설정
/bp sel pos1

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

**너무 큰 영역은 서버에 부담을 줍니다**
- 권장 최대: 100 x 100 x 100 (100만 블록)
- 그 이상은 나눠서 작업하세요

**편집 전 항상 확인하세요**
```bash
# 크기 확인
/bp sel info

# 안전하지 않으면 축소
/bp sel contract 10
```

**pos1과 pos2 순서는 상관없습니다**
- 자동으로 최소/최대 계산됩니다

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
내부적으로 pos1/pos2는 도형의 바운딩 박스로 설정되고, 도형 모델이 함께 저장되어  
도형 인식 연산(`containsPos`)이 올바르게 동작합니다.

### 구형 선택 (Sphere)
```bash
/bp sel sphere <cx> <cy> <cz> <radius>

# 예시
/bp sel sphere 100 64 200 20   # 반지름 20의 구 선택
/bp sel sphere 0 70 0 10       # 반지름 10의 구
```

| 인자 | 설명 |
|------|------|
| `cx cy cz` | 구의 중심 좌표 |
| `radius` | 반지름 (1~512) |

### 원통형 선택 (Cylinder)
```bash
/bp sel cyl <cx> <cy> <cz> <radius> <height>

# 예시
/bp sel cyl 100 60 200 15 30   # 반지름 15, 높이 30의 원통
/bp sel cyl 0 64 0 10 20       # 반지름 10, 높이 20
```

| 인자 | 설명 |
|------|------|
| `cx cy cz` | 원통 바닥 중심 좌표 |
| `radius` | 수평 반지름 (1~512) |
| `height` | 높이 (Y 방향 레이어 수, 1~512) |

> **참고**: 이 명령어들은 WorldEdit의 `/sel sphere`, `/sel cyl`과 동일한 역할입니다.  
> 구/원통 선택 후 다른 편집 명령어를 사용하면 도형의 바운딩 박스 안에서 작업됩니다.

---

## 관련 가이드

- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 전체 명령어 레퍼런스
- [CLIPBOARD_GUIDE.md](CLIPBOARD_GUIDE.md) - 클립보드 가이드
- [BRUSH_GUIDE.md](BRUSH_GUIDE.md) - 브러시 가이드

---

**마지막 업데이트**: 2026-07-02
