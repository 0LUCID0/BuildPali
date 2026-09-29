# 15. 게으른 평가(Lazy Evaluation)와 무한 스트림 처리

> **"결과가 정말로 필요해지는 그 순간까지 계산을 미뤄라.  
> 그러면 무한한 크기의 데이터도 유한한 메모리로 다룰 수 있다."**  
> 조급한 평가(Eager Evaluation)의 메모리 낭비를 극복하고, 필요한 만큼만 온디맨드(On-demand)로 당겨오는 게으른 평가는 대규모 데이터 처리와 절차적 생성(Procedural Generation)의 핵심 기술입니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "조급한 평가(Eager Evaluation)의 메모리 폭탄과 헛수고 계산"
명령형 언어의 기본 동작은 표현식을 만나는 즉시 평가하여 메모리에 적재하는 **조급한 평가(Eager Evaluation)**입니다:

```java
// 💣 1,000,000개의 블록 좌표를 메모리에 미리 다 만들고 변환함
List<BlockPos> allPositions = generate1MillionPositions(); // [1] 메모리 수십 MB 소모
List<BlockPos> surfacePositions = filterSurface(allPositions); // [2] 새로운 리스트 복사 생성
BlockPos safeSpot = surfacePositions.get(0); // [3] 정작 필요한 건 '첫 번째' 딱 하나!
```

이 방식의 치명적 결함:
1. **불필요한 낭비 (Wasted Computation):** 단 하나의 유효한 스폰 지점을 찾기 위해 나머지 999,999개의 좌표에 대해 무거운 고도 검사와 지형 판정을 미리 수행했습니다.
2. **OutOfMemoryError (OOM):** 마인크래프트 월드나 대용량 3D 스키매틱처럼 복셀 수가 수천만~수억 개에 달하는 영역은 리스트에 올리는 순간 프로세스가 뻗어버립니다.
3. **무한(Infinite)의 표현 불가:** 끝없이 뻗어나가는 절차적 노이즈 지형, 실시간 이벤트 스트림처럼 "끝이 없는 데이터"를 기존 컬렉션으로는 담을 수 없습니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

---

### ① 조급한 평가(Eager) vs 게으른 평가(Lazy)의 흐름 비교

```mermaid
flowchart TD
    subgraph Eager["❌ 조급한 평가 (수평적 처리 / 중간 리스트 누적)"]
        direction TB
        E1["전체 10,000개 생성"] -->|"전체 복사"| E2["전체 10,000개 필터링"]
        E2 -->|"전체 복사"| E3["전체 10,000개 변환"]
        E3 --> E4["결과 1개 추출"]
    end

    subgraph Lazy[" 게으른 평가 (수직적 처리 / 루프 융합)"]
        direction TB
        L_Demand["최종 소비자가 '1개 달라'고 요청 (Pull)"]
        L_Pipe["요청 시 1번 데이터만: 생성 ➔ 필터 통과? ➔ 변환 ➔ 반환"]
        L_Short["목표 달성 시 뒤쪽 9,999개는 아예 계산조차 안 함 (Short-Circuit)"]
        L_Demand --> L_Pipe --> L_Short
    end
```

---

### ② 핵심 3요소: 게으름의 마법
1. **Pull 기반 파이프라인 (On-Demand):**
   * 데이터가 앞에서 밀려오는(Push) 것이 아니라, 최종 연산자(Terminal Operation)가 *"다음 요소 하나 주세요"*라고 요청할 때 비로소 계산이 한 단계씩 일어납니다.
2. **단락 평가 (Short-Circuiting):**
   * `.limit(n)`, `.findFirst()`, `.anyMatch()`처럼 요구조건이 충족되는 즉시 전체 파이프라인 계산을 종료합니다.
3. **루프 융합 (Loop Fusion):**
   * `stream.filter(...).map(...)`은 중간 컬렉션을 전혀 만들지 않고, 단일 요소가 필터와 맵을 연속해서 관통합니다.

---

## 3. Before & After 코드 예시

예시: *월드 중심으로부터 나선형(Spiral)으로 탐색하여 첫 번째 '안전한 건축 지점' 찾기*

### ❌ Before: 후보군을 미리 리스트로 다 생성하는 방식
```java
public BlockPos findSafeSpotBad(BlockPos center, int maxRange) {
    // 💣 반경 100 블록 안의 수만 개 좌표를 메모리 리스트로 몽땅 생성
    List<BlockPos> candidates = generateSpiralPositions(center, maxRange);
    
    // 수만 번의 무거운 월드 읽기 I/O를 미리 전부 실행
    List<BlockPos> safePositions = new ArrayList<>();
    for (BlockPos pos : candidates) {
        if (world.isSolid(pos.below()) && world.isAir(pos)) {
            safePositions.add(pos);
        }
    }
    
    return safePositions.isEmpty() ? null : safePositions.get(0);
}
```

---

###  After: 무한 스트림(Infinite Stream)과 게으른 단락 평가

#### 1) 무한 스트림 생성 (메모리 제로)
```java
public class SpiralSearcher {

    // [무한 스트림]: 데이터가 메모리에 있는 게 아니라 "다음 좌표를 계산하는 규칙"만 존재
    public static Stream<BlockPos> generateSpiralStream(BlockPos center) {
        return Stream.iterate(
            new SearchState(center.getX(), center.getZ(), 0, Direction.EAST, 1),
            SearchState::next
        ).map(state -> new BlockPos(state.x, center.getY(), state.z));
    }

    private record SearchState(int x, int z, int step, Direction dir, int legLength) {
        SearchState next() {
            // 수학적 규칙에 따라 다음 나선형 좌표를 1개씩 계산 (메모리 낭비 제로)
            int nx = x + dir.getStepX();
            int nz = z + dir.getStepZ();
            if (step + 1 >= legLength) {
                return new SearchState(nx, nz, 0, dir.turnRight(), dir.isVertical() ? legLength + 1 : legLength);
            }
            return new SearchState(nx, nz, step + 1, dir, legLength);
        }
    }
}
```

#### 2) 게으른 소비 및 단락 평가 (Short-Circuit)
```java
public Optional<BlockPos> findSafeSpot(BlockPos center, int maxAttempts) {
    return SpiralSearcher.generateSpiralStream(center)
        .limit(maxAttempts)                     // [안전장치]: 최대 N개까지만 시도
        .filter(this::isSafeToBuild)            // [게으른 평가]: 조건을 만족할 때까지만 1개씩 검사
        .findFirst();                           // [단락 평가]: 1개를 찾는 즉시 탐색 루프 중단!
}

private boolean isSafeToBuild(BlockPos pos) {
    // 필요한 좌표에 대해서만 월드 블록 I/O를 딱 최소한으로만 호출
    return world.isSolid(pos.below()) && world.isAir(pos) && world.isAir(pos.above());
}
```
* **성능 이점:** 만약 중심에서 불과 3블록 떨어진 곳이 안전하다면, 단 3번의 계산만 수행하고 즉시 리턴합니다. 나머지 999,997번의 계산과 수십 MB의 메모리는 아예 소비되지 않습니다.

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 트레이드오프
1. **일회성 소비 (One-Shot Consumption):**
   * 스트림은 파이프라인을 통과하는 "흐름"이므로 한 번 최종 연산(`collect`, `findFirst`)을 거치면 재사용할 수 없습니다. (재사용 시 `IllegalStateException` 발생).
2. **평가 시점 지연으로 인한 디버깅 인지 부하:**
   * 코드가 작성된 줄에서 실행되는 것이 아니라, 수백 줄 뒤에서 최종 연산자가 호출될 때 비로소 실행되므로 에러 스택 트레이스의 발생 지점이 낯설 수 있습니다.

### 🚫 흔한 안티패턴
* **끝없는 무한 루프 트랩 (Infinite Filter Hang):**
  * `Stream.iterate(...)` 무한 스트림에 만족할 수 없는 `.filter(...)` 조건을 걸고 `.findFirst()`를 호출하면, 스레드가 100% CPU를 점유하며 영원히 멈추지 않습니다. (반드시 `.limit()` 같은 상한 안전장치 결합 필수).
* **스트림 내부에서의 가변 상태 참조:**
  * 스트림이 언제 평가될지 모르는데 외부 가변 변수를 참조하면, 실행되는 순간에는 이미 변수 값이 바뀌어 있는 기괴한 동시성 버그가 발생합니다.

---

## 5. 관련 개념 및 실무 연결 고리

| 언어 / 기술 | 게으른 평가의 구현 |
| :--- | :--- |
| **Java 21 Stream** | Java의 스트림 파이프라인 전체가 게으른 평가 기반입니다. |
| **Kotlin Sequences** | 대규모 컬렉션 연산 시 중간 리스트 생성을 막는 `asSequence()` 제공. |
| **Rust Iterator** | Rust의 모든 `Iterator`는 기본적으로 Lazy이며 `.collect()`를 부를 때만 소비됨. |
| **절차적 지형 생성 (`terrain` 모듈)** | BuildPali의 노이즈 맵과 복셀 지형 생성이 무한 월드를 다룰 수 있는 수학적 토대입니다. |
| **대용량 파일 / NBT 스트리밍** | 수 기가바이트 크기의 스키매틱 파일을 메모리에 다 올리지 않고 청크 단위로 스트리밍 파싱할 때 필수적입니다. |
