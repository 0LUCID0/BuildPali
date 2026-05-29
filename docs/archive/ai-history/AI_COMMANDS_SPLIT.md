# AiCommands.java 분할 마이그레이션 (Phase 5)

> 최종 갱신: 2026-04-18 (Phase B 8차)

## 진행 정책
- ✅ **`build.gradle.kts` 활성화** 후 모든 단계마다 `:ai:mod-fabric-1_21_1:compileJava` 통과 검증.
- 추출 → 원본 자리에 thin delegate 보존 → 컴파일 검증 → 다음 단계.
  (외부 호출 사이트는 그대로 두고, 내부적으로만 위임 — 회귀 위험 최소화.)

## 패키지 레이아웃 (현 상태)
```
command/
├── AiCommands.java                    # 라우터 + 잔여 핸들러 (현재 1,406줄)
├── ModuleCommands.java                # ✅ 모듈/파이프라인/프롬프트 명령
├── support/
│   ├── AiTextSupport.java             # ✅ 시간/지면/진행 메시지 (3개)
│   ├── AiContextSupport.java          # ✅ locale/chat (3) + offset (2) + initialAnchorStrings
│   │                                       + 앵커 결정 5개
│   │                                       + buildContext + getPlayerSelection (신규)
│   ├── AiCommandRunner.java           # ✅ 명령 시퀀스 실행 파이프라인 (7개) + PlayerWorkQueue
│   ├── AiStructureSupport.java        # ✅ StructureInfo + analyzeStructure + isNaturalBlock
│   │                                       + estimateWallThickness + determineBuildingType
│   │                                       + getSelectionInfo + analyzeSelectionBlocks
│   │                                       + analyzeSymmetry + analyzePattern (총 9개)
│   ├── LocalModelCache.java           # ✅ Ollama 모델 캐시 + Brigadier suggestions
│   └── AiPromptSupport.java           # ✅ Plan 파서/빌더 6종 + 대형 텍스트블록 2종 (verbatim)
└── handlers/
    ├── AiAgentHandler.java            # ✅ 6개: status / approve / chat / agent / select / agentWithPrompt
    ├── AiConfigHandler.java           # ✅ 14개 config 메서드
    ├── AiHistoryHandler.java          # ✅ 6개 history 메서드
    └── AiPlanHandler.java             # ⏳ 스켈레톤 (executePlan* 9개 — 의존성 큼)
```

## 실제 적용 결과 (집계)

| 항목 | 단계 | 비고 |
|------|------|------|
| `support/AiTextSupport.java` | ✅ | `getTimeOfDayDescription` / `getProgressMessage` / `findGroundLevel` |
| `support/AiContextSupport.java` | ✅ | locale/chat (3) + offset (2) + initialAnchorStrings + 앵커 (5) + **buildContext + getPlayerSelection** |
| `support/AiCommandRunner.java` | ✅ | 명령 실행 파이프라인 7개 + PlayerWorkQueue 인터페이스 |
| `support/AiStructureSupport.java` | ✅ **신규** | 9개 메서드 + StructureInfo 컨테이너 |
| `support/LocalModelCache.java` | ✅ | `cachedLocalModels` 필드 + 4개 메서드 |
| `support/AiPromptSupport.java` | ✅ | 8개: parser/builder + 대형 텍스트블록 verbatim |
| `handlers/AiConfigHandler.java` | ✅ | 14개 config 메서드 일괄 |
| `handlers/AiHistoryHandler.java` | ✅ | 6개 history 메서드 일괄 |
| `handlers/AiAgentHandler.java` | ✅ | 6개: status / approve / chat / agent / select / agentWithPrompt |
| `handlers/AiPlanHandler.java` | ⏳ | 스켈레톤 (의존성 큼) |

### 라인 수 변화
| 단계 | AiCommands.java | 감소율 |
|------|-----------------|--------|
| 추출 전 | 3,550줄 | — |
| 4차 후 | ~3,160줄 | -11% |
| 5차 후 | ~2,860줄 | -19% |
| 6차 후 | ~2,650줄 | -25% |
| 7차 후 | ~1,990줄 | -44% |
| **8차 후 (현재)** | **1,406줄** | **-60%** |

## 잔존 항목 (아직 AiCommands에)
1. **`executePlan*` 그룹** (9개, ~700줄): `PlanState` 다단계 모드
2. **Brigadier `register()` 람다 트리** (~400줄): 그대로 유지 (라우팅 단일 진입점)
3. **`extractGoalFromPrompt` / `executePlanLargeDirectly`**: AiPlanHandler가 흡수 예정
4. **`executeAnalyzeTree`** (~50줄): 단일 명령 — handlers/로 이전 가능
5. **30+ thin delegate**: 외부 호출 호환용 (최종 단계에서 일괄 제거 예정)

## 다음 권장 단계
1. **`AiPlanHandler` 본체 이전**: `executePlan*` 9개 + `extractGoalFromPrompt` + `executePlanLargeDirectly` (가장 큰 잔존 블록)
2. `executeAnalyzeTree` → `AiAgentHandler.analyzeTree` 또는 별도 핸들러
3. 모든 thin delegate 제거 + register() 람다 직접 호출로 교체
4. **최종 목표**: AiCommands.java < 500줄 (Brigadier 등록만)

## 빌드 검증 (clean rebuild)
- `./gradlew :ai:logic:build :ai:mod-fabric-1_21_1:compileJava --rerun-tasks`
  → **9 actionable tasks: 9 executed — BUILD SUCCESSFUL** ✅
- 신규 에러/경고 0건 (기존 deprecation/text-block 경고만 잔존)

## 8차 작업 요약 (이번 차수)
1. **`AiStructureSupport.java` 신규 작성** (~412줄):
   - `StructureInfo` 컨테이너 (public 필드 → 외부 접근 가능)
   - `analyzeStructure` (구조물 스캔)
   - `isNaturalBlock` (자연 블록 판별 — 60+ 키워드)
   - `estimateWallThickness` / `determineBuildingType`
   - `getSelectionInfo` (Core 모듈 reflection 어댑터)
   - `analyzeSelectionBlocks` (샘플링 + MaterialClassifier/SymmetryAnalysis/PatternRecognition 통합)
   - `analyzeSymmetry` / `analyzePattern` (logic 모듈 어댑터)
2. **`AiContextSupport` 확장**:
   - `buildContext` (~170줄) 본문 이전 — LLM 프롬프트용 월드 상태 요약
   - `getPlayerSelection` stub 이전
3. AiCommands에는 모두 thin delegate만 잔존 → register() 람다 호환성 100% 유지
4. **최초로 AiCommands < 1,500줄 달성** (3,550 → 1,406, 60% 감소)

