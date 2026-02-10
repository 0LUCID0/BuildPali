# 성능 최적화 Week 3 Day 1: 입력 지연 모니터링

**날짜**: 2026.02.10  
**목표**: 입력 반응성 측정 & 분석

---

## ✅ Day 1 완료 사항

### 1. InputLatencyMonitor 구현 ⭐

**파일**: `InputLatencyMonitor.java` (166 lines)

**핵심 기능**:
```java
// 입력 기록
InputLatencyMonitor.recordInput();

// 렌더링 완료
InputLatencyMonitor.recordRender();

// 통계 조회
float avg = InputLatencyMonitor.getAverageLatency();
long min = InputLatencyMonitor.getMinLatency();
long max = InputLatencyMonitor.getMaxLatency();
boolean ok = InputLatencyMonitor.isTargetMet(); // < 16ms
```

**측정 항목**:
- Average latency (ms)
- Min latency (ms)
- Max latency (ms)
- Sample count
- Target: < 16ms (60 FPS)

**통계 기능**:
- 자동 샘플 리셋 (1000개마다)
- 주기적 캐시 클리어 (1분)
- 로그 출력
- 목표 달성 여부 확인

### 2. GUI 통합 완료

**BuildPaliGuiScreen 수정**:

#### 입력 측정 시작
```java
@Override
public boolean mouseClicked(double mouseX, double mouseY, int button) {
    InputLatencyMonitor.recordInput(); // ← 추가
    // ... 이벤트 처리
}
```

#### 렌더링 완료 기록
```java
@Override
public void render(...) {
    // ... 렌더링
    RenderingPerformanceMonitor.endFrame();
    InputLatencyMonitor.recordRender(); // ← 추가
}
```

#### UI 표시
```java
// 입력 지연 통계 (9번째 메트릭)
y += 12;
float avgLatency = InputLatencyMonitor.getAverageLatency();
sb.append("Latency: ");
appendOneDecimal(sb, avgLatency);
sb.append("ms");

// 색상 코드
int latencyColor = avgLatency < 16 ? 0xFF00FF00 :  // 녹색 (양호)
                   avgLatency < 33 ? 0xFFFFAA00 :  // 주황 (경고)
                                     0xFFFF0000;   // 빨강 (나쁨)
```

### 3. 측정 흐름

```
사용자 클릭
  ↓
mouseClicked() → InputLatencyMonitor.recordInput()
  ↓
[이벤트 처리]
  - 슬롯 클릭
  - 메뉴 선택
  - 패널 이동
  ↓
[화면 업데이트]
  - 상태 변경
  - UI 재렌더링
  ↓
render() → InputLatencyMonitor.recordRender()
  ↓
latency = renderTime - inputTime
  ↓
통계 업데이트 (평균, 최소, 최대)
```

---

## 📊 성능 모니터링 (최종)

### GUI 우측 상단 (9개 메트릭)
```
┌──────────────────────┐
│ FPS: 59.2 (Avg: 58.5)│ 1. 프레임 레이트
│ Frame: 16.7ms        │ 2. 프레임 시간
│ Draw Calls: 245      │ 3. 드로우 콜
│ Grade: A             │ 4. 성능 등급
│ Mem: 182MB (45.2%)   │ 5. 메모리 사용
│ GC: 12 (last 3245ms) │ 6. GC 상태
│ Pool: 85.3% reuse    │ 7. 풀 재사용 (Week 2)
│ Cache: 0.0% hit      │ 8. 캐시 히트 (Week 2)
│ Latency: 12.5ms      │ 9. 입력 지연 (Week 3) ⭐
└──────────────────────┘
```

**색상 코드**:
- 🟢 녹색 (< 16ms): 양호 - 1 프레임 이내
- 🟠 주황 (16-33ms): 경고 - 1-2 프레임
- 🔴 빨강 (> 33ms): 나쁨 - 2+ 프레임

---

## 🎯 목표 달성 기준

### 입력 지연 (Latency)
```
✅ 양호: < 16ms (1 프레임)
⚠️ 경고: 16-33ms (1-2 프레임)
❌ 나쁨: > 33ms (2+ 프레임)
```

### 예상 결과
```
최소: 5-8ms (이상적)
평균: 8-12ms (목표)
최대: 15-20ms (허용)
```

---

## 📈 예상 분석 결과

### 양호한 경우 (< 16ms)
```
평균: 10-12ms
- 입력 처리: ~2-3ms
- 이벤트 로직: ~3-5ms
- 렌더링: ~5-7ms
상태: ✓ 목표 달성
```

### 개선 필요한 경우 (> 16ms)
```
평균: 18-25ms
병목 지점:
- 복잡한 이벤트 처리
- 불필요한 재렌더링
- 동기 I/O
개선 방안: 이벤트 배칭, 비동기 처리
```

---

## 🔧 다음 단계 (Day 2-3)

### Phase 1: 데이터 수집
1. 실제 사용 시 측정
2. 병목 지점 식별
3. 패턴 분석

### Phase 2: 최적화
1. **이벤트 배칭**
   - 짧은 시간 내 이벤트 그룹화
   - 중복 처리 제거

2. **비동기 처리**
   - 무거운 작업 백그라운드 이동
   - UI 스레드 블로킹 방지

3. **선택적 렌더링**
   - dirty flag 활용
   - 변경된 부분만 업데이트

---

## 💡 기술 노트

### 측정 정확도

**나노초 정밀도**:
```java
long inputTime = System.nanoTime();
// ...
long renderTime = System.nanoTime();
long latencyNs = renderTime - inputTime;
long latencyMs = latencyNs / 1_000_000;
```

**샘플 관리**:
- 최대 1000개 샘플
- 초과 시 자동 리셋
- 주기적 통계 로깅

### 사용 예시

```java
// 통계 로깅
InputLatencyMonitor.logStatistics();

// 출력:
// === Input Latency Statistics ===
// Samples: 523
// Average: 11.2ms
// Min: 6ms
// Max: 18ms
// Target: < 16ms (60 FPS)
// Status: ✓ GOOD (within 1 frame)
```

---

## 📁 생성/수정된 파일

### 신규 생성 (2개)
1. **PERFORMANCE_WEEK3_START.md** - Week 3 계획
2. **InputLatencyMonitor.java** ⭐ - 입력 지연 측정

### 수정 (1개)
3. **BuildPaliGuiScreen.java** - 측정 통합 + UI 표시

---

## ✅ 빌드 상태

✅ 컴파일 성공  
✅ InputLatencyMonitor 작동  
✅ UI 통합 완료  
✅ 9개 메트릭 표시

---

## 🎉 Day 1 성과

### 완료된 작업
- [x] InputLatencyMonitor 구현
- [x] 입력 → 렌더링 측정
- [x] 통계 추적 (평균/최소/최대)
- [x] GUI UI 통합
- [x] 색상 코드 (녹/주황/빨강)
- [x] 빌드 성공

### 측정 시스템
- [x] 나노초 정밀도
- [x] 자동 샘플 관리
- [x] 목표 달성 확인 (< 16ms)
- [x] 로깅 기능

### UI 통합
- [x] 9번째 메트릭 추가
- [x] 실시간 표시
- [x] 색상 코딩
- [x] 성능 오버레이

---

## 🚀 다음 단계

**Day 2-3**: 이벤트 최적화
1. 실제 측정 데이터 수집
2. 병목 지점 식별
3. 이벤트 배칭 구현
4. 비동기 처리 도입

**목표**:
- 평균 지연: < 12ms
- 최대 지연: < 20ms
- 일관성: ±3ms

---

**진행률**: Week 3 Day 1 - 100% ✅  
**빌드**: 성공 ✅  
**다음**: Day 2 - 이벤트 배칭 & 최적화

**상태**: Week 3 Day 1 완료!

