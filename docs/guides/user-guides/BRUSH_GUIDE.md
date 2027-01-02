# 브러시 시스템 가이드

BuildPali의 브러시 시스템으로 우클릭만으로 블록을 배치하는 방법입니다.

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
- `/bp tool apply`는 손에 든 브러시를 바라보는 블록에 한 번 적용합니다.

### 3. 브러시 해제
```bash
/bp tool unbind                 # 브러시 제거
```

---

## 브러시 종류

### 구 브러시 (Sphere)
```bash
/bp tool brush sphere <블록> <반지름> [h]   # 반지름은 서버 브러시 한도 이내(기본 64), h를 붙이면 속이 빈 구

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
/bp tool brush cylinder <블록> <반지름> <높이> [h]   # 반지름은 서버 브러시 한도 이내(기본 64), 높이 1~256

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
/bp clipboard copy

# 2. 클립보드 브러시 설정
/bp tool brush clipboard

# 3. 우클릭으로 구조물 도장 찍기! (클릭한 블록이 구조물의 가운데)
```
- `/bp schematic loadall`로 여러 설계도를 불러 두었으면 찍을 때마다 그중 하나를 무작위로 씁니다.

**사용 시나리오:**
- 반복되는 구조물 배치 (가로등, 나무, 집 등)
- 빠른 복제
- 패턴 생성

### 스무스 브러시 (Smooth)
```bash
/bp tool brush smooth <반지름>          # 서버 브러시 한도 이내(기본 64)

# 예시
/bp tool brush smooth 5               # 반지름 5 스무스
```

**사용 시나리오:**
- 지형 다듬기
- 언덕 부드럽게
- 자연스러운 경사

### 높이기 브러시 (Raise)
```bash
/bp tool brush raise <반지름>           # 서버 브러시 한도 이내(기본 64)

# 예시
/bp tool brush raise 5                # 지형 올리기
```

### 낮추기 브러시 (Lower)
```bash
/bp tool brush lower <반지름>           # 서버 브러시 한도 이내(기본 64)

# 예시
/bp tool brush lower 5                # 지형 내리기
```

---

## 고급 브러시

### 그래디언트 브러시 (Gradient)
```bash
/bp tool brush gradient <블록1> <블록2> <반지름>   # 서버 브러시 한도 이내(기본 64)

# 예시
/bp tool brush gradient stone dirt 10
/bp tool brush gradient sand gravel 5
```

**효과:**
- 가운데는 블록1, 바깥으로 갈수록 블록2로 부드럽게 전환

### 흩뿌리기 브러시 (Scatter)
```bash
/bp tool brush scatter <패턴> <반지름> [밀도] [cells=ground|all] [edge=<블록 수>]   # 밀도 0..1, 기본 0.3

# 땅 위에 꽃 심기: 기둥마다 맨 위 블록의 바로 위 빈칸에 놓습니다 (cells=ground가 기본)
/bp tool brush scatter poppy 5 0.3

# 벽이나 바닥을 낡게 만들기: 공 모양 안의 모든 칸에 섞고, 가장자리로 갈수록 옅게
/bp tool brush scatter stone 5 0.5 cells=all edge=5
```

- `cells=all`은 공기 칸도 칠합니다. 있는 블록만 바꾸려면 브러시 마스크를 `notair()`로 거세요.
- `edge=5`는 바깥쪽 5블록에서 점점 옅어진다는 뜻입니다. 반지름과 같으면 가운데부터 옅어집니다.
- 밀도 1은 옅어지는 가장자리를 빼고 모든 칸을 칠합니다.

**효과:**
- 가운데에서 멀어질수록 낮은 확률로 블록 배치
- 자연스러운 효과

### 침식 브러시 (Erode)
```bash
/bp tool brush erode [반지름]           # 서버 브러시 한도 이내(기본 64), 생략하면 3

# 예시
/bp tool brush erode 5
/bp tool brush erode 10
```

**효과:**
- 지형을 낮추고 느슨한 블록을 깎아 자연스럽게 침식
- 사면/벼랑 자연화

### 중력 브러시 (Gravity)
```bash
/bp tool brush gravity [반지름]         # 서버 브러시 한도 이내(기본 64), 생략하면 5

# 예시
/bp tool brush gravity 5
/bp tool brush gravity 10
```

**효과:**
- 공중에 떠있는 블록을 아래로 떨어뜨림
- 자연 지형 정리

### 몹 지우기 브러시 (Remove mobs)
```bash
/bp tool brush removemobs [반지름]         # 서버 탐색 한도 이내(기본 128), 생략하면 5

# 예시
/bp tool brush removemobs 10              # 반지름 내 적대적 몹 제거
```

**효과:**
- 해당 반지름 내 적대적 몹만 제거 (동물·주민 등은 남음)
- 건축 공간 정리

### 소화 브러시 (Extinguish)
```bash
/bp tool brush extinguish [반지름]      # 서버 브러시 한도 이내(기본 64), 생략하면 5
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
/bp tool brush fill <블록> <반지름> [깊이]   # 서버 브러시 한도 이내(기본 64), 깊이 1~256 (기본 1)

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
/bp tool brush snow [반지름]            # 서버 브러시 한도 이내(기본 64), 생략하면 5

# 예시
/bp tool brush snow 5
/bp tool brush snow 10
```

**효과:**
- 지표면 위에 눈 레이어 배치

---

## 대칭
```bash
/bp tool symmetry x      # 지금 서 있는 곳을 지나는 면으로 좌우 대칭
/bp tool symmetry r6     # 지금 서 있는 곳 둘레에 6조각으로 반복 (r2~r64)
/bp tool symmetry xr6    # 조각마다 좌우 대칭도 함께
/bp tool symmetry off
```

브러시와 도형에 지정한 블록은 `/bp clipboard flip`과 같은 규칙으로 뒤집힙니다. X 대칭에서는 동쪽을 보는 계단이 서쪽을 보고, Z 대칭에서는 북쪽을 보는 계단이 남쪽을 봅니다. Y 대칭에서는 아래쪽 계단과 반 블록이 위쪽으로 뒤집힙니다. 여러 축을 켜면 각 축으로 뒤집은 뒤 조각 각도만큼 돌립니다. 패턴이 월드에서 읽은 블록은 그대로 둡니다.

계단, 통나무, 문처럼 방향이 있는 블록은 90도의 배수만큼 떨어진 조각에서 자리와 함께 방향이 돕니다. 둥근 탑을 4조각으로 지으면 계단이 모두 바깥을 봅니다. 8조각의 사이 조각(45도)에서는 곧은 계단이 대각선을 보는 모서리 계단이 되고, 모서리 계단은 곧은 계단이 됩니다. 안쪽 모서리인지 바깥쪽 모서리인지는 옆에 있는 계단에 맞춰집니다. 옆에 맞는 계단이 없는 모서리 계단은, 나중에 바로 옆 블록이 바뀌면 게임이 곧은 계단으로 되돌립니다. 서 있는 표지판, 현수막, 머리는 방향이 16가지라서 조각 수와 상관없이 가장 가까운 방향으로 돕니다. 그 밖의 블록과, 5조각(72도)처럼 45도의 배수가 아닌 각도의 계단은 조각에 따라 더 돌지 않습니다. 놓는 모양 자체는 돌지 않습니다. 이미 지은 것을 돌려 붙이려면 `/bp edit revolve`를 쓰세요.

## 도구·브러시 설정 기록 (Tool History)

브러시·도구 **설정** 변경(브러시·도구 바인딩, 크기·마스크·소스·변환·스크롤, `range`·`target`·`tracemask`, 대칭, 시드; 마우스 휠 조작 제외)만 따로 기록합니다. 브러시로 바꾼 블록은 여기가 아니라 `/bp history undo`로 되돌립니다(아래 Undo/Redo 절).

```bash
/bp history tool            # 기록 항목 수
/bp history undo tool       # 직전 도구·브러시 설정으로 되돌리기
/bp history redo tool       # 되돌린 설정 다시 적용
/bp history clear tool      # 기록 삭제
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
/bp tool unbind                 # 손에 든 도구의 브러시 제거
```

### 브러시 크기 조정
```bash
/bp tool size <크기>                  # 브러시 크기 변경 (서버 브러시 한도 이내, 기본 64)

# 예시
/bp tool brush sphere stone 5
/bp tool size 10                      # 크기를 10으로 변경
```
- 손에 든 아이템에 브러시가 없으면 바꾸지 않고 알립니다.

### 브러시 재료 변경
재료만 바꾸는 명령은 없습니다. 같은 브러시를 새 재료로 다시 지정합니다.
```bash
/bp tool brush sphere stone 5
/bp tool brush sphere dirt 5          # 돌 → 흙으로 변경
```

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
/bp tool brush scatter short_grass 8 0.5
[표면에 우클릭]
```

### 예시 2: 가로등 반복 배치
```bash
# 1. 가로등 하나 건축

# 2. 선택 후 복사
/bp tool give selection
[가로등 선택]
/bp clipboard copy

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

---

## 팁 & 트릭

### 정밀한 배치
```bash
# 작은 크기로 시작
/bp tool brush sphere stone 2

# 필요시 크기 증가
/bp tool size 5
/bp tool size 10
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
/bp clipboard copy
/bp tool brush clipboard

# 일렬로 배치
[우클릭 - 이동 - 우클릭 - 이동 - 우클릭]
```

### 재료 변경 없이 크기만 조정
```bash
/bp tool size 15                      # 크기만 변경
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
/bp clipboard copy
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

[상세 동작 명세](../../spec/USER_OPERATIONS.md#브러시-동작-명세)
