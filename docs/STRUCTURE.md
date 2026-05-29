# 📁 BuildPali 구조 안내

> 최종 업데이트: 2026-05-29  
> 원칙: **상세 아키텍처는 코드의 `package-info.java`에 유지**

## 프로젝트 루트 구조

```text
buildpali/
├── api/       # 공통 API 계약
├── core/      # 편집 엔진
├── ai/        # AI 로직 + AI 명령
├── 3dio/      # 스키매틱 I/O
├── terrain/   # 지형 생성
├── gui/       # 클라이언트 UI
├── docs/      # 사용자/개발 가이드
└── tools/     # 개발 도구 및 스크립트
```

## 모듈 상세 위치 (Javadoc)

- `api/src/main/java/dev/buildpali/api/package-info.java`
- `core/logic/src/main/java/dev/buildpali/core/logic/package-info.java`
- `ai/logic/src/main/java/dev/buildpali/ai/logic/package-info.java`
- `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/package-info.java`
- `3dio/logic/src/main/java/dev/buildpali/io/logic/package-info.java`
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/package-info.java`
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/package-info.java`

## 계층 규칙

- Logic 계층 (`api/`, `*/logic/`)
  - Java 8 호환 우선
  - Minecraft 의존성 제외
- Platform 계층 (`mod-fabric-*`, `mod-forge-*`)
  - Minecraft/Fabric/Forge API 사용 허용
  - 런타임 통합 코드 위치

## 문서/스크립트 통합 기준

- 사용법/운영 절차: `docs/guides/`
- 스크립트 사용법: `tools/scripts/README.md`
- 구조/레이아웃: 각 모듈의 `package-info.java`
- 단계별 구현 리포트: 별도 보관 문서(Phase/Report)로 분리 유지
