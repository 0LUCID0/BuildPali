package dev.buildpali.core.logic.command.worldedit.handler;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import java.util.List;
import java.util.stream.Collectors;


import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.worldedit.CommandResult;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.core.logic.command.worldedit.BlockProvider;
import dev.buildpali.core.logic.shape.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntFunction;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Handler for shape-related commands (sphere, cuboid, cylinder, etc.).
 * Implements actual shape generation logic.
 */
public class ShapeCommandHandler extends BaseCommandHandler {
    private static final Logger LOGGER = Logger.getLogger(ShapeCommandHandler.class.getSimpleName());

    // Complete shape patterns with hollow variants
    private static final Pattern SPHERE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?sphere\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern HSPHERE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hsphere\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");
    private static final Pattern CUBOID_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?cuboid\\s+([\\w:,%_.-]+)\\s+(\\d+)\\s+(\\d+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern HCUBOID_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hcuboid\\s+([\\w:,%_.-]+)\\s+(\\d+)\\s+(\\d+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");
    private static final Pattern CYLINDER_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?cyl(?:inder)?\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern HCYLINDER_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hcyl(?:inder)?\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");
    private static final Pattern CONE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?cone\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern HCONE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hcone\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");
    private static final Pattern PYRAMID_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?pyramid\\s+([\\w:,%_.-]+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern HPYRAMID_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hpyramid\\s+([\\w:,%_.-]+)\\s+(\\d+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");
    private static final Pattern TORUS_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?torus\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+([\\d.]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern DOME_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?dome\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(up|down|north|south|east|west))?(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern HDOME_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hdome\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(up|down|north|south|east|west))?(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");
    private static final Pattern ELLIPSOID_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?ellipsoid\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+([\\d.]+)\\s+([\\d.]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern HELLIPSOID_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hellipsoid\\s+([\\w:,%_.-]+)\\s+([\\d.]+)\\s+([\\d.]+)\\s+([\\d.]+)(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");
    private static final Pattern CIRCLE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?circle\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(x|y|z))?(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?(?:\\s+(h|hollow))?$");
    private static final Pattern HCIRCLE_PATTERN = Pattern.compile("^(?://|/?bp\\s+)?hcircle\\s+([\\w:,%_.-]+)\\s+([\\d.]+)(?:\\s+(x|y|z))?(?:\\s+(-?\\d+)\\s+(-?\\d+)\\s+(-?\\d+))?$");

    public ShapeCommandHandler(AsyncEditSession session, BlockProvider blockProvider,
                             WorldAccess worldAccess, String sourceId, BlockPos3i currentPosition) {
        super(session, blockProvider, worldAccess, sourceId, currentPosition);
    }

    @Override
    public boolean canHandle(String command) {
        String cmd = normalizeCommand(command);
        return SPHERE_PATTERN.matcher(cmd).matches() ||
               HSPHERE_PATTERN.matcher(cmd).matches() ||
               CUBOID_PATTERN.matcher(cmd).matches() ||
               HCUBOID_PATTERN.matcher(cmd).matches() ||
               CYLINDER_PATTERN.matcher(cmd).matches() ||
               HCYLINDER_PATTERN.matcher(cmd).matches() ||
               CONE_PATTERN.matcher(cmd).matches() ||
               HCONE_PATTERN.matcher(cmd).matches() ||
               PYRAMID_PATTERN.matcher(cmd).matches() ||
               HPYRAMID_PATTERN.matcher(cmd).matches() ||
               TORUS_PATTERN.matcher(cmd).matches() ||
               DOME_PATTERN.matcher(cmd).matches() ||
               HDOME_PATTERN.matcher(cmd).matches() ||
               ELLIPSOID_PATTERN.matcher(cmd).matches() ||
               HELLIPSOID_PATTERN.matcher(cmd).matches() ||
               CIRCLE_PATTERN.matcher(cmd).matches() ||
               HCIRCLE_PATTERN.matcher(cmd).matches();
    }

    @Override
    public CompletableFuture<CommandResult> handle(Matcher matcher, String command) {
        String cmd = normalizeCommand(command);

        // Try each pattern
        Matcher m = CUBOID_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleCuboid(m, m.group(8) != null);
        }

        m = HCUBOID_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleCuboid(m, true);
        }

        m = SPHERE_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleSphere(m, m.group(6) != null);
        }

        m = HSPHERE_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleSphere(m, true);
        }

        m = CYLINDER_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleCylinder(m, m.group(7) != null);
        }

        m = HCYLINDER_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleCylinder(m, true);
        }

        m = CONE_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleCone(m, m.group(7) != null);
        }

        m = HCONE_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleCone(m, true);
        }

        m = PYRAMID_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handlePyramid(m, m.group(6) != null);
        }

        m = HPYRAMID_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handlePyramid(m, true);
        }

        m = TORUS_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleTorus(m, m.group(7) != null);
        }

        m = DOME_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleDome(m, m.group(7) != null);
        }

        m = HDOME_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleDome(m, true);
        }

        m = ELLIPSOID_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleEllipsoid(m, m.group(8) != null);
        }

        m = HELLIPSOID_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleEllipsoid(m, true);
        }

        m = CIRCLE_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleCircle(m, m.group(7) != null);
        }

        m = HCIRCLE_PATTERN.matcher(cmd);
        if (m.matches()) {
            return handleCircle(m, true);
        }

        return CompletableFuture.completedFuture(new CommandResult(false, "Unknown shape command"));
    }

    @Override
    public String getHandlerName() {
        return "SHAPE";
    }

    private String normalizeCommand(String command) {
        String cmd = command.trim().toLowerCase(java.util.Locale.ROOT);
        if (cmd.startsWith("bp ")) cmd = cmd.substring(3).trim();
        else if (cmd.startsWith("/bp ")) cmd = cmd.substring(4).trim();
        else if (cmd.startsWith("/")) cmd = cmd.substring(1).trim();
        if (cmd.startsWith("shape ")) cmd = cmd.substring(6).trim();
        return cmd;
    }

    // Shape handlers
    private CompletableFuture<CommandResult> handleCuboid(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        int width = Integer.parseInt(m.group(2));
        int height = Integer.parseInt(m.group(3));
        int depth = Integer.parseInt(m.group(4));
        BlockPos3i position = getPosition(m, 5, 6, 7);

        Shape cuboid = new CuboidShape(width, height, depth, hollow, position);
        return applyShape(cuboid, blockPattern, count ->
            String.format("%s cuboid created with dimensions %d x %d x %d (%d blocks)",
                hollow ? "Hollow" : "Solid", width, height, depth, count));
    }

    private CompletableFuture<CommandResult> handleSphere(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        double radius = Double.parseDouble(m.group(2));
        BlockPos3i position = getPosition(m, 3, 4, 5);

        Shape sphere = new SphereShape(radius, hollow, position);
        return applyShape(sphere, blockPattern, count ->
            String.format("%s sphere created with radius %.1f (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, count));
    }

    private CompletableFuture<CommandResult> handleCylinder(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        double radius = Double.parseDouble(m.group(2));
        int height = Integer.parseInt(m.group(3));
        BlockPos3i position = getPosition(m, 4, 5, 6);

        Shape cylinder = new CylinderShape(radius, height, hollow, position);
        return applyShape(cylinder, blockPattern, count ->
            String.format("%s cylinder created with radius %.1f and height %d (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, height, count));
    }

    private CompletableFuture<CommandResult> handleCone(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        double radius = Double.parseDouble(m.group(2));
        int height = Integer.parseInt(m.group(3));
        BlockPos3i position = getPosition(m, 4, 5, 6);

        Shape cone = new ConeShape(radius, height, hollow, position);
        return applyShape(cone, blockPattern, count ->
            String.format("%s cone created with radius %.1f, height %d (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, height, count));
    }

    private CompletableFuture<CommandResult> handlePyramid(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        int size = Integer.parseInt(m.group(2));
        BlockPos3i position = getPosition(m, 3, 4, 5);

        Shape pyramid = new PyramidShape(size, size, hollow, position);
        return applyShape(pyramid, blockPattern, count ->
            String.format("%s pyramid created with size %d (%d blocks)",
                hollow ? "Hollow" : "Solid", size, count));
    }

    private CompletableFuture<CommandResult> handleTorus(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        double majorRadius = Double.parseDouble(m.group(2));
        double minorRadius = Double.parseDouble(m.group(3));
        BlockPos3i position = getPosition(m, 4, 5, 6);

        Shape torus = new TorusShape(majorRadius, minorRadius, hollow, position);
        return applyShape(torus, blockPattern, count ->
            String.format("%s torus created with radii %.1f/%.1f (%d blocks)",
                hollow ? "Hollow" : "Solid", majorRadius, minorRadius, count));
    }

    private CompletableFuture<CommandResult> handleDome(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        double radius = Double.parseDouble(m.group(2));
        String direction = m.group(3) != null ? m.group(3) : "up";
        BlockPos3i position = getPosition(m, 4, 5, 6);

        Shape dome = new DomeShape(radius, hollow, direction, position);
        return applyShape(dome, blockPattern, count ->
            String.format("%s dome created with radius %.1f, direction %s (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, direction, count));
    }

    private CompletableFuture<CommandResult> handleEllipsoid(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        double radiusX = Double.parseDouble(m.group(2));
        double radiusY = Double.parseDouble(m.group(3));
        double radiusZ = Double.parseDouble(m.group(4));
        BlockPos3i position = getPosition(m, 5, 6, 7);

        Shape ellipsoid = new EllipsoidShape(radiusX, radiusY, radiusZ, hollow, position);
        return applyShape(ellipsoid, blockPattern, count ->
            String.format("%s ellipsoid created with radii %.1f/%.1f/%.1f (%d blocks)",
                hollow ? "Hollow" : "Solid", radiusX, radiusY, radiusZ, count));
    }

    private CompletableFuture<CommandResult> handleCircle(Matcher m, boolean hollow) {
        String blockPattern = m.group(1);
        double radius = Double.parseDouble(m.group(2));
        String axis = m.group(3) != null ? m.group(3) : "y";
        BlockPos3i position = getPosition(m, 4, 5, 6);

        Shape circle = new CircleShape(radius, axis, hollow, position);
        return applyShape(circle, blockPattern, count ->
            String.format("%s circle created with radius %.1f on %s axis (%d blocks)",
                hollow ? "Hollow" : "Solid", radius, axis.toUpperCase(java.util.Locale.ROOT), count));
    }

    private CompletableFuture<CommandResult> applyShape(Shape shape, String blockPattern, IntFunction<String> messageBuilder) {
        try {
            LOGGER.log(Level.FINE, "Parsing pattern: " + blockPattern);

            dev.buildpali.api.edit.pattern.Pattern pattern = PatternParser.parse(
                blockPattern,
                blockProvider::getBlock
            );

            LOGGER.log(Level.FINE, "Applying shape: " + shape.getShapeType());

            List<BlockPos3i> positions = shape.generatePositions()
                .collect(Collectors.toList());

            LOGGER.log(Level.INFO, "Generated " + positions.size() + " positions for " + shape.getShapeType());

            for (BlockPos3i pos : positions) {
                session.setBlockWithPattern(pos, pattern);
            }

            return session.commit().thenApply(result -> {
                LOGGER.log(Level.INFO, shape.getShapeType() + " completed: " + result.getSuccessCount() + " blocks placed");
                return new CommandResult(true, messageBuilder.apply(result.getSuccessCount()));
            });
        } catch (IllegalArgumentException e) {
            LOGGER.log(Level.WARNING, "Pattern parsing failed: " + blockPattern + " - " + e.getMessage());
            return CompletableFuture.completedFuture(new CommandResult(false, "Invalid pattern: " + e.getMessage()));
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Error in applyShape: " + e.getMessage(), e);
            CompletableFuture<CommandResult> failed = new CompletableFuture<>();
            failed.completeExceptionally(e);
            return failed;
        }
    }
}
