# 빌드빨리 (BuildPali) 로드맵

방향과 순서만 적습니다. 진행 상황은 git과 CHANGELOG에, 버전은 `gradle.properties`에 있습니다.

## 목표

WorldEdit + Axiom 수준의 편집기이면서, **AI가 쓰기 좋은 환경**입니다. AI 쪽 기준은 보안이 중요한 환경입니다. 로컬 모델만으로도 돌아가야 하고, 고성능 원격 모델을 붙여도 같은 보안 수준을 지켜야 합니다.

## 현재 상태 (2026-11-19)

기능별 구현·검증 상태와 증거는 [FEATURES](FEATURES.md)가 원본입니다. 요약:

- WorldEdit 대체(영역 1~12): 90개 기능 중 90개 검증(JUnit 증거 53개; `UT-10` `/bp util searchitem` 포함).
- Axiom형 GUI(영역 13): 22개 모두 하네스 케이스가 있지만 JUnit 증거는 2개입니다.
- AI: `/bp ai`는 5개 중 5개 검증(`AI-05` `FeedbackLoopTest` 포함). MCP 도구 서버(`ai:logic`, `ai:mod-fabric-1_21_1`)는 v1 어댑터·스키마·HTTP+Bearer 인증·제안/승인·`mcp:` 히스토리 격리·Fabric 런타임 배선(`/bp ai mcp`)·클라이언트 고스트 블록 미리보기(`FabricMcpGhostBridge`)가 단위 테스트(`McpToolServerTest`, `McpSchemaContractTest`, `FabricMcpServiceTest`)와 인게임 하네스(`mcp.propose_ghost_apply_and_reject`)로 검증되었습니다.
- 로더·버전: Fabric 1.21.1만 지원합니다. Forge 모듈은 빈 껍데기입니다.

## 방향

### 1. BP를 도구 서버로 (MCP)
BP가 LLM을 부르는 구조를 뒤집어, BP가 MCP 서버가 되고 모델은 그 도구를 호출합니다. 설계: [MCP 서버 설계](guides/ai/MCP_SERVER_DESIGN.md). 로컬 모델과 원격 모델이 같은 서버에 붙으므로, 어느 쪽을 쓸지는 사용자 설정이 됩니다.

보안 경계는 BP가 맡습니다.
- 도구마다 권한을 나눕니다(읽기/쓰기, 작업량 한도, 영역 제한). 서버 권한 체계와 같은 규칙을 씁니다.
- 모든 AI 편집은 `EditSession`과 히스토리를 거쳐서 되돌릴 수 있게 합니다.
- 실제로 적용하기 전에 미리보기를 보여 주고 사용자 승인을 받습니다.
- 모델에는 요청 영역의 요약만 보냅니다. 월드 전체를 보내지 않습니다.

도구 스키마에는 버전을 매깁니다. 아래 3단계의 학습 데이터가 이 스키마에 묶이기 때문입니다.

### 2. 기록과 평가 세트
- **기록 단위:** 요청, 월드 맥락 요약, 도구 호출 순서, 결과, 사용자 반응(승인/거절/undo)을 한 묶음으로 남깁니다. 저장은 로컬에만 하고, 학습에 쓰는 것은 옵트인으로 받습니다(`/bp ai mcp trace [on|off]`, `McpTraceRecorder` IP/이메일/URL 자동 마스킹 적용됨). 개인 정보와 서버 정보는 기록하지 않습니다.
- **평가 세트:** 고정 문제집을 둡니다(`McpTraceDatasetFilter`, `McpGoldenEvaluationTest` 기본 파이프라인 구축됨). 지금의 골든 데이터셋을 키운 것이고, 모델과 파인튜닝 결과를 비교하는 기준이 됩니다. 기존 평가기(편향 완화 평가, 구조 무결성)는 데이터를 거르는 필터로도 씁니다.

### 3. BP 전용 파인튜닝 (장기)
쌓인 기록으로 작은 오픈 가중치 모델을 학습시켜, 로컬 환경에서도 고성능 모델에 가까운 품질을 내는 것이 목표입니다. 승인된 작업은 좋은 예시로, undo된 작업은 나쁜 예시로 씁니다. 작업 공간은 `ml/`입니다.
- 원격 모델의 출력을 학습에 쓰기 전에 그 모델의 이용 약관을 확인합니다.
- 기반 모델은 시작하는 시점에 고릅니다.

### 4. 다버전·다로더
MC 버전과 로더(Forge 포함)는 BP가 확장할 때 함께 진행합니다. SulfurFrame의 다로더 지원도 이때 같이 합니다.

## 품질 기반 (위 작업의 전제)
- 배포 전에 CI에서 `unitTest`를 돌립니다(적용됨; `:core:logic:packedTest` 포함).
- 커버리지는 JaCoCo(`jacocoRootReport`)로 측정합니다(적용됨).
- `:api` 계약 테스트와 아키텍처 규칙 테스트(`ArchitectureBoundaryTest`)를 둡니다(적용됨).
- 게임 안 하네스를 헤드리스로 자동 실행합니다.
- 이름만 있는 기능을 실제로 구현하거나 지웁니다. `BlockEntityTransformer` 회전 구현 및 테스트 완료.
