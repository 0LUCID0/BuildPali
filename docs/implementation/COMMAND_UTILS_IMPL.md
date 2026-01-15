# CommandUtils 활용 가이드

> 최종 업데이트: 2025-12-27

`CommandUtils`는 선택/좌표/위치/메시지 처리를 공통화해, `/bp` 카테고리 명령 등록 시 중복 코드를 줄이는 유틸리티 모음입니다. 카테고리 클래스(예: `EditCommands`, `SelCommands`)에서 재사용하도록 설계되었습니다.

---

## 목차
- [배경/문제](#배경문제)
- [핵심 컴포넌트(CommandUtils)](#핵심-컴포넌트commandutils)
- [RegionArgumentType (영역 선택자)](#regionargumenttype-영역-선택자)
- [PositionArgumentType (위치 선택자)](#positionargumenttype-위치-선택자)
- [CuboidRegion 요약](#cuboidregion-요약)

---

## 배경/문제
명령마다 반복되는 패턴:
- 선택 기반(pos1/pos2) 영역 처리
- 좌표 기반(x1 y1 z1 x2 y2 z2) 영역 처리
- 셀렉터(@here/@look/@chunk 등) 기반 위치/영역 처리

이 로직을 유틸로 추출해 재사용성/가독성을 높입니다.

---

## 핵심 컴포넌트(CommandUtils)

### RegionCommandAction
영역을 인자로 받는 함수형 인터페이스:
```java
@FunctionalInterface
public interface RegionCommandAction {
    int run(CommandContext<ServerCommandSource> context, Region region);
}
```

### Before/After 예시
#### Before: 명령마다 영역/좌표 처리 중복
```java
.then(literal("set")
    .then(argument("pattern", PatternArgumentType.pattern())
        .executes(ctx -> { /* selection 검사 + 로직 반복 */ })
        .then(argument("x1", integer())
            .then(argument("y1", integer())
                .then(argument("z1", integer())
                    .then(argument("x2", integer())
                        .then(argument("y2", integer())
                            .then(argument("z2", integer())
                                .executes(ctx -> { /* 좌표 처리 반복 */ })
))))
```

#### After: CommandUtils 사용
```java
RegionCommandAction setAction = (ctx, region) -> executeSet(ctx, region);

.then(literal("set")
    .then(argument("pattern", PatternArgumentType.pattern())
        .executes(CommandUtils.withRegion(setAction))              // 선택 기반
        .then(CommandUtils.appendRegionArgs(argument("x1", integer()), setAction)) // 좌표 기반
    )
)
```

### 주요 메서드
#### 영역 기반 명령
| 메서드 | 설명 |
|--------|------|
| `withRegion(action)` | 선택(pos1/pos2) 기반 영역을 받아 실행 |
| `withRegionArgs(action)` | 좌표 인자(x1 y1 z1 x2 y2 z2) 기반 영역 실행 |
| `appendRegionArgs(builder, action)` | 빌더 뒤에 좌표 인자 + 실행기를 추가 |
| `getRegionFromSelection(ctx)` | 선택을 Region으로 변환 |
| `getRegionFromArguments(ctx)` | 좌표 인자를 Region으로 변환 |

#### 위치 기반 명령
| 메서드 | 설명 |
|--------|------|
| `withPosition(action)` | 선택/셀렉터 기반 위치를 받아 실행 |
| `withPositionArgs(action)` | 좌표 인자(x y z) 기반 위치 실행 |
| `appendPositionArgs(builder, action)` | 빌더 뒤에 좌표 인자 + 실행기 추가 |
| `getPlayerPosition(ctx)` | 플레이어 위치 |
| `getPositionFromArguments(ctx)` | 좌표 인자를 BlockPos3i로 변환 |

#### 메시지/플레이어 헬퍼
| 메서드 | 설명 |
|--------|------|
| `sendFeedback(ctx, key, args...)` | 번역 메시지(피드백) |
| `sendError(ctx, key, args...)` | 번역 메시지(에러) |
| `getPlayer(ctx)` | 플레이어 엔티티 조회 |
| `getPlayerId(ctx)` | 플레이어 UUID 문자열 |

### 자주 쓰이는 명령군
- `edit set/replace/walls/outline/stack/count`
- `clip copy/cut/paste`
- `gen sphere/cyl/pyramid/...`
- 기타 영역·위치 기반 명령 전반

---

## RegionArgumentType (영역 선택자)

`RegionArgumentType`은 `@selector[...]` 구문을 파싱해 `Region`을 반환합니다.

### 지원 선택자
| 선택자 | 별칭 | 설명 | 인자 |
|--------|------|------|------|
| `@selection` | `@sel`, `@s` | 현재 플레이어 선택(pos1/pos2) | 없음 |
| `@here` | `@me`, `@h` | 플레이어 중심 구/기둥 | `r=반경`(기본 5), `h=높이` |
| `@chunk` | `@c` | 현재 청크 전체 | 없음 |
| `@look` | `@l` | 바라보는 블록/공간 | `dist=거리`(기본 50), `r=반경` |
| 좌표 | - | `x1,y1,z1,x2,y2,z2` | 좌표 직접 입력 |

### 사용 예시
```bash
/bp edit set stone @selection
/bp edit set stone @here[r=10]
/bp edit set stone @chunk
/bp edit set stone @look[dist=100,r=3]
/bp edit set stone 0,64,0,100,128,100
```

### 코드 예시
```java
.then(argument("region", RegionArgumentType.region())
    .executes(ctx -> {
        Region region = RegionArgumentType.getRegion(ctx, "region");
        return action.run(ctx, region);
    })
)
```

### 콘솔/커맨드블록에서 플레이어 지정
`@selector:playername` 형식으로 실행 주체를 고정할 수 있습니다.
```bash
/bp edit set stone @here:Steve[r=10]
/bp edit set stone @selection:Alex
/bp gen sphere stone 10 @look:Builder
```

---

## PositionArgumentType (위치 선택자)

`PositionArgumentType`은 `@selector[...]` 구문을 파싱해 `BlockPos3i`를 반환합니다.

### 지원 선택자
| 선택자 | 별칭 | 설명 |
|--------|------|------|
| `@me` | `@feet`, `@here` | 발 위치 |
| `@eye` | `@head` | 눈 위치 |
| `@look[dist=50]` | `@l` | 바라보는 지점 |
| `@pos1` | `@p1`, `@1` | 선택 pos1 |
| `@pos2` | `@p2`, `@2` | 선택 pos2 |
| `@center` | `@mid`, `@c` | 선택 중심 |
| 좌표 | - | `x,y,z` 또는 `x y z` |

`@look` 인자: `dist`, `x/y/z` 오프셋.

### 사용 예시
```bash
/bp gen sphere stone 10 @me
/bp gen cyl stone 5 20 @eye
/bp gen sphere stone 10 @look[dist=100]
/bp gen sphere stone 10 @pos1
/bp gen sphere stone 10 @center
/bp gen sphere stone 10 100,64,200
```

### 코드 예시
```java
.then(argument("position", PositionArgumentType.position())
    .executes(ctx -> {
        BlockPos3i pos = PositionArgumentType.getPosition(ctx, "position");
        return action.run(ctx, pos);
    })
)
```

콘솔/커맨드블록에서도 `@me:Steve`, `@look:Builder` 형태로 플레이어를 지정할 수 있습니다.

---

## CuboidRegion 요약
```java
Region region = new CuboidRegion(pos1, pos2);
region.getWidth();    // X 길이
region.getHeight();   // Y 길이
region.getLength();   // Z 길이
region.getVolume();   // 블록 수
region.contains(pos); // 포함 여부
region.positions();   // 모든 위치 반복자
region.expand(5);     // 전체 방향 5블록 확장
region.contract(3);   // 전체 방향 3블록 축소
region.shift(10, 0, -5); // 이동
```

---

이 문서는 `/bp` 카테고리 명령 구현 시 중복 로직을 최소화하고, 셀렉터/좌표/메시지를 일관되게 처리하기 위한 참고용입니다. 자세한 셀렉터 문법은 `COMMAND_GUIDE.md`를 함께 확인하세요.
