# 작업 큐(Work Queue) 구현

> 최종 업데이트: 2025-12-31

플레이어별/서버 전체 동시 작업 수를 제한하고, 대기열을 관리하는 시스템 요약입니다. 대형 편집 명령(`/bp gen ...`, `/bp edit ...`, `/bp clip ...`)이 비동기 큐를 통해 처리됩니다.

---

## 목표
- 플레이어당 동시 작업 제한(기본 3개)과 서버 전체 제한을 두어 폭주 방지.
- 초과 작업은 대기열에 넣고, 슬롯이 비면 자동 실행.
- 작업 진행률/속도를 HUD(ScoreboardProgressDisplay)로 표시.
- 취소/중단 플래그를 저장해 안전하게 작업을 끊어냄.

---

## 핵심 구조

### PlayerWorkQueue (요약)
```java
class PlayerWorkQueue {
    AtomicInteger activeJobs = new AtomicInteger(0);
    Queue<Runnable> waitingQueue = new ConcurrentLinkedQueue<>();
    Map<String, JobProgress> activeJobProgress = new ConcurrentHashMap<>();
    Map<String, AtomicBoolean> cancelFlags = new ConcurrentHashMap<>();
    Map<String, BatchQueue> batchQueues = new ConcurrentHashMap<>();

    boolean canStartJob() { return activeJobs.get() < MAX_CONCURRENT_JOBS_PER_PLAYER
        && serverActiveJobs.get() < MAX_CONCURRENT_JOBS_SERVER; }

    void startJob(Runnable job) { /* 가능 시 즉시 실행, 아니면 대기열에 push */ }
    void finishJob() { /* active 감소, 다음 대기 작업 실행 */ }
    void registerJob(String jobId, String name) { /* HUD 등록 */ }
    void updateJobProgress(...) { /* HUD 업데이트 */ }
    void removeJob(String jobId) { /* HUD 제거 */ }
}
```

### 진행 표시
`ProgressDisplay.updateJob(playerId, jobId, progress, completed, total, speed)` 형태로 HUD 동기화. 완료/취소 시 `removeJob`.

### 취소/일시정지 플래그
작업별 `AtomicBoolean`을 저장해 BatchQueue/AsyncEditSession에서 주기적으로 체크 후 중단 처리.

---

## 실행 흐름
1. 커맨드 실행 → `PlayerWorkQueue.startJob` 호출. 여유 슬롯 없으면 대기열로 이동.
2. BatchQueue/AsyncEditSession이 비동기로 블록 배치 실행.
3. 진행률/속도를 주기적으로 HUD에 반영.
4. 작업 완료/실패/취소 → `finishJob()` 호출 → 다음 대기 작업 자동 실행.

---

## 기본 설정(예시)
- `MAX_CONCURRENT_JOBS_PER_PLAYER = 3`
- 서버 전체 제한은 코드/Config에서 별도 지정 가능.
- 추후 Config 노출 시:
  - `maxConcurrentJobsPerPlayer`
  - `maxConcurrentJobsServer`

---

## 예시 메시지
- 시작: `Starting job... (Active: 2/3)`
- 대기열 진입: `Queue is full (3/3). Added to queue (position: 1)`
- 완료: `Job finished (3142 blocks). Starting next queued job...`
- 조회: `/bp queue` → 활성/대기 작업 수 출력

---

## 커맨드 적용 범위
- 모든 대형 편집 명령(`/bp edit ...`, `/bp gen ...`, `/bp clip ...`, `/bp history undo/redo` 등)이 작업 큐를 통해 제출됩니다.

---

## 향후 개선
- Config 기반 동시 작업 제한/대기열 크기 노출
- 작업별 메트릭(Log/Prometheus) 수집
- 대기열 우선순위(관리자/플레이어) 옵션
- GUI/액션바 알림 추가
