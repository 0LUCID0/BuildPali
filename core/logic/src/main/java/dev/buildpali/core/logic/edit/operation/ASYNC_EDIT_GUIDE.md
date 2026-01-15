# 비동기 편집 시스템 (Async Edit System)

BuildPali의 비동기 편집 시스템은 대규모 월드 편집 작업을 효율적으로 처리하기 위한 고성능 배치 처리 프레임워크입니다.

## 📋 주요 기능

### 1. BatchQueue - 배치 작업 큐 관리
- **우선순위 기반 스케줄링**: 중요한 작업을 먼저 처리
- **동시성 제어**: 최대 동시 실행 배치 수 제한
- **속도 제한**: 초당 블록 변경 수 제한 (서버 부하 방지)
- **취소 지원**: 플레이어별 또는 배치별 취소 가능

### 2. AsyncEditSession - 자동 버퍼링 세션
- **자동 버퍼링**: 블록 변경을 버퍼에 모아서 배치 처리
- **청크 최적화**: 청크별로 그룹화하여 캐시 효율 향상
- **진행 상황 추적**: 큐에 대기 중인 블록 수 확인
- **결과 집계**: 성공/실패 통계 제공

### 3. ChunkBatcher - 청크 기반 최적화
- **청크별 그룹화**: 같은 청크의 블록을 함께 처리
- **크기별 분할**: 큰 작업을 관리 가능한 배치로 분할
- **캐시 지역성**: 메모리 액세스 패턴 최적화

## 🚀 사용 방법

### 기본 사용법 - AsyncEditSession

```java
// 1. BatchQueue 생성
BatchQueue batchQueue = CoreEditModule.getInstance()
    .createBatchQueue(scheduler, worldAccess);

// 2. AsyncEditSession 생성
AsyncEditSession session = CoreEditModule.getInstance()
    .createAsyncEditSession("session-1", "player-123", 
        batchQueue, scheduler, worldAccess);

// 3. 세션 설정
session.setBufferSize(10000)        // 10,000개 블록마다 자동 플러시
       .setPriority(5)               // 우선순위 설정
       .setChunkBatching(true);      // 청크 최적화 활성화

// 4. 블록 변경 추가
for (int x = 0; x < 100; x++) {
    for (int z = 0; z < 100; z++) {
        BlockPos3i pos = BlockPos3i.of(x, 64, z);
        session.setBlock(pos, stoneBlock);
    }
}

// 5. 커밋 및 결과 대기
session.commit().thenAccept(result -> {
    System.out.println("완료: " + result.getSuccessCount() + " 블록");
    System.out.println("실패: " + result.getFailureCount() + " 블록");
    System.out.println("소요시간: " + result.getTotalTimeMs() + "ms");
});
```

### 고급 사용법 - 직접 배치 제어

```java
// 배치 작업 생성
SimpleBatchOperation.Builder builder = new SimpleBatchOperation.Builder(
    "my-batch",
    "player-456"
).priority(10);

// 블록 변경 추가
for (int i = 0; i < 1000; i++) {
    builder.addChange(BlockPos3i.of(i, 64, 0), grassBlock);
}

// 제출 및 결과 처리
batchQueue.submit(builder.build())
    .thenAccept(result -> {
        System.out.println("배치 " + result.getBatchId() + " 완료");
        System.out.println("성공: " + result.getSuccessCount());
        System.out.println("처리시간: " + result.getProcessingTimeMs() + "ms");
    });
```

### 청크 최적화 사용

```java
// 블록 변경 리스트 생성
List<BlockChange> changes = new ArrayList<>();
for (int x = 0; x < 256; x++) {
    for (int z = 0; z < 256; z++) {
        changes.add(new BlockChangeImpl(
            BlockPos3i.of(x, 70, z),
            dirtBlock
        ));
    }
}

// 청크별로 최적화된 배치 생성
List<BatchOperation> batches = ChunkBatcher.batchByChunk(
    changes,
    "player-789",
    5  // 우선순위
);

// 모든 배치 제출
for (BatchOperation batch : batches) {
    batchQueue.submit(batch);
}
```

## ⚙️ 설정 옵션

### BatchQueue 설정

```java
// 동시 처리 배치 수 (기본값: 4)
batchQueue.setMaxConcurrent(8);

// 속도 제한 - 초당 블록 수 (0 = 무제한)
batchQueue.setRateLimit(100000);
```

### AsyncEditSession 설정

```java
session.setBufferSize(5000);        // 버퍼 크기
session.setPriority(10);             // 우선순위 (높을수록 먼저 처리)
session.setChunkBatching(true);      // 청크 최적화 활성화/비활성화
```

## 📊 모니터링

### 큐 상태 확인

```java
// 전역 통계
int queueSize = batchQueue.getQueueSize();      // 대기 중인 배치 수
int activeCount = batchQueue.getActiveCount();  // 처리 중인 배치 수

// 플레이어별 통계
BatchStats stats = batchQueue.getStatsForSource("player-123");
System.out.println("대기 중: " + stats.getQueuedCount());
System.out.println("처리 중: " + stats.getActiveCount());
System.out.println("총 블록 수: " + stats.getTotalBlocksQueued());
System.out.println("남은 시간: " + stats.getEstimatedSecondsRemaining() + "초");
```

### 세션 모니터링

```java
int queuedCount = session.getQueuedCount();
System.out.println("큐에 대기 중인 블록: " + queuedCount);
```

## 🛑 취소 처리

### 플레이어별 취소

```java
// 특정 플레이어의 모든 배치 취소
int cancelled = batchQueue.cancelAllForSource("player-123");
System.out.println(cancelled + "개 배치 취소됨");
```

### 배치별 취소

```java
// 특정 배치 취소
boolean success = batchQueue.cancelBatch("batch-id-123");
```

### 세션 취소

```java
// AsyncEditSession의 모든 대기 중인 작업 취소
int cancelled = session.cancel();
```

## 🎯 성능 최적화 팁

### 1. 버퍼 크기 조정
- **소규모 편집 (< 1,000 블록)**: 버퍼 크기 1,000-2,000
- **중규모 편집 (1,000-100,000 블록)**: 버퍼 크기 5,000-10,000
- **대규모 편집 (> 100,000 블록)**: 버퍼 크기 10,000-50,000

### 2. 청크 최적화
- 같은 청크 내 블록들을 함께 처리하면 **20-30% 성능 향상**
- `setChunkBatching(true)` 사용 권장

### 3. 우선순위 설정
- 사용자 상호작용: 우선순위 10 (높음)
- 백그라운드 작업: 우선순위 0-5 (낮음-중간)
- 시스템 작업: 우선순위 1 (매우 낮음)

### 4. 속도 제한
- **단일 플레이어 서버**: 무제한 (0)
- **소규모 서버 (< 10명)**: 100,000 블록/초
- **중규모 서버 (10-50명)**: 50,000 블록/초
- **대규모 서버 (> 50명)**: 20,000-30,000 블록/초

### 5. 동시성 설정
- **CPU 코어 수에 따라 조정**
- 4코어: maxConcurrent = 4
- 8코어: maxConcurrent = 6-8
- 16코어 이상: maxConcurrent = 8-12

## 🔧 아키텍처

```
┌─────────────────────┐
│  AsyncEditSession   │  ← 사용자가 블록 변경 추가
└──────────┬──────────┘
           │
           ├─ 버퍼링 (자동)
           │
           ↓
┌─────────────────────┐
│   ChunkBatcher      │  ← 청크별 최적화
└──────────┬──────────┘
           │
           ↓
┌─────────────────────┐
│    BatchQueue       │  ← 우선순위 큐 관리
│  ┌───────────────┐  │
│  │ Priority Queue│  │
│  └───────────────┘  │
└──────────┬──────────┘
           │
           ├─ 스케줄링 (동시성 제어)
           ├─ 속도 제한
           │
           ↓
┌─────────────────────┐
│  OperationExecutor  │  ← 비동기 실행
└──────────┬──────────┘
           │
           ↓
┌─────────────────────┐
│    WorldAccess      │  ← 실제 블록 변경
└─────────────────────┘
```

## 📝 예제 코드

전체 예제는 `AsyncEditExample.java` 파일을 참조하세요:
- 직접 배치 사용
- AsyncEditSession 사용
- 청크 최적화
- 모니터링
- 취소 처리
- 설정
- 에러 처리

## 🐛 문제 해결

### 성능이 느림
1. `setChunkBatching(true)` 활성화
2. `setMaxConcurrent()` 값 증가
3. `setRateLimit(0)` 무제한으로 설정

### 메모리 사용량이 높음
1. `setBufferSize()` 값 감소
2. `setMaxConcurrent()` 값 감소
3. 더 자주 `flush()` 호출

### 서버 렉
1. `setRateLimit()` 낮은 값 설정
2. `setMaxConcurrent()` 값 감소
3. 우선순위 낮춤

## 🔄 마이그레이션 가이드

### WorldEdit/FAWE에서 마이그레이션

```java
// WorldEdit/FAWE 방식
EditSession editSession = ...;
for (...) {
    editSession.setBlock(...);
}
editSession.commit();

// BuildPali 비동기 방식
AsyncEditSession session = ...;
for (...) {
    session.setBlock(...);  // 자동 버퍼링
}
session.commit().thenAccept(result -> {
    // 비동기 완료 처리
});
```

## 📚 관련 문서

- [Operation API](../../api/src/main/java/dev/buildpali/api/edit/operation/)
- [Concurrency API](../../api/src/main/java/dev/buildpali/api/concurrency/)
- [World Access API](../../api/src/main/java/dev/buildpali/api/io/)

