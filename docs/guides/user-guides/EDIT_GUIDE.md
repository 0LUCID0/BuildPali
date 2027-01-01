# 편집 · 패턴 · 마스크 가이드 (`edit` · `mask`)

`/bp edit`은 **선택 영역(또는 `box=`/`at=` 지정 범위)** 안의 블록을 채우고, 바꾸고, 깎고, 옮기고, 밝히는 빌드빨리의 핵심 편집 카테고리입니다. 이 문서에서는 `edit` 명령 전체, **패턴 문법**, 그리고 **마스크 문법(`/bp mask`)**을 함께 다룹니다.

<figure class="bp-shot" markdown>
![Perlin 노이즈 석조 벽과 수직 블루 디더 그라디언트 탑](../../assets/images/shot-edit-patterns.png)
<figcaption>실제 실행 결과 — Perlin 노이즈로 풍화 처리한 성벽과 <code>gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)</code>로 칠한 쌍둥이 탑</figcaption>
</figure>

<figure class="bp-shot" markdown>
![편집 파이프라인: 대상 범위 -> 마스크 -> 패턴과 시드 -> 비동기 적용과 기록](../../assets/images/mask-pattern-pipeline.svg)
<figcaption>마스크가 "어디를 바꿀지" 거르고, 패턴이 "무엇으로 채울지" 계산하며, 모든 결과는 분기형 기록에 안전하게 저장됩니다</figcaption>
</figure>

---

## 1. 선택 편집의 다섯 갈래 (`/bp edit`)

### 1.1 채우기 · 교체 · 윤곽

| 명령 | 역할 | 예시 |
|---|---|---|
| `/bp edit set <패턴>` | 선택 영역을 패턴으로 채우기 (`air`로 비우기) | `/bp edit set stone_bricks` |
| `/bp edit replace <대상> <교체>` | 마스크에 맞는 블록만 교체 | `/bp edit replace dirt,cobblestone stone` |
| `/bp edit replace pairs <쌍...>` | 여러 교체를 한 번에 실행 | `/bp edit replace pairs oak_planks spruce_planks oak_log spruce_log` |
| `/bp edit swap <첫째> <둘째>` | 두 블록 종류를 서로 맞바꾸기 | `/bp edit swap oak_planks birch_planks` |
| `/bp edit remap material <원래> <대상>` | 형태(계단·반 블록·담장)는 유지하고 재질만 바꾸기 | `/bp edit remap material oak spruce` |
| `/bp edit remap form <원래> <대상>` | 재질은 유지하고 형태만 바꾸기(반 블록 → 계단 등) | `/bp edit remap form slab stairs` |
| `/bp edit walls <패턴>` | 수직 4면 벽만 채우기 | `/bp edit walls deepslate_bricks` |
| `/bp edit faces <패턴>` | 상하·좌우·앞뒤 6면 껍질만 채우기 | `/bp edit faces glass` |
| `/bp edit hollow [두께]` | 안쪽을 비워 껍질만 남기기(두께 1~10, 기본 1) | `/bp edit hollow 2` |
| `/bp edit center <패턴>` | 선택 영역 정중앙에 블록 놓기 | `/bp edit center glowstone` |
| `/bp edit line <패턴>` | `pos1`에서 `pos2`까지 직선 긋기 | `/bp edit line oak_fence` |

### 1.2 지형 편집과 표면 꾸미기

| 명령 | 역할 | 예시 |
|---|---|---|
| `/bp edit smooth [횟수]` | 지형 굴곡 부드럽게 다듬기 | `/bp edit smooth 3` |
| `/bp edit naturalize` | 맨 위 1칸 잔디, 그 아래 2칸 흙으로 자연화 | `/bp edit naturalize` |
| `/bp edit overlay <패턴>` | 노출된 표면 바로 위 한 칸 덮기 | `/bp edit overlay moss_carpet` |
| `/bp edit surface <패턴> [depth=<n>]` | 땅 위부터 `depth`칸(기본 1)을 다시 칠하기 | `/bp edit surface sandstone depth=3` |
| `/bp edit raise <높이>` / `lower <높이>` | 기둥마다 지표 올리기/내리기 (`edge=`로 경계 완화) | `/bp edit raise 4 edge=3` |
| `/bp edit flatten <y>` | 모든 기둥의 땅을 높이 `y`에 맞추기 | `/bp edit flatten 64 edge=4` |
| `/bp edit erode [횟수]` / `dilate` / `morph` | 침식(1~5회), 패인 곳 메우기, 깎은 뒤 채우기 | `/bp edit erode 2 edge=2` |
| `/bp edit scatter <패턴> <밀도>` / `splatter` | 지표 위에 흩뿌리기 / 블록 사이에 무작위 튀기기 | `/bp edit scatter poppy,dandelion 0.15` |
| `/bp edit green` / `flora` / `forest` | 흙을 잔디로, 풀·꽃 심기, 나무 심기 | `/bp edit forest oak 0.08` |
| `/bp edit snow` / `snowsmooth` / `thaw` | 눈 덮기, 눈 층 다듬기, 눈·얼음 녹이기 | `/bp edit snowsmooth 2` |
| `/bp edit fall` / `noise` / `biome set` | 중력 낙하, 노이즈 굴곡, 선택 영역 바이옴 변경 | `/bp edit biome set cherry_grove` |
| `/bp edit autoshade <팔레트> <빛>` | 빛 방향에 따라 어두운 블록부터 자동 음영 칠하기 | `/bp edit autoshade blackstone,deepslate,stone,calcite 1,2,1` |

### 1.3 이동 · 쌓기 · 복제 · 제자리 변형

| 명령 | 역할 | 예시 |
|---|---|---|
| `/bp edit move <거리> [방향]` | 선택 영역을 지정 방향으로 이동(원래 자리는 공기) | `/bp edit move 5 up` |
| `/bp edit stack <횟수> [방향]` | 선택 영역을 지정 방향으로 반복 쌓기 | `/bp edit stack 4 north` |
| `/bp edit clone <횟수> [방향]` | 원본을 남긴 채 복사해 배치 | `/bp edit clone 3 east` |
| `/bp edit extrude <거리> [방향]` | 면 밀어내기(음수면 안쪽으로 깎기) | `/bp edit extrude 3 up` |
| `/bp edit rotate <각도> [축]` | 선택 영역 제자리 회전(`displays`로 자유 각도 디스플레이 변환) | `/bp edit rotate 90 y` |
| `/bp edit flip [축]` | 선택 영역 제자리 뒤집기 | `/bp edit flip x` |
| `/bp edit deform <수식>` | 좌표 수학식으로 선택 영역 비틀기(`raw=true`, `origin=true`) | `/bp edit deform "y -= 0.2*sin(x*3)"` |
| `/bp edit distort <크기> <세기>` / `shatter` | 부드러운 노이즈 일그러뜨리기 / 금이 간 조각으로 깨뜨리기 | `/bp edit shatter 8 2` |
| `/bp edit update [shapes\|physics]` | 울타리·계단 모양 재연결 또는 물리 갱신 | `/bp edit update shapes` |
| `/bp edit regenerate` | 선택 영역을 월드 시드 기준 원래 지형으로 복원 | `/bp edit regenerate` |

### 1.4 광원 배치와 조명 (`/bp edit light`)

실제 마인크래프트 빛 전파 계산을 사용해 **목표 밝기를 만족하는 가장 적은 수의 광원**을 자동으로 찾습니다.

```bash
# 어두운 칸(블록 빛 7 이하) 수 확인 및 표시
/bp edit light dark

# 최소 광원으로 선택 영역을 밝히기 (되돌리기 가능)
/bp edit light place lantern

# 블록 빛·하늘 빛 직접 설정 및 초기화
/bp edit light block 15
/bp edit light sky 15
/bp edit light clear

# 선택 영역 조명 다시 계산
/bp edit light relight
```

### 1.5 수학식 생성 · 광석 · 동굴

```bash
# 수학식 (x, y, z는 선택 영역 중심 기준 상대 좌표, 공백이 있으면 따옴표)
/bp edit generate stone "x**2 + y**2 + z**2 < 100"
/bp edit generate stone "y < sin(x/5)*5"
/bp edit generate stone "simplex(x/12,y/12,z/12) > 0.5"

# 월드 상태를 읽는 is('마스크', dx, dy, dz) 함수
/bp edit generate oak_leaves "is('air') && is('existing()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"

# 광맥과 자연 광석 분포
/bp edit ore diamond_ore 6 10
/bp edit ores

# 노이즈 동굴 파기 (밀도 0..1, seed=로 재현)
/bp edit caves 0.5 seed=42
```

!!! tip "선택 영역을 건드리지 않고 편집하기 (`box=` · `at=` · `for=`)"
    거의 모든 `/bp edit` 명령은 `box=x1,y1,z1..x2,y2,z2` 또는 `at=x,y,z` 옵션을 받아 현재 선택 영역을 바꾸지 않고 즉석 편집할 수 있습니다. `for=(i=1..10)`을 붙이면 여러 칸을 한 번의 되돌리기로 반복 실행합니다.
    ```bash
    /bp edit set stone box=pos1..10,70,20
    /bp edit set stone at=$i,63+$i,0 for=(i=1..10)
    ```

---

## 2. 패턴 문법 (놓을 블록 표현하기)

블록을 놓는 모든 명령(`edit`, `generate`, `near`, `tool brush`)은 단일 블록 대신 **패턴**을 받습니다.

### 기본 패턴과 확률·정확한 비율

| 문법 | 예시 | 뜻 |
|---|---|---|
| 단일 블록 / 태그 | `stone`, `minecraft:oak_log`, `#planks` | 해당 블록 또는 태그 |
| 균등 혼합 | `stone,andesite,cobblestone` | 각 칸마다 동일한 확률로 선택 |
| 가중치 혼합 | `weight(3,stone),weight(2,andesite),dirt` | 비율(3:2:1)로 무작위 배치 |
| 정확한 칸 수 | `exact(stone,weight(3,dirt))` | 전체 칸 중 정확히 1:3 개수로 무작위 배치(브러시 제외) |
| 일부 상태만 무작위 | `anystate(oak_stairs[half=bottom])` | 적은 속성은 고정, 나머지 방향·모양은 무작위 |
| 시드 고정 | `/bp edit set stone,dirt seed=42` | 같은 위치·시드면 언제나 동일한 무늬 재현 |

### 패턴 함수

| 함수 | 예시 | 뜻 |
|---|---|---|
| `clipboard()` | `clipboard()` | 클립보드의 블록을 공간 반복 패턴으로 사용 |
| `existing()` | `if(y(64..),stone,existing())` | 원래 있던 블록을 그대로 유지 |
| `hand()` / `offhand()` | `hand()` | 주로 쓰는 손 / 왼손에 든 블록 |
| `pos1([상태])` | `pos1([facing=east])` | `pos1` 위치 블록을 복사하되 일부 상태만 덮어쓰기 |
| `keep(<패턴>)` | `keep(#terracotta)` | 기존 블록의 방향·속성 상태를 유지한 채 블록 종류만 교체 |
| `biomesurface()` | `biomesurface()` | 현재 바이옴의 자연 표면 블록 |
| `surfacelayer(n,패턴)` | `surfacelayer(2,grass_block)` | 노출 표면부터 아래 `n`칸까지만 패턴 적용 |
| `noise(종류,패턴...,size=n)` | `noise(perlin,stone,dirt,grass_block,size=20)` | 3D 노이즈 기반 자연스러운 분포 |
| `gradient(축,패턴...,dither=blue)` | `gradient(y,deepslate,stone,calcite,dither=blue)` | 축 방향 그라디언트(`dither=blue\|bayer`, `blend=0.5`) |
| `spaced(거리,패턴)` / `spaced2d(거리,패턴)` | `spaced2d(6,poppy)` | 서로 지정 거리 이상 띄워 배치 |
| `height(구간,패턴,...)` | `height(0..10,deepslate,11..64,stone)` | Y 높이 구간별 다른 패턴 |
| `if(마스크,참패턴,거짓패턴)` | `if(surface(),grass_block,stone)` | 조건에 따라 패턴 분기 |

### 데이터가 든 표지판·SNBT 패턴

```bash
# 번호가 순서대로 적힌 표지판 (exact로 감싸면 번호마다 정확히 1개씩)
/bp edit set "exact(sign(oak_sign,'No. $i',i=1..20))"

# 층·호수 조합을 linear로 순서대로 배치
/bp edit set "linear(sign(oak_sign,'$f층 $r호',f=1..4,r=1..5))"

# SNBT 데이터와 칸마다 무작위 값 pick()
/bp edit set "nbt(chest,'{Lock:\"$k\"}',k=pick(red,blue))"
```

---

## 3. 마스크 문법 (바꿀 칸 거르기)

마스크는 **"어느 칸을 바꿀 것인가"**를 정하는 조건식입니다. 개별 명령의 `mask=` 옵션과 `/bp mask` 전역 설정에서 같은 문법을 씁니다.

### 논리 연산자

| 연산자 | 뜻 | 예시 |
|---|---|---|
| `\|` | OR (둘 중 하나) | `stone\|dirt` |
| `&` | AND (둘 다 만족) | `existing()&y(64..)` |
| `!` | NOT (아닌 것) | `!air` |
| `^` | XOR (둘 중 하나만) | `stone^y(..60)` |
| `( )` | 우선순위 묶기 | `(stone\|cobblestone)&surface()` |

!!! warning "쉼표(`,`)가 아니라 세로줄(`|`)을 씁니다"
    빌드빨리 정식 문법에서는 **기호 하나에 뜻 하나**를 지킵니다. 패턴에서 섞기는 쉼표(`,`), 마스크에서 OR은 세로줄(`|`), AND는 `&`입니다. WorldEdit 식 표기(`>stone`, `#solid`, `%50`)를 입력하면 빌드빨리가 정식 표기로 바꾸는 안내를 함께 보여 줍니다.

### 자주 쓰는 마스크 함수

| 분류 | 함수와 예시 | 설명 |
|---|---|---|
| **블록·상태·태그** | `stone`, `#logs`, `oak_stairs[facing=north]`, `[waterlogged]`, `regex('.*:.*_stairs')` | 블록 ID, 블록 태그, 상태 일치, 정규식 |
| **기본 상태** | `existing()`, `air()`, `solid()`, `fullcube()`, `liquid()`, `natural()`, `ores()`, `logs()`, `leaves()`, `hotbar()`, `region()` | 빈 칸 제외, 고체, 완전 육면체, 자연 블록 등 |
| **표면·위치** | `surface()`, `wall()`, `underground()`, `y(64..128)`, `axis(y)`, `biome(desert)` | 공기 노출면, 벽면, 지하, 높이 구간, 바이옴 |
| **이웃 조건** | `above(stone)`, `below(air)`, `offset(0,-1,0,grass_block)`, `touching(water,1..3)`, `beside(stone,1..4)`, `around(stone,14..26)`, `near(water,3)` | 위·아래·오프셋·면 접촉·모서리 포함 26칸·반경 내 조건 |
| **지형·밝기·확률** | `angle(40..50)`, `brightness(0..7)`, `brightness(15..15,sky)`, `chance(0.5)`, `noise(simplex,0.3..0.7,size=16)`, `expr(y>64 && x<10)` | 경사각, 블록·하늘 빛, 확률, 노이즈, 수학식 |

---

## 4. 전역 마스크 (`/bp mask`)

매 명령마다 `mask=`를 반복해 붙이기 번거로울 때 세션 전역 필터를 켜 둡니다.

=== "명령어 (/bp)"

    ```bash
    # 모든 편집과 브러시에 적용되는 대상 마스크 (맞는 칸만 바뀜)
    /bp mask set !air&surface()
    /bp mask set none                    # 해제

    # 브러시가 읽는 소스 마스크 (맞지 않는 블록은 공기로 취급)
    /bp mask source solid()
    /bp mask source none

    # 모든 편집과 브러시의 쓰기 좌표 변환
    /bp mask transform none

    # 색 기반 패턴이 고를 수 있는 블록 제한
    /bp mask texture #wool|#terracotta
    ```

=== "에디터 GUI"

    - 좌측 도크 하단의 **전역 마스크** 또는 하단 상태바의 **마스크 위젯**을 클릭해 설정합니다.
    - 기본 화면에서는 블록을 칩으로 고르고 `고른 것만 / 고른 것 빼고`를 선택하며, 고급 칸에서는 `!air&surface()` 같은 마스크 식을 직접 입력할 수 있습니다.

---

## 5. 실전 건축 레시피

### 레시피 1: 상단 이미지의 풍화 성벽 + 블루 디더 그라디언트 탑 만들기

```bash
# 풍화된 석조 성벽 (Perlin 노이즈 + 시드 고정)
/bp edit set "noise(perlin,stone_bricks,mossy_stone_bricks,cracked_stone_bricks,cobblestone,size=5)" seed=108  # (1)!

# 아래는 어둡고 위로 갈수록 밝아지는 블루 디더 그라디언트 탑
/bp edit set "gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)" seed=12  # (2)!
```

1. `size=5`는 약 5블록 폭의 자연스러운 덩어리 무늬를 만들고, `seed=108`은 동일한 결과를 재현합니다.
2. `dither=blue`는 경계선이 인위적이지 않게 블루 노이즈로 자연스럽게 섞어 줍니다.

### 레시피 2: 건물 전체를 참나무에서 가문비나무로(계단·반 블록·문 모양 유지)

```bash
/bp edit remap material oak spruce
```

### 레시피 3: 동굴 바닥만 어두운 곳을 찾아 최소 광원으로 밝히기

```bash
/bp edit light dark
/bp edit light place lantern
```

### 레시피 4: 잔디 위 공기 한 칸에만 들꽃 간격 맞춰 뿌리기

```bash
/bp edit set "spaced2d(4,poppy,dandelion,cornflower)" mask=air&above(grass_block) seed=7
```

---

## 관련 가이드

- [선택 영역 가이드](SELECTION_GUIDE.md) — `edit`의 대상이 되는 선택 영역 지정
- [주변 즉시 편집 가이드](NEAR_GUIDE.md) — 선택 영역 없이 주변 반경에 바로 편집
- [브러시·도구 가이드](BRUSH_GUIDE.md) — 패턴·마스크를 마우스 클릭으로 칠하기
- [명령어 종합 예시](COMMAND_GUIDE.md) — 사용자 정의 함수(`functions.json`) 상세
