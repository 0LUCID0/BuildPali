# 빌드빨리 (BuildPali) 로드맵

방향과 순서만 적습니다. 진행 상황은 git과 CHANGELOG에, 버전은 `gradle.properties`에 있습니다.

## 목표

WorldEdit + Axiom 수준의 편집기이면서, **AI가 쓰기 좋은 환경**입니다. AI 쪽 기준은 보안이 중요한 환경입니다. 로컬 모델만으로도 돌아가야 하고, 고성능 원격 모델을 붙여도 같은 보안 수준을 지켜야 합니다.

## 현재 상태 (2026-11-24)

기능별 구현·검증 상태와 증거는 [FEATURES](FEATURES.md)가 원본입니다. 요약:

- WorldEdit 대체(영역 1~12): 90개 기능 중 90개 검증(JUnit 증거 52개; `UT-10` `/bp util searchitem` 포함).
- Axiom형 GUI(영역 13): 22개 모두 하네스 케이스가 있으며, 그중 9개는 JUnit 단위 테스트(`DockLayoutStateTest`, `EditorGuiScaleTest`, `RightActivityTest`, `ToastNotificationManagerTest` 등) 증거도 함께 갖춥니다.
- AI: `/bp ai`는 5개 중 5개 검증(`AI-05` `FeedbackLoopTest` 포함). MCP 도구 서버(`ai:logic`, `ai:mod-fabric-1_21_1`)는 v1 어댑터·스키마·HTTP+Bearer 인증·제안/승인·사전 3D 구조 무결성 검사(`McpStructureIntegrityValidator`)·`mcp:` 히스토리 격리·Fabric 런타임 배선(`/bp ai mcp`)·클라이언트 고스트 블록 미리보기(`FabricMcpGhostBridge`)가 단위 테스트(`McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`, `McpGoldenEvaluationTest`, `McpPelicanBenchmarkTest`)와 인게임 하네스(`mcp.propose_ghost_apply_and_reject`)로 검증되었습니다.
- 로더·버전: Fabric 1.21.1 완성 수준. Forge 모듈은 다버전 확장 단계용 빈 껍데기입니다.

## 방향

### 1. BP를 도구 서버로 (MCP)
BP가 LLM을 부르는 구조를 뒤집어, BP가 MCP 서버가 되고 모델은 그 도구를 호출합니다. 설계: [MCP 서버 설계](guides/ai/MCP_SERVER_DESIGN.md). 로컬 모델과 원격 모델이 같은 서버에 붙으므로, 어느 쪽을 쓸지는 사용자 설정이 됩니다.

보안 경계는 BP가 맡습니다.
- 도구마다 권한을 나눕니다(읽기/쓰기, 작업량 한도, 영역 제한). 서버 권한 체계와 같은 규칙을 씁니다.
- 모든 AI 편집은 `EditSession`과 히스토리를 거쳐서 되돌릴 수 있게 합니다.
- 실제로 적용하기 전에 미리보기를 보여 주고 사용자 승인을 받습니다.
- 모델에는 요청 영역의 요약만 보냅니다. 월드 전체를 보내지 않습니다.

도구 스키마에는 버전을 매깁니다. 아래 3단계의 학습 데이터가 이 스키마에 묶이기 때문입니다.

### 2. 기록과 평가 세트 (구현됨)
- **기록 단위:** 요청, 월드 맥락 요약, 도구 호출 순서, 결과, 사용자 반응(승인/거절/undo)을 한 묶음으로 남깁니다. 저장은 로컬에만 하고, 학습에 쓰는 것은 옵트인으로 받습니다(`/bp ai mcp trace [on|off]`, `McpTraceRecorder` IP/이메일/URL 자동 마스킹 적용됨). 개인 정보와 서버 정보는 기록하지 않습니다.
- **평가 세트:** 고정 문제집을 둡니다(`McpTraceDatasetFilter`, `McpGoldenEvaluationTest` 기본 파이프라인 구축됨). 지금의 골든 데이터셋을 키운 것이고, 모델과 파인튜닝 결과를 비교하는 기준이 됩니다. 기존 평가기(편향 완화 평가, 구조 무결성)는 데이터를 거르는 필터로도 씁니다.
- **3D-SVG 구조 검증 및 "3D 펠리컨" 벤치마크 (구현됨):** BuildPali의 AI/MCP 건축은 3D 기본 도형·좌표·블록 팔레트 조합이라는 점에서 마인크래프트용 3D SVG에 해당합니다. LLM이 도형 좌표만으로 건축할 때 반복되는 실패(부품 접합 불일치·부유 블록·대칭/비율 틀어짐·축 방향 혼동)를 잡기 위해 두 가지를 구현했습니다.
  - **사전 구조 무결성 검사기 (`McpStructureIntegrityValidator`):** `EditProposal` 생성 시 6-방향 3D 연결성(고립/부유 블록 수)·바닥 접지(`groundedBlockCount`)·경계 비율·출입구/통로 개방 여부(`hasPassableOpening`)를 자동 계산해 `edit.propose` 응답의 `structureIntegrity` 필드 및 Critique → Refine 프롬프트로 피드백합니다.
  - **3D 펠리컨 골든 벤치마크 (`McpPelicanBenchmarkTest`):** 물갈퀴 발·다리·몸통·날개·목·부리 주머니가 접지·연결된 3D 펠리컨 조형물과 아치형 정자(1x2 통로 개방) 및 부유/단절 실패 케이스를 단위 테스트로 검증합니다.

### 3. BP 전용 파인튜닝 (장기)
쌓인 기록으로 작은 오픈 가중치 모델을 학습시켜, 로컬 환경에서도 고성능 모델에 가까운 품질을 내는 것이 목표입니다. 승인된 작업은 좋은 예시로, undo된 작업은 나쁜 예시로 씁니다. 작업 공간은 `ml/`입니다.
- 원격 모델의 출력을 학습에 쓰기 전에 그 모델의 이용 약관을 확인합니다.
- 기반 모델은 시작하는 시점에 고릅니다.

### 4. 에디터 독 분리 및 레이아웃 유연화 (구현됨)
3-칼럼 고정 구조(`좌측 도구 | 3D 뷰포트 | 우측 패널`)의 안정성과 최소 40% 뷰포트 보장은 유지하면서, 작업 흐름에 맞게 레이아웃을 유연하게 구성합니다.
- **선행·1단계 (구현됨) — `DockLayoutState` · 좌↔우 이동 · 상하 2분할 · 워크스페이스 프리셋:** `DockLayoutState` SSOT 모델과 `DockLayoutStateTest`를 추가하고, 패널 헤더에서 좌↔우 도크 이동 및 우측 도크 상하 2분할(예: 월드뷰 + 작업/AI 동시 열람, `MIN_SPLIT_HEIGHT = 360` 소형 해상도 자동 접힘 가드 포함), `Ctrl+P` 커맨드 팔레트의 `건축 / 월드 / AI / 집중` 워크스페이스 프리셋을 지원합니다.
- **2단계 (구현됨) — 경량 플로팅(분리) 패널:** 패널 헤더 또는 커맨드 팔레트(`workspace:toggle_float`)에서 패널을 뷰포트 위 이동식 창(`BuildPaliFloatingPanelOverlay`)으로 분리/복귀할 수 있으며, 타이틀바 드래그 이동·화면 경계 클램핑·`ViewportRaycastManager` 및 `DockZoneManager` 가림 판정 연동이 완료되었습니다.

### 5. 다버전·다로더
MC 버전과 로더(Forge 포함)는 BP가 확장할 때 함께 진행합니다. SulfurFrame의 다로더 지원도 이때 같이 합니다.

### 6. 오브젝트 분류기
스캔한 블록 덩어리를 나무 한 그루, 집 한 채, 길 하나 같은 오브젝트로 나누고 종류를 붙입니다. 정답이 정해진 일(땅 분리, 나무 나누기, 규칙 분류)은 core에서 AI 없이 하고, 해석이 필요한 일(이름·설명, 부분 나누기, 다시 분류)은 ai 모듈이 덧붙입니다. 평가 세트를 먼저 만들고 규칙을 그 수치로 다듬습니다. 계획: [오브젝트 분류기 계획](guides/OBJECT_CLASSIFIER_DESIGN.md).

## 품질 기반 (위 작업의 전제)
- 배포 전에 CI에서 `unitTest`를 돌립니다(적용됨; `:core:logic:packedTest` 포함).
- 커버리지는 JaCoCo(`jacocoRootReport`)로 측정합니다(적용됨).
- `:api` 계약 테스트와 아키텍처 규칙 테스트(`ArchitectureBoundaryTest`)를 둡니다(적용됨).
- 게임 안 하네스를 헤드리스로 자동 실행합니다.
- 이름만 있는 기능을 실제로 구현하거나 지웁니다. `BlockEntityTransformer` 회전 구현 및 테스트 완료.
