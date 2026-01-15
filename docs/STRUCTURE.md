# 📁 BuildPali 프로젝트 구조

> 최신 업데이트: 2026-01-07

## 🏗️ 전체 구조 개요

```
buildpali/
├── 📄 README.md                         # 프로젝트 메인 문서
├── 📄 LICENSE                           # 라이선스
├── 📄 settings.gradle.kts               # Gradle 설정
├── 📄 build.gradle.kts                  # 루트 빌드 설정
├── 📄 gradlew                           # Gradle Wrapper (Unix)
├── 📄 gradlew.bat                       # Gradle Wrapper (Windows)
├── 📄 test.bat / test.sh               # 테스트 실행 래퍼
├── 📄 install.bat / install.sh         # 설치 실행 래퍼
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
│   ├── logic/                          # 순수 로직 (Java 8)
│   │   ├── build.gradle.kts
│   │   └── src/
│   │       ├── main/java/
│   │       │   └── dev/buildpali/core/logic/
│   │       │       ├── command/        # 명령어 시스템
│   │       │       ├── edit/           # 편집 로직
│   │       │       ├── history/        # 히스토리 관리
│   │       │       └── shape/          # 도형 생성
│   │       └── test/java/
│   │
│   ├── mod-fabric-1_21_1/             # Fabric 1.21.1 구현
│   │   ├── build.gradle.kts
│   │   ├── gradle.properties
│   │   └── src/
│   │       ├── main/java/              # 서버 + 공통 코드
│   │       │   └── dev/buildpali/core/platform/fabric/v1_21_1/
│   │       │       ├── BuildPaliCoreFabricMod.java
│   │       │       ├── command/        # 명령어 등록
│   │       │       ├── concurrency/    # 스케줄러
│   │       │       ├── config/         # 설정
│   │       │       ├── io/             # 월드 접근
│   │       │       ├── network/        # 네트워크 패킷 (WandActionPayload)
│   │       │       ├── performance/    # 성능 모니터
│   │       │       └── service/        # 서비스
│   │       ├── client/java/            # 클라이언트 전용 코드
│   │       │   └── dev/buildpali/core/platform/fabric/v1_21_1/client/
│   │       │       └── BuildPaliCoreFabricModClient.java
│   │       └── resources/
│   │           ├── fabric.mod.json
│   │           └── buildpali-core.mixins.json
│   │
│   └── mod-forge-1_21_1/              # Forge 1.21.1 구현 (예정)
│
├── 📁 3dio/                             # 파일 I/O 모듈
│   ├── common/                         # 공통 로직
│   ├── mod-fabric-1_21_1/             # Fabric 구현
│   └── mod-forge-1_21_1/              # Forge 구현
│
├── 📁 ai/                               # AI 기반 편집 모듈
│   ├── common/                         # 공통 로직
│   ├── mod-fabric-1_21_1/             # Fabric 구현
│   └── mod-forge-1_21_1/              # Forge 구현
│
├── 📁 gui/                              # GUI 시스템 모듈
│   ├── common/                         # 공통 로직
│   ├── mod-fabric-1_21_1/             # Fabric 구현
│   └── mod-forge-1_21_1/              # Forge 구현
│
├── 📁 docs/                             # 프로젝트 문서
│   ├── README.md                       # 문서 인덱스
│   ├── STRUCTURE.md                    # 프로젝트 구조
│   ├── TODO.md                         # 개발 계획
│   ├── COMMAND_GUIDE.md                # 명령어 가이드
│   ├── TROUBLESHOOTING.md              # 문제 해결
│   ├── guides/                         # 사용자 가이드
│   │   ├── ALIAS_GUIDE.md              # 명령어 별칭
│   │   ├── SHAPE_GUIDE.md              # 도형 가이드
│   │   ├── MINECRAFT_TEST_GUIDE.md     # 테스트 가이드
│   │   ├── MOD_UPDATE_GUIDE.md         # 모드 업데이트
│   │   └── OFFLINE_NAME_CACHE_GUIDE.md # 오프라인 닉네임
│   ├── architecture/                   # 아키텍처 문서
│   │   ├── ARCHITECTURE_SPEC.md        # 아키텍처 명세
│   │   └── TECHNICAL_DETAILS.md        # 기술 상세
│   ├── implementation/                 # 구현 문서 (*_IMPL.md)
│   │   ├── ASYNC_EDIT_IMPL.md
│   │   ├── WORK_QUEUE_IMPL.md
│   │   ├── PROGRESS_BAR_IMPL.md
│   │   ├── AUTO_PERFORMANCE_IMPL.md
│   │   ├── BLOCK_PLACEMENT_IMPL.md
│   │   ├── UNDO_REDO_IMPL.md
│   │   ├── PATTERN_AUTOCOMPLETE_IMPL.md
│   │   ├── MULTI_PROGRESS_IMPL.md
│   │   ├── COMPLETION_TIME_IMPL.md
│   │   ├── SET_COMMAND_IMPL.md
│   │   ├── SET_PATTERN_IMPL.md
│   │   ├── CUSTOM_ARGUMENT_IMPL.md
│   │   └── PACKED_API_IMPL.md
│   └── automation/                     # 빌드 자동화
│       └── platform-matrix.yml
│
├── 📁 tools/                            # 개발 도구
│   ├── scripts/                        # 모든 스크립트 통합
│   │   ├── README.md                   # 스크립트 가이드
│   │   ├── test_minecraft.bat/.sh      # 마인크래프트 테스트
│   │   ├── install_mod.bat/.sh         # 모드 설치
│   │   ├── run_tests.bat/.sh           # 단위 테스트
│   │   ├── normalize-settings.ps1      # 설정 정규화
│   │   ├── scaffold-version.ps1        # 버전 스캐폴드 (PS)
│   │   └── scaffold-version.sh         # 버전 스캐폴드 (Bash)
│   └── templates/                      # 모듈 템플릿
│       ├── fabric-mod-build.gradle.kts
│       ├── ai/
│       ├── common/
│       ├── core/
│       └── gui/
│
└── 📁 gradle/                           # Gradle 설정
    ├── conventions/                    # Gradle 컨벤션
    │   └── logic-guard.gradle.kts     # 아키텍처 가드
    └── wrapper/                        # Gradle Wrapper
        ├── gradle-wrapper.jar
        └── gradle-wrapper.properties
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
- **목적**: Forge 1.21.1 플랫폼 구현 (완료)
- **언어**: Java 21
- **의존성**: api, logic, Forge API
- **특징**: 플랫폼 브릿지, 어댑터, 믹스인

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

---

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

3dio/mod-fabric-1_21_1
├── 3dio/common
│   └── api
├── core/logic
└── Fabric API

3dio/mod-forge-1_21_1
├── 3dio/common
│   └── api
├── core/logic
└── Forge API

ai/mod-fabric-1_21_1
├── ai/common
│   └── api
├── core/logic
└── Fabric API

ai/mod-forge-1_21_1
├── ai/common
│   └── api
├── core/logic
└── Forge API

gui/mod-fabric-1_21_1
├── gui/common
│   └── api
├── core/logic
└── Fabric API

gui/mod-forge-1_21_1
├── gui/common
│   └── api
├── core/logic
└── Forge API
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
1. 어떤 기능인가? → 모듈 선택 (core, 3dio, ai, gui)
2. 로직인가 플랫폼인가? → 계층 선택 (logic/common vs mod-*)
3. 구체적 위치 → 패키지 네비게이션

### 문서 찾기
1. 사용법? → `docs/guides/`
2. 설계? → `docs/architecture/`
3. 구현? → `docs/implementation/`
4. 스크립트? → `tools/scripts/README.md`

### 설정 변경
1. 빌드 설정? → `build.gradle.kts`
2. 모드 설정? → `config/buildpali-core.json`
3. 모드 메타? → `fabric.mod.json`

## 📚 관련 문서

- [README.md](../README.md) - 프로젝트 개요
- [문서 인덱스](README.md) - 모든 문서 목록
- [스크립트 가이드](../tools/scripts/README.md) - 스크립트 사용법
- [기술 문서](architecture/TECHNICAL_DETAILS.md) - 아키텍처 상세

---

이 문서는 프로젝트 구조 변경 시 함께 업데이트됩니다.
