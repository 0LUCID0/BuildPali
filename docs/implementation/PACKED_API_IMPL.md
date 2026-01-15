# Packed API & Global Palette Implementation Guide

> 최종 업데이트: 2025-12-25

`PackedPos`, `GlobalBlockPalette`, `WorldAccess.setBlockPacked`, `BatchQueueImpl`를 활용한 primitive(무할당) 경로로 대규모 블록 변경을 처리하는 방식과 적용 가이드를 정리했습니다.

---

## 목표
- 수백만 블록 변경을 처리하면서 GC 압박을 최소화하고, TPS 하락을 줄이기 위해 int/long 기반의 경량 경로를 사용합니다.
- 핵심 컴포넌트:
  - `PackedPos` (x,y,z -> long)
  - `GlobalBlockPalette` (canonical string id <-> int id)
  - `WorldAccess.setBlockPacked(long packedPos, int blockId)` SPI
  - `BatchQueueImpl`의 primitive 경로 `processChunkPacked`

## 배경
`undo`/`redo`, `set`/`paste` 등의 대량 작업이 빈번하게 쌓일 경우, 객체 기반 처리로는 GC 부하와 TPS 저하가 컸습니다. Packed 경로는 반복 처리 시 무할당에 가깝게 유지하여 메모리 압박을 줄이고, per-tick 예산에 맞춰 안전하게 블록을 배치합니다.

---

## 구성 요소 상세

### PackedPos
- 위치(x,y,z)를 `long` 하나로 패킹합니다.
- 현재 비트 구성(64bit): `[x:26][z:26][y:12]`
  - x,z: 26bit (0..2^26-1), 내부적으로 signed/offset 처리
  - y: 12bit (0..4095)
- 주요 메서드:
  - `long pack(int x, int y, int z)`
  - `int unpackX/Y/Z(long packed)`
- 주의: 서버 월드 좌표 범위 내에서만 사용(패킹 overflow 주의).

### GlobalBlockPalette
- canonical id(e.g. `minecraft:stone`) <-> int id 매핑.
- API:
  - `int getOrCreateId(String canonical)` (없으면 생성)
  - `int getId(String canonical)` (없으면 -1)
  - `String getCanonical(int id)`
  - `Block getBlock(int id)` (미리 캐싱된 Block 인스턴스)
  - `void clear()` (테스트/재로딩용)
- 권장: 서버 기동 시 기본 블록 사전 로딩으로 최초 getOrCreate 비용 최소화.

### WorldAccess.setBlockPacked
- SPI: `default void setBlockPacked(long packedPos, int blockId)` 가 API에 추가됩니다.
- 플랫폼(Fabric) 구현체는 `BlockPos`/`BlockState` 변환 없이 packed(long,int)로 바로 블록을 배치해야 합니다.
- 기본 흐름:
  - `PackedPos.unpackX/Y/Z`로 좌표 복원
  - `GlobalBlockPalette.getCanonical(blockId)` 또는 `getBlock(blockId)`로 상태 조회
  - 플랫폼별 블록 배치 API 호출 (physics 플래그 등은 기존 setBlock 처리와 동일하게 맞춤)

### BatchQueueImpl primitive 경로
- `submit(BatchOperation)`에서 `BatchOperation.BlockChange` iterable을 받아 `long[] packedPositions` + `int[] blockIds`로 변환.
- `processChunkPacked`가 tick 예산(`tickTimeBudgetMs`/desired BPS)에 맞춰 `worldAccess.setBlockPacked`를 호출.
- 예산 초과 시 scheduler `runLater(..., 1)`로 다음 틱에 이어서 처리.

---

## Fabric 구현 참고
- 위치 언패킹 후 `Registries.BLOCK`으로 `BlockState`를 꺼내 `world.setBlockState(blockPos, state, 2 | 16)` 형태로 배치합니다.
- 블록 property가 필요한 경우 기존 `setBlock(BlockPos3i, Block)` 경로를 사용하거나, palette에서 `Block`을 꺼내 구성합니다.

---

## 튜닝 가이드
- 기본값:
  - `tickTimeBudgetMs = 25` (legacy: `msBudgetPerTick`)
  - budget(ms)와 desired BPS를 함께 사용해 자동 rate-limit
- 제안:
  - 저사양 서버: 5~10ms
  - 고사양 서버: 30~40ms까지 허용 가능 (권장 상한 40ms)

---

## 체크리스트 (진단 포인트)
- [ ] `BatchQueuePackedTest`가 CI/로컬에서 통과하는가?
- [ ] `GlobalBlockPalette`에 중복/누락된 id가 없는가?
- [ ] 플랫폼(Fabric)에서 `setBlockPacked`가 실제 호출되는가? (로그/테스트로 확인)
- [ ] `tickTimeBudgetMs`가 BPS/예산 기반 rate-limit과 일관되게 동작하는가?

---

## 빠른 테스트 실행 (로컬/CI)
PowerShell (Windows) 예시:
```powershell
cd "C:\Users\kjm28\아무거나\Workspace\projects\buildpali"
.\gradlew :core:logic:test --tests "dev.buildpali.core.logic.edit.operation.BatchQueuePackedTest.*"
# 전체 논리 모듈 테스트
.\gradlew :core:logic:test
```

테스트 결과:
- HTML: `core/logic/build/reports/tests/test/index.html`
- XML: `core/logic/build/test-results/test/` (CI 업로드/파싱 용)

CI 권장 실행:
```
./gradlew :core:logic:test --no-daemon --console=plain
```

---

## 계획/주의사항
- `setBlockPacked`가 호출되지 않는다면:
  - `BatchQueueImpl`에서 packed 경로로 내려가는지 확인 (`QueuedBatch`가 packed 배열을 보유하는지)
  - 플랫폼 `WorldAccess` 구현체에 packed 오버로드가 실제로 있는지 확인
- 대량 getOrCreateId가 계속 발생하면:
  - 서버 기동 시 palette prefill을 고려
  - 명령어/작업 시작 전에 주요 블록을 선등록해 초기 스파이크 완화

---

필요하면 추가 로깅 코드나 기본 config 항목을 CI 빌드에 포함해 자동 회귀 검증을 강화해 주세요.
