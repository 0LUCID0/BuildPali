package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.shape.*;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * BuildPali command parser and executor.
 * Supports commands like: /bp sphere stone 10, /bp cylinder glass 5 20
 * Note: This is NOT WorldEdit - only /bp commands are supported.
 */
public class WorldEditCommands {

    // Pattern support: single blocks, random patterns, and weighted patterns (50%stone,30%dirt)
    // Note: [\\w:,%_.-]+ includes underscores, dots, hyphens for block names
    private static final Pattern SPHERE_PATTERN = Pattern.compile("^(?://|/bp\\s+)sphere\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(h|hollow))?$");
    private static final Pattern HSPHERE_PATTERN = Pattern.compile("^(?://|/bp\\s+)hsphere\\s+([\\w:,%_.-]+)\\s+([\\d.]+)$");
    private static final Pattern CYLINDER_PATTERN = Pattern.compile("^(?://|/bp\\s+)cyl(?:inder)?\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+(\\d+)(?:\\s+(h|hollow))?$");
    private static final Pattern HCYLINDER_PATTERN = Pattern.compile("^(?://|/bp\\s+)hcyl(?:inder)?\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+(\\d+)$");
    private static final Pattern PYRAMID_PATTERN = Pattern.compile("^(?://|/bp\\s+)pyramid\\s+([\\w:,%_.-]+)\\s+(\\d+)(?:\\s+(h|hollow))?$");
    private static final Pattern HPYRAMID_PATTERN = Pattern.compile("^(?://|/bp\\s+)hpyramid\\s+([\\w:,%_.-]+)\\s+(\\d+)$");
    private static final Pattern CONE_PATTERN = Pattern.compile("^(?://|/bp\\s+)cone\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+(\\d+)(?:\\s+(h|hollow))?$");
    private static final Pattern HCONE_PATTERN = Pattern.compile("^(?://|/bp\\s+)hcone\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+(\\d+)$");
    private static final Pattern TORUS_PATTERN = Pattern.compile("^(?://|/bp\\s+)torus\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+([\\d.]+)(?:\\s+(h|hollow))?$");
    private static final Pattern SET_PATTERN = Pattern.compile("^(?://|/bp\\s+)set\\s+([\\w:,%_.-]+)$");
    private static final Pattern REPLACE_PATTERN = Pattern.compile("^(?://|/bp\\s+)replace\\s+([\\w:,%_.-]+)\\s+([\\w:,%_.-]+)$");
    private static final Pattern SWAP_PATTERN = Pattern.compile("^(?://|/bp\\s+)swap\\s+([\\w:,%_.-]+)\\s+([\\w:,%_.-]+)$");
    private static final Pattern REMAP_PATTERN = Pattern.compile("^(?://|/bp\\s+)remap\\s+(\\w+)\\s+(\\w+)$");
    private static final Pattern WALLS_PATTERN = Pattern.compile("^(?://|/bp\\s+)walls\\s+([\\w:,%_.-]+)$");
    private static final Pattern FACES_PATTERN = Pattern.compile("^(?://|/bp\\s+)faces\\s+([\\w:,%_.-]+)$");
    private static final Pattern DOME_PATTERN = Pattern.compile("^(?://|/bp\\s+)dome\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(h|hollow))?(?:\\s+(up|down|north|south|east|west))?$");
    private static final Pattern HDOME_PATTERN = Pattern.compile("^(?://|/bp\\s+)hdome\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(up|down|north|south|east|west))?$");
    private static final Pattern ELLIPSOID_PATTERN = Pattern.compile("^(?://|/bp\\s+)ellipsoid\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+([\\d.]+)\\s+([\\d.]+)(?:\\s+(h|hollow))?$");
    private static final Pattern HELLIPSOID_PATTERN = Pattern.compile("^(?://|/bp\\s+)hellipsoid\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+([\\d.]+)\\s+([\\d.]+)$");
    private static final Pattern CIRCLE_PATTERN = Pattern.compile("^(?://|/bp\\s+)circle\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(x|y|z))?(?:\\s+(h|hollow))?$");
    private static final Pattern HCIRCLE_PATTERN = Pattern.compile("^(?://|/bp\\s+)hcircle\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(x|y|z))?$");
    private static final Pattern THAW_PATTERN = Pattern.compile("^(?://|/bp\\s+)thaw$");
    private static final Pattern NATURALIZE_PATTERN = Pattern.compile("^(?://|/bp\\s+)naturalize$");
    private static final Pattern OVERLAY_PATTERN = Pattern.compile("^(?://|/bp\\s+)overlay\\s+([\\w:,%_.-]+)$");
    private static final Pattern GREEN_PATTERN = Pattern.compile("^(?://|/bp\\s+)green$");
    private static final Pattern SNOW_PATTERN = Pattern.compile("^(?://|/bp\\s+)snow$");
    private static final Pattern SMOOTH_PATTERN = Pattern.compile("^(?://|/bp\\s+)smooth(?:\\s+(\\d+))?$");

    private final AsyncEditSession session;
    private final BlockProvider blockProvider;
    private final WorldAccess worldAccess;
    private BlockPos3i currentPosition;
    private BlockPos3i selectionPos1;
    private BlockPos3i selectionPos2;

    public WorldEditCommands(AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess) {
        this.session = session;
        this.blockProvider = blockProvider;
        this.worldAccess = worldAccess;
        this.currentPosition = BlockPos3i.ZERO;
        this.selectionPos1 = null;
        this.selectionPos2 = null;
    }

    /**
     * Sets the current position (player position).
     */
    public void setPosition(BlockPos3i position) {
        this.currentPosition = position;
    }

    /**
     * Sets the selection region (pos1 and pos2).
     */
    public void setSelection(BlockPos3i pos1, BlockPos3i pos2) {
        this.selectionPos1 = pos1;
        this.selectionPos2 = pos2;
    }

    private CompletableFuture<CommandResult> selectionError(boolean includeWandHint) {
        String msg = includeWandHint
            ? "No selection! Use /bp pos1 and /bp pos2 to make a selection (or /bp wand for selection tool)"
            : "No selection! Use /bp pos1 and /bp pos2 to make a selection";
        return CompletableFuture.completedFuture(new CommandResult(false, msg));
    }

    /**
     * Checks if a selection is available.
     */
    public boolean hasSelection() {
        return selectionPos1 != null && selectionPos2 != null;
    }

    /**
     * Executes a BuildPali command.
     *
     * @param command command string (e.g., "/bp sphere stone 10")
     * @return future that completes when command finishes
     */
    public CompletableFuture<CommandResult> execute(String command) {
        String cmd = command.trim().toLowerCase();

        try {
            // Sphere commands
            Matcher sphereMatcher = SPHERE_PATTERN.matcher(cmd);
            sphereMatcher.reset(); // Reset after matches() call
            if (sphereMatcher.matches()) {
                return executeSphere(
                    sphereMatcher.group(1),
                    Double.parseDouble(sphereMatcher.group(2)),
                    sphereMatcher.group(3) != null
                );
            }

            Matcher hsphereMatcher = HSPHERE_PATTERN.matcher(cmd);
            if (hsphereMatcher.matches()) {
                return executeSphere(
                    hsphereMatcher.group(1),
                    Double.parseDouble(hsphereMatcher.group(2)),
                    true
                );
            }

            // Cylinder commands
            Matcher cylinderMatcher = CYLINDER_PATTERN.matcher(cmd);
            if (cylinderMatcher.matches()) {
                return executeCylinder(
                    cylinderMatcher.group(1),
                    Double.parseDouble(cylinderMatcher.group(2)),
                    Integer.parseInt(cylinderMatcher.group(3)),
                    cylinderMatcher.group(4) != null
                );
            }

            Matcher hcylinderMatcher = HCYLINDER_PATTERN.matcher(cmd);
            if (hcylinderMatcher.matches()) {
                return executeCylinder(
                    hcylinderMatcher.group(1),
                    Double.parseDouble(hcylinderMatcher.group(2)),
                    Integer.parseInt(hcylinderMatcher.group(3)),
                    true
                );
            }

            // Pyramid commands
            Matcher pyramidMatcher = PYRAMID_PATTERN.matcher(cmd);
            if (pyramidMatcher.matches()) {
                return executePyramid(
                    pyramidMatcher.group(1),
                    Integer.parseInt(pyramidMatcher.group(2)),
                    pyramidMatcher.group(3) != null
                );
            }

            Matcher hpyramidMatcher = HPYRAMID_PATTERN.matcher(cmd);
            if (hpyramidMatcher.matches()) {
                return executePyramid(
                    hpyramidMatcher.group(1),
                    Integer.parseInt(hpyramidMatcher.group(2)),
                    true
                );
            }

            // Cone commands
            Matcher coneMatcher = CONE_PATTERN.matcher(cmd);
            if (coneMatcher.matches()) {
                return executeCone(
                    coneMatcher.group(1),
                    Double.parseDouble(coneMatcher.group(2)),
                    Integer.parseInt(coneMatcher.group(3)),
                    coneMatcher.group(4) != null
                );
            }

            Matcher hconeMatcher = HCONE_PATTERN.matcher(cmd);
            if (hconeMatcher.matches()) {
                return executeCone(
                    hconeMatcher.group(1),
                    Double.parseDouble(hconeMatcher.group(2)),
                    Integer.parseInt(hconeMatcher.group(3)),
                    true
                );
            }

            // Torus command
            Matcher torusMatcher = TORUS_PATTERN.matcher(cmd);
            if (torusMatcher.matches()) {
                return executeTorus(
                    torusMatcher.group(1),
                    Double.parseDouble(torusMatcher.group(2)),
                    Double.parseDouble(torusMatcher.group(3)),
                    torusMatcher.group(4) != null
                );
            }

            // Set command (requires selection)
            Matcher setMatcher = SET_PATTERN.matcher(cmd);
            if (setMatcher.matches()) {
                return executeSet(setMatcher.group(1));
            }

            // Replace command (requires selection)
            Matcher replaceMatcher = REPLACE_PATTERN.matcher(cmd);
            if (replaceMatcher.matches()) {
                return executeReplace(replaceMatcher.group(1), replaceMatcher.group(2));
            }

            // Swap command (requires selection) - 두 블록 종류를 서로 교환
            Matcher swapMatcher = SWAP_PATTERN.matcher(cmd);
            if (swapMatcher.matches()) {
                return executeSwap(swapMatcher.group(1), swapMatcher.group(2));
            }

            // Remap command (requires selection) - 재질 단위 교체
            Matcher remapMatcher = REMAP_PATTERN.matcher(cmd);
            if (remapMatcher.matches()) {
                return executeRemap(remapMatcher.group(1), remapMatcher.group(2));
            }

            // Walls command (requires selection)
            Matcher wallsMatcher = WALLS_PATTERN.matcher(cmd);
            if (wallsMatcher.matches()) {
                return executeWalls(wallsMatcher.group(1));
            }

            // Faces command (requires selection)
            Matcher facesMatcher = FACES_PATTERN.matcher(cmd);
            if (facesMatcher.matches()) {
                return executeFaces(facesMatcher.group(1));
            }

            // Dome commands
            Matcher domeMatcher = DOME_PATTERN.matcher(cmd);
            if (domeMatcher.matches()) {
                String direction = domeMatcher.group(4) != null ? domeMatcher.group(4) : "up";
                return executeDome(
                    domeMatcher.group(1),
                    Double.parseDouble(domeMatcher.group(2)),
                    domeMatcher.group(3) != null,
                    direction
                );
            }

            Matcher hdomeMatcher = HDOME_PATTERN.matcher(cmd);
            if (hdomeMatcher.matches()) {
                String direction = hdomeMatcher.group(3) != null ? hdomeMatcher.group(3) : "up";
                return executeDome(
                    hdomeMatcher.group(1),
                    Double.parseDouble(hdomeMatcher.group(2)),
                    true,
                    direction
                );
            }

            // Ellipsoid commands
            Matcher ellipsoidMatcher = ELLIPSOID_PATTERN.matcher(cmd);
            if (ellipsoidMatcher.matches()) {
                return executeEllipsoid(
                    ellipsoidMatcher.group(1),
                    Double.parseDouble(ellipsoidMatcher.group(2)),
                    Double.parseDouble(ellipsoidMatcher.group(3)),
                    Double.parseDouble(ellipsoidMatcher.group(4)),
                    ellipsoidMatcher.group(5) != null
                );
            }

            Matcher hellipsoidMatcher = HELLIPSOID_PATTERN.matcher(cmd);
            if (hellipsoidMatcher.matches()) {
                return executeEllipsoid(
                    hellipsoidMatcher.group(1),
                    Double.parseDouble(hellipsoidMatcher.group(2)),
                    Double.parseDouble(hellipsoidMatcher.group(3)),
                    Double.parseDouble(hellipsoidMatcher.group(4)),
                    true
                );
            }

            // Circle commands
            Matcher circleMatcher = CIRCLE_PATTERN.matcher(cmd);
            if (circleMatcher.matches()) {
                String axis = circleMatcher.group(3) != null ? circleMatcher.group(3) : "y";
                return executeCircle(
                    circleMatcher.group(1),
                    Double.parseDouble(circleMatcher.group(2)),
                    axis,
                    circleMatcher.group(4) != null
                );
            }

            Matcher hcircleMatcher = HCIRCLE_PATTERN.matcher(cmd);
            if (hcircleMatcher.matches()) {
                String axis = hcircleMatcher.group(3) != null ? hcircleMatcher.group(3) : "y";
                return executeCircle(
                    hcircleMatcher.group(1),
                    Double.parseDouble(hcircleMatcher.group(2)),
                    axis,
                    true
                );
            }

            // Thaw (melt snow/ice in selection)
            Matcher thawMatcher = THAW_PATTERN.matcher(cmd);
            if (thawMatcher.matches()) {
                return executeThaw();
            }

            Matcher naturalizeMatcher = NATURALIZE_PATTERN.matcher(cmd);
            if (naturalizeMatcher.matches()) {
                return executeNaturalize();
            }

            Matcher overlayMatcher = OVERLAY_PATTERN.matcher(cmd);
            if (overlayMatcher.matches()) {
                return executeOverlay(overlayMatcher.group(1));
            }

            Matcher greenMatcher = GREEN_PATTERN.matcher(cmd);
            if (greenMatcher.matches()) {
                return executeGreen();
            }

            Matcher snowMatcher = SNOW_PATTERN.matcher(cmd);
            if (snowMatcher.matches()) {
                return executeSnow();
            }

            Matcher smoothMatcher = SMOOTH_PATTERN.matcher(cmd);
            if (smoothMatcher.matches()) {
                int iterations = smoothMatcher.group(1) != null ? Integer.parseInt(smoothMatcher.group(1)) : 1;
                return executeSmooth(iterations);
            }

            // Try to give helpful error message
            String[] parts = cmd.split("\\s+");
            if (parts.length >= 2) {
                String cmdName = parts[1]; // parts[0] is "/bp"
                if (cmdName.equals("sphere") || cmdName.equals("cylinder") || cmdName.equals("pyramid")) {
                    if (parts.length < 4) {
                        return CompletableFuture.completedFuture(
                            new CommandResult(false, "Missing parameters! Usage: /bp " + cmdName + " <block> <size>\nExample: /bp sphere stone 10")
                        );
                    }
                }
            }

            return CompletableFuture.completedFuture(
                new CommandResult(false, "Unknown command or invalid syntax: " + command + "\nUsage: /bp <shape> <block> <size> [h]\nExample: /bp sphere stone 10")
            );

        } catch (NumberFormatException e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid number format: " + e.getMessage())
            );
        } catch (Exception e) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Error executing command: " + e.getMessage())
            );
        }
    }

    private CompletableFuture<CommandResult> executeSphere(String blockPattern, double radius, boolean hollow) {
        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        Shape sphere = new SphereShape(radius, hollow, currentPosition);

        return applyShape(sphere, parse.pattern(), count ->
            String.format("%s sphere created with radius %.1f (%d blocks)", hollow ? "Hollow" : "Solid", radius, count)
        );
    }

    private CompletableFuture<CommandResult> executeCylinder(String blockPattern, double radius, int height, boolean hollow) {
        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        Shape cylinder = new CylinderShape(radius, height, hollow, currentPosition);

        return applyShape(cylinder, parse.pattern(), count ->
            String.format("%s cylinder created with radius %.1f and height %d (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, height, count)
        );
    }

    private CompletableFuture<CommandResult> executePyramid(String blockPattern, int size, boolean hollow) {
        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        Shape pyramid = new PyramidShape(size, size, hollow, currentPosition);

        return applyShape(pyramid, parse.pattern(), count ->
            String.format("%s pyramid created with size %d (%d blocks)",
                hollow ? "Hollow" : "Solid", size, count)
        );
    }

    private CompletableFuture<CommandResult> executeCone(String blockPattern, double radius, int height, boolean hollow) {
        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        Shape cone = new ConeShape(radius, height, hollow, currentPosition);

        return applyShape(cone, parse.pattern(), count ->
            String.format("%s cone created with radius %.1f, height %d (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, height, count)
        );
    }

    private CompletableFuture<CommandResult> executeTorus(String blockPattern, double major, double minor, boolean hollow) {
        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        Shape torus = new TorusShape(major, minor, hollow, currentPosition);

        return applyShape(torus, parse.pattern(), count ->
            String.format("%s torus created with radii %.1f/%.1f (%d blocks)",
                hollow ? "Hollow" : "Solid", major, minor, count)
        );
    }

    /**
     * Executes the set command (fills selection with pattern).
     */
    private CompletableFuture<CommandResult> executeSet(String blockPattern) {
        // Check if selection exists
        if (!hasSelection()) {
            return selectionError(true);
        }

        // Parse pattern
        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        SelectionBounds bounds = bounds();
        forEachPos(bounds, (x, y, z) -> session.setBlockWithPattern(BlockPos3i.of(x, y, z), parse.pattern()));

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Set %d blocks", result.getSuccessCount()
            ))
        );
    }

    /**
     * Executes the replace command (replaces blocks in selection).
     */
    private CompletableFuture<CommandResult> executeReplace(String fromPattern, String toPattern) {
        if (!hasSelection()) return selectionError(false);

        ParseResult targetPattern = parsePatternSafe(toPattern, "Invalid target pattern: ");
        if (!targetPattern.ok()) return targetPattern.error();

        SelectionBounds bounds = bounds();
        forEachPos(bounds, (x, y, z) -> {
            BlockPos3i pos = BlockPos3i.of(x, y, z);
            // Replace logic would check current block - for now, replace all matching positions
            session.setBlockWithPattern(pos, targetPattern.pattern());
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Replaced %d blocks", result.getSuccessCount()
            ))
        );
    }

    /**
     * Executes the swap command (exchanges two block types in selection).
     * block1이 있던 자리에 block2, block2가 있던 자리에 block1
     */
    private CompletableFuture<CommandResult> executeSwap(String block1Pattern, String block2Pattern) {
        if (!hasSelection()) return selectionError(false);

        Block block1 = blockProvider.getBlock(block1Pattern);
        Block block2 = blockProvider.getBlock(block2Pattern);

        if (block1 == null || block2 == null) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "Invalid block: " + (block1 == null ? block1Pattern : block2Pattern))
            );
        }

        // swap 수행: block1 위치→block2, block2 위치→block1
        // 실제로는 getBlock() 과 swap이어야 하지만 간단히 replaceBlock 사용
        session.swapBlocks(block1, block2, selectionPos1, selectionPos2);

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Swapped %s ??%s (%d blocks)", block1Pattern, block2Pattern, result.getSuccessCount()
            ))
        );
    }

    private CompletableFuture<CommandResult> executeRemap(String fromMaterial, String toMaterial) {
        if (!hasSelection()) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "No selection! Use /bp pos1 and /bp pos2 to make a selection")
            );
        }

        // 재질에 따른 블록 변형 목록
        String[] suffixes = {
            "_log", "_wood", "_planks", "_slab", "_stairs", "_fence", "_fence_gate",
            "_door", "_trapdoor", "_button", "_pressure_plate", "_sign", "_wall_sign",
            "_hanging_sign", "_wall_hanging_sign", "_boat", "_chest_boat",
            "_leaves", "_sapling", "_bark",
            // 돌 계열
            "", "_slab", "_stairs", "_wall", "_bricks", "_brick_slab", "_brick_stairs", "_brick_wall",
            "_tiles", "_tile_slab", "_tile_stairs", "_tile_wall",
            "_pillar", "_chiseled"
        };

        // 유효한 매핑 생성
        java.util.Map<String, String> remapTable = new java.util.LinkedHashMap<>();
        for (String suffix : suffixes) {
            String fromBlock = fromMaterial + suffix;
            String toBlock = toMaterial + suffix;

            // 양쪽 블록이 모두 존재하는지 확인
            Block from = blockProvider.getBlock(fromBlock);
            Block to = blockProvider.getBlock(toBlock);
            if (from != null && to != null) {
                remapTable.put(fromBlock, toBlock);
            }
        }

        if (remapTable.isEmpty()) {
            return CompletableFuture.completedFuture(
                new CommandResult(false, "No valid block mappings found for " + fromMaterial + " → " + toMaterial)
            );
        }

        // remap 실행
        session.remapBlocks(remapTable, selectionPos1, selectionPos2);

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Remapped %s → %s (%d mappings, %d blocks)",
                fromMaterial, toMaterial, remapTable.size(), result.getSuccessCount()
            ))
        );
    }

    /**
     * Executes the walls command (creates walls around selection).
     */
    private CompletableFuture<CommandResult> executeWalls(String blockPattern) {
        if (!hasSelection()) return selectionError(false);

        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        SelectionBounds bounds = bounds();

        // Generate walls (4 sides, excluding floor and ceiling)
        for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
            // North wall (minZ)
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                session.setBlockWithPattern(BlockPos3i.of(x, y, bounds.minZ()), parse.pattern());
            }
            // South wall (maxZ)
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                session.setBlockWithPattern(BlockPos3i.of(x, y, bounds.maxZ()), parse.pattern());
            }
            // West wall (minX)
            for (int z = bounds.minZ() + 1; z < bounds.maxZ(); z++) {
                session.setBlockWithPattern(BlockPos3i.of(bounds.minX(), y, z), parse.pattern());
            }
            // East wall (maxX)
            for (int z = bounds.minZ() + 1; z < bounds.maxZ(); z++) {
                session.setBlockWithPattern(BlockPos3i.of(bounds.maxX(), y, z), parse.pattern());
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Created walls with %d blocks", result.getSuccessCount()
            ))
        );
    }

    /**
     * Executes the faces command (creates all 6 faces of selection).
     */
    private CompletableFuture<CommandResult> executeFaces(String blockPattern) {
        if (!hasSelection()) return selectionError(false);

        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        SelectionBounds bounds = bounds();

        // Generate all 6 faces
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                // Floor (minY)
                session.setBlockWithPattern(BlockPos3i.of(x, bounds.minY(), z), parse.pattern());
                // Ceiling (maxY)
                session.setBlockWithPattern(BlockPos3i.of(x, bounds.maxY(), z), parse.pattern());
            }
        }
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY() + 1; y < bounds.maxY(); y++) {
                // North (minZ)
                session.setBlockWithPattern(BlockPos3i.of(x, y, bounds.minZ()), parse.pattern());
                // South (maxZ)
                session.setBlockWithPattern(BlockPos3i.of(x, y, bounds.maxZ()), parse.pattern());
            }
        }
        for (int z = bounds.minZ() + 1; z < bounds.maxZ(); z++) {
            for (int y = bounds.minY() + 1; y < bounds.maxY(); y++) {
                // West (minX)
                session.setBlockWithPattern(BlockPos3i.of(bounds.minX(), y, z), parse.pattern());
                // East (maxX)
                session.setBlockWithPattern(BlockPos3i.of(bounds.maxX(), y, z), parse.pattern());
            }
        }

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Created faces with %d blocks", result.getSuccessCount()
            ))
        );
    }

    /**
     * Executes the dome command.
     */
    private CompletableFuture<CommandResult> executeDome(String blockPattern, double radius, boolean hollow, String direction) {
        Shape dome = new DomeShape(radius, hollow, direction, currentPosition);
        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        return applyShape(dome, parse.pattern(), count ->
            String.format("%s dome created with radius %.1f, direction %s (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, direction, count)
        );
    }

    /**
     * Executes the ellipsoid command.
     */
    private CompletableFuture<CommandResult> executeEllipsoid(String blockPattern, double radiusX, double radiusY, double radiusZ, boolean hollow) {
        Shape ellipsoid = new EllipsoidShape(radiusX, radiusY, radiusZ, hollow, currentPosition);

        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        return applyShape(ellipsoid, parse.pattern(), count ->
            String.format("%s ellipsoid created with radii %.1f/%.1f/%.1f (%d blocks)",
                hollow ? "Hollow" : "Solid", radiusX, radiusY, radiusZ, count)
        );
    }

    /**
     * Executes the circle command.
     */
    private CompletableFuture<CommandResult> executeCircle(String blockPattern, double radius, String axis, boolean hollow) {
        Shape circle = new CircleShape(radius, axis, hollow, currentPosition);

        ParseResult parse = parsePatternSafe(blockPattern);
        if (!parse.ok()) return parse.error();

        return applyShape(circle, parse.pattern(), count ->
            String.format("%s circle created with radius %.1f on %s axis (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, axis.toUpperCase(), count)
        );
    }

    /**
     * Naturalize: convert top surface to grass with dirt beneath (selection required).
     */
    private CompletableFuture<CommandResult> executeNaturalize() {
        if (!hasSelection()) {
            return selectionError(false);
        }

        Block grass = blockProvider.getBlock("minecraft:grass_block");
        if (grass == null) grass = blockProvider.getBlock("grass_block");
        Block dirt = blockProvider.getBlock("minecraft:dirt");
        if (grass == null || dirt == null) {
            return CompletableFuture.completedFuture(new CommandResult(false, "Missing grass/dirt block definitions"));
        }

        final Block grassBlock = grass;
        final Block dirtBlock = dirt;
        SelectionBounds bounds = bounds();
        forEachColumn(bounds, (x, z) -> {
            int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
            if (topY < bounds.minY()) return;
            setBlockIfWithin(BlockPos3i.of(x, topY, z), grassBlock);
            if (topY - 1 >= bounds.minY()) setBlockIfWithin(BlockPos3i.of(x, topY - 1, z), dirtBlock);
            if (topY - 2 >= bounds.minY()) setBlockIfWithin(BlockPos3i.of(x, topY - 2, z), dirtBlock);
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Naturalized %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Overlay a pattern on top of the current surface in selection.
     */
    private CompletableFuture<CommandResult> executeOverlay(String blockPattern) {
        if (!hasSelection()) {
            return selectionError(false);
        }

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

        SelectionBounds bounds = bounds();
        forEachColumn(bounds, (x, z) -> {
            int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
            int placeY = topY + 1;
            if (topY < bounds.minY() || placeY > bounds.maxY() + 1) return;
            session.setBlockWithPattern(BlockPos3i.of(x, placeY, z), pattern);
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Overlay placed %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Green: convert top surface dirt-like blocks to grass.
     */
    private CompletableFuture<CommandResult> executeGreen() {
        if (!hasSelection()) {
            return selectionError(false);
        }
        Block grass = blockProvider.getBlock("minecraft:grass_block");
        if (grass == null) grass = blockProvider.getBlock("grass_block");
        if (grass == null) return CompletableFuture.completedFuture(new CommandResult(false, "Missing grass block definition"));

        final Block grassBlock = grass;
        SelectionBounds bounds = bounds();
        forEachColumn(bounds, (x, z) -> {
            int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
            if (topY < bounds.minY()) return;
            Block top = worldAccess.getBlock(BlockPos3i.of(x, topY, z));
            if (isDirtLike(top)) {
                setBlockIfWithin(BlockPos3i.of(x, topY, z), grassBlock);
            }
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Greened %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Snow: place snow layer on top of surface (skip liquids).
     */
    private CompletableFuture<CommandResult> executeSnow() {
        if (!hasSelection()) {
            return selectionError(false);
        }
        Block snowLayer = blockProvider.getBlock("minecraft:snow");
        if (snowLayer == null) snowLayer = blockProvider.getBlock("snow");
        if (snowLayer == null) return CompletableFuture.completedFuture(new CommandResult(false, "Missing snow block definition"));

        final Block snowLayerBlock = snowLayer;
        SelectionBounds bounds = bounds();
        forEachColumn(bounds, (x, z) -> {
            int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
            int placeY = topY + 1;
            if (topY < bounds.minY() || placeY > bounds.maxY() + 1) return;
            Block top = worldAccess.getBlock(BlockPos3i.of(x, topY, z));
            if (isLiquid(top)) return;
            Block above = worldAccess.getBlock(BlockPos3i.of(x, placeY, z));
            if (isAir(above)) {
                setBlockIfWithin(BlockPos3i.of(x, placeY, z), snowLayerBlock);
            }
        });

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Snow placed on %d blocks", result.getSuccessCount()))
        );
    }

    /**
     * Smooth: simple height smoothing over the selection surface.
     */
    private CompletableFuture<CommandResult> executeSmooth(int iterations) {
        if (!hasSelection()) {
            return selectionError(false);
        }
        iterations = Math.max(1, Math.min(iterations, 5));

        SelectionBounds bounds = bounds();
        int widthX = bounds.maxX() - bounds.minX() + 1;
        int widthZ = bounds.maxZ() - bounds.minZ() + 1;
        int[][] heights = new int[widthX][widthZ];
        Block[][] topBlocks = new Block[widthX][widthZ];

        // Initial height map
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                int topY = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
                heights[x - bounds.minX()][z - bounds.minZ()] = topY;
                if (topY >= bounds.minY()) {
                    topBlocks[x - bounds.minX()][z - bounds.minZ()] = worldAccess.getBlock(BlockPos3i.of(x, topY, z));
                }
            }
        }

        // Smooth iterations (average of neighbors)
        for (int iter = 0; iter < iterations; iter++) {
            int[][] next = new int[widthX][widthZ];
            for (int ix = 0; ix < widthX; ix++) {
                for (int iz = 0; iz < widthZ; iz++) {
                    int sum = 0;
                    int count = 0;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int nx = ix + dx;
                            int nz = iz + dz;
                            if (nx < 0 || nz < 0 || nx >= widthX || nz >= widthZ) continue;
                            sum += heights[nx][nz];
                            count++;
                        }
                    }
                    next[ix][iz] = count > 0 ? Math.round((float) sum / count) : heights[ix][iz];
                }
            }
            heights = next;
        }

        Block air = blockProvider.getBlock("minecraft:air");
        if (air == null) air = blockProvider.getBlock("air");

        // Apply smoothed heights
        for (int ix = 0; ix < widthX; ix++) {
            for (int iz = 0; iz < widthZ; iz++) {
                int targetY = heights[ix][iz];
                int x = bounds.minX() + ix;
                int z = bounds.minZ() + iz;
                int originalTop = findTopSolidY(x, z, bounds.minY(), bounds.maxY());
                Block topBlock = topBlocks[ix][iz];
                if (topBlock == null) topBlock = blockProvider.getBlock("minecraft:dirt");
                if (topBlock == null) continue;

                if (targetY > bounds.maxY()) targetY = bounds.maxY();
                if (targetY < bounds.minY()) targetY = bounds.minY();

                // Clear above target
                for (int y = targetY + 1; y <= Math.max(originalTop, targetY); y++) {
                    if (air != null) setBlockIfWithin(BlockPos3i.of(x, y, z), air);
                }
                // Fill up to target with topBlock
                for (int y = bounds.minY(); y <= targetY; y++) {
                    setBlockIfWithin(BlockPos3i.of(x, y, z), topBlock);
                }
            }
        }

        final int appliedIterations = iterations;
        return session.commit().thenApply(result ->
            new CommandResult(true, String.format("Smoothed terrain (%d iterations), %d blocks updated", appliedIterations, result.getSuccessCount()))
        );
    }

    // Helpers
    private int findTopSolidY(int x, int z, int minY, int maxY) {
        for (int y = maxY; y >= minY; y--) {
            Block b = worldAccess.getBlock(BlockPos3i.of(x, y, z));
            if (!isAir(b)) {
                return y;
            }
        }
        return minY - 1;
    }

    private void setBlockIfWithin(BlockPos3i pos, Block block) {
        session.setBlock(pos, block);
    }

    private boolean isAir(Block block) {
        if (block == null) return true;
        String id = block.getId();
        return id.contains("air");
    }

    private boolean isLiquid(Block block) {
        if (block == null) return false;
        String id = block.getId();
        return id.contains("water") || id.contains("lava");
    }

    private boolean isDirtLike(Block block) {
        if (block == null) return false;
        String id = block.getId();
        return id.contains("dirt") || id.contains("grass_path") || id.contains("podzol") || id.contains("mycelium") || id.contains("farmland");
    }

    private ParseResult parsePatternSafe(String raw) {
        return parsePatternSafe(raw, "Invalid pattern: ");
    }

    private ParseResult parsePatternSafe(String raw, String errorPrefix) {
        try {
            dev.buildpali.api.edit.pattern.Pattern pattern = dev.buildpali.core.logic.edit.pattern.PatternParser.parse(
                raw,
                blockProvider::getBlock
            );
            return ParseResult.ok(pattern);
        } catch (IllegalArgumentException e) {
            return ParseResult.error(errorPrefix + e.getMessage());
        }
    }

    private CompletableFuture<CommandResult> applyShape(Shape shape, dev.buildpali.api.edit.pattern.Pattern pattern, IntFunction<String> messageBuilder) {
        shape.generatePositions().forEach(pos -> session.setBlockWithPattern(pos, pattern));
        return session.commit().thenApply(result ->
            new CommandResult(true, messageBuilder.apply(result.getSuccessCount()))
        );
    }

    private static final class ParseResult {
        private final dev.buildpali.api.edit.pattern.Pattern pattern;
        private final CompletableFuture<CommandResult> error;

        private ParseResult(dev.buildpali.api.edit.pattern.Pattern pattern, CompletableFuture<CommandResult> error) {
            this.pattern = pattern;
            this.error = error;
        }

        static ParseResult ok(dev.buildpali.api.edit.pattern.Pattern pattern) {
            return new ParseResult(pattern, null);
        }

        static ParseResult error(String message) {
            return new ParseResult(null, CompletableFuture.completedFuture(new CommandResult(false, message)));
        }

        boolean ok() { return pattern != null; }
        dev.buildpali.api.edit.pattern.Pattern pattern() { return pattern; }
        CompletableFuture<CommandResult> error() { return error; }
    }

    private SelectionBounds bounds() {
        return new SelectionBounds(
            Math.min(selectionPos1.getX(), selectionPos2.getX()),
            Math.max(selectionPos1.getX(), selectionPos2.getX()),
            Math.min(selectionPos1.getY(), selectionPos2.getY()),
            Math.max(selectionPos1.getY(), selectionPos2.getY()),
            Math.min(selectionPos1.getZ(), selectionPos2.getZ()),
            Math.max(selectionPos1.getZ(), selectionPos2.getZ())
        );
    }

    private void forEachColumn(SelectionBounds bounds, ColumnConsumer consumer) {
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                consumer.accept(x, z);
            }
        }
    }

    private void forEachPos(SelectionBounds bounds, PosConsumer consumer) {
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    consumer.accept(x, y, z);
                }
            }
        }
    }

    @FunctionalInterface
    private interface ColumnConsumer {
        void accept(int x, int z);
    }

    @FunctionalInterface
    private interface PosConsumer {
        void accept(int x, int y, int z);
    }

    private static final class SelectionBounds {
        private final int minX;
        private final int maxX;
        private final int minY;
        private final int maxY;
        private final int minZ;
        private final int maxZ;

        SelectionBounds(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.minZ = minZ;
            this.maxZ = maxZ;
        }

        int minX() { return minX; }
        int maxX() { return maxX; }
        int minY() { return minY; }
        int maxY() { return maxY; }
        int minZ() { return minZ; }
        int maxZ() { return maxZ; }
    }

    /**
     * Melt snow/ice within the current selection (FAWE-style thaw).
     */
    private CompletableFuture<CommandResult> executeThaw() {
        if (!hasSelection()) {
            return selectionError(false);
        }

        Map<String, String> remap = new HashMap<>();
        // Remove snow layers and snow blocks
        remap.put("snow", "air");
        remap.put("snow_block", "air");
        remap.put("powder_snow", "air");
        // Melt ice variants into water
        remap.put("ice", "water");
        remap.put("packed_ice", "water");
        remap.put("blue_ice", "water");
        remap.put("frosted_ice", "water");

        session.remapBlocks(remap, selectionPos1, selectionPos2);

        return session.commit().thenApply(result ->
            new CommandResult(true, String.format(
                "Thawed %d blocks (snow/ice cleared)", result.getSuccessCount()
            ))
        );
    }

    /**
     * Provider interface for block lookup.
     */
    public interface BlockProvider {
        /**
         * Gets a block by name (e.g., "stone", "glass", "oak_planks").
         *
         * @param blockName block name
         * @return block instance, or null if not found
         */
        Block getBlock(String blockName);
    }

    /**
     * Command execution result.
     */
    public static class CommandResult {
        private final boolean success;
        private final String message;

        public CommandResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }

        @Override
        public String toString() {
            return (success ? "[SUCCESS] " : "[ERROR] ") + message;
        }
    }
}

