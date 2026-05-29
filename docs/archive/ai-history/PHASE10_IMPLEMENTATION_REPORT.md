# Phase 10: 온라인 학습 및 정책 최적화

**상태**: Phase 10 전체 3단계 완료 ✅  
**날짜**: 2026-05-26

---

## 진도

### ✅ 1단계: 실전 연결 완료
- 전략 선택 API 구현 (`AiRuntime.chooseGenerationStrategy()`)
- 성과 기록 API 구현 (`AiRuntime.recordGenerationOutcome()`)
- `/bp ai agent` 실행 경로에 통합

### ✅ 2단계: 테스트 인프라 복구 완료
- Windows 한글 경로 인코딩 문제 해결
- junit-platform-launcher 의존성 추가
- 모든 테스트 케이스 성공

### ✅ 3단계: 보상 가중치 튜닝 완료
- 동적 가중치 설정 API 구현 (`PolicyBanditOptimizer`)
- 전략 성과 조회 API 구현 (`Phase10LearningOrchestrator`)
- 플레이어 명령 인터페이스 (`/bp ai strategy <status|weights|reset>`)
- 모든 컴파일 및 테스트 검증 완료

---

## 구현 내용 (1단계)

### 1. 보상 이벤트 모델
```
ai/logic/src/main/java/dev/buildpali/ai/logic/advanced/AiOutcomeEvent.java
```
- playerId: 플레이어 식별
- strategy: 사용된 전략(baseline/cot/fewshot)
- success: 성공 여부
- latencyMs: 응답시간(ms)
- quality: 품질 점수(0-100)
- satisfaction: 사용자 만족도(0-100)
- timestamp: 기록 시간

### 2. 전략 최적화기 (Epsilon-Greedy)
```
ai/logic/src/main/java/dev/buildpali/ai/logic/advanced/PolicyBanditOptimizer.java
```
- 다중 무장 반란군(Multi-Armed Bandit) 알고리즘
- 보상 공식(가중 합):
  - 40% 성공률
  - 30% 품질
  - 20% 만족도
  - 10% 응답시간(역수)
- Epsilon-greedy 탐사-활용 밸런싱

### 3. 온라인 오케스트레이터
```
ai/logic/src/main/java/dev/buildpali/ai/logic/advanced/Phase10LearningOrchestrator.java
```
- 성과 이벤트 수집
- 최적화기 업데이트
- 최근 N개 이벤트 기반 롤링 성공률 추적

### 4. 데모 러너
```
ai/logic/src/main/java/dev/buildpali/ai/logic/advanced/Phase10DemoRunner.java
```
- 합성 데이터 기반 시뮬레이션
- 전략 성과 수렴 검증
- 학습 과정 출력

### 5. 단위 테스트 ✅
```
ai/logic/src/test/java/dev/buildpali/ai/logic/advanced/PolicyBanditOptimizerTest.java
```
- 보상 점수 검증
- 학습 수렴 검증
- 롤링 윈도우 추적 검증

---

## 2단계 완료 상세 (테스트 인프라)

**문제**: `ClassNotFoundException` (Windows 한글 경로)

**근본 원인**: 
- Gradle 데몬이 @argfile을 UTF-8로 작성
- JVM 네이티브 런처가 CP949로 읽음
- 경로 불일치로 클래스 로더 실패

**해결책**:
1. `gradle.properties`에 Gradle JVM 인코딩을 CP949로 설정
2. `build.gradle.kts`의 JavaCompile 태스크에 UTF-8 명시
3. `ai/logic/build.gradle.kts`에 junit-platform-launcher 의존성 추가

**검증**:
```
BUILD SUCCESSFUL in 20s
> Task :ai:logic:test
  PolicyBanditOptimizerTest: 3 test cases ✓
  AntiBiasBuildEvaluatorTest: 2 test cases ✓
```

---

## 실전 통합 (1단계) 상세

### AiRuntime 확장
- `chooseGenerationStrategy(playerId, prompt)` → 전략 선택
- `recordGenerationOutcome(...)` → 성과 기록

### AiService 확장
- `chatWithStrategy(config, history, prompt, context, strategyId)` → 전략 기반 호출
- 프롬프트 힌트 자동 적용 (CoT/FewShot)

### AiCommands 통합
- `/bp ai agent <prompt>` 실행 시:
  1. 플레이어별 전략 선택
  2. 전략별 프롬프트 힌트 적용
  3. LLM 호출
  4. 성과 기록 (성공/실패/품질/지연)
  5. 다음 전략 선택에 학습 결과 반영

---

## 예상 효과

1. **자동 전략 최적화**
   - 운영 중 가장 성능 좋은 생성 전략 자동 선택
   - 플레이어/상황별 맞춤 학습

2. **온라인 학습 계층**
   - 피드백/재학습 루프 위에 구체적인 온라인 학습 추가
   - 저위험 점진적 롤아웃 가능

3. **성과 추적 가능**
   - 전략별 성공률/품질/만족도 모니터링
   - 데이터 기반 튜닝

---

## 3단계 완료 상세 (보상 가중치 튜닝)

### 핵심 구현

1. **PolicyBanditOptimizer 확장**
   - 동적 가중치 설정: `setRewardWeights(double, double, double, double)`
   - 정규화: 사용자 입력 값 자동 정규화 (합=1.0)
   - 메서드: `scoreOutcomeWithWeights()`, `resetRewardWeightsToDefaults()`, `getRewardWeights()`

2. **Phase10LearningOrchestrator 확장**
   - 성과 조회 API: `getStrategyPerformanceReport()`
   - 최고 성과 전략: `getBestStrategy()`
   - 내부 클래스: `StrategyPerformance` (5개 필드 + toString())

3. **AiRuntime 확장**
   - 동기화된 성과 조회 메서드 3개
   - 동기화된 가중치 관리 메서드 3개
   - 모든 접근을 `synchronized(phase10)` 블록으로 보호

4. **AiCommands 통합**
   - 명령어: `/bp ai strategy <status|weights|reset>`
   - 핸들러 메서드: `executeStrategyStatus()`, `executeStrategyWeights()`, `executeStrategyReset()`
   - 각 핸들러에서 포맷팅된 피드백 제공

### 검증 결과
```
✅ :ai:mod-fabric-1_21_1:compileJava UP-TO-DATE
✅ :ai:logic:test BUILD SUCCESSFUL in 32s
✅ 모든 테스트 케이스 통과
```

---

## 다음 단계 (Phase 11: 고급 최적화)

- `PHASE11_KICKOFF_PLAN.md` 기반으로 운영 튜닝 루프 순차 실행
- `SRP_CODE_SEPARATION.md` 기준으로 명령 계층 추가 경량화 진행

---

## 관련 문서

- `PHASE10_README.md`: Phase 10 전체 가이드
- `PHASE10_STEP1_REAL_WORLD_INTEGRATION.md`: 1단계 상세 (전략 실전 연결)
- `PHASE10_STEP2_TESTING_INFRASTRUCTURE.md`: 2단계 상세 (테스트 인프라 복구)
- `PHASE10_STEP3_REWARD_WEIGHTS_TUNING.md`: 3단계 상세 (보상 가중치 튜닝) ⭐ NEW
- `PHASE11_KICKOFF_PLAN.md`: Phase 11 순차 실행 계획
- `SRP_CODE_SEPARATION.md`: AiCommands SRP 분리 진행 현황
- `AI_COMMANDS_SPLIT_PHASE9.md`: Phase 9 (사전 작업)
