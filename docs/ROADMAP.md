# 빌드빨리 (BuildPali) 로드맵

방향과 순서만 적습니다. 기능 구현·검증 현황은 [FEATURES](FEATURES.md)와 [명세 상태](spec/STATUS.md)가 원본이며, 완료된 사용자 변화는 [CHANGELOG](CHANGELOG.md)에 있습니다. 이 문서는 **아직 남은 방향과 순서**만 유지합니다.

## 목표

WorldEdit + Axiom 수준의 편집기이면서, **AI가 쓰기 좋은 환경**입니다. AI 쪽 기준은 보안이 중요한 환경입니다. 로컬 모델만으로도 돌아가야 하고, 고성능 원격 모델을 붙여도 같은 보안 수준을 지켜야 합니다.

## 남은 방향

### 1. 평가 세트 확장과 BP 전용 파인튜닝 (`ml/`)
[MCP 서버](guides/ai/MCP_SERVER_DESIGN.md)의 `McpTraceRecorder`로 쌓인 로컬 기록과 골든 평가 세트를 확장하고, 작은 오픈 가중치 모델을 학습시켜 로컬 환경에서도 고성능 모델에 가까운 품질을 내는 것을 목표로 합니다. 승인된 작업은 좋은 예시로, undo된 작업은 나쁜 예시로 씁니다.
- 원격 모델의 출력을 학습에 쓰기 전에 그 모델의 이용 약관을 확인합니다.
- 기반 모델은 시작하는 시점에 고릅니다.

### 2. 에디터 화면 구조·명세 마무리
[GUI 화면 명세](guides/gui-development/GUI_SCREEN_SPEC.md) 기준의 고정 도크·빠른 줄·시점 탭 구조와 구 owo 시절 명세 서술을 마무리하고, [명세 상태](spec/STATUS.md)의 수동 확인 항목(`specConfirm`)을 정리합니다.

### 3. 오브젝트 분류기
스캔한 블록 덩어리를 나무 한 그루, 집 한 채, 길 하나 같은 오브젝트로 나누고 종류를 붙입니다. 정답이 정해진 일(땅 분리, 나무 나누기, 규칙 분류)은 `core`에서 AI 없이 하고, 해석이 필요한 일(이름·설명, 부분 나누기, 다시 분류)은 `ai` 모듈이 덧붙입니다. 평가 세트를 먼저 만들고 규칙을 그 수치로 다듬습니다. 계획: [오브젝트 분류기 계획](guides/OBJECT_CLASSIFIER_DESIGN.md).

### 4. 다버전·다로더
MC 버전과 로더(Forge 포함)는 BP가 확장할 때 함께 진행합니다. SulfurFrame의 다로더 지원도 이때 같이 합니다.

### 5. 품질 기반 (남은 항목)
- [헤드리스 하네스 CI 워크플로](../.github/workflows/harness.yml)와 [리포트 검증 스크립트](../scripts/verify-editor-test-report.py) 첫 GitHub Actions 러너 실기동 검증 및 `ui.every_panel_and_modal_opens`·`world.*` 계열 확장.
