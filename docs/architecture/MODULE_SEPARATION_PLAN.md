# 🧩 BuildPali 모듈 분리 계획

> 작성일: 2025-12-28

## 📋 개요

BuildPali를 5개의 독립적인 모드로 분리하여 사용자가 필요한 기능만 선택적으로 설치할 수 있도록 한다.

```
┌─────────────────────────────────────────────────────────────────┐
│                        사용자 선택 모드                           │
├─────────────┬─────────────┬─────────────┬─────────────┬─────────┤
│   3dio      │   terrain   │     gui     │     ai      │  core   │
│  (파일I/O)   │  (지형생성)  │ (Axiom GUI) │  (AI편집)   │ (필수)   │
├─────────────┴─────────────┴─────────────┴─────────────┼─────────┤
│                    core 모드 의존                       │         │
└─────────────────────────────────────────────────────────┴─────────┘
                                │
                    ┌───────────┴───────────┐
                    │      core/logic       │
                    │      (Java 8)         │
                    └───────────┬───────────┘
                                │
                    ┌───────────┴───────────┐
                    │         api           │
                    │      (Java 8)         │
                    └───────────────────────┘
```

## 🎯 모드별 역할 정의

### 1. **core** (필수 모드)
> 모든 다른 모드가 의존하는 기본 모드

**포함 기능:**
- 선택 영역 (pos1/pos2, wand)
- 기본 편집 (set, replace, copy, paste, cut)
- 도형 생성 (sphere, cylinder, pyramid, cone, torus, etc.)
- 히스토리 (undo/redo)
- 비동기 배치 시스템 (시간 예산 기반)
- 클립보드 (압축 + 디스크 스왑)
- 브러시 시스템
- Chest UI (대안용 간단한 GUI)
- 설정 시스템

**명령어:** `/bp set`, `/bp sphere`, `/bp copy`, `/bp undo`, etc.

---

### 2. **3dio** (선택 모드)
> 파일 입출력 기능

**포함 기능:**
- Schematic 저장/불러오기 (.schem, .schematic)
- Structure 파일 (.nbt)
- Litematica 호환 (.litematic)
- WorldEdit 호환 포맷
- 대량 내보내기/가져오기

**명령어:** `/bp schem save`, `/bp schem load`, `/bp export`, `/bp import`

**의존성:** `core`

---

### 3. **terrain** (선택 모드) - *신규*
> 지형 생성 및 조작

**포함 기능:**
- 지형 브러시 (smooth, erode, raise, lower)
- 바이옴 편집
- 동굴 생성
- 자연 구조물 생성 (나무, 바위, etc.)
- 노이즈 기반 지형 생성
- 마스크 기반 지형 조작

**명령어:** `/bp terrain smooth`, `/bp biome set`, `/bp gen tree`

**의존성:** `core`

---

### 4. **gui** (선택 모드)
> Axiom 수준의 고급 GUI

**포함 기능:**
- 시각적 선택 영역 표시 (렌더링)
- 블록 팔레트 GUI
- 브러시 설정 GUI
- 실시간 미리보기
- 드래그 앤 드롭 편집
- 키바인드 커스터마이징
- 고급 도구 UI

**의존성:** `core`

**참고:** core에는 Chest UI 기반의 기본 GUI가 포함됨

---

### 5. **ai** (선택 모드)
> AI 기반 편집

**포함 기능:**
- 자연어 명령 (`/bp ai "make a castle"`)
- 구조물 자동 완성 (현재 구현 중)
- 스타일 전이 (테마 변경, 기본 지원)
- 패턴 인식 및 반복 (향후 지원 예정)
- 지능형 채우기 (context-aware fill, 기본 지원)

**명령어:** `/bp ai generate`, `/bp ai complete`, `/bp ai style`

**의존성:** `core`

**참고:** 현재 `BuildPaliAiExtension` 클래스에서 자연어 명령어 처리 및 스타일 전이 기능이 구현되어 있으며, 추가 기능은 향후 업데이트 예정입니다.

---

## 📂 디렉토리 구조 변경

### 현재 구조
```
buildpali/
├── api/
├── core/
│   ├── logic/
│   ├── mod-fabric-1_21_1/
│   └── mod-forge-1_21_1/
├── 3dio/
│   ├── mod-fabric-1_21_1/
│   └── mod-forge-1_21_1/
├── gui/
├── ai/
└── (terrain 없음)
```

### 제안 구조
```
buildpali/
├── api/                          # 공통 API (Java 8)
│
├── core/
│   ├── logic/                    # 핵심 로직 (Java 8)
│   ├── mod-fabric-1_21_1/        # Fabric 구현
│   └── mod-forge-1_21_1/         # Forge 구현
│
├── 3dio/
│   ├── logic/                    # 파일 I/O 로직 (Java 8) ← 추가
│   ├── mod-fabric-1_21_1/
│   └── mod-forge-1_21_1/
│
├── terrain/                      # ← 신규 모듈
│   ├── logic/                    # 지형 로직 (Java 8)
│   ├── mod-fabric-1_21_1/
│   └── mod-forge-1_21_1/
│
├── gui/
│   ├── logic/                    # GUI 로직 (선택적)
│   ├── mod-fabric-1_21_1/
│   └── mod-forge-1_21_1/
│
└── ai/
    ├── logic/                    # AI 로직 (Java 8) ← 추가
    ├── mod-fabric-1_21_1/
    └── mod-forge-1_21_1/
```

---

## 🔧 core 모듈에서 분리해야 할 기능

### BuildPaliCoreFabricMod.java 분석 (1951줄)

현재 core에 있지만 다른 모듈로 이동해야 할 기능:

| 기능 | 현재 위치 | 이동 대상 | 이유 |
|------|----------|----------|------|
| Schematic 저장/로드 | core | **3dio** | 파일 I/O 기능 |
| `/bp schem` 명령어 | core | **3dio** | 파일 I/O 관련 |
| (지형 기능 없음) | - | **terrain** | 신규 추가 |
| (고급 GUI 없음) | - | **gui** | Axiom 스타일 |
| (AI 기능 없음) | - | **ai** | 신규 추가 |

### core에 유지해야 할 기능

```java
// BuildPaliCoreFabricMod.java에서 유지
- Selection (pos1, pos2, wand)
- Basic editing (set, replace, fill)
- Shapes (sphere, cylinder, pyramid, etc.)
- History (undo, redo)
- Clipboard (copy, cut, paste, rotate, flip)
- Brush system (basic brushes)
- BatchQueue (async processing)
- Config system
- Chest UI (fallback GUI)
- Progress display
- Performance monitor
```

---

## 🔌 모듈 간 통신 (API 설계)

### 1. Core가 제공하는 SPI (Service Provider Interface)

```java
// api/src/main/java/dev/buildpali/api/spi/

/**
 * 다른 모듈이 core에 기능을 등록하기 위한 인터페이스
 */
public interface BuildPaliExtension {
    String getModuleId();
    void onEnable(CoreServices services);
    void onDisable();
}

/**
 * Core가 확장 모듈에 제공하는 서비스
 */
public interface CoreServices {
    SelectionService getSelection(String playerId);
    ClipboardService getClipboard(String playerId);
    HistoryService getHistory();
    BatchQueue getBatchQueue(WorldAccess world);
    CommandRegistry getCommandRegistry();
    BrushRegistry getBrushRegistry();
    ConfigService getConfig();
}
```

### 2. 모듈 등록 예시

```java
// 3dio 모듈
public class ThreeDioExtension implements BuildPaliExtension {
    @Override
    public String getModuleId() { return "3dio"; }
    
    @Override
    public void onEnable(CoreServices services) {
        // schematic 명령어 등록
        services.getCommandRegistry().register(
            new SchematicCommand(services)
        );
    }
}

// terrain 모듈
public class TerrainExtension implements BuildPaliExtension {
    @Override
    public void onEnable(CoreServices services) {
        // 지형 브러시 등록
        services.getBrushRegistry().register("smooth", new SmoothBrush());
        services.getBrushRegistry().register("erode", new ErodeBrush());
    }
}
```

### 3. Core의 확장 로딩

```java
// core에서 확장 모듈 자동 발견
public class ExtensionLoader {
    public void loadExtensions() {
        ServiceLoader<BuildPaliExtension> loader = 
            ServiceLoader.load(BuildPaliExtension.class);
        
        for (BuildPaliExtension ext : loader) {
            LOGGER.info("Loading BuildPali extension: " + ext.getModuleId());
            ext.onEnable(coreServices);
        }
    }
}
```

---

## 📦 Gradle 의존성 구조

### settings.gradle.kts
```kotlin
include("api")

include("core:logic")
include("core:mod-fabric-1_21_1")
include("core:mod-forge-1_21_1")

include("3dio:logic")
include("3dio:mod-fabric-1_21_1")
include("3dio:mod-forge-1_21_1")

include("terrain:logic")
include("terrain:mod-fabric-1_21_1")
include("terrain:mod-forge-1_21_1")

include("gui:mod-fabric-1_21_1")
include("gui:mod-forge-1_21_1")

include("ai:logic")
include("ai:mod-fabric-1_21_1")
include("ai:mod-forge-1_21_1")
```

### 각 모듈의 build.gradle.kts 의존성

```kotlin
// 3dio/mod-fabric-1_21_1/build.gradle.kts
dependencies {
    implementation(project(":api"))
    implementation(project(":3dio:logic"))
    
    // core 모드를 런타임 의존성으로 (JAR-in-JAR 아님)
    modImplementation(project(":core:mod-fabric-1_21_1"))
}

// terrain/mod-fabric-1_21_1/build.gradle.kts  
dependencies {
    implementation(project(":api"))
    implementation(project(":terrain:logic"))
    modImplementation(project(":core:mod-fabric-1_21_1"))
}
```

---

## 🚀 마이그레이션 단계

### Phase 1: API 확장 (1주)
1. `api` 모듈에 SPI 인터페이스 추가
2. `CoreServices` 인터페이스 정의
3. `BuildPaliExtension` 인터페이스 정의

### Phase 2: Core 리팩토링 (2주)
1. ExtensionLoader 구현
2. Schematic 관련 코드 분리 준비 (인터페이스화)
3. Chest UI 구현 (기본 GUI)
4. 내부 서비스들을 CoreServices로 노출

### Phase 3: 3dio 분리 (1주)
1. `3dio/logic` 생성 및 Schematic 로직 이동
2. `3dio/mod-fabric` 에서 명령어 등록
3. core에서 schematic 코드 제거

### Phase 4: terrain 신규 생성 (2주)
1. `terrain/logic` 생성
2. 지형 브러시 구현
3. 바이옴 편집 기능 구현

### Phase 5: gui 고급화 (3주+)
1. Axiom 스타일 렌더링 시스템
2. 블록 팔레트 GUI
3. 미리보기 시스템

### Phase 6: ai 기능 추가 (4주+)
1. AI 모델 연동 설계
2. 자연어 파서
3. 구조물 생성 AI

---

## 📝 체크리스트

### 즉시 수행 가능
- [ ] `terrain` 디렉토리 구조 생성
- [ ] `api`에 SPI 인터페이스 추가
- [ ] 각 모듈에 `logic` 서브모듈 추가
- [ ] settings.gradle.kts 업데이트

### 중기 작업
- [ ] Core에서 Schematic 코드 분리
- [ ] ExtensionLoader 구현
- [ ] Chest UI 구현

### 장기 작업
- [ ] GUI 모듈 Axiom 수준 구현
- [ ] AI 모듈 설계 및 구현
- [ ] Terrain 모듈 완성

---

## ❓ 결정 필요 사항

1. **terrain 모듈 범위**: 기존 WorldEdit의 지형 기능만? 아니면 더 고급 기능?
2. **GUI 모듈**: 클라이언트 전용 vs 서버-클라이언트 하이브리드?
3. **AI 모듈**: 로컬 AI vs 클라우드 API?
4. **Chest UI 범위**: 어느 수준까지 core에 포함?

