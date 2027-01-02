# BuildPali 명령 안내 (사용법과 예시)

---

## 카테고리 구조
- 모든 명령은 `/bp <category> <subcommand>` 형식으로 호출됩니다.
- 주요 분류는 `selection`, `edit`, `clipboard`, `generate`, `tool`, `object`, `entity`, `schematic`, `near`, `world`, `mask`, `navigate`, `history`, `query`, `custom`, `run`, `system`입니다. 별칭·변수·매크로는 `custom`에서 관리합니다. 선택 모듈 `ai`는 준비 중입니다.
- 모든 명령은 `/bp <category> ...` 구조를 따릅니다.

## 권한
- 각 카테고리에 권한 노드가 있습니다(`buildpali.edit`, `buildpali.selection` 등).
- LuckPerms 같은 권한 모드가 허용/거부하면 그 답을 따르고, 설정이 없으면 OP 레벨 2(일부 3)로 판단합니다.
- 권한 모드의 응답과 기본 OP 레벨의 우선순위, 노드 이름 바꾸기: [서버 관리 가이드](SERVER_ADMIN_GUIDE.md)

---

## 명령어 목록

모든 명령 경로와 한 줄 설명은 서버의 실제 명령 트리와 게임 안 도움말에서 만든 [명령 참조](../../spec/COMMANDS.md)에 있습니다. 이 문서는 범주별 사용법과 예시를 다룹니다.

### 도움말
```bash
/bp help                     # 카테고리 목록
/bp help <category>          # 카테고리 상세
/bp help <category> <cmd>    # 단일 명령어 도움말
/bp system info                 # 버전, 메모리, 실행 중인 편집 작업
```

`/bp help`에서 분류 이름을 눌러 살펴보거나, `/bp help edit set`을 입력해 채우기 도움말을 바로 열 수 있습니다. `/bp help edit sett`처럼 오타가 나면 `edit`에서 열 수 있는 항목이 표시됩니다. 여기서 `set`을 누르면 채우기 사용법이 열립니다.

---

### 선택 영역

선택 도구(`/bp tool give selection`)로 두 모서리를 클릭하거나 `/bp selection pos1`·`pos2`로 정하고, `expand`·`contract`·`shift`로 조정합니다. 완드 단축키, 도형·올가미 선택, 저장한 영역과 합치기는 [선택 가이드](SELECTION_GUIDE.md)에 있습니다.

```bash
/bp tool give selection            # 선택 도구 받기
/bp selection expand 10 up         # 위로 10블록 확장
/bp selection shift 5              # 바라보는 방향으로 5블록 이동
```

---

### 영역 채우기

```bash
/bp edit set <패턴>

# 예시
/bp edit set stone                                  # 돌
/bp edit set oak_log,stone                          # 50% 혼합 (균등)
/bp edit set weight(3,stone),weight(3,dirt),weight(4,grass_block) # 가중치 패턴
/bp edit set stone,dirt,gold_block seed=42           # 같은 seed면 같은 무늬를 다시 만듦
```

섞기 목록·`weight`·`scatter`·`spread`처럼 무작위로 고르는 패턴은 칸의 위치와 명령의 시드로 고릅니다. `seed=<정수>`를 주면 같은 영역에 같은 무늬가 다시 나오고, 생략하면 명령마다 새 시드를 써서 이어서 실행한 두 명령도 무늬가 다릅니다. 이때 쓴 시드가 결과 메시지 끝에 `seed=수`로 나오니, 마음에 든 무늬는 그 값을 붙여 다시 만드세요. `seed=`는 편집 명령(`mask=`를 받는 명령)과 도형 명령에서 받습니다.

---

### 편집 명령 (Edit - /bp edit)

선택 영역(Selection)을 대상으로 블록을 채우고, 교체하고, 이동/변형합니다.  
> **박스 인라인 오버라이드 지원:**  
> 대부분의 `/bp edit` 선택 편집 명령(`set`, `replace`, `walls`, `faces`, `center`, `line`, `hollow`, `smooth`, `naturalize`, `overlay`, `flora`, `green`, `snow`, `thaw`, `fall`, `swap`, `move`, `stack`, `clone`, `rotate`, `flip`, `forest`, `snowsmooth`, `update`, `light relight`, `regenerate`, `remap`, `deform`)은 `box=x1,y1,z1..x2,y2,z2` 옵션으로 현재 선택 영역을 바꾸지 않고 대상 박스를 즉석 지정할 수 있습니다. (커맨드 블록 및 매크로 최적화)

#### 1. 기본 채우기 / 교체
```bash
/bp edit set <패턴> [mask=...] [box=x1,y1,z1..x2,y2,z2 또는 at=x,y,z]   # at=은 그 한 칸만
/bp edit replace <대상> <교체> [mask=...] [box=...]
/bp edit set stone box=pos1..10,70,20            # 첫 번째 선택점부터 지정한 좌표까지
/bp edit replace <교체>                          # 공기가 아닌 블록 전부를 교체
/bp edit biome set <바이옴>                      # 선택 영역의 바이옴 설정
/bp edit overlay <패턴> [mask=...] [box=...]      # 노출된 표면 바로 위에 패턴 한 겹 덮기
/bp edit naturalize [mask=...] [box=...]          # 맨 위 1칸=잔디, 그 아래 2칸=흙 (나머지는 그대로)
/bp edit surface <패턴> [depth=<n>] [mask=...] [box=...]  # 각 기둥에서 땅의 맨 위 n칸(기본 1)을 패턴으로 다시 칠함
/bp edit raise <높이> [edge=<n>] [mask=...] [box=...]   # 선택 영역 모든 기둥의 땅을 올림 (lower는 내림). edge=4면 경계 4칸에서 점점 약하게
/bp edit flatten <y> [edge=<n>] [mask=...] [box=...]    # 모든 기둥의 땅을 높이 y에 맞춤(위는 깎고 아래는 맨 위 블록으로 채움)
/bp edit erode [횟수] [edge=<n>] [mask=...] [box=...]    # 드러난 땅을 깎음(1~5회, 기본 1)
/bp edit scatter <패턴> [밀도] [cells=ground|all] [edge=<n>] ...   # 땅 위에 흩뿌림(밀도 기본 0.3). cells=all이면 모든 칸에
/bp edit morph <깎을면> <깎기횟수> <채울면> <채우기횟수>  # 깎은 뒤 채움. fillgaps는 패인 곳을 한 번 채움
# 브러시와 같은 연산입니다. gravity 브러시의 선택 영역 형태는 /bp edit fall이고, pull은 선 자리를 기준으로 당겨 선택 영역 형태가 없습니다(옮기기는 /bp edit move).
/bp edit set air [mask=...] [box=...]                 # 선택 영역을 즉시 공기로 채우기 (//air)
```

#### 값을 바꿔 가며 되풀이 — `for=`

아무 명령에나 붙입니다. `$i`에 수가 하나씩 들어가고, 되돌리기는 한 번입니다.

```
/bp generate sphere stone 3 at=$i*10,64,0 for=(i=1..5)             # x=10, 20, 30, 40, 50에 구 다섯 개
/bp edit set stone at=$i,63+$i,0 for=(i=1..10)                     # 한 칸씩 올라가는 계단 (at=은 그 한 칸만)
/bp edit set sign(oak_sign,'$f층 $r호') at=100+$r,63+$f,0 for=(f=1..4,r=1..$f)
                                                                   # 범위 여럿은 모든 조합. r이 $f까지라 1·2·3·4개
/bp generate cylinder stone 1 8 at=$i*6,64,0 for=(i=1..9,where=$i!=5)   # 가운데 하나를 뺀 기둥 줄
```

- 숫자 자리에서는 `100+$r`, `$i*10`처럼 바로 계산합니다. 좌표는 정수가 되어야 합니다. 값이 하나라도 틀리면 아무것도 놓지 않고 어느 줄인지 알려 줍니다.
- 모두 합쳐 4096번까지입니다.

**파일에서 값 읽기.** 서버의 `config/buildpali/lists` 폴더에 글 파일을 두면 범위 자리에 `list(이름)`으로 씁니다. 한 줄이 값 하나입니다. 줄 번호는 0부터 세므로 같은 `$i`가 `$wall[$i]`와 `list(names,$i)`에 맞습니다.

```
# config/buildpali/lists/names.txt        Kim,101
#                                         Lee,102
/bp edit set cycle(sign(oak_sign,'$name[0]','$name[1]호',name=list(names)))       # 목록 순서대로 표지판에. 쉼표 앞은 $name[0], 뒤는 $name[1]
/bp edit set sign(oak_sign,'$name[0]') at=100+$i,64,0 for=(i=0..49,name=list(names,$i))   # 줄 번호를 자리에도 쓸 때. 줄이 끝나면 멈춤
```

- 파일은 UTF-8로 저장하고, 이름에는 글자·숫자·`_`·`-`만 씁니다. 고친 파일은 다음 명령부터 바로 쓰입니다.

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
/bp edit move <거리> [방향] [-s] [-a] [-e]       # 블록 이동 (거리: 1~1000, 기본 방향: me)
/bp edit stack <횟수> [방향] [-s] [-e]           # 연속 반복 적재 (횟수: 1~100, 기본 방향: me)
/bp edit clone <거리> [방향] [-s] [-e]           # 원본 유지한 채 지정 오프셋에 복제본 생성
/bp edit extrude <거리> [방향]                   # 면 돌출/함몰 (거리: -64~64, 방향: north/south/east/west/up/down/me)

# 방향 인수: north, south, east, west, up, down, me (플레이어 시선), forward, back, left, right (플레이어가 향한 쪽 기준, 위아래 무시)
# -s 플래그: 실행 후 선택 영역(Selection)도 함께 이동
# -e 플래그: 선택 영역 안의 엔티티(그림, 갑옷 거치대, 디스플레이 등)도 함께. 되돌리기 한 번으로 블록과 같이 돌아옴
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
/bp edit flora [밀도]                             # 꽃/잔디 등 식생 무작위 배치 (밀도: 0..1, 기본값: 0.1)
/bp edit forest [수종] [밀도] [box=...]           # 지표면에 숲 자동 식재 (수종: tree/oak/spruce/birch 등, 밀도: 0..1, 기본값: 0.05)
/bp edit smooth [반복횟수] [box=...]             # 지형 표면 높낮이 스무딩 (반복: 1~10, 기본값: 1)
/bp edit snowsmooth [반복] [최대적재] [box=...]   # 눈 층 적설 스무딩 (반복: 1~10, 최대적재: 0~8)
```

#### 6. 월드 상태 및 물리 갱신
```bash
/bp edit fall [box=...]                           # 허공에 떠 있는 모래/자갈 등 중력 블록 낙하 처리
/bp edit update [shapes|physics] [box=...]       # 블록 연결 상태(펜스/유리판) 또는 물리 갱신 (`we_compat`: fixblocks)
/bp edit light relight [box=...]                   # 선택 영역 블록 광원을 재계산함 (최대 maxSelectionVolume 제한)
/bp edit light block <0-15> [box=...]             # 선택 영역/상자 블록 빛 설정
/bp edit light sky <0-15> [box=...]               # 선택 영역/상자 하늘 빛 설정
/bp edit light clear [box=...]                    # 선택 영역/상자 빛 0으로 초기화
/bp edit regenerate [box=...]                          # 선택 영역을 월드 시드 기반 순수 원형으로 지형 재생성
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
# 예: /bp edit deform "x**2+y**2+z**2 < 200"        # 구형 절삭
# 예: /bp edit deform "y-=2" raw=true            # 정규화 없는 원좌표 변형 (origin=true/-o는 원점 기준)
```

#### 높이별로 채우기 — `height()` 패턴
```bash
# 범위(시작Y..끝Y) 다음에 그 높이의 패턴을 쉼표로 이어 씁니다. 두 끝을 포함하고, 어느 범위에도 없는 높이는 그대로 둡니다.
/bp edit set height(-64..-1,deepslate,0..10,stone)
/bp edit set height(0..10,stone,11..20,dirt,21..50,grass_block)
/bp edit set height(0..5,bedrock,6..30,(stone,andesite)) mask=solid()   # 한 범위에 무작위 목록은 괄호로
```

#### 노이즈 지형 (Noise) — 선택 영역 필요
```bash
/bp edit noise <타입> [스케일] [seed=<정수>] [rng=java|splitmix64] [at=x,y,z]

# 타입: perlin, simplex, value, ridged, billow, voronoi (기본 별칭 묶음에서 cellular, worley도 voronoi)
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
/bp edit generate stone x**2+y**2+z**2<100          # 구
/bp edit generate glass x**2+y**2<50               # 원기둥
/bp edit generate dirt sqrt(x**2+z**2)<20          # 원
/bp edit generate stone abs(x)+abs(z)<10         # 다이아몬드
/bp system calculate approx(1,0.999999999)       # 부동소수점 근사 동등이면 1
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
#   따옴표 안은 마스크 문법 그대로(블록, 상태 [age=7], 태그, notair(), surface() ...)
#   마스크(=...), GUI 스크립트 브러시, edit generate에서만 됨. edit deform과 sys calc는 거절
/bp mask set =is('grass_block',0,-1,0) && is('air')                        # 잔디 바로 위 빈칸만
/bp edit generate oak_leaves "is('air') && is('notair()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"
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

# 밀도: 0..1(높을수록 많이), 기본=0.5
# seed=: 같은 시드와 밀도면 같은 동굴. 생략하면 무작위로 고르고 결과 메시지에 적음
/bp edit caves                         # 기본 밀도 (0.5)
/bp edit caves 0.3                      # 적은 동굴
/bp edit caves 0.8 seed=42              # 많은 동굴, 다시 만들 수 있게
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
# (stone|dirt)&y(65..)     → 괄호로 묶기
# y(65..), y(..127), y(64..128) → 높이 (양 끝 포함)
# expr(y>64 && x<10)       → 식 마스크 (식이 참인 칸)
# true, false              → 전부, 아무것도
# 함수는 이름(인자), 인자가 없어도 () 필수, 범위는 a..b:
#   notair() solid() fullcube() air() surface() wall() underground() region() natural()
#   ores() logs() leaves() liquid() hotbar()
#   above(stone) below(stone) offset(0,-1,0,stone) axis(y)
#   touching(stone) touching(stone,1..3) beside(stone,1..4)
#   around(stone,14..26)는 모서리까지 26칸을 셈, near(water,3)은 3블록 안에 물이 있는 칸
#   chance(0.5) biome(desert) angle(40..50) bend(0.5..2) peaks(1..) pits(1..) surfaceangle(..)
#   noise(simplex,0.3..0.7,size=16) noise(perlin,0.5..) brightness(0..7) brightness(15..15,sky) radius(2..3)
# 단위: 비율은 0..1, 각도는 도. 다른 단위는 percent(50) deg(30) rad(0.5) slope(1)
# 이름 붙인 인자(size=16)는 맨 끝
```

WorldEdit/FAWE 표기(`>stone`, `#solid`, `%50`, `~stone`, `stone,dirt`, `^[facing=north]` 등)는 `/bp`에서 받지 않고, 바꿔 쓴 표기를 함께 보여 준다(예: `>stone` → `above(stone)`). 그 표기는 `we_compat` 프리셋의 `//count`, `//replace`, `//replacenear`(`wemask` 인자)가 변환해서 넘긴다.

`/bp mask set regex('minecraft:(oak|birch)_stairs')`는 참나무·자작나무 계단 ID 전체에 일치합니다. 모든 네임스페이스의 계단 이름을 찾으려면 `regex('.*:.*_stairs')`를 씁니다. 역슬래시는 정규식에 그대로 전달되며, 식 안의 작은따옴표는 `''`로 씁니다.

#### 통계 (유틸리티)
```bash
/bp selection count <블록>                 # 선택 영역 내 특정 블록/패턴 수
/bp selection distribution from=clipboard   # 클립보드 분포 확인. 상태까지 보려면 -d 추가
/bp system searchitem <검색어> [페이지]  # 블록/아이템 ID·이름 검색

# 예시
/bp selection count stone                  # stone 블록 수
/bp selection distribution                        # 선택 영역 블록 분포
/bp selection distribution -d                     # 블록 상태 포함 분포
/bp system searchitem stone             # stone 포함 블록/아이템 검색
/bp system searchitem stone 2           # 검색 결과 2페이지
```

선택한 곳의 돌과 바이옴 분포를 확인하고, 스캔한 오브젝트와 편집 기록을 조회하세요. 아래 명령은 블록을 바꾸지 않습니다.

```text
/bp query blocks where stone
/bp query biomes
/bp query objects
/bp query history
```

#### 물리 검사

선택 영역을 둘러싼 상자를 읽기만 하고 블록은 바꾸지 않습니다. 이유와 기준은 [건축물 물리 검사 설계](../BUILD_PHYSICS_DESIGN.md)에 있습니다.

```bash
/bp selection check                          # 걷기·물·떨어지는 블록을 한 번에 요약
/bp selection check walk                     # 윗면을 걸을 수 있는가: 걷기(0.6 이하)·점프(한 블록)·막힘 비율
/bp selection check water [at=<점>] [level=<y>]  # 껍질이 물을 담는가 (at: 안쪽 시작점, 기본 영역 중심)
/bp selection check gravity                  # 아래가 비어 떨어질 모래·자갈·콘크리트 가루

# 예시
/bp selection check water                    # 속 빈 구: 닫혔는지, 샌다면 열린 곳의 좌표
/bp selection check water level=70           # 위가 뚫린 수조: y 70까지 채우면 새는가
```

---

### 도형 생성

- 첫 인자는 도형의 각 칸에 놓을 패턴입니다. `stone`은 한 블록으로 채우고, `stone,dirt`는 칸마다 둘 중 하나를 고릅니다.
- 도형은 배치 위치에 생깁니다. 기본은 플레이어 위치이고 `/bp system configuration placement`로 바꿀 수 있습니다.
- 끝에 `-h` 또는 `hollow=true`를 붙이면 속이 빈 도형이 됩니다.
- 모든 도형은 `at=x,y,z` 옵션을 붙이면 그 위치에 놓입니다.
- 모든 도형은 `dir=`로 윗면이 향할 방향을 고릅니다: `up`(기본), `down`, `north`, `south`, `east`, `west`, `me`(바라보는 방향). 원기둥·원뿔·피라미드·반구는 그쪽으로 자라고, 원과 토러스는 그 방향을 법선으로 눕거나 섭니다. `at=` 자리를 중심으로 돌립니다.
- 모든 도형은 `scale=`로 늘이거나 줄입니다. 숫자 하나(`scale=2`)면 세 축 모두, `scale=x,y,z`면 축마다(각 0.1~8)입니다. 축은 도형 자신의 축이라 `y`는 늘 도형의 높이 쪽이고, 늘인 뒤에 `dir=`로 돌립니다. 속 빈 도형을 늘여도 빈틈이 생기지 않습니다(껍질도 같이 두꺼워짐).
- 둥근 도형(구·원기둥·원뿔·토러스·반구·타원체·원)은 `object=true`를 붙이면 결과가 도형 오브젝트로 남고 선택됩니다. `/bp object rotate`·`/bp object scale`로 돌리거나 키우면 블록을 옮기지 않고 도형을 다시 그려서, 비스듬히 돌린 원기둥도 매끈하고 몇 번을 돌려도 모양이 상하지 않습니다. 블록은 하나만(`stone`) 쓸 수 있고 `mask=`·`dir=`·`scale=`와 함께 쓸 수 없습니다. 예: `/bp generate cylinder stone 4 12 object=true`

| 도형 | 명령 | 범위 | 빈 도형 |
|---|---|---|---|
| 구 | `/bp generate sphere <패턴> <반지름>` | 반지름 0.1~1000 | 속 빔 |
| 원기둥 | `/bp generate cylinder <패턴> <반지름> <높이>` | 반지름 0.1~1000, 높이 1부터 월드 높이까지 | 속 빔 |
| 원뿔 | `/bp generate cone <패턴> <반지름> <높이>` | 반지름 0.1~1000, 높이 1부터 월드 높이까지 | 속 빔 |
| 피라미드 | `/bp generate pyramid <패턴> <밑변> [height=<높이>]` | 1~500 (높이 생략 시 밑변과 같음) | 속 빔 |
| 토러스 | `/bp generate torus <패턴> <주반경> <부반경>` | 1~500, 0.1~100 | 속 빔 |
| 반구 | `/bp generate dome <패턴> <반지름>` | 0.1~1000 | 속 빔 |
| 원 | `/bp generate circle <패턴> <반지름> [축]` | 0.1~1000 | 테두리 |
| 타원체 | `/bp generate ellipsoid <패턴> <rx> <ry> <rz>` | 각 0.1~500 | 속 빔 |
| 직육면체 | `/bp generate cuboid <패턴> <너비> <높이> <깊이>` | 너비·깊이 1~256, 높이 1부터 월드 높이까지 | 속 빔 |

```bash
/bp generate sphere stone 10
/bp generate sphere stone,dirt 10             # 각 위치에 돌 또는 흙 배치
/bp generate sphere glass 15 -h               # 속이 빈 유리 구 (= hollow=true)
/bp generate sphere stone 10 at=100,64,200    # 좌표 지정
/bp generate sphere stone 10 at=pos2          # 현재 두 번째 선택점을 중심으로 생성
/bp generate cylinder oak_log 5 20
/bp generate cone dirt 10 20 -h
/bp generate torus stone 20 5
/bp generate circle stone 10 dir=north        # 북쪽을 보고 선 원 (축으로도 씀: circle stone 10 z)
/bp generate cuboid stone 10 20 15 hollow=true
/bp generate cylinder oak_log 2 12 dir=east   # 동쪽으로 누운 통나무 기둥
/bp generate cone stone 6 10 dir=down         # 꼭짓점이 아래를 향한 원뿔
/bp generate dome glass 8 dir=me -h           # 볼록한 쪽이 바라보는 방향을 향한 유리 반구
/bp generate pyramid sandstone 21 height=6    # 납작한 피라미드
/bp generate sphere stone 6 scale=1,2,1       # 세로로 두 배 긴 구
/bp generate torus stone 10 2 dir=south scale=1,1,0.5   # 남쪽을 보고 서고 위아래로 납작한 고리
```

- 블록 자리에는 패턴(`stone,glass`, `weight(3,stone),dirt`, `$변수`)을 쓸 수 있습니다.

### 좌표와 영역 지정

| 하려는 일 | 입력 예시 |
|---|---|
| 선택 영역의 첫 점을 직접 지정 | `/bp selection pos1 100 64 200` |
| 구의 중심을 기본 배치 위치에서 다른 곳으로 변경 | `/bp generate sphere stone 10 at=100,64,200` |
| 현재 선택을 유지하고 지정한 박스만 채우기 | `/bp edit set stone box=100,64,200..105,70,205` |
| 함수식에서 한 지점을 중심으로 반경 5 안쪽만 채우기 | `/bp edit set if(within(position(100,64,200),5),stone)` |

`at=`를 생략하면 도형은 기본 배치 위치에 놓입니다. `box=`를 생략하면 선택 편집은 현재 선택 영역을 사용합니다. 완드로 영역을 지정하려면 `/bp tool give selection`으로 완드를 받은 뒤 두 모서리를 왼쪽·오른쪽 클릭하세요. 콘솔이나 커맨드 블록에서는 해당 명령이 지원하는 좌표 옵션으로 위치나 범위를 지정할 수 있습니다.

---

### 클립보드 (Clipboard - /bp clipboard)

선택 영역을 복사(`copy`, `cut`)해 붙여넣고(`paste`), 회전·반전·크기 바꾸기를 하고, 기록에서 번호로 다시 불러옵니다. 파일로 남기려면 `/bp schematic save tower`를 쓰세요. 붙여넣기 기준점, 플래그, 변형, 슬롯은 [클립보드 가이드](CLIPBOARD_GUIDE.md)에 있습니다.

```bash
/bp clipboard copy -e                   # 엔티티 포함 복사
/bp clipboard paste -as                 # 공기 건너뛰고 붙여넣은 뒤 선택을 옮김
/bp clipboard rotate 90                 # y축으로 90도 회전
```

---

### 고급 생성 (Gen)

복잡한 생성 명령어들을 다룹니다.

#### 미로 (Maze)
```bash
/bp edit maze <벽 패턴> [방크기] [벽두께] [옵션...]
/bp generate maze <벽 패턴> <너비> <깊이> [방크기] [벽두께] [옵션...]
# 선택 영역 전체(또는 원기둥·다각형 선택 모양)를 채울 때는 /bp edit maze를,
# 선택 없이 기준점(at=, 생략 시 배치 기준점)에 너비×깊이 미로를 세울 때는 /bp generate maze를 씁니다.
# 방크기 1~50(기본 5), 벽두께 1~10(기본 1). 옵션을 쓰려면 앞의 크기 인자를 먼저 적어야 함
# 벽 패턴: 블록 하나(stone) 또는 섞임(stone,andesite / weight(3,stone),andesite), 상태 포함(oak_stairs[facing=east])
# generate maze 추가 옵션: at=x,y,z(중심 바닥), dir=north|south|east|west|me(반원·사분원 방향), mask=<마스크>, height=<층 높이, 기본 4>

# 옵션 (순서 자유)
# algo=<알고리즘>    dfs(기본), prim, kruskal, grow, division, eller, bsp
# 원형·선택 모양·여러 층에서는 dfs/prim/kruskal/grow (division·eller·bsp는 dfs로)
# shape=<모양>        rect(기본: 선택 영역 모양), circle, half, quarter
# entrances=<입구>        개수(3, 0은 닫힘) 또는 위치 목록: n ne e se s sw w nw, 45d(북쪽 기준 시계 방향 각도),
# X/Z(그 블록 자리에), in(반원·사분원의 중심 방에서 평평한 변/모서리로)
# 여러 층이면 층을 앞에: 3:n(아래부터 1), top:n. 없으면 1층 무작위 1개
# levels=<층 수>       선택 높이를 나눠 쌓은 입체 미로(층마다 높이 3 이상), 층 사이는 비계
# up=<0..1>     층마다 위층으로 가는 방의 비율 (기본 0.02 — 층 사이 길은 지름길이라 많으면 쉬워짐)
# climb=<방식>        층 사이: scaffolding(기본, 비계) 또는 ladder(서쪽 벽에 붙은 사다리; 원형은 비계)
# width=<너비>        문·통로 너비 (기본 2, 방보다 넓지 않게, 곡선에서는 2 이상)
# seed=<시드>        같은 시드면 같은 미로 (결과 메시지에 쓴 시드가 나옴)
# loops=<0..1>      막다른 곳을 그 비율만큼 옆 방과 뚫어 순환 길을 만듦 (기본 0: 길이 하나뿐인 미로)
# goal=<블록>        입구에서 가장 먼 방(길을 따라)에 그 블록을 놓음 (목표)
# path=<블록>        그 방에서 가장 가까운 출구까지의 길(정답)에 블록을 깜. 걷는 층에 놓이니 카펫 같은
# 얇은 블록이면 그대로 걸을 수 있음(0.2칸보다 높은 블록이면 결과에 경고). 입구가 없으면(entrances=0) 깔지 않음
# path=<블록>,first: 가장 가까운 출구 대신 첫 입구까지
# materials=<재질/재질/...> 층마다 벽 재질(아래층부터, 모자라면 처음부터 다시). 각 재질은 패턴: weight(3,stone),andesite
# difficulty=<난이도>      easy(prim, 순환 25%, 위층 길 10%) / normal(kruskal, 3%)
# hard(1%, division·grow·dfs 중 이 미로에서 가장 어려운 것을 재서 고름)
# 직접 쓴 옵션이 우선, 나머지만 채움
# x y z           반원·사분원이 향할 지점 (GUI는 조준한 블록을 보냄)

# 예시
/bp edit maze stone 3 1                           # 상자 미로, 입구 무작위 1개
/bp edit maze stone 5 1 algo=prim                   # Prim 알고리즘
/bp edit maze stone_bricks 2 1 shape=circle entrances=n,s   # 원형, 북·남 입구
/bp edit maze oak_leaves 2 1 shape=quarter entrances=ne,in    # 사분원, 바깥 입구 + 모서리 출구
/bp edit maze stone 3 1 entrances=120/-45                # 그 블록 자리에 입구
/bp edit maze stone_bricks 2 1 levels=3 up=0.2 entrances=s    # 3층, 방의 20%에 위층 길
/bp edit maze stone 3 1 width=3 seed=42                # 문 너비 3, 시드 42
/bp edit maze stone 3 1 loops=0.3                     # 막다른 곳 30%를 뚫은 순환 미로
/bp edit maze stone_bricks 2 1 levels=3 difficulty=hard climb=ladder goal=gold_block entrances=s,top:n    # 어려운 3층, 사다리, 목표, 맨 위 출구
/bp edit maze stone 3 1 goal=gold_block path=red_carpet    # 목표와, 거기서 출구까지 빨간 카펫
/bp edit maze stone 3 1 entrances=n,s goal=gold_block path=red_carpet,first    # 첫 입구(북쪽)에서 목표까지
/bp edit maze stone_bricks 2 1 levels=3 materials=stone_bricks/mossy_stone_bricks/cracked_stone_bricks    # 층마다 다른 벽
/bp generate maze stone_bricks 31 31 3 1 shape=circle entrances=n,s   # 선택 없이 기준점에 31×31 원형 미로
/bp generate maze stone 25 25 3 1 shape=half dir=east at=100,64,100    # 동쪽을 향한 반원 미로
```

> 선택 영역(pos1/pos2)을 먼저 설정해야 합니다. 원기둥·타원체·다각형 선택이면 미로가 그 모양을 따릅니다(방과 둘레 벽이 통째로 들어가는 칸만 씀). 벽 높이는 선택 영역 높이입니다.
> 마스크가 켜져 있으면 상자·선택 모양 미로는 마스크가 허락한 곳에 맞춰 만들어집니다(벽에 틈이 생기지 않음). 원형·반원·사분원은 선택 모양이나 마스크가 자른 방을 빼고, 남은 방 중 가장 큰 덩어리로 만듭니다. 빠진 방과 맞닿은 곳에는 벽이 남아 틈이 생기지 않습니다. 남는 방이 둘보다 적거나 바깥 둘레에 방이 하나도 없으면 거절합니다.
> division·eller는 꽉 찬 상자에서만 쓸 수 있습니다. 원형 미로나 잘린 선택 모양에서는 dfs로 만들고, 결과 메시지에 그렇게 적습니다. 원형 미로에 사다리를 고르면 벽이 휘어 있어 비계를 씁니다(이것도 메시지에 나옴).
> GUI에서는 왼쪽 도구 줄의 **미로** 도구(배치 묶음)를 쓰면 됩니다. 설정은 도구 칸에 있고, 선택 영역 위에 미리보기가 보이며, 월드를 클릭하면 만들어집니다. 미리보기는 서버와 같은 계산으로 미로를 미리 보여 줍니다. 켜면 시드가 정해져서, 그대로 생성하면 미리보기와 같은 미로가 됩니다. 선택 모양(원기둥 등)은 미리보기에 반영되지만, 마스크는 반영되지 않습니다. 기본 설정 아래 네 묶음(층 / 알고리즘·문·순환 길 / 입구·목표·정답 길 / 시드·미리보기)은 눌러서 펼칩니다.
> 미로마다 모든 방이 정확히 한 길로 이어집니다(여러 층이면 층을 오가는 길까지 포함).

#### 높이맵 적용 (Heightmap)
```bash
/bp generate heightmap <파일> <블록패턴> [최대높이] [at=x,y,z]

# 파일: 게임 폴더 buildpali/heightmaps/ 의 이미지 (PNG, JPG, BMP, GIF; 확장자 생략 가능)
# 최대높이: 1~256 (기본 255)
# 선택 영역이 있고 좌표가 없으면 선택 영역 바닥에 이미지를 늘려 맞춤, 아니면 이미지 크기로 좌표(또는 배치 위치) 중심에
# 예시
/bp generate heightmap mountain.png stone 100
/bp generate heightmap terrain.jpg dirt,grass_block 200
```

#### 그림 놓기 (Image)
```bash
/bp generate image <파일> [폭] [wall=true] [dither=none|blue|bayer|diffuse] [palette=<마스크>] [map=flat|steps] [at=x,y,z]

# 파일: 게임 폴더 buildpali/heightmaps/ 의 이미지
# 폭: 1~256칸 (생략하면 픽셀마다 한 칸), wall=true면 세우고 아니면 발밑에 눕힘
# dither: 블록에 없는 색을 여러 블록으로 섞는 방식. 사진과 하늘처럼 색이 천천히 변하는 그림은 diffuse, 픽셀 아트는 none이나 bayer
# palette: 쓸 블록. 생략하면 콘크리트·양털·테라코타
# map: 지도로 볼 그림. 지도의 색으로 고르고 위쪽이 북쪽이 됩니다. flat은 평평하게, steps는 높낮이로 명암까지 만듭니다
#      지도 한 장에 꼭 맞추려면 폭 128로, 지도의 북서쪽 끝 칸을 at=으로 줍니다
# 예시
/bp generate image sunset 128 wall=true dither=diffuse
/bp generate image portrait 64 palette=#wool|#planks dither=diffuse
/bp generate image sunset 128 map=steps dither=diffuse at=-64,70,-64
/bp tool brush image logo 10 dither=blue
```

#### 나무 생성 (Tree)
```bash
/bp generate tree <타입> [at=x,y,z] [seed=<시드>]

# 타입: oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea
# big_oak, mega_spruce, mega_jungle
# 예시
/bp generate tree oak
/bp generate tree mega_spruce at=100,64,200 # 좌표 지정
```

#### 바이옴 칠하기 (near biome)
```bash
/bp near biome <바이옴> <반경 0~서버 브러시 한도(기본 64)> [at=x,y,z]   # 내 둘레(또는 at=의 점 둘레) 원 안의 바이옴을 바꿈
# 선택 영역 전체는 /bp edit biome set <바이옴>

# 예시
/bp near biome forest 16
/bp near biome desert 8 at=aim
/bp edit biome set swamp
```

#### 곡선 (Curve)
```bash
/bp generate path point [x y z]           # 웨이포인트 추가
/bp generate path line <pattern> [t] [thick]  # 곡선 생성
/bp generate path line <pattern> width=5 ground=true  # 땅을 따라가는 납작한 길 (width=7..3은 점점 좁게)
/bp generate slope <너비> [pattern] [sides=]  # 두 점의 땅을 잇는 비탈 (아래는 메우고 위는 깎음)
/bp edit maze stone 3 1 algo=prim shape=circle    # 미로 (7 알고리즘, 4 모양, 입구·층 옵션)
```

---

WorldEdit 호환 이름(`//set`, `//copy`, `/brush`)은 모드에 들어 있는 `we_compat` 묶음이 받습니다. WorldEdit가 깔려 있으면 꺼져 있고, `/bp custom preset on we_compat`와 `off`로 바꿉니다([WorldEdit 사용자 안내](FROM_WORLDEDIT.md)). 예제 돌 패턴은 [선택 설치용 팩](../../../examples/presets)의 JSON을 서버의 `config/buildpali/presets/`에 넣고 서버를 시작하면 됩니다. 묶음은 `/bp custom preset list`에서 확인합니다.

### 별칭 (Alias)

자주 쓰는 명령어를 짧은 이름으로 저장

```bash

/bp custom alias add <이름> <명령어>
/bp custom alias info <이름>
/bp custom alias explain <이름> [인자]   # 실행하지 않고 어느 자리에 무엇이 들어가는지 보기
/bp custom alias list
/bp custom alias delete <이름>
/bp custom alias clear confirm     # clear만 치면 확인 안내만 나옴

# 예시
/bp custom alias add stone10 bp generate sphere stone 10
/bp custom alias add wall bp edit set stone_bricks

# 인자 자리가 있는 별칭
/bp custom alias add glassball "bp generate sphere glass $radius -h" radius=integer(default=8)
/bp glassball               # → /bp generate sphere glass 8 -h
/bp glassball 20            # → /bp generate sphere glass 20 -h
/bp glassball radius=20     # → 같음 (이름으로)
```

자리는 변수처럼 `$이름`으로 씁니다. 명령을 따옴표로 감싸면 뒤에 `이름=타입`으로 타입을 선언할 수 있습니다.

| 쓰는 법 | 뜻 |
|---|---|
| `$b` | 단어 하나. 선언하지 않으면 아무 단어나 받음 |
| `b=pattern(default=stone)` | 타입과 기본값. 타입: `integer` `number` `boolean` `word` `string` `pattern` `mask` `player` `direction` |
| `n=integer(1..64)` | 받는 범위 |
| `$seed?` | 받으면 `seed=값`, 안 받으면 아무것도 안 씀 |
| `b=list(pattern)` | 여러 단어를 받아 쉼표로 묶음: `stone dirt` → `stone,dirt` |
| `$...` | 남은 단어 전부 |
| `$d.opposite` `$d.axis` | 방향 자리(`d=direction`)의 반대 방향, 축. `$facing`에도 됨 |
| `$calc($n*2)` | 받은 수로 계산 |
| `$pos` `$pos1` `$pos2` `$facing` `$hand` `$player` | 부른 사람의 위치, 선택 꼭짓점, 방향, 손에 든 블록, 이름 |
| `$$wall` | 부른 사람의 명령 변수 `$wall` |

부를 때는 순서대로 쓰거나 `이름=값`으로 씁니다. 순서는 명령에 나온 순서이고, 선언이 여럿이면 선언한 순서입니다. 같은 종류의 자리가 둘 이상이면(`$w $h`) 이름으로 쓰는 편이 안전합니다.

별칭이 다른 별칭을 부를 수도 있습니다(5단계까지). 자기 자신으로 돌아오면 저장할 때 거절합니다.

**제한사항**: 기본 명령어 이름(set, sphere, undo 등)은 별칭으로 사용 불가

#### 매크로

하던 작업을 녹화해 두었다가 다시 재생합니다. 재생 전체가 되돌리기 한 번입니다.

```bash
/bp custom macro record tower           # 녹화 시작
/bp selection pos1                      # 이제부터 실행한 명령이 차례로 쌓임
/bp edit walls stone_bricks
/setblock ~ ~3 ~ lantern                # 바닐라 명령도 함께 (run setblock ... 으로 저장)
/bp custom macro stop                   # 저장 (버리려면 cancel)

/bp custom macro play tower             # 켜진 단계를 순서대로 재생
/bp custom macro play tower 2           # 2단계만
/bp custom macro list                   # 목록
/bp custom macro info tower             # 단계와 번호
/bp custom macro rename tower keep
/bp custom macro delete keep
```

단계는 번호로 고칩니다. 에디터의 `매크로` 창에서는 단계를 끌어서 옮기고, 눌러서 명령을 고칩니다.

```bash
/bp custom macro step move tower 3 1            # 3단계를 맨 앞으로
/bp custom macro step insert tower 2 edit smooth 2
/bp custom macro step set tower 2 edit smooth 4
/bp custom macro step add tower edit set stone  # 맨 뒤에 추가. 없는 이름이면 새 매크로
/bp custom macro step off tower 2               # 재생할 때 건너뜀 (다시 켜기: on)
/bp custom macro step delete tower 2
```

- `$이름` 변수와 `for=(...)`는 쓴 그대로 저장되고 재생할 때 값이 채워집니다.
- 목록·정보·도움말·되돌리기처럼 보기만 하거나 기록을 다루는 명령은 녹화되지 않습니다. 마우스로 한 선택과 붓질도 명령이 아니라서 녹화되지 않습니다.
- 이름에 한글이나 띄어쓰기를 쓰려면 따옴표로 감쌉니다: `/bp custom macro play "탑 쌓기"`.
- 매크로 하나에 256단계까지, 한 사람이 256개까지 저장합니다.

#### 바닐라 명령을 되돌릴 수 있게 실행

```bash
/bp run fill $pos1 $pos2 dirt replace stone
/bp run summon armor_stand ~ ~ ~ {ShowArms:1b}
/bp run kill @e[type=item,distance=..20]
```

`/bp run` 뒤에 게임이나 다른 모드의 명령을 쓰면 앞선 편집이 끝난 뒤 실행하고, 바뀐 블록·상자 속 내용·엔티티를 되돌리기 한 번으로 되돌립니다. 그 명령을 쓸 권한은 따로 있어야 합니다. `$pos1` `$pos2` `$pos` `$facing` `$hand` `$player`를 쓸 수 있습니다.

되돌리지 않는 것: 날씨·시간·점수판·플레이어의 상태와 소지품, `/item`·`/loot`로 상자에 넣은 아이템, 실행한 뒤에 번지는 물·불과 자라는 식물, 다른 차원에서 바뀐 것. `/ride`로 태우고 내린 관계도 그대로 남습니다.

---

#### 명령 블록과 데이터팩에서 쓰기

```mcfunction
bp selection pos1 100 64 100
bp selection pos2 120 70 120
execute store result score #changed build run bp edit replace dirt stone
```

- 플레이어 없이 실행한 명령(명령 블록, 함수, 콘솔)은 서버에 하나뿐인 선택·클립보드·되돌리기를 함께 씁니다. 여러 곳에서 동시에 쓰면 선택이 섞이므로, 함수마다 선택부터 다시 정하세요.
- `~ ~ ~`와 `~`는 명령 블록의 자리나 `execute positioned`로 정한 자리입니다.
- 바뀐 블록 수는 편집이 끝난 뒤에 점수로 들어옵니다. 바로 다음 줄에서는 아직 이전 값이므로, 결과가 필요하면 `schedule function`으로 조금 뒤에 확인하세요.
- 땅 보호 모드는 플레이어의 권한을 보고 막으므로, 명령 블록의 편집은 막지 않습니다. 바닐라 `/fill`과 같습니다.
- `/execute as <몬스터> run bp entity …`처럼 플레이어가 아닌 엔티티로는 엔티티 명령과 `/bp run`을 실행할 수 없습니다.

### 실행 취소 / 다시 실행

```bash
/bp history undo                     # 마지막 작업 취소 (선택 영역 변경이든 블록 편집이든)
/bp history undo selection           # 마지막 선택 영역 변경 취소
/bp history redo selection           # 취소한 선택 영역 변경 다시 실행
/bp history undo <종류> [횟수]       # 종류: auto, block, selection, clipboard, tool, all / 횟수 1~1000 (예: undo block 3)
/bp history redo                     # 다시 실행
/bp history redo <종류> [횟수]
/bp history clear <종류>             # 종류별 기록 비우기 (all, block, selection, clipboard, tool)
```

여러 사람이 같은 칸을 고쳤을 때:
- `undo`는 내 편집만 없던 일로 합니다. 내 편집 뒤에 다른 사람이 바꾼 칸은 그대로 두고, 그 수를 알려 줍니다. 그 사람이 나중에 되돌리면 두 편집 전 블록이 돌아옵니다.
- `redo`는 지금 하는 새 편집과 같습니다. 그 사이 다른 사람이 바꾼 칸도 덮어쓰고 그 수를 알려 줍니다. 다시 `undo`하면 그 칸은 다른 사람의 블록으로 돌아옵니다.
- `history rollback <플레이어>`도 같습니다. 그 플레이어의 편집만 없던 일로 하고, 그 뒤에 다른 사람이 바꾼 칸은 남겨 두며 그 수를 알려 줍니다. 그 플레이어의 편집 사이에 다른 사람이 바꾼 칸은 그 사람의 블록으로 돌아옵니다. 롤백은 실행한 사람의 기록에 남아 `undo`로 되돌릴 수 있습니다.
- 기록에 남는 BuildPali 편집끼리만 따집니다. 손으로 놓거나 부순 블록은 예전처럼 덮어씁니다.

#### 스냅샷
```bash
/bp history snapshot save [name]           # 선택 영역 스냅샷 저장 (이름 생략 시 default)
/bp history snapshot restore [name]        # 스냅샷 복원 (찍은 차원에서만)
/bp history snapshot list                  # 목록
/bp history snapshot delete <name>         # 삭제
/bp history snapshot use <name|번호>       # 이름이나 목록 번호로 복원할 스냅샷 고르기
/bp history snapshot before|after <time>   # 지정한 시각 전후의 스냅샷 고르기
```

---

### 플레이어 속도

```bash
/bp system speed               # 현재 이동 속도 표시
/bp system speed <배수>        # 걷기/비행 속도 설정 (0.1~10.0)
/bp system speed reset         # 기본 속도(1.0x)로 초기화

# 예시
/bp system speed 2             # 2배 빠르게
/bp system speed 0.5           # 절반 속도
```

---

### 작업 관리

```bash
/bp system job status             # 작업 큐 상태
/bp system job list               # 활성 작업 목록
/bp system job pause [id|all]     # 작업 일시정지
/bp system job resume [id|all]    # 작업 재개
/bp system job stop [id|all]      # 작업 중지(변경 유지)
/bp system job cancel [id|all]    # 작업 취소(변경 롤백)
```

---

### 성능

```bash
/bp system info          # 버전, Java, 메모리, 실행 중인 편집 작업
/bp system threads       # 스레드 수, 편집 작업 스레드 수, 내 대기열
/bp system report        # 진단 보고서를 파일로 저장
```

---

스레드 수를 바꾸는 명령은 없습니다. `/bp system threads`는 보기만 합니다.

---

### 주변 작업과 월드 (/bp near, /bp world)
```bash
/bp near drain <radius> [at=x,y,z] [mask=]             # 물/용암 제거 (작업량 반경 한도)
/bp near fix water <radius> [at=x,y,z] [mask=]         # 물 근원 블록 복원
/bp near fix lava <radius> [at=x,y,z] [mask=]          # 용암 근원 블록 복원
/bp near fix liquid <radius> [at=x,y,z] [mask=]        # 물·용암 근원 블록 동시 복원
/bp near remove above <radius> [height] [at=] [mask=]  # 위쪽 블록 제거 (height는 월드 높이까지, 기본 256)
/bp near remove below <radius> [height] [at=] [mask=]  # 아래쪽 블록 제거
/bp near remove block <mask> <radius> [at=] [mask=]   # 주변 마스크에 맞는 블록 제거
/bp near replace <from> <to> <radius> [at=] [mask=]    # 주변 블록 치환
/bp near replace notair() stone 5                    # 반경 5 안에서 공기가 아닌 블록만 돌로 치환
/bp near fill <pattern> <r> [depth] [at=] [mask=]      # 구멍 채우기
/bp near fill <pattern> <r> recursive [at=] [mask=]    # 구멍을 바닥까지 채우기 (depth 무시)

# 브러시와 같은 지형 연산을 한 번, 내 둘레(또는 at=)에서. 모두 [at=] [mask=]를 받음
/bp near raise 6 2                            # 반경 6 땅을 2칸 올리기 (lower는 내리기)
/bp near flatten 8                            # 평평하게 (깊이 기본 8)
/bp near erode 5                              # 깎아 닳게 (fillgaps는 패인 곳 메우기, gravity는 떨어뜨리기, pull은 당기기)
/bp near morph 5 3 1 3 1                      # 깎은 뒤 키우기 (면 수, 횟수)
/bp near scatter stone 6 0.2                   # 땅 위에 돌 20% 흩뿌리기 (cells=all이면 모든 칸에)
/bp near layer grass_block 8 mid=dirt base=stone at=aim # 바라보는 곳 둘레 표면에 층 깔기
/bp near sculpt raise 8 5.0 cosine stone at=aim mask=dirt # 지형 조각 (각 단계마다 at=, mask= 지원)
/bp near extinguish [radius] [at=] [mask=]    # 불 끄기 (기본 40)
/bp near flora [반경] [밀도] [at=] [mask=]    # 주변 식물 뿌리기
/bp near forest <종류> <반경> [밀도] [at=] [mask=] # 주변 나무 심기
/bp near pumpkins [반경] [밀도] [at=] [mask=] # 주변 호박 밭 생성
/bp edit fall                                 # 중력 시뮬레이션 (선택 영역)
/bp near remove mobs [radius] [-r] [at=x,y,z]          # 적대적 몹 제거 (반경 생략 시 탐색 한도, -r은 갑옷 거치대까지)
/bp near remove entity <type> [radius] [at=x,y,z]      # 지정 엔티티 종류 제거 (반경 생략 시 탐색 한도)
/bp world relight                           # 현재 차원에서 이미 로드된 청크의 빛 다시 계산
/bp world chunk info                            # 서 있는 청크의 좌표와 리전 파일
/bp world chunk pregenerate [radius|status|stop] # 청크 미리 생성
/bp world biome info                            # 현재 위치의 바이옴 확인
/bp world biome list [page]                     # 등록된 바이옴 목록
/bp selection distribution -d                                # 블록 상태까지 세부 분포
# 블록 엔티티 NBT 보기/편집: 편집기의 NBT 패널
```

---

### 설계도 (/bp schematic)
```bash
/bp schematic save <이름>                     # 클립보드를 config/buildpali/schematics/<이름>.nbt로 저장
/bp schematic load <이름>                     # 불러오기 (.nbt, 3D I/O 모듈이 있으면 .schem .schematic .litematic도)
/bp schematic list                            # 목록 (WorldEdit 폴더의 파일도 함께, 읽기 전용)
/bp schematic export <이름> [overwrite=true]              # WorldEdit 폴더에 .schem으로 내보내기 (3D I/O 모듈 필요)
/bp schematic code [이름]                     # 공유 코드(bpstruct1:...)를 복사
/bp schematic formats                         # 이 서버가 읽고 쓰는 형식
/bp schematic materials                       # 클립보드 재료 목록
/bp schematic verify start <파일> [at=x,y,z]  # 설계도대로 지었는지 표시 (3D I/O 모듈)
```

- 저장 형식은 바닐라 구조물 파일(`.nbt`)입니다. 구조물 블록과 `/place template`도 이 파일을 읽습니다.
- 구·원기둥·올가미로 복사하면 그 모양 안의 칸만 저장되어, 붙여 넣을 때 모양 밖은 그대로 남습니다. `.schem`은 상자 하나를 채우는 형식이라 빈칸이 공기로 저장됩니다.

---

### 지형 생성 (지형 모듈)

```bash
/bp generate terrain <type> [radius] [seed] [at=x,y,z]
```
- **type**: `perlin`, `simplex`, `flat`
- **radius**: 생성 반경 (기본값: 32, 최대: 128)
- **seed**: 노이즈 생성 시드 (기본값: 현재 시간)
- **at=x,y,z**: 생성 중심 좌표 (생략 시 플레이어 위치)

---

### 네비게이션 명령어

#### 나침반 사용
- **왼쪽 클릭**: `/bp navigate jumpto <x> <y> <z>`
- **오른쪽 클릭**: `/bp navigate through <x> <y> <z>`

---

### 매개변수 활용

#### 사용자 정의 매개변수 (`$변수`)
```bash
/bp custom arguments add <name> <value>
/bp edit set $<name>          # 단어 안에서도: weight(3,$<name>),dirt
/bp edit set $<name>[1]       # 목록의 두 번째 항목
/bp edit set pick($<name>)    # 비율에 따라 하나를 골라 편집 전체에
/bp generate sphere stone $r*2+1 at=100+$r,64,0   # 숫자 자리(반지름, 좌표, 횟수, 숫자 옵션)는 바로 계산
/bp edit set sign(oak_sign,'$calc($r*2+1)번')      # 글이 섞이는 자리는 $calc( )로 계산. '$f-$r'은 글자 그대로 3-2
```
- 변수는 `/bp` 명령의 어느 인자에나 씁니다. `$`를 치면 쓸 수 있는 변수와 값이 목록에 뜹니다.
- 값 하나는 한 단어 안에 들어갑니다. `stone mask=air`처럼 띄어 쓴 값은 거절하므로 `$block mask=$where`처럼 나눠 씁니다.
- 별칭·변수·매크로를 저장하는 `custom` 명령과 `tool bind command`에 쓴 `$이름`은 그대로 저장되고, 실행할 때 값으로 바뀝니다.
- 이름은 소문자·숫자·`_`로 짓습니다. 뒤에 글자를 바로 붙이려면 `$(이름)`으로 씁니다: `$(wood)_stairs`.
- 문자 그대로의 `$`는 `$$`로 씁니다. 없는 변수가 있으면 명령을 실행하지 않고 가까운 이름을 알려 줍니다.
- 변수는 `config/buildpali_args.json`에 저장되어 재시작 후에도 남습니다.
- 예시:
  ```bash
  /bp custom arguments add blocks stone,dirt,grass_block
  /bp edit set $blocks
  ```
- 결과: `stone,dirt,grass_block`으로 치환

---

### 성능 및 부작용 제어

#### 고속 모드 · 부작용 · 출력 설정
```bash
/bp system configuration fast [on|off|toggle]                # 고속 배치 모드 토글/설정
/bp system configuration performance [effect] [state]        # 조명/이웃 갱신 등 배치 부작용 제어 (또는 performance.<effect>)
/bp system configuration output [reset]                      # 내 화면 출력 설정 요약 보기 / 기본값 복원
/bp system configuration output.alias_expand [first|always|off] # 별칭이 펼친 정식 명령 표시 (기본 처음 3회)
/bp system configuration output.result [summary|verbose|off] # 완료 요약 자세함 (속도 포함 등)
/bp system configuration output.coalesce [on|off|toggle]     # 반복 완료/도구 줄 액션바 묶기
/bp system configuration output.progress [actionbar|chat|off]# 비동기 작업 진행 표시 위치
/bp system configuration output.error_hints [on|off|toggle]  # 옵션 오류에 쓸 수 있는 값 힌트 붙이기
```
- 대규모 편집 시 불필요한 블록 갱신/조명 계산을 줄이고, 사람마다 채팅·액션바 출력량을 조절할 수 있습니다.

---

### 월드 객체화 (World Object - /bp object)

월드에 있는 나무 한 그루나 건축물을 **객체(Object)** 하나로 찾아 선택하고, 옮기고, 복제하고, 돌릴 수 있습니다. 스캔은 땅을 빼고, 숲에서는 잎이 맞닿아 있어도 나무를 한 그루씩 나눕니다. 나무를 옮기거나 지우면 땅은 그대로 남습니다.

#### 1. 객체 탐지 및 선택
```bash
/bp object scan                # 선택 영역 스캔 (선택이 없으면 주변 15칸)
/bp object scan <radius> [at=x,y,z] # 주변 또는 좌표 둘레 스캔 (반경 1~maxSearchRadius)
/bp object list                # 감지된 객체 목록 표시
/bp object use <id>            # 특정 ID의 객체 선택
/bp object use tree kind=oak   # 스캔한 자란 참나무를 모두 선택
/bp object target              # 시선(Raycast)이 향하는 객체 즉시 선택
/bp object next                # 다음 객체 순차 선택
/bp object prev                # 이전 객체 순차 선택
/bp object clear               # 객체 선택 해제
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

# 스캔한 것 가운데 자란 나무를 모두 지우기 (사람이 만든 나무는 남음)
/bp object delete tree
# 사람이 만든 나무까지 모두 지우기
/bp object delete tree made=all
# 나무만 남기고 건물·길·레드스톤·장식 지우기 (땅은 남음)
/bp object keep tree
# 고른 나무를 모양 그대로 가문비나무로 바꾸기
/bp object species spruce

# 객체 내 특정 블록 치환
/bp object replace <from> <to>

# 객체 배치 레시피 반복 실행 (1~100회)
/bp object repeat <count>

# 객체 구조 및 연결성 분석
/bp object analyze
```

---

### 엔티티 (/bp entity)
```bash
/bp entity place block oak_stairs[facing=east] scale=0.5   # 블록 디스플레이 (at= 생략 시 배치 기준점)
/bp entity place item diamond_sword yaw=45                 # 아이템 디스플레이
/bp entity place block stone scale=pick(0.5,1,2) yaw=pick(0..359) seed=7 # 크기와 방향을 무작위로. 같은 자리·시드면 같은 결과
/bp entity place text "첫 줄" "둘째 줄" alignment=left     # 글자 디스플레이 (최대 네 줄)
/bp entity place armorstand arms=true head=0,30,0          # 자세를 준 갑옷 거치대
/bp entity list 16                                         # 가까운 순서. 줄을 누르면 편집 명령이 채워짐
/bp entity move @e[type=block_display,distance=..5] 0 0.5 0 # 소수 칸 이동
/bp entity rotate @e[type=block_display,distance=..5] 22.5 # 여럿이면 가운데를 중심으로 (축: x/y/z, 기본 y)
/bp entity scale @e[type=block_display,limit=1,sort=nearest] 2 # 지금 크기의 두 배 (축별 y z 가능)
/bp entity clone @e[type=armor_stand,limit=1,sort=nearest] 2 0 0
/bp entity set text @e[type=text_display,limit=1,sort=nearest] "바꾼 글"
/bp entity edit @e[type=text_display,limit=1,sort=nearest] background=none brightness=15
/bp entity delete @e[type=text_display,distance=..5]
```
- 대상은 바닐라 선택자나 UUID입니다. 디스플레이, 갑옷 거치대, 마커만 바뀌고 다른 엔티티는 건너뜁니다.
- 명령 하나는 `/bp history undo` 한 번으로 되돌아갑니다.

---

### AI 어시스턴트 및 플래너 (AI - /bp ai)

> AI 기능은 아직 준비 중입니다. 명령과 설정이 바뀔 수 있습니다.

[모델 연결](../ai/LOCAL_LLM_GUIDE.md)과 [AI 가이드](../ai/AI_AGENT_GUIDE.md)를 참고하세요.
모델 연결은 [AI 모델 연결하기](../ai/LOCAL_LLM_GUIDE.md), 쓰는 순서는 [AI 가이드](../ai/AI_AGENT_GUIDE.md)에 있습니다.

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
/bp ai configuration                          # 현재 AI 설정 요약
/bp ai configuration uselocal <on|off>       # 로컬 모델 사용 여부
/bp ai configuration model <model>            # 클라우드 모델 선택 (Tab으로 목록)
/bp ai configuration localmodel <name>        # 로컬 모델 선택 (Tab으로 받아 둔 모델 목록)
/bp ai configuration apikey <key>             # OpenAI API Key 설정
/bp ai configuration temperature <val>        # 생성 온도 설정 (0.0 ~ 1.0)
/bp ai configuration autoexecute <on|off>    # 승인 과정 없이 즉시 실행할지 여부
/bp ai configuration chainofthought <on|off> # 단계별 사고(CoT) 사용 여부
/bp ai configuration fewshot <on|off>        # 예시 프롬프트(Few-shot) 사용 여부
/bp ai configuration maxtokens <count>        # 최대 출력 토큰 수
/bp ai configuration localcachettl <sec>      # 로컬 모델 목록 캐시 유지 시간
```

#### 6. 건축 분석 및 품질 평가
```bash
/bp ai evaluate [scores]               # 선택 영역 건축물 품질 평가 감사
/bp ai colorvariance                   # 블록 색상 대비 및 분산도 분석
/bp ai analyzetree                     # 구조물/나무 프랙탈 분석
```

#### 7. 외부 프로그램 연결 (`/bp ai mcp`)

외부 AI 프로그램이나 직접 만든 도구가 MCP로 연결해 함께 건축합니다. 연결한 프로그램은 자기 이름을 가진 다른 플레이어처럼 움직이고, 권한은 허락한 사람(주인)을 넘지 못합니다. 주인이 게임에 있을 때만 움직입니다.

```bash
/bp ai mcp start [port]                # 연결 받기 시작 (이 컴퓨터에서만 닿음, 기본 포트 25580)
/bp ai mcp key add <name> [level]      # 프로그램 허락. 열쇠는 이때 한 번만 보임(눌러서 복사)
/bp ai mcp key list                    # 내가 허락한 프로그램
/bp ai mcp key level <name> <level>    # 단계 바꾸기
/bp ai mcp key remove <name>           # 연결 끊기
/bp ai mcp undo <name> [times]         # 그 프로그램의 마지막 편집 되돌리기
/bp ai mcp proposals                   # 승인을 기다리는 제안
/bp ai mcp apply <id>                  # 제안을 승인하고 적용
/bp ai mcp approve <id>                # 승인만 하기 (적용은 프로그램이 함)
/bp ai mcp reject <id>                 # 거절
/bp ai mcp status                      # 연결 상태와 주소
/bp ai mcp stop                        # 연결 받기 중지
/bp ai mcp trace [on|off]              # 요청 기록을 이 컴퓨터에 남기기 (기본 꺼짐)
```

| 단계 | 스스로 하는 일 |
|---|---|
| `look` | 블록을 읽기만 함 |
| `propose` (기본) | 편집을 제안하고, 내가 승인하면 적용 |
| `selection` | 내가 선택한 영역 안에서는 스스로 편집하고, 밖은 제안 |
| `owner` | 내가 할 수 있는 만큼 스스로 편집 |

연결을 끊기 전에 되돌릴 편집이 있으면 먼저 `undo`로 되돌리세요. 끊은 뒤에는 이름으로 찾을 수 없습니다.

[상세 동작 명세](../../spec/USER_OPERATIONS.md#명령어-동작-명세)

---

## 패턴 문법

| 형식 | 예시 | 설명 |
|------|------|------|
| 단일 | `stone` | 돌 블록 |
| 네임스페이스 | `minecraft:stone` | 전체 ID |
| 모드 | `create:cogwheel` | 모드 블록 |
| 랜덤 | `stone,dirt,sand` | 균등 분포 |
| 가중치 | `weight(3,stone),dirt` | 비율 지정 (`weight(수,패턴)`) |
| 정확한 개수 | `exact(stone,weight(3,dirt))` | 비율대로 정확한 칸 수를 무작위 자리에 (브러시에서는 못 씀) |
| 글이 든 표지판 | `sign(oak_sign,'No. $i',i=1..20)` | 번호마다 하나. `exact(...)`로 감싸면 번호마다 한 칸씩 |
| 번호 두 개 | `sign(oak_sign,'$f층 $r호',f=1..4,r=1..5)` | 모든 조합(20개). `cycle(...)`로 놓으면 뒤의 번호가 먼저 돕니다 |
| 일부 조합만 | `sign(oak_sign,'$f-$r',f=1..4,r=1..$f)` | 계단처럼 1개, 2개, 3개, 4개. 조건은 `where=$r!=3`처럼 |
| 데이터가 든 블록 | `nbt(chest,'{Lock:"key $i"}',i=1..3)` | 바닐라 SNBT를 따옴표 안에. 안의 따옴표는 두 번(`''`) |
| 칸마다 다른 데이터 | `nbt(chest,'{Lock:"$k"}',k=pick(red,blue))` | `pick(1..9)`, `pick(a,b)`: 칸마다 하나를 무작위로. 범위(`k=1..9`)와 달리 목록 원소를 늘리지 않습니다 |
| 일부 상태만 무작위 | `anystate(oak_stairs[half=bottom])` | 적은 상태는 그대로, 나머지는 칸마다 무작위 |

### 패턴 함수
```bash
/bp edit set "clipboard()"                          # 클립보드 내용을 공간적 패턴으로
/bp edit set "same()"                           # 현재 블록 유지
/bp edit set "hand()"                               # 손에 든 블록 (다른 손은 offhand())
/bp edit set "pos1([facing=east])"                  # 첫 점의 블록을 상태와 데이터까지, 방향만 동쪽으로
/bp edit replace #wool "keep(#terracotta)"          # 태그의 블록으로 바꾸되 있던 상태는 유지
/bp edit set "biomesurface()"                       # 바이옴 표면 블록
/bp edit set "surfacelayer(2,grass_block)"          # 상위 2레이어 표면만
/bp edit set "noise(perlin,stone,dirt,grass_block,size=20)"  # 노이즈 패턴 (seed=2를 붙이면 다른 무늬)
/bp edit set "gradient(y,stone,andesite,dirt,dither=blue)"   # 그라디언트 패턴 (dither=bayer는 규칙 무늬, blend=0.5는 섞이는 폭)
/bp edit set "spaced(8,glowstone)"                  # 서로 8블록보다 가깝지 않게 흩뿌리기
/bp edit set "spaced2d(6,poppy)" mask=air&above(grass_block)  # 땅 위에는 가로 거리만 재는 spaced2d
/bp edit set "height(0..10,stone,11..20,dirt)"                # 높이 구간마다 다른 패턴
```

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
      {"name": "otherwise", "type": "pattern", "fallback": "same()"}
    ],
    "body": "if($where,$paint,$otherwise)"
  }
]
```

`/bp system reload` 후 `/bp edit set paint_if(stone,dirt)`를 실행하세요. 세 번째 인자까지 준 `paint_if(stone,dirt,sand)`는 나머지 칸에 모래를 놓습니다. 마스크를 반환하려면 `type`을 `mask`로 정하고, 예를 들어 두 마스크 인자에 대한 본문을 `$a|$b`로 씁니다. 필수 인자를 앞에 두고 기본값은 `fallback`으로 지정합니다. 한 이름에는 한 정의만 등록할 수 있습니다.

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
/bp generate sphere [TAB]              # 패턴 인자 자동 완성
/bp generate sphere minecraft:oa[TAB]  # oak 관련 필터
```

### 이동 속도 권장값
- 기본: 1.0
- 빠르게: 2.0~3.0
- 매우 빠르게: 5.0~10.0
- 느리게: 0.5 (`/bp system speed 0.5`)

### 중공(Hollow) 옵션
```bash
/bp generate sphere stone 10 -h     # -h 플래그
/bp generate sphere stone 10 hollow=true # hollow=true 옵션
```

---

## 주의사항

1. `/bp edit set`은 선택 영역이나 `box=`, `at=`이 필요합니다.
2. 도형은 플레이어 위치 기준이며, 필요하면 `at=x,y,z` 옵션을 명시
3. 큰 도형은 서버에 부담을 줄 수 있으니 작은 반지름부터 시험하세요.

---

## 문제 해결

| 오류 | 해결 |
|------|------|
| "No selection" | `/bp tool give selection`으로 완드를 받은 뒤 두 모서리를 클릭 |
| "Unknown block" | `/bp generate sphere [TAB]`으로 확인 |
| 별칭 안됨 | `/bp custom alias list`로 확인 |
| 비행 느림 | `/bp system speed 3` |
| surface() 작동 안함 | WorldAwareMask — 편집 실행 시 자동 주입됨 |
