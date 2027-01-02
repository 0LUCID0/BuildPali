# BuildPali 런타임 구조

[STRUCTURE.md](../STRUCTURE.md)는 모듈과 패키지가 어떻게 나뉘는지를 설명합니다. 이 문서는 게임이 돌아가는 동안 무엇이 어느 스레드에서 어떤 순서로 일어나는지를 설명합니다. 편집 하나가 명령에서 월드에 닿기까지의 길, 그 길에 있는 규칙, 그리고 규칙이 생긴 이유를 다룹니다.

---

## 1. 큰 그림: 서버가 편집하고, 클라이언트는 요청만 한다

```text
 클라이언트 (gui 모듈)                         서버 (core 모듈, 통합 서버 포함)
┌──────────────────────┐   C2S editor_action    ┌──────────────────────────────────────┐
│ 편집기 화면, 패널     │ ─────────────────────▶ │ ServerEditorActionHandler            │
│ GuiEditorPackets     │   (op 또는 bp_command)  │   └ 권한 확인 → /bp 명령 또는 엔진 호출 │
│                      │                        │                                      │
│ 선택 표시, 작업 목록, │ ◀───────────────────── │ 선택·작업·별칭 상태 전송 (S2C)         │
│ 별칭 팔레트           │   S2C 페이로드          │                                      │
└──────────────────────┘                        └──────────────────────────────────────┘
```

- **월드를 바꾸는 코드는 모두 서버에 있습니다.** 싱글플레이도 통합 서버에서 같은 코드가 돕니다. 그래서 싱글에서 되는 것은 전용 서버에서도 같은 방식으로 됩니다.
- **GUI는 채팅을 보내지 않습니다.** GUI 버튼의 `/bp ...` 명령은 `GuiEditorPackets.bpCommand`가 `editor_action` 패킷(op `bp_command`)에 담아 보내고, 서버가 그 플레이어로 실행합니다. 1.21에서는 채팅 메시지 앞의 `/`가 명령이 아니라 글자로 취급되기 때문입니다(2026-09-12 이전에는 버튼 약 70개가 공개 채팅에 글을 올리기만 했습니다).
- **기능 모듈은 코어를 직접 부릅니다.** gui·3dio·ai는 코어 모드가 있어야만 켜지므로 코어를 컴파일 의존으로 두고 클래스를 이름 문자열로 찾지 않습니다. 새 C2S 페이로드는 코어의 클라이언트 쪽(`core/.../src/client/java/.../client/`)에 보내는 클래스를 두고 `GuiEditorPackets`가 부릅니다(`EditorActionPacketSender` 참고).
- **코어는 GUI를 모릅니다.** 서버에서 받은 내용은 코어의 `EditorView` 인터페이스로 넘기고, gui의 `CoreEditorView`가 받아 화면의 저장소에 넣습니다. 새 S2C 페이로드는 `EditorView`에 메서드를 더합니다. GUI가 없으면 받는 쪽이 없어 버려집니다.

### 모듈 경계

| 계층 | 들어가는 것 | 들어가지 않는 것 |
|---|---|---|
| `api`, `*/logic` | 마스크·패턴 해석, 도형 계산, 배치 큐, 기록 표, 별칭 인자 | Minecraft·Fabric 클래스 |
| `*/mod-fabric-1_21_1` | 명령 등록, 월드 읽기/쓰기, 빛, 청크, 믹스인, 패킷 | 순수 계산 (logic으로) |
| `gui` | 화면, 입력, 클라이언트 렌더링 | 서버 상태 직접 변경 |

`logic`이 게임 지식(블록 태그, 상태, 바이옴)을 알아야 할 때는 `PlatformBlockInfo`를 거칩니다. Fabric 모드가 시작할 때 `FabricBlockInfo`를 넣고, 단위 테스트에서는 느슨한 기본값이 쓰입니다.

---

## 2. 편집 하나의 길

`/bp edit set stone`을 예로 듭니다.

```text
① 명령 실행 (서버 스레드)
   ShapeCommandExecutor.execute
   └ IssuedSelection.capture: 선택 영역, 마스크, 플레이어 위치·방향을 이 순간 값으로 고정
② 작업 등록
   PlayerWorkQueue.startJob   → 플레이어당 한 작업, 내린 순서대로
   JobFootprint               → 이 작업이 건드릴 범위 (겹치는 작업끼리는 순서대로)
③ 작업 실행 (작업 스레드)
   AsyncEditSession           → 패턴·마스크를 적용해 바꿀 블록 목록을 만듦
   └ HistoryAwareBatchQueue   → 바꾸기 전 블록을 기록 (되돌리기용)
④ 묶음 처리
   ChunkBatcher.packByChunk   → 청크별·섹션 높이순으로 정렬해 묶음(batch)으로
   BatchQueueImpl             → 묶음 대기열
⑤ 월드에 쓰기 (서버 스레드, 틱 끝)
   Scheduler.runAtTickEnd     → TickBudgetTracker의 남은 틱 시간 안에서만 씀 (상한 tickTimeBudgetMs)
   BulkBlockWriter / FabricWorldAccess
   ├ 빠른 편집: 청크 섹션에 바로 기록, 섹션 하나가 통째로 같은 블록이면 섹션째 교체
   └ 일반 편집: 블록마다 setBlockState
⑥ 마무리
   높이맵·하늘빛 표면 재계산 → 빛 검사 → `FabricChunkUpdatePacer`로 클라이언트에 거리순·상한별 변경 전송 → 기록 확정 → 완료 메시지
```

### ① 선택은 명령을 내린 순간의 값

작업은 대기열 때문에 늦게 시작할 수 있습니다. 첫 실행 직후의 JVM에서는 1초 넘게 걸리기도 했습니다. 그래서 `execute()`가 서버 스레드에서 선택 영역을 복사해 둡니다. 플레이어가 그 사이에 다음 편집을 위해 선택을 옮겨도, 앞 작업은 원래 선택에 적용됩니다.

### ② 작업 대기열과 서버 전체 순서

- 한 플레이어의 작업은 하나씩, 내린 순서대로 실행됩니다(`MAX_CONCURRENT_JOBS_PER_PLAYER = 1`).
- 여러 플레이어의 작업은 **범위가 겹치면 순서대로, 겹치지 않으면 동시에** 돕니다. 결과가 실행 순서에 따라 달라지지 않게 하려는 것입니다.
- 범위는 `JobFootprint`가 정합니다. 선택 상자 안에만 쓰는 명령(set, replace, walls, faces, outline, hollow, naturalize, smooth, center, overlay)만 상자 +1칸을 범위로 갖습니다. 나머지(브러시, 붙여넣기, 되돌리기 등)는 `UNKNOWN`이고, 모든 작업과 겹치는 것으로 칩니다.
- 알려진 한계: 되돌리기는 자기 단계의 상자를 알지만 대기열에 알리지 않아, 도는 동안 다른 사람의 떨어진 편집도 기다립니다. 상자를 알리려면 차례가 왔을 때 정해야 하고(기다리는 동안 되돌릴 단계가 바뀔 수 있음), 엔티티·바이옴·여러 월드가 든 단계와 다른 사람의 단계를 고쳐 쓰는 몫은 `UNKNOWN`으로 남겨야 합니다. 상자를 작게 잡으면 두 작업이 섞여 결과가 순서에 따라 달라집니다.
- 되돌리기와 다시 하기는 자기 기록의 잠금을 끝까지 쥡니다(겹친 400만 칸에서 몇 초). 서버 스레드는 그 잠금을 기다리면 안 되므로 `HistoryServiceImpl`의 읽기는 시작 전 목록을 받고, 그사이의 기록은 줄에 섰다가 끝에 들어갑니다. 기다려도 되는 일(`history rollback`, `branch use`, 외부 프로그램의 되돌리기)은 대기열로 보냅니다.
- 매 틱 쓰기 몫은 대기열들이 돌아가며 나눠 씁니다(`FabricWorldAccess.drain`).
- 남은 시간은 `JobEta`가 계산해 `/bp system job list`와 GUI 작업 목록에 보여 줍니다.
- 클립보드 붙여넣기, 도구, 브러시처럼 `SessionEditRunner`로 가는 편집도 `SessionEditRunner.inOrder`로 같은 대기열을 탑니다.

### ③ 작업 스레드에서의 월드 읽기

작업 스레드에서 블록 하나를 읽는 데 약 3ms가 듭니다. 바닐라의 `getBlockState`는 다른 스레드에서 부르면 매번 서버 스레드로 넘어가기 때문입니다. 그래서:
- `FabricWorldAccess`는 청크를 서버 스레드에서 한 번 복사해 두고 그 복사본을 읽습니다.
- `WorldAccess.prefetch`가 앞으로 읽을 청크를 미리 복사합니다(한 번에 64청크, 256청크 앞까지, 로드된 청크만). `FabricChunkAccessHelper`는 작업이 요청한 섹션 Y 범위(`prefetchMinSy..prefetchMaxSy`)만 복사하면서 완전히 빈 섹션은 공유 컨테이너를 재사용하고 블록 엔티티가 없으면 빈 맵을 반환해 할당을 줄이며, 버전 지도가 비어 있을 때 조회를 건너뛰고 `WorldAccess.getBlockSnapshot`은 선행 쓰기가 한 번 비워진 뒤 `flush()` 대기 없이 캐시된 `ChunkCopy`에서 바로 읽습니다.
- **이웃 읽기 편집(`SectionHaloExecutor` · `SectionHaloReader`):** 반경 16 이하의 유한 이웃 읽기 `set`/`replace`는 변경을 200만 칸까지 붙잡거나 `PreEditValues`로 훑는 대신 청크 기둥(`cx, cz`) 순서로 섹션마다 판정한 뒤 직전 열의 동쪽/남쪽 테두리만 보존(`horizontalReadDistance() == 0`인 수직 전용 마스크는 테두리 복사 생략)하고 균일 전체 섹션은 최대 높이 256까지 묶어 `BoxFillBatchOperation`으로 바로 제출합니다. 또한 `Mask.isPositionIndependent()`가 참이고 `WorldAccess.uniformSectionSnapshot`으로 현재 섹션과 이웃 6면의 균일 상태를 확인해 섹션 경계까지 조건이 일정하면 칸마다 순회하지 않고 O(1)로 전체 섹션을 건너뛰거나 `BoxFillBatchOperation`으로 내립니다. 무한 식 마스크·`//gtransform`·반경 16 초과는 기존 `PreEditValues` 경로로 폴백합니다.
- **열 단위 분할 및 직접 적재(`BoxFillBatchOperation` · `BatchQueueImpl` · `BatchQueuePumpController`):** 벌크 쓰기가 가능한 `AsyncEditSession.fillBox`는 전체 상자를 한 번 `BatchQueueImpl.submit`에 넘겨, `BatchQueueImpl`이 `BoxFillBatchOperation.sliceByChunkColumns`(청크 열당 최대 65,536칸, 높이 256)로 분할하고 대기열이 비어 있으면 워커 스레드 경합 없이 `chunksLoadedBox`를 한 번 부른 뒤 `ready`에 직접 올려 틱 끝 펌프를 한 번만 깨웁니다. `BatchQueuePumpController`는 같은 열·같은 `sourceId`와 통계를 공유하는 준비된 `BoxFillBatchOperation` 조각들을 최대 65,536칸까지 한 번의 `fillBoxBulk` 호출로 병합합니다.
- 패턴은 지금 블록이 필요할 때만 읽습니다(`Pattern.readsCurrentBlock()`). 모든 패턴에 지금 블록을 주었을 때 set/walls가 25~70배 느려졌습니다.

### ④·⑤ 틱 예산과 틱 끝 처리

- 쓰기는 서버 스레드에서만 일어나며, `TickBudgetTracker`와 `FabricScheduler`가 `50ms` 틱 주기에서 이번 틱에 이미 쓴 시간·안전 여유(전용 4ms, 통합 6ms)·최근 8틱 부작용 평균(상한 15ms)을 뺀 남은 시간을 계산합니다. 한도는 `tickTimeBudgetMs`(기본 40ms, 5~45, 값의 원본은 `EditTickBudget`)로 제한되며, 바닐라 서버 작업 큐가 밀리면 양보하고 과부하 틱에서도 최소 2ms를 보장하며, 비-벌크 쓰기도 `BatchBlockWriter`가 마감 시간에 맞춰 다음 틱으로 넘깁니다. 큰 편집 중에도 서버가 20TPS를 유지하는 이유입니다.
- 쓰기는 틱 끝(`END_SERVER_TICK`)에 몰아서 합니다. 바쁜 틱에 만든 `server.execute` 작업은 최대 3틱을 기다리기 때문입니다(`MinecraftServer.canExecute`).
- 아직 로드되지 않은 청크에 쓸 때는 묶음이 시작될 때 청크 로드를 요청하고, 로드될 때까지 그 묶음만 기다립니다(`BulkBlockWriter.chunksLoaded`). 편집용 청크 티켓(`EDIT_TICKET`, 600틱 후 만료)으로 한 번에 128개까지 로드합니다. 로드는 서버 스레드 밖에서 요청합니다.

### ⑥ 높이맵과 빛

- **높이맵:** 위쪽 블록을 없애는 쓰기는 바닐라가 열마다 한 칸씩 아래로 찾아 내려가 느립니다. 그래서 `FabricBulkPlacementHelper`는 정렬 상자 채우기(`fillBoxBulk`)에서 섹션마다 높이맵을 고치지 않고 청크 열 쓰기가 끝난 뒤 열당 한 번만 높이맵 네 개와 하늘빛 표면(`ChunkSkyLight`)을 다시 계산합니다. 위로 쌓는 낱칸 쓰기는 블록마다 갱신합니다.
- **하늘빛 표면(`ChunkSkyLight`):** 청크 열 또는 청크마다 한 번 다시 계산한 뒤 빛 검사를 넘깁니다.
- **빛 검사:**
  - **바닐라 빛 엔진:** 청크마다 빛 엔진 작업 하나에 몰아 넣습니다. 이때 "섹션이 비었다"는 알림은 그 묶음의 빛 검사와 같은 주기에 보내야 합니다. 한 주기 먼저 보내면 없앤 광원의 빛이 이웃 청크에 남습니다(아래 [개발자 함정](DEVELOPER_PITFALLS.md#빛) 참고). `FabricBulkPlacementHelper`의 `LightChecks`가 하늘 빛과 블록 빛 큐를 분리해, 대상 섹션과 6면 인접 섹션 모두 블록 빛이 0이고 발광 블록 변화가 없으면 블록 빛 `checkBlock`을 건너뜁니다. 또한 순수 바닐라 하늘빛 월드에서 `VanillaBulkRelighter`가 균일 불투명 섹션과 하늘에 열린 빈 섹션을 편집 끝 틱까지 모았다가 빛 스레드에서 한 번에 처리합니다. 새 지붕 아래는 `SkyShadowPrezero`가 지붕 청크(섹션 경계에 맞지 않는 부분 섹션에 지붕이 놓인 청크 포함)의 표면 아래 하늘빛을 배열 한 번으로 0으로 만들고 영역 경계에서만 바닐라 감소를 걸며, 되돌리기로 다시 열린 하늘은 `SkyOpenFill`이 표면부터 위로 15를 채우고 바닐라가 하는 자리에만 증가를 겁니다. 그 뒤 남은 외부 면 경계 셀(`collectOutsideFaces`) 과 부분 섹션 지붕의 면 셀 중 결과를 바꿀 수 있는 칸만 `checkBlock`을 받습니다(지붕·돌출부 아래는 `SHELL_ONLY` 폴백).
  - **넓은 편집의 빛 검사 나눠 넘기기(`LightPortions`):** 편집 전체를 봐야 하는 계산(섹션 상태, 외부 면, 열 끝)은 한 번에 하고, 빛 검사만 어두워질 칸 수를 어림해 묶음으로 넘깁니다. 앞 묶음이 끝나야 다음 묶음을 넘깁니다. 한 묶음에 드는 편집은 한 주기에 끝납니다. 묶음이 남아 있는 동안에는 `hasPending`이 참이고, 청크는 티켓으로 붙잡아 두며, 서버는 남은 빛을 끝낸 뒤 꺼집니다(60초 동안 한 묶음도 끝나지 않으면 경고를 남기고 포기).
  - **Starlight 계열(ScalableLux · Moonrise):** `StarlightChunkRelighter`가 `FabricBulkPlacementHelper`의 셀 단위 `checkBlock`·섹션 비움 알림을 건너뛰고 수정된 청크를 모았다가 쓰기 종료 뒤 1청크 테두리와 함께 두 모드의 공개 메서드(`relightChunks` 또는 `starlight$serverRelightChunks`)로 일괄 재조명합니다. ScalableLux에서는 작업 하나가 잠그는 5×5청크를 넘지 않게 겹치지 않는 타일(`TILE_EDGE`)로 나누고, 끝날 때까지 청크 티켓으로 붙잡아 둔 채 ScalableLux의 작업 스레드에서 재조명합니다. 엔진은 있는데 메서드가 없으면 경고를 한 번 남기고 블록 단위 검사로 돌아갑니다.
- **클라이언트 전송 분할 (`FabricChunkUpdatePacer` · `ChunkUpdatePacer`):** 빠른 대량 편집의 블록·섹션 갱신 알림은 바로 전부 보내지 않고 대기열에 모아 두었다가(`markSectionRangeFull`로 열 단위 연속 전체 섹션을 한 번에 등록), 매 월드 틱 시작 시 조명 엔진(`DeferredLighting`·`StarlightChunkRelighter`·`VanillaBulkRelighter` 포함)에 그 청크의 조명 작업이 남아 있지 않으면(최대 6틱 대기, 청크마다 따로 판단) 감시 플레이어와 가까운 청크부터 가장 느린 클라이언트가 바닐라 청크 묶음에 알린 속도(16청크 이상, `maxClientChunksPerTick` 기본 64 이하, 바이트는 `maxClientBytesPerTick` 기본 1 MiB를 같은 비율로; Moonrise처럼 바닐라 청크 묶음을 쓰지 않아 응답한 클라이언트가 없으면 상한)만큼 나눠 보냅니다([ADM-CFG-05](../spec/USER_OPERATIONS.md#저장-파일-config)). 한 청크에서 2개 이상 전체 섹션(또는 다중 섹션 합계 4,096칸 이상)이 바뀌면 섹션별 델타 패킷 N개 대신 단일 `ChunkDataS2CPacket`으로 묶어 보냅니다.
- 빠른 편집의 빛이 일반 배치와 똑같다는 것을 하네스(`light.fast_matches_vanilla`, `edit.section_fill`)가 셀 단위로 확인합니다.

---

## 3. 되돌리기 기록

- **기록 방식:** 바꾸기 전 블록을 배열 기반 표(`BlockChangeTable`)에 쓴 순서대로 남기며, 큰 섹션 편집은 `CompressedSection` 스냅샷으로 압축합니다. 섹션마다 비트셋을 두어 같은 칸이 두 번 바뀌어도 처음 값만 남깁니다.
- **메모리·디스크 저장 (`HistoryStorageMode`):** 어떤 모드가 무엇을 메모리에 두는지는 [ADM-CFG-06](../spec/USER_OPERATIONS.md#저장-파일-config)에 있습니다. `MEMORY`가 아니면 `HistoryServiceImpl`이 단계를 기록하자마자 백그라운드 스레드 하나에서 `BinaryChangeSetCodec`으로 파일에 쓰고, 그다음 단계들을 잇는 목록(`HistoryStore`의 `steps.bpi`)을 씁니다. 둘 다 `SafeFiles`로 쓰므로 언제 꺼져도 온전한 파일만 남고, 목록에는 이미 다 쓴 단계만 들어갑니다. 쓰는 동안의 되돌리기는 메모리의 사본(`inflightRef`)을 씁니다. `HistoryRollback`과 `HistoryBrowse`는 `DiskBackedChangeSet.intersectsSphere`로 반경 밖 파일을 열지 않고 건너뜁니다.
- **재시작 뒤:** 불러온 단계는 월드와 맞지 않을 수 있습니다. 서버가 저장 없이 꺼지면 월드가 기록보다 오래됐고, 구역 파일마다 저장된 때도 다릅니다. 그래서 불러온 단계(`DiskBackedChangeSet.isFromBefore`)는 `CheckedSteps`가 칸마다 지금 블록을 비교합니다. 편집이 남긴 블록이면 바꾸고, 이미 되돌린 모습이면 지나가고, 둘 다 아니면 누가 바꾼 칸이므로 두고 셉니다([CMD-HISTORY-19, 20](../spec/USER_OPERATIONS.md)). 엔티티·생물 군계·빛처럼 블록이 아닌 단계는 `PlatformChangeSet`으로 저장합니다. 파일 형식을 바꾸면 `BinaryChangeSetCodec.VERSION`이나 `HistoryStore.VERSION`을 올립니다. 다른 형식의 기록은 시작할 때 잊습니다.
- **묶음 번호:** 기록은 묶음 번호로 묶음을 따라갑니다. 그래서 한 세션 안에서 번호가 겹치면 안 됩니다. 2026-09-14 이전에는 큰 묶음을 나눈 조각이 각자 번호를 갖거나 번호가 0부터 다시 시작해서, 큰 편집의 되돌리기가 사라졌습니다.
- **되돌리기 시점:** 편집 작업이 아직 돌고 있을 때 `/bp history undo`를 하면, 되돌리기를 그 작업 뒤에 줄 세웁니다. 그 순간의 반쯤 된 결과를 되돌리지 않습니다.
- **되돌리는 범위:** `auto`(기본), `block`, `sel`, `all` 중 하나입니다. 블록 기록과 선택 기록은 따로 쌓입니다.

---

## 4. 블록을 놓는 방식: 기본은 "조용히"

BuildPali의 쓰기는 기본적으로 이웃에 알리지 않습니다(`PlacementPhysics.QUIET_FLAGS`). 쓰기의 부수 효과는 `SideEffects` 다섯 가지로 나뉩니다.

| 효과 | 기본 | 켜면 |
|---|---|---|
| `lighting` | 켜짐 (`delayed` 가능) | 빛을 다시 계산 |
| `neighbors` | 꺼짐 | 이웃 블록에 변경을 알림 (레드스톤 등) |
| `update` | 꺼짐 | 놓인 블록이 스스로 반응 (모래 낙하, 물 흐름) |
| `validation` | 꺼짐 | 이웃 블록이 모양을 다시 맞춤 (울타리 연결, 계단 모서리) |
| `entity_ai` | 켜짐 | 몹이 길을 다시 찾음 |

세 가지가 꺼져 있는 이유는 **편집이 자기가 쓴 칸 말고는 아무것도 바꾸지 않게** 하기 위해서입니다. 그래야 되돌리기가 정확합니다. 꺼져 있는 동안 생긴 이웃 갱신과 예약 틱은 믹스인(`NeighborUpdateSuppressionMixin`, `ScheduledTickSuppressionMixin`, `NoUpdatesFlagsMixin`)이 버립니다.

- 하나씩 바꾸기: `/bp system configuration performance.<효과> <on|off|delayed>` (또는 `performance`)
- 세 가지 한 번에: `/bp system configuration physics on`
- 이미 놓인 블록에 나중에 적용: `/bp edit update`, `/bp edit update shapes`, `/bp edit update physics`

---

## 5. 바닐라 생성은 덮어쓰기 층 위에서

`/bp generate feature`, `/bp generate structure`, 지형지물 브러시는 바닐라 생성 코드를 그대로 씁니다. 다만 월드에 바로 생성하지 않고 `OverlayStructureWorld`에 생성합니다.
- 읽기는 "지금 월드 + 이번에 쓴 것"을 봅니다.
- 쓰기는 메모리 맵에만 남고, `VanillaGeneration.writeChanges`가 그것을 플레이어 세션으로 보냅니다. 그래서 되돌리기가 됩니다.
- **엔티티는 만들지 않습니다.** 되돌릴 방법이 없기 때문입니다.
- **광석 지형지물은 거절합니다.** `OreFeature`는 청크 섹션에 직접 써서 덮어쓰기 층을 지나쳐 버립니다.
- `OverlayStructureWorld`는 리플렉션 프록시가 아니라 실제 클래스입니다. 프록시는 개발 실행(yarn 이름)에서는 되지만 배포 jar(intermediary 이름)에서는 메서드 이름이 달라 깨집니다.

지형 재생성(`/bp edit regenerate`, `RegenEngine`)도 임시 ProtoChunk에 생성한 뒤 결과를 세션으로 씁니다.

---

## 6. 권한

- 모든 권한 판정은 `PermissionService` 하나를 거칩니다.
- Fabric Permissions API에 물어보고, 답이 없으면 노드의 기본 OP 레벨로 판단합니다.
- 판정은 2초 동안 캐시됩니다.
- `permissions.csv`로 바꾼 노드 이름은 `PermissionMapper`가 적용합니다.
- GUI 패킷 op 중 엔진을 직접 부르는 것은 `ServerEditorActionHandler.directOpNode`에 노드가 있어야 합니다(2026-09-12 이전에는 회전, 붙여넣기, 스키매틱 op가 권한 검사 없이 열려 있었습니다).

자세한 노드 표는 [서버 관리 가이드](user-guides/SERVER_ADMIN_GUIDE.md)를 보세요.

---

## 7. 명령 트리와 별칭

- 모든 명령은 `/bp` 아래에 있습니다.
- 별칭은 `/bp <이름>`으로 실행됩니다. 이름이 비어 있으면 루트 명령(`/<이름>`)으로도 붙입니다(`DynamicRootCommandManager`).
- 루트 명령은 Fabric 명령 등록 이벤트의 늦은 단계(`buildpali:root_aliases`)에서, 디스패처마다 한 번씩 붙입니다. `/reload`로 디스패처가 새로 만들어져도 다시 붙습니다.
- WorldEdit이 설치되어 있으면 `//<이름>` 형태의 루트는 만들지 않습니다.
- 인자 치환은 `AliasArgs` 하나가 맡습니다(순서나 이름으로 준 인자, `$pos` 같은 상황 값). 정의를 읽고 검사하는 것은 `AliasTemplate`입니다.
- 서버의 실제 명령 경로 목록은 하네스 `docs.command_tree_dump`가 `command-tree.txt`로 씁니다. 문서의 명령은 이 목록과 대조합니다.

---

## 8. 저장되는 상태

| 상태 | 위치 | 언제 |
|---|---|---|
| 서버 설정 | `config/buildpali-core.json`, `buildpali-server.json` | 시작할 때 읽음 |
| 별칭, `$변수` | `config/buildpali_aliases.json`, `buildpali_args.json` | 바뀔 때 저장 |
| 선택 영역 | `config/buildpali/selections.json` | 30일, 최대 1000명분 보관. 접속하면 복원 |
| 설계도 | `config/buildpali/schematics/*.nbt` | 바닐라 구조물 형식. 형식은 api `ClipboardFormats`에 등록된 것을 씀(core: `.nbt`, 3D I/O 모듈: `.schem` `.schematic` `.litematic`) |
| 독·탭 배치 (클라이언트) | `DockLayoutStore` | 편집기를 닫을 때 저장 |
| 되돌리기 기록 | 메모리 | 서버를 끄면 사라짐 |

---

## 관련 문서

- [모드 호환성(개발자용)](MOD_COMPATIBILITY_INTERNALS.md): 다른 모드와 부딪히는 지점과 처리 방법
- [개발자 함정 모음](DEVELOPER_PITFALLS.md): 실제로 버그를 냈던 규칙들
- [PACKET_SPECIFICATION.md](networking/PACKET_SPECIFICATION.md): 패킷 형식
