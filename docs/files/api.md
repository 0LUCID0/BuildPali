# 파일 지도: api

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## api

- `LICENSE` — The MIT license of the api module, so addons can build on it under any license.
- `README.md` — 빌드빨리 (BuildPali) API Module (`:api`)
- `build.gradle.kts` — Builds the public API jar (Java 8, no Minecraft or loader types) that every BuildPali module and extension compiles against.

## api/src/main/java/dev/buildpali/api

Defines the platform-neutral editing contracts shared by BuildPali modules.


## api/src/main/java/dev/buildpali/api/annotations

Marks public extension contracts and internal interfaces.

- `Internal.java` — Internal API annotation.
- `SPI.java` — Service Provider Interface annotation.

## api/src/main/java/dev/buildpali/api/capabilities

Exposes the edit operations a backend supports.

- `CapabilityProvider.java` — SPI interface for querying editing capabilities of a given world.
- `EditCapabilities.java` — Describes what kind of edit operations are supported for a given world.

## api/src/main/java/dev/buildpali/api/clipboard

Stores copied blocks and their placement bounds.

- `Clipboard.java` — Represents a clipboard that stores blocks and entities.
- `ClipboardBlockEntry.java` — Represents a block entry in a clipboard.
- `ClipboardBounds.java` — Represents the bounds of a clipboard.
- `ClipboardData.java` — Represents clipboard data with metadata and the clipboard itself.
- `ClipboardFormats.java` — The blueprint file formats this game knows, by file extension.
- `ClipboardIO.java` — Service for reading and writing clipboard data.
- `ClipboardMetadata.java` — Who made a clipboard, when, its block count and free-form properties, kept with the blocks when saved or shared.
- `ClipboardStore.java` — Service for storing and retrieving clipboards.
- `MutableClipboard.java` — Mutable clipboard used by I/O implementations when loading schematics.

## api/src/main/java/dev/buildpali/api/clipboard/impl

Provides in-memory clipboard storage.

- `SimpleClipboard.java` — Clipboard 인터페이스의 표준 불변 구현체.
- `SimpleClipboardBounds.java` — ClipboardBounds 인터페이스의 표준 불변 구현체.

## api/src/main/java/dev/buildpali/api/clipboard/schematic

Transforms block metadata during schematic operations.

- `BlockEntityTransformer.java` — Rotates block-entity data with its blocks so a turned clipboard keeps chests, signs and banners pointing the right way.

## api/src/main/java/dev/buildpali/api/command/alias

Resolves command aliases and their arguments.

- `CommandAliasDefinition.java` — Represents a single user-defined or built-in alias.
- `CommandAliasService.java` — Service responsible for: - Expanding user-defined aliases in a raw command line.
- `CommandAliasStore.java` — SPI for loading/saving alias definitions.

## api/src/main/java/dev/buildpali/api/command/model

Describes commands, their arguments and execution context.

- `ArgumentSpec.java` — Specification for a command argument.
- `CommandContext.java` — Context for command execution.
- `CommandMeta.java` — Metadata for a command.
- `CommandRegistry.java` — Registry for command specifications.
- `CommandSpec.java` — Specification for a command.
- `SuggestionProvider.java` — Provider for command argument suggestions.

## api/src/main/java/dev/buildpali/api/command/spi

Exposes the command handler extension contract.

- `CommandHandler.java` — Handler for executing commands.

## api/src/main/java/dev/buildpali/api/command/syntax

Defines typed arguments and options for editor commands.

- `ArgType.java` — Enum representing command argument types.
- `BlockBoxArgument.java` — Encodes and reads inclusive block coordinates used by editor commands and offline previews.
- `ClosestName.java` — Decides which known name a mistyped one was most likely meant to be, for the hint in a refusal.
- `CommandValidation.java` — Pre-execution validation contract for /bp command lines and multi-step plans with $var/$calc substitution.
- `QuotedLiteral.java` — Decides where the quoted text of a function such as regex('...') or nbt(chest,'...') ends, so that every reader of a line skips what is in it.
- `ValueTemplate.java` — The template layer: puts named values into a text and repeats a text over a range, without ever calculating itself.

## api/src/main/java/dev/buildpali/api/concurrency

Schedules edit work and propagates cancellation.

- `AsyncEditExecutor.java` — API-level contract for cancelling asynchronous edit operations.
- `CancellationToken.java` — Token for cancelling an ongoing operation.
- `Scheduler.java` — Scheduler for running tasks asynchronously or on the main thread.

## api/src/main/java/dev/buildpali/api/edit/brush

Applies editing tools over a region around a target.

- `Brush.java` — Represents a high-level brush tool that performs an editing action based on the given BrushContext.
- `BrushContext.java` — Provides all contextual information required for executing a Brush.
- `BrushRegistry.java` — Registry for managing all Brush implementations available to the system.

## api/src/main/java/dev/buildpali/api/edit/mask

Decides which positions an edit may affect.

- `Mask.java` — Represents a boolean condition used to determine whether a block position is eligible for editing.
- `MaskContext.java` — Provides contextual information required for evaluating a Mask.
- `MaskRegistry.java` — Registry for managing all Mask implementations.

## api/src/main/java/dev/buildpali/api/edit/operation

Batches block changes and coordinates edit execution.

- `BatchConfig.java` — Configuration for batch processing behavior.
- `BatchOperation.java` — Represents a batch of block changes that can be processed together for better performance in async world editing.
- `BatchQueue.java` — Queue system for managing batch operations in async world editing.
- `Operation.java` — Represents a multistep world-editing operation.
- `OperationContext.java` — Provides contextual information required for executing an Operation.
- `OperationExecutor.java` — Executes an Operation asynchronously or synchronously depending on platform capabilities.
- `OperationProgressListener.java` — Listener for receiving progress updates from an executing Operation.

## api/src/main/java/dev/buildpali/api/edit/pattern

Selects which block an edit places at a position.

- `Pattern.java` — Represents a block-producing function used during world editing.
- `PatternContext.java` — Provides contextual information required for evaluating a Pattern.
- `PatternRegistry.java` — Registry for managing all Pattern implementations.

## api/src/main/java/dev/buildpali/api/history

Tracks changes for undo, redo and branching.

- `BranchHistoryService.java` — Extension of HistoryService with branching undo-tree support.
- `ChangeSet.java` — Represents a single atomic edit consisting of: - Block changes (before → after) - Entity changes (spawn/remove/modify) A ChangeSet is immutable, created typically by EditSession.
- `EditEvents.java` — Announces when an edit starts and how it ends, by edit ID, so a caller such as the AI runner can tell its edit is done.
- `EditIds.java` — Hands out the edit ID a change set keeps from the start of its job, so results and undo can name one edit.
- `EditSession.java` — Represents a mutable editing context tied to a specific world.
- `HistoryService.java` — HistoryService defines the undo/redo storage and application mechanism.

## api/src/main/java/dev/buildpali/api/identity

Represents players and delivers player-specific messages.

- `Player.java` — Represents a player in the game.
- `PlayerMessenger.java` — Service for sending messages to players.

## api/src/main/java/dev/buildpali/api/io

Provides access to block data and lighting for edits.

- `LightingAccess.java` — Provides platform-level access to lighting manipulation.
- `WorldAccess.java` — Interface for accessing and modifying blocks in the world.

## api/src/main/java/dev/buildpali/api/materials

Maps historical material identifiers to current block states.

- `LegacyMappingStore.java` — SPI for loading legacy id:meta -> canonical mappings.
- `MappingException.java` — Thrown by a material mapper when a legacy block value cannot be mapped and its policy is to fail rather than return null.
- `MaterialCategory.java` — Represents a logical material category.
- `MaterialMapper.java` — Maps platform-specific material representations (for example id:meta from legacy Minecraft versions) to canonical material IDs (e.g.
- `MaterialMapping.java` — Represents a resolved mapping between a logical MaterialCategory (e.g., WOOL.RED) and one or more actual Minecraft block IDs (e.g., ["minecraft: red_wool", "minecraft: red_carpet"]).
- `MaterialMappingStore.java` — Service provider interface for loading and optionally persisting MaterialMappings.
- `UnknownMappingPolicy.java` — Policy to apply when a legacy mapping cannot be resolved.

## api/src/main/java/dev/buildpali/api/math

Supplies vector and transformation calculations for editing.

- `MathUtil.java` — Math utility methods for Java 8 compatibility in logic modules.
- `Transform3f.java` — Represents a 3D transformation (translation, rotation, scale).

## api/src/main/java/dev/buildpali/api/maze

Builds maze layouts and translates them into block placements.

- `MazeConfig.java` — Immutable high-level configuration for maze generation.
- `MazeGenerator.java` — Service Provider Interface for generating maze layouts.
- `MazeLayout.java` — Represents an abstract 2D maze grid layout.
- `MazeMaterialPalette.java` — Immutable value object defining the block palette used when materializing a maze layout into the world.
- `MazePlacementConfig.java` — Immutable value object describing how a generated MazeLayout should be placed into the world.

## api/src/main/java/dev/buildpali/api/msg

Resolves localizable messages and input errors.

- `InputException.java` — Something the player typed was refused (a mask, a pattern, an expression, a size).
- `MessageCatalog.java` — Service Provider Interface for message template lookup.

## api/src/main/java/dev/buildpali/api/msg/message

Identifies translated messages and groups them into bundles.

- `MessageBundle.java` — SPI representing a logical bundle of messages.
- `MessageKey.java` — Represents a message key for internationalization.

## api/src/main/java/dev/buildpali/api/nbt

Handles compatible access to block metadata.

- `NbtCompat.java` — 공용 NBT 유틸리티: 간단한 NBT 값 읽기/쓰기 및 helper 메서드 이 클래스는 경량화된 내부 구현을 제공하며 프로젝트 전반에서 중복 제거용으로 사용됩니다.

## api/src/main/java/dev/buildpali/api/network

Exchanges editor messages across the platform boundary.

- `BridgeClientRegistry.java` — 플랫폼 독립적으로 웹소켓 브리지 연결 인스턴스를 보관하고, 연결 수립 전이라도 메시지 수신 핸들러를 등록할 수 있게 하는 범용 레지스트리.
- `BridgeConnection.java` — 외부 에디터 브리지와의 웹소켓 연결을 추상화하는 API 인터페이스.

## api/src/main/java/dev/buildpali/api/object

Represents voxel objects, metadata and spatial transformations.

- `HalfBlockPos.java` — A point on the half-block grid, in block-centre coordinates, so an object's pivot can sit on a block corner exactly.
- `ObjectOrigin.java` — Whether the game grew an object or somebody placed it.
- `ProceduralRecipe.java` — Represents a reverse-engineered procedural generation recipe.
- `RotationMode.java` — How an object built from blocks is turned by an angle that is not a quarter turn, which decides whether it stays lossless.
- `Transform3d.java` — The total placement of an object relative to its source blocks (mirror, scale, turn, offset), kept apart so edits never rewrite the source.
- `VoxelObject.java` — An object made of blocks: its source blocks, a pivot and one total transform, kept apart so turning or moving it is never lossy.
- `VoxelObjectMetadata.java` — What a VoxelObject is known by beside its blocks: layer, visibility, lock, creation time, and what a scan made of it.
- `VoxelObjectType.java` — Defines the semantic category of an objectified voxel assembly.

## api/src/main/java/dev/buildpali/api/object/classify

What an object classifier is given and what it answers: a box of blocks in, the objects found in it out.

- `ClassifiedObject.java` — One object a classifier found: its cells in the scene, what it is, and how sure the classifier is.
- `ObjectClassifier.java` — Divides a scanned box of blocks into objects: trees one by one, and what else stands there.
- `ObjectScan.java` — What a classifier found in a scene: its objects, largest first, and how many cells it set aside as ground.
- `ObjectScene.java` — A box of blocks to classify: for every cell the number of its block state, and for every state its block and tags.

## api/src/main/java/dev/buildpali/api/platform

Adapts platform permissions to editor callers.

- `PermissionUtil.java` — Permission checks for the extension modules, answered by the core (which installs its checker at start) and kept for a moment, since a command tree asks for the same node many times.

## api/src/main/java/dev/buildpali/api/preset

Stores named brush and command settings.

- `BrushPreset.java` — Value object representing a saved brush preset.
- `CommandPreset.java` — Value object representing a stored command preset.
- `PresetStore.java` — SPI for loading and saving presets (brush presets and command presets).

## api/src/main/java/dev/buildpali/api/region

Represents selection volumes and their set operations.

- `BlockSetRegion.java` — A region of exactly the given blocks, of any shape — what a fuzzy ("magic") selection picks: the blocks connected to the clicked one.
- `CompositeRegions.java` — Composite region implementations for boolean operations on regions.
- `CuboidRegion.java` — A cuboidal (box-shaped) region defined by two corner points.
- `CylinderRegion.java` — A cylindrical region aligned to the Y-axis, defined by a bottom-center position, radius, and height.
- `EllipsoidRegion.java` — An ellipsoidal region defined by a center point and three semi-axis radii (rx, ry, rz).
- `FittedRegion.java` — A selection's shape (sphere, cylinder, polygon, a set of blocks...) fitted into a new box: moved with it, and stretched or squeezed with it (a sphere's box made longer is an ellipsoid).
- `PolygonRegion.java` — A lasso selection: a polygon on the X/Z plane through the given block columns, extruded from minY to maxY.
- `Region.java` — Represents a discrete 3D region of blocks.
- `RegionCodec.java` — A selection's shape as one line of text, and back: what the server sends the editor so it can draw the shape at any size (as blocks, worked out on its side) where a list of the shape's blocks had to stop at 16384.
- `RegionSetOps.java` — How two selections combine (union, subtract, intersect): the one rule the server's selection and the editor's previews both use, so a preview is the selection made.
- `SphereRegion.java` — A spherical region defined by a center point and radius.

## api/src/main/java/dev/buildpali/api/shape

Describes and generates block geometry.

- `BlockSampling.java` — The one rule that turns a round shape into blocks: a block is solid when its centre lies inside the shape's field.
- `Sdf.java` — A signed distance field in block units, negative inside, which round shapes use to say where they are solid.
- `Shape.java` — Represents a 3D shape that can generate block positions.
- `ShapeRegistry.java` — Registry for shape generators.

## api/src/main/java/dev/buildpali/api/spi

Defines extension points for module services.

- `Brush.java` — 브러시 인터페이스.
- `BrushRegistry.java` — 브러시 레지스트리 인터페이스.
- `BuildPaliExtension.java` — BuildPali 확장 모듈 인터페이스.
- `ClipboardAccess.java` — 플레이어 클립보드 접근 인터페이스.
- `ConfigAccess.java` — 설정 접근 인터페이스.
- `CoreServices.java` — Core 모듈이 확장 모듈에 제공하는 서비스 인터페이스.
- `SelectionAccess.java` — 플레이어 선택 영역 접근 인터페이스.

## api/src/main/java/dev/buildpali/api/terrain/brush

Shared terrain brush contracts in :api.

- `TerrainBrush.java` — Terrain 브러시 인터페이스.

## api/src/main/java/dev/buildpali/api/terrain/gen

특정 건축 테마에 구애받지 않는 범용 절차적 지형(Procedural Landscape) 생성 엔진을 제공합니다.

- `GenerativeHeightmap.java` — 프랙탈 노이즈와 왜곡 연산을 결합한 연속 높이장(Continuous Heightfield) 계산기.
- `HeightfieldSpec.java` — 지형 높이장 생성에 필요한 수학적 파라미터 명세.
- `ProceduralTerrainGenerator.java` — 0지형(평지/공허)에서 테마에 구애받지 않는 절차적 랜드스케이프를 생성하는 코어 엔진.
- `SimpleStrataRule.java` — 선언적 수치 조건으로 복셀 블록을 결정하는 기본 StrataRule 구현체.
- `StrataRule.java` — 지형 표면 및 지하 층위(Strata)에 블록을 할당하기 위한 범용 조건 규칙 인터페이스.
- `SurfacePainter.java` — 지형 복셀의 물리적 위치 및 지질 조건에 따라 블록 ID를 결정하는 도색 엔진.

## api/src/main/java/dev/buildpali/api/terrain/noise

Samples noise fields for procedural terrain.

- `NoiseGenerator.java` — 노이즈 생성기 인터페이스.
- `PerlinNoise.java` — Perlin 노이즈 생성기.
- `SimplexNoise.java` — Simplex 노이즈 생성기.
- `VoronoiNoise.java` — Voronoi (Worley) 노이즈 생성기.

## api/src/main/java/dev/buildpali/api/type

The one type registry that command arguments, alias declarations, user functions, the GUI and AI tool schemas read.

- `BasicTypes.java` — The text and number types every other type builds on (string, word, number, integer, boolean), kept here so modules without core:logic read the same definitions.
- `TypeRegistry.java` — Holds the named types and reads type expressions (integer(1..64), integer(default=5), list(pattern)), so an alias declaration, a command argument and a tool schema name a type the same way.
- `ValueType.java` — One entry of the type registry: which words it takes, the value a word means, completions and its parent type.

## api/src/main/java/dev/buildpali/api/ui

Reports progress to the player.

- `ProgressDisplay.java` — Interface for displaying multiple job progress to a player.

## api/src/main/java/dev/buildpali/api/world

Reads and writes world blocks and their states.

- `Block.java` — Represents a block in the world with its type and properties.
- `BlockPlacement.java` — 복셀 세계에 배치될 블록의 정규화된 중간 표현 (IR: Intermediate Representation).
- `BlockPlacementBatch.java` — 일괄 배치할 BlockPlacement 컬렉션 및 변환 유틸리티.
- `BlockPos3i.java` — Represents a 3D block position with integer coordinates.
- `BlockRegistryQuery.java` — 실행 중인 마인크래프트 게임 환경 및 런타임 블록 레지스트리 질의 인터페이스.
- `EntityData.java` — Represents entity data including position, type, and NBT data.
- `TexturePaletteQuery.java` — 블록의 Oklab 색상 및 표면 질감(Texture Similarity, Gradient Ladder) 질의 인터페이스.
- `Vector3f.java` — Represents a 3D floating-point vector.
- `Vector3i.java` — Represents a 3D integer vector.
- `WorldView.java` — Immutable lightweight reference to a world.
- `WorldVoxelReader.java` — Read-only interface for querying voxels, blocks, and elevation in the world.

## api/src/main/java/dev/buildpali/api/world/biome

Exposes biome identities and biome lookup.

- `BiomeRef.java` — Immutable reference to a biome.
- `BiomeView.java` — SPI for biome access on a per-block basis.

## api/src/main/java/dev/buildpali/api/world/geom

Represents axis-aligned bounds in world space.

- `AABBf.java` — Simple axis-aligned bounding box using float precision.

## api/src/main/java/dev/buildpali/api/world/impl

Provides simple block values for offline callers.

- `SimpleBlock.java` — Block 인터페이스의 표준 불변 구현체.

## api/src/test/java/dev/buildpali/api/architecture

- `ArchitectureBoundaryTest.java` — Architecture boundary rules enforced at unitTest time: 1) :api must not import implementation modules or platform/MC classes.

## api/src/test/java/dev/buildpali/api/clipboard/schematic

- `BlockEntityTransformerTest.java` — Contract tests for BlockEntityTransformer.

## api/src/test/java/dev/buildpali/api/command/model

- `CommandModelContractTest.java` — Contract tests for :api command specification models and SPI default methods.

## api/src/test/java/dev/buildpali/api/io

- `WorldAccessFillBoxTest.java` — Checks the default WorldAccess#fillBox contract on empty, null, and inclusive boxes.

## api/src/test/java/dev/buildpali/api/nbt

- `NbtCompatTest.java` — Contract tests for NbtCompat.

## api/src/test/java/dev/buildpali/api/platform

- `PermissionUtilTest.java` — The extension modules' permission checks: refused without a core, and answered by the checker the core installed.

## api/src/test/java/dev/buildpali/api/terrain/gen

- `ProceduralTerrainGeneratorTest.java` — Pins deterministic heightmaps with sane slope, terraced/warped variants, surface painting rules, custom themes, and region output.
