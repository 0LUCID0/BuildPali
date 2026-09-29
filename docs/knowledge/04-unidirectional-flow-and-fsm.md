# 04. 단방향 데이터 흐름과 상태 머신 (FSM)

> **"누가 상태를 언제, 왜 바꿨는지 추적할 수 없다면 시스템은 이미 통제력을 잃은 것이다."**  
> 복잡한 UI, 비동기 파이프라인, 게임 에디터에서 상태 꼬임과 버그를 원천 차단하는 핵심 열쇠는 **단방향 데이터 흐름(UDF)**과 **유한 상태 머신(FSM)**입니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "가변 상태의 거미줄과 불린 플래그 지옥 (Boolean Flag Hell)"
규모가 커지는 시스템에서 상태를 `boolean` 변수 여러 개와 양방향 이벤트 콜백으로 관리할 때 흔히 겪는 비극:

```java
// 💣 상태 플래그가 늘어날수록 통제 불능에 빠짐 (2^5 = 32가지 조합 발생)
boolean isSelecting = false;
boolean hasFirstPoint = false;
boolean isProcessing = false;
boolean isCancelled = false;
boolean hasError = false;
```

이 방식의 치명적 결함:
1. **불가능한 상태(Impossible State)의 출현:** `isProcessing == true`인데 `hasFirstPoint == false`인 기괴한 상태가 버그나 비동기 지연으로 인해 발생할 수 있습니다.
2. **양방향 상태 오염:** 컴포넌트 A가 상태를 바꾸면 이벤트 리스너를 통해 B가 바뀌고, B의 콜백이 다시 A를 건드리는 연쇄/무한 루프가 발생합니다.
3. **재현 불가능한 타이밍 버그:** 사용자의 연타, 네트워크 지연, 비동기 스레드 작업이 겹치면 "가끔만 터지는" 유령 버그가 생깁니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

---

### ① 단방향 데이터 흐름 (Unidirectional Data Flow: UDF)
상태는 한 방향으로만 흐르는 순환 고리를 형성해야 합니다. (Elm, Redux, MVI 아키텍처의 핵심)

```mermaid
flowchart LR
    View["View / GUI / World<br/>(화면 & 환경)"]
    Action["Action / Event<br/>(명시적 의도 데이터)"]
    Reducer["State Machine / Reducer<br/>(순수 전이 함수)"]
    State["Immutable State<br/>(불변 상태 객체)"]

    View -->|"1. 이벤트 발생 (클릭/명령어)"| Action
    Action -->|"2. 상태 전이 요청"| Reducer
    Reducer -->|"3. 새로운 상태 생성"| State
    State -->|"4. 화면 및 엔진 단방향 반영"| View
```

1. **상태를 직접 수정(Mutate)할 수 없다.** 상태 변경은 반드시 **명시적 액션(Event)**을 디스패치해야만 일어납니다.
2. **새로운 상태는 순수 함수(`(OldState, Event) -> NewState`)를 통해 불변 객체로 생성된다.**
3. **뷰는 상태를 읽기만(Read-Only) 한다.**

---

### ② 유한 상태 머신 (Finite State Machine: FSM)
시스템이 가질 수 있는 상태를 유한한 개수로 명확히 정의하고, 특정 이벤트에 의해서만 허용된 다음 상태로 전이(Transition)하도록 강제합니다.

```mermaid
stateDiagram-v2
    [*] --> Idle: 초기 상태
    Idle --> SelectingFirstPos: START_SELECT
    SelectingFirstPos --> RegionSelected: SELECT_POS_2
    SelectingFirstPos --> Idle: CANCEL
    RegionSelected --> Processing: EXECUTE_BUILD
    RegionSelected --> Idle: CANCEL
    Processing --> Idle: COMPLETE / ERROR
```

* **허용되지 않은 전이(Invalid Transition)의 차단:** `Idle` 상태에서 갑자기 `EXECUTE_BUILD` 이벤트가 들어오면 에러를 내거나 무시하여 잘못된 연산 수행을 원천 차단합니다.

---

## 3. Before & After 코드 예시

예시: *영역 선택 ➔ 건축 연산 비동기 처리 파이프라인*

### ❌ Before: boolean 플래그와 if-else 떡칠 코드
```java
public class SelectionToolBad {
    private BlockPos pos1;
    private BlockPos pos2;
    private boolean isSelecting = false;
    private boolean isRunning = false;

    public void onClickBlock(BlockPos pos) {
        if (!isSelecting) {
            isSelecting = true;
            pos1 = pos;
        } else if (pos1 != null && pos2 == null) {
            pos2 = pos;
            // pos1과 pos2가 같은 월드인지, isRunning 중인지 검증 누락 위험
        }
    }

    public void onExecute() {
        // 💣 모든 상태 조합을 if문으로 방어해야 함
        if (isSelecting && pos1 != null && pos2 != null && !isRunning) {
            isRunning = true;
            runAsync();
        } else {
            // 어떤 조건이 어긋났는지 원인 파악 불가능
            throw new IllegalStateException("잘못된 상태");
        }
    }
}
```

---

###  After: Sealed Interface(합타입) 기반 FSM & UDF

#### 1) 상태(State)와 이벤트(Event)를 불변 모델로 명시
```java
// [States]: 상호 배타적인 명확한 상태 모델 (불가능한 상태 표현 불가)
public sealed interface EditorState {
    record Idle() implements EditorState {}
    record SelectingFirstPos() implements EditorState {}
    record RegionSelected(BlockPos pos1, BlockPos pos2) implements EditorState {}
    record Processing(UUID taskId, BlockPos pos1, BlockPos pos2) implements EditorState {}
}

// [Events]: 시스템에 발생할 수 있는 모든 의도
public sealed interface EditorEvent {
    record StartSelection() implements EditorEvent {}
    record PickFirstPos(BlockPos pos) implements EditorEvent {}
    record PickSecondPos(BlockPos pos) implements EditorEvent {}
    record ConfirmBuild() implements EditorEvent {}
    record BuildCompleted() implements EditorEvent {}
    record Cancel() implements EditorEvent {}
}
```

#### 2) 순수 전이 함수 (State Transition Reducer)
```java
public final class EditorStateMachine {
    // (OldState, Event) -> NewState: 100% 순수 함수, 완벽한 테스트 가능
    public static EditorState reduce(EditorState current, EditorEvent event) {
        return switch (current) {
            case EditorState.Idle idle -> switch (event) {
                case EditorEvent.StartSelection e -> new EditorState.SelectingFirstPos();
                default -> current; // 허용되지 않은 이벤트 무시
            };

            case EditorState.SelectingFirstPos s -> switch (event) {
                case EditorEvent.PickFirstPos e -> current; // 대기
                case EditorEvent.PickSecondPos e -> new EditorState.RegionSelected(first, e.pos());
                case EditorEvent.Cancel e -> new EditorState.Idle();
                default -> current;
            };

            case EditorState.RegionSelected r -> switch (event) {
                case EditorEvent.ConfirmBuild e -> new EditorState.Processing(UUID.randomUUID(), r.pos1(), r.pos2());
                case EditorEvent.Cancel e -> new EditorState.Idle();
                default -> current;
            };

            case EditorState.Processing p -> switch (event) {
                case EditorEvent.BuildCompleted e -> new EditorState.Idle();
                default -> current; // 작업 도중 중복 클릭 방지
            };
        };
    }
}
```

*단위 테스트 (외부 의존성 제로로 전이 규칙 검증):*
```java
@Test
void idleState_shouldIgnoreConfirmBuildEvent() {
    EditorState initial = new EditorState.Idle();
    EditorState next = EditorStateMachine.reduce(initial, new EditorEvent.ConfirmBuild());
    
    // Idle 상태에서 건축 실행 이벤트가 들어와도 상태가 오염되지 않고 유지됨
    assertInstanceOf(EditorState.Idle.class, next);
}
```

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 트레이드오프
1. **상태 폭발 (State Explosion):**
   * UI가 복잡해지면 상태의 개수가 기하급수적으로 늘어날 수 있습니다.
   * *해결책:* 독립적인 하위 도메인은 별도의 독립적인 하위 상태 머신으로 나누거나, 계층적 상태 머신(HSM / Statechart)을 도입합니다.
2. **보일러플레이트:**
   * 단순한 텍스트 필드 입력 하나에도 Action, Event, Reducer 클래스를 만들어야 할 수 있습니다 (지역적이고 사소한 상태는 지역 컴포넌트에 국소화하는 것이 현명함).

### 🚫 흔한 안티패턴
* **Reducer 내부에서 부수효과 실행:** Reducer 전이 함수 안에서 네트워크 패킷을 쏘거나 DB를 쓰는 행위 (반드시 순수 함수로 남겨야 함).
* **상태 복제(State Duplication):** 기존 상태로부터 계산(파생)할 수 있는 값(예: `selectedBlockCount`)을 굳이 별도의 상태 필드로 저장하여 동기화 버그를 유발하는 행위.

---

## 5. 관련 개념 및 실무 연결 고리

| 아키텍처 / 프레임워크 | 핵심 연계점 |
| :--- | :--- |
| **Java 21 Sealed Classes & Pattern Matching** | Java 21의 패턴 매칭 switch문과 `sealed` 인터페이스는 FSM 전이 테이블을 컴파일 타임에 누락 없이(Exhaustiveness) 검증하는 최고의 도구입니다. |
| **GUI 프레임워크 (React / Compose / owo-lib)** | UI 컴포넌트가 내부 가변 상태를 가지지 않고 `State`를 받아 그리는 선언형 UI(Declarative UI)와 환상적인 궁합을 자랑합니다. |
| **비동기 작업 큐 (BuildPali Core Engine)** | 대규모 월드 편집 작업의 라이프사이클(`PENDING -> RUNNING -> PAUSED -> COMMITTED/ROLLED_BACK`)을 안전하게 관리하는 근간입니다. |
