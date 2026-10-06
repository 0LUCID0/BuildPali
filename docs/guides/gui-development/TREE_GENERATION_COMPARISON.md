# Tree Generation — 커스텀 vs 바닐라 알고리즘

## 현재 상태 (Phase D2)

`/bp gen tree` 는 이제 **vanilla Minecraft TreeFeature 알고리즘을 결정적 시드로 이식한
`TreeShapeGenerator`** 를 사용한다. 서버와 클라이언트 프리뷰가 같은 코드를 호출하므로
결과가 100% 일치한다.

## 핵심 통찰: 결정적 시드 = 자연스러움 + 예측 가능성

바닐라 트리가 예측 불가능한 유일한 이유는 `RandomSource` 를 `world.random` 으로부터
매번 새로 받기 때문이다. **알고리즘 자체는 결정적**이다.
그러므로 모든 `random.nextInt()` 호출에 <b>위치+타입 기반 결정적 시드</b>를 주입하면:

- 알고리즘은 바닐라 그대로 → 자연스러운 형태 (gnarly/bent/forked/tall)
- 시드는 결정적 → 프리뷰가 실제 결과와 수학적으로 일치

## 이식된 vanilla 알고리즘 구조

`TreeShapeGenerator` 는 vanilla 클래스 계층을 그대로 미러링:

| vanilla 클래스 | 이식 |
|---|---|
| `TrunkPlacer` (추상) | `TrunkPlacer` |
| `FoliagePlacer` (추상) | `FoliagePlacer` |
| `StraightTrunkPlacer` | `StraightTrunk` |
| `ForkingTrunkPlacer` (acacia) | `ForkingTrunk` |
| `GiantTrunkPlacer` | `GiantTrunk` |
| `DarkOakTrunkPlacer` | `DarkOakTrunk` |
| `CherryTrunkPlacer` | `CherryTrunk` |
| `BlobFoliagePlacer` (oak/birch) | `BlobFoliage` |
| `SpruceFoliagePlacer` | `SpruceFoliage` |
| `AcaciaFoliagePlacer` | `AcaciaFoliage` |
| `DarkOakFoliagePlacer` | `DarkOakFoliage` |
| `CherryFoliagePlacer` | `CherryFoliage` |
| `MegaJungleFoliagePlacer` | `JungleFoliage` |

각 클래스는 vanilla 와 **완전히 같은 알고리즘 구조**를 가진다. 예를 들어:
- `pickHeight` = `baseHeight + rng.nextInt(r1+1) + rng.nextInt(r2+1)` (vanilla `TrunkPlacer.getHeight`)
- `generateSquare` + `isPositionInvalid` (코너 50% 컷) — vanilla `FoliagePlacer` 그대로
- `SpruceFoliage` 의 `currentRadius` 웨이브 패턴 — vanilla `SpruceFoliagePlacer.generate` 그대로
- `AcaciaFoliage` 의 다이아몬드 아래층 + 사각형 위층 — vanilla 그대로
- `CherryTrunk` 의 수평→위 굽은 branch — vanilla `CherryTrunkPlacer` 그대로

## vanilla 파라미터 (그대로 사용)

vanilla `TreeConfiguredFeatures.java` 의 값을 그대로 이식:

| 타입 | TrunkPlacer | FoliagePlacer | 높이 범위 |
|---|---|---|---|
| OAK | `Straight(4,2,0)` | `Blob(2,0,3)` | 4-6 |
| BIRCH | `Straight(5,2,0)` | `Blob(2,0,3)` | 5-7 |
| SPRUCE | `Straight(5,2,1)` | `Spruce(2,1,trunk=1..2)` | 5-8 |
| JUNGLE (mega) | `Giant(10,2,19)` | `Jungle(2,-1,2, giant)` | 10-31 |
| ACACIA | `Forking(5,2,2)` | `Acacia(2,0)` × N branches | 5-9 |
| DARK_OAK | `DarkOak(6,2,1)` | `DarkOak(0,0, giant)` | 6-9 |
| CHERRY | `Cherry(7,1,0)` | `Cherry(4,-3,5,0.25,0.25)` × N branches | 7-8 |
| BAMBOO | `Straight(h,0,0)` where h=8+nextInt(7) | — | 8-14 |

## 결정적 시드 계산

```java
long baseSeed = TreeShapeGenerator.computeSeed(x, y, z, type);
// salt 와 mixing (재추첨 시 salt≠0)
long finalSeed = mixSeedWithSalt(baseSeed, salt);
Random rng = new Random(finalSeed);
```

LCG mixing + finalizer avalanche (Murmur3 스타일)로 인접 좌표간 상관관계를 최소화.

## Salt (재추첨) 시스템

**문제**: `(x, y, z, type)` 만으로 시드를 결정하면 <b>같은 위치에 다시 심어도 항상 같은 나무</b>
가 나온다 (바닐라는 매번 다른 나무). 이는 결정성의 대가.

**해결**: `salt` 를 추가 파라미터로 도입.

```java
TreeShapeGenerator.generate(type, x, y, z, salt);
// salt=0     → 위치+타입 기반 결정적 (기존 동작)
// salt≠0     → 같은 위치라도 salt 마다 다른 나무
// 같은 salt  → 항상 같은 결과 (재현 가능)
```

**UX 흐름**:
1. 사용자가 `/gen tree` GUI 에서 트리 심기 도구 활성화 → salt=0 (결정적 프리뷰)
2. "🎲 재추첨" 버튼 클릭 → `EditorState.rerollTreeSalt()` → salt 갱신 → 프리뷰 즉시 갱신
3. 마음에 드는 형태가 나오면 월드 좌클릭 → 클라가 `gen tree oak 100 64 200 <salt>` 전송
4. 서버가 같은 salt 로 `TreeShapeGenerator.generate()` 호출 → **프리뷰와 100% 일치**
5. "↺ 결정적 모드" 버튼으로 salt=0 복귀 가능

**클라·서버 계약**:
- 클라: `EditorState.treePlantSalt` (long)
- 명령: `/bp gen tree <type> <x> <y> <z> [salt]` — salt 는 마지막 선택 인자
- 서버: `TREE_PATTERN` 정규식에서 salt 파싱 → `TreeShapeGenerator.generate(t, x, y, z, salt)`

**시드 mixing 함수**:
```java
private static long mixSeedWithSalt(long base, long salt) {
    if (salt == 0L) return base;
    long h = base ^ (salt * 0x9E3779B97F4A7C15L); // golden ratio prime
    h ^= h >>> 33; h *= 0xff51afd7ed558ccdL;
    h ^= h >>> 33; h *= 0xc4ceb9fe1a85ec53L;
    h ^= h >>> 33;
    return h;
}
```

## 여전히 미지원 (vanilla 전용)

이 이식은 **모양(shape)만** 재현한다. vanilla 의 다음 요소는 여전히 없다:

- **Beehive/Vine decorators** — 벌집, 덩굴
- **AlterGroundDecorator** — spruce 아래 podzol
- **AttachedToLeavesDecorator** — cherry 꽃(pink flowers)
- **Root系** — mangrove 뿌리
- **바이옴 의존적 요소** — 눈, 습지 물웅덩이 등

이것들은 월드 상태에 의존하므로 결정적 이식이 불가능하거나 무의미하다.

## 관련 파일

- 공유 알고리즘: `core/logic/src/main/java/dev/buildpali/core/logic/generator/tree/TreeShapeGenerator.java`
- 서버 호출: `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/WorldEditCommands.java` (`placeTree`)
- 클라이언트 호출: `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GhostBlockRenderer.java` (`renderTreePreview`)
- 명령 등록: `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/GenCommands.java`
- 테스트: `core/logic/src/test/java/dev/buildpali/core/logic/generator/tree/TreeShapeGeneratorTest.java`


## 왜 커스텀인가

바닐라 트리 생성은 **본질적으로 랜덤**이라 클라이언트에서 **정확한 3D 프리뷰가 원리적으로 불가능**하다.
AXIOM 도 이 문제로 트리는 boundary box 만 표시한다.

우리는 **AXIOM 스타일의 정확한 실루엣 프리뷰**를 UX 우선순위로 두었기 때문에 **결정적 커스텀 알고리즘**을 채택했다.
대신 형태의 자연스러움은 희생된다.

## 상세 비교표

| 항목 | 커스텀 (`WorldEditCommands.placeTree`) | 바닐라 (`net.minecraft.world.gen.feature.TreeFeature`) |
|---|---|---|
| **결정성** | 완전 결정적 (bamboo 만 8-14 랜덤) | `RandomSource` 기반, 매번 다름 |
| **높이 범위** | 하드코딩 상수 | oak 4-6, birch 5-7, spruce 6-9, jungle 4-14, mega 13-27, dark_oak 6-8, acacia 5-7, cherry 7-13 |
| **줄기 배치 (`TrunkPlacer`)** | 세로 직선 (jungle/dark_oak: 2×2, acacia: 4방향 fork) | `StraightTrunkPlacer`, `ForkingTrunkPlacer`, `GiantTrunkPlacer`, `MegaJungleTrunkPlacer`, `DarkOakTrunkPlacer`, `CherryTrunkPlacer`(굽은 가지), `UpwardsBranchingTrunkPlacer`(mangrove 여러 분기), `BendingTrunkPlacer`(azalea), `FancyTrunkPlacer`(big_oak) |
| **잎사귀 배치 (`FoliagePlacer`)** | 원판/구/다이아몬드 근사 | `BlobFoliagePlacer`, `SpruceFoliagePlacer`, `PineFoliagePlacer`, `AcaciaFoliagePlacer`, `MegaPineFoliagePlacer`, `MegaJungleFoliagePlacer`, `DarkOakFoliagePlacer`, `CherryFoliagePlacer`(분홍 꽃), `RandomSpreadFoliagePlacer`(mangrove), `BushFoliagePlacer`(azalea), `FancyFoliagePlacer` |
| **뿌리 (`RootPlacer`)** | 없음 | mangrove 뿌리 자동 배치 |
| **장식 (`TreeDecorator`)** | 없음 | `BeehiveDecorator`(oak/birch 벌집), `TrunkVineDecorator`(jungle 덩굴), `LeaveVineDecorator`, `AlterGroundDecorator`(spruce 아래 podzol), `AttachedToLeavesDecorator`(cherry 꽃) |
| **리프 감쇠** | 모두 `persistent=true` | `distance` NBT 정확 계산 → 자연 감쇠 |
| **지원 종류** | 8종 (oak/birch/spruce/jungle/acacia/dark_oak/cherry/bamboo) | 20+ 종 (mangrove/azalea/big_oak/mega_spruce/mega_jungle/super_birch/pine/swamp_oak/fancy_oak 등) |
| **정확한 3D 프리뷰** | ✅ 블록 단위 100% 일치 | ❌ 원리적으로 불가능 |
| **WorldEdit Undo** | ✅ 세션 트랜잭션에 자연 통합 | ⚠ `Feature.place()` 후 배치된 좌표 추적 필요 |
| **자연스러움** | 대략적 실루엣 | 마인크래프트 정품 그대로 |

## 실제 바닐라 호출 방법 (참고)

Fabric 서버 사이드에서 vanilla 트리를 호출하는 최소 코드:

```java
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.TreeConfiguredFeatures;

public static void placeVanillaOak(ServerWorld world, BlockPos pos) {
    var registry = world.getRegistryManager()
            .get(RegistryKeys.CONFIGURED_FEATURE);
    ConfiguredFeature<?, ?> feature = registry.get(TreeConfiguredFeatures.OAK);
    if (feature != null) {
        feature.place(world, world.getChunkManager().getChunkGenerator(),
                world.getRandom(), pos);
    }
}
```

주요 `ConfiguredFeature` 키 (`TreeConfiguredFeatures`):
- `OAK`, `OAK_BEES_0002`, `FANCY_OAK` (big_oak)
- `BIRCH`, `SUPER_BIRCH_BEES_0002`
- `SPRUCE`, `PINE`, `MEGA_SPRUCE`, `MEGA_PINE`
- `JUNGLE_TREE`, `JUNGLE_TREE_NO_VINE`, `MEGA_JUNGLE_TREE`
- `ACACIA`, `DARK_OAK`
- `CHERRY`, `CHERRY_BEES_005`
- `MANGROVE`, `TALL_MANGROVE`
- `AZALEA_TREE`

## 향후 옵션: 하이브리드 모드

두 방식을 모두 제공하는 것이 이상적이다:

- `/bp gen tree oak` → **커스텀** (프리뷰 정확) — 현재 기본
- `/bp gen tree vanilla oak` → **바닐라** (자연스러움, 프리뷰 없음)
- `/bp gen tree` GUI 에 "vanilla 모드" 체크박스

바닐라 모드일 때 `renderTreePreview` 는 boundary box(AABB) 만 표시해서
"어디에 심을 것인가 (위치)"는 명확히 하되 "정확히 어떤 모양인가" 는 표시하지 않는다.

이 하이브리드는 아직 구현되지 않았다. 필요 시 별도 작업 항목으로 진행.

## 결론

- **UI 우선 (프리뷰 정확도)**: 커스텀 유지 → 현재 상태 ✅
- **결과물 우선 (마인크래프트 정품)**: vanilla `Feature.place()` 호출 필요
- **둘 다 제공**: 하이브리드 모드 구현

Mojang이 소스를 공개했으므로 vanilla 알고리즘을 그대로 이식(reimplement) 하는 것도 가능하지만,
- 코드 양이 크다 (`FoliagePlacer` 만 10+ 클래스, 각 100+ 줄)
- 랜덤 시드까지 정확히 재현해도 서버 상태(생물군계, 지형)에 의존하는 부분이 있어 완전 일치는 어려움
- 유지보수 부담이 크므로 **커스텀 유지 + 하이브리드 옵션**이 현실적

## 관련 파일

- 서버 (커스텀): `core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/WorldEditCommands.java:1372-1522`
- 클라이언트 프리뷰: `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/render/GhostBlockRenderer.java` (`buildTreeSilhouette`)
- 명령 등록: `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/GenCommands.java:123-139`

