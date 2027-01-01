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
| **AI** (`buildpali-ai`) | 서버 · 클라이언트 | `/bp ai` 자연어 건축 에이전트, 다단계 플래너, 로컬 LLM(Ollama) 및 MCP 서버 | 선택 |

!!! tip "멀티플레이 설치 기준"
    서버에 `buildpali-core`만 설치해도 모든 `/bp` 명령과 브러시가 동작합니다. 플레이어 클라이언트에 `buildpali-gui`를 추가하면 에디터 GUI, 선택 상자 외곽선, 기즈모, 붙여넣기 미리보기까지 함께 사용할 수 있습니다.

!!! warning "크리에이티브 모드 전용 (기본값)"
    빌드빨리의 모든 도구와 명령은 크리에이티브·관전 모드 전용입니다. 서바이벌 모드에서는 나무 도끼와 나침반이 평범한 아이템으로 돌아갑니다. 서바이벌에서도 허용하려면 서버 권한 모드(LuckPerms 등)에서 `buildpali.survival`을 부여하세요. 자세한 권한 규칙은 [서버 관리 가이드](SERVER_ADMIN_GUIDE.md)를 참고하세요.

---

## 2. 첫 5분 튜토리얼

크리에이티브 월드에 들어왔다면 아래 네 단계를 그대로 따라 해 보세요.

### 1단계: 선택 완드로 영역 잡기

```bash
/bp tool give selection
```

받은 나무 도끼를 들고:

1. 첫 번째 모서리 블록을 **왼쪽 클릭** → `pos1` 지정
2. 대각선 반대 모서리 블록을 **오른쪽 클릭** → `pos2` 지정
3. 먼 블록을 찍고 싶다면 **웅크린 채(Shift)** 허공에서 왼쪽·오른쪽 클릭 (기본 256블록)

### 2단계: 블록 채우고 꾸미기

```bash
# 선택한 영역을 돌 벽돌로 채우기
/bp edit set stone_bricks

# 벽면만 세우고 위아래는 비우기
/bp edit walls weight(3,stone_bricks),mossy_stone_bricks,cracked_stone_bricks
```

### 3단계: 실수했다면 바로 되돌리기

```bash
/bp history undo
```

선택 영역 변경만 되돌리고 싶다면 `/bp history undo selection`, 블록 편집만 되돌리려면 `/bp history undo block`을 씁니다.

### 4단계: 에디터 GUI 열기

키보드의 **오른쪽 Shift**(`Right Shift`)를 누르면 3D 뷰포트를 보면서 도구·재료·기즈모를 다루는 에디터가 열립니다.

- Axiom과 함께 설치한 경우 기본 단축키는 `B`로 자동 전환됩니다.
- 채팅 명령으로도 열 수 있습니다: `/bp system gui open`
- 에디터 사용법 전체는 [에디터 GUI 가이드](EDITOR_GUI_GUIDE.md)에서 확인하세요.

---

## 3. BuildPali의 정체성: `/bp <카테고리> <동작>`

다른 건축 모드에서 수백 개의 명령 이름을 따로 외워야 했던 불편을 없애기 위해, 빌드빨리는 모든 기능을 **하나의 문법 규칙**으로 통일했습니다.

```text
/bp  <카테고리>  <동작>  <인자...>  [공통 옵션...]
 │        │         │         │            │
접두사   대상·분야  수행 작업  패턴·크기   mask= / box= / at= / seed= / for=
```

카테고리 이름만 보면 **어디에 작용하는 명령인지** 즉시 구분됩니다.

| 하고 싶은 일 | 선택 영역이 필요할 때 | 선택 없이 바로 할 때 |
|---|---|---|
| 구 만들기 / 구 선택 | `/bp selection sphere 10` | `/bp generate sphere stone 10` |
| 제자리 회전 / 클립보드 회전 | `/bp edit rotate 90` | `/bp clipboard rotate 90` |
| 블록 교체 | `/bp edit replace dirt stone` | `/bp near replace dirt stone 12` |
| 지형 깎기 | `/bp edit erode 2` | `/bp near erode 8` 또는 `/bp tool brush erode 8` |
| 바이옴 변경 | `/bp edit biome set forest` | `/bp near biome forest 16` |
| 미로 생성 | `/bp edit maze stone 3 1` | `/bp generate maze stone 31 31 3 1` |

!!! tip "탭 자동완성과 게임 안 도움말"
    `/bp ` 뒤에 `Tab` 키를 누르면 모든 카테고리가 나옵니다. 궁금한 명령은 `/bp help <카테고리>` 또는 `/bp help edit set`처럼 바로 조회할 수 있으며, 오타가 나면 비슷한 명령을 클릭 가능한 링크로 제안해 줍니다.

---

## 4. 어디서나 통하는 공통 옵션과 문법

한 번 익혀 두면 거의 모든 카테고리에서 똑같이 쓸 수 있는 핵심 도구들입니다.

### 공통 옵션 7가지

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

### GUI와 CLI는 완전히 같은 명령을 씁니다

에디터 GUI에서 버튼을 누르거나 기즈모를 움직이면 하단 상태바 왼쪽에 **방금 실행된 `/bp` 명령**이 표시됩니다. 이 줄을 클릭해 복사한 뒤 채팅, 별칭(`/bp custom alias`), 매크로(`/bp custom macro`)에 그대로 붙여넣어 자동화할 수 있습니다.

---

## 5. 다음으로 읽을 문서

- **화면으로 직관적으로 작업하기**: [에디터 GUI 가이드](EDITOR_GUI_GUIDE.md)
- **선택 영역 마스터하기**: [선택 영역 가이드](SELECTION_GUIDE.md)
- **패턴·마스크·선택 편집 배우기**: [편집·패턴·마스크 가이드](EDIT_GUIDE.md)
- **WorldEdit·FAWE 명령 그대로 쓰기**: [WorldEdit·FAWE에서 오기](FROM_WORLDEDIT.md)
- **Axiom에서 옮겨 오기**: [Axiom에서 오기](FROM_AXIOM.md)
