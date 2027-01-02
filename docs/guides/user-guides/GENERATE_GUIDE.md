# 생성 가이드 (`generate`)

`/bp generate`는 선택 영역 없이도 **한 기준점(`at=`, 생략 시 배치 위치)**에 3D 도형 9종과 노이즈 덩어리, 단층·다층·원형 미로, 3D 곡선·곡면, 사진·지도 픽셀아트, 높이맵, 나무, 바닐라 지형지물·구조물, 3D 블록 글자, 절차적 지형을 만들어 내는 카테고리입니다.

<figure class="bp-shot" markdown>
![generate 명령으로 만든 원형 미로, 석영 토러스, 사암 피라미드, 구리 원뿔, 유리 돔](../../assets/images/shot-generate-shapes.png)
<figcaption>실제 실행 결과 — 원형 미로(정답 카펫·금 블록 목표), 서 있는 석영 토러스, 사암 피라미드, 구리 원뿔, 속 빈 하늘색 유리 돔</figcaption>
</figure>

---

## 1. 기본 3D 도형 9종 + 노이즈 덩어리

모든 도형 명령은 첫 인자로 단일 블록, 패턴(`weight(3,stone),andesite`), `$변수`를 받으며, 아래 공통 옵션을 조합해 자유롭게 배치·기울기·비율을 조절할 수 있습니다.

### 공통 도형 옵션

| 옵션 | 형식 | 기본값 | 설명 |
|---|---|---|---|
| `-h` / `hollow=true` | 플래그 / 불리언 | `false` | 안쪽을 비운 껍질 도형 생성 (`scale=`로 늘려도 껍질에 구멍이 생기지 않음) |
| `at=` | `x,y,z` \| `aim` \| `pos1` \| `pos2` | 배치 기준점 | 도형의 기준 좌표 (`/bp system configuration placement`로 기본 위치 변경 가능) |
| `dir=` | `up` `down` `north` `south` `east` `west` `me` | `up` | 도형의 윗면·법선 방향. 원기둥·원뿔·피라미드·반구는 그쪽으로 자라고, 원·토러스는 그 방향을 법선으로 섬 |
| `scale=` | `<수>` 또는 `<x,y,z>` (각 `0.1..8`) | `1` | 도형 고유 축 기준 확대·축소(`y`는 항상 도형 높이 축). 늘인 뒤 `dir=` 회전을 적용 |
| `seed=` | `<정수>` | 매번 무작위 | 패턴 무작위 분포 재현 |
| `mask=` | `<마스크>` | 없음 | 조건에 맞는 칸에만 블록 배치 |
| `object=true` | 불리언 | `false` | 둥근 도형 7종을 비파괴 도형 오브젝트로 생성 (단일 블록, `mask=`/`dir=`/`scale=`와 동시 사용 불가) |

### 도형 명령 전체 표

| 도형 | 명령 형식 | 허용 범위 | 속 비우기 | 대표 예시 |
|---|---|---|---|---|
| **구** | `/bp generate sphere <패턴> <반지름>` | 반지름 `0.1..1000` | 속 빔 | `/bp generate sphere glass 12 -h` |
| **원기둥** | `/bp generate cylinder <패턴> <반지름> <높이>` | 반지름 `0.1..1000`, 높이 1부터 월드 높이까지 | 속 빔 | `/bp generate cylinder oak_log 3 16 dir=east` |
| **원뿔** | `/bp generate cone <패턴> <반지름> <높이>` | 반지름 `0.1..1000`, 높이 1부터 월드 높이까지 | 속 빔 | `/bp generate cone copper_block,exposed_copper 5 11` |
| **피라미드** | `/bp generate pyramid <패턴> <밑변> [height=<높이>]` | `1..500` (높이 생략 시 밑변과 동일) | 속 빔 | `/bp generate pyramid sandstone 21 height=8` |
| **토러스** | `/bp generate torus <패턴> <주반경> <부반경>` | 주 `1..500`, 부 `0.1..100` | 속 빔 | `/bp generate torus quartz_block 12 2 dir=south` |
| **반구(돔)** | `/bp generate dome <패턴> <반지름>` | 반지름 `0.1..1000` | 속 빔 | `/bp generate dome light_blue_stained_glass 10 -h` |
| **원** | `/bp generate circle <패턴> <반지름> [축]` | 반지름 `0.1..1000` | 테두리 | `/bp generate circle stone 10 dir=north -h` |
| **타원체** | `/bp generate ellipsoid <패턴> <rx> <ry> <rz>` | 각 `0.1..500` | 속 빔 | `/bp generate ellipsoid calcite 12 6 8 -h` |
| **직육면체** | `/bp generate cuboid <패턴> <너비> <높이> <깊이>` | 너비·깊이 `1..256`, 높이 1부터 월드 높이까지 | 속 빔 | `/bp generate cuboid oak_planks 10 8 12 -h` |
| **덩어리** | `/bp generate blob <패턴> <반지름> [주파수] [진폭]` | 노이즈 울퉁불퉁 암석·구름 | — | `/bp generate blob stone,andesite 8 0.25 0.4` |

---

## 2. 비파괴 도형 오브젝트 (`object=true`)

둥근 도형(구·원기둥·원뿔·토러스·반구·타원체·원)에 `object=true`를 붙이면 일반 블록이 아니라 **원본 기하 수식을 기억하는 도형 오브젝트**로 생성되고 즉시 선택됩니다.

```bash
# 1. 비파괴 원기둥 생성
/bp generate cylinder quartz_pillar 3 14 object=true  # (1)!

# 2. 임의 각도로 기울이고 비율을 바꿔도 블록 계단 깨짐 없이 매끈하게 재샘플링
/bp object rotate 25 x
/bp object scale 1.2 1 1.2

# 3. 위치가 마음에 들면 원본에 확정 (또는 reset으로 복원)
/bp object bake
```

1. 일반 블록 회전을 여러 번 반복하면 복셀 손실과 구멍이 누적되지만, `object=true` 도형은 변환 때마다 원본 수식에서 직접 다시 그리므로 몇 번을 돌려도 매끈한 곡면이 유지됩니다.

---

## 3. 미로 생성 (`generate maze` · `edit maze`)

모든 미로는 입구에서 모든 방이 정확히 이어지도록 보장됩니다(다층 미로 포함). 선택 영역 없이 바로 세울 때는 `/bp generate maze`, 원기둥·다각형 선택이나 마스크 윤곽에 맞춰 채울 때는 `/bp edit maze`를 씁니다.

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어 (/bp)</span>

```bash
# 선택 없이 25×25 원형 미로 + 북/남 입구 + 금 목표 + 빨간 카펫 정답 길
/bp generate maze stone_bricks,mossy_stone_bricks 25 25 3 1 shape=circle height=4 width=2 loops=0.15 levels=1 up=0.02 entrances=n,s goal=gold_block path=red_carpet seed=42

# 동쪽을 향한 반원 미로
/bp generate maze stone 25 25 3 1 shape=half dir=east at=100,64,100

# 선택 영역에 3층 입체 미로 + 사다리 + 난이도 hard + 층별 재질
/bp edit maze stone_bricks 2 1 levels=3 difficulty=hard climb=ladder goal=gold_block path=red_carpet entrances=s,top:n materials=stone_bricks/mossy_stone_bricks/cracked_stone_bricks
```

| GUI 패널 위젯 (`v More` 전체) | 대응 `/bp` 인자 |
|---|---|
| `Square / Round / Half / Quarter` | `shape=` |
| `Size (W x D)` · `Levels` | `<너비> <깊이>` · `levels=` |
| `Corridor Width` · `Wall thickness` · `Wall height` | `<통로>` · `<벽 두께>` · `height=` |
| `Doorway width` · `Loops` · `Upward from below` | `width=` · `loops=` · `up=` |
| `New seed` · `Symmetry` · `Material` | `seed=` · `/bp tool symmetry` · `<패턴>` |
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · 미로 도구 (전체 인자)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Maze · v More 전체</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![미로 도구 전체 인자 스크롤 패널](../../assets/images/panel-maze-full.png#only-dark)
![미로 도구 전체 인자 스크롤 패널](../../assets/images/panel-maze-full-light.png#only-light)
</div>
</div>
<div markdown>
![빌드빨리 에디터 좌측 도크 미로(Maze) 도구 옵션과 원형 미로](../../assets/images/shot-maze-tool.png#only-dark)
![빌드빨리 에디터 좌측 도크 미로(Maze) 도구 옵션과 원형 미로](../../assets/images/shot-maze-tool-light.png#only-light)

- 좌측 패널을 스크롤하면 모양·크기·층 수·통로·벽 두께·벽 높이·문 너비·순환·위층 비율·시드·대칭·재질까지 **모든 미로 인자**를 확인할 수 있습니다.
- 미리보기를 켜면 시드가 고정되어 클릭 시 100% 동일한 미로가 생성됩니다.
</div>
</div>
</div>
</div>

### 미로 옵션 전체 표

| 옵션 | 가능한 값 | 설명 |
|---|---|---|
| `shape=` | `rect`(기본), `circle`, `half`, `quarter` | 사각형·원형·반원·사분원 미로 |
| `algo=` | `dfs`(기본), `prim`, `kruskal`, `grow`, `division`, `eller`, `bsp` | 생성 알고리즘 (`division`·`eller`는 꽉 찬 직육면체 전용, 원형·다층에서는 `dfs`로 자동 전환) |
| `difficulty=` | `easy`, `normal`, `hard` | 알고리즘·순환 길·위층 비율 자동 추천(직접 쓴 옵션이 우선) |
| `levels=` / `up=` / `climb=` | 층 수 / `0..1`(기본 `0.02`) / `scaffolding` \| `ladder` | 입체 다층 미로(층마다 높이 3 이상). 원형 미로는 비계(`scaffolding`) 사용 |
| `width=` | 정수 (기본 `2`) | 문·통로 너비(곡선 미로는 2 이상) |
| `entrances=` | 개수(`3`, `0`은 닫힘) 또는 방위(`n,s`, `45d`, `top:n`, `in`, `X/Z`) | 입구 위치와 층 지정 |
| `loops=` | `0..1` (기본 `0`) | 막다른 곳을 옆 방과 뚫어 순환 길 비율 생성 |
| `goal=` / `path=` | `<블록>` / `<블록>[,first]` | 입구에서 가장 먼 방에 목표 블록 배치, 출구까지 정답 경로에 카펫 등 깔기 |
| `materials=` | `패턴1/패턴2/패턴3` | 아래층부터 층마다 다른 벽 재질 지정 |
| `height=` | 정수 (기본 `4`, `generate maze` 전용) | 미로 1층 벽 높이 |
| `seed=` | 정수 | 같은 시드면 동일한 미로 재현 |

---

## 4. 곡선과 곡면 (`generate path`)

여러 경유점(Waypoint)을 순서대로 찍어 아치 다리, 구불구불한 성벽, 지붕 곡면을 생성합니다.

```bash
# 1. 경유점 찍기 (인자 생략 시 현재 서 있는 위치)
/bp generate path point
/bp generate path point 110 72 200
/bp generate path point 125 68 215
/bp generate path list

# 2. 점들을 잇는 스플라인 곡선 생성 (장력 0..1, 두께 1..)
/bp generate path line stone_bricks 0.5 2

# 너비 5칸의 납작한 길을 땅을 따라 깔고, 높이 차이는 반 블록과 계단으로 잇기
/bp generate path line stone_bricks width=5 ground=true smooth=true

# 7칸에서 3칸으로 좁아지며 조약돌에서 이끼 낀 조약돌로 바뀌는 길
/bp generate path line gradient(path,cobblestone,mossy_cobblestone,dither=blue) width=7..3 ground=true

# 3. 점들을 지나는 3D 곡면 생성 (smart, flat, bezier, catmull)
/bp generate path surface smart oak_planks 1

# 4. 경유점 비우기
/bp generate path clear
```

`path line`의 옵션:

| 옵션 | 값 | 뜻 |
|------|----|----|
| `width=` | `1`~`128` 또는 `7..3` | 납작한 길의 너비. `7..3`은 처음 7칸, 끝 3칸. 두께는 표면에서 아래로 내려가는 깊이가 됨 |
| `ground=true` | | 점의 높이 대신 땅을 따라감. 식물, 나무, 물은 땅이 아님 |
| `smooth=true` | | 같은 재료의 반 블록과 계단이 있으면 높이 차이를 이음 |
| `points=` | `x,y,z;x,y,z;...` | 찍어 둔 점 대신 쓸 점(32개까지) |
| `mask=` | 마스크 | 바꿀 블록을 제한 |

`ground=`나 `smooth=`만 쓰면 너비는 3칸입니다. 에디터에서는 경로 도구의 **납작한 길**을 켜면 같은 설정이 나옵니다.

### 4.1 비탈 (`generate slope`)

높이가 다른 두 땅을 비탈로 잇습니다. 낮은 곳은 메우고 높은 곳은 깎습니다. 선택의 첫 점과 둘째 점으로 양 끝의 땅 블록을 고른 뒤 너비를 적습니다.

```bash
# 너비 5칸. 표면과 속은 그 땅의 잔디·흙·돌을 그대로 씁니다
/bp generate slope 5

# 표면만 돌벽돌로 하고, 반 블록과 계단으로 매끈하게
/bp generate slope 5 stone_bricks smooth=true

# 깎지 않고 메우기만, 옆면은 수직으로
/bp generate slope 3 cut=false sides=0
```

| 옵션 | 값 | 뜻 |
|------|----|----|
| `sides=` | `0`~`8` (기본 `1`) | 옆면이 높이 1칸마다 밖으로 나가는 칸 수. `0`은 수직, `2`는 완만함 |
| `fill=false` | | 낮은 곳을 메우지 않음 |
| `cut=false` | | 높은 곳을 깎지 않음 |
| `smooth=true` | | 같은 재료의 반 블록과 계단이 있으면 표면에 씀 |
| `points=` | `x,y,z;x,y,z` | 선택 대신 쓸 두 점 |
| `mask=` | 마스크 | 바꿀 블록을 제한 |

에디터에서는 선 도구의 **비탈**을 고르고 양 끝의 땅을 차례로 클릭합니다. 둘째 점을 고르는 동안 놓일 블록과 사라질 블록(빨간색)이 미리 보입니다.

---

## 5. 이미지 픽셀아트 · 지도 아트 · 높이맵

게임 폴더 아래 `buildpali/heightmaps/`에 PNG, JPG, BMP, GIF 파일을 넣으면 확장자를 생략하고 바로 호출할 수 있습니다.

### 5.1 이미지 & 지도 아트 (`/bp generate image`)

```bash
# 세로 벽화 (사진·풍경처럼 부드러운 색 변화는 dither=diffuse)
/bp generate image sunset 128 wall=true dither=diffuse

# 양털·판자 팔레트로만 픽셀아트 생성
/bp generate image portrait 64 palette=#wool|#planks dither=bayer

# 128×128 지도 한 장에 꼭 맞는 계단 명암 지도 아트 (북서쪽 모서리를 at=으로 지정)
/bp generate image sunset 128 map=steps dither=diffuse at=-64,70,-64
```

| 옵션 | 값과 용도 |
|---|---|
| `폭` | `1..256`칸 (생략 시 이미지 픽셀 1:1) |
| `wall=true` | 바닥에 눕히지 않고 수직 벽면으로 세움 |
| `dither=` | `none`(픽셀아트), `bayer`(규칙 패턴), `blue`(자연 블루 노이즈), `diffuse`(사진·그라디언트 오차 확산) |
| `palette=` | 사용할 블록 마스크 (생략 시 콘크리트·양털·테라코타). 블록만 보는 마스크를 받습니다 |
| `map=` | `flat`(평평한 지도 색), `steps`(높낮이 단차로 지도 명암 3단계까지 구현) |

지도 아트는 `wall=true`와 함께 쓸 수 없습니다. `at=`으로 정한 북서쪽 모서리 북쪽에 기준 줄 한 칸을 비워 두세요.

### 5.2 높이맵 지형 (`/bp generate heightmap`)

```bash
# 회색조 밝기에 따라 최대 높이 100의 산악 지형 생성
/bp generate heightmap mountain.png stone,andesite 100
```

- 선택 영역이 있고 `at=`을 생략하면 **선택 영역 바닥 크기에 맞춰 이미지를 늘려 생성**합니다.
- 선택 영역이 없으면 이미지 원본 픽셀 크기로 기준점(`at=`) 중심에 생성합니다.

---

## 6. 나무 · 바닐라 지형지물 · 구조물 · 3D 글자 · 지형

```bash
# 나무 한 그루
# 지원 수종: oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea, big_oak, mega_spruce, mega_jungle
/bp generate tree cherry at=aim seed=42

# 바닐라 지형지물 및 구조물 (Tab 자동완성 지원)
/bp generate feature minecraft:fancy_oak at=aim
/bp generate structure minecraft:village_plains at=aim

# 3D 블록 글자
/bp generate text gold_block "BUILDPALI"

# 절차적 지형 생성 (Terrain 모듈 설치 시: perlin | simplex | flat, 반경 기본 32 최대 128)
/bp generate terrain perlin 48 12345
```

---

## 7. 실전 워크플로: 돔 온실과 정원 미로 복합 단지

```bash
# 1. 석영 기둥 4개와 하늘색 유리 돔 온실
/bp generate cylinder quartz_pillar 1 8 at=100+$dx,64,100+$dz for=(dx=-8..8,dz=-8..8,where=abs($dx)==8&&abs($dz)==8)
/bp generate dome light_blue_stained_glass 10 -h at=100,72,100
/bp generate torus quartz_block 10 1 at=100,72,100

# 2. 남쪽 앞마당에 생울타리 반원 미로 추가
/bp generate maze oak_leaves 29 29 3 1 shape=half dir=south entrances=s,in goal=lantern at=100,64,122 seed=99
```

---

## 8. 자주 겪는 문제 해결

??? warning "이미지를 넣었는데 파일을 찾을 수 없다고 나와요"
    이미지는 `.minecraft/buildpali/heightmaps/`(서버라면 서버 폴더의 `buildpali/heightmaps/`)에 두어야 합니다. PNG, JPG, BMP, GIF를 지원합니다.

??? warning "`object=true`와 `dir=` 또는 `mask=`를 함께 썼더니 거절돼요"
    `object=true`는 단일 블록과 기본 축으로 오브젝트를 먼저 생성한 뒤, `/bp object rotate`·`/bp object scale`로 자유롭게 기울이고 키우는 방식입니다.

??? warning "원형 미로에서 `algo=division`이나 `climb=ladder`가 바뀌어 적용됐어요"
    `division`·`eller` 알고리즘은 직육면체 전용이며, 곡선 벽에는 사다리를 붙일 수 없어 자동으로 `dfs`와 비계(`scaffolding`)로 전환됩니다. 결과 메시지에 변경 이유가 안내됩니다.

---

## 관련 가이드

- [오브젝트·엔티티 가이드](OBJECT_AND_ENTITY_GUIDE.md) — `object=true`로 만든 도형을 자유 회전·크기 조절하기
- [편집·패턴·마스크 가이드](EDIT_GUIDE.md) — 수학식 생성(`/bp edit generate stone "x*x+y*y+z*z<100"`)과 패턴 함수
- [브러시·도구 가이드](BRUSH_GUIDE.md) — 이미지·스텐실·높이맵·지형지물을 브러시로 칠하기
