# Undo/Redo 배치 최적화

> 최종 업데이트: 2025-12-31

`/bp history undo|redo` 실행 시 배치 처리 방식과 메시지 개선 내용을 정리합니다. 목표는 대량 블록 변경에도 안정적 속도와 명확한 피드백을 제공하는 것입니다.

---

## 목표
- Undo/Redo에서 블록이 많을 때도 안정적으로 처리(틱 예산 기반 rate-limit).
- 완료 메시지에 총 블록 수를 포함해 투명성 확보.
- 작업 동시성 제한으로 충돌/폭주 방지.

---

## 주요 변경
1) 완료 메시지 개선  
- 이전: 내부 changeSetCount를 노출하려다 잘못된 블록 수 출력.  
- 변경: 실제 배치된 블록 수(`totalBlockCount`)를 메시지에 사용.

2) 배치/속도 제어  
- `ChunkBatcher.batchBySize(changeList, sessionId, 0, desiredBlocksPerTick)`로 틱당 목표 블록 수에 맞춰 배치 분할.  
- `tickTimeBudgetMs`(기본 25ms)에서 blocks/sec 히스틱을 계산 → `desiredBlocksPerTick` 적용.  
- `BatchQueue.setMaxConcurrent(1)`로 Undo/Redo 동시 실행을 1개로 제한.

3) Redo 정합성  
- Redo 경로도 동일한 배치/메시지 로직을 사용하도록 통일.

---

## 코드 포인트
- 위치: `core/mod-fabric-1_21_1/.../command/BuildPaliCommandRegistry.java`
  - `executeUndoAsync(...)`
  - `executeRedoAsync(...)`

### 예시 스니펫
```java
BuildPaliConfig cfg = configSupplier != null ? configSupplier.get() : null;
int tickTimeBudgetMs = cfg != null ? cfg.getTickTimeBudgetMs() : 25;
int fallbackBps = Math.max(1, tickTimeBudgetMs * 40000); // 기존 숫자 스케일 보존 히스틱
int desiredBlocksPerTick = Math.max(1, (int) Math.round(fallbackBps / 20.0));

List<BatchOperation> batches =
    ChunkBatcher.batchBySize(changeList, sessionId, 0, desiredBlocksPerTick);

batchQueue.setMaxConcurrent(1); // Undo/Redo 단일 실행
for (BatchOperation b : batches) {
    futures.add(batchQueue.submit(b));
}
```

---

## 설정 가이드
- `tickTimeBudgetMs` 기본 25ms (필요 시 서버 성능에 맞춰 5~10ms 또는 30~40ms로 조정).
- Undo/Redo는 항상 `maxConcurrent=1` 유지 권장.

---

## 로그/검증 팁
- `latest.log`에서 배치 로그 확인:
  - `[BatchQueueImpl] Processing batch: <session>-batch-<n> blocks=<size>`
  - `Undo complete: <blocks> blocks in <seconds>`
- `blocks=<size>`가 `desiredBlocksPerTick` 근처로 유지되는지 확인.

---

## 참고
- `AUTO_PERFORMANCE_IMPL.md` – 자동 속도 조절
- `WORK_QUEUE_IMPL.md` – 동시 작업 제한/대기열
- `COMPLETION_TIME_IMPL.md` – 소요 시간 메시지
- `BLOCK_PLACEMENT_IMPL.md` – 배치 최적화/플래그
