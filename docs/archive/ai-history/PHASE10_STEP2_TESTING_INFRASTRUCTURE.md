# Phase 10 Step 2: 테스트 인프라 복구 완료

## 목표
JUnit 5 평문 테스트 실행 인프라를 복구하여 Phase 10 컴포넌트(온라인 학습/정책 최적화)의 단위 테스트를 정상 실행합니다.

## 근본 원인 분석

### 문제
```
ClassNotFoundException: dev.buildpali.ai.logic.advanced.PolicyBanditOptimizerTest
```

### 근본 원인
Windows 환경에서 한글 경로(`C:\Users\kjm28\아무거나\...`)를 사용할 때:
1. Gradle 데몬(Java)이 `@argfile`을 **UTF-8**로 작성
2. Windows JVM 네이티브 런처(JLI)가 시스템 코드 페이지(**CP949** = MS949)로 읽음
3. 경로 문자가 깨져서 테스트 클래스 로더가 클래스를 찾지 못함

### 추가 원인
- **Gradle 8.3+에서는 `junit-platform-launcher` 필수**: Gradle Test Executor가 JUnit Platform 테스트를 발견하기 위해 필요

## 해결책

### 1. Gradle 인코딩 설정 수정
**파일**: `gradle.properties`

```ini
# Before
org.gradle.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=512m

# After (Windows CP949 기본으로 설정)
org.gradle.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=512m -Dfile.encoding=x-windows-949 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8
```

**이유**: 
- `-Dfile.encoding=x-windows-949`: 데몬이 파일 경로를 CP949로 처리 → @argfile도 CP949로 작성
- JVM 네이티브 런처가 @argfile을 CP949로 읽음 → 경로 일치

### 2. JavaCompile 태스크 UTF-8 명시
**파일**: `build.gradle.kts`

```kotlin
tasks.withType(JavaCompile::class.java).configureEach {
    options.encoding = "UTF-8"   // Always compile in UTF-8
    options.compilerArgs.addAll(listOf("-Xlint:all"))
}
```

**이유**: 소스 코드는 항상 UTF-8이므로, 컴파일러가 UTF-8로 읽도록 명시

### 3. junit-platform-launcher 의존성 추가
**파일**: `ai/logic/build.gradle.kts`

```kotlin
dependencies {
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.10.0")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.0")
    // Required by Gradle 8.3+ for JUnit Platform test execution
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.0")
}
```

## 검증

### 테스트 성공
```bash
.\gradlew.bat :ai:logic:test --rerun-tasks

> Task :ai:logic:test
BUILD SUCCESSFUL in 20s
```

### 테스트 결과
- **PolicyBanditOptimizerTest**: 3개 test case 통과
  - `scoreOutcome_shouldRewardHighQualitySuccessfulLowLatencyEvent` ✓
  - `optimizer_shouldLearnBetterStrategyFromOutcomes` ✓
  - `orchestrator_shouldCapRecentEventsWindow` ✓
- **AntiBiasBuildEvaluatorTest**: 2개 test case 통과
- **ResourcePackColorVarianceDetectorTest**: 테스트 케이스 존재

## 변경 파일 목록

| 파일 | 수정 내용 |
|-----|---------|
| `gradle.properties` | Gradle JVM 인코딩을 CP949로 변경 |
| `build.gradle.kts` (루트) | JavaCompile 인코딩 UTF-8 명시 |
| `ai/logic/build.gradle.kts` | junit-platform-launcher 의존성 추가 |

## 다음 단계 (3단계: 보상 가중치 튜닝)

1. **운영 지표 기반 성과 기록**
   - 실제 게임 플레이에서 전략 선택 및 결과 기록
   - `AiRuntime.recordGenerationOutcome()` 데이터 수집

2. **보상 함수 재튜닝**
   - 성공률, 품질, 만족도, 지연시간의 가중치 최적화
   - 운영 데이터에 기반한 epsilon-greedy 파라미터 조정

3. **성과 대시보드 개발**
   - `/bp ai strategy status` 명령으로 전략 성과 조회
   - 실시간 승률 모니터링

## 관련 문서
- `PHASE10_README.md`: Phase 10 전체 개요
- `PHASE10_IMPLEMENTATION_REPORT.md`: 1단계(실전 연결) 완료 보고서
- `AI_COMMANDS_SPLIT_PHASE9.md`: Phase 9 완료 (사전 작업)

