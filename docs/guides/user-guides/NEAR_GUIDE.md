# 주변 즉시 편집 가이드 (`near`)

`/bp near`는 **선택 영역(`pos1`/`pos2`)을 잡지 않고** 지금 서 있는 자리(또는 `at=x,y,z` · `at=aim`) 주변 반경에 곧바로 작업을 적용하는 카테고리입니다.

<figure class="bp-shot" markdown>
![near sculpt, near layer, near dress로 만든 언덕과 꽃밭](../../assets/images/shot-near-sculpt.png)
<figcaption>실제 실행 결과 — 선택 영역 없이 <code>near sculpt raise</code>·<code>smooth</code>·<code>near layer</code>·<code>near dress decorations</code>만으로 만든 자연 언덕</figcaption>
</figure>

---

## 1. 언제 `near`를 쓰나요?

빌드빨리는 작업 방식에 따라 세 카테고리를 분명하게 나눕니다.

<figure class="bp-shot" markdown>
![edit, near, tool brush 3자 비교 다이어그램](../../assets/images/edit-near-brush.svg)
<figcaption>선택 영역은 edit, 선택 없이 반경 즉시 실행은 near, 연속 마우스 붓질은 tool brush로 역할이 분리됩니다</figcaption>
</figure>

| 상황 | 쓸 카테고리 | 특징 |
|---|---|---|
| 정확한 상자·다각형·구 범위를 잡아 대량 편집할 때 | `edit` | 선택 영역 기준 (`selection` 필요) |
| **선택 없이 내 주변을 한 번에 정리·조형·꾸미기 할 때** | **`near`** | **반경 기준 즉시 실행, `at=aim`으로 바라보는 곳 지정** |
| 마우스로 여러 곳을 반복해서 붓질할 때 | `tool brush` | 손에 든 아이템에 우클릭 동작 연결 |

모든 `/bp near` 작업은 일반 편집과 똑같이 `/bp history undo`로 되돌릴 수 있으며, 대부분 `at=<좌표|aim>`과 `mask=<마스크>` 옵션을 받습니다.

---

## 2. 주변 정리 · 액체 · 제거

### 물·용암·불 정리

```bash
# 주변 물·용암 제거
/bp near drain 16

# 흐르는 물/용암을 잔잔한 근원 블록으로 복원
/bp near fix water 16
/bp near fix lava 16
/bp near fix liquid 16

# 주변 불 끄기 (반경 생략 시 기본 40)
/bp near extinguish 30
```

### 구멍 채우기와 주변 블록 교체·제거

```bash
# 발밑 구멍 채우기 (depth 생략 가능, recursive=true면 바닥까지)
/bp near fill stone 12 6
/bp near fill water 16 recursive=true

# 주변 블록 교체 (공기 제외 전체를 돌로 바꾸기 등)
/bp near replace dirt grass_block 15
/bp near replace existing() stone 8 at=aim

# 주변 특정 블록 제거
/bp near remove block torch|lantern 20
/bp near remove above 12 20          # 머리 위 블록 제거
/bp near remove below 12 20          # 발 아래 블록 제거
```

### 주변 엔티티·몹 제거

```bash
# 적대적 몹 제거 (반경 생략 시 서버 탐색 한도, -r은 갑옷 거치대 포함)
/bp near remove mobs 32

# 특정 종류 엔티티만 제거 (아이템, 화살, 보트 등)
/bp near remove entity item 40
```

---

## 3. 주변 지형 조형 (`/bp near sculpt`와 지형 연산)

브러시를 들지 않고도 채팅 한 줄로 지형을 올리고, 깎고, 다듬고, 층을 깔 수 있습니다.

=== "명령어 (/bp)"

    ```bash
    # 반경 16으로 완만한 언덕 올리기 → 부드럽게 다듬기 → 잔디·흙·돌 지층 입히기
    /bp near sculpt raise 16 9.0 cosine stone at=aim  # (1)!
    /bp near sculpt smooth 18 1.5 at=aim
    /bp near layer grass_block 22 mid=dirt base=stone at=aim  # (2)!
    /bp near dress decorations 22 at=aim
    ```

    1. `cosine` 감쇠 곡선으로 가장자리가 자연스럽게 이어지는 언덕을 만듭니다.
    2. `mid=`와 `base=`로 겉면·중간층·기반암 지층을 한 번에 덮습니다.

=== "에디터 GUI"

    - 좌측 도크의 **조각** 도구에서 프리셋(`올리기`·`내리기`·`부드럽게`·`평평하게`·`침식`)과 반경을 고른 뒤 월드를 클릭해 바로 조형합니다.
    - 식생 꾸미기는 좌측 **바이옴 / 정화** 도구에서 `정화` 모드를 선택합니다.

### 10가지 조각 모드 (`/bp near sculpt`)

형식: `/bp near sculpt <모드> [반경] [세기] [감쇠] [패턴] [at=] [mask=]`

| 모드 | 동작 | 예시 |
|---|---|---|
| `raise` | 지형 솟아올리기 | `/bp near sculpt raise 8 5.0 cosine stone at=aim` |
| `lower` | 지형 낮추기 | `/bp near sculpt lower 8 4.0 cosine at=aim` |
| `smooth` | 표면 부드럽게 다듬기 | `/bp near sculpt smooth 10 1.0 at=aim` |
| `flatten` | 기준 높이로 평탄화 | `/bp near sculpt flatten 12 at=aim` |
| `carve` | 동굴·홈 파내기 | `/bp near sculpt carve 6 3.0 at=aim` |
| `inflate` | 볼록하게 부풀리기 | `/bp near sculpt inflate 8 2.0 at=aim` |
| `pinch` | 가운데로 날카롭게 모으기 | `/bp near sculpt pinch 6 2.0 at=aim` |
| `spike` | 바위 봉우리처럼 뾰족하게 솟기 | `/bp near sculpt spike 8 4.0 at=aim` |
| `rock` | 바위처럼 거친 굴곡 만들기 | `/bp near sculpt rock 10 3.0 stone,andesite at=aim` |
| `slopepaint` | 경사에 따라 다른 재질 칠하기 | `/bp near sculpt slopepaint 12 1.0 smooth stone at=aim` |

### 단발 지형 연산

```bash
/bp near raise 6 2                             # 반경 6 땅을 2칸 올리기
/bp near lower 6 2                             # 반경 6 땅을 2칸 내리기
/bp near flatten 8                             # 반경 8 평평하게 (깊이 지정 가능)
/bp near erode 6                               # 침식 (깎아 닳게)
/bp near dilate 6                              # 팽창 (표면 한 칸 키우기)
/bp near morph 6 3 1 3 1                       # 깎은 뒤 키우기 (열린면, 횟수, 막힌면, 횟수)
/bp near pull 6                                # 지형을 가운데로 당기기
/bp near gravity 8                             # 떠 있는 블록 떨어뜨리기
/bp near layer grass_block 10 mid=dirt base=stone at=aim
/bp near scatter moss_block 8 0.25 at=aim      # 표면에 흩뿌리기
/bp near splatter cobblestone 8 0.2 at=aim     # 블록 사이에 무작위 칠하기
```

---

## 4. 식생 · 꾸미기 · 바이옴

```bash
# 땅 위 꾸미기 (/bp near dress)
/bp near dress terrain 12                      # 땅 윗면을 자연 지형으로 정리
/bp near dress decorations 12                  # 잔디·흙 위에 풀과 꽃 배치
/bp near dress crops wheat 10                  # 젖은 농지에 작물 심기
/bp near dress clear 15                        # 식물·꽃·작물 걷어내기

# 숲·식물·호박밭
/bp near flora 12 0.2
/bp near forest oak 16 0.08
/bp near pumpkins 12 0.05

# 원형 반경 바이옴 칠하기 (0~64)
/bp near biome cherry_grove 20 at=aim
```

---

## 5. 바라보는 블록 즉석 수정 (`near state` · `near sign`)

디버그 막대나 표지판 다시 설치 없이 바라보는 블록의 속성과 글을 명령 한 줄로 고칩니다.

```bash
# 바라보는 블록의 상태 속성 하나 바꾸기 (facing, half, open, waterlogged 등)
/bp near state facing
/bp near state half

# 바라보는 표지판에 최대 4줄 글 쓰기 (공백은 따옴표로 묶기)
/bp near sign "중앙 광장" "북쪽 출구"
```

---

## 6. 실전 레시피

### 레시피 1: 호수 물 넘침 1초 만에 정리하기

```bash
/bp near fix water 24
```

### 레시피 2: 건축 현장 주변에 떨어진 아이템과 횃불만 치우기

```bash
/bp near remove entity item 40
/bp near remove block torch 30
```

---

## 관련 가이드

- [편집·패턴·마스크 가이드](EDIT_GUIDE.md) — 선택 영역 기반 대량 편집과 마스크 문법
- [브러시·도구 가이드](BRUSH_GUIDE.md) — 같은 연산을 마우스 우클릭 브러시로 연속 칠하기
- [생성 가이드](GENERATE_GUIDE.md) — 한 지점에 도형·나무·구조물 세우기
