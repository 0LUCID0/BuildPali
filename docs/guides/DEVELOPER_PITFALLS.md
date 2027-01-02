# BuildPali 개발자 함정 모음

실제로 버그를 냈던 규칙을 모았습니다. 대부분 테스트가 통과하는 동안에도 기능을 조용히 망가뜨렸습니다. 각 항목은 규칙, 이유, 어기면 생기는 일 순서로 적었습니다. 전체 흐름은 [런타임 구조](ARCHITECTURE_RUNTIME.md)를 먼저 보세요.

---

## 스레드와 실행 순서

### `server.execute(r)`는 작업 안에서 바로 실행되지 않는다
- **규칙:** 서버 스레드에서 이미 작업(패킷 처리, 다른 `server.execute` 본문)이 돌고 있으면, `ReentrantThreadExecutor`는 `r`을 대기열에 넣습니다. 그 자리에서 실행하지 않습니다.
- **생긴 일:** `FabricWorldAccess.setBlock`이 이 방식에 기대고 있었습니다. 그래서 편집이 "끝났다"고 한 뒤에 쓰기가 일어났고, 다음 편집이 옛 블록을 읽었습니다(두 번 뒤집기가 서로를 지움).
- **지금:** `isOnThread()`면 바로 놓습니다. 월드를 읽는 편집은 패킷을 받은 시점이 아니라 대기열에 들어간 작업 안에서 읽어야 합니다.

### 서버 스레드에서 청크 생성 Future를 `join()`하지 않는다
- **생긴 일:** `/bp edit regenerate`이 새 월드에서 서버를 멈췄습니다. 작업 스레드의 `populateNoise`가 주변 구조물 청크를 `World.getChunk`로 요청하는데, 그 요청이 서버 스레드로 돌아옵니다. 그런데 서버 스레드는 `join()`에서 기다리고 있었습니다.
- **지금:** `RegenEngine`은 작업 대기열에서 서버 스레드 밖에 있는 동안만 `join()`합니다. 서버 스레드가 비어 있어 그 요청에 답합니다. 월드를 한 칸씩 읽는 표면 만들기만 청크 하나씩 서버 스레드에 맡깁니다.
- **증상:** 하네스에 "server query failed: TimeoutException"이 연달아 나오고, jstack에서 Server thread가 `join()`에 멈춰 있습니다.

### `getChunkFutureSyncOnMainThread`를 서버 스레드에서 부르지 않는다
- **이유:** 서버 스레드에서 부르면 청크가 생길 때까지 거기서 막힙니다. 첫 시도에서 300ms 틱 끊김이 생겼습니다.
- **지금:** 서버 스레드 밖(`Util.getMainWorkerExecutor`)에서 요청합니다.

### 틱 끝에 끝나는 작업의 `runSync`는 먼저 들어온 작업보다 앞선다
- **생긴 일:** 틱 끝에서 작업을 완료하는 코드는 `runSync`를 서버 스레드에서 바로 실행합니다. 그래서 먼저 들어와 기다리던 작업(작업 등록, 시작 메시지)보다 먼저 돕니다.
- **지금:** `PlayerWorkQueue`는 늦게 도착한 등록을 무시합니다.

### `isChunkLoaded`는 "데이터가 있다"가 아니다
- **이유:** 이 값은 티켓 레벨만 봅니다. 청크 데이터가 있는지는 `getWorldChunk != null`로 확인합니다.
- `getLoadedChunkCount`도 데이터가 있는 청크가 아니라 홀더 개수를 셉니다.

---

## 편집 엔진

### 마스크는 쓰기 전에 월드에 묶는다 (`MaskBinding`)
- **생긴 일:** 2026-09-12까지 `#surface`, `#offset`, `#brightness`, `#region`은 묶이지 않은 기본값(모두 통과)으로 돌았습니다. `&`, `|`, `!` 조합은 그 묶기마저 삼켰습니다.
- **규칙:** 마스크를 월드에 대어 보는 곳은 모두 `MaskBinding.bind(mask, worldAccess, pos1, pos2)`를 불러야 합니다. 새로 마스크를 쓰는 곳이 이것을 빼먹으면, 다시 모든 블록이 조용히 통과합니다.
- `MaskParser`는 모르는 문법이나 등록되지 않은 블록 이름을 거절합니다. 예전에는 `>stone` 같은 오타가 아무것도 안 맞는 블록 이름이 됐고, 앞에 `!`을 붙이면 모든 블록에 맞았습니다.

### 패턴이 지금 블록을 읽게 하려면 `readsCurrentBlock()`을 켠다
- **규칙:** 지금 있는 블록을 바꾸는 패턴은 `Pattern.readsCurrentBlock()`을 true로 재정의합니다. 감싸는 패턴은 안쪽 값을 그대로 넘깁니다.
- **이유:** 작업 스레드에서 블록 하나를 읽는 데 약 3ms가 걸립니다. 모든 패턴에 지금 블록을 주었더니 set이 25~70배 느려졌습니다.
- 패턴이 null이나 지금 블록을 돌려주면 "그대로 두기"로 보고 아무것도 쓰지 않습니다.

### `Block` 구현체 간 동등성 비교는 속성과 데이터 키까지 확인한다
- **생긴 일:** 과거 `FabricBlockImpl.equals`가 id만 비교할 때 `Block.equals`로 키를 잡은 캐시·팔레트와 `BatchQueuePumpController`의 수직 박스 병합이 계단·원목 등의 블록 상태를 하나로 덮어썼습니다.
- **규칙:** `FabricBlockImpl.equals`는 이제 id·속성·데이터 키 부재까지 비교하지만, 구현체(`PlatformBlock`, `SimpleBlock` 등)가 섞이는 코어 로직에서는 `BatchQueuePumpController.sameBlockState`처럼 id·속성·데이터 키를 모두 비교하거나 참조 동일성(identity)으로 구분합니다.

### 월드 높이 상한은 `getHeight()`가 아니라 `getTopY()`다
- **생긴 일:** `SessionBrushContext.isWithinBounds`가 `pos.getY() < mcWorld.getHeight()`를 써서 오버월드(`bottomY=-64`, `height=384`, `topY=320`)에서 Y=320..383을 유효 범위로 오판했습니다.
- **규칙:** Y 좌표 상한 비교는 항상 `world.getTopY()`(또는 `world.isInBuildLimit`)를 씁니다. `getHeight()`는 총 높이(칸 수)이지 최대 Y 좌표가 아닙니다.

### 음수 Y(`-64..-1`)를 "표면 없음" 센티널로 쓰지 않는다
- **생긴 일:** `MeshDeformHeightmapAlgorithms`, `MeshDeform3DAlgorithms`, `MeshDeformCommandHandler`, `ServerSculptHandler`가 표면 없음 센티널로 `-1`과 `surfY < 0`을 써서 오버월드 음수 고도(`-64..-1`) 지형 변형이 0블록으로 조용히 건너뛰어졌습니다.
- **규칙:** 표면 없음은 `null` 또는 `MeshDeformEngine.NO_SURFACE`(`Integer.MIN_VALUE`)로 나타내고, 유효 범위는 `world.getBottomY()` 이상으로 판정합니다.

### 영역 부피와 한도 추정은 64비트 `long`으로 계산한다
- **생긴 일:** `BlockCountEstimator`와 `CuboidShape`가 `sizeX * sizeY * sizeZ`를 32비트 `int`로 곱해 `2^31` 이상 선택 영역이 음수로 오버플로되었고, `ServerPreflightManager.holdOverLimit`의 `blocks <= limit` 검사를 우회했습니다.
- **규칙:** 좌표 차·면적·부피 계산은 `long` 포화 연산(`BlockCountEstimator.estimateLong`)으로 수행하고, 프리플라이트/보안 검사의 예외 처리는 Fail-Open 대신 Fail-Closed로 거절합니다.

### 선택 상자 밖에 쓰는 새 명령은 `JobFootprint.UNKNOWN`으로 둔다
- **이유:** `IN_SELECTION` 목록에 든 명령만 "선택 상자 +1칸 안에만 쓴다"고 칩니다. 상자 밖에 쓰는 명령을 여기 넣으면, 겹치는 작업이 동시에 돌아 결과가 실행 순서에 따라 달라집니다.

### 묶음 번호는 세션 안에서 겹치면 안 된다
- **이유:** 되돌리기 기록은 묶음을 번호로 따라갑니다.
- **생긴 일:** 큰 묶음을 나눈 조각이 각자 번호를 갖거나, flush마다 번호가 0부터 다시 시작했습니다. 그래서 16×40×16 set은 되돌리기가 아예 없었고, 4M set은 3.81M만 남았습니다.

### 섹션 채우기는 섹션 하나의 블록이 한 묶음에 있어야 한다
- **규칙:** 빠른 섹션 교체(`fillSection`)는 4096칸이 모두 한 실행(run)에 있을 때만 일어납니다.
- 그래서 set/replace는 `PackedPos.forEachBySection` 순서로 돌고, `packByChunk`는 섹션 높이순으로 안정 정렬합니다. 묶음을 나누는 지점은 `PackedPos.runEnd/runStart`로 자릅니다.
- 이 순서를 깨도 결과는 맞습니다. 다만 섹션 교체가 일어나지 않아 느려집니다.

### 블록 컨테이너의 `copy()`를 월드에 넣거나 거기에 쓰지 않는다
- **규칙:** 월드에 넣을 섹션의 블록 컨테이너는 새로 만듭니다(`PalettedContainer` 생성 후 `swapUnsafe`). 다른 컨테이너의 `copy()`는 읽기에만 씁니다.
- 1.21.1에서 `copy()`한 컨테이너의 팔레트는 원본을 크기 변경 대상으로 기억합니다. 사본에 17번째 블록 종류가 들어오면 원본의 팔레트가 커지고, 사본에는 틀린 블록이 저장됩니다. 예외도 나지 않습니다.
- 공유 견본을 `copy()`해 섹션으로 넣으면, 나중에 그 섹션에 블록 종류를 늘리는 평범한 편집이 틀린 블록을 남깁니다. `PartialSectionContainerTest`가 이것을 확인합니다.

---

## 빛

### "섹션이 비었다" 알림은 그 묶음의 빛 검사와 같은 주기에 보낸다
- **이유:** 바닐라는 `setSectionStatus`와 `checkBlock`을 한 빛 주기의 PRE_UPDATE 작업으로 보냅니다. 묶어 보낸 빛 검사(`enqueue(x,z).thenRun`)는 POST_UPDATE, 즉 한 주기 뒤입니다.
- **생긴 일:** 그 사이에 비었다고 표시된 섹션은 빛 데이터를 잃었습니다. 그래서 없앤 발광석의 빛이 이웃 청크에 남아 청크와 함께 저장됐습니다("유령 빛").
- **지금:** "비었다"는 묶음의 빛 검사 바로 앞에 보냅니다(아직 비어 있을 때만). "비어 있지 않게 됐다"는 바로 보냅니다. `DeferredLighting`도 같습니다.
- **테스트:** 빛 기록이 있는 청크에서만 드러납니다. 새 레인에서 한 번 통과한 것은 아무것도 증명하지 않습니다. `-PeditorTestLane=N`으로 같은 레인에서 두 번 돌립니다.

### 빛 검사를 한 번에 너무 많이 넘기지 않는다
- **이유:** 바닐라는 한 주기에 넘겨받은 검사를 모두 대기열에 펼친 뒤에야 처리합니다. 얇은 판 아래의 밝은 칸이 전부 대기열에 들어가, 칸마다 16바이트와 배열을 늘릴 때의 사본이 듭니다.
- **생긴 일:** 1300×1249칸 판에서 대기열이 `long` 1억 개를 넘어 4 GB 서버의 메모리가 모자랐습니다.
- **바닐라의 동작(고치지 않음):** 빛 작업이 메모리 부족이나 예외로 죽으면 바닐라의 `ServerLightingProvider`는 "도는 중" 표시를 되돌리지 않아 빛 주기를 다시 시작하지 않습니다. 그 뒤 새 청크를 기다리는 서버 스레드는 끝없이 기다립니다. 다른 모드 때문에 죽어도 같습니다.
- **지금:** `LightPortions`가 청크의 256개 열을 모두 세어 묶음의 크기를 정합니다. 몇 열만 골라 세면 바둑판 같은 무늬를 통째로 놓칩니다. 블록이 없는 열의 `ChunkSkyLight` 높이는 `Integer.MIN_VALUE`이므로 1을 빼기 전에 거릅니다(공허 월드에서 빛 계산이 끝나지 않았습니다). 새 경로도 `VanillaBulkRelighter`를 거쳐 넘깁니다.
- **테스트:** `tools/checks/light_portions.py`. 땅에 마을이 있으면 편집이 없어도 빛이 바뀌므로 넓은 땅은 구조물 없이 만듭니다.

### 빛 엔진이 바뀌어 있을 수 있다
- `getChunkSkyLight()`는 null일 수 있습니다(ScalableLux, Moonrise).
- `ServerLightingProvider.enqueue`는 예외를 던질 수 있습니다(Moonrise).
- 빛 대기열이 비어 보여도 아직 계산 중일 수 있습니다.
- 자세한 내용은 [모드 호환성(개발자용) 3절](MOD_COMPATIBILITY_INTERNALS.md#3-빛-엔진-대체-모드)을 보세요.

---

## 바닐라 코드와 이름

### 리플렉션 프록시로 게임 인터페이스를 구현하지 않는다
- **이유:** `java.lang.reflect.Proxy`로 메서드 이름을 맞추는 방식은 개발 실행(yarn 이름)에서만 됩니다. 배포 jar에서는 intermediary 이름(`method_8320` 등)이라 깨집니다. Loom은 컴파일된 코드의 이름만 바꿉니다.
- **규칙:** 실제 클래스로 구현합니다(`OverlayStructureWorld`처럼). 추상 메서드 목록은 짐작하지 말고 named MC jar에서 javap로 뽑습니다.
- 리플렉션으로 다른 모드의 메서드를 찾을 때는 이름 후보를 여러 개 둡니다(`StarlightLightWriter`: `getBlockNibbles`, `starlight$getBlockNibbles`).

### 바닐라 생성은 덮어쓰기 층을 거친다
- **규칙:** 새 생성 경로도 `OverlayStructureWorld`로 생성하고 세션으로 씁니다. ServerWorld에 바로 생성하면 되돌릴 수 없습니다.
- 청크 섹션에 직접 쓰는 지형지물(`OreFeature`)은 `VanillaGeneration.writesChunksDirectly`로 거절합니다.

### `DecoderHandlerMixin`은 서버 수신(C2S) 패킷의 예외를 막지 않는다
- **이유:** `DecoderHandler`는 클라이언트(S2C)와 서버(C2S) 양쪽에서 동작합니다. 서버 수신 측에서 추가 바이트 `IOException`을 취소하면 잘못된 클라이언트 프레임이 연결 해제되지 않고 남은 바이트가 다음 패킷으로 재디코딩됩니다.
- **규칙:** `DecoderHandlerMixin`은 `NetworkSide.SERVERBOUND`일 때 즉시 반환해 바닐라 연결 해제를 유지합니다.

### 같은 코드를 건드리는 다른 모드와 겹치지 않는 믹스인을 쓴다
- **규칙:** 다른 모드(Axiom 등)도 거는 코드(낙하 블록, 농지 밟기, 플레이어 피해)에는 취소만 하는 HEAD 주입을 씁니다. 같은 호출에 `@Redirect`를 두 모드가 걸면 충돌합니다.
- 다른 모드가 메서드를 통째로 바꾸면, 그 안으로 들어가는 믹스인은 플러그인에서 뺍니다([모드 호환성(개발자용) 2절](MOD_COMPATIBILITY_INTERNALS.md#2-믹스인-플러그인-함께-깔린-모드에-따라-믹스인-고르기)).

### 다른 모듈이 새 라이브러리를 쓰면 전체 모드 실행에도 올라가야 한다
- **있었던 일:** gui가 imgui-java를 `implementation` + `include`로 넣었지만, 전체 모드 실행(`runAllModsClient`, IDE의 All BuildPali Mods Client)은 다른 모듈을 출력 폴더로만 클래스패스에 넣습니다. 그래서 편집기 키를 누르자 `NoClassDefFoundError: imgui/type/ImString`으로 게임이 꺼졌습니다. gui 단독 `runClient`에서는 문제가 없었습니다.
- **규칙:** core의 `build.gradle.kts`가 다른 모듈의 `include(...)` 외부 라이브러리를 `localRuntime`(전이 없음)으로 자동으로 올립니다. 배포 jar에 넣는 라이브러리는 `include`로 선언하세요. 빌드 파일을 바꾼 뒤에는 `sf runclient`로 Gradle을 거쳐 새로 실행합니다. 예전 실행 명령을 다시 쓰면 클래스패스도 예전 그대로입니다.

---

## 클라이언트와 GUI

### 스크롤되는 창에서 픽셀 배율을 정할 때는 스크롤바 폭을 확보한다
- 월드 단면은 가로 배율이 커지면 세로로도 길어집니다. 스크롤바가 나타나 줄어든 폭을 다음 프레임의 기준으로 삼으면, 배율이 작아져 스크롤바가 사라지고 다시 같은 과정이 반복됩니다.
- 창의 폭에서 스크롤바 자리를 확보한 뒤 정수 배율을 정하고, 화면과 텍스처에 같은 상한을 적용합니다. 경계 폭에서 여러 프레임을 그려야 진동을 확인할 수 있습니다.

### GUI는 채팅으로 명령을 보내지 않는다
- **규칙:** `GuiEditorPackets.bpCommand`(op `bp_command`)를 씁니다. 1.21에서 `sendChatMessage("/bp ...")`는 공개 채팅에 글을 올릴 뿐입니다.
- 엔진을 직접 부르는 새 op에는 `ServerEditorActionHandler.directOpNode`에 권한 노드를 줍니다.
- 새 GUI 명령 빌더는 하네스 `commands.gui_buttons_parse`에 넣습니다. 서버 디스패처로 파싱해 죽은 경로를 찾습니다.

### 마스크는 `mask set` 하나다
- 모든 편집에 "이 블록만 건드리기"는 `mask set <마스크>`(해제는 `none`)입니다. 예전의 `mask mask`(생성기 전용)와 `mask gmask`는 없어졌습니다.
- 세션의 `maskExpression`은 아직 생성기 코드가 읽지만 정하는 명령이 없습니다. 새 코드는 그것을 읽지 말고 전역 마스크를 쓰세요.

### GUI 글에 유니코드 글꼴 기호(이모지 등)를 쓰지 않는다
- **이유:** U+0250 이후의 문자는 게임의 유니코드 글꼴(16px 글리프를 8로 그림)에서 오며, GUI 배율 1에서 획이 빠지고 3에서는 고르지 않습니다(하네스 `bench.text_lab`, `bench.symbol_lab`). 한글은 편집기가 짝수 배율로 지킵니다.
- **규칙:** 라틴 비트맵에 있는 기호(`bench/latin_font_symbols.txt`, 46자: → ← ▶ ▼ ✓ × ★  등)나 아이콘 텍스처(`GuiIconResources.icon16`, 기호만 있는 버튼은 `flatWithIcon`)를 씁니다. 0.75배 같은 분수 배율 글자도 쓰지 않습니다.
- **검사:** `./gradlew checkUiSymbols`(`check`에 포함)가 GUI의 문자열 리터럴과 en/ko 언어 값에서 찾아 실패시킵니다. 새 기호는 `bench.symbol_lab`에서 비트맵으로 확인된 뒤 목록에 넣습니다.

### 월드 안 글자는 `SEE_THROUGH`여도 지형에 가려진다
- **생긴 일:** 선택 상자 위에 띄운 크기 라벨(`TextLayerType.SEE_THROUGH`)이 앞에 나무나 언덕이 있으면 보이지 않았습니다. 같은 자리 바로 아래, 카메라 쪽 빈 공간에 그리면 보였습니다(2026-11-16, 1.21.1). 이 텍스트 레이어도 깊이 테스트를 받습니다.
- **규칙:** 벽 너머로 보여야 하는 월드 글자는 "벽 너머로 보인다"고 가정하지 않습니다. 카메라에서 그 지점으로 가는 선 위, 카메라에서 1블록 거리에 그리고 거리에 비례해 크기를 줄이면, 화면에서는 같은 자리·같은 크기로 지형 앞에 나옵니다. 3블록이면 눈높이에서 내려다볼 때 이미 땅속입니다.
- **확인 필요:** 같은 방식을 쓰는 `RulerLabelRenderer`(자 거리)와 `AnnotationRenderer`(주석)도 가려질 가능성이 큽니다. 게임에서는 아직 확인하지 않았습니다.
- 글자색을 선택 색(기본 파랑)으로 하면 어두운 지형에서 안 보입니다. 어두운 판 위 흰 글자를 씁니다.

### 깊이 테스트 없는 선 레이어는 `RenderLayer`를 상속해서 만든다
- **이유:** 1.21.1에서 `RenderLayer.of`는 패키지 전용이라 모드 코드에서 부를 수 없습니다. 생성자는 public이고 렌더 단계(`LINES_PROGRAM`, `ALWAYS_DEPTH_TEST` 등)는 protected입니다.
- **규칙:** `SeeThroughLines`처럼 하위 클래스가 시작·종료 Runnable에서 단계들을 직접 켜고 끕니다. access widener가 필요 없습니다. 레이어 객체는 정적 초기화가 아니라 처음 쓸 때(렌더 스레드에서) 만듭니다.

---

## 문구와 로그

### 플레이어에게 보이는 글은 모두 언어 키로
- `LocalizationService.msg(key, "name", value, ...)`는 키가 없으면 키 문자열을 그대로 보여 줍니다. 자리표시자는 호출하는 쪽이 넘긴 정확한 이름만 채웁니다.
- en_us와 ko_kr에 둘 다 넣고, 자리표시자 이름이 맞는지 확인합니다. 하네스는 채팅 글자가 아니라 월드 상태를 보므로 이것을 잡지 못합니다.
- GUI 글의 `%d`는 `GuiText.tr`로 채웁니다.
- 새 `/bp` 명령에는 HelpRegistry 페이지, en/ko 설명, 인자 없는 명령의 `flow(...)` 단계가 필요합니다. 하나라도 없으면 `help.covers_every_command`가 실패합니다.
- UI 문구에 다른 제품과 비교하는 표현을 쓰지 않습니다.

### 로그는 SLF4J, `buildpali-<영역>` 로거로
- `System.out/err`, `printStackTrace`, `java.util.logging`을 쓰면 `./gradlew checkLogging`(`check`에 포함)이 실패합니다.
- 수준 기준은 [서버 관리 가이드](user-guides/SERVER_ADMIN_GUIDE.md#로그)에 있습니다. ERROR와 WARN에는 예외 객체를 함께 넘깁니다.
- 문제를 볼 때는 INFO 줄을 늘리지 말고 `-PbpLog=영역:debug`(개발 실행) 또는 `-Dbuildpali.log=...`로 수준을 올립니다.

---

## 하네스 (`-PeditorTest`)

- **결과를 월드 상태로 확인합니다.** "오류가 없었다"로 판단하지 않습니다. 여러 기능이 아무것도 안 하면서 "성공"했었습니다.
- **실패할 수 있는 테스트만 의미가 있습니다.** 고친 것을 한 번 되돌려 새 케이스가 실패하는지 봅니다(`-PeditorTestFlag=` 음성 대조).
- **검사 도구가 "모름"을 "정상"으로 답하지 않게 합니다.** 작업이 끝났는지 묻는 `bpJobs()`가 이름이 바뀐 메서드를 찾다 난 오류를 삼키고 석 달 동안 "없음"을 돌려줘, 케이스들이 기다리지 않고 지나갔습니다. 코어는 이름으로 찾지 않고 직접 부릅니다(staticAudit 23번). 단계나 서버 조회가 예외를 내면 그 케이스는 실패합니다(`EditorInteractionTestHarness.caseError`).
- **상태가 있는 블록을 씁니다.** 예: `oak_stairs[facing=east,half=top]`. 상태 없는 블록만 쓴 케이스들은 모든 쓰기가 속성을 잃는 버그를 숨겼습니다.
- **케이스를 추가할 때:**
  - 영역 `*Cases.java`(`client/util/testing/cases/<core|tools|ui|system>/`)에 정의합니다.
  - `HarnessRegistry.RUN_ORDER`에 이름을 넣습니다. 빠지거나 겹치면 staticAudit 31번과 하네스 실행이 게임을 켜기 전에 실패합니다.
  - 이름으로 지정한 케이스가 돌지 않으면 실행이 실패로 끝납니다(`specVerify`).
  - 필요하면 레벨 목록에도 넣습니다.
- **고친 영역의 묶음만 돌립니다:** `-PeditorTestOnly=a.*,b.c` 또는 도메인 스위트 `-PeditorTestSuite=contract,ai-mcp`. 전체 실행은 넓은 변경에만 합니다.
- **전체 392+ 케이스를 단일 클라이언트로 1시간 이상 연속 실행하지 않습니다.** 장시간 단일 세션에서는 MC 1.21.1 `BitmapFont$BitmapFontGlyph$1.upload`가 `IllegalStateException: Image is not allocated.`로 크래시할 수 있습니다(단독 실행 시 정상 통과). 전체 회귀는 `-PeditorTestShard=k/N`과 `-PeditorTestLane=(k-1)%8`, 또는 `tools/scripts/run-editor-tests-sharded.ps1 -Shards 4`로 새 JVM과 독립 레인으로 분할 실행합니다.
- **샤드 경계는 접두사 묶음을 쪼개지 않습니다.** `EditorTestPlan`은 `+-6` 범위 내의 접두사 경계로 분할점을 스냅해 `schem.*` 같은 상태 의존 인접 케이스가 같은 샤드에 남도록 유지합니다.
- **하네스가 도는 동안 컴파일하지 않습니다.** GUI 모드는 build/classes에서 돕니다.
- **빛 비교는 빛이 멈춘 뒤에 합니다(`HarnessLight.lightStable`).** Moonrise에서는 대기열이 비어도 계산 중일 수 있습니다.
- 실행 옵션·도메인 스위트·샤드 분할 전체는 [개발 환경 가이드 8절](dev-environment.md#8-실행-옵션-및-gui-하네스-플래그--p--d)에 있습니다.

### 핫스왑 이후의 설정 자동 저장

개발 클라이언트에서 설정 필드가 이동한 뒤 자동 저장 스레드가 JBR의 필드 접근자에서 접근 위반으로 종료된 사례가 있습니다. 설정 JSON용 Gson의 리플렉션 어댑터는 읽기·쓰기 한 번에만 사용합니다. 직렬화를 먼저 마치고 같은 디렉터리의 임시 파일에 쓴 다음 기존 설정을 교체합니다. 저장 도중 프로세스가 종료되어도 다음 실행에 사용할 파일을 보존하기 위해서입니다.
