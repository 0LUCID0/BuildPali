# 생성 가이드 (`generate`)

`/bp generate`는 선택 영역 없이도 **한 기준점(`at=`, 생략 시 배치 위치)**에 도형, 미로, 곡선·곡면, 이미지 픽셀아트, 높이맵, 나무, 바닐라 지형지물·구조물, 3D 글자, 절차적 지형을 새로 만들어 내는 카테고리입니다.

<figure class="bp-shot" markdown>
![generate 명령으로 생성한 원형 미로, 토러스, 피라미드, 구리 원뿔, 유리 돔](../../assets/images/shot-generate-shapes.png)
<figcaption>실제 실행 결과 — 원형 미로(정답 카펫·금 목표), 서 있는 석영 토러스, 사암 피라미드, 구리 원뿔, 속 빈 하늘색 유리 돔</figcaption>
</figure>

---

## 1. 기본 3D 도형 9종 + 덩어리

모든 도형은 첫 인자로 단일 블록뿐 아니라 패턴(`weight(3,stone),andesite`)과 `$변수`를 받으며, 다음 공통 옵션을 함께 쓸 수 있습니다.

- **`-h` / `hollow=true`**: 속이 빈 껍질 도형 생성
- **`at=x,y,z` / `at=aim` / `at=pos1` / `at=pos2`**: 생성 중심 지정
- **`dir=<방향>`**: 윗면이나 법선 방향 지정(`up`, `down`, `north`, `south`, `east`, `west`, `me`)
- **`scale=<배율>`**: 전체(`scale=2`) 또는 축별(`scale=1,2,1`, 각 0.1~8) 확대·축소
- **`seed=<정수>`**: 무작위 패턴 재현
- **`object=true`**: 둥근 도형을 **비파괴 도형 오브젝트**로 생성 (아래 2절 참고)

| 도형 | 명령 | 범위 | 예시 |
|---|---|---|---|
| 구 | `/bp generate sphere <패턴> <반지름>` | 반지름 0.1~1000 | `/bp generate sphere glass 12 -h` |
| 원기둥 | `/bp generate cylinder <패턴> <반지름> <높이>` | 반지름 0.1~1000, 높이 1~1000 | `/bp generate cylinder oak_log 3 16 dir=east` |
| 원뿔 | `/bp generate cone <패턴> <반지름> <높이>` | 반지름 0.1~1000, 높이 1~1000 | `/bp generate cone stone_bricks 8 14 -h` |
| 피라미드 | `/bp generate pyramid <패턴> <밑변> [height=<높이>]` | 1~500 | `/bp generate pyramid sandstone 21 height=8` |
| 토러스 | `/bp generate torus <패턴> <주반경> <부반경>` | 1~500, 0.1~100 | `/bp generate torus quartz_block 16 3 dir=north` |
| 반구(돔) | `/bp generate dome <패턴> <반지름>` | 반지름 0.1~1000 | `/bp generate dome glass 10 -h` |
| 원 | `/bp generate circle <패턴> <반지름> [축]` | 반지름 0.1~1000 | `/bp generate circle stone 10 -h` |
| 타원체 | `/bp generate ellipsoid <패턴> <rx> <ry> <rz>` | 각 0.1~500 | `/bp generate ellipsoid calcite 12 6 8 -h` |
| 직육면체 | `/bp generate cuboid <패턴> <너비> <높이> <깊이>` | 각 1~256 | `/bp generate cuboid oak_planks 10 8 12 -h` |
| 덩어리 | `/bp generate blob <패턴> <반지름> [주파수] [진폭]` | 노이즈 울퉁불퉁 덩어리 | `/bp generate blob stone,andesite 8 0.25 0.4` |

---

## 2. 비파괴 도형 오브젝트 (`object=true`)

둥근 도형(구·원기둥·원뿔·토러스·반구·타원체·원) 뒤에 `object=true`를 붙이면 일반 블록이 아니라 **원본 수식을 유지하는 도형 오브젝트**로 만들어지고 즉시 선택됩니다.

```bash
# 1. 도형 오브젝트 생성 (단일 블록 지정)
/bp generate cylinder stone_bricks 4 14 object=true  # (1)!

# 2. 자유 각도로 기울이고 크기를 바꿔도 깨짐 없이 매끈하게 재계산
/bp object rotate 25 x
/bp object scale 1.2 1 1.2
```

1. 블록을 옮겨 회전하는 방식과 달리 도형 자체를 새 각도로 다시 샘플링하므로, 여러 번 회전해도 계단 깨짐이나 구멍이 누적되지 않습니다. 확정하려면 `/bp object bake`를 실행합니다.

---

## 3. 미로 생성 (`generate maze` · `edit maze`)

선택 영역 없이 바로 만들 때는 `/bp generate maze`, 선택 영역(원기둥·다각형 포함) 모양에 맞춰 채울 때는 `/bp edit maze`를 씁니다.

=== "명령어 (/bp)"

    ```bash
    # 선택 없이 25×25 원형 미로 + 북/남 입구 + 목표 블록 + 정답 카펫
    /bp generate maze stone_bricks,mossy_stone_bricks 25 25 3 1 shape=circle entrances=n,s goal=gold_block path=red_carpet seed=42

    # 동쪽을 향한 반원 미로
    /bp generate maze stone 25 25 3 1 shape=half dir=east at=100,64,100

    # 선택 영역에 3층 입체 미로 + 사다리 + 층별 재질
    /bp edit maze stone_bricks 2 1 levels=3 difficulty=hard climb=ladder goal=gold_block path=red_carpet entrances=s,top:n materials=stone_bricks/mossy_stone_bricks/cracked_stone_bricks
    ```

=== "에디터 GUI"

    - 좌측 도크의 **미로** 도구를 선택하면 서버와 동일한 계산으로 **실시간 미로 미리보기**가 월드에 표시됩니다.
    - 모양(`사각형·원형·반원·사분원`), 층 수, 알고리즘·입구·정답 길, 시드를 조정한 뒤 클릭 한 번으로 배치합니다.

| 주요 옵션 | 값과 설명 |
|---|---|
| `shape=` | `rect`(기본), `circle`, `half`, `quarter` |
| `algo=` | `dfs`(기본), `prim`, `kruskal`, `grow`, `division`, `eller`, `bsp` |
| `difficulty=` | `easy`, `normal`, `hard` (알고리즘·순환 비율·위층 연결 자동 추천) |
| `levels=` · `up=` · `climb=` | 입체 다층 미로(층마다 높이 3 이상), 위층 연결 비율, `scaffolding` 또는 `ladder` |
| `entrances=` | 개수(`3`, `0`은 닫힘) 또는 방위(`n,s`, `45d`, `top:n`, `in`) |
| `loops=` · `goal=` · `path=` | 순환 길 비율(`0..1`), 가장 먼 방 목표 블록, 출구까지 정답 경로 블록 |
| `seed=` | 같은 시드면 동일한 미로 재현 |

---

## 4. 곡선과 곡면 (`generate path`)

여러 경유점을 찍어 부드러운 다리, 성벽 곡선, 현수선 지붕이나 3D 곡면을 만듭니다.

```bash
# 1. 경유점 추가 (현재 위치 또는 좌표 지정)
/bp generate path point
/bp generate path point 100 70 200
/bp generate path list

# 2. 점들을 잇는 곡선 생성 (장력, 두께 지정 가능)
/bp generate path line stone_bricks 0.5 2

# 3. 점들을 지나는 곡면 생성
/bp generate path surface loft oak_planks 1

# 4. 경유점 초기화
/bp generate path clear
```

---

## 5. 이미지 픽셀아트 · 지도 아트 · 높이맵

게임 폴더 아래 `buildpali/heightmaps/`에 PNG, JPG, BMP, GIF 이미지를 넣으면 확장자를 생략하고 바로 불러올 수 있습니다.

### 이미지와 지도 아트 (`/bp generate image`)

```bash
# 벽에 세워 사진 그리기 (부드러운 오차 확산 디더링)
/bp generate image sunset 128 wall=true dither=diffuse

# 특정 블록 팔레트만 사용해 픽셀아트 생성
/bp generate image portrait 64 palette=#wool,#planks dither=bayer

# 지도 1장(128×128)에 꼭 맞는 계단 명암 지도 아트
/bp generate image sunset 128 map=steps dither=diffuse at=-64,70,-64
```

| 옵션 | 설명 |
|---|---|
| `wall=true` | 바닥에 눕히지 않고 수직 벽면으로 세워 생성 |
| `dither=` | `none`(픽셀아트), `bayer`(규칙 무늬), `blue`(블루 노이즈), `diffuse`(사진·하늘) |
| `palette=` | 사용할 블록 마스크(생략 시 콘크리트·양털·테라코타) |
| `map=` | `flat`(평면 지도 색), `steps`(높낮이 명암까지 반영한 지도 아트) |

### 높이맵 지형 (`/bp generate heightmap`)

```bash
# 명암에 따라 최대 높이 100의 산악 지형 생성
/bp generate heightmap mountain.png stone,andesite 100
```

선택 영역이 있고 `at=`을 생략하면 선택 영역 바닥에 맞춰 늘려 생성하고, 선택 영역이 없으면 이미지 원본 크기로 기준점에 생성합니다.

---

## 6. 나무 · 바닐라 지형지물 · 구조물 · 3D 글자 · 지형

```bash
# 나무 한 그루 (oak, birch, spruce, jungle, acacia, dark_oak, cherry, mangrove, bamboo, azalea, big_oak, mega_spruce, mega_jungle)
/bp generate tree cherry at=aim seed=42

# 바닐라 지형지물 및 구조물 배치
/bp generate feature minecraft:fancy_oak at=aim
/bp generate structure minecraft:village_plains at=aim

# 3D 블록 글자
/bp generate text gold_block "BUILDPALI"

# 절차적 지형 생성 (Terrain 모듈 설치 시: perlin / simplex / flat, 반경 기본 32 최대 128)
/bp generate terrain perlin 48 12345
```

---

## 7. 실전 레시피

### 레시피 1: 유리 천장 돔과 기둥 열 한 번에 세우기

```bash
/bp generate dome glass 14 -h at=100,72,100
/bp generate cylinder quartz_pillar 1 8 at=100+$i*6,64,100 for=(i=-2..2)
```

### 레시피 2: 반원형 생울타리 정원 미로 만들기

```bash
/bp generate maze oak_leaves 29 29 3 1 shape=half dir=south entrances=s,in goal=lantern
```

---

## 관련 가이드

- [오브젝트·엔티티 가이드](OBJECT_AND_ENTITY_GUIDE.md) — `object=true`로 만든 도형을 자유 회전·크기 조절하기
- [편집·패턴·마스크 가이드](EDIT_GUIDE.md) — 수학식 생성(`/bp edit generate`)과 패턴 함수
- [브러시·도구 가이드](BRUSH_GUIDE.md) — 이미지·스텐실·높이맵·지형지물을 브러시로 칠하기
