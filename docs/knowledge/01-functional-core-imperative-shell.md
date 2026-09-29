# 01. Functional Core, Imperative Shell (FCIS)

> **"결정(Decision)은 순수 함수로 내리고, 실행(Action)은 바깥 껍데기에서 수행하라."**  
> Gary Bernhardt가 제안한 이 아키텍처 패턴은 **함수형 프로그래밍의 안전성**과 **객체지향/명령형 시스템의 실용성**을 결합하는 가장 강력한 가교 역할을 합니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "부수효과와 계산의 뒤엉킴 (The Spaghetti of Effects and Logic)"
대부분의 애플리케이션에서 버그가 발생하고 테스트 작성이 극도로 고통스러워지는 원인은 **비즈니스 계산(Calculation)**과 **부수효과(I/O, 상태 변경, 네트워크/디스크 쓰기)**가 한 코드 블록 안에 섞여 있기 때문입니다.

```text
[입력 받기] ➔ (DB 조회) ➔ [일부 계산] ➔ (화면 렌더링) ➔ [추가 계산] ➔ (외부 API 호출) ➔ (상태 덮어쓰기)
```

이런 코드의 치명적인 문제점들:
1. **Mock 지옥 (Mock Hell):** 비즈니스 로직 단 하나를 테스트하려 해도 DB, 파일시스템, 외부 API, 월드 객체 등을 끝없이 모킹해야 합니다.
2. **동시성 취약성:** 비즈니스 계산 중에 외부 상태가 바뀌면 Race Condition이나 불일치가 발생합니다.
3. **재사용 불가:** 동일한 계산 알고리즘을 콘솔 CLI, 웹 API, 인게임 GUI 등 다른 환경에서 재사용하기 불가능해집니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

시스템을 뚜렷한 두 개의 동심원 계층으로 나눕니다:

```mermaid
flowchart TD
    subgraph ImperativeShell["외부: Imperative Shell (명령형 껍데기)"]
        IO_IN["입력 수집 (HTTP, GUI 입력, 마인크래프트 월드 읽기)"]
        IO_OUT["부수효과 실행 (DB 쓰기, 블록 배치, 패킷 전송, 로깅)"]
        
        subgraph FunctionalCore["내부: Functional Core (함수형 코어)"]
            LOGIC["순수 함수 (Pure Functions)<br/>- 비즈니스 결정 및 알고리즘<br/>- 불변 데이터 입력 ➔ 불변 데이터 반환<br/>- 외부 의존성 없음 (Zero I/O)"]
        end
    end

    IO_IN -->|"1. 순수 데이터(Value) 전달"| LOGIC
    LOGIC -->|"2. 결정(Plan / Command) 반환"| IO_OUT
```

### 핵심 규칙 3가지
1. **코어(Core)는 오직 순수 함수와 불변 객체(Value Object / Record)로만 구성된다.**
   * 코어 내부에서는 네트워크, DB, 파일 I/O, 전역 상태 변경, 난수 생성, 현재 시간 조회를 일절 수행하지 않습니다.
   * `Input Values ➔ Pure Function ➔ Output Decision`
2. **껍데기(Shell)는 로직을 갖지 않고 오직 흐름만 조율(Orchestration)한다.**
   * 껍데기는 외부 환경에서 필요한 데이터를 읽어와 코어에 값으로 넘기고, 코어가 반환한 "행동 지침(결과 데이터)"을 받아 실제 I/O를 수행합니다.
3. **의존성 방향은 항상 단방향이다.**
   * `Shell ➔ Core` (Shell은 Core를 알지만, Core는 Shell이나 외부 프레임워크를 전혀 알지 못함).

---

## 3. Before & After 코드 예시

예시: *월드 내 특정 영역에 조건부로 블록을 채우는 편집 연산*

### ❌ Before: 계산과 I/O가 결합된 전형적인 명령형 코드
```java
public class CylinderFillTool {
    // 월드, 플레이어 세션 등 무거운 의존성을 직접 주참
    public void execute(World world, BlockPos center, int radius, Block targetBlock) {
        // [부수효과 1] 권한 및 상태 체크
        if (!world.isServer()) return;

        int changedCount = 0;
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                // [계산] 원형 범위 계산
                if (x * x + z * z <= radius * radius) {
                    BlockPos pos = center.add(x, 0, z);
                    
                    // [부수효과 2] 월드 상태 직접 읽기
                    Block current = world.getBlock(pos);
                    
                    // [계산 + 부수효과 3] 조건 확인 후 즉시 월드 변이
                    if (current != targetBlock && current != Blocks.BEDROCK) {
                        world.setBlock(pos, targetBlock); // 💣 테스트 시 Mock 필요!
                        changedCount++;
                    }
                }
            }
        }
        
        // [부수효과 4] 로그 및 플레이어 통지
        System.out.println("Modified " + changedCount + " blocks");
    }
}
```
*테스트하려면?* 실제 `World`, `BlockPos`, 게임 엔진 전체를 띄우거나 엄청난 양의 Mock 객체를 만들어야 합니다.

---

###  After: FCIS 패턴 적용

#### 1) Functional Core: 순수 계산 및 결정 모델
```java
// 순수 도메인 입력 (불변 레코드)
public record CylinderRequest(int radius, BlockState targetBlock) {}

// 순수 결정 결과 (부수효과를 실행할 계획/명령 데이터)
public record BlockChangePlan(List<BlockPlacement> placements) {
    public int count() { return placements.size(); }
}
public record BlockPlacement(int relX, int relY, int relZ, BlockState state) {}

// Pure Function: 어떤 I/O도 없이 오직 수학적 계산만 수행
public final class CylinderCalculator {
    public static BlockChangePlan calculatePlan(CylinderRequest request, Set<BlockPos> existingObstacles) {
        List<BlockPlacement> results = new ArrayList<>();
        int r = request.radius();
        int rSquared = r * r;

        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z <= rSquared) {
                    // 장애물 여부 판단 등 모든 규칙을 순수 값으로만 평가
                    results.add(new BlockPlacement(x, 0, z, request.targetBlock()));
                }
            }
        }
        return new BlockChangePlan(Collections.unmodifiableList(results));
    }
}
```
*테스트 코드 (초고속, 무의존성 단위 테스트):*
```java
@Test
void cylinderOfRadius1_shouldProduce5Blocks() {
    var request = new CylinderRequest(1, Blocks.STONE);
    var plan = CylinderCalculator.calculatePlan(request, Set.of());
    
    // 엔진, Mock, 프레임워크 전혀 없이 0.001초 만에 검증 가능!
    assertEquals(5, plan.count());
}
```

#### 2) Imperative Shell: I/O 수집 및 결과 적용
```java
public class CylinderToolHandler {
    private final World world;

    public void onToolUse(Player player, BlockPos center, int radius, BlockState block) {
        // [1. Shell] 외부 입력 수집
        var request = new CylinderRequest(radius, block);
        Set<BlockPos> obstacles = fetchObstaclesAround(center, radius);

        // [2. Core] 순수 계산 호출 (의사결정 위임)
        BlockChangePlan plan = CylinderCalculator.calculatePlan(request, obstacles);

        // [3. Shell] 결정을 바탕으로 실제 I/O 및 부수효과 실행
        for (var placement : plan.placements()) {
            BlockPos targetPos = center.add(placement.relX(), placement.relY(), placement.relZ());
            world.setBlock(targetPos, placement.state());
        }
        player.sendMessage("성공적으로 " + plan.count() + "개 블록을 배치했습니다.");
    }
}
```

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 주의점과 트레이드오프
1. **메모리 할당 및 가비지 컬렉션 (GC) 비용:**
   - 대규모 데이터(예: 1억 개의 블록)를 다룰 때 모든 변경 사항을 불변 객체 리스트(`List<BlockPlacement>`)로 한 번에 메모리에 올리면 메모리 부족이 발생할 수 있습니다.
   - *해결책:* 대량 처리는 `Iterator`, `Stream`, 또는 청크(Chunk) 단위 배치 파이프라인으로 스트리밍 처리합니다.
2. **단순 CRUD에서의 오버엔지니어링:**
   - 비즈니스 계산이 전혀 없고 단순히 입력을 받아 DB에 그대로 넣는 1:1 패스스루 로직에서는 Core와 Shell의 분리가 보일러플레이트만 늘릴 수 있습니다.

### 🚫 흔한 안티패턴
* **Core 내부로 의존성 침투:** Core 함수 인자로 `World`, `DatabaseConnection`, `HttpServletRequest` 같은 I/O 인터페이스를 넘기는 행위 (순수성이 깨짐).
* **Fat Shell:** Shell에 슬금슬금 if-else 분기문이나 비즈니스 룰이 새어나오는 현상. Shell은 오직 `수집 ➔ 호출 ➔ 적용`의 3단계 파이프라인 역할만 해야 합니다.

---

## 5. 관련 개념 및 실무 연결 고리

| 개념 | FCIS와의 관계 |
| :--- | :--- |
| **클린/헥사고날 아키텍처** | FCIS의 `Functional Core`는 클린 아키텍처의 가장 안쪽 `Entity / Use Case` 계층과 동일합니다. |
| **CQS (Command-Query Separation)** | Core는 값을 반환하는 Query 성격을 띠고, Shell은 시스템 상태를 바꾸는 Command 성격을 띱니다. |
| **이벤트 소싱 (Event Sourcing)** | Core가 반환하는 "결정" 자체가 발생할 이벤트(Event)들의 목록이 됩니다. |
| **테스트 피라미드** | Core 중심 설계는 복잡하고 느린 통합 테스트 의존도를 줄이고, 빠르고 견고한 단위 테스트 비율을 극대화합니다. |
