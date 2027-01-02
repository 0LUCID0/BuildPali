# 패턴 문법 레퍼런스 (Patterns)

**패턴(Pattern)**은 블록을 배치하는 모든 명령(`edit`, `generate`, `near`, `tool brush`)과 에디터 GUI의 **재료 칸**에서 *"무엇을 놓을 것인가"*를 표현하는 문법입니다.

<div class="bp-preview" data-grammar="pattern"></div>

<figure class="bp-scroll-frame" markdown>
<div class="bp-scroll-frame-bar">
  <span>에디터 GUI 패턴 편집기 ↔ CLI 패턴 문법 1:1 대칭</span>
  <span class="bp-scroll-frame-hint">스크롤 · 클릭하여 확대</span>
</div>
<div class="bp-scroll-viewport" markdown>
![빌드빨리 에디터 패턴 편집기 — 단일/혼합 블록, 색상·형태 필터, 슬롯 1~6, $프리셋 저장](../../assets/images/shot-editor-pattern-panel.png#only-dark)
![빌드빨리 에디터 패턴 편집기 — 단일/혼합 블록, 색상·형태 필터, 슬롯 1~6, $프리셋 저장](../../assets/images/shot-editor-pattern-panel-light.png#only-light)
</div>
<figcaption>색상·형태·카테고리 필터, Keep/Hand/Hotbar/Biome/Clip 단축 버튼, <code>$프리셋</code> 저장과 팩 공유가 명령어 <code>$이름</code>과 완전히 동기화됩니다</figcaption>
</figure>

---

## 1. 기본 블록 · 상태 · 태그

| 형식 | 예시 | 설명 |
|---|---|---|
| 단일 블록 | `stone`, `minecraft:deepslate_bricks` | 지정한 블록 ID 배치 (네임스페이스 생략 시 `minecraft:`) |
| 모드 블록 | `create:cogwheel` | 타 모드 블록 ID 그대로 지원 |
| 블록 상태 지정 | `oak_stairs[facing=north,half=top]` | 방향·반 블록 위치·물잠김 등 상태 포함 |
| 블록 태그 | `#planks`, `#wool`, `#terracotta` | 태그에 속한 블록을 균등 확률로 배치 |
| 변수 / GUI 프리셋 | `$wall`, `$roof[1]`, `$(wood)_stairs` | `/bp custom arguments` 변수 및 GUI 패턴 프리셋 이름 호출 |

---

## 2. 혼합 · 가중치 · 정확한 비율 · 시드

| 문법 | 예시 | 동작 |
|---|---|---|
| 균등 혼합 (`,`) | `stone,andesite,cobblestone` | 나열한 항목을 같은 비율로 무작위 선택 |
| 가중치 혼합 | `weight(5,stone_bricks),weight(2,mossy_stone_bricks),cracked_stone_bricks` | 지정 비율(5:2:1)로 무작위 선택 |
| 정확한 칸 수 | `exact(stone,weight(3,dirt))` | 확률 편차 없이 대상 칸의 정확히 25%·75% 개수를 무작위 자리에 배치 (브러시에서는 사용 불가) |
| 일부 상태 무작위 | `anystate(oak_stairs[half=bottom])` | 적은 속성만 고정하고 나머지 상태(`facing`, `shape` 등)를 칸마다 무작위 배치 |
| 시드 고정 (`seed=`) | `/bp edit set stone,andesite seed=42` | 블록 좌표 `(x, y, z)`와 `seed=` 해시로 계산해 멀티스레드 순서와 무관하게 언제나 동일한 결과 재현 |

!!! tip "마음에 든 무늬 다시 만들기"
    `seed=`를 생략하면 명령마다 새 시드를 뽑아 쓰고, 채팅 결과 메시지 끝에 `seed=<수>`를 함께 출력합니다. 그 숫자를 붙여 실행하면 같은 영역에 똑같은 무늬가 다시 만들어집니다.

---

## 3. 패턴 함수 전체 표

| 함수 | 시그니처 및 예시 | 동작 |
|---|---|---|
| `noise` | `noise(perlin,stone,andesite,cobblestone,size=8)` | 3D 절차적 노이즈(`perlin`, `simplex`, `ridged`, `voronoi`) 기반의 자연스러운 덩어리 분포 (`seed=`로 변형 가능) |
| `gradient` | `gradient(y,deepslate_bricks,stone_bricks,andesite,calcite,dither=blue)` | 축(`x`, `y`, `z`) 방향 그라디언트. `generate path line`에서는 `path`로 길을 따라. `dither=blue`(자연 블루 노이즈) · `dither=bayer`(규칙 무늬), `blend=0..1` 지원 |
| `cycle` | `cycle(white_wool,black_wool)` | 블록을 차례로 번갈아 배치: 체크무늬, 줄무늬 ([아래 설명](#alternate)) |
| `height` | `height(-60..0,deepslate,1..64,stone,65..120,calcite)` | 월드 Y 좌표 구간별 다른 패턴 배치 |
| `if` | `if(surface(),grass_block,stone)` | 첫째 인자 [마스크](MASKS_REFERENCE.md)가 참이면 둘째 패턴, 거짓이면 셋째 패턴 배치 |
| `keep` | `keep(#terracotta)` | 기존 블록의 상태 속성(방향·물잠김 등)은 그대로 유지하고 블록 종류만 교체 |
| `spaced` | `spaced(8,glowstone)` | 서로 3D 직선 거리 `n`블록보다 가깝지 않게 흩뿌림 |
| `spaced2d` | `spaced2d(4,poppy,dandelion)` | 가로(X/Z) 거리만 재서 땅 위에 꽃·가로등·나무를 고르게 배치 |
| `surfacelayer` | `surfacelayer(2,grass_block)` | 공기에 노출된 표면부터 아래 `n`칸까지만 패턴 적용 |
| `biomesurface` | `biomesurface()` | 각 칸 바이옴의 자연 지표 블록 배치 |
| `clipboard` | `clipboard()` | 현재 클립보드 내용을 3D 공간 반복 타일 패턴으로 사용 |
| `same` | `same()` | 원래 있던 블록을 변경하지 않고 유지 (`if`의 거짓 분기 등에 활용) |
| `hand` / `offhand` | `hand()`, `offhand()` | 주로 쓰는 손 / 왼손에 든 블록 |
| `slot` | `slot(5)` | 인벤토리 칸의 블록. 0~8이 핫바, 9~35가 그 위 칸이고, 비었으면 원래 블록을 유지 |
| `expr` | `expr(y%2+1)` | 식의 값이 옛 번호(마인크래프트 1.12)인 블록. 1은 `stone`, 2는 `grass_block` |
| `pos1` | `pos1([facing=east])` | `pos1` 위치 블록(상태·블록 엔티티 포함)을 가져오되 대괄호 안의 속성만 덮어씀 |

### 번갈아 놓기: 줄무늬와 체크무늬 (`cycle`) { #alternate }

블록을 차례로 번갈아, 순서대로 반복해 놓으려면 `cycle`을 씁니다. 서서히 바꾸려면 `gradient`를 씁니다.

<div class="bp-preview" data-grammar="pattern" data-kind="alternate"></div>

| 무늬 | 명령 | 규칙 |
|---|---|---|
| 체크무늬 | `/bp edit set cycle(white_wool,black_wool)` | 블록이 둘이면 이웃한 칸이 늘 다릅니다 |
| 대각선 줄무늬 | `/bp edit set cycle(white_wool,gray_wool,black_wool)` | 셋부터는 대각선으로 이어집니다 |
| 곧은 줄무늬 | `/bp edit set ignore(z,cycle2d(white_wool,black_wool,x=2))` | `x=2`는 줄의 너비. `ignore(z,…)`는 z 방향으로는 바뀌지 않게 합니다 |
| 큰 체크무늬 | `/bp edit set cycle2d(white_wool,black_wool,x=3,z=3)` | 가로 3칸, 세로 3칸짜리 타일. 높이까지 나누려면 `cycle3d(…,x=3,y=3,z=3)` |

무늬는 놓는 순서가 아니라 좌표로 정해집니다. `cycle`은 `x+y+z`로 고르므로 첫 블록이 선택 영역의 모서리에서 시작하지 않을 수 있습니다. 한 칸 밀고 싶으면 첫 블록을 목록 맨 뒤로 옮깁니다.

---

## 4. 표지판 · SNBT 블록 엔티티 · `pick()` · `cycle()`

```bash
# 1. 번호가 붙은 표지판 (exact로 감싸면 번호마다 정확히 한 칸씩 배치)
/bp edit set "exact(sign(oak_sign,'No. $i',i=1..20))"

# 2. 2중 번호 조합을 순서대로 배치 (cycle은 뒤쪽 변수 r이 먼저 증가)
/bp edit set "cycle(sign(oak_sign,'$f층 $r호',f=1..4,r=1..5))"

# 3. 계단형 범위와 조건 필터(where=)
/bp edit set "cycle(sign(oak_sign,'$f-$r',f=1..4,r=1..$f,where=$r!=3))"

# 4. 바닐라 SNBT를 넣는 nbt()와 칸마다 무작위로 하나를 뽑는 pick()
/bp edit set "nbt(chest,'{Lock:\"$k\"}',k=pick(red,blue,gold))"
```

- `nbt()` 안의 따옴표는 두 번(`''`) 써서 이스케이프합니다.
- `pick(1..9)` 또는 `pick(a,b)`는 범위(`i=1..9`)처럼 원소 목록을 늘리지 않고 **칸마다 하나를 무작위로 선택**합니다.
- 외부 파일(`config/buildpali/lists/<이름>.txt`)에서 줄 단위로 값을 읽는 `list(이름)` 사용법은 [수식 · 사용자 정의 함수 레퍼런스](EXPRESSIONS_REFERENCE.md)를 참고하세요.

---

## 관련 문서

- [마스크 문법 레퍼런스](MASKS_REFERENCE.md)
- [수식 · 사용자 정의 함수 레퍼런스](EXPRESSIONS_REFERENCE.md)
- [편집·패턴·마스크 가이드](../user-guides/EDIT_GUIDE.md)
