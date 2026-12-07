# 브러시 시스템 가이드

> 최종 업데이트: 2026-12-05

BuildPali의 브러시 시스템으로 우클릭만으로 블록을 배치하는 방법입니다.

각 절 끝의 표는 그 절이 약속하는 동작(스펙 항목)입니다. `증거`는 그 동작을 확인하는 JUnit 테스트나 하네스 케이스이고, `관련 코드`의 첫 항목이 동작을 정하는 곳입니다.

---

## 브러시란?

손에 든 아이템(도끼 등)을 **마법의 브러시**로 변환하여 우클릭만으로 블록을 배치하는 기능입니다.

```
아이템 + 브러시 설정 = 우클릭 시 블록 배치
```

---

## 기본 사용법

### 1. 브러시 설정
```bash
# 손에 든 아이템을 브러시로 설정
/bp tool brush sphere <블록> <크기>
```

### 2. 브러시 사용
```
손에 브러시를 들고 우클릭 → 블록 배치!
```
- 블록을 우클릭하면 그 블록에, 허공을 우클릭하면 바라보는 먼 블록(기본 256블록, `/bp tool range`로 변경)에 적용됩니다.
- `/bp tool brush apply`는 손에 든 브러시를 바라보는 블록에 한 번 적용합니다.

### 3. 브러시 해제
```bash
/bp tool none                   # 브러시 제거
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-USE-01 | `/bp tool brush …`는 손에 든 아이템에 브러시를 걸고, 그 아이템으로 블록을 우클릭하면 그 자리에 브러시가 적용된다 | `brush.save_load` | `BrushEventHandler`, `BrushCommandExecutor`, `BrushApplyExecutor` |
| BRG-USE-02 | 브러시를 건 아이템으로 허공을 우클릭하면 바라보는 먼 블록에 적용된다 | 수동 | `LongRangeClickHandler`, `ToolTrace`, `BrushApplyExecutor` |
| BRG-USE-03 | 빈손으로 브러시 명령을 쓰면 브러시를 걸지 않고 아이템을 들라고 알린다 | 수동 | `BrushCommandExecutor` |
| BRG-USE-04 | `/bp tool none`은 손에 든 아이템의 브러시를 풀고, 그 아이템은 다시 평소대로 동작한다 | `BrushSystemTest` | `BrushManager`, `BrushLifecycleHandler` |

---

## 브러시 종류

### 구 브러시 (Sphere)
```bash
/bp tool brush sphere <블록> <반지름> [h]   # 반지름 1~100, h를 붙이면 속이 빈 구

# 예시
/bp tool brush sphere stone 5         # 반지름 5 돌 구
/bp tool brush sphere glass 3         # 반지름 3 유리 구
/bp tool brush sphere oak_log 10      # 반지름 10 참나무
```

**사용 시나리오:**
- 언덕 만들기
- 동굴 파기
- 구형 건물

### 원기둥 브러시 (Cylinder)
```bash
/bp tool brush cylinder <블록> <반지름> <높이> [h]   # 반지름 1~100, 높이 1~256

# 예시
/bp tool brush cylinder stone_bricks 3 10  # 반지름 3, 높이 10 기둥
/bp tool brush cylinder glass 2 5          # 유리 원기둥
```

**사용 시나리오:**
- 기둥 세우기
- 나무 만들기
- 타워 건설

### 클립보드 브러시 (Clipboard)
```bash
/bp tool brush clipboard              # 클립보드를 브러시로

# 사용법
# 1. 구조물 복사
/bp clip copy

# 2. 클립보드 브러시 설정
/bp tool brush clipboard

# 3. 우클릭으로 구조물 도장 찍기! (클릭한 블록이 구조물의 가운데)
```
- `/bp schem loadall`로 여러 설계도를 불러 두었으면 찍을 때마다 그중 하나를 무작위로 씁니다.

**사용 시나리오:**
- 반복되는 구조물 배치 (가로등, 나무, 집 등)
- 빠른 복제
- 패턴 생성

### 스무스 브러시 (Smooth)
```bash
/bp tool brush smooth <반지름>          # 반지름 1~20

# 예시
/bp tool brush smooth 5               # 반지름 5 스무스
```

**사용 시나리오:**
- 지형 다듬기
- 언덕 부드럽게
- 자연스러운 경사

### 높이기 브러시 (Raise)
```bash
/bp tool brush raise <반지름>           # 반지름 1~20

# 예시
/bp tool brush raise 5                # 지형 올리기
```

### 낮추기 브러시 (Lower)
```bash
/bp tool brush lower <반지름>           # 반지름 1~20

# 예시
/bp tool brush lower 5                # 지형 내리기
```

강도를 정하려면 지형 모듈의 `/bp terrain brush <종류> <반지름> <강도>`를 씁니다(아래 지형 브러시 절).

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-SPH-01 | 구 브러시는 클릭한 블록을 중심으로 반지름 안을 재료로 채우고, `h`를 붙이면 껍질만 놓는다 | `BrushSystemTest` | `SphereBrush`, `BrushCommandExecutor`, `BrushCommands` |
| BRG-CYL-01 | 원기둥 브러시는 반지름과 높이의 원기둥을 놓고, `h`를 붙이면 옆면 껍질만 놓는다 | `BrushSystemTest` | `CylinderBrush`, `BrushCommandExecutor`, `BrushCommands` |
| BRG-CLIP-01 | 클립보드 브러시는 클립보드를 그 가운데가 클릭한 블록에 오도록 붙여 넣는다 | `brush.gravity_clipboard_fall` | `BrushApplyExecutor`, `ClipboardBrush`, `ClipboardPool` |
| BRG-CLIP-02 | 클립보드가 없으면 `/bp tool brush clipboard`는 브러시를 걸지 않고 클립보드가 없다고 알린다 | 수동 | `BrushCommandExecutor` |
| BRG-RAISE-01 | 높이기/낮추기 브러시는 반지름 안 지형 표면을 올리거나 내린다 | `brush.raise` | `core/logic/src/main/java/dev/buildpali/core/logic/brush/RaiseBrush.java`, `ProceduralBrushHandler`, `BrushCommands` |
| BRG-SMOOTH-01 | 스무스 브러시는 반지름 안 지형 높이를 고르게 다듬는다 | 수동 | `core/logic/src/main/java/dev/buildpali/core/logic/brush/SmoothBrush.java`, `BrushCommandExecutor` |

---

## 고급 브러시

### 그래디언트 브러시 (Gradient)
```bash
/bp tool brush gradient <블록1> <블록2> <반지름>   # 반지름 1~20

# 예시
/bp tool brush gradient stone dirt 10
/bp tool brush gradient sand gravel 5
```

**효과:**
- 가운데는 블록1, 바깥으로 갈수록 블록2로 부드럽게 전환

### 스플래터 브러시 (Splatter)
```bash
/bp tool brush splatter <블록> <반지름> [강도]   # 반지름 1~20, 강도 0.1~1.0 (기본 0.5)

# 예시
/bp tool brush splatter grass_block 8 0.7
/bp tool brush splatter stone 5 0.5
```

**효과:**
- 가운데에서 멀어질수록 낮은 확률로 블록 배치
- 자연스러운 효과

### 침식 브러시 (Erosion)
```bash
/bp tool brush erosion [반지름]         # 반지름 1~10, 생략하면 3

# 예시
/bp tool brush erosion 5
/bp tool brush erosion 10
```

**효과:**
- 지형을 낮추고 느슨한 블록을 깎아 자연스럽게 침식
- 사면/벼랑 자연화

### 중력 브러시 (Gravity)
```bash
/bp tool brush gravity [반지름]         # 반지름 1~20, 생략하면 5

# 예시
/bp tool brush gravity 5
/bp tool brush gravity 10
```

**효과:**
- 공중에 떠있는 블록을 아래로 떨어뜨림
- 자연 지형 정리

### 버처 브러시 (Butcher)
```bash
/bp tool brush butcher [반지름]         # 반지름 1~100, 생략하면 5

# 예시
/bp tool brush butcher 10              # 반지름 내 적대적 몹 제거
```

**효과:**
- 해당 반지름 내 적대적 몹만 제거 (동물·주민 등은 남음)
- 건축 공간 정리

### 소화 브러시 (Extinguish)
```bash
/bp tool brush extinguish [반지름]      # 반지름 1~50, 생략하면 5
# 단축형
/bp tool brush extinguish [반지름]

# 예시
/bp tool brush extinguish 10
/bp tool brush extinguish 5
```

**효과:**
- 불과 영혼 불 블록 제거

### 채우기 브러시 (Fill)
```bash
/bp tool brush fill <블록> <반지름> [깊이]   # 반지름 1~50, 깊이 1~256 (기본 1)

# 예시
/bp tool brush fill water 5           # 반지름 5, 깊이 1
/bp tool brush fill stone 3 3         # 깊이 3까지 채우기
```

**효과:**
- 표면에서 아래로 깊이만큼 내려가며 빈 칸을 채움
- 웅덩이/구멍 메우기

### 직선 브러시 (Line)
```bash
/bp tool brush line <블록>

# 예시
/bp tool brush line stone
/bp tool brush line oak_log
```

**효과:**
- 첫 우클릭은 시작점만 기억하고, 두 번째 우클릭에서 두 점을 잇는 직선을 놓음
- 계속 우클릭하면 직전 끝점에서 이어서 그림 (경계선/경로 그리기)

### 눈 브러시 (Snow)
```bash
/bp tool brush snow [반지름]            # 반지름 1~20, 생략하면 5

# 예시
/bp tool brush snow 5
/bp tool brush snow 10
```

**효과:**
- 지표면 위에 눈 레이어 배치

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-GRAD-01 | 그래디언트 브러시는 가운데에 블록1, 가장자리로 갈수록 블록2를 놓는다 | 수동 | `GradientBrush`, `ProceduralBrushHandler` |
| BRG-SPLAT-01 | 스플래터 브러시는 가운데에서 멀수록 낮은 확률로, 강도(0.1~1.0)에 비례해 블록을 흩뿌린다 | 수동 | `SplatterBrush`, `ProceduralBrushHandler` |
| BRG-ERO-01 | 침식 브러시(반지름 1~10, 기본 3)는 반지름 안 지형을 깎아 낮춘다 | 수동 | `ErosionBrush`, `ProceduralBrushHandler` |
| BRG-GRAV-01 | 중력 브러시는 반지름 안에서 떠 있는 블록을 순서를 지켜 아래 바닥까지 떨어뜨리고, 이미 바닥에 닿은 기둥은 그대로 둔다 | `GravityBrushTest` | `GravityBrush`, `ProceduralBrushHandler`, `BrushApplyExecutor` |
| BRG-BUTCH-01 | 버처 브러시는 클릭한 곳에서 반지름 안의 적대적 몹만 없애고 블록은 바꾸지 않는다 | 수동 | `BrushApplyExecutor`, `ButcherBrush` |
| BRG-EXT-01 | 소화 브러시는 반지름 안의 불과 영혼 불만 없앤다 | 수동 | `ExtinguishBrush`, `ProceduralBrushHandler` |
| BRG-FILL-01 | 채우기 브러시는 반지름 안 각 열에서 표면 아래로 깊이만큼의 빈 칸을 재료로 채운다 | 수동 | `FillBrush`, `ProceduralBrushHandler` |
| BRG-LINE-01 | 직선 브러시는 첫 클릭에서 아무것도 놓지 않고 시작점을 기억하며, 다음 클릭에서 두 점 사이에 직선을 놓는다 | 수동 | `LineBrush`, `ProceduralBrushHandler` |
| BRG-SNOW-01 | 눈 브러시는 반지름 안 드러난 표면 위에 눈 레이어를 놓는다 | 수동 | `SnowBrush`, `ProceduralBrushHandler` |

---

## 브러시 설정 기록 (Brush History)

브러시 **설정** 변경(브러시를 걸거나 바꾸거나 푼 일)만 따로 기록합니다. 브러시로 바꾼 블록은 여기가 아니라 `/bp history undo`로 되돌립니다(아래 Undo/Redo 절).

```bash
/bp tool brush history           # 기록 항목 수
/bp tool brush history undo      # 직전 브러시 설정으로 되돌리기
/bp tool brush history redo      # 되돌린 설정 다시 적용
/bp tool brush history clear     # 기록 삭제
```

- 플레이어마다 최근 20개까지 기억합니다.

### 현재 브러시 확인
```bash
/bp tool info                   # 손에 든 브러시 정보
/bp tool list                   # 브러시를 건 아이템 목록
```

**출력 예시:**
```
브러시 정보:
  종류: sphere
  크기: 5
  블록: minecraft:stone
```

### 브러시 제거
```bash
/bp tool none                   # 손에 든 도구의 브러시 제거
```

### 브러시 크기 조정
```bash
/bp tool brush size <크기>            # 브러시 크기 변경 (1~100)

# 예시
/bp tool brush sphere stone 5
/bp tool brush size 10                # 크기를 10으로 변경
```
- 손에 든 아이템에 브러시가 없으면 바꾸지 않고 알립니다.

### 브러시 재료 변경
재료만 바꾸는 명령은 없습니다. 같은 브러시를 새 재료로 다시 지정합니다.
```bash
/bp tool brush sphere stone 5
/bp tool brush sphere dirt 5          # 돌 → 흙으로 변경
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-HIST-01 | `/bp tool brush history undo`/`redo`는 브러시 설정 변경을 되돌리거나 다시 적용하고, 월드의 블록은 바꾸지 않는다 | 수동 | `BrushHistoryService`, `BrushLifecycleHandler`, `BrushCommandExecutor` |
| BRG-HIST-02 | 브러시 설정 기록은 플레이어마다 최근 20개까지 남는다 | 수동 | `BrushHistoryService` |
| BRG-INFO-01 | `/bp tool info`는 손에 든 아이템의 브러시 종류, 크기, 재료를 알리고, 브러시가 없으면 그렇다고 알린다 | 수동 | `BrushLifecycleHandler` |
| BRG-SIZE-01 | `/bp tool brush size <1~100>`은 손에 든 브러시의 크기만 바꾸고, 브러시가 없으면 아무것도 바꾸지 않는다 | 수동 | `BrushLifecycleHandler`, `BrushCommands` |

---

## 실전 활용 예시

### 예시 1: 자연스러운 언덕 만들기
```bash
# 1. 돌로 기본 형태
/bp tool brush sphere stone 15
[우클릭으로 여러 번 쌓기]

# 2. 흙으로 표면 덮기
/bp tool brush sphere dirt 16
[표면 우클릭]

# 3. 부드럽게 다듬기
/bp tool brush smooth 10
[전체적으로 우클릭]

# 4. 잔디 추가
/bp tool brush splatter grass_block 8 0.5
[표면에 우클릭]
```

### 예시 2: 가로등 반복 배치
```bash
# 1. 가로등 하나 건축

# 2. 선택 후 복사
/bp sel wand
[가로등 선택]
/bp clip copy

# 3. 클립보드 브러시 설정
/bp tool brush clipboard

# 4. 도로를 따라 우클릭으로 가로등 배치!
```

### 예시 3: 빠른 기둥 건설
```bash
# 원기둥 브러시로 기둥 세우기
/bp tool brush cylinder stone_bricks 2 20

# 건물 모서리마다 우클릭
[모서리 1 - 우클릭]
[모서리 2 - 우클릭]
[모서리 3 - 우클릭]
[모서리 4 - 우클릭]
```

### 예시 4: 동굴 파기
```bash
# 공기 브러시로 동굴 파기
/bp tool brush sphere air 8

# 동굴 경로를 따라 우클릭
[우클릭 - 우클릭 - 우클릭...]

# 입구 다듬기
/bp tool brush smooth 5
[입구 주변 우클릭]
```

---

## 지형 브러시 (Terrain)

지형 전용 브러시는 별도 명령어를 사용합니다:

```bash
# 지형 브러시 설정 (반지름 1~50, 기본 5 / 강도 0.0~1.0, 기본 0.5)
/bp terrain brush <타입> [반지름] [강도]

# 타입: smooth, erode, raise, lower
/bp terrain brush smooth 10 0.5
/bp terrain brush raise 5 1.0

# 지형 브러시 적용 (발밑 중심, 또는 at=x,y,z 지정 좌표)
/bp terrain apply [at=x,y,z]
```

**차이점:**
- 일반 브러시: 블록 배치
- 지형 브러시: 지형 변형 (Y축 변경)

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-TER-01 | `/bp terrain brush <타입> [반지름] [강도]`(타입 `smooth`·`erode`·`raise`·`lower`)로 고른 지형 브러시를 `/bp terrain apply [at=x,y,z]`가 플레이어 발밑(또는 지정 좌표)을 중심으로 적용하고, 모르는 타입은 거절한다 | `TerrainCommandsTest` | `TerrainCommands`, `BuildPaliTerrainExtension` |
| BRG-TER-02 | raise는 반지름 안 표면 위에 블록을 쌓고, lower는 위에서부터 깎으며, 땅이 없는 열은 건너뛴다 | `TerrainBrushesTest` | `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/RaiseBrush.java`, `LowerBrush`, `TerrainCommands` |
| BRG-TER-03 | 강도 0의 smooth는 아무것도 바꾸지 않고, smooth는 평평한 땅은 두고 솟은 곳만 깎는다 | `TerrainBrushesTest` | `terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush/SmoothBrush.java`, `TerrainCommands` |

---

## 브러시 바인딩 (아이템별 설정)

서로 다른 아이템에 서로 다른 브러시를 설정할 수 있습니다:

```bash
# 나무 도끼 - 돌 브러시
[나무 도끼 들기]
/bp tool brush sphere stone 5

# 돌 도끼 - 흙 브러시
[돌 도끼 들기]
/bp tool brush sphere dirt 8

# 다이아 도끼 - 클립보드 브러시
[다이아 도끼 들기]
/bp tool brush clipboard
```

**장점:**
- 여러 브러시를 동시에 사용
- 빠른 전환

플레이어 한 명이 브러시를 걸 수 있는 아이템은 10개까지입니다. 이미 브러시가 있는 아이템에 다시 거는 것은 언제나 됩니다.

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-BIND-01 | 브러시는 플레이어와 아이템 종류마다 따로 걸리고, 아이템을 바꿔 들면 그 아이템의 브러시가 쓰인다 | `BrushSystemTest` | `BrushManager`, `BrushCommandExecutor` |
| BRG-BIND-02 | 한 플레이어가 브러시를 건 아이템이 10개면 새 아이템에는 걸지 않고 알리지만, 이미 건 아이템의 브러시는 바꿀 수 있다 | `BrushSystemTest` | `BrushManager`, `BrushCommandExecutor` |

---

## 팁 & 트릭

### 정밀한 배치
```bash
# 작은 크기로 시작
/bp tool brush sphere stone 2

# 필요시 크기 증가
/bp tool brush size 5
/bp tool brush size 10
```

### 중공 구조물
```bash
# 속이 빈 구 한 번에
/bp tool brush sphere stone 10 h
[우클릭]

# 또는 구 브러시로 외부를 만들고 작은 공기 브러시로 내부 비우기
/bp tool brush sphere stone 10
[우클릭]
/bp tool brush sphere air 8
[중심에 우클릭]
```

### 빠른 스택 생성
```bash
# 클립보드 브러시로 반복 구조
/bp clip copy
/bp tool brush clipboard

# 일렬로 배치
[우클릭 - 이동 - 우클릭 - 이동 - 우클릭]
```

### 재료 변경 없이 크기만 조정
```bash
/bp tool brush size 15                # 크기만 변경
```

---

## 주의사항

**우클릭 전 항상 확인하세요**
- 브러시는 즉시 블록을 배치합니다
- Undo로 되돌릴 수 있지만 조심하세요

**큰 브러시는 서버에 부담을 줄 수 있습니다**
- 권장 최대 크기: 반지름 20 이하
- 너무 크면 렉이 발생할 수 있습니다

**클립보드 브러시는 클립보드가 있어야 합니다**
```bash
# 에러: 클립보드가 없음
/bp tool brush clipboard

# 해결: 먼저 복사
/bp clip copy
/bp tool brush clipboard
```

**손에 든 아이템별로 브러시가 다릅니다**
- 아이템을 바꾸면 브러시도 바뀝니다
- 각 아이템마다 설정 필요

---

## Undo/Redo

브러시 작업도 Undo로 되돌릴 수 있습니다:

```bash
# 브러시로 작업
[우클릭 - 실수!]

# 되돌리기
/bp history undo

# 다시 실행
/bp history redo
```

| ID | 서술 | 증거 | 관련 코드 |
|---|---|---|---|
| BRG-UNDO-01 | 브러시 한 번의 적용은 편집 기록 한 칸으로 남아 `/bp history undo`로 되돌리고 `redo`로 다시 적용할 수 있다 | 수동 | `BrushApplyExecutor`, `BrushEventHandler`, `UnifiedHistoryService` |

---

## 체크리스트

브러시 사용 전:
- [ ] 올바른 아이템을 들었는가?
- [ ] 브러시 크기가 적절한가?
- [ ] 재료가 올바른가?
- [ ] 주변에 영향이 없는가?

브러시 설정 후:
- [ ] `/bp tool info`로 확인했는가?
- [ ] 테스트 우클릭을 했는가?
- [ ] Undo 가능 여부를 확인했는가?

---

## 관련 가이드

- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 전체 명령어 레퍼런스
- [CLIPBOARD_GUIDE.md](CLIPBOARD_GUIDE.md) - 클립보드 가이드
- 지형 편집 가이드 (준비 중)
