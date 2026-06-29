# 🖌️ 브러시 시스템 가이드

> 최종 업데이트: 2026-02-07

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
/bp brush sphere <블록> <크기>
```

### 2. 브러시 사용
```
손에 브러시를 들고 우클릭 → 블록 배치!
```

### 3. 브러시 해제
```bash
/bp brush none                   # 브러시 제거
```

---

## 브러시 종류

### 구 브러시 (Sphere)
```bash
/bp brush sphere <블록> <반지름>

# 예시
/bp brush sphere stone 5         # 반지름 5 돌 구
/bp brush sphere glass 3         # 반지름 3 유리 구
/bp brush sphere oak_log 10      # 반지름 10 참나무
```

**사용 시나리오:**
- 언덕 만들기
- 동굴 파기
- 구형 건물

### 원기둥 브러시 (Cylinder)
```bash
/bp brush cyl <블록> <반지름> <높이>

# 예시
/bp brush cyl stone_bricks 3 10  # 반지름 3, 높이 10 기둥
/bp brush cyl glass 2 5          # 유리 원기둥
```

**사용 시나리오:**
- 기둥 세우기
- 나무 만들기
- 타워 건설

### 클립보드 브러시 (Clipboard)
```bash
/bp brush clipboard              # 클립보드를 브러시로

# 사용법
# 1. 구조물 복사
/bp clip copy

# 2. 클립보드 브러시 설정
/bp brush clipboard

# 3. 우클릭으로 구조물 도장 찍기!
```

**사용 시나리오:**
- 반복되는 구조물 배치 (가로등, 나무, 집 등)
- 빠른 복제
- 패턴 생성

### 스무스 브러시 (Smooth)
```bash
/bp brush smooth <반지름> [강도]

# 예시
/bp brush smooth 5               # 반지름 5 스무스
/bp brush smooth 10 0.8          # 강도 0.8
```

**사용 시나리오:**
- 지형 다듬기
- 언덕 부드럽게
- 자연스러운 경사

### 높이기 브러시 (Raise)
```bash
/bp brush raise <반지름> [강도]

# 예시
/bp brush raise 5                # 지형 올리기
/bp brush raise 10 2             # 빠르게 올리기
```

### 낮추기 브러시 (Lower)
```bash
/bp brush lower <반지름> [강도]

# 예시
/bp brush lower 5                # 지형 내리기
/bp brush lower 10 2             # 빠르게 내리기
```

---

## 고급 브러시

### 그래디언트 브러시 (Gradient)
```bash
/bp brush gradient <블록1> <블록2> <크기>

# 예시
/bp brush gradient stone dirt 10
/bp brush gradient sand gravel 5
```

**효과:**
- 두 블록 사이를 부드럽게 전환

### 스플래터 브러시 (Splatter)
```bash
/bp brush splatter <블록> <크기> [확률]

# 예시
/bp brush splatter grass_block 8 0.7
/bp brush splatter stone 5 0.5
```

**효과:**
- 랜덤하게 블록 배치
- 자연스러운 효과

### 침식 브러시 (Erosion)
```bash
/bp brush erosion <크기> [강도]

# 예시
/bp brush erosion 10
/bp brush erosion 15 0.8
```

**효과:**
- 지형을 자연스럽게 침식

### 낮추기 브러시 (Lower)
```bash
/bp brush lower <반지름> [강도]

# 예시
/bp brush lower 5                # 지형 내리기
/bp brush lower 10 2             # 빠르게 내리기
```

**사용 시나리오:**
- 분지/계곡 만들기
- 지형 파내기
- 평탄화 전처리

### 침식 브러시 (Erosion)
```bash
/bp brush erosion <반지름>

# 예시
/bp brush erosion 5
/bp brush erosion 10
```

**효과:**
- 블록들을 자연스럽게 깎아내림
- 사면/벼랑 자연화

### 중력 브러시 (Gravity)
```bash
/bp brush gravity <반지름>

# 예시
/bp brush gravity 5
/bp brush gravity 10
```

**효과:**
- 공중에 떠있는 블록을 아래로 떨어뜨림
- 자연 지형 정리

### 버처 브러시 (Butcher)
```bash
/bp brush butcher <반지름>

# 예시
/bp brush butcher 10              # 반지름 내 엔티티 제거
```

**효과:**
- 해당 반지름 내 엔티티(몹 등) 제거
- 건축 공간 정리

### 소화 브러시 (Extinguish)
```bash
/bp brush extinguish <반지름>
# 단축형
/bp brush ex <반지름>

# 예시
/bp brush extinguish 10
/bp brush ex 5
```

**효과:**
- 화염/불 블록 제거

### 채우기 브러시 (Fill)
```bash
/bp brush fill <블록> <반지름> [깊이]

# 예시
/bp brush fill water 5           # 반지름 5, 깊이 1
/bp brush fill stone 3 3         # 깊이 3까지 채우기
```

**효과:**
- 지표면 아래까지 채우기
- 웅덩이/구멍 메우기

### 직선 브러시 (Line)
```bash
/bp brush line <블록>

# 예시
/bp brush line stone
/bp brush line oak_log
```

**효과:**
- 우클릭 위치에 직선 한 블록 배치
- 경계선/경로 그리기

### 눈 브러시 (Snow)
```bash
/bp brush snow <반지름>

# 예시
/bp brush snow 5
/bp brush snow 10
```

**효과:**
- 지표면 위에 눈 레이어 배치

---

## 브러시 히스토리 (Brush History)

브러시 작업만의 별도 히스토리 스택이 있습니다:

```bash
/bp brush history           # 현재 브러시 히스토리 정보
/bp brush history undo      # 마지막 브러시 작업 되돌리기
/bp brush history redo      # 되돌린 브러시 작업 다시 실행
/bp brush history clear     # 브러시 히스토리 삭제
```

**일반 `/bp history undo`와 차이:**
- 브러시 히스토리는 브러시 작업만 추적
- 더 세밀한 브러시 작업 관리 가능

### 현재 브러시 확인
```bash
/bp brush info                   # 손에 든 브러시 정보
```

**출력 예시:**
```
브러시: Sphere Brush
재료: stone
크기: 5
마지막 사용: 10초 전
```

### 브러시 제거
```bash
/bp brush none                   # 현재 브러시 제거
/bp brush clear                  # 모든 브러시 제거
```

### 브러시 크기 조정
```bash
/bp brush size <크기>            # 브러시 크기 변경

# 예시
/bp brush sphere stone 5
/bp brush size 10                # 크기를 10으로 변경
```

### 브러시 재료 변경
```bash
/bp brush material <블록>        # 재료만 변경

# 예시
/bp brush sphere stone 5
/bp brush material dirt          # 돌 → 흙으로 변경
```

---

## 실전 활용 예시

### 예시 1: 자연스러운 언덕 만들기
```bash
# 1. 돌로 기본 형태
/bp brush sphere stone 15
[우클릭으로 여러 번 쌓기]

# 2. 흙으로 표면 덮기
/bp brush sphere dirt 16
[표면 우클릭]

# 3. 부드럽게 다듬기
/bp brush smooth 10
[전체적으로 우클릭]

# 4. 잔디 추가
/bp brush splatter grass_block 8 0.5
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
/bp brush clipboard

# 4. 도로를 따라 우클릭으로 가로등 배치!
```

### 예시 3: 빠른 기둥 건설
```bash
# 원기둥 브러시로 기둥 세우기
/bp brush cyl stone_bricks 2 20

# 건물 모서리마다 우클릭
[모서리 1 - 우클릭]
[모서리 2 - 우클릭]
[모서리 3 - 우클릭]
[모서리 4 - 우클릭]
```

### 예시 4: 동굴 파기
```bash
# 공기 브러시로 동굴 파기
/bp brush sphere air 8

# 동굴 경로를 따라 우클릭
[우클릭 - 우클릭 - 우클릭...]

# 입구 다듬기
/bp brush smooth 5
[입구 주변 우클릭]
```

---

## 지형 브러시 (Terrain)

지형 전용 브러시는 별도 명령어를 사용합니다:

```bash
# 지형 브러시 설정
/bp terrain brush <타입> [반지름] [강도]

# 타입: smooth, erode, raise, lower
/bp terrain brush smooth 10 0.5
/bp terrain brush raise 5 1.0

# 지형 브러시 적용
/bp terrain apply
```

**차이점:**
- 일반 브러시: 블록 배치
- 지형 브러시: 지형 변형 (Y축 변경)

---

## 브러시 바인딩 (아이템별 설정)

서로 다른 아이템에 서로 다른 브러시를 설정할 수 있습니다:

```bash
# 나무 도끼 - 돌 브러시
[나무 도끼 들기]
/bp brush sphere stone 5

# 돌 도끼 - 흙 브러시
[돌 도끼 들기]
/bp brush sphere dirt 8

# 다이아 도끼 - 클립보드 브러시
[다이아 도끼 들기]
/bp brush clipboard
```

**장점:**
- 여러 브러시를 동시에 사용
- 빠른 전환

---

## 팁 & 트릭

### 💡 정밀한 배치
```bash
# 작은 크기로 시작
/bp brush sphere stone 2

# 필요시 크기 증가
/bp brush size 5
/bp brush size 10
```

### 💡 중공 구조물
```bash
# 구 브러시로 외부 만들기
/bp brush sphere stone 10
[우클릭]

# 작은 크기 공기 브러시로 내부 비우기
/bp brush sphere air 8
[중심에 우클릭]
```

### 💡 빠른 스택 생성
```bash
# 클립보드 브러시로 반복 구조
/bp clip copy
/bp brush clipboard

# 일렬로 배치
[우클릭 - 이동 - 우클릭 - 이동 - 우클릭]
```

### 💡 재료 변경 없이 크기만 조정
```bash
/bp brush size 15                # 크기만 변경
/bp brush material oak_log       # 재료만 변경
```

---

## 주의사항

⚠️ **우클릭 전 항상 확인하세요**
- 브러시는 즉시 블록을 배치합니다
- Undo로 되돌릴 수 있지만 조심하세요

⚠️ **큰 브러시는 서버에 부담을 줄 수 있습니다**
- 권장 최대 크기: 반지름 20 이하
- 너무 크면 렉이 발생할 수 있습니다

⚠️ **클립보드 브러시는 클립보드가 있어야 합니다**
```bash
# 에러: No clipboard!
/bp brush clipboard

# 해결: 먼저 복사
/bp clip copy
/bp brush clipboard
```

⚠️ **손에 든 아이템별로 브러시가 다릅니다**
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
- [ ] `/bp brush info`로 확인했는가?
- [ ] 테스트 우클릭을 했는가?
- [ ] Undo 가능 여부를 확인했는가?

---

## 관련 가이드

- [COMMAND_GUIDE.md](COMMAND_GUIDE.md) - 전체 명령어 레퍼런스
- [CLIPBOARD_GUIDE.md](CLIPBOARD_GUIDE.md) - 클립보드 가이드
- 지형 편집 가이드 (준비 중)

---

**마지막 업데이트**: 2026-02-07
