# 마스크 문법 레퍼런스 (Masks)

**마스크(Mask)**는 편집 명령(`mask=`), 브러시(`/bp tool mask`), 전역 필터(`/bp mask set`)에서 *"어느 칸을 바꿀 것인가"*를 결정하는 불리언 조건식입니다.

<div class="bp-preview" data-grammar="mask"></div>

---

## 1. 연산자와 우선순위

빌드빨리 마스크 문법은 **기호 하나에 뜻 하나**를 지키며, 우선순위는 **`!` (최고) → `&` → `^` → `|` (최저)** 순서입니다. 괄호 `( )`로 원하는 순서를 명확히 묶을 수 있습니다.

| 기호 | 연산 | 우선순위 | 예시 | 뜻 |
|---|---|---|---|---|
| `!` | NOT (부정) | 1 (가장 높음) | `!air` | 공기가 아닌 모든 블록 |
| `&` | AND (교집합) | 2 | `solid()&y(64..)` | 고체이면서 높이가 64 이상 |
| `^` | XOR (배타적 논리합) | 3 | `stone^y(..60)` | 둘 중 하나만 참인 칸 |
| `\|` | OR (합집합) | 4 (가장 낮음) | `stone\|dirt\|gravel` | 셋 중 하나라도 일치 |

- `true`는 모든 칸 일치, `false`는 아무 칸도 일치하지 않음을 뜻합니다.
- 함수에 인자가 없더라도 괄호 `()`를 반드시 적습니다(예: `surface()`, `notair()`).
- 범위는 `a..b`(양 끝 포함), `65..`(이상), `..127`(이하)로 표기하며, 이름 붙인 인자(`size=16`)는 맨 끝에 적습니다.
- 단위 기본값은 비율 `0..1`, 각도는 도(°)입니다. 다른 단위는 `percent(50)`, `deg(30)`, `rad(0.5)`, `slope(1)`로 명시합니다.

---

## 2. 블록 · 상태 · 태그 · 정규식 매칭

| 형식 | 예시 | 설명 |
|---|---|---|
| 블록 ID | `stone`, `minecraft:oak_log` | 해당 블록 종류 일치 |
| 블록 태그 | `#logs`, `#wool`, `#planks` | 태그에 포함된 모든 블록 |
| 블록 + 상태 | `oak_stairs[facing=north,half=top]` | 지정한 상태 값이 모두 일치하는 블록 |
| 상태만 지정 | `[facing=north]`, `[waterlogged]` | 블록 종류와 무관하게 해당 속성(또는 값)을 가진 블록 |
| 정규식 | `regex('minecraft:(oak\|birch)_stairs')`<br>`regex('.*:.*_stairs')` | 네임스페이스 포함 전체 ID에 정규식 매칭 (작은따옴표 내부는 `''`로 이스케이프) |

---

## 3. 내장 마스크 함수 전체 목록

### 3.1 기본 블록 분류

| 함수 | 의미 |
|---|---|
| `notair()` | 공기(`air`, `cave_air`, `void_air`)가 아닌 모든 블록 |
| `air()` | 공기 블록만 |
| `solid()` | 고체 블록 |
| `fullcube()` | 1×1×1 완전 육면체 블록 (반 블록·계단·울타리 제외) |
| `liquid()` | 물·용암 등 액체 블록 |
| `natural()` | 돌·흙·잔디·모래·자갈 등 자연 지형 블록 (원목·잎 제외) |
| `ores()` | 광석 블록 |
| `logs()` / `leaves()` | 원목 / 나뭇잎 블록 |
| `hotbar()` | 현재 플레이어 핫바에 들어 있는 블록 종류 |
| `clipboard()` | 클립보드에 복사한 그대로 남아 있는 칸(복사한 자리에서 견줌) |
| `region()` | 현재 선택 영역 안쪽의 칸 (선택이 없으면 편집을 거절) |

### 3.2 위치 · 표면 · 바이옴

| 함수 | 예시 | 의미 |
|---|---|---|
| `surface()` | `surface()` | 공기와 1면 이상 맞닿은 노출 표면 블록. 월드 맨 아래층의 밑은 공기로 치지 않습니다 |
| `wall()` | `wall()` | 옆면이 하나라도 공기와 닿은 블록 (윗면도 드러나 있어도 됨) |
| `underground()` | `underground()` | 공기가 아니면서 여섯 면 모두 공기와 닿지 않은 블록 (굴의 벽은 제외) |
| `y(범위)` | `y(64..128)`, `y(65..)`, `y(..0)` | Y 좌표 구간 (양 끝 포함) |
| `axis(축)` | `axis(y)` | 편집 시작점을 지나고 그 축에 수직인 한 층 |
| `biome(id)` | `biome(desert)`, `biome(cherry_grove)` | 현재 위치의 바이옴 일치 |
| `radius(범위)` | `radius(2..5)` | 기준점으로부터의 거리 범위 |

### 3.3 이웃 블록 조건

| 함수 | 예시 | 의미 |
|---|---|---|
| `above(마스크)` | `above(grass_block)` | 바로 아래(`y-1`) 블록이 마스크에 맞는 칸 (즉, 그 블록 **위**에 있는 칸) |
| `below(마스크)` | `below(stone)` | 바로 위(`y+1`) 블록이 마스크에 맞는 칸 (그 블록 **아래**에 있는 칸) |
| `offset(dx,dy,dz,마스크)` | `offset(0,-2,0,bedrock)` | 상대 좌표 `(dx, dy, dz)` 위치 블록이 마스크에 일치 |
| `touching(마스크[,개수])` | `touching(water,1..3)` | 6면(상하좌우앞뒤) 인접 블록 중 마스크 일치 개수 |
| `beside(마스크[,개수])` | `beside(stone,1..4)` | 수평 4면 인접 블록 중 마스크 일치 개수 |
| `around(마스크[,개수])` | `around(stone,14..26)` | 모서리·대각선 포함 주변 26칸 중 마스크 일치 개수 |
| `near(마스크,반경)` | `near(water,3)` | 지정 반경 안에 해당 마스크 블록이 하나라도 있는 칸 |

### 3.4 지형 경사 · 조명 · 확률 · 노이즈 · 수식

| 함수 | 예시 | 의미 |
|---|---|---|
| `angle(범위)` | `angle(40..90)` | 지형 경사각(도 단위) |
| `surfaceangle(범위)` | `surfaceangle(0..30)` | 표면 법선 기준 경사각 |
| `bend(범위)` | `bend(0.5..2)`, `bend(-2..-0.5)` | 경사가 꺾이는 정도. 오르막이 시작되는 곳은 0보다 크고, 꺾여 내려가는 곳은 0보다 작음 |
| `peaks(범위)` | `peaks(1..)` | 양쪽이 모두 낮은 봉우리와 능선. 수는 옆 칸이 평균 몇 칸 낮은지(클수록 뾰족함) |
| `pits(범위)` | `pits(1..)` | 양쪽이 모두 높은 구덩이와 골. 수는 옆 칸이 평균 몇 칸 높은지(클수록 깊음) |
| `brightness(범위[,sky])` | `brightness(0..7)`, `brightness(15..15,sky)` | 블록 빛 또는 하늘 빛 밝기(`0..15`), 편집하기 전의 값 |
| `chance(비율)` | `chance(0.5)`, `chance(percent(25))` | 좌표·시드 기반 결정적 확률 통과 |
| `noise(종류,범위,size=n)` | `noise(simplex,0.3..0.7,size=16)` | 3D 노이즈(`simplex`, `perlin`, `ridged`, `voronoi`) 값이 범위에 드는 칸 |
| `expr(수식)` | `expr(y>64 && x<10)` | 수학식이 참(0이 아님)인 칸 |

---

## 4. 전역 마스크 4종 (`/bp mask`)

| 명령 | 역할 | 해제 |
|---|---|---|
| `/bp mask set <마스크>` | 모든 편집과 브러시가 바꿀 수 있는 대상 칸 제한 | `/bp mask set none` |
| `/bp mask source <마스크>` | 브러시·복사가 읽는 소스 블록 필터(불일치 칸은 공기로 취급) | `/bp mask source none` |
| `/bp mask transform <변환>` | 모든 편집·브러시의 전역 쓰기 좌표 변환 | `/bp mask transform none` |
| `/bp mask texture <마스크>` | 색 기반 패턴이 선택할 수 있는 블록 제한 | `/bp mask texture none` |

---

## 5. WorldEdit · FAWE 마스크 변환표

| WorldEdit / FAWE 표기 | BuildPali 정식 문법 |
|---|---|
| `stone,dirt` | `stone\|dirt` |
| `stone !air` | `stone&!air` |
| `>stone` | `above(stone)` |
| `<stone` | `below(stone)` |
| `#solid` / `#existing` / `#surface` | `solid()` / `notair()` / `surface()` |
| `%50` | `chance(0.5)` 또는 `chance(percent(50))` |
| `~stone` | `touching(stone)` |
| `^[facing=north]` | `[facing=north]` |
| `=y>64` | `expr(y>64)` |

---

## 관련 문서

- [패턴 문법 레퍼런스](PATTERNS_REFERENCE.md)
- [수식 · 사용자 정의 함수 레퍼런스](EXPRESSIONS_REFERENCE.md)
- [WorldEdit·FAWE에서 오기](../user-guides/FROM_WORLDEDIT.md)
