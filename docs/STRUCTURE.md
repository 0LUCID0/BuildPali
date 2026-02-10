# 📁 BuildPali 프로젝트 구조

> 최종 업데이트: 2026-02-07  
> **상태**: docs 간소화 완료 (핵심 가이드만 유지)

## 🏗️ 전체 구조 개요

```
buildpali/
├── 📄 settings.gradle.kts               # Gradle 설정
├── 📄 build.gradle.kts                  # 루트 빌드 설정
├── 📄 gradlew / gradlew.bat            # Gradle Wrapper
├── 📄 test.sh                          # 테스트 실행
│
├── 📁 docs/                             # 📚 주요 문서
│   ├── README.md                       # 프로젝트 소개
│   ├── STRUCTURE.md                    # 프로젝트 구조 (이 파일)
│   └── guides/                         # 사용자 가이드
│       ├── COMMAND_GUIDE.md
│       ├── SHAPE_GUIDE.md
│       ├── SELECTION_GUIDE.md
│       ├── CLIPBOARD_GUIDE.md
│       ├── BRUSH_GUIDE.md
│       ├── ALIAS_GUIDE.md
│       ├── AI_AGENT_GUIDE.md
│       ├── LOCAL_LLM_GUIDE.md
│       ├── MOD_UPDATE_GUIDE.md
│       ├── MINECRAFT_TEST_GUIDE.md
│       └── OFFLINE_NAME_CACHE_GUIDE.md
│
├── 📁 api/                              # 공통 API 모듈 (Java 8)
│   ├── build.gradle.kts
│   └── src/main/java/
│       └── dev/buildpali/api/
│           ├── concurrency/            # 동시성 API
│           ├── edit/                   # 편집 API
│           ├── io/                     # I/O API
│           └── world/                  # 월드 API
│
├── 📁 core/                             # 핵심 모듈
│   ├── logic/                           # 순수 로직 (Java 8)
│   │   ├── build.gradle.kts
│   │   └── src/
│   │       ├── main/
│   │       │   ├── java/dev/buildpali/core/logic/
│   │       │   │   ├── brush/              # 브러시 로직
│   │       │   │   ├── clipboard/          # 클립보드/스키매틱
│   │       │   │   ├── command/            # 명령어 시스템
│   │       │   │   ├── concurrency/        # 동시성/스케줄러
│   │       │   │   ├── edit/               # 편집 로직
│   │       │   │   ├── expression/         # 수식 파서
│   │       │   │   ├── extension/          # 확장/플러그인
│   │       │   │   ├── history/            # 히스토리 관리
│   │       │   │   ├── materials/          # 재질 매핑
│   │       │   │   ├── palette/            # 팔레트 관리
│   │       │   │   ├── permission/         # 권한 매핑
│   │       │   │   ├── pos/                # 좌표 유틸
│   │       │   │   ├── registry/           # 레지스트리
│   │       │   │   ├── schematic/          # 스키매틱 로직
│   │       │   │   ├── shape/              # 도형 생성
│   │       │   │   └── util/               # 공통 유틸
│   │       │   └── resources/
│   │       ├── packedTest/                 # 패킹 관련 테스트 리소스
│   │       └── test/
│   │           └── java/
│   │
│   ├── mod-fabric-1_21_1/              # Fabric 1.21.1 구현
│   │   ├── build.gradle.kts
│   │   ├── gradle.properties
│   │   └── src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/
│   │       ├── BuildPaliCoreFabricMod.java
│   │       ├── BuildPaliCoreInitializer.java
│   │       ├── client/
│   │       ├── clipboard/
│   │       ├── command/
│   │       ├── concurrency/
│   │       ├── config/
│   │       ├── edit/
│   │       ├── event/
│   │       ├── identity/
│   │       ├── io/
│   │       ├── mixin/
│   │       ├── network/
│   │       ├── performance/
│   │       ├── service/
│   │       ├── ui/
│   │       ├── util/
│   │       └── world/
│   │
│   └── mod-forge-1_21_1/               # Forge 1.21.1 구현 (초기 스텁)
│       └── src/main/java/dev/buildpali/buildpali_core/platform/forge/v1_21_1/
│           ├── BuildPaliCoreForgeMod.java
│           └── Config.java
│
├── 📁 3dio/                             # 파일 I/O 모듈
├── 📁 ai/                               # AI 기반 편집 모듈
├── 📁 gui/                              # GUI 시스템 모듈
├── 📁 terrain/                          # 지형 편집 모듈
│
├── 📁 tools/                            # 개발 도구
└── 📁 gradle/                           # Gradle 설정
```

## 📦 모듈 설명

### Core Modules (핵심)

#### `api/`
- **목적**: 모든 모듈이 공유하는 인터페이스 정의
- **언어**: Java 8
- **의존성**: 없음 (Brigadier 제외)
- **특징**: 플랫폼 독립적

#### `core/logic/`
- **목적**: 순수 비즈니스 로직 (편집, 명령어, 히스토리)
- **언어**: Java 8
- **의존성**: api, fastutil, jctools, brigadier
- **특징**: Minecraft 의존성 0%

#### `core/mod-fabric-1_21_1/`
- **목적**: Fabric 1.21.1 플랫폼 구현
- **언어**: Java 21
- **의존성**: api, logic, Fabric API
- **특징**: 플랫폼 브릿지, 어댑터, 믹스인

#### `core/mod-forge-1_21_1/`
- **목적**: Forge 1.21.1 플랫폼 구현 (초기 스텁)
- **언어**: Java 21
- **의존성**: api, logic, Forge API
- **특징**: 기본 진입점 구성

### Feature Modules (기능)

#### `3dio/`
- **목적**: 파일 I/O (Schematic, NBT, Structure 등)
- **구조**: common + 플랫폼별 구현

#### `ai/`
- **목적**: AI 기반 편집 (프롬프트 → 작업 변환)
- **구조**: common + 플랫폼별 구현
- **상태**: 기본 프롬프트 파서 구현 완료, 고급 기능 개발 중

#### `gui/`
- **목적**: GUI 시스템 (위젯, 라이브 프리뷰)
- **구조**: common + 플랫폼별 구현

#### `terrain/`
- **목적**: 지형 편집 및 브러시 시스템
- **구조**: common + 플랫폼별 구현

## 📊 빌드 의존성 그래프

```
core/mod-fabric-1_21_1
├── core/logic
│   └── api
├── Fabric API
└── Minecraft

core/mod-forge-1_21_1
├── core/logic
│   └── api
├── Forge API
└── Minecraft
```

## 🔒 모듈 격리 규칙

### Logic 계층 (api, core/logic, */common)
- ✅ Java 8만 사용
- ✅ Brigadier만 예외
- ❌ Minecraft 의존성 금지
- ❌ Loader 의존성 금지
- ❌ Native 라이브러리 금지

### Platform 계층 (mod-*)
- ✅ Java 버전 자유
- ✅ Minecraft API 사용 가능
- ✅ Loader API 사용 가능
- ✅ Mixin 사용 가능

## 🎓 네비게이션 팁

### 기능 찾기
1. 어떤 기능인가? → 모듈 선택 (core, 3dio, ai, gui, terrain)
2. 로직인가 플랫폼인가? → 계층 선택 (logic/common vs mod-*)
3. 구체적 위치 → 패키지 네비게이션

### 문서 찾기
1. 사용법? → `docs/guides/`
2. 구조? → `docs/STRUCTURE.md`
3. 스크립트? → `tools/scripts/README.md`

### 설정 변경
1. 빌드 설정? → `build.gradle.kts`
2. 모드 설정? → `config/buildpali-core.json`
3. 모드 메타? → `fabric.mod.json`

## 📚 관련 문서

- `docs/README.md` - 프로젝트 개요
- `docs/STRUCTURE.md` - 프로젝트 구조
- `docs/guides/COMMAND_GUIDE.md` - 명령어 가이드
- `tools/scripts/README.md` - 스크립트 사용법

---

이 문서는 프로젝트 구조 변경 시 함께 업데이트됩니다.
