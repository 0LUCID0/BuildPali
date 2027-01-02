# 편집 · 패턴 · 마스크 가이드 (`edit` · `mask`)

`/bp edit`은 **선택 영역(또는 `box=`/`at=` 지정 범위)** 안의 블록을 채우고, 교체하고, 지형을 다듬고, 최소 광원을 자동 배치하고, 수학식·광석·동굴을 생성하는 빌드빨리의 핵심 편집 카테고리입니다. 이 문서에서는 `edit` 명령 전체의 동작 원리, **패턴 문법**, **마스크 문법(`/bp mask`)**, 실전 워크플로, 그리고 자주 발생하는 문제 해결까지 상세히 다룹니다.

<figure class="bp-shot" markdown>
![Perlin 노이즈 풍화 성벽과 블루 디더 수직 그라디언트 성문 탑](../../assets/images/shot-edit-patterns.png)
<figcaption>실제 실행 결과 — Perlin 노이즈로 풍화 처리한 성벽, <code>gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)</code>로 칠한 쌍둥이 탑, 랜턴 조명, <code>spaced2d</code> 들꽃 정원</figcaption>
</figure>

---

## 1. 편집 파이프라인과 동작 원리

빌드빨리의 모든 편집 명령은 네 단계를 거쳐 서버에서 안전하게 실행됩니다.

<figure class="bp-shot" markdown>
![편집 파이프라인: 대상 범위 -> 마스크 -> 패턴과 시드 -> 비동기 적용과 기록](../../assets/images/mask-pattern-pipeline.svg)
<figcaption>대상 범위 결정 → 전역·명령 마스크 필터링 → 결정적 패턴·시드 계산 → MSPT 예산 준수 비동기 커밋과 분기형 기록 저장</figcaption>
</figure>

1. **대상 범위 결정**: 기본적으로 현재 선택 영역(`selection`)을 사용합니다. 명령 뒤에 `box=x1,y1,z1..x2,y2,z2`를 붙이면 선택 영역을 바꾸지 않고 그 상자만, `at=x,y,z`를 붙이면 정확히 그 한 칸만 대상으로 삼습니다.
2. **마스크 필터링 (어디를 바꿀 것인가)**: 전역 마스크(`/bp mask set`)와 명령 옵션(`mask=`)을 **둘 다 만족하는 칸**만 통과합니다.
3. **패턴·시드 계산 (무엇으로 채울 것인가)**: 무작위가 포함된 패턴(`stone,dirt`, `weight`, `scatter`, `noise` 등)은 전역 난수가 아니라 **블록 좌표 `(x, y, z)`와 `seed=`의 결정적 해시**로 블록을 고릅니다. 따라서 멀티스레드 처리 순서와 무관하게 같은 위치·같은 `seed=`면 언제나 똑같은 무늬가 재현됩니다.
4. **비동기 배치와 안전 기록**: 대형 작업은 서버 틱(MSPT) 예산을 지키며 분할 적용되며, 완료 후 다른 플레이어의 최신 수정을 덮어쓰지 않는 분기형 기록(`/bp history`)에 저장됩니다.

---

## 2. 선택 편집 명령 전체 (`/bp edit`)

### 2.1 채우기 · 교체 · 형태/재질 리매핑 · 윤곽

| 명령 | 인자 및 옵션 | 동작 설명 | 대표 예시 |
|---|---|---|---|
| `/bp edit set` | `<패턴> [mask=] [box=\|at=] [seed=]` | 선택 영역 전체를 패턴으로 채움 (`air`로 비우기) | `/bp edit set stone_bricks` |
| `/bp edit replace` | `<대상마스크> <교체패턴> [mask=] [box=]` | 대상 마스크에 맞는 블록만 교체 (대상 생략 시 공기 제외 전부) | `/bp edit replace dirt\|gravel stone` |
| `/bp edit replace pairs` | `<원래1> <교체1> <원래2> <교체2> ...` | 여러 교체를 한 번의 편집·되돌리기로 일괄 적용 | `/bp edit replace pairs oak_planks spruce_planks oak_log spruce_log` |
| `/bp edit swap` | `<첫째> <둘째> [mask=] [box=]` | 두 블록 종류를 서로 맞바꿈 | `/bp edit swap oak_planks birch_planks` |
| `/bp edit remap material` | `<원래재질> <대상재질> [mask=] [box=]` | **형태(계단·반 블록·담장·문·울타리)와 방향은 유지**하고 재질 계열만 교체 | `/bp edit remap material oak spruce` |
| `/bp edit remap form` | `<원래형태> <대상형태> [mask=] [box=]` | **재질은 유지**하고 블록 형태만 변경(예: 반 블록 → 계단) | `/bp edit remap form slab stairs` |
| `/bp edit walls` | `<패턴> [mask=] [box=]` | 동·서·남·북 수직 4면 벽만 채움(천장·바닥 제외) | `/bp edit walls deepslate_bricks` |
| `/bp edit faces` | `<패턴> [mask=] [box=]` | 상·하·동·서·남·북 6면 껍질 모두 감싸기 | `/bp edit faces glass` |
| `/bp edit hollow` | `[두께 1..10] [mask=] [box=]` | 바깥 껍질 두께(기본 1)만 남기고 내부를 공기로 비움 | `/bp edit hollow 2` |
| `/bp edit center` | `<패턴> [mask=] [box=]` | 선택 영역의 기하학적 중심점(짝수 폭이면 중심 2칸)에 블록 배치 | `/bp edit center sea_lantern` |
| `/bp edit line` | `<패턴> [mask=] [box=]` | `pos1`에서 `pos2`까지 3D 직선(Bresenham) 긋기 | `/bp edit line oak_fence` |

!!! tip "`remap material`이 일반 `replace`보다 강력한 이유"
    참나무 집을 가문비나무 집으로 바꿀 때 `replace`를 쓰면 판자·통나무·계단·반 블록·울타리·문을 6번 이상 따로 교체해야 합니다. `/bp edit remap material oak spruce` 한 줄이면 해당 재질 계열의 모든 형태와 방향(`facing`, `half`, `waterlogged`)을 보존한 채 한 번에 바뀝니다.

### 2.2 지형 편집 · 표면 칠하기 · 자동 음영

| 명령 | 주요 인자·옵션 | 동작 설명 |
|---|---|---|
| `/bp edit smooth` | `[횟수] [mask=] [box=]` | 높이맵·표면 굴곡을 부드럽게 다듬기 |
| `/bp edit naturalize` | `[mask=] [box=]` | 노출된 맨 위 1칸은 잔디, 그 아래 2칸은 흙으로 자연화 |
| `/bp edit overlay` | `<패턴> [mask=] [box=]` | 각 기둥의 노출 표면 **바로 위 빈 칸**에 한 겹 덮기 |
| `/bp edit surface` | `<패턴> [depth=<n>] [mask=] [box=]` | 각 기둥의 땅 맨 위부터 `depth`칸(기본 1)을 패턴으로 다시 칠하기 |
| `/bp edit raise` / `lower` | `<높이> [edge=<n>] [mask=] [box=]` | 모든 기둥의 지표를 올리거나 내림 (`edge=4`면 경계 4칸에서 완만하게 감쇠) |
| `/bp edit flatten` | `<y> [edge=<n>] [mask=] [box=]` | 모든 기둥의 지표를 높이 `y`에 맞춤(위는 깎고 아래는 맨 위 블록으로 채움) |
| `/bp edit erode` / `fillgaps` / `morph` | `[횟수 1..5] [edge=<n>]` / — / `<깎을 면 수> <횟수> <채울 면 수> <횟수>` | 드러난 지형 침식 / 패인 곳 채우기 / 깎은 뒤 채우기 조합 |
| `/bp edit scatter` | `<패턴> [밀도 0..1, 기본 0.3] [cells=ground\|all] [edge=<n>]` | 땅 위에 흩뿌리기. `cells=all`이면 선택 영역의 모든 칸에 섞기(벽·바닥을 낡게) |
| `/bp edit green` / `flora` / `forest` | `— / [밀도] / [종류] [밀도]` | 흙을 잔디로 / 풀·꽃 심기 / 나무 심기 |
| `/bp edit snow` / `snowsmooth` / `thaw` | `[횟수]` | 눈 덮기 / 쌓인 눈 층을 8단계 높이로 매끄럽게 / 눈·얼음 녹이기 |
| `/bp edit fall` / `noise` / `biome set` | — / `<타입> [스케일]` / `<바이옴>` | 떠 있는 블록 중력 낙하 / 노이즈 높이 변형 / 선택 영역 바이옴 지정 |
| `/bp edit autoshade` | `<어두운..밝은 팔레트> [빛 방향]` | 표면 법선과 빛 방향 각도에 따라 어두운 블록부터 밝은 블록까지 자동 음영 칠하기 |

한 줄씩 골라 쓰세요. 침식과 채우기를 합칠 때는 깎을 면 수와 횟수, 키울 면 수와 횟수를 차례로 적습니다. 음영 팔레트는 어두운 순서로 씁니다.

```text
/bp edit smooth 2
/bp edit naturalize
/bp edit overlay moss_carpet
/bp edit surface dirt depth=2
/bp edit raise 3 edge=4
/bp edit lower 2
/bp edit flatten 64
/bp edit erode 2
/bp edit fillgaps
/bp edit morph 3 1 4 1
/bp edit scatter poppy 0.3
/bp edit green
/bp edit flora 0.1
/bp edit forest oak 0.05
/bp edit snow
/bp edit snowsmooth 2
/bp edit thaw
/bp edit fall
/bp edit noise perlin 1
/bp edit biome set forest
/bp edit autoshade black_concrete,gray_concrete,white_concrete up
```

### 2.3 이동 · 쌓기 · 복제 · 제자리 변형

| 명령 | 주요 인자·옵션 | 동작 설명 |
|---|---|---|
| `/bp edit move` | `<거리> [방향] [-a] [-s] [-e] [mask=] [box=]` | 선택 영역을 지정 방향으로 이동(원래 자리는 공기, 생략 시 바라보는 방향) |
| `/bp edit stack` | `<횟수> [방향] [-s] [-e] [mask=] [box=]` | 선택 영역 전체를 인접하게 N번 반복 쌓기(다리·성벽·기둥 반복에 최적) |
| `/bp edit clone` | `<거리> [방향] [-s] [-e] [mask=] [box=]` | 원본을 유지한 채 지정 거리만큼 복제 |
| `/bp edit extrude` | `<거리> [방향] [box=]` | 면을 바깥으로 밀어내거나 음수로 안쪽을 깎아내기 |
| `/bp edit rotate` | `<각도> [축 x\|y\|z] [displays=true]` | 선택 영역을 제자리에서 회전 (`displays` 옵션으로 임의 각도 블록 디스플레이 변환 가능) |
| `/bp edit flip` | `[축 x\|y\|z]` | 선택 영역을 제자리에서 반전(계단·문 방향 자동 반전) |
| `/bp edit deform` | `<수학식> [raw=true] [origin=true]` | 좌표를 수식으로 왜곡(기본은 -1..1 정규화 좌표, `raw=true`면 월드 블록 좌표) |
| `/bp edit distort` / `shatter` | `<크기> <세기>` / `<조각수> <균열폭>` | 부드러운 3D 노이즈 일그러뜨리기 / 금이 간 파편 조각으로 깨뜨리기 |
| `/bp edit update` | `[shapes\|physics]` | 울타리·유리판·계단 연결 모양 갱신(`shapes`) 또는 물·모래 물리 갱신(`physics`) |
| `/bp edit regenerate` | `[box=]` | 현재 월드 시드 기준 원래 자연 지형으로 선택 영역 복원 |

이동·쌓기·복제에서 `-s`는 선택도 옮기고 `-e`는 엔티티도 포함합니다. 이동의 `-a`는 공기를 건너뜁니다. 아래는 각각 독립된 예시입니다.

```text
/bp edit move 5 east -a
/bp edit stack 3 up -s
/bp edit clone 12 north -e
/bp edit extrude 2 up
/bp edit rotate 90 y
/bp edit flip x
/bp edit deform "y-=0.2"
/bp edit distort 8 2
/bp edit shatter 6 1
/bp edit update shapes
/bp edit update physics
/bp edit regenerate
```

### 2.4 자동 최소 광원 배치와 조명 (`/bp edit light`)

빌드빨리의 광원 배치 엔진은 단순 격자 배치가 아니라 **실제 마인크래프트 블록 빛 감쇠(맨해튼 거리 전파 + 벽 가림)**를 계산한 뒤, 목표 밝기를 만족하는 **가장 적은 수의 광원 위치**를 집합 덮개(Set Cover)로 찾아냅니다.

=== "명령어 (/bp)"

    ```bash
    # 1. 현재 선택 영역에서 목표 밝기보다 어두운 칸을 세고 위치를 표시
    /bp edit light dark

    # 2. 최소 개수의 랜턴을 자동 배치해 어두운 칸 제거 (되돌리기 가능)
    /bp edit light place lantern

    # 3. 수동 조명 편집 및 조명 엔진 재계산
    /bp edit light block 15
    /bp edit light sky 15
    /bp edit light clear
    /bp edit light relight
    ```

=== "에디터 GUI"

    - 좌측 도크 또는 명령 팔레트(++ctrl+p++)에서 **광원 배치**를 열어 목표 밝기(예: 몬스터 스폰 방지 1 이상, 밝은 실내 8 이상)와 광원 블록을 고르고 바로 미리보기·적용할 수 있습니다.

### 2.5 수학식 생성 · 광석 · 노이즈 동굴

```bash
# 선택 영역 중심 기준 상대 좌표 (x, y, z) 수학식 — 공백이 있으면 큰따옴표로 묶기
/bp edit generate stone "x**2 + y**2 + z**2 < 100"                  # 반지름 10 구
/bp edit generate stone "y < sin(x/5)*5 + cos(z/5)*5"               # 물결 지붕
/bp edit generate stone "y < tan(deg(30))*x"                        # 30도 경사면 (deg/rad 지원)
/bp edit generate stone "simplex(x/12,y/12,z/12) > 0.5"             # 3D 심플렉스 노이즈 동굴/바위

# 월드 상태를 직접 읽는 is('마스크', dx, dy, dz) 함수 (오프셋 생략 시 현재 칸)
/bp edit generate oak_leaves "is('air') && is('notair()',0,-1,0) && simplex(x/4,y/4,z/4) > 0.6"

# 광맥과 오버월드 8종 광석 자연 분포
/bp edit ore diamond_ore 6 10                                        # 지름 6 광맥 10개
/bp edit ore weight(3,iron_ore),copper_ore 8 20
/bp edit ores                                                        # 높이별 자연 분포대로 일괄 배치
/bp edit ores ground=stone|deepslate

# 노이즈 동굴 파기 (밀도 0..1, 기본 0.5)
/bp edit caves 0.45 seed=42
```

---

## 3. 패턴 문법 완전 레퍼런스

블록을 놓는 모든 카테고리(`edit`, `generate`, `near`, `tool brush`)에서 동일한 패턴 문법을 씁니다.

### 3.1 기본 문법과 확률 분포

| 문법 | 예시 | 동작 및 주의사항 |
|---|---|---|
| 단일 블록 · 상태 | `stone`, `minecraft:oak_stairs[facing=north,half=top]` | 지정 블록과 상태 배치 |
| 블록 태그 | `#planks`, `#wool` | 태그 안의 모든 블록을 균등 확률로 배치 |
| 균등 혼합 (`,`) | `stone,andesite,cobblestone` | 나열한 패턴을 같은 비율로 무작위 선택 |
| 가중치 혼합 | `weight(5,stone_bricks),weight(2,mossy_stone_bricks),cracked_stone_bricks` | 가중치 비율(5:2:1)로 무작위 선택 |
| 정확한 칸 수 | `exact(stone,weight(3,dirt))` | 확률 편차 없이 전체 칸의 정확히 25%·75% 개수를 무작위 배치(브러시 불가) |
| 상태 일부 무작위 | `anystate(oak_stairs[half=bottom])` | 적은 속성(`half=bottom`)은 고정하고 나머지(`facing`, `shape`)를 무작위화 |
| 시드 고정 | `... seed=42` | 같은 위치·시드면 재실행해도 동일한 무늬 재현 (생략 시 결과 메시지에 사용된 시드 출력) |

### 3.2 패턴 함수

| 함수 | 문법과 예시 | 설명 |
|---|---|---|
| `noise` | `noise(perlin,stone,andesite,cobblestone,size=8)` | 3D 노이즈(`perlin`, `simplex`, `ridged`, `voronoi`) 기반 자연스러운 덩어리 분포 |
| `gradient` | `gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)` | 축(`x`, `y`, `z`) 방향 그라디언트. `generate path line`에서는 `path`로 길을 따라. `dither=blue\|bayer`, `blend=0..1` 지원 |
| `height` | `height(-60..0,deepslate,1..64,stone,65..120,calcite)` | 월드 Y 좌표 구간별 패턴 분기 |
| `if` | `if(surface(),grass_block,stone)` | 첫째 인자 마스크가 참이면 둘째 패턴, 거짓이면 셋째 패턴 배치 |
| `keep` | `keep(#terracotta)` | 기존 블록의 상태 속성(방향·물잠김 등)을 유지한 채 블록 종류만 교체 |
| `spaced` / `spaced2d` | `spaced(8,glowstone)` / `spaced2d(4,poppy,dandelion)` | 서로 지정 거리(3D 또는 가로 2D)보다 가깝지 않게 흩뿌림 |
| `surfacelayer` | `surfacelayer(2,grass_block)` | 노출된 표면부터 아래 `n`칸까지만 패턴 적용 |
| `biomesurface` | `biomesurface()` | 현재 위치 바이옴의 자연 지표 블록 |
| `clipboard` | `clipboard()` | 클립보드 내용을 3D 타일처럼 반복 패턴으로 사용 |
| `same` / `hand` / `offhand` | `same()`, `hand()`, `offhand()` | 현재 블록 유지 / 오른손 블록 / 왼손 블록 |
| `pos1` | `pos1([facing=east])` | `pos1` 위치 블록(블록 엔티티 포함)을 가져오되 지정 상태만 덮어쓰기 |

### 3.3 표지판과 SNBT 블록 엔티티 패턴

```bash
# 번호가 순서대로 적힌 표지판 (exact로 감싸면 번호마다 정확히 한 칸씩)
/bp edit set "exact(sign(oak_sign,'No. $i',i=1..20))"

# 층·호수 2중 조합을 cycle()로 순서대로 배치 (뒤쪽 변수 r이 먼저 증가)
/bp edit set "cycle(sign(oak_sign,'$f층 $r호',f=1..4,r=1..5))"

# 조건이 있는 조합 (where=로 특정 번호 제외)
/bp edit set "cycle(sign(oak_sign,'$f-$r',f=1..4,r=1..$f,where=$r!=3))"

# SNBT 데이터와 칸마다 무작위 값 pick()
/bp edit set "nbt(chest,'{Lock:\"$k\"}',k=pick(red,blue,gold))"
```

---

## 4. 마스크 문법 완전 레퍼런스 (`/bp mask`)

마스크는 **"어느 칸을 바꿀 것인가"**를 결정하는 불리언 조건식입니다.

### 4.1 연산자와 우선순위

연산자는 **기호 하나에 뜻 하나** 규칙을 따르며, 우선순위는 **`!` (최고) → `&` → `^` → `|` (최저)** 순서입니다. 괄호 `( )`로 순서를 명시할 수 있습니다.

| 기호 | 논리 연산 | 예시 | 뜻 |
|---|---|---|---|
| `!` | NOT | `!air` | 공기가 아닌 모든 블록 |
| `&` | AND | `solid()&y(64..)` | 고체이면서 Y가 64 이상인 칸 |
| `^` | XOR | `stone^y(..60)` | 둘 중 하나만 참인 칸 |
| `\|` | OR | `stone\|cobblestone\|andesite` | 셋 중 하나에 해당하는 칸 |

!!! warning "패턴과 마스크의 구분자 차이"
    - **패턴**에서 여러 블록을 섞을 때는 **쉼표(`,`)**: `stone,dirt`
    - **마스크**에서 여러 블록 중 하나를 고를 때는 **세로줄(`|`)**: `stone|dirt`
    - WorldEdit 표기(`>stone`, `#solid`, `%50`)를 `/bp`에 직접 입력하면 거절하면서 정확한 빌드빨리 문법(`above(stone)`, `solid()`, `chance(0.5)`)을 함께 알려 줍니다.

### 4.2 마스크 함수 전체 목록

| 분류 | 함수 | 예시 및 설명 |
|---|---|---|
| **블록·상태·정규식** | `<블록>`, `#<태그>`, `[<속성>]`, `regex('<식>')` | `oak_stairs[facing=north]`, `[waterlogged]`, `regex('.*:.*_stairs')` |
| **기본 속성** | `notair()` `air()` `solid()` `fullcube()` `liquid()` `natural()` `ores()` `logs()` `leaves()` `hotbar()` `region()` | 빈 칸 제외, 고체, 완전 육면체, 광석·원목·잎·핫바 블록, 현재 선택 안쪽 |
| **위치·표면·바이옴** | `surface()` `wall()` `underground()` `y(a..b)` `axis(x\|y\|z)` `biome(<id>)` | 공기와 맞닿은 표면, 옆면이 드러난 벽, 드러나지 않은 땅속 블록, 높이 구간(양 끝 포함), 바이옴 |
| **이웃 관계** | `above(<m>)` `below(<m>)` `offset(dx,dy,dz,<m>)` `touching(<m>,a..b)` `beside(<m>,a..b)` `around(<m>,a..b)` `near(<m>,r)` | 위·아래·임의 오프셋·6면 접촉 개수·수평 4면·모서리 포함 26칸·반경 `r` 이내 |
| **지형·조명·확률·식** | `angle(a..b)` `surfaceangle(a..b)` `brightness(a..b[,sky])` `chance(p)` `noise(종류,a..b,size=n)` `expr(<식>)` | 경사각(도), 블록·하늘 밝기(0..15), 확률(0..1 또는 `percent(50)`), 노이즈, 수학식 |

### 4.3 전역 마스크 (`/bp mask`)

=== "명령어 (/bp)"

    ```bash
    /bp mask set !air&surface()          # 모든 편집·브러시에 적용되는 대상 마스크
    /bp mask set none                    # 전역 대상 마스크 해제
    /bp mask source solid()              # 브러시가 읽는 소스 마스크 (불일치 블록은 공기로 간주)
    /bp mask transform none              # 모든 편집·브러시의 쓰기 좌표 변환
    /bp mask texture #wool|#terracotta   # 색 기반 패턴이 선택할 수 있는 블록 제한
    ```

=== "에디터 GUI"

    - 좌측 도크의 **전역 마스크** 칸이나 하단 상태바의 **마스크 위젯**을 클릭해 설정합니다.
    - 기본 화면에서는 블록을 칩으로 골라 `고른 것만 / 고른 것 빼고`를 지정하고, `고급`을 펼치면 마스크 함수식을 직접 입력할 수 있습니다.

---

## 5. `box=` · `at=` · `for=` 고급 자동화 편집

선택 영역을 건드리지 않고 한 줄로 정밀한 구조를 생성·반복할 수 있습니다.

```bash
# 1. 현재 선택 영역을 유지한 채 임시 상자만 채우기
/bp edit set stone_bricks box=pos1..10,70,20

# 2. for=로 계단 10칸을 한 번에 배치 (전체가 되돌리기 1회)
/bp edit set stone_bricks at=$i,63+$i,0 for=(i=1..10)  # (1)!

# 3. 반복과 조건(where=)으로 가운데 문이 비워진 기둥 열 만들기
/bp generate cylinder quartz_pillar 1 8 at=$i*6,64,0 for=(i=1..9,where=$i!=5)
```

1. `for=`는 최대 4,096회까지 반복하며, 어느 한 줄이라도 좌표나 값이 잘못되면 아무 블록도 놓지 않고 오류 줄을 즉시 알려 줍니다.

---

## 6. 실전 워크플로: 성문과 풍화 성벽 한 번에 완성하기

상단 쇼케이스 스크린샷의 성문 구조를 만드는 전체 순서입니다.

```bash
# 1. 중앙 성벽 영역에 Perlin 노이즈로 풍화 석조 벽 세우기
/bp edit set "noise(perlin,stone_bricks,mossy_stone_bricks,cracked_stone_bricks,cobblestone,size=5)" box=100,64,100..132,74,102 seed=108

# 성문을 낼 일곱 칸 비우기
/bp edit set air box=113,64,100..119,70,102

# 2. 좌·우 쌍둥이 탑에 아래→위 블루 디더 그라디언트 입히기
/bp edit set "gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)" box=98,64,98..104,82,104 seed=12
/bp edit set "gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)" box=128,64,98..134,82,104 seed=12

# 3. 성벽 꼭대기에 6칸 간격으로 랜턴 올리기
/bp edit set lantern box=101,75,101..131,75,101 mask=expr(x%6==0)

# 4. 앞마당 잔디 위 공기 칸에만 들꽃을 3칸 이상 간격으로 심기
/bp edit set "spaced2d(3,poppy,dandelion,cornflower,azure_bluet)" box=100,64,104..132,64,120 mask=air&above(grass_block) seed=7
```

---

## 7. 자주 겪는 문제 해결

??? warning "`/bp edit` 명령을 실행했는데 블록이 하나도 바뀌지 않아요"
    전역 마스크(`/bp mask set`)가 켜져 있어 현재 선택 영역과 겹치는 칸이 없을 가능성이 높습니다. 하단 상태바의 마스크 표시를 확인하거나 `/bp mask set none`으로 전역 마스크를 해제한 뒤 다시 실행하세요.

??? warning "`mask=stone,dirt`가 문법 오류로 거절돼요"
    마스크에서는 쉼표(`,`) 대신 세로줄(`|`)을 씁니다. `mask=stone|dirt`로 바꾸면 정상 동작합니다.

??? warning "패턴에 공백이나 괄호가 들어가면 인자가 잘려요"
    공백이 포함된 수학식(`"y < sin(x/5)*5"`)이나 긴 패턴 함수(`"noise(perlin,stone,dirt,size=8)"`)는 큰따옴표(`"..."`)로 감싸서 넘기세요.

---

## 관련 가이드

- [선택 영역 가이드](SELECTION_GUIDE.md) — `edit`의 대상 영역 지정과 물리 검사
- [주변 즉시 편집 가이드](NEAR_GUIDE.md) — 선택 영역 없이 내 주변 반경에 바로 편집
- [브러시·도구 가이드](BRUSH_GUIDE.md) — 패턴·마스크를 마우스 클릭으로 연속 칠하기
- [명령어 종합 예시](COMMAND_GUIDE.md) — 사용자 정의 함수(`config/buildpali/functions.json`) 작성법
