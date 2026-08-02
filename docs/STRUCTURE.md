# 📁 BuildPali 구조 안내

> 최종 업데이트: 2026-08-02  
> 원칙: **계약은 `api`**, **순수 로직은 `*/logic`**, **MC 런타임 통합은 `*/mod-*`**

## 루트 모듈 맵

```text
buildpali/
├── api/      # 공통 API 계약 (플랫폼 비종속)
├── core/     # 편집 엔진 (logic + fabric)
├── 3dio/     # 스키매틱/입출력 (logic + fabric/forge)
├── terrain/  # 지형 생성 (logic + fabric/forge)
├── ai/       # AI 파이프라인 (logic + fabric/forge)
├── gui/      # 클라이언트 GUI (fabric/forge)
├── ml/       # 오프라인 학습 파이프라인 (Python)
├── docs/     # 사용자/개발 문서
└── tools/    # 자동화 스크립트
```

## Gradle 포함 프로젝트 (`settings.gradle.kts`)

- `:api`
- `:core:logic`, `:core:mod-fabric-1_21_1`, `:core:mod-forge-1_21_1` *(현재 디렉터리 미구현 상태)*
- `:3dio:logic`, `:3dio:mod-fabric-1_21_1`, `:3dio:mod-forge-1_21_1`
- `:terrain:logic`, `:terrain:mod-fabric-1_21_1`, `:terrain:mod-forge-1_21_1`
- `:gui:mod-fabric-1_21_1`, `:gui:mod-forge-1_21_1`
- `:ai:logic`, `:ai:mod-fabric-1_21_1`, `:ai:mod-forge-1_21_1`

## 의존성 레이어

```text
api
 ├─ core:logic
 │   └─ core:mod-fabric
 ├─ 3dio:logic ──┐
 ├─ terrain:logic├─> 각 mod-fabric (core:logic 참조)
 └─ ai:logic     ┘

gui:mod-fabric -> api + core:logic (+ 외부 GUI 라이브러리)
ml             -> 독립 Python 워크스페이스 (Gradle 모듈 아님)
```

### 규칙

1. `api`, `*/logic`는 Minecraft 클래스에 의존하지 않는다.
2. `core`는 상위 기능 모듈(3dio/terrain/ai/gui)에 역의존하지 않는다.
3. 플랫폼 코드(`mod-fabric`, `mod-forge`)만 Minecraft/Fabric/Forge 런타임을 사용한다.

## 엔트리 포인트

- **통합 실행 기준**: `:core:mod-fabric-1_21_1:runAllModsClient`
- **개별 실행 기준**: 각 `mod-fabric-1_21_1`의 `runClient`/`runServer`
- **네트워크 안정화 문서**: `docs/networking_framing_fix.md`

## 모듈별 상세 아키텍처 위치

- `api/src/main/java/dev/buildpali/api/package-info.java`
- `core/logic/src/main/java/dev/buildpali/core/logic/package-info.java`
- `3dio/logic/src/main/java/dev/buildpali/io/logic/package-info.java`
- `terrain/logic/src/main/java/dev/buildpali/terrain/logic/package-info.java`
- `ai/logic/src/main/java/dev/buildpali/ai/logic/package-info.java`
- `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/package-info.java`
- `ml/README.md`

## 문서 기준

- 사용자 가이드: `docs/guides/user-guides/`
- 개발 가이드 인덱스: `docs/guides/README.md`
- 스크립트 사용법: `tools/scripts/README.md`
