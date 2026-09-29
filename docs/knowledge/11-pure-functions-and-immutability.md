# 11. 순수 함수와 참조 투명성 (Pure Functions & Referential Transparency)

> **"수학에서의 함수처럼, 같은 입력을 넣으면 언제나 같은 출력이 나오고  
> 세상의 어떤 것도 몰래 바꾸지 않는다."**  
> 함수형 패러다임의 가장 기본적이면서도 강력한 이 원리는 복잡한 동시성 버그를 원천 차단하고, 코드를 예측 가능하게 만드는 최고의 무기입니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "숨겨진 부수효과와 시간 종속성 (Spooky Action at a Distance)"
명령형 객체지향 코드에서 가장 흔하게 마주치는 악몽은 **"인자로 넘긴 객체가 메서드 안에서 몰래 바뀌는 현상"**과 **"호출 순서에 따라 결과가 달라지는 현상"**입니다.

```java
// 💣 메서드를 호출했을 뿐인데 넘겨준 객체의 내부가 몰래 수정됨
void renderPreview(RegionSelection selection) {
    // 렌더링 준비를 위해 내부적으로 좌표를 정렬/확장해버림 (Side-effect!)
    selection.expand(1);
    selection.normalize(); 
    draw(selection);
}

// 호출자 시점
RegionSelection myRegion = new RegionSelection(posA, posB);
renderPreview(myRegion); 
// 😱 myRegion의 값이 의도치 않게 영구적으로 변형되어 이후 빌드 연산 전체가 오염됨!
```

이러한 비순수(Impure) 코드가 초래하는 재앙:
1. **시간 결합(Temporal Coupling):** A를 부른 '뒤에' B를 불러야만 정상 동작하며, 호출 순서가 꼬이면 즉시 에러가 발생합니다.
2. **동시성 붕괴(Concurrency Nightmare):** 여러 스레드가 동일한 가변 객체를 참조할 때 Race Condition과 Lock 경합이 발생합니다.
3. **인지 부하(Cognitive Load):** 함수 하나를 이해하기 위해 그 함수가 건드리는 모든 전역 변수와 외부 환경을 역추적해야 합니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

---

### ① 순수 함수(Pure Function)의 2대 필수 요건
1. **결정론적(Deterministic):** 동일한 인자를 전달하면 언제, 어디서, 몇 번을 호출하든 **반드시 동일한 값**을 반환합니다. (현재 시간, 전역 상태, 랜덤값, DB 상태에 의존하지 않음)
2. **부수효과 없음(Zero Side-Effects):** 함수 외부의 어떤 상태도 변경하지 않습니다. (인자 객체 변이 금지, 전역 변수 수정 금지, I/O 작업 금지)

```mermaid
flowchart TD
    subgraph Impure["❌ 비순수 함수 (Impure Function)"]
        In1["입력 (Input)"] --> F1["함수 (Hidden Logic)"]
        F1 --> Out1["출력 (Output)"]
        Global["전역/외부 상태"] <-->|"몰래 읽고 쓰기 (Side-Effect)"| F1
    end

    subgraph Pure[" 순수 함수 (Pure Function)"]
        In2["입력 (Immutable Values)"] --> F2["순수 계산 (Pure Math)"]
        F2 --> Out2["출력 (New Value)"]
    end
```

---

### ② 참조 투명성 (Referential Transparency)
* 프로그램의 동작을 바꾸지 않고도 **"함수 호출 표현식을 그 결과값으로 완전히 치환할 수 있는 성질"**을 의미합니다.
* 예: `square(4)`가 순수 함수라면, 코드 어디에서든 `square(4)`를 숫자 `16`으로 대체해도 프로그램은 100% 동일하게 동작합니다.

$$square(4) \equiv 16$$

이 성질이 부여하는 막강한 이점:
* **치환 모델(Substitution Model):** 머릿속으로 코드를 한 줄씩 추적하기가 수학 공식처럼 쉬워집니다.
* **메모이제이션(Memoization):** 계산 비용이 큰 함수를 파라미터 기반 캐시 맵(`Map<Args, Result>`)으로 손쉽게 최적화할 수 있습니다.
* **컴파일러 최적화 & 병렬화:** 순수 함수는 서로 간섭하지 않으므로 컴파일러나 런타임이 마음대로 병렬 스레드에 분산할 수 있습니다.

---

## 3. Before & After 코드 예시

예시: *바운딩 박스(BoundingBox) 영역 연산*

### ❌ Before: 내부 상태를 직접 변경(In-place Mutation)하는 가변 클래스
```java
public class MutableBoundingBox {
    private int minX, minY, minZ;
    private int maxX, maxY, maxZ;

    public void expand(int amount) {
        // 💣 자기 자신의 상태를 직접 변경 (부수효과)
        this.minX -= amount;
        this.maxX += amount;
    }

    public void offset(int dx, int dy, int dz) {
        this.minX += dx;
        this.maxX += dx;
    }
}
// 멀티스레드 환경에서 한 스레드가 expand()를 호출하는 도중
// 다른 스레드가 좌표를 읽으면 반쯤 깨진 데이터(Race Condition)를 보게 됨!
```

---

###  After: 불변 레코드와 순수 변환 함수
```java
// 모든 필드가 final이며 불변인 Java Record (Value Object)
public record BoundingBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

    // [Pure Function]: 원본을 건드리지 않고 새로운 BoundingBox 인스턴스를 반환
    public BoundingBox expand(int amount) {
        return new BoundingBox(
            this.minX - amount, this.minY - amount, this.minZ - amount,
            this.maxX + amount, this.maxY + amount, this.maxZ + amount
        );
    }

    public BoundingBox offset(int dx, int dy, int dz) {
        return new BoundingBox(
            this.minX + dx, this.minY + dy, this.minZ + dz,
            this.maxX + dx, this.maxY + dy, this.maxZ + dz
        );
    }

    // 순수 판정 함수 (동일 입력 -> 동일 출력)
    public boolean contains(int x, int y, int z) {
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }
}
```

*동시성과 캐싱의 자유:*
```java
// 아무리 많은 스레드가 동시에 box를 가져다 써도 락(Lock)이 전혀 필요 없음!
BoundingBox base = new BoundingBox(0, 0, 0, 10, 10, 10);

// 스레드 A
CompletableFuture.runAsync(() -> {
    BoundingBox expanded = base.expand(5); // base는 불변 유지
});

// 스레드 B
CompletableFuture.runAsync(() -> {
    BoundingBox shifted = base.offset(10, 0, 0); // base는 완벽히 안전
});
```

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 트레이드오프
1. **가비지 컬렉션(GC) 및 객체 할당 압박:**
   * 매 연산마다 새로운 객체를 생성하므로, 극도로 빠른 초고빈도 루프(예: 마이크로초 단위로 수천만 번 도는 복셀 래스터라이징 루프)에서는 객체 할당 오버헤드가 발생할 수 있습니다.
   * *실무 해결책:* **"내부적 가변성, 외부적 불변성(Internal Mutation, External Purity)"**
     - 함수 *내부*에서는 성능을 위해 로컬 프리미티브 배열이나 가변 버퍼를 쓰고, 함수 *외부*로는 불변 값만 반환하여 캡슐화합니다.
2. **방어적 복사 비용:**
   * 컬렉션을 다룰 때 매번 전체 복사를 수행하면 성능이 저하되므로, 불변 영속 데이터 구조(Persistent Data Structure - 변경된 노드만 새로 만들고 나머지는 포인터 공유)를 활용해야 합니다.

### 🚫 흔한 안티패턴
* **가짜 순수 함수 (Sneaky Impurity):**
  * 시그니처만 보면 순수 함수 같은데, 내부에서 숨겨진 정적(Static) 싱글톤, 로거, 혹은 로컬 캐시를 스레드 동기화 없이 마구 건드리는 행위.
* **입력 파라미터 변이 (Parameter Mutation):**
  * 인자로 전달받은 `List<T>`나 `Map<K, V>`에 `list.add(...)`를 호출하여 호출자 몰래 원본 컬렉션을 조작하는 행위.

---

## 5. 관련 개념 및 실무 연결 고리

| 개념 | 순수 함수와의 관계 |
| :--- | :--- |
| **FCIS (01편)** | Functional Core는 100% 순수 함수들로만 채워지는 공간입니다. |
| **메모이제이션 (Memoization)** | 참조 투명성이 보장되는 함수에만 캐시(`computeIfAbsent`)를 안전하게 적용할 수 있습니다. |
| **불변 불변식(Invariants)** | 생성 시점에 데이터의 유효성을 한 번 검증해 두면, 객체의 수명이 다할 때까지 상태가 오염되지 않음이 100% 보장됩니다. |
| **함수 합성 (14편)** | 순수 함수들끼리는 부수효과 간섭이 전혀 없으므로 레고 블록처럼 안전하게 합성(`f ∘ g`)할 수 있습니다. |
