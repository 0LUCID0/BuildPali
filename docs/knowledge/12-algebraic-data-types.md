# 12. 대수적 데이터 타입 (ADT)과 불가능한 상태 방지

> **"Make Impossible States Impossible (불가능한 상태를 타입 시스템으로 표현 불가능하게 만들어라)."**  
> — Richard Feldman  
> 대수적 데이터 타입(Algebraic Data Types: ADT)은 런타임에 수많은 `if (x != null)` 방어 코드를 짜는 대신, **컴파일러가 버그를 사전에 완전히 차단**하도록 만드는 가장 우아한 도구입니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "모든 필드가 Nullable인 프랑켄슈타인 객체"
명령형 언어에서 다양한 케이스를 다루기 위해 단 하나의 클래스에 모든 필드를 몰아넣는 설계를 자주 마주칩니다:

```java
// 💣 모든 상태의 필드를 한 바구니에 다 때려박은 안티패턴
public class EditResult {
    private boolean success;
    private List<BlockPlacement> blocks; // 성공 시에만 필요
    private String errorMessage;         // 실패 시에만 필요
    private int errorCode;              // 실패 시에만 필요
    private long executionTime;
}
```

이런 설계가 초래하는 치명적 맹점:
1. **불가능한 상태(Impossible State)의 발생:**
   * `success == true`인데 `errorMessage`가 들어있거나, `success == false`인데 `blocks`가 들어있는 기괴한 상황을 컴파일러가 막지 못합니다.
   * 둘 다 `null`이어서 아무 데이터도 없는 상태가 런타임에 터집니다 (NPE 유발).
2. **방어 코드의 증식:** 코드를 읽거나 작성하는 모든 개발자가 "이 필드가 지금 유효한가?"를 일일이 if문으로 확인해야 합니다.
3. **도메인 의미의 불투명성:** 필드 목록만 봐서는 어떤 필드들이 한 세트로 묶여서 동작하는지 알 수 없습니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

왜 이름이 **대수적(Algebraic)** 데이터 타입일까요?  
타입이 가질 수 있는 **유효한 값의 총 개수(경우의 수)**를 대수학의 **곱셈(AND)**과 **덧셈(OR)**으로 계산하기 때문입니다.

---

### ① 곱타입 (Product Type: AND 결합)
* 둘 이상의 타입이 **동시에 모두 존재**해야 하는 구조입니다. (Record, Class, Tuple, Struct)
* 경우의 수: 각 필드가 가질 수 있는 경우의 수의 **곱($A \times B$)**
* 예: `record Point(boolean x, boolean y)` ➔ 경우의 수는 $2 \times 2 = 4$개

---

### ② 합타입 (Sum Type / Discriminated Union: OR 결합)
* 여러 타입 중 **정확히 하나만 선택**되는 상호 배타적 구조입니다. (`sealed interface`, Rust `enum`, TS `Union`)
* 경우의 수: 각 케이스가 가질 수 있는 경우의 수의 **합($A + B$)**
* 예: `sealed interface Status { record Success(); record Failure(); }` ➔ 경우의 수는 $1 + 1 = 2$개

```mermaid
flowchart TD
    subgraph ProductBad["❌ 곱타입 오용 (모든 필드 AND)"]
        direction TB
        B1["EditResult<br/>success(2) × blocks(N) × error(N) = 경우의 수 폭발<br/>(대부분 유효하지 않은 버그 상태)"]
    end

    subgraph SumGood[" 합타입 적용 (정확한 케이스 OR)"]
        direction TB
        S["EditResult (Sum Type)"]
        S1["Success(blocks)"]
        S2["Failure(code, message)"]
        S -->|"OR (+)"| S1
        S -->|"OR (+)"| S2
    end
```

> 🎯 **핵심:**  
> 곱타입(Record)과 합타입(Sealed Interface)을 조합하면, **"유효한 상태의 경우의 수"와 "타입 시스템이 허용하는 경우의 수"를 정확히 1:1로 일치**시킬 수 있습니다.

---

## 3. Before & After 코드 예시

예시: *브러시 도구 설정 모델링 (구형 브러시, 원통 브러시, 침식 브러시 등)*

### ❌ Before: 단일 거대 클래스에 옵션을 때려박은 구조
```java
public class BrushConfig {
    public enum Type { SPHERE, CYLINDER, ERODE }
    
    private Type type;
    private int radius;
    private int height;      // CYLINDER일 때만 유효함!
    private double erosionRate; // ERODE일 때만 유효함!

    // 구형 브러시를 쓰는데 누군가 height나 erosionRate를 세팅하거나 읽으면 버그 발생
}
```

---

###  After: Java 21 Sealed Interface (ADT)와 패턴 매칭

#### 1) ADT 모델 정의 (불가능한 조합 원천 봉쇄)
```java
public sealed interface BrushConfig {
    // 1. 구형 브러시는 오직 반지름(radius)만 가짐
    record Sphere(int radius) implements BrushConfig {
        public Sphere {
            if (radius <= 0) throw new IllegalArgumentException("반지름은 0보다 커야 합니다.");
        }
    }

    // 2. 원통 브러시는 반지름과 높이(height)를 가짐
    record Cylinder(int radius, int height) implements BrushConfig {}

    // 3. 침식 브러시는 반지름과 침식 강도(strength)를 가짐
    record Erode(int radius, double strength) implements BrushConfig {}
}
```
* `Sphere` 객체에는 `height`나 `strength` 필드 자체가 존재하지 않으므로, 잘못된 필드를 참조하는 버그가 컴파일 타임에 원천 차단됩니다.

#### 2) 철저한 패턴 매칭 (Exhaustive Pattern Matching)
```java
public class BrushApplier {
    public static void apply(BrushConfig config, World world, BlockPos center) {
        // 컴파일러가 모든 케이스를 검사하므로 default 절이 필요 없음!
        switch (config) {
            case BrushConfig.Sphere s -> {
                // s.radius()만 안전하게 접근 가능
                world.fillSphere(center, s.radius());
            }
            case BrushConfig.Cylinder c -> {
                // c.radius(), c.height() 접근 가능
                world.fillCylinder(center, c.radius(), c.height());
            }
            case BrushConfig.Erode e -> {
                // e.strength() 접근 가능
                world.applyErosion(center, e.radius(), e.strength());
            }
        }
    }
}
```
* **컴파일 타임 안전망:** 만약 내일 새로운 브러시인 `record HollowCube() implements BrushConfig`를 추가하면, 컴파일러가 `BrushApplier`의 switch문에서 즉시 컴파일 에러를 띄워 **"HollowCube 케이스 처리가 누락되었습니다"**라고 알려줍니다.

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 트레이드오프 (표현식 문제: Expression Problem)
* **새로운 데이터 타입 추가:** 매우 쉽습니다. (`BrushConfig`를 구현하는 새 레코드만 선언하면 됨). 단, 해당 ADT를 사용하는 모든 `switch`문을 찾아서 분기를 추가해야 합니다.
* **새로운 연산(메서드) 추가:** 기존 객체지향 다형성(상속)에 비해, 인터페이스에 새 가상 메서드를 추가하는 대신 외부 함수에서 패턴 매칭으로 처리하므로 데이터와 연산이 분리됩니다.

### 🚫 흔한 안티패턴
* **타입 태그(Type Tag) 수동 검사:**
  * 패턴 매칭 대신 `instanceof`로 캐스팅하거나, 내부에 `int typeId`를 두고 `if (typeId == 1)`로 분기하는 구시대적 방식.
* **무분별한 default 절 남발:**
  * `switch`문에 `default -> ...`를 무심코 넣어두면, 새 타입이 추가되었을 때 컴파일러가 누락 경고를 해주지 못하고 조용히 default로 넘어가 런타임 버그를 만듭니다.

---

## 5. 관련 개념 및 실무 연결 고리

| 언어 / 개념 | ADT의 구현체 |
| :--- | :--- |
| **Java 21** | `sealed interface` (합타입) + `record` (곱타입) + Pattern Matching Switch |
| **Rust** | `enum` (데이터를 담을 수 있는 강력한 합타입) + `match` |
| **Kotlin** | `sealed class` / `sealed interface` + `when` |
| **TypeScript** | `Discriminated Union` (판별 프로퍼티를 가진 유니온 타입) |
| **Result / Either (13편)** | 에러를 다루는 가장 대표적인 합타입이 바로 `Result<Success, Failure>`입니다. |
