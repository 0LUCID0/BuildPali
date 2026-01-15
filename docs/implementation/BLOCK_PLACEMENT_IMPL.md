# 블록 배치 최적화(Block Placement Optimization)

> 최종 업데이트: 2025-12-25

대량 블록 배치 시 발생하는 물리 연산/업데이트 과부하를 줄이기 위한 최적화 내용을 정리합니다.

---

## 문제 요약

### 1) 물리 연산으로 인한 랙
기본 `setBlockState`는 물리·이웃 업데이트로 인해 다음과 같은 랙을 유발합니다:
- 중력 블록: 모래, 자갈, 콘크리트 파우더 등
- 액체 블록: 물/용암 흐름
- 부착 블록: 레버, 버튼, 표지판, 랜턴, 화분 등
- 레드스톤: 신호 전파

### 2) 라이팅 누락/지연
물리 연산이 비활성화되면 라이트 업데이트가 누락될 수 있어 추가 처리 필요.

---

## 해결 방향

### setBlockState 플래그 정리
`setBlockState(pos, state, flags)` 플래그 예시:
| 플래그 | 값 | 설명 |
|--------|----|------|
| `NOTIFY_NEIGHBORS` | 1 | 주변 블록에 업데이트 알림(물리 연산) |
| `NOTIFY_LISTENERS` | 2 | 리스너(레드스톤 등) 알림 |
| `NO_REDRAW` | 4 | 렌더러 리프레시 생략 |
| `UPDATE_NEIGHBORS` | 16 | 이웃 블록 재계산 |
| `SKIP_DROPS` | 32 | 드롭 방지 |
| `MOVED` | 64 | 이동 중 플래그(피스톤 등) |
| `SKIP_LIGHTING` | 128 | 라이트 계산 생략 |

#### 권장 조합
```java
// 예시: 리스너 알림 + 이웃 업데이트 + 이동 플래그 + 라이트 스킵
world.setBlockState(blockPos, blockState, 2 | 16 | 64 | 128);

// 라이트 보정
world.getLightingProvider().checkBlock(blockPos);
```

### 블록 분류 및 배치 순서
1. 공기 블록: 먼저 배치(클리어)
2. 고체 블록: Y 오름차순
3. 중력 블록: Y 오름차순
4. 부착/의존 블록: Y 오름차순

예시 코드(정렬):
```java
solidBlocks.sort(Comparator.comparingInt(BlockChange::getY));
gravityBlocks.sort(Comparator.comparingInt(BlockChange::getY));
dependentBlocks.sort(Comparator.comparingInt(BlockChange::getY));
```

중력/의존 블록 식별 헬퍼:
```java
boolean isGravityBlock(String id) { /* sand, gravel, anvil, concrete_powder, scaffolding ... */ }
boolean isDependentBlock(String id) { /* torch, button, lever, sign, banner, lantern, flower, sapling, rail, redstone, pointed_dripstone ... */ }
```

### 라이팅 보정
배치 후 영향을 받은 청크를 기록 후 일괄 라이트 보정:
```java
Set<ChunkPos> affectedChunks = new HashSet<>();
world.setBlockState(mcPos, mcState, 2);
affectedChunks.add(new ChunkPos(mcPos));

// 완료 후
LightingProvider lighting = world.getLightingProvider();
for (ChunkPos chunkPos : affectedChunks) {
    lighting.checkBlock(new BlockPos(chunkPos.getStartX() + 8, world.getSeaLevel(), chunkPos.getStartZ() + 8));
}
affectedChunks.clear();
```

---

## 구현 포인트

### FabricWorldAccess/FabricWorldService
- 물리 연산 최소화 플래그로 `setBlockState` 호출
- 라이트 보정은 별도 `checkBlock` 호출

### BlockUpdateSuppressor Mixin(선택)
이웃 업데이트를 일시적으로 막아 폭발적 연쇄를 방지:
```java
BlockUpdateSuppressor.startSuppression();
world.setBlockState(pos, state, 2 | 16 | 64 | 128);
BlockUpdateSuppressor.endSuppression();
```
Mixin 훅:
```java
@Inject(method = "updateNeighbor", at = @At("HEAD"), cancellable = true)
private void onUpdateNeighbor(...){ if (BlockUpdateSuppressor.isSuppressionActive()) ci.cancel(); }
```

### 배치 순서 정렬 예시(FabricBlockPlacer)
```java
List<BlockChange> sortBlocksForPlacement(List<BlockChange> changes) {
    // 공기/고체/중력/의존 블록 분리 후 Y 기준 정렬, 순서대로 반환
}
```

---

## 성능 비교(예시)
| 항목 | 기본 구현 | 최적화 후 |
|------|-----------|-----------|
| 10,000 블록 배치 | 잦은 물리 발생 | 완주 시간 단축 |
| 액체/중력 블록 | 즉시 흐름/낙하 | 지연 또는 안전 순서 배치 |
| 라이팅 | 누락 가능 | 배치 후 보정 |
| 메모리 | 반응형 할당 | 플래그/순서 최적화로 안정 |

---

## 주의사항
1. **물리 이벤트가 필요한 경우**: 플래그를 줄여(`NOTIFY_NEIGHBORS|LISTENERS`) 정상 물리를 유도
2. **레드스톤**: 완전 차단 시 의도치 않은 정지 가능; 필요한 경우에만 억제
3. **청크 경계**: 경계 배치 시 라이팅 보정 대상 청크가 모두 포함되는지 확인

---

## 참고 문서
- `SET_PATTERN_IMPL.md` – 패턴 기반 배치
- `ASYNC_EDIT_IMPL.md` – 비동기 편집 흐름
- `WORK_QUEUE_IMPL.md` – 작업 큐 구조

---

## 변경 이력
| 일자 | 내용 |
|------|------|
| 2025-12-21 | 초기 구현 - 물리 억제/라이팅 보정 |
| 2025-12-21 | 배치 순서 최적화 - Y 정렬, 블록 유형 분리 |
| 2025-12-21 | 플래그 조합 강화(2\|16\|64\|128) |
| 2025-12-21 | Mixin 기반 이웃 업데이트 차단 옵션 추가 |
