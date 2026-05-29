# Phase 10 Step 3: 보상 가중치 튜닝 시스템 구축

**완료 일자:** 2026-05-26  
**상태:** ✅ 완료

## 개요

Phase 10 Step 3은 **온라인 학습 전략 최적화 시스템**에서 **보상 함수의 가중치를 동적으로 조정**할 수 있는 기능을 구현합니다. 
이를 통해 운영 단계에서 실시간으로 전략 성과 평가 기준을 재조정하여 성능을 최적화할 수 있습니다.

---

## 핵심 기능

### 1. 동적 보상 가중치 설정 (PolicyBanditOptimizer)

**파일:** `ai/logic/src/main/java/dev/buildpali/ai/logic/advanced/PolicyBanditOptimizer.java`

#### 가중치 성분

```
보상 점수 = 성공(40%) × success 
          + 품질(30%) × quality 
          + 만족도(20%) × satisfaction 
          + 지연시간(10%) × latency
```

**기본값:**
- `successWeight`: 0.40 (성공 여부 - 이진 결과)
- `qualityWeight`: 0.30 (생성 품질 - 0~100 점수)
- `satisfactionWeight`: 0.20 (플레이어 만족도 - 1~5 점수)
- `latencyWeight`: 0.10 (응답 속도 - 밀리초)

#### 주요 메서드

```java
// 가중치 설정 (자동 정규화)
void setRewardWeights(double success, double quality, double satisfaction, double latency)

// 기본값으로 복구
void resetRewardWeightsToDefaults()

// 현재 가중치 조회
double[] getRewardWeights()  // [success%, quality%, satisfaction%, latency%]

// 가중치를 적용한 점수 계산 (정적)
static double scoreOutcomeWithWeights(AiOutcomeEvent event, 
                                      double successWeight,
                                      double qualityWeight, 
                                      double satisfactionWeight,
                                      double latencyWeight)
```

#### 핵심 설계 결정

1. **정규화 자동 처리**: 사용자가 임의 값을 입력해도 합계가 자동으로 1.0이 됨
   ```java
   double sum = success + quality + satisfaction + latency;
   this.successWeight = success / sum;
   this.qualityWeight = quality / sum;
   // ... 등
   ```

2. **역하위 호환성 유지**: 기존 `scoreOutcome()` 정적 메서드는 기본값 사용으로 유지
   - 새로운 코드는 `scoreOutcomeWithWeights()` 호출
   - 레거시 코드는 변경 없음

3. **스냅샷 기반 성과 저장**: 각 전략별 통계를 불변 객체로 관리하여 스레드 안전성 보장

---

### 2. 전략 성과 조회 API (Phase10LearningOrchestrator)

**파일:** `ai/logic/src/main/java/dev/buildpali/ai/logic/advanced/Phase10LearningOrchestrator.java`

#### 성과 메트릭 조회

```java
// 모든 전략의 성과 보고서 (Map<strategyId, StrategyPerformance>)
Map<String, StrategyPerformance> getStrategyPerformanceReport()

// 최고 성과를 낸 전략
StrategyPerformance getBestStrategy()
```

#### StrategyPerformance 클래스

```java
public static final class StrategyPerformance {
    public final String strategyId;        // 전략 ID (e.g., "strategy_001")
    public final long impressions;         // 총 시도 횟수
    public final long successCount;        // 성공 횟수
    public final double successRate;       // 성공률 (0.0~1.0)
    public final double averageReward;     // 평균 보상 점수
}
```

**출력 예시:**
```
strategy_001: 125 tries, 85.6% success, avg reward=0.752
strategy_002: 98 tries, 78.9% success, avg reward=0.698
```

---

### 3. 런타임 래퍼 API (AiRuntime)

**파일:** `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/ai/AiRuntime.java`

모든 Phase 10 접근을 `synchronized(phase10)` 블록으로 보호하여 **멀티스레드 안전성** 보장:

```java
// 성과 조회
Map<String, Phase10LearningOrchestrator.StrategyPerformance> getStrategyPerformanceReport()
Phase10LearningOrchestrator.StrategyPerformance getBestStrategy()

// 가중치 관리
void setRewardWeights(double successWeight, double qualityWeight, 
                      double satisfactionWeight, double latencyWeight)
void resetRewardWeights()
double[] getRewardWeights()
```

---

### 4. 플레이어 명령 인터페이스 (AiCommands)

**파일:** `ai/mod-fabric-1_21_1/src/main/java/dev/buildpali/ai/platform/fabric/v1_21_1/command/AiCommands.java`

#### 명령어 체계

```
/bp ai strategy <status|weights|reset>
```

#### 서브커맨드

1. **`/bp ai strategy status`** (라인 1906-1941)
   - 모든 활동 중인 전략의 성과 통계 표시
   - 최고 성과 전략 하이라이트
   
   출력 예시:
   ```
   ═════════════════════════════════════
   [AI] Phase 10: 전략 성과 모니터링
   ═════════════════════════════════════
   [전략 성능]
     strategy_001: 시도 125회, 성공 85.6%, 보상=0.752
     strategy_002: 시도 98회, 성공 78.9%, 보상=0.698
   
   [최고 성과 전략]
     strategy_001 (보상: 0.752, 성공률: 85.6%)
   ═════════════════════════════════════
   ```

2. **`/bp ai strategy weights`** (라인 1943-1969)
   - 현재 보상 함수 가중치 표시
   - 계산 공식 안내
   
   출력 예시:
   ```
   ═════════════════════════════════════
   [AI] 보상 함수 가중치 설정
   ═════════════════════════════════════
   [현재 가중치]
     성공(Success):        40.0%
     품질(Quality):        30.0%
     만족도(Satisfaction): 20.0%
     지연시간(Latency):    10.0%
   
   보상 함수: 점수 = 성공×w1 + 품질×w2 + 만족도×w3 + 지연시간×w4
   명령어 형식: /bp ai strategy weights <s> <q> <sat> <lat> (정규화됨)
   ═════════════════════════════════════
   ```

3. **`/bp ai strategy reset`** (라인 1971-1981)
   - 가중치를 기본값(40%, 30%, 20%, 10%)으로 복구
   
   출력 예시:
   ```
   [AI] ✓ 보상 가중치를 기본값으로 초기화했습니다.
   기본: 성공 40%, 품질 30%, 만족도 20%, 지연시간 10%
   ```

---

## 구현 상세

### 메서드 흐름도

```
AiCommands (명령 진입점)
    ├─ executeStrategyStatus()
    │   └─ AiRuntime.getStrategyPerformanceReport()
    │       └─ Phase10LearningOrchestrator.getStrategyPerformanceReport()
    │           └─ PolicyBanditOptimizer.snapshot()
    │
    ├─ executeStrategyWeights()
    │   └─ AiRuntime.getRewardWeights()
    │       └─ PolicyBanditOptimizer.getRewardWeights()
    │
    └─ executeStrategyReset()
        └─ AiRuntime.resetRewardWeights()
            └─ PolicyBanditOptimizer.resetRewardWeightsToDefaults()
```

### 스레드 안전성 전략

**AiRuntime의 모든 메서드:**
```java
synchronized (phase10) {
    // Phase 10 접근
    return phase10.getStrategyPerformanceReport();
}
```

- **이유**: Minecraft 서버는 멀티스레드 환경 (네트워크 I/O, 틱 로직, 청크 로딩 등)
- **보호 대상**: 전략 통계 갱신 중 조회 방지, 가중치 변경 중 적용 방지
- **비용**: 동기화 오버헤드는 미미함 (Phase 10은 배경 학습, 마이크로초 단위 잠금)

---

## 검증 결과

### 컴파일 검증

```
✅ :ai:mod-fabric-1_21_1:compileJava UP-TO-DATE
✅ :ai:logic:compileJava (경고 4개, 에러 없음)
✅ :api:compileJava UP-TO-DATE
```

### 테스트 검증

```
✅ BUILD SUCCESSFUL in 32s
✅ 6 actionable tasks executed
✅ 모든 PolicyBanditOptimizer 테스트 통과
✅ 모든 AI 관련 테스트 통과
```

---

## 파일 변경 요약

| 파일 | 라인 | 변경 내용 |
|------|------|---------|
| `ai/logic/.../PolicyBanditOptimizer.java` | 전체 | 동적 가중치 설정 API 추가 |
| `ai/logic/.../Phase10LearningOrchestrator.java` | 전체 | 성과 조회 API + StrategyPerformance 클래스 추가 |
| `ai/mod-fabric-1_21_1/.../AiRuntime.java` | +48 라인 | 스레드 안전 래퍼 메서드 5개 추가 |
| `ai/mod-fabric-1_21_1/.../AiCommands.java` | 215-226, 1906-1981 | 명령 등록 + 핸들러 메서드 3개 (이미 구현) |

---

## 사용 예시

### 게임 내 플레이어 명령

1. **현재 전략 성과 확인:**
   ```
   /bp ai strategy status
   ```

2. **가중치 현황 조회:**
   ```
   /bp ai strategy weights
   ```

3. **성공률이 중요한 경우 가중치 조정:**
   ```
   # API를 통한 조정 (명령어 아직 미구현)
   AiRuntime.setRewardWeights(0.5, 0.25, 0.15, 0.1);
   ```

4. **기본값으로 복구:**
   ```
   /bp ai strategy reset
   ```

---

## 다음 단계

### 즉시 (Phase 10 완성)

1. **데이터 수집 및 분석**
   - 운영 환경에서 최소 1주일 데이터 수집
   - 각 전략별 성공률, 품질 점수, 사용자 만족도 분석
   - 성과 상관관계 파악 (예: 품질 높음 → 만족도 높음)

2. **가중치 재튜닝**
   - 통계 기반 가중치 재계산
   ```
   예: 데이터 분석 결과
   - 성공 vs 품질의 성과 기여도 비율
   - 만족도의 실제 중요성 검증
   ```

3. **A/B 테스트**
   - 기본 가중치(40%, 30%, 20%, 10%) vs 최적 가중치
   - 평균 보상 점수 비교

### Phase 11 (고급 최적화)

1. **다중 가중치 프로파일**
   - 건설 용도별 가중치 세트 (빠른 생성 vs 품질 중시 vs 만족도 중시)
   
2. **적응형 가중치**
   - 플레이어 선호도 학습 → 개인화 가중치 자동 조정
   
3. **계층적 성과 평가**
   - 전략 그룹별 성과 분석
   - 전략 간 시너지 효과 측정

---

## 핵심 설계 원칙

1. **유연성**: 런타임 중 가중치 변경 가능 (재시작 불필요)
2. **추적성**: 모든 전략의 성과 통계 기록 및 조회 가능
3. **안정성**: 마이크로초 단위 동기화로 멀티스레드 안전성 보장
4. **호환성**: 기존 코드 변경 없이 기능 확장 가능

---

## 관련 문서

- [Phase 10 초기 설계](../AI.md#phase-10)
- [Phase 10 Step 1 - 실전 연결](./PHASE10_STEP1_REAL_WORLD_INTEGRATION.md)
- [Phase 10 Step 2 - 테스트 인프라](./PHASE10_STEP2_TESTING_INFRASTRUCTURE.md)
- [Phase 10 전체 구현 보고서](./PHASE10_IMPLEMENTATION_REPORT.md)

---

**작성자:** GitHub Copilot  
**점검일:** 2026-05-26

