# 빌드빨리 (BuildPali) 공식 사용자 문서

> **명칭 안내**: 한글 공식 명칭은 **"빌드빨리"**이며, 영문 명칭 **`BuildPali`**는 발음과 명령어 표기를 위해 '빨리'를 `Pali`로 의역한 이름입니다.

**빌드빨리(BuildPali)**는 명령어(`/bp`)와 실시간 3D 에디터 GUI를 하나의 엔진으로 통합한 Fabric 기반 Minecraft 건축·지형·객체·AI 모드입니다.

수백 개의 흩어진 단축 명령을 외우는 대신 **`/bp <카테고리> <동작>`**이라는 한 가지 구조로 모든 기능을 정리하고, 화면에서 누른 버튼·기즈모·브러시도 똑같은 정식 명령으로 실행합니다.

---

## 빌드빨리의 세 가지 정체성

| 정체성 | 무엇이 다른가 |
|---|---|
| **카테고리 중심 명령 체계** | 모든 기능이 18개 카테고리로 나뉩니다. `selection sphere`는 구 모양 선택, `generate sphere`는 구 짓기, `edit rotate`는 제자리 회전, `clipboard rotate`는 클립보드 회전처럼 **앞 단어 하나만 보면 대상과 범위가 분명**합니다. |
| **명령어와 에디터 GUI가 하나** | `Right Shift`로 여는 에디터 GUI의 버튼, 기즈모 끌기, 브러시 클릭이 모두 `/bp` 명령으로 서버에 전달됩니다. 화면에서 한 작업을 명령으로 복사해 별칭·매크로로 재사용하고, 반대로 명령에서 만든 변수·프리셋을 GUI에서 바로 씁니다. |
| **재현 가능하고 안전한 고속 엔진** | `seed=`로 무작위 패턴을 재현하고, `for=`로 반복 작업을 한 번의 되돌리기로 묶습니다. 멀티플레이에서도 다른 사람이 수정한 블록을 덮지 않는 되돌리기, 서버 권위 권한 검사, 로컬 LLM·MCP 연동을 기본 제공합니다. |

---

## 30초 길잡이 — 나에게 맞는 시작점

- **처음 설치했다면** → [설치 및 5분 빠른 시작](guides/user-guides/GETTING_STARTED.md)에서 첫 선택, 채우기, 되돌리기, 에디터 열기까지 5분 안에 익히세요.
- **화면을 보며 3D로 작업하고 싶다면** → [에디터 GUI 가이드](guides/user-guides/EDITOR_GUI_GUIDE.md)에서 도크 배치, 기즈모, 단면 보기, 단축키를 확인하세요.
- **WorldEdit·FAWE에 익숙하다면** → [WorldEdit·FAWE에서 오기](guides/user-guides/FROM_WORLDEDIT.md)를 보세요. 기본 탑재된 `we_compat` 묶음 덕분에 `//set`, `//copy`, `/br`을 첫날부터 그대로 쓸 수 있습니다.
- **Axiom에 익숙하다면** → [Axiom에서 오기](guides/user-guides/FROM_AXIOM.md)에서 화면 대응표와 GUI↔명령 연동 방식을 확인하세요.
- **서버를 운영한다면** → [서버 관리 가이드](guides/user-guides/SERVER_ADMIN_GUIDE.md)에서 LuckPerms 권한, 땅 보호 연동, 작업량 제한을 설정하세요.

---

## 카테고리 지도 (BuildPali의 뼈대)

BuildPali의 모든 기능은 아래 카테고리 아래에 자리합니다. 원하는 작업의 카테고리를 눌러 해당 가이드를 열어 보세요.

```mermaid
flowchart LR
    BP["/bp"] --> A["영역 · 편집"]
    BP --> B["생성 · 도구"]
    BP --> C["복사 · 설계도 · 객체 · 엔티티"]
    BP --> D["기록 · 자동화 · 월드 · 이동"]
    BP --> E["AI · 시스템"]

    A --> A1["selection · edit · mask · near"]
    B --> B1["generate · tool"]
    C --> C1["clipboard · schematic · object · entity"]
    D --> D1["history · custom · run · world · navigate"]
    E --> E1["ai · system · help"]
```

### 1. 영역 · 편집

| 카테고리 | 하는 일 | 대표 명령 | 가이드 |
|---|---|---|---|
| `selection` | 직육면체·구·원기둥·타원체·올가미·마술봉 선택, 합/교/차 연산, 영역 저장, 물리 검사 | `/bp selection pos1`, `/bp selection connected`, `/bp selection check walk` | [선택 영역 가이드](guides/user-guides/SELECTION_GUIDE.md) |
| `edit` | 선택한 영역(또는 `box=`/`at=`)의 채우기, 교체, 벽·윤곽, 지형 다듬기, 이동·복제, 광원 배치, 수식 생성, 광석·동굴 | `/bp edit set`, `/bp edit replace`, `/bp edit light place`, `/bp edit deform` | [편집·패턴·마스크 가이드](guides/user-guides/EDIT_GUIDE.md) |
| `mask` | 다음 편집과 브러시에 자동으로 걸리는 전역 대상·소스·변환·텍스처 필터 | `/bp mask set`, `/bp mask source`, `/bp mask transform` | [편집·패턴·마스크 가이드](guides/user-guides/EDIT_GUIDE.md#전역-마스크-bp-mask) |
| `near` | **선택 영역 없이** 내 주변(또는 `at=`) 반경에 즉시 적용하는 정리, 액체 고정, 지형 조각, 식생, 표지판·상태 수정 | `/bp near drain`, `/bp near sculpt raise`, `/bp near dress decorations`, `/bp near state` | [주변 즉시 편집 가이드](guides/user-guides/NEAR_GUIDE.md) |

### 2. 생성 · 도구

| 카테고리 | 하는 일 | 대표 명령 | 가이드 |
|---|---|---|---|
| `generate` | 한 지점(`at=`)에 3D 도형 9종, 미로, 곡선·곡면, 이미지·지도 픽셀아트, 높이맵, 나무, 바닐라 지형지물·구조물, 글자, 지형 생성 | `/bp generate sphere`, `/bp generate maze`, `/bp generate image`, `/bp generate tree` | [생성 가이드](guides/user-guides/GENERATE_GUIDE.md) |
| `tool` | 손에 든 아이템에 40종 이상의 브러시·완드·명령 도구 연결, 좌/우클릭 분리, 휠 동작, 대칭 배치 | `/bp tool give selection`, `/bp tool brush sphere`, `/bp tool symmetry` | [브러시·도구 가이드](guides/user-guides/BRUSH_GUIDE.md) |

### 3. 복사 · 설계도 · 객체 · 엔티티

| 카테고리 | 하는 일 | 대표 명령 | 가이드 |
|---|---|---|---|
| `clipboard` | 선택 영역 복사·잘라내기·붙여넣기(엔티티·지연 복사 포함), 회전·반전·크기 조정, 플레이어 간 공유 | `/bp clipboard copy -e`, `/bp clipboard paste -a`, `/bp clipboard rotate 90` | [클립보드 가이드](guides/user-guides/CLIPBOARD_GUIDE.md) |
| `schematic` | `.nbt`, `.schem`, `.schematic`, `.litematic`, `.bpobj` 저장·불러오기, 공유 코드, 폴더 랜덤 배치, 시공 검증 | `/bp schematic save`, `/bp schematic load`, `/bp schematic code`, `/bp schematic verify start` | [설계도·기록 가이드](guides/user-guides/SCHEMATIC_AND_HISTORY_GUIDE.md) |
| `object` | 월드의 나무·건물·장식을 개별 객체로 자동 분리해 땅은 남긴 채 자유 각도 회전·크기 변경·수종 교체·반복 배치 | `/bp object scan`, `/bp object rotate 22.5`, `/bp object species spruce` | [오브젝트·엔티티 가이드](guides/user-guides/OBJECT_AND_ENTITY_GUIDE.md) |
| `entity` | 블록·아이템·글자 디스플레이와 갑옷 거치대 배치, 소수 칸 이동·중심 회전·크기 조절, 일괄 편집 | `/bp entity place block`, `/bp entity place armorstand`, `/bp entity rotate` | [오브젝트·엔티티 가이드](guides/user-guides/OBJECT_AND_ENTITY_GUIDE.md#엔티티-디스플레이와-갑옷-거치대-bp-entity) |

### 4. 기록 · 자동화 · 월드 · 이동

| 카테고리 | 하는 일 | 대표 명령 | 가이드 |
|---|---|---|---|
| `history` | 종류별·분기형 되돌리기/다시 실행, 멀티플레이 안전 되돌리기, 묶음 편집, 스냅샷, 주변 변경 추적과 롤백 | `/bp history undo`, `/bp history branch list`, `/bp history snapshot save`, `/bp history rollback` | [설계도·기록 가이드](guides/user-guides/SCHEMATIC_AND_HISTORY_GUIDE.md#기록과-되돌리기-bp-history) |
| `custom` | 타입 인자를 지원하는 별칭, `$변수`, 작업 녹화 매크로, 사용자 플래그, 저장 브러시, 프리셋 팩 공유 | `/bp custom alias add`, `/bp custom arguments add`, `/bp custom macro record`, `/bp custom preset list` | [자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md) |
| `run` | 바닐라(`/fill`, `/summon`)나 다른 모드 명령을 실행하고 바뀐 블록·엔티티를 `/bp history undo`로 되돌리기 | `/bp run fill $pos1 $pos2 dirt replace stone` | [자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md#바닐라타-모드-명령-연동-bp-run) |
| `world` | 로드된 청크 조명 재계산, 청크 사전 생성, 바이옴 조회 | `/bp world relight`, `/bp world chunk pregenerate`, `/bp world biome info` | [자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md#월드-관리-bp-world) |
| `navigate` | 시선 이동, 벽 통과, 층 오르내리기, 천장 붙기, 발판 설치, 끼임 탈출과 나침반 연동 | `/bp navigate jumpto`, `/bp navigate through`, `/bp navigate ascend` | [자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md#빠른-이동-bp-navigate) |

### 5. AI · 시스템 · 도움말

| 카테고리 | 하는 일 | 대표 명령 | 가이드 |
|---|---|---|---|
| `ai` | 로컬 LLM(Ollama·LM Studio) 또는 클라우드 모델 기반 자연어 건축 계획·승인 실행, 다단계 플래너, MCP 서버 | `/bp ai agent`, `/bp ai plan start`, `/bp ai mcp start` | [AI 에이전트 가이드](guides/ai/AI_AGENT_GUIDE.md) · [로컬 LLM 설정](guides/ai/LOCAL_LLM_GUIDE.md) |
| `system` | 비동기 작업 큐 일시정지/중지/취소, 이동 속도, 고속 모드·출력 설정, 에디터 열기, 수식 계산, 아이템 검색 | `/bp system job list`, `/bp system speed 3`, `/bp system configuration fast on` | [자동화·월드 가이드](guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md#시스템작업-제어-bp-system) · [서버 관리 가이드](guides/user-guides/SERVER_ADMIN_GUIDE.md) |
| `help` | 게임 안에서 카테고리별·명령별 사용법과 오타 제안을 즉시 조회 | `/bp help`, `/bp help edit set` | [명령어 종합 예시](guides/user-guides/COMMAND_GUIDE.md) · [전체 명령어 표](spec/COMMANDS.md) |

---

## 빠른 참조 문서

- **명령어를 한곳에서 찾아보려면**: [명령어 종합 예시](guides/user-guides/COMMAND_GUIDE.md) · [전체 명령어 트리 표](spec/COMMANDS.md)
- **다른 모드와 기능을 비교해 보려면**: [건축 도구 기능 비교](FEATURE_COMPARISON.md) · [성능 벤치마크](BENCHMARK.md)
- **개발자·기여자용 아키텍처와 명세를 찾으려면**: [GitHub 저장소 문서 색인](https://github.com/0LUCID0/BuildPali/blob/develop/docs/README.md)
