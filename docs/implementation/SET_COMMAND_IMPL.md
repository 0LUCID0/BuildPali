# Set 명령어 구현

> 최종 업데이트: 2025-12-25

## 문제 분석 ✅

사용자가 정확하게 지적: **"json이랑 연결이 제대로 안되거나 불러온 명령어가 pos를 못인식해서 selection을 못찾는거아냐?"**

### 정확한 원인
1. `WorldEditCommands`에 `set` 명령어 **실행 로직이 없었음**
2. `SET_PATTERN`은 정의되어 있었지만 `execute()` 메서드에서 처리하지 않음
3. 선택 영역(selection) 정보를 전달받을 방법이 없었음

## 구현 내용

### 1. WorldEditCommands.java 수정

#### 선택 영역 필드 추가
```java
private BlockPos3i selectionPos1;
private BlockPos3i selectionPos2;
```

#### 선택 영역 설정 메서드
```java
/**
 * Sets the selection region (pos1 and pos2).
 */
public void setSelection(BlockPos3i pos1, BlockPos3i pos2) {
    this.selectionPos1 = pos1;
    this.selectionPos2 = pos2;
}

/**
 * Checks if a selection is available.
 */
public boolean hasSelection() {
    return selectionPos1 != null && selectionPos2 != null;
}
```

#### execute() 메서드에 set 명령어 처리 추가
```java
// Set command (requires selection)
Matcher setMatcher = SET_PATTERN.matcher(cmd);
if (setMatcher.matches()) {
    return executeSet(setMatcher.group(1));
}
```

#### executeSet() 메서드 구현
```java
/**
 * Executes the set command (fills selection with pattern).
 */
private CompletableFuture<CommandResult> executeSet(String blockPattern) {
    // Check if selection exists
    if (!hasSelection()) {
        return CompletableFuture.completedFuture(
            new CommandResult(false, "No selection! Use //pos1 and //pos2 or /bp pos1 and /bp pos2 to make a selection")
        );
    }

    // Parse pattern
    dev.buildpali.api.edit.pattern.Pattern pattern;
    try {
        pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
            blockPattern,
            blockProvider::getBlock
        );
    } catch (IllegalArgumentException e) {
        return CompletableFuture.completedFuture(
            new CommandResult(false, "Invalid pattern: " + e.getMessage())
        );
    }

    // Calculate min and max coordinates
    int minX = Math.min(selectionPos1.getX(), selectionPos2.getX());
    int minY = Math.min(selectionPos1.getY(), selectionPos2.getY());
    int minZ = Math.min(selectionPos1.getZ(), selectionPos2.getZ());
    int maxX = Math.max(selectionPos1.getX(), selectionPos2.getX());
    int maxY = Math.max(selectionPos1.getY(), selectionPos2.getY());
    int maxZ = Math.max(selectionPos1.getZ(), selectionPos2.getZ());

    // Calculate volume
    long volume = (long)(maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);

    // Fill the selection
    for (int x = minX; x <= maxX; x++) {
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockPos3i pos = BlockPos3i.of(x, y, z);
                session.setBlockWithPattern(pos, pattern);
            }
        }
    }

    return session.flush().thenApply(v ->
        new CommandResult(true, String.format(
            "Set %d blocks", volume
        ))
    );
}
```

## 다음 단계: 선택 영역 통합

현재 `set` 명령어는 구현되었지만, **선택 영역 정보를 전달받는 부분이 아직 없습니다**.

### 현재 상황
- `BuildPaliCoreFabricMod`에 선택 영역 관리 (`SelectionService`)
- `BuildPaliCommandRegistry`는 선택 영역 정보 접근 불가
- `WorldEditCommands`는 선택 영역을 받을 준비는 되어 있음

### 해결 방법 (다음 단계)

#### 옵션 1: SelectionService를 WorldEditCommands에 전달
```java
// BuildPaliCommandRegistry에서
SelectionService selectionService = getSelectionService(playerId);
BlockPos3i pos1 = selectionService.getPos1();
BlockPos3i pos2 = selectionService.getPos2();

WorldEditCommands commands = new WorldEditCommands(session, blockProvider);
commands.setPosition(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()));
commands.setSelection(pos1, pos2); // 추가!
```

#### 옵션 2: BuildPaliCoreFabricMod의 setSelection과 통합
기존 `/bp set` 명령어가 이미 구현되어 있으므로, 그것을 사용하거나 통합

## 사용 시나리오

### 선택 영역이 있을 때
```
/bp pos1
/bp pos2
/bp set 50%minecraft:oak_log,50%minecraft:acacia_log
→ ⏳ Starting shape generation...
→ §a✓ Set 1000 blocks completed in 2.5s
```

### 선택 영역이 없을 때
```
/bp set stone
→ ❌ No selection! Use /bp pos1 and /bp pos2 to make a selection
```

### 나무 도끼(Wand)로 선택
```
/bp wand
# 좌클릭: pos1 설정
# 우클릭: pos2 설정
/bp set diamond_block
→ ⏳ Setting 1000 blocks...
→ §a✓ Filled 1000 blocks with pattern in 1.2s
```

### 별칭으로 실행
```
/bp alias add oak_acacia "set 50%minecraft:oak_log,50%minecraft:acacia_log"
/bp pos1
/bp pos2
/bp oak_acacia
→ §7Executing alias: §eoak_acacia §7→ §f/bp set 50%...
→ ⏳ Starting shape generation...
→ §a✓ Set 1000 blocks completed in 2.5s
```

## 빌드 상태
빌드 진행 중... (테스트 제외)

## 다음 작업
1. **선택 영역 전달 구현** - `BuildPaliCommandRegistry`에서 선택 영역을 `WorldEditCommands`에 전달
2. **테스트** - 실제 게임에서 `/bp pos1`, `/bp pos2`, `/bp set` 테스트
3. **별칭 + set 테스트** - 별칭으로 set 명령어 실행 테스트

## 기술적 세부사항

### 선택 영역 계산
- `MIN/MAX` 계산으로 어떤 순서로 pos1/pos2를 설정해도 정상 작동
- 3차원 박스 영역을 순회하며 블록 배치
- Volume 계산으로 사용자에게 피드백

### 패턴 지원
- 단일 블록: `stone`, `oak_log`
- 네임스페이스: `minecraft:stone`, `minecraft:oak_log`
- 패턴 믹스: `50%oak_log,50%stone`

### 에러 처리
- 선택 영역 없음
- 잘못된 패턴
- 잘못된 블록 이름

모든 케이스에 친절한 에러 메시지 제공!

