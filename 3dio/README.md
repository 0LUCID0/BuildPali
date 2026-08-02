# 3DIO Module

스키매틱/구조 데이터 입출력 전담 모듈입니다.

## 구성

- `3dio/logic` (`:3dio:logic`): 포맷 파싱/직렬화, 변환 로직
- `3dio/mod-fabric-1_21_1` (`:3dio:mod-fabric-1_21_1`): Fabric 통합
- `3dio/mod-forge-1_21_1` (`:3dio:mod-forge-1_21_1`): Forge 스텁

## 의존성

- `3dio:logic` → `:api`
- `3dio:mod-fabric-1_21_1` → `:api`, `:3dio:logic`, `:core:logic`

## 상세 아키텍처

- `logic/src/main/java/dev/buildpali/io/logic/package-info.java`

