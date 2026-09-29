# 13. 에러를 값으로 다루기 (Result / Either 패턴)

> **"예외(Exception)는 보이지 않는 `goto` 문이다.  
> 예측 가능한 실패는 던지지(throw) 말고, 데이터 값(Value)으로 반환하라."**  
> Scott Wlaschin의 '철도 지향 프로그래밍(Railway Oriented Programming)'과 Rust의 핵심 철학에서 유래한 이 패턴은, 에러 처리를 고통스러운 try-catch 지옥에서 아름다운 함수형 파이프라인으로 바꾸어 줍니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "숨겨진 예외와 Try-Catch 스파게티"
기존의 예외(`throw Exception`) 기반 에러 처리 방식이 대규모 시스템에서 일으키는 치명적 문제들:

```java
// 💣 메서드 시그니처만 봐서는 무슨 에러가 터질지 알 수 없음 (Hidden Flow)
Schematic loadSchematic(Path path) {
    if (!Files.exists(path)) throw new NoSuchFileException(...);
    byte[] bytes = Files.readAllBytes(path); // IOException
    CompoundTag nbt = NbtIo.readCompressed(bytes); // ZipException
    return parseBlocks(nbt); // CorruptedNbtException
}
```

1. **함수 시그니처의 거짓말:** `loadSchematic(Path)`은 `Schematic`을 반환한다고 약속하지만, 실제로는 예외를 던져 프로그램 제어 흐름을 공중으로 날려버릴 수 있습니다.
2. **함수형 파이프라인과의 충돌:** Java Stream, CompletableFuture, 람다 표현식 내부에서는 Checked Exception을 던질 수 없어 코드가 지저분한 try-catch 래퍼로 도배됩니다.
3. **스택 트레이스 생성 비용:** Java에서 `Throwable` 인스턴스를 생성할 때 호출 스택 전체를 캡처하므로, 빈번한 비즈니스 유효성 검사에서 예외를 던지면 막대한 CPU/메모리 성능 저하가 발생합니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

### 🚂 철도 지향 프로그래밍 (Railway Oriented Programming)
에러를 시스템 중단이 아닌 **"두 갈래 철로(Two-track Railway)"**를 달리는 열차로 모델링합니다.

```mermaid
flowchart LR
    Start["입력 데이터"] --> Step1{"1단계: 파일 열기"}
    
    Step1 -->|성공 (Green)| Step2{"2단계: NBT 파싱"}
    Step1 -->|실패 (Red)| FailOut["최종 실패 (Failure)"]

    Step2 -->|성공 (Green)| Step3{"3단계: 버전 검증"}
    Step2 -->|실패 (Red)| FailOut

    Step3 -->|성공 (Green)| SuccessOut["최종 성공 (Success)"]
    Step3 -->|실패 (Red)| FailOut
```

* **초록 선로 (Success / Right):** 연산이 성공하면 다음 함수형 단계로 데이터가 부드럽게 흘러갑니다.
* **빨간 선로 (Failure / Left):** 도중에 한 번이라도 실패하면, 이후의 비즈니스 연산들은 자동으로 건너뛰고(Bypass) 최종 실패 결과로 직행합니다.

### 🧩 `Result<T, E>`의 핵심 메서드
* **`map(T -> U)`:** 성공했을 때만 값을 변환하고, 실패면 실패 상태를 그대로 유지.
* **`flatMap(T -> Result<U, E>)`:** 성공 시 다음 Result 연산과 철로를 연결(모나드 합성).
* **`recover(E -> T)`:** 실패했을 때 대체값을 제공하여 다시 성공 선로로 복구.

---

## 3. Before & After 코드 예시

예시: *스키매틱(구조체) 파일 로딩 및 유효성 검증 파이프라인*

### ❌ Before: 중첩된 Try-Catch와 예외 폭탄
```java
public Schematic loadAndPrepare(Path path) {
    try {
        byte[] bytes = Files.readAllBytes(path);
        try {
            CompoundTag nbt = NbtIo.read(bytes);
            if (!nbt.contains("Version")) {
                throw new InvalidFormatException("버전 태그가 누락되었습니다.");
            }
            return convertToSchematic(nbt);
        } catch (IOException e) {
            logger.error("NBT 파싱 실패", e);
            throw new SchematicLoadException("손상된 파일", e);
        }
    } catch (IOException e) {
        logger.error("파일 읽기 실패", e);
        throw new SchematicLoadException("파일 접근 불가", e);
    }
}
```

---

###  After: 경량 `Result` 합타입과 체이닝

#### 1) 모던 Java 21 기반 경량 Result 타입 정의
```java
public sealed interface Result<T, E> {
    record Success<T, E>(T value) implements Result<T, E> {}
    record Failure<T, E>(E error) implements Result<T, E> {}

    static <T, E> Result<T, E> ok(T value) { return new Success<>(value); }
    static <T, E> Result<T, E> err(E error) { return new Failure<>(error); }

    default boolean isSuccess() { return this instanceof Success; }

    // 성공 시 값 변환
    default <U> Result<U, E> map(Function<T, U> mapper) {
        return switch (this) {
            case Success<T, E> s -> Result.ok(mapper.apply(s.value()));
            case Failure<T, E> f -> Result.err(f.error());
        };
    }

    // 성공 시 다음 Result 연산 연결 (철로 잇기)
    default <U> Result<U, E> flatMap(Function<T, Result<U, E>> mapper) {
        return switch (this) {
            case Success<T, E> s -> mapper.apply(s.value());
            case Failure<T, E> f -> Result.err(f.error());
        };
    }
}
```

#### 2) 도메인 에러(명확한 합타입) 정의
```java
public sealed interface SchematicError {
    record FileNotFound(Path path) implements SchematicError {}
    record CorruptedData(String reason) implements SchematicError {}
    record IncompatibleVersion(int version) implements SchematicError {}
}
```

#### 3) 선언적이고 안전한 파이프라인 작성
```java
public class SchematicLoader {

    public static Result<Schematic, SchematicError> load(Path path) {
        return readFile(path)                   // Result<byte[], SchematicError>
            .flatMap(SchematicLoader::parseNbt) // Result<CompoundTag, SchematicError>
            .flatMap(SchematicLoader::validate) // Result<CompoundTag, SchematicError>
            .map(SchematicLoader::toSchematic); // Result<Schematic, SchematicError>
    }

    // 각 단계는 순수하게 자기 할 일만 하고 Result를 반환
    private static Result<byte[], SchematicError> readFile(Path path) {
        try {
            return Result.ok(Files.readAllBytes(path));
        } catch (IOException e) {
            return Result.err(new SchematicError.FileNotFound(path));
        }
    }
}
```

*호출자 시점 (패턴 매칭으로 우아한 분기 처리):*
```java
Result<Schematic, SchematicError> result = SchematicLoader.load(filePath);

switch (result) {
    case Result.Success(var schematic) -> player.sendMessage("로딩 성공! 크기: " + schematic.size());
    case Result.Failure(SchematicError.FileNotFound e) -> player.sendMessage("파일이 존재하지 않습니다: " + e.path());
    case Result.Failure(SchematicError.CorruptedData e) -> player.sendMessage("파일이 손상되었습니다: " + e.reason());
    case Result.Failure(SchematicError.IncompatibleVersion e) -> player.sendMessage("지원하지 않는 버전입니다: " + e.version());
}
```

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 언제 Result를 쓰고, 언제 Exception을 쓸까?
* **Result를 써야 하는 경우 (예측 가능한 비즈니스 실패):**
  * 유효성 검사 실패, 잘못된 사용자 입력, 리소스 미발견, 네트워크 일시 오류 등 도메인 흐름상 충분히 일어날 수 있는 정상적인 실패.
* **Exception을 써야 하는 경우 (복구 불가능한 시스템 재앙):**
  * `OutOfMemoryError`, DB 드라이버 클래스 없음, 개발자의 단언(Assertion) 실패 등 프로그램이 더 이상 온전히 동작할 수 없는 치명적 버그.

### 🚫 흔한 안티패턴
* **안전장치 없는 강제 언래핑 (Unwrap Hell):**
  * `result.getValue()` 같은 강제 언래핑 메서드를 제공하여 실패 상태인데도 무턱대고 값을 꺼내려다 다시 예외를 유발하는 행위 (반드시 `map`, `flatMap`, `switch`로 처리).
* **에러 타입의 문자열화 (`Result<T, String>`):**
  * 에러를 단순 문자열로 넘기면 호출자가 에러 종류별로 분기 처리할 수 없게 됩니다. 반드시 앞서 배운 ADT(합타입) 에러 객체를 사용하세요.

---

## 5. 관련 개념 및 실무 연결 고리

| 언어 / 라이브러리 | 실무 연결점 |
| :--- | :--- |
| **Rust** | 언어 표준 수준에서 예외가 없으며, 모든 실패를 `Result<T, E>`와 `?` 연산자로 처리. |
| **Kotlin** | 표준 라이브러리의 `runCatching { ... }` 및 `Result<T>` 지원. |
| **Vavr (Java 라이브러리)** | Java에서 실무적으로 가장 많이 쓰이는 함수형 `Either<L, R>`, `Try<T>` 제공. |
| **FCIS (01편)와의 궁합** | Functional Core는 예외를 던져 껍데기(Shell)로 도망치지 않고, `Result` 데이터를 반환하여 Shell이 이를 안전하게 처리하도록 위임합니다. |
