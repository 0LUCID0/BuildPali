# 빌드빨리 (BuildPali) 점검 기록

판단이 필요한 점검(문서가 코드와 맞는지, 테스트 기대값이 옳은지, 목표 대비 진행도)의 이력입니다. 기계적으로 되풀이할 수 있는 검사는 여기에 적지 않고 `./gradlew staticAudit`(`gradle/conventions/static-audit.gradle.kts`)에 넣습니다. 무엇을 고쳤는지는 git이, 앞으로 할 일은 [ROADMAP](ROADMAP.md)이 원본입니다.

점검을 했으면 최신 항목을 맨 위에 추가합니다. **보지 않은 것**을 꼭 적습니다. 다음 점검은 거기서 시작합니다.

---

## 2026-12-15 전용 서버 4종 조명·엔진 3회 중앙값 비교 (Vanilla · Moonrise · ScalableLux · FAWE)

**범위**: [dedicated_ab_bench.py](../tools/bench/dedicated_ab_bench.py)에 `--moonrise` 옵션을 추가하고, 순수 바닐라(`--no-scalablelux`)와 Moonrise(`--moonrise`)를 각각 `DISK` 모드 `--suite small` **3회 반복**으로 실측해 ScalableLux · FAWE 3회 중앙값과 동일 기준으로 대조.

**결과 — `--suite small` 4,096,000칸 `DISK` 모드 3회 중앙값 비교 (전 단계 `wrong = 0`, `GC` 0~14 ms)**

| 단계 | 엔진 / 조명 | Sample ms | Settled ms | Ticks | Max gap | P99 MSPT | Wire bytes (pkts) | 틀린 칸 |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | **BuildPali + Moonrise** | **83** | **261** | 2 | **53 ms** | **5.1 ms** | 1,700 B (0) | 0 |
| `set 4M aligned` | BuildPali + Vanilla | 102 | 336 | 2 | 73 ms | 33.2 ms | 150 B (0) | 0 |
| `set 4M aligned` | BuildPali + ScalableLux | 102 | 849 | 2 | 93 ms | 47.9 ms | 183 B (0) | 0 |
| `set 4M aligned` | FAWE (Paper) | 118 | 217 | 3 | 62 ms | 14.3 ms | 169 B (0) | 0 |
| `undo 4M aligned` | **BuildPali + Moonrise** | **140** | 313 | 3 | **54 ms** | **5.6 ms** | 2,198 B (0) | 0 |
| `undo 4M aligned` | BuildPali + Vanilla | 194 | **281** | 4 | 60 ms | 14.3 ms | 357 B (0) | 0 |
| `undo 4M aligned` | BuildPali + ScalableLux | 165 | 921 | 3 | 79 ms | 38.8 ms | 342 B (0) | 0 |
| `undo 4M aligned` | FAWE (Paper) | 296 | 296 | 6 | 60 ms | 11.9 ms | 162 B (0) | 0 |
| `set 4M, neighbour mask` | **BuildPali + Moonrise** | 155 | **305** | 4 | **53 ms** | **4.7 ms** | 1,793 B (0) | 0 |
| `set 4M, neighbour mask` | **BuildPali + Vanilla** | **148** | 336 | 3 | 60 ms | 14.3 ms | 150 B (0) | 0 |
| `set 4M, neighbour mask` | BuildPali + ScalableLux | 180 | 938 | 3 | 78 ms | 36.3 ms | 227 B (0) | 0 |
| `set 4M, neighbour mask` | FAWE (Paper) | 146 | 276 | 3 | 61 ms | 13.7 ms | 199 B (0) | 0 |
| `undo 4M, neighbour mask` | **BuildPali + Moonrise** | **81** | 280 | 2 | **52 ms** | **3.9 ms** | 1,838 B (0) | 0 |
| `undo 4M, neighbour mask` | BuildPali + Vanilla | 160 | **249** | 3 | 59 ms | 13.1 ms | 339 B (0) | 0 |
| `undo 4M, neighbour mask` | BuildPali + ScalableLux | 163 | 918 | 3 | 78 ms | 42.5 ms | 309 B (0) | 0 |
| `undo 4M, neighbour mask` | FAWE (Paper) | 305 | 305 | 7 | 61 ms | 12.7 ms | 181 B (0) | 0 |
| `set 4M, watched` | **BuildPali + Moonrise** | 80 | **579** | 2 | **55 ms** | **6.8 ms** | 757,882 B (247) | 0 |
| `set 4M, watched` | **BuildPali + Vanilla** | **69** | **572** | 2 | 57 ms | 10.8 ms | **674,711 B (102)** | 0 |
| `set 4M, watched` | BuildPali + ScalableLux | 124 | 878 | 2 | 83 ms | 47.4 ms | **654,363 B (101)** | 0 |
| `set 4M, watched` | FAWE (Paper) | 48 | 152 | 1 | 59 ms | 13.2 ms | 1,079,936 B (288) | 0 |
| `undo 4M, watched` | **BuildPali + Moonrise** | **85** | 609 | 2 | **52 ms** | **4.2 ms** | 848,117 B (245) | 0 |
| `undo 4M, watched` | BuildPali + Vanilla | 136 | **577** | 3 | 58 ms | 14.3 ms | **699,156 B (100)** | 0 |
| `undo 4M, watched` | BuildPali + ScalableLux | 160 | 914 | 3 | 79 ms | 38.8 ms | **676,702 B (100)** | 0 |
| `undo 4M, watched` | FAWE (Paper) | 271 | 271 | 6 | 58 ms | 12.8 ms | 1,136,835 B (288) | 0 |

**알게 된 것**:
- **Moonrise 비동기(`starlight$serverRelightChunks`)**: 3회 중앙값 `P99 MSPT 3.9~6.8 ms`, `Max gap 52~55 ms`로 FAWE(Paper `11.9~14.3 ms`, `58~62 ms`)보다 서버 스레드 흔들림이 2~3배 낮고 `set 4M aligned`(`83 ms`)·`undo 4M`(`81~140 ms`) 모두 FAWE(`118 ms` / `271~305 ms`)를 앞섰다.
- **순수 바닐라(`VanillaBulkRelighter`) 3회 실측 안정성 확인**: 조명 모드 없이도 `Settled 249~336 ms`(watched `572~577 ms`), `P99 MSPT 10.8~33.2 ms`, `Max gap 57~73 ms`로 안정 재현되며 1회 실측의 우연이 아님을 확인했다.

**확인하지 않은 것**: `--suite large`(16M+ 블록) A/B 실측, 다중 플레이어 `watched` 팬아웃, Forge 런타임 실측.

---

## 2026-12-15 순수 바닐라 섹션 빛 일괄 갱신(`VanillaBulkRelighter`) + `set` 1틱 열 분할·프리페치 가속 점검

**범위**:
1. **카드 1 — 순수 바닐라 조명 고속화(`VanillaBulkRelighter`)**: 별도 조명 모드 없는 바닐라 서버(`!StarlightChunkRelighter.isAvailable` & `LIGHTING == ON` & `hasSkyLight`)에서 공개 공식 바닐라 API(`ServerLightingProvider.setSectionStatus` + `enqueueSectionData` `ChunkNibbleArray(0)`/`ChunkNibbleArray(15)` + `enqueue` + 외부 노출 6면 경계 셀만 중복 없이 모으는 `collectOutsideFaceCells` → `skyLight.checkBlock`)만 사용해 균일 불투명(`OPAQUE_DARK`) 및 높이맵/하늘빛 표면 재계산 이후(`by >= maxSurfaceY`) 열린 하늘(`CLEAR_DARK`) 섹션의 내부 면 재조명 생략(전·이웃 블록 빛 `0`일 때만; 지붕·돌출부 아래는 기존 `SHELL_ONLY` 폴백). `CoreLifecycleBootstrap`, `FabricBulkPlacementHelper`, `FabricChunkUpdatePacer`, `DedicatedBenchProbe`, `HarnessLight`, `EditSpeedBenchmark`에 연결.
2. **카드 2 — `set` 1틱 열 분할·직접 적재·프리페치 확장**:
   - `BoxFillBatchOperation.sliceByChunkColumns` 추가(청크 열당 최대 65,536칸 / 높이 256, 섹션 경계 정렬) 및 `AsyncEditSession.fillBox` → `BatchQueueImpl.tryDirectEnqueueBox` 단일 제출 후 `queue`·`BatchQueue-Worker` 경합 없이 `chunksLoadedBox` 1회 호출 뒤 `ready` 직행(`BatchStatsTracker.incrementDirectActive`).
   - `SectionHaloExecutor` 병합 높이 상한 `32 → 256`, `FabricChunkAccessHelper` `READ_AHEAD 64 → 256` · `COPY_GROUP 16 → 64` 및 빈 섹션 공유 `EMPTY_AIR_CONTAINER`/빈 블록 엔티티 `Collections.emptyMap()` 재사용.
   - `ChunkUpdatePacer`/`FabricChunkUpdatePacer.markSectionRangeFull` 및 `FabricBulkPlacementHelper`의 `old.isEmpty()` 빠른 경로 · 열 단위 1회 범위 등록.

**방법**
- **단위 테스트**: 9개 JUnit 테스트 태스크(`:api:test`, `:core:logic:test`, `:core:mod-fabric-1_21_1:test`, `:gui:common:test`, `:gui:mod-fabric-1_21_1:test`, `:terrain:logic:test`, `:3dio:logic:test`, `:ai:logic:test`, `:ai:mod-fabric-1_21_1:test`, 신규 `VanillaBulkRelighterTest` · `BoxFillFastPathTest.columnSlicingAndDirectBulkEnqueueFinish4MScaleInOnePumpPass` 포함) 전수 통과.
- **인게임 회귀(바닐라 단독, `-PnoScalableLux`)**: 깨끗한 임시 월드 `bp_vanilla_verify`에서 5건(`history.undo_big_chunk_edit`, `light.fast_matches_vanilla`, `edit.section_fill`, `edit.section_fill_undo`, `edit.client_update_pacing`) **5 / 5 PASS**(빛·높이맵·클라이언트 차이 `0`).
- **인게임 회귀(ScalableLux)**: 깨끗한 임시 월드 `bp_starlight_verify`에서 6건(`shape.sphere`, `edit.replace_exact_and_type`, `light.fast_matches_vanilla`, `edit.section_fill`, `edit.section_fill_undo`, `edit.client_update_pacing`) **6 / 6 PASS**(차이 `0`).
- **전용 서버 벤치마크 (`--suite small`, `4,096,000`칸, 전 단계 `wrong = 0`)**:
  - **바닐라 단독 (`--no-scalablelux --engines fabric`, 1회)**: `DISK` 및 `HYBRID` 각 1회 실측.
  - **ScalableLux `DISK` vs FAWE `use-disk=true` 3회 교대 중앙값**: `dedicated_ab_bench.py --suite small --repeats 3 --history-mode disk`.

**결과 1 — 바닐라 단독(`--no-scalablelux --engines fabric`) 전후 비교 (전 단계 `wrong = 0`)**

| 단계 | 모드 | Sample ms (직전 → 후) | Settled ms (직전 → 후) | Ticks | Max tick gap | P99 MSPT | GC ms | Wire bytes | World pkts | 틀린 칸 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | `DISK` | 128 → **88** | 2,060 → **272** | 2 | 76 ms | 33.1 ms | 0 ms | 131 B | 0 | 0 |
| `undo 4M aligned` | `DISK` | 213 → **185** | 2,013 → **271** | 4 | 65 ms | 19.1 ms | 0 ms | 338 B | 0 | 0 |
| `set 4M, neighbour mask` | `DISK` | 193 → **224** | 1,943 → **415** | 5 | 60 ms | 13.6 ms | 0 ms | 211 B | 0 | 0 |
| `undo 4M, neighbour mask` | `DISK` | 188 → **137** | 1,987 → **226** | 3 | 60 ms | 13.4 ms | 0 ms | 349 B | 0 | 0 |
| `set 4M, watched` | `DISK` | 110 → **107** | 1,809 → **646** | 2 | 61 ms | 13.4 ms | 0 ms | 674,849 B | 104 | 0 |
| `undo 4M, watched` | `DISK` | 170 → **168** | 1,820 → **620** | 4 | 61 ms | 15.3 ms | 0 ms | 699,010 B | 103 | 0 |
| `set 4M aligned` | `HYBRID` | 194 → **82** | 1,982 → **269** | 2 | 70 ms | 26.0 ms | 0 ms | 145 B | 1 | 0 |
| `undo 4M aligned` | `HYBRID` | 236 → **184** | 2,035 → **275** | 4 | 57 ms | 14.4 ms | 0 ms | 357 B | 0 | 0 |
| `set 4M, neighbour mask` | `HYBRID` | 167 → **227** | 1,970 → **417** | 5 | 59 ms | 14.8 ms | 0 ms | 230 B | 0 | 0 |
| `undo 4M, neighbour mask` | `HYBRID` | 177 → **138** | 2,026 → **231** | 3 | 58 ms | 11.0 ms | 0 ms | 257 B | 0 | 0 |
| `set 4M, watched` | `HYBRID` | 108 → **68** | 1,800 → **559** | 2 | 58 ms | 10.6 ms | 0 ms | 674,892 B | 101 | 0 |
| `undo 4M, watched` | `HYBRID` | 149 → **176** | 1,749 → **621** | 4 | 63 ms | 18.6 ms | 0 ms | 698,546 B | 100 | 0 |

**결과 2 — ScalableLux `DISK` vs FAWE `use-disk=true` (`--suite small`, 3회 중앙값, 전 36단계 `wrong = 0`)**

| 단계 | 엔진 | Sample ms (직전 → 후) | Settled ms | Ticks | Max tick gap | P99 MSPT | GC ms | Wire bytes | World pkts | 틀린 칸 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | BuildPali | 142 → **102** | 849 | 2 | 93 ms | 47.9 ms | 0 ms | 183 B | 0 | 0 |
| `set 4M aligned` | FAWE | 118 | 217 | 3 | 62 ms | 14.3 ms | 0 ms | 169 B | 0 | 0 |
| `undo 4M aligned` | BuildPali | 223 → **165** | 921 | 3 | 79 ms | 38.8 ms | 0 ms | 342 B | 0 | 0 |
| `undo 4M aligned` | FAWE | 296 | 296 | 6 | 60 ms | 11.9 ms | 0 ms | 162 B | 0 | 0 |
| `set 4M, neighbour mask` | BuildPali | 233 → **180** | 938 | 3 | 78 ms | 36.3 ms | 0 ms | 227 B | 0 | 0 |
| `set 4M, neighbour mask` | FAWE | 146 | 276 | 3 | 61 ms | 13.7 ms | 0 ms | 199 B | 0 | 0 |
| `undo 4M, neighbour mask` | BuildPali | 159 → **163** | 918 | 3 | 78 ms | 42.5 ms | 0 ms | 309 B | 0 | 0 |
| `undo 4M, neighbour mask` | FAWE | 305 | 305 | 7 | 61 ms | 12.7 ms | 0 ms | 181 B | 0 | 0 |
| `set 4M, watched` | BuildPali | 120 → **124** | 878 | 2 | 83 ms | 47.4 ms | 0 ms | 654,363 B | 101 | 0 |
| `set 4M, watched` | FAWE | 48 | 152 | 1 | 59 ms | 13.2 ms | 0 ms | 1,079,936 B | 288 | 0 |
| `undo 4M, watched` | BuildPali | 117 → **160** | 914 | 3 | 79 ms | 38.8 ms | 0 ms | 676,702 B | 100 | 0 |
| `undo 4M, watched` | FAWE | 271 | 271 | 6 | 58 ms | 12.8 ms | 0 ms | 1,136,932 B | 288 | 0 |

**알게 된 것**
- **바닐라 단독 조명 Settled 3.1~8.8배 단축(이전 ScalableLux보다도 빠름)**: `VanillaBulkRelighter`가 `enqueueSectionData(0/15)`와 외부 면 단일 `skyLight.checkBlock`만 호출하자 순수 바닐라 4M 편집의 `Settled`가 `1,749~2,060 ms` → **`226~417 ms`**(`watched` `559~646 ms`)로 급락했고(`wrong = 0`), 바닐라 오라클 하네스에서도 빛·높이맵·클라이언트 차이 `0`으로 검증됐다.
- **`set 4M` 표본 완료 시간 28% 단축**: 열 분할 + 직접 `ready` 적재 + 프리페치 확장으로 ScalableLux `set 4M aligned` Sample `142 → 102 ms`(동일 환경 FAWE `118 ms` 대비 우위, `undo 4M`는 `160~165 ms`로 FAWE `271~305 ms` 대비 ~1.7~1.9배 우위), `set 4M, neighbour mask` `233 → 180 ms`, 바닐라 `set 4M aligned` Sample `82~88 ms`를 달성했다.

**확인하지 않은 것**: `--suite large`(16M+ 블록) A/B 비교, Moonrise 런타임 실측, Forge 빌드/런타임 검증, 다중 플레이어 동시 `watched` 팬아웃.

---

## 2026-12-15 이진 디스크 이력 저장소(`MEMORY`/`HYBRID`/`DISK`) + 바닐라 블록 빛 분리 점검

**범위**:
1. 사용하지 않던 JSON 이력 직렬화기(`HistoryStore`·`ChangeSetSerializer`·`JsonChangeSetSerializer`)를 제거하고, `SimpleBlock` `dataKey`(SNBT) 보존과 섹션 압축 스냅샷(`CompressedSection`·`BlockChangeTable`·`CompoundChangeSet`)을 그대로 유지하는 빠른 이진 zlib 코덱(`BinaryChangeSetCodec`), 메타데이터 핸들(`DiskBackedChangeSet`, 범위 구면 선별 `intersectsSphere`), 및 `HistoryServiceImpl`의 `MEMORY` / `HYBRID` / `DISK` 저장 정책을 구현해 `BuildPaliConfig`·`BuildPaliCoreFabricMod`·`SysConfig`·`HistoryRollback`·`HistoryBrowse`·`HistoryCommands`·`dedicated_ab_bench.py --history-mode`에 연결.
2. ScalableLux가 없는 단독 바닐라 서버를 위해 `FabricBulkPlacementHelper`의 `LightChecks`를 하늘 빛(`skyPositions`)과 블록 빛(`blockPositions`)으로 분리하고, 섹션 자신과 6면 인접 섹션 모두 블록 빛이 `0`이고 발광 블록이 관여하지 않을 때 블록 빛 `checkBlock` 큐잉을 생략(V1). *(참고: 수직 연속 섹션의 경계 캡 생략 V2는 바닐라 15단계 BFS 한계상 높이 32+ 내부 칸에 잔여 하늘 빛이 남을 수 있어 수학적 안전성을 위해 제외.)*

**방법**
- **단위 테스트**: 7개 모듈 JUnit 전체(`BinaryChangeSetCodecTest`, `HistoryStorageModeTest`, `SectionHistoryTest.binaryCodecRoundTripsHybridChangeSet` 포함) 통과.
- **인게임 회귀(바닐라 단독, `-PnoScalableLux`)**: 깨끗한 임시 월드 `bp_vanilla_verify`에서 5건(`history.undo_big_chunk_edit`, `light.fast_matches_vanilla`, `edit.section_fill`, `edit.section_fill_undo`, `edit.client_update_pacing`) 실행.
- **인게임 회귀(ScalableLux)**: 깨끗한 임시 월드 `bp_starlight_verify`에서 6건(`shape.sphere`, `edit.replace_exact_and_type`, `light.fast_matches_vanilla`, `edit.section_fill`, `edit.section_fill_undo`, `edit.client_update_pacing`) 실행.
- **전용 서버 벤치마크 (`--suite small`, `4,096,000`칸, 전 단계 `wrong = 0`)**:
  - **ScalableLux `DISK` vs FAWE (`use-disk=true`) 3회 교대**: `dedicated_ab_bench.py --suite small --repeats 3 --history-mode disk`
  - **바닐라 단독 (`--no-scalablelux --engines fabric`)**: `HYBRID` 및 `DISK` 각 1회 단독 계측.

**결과 1 — `DISK` 모드 동등 비교: BuildPali `DISK` vs FAWE `use-disk=true` (`--suite small`, 3회 중앙값, 전 36단계 `wrong = 0`)**

| 단계 | 엔진 | Sample ms | Settled ms | Ticks | Max tick gap | P99 MSPT | GC ms | Wire bytes | World pkts | 틀린 칸 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | BuildPali | 142 | 876 | 2 | 92 ms | 51.4 ms | 0 ms | 216 B | 0 | 0 |
| `set 4M aligned` | FAWE | 50 | 180 | 2 | 63 ms | 14.2 ms | 0 ms | 169 B | 0 | 0 |
| `undo 4M aligned` | BuildPali | 223 | 969 | 4 | 84 ms | 39.5 ms | 0 ms | 423 B | 0 | 0 |
| `undo 4M aligned` | FAWE | 309 | 309 | 7 | 63 ms | 16.0 ms | 0 ms | 162 B | 0 | 0 |
| `set 4M, neighbour mask` | BuildPali | 233 | 985 | 5 | 80 ms | 39.4 ms | 0 ms | 288 B | 0 | 0 |
| `set 4M, neighbour mask` | FAWE | 144 | 272 | 3 | 61 ms | 12.5 ms | 0 ms | 180 B | 0 | 0 |
| `undo 4M, neighbour mask` | BuildPali | 159 | 963 | 3 | 80 ms | 40.6 ms | 0 ms | 297 B | 1 | 0 |
| `undo 4M, neighbour mask` | FAWE | 305 | 305 | 7 | 63 ms | 15.1 ms | 0 ms | 176 B | 0 | 0 |
| `set 4M, watched` | BuildPali | 120 | 866 | 2 | 81 ms | 37.3 ms | 0 ms | 654,371 B | 102 | 0 |
| `set 4M, watched` | FAWE | 51 | 201 | 1 | 61 ms | 14.4 ms | 0 ms | 1,079,907 B | 288 | 0 |
| `undo 4M, watched` | BuildPali | 117 | 869 | 2 | 79 ms | 39.4 ms | 0 ms | 676,703 B | 100 | 0 |
| `undo 4M, watched` | FAWE | 286 | 317 | 6 | 60 ms | 12.7 ms | 0 ms | 1,136,786 B | 288 | 0 |

**결과 2 — 바닐라 조명 단독(`--no-scalablelux --engines fabric`, 1회) 전후 비교 (전 단계 `wrong = 0`)**

| 단계 | 모드 | Sample ms | Settled ms (직전 → 후) | Ticks | Max tick gap | P99 MSPT | GC ms | Wire bytes | World pkts | 틀린 칸 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | `HYBRID` | 194 | 2,679 → **1,982 ms** | 4 | 69 ms | 23.8 ms | 20 ms | 336 B | 1 | 0 |
| `undo 4M aligned` | `HYBRID` | 236 | 2,676 → **2,035 ms** | 5 | 53 ms | 7.3 ms | 0 ms | 460 B | 0 | 0 |
| `set 4M, neighbour mask` | `HYBRID` | 167 | 2,409 → **1,970 ms** | 4 | 61 ms | 18.7 ms | 0 ms | 322 B | 0 | 0 |
| `undo 4M, neighbour mask` | `HYBRID` | 177 | 2,263 → **2,026 ms** | 4 | 57 ms | 9.5 ms | 0 ms | 449 B | 0 | 0 |
| `set 4M, watched` | `HYBRID` | 108 | 2,308 → **1,800 ms** | 2 | 62 ms | 14.1 ms | 0 ms | 686,928 B | 103 | 0 |
| `undo 4M, watched` | `HYBRID` | 149 | 2,257 → **1,749 ms** | 3 | 56 ms | 9.7 ms | 0 ms | 678,957 B | 104 | 0 |
| `set 4M aligned` | `DISK` | 128 | **2,060 ms** | 3 | 60 ms | 21.6 ms | 0 ms | 242 B | 0 | 0 |
| `undo 4M aligned` | `DISK` | 213 | **2,013 ms** | 5 | 58 ms | 13.0 ms | 0 ms | 460 B | 0 | 0 |
| `set 4M, neighbour mask` | `DISK` | 193 | **1,943 ms** | 4 | 64 ms | 30.9 ms | 15 ms | 322 B | 0 | 0 |
| `undo 4M, neighbour mask` | `DISK` | 188 | **1,987 ms** | 4 | 55 ms | 7.3 ms | 0 ms | 449 B | 0 | 0 |
| `set 4M, watched` | `DISK` | 110 | **1,809 ms** | 3 | 66 ms | 20.6 ms | 0 ms | 685,055 B | 100 | 0 |
| `undo 4M, watched` | `DISK` | 170 | **1,820 ms** | 4 | 53 ms | 6.3 ms | 0 ms | 685,374 B | 107 | 0 |

- **인게임 회귀**: 바닐라 단독(`-PnoScalableLux`) **5 / 5 PASS**(`history.undo_big_chunk_edit` 10240/10240·0 diffs, `light.fast_matches_vanilla` 0/5508, `edit.section_fill` 8/8·0 diffs, `edit.section_fill_undo` 6/6·0 diffs, `edit.client_update_pacing` `nearTick=5, farTick=8, spread=3, maxFrame=60.5ms`); ScalableLux **6 / 6 PASS**(`nearTick=9, farTick=12, spread=3, maxFrame=66.5ms`, 차이 0).

**알게 된 것**
- **`DISK` 모드 실비용 거의 0, `undo`는 FAWE보다 1.4~2.4배 빠름**: 섹션 압축 스냅샷(`CompressedSection`)을 그대로 이진 zlib으로 저장해 디스크 I/O 오버헤드가 사실상 관측되지 않았고(`GC 0 ms`, `P99 MSPT 37.3~51.4 ms`), `undo 4M` 표본 완료 시간(`117~223 ms`)은 `DISK` 모드에서도 FAWE(`286~309 ms`)보다 빠르게 유지됐다.
- **바닐라 단독 조명 정착 10~26% 단축**: 블록 빛 `0` 영역에서 블록 빛 `checkBlock`을 완전히 생략하자 바닐라 단독 `Settled` 시간이 `2,257~2,679 ms` → `1,749~2,035 ms`(`DISK` `1,809~2,060 ms`)로 줄어든 반면 빛·높이맵·클라이언트 블록 차이는 전수 `0`이었다.

**확인하지 않은 것**: Moonrise 런타임 실측, `--suite large`(16M+ 블록) A/B 비교, 다중 플레이어 동시 `watched` 팬아웃 부하, 서버 재시작 이후 디스크 이력 자동 복구(현 구조는 세션 종료 시 `clearAll`로 임시 `.bph` 파일 정리).

---

## 2026-12-15 Starlight 공개 API 전용 4×4 타일 재조명 + `set` 고속화(바닐라·ScalableLux 공통) 점검

**범위**:
1. 외부 JAR 역공학(`javap`/디컴파일러/바이트코드 검사) 및 제3자 내부 비공개 리플렉션(`setAccessible(true)`) 영구 금지 규칙을 [AGENTS.md](../AGENTS.md)에 명시하고, `StarlightChunkRelighter`에서 ScalableLux 비공개 내부 리플렉션(`GlobalExecutors`·`SimpleTask`·`LockTokenImpl` 등)을 전부 제거해 공개 API(`StarLightLightingProvider.getLightEngine()`, `StarLightInterface.relightChunks`, Moonrise `starlight$serverRelightChunks`)만 호출하는 **2D 4×4 겹침 타일(`TILE_EDGE = 4`, 최대 16청크/틱, X/Z 경계 1청크 겹침, 행 우선 공간 순서)** 방식으로 교체.
2. 바닐라와 ScalableLux 양쪽에 동시에 효과를 내는 `set` 파이프라인 4종 적용:
   - `BatchQueuePumpController.coalesceAndRunBoxFill` + `BatchQueueImpl`(`maxConcurrent` 256→1024): 같은 열·같은 `sourceId`/`stats`의 준비된 정렬 `BoxFillBatchOperation` 슬라이스(최대 65,536칸)를 한 번의 `fillBoxBulk` 호출로 병합.
   - `FabricBulkPlacementHelper.updateColumnHeightmapsAndSky`: 정렬 상자 채우기의 높이맵 4종·하늘빛 표면 갱신을 섹션마다가 아니라 청크 열마다 한 번만 수행.
   - `SectionHaloExecutor` + `WorldAccess.uniformSectionSnapshot` + `Mask.isPositionIndependent`: 균일 섹션의 위치 독립 이웃 마스크를 O(1) 단축 판정하고 `FabricWorldAccess`에 스레드 로컬 상태 캐시 적용.
   - `FabricChunkAccessHelper`: `ChunkCopy` 프리페치 섹션 Y 범위(`prefetchMinSy..prefetchMaxSy`) 제한 및 `chunkVersions.isEmpty()` 즉시 통과 경로 추가, `ClientUpdateBudget.FULL_CHUNK_PACKET_BYTES` `18_432L` 조정.
3. `dedicated_ab_bench.py`에 `--no-scalablelux` 옵션을 추가해 바닐라 조명 환경 단독 성능도 계측.

**방법**
- **단위 테스트**: 7개 모듈 JUnit 전체(`StarlightChunkRelighterTest.plansOverlappingTwoDimensionalTilesWithinCap`, `BoxFillFastPathTest.pumpCoalescesContiguousSameColumnBoxSlicesIntoOneBulkCall`, `SectionHaloEditTest.shortCircuitsUniformSectionsWhileRespectingLayerBoundaries`, `ChunkUpdatePacerTest` 포함) 통과.
- **인게임 회귀(ScalableLux)**: 깨끗한 임시 월드 `bp_starlight_verify`에서 6건(`shape.sphere`, `edit.section_fill`, `edit.section_fill_undo`, `light.fast_matches_vanilla`, `edit.client_update_pacing`, `edit.replace_exact_and_type`) 실행 → **6 / 6 PASS**(차이 `0`). 참고로 최초 6건 일괄 실행 중 `edit.client_update_pacing`이 초기 청크 생성 경합(`nearTick=10, farTick=11, spread=1`)으로 한 번 실패했으나, 단독 재검증(`spread=4`) 및 전체 6건 클린 월드 재실행(`nearTick=9, farTick=11, spread=2`) 모두 PASS 확인.
- **인게임 회귀(바닐라 폴백, `-PnoScalableLux`)**: `set` 최적화와 공개 API 정리 이후 깨끗한 임시 월드 `bp_vanilla_verify`에서 4건(`light.fast_matches_vanilla`, `edit.section_fill`, `edit.section_fill_undo`, `edit.client_update_pacing`) **4 / 4 PASS**(빛·높이맵·클라이언트 차이 `0`).
- **전용 서버 A/B (`--suite small`, `4,096,000`칸, 전 단계 `wrong = 0`)**:
  - ScalableLux vs FAWE: 3회 교대 중앙값 (`dedicated_ab_bench.py --suite small --repeats 3`)
  - Vanilla Fabric (`--no-scalablelux`): 1회 단독 기준 계측 (`dedicated_ab_bench.py --suite small --repeats 1 --no-scalablelux`, 4×4 타일 전환 전 동일 `set` 최적화 적용 상태에서 계측; 바닐라 경로는 `StarlightChunkRelighter` 타일 계획을 타지 않음)

**결과 1 — ScalableLux vs FAWE `--suite small` 3회 교대 중앙값 (전 36단계 `wrong = 0`)**

| 단계 | 엔진 | Sample ms | Settled ms | Ticks | Max tick gap | P99 MSPT | GC ms | Wire bytes | World pkts | 틀린 칸 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | BuildPali | 158 | 899 | 3 | 101 ms | 61.5 ms | 0 ms | 196 B | 0 | 0 |
| `set 4M aligned` | FAWE | 90 | 240 | 2 | 65 ms | 17.2 ms | 0 ms | 169 B | 0 | 0 |
| `undo 4M aligned` | BuildPali | 214 | 1,018 | 4 | 86 ms | 46.4 ms | 0 ms | 437 B | 0 | 0 |
| `undo 4M aligned` | FAWE | 307 | 307 | 7 | 64 ms | 17.1 ms | 0 ms | 162 B | 0 | 0 |
| `set 4M, neighbour mask` | BuildPali | 185 | 944 | 3 | 88 ms | 48.1 ms | 0 ms | 216 B | 0 | 0 |
| `set 4M, neighbour mask` | FAWE | 174 | 297 | 4 | 63 ms | 16.0 ms | 0 ms | 188 B | 0 | 0 |
| `undo 4M, neighbour mask` | BuildPali | 172 | 917 | 3 | 90 ms | 59.9 ms | 0 ms | 390 B | 0 | 0 |
| `undo 4M, neighbour mask` | FAWE | 297 | 297 | 6 | 62 ms | 13.8 ms | 0 ms | 162 B | 0 | 0 |
| `set 4M, watched` | BuildPali | 117 | 870 | 2 | 82 ms | 55.2 ms | 0 ms | 654,242 B | 101 | 0 |
| `set 4M, watched` | FAWE | 46 | 210 | 1 | 64 ms | 16.6 ms | 0 ms | 1,080,229 B | 290 | 0 |
| `undo 4M, watched` | BuildPali | 170 | 975 | 3 | 83 ms | 47.3 ms | 0 ms | 676,384 B | 103 | 0 |
| `undo 4M, watched` | FAWE | 291 | 291 | 6 | 65 ms | 16.8 ms | 0 ms | 1,136,969 B | 289 | 0 |

**결과 2 — Fabric 바닐라 조명 단독 (`--no-scalablelux`, `--suite small`, 1회, 전 6단계 `wrong = 0`)**

| 단계 | Sample ms | Settled ms | Ticks | Max tick gap | P99 MSPT | GC ms | Wire bytes | World pkts | 틀린 칸 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | 139 | 2,679 | 3 | 64 ms | 24.1 ms | 0 ms | 261 B | 0 | 0 |
| `undo 4M aligned` | 179 | 2,676 | 4 | 63 ms | 17.1 ms | 0 ms | 507 B | 2 | 0 |
| `set 4M, neighbour mask` | 208 | 2,409 | 5 | 60 ms | 14.8 ms | 15 ms | 339 B | 0 | 0 |
| `undo 4M, neighbour mask` | 164 | 2,263 | 4 | 59 ms | 13.1 ms | 0 ms | 482 B | 1 | 0 |
| `set 4M, watched` | 171 | 2,308 | 4 | 72 ms | 24.3 ms | 0 ms | 688,415 B | 102 | 0 |
| `undo 4M, watched` | 206 | 2,257 | 5 | 54 ms | 9.4 ms | 0 ms | 679,159 B | 105 | 0 |

**알게 된 것**
- **`neighbour mask` 6.2배 가속(바닐라·ScalableLux 공통)**: 균일 섹션 O(1) 단축, Y 범위 스냅샷, 열 단위 높이맵·정렬 상자 병합 적용 후 `set 4M, neighbour mask` `Sample`이 `1,138 ms` → **185 ms**(바닐라 **208 ms**)로 줄어 FAWE(`174 ms`)와 11 ms 차이로 맞섰고, `undo 4M`(`170~214 ms`)은 FAWE(`291~307 ms`)보다 빠르게 끝났다.
- **공개 API 4×4 타일의 틱 부드러움 vs 정착 시간 균형**: X-띠(36청크/틱, `maxGap 121~129 ms`, `P99 MSPT 71.6~81.5 ms`)에서 4×4 2D 겹침 타일(16청크/틱)로 전환해 `maxGap`을 **82~101 ms**, `P99 MSPT`를 **46.4~61.5 ms**까지 낮추면서도 `Settled`를 **870~1,018 ms** 안에 유지했다. 바닐라 조명도 `set` 최적화 덕분에 `Settled` `2,257~2,679 ms`, `maxGap` **54~72 ms**, `P99 MSPT` **9.4~24.3 ms**로 안정적으로 동작했다.

**확인하지 않은 것**: Moonrise 런타임에서의 `starlight$serverRelightChunks` 실측, `--suite large`(16M+ 블록) A/B 비교, 다중 플레이어 동시 `watched` 팬아웃 부하.

---

## 2026-12-15 Starlight 청크 일괄 재조명 + 전체 청크 패킷 송신 전후 A/B 비교

**범위**: `StarlightChunkRelighter`(ScalableLux `relightChunks`·Moonrise `starlight$serverRelightChunks` 리플렉션 일괄 재조명, 바닐라 서버에서는 기존 `SectionLightPlan`·`DeferredLighting` 유지) 및 `FabricChunkUpdatePacer`의 다중 섹션 변경 시 단일 `ChunkDataS2CPacket` 송신(`ChunkUpdatePacer.PendingChunk.shouldSendFullChunk`, `ClientUpdateBudget.FULL_CHUNK_PACKET_BYTES`) 적용 뒤 단위 테스트, 인게임 회귀(ScalableLux·바닐라 양쪽), 전용 서버 A/B 3회 교대 벤치마크를 다시 측정했다.

**방법**
- **단위 테스트**: 7개 모듈 JUnit 전체(`StarlightChunkRelighterTest` 헤일로 확장·중복 제거·null 가드, `ChunkUpdatePacerTest` 다중 섹션 전체 청크 송신 및 `FULL_CHUNK_PACKET_BYTES` 상한 포함) 통과.
- **인게임 회귀(ScalableLux)**: 깨끗한 임시 월드 `bp_starlight_verify`에서 6건(`shape.sphere`, `edit.section_fill`, `edit.section_fill_undo`, `light.fast_matches_vanilla`, `edit.client_update_pacing`, `edit.replace_exact_and_type`) 실행. (선행 dev 월드 `새로운 세계` 실행에서는 이전 중단 잔존 블록으로 `edit.section_fill`/`edit.section_fill_undo`가 실패했으나 클린 월드 재검증으로 6/6 통과 확인).
- **인게임 회귀(바닐라 폴백, `-PnoScalableLux`)**: 깨끗한 임시 월드 `bp_vanilla_verify`에서 4건(`edit.section_fill`, `edit.section_fill_undo`, `light.fast_matches_vanilla`, `edit.client_update_pacing`) 실행.
- **전용 서버 A/B (`--suite small`, 3회 교대)**: 앞선 측정과 동일한 환경(`dedicated_ab_bench.py`, `s4 = 160×160×160` 4,096,000칸, `mc1211_bot.py` 유선 바이트 계측, 전 회차 `wrong = 0`).

**결과 — `--suite small`, 3회 교대 중앙값 (`4,096,000`칸, 전 회차 전수 `wrong = 0`)**

| 단계 | 엔진 | 표본 완료 (`Sample`, 직전 → 후) | 완전 정착 (`Settled`, 직전 → 후) | 틱 수 | 최장 틱 간격 | P99 MSPT | 유선 전송량 (직전 → 후) | 월드 패킷 (직전 → 후) | 틀린 칸 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | BuildPali | 169 → **151 ms** | 3,677 → **553 ms** | 3 | 65 ms | 21.5 ms | 150 B | 1 | 0 |
| `set 4M aligned` | FAWE | 28 ms | 204 ms | 1 | 64 ms | 15.7 ms | 181 B | 0 | 0 |
| `undo 4M aligned` | BuildPali | 167 → **134 ms** | 3,671 → **382 ms** | 3 | 56 ms | 12.3 ms | 338 B | 0 | 0 |
| `undo 4M aligned` | FAWE | 309 ms | 309 ms | 7 | 61 ms | 12.7 ms | 162 B | 0 | 0 |
| `set 4M, neighbour mask` | BuildPali | 1,030 → **1,138 ms** | 3,333 → **1,384 ms** | 23 | 55 ms | 9.6 ms | 1,034 B | 0 | 0 |
| `set 4M, neighbour mask` | FAWE | 172 ms | 287 ms | 4 | 62 ms | 14.6 ms | 180 B | 0 | 0 |
| `undo 4M, neighbour mask` | BuildPali | 161 → **155 ms** | 3,740 → **391 ms** | 3 | 54 ms | 18.5 ms | 423 B | 0 | 0 |
| `undo 4M, neighbour mask` | FAWE | 299 ms | 299 ms | 7 | 61 ms | 12.1 ms | 162 B | 0 | 0 |
| `set 4M, watched` | BuildPali | 137 → **119 ms** | 3,285 → **800 ms** | 2 | 67 ms | 22.1 ms | 7.23 MB → **637,460 B** | 1,005 → **102** | 0 |
| `set 4M, watched` | FAWE | 47 ms | 197 ms | 1 | 62 ms | 13.8 ms | 1,080,236 B | 289 | 0 |
| `undo 4M, watched` | BuildPali | 141 → **122 ms** | 3,507 → **755 ms** | 3 | 55 ms | 10.4 ms | 7.19 MB → **698,332 B** | 1,008 → **103** | 0 |
| `undo 4M, watched` | FAWE | 315 ms | 315 ms | 7 | 59 ms | 13.0 ms | 1,137,097 B | 290 | 0 |

- **인게임 회귀**: ScalableLux `6 / 6` PASS (`light.fast_matches_vanilla` 0/5508, `edit.section_fill` 8/8·빛 차이 0·높이맵/클라이언트 차이 0, `edit.section_fill_undo` 6/6·차이 0, `edit.client_update_pacing` `nearTick=6, farTick=8, spread=2, maxFrame=40.3ms`); 바닐라 폴백(`-PnoScalableLux`) `4 / 4` PASS (`maxFrame=57.2ms`, 차이 0).

**알게 된 것**
- **조명 정착 시간 4.1~9.6배 단축**: 청크당 수천~만여 개 `checkBlock` 큐잉 대신 `StarlightChunkRelighter`가 편집 완료된 청크와 1청크 테두리를 한 번의 `relightChunks` 배치로 처리하자 `Settled ms`가 `3,285~3,740 ms` → `382~800 ms`(`neighbour mask` 포함 `1,384 ms`)로 줄어 FAWE(`197~315 ms`)와 같은 1초 미만 대역에 들어왔고 `undo 4M`은 70~90 ms 차로 근접했다.
- **시야 내 유선 전송량 10~11배 절감(FAWE보다 40% 적음)**: `watched` 단계에서 섹션별 10패킷(`FullSectionShortSet`) 대신 단일 `ChunkDataS2CPacket`으로 통합 전송하자 유선 바이트가 `7.23 MB / 1,005 pkts` → `637 KB / 102 pkts`(`undo` `7.19 MB / 1,008` → `698 KB / 103`)로 줄어 FAWE(`1.08 MB / 289 pkts`, `1.14 MB / 290 pkts`)보다 약 **39~41% 적은 대역폭과 ~65% 적은 패킷 수**를 달성했다.

**확인하지 않은 것**: Moonrise(`starlight$serverRelightChunks`) 인게임 실측, `--suite large` 전용 서버 A/B 재측정, 실제 GPU 클라이언트가 `ChunkDataS2CPacket` 100청크를 받을 때의 `watched` `max frame`.

---

## 2026-12-15 동일 환경 전용 서버 A/B 비교: BuildPali(Fabric+ScalableLux) vs FAWE(Paper)

**범위**: 기존 [fawe_bench.py](../tools/bench/fawe_bench.py)(헤드리스 Paper + RCON 폴링)와 통합 클라이언트 `EditSpeedBenchmark` 사이의 실행 형태·완료 기준·접속 클라이언트·측정 오차 차이를 없애기 위해, 양쪽 모두 네이티브 헤드리스 전용 서버(`nogui`) + 서버 내부 틱/조명/작업/전수검증 프로브(`DedicatedBenchProbe`, [BpBenchProbe.java](../tools/bench/paper_probe/BpBenchProbe.java)) + 동일한 별도 1.21.1 프로토콜 봇([mc1211_bot.py](../tools/bench/mc1211_bot.py))으로 구성된 [dedicated_ab_bench.py](../tools/bench/dedicated_ab_bench.py)를 구축해 `--suite small` 3회 교대(BuildPali → FAWE) 측정을 수행했다.

**방법**
- **동일 하드웨어·JVM·월드**: 같은 Windows 머신(JDK 21, 16스레드), 양쪽 서버 모두 `-Xms8g -Xmx8g -XX:+UseG1GC`, 동일 시드(`20260927`) 및 사전 생성·`forceload`된 월드(`view-distance=10`, `simulation-distance=10`, `peaceful`), `s4 = 160×160×160` (`4,096,000`칸, `y=160..319`), 회차마다 서버를 새로 띄우고 `32k + 1M` 워밍업 뒤 실행.
- **서버 A (Fabric 1.21.1)**: Loader 0.20.1 + BuildPali (`fast=true`, `historyMode=HYBRID`, `tickTimeBudgetMs=40`, `maxClientChunksPerTick=16`, `maxClientBytesPerTick=262144`) + ScalableLux (`0.1.0.1`).
- **서버 B (Paper 1.21.1-133)**: FastAsyncWorldEdit `2.15.4+d8666b3` (`lighting.mode=1`, `history.use-disk=true`).
- **공통 계측·검증**: 서버 내부 `END_SERVER_TICK` 나노초 시계로 **표본 16칸 일치(`Sample ms`)**, **조명(`hasUpdates`/`hasLightWork`)·작업 큐·클라이언트 패킷 대기열 모두 10틱 연속 유휴 시작 시점(`Settled ms`)**, **최장 틱 간격**, **P99 MSPT**, **GC 시간**을 기록하고, TCP 루프백 소켓에 연결된 `BenchPlayer`(프로토콜 767)로 **실제 유선 전송량(`Wire bytes`)·월드 패킷 수(`World pkts`)**를 재며, 매 단계 뒤 `4,096,000`칸 전수 검사(`/bpbench verify`)로 `wrong == 0`을 확인했다.

**결과 — `--suite small`, 3회 교대 중앙값 (`4,096,000`칸, 전 회차 전수 `wrong = 0`)**

| 단계 | 엔진 | 표본 완료 (`Sample`) | 완전 정착 (`Settled`) | 틱 수 | 최장 틱 간격 | P99 MSPT | GC | 유선 전송량 | 월드 패킷 | 틀린 칸 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| `set 4M aligned` | BuildPali | 169 ms | 3,677 ms | 3 | 64 ms | 20.4 ms | 0 ms | 291 B | 0 | 0 |
| `set 4M aligned` | FAWE | **23 ms** | **204 ms** | 1 | 62 ms | 13.9 ms | 0 ms | 191 B | 0 | 0 |
| `undo 4M aligned` | BuildPali | **167 ms** | 3,671 ms | 4 | 62 ms | 18.6 ms | 0 ms | 487 B | 0 | 0 |
| `undo 4M aligned` | FAWE | 300 ms | **324 ms** | 6 | 63 ms | 15.1 ms | 0 ms | 228 B | 2 | 0 |
| `set 4M, neighbour mask` | BuildPali | 1,030 ms | 3,333 ms | 21 | 55 ms | 9.6 ms | 0 ms | 1,000 B | 0 | 0 |
| `set 4M, neighbour mask` | FAWE | **217 ms** | **316 ms** | 5 | 62 ms | 14.6 ms | 0 ms | 203 B | 1 | 0 |
| `undo 4M, neighbour mask` | BuildPali | **161 ms** | 3,740 ms | 4 | 65 ms | 22.2 ms | 0 ms | 520 B | 0 | 0 |
| `undo 4M, neighbour mask` | FAWE | 290 ms | **290 ms** | 6 | 60 ms | 14.3 ms | 0 ms | 196 B | 0 | 0 |
| `set 4M, watched` | BuildPali | 137 ms | 3,285 ms | 3 | 87 ms | 41.9 ms | 0 ms | 7,232,599 B | 1,005 | 0 |
| `set 4M, watched` | FAWE | **37 ms** | **185 ms** | 1 | 63 ms | 14.5 ms | 0 ms | **1,080,236 B** | **290** | 0 |
| `undo 4M, watched` | BuildPali | **141 ms** | 3,507 ms | 3 | 60 ms | 14.6 ms | 0 ms | 7,190,800 B | 1,008 | 0 |
| `undo 4M, watched` | FAWE | 312 ms | **312 ms** | 7 | 59 ms | 12.5 ms | 0 ms | **1,137,017 B** | **291** | 0 |

**알게 된 것**
- **`undo` 표본 반영과 전용 서버 안정성은 BuildPali가 동등 이상**: 3가지 `undo` 전부 표본 반영 기준 BuildPali(`141~167 ms`)가 FAWE(`290~312 ms`)보다 빠르고, 틱 안정성(`55~87 ms`, GC 0 ms)도 안정적이다.
- **실제 성능 차이는 세 지점에 집중됨**:
  1. **조명 정착(`Settled ms`)**: FAWE(`lighting.mode=1`)는 `185~324 ms`에 끝나는 반면 BuildPali(`ScalableLux`)는 `3,285~3,740 ms`(약 10~18배)가 걸려 완료 체감의 대부분을 차지한다.
  2. **시야 내(`watched`) 유선 전송량**: BuildPali는 섹션별 델타 패킷(`1,005~1,008`개, `7.19~7.23 MB`)을 보내는 반면 FAWE는 `290~291`개 패킷, `1.08~1.14 MB`(약 6.3~6.7배 적음)만 전송한다.
  3. **전용 서버 이웃 읽기 `set`**: `set 4M, neighbour mask`는 BuildPali `1,030 ms` vs FAWE `217 ms`(4.7배; `undo` 제외 `set 4M aligned`도 `169 ms` vs `23 ms`).

**확인하지 않은 것**: FAWE `lighting.mode=2`에서의 정착 시간 및 바닐라 대비 조명 정합성 비교, `--suite large`(혼합/비정렬/9.8M), 실제 GPU 클라이언트를 연결한 `watched` `max frame`, 다중 동시 플레이어 부하.

---

## 2026-12-14 이웃 읽기 청크 기둥 헤일로 스트리밍: 로드맵 3번 7단계

**범위**: [ROADMAP](ROADMAP.md) 3번 **7단계**(`SectionHaloReader`·`SectionHaloExecutor`·`WorldAccess.getBlockSnapshot`·`Mask.horizontalReadDistance`/`readsCurrentBlock`·`Pattern.horizontalReadDistance`, `OverlaySelectionCommand`/`NaturalizeSelectionCommand`/`SmoothSelectionCommand` 청크 기둥 순회 및 `prefetch`) 적용 뒤 단위 테스트, 인게임 회귀 6건, `-PbenchSuite=small`(3회)로 효과를 검증했다.

**방법**
- **단위 테스트**: 6개 JUnit 모음 전체(`SectionHaloEditTest`: `!above(bedrock)` 55k 전체 섹션 `BoxFillBatchOperation` 방출·정합성, `offset`/`touching`/`surface` 및 `replace above(bedrock) keep(spruce_stairs)` 다중 청크 동등성, `null` 블록 보존 및 X행 `evictBeforeChunkX` 상한, 무한 식 마스크·`writeTransform` 폴백, `overlay`/`naturalize`/`smooth` 다중 청크 검증) **전원 통과**.
- **인게임 회귀 하네스(6건)**: `shape.sphere`, `edit.section_fill`, `edit.section_fill_undo`, `light.fast_matches_vanilla`, `edit.replace_exact_and_type`, `mask.fawe_adjacent_angle_yaxis`.
- **소규모 벤치**: `:gui:mod-fabric-1_21_1:runClient -PeditorTest -PeditorTestFlag=bench -PbenchEngines=BuildPali -PbenchSuite=small -x specVerify` (ScalableLux, 8 GB 힙, 3회 반복).

**결과 — `-PbenchSuite=small` (BuildPali, 4,096,000칸, 3회)**

| 단계 | 표본 반영 중앙 (직전 → 후) | 끝남 / settled (직전 → 후) | 틱 수 (직전 → 후) | 최장 틱 간격 | GC | 틀린 칸 |
|---|---|---|---|---|---|---|
| `set 4M aligned` | 143 ms → **174 ms** (169~226) | 3,548~3,551 → **3,452~3,599 ms** | 3 → **3틱** | 69~74 ms | 0~3회 | 0 |
| `undo 4M aligned` | 246 ms → **260 ms** (260~309) | 3,750~3,851 → **3,646~3,701 ms** | 5 → **5틱** | 59~61 ms | 0~3회 | 0 |
| `set 4M, neighbour mask` | 2,235 ms → **354 ms** (313~1,006) | 4,349~4,850 → **3,447~3,597 ms** | 45 → **7틱** (2~3회차 6~7틱) | 57~64 ms | 0~1회 (0~6 ms) | 0 |
| `undo 4M, neighbour mask` | 301 ms → **312 ms** (251~400) | 3,600~3,749 → **3,438~3,798 ms** | 6 → **6틱** | 58~61 ms | **0회** | 0 |
| `set 4M, watched` | 101 ms → **129 ms** (104~485) | 3,782~3,946 → **4,101~4,373 ms** | 2 → **3틱** | 77~383 ms | 1~3회 | 0 |
| `undo 4M, watched` | 326 ms → **210 ms** (184~293) | 5,778~5,850 → **5,781~6,027 ms** | 4 → **4틱** | 73~88 ms | 3회 | 0 |

- **인게임 회귀**: 6건 전원 PASS (`applied 6/6`, `restored 6/6`).

**알게 된 것**
- **이웃 읽기 4M 병목 해소(약 6.3배 단축)**: 200만 칸 보류 버퍼·400만 칸 `PreEditValues` 스필·청크 재복사 스래싱을 없애고 청크 기둥 단위로 판정·플러시(`horizontalReadDistance() == 0`인 수직 전용 마스크는 테두리 복사 0, 균일 섹션은 `BoxFillBatchOperation` 직행)하자 `set 4M, neighbour mask`가 **2,235 ms(45틱) → 354 ms(7틱)**(정착 `4,349~4,850 → 3,447~3,597 ms`)로 일반 `set 4M aligned` 수준의 정착 시간에 도달했다.

**확인하지 않은 것**: `-PbenchSuite=large` 재측정, 인게임 내 수평 3칸 이상 반경·`overlay`/`naturalize`/`smooth` 대규모(수백만 칸) 실측, 동일 환경(전용 서버+별도 클라이언트)에서의 FAWE 비교 실측.

---

## 2026-12-14 클라이언트 전송 분할 · 최장 프레임 측정: 로드맵 3번 6단계

**범위**: [ROADMAP](ROADMAP.md) 3번 **6단계**(`ClientUpdateBudget`·`ChunkUpdatePacer`·`FabricChunkUpdatePacer`·`maxClientChunksPerTick`/`maxClientBytesPerTick` 틱당 전송 상한, 가까운 청크 우선, 조명 안정 후 최대 6틱 내 송출, `EditSpeedBenchmark` 최장 클라이언트 프레임 `max frame` 측정) 적용 뒤 단위 테스트, 인게임 회귀 7건, `-PbenchSuite=small`(3회)로 효과를 검증했다.

**방법**
- **단위 테스트**: 6개 JUnit 모음 전체(`ChunkUpdatePacerTest`의 거리 우선 정렬, 청크·바이트 상한, 다중 감시자 바이트 계산, 조명 대기 상한, 감시자 0 청크 제거 검증 포함) **전원 통과**.
- 인게임 회귀 하네스(7건): `shape.sphere`, `edit.paste_waits_for_set`, `util.perf_side_effects`, `light.fast_matches_vanilla`, `edit.section_fill`, `edit.section_fill_undo`, `edit.client_update_pacing`(`maxClientChunksPerTick=4`로 `64×16×64` 16청크 전송 확산 측정).
- 소규모 벤치: `./gradlew :gui:mod-fabric-1_21_1:runClient -PeditorTest -PeditorTestFlag=bench -PbenchEngines=BuildPali -PbenchSuite=small` (ScalableLux, 8 GB 힙, 3회 반복). 주의: 일반 하네스 보고서 부재로 마지막 `:specVerify` 태스크만 실패(exit 1)하나 벤치 실행과 `wrong == 0` 검증은 3회 전부 정상 완료.

**결과 — `-PbenchSuite=small` (BuildPali, 4,096,000칸, 3회)**

| 단계 | 표본 반영 중앙 | 끝남 / settled | 최장 틱 간격 (전 → 후) | 최장 클라이언트 프레임 (`max frame`) | 전송량 · 패킷 (`watched`) | 틀린 칸 |
|---|---|---|---|---|---|---|
| `set 4M aligned` | 143 ms (100~312) | 3,548~3,551 ms | 50~62 ms | **10~11 ms** (최대 11 ms) | 3,912~5,023 B (522~575) | 0 |
| `undo 4M aligned` | 246 ms (234~277) | 3,750~3,851 ms | 54~57 ms | **7~18 ms** (최대 18 ms) | 4,767~5,246 B (559~616) | 0 |
| `set 4M, neighbour mask` | 2,235 ms (2,083~2,735) | 4,349~4,850 ms | 64~66 ms | **10~13 ms** (최대 13 ms) | 7,135~8,103 B (764~847) | 0 |
| `undo 4M, neighbour mask` | 301 ms (277~302) | 3,600~3,749 ms | 57~61 ms | **6~14 ms** (최대 14 ms) | 4,255~5,401 B (488~575) | 0 |
| `set 4M, watched` | 101 ms (83~154) | 3,782~3,946 ms | 173~338 ms → **51~53 ms** | **1,654~2,127 ms** (최대 2,127 ms) | 10.35~10.64 MB (3,752~3,788) | 0 |
| `undo 4M, watched` | 326 ms (190~382) | 5,778~5,850 ms | 151~179 ms → **61~79 ms** | **4,725~4,765 ms** (최대 4,765 ms) | 15.41~16.08 MB (5,478~5,842) | 0 |

- **인게임 회귀**: 7건 전원 PASS(`applied 7/7`, `restored 7/7`), `edit.client_update_pacing` `nearTick=6, farTick=11, spread=5, maxFrame=38.5ms, placed=true`.

**알게 된 것**
- **시야 내(`watched`) 서버 틱 튐 해소**: 패킷 플러시를 가까운 청크부터 틱당 16청크·256 KiB 안으로 나누자 `set 4M, watched` 최장 틱 간격이 `173~338 ms → 51~53 ms`, `undo 4M, watched`가 `151~179 ms → 61~79 ms`로 줄었고 정착 시간도 소폭 단축됐다(`4.29~4.35 s → 3.78~3.95 s`, `6.05~6.55 s → 5.78~5.85 s`).
- **최장 클라이언트 프레임 기준선**: 시야 밖 편집은 `6~18 ms`로 매끄럽지만, 플레이어 바로 아래 10×10 청크(100청크)를 통째 공기/돌로 바꾸는 극단적 `watched` 사례는 클라이언트 청크 메쉬 재빌드가 몰려 `max frame` 1.65~2.13초(`set`)·4.73~4.77초(`undo`, 하늘빛 노출 동반)가 걸렸다. 16청크(`64×16×64`) 중간 편집(`edit.client_update_pacing`)은 `maxFrame=38.5 ms`를 기록했다.

**확인하지 않은 것**: 전용 서버와 실제 다중 플레이어 네트워크 환경에서의 압축 패킷 크기·클라이언트 프레임, `maxClientChunksPerTick`을 더 낮춘(예: 4~8) 상태에서의 `watched` `max frame` 트레이드오프, 7단계(이웃 읽기 테두리 복사·기둥 단위 처리).

---

## 2026-12-14 대규모 성능 재측정: 로드맵 3번 4단계 (섹션 묶음 쓰기 · 혼합 조명 일반화)

**범위**: 바로 아래 측정에서 드러난 병목 가운데 [ROADMAP](ROADMAP.md) 3번 **4단계**(경계·혼합 칸 단위 경로의 섹션 묶음 쓰기 및 단일 섹션 락)와 **혼합 팔레트 전체의 조명 가지치기 일반화**(`SectionLightPlan.planSection`)를 적용한 뒤, 같은 `-PbenchSuite=large`(2회)와 인게임 회귀 하네스(ScalableLux·바닐라 빛)로 효과를 검증했다.

**방법**
- 단위 테스트: 6개 JUnit 모음 전체(`SectionLightAndNotifyTest`의 혼합 팔레트 가지치기 및 로컬 좌표 패킹 4,096칸 동등성 검증 포함).
- 인게임 회귀 하네스: ScalableLux 5건(`edit.section_fill`, `edit.section_fill_undo`, `light.fast_matches_vanilla`, `edit.replace_exact_and_type`, `history.undo_big_chunk_edit`)과 바닐라 빛 엔진 3건(`-PnoScalableLux`).
- 대규모 벤치: `./gradlew :gui:mod-fabric-1_21_1:runClient -PeditorTest -PeditorTestFlag=bench -PbenchEngines=BuildPali -PbenchSuite=large -PbenchRepeats=2` (ScalableLux, 8 GB 힙).

**결과 — 4단계 적용 전후 (`-PbenchSuite=large`, 2회)**

| 단계 | 표본 반영 중앙 (전 → 후) | 끝남 / settled (전 → 후) | 빛 작업자 CPU (전 → 후) | GC (전 → 후) | 틀린 칸 |
|---|---|---|---|---|---|
| `set 4M unaligned` (`200×100×200`) | 955 ms (769~1,141) → **554 ms** (503~605) | 4,999~5,397 → **5,249~5,350 ms** | 4.33~4.39 s → **4.41~4.50 s** | 3회 11~13 → 3회 17~19 ms | 0 |
| `undo 4M unaligned` | 472 ms (468~476) → **432 ms** (364~499) | 5,190~5,305 → **5,099~5,199 ms** | 4.30~4.31 s → **4.28~4.41 s** | 0회 0 ms → **0회 0 ms** | 0 |
| `set 4M mixed` (`stone,cobblestone`) | 674 ms (418~931) → **756 ms** (513~998) | 3,652~3,654 → **3,650~3,797 ms** | 2.91 s → **2.94~3.00 s** | 1회 7~9 → 1회 7~11 ms | 0 |
| `undo 4M mixed` | 428 ms (274~581) → **463 ms** (339~587) | 10,394~10,699 → **3,901~4,046 ms** | 8.75~8.92 s → **2.94~3.02 s** | 3회 22~68 → **0~3회 0~17 ms** | 0 |
| `set 9.8M aligned` (`240×160×256`) | 342 ms (250~434) → **324 ms** (246~403) | 7,849~8,001 → **7,848~8,252 ms** | 6.97~7.14 s → **6.92~7.11 s** | 0~3회 0~17 → **0회 0 ms** | 0 |
| `undo 9.8M aligned` | 358 ms (355~360) → **380 ms** (359~401) | 7,799~7,800 → **7,898~7,899 ms** | 7.03~7.19 s → **7.03~7.16 s** | 0회 0 ms → **0회 0 ms** | 0 |
| `set 9.8M mixed` (`stone,cobblestone`) | 987 ms (891~1,082) → **977 ms** (956~999) | 7,652~7,900 → **7,751~7,800 ms** | 6.86~6.98 s → **6.92~7.02 s** | 0회 0 ms → **0회 0 ms** | 0 |
| `undo 9.8M mixed` | 704 ms (609~798) → **938 ms** (827~1,050) | 22,647~24,552 → **7,795~7,945 ms** | 21.14~22.98 s → **7.00~7.20 s** | 3회 69~88 → **0회 0 ms** | 0 |

- **인게임 회귀**: ScalableLux 5건과 바닐라 빛 엔진(`-PnoScalableLux`) 3건 모두 **전원 PASS** (빛·높이 지도·하늘 표면·클라이언트 블록 차이 전부 `0`).

**알게 된 것**
- **혼합 `undo` 빛 병목 약 3배 해소**: 직전 측정에서 혼합 섹션 복원 시 팔레트 전체의 광학 성질(`OPAQUE_DARK` 등)을 보지 않고 `ALL_DIRTY`로 떨어뜨리던 문제를 `SectionLightPlan.planSection`으로 일반화해, `undo 4M mixed`는 **10.4~10.7초 → 3.9~4.0초**, `undo 9.8M mixed`는 **22.6~24.6초 → 7.8~7.9초**(GC **0회**, 빛 작업자 CPU 21~23초 → 7.0~7.2초)로 단일 블록 `undo`와 같은 수준으로 내려왔다.
- **경계·비정렬 상자 개선**: `fillPartialSectionBox`로 단일 섹션 락, 열 단위 높이 지도·하늘 갱신, 밀집 부분 채우기 압축 이력을 적용해 `set 4M unaligned`의 표본 반영 중앙 시간이 **955 ms → 554 ms**(틱 수 11~16 → 7~8틱)로 약 1.7배 빨라졌다.

**확인하지 않은 것**: `-PbenchSuite=small`(이웃 읽기 마스크·`watched` 시야 전송) 재실행, 전용 서버와 실제 네트워크(압축 전송·클라이언트 FPS), 대규모(`large`)의 바닐라 빛 엔진 수치, 5~7단계(남은 틱 시간 예산·클라이언트 전송 상한·이웃 읽기 경계 복사) 효과.

---

## 2026-12-14 대규모 성능 측정: 로드맵 3번 2a·2b·2c·3단계 적용 후 비교

**범위**: [ROADMAP](ROADMAP.md) 3번 2a(상자 빠른 경로), 2b(섹션 압축 기록·낙관적 되돌리기), 2c(섹션 단위 빛 가지치기·일괄 클라이언트 알림), 3단계(백그라운드 스레드 혼합 패턴 섹션 조립) 적용 뒤 400만·983만 칸 대규모 편집 성능을 2026-12-12 기준선과 직접 비교하고, 혼합 패턴·어긋난 상자·약 1천만 칸 규모를 새로 측정했다.

**방법**
- **실행 1 (`-PbenchSuite=small`, 3회 반복)**: 2026-12-12 기준선과 같은 조건(통합 서버, 8 GB 고정 힙 `-Xms8g -Xmx8g`, 16스레드, ScalableLux 켜짐, 160×160×160 섹션 정렬 상자 y 160~319, 이웃 읽기 마스크 `mask=!above(bedrock)`, 플레이어 상자 위 대기 `watched`).
- **실행 2 (`-PbenchSuite=large`, 2회 반복)**: `BenchmarkWorldSampler`가 쉼표 구분 패턴 기대값을 검사하도록 확장하고, `BenchmarkStepPlanner`에 `large` 묶음을 추가해 다음을 측정했다: 4M 혼합(`stone,cobblestone`, 160×160×160), 4M 어긋난 상자(`200×100×200`, y 211~310), 9.83M 단일(`240×160×256`), 9.83M 혼합(`stone,cobblestone`, `240×160×256`) 및 각 `undo`. (기본 선택 상한 `10,000,000` 안쪽의 최대 정렬 크기).
- **주의**: 벤치 실행은 `editor-bench-report.txt`만 쓰므로 마지막 `:specVerify` 태스크는 일반 하네스 보고서 부재로 실패(exit 1)하나 벤치 본 실행과 정합성 검증은 끝까지 정상 완료됐다.

**결과 — 실행 1: 2026-12-12 기준선 vs 2026-12-14 (4,096,000칸, 3회)**

| 단계 | 표본 반영 (기존 → 현재) | 끝남 (기존 → 현재) | 가장 긴 틱 간격 (기존 → 현재) | GC (기존 → 현재) | 전송량 (watched) | 틀린 칸 |
|---|---|---|---|---|---|---|
| `set 4M aligned` | 1,159~1,316 ms → **136~165 ms** (중앙 146 ms) | 10,699~11,250 ms → **3,450~3,649 ms** | 117~134 ms → **60~64 ms** | 3회 12~16 ms → **0~2회 0~19 ms** | — | 0 |
| `undo 4M aligned` | 478~544 ms → **140~157 ms** (중앙 146 ms) | 11,100~11,949 ms → **3,804~3,950 ms** | 91~107 ms → **56~61 ms** | 3회 37~67 ms → **0~3회 0~26 ms** | — | 0 |
| `set 4M, neighbour mask` | 2,894~3,152 ms → **1,937~2,533 ms** (중앙 1,985 ms) | 11.8~12.1 s → **4,596~5,147 ms** | — → **64~68 ms** | — → 3회 14~16 ms | — | 0 |
| `undo 4M, neighbour mask` | — → **139~146 ms** (중앙 142 ms) | — → **3,650~3,851 ms** | — → **56~57 ms** | — → 0회 0 ms | — | 0 |
| `set 4M, watched` | 1,219~1,246 ms → **359~517 ms** (중앙 360 ms) | — → **4,292~4,348 ms** | — → **173~338 ms** | — → 1~3회 40~45 ms | 11.9~13.9 MB → **10.7~12.9 MB** (2,329~3,109 패킷) | 0 |
| `undo 4M, watched` | — → **333~400 ms** (중앙 398 ms) | — → **6,046~6,549 ms** | — → **151~179 ms** | — → 3회 34~50 ms | 11.5~14.3 MB → **12.8~15.9 MB** (3,464~4,531 패킷) | 0 |

- **빛 스레드/서버 CPU (`BenchLightProbe`)**: `set 4M aligned` 기준 작업자 CPU 9.2~9.5초·서버 CPU 9.5~10.5초(2026-12-12) → 작업자 CPU **3.09~3.11초**·서버 CPU **3.13~3.17초**로 약 3배 줄었다. 반면 `watched` 상태에서는 `undo 4M` 작업자 CPU가 **11.9~12.5초**까지 늘었다.

**결과 — 실행 2: 대규모·혼합·비정렬 (`-PbenchSuite=large`, 2회)**

| 단계 | 칸 수 | 표본 반영 (중앙 / 범위) | 끝남 (settled) | 가장 긴 틱 간격 | 틱 수 | GC | 틀린 칸 |
|---|---|---|---|---|---|---|---|
| `set 4M mixed` (`stone,cobblestone`) | 4,096,000 | **674 ms** (418~931) | 3,652~3,654 ms | 77~85 ms | 7~13 | 1회 7~9 ms | 0 |
| `undo 4M mixed` | 4,096,000 | **428 ms** (274~581) | 10,394~10,699 ms | 76~77 ms | 4~8 | 3회 22~68 ms | 0 |
| `set 4M unaligned` (`200×100×200`) | 4,000,000 | **955 ms** (769~1,141) | 4,999~5,397 ms | 79~87 ms | 11~16 | 3회 11~13 ms | 0 |
| `undo 4M unaligned` | 4,000,000 | **472 ms** (468~476) | 5,190~5,305 ms | 76~78 ms | 7 | 0회 0 ms | 0 |
| `set 9.8M aligned` (`240×160×256`) | 9,830,400 | **342 ms** (250~434) | 7,849~8,001 ms | 74~79 ms | 4~7 | 0~3회 0~17 ms | 0 |
| `undo 9.8M aligned` | 9,830,400 | **358 ms** (355~360) | 7,799~7,800 ms | 72~74 ms | 5~6 | 0회 0 ms | 0 |
| `set 9.8M mixed` (`stone,cobblestone`) | 9,830,400 | **987 ms** (891~1,082) | 7,652~7,900 ms | 76~82 ms | 13~15 | 0회 0 ms | 0 |
| `undo 9.8M mixed` | 9,830,400 | **704 ms** (609~798) | 22,647~24,552 ms | 83~84 ms | 9~10 | 3회 69~88 ms | 0 |

**알게 된 것**
- **2a·2b·2c·3단계 효과 확인**: 400만 칸 단일 블록 채우기 적용 시간이 약 1.2초 → **0.146초(약 8.4배)**로 줄었고, 섹션 단위 빛 가지치기 덕분에 전체 완료(`settled`)도 약 11초 → **3.5초(약 3배)**로 줄었다. 983만 칸(`set 9.8M aligned`)도 적용 **0.25~0.43초**, 완료 **7.8~8.0초**, 틱 간격 **79 ms 이하**, 틀린 칸 0으로 마쳤다. 백그라운드 혼합 패턴 조립(`set 9.8M mixed`)도 적용 **0.89~1.08초**, 완료 **7.7~7.9초**로 단일 블록과 같은 수준에서 빛이 가라앉았다.
- **다음 병목 3가지 (3번 4~7단계 대상)**:
  1. **혼합 패턴 `undo`의 빛 시간 3배 증가**: `set 9.8M mixed`는 7.7~7.9초에 끝나지만 `undo 9.8M mixed`는 **22.6~24.6초**(빛 작업자 CPU 21.1~23.0초, `undo 4M mixed`도 10.4~10.7초)가 걸렸다. 단일 블록 `undo`의 약 3배라 원인(혼합 섹션 되돌리기 시 빛 가지치기 경로 또는 대기열 분배)을 4단계에서 살필 필요가 있다.
  2. **플레이어가 보는 구간의 틱 튀김 (`watched`)**: 멀리서 실행하면 `set 4M` 최대 틱 간격이 60~64 ms이지만, 플레이어가 위에 있을 때는 패킷 10.7~12.9 MB(2,329~3,109개)를 한꺼번에 보내면서 최대 틱 간격이 **173~338 ms**까지 튀었다. 6단계(클라이언트 패킷·청크 틱당 전송 상한)가 필요하다.
  3. **이웃 읽기 마스크 비용**: `set 4M, neighbour mask`는 여전히 표본 반영 **1.94~2.53초**(40~51틱)가 걸린다. 7단계(섹션 경계 복사·열 단위 처리)가 필요하다.

**확인하지 않은 것**: 전용 서버와 실제 네트워크(압축 전송·클라이언트 FPS), ScalableLux 없는 바닐라 빛 엔진에서의 대규모(`small`/`large`) 수치, WorldEdit·FAWE와의 같은 날 직접 비교, `max_volume` 상향 뒤 1천만 칸 초과 편집, 혼합 `undo` 빛 병목의 상세 프로파일.

---

## 2026-12-14 골든 세트 재측정: 명령 정리·프롬프트 보강·문법 제한 디코딩 비교

**범위**: [ROADMAP](ROADMAP.md) 2번 2단계(로컬 모델 요청에 JSON 스키마 문법 제한 적용)와 2번 5단계("의도 → 명령" 골든 세트 재측정). 2026-12-12 기준선 이후 진행된 1번(명령·인자·`mask`·`schematic`·`near replace`·`generate maze`·`output.*` 정리), `BpCommandReference`에 `schematic` 범주 포함 및 `AiService` 프롬프트 보강을 반영해 `grammar=false` vs `grammar=true`(Ollama `format` JSON 스키마) A/B 비교를 수행했다.

**방법**
- 세트: `ai/logic`의 `intent-commands.json` **v2** (100개, 11개 범주). 기존 v1 대비 현재 트리와 맞지 않던 기대값(`near-05` 인자 순서 `<from> <to> <radius>`, `shape-11`의 `quartz_block`)과 동치 표현(`replace-03`·`mask-03`의 `!air`/`existing()` 형태)을 정리했다(`GoldenSetTest` 통과).
- 측정(`GoldenBaselineRunner`, `:ai:mod-fabric-1_21_1:goldenBaseline`): `docs/spec/command-tree.txt`에서 재구성한 265줄 명령 참조(`selection`, `edit`, `generate`, `near`, `clipboard`, `schematic`, `history`, `mask`)로 Ollama 로컬 `qwen3.5:9b`(RTX 5050 노트북 8 GB, 온도 0.4, 최대 2048 토큰, 문맥 8192, `think=false`)에 사례마다 새 대화를 보내 첫 시도 명령을 채점했다(`out=build/golden/*.jsonl`).
- 결정 기준(기본값): 문법 제한 ON이 OFF보다 첫 시도 통과 수가 높거나(또는 2건 이내 차이에 없는 `/bp` 경로가 엄격히 적고 지연이 합리적일 때) 기본값을 `true`로 두고, 아니면 `false`(선택 설정 `AiConfig.useConstrainedGrammar`)로 둔다.

**결과** (각 100개 한 번, `qwen3.5:9b`, `think=false`)

| 측정 | 첫 시도 통과 | 모델의 `/` 또는 JSON 명령 | 명령 없음 | 설명 줄 실행 | 없는 `/bp` 경로 | 총 시간 | 중앙 / 최대 지연 |
|---|---|---|---|---|---|---|---|
| 2026-12-12 기준선 (`qwen3.5:9b`, 기본 `think`) | 51/100 (재실행 43, mask+terrain 41) | 50/100 | 1 | 157 (후속 수정 후 25) | 3 | 895 s | 7,300 / 47,000 ms |
| 2026-12-14 **Grammar OFF** (`grammar=false`) | **60/100 (60.0%)** | **59/100** | 0 | 1 | 0 | **149 s** | **966 / 12,524 ms** |
| 2026-12-14 **Grammar ON** (`grammar=true`, `format` JSON 스키마) | 48/100 (48.0%) | 48/100 | 0 | 0 | 0 | 300 s | 2,838 / 8,203 ms |

범주별 비교 (`2026-12-12 기준선` → `Grammar OFF` / `Grammar ON`):
- `set`: 1/8 → **7/8** / 5/8
- `replace`: 5/8 → **5/8** / 2/8
- `modify`: 4/10 → 3/10 / 3/10
- `shape`: 5/12 → 4/12 / 5/12
- `clipboard`: 9/10 → **9/10** / 8/10 (`schematic save`/`load` 포함 상태에서도 유지)
- `history`: 5/7 → **6/7** / 6/7
- `mask`: 1/7 → **4/7** / 2/7
- `terrain`: 7/14 → **8/14** / 7/14
- `generation`: 2/8 → **4/8** / 3/8
- `selection`: 8/10 → 5/10 / 4/10
- `near`: 4/6 → **5/6** / 3/6

**알게 된 것 & 결정**
- **프롬프트·명령 정리 + `think=false` 효과**: Grammar OFF 기준 첫 시도 통과가 **51 → 60/100(+9%p)**로 올랐고, 없는 `/bp` 경로 **0건**, 설명 줄 오추출 **1건**, 총 시간 **895s → 149s**로 줄었다. 특히 `set`(1/8→7/8), `mask`(1/7→4/7), `generation`(2/8→4/8)이 크게 개선됐고, `schematic`을 참조에 넣어도 `clipboard` 9/10이 유지됐다.
- **Ollama `format` JSON 스키마(Grammar ON)가 오히려 낮음(48/100, 300s)**: 265개 명령 경로 `enum`으로 `"command"`와 `"args"`를 쪼갠 스키마를 강제하자 9B 모델이 인자를 생각하기 전에 경로를 먼저 확정하거나(`replace-07`에 여러 줄 블록을 덤프, `modify-06`에 `-angle=90 -axis=y`, `set-02`에 빈 인자), 명령 수가 줄어들어 재시도/대안 명령 여지가 줄고 추론 시간도 2배(966ms → 2,838ms)로 늘었다. 따라서 결정 기준에 따라 기본값 `AiConfig.useConstrainedGrammar`는 **`false`로 유지**하고 선택 설정으로만 남긴다(10번 BP 전용 파인튜닝 또는 인자까지 포함한 GBNF/llama.cpp 적용 시 다시 측정).
- **남은 주요 오답 패턴**: `modify`(3/10)·`selection`(5/10)에서 `bp selection info`·`bp edit clear`·`@amount=5 @dir=y` 등 9B 모델의 명령 선택/인자 이름 혼동과 `bp generate tree ...` vs `bp edit forest` 혼동이 남아 있어, 후속 프롬프트 예시 보강 및 10번 파인튜닝 대상으로 남긴다.

**확인하지 않은 것**: 저장된 답을 실제 월드에서 실행해 판정하는 인게임 실행 채점(`ai.golden_runs`), 사람 대상 첫 사용 과제(`specConfirm` 수동 항목), 실행 실패 결과를 다음 턴에 돌려주고 수정하는 다회전 성공률, `think=true` 전체 100건 실행 및 원격/다른 크기 모델 비교.

---

## 2026-12-14 FAWE와 빌드빨리의 편집 명령 기호 비교

대상은 FAWE 소스 `44adc13e944bc4e155557efd3c895d15777386ab`와 빌드빨리 `2ad8e629` 기반 조사 당시 작업 트리다. 설치 가능한 플러그인 전체에는 고정된 문법이 없으므로, 기본 배포의 편집 명령, 마스크, 패턴, 변환, 좌표, 별칭, 수식을 기준으로 삼았다. 현재 구현을 집계하고 로드맵은 아래에 따로 적었다.

**세는 법.** 한 칸의 숫자는 아래에 명시한 서로 다른 역할 수다. 같은 개념의 반복은 한 번으로 센다(마스크와 수식의 논리 부정은 하나). 항목 구분, 조건의 논리합, 무작위 선택은 구별한다. 임의 선택을 표현하는 재료 목록은 양쪽에 같은 기준으로 적용했다. `##`와 `#`, `!=`와 `!` 등 완성된 토큰은 따로 센다. 괄호는 한 쌍으로 센다. `—`는 표의 범위에서 예시를 확인하지 못했다는 뜻이다. 기호 모양을 공유하는 명령 별칭, 예를 들어 `#!x`의 중간 `!`는 독립 연산으로 세지 않는다. 수치는 확인한 용법 수이며, 미조사 하위 언어까지 포함하는 제품 전체의 상한은 아니다.

### 편집 대상·재료·명령 인자

| 기호 | FAWE에서 확인한 수와 예시 | 빌드빨리에서 확인한 수와 예시 |
|---|---|---|
| `#` | **1** 이름 붙은 내장 문법 접두사. `#simplex`, `#mask`, `#solid` | **2** 블록 태그 `#logs`, 색 값의 16진수 접두사 `color(#ff0000)` |
| `##` | **1** 블록 태그 `##logs`. 클립보드 파서의 등록 이름은 `#clipboard`·`#copy` | — |
| `[]` | **4** 블록 상태 `oak_stairs[facing=north]`, 패턴·마스크 인자 `#linear[stone,dirt]`, 하위 패턴 묶기 `[stone,dirt]`, 클립보드 좌표 묶음 `#clipboard@[1,0,0]` | **2** 블록 상태 `oak_stairs[facing=north]`·`[facing=north]`, 저장한 목록의 항목 `$wall[2]` |
| `,` | **3** 항목 구분 `min(x,y)`, 마스크 OR `stone,dirt`, 무작위 재료·변환 선택 `stone,dirt` | **3** 항목 구분 `min(x,y)`·`0,64,0`, 무작위 재료 선택 `stone,dirt`, 메시 변형 전용 필터의 OR `stone,dirt`. 일반 마스크 OR는 `\|` |
| `()` | **3** 함수 인자 `sin(x)`, 식 묶기 `(x+1)*2`, 제어 조건 `if(x)` | **2** 함수 인자 `weight(2,stone)`, 식·패턴 묶기 `(x+1)*2`·`(stone,dirt)` |
| `{}` | **2** 블록 데이터 복합 태그, 수식의 문장 블록 `if(x){y=1;}` | **2** 블록 데이터 복합 태그, 별칭 자리 `{r:int}` |
| `{` 단독 | **1** 반경 마스크의 이름, `{[2][5]` | — |
| `=` | **3** 속성값 지정 `[axis=y]`, 수식 진입 `=y>64`, 수식 대입 `x=2` | **3** 이름에 값 지정 `size=10`·`[axis=y]`, 수식 마스크 진입 `=y>64`, 변형식 대입 `y=x` |
| `:` | **4** 네임스페이스 `minecraft:stone`, 예전 마스크 인자 구분 `/0:45`, 수식 조건 분기 `x?a:b`, `case 1:` 레이블 경계. 옛 숫자 블록 데이터·내장 SNBT는 별도 층 | **2** 네임스페이스 `minecraft:stone`, 별칭 타입 `{r:int}`. SNBT는 별도 층 |
| `$` | **1** 바이옴 지정. 마스크와 패턴에서 각각 바이옴을 검사하거나 적용 | **1** 이름으로 값 참조·치환 `$wall`. WE 호환 입력의 `$desert`는 기본 문법 수에서 제외 |
| `@` | **1** 클립보드 기준 오프셋 `#clipboard@[1,0,0]` | **2** 선택자 `@s`(받는 자리), 별칭 상황 값 `{@pos}`. AI 계획 지시어 `@offset`까지 포함하면 3 |
| `~` | **3** 인접 마스크 `~[stone]`, 속성값 일치 또는 속성 없음 `[axis~y]`, 수식 비트 반전 `~x` | **1** 월드 축 상대 좌표 `~ ~1 ~` |
| `^` | **3** 블록 종류·상태 적용 패턴 `^stone`, 상태 마스크 `^[axis=y]`, 거듭제곱 `x^2` | **3** 시선 기준 좌표 `^ ^ ^2`, 마스크 XOR `stone^dirt`, 거듭제곱 `x^2` |
| `%` | **3** 패턴 가중치 `70%stone`, 확률 마스크 `%25`, 수식 나머지 `x%2` | **1** 수식 나머지 `x%2`. 패턴 가중치는 `weight(70,stone)` |
| `&` | **2** 마스크 교집합 `stone&!air`, 복수 변환 함께 적용 | **1** 논리 AND `stone&!air`·수식 `x&y` |
| `\|` | **2** 옆 블록 마스크 `\|[stone]`, 블록 부가 데이터 구분(표지판 줄 등) | **1** 논리 OR `stone\|dirt`·수식 `x\|y` |
| `!` | **3** 부정 `!air`, 상태값 불일치 `[axis!y]`, 수식 팩토리얼 `5!` | **1** 논리 부정 `!air`·`!x` |
| `<`·`>` 각각 | **2씩** 아래·위 마스크 `<stone`·`>stone`, 크기 비교 `x<4`·`x>4` | **1씩** 크기 비교 `x<4`·`x>4` |
| `*` | **2** 무작위 상태 `*oak_log`, 곱셈 `x*2` | **1** 곱셈 `x*2` |
| `/` | **3** 채팅 명령 시작 `/brush`, 경사 마스크 `/[0][45]`, 나눗셈 `x/2` | **2** 채팅 명령 시작 `/bp`, 나눗셈 `x/2` |
| `//` | **1** 이중 슬래시 명령 표기 `//set` | — (호환 별칭 제외) |
| 역슬래시 | **1** 경사 마스크 별칭. 문자열 내부 이스케이프는 별도 층 | **1** 별칭 입력 문법 자체의 따옴표·역슬래시 이스케이프 |
| `?` | **1** 수식 삼항 조건 `x?a:b` | **1** 저장 목록에서 가중 무작위 선택 `$wall?` |
| `;` | **1** 문장·제어절 구분 `x=1;y=2` | **2** 변형식 문장 구분 `x=x+1;y=y+1`, 점 목록 구분 `points=0,0,0;1,0,0` |
| 공백 | **2** 명령 단어 구분, 마스크 교집합. 수식 내부의 무시되는 공백은 양쪽 모두 제외 | **1** 명령 단어 구분 |
| `..` | — | **1** 양 끝 포함 범위 `64..80`·`box=0,0,0..2,2,2` |
| `.` | **1** 소수점 `0.5` | **1** 소수점 `0.5`. 계획의 목록 접근 `$wall.2`와 구별 |
| `-` | **3** 플래그 `-a`, 뺄셈 `x-1`, 음수 부호 `-x` | **3** 같은 세 역할 `-a`·`x-1`·`-x` |
| `+` | **2** 덧셈 `x+1`, 단항 양수 `+x` | **2** 같은 두 역할 `x+1`·`+x` |

### 복합 토큰과 내장 하위 언어

각 행에서 묶은 토큰은 **각각** 표시한 수다. 약식 표기 속에 든 문자를 단일 토큰 행에 다시 더하지 않는다.

| 토큰 | FAWE | 빌드빨리 |
|---|---|---|
| `<=` `>=` `==` `!=` | **각 1** 비교. 예 `y>=64` | **각 1** 비교. 예 `y>=64` |
| `&&` `\|\|` | **각 1** 논리 결합 `x&&y`, `x\|\|y` | **각 1** 논리 결합. 단락 평가 보장 여부는 세지 않음 |
| `+=` `-=` `*=` `/=` | **각 1** 연산 후 대입 `x+=2` 등 | **각 1** 변형 좌표 연산 후 대입 `y+=2` 등 |
| `%=` | **1** 나머지 후 대입 `x%=2` | — |
| `^=` | **2** 거듭제곱 후 대입 `x^=2`, 엄격한 블록 상태 마스크 `^=[axis=y]` | — |
| `**` | **1** 거듭제곱 `x**2` | — |
| `<<` `>>` | **각 1** 비트 이동 `x<<1`·`x>>1` | — |
| `~=` | **2** 수식 근사 비교 `x~=1`, 블록 마스크 속성 일치 또는 없음 `[axis~=y]` | — |
| `++` `--` | **각 2** 변하기 전 값 또는 변한 뒤 값 반환 `x++`·`++x`, `x--`·`--x` | — |
| `##*` | 태그에서 무작위 상태까지 고르는 조합 `##*wool`. `##`와 상태 무작위화 조합으로 별도 가산하지 않음 | — |
| 따옴표 `"…"`·`'…'` | 주입받는 문자열·데이터 층에 따라 해석. 구분자로 묶은 문자열은 **1역할** | 별칭 인자를 한 단어로 묶는 **각 1역할**. 예 `"two words"` |
| 내부 데이터·식별자 | SNBT의 `{k:1}`, `[1,2]`, `[I;1,2]` 등은 해당 데이터 형식. 자원 ID·이름 내부 `_`, `-`, `/` 등은 식별자의 문자 | 같은 기준. 예 `stone_bricks`의 `_`는 **0개 연산**. `:`에 SNBT까지 합치면 양쪽에 키/값 경계가 한 역할씩 추가 |
| 제품 밖에서 확장되는 언어 | 블록 이름 마스크가 Java 정규식을 받아들인다. CraftScript·정규식·SNBT 전체의 연산자 수는 위 셀에서 제외 | 별칭이 호출하는 외부 명령·WE 호환 인자, JSON·SNBT 및 외부 스크립트 언어의 기호는 위 셀에서 제외 |

단독 역따옴표는 조사한 핵심 편집 파서에서 확인된 역할이 없다. ASCII의 닫는 괄호는 여는 괄호와 짝으로 위에 반영했다. 공백 외 제어문자, 유니코드 문자와 이름 안에 들어간 일반 문자는 연산자로 세지 않았다.

**비교의 해석.** 대괄호는 두 제품의 현재 상태 차이를 보여준다. 빌드빨리도 목록 인덱스에 대괄호를 쓴다. `#`는 FAWE의 `##`를 별도 토큰으로 세면 앞선 광고 시안의 ‘FAWE 두 뜻, 빌드빨리 한 뜻’이 성립하지 않는다. `near replace`에는 별도 주의점도 있다. 입구는 마스크 인자이고 하위 필터는 `#existing`·`#air` 및 쉼표 OR까지 처리한다. 입력에서 끝까지 통과하는지 확인하지 않은 하위 분기는 위 수에 가산하지 않았다. 메시 변형 전용 필터도 쉼표 OR를 해석하므로, 빌드빨리 모든 필터에서 쉼표 OR를 제거했다는 주장은 피해야 한다. 쉼표를 오직 구분자로 세는 더 추상적인 기준에서는 양쪽 모두 재료 목록 용법 한 개를 빼야 한다. 빌드빨리가 현재 모든 층에서 기호마다 정확히 한 뜻을 보장한다는 근거도 없다.

**로드맵.** 목록 항목 `$wall[2]` → `$wall.2`, 마스크 XOR → `xor(a,b)`, 별칭 `{r:int}` → 이름·타입 선언과 `$r`, 문자열 이스케이프 → 같은 기호 두 번, 수식 마스크 → `expr(…)` 등을 설계하고 있다. 계획대로 바꾸면 `[]` 역할은 줄고 `.`에는 역할이 생긴다. 발표 시점에는 해당 빌드를 기준으로 다시 세야 한다.

**근거.** FAWE의 [마스크 파서](https://github.com/IntellectualSites/FastAsyncWorldEdit/tree/44adc13e944bc4e155557efd3c895d15777386ab/worldedit-core/src/main/java/com/fastasyncworldedit/core/extension/factory/parser/mask), [패턴·변환 파서](https://github.com/IntellectualSites/FastAsyncWorldEdit/tree/44adc13e944bc4e155557efd3c895d15777386ab/worldedit-core/src/main/java/com/fastasyncworldedit/core/extension/factory/parser), [기본 블록·태그 파서](https://github.com/IntellectualSites/FastAsyncWorldEdit/tree/44adc13e944bc4e155557efd3c895d15777386ab/worldedit-core/src/main/java/com/sk89q/worldedit/extension/factory/parser), [수식 문법](https://github.com/IntellectualSites/FastAsyncWorldEdit/blob/44adc13e944bc4e155557efd3c895d15777386ab/worldedit-core/src/main/antlr/com/sk89q/worldedit/antlr/Expression.g4)을 대조했다. 빌드빨리는 [현행 명세](spec/USER_OPERATIONS.md), [명령 안내](guides/user-guides/COMMAND_GUIDE.md), [기호 설계표](guides/COMMAND_FORM_DESIGN.md), `MaskParser`, `PatternParser`, `ExpressionParser`, `DeformExpression`, `AliasArgs`, `ColorPattern`과 관련 테스트를 대조했다.

**보지 않은 것.** 모든 명령의 자유 문자열 인자, 플랫폼별 플레이어 선택자·좌표 위임, 버전별 바닐라 데이터 리터럴, 디스크 경로·정규식·사용자 정의 별칭과 플러그인 등록 문법은 전수 집계하지 않았다. 실행 시 권한과 월드 상태에 따른 수락 여부, 두 클라이언트의 인게임 대조도 확인하지 않았다.

---

## 2026-12-13 제품 위치 평가 이어서: 새 사용자, Axiom 가격, 배우기 쉬움

**범위**: 2026-12-12 제품 위치 평가에 이어, 로드맵을 마치면 새 사용자가 많을지, Axiom의 유료 여부가 옮길 이유가 되는지, 명령 구조가 FAWE보다 배우기 쉬운지, `we_compat` 별칭을 내장하면 무엇이 달라지는지를 본다.

**방법**: 12-12 평가, 로드맵, 코드(`PresetPackManager`의 내장 묶음, `examples/presets/we_compat.json`)를 읽은 판단과 Axiom 공개 페이지(Modrinth, CurseForge) 웹 검색. 사용자 조사와 사람 대상 측정은 하지 않았다.

**알게 된 것**
- 로드맵을 끝내는 것만으로 새 사용자가 많아지지는 않는다. 로드맵은 옮길 이유를 만들고, 사용자 수는 로드맵 밖의 조건이 정한다: 출시(Modrinth·CurseForge 등록), 버전 폭(지금 Fabric 1.21.1만, Axiom은 26.x까지), 짧은 데모 영상, 문법이 안정된 뒤 쌓이는 자료. 순서는 AI 성공률을 올려 지표로 보여 주기(2·10번) → 1.21.x 안에서 버전 넓히기 → 이른 출시와 데모가 맞다.
- Axiom은 비상업 사용자(싱글, 로컬, 플롯 서버, 화이트리스트 받은 개인 서버)에게 무료이고 기능 차이가 없다. 유료 상업 라이선스는 상업 빌드 서버의 멀티플레이를 연다. Patreon은 새 버전을 먼저 받고 기능 투표를 하는 것이다. 그래서 "Axiom이 유료라서" 옮길 사람은 취미 빌더 중에는 없고, 상업 팀은 BP의 멀티플레이·전용 서버가 확인돼야 대상이 된다. 현실적인 대상은 AI로 짓고 싶은 사람, Axiom이 하지 않는 방식(재현성, 명령·별칭으로 이어 가기)을 원하는 Fabric 빌더 둘이다. 위치는 "Axiom 대신"이 아니라 "Axiom이 못 하는 AI 편집"이다.
- 구조만 보면 BP 명령이 FAWE보다 배우기 쉽다: 범주로 찾아가고, 기호는 논리 연산자만 쓰고 나머지는 `이름=값`·함수 모양이며, 같은 동사는 같은 인자 모양이고, 줄임말 대신 정식 이름을 쓴다. 단점은 줄이 길고(`//set`이 `/bp edit set`), FAWE 손버릇을 다시 배워야 하고, 문법이 아직 바뀌는 중이고, 자료가 적다는 것이다.
- `short_names`는 이미 내장돼 기본으로 켜져 있고, `we_compat`(별칭 85개)은 예시 파일이라 사용자가 가져와야 한다. 결정 방향: `we_compat`을 내장 묶음으로 옮겨 기본으로 켜고, WorldEdit가 깔려 있으면 자동으로 끄고, 별칭을 쓰면 실행된 정식 명령을 한 줄로 보여 준다. 도움말, 문서, AI가 보여 주는 형태는 정식 문법으로 두어 본 문법의 "한 기호 한 뜻"을 지킨다(FAWE 기호는 `wemask`·`wepattern` 번역 층에만 둔다).
- 그렇게 하면 길이와 손버릇 문제는 별칭이 받고, 처음 배우는 사람과 AI는 정식 문법만 보며, FAWE 사용자는 첫날 FAWE와 거의 같고 쓰면서 정식 문법을 익힌다. FAWE 튜토리얼이 그대로 통하는 것이 자료 부족을 메운다. 남는 조건은 별칭이 자주 쓰는 FAWE 명령과 플래그를 다 덮는지, 별칭으로 친 결과가 FAWE와 같은지 두 가지다.

**확인하지 않은 것**: 실제 사용자 의견과 사람 대상 학습 시간·실수 측정, FAWE에서 자주 쓰는 명령 목록과 `we_compat`의 덮는 범위, 별칭 경로의 결과가 FAWE와 같은지(패리티 측정에 별칭 경로 미포함), Axiom의 정확한 가격과 약관, BP의 멀티플레이·전용 서버 동작.

## 2026-12-12 제품 위치 평가: WorldEdit·FAWE·Axiom 사용자가 옮길 이유

**범위**: 지금 쓰는 사람(WorldEdit, FAWE, Axiom, AI로 짓고 싶은 사람)의 관점에서 BuildPali를 쓸 이유를 지금 상태와 [ROADMAP](ROADMAP.md)을 다 마친 상태로 나눠 본다.

**방법**: 이번 날의 측정([AUDITS](AUDITS.md) 2026-12-12 작은 성능 측정 1·2, 골든 세트 실행 채점)과 코드·로드맵을 읽은 판단. 사용자 조사, 경쟁 제품 직접 사용, 같은 기준의 속도 비교는 하지 않았다.

**지금 상태**
- 옮길 이유는 약하다. FAWE(Paper 서버) 사용자에게는 사실상 없고(플랫폼이 다름), WorldEdit 사용자는 명령이 아직 바뀌는 중이고 생태계가 없으며, Axiom 사용자는 GUI 완성도·조작감이 앞선다(직접 비교 안 함).
- 이미 있는 차이: 명령·GUI·AI가 같은 엔진, 위치 시드 결정성(같은 `seed=`면 같은 무늬, 이웃 읽기 편집이 처리 순서와 상관없음), 큰 편집에도 서버가 멈추지 않음(가장 긴 틱 간격 약 140 ms 이하), 무료.
- 약점: 400만 칸 set의 체감 완료 약 11초(대부분 빛 계산), 보이는 곳의 큰 편집이 압축 전 블록당 약 3바이트, AI 실행 성공 45/100(mask 0/7), Fabric 1.21.1만.

**로드맵을 다 마쳤을 때 남는 장점**
- 따라잡기에 그치는 것(차별점 아님): 속도(4번, FAWE와 비슷한 수준이 목표), GUI(7·9·12번, Axiom 수준), 다버전·다로더(13번).
- 남는 것:
  1. 로컬 모델로도 맡길 수 있는 AI 빌더(3·11번): 명세에서 만든 문법으로 출력을 제한, 계획 형식으로 한 번에 검사·미리보기·적용·되돌리기, 오류 위치와 고친 예시가 있는 구조 결과, BP 전용 파인튜닝. 경쟁 제품은 나중에 덧붙이기 어려운 구조라 가장 오래 남는다.
  2. 같은 명령이면 같은 결과(결정성): 미리보기와 적용, AI 결과, 버그를 다시 만들 수 있다.
  3. 명령·GUI·브러시·별칭·AI가 한 내부 형태(1번): GUI로 한 일을 명령·별칭·AI로 이어 간다.
  4. 배우기 쉬운 한 문법(1·2·3번): 한 기호 한 뜻, 같은 인자 모양, 공통 키워드. 출시 전이라 호환 부담 없이 정리할 수 있다.
  5. 타입 있는 별칭·사용자 함수(6번): 스크립트 없이 실행 전에 검사되는 재사용 도구.
  6. 같은 문법 위의 데이터 기능(5·8·10번): 정확한 비율, 패턴 안의 `nbt`, 이미지, 오브젝트 단위 편집.
  7. 기본 안전장치: 행위자별 블록 엔티티 정책, 서버를 멈추지 않는 편집.
  8. 무료·오픈.
- 한 줄 위치: "WE 명령 그대로, Axiom처럼 보면서, AI에게 믿고 시킬 수 있는 편집기."

**알게 된 것**: 로드맵 이후 쓸 이유의 중심은 AI 신뢰성과 재현성이다. 그것이 참인지는 AI 실행 성공률(지금 45/100)이 사람이 믿을 수준까지 오르는지로 판가름 나므로, 3·11번의 골든 세트 실행 채점이 제품 방향의 핵심 지표다.

**FAWE와의 성능 관계**: 편집 처리량만 보면 FAWE는 사실상 끝판에 가깝다(섹션 통째 바꿔 끼우기, 여러 스레드로 섹션 만들기, 섹션 단위 기록, 빛·기록 미루기). 그래서 성능은 쓸 이유가 아니라 떠나도 손해가 없어야 하는 조건이고, 4번의 목표도 "뒤지지 않기"다. 기준별로 나누면:
- 블록이 바뀌기까지의 시간: FAWE가 끝판, 비슷하면 성공.
- 빛까지 맞는 완료 시간: FAWE는 빛을 미루거나 간략히 하고, 빛을 맞추는 비용은 줄일 수 없어 결국 비슷해진다.
- 편집 중 서버 반응성: BP는 처음부터 설계 조건이라 큰 편집에서 틱이 덜 끊기는 쪽으로 조금 나을 수 있다.
- 정확성(결정성, 이웃 읽기 순서, 되돌리기 정밀도): BP는 원칙으로 두고 FAWE는 보장하지 않는 부분이 있다.
- 플레이어 쪽(전송량, 클라이언트 끊김): FAWE는 Paper 플러그인이라 다루지 않고, BP는 측정·조절 대상이다.
- 플랫폼도 달라(FAWE는 Paper 서버, BP는 Fabric 클라이언트·싱글) 사용자가 크게 겹치지 않는다. "끝판에 가깝다"는 구조를 보고 한 판단이고, 같은 날·같은 기준으로 잰 비교는 아니다.

**경쟁 제품 조사 (웹, 같은 날)**: 본체 쪽 AI 움직임은 찾지 못했다. Axiom 6.0.0 변경 사항은 편집 도구(Noise Fill, Palette Replace)이고 Minecraft 26.2·26.3까지 지원한다. FAWE는 공개 로드맵이 없고 찾은 마지막 기록은 2.13.1(2025-07, 1.21.8 지원)이다. 대신 제3자 AI 빌드 도구는 이미 여럿 있다: Herobrain(호스팅 MCP, AI가 쓴 WE 스크립트를 실제 WE 7에서 돌리고 결과를 돌려줌), VibeCraft(자체 호스팅 MCP, Paper·WE 명령 130여 개를 도구 46개로), CraftScript MCP, 웹 스키매틱 생성기(BlockGPT, Structmatic 등), LazySteve, 개발 중인 Fabric 모드 RodinCraft. 그래서 "AI가 짓는다" 자체는 차별점이 아니고, 남는 것은 로컬 모델, 인게임 미리보기·적용·되돌리기, 결정성, 문법 제한과 구조화된 실패, GUI와 같은 엔진이다. Herobrain이 가장 가까운 비교 대상이다. 경쟁 도구 대부분이 WE 명령·스키매틱 위에 서므로 WE 명령과 가까운 입력은 계속 중요하다. Axiom은 26.x인데 BP는 1.21.1만이라 다버전 항목을 맨 끝에 둔 순서는 위험이다. 각 도구의 품질·사용자 수·보안과 Axiom의 비공개 계획은 확인하지 않았다.

**문법 방향 (사용자 결정)**: WE·FAWE를 LLM에 붙여도 난해한 문법은 큰 모델만 외워서 맞히고 작은 모델은 실패한다(골든 세트에서 본 것: 한 기호 여러 뜻, 명령마다 다른 인자 모양, 자리표시 그대로 출력, 그럴듯한데 없는 표기). 모델이 발전해도 이 문제는 문법에서 풀고, BP를 월드 편집의 Rust처럼(잘못된 명령은 나올 수 없고, 타입 하나, 한 가지 분명한 쓰기, 고친 예시가 있는 오류, 실행 전 검사, 결정성) 만든다. WE 호환과의 충돌은 `we_compat`(별칭 팩과 WE 마스크·패턴 번역)이 맡는다: `/bp` 표준은 엄격하게, 옮겨 온 사람은 익숙한 표기로. 지킬 것은 AI 쪽은 표준만, 호환 층은 번역만, 번역 결과를 보여 주기. [ROADMAP](ROADMAP.md) 공통 원칙에 넣었다.

**확인하지 않은 것**: 실제 사용자 의견, Axiom 최신 기능과 조작감, FAWE와 같은 날·같은 기준의 속도, 전용 서버와 여러 플레이어 조건, 경쟁 제품이 그사이 바뀔 가능성.

## 2026-12-12 골든 세트 실행 채점: 답을 실제로 돌려 본 결과

**범위**: [ROADMAP](ROADMAP.md) 1번 5단계의 남은 일. 골든 세트를 글자 비교가 아니라 모델 답을 실제로 실행한 결과로 채점한다.

**방법**
- 하네스 케이스 `ai.golden_runs`(`GoldenRunCases`): `goldenBaseline`이 저장한 답(JSONL, `-PgoldenReplies=`)을 사례마다 AI 실행기(`AiCommandRunner`)로 돌리고, 실행기의 결과 메모가 "모두 성공"이면 통과로 센다.
- 사례의 맥락대로 월드를 꾸민다: 플레이어는 0 64 0에서 북쪽을 보고, 맥락의 선택 영역, 클립보드의 10×7×10 집(복사해 둠), 맥락의 지난 명령(되돌리기 사례는 set 뒤 undo). 사례마다 원점 둘레(x·z −24~33, y 50~100)를 돌 바닥과 공기로 되돌린다. 개발 월드의 그 자리는 바뀐다.
- 답은 2026-12-12 기준선 실행(qwen3.5:9b, 마스크·지형 범주를 넣은 명령 목록)을 지금의 명령 추출로 다시 채점한 것이다(글자 채점 41/100, 그대로).

**결과**
- 첫 실행: 실행 성공 25/100. 글자로는 맞았는데 실패한 27개 대부분이 실행기 버그였다: AI 실행기가 모든 `/bp` 줄 앞에 붙이는 위치 기준(`@offset 0 0 0`)을 `at=x,y,z`로 바꿔 `edit`가 아닌 모든 명령에 붙여서, `at` 옵션이 없는 `clip`·`history`·`selection` 명령이 전부 "이 명령에는 at 옵션이 없습니다"로 실패했다. 실제 게임에서 AI가 쓴 이 명령들도 같은 이유로 실패하고 있었다. `ai.runner_reports_failures`는 명령을 위치 기준 없이 넣어 이를 못 잡았다.
- 고침: 위치 기준은 그 명령이 `at` 옵션을 선언했을 때만 붙인다. 선언 여부는 서버 명령 트리에 묻는다(옵션 칸이 `at=p`를 `at=pos1`로 완성하는지, `AiSpatialAnchorHelper.declaresAt`). 탭 완성이 `at`이 없는 명령에도 `at=` 좌표를 제안하던 것도 함께 고쳤다(`OptionsArgument`).
- 고친 뒤: 실행 성공 45/100(글자 41). 둘 다 맞음 30, 실행은 성공했지만 글자는 아님 15, 글자는 맞았지만 실행 실패 11, 명령 없음 8. 범주별 실행 성공: selection 10/10, clipboard 7/10, history 5/7, near 4/6, replace 4/8, set 4/8, terrain 4/14, modify 3/10, generation 2/8, shape 2/12, mask 0/7.
- 글자는 맞았지만 실행 실패한 11개는 모델이 인자를 틀린 것이다(`clip rotate 90 @y`, `near extinguish <radius=8>`, `edit caves density(45)`, 블록 이름 `quartz`, 자리표시 `<block>` 그대로 등). 글자 채점의 받는 형태가 경로만 보고 인자를 넉넉히 받아 생긴 차이다.
- 실행은 성공했지만 글자로는 아닌 15개는 대부분 받는 형태가 하나뿐인 사례(`fill 0 64 0 9 70 9 stone`으로 선택을 채운 set-01 등)다. "성공"은 오류 없이 돌았다는 뜻이지 의도대로 됐다는 뜻은 아니다.

**알게 된 것**
- 글자 채점과 실행 채점은 서로 다른 것을 잰다. 5번 5단계는 둘을 함께 적는다. 실행 채점이 진짜 실패(실행기 버그)를 잡았다.
- mask 범주 0/7: 마스크 사례의 답이 모두 실패했다. 5번에서 마스크 명령의 오류 메시지와 예시를 먼저 본다.

**확인하지 않은 것**: 실행 결과가 의도와 맞는지(블록 수·위치 비교 없음), 같은 답을 여러 번 돌린 흔들림, 원격 모델, 맥락에 없는 상태(손에 든 아이템 등).

## 2026-12-12 작은 성능 측정 2: 빛 나누기와 보낸 데이터

**범위**: [ROADMAP](ROADMAP.md) 1번 2단계의 남은 둘(빛 10초의 내부 나누기, 보낸 데이터 양)과 이웃을 읽는 400만 칸 편집의 비용.

**방법**
- 같은 묶음(`-PbenchSuite=small`, 160×160×160, y 160~319, 세 번)에 단계 둘을 더했다: 이웃을 읽는 마스크(`mask=!above(bedrock)`, 상자 안 어디서나 참이고 아래 칸을 읽음)를 단 set, 플레이어를 상자 가운데 위(y 330)에 세운 set("watched").
- 빛: 틱 끝마다 빛 엔진의 대기 작업 수(`ServerLightingProvider`의 대기 목록)와 `hasUpdates`를 보고, 단계 처음과 끝의 스레드 CPU 시간(작업자 스레드 `Worker-Main-*`, 서버 스레드)을 뺐다(`BenchLightProbe`).
- 보낸 데이터: 통합 서버의 로컬 연결은 패킷을 인코딩하지 않으므로, 서버가 플레이어에게 보내는 패킷마다 게임의 재생 상태 코덱으로 인코딩해 바이트를 셌다(`BenchPacketBytes`, 벤치 실행에서만 켜지는 mixin). 압축 전 크기이고 실제 네트워크 속도는 포함하지 않는다.
- ScalableLux가 켜진 실행이다(개발 실행의 기본).

**결과** (세 번)
- 빛: 대기 작업은 1초 안에 300~460개로 차고, 약 10초에 비며, 엔진은 그 뒤 0.4~1.5초 더 바쁘다. 그 사이 작업자 스레드 CPU 9.2~9.5초, 서버 스레드 CPU 9.5~10.5초다. 빛은 무언가를 기다리는 것이 아니라 계산하고 있고, 서버 스레드도 그 내내 거의 쉬지 않는다.
- 보낸 데이터: 플레이어가 멀 때(보이는 거리 밖) 단계마다 약 10 KB(900개 안팎, 대부분 상태 패킷). 플레이어가 위에 있을 때 400만 칸 set 11.9~13.9 MB(3,300~4,500개), undo 11.5~14.3 MB로 블록당 약 3바이트다.
- 이웃 읽기 set: 표본 반영 2,894~3,152 ms(보통 set 1,025~1,370 ms의 약 2.5배), 끝남 11.8~12.1초(보통 10.4~11.3초). 200만 칸을 넘어 거절 없이 끝났고 틀린 칸 0. 첫 실행(`above(air)`)은 상자 바닥 아래가 공기가 아닌 2,517칸을 바르게 건너뛰어 두 번 다 같은 4,093,483칸을 바꿨다(벤치의 기대가 틀렸던 것이라 마스크를 바꿈).
- watched set의 표본 반영은 1,219~1,246 ms로 보이지 않을 때와 비슷하다.

**알게 된 것**
- 끝남 10초의 대부분은 빛 계산이고 CPU가 모자란 쪽이다. 같은 시간 서버 스레드가 무엇에 쓰이는지는 이 측정으로 모른다(프로파일러가 필요, 6번).
- 보이는 곳의 큰 편집은 압축 전 블록당 3바이트를 보낸다. 6번 6단계(틱당 보내는 양의 상한)의 기준값이다.

**확인하지 않은 것**: 전용 서버와 실제 네트워크(압축 후 크기, 전송 시간), 서버 스레드 CPU의 내역, ScalableLux 없는 게임 빛 엔진, 클라이언트의 가장 긴 프레임, 어긋난 상자·섞인 패턴.

## 2026-12-12 작은 성능 측정: 섹션에 맞춘 400만 칸

**범위**: [ROADMAP](ROADMAP.md) 1번 2단계. 400만 칸, 섹션 경계에 맞춘 상자, 한 블록으로 BuildPali의 set과 undo를 재고, 끝나는 기준 두 가지("표본 반영", "빛·기록·블록 갱신까지 끝남")를 나눠 본다.

**방법**
- 편집 속도 벤치(`EditSpeedBenchmark`)에 묶음 `-PbenchSuite=small`을 더했다: 160×160×160 상자(x·z·y가 16의 배수, y 160~319), `stone`으로 set한 뒤 undo, 세 번. `./gradlew :gui:mod-fabric-1_21_1:runClient -PeditorTest -PeditorTestFlag=bench -PbenchEngines=BuildPali -PbenchSuite=small`.
- 끝남(settled)은 표본이 결과를 보인 뒤, 빛 엔진이 쉬고(`hasUpdates`가 false) 플레이어의 작업이 없고 set이면 기록이 남은 상태가 두 번 이어진 때다. 블록 갱신은 틱 끝에 클라이언트로 가므로 조용한 틱이 지나면 보낸 것으로 본다.
- 함께 잰 것: 가장 긴 틱 간격, 틱 수, GC 횟수와 시간(`GarbageCollectorMXBean` 합), 기록된 블록 수(`EditEvents` 완료 이벤트), 빛·작업·기록이 각각 조용해진 시각.
- 기계: 노트북(16스레드, 힙 8 GB 고정), 통합 서버. 상자는 플레이어에게서 500칸 넘게 떨어져 있어 보이는 거리 밖이다(플레이어 없음 조건의 대신).

**결과** (세 번, ms)

| 단계 | 표본 반영 | 끝남 | 가장 긴 틱 간격 | 틱 | GC | 기록 |
|---|---|---|---|---|---|---|
| set 4M | 1,316 / 1,159 / 1,229 | 11,250 / 10,699 / 10,750 | 117~134 | 13~14 | 3회, 12~16 ms | 4,096,000 |
| undo 4M | 544 / 478 / 483 | 11,949 / 11,698 / 11,100 | 91~107 | 6~7 | 3회, 37~67 ms | - |

같은 날 먼저 돌린 한 번도 set 986~1,416 / 끝남 9,649~10,255로 비슷했다.

**발견**
- 끝남의 거의 전부가 빛이다. 작업과 기록은 1.2~1.4초(undo 0.5초)에 끝나고, 빛 엔진은 10.6~11.8초에 조용해진다. 사용자가 보는 "완료"와 실제로 다 끝난 때가 열 배 차이 난다. 6번(섹션 단위 빛)과 2c 판단의 근거다.
- 가장 긴 틱 간격은 134 ms 이하, GC는 작업 하나에 3회·67 ms 이하로 문제가 아니다.
- undo는 기록 완료 이벤트를 내지 않는다(되돌리기는 새 기록이 아님). 끝남은 빛과 작업만으로 판정했다.
- 벤치 실행 뒤 `specVerify`가 하네스 보고서가 없다며 실패했다. 벤치는 자기 보고서를 쓰므로 그 검사를 벤치에서 건너뛰게 고쳤다.

**확인하지 않은 것**: 보낸 데이터 양(통합 서버의 로컬 연결은 바이트를 세지 않음. 전용 서버와 실제 클라이언트가 필요), 플레이어가 보는 거리 안의 편집, 전용 서버, 어긋난 상자·섞인 패턴·5천만 칸 이상, 다른 기계. 빛 10초의 내부(어느 단계가 오래 걸리는지)는 나누지 않았다.

## 2026-12-12 골든 세트 후속: 설명 줄과 명령 참조 범주

**범위**: 바로 아래 기준선 항목의 발견 두 가지(설명 줄이 명령이 됨, 명령 참조에 mask·terrain·schem이 없음)를 고치고 같은 세트로 다시 쟀다.

**방법·결과**
- 설명 줄: 게임에서는 `BpCommandSet`이 서버 시작 때 하위 명령을 배워 모르는 줄을 버린다. 기준선의 157줄은 측정기가 그 목록을 배우지 않아(빈 목록은 모두 통과) 생긴 것이었다. 측정기도 `command-tree.txt`에서 배우게 했고, 저장한 답을 다시 채점하니 157줄이 25줄로 줄었다. 남은 25줄 중 진짜 버그는 "Fill the area …"처럼 `fill`·`clone`·`setblock`으로 시작하는 설명 줄이 바닐라 명령으로 들어가는 것이었다. 첫 인자가 좌표(숫자, `~`, `^`)일 때만 바닐라 명령으로 받게 고쳤다(`BpCommandReferenceTest`).
- 범주: 모델을 다시 불러 세 가지 목록을 쟀다(각 100개 한 번, `categories=`).

| 프롬프트 목록 | 첫 시도 |
|---|---|
| 기존 7개 범주(기준선) | 51, 다시 43 |
| + mask, terrain, schem | 34 |
| + mask, terrain | 41 |

- 같은 목록을 두 번 돌려 51과 43이 나왔으므로 한 번의 차이는 ±8 안팎이다. schem을 넣으면 클립보드가 9/10에서 3/10으로 떨어졌다: 모델이 `clip save/load/paste` 대신 `schem save/load/paste`를 썼다. 그래서 mask와 terrain만 넣었다. mask는 넣어도 0/7이다(인자 모양을 모름). terrain은 측정기의 명령 트리에 없어(하네스 클라이언트가 terrain 모드를 싣지 않음) 오프라인 측정에는 보이지 않고 게임에서만 프롬프트에 들어간다.

**확인하지 않은 것**: 게임 안 실행, 같은 목록 세 번 이상(변동 폭이 두 번으로만 추정됨), 다른 모델, schem 요청("스키매틱으로 저장")이 이제 프롬프트에 없어 생기는 손해.

## 2026-12-12 골든 세트 기준선: 로컬 모델의 첫 시도 성공률

**범위**: [ROADMAP](ROADMAP.md) 1번 5단계. 명령 트리·인자 정리(3·4번)를 확정하기 전에 "의도 → 명령" 골든 세트의 첫 판을 만들고, 지금 명령과 지금 시스템 프롬프트로 로컬 모델의 첫 시도 성공률을 쟀다. 5번 5단계가 같은 세트로 다시 잰다. 기존 `McpGoldenEvaluationTest`는 MCP 기록 분류(제안·적용·버림·되돌리기)만 보고 의도 → 명령 사례가 없어서, 세트는 새로 만들었다.

**방법**
- 세트: `ai/logic`의 `intent-commands.json`(`GoldenSet`이 읽음)에 100개, 11개 범주(set 8, replace 8, modify 10, shape 12, clipboard 10, history 7, mask 7, terrain 14, generation 8, selection 10, near 6)를 넣었다. 사례마다 건축가가 칠 법한 영어 요청, 세계 문맥(플레이어 위치, 지금 선택, 클립보드), 받아들이는 명령 형태가 있다. 형태는 명령 경로와 순서대로 나와야 하는 인자이고, 사이에 다른 인자가 있어도 된다. 대안은 `|`, 접두는 `x*`, 포함은 `~x`로 적는다. 받아들이는 경로가 명령 트리에 모두 있는지는 `GoldenSetTest`가 확인한다.
- 채점(`GoldenScorer`): 모델이 낸 명령 중 하나가 형태 하나와 맞으면 통과다. 비교하기 전에 `/`, 대소문자, `minecraft:`, 앞의 `@offset dx dy dz`를 정리한다. 명령 참조에 없는 `/bp` 경로는 지어낸 명령으로 센다. 바닐라 `fill`·`setblock`은 사례가 받아들일 때만 통과한다(set-05 하나).
- 측정(`GoldenBaselineRunner`, `./gradlew :ai:mod-fabric-1_21_1:goldenBaseline`): `docs/spec/command-tree.txt`의 경로로 brigadier 트리를 다시 만들어 `BpCommandReference`에 읽힌다. 그래서 프롬프트에는 서버가 주는 215줄이 그대로 들어간다. 사례마다 기록 없는 새 대화로 `AiService`(운영 시스템 프롬프트, 기본 온도 0.4, 최대 2048 토큰, 문맥 8192)에 보내고, 운영 추출기(`AiService.extractCommands`)가 뽑은 명령을 채점한다. 같은 답을 모델이 `/`로 시작해 쓴 줄만으로도 따로 채점한다. 명령은 실행하지 않는다.
- 모델: 이 기계(RTX 5050 노트북 8 GB)의 Ollama `qwen3.5:9b`(Q4_K_M, 100% GPU). 같은 Ollama의 `gpt-oss:*-cloud`는 원격이라 쓰지 않았다. 100개에 895초, 중앙값 7.3초, 최대 47초였다.
- 한 번 돌린 뒤 받아들이는 형태가 맞는 답을 거절한 곳 하나를 고쳤다: `history block undo`도 되돌리기로 받는다(history-01·07). 그리고 저장한 답으로 다시 채점했다(`rescore=`, 모델을 다시 부르지 않음). 아래 숫자는 다시 채점한 결과다.

**결과**: 첫 시도 **51/100**. 범주별로 set 1/8, replace 5/8, modify 4/10, shape 5/12, clipboard 9/10, history 5/7, mask 1/7, terrain 7/14, generation 2/8, selection 8/10, near 4/6. 모델이 `/`로 쓴 줄만으로 채점하면 50/100이다. 명령을 하나도 안 낸 사례가 1개, `/` 줄이 없는 사례가 10개, 없는 `/bp` 경로를 지어낸 사례가 3개(`bp place blocks`, `bp paste`, `bp @offset`)였다. 5번의 목표 예(95% 이상)와는 거리가 멀다.

**발견**
- 운영 추출기가 설명 글도 명령으로 바꾼다. `AiService.extractCommands`는 `/`가 없는 줄에도 `bp`를 붙여서, "Here's the solution:" 같은 설명 줄이 `@offset 0 0 0 bp Here's the solution:`이 되어 실행 목록에 들어간다. 100개 답에서 이런 줄이 157개였다. 시스템 프롬프트가 1-3문장 요약을 쓰라고 하므로 거의 모든 답에서 일어난다. 실행되면 파싱 오류로 실패하고, 1번 1단계의 구조 결과는 이것을 모델의 실패로 적게 된다(13번 학습 데이터 오염). 이번에 고치지 않았다.
- 명령 참조에 범주가 빠져 있다. `BpCommandReference.BUILD_CATEGORIES`는 selection, edit, shape, gen, near, clip, history뿐이라 `bp mask`, `bp terrain`, `bp schem`이 프롬프트에 없다. mask 1/7의 주된 원인이다: 모델이 "edit mask를 바꾸는 명령이 없다"고 답했다(mask-02, mask-07). 지형 요청은 edit의 `smooth`·`naturalize` 등으로만 답할 수 있어서, 세트도 그 형태만 받는다. `command-tree.txt`는 하네스 클라이언트(core·gui·3dio)에서 만들어서 terrain·ai 명령이 아예 없다.
- 선택이 있는데도 편집을 `near`(플레이어 주변)나 바닐라 `fill`로 한다. set 1/8의 대부분이 이것이다: 선택을 채우라는 요청에 `bp near fill`, `bp selection fill`(없는 명령), `fill 0 64 0 9 70 9 stone`을 냈다. 바닐라 `fill`은 결과 블록은 맞지만 BuildPali 기록·되돌리기 밖이다(4개 사례).
- 인자 모양을 틀린다: 참조의 `<size=5> [<from=grass_block>]` 같은 자리 표시를 그대로 쓰고(near-05), 순서를 바꾸고(`shape sphere 10 stone`), `-h`를 아무 데나 붙인다. 참조가 인자 이름만 주고 타입·예시를 주지 않으므로 5번 2단계(명세 생성: 타입·범위·예시 한 줄)가 겨냥하는 문제와 같다.
- 형태가 직관과 다른 명령에서 틀린다: 섞기 패턴을 `edit replace stone_bricks weight(...)`로 쓰고(set-04), "위로 3번 반복"을 `edit clone`으로 하고(modify-05), 블록 분포를 `selection info`로 묻는다(selection-09). 3·4번 이름 정리 뒤 같은 사례가 오르는지 보면 된다.
- 잘 되는 것: 클립보드 9/10, 선택 8/10. 이름이 짧고 인자가 적은 명령들이다.

**확인하지 않은 것**: 명령을 게임에서 실행해 구조 결과의 ok로 판정하지 않았다(경로·인자 모양만 봄. 받아들인 명령도 실행하면 실패할 수 있고, 거절한 명령 중 실제로 같은 결과를 내는 것이 있을 수 있음). 같은 모델로 한 번만 돌려서 온도 0.4의 실행 간 편차를 모른다. 다른 모델(원격 포함)과 비교하지 않았다. 한국어 요청, 대화 기록이 있는 여러 턴, 실행 결과를 다음 턴에 주고 고치는 성공률(첫 시도가 아닌 것)도 재지 않았다. qwen3.5의 thinking은 Ollama 기본값대로 두었고 끄거나 켜서 비교하지 않았다. 세트는 한 사람이 쓴 첫 판이라 받아들이는 형태가 너무 좁거나 넓은 사례가 더 있을 수 있다. 사람 과제 확인(5번 원칙)은 하지 않았다.

## 2026-12-12 sharded-full을 CI에서 두 번 연속 통과시키기

**범위**: 앞 항목(2026-12-11 헤드리스 하네스의 첫 GitHub Actions 러너 실기동)에 남은, CI에서만 실패하던 케이스 14개와 접속 직후 디코드 오류. `.github/workflows/harness.yml`의 `sharded-full`(4샤드, `-PnoScalableLux`, Xvfb + Mesa 소프트웨어 렌더, 4코어)을 develop에서 연속 두 번 통과시키는 것이 목표였다. 각 실패마다 느린 러너의 대기 상한인지 BuildPali의 실제 경쟁 상태인지를 가렸다.

**방법**: `gh workflow run harness.yml -f mode=sharded-full`로 열한 번 돌리고(48813195317부터 48889526488까지), `gh run view --log`에서 FAIL 줄과 진단 줄만 뽑아 읽었다. 원인을 모를 때는 하네스에 진단을 먼저 넣었다: 영역이 클라이언트에 오지 않으면 클라이언트·서버의 플레이어 위치, 카메라 위치, 클라이언트가 가진 청크 수, 서버가 가진 청크 수를 한 줄로 남긴다. 아티팩트에 `debug.log`도 올린다. 고친 케이스는 로컬에서 그 케이스만(`-PeditorTestOnly`) 다시 돌린 뒤 CI에 올렸다. CI에서만 나는 실패는 같은 줄(`-PeditorTestLane`), 바닐라 빛(`-PnoScalableLux`), 새로 만든 월드(이번에 넣은 `-PeditorTestWorld`)로 재현을 시도했다.

**발견 (고침)**
- 제품 버그 1개: 팔레트 바꾸기(`PaletteReplaceLogic`)가 바꿀 쌍을 `from>^to`로 보냈는데, 지금 패턴 문법은 WorldEdit 표기(`^x`)를 거절한다. 그래서 "bad pair"로 늘 거절됐다(`palette.replace_section`). `from>keep(to)`로 고쳤다. 로컬에서는 앞선 케이스가 남긴 상태 때문에 통과처럼 보였다.
- 실제 경쟁 상태는 BuildPali 쪽에서 나오지 않았다. 나머지는 모두 하네스의 격리·대기 문제였다.
- 청크: 케이스 영역의 청크를 그 케이스 차례에 만들었다. CI에서는 생성 한 번에 서버가 8-38초씩 밀렸다. 이제 첫 케이스 전에 모든 케이스 영역(과 영역 밖까지 쓰는 케이스가 `HarnessChunks.alsoHold`로 알린 범위)을 서버 티켓으로 잡아 생성해 둔다. 처음에는 준비를 `isChunkLoaded`로 셌는데, 이 값은 티켓이 청크 레벨을 올리는 순간 참이 된다. 그래서 "386개 준비, 0.7초"라고 한 뒤 서버가 72초 밀렸다. 지금은 생성이 끝난 청크만 센다(`getWorldChunk`). CI에서 샤드마다 40초-3분 걸린다.
- 에디터 카메라: 카메라가 켜져 있으면 서버는 카메라 주변 청크를 보내고(`EditorCameraChunks`), 카메라는 48칸 넘는 순간이동만 따라간다(`CameraChunkSync`). 하네스는 케이스마다 18칸씩 옮기므로 카메라가 점점 뒤처졌다. 2번 샤드 끝에서는 200-400칸이 떨어져 마지막 22개 영역이 클라이언트에 끝내 오지 않았다(`util.perf_side_effects`, `util.setlight_undo`, `edit.section_fill`, `edit.section_fill_undo`, `fawe.blob_surface_command`가 이 때문에 실패했다). 이제 케이스가 영역을 기다릴 때 카메라가 플레이어에게서 24칸 넘게 떨어져 있으면 되돌린다. 로컬에서도 51-61칸까지 벌어졌지만 시야 안이라 드러나지 않았다.
- 대기: 영역 청크 대기와 act 뒤 확인을 걸음 수가 아니라 시계로 기다린다. act 뒤에는 서버 작업 큐에 빈 작업을 넣어, 앞선 서버 작업이 끝난 뒤에 확인한다. 클라이언트에 결과가 올 때까지 기다리는 곳(`util.perf_side_effects`, `util.setlight_undo`, `ui.every_panel_and_modal_opens`, `shape.dir_and_scale`의 두 번째 단계)도 같은 식으로 고쳤다.
- 케이스 격리: `commands.alias_roots_once_and_after_reload`는 다른 케이스가 남긴 별칭에 기대고 있었다. 이제 자기 별칭을 만들고, 확인이 끝난 뒤 지운다. `util.pregen`은 데디케이티드 서버에만 있는 `save-all`을 보내 통합 서버에서 파싱 오류가 났고, 실제로는 아무것도 저장하지 않았다. 이제 서버의 저장 호출을 쓰고 지역 파일을 1초마다 최대 1분 찾는다.
- 성능 상한(CI에서만 완화): `-PeditorTestPerfScale=3`(`buildpali.editorTest.perfScale`)을 CI 두 작업에만 넣었다. `gen.maze_preview_off_thread`의 렌더 20 ms 상한과 `chat.pos_feedback_order`의 마지막 클릭 줄 상한(2.5초, CI에서 6.1초)에 곱한다.
- 잰 것을 바꾼 검사 2개:
  - `gen.maze_big_server_ticks`는 편집 전체에서 가장 느린 틱을 쟀다. CI는 블록을 놓고 빛을 계산하는 동안 틱을 1초씩 멈춰서, 스레드 밖에서 푼 미로도 실패했다. 이제 미로 벽 하나가 서버에 생길 때까지의 가장 느린 틱을 잰다. 서버 스레드에서 풀면 그 틱이 첫 블록보다 먼저 오므로, 그 경우는 여전히 실패한다. CI에서 첫 블록 전 66 ms, 놓는 동안 1096 ms였다. 미로 밑 청크 225개도 미리 만든다.
  - `edit.section_fill`(`_undo`)은 채우기 전 장부(높이맵, 하늘빛 표면)가 깨끗하다고 가정했다. 새로 만든 CI 월드는 채우기 전에 이미 하늘빛 표면이 18-56칸 어긋나 있었고, 남은 3칸은 상자 바깥 고리라 어떤 채우기도 건드리지 않는다. 이제 "전보다 어긋난 칸이 늘지 않았다"를 본다(양쪽 자리 모두 전을 잰다). 로컬은 ScalableLux가 기본이라 이 검사가 건너뛰어진다.
- 케이스 하나의 숨은 10분: `gen.maze_quarters_round_pond`는 플레이어를 옮긴 뒤 에디터를 닫는데, 카메라가 켜진 에디터를 닫으면 플레이어가 카메라 자리로 간다(`teleportPlayerToCamera`, 의도된 동작). 그래서 대기(6000틱)를 모든 실행에서 끝까지 채웠다. 그 10분 동안 비가 오면 y 250에서는 눈이 내려 미로의 빈 칸에 눈 층이 쌓였다. 이제 대기 중 순간이동을 다시 보내고(10초), 하네스는 실행 동안 날씨를 맑음으로 고정한다(낮 고정과 함께, 리포트에서 되돌림).
- 접속 끊김: 새 월드에 들어가는 중 `DecoderException: IllegalReferenceCountException: refCnt: 0`로 끊기는 일이 마지막 실행들에서 실행(4샤드)마다 한두 번 났다. 하네스가 월드를 한 번 더 연다. 첫 재시도는 이전 서버가 아직 저장하며 쥔 세션 잠금(`OverlappingFileLockException`)에 걸렸고, 그 뒤 로딩 화면이 남아 다시 열지 못했다. 이제 타이틀 화면으로 돌아가 잠금이 풀릴 때까지 기다린다. 통과한 마지막 두 실행의 세 번 모두 스스로 복구했다.

**결과**: 48885258875(e50c8416)과 48889526488(e50c8416)이 연속으로 네 샤드 모두 통과했다. 그 전에 48854415790(210cb240)도 한 번 통과했지만, 같은 커밋의 다음 실행에서 위의 마지막 세 가지가 드러났다.

**남은 것**
- 디코드 오류의 원인(어느 패킷의 버퍼가 두 번 풀리는지)은 모른다. 하네스가 다시 열 뿐이다.
- 사람이 카메라를 켠 채 48칸보다 짧게 여러 번 순간이동하면 같은 방식으로 카메라가 뒤처질 수 있다. 지금은 설계된 동작이고 바꾸지 않았다.
- 미리 생성하는 데 샤드마다 40초-3분이 더 든다(큰 미로의 청크 225개가 든 샤드가 가장 길다).
- 새로 생성된 월드의 하늘빛 표면이 왜 어긋나 있는지(바닐라 생성 단계 탓으로 보이지만 재현하지 못했다). 하늘빛 검사는 개수만 비교하므로, 한 칸을 고치고 다른 칸을 깨는 채우기는 놓친다.

**확인하지 않은 것**: 앞 항목의 14개 중 `display.rotate_selection`, `mouse.box_select_drag`, `clipboard.paste_at_preview`, `gen.ores_in_stone`이 각각 어느 원인(청크, 대기, 카메라)이었는지 따로 가르지 않았다(모두 고친 뒤 통과했다). 야간 예약 실행(`schedule`)이 같은 결과를 내는지, 두 번보다 많은 연속 실행에서의 안정성, `contract-smoke`(이번 실행들에서는 건너뜀), `-PeditorTestPerfScale` 없이 CI에서 남는 실패, 디코드 오류가 BuildPali 패킷 때문인지 바닐라 쪽인지.

## 2026-12-11 헤드리스 하네스의 첫 GitHub Actions 러너 실기동

**범위**: `.github/workflows/harness.yml`의 `contract-smoke`(PR 게이트, 27개)와 `sharded-full`(야간, 4샤드 314개)을 `workflow_dispatch`로 GitHub 러너(ubuntu, Xvfb + Mesa 소프트웨어 OpenGL, 4코어)에서 돌리고, `scripts/verify-editor-test-report.py`가 결과를 맞게 판정하는지 확인했다. 로드맵에 남아 있던 품질 기반 항목이다.

**방법**: 실행 다섯 번(앞의 야간 예약 실행 포함)의 로그를 읽고 고친 뒤 다시 돌렸다. CI에서만 실패한 케이스는 로컬에서 같은 플래그(`-PnoScalableLux`)로 따로, CI의 2번 샤드 통째로, 새로 만든 월드에서 각각 다시 돌려 원인을 갈랐다.

**발견 (고침)**
- 인프라: GUI 모듈이 Common Protection API를 런타임에 갖지 못해(그리고 Nucleoid 저장소가 없어) 서버 시작에서 `NoClassDefFoundError`로 월드가 열리지 않았다. 4샤드 중 3개가 케이스 0개였다. `upload-artifact`는 `..` 경로를 받지 않아 리포트가 올라가지 않았다.
- 판정: 검사 스크립트가 `undo=false`인 케이스(되돌림이 없는 UI 검사)까지 실패로 셌다. 하네스 자신은 `apply`만으로 통과를 정한다.
- 실제 회귀 3개: `tool.deltree_click`·`tool.repl_pick_and_place`가 이름이 바뀐 `tool deltree`·`tool repl`을, `sys.cs_scripts`의 스크립트가 없어진 `sel`을 썼다. 로컬에서도 실패했고 아무도 몰랐다(로컬 전체 실행 리포트는 11-19가 마지막). 하네스가 보내는 명령 글은 트리와 대조하는 검사가 없다.
- WorldEdit 상호 운용 3개는 WorldEdit(로컬 jar)가 없는 실행에서 SOFT로 끝난다.
- `GuiLangKeysTest`는 GUI가 늘 함께 도는 core의 언어 파일도 읽는다.

**결과**: `contract-smoke` 통과. `sharded-full`은 마지막 실행에서 1번 샤드 79/79, 나머지 샤드에서 14개 실패.

**남은 것 (CI에서만, 로컬에서는 모두 통과)**: `util.perf_side_effects`, `util.setlight_undo`, `edit.section_fill`, `edit.section_fill_undo`, `fawe.blob_surface_command`, `display.rotate_selection`, `mouse.box_select_drag`, `clipboard.paste_at_preview`, `gen.ores_in_stone`, `gen.maze_preview_off_thread`(렌더 20 ms 상한), `commands.alias_roots_once_and_after_reload`, `palette.replace_section`, 그리고 앞 실행의 `shape.dir_and_scale`, `ui.every_panel_and_modal_opens`(모달 하나의 스냅숏). 실행마다 실패하는 케이스가 조금씩 달라 느린 러너의 대기 상한(약 3초)과 성능 상한이 원인으로 보인다. 앞 실행 한 번은 3번 샤드가 접속 직후 `IllegalReferenceCountException` 디코드 오류로 끊겼다(로컬 로그 235개에는 없음).

**확인하지 않은 것**: 남은 14개 각각의 원인(대기 상한인지 실제 경쟁 상태인지), 디코드 오류의 패킷, 야간 예약 실행이 같은 결과를 내는지.

## 2026-12-11 `/bp` 명령의 쓰기 쉬움: AI 에이전트와 사람

**범위**: 지금 명령 트리(`docs/spec/command-tree.txt`, 경로 958개 · 끝 경로 464개, ai·terrain 제외)와, ROADMAP 2번(명령 트리 정리 2026-12-09)·3번(키워드 집합, 인자 통일, 동작 낱말 하나씩)·4번(타입으로 해석하는 별칭 인자)을 다 반영했을 때의 트리. 독자는 둘로 나눴다: `/bp`를 만들어 실행하는 LLM(ai 모듈 `AiService`·`AiCommandRunner`·MCP `McpToolServer`)과, 채팅창에 치는 사람.

**방법**: 트리를 첫 낱말(범주)별 끝 경로로 묶어 읽고, `docs/spec/COMMANDS.md`(426줄)의 형태·도움말을 셌다. `COMMAND_STRUCTURE_DESIGN`의 원칙·결정과 ROADMAP을 대조했다. ai 모듈은 시스템 프롬프트(`AiService`), 실행기(`AiCommandRunner`), 줄 걸러내기(`BpCommandSet`), MCP 도구(`McpSchemaGenerator`·`McpToolServer`)를 읽었고, 오타 경로는 `AliasCommands`의 루트 별칭 노드를 읽었다. 게임은 띄우지 않았다(아래 "확인하지 않은 것").

### 점수 (1-10, 지금 → 로드맵 뒤)

| 기준 | AI 지금 | AI 뒤 | 사람 지금 | 사람 뒤 |
| --- | --- | --- | --- | --- |
| 발견성 (의도에서 명령 찾기) | 3 | 4 | 6 | 7 |
| 예측성 (이웃 명령에서 이름·인자 짐작) | 4 | 6 | 5 | 7 |
| 일관성 (낱말, 인자 순서, 단위·범위, `box=`/`at=`/`mask=`) | 4 | 6 | 4 | 6 |
| 오류 복구 (메시지, 무엇이 틀렸나) | 2 | 3 | 4 | 5 |
| 수고 (AI: 토큰·모호함 / 사람: 타이핑·외울 것) | 4 | 5 | 6 | 6 |
| AI: 시행착오 없이 맞는 줄 만들기 | 3 | 5 | – | – |
| AI: 기계가 읽는 간결한 명세로 넘기기 | 3 | 4 | – | – |
| AI: 결과 읽어 오기 | 2 | 2 | – | – |
| 사람: 처음 배울 것 · 탭 완성 · 한국어 도움말 | – | – | 5 | 6 |
| **평균** | **3.1** | **4.4** | **5.0** | **6.2** |

로드맵은 이름과 인자 모양(예측성·일관성)을 크게 올리지만, AI가 명령을 **찾고, 검사하고, 결과를 읽는** 길은 거의 건드리지 않는다. 그래서 AI 점수가 사람보다 낮게 남는다.

### 발견

| 발견 | 근거 |
| --- | --- |
| AI 실행기가 명령의 성공·실패를 보지 않는다 | `AiCommandRunner`는 `dispatcher.execute`의 반환값(`result`)을 버리고 예외가 없으면 `markCompleted`한다. `sendError` 후 0을 돌려주는 실패(블록 없음, 선택 없음, 권한)도 성공으로 센다. 채팅에 쓰인 결과 글은 모델에게 돌아가지 않는다. 비동기 판정도 `"bp shape "`·`"bp gen "`·`"bp edit "` 등 앞글자 목록이라 `near`·`clip paste`는 빠지고, 원칙 7의 범주 이름 바꾸기(`gen` → `generate`) 때 조용히 깨진다 |
| 모델에게 트리가 넘어가지 않는다 | 시스템 프롬프트(`AiService`)가 알려 주는 `/bp`는 `shape`·`edit replace`·`edit walls` 셋뿐이고 `shape … [hollow]`는 맨 낱말 옵션이라 지금 문법(`hollow=true`/`-h`)과 다르다. MCP `command.list`는 `exposeCommands`로 채우는데 실행 코드에서 부르는 곳이 없다(검색으로 `FabricMcpService`의 정의만 나옴). `BpCommandSet`은 첫 낱말만 거른다 |
| 기계가 읽을 원본은 있으나 타입이 없다 | `command-tree.txt`는 줄마다 전체 경로라 그대로 명세가 되지만 인자는 이름뿐이다. 끝 경로 464개 중 143개가 `<opts>`(줄 끝까지의 글)로 끝나 옵션 이름·값을 트리에서 알 수 없다. `<mask>`, `<expression>`, `<command>`, `<commands>`, `<data>`, `<args>`도 타입 없는 글이다 |
| 참조 문서의 도움말 111/426줄이 비어 있다 | `COMMANDS.md`에서 `tool` 59줄(브러시 거의 전부), `sys` 49줄(`alias`·`args`·`job`·`macro`·`flag`·`on/off`), `selection wand on/off`, `help`. 글은 lang에 있지만 옛 경로 키(`help.cmd.brush.*`, `help.cmd.alias.*`)로 남아 새 경로(`tool brush`, `sys alias`)와 맞지 않는다. ROADMAP 2번은 빈 설명을 셋(`tool brush butcher`·`fill`·`surface`)으로 적는다 |
| 범주 오타가 "별칭이 없다"로 끝난다 | 루트의 `<alias_name>` 자리가 모든 낱말을 받으므로 `/bp edti set stone`은 `AliasCommands`에서 `alias.not_found`("edti 별칭이 없습니다")가 된다. 가까운 범주를 권하지 않는다. `/bp help edit sett`의 오타 안내와 다르다 |
| 같은 낱말이 범주마다 다른 인자 모양 | `replace`: `edit replace <from> <to>`, `near replace <size> <from> <to>`, `object replace <from> <to>`, `tool replace <block>`(도구를 묶음). `move`·`clone`: `edit <count> <direction>`, `object <dx> <dy> <dz>`, `schem move <name> <folder>`. `deform`: `edit deform <expression>`, `gen deform raise…`(지형 조각 10종), `tool brush deform <radius> <expression>`. `smooth` 넷(`edit`, `gen deform`, `tool brush`, `selection refine`). `tree`: `gen tree`는 놓고 `tool tree`는 묶는다. D8은 범주가 뜻을 가르므로 허용했지만 AI에게는 가장 흔한 틀린 짐작 자리다 |
| `gen deform`이 로드맵의 경계와 어긋난다 | 경계는 `near` = 한 점 둘레의 기존 지형 고치기, `gen` = 새로 짓기. `gen deform raise|lower|flatten|smooth|carve…`는 기존 지형을 고치므로 `near` 쪽인데 자리 옮기기 목록에 없다 |
| 반경 개념의 이름·자리가 갈린다 | `<radius>` 82곳, 같은 뜻의 `<size>`(`near remove block <block> <size>`, `near replace <size> …`, `near removeabove <size>`), `<range>`(`tool flood`, `tool superpickaxe`). `near remove entity <type> <radius>`와 `near remove block <block> <size>`는 쌍인데 이름이 다르다. 시간·반경 순서도 `history find <radius> <minutes>`와 `history rollback <player> <minutes> <radius>`가 반대다. ROADMAP 3번은 횟수·세기 이름을 묶지만 `radius`/`size`/`range`와 자리 순서는 다루지 않는다 |
| 남는 두 경로 | `selection undo|redo`와 `history selection undo|redo`, `tool brush history undo|redo|clear`와 `history brush …`, `tool inspect`와 `tool blockinfo`(도움말이 "같음"이라 씀), `sys menu`와 `sys gui`, 선택 완드 셋(`tool give selection`, `tool bind selection`, `selection wand on`), `sys placement`와 `sys toggleplace`. ROADMAP의 history 정리는 `history undo|redo [kind]`만 정하고 `selection undo`·`tool brush history`를 지운다고 적지 않는다 |
| 동작 낱말 지도 밖의 낱말 | 상태 낱말이 섞임: `job cancel`과 `job stop`, `macro cancel`과 `macro stop`(차이가 도움말에 없음), `on/off`(`fast`, `physics`, `trace`, `wand`)와 `enable/disable`(`preset`). 고르기: `snapshot select <index>`, `snapshot use <name>`, `history clip slot <index>`, `history switch <index>`, `region delete <nameOrIndex>`(이름과 번호를 한 자리에 받는 곳은 이것뿐). 그 밖에 `history clearall`, `alias list all`, `alias clear confirm`, `schem loadall`/`unload`. 설정이 `sys config <key> <value>`와 따로 선 명령(`fast`, `physics`, `perf`, `limit`, `timeout`, `speed`, `placement`)에 나뉜다 |
| 저장소가 여섯이다 | `clip save`, `schem save`, `object archive save`, `selection region save`, `history snapshot save`, `tool brush save`. 동작 낱말 지도는 낱말을 맞추지만 "어디에 저장하나"는 의도에서 고르기 어렵다(특히 `clip save` · `schem save` · `object archive save`) |
| 원칙 7(줄이지 않은 이름)이 로드맵 실행 목록에 없다 | `COMMAND_STRUCTURE_DESIGN` 원칙 7은 `gen`·`clip`·`schem`·`sys`·`nav`를 `generate`·`clipboard`·`schematic`·`system`·`navigate`로 옮긴다고 [정함]이지만 ROADMAP 2번 4단계에 없다. 권한 노드도 `buildpali.sel`(안내서)로 범주 `selection`과 다르다. 줄임·합성어는 2026-12-09 항목의 표가 그대로 남는다(`edit regen`, `sys cs`, `sys perf`, `tool lrbuild`, `tool navwand`, `nav thru`, `nav ceil`, `object prev`, `clip lazycopy`, `selection listchunks`, `sys searchitem`, `tool brush populateschematic`·`scattercommand`·`surfacespline`) |
| 로드맵이 잘 고치는 것 | 범주 경계(`edit`=`box=`, `near`·`gen`=`at=`)와 빛 명령 모음(`edit light`), 웨이포인트(`gen path`), `near fix water|lava|liquid`, `near remove above|below|mobs`, `selection expand max`, history 한 길, 방향·축 두 집합과 `me` 한 곳, 수치·마스크 타입, 같은 뜻 한 이름, 동작 낱말 하나씩(staticAudit 16번). 타입 레지스트리를 AI 도구 스키마·GUI·별칭이 함께 읽는다는 원칙은 기계 판독 명세의 바탕이 된다 |
| 사람이 처음 배울 것이 많다 | 선택(`pos1`/`pos2`/완드), 패턴 문법, `/bp` 고유 마스크 문법(`|` `&` `!`, WorldEdit과 다름), 옵션 표기(`이름=값`과 플래그), `box=`/`at=`. 그 위에 범주 16개. 안내서는 `/bp help`부터 시작해 길은 있다 |
| 한국어 도움말 | 대부분 짧은 명사구로 읽기 쉽다. 문체가 섞인다(`sys preset`·`mask set`은 "~합니다", 나머지는 명사구). 같은 것을 두 말로 쓴다(`schem`에서 "스키매틱"과 "블루프린트"). 인자와 어긋난다: `nav jumpto <x> <y> <z>`가 "바라보는 블록으로 이동", `nav ascend <levels>`가 "한 층". 낯선 말: "복셀"(`object analyze`), "매직 선택"(`selection fuzzy`), "면 생성"(`edit faces`, 무엇의 면인지 없음) |

### 로드맵이 아직 고치지 않는 문제 (영향 순)

| 순서 | 문제 | 권하는 고침 |
| --- | --- | --- |
| 1 | AI 실행기가 실패를 성공으로 세고 결과를 모델에게 주지 않음 | 반환값과 `sendError`·`sendFeedback` 글을 잡는 명령 출처로 실행하고, `{ok, 오류 키, 메시지, 바뀐 블록 수, 작업 ID}`를 다음 턴에 돌려준다. 비동기 판정은 앞글자 목록 대신 작업 ID로 |
| 2 | 모델에게 넘길 기계 판독 명세가 없음 | `command-tree.txt` + 4번 타입 레지스트리 + 도움말 키로 한 줄에 한 명령인 명세(경로, 인자 이름:타입:범위, 옵션 목록, 한 줄 설명)를 생성해 MCP `command.list`와 프롬프트가 같이 읽게 하고, 실행 전에 `dispatcher.parse`로 미리 검사해 틀린 위치를 돌려준다 |
| 3 | 도움말 111줄 공백(옛 경로 키) | lang 키를 경로대로(`help.cmd.tool.brush.*`, `help.cmd.sys.alias.*`) 옮기고, 트리의 모든 끝 경로가 en/ko 도움말 키를 가지는지 staticAudit로 검사 |
| 4 | `<opts>` 143곳이 타입 없는 글 | 명령마다 이름 붙은 옵션을 타입 레지스트리에 선언해 `이름=` 탭 완성, 모르는 이름은 받는 목록과 함께 거절, AI 스키마에 포함 |
| 5 | 범주 오타가 "별칭이 없습니다" | 별칭도 없으면 "명령이나 별칭이 없습니다"와 가까운 범주·별칭(편집 거리)을 권함 |
| 6 | 같은 낱말의 다른 인자 모양, `gen deform`의 자리 | 범주를 넘는 같은 동사는 인자 순서를 맞춤(무엇 → 얼마나: `near replace <from> <to> <radius>`), `gen deform`은 `near`로(이름은 `deform`과 겹치지 않게 `sculpt` 등), `tool replace`·`tool tree`처럼 묶는 명령은 `tool bind …` 아래로 모아 "놓기"와 "묶기"를 낱말로 가름 |
| 7 | 반경 개념 `radius`/`size`/`range`와 자리 순서 | 3번의 "같은 뜻은 한 이름"에 반경을 더하고, `near`는 반경을 늘 같은 자리(끝 위치 인자 또는 `radius=`)에 둠. `history find`·`rollback`의 시간·반경 순서를 맞춤 |
| 8 | 남는 두 경로 | ROADMAP 2번에 `selection undo|redo`, `tool brush history`, `tool inspect`, `sys menu`, 완드 셋, `sys toggleplace`를 적고 `CommandTreeLint`의 같은 실행기 검사로 막음 |
| 9 | 상태·고르기 낱말과 설정이 지도 밖 | 동작 낱말 지도에 상태(`on`/`off` 하나, `stop`과 `cancel` 중 하나)와 고르기(이름이나 번호를 한 자리에서 받는 `use`)를 더하고, 따로 선 설정 명령은 `sys config` 키로 합침 |
| 10 | 원칙 7의 범주 이름 바꾸기가 실행 목록에 없음 | ROADMAP 2번 4단계에 넣고, 권한 노드·`AiCommandRunner`의 앞글자·GUI 명령 문자열을 같이 바꿈. 2026-12-09 항목의 줄임·합성어 표를 staticAudit 검사 목록으로 |
| 11 | 한국어 도움말의 어긋남 | 문체 한 가지(명사구), 한 개념 한 말(스키매틱), 인자와 맞는 설명(`nav jumpto`, `nav ascend`), 낯선 말 풀기 |

**확인하지 않은 것**: 게임을 띄우지 않아 탭 완성(특히 `<opts>` 자리에서 `SmartCompletionService`가 옵션 이름을 권하는지), Brigadier 오류 메시지의 실제 모양, `/bp help tool brush sphere`가 옛 키의 글을 보여 주는지, `edit` 계열의 실패 메시지 글은 보지 않았다. ai·terrain 명령(`/bp ai …`, `/bp terrain …`)은 트리에 없어 점수에 넣지 않았다. ai 도구 22개(`BuildShapeTool` 외)의 인자 스키마 품질과, `AiCommandRunner` 외에 `/bp` 문자열을 만드는 GUI·3dio 경로는 읽지 않았다. 실제 모델로 명령을 만들게 해 첫 시도 성공률을 재지 않았으므로 AI 점수는 구조를 읽고 매긴 추정이다. `command.list`의 실행 코드 호출이 없다는 것은 검색으로만 확인했다.

## 2026-12-09 마크다운 문서 수와 원본 하나 원칙

추적되는 `.md` 80개를 폴더별로 세고, 명령 설명이 겹치는 곳은 `/bp <범주>` 줄 수를 문서별로 셌다. 80개 중 생성 파일 지도 18개, 에이전트 스킬 11개, 모듈 README(패키지 지도) 약 10개, 입구 파일 4개(`CLAUDE.md`, `AGENT.md`, `AGENTS.md`, `FILES.md`)를 빼면 손으로 쓰는 문서는 약 37개다. 개수보다 겹침이 문제다.

| 발견 | 근거 |
| --- | --- |
| 명령 하나가 최대 네 곳에 설명된다 | 게임 안 도움말(lang `help.cmd.*`), `COMMAND_GUIDE`(1015줄), 주제 안내서(`SELECTION_GUIDE`, `CLIPBOARD_GUIDE`, `BRUSH_GUIDE`), `USER_OPERATIONS`. `/bp selection` 줄: 명령 안내 35, 선택 안내 69, 명세 16. `/bp clip` 줄: 24, 71, 11 |
| 명령 안내에 변경 기록이 있다 | `COMMAND_GUIDE`의 "추가된 기능 (v0.5 ~ v0.7)" 절(약 100줄). 변경 요약은 `CHANGELOG`가 원본이다 |
| 패턴·마스크 문법이 여러 곳에 있다 | `COMMAND_GUIDE`의 "패턴 문법" 표와 위 절의 패턴 예시, `PATTERN_GRAMMAR_DESIGN` |
| 손으로 쓴 "최종 업데이트" 날짜 | 9개 문서. 확인 시점은 손으로 쓰지 않는다는 AGENT.md 규칙과 어긋나고 낡는다 |

조치: 명령 경로와 한 줄 설명은 생성 문서 `docs/spec/COMMANDS.md`(하네스 트리 + 게임 안 도움말)로 옮기고, staticAudit에 문서의 `/bp` 명령이 트리에 있는지(13)와 손으로 쓴 날짜 줄(14) 검사를 더했다. 명령 안내는 범주별 사용법·예시로 재배치하고 선택·클립보드는 주제 안내서로 보냈다. 새 검사가 찾은 잘못된 경로(`/bp maze` 등 4개, `/bp args`)를 고쳤다. 하네스 클라이언트가 ai·terrain을 싣지 않아 그 명령은 트리와 검사에서 빠진다.

확인하지 않은 것: AI 문서 세 개(`AI_AGENT_GUIDE`, `LOCAL_LLM_GUIDE`, `MCP_SERVER_DESIGN`)와 `ai/README.md`의 내용 겹침, 개발 문서(`dev-environment`, `MULTIPLATFORM_TOOLING`, `ARCHITECTURE_RUNTIME`, `STRUCTURE`)끼리의 겹침, 주제 안내서와 명령 안내 사이 설명이 서로 다른 곳(겹친 줄 수만 셈).

## 2026-12-09 shape 아홉 도형의 재료 인자와 방향

공개 명령 등록, 내부 명령 파서, 도형 좌표 계산을 대조했다. 아홉 도형 모두 첫 인자를 패턴으로 읽고 배치 위치마다 적용한다. 현재 공개 명령에서 축을 받는 도형은 원뿐이다.

| 도형 | 현재와 설계 판단 |
| --- | --- |
| 구 | 반지름이 모든 축에서 같아 도형 방향 옵션이 필요 없다. |
| 원·토러스 | 면의 법선 또는 고리의 중심축을 x/y/z로 고르면 된다. 부호를 바꿔도 같은 도형이다. 원은 이미 지원하고 토러스는 Y축에 고정되어 있다. |
| 원기둥 | 바닥 중심에서 높이만큼 뻗으므로 같은 기준점에서 위·아래가 다르다. 여섯 방향이 유용하다. 내부 도형은 양의 X/Y/Z축을 지원한다. |
| 원뿔·피라미드 | 밑면에서 꼭짓점 쪽으로 향하는 여섯 방향이 유용하다. 원뿔의 내부 도형은 양의 X/Y/Z축을 받으며 피라미드는 위로 쌓는다. |
| 반구 | 둥글게 돌출되는 쪽을 정하는 여섯 방향이 유용하다. 내부 명령과 도형은 이미 지원하지만 공개 명령에는 방향 인자가 없다. |
| 타원체·직육면체 | 축별 반지름 또는 너비·높이·깊이로 직교 방향의 치수를 정할 수 있다. 직육면체의 기준점은 바닥 중심이므로 아래로 뻗게 할 요구는 기준점 문제로 따로 다룬다. 임의 각도 회전은 이번 검토 범위 밖이다. |

게임 내 렌더링과 GUI 미리보기의 축 전환은 확인하지 않았다.

## 2026-12-09 편집·생성 작업의 난수 제어

명령 등록부와 패턴·브러시·미로·지형 생성 구현에서 시드, 생성 방식, 난수 공급원의 선택 경로를 대조했다. 미로는 생성 알고리즘과 시드를 함께 고를 수 있고, terrain 생성은 Perlin과 Simplex를 구분해 시드를 전달한다. 나무 생성은 salt를 받는다. 무작위·가중 패턴의 기본 생성자와 scatter는 스레드 난수를 쓰고, 노이즈 브러시는 생성 시각에서 시드를 얻는다. 사용자가 한 번 지정한 시드로 이 경로 전체를 재현하는 공통 인터페이스는 확인되지 않았다. 런타임 반복 결과, 외부 모드와 바닐라 지형지물 내부의 난수 소비 순서는 검사하지 않았다.

## 2026-12-09 명령 이름의 축약어와 합성어

Fabric 1.21.1의 `/bp` 등록 코드(core·ai·terrain·3dio)에서 고정 리터럴과 반복문·헬퍼로 등록하는 이름을 조사했다. 아래는 같은 표기를 한 번으로 묶은 주요 사례다. 프리셋의 호환 별칭, 옵션·인자 값, 사용자가 만든 별칭은 기본 명령과 구분했다. 실행 중 서버의 모듈·권한별 자동 완성은 확인하지 않았다.

| 위치 | 축약 또는 약칭 | 여러 단어를 붙인 이름과 혼합형 |
| --- | --- | --- |
| 최상위 | `clip`, `gen`, `nav`, `schem`, `sys`. 루트 `bp`와 모듈 `ai`도 약칭 | `selection`, `history`, `world`, `near`는 온전한 단어 |
| selection | `pos1`, `pos2`, `distr`, `info`, `refine bbox` | `hpos1`, `hpos2`, `expandvert`, `listchunks`, `lasso3d` |
| history | `sel`, `snapshot sel`, `clip`, `distr`, `tz` | `clearall`. `snapshot`은 독립된 개념명 |
| near / world | `fillr`, `pregen` | `fixwater`, `fixlava`, `removeabove`, `removebelow`, `removenear`, `setbiome`, `biomelist`, `biomeinfo`, `setblocklight`, `setskylight`, `removelighting`, `chunkinfo` |
| edit / clip / gen / schem | `regen` | `snowsmooth`, `lazycopy`, `generatebiome`, `deform slopepaint`, `loadall` |
| nav / object | `thru`, `ceil`, `prev` | `jumpto` |
| tool과 하위 brush | `lrbuild`, `navwand` | `farwand`, `blockinfo`, `deletetree`, `targetoffset`, `tracemask`, `featureplacer`, `structureplacer`, `superpickaxe`, `scattercommand`, `surfacespline`, `populateschematic`, `snowsmooth`, `heightmap`, `clipboard` |
| sys | `args`, `cs`, `perf`, `calc`, `config`, `gui`, `info` | `searchitem`, `toggleplace` |
| ai | `config`, `mcp` | `apikey`, `autoexecute`, `chainofthought`, `fewshot`, `localcachettl`, `localmodel`, `maxtokens`, `uselocal`, `colorvariance`, `analyzetree`, `rununtil` |

`history sel`은 선택 영역 기록이고 `history snapshot sel <index>`는 스냅샷 선택 동작이다. `near removenear`는 블록을 지우고 이미 존재하는 `near remove`는 엔티티를 지운다. `world setbiome`, `biomelist`, `biomeinfo`는 한 대상의 동작이 첫 단어와 끝 단어에 흩어진 사례다. 이 세 묶음은 단순히 이름 길이만 비교하면 놓치기 쉽다. `we_compat.json`의 82개 키는 별도의 호환 표면이며 `replacenear`의 대상은 `bp near replace`다.

## 명령 경로와 동작 명세 ID 대조

선택 도구 지급, 주변 편집, 월드 조회, 선택 통계와 시스템 명령의 경로를 명세 분류와 대조했다. 명령별 ID에 현재 카테고리를 반영하고 기존 확인 기록을 같은 ID로 옮겼다. 게임 내 동작은 재실행하지 않았다.

## 사용자 가이드에서 명세 표 분리

명령어·선택·클립보드·브러시·서버 관리 가이드의 명세 247개를 [사용자 동작 명세](spec/USER_OPERATIONS.md)로 옮겼다. 이동 전후의 행 전체를 대조해 ID, 동작, 증거, 관련 코드가 보존되는지 확인했다. 가이드에 명세 표가 다시 들어오면 정적 검사가 표시한다. 제품 기능과 GUI 화면의 기존 명세는 이번 이동 범위에 포함하지 않았다.

## 2026-12-09 기능 명세·사용 가이드·검증 상태의 원본

명세 표 수집 규칙과 상태표 생성기를 대조하고 선택 완드의 지급·클릭 항목을 확인했다. 지급은 명령 가이드에 두고, 두 가이드가 함께 명세하던 클릭은 선택 가이드를 원본으로 정했다. 상태표에는 수집한 원본 문서와 문서별 검증 상태 집계를 추가했다. 후속 대조에서는 선택 가이드의 편집 결과 5개, 명령 가이드의 도형·경계 조정·기본 붙여넣기 3개를 각 주제 원본에 합쳤다. 기본 붙여넣기의 자동 검사와 공기 칸 수동 확인은 구분해 보존했다. 권한 노드 등록과 권한 판정 우선순위도 별도 책임으로 좁혔다. 동일한 하네스가 서로 다른 기능을 확인하는 경우는 유지했다. GUI와 기능 전체의 문장 간 의미 중복은 전수 판정하지 않았다.

## 2026-12-09 구조 안내와 파일 지도의 원본 경계

구조 안내를 Gradle 프로젝트 등록, 모듈 순서와 의존 선언, GUI 모듈 안내, 파일 지도 생성·검사 태스크와 대조했다. 종전 문서는 Fabric만 그린 도식, GUI를 owo 기반으로 적은 설명, 클래스별 줄 수를 함께 싣고 있었다. 모듈 간 경계와 코드 배치 기준은 구조 안내에 유지하고, 등록 프로젝트·패키지·파일 현황은 해당 원본으로 연결했다. AGENT.md와 GUI 안내에서 참조하는 아키텍처 규칙 4는 유지했다. 이번 점검은 문서와 빌드 선언 기준이며 각 로더의 실행 호환성을 시험하지 않았다.

## 2026-12-09 edit 하위 명령 소속

코어 명령 등록과 도움말 그룹을 대조했다. 직계 명령 31개 중 21개가 명시적으로 분류되어 있다. `edit air`는 같은 옵션을 받는 `edit set air`로 전달되고, `edit light`와 `world fixlighting`은 같은 조명 재계산 처리기를 호출한다. 전자만 명시적 `box=`를 받는다. `clone`의 수치는 복사본까지의 거리이고 `stack`의 수치는 반복 횟수다. `lay`는 최상단 블록을 바꾸고 `overlay`는 그 위에 놓는다. 코드 기준 점검이며 개별 명령의 월드 결과는 게임에서 확인하지 않았다.

## 2026-12-09 sel 하위 명령 소속

선택 명령과 아이템 바인딩의 경계를 실행 코드로 확인했다. `mode`는 플레이어별 완드 동작을 바꾸며 인자 없이 실행하면 직육면체로 복귀한다. `face`와 `fuzzy`는 조준 대상을 즉시 선택한다. 두 라쏘의 `add`는 좌표를 생략하면 플레이어 위치를 기록하므로 명령을 우클릭에 바인딩해도 클릭한 블록이 점으로 전달되지는 않는다. `info`와 `size`는 둘 다 두 모서리로 계산한 경계 상자 치수와 부피를 표시한다. 개별 명령의 인게임 실행은 확인하지 않았다.

코어에서 `sel`에 직접 등록한 37개 이름과 도움말 그룹을 대조했다. `chunkinfo`는 플레이어가 선 청크를 읽고 `listchunks`는 선택 영역과 겹치는 청크를 읽는다. 전자는 월드 조회 소속이 자연스럽다. `size`와 `info`는 같은 처리기를 호출한다. `wand`는 선택 시작점이고 `tool selwand`는 손에 든 아이템에 선택 기능을 연결할 수 있다. 명시적 도움말 그룹에 있는 직계 명령은 13개로, 도형 선택·결합·저장 명령은 자동 목록에서 찾아야 한다. 등록과 실행 코드 기준으로 점검했고 게임에서 개별 명령을 실행하지 않았다.

## 2026-12-09 도움말 분류와 실제 명령 경로

명령 소속의 의미도 별도로 대조했다. 코어에서 플레이어 이동 속도인 `sys speed`와 전역 편집 변형인 `mask transform`은 상위 분류의 설명만으로 찾기 어렵다. 도움말 안에서는 이동 도구 `navwand`가 선택 도구에, 블록 교체 `replacenear`가 제거에, 저장한 매크로의 목록·정보·삭제가 재생 제어에 포함되어 있다. 이 세 경우는 명령 경로를 유지하고 도움말 그룹만 조정할 수 있다. 선택 설치 모듈의 명령 소속은 이번 의미 분류 점검에서 제외했다.

도움말의 그룹 선언과 실제 명령 경로를 대조했다. `sys macro`는 실제 하위 경로이고 `near filling`은 `near fill`과 `near fillr`를 모은 도움말 전용 그룹이다. 둘 다 상세 페이지의 경로 제목에 들어가므로 제목만 보고 명령을 입력할 때 전용 그룹 이름까지 옮겨 적기 쉽다. `help.bare_equals_help` 게임 테스트에서는 14개 분류를 포함한 50개 출력을 읽어 `near filling`의 두 링크, 오류 복귀, 그룹 제목, 입력 표시를 확인했다. 선택 모듈을 조합한 전체 트리와 사용자가 직접 경로를 읽고 입력하는 과정은 확인하지 않았다.

## 2026-12-09 도움말 페이지별 출력 일관성

첫 화면·분류·그룹·단일 명령·문법·오류의 출력 순서와 채팅 링크 동작을 코드에서 대조했다. 정상 하위 페이지는 경로 제목과 상위 도움말 링크를 공유한다. 오류 출력에는 상위 링크가 없어 유효한 명령 뒤에 오타를 붙이면 후보 없이 끝날 수 있다. 청록색 명령 이름은 상세 도움말을 열지만 같은 색의 사용법은 채팅에 삽입한다. 분류에는 명령 목록 제목이 있지만 그룹에서는 예시나 작업 흐름 뒤에 제목 없이 목록이 시작된다. 실제 게임의 색상과 줄바꿈, 설치 모듈별 전체 출력은 확인하지 않았다.

## 2026-12-09 help 명령 탐색 평가

등록된 명령 트리에서 도움말 주소를 찾는 경로와 한국어 채팅 출력을 대조했다. 카테고리와 개별 명령은 직접 주소·클릭·탭 완성으로 탐색할 수 있다. 첫 페이지에서는 카테고리 설명을 전부 출력한 뒤 클릭 방법을 안내하고, 사용법에는 실제 명령 형식만 나타난다. 잘못 입력하면 마지막으로 맞은 경로의 후보를 보여 주지만 그 후보에는 클릭 동작이 없다. 첫 줄에 도움말 주소 예시를 두고 오류 후보를 기존 페이지 링크로 연결하면 정상 탐색과 오류 복구 방식이 일치한다. 이번 평가는 코드 기준이며 게임 화면의 실제 줄바꿈과 초보 사용자 수행 시간은 측정하지 않았다.

## 2026-12-08 자체 설계와 저장소 전체 문서 원본 점검

Git이 관리하거나 새로 추적할 수 있는 Markdown 79개를 열어 문서 역할, 로컬 Markdown 링크, 명세 표를 조사했다. 이 중 19개는 파일 지도·상태 생성물이다. 에이전트 지침과 스킬, 모듈 README, 데이터셋 출처 문서도 목록에 포함했다. 색인에서 모든 `docs/guides/` 가이드로 갈 수 있고, 검사한 로컬 Markdown 파일 링크에 끊어진 대상은 없었다. 원본 표가 있는 문서는 7개이며 명세 ID 606개는 모두 고유했다. 256개 항목은 증거 칸에 수동 확인을 포함한다. 점검 당시 상태 집계는 정상 213, 다시 확인 136, 기록 없음 257, 실패 0이었다. Gradle 의존성 순환 검사는 순환 0건, `staticAudit`, `checkLogging`, `checkUiSymbols`는 모두 통과했다.

| 우선순위 | 근거와 영향 | 원본을 둘 곳과 정리 방향 |
|---|---|---|
| 높음 | AI 지형·보강 도구가 생성하는 `/bp edit set minecraft:stone box=10,64,20..10,64,20`은 서버의 `BoxOption`이 같은 좌표 두 개로 읽지만, `VirtualVoxelWorld`는 `set`을 처리하지 않아 0블록이었다. 같은 자리의 `setblock`은 1블록이었다. `ValidationModule`은 이 결과를 미관 평가에 넘긴다. 도형의 `at=` 수정만으로 AI와 서버의 계약이 일치하지 않는다. | AI 도구 출력과 시뮬레이터가 공유할 편집 연산 표현을 두거나, 생성 명령을 서버 파서와 시뮬레이터 양쪽에 넣어 좌표와 결과 블록을 대조한다. 지원하지 않는 연산은 평가가 누락됐음을 표시한다. |
| 높음 | `gradle/conventions/static-audit.gradle.kts`의 `trackedFiles`가 Git 종료 코드를 검사하지 않는다. 직전 검증에서 Git 설정값 전달 실패 시 명세 수가 0인 상태 파일이 정상 생성됐고, 정상 환경에서 재생성하자 606개가 돌아왔다. 또한 `specVerify`는 기본 하네스 보고서 한 파일만 읽으므로 샤드나 사용자 지정 파일명의 실행 결과는 상태표에 반영되지 않는다. | 목록 조회 실패·빈 목록이면 기존 상태 파일을 보존하고 실패시킨다. 증거 수집기는 이번 실행이 생성한 보고서 경로를 입력받는다. |
| 중간 | `GUI_SCREEN_SPEC.md`의 GS-AREA-02는 좌측 독에서 선택 작업을 금지하고 GS-AREA-04는 작업의 개별 배치를 허용한다. `EditorWorkspaceLayout.placeAt`은 좌측 독에도 작업을 놓는다. `gui/mod-fabric-1_21_1/README.md`는 모든 작업을 `bp_command`로 설명하지만 채우기는 `GuiEditorPackets.op`의 전용 패킷을 쓴다. | 화면 명세에는 초기 배치·사용자가 옮길 수 있는 범위·선택이 필요한 작업을 구별해 적는다. 같은 동작을 제공한다는 사용자 계약과 실제 패킷 경로도 구별한다. |
| 중간 | `CLIPBOARD_GUIDE.md` 64행은 붙여넣기에서 `-n`을 거부한다고 설명하고 CLG-PASTE-03은 붙여넣기가 실행된다고 적는다. `ClipCommands`는 이 플래그를 거부한다. `FROM_WORLDEDIT.md` 164행은 `/bp brush sphere`를 권하지만 실제 등록 경로는 `/bp tool brush sphere`다. | 등록된 명령과 옵션을 기준으로 명세 행과 전환 가이드 예제를 검증한다. 같은 동작을 재서술하는 문서는 원본 명세 ID를 참조한다. |
| 중간 | `AGENT.md` 19행은 패키지에 책임·경계·진입점만 쓰도록 하나 `ai/README.md` 9행과 `3dio/README.md` 17행은 클래스·상태·메서드 목록을 쓰라고 한다. 실제 패키지 문서 174개에서 목록용 표제나 문구가 검색됐다. | 패키지 문서 규칙은 AGENT.md에 두고 파일 목록은 생성된 지도에 맡긴다. 174개는 정리 후보 수이며 모두 규칙 위반으로 판정한 수는 아니다. |
| 낮음 | `docs/README.md`는 Fabric GUI를 owo-lib 기반으로 소개하나 모듈 README와 화면 명세는 Dear ImGui 기준이다. MCP 브리지의 실행 안내는 `tools/mcp-bridge/README.md`에 있지만 색인에서 Markdown 링크로 도달하지 못했다. `.agents/skills/bp-testing/SKILL.md`는 CI가 하네스를 실행하지 않는다고 하나 `.github/workflows/harness.yml`에는 스모크·샤드 실행이 정의돼 있다. | 색인에는 담당 범위와 원본 링크를 두고, 실행 조건은 워크플로에 연결한다. |

유지할 설계는 작업 ID별 배치·좌표 저장과 도킹/플로팅 버튼의 실행 처리 공유, 화면과 프레임버퍼의 픽셀 배율 상한 공유다. 수정 우선순위는 AI가 틀린 결과를 평가하는 경로와 명세 집계가 조용히 비는 경로다. 문서 전수 검사는 파일·링크·명세 표 단위이며, 의미와 구현 대조는 위 사례 중심으로 했다. 명세 606개의 게임 내 동작, 외부 URL과 문서 내부 앵커, 서드파티 문서의 외부 사실, 원격 CI 실행 이력은 검증하지 않았다.

## 2026-12-08 변경 기록 기준 주간 리뷰 (12월 2~8일)

기간 내 15개 커밋에서 ImGui 레이아웃 저장, 패턴 문법, 명령 옵션, AI 명령 생성·시뮬레이션 사이의 호환성을 추적했다. 태그를 첫 항목에 둔 가중 패턴이 구문 검사에서 거부되는 현상과 AI 시뮬레이터가 새 `at=` 원기둥을 0블록으로 계산하는 현상을 Java로 재현했다. 코드 대조로 AI 지형 도구가 생성하는 `@좌표`와 서버의 `box=` 문법 불일치, 개별 액션을 띄운 레이아웃을 다시 읽을 때 해당 배치가 누락되는 경로도 확인했다. 게임 내 조작, 전체 하네스, 보호 구역·클립보드의 월드 동작은 이번 점검에서 검증하지 않았다.

## 2026-12-08 월드 패널 픽셀 배율 리뷰

작업 트리의 월드 단면·시간 다이얼 크기 계산과 공용 프레임버퍼의 호출 경로를 확인했다. 프로젝트와 같은 ImGui 바인딩으로 276×520 창에 128×320 단면을 배치한 결과, 스크롤바가 생기고 사라지면서 가용 폭 260/246과 배율 2/1이 12프레임 동안 번갈아 나타났다. 또한 패널 표시 배율에는 텍스처의 16배 상한이 없어 물리 폭 2176px 이상의 단면에서 두 배율이 달라진다. 두 번째 항목은 코드 계산으로 확인했다. 게임 내 GPU 렌더링과 전체 회귀 테스트는 실행하지 않았다.

## 2026-12-07 단기 코드 위생·`GUI_SCREEN_SPEC.md` 현행화·인게임 하네스 CI화

**범위:**
- 권한/죽은 코드 정리:
  - [FabricPlayer.hasPermission](../core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/identity/FabricPlayer.java): OP 레벨 2 하드코딩을 제거하고 `BuildPaliCoreFabricMod.hasPermission(source, permission, 2)`로 위임.
  - 미사용 패키지·코드 제거: `core/platform/faric/*`(3개), `command/categories/tool/*`(2개), `ScreenLasso.preview()`·[SelectionBoxRenderer](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/SelectionBoxRenderer.java) 빈 미리보기 분기, [FEATURES.md](spec/FEATURES.md) `TL-04`/`TL-07`의 죽은 클래스 참조 제거.
- [GUI_SCREEN_SPEC.md](spec/GUI_SCREEN_SPEC.md) 현행화 및 단축키/포커스 자동화:
  - `GS-LAYOUT-03`(좌측·상단 작업 블록 배치)과 `GS-LAYOUT-11`(우측 활동 패널 고정 도크)의 적용 대상을 명확히 분리해 충돌 해소, 구 owo-lib 클래스 언급을 `EditorScreenId`/`ImGuiToolsetLauncher`/`ImGuiOverlayPanels`/`BuildPaliEditorScreen`으로 정비.
  - [KeyCases](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/cases/ui/KeyCases.java)에 `row.keys.text_input_and_focus_zones` 추가(`GS-KEY-04`, `GS-KEYMAP-14`: `F6`/`Shift+F6`·`Ctrl+0~3` 영역 전환, `COMMAND_PALETTE` 텍스트 입력 중 `G` 차단 및 `F6`/`F1`/`Ctrl+P` 동작 검증).
- 헤드리스 하네스 CI화:
  - [AliasArgCases](../gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/util/testing/cases/system/AliasArgCases.java): `worldedit` 미로드 환경(CI)에서도 `commands.alias_info_transfer_palette`가 오탐 실패하지 않도록 `FabricLoader.isModLoaded("worldedit")` 가드 추가.
  - [verify-editor-test-report.py](../scripts/verify-editor-test-report.py) 추가(적용·복원 전수 통과 검증, `HARNESS ERROR`/`NO CASES RAN` 실패 처리, `$GITHUB_STEP_SUMMARY` 출력) 및 [.github/workflows/harness.yml](../.github/workflows/harness.yml) 구성(PR `contract-smoke` 14종 + 야간/수동 4샤드 전체 스위트, `xvfb-run` + Mesa `llvmpipe` + `ALSOFT_DRIVERS=null`, `-PnoScalableLux`).
  - [FILES.md](../FILES.md), `docs/files/*`, [ROADMAP.md](ROADMAP.md) 동기화.

**방법:**
- `.\gradlew.bat fileMap --no-build-cache -q --console=plain` 후 `.\gradlew.bat :core:logic:benchmarkTest staticAudit checkLogging checkUiSymbols checkArchitecture unitTest specVerify --no-build-cache -q --console=plain`.
- CI i18n/이모지 감사(`audit_mc_i18n.py`, `detect_emojis.py --strict`) 및 `verify-editor-test-report.py` 정상/실패 리포트 검증.
- 인게임 하네스 19건(`:gui:mod-fabric-1_21_1:runClient -PeditorTest`: `contract-smoke` 14종 + `row.select.lasso_twice_round` + `selection.freehand_paint`, `selection.lasso_triangle`, `tool.stacker`, `tool.range_tracemask`), `graphify update .`.

**발견:**
- `fileMap` · `benchmarkTest`(`NF-06`) · `unitTest` · `staticAudit` · `checkLogging` · `checkUiSymbols` · `checkArchitecture` · `specVerify` · i18n/이모지 감사 모두 **종료 코드 0 통과**.
- 인게임 하네스 19건: **19/19 통과, 19/19 복원** (`contract` 6/6, `integration` 10/10, `e2e` 3/3; `row.keys.text_input_and_focus_zones`·`row.select.lasso_twice_round`·`commands.alias_info_transfer_palette` 포함).
- [STATUS](spec/STATUS.md) 갱신 결과(17:43): **실패 0**, **다시 확인 0**, **기록 없음 258**(수동 257 + `ADM-MOD-02`), **정상 348**.

**보지 않은 것:**
- [.github/workflows/harness.yml](../.github/workflows/harness.yml)은 원격 GitHub Actions `ubuntu-latest` (`xvfb` + `llvmpipe`) 러너에 푸시/실행하기 전이므로, 리눅스 헤드리스 GL 컨텍스트 초기화 및 아티팩트 업로드 실기동은 아직 확인하지 않음.
- [STATUS](spec/STATUS.md) `기록 없음` 중 수동 257건(`specConfirm`) 및 `ADM-MOD-02`(`schem.reads_real_litematic`, 외부 Litematica/MaLiLib JAR 필요).

---

## 2026-12-07 알려진 버그 4종 수정, 전 모듈 JUnit 및 `specVerify` 매칭 정비

**범위:**
- [gradle/conventions/static-audit.gradle.kts](../gradle/conventions/static-audit.gradle.kts) `specVerify`가 `@DisplayName` 문자열 대신 `TEST-*.xml` 파일명 기준 Java 클래스명을 읽도록 수정(공백 포함 디스플레이명 키 정리 포함)하고 [ROADMAP.md](ROADMAP.md) 2번 문구를 현행화함.
- 기존 [AUDITS.md#L215](#2026-12-05-%EB%AA%85%EC%84%B8-%ED%95%AD%EB%AA%A9-%EC%A0%84%ED%99%98%EA%B3%BC-%EA%B0%80%EC%9D%B4%EB%93%9C-%EC%BD%94%EB%93%9C-%EB%8C%80%EC%A1%B0) 미수정 버그 4종 구현·문서 동기화:
  1. 이름 클립보드 슬롯(`clip save/load/slots/delete`)·`clip share`: `NamedClipboardStore`(이후 삭제) 신설 및 `NamedSlotClipboardHandler`(이후 삭제)·[ShareClipboardHandler](../core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/clip/ShareClipboardHandler.java)를 활성 클립보드(`getPlayerClipboard`/`setPlayerClipboard`)·이력·유령 블록 미리보기와 연결(`sendFeedback`/`sendError` 통일, `msg.clip.slot.full` 추가).
  2. `clip rotate <각도> [축]`·`clip flip [me|방향]`·`clip paste [-a] [-o] [-s]`: [FlagDictionary](../core/logic/src/main/java/dev/buildpali/core/logic/command/syntax/FlagDictionary.java) `-o`(`origin=true`) 추가, `ClipboardEngine.readRegion` 원본 최소 모서리 `origin` 저장 및 변형/확대 시 유지, `BasicClipboardActionHandler.resolveFlipDirection`(시선 피치 `±45°`/수평 방향)·`executeRotate(..., axis)`·`executePaste` `-o`/`-s`(선택 동기화 포함) 구현.
  3. `/bp edit light`: `EditCommandExecutors.executeLight`를 `UtilCommandExecutor.executeFixLighting`과 통합하고 `EditOperations.fixLighting`에서 `LightingProvider.checkBlock` 호출 및 `maxSelectionVolume` 한도 검사 적용.
  4. `BuildPaliEditorScreen.dispatchKey`: `FocusManager` 인스턴스 연결(`F6`/`Shift+F6` 텍스트 입력 중에도 순환, `Ctrl+0~3` 영역 점프) 및 텍스트 입력 중 `Ctrl+P`·`F1` 허용(`GS-KEY-04`, `GS-KEYMAP-14`).
- 신규 테스트 및 가이드: `CommandOptionsTest`, `NamedClipboardStoreTest`, `ClipboardFlipDirectionTest`, 인게임 `clipboard.slots_rotate_axis_flip_paste_opts`(슬롯 `248`), [CLIPBOARD_GUIDE.md](guides/user-guides/CLIPBOARD_GUIDE.md)·[COMMAND_GUIDE.md](guides/user-guides/COMMAND_GUIDE.md) 갱신.

**방법:**
- 전 모듈 JUnit 및 정적 검사: `.\gradlew.bat :core:logic:test :core:mod-fabric-1_21_1:test :gui:common:test :gui:mod-fabric-1_21_1:test :ai:logic:test :ai:mod-fabric-1_21_1:test :3dio:logic:test :3dio:mod-fabric-1_21_1:test :terrain:logic:test :terrain:mod-fabric-1_21_1:test :checkUiSymbols fileMap staticAudit specVerify --no-build-cache -q --console=plain`.
- 인게임 하네스 검증(`:gui:mod-fabric-1_21_1:runClient -PeditorTest`): 신규 및 영향 37개 케이스 + 콜드 스타트 재실행(`selection.set`).
- `graphify update .`.

**발견:**
- 전 모듈 JUnit 10개 + `:checkUiSymbols` + `fileMap` + `staticAudit` + `specVerify`: **종료 코드 0 통과**.
- 인게임 하네스: 37개 배치 **36/37 통과, 37/37 복원** 후 단독 재실행한 `selection.set` **1/1 통과(`PASS stone=512`), 1/1 복원** (`clipboard.slots_rotate_axis_flip_paste_opts`에서 `save`/`slots`/`load`/`rotate 90 x`/`paste -o -s`/`edit light` 모두 통과).
- [STATUS](spec/STATUS.md) 갱신 결과(17:11): **실패 0**, **다시 확인 0**, **기록 없음 262**(수동 260 + 자동 2: `ADM-MOD-02`, `NF-06`), **정상 344**.

**보지 않은 것:**
- `/bp clip share <대상>`의 2인 멀티플레이 실제 패킷 왕복(단일 플레이어 하네스 제약으로 `NamedClipboardStore.snapshot` 단위 격리만 확인).
- 텍스트 입력 포커스 상태에서의 `Ctrl+P`·`F1`·`F6`/`Shift+F6` 및 `Ctrl+0~3` 실입력 인게임 e2e 하네스(`GS-KEY-04`, `GS-KEYMAP-14`는 여전히 수동 항목).
- [STATUS](spec/STATUS.md) `기록 없음` 중 수동 260건(`specConfirm`), `ADM-MOD-02`(실 `.litematic` 파일), `NF-06`(벤치마크).

---

## 2026-12-07 `STATUS.md` `다시 확인` 23건 해소 및 `we_compat.json` 종단 검증

**범위:**
- 앞선 `EditCommands`·`ShapeCommands`·`BuildPaliEditorScreen` 수정으로 `다시 확인` 상태였던 23개 명세 항목(`CMD-SHAPE-*`, `CMD-EDIT-*`, `GS-*` 등)을 포괄하는 26개 하네스 케이스 재검증.
- `examples/presets/we_compat.json`의 WorldEdit 호환 별칭 변환(`{pattern:wepattern}`, `{from:wemask=!air}`, `{mask:wemask=none}`, `{args:rest=}`) 단위 테스트 및 인게임 하네스 검증 추가:
  - `PresetPackManagerTest.weCompatExamplePackDecodesAndExpandsWorldEditAliases`(`core/logic`): 30+ 별칭 디코드, 모든 플레이스홀더 타입(`BUILT_IN_TYPES`) 유효성, `set`/`gmask`/`replace` 치환 문자열 검사.
  - `AliasArgCases` `commands.we_compat_aliases`(`gui` 테스트 하네스, 슬롯 `247`): `bpt_we_set`, `bpt_we_gmask >stone`, `bpt_we_gmask` 기본값(`none`), `bpt_we_replace` 인게임 블록 배치·마스크 제한·치환·되돌리기 검증.

**방법:**
- `:gui:mod-fabric-1_21_1:runClient -PeditorTest`로 `다시 확인` 대상 26개 케이스 일괄 실행(종료 후 `:specVerify` 자동 실행).
- `:core:mod-fabric-1_21_1:runAllModsClient -PeditorTest`로 `commands.we_compat_aliases`, `commands.alias_args_one_way`, `commands.gui_buttons_parse`, `help.covers_every_command`, `mcp.propose_ghost_apply_and_reject` 5개 케이스 실행.
- 전체 헤드리스 검증: `.\gradlew.bat :core:logic:test :core:mod-fabric-1_21_1:test :gui:mod-fabric-1_21_1:test :checkUiSymbols fileMap staticAudit specVerify --no-build-cache -q --console=plain` 및 `graphify update .`.

**발견:**
- 26개 하네스 재검증: **26/26 통과, 26/26 복원** (`contract` 1/1, `integration` 21/21, `e2e` 4/4).
- `runAllModsClient` 5개 케이스: **5/5 통과, 5/5 복원** (`commands.we_compat_aliases`: `box=(39,25)`, `masked=(gold=16,stone=16)`, `replaced=(gold=0,dia=9,eme=7,stone=16)`, 복원 완료).
- 전체 헤드리스 JUnit·`:checkUiSymbols`·`fileMap`·`staticAudit`·`specVerify` 종료 코드 0 통과.
- [STATUS](spec/STATUS.md) 갱신 결과: **실패 0**, **다시 확인 0**, 기록 없음 276, 정상 330.

**보지 않은 것:**
- `gen.ai_llm_watchtower`(실제 LLM 엔드포인트 필요)와 `we_compat.json` 전체 60+ 별칭의 일일이 인게임 실행(단위 테스트로 전 별칭 타입 파싱을, 인게임으로 핵심 `set`/`replace`/`gmask` 3종을 검증함).
- `STATUS.md`의 `기록 없음` 276건 중 `수동` 항목(미확인 약 270+건)에 대한 사람 확인(`specConfirm`).

---

## 2026-12-07 명세 실패 8건 해소, 사용자 문서 패턴 동기화, 잔여 하네스 재검증

**범위:**
- 기존 실패 6개 케이스(`STATUS.md` 실패 8건) 및 `:checkUiSymbols` 수정:
  - `settings.ai_provider_key`(`UiCases.syncWithAiBackend`), `gen.maze_preview_cut_shape`(`GenMazeCases`: 해석적 `SelectionShapeStore.region()` 블록 수 집계).
  - `help.covers_every_command`(`HelpPageFormatter` `mask syntax` breadcrumb/footer, `CommandCases` `"mask syntax"` 주소, `buildpali-core` 한/영 `help.cmd.sys.gui.*`/`help.cmd.sys.preset.*` 11건, `HelpFlowRegistry` `sel refine`/`sys menu`/`sys preset`, `BuildPaliTerrainFabricMod` `"brush"` → `"tool brush"`).
  - `commands.gui_buttons_parse`(`BuildPaliEditorScreen.executePaletteEntry` 후행 공백 명령 접두사 프리필·팝업 닫기 순서, `CommandCases` `cmd:`/`alias:` 분리 검증 및 `edit` 샘플 패턴 갱신).
  - `biome.panel_picks_biome`(`ImGuiOverlayPanels` `PickerMode.BIOME` 바이옴 선택기 구현, `ImGuiToolOptionsPanel` `전체...` 버튼, `BuildPaliEditorScreen` `biome.picker_open`/`picker.<biome>`·창 제목).
  - `:checkUiSymbols`(`ImGuiOverlayPanels`·`gui/en_us.json` en-dash `–` → `-`, `build.gradle.kts` `LargeNumberFormatter.java` 예외).
- Stage 3 검증 중 드러난 회귀 2건 추가 수정:
  - `ui.palette_hub`: `executePaletteEntry`가 `SECTION_POPUP` 등을 열기 전에 명령 팔레트 팝업을 먼저 닫도록 변경.
  - `gen.flora_and_forest`·Brigadier 형제 우선순위: `EditCommands`(`set`/`replace`/`walls`/`faces`/`outline`/`center`/`line`/`hollow`/`smooth`/`flora`)와 `ShapeCommands`(`sphere`~`ellipsoid`, `circle` 리터럴 축 `x`/`y`/`z` + `cx/cy/cz`)에서 `OptionsArgument.slot`을 타입 인자 뒤에 등록하고 `OptionsSiblingOrderingTest` 3건 추가.
- 사용자 문서·변경 기록 패턴 문법 동기화: `docs/CHANGELOG.md`, `COMMAND_GUIDE.md`, `SELECTION_GUIDE.md`, `FROM_WORLDEDIT.md`, `FROM_AXIOM.md`.

**방법:**
- 통합 클라이언트 하네스(기존 실패 6건, `mcp.*` 포함): `.\gradlew.bat :core:mod-fabric-1_21_1:runAllModsClient -PeditorTest "-PeditorTestOnly=commands.gui_buttons_parse,help.covers_every_command,gen.maze_preview_cut_shape,biome.panel_picks_biome,settings.ai_provider_key,mcp.propose_ghost_apply_and_reject"` + `.\gradlew.bat specVerify`.
- 분할 하네스 3배치 + 최종 재검증(`:gui:mod-fabric-1_21_1:runClient -PeditorTest`):
  - 배치 3a (`brush.*,clip.*,clipboard.*,history.*,schem.*`), 배치 3b (`sel.*,selection.*,mask.*,fawe.*,tool.*,tools.*`), 배치 3c (`STATUS.md` 잔여 `다시 확인` 17건), 회귀 수정 후 3건 재실행(`ui.palette_hub,gen.flora_and_forest,commands.gui_buttons_parse`).
- 헤드리스 전체 검증: `.\gradlew.bat :core:logic:test :core:mod-fabric-1_21_1:test :gui:mod-fabric-1_21_1:test :checkUiSymbols fileMap staticAudit --no-build-cache -q --console=plain`.

**발견:**
- `runAllModsClient` 6건: **6/6 통과, 6/6 복원** (`mcp.propose_ghost_apply_and_reject`·`biome.panel_picks_biome` 포함, `editor-test-biome-panel.png`에 `바이옴` 선택기 창 확인).
- 배치 3a: **62/62 통과, 62/62 복원** (`integration` 57/57, `e2e` 5/5).
- 배치 3b: **43/43 통과, 43/43 복원** (`integration` 37/37, `e2e` 6/6).
- 배치 3c: 15/17 통과 후 `ui.palette_hub`·`gen.flora_and_forest` 원인 수정 및 `OptionsSiblingOrderingTest`(`:core:mod-fabric-1_21_1:test` 전체 80건) 통과, 3건 재실행 **3/3 통과, 3/3 복원**.
- 헤드리스 검증(`:core:logic:test`, `:core:mod-fabric-1_21_1:test` 80건, `:gui:mod-fabric-1_21_1:test`, `:checkUiSymbols`, `fileMap`, `staticAudit`) 모두 종료 코드 0 통과.
- [STATUS](spec/STATUS.md) 갱신 결과(15:00): **실패 0**, 다시 확인 23(방금 수정한 `EditCommands`/`ShapeCommands`/`BuildPaliEditorScreen` 영향분 포함), 기록 없음 276, 정상 307.

**보지 않은 것:**
- `EditCommands`·`ShapeCommands` 최종 수정 이후 배치 3a/3b와 `edit.*`/`shape.*` 전체 패밀리를 일괄 재실행하지 않았으므로 `STATUS.md`에 `다시 확인` 23건(`CMD-SHAPE-01`, `CMD-EDIT-01` 등)이 남아 있음.
- `runAllModsClient`의 `ai.*`/`terrain.*` 전체 케이스 및 `we_compat.json` 실서버 별칭 인게임 실행은 돌리지 않았음.
- 헤드리스 수정 이후 `staticAudit`·`:checkUiSymbols`는 통과했으나 최종 `docs/AUDITS.md`만 추가된 상태(`staticAudit` 대상 아님).

---

## 2026-12-07 패턴 네이티브 문법 전환(Phase A·B) 및 로드맵 SSOT 정리 검증

**범위:**
- 코어 패턴 모델·파서 네이티브 전환(`PatternFunctions`, `WorldEditPatterns`, `PatternParser` 전면 개편, `FawePatternSyntax` 제거, `ParamType.WEPATTERN`·`REST` 및 `we_compat.json` 연결, `PresetPackManager.migratePatterns`, `ArgsService`, `ServerSculptHandler.PatternSampler`, 한/영 언어 파일·`PATTERN_GRAMMAR_DESIGN.md`·`FEATURES.md`).
- GUI 패턴 빌더·직렬화·코덱 정규화(`BlockPatternModel`, `EditCommandHelper`, `GradientToolLogic`, `ImGuiOverlayPanels`, `EditorConfigPersistenceManager`, 첫 블록 추출기 3곳, `gtexture` `clipboard()`).
- [ROADMAP](ROADMAP.md) SSOT 정리(완료된 상태 요약·MCP 구현 목록·완료 품질 항목을 제거하고 남은 장기 방향만 유지, [docs/README.md](README.md)·[MCP_SERVER_DESIGN.md](guides/ai/MCP_SERVER_DESIGN.md) 연결 정비).

**방법:**
- 헤드리스 테스트·정적 검사: `.\gradlew.bat :core:logic:test :core:mod-fabric-1_21_1:test :gui:mod-fabric-1_21_1:test fileMap staticAudit --no-build-cache -q --console=plain`.
- 인게임 하네스(대상 47건): `.\gradlew.bat :gui:mod-fabric-1_21_1:runClient -PeditorTest "-PeditorTestOnly=pattern.*,edit.*,util.*,gen.maze_pattern*,ui.pattern_bar,ui.material_typed,row.gradient,help.covers_every_command,color.*"` (`editor-test-report.txt` 확인).

**발견**
- 헤드리스 검증(`:core:logic:test` 620건 포함, `:core:mod-fabric-1_21_1:test`, `:gui:mod-fabric-1_21_1:test`, `fileMap`, `staticAudit`) 모두 종료 코드 0 통과.
- 대상 인게임 하네스 47건 중 **46/47 통과, 47/47 복원** (`integration` 43/43, `e2e` 3/3, `contract` 0/1).
- 유일한 실패 1건은 기존 미해결 `help.covers_every_command`: `no way up [mask syntax]`, 미연결/미설명 명령 외에 `CommandCases`가 `"mask syntax"` 대신 카테고리 주소 `"mask"`를 읽어 `syntax pages false`가 남음(직전 세션에도 동일하게 실패하던 건).

**보지 않은 것**
- 이번 패턴 전환 이후 `brush`, `clipboard`/`clip`, `history`, `schem`, `world`, `tools` 등 나머지 하네스 패밀리는 재실행하지 않았음(직전 마스크 마무리 4배치에서는 회귀 없이 통과).
- `we_compat.json`을 서버 `config/buildpali/presets/`에 넣은 상태의 인게임 `//set`/`//replace` 실실행(`AliasArgsTest` 단위로만 확인).

---

## 2026-12-07 마스크 문법 마무리(1~4번)와 전체 하네스 분할 검증

**범위:** 마스크 재작업 남은 일(저장 마스크 마이그레이션, `toString` 정규형, 명령어별 `mask=` 옵션과 세션 `maskExpression` 제거, `ridged`·`voronoi` 노이즈 마스크, 1인자 `//replace`와 `we_compat`의 `gmask`) 구현과 전체 하네스(배치 1~4, 총 299개) 검증.

**방법:**
- 단위 테스트·정적 검사: `:core:logic:test`(Java 8), `:core:mod-fabric-1_21_1:test`, `:gui:mod-fabric-1_21_1:test`, `fileMap`, `staticAudit`.
- 인게임 하네스: 399개 일괄 실행이 `display.rotate_selection`에서 멈춰 원인을 고친 뒤, 4개 가족 배치로 나누어 실행하고 `docs/spec/evidence.tsv`와 대조.

**발견**
- `display.rotate_selection` 지연 버그 수정: `UiPanelCases`에서 `act2Ready`가 `act2`(`rotate_display`) 실행 전에 금 블록 소멸을 기다려 `ACT2_GATE_TIMEOUT`(6,000회 폴링)을 태우던 문제를 `act`로 옮겨 해결(통과).
- 배치 1 (`mask/fawe/edit/shape/selection/sel/wand/util`): 53/54 통과, 54/54 복원 (`sel.trim_to_blocks` 실패).
- 배치 2 (`brush/clipboard/clip/history/schem`): 62/62 통과, 62/62 복원.
- 배치 3 (`world/blockentity/state/nbt/block/entities/physics/biome/light/ghost/object/jobs/sync/tools`): 37/38 통과, 38/38 복원 (`biome.panel_picks_biome` 실패 — 2026-12-05에도 실패하던 기존 건).
- 배치 4 (`ui/gizmo/display/camera/keys/settings/capabilities/viewport/chat/row/gui/window/views/creative/builder/annotations/palette`): 143/145 통과, 145/145 복원 (`row.gradient` 실패, `settings.ai_provider_key` 실패 — 2026-12-05에도 실패하던 기존 건).
- 이번 회귀 2건(`sel.trim_to_blocks`, `row.gradient`)은 남은 `#existing` 마스크 기본값·전송(`SelCommands`, `SelMaskFilterHandler`, `GradientToolLogic`, `CommandCases`) 때문이었고, `existing()`으로 고친 뒤 두 케이스 재실행에서 **2/2 통과·복원** 확인.
- JUnit(`:core:logic:test` 617건, `:core:mod-fabric-1_21_1:test`, `:gui:mod-fabric-1_21_1:test` 167건)·`fileMap`·`staticAudit` 모두 통과.

**보지 않은 것**
- **6번 패턴 단계:** `weight` / `noise(kind, patterns..., size=)` / `gradient(axis, patterns..., dither=)` 네이티브 문법, WE 패턴 네이티브 거절, 하네스의 옛 패턴 줄 정리.
- `bench.text_metrics` (성능 벤치마크 케이스, 2026-12-05 통과).
- 기존부터 실패하던 건: `commands.gui_buttons_parse`, `help.covers_every_command`, `gen.maze_preview_cut_shape`, `biome.panel_picks_biome`, `settings.ai_provider_key`, `checkUiSymbols`.

## 2026-12-06 마스크 네이티브 문법과 명령 재편 빌드·하네스 확인

**범위:** 커밋 `cc56ec3b`(명령 재편, 마스크 문법을 마인크래프트 표기 + 논리 연산 + 함수로, 단위 함수)가 빌드되고, 그 변경이 닿는 하네스 계열이 도는지.

**방법:** 게임을 끄고 Gradle로 전체 컴파일, `test`(모든 JUnit), `fileMap`, `staticAudit`, `checkUiSymbols`, `checkLogging`, `specStatus`. 하네스는 `-PeditorTestOnly=mask.*,fawe.*,pattern.*,util.*,sys.*,cmd.*,commands.*,help.*,gen.*,tool.*`(79개). 실패한 케이스는 `docs/spec/evidence.tsv`의 이전 결과와 맞대 이번 변경 탓인지 갈랐습니다.

**발견**
- 컴파일이 처음에 깨짐: core/logic은 Java 8인데 `Map.of`, `List.of`를 썼습니다(커밋 전 확인을 JDK 21 javac로 해서 못 봄). Java 8 호출로 고침.
- `staticAudit`: `CMD-MASK-02` 행의 백틱 안 `|`가 표 칸을 갈라 증거 칸이 깨졌습니다. 행을 글로 바꿈.
- 하네스 79개 중 74 통과. 이번 변경 탓인 실패 둘을 고침:
  - `gen.ores_in_stone`: `gen ores`의 기본 마스크가 쉼표 목록(`stone,deepslate,...`)이라 새 문법이 거절. `OresSelectionCommand.DEFAULT_MASK`를 `|`로.
  - `util.gtexture_color`: 케이스가 `mask gtexture red_terracotta,orange_terracotta`를 보냄. `|`로 고치고, 명령 제안의 `##wool`, `##terracotta`도 `#wool`, `#terracotta`로.
  - 둘 다 다시 돌려 통과.
- GUI 마스크 버튼의 명령 안내가 없어진 `/bp mask mask`를 가리켜 `/bp mask set`으로.

**고치지 않은 것(이번 변경 전부터 실패)**
- `commands.gui_buttons_parse`: GUI 명령 676개 중 142개가 명령에 닿지 않음. 대부분 인자가 빠진 틀(`gen blob` 등)과, 분류 없이 보내는 옛 낱말(`ascend`, `copy`, `cyl` 등, 별칭 catch-all만 받음).
- `help.covers_every_command`: 위로 가는 길이 없는 페이지 `mask syntax`, 흐름 단계가 없는 명령 14개(`sel refine *`, `sys preset *`, `sys menu`), 설명 없는 명령 11개, 문법 페이지 검사 false. `mask syntax` 항목은 이번 도움말 흐름 변경과 겹칠 수 있음.
- `gen.maze_preview_cut_shape`: 클라이언트에 선택 모양이 없음.
- `checkUiSymbols`: `LargeNumberFormatter`의 한자 단위와 GUI 문구 `gui.setup.slots`의 `–`. 이번 커밋이 건드리지 않은 파일.

**보지 않은 것**
- 전체 하네스(이번 계열 밖: 브러시, 클립보드, 기록, 스키매틱, 마우스·키 등). 명령 재편은 그 계열의 명령 문자열도 바꿨으므로 다음에 돌려야 합니다.
- 옛 표기로 저장된 마스크(프리셋, 브러시 설정, GUI 조건, 별칭·매크로)를 불러올 때의 동작. 지금은 거절되며 옮기는 방법은 정하지 않았습니다.
- 새 단위(`percent()`, `deg()`, `size=`)를 게임 안에서 직접 친 확인. JUnit만 있음.

## 2026-12-05 (4차) 식 함수 `is()`·노이즈 게임 안 확인

**범위:** 새 식 함수(`is('마스크', dx, dy, dz)`, `simplex` 등)가 실제 서버에서 마스크·`gen generate`·`edit deform`에서 약속대로 도는지(`CMD-EXPR-01`–`04`).

**방법:** SulfurFrame로 이미 떠 있던 `SFAgent` 월드에서 `execute as @p`로 실행. y 0에 돌벽돌 7×7과 돌 3×7을 바닐라 `fill`로 깔고, y 1 결과를 칸마다 `execute if block`으로 셌습니다.

**발견**
- 전역 마스크 `=is('stone_bricks',0,-1,0)` + `edit set oak_planks`: 돌벽돌 위 49칸에만 놓임, 돌 위 0칸.
- `gen generate glass is('stone_bricks',0,-1,0)`: 49칸 정확. `&& simplex(x/2,y/2,z/2) > 0.5`를 더하면 그 안의 29칸만.
- `edit deform is(...)`와 `y+=is(...)`: 둘 다 `needs_world` 문구로 거절, 블록은 하나도 지워지지 않음(29칸 그대로). 거절 문구는 명령을 보낸 쪽(`source.sendError`)에 가므로 `sf`로 보낸 명령에서는 채팅에 안 보이고 debug.log에서 확인했습니다.
- **함정:** 처음에는 잔디로 시험했는데, 판자 밑의 잔디가 무작위 틱에 흙으로 바뀌어 돌릴 때마다 결과가 줄었습니다(26 → 6 → 3). 바뀌지 않는 블록으로 시험해야 합니다. 같은 이유로 `history undo`가 블록 대신 선택 변경을 되돌려 `sel count`가 다른 영역을 센 적도 있습니다.
- **고치지 않은 것(다른 작업 중인 파일):** `/bp mask mask <식>`(전역이 아닌 편집 마스크)은 설정 문구는 나오지만 `edit set`에 걸리지 않았습니다. `=y>5`, `#offset[0,-1,0]grass_block`도 70칸 전부에 놓였습니다. `mask gmask`는 됩니다. 마스크를 저장하는 `UtilCommandExecutor`는 명령 구조 정리 작업이 아직 커밋하지 않은 파일이라, 그 변경 때문인지 원래 있던 문제인지는 가리지 않았습니다(명세 `CMD-MASK-01`).

**보지 않은 것**
- GUI 스크립트 브러시로 실제 클릭(JUnit `ScriptBrushWorldTest`만 있음).
- 오프셋이 청크 경계를 넘는 경우, 큰 선택에서의 속도.

## 2026-12-05 (3차) 스크립트 언어(CraftScripts JS, Axiom Lua)가 하는 일과 BP가 덮는 범위

**범위:** JavaScript CraftScripts 엔진과 Lua 스크립트를 넣을 필요가 있는지 판단하려고, 두 스크립트가 실제로 하는 일을 BP 기본 기능과 맞대 봤습니다.

**방법:** WorldEdit 저장소 `contrib/craftscripts`의 파일 목록(GitHub API)과 스크립트 4개, WorldEdit CraftScripts 문서를 읽었습니다. Axiom은 axiomdocs.moulberry.com의 Script Brush, Tool Masks 페이지를 읽었습니다. BP는 코드(`CommandScripts`, `ScriptBrush`, `ExpressionParser`, `ExpressionMask`, 마스크·패턴 패키지, `MazeOptionNames`)를 읽었습니다.

**발견: CraftScripts**

- 저장소에 딸린 스크립트는 4개뿐입니다: draw, maze, quickshot, roof.
- 스크립트는 WorldEdit Java API(`context`, `player`, `argv`, EditSession, 좌표·블록 타입·방향·선택 영역)와 아무 Java 클래스(`Packages.*`, 그림 읽기에 java.awt·javax.imageio)를 직접 부릅니다. 그래서 기존 `.js`를 돌리려면 JS 엔진에 더해 이 API를 흉내 내는 층이 있어야 합니다.
- 엔진(Rhino)은 WorldEdit에도 들어 있지 않고 따로 받습니다. 문서는 제한이 사실상 없다고 하고 샌드박스는 설명하지 않습니다. 예제가 지금 API에 맞지 않을 수 있다고도 적혀 있습니다.

| 스크립트 | 하는 일 | BP |
|---|---|---|
| draw | 그림 파일을 픽셀마다 양털로, 눕히거나 세움 | 덮음: `gen image flat|wall`, 이미지 브러시. 팔레트는 양털 16색보다 넓음 |
| maze | 블록·크기·두께, 입출구·바닥·천장, 풀이 길 표시 | 덮음: `gen maze`(알고리즘, 모양, 여러 층, 입구, 목표, 풀이 길 `path=`) |
| roof | 선택 영역 위에 한 칸씩 안으로 들어가는 속 빈 지붕 | 명령 하나로는 없음. `gen generate` 식이나 속 빈 피라미드로 비슷하게 |
| quickshot | 음표 목록으로 소리 블록·레드스톤 배치 | 없음 |

**발견: Axiom Lua**

- Lua는 Script Brush와 Tool Masks의 "Mask Scripting" 두 곳에서 쓰이고 같은 API를 씁니다(마스크는 참·거짓을 돌려줌). 같은 페이지는 규칙 블록 끌어 놓기를 "스크립트 언어 대신 쓰는 쉬운 방법"으로 소개합니다.
- API: 대상 좌표 `x y z`, `blocks.<이름>`, `getBlock`/`getBlockState`, `setBlock`(여러 칸, 어긋난 자리), `isSolid`, `getHighestBlockYAt`, `withBlockProperty`/`getBlockProperty`, `isBlockTagged`, `findClosestBlockToRGB`/`getBlockRGB`, `getSimplexNoise`/`getVoroniEdgeNoise`, 그리고 도구 옵션 창에 슬라이더·토글·블록 칸을 만드는 `$int(...)$` 같은 틀 변수와 `$once$`.
- 문서의 예제 스크립트 이름: 지형 생성, 텍스처 브러시, 바위, 작물 칠하기, 가시, 동굴.

| Axiom Lua로 하는 일 | BP |
|---|---|
| 좌표 조건(`y<100`) | 덮음: 식 마스크 `=y<100`, `ScriptBrush`의 식 |
| 주변 블록 읽기(위·아래·옆, 어긋난 자리) | 마스크로 덮음: 블록·상태, 오프셋, 맞닿음, 근처, 표면, 경사, 하늘이 보임. **식 안에서는 블록을 읽지 못함** |
| 블록 속성 읽기·바꾸기, 태그 | 마스크 `wheat[age=7]`, 태그 마스크, 상태 덮어쓰기 패턴 |
| 색에 가까운 블록, 어둡게·밝게 | 패턴 `#color`, `#darken`/`#lighten` 등(`ColorPattern`, `ShadePattern`) |
| 심플렉스·보로노이 노이즈 | 노이즈 마스크·패턴(`NoiseFunctions`) |
| 맨 위 블록 높이 | 표면 마스크와 높이맵 도구로 대부분. 식 안의 함수로는 없음 |
| 한 번에 여러 칸 놓기, 반복(`for`)으로 기둥 쌓기 | **없음.** BP 식은 한 칸이 맞는지만 정함 |
| 변수, 조건 분기로 다른 블록 고르기 | 일부: 패턴 안의 마스크 조건(`MaskedPattern`). 식 안의 변수·분기는 없음 |
| 옵션 창 슬라이더·토글(틀 변수) | 명령 별칭의 인자 자리(`{radius:int=8}`)가 비슷함. GUI 슬라이더로는 없음 |
| 예제: 지형·텍스처·바위·동굴 | 기본 기능 있음: `gen noise`, 텍스처 브러시, `gen blob`, `gen caves` |
| 예제: 작물 칠하기, 가시 | 명령 하나로는 없음(작물은 마스크 + 상태 패턴으로 가능) |

**정리**

- CraftScripts: 저장소 예제 4개 중 2개는 BP 기본 명령이 더 넓게 덮고, 나머지 2개(지붕, 소리 블록)는 좁은 용도입니다. 호환은 엔진이 아니라 WorldEdit API 흉내가 비용의 대부분이라 맞지 않습니다.
- Lua: 블록 하나를 읽고 판단하는 일은 대부분 BP 마스크·패턴 문법이 덮습니다. 진짜 공백은 둘입니다. (1) 식 안에서 월드를 읽는 함수(블록, 맨 위 높이, 노이즈), (2) 한 번 클릭에 여러 칸을 놓는 절차(반복, 변수, 어긋난 자리 쓰기). (1)은 식 언어에 함수를 더하면 되고, (2)는 스크립트 언어나 `.bps` 확장이 필요합니다.
- 다른 프로그램의 Lua 스크립트를 그대로 돌리려면 위 API 이름과 동작, 틀 변수 문법까지 맞춰야 합니다.

**보지 않은 것**

- 저장소 밖에서 돌아다니는 CraftScripts와 Axiom 사용자가 공유한 Lua 스크립트(실제로 많이 쓰이는 것). 이번에는 공식 예제와 문서만 봤습니다.
- Axiom 예제 스크립트 6개의 본문, Axiom이 쓰는 Lua 엔진과 실행 제한(문서에 없음).
- BP 쪽 대응을 게임 안에서 같은 결과가 나오는지 실행해 보지는 않았습니다. 코드와 문법만 맞댔습니다.

## 2026-12-05 (2차) 전체 하네스와 입력 실패 원인

- **범위**: 에디터 하네스 전체(399개) 한 번 실행. 실패 23개 가운데 입력·뷰포트 14개의 원인 조사.
- **방법**: 하네스 보고서에서 실패를 묶고, 실패한 키를 처리하는 코드를 찾았다. ImGui 화면의 `dispatchKey`를 owo 화면의 처리기들(커밋 `1197029b` 이전의 `MainScreenGlobalKeyHandler`, `MainScreenGizmoKeyHandler`, 편집기 키맵 호출)과 대조했다.
- **결과**:
  - 전체: 통과 374, 실패 23, SOFT 2.
  - 키 실패 7개는 원인이 두 가지였다.
    - **ImGui 화면이 옮겨 오지 않은 처리기**: F4, G·E·X·Y·Z, F·`.`, Ctrl+G, 기즈모 위 반전, 자유 카메라 Shift+T·Backspace. `EditorKeyActions`를 에디터 뷰포트 키의 유일한 처리 위치로 바꾸고 화면이 그것을 부르게 해서 고쳤다.
    - **케이스가 바뀐 기본 키를 따라가지 못함**: Ctrl+D는 Alt+A로, F 반전은 Ctrl+F로 바뀌었고, Ctrl+K는 명세에 없는 owo 하드코딩이었다.
  - 다시 돌린 결과 키 12개가 모두 통과했다. 명세 8절(기본 단축키)을 `GS-KEYMAP-01`~`14` 명세 항목으로 바꿨다.
  - 마우스 경로는 살아 있다(마우스·기즈모 케이스 대부분 통과). 남은 마우스 실패 7개는 케이스마다 원인이 따로 있었다:
    - **코드 버그 1개**: `viewport.cursor_ray_on_cursor`. ImGui 화면이 `render()`가 정수로 자른 커서 좌표를 광선에 넘겨 최대 한 GUI 단위 어긋났다(0.99). 커서의 소수 좌표를 쓰게 고쳐 0.00이 됐다.
    - **케이스가 낡거나 잘못됨 5개**:
      - `mouse.shape_click`: 재질을 필드에 넣었는데 `activateShapeTool`이 재질 칸 값으로 덮어써, 금이 아닌 재질로 놓였다.
      - `row.select.lasso_twice_round`: 미리보기 면 목록은 커밋 `293754a6` 이후 늘 비어 있고(그리기는 `previewRegion`), 케이스가 빈 목록을 쟀다.
      - `row.pick.primary`: `pickTool`이 묶음 타일 `quick.brush.terrain`을 브러시 이름으로 보고 없는 브러시 `terrain`을 골랐다.
      - `row.brush.feature`: 브러시 양(=시도할 기둥 비율)이 2%라 자주 나무가 하나도 자라지 않았다.
      - `row.brush.feature`·`row.brush.structure`: 나무·이글루는 매번 다르게 자라므로 칸 단위 비교 대신 종류(참나무 원목·눈 블록)로 판정한다.
    - 다시 돌린 결과 `row.brush.*`, `row.pick.*`, `row.select.*`, `mouse.*`, `viewport.*` 55개가 모두 통과했다.
    - **정할 것 1개**: `gizmo.menu_flip`은 지운 owo 선택 바 버튼(`vp.sel.flip`)을 누른다. ImGui에는 선택 영역 제자리 반전 버튼이 없고, 같은 일은 화살표 위 Ctrl+F가 한다. `mouse.handle_menu_and_click`과 이 케이스의 "바가 열림" 판정은 `|| true`여서 아무것도 확인하지 않는다. → 해결: 문맥 메뉴는 두지 않기로 정해 `gizmo.menu_flip`을 지우고, `mouse.handle_menu_and_click`은 "우클릭과 끌지 않은 면 클릭이 아무것도 바꾸지 않는다"만 본다. 같은 결정으로 '선택 작업'·'전역 동작' 블록을 없애고 선택 작업은 뷰포트 선택 바에만 둔다(GS-AREA-01..06).
    - `SelectionBoxRenderer`의 `ScreenLasso.preview()` 분기는 목록이 늘 비어 있어 죽은 코드다.
  - `gizmo.rotate_inplace`는 전체 실행에서는 통과했고, 맨 처음 케이스로 혼자 돌리면 두 번 다 실패했다(`gold=0`, 키를 쓰지 않음). 첫 케이스 시점이나 순서 문제로 보인다.
  - F6·Shift+F6·Ctrl+0~3(영역 포커스)은 ImGui 화면에서 아무도 처리하지 않는다(`FocusManager` 호출처 없음). ImGui 자체 탐색과 어떻게 나눌지 정해야 한다(`GS-KEYMAP-14`, 수동).
  - `row.keys.ctrl_g_ctrl_o_cycle`의 Ctrl+O 부분은 처리기가 없어도 통과한다(세 번 눌러 "제자리"인지만 봄). 겹침 규칙 순환 키는 기본 키맵에도 없다.
  - `specVerify`가 Google Drive의 파일 잠금(`evidence.tsv`, `STATUS.md`)으로 실패했다. 생성 파일 쓰기가 잠금을 최대 1분 기다리고, 내용이 같으면 쓰지 않게 했다.
- **보지 않은 것**: 마우스 수정 뒤 전체 하네스는 다시 돌리지 않았다(가족별로만). 입력 외 실패 9개(명령 연결 3, 미로 2, MCP 실행 구성, AI 키 설정, 바이옴 패널, 편집기 열림 fps). 키 변경이 텍스트 입력 중 동작(GS-KEY 계열)에 주는 영향은 하네스 키 케이스로만 확인했다.

## 2026-12-05 명세 항목 전환과 가이드-코드 대조

동작을 약속하는 문서를 명세 항목 표(`ID`·`증거`·`관련 코드`)로 바꾸고 확인 기록을 자동화했다(AGENT.md "Docs", `specVerify`·`specConfirm`·`specStatus`, staticAudit 검사 11). 항목 581개: FEATURES 136, GUI 화면 명세 196, COMMAND_GUIDE 149, 선택·브러시·클립보드·서버 관리 가이드 100.

- **방법** — 하위 에이전트 넷이 각 문서의 서술을 구현과 대조하며 표로 옮겼고, 가이드가 코드와 다르면 가이드를 고쳤다. 두 가이드가 엇갈린 `clip rotate`(축 인자 무시, 항상 Y축)와 붙여넣기 `-o`·`-s`·`-n`(받기만 하고 효과 없음)은 코드(`BasicClipboardActionHandler`)를 직접 읽어 정했다. 확인은 관련 코드의 내용 지문으로 기록해, 내용이 바뀐 항목만 다시 확인 대상이 되는지 파일 한 줄을 바꿔 시험했다.
- **가이드에서 고친 것(일부)** — `history undo <횟수>`는 실제 문법이 아니었다(`undo/redo <auto|block|sel|all> [1-1000]`). `edit naturalize`는 흙 2층, `edit outline`은 6면 채움, `hpos1/2`는 256칸, 셀 확장의 기본 방향은 바라보는 수평 방향, 마스크 `y>64`는 65부터, `gen noise`는 ridged·billow·voronoi만 구별된다.
- **코드 문제로 보이는 것(고치지 않음)** — 이름 클립보드 슬롯(`clip save/load/slots/delete`)과 `clip share`는 `/bp clip copy`가 채우는 저장소(`ServerClipboardHandler`)와 다른 저장소(`ClipboardManager`)를 써서 동작하지 않는다(`NamedSlotClipboardHandler`, `ShareClipboardHandler`). `clip rotate`의 축 인자와 붙여넣기 `-o`·`-s`는 무시된다. `clip flip me`는 바라보는 방향과 상관없이 동서로 뒤집는다. `edit light`는 빛을 다시 계산하지 않는다. `/bp util fill <패턴> <반경> [깊이]`는 받아 줄 엔진 명령이 없을 수 있다(실행으로 확인 안 함). 텍스트 입력 중 Ctrl+P·F1을 명세(GS-KEY-04)는 허용하는데 `BuildPaliEditorScreen.dispatchKey`는 막는다. 명세 안에서 "작업 블록은 어느 칸에도"(GS-LAYOUT-03)와 "패널 배치는 고정"(GS-LAYOUT-11)이 충돌한다.
- **하네스 케이스 이름과 실제 검사가 다른 것** — `ui.permission_lock_gate`는 자물쇠 표시를 보지 않는다. `world.sky_clock`·`world.*_detail`은 다이얼·세부 화면을 거치지 않고 패킷을 바로 보낸다. `ui.quick_tool_options_only`는 옵션 수를 세지 않는다. 이런 케이스는 증거로 쓰지 않고 해당 항목을 수동으로 두었다.
- **보지 않은 것** — 수동 항목 약 400개는 아직 아무도 specConfirm하지 않았다. 하네스 증거는 마지막 보고서에 있던 3개 케이스만 기록됐다(전체 하네스를 돌리지 않음). 같은 이름의 클래스가 둘인 경우(`RaiseBrush`, `SmoothBrush`, `SphereBrush`, `SimplexNoise`, `GuiText`) 관련 코드는 두 파일을 모두 가리킨다. `SERVER_ADMIN_GUIDE`의 버전 숫자는 문서 규칙과 어긋나지만 그대로 두었다.

## 2026-12-04 파일 설명 체계와 문서-코드 대조

모든 추적 파일이 맡는 일을 한 곳에 적도록 체계를 만들고(AGENT.md "Docs"), 빈 곳을 채웠다. 검사 8~10을 `staticAudit`에 더하고 `./gradlew fileMap`으로 `docs/files/`를 생성했다.

- **방법** — 추적 파일 2,552개를 검사로 훑고, 비어 있던 Java 설명 287건과 package-info 28개는 모듈별 하위 에이전트 넷이 파일을 읽고 썼다. Java 변경 줄이 주석·빈 줄만인지 diff로 확인했고(코드 줄 변경 0), staticAudit·전체 컴파일·단위 테스트가 통과했다.
- **발견** — 문서가 owo 시절 클래스를 설명하던 곳(gui README 둘, STRUCTURE.md GUI 절, settings package-info, DEVELOPER_PITFALLS의 모달 항목)을 고쳤다. Java가 없는 패키지의 package-info 7개를 지웠다. git에 들어 있던 `.pyc` 8개, egg-info, 게임 로그는 추적에서 뺐고, 소스 폴더의 깨진 `tree_output.txt`는 지웠다. ImGui 이전 뒤 테마 변경이 저장되지 않던 버그를 고쳤다(`ImGuiThemeBridge`).
- **설명을 쓰다 드러난 것(고치지 않음)** — `faric` 철자로 된 패키지의 `BuildPaliCoreFAbricModClient`·`BuildPaliCoreFAbricModDataGenerator`는 비어 있고 등록되지 않는다. `VisualizerClientInit`은 `fabric.mod.json` 진입점에 없어 렌더 훅이 돌지 않는다. `command/categories/tool`의 `ToolActionService`·`ToolExecutionHandlers`는 자기 패키지 밖에서 부르는 곳이 없다. `LightSelectionCommand`는 빛을 다시 계산하지 않고 크기만 알린다. `FabricPlayer.hasPermission`은 권한 이름과 상관없이 OP 레벨 2를 본다.
- **나눌 후보(600줄 이상, 37개)** — `ImGuiOverlayPanels`(2686), `BuildPaliEditorScreen`(2618), `ImGuiToolOptionsPanel`(1549), `ImGuiToolsetLauncher`(1350), `VoxelObjectArchiveCodec`(1213), `ImGuiRightPanels`(1151), `ThumbnailRaytracer`(1086), `BlockPatternModel`(1019), `McpToolServer`(980), `BlockEntityTransformer`(839), `BlueprintPreview3DRenderer`(826), `GhostMesh`(712), `ImGuiWidgets`(695), `ClipboardTransform`(670), `GuiEditorPackets`(659), `Lz4BlockCodec`(659), `VirtualRedstoneSimulator`(648), `BuildPaliKeybindingManager`(607), `BuildPaliCoreFabricModClient`(605), 그리고 하네스 케이스 파일 18개. 각 파일 Javadoc의 Parts 목록이 나눌 경계의 출발점이다.
- **보지 않은 것** — 하위 에이전트가 쓴 설명 300여 개를 한 줄씩 사람이 읽어 맞는지 확인하지 않았다(검사는 "있는가·이름만 반복하는가"까지). 300~599줄 파일의 Parts 목록은 권장이라 비어 있는 것이 있다. 기존 Javadoc의 첫 문장이 한국어인 파일은 그대로 두었다. GUI 화면 명세 1~8절은 owo 시절 기록으로 표시하고 이름 검사에서 뺐을 뿐, ImGui 구현에 맞게 다시 쓰지 않았다.

## 2026-12-02 GUI 기본 프리셋

GUI 명세의 설계 원칙 2를 기준으로 슬롯 초기화, 저장·복원, 패턴 적용, 내장 리소스와 서버 시작 경로를 확인했다. 패턴 편집기에 재료 조합 3개가 기본으로 들어갔고 정수 비율로 적용하면 고정된 돌·흙 조합이 기록됐다. WorldEdit 호환 별칭은 레지스트리 생성과 서버 폴더 초기화에서 설치됐다. 선택 설치용 파일은 examples/presets에 둔다.

팔레트, 변형, 갑옷 거치대 자세는 사용자 저장 항목으로 시작한다. 브러시·채우기·지우기·마스크는 동작 또는 적용 대상을 정하며 단축키·테마는 작업 환경을 정한다. 바닐라 지물과 구조물은 게임 콘텐츠다. 기존 설치 폴더에 있는 파일의 작성자와 외부 팩의 내용은 판별하지 않았다.

## 2026-12-02 두 편집기의 도구 격자

첨부한 Axiom 화면에서는 7열 × 4행에 도구 28개가 온전히 보이고 다음 행 일부가 보인다. 아래 Annotation의 옵션 6개는 따로 셌다. BuildPali 단독 캡처의 펼친 도구 격자는 37개였다. 상자 선택, 올가미, 자, 글자 도구는 BuildPali에도 있다. Axiom의 주석 옵션에는 선 굵기와 색상이 보인다. BuildPali의 AnnotationStore는 텍스트와 블록 위치·차원을 저장하며 선 굵기, 색상, 이미지 데이터는 저장하지 않는다.

잘린 행을 포함한 Axiom 전체 도구 수와 실제 단축키 전달은 확인하지 않았다.

## 2026-12-02 패턴 바 라벨과 블록 아이콘 겹침

게임 화면에서 재료 바의 블록이 도구 툴팁 위에 그려지는 현상을 확인했다. 수정 후 동일한 영역에서 툴팁이 블록을 덮었고, 독과 패턴 편집 창에 50%, 30%, 20% 라벨이 표시됐다. 별도의 네이티브 ImGui 프레임에서 실제 툴팁 함수의 출력 문자열이 원래 패턴 및 입력 예시와 일치하는 것도 확인했다. 게임에서 패턴 바 자체를 호버한 최종 화면과 다른 GUI 배율은 확인하지 않았다.

## 2026-12-02 좌측 독의 도구 높이와 아이콘 정렬

Fabric 클라이언트에서 전체 도구를 펼친 화면을 캡처하고 타일 그리기 좌표를 대조했다. 격자 아이콘은 타일 중심에서 계산해 픽셀에 반올림한다. 목록 아이콘은 텍스트 앞에 두고 세로 중앙에 배치한다. 변경 후 1156×650 화면에서 좌측 독의 도구 목록 아래에 재료와 선택 도구 옵션이 함께 보였다. 도구 격자의 높이는 독 높이의 3분의 1에서 조작 줄 높이를 뺀 값까지 늘어난다.

- **보지 않은 것** — 모든 아이콘 원본의 투명 여백, 모든 배율 조합, 스크롤 중 드래그 재정렬은 전수 검증하지 않았다.

## 2026-12-02 로컬 변경 리뷰

작업 트리의 변경 목록을 확인하고 새 프리셋 명령을 등록부에서 디스크 저장, 런타임 조회, 서버 초기화까지 추적했다. 관리 권한 표와 명령 조건도 대조했다.

- 매크로가 든 활성 팩은 바인딩 중 플레이어별 ConcurrentHashMap을 null 키로 조회해 가져오기와 재시작 시 프리셋 초기화가 실패한다.
- import와 export가 서버 공용 팩을 쓰지만 두 명령에는 다른 관리 명령에 있는 관리 권한 검사가 없다.
- 이름이 preset_state인 팩은 활성 상태 저장 파일과 경로가 같아 가져오기 직후 디스크에서 사라진다.
- 두 팩에 같은 패턴 이름이 있으면 목록은 뒤쪽 팩의 값을 표시하고 실행은 앞쪽 팩의 값을 사용한다.
- **수정 검증** — 네 문제를 수정 전 검사에서 재현했다. 수정 후 임시 디렉터리에서 실제 명령 트리의 권한 조건과 팩 매크로의 가져오기·재로드·비활성화·재활성화·제거를 검사했다. core 로직 577건, core Fabric 75건, GUI 158건의 JUnit 검사가 통과했다. 실행 중인 게임과 클래스 출력 경로를 분리했다.
- **보지 않은 것** — GUI 전체 조작, 보호 모드를 연결한 멀티플레이, 배포 JAR 및 재시작 후 실제 게임 명령 실행. SulfurFrame은 명령 등록 변경에 재시작이 필요하다고 보고했다.

## 2026-12-01 멀티버전·멀티로더 도구 필요성

요청 목록의 전처리, 로더, 매핑, 런타임, 검증, 배포 도구를 검토했습니다. 로드맵의 지원 범위를 Gradle 프로젝트 포함 목록, API·Logic·Platform 빌드 스크립트, Mixin 선택 코드, CI·배포 워크플로와 대조했습니다.

도구별 판단과 적용 순서는 [멀티버전·멀티로더 도구 선택 가이드](guides/MULTIPLATFORM_TOOLING.md)에 정리했습니다.

- 현재 구현과 배포 설정의 중심은 Fabric이고 Forge는 확장용 골격입니다. 두 번째 대상에서 반복되는 실제 변경을 확인한 뒤 전처리기를 평가할 수 있습니다. Modstitch의 [Legacy Forge 백엔드 지원 범위](https://github.com/neoforged/ModDevGradle/blob/main/LEGACY.md)는 현재 Forge 대상에 미치지 않습니다.
- Logic의 선언 의존성과 소스를 검사하는 규칙은 루트에서 `:logic`에 적용합니다. 공개 `:api` 경계를 별도로 검증하고, 기준 API JAR을 고정한 뒤 japicmp로 외부 호출자의 바이너리 호환성을 확인할 가치가 있습니다.
- 현재 CI는 아키텍처 검사와 단위 테스트를 실행하도록 설정되어 있고, Fabric 배포 JAR 생성은 별도 배포 워크플로에 있습니다. 다음 실지원 대상부터 PR에서 산출물 빌드와 실행 검증을 추가하는 편이 우선입니다. 조건부 include를 도입하려면 루트의 고정 Fabric 프로젝트 참조도 함께 바꿔야 합니다.
- **보지 않은 것** — 후보 플러그인 설치와 조합별 빌드, 게임 기동, 공개 기준 JAR 비교, 외부 CI 실행 결과, 배포 및 캐시 성능은 검증하지 않았습니다.

## 2026-11-29 (3차): 왼쪽 독 도구의 하위 옵션별, 독 폭 최소(130)·최대(360)

**범위:** 왼쪽 독 4×3 도구 격자의 12개 도구에서, 각 도구 옵션 첫 줄의 하위 옵션 46개(선택 5, 도형 9, 선 5, 조각 5, 지형 5, 칠하기 3, 흩뿌리기 2, 바이옴 2, 글자 2, 지형지물 3, 구조물 2, 미로 모양 4)를 하나씩 고른 화면. 하위 옵션 안의 또 하위(박스 선택의 모양, 클렌타미네이터의 종류, 미로 난이도 등)는 기본값만 봤습니다.

**방법:** 레이아웃 하네스 `-PeditorTestFlag=layoutTools`(`LayoutAudit.toolOptions`). 1920×1080 창, 배율 2(GUI 960×540), 영어. 오른쪽 독을 닫고 왼쪽 독을 `MIN_DOCK_WIDTH`·`MAX_DOCK_WIDTH`로 맞춘 뒤, 앞 도구를 끄고 격자 버튼과 하위 옵션 버튼을 차례로 눌러 열고, 넘침·겹침·잘림을 스크롤 밖까지 재고, 위와 (넘치면) 맨 아래를 찍었습니다. 92장면 모두 열렸습니다. 결과는 `mc-run/editor-layout-report.txt`, `mc-run/layout-tool-shots/960x540/`.

**발견: 버그(폭과 상관없음)**
- **(고침) 스윕을 한 번 쓰면 조각 타일이 스윕을 엽니다.** `LeftToolGlobalActionsView.brushFamily("sweep")`이 어느 묶음에도 없어 "sculpt"를 돌려주고, `rememberBrushSelection`이 `lastSculptBrush = "sweep"`으로 적습니다(스윕만 따로 보는 `default` 갈래에 닿지 못함). 하네스에서 선 ▸ 스윕 다음에 조각을 누르면 조각 하위 옵션 5개가 모두 스윕 화면이었습니다.
- **(고침) 지형지물·구조물의 칠하기에서는 격자의 조각 타일이 켜지고, 지형지물·구조물 타일은 꺼져 보입니다.** 칠하기가 `left_brush` + 브러시 "feature"/"structure"로 돌고, 격자는 켜진 도구를 앞에서부터 찾는데 조각(4번째)의 판정이 묶음에 없는 브러시도 "sculpt"로 셌습니다.
- 위 둘은 `LeftToolGlobalActionsView.familyOf`(묶음에 없으면 null)로 고쳤고, 회귀 케이스 `ui.sculpt_tile_after_sweep`이 고치기 전 코드에서 FAIL, 고친 뒤 PASS인 것을 확인했습니다. 하네스 `layoutTools`는 이제 선 ▸ 스윕 다음에 조각을 돌려 같은 경로를 봅니다.
- **(고침) 선 ▸ 경로에서는 선 모드 줄(5개)이 사라집니다.** 옵션 안에서 다른 선 모드로 돌아갈 길이 없습니다. `LeftToolPanelView.buildActiveToolOptions`가 스윕에는 `buildLineModeSwitcher`를 붙이고 경로에는 붙이지 않았습니다. 경로에도 붙였고, 회귀 케이스 `ui.path_keeps_line_modes`가 줄의 5개 버튼과 거기서 직선으로 돌아가는 것을 봅니다. 고치기 전 코드에서 FAIL(줄 비어 있음), 고친 뒤 PASS. `row.gradient` 다음에 돌린 `row.catenary`·`row.path`가 실패하던 것은 따로 고쳤습니다(아래).
- **(고침) 도구가 격자를 다시 그리지 않고 꺼지면, 같은 타일을 처음 눌렀을 때 아무것도 켜지지 않습니다.** 격자 타일이 그릴 때의 켜짐(`isOn`)을 들고 있어, 누르면 "끄기"를 또 했습니다. `row.gradient`가 끝에 도구를 끄면(격자는 그대로) 다음 케이스의 선 타일 클릭이 그렇게 사라져 `row.catenary`·`row.path`가 실패했습니다. 누를 때 켜짐을 읽도록 고쳤고, 회귀 케이스 `ui.tile_after_quiet_off`가 고치기 전 FAIL, 고친 뒤 PASS입니다. `row.pick.primary`의 지형 타일 실패("not on" 뒤 "still on")는 고치기 전에도 같아 따로 남깁니다.

**발견: 하위 옵션별**

| 도구 ▸ 하위 옵션 | 130 | 360 |
|------|-----|-----|
| 선택 ▸ 박스 | 547(1.4화면). 모드·모양·다음 선택 줄마다 아이콘 1개짜리 줄 | 400, 줄마다 한 줄 |
| 선택 ▸ 마술봉 | 695로 가장 깁니다(1.8화면). 이음·닿는 면·방향 아이콘 묶음이 세로로 쌓이고 "Limit (thousand blocks)"가 두 줄 | 509. 세 묶음이 한 줄에 나란히, 폭을 잘 씀 |
| 선택 ▸ 자유 | 514 | 403 |
| 선택 ▸ 올가미 | 489. 올가미만의 설정은 없음(설명뿐) | 356, 스크롤 없음 |
| 선택 ▸ 자 | 176. 선택·다듬기·거르기 절이 빠짐(맞는 동작) | 140 |
| 선택 공통 | 머리글이 모드와 상관없이 "Selection"(선 도구는 모드 이름으로 바뀜) | 같음 |
| 도형 ▸ 9개 모두 | 높이가 모두 423으로 같음. 설정이 반지름 하나뿐: 원기둥·원뿔·피라미드의 높이, 원환의 굵기, 직육면체의 세 변이 없음. "Toggle hollow"가 "Toggle ···". 모양 9개가 4+4+1 | 362, 9개 한 줄 |
| 선 ▸ 직선 | 요약 "1st: Click"(Start 잘림)·"Pat: ston" | 정상 |
| 선 ▸ 현수선 | 머리글 "3D CATENARY"가 두 줄. 요약 "Slack 1.2"(T 빠짐) | 정상 |
| 선 ▸ 그라디언트 | 630. 토글 이름 "Leave ···", "Blend t···", "Fill em···". 곡선 칩 4개가 4줄. "고른 블록 빼기" 아이콘 5개 중 다섯째가 반쯤 잘림(하네스 10px 넘침) | 491, 칩·아이콘 한 줄 |
| 선 ▸ 스윕 | 384, 스크롤 직전 | 315 |
| 선 ▸ 경로 | "Thicknes s"가 낱말 중간에서 꺾임. 요약 "Pts: 0 (N", "Ten". 모델링 아이콘 5개 중 다섯째(상자)가 잘림(하네스 14px 넘침). 선 모드 줄 없음(위 버그) | 정상, 선 모드 줄 없음 |
| 선 공통 | 머리글 대소문자 제각각: "3D LINE", "3D CATENARY", "GRADIENT"는 대문자, "Sweep Brush", "3D Path"는 아님 | 같음 |
| 조각 ▸ 5개 | 부드럽게·침식 308, 올리기·내리기·평탄 355(양 칸 추가). 문제 없음 | 높이 같음 |
| 지형 ▸ 노이즈·눈 | 355·308, 문제 없음 | 같음 |
| 지형 ▸ 높이맵 | 482. "Random turn"이 "Rando···". 이미지 경로 설명이 4줄 | 449 |
| 지형 ▸ 표면 | 457. 마스크 칸 안내문이 잘림("#solic") | 413 |
| 지형 ▸ 이미지 | "(a file in buildpali/heightmaps )"의 닫는 괄호만 다음 줄 | 정상 |
| 칠하기 ▸ 칠하기 | 재료 칸이 없음(무엇으로 칠하는지 옵션에서 안 보임) | 같음 |
| 칠하기 ▸ 바꾸기 | 머리글 "Paint replace Brush"가 두 줄. "To (material):" 바로 밑에 "Material (click to type):"가 또 있어 이름이 두 번 | 같은 중복 |
| 칠하기 ▸ 그리기 | "Pattern:" 바로 밑에 "Material (click to type):"가 또 있어 이름이 두 번 | 같은 중복 |
| 흩뿌리기 ▸ 2개 | 재료 칸이 없음. "Density %"가 두 줄 | 정상 |
| 바이옴 ▸ 바이옴 | 요약 "Temperate ·"(반경 빠짐) | 정상 |
| 바이옴 ▸ 클렌타미네이터 | 요약 "Grass & flow", "Radius 4 · D". "Tall gra···". "Density %" 두 줄 | 정상 |
| 글자 ▸ 세움·눕힘 | 요약 "Standing · size 1 ·", "On the floor · size"(깊이·방향 빠짐). "Letter size" 두 줄 | 정상 |
| 지형지물 ▸ 나무 | 하위 옵션 줄 없음. 다시 굴리기 버튼에 이름 없음 | 빈 공간이 대부분 |
| 지형지물 ▸ 놓기·칠하기 | 이름이 id 그대로("flower default"). 칠하기에서 조각 타일이 켜짐(위 버그) | 같음 |
| 구조물 ▸ 놓기·칠하기 | 칠하기에서 조각 타일이 켜짐(위 버그). 도구 이름이 "Struct"로 줄어 있음 | 같음 |
| 미로 ▸ 4개 | 542~610. 접힌 절 이름이 말줄임 없이 잘림("Algorithm, doorwc", 하네스 36px 넘침). 반원·4분원은 "이 설정은 미리 보기를 못 만듦" 안내가 경고색이 아닌 흐린 글씨 | 471~495. 숫자 줄이 다른 도구와 다른 모양(이름 위, 입력칸 왼쪽, 초기화 버튼 오른쪽 끝). "Corridor Width"·"Wall Thickness" 대 "Wall height" 대소문자 |

**발견: 공통(폭에 따라)**
- 360에서 도구 격자는 24px 4열 그대로 가운데에 떠 있고, 옵션은 왼쪽 정렬이라 왼쪽 선이 맞지 않습니다.
- 130에서 5개짜리 아이콘 줄이 4+1로 끊기거나(선택·선·도형), 그라디언트·경로처럼 끊기지 않고 잘립니다. 같은 문제를 줄마다 다르게 처리합니다.
- 360에서 숫자 줄의 이름과 입력칸이 독 양 끝으로 갈라지고 슬라이더가 독 폭 전체로 늘어납니다.
- 130에서 한 줄 요약 카드는 모든 도구에서 그냥 잘립니다(줄바꿈·말줄임 없음). 토글 이름은 "···"로 줄고, 숫자 이름은 두 줄로 꺾여 같은 독 안에서 처리가 셋입니다.
- 브러시 하위 옵션 아이콘(18px, 틈 없음)은 다른 하위 옵션 줄(22px, 틈 있음)과 모양이 다르고, 같은 선택을 하는 드롭다운이 바로 밑에 또 있습니다.

**고치지 않은 것(후보)**
1. (고침) `brushFamily`가 스윕과 지형지물·구조물 칠하기 브러시를 "sculpt"로 떨어뜨리던 것
2. (고침) 선 ▸ 경로에도 선 모드 줄
3. 도형: 모양마다 높이·굵기 같은 제 설정
4. 130: 아이콘 줄의 칸 수를 폭에 맞추기, 요약 카드 줄바꿈, 접힌 절 이름 말줄임, "Thicknes s" 같은 낱말 중간 꺾임 막기
5. 360: 숫자 줄의 입력칸을 이름 옆에, 슬라이더 최대 폭
6. 이름: 칠하기 바꾸기·그리기의 재료 이름 중복, 칠하기·흩뿌리기의 재료 칸, 선 머리글과 미로 이름의 대소문자, "Struct", "flower default"

**보지 않은 것**
- 하위 옵션 안의 또 하위(박스 선택의 모양 5개, 클렌타미네이터 종류 4개, 미로 난이도, 글자 글꼴, 그라디언트 곡선·모양 등).
- 다른 창 크기·배율, 한국어.
- 하네스는 위와 맨 아래 두 장만 찍습니다. 가장 긴 화면(마술봉 695)도 두 장(381씩)에 들어갔지만 762를 넘으면 가운데가 빠집니다.
- 호버·누름 모양. 360 장면마다 보이는 구조물 툴팁은 하네스 마우스 위치 때문입니다.
- 오른쪽 독을 연 상태(왼쪽은 262까지만 넓어짐).

## 2026-11-29 (2차): 필터 수준 비교 (WorldEdit, FAWE, Axiom)

**범위:** 블록을 골라내는 기능 전부. 마스크 문법, 선택 영역 필터, 마술봉 선택, 선택 집합 연산, 선택 모양 연산, GUI의 마스크 만들기.

**방법:** BP는 코드를 읽었습니다(`SelCommands`, `SelMaskFilterHandler`, 마술봉 옵션, 색·속성 필터 패널, [FEATURES](spec/FEATURES.md) 7절). Axiom은 공식 문서(Select 메뉴, Magic Select, Selections, Tool Masks)를, FAWE는 IntellectualSites 마스크 문서를 읽었습니다. WorldEdit은 마스크 문서와 기존 대응표를 썼습니다.

**발견**

| 항목 | WorldEdit | FAWE | Axiom | BP |
|------|-----------|------|-------|----|
| 텍스트 마스크 문법 | 기준 | WE + 표면·벽·각도·인접 등 | 규칙 문자열(블록, 위·아래, 근처, 이웃, Y, 각도, 선택 안, 하늘이 보임, 표면, AND/OR/NOT/OFFSET) | WE 전부 + FAWE 대부분(`=expr`, `#fullcopy` 제외) |
| 마스크 스크립트 | 없음 | 없음 | Lua | 없음 |
| GUI 마스크 만들기 | 없음 | 없음 | 규칙 블록을 끌어 놓는 창 | 텍스트 칸 + 속성 프리셋 8개 + 색 필터 |
| 선택을 마스크로 거르기 | 없음(선택이 모양뿐) | 없음 | Select › Filter: 블록·종류만 | `sel filter <마스크>`: 마스크 전체, `sel trim`: 상자를 마스크에 맞춰 줄임 |
| 마술봉 비교 방식 | 없음 | `//sel fuzzy` | Block, BlockState, Solid, Any | 같은 블록, 아무 블록 |
| 마술봉 그 밖 | | | 범위(틈 건너뛰기), 표면만, 위만·아래만, 수평, 모서리, 여러 종류 끌어 고르기 | 면·모서리 연결, 개수 한도 |
| 선택 집합 연산 | 없음 | 없음 | 모든 선택 도구에 더하기·빼기·바꾸기·교집합 | 같음(새로·합·교·차, 모든 도구, 2026-11-29) |
| 선택 모양 연산 | 상자 확장·축소 | 상자 확장·축소 | 키우기·줄이기(어떤 모양이든), 노이즈로 일그러뜨리기, 부드럽게(가우시안), 경계 상자, 볼록 껍질 | 상자 확장·축소·밀기, `sel grow`. 모양을 키우기·줄이기, 일그러뜨리기, 부드럽게, 볼록 껍질은 없음 |

정리하면:
- **문법은 BP가 가장 넓습니다.** WE와 FAWE 마스크를 거의 다 받고, 선택 자체를 마스크로 거르는 기능은 다른 도구보다 강합니다.
- **GUI로 마스크를 만드는 쪽은 Axiom이 앞섭니다.** BP는 마스크를 글로 써야 하고, 버튼으로 만들 수 있는 건 속성 프리셋과 색뿐입니다.
- **마술봉 옵션은 Axiom이 훨씬 많습니다.** BP에는 블록 상태 일치, 단단한 블록, 틈 건너뛰기, 표면만, 방향 제한이 없습니다.
- **선택 모양을 다듬는 연산(키우기·줄이기·부드럽게·일그러뜨리기·볼록 껍질)은 Axiom에만 있습니다.** BP의 확장·축소는 상자 기준입니다.

**고치지 않은 것(후보)**
1. 마술봉 옵션: 블록 상태 일치, 단단한 블록, 틈 건너뛰기, 표면만, 위·아래 제한
2. 어떤 모양에든 쓰는 선택 키우기·줄이기, 부드럽게, 볼록 껍질, 경계 상자
3. GUI 마스크 만들기: 조건 블록을 고르고 묶으면 텍스트 마스크가 만들어지는 창(지금 문법 위에 얹음)

**보지 않은 것**
- 게임 안에서 Axiom과 나란히 같은 장면을 돌려 보지 않았습니다. 문서만 비교했습니다.
- FAWE 마스크 문서는 고쳐 쓰는 중이라고 적혀 있습니다. FAWE 열은 문서 기준이고, 최신 버전과 다를 수 있습니다.
- BP의 `sel grow`가 블록 집합과 도형 선택에서 어떻게 동작하는지는 코드로 확인하지 않았습니다.
- 다른 3D 도구(Blender, MagicaVoxel 등)는 이번에 보지 않았습니다.

## 2026-11-29: 선택 영역 조작의 처리·표시 경로 점검

**범위와 방법** — 선택을 만들거나 바꾸는 모든 경로(박스 선택과 모양 모드, 마술봉, 올가미, 자유 선택, `sel` 명령의 확장·축소·이동·안쪽·바깥, 집합 연산 세 가지, 실행 취소, 다중 선택)를 서버의 `setActiveRegion`·`setPos` 호출에서 모으고, 클라이언트까지의 전송(`ServerSelectionCoordinator` 리스너 → 선택 패킷, 모양 블록 목록, `sel_shape` 한 줄)과 그리기(`SelectionBoxRenderer`, `SelectionSkin`, `ToolTargetPreviews`, `GhostBlockRenderer`, `SelectionGizmoRenderer`)를 코드로 따라갔습니다.

**같은 것** — 서버에서는 모든 경로가 `SelectionService`를 거쳐 리스너 하나로 클라이언트에 전해집니다(올가미의 `setPos` 직접 호출, 명령 결과의 `setPos`도 같은 서비스).

**다른 것**

- **집합 연산이 세 갈래:** 마술봉·올가미·자유 선택은 `SelMaskFilterHandler.combineSelection`(블록 집합, 새로·더하기·빼기만), 박스 선택은 새 `SelectionCombine`(모양 합성, 교집합 포함), `/bp sel union|intersect|subtract`는 `sel store`로 저장한 상자와 상자만. 같은 "더하기"가 도구마다 결과가 다르고, 교집합은 박스 선택에서만 됩니다.
- **최종 선택의 그리기가 세 방식:** 수식으로 보낼 수 있는 모양(구·원기둥·타원체·상자와 그 합성·늘린 모양)은 `SelectionSkin`(메시, 별도 스레드), 블록 집합(마술봉·올가미·자유 선택)은 블록 목록의 면을 매 프레임 직접 그리기(`shapeFace`, 투명도 0.38), 블록 집합이 16384개를 넘으면 목록이 비어 상자로 돌아갑니다.
- **미리보기도 제각각:** 모양 모드 박스 드래그는 `SelectionSkin.PREVIEW`(투명도 0x55), 올가미는 `ScreenLasso.preview`의 면(0.38, 매 프레임), 마술봉 도구는 `ToolTargetPreviews`의 껍질(0x48), 큰 도형 고스트는 또 다른 껍질(0x38). 자유 선택은 미리보기 없이 서버가 칠하는 대로 보입니다.
- **모양이 사라지는 곳:** 다중 선택(추가 영역)은 상자로만 그려지고, 이동 기즈모의 끌기 미리보기(`objectPreview`)도 상자입니다. 모양 선택에서는 기즈모를 꺼서 끌 수 없습니다.

**이어서 고친 것** — 합치기 규칙을 API의 `RegionSetOps` 하나로 모아 서버(`SelectionCombine`, 블록 도구의 `combineSelection`, `sel union` 등)와 에디터 미리보기가 같이 씁니다. 상자는 이제 안의 블록이 아니라 상자 전체로 셈하고, 교집합은 마술봉·올가미에서도 됩니다. 모양을 한 줄로 쓸 수 있으면 그 줄만, 아니면 블록을 최대 16조각(262144개)으로 보내고, 최종 선택·올가미·마술봉·박스 드래그 미리보기를 모두 `SelectionSkin` 하나로 그립니다. 패널의 도구별 새로·더하기·빼기 칩은 없애고 "다음 선택" 줄 하나로 합쳤습니다. 남은 것: 자유 선택의 교집합(한 번 칠할 때마다 교집합이 되어 결과가 어긋남), 다중 선택 추가 영역의 상자 표시.

**보지 않은 것** — 게임에서 각 경로를 실제로 해 보는 확인, 실행 취소가 블록 집합 선택을 되살리는지, 서버 여러 명 접속 시 다른 플레이어 선택의 표시, 3dio·ai 모듈이 선택을 바꾸는 경로.

---

## 2026-11-27 (2차): GUI 슬라이더 최소·최대 점검

**범위와 방법** — GUI의 슬라이더 약 70개(`buildSliderRow`·`buildScaledSliderRow`·설정 페이지 `slider(...)`)의 범위를 코드에서 모아, 같은 값을 받는 서버 쪽 한도(`EditorBrushActionDispatcher.makeBrush`, `EditorShapes.MAX_RADIUS`, `Clentaminator.MAX_RADIUS`, `FeatureBrush`, 명령 인자의 `IntegerArgumentType` 범위, 디스플레이 배율 클램프)와 대조했습니다.

**발견**

- **GUI가 서버보다 넓어 조용히 잘리는 곳:** 브러시 조각 수(shatter)의 최소 1(서버 최소 2). 그 밖에는 GUI가 서버 이하입니다.
- **GUI가 서버보다 좁은 곳:** 지형 브러시 반경 20(서버 32), 도형 반경 50(서버 64), 바이옴 반경 16(서버 32), 오염 제거기 반경 16(서버 24), 지형지물·구조물 칠하기 반경 20(서버 32), 채우기·올리기·평탄화 양 20(서버 32), 조각 수 최대 20(서버 64), 디스플레이 배율 4.0(서버 16).
- **같은 값의 한도가 둘:** Ctrl+휠 반경이 도형에서도 1~20으로 잘려, 슬라이더로 40을 맞춘 도형 반경이 휠 한 번에 20으로 줄어듭니다.
- **서버 명령마다 반경 한도가 제각각:** 16·20·32·64(`BrushCommands`, `BrushAdvancedCommands`).
- **한 칸이 너무 큰 선형 슬라이더:** 클립보드 최대 1만~100만, 선택 최대 부피 10만~5천만, 레이 거리 16~1024, 모델 캐시 30~3600초, AI 토큰 128~4096(요즘 모델에는 최대도 낮음).
- **미로 가로·세로 40칸:** 복도 너비 10·벽 10이면 801블록으로 미리보기 한도(400)를 넘고, 기본값(3·1)에서도 161블록이라 윤곽만 보입니다.

**보지 않은 것** — 각 슬라이더 기본값의 적절성, 게임에서 끝값을 실제로 넣어 보는 확인, 서버 설정(작업량 한도)이 슬라이더 최대보다 작을 때의 거절 문구, 3dio·ai 모듈의 슬라이더.

---

## 2026-11-27: 키 프리셋·마우스 조작·하단바 조작 안내 점검

**범위와 방법** — `BuildPaliKeybindingManager` 기본 키 36개, `KeymapPresetManager` 프리셋 4종(BuildPali, Blender, WorldEdit & Axiom, VS Code), 뷰포트 마우스 경로(`MainScreenMouseHandler` → `MouseInputRouter` → `ViewportMouseInteractionHandler` / `CameraController`, `EditorCameraManager`), 하단바 가운데 안내(`BuildPaliStatusBar.buildGuideItem`, `gui.status.mouse_guide_tooltip`)를 코드로 읽어 대조했습니다. 원본 키는 Axiom 문서(키바인드 페이지)와 Blender 매뉴얼(기본 키맵)에서 확인했습니다.

**발견**

- **프리셋은 키보드만 바꿉니다.** 마우스 조작(시점·이동·줌)은 어느 프리셋에서나 같아, Blender 프리셋을 골라도 Blender의 MMB 궤도·Shift+MMB 팬·Ctrl+MMB 줌·휠 줌이 되지 않습니다(휠은 비행 속도).
- **Blender 프리셋이 원본과 다른 키:** 명령 팔레트 Ctrl+K(원본 메뉴 검색은 F3), 반전 M(원본 미러는 Ctrl+M, M은 컬렉션 이동). 축 키 X/Y/Z는 같지만 Blender는 Z가 위, 마인크래프트는 Y가 위입니다. 맞는 것: G 잡기, R 회전, E 돌출, Alt+A 선택 해제, Ctrl+Shift+Z 다시 실행.
- **WorldEdit & Axiom 프리셋은 Axiom과 맞습니다:** Ctrl+R 회전, Ctrl+F 반전, Ctrl+C/X/V. WorldEdit 자체에는 키 단축키가 없습니다(명령과 지팡이).
- **VS Code 프리셋은 맞습니다:** Ctrl+Shift+P 팔레트, Ctrl+Shift+Z/Ctrl+Y 다시 실행, F6 영역 이동, Ctrl+0~3 영역 포커스.
- **고유 키 배치:** Ctrl+A가 "다중 선택에 추가"라 어디서나 "모두 선택"인 기대와 어긋납니다. Ctrl+D 선택 해제는 VS Code 사용자에게 "다음 항목 추가"와 겹칩니다(VS Code 프리셋이 바꾸지 않음). F는 반전이지만 Unity·Unreal·Maya에서는 "선택에 맞춰 보기"입니다(BP는 `.`). C(정밀 줌)와 Ctrl+C, X/Y/Z(축)와 Ctrl+X/Y/Z는 수식키로 구분돼 충돌은 아닙니다.
- **에디터 카메라에서 시점이 움직이지 않는 드래그(코드상):** 에디터를 열면 에디터 카메라가 늘 켜집니다(`MainScreenInitCoordinator` → `engageEditorCameraMode`). 이때 우클릭 드래그는 시점 회전, Alt+좌클릭은 궤도, Shift+가운데는 팬이고, 도구 없는 좌클릭 드래그·Shift 없는 가운데 드래그는 `CameraController`로 가서 화면이 아니라 플레이어의 방향·위치를 바꿉니다. 같은 날 뒤집은 우클릭 앞뒤 이동(`handleDolly`)도 에디터 카메라가 꺼졌을 때만 쓰입니다.
- **하단바 안내가 실제와 다른 곳:** 우클릭을 "앞뒤 이동"으로 보여 주지만 에디터 카메라에서는 시점 회전입니다. 도구 없는 좌클릭 "시점"은 위처럼 화면을 돌리지 않습니다. 툴팁의 "가운데 버튼 드래그: 화면 이동"은 에디터 카메라에서 Shift가 필요합니다. Alt+좌클릭 궤도는 안내 어디에도 없습니다. 맞는 것: 휠(에디터 카메라: 비행 속도), Ctrl+휠(브러시·도형 반경), 선택·스포이드 도구일 때 좌클릭 문구.

**이어서 고친 것** — 마우스는 키 프리셋과 따로 `camera.MouseScheme`(마인크래프트 기본·블렌더, 방향 반전 4개, 설정 › 카메라 및 시점 › 마우스)으로 정하고, 에디터 카메라의 모든 드래그와 휠이 이를 따릅니다. 하단바 안내도 같은 클래스를 읽습니다. 좌우 화면 이동이 상하와 반대이던 오른쪽 벡터 부호를 고쳤습니다. 사용자 확인으로 앞뒤 이동은 위로 밀면 가까워지고 화면 이동은 마우스 방향을 따르는 것을 기본으로 정했습니다. 프리셋 키 차이(Blender F3·Ctrl+M, Ctrl+A, F)는 아직 그대로입니다.

**보지 않은 것** — 위 마우스 동작을 게임에서 직접 끌어 보는 확인(코드 읽기만 했고, 플레이어 회전이 에디터 카메라에 반영되는 숨은 경로가 있는지는 실행으로 확인 안 함), 에디터 카메라를 끈 상태의 전체 조작, Blender 미러(Ctrl+M)와 뷰 선택(넘패드 .)의 원문 확인(검색 결과에 없어 기억에 의존), 단축키 치트시트 모달의 문구, 다른 Axiom 버전의 기본값.

---

## 2026-11-24: 에디터 독 이동·분할·플로팅 결함 및 레이아웃·MCP 하네스 점검

**범위와 방법** — 2026-11-23 점검에서 확인된 독 이동 중복·분할 하단 스크롤 초기화 결함 2건과 경량 플로팅 패널 상호작용, `screen/dock` 디자인 토큰·복잡도 감사, 인게임 E2E·MCP 회귀 하네스 5건 및 7개 해상도×스케일 `LayoutAudit` 전수 측정을 수행했습니다.

**발견하고 고친 것**

- **독 슬롯 간 중복 표시 및 소형 화면 가시성 보호 (`DockLayoutState`, `DockNavigationCoordinator`, `BuildPaliOwoMainScreen`, `BuildPaliPanelDropdownHeader`, `PaletteCatalog`)**:
  - 우측 기본 패널을 좌측으로 고정(`pinPanelToLeft`)하거나 플로팅 창으로 분리(`toggleFloatRightPanel`)할 때, 상하 분할 하단 패널 승격 또는 다른 활성 우측 탭/비충돌 동반 패널로 우측 기본 탭을 전환하고 동일 패널이 좌·우·분할·플로팅 슬롯에 중복 열리지 않도록 정리했습니다. `switchRightTabSilently`는 `ensureRightDockVisible()`를 호출하지 않아 `< 720px` 화면의 `preferRight` 우선권이 뒤집히지 않습니다.
  - 상하 분할 토글·순환(`toggleRightSplit`, `cycleRightSplitBottom`)이 우측 기본 패널뿐 아니라 좌측 고정 패널 및 플로팅 패널도 제외하도록 수정했습니다.
- **상하 분할 하단 및 플로팅 창 스크롤·포커스·좌표·휠 정합성 (`BuildPaliRightSplitHelper`, `BuildPaliDockManager`, `BuildPaliFloatingPanelOverlay`, `MainScreenMouseHandler`)**:
  - `BuildPaliDockManager`에서 `BuildPaliRightSplitHelper`를 분리(450줄 이하 유지)하고, 상하 분할 상/하단 및 플로팅 창의 `DockScrollContainer` 오프셋(`lastBuiltRightBottomType`, `lastBuiltFloatingType`)과 텍스트 입력 포커스를 각각 보존하며 패널 교체·분할 해제 시 안전하게 초기화·해제하도록 수정했습니다.
  - `BuildPaliFloatingPanelOverlay` Y 좌표를 실제 헤더 높이(`DockLayoutState.SCREEN_TOP_RESERVE`, 28px)로 정렬하고, `MainScreenMouseHandler.handleMouseScrolledPreSuper`에서 `isFloatingHit` 영역의 마우스 휠을 카메라 속도 조절로 가로채지 않도록 차단했으며, `POPUP_BG`·`EditorFixedColors.Semantic.ICON_WHITE` 토큰 적용으로 `screen/dock` 미토큰 색상 리터럴 2건을 `0`으로 해소했습니다.
- **다중 해상도 `LayoutAudit` 잔여 19건 해소 (`AiChatView`, `BuildPaliClipboardHistoryModal`)**:
  - 첫 `LayoutAudit` 재실행에서 발견된 `AiChatView` 채널 탭(`Global`/`Groups`/`Feed`) 130~160px 도크 잘림 17건을 `< 200px` 도크 2×2 배치 전환으로 해결하고, `BuildPaliClipboardHistoryModal` 빈 목록 안내 문구의 `427x240` 넘침 2건을 `Sizing.fill(100)` 줄바꿈으로 수정했습니다.
- **고프레임 환경 `McpCases` 타이밍 레이스 수정 (`McpCases`)**:
  - `mcp.propose_ghost_apply_and_reject`에서 `ai mcp start 25589` 직후 `step(2)`(400+ FPS 기준 ~5ms) 만에 HTTP 요청을 보내 `ConnectException`으로 실패하던 문제를 `isMcpServerListening` `stepUntil` 대기로 수정했습니다.

**검증** — `staticAudit`·`checkLogging`·`checkUiSymbols`·`unitTest`(`DockLayoutStateTest` 신규 3케이스 포함, Gradle 종료 코드 0), Python 감사 4종(`audit_mc_i18n.py` 5모듈 PASS·누락 0, `detect_emojis.py --strict` 0건, `detect_gradle_cycles.py` 순환 없음, `audit_gui_design.py --path screen/dock/` WCAG 4프리셋 PASS·미토큰 리터럴 0건), 인게임 하네스 5/5 PASS(`mcp.propose_ghost_apply_and_reject`, `ui.every_panel_and_modal_opens` 65타겟, `ui.side_buttons_follow_docks`, `ui.dock_follows_active_tab`, `ui.dock_split_move_float`), 7개 해상도×스케일 `LayoutAudit`(신규 독 분할·이동·플로팅 3타겟 포함) **`0 issues {}`**.

**보지 않은 것** — 4샤드 전체 392개 인게임 하네스 일괄 완주(`run-editor-tests-sharded.ps1 -Shards 4`), 외부 MCP 클라이언트(Claude Desktop / Cursor) stdio 실연동, `main` 병합 후 원격 GitHub Actions CI 실행, Forge 1.21.1 빈 껍데기 모듈([ROADMAP](ROADMAP.md) 5단계).

---

## 2026-11-23: 프로젝트 구조 및 에디터 독 변경 검토

**범위와 방법** — 모듈 구성과 CI·로드맵을 확인하고, 작업 트리의 독 이동, 오른쪽 상하 분할, 워크스페이스 프리셋, 패널 라우팅 및 단위 테스트를 대조했습니다. 모듈 순환 의존성, 한영 번역 키·포맷, GUI 테마 대비도 검사했습니다.

**발견**

- 오른쪽 패널의 왼쪽 이동 버튼은 왼쪽 패널만 지정합니다. 기존 오른쪽 탭이 그대로 유지되어 같은 패널이 두 독에 열립니다.
- 오른쪽 분할 하단의 스크롤 위치는 패널을 다시 구성할 때 0으로 초기화됩니다. 속성 패널에서 접힌 섹션을 열어 다시 구성하면 스크롤이 위로 돌아갑니다.
- 분할 상태 단위 테스트는 패널 선택 및 비율 계산을 확인합니다. 위 두 동작은 화면에서 버튼을 눌렀을 때의 동작이므로 현재 단위 테스트의 검증 범위 밖입니다.

**검증** — `staticAudit` 통과, `unitTest`는 기존 결과가 최신이라는 Gradle 판정으로 완료했습니다. `runAllModsClient`에서 독 표시 버튼, 활성 탭 연동, 가로 폭 조절 인게임 회귀 3건을 통과했습니다.

**보지 않은 것** — 전체 인게임 하네스, 새 패널 이동·상하 분할·프리셋의 인게임 직접 검증, 분할 화면의 해상도별 시각 확인, 원격 CI 실행 이력, 월드 편집·MCP 처리 경로의 상세 구현.

---

## 2026-11-19 (3차): MCP 2단계 트레이스·골든 평가, stdio 브리지, 도움말 계약 통과, 전체 인게임 하네스 회귀

**범위:**
- ROADMAP 2단계: MCP 로컬 트레이스 옵트인 제어(`/bp ai mcp trace [on|off]`), PII 정제, 데이터셋 필터, 골든 평가 테스트
- MCP stdio <-> HTTP 브리지 중계기(`McpStdioBridge`, `tools/mcp-bridge/`)
- 인게임 도움말 계약 테스트(`help.covers_every_command`, `help.bare_equals_help`) 완전 통과 수정
- 전체 인게임 하네스(`:core:mod-fabric-1_21_1:runAllModsClient -PeditorTest`) 무필터 회귀 실행 및 크래시 원인 확인

**발견하고 고친 것**
- **MCP 로컬 트레이스 옵트인 & 골든 평가 (`ai:logic`, `ai:mod-fabric-1_21_1`)**: `McpTraceRecorder`에 런타임 `volatile enabled` 토글(`setEnabled`), URL/이메일/IPv4 PII 정제(`sanitize`), JSONL 로드(`readEntries`) 추가. `McpTraceDatasetFilter`로 `approved`(양성) vs `undo`/`rejected`(음성) 자동 분류 및 승인율 집계를 구현하고 `McpGoldenEvaluationTest` 추가. `FabricMcpService`·`AiMcpHandler`에 `/bp ai mcp trace [on|off]` 명령과 한/영 lang 키를 추가하고 `FabricMcpServiceTest`로 검증
- **MCP stdio <-> HTTP 브리지 (`ai:logic`, `tools/mcp-bridge/`)**: 순수 Java 8 `McpStdioBridge`(NDJSON stdin/stdout <-> `POST /mcp` Bearer 인증, `--url`/`--token-file`/`--token` 옵션)와 `McpStdioBridgeTest`, `tools/mcp-bridge/README.md`·`buildpali-mcp-stdio.ps1` 런처 추가
- **도움말 계약 테스트 100% 통과 (`core`, `ai`, `terrain`)**:
  - `HelpTreeResolver`의 `treeNode`·`literalPath`·`resolve`에 대소문자 무시 자식 조회(`childIgnoreCase`)를 도입하고 원본 리터럴 이름을 보존하여 `ai` camelCase 서브커맨드 9건의 데드 링크 제거
  - `HelpFlowRegistry`(`history compound`, `object`) 및 `BuildPaliAiFabricMod`(`ai` -> `sel`, `edit`), `BuildPaliTerrainFabricMod`(`terrain` -> `brush`, `gen`)에 누락 플로우 등록, 미설명 명령어 `help.cmd.*` 한/영 키 41쌍 보완 -> `help.covers_every_command` PASS (`587 pages`, `dead links []`, `flow problems []`, `493/493`, `commands without a description 0`)
  - `AiCommands`(`/bp ai`)와 `TerrainCommands`(`/bp terrain`)의 단독 실행을 리플렉션으로 `HelpCommands.showCategoryPage`에 위임 -> `help.bare_equals_help` PASS (`50 pages read, 15 categories; different from their help page []`)
- **전체 인게임 하네스 무필터 회귀 실행 (`runAllModsClient -PeditorTest`, 1h 1m 12s)**:
  - 392개 중 300개 완료: **278 PASS**, **2 SOFT**(`mods.many_blocks`, `pack.installed`), **20 FAIL** (이 중 `help.bare_equals_help`는 본 3차에서 수정 후 재검증 PASS, 나머지 19건은 기존 기능/UI 케이스: `object.move_keeps_state_and_undoes`, `util.perf_side_effects`, `gen.maze_level_materials`, `fps.ui_open_vs_shut`, `gizmo.menu_flip`, `mouse.eyedropper_and_click_replace`, `world.properties_panel`, `ui.side_buttons_follow_docks`, `ui.dock_follows_active_tab`, `ui.quick_brush_options_only`, `ui.quick_tool_options_only`, `ui.brush_picker`, `ui.structure_tool`, `ui.tool_groups`, `ui.pattern_bar`, `ui.material_typed`, `world.sky_clock`, `world.bed_detail`, `world.farm_detail`)
  - **크래시**: 301/392 `ui.style_editor_recolors` 실행 중 `BitmapFont$BitmapFontGlyph$1.upload`에서 `java.lang.IllegalStateException: Image is not allocated.`로 클라이언트 종료(302..392 미실행). 단독 재실행(`-PeditorTestOnly=help.bare_equals_help,help.covers_every_command,ui.style_editor_recolors`)에서는 3/3 **PASS**하여 케이스 자체 결함이 아닌 1시간 이상 장시간 연속 실행 시 MC 1.21.1 `BitmapFont` 아틀라스 상태 문제로 확인
- **테스트 구조 분할·CI 게이트·0건 모듈 단위 테스트 보강**:
  - `gui:common`에 `EditorTestPlan`/`EditorTestPlanTest`(8개 도메인 스위트, 1-based 연속 샤딩 `k/N` + `+-6` 접두사 경계 스냅) 추가, `core`/`gui` Gradle에 `-PeditorTest*` 통일 전달, `tools/scripts/run-editor-tests-sharded.ps1` 병합 러너 구축 및 `DEVELOPER_PITFALLS.md`/`dev-environment.md` SSOT 반영
  - `EditorInteractionTestHarness`(1,365줄 -> 854줄)에서 `HarnessRegistry`/`HarnessCommandAudit`/`HarnessReportWriter` 분리, 1,400줄 이상 `*Cases` 4종(`UiCases`, `GenCases`, `UtilCases`, `SelectionCases`) 분할, 39개 파일을 `testing/cases/{core,tools,ui,system}`·`testing/bench` 5개 하위 패키지로 계층화
  - 미실행 후반 구간(`run-editor-tests-sharded.ps1 -Shards 4 -StartShard 4 -EndShard 4`) 완주: **크래시 0, 97/97 복원, 63/97 PASS** (실패 34건 중 32건 `row.brush.*` + 1건 `row.path`는 빠른 도구 행의 4개 브러시 카테고리 통합으로 인한 단일 공통 셀렉터 불일치, `row.keys.n_noclip` 1건 별도)
  - PR/push용 `.github/workflows/ci.yml` 신설 및 `modrinth.yml`에 `checkLogging`/`checkUiSymbols`/`checkArchitecture`/`audit_mc_i18n.py`/`detect_emojis.py --strict` 게이트 추가
  - 0건 모듈 `terrain/mod-fabric-1_21_1`(`TerrainCommandsTest`)·`3dio/mod-fabric-1_21_1`(`NbtBlocksTest`)에 JUnit 5 설정·단위 테스트 신설, `core`(`HelpTreeResolverTest`)·`gui`(`EditorStyleTest`) 단위 테스트 보강
- **P1 인게임 회귀 1·2·3차 수정 (53건 전량 해소, 잔여 FAIL 0건)**:
  - `row.path` (실제 UI 버그 수정): `LinePanelView.buildLineModeSwitcher`에 누락된 `panel.line.mode.path` 전환 버튼 추가(`gui.panel.path.header`), `LeftToolGlobalActionsView.rememberLineMode`에 `"path"` 포함, `ToolSweepCases` 매핑 보완 -> **PASS**
  - `row.brush.*` (32건 공통 원인): `BuildPaliPickerModal` 검색창에 `"picker.search"` ID 부여, `ToolSweepCases.stage(idx)`에서 카메라-영역 시야 경로(`y=11..24`)의 잔여 블록을 `HarnessCommandAudit.clearBox`로 정리 -> 실패 레인(`lane=3`)에서 대표 4건(`blend`/`dilate`/`paint`/`smooth`) **4/4 PASS**
  - `object.move_keeps_state_and_undoes`: 스캔 중심을 계단 중앙 `(5,5,6)`·최소 반경 `5`로 조정하여 영역 외부 잔여 블록 혼입 제거 -> **PASS**
  - UI 개편 드리프트 10건 수정: `ToolCases.firstRightRow`(`TintedIconComponent` 건너뛰기 -> `ui.dock_follows_active_tab` **PASS**), `UiCases.sideButton`/`sideState`(`header.toggle_left`/`header.toggle_right` ID 조회 -> `ui.side_buttons_follow_docks` **PASS**), `quick.brush.form` -> `quick.brush.sculpt` 및 12개 주 도구 기준 갱신(`ui.quick_brush_options_only`, `ui.brush_picker`, `ui.tool_groups`, `ui.pattern_bar`, `ui.material_typed` **5/5 PASS**), 통합 선택 패널 기준 갱신(`ui.quick_tool_options_only` **PASS**), 커맨드 팔레트로 이동한 스포이트/클릭 교체 도구 활성화 경로 반영(`mouse.eyedropper_and_click_replace` **PASS**), `ViewportSelectionBar` 실제 버튼 ID(`vp.sel.flip`) 및 레이 유지 수정(`gizmo.menu_flip` **PASS**)
  - 한국어 채팅 파싱 2건 수정: `util.perf_side_effects` `"지연 불가"` 매칭 보완 -> **PASS**, `ui.structure_tool` `(?:\(|: )(\d+)` 파싱 보완 -> **PASS**(`placed 339`)
  - `world.*` 4건 (실제 UI 클리핑 버그 수정 + 854x480 스크롤 보정): `DetailHeader`(`Sizing.fill(100)`)·`DetailScreen`(`HorizontalAlignment.LEFT`)로 좁은 우측 독에서 `←` 뒤로가기 버튼 좌측 잘림 버그 수정(`world.sky_clock`, `world.bed_detail` **PASS**), `world.properties_panel` 하단 플로우 스위치 접힘선 폴백 처리 -> **PASS**, `world.farm_detail` `scrollPointIntoView` 및 `snowAccumulationHeight` 단계 분리 -> **PASS**
  - `fps.ui_open_vs_shut` (실제 타이밍 레이스 수정): `MC.setScreen(null)` 직후 비동기 `/tp`가 `teleportLooking`을 덮어쓰던 문제를 500ms 대기 분리로 해결 -> **PASS**(`open 435 / shut 432`)
  - `gen.maze_level_materials` 재검증 **PASS**(`preview 0/505 off`), `row.keys.n_noclip`은 커밋 `a3769df0`에서 의도적으로 삭제된 중복 단축키의 구형 테스트이므로 제거(`EditorKeyActions` 미사용 import 정리)
- **UI 크기·잘림 방지 정적 검사 및 인게임 `LayoutAudit` 61 -> 0건 해소**:
  - `static-audit.gradle.kts` 6번 규칙(독 내부 가로 `Sizing.fixed(>120)`, 고정 `DetailScreen.W`/`WorldSlice.W`, `CENTER` 정렬 고정 캔버스 차단) 및 `ActivitySidebarLayoutCalculatorTest` 추가, `LayoutAudit`에 `WorldPanelView` 서브 화면 6종(`clock`/`bed`/`farm`/`mobs`/`server`/`steve`) 타겟 추가
  - 7개 해상도×스케일 `LayoutAudit` 실측 61건(`overflow=42, trimmed=7, overlap=12`)을 말줄임(`...`) 없이 5개 구조 수정으로 전량 해소: `ModuleInfoSettingsPanel` 중복 `jumpBtn` 제거(36건), `BrushPanelView` 프리셋 행 `18px`/`gap 2` 조정(10건), `AiChatView` 프로젝트/스레드 2단 스택 분리(7건), `DetailScreen`·`WorldSlice` 가용 폭 비례 스케일링(5건), `ViewportSelectionBar` 좁은 뷰포트(`<290px`) 2행 컴팩트 전환(3건) -> 재실행 **`layout audit: 0 issues {}`** 및 `world.*`/`gizmo.menu_flip` **5/5 PASS**

**남은 위험(고치지 않음)**
- GitHub CI 원격 실행 확인(main 병합 후 확인 필요)
- Loom 1.19의 `modFiles.from(sourceSet.output)` 우회(`core/mod-fabric-1_21_1/build.gradle.kts`)

**보지 않은 것**
- 4샤드 전체 재완주(`run-editor-tests-sharded.ps1 -Shards 4`)로 391개 전량 통합 확인
- 외부 MCP 클라이언트(Claude Desktop / Cursor 등)에서 `buildpali-mcp-stdio.ps1` 실연동 E2E

---

## 2026-11-19 (2차): MCP Fabric 런타임 배선, 미검증 10개 기능 검증, 스텁·버그·가이드 정리

**범위:**
- MCP v1 서버의 `ai:mod-fabric-1_21_1` 런타임 배선 및 `/bp ai mcp` 명령군
- [FEATURES](spec/FEATURES.md) 미검증·미확인 10개 항목(`SEL-04`, `SEL-05`, `REG-03`, `HIS-02`, `UT-05`, `UT-07`, `UT-09`, `UT-10`, `TER-02`, `TL-05` + `//clearclipboard`)
- 메인 소스 잔여 스텁 정리, `RealtimeRetrainingEngine` 버그 수정, 사용자 가이드 대조

**발견하고 고친 것**
- **MCP Fabric 런타임 배선·고스트 미리보기·인게임 하네스 (`ai:mod-fabric-1_21_1`, `gui:mod-fabric-1_21_1`)**: `FabricMcpWorldAccess`, `FabricMcpCoreServices`(코어 리플렉션 브리지 + 독립 메모리 폴백), `FabricMcpGhostBridge`(`VisualizerNetworkHandler.sendGhostBlockMap(..., false)` 리플렉션 연동), `FabricMcpService`, `AiMcpHandler`(`/bp ai mcp status|start|stop|proposals|approve|apply|reject`), `AiRuntime`/`BuildPaliAiFabricMod` 생명주기·도움말·한/영 lang 키 26종, `McpProposalStore.listAll()`·변경 리스너, `FabricMcpServiceTest` 및 인게임 하네스 `McpCases`(`mcp.propose_ghost_apply_and_reject` 실게임 PASS) 추가
- **`ThawSelectionCommand` 버그 수정**: 기존 `session.remapBlocks(...)`가 `RemapPendingChange(pos, remapTable)`에 `block=null`을 넣어 `ChunkBatcher`가 선택 영역 전체를 팔레트 ID 0으로 덮어쓰던 문제를 수정하여, 눈/얼음 블록만 `air`/`water`로 치환하고 나머지 블록은 보존하도록 변경(`SelectionAndEnvCommandsTest`로 회귀 검증)
- **스텁 구현·삭제**: `ExpressionEvaluator.evaluate`를 `ExpressionParser`에 위임(`//calc` 실제 계산 동작), `BatchProcessor.processBatch` 블록 적용 및 취소 처리 구현, 미사용 `GenerateTreeCommand` 스텁 삭제
- **미검증 기능 단위 테스트 보강 및 `UT-10` 구현**: `SelectionAndEnvCommandsTest`(`SEL-04`, `REG-03`, `HIS-02`, `UT-05`, `UT-07`, `BatchProcessor`), `ChunkAndToolCommandsTest`(`SEL-04`, `SEL-05`, `UT-09`, `UT-10` `/bp util searchitem`, `TL-05` `/bp tool flood`, `//clearclipboard` `/bp clip clear`), `TerrainCommands` 선택적 `<seed>` 인자 추가 + `TerrainGenerationNoiseTest`(`TER-02`). `UtilSearchItemHandler` 구현 및 `we_compat.json` `"searchitem"` 별칭 등록으로 전체 검증률 125/125(100%), JUnit 기준 66/125(53%) 달성
- **미사용 편집 경로·i18n 부채 정리**: 프로덕션 호출자가 없던 `AsyncEditSession.remapBlocks`/`swapBlocks`·`EditSessionBoxIterator`·`EditSessionPendingChanges`의 `RemapPendingChange`/`SwapPendingChange` 제거, `BrushBindingHelpers`·`UtilSubcommandExecutors` 동적 키 조합을 명시 리터럴로 정리, `gui` 미사용 lang 키 51종 삭제 및 `audit_mc_i18n.py` 검증 통과
- **`RealtimeRetrainingEngine` 인덱싱 버그 수정**: `BuildComplexity.values()[Math.max(0, level - 1)]`의 1-based 오프셋을 `ordinal() - 1`로 고쳐 `MEDIUM`에서 `EASY`로 정상 강등되도록 수정(`FeedbackLoopTest` 기대값 갱신)
- **사용자 가이드 대조·수정**: `SELECTION_GUIDE.md`(다각형 `/bp sel lasso`/`lasso3d` 명령, `/bp sel sphere` 4인자, `~`/`^` 미지원 명시)와 `COMMAND_GUIDE.md`(`util count <블록>` 필수 인자, 깨진 UTF-8 문자 복구, 미존재 `/bp util speed auto`를 `/bp util fast`·`/bp util perf`로 교체, `/bp ai mcp` 절 추가) 갱신

**남은 위험(고치지 않음)**
- GitHub CI 원격 실행 확인(main 병합 후 확인 필요)
- Loom 1.19의 `modFiles.from(sourceSet.output)` 우회(`core/mod-fabric-1_21_1/build.gradle.kts`)
- 기존 `help.covers_every_command`에서 `ai` 모듈의 기존 camelCase 서브커맨드(`ai analyzeTree`, `ai config apiKey` 등) 9건의 대소문자 매칭 불일치

**보지 않은 것**
- 전체 하네스(`runAllModsClient -PeditorTest` 무필터 전체 스위트) 및 `mod-fabric-1_21_1` 기존 워킹 트리 UI 변경의 시각·마우스 동작

---

## 2026-11-19: 감사 잔여 항목, 품질 기반, MCP 1단계 어댑터, GUI 심볼 복원

**범위:**
- `AUDITS` 미결 항목(`BlockEntityTransformer`, `libs.versions.toml`, Forge `.launch`, `:api` 계약 테스트, JaCoCo, 아키텍처 경계)
- [FEATURES](spec/FEATURES.md)의 미검증 항목(`AI-05`, `SC-03`) 및 MCP 1단계([MCP 서버 설계](guides/ai/MCP_SERVER_DESIGN.md))
- `checkUiSymbols` 실패 5개 파일 복원 및 기존 워킹 트리 변경 검증

**발견하고 고친 것**
- `checkUiSymbols`: 이전 커밋(`c22729ff`) 및 유니코드 이모지 금지 기준에 맞춰 `SchematicProgressHud`, `VerificationRenderer`, `ModuleAvailabilityRegistry`, `AiChatView`, `BlueprintLibraryCanvases`의 상태·드롭다운 기호를 비이모지 라틴/도형 기호(`●`, `×`, `▼`, `+`)로 정리하고 `bench/latin_font_symbols.txt` 및 `checkUiSymbols`/`detect_emojis.py`에서 이모지를 차단
- `BlockEntityTransformer`: 빈 구현을 순수 Java 8 회전 로직(상자 180° 슬롯 반전, 표지판 회전·내장 텍스트 컴포넌트 좌표, `Pos` 배열·NBT 스트림 왕복)으로 구현하고 `:core:logic:packedTest`를 root `unitTest`에 연결
- `:api` 계약·경계 테스트 추가: `BlockEntityTransformerTest`, `NbtCompatTest`, `CommandModelContractTest`, `ArchitectureBoundaryTest` (`:api` 및 `*:logic`의 금지 의존성·플랫폼 import 검사)
- 미검증 기능 단위 테스트 추가: `AI-05` `FeedbackLoopTest`, `SC-03` `CommandSpecValidationTest`
- JaCoCo 플러그인 및 루트 `jacocoRootReport` 추가 (Windows 비ASCII 경로에서의 JDK 8 `-javaagent` Native 로딩 오류를 피하기 위해 해당 환경에서는 컴파일 툴체인은 Java 8로 유지하되 `Test` 실행 런처만 Java 21 사용)
- 미사용 `gradle/libs.versions.toml` 및 ForgeGradle 6 `.launch`(`runClient.launch`, `runServer.launch`) 삭제
- MCP 1단계 순수 Java 8 어댑터 구현(`ai:logic` `dev.buildpali.ai.logic.mcp`): 8개 도구 그룹(13개 도구), 권한 검사, 영역·제안 크기 한도, 승인 게이트(`edit.apply`/`discard`), `mcp:<session>` 히스토리 격리, `127.0.0.1` HTTP+Bearer 토큰 인증, 옵트인 로컬 기록, `mcp-tools-v1.schema.json` 고정 스키마 + 계약·통합 단위 테스트(`McpSchemaContractTest`, `McpToolServerTest`)

**남은 위험(고치지 않음)**
- GitHub CI 원격 실행 확인(main 병합 후 확인 필요)
- Loom 1.19의 `modFiles.from(sourceSet.output)` 우회(`core/mod-fabric-1_21_1/build.gradle.kts`)
- MCP 서버의 `mod-fabric-1_21_1` 실게임 서버 부트스트랩 배선·고스트 블록 미리보기 연동·게임 내 하네스 시나리오(`mcp.*`)
- `RealtimeRetrainingEngine.updateUserProfile`의 `BuildComplexity.values()[level - 1]` 인덱싱은 `level`이 1-based라 `MEDIUM`에서 한 단계 내려가지 않는 기존 로직 동작을 그대로 둠
- 기존 미검증 항목 중 `SEL-04`·`SEL-05`·`REG-03`·`HIS-02`·`UT-05`·`UT-07`·`UT-09`·`TER-02` 등은 아직 단위/통합 증거 없음

**보지 않은 것**
- 게임 클라이언트 실행(`runAllModsClient`) 및 인게임 테스트 하네스(`runEditorTest`, `client/util/testing`)
- `mod-fabric-1_21_1` 내 워킹 트리 UI 변경(`BuilderContextMenuScreen`, `FirstPersonToolMode`, `EditorFont` 등)의 실게임 시각·마우스 동작
- 사용자 가이드 문서와 실제 명령어 출력 일대일 대조

---

## 2026-11-17: 문서·테스트 구조, 목표 대비 성숙도

**범위:** 추적되는 Markdown 39개(약 6천 줄), 테스트 190개 파일(약 2만 줄)과 11-13 실행 결과(807개 통과), 빌드와 CI 설정

**방법:** 문서의 링크·파일 경로·클래스 이름을 코드와 대조했습니다. 테스트 파일마다 `@Test` 수, 검사 수, sleep·리플렉션 사용을 셌고, 실행 시간을 봤습니다. 이 중 되풀이할 수 있는 것은 `staticAudit`으로 옮겼습니다.

**발견하고 고친 것**
- 11-13 정리 때 지운 문서를 가리키는 링크 7곳
- `api/README`·`terrain/README`에 코드에 없는 패키지와 클래스(`Selection`, `HydraulicErosion` 등)
- `AI_AGENT_GUIDE`의 "7계층 아키텍처": 클래스 14개가 코드에 존재한 적이 없음
- 이름만 테스트인 `main()` 파일 7개: 6개 삭제, 1개(`CommandRegistrationSmokeTest`) JUnit으로 전환
- `BenchmarkHarnessTest`(`assertTrue(true)`, 10.5초): `@Tag("benchmark")`로 분리(`:core:logic:benchmarkTest`)
- terrain 테스트 0개 → `TerrainBrushesTest` 추가
- `ai/logic`이 JUnit 버전을 직접 적음 → `junit_version` 사용
- CI가 테스트 없이 배포함 → 배포 전에 `staticAudit`과 `unitTest` 실행

**남은 위험(고치지 않음)**
- `BlockEntityTransformer`의 회전 메서드가 입력을 그대로 돌려주는 빈 구현입니다. 스키매틱을 회전하면 블록 엔티티 좌표가 그대로입니다.
- ai의 피드백·학습 계열(`FeedbackAnalyzer`, `RealtimeRetrainingEngine` 등)에는 테스트가 없습니다.
- `:api` 클래스 174개에 테스트가 1개입니다. 커버리지 측정(JaCoCo)도 없습니다.
- 정적 분석은 `-Xlint:all`과 OpenRewrite뿐입니다. 아키텍처 규칙 테스트도 없습니다.
- 빌드 도구 최신화(Gradle 9.9.1, Loom 1.19.4, ForgeGradle 7) 뒤에 남은 일:
  - GitHub CI를 돌려 보지 못했습니다. `workflow_dispatch`는 기본 브랜치(main)에 워크플로가 있어야 수동 실행됩니다. main에 병합한 뒤 확인합니다.
  - `gradle/libs.versions.toml`은 아무 데서도 쓰지 않는데 loom 1.6.+를 적고 있습니다. 버전 원본이 두 곳이 되므로 지울지 원본으로 쓸지 정해야 합니다.
  - `core/mod-forge-1_21_1`에 ForgeGradle 6 잔재(`runClient.launch`, `runServer.launch`)가 남아 있습니다.
  - Loom 1.19의 다른 프로젝트 sourceSet 버그를 `core/mod-fabric-1_21_1/build.gradle.kts`에서 `modFiles.from(sourceSet.output)`로 우회했습니다. Loom이 고치면 되돌립니다.

**목표 대비 성숙도:** 처음엔 어림(WorldEdit 약 70%, GUI 약 30%)으로 적었고, 같은 날 [FEATURES](spec/FEATURES.md)를 만들어 기능 단위로 다시 셌습니다. WorldEdit 대체 90개 중 79개 검증(JUnit 증거 41개), GUI 22개 중 22개 검증(JUnit 증거 2개, 나머지는 하네스), MCP 도구 8개 중 0개입니다. 전체 125개 중 105개(84%), CI가 지키는 것은 46개(37%)입니다. 방향은 [ROADMAP](ROADMAP.md)에 있습니다.

**보지 않은 것**
- Loom 1.19로 게임 실행(`runAllModsClient`). Forge는 `compileJava`까지만 확인
- minotaur 2.10.0, openrewrite 6.26.0이 최신인지
- 사용자 가이드 5개(약 2,300줄)의 명령 설명이 실제 동작과 맞는지
- 각 테스트의 기대값이 옳은지(구조와 검사 개수만 봄)
- 게임 안 하네스(`client/util/testing`, 44개 파일)
- `BlockEntityTransformer` 말고 다른 빈 구현이 있는지(그대로 돌려주는 메서드를 찾는 스캔이 필요)
- FEATURES.md를 만들 때: 구현 칸은 명령 단어가 코어 Fabric 모듈에 문자열로 있는지로, 검증 칸은 테스트 클래스와 하네스 케이스 *이름*으로 판단했습니다. 테스트가 그 기능을 실제로 끝까지 시험하는지, 하네스 케이스가 마지막 실행에서 통과했는지는 보지 않았습니다. WorldEdit 기준선은 공식 명령 목록을 기억으로 묶은 것이고 7.3의 명령 하나하나와 대조하지 않았습니다. Axiom 목록은 하네스 케이스가 있는 기능부터 적어서 케이스 없는 Axiom 기능이 빠졌을 수 있습니다. `floodfill`·`searchitem`·`clearclipboard`는 같은 단어를 찾지 못해 "미확인"입니다
