# 🤖 AI 가이드

AI 기능 사용/설정 문서 인덱스입니다.

## 기능 문서 (우선)

- `LOCAL_LLM_GUIDE.md` - 로컬 Ollama 설정
- `AI_AGENT_GUIDE.md` - `/bp ai` 명령 사용법
- `AI_BUILD_EVALUATION_ANTI_BIAS_GUIDE.md` - 평가 기준/편향 완화
- `AI_MODULE_PIPELINE.md` - 파이프라인 개념 설명
- `MINECRAFT_CURRENT_MOD_BUILDING_GUIDE.md` - 현재 모드/블록 제약 기반 건축 생성 설계
- `MINECRAFT_BUILDING_SCHEMA.md` - 건축 생성 모델 입력/출력 스키마
- `DATASET_DIVERSITY_AND_CREATIVITY_PLAN.md` - 데이터셋 확장/편향 완화/창의성 강화 전략
- `ml/README.md` - Minecraft 없이 돌리는 오프라인 학습 환경
- `REDSTONE_CIRCUIT_OPTIMIZATION_GUIDE.md` - 레드스톤 회로 분석/압축/최적화 가이드

## 구조 문서 위치

AI 내부 구조/레이아웃은 코드 Javadoc에서 확인합니다.

- `ai/logic/src/main/java/dev/buildpali/ai/logic/package-info.java`
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/package-info.java`

## 구현 리포트/단계 문서

`PHASE*`, `*_REPORT.md`, `*_PLAN.md` 문서는 개발 이력입니다.
기능 가이드와 분리해 유지하며 현재 위치는 `docs/archive/ai-history/`입니다.

## 권장 학습 순서

1. `LOCAL_LLM_GUIDE.md`
2. `AI_AGENT_GUIDE.md`
3. `AI_MODULE_PIPELINE.md`
4. `AI_BUILD_EVALUATION_ANTI_BIAS_GUIDE.md`
