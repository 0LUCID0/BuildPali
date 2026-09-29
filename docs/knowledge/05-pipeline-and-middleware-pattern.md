# 05. 파이프라인 & 미들웨어 패턴 (Pipeline & Middleware)

> **"핵심 비즈니스 로직에 로깅, 인증, 트랜잭션, 성능 측정이 엉겨 붙지 않게 하라.  
> 공통 관심사는 양파 껍질처럼 감싸서 유연하게 조립하라."**  
> GoF의 책임 연쇄(Chain of Responsibility) 및 데코레이터(Decorator) 패턴의 현대적 진화형인 미들웨어 파이프라인은 시스템의 확장성과 개방 폐쇄 원칙(OCP)을 극대화합니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "횡단 관심사(Cross-Cutting Concerns)의 코드 침투"
어떤 비즈니스 연산이든 실제 유용한 일(Core Logic)은 3~4줄에 불과한 경우가 많습니다. 그러나 현실의 코드는 온갖 부가 기능으로 뒤덮입니다:

```java
// 💣 핵심 작업(fillBlocks)은 단 한 줄인데, 온갖 잡무가 코드를 점령함
public void executeEdit(Player player, EditCommand cmd) {
    long startTime = System.currentTimeMillis();                    // 1. 성능 측정
    if (!permissionService.hasPermission(player, cmd.permission())) { // 2. 권한 검증
        throw new SecurityException("권한 없음");
    }
    if (cmd.volume() > MAX_LIMIT) {                                 // 3. 입력 유효성 검사
        throw new IllegalArgumentException("영역 초과");
    }
    HistorySnapshot snapshot = historyManager.captureUndo(cmd);     // 4. 언두 히스토리 백업
    try {
        blockEngine.fillBlocks(cmd.region(), cmd.block());          // ⭐ 핵심 비즈니스 로직 (단 1줄!)
    } catch (Exception e) {
        historyManager.discard(snapshot);                           // 5. 롤백 처리
        logger.error("실행 실패", e);                                // 6. 에러 로깅
        throw e;
    }
    historyManager.commit(snapshot);                                // 7. 히스토리 확정
    logger.info("완료 시간: " + (System.currentTimeMillis() - startTime) + "ms"); // 8. 로깅
}
```

이 구조의 문제점:
1. **코드 중복과 피로도:** 새로운 명령어나 도구를 만들 때마다 위 8단계 보일러플레이트를 복사-붙여넣기 해야 합니다.
2. **OCP 위반:** 새로운 공통 기능(예: Rate Limiting, 취소 토큰 확인)을 추가하려면 수십 개의 기존 메서드를 전부 수정해야 합니다.
3. **핵심 도메인의 은폐:** 정작 중요한 비즈니스 알고리즘이 부가 코드에 파묻혀 가독성이 바닥납니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

요청(Context)이 양파 껍질을 뚫고 들어가 핵심 핸들러에 도달한 뒤, 다시 껍질을 뚫고 나오며 후처리를 수행하는 형태입니다.

```mermaid
flowchart LR
    Request["요청 (Context)"] --> M1_In["[1] Timing<br/>(전처리: 시간 측정 시작)"]
    M1_In --> M2_In["[2] Auth<br/>(전처리: 권한 검증)"]
    M2_In --> M3_In["[3] History<br/>(전처리: 언두 스냅샷)"]
    M3_In --> Handler["⭐ Core Handler<br/>(순수 블록 편집 실행)"]
    Handler --> M3_Out["[3] History<br/>(후처리: 커밋/롤백)"]
    M3_Out --> M2_Out["[2] Auth<br/>(후처리: 통과)"]
    M2_Out --> M1_Out["[1] Timing<br/>(후처리: 경과 시간 로깅)"]
    M1_Out --> Response["응답 (Result)"]
```

### 핵심 인터페이스 계약: `Next` 함수 체이닝
각 미들웨어는 독립된 함수/클래스로 존재하며, `(Context, Next) -> Result` 형태의 단순한 시그니처를 가집니다:
* 자신이 처리할 전처리를 수행합니다.
* `next.handle(context)`를 호출하여 다음 미들웨어에게 바통을 넘깁니다.
* 다음 단계의 실행 결과를 받아 후처리를 수행하고 최종 결과를 반환합니다.
* 조건이 맞지 않으면 `next`를 호출하지 않고 파이프라인을 **조기 중단(Short-circuit)**할 수 있습니다.

---

## 3. Before & After 코드 예시

###  After: 함수형 미들웨어 파이프라인 구현

#### 1) 파이프라인 인터페이스 및 컨텍스트
```java
// 파이프라인을 관통하는 불변/상태 컨텍스트
public record EditContext(Player player, EditCommand command) {}

// 다음 단계를 가리키는 함수형 인터페이스
@FunctionalInterface
public interface NextHandler {
    OperationResult handle(EditContext ctx);
}

// 미들웨어 규격
@FunctionalInterface
public interface Middleware {
    OperationResult process(EditContext ctx, NextHandler next);
}
```

#### 2) 독립된 미들웨어 컴포넌트들
```java
// 1. 실행 시간 측정 미들웨어
public class TimingMiddleware implements Middleware {
    @Override
    public OperationResult process(EditContext ctx, NextHandler next) {
        long start = System.currentTimeMillis();
        OperationResult result = next.handle(ctx); // 다음 단계 호출
        long elapsed = System.currentTimeMillis() - start;
        System.out.println("[" + ctx.command().name() + "] 소요 시간: " + elapsed + "ms");
        return result;
    }
}

// 2. 권한 검증 미들웨어 (조건 미달 시 조기 차단)
public class PermissionMiddleware implements Middleware {
    @Override
    public OperationResult process(EditContext ctx, NextHandler next) {
        if (!ctx.player().hasPermission(ctx.command().permission())) {
            return OperationResult.failure("권한이 부족합니다."); // next를 부르지 않고 즉시 반환
        }
        return next.handle(ctx);
    }
}

// 3. 언두/리두 히스토리 백업 미들웨어
public class HistoryMiddleware implements Middleware {
    private final HistoryManager historyManager;

    public HistoryMiddleware(HistoryManager historyManager) {
        this.historyManager = historyManager;
    }

    @Override
    public OperationResult process(EditContext ctx, NextHandler next) {
        var snapshot = historyManager.capture(ctx);
        OperationResult result = next.handle(ctx);
        
        if (result.isSuccess()) {
            historyManager.commit(snapshot);
        } else {
            historyManager.rollback(snapshot);
        }
        return result;
    }
}
```

#### 3) 파이프라인 합성 및 실행
```java
public class PipelineBuilder {
    private final List<Middleware> middlewares = new ArrayList<>();

    public PipelineBuilder use(Middleware middleware) {
        middlewares.add(middleware);
        return this;
    }

    public NextHandler build(NextHandler coreHandler) {
        NextHandler current = coreHandler;
        // 뒤에서부터 역순으로 감싸서 체인을 구성
        for (int i = middlewares.size() - 1; i >= 0; i--) {
            Middleware m = middlewares.get(i);
            NextHandler next = current;
            current = ctx -> m.process(ctx, next);
        }
        return current;
    }
}

// 사용처: 레고 블록처럼 원하는 순서로 조립
NextHandler pipeline = new PipelineBuilder()
    .use(new TimingMiddleware())
    .use(new PermissionMiddleware())
    .use(new HistoryMiddleware(historyManager))
    .build(ctx -> {
        // ⭐ 오직 순수 블록 채우기 비즈니스 로직에만 집중!
        blockEngine.fill(ctx.command().region(), ctx.command().block());
        return OperationResult.success();
    });

// 실행
OperationResult result = pipeline.handle(new EditContext(player, command));
```

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 트레이드오프
1. **미들웨어 순서 민감도 (Ordering Dependency):**
   * 미들웨어의 배치 순서가 매우 중요합니다. (예: `PermissionMiddleware`가 `HistoryMiddleware`보다 뒤에 있으면, 권한이 없어 실패할 명령인데도 엉뚱하게 언두 스냅샷을 먼저 생성해버림).
2. **디버깅 스택 추적:**
   * 미들웨어가 10개 이상 연결되면 에러 발생 시 Stack Trace가 길어져 원인 파악 시 시선이 분산될 수 있습니다.

### 🚫 흔한 안티패턴
* **Context 잡동사니 가방화 (God Context):**
  * `EditContext`에 온갖 비관련 가변 객체나 임의의 `Map<String, Object>`를 넣어 데이터 흐름의 추적성을 망가뜨리는 행위.
* **미들웨어에서 몰래 비즈니스 로직 가로채기:**
  * 미들웨어는 어디까지나 "횡단 관심사(보조적 관심사)"만 다루어야 하며, 핵심 도메인 결정이나 계산을 미들웨어 내부에서 변조해서는 안 됩니다.

---

## 5. 관련 개념 및 실무 연결 고리

| 기술 / 아키텍처 | 실무 연결점 |
| :--- | :--- |
| **GoF 디자인 패턴** | 책임 연쇄(Chain of Responsibility) + 데코레이터(Decorator)의 결합. |
| **AOP (Aspect-Oriented Programming)** | 바이트코드 조작이나 무거운 프록시(Spring AOP) 없이도, 순수 함수적 합성만으로 AOP 효과를 100% 동일하게 달성. |
| **웹 & 게임 프레임워크** | Express/Koa 미들웨어, ASP.NET Core 파이프라인, BuildPali의 명령어 실행 및 비동기 복셀 연산 필터체인에 필수적으로 사용됨. |
