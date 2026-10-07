# 📚 BuildPali 문서 허브

> 최종 업데이트: 2026-10-06  
> 표준 원칙: **1단계: 마크다운 (`docs/`, 모듈 `README.md`) ➔ 2단계: 패키지 인포 (`package-info.java`) ➔ 3단계: 소스코드 주석/Javadoc (`*.java`)**

---

## 🧭 점진적 정보 탐색 표준 (Progressive Information Architecture)

BuildPali 프로젝트의 모든 정보는 사용자 및 LLM이 거시적인 조감도에서 미시적인 구현 상세까지 혼선 없이 단계적으로 추적할 수 있도록 3단계 계층으로 구성되어 있습니다:

```text
┌─────────────────────────────────────────────────────────────┐
│ 1단계: Markdown 문서 (조감도 & 도메인 맵)                   │
│ - 전체/모듈 개요, 시스템 흐름, 관련 패키지 경로 안내        │
└──────────────────────────────┬──────────────────────────────┘
                               │ (하위 패키지 링크 추적)
                               ▼
┌─────────────────────────────────────────────────────────────┐
│ 2단계: package-info.java (패키지 책임 & 컴포넌트 맵)        │
│ - 패키지 책임, 소속 클래스, 핵심 상태(Fields) 및 주요 메서드 │
└──────────────────────────────┬──────────────────────────────┘
                               │ (클래스 {@link ...} 추적)
                               ▼
┌─────────────────────────────────────────────────────────────┐
│ 3단계: Java 클래스 & 메서드 주석/Javadoc (상세 구현)        │
│ - @param, @return, @throws, 스레드 안전성, 알고리즘 구현 주석│
└─────────────────────────────────────────────────────────────┘
```

---

## 🚀 빠른 시작

- 프로젝트 전체 개요 & 구조: [루트 README.md](../README.md)
- 빠른 시작 가이드: [`docs/QUICK_START.md`](QUICK_START.md)
- 명령어 전체 가이드: [`docs/guides/user-guides/COMMAND_GUIDE.md`](guides/user-guides/COMMAND_GUIDE.md)
- 별칭과 인자: [`docs/guides/user-guides/ALIAS_GUIDE.md`](guides/user-guides/ALIAS_GUIDE.md)
- 서버 관리(권한, 함께 쓰는 모드, 로그): [`docs/guides/user-guides/SERVER_ADMIN_GUIDE.md`](guides/user-guides/SERVER_ADMIN_GUIDE.md)
- 최근 변경: [`docs/CHANGELOG.md`](CHANGELOG.md)
- AI 플래너 설정: [`docs/guides/ai/LOCAL_LLM_GUIDE.md`](guides/ai/LOCAL_LLM_GUIDE.md)
- 편집이 동작하는 방식(사용자): [`docs/guides/user-guides/HOW_EDITS_WORK.md`](guides/user-guides/HOW_EDITS_WORK.md)
- 모드 호환성: [`docs/guides/MOD_COMPATIBILITY.md`](guides/MOD_COMPATIBILITY.md)
- 프로젝트 아키텍처 상세: [`docs/STRUCTURE.md`](STRUCTURE.md)
- 런타임 구조(편집 흐름, 스레드, 빛): [`docs/guides/ARCHITECTURE_RUNTIME.md`](guides/ARCHITECTURE_RUNTIME.md)
- 개발자 함정 모음: [`docs/guides/DEVELOPER_PITFALLS.md`](guides/DEVELOPER_PITFALLS.md)
- 실행 옵션(개발 실행, 하네스, 서버 속성): [`docs/guides/RUN_OPTIONS.md`](guides/RUN_OPTIONS.md)
- 🧠 엔지니어링 지식 베이스: [`docs/knowledge/README.md`](knowledge/README.md)

---

## 🗺️ 모듈별 1-to-2단계 탐색 가이드

모듈별 마크다운(1단계)과 핵심 패키지 인포(2단계) 링크:

| 모듈 | 1단계 모듈 마크다운 | 2단계 핵심 `package-info.java` |
| :--- | :--- | :--- |
| **API** | [`api/README.md`](../api/README.md) | [`api/package-info.java`](../api/src/main/java/dev/buildpali/api/package-info.java) |
| **Core Logic** | [`core/README.md`](../core/README.md) | [`edit/operation/package-info.java`](../core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/package-info.java)<br>[`command/package-info.java`](../core/logic/src/main/java/dev/buildpali/core/logic/command/package-info.java)<br>[`history/package-info.java`](../core/logic/src/main/java/dev/buildpali/core/logic/history/package-info.java) |
| **GUI Client** | [`gui/README.md`](../gui/README.md) | [`client/state/package-info.java`](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/package-info.java)<br>[`client/input/package-info.java`](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/package-info.java)<br>[`client/panel/package-info.java`](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/panel/package-info.java) |
| **Terrain** | [`terrain/README.md`](../terrain/README.md) | [`terrain/logic/package-info.java`](../terrain/logic/src/main/java/dev/buildpali/terrain/logic/package-info.java) |
| **3D I/O** | [`3dio/README.md`](../3dio/README.md) | [`io/logic/package-info.java`](../3dio/logic/src/main/java/dev/buildpali/io/logic/package-info.java) |
| **AI Planner** | [`ai/README.md`](../ai/README.md) | [`ai/logic/package-info.java`](../ai/logic/src/main/java/dev/buildpali/ai/logic/package-info.java)<br>[`plan/package-info.java`](../ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/plan/package-info.java) |

---

## 🛠️ 도구 및 스크립트

- 스크립트 인덱스: [`tools/scripts/README.md`](../tools/scripts/README.md)
- 통합 게임 실행: `.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient`
- 전체 컴파일 검증: `.\gradlew.bat compileJava compileClientJava`
- 테스트 실행: `.\gradlew.bat test`
- 빌드 정리: `tools/scripts/clean-build.ps1`

