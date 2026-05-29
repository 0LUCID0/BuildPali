# AI Build Evaluation Anti-Bias Guide

## 목적

이 문서는 다음 대화 요구를 코드/운영 규칙으로 반영합니다.

- 건축물을 점수화하되 점수 최적화 편향(Goodhart's Law)을 줄이기
- 리소스팩 변화로 블록 색이 달라지는 문제를 감지해 평가 품질 유지하기

## 1) 편향 방지 평가 원칙

- 단일 총점만으로 선택하지 않음
- 최소 기준(컷오프) 적용
  - `PERFORMANCE >= 55`
  - `SURVIVAL_SAFETY >= 55`
- 공개 지표와 숨은 감사 점수 간 격차가 크면 페널티
- 최근 결과와 너무 유사하면 다양성 보너스 축소
- 정량 점수와 사람 리뷰 점수를 함께 반영

## 2) 코드 반영 위치

- 편향 방지 평가기: `ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/evaluation/AntiBiasBuildEvaluator.java`
- 평가 입력 모델: `ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/evaluation/BuildEvaluationRequest.java`
- 평가 결과 모델: `ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/evaluation/BuildEvaluationResult.java`
- 지표 축 enum: `ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/evaluation/EvaluationDimension.java`

## 3) 리소스팩 색상 변동 감지

- 감지기: `ai/logic/src/main/java/dev/buildpali/ai/logic/analysis/evaluation/ResourcePackColorVarianceDetector.java`
- 입력: `packName -> (blockId -> 0xRRGGBB)`
- 출력: 블록별 평균 RGB 거리
- 기준: 평균 RGB 거리 `>= 30.0` 이면 고변동 블록으로 표시

> 참고: 이 감지기는 정적 텍스처 기반 색상 분석용입니다. 실제 화면색은 조명/바이옴/셰이더 영향을 별도로 고려해야 합니다.

## 4) 테스트

- 편향 방지 로직 테스트:
  - `ai/logic/src/test/java/dev/buildpali/ai/logic/analysis/evaluation/AntiBiasBuildEvaluatorTest.java`
- 색상 변동 감지 테스트:
  - `ai/logic/src/test/java/dev/buildpali/ai/logic/analysis/evaluation/ResourcePackColorVarianceDetectorTest.java`

## 5) 다음 확장 포인트

- 바이옴 틴트/조명 보정 모델 추가
- 블라인드 사람 리뷰 폼 스키마 추가
- 숨은 감사셋 자동 샘플링 파이프라인 연동

