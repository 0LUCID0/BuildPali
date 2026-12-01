# 패턴·마스크 문법 설계 (제안)

> 상태: **뼈대 정함, 세부 검토 중** (2026-12-01). 결정한 것은 **[정함]**, 아직 고를 것은 **[결정 필요]**로 표시합니다. 함수 목록(2.3)은 아직 초안입니다.

패턴(무엇을 놓을지)과 마스크(어디에 적용할지)의 문법을 하나의 구조로 정합니다. 목표는 셋입니다.

1. **기호 하나에 뜻 하나.** 패턴과 마스크에서 같은 글자가 다른 뜻이 되지 않게 합니다.
2. **이름 붙인 패턴을 부를 수 있게.** GUI에서 저장한 프리셋을 명령어에서 이름으로 부릅니다([GUI 화면 명세](gui-development/GUI_SCREEN_SPEC.md) 설계 원칙 3·4).
3. **GUI와 글이 서로 바뀌게.** 재료 칸·마스크 칸에서 만든 것은 글(명령어)로, 글은 다시 칸으로 그대로 돌아옵니다.

WorldEdit·FAWE 문법은 계속 읽습니다(호환 입력). 같은 트리로 읽고, GUI와 기록에는 이 문서의 정규형으로 보여 줍니다.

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

BP의 인자 변수(`/bp args add`, `$name`)는 이름 붙인 값을 이미 지원하지만, 패턴 문법 안의 `$`는 FAWE 바이옴 패턴(`$plains`)과 겹칩니다.

## 2. 설계안

### 2.1 구조 [정함]

모든 식은 다섯 가지 조각으로 이뤄집니다.

| 조각 | 형태 | 예 |
|---|---|---|
| 블록 | 바닐라 블록 문법 그대로: id, `[상태]`, `{NBT}` | `oak_stairs[facing=north]`, `chest{Lock:"key"}` |
| 태그 | 바닐라 명령과 같은 `#` | `#logs`, `#minecraft:leaves` |
| 함수 | `이름(인자, 이름=값)` | `noise(simplex, scale=10, stone, dirt)` |
| 이름 붙인 값 | `$이름` | `$myWall`, `$myWall[2]`, `$myWall?` |
| 연산자 | 아래 표 | `stone:3, dirt:1` |

`#` 뒤에 괄호가 오지 않으면 태그, 괄호 대신 함수는 항상 `이름(...)`입니다. 출처·노이즈·변형·위치는 모두 함수입니다. 그래서 `#`의 뜻은 태그 하나뿐입니다.

### 2.2 연산자 [정함]

| 기호 | 패턴에서 | 마스크에서 |
|---|---|---|
| `,` | 무작위로 고르기 | 쓰지 않음(오류, `|`를 안내) |
| `:n` | 비율(상대값). `stone:3, dirt:1` | 쓰지 않음 |
| `|` | 쓰지 않음 | OR |
| `&` | 쓰지 않음 | AND |
| `!` | 쓰지 않음 | NOT. 바로 뒤 한 조각에만 걸림. 범위는 괄호로 `!(stone | dirt)` |
| `( )` | 묶기 | 묶기 |

비율 표기 **[정함]**: `stone:3, dirt:1`. 콜론 뒤가 숫자일 때만 비율이므로 네임스페이스(`minecraft:stone`)와 겹치지 않습니다. 비율은 상대값이고 합이 100일 필요가 없습니다.

### 2.3 함수 목록 (초안, BP 파서와 대조함)

한 이름은 패턴과 마스크에서 같은 인자 구조를 씁니다. 'P'는 패턴, 'M'은 마스크에서 쓰는 함수입니다. 'BP 지금' 칸은 2026-12-01 `PatternParser`·`FawePatternSyntax`·`MaskParser`·`FaweMaskSyntax`에서 읽은 것입니다(✓ 있음, ✗ 없음).

**패턴**

| 분류 | 함수 | 뜻 | 옛 형식 | BP 지금 |
|---|---|---|---|---|
| 출처 | `hand()` | 손에 든 블록 | `hand`, `#hand` | ✓ |
| 출처 | `offhand()`, `slot(n)`, `pos1()` | 다른 손·슬롯·첫 점의 블록 | `offhand`, `slot5`, `pos1` | ✗ |
| 출처 | `hotbar()` | 핫바 블록 중 하나 | `#hotbar` | ✓ (BP 추가) |
| 출처 | `clipboard(offset=x,y,z)` | 클립보드 블록 | `#clipboard@[x,y,z]`, `#copy` | ✓ |
| 출처 | `fullcopy(...)` | 스키매틱·폴더·주소의 블록 | FAWE `#fullcopy` | ✗ |
| 유지 | `existing()` | 있던 블록 그대로 | `##`, `#existing` | ✓ |
| 바꾸기 | `keep(stairs)`, `keep([waterlogged=false])` | 종류나 상태만 바꾸고 나머지 유지 | `^acacia_stairs`, `^[..]` | ✓ |
| 바꾸기 | `typeswap(a, b)` | 이름의 일부를 바꿔 같은 계열로 | FAWE `#typeswap`, `#ts` | ✓ |
| 무작위 | `anystate(oak_log)`, `anystate(#logs)` | 아무 상태 | `*oak_log`, `##*logs` | ✓ |
| 태그 | `#logs` | 태그의 블록 중 하나 | `##logs` | ✓ (`##` 표기) |
| 노이즈 | `noise(simplex|perlin|ridged|voronoi, scale=, 패턴...)` | 노이즈로 고르기 | `#simplex`, `#perlin`, `#rmf`, `#voronoi` | ✓ |
| 흩기 | `scatter(밀도, 패턴)` | 일부 칸에만 놓기 | `#scatter[0.3](stone)` | ✓ (BP 추가) |
| 그라데이션 | `gradient(축, 패턴..., dither, curve=)` | 축(x·y·z·선·구·방사)을 따라 섞기 | `#gradient`, `#grad` | ✓ (BP 추가) |
| 펼치기 | `spread(dx,dy,dz, p)`, `solidspread(...)`, `surfacespread(거리, p)` | 무작위로 흩뜨려 고르기 | `#spread`, `#solidspread`, `#surfacespread` | ✓ |
| 위치 | `offset(x,y,z, p)`, `randomoffset(x,y,z, p)`, `relative(p)` | 떨어진 곳의 값 / 클릭 기준 | `#offset`, `#randomoffset`, `#relative`, `#rel` | ✓ |
| 위치 | `linear(p)`, `linear2d(p, ...)`, `linear3d(p, ...)` | 좌표 순서로 돌아가며 | `#linear`, `#l2d`, `#l3d` | ✓ |
| 위치 | `buffer(p)`, `buffer2d(p)`, `noaxis(x|y|z, p)` | 같은 칸 반복 막기 / 축 무시 | `#buffer`, `#buffer2d`, `#!x` | ✓ |
| 조건 | `if(마스크, 참일 때, 거짓일 때)` | 마스크로 갈라 놓기 | FAWE `#mask` | ✓ |
| 바이옴 | `biome(plains)` | 바이옴 칠하기(블록 유지) | `$plains`, `#biome[plains]` | ✓ |
| 바이옴 | `biomesurface()` | 그 바이옴에 맞는 표면 블록 | BP `#biome`(인자 없음) | ✓ (BP 추가, 이름이 FAWE `#biome[..]`와 겹침) |
| 색 | `color(c)`, `lighten()`, `darken()`, `anglecolor()`, `saturate(r,g,b)`, `desaturate(%)`, `averagecolor(r,g,b)` | 색 기반 블록 고르기 | FAWE 색 함수 | ✓ |
| 식 | `expr(...)` | 식으로 값 | `=...` | ✗ (패턴에는 없음) |
| 블록 데이터 | 블록의 `{NBT}` | 표지판 글·머리 주인·스포너 | WorldEdit `oak_sign|글` | ✗ (`|` 형식 없음) |

**마스크**

| 분류 | 함수 | 뜻 | 옛 형식 | BP 지금 |
|---|---|---|---|---|
| 연산 | `a & b`, `a | b`, `!a`, `( )` | AND, OR, NOT, 묶기 | 공백·`&`, `,`·`|`, `!` | ✓ (`&`, `|`는 BP가 이미 받음) |
| 맞추기 | `state(facing=north)`, `state!(...)` | 상태가 맞는 블록(`!`는 엄격) | `^[..]`, `^=[..]` | ✓ |
| 태그 | `#logs` | 태그의 블록 | `##logs` | ✓ (`##` 표기) |
| 위치 | `above(m)`, `below(m)` | 아래·위 블록이 m | `>m`, `<m` | ✓ |
| 위치 | `near(m, min=1, max=8)`, `beside(m, ...)` | 이웃(위아래 포함 / 옆만) | `~m`, `#beside` | ✓ |
| 위치 | `offset(x,y,z, m)` | 떨어진 곳이 m | `#offset` | ✓ |
| 위치 | `height(64..128)`, `height(> 64)` | 높이 | BP `y>64`, `y=64..128` | ✓ (BP 추가) |
| 위치 | `angle(min, max)`, `radius(min, max)`, `surfaceangle(...)` | 경사·거리 | FAWE `/`, `{`, `#surfaceangle` | ✓ |
| 무작위 | `chance(50)`, `noise(simplex, scale=, min=, max=)` | 확률 / 노이즈 범위 | `%50`, `#simplex`, `#noise` | ✓ |
| 이름 | `existing()`, `solid()`, `air()`, `surface()`, `underground()`, `wall()`, `liquid()`, `axis(x|y|z)` | 이름 붙은 기본 마스크 | `#existing`, `#solid`, `#surface`·`exposed`, `#wall`, `fluids`, `#xaxis` | ✓ |
| 이름 | `region()`, `region(live)` | 선택 영역(지금 / 계속 따라감) | `#region`·`#sel`, `#dregion`·`#dsel` | ✓ |
| 이름 | `natural()`, `ores()`, `logs()`, `leaves()`, `wood()`, `extrema()`, `brightness(min, max)`, `hotbar()` | BP 추가 이름 마스크 | `natural`, `ores`, `#brightness`, `#hotbar` 등 | ✓ (BP 추가) |
| 상수 | `true`, `false` | 전부 / 없음 | `true`, `all`, `any` / `false`, `none` | ✓ |
| 바이옴 | `biome(plains)` | 바이옴 | `$plains` | ✓ |
| 식 | `expr(y < 64 && x < 0)` | 식이 참인 곳 | `=...` | ✓ |
| 클립보드 | `clipboard()` | 클립보드에 블록이 있는 곳 | WorldEdit `#clipboard` | 확인 필요 |
| 데이터 | `id()`, `data()` | 같은 종류 / 같은 상태 | FAWE `#id`, `#data` | ✗ |

대조에서 나온 것:

- **이름 정리가 필요한 곳**: BP의 `#biome`(인자 없이 표면 블록)은 FAWE의 `#biome[plains]`(바이옴 칠하기)와 이름이 같습니다. 정규형에서는 `biomesurface()`와 `biome(plains)`로 나눕니다.
- **BP가 이미 정규형 쪽으로 와 있는 것**: 마스크의 `&`, `|`, 높이 마스크. 정규형으로 옮기는 비용이 작습니다.
- **없는 것 [정함: 정규형에 넣고 구현은 나중]**: 패턴의 `offhand`·`slot`·`pos1`, `#fullcopy`, 패턴의 식, 표지판·머리·스포너 데이터, 마스크의 `#id`·`#data`. 문법과 이름은 지금 정해 두고, 구현 전까지는 읽을 때 "아직 지원하지 않음"으로 거절합니다(조용히 무시하지 않음).
- **BP만 있는 것**: `scatter`, `gradient`, `hotbar`, `biomesurface`, `height`, `natural`·`ores` 같은 이름 마스크. 정규형 함수 이름을 위 표대로 붙입니다.

표지판·머리·스포너의 `|` 데이터(`oak_sign|글`)는 블록의 `{NBT}`로 씁니다. 함수 이름은 영어 하나로 두고, GUI에는 번역된 이름으로 보입니다.

### 2.4 이름 붙인 값 (프리셋)

`$이름`은 프리셋과 인자 변수를 함께 가리킵니다. **[정함]**

- 프리셋 파일의 `patterns`, `masks` 칸과 `/bp args`의 변수는 같은 이름 공간입니다. 재료 칸에서 저장한 패턴 = 그 이름의 값. 같은 이름이 두 곳에서 오면 가져올 때 묻습니다.
- `$이름[2]`(목록의 두 번째), `$이름?`(비율에 따라 하나)는 지금 인자 변수 문법 그대로.
- 정규형에서는 바이옴이 `biome(plains)`이므로 `$`는 이름 붙인 값만 뜻합니다. 호환 입력의 `$plains`는 그런 이름의 값이 없을 때만 바이옴으로 읽고, 기록에는 `biome(plains)`로 남깁니다.

### 2.5 호환 입력과 정규형

- WorldEdit·FAWE 형식은 계속 받습니다. 읽은 결과는 같은 트리이고, 기록·GUI·내보내기에는 정규형으로 보여 줍니다.
- 한 식 안에서 두 형식을 섞으면 오류로 하고, 정규형으로 고친 식을 함께 보여 줍니다. 명령 팔레트와 입력 칸에서는 Tab으로 고친 식을 받아들일 수 있습니다. **[정함]**
- 별칭·매크로에 저장된 옛 형식은 그대로 동작합니다.

## 3. 예

| 하려는 일 | WorldEdit·FAWE | 정규형(제안) |
|---|---|---|
| 돌 3 : 흙 1 | `75%stone,25%dirt` | `stone:3, dirt:1` |
| 통나무 태그 아무 상태 | `##*logs` | `anystate(#logs)` |
| 계단으로 바꾸되 방향 유지 | `^oak_stairs` | `keep(oak_stairs)` |
| 공기 위에 있는 돌 | `stone >air` | `stone & above(air)` |
| 흙이나 돌이 아닌 것 | `!dirt,stone` | `!(dirt | stone)` |
| 64 아래만 | `=y<64` | `expr(y < 64)` |
| 저장한 벽 재료 | (없음) | `$myWall` |
| 노이즈로 돌·안산암 | `#simplex[10][stone,andesite]` | `noise(simplex, scale=10, stone, andesite)` |

## 4. 아직 보지 않은 것

- WorldEdit 식(expression) 문서는 읽지 않았습니다. `expr(...)` 안의 문법은 지금 BP 식 문법을 따른다고만 가정했습니다.
- BP 파서와의 대조(2.3)는 파서 소스의 문자열과 분기만 읽은 것입니다. 각 형식이 실제로 동작하는지, 인자 기본값이 무엇인지는 실행해 보지 않았습니다. 마스크 `#clipboard` 지원 여부는 확인하지 못했습니다.
- 성능(함수 호출 형태가 파싱·실행 속도에 주는 영향)은 보지 않았습니다.
