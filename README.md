# 빌드빨리 (BuildPali)

> **명칭 안내**: 한글 공식 명칭은 **"빌드빨리"**이며, 영문 명칭 **`BuildPali`**는 발음 및 식별자 표기 편의를 위해 '빨리'를 `Pali`로 의역한 표기입니다.

**Fabric 기반 Minecraft 건축·지형·객체·AI 통합 모드.**  
모든 기능을 **`/bp <카테고리> <동작>`** 한 가지 문법으로 정리하고, `Right Shift` 에디터 GUI의 버튼·기즈모·브러시까지 똑같은 서버 권위 명령으로 통합합니다.

- **공식 사용자 문서 웹페이지 (GitHub Pages)**: [한국어](https://0lucid0.github.io/BuildPali/) · [English](https://0lucid0.github.io/BuildPali/en/)
- **저장소 안 사용자 문서 홈**: [`docs/index.md`](docs/index.md) · [`docs/en/index.md`](docs/en/index.md)
- **개발자·명세 전체 색인**: [`docs/README.md`](docs/README.md)

![빌드빨리 통합 에디터 GUI — 선택 상자, 3D 기즈모, 도구 작업 공간, 명령 팔레트](docs/assets/images/shot-editor-hero.png)

---

## 빠른 시작 & 사용자 가이드 (카테고리 중심)

처음 시작하는 사용자부터 WorldEdit·FAWE·Axiom 숙련자, 서버 관리자까지 바로 찾아볼 수 있도록 **카테고리별 가이드**를 제공합니다.

| 시작하기 | 설명 |
|---|---|
| [설치 및 5분 빠른 시작](docs/guides/user-guides/GETTING_STARTED.md) | 모듈 구성, 첫 선택·채우기·되돌리기, `/bp <카테고리>` 문법과 공통 옵션(`mask=`, `box=`, `at=`, `seed=`, `for=`) |
| [에디터 GUI 가이드](docs/guides/user-guides/EDITOR_GUI_GUIDE.md) | `Right Shift` 통합 에디터, 5영역 도킹 화면, 3D 기즈모, 단면 보기, 명령 팔레트, 단축키 |
| [WorldEdit·FAWE에서 오기](docs/guides/user-guides/FROM_WORLDEDIT.md) | 기본 탑재 `we_compat` 묶음으로 `//set`, `//copy`, `/br` 그대로 시작하기 |
| [Axiom에서 오기](docs/guides/user-guides/FROM_AXIOM.md) | Axiom 기능 대응표와 GUI↔명령 1:1 연동 활용법 |

### BuildPali 카테고리 지도

| 묶음 | 카테고리 | 가이드 |
|---|---|---|
| **영역 · 편집** | `selection` · `edit` · `mask` · `near` | [선택](docs/guides/user-guides/SELECTION_GUIDE.md) · [편집·패턴·마스크](docs/guides/user-guides/EDIT_GUIDE.md) · [주변 즉시 편집](docs/guides/user-guides/NEAR_GUIDE.md) |
| **생성 · 도구** | `generate` · `tool` | [도형·미로·이미지·경로](docs/guides/user-guides/GENERATE_GUIDE.md) · [브러시·도구·대칭](docs/guides/user-guides/BRUSH_GUIDE.md) |
| **복사 · 설계도 · 객체 · 엔티티** | `clipboard` · `schematic` · `object` · `entity` | [클립보드](docs/guides/user-guides/CLIPBOARD_GUIDE.md) · [설계도·기록](docs/guides/user-guides/SCHEMATIC_AND_HISTORY_GUIDE.md) · [오브젝트·엔티티](docs/guides/user-guides/OBJECT_AND_ENTITY_GUIDE.md) |
| **기록 · 자동화 · 월드 · 이동** | `history` · `custom` · `run` · `world` · `navigate` · `system` | [설계도·기록](docs/guides/user-guides/SCHEMATIC_AND_HISTORY_GUIDE.md) · [자동화·월드·이동·시스템](docs/guides/user-guides/AUTOMATION_AND_WORLD_GUIDE.md) |
| **AI · MCP · 서버 운영** | `ai` · 서버 권한/제한 | [AI 에이전트](docs/guides/ai/AI_AGENT_GUIDE.md) · [로컬 LLM 설정](docs/guides/ai/LOCAL_LLM_GUIDE.md) · [서버 관리](docs/guides/user-guides/SERVER_ADMIN_GUIDE.md) |
| **레퍼런스 · FAQ** | 패턴 · 마스크 · 수식 · 설정 · 명령표 | [패턴](docs/guides/reference/PATTERNS_REFERENCE.md) · [마스크](docs/guides/reference/MASKS_REFERENCE.md) · [수식·함수](docs/guides/reference/EXPRESSIONS_REFERENCE.md) · [서버 설정](docs/guides/reference/SERVER_CONFIG_REFERENCE.md) · [전체 명령표](docs/spec/COMMANDS.md) · [FAQ](docs/guides/reference/FAQ.md) |
| **개발자 · 기여** | `:api` (MIT) · PR 규칙 | [개발자 API](docs/guides/reference/DEVELOPER_API_GUIDE.md) · [기여자 가이드라인](CONTRIBUTING.md) · [타 모드 기능 비교](docs/FEATURE_COMPARISON.md) · [벤치마크](docs/BENCHMARK.md) |

---

## 모듈 구조

모든 모듈 간 공유 계약·모델·절차적 지형/노이즈/지오메트리 코드는 `:api`에 위치하며, 각 `*:logic` 서브프로젝트는 **오직 `:api`에만 의존**합니다.

| 모듈 | 서브프로젝트 | 설명 |
|------|-------------|------|
| [`:api`](api/README.md) | `:api` | 플랫폼 독립 공유 계약·인터페이스·3D 메시/복셀·노이즈/하이트맵/브러시 계약 (Minecraft 의존 없음) |
| [`:core`](core/README.md) | `:core:logic`, `:core:mod-fabric-1_21_1` | 선택 영역, 편집 세션, 클립보드, 기록, 도형, 마스크, 오브젝트, 엔티티, `/bp` 명령어 및 패킷 엔진 |
| [`:gui`](gui/README.md) | `:gui:mod-fabric-1_21_1` | Dear ImGui 기반 인게임 에디터 UI (도킹 패널, 3D 기즈모, 유령 미리보기, 테마 시스템, 인게임 테스트 하네스) |
| [`:terrain`](terrain/README.md) | `:terrain:logic`, `:terrain:mod-fabric-1_21_1` | 지형 브러시 구현체, 수력/열 침식, 절차적 지형 생성 |
| [`:3dio`](3dio/README.md) | `:3dio:logic`, `:3dio:mod-fabric-1_21_1` | `.schem`, `.schematic`, `.litematic` 입출력 및 설계도 시공 검증 |
| [`:ai`](ai/README.md) | `:ai:logic`, `:ai:mod-fabric-1_21_1` | AI 건축 에이전트·다단계 플래너·MCP 도구 서버 및 `/bp ai` |

---

## 개발 빠른 실행

```powershell
# 모든 모듈 통합 클라이언트 실행
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient

# GUI 인게임 테스트 하네스 실행
.\gradlew.bat :gui:mod-fabric-1_21_1:runClient -PguiTest=true

# 전체 빌드 및 정적 검증 (staticAudit, checkLogging, checkUiSymbols 포함)
.\gradlew.bat check
```

### 문서 사이트 로컬 미리보기 (MkDocs Material)

```powershell
pip install mkdocs-material
mkdocs serve
```

---

## 개발 문서 안내 (Single Source of Truth)

전체 문서 색인은 [`docs/README.md`](docs/README.md)를 참고하세요.

- **아키텍처 & 모듈 경계**: [`docs/STRUCTURE.md`](docs/STRUCTURE.md), [`docs/guides/ARCHITECTURE_RUNTIME.md`](docs/guides/ARCHITECTURE_RUNTIME.md)
- **개발 환경 & 실행 옵션**: [`docs/guides/dev-environment.md`](docs/guides/dev-environment.md), [`docs/guides/DEVELOPER_PITFALLS.md`](docs/guides/DEVELOPER_PITFALLS.md)
- **GUI 렌더링 & 클리핑**: [`docs/guides/gui-development/RENDERING_CLIPPING_GUIDE.md`](docs/guides/gui-development/RENDERING_CLIPPING_GUIDE.md)
- **네트워크 패킷 명세**: [`docs/guides/networking/PACKET_SPECIFICATION.md`](docs/guides/networking/PACKET_SPECIFICATION.md)
