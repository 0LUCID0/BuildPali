# 설치 및 5분 빠른 시작

빌드빨리(BuildPali)를 설치하고 첫 영역 선택, 채우기, 되돌리기, 에디터 GUI 열기, 그리고 `/bp <카테고리>` 문법의 핵심 규칙까지 5분 안에 익히는 안내입니다.

---

## 1. 설치와 모듈 구성

빌드빨리는 Fabric 로더와 Fabric API 위에서 동작합니다. 필요한 기능만 골라 넣거나 전체 모듈을 함께 설치할 수 있습니다.

| 모듈 | 설치 위치 | 역할 | 필수 여부 |
|---|---|---|---|
| **Core** (`buildpali-core`) | 서버 · 클라이언트 | 선택, 편집, 도형, 브러시, 클립보드, 기록, 오브젝트, 엔티티, `/bp` 명령 엔진 | 필수 |
| **GUI** (`buildpali-gui`) | 클라이언트 | `Right Shift` 에디터 화면, 3D 기즈모, 도킹 패널, 유령 미리보기, 단면 보기 | 권장 |
| **3DIO** (`buildpali-3dio`) | 서버 · 클라이언트 | `.schem`(WorldEdit/FAWE/Axiom), `.schematic`, `.litematic` 읽기/내보내기, 설계도 시공 검증 | 선택 |
| **Terrain** (`buildpali-terrain`) | 서버 · 클라이언트 | 절차적 지형 생성(`/bp generate terrain`) 및 고급 지형 브러시 | 선택 |
| **AI** (`buildpali-ai`, 준비 중) | 서버 · 클라이언트 | `/bp ai` 자연어 건축 에이전트, 다단계 플래너, 로컬 LLM(Ollama) 및 MCP 서버 | 선택 |

!!! tip "멀티플레이 설치 기준"
    서버에 `buildpali-core`만 설치하면 모드가 없는 플레이어도 `/bp` 명령과 브러시를 씁니다. 에디터, 선택 상자 외곽선, 기즈모, 붙여넣기 미리보기는 플레이어의 게임에 `buildpali-core`와 `buildpali-gui`를 모두 설치해야 보입니다.

!!! warning "크리에이티브 모드 전용 (기본값)"
    빌드빨리의 모든 도구와 명령은 크리에이티브·관전 모드 전용입니다. 서바이벌 모드에서는 나무 도끼와 나침반이 평범한 아이템으로 돌아갑니다. 서바이벌에서도 허용하려면 서버 권한 모드(LuckPerms 등)에서 `buildpali.survival`을 부여하세요. 자세한 권한 규칙은 [서버 관리 가이드](SERVER_ADMIN_GUIDE.md)를 참고하세요.

---

## 2. 첫 5분 튜토리얼 (명령어 ↔ GUI 1:1 대칭)

빌드빨리는 **명령어와 에디터 GUI가 완전히 같은 서버 엔진**을 공유합니다. 아래 좌·우 대칭 패널에서 편한 쪽으로 따라 해 보세요.

<div class="bp-symmetry" markdown>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--cli">:material-console: CLI · 명령어 (/bp)</span>

```bash
# 1. 선택 완드(나무 도끼) 받기 — 좌클릭 pos1, 우클릭 pos2
/bp tool give selection

# 2. 선택한 영역의 벽면만 가중치 패턴으로 세우기
/bp edit walls weight(3,stone_bricks),mossy_stone_bricks,cracked_stone_bricks seed=42  # (1)!

# 3. 실수했다면 즉시 되돌리기
/bp history undo  # (2)!

# 4. 3D 에디터 GUI 열기
/bp system gui open
```

1. `weight(3,stone_bricks)`는 돌 벽돌 비율을 3배로 높이고, `seed=42`는 같은 자리에서 같은 무늬를 재현합니다.
2. 선택 영역만 되돌리려면 `/bp history undo selection`, 블록만 되돌리려면 `/bp history undo block`을 씁니다.
</div>
<div class="bp-sym-col" markdown>
<span class="bp-sym-badge bp-sym-badge--gui">:material-monitor-dashboard: GUI · 에디터 (Right Shift)</span>

1. ++rshift++로 에디터를 엽니다(Axiom 공존 시 ++b++).
2. 좌측 **선택** 도구로 월드에서 상자를 드래그합니다.
3. 좌측 **재료** 칸에서 블록·패턴을 고르고 뷰포트 선택 바의 **벽**을 누릅니다.
4. ++ctrl+z++로 되돌리거나 하단 상태바의 `/bp` 명령을 클릭해 복사합니다.

<div class="bp-sym-scroll" markdown>
![빌드빨리 에디터 GUI 첫 화면](../../assets/images/shot-editor-hero.png#only-dark)
![빌드빨리 에디터 GUI 첫 화면](../../assets/images/shot-editor-hero-light.png#only-light)
</div>
</div>
</div>

<figure class="bp-shot" markdown>
![명령어(CLI)와 에디터 GUI의 1:1 대칭 구조](../../assets/images/cli-gui-symmetry.svg)
<figcaption>클릭하여 확대 — GUI에서 만든 $프리셋은 명령어에서 바로 쓰고, 명령어로 만든 별칭은 Ctrl+P 팔레트에서 바로 부릅니다</figcaption>
</figure>

---

## 3. BuildPali의 정체성: `/bp <카테고리> <동작>`

다른 건축 모드에서 수백 개의 명령 이름을 따로 외워야 했던 불편을 없애기 위해, 빌드빨리는 모든 기능을 **하나의 문법 규칙**으로 통일했습니다.

<figure class="bp-shot" markdown>
![빌드빨리 통합 명령 구조 해부도](../../assets/images/command-anatomy.svg)
<figcaption>앞 단어(카테고리)가 대상을, 두 번째 단어가 동작을 결정하며 뒤쪽 공통 옵션은 모든 카테고리에서 동일하게 동작합니다</figcaption>
</figure>

카테고리 이름만 보면 **어디에 작용하는 명령인지** 즉시 구분됩니다.

| 하고 싶은 일 | 선택 영역이 필요할 때 | 선택 없이 바로 할 때 |
|---|---|---|
| 구 만들기 / 구 선택 | `/bp selection sphere 10` | `/bp generate sphere stone 10` |
| 제자리 회전 / 클립보드 회전 | `/bp edit rotate 90` | `/bp clipboard rotate 90` |
| 블록 교체 | `/bp edit replace dirt stone` | `/bp near replace dirt stone 12` |
| 지형 깎기 | `/bp edit erode 2` | `/bp near erode 8` 또는 `/bp tool brush erode 8` |
| 바이옴 변경 | `/bp edit biome set forest` | `/bp near biome forest 16` |
| 미로 생성 | `/bp edit maze stone 3 1` | `/bp generate maze stone 31 31 3 1` |

<figure class="bp-shot" markdown>
![edit, near, tool brush 3자 비교](../../assets/images/edit-near-brush.svg)
<figcaption>선택 영역 대량 편집은 edit, 선택 없는 주변 즉시 작업은 near, 마우스 연속 붓질은 tool brush로 깔끔하게 나뉩니다</figcaption>
</figure>

!!! tip "탭 자동완성과 게임 안 도움말"
    `/bp ` 뒤에 ++tab++ 키를 누르면 모든 카테고리가 나옵니다. 궁금한 명령은 `/bp help <카테고리>` 또는 `/bp help edit set`처럼 바로 조회할 수 있으며, 오타가 나면 비슷한 명령을 클릭 가능한 링크로 제안해 줍니다.

---

## 4. 어디서나 통하는 공통 옵션과 `$변수`

한 번 익혀 두면 거의 모든 카테고리에서 똑같이 쓸 수 있는 핵심 옵션 7가지입니다.

| 옵션 | 역할 | 예시 |
|---|---|---|
| `mask=<마스크>` | 조건에 맞는 칸만 수정 | `/bp edit set stone mask=!air&y(64..)` |
| `box=x1,y1,z1..x2,y2,z2` | 현재 선택을 건드리지 않고 임시 상자에 편집 적용 | `/bp edit set glass box=pos1..10,70,20` |
| `at=x,y,z` | 생성·주변 편집의 기준 위치 지정 (`aim`, `pos1`, `pos2` 가능) | `/bp generate sphere oak_log 6 at=aim` |
| `dir=<방향>` | 도형·미로의 방향 지정 (`up`, `down`, `north`, `south`, `east`, `west`, `me`) | `/bp generate cylinder oak_log 2 12 dir=east` |
| `scale=<배율>` | 도형 축별 확대·축소 (`scale=2` 또는 `scale=1,2,1`) | `/bp generate sphere stone 6 scale=1,2,1` |
| `seed=<정수>` | 무작위 패턴·동굴·미로를 같은 결과로 재현 | `/bp edit set stone,andesite seed=42` |
| `for=(...)` | 변수를 바꿔 가며 한 줄을 반복 실행(한 번에 되돌리기) | `/bp generate sphere stone 3 at=$i*10,64,0 for=(i=1..5)` |

### `$변수`로 자주 쓰는 팔레트와 숫자 재사용

```bash
# 1. 변수 등록
/bp custom arguments add wall weight(3,stone_bricks),mossy_stone_bricks,cracked_stone_bricks

# 2. 어느 명령에서나 $이름으로 호출
/bp edit walls $wall
/bp generate cylinder $wall 5 12 -h
```

---

## 5. 다음으로 읽을 문서

<div class="grid cards" markdown>

-   :material-monitor-dashboard:{ .lg .middle } **에디터 GUI 가이드**

    ---

    5영역 화면 구성, 3D 기즈모, 단면 보기, 명령 팔레트와 단축키를 자세히 알아봅니다.

    [:octicons-arrow-right-24: 보러 가기](EDITOR_GUI_GUIDE.md)

-   :material-selection-drag:{ .lg .middle } **선택 영역 가이드 (`selection`)**

    ---

    완드 단축키, 구·원기둥·올가미·마술봉 선택, 합/교/차 연산과 물리 검사를 익힙니다.

    [:octicons-arrow-right-24: 보러 가기](SELECTION_GUIDE.md)

-   :material-wall:{ .lg .middle } **편집 · 패턴 · 마스크 가이드 (`edit` · `mask`)**

    ---

    가중치·노이즈·그라디언트 패턴, 마스크 함수, 최소 광원 배치와 실전 레시피를 배웁니다.

    [:octicons-arrow-right-24: 보러 가기](EDIT_GUIDE.md)

-   :material-swap-horizontal:{ .lg .middle } **WorldEdit · Axiom에서 오기**

    ---

    기존에 쓰던 명령(`//set`, `/br`)이나 에디터 화면에 대응하는 기능을 빠르게 찾습니다.

    [:octicons-arrow-right-24: WorldEdit 안내](FROM_WORLDEDIT.md) · [Axiom 안내](FROM_AXIOM.md)

</div>
