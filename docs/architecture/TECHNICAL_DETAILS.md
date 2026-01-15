# BuildPali 기술 구현 상세 문서

> 최종 업데이트: 2025-12-25  
> 버전: 2.1

이 문서는 BuildPali 핵심 기술 설계 및 구현 포인트를 개발팀과 운영팀이 빠르게 참조할 수 있도록 요약한 문서입니다.
(자세한 구현·예제·추가 설명은 `docs/implementation/` 아래 개별 문서를 참고하세요.)

---

목차
- 아키텍처 개요
- 런타임 핵심 컴포넌트(요약)
- 작업 큐 및 프로그레스 요약
- 성능 자동조절(요점)
- 에러 처리·리소스 관리(권장 패턴)
- 구현 참고 문서(링크)
- 개발 체크리스트 (집중 항목)

---

## 아키텍처 개요

핵심 모듈(3계층)
- API (공용 인터페이스, 데이터 타입) — `api/`
- Logic (비즈니스 로직, 알고리즘) — `core/logic/`
- Platform (Minecraft 연동: Fabric/Forge 등) — `core/mod-*/`

실행 흐름(개요)
User command → CommandRegistry → AsyncEditSession → ChunkBatcher → BatchQueue → OperationExecutor → WorldAccess

---

## 런타임 핵심 컴포넌트(요약)
- `PerformanceMonitor` — TPS/메모리 감시 및 권장 속도 산출 (자세한 정책은 `implementation/AUTO_PERFORMANCE_IMPL.md` 참조)
- `BuildPaliCommandRegistry` — 명령어 등록 및 작업 큐와의 연동
- `PlayerWorkQueue` — 플레이어별 동시작업 제한·대기열 관리
- `AsyncEditSession` / `BatchQueueImpl` / `ChunkBatcher` — 비동기 편집·청크 단위 배칭·배치 큐
- `FabricWorldAccess` / `FabricBlockPlacer` — 플랫폼별 블록 배치(물리/광원 처리 포함)
- `BlockUpdateSuppressor` (mixin) — 엔진 레벨 이웃 업데이트 억제

> 구현된 클래스 및 상세 책임은 `implementation/ASYNC_EDIT_IMPL.md`, `BLOCK_PLACEMENT_IMPL.md`, `WORK_QUEUE_IMPL.md` 등을 참고하세요.

---

## 작업 큐 및 프로그레스(요약)
- 플레이어당 기본 동시 작업 수: 3 (구성 가능)
- 대기열: `ConcurrentLinkedQueue` 기반, `AtomicInteger`로 활성 작업 추적
- 진행률(Progress UI): 액션바 중심 표시, 100ms 주기로 갱신
- 프로그레스 데이터: completed blocks, total blocks, current speed

실제 동작과 UI 연동은 `BuildPaliCoreFabricMod`의 progress display와 `ScoreboardProgressDisplay` 구현을 통해 이루어집니다. 상세 동작/코드는 `implementation/PROGRESS_BAR_IMPL.md`를 확인하세요.

---

## 성능 자동조절(핵심 포인트)
- 모니터링 주기: TPS(2s), 속도업데이트(100ms)
- 권장 속도 계산: TPS / 메모리 기준으로 단계적 축소/증가
- 변경 임계치: 현행 대비 10% 이상 차이 시 설정 반영(불필요한 잦은 변경 방지)
- 동작: `PerformanceMonitor`가 권장값을 계산하면 `BatchQueue.setRateLimit()`에 반영

세부 알고리즘과 임계값은 `implementation/AUTO_PERFORMANCE_IMPL.md`에 정리되어 있습니다.

---

## 에러 처리 및 리소스 관리(권장 패턴)
- 모든 비동기 작업의 오류는 반드시 `.exceptionally()`로 처리
- 작업 종료/예외 경로에서 `finishJob()`(또는 동등한 정리 루틴)을 항상 호출
- 마인크래프트 API 호출(플레이어 메시지, 월드 변경 등)은 반드시 메인 스레드로 포워딩 (`scheduler.runSync()`)
- 루프/스레드 종료는 `AtomicBoolean isRunning` 같은 플래그로 안전하게 제어

이 체크리스트 항목들은 중앙 TODO로 통합되어 관리됩니다: `docs/TODO.md` (Implementation TODO 섹션) 참조

---

## 구현 참고 문서 (빠른 링크)
- 비동기 편집: implementation/ASYNC_EDIT_IMPL.md
- 블록 배치 최적화: implementation/BLOCK_PLACEMENT_IMPL.md
- 작업 큐 시스템: implementation/WORK_QUEUE_IMPL.md
- 프로그레스바: implementation/PROGRESS_BAR_IMPL.md
- 자동 성능 조정: implementation/AUTO_PERFORMANCE_IMPL.md
- 패턴 자동완성: docs/implementation/PATTERN_AUTOCOMPLETE.md
- 기타 구현 문서: docs/implementation/

---

## 개발 체크리스트(핵심, 구현 우선순위)
(구현 가능한 기능 항목만 요약 — 상세 진행 상황은 `docs/TODO.md`에서 관리)
1. `Region` 구체 구현: `CuboidRegion`, `CylinderRegion` (API 완성 우선)
2. Progress UI 개선: ETA(EMA) 계산, 액션바+스코어보드 통합, 소수 표기
3. Undo/Redo 영속성: 대용량 ChangeSet 스트리밍 및 디스크 백업
4. 내부 블록 ID 레지스트리 통합(1.7→1.20)
5. PatternAutocomplete: alias 필터·문맥 민감 추천 개선

자세한 우선순위·세부 항목은 `docs/TODO.md`를 확인하세요.

---

## 유지·관리 메모
- 문서는 구현 문서(`docs/implementation/*`)를 1차 소스(단일 책임, 코드 레퍼런스)로 삼고, 이 파일은 설계·운영 개요를 유지하는 용도로 간결하게 유지합니다.
- 코드 예제가 필요하면 개별 구현 문서에서 발췌하거나, 해당 구현 파일의 위치를 참조하세요.

---

궁금한 점이나 추가로 정리하고 싶은 섹션(예: 상세 에러 패턴, 테스트 시나리오, 운영 Runbook 등)이 있다면 알려주세요. 제가 바로 반영하겠습니다.
