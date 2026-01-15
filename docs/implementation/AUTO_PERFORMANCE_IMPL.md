# TPS/메모리 기반 자동 속도 조절 구현

> 최종 업데이트: 2025-12-25

대량 편집 시 서버 TPS와 JVM 메모리 상태를 감시해 블록 배치 속도를 자동으로 조절하는 방식을 정리합니다.

---

## 자동조절 핵심 기능

### 1) 주기적 성능 모니터링
- **TPS 추적**: 서버 평균 틱 시간 기반 TPS 측정
- **메모리 사용률**: JVM 총/사용 메모리 비율 계산
- **간격 체크**: 100ms 수준 폴링(예: speedUpdater 스레드)

### 2) 자동 속도 조절

#### 기본 규칙 예시
| 상황 | TPS | 메모리 | 조치 |
|------|-----|--------|------|
| ❗ **위험** | < 15 | > 95% | 속도 75% 감소 (2000 → 500) |
| ⚠️ **주의** | < 18 | > 85% | 속도 30% 감소 (2000 → 1400) |
| ✅ **양호** | > 19.5 | < 70% | 속도 10% 증가 (1000 → 1100) |

### 3) 경고/회복 메시지
성능 저하 감지 시 메시지:
```
§ePerformance issue detected! Speed reduced: 2000 -> 1400
§eTPS: 17.5 | §cMemory: 87%
```

---

## 사용 방법

### 속도 확인
```bash
/bp perf
```
출력 예시:
```
§6━━━ Server Performance ━━━
§aTPS: 19.2 | §eMemory: 72%
§7Memory: 2956MB / 4096MB
§eConsider reducing speed for better stability
```

### 작업 예시
```bash
# 대형 작업
/bp gen sphere stone 80

# 자동조절이 감지되면:
# - TPS 하락 시 속도 자동 감소
# - 회복 시 점진적 증가
# - 경고 메시지 표시

# 진행 중 성능 확인
/bp perf
```

---

## 내부 로직

### PerformanceMonitor 예시
```java
public class PerformanceMonitor {
    // TPS 계산
    public double getCurrentTPS() {
        double avgTickTimeMs = server.getAverageTickTime();
        return 50.0 / avgTickTimeMs * 20.0;
    }

    // 메모리 사용률 계산
    public double getMemoryUsage() {
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long usedMemory = runtime.totalMemory() - runtime.freeMemory();
        return (double) usedMemory / maxMemory;
    }

    // 권장 속도 계산
    public int getRecommendedSpeed(int currentSpeed) {
        double tps = getCurrentTPS();
        double memoryUsage = getMemoryUsage();

        if (tps < 15.0 || memoryUsage > 0.95) {
            return currentSpeed / 4; // 75% 감소
        }
        if (tps < 18.0 || memoryUsage > 0.85) {
            return (int)(currentSpeed * 0.7); // 30% 감소
        }
        if (tps > 19.5 && memoryUsage < 0.7) {
            return (int)(currentSpeed * 1.1); // 10% 증가
        }
        return currentSpeed; // 변경 없음
    }
}
```

### 적용 흐름
`speedUpdater` 스레드가 100ms마다:
1. Config에서 설정된 기본 속도 읽기
2. TPS/메모리 기반 권장 속도 계산
3. 실제 적용 속도 = min(기본 속도, 권장 속도)
4. 속도 감소 시 경고 메시지 출력 (선택)

```java
int configSpeed = config.getBlocksPerTick();
int recommendedSpeed = perfMonitor.getRecommendedSpeed(configSpeed);
int actualSpeed = Math.min(configSpeed, recommendedSpeed);
batchQueue.setRateLimit(actualSpeed);
```

---

## 시나리오

### 시나리오 1: 정상 작동
```bash
/bp sys fast 2000
/bp gen sphere stone 50

# TPS: 19.5, 메모리 65%
# 실제 속도: 2000
# 완료 메시지 출력
```

### 시나리오 2: 성능 경고
```bash
/bp sys fast 3000
/bp gen sphere stone 100

# TPS: 17.2, 메모리 88%
# §ePerformance issue detected! Speed reduced: 3000 -> 2100
# §eTPS: 17.2 | §cMemory: 88%

# 회복 후
# TPS: 19.8, 메모리 70%
# 속도 점진 증가: 2100 -> 2310 -> ...
```

### 시나리오 3: 과부하
```bash
/bp sys fast 5000
/bp gen sphere stone 150

# TPS: 12.5, 메모리 96%
# §ePerformance issue detected! Speed reduced: 5000 -> 1250
# §cTPS: 12.5 | §cMemory: 96%

# 수동 완화
/bp sys fast 500
```

---

## 설정

### 추천 설정 예시
`PerformanceMonitor.java`:
```java
// 기본값
private static final double TPS_THRESHOLD_LOW = 18.0;
private static final double TPS_THRESHOLD_HIGH = 19.5;
private static final double MEMORY_THRESHOLD = 0.85;

// 보수적(안정 우선)
private static final double TPS_THRESHOLD_LOW = 19.0;
private static final double TPS_THRESHOLD_HIGH = 19.8;
private static final double MEMORY_THRESHOLD = 0.75;

// 공격적(성능 우선)
private static final double TPS_THRESHOLD_LOW = 17.0;
private static final double TPS_THRESHOLD_HIGH = 19.0;
private static final double MEMORY_THRESHOLD = 0.90;
```

### 명령어 요약
| 명령 | 설명 |
|------|------|
| `/bp sys fast <value>` | 최대 블록 속도 설정 (자동 조절은 여전히 적용) |
| `/bp perf` | 현재 서버 성능 확인 |
| `/bp queue` | 진행 중인 작업/큐 속도 확인 |

---

## FAQ

- **속도가 계속 느립니다**  
  - 서버 성능 부족 가능. `/bp perf`로 확인하고 TPS<18이면 작업 축소, 메모리>85%면 JVM Xmx 증가.
- **자동 조절을 끄고 싶습니다**  
  - (선택) config에서 기능 토글을 추가할 수 있음. 기본 설계는 항상 보호 모드 유지.
- **권장 속도가 너무 낮습니다**  
  - `PerformanceMonitor` 임계값을 조정하거나 메모리 확보 후 재테스트.

---

## 향후 개발 항목
1. **Config 노출**: 자동 조절 ON/OFF, 임계값 커스터마이즈
2. **지표 수집**: 작업별 성능 로그/그래프
3. **예측형 모델**: 과거 수행 기록 기반 속도 추천
4. **알림 개선**: 토스트/액션바 등 시각적 경고

---

현 구조는 서버 성능 급락 시 자동으로 속도를 낮추어 크래시를 방지하고, 안정 구간에서는 빠르게 처리하도록 설계되었습니다. 필요 시 임계값을 조정해 서버 환경에 맞게 최적화하십시오.
