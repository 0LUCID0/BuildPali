# BuildPaliCoreFabricMod Public API & 커맨드 분리 가이드

> 최종 업데이트: 2025-12-31  
> 범위: 서버 플러그인/모드가 BuildPali Core 기능을 호출할 때 참고하는 정리, 그리고 `/bp` 커맨드 트리 분리 구조

---

## 개요
`BuildPaliCoreFabricMod`는 Core 모듈 진입점으로, 서버 코드나 다른 모드에서 선택/클립보드/메시지 등을 재사용할 수 있는 public API를 노출합니다. 커맨드 트리는 `dev.buildpali.command.categories.*` 아래의 카테고리 클래스로 분리되어 `ModCommandRegister`가 일괄 등록합니다.

---

## Static 메서드 API

### 선택(Selection)
| 메서드 | 설명 | 반환 |
|--------|------|------|
| `getPlayerSelection(String playerId)` | 플레이어 SelectionService 반환 | `SelectionService` |
| `setPlayerPos1(String playerId, BlockPos3i pos)` | 플레이어 pos1 지정 | `void` |
| `setPlayerPos2(String playerId, BlockPos3i pos)` | 플레이어 pos2 지정 | `void` |
| `getHPosTarget(ServerPlayerEntity player)` | 바라보는 위치(원거리) 반환 | `BlockPos3i`(nullable) |

### 클립보드(Clipboard)
| 메서드 | 설명 | 반환 |
|--------|------|------|
| `getClipboardManager()` | ClipboardManager 인스턴스 | `ClipboardManager` |
| `copyToClipboard(ServerPlayerEntity player)` | 선택 영역을 클립보드에 복사 | `int`(블록 수) |
| `cutToClipboard(ServerPlayerEntity player)` | 선택 영역을 잘라내기 | `int` |
| `pasteFromClipboard(ServerPlayerEntity player, BlockPos3i targetPos)` | 클립보드 붙여넣기 | `int` |
| `rotateClipboard(ServerPlayerEntity player, int angle)` | 클립보드 회전 | `boolean` |
| `flipClipboard(ServerPlayerEntity player, String axis)` | 클립보드 뒤집기 | `boolean` |
| `setClipboard(String playerId, Map<BlockPos3i, String> data, BlockPos3i origin)` | 클립보드 덮어쓰기 | `int`(-1=초과) |
| `getClipboard(String playerId)` | 클립보드 데이터 조회 | `Map<BlockPos3i, String>` |
| `getClipboardOrigin(String playerId)` | 기준점(origin) 조회 | `BlockPos3i` |
| `getClipboardSize(String playerId)` | 블록 개수 | `int` |
| `getClipboardMaxBlocks()` | 최대 블록 수 | `int` |
| `getPlayerClipboard(String playerId)` | API Clipboard 형태 조회 | `Clipboard` |
| `setPlayerClipboard(String playerId, Clipboard clipboard)` | API Clipboard 형태로 설정 | `void` |

### 브러시(Brush)
| 메서드 | 설명 | 반환 |
|--------|------|------|
| `getBrushManager()` | BrushManager 인스턴스 | `BrushManager` |

### 진행 표시(Progress)
| 메서드 | 설명 | 반환 |
|--------|------|------|
| `getProgressDisplay()` | ScoreboardProgressDisplay | `ScoreboardProgressDisplay` |

### 서버(Server)
| 메서드 | 설명 | 반환 |
|--------|------|------|
| `getServer()` | MinecraftServer 인스턴스 | `MinecraftServer`(nullable) |

### 메시지(Message)
| 메서드 | 설명 | 반환 |
|--------|------|------|
| `msg(String key, String... placeholders)` | 지역화 메시지 Text | `MutableText` |
| `getLocalizedString(String key, String... placeholders)` | 지역화 문자열 | `String` |
| `getMessageProvider()` | LocaleMessageProvider | `LocaleMessageProvider` |

---

## 간단 사용 예시

### 1) 선택 영역 가져와서 작업하기
```java
String playerId = player.getUuidAsString();
SelectionService sel = BuildPaliCoreFabricMod.getPlayerSelection(playerId);
if (sel != null && sel.isComplete()) {
    BlockPos3i min = sel.getMin();
    BlockPos3i max = sel.getMax();
    // TODO: min/max를 사용해 영역 처리
}
```

### 2) 클립보드 사용
```java
int copied = BuildPaliCoreFabricMod.copyToClipboard(player);
BlockPos3i targetPos = BlockPos3i.of(x, y, z);
int pasted = BuildPaliCoreFabricMod.pasteFromClipboard(player, targetPos);
```

### 3) 메시지 전송
```java
source.sendFeedback(() -> BuildPaliCoreFabricMod.msg(
    "message.buildpali.set.complete",
    "count", "1000"
), false);
```

---

## CommandUtils 유틸리티
커맨드 등록/검증에 공통으로 쓰이는 헬퍼. (패키지 위치: `dev.buildpali.command.util.CommandUtils` 또는 플랫폼별 util 네임스페이스)

```java


String playerId = getPlayerId(ctx);
if(!

requireSelection(ctx, playerId))return 0;
BlockPos3i min = getSelectionMin(playerId);
BlockPos3i max = getSelectionMax(playerId);
Block block = createBlock("minecraft:stone");

sendFeedback(ctx, "message.buildpali.success","count","100");
```

---

## 커맨드 분리 구조(카테고리)
`IBPCommandCategory`를 구현한 클래스들이 `/bp` 하위에 자신의 노드를 등록합니다. `ModCommandRegister`가 목록을 순회하며 `register` 호출.

| 카테고리 클래스 | 주요 명령 |
|----------------|-----------|
| `SelCommands` | wand, pos1/pos2, expand, contract, shift, size |
| `EditCommands` | set, replace, walls, outline, smooth, swap, remap |
| `ClipCommands` | copy, cut, paste, rotate, flip |
| `GenCommands` | sphere, cyl, pyramid, forest, maze |
| `BrushCommands` | brush 바인딩/설정 |
| `ToolCommands` | tool(tree/info/cycler) 바인딩 |
| `SchemCommands` | schem load/save (미구현 시 템플릿) |
| `HistoryCommands` | undo, redo, clearhistory |
| `UtilCommands` | drain, fixwater, ex, butcher |
| `MacroCommands` | macro 녹화/재생 |
| `NavCommands` | jumpto, thru, up |
| `SysCommands` | limit, fast, cancel, gmask/mask |
| `HelpCommands` | /bp help (카테고리/명령 안내) |
| `AliasCommands` | /bp alias add/remove/list 및 호출 |
| `ModCommandRegister` | 위 카테고리들을 일괄 등록 |

### 레거시 BuildPaliCommandRegistry
- 기존 단일 클래스 트리는 더 이상 사용하지 않으며, 현재는 no-op로 남겨져 있습니다.
- 새 커맨드는 반드시 카테고리 클래스로 추가하고 `ModCommandRegister`에 포함시켜야 합니다.

---

## 실행 우선순위 가이드
| 우선순위 | 명령/카테고리 | 이유 |
|---------|---------------|------|
| 최상 | wand, help, version | 진입/확인용 |
| 중간 | schem list/info | 조회성 |
| 높음 | set, replace | 대량 편집(비동기 큐 사용) |
| 높음 | undo, redo | 진행 표시/회귀 안전성 |

---

## 병렬 처리/스레드 주의
- `copy/paste/set/undo` 등은 서버 메인 스레드에서 큐잉 후 비동기 처리되므로, 외부 모드에서 호출 시 스레드 안전성을 보장하는지 확인하십시오.
- 일부 초기화(`HistoryService`, `SchematicManager`)는 모드 init 단계에서 호출됩니다. 신규 기능 추가 시 `ModCommandRegister` 등록 시점에 필요한 초기화를 명시적으로 호출해야 합니다.

---

## 다음 단계
- 새로운 명령을 추가할 때는 해당 카테고리 클래스에 `register`를 구현하고, 공통 검증/메시지는 `CommandUtils`를 통해 재사용하십시오.
- 공통 로직이 중복될 경우 별도 util 클래스로 분리한 후 카테고리에서 호출하는 패턴을 유지하십시오.
