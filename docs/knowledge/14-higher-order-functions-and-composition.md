# 14. 고차 함수와 함수 합성 파이프라인 (map, filter, fold, pipe)

> **"무엇을(What) 할 것인가를 선언하라. 어떻게(How) 루프를 돌지는 함수에게 위임하라."**  
> 일급 객체로서의 함수를 활용한 **고차 함수(Higher-Order Functions)**와 **함수 합성(Composition)**은 복잡한 데이터 조작 루프를 한눈에 읽히는 아름다운 데이터 파이프라인으로 탈바꿈시킵니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "명령형 루프의 오염과 임시 변수의 바다"
전통적인 명령형 `for / while` 루프로 데이터를 가공할 때 발생하는 전형적인 코드 구조:

```java
// 💣 루프 제어 변수(i, j), 플래그, 임시 컬렉션이 비즈니스 의도를 가림
List<TransformedBlock> results = new ArrayList<>();
for (int i = 0; i < blocks.size(); i++) {
    Block b = blocks.get(i);
    if (!b.isAir()) {
        if (b.y() >= 64) {
            Block replaced = b;
            if (b.type().equals("stone")) {
                replaced = b.withType("mossy_stone");
            }
            results.add(new TransformedBlock(replaced, calculateWeight(replaced)));
        }
    }
}
```

이 방식의 본질적인 한계:
1. **의도의 은폐:** 코드를 읽는 사람이 3중 중첩 if문과 인덱스 제어(`i++`)를 머릿속으로 직접 실행(Mental Interpretation)해 보아야만 목적을 파악할 수 있습니다.
2. **상태 오염 및 버그:** 루프 외부의 `results` 리스트를 계속해서 변경(Mutate)하므로, 멀티스레드 환경에서 안전하지 않습니다.
3. **재사용 불가:** "공기 블록 제외", "지상 블록 필터링", "블록 변환"이라는 개별 규칙들이 하나의 거대한 루프 몸체 안에 단단히 용접되어 있어 따로 떼어 재사용할 수 없습니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

---

### ① 고차 함수(Higher-Order Function)의 4대 핵심 연산자
고차 함수란 **"함수를 인자로 받거나, 새로운 함수를 반환하는 함수"**를 뜻합니다. 데이터 변환의 95%는 아래의 4가지 고차 함수로 귀결됩니다:

```mermaid
flowchart LR
    subgraph BigFour["데이터 변환의 4대 프리미티브"]
        Map["【map】<br/>[A] ➔ [B]<br/>1:1 형태 변환"]
        Filter["【filter】<br/>[A] ➔ [A']<br/>조건 부합 선별"]
        Fold["【fold / reduce】<br/>[A] ➔ B<br/>단일 값으로 응축"]
        FlatMap["【flatMap】<br/>[A] ➔ [B]<br/>1:N 평탄화"]
    end
```

---

### ② 함수 합성 (Function Composition)
수학에서 두 함수 $f$와 $g$를 합성하여 $(g \circ f)(x) = g(f(x))$를 만들듯, 작은 순수 함수들을 결합하여 더 큰 함수를 조립합니다.

```mermaid
flowchart LR
    Data["원본 복셀 데이터"] --> F1["filter(isSolid)"]
    F1 -->|"통과된 블록"| F2["filter(isAboveSeaLevel)"]
    F2 -->|"지상 블록"| M1["map(applyWeathering)"]
    M1 -->|"풍화된 블록"| M2["map(toRenderModel)"]
    M2 --> Output["최종 렌더 버퍼"]
```

* **`andThen` / 파이프라인:** 왼쪽에서 오른쪽으로 데이터가 흐르는 직관적인 방향 (`f.andThen(g)`).
* **부분 적용(Partial Application)과 커링(Currying):** 다항 함수에 일부 인자를 미리 고정하여, 파이프라인에 쏙 들어갈 수 있는 단항 함수(`T -> R`)로 변환합니다.

---

## 3. Before & After 코드 예시

예시: *월드 내 블록 목록을 조건별로 필터링하고 풍화(Aging) 효과를 적용한 뒤 블록 종류별 개수를 집계*

### ❌ Before: 복잡한 명령형 중첩 루프
```java
Map<String, Integer> counts = new HashMap<>();
for (Block b : rawBlocks) {
    if (!b.isAir() && b.y() >= 64) {
        Block aged = b;
        if (b.type().equals("stone") && Math.random() < 0.3) {
            aged = b.withType("mossy_cobblestone");
        }
        counts.put(aged.type(), counts.getOrDefault(aged.type(), 0) + 1);
    }
}
```

---

###  After: 작은 함수들의 합성과 선언적 파이프라인

#### 1) 재사용 가능한 작고 순수한 단위 함수(Predicate / Function)들
```java
public class BlockFunctions {
    // 순수 조건자 (Predicates)
    public static final Predicate<Block> IS_SOLID = b -> !b.isAir();
    public static final Predicate<Block> IS_SURFACE = b -> b.y() >= 64;

    // 순수 변환 함수 (Currying / Partial Application 활용)
    public static Function<Block, Block> applyWeathering(double probability, Random random) {
        return b -> {
            if ("stone".equals(b.type()) && random.nextDouble() < probability) {
                return b.withType("mossy_cobblestone");
            }
            return b;
        };
    }
}
```

#### 2) 레고 블록처럼 결합된 스트림 파이프라인
```java
// 조건자 합성 (Predicate Composition)
Predicate<Block> targetBlockFilter = BlockFunctions.IS_SOLID
    .and(BlockFunctions.IS_SURFACE);

// 변환 함수 (Function)
var weathering = BlockFunctions.applyWeathering(0.3, new Random(42));

// 선언형 파이프라인 (루프 제어 제로, 의도 100% 노출)
Map<String, Long> counts = rawBlocks.stream()
    .filter(targetBlockFilter)                      // 1. 선별 (Filter)
    .map(weathering)                                // 2. 가공 (Map)
    .collect(Collectors.groupingBy(                 // 3. 응축 (Reduce / Fold)
        Block::type, 
        Collectors.counting()
    ));
```
* **가독성:** *"단단하고 지상에 있는 블록을 골라, 풍화 변환을 거쳐, 타입별로 개수를 센다"*라는 비즈니스 요구사항이 코드에 그대로 1:1로 읽힙니다.
* **병렬화의 자유:** 데이터가 수백만 개일 경우 `.stream()`을 `.parallelStream()`으로 단 한 단어만 바꾸면 멀티코어 병렬 처리가 안전하게 즉시 작동합니다.

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 트레이드오프
1. **디버깅 중단점(Breakpoint) 설정의 어려움:**
   * 체인으로 엮여 있어서 중간 라인에 브레이크포인트를 걸기 까다로울 수 있습니다.
   * *해결책:* 개발 도중에는 `.peek(System.out::println)`을 활용하거나 IDE의 Stream Debugger 기능을 사용합니다.
2. **원시 타입(Primitive) 박싱 오버헤드:**
   * `int`, `long`, `double`을 다룰 때 일반 `Stream<Integer>`를 쓰면 불필요한 래퍼 객체 박싱/언박싱이 발생합니다.
   * *해결책:* 고성능 루프에서는 반드시 `IntStream`, `LongStream` 등 특화 스트림을 사용합니다.

### 🚫 흔한 안티패턴
* **거대하고 난해한 원라이너 집착 (Golf Coding):**
  * 20줄짜리 복잡한 람다 표현식을 단 하나의 체인에 억지로 우겨넣는 행위 (중간 단계를 명명된 함수/변수로 분리해야 함).
* **파이프라인 중간에서의 부수효과 유발:**
  * `.map()`이나 `.filter()` 내부에서 외부 DB를 찌르거나 전역 변수를 수정하는 행위 (순수성을 파괴하여 병렬 처리 시 예측 불가능한 버그 유발).

---

## 5. 관련 개념 및 실무 연결 고리

| 개념 / 기술 | 연결점 |
| :--- | :--- |
| **05번 파이프라인 패턴과의 차이** | **05번**은 애플리케이션의 '실행 흐름(트랜잭션, 인증)'을 감싸는 아키텍처이고, **14번**은 '순수 데이터 컬렉션'을 변환하는 계산 파이프라인입니다. |
| **Unix Shell 파이프 (`\|`)** | `cat blocks.txt \| grep -v air \| awk '{print $1}'`의 철학과 100% 동일한 컴퓨팅 모델입니다. |
| **모나드(Monad)의 bind** | `Optional`, `Result`, `List` 모두가 공통적으로 `map`과 `flatMap`을 제공하는 것은 이 고차 추상화에 기반합니다. |
