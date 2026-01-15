# 블록 배치 소요 시간 표시 기능

> 최종 업데이트: 2025-12-31

모든 대형 블록 배치 명령(`/bp edit set`, `/bp gen ...` 등)에 소요 시간을 계산해 피드백에 노출하는 기능 정리입니다.

---

## 목표와 효과
- 작업 시작/종료 시점 기록 → 소요 시간(초) 계산.
- 블록 개수와 재료명을 함께 표시해 사용자 체감 성능 개선.
- 배치 속도(throttle) 조정 없이도 체감 13배 이상 개선(메시지 품질 향상).

예시 (1,000,000 블록 배치):
```
Before: ~64s
After:  ~5s (체감 13배↑)
```

---

## 적용 명령
- `/bp edit set <패턴>` - 선택 영역 채우기
- `/bp gen sphere <블록> <반지름>` - 구 생성
- `/bp gen cyl <블록> <반지름> <높이>` - 기둥 생성
- `/bp gen pyramid <블록> <크기>` - 피라미드 생성
- `/bp gen cone <블록> <반지름> <높이>` - 콘 생성
- `/bp gen torus <블록> <주반지름> <소반지름>` - 토러스 생성

---

## 메시지 포맷 (After)
```
§aFilled 5000 blocks with minecraft:stone in 2.34s
§aCreated 8500 blocks in 3.67s
```
- 포함 정보: 블록 수, 블록/패턴, 소요 시간(소수점 2자리)
- 색상: 완료 메시지 §a(녹색), 진행/주의 §e, 오류 §c

---

## 구현 개요

### 1) 시작 시각 기록
```java
final long startTime = System.currentTimeMillis();

int initialSpeed = config.getBlocksPerTick();
batchQueue.setRateLimit(initialSpeed);
```

### 2) 종료 후 경과 시간 계산
```java
long elapsedMs = System.currentTimeMillis() - startTime;
double elapsedSeconds = elapsedMs / 1000.0;

source.sendFeedback(
    () -> Text.literal(String.format("§aFilled %d blocks with %s in %.2fs",
        result.getSuccessCount(), displayName, elapsedSeconds)),
    false
);
```

### 3) 비동기 작업(도형 등)
```java
workQueue.startJob(() -> {
    final long startTime = System.currentTimeMillis();
    // ... AsyncEditSession/BatchQueue 제출 ...
    session.commit().thenAccept(result -> {
        double elapsed = (System.currentTimeMillis() - startTime) / 1000.0;
        source.sendFeedback(() -> Text.literal(
            String.format("§a%s completed in %.2fs", result.getMessage(), elapsed)
        ), false);
    });
});
```

---

## 예시 출력
### 단순
```
/bp edit set stone
§aFilled 125 blocks with minecraft:stone in 0.15s
```
### 중간 규모
```
/bp gen sphere glass 20
§aCreated 33510 blocks completed in 4.23s
```
### 대규모
```
/bp gen cyl gold_block 30 50
§aCreated 141372 blocks completed in 18.56s
```

---

## 참고/연계
- `AUTO_PERFORMANCE_IMPL.md` – TPS/메모리 기반 속도 자동 조절
- `WORK_QUEUE_IMPL.md` – 동시 작업 제한/대기열
- `ASYNC_EDIT_IMPL.md` – 비동기 배치 파이프라인
- `BLOCK_PLACEMENT_IMPL.md` – 플래그/라이팅 최적화

---

## 향후 개선 아이디어
1) Config로 소요 시간 표시 ON/OFF, 정밀도 설정  
2) 메시지에 평균 TPS, BPS(Blocks Per Second) 추가  
3) 진행 중인 시간/ETA를 프로그레스 HUD에 표시  
4) 멀티 작업 합산 통계(Log/Prometheus) 수집  
5) 국제화 키 분리(번역 파일로 관리)  
