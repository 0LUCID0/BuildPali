# 패턴·마스크 문법 설계 (제안)

> 상태: **마스크(2026-12-06)·패턴(2026-12-07) 정규형 정하고 구현함**. 결정한 것은 **[정함]**, 아직 고를 것은 **[결정 필요]**로 표시합니다.

패턴(무엇을 놓을지)과 마스크(어디에 적용할지)의 문법을 하나의 구조로 정합니다. 목표는 셋입니다.

1. **기호 하나에 뜻 하나.** 패턴과 마스크에서 같은 글자가 다른 뜻이 되지 않게 합니다.
2. **이름 붙인 패턴을 부를 수 있게.** GUI에서 저장한 프리셋을 명령어에서 이름으로 부릅니다([제품 원칙](../spec/FEATURES.md#제품-원칙-정함) 3·4).
3. **GUI와 글이 서로 바뀌게.** 재료 칸·마스크 칸에서 만든 것은 글(명령어)로, 글은 다시 칸으로 그대로 돌아옵니다.

마스크(2026-12-06)와 패턴(2026-12-07) 모두 `/bp`에서 정규형만 받고 옛 WorldEdit·FAWE 형식은 `we_compat`가 바꿉니다. 같은 트리로 읽고, GUI와 기록에는 이 문서의 정규형으로 보여 줍니다.

## 1. 지금 문법의 문제 (WorldEdit·FAWE 조사, 2026-12-01)

조사한 문서: WorldEdit 패턴·마스크 문서, FAWE 패턴·마스크 문서(FAWE 쪽은 "개정 중" 표시).

| 문제 | 예 |
|---|---|
| `%`가 두 뜻 | 패턴 `50%stone`은 상대 비율, 마스크 `%50`은 절대 확률 |
| `,`가 두 뜻 | 패턴에서는 무작위 고르기, 마스크에서는 OR |
| AND 표기가 도구마다 다름 | WorldEdit은 공백(따옴표 필요), FAWE는 `&` |
| `^`가 두 뜻 | 패턴에서는 종류·상태 바꾸기, 마스크에서는 상태 맞추기 |
| `#`가 네 가지 | 출처(`#clipboard`), 수정자(`#offset`), 노이즈(`#simplex`), 위치(`#surface`) |
| 같은 이름, 다른 인자 | `#simplex`는 패턴에서 `scale 패턴`, 마스크에서 `scale min max`. `#offset`은 패턴을 받기도 마스크를 받기도 함 |
| 인자 괄호가 제각각 | `[k=v,...]`, `[a][b]`, `<a>`, `@[x,y,z]`, 공백 구분 |
| `!`의 범위가 암묵적 | `!dirt,stone`은 뒤 전체를 부정 |
| 태그 표기가 바닐라와 다름 | WorldEdit `##logs`, 바닐라 명령 `#logs` |
| 이름 붙인 패턴이 없음 | 두 도구 모두 저장·재사용·변수 없음 |

BP의 인자 변수(`/bp custom arguments add`, `$name`)는 이름 붙인 값을 이미 지원하지만, 패턴 문법 안의 `$`는 FAWE 바이옴 패턴(`$plains`)과 겹칩니다.

## 2. 설계안

### 2.1 구조 [정함]

명세: [CMD-MASK-02](../spec/USER_OPERATIONS.md)(마스크), [CMD-PAT-01·03](../spec/USER_OPERATIONS.md)(패턴).

모든 식은 다섯 가지 조각으로 이뤄집니다.

| 조각 | 형태 | 예 |
|---|---|---|
| 블록 | 바닐라 블록 문법 그대로: id, `[상태]`, `{NBT}` | `oak_stairs[facing=north]`, `chest{Lock:"key"}` |
| 태그 | 바닐라 명령과 같은 `#` | `#logs`, `#minecraft:leaves` |
| 함수 | `이름(인자, 이름=값)` | `noise(simplex, stone, dirt, size=10)` |
| 이름 붙인 값 | `$이름` | `$my_wall`, `$my_wall.2` |
| 연산자 | 아래 표 | `stone,dirt`, `stone&!air` |

`#` 뒤에 괄호가 오지 않으면 태그, 괄호 대신 함수는 항상 `이름(...)`입니다. 출처·노이즈·변형·위치는 모두 함수입니다. 그래서 `#`의 뜻은 태그 하나뿐입니다.

### 2.2 연산자 [정함]

명세: [CMD-MASK-02](../spec/USER_OPERATIONS.md), [CMD-PAT-01](../spec/USER_OPERATIONS.md)(`weight`).

| 기호 | 패턴에서 | 마스크에서 |
|---|---|---|
| `,` | 무작위로 고르기 | 쓰지 않음(오류, `|`를 안내) |
| `weight(n,p)` | 비율(상대값). `weight(3,stone),dirt` | 쓰지 않음 |
| `|` | 쓰지 않음 | OR |
| `&` | 쓰지 않음 | AND |
| `!` | 쓰지 않음 | NOT. 바로 뒤 한 조각에만 걸림. 범위는 괄호로 `!(stone | dirt)` |
| `( )` | 묶기 | 묶기 |

비율 표기 **[정함, 2026-12-06]**: `weight(3,stone),dirt`(함수). 처음 정한 `stone:3`은 `:`가 네임스페이스와 붙어 읽기 어렵고(`minecraft:stone:3`) 옛 데이터 값(`wool:3` = 색)으로 읽힐 수 있어 바꿨습니다. 마인크래프트 표기와 연산자가 아니면 함수라는 규칙 하나로 맞춥니다. 비율은 상대값이고(기본 1) 합이 100일 필요가 없으므로 WorldEdit의 `50%stone,50%dirt`는 `weight(50,stone),weight(50,dirt)`로 바로 옮겨집니다.

### 2.3 함수 목록 (초안, BP 파서와 대조함)

한 이름은 패턴과 마스크에서 같은 인자 구조를 씁니다. 'P'는 패턴, 'M'은 마스크에서 쓰는 함수입니다. 'BP 지금' 칸은 2026-12-01 기준 파서(`PatternFunctions`·`MaskParser` 등) 구현을 바탕으로 정리한 것입니다(✓ 있음, ✗ 없음).

인자 규칙 **[정함, 2026-12-06]** (명세: [CMD-MASK-04](../spec/USER_OPERATIONS.md)):

- **나누기:** 함수 안에서는 `,`가 가장 약합니다. `[ ]`·`( )` 밖의 `,`에서 인자를 먼저 나누고 조각마다 읽으므로 `touching(stone|dirt,1..3)`은 `touching((stone|dirt), 1..3)`입니다. 패턴의 섞기 목록을 한 인자로 넘기려면 괄호로 묶습니다: `weight(3,(stone,dirt))`.
- **순서:** 바닐라 명령(`/setblock x y z 블록 [mode]`)과 같이 ① 꼭 필요한 설정(좌표·수·종류) ② 대상(블록·마스크·패턴, 여러 개면 이어서) ③ 생략할 수 있는 것 ④ 이름 붙인 인자(`size=10`)는 맨 끝. 예: `offset(0,-1,0,stone)`, `touching(stone[,1..3])`, `weight(3,stone)`, `noise(simplex, stone, dirt, size=10)`, `gradient(y, stone, dirt, dither=blue)`.

**패턴**

| 분류 | 함수 | 뜻 | 옛 형식 | BP 지금 |
|---|---|---|---|---|
| 출처 | `hand()`, `offhand()`, `pos1()` | 손·다른 손에 든 블록, 첫 점의 블록(상태와 데이터까지). `hand([facing=east])`처럼 상태를 덧씌움 | `hand`, `offhand`, `pos1`, `hand[facing=east]` | ✓ |
| 출처 | `slot(n)` | 그 칸의 블록 | `slot5` | ✗ |
| 출처 | `hotbar()` | 핫바 블록 중 하나 | `#hotbar` | ✓ (BP 추가) |
| 출처 | `clipboard()`, `clipboard(x,y,z)` | 클립보드 블록 | `#clipboard@[x,y,z]`, `#copy` | ✓ |
| 출처 | `fullcopy(...)` | 스키매틱·폴더·주소의 블록 | FAWE `#fullcopy` | ✗ |
| 유지 | `existing()` | 있던 블록 그대로 | `##`, `#existing` | ✓ |
| 바꾸기 | `keep(stairs)`, `keep([waterlogged=false])` | 종류나 상태만 바꾸고 나머지 유지 | `^acacia_stairs`, `^[..]` | ✓ |
| 바꾸기 | `typeswap(a, b)` | 이름의 일부를 바꿔 같은 계열로 | FAWE `#typeswap`, `#ts` | ✓ |
| 무작위 | `anystate(oak_log)`, `anystate(#logs)` | 아무 상태 | `*oak_log`, `##*logs` | ✓ |
| 태그 | `#logs` | 태그의 블록 중 하나 | `##logs` | ✓ (`##` 표기) |
| 노이즈 | `noise(simplex|perlin|ridged|voronoi, 패턴..., size=, seed=)` | 노이즈로 고르기 | `#simplex`, `#perlin`, `#rmf`, `#voronoi` | ✓ |
| 비율 | `weight(n, p)` | 상대 비율로 섞기(기본 1) | `50%stone`, `stone:3` | ✓ (정규형) |
| 흩기·층 | `scatter(밀도, 패턴)`, `surfacelayer(깊이, 패턴)` | 일부 칸에만 / 표면 위 N층 | `#scatter[0.3](stone)`, `%2%stone` | ✓ (BP 추가) |
| 흩기 | `spaced(거리, 패턴)`, `spaced2d(거리, 패턴)` | 서로 거리보다 가깝지 않게 흩뿌리기(입체 / 가로만) | 없음 | ✓ (BP 추가) |
| 그라데이션 | `gradient(축, 패턴..., from=, to=, dither=, blend=, curve=, cut=)` | 축(x·y·z·radial·line(...)·sphere(...), 길을 놓을 때는 path)을 따라 섞기. `dither=`는 섞는 방식(`none`·`blue`·`bayer`), `blend=`은 섞이는 폭(`0.3`) | `#gradient`, `#grad` | ✓ (BP 추가) |
| 높이 | `height(범위, 패턴, ...)` | 높이 구간마다 다른 패턴(양 끝 포함, 구간 밖은 그대로) | 없음(`edit layers`를 대신함) | ✓ (BP 추가) |
| 고르기 | `pick(p, ...)` | 목록에서 하나를 골라 편집 전체에 쓰기 | | ✓ |
| 고르기 | `exact(p, ...)` | 비율대로 정확한 칸 수를 무작위 자리에([CMD-PAT-14](../spec/USER_OPERATIONS.md)) | | ✓ |
| 펼치기 | `spread(dx,dy,dz, p)`, `solidspread(...)`, `surfacespread(거리, p)` | 무작위로 흩뜨려 고르기 | `#spread`, `#solidspread`, `#surfacespread` | ✓ |
| 위치 | `offset(이동량,p)`, `offset(x,y,z,p)`, `randomoffset(x,y,z, p)`, `relative(p)` | 떨어진 곳의 값 / 클릭 기준 | `#offset`, `#randomoffset`, `#relative`, `#rel` | ✓ |
| 위치 | `linear(p)`, `linear2d(p, ...)`, `linear3d(p, ...)` | 좌표로 돌아가며(`linear`는 x+y+z 순서, 처리 순서와 무관) | `#linear`, `#l2d`, `#l3d` | ✓ |
| 위치 | `buffer(p)`, `buffer2d(p)`, `noaxis(x|y|z, p)` | 같은 칸 반복 막기 / 축 무시 | `#buffer`, `#buffer2d`, `#!x` | ✓ |
| 조건 | `if(마스크, 참일 때, 거짓일 때)` | 마스크로 갈라 놓기 | FAWE `#mask` | ✓ |
| 바이옴 | `biome(plains)` | 바이옴 칠하기(블록 유지) | `$plains`, `#biome[plains]` | ✓ |
| 바이옴 | `biomesurface()` | 그 바이옴에 맞는 표면 블록 | BP `#biome`(인자 없음) | ✓ (BP 추가, 이름이 FAWE `#biome[..]`와 겹침) |
| 색 | `color(c)`, `lighten()`, `darken()`, `anglecolor()`, `saturate(r,g,b)`, `desaturate(%)`, `averagecolor(r,g,b)` | 색 기반 블록 고르기 | FAWE 색 함수 | ✓ |
| 식 | `expr(...)` | 식으로 값 | `=...` | ✗ (패턴에는 없음) |
| 블록 데이터 | `nbt(블록, '틀', i=1..20)`, `sign(표지판, '줄', ...)` | 데이터가 든 블록, 범위의 수마다 하나, 범위가 여럿이면 조합마다 하나([CMD-PAT-16](../spec/USER_OPERATIONS.md)). 고정된 데이터는 바닐라처럼 블록의 `{NBT}`로도 씀 | WorldEdit `oak_sign|글` | ✓ (`|` 형식 없음) |

무작위로 고르는 패턴(섞기 목록, `weight`, `scatter`, `spread` 무리, `hotbar()`)은 칸의 위치와 명령의 시드로 고릅니다(`PositionRandom`). 그래서 같은 시드면 같은 칸에 같은 블록이 나오고, 어느 스레드가 어떤 순서로 칸을 처리해도 결과가 같습니다. 시드는 패턴 문법이 아니라 명령 단어 `seed=`로 줍니다(사양은 [USER_OPERATIONS](../spec/USER_OPERATIONS.md)의 `CMD-SEED-01`).

**마스크 [정함, 2026-12-06, 구현함: `MaskParser`, `MaskFunctions`]**

| 분류 | 정규형 | 뜻 | WorldEdit·FAWE 형식(`we_compat`가 변환) |
|---|---|---|---|
| 연산 | `a&b`, `a|b`, `a^b`, `!a`, `( )` | AND, OR, XOR(둘 중 하나만), NOT, 묶기. 우선순위 `!` > `&` > `^` > `|` | 공백, `,` |
| 블록 | `stone`, `minecraft:stone`, `oak_stairs[facing=north]` | 마인크래프트 블록 표기 | 같음 |
| 상태 | `[facing=north]`, `[waterlogged]` | 블록 무관하게 상태가 맞음 / 속성이 있음. 적은 속성은 모두 있어야 함 | `^[..]`(속성 없는 블록도 통과) → `([a=b]|![a])`, `^=[..]` → `[a=b]` |
| 태그 | `#logs` | 태그의 블록 | `##logs` |
| 높이 | `y(65..)`, `y(..127)`, `y(64..128)` | 높이, 양 끝 포함 | |
| 식 | `expr(y<64 && x<0)` | 식이 참인 곳 | `=y<64&&x<0` |
| 상수 | `true`, `false` | 전부 / 없음 | `all`, `any` / `none` |
| 이름 | `existing()`, `solid()`, `fullcube()`, `air()`, `surface()`, `wall()`, `underground()`, `region()`, `natural()`, `ores()`, `logs()`, `leaves()`, `liquid()`, `hotbar()` | 이름 붙은 마스크. 인자가 없어도 `()` 필수 | `#existing`, `#solid`, `#surface`·`exposed`, `#region`·`#sel` 등 |
| 위치 | `above(m)`, `below(m)`, `offset(이동량,m)`, `offset(x,y,z,m)`, `within(중심,반경)`, `axis(x|y|z)` | 아래·위·떨어진 곳이 m, 축 | `>m`, `<m`, `#offset[..]`, `#xaxis` |
| 이웃 | `touching(m)`, `touching(m,1..3)`, `beside(m,1..4)` | 이웃 수가 범위 안(위아래 포함 / 옆만). 기본 `1..6`, `1..4` | `~m`, `~[m][1][3]`, `#adjacent[..]`, `#beside` |
| 이웃 | `around(m,14..26)`, `near(m,거리)` | 모서리까지 26칸 중 개수 / 거리(블록) 안에 m이 있음 | 없음 (BP 추가) |
| 무작위 | `chance(0.5)`, `noise(simplex|perlin|ridged|voronoi, 0.3..0.7, size=16)` | 확률 / 노이즈 값의 구간(0..1), 무늬 크기(블록) | `%50` → `chance(percent(50))`, `#simplex[s][a][b]` → `noise(simplex,percent(a..b),size=s)` |
| 지형 | `angle(40..50)`, `roc(..)`, `extrema(..)`, `surfaceangle(..)`, `radius(2..3)`, `brightness(0..7[,sky])` | 경사·곡률·거리·밝기 | `/[0.5][1]` → `angle(slope(0.5..1))`, `/[30d][45d]` → `angle(30..45)`, `#roc`, `#extrema`, `{[..]`, `#brightness` |
| 바이옴 | `biome(desert)` | 바이옴 | `$desert` |
| 데이터 | (없음) | 같은 종류 / 같은 상태 | FAWE `#id`, `#data` |

마스크에서 정한 것:

- **괄호는 셋, 뜻은 하나씩.** `[ ]`는 마인크래프트 블록 상태만, `( )`는 묶기와 함수 호출, `{ }`는 NBT만(예약, 아직 구현 안 함). 별칭의 자리도 `$이름`이라 중괄호를 쓰지 않습니다([CMD-SYS-ALIAS-02](../spec/USER_OPERATIONS.md)).
- **함수는 `이름(인자)`, 인자가 없어도 `()`.** 괄호 없는 이름은 블록입니다(`air`는 블록 공기). 블록이 아닌 함수 이름을 괄호 없이 쓰면 `solid()`처럼 고친 형태를 알려 주며 거절합니다.
- **범위는 마인크래프트의 `a..b`.** 인자는 쉼표로 나눕니다(`touching(stone,1..3)`).
- **수는 그 값의 기본 단위, 다른 단위는 단위 함수로 [정함, 2026-12-06]** (명세: [CMD-MASK-04](../spec/USER_OPERATIONS.md)). 범위와 수는 모두 실수입니다. 기본 단위는 비율·확률·노이즈 값 0..1(바닐라 `random_chance`와 같음), 각도는 도(바닐라 회전과 같음), 거리·크기는 블록, 밝기는 0..15. 다른 단위로 쓴 수는 그 단위의 이름으로 감쌉니다: `percent(30)`, `deg(30)`, `rad(0.5)`, `slope(0.5)`(기울기). 단위 함수는 수 하나나 범위(`percent(30..70)`)를 받고, 그 자리의 기본 단위로 바꿉니다. 그래서 식(`=...`)에서는 `deg(30)`이 라디안이 됩니다(`sin`, `cos`이 라디안을 받음). 그 값이 받지 않는 단위(`chance(deg(30))`)는 거절합니다. `30d` 같은 접미사는 쓰지 않습니다.
- **기본값이 있는 인자는 이름 붙인 인자.** `noise(simplex, 0.3..0.7, size=16)`. 이름 없이 생략할 수 있는 인자는 종류만 보고도 갈리는 하나만 둡니다(`touching(stone,1..3)`의 범위).
- **바닐라에 이름이 있으면 그 이름.** `solid`, `replaceable`, `offset`, `chance`, `height`, `biome`.
- **`^`는 XOR만.** 마인크래프트에서 `^`·`~`는 로컬·상대 좌표이므로, 마스크 첫머리의 `^`·`~`는 받지 않습니다. 좌표를 받는 함수(`offset(^0,^0,^1,m)`)가 생겨도 괄호 안이라 섞이지 않습니다.
- **명령 인자는 괄호 밖의 공백까지.** `touching(stone, 1..3)`처럼 괄호 안의 공백은 인자에 남습니다(마인크래프트 `@e[..]`와 같음).
- **`/bp`는 WorldEdit·FAWE 마스크 형식을 받지 않습니다.** 치면 바꿔 쓴 형태(`>stone` → `above(stone)`)를 보여 주며 거절합니다. 변환은 `we_compat` 팩의 자리표시자 타입 `wemask`만 합니다(`WorldEditMasks`).

대조에서 나온 것:

- **이름 정리가 필요한 곳**: BP의 `#biome`(인자 없이 표면 블록)은 FAWE의 `#biome[plains]`(바이옴 칠하기)와 이름이 같습니다. 정규형에서는 `biomesurface()`와 `biome(plains)`로 나눕니다.
- **BP가 이미 정규형 쪽으로 와 있는 것**: 마스크의 `&`, `|`, 높이 마스크. 정규형으로 옮기는 비용이 작습니다.
- **없는 것 [정함: 정규형에 넣고 구현은 나중]**: 패턴의 `slot`, `#fullcopy`, 패턴의 식, 마스크의 `#id`·`#data`. 문법과 이름은 지금 정해 두고, 구현 전까지는 읽을 때 "아직 지원하지 않음"으로 거절합니다(조용히 무시하지 않음).
- **BP만 있는 것**: `scatter`, `gradient`, `hotbar`, `biomesurface`, `height`, `natural`·`ores` 같은 이름 마스크. 정규형 함수 이름을 위 표대로 붙입니다.

표지판·머리·스포너의 `|` 데이터(`oak_sign|글`)는 `sign(...)`이나 `nbt(...)`로 씁니다. 함수 이름은 영어 하나로 두고, GUI에는 번역된 이름으로 보입니다.

### 2.4 이름 붙인 값 (프리셋)

명세: [CMD-SYS-ARGS-01](../spec/USER_OPERATIONS.md), [CMD-PAT-13](../spec/USER_OPERATIONS.md). 표기는 [`COMMAND_FORM_DESIGN.md`](COMMAND_FORM_DESIGN.md) 3장이 정합니다.

`$이름`은 프리셋과 인자 변수를 함께 가리킵니다. **[정함]**

- 프리셋 파일의 `patterns`, `masks` 칸과 `/bp custom arguments`의 변수는 같은 이름 공간입니다. 재료 칸에서 저장한 패턴 = 그 이름의 값. 같은 이름이 두 곳에서 오면 가져올 때 묻습니다.
- `$이름.2`는 목록의 두 번째, `pick($이름)`은 비율에 따라 하나입니다. 고르기는 글을 바꾸는 치환이 아니라 패턴 함수라서, 같은 시드면 같은 것이 나옵니다.
- 정규형에서는 바이옴이 `biome(plains)`이므로 `$`는 이름 붙인 값만 뜻합니다. `$plains`는 그런 이름의 값이 없고 바이옴이 있으면 `biome(plains)`를 보여 주며 거절합니다.

### 2.5 호환 입력과 정규형

명세: [CMD-MASK-05](../spec/USER_OPERATIONS.md), [CMD-PAT-06](../spec/USER_OPERATIONS.md)(옛 형식 거절), [CMD-PAT-07](../spec/USER_OPERATIONS.md)(아직 없는 함수).

- **[정함, 2026-12-07]** 마스크와 패턴 모두 `/bp`는 WorldEdit·FAWE 형식을 받지 않고, 바꾼 정규형(`WorldEditMasks`, `WorldEditPatterns`)을 보여 주며 거절합니다. 옛 형식 변환은 `we_compat` 팩의 자리표시자 타입 `wemask`·`wepattern`만 합니다. 읽은 결과는 같은 트리이고, 기록·GUI·내보내기에는 정규형으로 보여 줍니다.
- 한 식 안에서 두 형식을 섞으면 오류로 하고, 정규형으로 고친 식을 함께 보여 줍니다. 명령 팔레트와 입력 칸에서는 Tab으로 고친 식을 받아들일 수 있습니다. **[정함]** 명령 팔레트·입력 칸의 Tab 받아들이기는 구현을 확인하지 않았습니다.
- **[정함, 2026-12-13]** 저장된 패턴·마스크(프리셋 묶음, `.bpbrush`, GUI 재료 칸)는 불러올 때 고치지 않습니다. 출시 전 한 판 원칙([`AGENTS.md`](../../AGENTS.md))대로 옛 표기의 대체 경로를 코드에 두지 않고, 옛 표기가 남았으면 실행할 때 바꾼 형태와 함께 거절됩니다([CMD-PAT-06](../spec/USER_OPERATIONS.md), [CMD-MASK-05](../spec/USER_OPERATIONS.md)). 개발자의 로컬 데이터는 로컬에서 고칩니다.

### 2.6 문법 (EBNF)

ISO EBNF 표기입니다: `=` 정의, `,` 이어짐, `|` 고르기, `[ ]` 있어도 되고 없어도 됨, `{ }` 0번 이상 반복, `" "` 글자 그대로, `(* *)` 설명. 연산자 앞뒤 공백은 무시합니다. 다만 한 단어를 받는 명령 인자는 괄호 밖 공백에서 끝납니다(`PatternArgumentType`).

**마스크 [정함, 구현과 같음: `MaskParser`]** (높이와 `=` 식 줄은 [`COMMAND_FORM_DESIGN.md`](COMMAND_FORM_DESIGN.md) 2.1의 `y(...)`, `expr(...)`가 표준)

```ebnf
mask       = "=" , expression          (* 맨 앞의 = : 뒤 전체가 식, && || 공백 그대로 *)
           | or ;
or         = xor , { "|" , xor } ;
xor        = and , { "^" , and } ;
and        = unary , { "&" , unary } ;          (* 우선순위: ! > & > ^ > | *)
unary      = { "!" } , primary ;
primary    = "(" , mask , ")"
           | height
           | "expr" , "(" , expression , ")"
           | "=" , expression          (* 하위 호환 식 형식: 맨 위의 & 나 | 하나 앞까지 *)
           | call
           | "true" | "false"
           | tag
           | block
           | state ;
height     = "y" , ( ">" | "<" ) , int
           | "y" , "=" , int , [ ".." , int ] ;
call       = name , "(" , [ args ] , ")" ;   (* 인자가 없어도 () *)
args       = value , { "," , value } , { "," , name , "=" , value }   (* 이름 붙인 인자는 맨 끝 *)
           | name , "=" , value , { "," , name , "=" , value } ;
value      = range | bound | mask | name ;   (* 어느 것인지는 함수가 정함 *)
range      = bound , ".." , bound | bound , ".." | ".." , bound | unit , "(" , range , ")" ;
bound      = number | unit , "(" , number , ")" ;
unit       = "percent" | "deg" | "rad" | "slope" ;   (* 그 자리의 기본 단위로 바꿈 *)
number     = [ "-" ] , digit , { digit } , [ "." , digit , { digit } ] ;
int        = [ "-" ] , digit , { digit } ;
tag        = "#" , id ;
block      = id , [ state ] , [ nbt ] ;
state      = "[" , property , { "," , property } , "]" ;
property   = name , [ "=" , value ] ;  (* 값이 없으면 "그 속성이 있음" *)
nbt        = "{" , ? 마인크래프트 SNBT ? , "}" ;           (* 예약, 아직 구현 안 함 *)
id         = [ name , ":" ] , path ;
name       = letter , { letter | digit | "_" } ;
expression = ? 식 언어 (ExpressionParser) ? ;
```

EBNF 밖의 규칙(읽은 뒤 거절):

- 함수마다 받는 인자: `MaskFunctions`의 쓰는 법 표. 틀리면 그 쓰는 법을 보여 줍니다.
- 괄호 없는 이름은 블록. 블록이 아닌 함수 이름이면 `solid()`처럼 고친 형태를 보여 줍니다.
- 마스크 사이의 `,`와 공백은 `|`, `&`로 고친 형태를 보여 줍니다.
- WorldEdit·FAWE 형식(첫 글자 `< > % $ / { ~ ^`, `##`, `#이름[`, 태그가 아닌 `#함수이름`)은 `WorldEditMasks`가 바꾼 형태를 보여 줍니다. 연산자 바로 뒤의 `^`도 xor가 아니라 이 형식으로 봅니다.

**패턴 [정함, 2026-12-07, 구현과 같음: `PatternParser`, `PatternFunctions`]**

```ebnf
pattern    = item , { "," , item } ;   (* 둘 이상이면 무작위 또는 weight에 따라 고르기 *)
item       = "(" , pattern , ")"
           | weight
           | call
           | ref
           | tag
           | block ;
weight     = "weight" , "(" , number , "," , item , ")" ;   (* 상대 비율, 기본 1. percent() 가능. 섞인 것에 주려면 weight(3,(stone,dirt)) *)
call       = name , "(" , [ args ] , ")" ;                  (* 인자가 없어도 () 필수 *)
args       = value , { "," , value } , { "," , name , "=" , value }   (* 이름 붙인 인자는 맨 끝 *)
           | name , "=" , value , { "," , name , "=" , value } ;
value      = bound | pattern | mask | name ;                (* 어느 것인지는 함수가 정함 *)
ref        = "$" , name , [ "." , int ] | "$(" , name , ")" ;   (* 명령 전 ArgsService가 먼저 치환 *)
```

EBNF 밖의 패턴 규칙(읽은 뒤 거절):

- 괄호 없는 함수 이름(`hand`, `clipboard` 등)이 블록이 아니면 `hand()`처럼 고친 형태를 보여 주며 거절합니다.
- WorldEdit·FAWE 형식(`50%stone`, `stone:3`, `##`, `^`, `*`, `$plains`, `%2%stone`, `#simplex[...]`, `#gradient[...]`, `#hand`, `#color:...` 등)은 `WorldEditPatterns`가 바꾼 형태를 보여 주며 거절합니다.
- 예약 함수(`slot()`, `fullcopy()`, `expr()`)는 "아직 지원하지 않음"으로 거절합니다.

`block`, `tag`, `range`, `number`, `mask`는 위 마스크 문법의 것과 같습니다.

## 3. 예

| 하려는 일 | WorldEdit·FAWE | 정규형(제안) |
|---|---|---|
| 돌 3 : 흙 1 | `75%stone,25%dirt` | `weight(3,stone),dirt` |
| 통나무 태그 아무 상태 | `##*logs` | `anystate(#logs)` |
| 계단으로 바꾸되 방향 유지 | `^oak_stairs` | `keep(oak_stairs)` |
| 공기 위에 있는 돌 | `stone >air` | `stone & above(air)` |
| 흙이나 돌이 아닌 것 | `!dirt,stone` | `!(dirt | stone)` |
| 64 아래만 | `=y<64` | `y(..63)` 또는 `expr(y < 64)` |
| 저장한 벽 재료 | (없음) | `$my_wall` |
| 노이즈로 돌·안산암 | `#simplex[10][stone,andesite]` | `noise(simplex, stone, andesite, size=10)` |

## 4. 아직 보지 않은 것

- WorldEdit 식(expression) 문서는 읽지 않았습니다. `expr(...)` 안의 문법은 지금 BP 식 문법을 따른다고만 가정했습니다.
- BP 파서와의 대조(2.3)는 파서 소스의 문자열과 분기만 읽은 것입니다. 각 형식이 실제로 동작하는지, 인자 기본값이 무엇인지는 실행해 보지 않았습니다. 마스크 `#clipboard` 지원 여부는 확인하지 못했습니다.
- 성능(함수 호출 형태가 파싱·실행 속도에 주는 영향)은 보지 않았습니다.
