# 프로그레스바 구현 및 속도 설정

> 최종 업데이트: 2025-12-25

## 개요
마인크래프트 내에서 블록 생성 작업의 진행 상황을 실시간으로 표시하는 프로그레스바를 구현하고, 모든 명령어에서 속도 설정이 적용되도록 수정했습니다.

## 수정된 문제

### 1. 도형 명령어가 작동하지 않던 문제
**원인**: `WorldEditCommands`가 `//sphere` 형식만 인식했지만, `BuildPaliCommandRegistry`에서는 `/bp sphere` 형식을 전달
**해결**: 정규식 패턴을 수정하여 두 형식 모두 지원 (`(?://|/bp\\s+)sphere`)

### 2. /bp set에 speed 값이 반영되지 않던 문제
**원인**: `/bp set` 명령어가 `AsyncEditSession`과 `BatchQueue`를 사용하지 않고 동기 방식으로 처리
**해결**: 
- `AsyncEditSession`과 `BatchQueue` 사용으로 전환
- 속도 설정 및 실시간 업데이트 기능 추가
- 프로그레스바 표시 추가

## 구현 내용

### 1. API 변경 (BatchQueue.java)
```java
interface BatchStats {
    int getCompletedBlocks(); // 새로 추가된 메서드
    int getTotalBlocksQueued();
    // ... 기타 메서드들
}
```

### 2. Core Logic 변경 (BatchQueueImpl.java)
- `SourceStats` 클래스에 완료된 블록 추적 기능 추가
- `completedBlocks` 카운터 추가
- `processBatch()` 메서드에서 완료된 블록 수를 실시간 업데이트

### 3. Fabric Mod 변경 (BuildPaliCommandRegistry.java)
- 100ms마다 진행 상황을 확인하는 백그라운드 스레드 추가
- 액션바에 프로그레스바 표시
- 실시간 속도 업데이트와 통합

### 4. WorldEditCommands 패턴 수정
- 기존: `//sphere`, `//cylinder` 등만 인식
- 수정: `/bp sphere`, `/bp cylinder` 형식도 인식
- 정규식: `^(?://|/bp\\s+)sphere\\s+...`

### 5. BuildPaliCoreFabricMod /bp set 명령어 수정
- 동기 방식 → 비동기 `AsyncEditSession` 사용
- `BatchQueue`를 통한 블록 배치
- 속도 설정 적용 (`config.getBlocksPerTick()`)
- 실시간 속도 변경 지원
- 프로그레스바 표시

## 프로그레스바 형식

```
§a█████████████§7███████ §f45.3% §7(4530/10000 blocks, 5000/tick)
```

### 구성 요소:
- **시각적 바**: 20칸 (초록색 = 완료, 회색 = 남음)
- **퍼센트**: 정확한 진행률 표시
- **블록 수**: 완료된 블록/전체 블록
- **속도**: 현재 블록/틱 속도

## 특징

### ✅ 실시간 업데이트
- 100ms마다 진행 상황 갱신
- `/bp speed` 명령어로 속도를 바꾸면 즉시 반영

```java
// 실제 BuildPaliCommandRegistry 에서 사용되는 speedUpdater 루프 예제
CompletableFuture<Void> speedUpdater = CompletableFuture.runAsync(() -> {
    final java.util.concurrent.atomic.AtomicInteger lastCompletedRef = new java.util.concurrent.atomic.AtomicInteger(-1);
    boolean wasPaused = false;

    while (isRunning.get() && !isCancelled.get() && !Thread.currentThread().isInterrupted()) {
        try {
            Thread.sleep(100); // 100ms마다 체크

            if (!isRunning.get() || isCancelled.get()) break;

            // 일시정지 상태 처리
            if (isPaused.get()) {
                batchQueue.setRateLimit(0);
                if (!wasPaused) {
                    wasPaused = true;
                    int pausedAt = lastCompletedRef.get();
                    int pausedTotal = totalBlocksRef.get();
                    scheduler.runSync(() -> {
                        player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.paused", "job", jobName, "completed", String.valueOf(Math.max(0, pausedAt)), "total", String.valueOf(pausedTotal)), true);
                    });
                }
                continue;
            } else if (wasPaused) {
                wasPaused = false;
            }

            // 현재 설정에서 속도 읽기
            BuildPaliConfig currentConfig = configSupplier != null ? configSupplier.get() : null;
            int currentSpeed = currentConfig != null ? currentConfig.getBlocksPerTick() : 5000;
            batchQueue.setRateLimit(currentSpeed);

            // 완료된 블록 수 가져오기
            BatchQueue.BatchStats stats = batchQueue.getStatsForSource(historySourceId);
            int completed = stats.getCompletedBlocks();

            int total = totalBlocksRef.get();
            int lastCompleted = lastCompletedRef.get();

            if (total > 0 && isRunning.get() && completed != lastCompleted) {
                lastCompletedRef.set(completed);

                double progress = Math.min(100.0, (completed * 100.0) / total);
                final int fCompleted = Math.min(completed, total);
                final int fTotal = total;
                final int fSpeed = currentSpeed;
                final double fProgress = progress;

                scheduler.runSync(() -> {
                    workQueue.updateJobProgress(sessionId, fProgress, fCompleted, fTotal, fSpeed);
                    if (isRunning.get()) {
                        player.sendMessage(BuildPaliCoreFabricMod.msg("actionbar.progress", "job", jobName, "progress", String.format("%.0f", fProgress), "completed", String.valueOf(fCompleted), "total", String.valueOf(fTotal), "speed", String.valueOf(fSpeed)), true);
                    }
                });
            }
        } catch (InterruptedException e) {
            break;
        }
    }
});
```

### ✅ 비침투적 UI
- 액션바 사용으로 채팅창을 가리지 않음
- 핫바 바로 위에 표시
- 작업 완료 시 자동으로 사라짐

### ✅ 정확한 진행 상황
- 큐에 추가된 전체 블록 수를 기록
- 실제 배치 완료된 블록 수를 추적
- 정확한 진행률 계산

## 사용 예시

```bash
# 도형 명령어 테스트
/bp sphere stone 50

# 액션바에 프로그레스바 표시:
# §a█████§7███████████████ §f25.0% §7(12500/50000 blocks, 5000/tick)

# 진행 중에 속도 변경
/bp speed 10000

# 프로그레스바에 즉시 반영:
# §a██████████§7██████████ §f50.0% §7(25000/50000 blocks, 10000/tick)

# /bp set 명령어도 속도 설정이 적용됩니다
//pos1    # 첫 번째 위치 선택
//pos2    # 두 번째 위치 선택
/bp speed 20000    # 속도 설정
/bp set stone      # 프로그레스바와 함께 빠르게 실행!
```

## 기술 세부사항

### 스레드 안전성
- `volatile` 필드 사용으로 스레드 간 안전한 데이터 공유
- `AtomicInteger`로 카운터 관리
- `CompletableFuture`로 비동기 작업 관리

### 메모리 효율성
- 작업 완료 시 백그라운드 스레드 자동 종료
- 필요한 데이터만 추적 (전체/완료 블록 수)

### 성능 최적화
- 100ms 간격으로 업데이트 (너무 빈번하지 않게)
- 액션바 메시지는 메인 스레드에서 전송

## 향후 개선 사항 (선택사항)

1. **ETA (예상 완료 시간)** 추가
2. **속도 그래프** 표시 (블록/초)
3. **일시정지/재개** 기능
4. **다중 작업** 동시 진행 상황 표시
5. **설정 가능한 프로그레스바 스타일**

## 테스트 방법

```bash
# 1. 도형 명령어 테스트
/bp sphere stone 10
/bp cylinder glass 5 10
/bp pyramid dirt 8

# 2. 큰 도형으로 프로그레스바 확인
/bp sphere stone 50

# 3. 속도 변경 테스트
/bp sphere stone 100
/bp speed 1000    # 느리게
/bp speed 20000   # 빠르게

# 4. /bp set 명령어 테스트
//wand            # 지팡이 받기
# 좌클릭으로 pos1, 우클릭으로 pos2 설정
/bp speed 10000
/bp set stone     # 프로그레스바 확인
```
