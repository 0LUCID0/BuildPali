# BuildPali 명령어 완전 레퍼런스

**최종 업데이트**: 2026-12-05  
**상태**: docs 완전 통합 (모든 명령어 최신 - object 및 ai 모듈 포함)

---

## 카테고리 구조
- 모든 명령은 `/bp <category> <subcommand>` 형식으로 호출됩니다.
- 주요 카테고리: `selection`, `edit`, `clip`, `shape`, `gen`, `tool` (브러시 포함), `object` (월드 객체화), `ai` (AI 어시스턴트/플래너), `schem`, `near`, `world`, `mask`, `nav`, `history`, `sys` (작업, 매크로, 별칭 포함).
- 모든 명령은 `/bp <category> ...` 구조를 따릅니다.

## 권한
- 각 카테고리에 권한 노드가 있습니다(`buildpali.edit`, `buildpali.sel` 등).
- LuckPerms 같은 권한 모드가 허용/거부하면 그 답을 따르고, 설정이 없으면 OP 레벨 2(일부 3)로 판단합니다.
- 권한 모드의 응답과 기본 OP 레벨의 우선순위, 노드 이름 바꾸기: [서버 관리 가이드](SERVER_ADMIN_GUIDE.md)

---

## 명령어 목록

### 도움말
```bash
/bp help                     # 카테고리 목록
/bp help <category>          # 카테고리 상세
/bp help <category> <cmd>    # 단일 명령어 도움말
/bp sys info                 # 버전, 메모리, 실행 중인 편집 작업
```

`/bp help`에서 분류 이름을 눌러 살펴보거나, `/bp help edit set`을 입력해 채우기 도움말을 바로 열 수 있습니다. `/bp help edit sett`처럼 오타가 나면 `edit`에서 열 수 있는 항목이 표시됩니다. 여기서 `set`을 누르면 채우기 사용법이 열립니다.

---

### 선택 영역

```bash
/bp tool give selection              # 선택 도구 받기
/bp selection wand off          # 선택 클릭 끄기 (도구 연결 보존)
/bp selection wand on           # 선택 클릭 켜기
/bp selection wand mode         # 현재 선택 모드 확인
/bp selection wand mode sphere  # 완드로 구형 선택
/bp tool bind selection         # 손에 든 아이템 종류에 선택 기능 연결
/bp tool bind command bp selection face  # 우클릭으로 조준한 면 선택
```

#### Wand 사용법
| 동작 | 결과 | 거리 |
|------|------|------|
| **왼쪽 클릭** | pos1 설정 | 블록 직접 클릭 |
| **오른쪽 클릭** | pos2 설정 | 블록 직접 클릭 |
| **Shift+왼쪽 클릭** | 멀리 있는 블록을 pos1으로 | `/bp tool range` 거리 (기본 256, 최대 1024) |
| **Shift+오른쪽 클릭** | 멀리 있는 블록을 pos2로 | `/bp tool range` 거리 (기본 256, 최대 1024) |

```bash
/bp selection pos1              # 현재 위치를 pos1으로
/bp selection pos2              # 현재 위치를 pos2로
/bp selection pos1 <x> <y> <z>  # 좌표로 pos1 지정

/bp selection pos1 ray             # 바라보는 블록을 pos1으로 (최대 256블록)
/bp selection pos2 ray             # 바라보는 블록을 pos2로 (최대 256블록)

/bp selection info              # 선택 영역 정보

# 도형 기반 선택
/bp selection sphere <radius> [at=x,y,z]                     # 구형 선택
/bp selection cylinder <radius> <height> [at=x,y,z]          # 원통형 선택
```

#### 영역 조작
```bash
/bp selection expand <량> [방향]    # 확장
/bp selection contract <량> [방향]  # 축소
/bp selection shift <량> [방향]     # 이동

# 방향: up, down, north, south, east, west, me (생략하거나 me면 바라보는 수평 방향: 동서남북 중 하나)
# 예시:
/bp selection expand 10 up         # 위로 10블록 확장
/bp selection shift 5              # 바라보는 방향으로 5블록 이동
```

완드로 먼 블록을 지정하거나 선택 범위를 조정하는 방법은 [선택 가이드](SELECTION_GUIDE.md)를 참고하세요.

---

### 영역 채우기

```bash
/bp edit set <패턴>

# 예시
/bp edit set stone                                  # 돌
/bp edit set oak_log,stone                          # 50% 혼합 (균등)
/bp edit set weight(3,stone),weight(3,dirt),weight(4,grass_block) # 가중치 패턴
```

---

### 편집 명령 (Edit - /bp edit)

선택 영역(Selection)을 대상으로 블록을 채우고, 교체하고, 이동/변형합니다.  
> **박스 인라인 오버라이드 지원:**  
> 대부분의 `/bp edit` 선택 편집 명령(`set`, `replace`, `walls`, `faces`, `center`, `line`, `hollow`, `smooth`, `naturalize`, `overlay`, `flora`, `green`, `snow`, `thaw`, `lay`, `fall`, `swap`, `move`, `stack`, `clone`, `rotate`, `flip`, `forest`, `snowsmooth`, `update`, `relight`, `regen`, `remap`, `deform`)은 `box=x1,y1,z1..x2,y2,z2` 옵션으로 현재 선택 영역을 바꾸지 않고 대상 박스를 즉석 지정할 수 있습니다. (커맨드 블록 및 매크로 최적화)

#### 1. 기본 채우기 / 교체
```bash
/bp edit set <패턴> [mask=...] [box=x1,y1,z1..x2,y2,z2]
/bp edit replace <대상> <교체> [mask=...] [box=...]
/bp edit set stone box=pos1..10,70,20            # 첫 번째 선택점부터 지정한 좌표까지
/bp edit replace <교체>                          # 공기가 아닌 블록 전부를 교체
/bp edit biome set <바이옴>                      # 선택 영역의 바이옴 설정
/bp edit overlay <패턴> [mask=...] [box=...]      # 노출된 표면 바로 위에 패턴 한 겹 덮기
/bp edit naturalize [mask=...] [box=...]          # 맨 위 1칸=잔디, 그 아래 2칸=흙 (나머지는 그대로)
/bp edit lay <패턴> [mask=...] [box=...]          # 영역 내 각 수직 기둥의 최상단 블록을 패턴으로 치환
/bp edit set air [mask=...] [box=...]                 # 선택 영역을 즉시 공기로 채우기 (//air)
```

#### 2. 구조 윤곽 및 중공
```bash
/bp edit walls <패턴> [mask=...] [box=...]  # 4면 수직 벽면만 채우기
/bp edit faces <패턴> [mask=...] [box=...]  # 상하/좌우/앞뒤 6면 모두 감싸기 (we_compat: outline)
/bp edit center <패턴> [mask=...] [box=...] # 선택 영역의 기하학적 중심점 블록 배치
/bp edit line <패턴> [mask=...] [box=...]   # pos1에서 pos2로 이어지는 직선(Bresenham) 긋기
/bp edit hollow [두께] [mask=...] [box=...] # 속 비우기 (두께: 1~10, 기본값: 1)
```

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

#### 4. 회전 및 반전 (In-place Transform)
```bash
/bp edit rotate <각도> [x|y|z] [box=...]         # 선택 영역 중심 기준 제자리 회전 (-360~360도, 기본 y)
/bp edit flip [방향|me] [box=...]                # 선택 영역 중심 기준 제자리 반전 (생략·me면 시선 방향, 또는 x/y/z/방위)
```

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

#### 6. 월드 상태 및 물리 갱신
```bash
/bp edit fall [box=...]                           # 허공에 떠 있는 모래/자갈 등 중력 블록 낙하 처리
/bp edit update [shapes|physics] [box=...]       # 블록 연결 상태(펜스/유리판) 또는 물리 갱신 (`we_compat`: fixblocks)
/bp edit relight [box=...]                          # 선택 영역 블록 광원을 재계산함 (최대 maxSelectionVolume 제한)
/bp edit regen [box=...]                          # 선택 영역을 월드 시드 기반 순수 원형으로 지형 재생성
```

#### 7. 변형 및 교환 (Deform / Swap / Remap)
```bash
/bp edit swap <블록1> <블록2>                     # 두 블록 종류를 서로 1:1 맞교환
/bp edit remap material oak spruce [box=...]    # 참나무 계열을 가문비나무 계열로
/bp edit remap material cobblestone stone_bricks # 조약돌·계단·담장을 석재 벽돌 계열의 같은 형태로
/bp edit remap form slab full [box=...]         # 각 반 블록을 같은 재질의 온전한 블록으로
/bp edit remap form slab stairs [box=...]       # 재질별로 반 블록을 같은 계열의 계단으로
/bp edit deform <수학식> [raw=true] [origin=true|-o] [mask=...] [box=...] # 3차원 수식 기반 형상 필터링/절삭
# 예: /bp edit deform "y+=sin(x/5)*3"            # 사인파 지형 왜곡
# 예: /bp edit deform "x^2+y^2+z^2 < 200"        # 구형 절삭
# 예: /bp edit deform "y-=2" raw=true            # 정규화 없는 원좌표 변형 (origin=true/-o는 원점 기준)
```

#### 레이어 적용 (Layers) — 선택 영역 필요
```bash
/bp edit layers <Y범위> <패턴> [Y범위 패턴 ...] [mask=...] [box=...]

# 시작Y..끝Y 다음에 패턴을 씁니다. 두 끝을 포함하며 선택 영역 또는 box= 안에서 적용합니다.
# 예시
/bp edit layers -64..-1 minecraft:deepslate 0..10 minecraft:stone
/bp edit layers 0..10 stone 11..20 dirt 21..50 grass_block
/bp edit layers 0..5 bedrock 6..30 stone 31..60 dirt 61..64 grass_block
```

#### 노이즈 지형 (Noise) — 선택 영역 필요
```bash
/bp edit noise <타입> [스케일] [seed=<정수>] [rng=java|splitmix64] [at=x,y,z]

# 타입: perlin, simplex, value, ridged, billow, voronoi (= cellular, worley)
# rng는 필드 시드를 생성하는 방식(기본 java). seed 생략 시 사용한 값을 채팅에 표시
# at=은 노이즈의 X/Z 원점. 같은 초기 지형·선택·설정으로 같은 결과를 재현
/bp edit noise simplex 0.75 seed=-42 rng=splitmix64
# 스케일: 0.01~100 (높을수록 거친 지형, 기본=1.0)
# 예시
/bp edit noise perlin 1.0                # 부드러운 Perlin 지형
/bp edit noise ridged 2.0               # 능선 지형
/bp edit noise voronoi 0.5              # 셀룰러/크랙 패턴
/bp edit noise billow 1.5               # 구름 모양 지형
```

#### 수식 기반 생성 (Generate) — 선택 영역 필요
```bash
/bp edit generate <블록패턴> <수학식> [mask=...] [box=...]

# 수학식: x, y, z는 선택 영역 중심에서 잰 상대 좌표 (공백 포함 시 따옴표로 묶기). 식이 참인 위치에 블록 배치
# 예시
/bp edit generate stone x^2+y^2+z^2<100          # 구
/bp edit generate glass x^2+y^2<50               # 원기둥
/bp edit generate dirt sqrt(x^2+z^2)<20          # 원
/bp edit generate stone abs(x)+abs(z)<10         # 다이아몬드
/bp edit generate stone "y < sin(x/5)*5"         # 사인파 경계
# sin, cos, tan과 그 역함수는 라디안. 도는 deg(30), 라디안임을 밝히려면 rad(0.5)
/bp edit generate stone "y < tan(deg(30))*x"     # 30도 경사면
```

#### 식에서 쓰는 노이즈·월드 함수
```bash
# 노이즈(식을 받는 곳 어디서나): simplex(x,y,z) perlin(x,y,z) ridged(x,y,z) voronoi(x,y,z)
#   값은 0~1, 같은 점이면 늘 같은 값. 나눠서 크기를 정함(x/12 → 12칸 크기 무늬)
/bp edit generate stone "simplex(x/12,y/12,z/12) > 0.5"

# 월드 읽기: is('마스크', dx, dy, dz)
#   지금 정하는 블록에서 (dx, dy, dz)만큼 떨어진 블록이 마스크에 맞으면 1, 아니면 0. 오프셋을 빼면 그 블록 자신
#   따옴표 안은 마스크 문법 그대로(블록, 상태 [age=7], 태그, existing(), surface() ...)
#   마스크(=...), GUI 스크립트 브러시, edit generate에서만 됨. edit deform과 sys calc는 거절
/bp mask set =is('grass_block',0,-1,0) && is('air')                        # 잔디 바로 위 빈칸만
/bp edit generate oak_leaves "is('air') && is('existing()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"
```

스크립트 브러시는 한 번 칠할 때 놓을 칸을 모두 먼저 정하고 나서 놓습니다. 그래서 `is()`는 칠하기 전의 월드를 읽고, 같은 획에서 방금 놓은 블록은 보지 않습니다.

#### 광석 (Ore, Ores) — 선택 영역 필요
```bash
/bp edit ore <패턴> <크기> [개수] [mask=...] [box=...]

# 크기: 광맥 지름 (1~64)
# 개수: 생성할 광맥 수 (1~256, 기본=1)
# 고체 블록 속에만 놓고, 패턴은 섞임·가중치를 받음
/bp edit ore diamond_ore 6 10                  # 지름 6의 다이아 광맥 10개
/bp edit ore weight(3,iron_ore),copper_ore 8 20

/bp edit ores [ground=<마스크>] [mask=...] [box=...]
# 오버월드 광석 여덟 가지를 높이대별 분포대로 넣음
# ground=: 광맥이 자라는 블록 (기본 stone|deepslate|tuff|granite|diorite|andesite)
# mask=: 바꿔도 되는 곳 (모든 편집 명령과 같은 뜻)
/bp edit ores
/bp edit ores ground=stone|dirt
```

#### 동굴 (Caves) — 선택 영역 필요
```bash
/bp edit caves [밀도] [seed=<정수>] [mask=...] [box=...]

# 밀도: 0.1(조금)~1.0(많이), 기본=0.5
# seed=: 같은 시드와 밀도면 같은 동굴. 생략하면 무작위로 고르고 결과 메시지에 적음
/bp edit caves                         # 기본 밀도 (0.5)
/bp edit caves 0.3                     # 적은 동굴
/bp edit caves 0.8 seed=42             # 많은 동굴, 다시 만들 수 있게
```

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

#### 통계 (유틸리티)
```bash
/bp selection count <블록>                 # 선택 영역 내 특정 블록/패턴 수
/bp selection distr [-d|-c]                # 블록 종류별 분포 통계 (-d: 블록 상태 포함, -c: 클립보드)
/bp sys searchitem <검색어> [페이지]  # 블록/아이템 ID·이름 검색

# 예시
/bp selection count stone                  # stone 블록 수
/bp selection distr                        # 선택 영역 블록 분포
/bp selection distr -d                     # 블록 상태 포함 분포
/bp sys searchitem stone             # stone 포함 블록/아이템 검색
/bp sys searchitem stone 2           # 검색 결과 2페이지
```

---

### 도형 생성

- 첫 인자는 도형의 각 칸에 놓을 패턴입니다. `stone`은 한 블록으로 채우고, `stone,dirt`는 칸마다 둘 중 하나를 고릅니다.
- 도형은 배치 위치에 생깁니다. 기본은 플레이어 위치이고 `/bp sys placement`로 바꿀 수 있습니다.
- 끝에 `-h` 또는 `hollow=true`를 붙이면 속이 빈 도형이 됩니다.
- 모든 도형은 `at=x,y,z` 옵션을 붙이면 그 위치에 놓입니다.
- 모든 도형은 `dir=`로 윗면이 향할 방향을 고릅니다: `up`(기본), `down`, `north`, `south`, `east`, `west`, `me`(바라보는 방향). 원기둥·원뿔·피라미드·반구는 그쪽으로 자라고, 원과 토러스는 그 방향을 법선으로 눕거나 섭니다. `at=` 자리를 중심으로 돌립니다.
- 모든 도형은 `scale=`로 늘이거나 줄입니다. 숫자 하나(`scale=2`)면 세 축 모두, `scale=x,y,z`면 축마다(각 0.1~8)입니다. 축은 도형 자신의 축이라 `y`는 늘 도형의 높이 쪽이고, 늘인 뒤에 `dir=`로 돌립니다. 속 빈 도형을 늘여도 빈틈이 생기지 않습니다(껍질도 같이 두꺼워짐).

| 도형 | 명령 | 범위 | 빈 도형 |
|---|---|---|---|
| 구 | `/bp shape sphere <패턴> <반지름>` | 반지름 0.1~1000 | 속 빔 |
| 원기둥 | `/bp shape cylinder <패턴> <반지름> <높이>` (`cyl`) | 반지름 0.1~1000, 높이 1~1000 | 속 빔 |
| 원뿔 | `/bp shape cone <패턴> <반지름> <높이>` | 반지름 0.1~1000, 높이 1~1000 | 속 빔 |
| 피라미드 | `/bp shape pyramid <패턴> <밑변> [height=<높이>]` | 1~500 (높이 생략 시 밑변과 같음) | 속 빔 |
| 토러스 | `/bp shape torus <패턴> <주반경> <부반경>` | 1~500, 0.1~100 | 속 빔 |
| 반구 | `/bp shape dome <패턴> <반지름>` | 0.1~1000 | 속 빔 |
| 원 | `/bp shape circle <패턴> <반지름> [축]` | 0.1~1000 | 테두리 |
| 타원체 | `/bp shape ellipsoid <패턴> <rx> <ry> <rz>` | 각 0.1~500 | 속 빔 |
| 직육면체 | `/bp shape cuboid <패턴> <너비> <높이> <깊이>` | 각 1~256 | 속 빔 |

```bash
/bp shape sphere stone 10
/bp shape sphere stone,dirt 10             # 각 위치에 돌 또는 흙 배치
/bp shape sphere glass 15 -h               # 속이 빈 유리 구 (= hollow=true)
/bp shape sphere stone 10 at=100,64,200    # 좌표 지정
/bp shape sphere stone 10 at=pos2          # 현재 두 번째 선택점을 중심으로 생성
/bp shape cylinder oak_log 5 20
/bp shape cone dirt 10 20 -h
/bp shape torus stone 20 5
/bp shape circle stone 10 dir=north        # 북쪽을 보고 선 원 (예전 표기: circle stone 10 z)
/bp shape cuboid stone 10 20 15 hollow=true
/bp shape cylinder oak_log 2 12 dir=east   # 동쪽으로 누운 통나무 기둥
/bp shape cone stone 6 10 dir=down         # 꼭짓점이 아래를 향한 원뿔
/bp shape dome glass 8 dir=me -h           # 볼록한 쪽이 바라보는 방향을 향한 유리 반구
/bp shape pyramid sandstone 21 height=6    # 납작한 피라미드
/bp shape sphere stone 6 scale=1,2,1       # 세로로 두 배 긴 구
/bp shape torus stone 10 2 dir=south scale=1,1,0.5   # 남쪽을 보고 서고 위아래로 납작한 고리
```

- 블록 자리에는 패턴(`stone,glass`, `weight(3,stone),dirt`, `$변수`)을 쓸 수 있습니다.

### 좌표와 영역 지정

| 하려는 일 | 입력 예시 |
|---|---|
| 선택 영역의 첫 점을 직접 지정 | `/bp selection pos1 100 64 200` |
| 구의 중심을 기본 배치 위치에서 다른 곳으로 변경 | `/bp shape sphere stone 10 at=100,64,200` |
| 현재 선택을 유지하고 지정한 박스만 채우기 | `/bp edit set stone box=100,64,200..105,70,205` |
| 함수식에서 한 지점을 중심으로 반경 5 안쪽만 채우기 | `/bp edit set if(within(position(100,64,200),5),stone)` |

`at=`를 생략하면 도형은 기본 배치 위치에 놓입니다. `box=`를 생략하면 선택 편집은 현재 선택 영역을 사용합니다. 완드로 영역을 지정하려면 `/bp tool give selection`으로 완드를 받은 뒤 두 모서리를 왼쪽·오른쪽 클릭하세요. 콘솔이나 커맨드 블록에서는 해당 명령이 지원하는 좌표 옵션으로 위치나 범위를 지정할 수 있습니다.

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

#### 2. 붙여넣기 (Paste) 및 고급 플래그
```bash
/bp clip paste                     # 클립보드의 가장 작은 모서리를 플레이어가 선 블록에 맞춰 붙여넣기
/bp clip paste -a                  # [-a] 클립보드의 공기 칸은 건너뜀 (기존 블록 보존)
/bp clip paste -o                  # [-o] 복사한 원래 위치(origin)에 붙여넣기
/bp clip paste -s                  # [-s] 붙여넣은 영역으로 선택(pos1/pos2) 이동
```

`-a`(`skipair=true`), `-o`(`origin=true`), `-s`(`moveselection=true`) 플래그와 묶음 표기(`-os`, `-a -o`)를 지원합니다. 자세한 것은 [클립보드 가이드](CLIPBOARD_GUIDE.md).

기본 붙여넣기의 기준점과 공기 칸 처리는 [클립보드 가이드](CLIPBOARD_GUIDE.md)에서 확인합니다.

#### 3. 클립보드 변형 및 관리 (Transform & Manage)
```bash
/bp clip rotate <각도> [축]        # 클립보드를 지정 축(x/y/z, 기본 y)으로 회전 (-360~360도)
/bp clip flip [방향]               # 클립보드 반전 (생략·me면 플레이어 시선 방향 반전)
/bp clip info                      # 클립보드 블록 수
/bp clip clear                     # 클립보드 메모리 비우기
/bp clip share <플레이어>          # 다른 플레이어에게 활성 클립보드 복사 공유
```

#### 4. flip 방향 옵션
| 방향 인수 | 설명 |
| :--- | :--- |
| `z`, `north`, `south` | 남북 뒤집기 |
| `y`, `up`, `down` | 상하 뒤집기 |
| `x`, `east`, `west` | 동서 뒤집기 |
| `me` 또는 생략 | 플레이어 시선 방향(위/아래 45도 이상이면 상하, 수평이면 바라보는 동서남북) |

#### 5. 이름 기반 슬롯 관리
```bash
/bp clip save <이름>               # 현재 클립보드를 이름 슬롯에 저장
/bp clip load <이름>               # 저장된 슬롯을 활성 클립보드로 불러오기
/bp clip list                      # 저장된 슬롯 목록 및 용량 확인
/bp clip delete <이름>             # 슬롯 삭제
```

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

> 선택 영역(pos1/pos2)을 먼저 설정해야 합니다. 원기둥·타원체·다각형 선택이면 미로가 그 모양을 따릅니다(방과 둘레 벽이 통째로 들어가는 칸만 씀). 벽 높이는 선택 영역 높이입니다.
> 마스크가 켜져 있으면 상자·선택 모양 미로는 마스크가 허락한 곳에 맞춰 만들어집니다(벽에 틈이 생기지 않음). 원형·반원·사분원은 선택 모양이나 마스크가 자른 방을 빼고, 남은 방 중 가장 큰 덩어리로 만듭니다. 빠진 방과 맞닿은 곳에는 벽이 남아 틈이 생기지 않습니다. 남는 방이 둘보다 적거나 바깥 둘레에 방이 하나도 없으면 거절합니다.
> div·eller는 꽉 찬 상자에서만 쓸 수 있습니다. 원형 미로나 잘린 선택 모양에서는 dfs로 만들고, 결과 메시지에 그렇게 적습니다. 원형 미로에 사다리를 고르면 벽이 휘어 있어 비계를 씁니다(이것도 메시지에 나옴).
> GUI에서는 왼쪽 도구 줄의 **미로** 도구(배치 묶음)를 쓰면 됩니다. 설정은 도구 칸에 있고, 선택 영역 위에 미리보기가 보이며, 월드를 클릭하면 만들어집니다. 미리보기는 서버와 같은 계산으로 미로를 미리 보여 줍니다. 켜면 시드가 정해져서, 그대로 생성하면 미리보기와 같은 미로가 됩니다. 선택 모양(원기둥 등)은 미리보기에 반영되지만, 마스크는 반영되지 않습니다. 기본 설정 아래 네 묶음(층 / 알고리즘·문·순환 길 / 입구·목표·정답 길 / 시드·미리보기)은 눌러서 펼칩니다.
> 미로마다 모든 방이 정확히 한 길로 이어집니다(여러 층이면 층을 오가는 길까지 포함).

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

#### 나무 생성 (Tree)
```bash
/bp gen tree <타입> [at=x,y,z] [salt=<시드>]

# 타입: oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea
# big_oak, mega_spruce, mega_jungle
# 예시
/bp gen tree oak
/bp gen tree mega_spruce at=100,64,200 # 좌표 지정
```

#### 바이옴 설정 (GenerateBiome)
```bash
/bp gen generatebiome <바이옴> [at=x,y,z] [radius=<0~64>] # 선택 영역의 바이옴을 바꿈. 좌표/반경을 주면 그 점 주변(반경 0~64)

# 예시
/bp gen generatebiome forest
/bp gen generatebiome desert
/bp gen generatebiome swamp
```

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

**제한사항**: 기본 명령어 이름(set, sphere, undo 등)은 별칭으로 사용 불가

---

### 실행 취소 / 다시 실행

```bash
/bp history undo                     # 마지막 작업 취소 (선택 영역 변경이든 블록 편집이든)
/bp history selection undo           # 마지막 선택 영역 변경 취소
/bp history selection redo           # 취소한 선택 영역 변경 다시 실행
/bp history undo <종류> [횟수]       # 종류: auto, block, sel, all / 횟수 1~1000 (예: undo block 3)
/bp history redo                     # 다시 실행
/bp history redo <종류> [횟수]
```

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

---

### 성능

```bash
/bp sys info          # 버전, Java, 메모리, 실행 중인 편집 작업
/bp sys threads       # 스레드 수, 편집 작업 스레드 수, 내 대기열
/bp sys report        # 진단 보고서를 파일로 저장
```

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

---

### 사용자 정의 함수

게임 설정 폴더의 `config/buildpali/functions.json`에 정의 목록을 저장하세요. 다음 함수는 마스크가 참인 칸에 지정한 패턴을 놓고, 거짓인 칸은 기본값으로 유지합니다.

```json
[
  {
    "name": "paint_if",
    "type": "pattern",
    "parameters": [
      {"name": "where", "type": "mask"},
      {"name": "paint", "type": "pattern"},
      {"name": "otherwise", "type": "pattern", "fallback": "existing()"}
    ],
    "body": "if($where,$paint,$otherwise)"
  }
]
```

`/bp sys reload` 후 `/bp edit set paint_if(stone,dirt)`를 실행하세요. 세 번째 인자까지 준 `paint_if(stone,dirt,sand)`는 나머지 칸에 모래를 놓습니다. 마스크를 반환하려면 `type`을 `mask`로 정하고, 예를 들어 두 마스크 인자에 대한 본문을 `$a|$b`로 씁니다. 필수 인자를 앞에 두고 기본값은 `fallback`으로 지정합니다. 한 이름에는 한 정의만 등록할 수 있습니다.

인자와 반환값에는 같은 다섯 타입을 씁니다.

| 타입 | 값의 예 | 사용할 자리 |
|------|---------|-------------|
| `mask` | `stone\|dirt` | `if`의 조건, 편집 대상 필터 |
| `pattern` | `stone,dirt` | 놓을 블록, 브러시 패턴 |
| `number` | `2.5`, `length(offset(3,4,0))` | 가중치, 반경, 크기 |
| `position` | `position(10,64,20)` | 월드의 절대 블록 좌표 |
| `offset` | `offset(0,1,0)` | 기준점에서의 이동량 |

좌표 성분은 정수입니다. `translate(위치,오프셋)`은 이동한 위치, `difference(끝위치,시작위치)`는 시작에서 끝까지의 오프셋을 반환합니다. `distance(위치,위치)`와 `length(오프셋)`은 블록 단위의 직선 거리를 반환합니다.

숫자·오프셋 식에서는 다음 연산을 쓸 수 있습니다. 곱셈과 나눗셈이 덧셈과 뺄셈보다 먼저 계산되고, 같은 우선순위에서는 왼쪽부터 계산합니다. 괄호로 순서를 바꿀 수 있습니다.

| 입력 타입 | 연산 예 | 반환 타입 |
|------|---------|------|
| 숫자 | `($radius + 2) * 3 / 2`, `-$radius` | `number` |
| 오프셋 두 개 | `$a + $b`, `$a - $b` | `offset` |
| 오프셋과 정수 | `-$step`, `$step * 3`, `3 * $step` | `offset` |
| 위치 또는 오프셋 | `x($point)`, `y($step)`, `z($point)` | `number` |

예를 들어 숫자 함수 본문에 `y($top)-y($bottom)`을 쓰면 두 위치의 높이 차를 구합니다. 위치를 이동할 때는 `translate($origin,$step*2)`를 씁니다. 오프셋 성분은 정수이므로 소수 배율과 범위를 넘는 결과는 거절합니다. 마스크의 `^`는 XOR, 패턴 목록의 `,`는 혼합으로 유지합니다.

예를 들어 아래 정의를 목록에 추가한 뒤 `/bp edit set if(zone(position(10,64,20)),gold_block)`을 실행하면, 선택 영역 중 중심에서 5블록 이내인 칸만 금 블록으로 바뀝니다. 중심과 반경은 호출할 때 정하고 `within`은 각 칸의 좌표에서 판정합니다.

```json
{
  "name": "zone",
  "type": "mask",
  "parameters": [
    {"name": "center", "type": "position"},
    {"name": "radius", "type": "number", "fallback": "length(offset(3,4,0))"}
  ],
  "body": "within($center,$radius)"
}
```

`offset(이동량,패턴)`과 `offset(이동량,마스크)`에는 오프셋을 반환하는 사용자 함수도 넣을 수 있습니다. 기존 `offset(x,y,z,대상)`도 지원합니다.

멀티플레이 명령은 서버의 정의를 사용합니다. 클라이언트가 직접 해석하는 미리보기에도 쓰려면 같은 파일을 클라이언트 설정에 넣고 재시작하세요.

## 팁

### 탭 자동완성
```bash
/bp shape sphere [TAB]              # 패턴 인자 자동 완성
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

### 선택
```bash
/bp selection fuzzy [max]                        # 연결된 같은 블록 전부 선택
/bp selection sphere <r> [at=x,y,z]               # 구형 선택
/bp selection cylinder <r> <h> [at=x,y,z]        # 원통형 선택
/bp selection ellipsoid <rx> <ry> <rz> [at=x,y,z] # 타원체 선택 (새)
/bp selection grow [amount]                     # 인접 블록으로 확장 (새)
/bp selection region save [이름]                # 현재 선택 영역을 이름 붙여 저장
/bp selection region list|delete|clear [이름]   # 저장한 영역 목록·삭제·비우기
/bp selection union                             # 현재 + 저장 영역 합집합 (새)
/bp selection intersect                         # 교집합 (새)
/bp selection subtract                          # 차집합 (새)
/bp selection expandvert                        # 전체 높이로 확장
```

### 유틸리티 (위치/분석/도구)
```bash
/bp near drain <radius> [at=x,y,z]              # 물/용암 제거 (반경 1~256)
/bp near fixwater <radius> [at=x,y,z]           # 물 근원 블록 복원
/bp near fixlava <radius> [at=x,y,z]            # 용암 근원 블록 복원
/bp near removeabove <size> [height] [at=x,y,z] # 위쪽 블록 제거 (size 1~256, height 1~384, 기본 256)
/bp near removebelow <size> [height] [at=x,y,z] # 아래쪽 블록 제거
/bp near remove block <block> <size> [at=x,y,z]   # 주변 특정 블록 제거
/bp near replace <size> <from> <to> [at=x,y,z] # 주변 블록 치환
/bp near replace 5 existing() stone          # 반경 5 안에서 공기가 아닌 블록만 돌로 치환
/bp near fill <pattern> <r> [depth] [at=x,y,z] # 구멍 채우기
/bp near fillr <pattern> <r> [at=x,y,z]           # 반경 구멍 재귀 채우기
/bp near extinguish [radius] [at=x,y,z]          # 불 끄기 (ex, 반경 1~200, 기본 40)
/bp near flora [반경] [밀도] [at=x,y,z]          # 주변 식물 뿌리기
/bp near forest <종류> <반경> [밀도] [at=x,y,z]  # 주변 나무 심기
/bp near pumpkins [반경] [밀도] [at=x,y,z]       # 주변 호박 밭 생성
/bp edit fall                                   # 중력 시뮬레이션 (선택 영역)
/bp near butcher [radius] [-r] [at=x,y,z]       # 적대적 몹 제거 (반경 생략·0 이하는 128, -r은 갑옷 거치대까지)
/bp near remove entity <type> <radius> [at=x,y,z]       # 지정 엔티티 종류 제거
/bp world relight                           # 현재 차원에서 이미 로드된 청크의 빛 다시 계산
/bp world chunkinfo                             # 서 있는 청크의 좌표와 리전 파일
/bp world biome info                            # 현재 위치의 바이옴 확인
/bp world biome list [page]                     # 등록된 바이옴 목록
/bp selection distr -d                                # 블록 상태까지 세부 분포 (새)
# 블록 엔티티 NBT 보기/편집: 편집기의 NBT 패널
```

### 스냅샷
```bash
/bp history snapshot save [name]           # 선택 영역 스냅샷 저장 (이름 생략 시 default)
/bp history snapshot restore [name]        # 스냅샷 복원
/bp history snapshot list                  # 목록
/bp history snapshot delete <name>         # 삭제
/bp history snapshot select <index>        # 목록 번호로 복원할 스냅샷 고르기
/bp history snapshot use <name>            # 이름으로 복원할 스냅샷 고르기
/bp history snapshot before|after <time>   # 지정한 시각 전후의 스냅샷 고르기
```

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

- 저장 형식은 바닐라 구조물 파일(`.nbt`)입니다. 구조물 블록과 `/place template`도 이 파일을 읽습니다.
- 구·원기둥·올가미로 복사하면 그 모양 안의 칸만 저장되어, 붙여 넣을 때 모양 밖은 그대로 남습니다. `.schem`은 상자 하나를 채우는 형식이라 빈칸이 공기로 저장됩니다.
- 2026-10 이전의 `.bpschem` 파일과 `bpschem1:` 공유 코드는 더 이상 열리지 않습니다.

### Curve / Gen
```bash
/bp gen curve waypoint [x y z]           # 웨이포인트 추가
/bp gen curve run <pattern> [t] [thick]  # 곡선 생성
/bp gen maze stone 3 1 -a prim -s circle   # 미로 (7 알고리즘, 4 모양, 입구·층 옵션)
```

> **스크립팅 대신 매크로**: `/bp sys macro record <이름>` → 실행 → `/bp sys macro stop`  
> 재생: `/bp sys macro play <이름>` | 목록: `/bp sys macro list`

---

## 문제 해결

| 오류 | 해결 |
|------|------|
| "No selection" | `/bp tool give selection`으로 완드를 받은 뒤 두 모서리를 클릭 |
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

#### 지형 생성
```bash
/bp terrain generate <type> [radius] [seed] [at=x,y,z]
```
- **type**: `perlin`, `simplex`, `flat`
- **radius**: 생성 반경 (기본값: 32, 최대: 128)
- **seed**: 노이즈 생성 시드 (기본값: 현재 시간)
- **at=x,y,z**: 생성 중심 좌표 (생략 시 플레이어 위치)

---

### 네비게이션 명령어

#### 나침반 사용
- **왼쪽 클릭**: `/bp nav jumpto <x> <y> <z>`
- **오른쪽 클릭**: `/bp nav thru <x> <y> <z>`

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

---

### 성능 및 부작용 제어

#### 고속 모드 및 부작용 설정
```bash
/bp sys fast [on|off]                # 고속 배치 모드 토글/설정
/bp sys perf [effect] [state]        # 조명/이웃 갱신 등 배치 부작용 제어
```
- 대규모 편집 시 불필요한 블록 갱신/조명 계산을 줄여 처리 속도를 높입니다.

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

#### 4. AI 전용 히스토리
```bash
/bp ai history list                    # AI 생성 작업 기록 조회
/bp ai history undo [count]            # AI 작업만 선택적 되돌리기 (1~50회)
/bp ai history redo [count]            # AI 작업 다시 실행 (1~50회)
/bp ai history clear                   # AI 히스토리 비우기
```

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

#### 6. 건축 분석 및 품질 평가
```bash
/bp ai evaluate [scores]               # 선택 영역 건축물 품질 평가 감사
/bp ai colorvariance                   # 블록 색상 대비 및 분산도 분석
/bp ai analyzetree                     # 구조물/나무 프랙탈 분석
/bp ai strategy status                 # 전략별 성능 및 성공률 모니터링
```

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

[상세 동작 명세](../../spec/USER_OPERATIONS.md#명령어-동작-명세)
