# API Module

BuildPali 전체 모듈이 공유하는 계약(인터페이스/DTO/추상화) 모듈입니다.

## 역할

- 플랫폼 독립 API 제공
- `core`, `3dio`, `terrain`, `ai`, `gui`의 공통 타입 기준점

## 기술 기준

- Gradle 프로젝트: `:api`
- Java 8 toolchain
- Minecraft/Fabric/Forge 의존 없음

## 상세 아키텍처

- `src/main/java/dev/buildpali/api/package-info.java`

