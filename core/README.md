# ️ 빌드빨리 (BuildPali) Core Module (`:core`)

빌드빨리(BuildPali) 편집 엔진의 중심 모듈로, 순수 알고리즘(`logic`)과 Minecraft Fabric 런타임 구현(`mod-fabric-1_21_1`)으로 분리되어 있습니다.

---

##  3단계 정보 탐색 (Progressive Navigation)
- **1단계 (현재 마크다운)**: Core 아키텍처 개요, 서브 프로젝트 역할 분담, 패키지 맵
- **2단계 (하위 `package-info.java`)**: 각 패키지의 책임, 클래스 목록, 핵심 상태(`Key State`) 및 주요 메서드(`Key Methods`)
- **3단계 (클래스/메서드 Javadoc)**: 개별 소스 파일의 `@param`, `@return`, 알고리즘 및 락킹 구조

---

## ️ 하위 모듈 구성

- `core/logic` (`:core:logic`): 순수 편집/히스토리/배치 큐/수학 연산 (Java 8, 플랫폼 독립)
- `core/mod-fabric-1_21_1` (`:core:mod-fabric-1_21_1`): Minecraft 1.21.1 Fabric API 통합 및 명령어/이벤트/런타임

---

## ️ 2단계 핵심 패키지 네비게이션 맵

### 1. `core:logic` (순수 비즈니스 로직)
| 도메인 영역 | 2단계 `package-info.java` | 주요 역할 및 컴포넌트 |
| :--- | :--- | :--- |
| **비동기 배치 큐** | [`logic.edit.operation`](logic/src/main/java/dev/buildpali/core/logic/edit/operation/package-info.java) | `BatchQueueImpl`, `BatchStatsTracker`, `PerformanceMonitor`, 청크 배치화 |
| **명령어 엔진** | [`logic.command`](logic/src/main/java/dev/buildpali/core/logic/command/package-info.java) | `CoreCommandModule`, `GenerateTreeCommand`; 명령 파서·별칭(`command.alias`)·WorldEdit 호환 처리(`command.worldedit`) |
| **히스토리/Undo** | [`logic.history`](logic/src/main/java/dev/buildpali/core/logic/history/package-info.java) | 세션별 변경점 기록, 압축 버퍼, Undo/Redo 트랜잭션 |
| **클립보드** | [`logic.clipboard`](logic/src/main/java/dev/buildpali/core/logic/clipboard/package-info.java) | 메모리 클립보드 버퍼, 3차원 아핀 변환(회전/대칭) |
| **브러시 알고리즘** | [`logic.brush`](logic/src/main/java/dev/buildpali/core/logic/brush/package-info.java) | 스피어, 실린더, 스무스, 침식 필터 브러시 |
| **복셀 도형/미로** | [`logic.shape`](logic/src/main/java/dev/buildpali/core/logic/shape/package-info.java) | 절차적 프리미티브 도형 및 미로 생성기 |

### 2. `core:mod-fabric-1_21_1` (Fabric 런타임 통합)
| 도메인 영역 | 2단계 `package-info.java` | 주요 역할 및 컴포넌트 |
| :--- | :--- | :--- |
| **명령어 카테고리** | [`command.categories`](mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/package-info.java) | 하위 명령어 라우팅 및 인자 파싱 |
| **히스토리 명령어** | [`command.categories.history`](mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/history/package-info.java) | `HistoryCommands`, 스냅샷/브랜치/선택영역 되돌리기 |
| **생성 명령어** | [`command.categories.gen`](mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen/package-info.java) | `GenCommands`, 커브, 메시 변형, 도형 생성 |
| **클립 명령어** | [`command.categories.clip`](mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/clip/package-info.java) | `ClipCommands`, 엔티티/슬롯/공유 클립보드 액션 |
| **스코어보드 HUD** | [`ui.scoreboard`](mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/ui/scoreboard/package-info.java) | `ScoreboardProgressDisplay`, 비동기 큐 진행률 렌더러 |