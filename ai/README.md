#  빌드빨리 (BuildPali) AI Module (`:ai`)

빌드빨리(BuildPali) 자연어 기반 건축 계획/실행 및 LLM 연동 파이프라인 모듈입니다.

---

##  3단계 정보 탐색 (Progressive Navigation)
- **1단계 (현재 마크다운)**: AI 계획 파이프라인 개요, 프롬프트 엔지니어링 흐름, 패키지 맵
- **2단계 (하위 `package-info.java`)**: 각 서브패키지 책임, 클래스 목록, 핵심 상태(`Key State`) 및 주요 메서드(`Key Methods`)
- **3단계 (클래스/메서드 Javadoc)**: 프롬프트 템플릿, 스키마 검증, 비동기 LLM 클라이언트 호출 상세

---

## ️ 하위 모듈 구성

- `ai/logic` (`:ai:logic`): 순수 프롬프트 생성, 계획 합성(Synthesis), 파이프라인 오케스트레이션 (Java 8)
- `ai/mod-fabric-1_21_1` (`:ai:mod-fabric-1_21_1`): 인게임 명령어(`/bp ai`), 플레이어 피드백 HUD, 월드 빌딩 실행기

---

## ️ 2단계 핵심 패키지 네비게이션 맵

### 1. `ai:logic` (순수 AI 파이프라인 로직)
| 도메인 영역 | 2단계 `package-info.java` | 주요 역할 및 컴포넌트 |
| :--- | :--- | :--- |
| **파이프라인 코어**| [`logic.pipeline`](logic/src/main/java/dev/buildpali/ai/logic/pipeline/package-info.java) | `BuildPipeline`, `ModuleRegistry`, `PipelinePresets`, 다단계 건축 모듈 실행 |
| **계획 합성** | [`logic.synthesis`](logic/src/main/java/dev/buildpali/ai/logic/synthesis/package-info.java) | 구조물 레이아웃 및 복셀 배치 시퀀스 생성 |
| **프롬프트 템플릿**| [`logic.prompt`](logic/src/main/java/dev/buildpali/ai/logic/prompt/package-info.java) | 시스템 프롬프트 조립, 컨텍스트 주입 |
| **구조물 분석** | [`logic.analysis`](logic/src/main/java/dev/buildpali/ai/logic/analysis/package-info.java) | 기존 건물 구조 및 레드스톤 로직 정적 분석 |
| **실행 및 시뮬** | [`logic.execution`](logic/src/main/java/dev/buildpali/ai/logic/execution/package-info.java)<br>[`logic.simulation`](logic/src/main/java/dev/buildpali/ai/logic/simulation/package-info.java) | 가상 월드 배치 시뮬레이션 및 충돌 감지 |

### 2. `ai:mod-fabric-1_21_1` (Fabric 런타임 통합)
| 도메인 영역 | 2단계 `package-info.java` | 주요 역할 및 컴포넌트 |
| :--- | :--- | :--- |
| **계획 명령어** | [`command.handlers.plan`](mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/plan/package-info.java) | `AiPlanHandler`, `AiPlanPresentationHelper`, 다단계 빌드 UI |
| **공간 앵커/서포트**| [`command.support`](mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/support/package-info.java) | `AiSpatialAnchorHelper`, `AiBuildingRequestFactory` |
| **클라이언트 피드백**| [`analysis`](mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/analysis/package-info.java) | 실시간 계획 미리보기 및 런타임 분석 |