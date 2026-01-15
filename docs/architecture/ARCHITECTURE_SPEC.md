# BuildPali (AMWE) Architecture Specification v3.0

> 최종 업데이트: 2026-01-07

> **Async Multi-platform Voxel Engine**
> **Target Scope:** Minecraft 1.7.10 (Legacy) ~ Latest (Modern)
> **Identity:** Server-side Stability (FAWE) + Client-side UX (Axiom)


## 1. Product Philosophy (The "Third Way")
우리는 기존 에디터들의 장점만을 결합하여, **버전 파편화**와 **메모리 병목**을 해결한 차세대 엔진을 구축합니다.

| Feature | FAWE (Current) | Axiom (Current) | **BuildPali (Goal)** |
| :--- | :--- | :--- | :--- |
| **Engine Location** | Server-side | Client-side | **Hybrid (Server Engine + Client Preview)** |
| **Memory Model** | High Allocation (GC Spikes) | Client RAM Dependent | **Zero-Allocation (Runtime Palette)** |
| **User Experience** | Command-based (Slow) | Tool-based (Instant) | **Tool-based (Preview Protocol)** |
| **Compatibility** | Version Specific (Fragile) | Modern Only | **Universal (1.7.10 ~ Latest)** |

---

## 2. Directory Structure (Physical Isolation)
Multi-Release JAR를 사용하지 않고, **Gradle 모듈 격리**를 통해 버전 간 충돌을 원천 차단합니다.

```text
buildpali/
├─ api/                           # [Java 8] Interfaces (IBlockSetter, IJobBudget)
├─ core/
│  ├─ logic/                      # [Java 8] Pure Algorithms, Scheduler, GlobalPalette
│  ├─ mod-fabric-1_21_1/          # [Java 21] Modern Platform Impl (Mixin)
│  ├─ mod-forge-1_12_2/           # [Java 8] Legacy Platform Impl (MixinBooter)
│  └─ mod-forge-1_7_10/           # [Java 8] Ancient Platform Impl (UniMixins)
├─ 3dio/                          # [Java 8] Streaming Protocol & Schematic I/O
├─ gui/                           # [Java 8+] Client-side Tools (Axiom-like)
├─ gradle/conventions/            # logic-guard.gradle.kts (The Guard System)
└─ build.gradle.kts
```

## 3. Core Mechanics (The Engine)

### 3.1 Runtime Palette (Zero-GC Strategy)
FAWE의 가장 큰 약점인 **"객체 생성으로 인한 GC 랙"**을 제거합니다.

- GlobalBlockPalette: 서버 실행 시 모든 블록(minecraft:stone)을 고유한 int ID로 매핑합니다.
- Int-only Processing: 엔진 내부(Queue, History, Pattern)는 오직 int 기본형만 다룹니다.
- Zero-Allocation: 작업 중 BlockVector, BlockState 객체를 생성하지 않습니다.

### 3.2 Async Throttling (Budget System)
작업 속도보다 서버의 TPS 방어를 최우선으로 합니다.

- Budget: 틱당 할당된 시간(예: 50ms 중 20ms)을 초과하면 작업을 즉시 중단(Yield)하고 다음 틱으로 넘깁니다.
- Micro-batching: 작업을 잘게 쪼개어 메인 스레드에 부하를 주지 않습니다.

### 3.3 Physics Suppression (High Performance)
플랫폼 모듈(1.7.10 ~ 1.21)은 Mixin을 통해 다음 3가지를 차단하고 블록을 강제 주입합니다.

- Block Physics: 이웃 블록 업데이트 차단 (버튼/모래 떨어짐 방지).
- Light Updates: 실시간 조명 계산 차단 (작업 후 비동기 일괄 처리).
- Packet Sending: 개별 패킷 차단 (청크 단위 재전송 or 3DIO 스트리밍).

## 4. Data Pipeline (Universal Compatibility)
"입력은 다양하게, 처리는 하나로."

### Step 1: Input & Adapter (The Bridge)
- 1.7.10 (Ancient): ID:Meta (예: 1:0) 입력 → Adapter가 `minecraft:stone`으로 변환.
- Modern: BlockState 입력 → Adapter가 `minecraft:stone`으로 변환.
- Result: 모든 입력은 Canonical String으로 통일되어 Core에 진입.

### Step 2: Logic Processing (Pure Java)
- GlobalBlockPalette를 통해 int ID로 변환.
- AsyncScheduler 큐에 적재 및 알고리즘 수행.
- 이점: 1.7.10에서도 최신 알고리즘(AI 생성, 고속 Undo)을 그대로 사용 가능.

### Step 3: Injection & Preview
- Preview (UX): `3DIO` 모듈이 변경 사항을 압축 스트림으로 클라이언트에 전송 (즉시 시각화).
- Apply (Server): `IBlockSetter` 구현체가 NMS/Mixin을 통해 월드에 데이터 주입.

## 7. Implementation: Palette & Packed API (Spec-as-Code)
아래는 "Int-only" 및 "Zero-Allocation" 목표를 코드로 확정한 최소 스펙입니다. 실제 구현은 `core/logic`에 제공된 파일들을 기준으로 동작합니다.

### 7.1 `PackedPos` (포지션 패킹)
- Layout: 64-bit long에 x, z, y 비트를 각각 [26:26:12]로 분배하여 사용 (y 범위 0..4095). 유틸 메서드:
  - `long pack(int x, int y, int z)`
  - `int unpackX(long packed)`
  - `int unpackY(long packed)`
  - `int unpackZ(long packed)`

  참고: `core/logic/.../pos/PackedPos.java`

### 7.2 `GlobalBlockPalette` (Canonical String ↔ int)
- 목적: 런타임에 문자열/Block 객체를 int로 매핑하여 내부 처리에서 primitive id만 사용.
- API (static):
  - `int getOrCreateId(String canonical)` — 존재하지 않으면 새 id 할당
  - `int getId(String canonical)` — 없으면 -1 반환
  - `Block getBlock(int id)` — palette가 생성한 재사용 가능한 불변 `Block` 인스턴스 반환
  - `String getCanonical(int id)`
  - `void clear()`

  구현 참고: `core/logic/.../palette/GlobalBlockPalette.java` 및 `SimpleBlock.java`

### 7.3 `WorldAccess` packed API (호환성 정책)
- 기본 SPI에 packed 메서드를 추가하여 플랫폼 구현이 native packed 처리 경로를 구현하면 BlockPos/Block 객체 생성을 회피할 수 있습니다.
- 메서드:
  - `default void setBlockPacked(long packedPos, int blockId)` — 기본 구현은 Reflection으로 `GlobalBlockPalette.getBlock(id)` 를 조회해 기존 `setBlock(BlockPos3i, Block)`로 폴백합니다. 플랫폼은 이를 오버라이드해 네이티브 long/int API로 처리 권장.

  구현 참고: `api/src/main/java/.../io/WorldAccess.java`

### 7.4 Batch 처리(Zero-allocation path)
- Submit 시점에서 `BatchOperation`의 object-based `BlockChange` iterable을 한 번만 순회하여 primitive arrays로 변환해 `QueuedBatch`에 보관합니다:
  - `long[] packedPositions`
  - `int[] blockIds` (palette ids)
- 배치 처리 시 `BatchQueueImpl`은 primitive 배열 경로(`processChunkPacked`)를 우선 사용하여 `WorldAccess.setBlockPacked(packedPos, blockId)`를 호출합니다. 플랫폼이 packed API를 구현하지 않았다면 `WorldAccess`의 default reflection 폴백이 동작합니다.

  구현 참고: `core/logic/.../edit/operation/BatchQueueImpl.java` — `submit(...)`에서 배열 생성, `processChunkPacked`에서 틱 시간 예산(`tickTimeBudgetMs`, legacy `msBudgetPerTick`)과 동적 rate-limit(desiredBlocksPerTick) 병행 제어를 사용.

### 7.5 Config & Tunables
- `tickTimeBudgetMs` (int): 틱당 시간 예산(ms) (기본: 25)
- `msBudgetPerTick` (int): 틱당 시간 예산(ms) (동일 의미, legacy name)
- 설명: 고정 수치 대신 `tickTimeBudgetMs`를 주된 제어값으로 사용하며, 런타임에서는 이 값과 동적 rate-limit 추정치를 결합해 실제 처리량을 계산합니다.

---

참고 구현 문서: `docs/PACKED_API_IMPLEMENTATION.md` (Packed API 상세 구현 가이드 및 튜닝/테스트 방법)

이제 스펙 문서와 구현이 일치합니다: 구현체는 `PackedPos`, `GlobalBlockPalette`, `SimpleBlock`, `WorldAccess.setBlockPacked`(default 폴백) 및 `BatchQueueImpl`의 primitive 처리 경로를 포함하고 있습니다. 문서와 코드가 불일치하면 알려주세요; 즉시 동기화하겠습니다.

---

*Spec authored/updated: 2025-12-22*
