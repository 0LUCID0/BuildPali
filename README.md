# 🏛️ BuildPali (빌드팔리)

> **Minecraft 1.21.1 비동기 대규모 월드 편집 엔진 & 차세대 크리에이티브 GUI 에디터**  
> 고성능 복셀 조작, 직관적인 독(Dockable) 기반 인게임 IDE 화면, AI 기반 건축 파이프라인 제공.

---

## 🧭 점진적 정보 탐색 체계 (Progressive Information Architecture)

BuildPali는 사용자, 신규 기여자, 그리고 LLM(AI 어시스턴트)이 시스템을 체계적으로 이해하고 원하는 정보로 단계적으로 접근할 수 있도록 **3단계 계층적 문서화 표준**을 따릅니다:

```text
┌─────────────────────────────────────────────────────────────────┐
│ Level 1: Markdown (조감도 & 아키텍처)                           │
│ - 루트 README, docs/STRUCTURE.md, 각 모듈 README.md             │
│ - 역할: 시스템 개요, 모듈 경계, 도메인별 디렉토리 및 패키지 맵  │
└──────────────────────────────┬──────────────────────────────────┘
                               │ (하위 패키지 탐색)
                               ▼
┌─────────────────────────────────────────────────────────────────┐
│ Level 2: Package-Info (패키지 책임 & 컴포넌트 맵)               │
│ - 각 디렉터리의 package-info.java                               │
│ - 역할: 패키지 책임(Responsibilities), 소속 클래스 목록,        │
│         핵심 상태 변수(Key State) 및 주요 메서드(Key Methods)    │
└──────────────────────────────┬──────────────────────────────────┘
                               │ (클래스 {@link ...} 탐색)
                               ▼
┌─────────────────────────────────────────────────────────────────┐
│ Level 3: Class / Method Comments & Javadoc (상세 구현)          │
│ - 개별 .java 소스 파일, 클래스 헤더 Javadoc, 메서드 주석        │
│ - 역할: @param, @return, @throws, 스레드 안전성, 세부 알고리즘 │
└─────────────────────────────────────────────────────────────────┘
```

1. **1단계: 마크다운 문서 (Macro Level)**
   - 전체 시스템 조감도와 모듈 간 의존성, 도메인 설계를 파악합니다.
   - 찾고자 하는 기능이 속한 모듈과 해당 패키지의 `package-info.java` 위치를 확인합니다.
2. **2단계: 패키지 인포 (`package-info.java`) (Meso Level)**
   - 해당 패키지가 담당하는 책임 범위(`Responsibilities`)를 확인합니다.
   - 패키지에 속한 클래스 목록과 각 클래스의 핵심 상태 변수(`Key State / Fields`), 공개 진입점 메서드(`Key Methods`)를 확인합니다.
   - `{@link ClassName}` 링크를 통해 목적에 맞는 클래스로 바로 진입합니다.
3. **3단계: 클래스 및 메서드 주석/Javadoc (Micro Level)**
   - 클래스 및 메서드 선언부의 상세 Javadoc을 통해 정확한 파라미터(`@param`), 반환값(`@return`), 예외 조건(`@throws`), 동시성 제어 및 알고리즘 구현을 파악합니다.

---

## 📦 모듈 구조 및 1-to-2단계 네비게이션 맵

| 모듈 | Gradle 프로젝트 | 설명 | 1단계 안내 문서 | 2단계 핵심 `package-info.java` |
| :--- | :--- | :--- | :--- | :--- |
| **`api`** | `:api` | 플랫폼 독립 공통 인터페이스 & 계약 (Java 8) | [`api/README.md`](api/README.md) | [`api/package-info.java`](api/src/main/java/dev/buildpali/api/package-info.java) |
| **`core`** | `:core:logic`<br>`:core:mod-fabric-1_21_1` | 편집 엔진, 비동기 배치 큐, 히스토리, 명령어 | [`core/README.md`](core/README.md) | [`logic/package-info.java`](core/logic/src/main/java/dev/buildpali/core/logic/package-info.java)<br>[`operation/package-info.java`](core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/package-info.java) |
| **`gui`** | `:gui:mod-fabric-1_21_1` | owo-lib 기반 Dockable 인게임 에디터 화면 | [`gui/README.md`](gui/README.md) | [`client/state/package-info.java`](gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/state/package-info.java)<br>[`client/input/package-info.java`](gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/input/package-info.java) |
| **`ai`** | `:ai:logic`<br>`:ai:mod-fabric-1_21_1` | AI 기반 프롬프트 플래너 및 블록 빌딩 | [`ai/README.md`](ai/README.md) | [`ai/logic/package-info.java`](ai/logic/src/main/java/dev/buildpali/ai/logic/package-info.java)<br>[`plan/package-info.java`](ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/handlers/plan/package-info.java) |
| **`3dio`** | `:3dio:logic`<br>`:3dio:mod-fabric-1_21_1` | 설계도 형식 .schem/.schematic/.litematic (core의 .nbt 외) | [`3dio/README.md`](3dio/README.md) | [`io/logic/package-info.java`](3dio/logic/src/main/java/dev/buildpali/io/logic/package-info.java) |
| **`terrain`**| `:terrain:logic`<br>`:terrain:mod-fabric-1_21_1` | 절차적 노이즈 및 바이옴/침식 지형 생성 | [`terrain/README.md`](terrain/README.md) | [`terrain/logic/package-info.java`](terrain/logic/src/main/java/dev/buildpali/terrain/logic/package-info.java) |

---

## 🛠️ 개발 및 빌드 환경

### 요구 사항
- **JDK**: Java 21 (Gradle Toolchain이 자동으로 설정)
- **Minecraft**: 1.21.1 (Fabric Loader)
- **주요 라이브러리**: Fabric API, owo-lib (GUI)

### 핵심 명령어
```powershell
# 전체 모듈 컴파일
.\gradlew.bat compileJava compileClientJava

# 단위 테스트 실행
.\gradlew.bat test

# 인게임 클라이언트 통합 실행 (모든 모드 로드)
.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient
```

---

## 📚 상세 문서 링크
- [구조 및 아키텍처 상세 (`docs/STRUCTURE.md`)](docs/STRUCTURE.md)
- [문서 전체 허브 (`docs/README.md`)](docs/README.md)
- [빠른 시작 가이드 (`docs/QUICK_START.md`)](docs/QUICK_START.md)