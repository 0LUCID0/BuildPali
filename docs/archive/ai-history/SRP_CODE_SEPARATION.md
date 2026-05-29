# SRP에 따른 코드 분리 현황 및 계획

**날짜**: 2026-05-26
**상태**: 1차 분리 완료 + 핵심 정리 완료 (컴파일/테스트 검증 완료)

## 완료된 분리

### 핸들러별 책임 분리

| 파일 | 책임 | 라인 |
|------|------|------|
| **AiStatusHandler.java** | AI 시스템 상태 조회 | 160+ |
|├─ `/bp ai status` | 상태 표시 |  |
|├─ 모델 설정 표시 (로컬/OpenAI) |  |  |
|├─ 생성 설정 표시 (온도, 토큰) |  |  |
|├─ 지능 기능 표시 (CoT, FewShot) |  |  |
|└─ 실행 설정 표시 (자동 실행, 대기 명령어) |  |  |
| **AiStrategyHandler.java** | Phase 10 전략 성과 모니터링 | 140+ |
|├─ `/bp ai strategy status` | 전략 성과 통계 |  |
|├─ `/bp ai strategy weights` | 보상 함수 가중치 조회 |  |
|└─ `/bp ai strategy reset` | 가중치 초기화 |  |
| **AiAnalysisHandler.java** | 나무/구조 분석 | 300+ |
|├─ `/bp ai analyzeTree` | 나무 분석 실행 |  |
|├─ `getSelectionInfo()` | 선택 영역 정보 조회 |  |
|├─ `analyzeSelectionBlocks()` | 블록 구성 분석 |  |
|├─ `analyzeSymmetry()` | 대칭성 분석 |  |
|└─ `analyzePattern()` | 패턴 인식 |  |
| **AiAgentHandler.java** | 에이전트/채팅 명령 | 200+ |
| **AiConfigHandler.java** | 설정 명령 | 400+ |
| **AiHistoryHandler.java** | 히스토리 명령 | 200+ |
| **AiPlanHandler.java** | 플랜 명령 (Phase 9) | 700 |

### 현황

- **원본 AiCommands.java**: 2004 라인
- **분리 후**: 249 라인
- **분리량**: 1755 라인
- **적용 대상**: 상태, 전략, 분석 + 히스토리/설정/에이전트 명령 라우팅 + 레거시 실행 메서드/구조 분석 중복 제거
- **검증**: `:ai:mod-fabric-1_21_1:compileJava`, `:ai:logic:test` 성공

## 여전히 AiCommands.java에 남아있는 책임

### 1. 명령 등록 (register 메서드)
- 모든 `/bp ai` 서브커맨드 등록
- 인자 처리 및 라우팅

### 2. 구조/컨텍스트 보조 로직
- `StructureInfo`, `analyzeStructure()`, `determineBuildingType()` 등은 `AiStructureSupport`로 분리 완료
- `AiCommands`는 해당 로직을 더 이상 보유하지 않음

### 3. 공용 진입점 유틸
- `sendJoinGuide()`
- `getSelectionInfo()` 위임


## 분리 도구 메서드들 (Public API)

```java
// AiAnalysisHandler
public static int executeAnalyzeTree(...)      // 나무 분석 명령
public static String getSelectionInfo(...)      // 선택 영역 조회 (공개 유틸리티)

// AiStatusHandler
public static int executeStatus(...)           // 상태 명령

// AiStrategyHandler
public static int executeStrategyStatus(...)   // 전략 성과
public static int executeStrategyWeights(...)  // 가중치 조회
public static int executeStrategyReset(...)    // 가중치 초기화
```

## SRP 적용 원칙

1. **한 클래스 = 한 책임**
   - 각 핸들러는 특정 명령 카테고리만 담당
   - 상태/전략/분석 등을 혼합하지 않음

2. **책임 경계**
   - AiCommands: 명령 등록 및 라우팅만 담당
   - 각 핸들러: 실제 로직 구현

3. **테스트 가능성**
   - 각 핸들러를 독립적으로 테스트 가능
   - 명령 흐름의 직관적 이해

4. **유지보수성**
   - 특정 기능 수정 시 해당 핸들러만 수정
   - 파일 크기 감소로 코드 복잡도 감소

## 다음 작업

### Phase 1: 분리된 핸들러 검증
- [x] AiStatusHandler 컴파일 검증
- [x] AiStrategyHandler 컴파일 검증
- [x] AiAnalysisHandler 컴파일 검증

### Phase 2: AiCommands.java 정리
- [x] 남은 분석 메서드 제거
- [x] 컴파일 오류 해결
- [x] 명령 라우팅 위임 완료 (`agent/chat/approve`, `history`, `config`)
- [x] 레거시 중복 구현 제거 (미사용 execute* 메서드)
- [x] 구조 분석 중복 로직 제거 (`AiStructureSupport` 사용)

### Phase 3: 추가 핸들러 분리 (향후)
- [x] 구조 분석 보조 로직 → `AiStructureSupport` 신설
- [ ] `sendJoinGuide`/초기화 로직 경량화

## 코드 분리 영향도

| 관심사 | 파일 | 구조 | 테스트 용이성 |
|-------|------|------|-------------|
| **명령 라우팅** | AiCommands.java | register() 메서드 | 낮음 (복합 로직) |
| **상태 표시** | AiStatusHandler.java | 단순 조회/포맷팅 | 높음 |
| **전략 모니터링** | AiStrategyHandler.java | 성과 통계 조회 | 높음 |
| **구조 분석** | AiAnalysisHandler.java | 복합 분석 로직 | 중간 |
| **설정** | AiConfigHandler.java | 설정 변경/조회 | 높음 |
| **히스토리** | AiHistoryHandler.java | 명령어 히스토리 관리 | 높음 |

## 성과 (예상)

- **가독성**: 파일당 평균 200-400 라인→ 매우 명확
- **테스트**: 각 핸들러를 독립적으로 테스트 가능
- **유지보수**: 기능별 수정이 격리됨
- **확장성**: 새로운 명령 추가 시 핸들러만 생성

---

**작성자**: GitHub Copilot  
**점검일**: 2026-05-26  
**다음 검토**: 컴파일 완료 후
