# 파일 지도: core

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## core

- `README.md` — 빌드빨리 (BuildPali) Core Module (`:core`)

## core/logic

- `build.gradle.kts` — Root subprojects block already applies `java-library` and configures Java/toolchain.

## core/logic/src/main/java/dev/buildpali/core/logic

Implements editing, transformations and history using the shared API.


## core/logic/src/main/java/dev/buildpali/core/logic/analysis

Rules that say what blocks are: material, role and shape by id, and what a redstone circuit is made of.

- `BlockHierarchyClassifier.java` — Classifies blocks into architectural role, family, and subtype hierarchies.
- `MaterialClassifier.java` — What a block is made of and used for: its material, and its role, family and shape.
- `MaterialTypeRuleEngine.java` — Engine for classifying block identifiers into primary material types.

## core/logic/src/main/java/dev/buildpali/core/logic/analysis/redstone

Counts and describes the redstone parts among given blocks; running a circuit is the ai module's simulator.

- `RedstoneCircuitAnalyzer.java` — Counts redstone parts in a clipboard or block list and scores how compact the circuit is, with hints to shrink it.
- `RedstoneCircuitProfile.java` — Immutable result of a redstone scan: part counts by kind, size and density, a 0-100 compactness score, and hints.

## core/logic/src/main/java/dev/buildpali/core/logic/blockentity

The block-entity write policy: which block-entity data an actor (AI, player, operator) may write, decided in one place for every path that puts block-entity data into the world.

- `BlockEntityActor.java` — Who writes block-entity data, which decides how much of it the policy lets through.
- `BlockEntityPolicy.java` — The one place that decides which block-entity data an actor may write: a type and key allow list, then value checks for the dangers allowed keys can still carry (click commands in text, item components, spawner entiti...
- `BlockEntityWriteScope.java` — Marks the stretches in which block-entity writes change actor: a player's AI run (its edits are the AI's) and a history restore (undo puts back world data as it was), so the world-access layer can ask once per write.

## core/logic/src/main/java/dev/buildpali/core/logic/brush

Applies editing tools over a region around a target.

- `AbstractBrush.java` — Base brush with common size handling.
- `BlendBrush.java` — Blend brush (Axiom's): frays the seam between materials.
- `BrushManager.java` — Manages brush bindings and brush tool instances for players.
- `BrushTool.java` — Interface for brush tools that can be applied to the world.
- `BrushTransform.java` — FastAsyncWorldEdit's transforms (/transform for a brush, //gtransform for every edit): where a block an edit writes really goes.
- `CatenaryBrush.java` — FastAsyncWorldEdit's catenary brush: a rope hanging between two clicks.
- `ClipboardBrush.java` — Clipboard brush - pastes the player's clipboard at the target location.
- `CylinderBrush.java` — Cylinder brush - fills blocks in a cylindrical shape.
- `DeformBrush.java` — WorldEdit's deform brush: the DeformExpression moves each point of the sphere — in the sphere's unit cube, the centre 0 and the radius 1 — and the block there takes the block at the moved point.
- `DrawBrush.java` — Freehand draw (Axiom's): drag across the world and the pattern follows the cursor, in air only (it draws on things, never into them).
- `ErosionBrush.java` — Erosion brush - simulates terrain erosion by lowering terrain and removing loose blocks.
- `ExtinguishBrush.java` — Extinguish brush — removes fire blocks (minecraft:fire, minecraft:soul_fire) within the given radius.
- `FillBrush.java` — Fill brush — fills depressions/holes below the surface within the radius.
- `FlattenBrush.java` — Flatten brush — levels terrain to the clicked Y within a circular radius.
- `FluidBrush.java` — Fluid ball (Axiom's): a sphere of fluid.
- `ForestSpacing.java` — Resolves tree spacing (spacing= or spacing=auto) and weighted species picking for forest edits.
- `GradientBrush.java` — Gradient brush - creates smooth transitions between blocks based on distance.
- `GravityBrush.java` — Gravity brush - simulates gravity by moving floating blocks down
- `HeightmapBrush.java` — WorldEdit's heightmap brush: a grey image laid over the disc under the brush (its pixels spread evenly over the disc's columns) raises each column's ground by intensity blocks where the image is white, proportionally...
- `ImageBrush.java` — FastAsyncWorldEdit's image brush: a picture painted onto the ground.
- `LayerBrush.java` — Layer brush — paints the terrain surface with depth-based block layers.
- `LineBrush.java` — Line brush — draws a straight line between two application points.
- `MeltBrush.java` — Melt brush (Axiom's; WorldEdit's "melt" erosion preset): the sphere's exposed blocks wear away — any solid block with #ERODE_FACES or more faces open to air goes — and then any air left almost enclosed (#FILL_FACES so...
- `MorphBrush.java` — WorldEdit's morph brush, and its erode and fillgaps presets: erodeIterations passes in which every solid block of the sphere with at least erodeFaces faces open to air goes, then growIterations passes in which every a...
- `NoiseBrush.java` — Brush that raises and lowers the ground in a disc by a 2D noise field (NoiseKind: the same kinds and fields as edit noise).
- `PaintBrush.java` — Paint brush — recolours only the exposed surface inside the radius.
- `RaiseBrush.java` — Raise/Lower brush - raises or lowers terrain height in a circle around the click, through TerrainRaise (the same operation edit raise|lower runs).
- `RayTraceResult.java` — Result of a ray trace operation.
- `RayTraceUtils.java` — Server-side ray tracing utilities for brush operations.
- `RecursiveBrush.java` — FastAsyncWorldEdit's recursive brush: every block connected to the clicked one (through faces) that is the same block, within the brush's radius, becomes the pattern — a whole wall, floor or vein at once, and nothing...
- `RemoveMobsBrush.java` — Removes the hostile mobs within the radius of the click; BrushApplyExecutor does it, no block changes.
- `RoughenBrush.java` — Roughen brush (Axiom's): breaks up a smooth surface.
- `ScatterBrush.java` — Places a block at random within the radius: on the ground (flowers, pebbles) or over every cell (weathering a wall), thinning out over the last edge blocks.
- `ScriptBrush.java` — Script brush (Axiom's): places the pattern wherever an expression of x, y, z — the offset from the clicked block — is true, inside a cube of the brush radius.
- `SculptSnapshot.java` — The blocks in a brush's sphere (plus a one-block margin) as they were before the dab, so passes read a fixed picture instead of their own writes.
- `ShatterBrush.java` — FastAsyncWorldEdit's shatter brush: the ground in the sphere breaks into pieces fragments, with the pattern (air by default) along the cracks between them.
- `SmoothBrush.java` — Smooth brush: removes small surface defects in its sphere without shrinking the ground or build, by running SurfaceSmoothing (the same rule as edit smooth) with a falloff toward the rim.
- `SnowBrush.java` — Snow brush — places a snow layer (minecraft:snow) on top of exposed surfaces within the brush radius.
- `SnowSmoothBrush.java` — WorldEdit's snowsmooth brush: SnowSmoother over the disc under the brush, the brush's radius up and down from the clicked block.
- `SphereBrush.java` — Sphere brush - fills blocks within a spherical radius or places a single block when radius is 0.
- `SplineBrush.java` — FastAsyncWorldEdit's spline brush: joins shapes along a curve.
- `StencilBrush.java` — FastAsyncWorldEdit's stencil brush: a grey image laid over the disc under the brush decides where the pattern paints the ground's top block — with the chance of the pixel's brightness, or (onlyWhite) wherever it is at...
- `SurfaceBrush.java` — FastAsyncWorldEdit's surface brush: the pattern paints the sphere's surface blocks — the solid ones with a face open to air — and nothing inside the ground or in the air.
- `SurfaceSplineBrush.java` — FastAsyncWorldEdit's surfacespline brush: a smooth path painted on the ground.
- `SweepPath.java` — Where FastAsyncWorldEdit's sweep brush puts its copies: along a smooth curve through the clicked points, each copy a place on the curve and the heading of the curve there.
- `TextureBrush.java` — Texture brush — places different blocks based on the surface slope angle.
- `WeldBrush.java` — Weld brush (Axiom's): closes gaps.

## core/logic/src/main/java/dev/buildpali/core/logic/clipboard

Stores copied blocks and their placement bounds.

- `BlockStateCanonicalParser.java` — Utility for serializing and parsing canonical block state strings (e.g.
- `BlockStateGroupingStrategy.java` — Groups block states by block type to ensure sequential ID assignment for optimal palette compression.
- `BlockStateRegistry.java` — High-performance runtime registry for BlockState to int ID mapping.
- `BlockStateRegistryMetrics.java` — Calculates estimated memory usage and diagnostics for BlockStateRegistry collections.
- `ClipboardEntity.java` — An entity held in a clipboard beside its blocks: where it stands, and its data as the platform keeps it.
- `ClipboardHistory.java` — Per-player clipboard history: the last #MAX_SLOTS clipboards, with a cursor that /bp clipboard history undo|redo|slot moves.
- `ClipboardImpl.java` — In-memory clipboard that stores copied blocks and their entity data by position, with a movable paste origin.
- `ClipboardMetadataImpl.java` — Simple metadata implementation.
- `EntityFilter.java` — Selects which entities travel with a clipboard, move, stack or clone edit (off, decor, all).
- `NamedClipboardSlotManager.java` — Manages player-specific named clipboard slots (save, load, list, delete).
- `PackedBlockPos.java` — Position packing utility for clipboard coordinates.
- `PalettedBlockStorage.java` — Memory-efficient block storage using palette-based compression with bit packing.
- `PlayerClipboardRecord.java` — Storage record for in-memory or disk-swapped player clipboard data.
- `ReceivedClipboards.java` — Holds clipboards shared by other players in a separate per-receiver inbox.
- `StoredBlock.java` — A block as a file holds it: id, properties and, for a block entity, its data as SNBT text (see Block#getDataKey()).
- `StoredClipboardData.java` — A clipboard with the name it is saved or read under: what dev.buildpali.api.clipboard.ClipboardIO moves.

## core/logic/src/main/java/dev/buildpali/core/logic/clipboard/transform

Transforms clipboard geometry and directional block states.

- `ClipboardBlockStateHelper.java` — Helper class for rotating and flipping block-state strings and directional properties.
- `ClipboardTransform.java` — Rotates and flips copied clipboard blocks, adjusting directional block states so pasted copies face the right way.
- `ClipboardTransformAdapters.java` — Adapter utilities to bridge API Clipboard ClipboardTransform.ClipboardData
- `FlipParser.java` — Turns the flip clipboard transform token into a vertical FlipTransform; any arguments are ignored.
- `FlipTransform.java` — Flip vertically (Y axis) - simple marker transform
- `ITransform.java` — Marker interface for block/transforms that can be applied to clipboard data.
- `MirrorParser.java` — Mirror parser: arguments may be axis 'x' or 'z' (default 'x')
- `MirrorTransform.java` — Mirror along axis: "x" or "z".
- `OffsetParser.java` — Parses the x,y,z arguments of the offset clipboard transform token into an OffsetTransform.
- `OffsetTransform.java` — Offset transform: translate clipboard by dx,dy,dz
- `PasteStamp.java` — Chooses one stamp's orientation and finds first contact under its occupied columns for preview and paste.
- `RotateParser.java` — Parse examples: - "90" -> rotate 90 - "" or null -> rotate 90 (default)
- `RotateTransform.java` — A simple rotate transform which stores rotation degrees around Y axis (for example).
- `ScaleParser.java` — Parses the integer factor of the scale clipboard transform token (for example #scale[2]) into a ScaleTransform.
- `ScaleTransform.java` — Scale uniformly by integer factor (e.g., 2) - simplistic transform marker
- `ShearParser.java` — Parses the integer factor of the shear clipboard transform token into a ShearTransform.
- `ShearTransform.java` — Simple shear transform shifting X by factor*Z (for example).
- `ShearTurn.java` — The lossless turn of a grid by any angle (quarter turns plus three integer shears), shared by objects and clipboards.
- `TransformParseUtils.java` — Common parsing helpers for clipboard transform parsers.
- `TransformParser.java` — Functional interface to parse a transform from a string representation.
- `TransformRegistry.java` — Registry for transform parsers.
- `TransformRegistryBootstrap.java` — Simple bootstrap helper to register built-in transforms.

## core/logic/src/main/java/dev/buildpali/core/logic/command

Registers and dispatches editor commands.

- `CommandConstants.java` — Fixed search radii used when freeing a stuck player and when looking for a nearby safe spot.
- `CommandRecursionGuard.java` — Thread-local recursion guard to prevent infinite command/alias/macro execution loops.
- `EditorOpLine.java` — The /bp line of an editor button: the server runs it and the editor shows it, so what is shown is what ran.
- `NavConfig.java` — Navigation limits (raycast reach, thru distance, safe-spot and nearby radii), each overridable by a bp.nav.* system property.
- `OutputPolicy.java` — Per-player chat and action-bar output preferences for alias expansion, result detail, repeating-line coalescing, job progress, and error hints.
- `RateEstimator.java` — A job's write rate: blocks placed per second over the last few seconds of its writes, for its ETA.

## core/logic/src/main/java/dev/buildpali/core/logic/command/alias

Resolves command aliases and their arguments.

- `AliasArgs.java` — An alias filled with what the player typed: the one place both ways of running an alias go through (/name ...
- `AliasMemoryStore.java` — Manages the in-memory storage, ownership namespaces, and permission sharing for command aliases.
- `AliasStorage.java` — Persistent storage for command aliases.
- `AliasTemplate.java` — An alias as it is written and stored: the command with $name places, and the types declared beside it.
- `CommandAliasRegistry.java` — Command alias system for BuildPali.
- `PresetAliasLoader.java` — Generic data-driven loader for command alias presets.
- `WorldEditLines.java` — What follows a WorldEdit or FAWE command name whose words differ from ours, rewritten for the /bp command.

## core/logic/src/main/java/dev/buildpali/core/logic/command/form

The standard form of one command (docs/guides/COMMAND_FORM_DESIGN.md 1): its path, its slots each with a registry type, and its options, printed back as one canonical line.

- `CommandCatalog.java` — The typed command list of a live command tree (bp edit replace ), reachable from modules that cannot see the platform's command code (the ai module reads it through here).
- `CommandForm.java` — One command in the standard form: the path of words, the slots each with a registry type, and the options, with one canonical line, so the same edit typed, clicked or sent by an AI compares and prints the same.
- `CommandGrammar.java` — Grammars for constrained decoding made from the typed command list: GBNF for llama.cpp and a JSON schema for Ollama's format, so a local model can only write commands and argument kinds that exist.

## core/logic/src/main/java/dev/buildpali/core/logic/command/macro

Macros without the game: what one step is, how it is written, and how steps change places.

- `MacroStep.java` — One line of a macro: the command without /bp, and whether playing the macro runs it.

## core/logic/src/main/java/dev/buildpali/core/logic/command/syntax

Defines typed arguments and options for editor commands.

- `BoxOption.java` — Parses a bounding box option box=x1,y1,z1..x2,y2,z2 for selection commands so inline box overrides share one format everywhere.
- `BrushCommandText.java` — The ;-separated commands a command brush runs at each point, in the same notation as every other template: $x $y $z are the point, $size the radius, $$name the player's own variable.
- `CommandOptions.java` — Reads the options at the end of any /bp command in one way: name=value words, and one-letter flags that the FlagDictionary expands to them, in any order or bundle (-eb = -b -e).
- `CommandTreeLint.java` — Checks the /bp command paths against the structure rules (one command, one path), so a path that breaks them fails a test instead of reaching players.
- `CommandVariables.java` — Where $name counts in a /bp line: filled once before the line is read, and shown as valid while typed.
- `FlagDictionary.java` — The one place a one-letter flag gets its meaning: built-in letters fixed for every command, plus each player's own letters, each expanding to name=value options.
- `FlagStorage.java` — Saves players' own flags to a JSON file ({"owner": {"m": "algo=prim"}}) so they survive a restart.
- `OptionException.java` — A command's options that cannot be read, carrying a language key and the word at fault so the player sees which part to fix.
- `PosOption.java` — Parses a single coordinate option at=x,y,z so inline position overrides share one format across shape, near, and gen.
- `ValueListFiles.java` — The list files behind name=list(names): names.txt in one folder of the server, a value on each line.

## core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit

Adapts compatible command inputs to editing operations.

- `BlockProvider.java` — Interface for providing block instances by name.
- `CommandResult.java` — Result of a BuildPali command execution.
- `CommandWords.java` — Decides what one word of an engine command line is: text in quotes, such as a sign's, keeps its spaces and its case.
- `WorldEditCommands.java` — BuildPali command parser and executor.
- `WorldEditCommandsHelper.java` — Helper class containing common logic, noise generation, and utility methods for ShapeCommand and SelectionCommand implementations.
- `WorldEditLegacyHandler.java` — Handles legacy WorldEdit command execution, including history (undo/redo), masks, and syntax error messages.
- `WorldEditRegistryInitializer.java` — Initializes and populates shape and selection command registries.

## core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/handler

Dispatches compatible editing commands to handlers.

- `BaseCommandHandler.java` — Base class for command handlers with common utilities.
- `CommandHandler.java` — Interface for handling individual BuildPali commands.
- `CommandRegistry.java` — Registry for command handlers and their patterns.
- `HistoryCommandHandler.java` — Handler for history-related commands (undo, redo, clearhistory).

## core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/selection

Package dev.buildpali.core.logic.command.worldedit.selection .

- `CavesSelectionCommand.java` — Carves noise-shaped caves out of the solid blocks in the selection, where a higher density hollows out more.
- `CenterSelectionCommand.java` — Center command - the selection's middle block: one along an axis of odd size, two along one of even size.
- `CloneSelectionCommand.java` — Clone selection command — like MoveSelectionCommand but the source is left untouched (no "clear source" step).
- `CountSelectionCommand.java` — Counts the non-air blocks in the selection, or only those of one given block type, and reports the number.
- `DeformSelectionCommand.java` — Reshapes the selection by x/y/z expressions: each block takes the block at its moved point, or a true/false test carves.
- `DistrSelectionCommand.java` — Reports which block types make up the selection, most common first, with counts out of the total.
- `FacesSelectionCommand.java` — Faces command - creates all 6 faces (surfaces) of the selection.
- `FallSelectionCommand.java` — FastAsyncWorldEdit's //fall: floating blocks in the selection fall — in every column the blocks that aren't air settle, in order, onto whatever is under them, down to the selection's bottom (the gravity brush over a w...
- `FillSelectionCommand.java` — Fill selection command (fills selection with pattern).
- `FloraSelectionCommand.java` — WorldEdit's //flora [density]: plants on the ground of density% of the selection's columns — on a grass block short grass, now and then a poppy or a dandelion; on sand a dead bush or a cactus, though most sand stays b...
- `GenerateSelectionCommand.java` — Fills the cells of the selection where a math expression holds with a pattern, to build shapes from formulas.
- `GreenSelectionCommand.java` — Turns exposed dirt on the surface of the selection into grass.
- `HollowSelectionCommand.java` — Hollow command - removes interior blocks from selection.
- `LightSelectionCommand.java` — Answers the light command with the selection size; it only reports and does not recompute light itself.
- `LineSelectionCommand.java` — Line command - a straight line from the selection's first corner to its second.
- `MazeSelectionCommand.java` — Builds a maze of walls in the selection, with options for algorithm, shape, levels, doors, goal and difficulty.
- `MoveSelectionCommand.java` — Moves the selected blocks a number of blocks in a direction, optionally taking the selection along.
- `NaturalizeSelectionCommand.java` — Turns the surface of the selection into grass over two blocks of dirt, so edited terrain looks natural.
- `NoiseSelectionCommand.java` — Raises and lowers the terrain surface in the selection by a named noise type, for random hills and dips.
- `OreSelectionCommand.java` — Scatters round veins of a pattern through the solid blocks of the selection to place ore deposits.
- `OresSelectionCommand.java` — FastAsyncWorldEdit's //ores: the overworld's ores through the selection, about as the world generator spreads them — per 16×16 column, in each ore's height band, in veins that grow through the blocks the mask allows (...
- `OutlineSelectionCommand.java` — Outline command - the selection's six faces (the same as faces).
- `OverlaySelectionCommand.java` — Places a pattern on top of each surface column in the selection, to lay a cover over terrain.
- `RandomFillStreamer.java` — Fills a box with a random choice of fixed blocks, generating chunk columns in parallel because each cell's choice depends only on its position and the seed; columns are submitted in the same order and with the same ce...
- `RemapSelectionCommand.java` — Changes material or form across a selection while retaining unmatched blocks.
- `ReplaceSelectionCommand.java` — Replace command - replaces blocks in the selection.
- `SectionHaloExecutor.java` — Streams bounded neighbour-reading selection edits column by column using SectionHaloReader and whole-section boxes.
- `SelectionCommand.java` — Interface for selection-based commands (Set, Fill, Replace, etc.).
- `SelectionCommandContext.java` — Context object passed to SelectionCommand implementations.
- `SelectionCommandRegistry.java` — Registry for all selection-based commands.
- `SetSelectionCommand.java` — Set command - fills the selection with a pattern.
- `SmoothSelectionCommand.java` — edit smooth [passes 1-10] [auto|height|3d]: removes small surface defects in the selection without shrinking it, by the same SurfaceSmoothing rule as the smooth brush.
- `SnowSelectionCommand.java` — Covers the exposed surface blocks in the selection with a snow layer.
- `StackSelectionCommand.java` — Repeats the selection's blocks end to end a number of times in a direction, optionally moving the selection.
- `SwapSelectionCommand.java` — Swap command - exchanges two block types in the selection.
- `TerrainSelectionCommand.java` — The terrain brushes' operations over the selection (edit raise|lower|flatten|erode|scatter|layer| morph|fillgaps): the same operations the brushes run, on the selection's columns at full height (COMMAND_STRUCTURE_DESI...
- `ThawSelectionCommand.java` — Thaw selection command (melts snow and ice).
- `WallsSelectionCommand.java` — Walls command - creates walls around selection boundaries.

## core/logic/src/main/java/dev/buildpali/core/logic/command/worldedit/shape

Package dev.buildpali.core.logic.command.worldedit.shape .

- `BlobShapeCommand.java` — FastAsyncWorldEdit's //blob: a distorted sphere.
- `CircleShapeCommand.java` — Places a flat filled or hollow disc of a block at a radius, facing a chosen axis, at your position or given x y z.
- `ConeShapeCommand.java` — Places a filled or hollow cone of a block with a base radius and height, at your position or given x y z.
- `CuboidShapeCommand.java` — Places a filled or hollow box of a block with given width, height and depth, at your position or given x y z.
- `CylinderShapeCommand.java` — Places a filled or hollow upright cylinder of a block with a radius and height, at your position or given x y z.
- `DomeShapeCommand.java` — Places a filled or hollow half sphere of a block opening in a chosen direction, at your position or given x y z.
- `EllipsoidShapeCommand.java` — Places a filled or hollow ellipsoid of a block with separate x, y and z radii, at your position or given x y z.
- `PyramidShapeCommand.java` — Places a filled or hollow stepped pyramid of a block of a given size, at your position or given x y z.
- `ShapeCommand.java` — Command interface for BuildPali shape commands.
- `ShapeCommandContext.java` — Context object passed to ShapeCommand implementations.
- `ShapeCommandRegistry.java` — Registry for all shape commands.
- `SphereShapeCommand.java` — Places a filled or hollow sphere of a block with a radius, at your position or given x y z.
- `TorusShapeCommand.java` — Places a filled or hollow ring (torus) of a block with major and minor radii, at your position or given x y z.
- `TreeShapeCommand.java` — Grows a simple tree of a wood type (logs and leaves, or a bamboo stalk) at your position or given x y z.

## core/logic/src/main/java/dev/buildpali/core/logic/edit

Resolves block and selection data used by edit operations.

- `BlockColorTable.java` — Block colours as the textures draw them: per block id its top, side and bottom face's representative colour (linear-light mean, see Oklab).
- `BlockColors.java` — Picking a building block by colour, from PlatformBlockInfo#buildingColors(String) (narrowed by the player's //gtexture when it leaves any of them): FastAsyncWorldEdit's #darken, #lighten, #desaturate, #saturate, #aver...
- `ConnectedSelector.java` — Selects the blocks joined to a clicked one, spreading to neighbours of the same kind: /bp selection connected and the editor's magic select, which show and make the same selection.
- `FunctionValues.java` — Parses numeric and block-coordinate values for typed calls, keeping positions distinct from displacements.
- `ImagePalette.java` — The block nearest a colour, for pictures made of blocks (FastAsyncWorldEdit's //img): the 16 concretes, 16 wools and 17 terracottas, the blocks that tile flat in one colour.
- `NoiseField.java` — The 3D noise behind noise(...): one kind, size and seed, read by the mask and the pattern alike, so a mask picks out exactly the patches a pattern with the same arguments makes.
- `NoiseFunctions.java` — The noises FastAsyncWorldEdit's noise patterns pick blocks by (#simplex, #perlin, #rmf, #voronoi), each 0..1 at a point, the same every time for the same point.
- `NoiseKind.java` — The 2D noise set for height fields (edit noise , the noise brush): each kind's word and other names, and the seeded field it samples, so the command, the brush and their suggestions read one list and one implementation.
- `Oklab.java` — The one colour model every "nearest block by colour" choice uses (image blocks, colour patterns, the client's gradients and colour filter).
- `PlatformBlockInfo.java` — What only the game knows about blocks, for mask and pattern syntax: which block ids and tags exist, what a tag holds, which blocks are solid, and every state a block can take.
- `PlayerEditState.java` — Per-player things patterns and masks read or leave behind during an edit, kept by player id (the platform fills and drains them): the blocks in the player's hotbar, for FAWE's #hotbar pattern and mask — bound before e...
- `RevolveMath.java` — Pure geometry helper for /bp edit revolve and /bp edit revolve full.
- `SelectionRefine.java` — Operations that change a selection's shape, whatever the shape (a box, a sphere, a lasso loop, a magic select): grow it, shrink it, smooth it, distort it with noise, its bounding box, its convex hull.
- `SimplexNoise.java` — 3D simplex noise (Ken Perlin's simplex construction, in the public-domain form Stefan Gustavson described), values in about [-1, 1].
- `SnowSmoother.java` — WorldEdit's snowsmooth: smooths the surface of the snow and lays it back as snow layers, never touching what is under the snow.
- `UserFunctions.java` — Loads typed user functions and binds their arguments while parsing native patterns and masks.
- `ValueArithmetic.java` — Evaluates arithmetic in typed value slots with multiplication precedence and checked block displacements.

## core/logic/src/main/java/dev/buildpali/core/logic/edit/brush

Applies editing tools over a region around a target.

- `SphereBrush.java` — Simple sphere brush implementation.

## core/logic/src/main/java/dev/buildpali/core/logic/edit/light

Light placement: choosing where light sources go so a target minimum block light is met with as few as possible.

- `LightCover.java` — Picks the light sources that bring every target cell to the target level with as few sources as it can find.
- `LightFlood.java` — Spreads one source's block light over a LightGrid by the game's rule, so coverage comes from paths, not distance.
- `LightGrid.java` — What light placement knows about a box of the world: each cell's light cost, blocked faces, openness and block light.
- `SurfaceEvenness.java` — Measures how evenly light falls on the surface, separately for convex and concave parts, since they light differently.

## core/logic/src/main/java/dev/buildpali/core/logic/edit/mask

Decides which positions an edit may affect.

- `AdjacentMask.java` — Neighbour-count mask: a block passes when between min and max of its neighbours match inner.
- `AxisMask.java` — FastAsyncWorldEdit's #xaxis, #yaxis, #zaxis: only the one layer through where the edit starts — for a brush, the plane through the clicked block, so a sphere brush paints a disc; for a region edit, its first corner.
- `BiomeMask.java` — WorldEdit's biome mask, $plains: blocks in that biome.
- `BlockIdRegexMask.java` — Matches a quoted Java regular expression against complete namespaced block IDs, caching one result per ID.
- `BlockMask.java` — A mask that matches specific block types.
- `BlockStateMask.java` — Masks that look at block states, written the way Minecraft writes them, so a state test reads like a block id.
- `BrightnessMask.java` — brightness(): blocks whose block light, or sky light, was within a range before the edit.
- `ClipboardMask.java` — The mask clipboard(): the cells that still hold what the player's clipboard holds, compared where it was copied from (where paste origin=true would put it).
- `CompositeMask.java` — AND, OR, XOR and NOT over other masks.
- `DynamicTagMask.java` — Mask that dynamically prioritises checking platform tag keys (e.g.
- `ExpressionMask.java` — The expression mask expr(y>64 && x<0): matches where the expression is above zero, with x, y, z the block's world coordinates; is('mask', dx, dy, dz) reads the bound world.
- `FaweMaskSyntax.java` — Reads FAWE's bracketed arguments ([stone][1][3]), which only the conversion of FAWE masks and patterns into BuildPali's spelling needs (WorldEditMasks, the pattern syntax); /bp masks call functions instead.
- `HotbarMask.java` — FastAsyncWorldEdit's #hotbar mask: the blocks in the hotbar of the player whose edit this is (read as the edit runs, from what the platform bound).
- `Mask.java` — A mask determines which blocks should be affected by an operation.
- `MaskBinding.java` — Connects a parsed mask to the world it will be tested in and the player's selection: neighbour masks (#surface, &gt;stone, #offset), state masks, biome masks and #region read through it.
- `MaskCompletion.java` — What Tab offers inside a mask: where the word being typed starts (after an operator, a bracket or a comma) and the mask functions whose names start with it, spelled as MaskParser reads them.
- `MaskExpressionWorld.java` — Answers an expression's is('mask', dx, dy, dz) through the mask parser and a bound world, so the mask text inside an expression means exactly what the same text means as a mask anywhere else.
- `MaskFunctions.java` — The masks written as functions, name(args), so every mask that is not a block, a tag or logic has one spelling with its arguments in order and ranges as Minecraft writes them (1..3).
- `MaskParser.java` — Parser for BuildPali masks: Minecraft's own block notation joined by programming logic (| & ^ !
- `Masks.java` — Collection of common mask implementations.
- `NearMask.java` — near(mask,distance): cells with a match no farther than distance blocks away (straight, centre to centre); a matching cell is at distance 0 and passes too.
- `NoiseMask.java` — noise(kind,min..max): the cells whose noise lies in a band of 0..1, so the same place always answers the same.
- `OffsetMask.java` — A mask that tests the block at position + (dx, dy, dz) instead of the current position.
- `PercentMask.java` — FAWE's % mask: passes a share of cells picked by a hash of the cell and the edit's seed, so the same seed= picks the same cells and the result does not depend on processing order or thread.
- `RadiusMask.java` — FastAsyncWorldEdit's radius mask {[min][max]}: blocks between min and max blocks from where the edit starts — a brush's clicked block, so a sphere brush with {[3][5]} paints a shell.
- `ReadDistance.java` — Arithmetic on declared read distances of masks and patterns, so a composite or an offset never overflows past #UNBOUNDED and an edit can tell whether it must decide its whole area before writing.
- `SelectionRegionMask.java` — region(): inside the selection's box, which comes with the world binding.
- `SlopeMask.java` — FastAsyncWorldEdit's terrain masks, all read from the height of the ground around a block: #angle[min][max] (also /[min][max]): the slope — the steepest rise over the neighbouring columns, along x, z and both diagonal...
- `SurfaceAngleMask.java` — FastAsyncWorldEdit's #surfaceangle[min][max][size]: surface blocks (not air, touching air) whose face points between min and max degrees from straight up — 0 a flat top, 90 a wall.
- `SurfaceMask.java` — A mask that sorts blocks by whether they are exposed to air — i.e.
- `TagMask.java` — WorldEdit's block-tag mask, ##wool: any block in the tag (the game answers).
- `WorldAwareMask.java` — Extension of Mask that requires access to the surrounding world blocks to evaluate its condition.
- `WorldEditMasks.java` — Rewrites a mask written the WorldEdit or FAWE way into BuildPali's spelling (Minecraft's notation, logic operators and functions), so their habits keep working through the we_compat aliases while /bp has one spelling...

## core/logic/src/main/java/dev/buildpali/core/logic/edit/operation

Batches block changes and coordinates edit execution.

- `AsyncEditSession.java` — Async edit session that buffers block changes and submits them as optimized batches to the BatchQueue.
- `BatchBlockWriter.java` — Handles physical block writing to WorldAccess for queued batches.
- `BatchDataPacker.java` — Handles serialization/packing of BatchOperation changes into flattened primitive arrays.
- `BatchProcessor.java` — Writes the block changes of one batch to the world on the scheduler, stopping early when the batch is cancelled.
- `BatchQueueCancellationHandler.java` — Handles batch cancellation and emergency stopping for BatchQueueImpl.
- `BatchQueueImpl.java` — High-performance asynchronous batch operation queue.
- `BatchQueuePumpController.java` — Manages the server-thread execution pump and tick budgeting for BatchQueueImpl.
- `BatchQueueWorkerLifecycle.java` — Manages the worker thread lifecycle and queue polling loop for BatchQueueImpl.
- `BatchResultImpl.java` — Immutable implementation of BatchQueue.BatchResult.
- `BatchStatsTracker.java` — Tracks batch throughput metrics, per-source statistics, and global running average blocks-per-second.
- `BlockLimitException.java` — Refuses an edit that writes more cells than its player's group may change at once; nothing of it was written.
- `BoxFillBatchOperation.java` — Zero-allocation batch representing an inclusive single-block axis-aligned box (min..max), sliced along chunk columns and two-section Y bands so interior 16x16x16 sections stay aligned and whole for bulk placement.
- `BulkBlockWriter.java` — A world that takes blocks by the run instead of one call per block: FastAsyncWorldEdit's way, the blocks going straight into their chunk sections (the platform's world access with fast edits on).
- `ChunkBatcher.java` — Groups block changes by chunk for optimal batch processing.
- `ChunkUpdatePacer.java` — Queues edited chunk section deltas and dispatches watched chunks closest-first, each once its light is done, within per-tick chunk and byte caps.
- `ChunkedBatchOperation.java` — Sub-slice representation of a larger BatchOperation.
- `ClientUpdateBudget.java` — Single source of truth for per-tick client chunk/byte update caps and packet size estimation during large edits.
- `CompressedBatchOperation.java` — Compresses batch operations to reduce memory usage.
- `EditResult.java` — Result of an edit session commit.
- `EditSessionBatchCollector.java` — Collects execution metrics and aggregates batch results for AsyncEditSession.
- `EditSessionBatchSubmitter.java` — Packs pending changes into batches and hands them on.
- `EditSessionPatternApplier.java` — Handles pattern resolution and application against world blocks for AsyncEditSession.
- `EditSessionPendingChanges.java` — Internal pending change representations for AsyncEditSession.
- `EditSessionSectionFlusher.java` — Handles section boundary calculation and splitting for AsyncEditSession.
- `EditTickBudget.java` — Owns the default and the bounds of the server-thread time per tick that edits may use, so config, queue and GUI agree.
- `HeldWritesLimitException.java` — Refuses an edit whose mask or pattern reads neighbouring cells when it would hold more changes than the cap: such an edit writes nothing until its whole area is decided, so its size is bounded by memory, not by time.
- `HistoryAwareBatchQueue.java` — 히스토리 추적 기능을 제공하는 BatchQueue 확장 클래스.
- `PackedBatchOperation.java` — A batch already in the form the queue runs: positions as PackedPos longs, blocks as GlobalBlockPalette ids, one chunk's worth, made straight from an edit's changes (ChunkBatcher#packByChunk).
- `PreEditValues.java` — The blocks an edit's cells held before the edit wrote them, kept per 16x16x16 section so neighbour reads of a large edit still see the pre-edit world after its first changes were handed to the queue.
- `PreEditWorldView.java` — The world as an edit's masks and patterns must read it: cells the edit already handed to the queue answer with their pre-edit block (PreEditValues), every other read and every write goes to the real world unchanged.
- `QueuedBatch.java` — Encapsulates a batch operation queued for execution.
- `SectionHaloReader.java` — Read-only world view for chunk-column streaming edits, caching bounded east/south column borders before writes flush.
- `SimpleBatchOperation.java` — Simple implementation of BatchOperation for grouping block changes.
- `TickBudgetTracker.java` — Tracks the remaining server-tick time (50 ms minus elapsed tick work, safety margin, and rolling side-effect overhead) within a configured upper bound and minimum floor so edits yield automatically on busy ticks.
- `WholeAreaCells.java` — The cells of one edit whose pattern must know all of them before it can place any (Pattern#needsAllCells).
- `WholeAreaException.java` — Refuses an edit whose pattern counts its cells (exact(...)) where the count cannot be kept: too many cells, or writes that go to other places than the cells counted.

## core/logic/src/main/java/dev/buildpali/core/logic/edit/paint

Surface painting: recolours a surface's ground by its shape through opt-in presets, deterministic and physical (SURFACE_PAINT_DESIGN).

- `BlockPicture.java` — Turns a picture into blocks: scales it to the size asked for and gives each cell a block of the palette, mixing blocks where no single one has the colour.
- `BlueNoise.java` — The dither thresholds surface painting picks blocks with: one tiling 64x64 blue-noise table, made once from a fixed seed by void-and-cluster, so thresholds scatter evenly with no axis pattern and never depend on the o...
- `Dither.java` — The ways to mix two blocks where one gives way to the other: a threshold for each cell, from its position alone, so chunks, threads and a repeated edit agree and changing one cell never moves its neighbours.
- `MapArt.java` — Pictures seen on an in-game map: the colours a map draws blocks in, and the heights that shade them.
- `PaintPhysics.java` — Whether a painted block survives where it is put, and what replaces it when it would not (sand falling off an overhang, grass going to dirt under cover, powder setting in water): the correctness step every preset passes.
- `PaintPreset.java` — The style half of surface painting as data: which surface measures move the score, by how much, and which blocks the score maps to, layer by layer, so no look is baked into the rule and each preset is opt-in by name.
- `SurfacePaint.java` — Recolours a surface's ground by its shape (SURFACE_PAINT_DESIGN): one score per cell from the normal, hollowness, depth, noise and a painted light, mapped through a preset's block ramp with blue-noise dither, then kep...

## core/logic/src/main/java/dev/buildpali/core/logic/edit/pattern

Selects which block an edit places at a position.

- `BiomeApplyPattern.java` — FastAsyncWorldEdit's biome pattern, $desert or #biome[desert]: sets the biome where it is applied and leaves the block.
- `BiomePattern.java` — A pattern that returns the typical surface block for the current biome.
- `ClipboardPattern.java` — A spatially-aware pattern that reads blocks from the player's active clipboard.
- `ColorPattern.java` — FastAsyncWorldEdit's #color pattern: the block nearest a colour — #color:ff0000, #color:255,0,0, #color:red (a dye's colour), or with brackets, #color[ff0000].
- `CyclePattern.java` — A list's patterns in turn by position instead of at random.
- `ExactCells.java` — One edit's cells for its ExactPatterns: collects them, then shares them out by the rank of each cell's hash.
- `ExactPattern.java` — exact(stone,weight(3,dirt)): a list whose entries get exactly their share of the edit's cells, at random places.
- `ExpressionPattern.java` — The expression pattern expr(x%16): the whole part of the result is the number ID of the block a cell gets (NumberIds); x, y, z are world coordinates, and a number no block had leaves the cell as it is.
- `GradientPattern.java` — gradient(axis,pattern,...), like Axiom's Gradient Painter: the entries (blocks or patterns) take equal bands from one end to the other.
- `HandPattern.java` — One block the player already has: hand(), offhand() or pos1() (the block at the first corner, with its state and data), with states written over it (hand([facing=east])).
- `HeightPattern.java` — Picks a pattern by height: height(-64..-1,deepslate,0..10,stone) puts each band's pattern at the Y it covers (ends included, the first listed band wins) and leaves blocks outside every band alone.
- `HotbarPattern.java` — FastAsyncWorldEdit's #hotbar: one of the blocks in the player's hotbar, picked from position and seed.
- `MaskedPattern.java` — FastAsyncWorldEdit's #mask[mask][pattern][else]: where the block matches the mask, the first pattern; elsewhere the second (left out: the block stays as it is).
- `NbtFunctions.java` — Reads the pattern functions that put blocks with data: nbt(block,'SNBT',i=1..20) and sign(block,'text',...).
- `NoisePickPattern.java` — noise(kind,pattern,...): a weighted list picked by noise instead of at random, so the picks come in smooth patches (cells for voronoi) about size blocks across.
- `OncePattern.java` — once(pattern) and once2d(pattern), FAWE's #buffer and #buffer2d: each block (each column, for 2d) is set once per stroke, so a brush dragged over the same spot doesn't keep re-rolling it.
- `PatternCompletion.java` — Finds where pattern Tab completion is typing and what canonical text to offer for a number, so completion only suggests forms the pattern parser accepts (weight(60,stone), never the refused 60%stone).
- `PatternFunctions.java` — Built-in pattern functions (name(args)), providing one canonical spelling for every BuildPali pattern beyond plain blocks, block tags, and random comma lists.
- `PatternParser.java` — Parser for BuildPali's native pattern syntax.
- `PickPattern.java` — pick(stone,weight(3,dirt)): one entry of the list for the whole edit, chosen by weight from the command's seed.
- `PositionChoices.java` — Resolves the bounded values of pick(...) for block data and entity placement before an edit writes to the world.
- `PositionRandom.java` — Random choices made from a cell's position and the command's seed, so a pattern gives the same block for the same cell whatever thread or order the cells are processed in, and the same seed repeats a result.
- `RandomPattern.java` — Pattern that picks one of several blocks or patterns with equal probability, from the cell's position and the seed.
- `ScatterPattern.java` — scatter(chance,pattern): each cell gets the inner pattern with the given chance, rolled from its position and the command's seed; the others keep their block.
- `SessionPatternContext.java` — The context an edit session hands its patterns: the world (for patterns that look around), the player, by id (for #clipboard and hand, which are bound per player), and the command's seed (random patterns pick from it).
- `ShadePattern.java` — FastAsyncWorldEdit's colour patterns: each block becomes the building block whose colour is nearest a colour worked out from its own — #darken / #lighten: the nearest one darker / lighter; #desaturate[percent]: that m...
- `ShiftedPattern.java` — FastAsyncWorldEdit's patterns that evaluate another pattern somewhere else: #offset[pattern][dx][dy][dz]: what the pattern gives that far away (#offset[#existing][0][-1][0] copies the block below up); #!x[pattern] (al...
- `SingleBlockPattern.java` — Simple single-block pattern implementation.
- `SpacedPattern.java` — spaced(distance,pattern): scattered cells that are never closer than distance to each other, where scatter rolls every cell alone and leaves clumps and gaps.
- `SpreadPattern.java` — FastAsyncWorldEdit's spread patterns: another pattern taken from a place nearby, chosen from the position and seed.
- `SurfaceLayerPattern.java` — surfacelayer(depth,pattern): the pattern on the top depth blocks of every floor, a cave's too.
- `SurfacePaintPattern.java` — surfacepaint(preset, seed=, depth=, shade=): paints the surface of whatever the edit covers with SurfacePaint, keeping one painter per edit so its tiles are read once and the player's colours apply.
- `TypeOrStateApplyPattern.java` — WorldEdit's ^ patterns, which change what is there instead of replacing it: ^spruce_stairs — the type changes, the state (facing, half...) stays; ^[facing=north] — those properties change, the type stays; ^spruce_stai...
- `TypeSwapPattern.java` — FastAsyncWorldEdit's #typeswap[from][to] (also #ts, #swaptype): each block's id with from changed to to, its state kept — #typeswap[oak][spruce] turns oak stairs into spruce stairs facing the same way.
- `WeightedPattern.java` — Pattern that picks one of several blocks or patterns by weight, from the cell's position and the seed.
- `WorldEditPatterns.java` — Rewrites patterns written in WorldEdit or FAWE syntax (50%stone, stone:3, #simplex[10][stone,dirt], ##logs, ^oak_stairs, $plains, ...) into BuildPali's canonical native pattern syntax (weight(50,stone), noise(...), ...).

## core/logic/src/main/java/dev/buildpali/core/logic/edit/remap

Replaces material identifiers and reports unmapped blocks.

- `MaterialRemapConstants.java` — Constants and helpers for material remapping.
- `MaterialRemapper.java` — Smart material remapper for theme-based block substitution.
- `RemapResult.java` — Result of a single block remap operation.
- `RemapStats.java` — Statistics from a remap operation.
- `SkipReason.java` — Reasons why a block might be skipped during remapping.

## core/logic/src/main/java/dev/buildpali/core/logic/edit/terrain

Terrain operations written once over an area (which columns, how strongly): a brush passes its circle, an edit command passes the selection (COMMAND_STRUCTURE_DESIGN 2.9), so the brush and the command cannot drift apart.

- `BlockForms.java` — The slab and the stairs made of a full block's material, when the game has them.
- `GroundColumn.java` — The ground under a place: what counts as ground (plants, trees and water do not) and where it is in a column.
- `PathRibbon.java` — The columns a flat path covers: across a curve at every place, as wide as asked there, with the height, steepness and place along the path each one has.
- `PathSurface.java` — Lays a flat path: on the heights of its curve, or on the ground it runs over, in full blocks or smoothed with the material's slabs and stairs.
- `SlopePlane.java` — The shape of a slope between two points: which columns lie on it, how high its surface is there, and how far a column beside it is.
- `SmoothTop.java` — The block that ends one column of a sloping surface: a full block, a bottom slab or stairs, whichever lies closest to the height wanted in the column's four quarters.
- `SmoothingField.java` — The numbers behind surface smoothing, kept apart from the block rules in SurfaceSmoothing: a signed distance field from occupancy, a Taubin low-pass that leaves planes and broad curves alone, and the cut level that ke...
- `SurfaceSmoothing.java` — Smooths a surface's small defects (a lone raised or missing block, uneven terrace steps) without shrinking it, keeping edges and materials: the one rule behind the smooth brush and edit smooth (SMOOTH_BRUSH_DESIGN).
- `TerrainArea.java` — Which columns or cells a terrain operation works on and how strongly in each: a brush's circle, square or sphere (weakening toward its rim by a falloff or over its last edge blocks), or a selection's box (even, fading...
- `TerrainCells.java` — The blocks a terrain operation reads and writes: a brush's context or an edit session over the world.
- `TerrainErosion.java` — Wears the ground away: each pass, a column's top block may be cleared, more likely the more of its faces are open and the stronger the column.
- `TerrainFaces.java` — What the terrain operations and sculpt brushes count as air and as solid, and the face counts built on it, so every shaping tool agrees on which blocks are open ground.
- `TerrainFlatten.java` — Brings each column's ground to one height: above it is cleared, below it is filled with the column's top block.
- `TerrainGravity.java` — Lets blocks fall: in each column, every block that isn't air drops to the lowest free cell, keeping its order.
- `TerrainLayer.java` — Repaints the ground from its top down: the top block, then midDepth blocks of the middle material, then the base material, to depth blocks in all; air in between is left alone.
- `TerrainMorph.java` — Erodes then grows the cells: an erode pass clears solid blocks with at least erodeFaces open faces, a fillgaps pass fills air with at least growFaces solid neighbours with the commonest of them.
- `TerrainPaint.java` — Puts a terrain operation's material at a position: a brush's one block, or an edit command's pattern.
- `TerrainRaise.java` — Raises or lowers the ground: each column's top block is copied amount blocks upward, or that many blocks are cleared from the top, scaled by the column's strength.
- `TerrainScatter.java` — Scatters a material at random: on the ground (the free cell above each column's top block) or over every cell, each with chance density times its strength.
- `TerrainSlope.java` — Makes a slope between two points: fills the ground that lies below it and cuts what stands above, with banks beside it, and covers it with the ground's own layers or a given surface.

## core/logic/src/main/java/dev/buildpali/core/logic/expression

Evaluates bounded expressions used in edits.

- `CompiledExpression.java` — A formula read once by ExpressionParser and evaluated per cell; it never changes, so threads can share one.
- `DeformExpression.java` — WorldEdit's deform expressions: statements separated by ; that move a point — x*=1.5; y-=0.2*sin(x*3) — each an assignment to x, y or z (=, +=, -=, *=, /=) whose right side is an ExpressionParser expression of the cur...
- `ExpressionBudget.java` — WorldEdit's //timeout for BuildPali: how long an expression-driven edit (generate, deform, the script brush) may keep evaluating before it stops.
- `ExpressionParser.java` — The formula layer's only reader: turns a formula's text into a CompiledExpression once, and owns its names and grammar.
- `WorldEditExpressions.java` — Translates FAWE comparison expressions into native function calls while preserving operand boundaries.

## core/logic/src/main/java/dev/buildpali/core/logic/extension

Loads extensions and supplies core services.

- `CoreServicesImpl.java` — CoreServices의 기본 구현체.
- `ExtensionLoader.java` — BuildPali 확장 모듈 로더.

## core/logic/src/main/java/dev/buildpali/core/logic/generator/tree

Generates trunks and foliage for procedural trees.

- `TreeFoliagePlacer.java` — FoliagePlacer implementations matching vanilla Minecraft tree algorithms.
- `TreeShapeGenerator.java` — 트리 생성기 — vanilla Minecraft TreeFeature 알고리즘의 결정적 이식 .
- `TreeWoods.java` — The woods a tree can be grown from (tool tree, gen tree, the GUI's tree planting): every block name with both a _log and a _leaves block, worked out from the registry's ids so modded woods appear without a hand-writte...

## core/logic/src/main/java/dev/buildpali/core/logic/history

Tracks changes for undo, redo and branching, and keeps them with the world over a restart.

- `BinaryChangeSetCodec.java` — Atomic, zlib-compressed binary serializer for ChangeSetImpl and CompoundChangeSet.
- `BlockChangeTable.java` — An edit's block changes, packed: a log of positions (PackedPos longs) with per-cell palette indices alongside compressed whole-section snapshots when an entire 16³ section changes without block entities.
- `ChangeSetImpl.java` — One undoable edit: its block changes in a packed table plus its entity changes, which it can apply or revert on a world.
- `CheckedSteps.java` — Undoes or redoes a step kept from before a restart, cell by cell and only where the world still holds what the step left there: the world may be older than the step (a stop before it was saved), newer, or partly either.
- `CompoundChangeSet.java` — Groups multiple ChangeSets into a single compound unit.
- `CompressedSection.java` — Adaptive compressed snapshot of one 16x16x16 world section in Y-Z-X order for section-level edit history.
- `DiskBackedChangeSet.java` — Metadata-only handle for an edit ChangeSet spilled to compressed binary disk storage until needed.
- `EditSessionImpl.java` — Records the block and entity changes of one edit into a change set so it can be committed or rolled back.
- `HistoryPersistence.java` — Manages MEMORY, HYBRID, and DISK persistence, eviction limits, and background file I/O for HistoryServiceImpl.
- `HistoryServiceImpl.java` — Tree-based undo/redo history supporting branching, cross-source rollback, and delegated persistence.
- `HistoryStorageMode.java` — Selects where committed edit history steps live between in-memory speed and disk persistence.
- `HistoryStore.java` — The folder a world's undo steps are kept in: one folder per source with a file per step and the list that ties them together, so that a restart or a sudden stop finds either a whole step or none.
- `HistorySummary.java` — One line saying what a change set did, for the history view: "placed gold_block ×28", "removed 12 blocks", "changed 40 blocks (3 kinds)".
- `KeptCells.java` — The cells an edit wrote with the block already there: nothing changed, but they are its player's too, so another player's undo must leave them.
- `LiveBlocks.java` — Whether a cell still holds the block an edit left there: what a person changed counts, what the game changes by itself (a fence's arms, a lamp going on) does not.
- `OthersReach.java` — Where each source's kept steps, undone ones too, lie: an edit asks it whether another's undo or redo could ever come to its cells.
- `PlatformChangeSet.java` — A step made of something only the platform knows (entities, biomes, light levels), with how to write it to a history file, so that it is kept over a restart like a step of blocks.
- `RollbackPlan.java` — What taking a player's edits back, or making them again, writes: worked out one edit at a time, so that its memory goes by the cells they touch and not by how many edits there are.
- `SealedFile.java` — A history file with a checksum at its end, so that one whose content was spoiled is refused instead of read as something else.
- `SnapshotFiles.java` — The files named snapshots are kept in, one per snapshot in a folder per player: a short head to list them by, then the packed blocks, read only when a snapshot is put back.
- `SnapshotManager.java` — Per-player named snapshots: kept with the world until their player deletes them.

## core/logic/src/main/java/dev/buildpali/core/logic/materials

Maps historical material identifiers to current block states.

- `ClasspathLegacyMappingStore.java` — Loads legacy mappings from classpath resources under `legacy-mappings/`.
- `LegacyIdMetaMapper.java` — Simple legacy id:meta -> canonical mapper template for older platforms (e.g., MC 1.7) This provides a small example mapping and demonstrates three failure policies: REJECT, FALLBACK_TO_AIR, WARN_AND_FALLBACK.
- `NumberIds.java` — The blocks behind the numbers of Minecraft 1.12 and older (35:14 is red wool), for texts that still use them.
- `UnmappedLegacyCollector.java` — Collects unknown legacy mapping keys seen at runtime so server operators can review and add missing mappings incrementally.

## core/logic/src/main/java/dev/buildpali/core/logic/network

Exchanges editor messages across the platform boundary.

- `ProtectionPreviewLimit.java` — How much one look at protected land may ask: its largest box and how often, decided here for the editor that asks and the server that answers, since every cell is a question to a claim mod on the server thread.
- `RateLimiter.java` — How many requests a sender may make: a burst at once, then so many a second.

## core/logic/src/main/java/dev/buildpali/core/logic/object

Represents voxel objects, metadata and spatial transformations.

- `BpoArchivePayloadCodec.java` — Serializes and materializes entities, procedural recipes, and deduplicated block keys for .bpobj archives.
- `ObjectFilter.java` — Which of a player's objects a command means: a type, a species or material, and who made it.
- `ObjectHierarchyTree.java` — Hierarchical user-authored object group tree (nested folders + assigned object IDs), persisted per world as JSON.
- `PlacementBatch.java` — Moves several objects, or takes them away, at once: all are lifted out of the world first, then set down, so none leaves a hole in another or takes a neighbour's old block for ground.
- `ShapeObjectRecipe.java` — A round shape kept as an object's recipe, rebuilt through the shape registry so a turned or scaled shape is re-sampled.
- `TreeSpecies.java` — Turns a tree into another species: its logs and leaves change, its shape, log directions and all else stay.
- `VoxelInstanceSegmenter.java` — Groups the cells of a scene that touch by a side: the plain way to tell one thing from the next.
- `VoxelObjectArchive.java` — In-memory representation of a BuildPali object-centric archive (.bpobj / BPO1).
- `VoxelObjectArchiveCodec.java` — Reads and writes .bpobj object archives (BPO1) and bakes their objects into world edit batches.
- `VoxelObjectBaker.java` — The one rule that turns a block source and its total transform into world blocks, without losing or doubling a block.
- `VoxelObjectExtractor.java` — Extracts block entries from region bounds and creates a VoxelObject with its exact centre as pivot.
- `VoxelObjectModifier.java` — Object edits: placement edits only change the total transform (the source stays as scanned), source edits change blocks.
- `VoxelObjectPlacement.java` — What a placed object last wrote, in which world, and what lay beneath it, so a re-bake writes only what changed and moving restores the ground.

## core/logic/src/main/java/dev/buildpali/core/logic/object/classify

The rule classifier behind /bp object scan: ground set aside, trees taken one by one, the rest by contact.

- `BlockRoles.java` — What each block state of a scene can be part of (ground, trunk, crown, ...), read from its tags and state.
- `BuiltSplitter.java` — Groups what people built into things and says what each is: building, circuit, decoration, or a tree made by hand.
- `GroundFinder.java` — Tells the natural ground from what is built of the same blocks: a house of terracotta or stone is no hill.
- `PathFinder.java` — Finds the paths of a scene: blocks laid in or flat on the ground under the open sky, in long narrow stretches.
- `RuleObjectClassifier.java` — The default classifier: sets the ground aside, takes the trees one by one, then the paths, then what else is built.
- `TreeSplitter.java` — Takes the trees of a scene apart: one trunk each, and every crown block with the trunk it is nearest to.

## core/logic/src/main/java/dev/buildpali/core/logic/palette

Assigns reusable palette entries to block states.

- `GlobalBlockPalette.java` — GlobalBlockPalette: Block int id mapping.

## core/logic/src/main/java/dev/buildpali/core/logic/permission

Maps editor operations to permission requirements.

- `GroupLimits.java` — Resolves per-group edit limits (buildpali.limits.
- `PermissionMapper.java` — Simple permission mapper that loads key->permission mappings from a CSV file.

## core/logic/src/main/java/dev/buildpali/core/logic/physics

Optional checks of how a build behaves in the game: can players walk on it, does it hold water, will its gravity blocks fall.

- `GravityCheck.java` — Finds gravity blocks (sand, gravel, concrete powder) that fall as soon as the game updates them.
- `PhysicsGrid.java` — A box of per-block physics facts in world coordinates, the one input of the build physics checks.
- `WalkCheck.java` — Decides whether a player can walk over the top of a build: each step between neighbouring columns is a walk, a jump or blocked.
- `WaterCheck.java` — Decides whether a shell holds water: water poured inside must not reach the outside of the box.

## core/logic/src/main/java/dev/buildpali/core/logic/pos

Encodes block coordinates and combines selection regions.

- `PackedPos.java` — Utilities to pack/unpack block positions into a single long (x,y,z).
- `Region.java` — Represents an axis-aligned bounding box (AABB) region.

## core/logic/src/main/java/dev/buildpali/core/logic/preset

Portable preset packs: one JSON bundle of patterns, masks, deform presets, poses, tool settings, aliases and macros.

- `PresetPack.java` — Unified BuildPali preset pack model ({"buildpali_presets": 1, ...}) holding user or distributed patterns, masks, deform presets, armor-stand poses, tool settings, command aliases, and macros in one portable JSON bundl...
- `PresetPackCodec.java` — JSON serializer/deserializer for PresetPack.
- `PresetPackManager.java` — Disk-backed unified preset pack repository reading/writing config/buildpali/presets/*.json and tracking per-pack enable/disable state cleanly in preset_state.json (Java 8 compatible).

## core/logic/src/main/java/dev/buildpali/core/logic/protection

Land protection during edits: asks whether a block may be changed and skips protected blocks, counting them.

- `LandProtectionChecker.java` — Platform-independent block modification permission check for land protection mods (e.g.
- `LandProtectionGuard.java` — Stateful per-edit guard wrapping a LandProtectionChecker and counting skipped protected blocks.
- `ProtectedWorldAccess.java` — Optional mixin interface implemented by dev.buildpali.api.io.WorldAccess wrappers that enforce per-block land protection clipping while keeping skipped blocks out of undo history.

## core/logic/src/main/java/dev/buildpali/core/logic/registry

Looks up named editing services.

- `AbstractStringRegistry.java` — Base registry implementation for string-keyed registries.
- `SimpleStringRegistry.java` — Simple concrete registry exposing public operations.

## core/logic/src/main/java/dev/buildpali/core/logic/selection

Selection helpers without Minecraft types, such as named directional offset parsing.

- `DirectionalOffset.java` — Parses named directional selection offsets for selection expand|contract north=10 south=3 ...
- `LoadedCells.java` — Which cells of a box a preview reads, so that looking at a selection never loads land and never holds the server: only chunks already loaded, no section that is empty, and a bounded number of the rest.

## core/logic/src/main/java/dev/buildpali/core/logic/shape

Describes and generates block geometry.

- `AbstractShape.java` — Base helper for shapes that accumulate positions into a list and expose a stream.
- `BlobShape.java` — FastAsyncWorldEdit's blob: a sphere whose edge the noise pushes in and out — at amplitude 0 a plain sphere, at 1 the edge moves by up to the radius.
- `BlockText.java` — Text made of blocks (Axiom's text tool): a built-in 5x7 dot-matrix font, scaled and extruded, standing like a sign or lying on the floor.
- `CircleShape.java` — A one-block-thick disc 2r + 1 blocks across, flat across the given axis; hollow gives its ring.
- `ConeShape.java` — A filled or hollow cone whose base, 2r + 1 blocks across, sits on the centre block and narrows to a tip height layers away along +X, +Y or +Z; a hollow one keeps its base.
- `CuboidShape.java` — Cube/Cuboid shape generator.
- `CurveGenerator.java` — Generates block positions along a smooth cubic Catmull-Rom spline through a series of waypoints.
- `CylinderShape.java` — A filled or hollow cylinder 2r + 1 blocks across and height blocks long, from its centre block toward +X, +Y or +Z; a hollow one keeps both end caps.
- `DomeShape.java` — Half of a sphere 2r + 1 blocks across, its flat base on the centre block's layer, facing up, down, north, south, east or west; a hollow dome is an open shell with no floor.
- `EditorShapes.java` — The editor's shape tool's shapes, one place for both sides: the server places them (EditorBrushActionDispatcher.applyShape) and the client's ghost previews them from the same call, so the ghost is the shape that will...
- `EllipsoidShape.java` — A filled or hollow ellipsoid 2r + 1 blocks across on each axis, sampled from an ellipsoid field.
- `MeshDeform3DAlgorithms.java` — 3D volume sculpting algorithms for MeshDeformEngine.
- `MeshDeformEngine.java` — Mesh-deformation engine for smooth terrain sculpting.
- `MeshDeformHeightmapAlgorithms.java` — Heightmap column-based deformation algorithms (RAISE, LOWER, SPIKE, FLATTEN).
- `MeshDeformMaskFilter.java` — Block mask and protection filter for sculpt operations.
- `PyramidShape.java` — Pyramid shape generator.
- `SdfShape.java` — Base of every round shape: a subclass gives a field, an offset box and a centre, and blocks come from BlockSampling.
- `ShapeRegistryImpl.java` — Implementation of ShapeRegistry with built-in shape generators.
- `ShapeTransform.java` — Turns and stretches a shape's blocks around its anchor (dir=, scale=), so every shape gets both from one place instead of each generator taking its own axis and size arguments.
- `SphereShape.java` — A filled or hollow sphere 2r + 1 blocks across, sampled from a ball field by BlockSampling.
- `SurfaceGenerator.java` — Axiom's modelling surfaces, through clicked control points: flat — the plane that fits the points best, filled over their outline (convex hull); smart — a smooth sheet through every point: a thin-plate spline height o...
- `TorusShape.java` — A filled or hollow ring in the XZ plane: a tube 2r + 1 blocks thick around a centre line of the major radius.

## core/logic/src/main/java/dev/buildpali/core/logic/shape/maze

Builds maze layouts and translates them into block placements.

- `BSPDungeonCarver.java` — Room and corridor carving helper for BSPDungeonMaze.
- `BSPDungeonMaze.java` — Optimized BSP (Binary Space Partitioning) Dungeon Generator.
- `EllerMazeStrategy.java` — Eller's Algorithm Maze Strategy.
- `GrowingTreeStrategy.java` — Growing Tree Maze Strategy.
- `KruskalMazeStrategy.java` — Kruskal's Algorithm Maze Strategy.
- `MazeAlgorithm.java` — Interface for maze generation algorithms.
- `MazeAlgorithmFactory.java` — Factory for selecting maze generation algorithms based on RoomSizeSpec.
- `MazeAlgorithmKind.java` — The maze algorithm set (algo=): each algorithm's word, and whether it works on any cell graph (rings, cut shapes) or needs a full grid of rows, so the command, GUI and engine read one list.
- `MazeBuilder.java` — One maze from the /bp edit maze options, worked out without touching the world: the command builds with it and so does the GUI's preview, so with the same options, seed, selection and aim the preview is the maze.
- `MazeCarvers.java` — The carvers every maze graph is carved with (MazeGraph: rings, a grid cut to a selection, levels): each makes a spanning tree - every cell reachable from every other by exactly one way.
- `MazeEntrances.java` — Where a maze opens: -e .
- `MazeGraph.java` — Cells and which share a wall: what the carvers in PolarMaze#carve need, whatever the cells look like (rings, or a grid cut to a selection's shape).
- `MazeLevels.java` — A maze in several levels (-l): the selection's height split into floors, each a copy of the same floor plan.
- `MazeOptionNames.java` — The maze command's option names and the engine letter each stands for, kept in one table so the command and the GUI that writes maze lines agree on them.
- `MazePaths.java` — Walking a carved maze's graph: loops added to dead ends, and how far every room is from one.
- `MazeStrategy.java` — Strategy interface for maze generation algorithms.
- `MazeStrategyFactory.java` — Picks the grid strategy for a maze algorithm word (MazeAlgorithmKind); the backtracker for anything that is not a grid algorithm, so a box maze always gets a strategy.
- `MazeStyle.java` — How a maze's openings look, the same for every shape: how wide doorways and passages between rooms are (-w; default 2, never wider than the room, and at least 2 on a curve where a 1-wide cut can come out as a staircas...
- `MazeUtils.java` — Utility class for common maze generation operations.
- `PolarColumn.java` — What one block column is.
- `PolarCut.java` — The cells region leaves whole and the columns drawn round the gap, worked out once over the box: which cell owns each column, the cells kept, and the left-out cells' columns within a cell's width of a kept cell, drawn...
- `PolarDrawing.java` — Draws the carved grid into columns.
- `PolarLayout.java` — Where the rings sit in the box: the centre point (block-corner coordinates), the angle the sweep starts at (0 = +x, π/2 = +z) and the radius the maze may use.
- `PolarMaze.java` — A maze on rings instead of rows: a full round, a half round or a quarter round, fitted into the selection.
- `PrimsMazeStrategy.java` — Prim's Algorithm Maze Strategy.
- `RecursiveBacktrackerMazeGenerator.java` — Maze generator using the Recursive Backtracker (Depth-First Search) algorithm.
- `RecursiveBacktrackingMaze.java` — Grid-based maze generator that uses pluggable MazeStrategy.
- `RecursiveBacktrackingStrategy.java` — Recursive Backtracking (DFS) Maze Strategy.
- `RecursiveDivisionStrategy.java` — Recursive Division Maze Strategy.
- `RegionMaze.java` — A box-style maze cut to the selection's own shape (cylinder, ellipsoid, polygon, ...): the usual grid of cells (room wide rooms with wall thick walls between), centred on the selection's box, keeping only the cells wh...
- `RoomSizeSpec.java` — Parses and holds room size specifications for maze generation.
- `SmartEntryDetector.java` — Detects and manages multiple entry/exit points for maze generation.
- `UltimateMazeGenerator.java` — Ultimate Maze Generator that unifies Classic Grid Mazes and Dungeon layouts.

## core/logic/src/main/java/dev/buildpali/core/logic/texture

Measures what a block face looks like from its picture, without the game: the client hands in the face's pixels (from the loaded resource pack) and keeps the results per block state and face.

- `CoreTexturePaletteQuery.java` — Pure Java 8 implementation of TexturePaletteQuery utilizing BlockColorTable and Oklab.
- `FaceFeatures.java` — What one block face looks like, measured from its picture (see TextureFeatures).
- `FaceOrientation.java` — Which way each rung of a ladder should face, when a rung can be placed turned (glazed terracotta's picture turns with its facing): the rungs follow each other along toward on the face that shows, so rung k's edge on t...
- `GradientLadder.java` — A ladder of blocks from one block to another in a set number of rungs, each step as small as the blocks at hand allow.
- `NameAnalogy.java` — The palette replace's name analogy: when the anchor changes within its family — the same name but one run of words (red_concrete to blue_concrete: red to blue; oak_planks to spruce_planks) — the same words are changed...
- `PaletteShift.java` — The palette replace's suggestion: when one block of a build becomes another (the anchor, stone to deepslate), each other block moves the same way, and the nearest candidate to that is suggested.
- `SideKinds.java` — How a block's four side faces relate, from their pictures (sides given as north, east, south, west, as seen from outside): Kind#SAME: one picture all round (stone, planks, bookshelf); Kind#TURNED: one picture turned o...
- `TextureFeatures.java` — Measures one block face from its picture.
- `TextureSimilarity.java` — How alike two block faces look, for suggesting blocks.

## core/logic/src/main/java/dev/buildpali/core/logic/type

Registers the built-in types that need core's languages (pattern, mask) or game words (player) into the one type registry of dev.buildpali.api.type.

- `Axis.java` — The axis set, used where the sign does not matter (rotation axis, flip, a circle's normal): x y z, and every block direction word, which means its axis (north = z).
- `BuiltinTypes.java` — The types BuildPali ships beyond the basic ones, registered once into the shared registry so every reader sees the same set; only types the command designs keep are here (the direction, axis, point, and keyword sets).
- `Direction.java` — The direction set: the six block directions, me, and the four that go by the player's facing, used where the sign matters (move, stack, expand, shape facing); #resolve is the one place those become a block direction.
- `Keyword.java` — One word of a closed keyword set (a direction, an axis): its canonical word and the language key and icon id every surface shows, so commands, GUI, aliases and AI read one definition.
- `KeywordSet.java` — A closed keyword set as a registry type: the words of an enum of Keywords (any case) plus extra words that mean one of them, read as the enum constant; other words for them come from the alias packs' word aliases (n =...

## core/logic/src/main/java/dev/buildpali/core/logic/util

Provides supporting operations shared across this module.

- `ExpressionEvaluator.java` — Utility evaluator for constant scalar math expressions (e.g.
- `HeldInOrder.java` — Keeps what a player asks next waiting, in order, while the answer it may build on is still being worked out.
- `InputDepth.java` — Refuses typed text nested so deep that reading it would run out of stack: the parsers call themselves for each level, and a stack overflow on the server thread stops the server, not only the command.
- `Lz4BlockCodec.java` — Compresses internal runtime data (undo batches, clipboard swap) with a dependency-free LZ4, plus fast byte buffers.
- `NewestOnly.java` — Work beside the server of which only the newest counts: for each key one runs at a time, a newer one tells it to stop and takes its place, and the ones between are never begun.
- `ThumbnailRaytracer.java` — Renders the preview thumbnails of blueprints and voxel objects by tracing parallel rays through their block grid.
- `ThumbnailShading.java` — Computes voxel ambient occlusion, face UVs, translucent boundary culling, and premultiplied ABGR blending for thumbnails.

## core/logic/src/main/resources/META-INF/services

- `dev.buildpali.api.materials.LegacyMappingStore` — Java ServiceLoader registration: names the implementation a logic module offers for the interface in the file name.

## core/logic/src/main/resources/dev/buildpali/core/logic/edit

- `vanilla_block_colors.txt` — Representative colour per vanilla block, for colour patterns when the client has not sent its pack's colours.

## core/logic/src/main/resources/legacy-mappings

- `index.txt` — Lists the legacy block-id mapping files the module ships, for the loader that reads them in order.
- `legacy_1_12.json` — Maps block ids of an old Minecraft version (in the file name) to 1.21.1 block states, for importing old schematics.
- `legacy_1_7.json` — Maps block ids of an old Minecraft version (in the file name) to 1.21.1 block states, for importing old schematics.
- `placeholder_0_255.json` — Fallback mapping of numeric block ids 0-255 used when no versioned legacy mapping matches.

## core/logic/src/main/resources/presets

- `short_names.json` — Preset packs that ship inside the mod and start enabled (the short category names under /bp).
- `we_compat.json` — Preset packs that ship inside the mod and start enabled (the short category names under /bp).

## core/logic/src/packedTest/java/dev/buildpali/core/logic/clipboard/schematic

Regression tests for core logic clipboard schematic behavior.

- `BlockEntityTransformerTest.java` — Checks that rotating raw schematic block entities remaps chest slots and turns signs' rotation and position.

## core/logic/src/packedTest/java/dev/buildpali/core/logic/edit/operation

Regression tests for core logic edit operation behavior.

- `BatchQueuePackedTest.java` — Checks that the batch queue writes every block of a submitted batch and reports them all as successes.

## core/logic/src/test/java/dev/buildpali/core/logic/analysis

- `MaterialClassifierHierarchyTest.java` — Pins the role, family and subtype the material classifier gives known blocks, and its per-layer block counts.

## core/logic/src/test/java/dev/buildpali/core/logic/analysis/redstone

- `RedstoneCircuitAnalyzerTest.java` — Pins the redstone analyzer's counts, compactness score, summary and hints for a small circuit.

## core/logic/src/test/java/dev/buildpali/core/logic/benchmark

- `BenchmarkHarnessTest.java` — Times legacy versus BuildPali hot paths (hashing, parsing, random, loops, engine) and prints the numbers; asserts nothing.

## core/logic/src/test/java/dev/buildpali/core/logic/blockentity

Regression tests for the block-entity write policy.

- `BlockEntityPolicyTest.java` — Pins the block-entity policy: the type and key allow list, the value checks inside allowed keys, and the actors.

## core/logic/src/test/java/dev/buildpali/core/logic/brush

Regression tests for core logic brush behavior.

- `AirIdTest.java` — Brushes tested id.contains("air"), which took every *_stairs block for air.
- `BrushSystemTest.java` — Unit tests for the Brush System.
- `BrushTransformTest.java` — FastAsyncWorldEdit's /transform and //gtransform: where a written block really goes.
- `CatenaryBrushTest.java` — FastAsyncWorldEdit's catenary brush: the rope's curve and the blocks it fills.
- `ForestSpacingTest.java` — Verifies ForestSpacing fixed/auto distance rules and weighted species parsing/selection.
- `GravityBrushTest.java` — The gravity brush used to only say it ran; its blocks now fall.
- `HeightmapBrushTest.java` — The heightmap brush on a grass-over-dirt floor in a small fake world.
- `ImageBrushTest.java` — FastAsyncWorldEdit's image brush: a picture painted onto the ground.
- `MorphBrushTest.java` — Morph, erode and fillgaps on a cube of stone in a small fake world.
- `RaiseBrushTest.java` — Pins what the raise and lower brushes do to uneven ground, so moving them onto the shared terrain operation (COMMAND_STRUCTURE_DESIGN 2.9) cannot change a brush stroke.
- `ScriptBrushWorldTest.java` — Proves the script brush's is() reads the world around the clicked block, and reads it as it was before the stroke (a block the stroke places does not change what the rest of the stroke sees).
- `ShatterBrushTest.java` — FastAsyncWorldEdit's shatter brush: cracks between fragments.
- `SmoothBrushTest.java` — Checks one click of the smooth brush on a hill: a lone bump goes, the hill keeps its volume and height (the old brush rounded every average down and lowered the ground on each click), and grass stays a single layer on...
- `SplineBrushTest.java` — FastAsyncWorldEdit's spline brush: shapes traced from a click, joined by curves through matching points.
- `SurfaceSplineBrushTest.java` — FastAsyncWorldEdit's surfacespline brush: a path that lies on the ground.
- `SweepPathTest.java` — The sweep brush's copies: places along the curve and its heading there.
- `TerrainBrushPinTest.java` — Pins what the terrain brushes do to rough ground (random ones with a fixed seed), so moving them onto the shared terrain operations (COMMAND_STRUCTURE_DESIGN 2.9) cannot change a brush stroke.

## core/logic/src/test/java/dev/buildpali/core/logic/clipboard

Regression tests for core logic clipboard behavior.

- `BlockStateRegistryTest.java` — Unit tests for BlockStateRegistry.
- `ClipboardDenseBoxTest.java` — Pins that a clipboard with a dense box holds the same cells as one without, and the section walk visits each once.
- `ClipboardImplTest.java` — Unit tests for ClipboardImpl.
- `EntityFilterTest.java` — Verifies EntityFilter parsing, decoration matching, and three-state cycling.
- `PalettedBlockStorageTest.java` — Unit tests for PalettedBlockStorage.
- `ReceivedClipboardsTest.java` — Verifies ReceivedClipboards keeps shared snapshots newest-first in an isolated bounded inbox.

## core/logic/src/test/java/dev/buildpali/core/logic/clipboard/transform

Regression tests for core logic clipboard transform behavior.

- `ClipboardAxisRotationTest.java` — Rotation about X and Z: cells, sizes and block states, each a quarter turn of its own plane as the Y turn is.
- `ClipboardFreeRotationTest.java` — Rotation by any angle: three shears move each block to exactly one cell, undone by the opposite turn; states take the nearest quarter turn.
- `ClipboardTransformTest.java` — Unit tests for ClipboardTransform (rotate, flip).
- `PasteStampTest.java` — Checks first contact, support materials, repeatable stamp choices and the editor's paste packet.

## core/logic/src/test/java/dev/buildpali/core/logic/command

- `OutputPolicyTest.java` — Verifies OutputPolicy defaults, parsing, alias expansion thresholds, coalescing windows, and chat milestones.
- `RateEstimatorTest.java` — A job's write rate for its ETA: measured from its writes, never guessed.

## core/logic/src/test/java/dev/buildpali/core/logic/command/alias

- `AliasArgsTest.java` — The one place alias arguments are filled: what each way of calling an alias now gets.
- `AliasStoreTest.java` — Publishing as a mark, the one lookup order, and the save file that brings aliases back after a restart.
- `CommandAliasRegistryTest.java` — Pins that a player's own alias overrides a preset alias for that player only, and that preset JSON files load as aliases.

## core/logic/src/test/java/dev/buildpali/core/logic/command/form

- `CommandGrammarTest.java` — Checks the typed-line reading and the GBNF and JSON schema made from it.
- `CommandValidationTest.java` — Verifies CommandValidation diagnostic formatting, and plans: their variables, formulas and the places in their steps.

## core/logic/src/test/java/dev/buildpali/core/logic/command/macro

- `MacroStepTest.java` — Pins how a macro's line is read and written, and that moving one keeps the others in order.

## core/logic/src/test/java/dev/buildpali/core/logic/command/syntax

- `BoxOptionTest.java` — Unit tests for BoxOption parsing and syntax rejection.
- `BrushCommandTextTest.java` — Command brush texts: the point and radius go in with a $, and what cannot be filled is refused when the brush is bound.
- `CommandOptionsTest.java` — Proves options read the same in any order or bundle, flags mean one thing everywhere, and player flags cannot take a built-in letter.
- `CommandTreeLintTest.java` — Proves each command tree rule catches its own kind of break and leaves a clean tree alone.
- `CommandVariablesTest.java` — Variables in a whole /bp line: filled in every word once, one word each, stored texts kept, names completed.
- `PosOptionTest.java` — Unit tests for PosOption coordinate parsing and syntax rejection.
- `ValueListFilesTest.java` — list(name): a file's lines in order where a range goes, its columns, and nothing outside the one folder.
- `ValueTemplateTest.java` — Proves the template layer fills names, parts, ranges and $calc as the symbol table says, refuses the rest at its place, and never calculates outside $calc, reads a value again, loops, or runs anything.

## core/logic/src/test/java/dev/buildpali/core/logic/command/worldedit

- `CommandCaseTest.java` — Which parts of a command WorldEditCommands reads case-insensitively: command words and block ids do, block-entity SNBT and quoted text keep their case (CMD-PERM-05: set with NBT reaches the block-entity policy).
- `CommandSeedTest.java` — A command's seed= gives its random patterns their seed, so the same seed repeats a result; without one each command draws its own, which WorldEditCommands#seed() reports for a record to keep.
- `SelectionAndEnvCommandsTest.java` — Selection info (SEL-04), region (REG-03), history (HIS-02), environment (UT-05) and calc (UT-07) commands run through WorldEditCommands against an in-memory world, plus BatchProcessor.

## core/logic/src/test/java/dev/buildpali/core/logic/command/worldedit/selection

- `CavesAndOreCommandTest.java` — Checks that edit caves carves more as its density rises and repeats with a seed, and what ore and pyramid lines accept.
- `DeformSelectionCommandTest.java` — Tests DeformSelectionCommand option headers (raw=true, origin=true) and verifies that legacy inline -r / -o flags are no longer parsed as deform flags.
- `FloraSelectionCommandTest.java` — //flora was routed to an engine command that didn't exist; this is WorldEdit's.
- `MazeSelectionCommandTest.java` — The maze command line: options in any order, block places with negative coordinates, the aim point last.
- `RandomFillStreamerTest.java` — Verifies RandomFillStreamer: a column holds every cell of the box inside it in the sequential path's order, each with the block RandomPattern#apply picks there, and only distinct fixed blocks are streamed.

## core/logic/src/test/java/dev/buildpali/core/logic/edit

- `BlockColorTableTest.java` — Pins the block colour table's text form and that a resource-pack table sent by one player recolours only their picks.
- `ConnectedSelectorOptionsTest.java` — The magic select's options: what it compares, how far a join reaches, surface only, up or down only.
- `ImagePaletteTest.java` — Pictures made of blocks: a colour's nearest concrete, wool or terracotta.
- `MaskPatternSyntaxTest.java` — WorldEdit's mask and pattern syntax through BP's parsers, on a small fake world.
- `NoiseKindTest.java` — Checks that the height-field noise kinds come from one set and that the command and the brush sample the same field.
- `OklabTest.java` — Pins the Oklab conversion against published values and the hue-first block picking that colour patterns rely on.
- `PaletteMaskTest.java` — A palette takes masks that ask for the block alone and refuses the ones that need a cell, a world, a selection or a player.
- `RevolveMathTest.java` — Verifies RevolveMath radial angles, coordinate rotation, radial sampling distance, and quarter-turn snapping.
- `SelectionRefineTest.java` — Reshaping a selection: grow, shrink, smooth, distort, bounding box, convex hull.
- `SnowSmootherTest.java` — Snowsmooth on a small fake world: a stone floor, snow layers on it.
- `UserFunctionsTest.java` — Exercises user function signatures, lexical binding and failed reloads through both parsers.
- `WorldEditNotationTest.java` — The pattern and mask forms the public WorldEdit and FastAsyncWorldEdit guides list, as BuildPali's aliases take them: each gives the native form next to it, and that form is one the native parser reads.

## core/logic/src/test/java/dev/buildpali/core/logic/edit/light

- `LightCoverTest.java` — Light placement on fixed shapes: fewest sources where the optimum is known, every target lit, the game's light rule.

## core/logic/src/test/java/dev/buildpali/core/logic/edit/mask

Regression tests for core logic edit mask behavior.

- `ExpressionWorldFunctionsTest.java` — Proves the expression functions that read the world (is()) and the noise functions: is() reads the block at an offset through the mask parser, refuses where there is no world, and a mask that uses it passes everything...
- `FaweMaskSyntaxTest.java` — FastAsyncWorldEdit's extra masks, on small made-up worlds.
- `InputExceptionKeysTest.java` — Refused input carries a lang key the player's language can show, and keeps its English message for logs.
- `MaskCellsTest.java` — Every mask function against one small ground: which cells it takes, drawn by hand from what the help says about it (help.syntax.mask.*), never copied from the code's answer.
- `MaskCombinationTest.java` — What masks give together, on the ground of MaskCellsTest: the signs as set arithmetic, one function inside another, WorldEdit's spellings next to ours, and one parsed mask used by many threads or bound again.
- `MaskCompletionTest.java` — Checks that mask completion starts a word after operators and brackets, and offers functions as the parser reads them.
- `MaskTest.java` — Unit tests for the Mask system.

## core/logic/src/test/java/dev/buildpali/core/logic/edit/operation

Regression tests for core logic edit operation behavior.

- `BatchQueueCoalesceAndCancelTest.java` — Verifies property-preserving box coalescing, non-negative activeCount cancellation, and 64-bit cuboid volume math.
- `BatchQueuePackedTest.java` — Pins that the batch queue places every block of a submitted batch through the packed path and reports no failures.
- `BatchQueuePumpTimingTest.java` — Checks when the batch pump writes: a batch handed over from another thread is written by a server task as soon as the server can run one, not only at the next tick end, and the pump still runs once however many ways i...
- `BlockLimitTest.java` — An edit over its player's block limit writes nothing, whichever way its blocks come in; one at the limit is whole.
- `BoxFillFastPathTest.java` — Verifies the box-by-single-block fast path: chunk-and-section slicing, direct dispatch through BulkBlockWriter#fillBoxBulk, full undo history recording, fallbacks, and cancellation.
- `BrightnessEditTest.java` — An edit that places lamps where it is dark takes the cells that were dark before it, not those its own lamps left dark.
- `ChunkUpdatePacerTest.java` — Verifies ClientUpdateBudget limits and ChunkUpdatePacer closest-first ordering, per-tick chunk/byte caps, light-busy deferral with bounded wait, and unwatched chunk dropping.
- `ClientUpdateBudgetTest.java` — Checks that edit resends follow the slowest client's reported chunk rate within the floor and the ceiling.
- `CompressedBatchOperationTest.java` — Pins that compressed batches decode losslessly, keeping block properties and extreme coordinates, at over 20x on a cuboid.
- `EndedEditTest.java` — An edit cancelled at any point leaves the world and the history as they were; a stopped one keeps what it wrote as one step.
- `ExactPatternTest.java` — Proves exact(...) gives every entry its exact number of cells, whatever order the cells come in and whatever masks leave out.
- `HistoryAwareBatchQueueEditEventsTest.java` — An edit's ID is fixed when its job starts writing and kept in history, and the queue says when that edit started and how it ended, so a caller can wait for its own edit by ID and an undo can name what it reverted.
- `HistoryAwareBatchQueueSplitTest.java` — History has to hear every block of an edit, or its undo leaves the rest standing: the parts of a batch bigger than one of the queue's micro-batches (8192 blocks), and every batch of an edit the session sent in several...
- `NeighbourReadOrderTest.java` — An edit whose mask or pattern reads neighbouring cells gives the same result in any processing order, even past the session's 50,000-cell flush, and composite masks keep the read distance of their parts.
- `OffThreadSectionPrepareTest.java` — Verifies off-thread BulkBlockWriter#prepareBulk dispatch in BatchQueueImpl, mixed-section compressed history routing through HistoryAwareBatchQueue, and EditEvents#sectionReplaced notifications.
- `PackByChunkTest.java` — An edit's changes packed per chunk as the queue runs them.
- `SectionHaloEditTest.java` — Verifies chunk-column section-halo streaming parity, box-fill coalescing, border eviction, fallback, and column commands.
- `SectionRunsTest.java` — A section's blocks reach a bulk writer in one run, so the writer can replace a section an edit fills whole: a set walks its box a section at a time, a full buffer keeps its last section back for the rest of it, a chun...
- `TickBudgetTrackerTest.java` — Verifies remaining-tick-time budgeting, minimum floor, vanilla backlog yielding, and rolling overhead clamping.
- `UnknownPaletteIdTest.java` — A block id the palette does not know is counted as failed and writes nothing (it used to write air).

## core/logic/src/test/java/dev/buildpali/core/logic/edit/paint

- `BlockPictureTest.java` — Checks that a picture in blocks keeps its colours on average, comes out the same each time, and scales cleanly.
- `DitherTest.java` — Dither thresholds are even on a floor and on both walls, and the chosen cells touch less than random ones do.
- `MapArtTest.java` — Checks the map colours a picture may use and that the heights chosen give every cell the shade it asked for.
- `SurfacePaintTest.java` — Surface painting is deterministic, seamless across strokes and physical, and its blue-noise dither beats plain rounding on banding, terrace-edge alignment and colour error (SURFACE_PAINT_DESIGN, 검증).

## core/logic/src/test/java/dev/buildpali/core/logic/edit/pattern

Regression tests for core logic edit pattern behavior.

- `ColorPatternTest.java` — FastAsyncWorldEdit's #color pattern, and //gtexture narrowing what it picks from.
- `FawePatternSyntaxTest.java` — FastAsyncWorldEdit's extra patterns, on a small made-up world.
- `GradientPatternTest.java` — #gradient: equal bands of its list across the selection box, an axis range or out from the centre.
- `HeightPatternTest.java` — height(): each band's pattern at the Y it covers, ends included, first band wins, other heights left alone.
- `NbtFunctionsTest.java` — Proves nbt(...) and sign(...) fill their quoted template per value, become list entries, and refuse what cannot be data.
- `PatternCellsTest.java` — Every pattern function on one small ground: what stands there after the edit, drawn by hand from what the help says about it (help.syntax.pattern.*), never copied from the code's answer; for the random ones, their sha...
- `PatternCompletionTest.java` — Checks where pattern completion types and that it offers only the canonical weighted form for a number.
- `PatternDeterminismTest.java` — Random patterns pick from the cell's position and the seed: the same seed repeats a result, and threads or the order cells are processed in do not change it.
- `PickPatternTest.java` — Proves pick() chooses one entry by weight for a whole edit, repeats it for the same seed, and prints what it parses.
- `PlacedLeavesTest.java` — Leaves an edit places do not wither, unless natural ones were asked for or the pattern keeps the state there was.
- `PositionChoicesTest.java` — Proves pick(...) in an entity's options depends only on the seed, the place and the option, and which seed a command reports.
- `SingleBlockPatternTest.java` — Unit tests for SingleBlockPattern.
- `SpacedPatternTest.java` — spaced(): no two chosen cells nearer than the distance, no large hole, the same cells from any order.

## core/logic/src/test/java/dev/buildpali/core/logic/edit/remap

Regression tests for core logic edit remap behavior.

- `MaterialRemapperAdvancedTest.java` — Advanced integration tests for MaterialRemapper (tokens, colors, mods, namespaces).
- `MaterialRemapperTest.java` — Unit tests for MaterialRemapper.

## core/logic/src/test/java/dev/buildpali/core/logic/edit/terrain

- `GroundColumnTest.java` — What counts as ground and where a column's ground is found.
- `PathRibbonTest.java` — The columns of a flat path: the strip looked at is enough, and a path too large is given up.
- `PathSurfaceTest.java` — The flat path: how wide it is along a curve, what it does on the ground, and the curve it is laid along.
- `SmoothTopTest.java` — Which block ends a column of a sloping surface.
- `SmoothingFieldParallelTest.java` — Checks that the smoothing field's sweeps give bit-identical results on one core and on all cores, so spreading them out never changes which blocks a smooth moves.
- `SurfaceSmoothingTest.java` — Checks surface smoothing on the defects it is for (lone bumps and pits, rough slopes) and on what it must keep: flat ground, round shapes, box edges, thin walls and pillars, volume, block entities, fluids and ground l...
- `TerrainOperationsTest.java` — Checks the terrain operations over a selection's box: the whole height searched, the edge fade, and each result.
- `TerrainRaiseTest.java` — Checks the raise operation over a selection's box: even strength, the edge fade, and the full height searched.
- `TerrainSlopeTest.java` — The slope between two points, on a small world of stone with dirt and grass on it.

## core/logic/src/test/java/dev/buildpali/core/logic/expression

- `CompiledExpressionTest.java` — Proves the compiled formula gives what the per-cell reader (InterpretedExpression) gave, results and refusals, also when threads share it, and that a formula stays one expression: no loops, assignments, recursion or c...
- `DeformExpressionTest.java` — WorldEdit's deform statements over BuildPali's expression parser.
- `ExpressionParserTest.java` — Pins expression operator precedence (comparisons bind tighter than &&, && tighter than ||) and the angle units.
- `InterpretedExpression.java` — The evaluator that read the text again for every cell, kept only as the reference CompiledExpression is compared with.

## core/logic/src/test/java/dev/buildpali/core/logic/generator/tree

- `TreeShapeGeneratorTest.java` — TreeShapeGenerator 의 결정성(determinism) 및 형태 검증.
- `TreeWoodsTest.java` — Checks that a wood is a block name with both a log and leaves, from any namespace, and nothing else.

## core/logic/src/test/java/dev/buildpali/core/logic/history

Regression tests for core logic history behavior.

- `BinaryChangeSetCodecTest.java` — Verifies lossless binary round-trip of compressed sections, sparse cells, properties, dataKey SNBT, and entities.
- `BlockChangeTableTest.java` — An edit's history packed into arrays, read as the map its users know, undone in runs.
- `ChangeSetImplTest.java` — Pins that a change set grows its affected region to every recorded block and keeps entity changes beside block changes.
- `CrossSourceUndoTest.java` — Pins undo and redo across players editing the same cells: an undo takes back only its own edit, a redo is a new edit.
- `EditSessionImplTest.java` — Pins that an edit session refuses changes before begin() and hands committed changes on to its change set.
- `HistoryDimensionTest.java` — An undo goes to the world the edit was made in, and an edit whose saved history is broken is refused, not skipped.
- `HistoryDuringUndoTest.java` — While a worker undoes a large edit the server thread can read that player's history and add to it without waiting, and nothing added is lost.
- `HistoryServiceImplTest.java` — Pins per-player undo/redo stacks, compound groups undone as one step, and the data a selective job rollback reads.
- `HistoryStorageModeTest.java` — Verifies MEMORY, HYBRID, and DISK history modes, async spillover, sphere culling, and file cleanup.
- `KeptHistoryTest.java` — Undo over a restart: the steps come back, go only over blocks that are still theirs, and survive a stop at any moment with a world that was saved whole, not at all or in part.
- `RollbackPlanTest.java` — A rollback leaves the world as if the player's edits had never been made, and refuses or stops instead of taking all the memory.
- `SameBlockUndoTest.java` — Cells a player set to the block another player had put there are theirs too: every order of undoing leaves each cell to the newest edit still in the world.
- `SectionHistoryTest.java` — Pins compressed section snapshots, hybrid per-cell/section history tracking, and optimistic whole-section undo/redo with automatic per-cell fallback when a section changes externally.
- `SnapshotSelectionTest.java` — WorldEdit's /snap use, sel, before, after and /tz over BuildPali's named snapshots.

## core/logic/src/test/java/dev/buildpali/core/logic/materials

- `LegacyIdMetaMapperTest.java` — Pins how legacy numeric id:meta strings map to modern block ids, and what the reject and fallback policies do with unknowns.

## core/logic/src/test/java/dev/buildpali/core/logic/network

- `ProtectionPreviewLimitTest.java` — A changed client cannot make the server ask claim mods all day; the editor's own looks are never dropped.
- `RateLimiterTest.java` — A flood gets the burst and then the rate, whatever it sends; a normal sender is never refused.

## core/logic/src/test/java/dev/buildpali/core/logic/object

- `ObjectFilterTest.java` — Which objects a type word means: trees somebody built and guesses are never taken unasked.
- `ObjectHierarchyTreeTest.java` — Checks hierarchical object group operations: nesting, cycle rejection, promotion on delete, single-owner assignment, and JSON round trips.
- `PlacementBatchTest.java` — Objects moved together do not eat each other: a row steps along by one and the world holds the row, one further on.
- `ShapeObjectRecipeTest.java` — Pins shape objects (CMD-OBJECT-19..21): a turned, scaled or mirrored shape object equals a freshly generated shape, and the recipe survives the archive.
- `TreeSpeciesTest.java` — A species is found by its block names, mods' included, and keeps log directions and leaf states.
- `VoxelObjectArchiveCodecTest.java` — Pins that object archives round-trip hierarchy, recipes and entities, store shared assets once, and bake like the baker.
- `VoxelObjectBakerTest.java` — Pins the bake rule's guarantees: shear turns keep every block exactly once, undo exactly, centre even widths, and keep data.
- `VoxelObjectModifierTest.java` — Pins that object placement edits only change the transform (source untouched, world re-baked) and source edits change blocks.
- `VoxelObjectPlacementTest.java` — Pins that a re-bake writes only changed cells, gives the ground back where the object leaves, and absorbs or refuses drift.
- `VoxelObjectTest.java` — Pins that extracting an object centres its pivot and baking it back after an offset puts each block at the moved spot.

## core/logic/src/test/java/dev/buildpali/core/logic/object/classify

- `Designs.java` — Draws the things people build for the evaluation scenes: houses, towers, props, redstone and hand-built trees.
- `ObjectClassifierScoreTest.java` — Scores the classifier on the evaluation scenes against grouping by contact alone, and holds it to what it reached.
- `RuleObjectClassifierTest.java` — What the rules make of single cases: ground, touching trees, hand-built trees, hedges, posts, floating land, mod blocks.
- `SceneScore.java` — How well a scan agrees with a labelled scene: trees found, leaves on the wrong tree, trees merged, buildings mixed in.
- `Scenes.java` — Builds the evaluation scenes: vanilla trees set close together as forests, with wooden buildings among them, and for every block which thing it belongs to.
- `Settlements.java` — Lays designs out as villages in a wood: rows of them with trees between and a path along each row.

## core/logic/src/test/java/dev/buildpali/core/logic/palette

- `GlobalBlockPaletteTest.java` — The palette hands every later placement the first Block registered for a key, so the key decides whose data a placed block gets.

## core/logic/src/test/java/dev/buildpali/core/logic/permission

Regression tests for core logic permission behavior.

- `GroupLimitsTest.java` — Verifies GroupLimits resolution rules for server-wide defaults, single groups, and overlapping groups.
- `PermissionMapperTest.java` — Pins that permissions.csv maps command paths to permission nodes, a missing file maps nothing, and checks use the node.

## core/logic/src/test/java/dev/buildpali/core/logic/physics

- `BuildPhysicsTest.java` — Checks the build physics checks on fixed shapes: walking over a dome, closed and leaking shells, bowls, and sand.

## core/logic/src/test/java/dev/buildpali/core/logic/pos

Regression tests for core logic pos behavior.

- `RegionTest.java` — Checks that a cuboid Region normalizes its corners and answers size, contains and intersects correctly.

## core/logic/src/test/java/dev/buildpali/core/logic/preset

- `PresetPackManagerTest.java` — Pins that preset pack imports refuse silent overwrites, keep enable state across reloads, and read alias export files.

## core/logic/src/test/java/dev/buildpali/core/logic/protection

- `LandProtectionGuardTest.java` — Pins that an edit skips blocks in protected land and leaves them out of undo, so undo cannot write into claims.

## core/logic/src/test/java/dev/buildpali/core/logic/selection

- `DirectionalOffsetTest.java` — Verifies DirectionalOffset parsing for named directional expansions and horizontal/vertical sides.
- `LoadedCellsTest.java` — Looking at a large, mostly empty selection reads what is there and nothing else.

## core/logic/src/test/java/dev/buildpali/core/logic/shape

- `BlockTextTest.java` — Pins the block font's letter shapes and how text is laid out standing or flat, scaled, and thickened away from the reader.
- `CurveLimitTest.java` — A curve or surface larger than the limit is refused before it is worked out, and one that fits never is.
- `MeshDeformEngineTest.java` — Unit tests for MeshDeformEngine 3D voxel sculpting and heightmap deformation.
- `PolygonRegionTest.java` — Pins that a lasso polygon holds its edges and inside within its Y range, cuts off corners, and needs three points.
- `RoundShapeRuleTest.java` — Checks the one block rule of round shapes: sizes and counts, even widths, closed shells, and smoothness metrics.
- `ShapeTransformTest.java` — Checks that dir= turns a shape's top to the named side without mirroring, and that scale= stretches it without gaps.
- `SurfaceChecks.java` — Surface smoothness checks shared by the round-shape rule tests and the smoothing tests, so both judge a surface the same way: isolated blocks, pits and pimples on the top surface, and columns the solid crosses more th...
- `SurfaceGeneratorTest.java` — Axiom's modelling surfaces through control points.

## core/logic/src/test/java/dev/buildpali/core/logic/shape/maze

Regression tests for core logic shape maze behavior.

- `MazeAlgorithmKindTest.java` — Checks that maze algorithm names come from one set: word aliases read as the canonical one, unknown ones are refused.
- `MazeCutAndPathTest.java` — Round mazes a mask or the selection's shape cuts (rooms left out, the rest sealed), the solution path (-p), and the note when an algorithm asked for could not be used - each against a control.
- `MazeEntrancesTest.java` — Ways in (-e): read from text, placed where asked on round, half, quarter and box mazes, and each one a real way to every room - with a closed maze (-e 0) as the control that nothing gets in otherwise.
- `MazeExtrasTest.java` — Loops (-b), difficulties (-d), the goal (-g), ways in on upper levels and ladders (-c) - each against a control.
- `MazeHeightTest.java` — Pins that a maze's height option counts wall height up from the floor per level and never goes past the selection top.
- `MazeLevelsTest.java` — Mazes in levels: one tree through every level, each slab closed but for the holes the passages up go through, and every room on every level reached from the ground-floor way in - by climbing (the same walk without cli...
- `MazeSeedTest.java` — Checks that a maze's seed= alone decides it: the same seed builds the same maze whatever the fallback seed the command draws, so the GUI preview and a repeated command match (gen.maze_seed_and_doors).
- `MazeStyleTest.java` — The same rules for every shape: how many rooms have a way up (-v), how wide doorways are (-w), a seed rebuilding the same maze (-r), and box mazes sitting in the middle of the selection.
- `PolarMazeTest.java` — Round, half and quarter mazes: the carved graph is a spanning tree, and the blocks drawn from it connect exactly the cells the tree connects - checked by walking the drawn columns, with walls closed (no passage may le...
- `RegionMazeTest.java` — Mazes cut to the selection's shape: every block inside the shape, the kept cells joined by exactly one way, the curved or slanted edge closed except at the ways in - with a closed maze as the control that nothing leak...
- `SmartEntryDetectorTest.java` — Unit tests for SmartEntryDetector.

## core/logic/src/test/java/dev/buildpali/core/logic/texture

- `CoreTexturePaletteQueryTest.java` — Pins that similar-block queries leave out the block asked about and that a gradient runs end to end at the asked length.
- `FaceOrientationTest.java` — Pins that gradient blocks are turned so seams between neighbours stay smooth, choosing the cheapest whole run.
- `GradientLadderTest.java` — Pins how a gradient picks its middle blocks: even colour steps, a matching surface, no visible seams, no dip through grey.
- `NameAnalogyTest.java` — Pins that name analogies swap whole words within a block family and are trusted only when the family's designs look alike.
- `PaletteShiftTest.java` — Pins that shifting a palette by its anchor moves the other blocks by the same lightness, warmth and roughness change.
- `SideKindsTest.java` — Pins how a block's four side pictures are classed as alike, turned, mirrored or mixed, and how small a change still counts.
- `SyntheticTextures.java` — Generated block pictures whose right answers are known by construction, for judging the surface measures without any resource pack: each Kind draws one kind of surface in continuous coordinates (u, v in 0..1, so the s...
- `TextureBenchmarkTest.java` — The surface measure (TextureSimilarity.Mode#TEXTURE) against generated pictures whose answers are known (SyntheticTextures), no resource pack involved: retrieval: of each picture's 5 nearest, how many are of its own k...
- `TextureFeaturesTest.java` — Pins the texture measures (linear-light colour, stripes, seams, borders, edge bands) and that pack resolution does not move them.
- `TextureSimilarityTest.java` — Pins that texture mode matches surfaces whatever their colour, while look mode needs both colour and surface to match.

## core/logic/src/test/java/dev/buildpali/core/logic/type

- `KeywordSetTest.java` — Checks the direction and axis keyword sets: words, word aliases, what each means, suggestions and where me points.
- `TypeRegistryTest.java` — Checks the type registry contract: hierarchy, accepts agreeing with parse, type expressions and refused names.

## core/logic/src/test/java/dev/buildpali/core/logic/util

- `HeldInOrderTest.java` — An edit sent right after a question about the selection is done with the answer, not before it.
- `InputDepthTest.java` — Text nested thousands deep is refused with a message; it used to overflow the stack, which stops the server.
- `Lz4BlockCodecTest.java` — Pins that the LZ4 frame codec round-trips overlapping matches, stores random data raw, and rejects corrupt or cut frames.
- `NewestOnlyTest.java` — A player who asks ten times a second gets the last answer, and the server one piece of work at a time.
- `ThumbnailRaytracerTest.java` — Pins the thumbnail raytracer's face shading, partial shapes, cutout and translucent layers, AO, and best-corner choice.

## core/logic/src/test/resources/object-scenes

- `block-tags.txt` — The vanilla block tags the object classifier reads, one tag a line with its blocks; written by TreeSceneExporter.
- `vanilla-trees.txt` — Trees the game grew (24 kinds, 4 of each) as block lists, for the classifier's evaluation scenes; written by TreeSceneExporter.

## core/mod-fabric-1_21_1

- `README.md` — BuildPali Core
- `build.gradle.kts` — Builds the core Fabric 1.21.1 mod (commands, editing engine, networking) and the run tasks that start every module together.
- `gradle.properties` — ===== BuildPali Core Fabric 1.21.1 (Module Properties) ===== NOTE: minecraft_version, yarn_mappings, loader_version, fabric_version are inherited from root gradle.properties (SSOT)
- `settings.gradle` — This file intentionally left empty.

## core/mod-fabric-1_21_1/src/client/java/dev/buildpali/core/platform/fabric/v1_21_1/client

Connects client-side editing services to the game.

- `BlockColorsPacketSender.java` — Client-side C2S sender for the block colours of the player's pack.
- `BlueprintInstallPacketSender.java` — Client-side C2S sender for Axiom's Clipboard Installation: a blueprint share code the editor found on the OS clipboard.
- `BuildPaliCoreFabricModClient.java` — Client entry point of the core mod: receives the server's editor packets and turns wand clicks into server requests.
- `EditorActionPacketSender.java` — Sends the editor's tool actions to the server as structured packets (no chat commands).
- `EditorView.java` — What the core client hands to the editor: the contents of the server's packets.
- `NbtEditPacketSender.java` — Client-side C2S sender for the NBT editor (read or merge a target's NBT).
- `SculptPacketSender.java` — Client-side packet sender for sculpt/mesh-deform actions.
- `SelectionRenderer.java` — Fallback selection box renderer for the core module.
- `VisualizerClientInit.java` — Holds the client's copy of the selection corners for SelectionRenderer, plus a render hook used only as an entrypoint.

## core/mod-fabric-1_21_1/src/client/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin/client

Client-only game hooks of the core module: how /bp lines look and complete in the game's own command input.

- `ChatVariablesMixin.java` — The chat and command block input: a $name in a /bp line is not marked red where a number, direction or point is due, the arguments after it still complete, and the name itself completes.

## core/mod-fabric-1_21_1/src/client/resources

- `buildpali-core.client.mixins.json` — Mixin configuration of the module: which mixin classes apply on which side.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric

Starts the development game client with the module classpath.

- `LauncherWrapper.java` — Dev-run main class that expands Gradle's pathing jar into the real classpath before starting Fabric's Knot launcher.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1

Initializes the module and connects it to the game.

- `BuildPaliCoreFabricMod.java` — BuildPali Core Fabric Mod Initializer Lightweight mod entry point and system orchestrator.
- `BuildPaliNetworking.java` — Handles C2S and S2C networking packet registration for BuildPali Core.
- `BuildPaliServerLifecycle.java` — What the mod does when the server starts and stops, and the server it runs in.
- `CoreLifecycleBootstrap.java` — Encapsulates mod lifecycle registration (event handlers, commands, server callbacks).
- `LogLevels.java` — BuildPali's log levels by area, set at launch: -Dbuildpali.log=history:trace,edit:debug (*:debug for every BuildPali logger).

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/bench

Opt-in dedicated-server benchmark probes active only when -Dbuildpali.serverBench=true, reporting tick timings, light/queue settle status, GC overhead, and full-box verification for apples-to-apples comparisons.

- `BenchBoxVerifier.java` — Captures baseline box snapshots and verifies full-box block, container, shell, and light accuracy for DedicatedBenchProbe.
- `DedicatedBenchProbe.java` — Opt-in dedicated-server `/bpbench` probe measuring nanosecond edit settle times, tick gaps, GC, and heap allocation.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/client

Connects client-side editing services to the game.

- `BuildPaliCoreFabricModDataGenerator.java` — Fabric data generation entry point listed in fabric.mod.json; it generates nothing because the mod needs no data.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/clipboard

Stores copied blocks and their placement bounds.

- `ClipboardDiskSwap.java` — Handles saving and loading clipboard records to and from compressed disk files.
- `ClipboardManager.java` — Memory-optimized clipboard manager with palette compression and disk swap.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command

Registers and dispatches editor commands.

- `AliasContext.java` — What an alias takes from the game: the $name situation values of the player running it, and the type checks only the game can make (a pattern's blocks, an online player).
- `AliasSuggestions.java` — Suggestions for an alias's arguments, for every place the word at the cursor may go to (AliasArgs#next): a pattern gets block ids and $variables, a player the players online, a number or anything with a default its de...
- `AliasSync.java` — The aliases a player can run, sent to their editor (the command palette lists them with their usage): on join and whenever the aliases are saved (every change saves them).
- `BlockCountEstimator.java` — Estimates block count based on command type and parameters.
- `CommandExecutionHelper.java` — Runs edit commands: checks their mask, holds the ones over the player's limit.
- `CommandRegistryState.java` — Shared state for command registry.
- `CommandServices.java` — Central service locator for command-related services.
- `CommandUtils.java` — Common utility methods for command execution.
- `DynamicRootCommandManager.java` — Manages runtime dynamic root slash commands (/name and //name) on the Brigadier dispatcher.
- `HeldResult.java` — A command's result for /execute store, given when its edit has ended: an edit takes a tick or more, and the game asks for the result at once, before any block has changed.
- `JobEta.java` — How long a player's jobs have left and when the waiting ones should start and end, for /bp system job list and the job monitor.
- `JobFootprint.java` — Where a job may write: a box in one world, or #UNKNOWN (a brush, a paste, a generator - anything whose writes aren't known before it runs).
- `KnownBuilders.java` — Which OwnedBuilders the server knows, who owns each and where it may write now; kept apart from the stand-in player so that it can be asked without a game.
- `LineRuns.java` — Runs the lines one for=(...) line stands for as one edit: all are checked first, and one undo takes all back.
- `LineVariables.java` — Joins CommandVariables to the game: a /bp line is filled with its player's variables before Brigadier reads it, and a line being typed is read and completed with the places still in it.
- `MacroRecorder.java` — Decides which lines a player gives go into the macro they record: every one that does something, once and as it was written.
- `MacroSync.java` — Shows a player's editor the macros they can play: all on join, then each change.
- `ModeRefusal.java` — Says why a /bp line is refused in survival mode; the command tree hides it there, so the game would only call it unknown.
- `NestedCommands.java` — Runs a command from inside another one at once.
- `OwnedBuilder.java` — Builds for a player who let it in, without being one (an outside program): it has a name, a selection, a clipboard and an undo of its own, but no rights of its own.
- `PlayerWorkQueue.java` — A player's edits in the order issued: which may run now beside everyone else's, and how a running one is ended.
- `SchematicManagerState.java` — Manages schematic storage state.
- `ServerBuilder.java` — Who builds when no player does: a command block, a function or the console gets a stand-in, which has a selection, a clipboard and an undo of its own (one for the whole server).

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/argument

Adapts typed editing arguments to the game command dispatcher.

- `ArgumentTypeRegistration.java` — The mod's own argument types, each with the game's type that a client without the mod gets in its place.
- `AxisArgumentType.java` — Brigadier argument type for the axis keyword set (x, y, z, me, or a direction word meaning its axis: north = z), rejecting coordinates and trailing option tokens cleanly so sibling arguments parse without ambiguity.
- `BlockIdArgumentType.java` — Brigadier argument type for block identifiers that supports optional namespaces.
- `DirectionArgumentType.java` — Brigadier argument type accepting cardinal/vertical directions (north, south, east, west, up, down), relative ones (me, forward, back, left, right) and the alias packs' short forms (n, u), rejecting option tokens such...
- `ExpressionArgumentType.java` — Brigadier argument type for mathematical deform/generation expressions.
- `FormReader.java` — The one place that names the registry type of a command argument, and the reader of a parsed command into its standard form (CommandForm); the command list with types (#signatures) and pre-execution validator (#valida...
- `MaskArgumentType.java` — Mask argument: one mask up to the next space outside brackets (#solid&!stone, above(stone)), the slot that matches blocks where a pattern places them, so options can follow it and Tab offers mask functions and blocks.
- `NumberArguments.java` — Number arguments that mean one thing in every command: a height checked against the world the command runs in, and semantic radius bounds (brush, search, workload, stroke) checked against the server's configured EditL...
- `OptionsArgument.java` — Gives a /bp command its options slot ( ): the one way every command reads name=value words and one-letter flags, so options parse, complete and fail the same everywhere.
- `PatternArgumentType.java` — Pattern argument: reads one pattern up to the next space (stone,dirt, weight(80,minecraft:oak_log),glass) and completes it through dev.buildpali.core.platform.fabric.v1_21_1.command.suggestion.PatternSuggestionProvider.
- `PointArgumentType.java` — The one way to name a block position in a command: me where the player stands, aim the block the player looks at, pos1/pos2 the selection corners, or coordinates as Minecraft writes them (x y z, ~ ~1 ~, ^ ^ ^2), all r...
- `RatioArgumentType.java` — A share of something (density, chance, threshold) from 0 to 1 in every command, as in patterns, masks and vanilla's integrity; a percentage out of WorldEdit habit is refused with the number to type instead.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories

Registers editor command families with the game dispatcher.

- `AliasCommands.java` — Alias command registration - /bp custom alias add/list/delete/share/global/root and /bp fallback routing.
- `ArgsCommands.java` — Registers /bp custom arguments, where players and admins add, list and remove the named $variables that commands can use.
- `BrushAdvancedCommands.java` — Registers the less common /bp tool brush subcommands and /bp custom brush saved-recipe management.
- `BrushBindingHelpers.java` — Executors behind the advanced /bp tool brush subcommands: bind special brushes to the held item and save or load named brushes.
- `BrushCommands.java` — Registers the /bp tool brush command tree (shape, terrain, paint and special brushes) and hands the rarer ones to its helper.
- `ClipCommands.java` — Clipboard commands with full argument support.
- `EditCommandExecutors.java` — Execution handlers and coordinate helpers for EditCommands.
- `EditCommands.java` — Edit commands - operations that require a selection.
- `EntityCommands.java` — The /bp entity commands: displays, armor stands and markers placed and edited by command as in the editor.
- `FlagCommands.java` — Registers /bp custom flag, where a player gives a free letter their own meaning (-m = algo=prim shape=circle) for every command's options.
- `GenCommands.java` — Advanced generation commands grouped under /bp generate (heightmap, generate, tree, etc.).
- `HelpCommands.java` — Help as pages at addresses, the words after /bp help: (none): every category, what each holds on hover edit: the category — its groups with every command in them, then the commands no entry describes edit basic: a gro...
- `HelpDefaultCategories.java` — Builds default help categories and command descriptions for BuildPali.
- `HelpDiagnostics.java` — Self-checks for the in-game help: broken flow links between pages, pages without flows, and commands with no description.
- `HelpFlowRegistry.java` — Initializes and registers command workflow relationships (prev, next, related links) for the BuildPali help system.
- `HelpPageFormatter.java` — Draws the in-game /bp help pages in chat: breadcrumbs, clickable command lines, examples, flows and the not-found page.
- `HelpRegistry.java` — Central registry for help data (categories, commands, examples).
- `HelpTreeResolver.java` — Maps a help address to its place in the live command tree, so help pages list the commands and usages that really exist.
- `HistoryCommands.java` — History commands - unified history management for all operations.
- `JobControlCommands.java` — Job control commands - manage async block editing jobs.
- `MacroCommands.java` — /bp custom macro: records the commands a player gives, plays them as one edit, and changes a macro's steps one by one (their order too).
- `ModCommandRegister.java` — Builds the whole /bp command tree by asking each category (selection, edit, clipboard, tool, system, ...) to register under it.
- `NavCommands.java` — Navigation commands - player movement utilities.
- `NearBrushCommands.java` — The near commands for terrain operations that were brushes only (COMMAND_STRUCTURE_DESIGN 2.7): each runs the same brush once at a point (at=, or where the player stands) with a radius, so a player who cannot click -...
- `ObjectCommands.java` — World Objectification commands (/bp object scan, use, target, move, rotate, scale, flip, reset, bake, clone, delete, keep, species, replace, repeat, analyze, info).
- `PresetCommands.java` — Unified preset pack command family (GUI_SCREEN_SPEC.md L37): /bp custom preset list | info | import [overwrite] | export [types...|all] | on | off | delete
- `QueryCommands.java` — Registers /bp query [where ] as a unified read-only query entry point.
- `RootAliasCommands.java` — Root-level aliases dynamically mounted on the Brigadier dispatcher.
- `SchemCommands.java` — Schematic commands.
- `SchemMaterialsExecutor.java` — Runs /bp schematic materials: lists the blocks in the clipboard by count; a file name needs the 3D I/O module.
- `SelCommands.java` — Registers /bp selection: selection modes, expanding and reshaping the selection, and stored regions.
- `ShapeCommands.java` — The shapes of /bp generate (sphere, cylinder, pyramid ...), placed at a point, with full argument support.
- `SysCommands.java` — Registers the /bp system system commands: info, status, config reload, GUI, tutorial and tips, tracing and bridge connection.
- `ToolCommands.java` — Tool commands — bind click tools to the held item (/bp tool bind ...), manage tool/brush bindings, and configure held-item tool and brush settings (size, mask, source, transform, scroll, primary, secondary, apply, ran...
- `UtilCommands.java` — Registers the commands that act around the player (/bp near), on the world (/bp world) and on global masks (/bp mask), plus the player settings and selection counts they share code with (/bp system, /bp selection).
- `UtilSubcommandExecutors.java` — Execution handlers for utility and light commands (gtexture, gsmask, gtransform, dress, state, sign, extinguish, light).
- `VanillaRun.java` — /bp run : a command of the game or another mod, in the player's edit order, with the player's own permissions for it and one undo step for the blocks and entities it changes.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/clip

Copies and pastes blocks and manages clipboard slots.

- `BasicClipboardActionHandler.java` — Handles basic clipboard manipulation and delegations to ShapeCommands.
- `ShareClipboardHandler.java` — Handles sharing the active clipboard between players.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen

Runs procedural geometry generation commands.

- `CurveCommandHandler.java` — Runs /bp generate path: the per-player points, and the Catmull-Rom line and the surface laid through them.
- `GenExecutionHelper.java` — Helper for delegating procedural generation commands to ShapeCommand execution.
- `GenMazeAndShapeCommandHandler.java` — Command registrations for edit maze and generate maze, blob, tree and text: edit maze fills the selection, while generators build at a point.
- `GenPathCommandHandler.java` — Registers /bp generate path: points kept per player, then a line or a surface through them, or through the points given inline with points= (what the GUI path tools send).
- `GenSlopeCommandHandler.java` — /bp generate slope: shapes the ground into a slope between the selection's two corners, or the two points given with points= (what the editor's slope tool sends).
- `GenTerrainCommandHandler.java` — Command registrations for gen heightmap and near biome: terrain made at a point rather than in the selection.
- `GenVanillaStructureCommandHandler.java` — Command registrations and handlers for vanilla structure/feature generation and image placement.
- `MeshDeformCommandHandler.java` — Handles smooth falloff-weighted mesh deformation commands.
- `NearSculptCommandHandler.java` — Registers /bp near sculpt: the mesh deform engine's ops (raise, pinch, carve ...) on the ground around a point.
- `PathLineBuilder.java` — Lays /bp generate path line: round along the curve, or flat with a width of its own, on the ground and smoothed when asked.
- `PlannedEdit.java` — Runs an edit whose changes are worked out first (the slope, the path, a surface) as the player's next job, off the server thread: it reads the world after the edits issued before it, and keeps to the player's masks an...

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/history

Runs history, snapshot and branching actions.

- `HistoryBranchHandler.java` — Handles branch (undo tree) commands: branch listing and switching.
- `HistorySnapshotHandler.java` — Handles snapshot commands: snapshot saving, restoring, listing, and deletion.
- `SelectionHistoryHandler.java` — Handles selection history inspection, undo, redo, and clearing.
- `ToolHistoryHandler.java` — Handles tool and brush history inspection, undo, redo, and clearing.
- `UnifiedHistoryHandler.java` — Handles unified undo, redo, clear all, and summary status.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/object

Subcommand handlers for /bp object command category.

- `ObjectArchiveCommandHandler.java` — Handles /bp object archive save|load|paste|info|list|delete subcommands backed by VoxelObjectArchiveService.
- `ObjectGroupCommandHandler.java` — Runs the object commands that name a type instead of one object: select, delete or keep all trees, buildings and so on.
- `ObjectModificationCommandHandler.java` — Turns object commands into edits of the selected object's transform or source and reports what the re-bake did.
- `ObjectScanCommandHandler.java` — Runs /bp object scan: which area it means, and what the player is told of the objects found.
- `ObjectSelectionCommandHandler.java` — Handles object selection, cycling, targeting, and inspection commands.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/schem

Handlers behind /bp schematic: schematic file save, load, paste, list, delete and share codes, and the multi-schematic pool.

- `SchemIOCommandHandler.java` — Handles schematic file I/O operations (save, load, paste, info, list, delete, move, export, share code), including unified .bpobj object archive operations.
- `SchemPoolCommandHandler.java` — Handles multi-schematic clipboard pool commands: loadall, unload, clear.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor

Executes edit commands against player and world state.

- `BrushApplyExecutor.java` — Applies a BrushTool at an explicit world position, routing the edit through AsyncEditSession so it is batched and undoable.
- `BrushCommandExecutor.java` — Executes brush commands and coordinates player tool bindings.
- `BrushLifecycleHandler.java` — Handles a bound brush after binding: its size and mask (with tool history tracking) and direct application.
- `CircleBrush.java` — FastAsyncWorldEdit's circle brush: a ring of the pattern (a disc with filled) around the clicked block, square to the way you look — a halo, an arch or a portal frame facing you.
- `CommandBrush.java` — FastAsyncWorldEdit's command and scattercommand brushes: each dab runs the brush's commands (;-separated, as the player, with the player's permissions) at the clicked block — or, scattered, at points random ground blo...
- `EditJob.java` — One running edit of a player's work queue, worked out off the server thread: its world, batch queue, progress, pause and cancel, from its start to the one way it ends.
- `FeatureBrush.java` — WorldEdit's feature brush — and, given a tree, its forest brush: a vanilla configured feature tried on the ground of density% of the columns under the brush.
- `ItemUseBrush.java` — WorldEdit's item brushes (//brush apply ...
- `NavCommandExecutor.java` — 플레이어 내비게이션(Jumpto, Thru, Ascend, Descend, Up, Ceil, Unstuck) 명령어 실행기.
- `NavSafetyHelper.java` — 네비게이션 텔레포트 시 안전 착지 위치 및 충돌체 검사 전담 유틸리티.
- `NavThruHandler.java` — 벽 관통(Thru) 광선 추적 및 안전 에어 포켓 탐색 전담 핸들러.
- `NavVerticalHandler.java` — 수직 이동(Ascend, Descend, Up, Ceil) 및 층/천장 탐색 전담 핸들러.
- `ProceduralBrushHandler.java` — Handles creation and binding of advanced/procedural terrain brushes (erosion, gravity, gradient, noise, layer, texture, scatter, etc.).
- `PullBrush.java` — FastAsyncWorldEdit's pull brush: each dab pulls what is under the brush one block toward you — every block of the sphere takes the block one step further away along the line from your eyes — so terrain can be dragged...
- `ScatterClipboardBrush.java` — FastAsyncWorldEdit's populateschematic brush: each dab pastes your clipboard, air left out, on points random ground blocks under the brush at least spacing apart — rocks, bushes or ruins scattered over terrain.
- `SelChunkOperationsHandler.java` — Handles chunk selection, chunk expansion, and chunk inspection commands.
- `SelCommandExecutor.java` — 영역 선택(Selection) 관련 명령어 실행기.
- `SelConnectedHandler.java` — Selects the blocks joined to the one a player looks at, for the command and for the editor's plain magic select.
- `SelGeometryHandler.java` — 구형(Sphere), 원통(Cylinder), 타원체(Ellipsoid) 기하 선택 및 인터랙티브 완드 클릭 모드 전담 핸들러.
- `SelLassoHandler.java` — 2D 다각형 올가미(Lasso), 3D 볼록 껍질(Convex-Hull) 올가미 및 스마트 페이스 탐지 전담 핸들러.
- `SelMaskFilterHandler.java` — Trims a selection to the blocks that match a mask, and builds selections of blocks (freehand paint, lasso runs).
- `SelStorageHandler.java` — 선택 영역 저장/조회/삭제 및 불리언(합집합, 교집합, 차집합) 연산 전담 핸들러.
- `SelTransformHandler.java` — 선택 영역 변형(Expand, Contract, Shift, Inset, Outset, Grow, Fuzzy, Chunk) 전담 핸들러.
- `SessionBrushContext.java` — BrushTool.BrushContext that routes writes through an AsyncEditSession (→ batch queue → HistoryAwareBatchQueue), so brush strokes triggered from the GUI are batched and undoable — unlike the legacy right-click path in...
- `SessionEditRunner.java` — Runs an arbitrary batch of block writes for a player through an AsyncEditSession — i.e.
- `ShapeBiomeGhostHelper.java` — Handles Minecraft-specific biome generation operations and clipboard ghost-block network syncing.
- `ShapeBlockResolver.java` — Resolves block names and legacy ID:meta notations into Fabric Block implementations.
- `ShapeCommandExecutor.java` — Executes shape commands asynchronously with progress tracking.
- `ShapeProgressCoordinator.java` — Coordinates asynchronous job progress, rate-limiting adaptation, actionbar updates, and completion/cancellation lifecycle.
- `StructureBrush.java` — FastAsyncWorldEdit's structure brush: each dab places a vanilla structure (an igloo, a ruined portal, a village ...) as it would start in the clicked block's chunk, through the brush's session and mask — undone like a...
- `SweepBrush.java` — FastAsyncWorldEdit's sweep brush: your clipboard swept along a curve.
- `UtilCommandExecutor.java` — Runs the /bp utility commands (masks, count, drain, fixes, near-player removal, biomes, mob removal, calc) for a player.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/alias

Subcommand execution handlers for alias management and execution.

- `AliasMutationCommandHandler.java` — Handles adding, removing, renaming, clearing, and executing aliases.
- `AliasQueryCommandHandler.java` — Handles listing, inspecting and explaining aliases.
- `AliasSharingCommandHandler.java` — Handles sharing, unsharing, and global publishing of aliases.
- `AliasTransfer.java` — Aliases from one server to another: /bp system alias export gives one line of JSON ({"buildpali_aliases":1,"aliases":{name: template}}) to click and copy, and saves it as a file in config/buildpali/alias_exports; /bp...

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor/util

Runs world analysis and maintenance commands.

- `SelectionCheckHandler.java` — Runs the build physics checks (/bp selection check) on the box around the player's selection and reports them.
- `UtilAnalysisHandler.java` — Handles count and distribution analysis within selections.
- `UtilBiomeHandler.java` — Handles biome related utility commands.
- `UtilEntityCleanupHandler.java` — Handles mob and entity cleanup commands.
- `UtilPlayerConfigHandler.java` — Manages player-specific building configuration (fast mode, block limits, movement speed).
- `UtilPregenHandler.java` — /bp world pregenerate: the chunks of a box (the selection, or a radius around the player) generated ahead of the building, so an edit out there doesn't stop to generate them (which it does at a few hundred chunks a se...
- `UtilSearchItemHandler.java` — /bp system searchitem [page] handler (WorldEdit /searchitem equivalent).

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/parser

Parses textual arguments into editing values.

- `BlockArgumentParser.java` — Parses user-provided block strings into canonical Identifiers.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/queue

Per-player job controls (pause, resume, cancel, stop) and job progress reporting, split out of the player work queue.

- `PlayerJobControlManager.java` — A player's running edits as far as pausing, cancelling and stopping go: each with its slot and its own batch queue, which is what ends it.
- `PlayerJobProgressTracker.java` — Tracks job progress, scoreboard notifications, and multi-line progress formatting.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/command/suggestion

Completes block, pattern and remap arguments for players.

- `BlockIdSearch.java` — Fuzzy block id search for pattern completion: ranks matches and collapses large prefix groups so Tab stays short.
- `BlockSuggestionProvider.java` — 명령어 자동완성 제공자 - 모든 블록 (vanilla & modded) 지원
- `PatternSuggestionProvider.java` — Tab completion for pattern arguments: block ids and namespaces for the item being typed, and the canonical weighted form for a number (60 → weight(60,), so it never offers a spelling the parser refuses.
- `RemapSuggestionProvider.java` — Dynamic suggestion provider for the /bp remap and /bp edit remap commands.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/concurrency

Schedules edit work and propagates cancellation.

- `FabricScheduler.java` — Runs core tasks on a CPU worker pool or on the server thread, now, after a delay, at tick end or repeating.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/config

Loads and persists editor configuration.

- `BuildPaliConfig.java` — Configuration class for BuildPali.
- `BuildPaliConfigLoader.java` — Loads and persists BuildPali configuration from JSON.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/event

Routes game interaction events to active editing tools.

- `BrushEventHandler.java` — Handles brush tool interactions.
- `CompassEventHandler.java` — Handles compass interactions mapping to navigation commands: - Left click (attack) with compass -> /bp navigate jumpto - Right click (use) with compass -> /bp navigate through Clicks into the air reach far blocks thro...
- `LongRangeClickHandler.java` — Clicks into the air, which WorldEdit's long-range tools act on.
- `ToolActionExecutors.java` — Execution handlers for individual item tools (tree, deltree, info, cycler, super-pickaxe, repl, flood, build, stack).
- `ToolEventHandler.java` — WorldEdit-style item tools: a tool is bound to an item per player (/bp tool ...) and acts on the block the player clicks.
- `WandEventHandler.java` — Handles wand (wooden axe) interactions for selection.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/io

Provides access to block data and lighting for edits.

- `BlockEntityWriteGate.java` — Puts BlockEntityPolicy between NBT and a block entity on the platform: the actor of a player, and the NBT converted to the policy's plain tree and back, so every block-entity write asks the one policy the same way.
- `BlueprintThumbnail.java` — An isometric picture of a blueprint for the browser, seen from above its south-east corner the way a block item sits in the inventory: tops lit, south faces mid, east faces dark, each block in its map colour.
- `BoxReplaceHelper.java` — Replaces matching source blocks in a world box via whole-section swap, direct palette storage rewrite, or fallback.
- `BulkSectionUtils.java` — Stateless section-level helpers shared by FabricBulkPlacementHelper: palette resolution, section equality, local index packing, dirty-bounds tracking, and heightmap/sky-surface bounds queries.
- `ChunkCopy.java` — Snapshot copy of a chunk's block states, block entities, and section version stamps for off-thread reads and swaps.
- `ChunkLightingDispatcher.java` — Dispatches accumulated chunk light checks and section-status updates to Starlight, Moonrise, or vanilla relighters.
- `ChunkWait.java` — A queued write (off the server thread) that waits for its chunks to load before it is placed.
- `FabricBulkPlacementHelper.java` — Low-level bulk block mutation, section filling, and fast placement engine.
- `FabricChunkAccessHelper.java` — Handles off-thread chunk copying, prefetching, and chunk-ticket load management.
- `FabricChunkUpdatePacer.java` — Per-world coordinator that drains queued section deltas to watching players closest-first within per-tick caps.
- `FabricMixedSectionBuilder.java` — Builds mixed-pattern 16x16x16 PalettedContainer sections off the server thread and validates section runs for atomic server-thread swapping.
- `FabricWorldAccess.java` — Minimal WorldAccess adapter for Fabric server worlds with bulk placement and section-level history hooks.
- `FullSectionShortSet.java` — Allocation-free singleton ShortSet representing all 4,096 packed local positions 0..4095 of one 16x16x16 chunk section for ChunkDeltaUpdateS2CPacket.
- `LightChecks.java` — Per-chunk lighting check buffer for bulk placement: collects sky boxes, roof/open cells, block-light cells, and emptied sections without allocating per cell.
- `LoadedGround.java` — The loaded part of a world, read by one thread beside the server: chunks are copied a few at a time as they are asked for, and one that is not loaded stays so and reads as air.
- `PartialSectionFiller.java` — Fills partial sub-section boxes via uniform container swap, mixed lock-batched writes, or vanilla fallback.
- `PlatformBlock.java` — Simple platform Block wrapper that carries a block id string and properties map into core logic, plus the block entity's data (chest contents, sign text, ...) exactly as Minecraft wrote it.
- `SectionLightAnalysis.java` — Stateless section-level lighting predicates used by FabricBulkPlacementHelper to choose the minimal relight scope for uniform and mixed section writes.
- `SectionLightPlan.java` — Determines the minimal exact set of cells needing lighting recalculation when a whole 16x16x16 chunk section is replaced.
- `SectionRestoreHelper.java` — Performs optimistic whole-section undo/redo swaps with column-batched lighting and a cell-level fallback.
- `SectionRunWriter.java` — Writes section-grouped runs of packed block positions via a lock-batched fast path or vanilla fallback.
- `SectionVersioned.java` — Exposes a monotonic per-section mutation version on ChunkSection so off-thread section builds can detect concurrent world changes before swapping.
- `StructureFileIO.java` — BuildPali's own blueprint format: Minecraft's structure file (.nbt), the one structure blocks save and /place template reads.
- `WholeSectionWriter.java` — Handles whole-section uniform replacement, prepared mixed-section swapping, and live-section palette scanning.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/mixin

Hooks game events and rendering for editor behavior.

- `BlockDataRecordMixin.java` — /data on a block changes its data without writing the block: /bp run notes the data before.
- `BlockGravityRuleMixin.java` — With buildpaliDoBlockGravity off, a falling block's tick does nothing: sand and gravel stay where they are put.
- `BuildPaliMixinPlugin.java` — Which of BuildPali's mixins apply beside other mods that replace the same game code.
- `BuilderSourceMixin.java` — The one place where the game runs a command, typed, in a command block or in a function: a command of ours gets who builds when no player does, and a result that can wait for its edit.
- `ChunkDataSenderAccessor.java` — Exposes the chunks-per-tick rate a client last reported to vanilla's chunk batching, so edit resends follow the same per-client flow control instead of a fixed rate.
- `ChunkHolderLookupInvoker.java` — ServerChunkManager.getChunkHolder is private, so telling the clients about a block goes through markForUpdate, which looks the chunk's holder up again for every block — a million times in a big edit.
- `ChunkHolderUpdatesAccessor.java` — Exposes ChunkHolder.blockUpdatesBySection and pendingBlockUpdates so whole-section writes can register one full-section delta packet directly without 4,096 per-block hash inserts.
- `ChunkLoadRefDebugMixin.java` — DEBUG: records each chunk holder's loads (with who asked) and reference releases; see ChunkRefDebug.
- `ChunkSectionVersionMixin.java` — Increments a per-section version counter whenever ChunkSection.setBlockState mutates a block.
- `ChunkTicketManagerInvoker.java` — Reads what keeps a chunk loaded, as text, for the stalled-unload log (ChunkUnloadStallDebugMixin).
- `ChunkUnloadStallDebugMixin.java` — DEBUG: a chunk whose unload is retried over and over (vanilla retries until the holder is savable: reference count 0 and its saving future done) is logged once, with its reference count, saving future, level, tickets...
- `ChunkWriteRecordMixin.java` — Every block the game itself writes passes here: /bp run notes what stood there before.
- `ClientConnectionFramingMixin.java` — Forces real length-prefix framing on integrated (local) server connections.
- `CommandCompletionMixin.java` — A completion request for a /bp line that ends in a $name is answered with the player's variables.
- `CommandContextAccessor.java` — The command run in progress: a command issued inside another one only runs after it, unless this is set aside.
- `CommandLineMixin.java` — Every command (chat, the GUI's command packet, tool and macro commands) passes here: a /bp line with $names is filled and run in its place (with for=(...) once per number), and a /bp tool brush line that binds a brush...
- `CommandNodeAccessor.java` — The child maps of a command node: Brigadier can add a command but has no call that removes one (dropped aliases).
- `CommandTreeMixin.java` — The command list a player is sent names only argument types their client knows: one without the mod was disconnected by it.
- `ContainerClearRecordMixin.java` — /fill and others empty a container before they replace it: /bp run notes it while it is still full.
- `DecoderHandlerMixin.java` — Universal safety net for DecoderHandler — see docs/guides/networking/PACKET_SPECIFICATION.md §5.
- `EntitySpawnRecordMixin.java` — An entity put into the world, unlike one that comes with a loading chunk: /bp run undoes only the first.
- `HandSwingMixin.java` — A left click into the air sends nothing but the arm swing, so this is where the server learns of it (WorldEdit hooks the same packet).
- `HeldFeedbackFlushMixin.java` — A tool's last position, still held back from chat while its run of clicks settles (CompassService), goes out before any command of the player's runs: chat shows where the selection went before what was done with it.
- `LightStorageAccess.java` — Section-level light storage access on the light thread, so a shadow zone is written once per section, not per cell.
- `LightingSideEffectMixin.java` — Lighting side effect off or delayed (/bp system performance lighting): the light check a chunk queues for every changed block, whatever the setBlockState flags, is dropped while BuildPali places a block for that player.
- `NeighborUpdateSuppressionMixin.java` — Drops neighbor updates raised while BuildPali places a block with physics off (PlacementPhysics#withoutPhysics).
- `NoClipCapabilityMixin.java` — No Clip (Axiom's capability): a flying player with it on passes through blocks, like a spectator.
- `NoUpdatesBreakMixin.java` — No Updates (Axiom's capability), breaking: a block the player breaks leaves its neighbours as they are — a torch on it stays, water beside it doesn't flow in.
- `NoUpdatesFlagsMixin.java` — No Updates: inside a player's quiet placement or break, block writes skip shape updates (the neighbours' "does this still fit" pass).
- `NoUpdatesPlaceMixin.java` — No Updates (Axiom's capability), placing: a block the player places sets off nothing — sand stays in the air, a fence beside it doesn't reconnect, redstone doesn't react.
- `PhantomCapabilityMixin.java` — Phantom (Axiom's capability): a player with it on sets nothing off by touch — pressure plates and tripwires don't see them, and stepping or landing effects (farmland, turtle eggs, redstone ore, sculk) don't happen — t...
- `PlayerInvulnerabilityRuleMixin.java` — With buildpaliPlayerInvulnerability on, players are invulnerable to every damage that respects invulnerability — the void and /kill still apply, as for creative players.
- `ScheduledTickSuppressionMixin.java` — Drops block and fluid ticks scheduled while BuildPali places a block with physics off (PlacementPhysics#withoutPhysics).
- `ScrollSlotMixin.java` — FastAsyncWorldEdit's /scroll: the mouse wheel reaches the server only as a hotbar change.
- `ServerChunkLoadingManagerCameraMixin.java` — The chunks a player is sent, and their chunk tickets, centred on their editor camera while it is away from them (EditorCameraChunks): where the player's position is read to place them, the camera's is given instead.
- `SkyLightProviderAccess.java` — Lets the light thread write sky cells below a new roof or a reopened sky and queue Vanilla's own decrease or increase (see SkyShadowPrezero, SkyOpenFill).
- `StairsBlockInvoker.java` — The game's own rule for the shape stairs take from the stairs beside them, for the slices of a symmetry.
- `TrampleFarmlandRuleMixin.java` — With buildpaliDoTrampleFarmland off, nothing tramples farmland.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/network

Exchanges editor messages across the platform boundary.

- `AiChatEventPayload.java` — S2C structured payload for AI chat turns, separating natural-language replies, command plans, live progress updates, and errors from raw vanilla chat strings.
- `AiChatPackets.java` — Server-side S2C sender for AiChatEventPayload.
- `BlockColorsPayload.java` — C2S: one piece of the block colours the player's pack draws (BlockColorTable's text form), so the colour patterns and pictures they run pick from what they see.
- `BlueprintInstallPayload.java` — C2S: install a blueprint from a share code (Axiom's Clipboard Installation) — the editor found a bpstruct1: code on the OS clipboard and the player chose to install it.
- `ClientPackets.java` — The one way in for what clients send: each packet is registered with who may send it and how many, so a handler never runs for a player without permission or for a flood.
- `EditorActionPayload.java` — C2S payload for the editor GUI's interactive tools (AXIOM-style: no chat commands).
- `ModClients.java` — Sends our messages, and only to a client that said it takes them: the one place that decides whether a player has the mod, by what their game announced and not by what they did.
- `NbtEditPayload.java` — C2S: the NBT editor.
- `NbtViewPayload.java` — S2C: the NBT editor's target as it is now, SNBT; empty when it can't be edited (the player was told why in chat).
- `ObjectThumbRequestPayload.java` — S2C: asks a connected BuildPali client to render a real block-textured BPT1 thumbnail for a freshly saved .bpobj archive and upload it back via ObjectThumbUploadPayload.
- `ObjectThumbUploadPayload.java` — C2S: delivers a client-rendered textured BPT1 thumbnail to overwrite the THMB section of a requested .bpobj archive on the server.
- `OpenEditorPayload.java` — S2C: asks the client to open the BuildPali editor, optionally focusing a specific screen id.
- `SculptActionPayload.java` — Client-to-server packet for one sculpt stroke: operation, falloff, center, radius, strength, material, shape and mask.
- `SelectionCustomPayloads.java` — Server-to-client packets that feed the editor: selection and its shape, ghost blocks, lists, jobs, thumbnails, permissions.
- `SelectionPackets.java` — Simple packet serializers for the Visualizer protocol.
- `VersionPayload.java` — Tells a joining client which BuildPali the server runs, readable by every version there will ever be.
- `VisualizerHandshakePayload.java` — Visualizer 핸드셰이크 커스텀 페이로드 (14 Bytes 정밀 구조체) [패킷 필드 구성 - 총 14 Bytes] - version : int (4 Bytes) — 모드 프로토콜 버전 - timestamp : long (8 Bytes) — 세션 생성 타임스탬프 - flags : short (2 Bytes) — 클라이언트 GUI 렌더링 옵션 플래그
- `VisualizerNetworkHandler.java` — Server-side network helper for Visualizer protocol using CustomPayload API.
- `WandActionPayload.java` — Shared network payload for wand actions.
- `WireFormat.java` — The number of the format BuildPali's packets are written in; every packet's name carries it.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/object

Server-side voxel objects: each player's recognized objects and selection, finding them in the world, and saving or placing .bpobj archives.

- `ObjectScanService.java` — Finds the objects of an area: reads it over several ticks, classifies off the server thread, and registers what stands there.
- `ObjectSceneReader.java` — Reads a box of the world for the object scan without holding the server up.
- `TreeFooting.java` — Grass over the dirt a tree stood on, once the tree has gone: a trunk turns the grass under it to dirt.
- `VoxelObjectArchiveService.java` — Manages persistence, summary inspection, and Track B streaming placement of BuildPali .bpobj (BPO1) object-centric archives under config/buildpali/objects/.
- `VoxelObjectSessionManager.java` — Each player's objects, the selected ones, and where each now stands (its placement, in one dimension), so edits re-bake losslessly.
- `WorldObjectTreeStore.java` — Persists each dimension's ObjectHierarchyTree under the world save folder via SafeFiles.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service

Applies editing services to the live game world.

- `AutoShade.java` — Autoshade (Axiom's): re-skins the selection's surface by how squarely each block faces a light.
- `BiomeEdits.java` — Biome painting that undoes.
- `BlockStateEdits.java` — The block panel's single-block edits: turn one state property of the aimed block, or rewrite a sign's front text.
- `BlockTextPlacer.java` — Places block text (/bp generate text, the editor's text tool) in the world, with the font it asks for.
- `BlockUpdates.java` — /bp edit update [shapes|physics] — WorldEdit's //update.
- `BlueprintInstall.java` — Axiom's Clipboard Installation: a blueprint share code (made by /bp schematic code) that the editor found on the OS clipboard, installed into the library's installed/ folder and made the player's clipboard.
- `BuildPaliExtensionLoader.java` — Starts the installed extension modules (3dio, ai...) and gives them the core's services (history, selections).
- `BuildRules.java` — Game rules builders flip while they work (Axiom's World Properties): falling blocks that stay put, farmland nobody tramples, a player nothing hurts.
- `Capabilities.java` — Axiom's building capabilities that need the server: Infinite Reach (a reach attribute), Replace Mode, Force Place and Angel Placement (the held block written where you click, against any face, or in mid-air) and Tinke...
- `Clentaminator.java` — The Clentaminator (Axiom's): sprays terrain dressing into a ball around the clicked block.
- `CompassService.java` — Sends wand, compass and hpos feedback per player: a run's first line to chat, the rest to the action bar, then the last.
- `DisplayEdits.java` — The edits of displays, armor stands and markers, for the editor's packets and /bp entity alike; each is one undo.
- `DisplayPose.java` — A display entity's transformation: turns, sizes and mirrors its model about the entity's own point.
- `EditLimits.java` — The server's limits as the editor uses them: the radius limits (BuildPaliConfig, by cost), the volume, clipboard and history sizes.
- `EditorBrushActionDispatcher.java` — Carries out the GUI editor's brush actions: builds and binds brushes, applies strokes and shapes, and places text.
- `EditorCameraChunks.java` — Where a player's editor camera is, for the chunks the server sends them.
- `EditorEntityActionHandler.java` — Handles editor entity operations (summon, count, remove).
- `EditorOpActionDispatcher.java` — Carries out the GUI editor's operation actions (edits, rotations, world rules, schematics, selection points) as /bp work.
- `EditorSchemActionHandler.java` — Handles schematic actions from the editor GUI (list, load, save, delete).
- `EntityHistory.java` — Entity edits in the player's history: what each entity was before and after, so undo and redo put it back.
- `FeatureScatter.java` — WorldEdit's //forest (the selection), /forestgen (a cube around you) and /pumpkins: a vanilla configured feature — a tree, or the pumpkin patch — tried on the ground of density of the columns of a region.
- `Heightmaps.java` — Grey images for heightmaps, from buildpali/heightmaps/ in the game folder: the heightmap brush and /bp generate heightmap.
- `ImageBlocks.java` — /bp generate image: a picture from buildpali/heightmaps in blocks (BlockPicture), see-through pixels left empty.
- `LightEdits.java` — FastAsyncWorldEdit's //setblocklight, //setskylight and //removelighting: the stored light level of each block in a box, set outright.
- `LightPlacement.java` — /bp edit light place|dark: fills a LightGrid from the world with the game's own light and spawn rules, places what LightCover picks through an undoable session, and counts dark cells by the game's light.
- `NbtEdit.java` — The GUI's NBT editor on the server: sends a block entity's or entity's NBT, and merges an edit into it the way vanilla's /data merge does (keys given replace, others stay; a block entity keeps its type and place, an e...
- `PatternBindings.java` — Binds what per-player patterns read before an edit: the block in hand (hand, #hand), the inventory (slot(5)) and the clipboard (#clipboard, #copy).
- `PatternBiomes.java` — FAWE's $biome pattern, the platform half: the biomes a player's edit noted (PlayerEditState) are painted when that edit's job ends, as one step in their history.
- `Placement.java` — WorldEdit's //placement and //toggleplace: where a command given no coordinates places what it makes — a shape's centre, a generated feature or structure.
- `RegenEngine.java` — /bp edit regenerate: puts the selection back to what the world's generator makes there — terrain shape, stone layers, aquifers and noise caves, biome surface (grass, sand, snow).
- `ServerEditorActionHandler.java` — Server-side handler for EditorActionPayload — the editor GUI's interactive tools (AXIOM-style).
- `ServerPreflightManager.java` — 대용량 블록 작업 사전 확인(Preflight) 및 제한 경고 전담 매니저.
- `ServerWandActionHandler.java` — C2S WandActionPayload 패킷 수신 시 완드 관련 액션(컴퍼스, hpos, pos1, pos2, jumpto, thru 등)을 라우팅하는 핸들러.
- `SnowSmoothing.java` — /bp edit snowsmooth [iterations] [maxStack] — WorldEdit's //snowsmooth over the selection (see SnowSmoother), through the session.
- `StarlightLightWriter.java` — Stored light levels written into a Starlight engine's own arrays - ScalableLux's and Moonrise's keep each chunk's light in SWMRNibbleArrays beside the game's storage and ignore light data handed to the engine the way...
- `SymmetryState.java` — Per-player symmetry (Axiom's mirror planes): brush dabs and shape placements from the editor are repeated mirrored across the enabled axes.
- `ToolTrace.java` — WorldEdit's /range and /tracemask for BuildPali's long-range clicks — a tool or brush used on nothing within arm's reach.
- `UtilEditEngine.java` — Player-centred utility edits: drain, fluid fixing, bulk removal and recursive fill.
- `VanillaChanges.java` — What a command of the game's own changes while it runs, as one step to undo: blocks are noted as the game writes them, entities (players excepted) are compared before and after.
- `VanillaGeneration.java` — /bp generate feature and /bp generate structure — WorldEdit's /feature and /structure: any vanilla configured feature (the trees, huge mushrooms, flower patches, geodes, fossils the world generator uses) or structure...
- `WandItems.java` — Single source of truth for resolving configured selection wand (wandItemId) and navigation wand (navWandItemId) items, plus per-player /bp tool bindings.
- `WorldRelight.java` — Rechecks light in a snapshot of a dimension's loaded chunks without loading chunks or blocking the server tick.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/brush

Package dev.buildpali.core.platform.fabric.v1_21_1.service.brush .

- `BrushExtras.java` — FastAsyncWorldEdit's brush source mask (/smask) and transform (/transform), and their global forms (//gsmask, //gtransform).
- `BrushRecipes.java` — FastAsyncWorldEdit's //savebrush, //loadbrush and /listbrush.
- `EditorStrokeSession.java` — Groups every block edit a player makes between #begin and #end into a single undo entry (AXIOM-style brush stroke).
- `ServerSculptHandler.java` — 서버 사이드 조각/지형 변형 액션 처리기.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/clipboard

Package dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard .

- `ClipboardBiomes.java` — The biomes of a copied box: read at the copy (biomes=true) and painted after a paste's blocks.
- `ClipboardEngine.java` — Real clipboard copy / cut / paste.
- `ClipboardPool.java` — FastAsyncWorldEdit's multi-clipboard (//schem loadall): several clipboards held at once, and each paste — /bp clipboard paste, the clipboard brush — takes one of them at random, so a folder of trees or rocks scatters...
- `ClipboardTransformService.java` — Geometric transformations and shape operations on clipboards and world selections (rotate, flip, scale, extrude, hollow, center).
- `EntitiesAlong.java` — Takes the entities of a selection along with an edit that moves or repeats its blocks (/bp edit move|stack|clone entities=true), blocks and entities being one undo.
- `EntityCopies.java` — The entities of a clipboard: read with the selection, turned with its blocks and spawned with a paste.
- `FileEntities.java` — Entities between schematic files and clipboards: every format reads and writes them through here, whatever its layout.
- `ServerClipboardHandler.java` — Holds each player's current clipboard on the server, by player id.
- `StoredClipboards.java` — Tells a player's editor which clipboards are kept for them: their own last ones and those others sent.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/history

Package dev.buildpali.core.platform.fabric.v1_21_1.service.history .

- `HistoryBrowse.java` — FastAsyncWorldEdit's //history list and //history find: a player's history entries, newest first, and whose edits touched blocks near you.
- `HistoryCompoundSession.java` — Manages atomic compound history recording for multi-step edits, macros, or AI jobs.
- `HistoryRollback.java` — FastAsyncWorldEdit's //history rollback: another player's recent edits, taken back.
- `HistorySteps.java` — One player's steps in the order they were made - block edits and changes of the selection - so that each undo takes back the newest and the next one the step before it.
- `KeptSteps.java` — What the undo steps kept over a restart need of Minecraft: the steps that are not blocks, and whether a block's data is still what the edit put there.
- `LastToolEdit.java` — Runs the player's last edit with an editor tool again with other values: undone first, one step in the history, and put back when it cannot run.
- `ToolHistoryService.java` — Per-player undo/redo stack for tool and brush changes: bound brushes and their attributes, tool bindings, target/range/tracemask settings, symmetry planes, and pinned seeds.
- `UnifiedHistoryService.java` — Each player's block edits and selection changes in one order, so that undo and redo go one step at a time through both, and the selection each of them goes back to.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/macro

Package dev.buildpali.core.platform.fabric.v1_21_1.service.macro .

- `ArgsService.java` — 커스텀 인자/플래그 관리 서비스 플레이어가 자주 사용하는 값을 변수로 저장하고 명령어에서 사용할 수 있습니다.
- `MacroService.java` — Every macro there is: each player's own, saved with every change, those the enabled preset packs share, and the recordings going on.
- `MacroStorage.java` — The players' macros in config/buildpali_macros.json.
- `PresetPackService.java` — Server runtime service managing unified PresetPack bundles under config/buildpali/presets/*.json and bridging their patterns/masks into ArgsService, aliases into CommandAliasRegistry, and macros into MacroService.
- `ScrollActions.java` — FastAsyncWorldEdit's /scroll: with a brush tool in hand, the mouse wheel changes the tool instead of the hotbar slot — the brush's size, the tool range, the target mode or its offset.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/selection

Package dev.buildpali.core.platform.fabric.v1_21_1.service.selection .

- `SelectionCombine.java` — The one way a selection is combined with another (new, union, subtract, intersect), for every tool: the box select (box or shape), the magic select, lasso and freehand (sets of blocks), and the set commands.
- `SelectionFilter.java` — Turns a player's selection into just its blocks that match a mask, worked out beside the server: only their newest question counts, and its answer only while the selection is still the one that was asked about.
- `SelectionOperations.java` — SelectionOperations contains the mathematical and algorithmic logic for selection manipulation (expand, contract, shift, inset, outset, smart face, grow).
- `SelectionPersistenceService.java` — Keeps players' selections across rejoins and restarts by restoring on join and autosaving to selections.json.
- `SelectionService.java` — 플레이어 선택 영역 관리
- `SelectionStorage.java` — Reads and writes the saved selections file as JSON, atomically, and converts entries to and from a selection service.
- `SelectionWarps.java` — Whole-selection edits from Axiom's windows that read the world as they go: Palette Replace (several from→to at once), Distort Selection (a noise warp) and Shatter.
- `ServerSelectionCoordinator.java` — 서버 사이드 플레이어 영역 선택 조율자.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system

Package dev.buildpali.core.platform.fabric.v1_21_1.service.system .

- `FabricLandProtectionService.java` — Whose land an edit would write on: Patbox's Common Protection API (eu.pb4:common-protection-api), which most claim mods answer, and OpacClaims for the one that does not.
- `JobControlService.java` — Service facilitating player job control (stopping, pausing, resuming, cancelling).
- `LocalizationService.java` — Turns language keys into display text with filled arguments, and groups long block counts with separators.
- `OpacClaims.java` — Asks Open Parties and Claims whose land a block is on, through its public API: it does not answer the Common Protection API that FabricLandProtectionService asks the other claim mods with.
- `PermissionService.java` — Whether a command source may use a BuildPali permission node, through the Fabric Permissions API every permission mod answers on Fabric (LuckPerms and others; the API is bundled in BuildPali, so it is there without on...
- `PermissionSyncService.java` — Evaluates and pushes BuildPali permission summaries (§9.5) to connected editor clients on join, handshake, and whenever permissions or land protection settings change.
- `PlayerOutput.java` — Applies each player's OutputPolicy across alias expansion hints, edit results, progress updates, and errors.
- `SysConfig.java` — /bp system configuration [key] [value] — server settings in config/buildpali-core.json and per-player session settings (fast, physics, limit, timeout, placement, performance.*, output.*), plus /bp system info.
- `SysReport.java` — /bp system report — WorldEdit's /we report: what someone helping you needs, in one file under buildpali/reports/: versions, Java and memory, the loaded mods, BuildPali's settings, and the caller's editing state (selec...

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/util

Provides supporting operations shared across this module.

- `ActionTrace.java` — WorldEdit's /we trace for BuildPali's clicks: while on, every tool, brush and wand click says in chat which handler took it and where it landed — for "why did my click do nothing".
- `ChunkRefDebug.java` — DEBUG: the last loads and reference releases of each chunk holder, with who asked for the load, for ChunkUnloadStallDebugMixin to print when a chunk's unload never gets through (the "Saving worlds" hang).
- `DeferredLighting.java` — Lighting side effect delayed: a write skips its light check and leaves its cell here; the world rechecks them all at the end of the first tick in which nothing more arrived, i.e.
- `LegacyNbtFixer.java` — Bridges legacy NBT (pre-1.13, 1.13-1.20.4) into modern 1.21.1 schemas using Mojang's native DataFixerUpper (DFU).
- `LightPortions.java` — Splits the chunks of one bulk relight into groups whose light checks fit in memory together.
- `PlacementPhysics.java` — Whether a player's edits set off physics — gravity (sand, gravel, anvils), fluid flow, and block updates (a torch popping off when its wall goes, fences reconnecting).
- `RaycastHelper.java` — Finds the block a player looks at, for the commands that work on it, and sets selection point 1 or 2 there (hpos).
- `SideEffects.java` — What a player's edits set off in the world: WorldEdit's //perf side effects, the five WorldEdit supports on Fabric.
- `SkyOpenFill.java` — Lights the columns an undo reopens to the sky in one array pass, doing for every column what Vanilla's check does for one: set each stored cell from the sky surface up to the first 15 to 15, and queue Vanilla's increa...
- `SkyShadowFill.java` — Spreads direct sky light sideways into the air of a zeroed shadow with plain arrays, because Vanilla's queue looks up the light section and the block of every cell it enters.
- `SkyShadowPrezero.java` — Zeroes the sky light below a new opaque roof in one array pass, so Vanilla relights the shadow with increases only instead of first walking every lit cell down with its own decrease.
- `StarlightChunkRelighter.java` — Coalesces bulk-edited chunks and asks a Starlight engine (ScalableLux, Moonrise) to relight them in bulk.
- `VanillaBulkRelighter.java` — Batches sky checks at exposed faces and vertical run ends so Vanilla propagates changes beyond the edit.

## core/mod-fabric-1_21_1/src/main/java/dev/buildpali/core/platform/fabric/v1_21_1/world

Reads and writes world blocks and their states.

- `FabricBlockImpl.java` — Simple Block implementation for Fabric
- `FabricBlockInfo.java` — The game's answers for mask and pattern syntax: registered blocks and block tags (##wool), tag contents, which blocks stop movement (#solid), every state of a block (*oak_log) and registered biomes ($plains, which nee...
- `FabricBlockStates.java` — Converts between Minecraft block states and the API's id + name→value property maps — the one place both directions live.
- `MinecraftStateTransformer.java` — Rotates and mirrors block states with Minecraft's own per-block rules (BlockState#rotate, BlockState#mirror) — the same ones structure blocks use.
- `OverlayStructureWorld.java` — A world for vanilla features and structures to generate into without touching the real one: reads see the real world under whatever was written, and every write stays in this overlay.
- `SliceTurn.java` — Mirrors a symmetry image's blocks before turning them with its slice, for both the edit and its ghost.

## core/mod-fabric-1_21_1/src/main/resources

- `FILES.md` — BuildPali core main resources
- `buildpali-core.accesswidener` — Exposes PalettedContainer data record and field so bulk replace can scan and update palette IDs directly without double lookups.
- `buildpali-core.client.mixins.json` — Mixin configuration of the module: which mixin classes apply on which side.
- `buildpali-core.json` — Default server-side core settings (wand item, ray distances) written to the config folder on first start.
- `buildpali-core.mixins.json` — Mixin configuration of the module: which mixin classes apply on which side.
- `fabric.mod.json` — Fabric metadata of the module: id, version, entry points, mixin configs and dependencies.

## core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core

- `icon.png` — The mod icon the Fabric mod list shows for the module whose asset namespace holds it.
- `icon.txt` — Plain-text name the icon tooling stamps on the generated core icons.

## core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/lang

- `en_us.json` — English UI and chat strings of the module whose asset namespace holds it (the key source every other language follows).
- `ko_kr.json` — Korean UI and chat strings of the module whose asset namespace holds it.

## core/mod-fabric-1_21_1/src/main/resources/assets/buildpali-core/textures

- `icon.png` — Core mod icon at the sizes the launcher and mod menus ask for.
- `icon_128.png` — Core mod icon at the sizes the launcher and mod menus ask for.
- `icon_16.png` — Core mod icon at the sizes the launcher and mod menus ask for.
- `icon_32.png` — Core mod icon at the sizes the launcher and mod menus ask for.
- `icon_64.png` — Core mod icon at the sizes the launcher and mod menus ask for.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali

Checks editor command registration.

- `CommandRegistrationSmokeTest.java` — Registering the command tree needs no game: it must not throw, must add root commands, and must parse positionals.
- `MinecraftBootstrapExtension.java` — Bootstraps Minecraft once per test JVM before any test class, so a class that touches the registries first cannot leave them failed to initialise for every later test (the JVM keeps a failed static initialiser).

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1

Checks the availability of localized core messages.

- `BuildPaliI18nTest.java` — Pins that the English and Korean lang files both carry msg.set.complete with its {count} and {time} placeholders.
- `ClientPacketsTest.java` — What clients send: each packet says who may send it and how often, and one too long or cut short is refused.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/command

- `BlockCountEstimatorOverflowTest.java` — Verifies 64-bit overflow safety in BlockCountEstimator and property-aware equality in FabricBlockImpl.
- `CancelBeforeItBeganTest.java` — A cancel typed right after an edit, whose worker has not said yet what it writes through: "no active jobs", and the edit ran to its end.
- `ChunkAndToolCommandsTest.java` — Command-tree coverage for selection info (SEL-04), chunk selection (SEL-05), chunk info (UT-09), flood tool (TL-05), clipboard clear (CLIP-01) and the edit/history commands behind REG-03, UT-05, HIS-02, UT-07.
- `GrammarPreviewTest.java` — Computes what the docs site's pattern and mask previews show with the real patterns and masks and checks docs/assets/grammar-preview.json holds it, so the pages cannot show what the mod would not do.
- `JobFootprintTest.java` — Which jobs of different players have to wait for one another.
- `JobsAheadTest.java` — Which edits an undo typed now has to wait for: those still running or waiting that no earlier undo takes back.
- `MazeBlockEstimateTest.java` — The maze's block count before it runs (for the limit check and the progress bar) against what the generators really place: within a third for the box, the round shapes and levels; the box-only estimate the shapes used...

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/command/argument

- `FormReaderValidationTest.java` — Verifies FormReader#validate checks syntax, ranges, options, and fix examples without executing commands.
- `OptionsCompletionTest.java` — Verifies declaration-driven tab completion for options, choices, booleans, masks, patterns, points, directions, axes, and duplicate-option filtering across the live /bp command tree.
- `RatioArgumentTypeTest.java` — A share is 0..1, and a percentage is refused with the share it stands for.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories

- `CommandMixinsApplyTest.java` — The hooks that fill and complete $names are really in Minecraft's command classes (a missed target would leave them out).
- `CommandPermissionTest.java` — Who may run each /bp command, read off the tree the game registers: a source with no permission and no operator level reaches only the commands listed here, each with the reason it is harmless.
- `CommandTreeDocTest.java` — Checks that docs/spec/command-tree.txt lists exactly the commands the core registers (ModCommandRegister), so the hand-kept tree the command reference is made from cannot drift from the code.
- `FormReaderTest.java` — Checks that every argument of the /bp tree has a registry type, and that a parsed command's standard form prints a canonical line that reads back to the same form.
- `GivenCommandsTest.java` — Checks the commands BuildPali itself hands out (help examples, AI prompt, messages, code, the docs site's command search) against the live tree and parsers, so a text cannot hold a command or a spelling that does not...
- `HelpTreeResolverTest.java` — Pins how help splits command text into words and treats on/off/flags as option words only at depth two or deeper.
- `LineVariablesTest.java` — A typed /bp line with $names against the real command tree: not red, positions kept, wrong words still wrong.
- `OptionsSiblingOrderingTest.java` — Verifies that typed optional arguments route ahead of OptionsArgument.slot, legacy forms are rejected, and moved commands parse at their canonical paths.
- `PresetCommandsTest.java` — Pins that only the preset list and info subcommands run for a source without permission; changing ones need it.
- `TestCommandTree.java` — The /bp command tree the command tests parse against, built once from the registration the game uses with every permission check opened, so tests see the shape of the tree, not who may run it.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/command/categories/gen

- `GenPathPointsTest.java` — Checks the points= list of /bp generate path line|surface: absolute x,y,z triples split by ';', at most 32, and anything else refused rather than half read; and its width= (one number, or start..end).
- `GenerateMazeTest.java` — Verifies point-based maze box sizing, half/quarter aim coordinates, option formatting, and trailing coordinate placement.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/command/executor

- `ShapeBlockResolverTest.java` — Pins that shape block arguments accept legacy numeric ids with meta and block ids carrying properties plus SNBT data.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/config

- `BrokenFilesTest.java` — A saved file cut off half way (a crash, a full disk) or emptied: the server starts, and the next save keeps what was in it.
- `EditTickBudgetConsumersTest.java` — Checks that every server-side reader of the edit tick budget starts from the one default and bounds in EditTickBudget.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/io

- `BlockEntityWriteGateTest.java` — Pins that the platform gate hands real NBT through the block-entity policy: blocked parts leave, number types and the rest stay, and a trusted actor's NBT is the same object.
- `MixedSectionPlanTest.java` — Verifies mixed-section run detection in FabricMixedSectionBuilder and per-section version stamp matching in SectionVersioned.
- `NumberIdsInGameTest.java` — The old block numbers against the game's blocks: each one the table names must be a block and a state that exist.
- `PartialSectionContainerTest.java` — Pins that sections from a partial fast fill each grow their own palette, so later edits store the right blocks.
- `SectionLightAndNotifyTest.java` — Verifies FullSectionShortSet 4096-cell iteration/dedup behavior and SectionLightPlan boundary-shell pruning and internal-light safety fallback across whole-section transitions.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/network

- `AiChatEventPayloadTest.java` — Pins that the AI chat event packet round-trips every field and clamps oversized ids, text and command lists.
- `VersionPayloadTest.java` — The packet every version must be able to read: its name and first fields are fixed, and what follows them is skipped.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/object

- `TreeSceneExporter.java` — Writes the vanilla trees and block tags the object classifier's evaluation scenes are built from.
- `VanillaBuildings.java` — The houses and lamps of the game's villages and outposts as text, read from the installed game when a test runs.
- `VanillaVillageScoreTest.java` — Scores the classifier on the game's own village houses, read from the game when the test runs, set in woods.
- `VoxelObjectArchiveServiceTest.java` — Pins that object archives save, list, load and delete under safe names only, and that their BPT1 thumbnails stay intact.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/service

Checks live-world edit services and wand settings.

- `BlueprintInstallTest.java` — Installing a shared blueprint never replaces one that has the same name.
- `DisplayPoseTest.java` — DisplayPose, checked by where the game would draw points of the model.
- `EditorApplyPaceTest.java` — How many brush applies the server takes from one editor: a stroke's last dab always, a flood never.
- `EditorOpCommandTest.java` — Checks that every /bp line the GUI editor's operation buttons send parses in the live command tree, so a GUI action meets the same type, range and permission checks as the command typed in chat.
- `PacketActionNodesTest.java` — The actions inside the editor's and the wand's packets: each names its permission node, and unknown ones do nothing.
- `SymmetryStateTest.java` — SymmetryState: where a dab is repeated, for any number of slices and with mirrors.
- `UtilEditEngineTest.java` — Verifies non-air filters, exact IDs, alternatives and rejection of the obsolete star selector.
- `WandItemsTest.java` — Checks identifier normalization, air/invalid fallbacks, and wand/nav-wand item configuration properties.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/service/history

- `HistoryStepsTest.java` — Undo and redo go through edits and selection changes one step at a time, in the order they were made.
- `ToolHistoryServiceTest.java` — Verifies ToolHistoryService stack semantics (first-change undo, redo, overflow, suppression) and snapshot/restore round-trips for brush, tool binding, trace, symmetry, scroll action, and seed state.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/service/macro

- `ArgsServiceTest.java` — $variables in a command: inside a word, $$, list items, $calc, unknown names refused, and saved across a restart.
- `MacroStorageTest.java` — Pins that macros are saved with every change and come back in their order after a restart, steps that are off included.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/service/selection

- `FittedRegionTest.java` — Pins that moving or stretching a fitted sphere keeps it round, and refitting starts from the original shape.
- `RegionCodecTest.java` — Pins that sphere, subtracted and union selections encode to text and decode to the same blocks, and bad text gives null.
- `RegionSetOpsTest.java` — Pins how selection add, subtract and intersect combine block sets, boxes and spheres without piling up nested unions.
- `SelectionExpandContractTest.java` — Pins that expand and contract move the named face whichever corner is pos1, and that contract never flips the box.
- `SelectionOperationsGrowTest.java` — Regression test ensuring SelectionOperations.growSelection expands by at most one block per step even on an infinite solid floor (preventing runaway expansion and heap OOM).
- `SelectionPersistenceKeepTest.java` — Which saved selections are kept: players' only, saved within the keep time, the newest up to the cap.
- `SelectionStorageTest.java` — Pins that saved selections load back with their positions and that an overwrite leaves a backup of the previous file.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/service/system

- `FabricLandProtectionServiceTest.java` — Land protection is on without being asked for, and whoever manages the server hears when claims are open to edits.
- `LocalizationServiceTest.java` — How many of something: grouped, 1,000,000.
- `PermissionServiceTest.java` — Which nodes survival mode takes away: those that build, a new one included, not those that manage the server.

## core/mod-fabric-1_21_1/src/test/java/dev/buildpali/core/platform/fabric/v1_21_1/util

- `LegacyNbtFixerTest.java` — Pins that old chest item, sign text and item stack NBT goes through the legacy fixer into data 1.21 can read, and that data this game wrote (unstamped, no old keys) is not run through the upgrade.
- `LightPortionsTest.java` — Verifies that LightPortions hands over every chunk once, keeps portions below the limit and counts what a column darkens.
- `PlacementPhysicsBlockEntityTest.java` — Pins that clearing a container removes its loot table before its items, and that non-containers and null are ignored.
- `SideEffectsTest.java` — WorldEdit's //perf side effects as BuildPali keeps them per player.
- `SkyOpenFillTest.java` — Verifies SkyOpenFill#fillChunk follows Vanilla's sky column fill: 15 from the surface up to the first 15, sections without stored light passed over, and increases seeded at the surface and below higher neighbours.
- `SkyShadowFillTest.java` — Verifies SkyShadowFill: in a shadow of air and opaque cells it gives every cell the level a plain relaxation gives, and it leaves other blocks and sections beside a gap in the stored light to Vanilla.
- `SkyShadowPrezeroTest.java` — Verifies SkyShadowPrezero#zeroChunk: the whole zone below a roof is zeroed, decreases start only at its edge, and sections without stored light count with the bottom layer of the stored section above them.
- `StarlightChunkRelighterTest.java` — Verifies StarlightChunkRelighter which neighbours light reaches, tiles that fit the area a ScalableLux task holds, and null-world guards.
- `VanillaBulkRelighterTest.java` — Verifies VanillaBulkRelighter outside-face boundary collection, Y-bound clamping, and null-world guards.

## core/mod-fabric-1_21_1/src/test/resources

- `FILES.md` — Test resources of the core mod
- `junit-platform.properties` — JUnit settings for the core mod tests: load the extensions listed under META-INF/services.

## core/mod-fabric-1_21_1/src/test/resources/META-INF/services

- `org.junit.jupiter.api.extension.Extension` — lists the JUnit extensions loaded for every test class (Minecraft bootstrap).

## core/mod-forge-1_21_1

- `build.gradle` — Gradle build of the module (Groovy DSL, used by the ForgeGradle skeleton).
- `gradle.properties` — ===== BuildPali Core Forge 1.21.1 (Module Properties) ===== NOTE: minecraft_version, forge_version, forge_version_range, loader_version_range are inherited from root gradle.properties (SSOT)
- `settings.gradle` — This file intentionally left empty.

## core/mod-forge-1_21_1/src/main/java/dev/buildpali/buildpali_core/platform/forge/v1_21_1

Initializes the module and connects it to the game.

- `BuildPaliCoreForgeMod.java` — Forge entry point of the core mod, still the Forge template: it registers empty block/item registers and the config only.
- `Config.java` — Forge template config (dirt-block logging, a magic number, items to log); none of it is used by BuildPali features.

## core/mod-forge-1_21_1/src/main/resources

- `pack.mcmeta` — Resource pack metadata Forge needs to load the module's resources.

## core/mod-forge-1_21_1/src/main/resources/META-INF

- `mods.toml` — This is an example mods.toml file.
