# 주변 즉시 편집 가이드 (`near`)

`/bp near`는 **선택 영역(`pos1`/`pos2`)을 잡지 않고** 지금 서 있는 자리(또는 `at=x,y,z` · `at=aim`) 주변 반경에 곧바로 작업을 적용하는 카테고리입니다. 물 넘침 정리, 단발 지형 조각, 식생 꾸미기, 바라보는 블록 상태·표지판 즉석 수정까지 채팅 한 줄로 끝낼 수 있습니다.

<figure class="bp-shot" markdown>
![near sculpt, near layer, near dress로 만든 자연 언덕과 숲](../../assets/images/shot-near-sculpt.png)
<figcaption>실제 실행 결과 — 선택 영역 없이 <code>near sculpt raise</code>·<code>smooth</code>·<code>near layer</code>·<code>near dress decorations</code>만으로 조형한 언덕과 들꽃 들판</figcaption>
</figure>

---

## 1. `edit` · `near` · `tool brush` 언제 무엇을 쓰나요?

빌드빨리는 작업 방식에 따라 세 카테고리의 경계를 명확하게 나눕니다.

<figure class="bp-shot" markdown>
![edit, near, tool brush 3자 비교 다이어그램](../../assets/images/edit-near-brush.svg)
<figcaption>정확한 범위는 edit, 선택 없는 반경 즉시 작업은 near, 마우스 연속 붓질은 tool brush로 구분됩니다</figcaption>
</figure>

| 기준 | `edit` | `near` | `tool brush` |
|---|---|---|---|
| **대상 범위** | 선택 영역(또는 `box=`) | 내 위치 또는 `at=` 원형/구형 반경 | 우클릭한 지점(원거리 시선) |
| **선택 필요 여부** | 필요 | **불필요** | 불필요 |
| **적합한 작업** | 건물 벽, 대량 치환, 광원 자동 배치, 수식 생성 | 물/용암 정리, 단발 언덕 조형, 주변 정리, 블록 상태 수정 | 넓은 산맥 연속 붓질, 절벽 깎기, 대칭 칠하기 |
| **공통 옵션** | `mask=` `box=` `seed=` `for=` | `at=` `mask=` `seed=` `for=` | `/bp tool size` `mask` `symmetry` |

!!! note "안전한 되돌리기와 서버 한도"
    모든 `/bp near` 작업은 일반 편집과 똑같이 `/bp history undo` 한 번으로 되돌릴 수 있습니다. 몹이나 엔티티를 제거할 때 반경을 생략하면 서버의 `maxSearchRadius`를 씁니다. 작업별로 서버 반경 한도가 적용되며, 멀티플레이에서는 땅 보호 구역을 자동으로 존중합니다.

---

## 2. 주변 정리 · 액체 · 블록/엔티티 제거

### 2.1 물 · 용암 · 불 정리

| 명령 | 인자 및 옵션 | 동작 |
|---|---|---|
| `/bp near drain` | `<반경> [at=] [mask=]` | 주변의 물·용암(물잠김 블록 포함)을 제거 |
| `/bp near fix water` | `<반경> [at=] [mask=]` | 흐르는 물을 잔잔한 물 근원 블록으로 복원 |
| `/bp near fix lava` | `<반경> [at=] [mask=]` | 흐르는 용암을 용암 근원 블록으로 복원 |
| `/bp near fix liquid` | `<반경> [at=] [mask=]` | 물과 용암의 흐름을 동시에 근원 블록으로 복원 |
| `/bp near extinguish` | `[반경] [at=] [mask=]` | 주변의 불 끄기 (반경 생략 시 기본 40) |

물을 빼거나 흐르는 액체를 멈추려면 한 줄을 고르세요. 마지막 줄은 불을 끕니다.

```text
/bp near drain 8
/bp near fix water 8
/bp near fix lava 8
/bp near fix liquid 8
/bp near extinguish 8
```

### 2.2 구멍 채우기 · 주변 치환 · 블록/엔티티 제거

```bash
# 발밑 구멍 채우기 (depth 생략 가능; recursive=true면 아래 빈 공간 바닥까지 채움)
/bp near fill stone 12 6
/bp near fill water 16 recursive=true

# 주변 블록 교체 (마스크·패턴 모두 지원)
/bp near replace dirt grass_block 15
/bp near replace notair() stone_bricks 8 at=aim

# 주변 특정 블록 제거
/bp near remove block torch|lantern 20
/bp near remove above 12 20          # 머리 위 높이 20칸까지 제거 (생략 시 256)
/bp near remove below 12 20          # 발 아래 깊이 20칸까지 제거

# 주변 엔티티·몹 제거 (반경 생략 시 서버 탐색 한도)
/bp near remove mobs 32              # 적대적 몹 제거 (-r을 붙이면 갑옷 거치대도 포함)
/bp near remove entity item 40       # 떨어진 아이템만 정리 (arrow, boat, experience_orb 등 가능)
```

---

## 3. 주변 지형 조형 (`/bp near sculpt`와 지형 연산)

브러시를 아이템에 묶지 않고도 채팅 한 줄로 언덕을 올리고, 깎고, 다듬고, 자연 지층을 입힐 수 있습니다. `at=aim`을 붙이면 내가 서 있는 자리가 아니라 **지금 십자선이 가리키는 먼 지점**에 바로 적용됩니다.

<div class="bp-symmetry bp-symmetry--panel" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어 (/bp)</span>

```bash
# 1. 바라보는 지점에 반경 16, 세기 9의 완만한 언덕 올리기
/bp near sculpt raise 16 9.0 cosine stone at=aim  # (1)!

# 2. 표면을 부드럽게 다듬어 계단 단차 완화
/bp near sculpt smooth 18 1.5 at=aim

# 3. 겉면 잔디 · 중간 흙 · 아래 돌 지층 + 들꽃 마감
/bp near layer grass_block 22 mid=dirt base=stone at=aim  # (2)!
/bp near dress decorations 22 at=aim

# 브러시 도구로 연속 조형할 때의 1:1 옵션
/bp tool brush raise 8
/bp tool size 8
/bp tool mask !air
/bp tool symmetry x
```

1. 감쇠 곡선(`falloff`)은 `cosine`(자연스러운 S자), `linear`(원뿔형), `gaussian`(가운데가 높은 언덕), `sharp`(뾰족한 봉우리) 중에서 지정해 언덕 실루엣을 조절합니다.
2. `near layer`는 노출된 지형 표면의 깊이에 따라 3개 지층을 자동으로 나눠 배치합니다.

| GUI 패널 위젯 (`Sculpt · v More`) | 대응 `/bp` 인자 |
|---|---|
| `Raise` (조형 모드) | `/bp near sculpt raise` · `/bp tool brush raise` |
| `Radius` · `Iterations / Strength` | `<반경>` (`/bp tool size`) · `<세기>` |
| `Mask` · `v Symmetry` · `100% Material` | `mask=` (`/bp tool mask`) · `/bp tool symmetry` · `<패턴>` |
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · Sculpt 도구 (전체 인자)</span>

<div class="bp-panel-pair" markdown>
<div class="bp-panel-dock" markdown>
<div class="bp-panel-dock-bar"><span>Sculpt · v More</span><span>스크롤 ↕</span></div>
<div class="bp-panel-scroll" markdown>
![Sculpt 도구 전체 인자 스크롤 패널](../../assets/images/panel-sculpt-full.png#only-dark)
![Sculpt 도구 전체 인자 스크롤 패널](../../assets/images/panel-sculpt-full-light.png#only-light)
</div>
</div>
<div markdown>
![에디터 좌측 Sculpt(Raise) 도구와 파란 브러시 링 미리보기](../../assets/images/shot-sculpt-tool.png#only-dark)
![에디터 좌측 Sculpt(Raise) 도구와 파란 브러시 링 미리보기](../../assets/images/shot-sculpt-tool-light.png#only-light)

좌측 **Sculpt** 도구에서 반경·반복/강도·마스크·대칭·재질과 `Open Deform Studio`까지 한눈에 조절하며 파란 브러시 링으로 적용 범위를 미리 확인합니다.
</div>
</div>
</div>
</div>

### 3.1 `near sculpt` 10가지 모드 상세

형식: `/bp near sculpt <모드> [반경] [세기] [감쇠] [패턴] [at=] [mask=]`

| 모드 | 지형 변화 | 추천 용도 |
|---|---|---|
| `raise` | 중심을 위로 끌어올림 | 언덕, 산등성이, 고원 기초 |
| `lower` | 중심을 아래로 파내림 | 계곡, 호수 분지, 웅덩이 |
| `smooth` | 주변 높이 평균으로 부드럽게 정돈 | 급격한 단차 완화, 자연 경사 정리 |
| `flatten` | 기준 높이(Y)에 맞춰 위는 깎고 아래는 채움 | 건축 부지 평탄화, 도로 기반 |
| `carve` | 3D 구형으로 안쪽을 파냄 | 동굴 입구, 아치형 바위 구멍 |
| `inflate` | 표면 법선 방향으로 볼록하게 부풀림 | 바위 덩어리, 구름, 유기적 조각 |
| `pinch` | 지형을 중심으로 모아 날카롭게 당김 | 산 능선, 뾰족한 암벽 모서리 |
| `spike` | 중심을 급경사로 높게 솟아올림 | 험준한 바위 봉우리, 첨탑 지형 |
| `rock` | 노이즈 기반의 거친 암석 굴곡 생성 | 절벽, 자연 암석 군락 |
| `slopepaint` | 경사각에 따라 패턴을 칠함 | 가파른 절벽만 돌·안산암으로 자동 채색 |

### 3.2 단발 지형 연산 명령

브러시와 동일한 연산 엔진을 한 번만 실행합니다. 모두 `[at=]`와 `[mask=]`를 받습니다.

| 명령 | 예시 | 설명 |
|---|---|---|
| `/bp near raise <r> [양]` / `lower <r> [양]` | `/bp near raise 8 3 at=aim` / `/bp near lower 8 3 at=aim` | 반경 내 지표를 지정 칸만큼 올리거나 내림 |
| `/bp near flatten <r> [깊이]` | `/bp near flatten 10` | 현재 높이 기준으로 평탄화(기본 깊이 8) |
| `/bp near erode <r>` / `fillgaps <r>` | `/bp near erode 6 at=aim` / `/bp near fillgaps 6 at=aim` | 침식(깎아 닳게) / 패인 곳과 안쪽 모서리 메우기(평평한 땅은 그대로) |
| `/bp near morph <r> <깎을면> <횟수> <채울면> <횟수>` | `/bp near morph 6 3 1 3 1` | 열린 면 수 기준으로 깎은 뒤 키워 거친 돌출부 정리 |
| `/bp near pull <r>` / `gravity <r>` | `/bp near pull 6 at=aim` / `/bp near gravity 8` | 지형을 중심으로 당기기 / 떠 있는 블록 아래로 떨어뜨리기 |
| `/bp near layer <상층> <r> [mid=] [base=]` | `/bp near layer grass_block 12 mid=dirt base=stone at=aim` | 표면에 최대 3층 지질 구조 덮기 |
| `/bp near scatter <패턴> <r> [밀도] [cells=] [edge=]` | `/bp near scatter moss_block 8 0.25 at=aim` / `/bp near scatter cobblestone 8 0.2 cells=all edge=8 at=aim` | 땅 위에 흩뿌리기(밀도 기본 0.3). `cells=all`이면 모든 칸에 섞고 `edge=`로 가장자리를 옅게 |

---

## 4. 식생 · 꾸미기 · 바이옴

```bash
# 땅 위 꾸미기 (/bp near dress)
/bp near dress terrain 12                      # 땅 윗면을 잔디·흙·돌 자연 지형으로 정리
/bp near dress decorations 12                  # 잔디와 흙 위에 풀·꽃 배치 (tall 옵션으로 큰 풀 포함)
/bp near dress crops wheat 10                  # 젖은 농지에 작물 심기 (grown 옵션으로 다 자란 상태)
/bp near dress clear 15                        # 식물·꽃·작물 한 번에 걷어내기

# 숲·식물·호박밭
/bp near flora 12 0.2
/bp near forest oak 16 0.08
/bp near pumpkins 12 0.05

# 원형 반경 바이옴 칠하기 (반경 0부터 서버 브러시 한도까지, 기본 상한 64; 선택 영역 전체는 /bp edit biome set cherry_grove)
/bp near biome cherry_grove 20 at=aim
```

---

## 5. 바라보는 블록 즉석 수정 (`near state` · `near sign`)

디버그 막대나 표지판 철거·재설치 없이 바라보는 블록의 속성과 글자를 한 줄로 고칩니다.

```bash
# 바라보는 블록의 상태 속성 순환 (facing, half, open, shape, waterlogged, powered 등)
/bp near state facing
/bp near state half
/bp near state waterlogged

# 바라보는 표지판에 최대 4줄 입력 (공백이 있는 줄은 큰따옴표로 감싸기)
/bp near sign "중앙 광장" "북쪽 성문" "도서관 50m"
```

---

## 6. 실전 워크플로: 1분 만에 호숫가 언덕 만들기

```bash
# 1. 언덕을 올리고 다듬기
/bp near sculpt raise 16 9.0 cosine stone at=aim
/bp near sculpt smooth 18 1.5 at=aim

# 2. 잔디·흙·돌 자연 지층 덮고 들꽃 꾸미기
/bp near layer grass_block 22 mid=dirt base=stone at=aim
/bp near dress decorations 22 at=aim

# 3. 벚꽃 숲 바이옴을 칠하고 벚나무 심기
/bp near biome cherry_grove 24 at=aim
/bp generate tree cherry at=aim seed=7
```

---

## 7. 자주 겪는 문제 해결

??? warning "`at=aim`을 썼는데 아무 일도 일어나지 않아요"
    십자선이 블록이 아니라 하늘(원거리 탐색 한도 밖)을 보고 있으면 `at=aim` 좌표를 잡지 못합니다. 땅이나 블록을 직접 조준하거나 `/bp tool range 512`로 원거리 탐색 거리를 늘리세요.

??? warning "`near drain` 후에도 물이 다시 흘러들어와요"
    반경 바깥에 남아 있던 물 근원이 다시 흘러든 경우입니다. 반경을 2~4칸 더 넓혀 `/bp near drain`을 실행하거나, 먼저 임시 벽으로 수원을 막은 뒤 배수하세요.

??? warning "`/bp near dress crops`를 썼는데 작물이 심어지지 않아요"
    `near dress crops`는 바닐라 규칙대로 **젖은 경작지(`farmland`) 위**에만 작물을 심습니다. 먼저 경작지와 수로를 마련한 뒤 실행하세요.

---

## 관련 가이드

- [편집·패턴·마스크 가이드](EDIT_GUIDE.md) — 선택 영역 기반 대량 편집과 마스크 문법
- [브러시·도구 가이드](BRUSH_GUIDE.md) — 같은 조형 연산을 마우스 우클릭 브러시로 연속 칠하기
- [생성 가이드](GENERATE_GUIDE.md) — 한 지점에 도형·미로·나무·구조물 세우기
