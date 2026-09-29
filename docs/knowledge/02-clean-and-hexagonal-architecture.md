# 02. 클린 / 헥사고날 아키텍처와 의존성 역전 (DIP)

> **"비즈니스 도메인은 프레임워크나 외부 세부 기술에 의존해서는 안 된다.  
> 세부 사항이 핵심 도메인에 의존해야 한다."**  
> Alistair Cockburn의 헥사고날 아키텍처(포트와 어댑터)와 Robert C. Martin의 클린 아키텍처는 시스템 수명을 10년 이상 연장시키는 구조적 뼈대를 제공합니다.

---

## 1. 해결하려는 문제 (Problem & Motivation)

### 🚨 "프레임워크와 인프라의 덫 (The Framework & Vendor Trap)"
초기 개발 속도를 높이기 위해 도메인 엔티티와 비즈니스 로직에 외부 프레임워크(Spring, Fabric/Forge, 특정 ORM/DB, UI 라이브러리)의 클래스를 직접 import하여 결합하는 경우가 흔합니다.

```text
[HTTP 컨트롤러 / GUI 이벤트]
        │
        ▼ (직접 호출)
[도메인 비즈니스 로직] ────(직접 의존)────► [특정 DB / 외부 엔진 SDK (예: Minecraft NMS)]
```

이 구조는 다음의 치명적인 문제를 일으킵니다:
1. **프레임워크 종속 및 마이그레이션 불능:** 프레임워크 버전이 올라가거나(예: Spring 2 ➔ 3, 마인크래프트 1.20 ➔ 1.21), DB를 교체해야 할 때 도메인 코드 수백 개를 뜯어고쳐야 합니다.
2. **테스트 불가능성:** 외부 인프라(DB 서버, 게임 엔진 세션)가 완전히 부팅되지 않으면 핵심 비즈니스 로직을 단독 검증할 수 없습니다.
3. **관심사의 오염:** 순수 비즈니스 규칙 사이에 트랜잭션 애노테이션, 특정 벤더의 직렬화 코드, UI 조작 코드가 뒤섞입니다.

---

## 2. 핵심 원리 및 멘탈 모델 (Mental Model & Architecture)

### 🧩 의존성 역전 원칙 (DIP: Dependency Inversion Principle)
* **상위 수준 모듈(도메인 규칙)**은 **하위 수준 모듈(DB, UI, 네트워크, 엔진)**에 의존해서는 안 됩니다. 둘 다 **추상화(인터페이스/포트)**에 의존해야 합니다.
* 모든 화살표(컴파일 타임 의존성)는 바깥에서 **안쪽(도메인 코어)**으로만 향해야 합니다.

### 🔷 포트와 어댑터 (Ports and Adapters) 멘탈 모델

```mermaid
flowchart LR
    subgraph DrivingSide["Driving Side (인바운드 / 주도)"]
        CLI["CLI / 명령어"]
        GUI["GUI 에디터"]
        REST["REST API / 패킷"]
    end

    subgraph Hexagon["Hexagonal Domain (도메인 코어)"]
        direction TB
        InPort["【Inbound Port】<br/>(UseCase 인터페이스)"]
        Domain["순수 도메인 로직<br/>(Entities, Services)"]
        OutPort["【Outbound Port】<br/>(SPI 인터페이스)"]
        
        InPort --> Domain
        Domain --> OutPort
    end

    subgraph DrivenSide["Driven Side (아웃바운드 / 피주도)"]
        World["게임 월드 엔진 (Fabric)"]
        DB["데이터베이스 / 파일 저장소"]
        Noti["알림 / 웹훅 시스템"]
    end

    CLI -->|"어댑터가 호출"| InPort
    GUI -->|"어댑터가 호출"| InPort
    REST -->|"어댑터가 호출"| InPort

    OutPort -.->|"인터페이스 구현"| World
    OutPort -.->|"인터페이스 구현"| DB
    OutPort -.->|"인터페이스 구현"| Noti
```

### 3가지 핵심 계층
1. **도메인(Domain) / 코어(Core):**
   * 비즈니스 규칙 그 자체. 외부 세계(웹, DB, 프레임워크)를 전혀 모릅니다.
2. **포트 (Ports - 도메인의 경계):**
   * **인바운드 포트 (Inbound / Driving Port):** 외부 세계가 도메인에게 "이 작업을 해달라"고 요청하는 진입점 인터페이스 (예: `BuildStructureUseCase`).
   * **아웃바운드 포트 (Outbound / Driven Port):** 도메인이 작업 도중 외부 세계에 "이 데이터를 가져오거나 기록해달라"고 요구하는 계약 인터페이스 (예: `WorldAccessPort`, `HistoryStoragePort`).
3. **어댑터 (Adapters - 인프라 및 세부 기술):**
   * 포트 인터페이스를 실제로 구현하거나 호출하는 구체적 구현체 (예: `FabricWorldAccessAdapter`, `SqliteHistoryStorageAdapter`).

---

## 3. Before & After 코드 예시

예시: *구조체(Structure) 붙여넣기 및 히스토리 기록 기능*

### ❌ Before: 도메인이 외부 프레임워크에 직접 결합된 구조
```java
// 도메인 클래스가 특정 플랫폼(Fabric/Minecraft) 및 DB API에 직접 묶여 있음
import net.minecraft.world.World;               // 💣 특정 게임 엔진 결합
import net.minecraft.core.BlockPos;
import java.sql.Connection;                      // 💣 특정 JDBC 결합

public class PasteService {
    private final World mcWorld;
    private final Connection dbConn;

    public PasteService(World mcWorld, Connection dbConn) {
        this.mcWorld = mcWorld;
        this.dbConn = dbConn;
    }

    public void paste(StructureData data, int x, int y, int z) {
        // 비즈니스 로직과 플랫폼 NMS API가 뒤섞임
        for (var b : data.blocks()) {
            mcWorld.setBlock(new BlockPos(x + b.x(), y + b.y(), z + b.z()), b.state());
        }

        // DB에 히스토리 직접 SQL 삽입
        try (var stmt = dbConn.prepareStatement("INSERT INTO history VALUES (?, ?)")) {
            stmt.setString(1, "PASTE");
            stmt.setLong(2, System.currentTimeMillis());
            stmt.executeUpdate();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
```
*문제점:* 마인크래프트 서버나 JDBC 연결 없이는 `PasteService`의 붙여넣기 규칙을 단위 테스트할 수 없습니다.

---

###  After: 포트와 어댑터(DIP) 적용

#### 1) 도메인 계층: 순수 인터페이스(Port)와 비즈니스 서비스
```java
// [Inbound Port]: 외부 세계가 도메인을 호출하는 규격
public interface PasteStructureUseCase {
    PasteResult execute(PasteCommand command);
}

// [Outbound Port 1]: 도메인이 요구하는 블록 쓰기 규격 (외부 프레임워크 모름)
public interface VoxelTargetPort {
    void writeBlock(int x, int y, int z, String blockId);
}

// [Outbound Port 2]: 도메인이 요구하는 히스토리 영속 규격
public interface HistoryStoragePort {
    void recordAction(String actionType, int affectedCount);
}

// [Pure Domain Service]: 오직 Port에만 의존하며 순수 비즈니스 규칙 수행
public class PasteStructureService implements PasteStructureUseCase {
    private final VoxelTargetPort targetPort;
    private final HistoryStoragePort historyPort;

    public PasteStructureService(VoxelTargetPort targetPort, HistoryStoragePort historyPort) {
        this.targetPort = targetPort;
        this.historyPort = historyPort;
    }

    @Override
    public PasteResult execute(PasteCommand cmd) {
        int count = 0;
        for (var b : cmd.data().blocks()) {
            if (cmd.ignoreAir() && b.isAir()) continue; // 순수 비즈니스 규칙
            targetPort.writeBlock(cmd.originX() + b.x(), cmd.originY() + b.y(), cmd.originZ() + b.z(), b.blockId());
            count++;
        }
        historyPort.recordAction("PASTE", count);
        return new PasteResult(true, count);
    }
}
```

#### 2) 어댑터 계층 (Driven Adapters): 외부 플랫폼 구현
```java
// Fabric 마인크래프트 플랫폼 전용 어댑터
public class FabricVoxelAdapter implements VoxelTargetPort {
    private final net.minecraft.world.World mcWorld;

    public FabricVoxelAdapter(net.minecraft.world.World mcWorld) {
        this.mcWorld = mcWorld;
    }

    @Override
    public void writeBlock(int x, int y, int z, String blockId) {
        var pos = new net.minecraft.core.BlockPos(x, y, z);
        var state = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .get(new net.minecraft.resources.ResourceLocation(blockId))
                        .defaultBlockState();
        mcWorld.setBlock(pos, state);
    }
}

// 인메모리 테스트용 어댑터 (또는 SQLite DB 어댑터)
public class InMemoryHistoryAdapter implements HistoryStoragePort {
    private final List<String> records = new ArrayList<>();
    
    @Override
    public void recordAction(String actionType, int affectedCount) {
        records.add(actionType + ":" + affectedCount);
    }
    public List<String> getRecords() { return records; }
}
```

*단위 테스트 (외부 게임 엔진 전혀 없이 100% 도메인 검증):*
```java
@Test
void paste_shouldSkipAirBlocks_whenIgnoreAirIsTrue() {
    var fakeTarget = new FakeVoxelTarget();
    var fakeHistory = new InMemoryHistoryAdapter();
    var service = new PasteStructureService(fakeTarget, fakeHistory);

    var cmd = new PasteCommand(testDataWithAir, 0, 0, 0, true);
    var result = service.execute(cmd);

    assertTrue(result.success());
    assertEquals(1, fakeHistory.getRecords().size());
}
```

---

## 4. 트레이드오프 및 안티패턴 (Trade-offs & Traps)

### ⚠️ 트레이드오프
1. **초기 코드량(보일러플레이트) 증가:**
   * 인터페이스(포트), 구현체(어댑터), 도메인 모델과 DTO 간의 매핑 코드가 증가합니다.
2. **간접 호출 비용(Indirection):**
   * 코드를 읽을 때 구현 클래스로 바로 점프하지 못하고 인터페이스를 한 단계 거치게 됩니다.

### 🚫 흔한 안티패턴
* **포트의 오염 (Leaky Abstraction):**
  * 포트 인터페이스 시그니처에 프레임워크 종속 타입이 노출되는 실수 (예: `VoxelTargetPort.writeBlock(BlockPos pos)` ➔ `BlockPos`가 Minecraft 엔진 클래스인 경우 DIP 위반).
* **만능 포트 (God Port):**
  * 하나의 포트에 30~40개의 메서드를 몰아넣는 행위. 인터페이스 분리 원칙(ISP)에 따라 작고 명확한 단위의 포트로 분리해야 합니다.

---

## 5. 관련 개념 및 실무 연결 고리

| 아키텍처 / 패턴 | 핵심 연결점 |
| :--- | :--- |
| **모듈러 모놀리스 (Multi-Module)** | BuildPali의 `:api`, `:core:logic`, `:core:mod-fabric` 모듈 분리가 정확히 이 아키텍처를 물리적 빌드 레벨에서 강제하는 구조입니다 (`logic`은 `fabric`에 의존할 수 없음). |
| **DIP vs DI** | DIP는 **설계 원칙(원하는 방향)**이고, DI(Dependency Injection, 의존성 주입)는 DIP를 달성하기 위한 **구현 기술(도구)**입니다. |
| **FCIS (01편)** | FCIS의 `Functional Core`는 헥사고날 아키텍처의 도메인 내부를 순수 함수로 구현할 때 완벽하게 결합됩니다. |
