# BuildPali 명령어 완전 레퍼런스

**최종 업데이트**: 2026-02-04  
**상태**: docs 완전 통합 (모든 명령어 최신)

---

## 카테고리 구조
- 모든 명령은 `/bp <category> <subcommand>` 형식으로 호출됩니다.
- 주요 카테고리: `sel`, `edit`, `clip`, `shape`, `gen`, `brush`, `tool`, `schem`, `util`, `nav`, `history`, `job`, `alias`, `macro`, `args`, `sys`.
- 모든 명령은 `/bp <category> ...` 구조를 따릅니다.

## 권한
모든 `/bp` 명령어는 OP(퍼미션 레벨 2) 이상 필요

---

## 📚 명령어 목록

### 도움말
```bash
/bp help                     # 카테고리 목록
/bp help <category>          # 카테고리 상세
/bp help <category> <cmd>    # 단일 명령어 도움말
/bp info                     # 모드 정보
```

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
| **Shift+왼쪽 클릭** | hpos1 설정 | 최대 512블록 (레이트레이싱) |
| **Shift+오른쪽 클릭** | hpos2 설정 | 최대 512블록 (레이트레이싱) |

```bash
/bp sel pos1              # 현재 위치를 pos1으로
/bp sel pos2              # 현재 위치를 pos2로
/bp sel pos1 <x> <y> <z>  # 좌표로 pos1 지정

/bp sel hpos1             # 바라보는 블록을 pos1으로 (장거리)
/bp sel hpos2             # 바라보는 블록을 pos2로 (장거리)

/bp sel info              # 선택 영역 정보
```

#### 영역 조작
```bash
/bp sel expand <량> [방향]    # 확장
/bp sel contract <량> [방향]  # 축소
/bp sel shift <량> [방향]     # 이동

# 방향: up, down, north, south, east, west, me (플레이어 시선)
# 예시:
/bp sel expand 10 up         # 위로 10블록 확장
/bp sel shift 5              # 바라보는 방향으로 5블록 이동
```

---

### 영역 채우기

```bash
/bp edit set <패턴>

# 예시
/bp edit set stone                            # 돌
/bp edit set 50%oak_log,50%stone             # 50% 혼합
/bp edit set 30%stone,30%dirt,40%grass_block # 가중치 패턴
```

---

### 도형 생성

모든 도형은 플레이어 위치 기준이며, 명령 끝에 `<x> <y> <z>` 좌표를 추가하면 원하는 위치에 배치할 수 있습니다.

#### 구 (Sphere)
```bash
/bp shape sphere <블록> <반지름> [h]
/bp shape hsphere <블록> <반지름>         # 중공

# 예시
/bp shape sphere stone 10
/bp shape sphere glass 15 h               # 중공 유리 구
/bp shape sphere stone 10 100 64 200      # 좌표 지정
```

#### 원기둥 (Cylinder)
```bash
/bp shape cylinder <블록> <반지름> <높이> [축] [h]
/bp shape cyl <블록> <반지름> <높이>      # 단축형
/bp shape hcylinder <블록> <반지름> <높이> # 중공

# 축: x, y(기본), z
# 예시
/bp shape cylinder oak_log 5 20         # 수직 (Y축)
/bp shape cyl stone 5 30 x              # 수평 (X축)
/bp shape cyl stone 5 30 z h            # Z축 방향 중공
```

#### 피라미드 (Pyramid)
```bash
/bp shape pyramid <블록> <크기> [h]
/bp shape hpyramid <블록> <크기>          # 중공

# 예시
/bp shape pyramid sandstone 15
/bp shape pyramid quartz_block 20 h
```

#### 원뿔 (Cone)
```bash
/bp shape cone <블록> <반지름> <높이> [축] [h]
/bp shape hcone <블록> <반지름> <높이>    # 중공

# 축: x, y(기본), z
# 예시
/bp shape cone dirt 10 20               # 위쪽 (Y축)
/bp shape cone stone 8 15 x             # X축 방향
/bp shape cone stone 8 15 z h           # Z축 방향 중공
```

#### 토러스/도넛 (Torus)
```bash
/bp shape torus <블록> <주반경> <부반경> [h]

# 예시
/bp shape torus stone 20 5
/bp shape torus glass 15 3 h
```

#### 반구 (Dome)
```bash
/bp shape dome <블록> <반지름> [방향] [h]

# 방향: up(기본), down, north, south, east, west
# 예시
/bp shape dome stone 10                 # 위쪽 반구
/bp shape dome stone 10 down            # 아래쪽 반구 (그릇)
/bp shape dome glass 15 north h         # 북쪽 중공 반구
```

#### 원 (Circle)
```bash
/bp shape circle <블록> <반지름> [축] [h]

# 축: x(YZ평면), y(수평, 기본), z(XY평면)
# h: 테두리만 (hollow)
# 예시
/bp shape circle stone 10               # 수평 원 (바닥)
/bp shape circle stone 10 h             # 수평 원형 테두리
/bp shape circle stone 10 z             # 수직 원 (XY평면)
/bp shape circle glass 15 x h           # YZ평면 원형 테두리
```

#### 타원체 (Ellipsoid)
```bash
/bp shape ellipsoid <블록> <rx> <ry> <rz> [h]

# 예시
/bp shape ellipsoid stone 10 5 8
/bp shape ellipsoid glass 20 10 15 h
```

---

### 좌표와 영역 지정

- `/bp shape ...` 명령은 기본적으로 플레이어 위치를 기준으로 실행됩니다. 특정 좌표에 배치하려면 명령 끝에 `<x> <y> <z>`를 추가하세요.
  - 예: `/bp shape sphere stone 10 100 64 200`
- 편집 명령(`/bp edit set`, `replace`, `walls` 등)은 선택 영역이 필요합니다. `/bp sel wand`로 pos1/pos2를 지정한 뒤 실행하세요.
- 콘솔/커맨드 블럭에서 실행할 때도 동일하게 숫자 좌표를 명시하거나, 명령 전에 선택 영역을 만들어둬야 합니다.

---

### 클립보드

```bash
/bp clip copy              # 선택 영역 복사 (플레이어 위치가 origin)
/bp cut               # 선택 영역 잘라내기
/bp clip paste             # origin 기준 상대 위치에 붙여넣기
/bp clip paste <x> <y> <z> # 지정 좌표에 붙여넣기

/bp clip rotate <각도>      # 클립보드 회전 (90, 180, 270, -90)
/bp clip flip [방향]        # 클립보드 뒤집기
```

#### flip 방향 (WorldEdit 스타일)
```bash
/bp clip flip              # 플레이어가 바라보는 방향
/bp clip flip me           # 플레이어가 바라보는 방향

/bp clip flip north        # Z축 뒤집기 (north/south/n/s)
/bp clip flip south
/bp clip flip east         # X축 뒤집기 (east/west/e/w)
/bp clip flip west
/bp clip flip up           # Y축 뒤집기 (up/down/u/d)
/bp clip flip down
```

---

### 고급 생성 (Gen)

복잡한 생성 명령어들을 다룹니다.

#### 미로 (Maze)
```bash
/bp gen maze <벽블록> [방크기] [벽두께] [-a 알고리즘]

# 기본값: 방크기=5, 벽두께=1, 알고리즘=dfs
# 가능한 알고리즘: dfs, prim, kruskal, bsp, grow, div, eller
# 예시
/bp gen maze stone                      # 기본 설정으로 미로 생성
/bp gen maze oak_log 10 2               # 방크기 10, 벽두께 2
/bp gen maze stone 5 1 -a prim          # Prim 알고리즘 사용
/bp gen maze stone 8 2 -a eller         # Eller 알고리즘 사용
```

#### 높이맵 적용 (Heightmap)
```bash
/bp gen heightmap <파일> <블록패턴> [최대높이]

# 파일: 높이맵 이미지 파일 (PNG, JPG 등)
# 블록패턴: 사용할 블록 패턴
# 최대높이: 최대 높이 (기본값: 255)
# 예시
/bp gen heightmap mountain.png stone 100      # 최대 높이 100
/bp gen heightmap terrain.jpg dirt,grass 200
```

#### 레이어 적용 (Layers)
```bash
/bp gen layers <레이어정의>

# 레이어정의: y=start-end:block,y=start-end:block,...
# 예시
/bp gen layers y=0-10:stone,y=11-20:dirt,y=21-50:grass_block
```

#### 식으로 생성 (Generate)
```bash
/bp gen generate <블록패턴> <수학식>

# 블록패턴: 생성할 블록
# 수학식: x, y, z를 포함한 수학 표현식 (true/false 반환)
# 예시
/bp gen generate stone x^2+y^2+z^2<100          # 구
/bp gen generate glass x^2+y^2<50               # 원기둥
/bp gen generate dirt sqrt(x^2+y^2)<20          # 원
```

#### 바이옴 생성 (GenerateBiome)
```bash
/bp gen generatebiome <바이옴>

# 바이옴: Minecraft 바이옴 이름
# 예시
/bp gen generatebiome forest
/bp gen generatebiome desert
/bp gen generatebiome swamp
```

---

### 별칭 (Alias)

자주 쓰는 명령어를 짧은 이름으로 저장

```bash
/bp alias add <이름> "<명령어>"
/bp alias list
/bp alias remove <이름>
/bp alias clear
/bp alias reload

# 예시
/bp alias add stone10 "sphere stone 10"
/bp alias add wall "set stone_bricks"

# 매개변수 별칭
/bp alias add dome "hsphere glass {radius}"
/bp shape dome 20           # /bp shape hsphere glass 20 실행

# 다른 플레이어 별칭 사용 (이름이 중복될 때)
/bp myalias:PlayerName
```

**제한사항**: 기본 명령어 이름(set, sphere, undo 등)은 별칭으로 사용 불가

---

### 실행 취소 / 다시 실행

```bash
/bp history undo              # 마지막 작업 취소
/bp history undo <횟수>       # 여러 작업 취소
/bp history redo              # 다시 실행
/bp history redo <횟수>
```

---

### 플레이어 속도

```bash
/bp util speed               # 현재 이동 속도 표시
/bp util speed <배수>        # 걷기/비행 속도 설정 (0.1~10.0)
/bp util speed reset         # 기본 속도(1.0x)로 초기화

# 예시
/bp util speed 2             # 2배 빠르게
/bp util speed 0.5           # 절반 속도
```

---

### 작업 관리

```bash
/bp job status             # 작업 큐 상태
/bp job list               # 활성 작업 목록
/bp job pause [id|all]     # 작업 일시정지
/bp job resume [id|all]    # 작업 재개
/bp job stop [id|all]      # 작업 중지(변경 유지)
/bp job cancel [id|all]    # 작업 취소(변경 롤백)
/bp job priority <id> <1-10> # 우선순위 조정
```

---

### 성능

```bash
/bp perf              # 서버 성능 통계 (TPS, 메모리 등)
```

---

### 스레드 관리 (새로 추가)

`/bp threads [count]` 명령으로 서버에서 BuildPali가 사용하는 작업 스레드 풀 크기를 확인하거나 변경할 수 있습니다.

```bash
/bp threads           # 현재 할당된 스레드 수와 하드웨어 코어 수를 출력
/bp threads <count>   # 스레드 풀 크기를 1..hardware 범위로 조정
```

동작 요약:
- 인자를 주지 않으면 현재 ThreadManager의 스레드 수와 하드웨어 코어 수가 표시됩니다.
- 인자를 주면 입력값은 1 이상 하드웨어 코어 수 이하로 자동으로 클램프됩니다.
- 변경 시 기존 풀은 graceful shutdown 되며 새 크기의 풀로 교체됩니다. (로그에 변경 사항이 INFO 레벨로 기록됩니다.)

안전성 / 권장사항:
- 너무 작은 값(예: 1)으로 설정하면 대량 작업 처리 성능이 떨어질 수 있습니다.
- 너무 큰 값은 CPU 경쟁과 컨텍스트 스위칭 오버헤드를 유발할 수 있습니다.
- 기본값은 Math.max(1, availableProcessors() - 2)로 설정되어 일반적인 서버에 안전한 값을 제공합니다.

참고: `/bp transforms to schematic <name>` 형태의 "transform를 schematic 파일에 적용하여 저장" 기능은 현재 개발 중인 schematic I/O API 차이로 인해 임시로 제거되었습니다. 해당 항목은 자세한 변경 내역을 `docs/implementation/CHANGELOG_2025-12-30.md`에서 확인하세요.

---

## 패턴 문법

| 형식 | 예시 | 설명 |
|------|------|------|
| 단일 | `stone` | 돌 블록 |
| 네임스페이스 | `minecraft:stone` | 전체 ID |
| 모드 | `create:cogwheel` | 모드 블록 |
| 랜덤 | `stone,dirt,sand` | 균등 분포 |
| 가중치 | `50%stone,50%dirt` | 비율 지정 |

---

## 💡 팁

### 탭 자동완성
```bash
/bp shape sphere [TAB]              # 블록 목록
/bp shape sphere minecraft:oa[TAB]  # oak 관련 필터
```

### 이동 속도 권장값
- 기본: 1.0
- 빠르게: 2.0~3.0
- 매우 빠르게: 5.0~10.0
- 느리게: 0.5

### 중공(Hollow) 옵션
```bash
/bp shape sphere stone 10 h      # h 접미사
/bp shape sphere stone 10 hollow # hollow 키워드
/bp shape hsphere stone 10       # h 접두사 명령어
```

---

## ⚠️ 주의사항

1. `/bp edit set`은 선택 영역 필요 (`pos1`, `pos2`)
2. 도형은 플레이어 위치 기준이며, 필요하면 `<x> <y> <z>` 좌표를 명시
3. 큰 도형(반지름 50+)은 서버 렉 가능
4. WorldEdit과 **별개 모드** - `/bp`만 사용

---

## 🔧 문제 해결

| 오류 | 해결 |
|------|------|
| "No selection" | `/bp sel wand`로 영역 선택 |
| "Unknown block" | `/bp shape sphere [TAB]`으로 확인 |
| 별칭 안됨 | `/bp alias list`로 확인 |
| 비행 느림 | `/bp util speed 3` |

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

#### 지형 생성
```bash
/bp terrain generate <type> [radius] [seed]
```
- **type**: `perlin`, `simplex`, `flat`
- **radius**: 생성 반경 (기본값: 32, 최대: 128)
- **seed**: 노이즈 생성 시드 (기본값: 현재 시간)

---

### 네비게이션 명령어

#### 나침반 사용
- **왼쪽 클릭**: `/bp nav jumpto <x> <y> <z>`
- **오른쪽 클릭**: `/bp nav thru <x> <y> <z>`

---

### 매개변수 활용

#### 사용자 정의 매개변수
```bash
/bp args add <name> <value>
/bp edit set $<name>
```
- 예시:
  ```bash
  /bp args add blocks stone,dirt,grass_block
  /bp edit set $blocks
  ```
- 결과: `stone,dirt,grass_block`으로 치환

---

### 성능 자동 조정

#### 자동 모드 활성화
```bash
/bp util speed auto
```
- 서버 상태(TPS, 메모리)에 따라 속도를 자동으로 조정합니다.
