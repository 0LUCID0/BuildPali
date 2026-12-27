# 전용 서버 대량 편집 벤치마크

**측정 기준**. 판정은 Java 21로 잰 값으로 합니다(마인크래프트 1.21.1이 대상으로 하는 판). 같은 장비도 한 시간 사이에 30% 넘게 흔들리므로, 채택 판단에는 같은 시간대에 번갈아 돌린 실행끼리의 비교만 씁니다. 2026-12-20부터 두 서버 모두 `randomTickSpeed 0`으로 잽니다. 묶음은 지형 위 공기 속 상자 편집(`all`, `small`, `large`), 지형 안 편집(`work`), 실전 혼합 편집(`real`)이며, `--discard-first`(기본 켜짐: `unloaded` 쌍 제외 측정 전 1회 예열)와 `--rotate`를 씁니다. 5회 교대 결과는 양끝 1개씩 제외한 절사 평균(`Trim3`)을 기본으로 표기하고, 전체 상세 기록은 [BENCHMARK_ARCHIVE.md](BENCHMARK_ARCHIVE.md)에 보존합니다.

## 최신 단일 기록 (`Trim3`, 46개 종합 vs Paper+FAWE)

- **기준 측정**: `work` (`120xx`, `progref1`) + `all` (`121xx`, `progref1`) + `real` (`134xx`, `moonwin5`).
- **정확성**: BuildPali 전 실행 `wrong=0`, `verifiedAll=True` (FAWE `real` `overlay 96x81x51` `wrong=410` 5/5 실패).

| 플랫폼 | `work` (16) T / A | `all` (12) T / A | `real` (18) T / A | **합계 (46) T / A** |
|---|---:|---:|---:|---:|
| **Vanilla** | `0.51× (12/16)` / `0.73× (13/16)` | `0.68× (11/12)` / `0.63× (9/12)` | `0.54× (15/18)` / `0.98× (8/18)` | **38/46 (82.6%) / 30/46 (65.2%)** |
| **Moonrise** | `0.59× (16/16)` / `0.50× (16/16)` | `0.70× (11/12)` / `0.38× (12/12)` | `0.71× (11/18)` / `0.43× (17/18)` *(중앙값 `18/18`)* | **38/46 (82.6%) / 45/46 (97.8%)** *(중앙값 **46/46**)* |
| **ScalableLux** | `0.77× (11/16)` / `1.02× (6/16)` | `1.00× (7/12)` / `0.81× (8/12)` | `0.97× (6/18)` / `0.99× (9/18)` | **24/46 (52.2%) / 23/46 (50.0%)** |

> `moonwin5` 5×5(`134xx`) 이후 반영된 `moonwin6`(`c536b835`) · `moonwin8`(`ac858de6`)의 5×5 전체 재측정은 아직 전이며, 아래 변경 일지에 2×2 교대 차이를 따로 적었습니다.

## 최근 변경 일지 (직전 대비 요약 diff)

| 날짜 | 이름 (커밋) | 핵심 변경 | 직전 대비 변화 | 상태 | 근거 |
|---|---|---|---|---|---|
| 2026-12-26 | `moonwin9` | Moonrise `expandWithHalo` 제거 | `real` 합계 **`-10.1%` (`15/18`승)**, 패킷 `-46~80%`, 할당 `-48.6 MiB` (조명 이음새 미검증) | 보류(원복·업스트림 확인 대기) | `13811/13821` |
| 2026-12-26 | `moonwin8` (`ac858de6`) | `CURRENT_DATA_VERSION`·BE 타입 ID 캐시·`placeKnownStateBatched` | `undo set contents` **`-8.9%` (`-154.1ms`)**, 할당 `-4.20 MiB` | 채택 | `13711/13721` |
| 2026-12-26 | `moonwin7` | `FabricChunkUpdatePacer.flushIfReady` 즉시 배출 | `real` 합계 `-0.1%` (`8/18`승) | 기각(원복) | `13611/13621` |
| 2026-12-26 | `moonwin6` (`c536b835`) | `taubin3d` 26비트 마스크·`roughness3d` 병렬·`BOX` `Grid.read` 직결 | `smooth x4` `qIdle` **`-30.7%`**, `settled` **`-25.7%`**, 할당 **`7.93 MiB`** | 채택 | `13511/13521` |
| 2026-12-26 | `moonwin5` (`5d55c56a`) | `SmoothingField`/`VolumeScratch` 재사용·`Grid` 컴팩션 (`minWait=1` 기각) | `smooth x4` 할당 M **`35.39→8.90M (-74.9%)`**, V **`15.88M`**, S **`29.25M`** | 채택 (`minWait=1` 원복) | `13411~13454` |
| 2026-12-26 | `binnbt1` (`7f86828b`) | 블록엔티티 바이너리 NBT 스트리밍 직렬화 | `set/undo contents` 할당 **`-266.9 / -85.7 MiB`** (`-40.5% / -12.8%`) | 채택 | `12511/12521`, `126xx` |
| 2026-12-26 | `realopt1` (`6c1d8d13`) | `SmoothingField` Y+Z 융합·`SimpleBlock.hashCode` 캐시 | `smooth x4` **`-16.6%`**, `undo replace far 12M` **`-10.6%`**, 할당 `-157.7 MiB` | 채택 | `12411/12421` |
| 2026-12-26 | `progref1` (`d2838746`) | `BatchProgressFeedbackHelper` 리플렉션 `Method` 캐시 | `all` 할당 **`-9.3%`**, `set 4M unaligned` **`-7.1%`** | 채택 | `11711/11721`, `120xx~122xx` |
| 2026-12-25 | `mixed1` (`964210c2`) | `FabricMixedSectionBuilder` `gidToLid`·직접 `storage.set` | `all` 합계 **`-1.7%` (`8/12`승)**, r1 `set 4M mixed` **`-11.0%`** | 채택 | `11611/11621` |
| 2026-12-25 | `smooth1` (`9409842f`) | `SmoothingField` L1 슬랩·Z-타일 복사 | `smooth x4` **`213.8→182.9ms (-14.4%)`** | 채택 | `11311/11321` |
| 2026-12-25 | `varbuf1` (`89f81fcc`) | `VarBuffer.putVarLong` 고속 경로·팔레트 zigZag 사전 계산 | `work` 합계 **`-10.4%`** | 채택 | — |
| 2026-12-25 | `rpal1` (`07fda603`) | `replaceBoxNow` 단일 패스 팔레트 ID 치환 | `replace 4M` **`832.0→318.7ms (2.61×)`** | 채택 | — |
| 2026-12-25 | `rswap1` (`dbef2062`) | `replaceBoxNow` `swapUnsafe` 고속 경로 | `replace 4M` **`877.7→439.1ms (2.00×)`** | 채택 | — |

이전의 모든 상세 기록·표·기각 실험은 [BENCHMARK_ARCHIVE.md](BENCHMARK_ARCHIVE.md)에 그대로 보존되어 있습니다.
