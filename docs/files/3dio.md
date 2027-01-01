# 파일 지도: 3dio

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## 3dio

- `README.md` — 빌드빨리 (BuildPali) 3DIO Module (`:3dio`)

## 3dio/logic

- `build.gradle.kts` — 3dio/logic - 파일 I/O 로직 (Java 8)

## 3dio/logic/src/main/java/dev/buildpali/io/logic

Registers the editing services provided by this module.

- `BuildPali3dioExtension.java` — BuildPali 3D I/O 확장 모듈.

## 3dio/logic/src/main/java/dev/buildpali/io/logic/mesh

일반 3D 에셋(OBJ 메쉬 등)을 마인크래프트 양식(계단, 반블록, 음영 팔레트)으로 재해석하는 복셀라이저 엔진.

- `MeshVoxelizer.java` — 일반 3D 삼각 메쉬를 마인크래프트 양식(계단, 반블록, 음영 하이라이트)으로 변환하는 지능형 복셀라이저.
- `TriangleMesh.java` — 3차원 삼각 메쉬(Triangle Mesh) 데이터 모델.
- `VoxelizationConfig.java` — 3D 메쉬를 마인크래프트 양식으로 복셀화 및 재해석하기 위한 설정.

## 3dio/logic/src/main/java/dev/buildpali/io/logic/schematic

MCEdit's numeric-id .schematic mapped to today's blocks, read by the Fabric module's LegacySchematicIO.

- `LegacySchematicFormat.java` — MCEdit Legacy Schematic Format (.schematic) — read and write support.

## 3dio/logic/src/main/resources/META-INF/services

- `dev.buildpali.api.spi.BuildPaliExtension` — Java ServiceLoader registration: names the implementation a logic module offers for the interface in the file name.

## 3dio/logic/src/main/resources/legacy-mappings

- `index.txt` — Lists the legacy block-id mapping files the module ships, for the loader that reads them in order.
- `legacy_1_12.json` — Maps block ids of an old Minecraft version (in the file name) to 1.21.1 block states, for importing old schematics.

## 3dio/logic/src/test/java/dev/buildpali/io/logic/mesh

- `MeshVoxelizerTest.java` — Pins that voxelizing an OBJ pyramid yields blocks, stair blocks with facing on its slopes, and valid /bp edit set commands.

## 3dio/logic/src/test/java/dev/buildpali/io/logic/schematic

- `LegacySchematicFormatTest.java` — Pins the MCEdit numeric id/data to modern block mapping both ways, and a legacy .schematic save/load round trip.

## 3dio/mod-fabric-1_21_1

- `build.gradle.kts` — Builds the 3dio Fabric 1.21.1 mod (3D model import and export) on top of 3dio logic and the core mod.
- `gradle.properties` — Module-specific properties for 3dio/mod-fabric-1_21_1 NOTE: minecraft_version is inherited from root gradle.properties (SSOT)

## 3dio/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric

Starts the development game client with the module classpath.

- `LauncherWrapper.java` — Dev-run main class that unpacks Gradle's pathing-jar classpath so Fabric's Knot loader sees every entry, then starts Knot.

## 3dio/mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1

Initializes the module and connects it to the game.

- `BuildPali3dioFabricMod.java` — BuildPali 3D I/O 모드 - Fabric 1.21.1 구현.
- `SchematicCommands.java` — Schematic 관련 명령어 구현.

## 3dio/mod-fabric-1_21_1/src/main/java/dev/buildpali/io/platform/fabric/v1_21_1/format

Schematic file formats read and written with Minecraft's own NBT classes, registered as clipboard formats at mod start.

- `LegacySchematicIO.java` — .schematic, read only: newer files under that name are Sponge schematics, older ones MCEdit's numeric-id format, mapped to today's blocks by LegacySchematicFormat.
- `LitematicIO.java` — Litematica's .litematic, read only.
- `NbtBlocks.java` — Blocks between files and clipboards: canonical state strings, and block-entity data as SNBT.
- `SpongeSchemIO.java` — WorldEdit's Sponge Schematic .schem (spec v1 to v3 read, v3 written), the format WorldEdit, FAWE and Axiom exchange, through Minecraft's own NbtIo.

## 3dio/mod-fabric-1_21_1/src/main/resources

- `fabric.mod.json` — Fabric metadata of the module: id, version, entry points, mixin configs and dependencies.

## 3dio/mod-fabric-1_21_1/src/main/resources/assets/buildpali-3dio

- `icon.png` — The mod icon the Fabric mod list shows for the module whose asset namespace holds it.

## 3dio/mod-fabric-1_21_1/src/main/resources/assets/buildpali-3dio/lang

- `en_us.json` — English UI and chat strings of the module whose asset namespace holds it (the key source every other language follows).
- `ko_kr.json` — Korean UI and chat strings of the module whose asset namespace holds it.

## 3dio/mod-fabric-1_21_1/src/test/java/dev/buildpali/io/platform/fabric/v1_21_1/format

- `NbtBlocksTest.java` — Pins block-entity NBT round trips through clipboard blocks, null on bad SNBT, and sorted state strings for unknown ids.
- `SchematicEntitiesTest.java` — Pins where each schematic format counts its entities and its copy point from, and that they lose their old identity on the way in.
- `SpongeSchemIOTest.java` — Pins that block-entity data read from a schematic carries the file's data version, and none when it is current.

## 3dio/mod-forge-1_21_1

- `build.gradle.kts` — Skeleton build of the 3dio Forge 1.21.1 port; not a supported target yet.
- `gradle.properties` — Module-specific properties for 3dio/mod-forge-1_21_1 NOTE: minecraft_version is inherited from root gradle.properties (SSOT)
