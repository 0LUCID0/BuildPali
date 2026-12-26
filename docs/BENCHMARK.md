# 전용 서버 대량 편집 벤치마크

**측정 기준**. 판정은 Java 21로 잰 값으로 합니다(마인크래프트 1.21.1이 대상으로 하는 판). Java 25와 `-XX:+UseCompactObjectHeaders`는 보조 줄로, 같은 빌드를 `dedicated_ab_bench.py --java <JDK 25 java.exe> --compact-headers`로 따로 잽니다. 두 줄의 수치를 섞어 비교하지 않습니다. 같은 장비도 한 시간 사이에 30% 넘게 흔들리므로, 채택 판단에는 같은 시간대에 번갈아 돌린 실행끼리의 비교만 씁니다. 2026-12-20부터 두 서버 모두 `randomTickSpeed 0`으로 잽니다(잔디 번짐·싹 자람이 검사 대상 블록을 바꾸므로). 그 전 기록과 섞어 비교하지 않습니다. 묶음은 지형 위 공기 속 상자 편집(`all`, `small`, `large`)과 지형 안 편집(`work`: 4M 바꾸기, 반지름 48 구, 512k 붙여넣기, 32k 설정 5번, 각각 되돌리기)이 있고, `--rotate`(측정 쌍 순서를 실행마다 돌림), `--inner-reps N`(한 실행 안 반복), `--discard-first`(기본 켜짐: 측정 전 모든 쌍을 기록 없이 1회 먼저 돌려 예열하되 `unloaded` 쌍은 청크 상태를 보존하려고 건너뜀, 끄려면 `--no-discard-first` / `BENCH_DISCARD=0`)로 횟수와 순서를 바꿉니다. 기본값으로 모든 묶음(`all`, `work`, `real`)의 1회차 측정이 예열된 상태로 통일됩니다. 작업 하나에 대한 결론은 5회 이상(5 대 5)으로 냅니다. 이웃 갱신 정책: FAWE는 `fast-placement: true`(청크 단위 쓰기), BuildPali는 섹션을 직접 쓰고 클라이언트 알림(`NOTIFY_LISTENERS`)만 보내 두 쪽 모두 측정 작업 중 이웃 갱신을 하지 않는 것으로 설정과 코드에서 읽었다. 행동으로는 아직 확인하지 않았다(모래·물 가장자리 검사 미측정). 2026-12-20부터 구 검사는 두 엔진 모두 블록 중심이 반지름+0.5 안이면 채우는 규칙으로 칸마다 정확히 비교한다.

## 2026-12-26 `moonwin8`: `undo set over contents 295k` 블록 엔티티 복원 배치화·`CURRENT_DATA_VERSION`·타입 ID 캐시(채택)

**결론**. `restoreSectionNow`의 `deferredBe` 복원 루프에서 ① `LegacyNbtFixer.CURRENT_DATA_VERSION` 1회 캐시, ② `FabricBulkPlacementHelper.BLOCK_ENTITY_TYPE_IDS` 캐시, ③ `FabricWorldAccess.placeKnownStateBatched`로 섹션 내 `recordChunkWritten`·`addPlaced` 호출을 섹션당 1회로 묶었다. **Moonrise `real` 2×2 교대(`moonwin6` 대비)에서 `undo set over contents 295k`가 두 회차 모두 일관되게 빨라지고 할당도 줄었다(`1,737.6 → 1,583.5ms`, `-154.1ms`, `-8.9%`; 할당 `512.48 → 508.28 MiB`, `-4.20 MiB`).** `set over contents 295k`도 `1,362.3 → 1,328.0ms`(`-2.5%`)로 개선됐다. 전 실행 `wrong=0`, `verifiedAll=True`.

| 작업 | `moonwin6` (`13712/13722`) | **`moonwin8` (`13711/13721`)** | 변화 |
|---|---:|---:|---:|
| **`undo set over contents 295k`** | `1,737.6ms` (`1,784.7 / 1,690.6`) · `512.48 MiB` | **`1,583.5ms`** (`1,589.4 / 1,577.5`) · **`508.28 MiB`** | **`-8.9%` (`-154.1ms`) / `-4.20 MiB`** |
| `set over contents 295k` | `1,362.3ms` · `348.14 MiB` | **`1,328.0ms`** · **`347.91 MiB`** | **`-2.5%` / `-0.1%`** |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `LegacyNbtFixer.CURRENT_DATA_VERSION` + `BLOCK_ENTITY_TYPE_IDS` + `placeKnownStateBatched` | 작업 트리(`moonwin8`) | 2026-12-26 | `real` 2×2 교대, Moonrise DISK, `moonwin6`(`c536b835`) 비교 | `undo set contents` **`1,737.6 → 1,583.5ms(-8.9%)`**, 할당 **`-4.20 MiB`**, `set contents` **`-2.5%`**, 오답 0 | 채택 | `moonwin8.moonrise.disk.13711/13721` 대 `moonwin6.moonrise.disk.13712/13722` |

## 2026-12-26 `moonwin7`: `FabricChunkUpdatePacer.flushIfReady` 재조명 완료 즉시 배출(중립·원복)

**결론**. `StarlightChunkRelighter.releaseInFlight`에서 모든 재조명이 끝나는 즉시 `FabricChunkUpdatePacer.flushIfReady(world)`를 호출해 다음 `START_WORLD_TICK` 대기를 없애려 했으나, **Moonrise `real` 2×2 교대(`moonwin6` 대비)에서 합계 `7,692.9 → 7,688.3ms`(`-0.1%`, `8/18`승)로 중립이었다.** `undo overlay`(`-22.9%`), `stack 4x`(`-23.0%`), `undo stack 4x`(`-13.1%`), `undo hollow cylinder`(`-6.7%`)는 줄었으나 `walls`(`+11.2%`), `undo walls`(`+15.2%`), `smooth x4`(`+19.5%`), `undo set over contents`(`+12.5%`)에서 흔들렸고 `walls`/`undo walls`/`overlay`/`undo smooth x4`는 여전히 `set - l = 23~33ms`가 남았다. 전체 이득이 없어 원복했다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `StarlightChunkRelighter.releaseInFlight` → `FabricChunkUpdatePacer.flushIfReady` | 작업 트리(원복) | 2026-12-26 | `real` 2×2 교대, Moonrise DISK, `moonwin6`(`c536b835`) 비교 | 합계 `7,688.3 / 7,692.9ms`(**`-0.1%`**, `8/18`승), `set-l` `718.7 → 436.3ms`이나 `walls`/`undo walls` 잔존 | 기각(원복) | `moonwin7.moonrise.disk.13611/13621` 대 `moonwin6.moonrise.disk.13612/13622` |

## 2026-12-26 `moonwin6`: `taubin3d` 26비트 이웃 마스크·`roughness3d` 병렬화·`BOX` `Grid.read` 직결(채택)

**결론**. `134xx`의 `queueIdleMs` 분해에서 `smooth x4 96x81x25`의 `255.7ms`는 재조명 꼬리(`lIdle - qIdle ≈ 50ms`, 1틱)가 아니라 `SurfaceSmoothing.volume()` CPU(`qIdle - smp = 205.1ms`)임을 확인했다. ① `SmoothingField.taubin3d`의 26이웃 법선 내적 검사를 26비트 마스크·역수 가중합으로 12스텝 전 1회 사전 계산하고 `VolumeScratch`로 재사용(`f.clone()` 제거 포함), ② `roughness3d`를 X-슬라이스 단위 병렬 합산(결정적 순서)으로 전환, ③ `TerrainArea` `BOX` 경로의 이중 `forEachCell` 람다를 제거해 `Grid.read`에서 직접 채우고 `fixLoneNear`/`roughness3d`의 배열 길이 버그(`occ.length`/`phi.length` → `g.size()`)를 수정했다. **Moonrise `real` 2×2 교대(`moonwin5` 대비)에서 `smooth x4 96x81x25` `qIdle`이 `232.3 → 161.0ms`(`-30.7%`, `-71.3ms`), `settled`가 `283.8 → 210.9ms`(`-25.7%`, `-72.9ms`), 할당이 `9.06 → 7.93 MiB`(`-12.5%`, FAWE `17.87 MiB` 대비 `0.44×`)로 개선됐다.** (로컬 단독 벤치마크: 3D 4패스 `137.8 → 86.7ms`, `-37.1%`.) 전 실행 `wrong=0`, `verifiedAll=True`.

| 지표 (`smooth x4 96x81x25`) | `moonwin5` (`13512/13522`) | **`moonwin6` (`13511/13521`)** | 변화 |
|---|---:|---:|---:|
| `qIdle` (작업 CPU) | `232.3ms` (`185.4 / 279.3`) | **`161.0ms`** (`151.2 / 170.8`) | **`-30.7%` (`-71.3ms`)** |
| `settled` (전체) | `283.8ms` (`235.4 / 332.1`) | **`210.9ms`** (`201.1 / 220.7`) | **`-25.7%` (`-72.9ms`)** |
| 할당 | `9.06 MiB` (`9.16 / 8.97`) | **`7.93 MiB`** (`8.00 / 7.87`) | **`-12.5%` (`FAWE 0.44×`)** |
| `real` 합계 (18개) | `5,991.5ms` | **`5,553.9ms`** | **`-7.3%` (`-437.6ms`)** |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `taubin3d` 26비트 마스크 + `roughness3d` 병렬 + `BOX` `Grid.read` 직결 + `g.size()` 경계 수정 | 작업 트리(`moonwin6`) | 2026-12-26 | `real` 2×2 교대, Moonrise DISK, `moonwin5`(`5d55c56a`) 비교 | `smooth x4` `qIdle` **`-30.7%`**, `settled` **`283.8 → 210.9ms(-25.7%)`**, 할당 **`7.93 MiB(-12.5%)`**, 로컬 3D **`-37.1%`**, 오답 0 | 채택 | `moonwin6.moonrise.disk.13511/13521` 대 `moonwin5.moonrise.disk.13512/13522` |

## 2026-12-26 `moonwin5` `real` 5×5 매트릭스 (`13411~13454`)

**결론**. `moonwin5`(`5d55c56a`)로 `real` 5×5 교대 20회(`13411~13454`, `--discard-first` 기본 켜짐)를 완주했다. **BuildPali 15/15 전 실행 오답 0건**(FAWE `overlay 96x81x51 wrong=410` 5/5 실패). **`smooth x4 96x81x25` 할당 개선은 5회 모두 흔들림 없이 확정됐다**(Moonrise `8.98 / 8.94 / 8.84 / 8.87 / 8.90 MiB`, **`Trim3 = 8.90 MiB`**, FAWE `17.87 MiB` 대비 **`0.50×`**; Vanilla `42.14 → 15.88 MiB`, **`0.89×`**; ScalableLux `55.51 → 29.25 MiB`, **`1.64×`**). Moonrise `undo smooth x4`는 r1/r2에 일시 할당 스파이크(`170.13 / 63.17 MiB`, `gc=0`)가 껴 `Trim3`가 `23.53 MiB`(17/18승)로 잡혔으나, 나머지 3회는 `3.66 / 3.74 / 3.67 MiB`(중앙값 **`3.74 MiB`**, FAWE `10.38 MiB` 대비 **`0.36×`**, 중앙값 기준 **`real` 18/18 · 전체 46/46**)로 안정적이었다.

| 엔진 | `binnbt1` `real` (`126xx`, `Trim3`) | **`moonwin5` `real` (`134xx`, `Trim3`)** | `Mean` | `smooth x4` 할당 (`Trim3`) |
|---|---:|---:|---:|---:|
| **Vanilla** | T `15/18` (`0.47×`) · A `8/18` (`0.91×`) | T **`15/18` (`0.54×`)** · A `8/18` (`0.98×`) | T `15/18` (`0.57×`) · A `8/18` (`0.99×`) | `42.14 →` **`15.88 MiB` (`0.89×`)** |
| **Moonrise** | T `12/18` (`0.61×`) · A `17/18` (`0.42×`) | T **`11/18` (`0.71×`)** · A **`17/18` (`0.43×`)** *(중앙값 `18/18`)* | T `10/18` (`0.78×`) · A `16/18` (`0.55×`) | `35.39 →` **`8.90 MiB` (`0.50×`)** |
| **ScalableLux** | T `9/18` (`0.81×`) · A `8/18` (`1.04×`) | T `6/18` (`0.97×`) · A **`9/18` (`0.99×`)** | T `6/18` (`0.96×`) · A `9/18` (`1.03×`) | `55.51 →` **`29.25 MiB` (`1.64×`)** |

- **최신 46개 종합 (`work` `120xx` + `all` `121xx` + `real` `134xx`, `Trim3`)**: Vanilla **38/46 시간 (30/46 할당)** · Moonrise **38/46 시간 (45/46 할당, 중앙값 46/46!)** · ScalableLux **24/46 시간 (23/46 할당)**.
- **시간 변동 비고**: `134xx`에서는 FAWE의 `smooth x4`(`155.3 → 132.1ms`)와 `undo walls`(`119.9 → 87.2ms`)가 `126xx` 대비 크게 빨라진 반면 BuildPali의 재조명 꼬리(`lIdle - sample`)가 길게 측정돼(`smooth x4` `sample=14.5~42.0ms` vs `lIdle=218.7~319.6ms`, `undo walls` `sample=22~60ms` vs `lIdle=154~213ms`) 시간 승률이 `12/18 → 11/18`로 흔들렸다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `moonwin5` `real` 5×5 매트릭스 확정 | `5d55c56a` (`moonwin5.jar`) | 2026-12-26 | `real` 5×5 교대, V/M/S vs Paper+FAWE, DISK | `smooth x4` 할당 **M 8.90(0.50×) / V 15.88(0.89×) / S 29.25 MiB(1.64×)**, M 할당 `Trim3` **45/46**·중앙값 **46/46**, BP 0/15 오답 | 기록(기준선) | `13411~13454` |

## 2026-12-26 `moonwin5`: `smooth x4 96x81x25` 버퍼 재사용·`Grid` 컴팩션(`Moonrise` 할당 46/46 전승 달성, `minWait=1` 기각)

**결론**. `12701` Moonrise JFR에서 확인된 마지막 Moonrise 할당 패배 작업(`smooth x4 96x81x25`, `35.39 MiB` vs Paper+FAWE `17.91 MiB`)을 단계적으로 줄여 **3개 플랫폼 모두 약 `26 MiB`씩 일관되게 절감했고, Moonrise `smooth x4` 할당이 `35.39 → 8.97 MiB`(`-74.6%`, FAWE `0.50×`)로 떨어지며 `work`·`all`·`real` 할당 46/46(100.0%) 전승을 달성했다.** Vanilla 역시 `42.14 → 15.89 MiB`(`-62.3%`, FAWE `0.89×`)로 역전했고 ScalableLux도 `55.51 → 29.44 MiB`(`-47.0%`)로 줄었다. 전 실행 `wrong=0`, `verifiedAll=True`.

- **단계별 `smooth x4 96x81x25` 할당 변화(Moonrise, `Trim3` 기준선 `35.39 MiB`)**:
  - `moonwin1`: `SmoothingField` 스레드 로컬 작업 버퍼(`line`, `out`, `zb`, `v`, `slab`) + `SurfaceSmoothing.volume()` `list`/`f`/`next` 호이스팅·핑퐁 → **`27.57 MiB`** (`-22.1%`, 2×2 교대 시간 `294.6 → 243.9ms`, **`-17.2%`**).
  - `moonwin2`: `SmoothingField.signedDistanceInto` / `blurredNormalsInto` 추가 및 `phi`/`phiNormals`/`nextPhi`/`nextNormals` 전체 그리드 재사용 → **`25.65 MiB`** (`-27.5%`).
  - `moonwin3`: `SurfaceSmoothing.Grid` 컴팩션(`kind`→`byte[]`, `mat`→`short[]`, `blockEntity`/`nearFluid`/`inBounds`→`byte[] flags`) + dirty-box 경로 `subOcc`/`subNrm` 호이스팅·`f`/`bufB`/`nextPhi` 재사용 → **`22.25 MiB`** (`-37.1%`).
  - `moonwin4`: `VolumeScratch`를 스레드 로컬 캐시로 둔 시도 → **`22.26 MiB`** (실행 간 워커 스레드가 달라 매번 미적중).
  - **`moonwin5`**: `VolumeScratch`를 1슬롯 락프리 대여·반납 풀(GC 압박 시 회수 가능)로 변경 → **Moonrise `8.97 MiB` (`13312`, `-74.6%`, `13211` `10.79 MiB`), Vanilla `15.89 MiB` (`13311`, `-62.3%`), ScalableLux `29.44 MiB` (`13313`, `-47.0%`)**.
- **기각(원복): `StarlightChunkRelighter` Moonrise `minWait=1` (`moonwin1` 2×2 교대)**: Moonrise의 나머지 시간 패배 6건이 `lIdle - sample` 재조명 꼬리 대기인 점에 착안해 유휴 대기 틱을 `2 → 1`로 낮췄으나, 멀티틱 작업에서 이른/중복 재조명을 유발해 `walls` `+7.1%`, `undo walls` `+7.9%`, `stack 4x` `+10.9%`, `set over contents` `+6.8%`, `brush stroke` `+48.0%`(합계 `+6.5%`, 5/18승)로 악화되어 즉시 `minWait=2`로 되돌렸다.
- **3플랫폼 확인 (`13311~13313`, vs Paper+FAWE `155.3ms / 17.91 MiB`)**:

| 엔진 | `binnbt1` (`126xx`, `Trim3`) | **`moonwin5` (`13311~13313`)** | 변화 / FAWE 대비 |
|---|---:|---:|---:|
| **Vanilla** | `192.2ms` / `42.14 MiB` | `216.8ms` (`sample=6.6ms`) / **`15.89 MiB`** | **`-62.3%` (`0.89×`)** |
| **Moonrise** | `211.7ms` / `35.39 MiB` | **`194.0ms`** (`sample=41.7ms`) / **`8.97 MiB`** | **`-74.6%` (`0.50×`)** |
| **ScalableLux** | `267.3ms` / `55.51 MiB` | `376.8ms` (`sample=26.3ms`) / **`29.44 MiB`** | **`-47.0%` (`1.64×`)** |

- **남은 Moonrise 시간 패배 6건**: 모두 배치 자체가 아니라 Moonrise 재조명 꼬리 대기(`lIdle - sample`)이므로 `minWait=2` 유지.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `SmoothingField` 스레드 로컬 작업 버퍼 + `SurfaceSmoothing.volume()` 락프리 `VolumeScratch`·`Grid` 컴팩션 | 작업 트리(`moonwin5`) | 2026-12-26 | `real` V/M/S 각 1회 + `moonwin1` 2×2 교대 | `smooth x4` 할당 **M 8.97(-74.6%, FAWE 0.50×) / V 15.89(-62.3%, 0.89×) / S 29.44 MiB(-47.0%)**, Moonrise 할당 **46/46**, 오답 0 | 채택 | `moonwin5.{vanilla,moonrise,scalablelux}.disk.13311~13313`, `moonwin5.moonrise.disk.13211`, `moonwin1.moonrise.disk.12811/12821` |
| `StarlightChunkRelighter` Moonrise `minWait=1` | 작업 트리(원복) | 2026-12-26 | `real` 2×2 교대, Moonrise DISK, `binnbt1` 비교 | `walls +7.1%`, `stack 4x +10.9%`, `set contents +6.8%`, `brush +48.0%`, 합계 **+6.5%(5/18승)** | 기각(원복) | `moonwin1.moonrise.disk.12811/12821` 대 `binnbt1.moonrise.disk.12812/12822` |

## 2026-12-26 `binnbt1` `real` 5×5 매트릭스(채택 — 전 엔진 최고 기록)

**결론**. `realopt1` + `binnbt1`을 담은 `binnbt1.jar`(`7f86828b`)로 `real` 5×5 교대 20회(`12611~12654`, `--discard-first` 기본 켜짐)를 마쳤다. **BuildPali 15/15 전 실행 오답 0건**(FAWE `overlay wrong=410` 5/5 실패). **`progref1` `real`(`122xx`) 대비 3개 엔진 모두 시간 GM이 대폭 내려갔고, Moonrise는 할당 `17/18`승(`0.42×`)으로 `work`·`all`·`real` 합계 할당 `45/46`(`97.8%`!)에 도달했다.**

| 엔진 | `progref1` `real` (`122xx`) | **`binnbt1` `real` (`126xx`, `Trim3`)** | `Mean` |
|---|---:|---:|---:|
| **Vanilla** | 시간 `0.58×` (14/18) · 할당 `0.80×` (8/18) | **시간 `0.47×` (15/18) · 할당 `0.91×` (8/18)** | **`0.47×` (16/18)** · `0.88×` (9/18) |
| **Moonrise** | 시간 `0.67×` (12/18) · 할당 `0.55×` (14/18) | **시간 `0.61×` (12/18) · 할당 `0.42×` (17/18)** | **`0.62×` (12/18)** · **`0.38×` (17/18)** |
| **ScalableLux** | 시간 `0.95×` (7/18) · 할당 `1.11×` (8/18) | **시간 `0.81×` (9/18) · 할당 `1.04×` (8/18)** | **`0.84×` (7/18)** · `1.03×` (8/18) |

- **`set over contents 295k` (`Trim3`, vs Paper+FAWE `1,124.3ms / 562.7M`)**: Vanilla **`0.86×` / `0.68×`**(`961.4ms / 383.2M`), Moonrise **`0.82×` / `0.62×`**(`925.9ms / 346.7M`), ScalableLux **`0.92×` / `0.72×`**(`1,037.1ms / 406.4M`).
- **`undo set over contents 295k` (`Trim3`, vs Paper+FAWE `1,154.8ms / 543.5M`)**: Vanilla **`1.00×`**(`1,159.6ms`), Moonrise **`0.99×` / `0.94×`**(`1,142.2ms / 512.0M`), ScalableLux **`1.07×`**(`1,233.1ms`).
- **`smooth x4 96x81x25` (`Trim3`, vs Paper+FAWE `155.3ms`)**: Vanilla **`1.93× → 1.24×`**(`192.2ms`), Moonrise **`2.14× → 1.36×`**(`211.7ms`), ScalableLux **`2.46× → 1.72×`**(`267.3ms`).
- **최신 46개 종합 (`work` `120xx` + `all` `121xx` + `real` `126xx`, `Trim3`)**: Vanilla **38/46 시간 (30/46 할당)** · Moonrise **39/46 시간 (45/46 할당!)** · ScalableLux **27/46 시간 (22/46 할당)**.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `realopt1` + `binnbt1` 누적 `real` 5×5 확정 | `7f86828b` (`binnbt1.jar`) | 2026-12-26 | `real` 5×5 교대, V/M/S vs Paper+FAWE, DISK | V **0.47× (15/18)**, M **0.61× (할당 17/18!)**, S **0.81× (9/18)**, `set contents` **0.82~0.92× / 0.62~0.72×**, `undo contents` **0.99~1.07×**, BP 0/15 오답 | 채택 | `12611~12654` |

## 2026-12-26 `binnbt1`: 블록엔티티 바이너리 NBT 스트리밍 직렬화·`hasBlockEntityNbt` 무복사(채택)

**결론**. `12301` JFR에서 `set/undo set over contents 295k`의 `Matcher.<init>` / `Pattern.matcher` **255 MiB** 원인이 블록엔티티 NBT의 SNBT 텍스트 왕복(`toString()` + `StringNbtReader.parse()`)으로 확인됐다. `PlatformBlock`에 무복사 `hasBlockEntityNbt()`·지연 캐시 `cachedDataKey`·직렬화 전용 `rawBlockEntityNbt()`를 추가하고, `DiskBackedChangeSet.RawBlockDataCodec`과 `BinaryChangeSetCodec`(`VERSION = 3`)을 통해 `NbtIo.write` / `NbtIo.readCompound`를 압축 스트림에 직접 스트리밍했다(중간 `byte[]`·`String`·SNBT 파서 제거). **2×2 교대 `real`(Vanilla DISK, `realopt1` 대비)에서 `set over contents 295k` 할당이 `658.7(631.9/685.5) → 391.8 MiB(405.7/377.9)`(`-266.9 MiB`, `-40.5%`, Paper+FAWE `562.5 MiB` 대비 `-170.7 MiB` 우위!), `undo set over contents 295k` 할당이 `669.0(671.1/666.9) → 583.3 MiB(582.8/583.7)`(`-85.7 MiB`, `-12.8%`)로 총 `352.6 MiB` 줄었다.** 정상 2회차(`12521` vs `12522`) 시간도 `1,003.3 → 942.6ms`(`-6.0%`), `1,149.5 → 1,118.5ms`(`-2.8%`)로 빨라졌다(1회차 `12511`은 장비 전체 부하로 `replace far 12M` 1,966ms 등 전 작업이 1.6배 느려져 2회 평균 시간은 `+20.2%`로 잡힘). 오답 0건.

| 작업 | `binnbt1` (`12511/12521`) | `realopt1` (`12512/12522`) | 변화 |
|---|---:|---:|---:|
| **`set over contents 295k` (할당)** | **391.8 MiB** (`405.7/377.9`) | 658.7 MiB (`631.9/685.5`) | **`-266.9 MiB (-40.5%)`** |
| **`undo set over contents 295k` (할당)** | **583.3 MiB** (`582.8/583.7`) | 669.0 MiB (`671.1/666.9`) | **`-85.7 MiB (-12.8%)`** |
| `set over contents 295k` (2회차 시간) | **942.6ms** | 1,003.3ms | `-6.0%` |
| `undo set over contents 295k` (2회차 시간) | **1,118.5ms** | 1,149.5ms | `-2.8%` |
| `real` 전체 할당 (18개) | **5,012.2 MiB** | 5,133.6 MiB | **`-121.4 MiB`** |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `RawBlockDataCodec` + `NbtIo` 직접 스트리밍(`VERSION=3`) + `PlatformBlock.hasBlockEntityNbt`/`cachedDataKey` | 작업 트리(`binnbt1`) | 2026-12-26 | `real` 2×2 교대, Vanilla DISK, `realopt1`(`6c1d8d13`) 비교 | `set/undo contents` 할당 **`-266.9 / -85.7 MiB`(-40.5% / -12.8%)**, 2회차 시간 `-6.0% / -2.8%`, 오답 0 | 채택 | `binnbt1.vanilla.disk.12511/12521` 대 `realopt1.vanilla.disk.12512/12522`, JFR `12301` |

## 2026-12-26 `realopt1`: `SmoothingField` Y+Z 블러 융합·`SimpleBlock.hashCode` 캐시·`FabricWorldAccess` 기본 상태 캐시(채택)

**결론**. `profile.vanilla.disk.12301`(`real` JFR)을 바탕으로 ① `SmoothingField.blurredNormals`의 Y축·Z축 블러 패스를 X-슬라이스 단위로 융합해 L1 캐시에 유지, ② 불변 `SimpleBlock`의 `hashCode()` 생성자 1회 캐시, ③ `FabricWorldAccess`에 속성 없는 블록용 `DEFAULT_STATE_BY_ID` 조회 추가 및 고유 SNBT `dataKey` 블록의 `STATE_OF_BLOCK` 오염 방지 가드를 적용했다. **2×2 교대 `real`(Vanilla DISK, `progref1` 대비)에서 `smooth x4 96x81x25`가 `220.4(205/236) → 183.9ms(219/149)`(`-36.5ms`, `-16.6%`), `undo replace far 12M`가 `1,037.9 → 928.1ms`(`-10.6%`), 전체 합계 `5,721.6 → 5,669.0ms`(`-0.9%`), 전체 할당 `5,166.1 → 5,008.4 MiB`(`-157.7 MiB`, `-3.1%`)로 개선됐다.** 오답 0건. (`undo set over contents 295k`는 `1,121.6 → 1,143.7ms`로 사실상 동일했으며, JFR에서 확인된 `Matcher.<init>`/`Pattern.matcher` **255 MiB**는 SNBT 문자열을 매번 파싱·포맷팅하는 바닐라 경로 비용이다.)

| 작업 | `realopt1` (`12411/12421`) | `progref1` (`12412/12422`) | 변화 |
|---|---:|---:|---:|
| **`smooth x4 96x81x25`** | **183.9ms** (`219/149`) | 220.4ms (`205/236`) | **`-16.6%`** |
| `undo smooth x4 96x81x25` | 44.7ms (`27/62`, 48.6M) | 58.5ms (`69/48`, 150.5M) | `-23.6%` |
| `undo replace far 12M unloaded` | **928.1ms** (`877/979`, 1,484.9M) | 1,037.9ms (`1,041/1,034`, 1,537.4M) | **`-10.6%`** |
| `set over contents 295k` | 962.8ms (`967/959`) | 984.7ms (`1,008/961`) | `-2.2%` |
| `undo set over contents 295k` | 1,143.7ms (`1,126/1,162`) | 1,121.6ms (`1,128/1,115`) | `+2.0%` |
| **`real` 합계 (18개)** | **5,669.0ms** (alloc **5,008.4M**) | 5,721.6ms (alloc 5,166.1M) | **`-0.9%` / `-3.1%`** |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `SmoothingField` Y+Z 융합 + `SimpleBlock.cachedHash` + `FabricWorldAccess.DEFAULT_STATE_BY_ID`·`dataKey` 가드 | 작업 트리(`realopt1`) | 2026-12-26 | `real` 2×2 교대, Vanilla DISK, `progref1`(`d2838746`) 비교 | `smooth x4` **183.9 / 220.4ms(-16.6%)**, `undo replace far 12M` **-10.6%**, 합계 **5,669.0 / 5,721.6ms**, 할당 **-157.7 MiB**, 오답 0 | 채택 | `realopt1.vanilla.disk.12411/12421` 대 `progref1.vanilla.disk.12412/12422`, JFR `12301` |

## 2026-12-26 `progref1` 최종 60회(5×5 교대) 3개 묶음 매트릭스(채택)

**결론**. `rswap1` + `rpal1` + `varbuf1` + `smooth1` + `mixed1` + `progref1` 6건을 모두 담은 `progref1.jar`(`d2838746`)로 60회 5×5 교대 측정(`12011~12054`, `12111~12154`, `12211~12254`, `--discard-first` 기본 켜짐)을 마쳤다. 단발 GC/부하 스파이크 왜곡을 막기 위해 양끝 1개씩 뺀 절사 평균(`Trim3`)을 기본으로 표기하고 전체 평균(`Mean`)을 함께 적었다. **`phases234b` 대비 Vanilla(`34/46 → 37/46`, `80.4%`), Moonrise(`36/46 → 39/46`, `84.8%`), ScalableLux(`23/46 → 25/46`, `54.3%`) 모두 승수가 늘었고, 특히 Moonrise는 `work` 시간 16/16 · 할당 16/16, `all` 할당 12/12 전승을 달성했다.** BuildPali **45/45 전 실행 오답 0**(FAWE `real` 5/5 `overlay wrong=410` 실패).

| 묶음 (작업 수) | Vanilla `Trim3` T / A (Mean T / A) | Moonrise `Trim3` T / A (Mean T / A) | ScalableLux `Trim3` T / A (Mean T / A) | 근거 |
|---|---:|---:|---:|---|
| `work` (16) | **0.51× (12/16)** / **0.73× (13/16)** (`0.51×` / `0.71×`) | **0.59× (16/16)** / **0.50× (16/16)** (`0.59×` / `0.64×`) | **0.77× (11/16)** / 1.02× (6/16) (`0.76×` / `0.99×`) | `12011~12054` |
| `all` (12) | **0.68× (11/12)** / **0.63× (9/12)** (`0.67×` / `0.75×`) | **0.70× (11/12)** / **0.38× (12/12)** (`0.68×` / `0.37×`) | 1.00× (7/12) / **0.81× (8/12)** (`0.99×` / `0.92×`) | `12111~12154` |
| `real` (18) | **0.58× (14/18)** / **0.80× (8/18)** (`0.56×` / `1.04×`) | **0.67× (12/18)** / **0.55× (14/18)** (`0.65×` / `0.57×`) | **0.95× (7/18)** / 1.11× (8/18) (`0.90×` / `1.25×`) | `12211~12254` |
| **합계 (46, `Trim3`)** | **37/46 (80.4%) / 30/46 (65.2%)** | **39/46 (84.8%) / 42/46 (91.3%)** | **25/46 (54.3%) / 22/46 (47.8%)** | BP 0/45 오답, FAWE 5/15 실패 |

- **`replace 4M terrain` (`Trim3`, vs Paper+FAWE `424ms`)**: Vanilla **`1.94× → 1.06×`**(`449ms`), Moonrise **`2.89× → 0.67×`**(`283ms`, `95.3` vs `134.7 MiB`), ScalableLux **`2.58× → 1.33×`**(`566ms`).
- **`all` 단 1개 잔여 패배**: Vanilla(`set 4M unaligned` `1.39×`), Moonrise(`set 4M unaligned` `1.24×`, 배치 자체 `sample`은 `74~119ms`로 FAWE `128~362ms`보다 최대 3.3× 빠름).
- **스파이크 비고**: `12042` Moonrise `undo sphere r48` 1회차에서 G1GC(`gc=1/60ms`, 힙 `4,415 → 1,315M`)와 함께 `1,521.3 MiB` 할당 스파이크가 잡혀 `Mean`이 `0.64× (15/16)`로 흔들렸으나 나머지 4회는 모두 `20.5~20.8 MiB`로 일정했다. `122xx`는 전반적으로 부하가 높아 `smooth x4`가 `1.93~2.46×`로 측정됐다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `rswap1` + `rpal1` + `varbuf1` + `smooth1` + `mixed1` + `progref1` 누적 | `d2838746` (`progref1.jar`) | 2026-12-26 | `work`·`all`·`real` 5×5 교대, V/M/S vs Paper+FAWE, DISK | `Trim3` 승수 **V 37/46 · M 39/46(할당 42/46) · S 25/46**, M `work` **16/16·16/16**, `replace 4M` V **1.06×**/M **0.67×**/S **1.33×**, BP 45/45 오답 0 | 채택 | `12011~12054`, `12111~12154`, `12211~12254` |

## 2026-12-25 `progref1`: `BatchProgressFeedbackHelper` 리플렉션 `Method` 캐시(채택)

**결론**. `11501` JFR에서 `set 4M, watched` 할당의 6.5%(4.73 MiB)를 차지하던 `BatchProgressFeedbackHelper.getProgressDisplay`가 매 호출마다 `Class.forName` + `getMethod` 5종을 반복하던 것을 1회 조회 후 캐시하도록 수정했다. **2×2 교대 `all`(Vanilla DISK, `mixed1` 대비)에서 전체 할당은 `1,171.3 → 1,062.8 MiB`(`-108.5 MiB`, `-9.3%`), `set 4M unaligned`는 `448.4 → 416.7ms`(`-7.1%`)로 줄었다.** 합계 시간은 `3,625.6 → 3,728.1ms`(`+2.8%`, 3/12 승)로 오차 범위 내였다(`set 4M, watched` 2회차 `11721`에 203.8 MiB 스파이크가 겹침; 정상 1회차 `11711`은 `228.0ms / 55.8 MiB`). 오답 0건. 리플렉션 반복 조회 버그 제거 및 할당 감소를 반영해 채택했다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `BatchProgressFeedbackHelper` `Method` 핸들 5종 1회 캐시 | 작업 트리(`progref1`) | 2026-12-25 | `all` 2×2 교대, Vanilla DISK, `mixed1`(`964210c2`) 비교 | 전체 할당 **1,062.8 / 1,171.3 MiB(-9.3%)**, `set 4M unaligned` **416.7 / 448.4ms(-7.1%)**, 합계 시간 3,728.1 / 3,625.6ms(+2.8%), 오답 0 | 채택 | `progref1.vanilla.disk.11711/11721` 대 `mixed1.vanilla.disk.11712/11722`, JFR `11501` |

## 2026-12-25 `mixed1`: `FabricMixedSectionBuilder` `gidToLid` 캐시·직접 `storage.set` 쓰기(채택)

**결론**. `profile.vanilla.disk.11501`(`all` 묶음 JFR)에서 `set 4M mixed` CPU의 16.7%(7/42 샘플)를 차지하던 `FabricMixedSectionBuilder.buildSection`에 ① `gidToLid[]` 캐시(전역 ID → 지역 ID 1회 배열 조회), ② `buildpali-core.accesswidener`를 활용한 `container.data.storage().set(idx, pid)` 직접 쓰기(새 상태 첫 등장 때만 `swapUnsafe` 후 `palIdOfLid` 재구성)를 적용했다. **2×2 교대 `all`(Vanilla DISK, `smooth1` 대비)에서 합계 `4,936.4 → 4,851.4ms`(`-1.7%`, 8/12 승)를 기록했다.** `set 4M mixed`는 정상 회차인 1회차(`11611` vs `11612`)에서 **`sample` `308.3 → 274.7ms`(`-10.9%`), `settled` `604.0 → 537.4ms`(`-11.0%`), 할당 `133.3 → 128.8 MiB`**로 개선됐고, 2회차(`11621`)는 할당이 `256.4 MiB`로 튄 일시 스파이크(`settled=714.5ms`) 때문에 평균이 `+4.5%`로 잡혔다. 오답 0건.

| 작업 | `mixed1` (`11611/11621`) | `smooth1` (`11612/11622`) | 변화 |
|---|---:|---:|---:|
| **`all` 합계 (12개)** | **4,851.4ms** (8/12 승) | 4,936.4ms | **`-1.7%`** |
| `set 4M mixed` (`sample`) | 274.7 / 463.4ms (1회차 **-10.9%**) | 308.3 / 345.6ms | 1회차 `-10.9%` |
| `set 4M mixed` (`settled`) | 537.4 / 714.5ms (`11621` alloc 256.4M) | 604.0 / 594.5ms | 1회차 `-11.0%` |
| `undo 4M mixed` | 393.2ms (`405/382`) | 424.4ms (`429/420`) | `-7.3%` |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `FabricMixedSectionBuilder` `gidToLid` 캐시 + `storage.set` 직접 쓰기 | 작업 트리(`mixed1`) | 2026-12-25 | `all` 2×2 교대, Vanilla DISK, `smooth1`(`9409842f`) 비교 | 합계 **4,851.4 / 4,936.4ms(-1.7%)**, 8/12 승, `set 4M mixed` 1회차 **-11.0%**(`11621` 256.4M 스파이크), 오답 0 | 채택 | `mixed1.vanilla.disk.11611/11621` 대 `smooth1.vanilla.disk.11612/11622`, JFR `11501` |

## 2026-12-25 `runswap1`: `writeSectionRunFast` `swapUnsafe` + `calculateCounts` 실험(기각·되돌림)

**결론**. `writeSectionRunFast`에서 `section.setBlockState(..., false)` 대신 `pc.swapUnsafe` 후 섹션당 `calculateCounts()` 1회 호출 + `deferChecks`의 `skyCheck` 람다 제거를 적용한 `runswap1`을 `smooth1`과 2×2 교대(`real`, Vanilla DISK)로 비교했다. **`undo stack 4x 32k`는 `168.3 → 153.0ms`(`-9.1%`)로 줄었으나, `real` 합계는 `6,566.0 → 7,016.9ms`(`+6.9%`, 5/18 승)로 악화돼 되돌렸다.** 희소한 변경이 많은 섹션(`hollow cylinder` `+50.8%`, `walls` `+16.1%`, `stack 4x` `+17.8%`, `brush stroke` 2회차 `1,071ms` 스파이크)에서는 섹션 끝의 `calculateCounts()`가 4,096셀 전체를 다시 훑는 비용이 `setBlockState`의 증분 카운트 갱신보다 컸다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `writeSectionRunFast` `swapUnsafe` + `calculateCounts` + `deferChecks` 람다 제거 | 작업 트리(`runswap1`, 되돌림) | 2026-12-25 | `real` 2×2 교대, Vanilla DISK, `smooth1`(`9409842f`) 비교 | 합계 **7,016.9 / 6,566.0ms(+6.9%)**, **5/18 승**, `undo stack 4x` 153.0 / 168.3ms, 오답 0 | 기각(되돌림) | `runswap1.vanilla.disk.11411/11421` 대 `smooth1.vanilla.disk.11412/11422` |

## 2026-12-25 `smooth1`: `SmoothingField` L1 슬랩·Z-타일 복사·법선 역수 호이스트(채택)

**결론**. `profile.vanilla.disk.11201` JFR에서 `smooth x4 96x81x25`(CPU 36 샘플 중 21개가 `SmoothingField`)의 핵심 병목이 `squaredDistance` X/Y축 큰 보폭 gather/scatter(10/36)와 `blurredNormals`의 3회 나눗셈/`sqrt`·행 오프셋 재계산(9/36)으로 확인됐다. Y축은 X-슬라이스(`nyNz <= 32,768`)를 L1 슬랩으로 한 번만 복사하고, X축은 Z-타일(16열) 연속 `System.arraycopy`로 바꿨으며, 법선 계산에 `lenSq > 1e-12f` 가드 + 역수 1회 곱셈 + 행 오프셋 호이스트를 적용했다(수치 결과 동일). **2×2 교대 `real`(Vanilla DISK, `varbuf1` 대비)에서 `smooth x4 96x81x25`가 `213.8(186/241) → 182.9ms(207/159)`(`-30.9ms`, `-14.4%`)로 줄었다.** 오답 0건.

| 작업 | `smooth1` (`11311/11321`) | `varbuf1` (`11312/11322`) | 변화 |
|---|---:|---:|---:|
| **`smooth x4 96x81x25`** | **182.9ms** (`207/159`, alloc 42.2M) | 213.8ms (`186/241`, alloc 36.7M) | **`-14.4%`** |
| `undo smooth x4 96x81x25` | 28.3ms (`29/28`) | 57.8ms (`51/65`) | `-51.1%` |
| `real` 합계 (18개) | 6,389.4ms (8/18 승) | 6,444.8ms | `-0.9%` |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `SmoothingField` `squaredDistance` L1 슬랩/Z-타일 + `blurredNormals` 역수·호이스트 | 작업 트리(`smooth1`) | 2026-12-25 | `real` 2×2 교대, Vanilla DISK, `varbuf1`(`89f81fcc`) 비교 | `smooth x4` **182.9 / 213.8ms(-14.4%)**, `real` 합계 6,389.4 / 6,444.8ms, 오답 0 | 채택 | `smooth1.vanilla.disk.11311/11321` 대 `varbuf1.vanilla.disk.11312/11322`, JFR `11201` |

## 2026-12-25 `varbuf1`: `BinaryChangeSetCodec.VarBuffer.putVarLong` 고속 경로·팔레트 zigZag 사전 계산(채택)

**결론**. `10901` JFR에서 `replace 4M terrain` 구간의 CPU 14.8%(4/27 샘플)를 차지하던 `BinaryChangeSetCodec`의 `VarBuffer.putVarLong`/`putByte`에 1바이트 고속 경로와 10바이트 일괄 경로(바이트당 경계 검사·함수 호출·`size++` 제거)를 추가하고, `remap` 팔레트 ID의 `zigZag` 결과를 루프 밖에서 한 번만 계산하도록 바꿨다(출력 바이트 형식 100% 동일). **2×2 교대 `work`(Vanilla DISK, `rpal1` 대비)에서 합계 `2,077.8 → 1,862.5ms`(`-215.3ms`, `-10.4%`, 8/16 승), `replace 4M terrain` `551.8(351/753) → 337.6ms(366/309)`(`-38.8%`), `sphere r48 terrain` `252.4 → 234.3ms`(`-7.2%`)로 개선됐다.** 할당량은 `replace 4M`(`161.2` vs `161.0 MiB`)에서 동일하다(전체 할당 차이는 `sphere r48` 변동분). 오답 0건.

| 작업 | `varbuf1` (`11111/11121`) | `rpal1` (`11112/11122`) | 변화 |
|---|---:|---:|---:|
| **`work` 합계 (16개)** | **1,862.5ms** (8/16 승) | 2,077.8ms | **`-10.4%`** |
| **`replace 4M terrain`** | **337.6ms** (`366/309`, alloc 161.2M) | 551.8ms (`351/753`, alloc 161.0M) | **`-38.8%`** |
| `undo replace 4M terrain` | 267.3ms (`270/264`) | 262.2ms (`289/235`) | `+1.9%` |
| `paste 512k terrain` | 266.0ms (`305/227`) | 253.3ms (`254/252`) | `+5.0%` |
| `sphere r48 terrain` | 234.3ms (`200/269`) | 252.4ms (`237/267`) | `-7.2%` |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `BinaryChangeSetCodec` `VarBuffer.putVarLong` 고속 경로 + `remapZig` 사전 계산 | 작업 트리(`varbuf1`) | 2026-12-25 | `work` 2×2 교대, Vanilla DISK, `rpal1`(`07fda603`) 비교 | 합계 **1,862.5 / 2,077.8ms(-10.4%)**, `replace 4M` **337.6 / 551.8ms(-38.8%)**, 8/16 승, alloc 동일(161.2/161.0M), 오답 0 | 채택 | `varbuf1.vanilla.disk.11111/11121` 대 `rpal1.vanilla.disk.11112/11122`, JFR `10901` |

## 2026-12-25 `rpal1`: `replaceBoxNow` 단일 패스 팔레트 ID 치환(채택)

**결론**. `profile.vanilla.disk.10901` JFR에서 `replaceBoxNow` CPU의 1/3(5/15 샘플)이 `get` + `swapUnsafe` 이중 팔레트 조회로 확인됐다. `buildpali-core.accesswidener`로 컨테이너 내부 `data`에 직접 접근해, 팔레트 크기 256 이하·다른 원본 블록 상태가 없는 섹션에서 `storage.get(idx) == fromPalId` → `storage.set(idx, toPalId)` 단일 정수 루프로 치환하도록 바꿨다(`toSt`가 팔레트에 아직 없으면 첫 일치 1셀만 `swapUnsafe`로 추가한 뒤 즉시 정수 루프로 전환). **2×2 교대 `work`(Vanilla DISK, `rswap1`·Paper+FAWE 대비)에서 `replace 4M terrain`이 `832.0(780/884, 16.5t) → 318.7ms(293/344, 6.5t)`(`-513.4ms`, `-61.7%`, 2.61× 단축)로 줄어 Paper+FAWE(`308.3ms`) 대비 `1.03×`에 도달했고, `work` 전체 합계도 `2,744.5 → 1,799.8ms`(`-34.4%`, 12/16 승, FAWE `3,119.0ms` 대비 `0.58×`)를 기록했다.** 전 실행 오답 0.

| 작업 | `rpal1` (`11011/11021`) | `rswap1` (`11012/11022`) | Paper+FAWE (`11013/11023`) | `rpal1/FAWE` |
|---|---:|---:|---:|---:|
| **`work` 합계 (16개)** | **1,799.8ms** (`-34.4%`, 12/16 승) | 2,744.5ms | 3,119.0ms | **0.58×** |
| **`replace 4M terrain`** | **318.7ms** (`293/344`, 6.5t) | 832.0ms (`780/884`, 16.5t) | 308.3ms (`254/363`) | **1.03×** |
| `undo replace 4M terrain` | 264.4ms (`264/265`) | 266.8ms (`271/263`) | 405.6ms (`479/332`) | **0.65×** |
| `paste 512k terrain` | 257.9ms (`232/284`) | 447.5ms (`240/655`) | 228.4ms (`160/297`) | 1.13× |
| `sphere r48 terrain` | 220.4ms (`221/219`) | 259.4ms (`274/245`) | 495.5ms (`173/818`) | **0.44×** |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `buildpali-core.accesswidener` + `replaceBoxNow` `storage.get`/`set` 단일 패스 팔레트 ID 치환 | 작업 트리(`rpal1`) | 2026-12-25 | `work` 2×2 교대, Vanilla DISK, `rswap1`(`dbef2062`)·Paper+FAWE 비교 | `replace 4M` **318.7 / 832.0ms(2.61× 단축, FAWE 1.03×)**, `work` 합계 **1,799.8 / 2,744.5ms(-34.4%, FAWE 0.58×)**, 12/16 승, 오답 0 | 채택 | `rpal1.vanilla.disk.11011/11021` 대 `rswap1.vanilla.disk.11012/11022` 대 `fawe.paper.disk.11013/11023`, JFR `10901` |

## 2026-12-25 `bctsec1`: `BlockChangeTable.record`의 `sectionKey != seenSection` 가드 실험(기각·되돌림)

**결론**. `BlockChangeTable.record`에서 `!sections.isEmpty()`일 때 이미 `seen`에 들어온 섹션(`sectionKey == seenSection`)이면 `sections.remove`를 건너뛰는 `bctsec1`을 `rswap1`·Paper+FAWE와 2×2 교대(`work`, Vanilla DISK)로 비교했다. **합계 `2,131.7 → 2,181.4ms`(`+2.3%`, 8/16 승), 전체 할당 `516.9 → 517.0 MiB`(`+0.1 MiB`), `replace 4M terrain` `614.2(814/414) → 617.0ms(412/822)`(할당 `161.3 → 161.4 MiB`)로 사실상 동일해 되돌렸다.** (HotSpot C2가 `Long` 박싱을 이미 스칼라 치환했거나 혼합 섹션에서 실질 병목이 아니었던 것으로 보인다.) 한편 같은 교대 측정에서 `rswap1`은 `work` 전체 합계 **`2,131.7ms`로 Paper+FAWE(`2,464.7ms`)를 `-13.5%` 앞섰고**, 조용한 회차(`10822`)의 `replace 4M terrain`도 **`414ms`로 FAWE(`474/439ms`)보다 빨랐다.**

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `BlockChangeTable.record` `sectionKey != seenSection` 가드 | 작업 트리(`bctsec1`, 되돌림) | 2026-12-25 | `work` 2×2 교대, Vanilla DISK, `rswap1`(`dbef2062`)·Paper+FAWE 비교 | 합계 **2,181.4 / 2,131.7ms(+2.3%, FAWE 2,464.7ms)**, 8/16 승, 할당 **517.0 / 516.9 MiB**, `replace 4M` **617.0 / 614.2ms**, 오답 0 | 기각(되돌림) | `bctsec1.vanilla.disk.10811/10821` 대 `rswap1.vanilla.disk.10812/10822` 대 `fawe.paper.disk.10813/10823` |

## 2026-12-25 `budget1`: `TickBudgetTracker` 오버헤드 완충 실험(기각·되돌림)

**결론**. `TickBudgetTracker`의 오버헤드 샘플에서 `tickOverrun`을 제외하고 평균 분모를 `OVERHEAD_WINDOW`(8)로 고정해 단발 초과가 다음 틱 예산을 즉시 꺾지 않게 완충한 `budget1`을 `rswap1`과 2×2 교대(`work`, Vanilla DISK)로 비교했다. **합계 `1,916.6 → 2,338.6ms`(`+422.0ms`, `+22.0%`), 3/16 승으로 악화돼 되돌렸다.** `replace 4M terrain`은 `405.4(441/370, 9t/8t) → 470.6ms(546/395, 10t/8t)`(`+16.1%`)로 느려졌고, 1회차(`10711`)의 `sGap`이 `85.3ms`까지 치솟아(`rswap1` `56.6/65.8ms`) 완충이 오히려 이미 느린 틱의 초과를 키웠다. (1회차 `10711` 전반에 호스트 부하가 섞여 있었으나, 상대적으로 조용한 2회차 `10721` vs `10722`에서도 `394.8` 대 `370.0ms`로 이득이 없었다.)

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `TickBudgetTracker` `budgetOverrun` 전용 + `OVERHEAD_WINDOW` 고정 분모 | 작업 트리(`budget1`, 되돌림) | 2026-12-25 | `work` 2×2 교대, Vanilla DISK, `rswap1`(`dbef2062`) 비교 | 합계 **2,338.6 / 1,916.6ms(+22.0%)**, 3/16 승, `replace 4M` **470.6 / 405.4ms(+16.1%)**, `sGap` 최대 85.3ms, 오답 0 | 기각(되돌림) | `budget1.vanilla.disk.10711/10721` 대 `rswap1.vanilla.disk.10712/10722` |

## 2026-12-25 `rswap1`: `FabricBulkPlacementHelper.replaceBoxNow` 섹션 잠금 해제·`swapUnsafe` 고속 경로(채택)

**결론**. `FabricBulkPlacementHelper.replaceBoxNow`에 보호 섹션·POI 대상이 아니고 `fromDefault`가 블록 엔티티/POI 없이 단일 상태 비교가 가능한 경우, 셀마다 컨테이너 잠금·상태 비교 대신 팔레트 컨테이너 직접 읽기/교체(`get` + `swapUnsafe`, 포인터 동일성 비교, 조명·높이맵 조건 호이스트) 후 섹션당 `calculateCounts`와 버전 증가를 1회만 수행하는 고속 경로를 추가했다. **2×2 교대 `work`(Vanilla DISK, `phases234b`·Paper+FAWE 대비)에서 `replace 4M terrain`이 평균 `877.7 → 439.1ms`(`-438.6ms`, 2.00× 단축)로 절반이 됐고, Paper+FAWE 평균 `342.5ms` 대비 `1.28×`까지 좁혔다.** 특히 부하가 없던 1회차(`10611`)는 **`251.2ms`로 FAWE(`384.5ms`)를 앞섰으며**, 부하가 섞인 2회차(`10621`)에서도 `627.1ms` 대 `phases234b` `1,269.2ms`로 2.0× 우위를 유지했다. 오답 0건.

| 실행 | `rswap1` (ms / ticks / alloc) | `phases234b` (ms / ticks / alloc) | Paper+FAWE (ms / ticks / alloc) |
|---|---:|---:|---:|
| 1회차 (`10611~10613`) | **251.2** (`sample` 251.2) / 5t / 161.5 MiB | 486.2 (`sample` 439.8) / 9t / 160.9 MiB | 384.5 (`sample` 238.3) / 5t / 134.9 MiB |
| 2회차 (`10621~10623`, 부하) | 627.1 (`sample` 627.1) / 13t / 161.0 MiB | 1,269.2 (`sample` 1,225.8) / 25t / 162.4 MiB | 300.5 (`sample` 157.5) / 3t / 134.6 MiB |
| **평균** | **439.1ms / 9.0t / 161.2 MiB** | **877.7ms / 17.0t / 161.7 MiB** | **342.5ms / 4.0t / 134.8 MiB** |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `replaceBoxNow` 팔레트 컨테이너 `swapUnsafe`·포인터 비교·섹션당 1회 집계 | 작업 트리(`rswap1`) | 2026-12-25 | `work` 2×2 교대, Vanilla DISK, `phases234b`(`11a1ebdc`)·Paper+FAWE 비교 | `replace 4M terrain` **439.1 / 877.7ms(2.00× 단축)**, FAWE 대비 **1.28×**(1회차 **251.2 / 384.5ms**), 할당 161.2 MiB, 오답 0 | 채택 | `rswap1.vanilla.disk.10611/10621` 대 `phases234b.vanilla.disk.10612/10622` 대 `fawe.paper.disk.10613/10623` |

## 2026-12-25 `phases234b` 최종 60회(5×5 교대) 3개 묶음 매트릭스(채택)

**결론**. `slwake1` + `rboxfix2` + Phase 2~4(`fillPartialUniform` 잠금 없는 `copyPartialSection`을 `(vanillaSky || bulkLight)`로 확장 및 투명→불투명 대칭 `addNonRoofSkyShell`, `restoreSectionNow`의 `opaqueBulk`, JFR 기반 `SkyShadowPrezero.zeroChunk` 컬럼 불변 호이스트·`VanillaBulkRelighter` fastutil 전환으로 `Long.valueOf` 7.1 MiB 제거·`SmoothingField.blurredNormals` 경계 분기 호이스트)를 모두 담은 `phases234b.jar`로 60회 5×5 교대 측정(`10311~10354`, `10411~10454`, `10511~10554`)을 마쳤다. **BuildPali 3개 엔진 × 3개 묶음(9칸) 모두가 시간 GM에서 Paper+FAWE를 앞섰고, BuildPali는 45/45 전 실행 오답 0(FAWE `real` 5/5 `overlay wrong=410` 실패)을 유지했다. Moonrise는 시간 36/46(78%), 할당 43/46(93%, `work` 16/16 + `all` 12/12 전승!)을 기록했다.**

| 묶음 (작업 수) | Vanilla 시간 (승) | Vanilla 할당 (승) | Moonrise 시간 (승) | Moonrise 할당 (승) | ScalableLux 시간 (승) | ScalableLux 할당 (승) | 근거 |
|---|---:|---:|---:|---:|---:|---:|---|
| `work` (16) | **0.60× (12/16)** | **0.75× (13/16)** | **0.74× (13/16)** | **0.47× (16/16)** | **0.90× (11/16)** | 1.04× (6/16) | `10311~10354` |
| `all` (12) | **0.72× (8/12)** | **0.65× (9/12)** | **0.74× (10/12)** | **0.38× (12/12)** | **0.97× (7/12)** | **0.77× (7/12)** | `10411~10454` |
| `real` (18) | **0.52× (14/18)** | **0.89× (8/18)** | **0.69× (13/18)** | **0.39× (15/18)** | **0.85× (5/18)** | 1.09× (8/18) | `10511~10554` |
| **합계 (46)** | **34/46** | **30/46** | **36/46** | **43/46** | **23/46** | **21/46** | BP 45/45 오답 0, FAWE 5/45 실패 |

- **`skipblk1` 대비 핵심 변화**: Moonrise 시간 승수 **`25/46 → 36/46`(+11승)**, ScalableLux 전 묶음 **`≤ 0.97×`**, `undo 4M unaligned` Vanilla **`1.17× → 0.73×`**, `undo sphere r48` Vanilla **`1.64× → 1.12×`**, `undo paste 512k` Vanilla **`1.23× → 0.87×`**, `set 9.8M aligned` Vanilla **`1.12× → 1.01×`**, `replace 4M terrain` Vanilla **`908.5 → 583.3ms`**(할당 `202.7 → 160.7 MiB`), Moonrise 할당 **`146.8 → 69.4 MiB`**.
- **주요 잔여 패배(Vanilla 기준)**: `replace 4M terrain`(1.94×), `smooth x4`(1.66×), `undo stack 4x`(1.59×), `set 4M unaligned`(1.49×), `set 4M, watched`(1.17×), `set 4M mixed`(1.14×), `undo sphere r48`(1.12×), `sphere r48`(1.20×).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| Phase 2~4(`fillPartialUniform`·`restoreSectionNow`·`SkyShadowPrezero`·`VanillaBulkRelighter`·`SmoothingField`) + `slwake1` + `rboxfix2` | 작업 트리(`phases234b`) | 2026-12-25 | `work`·`all`·`real` 5×5 교대, V/M/S vs Paper+FAWE, DISK | **9/9 전 묶음·전 엔진 GM 시간 우위**, M **36/46 시간 / 43/46 할당 승**, S **0.90/0.97/0.85×**, BP 45/45 오답 0 | 채택 | `10311~10554`, JFR `10201`/`10202` |

## 2026-12-25 `rbatch2`: `replaceBoxNow` 실제 활성 상태에서 `changedBatch` 재검증(기각·되돌림)

**결론**. `rboxfix2`로 `replaceBoxNow`가 실제로 도는 상태에서 `changedBatch` 섹션 일괄 이력 기록을 다시 측정했다. **2×2 교대 `work`(Vanilla DISK, `rboxfix2` 대비)에서 `replace 4M terrain`이 `458.2(555.8/360.6) → 1093.2ms(1179.7/1006.7)`(`+635.0ms`), 할당 `161.3 → 161.7 MiB`로 크게 느려져 되돌렸다.** (동일 구간 중 `r10002`도 555.8ms로 장비 부하가 일부 섞였으나, 직후 `r10004`가 360.6ms로 복귀한 점과 할당 이득이 전혀 없는 점을 합쳐 기각했다.)

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `replaceBoxNow` → `BlockChangeTable.recordBatch` 섹션 일괄 기록(재검증) | 작업 트리(`rbatch2`, 되돌림) | 2026-12-25 | `work` 2×2 교대, Vanilla DISK, `rboxfix2`(d05c072a)와 비교 | `replace 4M` **1093.2 / 458.2ms(+635.0ms)**, 할당 161.7 / 161.3 MiB, 오답 0 | 기각(되돌림) | `rbatch2.vanilla.disk.10001/10003` 대 `rboxfix2.vanilla.disk.10002/10004` |

## 2026-12-24 `rboxfix2`: `BlockMask.singleBlockId`·`BatchQueuePumpController` 버그 수정으로 `replaceBox` 실제 활성화(채택)

**결론**. `p9701` JFR 프로파일에서 `replace 4M terrain`이 `rbox1`(`replaceBoxNow`) 빠른 경로를 타지 못하고 `SectionHaloExecutor.execute`(CPU 16.3%, 할당 23.7 MiB)로 빠지고 있음을 발견했다. 원인은 ① `BlockMask.singleBlockId()`가 `allowedBlocks.size() == 1`만 검사해 바닐라 별칭 2개(`{"minecraft:stone", "stone"}`)를 가진 모든 바닐라 블록에서 항상 `null`을 반환하던 버그, ② 잠복해 있던 `BatchQueuePumpController.coalesceAndRunBoxFill`이 `fromBlockId`를 확인하지 않고 무조건 `fillBoxBulk`를 호출하던 버그, ③ `BoxFillBatchOperation.sliceByChunkAndSections`가 `fromBlockId`를 버리던 버그였다. 세 곳을 모두 수정하고 회귀 단위 테스트 2건을 추가한 **`rboxfix2`는 2×2 교대 `work`(Vanilla DISK, `slwake1` 대비)에서 `replace 4M terrain`을 `642.7(661/625) → 361.2ms(361/361)`(`-281.5ms`, `-43.8%`, **1.78× 단축**), `sample` `598.1 → 316.5ms(-47.1%)`, 할당 `201.9 → 160.5 MiB(-41.4 MiB, -20.5%)`, 틱 `12 → 7`로 대폭 줄였다.** 전 작업 오답 0.

- **`replace 4M terrain` (`rboxfix2` / `slwake1`, 2×2 교대, 예열, Vanilla DISK)**:
  - `settled`: **361.2 / 642.7ms (-281.5ms, -43.8%)** (`361/361` vs `661/625`)
  - `sample`: **316.5 / 598.1ms (-281.6ms, -47.1%)**
  - 할당: **160.5 / 201.9 MiB (-41.4 MiB, -20.5%)**
  - 오답: **0 / 0** (`verifiedAll=True`)
- **부수 수정**: `rboxfix1` 첫 실행에서 `coalesceAndRunBoxFill` 버그가 즉시 드러나(`wrong=1,813,513`, `deepslate -> dirt`), `BoxFillFastPathTest`에 `blockMaskSingleBlockIdHandlesVanillaAliases`, `sliceByChunkAndSectionsPreservesFromBlockId`, `replaceBoxCoalescedRoutesToReplaceBoxBulkNotFillBoxBulk` 회귀 테스트를 추가해 재발을 막았다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `BlockMask.singleBlockId` 바닐라 별칭 지원 + `coalesceAndRunBoxFill`/`sliceByChunkAndSections` `fromBlockId` 보존 | 작업 트리(`rboxfix2`) | 2026-12-24 | `work` 2×2 교대, Vanilla DISK, `slwake1`(5e78e69d)과 비교 | `replace 4M terrain` **361.2 / 642.7ms(-43.8%)**, `sample` **316.5 / 598.1ms**, 할당 **-41.4 MiB**, 오답 0 | 채택 | `rboxfix2.vanilla.disk.9901/9903` 대 `slwake1.vanilla.disk.9902/9904`, JFR `profile.vanilla.disk.9701` |

## 2026-12-24 `rbatch1`: `replaceBoxNow` 섹션 단위 `changedBatch` 이력 기록 실험(기각·되돌림)

**결론**. `replaceBoxNow`가 칸마다 `synchronized BlockChangeTable.record`를 호출하는 비용을 줄이려 `changedBatch` 일괄 기록 경로를 추가했다. **2×2 교대 `work`(Vanilla DISK, `slwake1` 대비)에서 `replace 4M terrain`이 `626.0 → 612.2ms(-13.8ms, -2.2%)`, `sample`은 `581.6 → 588.4ms(+6.8ms)`, 할당 `202.3 → 202.7 MiB`로 오차 범위 안의 중립 결과여서 되돌렸다.** `replace 4M terrain`의 진짜 병목은 락 경합이 아니라 202 MiB 할당과 셀 단위 월드 스캔(`getBlockState`+`setBlockState`·높이맵·업데이트 마킹) 쪽에 있다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `replaceBoxNow` → `BlockChangeTable.recordBatch` 섹션 일괄 기록 | 작업 트리(`rbatch1`, 되돌림) | 2026-12-24 | `work` 2×2 교대, Vanilla DISK, `slwake1`(5e78e69d)과 비교 | `replace 4M` **612.2 / 626.0ms(-2.2%)**, `sample` **588.4 / 581.6ms**, 할당 202.7 / 202.3 MiB, 오답 0 | 기각(되돌림) | `rbatch1.vanilla.disk.9601/9603` 대 `slwake1.vanilla.disk.9602/9604` |

## 2026-12-24 `slwake1`: `StarlightChunkRelighter` 즉시 깨우기 및 유휴 1틱 대기 제거(채택)

**결론**. `StarlightChunkRelighter`에서 `activeJobs == 0`일 때 `now > state.lastWriteTick` 1틱(50ms) 고정 대기를 제거하고, `VanillaBulkRelighter`와 같은 `wakeIfIdle()`(`PlayerWorkQueue` 연결)과 `releaseInFlight()`(Moonrise `onAllDone`·ScalableLux `finally` 완료 시 대기 청크 재깨우기)를 추가했다. **`work` 2×2 교대(`skipblk1` 대비, DISK)에서 Moonrise **15/16 단축, 합계 3222.4 → 2878.1ms(-344.3ms, -10.7%)**, ScalableLux **11/16 단축, 합계 3913.4 → 3718.3ms(-195.1ms, -5.0%)**로 양쪽 모두 뚜렷하게 개선돼 채택했다.** 전 실행 오답 0.

- **Moonrise `work` 2×2 (`slwake1` / `skipblk1`, 예열)**:
  - 합계: **2878.1 / 3222.4ms (-344.3ms, -10.7%, 15/16 승)**
  - `undo set 32k #1`: **54.0 / 96.1ms (-42.1ms, -43.8%)** · 꼬리 **0.0 / 81.2ms**
  - `set 32k #3`: **55.2 / 93.5ms (-38.3ms, -41.0%)** · 꼬리 **25.1 / 82.6ms**
  - `undo set 32k #4`: **57.9 / 90.4ms (-32.5ms, -36.0%)** · 꼬리 **24.6 / 50.8ms**
  - `set 32k #2`: **68.6 / 94.7ms (-26.1ms, -27.5%)**
  - `paste 512k`: **232.6 / 258.5ms (-25.9ms, -10.0%)** · 꼬리 **83.9 / 102.7ms**
  - `sphere r48`: **243.5 / 255.5ms (-11.9ms, -4.7%)** · 꼬리 **148.2 / 179.5ms**
  - `replace 4M`: **966.9 / 1110.3ms (-143.5ms, -12.9%)**
- **ScalableLux `work` 2×2 (`slwake1` / `skipblk1`, 예열)**:
  - 합계: **3718.3 / 3913.4ms (-195.1ms, -5.0%, 11/16 승)**
  - `sphere r48`: **365.1 / 420.4ms (-55.3ms, -13.2%)** · 꼬리 **279.7 / 346.2ms**
  - `undo sphere r48`: **337.4 / 390.4ms (-53.0ms, -13.6%)** · 꼬리 **298.6 / 343.4ms**
  - `set 32k #1`: **88.1 / 142.4ms (-54.3ms, -38.2%)**
  - `set 32k #2`: **81.2 / 117.2ms (-36.0ms, -30.7%)**
  - `undo set 32k #3`: **98.8 / 121.0ms (-22.2ms, -18.3%)**

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `StarlightChunkRelighter` `wakeIfIdle` + `releaseInFlight` + 유휴 시 1틱 대기 제거 | 작업 트리(`slwake1`) | 2026-12-24 | `work` 2×2 교대, Moonrise·ScalableLux DISK, `skipblk1`(c1651ed5)과 비교 | M **15/16 단축, 합계 -344.3ms(-10.7%)**, S **11/16 단축, 합계 -195.1ms(-5.0%)**, 오답 0 | 채택 | `slwake1` `9511/9521/9513/9523` 대 `skipblk1` `9512/9522/9514/9524` |

## 2026-12-24 `skipblk1` 최종 60회(5×5 교대) 3개 묶음 매트릭스

**결론**. `rbox1` + `sdf1` + `light3` + `shell1` + `skipblk1`이 모두 들어간 `c1651ed5`(`skipblk1.jar`)로 `work`(`9211~9254`), `all`(`9311~9354`), `real`(`9411~9454`) 3개 묶음 60회 5×5 교대 측정(`BENCH_ROTATE=1`, 기본 `--discard-first`)을 완료했다. **BuildPali 3개 엔진은 45/45 전 실행 오답 0(`wrong=0`, `wrongContents=0`, `wrongOutside=0`)을 유지했고, FAWE는 `real` 5/5에서 `overlay 96x81x51` `wrong=410`으로 실패했다. Vanilla는 `work` **0.49×(11/16)**, `all` **0.75×(7/12)**, `real` **0.45×(16/18!)**로 Paper+FAWE를 크게 앞섰고, Moonrise도 `work` **0.84×(alloc 0.50×)**, `all` **0.87×(alloc 0.38×)**, `real` **0.72×(alloc 0.51×)**로 전 묶음에서 시간·메모리 모두 우위였다.**

| 묶음 | Vanilla 시간/할당 (승) | Moonrise 시간/할당 (승) | ScalableLux 시간/할당 (승) | 검증 실패 | 근거 |
|---|---|---|---|---|---|
| `work` (16개) | **0.49× / 0.73× (11/16)** | **0.84× / 0.50× (9/16)** | 1.05× / 1.07× (9/16) | V=0 M=0 S=0 FAWE=0 | `9211~9254` |
| `all` (12개) | **0.75× / 0.60× (7/12)** | **0.87× / 0.38× (7/12)** | 1.08× / 0.78× (6/12) | V=0 M=0 S=0 FAWE=0 | `9311~9354` |
| `real` (18개) | **0.45× / 0.85× (16/18)** | **0.72× / 0.51× (9/18)** | **0.94× / 1.05× (7/18)** | V=0 M=0 S=0 **FAWE=5** | `9411~9454` |

- **주요 `real` Vanilla 중앙값(`FAWE` 대비)**: `brush stroke 20x r4` **346.4 / 2070.7ms(0.17×)**, `undo brush` **63.6 / 690.6ms(0.09×)**, `replace water 295k` **80.9 / 616.2ms(0.13×)**, `replace far 12M unloaded` **1818.5 / 2844.4ms(0.64×)**, `undo replace far 12M` **940.7 / 4580.9ms(0.21×)**, `hollow cylinder r48 h40` **73.9 / 143.6ms(0.51×)**, `walls 128x64x128` **95.2 / 184.5ms(0.52×)**, `stack 4x 32k` **178.3 / 206.8ms(0.86×)**, `overlay 96x81x51` **104.6 / 110.7ms(0.95×, 오답 0 vs 410)**. 남은 열세는 `smooth x4`(1.48×)와 `undo stack 4x`(1.64×) 2개뿐이다.
- **주요 `work` Vanilla 중앙값(`FAWE` 대비)**: `replace 4M terrain` 908.5 / 414.4ms(2.19×), `undo replace 4M` **329.8 / 542.8ms(0.61×)**, `sphere r48` 272.2 / 226.8ms(1.20×), `undo sphere r48` 231.7 / 141.0ms(1.64×), `paste 512k` 276.4 / 188.2ms(1.47×), `undo paste 512k` 210.8 / 170.9ms(1.23×), `set 32k #1~#5` **0.16×~0.38×**, `undo set 32k #1~#5` **0.17×~0.42×**.
- **Moonrise 꼬리 원인 확인**: `work`에서 `sample`(본체 시간)은 `replace 4M`을 제외하면 FAWE보다 **1.4~3.2× 빠르지만**, `StarlightChunkRelighter`의 `now > state.lastWriteTick` 1틱 고정 대기와 `wakeIfIdle()`/`onAllDone` 재깨우기 부재로 50~165ms의 `tail`이 붙는다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `skipblk1`(`rbox1`+`sdf1`+`light3`+`shell1`+`skipblk1`) 최종 60회 매트릭스 | `c1651ed5` | 2026-12-24 | `work`·`all`·`real` 5×5 교대, V/M/S vs Paper+FAWE, DISK | V **0.49× / 0.75× / 0.45×(16/18)**, M **0.84× / 0.87× / 0.72×**(alloc **0.38~0.51×**), BP 45/45 오답 0 | 기준 갱신 | `9211~9254`, `9311~9354`, `9411~9454` |

## 2026-12-24 `skipblk1`: 5개 쓰기 경로에서 무광원 섹션 `blockLight.checkBlock` 생략(채택)

**결론**. `FabricBulkPlacementHelper`의 5개 경로(`replaceBoxNow`, `fillPartialMixedFast`, `fillPartialFallback`, `writeSectionRunFast`, `writeSectionRunFallback`)에서 `skipBlock = false`로 고정돼 있어 블록 광원이 전혀 없는 섹션에서도 매 칸 `blockLight.checkBlock`이 호출되던 것을 고쳤다(섹션당 1회 `sectionAndNeighborsBlockLightZero` 검사 + 기존 `lastLightDirty` 캐시에 `old/new luminance == 0` 병합). **2×2 교대 `real`(Vanilla DISK, `shell1` 대비)에서 `hollow cylinder r48 h40` 117.5 → 96.1ms(-21.4ms, -18.2%)·할당 **93.2 → 63.0 MiB(-30.2 MiB, -32.4%)**, `stack 4x 32k` 200.8 → 182.5ms(-18.3ms, -9.1%)·할당 **78.4 → 72.3 MiB(-6.1 MiB)**, `undo hollow cylinder` 76.5 → 70.4ms(-6.1ms), `undo smooth x4` 41.8 → 31.4ms(-10.3ms)로 줄었고 `sample` 시간도 5/8 작업에서 30~77% 단축됐다.** (`settled` 합계는 `overlay`·`smooth x4`의 조명 꼬리 위상 차이로 841.3 → 876.7ms였으나 `overlay` `sample`은 59.7 → 14.0ms로 크게 줄었다.) 전 작업 오답 0.

- **`skipblk1` / `shell1` 비교(2×2 교대, 예열, Vanilla DISK)**:
  - `hollow cylinder r48 h40`: **96.1 / 117.5ms (-21.4ms, -18.2%)** · `sample` **20.6 / 51.6ms** · 할당 **63.0 / 93.2 MiB (-30.2 MiB)**
  - `undo hollow cylinder r48 h40`: **70.4 / 76.5ms (-6.1ms, -8.0%)** · `sample` **17.5 / 49.7ms**
  - `overlay 96x81x51`: 100.4 / 59.7ms (+40.6ms, 꼬리 86.4 vs 0.0ms) · `sample` **14.0 / 59.7ms**
  - `undo overlay 96x81x51`: 51.5 / 41.8ms (+9.7ms) · `sample` **27.3 / 41.8ms** · 할당 **5.3 / 6.1 MiB**
  - `smooth x4 96x81x25`: 177.7 / 145.2ms (+32.5ms) · `sample` 22.8 / 13.3ms
  - `undo smooth x4 96x81x25`: **31.4 / 41.8ms (-10.3ms, -24.8%)** · `sample` **31.4 / 41.8ms**
  - `stack 4x 32k`: **182.5 / 200.8ms (-18.3ms, -9.1%)** · `sample` **90.3 / 129.9ms** · 할당 **72.3 / 78.4 MiB (-6.1 MiB)**
  - `undo stack 4x 32k`: 166.7 / 157.9ms (+8.8ms)

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 5개 쓰기 경로에서 무광원 섹션 `skipBlock` 전달(`blockLight.checkBlock` 생략) | 작업 트리(`skipblk1`) | 2026-12-24 | `real` 2×2 교대, Vanilla DISK, `shell1`(f0734a55)과 비교 | `hcyl` **-21.4ms / -30.2 MiB**, `stack 4x` **-18.3ms / -6.1 MiB**, `sample` 5/8 단축, `settled` 합계 876.7 / 841.3ms, 오답 0 | 채택 | `skipblk1.vanilla.disk.9101/9103` 대 `shell1.vanilla.disk.9102/9104` |

## 2026-12-24 `shell1`: `fillPartialUniform` 불투명→투명 상자 6면 셸 조명 검사(채택)

**결론**. `FabricBulkPlacementHelper.fillPartialUniform`에서 불투명(`opacity == 15`) 균일 상자를 투명(`opacity == 0`)으로 바꿀 때 `addSkyBox`(전체 3D 볼륨, 섹션당 최대 4,096칸) 대신 `addNonRoofSkyShell`(6개 면, 최대 1,352칸, -67%)을 쓰도록 바꿨다(`notRoof = true` 유지로 `SkyShadowPrezero` 오작동 방지). **2×2 교대 `all`(Vanilla DISK, `light3` 대비)에서 12/12 전 작업이 단축되고 합계 4217.3 → 3754.6ms(-462.7ms, -11.0%), `undo 4M unaligned` 444.2 → 381.8ms(-62.4ms, -14.0%, 빠른 기준 실행 `9002` 410ms 대비도 -28.2ms), `set 4M unaligned` 할당 228.6 → 151.3 MiB(-77.3 MiB), `undo 9.8M aligned` 할당 207.7 → 134.2 MiB(-73.5 MiB)로 줄어 채택했다.** (`9004`가 `9002`보다 다소 느려 평균 차이 일부에 장비 편차가 포함된다.) 전 작업 오답 0.

- **`shell1` / `light3` 비교(2×2 교대, 예열, Vanilla DISK)**:
  - `set 4M aligned`: **206.2 / 276.8ms (-70.7ms, -25.5%)** (`204/208` vs `200/353`)
  - `undo 4M aligned`: **144.2 / 177.0ms (-32.7ms, -18.5%)** (`143/146` vs `147/207`)
  - `set 4M, neighbour mask`: **260.8 / 301.9ms (-41.1ms, -13.6%)**
  - `undo 4M, neighbour mask`: **163.1 / 168.5ms (-5.4ms, -3.2%)**
  - `set 4M, watched`: **261.2 / 280.1ms (-18.9ms, -6.7%)**
  - `undo 4M, watched`: **200.8 / 223.0ms (-22.2ms, -10.0%)** · 할당 **25.0 / 47.8 MiB**
  - `set 4M mixed`: **468.8 / 497.5ms (-28.7ms, -5.8%)**
  - `undo 4M mixed`: **250.1 / 317.1ms (-67.0ms, -21.1%)**
  - `set 4M unaligned`: **435.7 / 492.4ms (-56.6ms, -11.5%)** · 할당 **151.3 / 228.6 MiB**
  - `undo 4M unaligned`: **381.8 / 444.2ms (-62.4ms, -14.0%)** (`389/374` vs `410/479`)
  - `set 9.8M aligned`: **484.5 / 528.2ms (-43.8ms, -8.3%)** (`492/477` vs `501/555`)
  - `undo 9.8M aligned`: **497.3 / 510.5ms (-13.2ms, -2.6%)** · 할당 **134.2 / 207.7 MiB**

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `fillPartialUniform` `addNonRoofSkyShell` (불투명→투명 6면 셸 검사) | 작업 트리(`shell1`) | 2026-12-24 | `all` 2×2 교대, Vanilla DISK, `light3`(4c6d2bfe)와 비교 | **12/12 단축**, 합계 **3754.6 / 4217.3ms(-11.0%)**, `undo 4M unaligned` **381.8 / 444.2ms(-14.0%)**, 오답 0 | 채택 | `shell1.vanilla.disk.9001/9003` 대 `light3.vanilla.disk.9002/9004` |

## 2026-12-24 `light3`: `VanillaBulkRelighter` drainBarrier 완료 시 재깨우기(채택)

**결론**. `light2`의 이중 조명 틱은 빼고, `drainBarrier` 완료 시 `inFlight`가 0이고 대기열(`opaqueZero`/`skyFifteen`/`deferred`)이 남았으면 서버 스레드에서 `onEndServerTick`만 다시 깨우도록 분리해 측정했다. **2×2 교대 `real`(Vanilla DISK, `sdf1` 대비)에서 합계 887.0 → 843.6ms(-43.4ms, -4.9%), `smooth x4 96x81x25` 199.9 → 159.6ms(-40.4ms, -20.2%), `undo smooth x4` 28.8 → 15.4ms(-13.4ms), `undo stack 4x` 171.4 → 153.0ms(-18.3ms, 꼬리 129.4 → 78.5ms)로 개선돼 채택했다.** `stack 4x`는 166.8 → 196.6ms(+29.8ms)였으나 전 작업 오답 0.

- **`light3` / `sdf1` 비교(2×2 교대, 예열, Vanilla DISK)**:
  - `hollow cylinder r48 h40`: 107.8 / 107.4ms (+0.4ms)
  - `undo hollow cylinder r48 h40`: **71.1 / 77.1ms (-6.0ms, -7.8%)**
  - `overlay 96x81x51`: **79.6 / 83.2ms (-3.6ms, -4.3%)**
  - `undo overlay 96x81x51`: 60.5 / 52.4ms (+8.1ms, `sdf1` 73/32로 편차 큼)
  - `smooth x4 96x81x25`: **159.6 / 199.9ms (-40.4ms, -20.2%)**
  - `undo smooth x4 96x81x25`: **15.4 / 28.8ms (-13.4ms, -46.6%)**
  - `stack 4x 32k`: 196.6 / 166.8ms (+29.8ms, +17.9%)
  - `undo stack 4x 32k`: **153.0 / 171.4ms (-18.3ms, -10.7%)** · 꼬리 **78.5 / 129.4ms**

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `VanillaBulkRelighter` drainBarrier 완료 시 유휴 대기열 재깨우기(이중 틱 없음) | 작업 트리(`light3`) | 2026-12-24 | `real` 2×2 교대, Vanilla DISK, `sdf1`(4bcd7f8c)과 비교 | 합계 **843.6 / 887.0ms(-4.9%)**, `smooth x4` **-40.4ms(-20.2%)**, `undo stack 4x` **-18.3ms**, 오답 0 | 채택 | `light3.vanilla.disk.8901/8903` 대 `sdf1.vanilla.disk.8902/8904` |

## 2026-12-24 `light2`: `VanillaBulkRelighter` drainBarrier 재깨우기 및 이중 tick 실험(기각·되돌림)

**결론**. `VanillaBulkRelighter`에서 drainBarrier 완료 시 `inFlight`가 0이 되고 대기열(`opaqueZero`/`skyFifteen`/`deferred`)이 남았으면 서버 스레드에서 `onEndServerTick`을 다시 호출하고, 직후 조명 틱을 한 번 더 돌렸다. **2×2 교대 `real`(Vanilla DISK, `sdf1` 대비)에서는 `overlay 96x81x51`(-76.0ms, -43.4%)·`undo hollow cylinder`(-38.9ms, -33.1%)·합계(-133.3ms, -10.7%)가 줄었으나, `undo overlay`(+42.8ms, 2/2 실행에서 꼬리 47~50ms 발생)와 `work` 1×1(`set 32k`·`undo set 32k` 다수에 40~65ms 꼬리 발생, 합계 2788.4 → 3082.2ms, +293.8ms, +10.5%)이 느려져 되돌렸다.** 작은 편집의 틱 꼬리를 키우는 부작용이 확인됐다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `VanillaBulkRelighter` drainBarrier 완료 시 재깨우기 + 유휴 시 이중 조명 틱 | 작업 트리(`light2`, 되돌림) | 2026-12-24 | `real` 2×2 교대·`work` 1×1, Vanilla DISK, `sdf1`(4bcd7f8c)과 비교 | `real` 합계 **1114.9 / 1248.1ms(-10.7%)** (`overlay` -76.0ms, `undo hcyl` -38.9ms, `undo overlay` **+42.8ms**), `work` 합계 **3082.2 / 2788.4ms(+10.5%)**, 오답 0 | 기각(되돌림) | `light2.vanilla.disk.8801/8803/8811` 대 `sdf1.vanilla.disk.8802/8804/8812` |

## 2026-12-24 `stack2`: `StackSelectionCommand` `readBox` 스냅샷 실험(기각·되돌림)

**결론**. 쓰기 경로와 이력 형식은 유지한 채 `StackSelectionCommand`의 읽기만 `readBox` + 1차원 배열로 바꿨다. **2×2 교대 `real`(`stack 4x`, Vanilla DISK, `sdf1` 대비)에서 `stack 4x 32k`가 214.5 → 322.0ms(+107.5ms), `undo stack 4x 32k`가 189.0 → 257.0ms(+68.0ms)로 모두 느려져 되돌렸다.**

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `StackSelectionCommand` `readBox` + 1차원 `snap` | 작업 트리(`stack2`, 되돌림) | 2026-12-24 | `real` `stack 4x` 2×2 교대, Vanilla DISK, `sdf1`(4bcd7f8c)과 비교 | `stack 4x` **322.0 / 214.5ms(+107.5ms)**, `undo` **257.0 / 189.0ms(+68.0ms)**, 오답 0 | 기각(되돌림) | `stack2.vanilla.disk.8701/8703` 대 `sdf1.vanilla.disk.8702/8704` |

## 2026-12-24 `sdf1`: `SdfShape.submitDirect` 직접 청크 열 배치(`sphere`·`hcyl` 단축)

**결론**. `WorldEditCommandsHelper.applyShape`가 둥근 도형(`sphere`, `hollow cylinder`, `cone`, `dome`, `ellipsoid`, `torus`, `circle`, `blob`)마다 수십만 개의 `BlockPos3i`·스트림·리스트·정렬 버퍼를 만들던 것을 건너뛰고 청크 열 단위 `BoxFillBatchOperation`/`PackedBatchOperation`으로 직행하는 `SdfShape.submitDirect`를 추가했다. **2×2 교대(`rbox1` 대비, Vanilla DISK)에서 `sphere r48 terrain`이 224.5 → 189.4ms(-35.1ms, -15.6%)·할당 112.3 → 81.9 MiB(-30.4 MiB, -27.1%), `undo sphere r48`이 202.1 → 167.6ms(-34.5ms, -17.1%), `hollow cylinder r48 h40`이 109.5 → 98.9ms(-10.6ms, -9.7%)·할당 16.9 → 13.6 MiB(-3.3 MiB, -19.5%)로 줄었다.** 전 작업 오답 0.

- **`sdf1` / `rbox1` 비교(2×2 교대, 예열, Vanilla DISK)**:
  - `sphere r48 terrain`: **189.4 / 224.5ms (-35.1ms, -15.6%)** · 할당 **81.9 / 112.3 MiB (-30.4 MiB, -27.1%)**
  - `undo sphere r48 terrain`: **167.6 / 202.1ms (-34.5ms, -17.1%)** · 할당 **38.0 / 39.0 MiB (-1.0 MiB)**
  - `hollow cylinder r48 h40`: **98.9 / 109.5ms (-10.6ms, -9.7%)** · `sample` **21.1 / 32.9ms (-35.9%)** · 할당 **13.6 / 16.9 MiB (-3.3 MiB, -19.5%)**
  - `undo hollow cylinder r48 h40`: 87.7 / 81.7ms (+6.0ms) · 할당 11.9 / 11.9 MiB

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `SdfShape.submitDirect` + `WorldEditCommandsHelper.applyShape` 직행 | 작업 트리(`sdf1`) | 2026-12-24 | `work`·`real hcyl` 2×2 교대, Vanilla DISK, `rbox1`(c6476503)과 비교 | `sphere r48` **-35.1ms / -30.4 MiB**, `undo sphere` **-34.5ms**, `hcyl` **-10.6ms / -3.3 MiB**, 오답 0 | 채택 | `sdf1.vanilla.disk.8601/8603/8611/8613` 대 `rbox1.vanilla.disk.8602/8604/8612/8614` |

## 2026-12-24 `rbox1`: 단일 패스 `replaceBox` (`replace 4M`·`replace far 12M` 단축)

**결론**. 마스크·영역 없는 단일 블록 치환(`replace <block> <block>`)이 `ChunkCopy` 프리페치·`colPos`/`colIds` 배열·`FabricMixedSectionBuilder`·`applyPreparedMixedSection` 3중 스캔을 모두 건너뛰고 섹션당 1회만 순회하는 `replaceBox`(`BlockMask.singleBlockId` → `AsyncEditSession.replaceBox` → `BulkBlockWriter.replaceBoxBulk` → `FabricBulkPlacementHelper.replaceBoxNow`)를 추가했다. **`work` 2×2 교대(`partmix3` 대비, Vanilla DISK)에서 `replace 4M terrain`이 1043.8 → 928.8ms(-115.0ms, -11.0%), `real`에서 `replace far 12M unloaded`가 2986.5 → 2244.0ms(-742.5ms, -24.9%), 할당 1346.6 → 1087.8 MiB(-258.8 MiB, -19.2%)로 크게 줄었다.** 전 작업 오답 0.

- **`rbox1` / `partmix3` 비교(예열, Vanilla DISK)**:
  - `replace 4M terrain` (2×2 교대): **928.8 / 1043.8ms (-115.0ms, -11.0%)** · `sample` **905.9 / 998.5ms** · 할당 202.8 / 203.4 MiB
  - `undo replace 4M terrain` (2×2 교대): 316.8 / 320.2ms (-3.4ms)
  - `replace far 12M unloaded` (1회): **2244.0 / 2986.5ms (-742.5ms, -24.9%)** · 할당 **1087.8 / 1346.6 MiB (-258.8 MiB)**
  - `undo replace far 12M unloaded` (1회): **1705.1 / 1750.8ms (-45.7ms)** · 할당 **1602.9 / 1688.9 MiB (-86.0 MiB)**
  - `replace water 295k` (1회): 126.5 / 94.3ms (+32.3ms, `sample` **20.4 / 43.5ms**) · `undo` 90.8 / 59.6ms (할당 **9.6 / 68.5 MiB**)

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 단일 패스 `replaceBox` (`replaceBoxNow`) | 작업 트리(`rbox1`) | 2026-12-24 | `work` 2×2 교대·`real` 치환 1회, Vanilla DISK, `partmix3`(dd081a8d)과 비교 | `replace 4M` **-115.0ms(-11.0%)**, `replace far 12M` **-742.5ms(-24.9%) / -258.8 MiB**, 오답 0 | 채택 | `rbox1.vanilla.disk.8501/8503/8511` 대 `partmix3.vanilla.disk.8502/8504/8512` |

## 2026-12-24 `yzx1`: `WorldAccess.readBoxYzx` 실험(기각·되돌림)

**결론**. `SectionHaloExecutor`가 `readBox`(x-y-z 순서)를 y-z-x로 읽던 전치를 없애려 `WorldAccess.readBoxYzx`를 추가했다. **2×2 교대 `work`(Vanilla DISK, `partmix3` 대비)에서 합계 2747 → 3013ms(+267ms), `replace 4M terrain` 943.3 → 1011.0ms(+67.7ms, 할당 203.2 vs 203.3 MiB)로 이득이 없어 되돌렸다.** (측정 중 `r8401~8403`은 장비 부하가 높았고 `r8404`에서 630ms로 복귀했다.) `replace 4M terrain`의 병목은 읽기 순서가 아니라 3중 섹션 스캔(`SectionHaloExecutor` → `buildPartialSection` → `applyPreparedMixedSection`)과 `203 MiB` 할당 구조에 있다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `WorldAccess.readBoxYzx` (`FabricWorldAccess`·`SectionHaloReader`·`SectionHaloExecutor`) | 작업 트리(`yzx1`, 되돌림) | 2026-12-24 | `work` 2×2 교대, Vanilla DISK, `partmix3`(dd081a8d)과 비교 | 합계 **3013 / 2747ms(+267ms)**, `replace 4M` **1011.0 / 943.3ms**, 할당 203.2 / 203.3 MiB, 오답 0 | 기각(되돌림) | `yzx1.vanilla.disk.8401/8403` 대 `partmix3.vanilla.disk.8402/8404` |

## 2026-12-23 `partmix3` 60실행 5×5 교대 확정 매트릭스 (`work`·`all`·`real`, 예열 기본)

**결론**. `partmix3`(dd081a8d)에서 4엔진(Vanilla·Moonrise·ScalableLux·Paper+FAWE) × 3묶음 × 5회 라운드 회전 교대(총 60실행, 기본 `--discard-first` 예열, `unloaded` 쌍 제외, 6시간 41분)를 완료했다. **BuildPali 3엔진 모두(Vanilla·Moonrise·ScalableLux) 세 묶음 전체 기하평균 시간에서 Paper+FAWE보다 빨라졌고, BuildPali 45/45 실행 모두 오답 0이다**(FAWE는 `real` 5/5 실행 모두 `overlay 96x81x51` 오답 410칸).

- **5×5 중앙값 기하평균(BuildPali / Paper+FAWE, 시간 / 할당 / 승수)**:
  - `work` (16작업): Vanilla **0.61 / 0.71배 (12/16)**, Moonrise **0.82 / 0.48배 (11/16)**, ScalableLux **0.94** / 1.02배 (9/16)
  - `all` (12작업): Vanilla **0.68 / 0.67배 (10/12)**, Moonrise **0.75 / 0.38배 (10/12)**, ScalableLux **0.95 / 0.83배 (8/12)**
  - `real` (18작업): Vanilla **0.52 / 0.72배 (13/18)**, Moonrise **0.89 / 0.46배 (7/18)**, ScalableLux **0.92 / 1.00배 (7/18)**
- **`water1` 5×5 대비 변화(시간 GM)**:
  - `work`: V `0.98 → 0.61배`, M `0.98 → 0.82배`, S `1.10 → 0.94배`
  - `all`: V `0.68 → 0.68배`, M `0.64 → 0.75배`, S `1.42 → 0.95배`
  - `real`: V `0.79 → 0.52배`, M `0.92 → 0.89배`, S `1.61 → 0.92배`
- **Vanilla에서 아직 FAWE보다 느린 개별 작업(5회 중앙값, V / F ms)**:
  - `work`: `replace 4M terrain` 911.9 / 413.3(2.21배), `undo sphere r48` 247.6 / 142.3(1.74배), `sphere r48` 315.5 / 214.3(1.47배), `paste 512k` 273.0 / 218.4(1.25배)
  - `all`: `undo 4M unaligned` 433.9 / 394.9(1.10배), `set 9.8M aligned` 480.7 / 449.0(1.07배)
  - `real`: `smooth x4` 254.4 / 172.0(1.48배), `undo stack 4x` 129.7 / 95.2(1.36배), `replace far 12M unloaded` 1955.1 / 1593.3(1.23배), `hollow cylinder` 129.5 / 108.2(1.20배), `stack 4x` 218.2 / 192.9(1.13배)
- **Vanilla 대표 우위 항목(5회 중앙값, V / F ms)**: `brush stroke 20x r4` **360.1 / 2047.7(0.18배)** · `undo` **42.9 / 919.9(0.05배)**, `replace water 295k` **64.5 / 324.2(0.20배)** · `undo` **34.3 / 210.5(0.16배)**, `set 32k terrain #1~#5` **29.4~60.9 / 99.0~195.6(0.19~0.56배)**, `undo 4M aligned` **143.6 / 432.2(0.33배)**, `overlay 96x81x51` **87.8 / 171.9(0.51배, FAWE 오답 410)**, `undo replace far 12M` **1593.6 / 2849.2(0.56배)**, `set over contents 295k` **1014.3 / 1367.3(0.74배)** · `undo` **1180.3 / 1339.6(0.88배)**, `set 4M unaligned` **437.8 / 554.2(0.79배)**.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `partmix3` 60실행 5×5 교대(라운드 회전, 기본 `--discard-first` 예열) | dd081a8d | 2026-12-23~24 (6h41m) | `work`·`all`·`real`, 4엔진 DISK | **전 엔진 전 묶음 GM 시간 승**: V **0.61/0.68/0.52배**(35/46승), M **0.82/0.75/0.89배**(할당 0.38~0.48배), S **0.94/0.95/0.92배**, BP 45/45 오답 0(FAWE `real` 5/5 오답 410) | 확정 | `partmix3.{vanilla,moonrise,scalablelux,paper}.disk.{8111-8154,8211-8254,8311-8354}` |

## 2026-12-23 `partmix3` 전체 4엔진 예열 매트릭스 (`work`·`all`·`real`, 12실행)

**결론**. `FabricMixedSectionBuilder.buildPartialSection`을 다시 켜되, 비균일 부분 섹션의 이력을 `sectionChangedMixed` 대신 바뀐 셀의 `changes.changed`로 남기고 `SectionDelta`로 전송하도록 수정했다(`partmix3`). **`undo replace 4M terrain`의 전송량 회귀(1318.0 KiB / 297패킷 → 864.6 KiB / 104패킷)가 완전히 사라졌다.** 같은 시간대 4엔진(Vanilla·Moonrise·ScalableLux·Paper+FAWE) × 3묶음 예열(`--discard-first` 기본) 대조에서 **BuildPali 3엔진 9/9(138개 측정) 모두 오답 0**(FAWE `overlay 96x81x51` 오답 410), 기하평균이 **Vanilla `work` 0.60배 / `all` 0.63배 / `real` 0.49배**, **Moonrise 1.02 / 0.67 / 0.78배(할당 0.38~0.45배)**, **ScalableLux 1.21 / 0.81 / 0.96배**였다.

- **기하평균(BuildPali / Paper+FAWE, 시간 / 할당)**:
  - `work` (16작업): Vanilla **0.60 / 0.65배**, Moonrise 1.02 / **0.45배**, ScalableLux 1.21 / **0.93배**
  - `all` (12작업): Vanilla **0.63 / 0.70배**, Moonrise **0.67 / 0.38배**, ScalableLux **0.81 / 0.77배**
  - `real` (18작업): Vanilla **0.49** / 1.17배, Moonrise **0.78 / 0.39배**, ScalableLux **0.96** / 1.09배
- **Vanilla 주요 개별 수치(V / F ms)**:
  - `work`: `replace 4M` 560 / 324(1.73배) · `undo` **244 / 424(0.58배)** · `sphere r48` 195 / 136(1.43배) · `paste 512k` 192 / 162(1.18배) · `set 32k #1~#5` **21~47 / 71~190(0.11~0.61배)**
  - `all`: `set 4M aligned` **206 / 291(0.71배)** · `undo` **146 / 386(0.38배)** · `set 4M unaligned` 448 / 332(1.35배) · `undo` **440 / 750(0.59배)** · `set 9.8M` **489 / 555(0.88배)** · `undo` **508 / 722(0.70배)**
  - `real`: `set over contents` **1026 / 1542(0.67배)** · `undo` **1126 / 1150(0.98배)** · `replace water` **57 / 312(0.18배)** · `hollow cylinder` **55 / 88(0.62배)** · `overlay` **91 / 182(0.50배, FAWE 오답 410)** · `smooth x4` 189 / 111(1.71배) · `undo smooth` **14 / 101(0.14배)** · `stack 4x` **146 / 222(0.66배)** · `brush stroke` **343 / 2033(0.17배)** · `undo` **37 / 1009(0.04배)**
- **주의**: 각 조합 1회(예열) 측정이라 개별 작업 단정에는 5×5 교대 실행이 필요하다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `partmix3` (비균일 부분 섹션 `changes.changed` + `SectionDelta`) | 작업 트리(`partmix3`) | 2026-12-23 | 예열 `work`·`all`·`real` 4엔진 12실행 DISK | GM 시간 **V 0.60/0.63/0.49배**, **M 1.02/0.67/0.78배**, **S 1.21/0.81/0.96배**, BP 138/138 오답 0(FAWE `overlay` 오답 410) | 채택 | `partmix3.{vanilla,moonrise,scalablelux,paper}.disk.{8001-8004,8011-8014,8021-8024}` |

## 2026-12-23 `partmix2`: 부분 섹션 `SectionDelta` + `addSkyShell` 실험(기각·되돌림)

**결론**. ① `partmix1`의 회귀를 없애려 부분 섹션에 `markSectionForUpdate` 대신 셀별 `SectionDelta`를 쓰고, ② `fillPartialUniform`의 `skyOnly` 경로에 `addSkyShell`을 적용했다. **예열 `work`·`all` 대조(`wakehalo1` 대비, Vanilla DISK)에서 `work` 1966 / 1841ms(+125ms), `all` 3626 / 3574ms(+52ms)로 모두 느려져 되돌렸다.** `paste 512k terrain`(-18.4ms, `undo` -13.1ms)은 빨라졌지만, `undo replace 4M terrain`은 `markSectionForUpdate`를 빼도 여전히 **1318.0 KiB / 297패킷(대조군 863.2 KiB / 101패킷)**으로 369.4 / 215.8ms(+153.6ms) 느렸고, `undo 4M unaligned`도 412.5 / 375.5ms(+37.0ms)로 이득이 없었다. 즉 `undo replace 4M` 회귀 원인은 `markSectionForUpdate`가 아니라 `applyPreparedMixedSection`의 이력 기록(`sectionChangedMixed`) 쪽이다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `partmix2` (부분 섹션 `SectionDelta` + `fillPartialUniform` `addSkyShell`) | 작업 트리(`partmix2`, 되돌림) | 2026-12-23 | 예열 `work`·`all`, Vanilla DISK, `wakehalo1`(f082465f)과 비교 | `work` **1966 / 1841ms(+125ms)**, `all` **3626 / 3574ms(+52ms)**, `undo replace 4M` **369.4 / 215.8ms(1318 KiB)**, `paste 512k` -18.4ms, 오답 0 | 기각(되돌림) | `partmix2.vanilla.disk.7801/7811` 대 `wakehalo1.vanilla.disk.7802/7812` |

## 2026-12-23 `partmix1`: 부분 섹션 서버 스레드 밖 병합 실험(기각·되돌림)

**결론**. `FabricMixedSectionBuilder.buildPartialSection`으로 `runLen >= 512` 부분 섹션도 캐시 스냅샷과 합쳐 서버 스레드 밖에서 새 `PalettedContainer`를 만들고 `applyPreparedMixedSection`으로 바꿔 끼우는 실험을 했다. **2×2 교대 `work`(Vanilla DISK, `wakehalo1` 대비)에서 합계가 1905 → 2012ms(+107ms)로 느려져 되돌렸다.** `paste 512k terrain`(-27.2ms, `undo` -29.6ms)와 `sphere r48` `sample`(-28.0ms)은 빨라졌지만, `applyPreparedMixedSection`이 `replace 4M terrain`의 부분 섹션마다 전체 섹션 갱신(`markSectionForUpdate`)을 찍어 **`undo replace 4M terrain` 패킷이 101 → 302개(851 → 1334 KiB)로 늘고 207.2 → 372.1ms(+164.8ms)로 크게 느려졌다.** `replace 4M terrain` 자체도 577.9 → 601.5ms(+23.6ms, 이중 스캔)였다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `FabricMixedSectionBuilder.buildPartialSection` (`runLen >= 512`) | 작업 트리(`partmix1`, 되돌림) | 2026-12-23 | `work` 2×2 교대, Vanilla DISK, `wakehalo1`(f082465f)과 비교 | 합계 **2012 / 1905ms(+107ms)**, `paste 512k` **-27.2ms**, `undo replace 4M` **372.1 / 207.2ms(+164.8ms, 패킷 302 대 101)**, 오답 0 | 기각(되돌림) | `partmix1.vanilla.disk.7701/7703` 대 `wakehalo1.vanilla.disk.7702/7704` |

## 2026-12-23 `wakehalo1`: `VanillaBulkRelighter.wakeIfIdle()` + `SectionHaloReader.readBox` 섹션 단위 읽기

**결론**. ① 작업 큐가 유휴(`serverActiveJobs == 0`)가 되는 즉시 다음 `END_SERVER_TICK`(최대 50ms)을 기다리지 않고 조명 플러시를 시작하는 `VanillaBulkRelighter.wakeIfIdle()`을 추가해 `PlayerWorkQueue` 완료 경로에서 호출했다. ② `SectionHaloReader.readBox`가 경계 캐시가 비어 있을 때 `underlying.readBox`로 위임하고, `SectionHaloExecutor`가 `needCurrent && totalRadius == 0 && region == null`인 섹션을 `secBuf` 한 번으로 읽게 바꿨다. **예열 3묶음 대조(`partial1` 대비, Vanilla DISK)에서 `work` 합계 -682ms(-27.1%), `all` -218ms(-5.5%), `real` -1779ms(-22.4%)가 줄었고 전 작업 오답 0이다.**

- **`wakehalo1` / `partial1` 주요 절감(예열, Vanilla DISK)**:
  - `replace 4M terrain`: **498.5 / 589.1ms (-90.6ms)** · `undo`: **194.8 / 230.7ms (-35.8ms)**
  - `paste 512k terrain`: **198.6 / 245.9ms (-47.3ms)** · `undo`: **109.0 / 156.3ms (-47.4ms)**
  - `sphere r48 terrain`: **221.4 / 250.8ms (-29.3ms)**
  - `overlay 96x81x51`: **56.5 / 117.6ms (-61.1ms, -52%)** · `undo`: **26.8 / 100.1ms (-73.3ms)**
  - `smooth x4 96x81x25`: **200.9 / 264.7ms (-63.8ms, -24%)** · `undo`: **26.5 / 99.1ms (-72.6ms)**
  - `stack 4x 32k`: **160.3 / 218.3ms (-58.0ms, -27%)** · `undo`: **128.3 / 144.2ms (-15.9ms)**
  - `undo hollow cylinder r48 h40`: **51.7 / 117.4ms (-65.7ms)**
  - `undo walls 128x64x128`: **56.7 / 123.4ms (-66.7ms)**
  - `brush stroke 20x r4`: **350.6 / 2025.1ms (-1674.5ms, -82.7%)** · `undo`: **46.2 / 109.0ms (-62.8ms)**
  - `set 4M unaligned`: **431.6 / 455.4ms (-23.8ms)** · `undo`: **419.4 / 453.4ms (-34.0ms)**
  - `set 9.8M aligned`: **474.8 / 501.2ms (-26.4ms)**
  - `set 32k terrain #1~#5` 및 `undo`: 10건 모두 **11~63ms**(-23~-85ms)
- **주의**: 단일 교대 실행에서 `replace far 12M unloaded`(+243ms), `undo set over contents`(+126ms), `set 4M mixed`(+90ms), `walls`(+88ms)는 `sampleMs` 변동으로 일시 증가했다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `VanillaBulkRelighter.wakeIfIdle()` + `SectionHaloReader.readBox` + `SectionHaloExecutor` `secBuf` | 작업 트리(`wakehalo1`) | 2026-12-23 | 예열 `work`·`all`·`real`, Vanilla DISK, `partial1`(e595b8bd)과 비교 | `work` **1831/2512ms(-27.1%)**, `all` **3741/3959ms(-5.5%)**, `real` **6176/7955ms(-22.4%)**, 전 작업 오답 0 | 채택 | `wakehalo1.vanilla.disk.7501/7511/7521` 대 `partial1.vanilla.disk.7502/7512/7522` |

## 2026-12-23 `beopt1`(BE 무복사·상태 재사용) + `partial1`(부분 박스 단일 쓰기) 예열 3묶음 대조

**결론**. ① `LegacyNbtFixer.fixBlockEntity`가 현재 버전이며 `"id"`가 있는 NBT의 깊은 복사를 생략하고 `restoreSectionNow`의 `deferredBe`가 이미 해석한 블록 상태를 재사용하도록 바꿨다(`beopt1`). 2×2 교차 `set over contents 295k`에서 `undo`가 **1208.0 → 1169.9ms(-38.1ms, -3.2%)**, 할당 **744.5 → 676.7 MiB(-67.9 MiB, -9.1%)**로 줄었다. ② `StackSelectionCommand`의 `readBox`+`submitPreDecidedBatches` 배치 직행(`stack1`)은 2×2 교차에서 `stack 4x 32k`가 **+21.4ms 느려지고 이력도 +5.8KB 늘어 되돌렸다.** ③ `fillPartialMixedFast`의 이중 팔레트 컨테이너 접근(`getBlockState`+`setBlockState`)을 단일 `setBlockState`로 합치고 `byte[256]` 스크래치 버퍼를 재사용했다(`partial1`). ④ 기본 `--discard-first` 예열 기준 `partial1` 대 Paper+FAWE(각 1회, 3묶음 전체)에서 **BuildPali 46/46 오답 0**(FAWE는 `overlay` 오답 410), 기하평균이 **`work` 시간 0.79배 / 할당 0.75배**, **`all` 0.93배 / 0.66배**, **`real` 0.73배 / 0.92배**로 내려왔다.

- **예열로 FAWE를 역전한 주요 항목(`partial1` / FAWE)**:
  - `paste 512k terrain`: **238.7 / 251.5ms (0.95배)** · `undo`: **151.4 / 233.9ms (0.65배)**
  - `undo set over contents 295k`: **1191.3 / 1291.1ms (0.92배)** · `set`: **933.0 / 1694.8ms (0.55배)**
  - `undo sphere r48 terrain`: **225.9 / 254.2ms (0.89배)**
  - `hollow cylinder r48 h40`: **94.5 / 202.9ms (0.47배)**
  - `stack 4x 32k`: **218.9 / 215.9ms (1.01배)**
- **아직 느린 주요 항목(예열 기준)**:
  - `set 4M unaligned`: 469.8 / 219.9ms (**2.14배**) · `undo`: 420.6 / 330.4ms (1.27배)
  - `replace 4M terrain`: 548.5 / 298.6ms (**1.84배**) · `undo`: 200.2 / 418.4ms (**0.48배**)
  - `overlay 96x81x51`: 128.0 / 76.2ms (1.68배, FAWE 오답 410)
  - `smooth x4 96x81x25`: 270.5 / 207.1ms (1.31배, 할당 2.04배)
  - `undo stack 4x 32k`: 144.2 / 120.8ms (1.19배, 할당 3.07배)
  - `set 4M aligned`: 261.2 / 221.9ms (1.18배, 할당 2.45배) · `set 4M mixed`: 412.0 / 367.9ms (1.12배) · `set 9.8M aligned`: 464.9 / 419.3ms (1.11배)
  - `sphere r48 terrain`: 224.4 / 208.5ms (1.08배, 할당 3.42배)

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `fillPartialMixedFast` 단일 `setBlockState` + `partialColMaxLyScratch` | 작업 트리(`partial1`) | 2026-12-23 | 기본 `--discard-first` 예열 `work`·`all`·`real`, Vanilla 대 Paper+FAWE DISK | 기하평균 `work` **0.79/0.75배**, `all` **0.93/0.66배**, `real` **0.73/0.92배**, BuildPali 46/46 오답 0(FAWE `overlay` 오답 410) | 채택 | `partial1.vanilla.disk.7401/7411/7421` 대 `partial1.paper.disk.7402/7412/7422` |
| `StackSelectionCommand` `readBox`+`submitPreDecidedBatches` | 작업 트리(`stack1`, 되돌림) | 2026-12-23 | `stack 4x` 2×2 교대, Vanilla DISK, `beopt1`과 비교 | `stack 4x 32k` **216.9 / 195.4ms(+21.4ms)**, 이력 44,712 대 38,910B, `undo` 172.7 / 177.6ms(-4.9ms) | 기각(되돌림) | `stack1.vanilla.disk.7301/7303` 대 `beopt1.vanilla.disk.7302/7304` |
| `LegacyNbtFixer.fixBlockEntity` 무복사 + `restoreSectionNow` `deferredBe` 상태 재사용 | 작업 트리(`beopt1`) | 2026-12-23 | `set over contents 295k` 2×2 교대, Vanilla DISK, `light1`과 비교 | `undo` **1169.9 / 1208.0ms(-38.1ms)**, 할당 **676.7 / 744.5 MiB(-67.9 MiB, -9.1%)**, 오답 0 | 채택 | `beopt1.vanilla.disk.7201/7203` 대 `light1.vanilla.disk.7202/7204` |

## 2026-12-23 `light1` 예열 `real` 검증(Vanilla 대 Paper+FAWE)

**결론**. `BENCH_DISCARD=1 BENCH_REPS=2`로 `light1`(d1552f45)과 Paper+FAWE를 `real` 묶음에서 비교했다. 하네스의 `BENCH_DISCARD=1`은 첫 쌍(`set over contents`)만 버리므로 1회차(`r1`)는 나머지 작업이 차가운 상태이고, **2회차(`r2`)가 18개 작업 모두 예열된 상태다.** 예열되자 `smooth x4 96x81x25`가 431.1ms → **254.4ms(-41.0%)**로 떨어져 FAWE(182.2ms) 대비 **1.40배**까지 좁혀졌다. `replace water 295k` **0.44배**(할당 **0.14배**), `brush stroke 20x r4` **0.34배**(되돌리기 **0.09배**), `walls` **0.50배**, `set over contents 295k` **0.64배**로 크게 앞섰고, BuildPali는 전 작업 오답 0, FAWE는 `overlay 96x81x51`에서 두 회차 모두 오답 410칸이 나왔다.

- **주의**: `replace far 12M unloaded`는 `r2` 시점에 청크가 이미 불러와진 상태라 `r1`(1877.1 대 1837.9ms)과 조건이 다르다. `undo smooth x4`의 `r2` 할당 83.2 MiB는 JVM 배경 할당 튐으로 보인다(`r1`은 2.7 MiB).
- **`r2` 주요 수치 (BuildPali Vanilla DISK / Paper+FAWE DISK)**:
  - `set over contents 295k`: **995.6 / 1551.0ms (0.64배)** · `undo`: 1268.6 / 927.2ms (1.37배, 할당 1.45배)
  - `replace water 295k`: **108.5 / 246.9ms (0.44배)**, 할당 **8.2 / 57.1 MiB (0.14배)** · `undo`: **84.3 / 156.5ms (0.54배)**
  - `replace far 12M unloaded`: **992.1 / 1258.1ms (0.79배)** · `undo`: **903.8 / 2678.7ms (0.34배)**
  - `walls 128x64x128`: **106.2 / 210.6ms (0.50배)**, 할당 **108.0 / 398.1 MiB (0.27배)** · `undo`: 117.9 / 94.8ms (1.24배)
  - `hollow cylinder r48 h40`: 127.2 / 84.1ms (1.51배) · `undo`: 115.5 / 72.1ms (1.60배)
  - `overlay 96x81x51`: **112.1 / 117.1ms (0.96배, FAWE 오답 410)** · `undo`: 86.7 / 83.9ms (1.03배)
  - `smooth x4 96x81x25`: **254.4 / 182.2ms (1.40배)** (`r1`: 431.1 / 129.5ms) · `undo`: **78.5 / 96.3ms (0.82배)**
  - `stack 4x 32k`: 200.9 / 143.3ms (1.40배) · `undo`: 181.2 / 102.0ms (1.78배)
  - `brush stroke 20x r4`: **700.8 / 2050.8ms (0.34배)**, 할당 **55.1 / 147.9 MiB (0.37배)** · `undo`: **93.7 / 1041.5ms (0.09배)**, 할당 **3.6 / 54.4 MiB (0.07배)**
- **미측정**. Moonrise·ScalableLux 예열 `real` 재측정, `light1` 4엔진 5×5.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `light1` 예열 `real` 대조(`BENCH_DISCARD=1 BENCH_REPS=2`) | d1552f45 | 2026-12-23 | `real` 18작업, Vanilla DISK 대 Paper+FAWE DISK | `r2` 기준 `smooth x4` **254.4 / 182.2ms(1.40배)**, `replace water` **0.44배**, `brush stroke` **0.34배**(undo **0.09배**), BuildPali 오답 0, FAWE `overlay` 오답 410 | 기록 | `light1.vanilla.disk.7001`, `light1.paper.disk.7002` |

## 2026-12-23 `VanillaBulkRelighter` `drainBarrier` 즉시 `serverLight.tick()` 깨우기(`light1`)

**결론**. `VanillaBulkRelighter.flush()`의 `whenComplete` 콜백에서 `drainBarrier`를 등록한 직후 `srv.execute(serverLight::tick)`을 호출해, 다음 50ms 틱 끝까지 기다리지 않고 조명 검사를 즉시 비우도록 했다. **2×2 교차 `work`(4반복 중앙값) 합계가 3663.3ms → 3430.8ms(-232.5ms, -6.3%)로 줄고 `paste 512k` -98.0ms(-22.2%), `undo paste 512k` -95.1ms(-32.0%) 단축됐다.** `real`에서도 `stack 4x 32k` -35.5ms, `undo stack 4x 32k` -35.8ms, `walls` -30.0ms/-23.2ms, `hollow cylinder` -21.1ms/-5.3ms 등 폭넓게 개선됐다. 모든 작업 `wrong=0`, `wrongContents=0`, `wrongOutside=0`.

- **`light1` / `smooth5` 비교(`work` 2×2=4반복 중앙값, Vanilla DISK)**:
  - 합계: **3430.8ms** (3663.3, **-232.5ms / -6.3%**)
  - `paste 512k terrain`: **343.7ms** (441.7, **-98.0ms / -22.2%**)
  - `undo paste 512k terrain`: **201.8ms** (296.9, **-95.1ms / -32.0%**)
  - `replace 4M terrain`: **752.7ms** (829.9, **-77.1ms / -9.3%**)
  - `sphere r48 terrain`: 480.0ms (451.5) · `undo sphere`: 347.4ms (337.3)
- **`light1` / `smooth5` 비교(`real` 각 1반복, Vanilla DISK)**:
  - `stack 4x 32k`: **381.6ms** (417.1, -35.5ms) · `undo stack 4x 32k`: **240.2ms** (276.0, **-35.8ms**)
  - `walls 128x64x128`: **203.6ms** (233.5, -30.0ms) · `undo walls`: **99.7ms** (122.9, -23.2ms)
  - `hollow cylinder r48 h40`: **243.8ms** (264.8, -21.1ms) · `undo`: **94.2ms** (99.5, -5.3ms)
- **미측정**. `light1` 기준 4엔진(`all` 포함) 5×5 재측정.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `VanillaBulkRelighter` `drainBarrier` 직후 `srv.execute(serverLight::tick)` | 작업 트리 | 2026-12-23 11:58~12:41 | `work`(2×2=4반복)·`real`(1반복), Vanilla DISK, `smooth5`(7454831c)와 비교 | `work` 합계 **3430.8ms**(3663.3, **-6.3%**), `paste 512k` **-98.0ms**, `undo paste` **-95.1ms**, `undo stack` **-35.8ms**, 모두 wrong 0 | 채택 | `light1.vanilla.disk.6801/6803`(work), `6811`(real) 대 `smooth5.vanilla.disk.6802/6804`, `6812` |

## 2026-12-23 `WorldAccess.readBox` 섹션 단위 일괄 읽기 + `fixLoneNear` 표면 필터(`smooth5`)

**결론**. `Grid.read`가 275,094회 개별 조회하던 것을 청크·섹션 단위로 한 번씩만 `ChunkCopy`·팔레트 컨테이너를 찾는 `WorldAccess.readBox` / `TerrainCells.readBox`(`FabricWorldAccess.readBox`)로 바꾸고, `SurfaceSmoothing.fixLoneNear`가 `|phi| <= maxPhi` 표면 근처 칸만 검사하도록 줄였다. **2회 교차 `real` A/B(Vanilla DISK)에서 `smooth x4 96x81x25`가 607.8ms → 554.5ms(-53.3ms, -8.8%), 할당 40.2 → 39.3 MiB로 줄었다.** 모든 작업 `wrong=0`, `wrongContents=0`, `wrongOutside=0`.

- **`smooth5` / `smooth4` 비교(Vanilla DISK, `real`, 2회 교차)**:
  - `smooth x4 96x81x25`: **486 / 623ms** (평균 **554.5ms**, **39.3 MiB**) 대 `smooth4` 483 / 733ms (평균 607.8ms, 40.2 MiB) — **-53.3ms (-8.8%)**
  - `replace far 12M unloaded`: **1995ms** (2465, -469.7ms)
  - `set over contents 295k`: **1558ms** (1635, -76.9ms)
- **미측정**. `smooth5` 기준 Moonrise·ScalableLux·FAWE 동일 시간대 비교.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `WorldAccess.readBox` / `TerrainCells.readBox` 섹션 단위 읽기 + `fixLoneNear` 표면 필터 | 작업 트리 | 2026-12-23 11:28~11:52 | `real` 묶음, Vanilla DISK, `smooth4`(d17a38ee)와 2회 교차 | `smooth x4` **554.5ms**(607.8, **-8.8%**), 할당 **39.3 MiB**(40.2), 모두 wrong 0 | 채택 | `smooth5.vanilla.disk.6701/6703` 대 `smooth4.vanilla.disk.6702/6704` |

## 2026-12-23 `SurfaceSmoothing` 변경 상자 국소 `phi`/`normals` 갱신 + `TerrainCells` 좌표 오버로드(`smooth4`)

**결론**. 인게임 계측(`profsmooth.vanilla.disk.6501`)에서 `smooth x4 96x81x25`의 534.5ms 중 `signedDistance`+`blurredNormals`가 280.7ms(53%, 변경은 11칸뿐인데 275,094칸 전체를 2회 계산), `Grid.read`가 142.2ms(27%)임을 확인했다. `TerrainCells.get/inBounds(int x, int y, int z)`로 `getBlockSnapshot(x, y, z)`를 직접 호출해 275k회 `BlockPos3i` 할당·`flush()`를 없애고, `volume()`에서 바뀐 칸 주변의 여유 반경 상자(`padCopy=6`, `padAll=12`)에서만 `signedDistance`·`blurredNormals`를 재계산해 수학적으로 동일하게 갱신했다. **2회 교차 `real` A/B(Vanilla DISK)에서 `smooth x4 96x81x25`가 663ms → 547ms(-115.6ms, -17.4%), 할당 49.0 → 39.3 MiB(-9.7 MiB, -19.8%)로 두 라운드 모두 단축됐다.** 모든 작업 `wrong=0`, `wrongContents=0`, `wrongOutside=0`.

- **인게임 계측(`profsmooth.vanilla.disk.6501`, 변경 전)**:
  - `mode=VOLUME size=102x87x31(275094) read=142.2ms overhang=0.6ms algo=391.5ms write=0.2ms total=534.5ms changed=11`
  - `passes=1 active=9772 sd=177.0ms nrm=103.7ms rough=17.4ms taubin=22.9ms cut=8.2ms flip=5.7ms lone=32.9ms`
- **`smooth4` / `water1` 비교(Vanilla DISK, `real`, 2회 교차)**:
  - `smooth x4 96x81x25`: **502 / 592ms** (평균 **547.0ms**, **39.3 MiB**) 대 `water1` 668 / 657ms (평균 662.6ms, 49.0 MiB) — **-115.6ms / -9.7 MiB**
- **미측정**. Moonrise·ScalableLux·FAWE 동일 시간대 비교.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `SurfaceSmoothing` 변경 상자 국소 `phi`/`normals` 갱신 + `TerrainCells` 좌표 오버로드(`getBlockSnapshot`) | 작업 트리 | 2026-12-23 10:28~10:53 | `real` 묶음, Vanilla DISK, `water1`(4db3993a)과 2회 교차 | `smooth x4` **547.0ms**(662.6, **-17.4%**), 할당 **39.3 MiB**(49.0, **-19.8%**), 2/2 승, 모두 wrong 0 | 채택 | `smooth4.vanilla.disk.6601/6603` 대 `water1.vanilla.disk.6602/6604` |

## 2026-12-23 `SmoothingField.signedDistance` 경계 반경 스캔(`smooth3`, 기각)

**결론**. `signedDistance`를 포물선 하한 포락선 대신 Z축 2패스 정수 스캔 + Y/X축 반경 `r` 윈도우 스캔으로 바꾸고 `blurredNormals`의 영기울기 제곱근을 생략했다. 임시 합성 벤치마크에서는 178.2 → 170.1ms였으나, **실제 2회 교차 `real` A/B(Vanilla DISK)에서 `smooth x4 96x81x25`가 577.2ms → 613.1ms(+35.9ms)로 느려져 되돌렸다**(할당만 48.2 → 46.0 MiB).

- **`smooth3` / `water1` 비교(Vanilla DISK, `real`, 2회 교차)**:
  - `smooth x4 96x81x25`: 523/703ms (평균 **613.1ms**, 46.0 MiB) 대 `water1` 531/624ms (평균 **577.2ms**, 48.2 MiB) — **+35.9ms**
- **시사점**: `smooth x4`의 남은 ~580ms는 `signedDistance` 알고리즘보다 `SurfaceSmoothing`의 4패스 전체 구조(또는 `SmoothSelectionCommand`의 인게임 공용 병렬 풀/읽기 비용)를 직접 계측해야 한다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `signedDistance` Z 정수 스캔 + Y/X 반경 윈도우 + `blurredNormals` 영기울기 생략 | 작업 트리(되돌림) | 2026-12-23 09:50~10:14 | `real` 묶음, Vanilla DISK, `water1`(4db3993a)과 2회 교차 | `smooth x4` 613.1ms(기준 577.2, +35.9ms), 할당 46.0 MiB(48.2) | 기각(되돌림) | `smooth3.vanilla.disk.6401/6403` 대 `water1.vanilla.disk.6402/6404` |

## 2026-12-23 `water1` 5×5 교차 배치 전체 매트릭스 (`work` · `all` · `real`, 총 60회)

**결론**. `water1`(`4db3993a`)으로 라운드마다 Vanilla → Moonrise → ScalableLux → Paper+FAWE 순서로 번갈아 3개 묶음 각 5라운드(총 60회, 5시간 25분)를 완주했다. BuildPali 3엔진은 **45/45회 전체 `wrong=0`, `wrongContents=0`, `wrongOutside=0`**. FAWE는 `real` **5/5회 모두** `overlay 96x81x51`과 `brush stroke 20x r4` 검사 실패. **Vanilla와 Moonrise는 3개 묶음 모두 시간·할당 기하 평균에서 FAWE를 앞섰다.**

- **묶음별 기하 평균(5회 중앙값, BuildPali / FAWE, 1.00 미만이면 우세)**:
  - **`work`**(5×5): 시간 **V 0.98 / M 0.98** / S 1.10 · 할당 **V 0.64 / M 0.41 / S 0.87** · 중앙값 합계(ms) V 3282.1 / M 3122.1 / S 3926.6 / F 3002.9
  - **`all`**(5×5): 시간 **V 0.68 / M 0.64** / S 1.42 · 할당 **V 0.76 / M 0.38** / S 1.08 · 중앙값 합계(ms) **V 6043.9 / M 5526.7** / S 17701.5 / F 8727.3
  - **`real`**(5×5): 시간 **V 0.79 / M 0.92** / S 1.61 · 할당 **V 0.86 / M 0.48** / S 1.32 · 중앙값 합계(ms) **V 11967.2 / M 11176.5** / S 42273.2 / F 14036.5
- **주요 항목 5회 중앙값(V / M / S / F ms, FAWE 대비 배율, 승수 V/M/S)**:
  - **`work`**: `replace 4M` **602.5(0.97) / 567.4(0.92)** / 916.2 / 618.9 (2/2/2) · `undo replace 4M` **417.8(0.93)** / 447.7 / 477.0 / 447.1 (3/2/2) · `sphere r48` 434.6(1.54) / 422.8(1.50) / 498.6(1.77) / 282.1 (0/0/0) · `undo sphere` 304.3(1.65) / 251.9(1.37) / 406.8(2.20) / 184.5 (0/1/0) · `paste 512k` 436.3(1.90) / 302.2(1.32) / 441.7(1.92) / 229.6 (0/1/0) · `undo paste` 250.8(1.18) / 226.0(1.06) / 287.7(1.35) / 212.7 (0/2/1)
  - **`all`**: `set 4M aligned` **442.5(0.89) / 287.9(0.58)** / 1632.2 / 498.5 (4/5/0) · `undo 4M aligned` **298.0(0.34) / 339.4(0.39)** / 8040.1 / 874.9 (5/5/2) · `set 4M, neighbour mask` **450.2(0.82) / 396.8(0.72)** / 712.3 / 548.9 (4/5/1) · `undo 4M, neighbour mask` **270.7(0.34) / 343.1(0.43) / 419.3(0.53)** / 795.1 (5/5/4) · `set 4M mixed` 885.0(1.45) / 846.8(1.39) / 1115.0(1.82) / 611.4 (0/0/0) · `set 9.8M aligned` **674.6(0.92) / 474.8(0.64)** / 895.1 / 736.5 (4/5/2) · `undo 9.8M aligned` **503.3(0.36) / 545.9(0.39) / 1216.8(0.86)** / 1416.5 (5/5/4)
  - **`real`**: `set over contents 295k` 1793.0(1.05) / 1892.7(1.11) / 2642.4(1.55) / 1708.1 (2/0/0) · `undo set over contents 295k` 2532.1(1.51) / 2481.9(1.48) / 3352.2(2.00) / 1678.0 (0/0/0) · `replace water 295k` **187.0(0.47) / 275.8(0.70)** / 1305.9 / 395.8 (5/5/0, 할당 **11.9 / 10.1** vs 47.0 MiB) · `undo replace water 295k` **108.0(0.45) / 145.8(0.61) / 209.5(0.88)** / 238.7 (5/4/4) · `replace far 12M` 2692.4(1.23) / **1542.1(0.71)** / 2709.3(1.24) / 2180.3 (2/4/0) · `undo replace far 12M` **1624.7(0.60) / 1315.7(0.49) / 2478.5(0.92)** / 2691.6 (5/5/4) · `overlay 96x81x51` **178.7(0.90)** / 233.6 / 302.3 / 198.6 (3/1/0, FAWE wrong) · `smooth x4 96x81x25` 647.4(3.22) / 695.2(3.46) / 722.8(3.60) / 200.8 (0/0/0) · `undo stack 4x 32k` 252.6(2.27) / 158.5(1.42) / 245.3(2.20) / 111.5 (0/0/0) · `brush stroke 20x r4` **684.7(0.30) / 820.4(0.36)** / 26097.8(11.37) / 2295.9 (5/5/0, FAWE wrong) · `undo brush stroke` **108.8(0.11) / 129.3(0.13) / 140.0(0.14)** / 1025.9 (5/5/5)
- **할당량 핵심(5회 중앙값, V / M / S / F MiB)**:
  - `replace 4M terrain`: 192.1 / **100.4** / 199.1 / 137.0 · `undo replace 4M`: **92.8 / 93.9 / 94.6** / 129.3
  - `paste 512k`: 80.9 / **28.7** / 125.9 / 39.0 · `undo paste`: **35.5 / 17.3** / 58.6 / 37.5
  - `replace water 295k`: **11.9 / 10.1** / 52.1 / 47.0 · `undo replace water`: **9.6 / 8.0 / 12.6** / 39.1
  - `undo set over contents 295k`: 676.1 / 659.2 / 769.6 / 519.3
  - `brush stroke 20x r4`: **596.1 / 494.5** / 1433.5 / 1080.1
- **확실히 뒤지는 항목(V/M 모두 0/5)**: `smooth x4 96x81x25`(3.22~3.60×), `undo stack 4x 32k`(1.42~2.27×), `sphere r48`·`undo`(1.37~2.20×), `paste 512k`(1.32~1.92×), `undo set over contents 295k`(1.48~2.00×), `set 4M mixed`(1.39~1.82×), ScalableLux `brush stroke`(11.37×) · `undo 4M aligned`(9.19×).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `water1` 5×5 교차 배치 전체 매트릭스(60회) | 4db3993a | 2026-12-23 00:13~05:38 | `work`·`all`·`real`, 5라운드 교차 배치, Vanilla·Moonrise·ScalableLux·FAWE, DISK | 기하 평균 시간 `work` **V 0.98/M 0.98**/S 1.10, `all` **V 0.68/M 0.64**/S 1.42, `real` **V 0.79/M 0.92**/S 1.61; 할당 `work` **0.64/0.41/0.87**, `all` **0.76/0.38**/1.08, `real` **0.86/0.48**/1.32; BuildPali 45/45 clean(FAWE `real` 5/5 실패) | 기록(확정 기준선) | `water1.vanilla/moonrise/scalablelux/paper.disk.6111~6154`(work), `6211~6254`(all), `6311~6354`(real) |

## 2026-12-22~23 `water1` 4엔진 전체 매트릭스 (`work` 3반복 · `all` 1반복 · `real` 1반복)

**결론**. `water1`(`4db3993a`)으로 Vanilla · Moonrise · ScalableLux · Paper+FAWE 4개 엔진을 같은 시간대에 3개 묶음(`work` 3반복, `all` 1반복, `real` 1반복)으로 재측정했다. BuildPali 3엔진은 **3개 묶음 전체 `wrong=0`, `wrongContents=0`, `wrongOutside=0`**. FAWE는 `real`에서 `overlay 96x81x51`(`wrong=410`)과 `brush stroke 20x r4`(`wrong=173`) 검사 실패.

- **묶음별 기하 평균(BuildPali / FAWE, 1.00 미만이면 우세; 괄호 안은 `runfast1` `ea867371`)**:
  - **`work`**(3반복): 시간 **V 0.84 / M 0.79 / S 0.99** (0.95/0.90/1.05) · 할당 **V 0.63 / M 0.57\* / S 0.85** (0.65/0.42/0.90) · 합계(ms) V 3480.6 / **M 3062.0** / S 4063.6 / F 3567.5
  - **`all`**(1반복): 시간 **V 0.66 / M 0.57** / S 1.26 (0.47/0.46/1.14) · 할당 **V 0.83 / M 0.38** / S 1.12 (0.84/0.37/1.17) · 합계(ms) V 7036.7 / **M 5937.1** / S 18466.8 / F 10335.6
  - **`real`**(1반복): 시간 **V 0.66 / M 0.72** / S 1.10 (1.02/1.24/2.06) · 할당 **V 0.86 / M 0.41** / S 1.23 (1.14/0.59/1.62) · 합계(ms) **V 14944.4 / M 13049.9** / S 41276.3 / F 24624.3
  - (\*Moonrise `work` 할당 0.57은 `set 32k terrain #5`의 1회성 502.8 MiB 이상치 포함.)
- **`real` 묶음 핵심 개선(`water1`, V / M / S / F)**:
  - `replace water 295k`: **249.7 / 351.2 / 473.7** / 502.0ms (**0.50 / 0.70 / 0.94×**) · **9.7 / 10.3** / 95.9 / 47.2 MiB (`runfast1`: 356.9 / 319.3 / 323.4 MiB)
  - `undo replace water 295k`: **94.6 / 218.0 / 191.8** / 361.9ms · **7.2 / 7.8 / 20.0** / 39.2 MiB
  - `undo set over contents 295k`: 2966.6 / 2632.8 / 2875.3 / 1728.0ms · **673.4 / 663.5 / 673.3** / 518.3 MiB (`runfast1`: 1062.3 / 963.7 / 1062.9 MiB)
  - `smooth x4 96x81x25`: 657.4 / 640.2 / 721.6 / 362.8ms (**1.81 / 1.76 / 1.99×**, `runfast1`: 5.53/6.90/9.15×) · 47.6 / 39.5 / 60.2 / 19.2 MiB
  - `replace far 12M unloaded`: **3011.3 / 1888.4 / 2657.8** / 4643.5ms · undo **1887.4 / 1610.7 / 2191.8** / 6337.3ms
  - `brush stroke 20x r4`: **2060.9 / 880.7** / 26238.5 / 5530.1ms(FAWE wrong=173) · undo **136.8 / 168.6 / 191.3** / 770.8ms
- **`work` 묶음(3반복 평균, V / M / S / F)**:
  - `replace 4M terrain`: 721.6 / 661.1 / 722.1 / 538.8ms · 192.3 / **100.9** / 199.4 / 141.0 MiB
  - `undo replace 4M terrain`: **417.6 / 389.9 / 415.7** / 576.9ms · **91.8 / 93.2 / 93.9** / 143.7 MiB
  - `sphere r48 terrain`: 431.5 / 339.4 / 579.6 / 256.1ms · 112.5 / 108.1 / 160.1 / 51.7 MiB
  - `undo sphere r48 terrain`: **325.1 / 249.4** / 472.3 / 386.6ms · **40.2 / 21.1** / 81.2 / 52.8 MiB
  - `paste 512k terrain`: 408.4 / 316.9 / 486.9 / 248.8ms · 80.6 / **28.5** / 125.1 / 39.1 MiB
  - `undo paste 512k terrain`: 286.8 / **186.6** / 334.4 / 226.5ms · **34.9 / 17.1** / 58.1 / 37.5 MiB
- **미측정**. `all`·`real`은 1반복이므로 단발 이상치(특히 ScalableLux `set 4M, neighbour mask` 7.5s · `brush stroke` 26.2s, Moonrise `set 32k #5` 할당 502.8 MiB)는 주의.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `water1` 4엔진 전체 매트릭스 | 4db3993a | 2026-12-22 22:46~2026-12-23 00:04 | `work`(3반복)·`all`(1반복)·`real`(1반복), Vanilla·Moonrise·ScalableLux·FAWE, DISK | 기하 평균 시간 `work` **V 0.84/M 0.79/S 0.99**, `all` **V 0.66/M 0.57**/S 1.26, `real` **V 0.66/M 0.72**/S 1.10; 할당 `work` 0.63/0.57/0.85, `all` 0.83/0.38/1.12, `real` 0.86/0.41/1.23; BuildPali wrong 0(FAWE `overlay` 410·`brush` 173) | 기록(최신 기준선) | `water1.vanilla/moonrise/scalablelux/paper.disk.5901~5904`(work), `5911~5914`(all), `5921~5924`(real) |

## 2026-12-22 `WorldAccess.prefetch` 블록 엔티티 NBT 생략 + `copyOf` Y 구간 필터(`water1`)

**결론**. `replace water 295k`가 307 MiB를 할당하던 원인은 `FabricChunkAccessHelper.copyOf()`가 청크의 모든 상자 블록 엔티티를 `createNbtWithId`로 직렬화하기 때문이었다(`profile.vanilla.disk.5401` `20:04:01` 구간). `copyOf()`에 `minSy..maxSy` 필터를 추가하고 `WorldAccess.prefetch(..., includeBlockEntities)`를 도입해 `SectionHaloExecutor`가 위치 독립 마스크·현재 블록 미참조 패턴일 때 블록 엔티티 직렬화를 건너뛰도록 했다(이후 `true`로 요청 시 캐시 무효화). **`replace water 295k` 할당이 307.0 → 12.2 MiB(-294.8 MiB, -96.0%), `sample`이 172 → 16ms, `maxGap`이 172 → 53ms, `settled`가 230.2 → 169.9ms**로 크게 줄었다(FAWE 46.3 MiB / 345.3ms 대비 할당 **3.8× 적고** 시간 **2× 이상 빠름**). 모든 작업 `wrong=0`, `wrongContents=0`, `wrongOutside=0`.

- **`water1` / `snbt1` 비교(Vanilla DISK, `real`, 각 1반복)**:
  - 주의: `5802`(`snbt1`) 구간에서 기계가 약 2배 빨랐으나(`set over contents` 1987 → 1095ms), `water1`은 더 느린 구간에서도 아래 항목이 앞섰다.
  - `replace water 295k`: **169.9ms** (230.2, `sample` **16** vs 172ms, `maxGap` **53** vs 172ms) · **12.2 MiB** (307.0, **-294.8 MiB / -96.0%**)
  - `undo replace water 295k`: 113.9ms (83.9) · **8.9 MiB** (170.1, **-161.2 MiB**)
  - `undo set over contents 295k` 할당: **677.4 MiB** (766.7, **-89.3 MiB**)
  - `brush stroke 20x r4`: **1071.6ms** (1968.6, **-897.0ms**) · **691.9 MiB** (1208.2, **-516.3 MiB**)
- **미측정**. 동일 속도 구간 재측정 및 `water1` 기준 4엔진(Vanilla·Moonrise·ScalableLux·FAWE) 재측정.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `WorldAccess.prefetch(..., includeBlockEntities)` + `copyOf` Y 구간 필터 | 작업 트리 | 2026-12-22 22:29~22:42 | `real` 묶음, Vanilla DISK, `snbt1`(c41c1c2c)과 비교(각 1반복) | `replace water` 할당 **12.2 MiB**(307.0, **-96.0%**), `sample` **16ms**(172), `maxGap` **53ms**(172), `settled` **169.9ms**(230.2), 모두 wrong 0 | 채택 | `water1.vanilla.disk.5801` 대 `snbt1.vanilla.disk.5802` |

## 2026-12-22 `FabricBlockStates.hasBlockEntityData`로 불필요한 SNBT 전체 파싱 제거(`snbt1`)

**결론**. `resolvePaletteStates` 등 4곳에서 블록 엔티티 데이터 존재 여부(`!= null`)만 확인하려고 `FabricBlockStates.blockEntityNbt(b)` → SNBT 전체 파싱을 호출하던 것을 `hasBlockEntityData(Block)`(문자열 유무 검사)로 교체했다. **`undo set over contents 295k`가 2839.2ms → 2205.3ms(-634.0ms, -22.3%), 할당이 961.0 → 677.5 MiB(-283.5 MiB, -29.5%)** 줄었다. 모든 작업 `wrong=0`, `wrongContents=0`, `wrongOutside=0`.

- **`snbt1` / `codec1` 비교(Vanilla DISK, `real`, 각 1반복)**:
  - `undo set over contents 295k`: **2205.3ms** (2839.2, **-634.0ms / -22.3%**) · **677.5 MiB** (961.0, **-283.5 MiB / -29.5%**)
  - `set over contents 295k`: **1750.7ms** (2084.9, **-334.2ms / -16.0%**) · 710.4 MiB (658.3)
  - `undo replace far 12M unloaded`: **1173.2ms** (1761.2, **-588.0ms / -33.4%**) · **1596.5 MiB** (1779.5, **-183.1 MiB**)
  - `replace water 295k`: **320.8ms** (394.0, -73.2ms) · 302.9 MiB (304.8)
  - `walls 128x64x128`: **123.6ms** (295.3, **-171.6ms**) · 108.5 MiB (111.0)
  - `smooth x4 96x81x25`: **733.7ms** (882.4, -148.6ms) · 47.6 MiB (48.9)
- **미측정**. Moonrise·ScalableLux·FAWE 동일 시간대 비교(`undo set over contents` 할당은 이제 FAWE 562.2 MiB 대비 약 1.2× 수준으로 크게 좁혀졌다).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `FabricBlockStates.hasBlockEntityData`로 존재 여부 확인 시 SNBT 전체 파싱 제거(4곳) | 작업 트리 | 2026-12-22 21:59~22:12 | `real` 묶음, Vanilla DISK, `codec1`(d61344f0)과 비교(각 1반복) | `undo set over contents` **2205.3ms**(2839.2, **-22.3%**), 할당 **677.5 MiB**(961.0, **-283.5 MiB / -29.5%**), 모두 wrong 0 | 채택 | `snbt1.vanilla.disk.5701` 대 `codec1.vanilla.disk.5702` |

## 2026-12-22 `BinaryChangeSetCodec` 디코딩 공용 버퍼·속성 맵 중복 제거 + `writeString` ASCII 경로(`codec1`)

**결론**. `BinaryChangeSetCodec`에 디코딩용 `ReadScratch`(재사용 바이트 버퍼·문자열/속성 맵 중복 제거, 와이어 포맷 무변경)와 `writeString`의 스레드 로컬 ASCII 무할당 경로를 추가했다. **`set over contents 295k` 1951.5ms → 1167.6ms(-783.8ms)**, **`undo replace far 12M unloaded` 할당 1760.0 → 1681.7 MiB(-78.3 MiB)**, **`smooth x4 96x81x25` 620.6ms → 527.4ms(-93.2ms)**. 모든 작업 `wrong=0`, `wrongContents=0`, `wrongOutside=0`.

- **`codec1` / `smooth2` 비교(Vanilla DISK, `real`, 각 1반복)**:
  - `set over contents 295k`: **1167.6ms** (1951.5, **-783.8ms**) · 682.7 MiB (679.8)
  - `undo set over contents 295k`: 2740.9ms (2496.5, +244.4ms) · 965.6 MiB (968.7, -3.2 MiB)
  - `undo replace far 12M unloaded`: 1791.7ms (1696.1) · **1681.7 MiB** (1760.0, **-78.3 MiB**)
  - `replace water 295k`: **309.2ms** (388.8, -79.6ms) · 306.2 MiB (302.8)
  - `smooth x4 96x81x25`: **527.4ms** (620.6, **-93.2ms**) · 48.2 MiB (47.4)
  - `brush stroke 20x r4`: 2063.4ms (678.0, 1회성 이상치; 코덱 무관 구간)
- **미측정**. `real` 다반복 및 Moonrise·ScalableLux·FAWE 비교. `undo set over contents 295k`의 965.6 MiB는 코덱 바이트/속성 맵보다 블록 엔티티 NBT 복원 쪽 비중이 크다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `BinaryChangeSetCodec` `ReadScratch` 버퍼·속성 맵 중복 제거 + `writeString` ASCII 경로 | 작업 트리 | 2026-12-22 21:39~21:51 | `real` 묶음, Vanilla DISK, `smooth2`(e8b4814a)와 비교(각 1반복) | `set over contents` **1167.6ms**(1951.5), `undo replace far` 할당 **1681.7 MiB**(1760.0, **-78.3 MiB**), `smooth x4` **527.4ms**(620.6), 모두 wrong 0 | 채택 | `codec1.vanilla.disk.5601` 대 `smooth2.vanilla.disk.5602` |

## 2026-12-22 `FabricBlockStates.propertiesOf` 불변 맵 캐시 + `SmoothingField.signedDistance` 제자리 재사용·`squaredDistance` 오프셋 누적(`smooth2`)

**결론**. `real` 묶음 JFR(`profile.vanilla.disk.5401`)에서 확인된 할당·CPU 상위에 따라 `FabricBlockStates.propertiesOf`에 상태별 불변 맵 캐시를 추가하고(프로파일상 24.0 MB), `SmoothingField.signedDistance`의 `phi` 배열을 `toOpen` 제자리 재사용으로 없애며 `squaredDistance`의 `index` 계산을 누적 오프셋과 `System.arraycopy`로 바꿨다. **`smooth x4 96x81x25`가 718.2ms → 654.7ms(-63.5ms, -8.8%, 할당 -2.2 MiB)**, **`set over contents 295k` 할당이 715.5 → 681.0 MiB(-34.5 MiB)**, **`brush stroke 20x r4`가 1078.9ms → 698.5ms(할당 -160.7 MiB)** 줄었다. 모든 작업 `wrong=0`, `wrongContents=0`, `wrongOutside=0`.

- **JFR 프로파일 요약(`profile.vanilla.disk.5401`)**:
  - CPU 상위(BuildPali): `SectionHaloExecutor.execute`(86), `FabricBulkPlacementHelper.writeSectionRunFast`(72), `SmoothingField`(`transform`·`blurredNormals`·`squaredDistance` 합계 56, `taubin3d`는 상위권에서 제거됨), `FabricWorldAccess.readBlock`(26).
  - 할당 상위(BuildPali): `BinaryChangeSetCodec.readSimple`(96.8 MB), `BlockChangeTable.ensureCapacity`(62.5 MB), `FabricBulkPlacementHelper.lambda$checkLight$2`(50.7 MB, 바닐라 조명 큐 내부 재해시), `ChangeSetImpl.write`(48.8 MB), `SectionHaloExecutor.execute`(47.6 MB), `FabricBulkPlacementHelper.placeNow`(44.0 MB), `PlatformBlock.<init>`(38.0 MB), `FabricBlockStates.propertiesOf`(24.0 MB).
- **`smooth2` / `smooth1` 비교(Vanilla DISK, `real`, 각 1반복)**:
  - 주의: `5502`(`smooth1`) 구간에서 기계 속도가 빨라져 `set over contents`가 1945 → 1112ms로 줄었지만, `smooth2`가 더 느린 구간에서도 아래 핵심 항목은 앞섰다.
  - `smooth x4 96x81x25`: **654.7ms** (718.2, **-63.5ms / -8.8%**) · **46.8 MiB** (49.0, -2.2 MiB)
  - `brush stroke 20x r4`: **698.5ms** (1078.9, **-380.4ms**) · **602.3 MiB** (763.0, **-160.7 MiB**)
  - `set over contents 295k` 할당: **681.0 MiB** (715.5, **-34.5 MiB**)
  - `replace water 295k` 할당: **306.7 MiB** (319.0, -12.3 MiB)
- **미측정**. 동일 속도 구간 재측정 및 Moonrise·ScalableLux·FAWE 비교.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `FabricBlockStates.propertiesOf` 캐시 + `signedDistance` 제자리 재사용 + `squaredDistance` 누적 오프셋 | 작업 트리 | 2026-12-22 21:00~21:12 | `real` 묶음, Vanilla DISK, `smooth1`(7fe54659)과 비교(각 1반복) | `smooth x4` **654.7ms**(718.2, -2.2 MiB), `set over contents` 할당 **681.0 MiB**(715.5, -34.5 MiB), `brush stroke` **698.5ms**(1078.9, -160.7 MiB), 모두 wrong 0 | 채택 | `smooth2.vanilla.disk.5501` 대 `smooth1.vanilla.disk.5502` |

## 2026-12-22 `SmoothingField.taubin3d` 버퍼 스왑·인덱스 목록 순회 + `blurredNormals` 내부 경계 분기 제거 + `deferredBe` `long` 목록(`smooth1`)

**결론**. `SurfaceSmoothing`·`SmoothingField`의 3D Taubin 반복마다 전체 배열을 2번씩 복사하던 것을 1회 복사 후 `activeList`만 버퍼 스왑하며 순회하도록 바꾸고, `blurredNormals` 내부 경계 분기·나눗셈을 제거하며, `Grid.read` 좌표 누적·`TerrainSelectionCommand` 빈 기록 맵 조회 생략·`restoreSectionNow` `deferredBe` 압축 `long` 목록 교체를 적용했다. **동일 시간대 Vanilla `real` 묶음에서 `smooth x4 96x81x25`가 1111.5ms → 745.6ms(-365.9ms, -32.9%)**, `brush stroke 20x r4`가 1431.1ms → 1109.2ms(-321.9ms, 할당 -202.7 MiB). 모든 작업 `wrong=0`, `wrongContents=0`, `wrongOutside=0`.

- **ScalableLux 이상치 원인 확인(코드 변경 전 진단)**:
  - `set 4M, neighbour mask`(7,717ms)와 `set 4M aligned`(1,715ms)는 `slux1` 단일 배치 변경과 무관하게 `base` 빌드부터 재현되며, `starlight_inflight`는 267ms에 끝났지만 조명 제공자의 `hasUpdates()`가 7,668ms까지 `true`로 남았다(패킷 0개).
  - `brush stroke 20x r4`(26,167ms)는 실제로 26,120ms까지 조명 패킷(`lightPackets=596`, Vanilla 73)이 이어졌다.
- **`smooth1` / `runfast1` 비교(Vanilla DISK, `real`, 각 1반복)**:
  - `smooth x4 96x81x25`: **745.6ms** (1111.5, **-365.9ms / -32.9%**) · 49.8 MiB (50.8)
  - `brush stroke 20x r4`: **1109.2ms** (1431.1, **-321.9ms**) · **754.3 MiB** (957.0, **-202.7 MiB**)
  - `set over contents 295k`: **1803.0ms** (1920.7, -117.7ms) · 701.3 MiB (718.1, -16.8 MiB)
  - `undo set over contents 295k`: 2910.2ms (2762.6, +147.6ms) · 976.5 MiB (972.2)
  - `replace far 12M unloaded`: **2637.9ms** (2904.1) · undo **1554.6ms** (1978.5)
- **미측정**. Moonrise·ScalableLux·FAWE 동일 시간대 재측정 및 `real` 3반복. `smooth x4`의 남은 ~717ms(`sample=29ms`)와 `replace water 295k`(할당 320.9 MiB, `hist=1037B`)는 추가 프로파일이 필요하다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `taubin3d` 버퍼 스왑·`activeList` 순회 + `blurredNormals` 내부 분기 제거 + `deferredBe` 압축 `long` 목록 | 작업 트리 | 2026-12-22 19:41~19:54 | `real` 묶음, Vanilla DISK, `runfast1`(ea867371)과 비교(각 1반복) | `smooth x4` **745.6ms**(1111.5, **-32.9%**), `brush stroke` **1109.2ms**(1431.1, 할당 -202.7 MiB), 모두 wrong 0 | 채택 | `smooth1.vanilla.disk.5301` 대 `runfast1.vanilla.disk.5302` |

## 2026-12-22 `runfast1` 4엔진 전체 매트릭스 (`work` 3반복 · `all` 1반복 · `real` 1반복)

**결론**. `runfast1`(`ea867371`)으로 Vanilla · Moonrise · ScalableLux · Paper+FAWE 4개 엔진을 같은 시간대에 3개 묶음(`work` 3반복, `all` 1반복, `real` 1반복)으로 측정했다. BuildPali 3엔진은 **3개 묶음 전체 `wrong=0`, `wrongContents=0`, `wrongOutside=0`**. FAWE는 `real` 묶음에서 `overlay 96x81x51`(`wrong=410`)과 `brush stroke 20x r4`(`wrong=9`) 검사 실패.

- **묶음별 기하 평균(BuildPali / FAWE, 1.00 미만이면 우세)**:
  - **`work`**(3반복): 시간 **V 0.95 / M 0.90 / S 1.05** · 할당 **V 0.65 / M 0.42 / S 0.90** · 합계(ms) V 2598.9 / M 2337.6 / S 2853.4 / F 2563.0
  - **`all`**(1반복): 시간 **V 0.47 / M 0.46 / S 1.14** · 할당 **V 0.84 / M 0.37 / S 1.17** · 합계(ms) V 4434.2 / M 4356.2 / S 16240.4 / F 9277.7
  - **`real`**(1반복): 시간 **V 1.02 / M 1.24 / S 2.06** · 할당 **V 1.14 / M 0.59 / S 1.62** · 합계(ms) V 14682.3 / M 12902.2 / S 44154.0 / F 13551.7
- **`work` 묶음(정착 시간 ms / 할당 MiB 평균, V / M / S / F)**:
  - `replace 4M terrain`: 532.7 / 437.8 / 441.1 / 431.4ms (1.23 / 1.01 / 1.02×) · 194.1 / **102.7** / 201.6 / 155.1 MiB
  - `undo replace 4M terrain`: **255.5 / 260.8 / 271.2** / 437.1ms (**0.58 / 0.60 / 0.62×**) · **91.2 / 93.8 / 93.8** / 129.1 MiB
  - `sphere r48 terrain`: 307.9 / 235.5 / 388.1 / 177.2ms (1.74 / 1.33 / 2.19×) · 131.4 / 78.2 / 174.6 / 43.6 MiB
  - `undo sphere r48 terrain`: 247.7 / 191.8 / 314.6 / 161.0ms (1.54 / 1.19 / 1.95×) · **39.6 / 21.7** / 81.4 / 44.8 MiB
  - `paste 512k terrain`: 269.4 / 227.4 / 311.7 / 210.0ms (1.28 / 1.08 / 1.48×) · 81.8 / **28.5** / 124.6 / 39.0 MiB
  - `undo paste 512k terrain`: 182.9 / **164.8** / 244.2 / 167.9ms (1.09 / **0.98** / 1.45×) · **35.0 / 17.2** / 58.1 / 37.6 MiB
  - `set 32k terrain #1~#5`: 평균 V 79.7 / M 86.3 / S 93.4 / F 109.3ms · undo V 80.9 / M 77.6 / S 83.1 / F 86.4ms
- **`all` 묶음(정착 시간 ms / 할당 MiB, V / M / S / F)**:
  - `set 4M aligned`: **330.4 / 219.3** / 1715.1 / 658.9ms · 167.2 / **16.1** / 141.8 / 81.8 MiB
  - `undo 4M aligned`: **222.4 / 235.1 / 396.6** / 996.7ms · **16.9 / 12.8 / 27.8** / 65.0 MiB
  - `set 4M, neighbour mask`: **287.5 / 253.0** / 7717.1 / 908.0ms · **41.5 / 16.7** / 212.9 / 86.3 MiB
  - `undo 4M, neighbour mask`: **195.8 / 267.7** / 1137.1 / 807.6ms · **16.9 / 11.9 / 30.5** / 64.7 MiB
  - `set 4M, watched`: **287.3 / 246.2 / 324.3** / 415.9ms · 198.2 / **36.4** / 157.0 / 80.1 MiB
  - `undo 4M, watched`: **231.6 / 315.0 / 497.0** / 1027.2ms · **26.2 / 32.6 / 41.0** / 70.5 MiB
  - `set 4M mixed`: **601.0 / 580.6** / 663.8 / 660.2ms · **131.7 / 144.4 / 114.4** / 157.5 MiB
  - `undo 4M mixed`: **341.9 / 420.1 / 943.0** / 1022.3ms · 169.4 / **45.1** / 168.5 / 80.8 MiB
  - `set 4M unaligned`: 501.2 / **427.5** / 598.7 / 497.7ms · 148.5 / **65.8** / 198.4 / 135.5 MiB
  - `undo 4M unaligned`: **440.9 / 436.0 / 531.4** / 658.7ms · **59.1 / 54.0** / 144.9 / 95.7 MiB
  - `set 9.8M aligned`: **496.4 / 486.3** / 734.9 / 597.7ms · 343.4 / **70.1** / 219.5 / 170.9 MiB
  - `undo 9.8M aligned`: **497.8 / 469.5 / 981.4** / 1026.9ms · **138.3 / 68.8** / 237.9 / 155.7 MiB
- **`real` 묶음(정착 시간 ms / 할당 MiB, V / M / S / F)**:
  - `set over contents 295k`: 2153.1 / 1933.8 / 2780.9 / 1480.3ms · 652.8 / 675.6 / 725.8 / 574.8 MiB
  - `undo set over contents 295k`: 3348.4 / 2670.2 / 3318.6 / 1576.9ms · 1062.3 / 963.7 / 1062.9 / 562.2 MiB
  - `replace water 295k`: 469.6 / 637.3 / 859.6 / 345.3ms · 356.9 / 319.3 / 323.4 / 46.3 MiB
  - `undo replace water 295k`: **92.8 / 156.3 / 196.7** / 255.1ms · **7.2 / 8.1 / 12.6** / 37.6 MiB
  - `replace far 12M unloaded`: 2775.5 / **1788.9** / 2617.2 / 2347.5ms · 1187.1 / **635.7 / 910.5** / 1067.2 MiB
  - `undo replace far 12M unloaded`: **2338.5 / 1798.9** / 3845.7 / 2887.4ms · 1780.8 / **661.1** / 1037.9 / 795.3 MiB
  - `walls 128x64x128`: 326.0 / 259.7 / 414.0 / 198.8ms · 109.4 / **15.9** / 117.4 / 65.2 MiB
  - `undo walls 128x64x128`: **116.8** / 249.5 / 303.2 / 144.7ms · **17.6 / 11.4 / 22.8** / 35.3 MiB
  - `hollow cylinder r48 h40`: 154.0 / 328.8 / 693.9 / 102.0ms · 50.9 / **13.3** / 68.0 / 25.4 MiB
  - `undo hollow cylinder r48 h40`: 80.6 / 194.6 / 213.8 / 70.7ms · **11.0 / 8.8 / 11.2** / 21.7 MiB
  - `overlay 96x81x51`: 137.1 / 196.7 / 254.4 / 102.0ms(FAWE wrong=410) · 40.6 / **18.5** / 84.0 / 22.9 MiB
  - `undo overlay 96x81x51`: **86.1 / 149.3** / 186.9 / 172.5ms · **6.6 / 6.1** / 22.6 / 17.7 MiB
  - `smooth x4 96x81x25`: 810.5 / 1011.8 / 1342.0 / 146.7ms · 50.9 / 42.4 / 120.6 / 19.2 MiB
  - `undo smooth x4 96x81x25`: **64.8** / 146.0 / 193.3 / 101.5ms · **2.7 / 3.8** / 36.8 / 10.5 MiB
  - `stack 4x 32k`: 225.2 / 260.4 / 348.4 / 190.2ms · 75.1 / **23.0** / 80.4 / 36.7 MiB
  - `undo stack 4x 32k`: 262.7 / 150.2 / 205.2 / 91.2ms · 79.9 / **9.6** / 33.4 / 18.4 MiB
  - `brush stroke 20x r4`: **1122.2 / 821.1** / 26166.7 / 2307.1ms(FAWE wrong=9) · **747.7 / 494.0** / 1455.6 / 1075.2 MiB
  - `undo brush stroke 20x r4`: **118.4 / 148.7 / 213.7** / 1031.7ms · **30.1 / 5.8** / 62.9 / 55.7 MiB
- **드러난 병목**:
  - ScalableLux 이상치: `brush stroke 20x r4`(26,166.7ms, 11.34×), `set 4M, neighbour mask`(7,717.1ms, 8.50×), `hollow cylinder r48 h40`(693.9ms, 6.80×), `set 4M aligned`(1,715.1ms, 2.60×).
  - `smooth x4 96x81x25`: V 5.53× / M 6.90× / S 9.15×.
  - `set over contents 295k` 및 되돌리기: 시간 1.31~2.12×, 되돌리기 할당 1.71~1.89×.
  - `replace water 295k` 할당: 319.3~356.9 MiB(FAWE 46.3 MiB, 약 7×).
  - `work` `sphere r48`·`paste 512k`: V 1.74/1.28×, S 2.19/1.48× 및 할당 2.10~4.00×.
- **미측정**. `all`·`real`은 1반복이므로 단발 이상치(특히 ScalableLux)는 재측정으로 확인이 필요하다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `runfast1` 4엔진 전체 매트릭스 | ea867371 | 2026-12-22 18:19~19:32 | `work`(3반복)·`all`(1반복)·`real`(1반복), Vanilla·Moonrise·ScalableLux·FAWE, DISK | 기하 평균 시간 `work` V 0.95/M 0.90/S 1.05, `all` V 0.47/M 0.46/S 1.14, `real` V 1.02/M 1.24/S 2.06; 할당 `work` 0.65/0.42/0.90, `all` 0.84/0.37/1.17, `real` 1.14/0.59/1.62; BuildPali wrong 0(FAWE `overlay` 410·`brush` 9) | 기록(최신 기준선) | `runfast1.vanilla/moonrise/scalablelux/paper.disk.5201~5204`(work), `5211~5214`(all), `5221~5224`(real) |

## 2026-12-22 `writeSectionRunFast` 단일 `setBlockState`·지하 높이맵 생략·`lastId` 캐시(`runfast1`)

**결론**. `writeSectionRunFast`에서 중복 `getBlockState` 조회를 없애고 지하 칸의 4회 높이맵 갱신을 건너뛰며 `writeSectionRun` 사전 검사에 `lastId` 캐시를 넣자, **주요 6개 작업이 모두 빨라져 `work` 묶음 합계 정착 시간이 2375.9ms → 2207.0ms(-168.9ms, -7.1%)** 줄었다. 모든 작업 `wrong=0`.

- **작업별 중간값(`runfast1` / `paste2`, 각 2회×3반복)**:
  - `replace 4M terrain`: **597.6ms** (604.0, 최단 **291ms** vs 363ms)
  - `undo replace 4M terrain`: **213.1ms** (340.5, **-127.4ms**)
  - `sphere r48 terrain`: **254.3ms** (277.6, **-23.4ms**)
  - `undo sphere r48 terrain`: **192.5ms** (205.3, **-12.8ms**)
  - `paste 512k terrain`: **238.5ms** (259.5, **-20.9ms**, 최단 **207ms**)
  - `undo paste 512k terrain`: **172.9ms** (195.9, **-23.0ms**)
- **미측정**. Moonrise·ScalableLux, FAWE 동일 시간대 비교.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `writeSectionRunFast` 단일 `setBlockState` + `minHeightmapY` 지하 생략 + `lastId` 캐시 | 작업 트리 | 2026-12-22 16:59~17:32 | `work` 묶음, Vanilla DISK, `paste2`(8eb85547)와 번갈아 2회(각 3반복) | 합계 2207.0ms(기준 2375.9, -7.1%), `replace` 최단 291ms, `undo replace` 213.1ms(340.5), `paste` 238.5ms(259.5), wrong 0 | 채택 | 주요 6작업 일제 단축 (`runfast1.vanilla.disk.5101/5103` 대 `paste2.vanilla.disk.5102/5104`) |

## 2026-12-22 `paste2` 4엔진 동시 재측정 (`work` 묶음, 각 3반복)

**결론**. `paste2`(`8eb85547`)로 Vanilla · Moonrise · ScalableLux · Paper+FAWE 4개 엔진을 같은 시간대 `work` 묶음(각 3반복)으로 측정했다. 모든 엔진 `wrong=0`. **기하 평균(BuildPali/FAWE)은 Moonrise 0.99, Vanilla 1.04, ScalableLux 1.14**다(야간 매트릭스 `1.04 / 1.16 / 1.88`에서 모두 크게 단축).

- **정착 시간 중간값(Vanilla / Moonrise / ScalableLux / FAWE)**:
  - `replace 4M terrain`: 591.5 / 544.2 / 600.2 / 314.8ms (1.88 / 1.73 / 1.91×)
  - `undo replace 4M terrain`: **314.2 / 274.1 / 309.6** / 415.3ms (**0.76 / 0.66 / 0.75×**)
  - `sphere r48 terrain`: 231.6 / **191.8** / 281.1 / 221.8ms (1.04 / **0.86** / 1.27×)
  - `undo sphere r48 terrain`: **193.7 / 179.9** / 260.3 / 197.8ms (**0.98 / 0.91** / 1.32×)
  - `paste 512k terrain`: 219.9 / 202.2 / 310.2 / 155.6ms (1.41 / 1.30 / 1.99×)
  - `undo paste 512k terrain`: 181.1 / **164.5** / 266.1 / 170.4ms (1.06 / **0.97** / 1.56×)
- **할당량 중간값(Vanilla / Moonrise / ScalableLux / FAWE, MiB)**:
  - `replace 4M terrain`: 193.7 / **102.2** / 202.1 / 136.3
  - `undo replace 4M terrain`: **91.7 / 93.7 / 94.2** / 129.7
  - `sphere r48 terrain`: 116.9 / 77.2 / 138.2 / 42.5
  - `undo sphere r48 terrain`: **39.9 / 21.1** / 81.0 / 44.4
  - `paste 512k terrain`: 80.1 / **28.2** / 126.5 / 38.9
  - `undo paste 512k terrain`: **34.8 / 17.2** / 57.9 / 37.3
- **남은 격차**: `replace 4M`(1.73~1.91×), `paste 512k`(1.30~1.99×).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `paste2` 4엔진 동시 재측정 | 8eb85547 | 2026-12-22 16:05~16:39 | `work` 묶음, Vanilla·Moonrise·ScalableLux·FAWE 각 3반복, DISK | 기하 평균 M 0.99 / V 1.04 / S 1.14, Moonrise `paste` 할당 28.2MiB(FAWE 38.9), `replace` 102.2MiB(136.3), 모두 wrong 0 | 기록(최신 기준선) | `paste2.vanilla.disk.5001`, `paste2.moonrise.disk.5002`, `paste2.scalablelux.disk.5003`, `paste2.paper.disk.5004` |

## 2026-12-22 `paste 512k terrain`: 촘촘한 클립보드 직접 배치 제출(`paste2`)

**결론**. `ClipboardImpl.submitDenseToSession`으로 51만 칸의 `BlockPos3i`·대기 객체·재묶기(`ChunkBatcher`)를 건너뛰고 `(cx, cz, cy)` 섹션 순서 배치로 바로 제출하자 **`paste 512k terrain` 할당이 113.7MiB → 80.0MiB(-33.6MiB, -29.6%)** 일관되게 줄었다(`paste2`: `79.5~81.0MiB`, `mask1`: `112.7~114.1MiB`). 정착 시간도 384.6ms → **369.6ms**(최단 **212ms**)로 줄고 `wrong=0`.

- **방법**. 촘촘한 상자에서 희소 칸·엔티티 데이터·필터·변환이 없으면 `ClipboardImpl.submitDenseToSession`이 팔레트를 한 번만 전역 ID로 바꾼 뒤 청크 기둥별 `long[]`/`int[]` 배치(완전 균일 섹션은 `BoxFillBatchOperation` 병합)를 `AsyncEditSession.submitPreDecidedBatches`로 즉시 넘긴다. 이전 기각안(2026-12-21, 해시맵 시절)과 달리 촘촘한 저장 위라 시간도 손해 보지 않는다.
- **미측정**. Moonrise·ScalableLux, FAWE 동일 시간대 비교.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `ClipboardImpl.submitDenseToSession` 직접 배치 제출 | 작업 트리 | 2026-12-22 15:27~16:01 | `work` 묶음, Vanilla DISK, `mask1`(95d7be74)과 번갈아 2회(각 3반복) | `paste 512k` 할당 80.0MiB(기준 113.7, -29.6%), 시간 369.6ms(384.6, 최단 212), `undo paste` 231.2ms(297.0), wrong 0 | 채택 | 51만 칸 객체·버퍼 락·해시 재묶기 제거 (`paste2.vanilla.disk.4901/4903` 대 `mask1.vanilla.disk.4902/4904`) |

## 2026-12-22 `replace 4M terrain`: `BlockMask` 정규화 단축 + `SectionHaloExecutor` 참조 캐시(`mask1`)

**결론**. `BlockMask`에서 이미 정규화된 블록 ID의 소문자 변환·이중 조회를 생략하고, `SectionHaloExecutor`에서 위치 독립 마스크(`totalRadius == 0`) 결과를 `Block` 참조로 캐시하자 **`replace 4M terrain` 정착 시간 중간값이 1022.9ms → 663.3ms(-359.6ms, -35.2%)** 빨라졌고 `work` 묶음 합계도 **3509.6ms → 3022.4ms(-487.2ms, -13.9%)** 줄었다. 모든 작업 `wrong=0`.

- **개별 실행(`replace 4M terrain`)**:
  - `mask1`: `614, 633, 569` / `973, 926, 694`ms (중간값 **663.3ms**, 최단 **569ms**, 할당 194.2MiB)
  - `slux1`: `970, 1491, 659` / `1076, 1471, 688`ms (중간값 1022.9ms, 할당 195.2MiB)
- **방법**:
  - `BlockMask`: 소문자·공백 없음·`:` 포함이면 `allowedBlocks.contains` 결과로 즉시 반환.
  - `SectionHaloExecutor`: `totalRadius == 0`이고 위치 독립 마스크면 2-슬롯 레지스터 캐시 + 참조 해시 표(상한 1024)으로 `getId()`·마스크 재호출 생략, `SingleBlockPattern` 직접 대입.
- **미측정**. Moonrise·ScalableLux, FAWE 동일 시간대 비교.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `BlockMask` 정규화 단축 + `SectionHaloExecutor` `Block` 참조 캐시 | 작업 트리 | 2026-12-22 14:38~15:13 | `work` 묶음, Vanilla DISK, `slux1`(12ab25cc)과 번갈아 2회(각 3반복) | `replace 4M` 663.3ms(기준 1022.9, -35.2%), 합계 3022.4ms(3509.6, -13.9%), wrong 0 | 채택 | ~335만 불일치 칸의 문자열 정규화·이중 조회 제거 (`mask1.vanilla.disk.4801/4803` 대 `slux1.vanilla.disk.4802/4804`) |

## 2026-12-22 `slux1` 4엔진 재측정 (`work` 묶음, 각 3반복)

**결론**. `slux1`(`12ab25cc`)으로 Vanilla · Moonrise · ScalableLux · Paper+FAWE 4개 엔진을 같은 시간대 `work` 묶음(각 3반복)으로 재측정했다. 모든 엔진 `wrong=0`. **기하 평균(BuildPali/FAWE)이 세 플랫폼 모두 1.0 아래**로 내려왔다(**Vanilla 0.77 / Moonrise 0.69 / ScalableLux 0.83**, 이전 `be1`: `1.15 / 1.05 / 1.76`). 특히 ScalableLux의 구·붙여넣기 할당이 절반 이하로 줄어 4엔진 모두 정상 궤도에 올랐다.

- **주요 작업 중간값(Vanilla / Moonrise / ScalableLux / FAWE)**:
  - `replace 4M terrain`: 907.1 / 825.5 / 985.1 / 562.3ms (할당 195.2 / **104.1** / 203.2 / 134.5MiB)
  - `undo replace 4M terrain`: **438.6 / 414.2 / 461.4** / 764.4ms (할당 **91.3 / 94.1 / 94.8** / 130.2MiB)
  - `sphere r48 terrain`: **342.2 / 311.6** / 449.6 / 382.3ms (할당 97.9 / 77.4 / 144.7 / 47.2MiB)
  - `undo sphere r48 terrain`: **249.8 / 257.0** / 389.6 / 310.7ms (할당 **39.5 / 21.2** / 81.7 / 44.8MiB)
  - `paste 512k terrain`: 390.6 / 257.1 / 440.6 / 206.1ms (할당 113.6 / 61.6 / 158.2 / 39.2MiB)
  - `undo paste 512k terrain`: 306.9 / **212.8** / 281.7 / 276.6ms (할당 **34.3 / 17.4** / 58.5 / 37.5MiB)
- **주의(기계 속도 변동)**. 이 회차는 직전 `be1` 측정보다 기계가 전반적으로 느렸다(`replace 4M` 611→907ms, FAWE도 389→562ms·`sphere` 135→382ms). 특히 FAWE `sphere`·`undo replace`·`set 32k`가 크게 느려져 기하 평균이 내려갔으므로 절대 수치는 같은 시간대 비교로만 본다.
- **남은 격차**: `replace 4M`(1.47~1.75배), `paste 512k`(1.25~2.14배).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `slux1` 4엔진 재측정 | 12ab25cc | 2026-12-22 13:44~14:20 | `work` 묶음, Vanilla·Moonrise·ScalableLux·FAWE 각 3반복, DISK | 기하 평균 V 0.77 / M 0.69 / S 0.83(단 FAWE 회차 지연 포함), ScalableLux 구 할당 144.7MiB(이전 339.9), 모두 wrong 0 | 기록(기준선) | `slux1.vanilla.disk.4701`, `slux1.moonrise.disk.4702`, `slux1.scalablelux.disk.4703`, `slux1.paper.disk.4704` |

## 2026-12-22 ScalableLux 중복 재조명 제거 + `stack` 섹션 순서·`placeNow` 중복 알림 제거(`slux1`)

**결론**. ScalableLux에서 `halo.size() <= 144`일 때 겹치는 3×3 타일로 쪼개지 않고 한 번의 `relightChunks` 배치로 넘기자, 같은 시간대 `be1` 대비 **`work` 묶음 합계 정착 시간이 5519.3ms → 4036.1ms(-1483.2ms, -26.9%)** 줄고 구·붙여넣기 할당이 **-114 ~ -189MiB(-42~-70%)** 급감했다. 모든 작업 `wrong=0`.

- **ScalableLux 중간값(`slux1` / `be1`, 각 3반복)**:
  - `sphere r48 terrain`: **493.9ms** (924.0, **-46.5%**), 할당 **137.1MiB** (324.2, **-187.1MiB**)
  - `undo sphere r48 terrain`: **401.3ms** (832.1, **-51.8%**), 할당 **80.5MiB** (269.2, **-188.6MiB**)
  - `paste 512k terrain`: **439.0ms** (726.3, **-39.5%**), 할당 **158.0MiB** (272.0, **-114.0MiB**)
  - `undo paste 512k terrain`: **396.1ms** (536.6, **-26.2%**), 할당 **58.0MiB** (172.8, **-114.8MiB**)
  - `set 32k terrain #1`: **123.1ms** (210.7, **-41.6%**), `replace 4M`: 1033.1ms (1065.5)
- **함께 반영한 변경**:
  - `StackSelectionCommand`: 원본 영역 `prefetch` + 복사본 쓰기 `PackedPos.forEachBySection` 섹션 순서화.
  - `FabricBulkPlacementHelper.placeNow`: 블록 엔티티 NBT가 곧바로 이어질 때 초기 `setBlockState`의 `NOTIFY_LISTENERS` 제거(이중 알림 방지).
- **`real` 확인(`slux1.vanilla.disk.4603`, 1회)**: 모두 `wrong=0`, `wrongContents=0`, `wrongOutside=0`. 측정 시점 기계가 느려 절대시간(`replace far 12M` 1978→3591ms, `walls` 137→265ms)은 직접 비교 불가하나 `stack`의 상대 비중(`stack/walls`: 2.12배 → 1.29배)은 줄었다.
- **미측정**. `slux1`의 Vanilla·Moonrise `work` 묶음 및 같은 시간대 `real` 재측정, 구·붙여넣기 Vanilla 조명.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| ScalableLux `halo<=144` 단일 배치 + `stack` 섹션 순서 + `placeNow` 중복 알림 제거 | 작업 트리 | 2026-12-22 13:03~13:28 | `work` 묶음, ScalableLux DISK, `be1`과 3반복 비교 + Vanilla `real` 1회 | 합계 4036.1ms(기준 5519.3, -26.9%), 구·붙여넣기 할당 -114~-189MiB, wrong 0 | 채택 | 경계 청크 2~4회 중복 재조명 제거 (`slux1.scalablelux.disk.4601` 대 `be1.scalablelux.disk.4602`, `slux1.vanilla.disk.4603`) |

## 2026-12-22 `real` 묶음 기준선 측정(`be1` 대 FAWE, 각 1회)

**결론**. `real` 묶음(18작업)에서 Vanilla `be1`(`578c3374`)은 모두 `wrong=0`·`wrongContents=0`·`wrongOutside=0`으로 통과했고, FAWE는 `overlay 96x81x51`에서 410칸 불일치(`CHECKFAIL`)가 났다. `replace far 12M unloaded`는 1978ms(FAWE 1807ms, 1.09배)이고 되돌리기는 **1246ms(FAWE 2522ms, 0.49배)**로 합계는 이미 BuildPali가 빠르다(3224ms 대 4329ms). 각 1회라 판단용이 아닌 다음 최적화 기준선으로 기록한다.

- **주요 비교(Vanilla `be1` / Paper+FAWE)**:
  - `replace far 12M unloaded`: 1978 / 1807ms (`loadedAtStart=0`), 되돌리기 **1246** / 2522ms
  - `set over contents 295k`: 1176 / 1157ms, 되돌리기 1815 / 1016ms (`wrongContents=0`)
  - `replace water 295k`: **340** / 419ms, 되돌리기 **95** / 188ms
  - `walls 128x64x128`: **137** / 162ms, 되돌리기 85 / 81ms
  - `brush stroke 20x r4`: **731** / 2180ms, 되돌리기 **112** / 984ms
  - `stack 4x 32k`: 290 / 153ms, `smooth x4 96x81x25`: 982(첫 JIT) / 128ms
- **미측정**. 3회 이상 번갈아 반복, Moonrise·ScalableLux `real` 묶음.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `be1` `real` 묶음 기준선 측정 | 578c3374 | 2026-12-22 12:34~12:46 | `real` 묶음 1회, Vanilla DISK 대 Paper+FAWE | `replace far 12M` 1978/1807ms(되돌리기 1246/2522), `brush` 731/2180ms(되돌리기 112/984), BuildPali wrong 0(FAWE `overlay` 410) | 기준선 | `be1.vanilla.disk.4501`, `be1.paper.disk.4502` |

## 2026-12-22 3플랫폼 재측정 + undo 블록 엔티티 복원 분리(`be1`)

**결론**. `restoreSectionNow` 셀 단위 폴백에서 블록 엔티티 복원을 일반 블록 루프(`live.lock()`) 뒤로 묶어 분리한 뒤 **Vanilla · Moonrise · ScalableLux · Paper+FAWE** 4개 엔진을 같은 시간대 `work` 묶음(각 3반복)으로 재측정했다. 모든 엔진 `wrong=0`.

- **정착 시간 기하 평균(BuildPali/FAWE)**: **Vanilla 1.15**, **Moonrise 1.05**, **ScalableLux 1.76** (야간 매트릭스 `1.16 / 1.04 / 1.88`).
- **주요 작업 중간값(Vanilla / Moonrise / ScalableLux / FAWE)**:
  - `replace 4M terrain`: 610.8 / 614.3 / 618.4 / 389.1ms (할당 193.7 / **103.1** / 201.3 / 167.3MiB — Moonrise는 FAWE보다 -38.4%)
  - `undo replace 4M terrain`: **380.0 / 309.7 / 375.2** / 507.1ms (할당 91.0 / 94.3 / 94.2 / 129.3MiB)
  - `sphere r48 terrain`: 282.9 / 212.8 / 568.5 / 134.8ms (할당 141.7 / 84.7 / 339.9 / 42.2MiB)
  - `undo sphere r48 terrain`: 236.6 / **158.7** / 567.2 / 205.5ms (할당 **39.2 / 21.2** / 270.2 / 44.4MiB)
  - `paste 512k terrain`: 325.6 / 240.3 / 484.6 / 166.8ms (할당 113.5 / 61.6 / 271.7 / 39.0MiB)
  - `undo paste 512k terrain`: 212.6 / 162.2 / 397.1 / 112.4ms (할당 **34.1 / 17.4** / 172.2 / 37.3MiB)
- **ScalableLux 확인**. `replace 4M`·`undo replace`는 Vanilla와 같지만, 구·붙여넣기에서는 자체 조명 경로가 시간(2.8~4.2배)과 할당(5~8배)을 지배한다. 로드맵 1-5 근거.
- **미측정**. `all`·`real` 묶음, 안 불러온 청크 region 직접 쓰기, ScalableLux 중간안(자체 빛).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `restoreSectionNow` 셀 폴백 블록 엔티티 복원 분리 + 단일 `lock()` | 작업 트리 | 2026-12-22 11:42~12:15 | `work` 묶음, Vanilla·Moonrise·ScalableLux·FAWE 각 3반복, DISK | 기하 평균 V 1.15 / M 1.05 / S 1.76, Moonrise `replace 4M` 할당 103.1MiB(FAWE 167.3), 모두 wrong 0 | 채택(측정 기준 갱신) | `be1.vanilla.disk.4401`, `be1.moonrise.disk.4402`, `be1.scalablelux.disk.4403`, `be1.paper.disk.4404` |

## 2026-12-22 `VarBuffer` 페이지·`LightChecks` 공유·`ChunkBatcher` 트림 제거

**결론**. JFR 할당 상위 3개를 줄여 `work` 묶음 전체 합계 정착 시간이 **2832.4ms → 2473.1ms(-359.3ms, -12.7%)** 빨라졌고, `replace 4M` 할당은 220.5MiB → **194.3MiB(-26.3MiB, -11.9%)**, `paste 512k` 할당은 124.7MiB → **113.6MiB(-11.1MiB, -8.9%)** 줄었다(`dense1` 316.0MiB 대비 누적 -121.7MiB, -38.5%). 모든 작업 `wrong=0`.

- **방법**.
  - `BinaryChangeSetCodec`: `VarBuffer`를 64KiB 페이지 버퍼로 교체해 다중 MB 배열 2배 확장 복사를 없애고 페이지별로 바로 스트림에 쓴다.
  - `FabricBulkPlacementHelper`: `LightChecks.add(pos)`에서 `skyPositions`·`blockPositions`를 한 배열로 공유(`sharedSkyBlock`), 개별 추가 시에만 분리해 배열 복사와 `Arrays.equals`를 O(1) 참조 비교로 줄인다.
  - `PackedBatchOperation`·`BatchDataPacker`·`BatchQueueImpl`·`ChunkBatcher`: 유효 길이 `count`를 보존해 이미 섹션 순서인 청크의 `Arrays.copyOf` 트림을 없앤다.
- **작업별 중간값**. `replace 4M` 589.9ms(기준 636.3), `undo replace` 363.8ms(452.6), `sphere r48` 273.6ms(334.0), `undo sphere` 228.6ms(300.3), `paste 512k` 291.9ms(350.7), `undo paste` 217.4ms(229.5).
- **미측정**. Moonrise·ScalableLux, 전체 `all`·`real` 묶음.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `VarBuffer` 64KiB 페이지 + `LightChecks` 공유 배열 + `ChunkBatcher` `count` 보존 | 작업 트리 | 2026-12-22 11:04~11:38 | `work` 묶음, Vanilla DISK, `paged1`(126b0f55)과 번갈아 2회(각 3반복) | 합계 2473.1ms(기준 2832.4, -12.7%), `replace 4M` 할당 194.3MiB(220.5), `paste` 113.6MiB(124.7), wrong 0 | 채택 | 주요 작업 모두 시간·할당 동시 개선 (`alloc2.vanilla.disk.4301/4303` 대 `paged1.vanilla.disk.4302/4304`) |

## 2026-12-22 `BlockChangeTable` 페이지 배열로 할당 줄이기

**결론**. `BlockChangeTable`의 2배 배열 확장 복사를 고정 16,384칸 페이지 배열(`PAGE_SHIFT = 14`)로 바꾸자 `replace 4M terrain` 한 번의 할당이 316.0MiB(331.4MB)에서 222.3MiB(233.2MB)로 **93.7MiB(-29.7%)** 줄었다. `sphere r48`(-5.2MiB), `paste 512k`(-5.3MiB)도 함께 줄었고 틀린 블록은 모두 0이다.

- **방법**. 0번 페이지는 16→64→256→1024→4096→16384로 키우고 이후에는 16,384칸 고정 페이지를 덧붙인다. `Snapshot`도 페이지를 그대로 들고 있어 `BinaryChangeSetCodec`·`ChangeSetImpl`이 병합/평탄화 복사 없이 페이지를 직접 읽고 쓴다.
- **시간**. `replace 4M` 중간값은 `paged1` 1089.8ms(`1045, 1355, 670, 1135[GC 48ms], 1549, 479`), `dense1` 879.0ms(`981, 1406, 652, 986, 762, 777`)로 실행별 변동 폭 안이며, 최단 실행은 `paged1`이 479ms였다. 나머지 작업(`undo replace` 450.8/435.9, `sphere r48` 390.6/373.2, `paste 512k` 403.6/392.3, `undo paste` 290.3/289.3)은 모두 잡음 안이다.
- **미측정**. Moonrise·ScalableLux, 전체 `all`·`real` 묶음.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `BlockChangeTable` 16k 페이지 배열 + 페이지 단위 `Snapshot` | 작업 트리 | 2026-12-22 10:17~10:52 | `work` 묶음, Vanilla DISK, `dense1`(0b9bfce5)과 번갈아 2회(각 3반복) | `replace 4M` 할당 222.3MiB(기준 316.0, -93.7MiB), `sphere` 102.9(108.0), `paste` 123.8(129.2), 시간은 변동 폭 안, wrong 0 | 채택 | 할당 -29.7%, 대량 편집 `Arrays.copyOf` 제거 (`paged1.vanilla.disk.4201/4203` 대 `dense1.vanilla.disk.4202/4204`) |

## 2026-12-22 붙여넣기: 일부만 덮는 섹션을 서버 스레드 밖에서 병합(기각)

**결론**. 일부만 덮는 섹션(256~4095칸)도 서버 스레드 밖에서 기존 `PalettedContainer` 복사본에 병합해 통째로 바꿔 끼우는 시도는 `paste 512k`(+115.5ms, +32%)와 `replace 4M`(+219.5ms, +23%), `sphere r48`(+33.5ms, +11%) 모두 느려졌고 `replace 4M`·`paste 512k`에서 틀린 블록(`wrong`)까지 나와 기각하고 되돌렸다.

- **방법**. `FabricChunkAccessHelper.snapshotSections`로 배치 안의 부족한 섹션 스냅숏을 한 번의 서버 스레드 왕복으로 가져와(`copying` 플래그 미설정), `FabricMixedSectionBuilder`에서 `PalettedContainer.copy()`에 붙일 칸을 `swapUnsafe`로 적용하고 `changed >= 2048`이면 전후 4096칸을 인코딩한 뒤 서버 스레드에서 청크 섹션을 교체(`heightmapsDropped = true; skyDropped = true;`)했다.
- **원인**. 배치마다 서버 스레드 왕복(`srv.submit(...).join()`)과 컨테이너 복사·4096칸 인코딩 비용이 붙고, 서버 스레드에서도 여전히 변경된 칸마다 `ChunkLightProvider.needsLightUpdate`와 청크 전체 높이맵 재구축이 돌아 `sample` 시간 자체가 늘었다(`paste`: 249ms → 364ms). 틀린 블록은 `replace 4M`(17,180칸, 예: `1696 32 1185`의 `water[level=5]`/`1648 48 1232`의 `stone`)과 `paste 512k`(3,195칸, 예: `1772 60 1318`의 `infested_stone`)에서 발생했고 되돌리기는 모두 `wrong=0`이었다.
- **다음 후보**. `BlockChangeTable` 배열 확장 할당 줄이기(치환 1회에 ~130MB), undo의 블록 엔티티 복원 묶기, 안 불러온 청크 region 파일 직접 쓰기.
- **미측정**. Moonrise·ScalableLux, 틀린 블록의 세부 원인 추적(느려져서 기각 확정 후 즉시 되돌림).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 일부만 덮는 섹션(256~4095칸) 스레드 밖 병합 + 통째 교체 | 작업 트리(되돌림) | 2026-12-22 03:23~03:58 | `work` 묶음, Vanilla DISK, `dense1`(0b9bfce5)과 번갈아 2회(각 3반복) | `paste 512k` 472.5ms(기준 357.0, sample 364/249, wrong 3195/0), `replace 4M` 1156.5ms(기준 937.0, wrong 17180/0), `sphere r48` 346.0ms(기준 312.5, wrong 0/0), `undo paste` 239.0ms(기준 268.5) | 기각(되돌림) | 더 느리고(`paste` +32%, `replace` +23%) 틀린 블록 발생 |

## 2026-12-22 붙여넣기: 촘촘한 클립보드와 섹션 순서

**결론**. 512k 붙여넣기 시간은 그대로다(402ms, 같은 시간대 기준 383ms, 잡음 안). 할당은 147MB에서 128MB로 줄었다(FAWE 39MB). 클립보드가 블록마다 맵 항목을 들던 것을 상자 칸마다 정수 하나로 바꿔, 큰 복사본이 차지하는 메모리도 줄었다.

- **방법**. 복사는 상자 칸마다 팔레트 번호 하나를 두는 촘촘한 저장을 쓴다. 붙여넣기는 대상의 16×16×16 섹션 하나씩 칸을 넘긴다. 전에는 해시 순서로 넘겨, 섹션을 통째로 미리 만드는 경로를 한 번도 타지 못했다(JFR 0표본). 이제는 그 경로를 탄다.
- **남은 병목**. JFR로 보면 서버 스레드 표본의 약 60%가 칸 단위 쓰기다. 그 안에서 마인크래프트의 `setBlockState`와 높이맵 갱신이 크다. 상자 가장자리에 걸쳐 일부만 덮는 섹션이 512k 중 약 절반이고, 이 섹션은 아직 칸 하나씩 쓴다. 다음 후보는 일부만 덮는 섹션도 기존 블록과 합쳐 서버 스레드 밖에서 미리 만드는 것이다.
- **미측정**. Moonrise·ScalableLux.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 촘촘한 클립보드 + 섹션 순서 붙여넣기 | 작업 트리 | 2026-12-22 | `work` 묶음, Vanilla DISK, 기준(079f968d)과 번갈아 2회 | 붙여넣기 402ms(기준 383), 할당 128MB(147), 나머지 작업은 잡음 안, 틀린 블록 0 | 채택 | 시간은 같고 메모리가 줄어듦 |

## 2026-12-22 여러 사람 되돌리기 뒤의 되돌리기 속도

**결론**. 다른 사람의 뒤 편집을 남기는 되돌리기(`CMD-HISTORY-03`)를 넣은 뒤 DISK 기록의 되돌리기가 느려졌다(4M 치환 되돌리기 577ms, 기준 434ms). 다른 사람 편집이 있는지 보기 전에 편집 내용을 디스크에서 먼저 읽어, 되돌릴 때 한 번 더 읽었기 때문이다. 다른 사람의 더 새 편집이 있을 때만 내용을 읽게 고친 뒤에는 기준과 측정 잡음 안에서 같다.

- **방법**. 같은 `work` 묶음을 기준 빌드와 번갈아 2회씩(각 3번 반복) 쟀다. 이번 측정은 기계 전체가 이전보다 느렸다(기준 4M 치환 607ms → 826ms). 그래서 같은 시간대의 기준과만 비교한다.
- **미측정**. Moonrise·ScalableLux, 다른 사람의 편집이 겹칠 때(느린 경로)의 되돌리기 시간.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 다른 사람의 더 새 편집이 있을 때만 편집 내용 읽기 | 작업 트리 | 2026-12-22 | `work` 묶음, Vanilla DISK, 기준과 번갈아 2회 | 4M 치환 되돌리기 466ms(기준 479), 구 되돌리기 306(300), 붙여넣기 되돌리기 246(261), 합계 3573(3508), 틀린 블록 0 | 채택 | 기준과 잡음 안에서 같음 |
| 되돌리기 전에 편집 내용을 늘 읽기(e5c13d80) | e5c13d80 | 2026-12-22 | `work` 묶음, Vanilla DISK, 새 빌드 2회와 기준 1회 | 4M 치환 되돌리기 577ms(기준 434), 32k 되돌리기 10~25% 느림 | 고침 | DISK 기록을 두 번 읽음 |

## 2026-12-21 4M 치환의 할당 줄이기

**결론**. 4M 치환 한 번의 할당이 497MB에서 316MB로 줄었다(FAWE 136MB). 정착 시간은 치환·구·붙여넣기 모두 측정 잡음 안에서 그대로다. 이번 측정에서는 두 jar 모두 구 단계에 GC가 끼지 않아, GC가 줄어드는 효과는 확인하지 못했다.

- **방법**. 서버 스레드 밖에서 블록을 읽을 때마다 청크 버전을 박싱된 `Long` 키로 찾던 것을, 마지막 청크 복사본과 그때의 버전 변경 횟수를 함께 기억해 바뀐 것이 없으면 건너뛴다. 블록 엔티티를 찾을 때 읽기마다 새 `BlockPos`를 만들던 것을 스레드마다 하나를 다시 쓴다. 기록 인코더의 버퍼를 칸당 7바이트로 잡아 커지면서 한 번 더 복사하지 않게 한다.
- **남은 할당**. 기록 표의 배열이 두 배씩 커지며 복사되는 것(치환 한 번에 약 130MB), 기록을 디스크에 쓰고 읽는 부호화.
- **미측정**. Moonrise·ScalableLux, 전체 `work` 묶음.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 청크 버전 조회 생략, 블록 엔티티 조회 위치 재사용, 기록 버퍼 크기 | 작업 트리 | 2026-12-21 15:30 | 치환·구·붙여넣기 3회, Vanilla DISK | 치환 할당 316MB(기준 497MB), 정착 660·977·403ms(기준 607·993·397ms), wrong 0 | 채택: 할당 감소, 시간 변화 없음 | `alloc1.vanilla.disk.4014`, `smooth2.vanilla.disk.4015` |

## 2026-12-21 지형 위 구·붙여넣기: 단독 측정과 기각한 두 시도

**결론**. 구와 붙여넣기만 따로 5번씩 돌리면 정착 시간 중간값이 BuildPali 234ms·294ms, FAWE 187ms·165ms다(1.25배, 1.8배). 야간 매트릭스의 1.9배 중 나머지는 바로 앞 단계(4M 치환과 그 되돌리기)가 남긴 상태다. 구 측정 때 힙이 4.7GB였고 GC가 82ms 끼었다. 이번에 시도한 두 방법은 빨라지지 않아 되돌렸다.

- **원인 분석**. 구는 편집 자체(큐가 빌 때까지) 약 130ms, 그 뒤 Vanilla 조명 엔진이 약 100ms 더 돈다. 붙여넣기는 51만 칸이 칸마다 객체로 세션을 지나 한 번에 약 150MB를 할당한다(FAWE 39MB). 4M 치환은 500MB를 할당한다(FAWE 136MB).
- **미측정**. Moonrise·ScalableLux, 전체 `work` 묶음 안에서의 값.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 구간 쓰기에서 높이맵 갱신을 기둥마다 한 번으로 묶기 | 작업 트리(되돌림) | 2026-12-21 13:20 | 구·붙여넣기만 5회, Vanilla DISK | 구 중간값 235ms(기준 232ms), 붙여넣기 290ms(기준 286ms) | 기각: 차이 없음 | `write1.vanilla.disk.4007`, `smooth2.vanilla.disk.4008` |
| 블록 엔티티 없는 클립보드를 청크 기둥별 묶음으로 바로 제출 | 작업 트리(되돌림) | 2026-12-21 14:10 | 붙여넣기만 5회, Vanilla DISK | 중간값 337ms(기준 294ms), 할당 110MB(기준 150MB), wrong 0 | 기각: 느려짐 | `paste1.vanilla.disk.4011`, `smooth2.vanilla.disk.4012` |
| FAWE 단독 측정 | Paper+FAWE | 2026-12-21 13:35 | 구·붙여넣기만 5회 | 구 중간값 187ms, 붙여넣기 165ms | 비교 대상 | `night.paper.disk.4009` |
| 4M 치환을 앞에 두고 측정 | c07f0774 | 2026-12-21 13:45 | 치환·구·붙여넣기 3회, Vanilla DISK | 구 474·231ms, 붙여넣기 397·277ms(3회째는 잘림) | 참고 | `profile.vanilla.disk.4010` |

## 2026-12-21 다듬기: 테두리 미리 읽기, 블록 분류표, 거리장 병렬 계산

**결론**. `real`의 다듬기(96×81×25, 4회)만 따로 5번씩 돌린 정착 시간 중간값이 329ms(이전 jar)에서 276ms(테두리·분류표), 160ms(병렬 계산)로 줄었다. 같은 조건의 FAWE `//smooth 4`는 189ms다. 결과 블록은 그대로다(wrong 0, 단일 코어와 다중 코어의 거리장·법선·Taubin 결과가 비트 단위로 같음을 `SmoothingFieldParallelTest`로 확인).

- **원인**. 다듬기는 선택보다 사방 3칸 더 읽는데 명령은 선택만 미리 읽어, 미리 읽지 않은 섹션의 칸마다 서버 스레드를 왕복했다. 그 뒤 프로파일(JFR)에서 남은 시간은 거의 전부 격자 전체에 대한 거리 변환·상자 흐림·법선 계산이었다.
- **방법**. 명령이 테두리까지 미리 읽는다. 블록 종류와 재료 순위를 서로 다른 블록마다 한 번만 정한다(이웃마다 문자열 키를 만들던 것). 매 회차 다시 계산하던 법선을 앞 회차의 거칠기 계산에서 이어 쓴다. 거리 변환·흐림·법선·Taubin을 x(또는 y) 판 단위로 모든 코어에 나눈다(각 판은 자기 칸만 씀). 거칠기 합은 더하는 순서를 바꾸지 않으려고 순차로 둔다.
- **주의**. 첫 실행은 JIT가 차기 전이라 836ms이고 한 틱이 102ms 걸렸다. 이후 실행에는 틱 끊김이 없다.
- **측정 조건 차이**. 이 표는 다듬기만 따로 돌린 값이라, 앞 작업의 조명이 남아 있던 야간 매트릭스 값(Vanilla 875ms)과 직접 비교하지 않는다.
- **미측정**. Moonrise·ScalableLux, 전체 `real` 묶음 안에서의 값, 높이맵 모드.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 이전 jar(기준) | 90ca9582 | 2026-12-21 12:10 | 다듬기만 5회, Vanilla DISK | 중간값 329ms(637, 372, 329, 284, 242) | 기준 | `night.vanilla.disk.4002` |
| 테두리 미리 읽기 + 블록 분류표 | 작업 트리 | 2026-12-21 12:05 | 다듬기만 5회, Vanilla DISK | 중간값 276ms(495, 323, 276, 181, 185) | 채택 | `smooth1.vanilla.disk.4001` |
| + 거리장 병렬 계산, 법선 재사용 | 작업 트리 | 2026-12-21 12:45 | 다듬기만 5회, Vanilla DISK | 중간값 160ms(836, 297, 160, 117, 159) | 채택 | `smooth2.vanilla.disk.4004` |
| FAWE `//smooth 4` | Paper+FAWE | 2026-12-21 12:50 | 다듬기만 5회 | 중간값 189ms(189, 92, 232, 171, 201) | 비교 대상 | `night.paper.disk.4005` |

## 2026-12-21 야간 전체 매트릭스(all·work 5회, real 3회)

**결론**. 정착 시간 중간값을 FAWE와 비교한 기하 평균(BuildPali/FAWE, 1보다 작으면 BuildPali가 빠름):

| 묶음 | Vanilla | Moonrise | ScalableLux |
|---|---:|---:|---:|
| `all`(12작업) | 0.67 | 0.63 | 1.07 |
| `work`(16작업) | 1.16 | 1.04 | 1.88 |
| `real`(18작업) | 0.95 | 1.02 | 2.16 |

되돌리기와 큰 상자 설정은 앞서지만, 지형 위 붙여넣기·구(1.6~1.9배), 섞인 블록 4M 설정(1.5배), 먼 지형 12M 바꾸기(1.5~1.7배), 쌓기(1.7~1.9배), 다듬기(4.4~4.6배)는 뒤진다. 다듬기가 가장 큰 격차다.

- **조건**. Java 21, 커밋 90ca9582의 jar, DISK 이력, Paper+FAWE(디스크 이력, 조명 모드 1), 같은 시드의 새 월드, 봇 1, 시야 10, 플랫폼 순서를 회차마다 돌림. 04:00~09:54.
- **확인 항목**. 모든 줄에서 wrong, 내용물, 바깥 껍질. `all`·`work` 40회는 모두 통과. Moonrise 청크 오류는 0회(이전 128회 중 40회, 방향 표 수정 뒤).
- **실패한 실행**. `real`의 Vanilla 3003, ScalableLux 3002·3003이 확인에서 멈췄다. 틀린 칸은 모두 마을 참나무 문의 `open` 상태(문 두 짝씩, 두 위치)로, 주민이 스냅숏과 확인 사이에 문을 여닫은 것이다. 편집 결함이 아니므로 확인 규칙은 그대로 두고, 준비 단계에서 문을 쓰는 몹(주민, 좀비, 좀비 주민, 철 골렘)을 양쪽 엔진 모두 없애게 고쳤다. 이 때문에 `real` 표본 수는 Vanilla 2, ScalableLux 1, Moonrise·FAWE 3이다.
- **FAWE 확인 실패**. 덮기(410칸, 앞 기록과 같은 기둥)와 붓 획은 3회 모두 FAWE 쪽 확인 실패로 기록했다(checkFailed).
- **다듬기 원인 후보(코드 읽기, 미측정)**. 다듬기는 선택보다 사방 3칸 더 읽는데 명령은 선택만 미리 읽는다. 미리 읽지 않은 섹션의 칸은 칸마다 서버 스레드를 왕복한다(벤치 상자에서 약 3,200칸). 명령이 이 테두리까지 미리 읽게 고쳤고, 효과는 다음 측정에서 본다.
- **미측정**. 다듬기 수정의 효과, `real`의 3회 미만 조합, 통합 서버.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 야간 전체 매트릭스(BuildPali 3플랫폼 / FAWE, 정착 시간 중간값) | 90ca9582 | 2026-12-21 04:00~09:54 | `all`·`work` 5회, `real` 3회 | 기하 평균 Vanilla 0.67 / 1.16 / 0.95, Moonrise 0.63 / 1.04 / 1.02, ScalableLux 1.07 / 1.88 / 2.16 (`all` / `work` / `real`) | 기준선 | `$TEMP/bp-light-20261218/night.*.json`, 집계 스크립트 결과 |

## 2026-12-21 `real` 묶음 추가(시험 실행)

**결론**. 실제 서버 작업에 가까운 `real` 묶음을 더했다. 내용물 상자 위 설정, 물 바꾸기, 안 불러온 먼 지형 12M 바꾸기, 벽, 속 빈 원기둥, 덮기, 다듬기, 쌓기, 붓 획 20번이며 각각 되돌리기가 뒤따른다. 아래 수치는 엔진마다 1회인 시험 실행이라 판단에 쓰지 않는다. 판단은 밤 매트릭스(3회 번갈아)로 한다.

- **조건**. Java 21.0.13, Vanilla DISK 대 Paper+FAWE(디스크 이력, 조명 모드 1), 같은 시드의 새 월드, 봇 1, 시야 10.
- **확인 항목**. 모든 줄에서 wrong, 상자 안 상자·화로 내용물(wrongContents), 상자 밖 한 칸 껍질(wrongOutside), 이력 바이트, 시작 때 불러와 있던 청크 수(먼 지형은 0이어야 함)를 잰다.
- **정의 차이**. BuildPali의 `hollow=true` 원기둥은 위아래 뚜껑을 남기고 `//hcyl`은 남기지 않는다. 각자 자기 모양으로 확인하고, BuildPali는 뚜껑 블록을 더 쓰는 시간까지 잰다. 덮기는 FAWE가 눈 층·풀·잎을 땅으로 보지 않아, 준비 단계에서 덮기 상자의 잎·통나무·대체 가능 블록·꽃·묘목을 비워 맨땅에서 잰다.
- **FAWE 덮기 결과**. 맨땅에서도 4,896 기둥 중 약 205 기둥에서 꼭대기 위가 아니라 그 아래 빈 굴(예: 꼭대기 y=123인 기둥의 y=107)에 돌을 놓는다(410칸, 두 번 다 같음). 확인 규칙을 넓히지 않고 FAWE 줄은 `checkFailed`로 그대로 기록한다.
- **시험 중 고친 측정 결함**. 25M 먼 지형 스냅숏이 서버 스레드에서 청크를 하나씩 불러 봇이 끊겼다(먼 지형을 432×64×432로 줄이고 강제 로드로 먼저 불러 둠). 256블록 타일이 청크 경계에서 시작하지 않아 17×17 청크가 되어 forceload가 거절했다. 막 생성된 청크의 용암·물이 스냅숏 뒤에 흘러 틀린 블록으로 잡혔다(준비 단계에서 60초 둠). 붓 획 확인 규칙이 `minecraft:stone`의 콜론에서 잘렸다. 여러 번 되돌리기가 편집 단계로 보내져 끝나지 않았다.
- **미측정**. Moonrise·ScalableLux, 3회 이상 반복, 통합 서버.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `real` 묶음 시험 실행(BuildPali / FAWE, 정착 시간) | 5828db00 + 작업 트리 | 2026-12-21 00:30~02:50 | `real` 각 1회 | 내용물 위 설정 295k 1688 / 1878ms, 물 바꾸기 431 / 1127, 먼 지형 12M 1594 / 1807, 벽 134 / 338, 속 빈 원기둥 288(뚜껑 포함) / 216, 덮기 157 / 179(FAWE wrong 410), 다듬기 575 / 122, 쌓기 251 / 186, 붓 획 2144 / 2153; BuildPali wrong 0 | 측정 도구 채택 | 시험 1회라 속도 판단 안 함. 다듬기는 FAWE보다 4.7배 느려 다음 병목 후보 |

## 2026-12-20 부분 채우기 섹션마다 새 블록 컨테이너

**결론**. 빠른 부분 채우기가 공유 견본의 `copy()`를 섹션에 넣고 있었다. 사본의 팔레트는 원본을 크기 변경 대상으로 기억해, 나중 편집이 그 섹션에 17번째 블록 종류를 넣으면 틀린 블록이 저장됐다(`PartialSectionContainerTest`). 섹션마다 컨테이너를 새로 만들게 고쳤고, 정확성 수정이라 속도와 상관없이 채택한다. 3 대 3에서 눈에 띄는 비용은 없었다.

- **조건**. Java 21.0.13, Vanilla DISK, `work` 묶음, develop(f5e0e838) 3회 대 새 빌드 3회 번갈아.
- **잡음**. 새 빌드 3회차는 이 수정과 상관없는 작업(구 r48 653 / 420ms)까지 모두 느렸다. 같은 시간대의 다른 부하로 보고 1·2회차로 판단했다.
- **미측정**. Moonrise·ScalableLux, 통합 서버(싱글플레이).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 부분 채우기 섹션의 컨테이너를 공유 견본 사본 대신 새로 만들기 | 작업 트리 | 2026-12-20 22:50~23:30 | `work` 묶음 3 대 3 | 바꾸기 4M [638, 988, 610] / [678, 839, 1015]ms, 되돌리기 416 / 450, 구 r48 [423, 420, 475] / [418, 420, 653], 붙여넣기 345 / 385, 32k 설정 85 / 96; wrong 0 | 채택 | 틀린 블록을 남기는 결함 수정이고, 1·2회차 차이는 회차 사이 폭 안이다 |

## 2026-12-20 섹션 일부 교체를 섹션 통째 쓰기로(채택 안 함)

**결론**. 빠른 편집이 섹션의 일부(2048칸 이상)를 바꿀 때 작업 스레드가 청크 사본으로 새 섹션을 미리 만들어 통째로 바꿔 끼우게 했다. 그러면 바꾸기의 이력도 섹션 단위가 되어 되돌리기도 통째 쓰기로 간다. 바꾸기 4M이 1088 → 1387ms로 느려지고(최대 틱 16.0 → 22.2ms), 되돌리기는 721 → 740ms로 그대로인데 클라이언트로 보낸 양이 899 → 1362KB로 늘어 되돌렸다.

- **조건**. Java 21.0.13, Vanilla DISK, `work` 묶음, develop(f5e0e838) 3회 대 새 빌드 3회 번갈아.
- **같이 찾은 결함**. 둘 다 이 측정의 완료 검사(wrong)가 잡았고, 경로를 되돌린 뒤에도 고친 채로 남긴다.
  - 섹션을 통째로 되돌릴 때 동굴 공기·공허 공기가 일반 공기로 돌아왔다(섹션 채우기의 되돌리기에도 있던 결함). `edit.section_fill_undo`가 이제 이것을 확인한다.
  - 작업 스레드의 배치 준비가 예외를 던지면 그 배치가 쓰이지 않고 사라졌다. 이제 준비 없이 칸 단위로 쓴다.
- **미측정**. Moonrise·ScalableLux, 통합 서버(싱글플레이).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 섹션 일부(2048칸 이상) 교체를 작업 스레드에서 새 섹션으로 만들어 통째로 바꿔 끼우기 | 작업 트리 | 2026-12-20 21:40~22:20 | `work` 묶음 3 대 3 | 바꾸기 4M 1088 → 1387ms, 되돌리기 721 → 740, 구 r48 646 → 682, 구 되돌리기 448 → 484, 붙여넣기 545 → 575, 붙여넣기 되돌리기 307 → 252, 32k 설정 90 → 89, 32k 되돌리기 84 → 83; 바꾸기 되돌리기 전송량 899 → 1362KB; wrong 0 | 채택 안 함 | 목표였던 바꾸기·되돌리기가 빨라지지 않았고 바꾸기는 모든 회차에서 느리다 |

## 2026-12-20 틱 사이 빈 시간에 작은 편집 바로 쓰기

**결론**. 지형 안 32k 설정은 명령 후 1.4ms에 배치가 준비됐지만, 쓰기는 틱 끝 펌프까지 27~47ms를 기다렸다(임시 시간 표시로 확인). 작업 스레드가 배치를 넘길 때 서버가 틱 사이에서 쉬고 있으면 서버 작업으로 바로 펌프하고, 틱 끝 예약과 둘 중 먼저 도는 쪽이 한 번만 쓰게 했다. 시간 한도는 그 틱의 편집 예산을 그대로 나눠 쓴다. 예산이 떨어져 다시 거는 펌프는 틱 끝에만 건다(바로 걸면 같은 빈 시간에 계속 돈다). 32k 설정 중앙값이 134.4 → 88.0ms로 내려가 FAWE 범위(68~151ms) 안에 들었다.

- **조건**. Java 21.0.13, Vanilla DISK, `work` 묶음, develop(6b7c98c3) 3회 대 새 빌드 3회 번갈아.
- **틱 시간**. 40ms를 넘은 틱은 두 빌드 모두 회마다 0~1번, 같은 자리(32k 설정 #4 또는 그 되돌리기)에서 나왔다.
- **미측정**. Moonrise·ScalableLux, 통합 서버(싱글플레이), FAWE 같은 시간대 재측정.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 작업 스레드가 넘긴 배치를 틱 사이 빈 시간에 바로 펌프 | 작업 트리 | 2026-12-20 17:00~18:00 | `work` 묶음 3 대 3 | 32k 설정 134.4 → 88.0ms(15개씩), 32k 되돌리기 84.8 → 85.1, 바꾸기 4M 1168 → 1177, 되돌리기 746 → 766, 구 r48 746 → 690, 구 되돌리기 467 → 389, 붙여넣기 553 → 534, 붙여넣기 되돌리기 292 → 304; wrong 0 | 채택 | 32k 설정이 모든 회차에서 낮고, 나머지 차이는 회차 사이 폭 안이다 |

## 2026-12-20 이력 파일의 낱칸 변경을 가변 길이로 한 번에 읽고 쓰기

**결론**. 지형 안 바꾸기 4M 되돌리기는 시작 후 206ms를 DISK 이력 파일 읽기에 썼다. 바꾸기는 낱칸 변경 약 267만 개를 기록하고, 칸마다 위치 8바이트와 블록 번호 4바이트 두 개(압축 전 약 43MB)를 스트림 호출 하나씩으로 쓰고 읽었다. 위치는 앞 칸과의 차이, 블록 번호와 함께 가변 길이 정수로 바꿔 한 덩어리 바이트로 쓰고 읽는다. 이력 파일은 같은 실행 안에서만 다시 읽으므로 형식 판을 2로 올리고 옛 판은 읽지 않는다.

- **조건**. Java 21.0.13, Vanilla DISK, `work` 묶음, 이전 빌드 2fcbdc7d 5회 대 새 빌드 6회 번갈아. 이전 빌드 한 회는 월드 준비 중 RCON 연결이 두 번 끊겨(측정 전) 다른 회차 번호로 다시 돌렸다.
- **붙여넣기 512k**. 처음 세 쌍은 새 빌드가 높았고(486·514·558 대 638·709·785·827ms) 뒤 두 쌍은 비슷했다(647 대 635, 463 대 501). 이 변경은 붙여넣기 경로를 바꾸지 않으므로 순서·시간대 잡음으로 보지만 원인은 확인하지 않았다.
- **미측정**. Moonrise·ScalableLux, HYBRID 모드(같은 코덱을 씀), 파일 크기 비교.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 낱칸 변경을 가변 길이 한 덩어리로 쓰고 읽기 | 작업 트리 | 2026-12-20 | `work` 묶음 5 대 6 | 바꾸기 되돌리기 중앙값 840 → 689ms(쌍마다 낮음), 붙여넣기 되돌리기 348 → 292, 붙여넣기 514 → 674(뒤 두 쌍은 비슷), 합 중앙값 5145 → 5144; wrong 0 | 채택 | 되돌리기가 모든 쌍에서 낮고, 붙여넣기 차이는 쌍마다 일관되지 않음 |

## 2026-12-20 블록 엔티티 복원에서 옛 버전 변환 빼기

**결론**. 지형 안 구 되돌리기가 느린 까닭은 빛이 아니라 블록 엔티티 몇 개였다. 버전 표시가 없는 블록 엔티티 데이터를 1.20.4 것으로 보고, 이력·클립보드에서 되돌리는 모든 블록 엔티티에 1.20.4→1.21.1 데이터 변환(DFU)을 돌렸다. 종류별 첫 변환이 서버 스레드에서 스컬크 감지기 206ms, 스포너 82ms 걸렸다. 표시가 없고 옛 키(Text1~4, 아이템 `Count`/`tag`)도 없는 데이터는 현재 버전으로 보고, 파일 읽기(스키매틱·리터매티카·구조물)는 파일의 데이터 버전을 블록 엔티티마다 찍는다(없으면 전처럼 1.20.4). 현재 버전 상자·스포너 데이터는 변환해도 바뀌지 않음을 확인했으므로 이전 동작은 데이터를 망가뜨리지 않고 시간만 썼다.

- **찾은 방법**. JFR 샘플에는 서버 스레드가 거의 안 보였다. 단계별 시각 기록으로 좁혔다: 되돌리기의 `flush` 466ms → 드레인 한 번 283ms → 8192블록 쓰기 한 번 265ms → 대체 경로의 블록 엔티티 한 칸 240ms → `LegacyNbtFixer.fixBlockEntity` 206ms.
- **조건**. Java 21.0.13, Vanilla DISK, `work` 묶음, 3 대 3 번갈아(같은 시간대). 이 시간대는 장비가 느려 모든 작업이 아침 매트릭스보다 높다. 이전 빌드는 487dae76(`hist.jar`).
- **미측정**. Moonrise·ScalableLux, `all` 묶음(블록 엔티티 없음), 옛 파일 붙여넣기의 실제 게임 확인.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 표시 없는 블록 엔티티 데이터를 현재 버전으로 보기 | 작업 트리 | 2026-12-20 | `work` 묶음 3 대 3 | 구 r48 되돌리기 780·800·864 → 437·518·422ms, 나머지 작업은 잡음 안(합 5466·5267·5954 → 5239·5277·5092); wrong 0 | 채택 | 구 되돌리기 범위가 겹치지 않음 |

## 2026-12-20 487dae76 이후 전체 플랫폼 매트릭스

**결론**. 공기 속 상자 편집(`all`)은 BuildPali가 앞서고, 지형 안 편집(`work`)은 FAWE가 앞선다. `all` 12작업 합 중앙값은 Vanilla 4.74초, Moonrise 4.68초, ScalableLux 7.67초, Paper+FAWE 6.95초다. `work` 16작업 합은 Vanilla 3.98초, Moonrise 3.70초, ScalableLux 5.29초, FAWE 2.61초다. 바로 앞 기록의 "바꾸기 4M이 FAWE보다 빠름"은 틀렸다. FAWE의 바꾸기 4M은 같은 조건 3회에서 458~490ms(중앙값 466)였고, 앞 기록의 902~969ms는 1~2회짜리 이전 측정이었다.

- **조건**. Java 21.0.13, BuildPali 487dae76 코드(빌드 `hist.jar`), 엔진마다 DISK 이력, Paper+FAWE는 디스크 이력·빛 모드 1. 묶음마다 4플랫폼을 3바퀴, 바퀴마다 순서를 돌림. 모든 실행 wrong 0, 전체 검사 통과. Moonrise `all` 2번째 실행은 RCON 연결 끊김으로 한 번 실패해 다시 돌렸다(결과 오류 아님).
- **`work`에서 FAWE와의 차이가 큰 작업(중앙값, BuildPali Vanilla / FAWE)**. 구 r48 되돌리기 616 / 168ms, 구 r48 503 / 277ms, 바꾸기 4M 634 / 466ms, 되돌리기 608 / 441ms, 붙여넣기 512k 341 / 241ms, 32k 설정 115~146 / 68~151ms.
- **`all`에서 지는 작업**. 섞인 채우기 4M 592 / 489ms, 9.8M 정렬 채우기 553 / 431ms. 나머지 10작업은 BuildPali가 낮다.
- **p99 MSPT 최댓값(3회)**. `all`: Vanilla 22.7~28.0, Moonrise 6.9~10.4, ScalableLux 23.4~44.7, FAWE 36.2~56.6. `work`: Vanilla 14.5~52.6, Moonrise 7.1~8.5, ScalableLux 16.9~53.3, FAWE 27.4~30.5.
- **ScalableLux**. `all` 첫 바퀴가 19.6초로 튀었다(첫 작업 2.8초, 되돌리기 8.0초). 나머지 두 바퀴는 6.7·7.7초.
- **미측정**. HYBRID·MEMORY 모드, Java 25 보조 줄.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 전체 매트릭스(변경 없음) | 487dae76 | 2026-12-20 | `all`·`work` × Vanilla·Moonrise·ScalableLux·FAWE, 각 3회 | `all` 합 4739·4678·7672·6949ms, `work` 합 3980·3698·5288·2612ms; wrong 0 | 기준 | 다음 병목 선택용 |

## 2026-12-20 DISK 이력 파일을 백그라운드에서 쓰기

**결론**. 지형 안 편집의 꼬리(쓰기가 끝난 뒤 작업이 끝날 때까지 바꾸기 4M에서 약 400ms)는 DISK 이력 파일 쓰기였다. 기록하는 스레드가 변경 전체를 압축해 파일에 쓴 다음에야 명령이 끝났다. 압축은 네이티브 코드라 CPU 샘플에 보이지 않았고, 단계별 시각 기록(배치 완료 696ms, 명령 결과 1101ms)으로 찾았다. 파일 쓰기를 이력 전용 스레드로 옮기고, 쓰는 동안 되돌리기는 메모리의 사본을 쓴다. 이력은 그대로 디스크에 남는다.

- **조건**. Java 21.0.13, Vanilla DISK, `work` 묶음, 3 대 3, 순서 돌림. 이전 빌드는 d661669a.
- **FAWE와 비교(같은 묶음, 이전 측정 1~2회)**. 이 비교는 틀렸다(바로 위 매트릭스에서 FAWE 바꾸기 4M 458~490ms). 바꾸기 4M BuildPali 623~664 / FAWE 902~969ms, 구 r48 390~496 / 306~336ms, 붙여넣기 512k 310~342 / 203~234ms.
- **미측정**. `all` 묶음(공기 속) 다시 재기, Moonrise·ScalableLux, HYBRID·MEMORY 모드(이 변경은 DISK에만 해당).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| DISK 이력 파일을 이력 스레드에서 쓰기 | 작업 트리 | 2026-12-20 | `work` 묶음 3 대 3 | 바꾸기 4M 985·1030·1039 → 664·626·623ms, 되돌리기 616·610·630 → 587·571·597, 구 r48 506·574·513 → 390·425·496, 붙여넣기 512k 499·453·477 → 342·310·333, 되돌리기 295·319·330 → 264·221·199; wrong 0 | 채택 | 모든 큰 작업에서 새 빌드가 낮음 |

## 2026-12-20 지형 안 편집 병목

**결론**. 지형 안 붙여넣기에서 서버 스레드 시간 대부분이 `#clipboard` 패턴용으로 클립보드 전체를 표로 옮기는 데 쓰였다. 패턴을 실제로 읽을 때만 옮기도록 바꿔 512k 붙여넣기가 빨라졌다. 바꾸기 4M은 칸마다 읽는 대신 섹션 팔레트로 한 번씩 판단해도 빨라지지 않아 되돌렸다. 읽기는 서버 쓰기와 동시에 돌고, 시간을 정하는 것은 서버 스레드 쓰기(16틱에 걸침)다.

- **조건**. Java 21.0.13, Vanilla DISK, `work` 묶음, 3 대 3, 순서 돌림. 프로파일은 JFR 실행 1회(작업 창별 샘플).
- **프로파일(한 번)**. 바꾸기 4M: 서버 스레드 38, 읽기 스레드 30 샘플(칸별 블록 읽기, 블록 이름 비교). 구 r48: 명령 253ms, 조명이 끝날 때까지 549ms. 붙여넣기 512k: 서버 스레드 39 샘플 중 약 30이 클립보드 표 만들기.
- **미측정**. Moonrise·ScalableLux, 섹션 팔레트 경로가 게임 안에서 실제로 탔는지(JUnit에서는 탐), 바꾸기의 서버 쓰기 쪽 개선.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `#clipboard` 표를 처음 읽을 때 만들기 | 작업 트리 | 2026-12-20 | 붙여넣기 512k | 이전 789·516·562 / 740·912·859, 새 582·487·502 / 525·550·540ms; wrong 0 | 채택 | 두 A/B 모두 새 빌드 중앙값이 낮음 |
| 바꾸기를 섹션 팔레트 단위로 판단(`WorldAccess` 섹션 스냅숏) | 작업 트리 | 2026-12-20 | 바꾸기 4M | 이전 1631·1555·1525, 새 1604·1630·1762ms; wrong 0 | 기각(되돌림) | 차이 없음, 병목은 서버 쓰기 |

## 2026-12-20 둥근 도형 SDF 규칙 전환

**결론**. 둥근 도형을 한 규칙(블록 중심이 반지름+0.5 안이면 채움)으로 바꾼 뒤 FAWE와 블록 수가 같아졌다(반지름 8: 2,553, 반지름 48: 477,921; 바꾸기 전 BuildPali는 2,109와 462,781). 새 jar는 칸마다 정확한 구 검사를 틀린 블록 0으로 통과했다. 2 대 2 실행에서 구 작업 시간 차이는 실행 사이 흔들림보다 작아 판단할 수 없다.

- **조건**. Java 21.0.13, Vanilla DISK, `work` 묶음, 이전 빌드(5b5579c1 + 작업 트리, 구 검사는 가장자리 한 칸 허용) 대 새 빌드(작업 트리), 이전·새·새·이전 순서.
- **미측정**. 5회 이상 반복, Moonrise·ScalableLux, 도형 생성 시간만 따로 잰 값.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 블록 수 확인 | 5b5579c1 | 2026-12-20 | 빈 공기 속 `sphere stone 8`, `48` 한 번씩 | FAWE 2,553 / 477,921, BuildPali 2,109 / 462,781 | 기준 | 상자 전체 칸 수 − 돌이 아닌 칸 수 |
| SDF 규칙(반지름+0.5) | 작업 트리 | 2026-12-20 | `work` 묶음 2 대 2 | 구 r48 545·700 대 782·463ms, 되돌리기 598·960 대 1150·687ms, 바꾸기 4M 1422·1592 대 1681·1101ms; 새 빌드 wrong 0 | 채택(동작 변경, 속도 판단 보류) | 실행 사이 흔들림이 차이보다 큼 |

## 2026-12-19 Moonrise·ScalableLux에서 본 섞인 채우기 개선

**결론**. 무작위 섞인 채우기를 모든 코어에서 만드는 변경(3d2ba4e5)은 Moonrise와 ScalableLux에서도 섞인 설정을 줄였다. 비정렬 지붕 변경(9933d5f6)은 Vanilla 조명에만 쓰이므로 두 플랫폼의 비정렬 설정은 그대로다. Moonrise의 12작업 합은 6.32초에서 5.81초로 줄었다.

- **조건**. Java 21.0.13, DISK, ec8db7fb 대 9933d5f6, 번갈아 실행.
- **실패 실행**. Moonrise는 실행의 절반가량이 Moonrise 자체 청크 생성 오류(구조물 생성 중 `class_2350.ordinal` NPE, 스택에 BuildPali 없음)로 죽었다. 두 jar 모두에서 나왔고, 다시 돌려 통과한 실행만 썼다.
- **미측정**. 두 플랫폼의 `work` 묶음.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 섞인 채우기 모든 코어 생성 | ec8db7fb → 9933d5f6 | 2026-12-19 22:00~2026-12-20 01:30 | Moonrise 5 대 4회 | 섞인 설정 중앙값 1378 → 951ms, 12작업 합 6.32 → 5.81초, wrong 0 | 채택(이미 반영) | 실행별 섞인 설정 916~1456 대 651~1003ms |
| 섞인 채우기 모든 코어 생성 | ec8db7fb → 9933d5f6 | 2026-12-19 22:00~23:30 | ScalableLux 3 대 3회 | 섞인 설정 중앙값 1623 → 1390ms, wrong 0. 합은 ScalableLux 자체 편차가 커서(11~20초) 비교하지 않음 | 채택(이미 반영) | 비정렬 설정은 바뀐 코드를 지나지 않음 |

## 2026-12-20 지형 안 편집 묶음(work) 첫 시험

**결론**. 새 `work` 묶음을 BuildPali(Vanilla)와 FAWE에서 한 번씩 돌렸다. 두 쪽 모두 모든 작업이 검사를 통과했다(바꾸기는 원래 블록에서 돌만 흙으로, 구는 안쪽 r-1까지 돌·바깥 r+1부터 원래 블록, 붙여넣기는 원본 상자와 칸마다 같음, 되돌리기는 원래 블록과 칸마다 같음). 첫 시험에서 무작위 틱(잔디 번짐, 자수정 싹 자람)이 두 엔진 모두에서 몇 칸을 바꿔 `randomTickSpeed 0`을 넣었다. 지형 안 큰 작업에서 BuildPali가 크게 뒤진다: 아래 숫자는 1회씩이라 판단 근거가 아니라 다음 작업의 방향이다.

- **조건**. Java 21.0.13, Vanilla DISK 대 Paper+FAWE, 각 1회, `randomTickSpeed 0`.
- **실패 실행**. 무작위 틱이 켜진 첫 두 시험(블록 2~6칸 차이)은 버렸다.
- **미측정**. 반복 횟수, Moonrise·ScalableLux, 원인 분석.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| `work` 묶음 시험 | d48e6713 + 작업 트리 | 2026-12-20 00:10~00:30 | BuildPali Vanilla DISK 1회, FAWE 1회 | 바꾸기 4M 1550 대 969ms, 되돌리기 861 대 781ms, 구 820 대 336ms, 되돌리기 943 대 445ms, 붙여넣기 512k 915 대 234ms, 되돌리기 369 대 207ms, 32k 설정 110~139 대 83~181ms | 기준 | 1회씩, 방향만 |

## 2026-12-19 섞인 채우기의 남은 시간 내역과 기각한 두 시도

**결론**. 패턴 생성을 병렬로 바꾼 뒤 섞인 채우기(4M, 돌·조약돌)의 작업 시간은 두 직렬 단계가 거의 같은 몫으로 나눈다. 배치 작업 스레드가 칸마다 위치·ID 배열(칸당 12바이트)을 섹션으로 바꾸는 데 약 245ms, 서버 스레드가 그 섹션을 넣는 데 약 224ms(배치 500개, 배치당 약 0.45ms)이고 둘이 겹쳐 작업은 약 490ms에 끝난다(진단 로그, 1회). 두 단계 모두 칸 수에 비례하므로, 다음 후보는 위치·ID 배열 없이 섹션 단위 팔레트 인덱스로 넘기는 경로다. 배치 형식과 쓰기 경로를 함께 바꾸는 큰 변경이라 승인 후 진행한다.

- **조건**. Java 21.0.13, Vanilla DISK, 진단 로그를 넣은 빌드로 1회씩. 진단 로그는 모두 되돌렸다.
- **미측정**. 섹션 단위 경로의 실제 이득.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 배치 준비를 공용 풀에서 병렬로, 순서는 유지 | 9933d5f6 + 작업 트리 | 2026-12-19 21:58~22:20 | Vanilla DISK 진단 1회씩 | 작업 486 → 533~620ms, CPU 사용자 시간 2.8 → 5.7초 | 기각 | 준비 하나가 혼자일 때 0.45ms에서 15개 동시일 때 약 10ms로 느려져 처리량이 그대로 |
| 섹션을 팔레트 인덱스로 한 번에 묶기(병목이 바뀐 뒤 재시도) | 9933d5f6 + 작업 트리 | 2026-12-19 22:22~22:25 | Vanilla DISK 진단 1회 | 작업 스레드 바쁜 시간 245ms(전과 같음) | 기각 | 비용이 칸마다 배열을 읽는 루프에 있어 묶는 방식은 영향 없음 |

## 2026-12-19 부분 섹션 지붕도 그늘 0 처리에 넣기(바닐라)

**결론**. 섹션 경계에 맞지 않는 상자는 가장자리 청크에 온전한 불투명 섹션이 없어, 그늘 0 처리(`SkyShadowPrezero`)에서 빠지고 부분 섹션의 면 셀마다 바닐라 검사를 받았다(프로파일: 빛 스레드가 대부분 바닐라 감소). 빈 공기 위에 불투명 상자를 놓은 부분 섹션의 청크도 지붕 청크로 표시(`VanillaBulkRelighter.markRoofChunk`)하고, 그 플러시의 미룬 검사가 모두 이런 지붕 면이면 영역 안 표면 아래 칸의 검사를 건너뛴다. 그 칸은 0으로 지워지고 영역 경계에서 감소가 걸리므로 자기 검사가 바꿀 것이 없다.

- **정확성**. 빛 진실 검사 6/6 일치(정렬, 비정렬, 발광 블록 옆 비정렬 상자의 설정·되돌리기). 다른 종류의 검사(제거, 블록 빛, 칸 단위)가 하나라도 섞이면 거르지 않는다. 표면 위 칸과 표면을 모르는 칸은 검사를 유지한다. 블록 검사 오차 0.
- **조건**. Java 21.0.13, Vanilla DISK, 3회씩 교대(rf.jar = 3d2ba4e5 대 작업 트리). 이 시간대는 기계 상태가 바뀌어 앞 항목들보다 모든 실행이 빠르다(HEAD 12작업 합 6.67 → 4.87초), 그래서 Paper도 같은 시간대에 다시 쟀다.
- **실패 실행**. 없음. Paper 1회(idle.paper.default.9)는 측정 중 빌드가 돌아 버렸다.
- **미측정**. 지형에 닿는 비정렬 상자, 동굴 많은 지형, Moonrise·ScalableLux.
- **기각한 첫 시도**. 지붕 청크 표시만 하고 면 검사를 그대로 두면 649 → 633ms로 잡음 범위였다.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 부분 섹션 지붕 청크 + 영역 안 면 검사 생략 | 3d2ba4e5 + 작업 트리 | 2026-12-19 20:32~20:55 | Vanilla DISK 3회씩 교대 | 비정렬 설정 649 → 499ms(실행 609~678 대 498~535), 12작업 합 4.87 → 4.82초 | 채택 | 실행 범위가 겹치지 않음, 다른 작업은 잡음 범위(섞인 되돌리기는 HEAD 자체가 355~925ms) |
| 부분 섹션 지붕 청크만 0 처리 | 3d2ba4e5 + 작업 트리 | 2026-12-19 19:40~20:00 | Vanilla DISK 3회씩 교대 | 비정렬 설정 649 → 633ms | 기각 | 잡음 범위, 면 검사가 그대로 남음 |
| Paper 기준(같은 시간대) | Paper 기본 | 2026-12-19 20:21~20:50 | 3회(10, 11, 12) | 12작업 합 6.8초, 비정렬 설정 570ms, 섞인 설정 447ms, 9.8M 설정 562ms | 기준 | 빌드와 겹친 9회는 뺌 |

## 2026-12-19 여러 블록 무작위 채우기를 열 단위로 병렬 생성

**결론**. 섞인 블록 채우기(`/bp edit set stone,cobblestone`)의 병목은 섹션 조립이 아니라 명령 스레드 한 개에서 칸마다 패턴을 고르는 단계였다(진단 로그: 패턴 단계 1000ms 동안 배치 작업 스레드는 317ms만 일함). 서로 다른 고정 블록 중에서 고르는 무작위 패턴은 칸의 결과가 위치와 시드로만 정해지므로, 마스크·영역·현재 블록 읽기가 없을 때 청크 열을 모든 코어에서 나눠 만들고 원래 순서·원래 칸 그대로 제출한다(`RandomFillStreamer`). 고르는 규칙은 `RandomPattern.choiceAt` 한 곳이 정한다.

- **정확성**. 열마다 칸 순서와 고른 블록이 `RandomPattern.apply`와 같음을 단위 테스트가 칸마다 비교한다. 같은 블록이 중복된 목록은 섹션 전체가 한 블록이 될 수 있어 기존 경로로 둔다. 벤치마크 블록 검사 오차 0, 빛 진실 검사 6/6 일치. 기억 사용은 코어 수의 4배 열 창으로 제한한다.
- **조건**. Java 21.0.13, Vanilla DISK, 3회씩 교대(final.jar = ec8db7fb 대 작업 트리).
- **실패 실행**. 없음(6회 모두 통과).
- **미측정**. Moonrise·ScalableLux·Java 25에서의 이득, 9.8M 상자의 섞인 채우기, 블록이 세 개 이상인 패턴.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 무작위 채우기 열 병렬 생성 | ec8db7fb + 작업 트리 | 2026-12-19 19:17~19:37 | Vanilla DISK 3회씩 교대 | 섞인 채우기 1430 → 1013ms(작업 완료 1147 → 725ms), 12작업 합 7.07 → 6.67초 | 채택 | 섞인 채우기만 바뀌고 다른 작업은 잡음 범위 |
| 섹션을 팔레트 인덱스로 한 번에 묶기 | ec8db7fb + 작업 트리 | 2026-12-19 18:20~18:45 | Vanilla DISK 3회씩 교대 | 섞인 채우기 1483 → 1430ms, 12작업 합 7.48 → 7.19초 | 기각 | 병목이 아닌 단계라 이득이 잡음과 비슷, 되돌림 |

## 2026-12-19 바닐라: 남는 경계 검사 건너뛰기, 다시 열린 하늘 한 번에 채우기

**결론**. 두 가지를 더해 바닐라 합이 10.84 → 8.55 → 7.06초가 됐다. 같은 시간대 Paper + FAWE 1회는 8.19초로, 합으로는 바닐라가 앞선다. (1) 그늘을 지운 뒤에도 편집 상자 바깥면 23만 칸에 바닐라 검사가 걸려 있었는데, 그늘 영역 칸(이미 0이고 경계에 감소가 걸림)과 표면 위 칸(이웃과 상관없이 15)은 검사가 아무것도 바꾸지 못하므로 건너뛴다. 4M 설정이 812 → 407ms, 9.8M 설정이 1410 → 727ms가 됐다. (2) 되돌리기로 하늘에 다시 열린 청크는 바닐라 하늘 검사의 열 채우기(표면부터 첫 15까지 15, 빛 저장이 없는 섹션은 건너뜀, 이웃 표면 아래와 표면 칸에 증가)를 모든 열에 배열로 한 번에 하고, 표면 위 검사를 건너뛴다. 되돌리기 작업이 거의 절반이 됐다(580 → 285ms, 1151 → 500ms).

- **정확성**. 두 변경 모두 `truth2.py` 6개(설정·되돌리기, 정렬·비정렬, 발광석 옆) 일치. 되돌리기 쪽은 진단 로그로 열 채우기가 실제로 돌고 남은 검사가 0개임을 확인했다.
- **진단**. 임시 로그로 흐름을 쟀다. 4M 설정 한 번에 그늘 지우기 75~120ms, 바닐라 처리 400~500ms였고, 검사 건너뛰기 뒤 바닐라 처리는 약 175ms가 됐다. 로그는 커밋 전에 지웠다.
- **남은 차이**(같은 시간대 Paper 1회와 비교). 혼합 재료 설정 1411 대 682ms(배치 작업 자체가 약 1.1초), 비정렬 설정 1089 대 613ms, 9.8M 설정 709 대 371ms. Paper 측정이 1회라 작업별 비교는 거칠다.
- **실패 실행**. 없음(13회 모두 통과).
- **미측정**. Paper 3회 기준, 미리 생성한 월드, 지형에 붙은 편집, 다른 엔진(이 경로는 바닐라 전용).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 그늘 지운 뒤 남는 경계 검사 건너뛰기 | 7c2a9075 + 작업 트리 | 2026-12-19 17:31~17:51 | Vanilla DISK 3회씩 교대 | 10.84 → 8.55초, P99 중앙값 18.8 → 16.6ms | 채택 | 실행별 합이 겹치지 않음(10.6~11.3 대 8.4~8.9), 빛 정답 6/6 |
| 다시 열린 하늘 열 채우기 + 표면 위 검사 건너뛰기 | 7c2a9075 + 작업 트리 | 2026-12-19 17:55~18:20 | Vanilla DISK 3회씩 교대 + Paper 1회 | 9.38 → 7.06초, P99 중앙값 24.8 → 18.6ms, Paper 8.19초 | 채택 | 실행별 합이 겹치지 않음(9.1~9.5 대 6.9~7.5), 빛 정답 6/6 |

## 2026-12-19 지붕 아래 그늘을 한 번에 지우기(바닐라)

**결론**. 새 지붕 아래의 하늘빛을, 0이 증명되는 안쪽만이 아니라 지붕 청크의 표면 아래 전체(그늘 영역)에서 배열 한 번으로 0으로 만들고, 그 영역 밖과 닿는 칸에서만 바닐라 자신의 감소를 옛 밝기로 건다. 바닐라는 가장자리 14칸 띠를 한 칸씩 내리는 감소를 건너뛰고, 경계에서 만나는 밝은 이웃이 거는 증가로만 다시 밝힌다. 바닐라 합은 13.92 → 11.10초(-20%)로 줄었고 실행별 합이 겹치지 않는다. 설정 작업이 각각 약 600ms 빨라졌다(4M 1344 → 782ms, 9.8M 2320 → 1529ms). 되돌리기 작업은 그대로다.

- **정확성**. 같은 칸들을 바닐라 검사가 하나씩 0으로 만들 때와 같은 상태에서 바닐라 감소·증가가 끝난다. 빛을 저장하지 않는 섹션은 위쪽 저장 섹션의 맨 아래 층 값으로 읽힌다는 바닐라 규칙대로 옛 밝기를 따라가며 경계 감소를 건다. `truth2.py`(바닐라 `/fill`과 BuildPali 설정·되돌리기의 빛 해시를 월드 바닥까지 비교, 발광석 옆 상자 포함 3개)에서 6개 모두 일치했다.
- **조건**. Java 21.0.13, Vanilla DISK, 3회씩 교대. 다른 엔진은 이 경로를 쓰지 않는다.
- **실패 실행**. 없음(6회 모두 통과).
- **미측정**. 미리 생성한 월드, 지형 위에 바로 얹는 상자, 동굴이 많은 지형에서의 이득.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 그늘 영역 전체 0 + 경계 감소 | 8321f185 + 작업 트리 | 2026-12-19 16:33~16:55 | Vanilla DISK 3회씩 교대 | 13.92 → 11.10초, P99 중앙값 20.2 → 17.8ms, 최대 52.1 → 44.3ms | 채택 | 실행별 합이 겹치지 않음(13.6~14.2 대 10.4~11.3), 빛 정답 검사 6/6 일치 |

## 2026-12-19 Vanilla 빛 대기의 내역과 섹션 캐시 시도

**결론**. 클라이언트 전송을 고친 뒤 Vanilla의 감시 작업 12개는 모두 빛에 묶인다(빛 한가 시각 = 완료 시각, 마지막까지 바쁜 것은 Vanilla 빛 엔진과 그 일을 기다리는 일괄 재조명). JFR로 작업 구간만 잘라 보니 4M 설정 한 번에 빛 작업자가 약 0.85초 계산한다(완료 1.38초). 대부분은 하늘빛 감소·증가 전파이고, 그 안에서는 이웃 칸마다 하는 섹션 조회(해시)가 가장 크다. 지붕 아래 그림자 중 선계산이 0으로 만들지 못하는 가장자리 14칸 띠(4M 상자에서 약 74만 칸)를 Vanilla가 한 칸씩 내렸다 다시 올리는 몫이다. 섹션 조회 캐시를 2칸에서 16칸으로 늘려 봤지만 차이가 없어 되돌렸다. 남은 길은 로드맵의 바닐라 편집 전용 일괄 재조명(영역 빛을 배열로 직접 계산)이다.

- **조건**. Java 21.0.13, Vanilla DISK. 캐시 A/B는 3회씩 교대. 이 시간대는 장비 흔들림이 커서 같은 jar의 실행별 합이 9.6~17.7초였다.
- **실패 실행**. 없음(프로파일 1회, A/B 6회 모두 통과).
- **미측정**. 캐시의 빛 정확성 검사(되돌려서 생략), 다른 엔진에서의 캐시 효과.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| JFR 프로파일(작업 구간만) | 1877ba6f | 2026-12-19 15:45~15:52 | Vanilla DISK 1회 | 4M 설정 빛 계산 약 0.85초, 하늘빛 감소·증가 전파와 섹션 조회가 대부분 | 기록 | 다음 병목 위치 확인 |
| 빛 섹션 조회 캐시 16칸(없는 섹션도 기억) | 1877ba6f + 작업 트리 | 2026-12-19 16:00~16:25 | Vanilla DISK 3회씩 교대 | 15.88초 대 14.69초(HEAD), P99 17.5 대 25.0ms | 기각, 되돌림 | 합의 차이가 흔들림 안, 이득 없음 |

## 2026-12-19 클라이언트 전송 속도: 클라이언트가 알린 속도를 따르기

**결론**. 감시 중인 작업(5~12)은 빛이 아니라 클라이언트 전송 분할(틱당 16청크·256 KiB)에 묶여 있었다. 빛은 230~550ms에 끝나는데 분할 대기는 600~1100ms였다. 이제 틱당 청크 수를 가장 느린 플레이어가 바닐라 청크 묶음 응답으로 알린 속도로 정한다(16 이상, `maxClientChunksPerTick` 기본 64 이하, 바이트 상한 기본 1 MiB를 같은 비율로). Moonrise는 바닐라 청크 묶음을 쓰지 않아 응답이 오지 않으므로, 응답한 플레이어가 없으면 상한을 쓴다. 교대 3회씩 비교에서 Moonrise 합은 8.97 → 6.11초, Vanilla는 12.00 → 10.62초로 줄었고 P99는 그대로였다. Moonrise는 이제 같은 시간대 Paper + FAWE(7.78초)보다 합이 작고, 작업별로는 섞인 패턴 설정(1363 대 612ms)과 9번 작업(602 대 537ms)에서만 진다.

- **조건**. Java 21.0.13, 엔진마다 DISK 이력, Paper 133 + FAWE 2.16.3. 측정 봇은 묶음마다 64를 알린다(바닐라 상한). 실제 클라이언트는 자기가 잰 처리 속도를 알리므로 느린 클라이언트에서는 이득이 작다.
- **옛 설정 재현**. 옛 jar와 새 jar의 차이만 보려고, 비교용 `base` 실행은 옛 jar에 설정을 16/262,144로 되돌려 돌렸다.
- **실패 실행**. 2회(`rate2.moonrise.disk.2`, `base.moonrise.disk.5`, 각각 재시도까지 실패). 둘 다 Moonrise 작업자의 구조물 생성 중 널 참조 예외(Minecraft 직소 구조물, 스택에 BuildPali 없음)으로 서버가 멈췄다. 지난 서버 로그 325개 중 27개에 같은 오류가 있어 이번 변경과 무관하다. 대신 각 쪽 한 번씩 더 돌려 3회를 채웠다.
- **ScalableLux**. 합이 16.10 → 20.66초로 나빠 보이지만 ScalableLux 자체 대기열의 8초 지연이 실행마다 다른 작업에 떨어진 탓이다(새 쪽 3번 작업 7659ms). 실행별 합이 겹친다(31.4/12.7/24.0 대 16.9/29.3/23.9).
- **미측정**. 실제 클라이언트(느린 네트워크·느린 장비)의 체감, 여러 플레이어, HYBRID·MEMORY, 큰 작업 묶음.

| 엔진 | 옛 설정 합 (초) | 새 규칙 합 (초) | 실행별 합 옛 / 새 (초) | P99 중앙값 옛 / 새 (ms) | 최대 P99 옛 / 새 (ms) |
|---|---:|---:|---|---:|---:|
| Moonrise | 8.97 | 6.11 | 9.0/8.9/9.0 · 4.7/6.3/6.3 | 8.1 / 8.9 | 12.7 / 12.2 |
| Vanilla | 12.00 | 10.62 | 9.5/13.9/12.0 · 8.5/11.3/11.8 | 16.4 / 13.7 | 35.3 / 35.5 |
| ScalableLux | 16.10 | 20.66 | 31.4/12.7/24.0 · 16.9/29.3/23.9 | 20.3 / 17.1 | 52.4 / 45.4 |
| Paper + FAWE (기준) | 7.78 | — | 3회 | — | — |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 전송 상한만 넓히기(설정 64/1 MiB, 256/16 MiB) | e7d1ca91 jar, 설정만 변경 | 2026-12-19 11:50~13:31 | Moonrise·Vanilla, 16/64/256 3회씩 교대 | Moonrise 7.89 → 4.69(64) → 4.16초(256), Vanilla 9.53 → 8.25 → 8.14초, 최대 P99 10.0(64)·15.0ms(256) | 진단으로만 사용 | 분할이 병목임을 확인, 고정 상한은 느린 클라이언트를 고려하지 않음 |
| 클라이언트가 알린 속도 따르기(응답 없으면 바닥 16) | e7d1ca91 + 작업 트리 | 2026-12-19 13:43~14:51 | 3 엔진 옛/새 3회씩 교대 + Paper 3회 | Vanilla 12.00 → 10.62초, Moonrise 8.72 → 8.64초(속도 9.0 고정) | 기각(아래로 대체) | Moonrise에서는 클라이언트 응답이 없어 바닥에 머묾 |
| 응답한 플레이어가 없으면 상한 쓰기 | e7d1ca91 + 작업 트리 | 2026-12-19 14:57~15:41 | Moonrise 옛/새 3회씩 교대 + Vanilla 2회, Paper 1회 | Moonrise 8.97 → 6.11초, P99 그대로 | 채택 | 감시 작업 대부분이 Paper보다 빠름, 느린 클라이언트는 여전히 그 속도를 따름 |

## 2026-12-19 측정 신뢰성: 월드 안정 대기, 장비 흔들림, ScalableLux 8초 지연의 위치

**결론**. 세 가지를 확인했다. (1) 측정 전에 월드가 한가해질 때까지 기다리는 선택(`--settle-world`)은 효과가 없다. 12회 모두 로딩 직후와 순간이동 직후에 이미 한가했다(대기 2.0초, 최소값). (2) 같은 장비에서도 한 시간 사이에 바닐라 완료 합이 13.33 → 9.5초로 바뀌었다. 같은 jar를 교대로 다시 재니 옛 jar 9.49초, 현재 jar 9.42초, 현재 jar의 Java 25 9.67초로 차이가 없었다. 아래 Java 25 기록의 이득은 대부분 이 흔들림이었다. 교대하지 않은 비교는 믿지 않는다. (3) ScalableLux의 첫 작업 몇 개 중 하나가 8~11초 걸리는 현상은 BuildPali 재조명이 아니라 ScalableLux 자체 대기열이다. 우리 재조명 묶음은 약 0.3초 안에 끝나고, 그 뒤 8초 동안은 ScalableLux의 `hasUpdates()`만 참이며 CPU는 코어 하나의 30~45%만 쓴다. ScalableLux 원본(LGPL, 설치판 d0d58ab)을 읽어 보니 청크마다 5×5 청크 잠금을 잡는 작업으로 자체 실행기에서 돈다. 더 파려면 그 내부를 계측해야 해서 여기서 멈춘다.

- **조건**. Java 21.0.13(별도 표시 제외), 엔진마다 DISK 이력, Paper 133 + FAWE 2.16.3. 안정 대기 A/B는 엔진마다 대기 없음/있음을 번갈아 3회씩, 교대 재측정은 옛 jar(cf64ee7740)·현재 jar·현재 jar Java 25를 섞은 순서로 3회씩 돌렸다.
- **새 계측**. `bpbench idle`(두 프로브)로 빛·지연 빛·편집 작업이 비었는지 묻고, `bpbench status`에 `lightLastBusy`(빛 대기 원인별로 마지막으로 바빴던 시각)를 더했다.
- **ScalableLux 합의 흔들림**. 작업별 중앙값 합은 19.31초와 14.19초로 달랐지만, 실행별 합(18.9/26.1/25.7 대 22.1/21.6/24.2)은 겹친다. 8초 지연이 실행마다 다른 작업에 떨어져 중앙값이 가렸다 안 가렸다 할 뿐이다.
- **실패 실행**. 없음(36회 모두 통과).
- **미측정**. 흔들림의 원인(전원 상태, 백그라운드 작업, 온도), ScalableLux 대기열 내부 계측, HYBRID·MEMORY.

| 엔진 | 대기 없음 합 (초) | 대기 있음 합 (초) | 실행별 합 없음 / 있음 (초) | P99 중앙값 없음 / 있음 (ms) |
|---|---:|---:|---|---:|
| Vanilla | 9.73 | 9.96 | 10.2/9.6/9.5 · 11.3/9.8/9.5 | 14.2 / 11.3 |
| Moonrise | 7.91 | 7.83 | 8.2/7.9/7.8 · 7.9/7.9/7.8 | 5.2 / 5.1 |
| ScalableLux | 19.31 | 14.19 | 18.9/26.1/25.7 · 22.1/21.6/24.2 | 14.8 / 14.8 |
| Paper + FAWE | 7.07 | 6.78 | 7.2/7.1/6.2 · 6.5/6.8/7.0 | 12.6 / 11.2 |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 측정 전 월드 안정 대기(`--settle-world`) | 6b47614a + 작업 트리 | 2026-12-19 09:46~10:59 | 4 엔진, 대기 없음/있음 3회씩 교대 | 위 표, 대기는 매번 2.0초(최소) | 기본값으로는 기각, 선택 항목으로 유지 | 월드가 이미 한가해 바뀌는 것이 없음 |
| 교대 재측정(장비 흔들림 확인) | jar cf64ee7740, 작업 트리 jar | 2026-12-19 11:15~11:39 | Vanilla DISK, 3종 3회씩 섞어서 | 옛 jar 9.49초, 현재 9.42초, Java 25 9.67초 | 기록(판정 규칙: 교대한 비교만 씀) | 같은 jar가 한 시간 사이 13.33 → 9.5초 |
| ScalableLux 빛 대기 원인별 계측 | 작업 트리 jar | 2026-12-19 11:04~11:15 | ScalableLux DISK 3회 | 우리 재조명 ≤0.37초, ScalableLux 대기열 최대 8.1초 | 계측은 채택, 해결은 보류 | 지연이 ScalableLux 내부에 있음 |

## 2026-12-19 Java 25와 압축 객체 헤더

**정정**. 같은 날 교대로 다시 재니 Java 25의 이득은 없었다(위 측정 신뢰성 기록). 아래 수치는 교대하지 않은 실행이라 장비 흔들림이 섞였다.

**결론**. 같은 빌드를 Java 25(`-XX:+UseCompactObjectHeaders`)로 돌리면 BuildPali는 세 조명 환경 모두 빨라졌고 FAWE는 거의 그대로였다. 바닐라는 완료 합 13.33 → 9.62초, P99 중앙값 17.1 → 10.8ms로 줄고 실행 간 편차도 10.1~14.1초에서 9.6~9.7초로 좁아졌다. Moonrise는 8.97 → 7.88초로 FAWE(7.04초)에 0.8초 차까지 붙었다. 기준선은 Java 21로 두고, Java 25는 보조 줄로 함께 잰다(맨 위 측정 기준).

- **조건**. BuildPali jar cf64ee7740, Paper 133 + FAWE 2.16.3, 엔진마다 DISK 이력, 3회씩 엔진을 돌아가며 실행했다. Java 21 값은 같은 날 앞선 실행(3회)이다. 두 Java의 실행은 교대하지 않았다.
- **이상값**. Java 25 Paper 1회차가 21.9초(최대 P99 85.4ms), ScalableLux 1·3회차가 23~25초로 나머지와 크게 달랐다. 원인은 미확인이다. 합은 작업별 중앙값의 합이라 이 실행들의 영향이 줄어든다.
- **미측정**. 압축 헤더 없는 Java 25(효과를 Java 판과 헤더로 나누기), HYBRID·MEMORY, Java 21과 교대 실행.

| 환경 | Java 21 합 (초) | Java 25 합 (초) | 실행별 Java 25 (초) | P99 중앙값 21 → 25 (ms) | 최대 P99 21 → 25 (ms) | 할당 21 → 25 (MiB) |
|---|---:|---:|---|---:|---:|---:|
| Vanilla | 13.33 | 9.62 | 9.7 / 9.6 / 9.6 | 17.1 → 10.8 | 36.6 → 23.1 | 3,017 → 2,782 |
| Moonrise | 8.97 | 7.88 | 7.9 / 7.9 / 7.8 | 8.9 → 5.5 | 15.2 → 8.1 | 605 → 589 |
| ScalableLux | 21.27 | 15.19 | 23.2 / 13.2 / 25.5 | 18.1 → 13.4 | 30.1 → 52.9 | 2,201 → 1,848 |
| Paper + FAWE | 6.84 | 7.04 | 21.9 / 7.2 / 7.1 | 12.4 → 10.3 | 19.0 → 85.4 | 1,238 → 1,217 |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| Java 25 + 압축 객체 헤더 | jar cf64ee7740, FAWE 2.16.3 | 2026-12-19 04:51~05:26 | 4 엔진 DISK, 3회씩 | 위 표 | 보조 줄로 채택, 기준은 Java 21 유지 | 일반 서버는 Java 21. 운영자가 올렸을 때의 이득을 따로 보여 줌 |

## 2026-12-19 Moonrise 내부 재조명 호출의 몫, FAWE 2.16.3 비교 기준

**결론**. Moonrise의 `starlight$serverRelightChunks`(내부 `patches` 패키지, 문서 없음)를 빼고 칸별 빛 검사로 돌리면 완료 합이 8.97 → 25.71초로 약 2.9배 늘었다. 공개 API를 요청하는 근거이며, 답을 받을 때까지 호출을 유지한다. FAWE는 2.16.3으로 올렸다. 완료 합 6.58 → 6.84초로 변동 범위 안이고, 최대 P99는 50.8 → 19.0ms로 줄었다. 이후 비교 기준은 2.16.3이다.

- **조건**. 같은 장비, Java 21.0.13, 조합당 3회 교대. Moonrise는 DISK 이력. FAWE는 Paper 1.21.1 빌드 133(1.21.1 최신)에서 디스크 이력, 조명 모드 1을 썼고, 두 설정 모두 실행 기록의 `faweLightingMode`, `faweHistoryUseDisk`로 확인했다. FAWE 2.16.3은 Modrinth 파일의 SHA-512를 대조했다.
- **실패 실행**. Moonrise 3회가 월드 준비 중 RCON 끊김으로 실패해 다시 실행해 통과했다. FAWE 첫 3회는 벤치 스크립트 수정 실수(변수 누락)로 서버가 뜨기 전에 실패했고, 고친 뒤 3회를 새로 쟀다.
- **미측정**. 호출을 뺀 Moonrise의 HYBRID·MEMORY.

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| Moonrise 내부 재조명 호출 제거 | 작업 트리 임시 빌드 | 2026-12-19 04:12~04:41 | Moonrise DISK, 3회씩 교대 | 합 8.97 → 25.71초, P99 중앙값 8.9 → 7.2ms | 기각 | 2.9배 느려짐. 공개 API 요청 근거로 기록 |
| FAWE 2.15.4 → 2.16.3 | Paper 133 + FAWE 2.16.3+44adc13 | 2026-12-19 04:42~04:51 | Paper 기본, 3회 | 합 6.58 → 6.84초, P99 중앙값 15.0 → 12.4ms, 최대 50.8 → 19.0ms | 채택(비교 기준) | 최신 판과 비교해야 함 |

## 2026-12-19 부분 섹션 검사 묶기(바닐라)와 ScalableLux 작업자 재조명

**결론**. 둘 다 채택. ScalableLux는 P99 중앙값이 62.1 → 18.1ms, 최대 P99가 75.2 → 30.1ms로 줄었고 완료 합도 22.82 → 21.27초로 줄었다. 바닐라는 정렬되지 않은 상자 채우기가 2,436 → 1,442ms로 빨라졌고 나머지는 변동 범위 안이다(합 14.14 → 13.33초).

- **바닐라**. 청크 섹션을 다 채우지 않는 쓰기의 칸별 빛 검사를 쓰는 순간이 아니라 틱 끝 일괄 조명(`VanillaBulkRelighter`)으로 미뤄, 그림자 선계산이 끝난 뒤에 돌게 했다. 그래서 정렬되지 않은 채우기도 선계산의 덕을 본다.
- **ScalableLux**. 공개 `relightChunks`를 서버 스레드에서 4×4 청크씩 틱마다 부르던 것을, 공개 `scheduleChunkLight`로 3×3 청크 타일마다 ScalableLux 작업자에 넘긴다. 타일과 그 둘레 1청크가 작업자 하나의 5×5 잠금 범위에 들어가 겹치지 않는 타일은 병렬로 돈다. 이 메서드가 없는 판에서는 서버 스레드 방식으로 돌아간다.
- **정확성**. 빛 대조(`truth2.py`, 정렬·비정렬·발광 벽 옆 상자의 설정과 되돌리기 6건, 상자와 옆 영역을 월드 바닥까지 해시)가 바닐라와 ScalableLux 모두 바닐라 `/fill` 결과와 일치했다.
- **ScalableLux 첫 측정 작업의 8초**. 세 실행 모두 첫 측정 쌍(설정 또는 되돌리기)이 약 8초 걸렸다. 임시 추적 결과, 벤치가 측정 영역으로 플레이어를 옮긴 뒤 ScalableLux가 새로 불러온 청크를 약 24초 동안 조명하는데, 벤치는 패킷이 2초 조용해지면 측정을 시작한다. 예전에는 서버 스레드 재조명이 그 앞에 끼어들었고, 지금은 같은 대기열에서 그 뒤에 선다. 재조명 타일 자체는 대기 0.6초, 실행 60ms 이하였다. 이 시간은 위 합계에 그대로 포함했다.
- **미측정**. HYBRID·MEMORY 이력, 측정 전 조명이 조용해질 때까지 기다리는 벤치 조건(측정 조건 변경이라 따로 결정할 일).

| 작업 | 바닐라 d8ee → 새 빌드 (ms) | ScalableLux d8ee → 새 빌드 (ms) | ScalableLux P99 (ms) |
|---|---:|---:|---:|
| set 4M aligned | 1,265 → 1,274 | 3,131 → 2,063 | 72.3 → 18.9 |
| undo 4M aligned | 497 → 519 | 1,494 → 8,064 | 61.3 → 17.4 |
| set 4M, neighbour mask | 1,284 → 1,318 | 1,626 → 862 | 57.2 → 13.1 |
| undo 4M, neighbour mask | 432 → 444 | 1,346 → 361 | 52.4 → 12.0 |
| set 4M, watched | 1,069 → 1,132 | 1,344 → 873 | 64.7 → 26.7 |
| undo 4M, watched | 616 → 625 | 1,146 → 1,517 | 56.9 → 11.8 |
| set 4M mixed | 2,005 → 1,813 | 2,282 → 1,436 | 53.8 → 19.3 |
| undo 4M mixed | 647 → 686 | 1,816 → 734 | 45.0 → 10.8 |
| set 4M unaligned | 2,436 → 1,442 | 1,710 → 1,199 | 65.4 → 24.7 |
| undo 4M unaligned | 899 → 921 | 1,556 → 1,351 | 62.8 → 15.1 |
| set 9.8M aligned | 1,882 → 2,043 | 2,903 → 1,482 | 68.6 → 27.6 |
| undo 9.8M aligned | 1,102 → 1,118 | 2,467 → 1,327 | 64.0 → 22.4 |
| 합 | 14,140 → 13,330 | 22,820 → 21,270 | 중앙값 62.1 → 18.1 |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 부분 섹션 빛 검사를 틱 끝 일괄 조명으로 미룸 | d8ee5d24 대비 작업 트리 (jar cf64ee7740) | 2026-12-19 03:12~04:00 | 바닐라 DISK, 빌드당 3회 교대 | 비정렬 채우기 2,436 → 1,442ms, 합 14.14 → 13.33초 | 채택 | 빛 대조 일치, 다른 작업 변동 범위 안 |
| ScalableLux 재조명을 작업자 타일로 | d8ee5d24 대비 작업 트리 (jar cf64ee7740) | 2026-12-19 03:12~04:00 | ScalableLux DISK, 빌드당 3회 교대 | P99 중앙값 62.1 → 18.1ms, 합 22.82 → 21.27초 | 채택 | 빛 대조 일치, 첫 작업 8초는 새 청크 조명 대기(위) |

## 2026-12-19 전체 플랫폼 매트릭스 (그림자 선계산 반영 빌드)

**결론**. Moonrise는 12작업 중 5~6건에서 FAWE보다 빨리 끝났고, P99 중앙값은 6.4~7.1ms로 FAWE(15.0ms)보다 낮았다. Vanilla는 완료 합 13.1~14.1초로 전날 표(22.2~24.4초)보다 줄었지만 FAWE(6.58초)의 두 배쯤이고, 3~4건만 앞섰다. ScalableLux는 24~28초, 0건으로 가장 뒤처졌다. 원인은 공개 `relightChunks`를 서버 스레드에서 동기 호출하는 방식으로 보인다(후속 항목).

- **조건**. 커밋 d8ee5d24(jar fb1316a532), 같은 장비, 서버 1개씩, 같은 시드 새 월드, G1 8GiB, 봇 1개, 시야·시뮬레이션 10, 압축 기준 256, 준비 8건·측정 12건, 조합당 3회, 회차마다 순서를 돌렸다. Paper 1.21.1 빌드 133 + FAWE 2.15.4(디스크 이력, 조명 모드 1). Java 21.0.13.
- **실패 실행**. Moonrise 4회(HYBRID 1·3회차, MEMORY 1·3회차)가 월드 준비 중 `forceload`에서 RCON 연결이 끊겨 실패했고, 같은 이름으로 다시 실행해 통과했다. 알려진 Moonrise 월드 준비 오류(미해결 3번)와 같은 증상이다.
- **변동**. Vanilla는 같은 빌드에서 실행별 합계가 10.6~14.6초로 갈렸다. 같은 날 A/B(10.57초)와의 차이도 이 변동 범위 안이다. 원인(실행 순서, 앞선 서버의 잔여 부하)은 미확인이다.
- **미측정**. CPU 시간(이 프로브가 기록하지 않음), 미리 생성한 월드 대조군, FAWE·Paper 최신판.

| 환경 | 완료 합 (작업별 중앙값 합, 초) | 실행별 합 (초) | P99 (작업별 중앙값의 중앙값, ms) | 최대 P99 (ms) | 할당 (MiB) | FAWE보다 빠른 작업 |
|---|---:|---|---:|---:|---:|---:|
| Vanilla DISK | 13.77 | 14.4 / 13.9 / 10.7 | 18.2 | 37.2 | 3,264 | 3 |
| Vanilla HYBRID | 14.11 | 14.3 / 14.6 / 13.1 | 21.1 | 56.8 | 3,265 | 4 |
| Vanilla MEMORY | 13.07 | 14.0 / 14.0 / 10.6 | 24.5 | 38.4 | 3,118 | 4 |
| Moonrise DISK | 8.44 | 8.4 / 9.1 / 7.8 | 7.1 | 12.8 | 608 | 5 |
| Moonrise HYBRID | 8.45 | 8.6 / 8.4 / 8.1 | 6.4 | 32.2 | 596 | 6 |
| Moonrise MEMORY | 7.86 | 7.8 / 8.0 / 8.0 | 6.4 | 16.0 | 601 | 6 |
| ScalableLux DISK | 24.07 | 20.1 / 33.4 / 33.7 | 53.1 | 80.6 | 1,882 | 0 |
| ScalableLux HYBRID | 24.05 | 34.6 / 25.3 / 21.6 | 63.2 | 97.3 | 2,060 | 0 |
| ScalableLux MEMORY | 28.03 | 23.7 / 32.5 / 27.3 | 50.3 | 106.2 | 2,002 | 0 |
| Paper + FAWE | 6.58 | 7.0 / 4.9 / 7.1 | 15.0 | 50.8 | 1,337 | — |

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 전체 매트릭스 재측정 | d8ee5d24 (jar fb1316a532) | 2026-12-19 01:10~03:15 | 3 엔진 × 3 이력 + Paper, 조합당 3회 | 위 표 | — | 기준선 갱신 |

## 2026-12-19 지붕 아래 그림자 하늘광 선계산

**결론**. 불투명 지붕이 덮은 영역 가운데, 모든 빛 입구 열에서 14칸 이상 떨어진 열의 지면 아래 하늘광을 조명 스레드에서 먼저 0으로 썼다. Vanilla 검사는 가장자리 띠만 전파한다. 같은 날 교차 실행 3회씩에서 정렬 채우기 조명 안정 시간이 4M은 1514→835ms, 9.8M은 3333→1336ms로 줄었다. 12작업 완료 합 중앙값은 14.85→10.57초였다. 정답 검사 6건(설정·되돌리기, 발광석 벽 포함)은 바닐라 `/fill` 결과와 하늘광·블록광 해시가 모두 같았다. 채택.

- **근거(증명)**. 열의 하늘 표면 아래 칸에는 입구 열을 거쳐서만 빛이 들어온다. 입구 열은 표면 블록이 빛을 통과시키거나(불투명도 15 미만), 이웃 열의 표면이 더 낮은 열이다. 입구 칸의 값은 14 이하이고, 수평 한 칸마다 1 이상 줄어든다. 따라서 입구 열과 맨해튼 거리 14 이상인 열은 표면 아래가 모두 0이다. 0으로 쓴 영역 가장자리 칸은 옛 값으로 Vanilla 감소 큐에 넣는다. 그 칸을 거쳐 퍼진 빛은 Vanilla가 열을 직접 어둡게 할 때와 같은 방식으로 지워진다.
- **이전 실패와의 차이**. 하늘광 배열을 직접 미리 만든 시도는 지붕 아래 그림자가 전파되지 않아 실패했다. 이번 방법은 그림자 안쪽까지 증명된 0만 쓰고, 가장자리는 감소 전파와 Vanilla 열 검사에 맡긴다.
- **함께 바꾼 점**. 경계 검사를 청크별 작업으로 흩지 않는다. 모든 청크의 앞선 섹션 갱신이 끝난 뒤 한 번의 조명 패스에 넣는다. 감소와 증가가 서로 다른 패스에서 되풀이되지 않는다.
- **변화 없음**. 비정렬 채우기(가장자리가 부분 섹션)는 1598→1648ms로 오차 범위다. 되돌리기는 지붕을 새로 만들지 않으므로 선계산 대상이 아니다.
- **틱**. 작업별 P99 중앙값은 대부분 비슷하거나 낮았다. 실행별 최대 P99는 기준 29.26~48.40ms, 신규 24.71~61.78ms였다. 두 빌드 모두 최대값은 9.8M 정렬 설정에서 나왔고, 1회짜리 이상치라 판단을 보류한다.
- **확인 못 한 것**. Moonrise·ScalableLux·Paper+FAWE 재측정, 사전 생성 월드 대조, JFR 프로파일. Moonrise와 ScalableLux는 이 경로를 타지 않는다(`VanillaBulkRelighter.isEligible`).

| 사용한 방법 | 커밋 또는 빌드 해시 | 측정 시각 | 작업 | 결과 | 채택 여부 | 근거 |
|---|---|---|---|---|---|---|
| 그림자 하늘광 선계산 + 단일 조명 패스 | jar fb1316a532 | 2026-12-19 00:43~01:10 | Vanilla DISK 12작업, 3회 | 완료 합 중앙값 10.57초(실행별 10.51/10.57/13.37) | 채택 | 기준 대비 정렬 설정 45~60% 단축, 정답 해시 6/6 일치 |
| 기준(같은 트리, 청크별 검사) | jar 58f4fd2b2d | 2026-12-19 00:43~01:10 | Vanilla DISK 12작업, 3회 | 완료 합 중앙값 14.85초(20.56/14.85/14.74) | 비교 기준 | 같은 날 교대 순서 |
| 정답 검사(`bpbench lighthash`) | jar fb1316a532 | 2026-12-19 00:42 | 64³ 정렬·비정렬·발광석 벽, 설정·되돌리기 | 6/6 해시 일치, 영역 상자±15, y=-64까지 | — | 바닐라 `/fill` 결과와 비교 |

### 작업별 중앙값 (3회)

| 작업 | 기준 안정 (ms) | 신규 안정 (ms) | 기준 P99 | 신규 P99 | 기준 할당 (MiB) | 신규 할당 (MiB) |
|---|---:|---:|---:|---:|---:|---:|
| set 4M aligned | 1514 | 835 | 26.4 | 21.3 | 659 | 448 |
| undo 4M aligned | 407 | 300 | 9.7 | 9.9 | 42 | 38 |
| set 4M, neighbour mask | 1508 | 824 | 12.4 | 8.1 | 495 | 281 |
| undo 4M, neighbour mask | 412 | 360 | 13.6 | 19.5 | 54 | 138 |
| set 4M, watched | 1258 | 872 | 21.0 | 21.8 | 604 | 413 |
| undo 4M, watched | 634 | 638 | 11.5 | 8.7 | 53 | 49 |
| set 4M mixed | 1841 | 1378 | 11.8 | 13.0 | 581 | 398 |
| undo 4M mixed | 725 | 668 | 11.4 | 11.5 | 70 | 63 |
| set 4M unaligned | 1598 | 1648 | 19.6 | 22.5 | 539 | 645 |
| undo 4M unaligned | 902 | 891 | 19.1 | 15.9 | 209 | 150 |
| set 9.8M aligned | 3333 | 1336 | 29.3 | 27.6 | 1219 | 464 |
| undo 9.8M aligned | 1159 | 1115 | 17.9 | 18.3 | 239 | 135 |

전날 표(23.89초)와 이번 기준(14.85초)은 시각과 장비 상태가 달라 직접 비교하지 않는다. CPU 시간은 이 프로브 빌드가 기록하지 않아 미측정이다.

## 2026-12-18 서버 비용 대조와 조명 검사 범위

**결론**. 비정렬 채우기를 첫 작업으로 배치했을 때와 마지막에 배치했을 때 최대 MSPT 중앙값은 20.94ms와 10.89ms였다. 서버 저장에 쓰이는 팔레트 직렬화 표본도 달랐다. 마지막에도 조명 큐의 배열 재할당 표본은 437MiB였고 완료까지 1.75초가 걸렸다. 저장 부하와 GC가 일부 지연에 기여하며, 바닐라 조명 전파에도 별도 비용이 남는다.

- **적용한 방법**. 직접 하늘광이 닿는 부분 섹션에서 차광 경계의 위·아래를 검사했다. 교차 실행 3회에서 비정렬 채우기 조명 안정 시간이 5.6%, 별도 연속 실행 32쌍에서 9.3% 줄었다. 연속 실행의 전체 틱 P99는 오히려 5.3% 높았다. 처리 시간과 할당량을 줄인 변경으로 채택했으며 틱 지연 개선은 확인하지 못했다.
- **플랫폼 비교**. Paper + FAWE는 완료 합계 7.62초, Moonrise MEMORY는 8.78초였다. Moonrise는 세 이력 모드 모두 12건 중 6건을 더 빨리 마쳤고 12건 모두 P99가 낮았다. Vanilla DISK 비정렬 채우기는 2,934ms로 외부 비교군의 586ms보다 느렸다. ScalableLux는 동기식 공개 API를 유지했다. 내부 구현에 접근하지 않고 외부 명령으로 비교했다.
- **비교 범위**. 같은 장비에서 서버를 하나씩 띄웠다. 시드가 같은 새 월드, G1 힙 8GiB, 봇 1개, 시야·시뮬레이션 거리 각 10청크, 압축 기준 256바이트, 준비 작업 8건, 측정 12건이다. BuildPali 편집 예산은 40ms, 전송 한도는 틱당 16청크·추정 256KiB다. 플랫폼과 이력별 순서를 순환하며 각 3회 측정했다. Paper + FAWE는 디스크 이력과 조명 모드 1을 사용했다. 서로 다른 서버의 전체 경로를 비교하므로 플러그인만의 차이로 볼 수 없다.
- **완료와 검증**. 표본 일치 후 조명과 작업 큐 및 BuildPali 전송 대기열이 연속으로 안정된 구간의 시작을 완료로 기록했다. 전 영역 검사는 별도로 수행했다. 30회 360건 모두 대상 전체에서 허용한 블록 상태를 확인했다. 혼합 재료의 좌표별 동일성, 외부 비교군과의 조명 동일성, 클라이언트 렌더 완료까지 뜻하지 않는다. 표준 측정에는 진단용 틱 이벤트와 JFR을 사용하지 않았다.
- **틱 해석**. 표준 표의 작업별 P99는 관측 틱이 적으면 최대값과 같아진다. 아래 진단 표에는 개별 틱을 모은 분위수를 따로 표시했다. 다른 시각에 실행한 절대값 차이는 알고리즘 자체의 개선율로 사용하지 않았다.

### 조명·이력 조합별 요약

각 작업의 3회 중앙값을 사용했다. 완료·할당·GC·수신량은 12개 중앙값의 합이다. 평균 MSPT는 작업별 평균의 산술평균, P99는 작업별 P99의 중앙값이다. 최대 MSPT와 틱 간격은 작업별 최댓값의 중앙값 중 가장 큰 값이다. 우세 건수는 완료 시간과 P99가 각각 Paper + FAWE보다 작은 작업 수다. 시각 표의 회차별 합계와 작업별 중앙값의 합은 계산 순서가 달라 일치하지 않을 수 있다.

| 환경 | 완료 합 (초) | 평균 MSPT | P99 | 최대 MSPT | 최대 간격 (ms) | 할당 (MiB) | GC (ms) | 수신 (MiB) | 완료 우세 | P99 우세 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 23.89 | 8.72 | 31.84 | 52.76 | 113.07 | 5,164.35 | 68 | 8.8 | 2 | 3 |
| Vanilla HYBRID | 22.21 | 8.5 | 22.54 | 59.54 | 102.43 | 5,109.94 | 73 | 8.86 | 5 | 5 |
| Vanilla MEMORY | 24.36 | 9.4 | 29.3 | 50.34 | 87.12 | 5,249.7 | 0 | 8.81 | 3 | 4 |
| Moonrise DISK | 8.89 | 3.62 | 7.29 | 11.61 | 106.57 | 604.22 | 0 | 10.17 | 6 | 12 |
| Moonrise HYBRID | 8.8 | 3.92 | 8.82 | 12.95 | 64.11 | 597 | 71 | 10.18 | 6 | 12 |
| Moonrise MEMORY | 8.78 | 3.58 | 7.83 | 9.23 | 64.84 | 597.06 | 0 | 10.17 | 6 | 12 |
| ScalableLux DISK | 24.13 | 24.86 | 67.17 | 82.37 | 162.9 | 2,169.48 | 0 | 8.75 | 0 | 0 |
| ScalableLux HYBRID | 21.04 | 25.16 | 62.59 | 79.35 | 115.83 | 2,156.45 | 33 | 8.74 | 0 | 0 |
| ScalableLux MEMORY | 21.81 | 23.54 | 66.8 | 80.4 | 115.53 | 2,124.21 | 0 | 8.74 | 0 | 0 |
| Paper + FAWE | 7.62 | 4.72 | 18.67 | 32.02 | 80.18 | 1,329.59 | 0 | 12.77 | — | — |

### 비정렬 채우기

| 환경 | 완료 (ms) | 조명 안정 (ms) | 조명 이후 (ms) | P99 | 최대 간격 (ms) | 할당 (MiB) | GC (ms) | 수신 (KiB) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 2,934.04 | 2,934.04 | 0 | 52.76 | 93.99 | 722.5 | 68 | 1,174.31 |
| Vanilla HYBRID | 2,444.15 | 2,444.15 | 0 | 59.54 | 102.43 | 735.41 | 73 | 1,176.06 |
| Vanilla MEMORY | 2,842.83 | 2,842.83 | 0 | 29.19 | 80.4 | 660.07 | 0 | 1,174.64 |
| Moonrise DISK | 935.56 | 634.83 | 297.1 | 8.52 | 57.17 | 68.77 | 0 | 1,327.57 |
| Moonrise HYBRID | 943.03 | 647.34 | 299.75 | 8.78 | 52.85 | 69.35 | 0 | 1,329.53 |
| Moonrise MEMORY | 939.08 | 649.11 | 292.98 | 7.79 | 63.14 | 69.31 | 0 | 1,326.94 |
| ScalableLux DISK | 2,432.09 | 2,432.09 | 0 | 81.54 | 115.66 | 293.96 | 0 | 1,159.68 |
| ScalableLux HYBRID | 2,269.03 | 2,269.03 | 0 | 76.91 | 97.89 | 301.51 | 0 | 1,159.09 |
| ScalableLux MEMORY | 1,885.56 | 1,885.56 | 0 | 75.08 | 94.8 | 292.72 | 0 | 1,158.11 |
| Paper + FAWE | 586.06 | 586.06 | 0 | 25.03 | 80.18 | 141.85 | 0 | 1,700.17 |

### 비정렬 취소

| 환경 | 완료 (ms) | 조명 안정 (ms) | 조명 이후 (ms) | P99 | 최대 간격 (ms) | 할당 (MiB) | GC (ms) | 수신 (KiB) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 898.2 | 836.97 | 100.59 | 16.96 | 64.71 | 84.47 | 0 | 1,175 |
| Vanilla HYBRID | 900.34 | 827.4 | 52.32 | 18.09 | 62.42 | 91.56 | 0 | 1,169.57 |
| Vanilla MEMORY | 890.88 | 785.49 | 100.34 | 19.78 | 60.14 | 86.27 | 0 | 1,168.72 |
| Moonrise DISK | 911.34 | 483.95 | 401.3 | 5.24 | 53.07 | 55.79 | 0 | 1,428.83 |
| Moonrise HYBRID | 875.06 | 509.98 | 346.66 | 9.01 | 59.65 | 56.47 | 0 | 1,430.12 |
| Moonrise MEMORY | 901.43 | 496.7 | 397.73 | 9.23 | 64.03 | 55.83 | 0 | 1,422.27 |
| ScalableLux DISK | 1,897.66 | 1,897.66 | 0 | 66.36 | 96.78 | 129.01 | 0 | 1,157.17 |
| ScalableLux HYBRID | 1,785.15 | 1,785.15 | 0 | 61.57 | 95.05 | 126.91 | 0 | 1,157.04 |
| ScalableLux MEMORY | 1,787.62 | 1,787.62 | 0 | 66.16 | 90.9 | 125.49 | 0 | 1,155.74 |
| Paper + FAWE | 742.08 | 742.08 | 0 | 23.18 | 74.17 | 99.82 | 0 | 1,785.84 |

### 작업별 완료 시간과 P99

각 칸은 완료 시간 / P99 MSPT 순이며 단위는 ms다. 정렬·이웃 마스크·시야 안·혼합은 4,096,000블록, 비정렬은 4,000,000블록, 대형은 9,830,400블록이다.

| 환경 | 정렬 채우기 | 이웃 마스크 채우기 | 시야 안 채우기 | 혼합 채우기 | 비정렬 채우기 | 대형 채우기 |
|---|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 2,565.86 / 32.36 | 2,654.19 / 32.97 | 2,213.98 / 31.33 | 3,645.38 / 44.33 | 2,934.04 / 52.76 | 5,076.15 / 34.29 |
| Vanilla HYBRID | 2,234.81 / 34.08 | 2,437.9 / 26.98 | 2,189.03 / 36.55 | 3,651.08 / 44.51 | 2,444.15 / 59.54 | 4,931.31 / 29.11 |
| Vanilla MEMORY | 2,525.89 / 34.84 | 2,590.32 / 32.2 | 2,310.67 / 29.74 | 3,911.75 / 50.34 | 2,842.83 / 29.19 | 5,282.06 / 33.94 |
| Moonrise DISK | 314.21 / 7.18 | 433.87 / 7.4 | 680.44 / 7.69 | 1,360.06 / 6.74 | 935.56 / 8.52 | 1,143.48 / 7.63 |
| Moonrise HYBRID | 327.87 / 6.07 | 432.94 / 10.56 | 683.9 / 5.84 | 1,335.5 / 12.95 | 943.03 / 8.78 | 1,125.82 / 9.03 |
| Moonrise MEMORY | 326.27 / 7.37 | 461.42 / 8.89 | 662.35 / 6.42 | 1,316.78 / 9.16 | 939.08 / 7.79 | 1,113.12 / 7.87 |
| ScalableLux DISK | 1,763.06 / 75.74 | 1,290.53 / 67.99 | 1,699.71 / 71.49 | 2,531.04 / 66.28 | 2,432.09 / 81.54 | 2,792.16 / 72.84 |
| ScalableLux HYBRID | 1,388.3 / 62 | 1,101.13 / 63.18 | 1,533.2 / 64.32 | 2,790.07 / 79.35 | 2,269.03 / 76.91 | 2,510.21 / 74.24 |
| ScalableLux MEMORY | 2,500.1 / 66.29 | 1,293.76 / 76.61 | 1,436.61 / 67.31 | 1,914.18 / 80.4 | 1,885.56 / 75.08 | 2,056.78 / 73 |
| Paper + FAWE | 387.28 / 19.33 | 496.79 / 18.54 | 312.28 / 18.04 | 517.24 / 18.81 | 586.06 / 25.03 | 599.27 / 29.11 |

| 환경 | 정렬 취소 | 이웃 마스크 취소 | 시야 안 취소 | 혼합 취소 | 비정렬 취소 | 대형 취소 |
|---|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 541.5 / 11.06 | 494.34 / 10.05 | 642.66 / 21.39 | 799.84 / 14.7 | 898.2 / 16.96 | 1,425.84 / 32.58 |
| Vanilla HYBRID | 500.93 / 10.84 | 499.46 / 10.65 | 638.14 / 11.24 | 684.1 / 15.39 | 900.34 / 18.09 | 1,103 / 17.74 |
| Vanilla MEMORY | 627.94 / 11.54 | 558.3 / 13.5 | 635.57 / 18.4 | 773.76 / 17.61 | 890.88 / 19.78 | 1,410.56 / 29.41 |
| Moonrise DISK | 376.27 / 6.31 | 341.08 / 8.1 | 655.78 / 5.73 | 654.03 / 6.41 | 911.34 / 5.24 | 1,086.5 / 11.61 |
| Moonrise HYBRID | 361.9 / 5.09 | 336.75 / 7.33 | 647.4 / 6.76 | 657.78 / 9.46 | 875.06 / 9.01 | 1,072.75 / 8.86 |
| Moonrise MEMORY | 364.79 / 3.96 | 340.88 / 7.88 | 642.48 / 6.42 | 652.23 / 5.85 | 901.43 / 9.23 | 1,061.34 / 8.6 |
| ScalableLux DISK | 1,963.05 / 60.06 | 1,733.93 / 58.25 | 1,206.03 / 59.56 | 2,394 / 65.25 | 1,897.66 / 66.36 | 2,424.38 / 82.37 |
| ScalableLux HYBRID | 1,620.93 / 61.97 | 972.33 / 57.63 | 1,246.84 / 55.65 | 1,481.31 / 58.07 | 1,785.15 / 61.57 | 2,336.92 / 67.27 |
| ScalableLux MEMORY | 1,688.2 / 57.86 | 1,678.9 / 57.21 | 1,352.46 / 54.2 | 1,522.99 / 60.04 | 1,787.62 / 66.16 | 2,692.27 / 67.78 |
| Paper + FAWE | 675.72 / 16.52 | 634.04 / 16.9 | 640.41 / 16.74 | 695.22 / 14.36 | 742.08 / 23.18 | 1,333.95 / 32.02 |

### 측정 시각과 빌드

한국 시각으로 결과를 기록한 때다. 빌드 열은 실행한 계측 JAR의 SHA-256 앞 10자리다. 외부 비교군에는 플러그인 파일의 해시를 사용했다.

| 환경 | 빌드 | 1회 | 2회 | 3회 | 12건 완료 합 범위 (초) | 비정렬 채우기 P99 범위 (ms) |
|---|---|---:|---:|---:|---:|---:|
| Vanilla DISK | `eb5ff86cd8` | 21:25:07 | 22:30:02 | 22:57:56 | 20.94~25.71 | 38.08~97.12 |
| Vanilla HYBRID | `eb5ff86cd8` | 21:37:00 | 22:03:03 | 23:09:37 | 20.98~24.42 | 27.44~72.01 |
| Vanilla MEMORY | `eb5ff86cd8` | 21:48:16 | 22:14:40 | 22:42:38 | 22.67~25.85 | 27.66~53.39 |
| Moonrise DISK | `eb5ff86cd8` | 21:28:28 | 22:33:34 | 23:40:20 | 8.88~8.91 | 7.77~9.34 |
| Moonrise HYBRID | `eb5ff86cd8` | 23:21:37 | 22:06:14 | 23:13:06 | 8.77~8.87 | 6.28~13.16 |
| Moonrise MEMORY | `eb5ff86cd8` | 23:37:05 | 23:27:35 | 23:30:48 | 8.75~8.9 | 6.22~9.71 |
| ScalableLux DISK | `eb5ff86cd8` | 21:33:18 | 22:38:34 | 23:05:41 | 23.73~39.2 | 77.35~115.15 |
| ScalableLux HYBRID | `eb5ff86cd8` | 21:44:31 | 22:11:02 | 23:18:11 | 21.46~31.18 | 55.84~81.61 |
| ScalableLux MEMORY | `eb5ff86cd8` | 21:55:55 | 22:22:17 | 22:50:25 | 20.22~36.08 | 65.78~76.99 |
| Paper + FAWE | `36a925a1d9` | 21:59:25 | 22:26:03 | 22:53:59 | 7.21~7.74 | 23.71~26.28 |

### 유휴 서버와 기본 명령 대조

진단 서버에서는 JFR로 각 틱의 시작·끝과 작업 번호를 기록했다. 같은 준비 작업 8건과 관전자 위치 이동 후 편집을 멈춘 63초 중 앞 2초와 끝 1초를 제외했다. 봇 1개와 강제 로드 청크는 유지했다. 유휴는 편집이 없는 구간을 뜻하며 월드 생성과 저장은 계속될 수 있다. 각 환경 한 회, Fabric 이력은 DISK다. 할당량은 전체 JVM 스레드 누적값의 차이다. 시간 단위는 ms, 기록 시각은 한국 시각이다.

| 환경 | 결과 시각 | 유효 틱 | 평균 MSPT | P95 | P99 | P99.9 | 최대 MSPT | 최대 간격 | 할당 MiB/s |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Vanilla | 20:26:16 | 1200 | 4.908 | 8.736 | 12.905 | 16.611 | 19.515 | 77.39 | 14.02 |
| Moonrise | 19:40:56 | 1200 | 2.576 | 4.424 | 6.185 | 8.024 | 9.026 | 61.32 | 3.82 |
| ScalableLux | 19:45:42 | 1200 | 4.973 | 8.459 | 11.162 | 14.406 | 17.789 | 64.43 | 11.12 |
| Paper + FAWE | 19:37:24 | 1200 | 2.437 | 3.952 | 6.008 | 13.123 | 18.199 | 85.79 | 3.2 |

동일 서버·동일 좌표에서 400만 블록을 편집기로 채우고 취소한 뒤, 명령 한도를 500만으로 올린 진단 서버에서 기본 명령으로 돌과 공기를 차례로 채웠다. 기본 명령은 콘솔에서 실행해 이력 생성 확인만 해당하지 않는다. 각 작업은 조명·작업 큐 안정과 전 영역 검사를 거쳤다. 공기 채우기는 이력 복원과 비용이 다르다. 콘솔 명령은 틱 경계 밖에서도 실행되어 MSPT만 보면 긴 멈춤을 놓친다. 명령의 시간은 완료 / 최대 틱 간격으로 표시한다. 이 한도 변경은 전체 비교에 사용하지 않았다.

| 환경 | 편집기 채우기 | 편집기 취소 | 기본 돌 채우기 | 기본 공기 채우기 |
|---|---:|---:|---:|---:|
| Vanilla | 2,462.36 / 78.45 | 990.69 / 70.26 | 27,710.28 / 13,590.16 | 13,722.12 / 13,727.9 |
| Moonrise | 948.33 / 53.96 | 868.67 / 53.43 | 6,826.46 / 6,865.99 | 6,410.17 / 6,410.51 |
| ScalableLux | 1,642.17 / 90.93 | 1,502.67 / 84.38 | 10,160.99 / 9,494.67 | 10,549.91 / 9,385.65 |
| Paper + FAWE | 470.24 / 66.15 | 324.76 / 63.76 | 8,882.19 / 8,927.91 | 10,323 / 10,366.99 |

### 실행 순서와 서버 저장 비용

매번 새 월드로 시작했다. 독립은 준비 후 비정렬 채우기·취소만 실행했다. 순서 교차에서는 나머지 다섯 쌍의 순서를 고정하고 비정렬 쌍을 1·4·6번째에 넣었다. 시야 조건을 맞추기 위해 첫 작업 전에 같은 위치로 이동했다. 표준 순서는 기존대로 세 번째 쌍 직전에 이동했고 비정렬은 다섯 번째다. 처음·중간·마지막의 실행 순서도 회차마다 순환했다. 수치는 각 회차 비정렬 채우기의 중앙값이다.

| 구성 | 결과 시각 | 완료 | 최대 MSPT | 최대 간격 | 직렬화 표본 MiB | 조명 큐 표본 MiB | GC와 겹친 피크 횟수 |
|---|---|---:|---:|---:|---:|---:|---:|
| 독립 | 19:24:05, 19:57:23, 20:15:15 | 1,661.97 | 23.86 | 60.99 | 108.43 | 446.15 | 1 |
| 처음 | 19:27:09, 19:54:59, 20:06:41 | 1,689.61 | 20.94 | 62.19 | 102.31 | 439.95 | 0 |
| 중간 | 19:30:20, 19:48:47, 20:09:47 | 1,596.67 | 19.04 | 60.93 | 34.68 | 435.24 | 0 |
| 마지막 | 19:33:28, 19:51:52, 20:03:34 | 1,745.45 | 10.89 | 56.34 | 3.99 | 436.83 | 0 |
| 표준 | 19:12:13, 20:00:28, 20:12:53 | 1,582.6 | 19.95 | 60.79 | 36.71 | 530.14 | 0 |

직렬화는 메인 스레드의 팔레트 직렬화 지점, 조명 큐는 조명 호출 스택에서 관측한 FIFO 배열 크기 변경 지점의 JFR 할당 표본 가중치다. 첫 작업에서 마지막 작업으로 갈수록 직렬화 표본과 피크가 함께 낮아졌다. 반면 조명 큐는 마지막에도 수백 MiB였다. 이동 이후 경과 시간, 청크 저장, JIT, 누적 편집이 함께 변하므로 순서만의 인과 효과나 저장 비용의 정확한 비율로 해석할 수 없다. 유휴 MSPT를 작업 MSPT에서 일괄 차감하지 않았다.

### 개별 틱과 GC 정지

Vanilla DISK 한 서버에서 비정렬 채우기와 취소를 32쌍 연속 실행했다. 준비·선택·검증·대기와 시작 시점에 진행 중이던 부분 틱은 제외했다. 작업마다 안정 확인 구간까지의 완전한 틱을 모아 오름차순에서 ⌈p × n⌉번째 값을 썼다. 간격은 직전 틱 종료부터 이번 틱 종료까지다. 두 GC 열은 JFR 최상위 GC 정지 구간과 각각 실행 시간·종료 간격이 겹친 틱 수다. 취소의 P99.9는 표본 수가 1,000 미만이라 최대와 같다.

| 작업 | 틱 수 | 평균 MSPT | P95 | P99 | P99.9 | 최대 MSPT | 최대 간격 | 실행 중 GC | 간격 중 GC |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 채우기 | 1317 | 5.67 | 15.51 | 19.52 | 21.5 | 24.3 | 127.42 | 4 | 20 |
| 취소 | 873 | 5.7 | 14.6 | 18.27 | 68.4 | 68.4 | 115.59 | 0 | 0 |
| 합계 | 2190 | 5.68 | 15.17 | 18.73 | 23.02 | 68.4 | 127.42 | 4 | 20 |

가장 긴 간격 127.42ms 중 76.96ms가 GC 정지와 겹쳤다. 최대 MSPT 68.40ms에서는 GC가 겹치지 않았고 메인 스레드의 팔레트 직렬화 표본이 있었다. 20ms를 넘은 12개 틱 중 GC가 실행 중 겹친 것은 한 건이다. 이 실험은 20:22:02에 끝났다. 진단용 Fabric 빌드는 `d202dfb4ab`다.

### 직접 하늘광 검사 후보

같은 계측 빌드에서 검사할 면만 바꿔 세 순서를 순환했다. Vanilla DISK 표준 12개 작업 중 비정렬 채우기의 회차별 중앙값이다. 검사 시간은 조명 워커에서 상자 좌표를 검사 큐에 넣은 누적 시간이며 전파 완료와 구분한다.

| 검사 방법 | 결과 시각 | 검사 | 조명 안정 | 평균 MSPT | P99 | 최대 간격 | 할당 MiB | GC | 사용자 CPU |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 여섯 면 | 20:43:01, 20:50:20, 20:58:00 | 36.25 | 2,771.92 | 10.06 | 37.52 | 96.19 | 833.95 | 58 | 6,906.25 |
| 위·아래 | 20:39:24, 20:46:37, 21:05:39 | 20.14 | 2,615.63 | 10.28 | 29.97 | 83.73 | 774.76 | 46 | 7,062.5 |
| 윗면 | 20:35:45, 20:54:09, 21:01:52 | 13.9 | 2,835.42 | 10.42 | 37.04 | 90.51 | 797.34 | 50 | 6,375 |

후보 빌드 `dfd16fbad7`에서 두 면 방식은 여섯 면 대비 검사 44.4%, 조명 안정 5.6%, 할당 7.1% 감소를 기록했다. 평균 MSPT와 사용자 CPU는 증가했고 두 면의 회차별 P99는 29.97·70.39·26.68ms여서 지속적인 P99 개선은 확정하지 않았다. 윗면만 검사하면 검사 시간은 가장 짧지만 조명 안정은 더 늦었다. 직접 하늘에 열린 균일한 공기가 완전 차광 상태로 바뀌고 블록광 갱신이 필요 없는 경우에만 위·아래 두 면에서 모든 열을 검사한다. 지붕 아래와 측면광이 있는 영역에는 기존 검사 범위를 유지한다.


### 같은 시간대의 연속 실행 재검증

진단용 빌드 두 개로 각각 새 서버에서 같은 32쌍을 실행했다. 위 표의 최초 장기 진단과 별개다. 완료·조명 안정·검사·할당은 작업별 중앙값, 실행 시간과 간격은 작업 유형별 전체 틱, GC는 작업별 GC 시간의 합이다. 검사 열은 부분 섹션의 상자 검사만 집계했다. 검사값 0은 다른 조명 작업이 없었다는 의미가 아니다.

| 방법과 작업 | 결과 시각 | 빌드 | 틱 수 | 완료 | 조명 안정 | 검사 | 평균 MSPT | P95 | P99 | P99.9 | 최대 MSPT | 최대 간격 | 할당 MiB | GC 합 |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 여섯 면 채우기 | 23:49:52 | `d202dfb4ab` | 2105 | 2,639.39 | 2,639.39 | 25.52 | 7.61 | 22.29 | 27.97 | 37.20 | 55.53 | 164.55 | 600.25 | 261 |
| 여섯 면 취소 | 23:49:52 | `d202dfb4ab` | 877 | 899.27 | 790.64 | 0.00 | 6.47 | 12.05 | 18.50 | 27.71 | 27.71 | 77.45 | 90.93 | 0 |
| 위·아래 채우기 | 23:57:47 | `9e6df19259` | 1824 | 2,393.53 | 2,393.53 | 9.89 | 7.83 | 23.85 | 29.46 | 55.59 | 90.78 | 114.60 | 563.25 | 226 |
| 위·아래 취소 | 23:57:47 | `9e6df19259` | 879 | 899.22 | 781.38 | 0.00 | 7.24 | 20.28 | 24.76 | 30.09 | 30.09 | 78.78 | 92.24 | 64 |

채우기에서 두 면 검사로 검사 시간 61.2%, 완료 시간 9.3%, 할당량 6.2%가 줄었다. 채우기 작업별 P99 중앙값은 25.05ms와 21.98ms였지만 전체 틱의 P99는 27.97ms와 29.46ms였다. 후자는 긴 작업이 더 많은 틱을 제공한다. 두 면 검사에서 채우기 최대 90.78ms는 GC와 겹치지 않았고 해당 틱의 메인 스레드 실행 표본이 없어 원인은 미확정이다. 취소 완료 시간은 비슷했고 전체 틱 P99는 높아졌다. 연속 실행은 방법별 서버 한 회씩이므로 호스트 부하나 순서 효과가 남을 수 있다.

### 검증 범위와 제외한 실행

- 기존 비교 기준과 대조한 BuildPali 324건에서 영역 내부와 한 칸 경계의 하늘광·블록광 및 바깥 블록 상태 해시가 일치했다. 월드 상단은 높이 한도에서 잘랐다. 추가 하단 32칸은 비정렬에서 일치했고 다른 작업 일부는 새 월드마다 달랐다.
- 같은 월드의 기본 명령과 정렬·비정렬·발광석 벽·부분 지붕의 채우기와 복원을 비교했다. 측면과 위 15칸, 아래 32칸까지 비교했다. 최종 빌드 첫 실행은 발광석 벽을 없앤 위치에서 지붕 검사 2건의 블록광이 달랐다. 기본 명령으로 채웠다가 공기로 되돌려도 원래 블록광과 달랐다. 같은 배치 재실행과 지붕을 별도 위치에 둔 대조는 기준·최종 빌드 모두 각 8건이 일치했다. 최초 차이의 원인은 아직 확인하지 못했다.
- Moonrise의 월드 준비 중 청크 오류 7회는 측정 시작 전 연결이 닫혀 같은 조건의 새 서버로 재시도했다. 성공한 9회만 비교 표에 포함했다. Fabric 진단에서 서버가 거부한 명령 표기 1회는 제외하고 해당 서버의 기본 명령으로 재실행했다. 외부 비교군에는 BuildPali의 전송 대기열 센서가 없다.

### 전체 조합의 작업별 지표

V는 Vanilla, M은 Moonrise, S는 ScalableLux다. 이력 모드는 D가 DISK, H가 HYBRID, M이 MEMORY다. 마지막 열은 Paper + FAWE다. 값이 없거나 해당 단계가 계측되지 않은 칸은 —로 표시했다.

<details>
<summary>정렬 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 1.6 | 1.83 | 1.62 | 13.04 | 12.49 | 12.55 | 2.32 | 2.95 | 1.64 | 10.58 |
| 표본 일치 (ms) | 109.68 | 94.84 | 111.12 | 65.35 | 78.09 | 80.37 | 143.89 | 141.98 | 157.87 | 20.66 |
| 완료 (ms) | 2,565.86 | 2,234.81 | 2,525.89 | 314.21 | 327.87 | 326.27 | 1,763.06 | 1,388.3 | 2,500.1 | 387.28 |
| 작업 큐 안정 (ms) | 109.68 | 94.84 | 111.12 | 65.35 | 78.09 | 80.37 | 143.89 | 141.98 | 157.87 | 270.83 |
| 조명 안정 (ms) | 2,565.86 | 2,234.81 | 2,525.89 | 314.21 | 327.87 | 326.27 | 1,763.06 | 1,388.3 | 2,500.1 | 387.28 |
| 전송 큐 안정 (ms) | 109.68 | 94.84 | 111.12 | 65.35 | 78.09 | 80.37 | 143.89 | 141.98 | 157.87 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 3,015.39 | 2,683.77 | 2,978.39 | 763.45 | 776.01 | 773.93 | 2,211.59 | 1,821.89 | 2,947.24 | 821.53 |
| 평균 MSPT (ms) | 10.32 | 11.25 | 11.64 | 3.66 | 3.38 | 3.5 | 22.29 | 22.56 | 16.75 | 5.37 |
| P99 MSPT (ms) | 32.36 | 34.08 | 34.84 | 7.18 | 6.07 | 7.37 | 75.74 | 62 | 66.29 | 19.33 |
| 최대 MSPT (ms) | 32.36 | 34.08 | 34.84 | 7.18 | 6.07 | 7.37 | 75.74 | 67.2 | 66.29 | 19.33 |
| 평균 틱 간격 (ms) | 49.98 | 49.84 | 49.97 | 49.89 | 49.99 | 50.04 | 49.97 | 50 | 49.99 | 49.91 |
| 최대 틱 간격 (ms) | 68.97 | 75.8 | 72.31 | 52.8 | 53.33 | 61.38 | 115.43 | 115.83 | 109.94 | 73.45 |
| 표본까지 최대 MSPT (ms) | 25.67 | 26.06 | 29.54 | 5.27 | 5.68 | 4.25 | 71.24 | 67.2 | 66.29 | 10.75 |
| 표본까지 최대 간격 (ms) | 67.68 | 61.84 | 65.17 | 50.58 | 52.53 | 50.82 | 115.43 | 115.83 | 109.94 | 20.66 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 3,516.02 | 3,118.29 | 3,484.76 | 1,434.69 | 1,377.75 | 1,480.31 | 1,185.46 | 1,896.97 | 2,755.29 | 1,382.54 |
| 프로세스 관측 (ms) | 3,031.16 | 2,774.48 | 3,026.65 | 1,006.15 | 1,006.26 | 1,006.47 | 2,300.34 | 2,038.84 | 3,053.32 | 1,005.67 |
| 사용자 CPU (ms) | 3,281.25 | 3,421.88 | 3,546.88 | 578.12 | 562.5 | 390.62 | 1,796.88 | 1,484.38 | 1,359.38 | 1,343.75 |
| 커널 CPU (ms) | 390.62 | 453.12 | 453.12 | 78.12 | 93.75 | 31.25 | 203.12 | 109.38 | 156.25 | 296.88 |
| 표본까지 틱 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 1 |
| 관측 틱 | 61 | 54 | 60 | 16 | 16 | 16 | 45 | 37 | 59 | 17 |
| 총 할당 (MiB) | 638.85 | 661.39 | 659.79 | 16.92 | 15.35 | 16.26 | 184.94 | 190.27 | 196.36 | 81.18 |
| 시작 힙 (MiB) | 2,554 | 1,607 | 3,571 | 2,470 | 3,610 | 1,651 | 3,076 | 3,182 | 2,628 | 3,724 |
| 관측 최대 힙 (MiB) | 3,256 | 2,363 | 4,279 | 2,488 | 3,624 | 1,667 | 3,241 | 3,420 | 2,828 | 3,798 |
| 완료 힙 (MiB) | 3,256 | 2,363 | 4,279 | 2,488 | 3,624 | 1,667 | 3,241 | 3,420 | 2,828 | 3,798 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 121.14 | 125.89 | 128.81 | 65.22 | 66.77 | 40.39 | 84.17 | 77.4 | 63.62 | 183.33 |
| 시작 RSS (MiB) | 5,993.3 | 6,071.89 | 6,008.93 | 4,999.69 | 6,055.02 | 5,955.82 | 5,945.83 | 5,902.14 | 5,223.04 | 6,224.33 |
| 관측 최대 RSS (MiB) | 6,424.81 | 6,460.24 | 6,441.45 | 5,004.77 | 6,055.24 | 5,968.33 | 5,946.17 | 5,902.29 | 5,223.32 | 6,227.09 |
| 종료 RSS (MiB) | 6,424.81 | 6,460.24 | 6,441.45 | 5,001.91 | 5,948.62 | 5,968.33 | 5,946.14 | 5,902.29 | 5,223.32 | 6,224.98 |
| 프로세스 읽기 (B) | 0 | 0 | 140 | 0 | 0 | 0 | 0 | 0 | 140 | 16 |
| 프로세스 쓰기 (B) | 3,172,451 | 3,820,862 | 3,722,567 | 2,860 | 0 | 0 | 2,347,008 | 2,520,414 | 2,485,230 | 30,102 |
| 읽기 횟수 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 1 | 2 |
| 쓰기 횟수 | 383 | 456 | 443 | 2 | 0 | 0 | 286 | 304 | 300 | 21 |
| 봇 수신 (B) | 3,820 | 3,553 | 3,232 | 3,320 | 2,855 | 3,502 | 1,408 | 1,423 | 1,962 | 1,334 |
| 압축 해제 (B) | 16,701 | 14,822 | 16,686 | 16,701 | 8,095 | 20,991 | 1,212 | 1,227 | 1,682 | 10,873 |
| 전체 패킷 | 173 | 156 | 73 | 116 | 116 | 121 | 98 | 98 | 140 | 63 |
| 월드 패킷 | 33 | 34 | 36 | 17 | 16 | 16 | 2 | 3 | 2 | 12 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 패킷 | 19 | 19 | 17 | 7 | 9 | 4 | 1 | 0 | 2 | 7 |
| 블록 패킷 | 9 | 11 | 10 | 8 | 5 | 8 | 2 | 3 | 2 | 4 |
| 조명 패킷 | 5 | 5 | 6 | 3 | 1 | 5 | 0 | 0 | 0 | 2 |
| 상자 쓰기 (누적 ms) | 16.51 | 15.22 | 18.41 | 9.28 | 12.33 | 9.14 | 8.2 | 8.3 | 7.08 | — |
| 하늘광 제출 (누적 ms) | 3.18 | 3.79 | 3.22 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.05 | 0.02 | 0.03 | 0.19 | 0.33 | 0.16 | 0.18 | 0.22 | 0.17 | — |
| 높이맵 재구성 (누적 ms) | 0.06 | 0.05 | 0.08 | 0.03 | 0.06 | 0.03 | 0.02 | 0.02 | 0.03 | — |
| 이력 직렬화 (누적 ms) | 5.87 | — | — | 6.1 | — | — | 6.32 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 1.32 | 1.19 | 1.03 | 0.9 | 1.27 | 0.79 | 0.67 | 0.89 | 0.68 | — |
| 틱 전송 처리 (누적 ms) | 0.67 | 0.53 | 0.69 | 0.44 | 0.59 | 0.59 | 0.44 | 0.58 | 0.58 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.46 | 0.47 | 0.35 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 536.93 | 525.51 | 526.07 | — |

</details>

<details>
<summary>정렬 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 7.56 | 8.18 | 6.52 | 10.89 | 11.32 | 11.23 | 2.09 | 2.53 | 2.43 | 6.06 |
| 표본 일치 (ms) | 143.5 | 140.81 | 185 | 111.18 | 49.79 | 115.93 | 168.91 | 132.71 | 129.27 | 413.22 |
| 완료 (ms) | 541.5 | 500.93 | 627.94 | 376.27 | 361.9 | 364.79 | 1,963.05 | 1,620.93 | 1,688.2 | 675.72 |
| 작업 큐 안정 (ms) | 143.5 | 140.81 | 185 | 111.18 | 49.79 | 115.93 | 168.91 | 132.71 | 129.27 | 413.22 |
| 조명 안정 (ms) | 541.5 | 500.93 | 627.94 | 376.27 | 361.9 | 364.79 | 1,963.05 | 1,620.93 | 1,688.2 | 675.72 |
| 전송 큐 안정 (ms) | 143.5 | 140.81 | 185 | 111.18 | 49.79 | 115.93 | 168.91 | 132.71 | 129.27 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 989.02 | 951.2 | 1,077.71 | 825.21 | 813.09 | 814.8 | 2,413.53 | 2,069.7 | 2,137.81 | 1,111.57 |
| 평균 MSPT (ms) | 6.81 | 7.17 | 7.93 | 3.42 | 3.85 | 3 | 22.84 | 21.56 | 17.61 | 4.95 |
| P99 MSPT (ms) | 11.06 | 10.84 | 11.54 | 6.31 | 5.09 | 3.96 | 60.06 | 61.97 | 57.86 | 16.52 |
| 최대 MSPT (ms) | 11.06 | 10.84 | 11.54 | 6.31 | 5.09 | 3.96 | 60.26 | 74.28 | 62.7 | 16.52 |
| 평균 틱 간격 (ms) | 49.66 | 49.95 | 50.02 | 50.02 | 50.02 | 49.95 | 50.02 | 49.99 | 50.02 | 49.97 |
| 최대 틱 간격 (ms) | 62.16 | 57.1 | 60.33 | 53.6 | 53.51 | 62.35 | 101.01 | 98.07 | 103.87 | 68.62 |
| 표본까지 최대 MSPT (ms) | 11.06 | 10.84 | 11.54 | 5.87 | 4.14 | 3.96 | 55.82 | 52.62 | 47.69 | 5.82 |
| 표본까지 최대 간격 (ms) | 52.39 | 57.1 | 60.33 | 52.35 | 49.79 | 57.28 | 101.01 | 94.15 | 92.41 | 60.96 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,457.12 | 1,391.58 | 1,670.39 | 1,459.83 | 1,412.68 | 1,438.03 | 2,814.64 | 2,569.99 | 2,460.51 | 1,632.97 |
| 프로세스 관측 (ms) | 1,005.71 | 1,006.56 | 1,258.56 | 1,011.3 | 1,005.34 | 1,006.07 | 2,414.17 | 2,084.88 | 2,359.52 | 1,256.95 |
| 사용자 CPU (ms) | 1,328.12 | 1,328.12 | 1,656.25 | 1,234.38 | 1,203.12 | 1,156.25 | 3,062.5 | 2,984.38 | 3,156.25 | 1,593.75 |
| 커널 CPU (ms) | 140.62 | 109.38 | 93.75 | 93.75 | 62.5 | 187.5 | 312.5 | 203.12 | 328.12 | 421.88 |
| 표본까지 틱 | 3 | 3 | 4 | 3 | 1 | 3 | 3 | 2 | 2 | 9 |
| 관측 틱 | 20 | 19 | 22 | 17 | 17 | 17 | 49 | 42 | 43 | 23 |
| 총 할당 (MiB) | 39.2 | 38.29 | 42.88 | 12.97 | 12.43 | 12.33 | 72.68 | 71.63 | 124.82 | 72.18 |
| 시작 힙 (MiB) | 3,284 | 2,393 | 4,319 | 2,498 | 3,636 | 1,681 | 3,305 | 3,452 | 2,876 | 3,828 |
| 관측 최대 힙 (MiB) | 3,342 | 2,445 | 4,378 | 2,512 | 3,650 | 1,693 | 3,602 | 3,712 | 3,194 | 3,902 |
| 완료 힙 (MiB) | 3,342 | 2,445 | 4,378 | 2,512 | 3,650 | 1,693 | 3,602 | 3,432 | 3,194 | 3,902 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 146.04 | 150.58 | 142.77 | 131.33 | 139.79 | 127.05 | 74.21 | 83.94 | 73.37 | 175.28 |
| 시작 RSS (MiB) | 6,424.87 | 6,472.25 | 6,441.62 | 5,001.88 | 5,956.05 | 5,969.65 | 5,946.21 | 5,902.34 | 5,223.46 | 6,225.01 |
| 관측 최대 RSS (MiB) | 6,445.25 | 6,526.61 | 6,463.81 | 5,007.97 | 5,994.77 | 6,010.08 | 5,958.98 | 5,998.34 | 5,238.94 | 6,229.55 |
| 종료 RSS (MiB) | 6,439.31 | 6,522.43 | 6,458.6 | 5,007.97 | 5,993.01 | 6,008.32 | 5,953.89 | 5,993.71 | 5,233.92 | 6,225.46 |
| 프로세스 읽기 (B) | 2,862 | 0 | 0 | 2,860 | 0 | 0 | 2,862 | 0 | 0 | 4,864 |
| 프로세스 쓰기 (B) | 29,162 | 33,438 | 16,235 | 0 | 0 | 0 | 344,495 | 266,371 | 1,171,929 | 50,384 |
| 읽기 횟수 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 3 | 4 | 2 | 0 | 0 | 0 | 41 | 46 | 136 | 30 |
| 봇 수신 (B) | 2,471 | 2,003 | 1,955 | 3,875 | 3,320 | 3,624 | 1,986 | 1,575 | 1,766 | 1,843 |
| 압축 해제 (B) | 13,076 | 9,378 | 11,663 | 25,322 | 12,917 | 18,968 | 1,738 | 1,371 | 1,540 | 17,565 |
| 전체 패킷 | 78 | 75 | 42 | 126 | 121 | 124 | 124 | 102 | 113 | 64 |
| 월드 패킷 | 16 | 15 | 17 | 17 | 12 | 15 | 4 | 3 | 4 | 14 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 패킷 | 7 | 7 | 8 | 10 | 6 | 9 | 0 | 1 | 1 | 8 |
| 블록 패킷 | 5 | 4 | 5 | 1 | 4 | 8 | 4 | 3 | 3 | 2 |
| 조명 패킷 | 6 | 4 | 4 | 5 | 2 | 4 | 0 | 0 | 0 | 4 |
| 하늘광 제출 (누적 ms) | 3.35 | 3.75 | 4.52 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.05 | 0.05 | 0.07 | 0.6 | 0.28 | 0.43 | 0.75 | 0.28 | 0.44 | — |
| 높이맵 재구성 (누적 ms) | 50.73 | 48.76 | 50.1 | 43.2 | 16.87 | 46.2 | 60.14 | 31.46 | 29.51 | — |
| 복원 (누적 ms) | 73.19 | 68.34 | 92.06 | 53.22 | 27.03 | 57.59 | 74.93 | 44.2 | 42.1 | — |
| 이력 역직렬화 (누적 ms) | 1.4 | — | — | 1.92 | — | — | 1.96 | — | — | — |
| 틱 전송 처리 (누적 ms) | 0.33 | 0.39 | 0.52 | 0.72 | 0.43 | 0.68 | 0.43 | 0.58 | 0.63 | — |
| 청크 쓰기 대기 (누적 ms) | 50,043.24 | 40,173 | 60,891.58 | 39,030.74 | 15,168.93 | 35,207.86 | 63,102.53 | 27,219.82 | 27,650.49 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.41 | 0.44 | 0.57 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 717.82 | 700.72 | 721.01 | — |

</details>

<details>
<summary>이웃 마스크 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 1.54 | 1.68 | 1.58 | 9.44 | 9.46 | 8.88 | 3.17 | 3.72 | 3.17 | 8.24 |
| 표본 일치 (ms) | 190.73 | 192.39 | 201.23 | 180.83 | 182.47 | 206.67 | 244.35 | 226.66 | 283.78 | 201.4 |
| 완료 (ms) | 2,654.19 | 2,437.9 | 2,590.32 | 433.87 | 432.94 | 461.42 | 1,290.53 | 1,101.13 | 1,293.76 | 496.79 |
| 작업 큐 안정 (ms) | 190.73 | 192.39 | 201.23 | 180.83 | 182.47 | 206.67 | 244.35 | 226.66 | 283.78 | 432.47 |
| 조명 안정 (ms) | 2,654.19 | 2,437.9 | 2,590.32 | 433.87 | 432.94 | 461.42 | 1,290.53 | 1,101.13 | 1,293.76 | 496.79 |
| 전송 큐 안정 (ms) | 190.73 | 192.39 | 201.23 | 180.83 | 182.47 | 206.67 | 244.35 | 226.66 | 283.78 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 3,100.1 | 2,887.18 | 3,037.63 | 874.77 | 882.94 | 904.39 | 1,740.09 | 1,497.65 | 1,744.39 | 932.09 |
| 평균 MSPT (ms) | 9.93 | 10.69 | 10.43 | 3.83 | 3.65 | 3.98 | 26.06 | 29 | 24.38 | 6.08 |
| P99 MSPT (ms) | 32.97 | 26.98 | 32.2 | 7.4 | 10.56 | 8.89 | 67.99 | 63.18 | 76.61 | 18.54 |
| 최대 MSPT (ms) | 32.97 | 26.98 | 32.2 | 7.4 | 10.56 | 8.89 | 67.99 | 63.18 | 76.61 | 18.54 |
| 평균 틱 간격 (ms) | 50.03 | 50 | 50.02 | 50.01 | 50.01 | 50.22 | 50 | 50.52 | 50.04 | 49.84 |
| 최대 틱 간격 (ms) | 78.03 | 69.38 | 70.21 | 55.7 | 57.37 | 62.32 | 105.34 | 95.52 | 102.29 | 65.92 |
| 표본까지 최대 MSPT (ms) | 9.9 | 14.27 | 14.74 | 7.4 | 3.94 | 4.2 | 66.86 | 51.47 | 76.61 | 17.49 |
| 표본까지 최대 간격 (ms) | 59.84 | 54.37 | 65 | 55.7 | 51.32 | 58.47 | 105.34 | 95.52 | 102.29 | 57.9 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 3,762.87 | 3,486.59 | 3,458.94 | 1,431.32 | 1,311.49 | 1,312.37 | 1,941.7 | 1,534.3 | 1,915.95 | 1,414.96 |
| 프로세스 관측 (ms) | 3,307.87 | 3,024.31 | 3,044.35 | 1,007.43 | 1,007.27 | 1,011.9 | 1,843.35 | 1,604.24 | 1,864.08 | 1,010.51 |
| 사용자 CPU (ms) | 6,265.62 | 6,359.38 | 5,921.88 | 1,468.75 | 1,515.62 | 1,656.25 | 4,218.75 | 3,671.88 | 3,375 | 2,156.25 |
| 커널 CPU (ms) | 640.62 | 687.5 | 468.75 | 265.62 | 203.12 | 234.38 | 375 | 375 | 343.75 | 468.75 |
| 표본까지 틱 | 4 | 4 | 4 | 4 | 4 | 4 | 4 | 4 | 5 | 5 |
| 관측 틱 | 62 | 58 | 61 | 18 | 18 | 18 | 35 | 30 | 35 | 19 |
| 총 할당 (MiB) | 643.52 | 655.34 | 660.2 | 29.64 | 27.6 | 29.29 | 188.81 | 185.39 | 181.49 | 104.68 |
| 시작 힙 (MiB) | 3,442 | 2,491 | 4,465 | 2,526 | 3,662 | 1,709 | 3,642 | 3,460 | 3,222 | 3,948 |
| 관측 최대 힙 (MiB) | 4,156 | 3,225 | 5,169 | 2,556 | 3,698 | 1,741 | 3,838 | 3,650 | 3,428 | 4,058 |
| 완료 힙 (MiB) | 4,156 | 3,225 | 5,169 | 2,556 | 3,698 | 1,741 | 3,838 | 3,650 | 3,428 | 4,058 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 191.84 | 215.85 | 209.92 | 158.4 | 170.63 | 185.29 | 202.94 | 240.57 | 197.82 | 256.68 |
| 시작 RSS (MiB) | 6,437.79 | 6,522.55 | 6,458.66 | 5,003.66 | 5,995.73 | 6,009 | 5,953.89 | 5,993.71 | 5,233.98 | 6,225.73 |
| 관측 최대 RSS (MiB) | 6,900.47 | 6,989.03 | 6,950.33 | 5,019.75 | 6,039.97 | 6,049.86 | 5,980.7 | 6,023.96 | 5,257.2 | 6,230.52 |
| 종료 RSS (MiB) | 6,900.38 | 6,989.03 | 6,950.33 | 5,019.75 | 6,039.97 | 6,049.86 | 5,980.7 | 6,023.88 | 5,257.2 | 6,227.01 |
| 프로세스 읽기 (B) | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 8,252 |
| 프로세스 쓰기 (B) | 2,913,035 | 3,387,446 | 3,437,714 | 2,862 | 0 | 0 | 2,212,908 | 2,135,816 | 2,273,617 | 30,099 |
| 읽기 횟수 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 14 |
| 쓰기 횟수 | 354 | 404 | 408 | 2 | 0 | 0 | 273 | 262 | 276 | 21 |
| 봇 수신 (B) | 3,392 | 3,324 | 3,137 | 3,594 | 3,799 | 3,671 | 1,447 | 1,285 | 1,418 | 1,680 |
| 압축 해제 (B) | 15,339 | 12,427 | 14,377 | 21,033 | 24,719 | 21,008 | 1,257 | 1,117 | 1,228 | 19,734 |
| 전체 패킷 | 173 | 163 | 67 | 117 | 120 | 122 | 95 | 84 | 95 | 64 |
| 월드 패킷 | 36 | 29 | 32 | 15 | 15 | 17 | 3 | 1 | 3 | 14 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 패킷 | 10 | 8 | 9 | 7 | 7 | 10 | 0 | 0 | 0 | 6 |
| 블록 패킷 | 18 | 18 | 11 | 3 | 2 | 3 | 3 | 1 | 3 | 2 |
| 조명 패킷 | 5 | 5 | 5 | 5 | 5 | 4 | 0 | 0 | 0 | 4 |
| 상자 쓰기 (누적 ms) | 12.62 | 13.28 | 13.07 | 11.3 | 8.88 | 9.02 | 8.54 | 8.02 | 8.74 | — |
| 하늘광 제출 (누적 ms) | 2.48 | 2.6 | 2.96 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.02 | 0.02 | 0.02 | 0.19 | 0.08 | 0.16 | 0.19 | 0.17 | 0.18 | — |
| 높이맵 재구성 (누적 ms) | 0.03 | 0.04 | 0.04 | 0.06 | 0.03 | 0.04 | 0.03 | 0.02 | 0.02 | — |
| 패턴 평가·제출 (누적 ms) | 121.03 | 112.45 | 104.43 | 116.96 | 133.98 | 114.53 | 111.83 | 118.22 | 144.44 | — |
| 이력 직렬화 (누적 ms) | 6.42 | — | — | 6.7 | — | — | 5.22 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 1.29 | 1.01 | 1.03 | 1.25 | 1.04 | 1.03 | 0.9 | 0.89 | 0.95 | — |
| 틱 전송 처리 (누적 ms) | 0.59 | 0.69 | 0.61 | 0.44 | 0.38 | 0.46 | 0.51 | 0.41 | 0.33 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.34 | 0.35 | 0.38 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 583.37 | 561.53 | 569.57 | — |

</details>

<details>
<summary>이웃 마스크 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 8.29 | 8.2 | 7.34 | 12.01 | 12.16 | 12.02 | 2.36 | 4.21 | 2.44 | 6.46 |
| 표본 일치 (ms) | 141.57 | 103.23 | 113.28 | 83.71 | 84.05 | 96.07 | 167.66 | 133.83 | 115.3 | 370.56 |
| 완료 (ms) | 494.34 | 499.46 | 558.3 | 341.08 | 336.75 | 340.88 | 1,733.93 | 972.33 | 1,678.9 | 634.04 |
| 작업 큐 안정 (ms) | 141.57 | 103.23 | 113.28 | 83.71 | 84.05 | 96.07 | 167.66 | 133.83 | 115.3 | 381.42 |
| 조명 안정 (ms) | 494.34 | 499.46 | 558.3 | 341.08 | 336.75 | 340.88 | 1,733.93 | 972.33 | 1,678.9 | 634.04 |
| 전송 큐 안정 (ms) | 141.57 | 103.23 | 113.28 | 83.71 | 84.05 | 96.07 | 167.66 | 133.83 | 115.3 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 950.2 | 948.98 | 1,014.35 | 790.49 | 787.81 | 797.3 | 2,182.44 | 1,368.15 | 2,126.91 | 1,086.67 |
| 평균 MSPT (ms) | 6.65 | 7.32 | 7.29 | 3.79 | 4.14 | 3.69 | 21.63 | 28.36 | 24.88 | 4.99 |
| P99 MSPT (ms) | 10.05 | 10.65 | 13.5 | 8.1 | 7.33 | 7.88 | 58.25 | 57.63 | 57.21 | 16.9 |
| 최대 MSPT (ms) | 10.05 | 10.65 | 13.5 | 8.1 | 7.33 | 7.88 | 58.25 | 57.63 | 57.21 | 16.9 |
| 평균 틱 간격 (ms) | 50.14 | 50.07 | 50.04 | 49.93 | 50.03 | 50.03 | 50.03 | 49.97 | 49.98 | 49.9 |
| 최대 틱 간격 (ms) | 62.71 | 57.4 | 57.57 | 53.76 | 55.26 | 61.55 | 97.81 | 91.78 | 94.06 | 69.28 |
| 표본까지 최대 MSPT (ms) | 10.05 | 9.95 | 12.97 | 4.16 | 5.51 | 4.08 | 52.29 | 49.95 | 48.8 | 5.19 |
| 표본까지 최대 간격 (ms) | 54.24 | 53.32 | 53.24 | 49.22 | 52.84 | 49.19 | 92.26 | 91.78 | 87.54 | 64.66 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,504.62 | 1,451.23 | 1,457.7 | 1,433.86 | 1,432.2 | 1,436.33 | 1,698.25 | 1,356.69 | 2,333.39 | 1,632.6 |
| 프로세스 관측 (ms) | 1,010.28 | 1,005.61 | 1,014.54 | 1,006.37 | 1,006.07 | 1,006.97 | 2,378.19 | 1,581.22 | 2,310.18 | 1,256.58 |
| 사용자 CPU (ms) | 593.75 | 625 | 671.88 | 937.5 | 875 | 1,546.88 | 1,625 | 1,406.25 | 953.12 | 1,468.75 |
| 커널 CPU (ms) | 62.5 | 31.25 | 62.5 | 93.75 | 109.38 | 156.25 | 93.75 | 93.75 | 62.5 | 375 |
| 표본까지 틱 | 3 | 2 | 3 | 2 | 2 | 2 | 3 | 2 | 2 | 8 |
| 관측 틱 | 19 | 19 | 21 | 16 | 16 | 16 | 44 | 28 | 43 | 22 |
| 총 할당 (MiB) | 39.44 | 40.2 | 38.58 | 12.95 | 11.86 | 12.89 | 68.53 | 56.14 | 64.97 | 71.87 |
| 시작 힙 (MiB) | 4,186 | 3,263 | 3,836 | 2,568 | 3,708 | 1,753 | 3,860 | 3,690 | 3,464 | 4,088 |
| 관측 최대 힙 (MiB) | 4,240 | 3,323 | 3,894 | 2,578 | 3,720 | 1,765 | 3,920 | 3,746 | 3,528 | 4,164 |
| 완료 힙 (MiB) | 4,240 | 3,323 | 3,894 | 2,578 | 3,720 | 1,765 | 3,920 | 3,746 | 3,528 | 2,782 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 62.13 | 66.81 | 64.68 | 100.91 | 99.36 | 173.79 | 62.53 | 94.86 | 61.82 | 149.22 |
| 시작 RSS (MiB) | 6,900.44 | 6,975.86 | 6,955.84 | 5,015.52 | 6,047.2 | 6,059.7 | 5,866.34 | 6,013.99 | 5,238.95 | 6,233.96 |
| 관측 최대 RSS (MiB) | 6,914.63 | 6,990.01 | 6,955.84 | 5,015.83 | 6,094.54 | 6,101.71 | 5,880.76 | 6,018.45 | 5,239.03 | 6,296.08 |
| 종료 RSS (MiB) | 6,914.63 | 6,952.95 | 6,934.99 | 5,015.83 | 6,078.5 | 6,083.96 | 5,880.76 | 6,014.84 | 5,239.03 | 6,293.86 |
| 프로세스 읽기 (B) | 2,862 | 0 | 0 | 2,863 | 0 | 0 | 2,861 | 0 | 0 | 4,861 |
| 프로세스 쓰기 (B) | 50,273 | 34,218 | 16,527 | 0 | 0 | 0 | 79,104 | 64,330 | 95,436 | 50,384 |
| 읽기 횟수 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 6 | 4 | 2 | 0 | 0 | 0 | 10 | 8 | 12 | 30 |
| 봇 수신 (B) | 1,626 | 1,543 | 1,636 | 3,572 | 4,145 | 3,779 | 1,848 | 1,349 | 1,693 | 1,393 |
| 압축 해제 (B) | 5,244 | 5,177 | 5,252 | 18,980 | 19,472 | 21,109 | 1,612 | 1,175 | 1,479 | 21,107 |
| 전체 패킷 | 76 | 70 | 28 | 124 | 126 | 124 | 118 | 87 | 107 | 72 |
| 월드 패킷 | 13 | 11 | 12 | 17 | 15 | 17 | 1 | 2 | 1 | 13 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 패킷 | 8 | 7 | 7 | 6 | 5 | 7 | 0 | 0 | 0 | 7 |
| 블록 패킷 | 3 | 2 | 1 | 4 | 3 | 5 | 1 | 2 | 1 | 4 |
| 조명 패킷 | 2 | 2 | 2 | 4 | 4 | 5 | 0 | 0 | 0 | 5 |
| 하늘광 제출 (누적 ms) | 3.36 | 3.53 | 3.1 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.04 | 0.04 | 0.04 | 0.11 | 0.1 | 0.12 | 0.15 | 0.19 | 0.09 | — |
| 높이맵 재구성 (누적 ms) | 46.72 | 44.03 | 49.77 | 34.03 | 18.14 | 45.49 | 34.23 | 33.75 | 27.9 | — |
| 복원 (누적 ms) | 62.81 | 60.44 | 67.76 | 40.44 | 26.31 | 53.01 | 49.77 | 45.27 | 37.73 | — |
| 이력 역직렬화 (누적 ms) | 1.48 | — | — | 1.43 | — | — | 1.49 | — | — | — |
| 틱 전송 처리 (누적 ms) | 0.35 | 0.35 | 0.32 | 0.42 | 0.4 | 0.58 | 0.42 | 0.3 | 0.36 | — |
| 청크 쓰기 대기 (누적 ms) | 38,498.19 | 35,723.62 | 45,008.45 | 22,449.82 | 19,385.67 | 32,062.57 | 42,466.66 | 25,323.71 | 21,838.81 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.33 | 0.38 | 0.37 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 682.81 | 701.94 | 630.07 | — |

</details>

<details>
<summary>시야 안 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 1.85 | 1.87 | 1.77 | 6.02 | 5.99 | 6.18 | 2.41 | 2.67 | 2.85 | 13.12 |
| 표본 일치 (ms) | 104.18 | 101.05 | 128.94 | 81.42 | 84.48 | 74.81 | 156.28 | 133.73 | 138.68 | 42.33 |
| 완료 (ms) | 2,213.98 | 2,189.03 | 2,310.67 | 680.44 | 683.9 | 662.35 | 1,699.71 | 1,533.2 | 1,436.61 | 312.28 |
| 작업 큐 안정 (ms) | 104.18 | 101.05 | 128.94 | 81.42 | 84.48 | 74.81 | 156.28 | 133.73 | 138.68 | 271.56 |
| 조명 안정 (ms) | 2,213.98 | 2,189.03 | 2,310.67 | 333.26 | 336.75 | 324.17 | 1,699.71 | 1,533.2 | 1,436.61 | 312.28 |
| 전송 큐 안정 (ms) | 688.9 | 687.98 | 694.87 | 680.44 | 683.9 | 662.35 | 702.51 | 703.7 | 722.37 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 347.18 | 348.15 | 338.41 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 2,664.52 | 2,635.07 | 2,758.67 | 1,129.89 | 1,134.82 | 1,122.19 | 2,139.74 | 1,982.52 | 1,885.16 | 745.95 |
| 평균 MSPT (ms) | 9.44 | 9.61 | 10.1 | 3.39 | 3.63 | 3.51 | 22.9 | 21.14 | 24.27 | 4.51 |
| P99 MSPT (ms) | 31.33 | 36.55 | 29.74 | 7.69 | 5.84 | 6.42 | 71.49 | 64.32 | 67.31 | 18.04 |
| 최대 MSPT (ms) | 31.33 | 36.55 | 29.74 | 7.69 | 5.84 | 6.42 | 71.49 | 64.32 | 67.31 | 18.04 |
| 평균 틱 간격 (ms) | 49.9 | 49.98 | 50.01 | 50.04 | 50.02 | 50.43 | 49.98 | 50.03 | 50.09 | 50.02 |
| 최대 틱 간격 (ms) | 68.98 | 71.09 | 70.32 | 54.28 | 53.17 | 63.39 | 109.9 | 102.48 | 109.08 | 71.98 |
| 표본까지 최대 MSPT (ms) | 27.96 | 26.05 | 27.61 | 3.94 | 3.73 | 3.28 | 67.98 | 55.62 | 61.42 | 4.44 |
| 표본까지 최대 간격 (ms) | 65.72 | 71.09 | 70.32 | 51.48 | 49.76 | 62 | 109.9 | 102.48 | 109.08 | 42.33 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 3,022.33 | 2,940.22 | 3,208.34 | 1,431.25 | 1,686 | 1,712.45 | 2,690.65 | 2,430.12 | 2,379.03 | 1,192.35 |
| 프로세스 관측 (ms) | 2,781 | 2,777.24 | 2,793.88 | 1,257.55 | 1,258.22 | 1,258.19 | 2,383.38 | 2,085.7 | 2,072.25 | 755.42 |
| 사용자 CPU (ms) | 3,203.12 | 3,125 | 3,203.12 | 1,171.88 | 1,125 | 1,125 | 1,750 | 1,406.25 | 1,515.62 | 1,593.75 |
| 커널 CPU (ms) | 234.38 | 203.12 | 343.75 | 125 | 109.38 | 140.62 | 125 | 125 | 187.5 | 203.12 |
| 표본까지 틱 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 1 |
| 관측 틱 | 54 | 53 | 56 | 23 | 23 | 23 | 43 | 40 | 38 | 15 |
| 총 할당 (MiB) | 638.6 | 631.59 | 640.18 | 37.23 | 37.01 | 37.09 | 185.41 | 186.84 | 185.65 | 86.69 |
| 시작 힙 (MiB) | 2,815 | 1,940 | 3,908 | 2,349 | 3,938 | 2,124 | 3,380 | 3,510 | 3,026 | 1,568 |
| 관측 최대 힙 (MiB) | 3,544 | 2,603 | 4,718 | 2,389 | 3,978 | 2,162 | 3,560 | 3,702 | 3,214 | 1,676 |
| 완료 힙 (MiB) | 3,544 | 2,603 | 3,171 | 2,389 | 3,978 | 2,162 | 3,560 | 3,702 | 3,214 | 1,676 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 133.45 | 119.84 | 131.75 | 99.41 | 97.99 | 100.31 | 76.7 | 75.04 | 85.96 | 223.66 |
| 시작 RSS (MiB) | 6,941.07 | 6,967.52 | 6,989.29 | 5,701.61 | 6,069.61 | 6,005.12 | 5,950.47 | 5,982.16 | 5,966.65 | 6,292.73 |
| 관측 최대 RSS (MiB) | 7,030.77 | 7,044.43 | 7,074.29 | 5,705.34 | 6,078.06 | 6,033.36 | 5,950.68 | 5,982.23 | 5,969.21 | 6,298.02 |
| 종료 RSS (MiB) | 7,030.77 | 7,044.43 | 7,074.29 | 5,702.07 | 6,068.59 | 6,033.36 | 5,950.68 | 5,982.23 | 5,969.21 | 6,296.89 |
| 프로세스 읽기 (B) | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 16 |
| 프로세스 쓰기 (B) | 3,024,809 | 2,884,123 | 3,009,927 | 2,861 | 0 | 0 | 2,204,493 | 2,293,491 | 2,268,381 | 30,120 |
| 읽기 횟수 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| 쓰기 횟수 | 366 | 346 | 364 | 2 | 0 | 0 | 270 | 276 | 276 | 21 |
| 봇 수신 (B) | 708,405 | 708,508 | 710,034 | 778,580 | 779,180 | 779,051 | 681,769 | 679,442 | 676,126 | 1,108,822 |
| 압축 해제 (B) | 7,171,939 | 7,168,675 | 7,163,004 | 7,986,557 | 7,990,686 | 7,988,644 | 4,675,078 | 4,661,743 | 4,620,267 | 11,132,433 |
| 전체 패킷 | 321 | 278 | 395 | 431 | 483 | 503 | 342 | 275 | 341 | 313 |
| 월드 패킷 | 117 | 117 | 117 | 251 | 258 | 254 | 111 | 112 | 110 | 294 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 패킷 | 8 | 5 | 5 | 1 | 4 | 2 | 3 | 4 | 3 | 2 |
| 블록 패킷 | 12 | 13 | 12 | 6 | 10 | 8 | 6 | 11 | 6 | 5 |
| 조명 패킷 | 0 | 0 | 0 | 144 | 144 | 144 | 0 | 0 | 0 | 144 |
| 상자 쓰기 (누적 ms) | 8.72 | 9.66 | 10.08 | 5.38 | 4.7 | 5.89 | 6.87 | 5.98 | 6.26 | — |
| 하늘광 제출 (누적 ms) | 2.76 | 2.65 | 3.72 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.01 | 0.01 | 0.02 | 0.03 | 0.03 | 0.04 | 0.04 | 0.04 | 0.04 | — |
| 높이맵 재구성 (누적 ms) | 0.02 | 0.03 | 0.02 | 0.02 | 0.01 | 0.02 | 0.02 | 0.02 | 0.03 | — |
| 이력 직렬화 (누적 ms) | 6.01 | — | — | 6.87 | — | — | 4.73 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 0.76 | 0.86 | 0.83 | 0.74 | 0.46 | 0.67 | 0.74 | 0.61 | 0.59 | — |
| 틱 전송 처리 (누적 ms) | 16.59 | 16.91 | 19.35 | 14.86 | 17.07 | 16.04 | 14.2 | 13.7 | 14.16 | — |
| 청크 전송 처리 (누적 ms) | 11.71 | 11.71 | 14.3 | 8.88 | 10.5 | 8.93 | 10.16 | 9.2 | 10.35 | — |
| 패킷 생성 (누적 ms) | 10.64 | 10.89 | 13.13 | 8.09 | 9.31 | 8.1 | 9.46 | 8.39 | 9.5 | — |
| 전송 요청 (누적 ms) | 0.43 | 0.46 | 0.62 | 0.43 | 0.56 | 0.4 | 0.38 | 0.43 | 0.46 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.63 | 0.42 | 0.35 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 539.23 | 515.08 | 543.2 | — |

</details>

<details>
<summary>시야 안 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 6.37 | 6.42 | 6.44 | 6.25 | 6.33 | 6.38 | 3.4 | 3.29 | 3.03 | 6.4 |
| 표본 일치 (ms) | 131.92 | 85.68 | 139.83 | 105.55 | 59.87 | 70.82 | 139.48 | 133.63 | 103.46 | 380.91 |
| 완료 (ms) | 642.66 | 638.14 | 635.57 | 655.78 | 647.4 | 642.48 | 1,206.03 | 1,246.84 | 1,352.46 | 640.41 |
| 작업 큐 안정 (ms) | 131.92 | 132.08 | 139.83 | 105.55 | 59.87 | 70.82 | 139.48 | 133.63 | 103.46 | 380.91 |
| 조명 안정 (ms) | 540.09 | 438.62 | 593.01 | 350.92 | 308.87 | 320.89 | 1,206.03 | 1,246.84 | 1,352.46 | 640.41 |
| 전송 큐 안정 (ms) | 636.08 | 638.14 | 635.57 | 655.78 | 647.4 | 642.48 | 678.91 | 684.56 | 682.61 | — |
| 조명 안정 이후 (ms) | 95.99 | 199.52 | 62.11 | 300.69 | 348.39 | 297.17 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,093.94 | 1,085.57 | 1,085.27 | 1,104.07 | 1,096.27 | 1,092.95 | 1,649.16 | 1,695.89 | 1,798.5 | 1,080.56 |
| 평균 MSPT (ms) | 6.46 | 6.18 | 8.72 | 3.46 | 3.71 | 3.34 | 25.64 | 27.16 | 25.26 | 3.89 |
| P99 MSPT (ms) | 21.39 | 11.24 | 18.4 | 5.73 | 6.76 | 6.42 | 59.56 | 55.65 | 54.2 | 16.74 |
| 최대 MSPT (ms) | 21.39 | 11.24 | 18.4 | 5.73 | 6.76 | 6.42 | 59.56 | 55.65 | 54.2 | 16.74 |
| 평균 틱 간격 (ms) | 50.18 | 50.02 | 49.99 | 49.93 | 50 | 50.02 | 49.84 | 50.01 | 50.09 | 50.21 |
| 최대 틱 간격 (ms) | 68.78 | 56.72 | 62.11 | 56.4 | 55.19 | 62.29 | 98.32 | 89.07 | 89.03 | 67.86 |
| 표본까지 최대 MSPT (ms) | 8.06 | 7.26 | 13.1 | 4.25 | 4.11 | 3.14 | 48.28 | 44.21 | 41.21 | 4.99 |
| 표본까지 최대 간격 (ms) | 53.92 | 53.28 | 56.9 | 56.4 | 50.35 | 48.94 | 92.48 | 88.03 | 89.03 | 60.37 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,670.64 | 1,504.44 | 1,641.82 | 1,161.56 | 1,581.68 | 1,665.33 | 2,300.27 | 2,039.83 | 2,066.66 | 1,595.14 |
| 프로세스 관측 (ms) | 1,258.03 | 1,257.48 | 1,258.14 | 1,259.36 | 1,258.38 | 1,257.42 | 1,826.06 | 1,799.42 | 1,837.55 | 1,256.65 |
| 사용자 CPU (ms) | 937.5 | 843.75 | 1,078.12 | 859.38 | 1,484.38 | 1,093.75 | 1,187.5 | 1,156.25 | 1,140.62 | 1,656.25 |
| 커널 CPU (ms) | 62.5 | 31.25 | 78.12 | 93.75 | 109.38 | 78.12 | 78.12 | 93.75 | 31.25 | 359.38 |
| 표본까지 틱 | 3 | 2 | 3 | 2 | 1 | 2 | 2 | 2 | 2 | 8 |
| 관측 틱 | 22 | 22 | 22 | 22 | 22 | 22 | 33 | 34 | 36 | 22 |
| 총 할당 (MiB) | 66.98 | 55.57 | 71.31 | 33.62 | 33.74 | 33.6 | 78.79 | 83.02 | 74.34 | 77.56 |
| 시작 힙 (MiB) | 3,586 | 2,661 | 3,210 | 2,401 | 2,550 | 2,172 | 3,587 | 3,450 | 3,248 | 1,704 |
| 관측 최대 힙 (MiB) | 3,652 | 2,733 | 3,299 | 2,433 | 2,582 | 2,204 | 3,665 | 3,528 | 3,336 | 1,790 |
| 완료 힙 (MiB) | 3,652 | 2,733 | 3,299 | 2,433 | 2,582 | 2,204 | 3,665 | 3,528 | 3,336 | 1,790 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 79.49 | 67.15 | 91.92 | 71.82 | 126.65 | 92.01 | 69.31 | 70.43 | 74.83 | 162.88 |
| 시작 RSS (MiB) | 7,031.72 | 7,044.5 | 7,074.35 | 5,702.19 | 6,081.04 | 6,035.04 | 5,950.8 | 5,982.23 | 5,969.93 | 6,298.31 |
| 관측 최대 RSS (MiB) | 7,034.51 | 7,051.54 | 7,074.54 | 5,706.68 | 6,086.7 | 6,042.59 | 5,954.05 | 5,982.35 | 5,970.84 | 6,301.45 |
| 종료 RSS (MiB) | 7,034.51 | 7,051.54 | 7,074.54 | 5,702.29 | 6,084.04 | 6,039.26 | 5,951.75 | 5,982.35 | 5,970.84 | 6,301.45 |
| 프로세스 읽기 (B) | 2,864 | 0 | 0 | 2,861 | 0 | 0 | 2,863 | 0 | 0 | 4,882 |
| 프로세스 쓰기 (B) | 337,660 | 163,711 | 336,172 | 0 | 0 | 0 | 138,239 | 308,829 | 157,996 | 50,384 |
| 읽기 횟수 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 38 | 20 | 38 | 0 | 0 | 0 | 16 | 36 | 18 | 30 |
| 봇 수신 (B) | 689,088 | 699,419 | 692,197 | 869,026 | 868,622 | 868,183 | 698,464 | 698,396 | 698,182 | 1,166,286 |
| 압축 해제 (B) | 4,847,068 | 4,845,539 | 4,838,834 | 7,815,146 | 7,818,574 | 7,815,822 | 4,518,865 | 4,524,120 | 4,523,881 | 9,918,903 |
| 전체 패킷 | 215 | 211 | 229 | 493 | 459 | 426 | 245 | 244 | 287 | 347 |
| 월드 패킷 | 105 | 108 | 109 | 250 | 254 | 259 | 112 | 104 | 112 | 299 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 패킷 | 1 | 2 | 1 | 3 | 2 | 5 | 2 | 2 | 4 | 2 |
| 블록 패킷 | 3 | 6 | 6 | 3 | 6 | 9 | 9 | 3 | 8 | 6 |
| 조명 패킷 | 0 | 0 | 0 | 144 | 144 | 144 | 0 | 0 | 0 | 144 |
| 하늘광 제출 (누적 ms) | 2.86 | 3.22 | 3.3 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.04 | 0.03 | 0.03 | 0.08 | 0.06 | 0.11 | 0.17 | 0.11 | 0.09 | — |
| 높이맵 재구성 (누적 ms) | 43.07 | 43.8 | 49.19 | 19.35 | 16.91 | 18.02 | 29.66 | 30.22 | 27.23 | — |
| 복원 (누적 ms) | 59.7 | 58.54 | 64.99 | 26.95 | 25.14 | 27.04 | 41.29 | 41.45 | 37.54 | — |
| 이력 역직렬화 (누적 ms) | 0.86 | — | — | 1.49 | — | — | 1.5 | — | — | — |
| 틱 전송 처리 (누적 ms) | 12.83 | 13.48 | 13.96 | 12.4 | 14.67 | 13.45 | 13.05 | 12.94 | 14.13 | — |
| 청크 전송 처리 (누적 ms) | 10.25 | 10.39 | 11.78 | 8.76 | 10.43 | 9.23 | 10.69 | 10.62 | 10.85 | — |
| 패킷 생성 (누적 ms) | 9.43 | 9.79 | 11.08 | 7.93 | 9.8 | 8.49 | 9.92 | 9.94 | 10.07 | — |
| 전송 요청 (누적 ms) | 0.44 | 0.4 | 0.46 | 0.47 | 0.38 | 0.34 | 0.42 | 0.41 | 0.6 | — |
| 청크 쓰기 대기 (누적 ms) | 35,748.79 | 33,088.51 | 43,756.59 | 16,444.76 | 12,465.3 | 25,371.99 | 33,984.58 | 22,220.03 | 19,893.1 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.38 | 0.31 | 0.36 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 659.02 | 655.45 | 641.56 | — |

</details>

<details>
<summary>혼합 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 1.12 | 1.12 | 1.05 | 3.01 | 3.07 | 3.11 | 1.62 | 1.47 | 2.14 | 7.92 |
| 표본 일치 (ms) | 1,315.27 | 1,162.28 | 1,191.05 | 1,099.49 | 1,091.81 | 1,066.61 | 1,145.24 | 1,039.38 | 1,055.72 | 118.45 |
| 완료 (ms) | 3,645.38 | 3,651.08 | 3,911.75 | 1,360.06 | 1,335.5 | 1,316.78 | 2,531.04 | 2,790.07 | 1,914.18 | 517.24 |
| 작업 큐 안정 (ms) | 1,315.27 | 1,162.28 | 1,191.05 | 1,099.49 | 1,091.81 | 1,066.61 | 1,145.24 | 1,039.38 | 1,055.72 | 517.24 |
| 조명 안정 (ms) | 3,645.38 | 3,651.08 | 3,911.75 | 1,360.06 | 1,335.5 | 1,316.78 | 2,531.04 | 2,790.07 | 1,914.18 | 430.1 |
| 전송 큐 안정 (ms) | 1,490.18 | 1,387.53 | 1,469.54 | 1,286.58 | 1,335.5 | 1,316.78 | 1,368.75 | 1,298.93 | 1,295.63 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 84.93 |
| 안정 확인 종료 (ms) | 4,088 | 4,085.25 | 4,360 | 1,811.09 | 1,792.92 | 1,764.09 | 2,982.09 | 3,238.44 | 2,301.07 | 965.36 |
| 평균 MSPT (ms) | 9.76 | 10.25 | 11.54 | 3.48 | 4.51 | 3.34 | 19.19 | 17.33 | 22.96 | 4.71 |
| P99 MSPT (ms) | 44.33 | 44.51 | 50.34 | 6.74 | 12.95 | 9.16 | 66.28 | 79.35 | 80.4 | 18.81 |
| 최대 MSPT (ms) | 44.33 | 44.51 | 50.34 | 6.74 | 12.95 | 9.16 | 66.28 | 79.35 | 80.4 | 18.81 |
| 평균 틱 간격 (ms) | 49.98 | 49.99 | 49.97 | 49.99 | 50 | 50.26 | 50.03 | 50.02 | 50.06 | 49.76 |
| 최대 틱 간격 (ms) | 113.07 | 85.54 | 87.12 | 106.57 | 64.11 | 61.19 | 162.9 | 102.15 | 102.97 | 64.62 |
| 표본까지 최대 MSPT (ms) | 44.33 | 42.03 | 50.34 | 6.74 | 12.03 | 9.16 | 59.24 | 48.41 | 60.9 | 10.99 |
| 표본까지 최대 간격 (ms) | 113.07 | 85.54 | 87.12 | 106.57 | 64.11 | 59.53 | 162.9 | 89.3 | 86.69 | 58.09 |
| GC (ms) | 0 | 0 | 0 | 0 | 71 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 4,288.14 | 4,200.96 | 4,825.24 | 1,992.48 | 2,367.82 | 2,366.95 | 3,583.44 | 3,841.24 | 2,698.44 | 1,365.39 |
| 프로세스 관측 (ms) | 4,160.08 | 4,106.41 | 4,468.52 | 1,849.1 | 2,016.61 | 2,010.62 | 3,191.88 | 3,356.91 | 2,382.4 | 1,006.55 |
| 사용자 CPU (ms) | 10,703.12 | 10,015.62 | 11,453.12 | 5,093.75 | 6,640.62 | 5,031.25 | 7,875 | 8,093.75 | 6,593.75 | 2,390.62 |
| 커널 CPU (ms) | 843.75 | 671.88 | 718.75 | 343.75 | 578.12 | 531.25 | 703.12 | 656.25 | 375 | 343.75 |
| 표본까지 틱 | 25 | 23 | 24 | 21 | 22 | 22 | 21 | 20 | 20 | 3 |
| 관측 틱 | 82 | 82 | 88 | 37 | 36 | 36 | 60 | 65 | 46 | 20 |
| 총 할당 (MiB) | 724.82 | 731.93 | 735.4 | 147.92 | 150.35 | 147.64 | 288.79 | 278.73 | 271.93 | 156.04 |
| 시작 힙 (MiB) | 3,689 | 2,771 | 3,339 | 2,447 | 2,592 | 2,216 | 3,699 | 3,554 | 3,364 | 1,824 |
| 관측 최대 힙 (MiB) | 4,495 | 3,577 | 4,215 | 2,595 | 2,684 | 2,364 | 3,995 | 3,830 | 3,636 | 1,980 |
| 완료 힙 (MiB) | 4,495 | 3,577 | 1,562 | 2,595 | 777 | 2,364 | 3,995 | 3,830 | 3,636 | 1,980 |
| GC 횟수 | 0 | 0 | 0 | 0 | 3 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 262.74 | 263.31 | 269.73 | 292.37 | 354.82 | 279.76 | 269.73 | 260.66 | 292.51 | 273.21 |
| 시작 RSS (MiB) | 7,036.73 | 7,051.62 | 7,074.54 | 5,601.84 | 6,085.09 | 6,042.14 | 5,951.82 | 5,982.35 | 5,970.84 | 6,301.49 |
| 관측 최대 RSS (MiB) | 7,172.46 | 7,205.11 | 7,203.91 | 5,704.52 | 6,144.52 | 6,082.96 | 6,011.89 | 6,027.08 | 5,987.99 | 6,304.62 |
| 종료 RSS (MiB) | 7,172.46 | 7,205.11 | 7,203.91 | 5,704.52 | 6,144.52 | 6,082.96 | 5,999.36 | 6,016.45 | 5,987.95 | 6,304.62 |
| 프로세스 읽기 (B) | 17,381 | 17,381 | 17,381 | 19,475 | 19,475 | 19,475 | 35,511 | 35,511 | 35,511 | 28,028 |
| 프로세스 쓰기 (B) | 4,448,274 | 3,663,624 | 3,719,017 | 930,212 | 3,882 | 0 | 4,006,742 | 2,916,627 | 2,872,732 | 4,628,557 |
| 읽기 횟수 | 18 | 18 | 18 | 22 | 22 | 22 | 38 | 38 | 38 | 20 |
| 쓰기 횟수 | 386 | 363 | 373 | 16 | 37 | 0 | 317 | 276 | 272 | 29 |
| 봇 수신 (B) | 1,413,348 | 1,416,783 | 1,414,538 | 1,529,398 | 1,527,541 | 1,526,506 | 1,409,119 | 1,409,258 | 1,409,110 | 1,820,085 |
| 압축 해제 (B) | 7,236,573 | 7,464,477 | 7,455,498 | 10,494,312 | 10,496,364 | 10,495,704 | 6,860,095 | 6,863,889 | 6,863,665 | 13,183,340 |
| 전체 패킷 | 467 | 523 | 433 | 599 | 534 | 469 | 385 | 343 | 322 | 348 |
| 월드 패킷 | 121 | 124 | 119 | 254 | 258 | 258 | 124 | 118 | 112 | 296 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 패킷 | 7 | 6 | 6 | 2 | 5 | 5 | 6 | 5 | 3 | 2 |
| 블록 패킷 | 16 | 15 | 12 | 7 | 9 | 9 | 15 | 13 | 10 | 4 |
| 조명 패킷 | 0 | 0 | 0 | 144 | 144 | 144 | 0 | 0 | 0 | 144 |
| 하늘광 제출 (누적 ms) | 2.38 | 2.32 | 2.55 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.19 | 0.28 | 0.25 | 0.48 | 0.53 | 0.49 | 0.88 | 0.7 | 0.66 | — |
| 좌표 배치 쓰기 (누적 ms) | 238.68 | 284.31 | 346.18 | 208.7 | 205.29 | 224.65 | 300.38 | 240.69 | 245.17 | — |
| 혼합 섹션 준비 (누적 ms) | 433.67 | 349.24 | 502.24 | 320.05 | 337.05 | 310.09 | 389.92 | 357.09 | 327.93 | — |
| 높이맵 재구성 (누적 ms) | 48.19 | 46.52 | 47.46 | 36.14 | 40.38 | 40.69 | 50.73 | 40.51 | 41.12 | — |
| 패턴 평가·제출 (누적 ms) | 1,145.84 | 1,047.39 | 1,135.07 | 984.59 | 1,040.29 | 989.62 | 978.73 | 939.33 | 940.61 | — |
| 이력 직렬화 (누적 ms) | 99.48 | — | — | 94.23 | — | — | 90.99 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 90.13 | 69.01 | 110.75 | 65.71 | 70.64 | 65.79 | 87.41 | 75.41 | 69.04 | — |
| 틱 전송 처리 (누적 ms) | 21.04 | 16.56 | 23.51 | 17.47 | 18.92 | 17.21 | 17.55 | 17.16 | 18.14 | — |
| 청크 전송 처리 (누적 ms) | 17.37 | 13.67 | 19.97 | 13.8 | 14.54 | 14.22 | 14.7 | 14.45 | 13.37 | — |
| 패킷 생성 (누적 ms) | 16.48 | 12.55 | 17.82 | 12.7 | 13.55 | 12.96 | 13.68 | 13.49 | 11.97 | — |
| 전송 요청 (누적 ms) | 0.84 | 0.85 | 1.22 | 0.87 | 0.91 | 0.87 | 0.67 | 0.69 | 0.47 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.41 | 0.39 | 0.39 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 559.45 | 568.39 | 565.6 | — |

</details>

<details>
<summary>혼합 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 5.12 | 5.99 | 5.29 | 6.26 | 6.23 | 6.28 | 1.71 | 2.77 | 2.69 | 5.89 |
| 표본 일치 (ms) | 424.82 | 238.83 | 321.46 | 245.38 | 158.04 | 143.74 | 371.13 | 194.16 | 179.5 | 390 |
| 완료 (ms) | 799.84 | 684.1 | 773.76 | 654.03 | 657.78 | 652.23 | 2,394 | 1,481.31 | 1,522.99 | 695.22 |
| 작업 큐 안정 (ms) | 424.82 | 238.83 | 321.46 | 245.38 | 158.04 | 143.74 | 371.13 | 194.16 | 179.5 | 390 |
| 조명 안정 (ms) | 799.84 | 684.1 | 773.76 | 500.54 | 375.1 | 401.75 | 2,394 | 1,481.31 | 1,522.99 | 695.22 |
| 전송 큐 안정 (ms) | 717.75 | 636.47 | 639.59 | 654.03 | 657.78 | 652.23 | 719.05 | 676.44 | 676.19 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 147.73 | 259.07 | 245.58 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,248.72 | 1,135.05 | 1,224.44 | 1,103.52 | 1,105.63 | 1,101.61 | 2,843.18 | 1,931.51 | 1,975.11 | 1,128.51 |
| 평균 MSPT (ms) | 6.83 | 6.96 | 7.25 | 3.49 | 3.96 | 3.29 | 17.74 | 21.95 | 20.18 | 4.12 |
| P99 MSPT (ms) | 14.7 | 15.39 | 17.61 | 6.41 | 9.46 | 5.85 | 65.25 | 58.07 | 60.04 | 14.36 |
| 최대 MSPT (ms) | 14.7 | 15.39 | 17.61 | 6.41 | 9.46 | 5.85 | 65.25 | 58.07 | 60.04 | 14.36 |
| 평균 틱 간격 (ms) | 50 | 49.9 | 49.9 | 50.02 | 49.81 | 50.28 | 50.05 | 49.98 | 49.95 | 49.94 |
| 최대 틱 간격 (ms) | 64.25 | 55.49 | 66.4 | 53.99 | 55.05 | 64.84 | 96.03 | 100.34 | 90.35 | 67.36 |
| 표본까지 최대 MSPT (ms) | 13.06 | 9.95 | 12.02 | 4.34 | 4.02 | 3.87 | 53.59 | 50.43 | 33.76 | 6.59 |
| 표본까지 최대 간격 (ms) | 62.43 | 53.62 | 61.45 | 52.33 | 51.28 | 62.56 | 96.03 | 95.95 | 79.17 | 63.3 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,454.09 | 1,634.36 | 1,515.55 | 1,647.12 | 1,208.39 | 1,485.03 | 3,493.56 | 2,368.53 | 2,424.23 | 1,687.29 |
| 프로세스 관측 (ms) | 1,280.56 | 1,258.81 | 1,276.47 | 1,258.13 | 1,262.03 | 1,287.21 | 3,092.79 | 2,022.02 | 2,084.49 | 1,256.45 |
| 사용자 CPU (ms) | 2,015.62 | 1,234.38 | 2,140.62 | 2,046.88 | 1,015.62 | 1,437.5 | 3,062.5 | 1,250 | 1,171.88 | 1,703.12 |
| 커널 CPU (ms) | 218.75 | 109.38 | 171.88 | 203.12 | 62.5 | 171.88 | 171.88 | 78.12 | 93.75 | 250 |
| 표본까지 틱 | 9 | 5 | 7 | 5 | 4 | 3 | 7 | 3 | 4 | 8 |
| 관측 틱 | 25 | 23 | 25 | 22 | 23 | 22 | 57 | 39 | 40 | 23 |
| 총 할당 (MiB) | 64.54 | 62.51 | 66.52 | 46.01 | 41.45 | 40.78 | 99.36 | 82.45 | 87.15 | 80.16 |
| 시작 힙 (MiB) | 4,541 | 3,641 | 1,611 | 656 | 700 | 2,376 | 4,021 | 3,876 | 3,668 | 2,012 |
| 관측 최대 힙 (MiB) | 4,627 | 3,721 | 1,692 | 702 | 748 | 2,416 | 4,121 | 3,958 | 3,768 | 2,100 |
| 완료 힙 (MiB) | 4,627 | 3,721 | 1,692 | 702 | 748 | 2,416 | 4,121 | 3,958 | 3,768 | 2,100 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 147.64 | 106.75 | 177.14 | 176.35 | 82 | 131.67 | 68.2 | 56.45 | 60.02 | 167.76 |
| 시작 RSS (MiB) | 7,191.34 | 7,210.96 | 7,201.38 | 5,711.78 | 6,168.48 | 6,082.41 | 6,000.13 | 6,036.25 | 5,978.93 | 6,308.69 |
| 관측 최대 RSS (MiB) | 7,198.3 | 7,221.18 | 7,251.64 | 5,775.52 | 6,168.57 | 6,082.66 | 6,002.18 | 6,036.37 | 5,979.01 | 6,312.29 |
| 종료 RSS (MiB) | 7,191.65 | 7,206.82 | 7,222.24 | 5,752.73 | 6,168.57 | 6,082.66 | 5,990.17 | 6,036.37 | 5,979.01 | 6,310.28 |
| 프로세스 읽기 (B) | 930,187 | 0 | 0 | 930,212 | 0 | 0 | 930,229 | 0 | 0 | 4,605,211 |
| 프로세스 쓰기 (B) | 32,591 | 101,907 | 67,455 | 0 | 0 | 1,748 | 211,297 | 68,757 | 173,985 | 50,384 |
| 읽기 횟수 | 15 | 0 | 0 | 15 | 0 | 0 | 15 | 0 | 0 | 15 |
| 쓰기 횟수 | 4 | 12 | 9 | 0 | 0 | 16 | 24 | 8 | 20 | 30 |
| 봇 수신 (B) | 692,687 | 695,397 | 690,551 | 855,550 | 866,753 | 863,856 | 693,905 | 696,067 | 693,741 | 1,166,593 |
| 압축 해제 (B) | 5,614,417 | 4,854,567 | 5,274,392 | 7,675,774 | 7,773,090 | 7,742,106 | 4,461,811 | 4,499,685 | 4,465,627 | 9,918,875 |
| 전체 패킷 | 266 | 247 | 210 | 505 | 486 | 437 | 291 | 315 | 268 | 368 |
| 월드 패킷 | 106 | 107 | 106 | 249 | 252 | 254 | 115 | 112 | 110 | 292 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 패킷 | 2 | 3 | 2 | 1 | 2 | 2 | 4 | 3 | 1 | 1 |
| 블록 패킷 | 3 | 6 | 3 | 5 | 5 | 6 | 11 | 8 | 9 | 3 |
| 조명 패킷 | 0 | 0 | 0 | 144 | 144 | 144 | 0 | 0 | 0 | 144 |
| 하늘광 제출 (누적 ms) | 2.17 | 2.91 | 3.31 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.06 | 0.05 | 0.14 | 0.15 | 0.1 | 0.11 | 0.23 | 0.16 | 0.29 | — |
| 높이맵 재구성 (누적 ms) | 47.72 | 48.66 | 47.3 | 18.71 | 19.23 | 17.68 | 31.66 | 28.97 | 27.83 | — |
| 복원 (누적 ms) | 277.97 | 171.75 | 197.92 | 139.14 | 76.04 | 69.56 | 179.2 | 106.23 | 106.02 | — |
| 이력 역직렬화 (누적 ms) | 22.83 | — | — | 20.56 | — | — | 21.81 | — | — | — |
| 틱 전송 처리 (누적 ms) | 13.29 | 13.23 | 15.29 | 13.45 | 12.68 | 12.45 | 12.3 | 10.47 | 11.24 | — |
| 청크 전송 처리 (누적 ms) | 10.94 | 10.66 | 12.5 | 9.67 | 9.56 | 8.46 | 10 | 8.39 | 8.73 | — |
| 패킷 생성 (누적 ms) | 10.35 | 10.04 | 11.86 | 9.19 | 9.14 | 8.1 | 9.53 | 7.87 | 8.24 | — |
| 전송 요청 (누적 ms) | 0.43 | 0.38 | 0.45 | 0.35 | 0.24 | 0.26 | 0.42 | 0.36 | 0.34 | — |
| 청크 쓰기 대기 (누적 ms) | 181,360.59 | 106,286.68 | 136,309.21 | 96,586.21 | 81,604.93 | 32,171.85 | 117,352.68 | 55,577.55 | 60,718.14 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.42 | 0.4 | 0.42 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 692.7 | 663.39 | 663.68 | — |

</details>

<details>
<summary>비정렬 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 |
| 처리량 (백만 블록/s) | 1.36 | 1.64 | 1.41 | 4.28 | 4.24 | 4.26 | 1.64 | 1.76 | 2.12 | 6.83 |
| 표본 일치 (ms) | 271.93 | 270.02 | 288.72 | 238.45 | 233.7 | 248.68 | 303.9 | 299.78 | 230.17 | 116.82 |
| 완료 (ms) | 2,934.04 | 2,444.15 | 2,842.83 | 935.56 | 943.03 | 939.08 | 2,432.09 | 2,269.03 | 1,885.56 | 586.06 |
| 작업 큐 안정 (ms) | 271.93 | 270.02 | 288.72 | 238.45 | 233.7 | 248.68 | 303.9 | 299.78 | 230.17 | 308.36 |
| 조명 안정 (ms) | 2,934.04 | 2,444.15 | 2,842.83 | 634.83 | 647.34 | 649.11 | 2,432.09 | 2,269.03 | 1,885.56 | 586.06 |
| 전송 큐 안정 (ms) | 944.62 | 939.03 | 916.49 | 935.56 | 943.03 | 939.08 | 963.05 | 1,018.44 | 968.82 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 297.1 | 299.75 | 292.98 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 3,383.55 | 2,890.26 | 3,292.44 | 1,384.53 | 1,392.02 | 1,387.59 | 2,881.08 | 2,720.08 | 2,317.94 | 1,013.06 |
| 평균 MSPT (ms) | 10.06 | 10.47 | 9.16 | 4.03 | 4.78 | 3.91 | 29.36 | 28.39 | 33.74 | 4.86 |
| P99 MSPT (ms) | 52.76 | 59.54 | 29.19 | 8.52 | 8.78 | 7.79 | 81.54 | 76.91 | 75.08 | 25.03 |
| 최대 MSPT (ms) | 52.76 | 59.54 | 29.19 | 8.52 | 8.78 | 7.79 | 81.54 | 76.91 | 75.08 | 25.03 |
| 평균 틱 간격 (ms) | 50.2 | 50.02 | 49.97 | 50.01 | 49.95 | 49.94 | 50.02 | 50.02 | 50.02 | 49.82 |
| 최대 틱 간격 (ms) | 93.99 | 102.43 | 80.4 | 57.17 | 52.85 | 63.14 | 115.66 | 97.89 | 94.8 | 80.18 |
| 표본까지 최대 MSPT (ms) | 30.3 | 27.6 | 29.19 | 8.52 | 4.74 | 7.79 | 66.3 | 54.65 | 41.18 | 10.02 |
| 표본까지 최대 간격 (ms) | 67.23 | 68.13 | 65.7 | 57.17 | 52.5 | 56.16 | 102.3 | 81.28 | 74.92 | 56.41 |
| GC (ms) | 68 | 73 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 3,587.29 | 3,472.17 | 3,759.98 | 1,732.08 | 1,896.04 | 1,650.48 | 2,512.39 | 2,991.35 | 2,719 | 1,569.12 |
| 프로세스 관측 (ms) | 3,566.76 | 3,031.29 | 3,299.37 | 1,509.13 | 1,508.72 | 1,509.49 | 2,913.47 | 2,828.1 | 2,426.15 | 1,258 |
| 사용자 CPU (ms) | 6,250 | 6,968.75 | 5,578.12 | 1,671.88 | 1,359.38 | 1,359.38 | 3,109.38 | 2,812.5 | 2,781.25 | 1,812.5 |
| 커널 CPU (ms) | 437.5 | 500 | 484.38 | 109.38 | 109.38 | 171.88 | 187.5 | 187.5 | 234.38 | 421.88 |
| 표본까지 틱 | 5 | 5 | 6 | 5 | 5 | 5 | 5 | 6 | 5 | 3 |
| 관측 틱 | 68 | 58 | 66 | 28 | 28 | 28 | 58 | 55 | 47 | 21 |
| 총 할당 (MiB) | 722.5 | 735.41 | 660.07 | 68.77 | 69.35 | 69.31 | 293.96 | 301.51 | 292.72 | 141.85 |
| 시작 힙 (MiB) | 4,760 | 3,753 | 1,818 | 712 | 758 | 668 | 4,265 | 3,984 | 3,870 | 1,405 |
| 관측 최대 힙 (MiB) | 5,084 | 4,486 | 2,632 | 784 | 827 | 742 | 4,463 | 4,286 | 4,098 | 1,545 |
| 완료 힙 (MiB) | 1,032 | 1,081 | 1,636 | 784 | 827 | 742 | 4,463 | 4,286 | 4,098 | 1,545 |
| GC 횟수 | 1 | 3 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 191.88 | 247.93 | 179.32 | 118.01 | 99.32 | 99.4 | 105.08 | 104.13 | 124.94 | 181.77 |
| 시작 RSS (MiB) | 7,145.62 | 7,083.46 | 7,153.66 | 5,703.66 | 6,168.59 | 6,070.07 | 5,990.25 | 6,019.52 | 5,979.01 | 6,310.77 |
| 관측 최대 RSS (MiB) | 7,331.49 | 7,300.91 | 7,180.2 | 5,704.45 | 6,168.59 | 6,072.91 | 5,992.89 | 6,023.16 | 5,990.89 | 6,316.67 |
| 종료 RSS (MiB) | 7,231.88 | 7,300.91 | 7,174.3 | 5,704.38 | 6,092.7 | 6,070.44 | 5,990.37 | 6,020.7 | 5,990.89 | 6,316.67 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 16 |
| 프로세스 쓰기 (B) | 2,378,564 | 4,385,111 | 2,526,006 | 54,241 | 0 | 0 | 3,466,201 | 3,450,596 | 3,385,312 | 31,101 |
| 읽기 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 |
| 쓰기 횟수 | 304 | 569 | 304 | 2 | 0 | 0 | 418 | 422 | 416 | 21 |
| 봇 수신 (B) | 1,202,495 | 1,204,288 | 1,202,832 | 1,359,434 | 1,361,436 | 1,358,784 | 1,187,508 | 1,186,909 | 1,185,904 | 1,740,977 |
| 압축 해제 (B) | 10,132,668 | 10,185,973 | 10,035,741 | 15,541,769 | 15,565,203 | 15,531,061 | 9,284,509 | 9,230,280 | 9,255,310 | 18,965,403 |
| 전체 패킷 | 456 | 429 | 414 | 644 | 661 | 659 | 322 | 376 | 382 | 516 |
| 월드 패킷 | 210 | 199 | 196 | 404 | 404 | 406 | 178 | 179 | 184 | 459 |
| 청크 패킷 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 225 |
| 섹션 패킷 | 3 | 4 | 5 | 2 | 2 | 2 | 2 | 2 | 3 | 2 |
| 블록 패킷 | 14 | 13 | 10 | 7 | 3 | 7 | 6 | 7 | 11 | 5 |
| 조명 패킷 | 22 | 13 | 13 | 227 | 227 | 227 | 1 | 1 | 1 | 227 |
| 상자 쓰기 (누적 ms) | 94.5 | 87.19 | 89.41 | 116.97 | 121.22 | 126.6 | 115.01 | 121.44 | 115.13 | — |
| 균일 부분 쓰기 (누적 ms) | 79.47 | 73.01 | 73.11 | 106.64 | 106.5 | 114.6 | 105.98 | 109.58 | 107.78 | — |
| 부분 하늘광 검사 (누적 ms) | 22.1 | 19.41 | 19.08 | — | — | — | — | — | — | — |
| 하늘광 제출 (누적 ms) | 2.06 | 2.27 | 1.93 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 3.07 | 2.42 | 2.87 | 0.14 | 0.15 | 0.28 | 0.17 | 0.18 | 0.13 | — |
| 높이맵 재구성 (누적 ms) | 0.07 | 0.07 | 0.08 | 0.08 | 0.06 | 0.1 | 0.09 | 0.07 | 0.06 | — |
| 이력 직렬화 (누적 ms) | 15.51 | — | — | 16.02 | — | — | 11.78 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 15.63 | 15.12 | 14.44 | 15.29 | 14.54 | 15.34 | 14.77 | 16.05 | 16.92 | — |
| 틱 전송 처리 (누적 ms) | 24.29 | 27.07 | 23.68 | 25.63 | 27.83 | 23.15 | 21.55 | 20.93 | 20.68 | — |
| 청크 전송 처리 (누적 ms) | 18.38 | 20.49 | 18.59 | 17.95 | 19.4 | 16.09 | 16.95 | 15.7 | 16.49 | — |
| 패킷 생성 (누적 ms) | 17.18 | 19.16 | 17.23 | 17.2 | 18.49 | 15.32 | 16 | 14.74 | 15.6 | — |
| 전송 요청 (누적 ms) | 0.75 | 0.66 | 0.67 | 0.49 | 0.49 | 0.51 | 0.49 | 0.51 | 0.54 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.47 | 0.63 | 0.62 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 1,173.07 | 1,152.12 | 1,174.8 | — |

</details>

<details>
<summary>비정렬 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 |
| 처리량 (백만 블록/s) | 4.45 | 4.44 | 4.49 | 4.39 | 4.57 | 4.44 | 2.11 | 2.24 | 2.24 | 5.39 |
| 표본 일치 (ms) | 249.32 | 312.27 | 242.81 | 133.86 | 143.26 | 141.32 | 243.55 | 212.33 | 176.23 | 358.28 |
| 완료 (ms) | 898.2 | 900.34 | 890.88 | 911.34 | 875.06 | 901.43 | 1,897.66 | 1,785.15 | 1,787.62 | 742.08 |
| 작업 큐 안정 (ms) | 249.32 | 312.27 | 242.81 | 133.86 | 143.26 | 145.33 | 243.55 | 212.33 | 176.23 | 358.28 |
| 조명 안정 (ms) | 836.97 | 827.4 | 785.49 | 483.95 | 509.98 | 496.7 | 1,897.66 | 1,785.15 | 1,787.62 | 742.08 |
| 전송 큐 안정 (ms) | 898.2 | 893.56 | 890.88 | 911.34 | 875.06 | 901.43 | 938.47 | 910.65 | 931.88 | — |
| 조명 안정 이후 (ms) | 100.59 | 52.32 | 100.34 | 401.3 | 346.66 | 397.73 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,353.11 | 1,350.19 | 1,338.01 | 1,358.6 | 1,321.46 | 1,343.97 | 2,359.62 | 2,171.32 | 2,235.7 | 1,173.57 |
| 평균 MSPT (ms) | 6.51 | 6.52 | 7.04 | 3.27 | 3.67 | 3.83 | 30.79 | 27.53 | 25.57 | 4.31 |
| P99 MSPT (ms) | 16.96 | 18.09 | 19.78 | 5.24 | 9.01 | 9.23 | 66.36 | 61.57 | 66.16 | 23.18 |
| 최대 MSPT (ms) | 16.96 | 18.09 | 19.78 | 5.24 | 9.01 | 9.23 | 66.36 | 61.57 | 66.16 | 23.18 |
| 평균 틱 간격 (ms) | 49.93 | 49.47 | 49.3 | 49.98 | 49.91 | 49.9 | 49.96 | 49.98 | 50.03 | 49.95 |
| 최대 틱 간격 (ms) | 64.71 | 62.42 | 60.14 | 53.07 | 59.65 | 64.03 | 96.78 | 95.05 | 90.9 | 74.17 |
| 표본까지 최대 MSPT (ms) | 16.96 | 18.09 | 19.78 | 3.98 | 4.78 | 5.37 | 50.37 | 48.94 | 44.38 | 6.37 |
| 표본까지 최대 간격 (ms) | 64.16 | 62.42 | 56.09 | 52.4 | 59.65 | 51.19 | 93.51 | 90.58 | 84.54 | 61.68 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,982.9 | 1,776.66 | 1,802.85 | 1,965.45 | 1,933.11 | 1,998.07 | 2,258.24 | 2,728.07 | 2,786.36 | 1,359.07 |
| 프로세스 관측 (ms) | 1,510.21 | 1,516.29 | 1,509 | 1,508.53 | 1,511.73 | 1,507.94 | 2,387.64 | 2,277.74 | 2,287.24 | 1,257.25 |
| 사용자 CPU (ms) | 1,500 | 2,359.38 | 1,484.38 | 1,218.75 | 1,125 | 1,125 | 1,968.75 | 1,625 | 1,734.38 | 1,484.38 |
| 커널 CPU (ms) | 125 | 203.12 | 93.75 | 46.88 | 62.5 | 78.12 | 78.12 | 78.12 | 93.75 | 250 |
| 표본까지 틱 | 5 | 6 | 5 | 3 | 3 | 3 | 4 | 4 | 3 | 8 |
| 관측 틱 | 27 | 27 | 27 | 28 | 27 | 27 | 47 | 44 | 45 | 24 |
| 총 할당 (MiB) | 84.47 | 91.56 | 86.27 | 55.79 | 56.47 | 55.83 | 129.01 | 126.91 | 125.49 | 99.82 |
| 시작 힙 (MiB) | 1,069 | 1,113 | 1,670 | 795 | 838 | 752 | 4,489 | 4,320 | 4,136 | 1,587 |
| 관측 최대 힙 (MiB) | 1,174 | 1,233 | 1,772 | 850 | 894 | 808 | 4,639 | 4,448 | 4,258 | 1,683 |
| 완료 힙 (MiB) | 1,174 | 1,233 | 961 | 850 | 894 | 808 | 4,639 | 4,448 | 1,902 | 1,683 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 106.71 | 166.02 | 101.47 | 85.51 | 83.84 | 77.73 | 81.35 | 76.58 | 86.03 | 167.78 |
| 시작 RSS (MiB) | 7,234.1 | 7,300.91 | 7,174.37 | 5,704.44 | 6,092.66 | 6,071.46 | 5,983.59 | 6,020.73 | 5,990.89 | 6,316.57 |
| 관측 최대 RSS (MiB) | 7,238.09 | 7,307.21 | 7,174.58 | 5,704.75 | 6,092.78 | 6,071.59 | 5,983.75 | 6,021.88 | 5,991.08 | 6,316.57 |
| 종료 RSS (MiB) | 7,238.09 | 7,301.05 | 7,174.58 | 5,704.75 | 6,092.78 | 6,071.59 | 5,983.75 | 6,021.88 | 5,991.08 | 6,316.57 |
| 프로세스 읽기 (B) | 55,451 | 1,207 | 1,207 | 54,244 | 0 | 0 | 54,243 | 0 | 0 | 5,863 |
| 프로세스 쓰기 (B) | 34,298 | 112,936 | 51,774 | 0 | 0 | 0 | 104,868 | 130,970 | 66,840 | 50,384 |
| 읽기 횟수 | 5 | 4 | 4 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 4 | 14 | 18 | 0 | 0 | 0 | 12 | 14 | 8 | 30 |
| 봇 수신 (B) | 1,203,205 | 1,197,637 | 1,196,768 | 1,463,126 | 1,464,447 | 1,456,406 | 1,184,944 | 1,184,810 | 1,183,482 | 1,828,705 |
| 압축 해제 (B) | 8,191,164 | 8,443,355 | 8,196,701 | 12,818,912 | 12,953,657 | 12,739,031 | 8,286,087 | 8,309,798 | 8,285,806 | 15,508,109 |
| 전체 패킷 | 356 | 307 | 320 | 615 | 641 | 696 | 376 | 354 | 349 | 508 |
| 월드 패킷 | 185 | 191 | 192 | 402 | 404 | 407 | 178 | 179 | 184 | 457 |
| 청크 패킷 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 225 |
| 섹션 패킷 | 10 | 18 | 16 | 2 | 2 | 3 | 3 | 1 | 2 | 1 |
| 블록 패킷 | 3 | 4 | 6 | 4 | 3 | 8 | 6 | 8 | 11 | 5 |
| 조명 패킷 | 0 | 0 | 0 | 227 | 227 | 227 | 1 | 1 | 1 | 227 |
| 하늘광 제출 (누적 ms) | 3.61 | 4.5 | 3.38 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.8 | 0.75 | 0.95 | 0.15 | 0.12 | 0.16 | 0.35 | 0.23 | 0.2 | — |
| 좌표 배치 쓰기 (누적 ms) | 30.63 | 31.77 | 32.48 | 11.54 | 11.44 | 13.22 | 20.14 | 18.77 | 19.84 | — |
| 높이맵 재구성 (누적 ms) | 105.32 | 110.15 | 107.94 | 38.52 | 38.83 | 38.88 | 66.43 | 67.83 | 63.82 | — |
| 복원 (누적 ms) | 126.88 | 170.11 | 125.11 | 58.87 | 60.62 | 55.6 | 93.24 | 93.5 | 87.69 | — |
| 이력 역직렬화 (누적 ms) | 7.92 | — | — | 8.89 | — | — | 9.14 | — | — | — |
| 틱 전송 처리 (누적 ms) | 31.62 | 32.33 | 35.46 | 18.55 | 21.44 | 19.57 | 17.83 | 17.21 | 16.46 | — |
| 청크 전송 처리 (누적 ms) | 28.97 | 30.3 | 33.14 | 14.49 | 16.05 | 15.41 | 15.35 | 14.7 | 14.62 | — |
| 패킷 생성 (누적 ms) | 16.51 | 17.33 | 16.69 | 13.89 | 15.38 | 14.62 | 13.95 | 13.83 | 13.84 | — |
| 전송 요청 (누적 ms) | 0.78 | 0.56 | 0.79 | 0.44 | 0.45 | 0.47 | 0.8 | 0.62 | 0.52 | — |
| 청크 쓰기 대기 (누적 ms) | 137,011.05 | 178,109.53 | 154,727.54 | 57,239.53 | 72,311.74 | 62,378.66 | 98,434.58 | 94,998.37 | 86,815.62 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.41 | 0.49 | 0.45 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 1,092.26 | 1,074.65 | 1,052.22 | — |
| 섹션 고속 쓰기 (누적 ms) | 2.91 | 2.98 | 2.77 | 1.94 | 2.05 | 3.73 | 2.57 | 2.36 | 2.69 | — |

</details>

<details>
<summary>대형 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 |
| 처리량 (백만 블록/s) | 1.94 | 1.99 | 1.86 | 8.6 | 8.73 | 8.83 | 3.52 | 3.92 | 4.78 | 16.4 |
| 표본 일치 (ms) | 119.75 | 103.5 | 103.34 | 100.82 | 82.04 | 68.62 | 146.42 | 115.82 | 151.58 | 46.65 |
| 완료 (ms) | 5,076.15 | 4,931.31 | 5,282.06 | 1,143.48 | 1,125.82 | 1,113.12 | 2,792.16 | 2,510.21 | 2,056.78 | 599.27 |
| 작업 큐 안정 (ms) | 119.75 | 103.5 | 103.34 | 100.82 | 82.04 | 68.62 | 146.42 | 115.82 | 151.58 | 599.27 |
| 조명 안정 (ms) | 5,076.15 | 4,931.31 | 5,282.06 | 440.46 | 481.2 | 445.31 | 2,792.16 | 2,510.21 | 2,056.78 | 509.9 |
| 전송 큐 안정 (ms) | 1,172.21 | 1,124.41 | 1,133.98 | 1,143.48 | 1,125.82 | 1,113.12 | 1,147.05 | 1,145.86 | 1,166.71 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 700.74 | 651.3 | 704.06 | 0 | 0 | 0 | 103.33 |
| 안정 확인 종료 (ms) | 5,523.79 | 5,379.39 | 5,723.63 | 1,592.54 | 1,574.65 | 1,564.14 | 3,241.96 | 2,959.57 | 2,492.92 | 1,052.73 |
| 평균 MSPT (ms) | 8.42 | 9.03 | 9.18 | 3.73 | 3.9 | 3.96 | 23.82 | 24.21 | 21.35 | 4.65 |
| P99 MSPT (ms) | 34.29 | 29.11 | 33.94 | 7.63 | 9.03 | 7.87 | 72.84 | 74.24 | 73 | 29.11 |
| 최대 MSPT (ms) | 36.65 | 31.07 | 37.87 | 7.63 | 9.03 | 7.87 | 72.84 | 74.24 | 73 | 29.11 |
| 평균 틱 간격 (ms) | 49.94 | 49.93 | 49.98 | 50.03 | 49.99 | 50.07 | 50.09 | 49.94 | 49.98 | 50.11 |
| 최대 틱 간격 (ms) | 74.01 | 73.48 | 77.63 | 57.37 | 55.79 | 62.29 | 116.97 | 94.65 | 115.53 | 75.3 |
| 표본까지 최대 MSPT (ms) | 33.35 | 29.11 | 34.4 | 4.33 | 5.08 | 5.56 | 72.84 | 47.45 | 73 | 4.71 |
| 표본까지 최대 간격 (ms) | 62.29 | 71.43 | 75.02 | 54.05 | 52.28 | 54.3 | 116.97 | 84.56 | 115.53 | 46.6 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 5,372.46 | 5,681.51 | 5,914.07 | 1,601.54 | 2,129.48 | 1,746.21 | 3,191.88 | 3,232.48 | 3,064.9 | 1,710.96 |
| 프로세스 관측 (ms) | 5,547.14 | 5,534.67 | 5,810.3 | 1,760.63 | 1,760.53 | 1,765.39 | 3,299.37 | 3,066.5 | 2,592.75 | 1,256.98 |
| 사용자 CPU (ms) | 7,546.88 | 7,906.25 | 7,828.12 | 1,218.75 | 1,250 | 1,125 | 2,640.62 | 2,734.38 | 2,812.5 | 2,234.38 |
| 커널 CPU (ms) | 546.88 | 453.12 | 531.25 | 109.38 | 125 | 125 | 281.25 | 218.75 | 203.12 | 312.5 |
| 표본까지 틱 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| 관측 틱 | 111 | 108 | 115 | 32 | 32 | 32 | 65 | 60 | 50 | 22 |
| 총 할당 (MiB) | 1,183.99 | 1,280.69 | 1,297.52 | 72.78 | 72.07 | 72.12 | 266.93 | 319.57 | 341.11 | 182.62 |
| 시작 힙 (MiB) | 1,332 | 1,357 | 997 | 864 | 906 | 822 | 4,844 | 4,507 | 1,974 | 1,751 |
| 관측 최대 힙 (MiB) | 2,614 | 2,657 | 2,393 | 936 | 976 | 894 | 5,039 | 4,886 | 2,316 | 1,945 |
| 완료 힙 (MiB) | 2,614 | 2,657 | 2,033 | 936 | 976 | 894 | 4,681 | 4,886 | 2,316 | 1,945 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 140.94 | 155.84 | 141.99 | 79.02 | 75.44 | 70.81 | 75.77 | 87.82 | 89.44 | 202.69 |
| 시작 RSS (MiB) | 7,251.64 | 7,301.02 | 7,174.65 | 5,704.82 | 6,092.79 | 6,071.59 | 5,983.82 | 6,021.88 | 5,991.21 | 6,317.49 |
| 관측 최대 RSS (MiB) | 7,357.27 | 7,377.11 | 7,244.93 | 5,705.16 | 6,104.75 | 6,071.79 | 5,984.02 | 6,022.41 | 5,991.37 | 6,318.33 |
| 종료 RSS (MiB) | 7,357.27 | 7,377.11 | 7,244.93 | 5,705.13 | 6,104.71 | 6,071.79 | 5,984.02 | 6,022.34 | 5,991.37 | 6,318.33 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 140 | 0 | 0 | 0 | 0 | 0 | 16 |
| 프로세스 쓰기 (B) | 3,999,913 | 6,017,910 | 4,362,583 | 6,609 | 0 | 0 | 2,480,109 | 3,639,185 | 4,044,806 | 35,738 |
| 읽기 횟수 | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 2 |
| 쓰기 횟수 | 482 | 726 | 522 | 2 | 0 | 0 | 302 | 440 | 494 | 21 |
| 봇 수신 (B) | 1,687,996 | 1,689,763 | 1,689,936 | 1,772,066 | 1,772,315 | 1,771,312 | 1,655,190 | 1,653,985 | 1,653,220 | 2,176,972 |
| 압축 해제 (B) | 18,469,565 | 18,694,578 | 18,575,122 | 16,715,896 | 16,719,948 | 16,717,371 | 12,492,918 | 12,424,791 | 12,432,005 | 20,700,376 |
| 전체 패킷 | 857 | 831 | 776 | 869 | 884 | 829 | 556 | 573 | 506 | 657 |
| 월드 패킷 | 361 | 374 | 364 | 590 | 592 | 591 | 291 | 294 | 288 | 646 |
| 청크 패킷 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 292 |
| 섹션 패킷 | 5 | 12 | 10 | 2 | 2 | 2 | 2 | 3 | 2 | 0 |
| 블록 패킷 | 11 | 13 | 12 | 5 | 3 | 5 | 9 | 10 | 5 | 5 |
| 조명 패킷 | 113 | 113 | 113 | 349 | 349 | 349 | 45 | 45 | 45 | 348 |
| 상자 쓰기 (누적 ms) | 21.68 | 23.64 | 21.14 | 11.26 | 10.54 | 12.58 | 12.65 | 9.52 | 11.88 | — |
| 하늘광 제출 (누적 ms) | 6.35 | 6.79 | 7.42 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.06 | 0.06 | 0.05 | 0.09 | 0.09 | 0.09 | 0.13 | 0.1 | 0.12 | — |
| 높이맵 재구성 (누적 ms) | 0.06 | 0.05 | 0.04 | 0.04 | 0.03 | 0.04 | 0.04 | 0.04 | 0.04 | — |
| 이력 직렬화 (누적 ms) | 6.24 | — | — | 7.13 | — | — | 5.49 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 1.77 | 1.82 | 1.66 | 1.57 | 1.31 | 1.65 | 1.75 | 1.07 | 1.49 | — |
| 틱 전송 처리 (누적 ms) | 41.02 | 32.28 | 37.01 | 29.26 | 32.8 | 28.81 | 27.8 | 30.24 | 26.82 | — |
| 청크 전송 처리 (누적 ms) | 32.2 | 26.75 | 31.96 | 21.24 | 20.41 | 20.52 | 20.78 | 22.28 | 20.6 | — |
| 패킷 생성 (누적 ms) | 31.16 | 25.49 | 30.89 | 20.36 | 19.55 | 19.55 | 19.72 | 21.26 | 19.45 | — |
| 전송 요청 (누적 ms) | 0.72 | 0.89 | 0.96 | 0.62 | 0.64 | 0.63 | 0.63 | 1.3 | 0.68 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.6 | 0.64 | 0.69 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 1,007.04 | 929.11 | 942.56 | — |
| 균일 조명 등록 (누적 ms) | 0.17 | 0.18 | 0.1 | — | — | — | — | — | — | — |

</details>

<details>
<summary>대형 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 |
| 처리량 (백만 블록/s) | 6.89 | 8.91 | 6.97 | 9.05 | 9.16 | 9.26 | 4.05 | 4.21 | 3.65 | 7.37 |
| 표본 일치 (ms) | 334.81 | 209.23 | 339.04 | 128.13 | 111.21 | 95.64 | 175.2 | 127.86 | 190.78 | 835.69 |
| 완료 (ms) | 1,425.84 | 1,103 | 1,410.56 | 1,086.5 | 1,072.75 | 1,061.34 | 2,424.38 | 2,336.92 | 2,692.27 | 1,333.95 |
| 작업 큐 안정 (ms) | 334.81 | 209.23 | 339.04 | 145.95 | 111.21 | 111.24 | 175.2 | 177.91 | 190.78 | 835.69 |
| 조명 안정 (ms) | 1,425.84 | 951.45 | 1,410.56 | 592.84 | 523.85 | 518.16 | 2,424.38 | 2,336.92 | 2,692.27 | 1,333.95 |
| 전송 큐 안정 (ms) | 1,107.06 | 1,103 | 1,088.24 | 1,086.5 | 1,072.75 | 1,061.34 | 1,160.24 | 1,133.3 | 1,118.11 | — |
| 조명 안정 이후 (ms) | 0 | 149.12 | 0 | 496.09 | 548.9 | 542.02 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,860.86 | 1,551.29 | 1,851.66 | 1,526.64 | 1,520.49 | 1,511.51 | 2,888.15 | 2,788.8 | 3,145.02 | 1,782.07 |
| 평균 MSPT (ms) | 13.41 | 6.56 | 12.52 | 3.92 | 3.85 | 3.58 | 36.01 | 32.72 | 25.54 | 4.22 |
| P99 MSPT (ms) | 32.58 | 17.74 | 29.41 | 11.61 | 8.86 | 8.6 | 82.37 | 67.27 | 67.78 | 32.02 |
| 최대 MSPT (ms) | 32.58 | 17.74 | 29.41 | 11.61 | 8.86 | 8.6 | 82.37 | 67.27 | 67.78 | 32.02 |
| 평균 틱 간격 (ms) | 49.94 | 49.97 | 49.92 | 49.94 | 49.96 | 50 | 49.99 | 49.98 | 50.03 | 50.13 |
| 최대 틱 간격 (ms) | 73.03 | 63.59 | 71.55 | 62.95 | 54.89 | 62.47 | 104.39 | 100.86 | 94.71 | 78.78 |
| 표본까지 최대 MSPT (ms) | 29.78 | 12.55 | 26.22 | 3.15 | 3.67 | 3.02 | 47.75 | 35.62 | 42.61 | 5.29 |
| 표본까지 최대 간격 (ms) | 73.03 | 58.48 | 61.08 | 51.7 | 51.01 | 50.33 | 90.29 | 80.61 | 88.56 | 60.24 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 33 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 2,211.32 | 2,225.44 | 2,119.81 | 1,695.82 | 1,970.99 | 1,993.14 | 3,001.23 | 3,244.29 | 3,554.32 | 2,282.75 |
| 프로세스 관측 (ms) | 2,031.63 | 1,766.31 | 2,040.31 | 1,760.71 | 1,758.68 | 1,760 | 2,888.45 | 2,923.3 | 3,324.35 | 2,010.32 |
| 사용자 CPU (ms) | 3,296.88 | 2,031.25 | 2,703.12 | 1,328.12 | 1,359.38 | 1,078.12 | 2,968.75 | 2,718.75 | 2,484.38 | 3,156.25 |
| 커널 CPU (ms) | 187.5 | 140.62 | 265.62 | 156.25 | 78.12 | 156.25 | 234.38 | 218.75 | 140.62 | 515.62 |
| 표본까지 틱 | 7 | 4 | 7 | 3 | 3 | 2 | 3 | 3 | 3 | 17 |
| 관측 틱 | 38 | 31 | 37 | 31 | 31 | 31 | 58 | 56 | 63 | 36 |
| 총 할당 (MiB) | 317.43 | 125.46 | 290.98 | 69.61 | 69.32 | 69.93 | 312.25 | 273.99 | 178.16 | 174.95 |
| 시작 힙 (MiB) | 2,703 | 2,699 | 2,086 | 948 | 988 | 912 | 4,713 | 4,917 | 2,348 | 2,003 |
| 관측 최대 힙 (MiB) | 2,798 | 2,985 | 2,402 | 1,019 | 1,056 | 984 | 5,024 | 5,190 | 2,506 | 2,179 |
| 완료 힙 (MiB) | 2,685 | 2,985 | 2,402 | 1,002 | 1,056 | 984 | 1,019 | 704 | 2,506 | 2,179 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 | 0 |
| CPU 사용률 (%) | 171.51 | 120.31 | 144.45 | 82.55 | 86.12 | 79.69 | 107.82 | 100.44 | 75.98 | 188.87 |
| 시작 RSS (MiB) | 7,357.27 | 7,377.11 | 7,244.93 | 5,705.2 | 6,104.83 | 6,071.79 | 5,983.99 | 6,022.35 | 5,991.32 | 6,318.31 |
| 관측 최대 RSS (MiB) | 7,391.46 | 7,413.38 | 7,281.23 | 5,705.56 | 6,108.99 | 6,071.96 | 5,984.19 | 6,030.89 | 5,991.45 | 6,318.67 |
| 종료 RSS (MiB) | 7,391.46 | 7,413.38 | 7,281.23 | 5,701.79 | 6,108.99 | 6,071.96 | 5,984.19 | 6,030.89 | 5,991.38 | 6,318.67 |
| 프로세스 읽기 (B) | 6,610 | 0 | 0 | 6,605 | 0 | 0 | 6,608 | 0 | 0 | 10,500 |
| 프로세스 쓰기 (B) | 2,627,362 | 881,433 | 4,124,313 | 0 | 0 | 0 | 3,035,466 | 2,326,248 | 366,537 | 50,384 |
| 읽기 횟수 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 361 | 107 | 498 | 0 | 0 | 0 | 365 | 276 | 40 | 30 |
| 봇 수신 (B) | 1,620,127 | 1,664,976 | 1,627,352 | 2,018,570 | 2,019,880 | 2,021,639 | 1,652,412 | 1,651,163 | 1,653,259 | 2,371,182 |
| 압축 해제 (B) | 11,676,317 | 11,648,519 | 12,273,067 | 17,574,607 | 17,589,073 | 17,671,326 | 10,973,828 | 10,953,562 | 11,014,690 | 20,583,618 |
| 전체 패킷 | 436 | 436 | 496 | 829 | 855 | 867 | 451 | 507 | 554 | 667 |
| 월드 패킷 | 281 | 293 | 286 | 593 | 593 | 590 | 288 | 294 | 295 | 649 |
| 청크 패킷 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 292 |
| 섹션 패킷 | 2 | 3 | 1 | 2 | 2 | 1 | 3 | 2 | 5 | 3 |
| 블록 패킷 | 3 | 8 | 6 | 7 | 6 | 3 | 6 | 10 | 9 | 6 |
| 조명 패킷 | 38 | 44 | 42 | 348 | 348 | 349 | 45 | 45 | 45 | 348 |
| 하늘광 제출 (누적 ms) | 8.24 | 7.37 | 6.18 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.2 | 0.11 | 0.17 | 0.2 | 0.21 | 0.29 | 0.3 | 0.27 | 0.19 | — |
| 높이맵 재구성 (누적 ms) | 107.38 | 109.09 | 113.9 | 45.07 | 40.4 | 35.81 | 70 | 68.37 | 64.61 | — |
| 복원 (누적 ms) | 157.33 | 148.01 | 156.26 | 65.56 | 58.82 | 52.4 | 92.41 | 90.42 | 88.11 | — |
| 이력 역직렬화 (누적 ms) | 2.3 | — | — | 1.74 | — | — | 2.02 | — | — | — |
| 틱 전송 처리 (누적 ms) | 31.51 | 29.06 | 30.21 | 27.77 | 30.75 | 26.06 | 25.93 | 27.27 | 21.11 | — |
| 청크 전송 처리 (누적 ms) | 27.11 | 25.5 | 26.6 | 19.22 | 21.63 | 17.95 | 21.55 | 22.32 | 17.55 | — |
| 패킷 생성 (누적 ms) | 25.76 | 24.12 | 25.31 | 18.36 | 20.56 | 17.13 | 19.66 | 20.92 | 16.58 | — |
| 전송 요청 (누적 ms) | 0.89 | 1.01 | 0.86 | 0.57 | 0.61 | 0.6 | 0.67 | 0.86 | 0.68 | — |
| 청크 쓰기 대기 (누적 ms) | 351,012.48 | 219,051.19 | 359,063.73 | 104,165.01 | 80,284.28 | 76,008.94 | 157,454.78 | 129,556.64 | 143,334.57 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.63 | 0.61 | 0.48 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 1,476.49 | 1,490.09 | 1,378.82 | — |
| 균일 조명 등록 (누적 ms) | 0.09 | 0.06 | 0.09 | — | — | — | — | — | — | — |

</details>

<details>
<summary>이전 측정과 알고리즘별 기록</summary>

## 2026-12-18 Vanilla 조명과 비정렬 편집

BuildPali 조명 3종과 이력 3종, Paper + FAWE를 각각 세 번 실행했다. 아래 비교는 같은 장비에서 서버를 하나씩 띄운 30회, 준비 작업을 제외한 360건이다. 각 회차는 같은 시드의 새 월드에서 힙 8 GiB, 봇 1개, 준비 작업 8건과 측정 작업 12건으로 구성했다. 회차마다 환경 순서를 순환했다. 서버에 설정한 편집 예산은 40ms, 전송 한도는 틱당 16청크·추정 256 KiB다. FAWE는 공개 명령으로 실행했고 디스크 이력과 조명 모드 1을 확인했다.

- **완료와 응답성**. Paper + FAWE의 12개 완료 시간 중앙값 합계는 7.40초다. Moonrise HYBRID는 7.97초로 7.7% 더 걸렸고 12개 중 7개 작업을 더 빨리 마쳤다. Moonrise는 이력 모드별로 12개 모두 P99가 낮았다. 바닐라는 3~4개, ScalableLux는 0개 작업에서 완료 시간이 더 짧았다.
- **비정렬 채우기**. Vanilla DISK는 2,484ms, Paper + FAWE는 564ms였다. 바닐라에서는 조명 안정과 완료가 일치했다. Moonrise HYBRID는 조명 안정 490ms, 그 뒤 완료까지 449ms가 걸렸다. 바닐라의 조명과 Moonrise의 동기화 대기가 여전히 크다.
- **비정렬 취소**. Vanilla의 세 이력 모드 9회는 모두 876~916ms 범위였다. Vanilla DISK의 완료 중앙값은 900ms, P99는 11.34ms였다. 외부 비교군은 711ms, 24.07ms였다.
- **측정 편차**. Vanilla DISK 비정렬 채우기 P99는 29.77, 55.00, 62.53ms였다. 같은 구간의 GC 시간은 39, 46, 53ms였다. GC와 다른 작업이 겹치므로 이것만으로 지연 원인을 단정할 수 없다. 서로 다른 시간대의 합계 대신 아래 교대 실행으로 구현 차이를 비교했다.

### 조명·이력 조합별 요약

각 작업의 3회 중앙값을 사용했다. 완료·할당·GC·수신량은 12개 중앙값의 합이다. 평균 MSPT는 작업별 평균의 산술평균, P99는 작업별 P99의 중앙값이다. 최대 MSPT와 틱 간격은 작업별 최댓값의 중앙값 중 가장 큰 값이다. 우세 건수는 완료 시간과 P99가 각각 Paper + FAWE보다 작은 작업 수다. 시각 표의 회차별 합계와 작업별 중앙값의 합은 계산 순서가 달라 일치하지 않을 수 있다.

| 환경 | 완료 합 (초) | 평균 MSPT | P99 | 최대 MSPT | 최대 간격 (ms) | 할당 (MiB) | GC (ms) | 수신 (MiB) | 완료 우세 | P99 우세 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 21.09 | 7.83 | 20.93 | 55 | 113.16 | 5,114.06 | 46 | 8.82 | 3 | 5 |
| Vanilla HYBRID | 21.59 | 7.93 | 21.69 | 37.78 | 80.33 | 5,239.96 | 56 | 8.83 | 4 | 6 |
| Vanilla MEMORY | 21.14 | 8.01 | 21.04 | 36.64 | 86.78 | 5,166.9 | 73 | 8.81 | 3 | 6 |
| Moonrise DISK | 8.04 | 2.94 | 6.69 | 8.62 | 83.71 | 602.62 | 57 | 10.17 | 7 | 12 |
| Moonrise HYBRID | 7.97 | 3.11 | 6.8 | 9.15 | 55.95 | 591.75 | 0 | 10.17 | 7 | 12 |
| Moonrise MEMORY | 8.56 | 3.51 | 7.07 | 12.77 | 58.8 | 600.6 | 0 | 10.16 | 7 | 12 |
| ScalableLux DISK | 22.33 | 23.64 | 68.15 | 81.27 | 159.7 | 2,006.69 | 42 | 8.74 | 0 | 0 |
| ScalableLux HYBRID | 23.39 | 20.73 | 60.43 | 76.91 | 99.87 | 1,993.11 | 0 | 8.74 | 0 | 0 |
| ScalableLux MEMORY | 34.13 | 21.55 | 62.84 | 79.9 | 115.49 | 2,358.32 | 0 | 8.73 | 0 | 0 |
| Paper + FAWE | 7.4 | 4.36 | 17.57 | 29.56 | 81.51 | 1,339.04 | 59 | 12.77 | — | — |

### 비정렬 채우기

| 환경 | 완료 (ms) | 조명 안정 (ms) | 조명 이후 (ms) | P99 | 최대 간격 (ms) | 할당 (MiB) | GC (ms) | 수신 (KiB) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 2,484.21 | 2,484.21 | 0 | 55 | 96.2 | 752.44 | 46 | 1,177.87 |
| Vanilla HYBRID | 2,806.04 | 2,806.04 | 0 | 30.33 | 79.36 | 833.23 | 56 | 1,174.42 |
| Vanilla MEMORY | 2,437.17 | 2,437.17 | 0 | 25.2 | 86.78 | 795.43 | 73 | 1,176.62 |
| Moonrise DISK | 913.12 | 501.33 | 448.56 | 7.05 | 83.71 | 69.26 | 57 | 1,308.89 |
| Moonrise HYBRID | 939.52 | 490.21 | 449.31 | 9.15 | 55.6 | 68.57 | 0 | 1,310.61 |
| Moonrise MEMORY | 934.19 | 611.39 | 298.02 | 9.81 | 55.59 | 70.8 | 0 | 1,325.87 |
| ScalableLux DISK | 1,888.93 | 1,888.93 | 0 | 73.3 | 94.96 | 211.31 | 0 | 1,161.68 |
| ScalableLux HYBRID | 1,981.1 | 1,981.1 | 0 | 76.91 | 92.09 | 197.25 | 0 | 1,159.94 |
| ScalableLux MEMORY | 1,918.75 | 1,918.75 | 0 | 79.9 | 99.27 | 186.2 | 0 | 1,157.29 |
| Paper + FAWE | 564.13 | 564.13 | 0 | 24.35 | 81.51 | 141.6 | 0 | 1,700.07 |

### 비정렬 취소

| 환경 | 완료 (ms) | 조명 안정 (ms) | 조명 이후 (ms) | P99 | 최대 간격 (ms) | 할당 (MiB) | GC (ms) | 수신 (KiB) |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 900 | 656.44 | 247.91 | 11.34 | 58.42 | 91.08 | 0 | 1,162.94 |
| Vanilla HYBRID | 914.08 | 867.15 | 47.08 | 17.26 | 58.75 | 88.34 | 0 | 1,171.58 |
| Vanilla MEMORY | 896.21 | 699.49 | 194.97 | 16.88 | 64.8 | 89.7 | 0 | 1,165.47 |
| Moonrise DISK | 883.5 | 340.97 | 548.61 | 5.33 | 53.64 | 56.99 | 0 | 1,433.85 |
| Moonrise HYBRID | 890.66 | 346.55 | 544.11 | 7.03 | 55.95 | 56.08 | 0 | 1,433.64 |
| Moonrise MEMORY | 888.67 | 455.61 | 446.47 | 6.54 | 54.12 | 55.17 | 0 | 1,426.64 |
| ScalableLux DISK | 3,043.79 | 3,043.79 | 0 | 71.94 | 100.18 | 246.92 | 0 | 1,157.76 |
| ScalableLux HYBRID | 3,684.34 | 3,684.34 | 0 | 59.35 | 92.93 | 143.36 | 0 | 1,158.83 |
| ScalableLux MEMORY | 2,425.42 | 2,425.42 | 0 | 69.1 | 94.4 | 244.86 | 0 | 1,156.7 |
| Paper + FAWE | 710.93 | 710.93 | 0 | 24.07 | 72.28 | 101.31 | 0 | 1,786.04 |

### 작업별 완료 시간과 P99

각 칸은 완료 시간 / P99 MSPT 순이며 단위는 ms다. 정렬·이웃 마스크·시야 안·혼합은 4,096,000블록, 비정렬은 4,000,000블록, 대형은 9,830,400블록이다.

| 환경 | 정렬 채우기 | 이웃 마스크 채우기 | 시야 안 채우기 | 혼합 채우기 | 비정렬 채우기 | 대형 채우기 |
|---|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 2,143.71 / 26.23 | 2,285.04 / 26.44 | 2,087.89 / 29.61 | 3,267.92 / 40.47 | 2,484.21 / 55 | 4,280.86 / 28.6 |
| Vanilla HYBRID | 2,397.35 / 30.45 | 2,388.14 / 26.11 | 1,944.26 / 31.1 | 3,148.31 / 37.78 | 2,806.04 / 30.33 | 4,702.2 / 30.16 |
| Vanilla MEMORY | 2,420.08 / 32.84 | 2,548.11 / 29.76 | 1,878.63 / 26.74 | 3,053.28 / 36.64 | 2,437.17 / 25.2 | 4,534.34 / 32.87 |
| Moonrise DISK | 297.67 / 7.06 | 354.88 / 3.74 | 627.59 / 7.6 | 938.67 / 6.52 | 913.12 / 7.05 | 1,144.68 / 4.71 |
| Moonrise HYBRID | 267.07 / 7.59 | 361.45 / 8.21 | 643.51 / 6.38 | 940.1 / 6.75 | 939.52 / 9.15 | 1,113.96 / 6.15 |
| Moonrise MEMORY | 280.39 / 6.69 | 429.6 / 5.5 | 678.46 / 6.69 | 1,292.44 / 8.71 | 934.19 / 9.81 | 1,138.33 / 12.77 |
| ScalableLux DISK | 1,744.72 / 68.32 | 1,212.24 / 81.27 | 1,444.44 / 67.98 | 1,937.3 / 57.25 | 1,888.93 / 73.3 | 3,291.04 / 77.74 |
| ScalableLux HYBRID | 1,387.55 / 61.51 | 1,045.88 / 62.98 | 1,046.9 / 61.87 | 3,084.39 / 55.91 | 1,981.1 / 76.91 | 2,551.3 / 68.89 |
| ScalableLux MEMORY | 10,619.25 / 62.75 | 1,382.48 / 60.09 | 1,964.24 / 64.15 | 2,700.44 / 54.45 | 1,918.75 / 79.9 | 2,557.35 / 73.55 |
| Paper + FAWE | 402.42 / 18.19 | 477.69 / 16.2 | 370.53 / 14.87 | 572.18 / 21.04 | 564.13 / 24.35 | 611.69 / 27.52 |

| 환경 | 정렬 취소 | 이웃 마스크 취소 | 시야 안 취소 | 혼합 취소 | 비정렬 취소 | 대형 취소 |
|---|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 570.11 / 15.63 | 466.81 / 11.44 | 641.31 / 12.04 | 882.8 / 15.61 | 900 / 11.34 | 1,082.22 / 14.28 |
| Vanilla HYBRID | 455.05 / 9.65 | 463.32 / 9.78 | 634.45 / 14.75 | 634.66 / 10.97 | 914.08 / 17.26 | 1,101.94 / 13.15 |
| Vanilla MEMORY | 556.01 / 12.97 | 397.55 / 11.29 | 634.14 / 14.73 | 674.15 / 11.94 | 896.21 / 16.88 | 1,110.78 / 14.45 |
| Moonrise DISK | 275.53 / 3.89 | 237.99 / 4.78 | 620.77 / 7.71 | 670.65 / 6.86 | 883.5 / 5.33 | 1,075.32 / 8.62 |
| Moonrise HYBRID | 280.56 / 6.73 | 269.18 / 5.11 | 595.59 / 7.12 | 600.05 / 4.92 | 890.66 / 7.03 | 1,073.28 / 6.86 |
| Moonrise MEMORY | 320.77 / 6.44 | 287.02 / 8 | 613.24 / 7.44 | 622.04 / 9.46 | 888.67 / 6.54 | 1,070.58 / 6.1 |
| ScalableLux DISK | 1,679.59 / 65.09 | 987.39 / 50.18 | 1,390.77 / 57.41 | 1,631.18 / 59.94 | 3,043.79 / 71.94 | 2,082.74 / 70.34 |
| ScalableLux HYBRID | 1,493.73 / 57.88 | 1,318.82 / 57.72 | 1,549.31 / 53.37 | 1,861.22 / 39.17 | 3,684.34 / 59.35 | 2,381.05 / 63.24 |
| ScalableLux MEMORY | 2,277.42 / 61.55 | 1,743.58 / 62.92 | 1,432.22 / 58.67 | 2,698.13 / 58.37 | 2,425.42 / 69.1 | 2,412.61 / 73.46 |
| Paper + FAWE | 647.03 / 16.08 | 373.02 / 14.69 | 648.97 / 16.95 | 674.13 / 13.72 | 710.93 / 24.07 | 1,347.99 / 29.56 |

### 측정 시각과 빌드

한국 시각으로 결과를 기록한 때다. 빌드 열은 실행한 계측 JAR의 SHA-256 앞 10자리다. 외부 비교군에는 플러그인 파일의 해시를 사용했다.

| 환경 | 빌드 | 1회 | 2회 | 3회 | 12건 완료 합 범위 (초) | 비정렬 채우기 P99 범위 (ms) |
|---|---|---:|---:|---:|---:|---:|
| Vanilla DISK | `73861fc9fe` | 16:32:57 | 17:35:56 | 18:02:30 | 18.68~21.97 | 29.77~62.53 |
| Vanilla HYBRID | `73861fc9fe` | 16:43:45 | 17:09:44 | 18:13:55 | 20.45~21.95 | 27.24~65.87 |
| Vanilla MEMORY | `73861fc9fe` | 16:54:55 | 17:21:04 | 17:47:09 | 20.79~21.48 | 24~29.44 |
| Moonrise DISK | `73861fc9fe` | 16:35:41 | 18:32:08 | 18:38:23 | 7.91~8.15 | 4.57~10.04 |
| Moonrise HYBRID | `73861fc9fe` | 18:24:00 | 18:29:20 | 18:16:46 | 7.78~8.02 | 7.12~9.27 |
| Moonrise MEMORY | `73861fc9fe` | 18:35:35 | 17:24:14 | 17:50:27 | 7.68~8.79 | 5.93~11.6 |
| ScalableLux DISK | `73861fc9fe` | 16:40:03 | 17:43:29 | 18:10:13 | 18.35~36.45 | 72.09~81.57 |
| ScalableLux HYBRID | `73861fc9fe` | 16:51:13 | 17:17:25 | 18:21:14 | 21.48~36.59 | 73.6~90.58 |
| ScalableLux MEMORY | `73861fc9fe` | 17:02:28 | 17:28:41 | 17:55:10 | 32.51~38.15 | 78.09~83 |
| Paper + FAWE | `36a925a1d9` | 17:06:03 | 17:32:19 | 17:58:47 | 6.78~7.75 | 23.16~24.37 |

Moonrise에서 새 월드의 청크 생성 중 7회 중단됐다. 편집 측정 전에 연결이 끊겨 같은 시드와 설정으로 각각 새 월드에서 다시 실행했다. 9회 성공한 성능 표와 별개로 봐야 한다. 로그에는 방향 값이 없는 예외가 나타났으며 원인은 확인하지 못했다.

| 중단 시각 | 이력 | 회차 | 청크 |
|---|---|---|---|
| 16:44:31 | HYBRID | 1 | (-15,-14) |
| 16:55:41 | MEMORY | 1 | (15,1) |
| 17:10:28 | HYBRID | 2 | (15,1) |
| 17:36:39 | DISK | 2 | (-15,-14) |
| 18:03:16 | DISK | 3 | (15,1) |
| 18:24:31 | MEMORY | 1 | (15,1) |
| 18:32:41 | DISK | 3 | (15,1) |

### 최종 빌드와 기본 경로의 교대 실행

채우기 완료 시간은 16.4%, 취소 완료 시간은 43.6% 줄었다. 취소 시 조명 안정 시간은 69.7%, 할당량은 85.9% 줄었다. P99는 채우기에서 0.12ms, 취소에서 2.24ms 증가했다. 최대 틱 간격은 줄었으나 P99 개선은 확인하지 못했다. 같은 조건에서도 측정 시각에 따라 편차가 커서 아래 교대 실행의 변화율과 전체 조합 표의 절대 시간을 섞지 않는다.

최종 조합 표와 별개로 Vanilla DISK에서 두 빌드를 세 쌍 더 실행했다. 같은 조건과 서버 계측을 사용했고, 실험용 최적화를 모두 끈 기본 경로와 선택기 없이 빌드한 최종 경로를 비교했다. 단위는 ms이며 표시한 수치는 각각 세 회차의 중앙값이다. 변화율은 기본 경로에 대한 최종 경로의 차이로, 음수면 해당 값이 작다.

| 방법 | 빌드 | 기록 시각 | 채우기 완료 | 채우기 P99 | 취소 완료 | 취소 P99 |
|---|---|---|---:|---:|---:|---:|
| 전체 셀 검사 | `15e66250c3` | 18:41:40, 18:51:04, 18:54:14 | 1,908.77 | 18.93 | 1,708.87 | 11.18 |
| 팔레트·경계·유휴 제출·혼합 복원 | `73861fc9fe` | 18:44:48, 18:47:55, 18:57:20 | 1,595.96 | 19.05 | 964.07 | 13.42 |

| 비정렬 지표 | 기본 채우기 | 최종 채우기 | 차이 | 기본 취소 | 최종 취소 | 차이 |
|---|---:|---:|---:|---:|---:|---:|
| 완료 | 1,908.77 | 1,595.96 | -16.4% | 1,708.87 | 964.07 | -43.6% |
| 작업 큐 안정 | 203.78 | 161.63 | -20.7% | 261.92 | 217.32 | -17% |
| 조명 안정 | 1,908.77 | 1,595.96 | -16.4% | 1,708.87 | 518.25 | -69.7% |
| 평균 MSPT | 5.29 | 5.59 | +5.6% | 5.14 | 4.85 | -5.6% |
| P99 MSPT | 18.93 | 19.05 | +0.6% | 11.18 | 13.42 | +20% |
| 최대 MSPT | 18.93 | 19.05 | +0.6% | 11.18 | 13.42 | +20% |
| 최대 틱 간격 | 61.96 | 61.02 | -1.5% | 58.78 | 53.49 | -9% |
| 할당 (MiB) | 710.51 | 604.16 | -15% | 635.23 | 89.51 | -85.9% |
| 최대 관측 힙 (MiB) | 6,448 | 6,151 | -4.6% | 7,412 | 6,397 | -13.7% |
| 완료 힙 (MiB) | 6,448 | 6,151 | -4.6% | 7,412 | 6,397 | -13.7% |
| GC | 0 | 0 | — | 0 | 0 | — |
| 수신 (KiB) | 1,177.32 | 1,177.08 | -0.02% | 1,184.95 | 1,199.33 | +1.2% |

| 작업 | 기본 완료 | 최종 완료 | 기본 조명 안정 | 최종 조명 안정 | 기본 P99 | 최종 P99 |
|---|---:|---:|---:|---:|---:|---:|
| 정렬 채우기 | 1,482.71 | 1,578.95 | 1,482.71 | 1,578.95 | 22.65 | 23.4 |
| 정렬 취소 | 401.25 | 371.45 | 401.25 | 371.45 | 10.78 | 11.19 |
| 이웃 마스크 채우기 | 1,518.79 | 1,516.61 | 1,518.79 | 1,516.61 | 13.54 | 12.92 |
| 이웃 마스크 취소 | 335.44 | 336.67 | 335.44 | 336.67 | 7.33 | 7.64 |
| 시야 안 채우기 | 1,345.82 | 1,306.7 | 1,345.82 | 1,306.7 | 21.43 | 22 |
| 시야 안 취소 | 612.15 | 624.4 | 314.11 | 285.97 | 13.75 | 12.43 |
| 혼합 채우기 | 2,109.97 | 1,984.4 | 2,109.97 | 1,984.4 | 26.52 | 23.56 |
| 혼합 취소 | 646 | 661.95 | 548.14 | 526.43 | 11.81 | 15.07 |
| 비정렬 채우기 | 1,908.77 | 1,595.96 | 1,908.77 | 1,595.96 | 18.93 | 19.05 |
| 비정렬 취소 | 1,708.87 | 964.07 | 1,708.87 | 518.25 | 11.18 | 13.42 |
| 대형 채우기 | 3,234.68 | 3,435.43 | 3,234.68 | 3,435.43 | 24.98 | 52.74 |
| 대형 취소 | 1,102.26 | 1,155.53 | 723.42 | 699.96 | 12.17 | 10.76 |

### 채택한 방법과 검증 범위

- 바닐라에서 블록광을 건드릴 필요가 없는 균일한 부분 섹션은 상태 쌍과 로컬 좌표 범위별로 팔레트를 만들어 독립 복사한다. 공기를 불투명 블록으로 바꾸고 내부에 별도 광량 차이가 없을 때는 여섯 면을 겹치지 않게 검사한다. 쓰기와 활성 작업이 모두 끝났으면 같은 틱에 조명 큐를 제출한다. 활성 작업이 있으면 기존 병합 시간을 지킨다.
- 첫 교대 실행에서 비정렬 취소가 느려져 혼합 섹션 복원을 추가 점검했다. 이력이 현재 상태와 일치하며 공기와 완전 차광 상태만 있던 섹션이 모두 공기로 돌아가고 블록광을 갱신할 필요가 없을 때, 열의 하늘광 높이를 갱신한 후 직접 하늘에 열린 빈 섹션만 일괄 처리한다. 위에 차광 블록이 있거나 뒤이어 다른 상태가 쓰였으면 내부까지 검사한다. 이 경로는 Vanilla에만 적용된다. 첫 독립 측정은 16:24:41에 기록한 빌드 `db0c2a7f2c`였다. 비정렬 취소는 884ms, 할당량은 약 98MiB였다. 최종 빌드에서는 기존 높이 판정 경로를 함께 사용한다.
- JFR에서 비정렬 채우기의 부분 하늘광 검사 호출 스택에 약 49MB의 할당 표본 가중치가 관측됐다. 기본 경로에서 부분 섹션 쓰기가 상자 쓰기 시간 대부분을 차지했다. JFR은 후보 선택에만 사용했다.
- 전체 비교 360건 모두 서버 안정 조건에 도달했고 대상 블록 종류 전수 검사에서 불일치가 없었다. 혼합 재료는 허용 집합을 검사했다. 표본 일치 시각을 전체 반영 완료로 쓰지 않았다. 모든 블록 엔티티의 내부 데이터나 클라이언트 렌더링까지 검증한 것은 아니다.
- BuildPali 324건은 편집 영역과 외곽 한 겹의 블록광·하늘광 및 외곽 블록 상태 해시가 기본 경로와 일치했다. 비정렬 채우기와 취소는 아래쪽 32블록의 하늘광까지 일치했다. 다른 영역에서는 기본 경로 자체도 새 월드별로 깊은 하늘광 해시가 달라져 원인을 확정하지 못했다. 외부 비교군에서는 같은 조명 해시를 얻지 못했다.
- 별도 Vanilla 월드의 같은 좌표에 바닐라 채우기와 BuildPali 채우기·취소를 실행했다. 정렬 64×64×64, 비정렬 62×58×60, 비정렬 영역 옆에 발광석 벽이 있는 경우, 일부가 32×32 지붕에 가린 경우의 8건이다. 가로 15블록, 위 15블록, 아래 32블록을 확장한 범위까지 블록광·하늘광 해시가 일치했다.
- 완료는 서버 안정 구간의 시작 시각이다. 안정 확인 종료에는 추가 관측 시간이 포함된다. 조명 이후 시간은 각 회차에서 완료 시각과 조명 안정 시각의 차이를 구한 후 중앙값을 냈다. 조명·작업·전송 큐는 겹쳐 실행되고 외부 비교군에는 전송 큐 시점이 없다. 단계별 누적 시간에는 내부 대기와 하위 호출이 포함된다. ScalableLux는 동기식 공개 API 호출과 내부 대기를 분리하지 못했다.
- 최대 힙은 틱 단위 관측값이다. 할당량에는 JVM 전체 스레드가 포함된다. 이번 실험은 강제 GC 후 유지량을 측정하지 않았다. CPU와 I/O는 명령 전송부터 안정 확인까지의 서버 프로세스 값이다. RSS는 약 250ms 간격으로 관측했다. 봇 수신량은 명령 직전부터 안정 확인 후 0.5초까지 집계했다. 패킷 직렬화·압축·소켓 대기는 개별 계측하지 않았다.

### Vanilla DISK 알고리즘·파이프라인 교차 측정

전체 셀 검사는 부분 섹션의 하늘광 검사 방식이다. 경계 검사는 균일한 공기를 채우는 차광 상자의 여섯 면을 겹치지 않게 전달한다. 팔레트 복사는 균일한 부분 섹션에서 하늘광만 갱신하고 512칸 이상을 쓸 때 적용한다. 같은 상태 쌍에서 로컬 범위별로 최대 16개를 보관하며 각 섹션에 독립 복사본을 준다. 블록 엔티티, 보호 영역, 관심 지점, 혼합 상태는 기존 처리 경로에 남긴다. 유휴 제출은 쓰기와 활성 작업이 끝난 틱에 조명 요청을 넘긴다. 내부 차광 사전 입력은 완전히 둘러싸인 섹션에 하늘광 0을 먼저 넣은 실험이다. 분할은 비정렬 작업에만 한 번에 쓰는 시간의 상한을 낮춘 실험이다.

결과 시각 하나가 새 월드 1회다. 회차마다 12건의 완료·조명 안정 시간을 합산했다. 나머지 지표는 비정렬 채우기와 취소에 대한 값이다. 반복한 조합은 회차 중앙값이며 시간은 별도 표기가 없으면 ms다. 해시 불일치는 전체 회차 중 편집 영역과 외곽 한 겹의 조명 또는 외곽 블록 상태가 기본 경로와 달랐던 작업 수다.

| 방법 | 결과 시각 | 완료 합 (초) | 조명 합 (초) | 부분 쓰기 | 비정렬 조명 | P99 | 최대 간격 | 취소 완료 | 취소 P99 | 할당 (MiB) | 해시 불일치 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 전체 셀 검사 | 12:50:16, 13:25:55, 13:32:08 | 15.73 | 14.94 | 82.45 | 1,909.42 | 18.63 | 62.82 | 1,533.71 | 10.9 | 765.68 | 0 |
| 내부 차광 사전 입력 | 12:53:19 | 12.46 | 12.16 | 76.82 | 1,886.02 | 15.87 | 60.86 | 1,577.14 | 24.47 | 699.09 | 11 |
| 경계 검사 | 12:56:24 | 16.22 | 15.42 | 95.95 | 1,773.98 | 18.41 | 62.12 | 1,664.98 | 14.93 | 636.54 | 0 |
| 팔레트 복사 | 12:59:27, 13:22:51 | 15.37 | 14.54 | 43.39 | 1,764.09 | 18.14 | 62.25 | 1,575.93 | 13.95 | 718.22 | 0 |
| 유휴 제출 | 13:02:33 | 15.61 | 14.72 | 73.84 | 1,786.86 | 19.09 | 63.37 | 1,529.9 | 19.34 | 652.53 | 0 |
| 경계 검사 + 팔레트 복사 | 13:05:37, 13:19:43 | 15.21 | 14.33 | 44.34 | 1,573.83 | 22.5 | 66.29 | 1,647.44 | 15.53 | 608.34 | 0 |
| 내부 차광 사전 입력 + 경계 검사 | 13:08:39 | 11.97 | 11.62 | 94.04 | 1,521.49 | 19.52 | 62.28 | 1,525.61 | 52.2 | 603.28 | 11 |
| 내부 차광 사전 입력 + 경계 검사 + 팔레트 복사 + 유휴 제출 | 13:11:41 | 12 | 11.8 | 49.97 | 1,514.94 | 19.28 | 61.48 | 1,671.32 | 59.39 | 622.34 | 10 |
| 경계 검사 + 팔레트 복사 + 유휴 제출 | 13:16:38, 13:29:02, 13:35:12 | 15.23 | 14.43 | 48.33 | 1,580.47 | 19.48 | 61.27 | 1,546.83 | 11.64 | 607.77 | 0 |
| 경계 검사 + 팔레트 복사 + 유휴 제출 + ¼ 분할 | 13:40:16 | 15.26 | 14.32 | 41.84 | 1,509.88 | 20.17 | 78.65 | 1,550.88 | 9.83 | 638.83 | 0 |
| 경계 검사 + 팔레트 복사 + 유휴 제출 + ½ 분할 | 13:43:20 | 14.94 | 14.14 | 44.79 | 1,683.78 | 52.15 | 96.82 | 1,537.61 | 15.5 | 688.66 | 0 |

계측 JAR은 기본 조합군 15e66250c3, 시간 분할 조합군 814009a8b7이다. 내부 차광 사전 입력은 불투명 블록 내부와 아래층 하늘광이 달라 모두 폐기했다. 분할 후보는 P99 개선을 확인하지 못해 제외했다. 별도 측정한 아래 32블록의 하늘광 해시는 기본 경로 자체도 새 월드에 따라 달라졌다. 채택 여부는 같은 좌표에서 바닐라 채우기와 대조해 추가로 확인했다.

<details>
<summary>혼합 복원 최적화를 결정한 중간 측정 기록</summary>

중간 빌드의 첫 전체 비교는 아래와 같다. 실행 시각과 계측 빌드가 다른 최종 비교와 직접 합산하지 않는다.

### 중간 빌드 조명·이력 조합별 요약

각 작업의 3회 중앙값을 사용했다. 완료·할당·GC·수신량은 12개 중앙값의 합이다. 평균 MSPT는 작업별 평균의 산술평균, P99는 작업별 P99의 중앙값이다. 최대 MSPT와 틱 간격은 작업별 최댓값의 중앙값 중 가장 큰 값이다. 우세 건수는 완료 시간과 P99가 각각 Paper + FAWE보다 작은 작업 수다. 시각 표의 회차별 합계와 작업별 중앙값의 합은 계산 순서가 달라 일치하지 않을 수 있다.

| 환경 | 완료 합 (초) | 평균 MSPT | P99 | 최대 MSPT | 최대 간격 (ms) | 할당 (MiB) | GC (ms) | 수신 (MiB) | 완료 우세 | P99 우세 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Vanilla DISK | 15.52 | 6.21 | 15.87 | 26.14 | 79.65 | 5,411.23 | 73 | 8.89 | 2 | 5 |
| Vanilla HYBRID | 15.48 | 6.25 | 14.5 | 29.34 | 99.11 | 5,161.65 | 51 | 8.89 | 2 | 5 |
| Vanilla MEMORY | 15.5 | 5.74 | 12.91 | 22.1 | 100.96 | 5,209.2 | 48 | 8.92 | 2 | 7 |
| Moonrise DISK | 8.05 | 3.22 | 6.29 | 8.61 | 94.11 | 600.51 | 0 | 10.17 | 3 | 12 |
| Moonrise HYBRID | 8 | 3.23 | 6.04 | 9.37 | 58.16 | 595.57 | 0 | 10.18 | 3 | 12 |
| Moonrise MEMORY | 7.85 | 3.09 | 6.07 | 8.2 | 81.04 | 589.57 | 50 | 10.17 | 4 | 12 |
| ScalableLux DISK | 26.21 | 19.51 | 47.87 | 63.43 | 102.83 | 2,131.92 | 0 | 8.75 | 0 | 0 |
| ScalableLux HYBRID | 30.65 | 18.64 | 46.64 | 67.52 | 99.76 | 2,310.81 | 0 | 8.76 | 0 | 0 |
| ScalableLux MEMORY | 23.42 | 17.42 | 44.12 | 58.64 | 94.94 | 1,739.68 | 0 | 8.75 | 0 | 0 |
| Paper + FAWE | 5.48 | 3.64 | 13.43 | 23.69 | 71.67 | 1,339.5 | 0 | 12.75 | — | — |


### 중간 측정 시각과 빌드

한국 시각으로 결과를 기록한 때다. 빌드 열은 실행한 계측 JAR의 SHA-256 앞 10자리다. 외부 비교군에는 플러그인 파일의 해시를 사용했다.

| 환경 | 빌드 | 1회 | 2회 | 3회 | 12건 완료 합 범위 (초) | 비정렬 채우기 P99 범위 (ms) |
|---|---|---:|---:|---:|---:|---:|
| Vanilla DISK | `d686979ec4` | 13:49:36 | 14:45:57 | 15:09:34 | 15.06~22.05 | 17.18~57.7 |
| Vanilla HYBRID | `d686979ec4` | 13:59:51 | 14:22:47 | 15:20:33 | 15.01~22.71 | 16.95~28.1 |
| Vanilla MEMORY | `d686979ec4` | 14:09:52 | 14:32:51 | 14:55:56 | 15.26~15.56 | 18.53~19.68 |
| Moonrise DISK | `d686979ec4` | 13:52:21 | 14:48:41 | 15:12:18 | 7.82~8.11 | 5.41~8.16 |
| Moonrise HYBRID | `d686979ec4` | 14:02:36 | 14:25:33 | 15:23:49 | 7.8~8.55 | 7.48~13.26 |
| Moonrise MEMORY | `d686979ec4` | 14:12:38 | 14:35:36 | 14:58:42 | 7.8~7.9 | 4.67~8.97 |
| ScalableLux DISK | `d686979ec4` | 13:56:47 | 14:52:52 | 15:16:46 | 20.29~29.39 | 59.39~82.15 |
| ScalableLux HYBRID | `d686979ec4` | 14:06:48 | 14:29:46 | 15:28:28 | 28.27~32.5 | 60.86~87.81 |
| ScalableLux MEMORY | `d686979ec4` | 14:16:46 | 14:39:56 | 15:03:12 | 23.77~27.02 | 57.49~76.57 |
| Paper + FAWE | `36a925a1d9` | 14:19:43 | 14:42:52 | 15:06:10 | 5.23~5.78 | 14.4~16.17 |


### 중간 빌드 교대 실행 · Vanilla DISK

기본 경로와 취소 최적화를 넣기 전 중간 빌드의 교대 실행이다. 이 표의 채택 경로는 중간 빌드의 채우기 구현을 가리킨다. 각 빌드는 여섯 번 실행했다. 처음 세 쌍은 기본·채택, 채택·기본, 기본·채택 순이다. 첫 번째 전체 비교의 세 번째 회차에서 지연이 커져 별도로 측정했다. 취소 결과의 편차를 확인하려고 나머지 세 쌍은 반대 순서로 실행했다. 전체 비교의 회차는 교체하지 않았다. 단위는 별도 표기가 없으면 ms다. 아래 표는 각 방법의 여섯 회차 중앙값이다.

| 비정렬 채우기 지표 | 전체 셀 검사 | 경계 검사·팔레트 복사·유휴 제출 | 채택 경로의 차이 |
|---|---:|---:|---:|
| 균일 부분 섹션 쓰기 | 133.65 | 73.67 | 44.9% 감소 |
| 상자 쓰기 | 149.96 | 84.99 | 43.3% 감소 |
| 하늘광 검사 등록 | 84.58 | 40.84 | 51.7% 감소 |
| 작업 큐 안정 | 365.92 | 257.76 | 29.6% 감소 |
| 조명 안정 | 3,213.49 | 2,651.23 | 17.5% 감소 |
| 완료 | 3,213.49 | 2,651.23 | 17.5% 감소 |
| 평균 MSPT | 9.45 | 9.49 | 0.4% 증가 |
| P99 MSPT | 44.09 | 30.89 | 29.9% 감소 |
| 최대 MSPT | 44.09 | 30.89 | 29.9% 감소 |
| 최대 틱 간격 | 102.16 | 79.29 | 22.4% 감소 |
| 할당량 (MiB) | 833.06 | 796.15 | 4.4% 감소 |
| 관측 최대 힙 (MiB) | 4,786 | 4,409.5 | 7.9% 감소 |
| 완료 힙 (MiB) | 1,074.5 | 1,054.5 | 1.9% 감소 |
| GC | 53 | 48 | 9.4% 감소 |
| 봇 수신 (KiB) | 1,175.22 | 1,172.9 | 0.2% 감소 |

| 실행 묶음 | 방법 | 채우기 완료 | 채우기 P99 | 취소 완료 | 취소 P99 | 취소 조명 안정 | 취소 복원 누적 |
|---|---|---:|---:|---:|---:|---:|---:|
| 1~3쌍 | 전체 셀 검사 | 3,110.16 | 57.91 | 2,221.53 | 12.83 | 2,221.53 | 173.67 |
| 1~3쌍 | 경계 검사·팔레트 복사·유휴 제출 | 2,717.91 | 30.87 | 2,582.37 | 18.8 | 2,582.37 | 186.99 |
| 4~6쌍 | 전체 셀 검사 | 3,259.86 | 30.26 | 2,234.97 | 18.71 | 2,234.97 | 167.08 |
| 4~6쌍 | 경계 검사·팔레트 복사·유휴 제출 | 2,584.56 | 30.91 | 2,349.69 | 19.71 | 2,349.69 | 176.63 |
| 전체 | 전체 셀 검사 | 3,213.49 | 44.09 | 2,228.25 | 15.9 | 2,228.25 | 170.38 |
| 전체 | 경계 검사·팔레트 복사·유휴 제출 | 2,651.23 | 30.89 | 2,466.03 | 19.26 | 2,466.03 | 178.18 |

| 시각 | 방법 | 조명 안정 | 완료 | 평균 MSPT | P99 | 최대 간격 | 할당 (MiB) | GC | 취소 완료 | 취소 P99 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 15:32:19 | 전체 셀 검사 | 3,485.99 | 3,485.99 | 8.92 | 29.68 | 104.49 | 872.62 | 55 | 1,893.94 | 12.83 |
| 15:36:10 | 경계 검사·팔레트 복사·유휴 제출 | 2,832.77 | 2,832.77 | 9.16 | 30.87 | 79.29 | 696.59 | 48 | 2,582.37 | 18.19 |
| 15:39:57 | 경계 검사·팔레트 복사·유휴 제출 | 2,717.91 | 2,717.91 | 10.18 | 35.58 | 96.1 | 792.15 | 51 | 2,722.4 | 50.14 |
| 15:43:44 | 전체 셀 검사 | 3,110.16 | 3,110.16 | 10.34 | 57.91 | 99.84 | 793.5 | 82 | 2,349.03 | 11.39 |
| 15:47:29 | 전체 셀 검사 | 3,077.77 | 3,077.77 | 10.07 | 77.41 | 105.5 | 968.93 | 51 | 2,221.53 | 17.53 |
| 15:51:07 | 경계 검사·팔레트 복사·유휴 제출 | 2,540.04 | 2,540.04 | 9.88 | 29.79 | 79.29 | 850.41 | 68 | 2,084.69 | 18.8 |
| 15:56:43 | 경계 검사·팔레트 복사·유휴 제출 | 2,999.4 | 2,999.4 | 9.29 | 30.91 | 79.77 | 800.15 | 46 | 2,349.69 | 19.71 |
| 16:00:29 | 전체 셀 검사 | 3,259.86 | 3,259.86 | 9.99 | 64.97 | 95.69 | 958.73 | 48 | 2,234.97 | 18.71 |
| 16:04:16 | 전체 셀 검사 | 3,167.11 | 3,167.11 | 6.99 | 26.73 | 70.52 | 726.36 | 48 | 2,162 | 14.27 |
| 16:07:59 | 경계 검사·팔레트 복사·유휴 제출 | 2,584.56 | 2,584.56 | 9.4 | 34.89 | 76.02 | 811.18 | 48 | 2,280.55 | 17.45 |
| 16:11:42 | 경계 검사·팔레트 복사·유휴 제출 | 2,470.11 | 2,470.11 | 9.57 | 23.81 | 66.92 | 735.65 | 0 | 2,648.75 | 55.03 |
| 16:15:30 | 전체 셀 검사 | 4,135.38 | 4,135.38 | 7.68 | 30.26 | 226.46 | 780.37 | 194 | 2,418.95 | 29.58 |

| 작업 | 전체 셀 검사 완료 | 채택 경로 완료 | 전체 셀 검사 조명 | 채택 경로 조명 | 전체 셀 검사 P99 | 채택 경로 P99 |
|---|---:|---:|---:|---:|---:|---:|
| 정렬 채우기 | 2,170.11 | 2,141.01 | 2,170.11 | 2,141.01 | 30.02 | 30.66 |
| 정렬 취소 | 532.11 | 502.78 | 532.11 | 502.78 | 15.81 | 13.86 |
| 이웃 마스크 채우기 | 2,396.78 | 2,455.06 | 2,396.78 | 2,455.06 | 27.61 | 29.87 |
| 이웃 마스크 취소 | 481.8 | 492.12 | 481.8 | 492.12 | 10.71 | 11.82 |
| 시야 안 채우기 | 2,025.99 | 2,096.44 | 2,025.99 | 2,096.44 | 30.19 | 29.87 |
| 시야 안 취소 | 627.76 | 641.5 | 444.69 | 447.79 | 14.82 | 15 |
| 혼합 채우기 | 3,340.8 | 3,113.52 | 3,340.8 | 3,113.52 | 37.96 | 38.5 |
| 혼합 취소 | 884.72 | 863.23 | 884.72 | 863.23 | 12.92 | 11.36 |
| 비정렬 채우기 | 3,213.49 | 2,651.23 | 3,213.49 | 2,651.23 | 44.09 | 30.89 |
| 비정렬 취소 | 2,228.25 | 2,466.03 | 2,228.25 | 2,466.03 | 15.9 | 19.26 |
| 대형 채우기 | 4,743.34 | 4,625.18 | 4,743.34 | 4,625.18 | 30.99 | 31.98 |
| 대형 취소 | 1,136.97 | 1,113.51 | 1,136.97 | 1,061.9 | 28.82 | 25.66 |

</details>

### 전체 조합의 작업별 지표

V는 Vanilla, M은 Moonrise, S는 ScalableLux다. 이력 모드는 D가 DISK, H가 HYBRID, M이 MEMORY다. 마지막 열은 Paper + FAWE다. 값이 없거나 해당 단계가 계측되지 않은 칸은 —로 표시했다.

<details>
<summary>정렬 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 1.91 | 1.71 | 1.69 | 13.76 | 15.34 | 14.61 | 2.35 | 2.95 | 0.39 | 10.18 |
| 표본 일치 (ms) | 118.94 | 120.29 | 84.19 | 99.46 | 68.02 | 81.73 | 156.34 | 115.65 | 141.04 | 32.11 |
| 완료 (ms) | 2,143.71 | 2,397.35 | 2,420.08 | 297.67 | 267.07 | 280.39 | 1,744.72 | 1,387.55 | 10,619.25 | 402.42 |
| 작업 큐 안정 (ms) | 118.94 | 120.29 | 84.19 | 99.46 | 68.02 | 81.73 | 156.34 | 115.65 | 141.04 | 291.47 |
| 조명 안정 (ms) | 2,143.71 | 2,397.35 | 2,420.08 | 297.67 | 267.07 | 280.39 | 1,744.72 | 1,387.55 | 10,619.25 | 402.42 |
| 전송 큐 안정 (ms) | 118.94 | 120.29 | 84.19 | 99.46 | 68.02 | 81.73 | 156.34 | 115.65 | 141.04 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 2,594.31 | 2,848.66 | 2,872.78 | 747.7 | 717.88 | 730.61 | 2,197.6 | 1,835.83 | 11,075.97 | 830.28 |
| 평균 MSPT (ms) | 9.55 | 10.38 | 10.97 | 3.39 | 3.18 | 3.13 | 20.48 | 22.23 | 9.85 | 4.84 |
| P99 MSPT (ms) | 26.23 | 30.45 | 32.84 | 7.06 | 7.59 | 6.69 | 68.32 | 61.51 | 62.75 | 18.19 |
| 최대 MSPT (ms) | 26.23 | 30.45 | 32.84 | 7.06 | 7.59 | 6.69 | 70.82 | 61.51 | 68.55 | 18.19 |
| 평균 틱 간격 (ms) | 50.01 | 49.99 | 49.96 | 49.92 | 49.87 | 49.94 | 50.04 | 49.94 | 50.02 | 49.91 |
| 최대 틱 간격 (ms) | 71.23 | 68.63 | 72.31 | 54.01 | 55.79 | 52.14 | 114.55 | 99.87 | 107.86 | 66.1 |
| 표본까지 최대 MSPT (ms) | 22.53 | 27.74 | 25.63 | 3.86 | 4.27 | 4.26 | 68.76 | 61.51 | 68.55 | 5.21 |
| 표본까지 최대 간격 (ms) | 64.04 | 68.63 | 67.31 | 50.69 | 48.36 | 50.23 | 114.55 | 99.87 | 107.86 | 32.11 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 3,246.12 | 3,358.08 | 3,402.41 | 1,053.03 | 1,220.01 | 1,158.32 | 2,396.42 | 1,580.2 | 9,972.3 | 1,340.79 |
| 프로세스 관측 (ms) | 2,778.83 | 3,035.76 | 3,038.9 | 755.5 | 755.21 | 758.9 | 2,355.36 | 2,040.57 | 11,097.54 | 1,005.61 |
| 사용자 CPU (ms) | 2,968.75 | 3,203.12 | 3,390.62 | 437.5 | 328.12 | 328.12 | 1,781.25 | 1,359.38 | 3,656.25 | 1,125 |
| 커널 CPU (ms) | 343.75 | 296.88 | 265.62 | 93.75 | 15.62 | 62.5 | 140.62 | 62.5 | 390.62 | 250 |
| 표본까지 틱 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 1 |
| 관측 틱 | 52 | 57 | 58 | 15 | 15 | 15 | 44 | 37 | 222 | 17 |
| 총 할당 (MiB) | 651.34 | 684.6 | 664.14 | 17.01 | 17.48 | 15.94 | 196.44 | 177.67 | 398.82 | 80.52 |
| 시작 힙 (MiB) | 1,905 | 2,131 | 1,741 | 3,240 | 5,077 | 2,822 | 3,648 | 3,034 | 3,301 | 1,341 |
| 관측 최대 힙 (MiB) | 2,768 | 2,925 | 2,491 | 3,256 | 5,093 | 2,836 | 3,844 | 3,212 | 3,701 | 1,433 |
| 완료 힙 (MiB) | 2,768 | 2,925 | 2,491 | 3,256 | 5,093 | 2,836 | 3,844 | 3,212 | 3,701 | 1,433 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 137.6 | 119.41 | 129.13 | 70.27 | 45.53 | 49.41 | 74.46 | 78.84 | 37.03 | 163.47 |
| 시작 RSS (MiB) | 6,062.22 | 6,052.54 | 6,047.77 | 5,959.93 | 5,927.28 | 6,052.6 | 5,868.24 | 5,844.65 | 5,946.26 | 6,367.2 |
| 관측 최대 RSS (MiB) | 6,494.57 | 6,509.44 | 6,402.1 | 5,962.51 | 5,934.25 | 6,052.81 | 5,871.85 | 5,850.95 | 5,949.59 | 6,367.78 |
| 종료 RSS (MiB) | 6,494.57 | 6,509.44 | 6,402.1 | 5,960.14 | 5,934.25 | 6,052.81 | 5,871.16 | 5,850.95 | 5,946.82 | 6,367.75 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 0 | 140 | 0 | 0 | 0 | 0 | 16 |
| 프로세스 쓰기 (B) | 3,402,339 | 3,495,681 | 3,733,161 | 2,860 | 280 | 0 | 2,532,290 | 2,275,547 | 5,150,312 | 30,076 |
| 읽기 횟수 | 0 | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 2 |
| 쓰기 횟수 | 411 | 420 | 448 | 2 | 1 | 0 | 306 | 276 | 628 | 21 |
| 봇 수신 (B) | 2,328 | 2,823 | 3,536 | 2,674 | 2,432 | 2,845 | 356 | 1,331 | 1,410 | 1,503 |
| 압축 해제 (B) | 17,366 | 20,476 | 18,411 | 10,275 | 10,202 | 14,295 | 312 | 1,149 | 1,190 | 19,738 |
| 전체 패킷 | 61 | 64 | 148 | 73 | 71 | 83 | 22 | 91 | 110 | 18 |
| 월드 패킷 | 38 | 40 | 35 | 9 | 15 | 12 | 1 | 1 | 15 | 15 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 패킷 | 19 | 20 | 19 | 3 | 5 | 3 | 0 | 0 | 5 | 7 |
| 블록 패킷 | 11 | 12 | 10 | 4 | 9 | 7 | 1 | 1 | 10 | 3 |
| 조명 패킷 | 6 | 7 | 6 | 2 | 2 | 3 | 0 | 0 | 0 | 4 |
| 상자 쓰기 (누적 ms) | 15.89 | 17 | 16.42 | 6.34 | 6.99 | 7.62 | 8.09 | 6.06 | 8.32 | — |
| 하늘광 제출 (누적 ms) | 3.74 | 3.67 | 3.35 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.04 | 0.03 | 0.02 | 0.12 | 0.11 | 0.19 | 0.19 | 0.13 | 0.2 | — |
| 높이맵 재구성 (누적 ms) | 0.03 | 0.08 | 0.04 | 0.02 | 0.02 | 0.05 | 0.03 | 0.02 | 0.03 | — |
| 이력 직렬화 (누적 ms) | 4.59 | — | — | 6.47 | — | — | 5.43 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 0.93 | 0.91 | 0.83 | 0.62 | 0.58 | 0.83 | 0.83 | 0.41 | 0.65 | — |
| 틱 전송 처리 (누적 ms) | 0.57 | 0.5 | 0.69 | 0.52 | 0.61 | 0.8 | 0.46 | 0.41 | 1.26 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.29 | 0.31 | 0.49 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 528.83 | 497.46 | 538.44 | — |

</details>

<details>
<summary>정렬 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 7.18 | 9 | 7.37 | 14.87 | 14.6 | 12.77 | 2.44 | 2.74 | 1.8 | 6.33 |
| 표본 일치 (ms) | 180.93 | 104.05 | 157.9 | 75.42 | 77.09 | 76.24 | 126.59 | 142.85 | 177.42 | 384.26 |
| 완료 (ms) | 570.11 | 455.05 | 556.01 | 275.53 | 280.56 | 320.77 | 1,679.59 | 1,493.73 | 2,277.42 | 647.03 |
| 작업 큐 안정 (ms) | 180.93 | 104.05 | 157.9 | 75.42 | 77.09 | 76.24 | 126.59 | 142.85 | 177.42 | 384.26 |
| 조명 안정 (ms) | 570.11 | 455.05 | 556.01 | 275.53 | 280.56 | 320.77 | 1,679.59 | 1,493.73 | 2,277.42 | 647.03 |
| 전송 큐 안정 (ms) | 180.93 | 104.05 | 157.9 | 75.42 | 77.09 | 76.24 | 126.59 | 142.85 | 177.42 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,010.73 | 901.48 | 1,006.66 | 724.05 | 727.15 | 766.68 | 2,126.85 | 1,942.68 | 2,727.05 | 1,082.76 |
| 평균 MSPT (ms) | 7.38 | 6.31 | 7.01 | 2.5 | 3.36 | 2.91 | 24.03 | 17.05 | 20.11 | 4.54 |
| P99 MSPT (ms) | 15.63 | 9.65 | 12.97 | 3.89 | 6.73 | 6.44 | 65.09 | 57.88 | 61.55 | 16.08 |
| 최대 MSPT (ms) | 15.63 | 9.65 | 12.97 | 3.89 | 6.73 | 6.44 | 65.09 | 62.87 | 61.55 | 16.08 |
| 평균 틱 간격 (ms) | 50.01 | 50.06 | 50.06 | 49.87 | 49.95 | 49.98 | 50.02 | 49.96 | 49.86 | 50.08 |
| 최대 틱 간격 (ms) | 63.26 | 53.9 | 61.15 | 52.32 | 53.87 | 53.47 | 101.73 | 91.55 | 98.04 | 65.88 |
| 표본까지 최대 MSPT (ms) | 15.63 | 9.65 | 10.2 | 3.89 | 3.35 | 4.05 | 17.94 | 48.71 | 50.52 | 6.27 |
| 표본까지 최대 간격 (ms) | 54.81 | 53.9 | 60.98 | 49.7 | 49.43 | 51.08 | 57.93 | 91.55 | 87.69 | 58.85 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,476.43 | 1,407.78 | 1,443.34 | 1,075.74 | 1,128.09 | 1,318.21 | 751.72 | 2,293.14 | 3,042.16 | 1,584.71 |
| 프로세스 관측 (ms) | 1,013.01 | 1,005.57 | 1,013.34 | 755.47 | 754.06 | 1,005.1 | 2,330.62 | 2,035.55 | 2,789.09 | 1,257.65 |
| 사용자 CPU (ms) | 1,562.5 | 1,218.75 | 1,406.25 | 718.75 | 671.88 | 968.75 | 2,125 | 1,953.12 | 2,453.12 | 1,828.12 |
| 커널 CPU (ms) | 109.38 | 140.62 | 125 | 93.75 | 109.38 | 156.25 | 171.88 | 125 | 187.5 | 359.38 |
| 표본까지 틱 | 4 | 2 | 3 | 2 | 2 | 2 | 2 | 2 | 3 | 8 |
| 관측 틱 | 21 | 18 | 20 | 15 | 15 | 16 | 43 | 39 | 55 | 22 |
| 총 할당 (MiB) | 43.51 | 40.71 | 40.63 | 12.33 | 13.16 | 12.84 | 105.93 | 106.2 | 123.48 | 73.18 |
| 시작 힙 (MiB) | 2,803 | 2,971 | 2,522 | 3,266 | 5,103 | 2,848 | 3,878 | 3,276 | 3,727 | 1,465 |
| 관측 최대 힙 (MiB) | 2,857 | 3,031 | 2,573 | 3,278 | 5,117 | 2,860 | 3,984 | 3,566 | 3,854 | 1,539 |
| 완료 힙 (MiB) | 2,857 | 3,031 | 2,573 | 3,278 | 5,117 | 2,860 | 3,984 | 3,566 | 3,854 | 1,539 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 141.08 | 139.85 | 151.1 | 107.55 | 101.41 | 111.93 | 98.55 | 79.83 | 94.35 | 185.12 |
| 시작 RSS (MiB) | 6,495.18 | 6,509.42 | 6,402.16 | 5,960.31 | 5,937.96 | 6,052.88 | 5,871.23 | 5,853.97 | 5,946.89 | 6,367.76 |
| 관측 최대 RSS (MiB) | 6,520.57 | 6,533.14 | 6,425.25 | 5,963.99 | 5,943.91 | 6,058.37 | 5,877.64 | 5,874.04 | 5,962.12 | 6,372.39 |
| 종료 RSS (MiB) | 6,519.08 | 6,529.14 | 6,418.22 | 5,960.59 | 5,939.77 | 6,053.71 | 5,872.73 | 5,871.75 | 5,958.96 | 6,368.21 |
| 프로세스 읽기 (B) | 3,001 | 140 | 0 | 2,860 | 0 | 0 | 2,860 | 0 | 0 | 4,838 |
| 프로세스 쓰기 (B) | 73,513 | 32,773 | 31,623 | 0 | 0 | 0 | 851,829 | 990,423 | 1,069,182 | 50,384 |
| 읽기 횟수 | 2 | 1 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 10 | 5 | 5 | 0 | 0 | 0 | 100 | 118 | 126 | 30 |
| 봇 수신 (B) | 2,229 | 1,807 | 1,902 | 2,332 | 2,203 | 2,849 | 457 | 1,345 | 553 | 1,565 |
| 압축 해제 (B) | 15,189 | 12,987 | 8,866 | 7,921 | 8,193 | 14,351 | 409 | 1,173 | 485 | 21,275 |
| 전체 패킷 | 38 | 36 | 75 | 72 | 71 | 87 | 24 | 86 | 34 | 22 |
| 월드 패킷 | 17 | 19 | 15 | 9 | 9 | 11 | 2 | 1 | 2 | 17 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 패킷 | 8 | 6 | 7 | 3 | 3 | 4 | 0 | 0 | 0 | 8 |
| 블록 패킷 | 3 | 5 | 4 | 5 | 5 | 4 | 2 | 1 | 2 | 4 |
| 조명 패킷 | 6 | 6 | 4 | 1 | 1 | 3 | 0 | 0 | 0 | 5 |
| 하늘광 제출 (누적 ms) | 3.61 | 3.19 | 3.2 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.05 | 0.04 | 0.04 | 0.29 | 0.22 | 0.25 | 0.38 | 0.42 | 0.38 | — |
| 높이맵 재구성 (누적 ms) | 77.06 | 46.08 | 45.03 | 29.43 | 29.52 | 33.9 | 27.82 | 28.7 | 30.45 | — |
| 복원 (누적 ms) | 96.33 | 62.86 | 63.48 | 35.31 | 36.03 | 39.98 | 39.93 | 41.52 | 44.28 | — |
| 이력 역직렬화 (누적 ms) | 1.51 | — | — | 1.24 | — | — | 1.75 | — | — | — |
| 틱 전송 처리 (누적 ms) | 0.71 | 0.28 | 0.46 | 0.4 | 0.48 | 0.52 | 0.54 | 0.43 | 0.61 | — |
| 청크 쓰기 대기 (누적 ms) | 78,977.88 | 37,146.91 | 61,797.48 | 24,357.22 | 23,333.6 | 22,782.03 | 22,831.07 | 23,493.99 | 41,047.33 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.32 | 0.36 | 0.43 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 721.05 | 711.34 | 682.25 | — |

</details>

<details>
<summary>이웃 마스크 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 1.79 | 1.72 | 1.61 | 11.54 | 11.33 | 9.53 | 3.38 | 3.92 | 2.96 | 8.57 |
| 표본 일치 (ms) | 200.41 | 217.14 | 202.29 | 155.13 | 165.21 | 179.68 | 237.95 | 207.06 | 235.54 | 215.4 |
| 완료 (ms) | 2,285.04 | 2,388.14 | 2,548.11 | 354.88 | 361.45 | 429.6 | 1,212.24 | 1,045.88 | 1,382.48 | 477.69 |
| 작업 큐 안정 (ms) | 200.41 | 217.14 | 202.29 | 155.13 | 165.21 | 179.68 | 237.95 | 207.06 | 235.54 | 366.82 |
| 조명 안정 (ms) | 2,285.04 | 2,388.14 | 2,548.11 | 354.88 | 361.45 | 429.6 | 1,212.24 | 1,045.88 | 1,382.48 | 477.69 |
| 전송 큐 안정 (ms) | 200.41 | 217.14 | 202.29 | 155.13 | 165.21 | 179.68 | 237.95 | 207.06 | 235.54 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 2,734.59 | 2,837.38 | 2,995.02 | 805.73 | 811.72 | 878.71 | 1,662.88 | 1,440.67 | 1,834.46 | 914.14 |
| 평균 MSPT (ms) | 9.4 | 9.7 | 10.36 | 2.39 | 2.77 | 3.57 | 25.84 | 20.9 | 22.71 | 4.7 |
| P99 MSPT (ms) | 26.44 | 26.11 | 29.76 | 3.74 | 8.21 | 5.5 | 81.27 | 62.98 | 60.09 | 16.2 |
| 최대 MSPT (ms) | 26.44 | 26.11 | 29.76 | 3.74 | 8.21 | 5.5 | 81.27 | 62.98 | 64.87 | 16.2 |
| 평균 틱 간격 (ms) | 50.01 | 49.97 | 50.07 | 50.01 | 49.81 | 50.13 | 50.05 | 50.02 | 50 | 50.09 |
| 최대 틱 간격 (ms) | 80.5 | 72.01 | 72.01 | 52.5 | 51.71 | 53.33 | 98.66 | 94.66 | 110 | 68.07 |
| 표본까지 최대 MSPT (ms) | 12.3 | 9.16 | 10.51 | 3.39 | 3.28 | 5.19 | 53.17 | 50.77 | 56.56 | 6.81 |
| 표본까지 최대 간격 (ms) | 60.04 | 54.19 | 59.07 | 50.57 | 50.11 | 51.41 | 96.58 | 93.5 | 110 | 57.48 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 3,153.93 | 3,489.51 | 3,443.07 | 1,305.42 | 1,363.2 | 1,278.79 | 1,252.67 | 2,105.02 | 7,493.83 | 1,367.62 |
| 프로세스 관측 (ms) | 2,773.97 | 3,019.02 | 3,034.48 | 1,006.42 | 1,005.79 | 1,006.76 | 1,797.63 | 1,557.03 | 1,839.52 | 1,006.45 |
| 사용자 CPU (ms) | 4,765.62 | 5,250 | 5,437.5 | 1,468.75 | 1,015.62 | 1,406.25 | 3,812.5 | 3,312.5 | 3,390.62 | 2,109.38 |
| 커널 CPU (ms) | 515.62 | 531.25 | 500 | 203.12 | 109.38 | 218.75 | 359.38 | 343.75 | 343.75 | 406.25 |
| 표본까지 틱 | 4 | 5 | 4 | 4 | 4 | 4 | 4 | 4 | 4 | 5 |
| 관측 틱 | 55 | 57 | 60 | 17 | 17 | 18 | 34 | 29 | 37 | 19 |
| 총 할당 (MiB) | 658.87 | 660.04 | 660.4 | 26.5 | 23.87 | 28.74 | 185.58 | 172.78 | 145.85 | 111.82 |
| 시작 힙 (MiB) | 2,922 | 3,079 | 2,619 | 3,290 | 5,129 | 2,874 | 4,022 | 3,592 | 3,885 | 1,587 |
| 관측 최대 힙 (MiB) | 3,657 | 3,827 | 3,361 | 3,316 | 5,165 | 2,902 | 4,214 | 3,800 | 4,026 | 1,773 |
| 완료 힙 (MiB) | 3,657 | 3,827 | 3,361 | 3,316 | 5,165 | 2,902 | 4,214 | 3,800 | 4,026 | 1,773 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 179.12 | 193.48 | 189.55 | 195.62 | 148.89 | 163.59 | 235.67 | 183.86 | 144.83 | 257.66 |
| 시작 RSS (MiB) | 6,519.23 | 6,529.2 | 6,419.82 | 5,960.57 | 5,939.81 | 6,053.7 | 5,873.81 | 5,871.75 | 5,960.21 | 6,296.56 |
| 관측 최대 RSS (MiB) | 7,031.03 | 6,973.14 | 6,887.23 | 5,969.59 | 5,979.04 | 6,073.2 | 5,916.9 | 5,907.15 | 5,997.34 | 6,324.48 |
| 종료 RSS (MiB) | 7,018.99 | 6,973.14 | 6,872.34 | 5,969.59 | 5,979.04 | 6,073.2 | 5,911.73 | 5,894.3 | 5,986.45 | 6,324.17 |
| 프로세스 읽기 (B) | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 8,252 |
| 프로세스 쓰기 (B) | 3,527,485 | 3,539,668 | 3,585,087 | 2,862 | 0 | 0 | 2,276,843 | 2,238,774 | 1,353,077 | 30,085 |
| 읽기 횟수 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 14 |
| 쓰기 횟수 | 424 | 420 | 426 | 2 | 0 | 0 | 280 | 274 | 173 | 21 |
| 봇 수신 (B) | 1,905 | 1,732 | 3,042 | 2,784 | 2,448 | 3,087 | 397 | 1,141 | 462 | 1,458 |
| 압축 해제 (B) | 11,129 | 10,181 | 11,054 | 20,151 | 16,022 | 20,492 | 353 | 987 | 418 | 21,173 |
| 전체 패킷 | 57 | 57 | 160 | 79 | 79 | 78 | 22 | 77 | 23 | 17 |
| 월드 패킷 | 29 | 30 | 27 | 17 | 16 | 15 | 1 | 1 | 0 | 12 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 패킷 | 10 | 10 | 9 | 9 | 9 | 8 | 0 | 0 | 0 | 4 |
| 블록 패킷 | 17 | 16 | 14 | 3 | 3 | 3 | 1 | 1 | 0 | 3 |
| 조명 패킷 | 5 | 3 | 4 | 4 | 3 | 5 | 0 | 0 | 0 | 5 |
| 상자 쓰기 (누적 ms) | 12.26 | 13.42 | 13.51 | 4.36 | 6.2 | 8.16 | 9.26 | 7.85 | 8.32 | — |
| 하늘광 제출 (누적 ms) | 3.3 | 3.5 | 3.26 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.02 | 0.02 | 0.02 | 0.1 | 0.09 | 0.17 | 0.18 | 0.19 | 0.15 | — |
| 높이맵 재구성 (누적 ms) | 0.03 | 0.03 | 0.03 | 0.02 | 0.03 | 0.03 | 0.03 | 0.02 | 0.02 | — |
| 패턴 평가·제출 (누적 ms) | 111.29 | 132.6 | 113.28 | 64.02 | 87.76 | 119.31 | 108.83 | 106.28 | 115.58 | — |
| 이력 직렬화 (누적 ms) | 5.15 | — | — | 4.62 | — | — | 5.56 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 0.89 | 1.19 | 0.98 | 0.53 | 0.8 | 0.96 | 0.9 | 0.83 | 0.75 | — |
| 틱 전송 처리 (누적 ms) | 0.53 | 0.53 | 0.54 | 0.36 | 0.29 | 0.42 | 0.35 | 0.3 | 0.46 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.31 | 0.3 | 0.36 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 570.2 | 548.09 | 560.57 | — |

</details>

<details>
<summary>이웃 마스크 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 8.77 | 8.84 | 10.3 | 17.21 | 15.22 | 14.27 | 4.15 | 3.11 | 2.35 | 10.98 |
| 표본 일치 (ms) | 122.63 | 112.53 | 107.36 | 53.68 | 71.54 | 80.05 | 128.71 | 115.77 | 137.05 | 362.2 |
| 완료 (ms) | 466.81 | 463.32 | 397.55 | 237.99 | 269.18 | 287.02 | 987.39 | 1,318.82 | 1,743.58 | 373.02 |
| 작업 큐 안정 (ms) | 122.63 | 112.53 | 107.36 | 53.68 | 71.54 | 80.05 | 128.71 | 115.77 | 137.05 | 362.2 |
| 조명 안정 (ms) | 466.81 | 463.32 | 397.55 | 237.99 | 269.18 | 287.02 | 987.39 | 1,318.82 | 1,743.58 | 373.02 |
| 전송 큐 안정 (ms) | 122.63 | 112.53 | 107.36 | 53.68 | 71.54 | 80.05 | 128.71 | 115.77 | 137.05 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 917.5 | 912.77 | 848.53 | 688.45 | 719.58 | 737.06 | 1,391.81 | 1,768.06 | 2,192.72 | 817.79 |
| 평균 MSPT (ms) | 6.25 | 6.05 | 5.97 | 2.82 | 2.82 | 3.7 | 22.89 | 23.85 | 21.79 | 3.85 |
| P99 MSPT (ms) | 11.44 | 9.78 | 11.29 | 4.78 | 5.11 | 8 | 50.18 | 57.72 | 62.92 | 14.69 |
| 최대 MSPT (ms) | 11.44 | 9.78 | 11.29 | 4.78 | 5.11 | 8 | 50.18 | 57.72 | 62.92 | 14.69 |
| 평균 틱 간격 (ms) | 49.98 | 49.91 | 50.27 | 50.02 | 50.06 | 50.03 | 49.99 | 49.95 | 49.96 | 49.97 |
| 최대 틱 간격 (ms) | 61.57 | 54.07 | 61.1 | 53.09 | 54.03 | 55.38 | 87.05 | 90.43 | 92.55 | 62.8 |
| 표본까지 최대 MSPT (ms) | 11.01 | 9.59 | 9.12 | 3.55 | 4.72 | 3.92 | 46.18 | 44.11 | 52.32 | 3.99 |
| 표본까지 최대 간격 (ms) | 54.6 | 54.07 | 59.15 | 49.78 | 53.14 | 49.54 | 87.05 | 90.43 | 92.55 | 60.98 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,337.67 | 1,385.99 | 1,390.4 | 1,155.64 | 1,121.66 | 1,190.71 | 984.99 | 468.3 | 1,984.9 | 1,461.81 |
| 프로세스 관측 (ms) | 1,005.97 | 1,006.52 | 1,011.48 | 755.87 | 753.88 | 754.49 | 1,535.8 | 2,009.88 | 2,371.21 | 1,006.14 |
| 사용자 CPU (ms) | 796.88 | 687.5 | 593.75 | 593.75 | 609.38 | 703.12 | 890.62 | 984.38 | 1,218.75 | 1,250 |
| 커널 CPU (ms) | 15.62 | 46.88 | 46.88 | 31.25 | 78.12 | 125 | 93.75 | 31.25 | 93.75 | 296.88 |
| 표본까지 틱 | 3 | 3 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 8 |
| 관측 틱 | 19 | 19 | 17 | 14 | 15 | 15 | 28 | 36 | 44 | 17 |
| 총 할당 (MiB) | 37.8 | 40.44 | 37.75 | 12.35 | 12.49 | 12.95 | 58.98 | 64.08 | 114.53 | 71.11 |
| 시작 힙 (MiB) | 3,685 | 3,867 | 3,389 | 3,328 | 5,179 | 2,912 | 4,252 | 3,824 | 4,047 | 1,805 |
| 관측 최대 힙 (MiB) | 3,741 | 3,925 | 3,441 | 3,338 | 5,191 | 2,924 | 4,310 | 3,892 | 4,163 | 1,881 |
| 완료 힙 (MiB) | 3,741 | 3,925 | 3,441 | 3,338 | 5,191 | 2,924 | 4,310 | 3,892 | 4,163 | 1,881 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 80.76 | 73.07 | 63.34 | 84.64 | 91.2 | 105.62 | 64.1 | 48.22 | 72.93 | 147.53 |
| 시작 RSS (MiB) | 7,019.92 | 6,973.21 | 6,873.57 | 5,961.52 | 5,984.68 | 6,035.75 | 5,906.47 | 5,894.26 | 5,983.93 | 6,324.46 |
| 관측 최대 RSS (MiB) | 7,034.11 | 6,987.36 | 6,889.62 | 5,964.9 | 5,989.53 | 6,048.62 | 5,911.54 | 5,894.39 | 5,984.14 | 6,332.84 |
| 종료 RSS (MiB) | 7,034.11 | 6,987.36 | 6,889.62 | 5,961.65 | 5,984.94 | 6,048.62 | 5,906.78 | 5,894.39 | 5,982.44 | 6,329.73 |
| 프로세스 읽기 (B) | 2,861 | 0 | 0 | 2,862 | 0 | 0 | 2,861 | 0 | 0 | 4,847 |
| 프로세스 쓰기 (B) | 35,056 | 42,045 | 13,478 | 0 | 0 | 0 | 45,333 | 62,666 | 982,761 | 50,384 |
| 읽기 횟수 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 4 | 6 | 2 | 0 | 0 | 0 | 4 | 8 | 116 | 30 |
| 봇 수신 (B) | 1,123 | 729 | 1,483 | 2,625 | 2,485 | 3,005 | 381 | 1,239 | 536 | 722 |
| 압축 해제 (B) | 5,112 | 2,562 | 5,107 | 16,162 | 16,542 | 18,482 | 347 | 1,083 | 472 | 8,723 |
| 전체 패킷 | 32 | 26 | 69 | 68 | 66 | 79 | 17 | 78 | 32 | 15 |
| 월드 패킷 | 10 | 11 | 10 | 13 | 12 | 13 | 2 | 2 | 2 | 12 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 패킷 | 6 | 8 | 6 | 6 | 5 | 7 | 1 | 0 | 0 | 4 |
| 블록 패킷 | 2 | 2 | 2 | 3 | 3 | 2 | 1 | 2 | 1 | 7 |
| 조명 패킷 | 2 | 1 | 2 | 3 | 3 | 4 | 0 | 0 | 0 | 2 |
| 하늘광 제출 (누적 ms) | 3.53 | 3.93 | 3.45 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.03 | 0.03 | 0.03 | 0.05 | 0.06 | 0.06 | 0.1 | 0.09 | 0.11 | — |
| 높이맵 재구성 (누적 ms) | 49.54 | 45.74 | 44.3 | 12.11 | 27.07 | 28.65 | 29.34 | 28.73 | 33.16 | — |
| 복원 (누적 ms) | 65.62 | 60.12 | 59.14 | 16.99 | 32.35 | 33.09 | 39.53 | 38.75 | 44.41 | — |
| 이력 역직렬화 (누적 ms) | 1.93 | — | — | 1.36 | — | — | 1.19 | — | — | — |
| 틱 전송 처리 (누적 ms) | 0.4 | 0.26 | 0.42 | 0.26 | 0.31 | 0.45 | 0.28 | 0.3 | 0.53 | — |
| 청크 쓰기 대기 (누적 ms) | 38,967.82 | 37,728.52 | 35,820.85 | 9,009.74 | 17,691.92 | 18,590.23 | 21,470.77 | 20,200.5 | 28,302.62 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.29 | 0.3 | 0.29 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 615.8 | 676.98 | 651.8 | — |

</details>

<details>
<summary>시야 안 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 1.96 | 2.11 | 2.18 | 6.53 | 6.37 | 6.04 | 2.84 | 3.91 | 2.09 | 11.05 |
| 표본 일치 (ms) | 106.85 | 111.05 | 109.96 | 83.05 | 93.66 | 80.81 | 138.13 | 125.19 | 126.84 | 83.43 |
| 완료 (ms) | 2,087.89 | 1,944.26 | 1,878.63 | 627.59 | 643.51 | 678.46 | 1,444.44 | 1,046.9 | 1,964.24 | 370.53 |
| 작업 큐 안정 (ms) | 106.85 | 111.05 | 109.96 | 83.05 | 93.66 | 80.81 | 138.13 | 125.19 | 126.84 | 304.57 |
| 조명 안정 (ms) | 2,087.89 | 1,944.26 | 1,878.63 | 280.18 | 279.36 | 331.63 | 1,444.44 | 1,046.9 | 1,964.24 | 370.53 |
| 전송 큐 안정 (ms) | 685.49 | 690.75 | 685.45 | 627.59 | 643.51 | 678.46 | 708.1 | 709.01 | 711.65 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 345.83 | 350.6 | 346.83 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 2,540 | 2,396.01 | 2,345.76 | 1,077.26 | 1,093.79 | 1,125.98 | 1,890.4 | 1,442.98 | 2,413.49 | 804.26 |
| 평균 MSPT (ms) | 8.83 | 8.59 | 9.12 | 3.2 | 3.26 | 3.19 | 23.17 | 21.21 | 18.26 | 4.5 |
| P99 MSPT (ms) | 29.61 | 31.1 | 26.74 | 7.6 | 6.38 | 6.69 | 67.98 | 61.87 | 64.15 | 14.87 |
| 최대 MSPT (ms) | 29.61 | 31.1 | 26.74 | 7.6 | 6.38 | 6.69 | 67.98 | 61.87 | 64.15 | 14.87 |
| 평균 틱 간격 (ms) | 50 | 50 | 50.18 | 50.03 | 50.01 | 49.96 | 50.03 | 50.06 | 50.01 | 50.1 |
| 최대 틱 간격 (ms) | 68.64 | 69.9 | 70.39 | 56.24 | 52.73 | 54.7 | 107.35 | 94.05 | 107.93 | 72.29 |
| 표본까지 최대 MSPT (ms) | 24.08 | 24.8 | 26.17 | 6.33 | 4.19 | 3.07 | 63.35 | 47.11 | 61.62 | 6.57 |
| 표본까지 최대 간격 (ms) | 68.64 | 69.9 | 70.39 | 56.24 | 51.14 | 50.38 | 107.35 | 92.93 | 104.34 | 72.29 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 59 |
| 마지막 월드 패킷 (ms) | 3,037.41 | 2,823.28 | 2,786.84 | 1,728.84 | 1,547.84 | 1,704.14 | 1,983.26 | 2,042.21 | 2,966.04 | 1,254.95 |
| 프로세스 관측 (ms) | 2,768.42 | 2,518.54 | 2,519.79 | 1,257.4 | 1,257.19 | 1,257.28 | 2,048.09 | 1,552.37 | 2,553.23 | 1,005.82 |
| 사용자 CPU (ms) | 3,125 | 2,937.5 | 3,000 | 796.88 | 812.5 | 1,171.88 | 1,875 | 1,421.88 | 1,437.5 | 1,906.25 |
| 커널 CPU (ms) | 281.25 | 281.25 | 250 | 109.38 | 93.75 | 156.25 | 125 | 125 | 218.75 | 234.38 |
| 표본까지 틱 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| 관측 틱 | 51 | 48 | 47 | 22 | 22 | 23 | 38 | 29 | 49 | 17 |
| 총 할당 (MiB) | 626.47 | 632.37 | 631.42 | 37.89 | 37.33 | 37.12 | 178.62 | 182.3 | 189.47 | 87.01 |
| 시작 힙 (MiB) | 2,174 | 2,468 | 2,050 | 3,201 | 2,662 | 2,297 | 3,823 | 3,446 | 3,657 | 5,431 |
| 관측 최대 힙 (MiB) | 2,896 | 3,184 | 2,765 | 3,241 | 2,705 | 2,337 | 4,004 | 3,636 | 3,853 | 5,450 |
| 완료 힙 (MiB) | 2,896 | 3,184 | 2,765 | 2,192 | 2,705 | 2,337 | 3,937 | 3,636 | 3,853 | 914 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 |
| CPU 사용률 (%) | 129.64 | 128.09 | 130.22 | 69.61 | 70.84 | 103.15 | 75.53 | 80.51 | 65.48 | 213.69 |
| 시작 RSS (MiB) | 6,991.04 | 7,008.43 | 6,951.54 | 6,000.43 | 6,024.01 | 6,029.95 | 5,916.69 | 5,914.39 | 6,011.45 | 6,347.39 |
| 관측 최대 RSS (MiB) | 7,097.15 | 7,095.05 | 7,044.6 | 6,006.36 | 6,032.69 | 6,048.43 | 5,918.98 | 5,914.53 | 6,011.57 | 6,381.16 |
| 종료 RSS (MiB) | 7,097.11 | 7,095.05 | 7,044.6 | 6,005.68 | 6,030.71 | 6,048.43 | 5,918.98 | 5,914.53 | 6,011.57 | 6,381.16 |
| 프로세스 읽기 (B) | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 16 |
| 프로세스 쓰기 (B) | 2,965,530 | 2,990,133 | 2,989,644 | 2,863 | 0 | 0 | 2,124,463 | 2,286,003 | 2,198,534 | 31,579 |
| 읽기 횟수 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| 쓰기 횟수 | 360 | 360 | 362 | 2 | 0 | 0 | 274 | 278 | 268 | 35 |
| 봇 수신 (B) | 709,943 | 706,941 | 708,097 | 778,512 | 778,541 | 778,455 | 680,470 | 678,586 | 680,464 | 1,109,154 |
| 압축 해제 (B) | 7,179,344 | 7,168,387 | 7,159,666 | 7,989,848 | 7,992,635 | 7,990,321 | 4,665,634 | 4,644,731 | 4,665,371 | 11,132,996 |
| 전체 패킷 | 320 | 306 | 260 | 476 | 469 | 440 | 303 | 262 | 345 | 347 |
| 월드 패킷 | 116 | 118 | 116 | 261 | 257 | 255 | 110 | 108 | 118 | 301 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 패킷 | 5 | 4 | 4 | 7 | 4 | 5 | 2 | 2 | 6 | 4 |
| 블록 패킷 | 11 | 14 | 12 | 10 | 8 | 7 | 8 | 6 | 9 | 9 |
| 조명 패킷 | 0 | 0 | 0 | 144 | 144 | 144 | 0 | 0 | 0 | 144 |
| 상자 쓰기 (누적 ms) | 10.14 | 7.8 | 9.92 | 4.47 | 3.51 | 5.51 | 4.98 | 5.09 | 5.36 | — |
| 하늘광 제출 (누적 ms) | 2.97 | 2.48 | 2.91 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.01 | 0.01 | 0.01 | 0.03 | 0.02 | 0.04 | 0.04 | 0.03 | 0.04 | — |
| 높이맵 재구성 (누적 ms) | 0.03 | 0.02 | 0.02 | 0.01 | 0.01 | 0.02 | 0.02 | 0.01 | 0.02 | — |
| 이력 직렬화 (누적 ms) | 7.11 | — | — | 5.86 | — | — | 4.6 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 0.81 | 0.58 | 0.8 | 0.6 | 0.4 | 0.47 | 0.49 | 0.43 | 0.67 | — |
| 틱 전송 처리 (누적 ms) | 20.02 | 16.05 | 17.91 | 12.6 | 12.2 | 13.11 | 14.19 | 13.22 | 15.06 | — |
| 청크 전송 처리 (누적 ms) | 13.58 | 12.05 | 11.77 | 7.98 | 7.63 | 8.54 | 9.88 | 9.24 | 11.28 | — |
| 패킷 생성 (누적 ms) | 12.15 | 11.32 | 10.83 | 7.3 | 6.93 | 7.91 | 9.05 | 8.54 | 10.57 | — |
| 전송 요청 (누적 ms) | 0.65 | 0.48 | 0.49 | 0.44 | 0.43 | 0.42 | 0.44 | 0.35 | 0.38 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.33 | 0.36 | 0.35 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 550.42 | 500.36 | 512.13 | — |

</details>

<details>
<summary>시야 안 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 6.39 | 6.46 | 6.46 | 6.6 | 6.88 | 6.68 | 2.95 | 2.64 | 2.86 | 6.31 |
| 표본 일치 (ms) | 130.02 | 115.93 | 134.48 | 72.38 | 52.48 | 49.98 | 93.02 | 144.6 | 120.23 | 387.09 |
| 완료 (ms) | 641.31 | 634.45 | 634.14 | 620.77 | 595.59 | 613.24 | 1,390.77 | 1,549.31 | 1,432.22 | 648.97 |
| 작업 큐 안정 (ms) | 130.02 | 115.93 | 134.48 | 72.38 | 52.48 | 49.98 | 93.02 | 144.6 | 120.23 | 387.09 |
| 조명 안정 (ms) | 436.14 | 435.8 | 427 | 273.05 | 245.44 | 294.96 | 1,390.77 | 1,549.31 | 1,432.22 | 648.97 |
| 전송 큐 안정 (ms) | 641.31 | 634.45 | 634.14 | 620.77 | 595.59 | 613.24 | 675.95 | 692.87 | 677.81 | — |
| 조명 안정 이후 (ms) | 201.79 | 198.65 | 201.23 | 348.45 | 350.15 | 341.87 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,079.19 | 1,085.04 | 1,080.73 | 1,070.74 | 1,044.71 | 1,064.41 | 1,840.85 | 1,999.88 | 1,889.29 | 1,087.37 |
| 평균 MSPT (ms) | 6.23 | 6.69 | 6.93 | 3.02 | 3.09 | 3.62 | 22.78 | 17.62 | 23.98 | 3.95 |
| P99 MSPT (ms) | 12.04 | 14.75 | 14.73 | 7.71 | 7.12 | 7.44 | 57.41 | 53.37 | 58.67 | 16.95 |
| 최대 MSPT (ms) | 12.04 | 14.75 | 14.73 | 7.71 | 7.12 | 7.44 | 57.41 | 53.37 | 58.67 | 16.95 |
| 평균 틱 간격 (ms) | 49.75 | 49.91 | 49.98 | 49.98 | 50.04 | 49.99 | 49.91 | 49.89 | 50.01 | 50.2 |
| 최대 틱 간격 (ms) | 63.79 | 60.76 | 63.33 | 56.25 | 54.16 | 54.01 | 96.84 | 95.88 | 100.11 | 72.6 |
| 표본까지 최대 MSPT (ms) | 9.7 | 9.77 | 8.91 | 2.44 | 2.25 | 2.84 | 5.99 | 41.91 | 43.81 | 5.01 |
| 표본까지 최대 간격 (ms) | 50.91 | 51.87 | 52.42 | 51.17 | 48.05 | 49.98 | 51.9 | 84.43 | 88.95 | 61.67 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,623.63 | 1,663.31 | 1,475.12 | 1,690.18 | 1,145.44 | 1,401.97 | 2,291.53 | 2,368.63 | 2,331.33 | 1,442.93 |
| 프로세스 관측 (ms) | 1,257.17 | 1,257.06 | 1,257.79 | 1,257.1 | 1,258.1 | 1,258.23 | 1,878.19 | 2,063.02 | 1,889.73 | 1,257.69 |
| 사용자 CPU (ms) | 937.5 | 1,015.62 | 984.38 | 921.88 | 921.88 | 1,078.12 | 1,265.62 | 1,203.12 | 1,218.75 | 1,281.25 |
| 커널 CPU (ms) | 78.12 | 109.38 | 46.88 | 125 | 93.75 | 93.75 | 78.12 | 46.88 | 46.88 | 250 |
| 표본까지 틱 | 3 | 3 | 3 | 2 | 2 | 1 | 2 | 2 | 2 | 8 |
| 관측 틱 | 22 | 22 | 22 | 22 | 21 | 22 | 37 | 40 | 38 | 22 |
| 총 할당 (MiB) | 55.93 | 68.28 | 66.84 | 33.78 | 33.68 | 35.17 | 74.57 | 79.19 | 76.52 | 78.44 |
| 시작 힙 (MiB) | 2,950 | 3,218 | 2,799 | 2,201 | 2,714 | 2,347 | 3,979 | 3,668 | 3,877 | 945 |
| 관측 최대 힙 (MiB) | 3,016 | 3,298 | 2,884 | 2,235 | 2,745 | 2,381 | 4,051 | 3,746 | 3,953 | 1,030 |
| 완료 힙 (MiB) | 3,016 | 3,298 | 2,884 | 2,235 | 924 | 2,381 | 4,051 | 3,746 | 3,953 | 1,030 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 77.06 | 91.98 | 84.52 | 80.8 | 80.48 | 91.9 | 73.21 | 46.67 | 68.63 | 126.78 |
| 시작 RSS (MiB) | 7,093.07 | 7,095.05 | 7,044.6 | 6,007.81 | 6,032.41 | 6,048.56 | 5,923.41 | 5,914.53 | 6,011.57 | 6,381.75 |
| 관측 최대 RSS (MiB) | 7,098.43 | 7,095.18 | 7,044.66 | 6,017.43 | 6,035.89 | 6,059.58 | 5,924.52 | 5,914.65 | 6,011.72 | 6,383.03 |
| 종료 RSS (MiB) | 7,095.34 | 7,095.18 | 7,044.66 | 6,013.05 | 6,035.84 | 6,054.89 | 5,924.52 | 5,914.65 | 6,011.66 | 6,383.03 |
| 프로세스 읽기 (B) | 2,862 | 0 | 0 | 2,862 | 0 | 0 | 2,859 | 0 | 0 | 4,806 |
| 프로세스 쓰기 (B) | 206,572 | 387,918 | 339,920 | 0 | 0 | 0 | 98,182 | 229,699 | 133,683 | 50,384 |
| 읽기 횟수 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 24 | 44 | 38 | 0 | 0 | 0 | 10 | 26 | 14 | 30 |
| 봇 수신 (B) | 702,082 | 705,533 | 699,171 | 868,943 | 867,877 | 867,248 | 695,487 | 703,406 | 696,799 | 1,166,403 |
| 압축 해제 (B) | 4,855,966 | 4,845,385 | 4,837,081 | 7,818,524 | 7,820,118 | 7,818,346 | 4,505,463 | 4,572,554 | 4,523,901 | 9,919,276 |
| 전체 패킷 | 243 | 228 | 260 | 510 | 459 | 430 | 278 | 226 | 262 | 333 |
| 월드 패킷 | 106 | 109 | 106 | 255 | 254 | 257 | 109 | 109 | 110 | 298 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 패킷 | 2 | 1 | 4 | 6 | 4 | 3 | 5 | 3 | 2 | 3 |
| 블록 패킷 | 6 | 8 | 2 | 5 | 7 | 8 | 5 | 6 | 8 | 7 |
| 조명 패킷 | 0 | 0 | 0 | 144 | 144 | 144 | 0 | 0 | 0 | 144 |
| 하늘광 제출 (누적 ms) | 2.52 | 3.35 | 2.53 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.03 | 0.02 | 0.03 | 0.05 | 0.05 | 0.06 | 0.09 | 0.06 | 0.08 | — |
| 높이맵 재구성 (누적 ms) | 50.76 | 46.71 | 46.89 | 11.38 | 12.43 | 15.59 | 32.78 | 28.43 | 28.66 | — |
| 복원 (누적 ms) | 67.51 | 61.88 | 60.71 | 16.62 | 17.39 | 22.98 | 44.11 | 37.61 | 39.14 | — |
| 이력 역직렬화 (누적 ms) | 1.28 | — | — | 1.14 | — | — | 1.14 | — | — | — |
| 틱 전송 처리 (누적 ms) | 14.42 | 12.19 | 12.86 | 10.01 | 10.12 | 10.98 | 12.64 | 11.56 | 13.37 | — |
| 청크 전송 처리 (누적 ms) | 11.17 | 10.07 | 10.52 | 7.01 | 7.02 | 7.7 | 10.09 | 9.16 | 10.88 | — |
| 패킷 생성 (누적 ms) | 10.56 | 9.52 | 9.71 | 6.32 | 6.54 | 7.01 | 9.48 | 8.52 | 10.17 | — |
| 전송 요청 (누적 ms) | 0.41 | 0.39 | 0.43 | 0.51 | 0.33 | 0.5 | 0.38 | 0.44 | 0.46 | — |
| 청크 쓰기 대기 (누적 ms) | 49,042.63 | 39,854.46 | 40,817.7 | 10,374.89 | 10,905.48 | 11,602.69 | 34,072.35 | 23,448.76 | 25,032.51 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.26 | 0.28 | 0.34 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 642.24 | 636.85 | 668.61 | — |

</details>

<details>
<summary>혼합 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 1.25 | 1.3 | 1.34 | 4.36 | 4.36 | 3.17 | 2.11 | 1.33 | 1.52 | 7.16 |
| 표본 일치 (ms) | 1,117.23 | 1,047.53 | 1,061.08 | 764.3 | 728.71 | 1,043.03 | 1,129.97 | 1,061.15 | 1,099.6 | 168.65 |
| 완료 (ms) | 3,267.92 | 3,148.31 | 3,053.28 | 938.67 | 940.1 | 1,292.44 | 1,937.3 | 3,084.39 | 2,700.44 | 572.18 |
| 작업 큐 안정 (ms) | 1,117.23 | 1,047.53 | 1,061.08 | 764.3 | 728.71 | 1,043.03 | 1,129.97 | 1,061.15 | 1,099.6 | 572.18 |
| 조명 안정 (ms) | 3,267.92 | 3,148.31 | 3,053.28 | 938.67 | 892.59 | 1,292.44 | 1,937.3 | 3,084.39 | 2,700.44 | 478.58 |
| 전송 큐 안정 (ms) | 1,325.89 | 1,326.33 | 1,307.22 | 938.67 | 940.1 | 1,292.44 | 1,359.8 | 1,293.58 | 1,346.61 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 0 | 49.52 | 0 | 0 | 0 | 0 | 93.6 |
| 안정 확인 종료 (ms) | 3,716.14 | 3,590.75 | 3,485.85 | 1,388.81 | 1,390.16 | 1,743.95 | 2,370.01 | 3,535.53 | 3,149.22 | 1,013.16 |
| 평균 MSPT (ms) | 9.36 | 9.17 | 9.01 | 2.81 | 2.78 | 3.78 | 17.57 | 14.02 | 16.48 | 4.46 |
| P99 MSPT (ms) | 40.47 | 37.78 | 36.64 | 6.52 | 6.75 | 8.71 | 57.25 | 55.91 | 54.45 | 21.04 |
| 최대 MSPT (ms) | 40.47 | 37.78 | 36.64 | 6.52 | 6.75 | 8.71 | 57.25 | 55.91 | 54.45 | 21.04 |
| 평균 틱 간격 (ms) | 50.09 | 50 | 50.09 | 49.94 | 49.98 | 49.96 | 50.03 | 50.01 | 49.95 | 49.88 |
| 최대 틱 간격 (ms) | 113.16 | 80.33 | 75.8 | 78.99 | 54.65 | 55 | 159.7 | 91.12 | 105 | 68.81 |
| 표본까지 최대 MSPT (ms) | 15.87 | 11.58 | 13.83 | 6.52 | 6.75 | 7.69 | 49.65 | 52.33 | 54.45 | 9.73 |
| 표본까지 최대 간격 (ms) | 113.16 | 54.19 | 58.92 | 78.99 | 53.13 | 53.2 | 159.7 | 91.05 | 97.25 | 56.41 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 4,317.23 | 4,040.02 | 3,909.46 | 1,832.61 | 1,841.84 | 2,063.52 | 2,650.52 | 4,190.17 | 3,466.62 | 1,387.84 |
| 프로세스 관측 (ms) | 3,870.09 | 3,793.56 | 3,556.41 | 1,514.53 | 1,520.04 | 1,765.73 | 2,460.35 | 3,779.81 | 3,388.09 | 1,260.42 |
| 사용자 CPU (ms) | 11,562.5 | 10,031.25 | 10,609.38 | 3,875 | 4,203.12 | 5,343.75 | 7,453.12 | 7,203.12 | 8,031.25 | 2,656.25 |
| 커널 CPU (ms) | 546.88 | 734.38 | 734.38 | 296.88 | 296.88 | 296.88 | 562.5 | 484.38 | 609.38 | 375 |
| 표본까지 틱 | 21 | 21 | 22 | 15 | 15 | 21 | 21 | 21 | 21 | 4 |
| 관측 틱 | 75 | 72 | 70 | 28 | 28 | 35 | 48 | 71 | 63 | 21 |
| 총 할당 (MiB) | 730.34 | 729.43 | 724.23 | 146.07 | 146.36 | 148.44 | 186.9 | 285.23 | 268.13 | 157.19 |
| 시작 힙 (MiB) | 3,052 | 3,333 | 2,918 | 2,243 | 936 | 2,393 | 4,172 | 3,772 | 3,989 | 1,066 |
| 관측 최대 힙 (MiB) | 3,871 | 4,188 | 3,736 | 2,391 | 1,083 | 2,545 | 4,353 | 4,074 | 4,265 | 1,222 |
| 완료 힙 (MiB) | 3,871 | 4,188 | 3,736 | 2,391 | 1,083 | 2,545 | 4,353 | 4,074 | 4,265 | 1,222 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 317.34 | 289.93 | 315.01 | 277.99 | 300.16 | 318.53 | 296.99 | 209.09 | 253 | 239.76 |
| 시작 RSS (MiB) | 7,096.06 | 7,095.25 | 7,044.69 | 6,013.05 | 6,035.82 | 6,055.68 | 5,924.68 | 5,914.71 | 6,011.66 | 6,384.32 |
| 관측 최대 RSS (MiB) | 7,253.85 | 7,206.86 | 7,159.25 | 6,074.14 | 6,120.15 | 6,118.3 | 5,995.14 | 5,963.88 | 6,035.78 | 6,389.91 |
| 종료 RSS (MiB) | 7,253.85 | 7,206.86 | 7,157.96 | 6,074.14 | 6,120.11 | 6,115.88 | 5,995.11 | 5,963.88 | 6,035.78 | 6,389.91 |
| 프로세스 읽기 (B) | 17,381 | 17,381 | 17,381 | 19,475 | 19,475 | 19,475 | 35,511 | 35,511 | 35,511 | 29,944 |
| 프로세스 쓰기 (B) | 4,649,107 | 3,644,975 | 3,643,149 | 930,272 | 0 | 0 | 1,533,136 | 2,929,490 | 2,497,857 | 4,631,460 |
| 읽기 횟수 | 18 | 18 | 18 | 22 | 22 | 22 | 38 | 38 | 38 | 21 |
| 쓰기 횟수 | 382 | 362 | 360 | 16 | 0 | 0 | 82 | 278 | 270 | 29 |
| 봇 수신 (B) | 1,415,262 | 1,413,270 | 1,416,195 | 1,520,306 | 1,518,412 | 1,525,922 | 1,409,448 | 1,409,610 | 1,410,007 | 1,820,635 |
| 압축 해제 (B) | 7,328,545 | 7,438,230 | 7,420,535 | 10,425,220 | 10,411,802 | 10,500,681 | 6,869,845 | 6,860,990 | 6,864,036 | 13,184,101 |
| 전체 패킷 | 447 | 356 | 629 | 515 | 499 | 497 | 377 | 354 | 422 | 323 |
| 월드 패킷 | 118 | 124 | 123 | 259 | 262 | 255 | 110 | 121 | 119 | 291 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 패킷 | 4 | 9 | 6 | 3 | 4 | 4 | 2 | 8 | 3 | 0 |
| 블록 패킷 | 13 | 14 | 15 | 12 | 14 | 7 | 8 | 14 | 14 | 3 |
| 조명 패킷 | 0 | 0 | 0 | 144 | 144 | 144 | 0 | 0 | 0 | 144 |
| 하늘광 제출 (누적 ms) | 3.23 | 2.4 | 2.47 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.16 | 0.15 | 0.13 | 0.34 | 0.28 | 0.41 | 0.6 | 0.41 | 0.5 | — |
| 좌표 배치 쓰기 (누적 ms) | 224.05 | 258.67 | 267.58 | 164.75 | 151.78 | 189.15 | 300.79 | 231.24 | 238.35 | — |
| 혼합 섹션 준비 (누적 ms) | 330.6 | 339.81 | 313.96 | 253.11 | 233.73 | 288.28 | 345.23 | 314.12 | 387.24 | — |
| 높이맵 재구성 (누적 ms) | 48.12 | 46.81 | 44.54 | 23.48 | 22.91 | 37.01 | 44.58 | 42.92 | 41.2 | — |
| 패턴 평가·제출 (누적 ms) | 976.52 | 1,000.25 | 978.7 | 660.5 | 649.8 | 974.12 | 971.08 | 952.4 | 964.46 | — |
| 이력 직렬화 (누적 ms) | 97.97 | — | — | 67.8 | — | — | 93.91 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 72.31 | 66.09 | 65.55 | 43.24 | 41.74 | 67.88 | 70.48 | 61.26 | 73.93 | — |
| 틱 전송 처리 (누적 ms) | 17.64 | 18.7 | 17.49 | 11.51 | 12.35 | 17.48 | 16.34 | 16.75 | 17.2 | — |
| 청크 전송 처리 (누적 ms) | 14.33 | 15.23 | 14.51 | 9.03 | 9.42 | 13.98 | 13.48 | 13.87 | 14.13 | — |
| 패킷 생성 (누적 ms) | 13.34 | 13.87 | 13.6 | 8.47 | 8.82 | 12.93 | 12.66 | 12.89 | 13.01 | — |
| 전송 요청 (누적 ms) | 0.59 | 0.84 | 0.86 | 0.4 | 0.46 | 0.82 | 0.56 | 0.59 | 0.84 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.27 | 0.25 | 0.44 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 536.31 | 546.83 | 568.13 | — |

</details>

<details>
<summary>혼합 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 | 4,096,000 |
| 처리량 (백만 블록/s) | 4.64 | 6.45 | 6.08 | 6.11 | 6.83 | 6.58 | 2.51 | 2.2 | 1.52 | 6.08 |
| 표본 일치 (ms) | 535.17 | 239.91 | 326.11 | 192.46 | 99.14 | 157.31 | 322.35 | 206.77 | 194.71 | 413.62 |
| 완료 (ms) | 882.8 | 634.66 | 674.15 | 670.65 | 600.05 | 622.04 | 1,631.18 | 1,861.22 | 2,698.13 | 674.13 |
| 작업 큐 안정 (ms) | 535.17 | 239.91 | 326.11 | 192.46 | 99.14 | 157.31 | 322.35 | 206.77 | 194.71 | 413.62 |
| 조명 안정 (ms) | 882.8 | 585.2 | 662.61 | 391.58 | 249.7 | 363.85 | 1,631.18 | 1,861.22 | 2,698.13 | 674.13 |
| 전송 큐 안정 (ms) | 761.41 | 634.66 | 666.95 | 670.65 | 600.05 | 622.04 | 698.53 | 689.19 | 679.36 | — |
| 조명 안정 이후 (ms) | 0 | 49.45 | 0 | 253.4 | 349.47 | 250.88 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,342.71 | 1,084.32 | 1,123.19 | 1,120.01 | 1,050.91 | 1,072.63 | 2,090.87 | 2,312.11 | 3,144.53 | 1,111.99 |
| 평균 MSPT (ms) | 6.13 | 5.57 | 5.81 | 2.88 | 2.85 | 3.52 | 21.02 | 13.97 | 15.71 | 3.76 |
| P99 MSPT (ms) | 15.61 | 10.97 | 11.94 | 6.86 | 4.92 | 9.46 | 59.94 | 39.17 | 58.37 | 13.72 |
| 최대 MSPT (ms) | 15.61 | 10.97 | 11.94 | 6.86 | 4.92 | 9.46 | 59.94 | 39.17 | 58.37 | 13.72 |
| 평균 틱 간격 (ms) | 50.05 | 49.87 | 50.51 | 50.02 | 49.99 | 50.02 | 50.03 | 50.03 | 49.98 | 49.94 |
| 최대 틱 간격 (ms) | 64.74 | 56.5 | 64.6 | 54.42 | 53.53 | 58.3 | 93.76 | 85.63 | 94.61 | 74.43 |
| 표본까지 최대 MSPT (ms) | 15.61 | 10.97 | 11.94 | 3.51 | 3.42 | 2.98 | 51.08 | 35.5 | 14.78 | 4.97 |
| 표본까지 최대 간격 (ms) | 64.74 | 56.5 | 64.6 | 52.47 | 50.44 | 50.65 | 93.76 | 83.24 | 60.25 | 60.34 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,824.24 | 1,693.07 | 1,526.69 | 1,721.54 | 1,699.35 | 1,623.06 | 2,318.79 | 2,861.12 | 3,591.28 | 1,362.82 |
| 프로세스 관측 (ms) | 1,520.07 | 1,256.75 | 1,265.48 | 1,257.42 | 1,256.87 | 1,258.61 | 2,107.96 | 2,515.41 | 3,357.28 | 1,256.09 |
| 사용자 CPU (ms) | 1,796.88 | 1,250 | 1,421.88 | 1,046.88 | 562.5 | 1,578.12 | 1,843.75 | 1,109.38 | 1,453.12 | 1,687.5 |
| 커널 CPU (ms) | 109.38 | 109.38 | 109.38 | 109.38 | 46.88 | 156.25 | 140.62 | 46.88 | 93.75 | 265.62 |
| 표본까지 틱 | 11 | 5 | 7 | 4 | 2 | 4 | 6 | 4 | 4 | 9 |
| 관측 틱 | 27 | 22 | 23 | 23 | 21 | 22 | 42 | 47 | 63 | 23 |
| 총 할당 (MiB) | 72.77 | 62.03 | 62.01 | 45.62 | 40.69 | 42.08 | 88 | 85.7 | 101 | 79.12 |
| 시작 힙 (MiB) | 3,925 | 4,230 | 3,793 | 2,399 | 1,094 | 2,553 | 4,393 | 4,108 | 4,296 | 1,248 |
| 관측 최대 힙 (MiB) | 4,017 | 4,321 | 3,869 | 2,445 | 1,137 | 2,597 | 4,481 | 4,186 | 4,399 | 1,326 |
| 완료 힙 (MiB) | 4,017 | 4,321 | 3,869 | 2,447 | 1,137 | 2,597 | 4,481 | 4,186 | 4,399 | 1,326 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 140.82 | 104.48 | 121 | 93.2 | 48.48 | 139.04 | 93.71 | 38.51 | 45.71 | 155.49 |
| 시작 RSS (MiB) | 7,254.24 | 7,185.16 | 7,147.75 | 6,073.01 | 6,121.77 | 6,106.15 | 6,019.59 | 5,916.87 | 6,060.11 | 6,421.6 |
| 관측 최대 RSS (MiB) | 7,262.71 | 7,193.41 | 7,163.18 | 6,078.03 | 6,129.34 | 6,106.37 | 6,024.82 | 5,916.93 | 6,060.17 | 6,421.7 |
| 종료 RSS (MiB) | 7,262.71 | 7,193.41 | 7,163.18 | 6,073.18 | 6,125.04 | 6,106.37 | 6,004.99 | 5,916.93 | 6,016.41 | 6,421.7 |
| 프로세스 읽기 (B) | 930,157 | 0 | 0 | 930,272 | 0 | 0 | 930,364 | 0 | 0 | 4,608,020 |
| 프로세스 쓰기 (B) | 68,993 | 139,711 | 116,548 | 0 | 0 | 0 | 94,106 | 137,149 | 350,101 | 50,384 |
| 읽기 횟수 | 15 | 0 | 0 | 15 | 0 | 0 | 15 | 0 | 0 | 14 |
| 쓰기 횟수 | 8 | 17 | 14 | 0 | 0 | 0 | 10 | 16 | 38 | 30 |
| 봇 수신 (B) | 695,573 | 695,993 | 691,694 | 867,523 | 868,231 | 866,550 | 694,558 | 694,841 | 694,059 | 1,166,662 |
| 압축 해제 (B) | 6,132,119 | 4,846,557 | 5,008,934 | 7,817,525 | 7,820,517 | 7,824,644 | 4,478,467 | 4,475,984 | 4,474,928 | 9,922,082 |
| 전체 패킷 | 250 | 222 | 236 | 464 | 465 | 417 | 352 | 301 | 419 | 340 |
| 월드 패킷 | 109 | 111 | 104 | 253 | 255 | 254 | 111 | 110 | 118 | 295 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 패킷 | 4 | 3 | 0 | 3 | 2 | 3 | 4 | 2 | 6 | 1 |
| 블록 패킷 | 5 | 8 | 4 | 5 | 9 | 7 | 8 | 8 | 12 | 6 |
| 조명 패킷 | 0 | 0 | 0 | 144 | 144 | 144 | 0 | 0 | 0 | 144 |
| 하늘광 제출 (누적 ms) | 2.85 | 2.25 | 3.32 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.06 | 0.05 | 0.05 | 0.09 | 0.06 | 0.1 | 0.15 | 0.08 | 0.12 | — |
| 높이맵 재구성 (누적 ms) | 46.34 | 43.28 | 50.18 | 12.1 | 11.9 | 19.71 | 30.56 | 20.98 | 30.08 | — |
| 복원 (누적 ms) | 351.41 | 152.59 | 189.2 | 101.2 | 51.94 | 78.59 | 170.74 | 82.29 | 115.16 | — |
| 이력 역직렬화 (누적 ms) | 21.63 | — | — | 16.53 | — | — | 20.35 | — | — | — |
| 틱 전송 처리 (누적 ms) | 13.65 | 11.85 | 12.68 | 9.06 | 10.81 | 12.67 | 10.59 | 9.7 | 12.33 | — |
| 청크 전송 처리 (누적 ms) | 11.92 | 9.89 | 10.38 | 6.55 | 7.69 | 9.94 | 8.77 | 7.36 | 10.35 | — |
| 패킷 생성 (누적 ms) | 11.25 | 9.44 | 9.85 | 6.14 | 7.27 | 9.58 | 8.26 | 6.86 | 9.85 | — |
| 전송 요청 (누적 ms) | 0.44 | 0.32 | 0.42 | 0.31 | 0.31 | 0.25 | 0.36 | 0.32 | 0.34 | — |
| 청크 쓰기 대기 (누적 ms) | 220,821.02 | 96,988.54 | 153,908.96 | 62,977.08 | 25,325.5 | 53,883.22 | 101,953.62 | 51,593.45 | 68,447.87 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.31 | 0.33 | 0.36 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 663.72 | 464.18 | 659.29 | — |

</details>

<details>
<summary>비정렬 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 |
| 처리량 (백만 블록/s) | 1.61 | 1.43 | 1.64 | 4.38 | 4.26 | 4.28 | 2.12 | 2.02 | 2.08 | 7.09 |
| 표본 일치 (ms) | 258.66 | 263.03 | 212.39 | 162.82 | 191.3 | 211.9 | 341.05 | 324.18 | 302.94 | 83.88 |
| 완료 (ms) | 2,484.21 | 2,806.04 | 2,437.17 | 913.12 | 939.52 | 934.19 | 1,888.93 | 1,981.1 | 1,918.75 | 564.13 |
| 작업 큐 안정 (ms) | 258.66 | 263.03 | 212.39 | 162.82 | 191.3 | 211.9 | 341.05 | 324.18 | 302.94 | 287.37 |
| 조명 안정 (ms) | 2,484.21 | 2,806.04 | 2,437.17 | 501.33 | 490.21 | 611.39 | 1,888.93 | 1,981.1 | 1,918.75 | 564.13 |
| 전송 큐 안정 (ms) | 945.81 | 974.74 | 938.13 | 913.12 | 939.52 | 934.19 | 1,032.35 | 964.98 | 943.83 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 448.56 | 449.31 | 298.02 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 2,946.33 | 3,255.79 | 2,889.19 | 1,363.24 | 1,390.39 | 1,384.1 | 2,338.9 | 2,431.19 | 2,370.68 | 989.78 |
| 평균 MSPT (ms) | 10.2 | 10.11 | 9.58 | 3.21 | 3.39 | 3.57 | 31.16 | 27.98 | 31.2 | 4.48 |
| P99 MSPT (ms) | 55 | 30.33 | 25.2 | 7.05 | 9.15 | 9.81 | 73.3 | 76.91 | 79.9 | 24.35 |
| 최대 MSPT (ms) | 55 | 30.33 | 25.2 | 7.05 | 9.15 | 9.81 | 73.3 | 76.91 | 79.9 | 24.35 |
| 평균 틱 간격 (ms) | 49.82 | 49.98 | 50 | 50.02 | 50.04 | 50.05 | 49.99 | 50.07 | 50.2 | 49.75 |
| 최대 틱 간격 (ms) | 96.2 | 79.36 | 86.78 | 83.71 | 55.6 | 55.59 | 94.96 | 92.09 | 99.27 | 81.51 |
| 표본까지 최대 MSPT (ms) | 27.68 | 24.24 | 24.1 | 3.44 | 4.58 | 4.1 | 66.14 | 61.98 | 69.52 | 5.13 |
| 표본까지 최대 간격 (ms) | 66.79 | 66.72 | 60.13 | 51.12 | 51.8 | 52.84 | 88.01 | 87.31 | 98.57 | 49.19 |
| GC (ms) | 46 | 56 | 73 | 57 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 2,837.98 | 3,657.23 | 3,205.26 | 1,708.25 | 1,990.82 | 1,834.43 | 2,947.54 | 2,634.42 | 2,818.74 | 1,191.22 |
| 프로세스 관측 (ms) | 3,044.48 | 3,314.35 | 3,031.21 | 1,512.11 | 1,509.28 | 1,510.68 | 2,444.76 | 2,444.04 | 2,587.85 | 1,005.09 |
| 사용자 CPU (ms) | 5,984.38 | 6,750 | 5,703.12 | 2,593.75 | 1,406.25 | 1,375 | 2,750 | 2,687.5 | 2,859.38 | 1,812.5 |
| 커널 CPU (ms) | 578.12 | 531.25 | 578.12 | 171.88 | 125 | 187.5 | 156.25 | 187.5 | 218.75 | 359.38 |
| 표본까지 틱 | 5 | 5 | 4 | 4 | 4 | 5 | 6 | 6 | 5 | 2 |
| 관측 틱 | 59 | 66 | 58 | 28 | 28 | 28 | 47 | 49 | 48 | 20 |
| 총 할당 (MiB) | 752.44 | 833.23 | 795.43 | 69.26 | 68.57 | 70.8 | 211.31 | 197.25 | 186.2 | 141.6 |
| 시작 힙 (MiB) | 4,130 | 4,359 | 3,905 | 2,457 | 1,146 | 673 | 4,618 | 4,312 | 4,537 | 1,372 |
| 관측 최대 힙 (MiB) | 4,710 | 4,886 | 4,065 | 2,469 | 1,214 | 745 | 4,813 | 4,516 | 4,725 | 1,516 |
| 완료 힙 (MiB) | 844 | 1,027 | 1,298 | 631 | 902 | 745 | 4,813 | 3,882 | 4,725 | 1,516 |
| GC 횟수 | 1 | 1 | 3 | 3 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 209.16 | 221.55 | 206.78 | 182.67 | 102.49 | 103.49 | 111.85 | 116.35 | 131.02 | 214.53 |
| 시작 RSS (MiB) | 7,196.74 | 7,193.55 | 7,136.67 | 6,064.73 | 6,075.55 | 6,109.13 | 6,005.12 | 5,916.87 | 6,016.43 | 6,421.77 |
| 관측 최대 RSS (MiB) | 7,367.58 | 7,325.87 | 7,209.41 | 6,074.38 | 6,089.76 | 6,109.22 | 6,010.52 | 5,968.84 | 6,020.12 | 6,425.71 |
| 종료 RSS (MiB) | 7,366.7 | 7,325.87 | 7,209.41 | 6,074.32 | 6,089.7 | 6,109.13 | 6,001.31 | 5,918.03 | 6,016.63 | 6,422.15 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 1,018 | 140 | 0 | 0 | 0 | 0 | 16 |
| 프로세스 쓰기 (B) | 4,327,125 | 4,457,948 | 4,422,511 | 58,128 | 0 | 0 | 1,671,460 | 1,605,294 | 1,504,677 | 31,010 |
| 읽기 횟수 | 0 | 0 | 0 | 2 | 1 | 0 | 0 | 0 | 0 | 2 |
| 쓰기 횟수 | 541 | 560 | 572 | 39 | 0 | 0 | 194 | 196 | 182 | 21 |
| 봇 수신 (B) | 1,206,140 | 1,202,606 | 1,204,860 | 1,340,307 | 1,342,069 | 1,357,691 | 1,189,557 | 1,187,777 | 1,185,067 | 1,740,873 |
| 압축 해제 (B) | 10,194,412 | 10,237,252 | 10,291,352 | 15,327,187 | 15,356,145 | 15,526,612 | 9,256,988 | 9,232,957 | 9,264,804 | 18,966,316 |
| 전체 패킷 | 481 | 370 | 379 | 577 | 609 | 610 | 494 | 310 | 355 | 497 |
| 월드 패킷 | 200 | 207 | 197 | 404 | 405 | 403 | 181 | 174 | 177 | 456 |
| 청크 패킷 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 225 |
| 섹션 패킷 | 4 | 3 | 3 | 4 | 4 | 3 | 4 | 1 | 2 | 1 |
| 블록 패킷 | 8 | 13 | 7 | 7 | 6 | 4 | 8 | 3 | 5 | 3 |
| 조명 패킷 | 20 | 22 | 22 | 227 | 227 | 227 | 1 | 1 | 1 | 227 |
| 상자 쓰기 (누적 ms) | 83.63 | 82.3 | 83.55 | 80.75 | 80.4 | 117.38 | 123.53 | 124.61 | 115.2 | — |
| 균일 부분 쓰기 (누적 ms) | 70.78 | 71.24 | 71.94 | 72.95 | 72.47 | 107.77 | 114.41 | 117.46 | 107.04 | — |
| 부분 하늘광 검사 (누적 ms) | 39.2 | 43.1 | 36.39 | — | — | — | — | — | — | — |
| 하늘광 제출 (누적 ms) | 2.93 | 1.68 | 1.93 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 2.32 | 2.3 | 2.2 | 0.11 | 0.1 | 0.11 | 0.15 | 0.12 | 0.14 | — |
| 높이맵 재구성 (누적 ms) | 0.06 | 0.05 | 0.05 | 0.04 | 0.05 | 0.05 | 0.06 | 0.06 | 0.06 | — |
| 이력 직렬화 (누적 ms) | 16.13 | — | — | 10.7 | — | — | 14.6 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 15.63 | 14.89 | 14.1 | 10.02 | 10.39 | 14.45 | 14.42 | 13.57 | 14.75 | — |
| 틱 전송 처리 (누적 ms) | 23.92 | 24.97 | 23.18 | 17.74 | 19.23 | 21.29 | 21.53 | 23.29 | 20.27 | — |
| 청크 전송 처리 (누적 ms) | 19.82 | 20.99 | 17.73 | 12 | 13.41 | 14.74 | 17.73 | 17.72 | 15.76 | — |
| 패킷 생성 (누적 ms) | 18.86 | 19.78 | 16.94 | 11.3 | 12.66 | 14.15 | 16.94 | 16.83 | 15.05 | — |
| 전송 요청 (누적 ms) | 0.94 | 0.83 | 0.49 | 0.5 | 0.51 | 0.45 | 0.47 | 0.53 | 0.63 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.53 | 0.48 | 0.54 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 1,138.07 | 1,094.53 | 1,141.32 | — |

</details>

<details>
<summary>비정렬 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 | 4,000,000 |
| 처리량 (백만 블록/s) | 4.44 | 4.38 | 4.46 | 4.53 | 4.49 | 4.5 | 1.31 | 1.09 | 1.65 | 5.63 |
| 표본 일치 (ms) | 206.45 | 321.28 | 250.57 | 96.01 | 93.18 | 93.36 | 234.24 | 215.16 | 237.28 | 342.55 |
| 완료 (ms) | 900 | 914.08 | 896.21 | 883.5 | 890.66 | 888.67 | 3,043.79 | 3,684.34 | 2,425.42 | 710.93 |
| 작업 큐 안정 (ms) | 206.45 | 321.28 | 250.57 | 96.01 | 93.18 | 107.24 | 234.24 | 215.16 | 237.28 | 342.55 |
| 조명 안정 (ms) | 656.44 | 867.15 | 699.49 | 340.97 | 346.55 | 455.61 | 3,043.79 | 3,684.34 | 2,425.42 | 710.93 |
| 전송 큐 안정 (ms) | 900 | 914.08 | 896.21 | 883.5 | 890.66 | 888.67 | 942.14 | 924.87 | 964.87 | — |
| 조명 안정 이후 (ms) | 247.91 | 47.08 | 194.97 | 548.61 | 544.11 | 446.47 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,351.48 | 1,362.86 | 1,347.86 | 1,333.37 | 1,344.02 | 1,341.42 | 3,489.41 | 4,133.26 | 2,867.31 | 1,142.96 |
| 평균 MSPT (ms) | 5.82 | 7.05 | 6.26 | 3.12 | 3.18 | 3.56 | 21.72 | 16.14 | 25.68 | 4.34 |
| P99 MSPT (ms) | 11.34 | 17.26 | 16.88 | 5.33 | 7.03 | 6.54 | 71.94 | 59.35 | 69.1 | 24.07 |
| 최대 MSPT (ms) | 11.34 | 17.26 | 16.88 | 5.33 | 7.03 | 6.54 | 71.94 | 59.35 | 69.1 | 24.07 |
| 평균 틱 간격 (ms) | 49.99 | 49.27 | 50.06 | 49.98 | 50.05 | 49.98 | 49.98 | 50.01 | 50.08 | 50.19 |
| 최대 틱 간격 (ms) | 58.42 | 58.75 | 64.8 | 53.64 | 55.95 | 54.12 | 100.18 | 92.93 | 94.4 | 72.28 |
| 표본까지 최대 MSPT (ms) | 8.91 | 17.08 | 16.88 | 4.13 | 3.48 | 3.32 | 43.06 | 42.37 | 47.61 | 4.63 |
| 표본까지 최대 간격 (ms) | 54.24 | 55.5 | 62.8 | 50.7 | 51.29 | 52.59 | 86.83 | 87.85 | 89.87 | 61.3 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,761.2 | 1,965.67 | 1,857.73 | 1,934.71 | 1,793.12 | 1,804.28 | 3,847.98 | 4,566.68 | 3,357.19 | 1,524.08 |
| 프로세스 관측 (ms) | 1,519.36 | 1,516.35 | 1,509.14 | 1,508.4 | 1,508.25 | 1,510.87 | 3,663.73 | 4,159.06 | 2,881.59 | 1,255.89 |
| 사용자 CPU (ms) | 1,531.25 | 1,906.25 | 2,328.12 | 828.12 | 750 | 953.12 | 2,546.88 | 2,421.88 | 2,187.5 | 1,531.25 |
| 커널 CPU (ms) | 109.38 | 140.62 | 171.88 | 46.88 | 62.5 | 109.38 | 218.75 | 93.75 | 140.62 | 234.38 |
| 표본까지 틱 | 4 | 7 | 5 | 2 | 2 | 2 | 4 | 4 | 4 | 7 |
| 관측 틱 | 27 | 28 | 27 | 27 | 27 | 27 | 70 | 83 | 58 | 23 |
| 총 할당 (MiB) | 91.08 | 88.34 | 89.7 | 56.99 | 56.08 | 55.17 | 246.92 | 143.36 | 244.86 | 101.31 |
| 시작 힙 (MiB) | 882 | 1,071 | 1,335 | 641 | 914 | 755 | 4,847 | 3,920 | 4,761 | 1,558 |
| 관측 최대 힙 (MiB) | 986 | 1,179 | 1,440 | 697 | 974 | 807 | 5,092 | 4,066 | 5,013 | 1,658 |
| 완료 힙 (MiB) | 986 | 1,179 | 1,440 | 697 | 974 | 807 | 5,092 | 4,066 | 4,246 | 1,658 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 106.93 | 131.79 | 164.8 | 58.02 | 53.77 | 70.32 | 75.91 | 49.33 | 97.6 | 159.99 |
| 시작 RSS (MiB) | 7,366.82 | 7,326.73 | 7,210.21 | 6,074.25 | 6,089.64 | 6,109.07 | 6,001.31 | 5,918.09 | 6,016.66 | 6,422.07 |
| 관측 최대 RSS (MiB) | 7,368.41 | 7,331.9 | 7,227.12 | 6,074.32 | 6,090.28 | 6,111.99 | 6,001.7 | 5,918.21 | 6,016.86 | 6,422.61 |
| 종료 RSS (MiB) | 7,366.37 | 7,331.9 | 7,213.62 | 6,074.29 | 6,090.28 | 6,109.14 | 6,001.7 | 5,918.21 | 6,016.86 | 6,422.61 |
| 프로세스 읽기 (B) | 54,242 | 1,207 | 0 | 54,242 | 0 | 0 | 54,246 | 0 | 0 | 5,772 |
| 프로세스 쓰기 (B) | 98,575 | 118,738 | 229,066 | 0 | 0 | 0 | 2,285,236 | 159,032 | 2,319,184 | 50,384 |
| 읽기 횟수 | 1 | 4 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 12 | 15 | 26 | 0 | 0 | 0 | 273 | 18 | 276 | 30 |
| 봇 수신 (B) | 1,190,846 | 1,199,699 | 1,193,445 | 1,468,263 | 1,468,051 | 1,460,884 | 1,185,551 | 1,186,637 | 1,184,456 | 1,828,906 |
| 압축 해제 (B) | 8,185,628 | 8,354,802 | 8,197,251 | 12,875,521 | 12,871,677 | 12,805,563 | 8,310,783 | 8,294,977 | 8,288,512 | 15,508,994 |
| 전체 패킷 | 323 | 330 | 310 | 624 | 655 | 600 | 534 | 463 | 351 | 483 |
| 월드 패킷 | 178 | 193 | 178 | 411 | 406 | 408 | 189 | 189 | 181 | 460 |
| 청크 패킷 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 225 |
| 섹션 패킷 | 3 | 16 | 1 | 3 | 1 | 1 | 7 | 5 | 4 | 2 |
| 블록 패킷 | 6 | 5 | 6 | 10 | 9 | 7 | 12 | 15 | 7 | 6 |
| 조명 패킷 | 0 | 0 | 0 | 227 | 227 | 227 | 1 | 1 | 1 | 227 |
| 하늘광 제출 (누적 ms) | 3.81 | 4.1 | 3.78 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.56 | 0.74 | 0.74 | 0.11 | 0.08 | 0.13 | 0.22 | 0.15 | 0.2 | — |
| 좌표 배치 쓰기 (누적 ms) | 27.85 | 33.23 | 28.31 | 8.42 | 8.15 | 10.79 | 20.35 | 18.17 | 21.56 | — |
| 높이맵 재구성 (누적 ms) | 95.71 | 111.58 | 108.75 | 26.08 | 25.31 | 35.22 | 65.22 | 64.2 | 69.65 | — |
| 복원 (누적 ms) | 117.17 | 180.4 | 161.81 | 40.34 | 41.82 | 56.69 | 88.78 | 90.14 | 94.81 | — |
| 이력 역직렬화 (누적 ms) | 7.12 | — | — | 5.05 | — | — | 8.46 | — | — | — |
| 틱 전송 처리 (누적 ms) | 20.37 | 31.88 | 22.93 | 16.34 | 16.96 | 20.94 | 17.41 | 19.46 | 18.36 | — |
| 청크 전송 처리 (누적 ms) | 17.43 | 29.76 | 19.31 | 11.98 | 12.35 | 15.26 | 15.23 | 15.84 | 16.12 | — |
| 패킷 생성 (누적 ms) | 16.69 | 16.88 | 17.84 | 11.31 | 11.71 | 14.81 | 14.43 | 14.83 | 15.22 | — |
| 전송 요청 (누적 ms) | 0.52 | 0.63 | 0.58 | 0.48 | 0.46 | 0.44 | 0.51 | 0.57 | 0.54 | — |
| 청크 쓰기 대기 (누적 ms) | 126,044.09 | 204,726.96 | 158,558.79 | 38,981.64 | 37,704.71 | 54,544.33 | 97,616.37 | 98,003.12 | 109,218.9 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.37 | 0.37 | 0.55 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 1,072.25 | 1,071.6 | 1,068.78 | — |
| 섹션 고속 쓰기 (누적 ms) | 2.36 | 3.52 | 2.67 | 1.62 | 1.5 | 1.9 | 2.67 | 2.33 | 2.68 | — |

</details>

<details>
<summary>대형 채우기</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 |
| 처리량 (백만 블록/s) | 2.3 | 2.09 | 2.17 | 8.59 | 8.82 | 8.64 | 2.99 | 3.85 | 3.84 | 16.07 |
| 표본 일치 (ms) | 126 | 102.03 | 108.1 | 94.71 | 65.2 | 96.64 | 152.44 | 146.75 | 158.26 | 70.63 |
| 완료 (ms) | 4,280.86 | 4,702.2 | 4,534.34 | 1,144.68 | 1,113.96 | 1,138.33 | 3,291.04 | 2,551.3 | 2,557.35 | 611.69 |
| 작업 큐 안정 (ms) | 126 | 102.03 | 108.1 | 94.71 | 65.2 | 96.64 | 152.44 | 146.75 | 158.26 | 611.69 |
| 조명 안정 (ms) | 4,280.86 | 4,702.2 | 4,534.34 | 345.57 | 315.63 | 439.52 | 3,291.04 | 2,551.3 | 2,557.35 | 473.29 |
| 전송 큐 안정 (ms) | 1,134.77 | 1,140.51 | 1,151.16 | 1,144.68 | 1,113.96 | 1,138.33 | 1,165.53 | 1,155.25 | 1,177.7 | — |
| 조명 안정 이후 (ms) | 0 | 0 | 0 | 799.12 | 799.04 | 700.23 | 0 | 0 | 0 | 104.35 |
| 안정 확인 종료 (ms) | 4,734.17 | 5,140.78 | 4,985.65 | 1,592.78 | 1,564.82 | 1,588.15 | 3,739.82 | 3,001.62 | 3,000.31 | 1,066.12 |
| 평균 MSPT (ms) | 8.77 | 8.93 | 9.09 | 2.91 | 3.26 | 3.97 | 18.83 | 22.72 | 22.95 | 4.82 |
| P99 MSPT (ms) | 28.6 | 30.16 | 32.87 | 4.71 | 6.15 | 12.77 | 77.74 | 68.89 | 73.55 | 27.52 |
| 최대 MSPT (ms) | 31.68 | 30.16 | 32.89 | 4.71 | 6.15 | 12.77 | 80.04 | 68.89 | 73.55 | 27.52 |
| 평균 틱 간격 (ms) | 49.99 | 49.97 | 50.06 | 50.02 | 49.95 | 50 | 50.1 | 49.91 | 49.97 | 50.1 |
| 최대 틱 간격 (ms) | 69.37 | 73.41 | 81.86 | 52.4 | 52.63 | 58.8 | 121.41 | 97.26 | 115.49 | 76.88 |
| 표본까지 최대 MSPT (ms) | 26.91 | 28.52 | 28.61 | 3.37 | 3.53 | 5.05 | 77.74 | 53.32 | 71.83 | 6.4 |
| 표본까지 최대 간격 (ms) | 69.03 | 72.76 | 71.38 | 51.72 | 51.04 | 52.49 | 120.29 | 97.26 | 115.49 | 50.2 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 42 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 4,890.29 | 5,303.22 | 5,242.93 | 2,193.86 | 2,164.48 | 2,096.67 | 3,740.43 | 2,756.82 | 3,592.55 | 1,669.74 |
| 프로세스 관측 (ms) | 4,795.19 | 5,298.67 | 5,049.42 | 1,759.86 | 1,762.61 | 1,758.95 | 3,820.8 | 3,048.89 | 3,178.48 | 1,257.76 |
| 사용자 CPU (ms) | 7,859.38 | 8,609.38 | 8,078.12 | 1,062.5 | 968.75 | 1,031.25 | 2,859.38 | 2,203.12 | 2,453.12 | 2,500 |
| 커널 CPU (ms) | 421.88 | 593.75 | 531.25 | 203.12 | 156.25 | 93.75 | 171.88 | 156.25 | 218.75 | 359.38 |
| 표본까지 틱 | 3 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| 관측 틱 | 95 | 103 | 100 | 32 | 32 | 32 | 75 | 60 | 60 | 22 |
| 총 할당 (MiB) | 1,281.16 | 1,281.39 | 1,288.57 | 73.07 | 72.31 | 71.73 | 241.01 | 221.91 | 243.4 | 182.28 |
| 시작 힙 (MiB) | 1,062 | 1,207 | 1,465 | 713 | 988 | 821 | 5,130 | 4,261 | 4,312 | 1,354 |
| 관측 최대 힙 (MiB) | 2,464 | 2,577 | 2,672 | 783 | 1,057 | 893 | 5,207 | 4,482 | 4,556 | 1,537 |
| 완료 힙 (MiB) | 2,464 | 2,577 | 2,672 | 783 | 1,057 | 893 | 833 | 4,482 | 1,063 | 1,537 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 | 0 | 0 |
| CPU 사용률 (%) | 166.32 | 178.92 | 171.97 | 71.93 | 59.51 | 69.23 | 63.8 | 76.87 | 82.1 | 224.86 |
| 시작 RSS (MiB) | 7,366.43 | 7,323.67 | 7,213.62 | 6,074.29 | 6,090.28 | 6,109.21 | 6,001.69 | 5,918.22 | 6,017 | 6,498.58 |
| 관측 최대 RSS (MiB) | 7,380.75 | 7,364.11 | 7,374.68 | 6,074.5 | 6,093.02 | 6,109.3 | 6,013.62 | 5,918.34 | 6,017.15 | 6,500.86 |
| 종료 RSS (MiB) | 7,380.75 | 7,364.11 | 7,374.63 | 6,074.42 | 6,093.02 | 6,109.29 | 6,013.62 | 5,918.3 | 6,017.11 | 6,500.86 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 16 |
| 프로세스 쓰기 (B) | 5,823,443 | 6,053,224 | 6,107,806 | 6,608 | 0 | 0 | 1,667,909 | 1,751,841 | 2,137,077 | 35,711 |
| 읽기 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 |
| 쓰기 횟수 | 706 | 732 | 748 | 2 | 0 | 0 | 216 | 211 | 261 | 21 |
| 봇 수신 (B) | 1,689,954 | 1,686,324 | 1,686,614 | 1,771,140 | 1,771,335 | 1,771,295 | 1,651,728 | 1,648,901 | 1,651,743 | 2,177,103 |
| 압축 해제 (B) | 18,672,320 | 18,755,765 | 18,448,622 | 16,711,308 | 16,717,477 | 16,712,571 | 12,431,760 | 12,427,669 | 12,430,875 | 20,701,927 |
| 전체 패킷 | 619 | 616 | 775 | 812 | 842 | 920 | 641 | 514 | 558 | 677 |
| 월드 패킷 | 363 | 352 | 369 | 595 | 594 | 594 | 292 | 290 | 294 | 648 |
| 청크 패킷 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 292 |
| 섹션 패킷 | 3 | 4 | 4 | 2 | 4 | 3 | 4 | 2 | 5 | 1 |
| 블록 패킷 | 17 | 15 | 16 | 7 | 5 | 4 | 7 | 7 | 8 | 6 |
| 조명 패킷 | 109 | 101 | 113 | 349 | 348 | 348 | 45 | 45 | 45 | 348 |
| 상자 쓰기 (누적 ms) | 22.49 | 21.68 | 21.15 | 8.14 | 6.57 | 10.39 | 13.04 | 12.68 | 12.43 | — |
| 하늘광 제출 (누적 ms) | 5.76 | 6.17 | 4.99 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.05 | 0.05 | 0.06 | 0.06 | 0.06 | 0.08 | 0.12 | 0.13 | 0.11 | — |
| 높이맵 재구성 (누적 ms) | 0.04 | 0.04 | 0.04 | 0.03 | 0.02 | 0.04 | 0.04 | 0.04 | 0.04 | — |
| 이력 직렬화 (누적 ms) | 8.27 | — | — | 5.44 | — | — | 5.01 | — | — | — |
| 섹션 이력 캡처 (누적 ms) | 1.49 | 1.44 | 1.74 | 0.95 | 0.84 | 1.43 | 1.39 | 1.14 | 1.94 | — |
| 틱 전송 처리 (누적 ms) | 30.09 | 29.74 | 32.98 | 21.26 | 24.17 | 29.01 | 25.86 | 24.7 | 26.74 | — |
| 청크 전송 처리 (누적 ms) | 24.9 | 25.41 | 27.62 | 14.65 | 16.52 | 20.83 | 20.14 | 19.22 | 20.49 | — |
| 패킷 생성 (누적 ms) | 23.76 | 24.31 | 25.75 | 13.82 | 15.51 | 19.78 | 19.02 | 18.02 | 19.39 | — |
| 전송 요청 (누적 ms) | 0.74 | 0.71 | 0.73 | 0.63 | 0.72 | 0.69 | 0.73 | 0.73 | 0.77 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.48 | 0.6 | 0.55 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 936.04 | 930.75 | 949.51 | — |
| 균일 조명 등록 (누적 ms) | 0.19 | 0.16 | 0.16 | — | — | — | — | — | — | — |

</details>

<details>
<summary>대형 취소</summary>

| 지표 | V·D | V·H | V·M | M·D | M·H | M·M | S·D | S·H | S·M | FAWE |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 대상 (블록) | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 | 9,830,400 |
| 처리량 (백만 블록/s) | 9.08 | 8.92 | 8.85 | 9.14 | 9.16 | 9.18 | 4.72 | 4.13 | 4.07 | 7.29 |
| 표본 일치 (ms) | 235.24 | 258.43 | 221.94 | 67.59 | 73.41 | 115.12 | 202.07 | 195.05 | 203.63 | 846.83 |
| 완료 (ms) | 1,082.22 | 1,101.94 | 1,110.78 | 1,075.32 | 1,073.28 | 1,070.58 | 2,082.74 | 2,381.05 | 2,412.61 | 1,347.99 |
| 작업 큐 안정 (ms) | 235.24 | 258.43 | 221.94 | 67.59 | 73.41 | 115.12 | 202.07 | 195.05 | 203.63 | 846.83 |
| 조명 안정 (ms) | 965.56 | 1,066.12 | 1,014.06 | 367.95 | 375 | 516.51 | 2,082.74 | 2,381.05 | 2,412.61 | 1,347.99 |
| 전송 큐 안정 (ms) | 1,082.22 | 1,101.94 | 1,110.28 | 1,075.32 | 1,073.28 | 1,070.58 | 1,143.89 | 1,120.43 | 1,151.77 | — |
| 조명 안정 이후 (ms) | 107.12 | 48.5 | 96.72 | 701.5 | 698.6 | 558.57 | 0 | 0 | 0 | 0 |
| 안정 확인 종료 (ms) | 1,527.38 | 1,555.27 | 1,567.8 | 1,525.85 | 1,523.13 | 1,515.14 | 2,527.79 | 2,830.47 | 2,861.89 | 1,795.45 |
| 평균 MSPT (ms) | 6.1 | 6.57 | 6.09 | 2.99 | 3.42 | 3.56 | 34.2 | 31.02 | 29.87 | 4.04 |
| P99 MSPT (ms) | 14.28 | 13.15 | 14.45 | 8.62 | 6.86 | 6.1 | 70.34 | 63.24 | 73.46 | 29.56 |
| 최대 MSPT (ms) | 14.28 | 13.15 | 14.45 | 8.62 | 6.86 | 6.1 | 70.34 | 63.24 | 73.46 | 29.56 |
| 평균 틱 간격 (ms) | 49.96 | 50.04 | 49.98 | 50.01 | 50.02 | 49.97 | 49.95 | 49.95 | 50.09 | 50.09 |
| 최대 틱 간격 (ms) | 60.32 | 70.17 | 64.83 | 54.79 | 53.06 | 54.08 | 102.27 | 87.61 | 94.68 | 76.99 |
| 표본까지 최대 MSPT (ms) | 12.58 | 13.15 | 11.3 | 3.09 | 4.43 | 4.04 | 47.04 | 50.44 | 45.63 | 5.19 |
| 표본까지 최대 간격 (ms) | 58.49 | 58.49 | 61.37 | 50.81 | 51.22 | 51.16 | 89.16 | 87.61 | 84.14 | 64.03 |
| GC (ms) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 2,129.06 | 1,873.54 | 2,027.26 | 1,955.1 | 2,222.51 | 1,868.63 | 2,964.5 | 3,358.45 | 3,375.51 | 2,443.71 |
| 프로세스 관측 (ms) | 1,758.81 | 1,767.47 | 1,764.38 | 1,760.1 | 1,760.05 | 1,759.45 | 2,635.16 | 2,980.96 | 3,023.29 | 2,012.3 |
| 사용자 CPU (ms) | 1,640.62 | 2,046.88 | 1,671.88 | 921.88 | 1,015.62 | 1,250 | 2,593.75 | 2,234.38 | 2,625 | 3,375 |
| 커널 CPU (ms) | 140.62 | 203.12 | 140.62 | 125 | 78.12 | 78.12 | 125 | 187.5 | 109.38 | 421.88 |
| 표본까지 틱 | 5 | 5 | 5 | 2 | 2 | 3 | 4 | 3 | 4 | 17 |
| 관측 틱 | 31 | 31 | 32 | 31 | 31 | 31 | 51 | 57 | 58 | 36 |
| 총 할당 (MiB) | 112.35 | 119.1 | 105.78 | 71.75 | 69.73 | 69.63 | 232.42 | 277.45 | 266.05 | 175.45 |
| 시작 힙 (MiB) | 2,508 | 2,637 | 2,724 | 797 | 1,070 | 903 | 934 | 1,157 | 1,093 | 1,598 |
| 관측 최대 힙 (MiB) | 2,638 | 2,765 | 2,861 | 868 | 1,142 | 975 | 1,171 | 1,435 | 1,359 | 1,778 |
| 완료 힙 (MiB) | 2,638 | 2,652 | 2,861 | 868 | 1,142 | 975 | 1,171 | 1,435 | 1,359 | 1,778 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| CPU 사용률 (%) | 95.89 | 131.85 | 102.72 | 60.39 | 63.92 | 82.59 | 103.77 | 79.15 | 83.73 | 189.46 |
| 시작 RSS (MiB) | 7,380.77 | 7,364.09 | 7,374.63 | 6,074.45 | 6,093.12 | 6,105.11 | 6,013.7 | 5,996.62 | 6,017.17 | 6,500.82 |
| 관측 최대 RSS (MiB) | 7,381.17 | 7,396.29 | 7,408.85 | 6,074.48 | 6,093.56 | 6,105.23 | 6,013.83 | 5,996.69 | 6,017.32 | 6,502.64 |
| 종료 RSS (MiB) | 7,381.17 | 7,396.26 | 7,408.85 | 6,074.45 | 6,093.56 | 6,105.23 | 6,013.83 | 5,996.69 | 6,017.32 | 6,502.61 |
| 프로세스 읽기 (B) | 6,606 | 0 | 0 | 6,608 | 266 | 0 | 6,608 | 0 | 0 | 10,473 |
| 프로세스 쓰기 (B) | 257,806 | 99,047 | 85,432 | 0 | 0 | 0 | 1,467,263 | 2,310,193 | 2,205,459 | 50,384 |
| 읽기 횟수 | 1 | 0 | 0 | 1 | 2 | 0 | 1 | 0 | 0 | 6 |
| 쓰기 횟수 | 28 | 20 | 10 | 0 | 0 | 0 | 179 | 278 | 264 | 30 |
| 봇 수신 (B) | 1,630,333 | 1,640,454 | 1,624,817 | 2,037,812 | 2,036,430 | 2,018,521 | 1,654,171 | 1,653,827 | 1,653,409 | 2,371,904 |
| 압축 해제 (B) | 11,647,639 | 11,652,919 | 11,594,759 | 17,871,577 | 17,846,008 | 17,569,999 | 11,006,208 | 10,976,662 | 11,006,061 | 20,585,423 |
| 전체 패킷 | 442 | 407 | 513 | 857 | 933 | 821 | 546 | 481 | 525 | 715 |
| 월드 패킷 | 288 | 290 | 281 | 595 | 592 | 590 | 288 | 289 | 293 | 644 |
| 청크 패킷 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 292 |
| 섹션 패킷 | 2 | 5 | 2 | 3 | 2 | 1 | 3 | 2 | 3 | 3 |
| 블록 패킷 | 4 | 4 | 3 | 7 | 6 | 4 | 4 | 6 | 9 | 5 |
| 조명 패킷 | 44 | 44 | 38 | 348 | 348 | 350 | 45 | 45 | 45 | 343 |
| 하늘광 제출 (누적 ms) | 6.64 | 6.63 | 7.11 | — | — | — | — | — | — | — |
| 조명 검사 등록 (누적 ms) | 0.09 | 0.1 | 0.1 | 0.09 | 0.17 | 0.14 | 0.18 | 0.18 | 0.22 | — |
| 높이맵 재구성 (누적 ms) | 108.49 | 118.41 | 106.37 | 25.65 | 27.38 | 34.78 | 67.96 | 62.77 | 69.51 | — |
| 복원 (누적 ms) | 149.21 | 161.66 | 147.16 | 36.02 | 40.13 | 50.9 | 90.54 | 82.31 | 93.23 | — |
| 이력 역직렬화 (누적 ms) | 1.64 | — | — | 1.2 | — | — | 1.52 | — | — | — |
| 틱 전송 처리 (누적 ms) | 28.66 | 28.3 | 29.8 | 20.48 | 24.89 | 25.73 | 24.63 | 24.6 | 26.31 | — |
| 청크 전송 처리 (누적 ms) | 24.56 | 23.52 | 24.65 | 14.01 | 18.1 | 19.95 | 21.03 | 20.55 | 22.19 | — |
| 패킷 생성 (누적 ms) | 23.55 | 22.47 | 23.04 | 13.17 | 17.13 | 19.11 | 19.78 | 19.43 | 21.06 | — |
| 전송 요청 (누적 ms) | 0.77 | 0.72 | 0.92 | 0.64 | 0.72 | 0.55 | 0.75 | 0.75 | 0.73 | — |
| 청크 쓰기 대기 (누적 ms) | 200,697.31 | 249,271.98 | 229,545.47 | 54,967.39 | 58,300.38 | 72,297.98 | 164,516.32 | 137,141.78 | 143,079.23 | — |
| Moonrise 제출 (누적 ms) | — | — | — | 0.5 | 0.46 | 0.5 | — | — | — | — |
| ScalableLux 동기 호출 (누적 ms) | — | — | — | — | — | — | 1,446.39 | 1,413.18 | 1,410.57 | — |
| 균일 조명 등록 (누적 ms) | 0.08 | 0.09 | 0.15 | — | — | — | — | — | — | — |

</details>

<details>
<summary>이전 실험 기록 · 무작위 상태, 섹션 통합, 하늘광 재전파</summary>

## 측정 기록

시간은 한국 시각이며 결과 파일이 기록된 시점이다. 로컬 작업과 계측 코드가 포함된 빌드는 커밋만으로 재현할 수 없어 계측 JAR의 SHA-256 앞 10자리를 함께 적었다. 작업 수와 측정 환경이 같은 실험 안에서 비교한다.

| 결과 기록 시각 | 사용한 방법 | 계측 빌드 | 결과 요약 |
|---|---|---|---|
| 12월 18일 02:15:57 | 상태 ID 판정·편집별 캐시 | `a609346eaf` | 바닐라 원목 3건 합계 7.72초, 할당 2,743 MiB. 비정렬 P99 55.5ms |
| 12월 18일 02:13:20 | 상태 ID 판정·최근 두 상태 재사용 | `e06d566339` | 같은 3건 합계 8.66초, 할당 3,652 MiB. 비정렬 P99 40.9ms |
| 12월 18일 02:08:48 | 캐시와 배열 전달 방식 교차 측정 | 로직 모듈 | 세 상태의 평가·제출은 캐시와 직접 전달 조합이 54.80ms로 가장 짧았다 |
| 12월 18일 02:02:29, 02:06:52 | 재료 동등성 검사, 상태 ID 판정 | `b55ee98fe9`, `e06d566339` | 원목 16개 섹션에서 한 축으로 뭉치는 오류 재현 및 좌표별 축 해시 검증 |
| 12월 18일 00:44~01:46 | Moonrise·ScalableLux 개별 처리, 셀 갱신 통합 | `1b07a68002`, `b55ee98fe9` | 통합 경로 22건 합계는 각각 15.19초, 35.27초 |
| 12월 17일 23:46~18일 00:29 | 바닐라 개별 처리, 조명 통합, 셀 통합, 가변 간격 순회 | `86206c88e3`, `5330c9029e`, `535d1fe928`, `263afdb40c` | 셀 통합이 22.30초로 가장 짧았다 |
| 12월 15일 21:15~21:30 | 팔레트 집계·바닐라 하늘광 재전파 | `7b1db2aec3` | 지붕 아래 하늘광 정합성 확인. DISK 12건 중앙값 합계 14.10초 |
| 12월 15일 19:20~20:12 | 팔레트 집계·Moonrise 및 ScalableLux 연동 | `6d705a75c1` | DISK 12건 중앙값 합계 각각 8.71초, 15.65초 |
| 12월 15일 18:32, 18:46, 19:01 | Paper + FAWE 공개 명령 | 외부 비교군 | DISK 12건 중앙값 합계 4.96초 |
| 12월 15일 18:12~19:14 | 셀별 검사·일괄 조명 | `2b1f0085ea` | 바닐라 지붕 아래 하늘광 불일치가 있어 속도만으로 판단할 수 없다 |

## 2026-12-18 무작위 상태와 배치 처리

### 바닐라 전용 서버 · DISK

힙 8 GiB, 봇 1개, 같은 시드의 새 월드에서 방법별로 준비 8건과 측정 8건을 한 차례씩 실행했다. 정렬 원목과 돌·조약돌은 각각 4,096,000블록이고 비정렬 원목은 4,000,000블록이다. 각 채우기 직후 실행 취소를 수행했다. 패턴 시드는 123이다. 평가·제출은 명령의 섹션 순회에 걸린 시간이며 조명과 쓰기 작업이 겹칠 수 있다.

| 작업 | 상태 조회 방법 | 평가·제출 (ms) | 완료 (ms) | 평균 MSPT | P99 (ms) | 최대 틱 간격 (ms) | 할당 (MiB) | GC (ms) | 봇 수신 (B) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 정렬 원목 | 최근 두 상태 | 633.0 | 2,669.5 | 9.8 | 29.7 | 103.0 | 1,066.5 | 0 | 5,210 |
| 정렬 원목 | 편집별 캐시 | 302.2 | 2,410.4 | 9.9 | 28.6 | 99.2 | 747.5 | 0 | 4,665 |
| 정렬 원목 취소 | 최근 두 상태 | — | 546.6 | 6.3 | 12.9 | 57.4 | 52.5 | 0 | 1,916 |
| 정렬 원목 취소 | 편집별 캐시 | — | 514.0 | 6.5 | 11.0 | 53.1 | 58.1 | 0 | 2,117 |
| 돌·조약돌 | 최근 두 상태 | 289.9 | 2,547.5 | 11.2 | 49.2 | 107.8 | 721.1 | 0 | 3,481 |
| 돌·조약돌 | 편집별 캐시 | 162.3 | 2,182.1 | 9.5 | 30.8 | 105.9 | 723.2 | 0 | 2,937 |
| 돌·조약돌 취소 | 최근 두 상태 | — | 500.5 | 5.6 | 9.6 | 53.0 | 47.9 | 0 | 1,672 |
| 돌·조약돌 취소 | 편집별 캐시 | — | 415.7 | 5.2 | 10.0 | 54.0 | 49.5 | 0 | 1,413 |
| 비정렬 원목 | 최근 두 상태 | 427.2 | 3,921.1 | 9.7 | 40.9 | 203.8 | 1,684.2 | 0 | 4,791 |
| 비정렬 원목 | 편집별 캐시 | 163.8 | 3,458.1 | 9.3 | 55.5 | 213.8 | 1,273.5 | 46 | 4,164 |
| 비정렬 원목 취소 | 최근 두 상태 | — | 2,599.7 | 6.0 | 15.8 | 61.8 | 926.6 | 0 | 2,960 |
| 비정렬 원목 취소 | 편집별 캐시 | — | 2,349.2 | 5.2 | 7.6 | 52.1 | 1,003.8 | 0 | 2,687 |
| 정렬 원목 반복 | 최근 두 상태 | 377.0 | 2,071.5 | 7.3 | 32.6 | 98.4 | 901.7 | 87 | 2,143 |
| 정렬 원목 반복 | 편집별 캐시 | 170.6 | 1,849.1 | 10.4 | 36.1 | 98.9 | 721.7 | 0 | 1,915 |
| 정렬 원목 반복 취소 | 최근 두 상태 | — | 399.4 | 5.8 | 10.9 | 53.5 | 54.2 | 0 | 1,132 |
| 정렬 원목 반복 취소 | 편집별 캐시 | — | 397.1 | 5.5 | 8.4 | 53.5 | 49.1 | 0 | 1,066 |

원목 채우기 3건에서 편집별 캐시는 평가·제출 합계를 55.7%, 완료 합계를 10.9%, 할당량을 24.9% 줄였다. 비정렬 채우기의 P99와 최대 틱 간격은 커졌다. 각 빌드를 한 번씩 실행한 수치여서 차이를 모두 캐시 효과로 볼 수 없다. 두 방법에서 8개 작업의 블록광·하늘광·외곽 블록 상태 해시가 각각 일치했고 대상 블록 종류 전수 검사를 통과했다. 정렬·비정렬 원목은 별도 계산한 좌표별 축 해시와도 일치했다.

### 섹션 내 축 분포

2026-12-18에 바닐라 전용 서버에서 `anystate(oak_log) seed=123`으로 X·Z가 −32~31, Y가 224~239인 영역을 채웠다. 기존에는 16개 섹션 각각에서 4,096개가 모두 한 축이었다. 블록 종류만 검사하면 오차는 0이었다. 수정 후 X·Y·Z축은 각각 21,806개, 22,082개, 21,648개였다. 좌표와 시드로 별도 계산한 섹션별 개수와 X·Z·Y 순서로 누적한 축 해시가 모두 일치했다.

### 패턴 평가와 배치 제출

상태를 구분하도록 고친 뒤, 로직 모듈에서 128×64×128 영역을 편집했다. 두 상태는 돌과 조약돌, 세 상태는 같은 원목의 세 축이다. 같은 시드로 네 조합의 순서를 돌려 각 4회 준비 후 9회 측정했다. 제출된 모든 좌표·팔레트 ID의 누적 해시와 블록 수를 비교했다. 아래는 명령부터 배치를 받는 시험용 큐까지의 경과 시간과 JVM 스레드 할당량의 중앙값이다. 실제 월드 쓰기·조명·전송은 포함하지 않는다.

| 후보 | 두 상태 (ms) | 두 상태 (MiB) | 세 상태 (ms) | 세 상태 (MiB) |
|---|---:|---:|---:|---:|
| 최근 두 상태 재사용 | 47.46 | 12.38 | 114.79 | 89.69 |
| 편집별 상태 캐시 추가 | 48.06 | 12.38 | 56.81 | 12.38 |
| 가득 찬 열의 배열 직접 전달 | 49.15 | 12.19 | 119.08 | 89.50 |
| 상태 캐시와 직접 전달 | 46.98 | 12.19 | 54.80 | 12.19 |

배열 직접 전달은 캐시와 함께 썼을 때 가장 빨랐지만 단독으로는 두 경우 모두 느렸고 할당 절감량은 열 버퍼의 일부에 그쳤다. 배열 소유권과 경계 열 처리의 복잡성을 고려해 상태 캐시만 채택했다. 캐시는 편집별로 최대 256개 객체를 보관하며 캐시에 없는 상태는 기존 전역 팔레트에서 찾는다.

### Paper + FAWE와의 비교 범위

아래 전체 조합 표의 DISK 12개 작업을 기준으로 계산했다. 표의 합계는 작업별 중앙값을 더한 값이다. FAWE의 공개 실행 결과만 사용했다. 플랫폼과 전송 대기열 관측 범위가 다르며 위 상태 수정 이후의 재대결 결과는 아니다.

| 환경 | 완료 시간 합계 (초) | 더 빨리 완료한 작업 | 평균 MSPT가 낮은 작업 | P99가 낮은 작업 | 최대 틱 간격이 짧은 작업 | 할당 합계 (MiB) | 봇 수신 합계 (MB) |
|---|---:|---:|---:|---:|---:|---:|---:|
| 바닐라 | 14.10 | 1 | 3 | 11 | 11 | 5,007 | 9.15 |
| ScalableLux | 15.65 | 0 | 0 | 0 | 0 | 1,595 | 8.90 |
| Moonrise | 8.71 | 3 | 12 | 12 | 10 | 718 | 10.39 |
| Paper + FAWE | 4.96 | — | — | — | — | 1,317 | 13.02 |

## 2026-12-17~18 섹션 편집 경로

같은 시드로 새 월드를 만들어 환경마다 개별 처리와 셀 통합 빌드의 실행 순서를 바꿔 3회씩 비교했다. 힙 8 GiB, 봇 1개, 준비 8건 뒤 기존 12건과 추가 10건을 실행했다. 추가 작업은 부분 섹션 혼합 채우기, 광원 거리가 다른 두 구간, 인접 상자 100개가 있는 두 구간과 각각의 실행 취소다. 각 환경에서 이력 모드를 하나씩 고정한 비교이므로 이력 모드의 효과는 분리할 수 없다.

22개 작업의 완료 시간·할당량·GC 시간·봇 수신량은 합계, 평균 MSPT는 작업별 평균의 산술평균, P99는 작업별 P99의 중앙값이다. 최대 MSPT와 틱 간격은 회차별 최댓값이다. 각 지표는 3회 중앙값이며 실행 시간이 짧은 작업은 틱 편차에 민감하다.

| 방법 | 환경 | 완료 합계 (초) | 평균 MSPT | P99 | 최대 MSPT | 최대 틱 간격 (ms) | 할당 (MiB) | GC (ms) | 수신 (MiB) |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 개별 처리 | 바닐라 DISK | 23.33 | 6.21 | 17.80 | 34.54 | 130.65 | 7,270.00 | 120.00 | 15.07 |
| 셀 통합 | 바닐라 DISK | 22.30 | 5.77 | 13.25 | 37.49 | 106.34 | 7,243.03 | 80.00 | 15.04 |
| 개별 처리 | Moonrise HYBRID | 15.53 | 4.06 | 9.95 | 23.25 | 70.54 | 964.92 | 72.00 | 17.65 |
| 셀 통합 | Moonrise HYBRID | 15.19 | 4.07 | 9.99 | 16.71 | 69.60 | 961.02 | 48.00 | 17.67 |
| 개별 처리 | ScalableLux MEMORY | 37.02 | 28.17 | 70.38 | 94.42 | 128.69 | 3,081.15 | 48.00 | 14.92 |
| 셀 통합 | ScalableLux MEMORY | 35.27 | 28.99 | 68.63 | 103.95 | 133.52 | 2,711.97 | 47.00 | 14.92 |

- 바닐라에서 조명 처리 통합은 22.48초, 셀 통합은 22.30초, 가변 간격 순회는 25.34초였다. 상자가 있는 부분 채우기 쓰기 시간은 조명 처리 통합 224.82ms, 셀 통합 130.12ms였다.
- 개별 처리에서 바닐라 혼합 채우기는 1,992ms, 비정렬 취소는 2,014ms, 시야 안 채우기 P99는 21.0ms였다. 셀 통합은 각각 2,035ms, 1,589ms, 21.4ms였다.
- Moonrise에서 부분 변경을 보낼 때 비활성 믹스인의 타입을 불러오다 중단된 최초 실행은 제외했다. Moonrise와 ScalableLux의 개별 처리·셀 통합 빌드에는 같은 전송 경로 선택 조건을 사용했다. 바닐라는 해당 조건 추가 전에 측정했다. Moonrise 월드 생성 도중 발생한 예외 3회도 측정 전에 중단돼 같은 시드로 재실행했다. 월드 생성 오류의 원인은 확인하지 못했다.
- 후보 빌드를 포함한 24회 실행의 528개 작업 모두 대상 블록 전수 검사에 통과했다. 각 회차의 개별 처리 결과과 비교해 내부와 외곽 한 겹의 블록광·하늘광 해시, 외곽 블록 상태 해시가 일치했다. 상자 100개는 채우기와 실행 취소 직후 다이아몬드가 남아 있는지 확인했다. 혼합 재료는 허용 블록 집합을 대조했다. 무작위 배치가 좌표별로 동일하거나 모든 블록 엔티티 데이터가 일치한다는 뜻은 아니다.

## 2026-12-15 전체 조명·이력 조합

요약 표는 팔레트 집계 경로와 외부 비교군의 결과다. 바닐라 팔레트 집계에는 하늘광 재전파를 포함한다. 셀별 검사 경로는 바닐라 하늘광이 달라 별도 실험값으로만 남겼다.

2026-12-15에 같은 장비에서 BuildPali 조명 3종 × 이력 3종과 Paper + FAWE를 비교했다. 힙은 8 GiB, 봇은 1개였다. 서버를 한 번에 하나씩 띄워 8개 준비 작업 뒤 12개 작업을 실행했다. 환경마다 3회 반복했고 각 지표는 회차별 값의 중앙값이다.

정렬·이웃 마스크·시야 안·혼합 재료는 4,096,000블록, 비정렬은 4,000,000블록, 대형 정렬은 9,830,400블록이다. 봇은 시야 안 작업부터 편집 영역 위에 머물렀다. Paper + FAWE는 디스크 이력과 조명 모드 1을 사용했다.

### 요약

각 칸은 **P99 MSPT / 완료 시간**(ms)이다. 작업별 상세 표에는 시간·틱·처리량·자원 사용량·네트워크 측정값을 실었다.

#### 채우기

| 조명·엔진 | 이력 | 정렬 | 이웃 마스크 | 시야 안 | 혼합 재료 | 비정렬 | 대형 정렬 |
|---|---|---:|---:|---:|---:|---:|---:|
| 바닐라 | MEMORY | 19.1 / 1,293.0 | 12.7 / 1,346.8 | 15.7 / 1,096.9 | 9.53 / 1,735.7 | 15.8 / 1,491.2 | 22.9 / 2,744.6 |
| 바닐라 | HYBRID | 17.6 / 1,200.8 | 12.2 / 1,348.9 | 14.4 / 1,009.8 | 18.9 / 1,711.5 | 16.4 / 1,468.7 | 18.4 / 2,537.3 |
| 바닐라 | DISK | 20.2 / 1,200.0 | 12.3 / 1,334.2 | 15.9 / 1,078.4 | 8.86 / 1,806.0 | 18.1 / 1,546.0 | 19.2 / 2,756.7 |
| ScalableLux | MEMORY | 60.5 / 880.4 | 48.7 / 1,040.6 | 46.1 / 871.4 | 54.1 / 1,692.8 | 64.1 / 1,454.6 | 54.1 / 1,868.2 |
| ScalableLux | HYBRID | 62.7 / 891.4 | 49.0 / 1,042.0 | 53.6 / 866.9 | 50.9 / 1,666.2 | 73.0 / 1,546.8 | 63.5 / 1,847.8 |
| ScalableLux | DISK | 63.5 / 889.8 | 66.1 / 961.4 | 63.2 / 863.4 | 55.3 / 1,789.8 | 77.8 / 1,599.5 | 74.5 / 1,856.5 |
| Moonrise | MEMORY | 4.27 / 308.1 | 6.67 / 415.6 | 6.17 / 666.1 | 6.94 / 1,080.1 | 7.11 / 935.0 | 10.5 / 1,140.9 |
| Moonrise | HYBRID | 5.19 / 340.3 | 3.71 / 371.9 | 7.46 / 645.2 | 7.99 / 1,109.6 | 5.17 / 911.9 | 5.63 / 1,121.9 |
| Moonrise | DISK | 5.64 / 294.7 | 5.08 / 363.3 | 7.24 / 666.2 | 5.14 / 1,277.3 | 10.0 / 938.8 | 7.82 / 1,146.1 |
| Paper + FAWE | 디스크 | 15.0 / 293.5 | 17.8 / 389.6 | 19.0 / 245.7 | 15.6 / 539.4 | 25.9 / 275.2 | 34.7 / 566.5 |

#### 실행 취소

| 조명·엔진 | 이력 | 정렬 | 이웃 마스크 | 시야 안 | 혼합 재료 | 비정렬 | 대형 정렬 |
|---|---|---:|---:|---:|---:|---:|---:|
| 바닐라 | MEMORY | 6.81 / 348.6 | 6.21 / 301.1 | 10.6 / 598.0 | 6.11 / 649.5 | 13.9 / 1,348.9 | 11.9 / 1,073.8 |
| 바닐라 | HYBRID | 6.62 / 309.4 | 6.35 / 269.3 | 6.13 / 619.5 | 6.14 / 620.7 | 15.2 / 1,185.2 | 11.5 / 1,077.8 |
| 바닐라 | DISK | 6.59 / 391.1 | 6.48 / 254.0 | 6.07 / 615.3 | 8.23 / 659.4 | 15.8 / 1,345.7 | 14.3 / 1,111.1 |
| ScalableLux | MEMORY | 54.7 / 923.0 | 40.6 / 911.8 | 44.9 / 918.7 | 49.5 / 1,003.8 | 56.8 / 1,516.6 | 57.2 / 2,010.9 |
| ScalableLux | HYBRID | 54.8 / 923.3 | 45.6 / 943.3 | 48.1 / 916.2 | 48.5 / 1,042.5 | 57.8 / 1,500.7 | 58.1 / 2,033.3 |
| ScalableLux | DISK | 53.6 / 1,007.1 | 52.7 / 934.2 | 55.3 / 931.5 | 69.0 / 1,183.5 | 61.4 / 1,570.9 | 76.9 / 2,066.2 |
| Moonrise | MEMORY | 8.18 / 398.9 | 5.22 / 386.1 | 7.53 / 642.5 | 7.98 / 648.8 | 7.13 / 859.9 | 4.96 / 1,098.0 |
| Moonrise | HYBRID | 5.11 / 367.7 | 4.01 / 331.1 | 4.93 / 617.8 | 5.05 / 629.3 | 4.85 / 881.0 | 8.09 / 1,085.5 |
| Moonrise | DISK | 4.80 / 372.7 | 3.90 / 337.3 | 8.35 / 639.2 | 7.67 / 655.6 | 6.68 / 912.3 | 6.43 / 1,103.5 |
| Paper + FAWE | 디스크 | 13.6 / 386.9 | 18.1 / 360.6 | 21.2 / 362.7 | 15.6 / 401.2 | 22.4 / 342.2 | 28.3 / 799.5 |

### 측정 기준

- 표본 일치는 표본 블록이 기대값에 도달한 시점이다. 완료 시간은 서버의 작업·조명·전송 안정 조건으로 측정했다. 처리량은 대상 블록 수를 완료 시간으로 나눈 값이다.
- MSPT는 서버가 한 틱을 처리한 시간이고, 틱 간격은 연속한 틱 종료 사이의 경과 시간이다. JVM 사용 힙은 안정 시점에 측정했다.
- 네트워크는 봇이 받은 패킷이다. 카운터 초기화부터 서버 상태 확인 후 0.5초까지 집계했다. 월드 패킷은 청크·섹션·블록·조명 패킷의 합이다.
- CPU·I/O는 명령 전송 직전부터 안정 상태를 폴링으로 확인할 때까지 서버 프로세스 카운터의 차이다. CPU 사용률 100%는 논리 코어 하나다. RSS는 물리 메모리 사용량이며 최댓값은 약 250ms 간격의 관측값이다. I/O에는 파일과 장치 등 운영체제가 집계한 프로세스 I/O가 포함된다.
- 대시(—)는 해당 관측값이 없음을 뜻한다. FAWE는 전송 대기열 안정 시점을 제공하지 않는다. 월드 패킷이 없는 회차는 마지막 패킷 시점의 중앙값에서 제외하고 유효 회차 수를 표시했다.
- 계측은 두 구현에 동일하게 적용했다. Paper + FAWE는 같은 세 회차의 결과를 한 번만 기재했다.
- 완료는 연속 안정 구간의 시작 시점이며 확인 종료에는 안정 판정에 필요한 관측 틱이 포함된다. 조명 이후 지연은 회차마다 완료에서 조명 안정 시점을 뺀 값이다. 대기열별 시점은 작업 시작 기준이며 합산할 수 없다.
- 시작·최대·완료 힙은 JVM 사용량이며 최대는 틱 단위 관측치다. 할당량은 JVM 전체 스레드 누계 차이로, 다른 서버 작업도 포함한다. 별도 강제 GC 실험과 구분한다.
- 상세 표의 상자 쓰기부터 마지막 행까지는 누적 ms다. 메서드 진입부터 반환까지의 경과 시간이라 하위 호출과 내부 대기가 포함되고 워커끼리 겹친다. 쓰기 대기는 청크별 제출부터 실행 시작까지 합산하므로 실제 경과 시간보다 길 수 있다.
- 전송 처리에는 패킷 생성과 전송 요청이 포함된다. 네트워크 스레드의 실제 직렬화·압축·소켓 대기는 분리하지 못했다. 수신 시각은 클라이언트 렌더링 완료 시각이 아니다.
- ScalableLux의 동기 호출은 호출자 대기를 포함한다. Moonrise는 제출 시간만 계측했다. 공통 전송 한도는 틱당 16청크·추정 256 KiB이며 조명 대기는 최대 6틱이다.

### 작업별 처리 방법

같은 조명 환경에서 이력 3종 × 3회, 총 9개의 중앙값이다. 단위는 ms, 할당량은 MiB, 전송량은 KiB다. 세 번씩 측정했으므로 작은 차이와 간헐적인 지연은 변동 가능성이 있다.

#### 바닐라

| 방법 | 작업 | 완료 | 조명 이후 | 평균 MSPT | P99 | 최대 MSPT | 최대 간격 | 할당 | GC | 전송 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 셀별 검사 | 정렬 채우기 | 450.0 | 0.0 | 15.1 | 29.0 | 29.0 | 71.2 | 213.1 | 0.0 | 0.2 |
| 팔레트 집계 | 정렬 채우기 | 1,238.7 | 0.0 | 7.4 | 19.1 | 19.1 | 64.3 | 631.6 | 0.0 | 0.2 |
| 셀별 검사 | 정렬 취소 | 342.5 | 0.0 | 6.2 | 10.4 | 10.4 | 55.8 | 29.7 | 0.0 | 0.4 |
| 팔레트 집계 | 정렬 취소 | 348.6 | 0.0 | 4.4 | 6.6 | 6.6 | 53.3 | 29.4 | 0.0 | 0.3 |
| 셀별 검사 | 이웃 마스크 채우기 | 470.9 | 0.0 | 8.1 | 19.1 | 19.1 | 62.4 | 108.4 | 0.0 | 0.2 |
| 팔레트 집계 | 이웃 마스크 채우기 | 1,346.8 | 0.0 | 4.8 | 12.3 | 12.3 | 57.8 | 549.9 | 0.0 | 0.3 |
| 셀별 검사 | 이웃 마스크 취소 | 293.6 | 0.0 | 11.1 | 24.2 | 24.2 | 68.8 | 92.1 | 0.0 | 0.3 |
| 팔레트 집계 | 이웃 마스크 취소 | 265.1 | 0.0 | 4.1 | 6.3 | 6.3 | 52.8 | 26.1 | 0.0 | 0.3 |
| 셀별 검사 | 시야 안 채우기 | 664.8 | 299.2 | 6.6 | 13.6 | 13.6 | 59.4 | 95.8 | 0.0 | 659.7 |
| 팔레트 집계 | 시야 안 채우기 | 1,078.4 | 0.0 | 5.0 | 15.7 | 15.7 | 58.8 | 541.1 | 0.0 | 669.5 |
| 셀별 검사 | 시야 안 취소 | 635.5 | 347.3 | 6.1 | 11.5 | 11.5 | 58.0 | 46.3 | 0.0 | 682.8 |
| 팔레트 집계 | 시야 안 취소 | 615.6 | 347.8 | 4.3 | 6.8 | 6.8 | 53.3 | 46.0 | 0.0 | 684.0 |
| 셀별 검사 | 혼합 재료 채우기 | 3,019.2 | 0.0 | 6.0 | 15.1 | 15.1 | 69.7 | 793.6 | 0.0 | 1,368.1 |
| 팔레트 집계 | 혼합 재료 채우기 | 1,735.7 | 0.0 | 4.6 | 12.9 | 12.9 | 64.1 | 564.3 | 0.0 | 1,363.5 |
| 셀별 검사 | 혼합 재료 취소 | 731.9 | 0.0 | 6.0 | 11.4 | 11.4 | 55.5 | 60.8 | 0.0 | 684.2 |
| 팔레트 집계 | 혼합 재료 취소 | 649.2 | 199.4 | 4.2 | 6.7 | 6.7 | 53.5 | 48.4 | 0.0 | 680.5 |
| 셀별 검사 | 비정렬 채우기 | 2,478.8 | 0.0 | 7.2 | 25.3 | 25.3 | 72.3 | 727.6 | 0.0 | 1,138.8 |
| 팔레트 집계 | 비정렬 채우기 | 1,498.2 | 0.0 | 5.6 | 16.9 | 16.9 | 61.1 | 660.9 | 0.0 | 1,146.3 |
| 셀별 검사 | 비정렬 취소 | 2,389.0 | 0.0 | 7.1 | 35.1 | 35.1 | 74.6 | 574.9 | 0.0 | 1,339.2 |
| 팔레트 집계 | 비정렬 취소 | 1,305.1 | 0.0 | 4.7 | 15.2 | 15.2 | 55.2 | 556.0 | 0.0 | 1,180.4 |
| 셀별 검사 | 대형 정렬 채우기 | 1,138.1 | 449.3 | 11.2 | 31.1 | 31.1 | 72.8 | 266.7 | 0.0 | 1,567.4 |
| 팔레트 집계 | 대형 정렬 채우기 | 2,744.6 | 0.0 | 5.7 | 18.7 | 18.7 | 65.3 | 1,150.5 | 0.0 | 1,594.9 |
| 셀별 검사 | 대형 정렬 취소 | 1,112.4 | 448.7 | 6.4 | 16.7 | 16.7 | 60.5 | 96.3 | 0.0 | 1,621.7 |
| 팔레트 집계 | 대형 정렬 취소 | 1,077.8 | 449.4 | 4.8 | 12.5 | 12.5 | 57.8 | 119.7 | 0.0 | 1,611.3 |

#### Moonrise

| 방법 | 작업 | 완료 | 조명 이후 | 평균 MSPT | P99 | 최대 MSPT | 최대 간격 | 할당 | GC | 전송 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 셀별 검사 | 정렬 채우기 | 325.2 | 0.0 | 3.0 | 4.7 | 4.7 | 56.1 | 15.8 | 0.0 | 2.0 |
| 팔레트 집계 | 정렬 채우기 | 308.1 | 0.0 | 3.0 | 5.2 | 5.2 | 52.5 | 15.4 | 0.0 | 1.8 |
| 셀별 검사 | 정렬 취소 | 444.5 | 0.0 | 3.2 | 6.8 | 6.8 | 56.5 | 34.8 | 0.0 | 2.2 |
| 팔레트 집계 | 정렬 취소 | 376.5 | 0.0 | 2.9 | 5.1 | 5.1 | 55.2 | 28.1 | 0.0 | 2.1 |
| 셀별 검사 | 이웃 마스크 채우기 | 411.1 | 0.0 | 3.3 | 6.5 | 6.5 | 53.7 | 27.4 | 0.0 | 2.0 |
| 팔레트 집계 | 이웃 마스크 채우기 | 371.9 | 0.0 | 2.9 | 5.0 | 5.0 | 52.3 | 26.1 | 0.0 | 2.0 |
| 셀별 검사 | 이웃 마스크 취소 | 384.9 | 0.0 | 2.9 | 4.3 | 4.3 | 54.9 | 31.7 | 0.0 | 2.1 |
| 팔레트 집계 | 이웃 마스크 취소 | 337.3 | 0.0 | 2.8 | 4.0 | 4.0 | 51.9 | 27.9 | 0.0 | 2.1 |
| 셀별 검사 | 시야 안 채우기 | 673.2 | 346.8 | 3.5 | 7.5 | 7.5 | 56.7 | 37.4 | 0.0 | 740.9 |
| 팔레트 집계 | 시야 안 채우기 | 666.1 | 345.9 | 3.3 | 7.2 | 7.2 | 54.5 | 36.8 | 0.0 | 741.5 |
| 셀별 검사 | 시야 안 취소 | 636.2 | 248.2 | 3.4 | 5.2 | 5.2 | 56.9 | 52.8 | 0.0 | 825.6 |
| 팔레트 집계 | 시야 안 취소 | 642.0 | 296.9 | 3.2 | 5.9 | 5.9 | 53.9 | 49.3 | 0.0 | 828.4 |
| 셀별 검사 | 혼합 재료 채우기 | 1,322.3 | 0.0 | 3.5 | 9.3 | 9.3 | 61.4 | 204.4 | 0.0 | 1,473.5 |
| 팔레트 집계 | 혼합 재료 채우기 | 1,109.6 | 0.0 | 3.1 | 7.0 | 7.0 | 61.4 | 154.0 | 0.0 | 1,471.4 |
| 셀별 검사 | 혼합 재료 취소 | 648.6 | 200.1 | 3.2 | 5.2 | 5.2 | 53.0 | 60.8 | 0.0 | 820.8 |
| 팔레트 집계 | 혼합 재료 취소 | 648.8 | 198.9 | 3.3 | 7.7 | 7.7 | 54.0 | 56.8 | 0.0 | 819.0 |
| 셀별 검사 | 비정렬 채우기 | 936.9 | 156.3 | 3.6 | 7.1 | 7.1 | 63.6 | 95.2 | 0.0 | 1,312.2 |
| 팔레트 집계 | 비정렬 채우기 | 933.2 | 343.5 | 3.1 | 7.0 | 7.0 | 55.9 | 68.1 | 0.0 | 1,290.6 |
| 셀별 검사 | 비정렬 취소 | 894.3 | 246.7 | 3.6 | 7.3 | 7.3 | 56.0 | 79.4 | 0.0 | 1,375.0 |
| 팔레트 집계 | 비정렬 취소 | 884.4 | 350.6 | 3.2 | 6.4 | 6.4 | 54.3 | 73.9 | 0.0 | 1,394.1 |
| 셀별 검사 | 대형 정렬 채우기 | 1,144.9 | 699.0 | 3.8 | 8.8 | 8.8 | 62.4 | 71.3 | 0.0 | 1,689.0 |
| 팔레트 집계 | 대형 정렬 채우기 | 1,133.9 | 747.6 | 3.3 | 7.5 | 7.5 | 53.8 | 70.7 | 0.0 | 1,688.8 |
| 셀별 검사 | 대형 정렬 취소 | 1,089.8 | 398.8 | 3.5 | 8.5 | 8.5 | 55.3 | 115.3 | 0.0 | 1,909.3 |
| 팔레트 집계 | 대형 정렬 취소 | 1,098.0 | 499.7 | 3.3 | 6.7 | 6.7 | 54.0 | 105.8 | 0.0 | 1,921.2 |

#### ScalableLux

| 방법 | 작업 | 완료 | 조명 이후 | 평균 MSPT | P99 | 최대 MSPT | 최대 간격 | 할당 | GC | 전송 |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 셀별 검사 | 정렬 채우기 | 892.7 | 0.0 | 31.0 | 67.0 | 67.0 | 110.9 | 168.7 | 0.0 | 0.1 |
| 팔레트 집계 | 정렬 채우기 | 889.8 | 0.0 | 26.1 | 60.8 | 60.8 | 104.7 | 168.7 | 0.0 | 0.2 |
| 셀별 검사 | 정렬 취소 | 1,021.4 | 0.0 | 30.1 | 60.1 | 60.1 | 98.2 | 60.8 | 0.0 | 0.4 |
| 팔레트 집계 | 정렬 취소 | 923.3 | 0.0 | 27.0 | 54.7 | 54.7 | 83.6 | 60.8 | 0.0 | 0.4 |
| 셀별 검사 | 이웃 마스크 채우기 | 984.1 | 0.0 | 26.6 | 58.5 | 58.5 | 96.0 | 73.7 | 0.0 | 0.3 |
| 팔레트 집계 | 이웃 마스크 채우기 | 992.9 | 0.0 | 22.8 | 49.4 | 49.4 | 88.3 | 67.8 | 0.0 | 0.2 |
| 셀별 검사 | 이웃 마스크 취소 | 970.7 | 0.0 | 31.1 | 59.9 | 59.9 | 96.5 | 59.7 | 0.0 | 0.4 |
| 팔레트 집계 | 이웃 마스크 취소 | 934.2 | 0.0 | 24.0 | 45.6 | 45.6 | 85.4 | 56.8 | 0.0 | 0.3 |
| 셀별 검사 | 시야 안 채우기 | 876.3 | 0.0 | 25.5 | 52.7 | 52.7 | 92.2 | 75.7 | 0.0 | 638.9 |
| 팔레트 집계 | 시야 안 채우기 | 866.9 | 0.0 | 23.4 | 53.6 | 53.6 | 88.2 | 67.7 | 0.0 | 639.1 |
| 셀별 검사 | 시야 안 취소 | 952.9 | 0.0 | 29.6 | 56.4 | 56.4 | 85.9 | 69.7 | 0.0 | 660.8 |
| 팔레트 집계 | 시야 안 취소 | 918.7 | 0.0 | 25.1 | 52.0 | 52.0 | 86.6 | 66.3 | 0.0 | 661.1 |
| 셀별 검사 | 혼합 재료 채우기 | 1,858.5 | 0.0 | 18.4 | 58.3 | 58.3 | 102.9 | 211.9 | 0.0 | 1,356.2 |
| 팔레트 집계 | 혼합 재료 채우기 | 1,692.8 | 0.0 | 17.4 | 53.5 | 53.5 | 96.8 | 158.7 | 0.0 | 1,356.4 |
| 셀별 검사 | 혼합 재료 취소 | 1,078.9 | 0.0 | 26.9 | 60.8 | 60.8 | 95.0 | 83.4 | 0.0 | 655.8 |
| 팔레트 집계 | 혼합 재료 취소 | 1,047.1 | 0.0 | 24.4 | 63.7 | 63.7 | 87.0 | 78.0 | 0.0 | 658.8 |
| 셀별 검사 | 비정렬 채우기 | 1,685.9 | 0.0 | 35.5 | 81.2 | 81.2 | 131.5 | 207.2 | 0.0 | 1,127.3 |
| 팔레트 집계 | 비정렬 채우기 | 1,514.8 | 0.0 | 32.4 | 71.1 | 71.1 | 94.4 | 185.2 | 0.0 | 1,124.3 |
| 셀별 검사 | 비정렬 취소 | 1,644.8 | 0.0 | 33.0 | 70.3 | 70.3 | 91.7 | 186.2 | 0.0 | 1,122.8 |
| 팔레트 집계 | 비정렬 취소 | 1,534.4 | 0.0 | 29.4 | 61.3 | 61.3 | 85.9 | 130.5 | 0.0 | 1,123.6 |
| 셀별 검사 | 대형 정렬 채우기 | 1,885.0 | 0.0 | 28.8 | 65.8 | 65.8 | 110.0 | 246.6 | 0.0 | 1,566.5 |
| 팔레트 집계 | 대형 정렬 채우기 | 1,862.9 | 0.0 | 26.2 | 61.1 | 61.1 | 107.0 | 243.6 | 0.0 | 1,566.3 |
| 셀별 검사 | 대형 정렬 취소 | 2,093.4 | 0.0 | 36.8 | 72.6 | 72.6 | 96.0 | 276.0 | 0.0 | 1,569.5 |
| 팔레트 집계 | 대형 정렬 취소 | 2,053.1 | 0.0 | 32.6 | 66.2 | 66.2 | 88.9 | 167.9 | 0.0 | 1,570.0 |

### 자원 사용과 이력 모드

조명별 108개 측정 구간에서 할당량·GC·수신량은 합계, 최대 관측 힙과 최대 틱 간격은 전체 최댓값이다. 다른 서버 작업과 이전 작업의 잔여 힙도 포함한다.

| 방법 | 조명 | 할당 (MiB) | GC 횟수 | GC 시간 (ms) | 수신 (MiB) | 최대 관측 힙 (MiB) | 최대 간격 (ms) |
|---|---|---:|---:|---:|---:|---:|---:|
| 셀별 검사 | 바닐라 | 30,181 | 13 | 183 | 79.81 | 5,249 | 141.23 |
| 팔레트 집계 | 바닐라 | 46,300 | 10 | 114 | 78.53 | 6,258 | 81.95 |
| 셀별 검사 | ScalableLux | 15,786 | 18 | 266 | 76.46 | 3,599 | 185.67 |
| 팔레트 집계 | ScalableLux | 14,642 | 10 | 116 | 76.46 | 2,852 | 164.37 |
| 셀별 검사 | Moonrise | 7,462 | 20 | 224 | 89.23 | 1,288 | 134.50 |
| 팔레트 집계 | Moonrise | 6,436 | 14 | 154 | 89.30 | 1,906 | 111.08 |

작업별 완료 시간 중앙값 12개의 합(ms)이다. 각 이력 모드에서 개선 방향이 일관되는지 비교하기 위한 값이며 연속 편집의 경과 시간을 뜻하지 않는다.

| 방법 | 조명 | MEMORY | HYBRID | DISK |
|---|---|---:|---:|---:|
| 셀별 검사 | 바닐라 | 13,583 | 13,675 | 15,408 |
| 팔레트 집계 | 바닐라 | 14,028 | 13,359 | 14,098 |
| 셀별 검사 | ScalableLux | 15,719 | 15,925 | 16,301 |
| 팔레트 집계 | ScalableLux | 15,093 | 15,220 | 15,654 |
| 셀별 검사 | Moonrise | 8,851 | 8,847 | 9,207 |
| 팔레트 집계 | Moonrise | 8,580 | 8,413 | 8,707 |

<details>
<summary>강제 GC 후 유지 힙 별도 실험 (MiB)</summary>

DISK에서 조명별로 한 번씩 별도 실행했다. 각 작업 직전과 전수 검사 직후에 강제 GC를 실행해 JVM 전체 사용 힙을 읽었다. 각 칸은 시작/종료 순이다. 월드·캐시·다른 작업도 포함하므로 편집 객체만의 유지량이나 누수로 해석할 수 없다.

| 방법 | 작업 | 바닐라 | Moonrise | ScalableLux |
|---|---|---:|---:|---:|
| 셀별 검사 | 정렬 채우기 | 305.6/314.1 | 320.2/322.4 | 313.1/308.9 |
| 팔레트 집계 | 정렬 채우기 | 306.0/307.7 | 320.4/321.4 | 343.3/312.6 |
| 셀별 검사 | 정렬 취소 | 308.2/311.0 | 320.9/322.0 | 307.0/306.4 |
| 팔레트 집계 | 정렬 취소 | 313.8/303.1 | 322.4/320.8 | 318.5/308.0 |
| 셀별 검사 | 이웃 마스크 채우기 | 355.0/311.7 | 321.9/321.4 | 361.0/308.2 |
| 팔레트 집계 | 이웃 마스크 채우기 | 304.6/309.9 | 320.2/321.6 | 411.3/308.9 |
| 셀별 검사 | 이웃 마스크 취소 | 305.6/311.0 | 320.8/320.9 | 308.2/311.5 |
| 팔레트 집계 | 이웃 마스크 취소 | 306.6/304.7 | 321.0/322.0 | 307.7/309.8 |
| 셀별 검사 | 시야 안 채우기 | 325.8/323.5 | 333.4/332.7 | 321.7/334.9 |
| 팔레트 집계 | 시야 안 채우기 | 322.9/324.5 | 332.7/333.6 | 320.2/319.8 |
| 셀별 검사 | 시야 안 취소 | 361.8/330.4 | 334.2/333.8 | 322.2/321.4 |
| 팔레트 집계 | 시야 안 취소 | 322.7/321.3 | 333.5/333.4 | 323.1/322.7 |
| 셀별 검사 | 혼합 재료 채우기 | 332.4/329.8 | 332.3/339.0 | 321.5/325.6 |
| 팔레트 집계 | 혼합 재료 채우기 | 319.5/329.1 | 333.1/337.4 | 318.8/389.1 |
| 셀별 검사 | 혼합 재료 취소 | 329.9/330.8 | 336.5/334.0 | 335.6/323.0 |
| 팔레트 집계 | 혼합 재료 취소 | 333.2/322.1 | 339.5/334.9 | 328.0/321.9 |
| 셀별 검사 | 비정렬 채우기 | 353.3/326.1 | 333.8/335.3 | 321.4/324.9 |
| 팔레트 집계 | 비정렬 채우기 | 323.9/326.5 | 334.6/335.5 | 318.9/327.7 |
| 셀별 검사 | 비정렬 취소 | 333.3/346.8 | 335.4/333.6 | 328.1/360.3 |
| 팔레트 집계 | 비정렬 취소 | 330.6/320.2 | 335.7/333.5 | 321.7/321.6 |
| 셀별 검사 | 대형 정렬 채우기 | 323.9/329.8 | 333.7/334.0 | 348.7/324.3 |
| 팔레트 집계 | 대형 정렬 채우기 | 417.2/326.9 | 333.6/335.3 | 326.8/320.2 |
| 셀별 검사 | 대형 정렬 취소 | 373.9/332.8 | 335.8/334.2 | 345.4/360.2 |
| 팔레트 집계 | 대형 정렬 취소 | 327.0/322.7 | 333.9/335.2 | 321.5/364.4 |

</details>

### 작업별 전체 지표

열 이름의 M·H·D는 이력 모드 MEMORY·HYBRID·DISK다. 표를 펼치면 같은 작업의 10개 환경을 비교할 수 있다.

<details>
<summary>정렬 채우기</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 104.6 | 108.3 | 114.3 | 144.4 | 147.4 | 146.6 | 67.1 | 94.5 | 87.6 | 37.5 |
| 완료 (ms) | 1,293.0 | 1,200.8 | 1,200.0 | 880.4 | 891.4 | 889.8 | 308.1 | 340.3 | 294.7 | 293.5 |
| 표본 일치까지 (틱) | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 1 |
| P99 MSPT (ms) | 19.1 | 17.6 | 20.2 | 60.5 | 62.7 | 63.5 | 4.27 | 5.19 | 5.64 | 15.0 |
| 표본 일치까지 최대 MSPT (ms) | 18.4 | 16.9 | 19.3 | 60.5 | 62.7 | 63.5 | 4.25 | 4.58 | 4.80 | 6.34 |
| 완료까지 최대 MSPT (ms) | 19.1 | 17.6 | 20.2 | 60.5 | 62.7 | 63.5 | 4.27 | 5.19 | 5.64 | 15.0 |
| 표본 일치까지 최대 틱 간격 (ms) | 65.4 | 62.7 | 64.7 | 103.1 | 106.0 | 105.7 | 48.5 | 50.6 | 52.1 | 37.5 |
| 완료까지 최대 틱 간격 (ms) | 65.4 | 62.7 | 64.7 | 103.1 | 106.0 | 105.7 | 52.2 | 53.3 | 52.4 | 73.6 |
| 작업 대기열 안정 (ms) | 104.6 | 108.3 | 114.3 | 144.4 | 147.4 | 146.6 | 67.1 | 94.5 | 87.6 | 293.5 |
| 조명 안정 (ms) | 1,293.0 | 1,200.8 | 1,200.0 | 880.4 | 891.4 | 889.8 | 308.1 | 340.3 | 294.7 | 37.5 |
| 전송 대기열 안정 (ms) | 104.6 | 108.3 | 114.3 | 144.4 | 147.4 | 146.6 | 67.1 | 94.5 | 87.6 | — |
| 대상 블록 처리량 (백만 블록/s) | 3.17 | 3.41 | 3.41 | 4.65 | 4.60 | 4.60 | 13.30 | 12.04 | 13.90 | 13.95 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 3,256.0 | 2,322.0 | 2,212.0 | 1,675.0 | 1,794.0 | 1,041.0 | 878.0 | 766.0 | 1,046.0 | 1,358.0 |
| 프로세스 관측 구간 (ms) | 1,761.9 | 1,768.8 | 1,782.4 | 1,328.0 | 1,350.1 | 1,342.0 | 758.3 | 1,005.4 | 754.8 | 754.2 |
| 사용자 CPU 시간 (ms) | 2,406.2 | 2,281.2 | 2,312.5 | 1,484.4 | 1,281.2 | 1,515.6 | 390.6 | 500.0 | 687.5 | 656.2 |
| 커널 CPU 시간 (ms) | 250.0 | 296.9 | 187.5 | 109.4 | 109.4 | 140.6 | 31.2 | 78.1 | 93.8 | 156.2 |
| 평균 CPU 사용률 (%, 코어 기준) | 150.3 | 128.3 | 136.7 | 102.9 | 103.8 | 125.7 | 51.5 | 57.5 | 90.0 | 111.7 |
| 시작 RSS (MiB) | 2,921.0 | 2,745.0 | 2,990.4 | 2,003.9 | 2,123.6 | 1,683.0 | 1,583.4 | 1,588.4 | 1,558.2 | 2,137.1 |
| 종료 RSS (MiB) | 3,537.4 | 3,189.3 | 3,380.6 | 2,095.1 | 2,291.7 | 1,714.0 | 1,583.5 | 1,588.7 | 1,558.7 | 2,137.6 |
| 관측 최대 RSS (MiB) | 3,537.4 | 3,189.3 | 3,380.7 | 2,095.1 | 2,291.7 | 1,714.0 | 1,583.5 | 1,588.7 | 1,558.7 | 2,137.6 |
| 프로세스 읽기 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 16 |
| 프로세스 쓰기 횟수 | 342 | 344 | 360 | 272 | 272 | 274 | 0 | 0 | 2 | 21 |
| 프로세스 쓰기 (B) | 2,836,822 | 2,853,308 | 2,858,062 | 2,238,876 | 2,238,953 | 2,241,633 | 0 | 0 | 2,861 | 30,073 |
| 봇 수신 전송량 (B) | 223 | 242 | 242 | 216 | 216 | 150 | 1,650 | 1,991 | 1,743 | 169 |
| 압축 해제 후 수신량 (B) | 199 | 216 | 216 | 194 | 194 | 140 | 1,544 | 1,863 | 1,631 | 358 |
| 전체 수신 패킷 | 12 | 13 | 13 | 11 | 11 | 5 | 53 | 64 | 56 | 2 |
| 월드 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | — | — | — | — | — | — | — | — | — | 426.9 (1/3) |
| 평균 MSPT (ms) | 7.39 | 7.29 | 7.45 | 25.6 | 26.9 | 29.0 | 2.99 | 2.97 | 3.04 | 3.96 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.1 | 50.0 | 49.9 | 49.9 | 49.9 | 50.0 | 49.9 |
| 관측 틱 수 | 35.0 | 33.0 | 33.0 | 26.0 | 26.0 | 26.0 | 16.0 | 16.0 | 15.0 | 15.0 |
| 안정 확인 종료 (ms) | 1,740.9 | 1,652.6 | 1,649.8 | 1,291.5 | 1,285.9 | 1,286.2 | 757.2 | 790.3 | 744.3 | 730.0 |
| 시작 사용 힙 (MiB) | 2,562.0 | 1,636.0 | 2,622.0 | 1,507.0 | 1,624.0 | 873.0 | 862.0 | 751.0 | 1,030.0 | 1,279.0 |
| 관측 최대 사용 힙 (MiB) | 3,256.0 | 2,322.0 | 2,740.0 | 1,675.0 | 1,794.0 | 1,041.0 | 878.0 | 766.0 | 1,046.0 | 1,358.0 |
| 전체 스레드 할당량 (MiB) | 642.3 | 614.9 | 643.4 | 169.0 | 168.5 | 168.7 | 15.0 | 15.5 | 15.4 | 78.9 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 247.5 |
| 상자 쓰기 | 9.40 | 8.31 | 9.91 | 5.97 | 7.71 | 7.28 | 8.33 | 6.85 | 7.15 | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.02 | 0.01 | 0.02 | 0.02 | 0.02 | 0.02 | 0.03 | 0.02 | 0.02 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | 0.61 | 0.70 | 0.61 | 0.61 | 0.76 | 0.70 | 0.85 | 0.66 | 0.60 | — |
| 이력 직렬화 | — | — | 4.06 | — | — | 5.38 | — | — | 7.42 | — |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.27 | 0.16 | 0.28 | 0.06 | 0.07 | 0.07 | 0.06 | 0.04 | 0.04 | — |
| 벌크 하늘광 제출 | 2.48 | 2.91 | 2.86 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.65 | 0.50 | 0.65 | — |
| ScalableLux 동기 갱신 | — | — | — | 429.9 | 443.1 | 515.7 | — | — | — | — |
| 틱별 전송 처리 | 0.33 | 0.33 | 0.34 | 0.35 | 0.45 | 0.30 | 0.40 | 0.41 | 0.47 | — |
| 청크별 전송 처리 | — | — | — | — | — | — | — | — | — | — |
| 청크 패킷 생성 | — | — | — | — | — | — | — | — | — | — |
| 청크 패킷 전송 요청 | — | — | — | — | — | — | — | — | — | — |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 108.1 | 94.9 | 104.1 | 134.9 | 148.8 | 154.8 | 84.6 | 74.4 | 78.1 |
| 완료 (ms) | 493.2 | 390.1 | 457.4 | 864.9 | 902.4 | 892.7 | 323.5 | 325.2 | 326.4 |
| 표본 일치까지 (틱) | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| P99 MSPT (ms) | 34.3 | 26.5 | 29.0 | 66.5 | 66.3 | 72.4 | 6.56 | 10.1 | 4.15 |
| 표본 일치까지 최대 MSPT (ms) | 29.4 | 21.9 | 29.0 | 65.9 | 66.3 | 72.4 | 4.78 | 4.52 | 3.87 |
| 완료까지 최대 MSPT (ms) | 34.3 | 26.5 | 29.0 | 66.5 | 66.3 | 72.4 | 6.56 | 10.1 | 4.15 |
| 표본 일치까지 최대 틱 간격 (ms) | 72.8 | 67.7 | 74.1 | 109.0 | 106.9 | 118.2 | 51.7 | 55.1 | 52.0 |
| 완료까지 최대 틱 간격 (ms) | 72.8 | 67.7 | 74.1 | 109.0 | 106.9 | 118.2 | 55.4 | 57.5 | 52.4 |
| 작업 대기열 안정 (ms) | 108.1 | 94.9 | 104.1 | 134.9 | 148.8 | 154.8 | 84.6 | 74.4 | 78.1 |
| 조명 안정 (ms) | 493.2 | 390.1 | 457.4 | 864.9 | 902.4 | 892.7 | 323.5 | 325.2 | 326.4 |
| 전송 대기열 안정 (ms) | 108.1 | 94.9 | 104.1 | 134.9 | 148.8 | 154.8 | 84.6 | 74.4 | 78.1 |
| 대상 블록 처리량 (백만 블록/s) | 8.30 | 10.50 | 8.95 | 4.74 | 4.54 | 4.59 | 12.66 | 12.59 | 12.55 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 2,882.0 | 1,396.0 | 1,549.0 | 1,240.0 | 1,265.0 | 1,651.0 | 787.0 | 798.0 | 750.0 |
| 프로세스 관측 구간 (ms) | 1,008.6 | 1,005.8 | 1,007.6 | 1,342.1 | 1,346.3 | 1,340.2 | 1,007.0 | 1,007.0 | 1,008.1 |
| 사용자 CPU 시간 (ms) | 1,671.9 | 1,406.2 | 1,953.1 | 1,671.9 | 1,484.4 | 1,421.9 | 593.8 | 312.5 | 750.0 |
| 커널 CPU 시간 (ms) | 343.8 | 171.9 | 343.8 | 125.0 | 109.4 | 187.5 | 46.9 | 62.5 | 62.5 |
| 평균 CPU 사용률 (%, 코어 기준) | 184.9 | 178.6 | 228.2 | 136.5 | 117.3 | 121.7 | 66.7 | 45.6 | 80.8 |
| 시작 RSS (MiB) | 2,988.3 | 2,196.3 | 2,824.5 | 1,566.5 | 1,703.1 | 1,966.1 | 1,562.6 | 1,588.9 | 1,577.5 |
| 종료 RSS (MiB) | 3,214.2 | 2,228.9 | 2,857.0 | 1,744.8 | 1,727.7 | 2,137.1 | 1,563.2 | 1,589.1 | 1,607.9 |
| 관측 최대 RSS (MiB) | 3,214.2 | 2,228.9 | 2,860.5 | 1,744.8 | 1,727.7 | 2,137.1 | 1,563.2 | 1,589.1 | 1,607.9 |
| 프로세스 읽기 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 프로세스 쓰기 횟수 | 362 | 342 | 344 | 272 | 272 | 274 | 0 | 0 | 2 |
| 프로세스 쓰기 (B) | 2,912,447 | 2,817,873 | 2,819,432 | 2,234,998 | 2,238,816 | 2,236,285 | 0 | 0 | 2,861 |
| 봇 수신 전송량 (B) | 197 | 197 | 150 | 150 | 150 | 183 | 1,991 | 1,991 | 2,010 |
| 압축 해제 후 수신량 (B) | 177 | 177 | 140 | 140 | 140 | 167 | 1,863 | 1,863 | 1,880 |
| 전체 수신 패킷 | 10 | 10 | 5 | 5 | 5 | 8 | 64 | 64 | 65 |
| 월드 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | — | — | — | — | — | — | 1,319.6 (1/3) | — | — |
| 평균 MSPT (ms) | 16.4 | 14.0 | 14.5 | 30.7 | 31.3 | 31.2 | 3.41 | 2.98 | 2.98 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 |
| 관측 틱 수 | 19.0 | 17.0 | 18.0 | 26.0 | 26.0 | 26.0 | 16.0 | 16.0 | 16.0 |
| 안정 확인 종료 (ms) | 928.2 | 823.2 | 891.4 | 1,279.5 | 1,285.2 | 1,289.0 | 768.5 | 773.9 | 775.9 |
| 시작 사용 힙 (MiB) | 2,639.0 | 1,154.0 | 1,311.0 | 1,088.0 | 1,095.0 | 1,479.0 | 771.0 | 782.0 | 771.0 |
| 관측 최대 사용 힙 (MiB) | 2,882.0 | 1,396.0 | 1,549.0 | 1,240.0 | 1,265.0 | 1,651.0 | 787.0 | 798.0 | 787.0 |
| 전체 스레드 할당량 (MiB) | 215.9 | 203.1 | 211.6 | 168.1 | 168.9 | 169.2 | 15.8 | 16.2 | 15.7 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 상자 쓰기 | 13.3 | 13.2 | 11.7 | 7.24 | 8.47 | 7.92 | 7.03 | 8.70 | 8.53 |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.03 | 0.02 | 0.03 | 0.02 | 0.02 | 0.02 | 0.03 | 0.02 | 0.02 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | 1.12 | 1.03 | 0.98 | 0.87 | 0.82 | 0.84 | 0.72 | 0.90 | 0.96 |
| 이력 직렬화 | — | — | 6.04 | — | — | 6.03 | — | — | 6.66 |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.02 | 0.02 | 0.02 | 0.06 | 0.09 | 0.08 | 0.04 | 0.05 | 0.05 |
| 벌크 하늘광 제출 | 3.54 | 3.11 | 4.45 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.56 | 0.51 | 0.58 |
| ScalableLux 동기 갱신 | — | — | — | 527.5 | 539.1 | 536.3 | — | — | — |
| 틱별 전송 처리 | 0.30 | 0.28 | 0.27 | 0.28 | 0.43 | 0.38 | 0.39 | 0.85 | 0.31 |
| 청크별 전송 처리 | — | — | — | — | — | — | — | — | — |
| 청크 패킷 생성 | — | — | — | — | — | — | — | — | — |
| 청크 패킷 전송 요청 | — | — | — | — | — | — | — | — | — |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — |

</details>

<details>
<summary>정렬 실행 취소</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 150.7 | 113.0 | 152.7 | 163.2 | 161.4 | 247.6 | 127.2 | 118.5 | 173.4 | 370.6 |
| 완료 (ms) | 348.6 | 309.4 | 391.1 | 923.0 | 923.3 | 1,007.1 | 398.9 | 367.7 | 372.7 | 386.9 |
| 표본 일치까지 (틱) | 3 | 3 | 3 | 3 | 3 | 5 | 3 | 3 | 4 | 8 |
| P99 MSPT (ms) | 6.81 | 6.62 | 6.59 | 54.7 | 54.8 | 53.6 | 8.18 | 5.11 | 4.80 | 13.6 |
| 표본 일치까지 최대 MSPT (ms) | 6.81 | 6.62 | 6.59 | 40.8 | 39.8 | 42.8 | 3.90 | 3.48 | 4.09 | 4.54 |
| 완료까지 최대 MSPT (ms) | 6.81 | 6.62 | 6.59 | 54.7 | 54.8 | 53.6 | 8.18 | 5.11 | 4.80 | 13.6 |
| 표본 일치까지 최대 틱 간격 (ms) | 53.0 | 51.9 | 52.2 | 82.7 | 83.6 | 88.4 | 52.0 | 50.3 | 53.0 | 53.5 |
| 완료까지 최대 틱 간격 (ms) | 53.9 | 53.4 | 53.2 | 82.7 | 83.6 | 88.4 | 56.4 | 52.4 | 55.2 | 71.4 |
| 작업 대기열 안정 (ms) | 150.7 | 113.0 | 152.7 | 163.2 | 161.4 | 247.6 | 127.2 | 118.5 | 173.4 | 370.6 |
| 조명 안정 (ms) | 348.6 | 309.4 | 391.1 | 923.0 | 923.3 | 1,007.1 | 398.9 | 367.7 | 372.7 | 386.9 |
| 전송 대기열 안정 (ms) | 150.7 | 113.0 | 152.7 | 163.2 | 161.4 | 247.6 | 127.2 | 118.5 | 173.4 | — |
| 대상 블록 처리량 (백만 블록/s) | 11.75 | 13.24 | 10.47 | 4.44 | 4.44 | 4.07 | 10.27 | 11.14 | 10.99 | 10.59 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 15.0 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 3,308.0 | 2,370.0 | 2,271.0 | 1,755.0 | 1,864.0 | 1,115.0 | 914.0 | 802.0 | 749.0 | 1,467.0 |
| 프로세스 관측 구간 (ms) | 1,005.1 | 1,004.6 | 1,004.2 | 1,525.1 | 1,515.2 | 1,562.9 | 1,006.2 | 1,005.9 | 1,006.3 | 1,005.9 |
| 사용자 CPU 시간 (ms) | 921.9 | 453.1 | 984.4 | 1,437.5 | 1,625.0 | 1,484.4 | 984.4 | 640.6 | 781.2 | 1,593.8 |
| 커널 CPU 시간 (ms) | 125.0 | 46.9 | 171.9 | 125.0 | 62.5 | 78.1 | 62.5 | 62.5 | 140.6 | 437.5 |
| 평균 CPU 사용률 (%, 코어 기준) | 103.8 | 49.8 | 115.2 | 106.2 | 111.4 | 100.0 | 107.2 | 73.0 | 91.4 | 206.6 |
| 시작 RSS (MiB) | 3,553.1 | 3,189.4 | 3,380.6 | 2,122.6 | 2,306.4 | 1,715.3 | 1,570.9 | 1,589.7 | 1,577.3 | 2,137.7 |
| 종료 RSS (MiB) | 3,583.6 | 3,194.1 | 3,385.1 | 2,219.7 | 2,365.6 | 1,742.7 | 1,572.2 | 1,566.8 | 1,611.2 | 2,168.2 |
| 관측 최대 RSS (MiB) | 3,585.6 | 3,194.1 | 3,387.5 | 2,219.7 | 2,365.6 | 1,744.3 | 1,572.2 | 1,589.9 | 1,611.2 | 2,168.2 |
| 프로세스 읽기 횟수 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 6 |
| 프로세스 읽기 (B) | 0 | 0 | 2,860 | 0 | 0 | 2,860 | 0 | 0 | 2,861 | 4,835 |
| 프로세스 쓰기 횟수 | 4 | 2 | 8 | 16 | 4 | 0 | 0 | 0 | 14 | 30 |
| 프로세스 쓰기 (B) | 36,970 | 16,510 | 74,366 | 145,850 | 37,093 | 0 | 0 | 0 | 1,514 | 50,384 |
| 봇 수신 전송량 (B) | 404 | 342 | 423 | 423 | 423 | 434 | 2,167 | 2,117 | 2,198 | 176 |
| 압축 해제 후 수신량 (B) | 376 | 314 | 393 | 393 | 393 | 402 | 2,029 | 1,983 | 2,062 | 364 |
| 전체 수신 패킷 | 14 | 14 | 15 | 15 | 15 | 16 | 68 | 67 | 68 | 3 |
| 월드 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 264.0 (1/3) | — | — | — | — | — | — | — | — | 419.8 (1/3) |
| 평균 MSPT (ms) | 4.40 | 4.46 | 4.08 | 25.6 | 27.9 | 27.0 | 3.28 | 2.89 | 2.85 | 3.77 |
| 평균 틱 간격 (ms) | 49.9 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 49.9 | 50.0 | 49.9 | 50.1 |
| 관측 틱 수 | 16.0 | 16.0 | 17.0 | 27.0 | 27.0 | 29.0 | 17.0 | 17.0 | 17.0 | 17.0 |
| 안정 확인 종료 (ms) | 797.6 | 761.1 | 841.0 | 1,329.7 | 1,326.5 | 1,408.7 | 846.3 | 809.1 | 822.3 | 835.1 |
| 시작 사용 힙 (MiB) | 3,272.0 | 2,338.0 | 2,228.0 | 1,689.0 | 1,808.0 | 1,055.0 | 884.0 | 773.0 | 1,044.0 | 1,388.0 |
| 관측 최대 사용 힙 (MiB) | 3,308.0 | 2,370.0 | 2,271.0 | 1,755.0 | 1,864.0 | 1,115.0 | 914.0 | 802.0 | 1,052.0 | 1,467.0 |
| 전체 스레드 할당량 (MiB) | 28.6 | 28.0 | 32.5 | 62.0 | 57.1 | 60.8 | 29.3 | 27.8 | 28.2 | 71.0 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 70.8 | 71.6 | 115.2 | 81.6 | 80.4 | 89.7 | 76.7 | 67.8 | 72.0 | — |
| 높이맵 재구성 | 60.8 | 61.9 | 101.5 | 73.4 | 72.4 | 81.6 | 68.6 | 59.3 | 61.1 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 1.26 | — | — | 1.70 | — | — | 2.11 | — |
| 조명 검사 등록 | 0.07 | 0.07 | 0.09 | 0.42 | 0.32 | 0.34 | 0.40 | 0.31 | 0.37 | — |
| 벌크 하늘광 제출 | 2.60 | 2.49 | 2.42 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.56 | 0.66 | 0.51 | — |
| ScalableLux 동기 갱신 | — | — | — | 550.8 | 592.0 | 643.6 | — | — | — | — |
| 틱별 전송 처리 | 0.29 | 0.34 | 0.41 | 0.49 | 0.48 | 0.46 | 0.50 | 0.57 | 0.64 | — |
| 청크별 전송 처리 | — | — | — | — | — | — | — | — | — | — |
| 청크 패킷 생성 | — | — | — | — | — | — | — | — | — | — |
| 청크 패킷 전송 요청 | — | — | — | — | — | — | — | — | — | — |
| 청크별 쓰기 대기 합계 | 46,537.2 | 42,608.6 | 79,599.7 | 52,950.9 | 51,503.3 | 104,327.3 | 47,962.1 | 44,118.9 | 83,215.5 | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 191.9 | 195.3 | 333.3 | 209.3 | 249.0 | 253.0 | 170.7 | 195.2 | 204.5 |
| 완료 (ms) | 324.4 | 327.7 | 430.5 | 998.5 | 1,021.4 | 1,040.0 | 419.6 | 444.5 | 504.1 |
| 표본 일치까지 (틱) | 4 | 4 | 7 | 4 | 4 | 4 | 4 | 4 | 5 |
| P99 MSPT (ms) | 14.8 | 8.37 | 15.1 | 60.1 | 59.4 | 62.2 | 5.94 | 8.96 | 6.83 |
| 표본 일치까지 최대 MSPT (ms) | 10.0 | 8.37 | 10.9 | 47.4 | 54.3 | 54.1 | 4.28 | 4.77 | 6.83 |
| 완료까지 최대 MSPT (ms) | 14.8 | 8.37 | 15.1 | 60.1 | 59.4 | 62.2 | 5.94 | 8.96 | 6.83 |
| 표본 일치까지 최대 틱 간격 (ms) | 54.3 | 53.2 | 56.3 | 90.5 | 99.5 | 98.2 | 56.5 | 52.1 | 59.3 |
| 완료까지 최대 틱 간격 (ms) | 60.2 | 53.2 | 58.7 | 90.5 | 99.5 | 98.2 | 56.5 | 55.2 | 59.3 |
| 작업 대기열 안정 (ms) | 191.9 | 195.3 | 333.3 | 209.3 | 249.0 | 253.0 | 170.7 | 195.2 | 204.5 |
| 조명 안정 (ms) | 324.4 | 327.7 | 430.5 | 998.5 | 1,021.4 | 1,040.0 | 419.6 | 444.5 | 504.1 |
| 전송 대기열 안정 (ms) | 191.9 | 195.3 | 333.3 | 209.3 | 249.0 | 253.0 | 170.7 | 195.2 | 204.5 |
| 대상 블록 처리량 (백만 블록/s) | 12.63 | 12.50 | 9.52 | 4.10 | 4.01 | 3.94 | 9.76 | 9.21 | 8.13 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 2,933.0 | 1,442.0 | 1,597.0 | 1,324.0 | 1,343.0 | 1,725.0 | 791.0 | 842.0 | 795.0 |
| 프로세스 관측 구간 (ms) | 1,006.1 | 1,005.5 | 1,024.7 | 1,589.0 | 1,561.8 | 1,563.7 | 1,005.7 | 1,007.0 | 1,008.4 |
| 사용자 CPU 시간 (ms) | 890.6 | 1,406.2 | 1,328.1 | 2,125.0 | 2,578.1 | 2,187.5 | 890.6 | 1,218.8 | 1,375.0 |
| 커널 CPU 시간 (ms) | 140.6 | 218.8 | 156.2 | 78.1 | 171.9 | 187.5 | 171.9 | 125.0 | 125.0 |
| 평균 CPU 사용률 (%, 코어 기준) | 137.8 | 179.4 | 137.2 | 138.6 | 172.6 | 154.2 | 99.4 | 131.9 | 129.2 |
| 시작 RSS (MiB) | 3,193.5 | 2,229.0 | 2,857.1 | 1,745.0 | 1,742.3 | 2,151.4 | 1,563.3 | 1,589.3 | 1,608.2 |
| 종료 RSS (MiB) | 3,269.1 | 2,231.2 | 2,780.3 | 1,790.9 | 1,811.9 | 2,214.6 | 1,586.2 | 1,588.7 | 1,609.6 |
| 관측 최대 RSS (MiB) | 3,275.4 | 2,234.4 | 2,866.5 | 1,794.1 | 1,811.9 | 2,217.1 | 1,590.4 | 1,593.1 | 1,612.4 |
| 프로세스 읽기 횟수 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 1 |
| 프로세스 읽기 (B) | 0 | 0 | 2,860 | 0 | 0 | 2,862 | 0 | 0 | 2,861 |
| 프로세스 쓰기 횟수 | 2 | 0 | 6 | 0 | 0 | 0 | 0 | 0 | 0 |
| 프로세스 쓰기 (B) | 15,450 | 0 | 55,157 | 0 | 0 | 0 | 0 | 0 | 0 |
| 봇 수신 전송량 (B) | 404 | 423 | 449 | 442 | 423 | 423 | 2,198 | 2,198 | 2,310 |
| 압축 해제 후 수신량 (B) | 376 | 393 | 427 | 410 | 393 | 393 | 2,062 | 2,062 | 2,166 |
| 전체 수신 패킷 | 14 | 15 | 11 | 16 | 14 | 15 | 68 | 68 | 72 |
| 월드 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | — | — | — | — | — | — | — | — | — |
| 평균 MSPT (ms) | 6.20 | 5.53 | 6.99 | 27.8 | 30.1 | 32.4 | 3.25 | 3.13 | 3.44 |
| 평균 틱 간격 (ms) | 50.1 | 49.9 | 50.0 | 49.9 | 50.0 | 50.0 | 50.0 | 50.1 | 50.0 |
| 관측 틱 수 | 16.0 | 16.0 | 18.0 | 28.0 | 28.0 | 28.0 | 18.0 | 18.0 | 20.0 |
| 안정 확인 종료 (ms) | 774.2 | 775.5 | 879.3 | 1,377.3 | 1,398.1 | 1,408.3 | 870.4 | 895.5 | 953.9 |
| 시작 사용 힙 (MiB) | 2,897.0 | 1,410.0 | 1,565.0 | 1,256.0 | 1,279.0 | 1,665.0 | 795.0 | 806.0 | 758.0 |
| 관측 최대 사용 힙 (MiB) | 2,933.0 | 1,442.0 | 1,597.0 | 1,324.0 | 1,343.0 | 1,725.0 | 829.0 | 842.0 | 795.0 |
| 전체 스레드 할당량 (MiB) | 29.5 | 28.6 | 35.4 | 60.8 | 63.9 | 59.8 | 34.8 | 36.3 | 33.2 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 129.5 | 129.7 | 212.3 | 104.5 | 152.9 | 113.3 | 100.8 | 116.9 | 96.4 |
| 높이맵 재구성 | 108.3 | 110.0 | 189.8 | 90.5 | 136.8 | 95.7 | 89.0 | 102.3 | 81.1 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 1.95 | — | — | 2.79 | — | — | 2.03 |
| 조명 검사 등록 | 0.16 | 0.14 | 0.16 | 0.40 | 0.49 | 0.56 | 0.42 | 0.53 | 1.08 |
| 벌크 하늘광 제출 | 3.90 | 3.62 | 3.30 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.46 | 0.53 | 0.49 |
| ScalableLux 동기 갱신 | — | — | — | 697.1 | 720.1 | 746.6 | — | — | — |
| 틱별 전송 처리 | 0.53 | 0.53 | 0.72 | 0.60 | 0.49 | 0.49 | 0.48 | 0.57 | 0.60 |
| 청크별 전송 처리 | — | — | — | — | — | — | — | — | — |
| 청크 패킷 생성 | — | — | — | — | — | — | — | — | — |
| 청크 패킷 전송 요청 | — | — | — | — | — | — | — | — | — |
| 청크별 쓰기 대기 합계 | 81,295.1 | 88,953.1 | 156,524.6 | 70,975.0 | 108,849.7 | 69,367.1 | 74,803.3 | 99,067.2 | 93,612.6 |

</details>

<details>
<summary>이웃 마스크 채우기</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 146.6 | 196.6 | 187.1 | 237.8 | 287.9 | 192.9 | 166.3 | 170.2 | 163.4 | 189.8 |
| 완료 (ms) | 1,346.8 | 1,348.9 | 1,334.2 | 1,040.6 | 1,042.0 | 961.4 | 415.6 | 371.9 | 363.3 | 389.6 |
| 표본 일치까지 (틱) | 3 | 4 | 4 | 4 | 5 | 3 | 4 | 4 | 4 | 5 |
| P99 MSPT (ms) | 12.7 | 12.2 | 12.3 | 48.7 | 49.0 | 66.1 | 6.67 | 3.71 | 5.08 | 17.8 |
| 표본 일치까지 최대 MSPT (ms) | 6.19 | 6.36 | 6.65 | 41.2 | 44.8 | 51.7 | 4.15 | 3.67 | 5.08 | 7.75 |
| 완료까지 최대 MSPT (ms) | 12.7 | 12.2 | 12.3 | 48.7 | 49.0 | 66.1 | 6.67 | 3.71 | 5.08 | 17.8 |
| 표본 일치까지 최대 틱 간격 (ms) | 51.2 | 53.3 | 52.5 | 86.3 | 87.5 | 99.9 | 54.5 | 51.5 | 50.8 | 51.1 |
| 완료까지 최대 틱 간격 (ms) | 57.2 | 57.8 | 57.8 | 86.3 | 87.5 | 99.9 | 54.5 | 52.2 | 51.6 | 67.0 |
| 작업 대기열 안정 (ms) | 146.6 | 196.6 | 187.1 | 237.8 | 287.9 | 192.9 | 166.3 | 170.2 | 163.4 | 389.6 |
| 조명 안정 (ms) | 1,346.8 | 1,348.9 | 1,334.2 | 1,040.6 | 1,042.0 | 961.4 | 415.6 | 371.9 | 363.3 | 189.8 |
| 전송 대기열 안정 (ms) | 146.6 | 196.6 | 187.1 | 237.8 | 287.9 | 192.9 | 166.3 | 170.2 | 163.4 | — |
| 대상 블록 처리량 (백만 블록/s) | 3.04 | 3.04 | 3.07 | 3.94 | 3.93 | 4.26 | 9.86 | 11.01 | 11.28 | 10.51 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 4,026.0 | 3,096.0 | 2,958.0 | 1,841.0 | 1,960.0 | 1,217.0 | 952.0 | 839.0 | 789.0 | 1,621.0 |
| 프로세스 관측 구간 (ms) | 2,009.5 | 2,009.3 | 2,009.6 | 1,547.5 | 1,547.7 | 1,535.7 | 1,005.9 | 1,008.1 | 1,006.4 | 1,006.6 |
| 사용자 CPU 시간 (ms) | 3,671.9 | 3,281.2 | 3,625.0 | 2,921.9 | 3,031.2 | 3,015.6 | 1,343.8 | 1,562.5 | 1,687.5 | 2,437.5 |
| 커널 CPU 시간 (ms) | 203.1 | 234.4 | 296.9 | 187.5 | 234.4 | 359.4 | 203.1 | 93.8 | 234.4 | 453.1 |
| 평균 CPU 사용률 (%, 코어 기준) | 198.9 | 181.2 | 204.4 | 196.3 | 216.2 | 219.8 | 153.4 | 164.3 | 187.7 | 300.4 |
| 시작 RSS (MiB) | 3,607.9 | 3,194.3 | 3,385.3 | 2,236.1 | 2,386.6 | 1,742.8 | 1,573.4 | 1,573.4 | 1,611.7 | 2,168.4 |
| 종료 RSS (MiB) | 4,215.9 | 3,663.4 | 3,844.5 | 2,373.4 | 2,482.9 | 1,780.8 | 1,585.3 | 1,597.3 | 1,626.6 | 2,180.5 |
| 관측 최대 RSS (MiB) | 4,215.9 | 3,677.2 | 3,844.5 | 2,373.4 | 2,482.9 | 1,780.8 | 1,592.6 | 1,597.3 | 1,626.6 | 2,182.3 |
| 프로세스 읽기 횟수 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 14 |
| 프로세스 읽기 (B) | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 8,252 |
| 프로세스 쓰기 횟수 | 36 | 38 | 38 | 10 | 10 | 34 | 0 | 0 | 2 | 21 |
| 프로세스 쓰기 (B) | 297,035 | 314,780 | 299,633 | 79,844 | 79,840 | 288,736 | 0 | 0 | 2,859 | 30,101 |
| 봇 수신 전송량 (B) | 234 | 314 | 314 | 267 | 246 | 227 | 2,071 | 2,121 | 2,071 | 169 |
| 압축 해제 후 수신량 (B) | 208 | 286 | 286 | 237 | 220 | 203 | 1,941 | 1,987 | 1,941 | 358 |
| 전체 수신 패킷 | 13 | 14 | 14 | 12 | 13 | 12 | 65 | 67 | 65 | 2 |
| 월드 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | — | — | — | 1,047.9 (1/3) | — | — | — | — | — | 1,443.4 (1/3) |
| 평균 MSPT (ms) | 4.62 | 4.99 | 4.39 | 21.8 | 22.8 | 26.2 | 3.35 | 2.78 | 2.88 | 4.75 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.1 | 50.1 | 50.0 | 50.0 | 50.0 | 49.9 | 50.1 |
| 관측 틱 수 | 36.0 | 36.0 | 36.0 | 29.0 | 29.0 | 27.0 | 18.0 | 17.0 | 17.0 | 18.0 |
| 안정 확인 종료 (ms) | 1,795.2 | 1,800.8 | 1,786.4 | 1,446.6 | 1,451.0 | 1,350.5 | 865.3 | 821.0 | 813.6 | 851.2 |
| 시작 사용 힙 (MiB) | 3,333.0 | 2,396.0 | 2,296.0 | 1,773.0 | 1,886.0 | 1,133.0 | 924.0 | 813.0 | 760.0 | 1,509.0 |
| 관측 최대 사용 힙 (MiB) | 4,026.0 | 3,096.0 | 2,958.0 | 1,841.0 | 1,960.0 | 1,217.0 | 952.0 | 839.0 | 789.0 | 1,621.0 |
| 전체 스레드 할당량 (MiB) | 567.0 | 518.5 | 549.9 | 67.2 | 67.8 | 74.0 | 25.8 | 26.4 | 26.1 | 109.0 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 196.5 |
| 상자 쓰기 | 11.5 | 10.5 | 11.0 | 5.71 | 6.87 | 6.51 | 6.55 | 5.81 | 6.16 | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.02 | 0.02 | 0.02 | 0.03 | 0.03 | 0.03 | 0.02 | 0.03 | 0.03 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | 65.6 | 115.0 | 106.0 | 104.9 | 159.4 | 89.1 | 105.6 | 103.9 | 99.5 | — |
| 섹션 이력 캡처 | 0.82 | 0.73 | 0.79 | 0.73 | 0.92 | 0.83 | 0.87 | 0.72 | 0.76 | — |
| 이력 직렬화 | — | — | 4.23 | — | — | 6.68 | — | — | 5.15 | — |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.50 | 0.46 | 0.32 | 0.06 | 0.06 | 0.05 | 0.05 | 0.04 | 0.04 | — |
| 벌크 하늘광 제출 | 2.04 | 2.03 | 1.96 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.42 | 0.38 | 0.43 | — |
| ScalableLux 동기 갱신 | — | — | — | 466.6 | 483.4 | 537.1 | — | — | — | — |
| 틱별 전송 처리 | 0.31 | 0.36 | 0.34 | 0.44 | 0.39 | 0.30 | 0.33 | 0.58 | 0.35 | — |
| 청크별 전송 처리 | — | — | — | — | — | — | — | — | — | — |
| 청크 패킷 생성 | — | — | — | — | — | — | — | — | — | — |
| 청크 패킷 전송 요청 | — | — | — | — | — | — | — | — | — | — |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 199.8 | 160.7 | 201.2 | 226.1 | 224.8 | 233.2 | 196.7 | 155.4 | 177.4 |
| 완료 (ms) | 496.3 | 429.0 | 541.4 | 968.5 | 983.0 | 996.6 | 411.1 | 402.5 | 420.0 |
| 표본 일치까지 (틱) | 4 | 4 | 4 | 4 | 4 | 4 | 4 | 3 | 4 |
| P99 MSPT (ms) | 36.6 | 17.6 | 27.6 | 55.0 | 58.5 | 64.2 | 7.33 | 4.75 | 6.65 |
| 표본 일치까지 최대 MSPT (ms) | 8.81 | 8.95 | 13.5 | 53.2 | 48.9 | 53.7 | 4.37 | 3.07 | 4.24 |
| 완료까지 최대 MSPT (ms) | 36.6 | 17.6 | 27.6 | 55.0 | 58.5 | 64.2 | 7.33 | 4.75 | 6.65 |
| 표본 일치까지 최대 틱 간격 (ms) | 52.7 | 53.3 | 55.5 | 93.0 | 99.8 | 96.0 | 51.2 | 51.5 | 51.7 |
| 완료까지 최대 틱 간격 (ms) | 79.0 | 57.5 | 67.6 | 93.0 | 99.8 | 96.0 | 55.7 | 53.0 | 52.8 |
| 작업 대기열 안정 (ms) | 199.8 | 160.7 | 201.2 | 226.1 | 224.8 | 233.2 | 196.7 | 155.4 | 177.4 |
| 조명 안정 (ms) | 496.3 | 429.0 | 541.4 | 968.5 | 983.0 | 996.6 | 411.1 | 402.5 | 420.0 |
| 전송 대기열 안정 (ms) | 199.8 | 160.7 | 201.2 | 226.1 | 224.8 | 233.2 | 196.7 | 155.4 | 177.4 |
| 대상 블록 처리량 (백만 블록/s) | 8.25 | 9.55 | 7.57 | 4.23 | 4.17 | 4.11 | 9.96 | 10.18 | 9.75 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 3,063.0 | 1,600.0 | 1,258.0 | 1,426.0 | 1,447.0 | 1,829.0 | 829.0 | 878.0 | 834.0 |
| 프로세스 관측 구간 (ms) | 1,006.8 | 1,006.5 | 1,015.1 | 1,552.4 | 1,575.6 | 1,571.9 | 1,007.2 | 1,006.6 | 1,006.6 |
| 사용자 CPU 시간 (ms) | 2,000.0 | 1,531.2 | 2,015.6 | 2,953.1 | 2,437.5 | 2,515.6 | 1,484.4 | 1,437.5 | 1,703.1 |
| 커널 CPU 시간 (ms) | 437.5 | 234.4 | 359.4 | 187.5 | 187.5 | 359.4 | 140.6 | 171.9 | 218.8 |
| 평균 CPU 사용률 (%, 코어 기준) | 242.1 | 167.7 | 212.7 | 205.2 | 166.6 | 191.8 | 165.9 | 169.9 | 204.9 |
| 시작 RSS (MiB) | 3,285.3 | 2,172.9 | 2,792.6 | 1,816.0 | 1,830.5 | 2,239.1 | 1,586.3 | 1,588.8 | 1,609.6 |
| 종료 RSS (MiB) | 3,383.3 | 2,251.7 | 2,901.7 | 1,913.8 | 1,939.9 | 2,340.7 | 1,615.6 | 1,612.1 | 1,611.6 |
| 관측 최대 RSS (MiB) | 3,383.3 | 2,251.7 | 2,901.8 | 1,913.8 | 1,939.9 | 2,340.7 | 1,615.6 | 1,612.1 | 1,618.2 |
| 프로세스 읽기 횟수 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 8 | 8 |
| 프로세스 읽기 (B) | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 | 4,796 |
| 프로세스 쓰기 횟수 | 94 | 66 | 74 | 30 | 30 | 22 | 0 | 0 | 2 |
| 프로세스 쓰기 (B) | 804,950 | 567,313 | 610,361 | 271,106 | 268,490 | 190,824 | 0 | 0 | 2,860 |
| 봇 수신 전송량 (B) | 277 | 216 | 230 | 296 | 227 | 296 | 2,090 | 2,053 | 2,005 |
| 압축 해제 후 수신량 (B) | 255 | 194 | 218 | 272 | 203 | 272 | 1,958 | 1,921 | 1,875 |
| 전체 수신 패킷 | 11 | 11 | 6 | 12 | 12 | 12 | 66 | 66 | 65 |
| 월드 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | — | — | — | — | — | — | — | — | 994.1 (1/3) |
| 평균 MSPT (ms) | 10.2 | 7.97 | 8.11 | 25.8 | 26.7 | 26.6 | 3.38 | 2.90 | 3.34 |
| 평균 틱 간격 (ms) | 50.0 | 50.4 | 49.8 | 50.0 | 50.0 | 49.9 | 50.1 | 50.1 | 50.1 |
| 관측 틱 수 | 19.0 | 18.0 | 20.0 | 28.0 | 28.0 | 28.0 | 18.0 | 17.0 | 18.0 |
| 안정 확인 종료 (ms) | 946.2 | 874.3 | 990.8 | 1,368.4 | 1,373.2 | 1,385.8 | 860.4 | 856.6 | 868.6 |
| 시작 사용 힙 (MiB) | 2,957.0 | 1,466.0 | 1,154.0 | 1,350.0 | 1,363.0 | 1,751.0 | 801.0 | 852.0 | 804.0 |
| 관측 최대 사용 힙 (MiB) | 3,063.0 | 1,600.0 | 1,258.0 | 1,426.0 | 1,447.0 | 1,829.0 | 829.0 | 878.0 | 834.0 |
| 전체 스레드 할당량 (MiB) | 108.4 | 108.1 | 112.3 | 73.4 | 78.7 | 73.7 | 27.8 | 26.4 | 27.4 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 상자 쓰기 | 13.7 | 9.74 | 12.3 | 7.09 | 6.95 | 6.68 | 5.37 | 6.58 | 7.27 |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.03 | 0.03 | 0.04 | 0.03 | 0.04 | 0.03 | 0.03 | 0.04 | 0.03 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | 130.8 | 91.5 | 109.3 | 95.9 | 105.7 | 115.7 | 112.5 | 104.7 | 105.2 |
| 섹션 이력 캡처 | 1.18 | 0.80 | 0.94 | 0.75 | 0.74 | 0.70 | 0.65 | 0.74 | 0.80 |
| 이력 직렬화 | — | — | 6.44 | — | — | 6.43 | — | — | 6.77 |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.02 | 0.01 | 0.02 | 0.04 | 0.04 | 0.05 | 0.04 | 0.05 | 0.06 |
| 벌크 하늘광 제출 | 3.47 | 2.14 | 3.09 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.39 | 0.37 | 0.43 |
| ScalableLux 동기 갱신 | — | — | — | 550.4 | 554.9 | 567.9 | — | — | — |
| 틱별 전송 처리 | 0.31 | 0.37 | 0.51 | 0.42 | 0.36 | 0.34 | 0.39 | 0.33 | 0.40 |
| 청크별 전송 처리 | — | — | — | — | — | — | — | — | — |
| 청크 패킷 생성 | — | — | — | — | — | — | — | — | — |
| 청크 패킷 전송 요청 | — | — | — | — | — | — | — | — | — |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — |

</details>

<details>
<summary>이웃 마스크 실행 취소</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 112.8 | 121.6 | 107.0 | 161.2 | 190.5 | 188.4 | 137.1 | 113.6 | 136.2 | 360.6 |
| 완료 (ms) | 301.1 | 269.3 | 254.0 | 911.8 | 943.3 | 934.2 | 386.1 | 331.1 | 337.3 | 360.6 |
| 표본 일치까지 (틱) | 3 | 3 | 3 | 3 | 3 | 3 | 3 | 3 | 3 | 8 |
| P99 MSPT (ms) | 6.21 | 6.35 | 6.48 | 40.6 | 45.6 | 52.7 | 5.22 | 4.01 | 3.90 | 18.1 |
| 표본 일치까지 최대 MSPT (ms) | 6.21 | 6.35 | 6.48 | 37.0 | 41.3 | 47.4 | 3.71 | 3.36 | 3.51 | 4.62 |
| 완료까지 최대 MSPT (ms) | 6.21 | 6.35 | 6.48 | 40.6 | 45.6 | 52.7 | 5.22 | 4.01 | 3.90 | 18.1 |
| 표본 일치까지 최대 틱 간격 (ms) | 53.1 | 51.8 | 52.7 | 81.8 | 85.4 | 92.5 | 51.4 | 50.9 | 51.0 | 55.3 |
| 완료까지 최대 틱 간격 (ms) | 53.1 | 52.0 | 53.0 | 81.8 | 85.4 | 92.5 | 52.5 | 51.9 | 51.7 | 67.1 |
| 작업 대기열 안정 (ms) | 112.8 | 121.6 | 107.0 | 161.2 | 190.5 | 188.4 | 137.1 | 113.6 | 136.2 | 360.6 |
| 조명 안정 (ms) | 301.1 | 269.3 | 254.0 | 911.8 | 943.3 | 934.2 | 386.1 | 331.1 | 337.3 | 360.6 |
| 전송 대기열 안정 (ms) | 112.8 | 121.6 | 107.0 | 161.2 | 190.5 | 188.4 | 137.1 | 113.6 | 136.2 | — |
| 대상 블록 처리량 (백만 블록/s) | 13.60 | 15.21 | 16.13 | 4.49 | 4.34 | 4.38 | 10.61 | 12.37 | 12.14 | 11.36 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 4,220.0 | 2,756.0 | 3,160.0 | 2,027.0 | 638.0 | 1,178.0 | 988.0 | 878.0 | 827.0 | 1,729.0 |
| 프로세스 관측 구간 (ms) | 753.7 | 753.6 | 753.1 | 1,521.1 | 1,545.4 | 1,397.6 | 1,006.3 | 1,005.5 | 1,006.2 | 1,005.7 |
| 사용자 CPU 시간 (ms) | 343.8 | 359.4 | 437.5 | 843.8 | 1,046.9 | 984.4 | 765.6 | 734.4 | 781.2 | 1,437.5 |
| 커널 CPU 시간 (ms) | 0.00 | 46.9 | 46.9 | 31.2 | 46.9 | 62.5 | 31.2 | 62.5 | 93.8 | 203.1 |
| 평균 CPU 사용률 (%, 코어 기준) | 45.6 | 48.1 | 64.0 | 57.9 | 72.1 | 74.9 | 79.3 | 91.2 | 87.0 | 171.7 |
| 시작 RSS (MiB) | 4,259.6 | 3,664.5 | 3,879.0 | 2,494.7 | 2,538.5 | 1,873.9 | 1,579.7 | 1,600.2 | 1,612.6 | 2,211.4 |
| 종료 RSS (MiB) | 4,304.4 | 3,671.6 | 3,886.7 | 2,552.6 | 2,551.3 | 1,874.0 | 1,582.8 | 1,600.4 | 1,612.9 | 2,281.7 |
| 관측 최대 RSS (MiB) | 4,304.4 | 3,671.6 | 3,887.3 | 2,552.6 | 2,551.3 | 1,874.0 | 1,586.2 | 1,600.4 | 1,617.7 | 2,284.9 |
| 프로세스 읽기 횟수 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 6 |
| 프로세스 읽기 (B) | 0 | 0 | 2,860 | 0 | 0 | 2,861 | 0 | 0 | 2,859 | 4,863 |
| 프로세스 쓰기 횟수 | 0 | 0 | 0 | 6 | 6 | 0 | 0 | 0 | 0 | 30 |
| 프로세스 쓰기 (B) | 0 | 0 | 0 | 55,146 | 55,145 | 0 | 0 | 0 | 0 | 50,384 |
| 봇 수신 전송량 (B) | 276 | 257 | 257 | 357 | 357 | 423 | 2,136 | 2,117 | 2,136 | 181 |
| 압축 해제 후 수신량 (B) | 260 | 243 | 243 | 339 | 339 | 393 | 2,000 | 1,983 | 2,000 | 369 |
| 전체 수신 패킷 | 8 | 7 | 7 | 9 | 9 | 15 | 68 | 67 | 68 | 3 |
| 월드 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | 1,013.6 (1/3) | — | — | — | — | — | — | — | — | 1,433.0 (1/3) |
| 평균 MSPT (ms) | 4.10 | 4.24 | 4.06 | 23.3 | 23.9 | 29.1 | 3.03 | 2.56 | 2.80 | 4.29 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 49.9 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 49.9 |
| 관측 틱 수 | 15.0 | 15.0 | 15.0 | 27.0 | 27.0 | 27.0 | 17.0 | 16.0 | 16.0 | 17.0 |
| 안정 확인 종료 (ms) | 751.0 | 721.3 | 703.7 | 1,327.8 | 1,348.4 | 1,345.0 | 834.8 | 781.4 | 786.6 | 808.6 |
| 시작 사용 힙 (MiB) | 4,184.0 | 2,718.0 | 3,122.0 | 1,972.0 | 580.0 | 1,113.0 | 960.0 | 849.0 | 797.0 | 1,654.0 |
| 관측 최대 사용 힙 (MiB) | 4,220.0 | 2,756.0 | 3,160.0 | 2,027.0 | 638.0 | 1,178.0 | 988.0 | 878.0 | 827.0 | 1,729.0 |
| 전체 스레드 할당량 (MiB) | 26.1 | 29.4 | 26.0 | 56.8 | 57.7 | 55.4 | 27.8 | 27.6 | 28.1 | 71.6 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 66.7 | 69.6 | 71.7 | 74.7 | 80.6 | 91.6 | 69.2 | 68.7 | 67.0 | — |
| 높이맵 재구성 | 58.1 | 60.1 | 61.7 | 68.5 | 73.4 | 82.9 | 61.5 | 61.2 | 59.9 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 0.93 | — | — | 1.36 | — | — | 1.61 | — |
| 조명 검사 등록 | 0.06 | 0.06 | 0.06 | 0.27 | 0.27 | 0.44 | 0.28 | 0.31 | 0.32 | — |
| 벌크 하늘광 제출 | 2.15 | 2.09 | 2.50 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.43 | 0.43 | 0.35 | — |
| ScalableLux 동기 갱신 | — | — | — | 502.8 | 521.7 | 641.3 | — | — | — | — |
| 틱별 전송 처리 | 0.22 | 0.34 | 0.29 | 0.33 | 0.35 | 0.35 | 0.68 | 0.34 | 0.37 | — |
| 청크별 전송 처리 | — | — | — | — | — | — | — | — | — | — |
| 청크 패킷 생성 | — | — | — | — | — | — | — | — | — | — |
| 청크 패킷 전송 요청 | — | — | — | — | — | — | — | — | — | — |
| 청크별 쓰기 대기 합계 | 44,298.6 | 40,697.5 | 38,604.9 | 56,116.4 | 48,174.8 | 54,064.4 | 41,979.6 | 40,729.4 | 38,881.6 | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 193.2 | 195.2 | 194.3 | 187.4 | 180.7 | 208.3 | 154.5 | 112.3 | 145.3 |
| 완료 (ms) | 293.6 | 290.8 | 323.4 | 942.2 | 970.7 | 983.1 | 403.5 | 360.5 | 384.9 |
| 표본 일치까지 (틱) | 4 | 4 | 4 | 3 | 3 | 4 | 3 | 3 | 3 |
| P99 MSPT (ms) | 25.1 | 20.2 | 24.2 | 60.4 | 59.3 | 59.9 | 4.21 | 3.85 | 7.26 |
| 표본 일치까지 최대 MSPT (ms) | 9.28 | 7.63 | 8.47 | 53.6 | 53.8 | 51.7 | 3.83 | 3.42 | 3.17 |
| 완료까지 최대 MSPT (ms) | 25.1 | 20.2 | 24.2 | 60.4 | 59.3 | 59.9 | 4.21 | 3.85 | 7.26 |
| 표본 일치까지 최대 틱 간격 (ms) | 52.8 | 53.0 | 53.6 | 97.1 | 96.5 | 95.3 | 51.0 | 51.4 | 50.8 |
| 완료까지 최대 틱 간격 (ms) | 69.4 | 61.6 | 68.8 | 97.1 | 96.5 | 95.3 | 51.7 | 52.0 | 56.3 |
| 작업 대기열 안정 (ms) | 193.2 | 195.2 | 194.3 | 187.4 | 180.7 | 208.3 | 154.5 | 112.3 | 145.3 |
| 조명 안정 (ms) | 293.6 | 290.8 | 323.4 | 942.2 | 970.7 | 983.1 | 403.5 | 360.5 | 384.9 |
| 전송 대기열 안정 (ms) | 193.2 | 195.2 | 194.3 | 187.4 | 180.7 | 208.3 | 154.5 | 112.3 | 145.3 |
| 대상 블록 처리량 (백만 블록/s) | 13.95 | 14.09 | 12.66 | 4.35 | 4.22 | 4.17 | 10.15 | 11.36 | 10.64 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 3,119.0 | 1,710.0 | 1,362.0 | 1,620.0 | 1,639.0 | 2,021.0 | 867.0 | 917.0 | 875.0 |
| 프로세스 관측 구간 (ms) | 762.2 | 756.5 | 1,005.2 | 1,529.7 | 1,522.3 | 1,549.7 | 1,009.1 | 1,009.5 | 1,006.3 |
| 사용자 CPU 시간 (ms) | 1,156.2 | 703.1 | 1,609.4 | 1,453.1 | 1,593.8 | 1,640.6 | 1,484.4 | 1,140.6 | 1,656.2 |
| 커널 CPU 시간 (ms) | 93.8 | 125.0 | 171.9 | 156.2 | 109.4 | 93.8 | 109.4 | 156.2 | 140.6 |
| 평균 CPU 사용률 (%, 코어 기준) | 150.9 | 109.8 | 236.3 | 114.8 | 112.6 | 110.3 | 162.4 | 123.9 | 178.6 |
| 시작 RSS (MiB) | 3,439.8 | 2,273.1 | 2,933.1 | 2,038.5 | 2,102.2 | 2,461.9 | 1,612.5 | 1,638.8 | 1,612.8 |
| 종료 RSS (MiB) | 3,468.0 | 2,274.2 | 2,941.7 | 2,098.2 | 2,162.6 | 2,523.5 | 1,616.3 | 1,640.1 | 1,621.6 |
| 관측 최대 RSS (MiB) | 3,471.7 | 2,277.5 | 2,941.7 | 2,098.2 | 2,162.6 | 2,523.5 | 1,618.5 | 1,645.6 | 1,629.9 |
| 프로세스 읽기 횟수 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 1 |
| 프로세스 읽기 (B) | 0 | 0 | 2,860 | 0 | 0 | 2,862 | 0 | 0 | 2,860 |
| 프로세스 쓰기 횟수 | 224 | 108 | 216 | 0 | 2 | 0 | 0 | 0 | 0 |
| 프로세스 쓰기 (B) | 1,874,804 | 903,812 | 1,809,830 | 0 | 18,041 | 0 | 0 | 0 | 0 |
| 봇 수신 전송량 (B) | 371 | 404 | 349 | 423 | 423 | 357 | 2,167 | 2,228 | 2,198 |
| 압축 해제 후 수신량 (B) | 349 | 376 | 331 | 393 | 393 | 339 | 2,029 | 2,088 | 2,062 |
| 전체 수신 패킷 | 11 | 14 | 9 | 15 | 15 | 9 | 69 | 70 | 69 |
| 월드 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 청크 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 마지막 월드 패킷 (ms) | — | — | — | — | — | — | — | — | — |
| 평균 MSPT (ms) | 12.6 | 9.82 | 12.0 | 30.1 | 32.5 | 31.1 | 2.88 | 2.66 | 3.00 |
| 평균 틱 간격 (ms) | 50.8 | 51.0 | 51.1 | 50.2 | 49.8 | 50.0 | 50.1 | 50.0 | 50.0 |
| 관측 틱 수 | 15.0 | 15.0 | 16.0 | 27.0 | 27.0 | 28.0 | 17.0 | 17.0 | 17.0 |
| 안정 확인 종료 (ms) | 753.3 | 756.0 | 792.1 | 1,332.2 | 1,333.2 | 1,367.3 | 852.5 | 808.8 | 844.2 |
| 시작 사용 힙 (MiB) | 3,093.0 | 1,618.0 | 1,274.0 | 1,560.0 | 1,579.0 | 1,961.0 | 835.0 | 886.0 | 844.0 |
| 관측 최대 사용 힙 (MiB) | 3,119.0 | 1,710.0 | 1,362.0 | 1,620.0 | 1,639.0 | 2,021.0 | 867.0 | 917.0 | 875.0 |
| 전체 스레드 할당량 (MiB) | 105.6 | 91.3 | 109.0 | 59.7 | 59.4 | 60.1 | 31.6 | 31.6 | 32.6 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 119.1 | 116.2 | 127.7 | 89.7 | 97.1 | 95.3 | 78.8 | 75.7 | 81.6 |
| 높이맵 재구성 | 105.5 | 103.3 | 109.0 | 77.9 | 83.1 | 82.3 | 67.0 | 65.4 | 68.3 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 1.21 | — | — | 1.89 | — | — | 1.61 |
| 조명 검사 등록 | 0.09 | 0.09 | 0.35 | 0.27 | 0.35 | 0.33 | 0.36 | 0.27 | 0.41 |
| 벌크 하늘광 제출 | 3.23 | 2.59 | 3.18 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.38 | 0.37 | 0.45 |
| ScalableLux 동기 갱신 | — | — | — | 715.7 | 726.8 | 723.1 | — | — | — |
| 틱별 전송 처리 | 0.32 | 0.34 | 0.43 | 0.39 | 0.41 | 0.37 | 0.46 | 0.36 | 0.41 |
| 청크별 전송 처리 | — | — | — | — | — | — | — | — | — |
| 청크 패킷 생성 | — | — | — | — | — | — | — | — | — |
| 청크 패킷 전송 요청 | — | — | — | — | — | — | — | — | — |
| 청크별 쓰기 대기 합계 | 74,934.3 | 69,069.9 | 78,180.0 | 53,748.0 | 55,136.4 | 59,646.3 | 44,222.2 | 39,652.1 | 48,442.5 |

</details>

<details>
<summary>시야 안 채우기</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 90.2 | 100.8 | 81.2 | 121.7 | 118.1 | 113.3 | 67.2 | 92.5 | 65.4 | 46.9 |
| 완료 (ms) | 1,096.9 | 1,009.8 | 1,078.4 | 871.4 | 866.9 | 863.4 | 666.1 | 645.2 | 666.2 | 245.7 |
| 표본 일치까지 (틱) | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 1 |
| P99 MSPT (ms) | 15.7 | 14.4 | 15.9 | 46.1 | 53.6 | 63.2 | 6.17 | 7.46 | 7.24 | 19.0 |
| 표본 일치까지 최대 MSPT (ms) | 6.80 | 5.82 | 6.68 | 43.1 | 46.4 | 49.0 | 3.26 | 5.54 | 3.72 | 3.79 |
| 완료까지 최대 MSPT (ms) | 15.7 | 14.4 | 15.9 | 46.1 | 53.6 | 63.2 | 6.17 | 7.46 | 7.24 | 19.0 |
| 표본 일치까지 최대 틱 간격 (ms) | 54.2 | 51.6 | 52.7 | 83.2 | 92.9 | 80.0 | 50.8 | 50.7 | 51.1 | 46.9 |
| 완료까지 최대 틱 간격 (ms) | 59.5 | 58.8 | 58.8 | 83.2 | 92.9 | 80.7 | 54.1 | 54.8 | 54.4 | 65.5 |
| 작업 대기열 안정 (ms) | 90.2 | 100.8 | 81.2 | 121.7 | 118.1 | 113.3 | 67.2 | 92.5 | 65.4 | 245.7 |
| 조명 안정 (ms) | 1,096.9 | 1,009.8 | 1,078.4 | 871.4 | 866.9 | 863.4 | 269.3 | 297.7 | 320.3 | 46.9 |
| 전송 대기열 안정 (ms) | 696.2 | 698.6 | 689.2 | 707.5 | 702.7 | 706.4 | 666.1 | 645.2 | 666.2 | — |
| 대상 블록 처리량 (백만 블록/s) | 3.73 | 4.06 | 3.80 | 4.70 | 4.73 | 4.74 | 6.15 | 6.35 | 6.15 | 16.67 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 1,783.0 | 1,384.0 | 1,709.0 | 1,804.0 | 914.0 | 697.0 | 1,065.0 | 875.0 | 797.0 | 2,135.0 |
| 프로세스 관측 구간 (ms) | 1,758.9 | 1,512.2 | 1,758.4 | 1,523.4 | 1,317.3 | 1,324.2 | 1,257.5 | 1,257.7 | 1,261.4 | 753.9 |
| 사용자 CPU 시간 (ms) | 1,375.0 | 1,812.5 | 1,734.4 | 921.9 | 1,250.0 | 1,156.2 | 1,250.0 | 1,093.8 | 1,156.2 | 1,468.8 |
| 커널 CPU 시간 (ms) | 156.2 | 234.4 | 171.9 | 62.5 | 78.1 | 156.2 | 171.9 | 62.5 | 187.5 | 265.6 |
| 평균 CPU 사용률 (%, 코어 기준) | 90.2 | 133.3 | 108.4 | 64.6 | 99.8 | 99.1 | 113.1 | 91.9 | 101.9 | 236.3 |
| 시작 RSS (MiB) | 4,384.6 | 3,663.9 | 3,841.6 | 2,805.2 | 2,586.3 | 1,878.9 | 1,647.8 | 1,612.4 | 1,616.3 | 2,606.7 |
| 종료 RSS (MiB) | 4,698.7 | 4,155.3 | 3,775.3 | 2,805.7 | 2,592.2 | 1,878.9 | 1,649.3 | 1,619.9 | 1,633.4 | 2,682.2 |
| 관측 최대 RSS (MiB) | 4,698.7 | 4,155.3 | 3,875.6 | 2,805.7 | 2,592.2 | 1,879.0 | 1,653.8 | 1,621.7 | 1,637.9 | 2,683.9 |
| 프로세스 읽기 횟수 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| 프로세스 읽기 (B) | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 455 | 16 |
| 프로세스 쓰기 횟수 | 106 | 138 | 92 | 6 | 10 | 34 | 0 | 0 | 2 | 21 |
| 프로세스 쓰기 (B) | 890,579 | 1,156,262 | 748,794 | 54,619 | 79,843 | 289,942 | 0 | 0 | 2,862 | 30,086 |
| 봇 수신 전송량 (B) | 685,756 | 685,129 | 685,972 | 654,871 | 654,119 | 654,078 | 759,594 | 759,179 | 759,269 | 1,073,962 |
| 압축 해제 후 수신량 (B) | 7,045,200 | 7,044,894 | 7,045,580 | 4,524,003 | 4,523,086 | 4,523,342 | 7,924,551 | 7,924,674 | 7,924,997 | 10,999,132 |
| 전체 수신 패킷 | 178 | 134 | 220 | 227 | 166 | 159 | 487 | 449 | 456 | 293 |
| 월드 갱신 패킷 | 102 | 102 | 101 | 101 | 100 | 100 | 246 | 245 | 246 | 288 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 변경 패킷 | 1 | 2 | 1 | 1 | 0 | 0 | 1 | 0 | 1 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 2 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 144 | 144 | 144 | 144 |
| 마지막 월드 패킷 (ms) | 1,201.2 | 1,172.7 | 919.3 | 883.9 | 681.3 | 683.0 | 1,064.2 | 1,023.6 | 811.3 | 652.2 |
| 평균 MSPT (ms) | 5.02 | 5.27 | 5.00 | 22.5 | 24.0 | 27.6 | 3.04 | 3.63 | 3.29 | 4.68 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 49.9 | 50.1 | 49.8 | 50.0 | 50.0 | 50.0 | 50.1 |
| 관측 틱 수 | 31.0 | 29.0 | 31.0 | 26.0 | 26.0 | 26.0 | 23.0 | 22.0 | 23.0 | 14.0 |
| 안정 확인 종료 (ms) | 1,547.0 | 1,448.8 | 1,530.9 | 1,282.4 | 1,281.3 | 1,271.0 | 1,116.3 | 1,095.6 | 1,116.9 | 695.0 |
| 시작 사용 힙 (MiB) | 1,078.0 | 1,184.0 | 1,025.0 | 1,636.0 | 848.0 | 615.0 | 1,028.0 | 837.0 | 1,053.0 | 2,056.0 |
| 관측 최대 사용 힙 (MiB) | 1,783.0 | 1,784.0 | 1,709.0 | 1,804.0 | 914.0 | 697.0 | 1,065.0 | 875.0 | 1,083.0 | 2,135.0 |
| 전체 스레드 할당량 (MiB) | 541.1 | 547.8 | 532.5 | 65.7 | 66.2 | 77.7 | 36.7 | 37.0 | 36.8 | 86.5 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 348.1 | 344.8 | 345.9 | 189.8 |
| 상자 쓰기 | 6.58 | 5.54 | 6.41 | 4.54 | 4.21 | 4.77 | 6.54 | 4.13 | 4.16 | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.01 | 0.01 | 0.01 | 0.02 | 0.01 | 0.01 | 0.03 | 0.01 | 0.01 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | 0.41 | 0.31 | 0.45 | 0.51 | 0.39 | 0.46 | 0.71 | 0.52 | 0.45 | — |
| 이력 직렬화 | — | — | 3.81 | — | — | 5.43 | — | — | 6.09 | — |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.24 | 0.20 | 0.22 | 0.03 | 0.03 | 0.04 | 0.05 | 0.03 | 0.03 | — |
| 벌크 하늘광 제출 | 2.23 | 1.94 | 1.97 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.27 | 0.43 | 0.33 | — |
| ScalableLux 동기 갱신 | — | — | — | 416.6 | 427.8 | 534.1 | — | — | — | — |
| 틱별 전송 처리 | 11.2 | 11.2 | 13.5 | 15.0 | 13.9 | 14.2 | 14.4 | 14.7 | 15.4 | — |
| 청크별 전송 처리 | 7.69 | 7.78 | 9.22 | 10.2 | 9.18 | 9.45 | 8.17 | 8.51 | 8.90 | — |
| 청크 패킷 생성 | 6.86 | 7.10 | 8.46 | 8.93 | 8.00 | 8.48 | 7.46 | 7.39 | 7.76 | — |
| 청크 패킷 전송 요청 | 0.46 | 0.39 | 0.47 | 0.55 | 0.58 | 0.52 | 0.51 | 0.82 | 0.57 | — |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 96.2 | 70.9 | 109.8 | 114.5 | 116.5 | 121.6 | 88.9 | 68.1 | 84.0 |
| 완료 (ms) | 694.3 | 614.0 | 687.9 | 872.1 | 867.9 | 886.2 | 661.6 | 667.2 | 681.6 |
| 표본 일치까지 (틱) | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| P99 MSPT (ms) | 13.6 | 9.86 | 35.3 | 58.0 | 52.7 | 51.1 | 7.13 | 8.45 | 7.47 |
| 표본 일치까지 최대 MSPT (ms) | 7.14 | 8.05 | 27.2 | 52.5 | 52.7 | 45.5 | 3.81 | 3.01 | 3.80 |
| 완료까지 최대 MSPT (ms) | 13.6 | 9.86 | 35.3 | 58.0 | 52.7 | 51.1 | 7.13 | 8.45 | 7.47 |
| 표본 일치까지 최대 틱 간격 (ms) | 52.6 | 48.0 | 65.2 | 92.2 | 105.4 | 91.2 | 53.1 | 49.0 | 52.9 |
| 완료까지 최대 틱 간격 (ms) | 59.4 | 55.3 | 65.2 | 92.2 | 105.4 | 91.2 | 54.9 | 56.7 | 61.4 |
| 작업 대기열 안정 (ms) | 96.2 | 70.9 | 109.8 | 114.5 | 116.5 | 121.6 | 88.9 | 68.1 | 84.0 |
| 조명 안정 (ms) | 349.5 | 267.7 | 407.5 | 872.1 | 867.9 | 886.2 | 318.4 | 321.1 | 338.1 |
| 전송 대기열 안정 (ms) | 694.3 | 614.0 | 687.9 | 692.3 | 705.1 | 731.4 | 661.6 | 667.2 | 681.6 |
| 대상 블록 처리량 (백만 블록/s) | 5.90 | 6.67 | 5.95 | 4.70 | 4.72 | 4.62 | 6.19 | 6.14 | 6.01 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 981.0 | 867.0 | 1,555.0 | 1,542.0 | 2,042.0 | 675.0 | 845.0 | 910.0 | 841.0 |
| 프로세스 관측 구간 (ms) | 1,266.3 | 1,256.8 | 1,260.3 | 1,509.3 | 1,351.3 | 1,523.4 | 1,258.3 | 1,258.3 | 1,258.5 |
| 사용자 CPU 시간 (ms) | 1,218.8 | 734.4 | 1,296.9 | 1,093.8 | 937.5 | 1,156.2 | 1,156.2 | 1,093.8 | 1,546.9 |
| 커널 CPU 시간 (ms) | 109.4 | 93.8 | 265.6 | 78.1 | 46.9 | 93.8 | 156.2 | 171.9 | 140.6 |
| 평균 CPU 사용률 (%, 코어 기준) | 105.6 | 59.7 | 131.5 | 88.0 | 72.5 | 82.1 | 105.3 | 98.2 | 134.1 |
| 시작 RSS (MiB) | 3,739.4 | 2,351.5 | 2,902.2 | 2,485.7 | 2,427.9 | 2,697.7 | 1,610.4 | 1,606.3 | 1,642.1 |
| 종료 RSS (MiB) | 3,750.7 | 2,373.5 | 3,067.8 | 2,485.8 | 2,531.8 | 2,697.7 | 1,623.7 | 1,628.3 | 1,643.8 |
| 관측 최대 RSS (MiB) | 3,750.7 | 2,373.5 | 3,067.8 | 2,485.8 | 2,531.8 | 2,697.7 | 1,626.5 | 1,628.3 | 1,646.3 |
| 프로세스 읽기 횟수 | 2 | 2 | 2 | 2 | 3 | 2 | 2 | 2 | 2 |
| 프로세스 읽기 (B) | 458 | 458 | 458 | 458 | 598 | 458 | 458 | 458 | 458 |
| 프로세스 쓰기 횟수 | 32 | 21 | 350 | 40 | 31 | 252 | 0 | 0 | 2 |
| 프로세스 쓰기 (B) | 291,034 | 182,004 | 2,867,399 | 333,377 | 252,927 | 2,026,222 | 0 | 0 | 2,858 |
| 봇 수신 전송량 (B) | 675,388 | 675,645 | 675,784 | 654,014 | 654,640 | 654,013 | 758,945 | 758,691 | 758,429 |
| 압축 해제 후 수신량 (B) | 4,993,060 | 4,993,269 | 4,993,404 | 4,521,492 | 4,521,994 | 4,521,498 | 7,920,697 | 7,920,473 | 7,920,258 |
| 전체 수신 패킷 | 166 | 193 | 199 | 155 | 223 | 156 | 429 | 420 | 393 |
| 월드 갱신 패킷 | 101 | 103 | 102 | 100 | 100 | 100 | 246 | 246 | 246 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 |
| 섹션 변경 패킷 | 0 | 2 | 1 | 0 | 0 | 0 | 1 | 0 | 1 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 2 | 2 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 144 | 144 | 144 |
| 마지막 월드 패킷 (ms) | 1,660.2 | 1,575.0 | 1,066.0 | 668.3 | 683.2 | 702.7 | 1,605.4 | 1,468.4 | 1,108.4 |
| 평균 MSPT (ms) | 6.61 | 6.05 | 13.2 | 25.5 | 26.2 | 24.5 | 3.44 | 3.50 | 3.65 |
| 평균 틱 간격 (ms) | 49.9 | 49.8 | 50.0 | 50.0 | 50.0 | 50.1 | 50.1 | 50.0 | 50.0 |
| 관측 틱 수 | 23.0 | 22.0 | 23.0 | 26.0 | 26.0 | 26.0 | 23.0 | 23.0 | 23.0 |
| 안정 확인 종료 (ms) | 1,143.3 | 1,065.8 | 1,136.5 | 1,279.8 | 1,278.3 | 1,300.6 | 1,113.8 | 1,116.5 | 1,131.5 |
| 시작 사용 힙 (MiB) | 873.0 | 723.0 | 1,290.0 | 1,472.0 | 1,966.0 | 515.0 | 809.0 | 871.0 | 805.0 |
| 관측 최대 사용 힙 (MiB) | 981.0 | 867.0 | 1,555.0 | 1,542.0 | 2,042.0 | 675.0 | 845.0 | 910.0 | 841.0 |
| 전체 스레드 할당량 (MiB) | 106.6 | 93.8 | 227.6 | 75.7 | 75.3 | 160.0 | 37.1 | 37.6 | 37.1 |
| 조명 안정 이후 완료까지 (ms) | 345.1 | 346.4 | 280.5 | 0.00 | 0.00 | 0.00 | 346.8 | 347.2 | 344.6 |
| 상자 쓰기 | 8.36 | 8.76 | 9.63 | 4.98 | 6.99 | 5.39 | 4.24 | 3.98 | 4.97 |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.02 | 0.02 | 0.02 | 0.01 | 0.02 | 0.02 | 0.01 | 0.01 | 0.02 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | 0.58 | 0.64 | 0.78 | 0.52 | 0.85 | 0.35 | 0.44 | 0.37 | 0.41 |
| 이력 직렬화 | — | — | 6.15 | — | — | 6.28 | — | — | 6.14 |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.01 | 0.01 | 0.01 | 0.04 | 0.05 | 0.03 | 0.03 | 0.03 | 0.03 |
| 벌크 하늘광 제출 | 3.00 | 2.61 | 3.35 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.43 | 0.31 | 0.48 |
| ScalableLux 동기 갱신 | — | — | — | 495.0 | 502.5 | 493.1 | — | — | — |
| 틱별 전송 처리 | 17.4 | 16.7 | 17.6 | 15.8 | 16.0 | 14.0 | 16.0 | 13.6 | 15.7 |
| 청크별 전송 처리 | 12.7 | 11.9 | 12.5 | 9.41 | 10.4 | 9.09 | 9.71 | 8.07 | 9.23 |
| 청크 패킷 생성 | 11.6 | 10.7 | 11.1 | 8.47 | 9.43 | 8.10 | 8.59 | 7.15 | 7.98 |
| 청크 패킷 전송 요청 | 0.62 | 0.73 | 0.68 | 0.60 | 0.56 | 0.53 | 0.63 | 0.47 | 0.60 |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — |

</details>

<details>
<summary>시야 안 실행 취소</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 99.7 | 127.3 | 116.5 | 166.7 | 163.3 | 181.6 | 93.3 | 118.7 | 139.6 | 362.7 |
| 완료 (ms) | 598.0 | 619.5 | 615.3 | 918.7 | 916.2 | 931.5 | 642.5 | 617.8 | 639.2 | 362.7 |
| 표본 일치까지 (틱) | 2 | 3 | 3 | 3 | 3 | 3 | 2 | 3 | 3 | 8 |
| P99 MSPT (ms) | 10.6 | 6.13 | 6.07 | 44.9 | 48.1 | 55.3 | 7.53 | 4.93 | 8.35 | 21.2 |
| 표본 일치까지 최대 MSPT (ms) | 6.29 | 5.47 | 5.46 | 40.8 | 39.3 | 48.7 | 3.49 | 4.00 | 3.66 | 5.81 |
| 완료까지 최대 MSPT (ms) | 10.6 | 6.13 | 6.07 | 44.9 | 48.1 | 55.3 | 7.53 | 4.93 | 8.35 | 21.2 |
| 표본 일치까지 최대 틱 간격 (ms) | 52.4 | 52.0 | 51.5 | 86.6 | 85.6 | 96.1 | 49.8 | 52.8 | 50.9 | 54.0 |
| 완료까지 최대 틱 간격 (ms) | 55.6 | 53.0 | 53.5 | 86.6 | 85.6 | 96.1 | 54.8 | 53.5 | 53.9 | 71.7 |
| 작업 대기열 안정 (ms) | 99.7 | 127.3 | 116.5 | 166.7 | 163.3 | 181.6 | 93.3 | 118.7 | 139.6 | 362.7 |
| 조명 안정 (ms) | 252.8 | 281.8 | 288.6 | 918.7 | 916.2 | 931.5 | 293.7 | 320.9 | 391.2 | 362.7 |
| 전송 대기열 안정 (ms) | 598.0 | 619.5 | 615.3 | 661.2 | 664.1 | 655.9 | 642.5 | 617.8 | 639.2 | — |
| 대상 블록 처리량 (백만 블록/s) | 6.85 | 6.61 | 6.66 | 4.46 | 4.47 | 4.40 | 6.37 | 6.63 | 6.41 | 11.29 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 1,855.0 | 1,450.0 | 1,775.0 | 1,896.0 | 1,112.0 | 897.0 | 1,120.0 | 933.0 | 833.0 | 2,242.0 |
| 프로세스 관측 구간 (ms) | 1,255.1 | 1,255.8 | 1,254.6 | 1,521.9 | 1,541.7 | 1,564.0 | 1,257.7 | 1,256.7 | 1,257.7 | 1,006.7 |
| 사용자 CPU 시간 (ms) | 656.2 | 750.0 | 562.5 | 1,015.6 | 984.4 | 1,234.4 | 1,140.6 | 1,046.9 | 1,125.0 | 1,312.5 |
| 커널 CPU 시간 (ms) | 62.5 | 109.4 | 31.2 | 78.1 | 31.2 | 15.6 | 62.5 | 78.1 | 156.2 | 312.5 |
| 평균 CPU 사용률 (%, 코어 기준) | 59.7 | 64.7 | 47.3 | 74.9 | 65.9 | 79.9 | 95.8 | 89.5 | 104.8 | 165.5 |
| 시작 RSS (MiB) | 4,755.2 | 4,155.3 | 3,782.7 | 2,805.8 | 2,594.1 | 1,874.6 | 1,649.6 | 1,621.2 | 1,633.3 | 2,711.4 |
| 종료 RSS (MiB) | 4,755.4 | 4,155.5 | 3,789.8 | 2,805.9 | 2,595.4 | 1,874.6 | 1,650.0 | 1,625.4 | 1,633.4 | 2,789.5 |
| 관측 최대 RSS (MiB) | 4,755.4 | 4,155.5 | 3,789.8 | 2,805.9 | 2,595.4 | 1,874.6 | 1,654.4 | 1,629.8 | 1,637.8 | 2,789.5 |
| 프로세스 읽기 횟수 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 6 |
| 프로세스 읽기 (B) | 0 | 0 | 2,861 | 0 | 0 | 2,862 | 0 | 0 | 2,859 | 4,836 |
| 프로세스 쓰기 횟수 | 24 | 2 | 4 | 4 | 8 | 0 | 0 | 0 | 0 | 30 |
| 프로세스 쓰기 (B) | 192,664 | 16,505 | 31,997 | 40,306 | 62,584 | 0 | 0 | 0 | 0 | 50,384 |
| 봇 수신 전송량 (B) | 700,545 | 700,188 | 700,423 | 677,131 | 676,921 | 675,832 | 848,294 | 848,656 | 845,036 | 1,131,285 |
| 압축 해제 후 수신량 (B) | 4,722,819 | 4,722,553 | 4,722,725 | 4,429,792 | 4,429,785 | 4,430,149 | 7,752,474 | 7,752,727 | 7,709,841 | 9,785,872 |
| 전체 수신 패킷 | 187 | 147 | 169 | 227 | 186 | 138 | 479 | 442 | 482 | 331 |
| 월드 갱신 패킷 | 101 | 102 | 102 | 101 | 102 | 102 | 246 | 245 | 246 | 288 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 변경 패킷 | 0 | 1 | 0 | 1 | 0 | 2 | 2 | 1 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 2 | 0 | 0 | 0 | 1 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 144 | 144 | 144 | 144 |
| 마지막 월드 패킷 (ms) | 1,014.7 | 1,566.5 | 1,036.8 | 628.3 | 662.9 | 1,805.5 | 1,291.5 | 623.4 | 689.1 | 923.8 |
| 평균 MSPT (ms) | 4.55 | 4.35 | 4.15 | 24.5 | 24.5 | 27.9 | 2.97 | 3.23 | 3.58 | 4.20 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 49.9 | 50.0 | 50.0 | 50.2 | 50.0 | 50.0 | 50.0 | 49.9 |
| 관측 틱 수 | 21.0 | 22.0 | 22.0 | 27.0 | 27.0 | 27.0 | 22.0 | 22.0 | 22.0 | 17.0 |
| 안정 확인 종료 (ms) | 1,046.7 | 1,068.9 | 1,063.7 | 1,326.3 | 1,327.4 | 1,352.8 | 1,090.7 | 1,066.2 | 1,088.8 | 814.4 |
| 시작 사용 힙 (MiB) | 1,803.0 | 1,404.0 | 1,723.0 | 1,828.0 | 1,048.0 | 831.0 | 1,072.0 | 885.0 | 783.0 | 2,163.0 |
| 관측 최대 사용 힙 (MiB) | 1,855.0 | 1,450.0 | 1,775.0 | 1,896.0 | 1,112.0 | 897.0 | 1,120.0 | 933.0 | 833.0 | 2,242.0 |
| 전체 스레드 할당량 (MiB) | 50.5 | 39.4 | 45.2 | 67.2 | 65.0 | 66.3 | 49.7 | 49.3 | 49.6 | 76.8 |
| 조명 안정 이후 완료까지 (ms) | 345.2 | 347.8 | 348.2 | 0.00 | 0.00 | 0.00 | 348.8 | 296.9 | 248.0 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 73.9 | 67.5 | 69.8 | 72.3 | 70.5 | 90.7 | 66.4 | 71.9 | 80.8 | — |
| 높이맵 재구성 | 65.3 | 59.6 | 62.1 | 65.3 | 63.8 | 82.5 | 59.7 | 61.7 | 73.4 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 1.05 | — | — | 1.33 | — | — | 1.66 | — |
| 조명 검사 등록 | 0.06 | 0.06 | 0.06 | 0.27 | 0.26 | 0.38 | 0.32 | 0.53 | 0.28 | — |
| 벌크 하늘광 제출 | 1.87 | 2.09 | 2.16 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.41 | 0.46 | 0.35 | — |
| ScalableLux 동기 갱신 | — | — | — | 529.3 | 534.6 | 635.1 | — | — | — | — |
| 틱별 전송 처리 | 8.93 | 9.79 | 9.22 | 13.7 | 11.4 | 11.1 | 10.9 | 12.6 | 13.2 | — |
| 청크별 전송 처리 | 7.14 | 7.76 | 7.18 | 11.1 | 8.80 | 8.60 | 7.30 | 8.96 | 9.05 | — |
| 청크 패킷 생성 | 6.55 | 7.09 | 6.65 | 10.3 | 8.02 | 7.20 | 6.56 | 8.33 | 8.36 | — |
| 청크 패킷 전송 요청 | 0.38 | 0.45 | 0.42 | 0.62 | 0.53 | 0.54 | 0.55 | 0.49 | 0.57 | — |
| 청크별 쓰기 대기 합계 | 41,180.7 | 43,946.7 | 39,991.6 | 44,910.2 | 46,281.6 | 50,466.4 | 37,356.8 | 42,502.8 | 47,252.7 | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 192.1 | 188.0 | 185.5 | 199.5 | 178.9 | 187.0 | 126.3 | 136.3 | 143.8 |
| 완료 (ms) | 635.5 | 635.8 | 635.2 | 961.8 | 937.2 | 944.7 | 617.9 | 643.5 | 645.5 |
| 표본 일치까지 (틱) | 4 | 4 | 4 | 4 | 3 | 3 | 3 | 3 | 3 |
| P99 MSPT (ms) | 20.7 | 9.45 | 11.5 | 59.5 | 56.4 | 51.5 | 6.57 | 5.23 | 5.17 |
| 표본 일치까지 최대 MSPT (ms) | 7.89 | 7.25 | 6.93 | 45.6 | 42.6 | 40.5 | 3.65 | 3.45 | 3.58 |
| 완료까지 최대 MSPT (ms) | 20.7 | 9.45 | 11.5 | 59.5 | 56.4 | 51.5 | 6.57 | 5.23 | 5.17 |
| 표본 일치까지 최대 틱 간격 (ms) | 52.4 | 54.0 | 51.9 | 90.8 | 85.5 | 85.9 | 52.1 | 53.6 | 50.8 |
| 완료까지 최대 틱 간격 (ms) | 53.2 | 61.7 | 58.0 | 90.8 | 85.5 | 85.9 | 52.3 | 56.9 | 64.5 |
| 작업 대기열 안정 (ms) | 192.1 | 188.0 | 185.5 | 199.5 | 178.9 | 187.0 | 126.3 | 136.3 | 143.8 |
| 조명 안정 (ms) | 311.3 | 300.3 | 285.3 | 961.8 | 937.2 | 944.7 | 381.1 | 388.0 | 382.6 |
| 전송 대기열 안정 (ms) | 635.5 | 635.8 | 635.2 | 664.1 | 691.7 | 688.9 | 617.9 | 643.5 | 645.5 |
| 대상 블록 처리량 (백만 블록/s) | 6.45 | 6.44 | 6.45 | 4.26 | 4.37 | 4.34 | 6.63 | 6.37 | 6.35 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 1,198.0 | 967.0 | 1,620.0 | 1,754.0 | 2,130.0 | 783.0 | 907.0 | 969.0 | 903.0 |
| 프로세스 관측 구간 (ms) | 1,259.5 | 1,257.4 | 1,257.8 | 1,564.6 | 1,524.9 | 1,551.3 | 1,257.4 | 1,258.0 | 1,257.3 |
| 사용자 CPU 시간 (ms) | 1,218.8 | 1,140.6 | 796.9 | 1,281.2 | 1,281.2 | 1,140.6 | 1,281.2 | 1,437.5 | 1,234.4 |
| 커널 CPU 시간 (ms) | 156.2 | 187.5 | 93.8 | 93.8 | 93.8 | 62.5 | 203.1 | 109.4 | 109.4 |
| 평균 CPU 사용률 (%, 코어 기준) | 109.2 | 106.9 | 69.6 | 87.5 | 86.5 | 77.6 | 121.8 | 117.9 | 107.0 |
| 시작 RSS (MiB) | 3,751.5 | 2,373.5 | 3,087.3 | 2,485.7 | 2,662.9 | 2,697.7 | 1,624.2 | 1,634.9 | 1,643.9 |
| 종료 RSS (MiB) | 3,768.8 | 2,373.6 | 3,136.5 | 2,485.7 | 2,734.3 | 2,697.7 | 1,631.0 | 1,634.4 | 1,645.1 |
| 관측 최대 RSS (MiB) | 3,768.8 | 2,373.6 | 3,136.5 | 2,485.8 | 2,734.3 | 2,697.7 | 1,631.2 | 1,638.4 | 1,646.3 |
| 프로세스 읽기 횟수 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 1 |
| 프로세스 읽기 (B) | 0 | 0 | 2,859 | 0 | 0 | 2,859 | 0 | 0 | 2,858 |
| 프로세스 쓰기 횟수 | 247 | 0 | 10 | 0 | 0 | 0 | 0 | 0 | 0 |
| 프로세스 쓰기 (B) | 2,036,143 | 0 | 89,068 | 0 | 0 | 0 | 0 | 0 | 0 |
| 봇 수신 전송량 (B) | 699,027 | 699,899 | 699,281 | 675,721 | 676,769 | 676,688 | 845,612 | 844,115 | 845,431 |
| 압축 해제 후 수신량 (B) | 4,720,391 | 4,721,096 | 4,720,601 | 4,435,542 | 4,427,605 | 4,427,548 | 7,742,256 | 7,695,549 | 7,721,640 |
| 전체 수신 패킷 | 145 | 227 | 167 | 176 | 198 | 186 | 430 | 441 | 469 |
| 월드 갱신 패킷 | 100 | 103 | 100 | 104 | 100 | 100 | 245 | 244 | 245 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 |
| 섹션 변경 패킷 | 0 | 1 | 0 | 2 | 0 | 0 | 0 | 0 | 1 |
| 블록 갱신 패킷 | 0 | 2 | 0 | 0 | 0 | 0 | 1 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 144 | 144 | 144 |
| 마지막 월드 패킷 (ms) | 636.7 | 697.9 | 636.6 | 1,180.6 | 663.9 | 685.3 | 634.8 | 644.9 | 1,049.3 |
| 평균 MSPT (ms) | 7.95 | 6.07 | 5.72 | 30.5 | 30.1 | 27.1 | 3.72 | 3.41 | 3.10 |
| 평균 틱 간격 (ms) | 49.9 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 |
| 관측 틱 수 | 22.0 | 22.0 | 22.0 | 28.0 | 27.0 | 27.0 | 22.0 | 22.0 | 22.0 |
| 안정 확인 종료 (ms) | 1,086.2 | 1,084.5 | 1,081.8 | 1,367.0 | 1,335.6 | 1,347.9 | 1,065.9 | 1,094.1 | 1,094.9 |
| 시작 사용 힙 (MiB) | 1,070.0 | 930.0 | 1,572.0 | 1,642.0 | 2,056.0 | 715.0 | 855.0 | 917.0 | 851.0 |
| 관측 최대 사용 힙 (MiB) | 1,198.0 | 967.0 | 1,620.0 | 1,754.0 | 2,130.0 | 783.0 | 907.0 | 969.0 | 903.0 |
| 전체 스레드 할당량 (MiB) | 124.8 | 38.7 | 46.2 | 69.7 | 69.3 | 69.8 | 52.5 | 52.6 | 52.9 |
| 조명 안정 이후 완료까지 (ms) | 315.7 | 348.6 | 347.3 | 0.00 | 0.00 | 0.00 | 248.3 | 248.2 | 244.2 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 113.8 | 117.7 | 128.3 | 92.3 | 92.2 | 91.9 | 82.0 | 78.3 | 80.1 |
| 높이맵 재구성 | 102.1 | 105.2 | 112.2 | 82.9 | 82.5 | 83.1 | 73.2 | 69.8 | 70.4 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 1.20 | — | — | 1.31 | — | — | 1.47 |
| 조명 검사 등록 | 0.10 | 0.10 | 0.11 | 0.38 | 0.35 | 0.30 | 0.33 | 0.36 | 0.53 |
| 벌크 하늘광 제출 | 2.54 | 2.37 | 2.71 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.34 | 0.42 | 0.36 |
| ScalableLux 동기 갱신 | — | — | — | 687.4 | 671.8 | 641.2 | — | — | — |
| 틱별 전송 처리 | 14.6 | 13.9 | 13.3 | 13.1 | 12.0 | 11.4 | 13.1 | 12.4 | 11.5 |
| 청크별 전송 처리 | 12.1 | 11.0 | 10.6 | 10.5 | 9.65 | 9.01 | 9.32 | 8.99 | 8.32 |
| 청크 패킷 생성 | 10.4 | 9.82 | 9.80 | 9.48 | 8.75 | 8.17 | 8.33 | 7.91 | 7.47 |
| 청크 패킷 전송 요청 | 0.76 | 0.78 | 0.48 | 0.53 | 0.54 | 0.53 | 0.49 | 0.57 | 0.39 |
| 청크별 쓰기 대기 합계 | 86,126.8 | 79,998.4 | 79,927.5 | 59,635.9 | 55,413.1 | 55,409.3 | 48,363.8 | 41,367.9 | 45,404.0 |

</details>

<details>
<summary>혼합 재료 채우기</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 657.0 | 714.0 | 660.7 | 964.5 | 915.7 | 1,103.4 | 880.2 | 855.7 | 1,039.2 | 139.5 |
| 완료 (ms) | 1,735.7 | 1,711.5 | 1,806.0 | 1,692.8 | 1,666.2 | 1,789.8 | 1,080.1 | 1,109.6 | 1,277.3 | 539.4 |
| 표본 일치까지 (틱) | 14 | 15 | 13 | 18 | 18 | 20 | 18 | 18 | 20 | 3 |
| P99 MSPT (ms) | 9.53 | 18.9 | 8.86 | 54.1 | 50.9 | 55.3 | 6.94 | 7.99 | 5.14 | 15.6 |
| 표본 일치까지 최대 MSPT (ms) | 7.30 | 16.8 | 7.77 | 54.1 | 49.1 | 48.3 | 6.94 | 6.83 | 4.51 | 7.30 |
| 완료까지 최대 MSPT (ms) | 9.53 | 18.9 | 8.86 | 54.1 | 50.9 | 55.3 | 6.94 | 7.99 | 5.14 | 15.6 |
| 표본 일치까지 최대 틱 간격 (ms) | 54.8 | 64.0 | 70.9 | 89.4 | 91.1 | 143.7 | 52.3 | 52.5 | 103.6 | 69.0 |
| 완료까지 최대 틱 간격 (ms) | 56.5 | 64.1 | 70.9 | 89.4 | 91.1 | 143.7 | 52.3 | 56.3 | 103.6 | 69.0 |
| 작업 대기열 안정 (ms) | 657.0 | 714.0 | 660.7 | 964.5 | 915.7 | 1,103.4 | 880.2 | 855.7 | 1,039.2 | 539.4 |
| 조명 안정 (ms) | 1,735.7 | 1,711.5 | 1,806.0 | 1,692.8 | 1,666.2 | 1,789.8 | 1,080.1 | 1,109.6 | 1,277.3 | 139.5 |
| 전송 대기열 안정 (ms) | 906.8 | 962.8 | 888.1 | 1,213.5 | 1,134.2 | 1,296.7 | 1,080.1 | 1,109.6 | 1,226.2 | — |
| 대상 블록 처리량 (백만 블록/s) | 2.36 | 2.39 | 2.27 | 2.42 | 2.46 | 2.29 | 3.79 | 3.69 | 3.21 | 7.59 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 2,424.0 | 1,166.0 | 2,180.0 | 1,320.0 | 1,292.0 | 1,057.0 | 1,120.0 | 1,075.0 | 995.0 | 2,381.0 |
| 프로세스 관측 구간 (ms) | 2,265.6 | 2,264.5 | 2,280.2 | 2,300.6 | 2,289.0 | 2,348.8 | 1,761.7 | 1,760.2 | 1,789.9 | 1,006.3 |
| 사용자 CPU 시간 (ms) | 5,375.0 | 5,234.4 | 5,890.6 | 6,250.0 | 5,421.9 | 5,562.5 | 4,468.8 | 5,031.2 | 5,312.5 | 2,562.5 |
| 커널 CPU 시간 (ms) | 375.0 | 281.2 | 312.5 | 343.8 | 375.0 | 484.4 | 375.0 | 296.9 | 406.2 | 453.1 |
| 평균 CPU 사용률 (%, 코어 기준) | 248.3 | 219.4 | 269.5 | 289.2 | 255.3 | 252.1 | 285.9 | 302.7 | 285.0 | 271.1 |
| 시작 RSS (MiB) | 4,755.8 | 4,155.5 | 3,793.4 | 2,806.0 | 2,596.0 | 1,874.5 | 1,650.0 | 1,625.7 | 1,633.6 | 2,823.5 |
| 종료 RSS (MiB) | 4,788.4 | 4,206.0 | 3,919.5 | 2,856.2 | 2,643.8 | 2,042.9 | 1,725.1 | 1,715.8 | 1,696.2 | 2,976.5 |
| 관측 최대 RSS (MiB) | 4,788.5 | 4,301.7 | 3,919.5 | 2,856.2 | 2,643.9 | 2,042.9 | 1,725.1 | 1,715.8 | 1,696.2 | 2,976.5 |
| 프로세스 읽기 횟수 | 18 | 18 | 18 | 22 | 22 | 22 | 22 | 22 | 23 | 20 |
| 프로세스 읽기 (B) | 17,381 | 17,381 | 17,381 | 19,475 | 19,475 | 19,475 | 19,475 | 19,475 | 19,615 | 28,028 |
| 프로세스 쓰기 횟수 | 44 | 59 | 40 | 188 | 22 | 18 | 1 | 0 | 17 | 43 |
| 프로세스 쓰기 (B) | 279,711 | 230,031 | 1,159,733 | 1,686,937 | 220,636 | 947,066 | 280 | 0 | 930,398 | 4,646,512 |
| 봇 수신 전송량 (B) | 1,397,082 | 1,396,182 | 1,396,165 | 1,389,543 | 1,388,619 | 1,388,904 | 1,504,928 | 1,504,293 | 1,509,689 | 1,786,939 |
| 압축 해제 후 수신량 (B) | 7,741,479 | 7,588,584 | 7,670,694 | 6,777,487 | 6,774,204 | 6,778,694 | 10,399,397 | 10,389,046 | 10,422,075 | 13,050,179 |
| 전체 수신 패킷 | 290 | 298 | 279 | 306 | 263 | 233 | 485 | 470 | 511 | 297 |
| 월드 갱신 패킷 | 104 | 101 | 100 | 104 | 101 | 102 | 244 | 244 | 246 | 288 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 2 | 1 | 0 | 0 | 0 | 1 | 0 |
| 블록 갱신 패킷 | 4 | 0 | 0 | 2 | 0 | 2 | 0 | 0 | 2 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 144 | 144 | 144 | 144 |
| 마지막 월드 패킷 (ms) | 2,129.5 | 1,108.6 | 908.6 | 1,958.5 | 1,448.8 | 1,988.3 | 1,389.5 | 1,323.5 | 1,472.2 | 1,299.6 |
| 평균 MSPT (ms) | 4.36 | 4.83 | 4.56 | 19.9 | 17.1 | 17.4 | 3.07 | 3.02 | 3.10 | 3.98 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 49.8 | 50.0 | 50.0 | 49.8 |
| 관측 틱 수 | 44.0 | 44.0 | 46.0 | 42.0 | 42.0 | 44.0 | 31.0 | 32.0 | 35.0 | 20.0 |
| 안정 확인 종료 (ms) | 2,185.8 | 2,159.4 | 2,255.8 | 2,100.8 | 2,071.3 | 2,192.8 | 1,529.9 | 1,553.4 | 1,726.8 | 988.4 |
| 시작 사용 힙 (MiB) | 1,879.0 | 1,472.0 | 1,464.0 | 1,914.0 | 1,140.0 | 913.0 | 1,128.0 | 943.0 | 841.0 | 2,277.0 |
| 관측 최대 사용 힙 (MiB) | 2,535.0 | 2,036.0 | 2,180.0 | 2,076.0 | 1,292.0 | 1,057.0 | 1,128.0 | 1,095.0 | 995.0 | 2,433.0 |
| 전체 스레드 할당량 (MiB) | 570.2 | 561.6 | 564.3 | 255.1 | 155.5 | 146.4 | 153.5 | 154.1 | 154.0 | 156.2 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 398.0 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | 172.7 | 170.9 | 164.0 | 176.9 | 213.9 | 214.1 | 156.3 | 172.0 | 205.8 | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 25.9 | 26.6 | 25.4 | 32.1 | 34.0 | 38.7 | 28.5 | 27.2 | 35.1 | — |
| 혼합 섹션 준비 | 207.3 | 210.3 | 184.3 | 281.4 | 305.0 | 374.4 | 270.9 | 249.0 | 334.6 | — |
| 패턴 평가·제출 포함 | 588.4 | 626.2 | 576.1 | 832.8 | 807.0 | 939.8 | 789.4 | 774.8 | 921.5 | — |
| 섹션 이력 캡처 | 36.7 | 36.7 | 36.9 | 54.2 | 59.3 | 58.7 | 53.2 | 49.2 | 60.1 | — |
| 이력 직렬화 | — | — | 58.4 | — | — | 92.2 | — | — | 94.0 | — |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.11 | 0.09 | 0.09 | 0.55 | 0.43 | 0.46 | 0.41 | 0.42 | 0.64 | — |
| 벌크 하늘광 제출 | 1.88 | 1.90 | 1.72 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.35 | 0.31 | 0.46 | — |
| ScalableLux 동기 갱신 | — | — | — | 462.8 | 476.5 | 530.9 | — | — | — | — |
| 틱별 전송 처리 | 12.2 | 12.7 | 12.1 | 18.4 | 16.9 | 17.7 | 13.9 | 13.5 | 15.5 | — |
| 청크별 전송 처리 | 9.95 | 10.4 | 10.1 | 14.4 | 14.2 | 15.2 | 10.9 | 10.4 | 11.8 | — |
| 청크 패킷 생성 | 9.05 | 9.45 | 9.40 | 13.0 | 13.1 | 13.7 | 9.85 | 9.52 | 11.0 | — |
| 청크 패킷 전송 요청 | 0.66 | 0.66 | 0.51 | 1.05 | 0.82 | 0.80 | 0.81 | 0.74 | 0.73 | — |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 1,127.5 | 1,193.3 | 1,368.2 | 1,080.0 | 1,182.2 | 1,177.7 | 1,072.8 | 1,073.1 | 1,122.2 |
| 완료 (ms) | 2,975.5 | 3,019.2 | 3,070.1 | 1,832.4 | 1,924.3 | 1,858.5 | 1,322.3 | 1,321.8 | 1,416.6 |
| 표본 일치까지 (틱) | 23 | 24 | 26 | 21 | 23 | 22 | 22 | 22 | 22 |
| P99 MSPT (ms) | 10.8 | 15.1 | 28.6 | 53.7 | 59.9 | 58.6 | 9.31 | 7.49 | 9.14 |
| 표본 일치까지 최대 MSPT (ms) | 9.49 | 13.5 | 14.3 | 52.0 | 59.9 | 51.6 | 9.31 | 5.04 | 9.14 |
| 완료까지 최대 MSPT (ms) | 10.8 | 15.1 | 28.6 | 53.7 | 59.9 | 58.6 | 9.31 | 7.49 | 9.14 |
| 표본 일치까지 최대 틱 간격 (ms) | 53.4 | 58.8 | 134.4 | 95.0 | 102.8 | 170.0 | 56.2 | 57.1 | 116.9 |
| 완료까지 최대 틱 간격 (ms) | 56.1 | 64.1 | 134.4 | 95.0 | 102.8 | 170.0 | 56.2 | 57.1 | 116.9 |
| 작업 대기열 안정 (ms) | 1,127.5 | 1,193.3 | 1,368.2 | 1,080.0 | 1,182.2 | 1,177.7 | 1,072.8 | 1,073.1 | 1,122.2 |
| 조명 안정 (ms) | 2,975.5 | 3,019.2 | 3,070.1 | 1,832.4 | 1,924.3 | 1,858.5 | 1,322.3 | 1,321.8 | 1,416.6 |
| 전송 대기열 안정 (ms) | 1,375.8 | 1,435.2 | 1,526.5 | 1,298.7 | 1,444.8 | 1,390.9 | 1,322.3 | 1,321.8 | 1,307.9 |
| 대상 블록 처리량 (백만 블록/s) | 1.38 | 1.36 | 1.33 | 2.24 | 2.13 | 2.20 | 3.10 | 3.10 | 2.89 |
| GC 횟수 | 0 | 0 | 0 | 0 | 3 | 0 | 0 | 1 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 44.0 | 0.00 | 0.00 | 6.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 1,849.0 | 2,061.0 | 2,300.0 | 1,068.0 | 727.0 | 1,017.0 | 1,121.0 | 785.0 | 1,095.0 |
| 프로세스 관측 구간 (ms) | 3,589.8 | 3,595.0 | 3,632.1 | 2,387.1 | 2,370.3 | 2,351.5 | 1,788.2 | 1,774.8 | 1,872.8 |
| 사용자 CPU 시간 (ms) | 9,968.8 | 10,375.0 | 11,156.2 | 7,015.6 | 8,343.8 | 6,578.1 | 5,796.9 | 5,109.4 | 5,890.6 |
| 커널 CPU 시간 (ms) | 687.5 | 906.2 | 781.2 | 484.4 | 531.2 | 500.0 | 421.9 | 375.0 | 421.9 |
| 평균 CPU 사용률 (%, 코어 기준) | 310.4 | 318.2 | 342.9 | 322.2 | 362.4 | 293.5 | 327.6 | 355.1 | 360.9 |
| 시작 RSS (MiB) | 3,768.8 | 2,373.2 | 3,198.1 | 2,485.7 | 2,757.3 | 2,697.7 | 1,629.8 | 1,635.4 | 1,645.3 |
| 종료 RSS (MiB) | 4,107.1 | 2,763.4 | 3,517.6 | 2,554.0 | 2,998.5 | 2,703.0 | 1,677.1 | 1,677.4 | 1,661.1 |
| 관측 최대 RSS (MiB) | 4,107.1 | 2,763.4 | 3,517.6 | 2,554.0 | 3,007.7 | 2,712.8 | 1,677.7 | 1,677.4 | 1,661.9 |
| 프로세스 읽기 횟수 | 18 | 18 | 20 | 22 | 22 | 24 | 22 | 22 | 23 |
| 프로세스 읽기 (B) | 17,657 | 17,657 | 18,672 | 19,751 | 19,751 | 19,953 | 19,751 | 19,751 | 19,891 |
| 프로세스 쓰기 횟수 | 37 | 14 | 162 | 41 | 121 | 42 | 0 | 14 | 17 |
| 프로세스 쓰기 (B) | 194,371 | 141,873 | 2,396,291 | 302,505 | 926,914 | 1,188,130 | 0 | 1,514 | 930,627 |
| 봇 수신 전송량 (B) | 1,397,809 | 1,406,497 | 1,400,943 | 1,388,771 | 1,388,702 | 1,388,154 | 1,509,544 | 1,507,834 | 1,511,570 |
| 압축 해제 후 수신량 (B) | 7,690,115 | 8,042,483 | 7,760,740 | 6,774,769 | 6,773,328 | 6,773,909 | 10,426,561 | 10,427,544 | 10,421,275 |
| 전체 수신 패킷 | 235 | 334 | 392 | 235 | 263 | 156 | 525 | 515 | 582 |
| 월드 갱신 패킷 | 101 | 109 | 102 | 102 | 102 | 101 | 245 | 245 | 244 |
| 청크 패킷 | 100 | 101 | 100 | 100 | 100 | 100 | 100 | 100 | 100 |
| 섹션 변경 패킷 | 0 | 2 | 1 | 0 | 1 | 1 | 1 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 3 | 1 | 2 | 2 | 0 | 0 | 1 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 144 | 144 | 144 |
| 마지막 월드 패킷 (ms) | 3,047.3 | 2,881.0 | 3,338.4 | 1,396.9 | 1,454.5 | 1,406.3 | 1,804.2 | 1,407.9 | 1,426.8 |
| 평균 MSPT (ms) | 5.56 | 5.68 | 8.01 | 18.4 | 19.8 | 18.3 | 3.64 | 3.50 | 3.48 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.3 | 50.0 | 50.1 | 49.9 | 50.0 | 50.1 | 50.0 |
| 관측 틱 수 | 69.0 | 70.0 | 71.0 | 45.0 | 47.0 | 46.0 | 36.0 | 36.0 | 38.0 |
| 안정 확인 종료 (ms) | 3,426.2 | 3,472.3 | 3,537.9 | 2,228.1 | 2,309.5 | 2,270.0 | 1,770.3 | 1,769.4 | 1,866.1 |
| 시작 사용 힙 (MiB) | 1,215.0 | 1,091.0 | 1,334.0 | 1,770.0 | 2,154.0 | 805.0 | 915.0 | 977.0 | 913.0 |
| 관측 최대 사용 힙 (MiB) | 1,849.0 | 2,061.0 | 2,300.0 | 1,770.0 | 2,154.0 | 1,017.0 | 1,121.0 | 1,151.0 | 1,113.0 |
| 전체 스레드 할당량 (MiB) | 744.6 | 793.6 | 904.2 | 212.4 | 223.1 | 210.0 | 204.4 | 205.6 | 204.4 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | 744.4 | 788.8 | 839.5 | 406.8 | 375.4 | 410.0 | 386.0 | 325.4 | 322.5 |
| 섹션 복원 | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 46.1 | 45.6 | 49.6 | 40.0 | 40.9 | 41.2 | 36.7 | 35.9 | 37.3 |
| 혼합 섹션 준비 | 413.8 | 324.1 | 465.2 | 358.8 | 298.6 | 356.3 | 320.2 | 330.2 | 342.8 |
| 패턴 평가·제출 포함 | 1,051.1 | 845.4 | 1,024.4 | 981.2 | 1,061.9 | 1,002.4 | 996.3 | 991.3 | 985.0 |
| 섹션 이력 캡처 | 74.5 | 75.6 | 70.7 | 78.1 | 74.0 | 88.2 | 84.0 | 70.6 | 88.3 |
| 이력 직렬화 | — | — | 104.8 | — | — | 98.5 | — | — | 96.3 |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 9.96 | 11.5 | 12.0 | 0.52 | 0.65 | 0.59 | 0.51 | 0.64 | 0.65 |
| 벌크 하늘광 제출 | — | — | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.34 | 0.38 | 0.49 |
| ScalableLux 동기 갱신 | — | — | — | 539.6 | 552.8 | 545.9 | — | — | — |
| 틱별 전송 처리 | 17.0 | 17.5 | 22.2 | 16.7 | 19.6 | 14.6 | 15.9 | 15.8 | 16.8 |
| 청크별 전송 처리 | 14.0 | 14.6 | 18.0 | 14.2 | 17.0 | 12.3 | 12.7 | 12.2 | 13.5 |
| 청크 패킷 생성 | 12.7 | 13.0 | 15.5 | 12.7 | 15.2 | 11.4 | 11.6 | 11.0 | 12.1 |
| 청크 패킷 전송 요청 | 0.98 | 1.19 | 1.28 | 1.09 | 0.98 | 1.05 | 0.73 | 1.02 | 0.76 |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — |

</details>

<details>
<summary>혼합 재료 실행 취소</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 201.1 | 223.9 | 363.1 | 249.7 | 253.8 | 450.0 | 145.6 | 183.4 | 304.8 | 401.2 |
| 완료 (ms) | 649.5 | 620.7 | 659.4 | 1,003.8 | 1,042.5 | 1,183.5 | 648.8 | 629.3 | 655.6 | 401.2 |
| 표본 일치까지 (틱) | 4 | 5 | 8 | 5 | 4 | 8 | 3 | 4 | 7 | 9 |
| P99 MSPT (ms) | 6.11 | 6.14 | 8.23 | 49.5 | 48.5 | 69.0 | 7.98 | 5.05 | 7.67 | 15.6 |
| 표본 일치까지 최대 MSPT (ms) | 5.83 | 6.07 | 8.23 | 38.0 | 41.7 | 61.2 | 3.74 | 3.59 | 3.73 | 4.19 |
| 완료까지 최대 MSPT (ms) | 6.11 | 6.14 | 8.23 | 49.5 | 48.5 | 69.0 | 7.98 | 5.05 | 7.67 | 15.6 |
| 표본 일치까지 최대 틱 간격 (ms) | 52.2 | 54.0 | 52.9 | 83.0 | 87.0 | 98.9 | 52.0 | 50.9 | 51.5 | 54.9 |
| 완료까지 최대 틱 간격 (ms) | 52.9 | 54.0 | 53.5 | 83.0 | 87.0 | 98.9 | 54.0 | 53.2 | 63.5 | 63.1 |
| 작업 대기열 안정 (ms) | 201.1 | 223.9 | 363.1 | 249.7 | 253.8 | 450.0 | 145.6 | 183.4 | 304.8 | 401.2 |
| 조명 안정 (ms) | 349.9 | 418.2 | 559.3 | 1,003.8 | 1,042.5 | 1,183.5 | 353.4 | 437.5 | 555.4 | 401.2 |
| 전송 대기열 안정 (ms) | 649.5 | 620.7 | 659.4 | 672.2 | 691.9 | 762.2 | 648.8 | 629.3 | 655.6 | — |
| 대상 블록 처리량 (백만 블록/s) | 6.31 | 6.60 | 6.21 | 4.08 | 3.93 | 3.46 | 6.31 | 6.51 | 6.25 | 10.21 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 2,540.0 | 1,388.0 | 2,302.0 | 858.0 | 1,237.0 | 1,289.0 | 1,183.0 | 1,142.0 | 1,018.0 | 2,489.0 |
| 프로세스 관측 구간 (ms) | 1,255.2 | 1,255.1 | 1,272.6 | 1,549.9 | 1,545.1 | 1,634.1 | 1,258.1 | 1,257.7 | 1,284.2 | 1,005.0 |
| 사용자 CPU 시간 (ms) | 796.9 | 953.1 | 1,625.0 | 1,203.1 | 1,265.6 | 2,859.4 | 1,625.0 | 2,062.5 | 2,187.5 | 1,703.1 |
| 커널 CPU 시간 (ms) | 109.4 | 62.5 | 140.6 | 125.0 | 78.1 | 265.6 | 109.4 | 109.4 | 265.6 | 265.6 |
| 평균 CPU 사용률 (%, 코어 기준) | 73.5 | 85.9 | 142.4 | 88.1 | 85.2 | 192.2 | 137.9 | 172.6 | 191.0 | 194.4 |
| 시작 RSS (MiB) | 4,788.5 | 4,218.6 | 3,919.6 | 2,882.5 | 2,657.0 | 2,069.1 | 1,738.2 | 1,719.3 | 1,737.1 | 3,008.8 |
| 종료 RSS (MiB) | 4,790.6 | 4,246.4 | 3,930.6 | 2,873.8 | 2,657.1 | 2,155.6 | 1,758.4 | 1,745.8 | 1,750.2 | 3,088.2 |
| 관측 최대 RSS (MiB) | 4,792.7 | 4,246.5 | 3,933.8 | 2,882.5 | 2,657.1 | 2,202.0 | 1,758.4 | 1,764.9 | 1,764.9 | 3,088.2 |
| 프로세스 읽기 횟수 | 0 | 0 | 15 | 0 | 0 | 15 | 0 | 0 | 15 | 15 |
| 프로세스 읽기 (B) | 0 | 0 | 930,361 | 0 | 0 | 930,240 | 0 | 0 | 930,146 | 4,601,824 |
| 프로세스 쓰기 횟수 | 0 | 2 | 24 | 12 | 10 | 272 | 0 | 0 | 0 | 30 |
| 프로세스 쓰기 (B) | 0 | 18,226 | 235,551 | 110,409 | 78,988 | 2,370,747 | 0 | 0 | 0 | 50,384 |
| 봇 수신 전송량 (B) | 697,100 | 696,580 | 698,390 | 674,628 | 675,103 | 669,364 | 847,986 | 839,853 | 828,616 | 1,131,088 |
| 압축 해제 후 수신량 (B) | 4,722,512 | 4,722,943 | 5,370,551 | 4,405,358 | 4,409,412 | 4,324,257 | 7,752,240 | 7,639,976 | 7,492,928 | 9,785,703 |
| 전체 수신 패킷 | 153 | 203 | 201 | 147 | 210 | 281 | 406 | 457 | 484 | 317 |
| 월드 갱신 패킷 | 100 | 100 | 101 | 100 | 102 | 100 | 244 | 244 | 246 | 288 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 144 |
| 섹션 변경 패킷 | 0 | 0 | 1 | 0 | 1 | 0 | 0 | 0 | 1 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 0 | 2 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 144 | 144 | 144 | 144 |
| 마지막 월드 패킷 (ms) | 652.5 | 631.6 | 660.4 | 676.9 | 1,544.2 | 848.1 | 651.2 | 632.1 | 933.5 | 997.9 |
| 평균 MSPT (ms) | 3.82 | 4.16 | 4.36 | 23.2 | 23.2 | 27.6 | 3.39 | 3.15 | 3.55 | 4.01 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.0 | 50.1 | 50.0 | 50.1 | 49.9 | 50.3 | 49.9 |
| 관측 틱 수 | 22.0 | 22.0 | 23.0 | 29.0 | 28.0 | 32.0 | 22.0 | 22.0 | 23.0 | 18.0 |
| 안정 확인 종료 (ms) | 1,098.9 | 1,070.0 | 1,109.3 | 1,415.6 | 1,398.0 | 1,595.8 | 1,099.4 | 1,070.7 | 1,133.0 | 845.8 |
| 시작 사용 힙 (MiB) | 2,480.0 | 1,330.0 | 2,230.0 | 1,340.0 | 1,161.0 | 1,087.0 | 1,127.0 | 1,085.0 | 1,003.0 | 2,411.0 |
| 관측 최대 사용 힙 (MiB) | 2,540.0 | 1,388.0 | 2,302.0 | 1,353.0 | 1,237.0 | 1,289.0 | 1,183.0 | 1,142.0 | 1,065.0 | 2,489.0 |
| 전체 스레드 할당량 (MiB) | 47.6 | 48.4 | 64.5 | 77.1 | 75.2 | 199.5 | 56.7 | 56.2 | 60.4 | 78.0 |
| 조명 안정 이후 완료까지 (ms) | 299.6 | 199.4 | 100.1 | 0.00 | 0.00 | 0.00 | 296.8 | 198.8 | 108.9 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 145.9 | 149.4 | 248.4 | 141.3 | 133.0 | 220.6 | 100.1 | 107.6 | 195.5 | — |
| 높이맵 재구성 | 68.8 | 70.0 | 71.8 | 74.1 | 69.7 | 86.4 | 62.2 | 66.0 | 76.9 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 13.2 | — | — | 21.3 | — | — | 20.2 | — |
| 조명 검사 등록 | 0.09 | 0.11 | 0.14 | 0.41 | 0.38 | 0.59 | 0.40 | 0.42 | 0.49 | — |
| 벌크 하늘광 제출 | 1.65 | 1.64 | 1.79 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.37 | 0.33 | 0.35 | — |
| ScalableLux 동기 갱신 | — | — | — | 545.4 | 527.8 | 662.2 | — | — | — | — |
| 틱별 전송 처리 | 8.31 | 9.13 | 8.98 | 11.8 | 12.5 | 11.9 | 11.9 | 9.77 | 11.8 | — |
| 청크별 전송 처리 | 6.66 | 7.37 | 7.51 | 9.94 | 10.1 | 9.55 | 8.88 | 6.93 | 9.25 | — |
| 청크 패킷 생성 | 6.14 | 6.70 | 7.07 | 9.26 | 9.36 | 8.80 | 8.37 | 6.49 | 8.27 | — |
| 청크 패킷 전송 요청 | 0.38 | 0.38 | 0.34 | 0.49 | 0.50 | 0.52 | 0.36 | 0.35 | 0.54 | — |
| 청크별 쓰기 대기 합계 | 86,937.0 | 92,902.0 | 158,180.2 | 94,799.1 | 75,505.1 | 152,875.9 | 50,453.8 | 57,502.2 | 117,108.5 | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 415.7 | 431.0 | 670.4 | 247.6 | 290.4 | 545.8 | 147.2 | 199.1 | 299.6 |
| 완료 (ms) | 710.8 | 678.3 | 963.5 | 1,069.0 | 1,041.8 | 1,292.4 | 641.7 | 649.2 | 654.5 |
| 표본 일치까지 (틱) | 9 | 9 | 14 | 5 | 5 | 10 | 3 | 4 | 6 |
| P99 MSPT (ms) | 9.73 | 23.6 | 34.8 | 64.2 | 57.1 | 60.8 | 5.17 | 4.96 | 5.32 |
| 표본 일치까지 최대 MSPT (ms) | 9.73 | 7.97 | 15.6 | 35.1 | 48.2 | 51.6 | 3.01 | 4.10 | 4.68 |
| 완료까지 최대 MSPT (ms) | 9.73 | 23.6 | 34.8 | 64.2 | 57.1 | 60.8 | 5.17 | 4.96 | 5.32 |
| 표본 일치까지 최대 틱 간격 (ms) | 52.9 | 54.4 | 55.5 | 81.4 | 92.1 | 97.0 | 50.7 | 52.9 | 52.7 |
| 완료까지 최대 틱 간격 (ms) | 54.5 | 65.8 | 55.5 | 97.2 | 92.1 | 97.0 | 52.9 | 53.1 | 53.0 |
| 작업 대기열 안정 (ms) | 415.7 | 431.0 | 670.4 | 299.8 | 290.4 | 545.8 | 181.6 | 199.1 | 299.6 |
| 조명 안정 (ms) | 664.5 | 647.8 | 963.5 | 1,069.0 | 1,041.8 | 1,292.4 | 400.9 | 423.3 | 549.0 |
| 전송 대기열 안정 (ms) | 710.8 | 678.3 | 915.1 | 694.3 | 709.7 | 816.5 | 641.7 | 649.2 | 654.5 |
| 대상 블록 처리량 (백만 블록/s) | 5.76 | 6.04 | 4.25 | 3.83 | 3.93 | 3.17 | 6.38 | 6.31 | 6.26 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 1,941.0 | 2,205.0 | 2,540.0 | 1,286.0 | 890.0 | 1,239.0 | 1,158.0 | 852.0 | 1,166.0 |
| 프로세스 관측 구간 (ms) | 1,277.3 | 1,298.5 | 1,543.0 | 1,543.5 | 1,550.9 | 1,831.4 | 1,257.1 | 1,260.7 | 1,276.7 |
| 사용자 CPU 시간 (ms) | 1,703.1 | 2,156.2 | 2,734.4 | 1,453.1 | 1,343.8 | 2,406.2 | 1,109.4 | 718.8 | 1,765.6 |
| 커널 CPU 시간 (ms) | 218.8 | 156.2 | 203.1 | 109.4 | 93.8 | 218.8 | 93.8 | 93.8 | 125.0 |
| 평균 CPU 사용률 (%, 코어 기준) | 151.6 | 176.9 | 164.5 | 101.2 | 89.2 | 143.1 | 95.5 | 65.6 | 159.1 |
| 시작 RSS (MiB) | 4,094.5 | 2,763.4 | 3,502.8 | 2,558.6 | 2,998.5 | 2,704.0 | 1,653.2 | 1,678.8 | 1,650.2 |
| 종료 RSS (MiB) | 4,095.3 | 2,752.3 | 3,507.1 | 2,561.8 | 2,998.6 | 2,704.6 | 1,666.4 | 1,679.0 | 1,624.5 |
| 관측 최대 RSS (MiB) | 4,100.8 | 2,768.2 | 3,508.9 | 2,561.8 | 2,998.6 | 2,710.0 | 1,666.4 | 1,679.0 | 1,653.4 |
| 프로세스 읽기 횟수 | 0 | 0 | 15 | 2 | 0 | 15 | 0 | 0 | 15 |
| 프로세스 읽기 (B) | 0 | 0 | 930,318 | 969 | 0 | 930,177 | 0 | 0 | 930,347 |
| 프로세스 쓰기 횟수 | 40 | 62 | 14 | 38 | 0 | 20 | 0 | 0 | 0 |
| 프로세스 쓰기 (B) | 331,136 | 523,100 | 134,895 | 352,686 | 0 | 176,052 | 0 | 0 | 0 |
| 봇 수신 전송량 (B) | 698,787 | 700,656 | 702,825 | 674,137 | 674,317 | 668,454 | 845,705 | 843,302 | 827,056 |
| 압축 해제 후 수신량 (B) | 5,394,994 | 5,713,181 | 6,068,491 | 4,379,346 | 4,385,101 | 4,318,924 | 7,742,737 | 7,706,020 | 7,484,378 |
| 전체 수신 패킷 | 152 | 198 | 210 | 228 | 259 | 172 | 472 | 449 | 437 |
| 월드 갱신 패킷 | 100 | 103 | 100 | 101 | 102 | 104 | 245 | 245 | 246 |
| 청크 패킷 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 | 100 |
| 섹션 변경 패킷 | 0 | 1 | 0 | 1 | 0 | 0 | 1 | 1 | 1 |
| 블록 갱신 패킷 | 0 | 1 | 0 | 0 | 2 | 2 | 0 | 0 | 1 |
| 조명 패킷 | 0 | 0 | 0 | 0 | 0 | 0 | 144 | 144 | 144 |
| 마지막 월드 패킷 (ms) | 734.4 | 1,219.8 | 1,001.2 | 1,866.9 | 778.8 | 901.4 | 1,200.4 | 651.7 | 1,249.1 |
| 평균 MSPT (ms) | 5.28 | 6.63 | 8.27 | 26.9 | 29.3 | 26.2 | 3.08 | 3.17 | 3.16 |
| 평균 틱 간격 (ms) | 50.0 | 50.1 | 50.0 | 50.1 | 50.1 | 50.0 | 49.9 | 50.0 | 50.1 |
| 관측 틱 수 | 24.0 | 23.0 | 29.0 | 29.0 | 29.0 | 34.0 | 22.0 | 22.0 | 22.0 |
| 안정 확인 종료 (ms) | 1,160.3 | 1,130.1 | 1,413.3 | 1,453.0 | 1,456.8 | 1,697.7 | 1,090.9 | 1,098.7 | 1,104.8 |
| 시작 사용 힙 (MiB) | 1,880.0 | 2,147.0 | 2,384.0 | 1,206.0 | 812.0 | 1,155.0 | 1,127.0 | 790.0 | 1,102.0 |
| 관측 최대 사용 힙 (MiB) | 1,941.0 | 2,205.0 | 2,540.0 | 1,286.0 | 890.0 | 1,239.0 | 1,187.0 | 852.0 | 1,166.0 |
| 전체 스레드 할당량 (MiB) | 57.4 | 56.3 | 67.0 | 79.2 | 77.3 | 85.5 | 60.1 | 60.8 | 64.1 |
| 조명 안정 이후 완료까지 (ms) | 46.2 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 247.6 | 201.8 | 99.6 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 248.1 | 306.8 | 459.2 | 177.8 | 165.7 | 262.3 | 108.9 | 124.2 | 193.7 |
| 높이맵 재구성 | 110.3 | 114.8 | 121.8 | 92.6 | 88.8 | 98.2 | 62.5 | 73.0 | 74.6 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 23.1 | — | — | 21.1 | — | — | 21.0 |
| 조명 검사 등록 | 0.17 | 0.16 | 0.20 | 0.37 | 0.39 | 0.64 | 0.32 | 0.33 | 0.48 |
| 벌크 하늘광 제출 | 2.45 | 2.65 | 2.63 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.40 | 0.44 | 0.44 |
| ScalableLux 동기 갱신 | — | — | — | 648.5 | 702.8 | 691.8 | — | — | — |
| 틱별 전송 처리 | 15.2 | 12.6 | 14.3 | 13.1 | 10.7 | 12.0 | 12.1 | 14.4 | 11.6 |
| 청크별 전송 처리 | 13.2 | 10.4 | 12.4 | 10.7 | 8.42 | 10.1 | 8.98 | 9.61 | 8.67 |
| 청크 패킷 생성 | 12.4 | 9.61 | 11.3 | 9.47 | 7.71 | 9.34 | 8.26 | 8.95 | 8.16 |
| 청크 패킷 전송 요청 | 0.55 | 0.57 | 0.82 | 0.54 | 0.41 | 0.50 | 0.51 | 0.40 | 0.47 |
| 청크별 쓰기 대기 합계 | 211,666.3 | 194,379.9 | 352,590.5 | 100,038.4 | 94,563.4 | 220,914.0 | 61,418.9 | 75,975.6 | 116,694.2 |

</details>

<details>
<summary>비정렬 채우기</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 203.7 | 181.1 | 212.8 | 257.8 | 308.1 | 303.9 | 185.1 | 161.3 | 231.0 | 80.7 |
| 완료 (ms) | 1,491.2 | 1,468.7 | 1,546.0 | 1,454.6 | 1,546.8 | 1,599.5 | 935.0 | 911.9 | 938.8 | 275.2 |
| 표본 일치까지 (틱) | 4 | 4 | 4 | 5 | 5 | 5 | 4 | 4 | 5 | 2 |
| P99 MSPT (ms) | 15.8 | 16.4 | 18.1 | 64.1 | 73.0 | 77.8 | 7.11 | 5.17 | 10.0 | 25.9 |
| 표본 일치까지 최대 MSPT (ms) | 15.3 | 15.9 | 18.1 | 57.2 | 57.6 | 63.8 | 5.04 | 3.85 | 4.61 | 5.12 |
| 완료까지 최대 MSPT (ms) | 15.8 | 16.4 | 18.1 | 64.1 | 73.0 | 77.8 | 7.11 | 5.17 | 10.0 | 25.9 |
| 표본 일치까지 최대 틱 간격 (ms) | 60.1 | 61.3 | 61.1 | 94.4 | 88.7 | 105.5 | 51.7 | 51.1 | 65.2 | 52.4 |
| 완료까지 최대 틱 간격 (ms) | 60.4 | 61.3 | 61.1 | 94.4 | 88.7 | 105.5 | 55.9 | 52.3 | 65.5 | 71.7 |
| 작업 대기열 안정 (ms) | 203.7 | 181.1 | 212.8 | 257.8 | 308.1 | 303.9 | 185.1 | 161.3 | 231.0 | 275.2 |
| 조명 안정 (ms) | 1,491.2 | 1,468.7 | 1,546.0 | 1,454.6 | 1,546.8 | 1,599.5 | 589.8 | 474.0 | 616.0 | 80.7 |
| 전송 대기열 안정 (ms) | 940.5 | 912.1 | 947.8 | 949.9 | 1,005.5 | 990.1 | 935.0 | 911.9 | 938.8 | — |
| 대상 블록 처리량 (백만 블록/s) | 2.68 | 2.72 | 2.59 | 2.75 | 2.59 | 2.50 | 4.28 | 4.39 | 4.26 | 14.53 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 3,498.0 | 2,322.0 | 3,146.0 | 748.0 | 1,549.0 | 1,489.0 | 1,046.0 | 1,001.0 | 1,094.0 | 2,673.0 |
| 프로세스 관측 구간 (ms) | 2,008.9 | 2,013.0 | 2,018.7 | 2,048.8 | 2,128.4 | 2,016.8 | 1,508.7 | 1,510.4 | 1,509.5 | 753.9 |
| 사용자 CPU 시간 (ms) | 2,609.4 | 2,578.1 | 2,718.8 | 2,046.9 | 2,406.2 | 2,609.4 | 1,312.5 | 1,109.4 | 1,609.4 | 1,703.1 |
| 커널 CPU 시간 (ms) | 140.6 | 218.8 | 156.2 | 187.5 | 171.9 | 203.1 | 93.8 | 156.2 | 234.4 | 328.1 |
| 평균 CPU 사용률 (%, 코어 기준) | 137.0 | 139.1 | 141.0 | 114.8 | 128.5 | 144.8 | 96.5 | 80.7 | 122.1 | 246.6 |
| 시작 RSS (MiB) | 4,790.6 | 4,249.1 | 3,931.0 | 2,882.8 | 2,638.7 | 2,097.5 | 1,758.5 | 1,746.2 | 1,749.4 | 3,134.6 |
| 종료 RSS (MiB) | 4,916.9 | 4,333.7 | 4,412.9 | 2,923.4 | 2,638.7 | 2,097.8 | 1,758.1 | 1,724.7 | 1,606.8 | 3,208.8 |
| 관측 최대 RSS (MiB) | 4,916.9 | 4,333.7 | 4,412.9 | 2,968.1 | 2,638.8 | 2,099.7 | 1,758.5 | 1,749.3 | 1,753.7 | 3,208.8 |
| 프로세스 읽기 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 2 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 16 |
| 프로세스 쓰기 횟수 | 192 | 210 | 212 | 172 | 172 | 162 | 0 | 0 | 2 | 21 |
| 프로세스 쓰기 (B) | 1,583,222 | 1,756,384 | 1,809,514 | 1,404,951 | 1,441,951 | 1,388,246 | 0 | 0 | 54,242 | 31,066 |
| 봇 수신 전송량 (B) | 1,173,926 | 1,171,335 | 1,173,787 | 1,149,711 | 1,151,644 | 1,151,291 | 1,319,775 | 1,314,152 | 1,328,203 | 1,688,697 |
| 압축 해제 후 수신량 (B) | 10,748,308 | 10,440,239 | 10,722,749 | 9,060,064 | 9,085,121 | 9,086,758 | 15,318,473 | 15,266,586 | 15,412,605 | 18,763,336 |
| 전체 수신 패킷 | 317 | 329 | 269 | 294 | 267 | 274 | 565 | 588 | 601 | 463 |
| 월드 갱신 패킷 | 192 | 191 | 195 | 171 | 173 | 172 | 396 | 398 | 397 | 452 |
| 청크 패킷 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 225 |
| 섹션 변경 패킷 | 0 | 0 | 1 | 1 | 2 | 1 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 2 | 1 | 0 |
| 조명 패킷 | 23 | 20 | 23 | 1 | 1 | 1 | 227 | 227 | 227 | 227 |
| 마지막 월드 패킷 (ms) | 1,242.4 | 1,214.8 | 1,347.4 | 1,462.3 | 1,557.5 | 2,458.5 | 937.0 | 961.0 | 939.8 | 1,029.1 |
| 평균 MSPT (ms) | 5.22 | 5.57 | 5.86 | 31.5 | 34.7 | 38.7 | 3.10 | 2.98 | 3.52 | 5.02 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.2 | 49.9 | 50.0 | 50.0 | 50.0 |
| 관측 틱 수 | 39.0 | 39.0 | 40.0 | 38.0 | 38.0 | 38.0 | 28.0 | 28.0 | 28.0 | 15.0 |
| 안정 확인 종료 (ms) | 1,949.1 | 1,917.6 | 1,995.7 | 1,855.6 | 1,899.0 | 1,886.2 | 1,384.1 | 1,359.1 | 1,386.6 | 725.3 |
| 시작 사용 힙 (MiB) | 2,566.0 | 1,404.0 | 2,332.0 | 884.0 | 1,367.0 | 1,305.0 | 979.0 | 1,151.0 | 1,026.0 | 2,537.0 |
| 관측 최대 사용 힙 (MiB) | 3,498.0 | 2,322.0 | 3,146.0 | 1,072.0 | 1,549.0 | 1,489.0 | 1,046.0 | 1,198.0 | 1,094.0 | 2,673.0 |
| 전체 스레드 할당량 (MiB) | 708.1 | 724.4 | 657.8 | 183.5 | 186.5 | 183.5 | 68.1 | 67.5 | 68.7 | 139.9 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 343.5 | 448.2 | 298.9 | 194.5 |
| 상자 쓰기 | 78.6 | 86.1 | 79.7 | 94.5 | 113.9 | 106.7 | 101.5 | 99.1 | 156.3 | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.04 | 0.04 | 0.04 | 0.06 | 0.06 | 0.06 | 0.05 | 0.05 | 0.06 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | 9.30 | 9.16 | 9.55 | 12.7 | 13.4 | 14.6 | 12.9 | 11.0 | 15.2 | — |
| 이력 직렬화 | — | — | 10.1 | — | — | 16.0 | — | — | 14.7 | — |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 1.43 | 1.38 | 1.37 | 0.10 | 0.13 | 0.13 | 0.08 | 0.08 | 0.12 | — |
| 벌크 하늘광 제출 | 1.33 | 1.49 | 1.27 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.49 | 0.41 | 0.68 | — |
| ScalableLux 동기 갱신 | — | — | — | 928.0 | 1,061.3 | 1,183.3 | — | — | — | — |
| 틱별 전송 처리 | 16.5 | 17.7 | 17.5 | 17.5 | 19.0 | 25.4 | 19.0 | 21.8 | 22.6 | — |
| 청크별 전송 처리 | 12.7 | 14.2 | 13.5 | 13.5 | 15.4 | 21.0 | 12.9 | 14.3 | 15.7 | — |
| 청크 패킷 생성 | 11.9 | 13.3 | 12.6 | 12.2 | 14.3 | 19.4 | 12.1 | 13.3 | 14.8 | — |
| 청크 패킷 전송 요청 | 0.57 | 0.56 | 0.66 | 0.81 | 0.75 | 0.86 | 0.61 | 0.74 | 0.60 | — |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 388.1 | 390.0 | 604.2 | 392.5 | 417.6 | 449.5 | 288.2 | 261.2 | 390.8 |
| 완료 (ms) | 2,478.8 | 2,445.7 | 3,545.3 | 1,682.0 | 1,669.5 | 1,710.5 | 936.9 | 929.6 | 949.3 |
| 표본 일치까지 (틱) | 8 | 8 | 11 | 7 | 7 | 7 | 6 | 6 | 7 |
| P99 MSPT (ms) | 24.9 | 25.3 | 30.3 | 85.6 | 81.2 | 75.4 | 5.47 | 7.20 | 7.06 |
| 표본 일치까지 최대 MSPT (ms) | 21.2 | 19.8 | 21.5 | 63.9 | 67.9 | 54.6 | 4.91 | 4.23 | 6.19 |
| 완료까지 최대 MSPT (ms) | 24.9 | 25.3 | 30.3 | 85.6 | 81.2 | 75.4 | 5.47 | 7.20 | 7.06 |
| 표본 일치까지 최대 틱 간격 (ms) | 66.8 | 60.3 | 98.3 | 86.6 | 100.6 | 141.2 | 51.4 | 51.6 | 109.0 |
| 완료까지 최대 틱 간격 (ms) | 70.1 | 66.4 | 98.3 | 87.9 | 100.6 | 141.2 | 53.0 | 54.3 | 109.0 |
| 작업 대기열 안정 (ms) | 388.1 | 390.0 | 604.2 | 392.5 | 417.6 | 449.5 | 288.2 | 261.2 | 390.8 |
| 조명 안정 (ms) | 2,478.8 | 2,445.7 | 3,545.3 | 1,682.0 | 1,669.5 | 1,710.5 | 689.4 | 661.5 | 801.3 |
| 전송 대기열 안정 (ms) | 948.1 | 941.4 | 947.8 | 992.0 | 988.2 | 1,022.3 | 936.9 | 929.6 | 932.4 |
| 대상 블록 처리량 (백만 블록/s) | 1.61 | 1.64 | 1.13 | 2.38 | 2.40 | 2.34 | 4.27 | 4.30 | 4.21 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 6.00 |
| 완료 시 JVM 사용 힙 (MiB) | 2,957.0 | 3,251.0 | 3,700.0 | 1,167.0 | 1,128.0 | 1,481.0 | 946.0 | 964.0 | 837.0 |
| 프로세스 관측 구간 (ms) | 3,060.8 | 3,046.7 | 4,116.4 | 2,158.5 | 2,172.5 | 2,175.6 | 1,509.0 | 1,512.1 | 1,602.3 |
| 사용자 CPU 시간 (ms) | 5,281.2 | 4,234.4 | 5,171.9 | 2,656.2 | 2,406.2 | 2,562.5 | 1,281.2 | 1,328.1 | 1,765.6 |
| 커널 CPU 시간 (ms) | 484.4 | 437.5 | 703.1 | 156.2 | 187.5 | 203.1 | 156.2 | 125.0 | 125.0 |
| 평균 CPU 사용률 (%, 코어 기준) | 194.0 | 149.8 | 165.4 | 128.5 | 119.4 | 127.5 | 97.3 | 92.0 | 122.7 |
| 시작 RSS (MiB) | 4,095.3 | 2,757.4 | 3,507.1 | 2,588.3 | 2,999.4 | 2,704.6 | 1,666.4 | 1,679.3 | 1,636.4 |
| 종료 RSS (MiB) | 4,516.6 | 3,367.2 | 4,018.5 | 2,598.6 | 3,004.9 | 2,710.8 | 1,705.2 | 1,689.7 | 1,692.0 |
| 관측 최대 RSS (MiB) | 4,516.7 | 3,367.2 | 4,018.5 | 2,598.6 | 3,004.9 | 2,710.8 | 1,705.2 | 1,691.8 | 1,692.0 |
| 프로세스 읽기 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 프로세스 쓰기 횟수 | 196 | 222 | 221 | 172 | 168 | 177 | 0 | 0 | 25 |
| 프로세스 쓰기 (B) | 1,610,440 | 1,861,057 | 2,310,696 | 1,441,393 | 1,388,514 | 1,940,125 | 0 | 0 | 551,828 |
| 봇 수신 전송량 (B) | 1,166,101 | 1,166,105 | 1,170,256 | 1,155,065 | 1,154,385 | 1,154,360 | 1,333,455 | 1,334,512 | 1,346,635 |
| 압축 해제 후 수신량 (B) | 9,573,056 | 9,806,266 | 10,007,144 | 9,062,276 | 9,045,808 | 9,035,026 | 15,476,246 | 15,484,258 | 15,501,230 |
| 전체 수신 패킷 | 355 | 353 | 453 | 306 | 303 | 250 | 667 | 640 | 683 |
| 월드 갱신 패킷 | 182 | 185 | 196 | 170 | 171 | 170 | 397 | 398 | 399 |
| 청크 패킷 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 |
| 섹션 변경 패킷 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 0 | 1 |
| 블록 갱신 패킷 | 0 | 2 | 2 | 0 | 0 | 0 | 0 | 2 | 2 |
| 조명 패킷 | 13 | 15 | 25 | 1 | 1 | 1 | 228 | 227 | 227 |
| 마지막 월드 패킷 (ms) | 1,063.8 | 2,038.0 | 3,595.4 | 1,687.8 | 1,897.8 | 1,715.6 | 939.1 | 944.9 | 1,532.7 |
| 평균 MSPT (ms) | 6.65 | 7.32 | 7.21 | 36.5 | 34.7 | 35.5 | 3.36 | 3.56 | 3.63 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 |
| 관측 틱 수 | 59.0 | 58.0 | 80.0 | 40.0 | 40.0 | 40.0 | 28.0 | 28.0 | 28.0 |
| 안정 확인 종료 (ms) | 2,928.6 | 2,888.6 | 3,999.7 | 1,987.6 | 1,986.5 | 1,999.0 | 1,384.1 | 1,391.0 | 1,398.8 |
| 시작 사용 힙 (MiB) | 2,099.0 | 2,257.0 | 2,560.0 | 1,300.0 | 908.0 | 1,255.0 | 1,168.0 | 860.0 | 1,174.0 |
| 관측 최대 사용 힙 (MiB) | 2,957.0 | 3,251.0 | 3,700.0 | 1,518.0 | 1,128.0 | 1,481.0 | 1,204.0 | 964.0 | 1,211.0 |
| 전체 스레드 할당량 (MiB) | 658.3 | 774.8 | 930.9 | 208.1 | 207.2 | 205.7 | 95.1 | 95.2 | 95.2 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 247.5 | 247.6 | 148.0 |
| 상자 쓰기 | 211.7 | 202.4 | 313.2 | 174.3 | 207.8 | 182.6 | 153.0 | 155.2 | 196.4 |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.11 | 0.14 | 0.16 | 0.09 | 0.11 | 0.11 | 0.08 | 0.13 | 0.14 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | 11.9 | 9.60 | 11.4 | 10.9 | 11.6 | 11.8 | 10.4 | 11.3 | 11.7 |
| 이력 직렬화 | — | — | 81.0 | — | — | 72.9 | — | — | 80.7 |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 3.77 | 4.64 | 4.07 | 0.20 | 0.13 | 0.11 | 0.10 | 0.14 | 0.20 |
| 벌크 하늘광 제출 | 2.37 | 1.73 | 1.86 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.47 | 0.63 | 0.63 |
| ScalableLux 동기 갱신 | — | — | — | 1,172.1 | 1,173.1 | 1,157.5 | — | — | — |
| 틱별 전송 처리 | 21.0 | 28.8 | 26.8 | 21.9 | 20.0 | 20.5 | 23.0 | 23.6 | 23.2 |
| 청크별 전송 처리 | 17.2 | 24.5 | 21.8 | 18.2 | 16.5 | 16.5 | 16.9 | 17.7 | 16.2 |
| 청크 패킷 생성 | 15.6 | 23.0 | 20.1 | 17.1 | 15.3 | 15.2 | 15.2 | 16.3 | 15.4 |
| 청크 패킷 전송 요청 | 0.82 | 0.79 | 0.78 | 0.71 | 0.78 | 0.71 | 0.60 | 0.63 | 0.41 |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — |

</details>

<details>
<summary>비정렬 실행 취소</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 355.5 | 372.6 | 298.7 | 325.6 | 306.2 | 367.4 | 209.2 | 182.3 | 235.4 | 342.2 |
| 완료 (ms) | 1,348.9 | 1,185.2 | 1,345.7 | 1,516.6 | 1,500.7 | 1,570.9 | 859.9 | 881.0 | 912.3 | 342.2 |
| 표본 일치까지 (틱) | 7 | 8 | 6 | 6 | 6 | 7 | 5 | 4 | 5 | 7 |
| P99 MSPT (ms) | 13.9 | 15.2 | 15.8 | 56.8 | 57.8 | 61.4 | 7.13 | 4.85 | 6.68 | 22.4 |
| 표본 일치까지 최대 MSPT (ms) | 8.15 | 15.2 | 7.46 | 37.7 | 39.1 | 46.3 | 3.84 | 3.01 | 4.68 | 3.77 |
| 완료까지 최대 MSPT (ms) | 13.9 | 15.2 | 15.8 | 56.8 | 57.8 | 61.4 | 7.13 | 4.85 | 6.68 | 22.4 |
| 표본 일치까지 최대 틱 간격 (ms) | 52.9 | 52.4 | 53.2 | 83.6 | 85.9 | 90.6 | 53.9 | 50.8 | 54.9 | 53.8 |
| 완료까지 최대 틱 간격 (ms) | 60.5 | 52.5 | 60.0 | 83.6 | 85.9 | 90.6 | 55.5 | 51.7 | 54.9 | 71.2 |
| 작업 대기열 안정 (ms) | 355.5 | 372.6 | 298.7 | 325.6 | 306.2 | 367.4 | 209.2 | 182.3 | 235.4 | 342.2 |
| 조명 안정 (ms) | 1,348.9 | 1,185.2 | 1,345.7 | 1,516.6 | 1,500.7 | 1,570.9 | 508.6 | 496.6 | 586.1 | 342.2 |
| 전송 대기열 안정 (ms) | 902.0 | 920.4 | 904.3 | 923.0 | 907.0 | 933.4 | 859.9 | 881.0 | 912.3 | — |
| 대상 블록 처리량 (백만 블록/s) | 2.97 | 3.38 | 2.97 | 2.64 | 2.67 | 2.55 | 4.65 | 4.54 | 4.38 | 11.69 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 4,362.0 | 3,079.0 | 3,964.0 | 1,004.0 | 1,699.0 | 1,659.0 | 1,127.0 | 868.0 | 1,176.0 | 2,817.0 |
| 프로세스 관측 구간 (ms) | 1,799.0 | 1,774.6 | 2,039.3 | 2,030.4 | 2,092.3 | 2,117.2 | 1,510.5 | 1,507.8 | 1,508.1 | 1,004.6 |
| 사용자 CPU 시간 (ms) | 2,312.5 | 2,296.9 | 2,078.1 | 1,906.2 | 2,078.1 | 2,250.0 | 1,406.2 | 1,093.8 | 1,312.5 | 1,421.9 |
| 커널 CPU 시간 (ms) | 203.1 | 218.8 | 203.1 | 78.1 | 93.8 | 187.5 | 78.1 | 78.1 | 171.9 | 218.8 |
| 평균 CPU 사용률 (%, 코어 기준) | 139.8 | 139.5 | 129.6 | 96.3 | 104.5 | 119.5 | 101.6 | 77.7 | 98.4 | 182.0 |
| 시작 RSS (MiB) | 4,917.0 | 4,333.8 | 4,412.8 | 2,923.4 | 2,638.7 | 2,097.9 | 1,668.3 | 1,724.6 | 1,599.4 | 3,249.9 |
| 종료 RSS (MiB) | 5,369.2 | 4,403.7 | 4,793.9 | 2,923.7 | 2,638.7 | 2,204.8 | 1,668.1 | 1,724.8 | 1,625.1 | 3,349.6 |
| 관측 최대 RSS (MiB) | 5,369.2 | 4,403.7 | 4,793.9 | 2,926.5 | 2,643.6 | 2,204.8 | 1,668.5 | 1,724.8 | 1,625.1 | 3,349.6 |
| 프로세스 읽기 횟수 | 0 | 4 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 6 |
| 프로세스 읽기 (B) | 0 | 1,207 | 54,243 | 0 | 0 | 54,242 | 0 | 0 | 54,242 | 5,828 |
| 프로세스 쓰기 횟수 | 106 | 12 | 90 | 24 | 11 | 72 | 0 | 0 | 0 | 30 |
| 프로세스 쓰기 (B) | 890,866 | 104,492 | 752,583 | 198,542 | 79,959 | 620,359 | 0 | 0 | 0 | 50,384 |
| 봇 수신 전송량 (B) | 1,209,282 | 1,204,794 | 1,208,470 | 1,150,927 | 1,150,521 | 1,150,459 | 1,427,518 | 1,431,083 | 1,421,551 | 1,776,774 |
| 압축 해제 후 수신량 (B) | 11,087,885 | 11,015,520 | 11,059,476 | 8,171,065 | 8,175,287 | 8,166,599 | 12,810,557 | 12,887,436 | 12,803,740 | 15,306,659 |
| 전체 수신 패킷 | 327 | 290 | 304 | 350 | 238 | 324 | 643 | 591 | 715 | 470 |
| 월드 갱신 패킷 | 173 | 172 | 169 | 172 | 172 | 172 | 398 | 398 | 396 | 452 |
| 청크 패킷 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 225 |
| 섹션 변경 패킷 | 2 | 3 | 0 | 1 | 0 | 1 | 2 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 2 | 0 | 0 | 0 | 2 | 1 | 0 | 1 | 0 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 1 | 1 | 1 | 227 | 227 | 227 | 227 |
| 마지막 월드 패킷 (ms) | 1,400.8 | 923.1 | 909.7 | 1,807.2 | 1,595.2 | 1,577.0 | 1,607.4 | 1,281.3 | 913.3 | 1,174.3 |
| 평균 MSPT (ms) | 4.96 | 4.26 | 4.74 | 28.6 | 29.4 | 31.3 | 3.17 | 2.77 | 3.33 | 4.58 |
| 평균 틱 간격 (ms) | 50.0 | 49.7 | 49.9 | 50.0 | 50.0 | 50.4 | 49.9 | 50.0 | 50.0 | 50.1 |
| 관측 틱 수 | 36.0 | 33.0 | 36.0 | 39.0 | 39.0 | 40.0 | 27.0 | 27.0 | 28.0 | 16.0 |
| 안정 확인 종료 (ms) | 1,798.7 | 1,635.9 | 1,794.5 | 1,938.1 | 1,921.7 | 1,974.3 | 1,308.5 | 1,331.2 | 1,358.5 | 790.0 |
| 시작 사용 힙 (MiB) | 3,516.0 | 2,348.0 | 3,250.0 | 878.0 | 1,577.0 | 1,503.0 | 1,053.0 | 1,007.0 | 1,102.0 | 2,715.0 |
| 관측 최대 사용 힙 (MiB) | 4,362.0 | 3,079.0 | 3,964.0 | 1,004.0 | 1,699.0 | 1,659.0 | 1,127.0 | 1,081.0 | 1,176.0 | 2,817.0 |
| 전체 스레드 할당량 (MiB) | 648.8 | 544.3 | 621.1 | 129.6 | 124.2 | 152.8 | 73.6 | 73.3 | 74.2 | 99.0 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 350.6 | 398.2 | 307.6 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | 17.1 | 22.1 | 18.3 | 15.9 | 21.2 | 20.4 | 13.2 | 13.5 | 11.0 | — |
| 섹션 복원 | 236.1 | 245.5 | 203.0 | 161.0 | 173.9 | 187.1 | 120.7 | 124.0 | 145.2 | — |
| 높이맵 재구성 | 156.5 | 158.8 | 155.9 | 141.4 | 154.1 | 164.8 | 104.5 | 104.9 | 121.8 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 5.18 | — | — | 9.15 | — | — | 8.92 | — |
| 조명 검사 등록 | 5.85 | 6.27 | 5.87 | 0.26 | 0.25 | 0.40 | 0.22 | 0.25 | 0.28 | — |
| 벌크 하늘광 제출 | 1.69 | 1.41 | 1.68 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.64 | 0.40 | 0.50 | — |
| ScalableLux 동기 갱신 | — | — | — | 918.8 | 872.8 | 1,037.6 | — | — | — | — |
| 틱별 전송 처리 | 17.2 | 20.7 | 16.4 | 17.1 | 16.8 | 23.6 | 15.5 | 14.9 | 19.3 | — |
| 청크별 전송 처리 | 14.5 | 18.2 | 14.1 | 14.9 | 14.4 | 21.2 | 11.6 | 11.0 | 15.3 | — |
| 청크 패킷 생성 | 11.5 | 11.9 | 13.3 | 13.9 | 13.3 | 17.5 | 11.0 | 10.3 | 14.4 | — |
| 청크 패킷 전송 요청 | 0.57 | 0.58 | 0.60 | 0.68 | 0.75 | 1.07 | 0.74 | 0.53 | 0.79 | — |
| 청크별 쓰기 대기 합계 | 224,159.8 | 247,720.7 | 192,356.9 | 167,089.8 | 168,459.8 | 184,562.2 | 113,902.4 | 112,898.9 | 129,519.7 | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 688.4 | 617.7 | 727.4 | 400.2 | 427.3 | 442.1 | 309.4 | 367.6 | 361.3 |
| 완료 (ms) | 2,233.2 | 2,587.1 | 2,522.1 | 1,623.5 | 1,644.8 | 1,683.9 | 894.3 | 865.4 | 958.7 |
| 표본 일치까지 (틱) | 14 | 13 | 15 | 7 | 8 | 8 | 7 | 8 | 8 |
| P99 MSPT (ms) | 27.9 | 47.8 | 35.9 | 77.7 | 67.2 | 70.3 | 7.26 | 7.66 | 6.64 |
| 표본 일치까지 최대 MSPT (ms) | 27.9 | 32.7 | 35.9 | 50.0 | 45.4 | 46.4 | 5.26 | 5.80 | 5.80 |
| 완료까지 최대 MSPT (ms) | 27.9 | 47.8 | 35.9 | 77.7 | 67.2 | 70.3 | 7.26 | 7.66 | 6.64 |
| 표본 일치까지 최대 틱 간격 (ms) | 72.9 | 74.1 | 79.2 | 92.9 | 88.8 | 91.7 | 54.3 | 56.1 | 53.1 |
| 완료까지 최대 틱 간격 (ms) | 72.9 | 74.1 | 79.2 | 92.9 | 88.8 | 91.7 | 55.2 | 56.1 | 54.3 |
| 작업 대기열 안정 (ms) | 688.4 | 617.7 | 727.4 | 400.2 | 427.3 | 442.1 | 309.4 | 367.6 | 361.3 |
| 조명 안정 (ms) | 2,233.2 | 2,587.1 | 2,522.1 | 1,623.5 | 1,644.8 | 1,683.9 | 658.0 | 720.9 | 710.8 |
| 전송 대기열 안정 (ms) | 1,034.6 | 986.9 | 1,073.4 | 923.2 | 927.4 | 1,029.5 | 894.3 | 865.4 | 958.7 |
| 대상 블록 처리량 (백만 블록/s) | 1.79 | 1.55 | 1.59 | 2.46 | 2.43 | 2.38 | 4.47 | 4.62 | 4.17 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 3,901.0 | 4,127.0 | 1,268.0 | 1,321.0 | 1,399.0 | 1,751.0 | 939.0 | 1,050.0 | 930.0 |
| 프로세스 관측 구간 (ms) | 2,796.6 | 3,095.2 | 3,046.0 | 2,207.4 | 2,119.8 | 2,187.3 | 1,513.0 | 1,515.5 | 1,521.5 |
| 사용자 CPU 시간 (ms) | 4,000.0 | 5,531.2 | 4,093.8 | 2,687.5 | 2,265.6 | 2,875.0 | 1,203.1 | 1,421.9 | 1,718.8 |
| 커널 CPU 시간 (ms) | 406.2 | 781.2 | 421.9 | 218.8 | 187.5 | 234.4 | 156.2 | 109.4 | 156.2 |
| 평균 CPU 사용률 (%, 코어 기준) | 190.2 | 193.8 | 148.8 | 128.9 | 115.7 | 139.6 | 89.8 | 101.4 | 131.5 |
| 시작 RSS (MiB) | 4,516.6 | 3,382.5 | 4,089.7 | 2,419.2 | 3,004.8 | 2,710.8 | 1,706.3 | 1,689.6 | 1,691.9 |
| 종료 RSS (MiB) | 4,880.8 | 4,073.0 | 4,476.3 | 2,448.1 | 3,009.4 | 2,711.6 | 1,706.5 | 1,690.0 | 1,674.0 |
| 관측 최대 RSS (MiB) | 4,880.8 | 4,073.0 | 4,476.3 | 2,448.1 | 3,009.4 | 2,711.6 | 1,706.5 | 1,690.0 | 1,696.8 |
| 프로세스 읽기 횟수 | 4 | 4 | 13 | 0 | 0 | 9 | 0 | 0 | 9 |
| 프로세스 읽기 (B) | 1,207 | 1,207 | 551,508 | 0 | 0 | 550,301 | 0 | 0 | 550,301 |
| 프로세스 쓰기 횟수 | 26 | 342 | 42 | 50 | 116 | 272 | 0 | 0 | 0 |
| 프로세스 쓰기 (B) | 243,219 | 2,806,367 | 372,973 | 414,311 | 953,113 | 2,259,272 | 0 | 0 | 0 |
| 봇 수신 전송량 (B) | 1,375,326 | 1,320,830 | 1,371,376 | 1,149,713 | 1,147,479 | 1,149,898 | 1,414,321 | 1,405,725 | 1,407,990 |
| 압축 해제 후 수신량 (B) | 10,313,760 | 10,306,088 | 10,216,841 | 8,474,242 | 8,473,894 | 8,467,963 | 12,833,116 | 12,859,219 | 12,735,539 |
| 전체 수신 패킷 | 379 | 343 | 468 | 365 | 236 | 291 | 663 | 703 | 623 |
| 월드 갱신 패킷 | 223 | 207 | 227 | 170 | 170 | 170 | 397 | 399 | 398 |
| 청크 패킷 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 | 169 |
| 섹션 변경 패킷 | 54 | 36 | 55 | 0 | 0 | 0 | 1 | 1 | 1 |
| 블록 갱신 패킷 | 0 | 0 | 2 | 0 | 0 | 0 | 0 | 2 | 0 |
| 조명 패킷 | 0 | 0 | 0 | 1 | 1 | 1 | 227 | 227 | 227 |
| 마지막 월드 패킷 (ms) | 1,461.4 | 1,590.3 | 2,622.2 | 1,633.8 | 1,666.6 | 1,693.9 | 895.7 | 974.9 | 961.0 |
| 평균 MSPT (ms) | 7.04 | 10.1 | 7.07 | 31.8 | 32.4 | 33.5 | 3.20 | 3.67 | 3.60 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.0 | 49.7 | 50.0 | 50.0 | 50.0 | 50.0 |
| 관측 틱 수 | 54.0 | 61.0 | 60.0 | 40.0 | 41.0 | 41.0 | 27.0 | 27.0 | 29.0 |
| 안정 확인 종료 (ms) | 2,683.2 | 3,039.9 | 2,971.8 | 1,997.5 | 2,032.0 | 2,046.0 | 1,342.4 | 1,317.8 | 1,408.9 |
| 시작 사용 힙 (MiB) | 2,989.0 | 3,267.0 | 3,031.0 | 1,181.0 | 1,258.0 | 1,503.0 | 955.0 | 972.0 | 844.0 |
| 관측 최대 사용 힙 (MiB) | 3,901.0 | 4,127.0 | 3,815.0 | 1,321.0 | 1,399.0 | 1,751.0 | 1,034.0 | 1,050.0 | 930.0 |
| 전체 스레드 할당량 (MiB) | 534.3 | 689.9 | 555.2 | 140.2 | 170.0 | 246.6 | 79.1 | 78.9 | 84.0 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 247.7 | 148.3 | 246.7 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | 81.5 | 87.8 | 90.2 | 68.5 | 70.2 | 62.6 | 104.7 | 119.2 | 54.9 |
| 섹션 복원 | 365.9 | 314.5 | 322.7 | 174.5 | 180.0 | 181.3 | 120.7 | 134.3 | 144.5 |
| 높이맵 재구성 | 237.6 | 248.4 | 255.3 | 170.0 | 169.0 | 168.0 | 111.5 | 111.9 | 120.3 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 45.0 | — | — | 58.4 | — | — | 60.9 |
| 조명 검사 등록 | 9.93 | 14.6 | 10.2 | 0.53 | 0.27 | 0.31 | 0.29 | 0.33 | 0.92 |
| 벌크 하늘광 제출 | 2.03 | 2.37 | 1.93 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.40 | 0.41 | 0.53 |
| ScalableLux 동기 갱신 | — | — | — | 1,083.7 | 1,090.9 | 1,078.9 | — | — | — |
| 틱별 전송 처리 | 85.2 | 72.4 | 77.5 | 19.8 | 19.2 | 19.8 | 19.0 | 21.5 | 19.1 |
| 청크별 전송 처리 | 81.6 | 68.0 | 72.1 | 16.2 | 15.4 | 16.2 | 14.6 | 15.6 | 14.6 |
| 청크 패킷 생성 | 17.6 | 24.2 | 21.9 | 15.0 | 14.2 | 14.8 | 13.8 | 14.8 | 13.5 |
| 청크 패킷 전송 요청 | 0.97 | 0.91 | 1.14 | 0.72 | 0.68 | 0.85 | 0.48 | 0.58 | 0.56 |
| 청크별 쓰기 대기 합계 | 391,831.7 | 360,097.7 | 411,543.0 | 203,025.8 | 236,030.3 | 202,409.5 | 199,118.5 | 238,420.9 | 164,569.0 |

</details>

<details>
<summary>대형 정렬 채우기</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 110.3 | 106.2 | 115.0 | 149.6 | 134.7 | 149.1 | 96.6 | 70.8 | 98.2 | 71.6 |
| 완료 (ms) | 2,744.6 | 2,537.3 | 2,756.7 | 1,868.2 | 1,847.8 | 1,856.5 | 1,140.9 | 1,121.9 | 1,146.1 | 566.5 |
| 표본 일치까지 (틱) | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 | 2 |
| P99 MSPT (ms) | 22.9 | 18.4 | 19.2 | 54.1 | 63.5 | 74.5 | 10.5 | 5.63 | 7.82 | 34.7 |
| 표본 일치까지 최대 MSPT (ms) | 18.6 | 17.2 | 18.2 | 54.1 | 63.5 | 74.5 | 5.67 | 3.89 | 5.99 | 5.88 |
| 완료까지 최대 MSPT (ms) | 22.9 | 18.4 | 19.2 | 54.1 | 63.5 | 74.5 | 10.5 | 5.63 | 7.82 | 34.7 |
| 표본 일치까지 최대 틱 간격 (ms) | 63.5 | 62.9 | 65.3 | 99.3 | 107.0 | 119.0 | 53.2 | 51.9 | 55.3 | 48.1 |
| 완료까지 최대 틱 간격 (ms) | 70.6 | 64.6 | 65.3 | 99.3 | 107.0 | 119.0 | 59.1 | 53.2 | 55.3 | 80.9 |
| 작업 대기열 안정 (ms) | 110.3 | 106.2 | 115.0 | 149.6 | 134.7 | 149.1 | 96.6 | 70.8 | 98.2 | 566.5 |
| 조명 안정 (ms) | 2,744.6 | 2,537.3 | 2,756.7 | 1,868.2 | 1,847.8 | 1,856.5 | 396.0 | 368.6 | 422.6 | 71.6 |
| 전송 대기열 안정 (ms) | 1,144.9 | 1,142.9 | 1,150.4 | 1,170.9 | 1,146.4 | 1,151.9 | 1,140.9 | 1,121.9 | 1,146.1 | — |
| 대상 블록 처리량 (백만 블록/s) | 3.58 | 3.87 | 3.57 | 5.26 | 5.32 | 5.30 | 8.62 | 8.76 | 8.58 | 17.35 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 1 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 5.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 4,397.0 | 4,578.0 | 4,458.0 | 1,270.0 | 1,332.0 | 2,019.0 | 1,206.0 | 952.0 | 772.0 | 3,059.0 |
| 프로세스 관측 구간 (ms) | 3,270.4 | 3,016.6 | 3,274.1 | 2,535.3 | 2,383.3 | 2,297.9 | 1,759.6 | 1,758.9 | 1,759.8 | 1,256.9 |
| 사용자 CPU 시간 (ms) | 4,296.9 | 3,796.9 | 4,156.2 | 2,515.6 | 2,609.4 | 3,156.2 | 1,078.1 | 859.4 | 1,296.9 | 1,890.6 |
| 커널 CPU 시간 (ms) | 375.0 | 390.6 | 390.6 | 187.5 | 281.2 | 328.1 | 125.0 | 125.0 | 187.5 | 312.5 |
| 평균 CPU 사용률 (%, 코어 기준) | 135.3 | 133.1 | 136.0 | 110.9 | 118.3 | 151.6 | 68.4 | 56.0 | 84.4 | 188.3 |
| 시작 RSS (MiB) | 5,369.2 | 4,403.8 | 4,793.9 | 2,923.7 | 2,638.7 | 2,309.5 | 1,668.1 | 1,724.9 | 1,633.0 | 3,414.6 |
| 종료 RSS (MiB) | 6,077.9 | 5,221.9 | 5,889.6 | 2,924.1 | 2,639.3 | 2,552.2 | 1,667.6 | 1,725.0 | 1,685.0 | 3,597.8 |
| 관측 최대 RSS (MiB) | 6,077.9 | 5,221.9 | 5,889.6 | 2,929.4 | 2,639.3 | 2,553.2 | 1,668.1 | 1,725.0 | 1,685.0 | 3,597.8 |
| 프로세스 읽기 횟수 | 0 | 0 | 0 | 1 | 0 | 0 | 0 | 0 | 0 | 2 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 140 | 0 | 0 | 0 | 0 | 0 | 16 |
| 프로세스 쓰기 횟수 | 483 | 410 | 394 | 282 | 294 | 270 | 0 | 0 | 16 | 21 |
| 프로세스 쓰기 (B) | 3,960,519 | 3,395,506 | 3,274,610 | 2,264,971 | 2,268,107 | 2,160,782 | 0 | 0 | 8,136 | 35,738 |
| 봇 수신 전송량 (B) | 1,632,515 | 1,633,584 | 1,633,203 | 1,604,231 | 1,604,052 | 1,603,837 | 1,730,419 | 1,729,459 | 1,728,371 | 2,118,499 |
| 압축 해제 후 수신량 (B) | 18,451,131 | 18,342,967 | 18,193,703 | 12,135,318 | 12,135,157 | 12,134,665 | 16,528,825 | 16,528,021 | 16,527,181 | 20,406,187 |
| 전체 수신 패킷 | 531 | 501 | 599 | 472 | 460 | 421 | 803 | 845 | 737 | 669 |
| 월드 갱신 패킷 | 347 | 342 | 337 | 284 | 283 | 283 | 586 | 586 | 585 | 639 |
| 청크 패킷 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 292 |
| 섹션 변경 패킷 | 0 | 1 | 2 | 1 | 1 | 1 | 1 | 0 | 0 | 1 |
| 블록 갱신 패킷 | 2 | 2 | 2 | 0 | 0 | 2 | 0 | 2 | 0 | 0 |
| 조명 패킷 | 109 | 103 | 97 | 45 | 45 | 45 | 348 | 348 | 349 | 345 |
| 마지막 월드 패킷 (ms) | 2,842.4 | 2,538.8 | 3,448.2 | 1,861.0 | 1,823.7 | 1,862.7 | 1,164.0 | 1,283.7 | 1,172.5 | 1,024.0 |
| 평균 MSPT (ms) | 6.17 | 5.69 | 5.74 | 24.2 | 26.4 | 29.7 | 3.47 | 3.02 | 3.26 | 5.08 |
| 평균 틱 간격 (ms) | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 49.8 |
| 관측 틱 수 | 64.0 | 60.0 | 64.0 | 46.0 | 46.0 | 46.0 | 32.0 | 32.0 | 32.0 | 21.0 |
| 안정 확인 종료 (ms) | 3,194.5 | 2,987.2 | 3,201.1 | 2,299.3 | 2,268.5 | 2,275.9 | 1,589.0 | 1,569.2 | 1,588.4 | 1,009.8 |
| 시작 사용 힙 (MiB) | 4,384.0 | 3,236.0 | 3,992.0 | 1,030.0 | 1,717.0 | 1,775.0 | 1,135.0 | 879.0 | 1,184.0 | 2,881.0 |
| 관측 최대 사용 힙 (MiB) | 5,619.0 | 4,578.0 | 4,458.0 | 1,268.0 | 2,079.0 | 2,019.0 | 1,206.0 | 952.0 | 1,195.0 | 3,059.0 |
| 전체 스레드 할당량 (MiB) | 1,258.2 | 1,121.4 | 1,150.5 | 241.5 | 246.2 | 241.5 | 70.7 | 70.5 | 70.7 | 181.5 |
| 조명 안정 이후 완료까지 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 745.6 | 753.2 | 709.4 | 498.3 |
| 상자 쓰기 | 14.0 | 12.3 | 13.8 | 10.6 | 11.9 | 13.0 | 9.47 | 10.4 | 11.2 | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.03 | 0.03 | 0.03 | 0.03 | 0.04 | 0.03 | 0.03 | 0.03 | 0.04 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | 1.11 | 1.05 | 1.02 | 1.16 | 1.37 | 1.70 | 1.29 | 1.62 | 1.40 | — |
| 이력 직렬화 | — | — | 4.73 | — | — | 6.96 | — | — | 7.91 | — |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.23 | 0.20 | 0.23 | 0.12 | 0.11 | 0.13 | 0.08 | 0.08 | 0.08 | — |
| 벌크 하늘광 제출 | 3.60 | 3.70 | 3.75 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.65 | 0.58 | 0.81 | — |
| ScalableLux 동기 갱신 | — | — | — | 786.6 | 820.9 | 976.4 | — | — | — | — |
| 틱별 전송 처리 | 21.1 | 21.8 | 21.2 | 23.9 | 26.6 | 32.9 | 28.5 | 25.9 | 26.1 | — |
| 청크별 전송 처리 | 16.9 | 17.6 | 16.9 | 18.1 | 20.3 | 26.6 | 20.6 | 16.4 | 18.7 | — |
| 청크 패킷 생성 | 16.0 | 16.6 | 15.8 | 16.9 | 18.6 | 24.9 | 19.4 | 15.1 | 17.6 | — |
| 청크 패킷 전송 요청 | 0.70 | 0.72 | 0.71 | 0.85 | 1.13 | 0.99 | 0.91 | 1.13 | 0.95 | — |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 106.8 | 127.4 | 109.2 | 139.7 | 143.4 | 166.8 | 91.3 | 101.4 | 95.3 |
| 완료 (ms) | 1,134.6 | 1,138.1 | 1,139.2 | 1,862.5 | 1,868.2 | 1,892.1 | 1,139.5 | 1,146.9 | 1,144.9 |
| 표본 일치까지 (틱) | 2 | 2 | 2 | 2 | 2 | 3 | 2 | 2 | 2 |
| P99 MSPT (ms) | 27.2 | 38.3 | 31.1 | 50.6 | 67.8 | 65.8 | 7.54 | 6.88 | 9.58 |
| 표본 일치까지 최대 MSPT (ms) | 24.4 | 27.0 | 28.1 | 50.2 | 67.8 | 65.8 | 4.60 | 6.43 | 5.50 |
| 완료까지 최대 MSPT (ms) | 27.2 | 38.3 | 31.1 | 50.6 | 67.8 | 65.8 | 7.54 | 6.88 | 9.58 |
| 표본 일치까지 최대 틱 간격 (ms) | 68.8 | 71.4 | 74.8 | 96.6 | 110.0 | 111.4 | 52.3 | 53.7 | 52.0 |
| 완료까지 최대 틱 간격 (ms) | 69.8 | 72.8 | 74.8 | 96.6 | 110.0 | 111.4 | 56.3 | 55.3 | 87.7 |
| 작업 대기열 안정 (ms) | 106.8 | 127.4 | 109.2 | 139.7 | 143.4 | 166.8 | 91.3 | 101.4 | 95.3 |
| 조명 안정 (ms) | 546.3 | 731.0 | 685.2 | 1,862.5 | 1,868.2 | 1,892.1 | 440.6 | 438.6 | 594.5 |
| 전송 대기열 안정 (ms) | 1,134.6 | 1,138.1 | 1,139.2 | 1,152.0 | 1,167.6 | 1,185.6 | 1,139.5 | 1,146.9 | 1,144.9 |
| 대상 블록 처리량 (백만 블록/s) | 8.66 | 8.64 | 8.63 | 5.28 | 5.26 | 5.20 | 8.63 | 8.57 | 8.59 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 1 | 0 | 0 | 3 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 20.0 | 0.00 | 0.00 | 41.0 |
| 완료 시 JVM 사용 힙 (MiB) | 4,253.0 | 4,477.0 | 1,640.0 | 1,703.0 | 1,654.0 | 629.0 | 1,019.0 | 1,130.0 | 695.0 |
| 프로세스 관측 구간 (ms) | 1,761.1 | 1,770.8 | 1,760.1 | 2,332.9 | 2,535.5 | 2,346.1 | 1,760.0 | 1,759.9 | 1,761.3 |
| 사용자 CPU 시간 (ms) | 3,234.4 | 2,656.2 | 2,828.1 | 2,656.2 | 2,671.9 | 2,781.2 | 1,187.5 | 1,328.1 | 2,250.0 |
| 커널 CPU 시간 (ms) | 328.1 | 328.1 | 359.4 | 140.6 | 296.9 | 328.1 | 125.0 | 109.4 | 234.4 |
| 평균 CPU 사용률 (%, 코어 기준) | 196.1 | 171.1 | 185.6 | 115.9 | 115.9 | 121.5 | 75.4 | 80.8 | 139.3 |
| 시작 RSS (MiB) | 4,880.8 | 4,113.6 | 4,476.3 | 2,450.6 | 3,009.5 | 2,717.1 | 1,706.6 | 1,690.1 | 1,680.4 |
| 종료 RSS (MiB) | 4,958.1 | 4,384.7 | 4,581.6 | 2,503.7 | 3,015.6 | 2,734.9 | 1,706.7 | 1,690.2 | 1,686.9 |
| 관측 최대 RSS (MiB) | 4,961.0 | 4,384.7 | 4,581.7 | 2,503.7 | 3,015.6 | 2,734.9 | 1,706.7 | 1,690.2 | 1,686.9 |
| 프로세스 읽기 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 프로세스 읽기 (B) | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| 프로세스 쓰기 횟수 | 306 | 324 | 320 | 279 | 280 | 262 | 0 | 0 | 39 |
| 프로세스 쓰기 (B) | 2,553,447 | 2,725,128 | 2,648,556 | 2,249,011 | 2,260,740 | 2,117,388 | 0 | 0 | 10,480 |
| 봇 수신 전송량 (B) | 1,604,971 | 1,605,025 | 1,604,624 | 1,603,269 | 1,603,607 | 1,604,927 | 1,728,537 | 1,729,098 | 1,737,519 |
| 압축 해제 후 수신량 (B) | 12,676,956 | 12,622,481 | 12,724,396 | 12,132,364 | 12,132,782 | 12,133,472 | 16,523,414 | 16,523,453 | 16,673,701 |
| 전체 수신 패킷 | 515 | 489 | 478 | 384 | 408 | 546 | 779 | 831 | 836 |
| 월드 갱신 패킷 | 346 | 344 | 344 | 282 | 283 | 284 | 585 | 586 | 587 |
| 청크 패킷 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 1 | 1 | 3 | 0 | 0 | 1 |
| 블록 갱신 패킷 | 0 | 1 | 1 | 0 | 1 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 110 | 108 | 108 | 45 | 45 | 45 | 349 | 349 | 350 |
| 마지막 월드 패킷 (ms) | 1,341.9 | 1,162.0 | 1,161.1 | 1,849.3 | 1,852.7 | 2,463.5 | 1,163.7 | 1,171.0 | 1,244.2 |
| 평균 MSPT (ms) | 9.86 | 12.5 | 10.2 | 22.2 | 28.8 | 29.1 | 3.63 | 3.88 | 4.03 |
| 평균 틱 간격 (ms) | 50.0 | 50.2 | 50.1 | 50.0 | 50.0 | 50.4 | 49.9 | 50.0 | 50.0 |
| 관측 틱 수 | 32.0 | 32.0 | 32.0 | 46.0 | 46.0 | 47.0 | 32.0 | 32.0 | 32.0 |
| 안정 확인 종료 (ms) | 1,589.2 | 1,589.4 | 1,584.3 | 2,296.3 | 2,294.4 | 2,327.7 | 1,587.3 | 1,591.3 | 1,592.0 |
| 시작 사용 힙 (MiB) | 3,955.0 | 4,170.0 | 1,324.0 | 1,459.0 | 1,416.0 | 1,771.0 | 949.0 | 1,058.0 | 938.0 |
| 관측 최대 사용 힙 (MiB) | 4,253.0 | 4,477.0 | 1,640.0 | 1,703.0 | 1,654.0 | 2,009.0 | 1,019.0 | 1,130.0 | 938.0 |
| 전체 스레드 할당량 (MiB) | 266.7 | 270.7 | 276.3 | 246.7 | 245.7 | 246.6 | 71.1 | 71.3 | 71.5 |
| 조명 안정 이후 완료까지 (ms) | 578.1 | 407.2 | 449.3 | 0.00 | 0.00 | 0.00 | 699.9 | 708.2 | 548.8 |
| 상자 쓰기 | 20.3 | 19.8 | 22.1 | 9.66 | 11.7 | 12.4 | 10.2 | 11.9 | 14.3 |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | — | — | — | — | — | — | — | — | — |
| 높이맵 재구성 | 0.04 | 0.05 | 0.06 | 0.03 | 0.03 | 0.04 | 0.03 | 0.04 | 0.04 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | 1.39 | 1.60 | 1.34 | 0.88 | 1.20 | 1.16 | 0.86 | 1.37 | 1.40 |
| 이력 직렬화 | — | — | 7.85 | — | — | 6.78 | — | — | 6.91 |
| 이력 역직렬화 | — | — | — | — | — | — | — | — | — |
| 조명 검사 등록 | 0.05 | 0.30 | 0.12 | 0.11 | 0.09 | 0.10 | 0.06 | 0.10 | 0.09 |
| 벌크 하늘광 제출 | 5.20 | 6.58 | 5.50 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.61 | 0.60 | 0.91 |
| ScalableLux 동기 갱신 | — | — | — | 720.8 | 978.8 | 985.2 | — | — | — |
| 틱별 전송 처리 | 31.1 | 40.1 | 29.8 | 22.1 | 26.1 | 26.8 | 25.8 | 29.6 | 32.7 |
| 청크별 전송 처리 | 25.0 | 33.8 | 24.4 | 16.5 | 20.8 | 20.4 | 16.4 | 21.2 | 20.0 |
| 청크 패킷 생성 | 23.2 | 31.9 | 21.9 | 15.1 | 19.2 | 18.7 | 15.3 | 19.7 | 18.6 |
| 청크 패킷 전송 요청 | 1.17 | 1.23 | 1.38 | 0.92 | 0.96 | 1.05 | 0.83 | 0.94 | 0.56 |
| 청크별 쓰기 대기 합계 | — | — | — | — | — | — | — | — | — |

</details>

<details>
<summary>대형 정렬 실행 취소</summary>

**팔레트 집계 및 외부 비교군**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D | Paper + FAWE |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 275.4 | 276.5 | 271.2 | 284.4 | 305.6 | 348.4 | 246.3 | 238.6 | 268.8 | 799.5 |
| 완료 (ms) | 1,073.8 | 1,077.8 | 1,111.1 | 2,010.9 | 2,033.3 | 2,066.2 | 1,098.0 | 1,085.5 | 1,103.5 | 799.5 |
| 표본 일치까지 (틱) | 6 | 6 | 6 | 5 | 6 | 6 | 5 | 5 | 6 | 16 |
| P99 MSPT (ms) | 11.9 | 11.5 | 14.3 | 57.2 | 58.1 | 76.9 | 4.96 | 8.09 | 6.43 | 28.3 |
| 표본 일치까지 최대 MSPT (ms) | 8.22 | 11.5 | 8.92 | 42.7 | 41.8 | 54.3 | 4.14 | 4.45 | 4.58 | 3.99 |
| 완료까지 최대 MSPT (ms) | 11.9 | 11.5 | 14.3 | 57.2 | 58.1 | 76.9 | 4.96 | 8.09 | 6.43 | 28.3 |
| 표본 일치까지 최대 틱 간격 (ms) | 54.5 | 57.1 | 55.1 | 85.7 | 87.8 | 97.6 | 52.0 | 51.5 | 52.7 | 51.8 |
| 완료까지 최대 틱 간격 (ms) | 56.0 | 57.1 | 59.2 | 85.7 | 87.8 | 97.6 | 53.0 | 54.4 | 52.7 | 74.8 |
| 작업 대기열 안정 (ms) | 275.4 | 276.5 | 271.2 | 284.4 | 305.6 | 348.4 | 246.3 | 238.6 | 268.8 | 799.5 |
| 조명 안정 (ms) | 620.3 | 624.4 | 662.2 | 2,010.9 | 2,033.3 | 2,066.2 | 597.5 | 585.8 | 670.6 | 799.5 |
| 전송 대기열 안정 (ms) | 1,073.8 | 1,077.8 | 1,111.1 | 1,117.8 | 1,141.5 | 1,188.4 | 1,098.0 | 1,085.5 | 1,103.5 | — |
| 대상 블록 처리량 (백만 블록/s) | 9.15 | 9.12 | 8.85 | 4.89 | 4.83 | 4.76 | 8.95 | 9.06 | 8.91 | 12.30 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 4,539.0 | 4,712.0 | 4,606.0 | 1,582.0 | 1,648.0 | 2,217.0 | 1,318.0 | 1,064.0 | 887.0 | 3,289.0 |
| 프로세스 관측 구간 (ms) | 1,757.4 | 1,757.8 | 1,757.2 | 2,579.9 | 2,582.2 | 2,702.3 | 1,760.0 | 1,759.6 | 1,759.2 | 1,256.5 |
| 사용자 CPU 시간 (ms) | 1,343.8 | 1,187.5 | 1,328.1 | 2,843.8 | 3,234.4 | 4,031.2 | 1,437.5 | 1,312.5 | 1,500.0 | 2,500.0 |
| 커널 CPU 시간 (ms) | 93.8 | 93.8 | 78.1 | 218.8 | 171.9 | 281.2 | 93.8 | 93.8 | 156.2 | 390.6 |
| 평균 CPU 사용률 (%, 코어 기준) | 81.7 | 72.9 | 76.3 | 115.8 | 127.1 | 159.6 | 87.0 | 79.7 | 93.9 | 202.7 |
| 시작 RSS (MiB) | 6,077.9 | 5,221.9 | 5,890.4 | 2,924.1 | 2,639.3 | 2,584.7 | 1,667.7 | 1,725.0 | 1,685.1 | 3,656.2 |
| 종료 RSS (MiB) | 6,078.2 | 5,244.8 | 5,913.3 | 2,924.3 | 2,773.0 | 2,751.5 | 1,755.3 | 1,725.2 | 1,688.2 | 3,831.1 |
| 관측 최대 RSS (MiB) | 6,078.2 | 5,244.8 | 5,913.3 | 2,929.2 | 2,773.0 | 2,753.2 | 1,755.3 | 1,725.2 | 1,688.2 | 3,831.1 |
| 프로세스 읽기 횟수 | 0 | 0 | 1 | 1 | 0 | 3 | 0 | 0 | 1 | 6 |
| 프로세스 읽기 (B) | 0 | 0 | 6,607 | 140 | 0 | 7,274 | 0 | 0 | 6,604 | 10,481 |
| 프로세스 쓰기 횟수 | 104 | 24 | 90 | 239 | 20 | 32 | 0 | 0 | 0 | 30 |
| 프로세스 쓰기 (B) | 872,687 | 208,639 | 745,937 | 1,998,651 | 200,202 | 288,305 | 0 | 0 | 0 | 50,384 |
| 봇 수신 전송량 (B) | 1,659,426 | 1,648,013 | 1,654,242 | 1,609,029 | 1,609,191 | 1,605,481 | 1,967,343 | 1,969,891 | 1,957,400 | 2,311,871 |
| 압축 해제 후 수신량 (B) | 11,564,007 | 11,578,337 | 11,474,293 | 10,744,302 | 10,738,153 | 10,710,780 | 17,250,024 | 17,269,371 | 17,143,012 | 20,289,207 |
| 전체 수신 패킷 | 406 | 397 | 418 | 466 | 451 | 446 | 791 | 951 | 816 | 654 |
| 월드 갱신 패킷 | 289 | 275 | 291 | 286 | 282 | 281 | 586 | 585 | 585 | 634 |
| 청크 패킷 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 292 |
| 섹션 변경 패킷 | 2 | 1 | 1 | 2 | 0 | 0 | 0 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 0 | 0 | 0 | 3 | 0 | 0 | 0 | 0 | 0 | 0 |
| 조명 패킷 | 49 | 38 | 53 | 45 | 45 | 45 | 349 | 349 | 348 | 342 |
| 마지막 월드 패킷 (ms) | 1,919.1 | 1,086.9 | 1,774.5 | 2,081.1 | 2,038.1 | 2,053.2 | 1,135.2 | 1,128.3 | 1,127.8 | 1,750.7 |
| 평균 MSPT (ms) | 5.26 | 4.85 | 4.61 | 28.9 | 31.0 | 35.8 | 3.33 | 3.48 | 3.18 | 4.58 |
| 평균 틱 간격 (ms) | 50.1 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 | 50.0 |
| 관측 틱 수 | 31.0 | 31.0 | 32.0 | 49.0 | 50.0 | 50.0 | 31.0 | 31.0 | 31.0 | 25.0 |
| 안정 확인 종료 (ms) | 1,528.7 | 1,523.6 | 1,561.5 | 2,451.7 | 2,467.7 | 2,500.3 | 1,547.0 | 1,534.8 | 1,548.9 | 1,247.2 |
| 시작 사용 힙 (MiB) | 4,417.0 | 4,600.0 | 4,472.0 | 1,414.0 | 1,380.0 | 2,051.0 | 1,211.0 | 959.0 | 779.0 | 3,119.0 |
| 관측 최대 사용 힙 (MiB) | 4,539.0 | 4,712.0 | 4,606.0 | 1,582.0 | 1,648.0 | 2,217.0 | 1,318.0 | 1,064.0 | 887.0 | 3,289.0 |
| 전체 스레드 할당량 (MiB) | 122.7 | 93.4 | 119.7 | 245.3 | 165.1 | 167.9 | 105.6 | 107.4 | 106.2 | 168.8 |
| 조명 안정 이후 완료까지 (ms) | 449.6 | 449.7 | 448.9 | 0.00 | 0.00 | 0.00 | 500.5 | 499.7 | 446.3 | 0.00 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 171.1 | 173.3 | 172.4 | 176.3 | 181.4 | 217.5 | 160.5 | 145.0 | 197.2 | — |
| 높이맵 재구성 | 149.8 | 153.3 | 150.0 | 162.1 | 165.4 | 195.7 | 144.5 | 131.0 | 179.5 | — |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 1.32 | — | — | 2.22 | — | — | 1.70 | — |
| 조명 검사 등록 | 0.11 | 0.12 | 0.12 | 0.34 | 0.35 | 0.54 | 0.35 | 0.31 | 0.42 | — |
| 벌크 하늘광 제출 | 3.96 | 4.30 | 4.15 | — | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.67 | 0.58 | 0.70 | — |
| ScalableLux 동기 갱신 | — | — | — | 1,204.7 | 1,277.3 | 1,507.7 | — | — | — | — |
| 틱별 전송 처리 | 19.0 | 21.2 | 19.4 | 21.4 | 26.4 | 32.2 | 29.9 | 32.9 | 25.4 | — |
| 청크별 전송 처리 | 16.1 | 17.9 | 16.4 | 17.7 | 22.1 | 28.4 | 22.2 | 22.8 | 18.1 | — |
| 청크 패킷 생성 | 14.9 | 16.7 | 15.2 | 16.3 | 20.6 | 26.5 | 21.2 | 21.5 | 17.2 | — |
| 청크 패킷 전송 요청 | 0.81 | 0.91 | 0.77 | 0.91 | 1.05 | 1.21 | 0.64 | 0.66 | 0.74 | — |
| 청크별 쓰기 대기 합계 | 266,006.8 | 259,558.8 | 258,445.0 | 258,897.9 | 286,103.2 | 321,154.9 | 231,289.0 | 213,794.1 | 289,360.6 | — |

**셀별 검사**

| 지표 | 바닐라 M | 바닐라 H | 바닐라 D | ScalableLux M | ScalableLux H | ScalableLux D | Moonrise M | Moonrise H | Moonrise D |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 표본 블록 일치 (ms) | 430.0 | 427.0 | 450.3 | 284.3 | 358.3 | 347.3 | 280.1 | 282.7 | 294.3 |
| 완료 (ms) | 1,112.4 | 1,119.2 | 1,092.1 | 2,041.7 | 2,093.4 | 2,119.9 | 1,078.8 | 1,090.7 | 1,120.5 |
| 표본 일치까지 (틱) | 9 | 9 | 9 | 6 | 6 | 6 | 6 | 6 | 6 |
| P99 MSPT (ms) | 16.7 | 29.9 | 15.9 | 58.1 | 66.6 | 73.8 | 6.61 | 8.30 | 8.88 |
| 표본 일치까지 최대 MSPT (ms) | 16.7 | 14.4 | 15.9 | 32.6 | 51.2 | 50.4 | 4.53 | 5.11 | 8.52 |
| 완료까지 최대 MSPT (ms) | 16.7 | 29.9 | 15.9 | 58.1 | 66.6 | 73.8 | 6.61 | 8.30 | 8.88 |
| 표본 일치까지 최대 틱 간격 (ms) | 59.0 | 56.4 | 60.5 | 79.1 | 97.0 | 97.2 | 52.1 | 55.1 | 58.8 |
| 완료까지 최대 틱 간격 (ms) | 59.0 | 77.2 | 60.5 | 80.4 | 97.0 | 97.2 | 54.2 | 55.3 | 58.8 |
| 작업 대기열 안정 (ms) | 430.0 | 427.0 | 450.3 | 284.3 | 358.3 | 347.3 | 280.1 | 282.7 | 294.3 |
| 조명 안정 (ms) | 623.0 | 670.5 | 695.5 | 2,041.7 | 2,093.4 | 2,119.9 | 680.0 | 681.3 | 741.8 |
| 전송 대기열 안정 (ms) | 1,112.4 | 1,119.2 | 1,092.1 | 1,179.9 | 1,172.6 | 1,204.9 | 1,078.8 | 1,090.7 | 1,120.5 |
| 대상 블록 처리량 (백만 블록/s) | 8.84 | 8.78 | 9.00 | 4.81 | 4.70 | 4.64 | 9.11 | 9.01 | 8.77 |
| GC 횟수 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| GC 시간 (ms) | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 | 0.00 |
| 완료 시 JVM 사용 힙 (MiB) | 4,389.0 | 4,741.0 | 1,898.0 | 1,911.0 | 1,991.0 | 963.0 | 1,141.0 | 1,253.0 | 823.0 |
| 프로세스 관측 구간 (ms) | 1,770.8 | 1,772.9 | 1,542.4 | 2,609.9 | 2,639.3 | 2,714.6 | 1,760.7 | 1,760.7 | 1,760.2 |
| 사용자 CPU 시간 (ms) | 1,562.5 | 1,812.5 | 1,578.1 | 2,468.8 | 3,328.1 | 4,046.9 | 1,296.9 | 1,500.0 | 1,359.4 |
| 커널 CPU 시간 (ms) | 171.9 | 296.9 | 156.2 | 218.8 | 234.4 | 312.5 | 140.6 | 140.6 | 171.9 |
| 평균 CPU 사용률 (%, 코어 기준) | 98.3 | 119.0 | 109.4 | 103.0 | 135.0 | 166.7 | 86.1 | 89.6 | 88.8 |
| 시작 RSS (MiB) | 5,006.8 | 4,436.3 | 4,581.6 | 2,542.4 | 3,015.6 | 2,734.9 | 1,706.8 | 1,690.3 | 1,693.9 |
| 종료 RSS (MiB) | 5,100.3 | 4,634.7 | 4,590.2 | 2,834.6 | 3,016.8 | 2,751.4 | 1,707.0 | 1,709.7 | 1,696.1 |
| 관측 최대 RSS (MiB) | 5,100.3 | 4,634.7 | 4,590.2 | 2,834.6 | 3,021.3 | 2,751.4 | 1,707.0 | 1,709.7 | 1,696.1 |
| 프로세스 읽기 횟수 | 0 | 0 | 1 | 1 | 1 | 1 | 0 | 0 | 1 |
| 프로세스 읽기 (B) | 0 | 0 | 6,607 | 140 | 140 | 6,602 | 0 | 0 | 6,603 |
| 프로세스 쓰기 횟수 | 28 | 214 | 12 | 262 | 273 | 272 | 0 | 0 | 0 |
| 프로세스 쓰기 (B) | 230,461 | 1,791,175 | 118,127 | 2,192,033 | 2,259,195 | 2,279,480 | 0 | 0 | 0 |
| 봇 수신 전송량 (B) | 1,660,457 | 1,660,214 | 1,660,938 | 1,608,112 | 1,606,672 | 1,607,195 | 1,954,144 | 1,956,733 | 1,955,086 |
| 압축 해제 후 수신량 (B) | 11,389,386 | 11,395,629 | 11,414,633 | 10,760,359 | 10,708,629 | 10,700,967 | 17,105,409 | 17,145,467 | 17,062,032 |
| 전체 수신 패킷 | 422 | 409 | 423 | 404 | 450 | 501 | 790 | 839 | 807 |
| 월드 갱신 패킷 | 278 | 276 | 280 | 281 | 282 | 283 | 587 | 586 | 586 |
| 청크 패킷 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 | 236 |
| 섹션 변경 패킷 | 0 | 0 | 0 | 0 | 1 | 1 | 0 | 0 | 0 |
| 블록 갱신 패킷 | 2 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 0 |
| 조명 패킷 | 40 | 40 | 42 | 45 | 45 | 45 | 349 | 349 | 349 |
| 마지막 월드 패킷 (ms) | 1,132.8 | 1,124.3 | 1,128.5 | 2,029.3 | 2,077.3 | 2,100.5 | 1,104.5 | 1,114.4 | 1,720.5 |
| 평균 MSPT (ms) | 6.39 | 9.46 | 6.31 | 28.9 | 34.6 | 36.9 | 3.37 | 3.77 | 3.49 |
| 평균 틱 간격 (ms) | 49.9 | 50.0 | 50.0 | 50.0 | 50.0 | 50.1 | 50.0 | 50.0 | 50.0 |
| 관측 틱 수 | 32.0 | 32.0 | 31.0 | 50.0 | 50.0 | 51.0 | 31.0 | 31.0 | 32.0 |
| 안정 확인 종료 (ms) | 1,562.9 | 1,566.2 | 1,541.6 | 2,476.2 | 2,509.1 | 2,576.7 | 1,527.4 | 1,539.3 | 1,569.0 |
| 시작 사용 힙 (MiB) | 4,275.0 | 4,571.0 | 1,809.0 | 1,739.0 | 1,712.0 | 683.0 | 1,027.0 | 1,136.0 | 705.0 |
| 관측 최대 사용 힙 (MiB) | 4,389.0 | 4,741.0 | 1,898.0 | 1,911.0 | 1,991.0 | 963.0 | 1,141.0 | 1,253.0 | 823.0 |
| 전체 스레드 할당량 (MiB) | 92.7 | 151.8 | 96.3 | 257.7 | 276.0 | 276.3 | 115.0 | 115.7 | 115.3 |
| 조명 안정 이후 완료까지 (ms) | 496.6 | 448.7 | 396.5 | 0.00 | 0.00 | 0.00 | 398.8 | 399.8 | 357.2 |
| 상자 쓰기 | — | — | — | — | — | — | — | — | — |
| 좌표 배치 쓰기 | — | — | — | — | — | — | — | — | — |
| 섹션 복원 | 285.3 | 297.0 | 302.4 | 150.2 | 220.7 | 218.5 | 178.5 | 176.2 | 186.3 |
| 높이맵 재구성 | 247.9 | 248.9 | 267.2 | 137.4 | 200.5 | 194.8 | 161.2 | 158.7 | 168.2 |
| 혼합 섹션 준비 | — | — | — | — | — | — | — | — | — |
| 패턴 평가·제출 포함 | — | — | — | — | — | — | — | — | — |
| 섹션 이력 캡처 | — | — | — | — | — | — | — | — | — |
| 이력 직렬화 | — | — | — | — | — | — | — | — | — |
| 이력 역직렬화 | — | — | 1.88 | — | — | 1.69 | — | — | 1.89 |
| 조명 검사 등록 | 0.18 | 0.22 | 0.22 | 0.29 | 0.40 | 0.52 | 0.38 | 0.37 | 0.48 |
| 벌크 하늘광 제출 | 6.39 | 5.40 | 7.63 | — | — | — | — | — | — |
| Moonrise 요청 제출 | — | — | — | — | — | — | 0.71 | 0.80 | 0.91 |
| ScalableLux 동기 갱신 | — | — | — | 1,183.4 | 1,482.0 | 1,554.8 | — | — | — |
| 틱별 전송 처리 | 29.6 | 38.3 | 26.5 | 24.3 | 25.2 | 24.4 | 25.4 | 27.6 | 25.4 |
| 청크별 전송 처리 | 25.5 | 34.2 | 23.5 | 20.6 | 22.0 | 20.8 | 19.4 | 19.9 | 18.7 |
| 청크 패킷 생성 | 23.9 | 32.0 | 22.0 | 18.9 | 19.6 | 18.8 | 18.3 | 18.5 | 17.7 |
| 청크 패킷 전송 요청 | 1.25 | 1.55 | 0.84 | 0.92 | 0.95 | 1.02 | 0.59 | 0.56 | 0.50 |
| 청크별 쓰기 대기 합계 | 452,170.0 | 454,710.1 | 475,891.1 | 339,352.8 | 333,338.0 | 326,883.7 | 264,104.4 | 268,931.5 | 288,474.9 |

</details>

### 결과 검증

셀별 검사와 팔레트 집계는 각각 324건, 외부 비교군은 36건을 측정했다. 모든 작업이 표본 일치 및 서버 안정 조건에 도달했다. 전체 대상 영역의 블록 종류 불일치는 0건이었다. 이 검사만으로 개별 속성이나 조명 일치를 보증할 수 없다. 조명·작업 대기열 관측 훅은 모든 환경에서 활성화됐다.

### 병목과 한계

- 바닐라 혼합 채우기는 기존 섹션을 셀마다 확인하고 차광 상태가 같은 재료에도 조명 검사를 반복했다. 균일한 기존 상태와 팔레트별 빈도를 활용하고, 광원이 없고 주변 블록광도 0인 완전 차광 섹션에만 일괄 조명 처리를 적용했다. 팔레트 집계에서 좌표 배치 쓰기는 171.0ms, 혼합 섹션 준비는 187.5ms였다. 셀별 검사에서는 각각 788.8ms, 371.6ms였다.
- 비정렬 채우기에서 하늘광만 검사하는 균일 구간은 양 끝 좌표를 전달한다. 작업 스레드가 검사하는 셀은 유지한다. 비정렬 취소의 전송 처리 시간은 팔레트 집계 17.2ms, 셀별 검사 77.5ms였다.
- 바닐라 셀별 검사 빌드의 일괄 조명 경로는 대형 지붕 아래 하늘광이 바닐라 채우기와 달랐다. 팔레트 집계 빌드는 빛을 다시 전파한다. 새 월드에서 같은 범위를 채우고 되돌려 아래층 하늘광을 대조했다. 이전에 편집한 월드에서는 실행 취소 직후 일부 하늘광 차이가 관측됐다.
- 바닐라 하늘광 재전파 실험에서 시야 안 채우기와 대형 정렬의 조명 이후 대기는 둘 다 0.0ms였다. 대형 정렬은 완료 2,744.6ms, 할당 1,150.5MiB였다. 셀별 검사는 두 작업의 조명 이후 대기가 각각 299.2ms, 449.3ms였으며 대형 정렬 완료 1,138.1ms, 할당 266.7MiB였다.
- ScalableLux의 비정렬 채우기 동기 호출은 셀별 검사 1,172.1ms, 팔레트 집계 975.2ms로 여전히 완료 시간의 상당 부분이다. 중복 청크를 합치고 인접 타일 경계를 겹쳐 처리하는 기존 공개 API 경로를 유지했다. 호출 내부의 계산과 대기는 분리되지 않는다.

</details>

</details>
