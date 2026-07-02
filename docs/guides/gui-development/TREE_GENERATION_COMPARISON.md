# Tree Generation — 커스텀 vs 바닐라 알고리즘

`/bp gen tree` 는 현재 **커스텀 결정적 알고리즘**(`WorldEditCommands.placeTree`)을 사용한다.
Mojang이 2019년부터 공식 매핑(Mojmap)을 공개하면서 vanilla 나무 생성 코드도 완전히 열람 가능하므로,
두 방식의 실제 차이와 트레이드오프를 아래에 정리한다.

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
- 클라이언트 프리뷰: `gui/mod-fabric-1_21_1/src/client/java/dev/buildpali/gui/platform/fabric/v1_21_1/client/GhostBlockRenderer.java` (`buildTreeSilhouette`)
- 명령 등록: `core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/GenCommands.java:123-139`

