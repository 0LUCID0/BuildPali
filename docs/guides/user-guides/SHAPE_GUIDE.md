# 도형 생성 가이드

> 최종 업데이트: 2025-12-27

BuildPali에서 다양한 3D 도형을 생성하는 방법입니다.

---

## 지원 도형

| 도형 | 명령어 | 축/방향 지원 | 설명 |
|------|--------|-------------|------|
| 구 | `/bp gen sphere` | - | 구체 |
| 원기둥 | `/bp gen cylinder` | ✅ x/y/z | 원기둥 (모든 축) |
| 피라미드 | `/bp gen pyramid` | - | 정사각형 밑면 |
| 원뿔 | `/bp gen cone` | ✅ x/y/z | 원뿔 (모든 축) |
| 토러스 | `/bp gen torus` | - | 도넛 모양 |
| 반구 | `/bp gen dome` | ✅ 6방향 | 반구 (모든 방향) |
| 원 | `/bp gen circle` | ✅ x/y/z | 평면 원 |
| 타원체 | `/bp gen ellipsoid` | - | 비대칭 구체 |

---

## 명령어 사용법

### 구 (Sphere)
```bash
/bp gen sphere <블록> <반지름> [h] [위치]

# 예시
/bp gen sphere stone 10              # 반지름 10 돌 구
/bp gen sphere glass 15 h            # 중공 유리 구
/bp gen sphere stone 10 @look        # 바라보는 곳에 구
```

### 원기둥 (Cylinder)
```bash
/bp gen cylinder <블록> <반지름> <높이> [축] [h] [위치]

# 축: x, y(기본), z
# 예시
/bp gen cylinder oak_log 5 20        # 수직 원기둥 (Y축)
/bp gen cyl stone 5 30 x             # 수평 원기둥 (X축)
/bp gen cyl glass 5 30 z h           # Z축 중공 튜브
/bp gen cyl stone 5 20 @look         # 바라보는 곳에
```

### 원뿔 (Cone)
```bash
/bp gen cone <블록> <반지름> <높이> [축] [h] [위치]

# 축: x, y(기본), z
# 예시
/bp gen cone dirt 10 20              # 위쪽 원뿔
/bp gen cone stone 8 15 x            # X축 방향 원뿔
/bp gen cone stone 8 15 z h          # Z축 중공 원뿔
```

### 반구 (Dome)
```bash
/bp gen dome <블록> <반지름> [방향] [h] [위치]

# 방향: up(기본), down, north, south, east, west
# 예시
/bp gen dome stone 10                # 위쪽 반구
/bp gen dome stone 10 down           # 아래쪽 반구 (그릇)
/bp gen dome glass 15 north h        # 북쪽 중공 반구
/bp gen dome stone 10 @center        # 선택 영역 중심에
```

### 원 (Circle)
```bash
/bp gen circle <블록> <반지름> [축] [h] [위치]

# 축: x(YZ평면), y(수평, 기본), z(XY평면)
# h: 테두리만
# 예시
/bp gen circle stone 10              # 수평 원 (바닥)
/bp gen circle stone 10 h            # 수평 원형 테두리
/bp gen circle stone 10 z            # 수직 원 (XY평면)
/bp gen circle glass 15 x h          # YZ평면 테두리
```

### 피라미드 (Pyramid)
```bash
/bp gen pyramid <블록> <크기> [h] [위치]

# 예시
/bp gen pyramid sandstone 15
/bp gen pyramid quartz_block 20 h
```

### 토러스 (Torus)
```bash
/bp gen torus <블록> <주반경> <부반경> [h] [위치]

# 예시
/bp gen torus stone 20 5
/bp gen torus glass 15 3 h
```

### 타원체 (Ellipsoid)
```bash
/bp gen ellipsoid <블록> <rx> <ry> <rz> [h] [위치]

# 예시
/bp gen ellipsoid stone 10 5 8
/bp gen ellipsoid glass 20 10 15 h
```

---

## 위치 지정 (@ 선택자)

기본적으로 도형은 **플레이어 위치**에 생성됩니다.
`@` 선택자 또는 좌표로 위치를 지정할 수 있습니다:

### 위치 선택자
```bash
@me / @here / @feet    # 플레이어 위치 (발)
@eye / @head           # 눈 높이
@look[dist=50]         # 바라보는 블록
@pos1 / @pos2          # 선택 영역 꼭짓점
@center                # 선택 영역 중심
100,64,200             # 직접 좌표
```

### 예시
```bash
/bp gen sphere stone 10 @me           # 현재 위치
/bp gen sphere stone 10 @look         # 바라보는 곳
/bp gen sphere stone 10 @center       # 선택 영역 중심
/bp gen sphere stone 10 100,64,200    # 좌표 직접 지정
/bp gen sphere stone 10 100 64 200    # 공백 구분도 가능
```

**자세한 내용**: `/bp help center`

---

## 중공(Hollow) 옵션

세 가지 방법으로 중공 도형을 만들 수 있습니다:

```bash
# 방법 1: h 접미사
/bp gen sphere stone 10 h

# 방법 2: hollow 키워드
/bp gen sphere stone 10 hollow

# 방법 3: h 접두사 명령어
/bp gen hsphere stone 10
```

---

## 패턴 사용

도형에 블록 패턴을 사용할 수 있습니다:

```bash
# 랜덤 혼합
/bp gen sphere stone,dirt 10

# 가중치 혼합
/bp gen sphere 50%stone,50%glass 10
/bp gen pyramid 30%stone,30%dirt,40%sand 15
```

---

## 팁

1. **큰 도형 주의**: 반지름 50+ 도형은 서버에 부하를 줄 수 있습니다
2. **속도 조절**: `/bp sys speed 500`으로 속도를 낮춰 렉을 줄일 수 있습니다
3. **진행 확인**: 액션바에서 진행률을 확인할 수 있습니다
4. **취소**: `/bp sys cancel`로 진행 중인 도형 생성을 취소할 수 있습니다

---

*더 자세한 명령어는 `/bp help` 참조*

