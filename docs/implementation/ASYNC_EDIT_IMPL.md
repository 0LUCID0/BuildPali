# 비동기 편집(Async Edit) 구현 개요

> 최종 업데이트: 2025-12-31

대량 블록 작업을 메인 스레드 블로킹 없이 처리하기 위한 비동기 편집 파이프라인(AsyncEditSession, BatchQueue, ChunkBatcher 등) 개요입니다.

---

## 핵심 컴포넌트

- **BatchQueueImpl** (`core/logic/.../BatchQueueImpl.java`)  
  - 작업 큐/우선순위 관리, 최대 동시 실행 수 제한, 토큰버킷 기반 rate-limit, 취소 지원.
- **ChunkBatcher** (`.../ChunkBatcher.java`)  
  - 청크 단위 그룹화, 순서 최적화(Y 오름차순), 캐싱된 청크 버퍼.
- **AsyncEditSession** (`.../AsyncEditSession.java`)  
  - 비동기 작업 묶음, 버퍼 크기/버스트 제한, 진행률 트래킹(CompletableFuture).
- **HistoryAwareBatchQueue**  
  - Undo/Redo 시 동시 실행 1개로 제한, 히스토리 소스별 격리.
- **WorldAccess (Fabric/Forge)**  
  - `setBlock`/`setBlockPacked` 오버로드로 플랫폼별 배치.
- **Scheduler**  
  - 서버 틱과 연동해 배치량을 예산 기반(`tickTimeBudgetMs`)으로 분할.

---

## 흐름
1. 커맨드(`bp edit set`, `bp gen ...` 등)에서 `AsyncEditSession` 생성.
2. 선택 영역/도형 계산 → `session.setBlock(...)` 반복 호출.
3. `session.commit()` → `BatchQueue`에 `BatchOperation` 제출.
4. `BatchQueue.process`가 틱 예산/속도 제한에 맞춰 `WorldAccess.setBlock` 호출.
5. 완료/취소/에러 결과는 `CompletableFuture`로 반환, 메시지 전송.

---

## 속도 제어
- 설정: `tickTimeBudgetMs`(기본 25ms) → 내부 히스틱으로 blocks/sec 환산.
- 동적 보정: `AUTO_PERFORMANCE_IMPL.md`에 정리된 TPS/메모리 기반 자동 속도 조절과 연계 가능.
- Undo/Redo: `setMaxConcurrent(1)`로 순차 실행.

예시:
```java
int tickBudgetMs = config.getTickTimeBudgetMs(); // 기본 25
int rate = Math.max(1, tickBudgetMs * 40000);    // 초기 히스틱
batchQueue.setRateLimit(rate);
```

---

## 간단 예시
```java
Scheduler scheduler = new FabricScheduler(server);
WorldAccess worldAccess = new FabricWorldAccess(world);
BatchQueue batchQueue = new BatchQueueImpl(scheduler, worldAccess);

AsyncEditSession session = new AsyncEditSession(
    sessionId,
    playerId,       // history source
    batchQueue,
    scheduler,
    worldAccess
);

// 블록 추가
blocks.forEach(blockPos -> session.setBlock(blockPos, block));

// 커밋
session.commit().thenAccept(result -> {
    // 진행/완료 메시지 전송
});
```

---

## 실행 시 고려사항
- **스레드 안전**: 내부에서 Concurrent 자료구조 사용, 외부 호출 시 플랫폼 스레드 규칙 준수.
- **취소**: 플레이어 중단/로그아웃 시 `cancel()`로 즉시 중단 가능.
- **진행 표시**: 다중 진행률 바(`MULTI_PROGRESS_IMPL.md`)와 연계해 작업별 상태 표시.
- **히스토리**: Undo/Redo는 동일 sourceId로 묶어 순차 처리.
- **라이팅/물리**: 배치 시 `BLOCK_PLACEMENT_IMPL.md`의 플래그/라이팅 보정 참고.

---

## 참고/연계 문서
- `AUTO_PERFORMANCE_IMPL.md` – TPS/메모리 기반 자동 속도 조절
- `BLOCK_PLACEMENT_IMPL.md` – 플래그/라이팅 최적화
- `PACKED_API_IMPL.md` – PackedPos/Palette 기반 무할당 경로
- `SET_PATTERN_IMPL.md` – 패턴 기반 배치
- `WORK_QUEUE_IMPL.md` – 작업 큐 세부

---

향후 개선: 그래프형 진행률 수집, 작업별 메트릭(프로메테우스), 도중 리샘플링 기반 자동 속도 조절 고도화.***
