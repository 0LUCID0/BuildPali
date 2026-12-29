# 빌드빨리 (BuildPali)

> **명칭 안내**: 한글 공식 명칭은 **"빌드빨리"**이며, 영문 명칭 **`BuildPali`**는 발음 및 식별자 표기 편의를 위해 '빨리'를 `Pali`로 의역한 표기입니다.

Fabric 1.21.1(JDK 21) 기반 Minecraft 월드 편집·지형·3D 입출력·AI 보조 건축 모드.

## 모듈 구조

모든 모듈 간 공유 계약·모델·절차적 지형/노이즈/지오메트리 코드는 `:api`에 위치하며, 각 `*:logic` 서브프로젝트는 **오직 `:api`에만 의존**합니다.

| 모듈 | 서브프로젝트 | 설명 |
|------|-------------|------|
| [`:api`](api/README.md) | `:api` | 플랫폼 독립 공유 계약·인터페이스·3D 메시/복셀·노이즈/하이트맵/브러시 계약 (Minecraft 의존 없음) |
| [`:core`](core/README.md) | `:core:logic`, `:core:mod-fabric-1_21_1` | 선택 영역, 편집 세션, 클립보드, 히스토리, 도형, 마스크, `/bp` 명령어 및 패킷 엔진 |
| [`:gui`](gui/README.md) | `:gui:mod-fabric-1_21_1` | Dear ImGui 기반 인게임 UI (Creative HUD, 도킹 패널, 설정 모달, 2계층 색상 관리 시스템, 3D/선택 렌더러, 인게임 테스트 하네스) |
| [`:terrain`](terrain/README.md) | `:terrain:logic`, `:terrain:mod-fabric-1_21_1` | 지형 브러시 구현체, 수력/열 침식, L-System 수목 생성 |
| [`:3dio`](3dio/README.md) | `:3dio:logic`, `:3dio:mod-fabric-1_21_1` | OBJ/glTF/STL/PLY 및 `.schem`/`.litematic`/`.nbt` 입출력, 복셀라이저 구현 |
| [`:ai`](ai/README.md) | `:ai:logic`, `:ai:mod-fabric-1_21_1` | 7계층 AI 에이전트·문법/WFC·물리/레드스톤 시뮬레이터·VLM 비평 및 `/bp ai` |

## 빠른 실행

```powershell
# 모든 모듈 통합 클라이언트 실행
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient

# GUI 인게임 테스트 하네스 실행
.\gradlew.bat :gui:mod-fabric-1_21_1:runClient -PguiTest=true

# 전체 빌드 및 정적 검증 (checkLogging, checkUiSymbols 포함)
.\gradlew.bat check
```

## 문서 안내 (Single Source of Truth)

전체 문서 색인은 [`docs/README.md`](docs/README.md)를 참고하세요.

- **아키텍처 & 모듈 경계**: [`docs/STRUCTURE.md`](docs/STRUCTURE.md), [`docs/guides/ARCHITECTURE_RUNTIME.md`](docs/guides/ARCHITECTURE_RUNTIME.md)
- **개발 환경 & 실행 옵션**: [`docs/guides/dev-environment.md`](docs/guides/dev-environment.md), [`docs/guides/DEVELOPER_PITFALLS.md`](docs/guides/DEVELOPER_PITFALLS.md)
- **GUI 렌더링 & 클리핑**: [`docs/guides/gui-development/RENDERING_CLIPPING_GUIDE.md`](docs/guides/gui-development/RENDERING_CLIPPING_GUIDE.md)
- **네트워크 패킷 명세**: [`docs/guides/networking/PACKET_SPECIFICATION.md`](docs/guides/networking/PACKET_SPECIFICATION.md)
- **AI 에이전트 & 7계층 파이프라인**: [`docs/guides/ai/AI_AGENT_GUIDE.md`](docs/guides/ai/AI_AGENT_GUIDE.md), [`docs/guides/ai/LOCAL_LLM_GUIDE.md`](docs/guides/ai/LOCAL_LLM_GUIDE.md)
- **사용자 가이드**: [`docs/guides/user-guides/COMMAND_GUIDE.md`](docs/guides/user-guides/COMMAND_GUIDE.md), [`docs/guides/user-guides/SELECTION_GUIDE.md`](docs/guides/user-guides/SELECTION_GUIDE.md), [`docs/guides/user-guides/BRUSH_GUIDE.md`](docs/guides/user-guides/BRUSH_GUIDE.md), [`docs/guides/user-guides/CLIPBOARD_GUIDE.md`](docs/guides/user-guides/CLIPBOARD_GUIDE.md)
