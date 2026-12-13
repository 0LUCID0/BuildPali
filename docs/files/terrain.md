# 파일 지도: terrain

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## terrain

- `README.md` — 빌드빨리 (BuildPali) Terrain Module (`:terrain`)

## terrain/logic

- `build.gradle.kts` — terrain/logic - 지형 생성 로직 (Java 8)

## terrain/logic/src/main/java/dev/buildpali/terrain/logic

Registers the editing services provided by this module.

- `BuildPaliTerrainExtension.java` — BuildPali Terrain 확장 모듈.

## terrain/logic/src/main/java/dev/buildpali/terrain/logic/analysis

Reads existing terrain and describes it in generator terms, so brushes and generators can reproduce its look.

- `InverseNoiseEstimator.java` — Guesses the noise settings behind an existing terrain surface so the same kind of terrain can be generated again.

## terrain/logic/src/main/java/dev/buildpali/terrain/logic/brush

Applies editing tools over a region around a target.

- `ErodeBrush.java` — Erode 브러시 - 지형을 침식시킨다.
- `LowerBrush.java` — Lower 브러시 - 지형을 낮춘다.
- `RaiseBrush.java` — Raise 브러시 - 지형을 높인다.
- `SmoothBrush.java` — Smooth 브러시 - 지형을 부드럽게 만든다.
- `TerrainBrushAdapter.java` — Core SPI Brush 인터페이스를 구현하는 Terrain 브러시 래퍼.

## terrain/logic/src/main/resources/META-INF/services

- `dev.buildpali.api.spi.BuildPaliExtension` — Java ServiceLoader registration: names the implementation a logic module offers for the interface in the file name.

## terrain/logic/src/test/java/dev/buildpali/terrain/logic/brush

- `TerrainBrushesTest.java` — What each terrain brush does to a height map: direction of change, footprint, and the edge cases they skip.
- `TerrainGenerationNoiseTest.java` — Unit tests for procedural terrain noise generators and terrain profile estimation (TER-02).

## terrain/mod-fabric-1_21_1

- `build.gradle.kts` — terrain 전체 빌드 파일 - 3dio 기반 (Loom 1.8+)

## terrain/mod-fabric-1_21_1/src/client/java/dev/buildpali/terrain/platform/fabric/v1_21_1/client

Connects client-side editing services to the game.

- `BuildPaliTerrainModClient.java` — BuildPali Terrain 클라이언트 초기화.

## terrain/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric

Starts the development game client with the module classpath.

- `LauncherWrapper.java` — Dev-run main class that unpacks Gradle's pathing-jar classpath so Fabric's Knot loader sees every entry, then starts Knot.

## terrain/mod-fabric-1_21_1/src/main/java/dev/buildpali/terrain/platform/fabric/v1_21_1

Initializes the module and connects it to the game.

- `BuildPaliTerrainFabricMod.java` — BuildPali Terrain 모드 - Fabric 1.21.1 구현.
- `TerrainCommands.java` — Registers /bp generate terrain, the terrain module's local terrain generation from noise around a point; the category is core's (COMMAND_STRUCTURE_DESIGN 2.7), so its permission node is buildpali.generate.

## terrain/mod-fabric-1_21_1/src/main/resources

- `fabric.mod.json` — Fabric metadata of the module: id, version, entry points, mixin configs and dependencies.

## terrain/mod-fabric-1_21_1/src/main/resources/assets/buildpali-terrain

- `icon.png` — The mod icon the Fabric mod list shows for the module whose asset namespace holds it.

## terrain/mod-fabric-1_21_1/src/main/resources/assets/buildpali-terrain/lang

- `en_us.json` — English UI and chat strings of the module whose asset namespace holds it (the key source every other language follows).
- `ko_kr.json` — Korean UI and chat strings of the module whose asset namespace holds it.

## terrain/mod-fabric-1_21_1/src/test/java/dev/buildpali/terrain/platform/fabric/v1_21_1

- `TerrainCommandsTest.java` — Pins that the terrain module adds /bp generate terrain (with its optional seed and at=) behind the generate gate.

## terrain/mod-forge-1_21_1

- `build.gradle.kts` — Skeleton build of the terrain Forge 1.21.1 port; not a supported target yet.
