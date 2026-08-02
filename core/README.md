# Core Module

BuildPali 편집 엔진의 중심 모듈입니다.

## 구성

- `core/logic` (`:core:logic`): 순수 편집/히스토리/명령 실행 로직
- `core/mod-fabric-1_21_1` (`:core:mod-fabric-1_21_1`): Fabric 런타임 통합 및 실행 엔트리
- `core/mod-forge-1_21_1` (`:core:mod-forge-1_21_1`): settings에는 포함되어 있으나 현재 디렉터리 미구현

## 의존성 원칙

- `core:logic` → `:api`
- 상위 기능 모듈(3dio/terrain/ai/gui)에 역의존하지 않음

## 실행 포인트

- 통합 개발 실행: `:core:mod-fabric-1_21_1:runAllModsClient`
- 코어 단독 실행: `:core:mod-fabric-1_21_1:runClient`

## 상세 아키텍처

- `logic/src/main/java/dev/buildpali/core/logic/package-info.java`

