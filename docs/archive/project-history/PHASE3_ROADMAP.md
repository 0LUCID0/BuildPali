# 🎯 BuildPali AI 학습 로드맵

## 현재 상태: Phase 3 완료 (데이터 수집 도구)

### Phase 1 ✅ (완료): 기본 프롬프트 최적화
- CommandBuilder 마크다운 변환
- StyleMapper 스타일 감지
- QualityEvaluator 품질 스코어링
- 초기 성공률: ~50%

### Phase 2 ✅ (완료): 고급 분석 시스템
- PromptAnalyzer - 명령어 분석
- StyleDiffAnalyzer - 스타일 차이 감지
- ContextAdapter - 적응형 프롬프트
- 성공률 개선: 55-60%

### Phase 3 ✅ (완료): 데이터 수집 및 학습 도구 🎉
**새로 구현된 모듈:**

#### 1. BuildSampleCollector
- 건축 샘플 자동 추출
- 품질 등급 분류 (POOR → EXCELLENT)
- 구조 유형 감지 (5가지)
- 배치 검증 시스템

```java
// 샘플 추출 예시
BuildSample sample = collector.extractFromSelection(
    "selection_hash",
    "minecraft_modern",
    commandList,
    blockCounts,
    72  // 품질 점수
);
// 결과: GOOD 등급, SYMMETRICAL 구조, 신뢰도 75%
```

#### 2. AutoClassifier
- 5가지 분류 규칙으로 샘플 평가
- 신뢰도 계산 (0-1)
- 학습 권장 판단
- 샘플별 교훈 제시

```
분류 규칙:
1. High Precision (블록 8+ 종류)
2. Symmetrical Structure (대칭성)
3. High Complexity (명령어 50+)
4. High Quality (품질 등급)
5. Reusable Pattern (반복 패턴)
```

#### 3. TrainingDataExporter
- JSONL 형식 내보내기 (ML 미세조정용)
- CSV 형식 내보내기 (분석용)
- 종합 보고서 생성:
  - 데이터셋 요약
  - 학습 가능 샘플 목록
  - 검증 필요 배치
  - 시작 가이드

**컴파일 상태**: ✅ BUILD SUCCESSFUL

---

## 📊 Phase 3 성과

### 구현 내용:
- 3개 핵심 모듈 (1,200+ 줄 코드)
- 자동 분류 시스템
- 데이터 내보내기 파이프라인
- 품질 보증 시스템

### 예상 효과:
| 항목 | 현재 (Phase 2) | 목표 (Phase 3-4) | 개선율 |
|------|-------------|------------|------|
| 성공률 | 55-60% | 65-75% | +10-15% |
| 평균 품질 | 55-65 | 70-80 | +15점 |
| 스타일 특화 | 낮음 | 높음 | +40% |
| 명령어 정확도 | 기본 | 정교함 | +35% |

---

## 🚀 Phase 4 계획 (다음)

### 1단계: 데이터 수집 (1-2주)
```
목표: 100+ 샘플 수집
- 10가지 건축 스타일 × ~10개 샘플
- 각 스타일별 다양한 품질 수준 포함
- 자동 분류로 신뢰도 60% 이상만 선택
예상 최종: 60-80개 학습 데이터
```

### 2단계: 데이터 검증 및 정제 (1주)
```
품질 보증:
- False Positive 제거
- 중복 제거
- 커맨드 정규화
- 품질 재평가
결과: 깨끗한 training_data.jsonl 생성
```

### 3단계: 미세조정 학습 (1주)
```
모델: mistral-7b 또는 llama-2-13b
- Dataset: training_data.jsonl (60-80개)
- Epochs: 3-5
- Learning Rate: 2e-4
- Batch Size: 8
- Validation Split: 20%
결과: fine-tuned 모델 생성
```

### 4단계: 성능 평가 (3-5일)
```
평가 지표:
- ✅ 성공률: 기존 vs 신규 비교
- ✅ 품질 점수: 평균 평가
- ✅ 스타일 특화도: 스타일별 정확도
- ✅ 다양성: 명령어 종류 분포
- ✅ 사용자 만족도: 정성적 평가
```

### 5단계: 배포 및 모니터링 (지속)
```
배포:
- A/B 테스트 (기존 vs 신규 50:50)
- 2주 테스트 기간
- 사용자 피드백 수집
- 성능 지표 모니터링
결과: 검증된 프로덕션 모델
```

---

## 🔄 서버 통합 포인트

### 데이터 수집 엔드포인트 (API 제안)
```java
// 샘플 제출
POST /api/v1/training/samples
{
  "buildStyle": "minecraft_modern",
  "commands": ["..."],
  "blockCounts": {...},
  "metadata": {...}
}
Response: {
  "sampleId": "minecraft_modern-good-1234",
  "quality": "GOOD",
  "confidence": 0.75,
  "recommended": true
}

// 샘플 검증
POST /api/v1/training/samples/{id}/verify
{
  "approved": true,
  "notes": "좋은 예시"
}

// 학습 데이터 내보내기
GET /api/v1/training/export?format=jsonl
(returns: training_data.jsonl)

// 분류 통계
GET /api/v1/training/stats
{
  "total_samples": 75,
  "verified": 68,
  "learnable": 62,
  "quality_distribution": {...}
}
```

---

## 📁 파일 구조 (Phase 3)

```
ai/logic/src/main/java/dev/buildpali/ai/logic/
├── collection/
│   ├── BuildSampleCollector.java         (샘플 추출)
│   ├── AutoClassifier.java               (자동 분류)
│   └── TrainingDataExporter.java         (데이터 내보내기)
├── analysis/
│   ├── PromptAnalyzer.java               (기존)
│   ├── StyleDiffAnalyzer.java            (기존)
│   └── ContextAdapter.java               (기존)
├── builder/
│   ├── CommandBuilder.java               (기존)
│   ├── StyleMapper.java                  (기존)
│   └── QualityEvaluator.java             (기존)
└── [향후 Phase 4+]
    ├── FineTuner.java                    (미세조정)
    ├── PerformanceEvaluator.java         (평가)
    └── ModelDeployer.java                (배포)
```

---

## 🎓 사용 예시

### 데이터 수집 워크플로우
```java
// 1. 샘플 추출
BuildSampleCollector collector = new BuildSampleCollector();
BuildSample sample = collector.extractFromSelection(
    selectionHash, buildStyle, commands, blocks, qualityScore
);

// 2. 자동 분류
AutoClassifier classifier = new AutoClassifier();
ClassificationResult result = classifier.classify(sample);
System.out.println(result);  // 신뢰도, 교훈 출력

// 3. 검증 및 내보내기
if (result.recommendForLearning) {
    collector.verifyBatch(List.of(sample.sampleId));
    TrainingDataExporter exporter = new TrainingDataExporter(exportPath);
    exporter.exportComplete(collector.collectedSamples, classificationResults);
}
```

### 출력 예시
```
📊 분류 결과 [minecraft_modern-good-1234]:
  신뢰도: 75.0%
  학습 권장: ✅ 예
  특성: High Precision, Symmetrical Structure, High Quality
  배울점: 
    • 다양한 블록 사용으로 시각적 풍부함 달성
    • 대칭 구조는 안정적이고 전문적
    • 완성도 있는 건축 목표로 설정

📊 수집 통계:
  • 총 샘플: 75개
  • 검증됨: 68개
  • 학습 가능: 62개
  • 품질 분포:
    - EXCELLENT: 8개
    - GOOD: 34개
    - FAIR: 17개
    - POOR: 3개
```

---

## 🔗 관련 문서

- [`PHASE3_COMPLETE.md`](./PHASE3_COMPLETE.md) - 상세 기술 문서
- [`STRUCTURE.md`](./STRUCTURE.md) - 프로젝트 구조
- [`README.md`](./README.md) - 메인 가이드

---

## ⚡ 다음 체크포인트

- [ ] Phase 3 기술 검토 완료
- [ ] Phase 4 데이터 수집 시작
- [ ] 샘플 100개 달성
- [ ] 미세조정 모델 학습
- [ ] A/B 테스트 실행
- [ ] 프로덕션 배포

**예상 일정**: 2026년 6월-7월


