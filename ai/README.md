# AI Module

자연어 기반 건축 계획/실행을 위한 AI 기능 모듈입니다.

## 구성

- `ai/logic` (`:ai:logic`): 모델 호출/프롬프트/파이프라인 순수 로직
- `ai/mod-fabric-1_21_1` (`:ai:mod-fabric-1_21_1`): Fabric 통합
- `ai/mod-forge-1_21_1` (`:ai:mod-forge-1_21_1`): Forge 스텁

## 의존성 원칙

- `ai:logic`은 `:api`에만 의존 (코어 구현 직접 의존 금지)
- `ai:mod-fabric-1_21_1`은 런타임에서 `:core:logic`과 연동

## 상세 아키텍처

- `logic/src/main/java/dev/buildpali/ai/logic/package-info.java`

