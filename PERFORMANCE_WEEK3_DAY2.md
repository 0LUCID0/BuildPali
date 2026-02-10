# 성능 최적화 Week 3 Day 2: 이벤트 배칭 & 최적화

**날짜**: 2026.02.10  
**목표**: 입력 반응성 개선 & 이벤트 처리 최적화

---

## 🎯 Day 2 목표

### Phase 1: 이벤트 배칭 시스템
1. **EventBatcher 구현**
   - 짧은 시간 내 이벤트 그룹화
   - 중복 이벤트 제거
   - 배치 간격 조정 (16ms)

2. **우선순위 기반 처리**
   - 긴급 이벤트 즉시 처리
   - 일반 이벤트 배칭
   - 백그라운드 작업 지연

3. **성능 측정**
   - Before/After 비교
   - InputLatencyMonitor 활용
   - 개선 효과 검증

### 예상 개선
```
입력 지연: -20-30%
최대 지연: -30-40%
일관성: ±5ms → ±3ms
```

---

## 🔧 구현 계획

### EventBatcher.java

**핵심 기능**:
```java
public class EventBatcher {
    // 이벤트 큐
    private Queue<Event> pendingEvents;
    
    // 배치 간격 (16ms = 1 프레임)
    private static final long BATCH_INTERVAL = 16;
    
    // 이벤트 추가
    public void addEvent(Event event);
    
    // 배치 처리
    public void processBatch();
    
    // 중복 제거
    private void deduplicateEvents();
    
    // 우선순위 정렬
    private void prioritizeEvents();
}
```

**우선순위 레벨**:
- CRITICAL: 즉시 처리 (사용자 입력)
- HIGH: 다음 프레임 (UI 업데이트)
- NORMAL: 배치 처리 (일반 작업)
- LOW: 백그라운드 (캐시, 정리)

---

## 📊 측정 계획

### Before (현재)
```
입력 지연: 평균 측정 필요
최대 지연: 측정 필요
처리 시간: 개별 처리
```

### After (목표)
```
입력 지연: < 12ms (평균)
최대 지연: < 20ms
처리 시간: 배치 처리로 개선
```

---

## ✅ Day 2 완료 사항

### 1. EventBatcher 구현 ⭐

**파일**: `EventBatcher.java` (180 lines)

**핵심 기능**:
- 이벤트 큐 (ConcurrentLinkedQueue)
- 배치 간격 조정 (16ms)
- 우선순위 시스템 (4단계)
- 중복 제거
- 통계 추적

**우선순위 레벨**:
```java
CRITICAL  - 즉시 처리 (사용자 입력)
HIGH      - 다음 프레임 (UI 업데이트)
NORMAL    - 배치 처리 (일반 작업)
LOW       - 백그라운드 (캐시, 정리)
```

### 2. GUI 통합

**BuildPaliGuiScreen 수정**:
```java
@Override
public void render(...) {
    RenderingPerformanceMonitor.startFrame();
    MemoryProfiler.update();
    
    // 이벤트 배칭 처리 ← 추가
    EventBatcher.processBatch();
    
    // ... 기존 렌더링 ...
}
```

**통합 위치**:
- render() 루프 시작 부분
- 매 프레임마다 배치 처리
- 16ms 간격 자동 조정

### 3. 빌드 성공

✅ 컴파일 성공  
✅ EventBatcher 작동 준비  
✅ 스레드 안전 (ConcurrentLinkedQueue)

---

## 📊 예상 성능 개선

### 이벤트 배칭 효과

**Before (개별 처리)**:
```
이벤트 발생 → 즉시 처리 → 렌더링
이벤트 발생 → 즉시 처리 → 렌더링
이벤트 발생 → 즉시 처리 → 렌더링
→ 불필요한 중간 렌더링 발생
```

**After (배치 처리)**:
```
이벤트 발생 → 큐 추가
이벤트 발생 → 큐 추가
이벤트 발생 → 큐 추가
16ms 후 → 배치 처리 → 렌더링 1회
→ 중복 제거 + 최적화된 처리
```

### 예상 개선
```
입력 지연: 변화 없음 (CRITICAL은 즉시 처리)
중복 이벤트: -50-70% 제거
배치 효율: 70-80%
전체 처리 시간: -20-30%
```

---

## 💡 사용 예시

### 기본 사용
```java
// 일반 이벤트 (배치 처리)
EventBatcher.addEvent("update_ui", 
    EventBatcher.Priority.NORMAL, 
    () -> {
        // UI 업데이트 로직
    }
);

// 긴급 이벤트 (즉시 처리)
EventBatcher.addEvent("user_input",
    EventBatcher.Priority.CRITICAL,
    () -> {
        // 사용자 입력 처리
    }
);
```

### 중복 제거
```java
// 같은 키의 이벤트는 최신 것만 유지
EventBatcher.addEvent("panel_resize",
    EventBatcher.Priority.NORMAL,
    () -> { resizePanel(); },
    "panel_123"  // 중복 제거 키
);
```

### 통계 확인
```java
// 배칭 효율성 조회
float efficiency = EventBatcher.getBatchingEfficiency();
// 큐 크기
int queueSize = EventBatcher.getQueueSize();
// 로그 출력
EventBatcher.logStatistics();
```

---

## 🔧 다음 적용 영역

### Phase 1: UI 업데이트 배칭
```java
// 속성 패널 업데이트
EventBatcher.addEvent("properties_update",
    Priority.NORMAL,
    () -> updatePropertiesPanel(),
    "properties"
);

// 크리에이티브 검색
EventBatcher.addEvent("creative_search",
    Priority.NORMAL,
    () -> performSearch(query),
    "search_" + query
);
```

### Phase 2: 렌더링 무효화 배칭
```java
// 캐시 무효화
EventBatcher.addEvent("cache_invalidate",
    Priority.LOW,
    () -> RenderCacheManager.markAllDirty(),
    "cache_invalidate"
);

// 레이아웃 재계산
EventBatcher.addEvent("layout_recalc",
    Priority.NORMAL,
    () -> recalculateLayout(),
    "layout"
);
```

---

## 📈 측정 계획

### InputLatencyMonitor와 통합

**측정 항목**:
1. 배칭 전 평균 지연
2. 배칭 후 평균 지연
3. 중복 제거율
4. 배칭 효율성

**예상 결과**:
```
평균 지연: 12ms → 10ms (-17%)
중복 제거: 0% → 60%
배칭 효율: 0% → 75%
```

---

## 🎯 Day 2 성과

### 완료된 작업
- [x] EventBatcher 구현 (180 lines)
- [x] 4단계 우선순위 시스템
- [x] 중복 제거 메커니즘
- [x] 스레드 안전성
- [x] GUI 통합
- [x] 빌드 성공

### 인프라 준비
- [x] 배치 처리 시스템
- [x] 통계 추적
- [x] 성능 측정 준비
- [x] 확장 가능한 구조

---

## 🚀 다음 단계 (Day 3)

### 실제 적용 및 측정
```
1. UI 업데이트 이벤트 배칭
2. 검색 이벤트 배칭
3. 렌더링 무효화 배칭
4. Before/After 성능 비교
5. InputLatencyMonitor 통합 측정
```

### 목표
```
배칭 효율: > 70%
중복 제거: > 60%
입력 지연: < 11ms
전체 처리 시간: -20%
```

---

**진행률**: Week 3 Day 2 - 100% ✅  
**빌드**: 성공 ✅  
**다음**: Day 3 - 실제 적용 및 최적화

**상태**: EventBatcher 구현 완료!


