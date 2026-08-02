# Terrain Module

노이즈/브러시 기반 지형 생성 기능 모듈입니다.

## 구성

- `terrain/logic` (`:terrain:logic`): 지형 알고리즘
- `terrain/mod-fabric-1_21_1` (`:terrain:mod-fabric-1_21_1`): Fabric 통합
- `terrain/mod-forge-1_21_1` (`:terrain:mod-forge-1_21_1`): Forge 스텁

## 의존성

- `terrain:logic` → `:api`
- `terrain:mod-fabric-1_21_1` → `:api`, `:terrain:logic`, `:core:logic`

## 상세 아키텍처

- `logic/src/main/java/dev/buildpali/terrain/logic/package-info.java`

