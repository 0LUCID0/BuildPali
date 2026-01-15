# `/bp edit set` 패턴 지원 구현 가이드

> 최종 업데이트: 2025-12-25

`/bp edit set` 명령에 WorldEdit 스타일 패턴(랜덤/리스트)을 적용하는 과정과 변경 사항을 정리합니다.

---

## 주요 변경점

### 1) 명령 파라미터 자동완성 개선
**위치**: `BuildPaliCoreFabricMod.java`

- `BlockSuggestionProvider` → `PatternSuggestionProvider`로 교체  
- Tab 자동완성에서 블록 단일 입력이 아닌 패턴 문자열 제안

**변경 전**
```java
.then(argument("block", StringArgumentType.greedyString())
    .suggests(BlockSuggestionProvider::suggestBlocks)
    .executes(this::setSelection)
)
```

**변경 후**
```java
.then(argument("block", StringArgumentType.greedyString())
    .suggests(PatternSuggestionProvider::suggestPattern)
    .executes(this::setSelection)
)
```

### 2) setSelection 메서드 로직 리팩터링

#### 패턴 파싱 추가
```java
// Parse pattern
dev.buildpali.api.edit.pattern.Pattern pattern;
try {
    pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
        patternString,
        blockName -> {
            try {
                Identifier id = BlockArgumentParser.parse(blockName);
                return new SimpleBlock(id);
            } catch (Exception e) {
                throw new IllegalArgumentException("Unknown block: " + blockName);
            }
        }
    );
} catch (IllegalArgumentException e) {
    source.sendError(Text.literal("§cInvalid pattern: " + e.getMessage()));
    return 0;
}
```

#### 블록 배치 로직 개선
패턴 기반으로 큐잉하도록 변경.

**변경 전**
```java
Block targetBlock = new SimpleBlock(blockIdentifier);
for (int x = min.getX(); x <= max.getX(); x++) {
    for (int y = min.getY(); y <= max.getY(); y++) {
        for (int z = min.getZ(); z <= max.getZ(); z++) {
            BlockPos3i pos = new BlockPos3i(x, y, z);
            session.setBlock(pos, targetBlock);
        }
    }
}
```

**변경 후**
```java
// Queue all blocks with pattern
for (int x = min.getX(); x <= max.getX(); x++) {
    for (int y = min.getY(); y <= max.getY(); y++) {
        for (int z = min.getZ(); z <= max.getZ(); z++) {
            BlockPos3i pos = new BlockPos3i(x, y, z);
            session.setBlockWithPattern(pos, pattern);
        }
    }
}
```

### 3) 피드백 메시지 개선
사용자에게 진행 상태와 결과를 더 명확히 표시.

```java
// 시작 메시지
source.sendFeedback(
    () -> Text.literal("Setting " + totalBlocks + " blocks with pattern: " + patternString + "..."),
    false
);

// 완료 메시지
source.sendFeedback(
    () -> Text.literal(String.format("§aFilled %d blocks with pattern in %.2fs",
        result.getSuccessCount(), elapsedSeconds)),
    false
);
```

---

## 사용 예시

### 기본 패턴
```mcfunction
/bp pos1
/bp pos2
/bp edit set stone
```

### 복합 패턴
```mcfunction
/bp edit set stone,dirt,grass_block
/bp edit set 50%stone,30%dirt,20%grass_block
```

### 자동완성 예시
```
/bp edit set sto<TAB>           # "stone" 자동완성
/bp edit set stone,di<TAB>      # "stone,dirt" 자동완성
/bp edit set 50%sto<TAB>        # "50%stone" 자동완성
/bp edit set stone,<TAB>        # "50%", "30%", "20%", "10%" 제안
```

### 시나리오
```mcfunction
# 랜덤 지형
/bp pos1
/bp pos2 ~50 ~10 ~50
/bp edit set 60%grass_block,30%dirt,10%coarse_dirt

# 유리 패턴 벽
/bp pos1
/bp pos2 ~20 ~10 ~1
/bp edit set 50%glass,25%white_stained_glass,25%light_gray_stained_glass

# 광맥 채우기
/bp pos1
/bp pos2 ~30 ~5 ~30
/bp edit set 70%stone,15%iron_ore,10%coal_ore,5%gold_ore
```

---

## 패턴 문법 요약

1. **단일 블록**  
   - 형식: `블록이름`  
   - 예시: `stone`, `glass`, `oak_planks`

2. **쉼표 구분 리스트**  
   - 형식: `블록1,블록2,블록3`  
   - 예시: `stone,dirt,grass_block`
   - 각 블록은 동일 확률

3. **가중치 패턴**  
   - 형식: `가중치%블록1,가중치%블록2`  
   - 예시: `50%stone,30%dirt,20%grass_block`
   - 가중치 합이 100%가 아니어도 비율로 환산

4. **혼합 형식**  
   - 형식: `가중치%블록1,블록2,가중치%블록3`  
   - 예시: `50%stone,dirt,30%grass_block`
   - 가중치 없는 블록은 1.0으로 처리

---

## 성능/안정성 포인트
- **메모리 사용**: 패턴 객체 한 번만 생성 후 재사용하여 할당 최소화
- **비동기 처리**: AsyncEditSession으로 메인 스레드 블로킹 최소화
- **진행 표시**: 비동기 로그/프로그레스바로 피드백 제공
- **속도 제어**: `/bp sys fast` 또는 config의 tick 예산 기반 처리와 연계

### 에러 처리
1. **알 수 없는 블록 이름**
```
§cInvalid pattern: Unknown block: invalidblock
```
2. **잘못된 가중치 포맷**
```
§cInvalid pattern: Invalid weight format
```
3. **선택 영역 미지정**
```
Please select an area first using /bp sel pos1 and /bp sel pos2
```

---

## 레거시 명령 호환성
기존 `/bp set` 사용자는 그대로 동작하지만, 새 구조에서는 `/bp edit set`로 안내하는 것을 권장합니다.

---

## 참고 파일
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern/PatternParser.java`
- `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/PatternSuggestionProvider.java`
- `core/logic/src/main/java/dev/buildpali/core/logic/edit/operation/AsyncEditSession.java`
